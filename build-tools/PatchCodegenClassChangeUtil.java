import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Applies the maintained deployment-classloader fallback to generated ClassChangeUtil source. */
class PatchCodegenClassChangeUtil {
    private static final String MARKER =
            "Successfully loaded {} with context class loader (pre-scan).";

    private static final String INSERT_BLOCK = """
                  // Prefer the deployment classloader first (app servers can hide VFS resources).
                  try {
                    final Class<?> loadedClass = Thread.currentThread().getContextClassLoader().loadClass(fullyQualifiedClassName);
                    log.info("Successfully loaded {} with context class loader (pre-scan).", fullyQualifiedClassName);
                    return Optional.of(loadedClass);
                  }
                  catch (final ClassNotFoundException e) {
                    // continue to resource scan
                  }

            """;

    /** The Apache License asks for a notice in each changed file. Update with the upstream version. */
    static final String NOTICE = "/* Modified for Errai Jakarta from Errai 5.0.0.Final: generated classes load"
            + " through the\n * deployment class loader first. */\n";

    private static final Pattern LICENCE_HEADER = Pattern.compile("\\A\\s*/\\*[\\s\\S]*?\\*/\\s*");

    /** Puts the notice after the licence header, unless the file already says it was modified. */
    static String withNotice(String content) {
        if (content.contains("Modified for Errai Jakarta")) return content;
        Matcher header = LICENCE_HEADER.matcher(content);
        int at = header.find() ? header.end() : 0;
        return content.substring(0, at) + NOTICE + content.substring(at);
    }

    static boolean patch(Path path) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("ClassChangeUtil.java not found at " + path);
        String content = Files.readString(path, StandardCharsets.UTF_8);
        if (content.contains(MARKER)) return false;

        int method = content.indexOf("loadClassIfPresent");
        if (method < 0) throw new IOException("loadClassIfPresent not found in " + path);
        int tryBlock = content.indexOf("try {", method);
        if (tryBlock < 0) throw new IOException("try block not found in loadClassIfPresent in " + path);
        int insertAt = content.indexOf('\n', tryBlock);
        if (insertAt < 0) throw new IOException("line ending not found after try block in " + path);

        Files.writeString(path, withNotice(content.substring(0, insertAt + 1) + INSERT_BLOCK
                + content.substring(insertAt + 1)), StandardCharsets.UTF_8);
        return true;
    }

    private static void selfTest() throws Exception {
        Path source = Files.createTempFile("ClassChangeUtil-", ".java");
        try {
            Files.writeString(source, """
                    /* Licensed under the Apache License, Version 2.0. */

                    class ClassChangeUtil {
                      Object loadClassIfPresent(String fullyQualifiedClassName) {
                        try {
                          return null;
                        }
                      }
                    }
                    """, StandardCharsets.UTF_8);
            if (!patch(source)) throw new IOException("first patch did not change the fixture");
            String once = Files.readString(source, StandardCharsets.UTF_8);
            if (!once.contains(MARKER)) throw new IOException("patch marker missing");
            if (!once.startsWith("/* Licensed under the Apache License, Version 2.0. */\n\n" + NOTICE)) {
                throw new IOException("modification notice missing after the licence header");
            }
            if (patch(source)) throw new IOException("patch is not idempotent");
            if (!Files.readString(source, StandardCharsets.UTF_8).equals(once)) {
                throw new IOException("second patch changed the fixture");
            }
        }
        finally {
            Files.deleteIfExists(source);
        }
        System.out.println("ClassChangeUtil patch self-test passed");
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        if (args.length != 1) {
            System.err.println("Usage: PatchCodegenClassChangeUtil.java <ClassChangeUtil.java>");
            System.exit(1);
        }
        System.out.println(patch(Path.of(args[0])) ? "patched" : "already patched");
    }
}
