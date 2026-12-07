import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;

/** Reports drift from the reviewed upstream source and published snapshot baselines. */
class ReportUpstreamStatus {
    private static final Pattern SHA = Pattern.compile("\\\"sha\\\"\\s*:\\s*\\\"([0-9a-f]{40})\\\"");
    private static final String UPSTREAM_REPOSITORY = "https://github.com/errai/errai";
    private static final String UPSTREAM_API = "https://api.github.com/repos/errai/errai/commits/main";

    record Snapshot(String lastUpdated, String timestamp, String buildNumber) {
        String marker() {
            return lastUpdated + " (" + timestamp + "-" + buildNumber + ")";
        }
    }

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private String get(URI uri, String accept) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMinutes(2))
                .header("Accept", accept)
                .header("User-Agent", "errai-jakarta-upstream-monitor")
                .GET();
        String token = System.getenv("UPSTREAM_GITHUB_TOKEN");
        if (token != null && !token.isBlank()) request.header("Authorization", "Bearer " + token);
        HttpResponse<String> response = client.send(request.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("GET " + uri + " returned HTTP " + response.statusCode());
        }
        return response.body();
    }

    private String currentCommit() throws Exception {
        Matcher matcher = SHA.matcher(get(URI.create(UPSTREAM_API), "application/vnd.github+json"));
        if (!matcher.find()) throw new IOException("GitHub response did not contain a commit SHA");
        return matcher.group(1);
    }

    private Snapshot currentSnapshot(Properties baseline, String version) throws Exception {
        String repository = required(baseline, "repository").replaceAll("/+$", "");
        String groupPath = required(baseline, "groupId").replace('.', '/');
        URI metadata = URI.create(repository + "/" + groupPath + "/"
                + required(baseline, "artifactId") + "/" + version
                + "/maven-metadata.xml");
        String xml = get(metadata, "application/xml");
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Document document = factory.newDocumentBuilder().parse(
                new java.io.ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        return new Snapshot(text(document, "lastUpdated"), text(document, "timestamp"),
                text(document, "buildNumber"));
    }

    private static String text(Document document, String tag) throws IOException {
        var nodes = document.getElementsByTagName(tag);
        if (nodes.getLength() == 0 || nodes.item(0).getTextContent().isBlank()) {
            throw new IOException("Snapshot metadata has no " + tag);
        }
        return nodes.item(0).getTextContent().trim();
    }

    private static Properties load(Path path) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        }
        return properties;
    }

    private static String required(Properties properties, String key) throws IOException {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) throw new IOException("Missing property " + key);
        return value.trim();
    }

    private static Snapshot snapshot(Properties properties) throws IOException {
        return new Snapshot(required(properties, "lastUpdated"), required(properties, "timestamp"),
                required(properties, "buildNumber"));
    }

    private static String pomProperty(Path pom, String name) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Document document = factory.newDocumentBuilder().parse(pom.toFile());
        var nodes = document.getElementsByTagName(name);
        if (nodes.getLength() != 1 || nodes.item(0).getTextContent().isBlank()) {
            throw new IOException("Expected one non-empty POM property " + name);
        }
        return nodes.item(0).getTextContent().trim();
    }

    private static String yesNo(boolean value) {
        return value ? "YES" : "NO";
    }

    private static String failureSummary(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null) cause = cause.getCause();
        String message = cause.getMessage();
        return cause.getClass().getSimpleName()
                + (message == null || message.isBlank() ? "" : ": " + message);
    }

    static String report(String pinnedCommit, String currentCommit, String version,
                         String coordinate, Snapshot baseline, Snapshot current, Instant generated) {
        boolean sourceChanged = !pinnedCommit.equals(currentCommit);
        boolean snapshotChanged = !baseline.equals(current);
        String compare = UPSTREAM_REPOSITORY + "/compare/" + pinnedCommit + "..." + currentCommit;
        return "# Upstream Errai status\n\n"
                + "Generated: `" + generated + "`\n\n"
                + "## Summary\n\n"
                + "| Check | Reviewed baseline | Current upstream | Changed |\n"
                + "| --- | --- | --- | --- |\n"
                + "| Source on `main` | `" + pinnedCommit + "` | `" + currentCommit + "` | **"
                + yesNo(sourceChanged) + "** |\n"
                + "| Published `" + version + "` marker | `" + baseline.marker() + "` | `"
                + current.marker() + "` | **" + yesNo(snapshotChanged) + "** |\n\n"
                + "Monitored snapshot coordinate: `" + coordinate + "`\n\n"
                + (sourceChanged ? "[Review upstream source changes](" + compare + ")\n\n"
                        : "The pinned source commit still matches upstream `main`.\n\n")
                + (snapshotChanged
                        ? "A newer or replaced upstream snapshot was detected. Review it before updating the checked-in baseline.\n"
                        : "The published upstream snapshot marker has not changed.\n");
    }

    private void run(Path repositoryRoot, Path outputDirectory) throws Exception {
        Properties source = load(repositoryRoot.resolve("build-tools/upstream.properties"));
        Properties baselineProperties = load(repositoryRoot.resolve("build-tools/upstream-snapshot.properties"));
        String pinnedCommit = required(source, "commit");
        String version = pomProperty(repositoryRoot.resolve("pom.xml"), "upstream.errai.version");
        String coordinate = required(baselineProperties, "groupId") + ":"
                + required(baselineProperties, "artifactId") + ":" + version;
        String currentCommit = currentCommit();
        Snapshot baseline = snapshot(baselineProperties);
        Snapshot current = currentSnapshot(baselineProperties, version);
        String report = report(pinnedCommit, currentCommit, version, coordinate,
                baseline, current, Instant.now());
        Files.createDirectories(outputDirectory);
        Files.writeString(outputDirectory.resolve("upstream-status.md"), report, StandardCharsets.UTF_8);
        Files.writeString(outputDirectory.resolve("upstream-status.properties"),
                "sourceChanged=" + !pinnedCommit.equals(currentCommit) + "\n"
                        + "snapshotChanged=" + !baseline.equals(current) + "\n"
                        + "pinnedCommit=" + pinnedCommit + "\n"
                        + "currentCommit=" + currentCommit + "\n"
                        + "baselineSnapshot=" + baseline.marker() + "\n"
                        + "currentSnapshot=" + current.marker() + "\n",
                StandardCharsets.UTF_8);
        System.out.println(report);
    }

    private static void selfTest() {
        Snapshot oldSnapshot = new Snapshot("20260101010101", "20260101.010101", "1");
        Snapshot newSnapshot = new Snapshot("20260102020202", "20260102.020202", "2");
        String same = report("a".repeat(40), "a".repeat(40), "5.0.0-SNAPSHOT",
                "org.jboss.errai:errai-parent:5.0.0-SNAPSHOT", oldSnapshot, oldSnapshot, Instant.EPOCH);
        if (!same.contains("| Source on `main`") || !same.contains("**NO**")) {
            throw new AssertionError("Unchanged report is incomplete");
        }
        String changed = report("a".repeat(40), "b".repeat(40), "5.0.0-SNAPSHOT",
                "org.jboss.errai:errai-parent:5.0.0-SNAPSHOT", oldSnapshot, newSnapshot, Instant.EPOCH);
        if (!changed.contains("**YES**") || !changed.contains("/compare/")) {
            throw new AssertionError("Changed report is incomplete");
        }
        System.out.println("Upstream status reporter self-test passed");
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        if (args.length < 1 || args.length > 2) {
            throw new IllegalArgumentException(
                    "Usage: ReportUpstreamStatus.java <repository> [output-directory]");
        }
        Path root = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = args.length == 2 ? Path.of(args[1]).toAbsolutePath().normalize()
                : root.resolve("target/upstream-status");
        try {
            new ReportUpstreamStatus().run(root, output);
        }
        catch (Exception failure) {
            Files.createDirectories(output);
            Files.writeString(output.resolve("upstream-status.md"),
                    "# Upstream Errai status\n\n"
                            + "Generated: `" + Instant.now() + "`\n\n"
                            + "**CHECK FAILED:** `"
                            + failureSummary(failure).replace("`", "'") + "`\n",
                    StandardCharsets.UTF_8);
            throw failure;
        }
    }
}
