import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Rejects GWT compiler tooling in the actual deployment archive, independently of Maven scope. */
class VerifyRuntimePackaging {
    private static final String[] COMPILER_CLASSES = {
            "com/google/gwt/dev/Compiler.class", "com/google/gwt/dev/DevModeBase.class"
    };

    static void verify(Path war) throws IOException {
        if (!Files.isRegularFile(war) || !war.getFileName().toString().endsWith(".war")) {
            throw new IOException("Expected an existing WAR: " + war);
        }
        try (ZipFile archive = new ZipFile(war.toFile())) {
            if (archive.size() == 0) throw new IOException("Empty WAR: " + war);
            Set<String> seen = new HashSet<>();
            for (var entries = archive.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                if (!seen.add(entry.getName())) throw new IOException("Duplicate ZIP entry: " + entry.getName());
                if (!entry.isDirectory()) {
                    try (InputStream stream = archive.getInputStream(entry)) {
                        inspect(entry.getName(), stream, war + "!/" + entry.getName(), 0);
                    }
                }
            }
        }
        System.out.println("Runtime packaging passed (no gwt-dev detected): " + war);
    }

    private static void inspect(String name, InputStream stream, String location, int depth) throws IOException {
        String normalized = name.replace('\\', '/');
        String basename = normalized.substring(normalized.lastIndexOf('/') + 1);
        if (basename.matches("gwt-dev(?:-.+)?\\.jar")) reject(location, "GWT development JAR");
        for (String marker : COMPILER_CLASSES) {
            if (normalized.equals(marker) || normalized.endsWith("/" + marker)) {
                reject(location, "GWT compiler class (possibly shaded or unpacked)");
            }
        }
        if (normalized.endsWith("/pom.properties") && normalized.contains("META-INF/maven/")) {
            byte[] bytes = stream.readNBytes(65537);
            if (bytes.length > 65536) throw new IOException("Oversized Maven metadata: " + location);
            Properties metadata = new Properties();
            metadata.load(new ByteArrayInputStream(bytes));
            String group = metadata.getProperty("groupId", "");
            String artifact = metadata.getProperty("artifactId", "");
            if ((group.equals("org.gwtproject") || group.equals("com.google.gwt"))
                    && artifact.matches("gwt-dev(?:-.+)?")) {
                reject(location, "GWT development artifact metadata");
            }
        }
        if (normalized.endsWith(".jar") || normalized.endsWith(".war") || normalized.endsWith(".zip")) {
            if (depth >= 8) throw new IOException("Nested archive limit exceeded: " + location);
            PushbackInputStream nested = new PushbackInputStream(stream, 4);
            byte[] signature = nested.readNBytes(4);
            boolean localHeader = Arrays.equals(signature, new byte[]{'P', 'K', 3, 4});
            boolean emptyArchive = Arrays.equals(signature, new byte[]{'P', 'K', 5, 6});
            if (!localHeader && !emptyArchive) throw new IOException("Unreadable nested archive: " + location);
            nested.unread(signature);
            // Do not close the parent ZIP stream while inspecting a nested entry.
            try (ZipInputStream zip = new ZipInputStream(new FilterInputStream(nested) {
                @Override public void close() { }
            })) {
                Set<String> seen = new HashSet<>();
                for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                    if (!seen.add(entry.getName())) throw new IOException("Duplicate ZIP entry: " + location + "!/" + entry.getName());
                    if (!entry.isDirectory()) inspect(entry.getName(), zip, location + "!/" + entry.getName(), depth + 1);
                    zip.closeEntry();
                }
            }
        }
    }

    private static void reject(String location, String reason) throws IOException {
        throw new IOException(reason + " must not be deployed: " + location);
    }

    private static byte[] zip(Map<String, byte[]> entries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (var item : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(item.getKey()));
                zip.write(item.getValue());
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    static void selfTest() throws IOException {
        Path war = Files.createTempFile("runtime-packaging-", ".war");
        byte[] ordinaryJar = zip(Map.of("example/Service.class", new byte[]{0}));
        byte[] renamedCompiler = zip(Map.of(COMPILER_CLASSES[0], new byte[]{0}));
        try {
            Files.write(war, zip(Map.of("WEB-INF/lib/application.jar", ordinaryJar, "WEB-INF/lib/empty.jar", zip(Map.of()),
                    "WEB-INF/classes/example/GwtDevNotes.txt", "gwt-dev".getBytes(StandardCharsets.UTF_8))));
            verify(war);
            int rejected = 0;
            List<Map<String, byte[]>> invalid = new ArrayList<>();
            invalid.add(Map.of("WEB-INF/lib/gwt-dev-2.13.1.jar", ordinaryJar));
            invalid.add(Map.of("WEB-INF/lib/gwt-dev-linux-2.0.jar", ordinaryJar));
            invalid.add(Map.of("WEB-INF/lib/renamed.jar", renamedCompiler));
            invalid.add(Map.of("WEB-INF/classes/" + COMPILER_CLASSES[0], new byte[]{0}));
            invalid.add(Map.of("WEB-INF/lib/shaded.jar", zip(Map.of("relocated/" + COMPILER_CLASSES[1], new byte[]{0}))));
            invalid.add(Map.of("WEB-INF/lib/outer.jar", zip(Map.of("lib/hidden.jar", renamedCompiler))));
            for (String group : List.of("org.gwtproject", "com.google.gwt")) {
                byte[] metadata = ("groupId=" + group + "\nartifactId=gwt-dev\nversion=2.13.1\n").getBytes(StandardCharsets.UTF_8);
                invalid.add(Map.of("WEB-INF/lib/metadata-only.jar", zip(Map.of(
                        "META-INF/maven/" + group + "/gwt-dev/pom.properties", metadata))));
            }
            invalid.add(Map.of("WEB-INF/lib/broken.jar", new byte[]{0}));
            for (Map<String, byte[]> entries : invalid) {
                Files.write(war, zip(entries));
                try {
                    verify(war);
                    throw new AssertionError("Invalid packaging accepted: " + entries.keySet());
                } catch (IOException expected) {
                    rejected++;
                }
            }
            Files.delete(war);
            try {
                verify(war);
                throw new AssertionError("Missing WAR accepted");
            } catch (IOException expected) {
                rejected++;
            }
            System.out.println("Runtime packaging self-test passed: clean WAR accepted, " + rejected + " invalid cases rejected.");
        } finally {
            Files.deleteIfExists(war);
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        if (args.length == 0) throw new IOException("Usage: java VerifyRuntimePackaging.java <deployment.war> [...]");
        for (String arg : args) verify(Path.of(arg).toAbsolutePath().normalize());
    }
}
