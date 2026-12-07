package javax.enterprise.event;
import java.lang.annotation.Annotation;

public interface Event<T> {
  void fire(T event);
  Event<T> select(Annotation... qualifiers);
  <U extends T> Event<U> select(Class<U> subtype, Annotation... qualifiers);
}
