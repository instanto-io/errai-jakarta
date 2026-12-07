import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Verifies the browser DOM sources in the actual published archives, not target/classes. */
class VerifyGwtDomSources {
    private static final String MODULE = "org/w3c/dom/Dom.gwt.xml";
    private static final String PREFIX = "org/w3c/dom/super/org/w3c/dom/";
    private static final List<String> TYPES = List.of(
            "Element", "Node", "Document", "NodeList", "NamedNodeMap", "Attr",
            "DOMException", "TypeInfo", "UserDataHandler", "Text", "DOMImplementation",
            "events/Event", "css/CSSStyleDeclaration", "html/HTMLElement", "svg/SVGElement");

    static void verify(Path archive) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            String module = read(zip, MODULE);
            if (!module.matches("(?s).*<super-source\\s+path=[\"']super[\"']\\s*/>.*")) {
                throw new IOException(archive + ": missing DOM super-source declaration");
            }
            for (String type : TYPES) read(zip, PREFIX + type + ".java");
            for (var entries = zip.entries(); entries.hasMoreElements();) {
                String name = entries.nextElement().getName();
                if (name.endsWith(".java") && (name.startsWith(PREFIX + "bootstrap/")
                        || name.startsWith(PREFIX + "ls/"))) {
                    throw new IOException(archive + ": JVM-only DOM source exposed to GWT: " + name);
                }
            }
        }
        System.out.println("GWT DOM sources verified: " + archive);
    }

    private static String read(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null || entry.isDirectory()) {
            throw new IOException(zip.getName() + ": missing GWT DOM resource " + name);
        }
        try (var stream = zip.getInputStream(entry)) {
            String value = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            if (value.isBlank()) throw new IOException(zip.getName() + ": empty resource " + name);
            return value;
        }
    }

    private static void fixture(Path archive, String omit, boolean badModule) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            if (!MODULE.equals(omit)) {
                zip.putNextEntry(new ZipEntry(MODULE));
                zip.write((badModule ? "<module/>" : "<module><super-source path=\"super\"/></module>")
                        .getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            for (String type : TYPES) {
                String name = PREFIX + type + ".java";
                if (name.equals(omit)) continue;
                zip.putNextEntry(new ZipEntry(name));
                zip.write("/* source fixture */".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
    }

    private static void rejects(Path archive) throws IOException {
        try { verify(archive); }
        catch (IOException expected) { return; }
        throw new AssertionError("Accepted incomplete DOM archive: " + archive);
    }

    private static void selfTest() throws IOException {
        Path archive = Files.createTempFile("gwt-dom-sources-", ".jar");
        try {
            fixture(archive, "", false);
            verify(archive);
            fixture(archive, MODULE, false);
            rejects(archive);
            fixture(archive, "", true);
            rejects(archive);
            for (String type : TYPES) {
                fixture(archive, PREFIX + type + ".java", false);
                rejects(archive);
            }
            for (String pkg : List.of("bootstrap", "ls")) {
                fixture(archive, "", false);
                try (var fs = java.nio.file.FileSystems.newFileSystem(archive)) {
                    Path forbidden = fs.getPath(PREFIX + pkg + "/ServerOnly.java");
                    Files.createDirectories(forbidden.getParent());
                    Files.writeString(forbidden, "/* JVM-only fixture */");
                }
                rejects(archive);
            }
            System.out.println("GWT DOM verifier self-tests passed (omissions and JVM-only packages).");
        } finally { Files.deleteIfExists(archive); }
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--self-test")) selfTest();
        else if (args.length == 0) throw new IllegalArgumentException("Supply binary and source JAR paths");
        else for (String arg : args) verify(Path.of(arg));
    }
}
