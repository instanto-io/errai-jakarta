package javax.enterprise.inject;
import javax.inject.Provider;
import java.lang.annotation.Annotation;
import java.util.Iterator;

public interface Instance<T> extends Iterable<T>, Provider<T> {
  Instance<T> select(Annotation... qualifiers);
  <U extends T> Instance<U> select(Class<U> subtype, Annotation... qualifiers);
  boolean isUnsatisfied();
  boolean isAmbiguous();
  void destroy(T instance);
  @Override
  Iterator<T> iterator();
  @Override
  T get();
}
