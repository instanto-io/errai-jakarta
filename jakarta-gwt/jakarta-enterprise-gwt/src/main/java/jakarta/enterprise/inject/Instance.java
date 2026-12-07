package jakarta.enterprise.inject;

import java.lang.annotation.Annotation;
import java.util.Iterator;

import jakarta.enterprise.util.TypeLiteral;
import jakarta.inject.Provider;

public interface Instance<T> extends Iterable<T>, Provider<T> {

  @Override
  T get();

  Instance<T> select(Annotation... qualifiers);

  <U extends T> Instance<U> select(Class<U> subtype, Annotation... qualifiers);

  <U extends T> Instance<U> select(TypeLiteral<U> subtype, Annotation... qualifiers);

  @Override
  Iterator<T> iterator();

  boolean isUnsatisfied();

  boolean isAmbiguous();

  void destroy(T instance);
}
