import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Checks actual distribution archives, independently of Maven resource filters. */
class VerifyNotices {
    static void verifyOriginals(Path root) throws IOException {
        for (String manifest : List.of("licenses/original-notices.sha256", "licenses/original-source-headers.sha256")) {
            for (String line : Files.readAllLines(root.resolve(manifest))) {
                String[] fields = line.split("  ", 2);
                if (fields.length != 2) throw new IOException("Invalid original-notice checksum: " + line);
                try {
                    byte[] content = Files.readAllBytes(root.resolve(fields[1]));
                    if (manifest.contains("source-headers")) {
                        String source = new String(content, java.nio.charset.StandardCharsets.UTF_8);
                        int end = source.indexOf("*/");
                        if (end < 0) throw new IOException("Missing original header: " + fields[1]);
                        content = source.substring(0, end + 2).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    }
                    byte[] actual = java.security.MessageDigest.getInstance("SHA-256")
                            .digest(content);
                    if (!HexFormat.of().formatHex(actual).equals(fields[0])) {
                        throw new IOException("Original notice changed: " + fields[1]);
                    }
                } catch (java.security.NoSuchAlgorithmException impossible) {
                    throw new AssertionError(impossible);
                }
            }
        }
    }

    static boolean isNotice(Path file) {
        return file.getFileName().toString().matches("(?i)(licen[cs]e|notice|copying|copyright|authors).*");
    }

    static List<Path> noticeFiles(Path root) throws IOException {
        List<Path> result = new ArrayList<>();
        if (!Files.isDirectory(root)) return result;
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                String name = dir.getFileName().toString();
                return !dir.equals(root) && (name.equals("target") || name.startsWith("."))
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (isNotice(file)) result.add(file);
                return FileVisitResult.CONTINUE;
            }
        });
        result.sort(Comparator.naturalOrder());
        return result;
    }

    static void addFiles(Map<String, byte[]> expected, Path root, String prefix) throws IOException {
        for (Path file : noticeFiles(root)) {
            expected.put(prefix + root.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
        }
    }

    static void verify(Path archive, Map<String, byte[]> expected) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Set<String> seen = new HashSet<>();
            for (var entries = zip.entries(); entries.hasMoreElements();) {
                String name = entries.nextElement().getName();
                if (!seen.add(name)) throw new IOException("Duplicate ZIP entry: " + archive + ": " + name);
            }
            for (var item : expected.entrySet()) {
                ZipEntry entry = zip.getEntry(item.getKey());
                if (entry == null) throw new IOException("Missing notice: " + archive + ": " + item.getKey());
                try (var stream = zip.getInputStream(entry)) {
                    if (!Arrays.equals(item.getValue(), stream.readAllBytes())) {
                        throw new IOException("Altered notice: " + archive + ": " + item.getKey());
                    }
                }
            }
        }
    }

    static void selfTest() throws IOException {
        Path archive = Files.createTempFile("notice-check-", ".jar");
        try {
            byte[] original = "Copyright original\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
                zip.putNextEntry(new ZipEntry("META-INF/NOTICE"));
                zip.write(original);
                zip.closeEntry();
            }
            verify(archive, Map.of("META-INF/NOTICE", original));
            for (var invalid : List.of(Map.of("META-INF/LICENSE", original),
                    Map.of("META-INF/NOTICE", new byte[0]))) {
                boolean rejected = false;
                try { verify(archive, invalid); } catch (IOException expected) { rejected = true; }
                if (!rejected) throw new AssertionError("Invalid archive accepted: " + invalid.keySet());
            }
        } finally {
            Files.deleteIfExists(archive);
        }
        System.out.println("Notice checker self-test passed (unchanged, missing and altered notices).");
    }

    /** The reactor version declared by the root POM, for example 5.0.0 or 5.0.1-SNAPSHOT. */
    static String projectVersion(Path root) throws IOException {
        String pom = Files.readString(root.resolve("pom.xml"));
        Matcher m = Pattern.compile("<artifactId>errai-jakarta-build</artifactId>\\s*<version>([^<]+)</version>").matcher(pom);
        if (!m.find()) throw new IOException("No errai-jakarta-build version in " + root.resolve("pom.xml"));
        return m.group(1).trim();
    }

    public static void main(String[] args) throws IOException {
        selfTest();
        Path root = Path.of(args.length == 0 ? "." : args[0]).toAbsolutePath().normalize();
        verifyOriginals(root);
        Map<String, byte[]> common = new TreeMap<>();
        addFiles(common, root, "META-INF/third-party-notices/");
        for (String name : List.of("LICENSE", "NOTICE")) {
            common.remove("META-INF/third-party-notices/" + name);
            common.put("META-INF/" + name, Files.readAllBytes(root.resolve(name)));
        }
        String version = projectVersion(root);
        String binaryName = ".+-" + Pattern.quote(version) + "\\.jar";
        List<Path> binaries;
        try (var paths = Files.walk(root)) {
            binaries = paths.filter(p -> p.getParent() != null && p.getParent().endsWith("target"))
                    .filter(p -> p.getFileName().toString().matches(binaryName))
                    .sorted().toList();
        }
        if (binaries.isEmpty()) throw new IOException("No built " + version + " JARs found; run mvn verify first.");
        for (Path binary : binaries) {
            Map<String, byte[]> expected = new TreeMap<>(common);
            addFiles(expected, binary.getParent().resolve("generated-sources/upstream"), "META-INF/upstream-notices/");
            Path source = binary.resolveSibling(binary.getFileName().toString().replaceFirst("\\.jar$", "-sources.jar"));
            verify(binary, expected);
            verify(source, expected);
            System.out.println("Verified binary and source notices: " + root.relativize(binary));
        }
        System.out.println("Notice verification passed: " + binaries.size() * 2 + " archives.");
    }
}
