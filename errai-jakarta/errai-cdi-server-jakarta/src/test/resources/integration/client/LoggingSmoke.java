package integration.client;

import com.google.gwt.core.client.EntryPoint;
import com.google.gwt.dom.client.Document;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.jboss.errai.common.client.logging.LoggingHandlerConfigurator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingSmoke implements EntryPoint {
  private LogRecord lastRecord;

  public void onModuleLoad() {
    try {
      check(LoggingHandlerConfigurator.get() != null, "Errai logging initialization");
      java.util.logging.Logger jul = java.util.logging.Logger.getLogger("integration.browser");
      jul.setUseParentHandlers(false);
      jul.setLevel(Level.ALL);
      Handler capture = new Handler() {
        public void publish(LogRecord record) { lastRecord = record; }
        public void flush() { }
        public void close() { }
      };
      jul.addHandler(capture);
      try {
        Logger logger = LoggerFactory.getLogger("integration.browser");
        check("integration.browser".equals(logger.getName()), "logger name");
        check(logger.isInfoEnabled(), "INFO logging enabled in fixture");
        logger.info("Hello {} {}", "browser", 42);
        check(lastRecord != null && "Hello browser 42".equals(lastRecord.getMessage()),
            "placeholder formatting: " + (lastRecord == null ? "no log record" : lastRecord.getMessage()));
        RuntimeException failure = new RuntimeException("test exception");
        logger.error("Failure", failure);
        check(lastRecord.getThrown() == failure, "exception propagation");
        Document.get().getBody().setAttribute("data-logging-smoke", "passed");
        Document.get().getBody().setInnerText("PASS: upstream Errai logging initialized; logger name, formatting and exception propagation verified.");
      } finally {
        jul.removeHandler(capture);
      }
    } catch (Throwable failure) {
      Document.get().getBody().setAttribute("data-logging-smoke", "failed");
      Document.get().getBody().setInnerText("FAIL: " + failure);
      throw new RuntimeException(failure);
    }
  }

  private static void check(boolean condition, String contract) {
    if (!condition) throw new AssertionError(contract);
  }
}
