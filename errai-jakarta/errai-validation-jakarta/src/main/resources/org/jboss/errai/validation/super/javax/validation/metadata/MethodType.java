package javax.validation.metadata;

/**
 * Minimal GWT-facing stub for the Bean Validation 1.1 API surface.
 *
 * GWT compiles client code against Bean Validation 1.0, which has no method
 * metadata. Errai's client validators do not support method validation, but
 * NoopValidator names this type, so GWT needs it to exist.
 */
public enum MethodType {
  GETTER,
  NON_GETTER
}
