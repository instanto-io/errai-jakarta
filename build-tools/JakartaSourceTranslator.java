import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Translates selected Java EE namespaces while preserving legal headers and JDK namespaces. */
class JakartaSourceTranslator {
    private static final List<String[]> REPLACEMENTS = List.of(
            pair("javax.annotation", "jakarta.annotation"),
            pair("javax.ejb", "jakarta.ejb"),
            pair("javax.el", "jakarta.el"),
            pair("javax.enterprise", "jakarta.enterprise"),
            pair("javax.faces", "jakarta.faces"),
            pair("javax.inject", "jakarta.inject"),
            pair("javax.interceptor", "jakarta.interceptor"),
            pair("javax.jms", "jakarta.jms"),
            pair("javax.mail", "jakarta.mail"),
            pair("javax.persistence", "jakarta.persistence"),
            pair("javax.security.enterprise", "jakarta.security.enterprise"),
            pair("javax.security.auth.message", "jakarta.security.auth.message"),
            pair("javax.servlet", "jakarta.servlet"),
            pair("javax.transaction", "jakarta.transaction"),
            pair("javax.validation", "jakarta.validation"),
            pair("javax.ws.rs", "jakarta.ws.rs"),
            pair("javax.xml.bind", "jakarta.xml.bind"),
            pair("javax.activation", "jakarta.activation"));

    private static final List<String> EXCLUDED_PREFIXES = List.of(
            "javax.annotation.processing", "javax.lang.model", "javax.tools");

    private static final List<String> TEXT_SUFFIXES = List.of(
            ".java", ".xml", ".xhtml", ".html", ".htm", ".jsp", ".properties",
            ".txt", ".js", ".css", ".json", ".yaml", ".yml", ".mf");

    private static final Pattern LEGAL_FILE = Pattern.compile(
            "(?i)^(licen[cs]e|notice|copying|copyright|authors)");

    private static final Pattern LEADING_HEADER = Pattern.compile(
            "\\A\\uFEFF?(?:\\s+|/\\*[\\s\\S]*?\\*/|//[^\\r\\n]*(?:\\r?\\n|$)|"
                    + "<!--[\\s\\S]*?-->|<\\?xml[\\s\\S]*?\\?>)*");

    private static String[] pair(String source, String target) {
        return new String[] { source, target };
    }

    static void translateFile(Path path) throws IOException {
        if (LEGAL_FILE.matcher(path.getFileName().toString()).find()) return;

        String normalized = path.toAbsolutePath().normalize().toString().replace('\\', '/');
        if (normalized.contains("/compat/javax/")) return;

        final String original;
        try {
            original = Files.readString(path, StandardCharsets.UTF_8);
        }
        catch (MalformedInputException e) {
            return;
        }

        var headerMatch = LEADING_HEADER.matcher(original);
        if (!headerMatch.find()) throw new IOException("Cannot identify source header: " + path);
        String header = headerMatch.group();
        String translated = original.substring(header.length());

        for (int index = 0; index < EXCLUDED_PREFIXES.size(); index++) {
            translated = translated.replace(EXCLUDED_PREFIXES.get(index), placeholder(index));
        }
        for (String[] replacement : REPLACEMENTS) {
            translated = translated.replace(replacement[0], replacement[1]);
        }
        for (int index = 0; index < EXCLUDED_PREFIXES.size(); index++) {
            translated = translated.replace(placeholder(index), EXCLUDED_PREFIXES.get(index));
        }

        translated = header + translated;
        if (!translated.equals(original)) Files.writeString(path, translated, StandardCharsets.UTF_8);
    }

    private static String placeholder(int index) {
        return "__ERRAI_JAKARTA_JAVAX_EXCLUDE_" + index + "__";
    }

    static void translateTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        System.out.println("Translating tree: " + root);
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(Files::isRegularFile).sorted(Comparator.naturalOrder()).toList()) {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                if (TEXT_SUFFIXES.stream().anyMatch(name::endsWith)) translateFile(path);
            }
        }
    }

    private static void selfTest() throws Exception {
        Path root = Files.createTempDirectory("jakarta-translator-test-");
        try {
            assertTranslation(root, "LICENSE", "Copyright javax.enterprise contributors\r\n",
                    "Copyright javax.enterprise contributors\r\n");
            assertTranslation(root, "Example.java",
                    "/* Copyright javax.enterprise contributors\r\n * All rights reserved. */\r\n"
                            + "package javax.enterprise;\r\n",
                    "/* Copyright javax.enterprise contributors\r\n * All rights reserved. */\r\n"
                            + "package jakarta.enterprise;\r\n");
            assertTranslation(root, "Comments.java",
                    "// javax.inject attribution\n\n/* javax.inject license */\nimport javax.inject.Inject;\n",
                    "// javax.inject attribution\n\n/* javax.inject license */\nimport jakarta.inject.Inject;\n");
            assertTranslation(root, "Example.gwt.xml",
                    "<?xml version=\"1.0\"?>\n<!-- javax.inject copyright -->\n"
                            + "<inherits name=\"javax.inject.Inject\"/>",
                    "<?xml version=\"1.0\"?>\n<!-- javax.inject copyright -->\n"
                            + "<inherits name=\"jakarta.inject.Inject\"/>");
            assertTranslation(root, "Jdk.java", "import javax.annotation.processing.Generated;\n",
                    "import javax.annotation.processing.Generated;\n");

            Path shim = root.resolve("compat/javax/Shim.java");
            Files.createDirectories(shim.getParent());
            Files.writeString(shim, "package javax.inject;\n", StandardCharsets.UTF_8);
            translateFile(shim);
            require(Files.readString(shim).equals("package javax.inject;\n"), "compat shim changed");

            Path idempotent = root.resolve("Idempotent.java");
            Files.writeString(idempotent, "import javax.servlet.Servlet;\n", StandardCharsets.UTF_8);
            translateFile(idempotent);
            String once = Files.readString(idempotent);
            translateFile(idempotent);
            require(Files.readString(idempotent).equals(once), "translation is not idempotent");
        }
        finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        System.out.println("Jakarta source translator self-test passed");
    }

    private static void assertTranslation(Path root, String name, String input, String expected)
            throws IOException {
        Path path = root.resolve(name);
        Files.writeString(path, input, StandardCharsets.UTF_8);
        translateFile(path);
        require(Files.readString(path, StandardCharsets.UTF_8).equals(expected),
                "unexpected translation for " + name);
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        if (args.length == 0) {
            System.err.println("Usage: JakartaSourceTranslator.java <dir> [<dir> ...]");
            System.exit(1);
        }
        for (String arg : args) translateTree(Path.of(arg));
    }
}
