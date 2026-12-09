/*
 * GWT copy of the string constants of jakarta.ws.rs.core.MediaType
 * (Jakarta RESTful Web Services 3.1). The browser has no MediaType
 * instances, such as APPLICATION_JSON_TYPE, or parsing.
 */
package jakarta.ws.rs.core;

public class MediaType {
  public static final String CHARSET_PARAMETER = "charset";
  public static final String MEDIA_TYPE_WILDCARD = "*";
  public static final String WILDCARD = "*/*";
  public static final String APPLICATION_XML = "application/xml";
  public static final String APPLICATION_ATOM_XML = "application/atom+xml";
  public static final String APPLICATION_XHTML_XML = "application/xhtml+xml";
  public static final String APPLICATION_SVG_XML = "application/svg+xml";
  public static final String APPLICATION_JSON = "application/json";
  public static final String APPLICATION_FORM_URLENCODED = "application/x-www-form-urlencoded";
  public static final String MULTIPART_FORM_DATA = "multipart/form-data";
  public static final String APPLICATION_OCTET_STREAM = "application/octet-stream";
  public static final String TEXT_PLAIN = "text/plain";
  public static final String TEXT_XML = "text/xml";
  public static final String TEXT_HTML = "text/html";
  public static final String SERVER_SENT_EVENTS = "text/event-stream";
  public static final String APPLICATION_JSON_PATCH_JSON = "application/json-patch+json";

  private MediaType() {}
}
