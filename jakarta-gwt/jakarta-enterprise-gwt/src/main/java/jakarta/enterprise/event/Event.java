package jakarta.enterprise.event;

import java.lang.annotation.Annotation;
import jakarta.enterprise.util.TypeLiteral;

public interface Event<T> {
  void fire(T event);

  Event<T> select(Annotation... qualifiers);

  <U extends T> Event<U> select(Class<U> subtype, Annotation... qualifiers);

  <U extends T> Event<U> select(TypeLiteral<U> subtype, Annotation... qualifiers);

  void fireAsync(T event);

  void fireAsync(T event, NotificationOptions options);
}
