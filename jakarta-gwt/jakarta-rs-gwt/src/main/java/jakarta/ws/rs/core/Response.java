/*
 * Minimal GWT-compatible stub for jakarta.ws.rs.core.Response.
 */
package jakarta.ws.rs.core;

public class Response {
  public enum Status {
    OK(200),
    BAD_REQUEST(400),
    UNAUTHORIZED(401),
    FORBIDDEN(403),
    NOT_FOUND(404),
    INTERNAL_SERVER_ERROR(500);

    private final int statusCode;

    Status(int statusCode) {
      this.statusCode = statusCode;
    }

    public int getStatusCode() {
      return statusCode;
    }
  }

  protected Response() {}
}
