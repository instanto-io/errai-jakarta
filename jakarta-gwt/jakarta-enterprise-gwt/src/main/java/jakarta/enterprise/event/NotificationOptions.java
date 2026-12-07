package jakarta.enterprise.event;

public final class NotificationOptions {

  private NotificationOptions() {
  }

  public static NotificationOptions ofExecutor(Object executor) {
    return new NotificationOptions();
  }
}
