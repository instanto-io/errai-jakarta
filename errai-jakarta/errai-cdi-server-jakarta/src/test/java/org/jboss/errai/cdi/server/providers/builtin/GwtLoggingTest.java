package org.jboss.errai.cdi.server.providers.builtin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class GwtLoggingTest {
  @Test
  public void browserLoggingStillCompilesWithGwt() throws Exception {
    Path output = Path.of("target", "logging-gwt-smoke").toAbsolutePath();
    Files.createDirectories(output);
    Path log = output.resolve("compile.log");
    Process compiler = new ProcessBuilder(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-Xmx1024m", "-cp", System.getProperty("java.class.path"),
        "com.google.gwt.dev.Compiler", "-localWorkers", "1", "-draftCompile",
        "-war", output.resolve("war").toString(), "integration.LoggingSmoke")
        .redirectErrorStream(true).redirectOutput(log.toFile()).start();
    try {
      assertTrue("GWT compilation timed out: " + log, compiler.waitFor(180, TimeUnit.SECONDS));
      assertEquals(Files.readString(log), 0, compiler.exitValue());
      assertTrue(Files.isRegularFile(output.resolve("war/loggingSmoke/loggingSmoke.nocache.js")));
      Files.writeString(output.resolve("war/index.html"),
          "<!doctype html><html><head><meta charset=\"utf-8\">"
          + "<title>Upstream browser logging smoke test</title></head>"
          + "<body data-logging-smoke=\"pending\">Waiting for GWT..."
          + "<script src=\"loggingSmoke/loggingSmoke.nocache.js\"></script></body></html>");
    } finally {
      if (compiler.isAlive()) compiler.destroyForcibly();
    }
  }
}
