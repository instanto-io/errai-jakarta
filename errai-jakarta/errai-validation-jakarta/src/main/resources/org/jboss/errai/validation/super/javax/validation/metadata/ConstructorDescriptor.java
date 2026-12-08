package javax.validation.metadata;

/**
 * Minimal GWT-facing stub for the Bean Validation 1.1 API surface.
 *
 * GWT compiles client code against Bean Validation 1.0, which has no method
 * or constructor metadata. Errai's client validators do not support them, but
 * NoopValidator names this type, so GWT needs it to exist.
 */
public interface ConstructorDescriptor {
}
