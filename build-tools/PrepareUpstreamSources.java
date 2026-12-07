import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.zip.*;

/** Materializes a checksum-pinned upstream module before translation and local patches. */
class PrepareUpstreamSources {
    static String digest(Path file) throws Exception {
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[65536];
            for (int size; (size = in.read(buffer)) != -1;) hash.update(buffer, 0, size);
        }
        return HexFormat.of().formatHex(hash.digest());
    }

    static void verifyDigest(Path archive, String expected) throws Exception {
        if (!digest(archive).equals(expected)) throw new IOException("Upstream archive checksum mismatch: " + archive);
    }

    static Path safePath(Path root, String relative) throws IOException {
        Path result = root.resolve(relative).normalize();
        if (!result.startsWith(root) || result.equals(root)) throw new IOException("Unsafe archive path: " + relative);
        return result;
    }

    static void clear(Path directory) throws IOException {
        if (!Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    static void unpack(Path archive, String commit, String module, Path destination, Path overrides,
                       String includePrefix, String excludePrefix) throws Exception {
        clear(destination);
        Files.createDirectories(destination);
        String root = "errai-" + commit + "/";
        int sources = 0;
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (var entries = zip.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                String relative = null;
                for (String source : List.of("src/main/java/", "src/main/resources/")) {
                    String prefix = root + module + "/" + source;
                    if (name.startsWith(prefix)) relative = name.substring(prefix.length());
                }
                if (relative != null) {
                    if (!includePrefix.isEmpty() && !relative.startsWith(includePrefix)) continue;
                    if (!excludePrefix.isEmpty()) {
                        boolean excluded = false;
                        for (String prefix : excludePrefix.split(",")) excluded |= relative.startsWith(prefix);
                        if (excluded) continue;
                    }
                    if (relative.endsWith(".java")) sources++;
                    if (Files.isRegularFile(safePath(overrides, relative))
                            || Files.isRegularFile(safePath(overrides.resolveSibling("resources"), relative))) continue;
                } else if (name.startsWith(root) && Path.of(name).getFileName().toString()
                        .matches("(?i)(licen[cs]e|notice|copying|copyright|authors).*")) {
                    relative = "upstream-legal/" + name.substring(root.length());
                } else continue;
                Path output = safePath(destination, relative);
                Files.createDirectories(output.getParent());
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, output, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        if (sources == 0) throw new IOException("No upstream Java sources found for " + module);
        Files.createDirectories(destination.resolve("META-INF"));
        Files.writeString(destination.resolve("META-INF/errai-upstream.properties"),
                "commit=" + commit + "\nsha256=" + digest(archive) + "\nmodule=" + module + "\n");
        System.out.println("Prepared " + sources + " upstream sources from " + module + " at " + commit);
    }

    static void selfTest() throws Exception {
        Path temporary = Files.createTempDirectory("errai-upstream-test-");
        try {
            Path archive = temporary.resolve("sources.zip");
            String commit = "0".repeat(40);
            String prefix = "errai-" + commit + "/";
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
                for (var item : Map.of(
                        prefix + "LICENSE", "Original licence\r\n",
                        prefix + "sample/src/main/java/pkg/Widget.java", "upstream",
                        prefix + "sample/src/main/java/pkg/Other.java", "other",
                        prefix + "sample/src/main/resources/pkg/Widget.gwt.xml", "module",
                        prefix + "sample/src/main/resources/pkg/local.properties", "upstream setting").entrySet()) {
                    zip.putNextEntry(new ZipEntry(item.getKey()));
                    zip.write(item.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            verifyDigest(archive, digest(archive));
            try { verifyDigest(archive, "0".repeat(64)); throw new AssertionError("Bad checksum accepted"); }
            catch (IOException expected) { /* expected */ }
            Path destination = temporary.resolve("generated");
            Path overrides = temporary.resolve("src/main/java");
            Files.createDirectories(overrides.resolve("pkg"));
            Files.writeString(overrides.resolve("pkg/Widget.java"), "local override");
            Files.createDirectories(overrides.resolveSibling("resources/pkg"));
            Files.writeString(overrides.resolveSibling("resources/pkg/local.properties"), "local setting");
            Files.createDirectories(destination);
            Files.writeString(destination.resolve("stale.java"), "stale");
            unpack(archive, commit, "sample", destination, overrides, "", "");
            if (Files.exists(destination.resolve("stale.java"))
                    || Files.exists(destination.resolve("pkg/Widget.java"))
                    || Files.exists(destination.resolve("pkg/local.properties"))) throw new AssertionError("Stale/overridden input copied");
            if (!Files.readString(destination.resolve("pkg/Other.java")).equals("other")) throw new AssertionError("Source missing");
            if (!Files.readString(destination.resolve("pkg/Widget.gwt.xml")).equals("module")) throw new AssertionError("Resource missing");
            if (!Files.readString(destination.resolve("upstream-legal/LICENSE")).equals("Original licence\r\n")) throw new AssertionError("Notice changed");
            String provenance = Files.readString(destination.resolve("META-INF/errai-upstream.properties"));
            if (!provenance.contains(digest(archive)) || !provenance.contains(commit)) throw new AssertionError("Provenance missing");
            unpack(archive, commit, "sample", destination, overrides, "pkg/", "pkg/Widget");
            if (Files.exists(destination.resolve("pkg/Widget.gwt.xml"))) throw new AssertionError("Exclusion ignored");
            try { safePath(destination, "../../escape"); throw new AssertionError("Traversal accepted"); }
            catch (IOException expected) { /* expected */ }
            try { unpack(archive, commit, "missing", destination, overrides, "", ""); throw new AssertionError("Missing module accepted"); }
            catch (IOException expected) { /* expected */ }
            System.out.println("Pinned-source tests passed: sources, resources, overrides, stale removal, notices, provenance, checksums, exclusions, traversal, missing modules.");
        } finally { clear(temporary); }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) { selfTest(); return; }
        if (args.length != 2) throw new IllegalArgumentException("Usage: PrepareUpstreamSources.java <repository> <module>");
        Path root = Path.of(args[0]).toAbsolutePath().normalize();
        Path moduleRoot = Path.of(args[1]).toAbsolutePath().normalize();
        Properties pin = new Properties();
        try (var in = Files.newInputStream(root.resolve("build-tools/upstream.properties"))) { pin.load(in); }
        String commit = pin.getProperty("commit");
        String checksum = pin.getProperty("sha256");
        if (!commit.matches("[0-9a-f]{40}") || !checksum.matches("[0-9a-f]{64}"))
            throw new IOException("Invalid upstream pin");
        String key = moduleRoot.getFileName().toString();
        String module = pin.getProperty(key);
        if (module == null) throw new IOException("No pinned upstream mapping for " + key);
        Path cache = root.resolve("target/upstream-cache");
        Files.createDirectories(cache);
        Path archive = cache.resolve(commit + ".zip");
        try (var channel = FileChannel.open(cache.resolve("download.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            if (!Files.exists(archive)) {
                Path temporary = Files.createTempFile(cache, "download-", ".zip");
                try {
                    HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30))
                            .followRedirects(HttpClient.Redirect.NORMAL).build();
                    var response = client.send(HttpRequest.newBuilder(URI.create(
                            "https://codeload.github.com/errai/errai/zip/" + commit))
                            .timeout(Duration.ofMinutes(3)).GET().build(), HttpResponse.BodyHandlers.ofFile(temporary));
                    if (response.statusCode() != 200) throw new IOException("Upstream download HTTP " + response.statusCode());
                    verifyDigest(temporary, checksum);
                    Files.move(temporary, archive, StandardCopyOption.ATOMIC_MOVE);
                } finally { Files.deleteIfExists(temporary); }
            }
            verifyDigest(archive, checksum);
        }
        unpack(archive, commit, module, moduleRoot.resolve("target/generated-sources/upstream"),
                moduleRoot.resolve("src/main/java"), pin.getProperty(key + ".include", ""),
                pin.getProperty(key + ".exclude", ""));
    }
}
