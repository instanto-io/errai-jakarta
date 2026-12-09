/* Modified for Errai Jakarta from Errai 5.0.0.Final. */
package org.jboss.errai.enterprise.client.cdi;

import org.jboss.errai.enterprise.client.cdi.api.CDI;
import org.jboss.errai.ioc.client.api.ContextualTypeProvider;
import org.jboss.errai.ioc.client.api.IOCProvider;

import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.NotificationOptions;
import jakarta.enterprise.util.TypeLiteral;
import jakarta.inject.Singleton;
import java.lang.annotation.Annotation;

@IOCProvider
@Singleton
public class EventProvider implements ContextualTypeProvider<Event> {

  @Override
  public Event provide(final Class<?>[] typeargs, final Annotation[] qualifiers) {
    final Class<?> eventType = (typeargs.length == 1 ? typeargs[0] : Object.class);
    return new EventImpl(eventType, qualifiers);
  }

  private static class EventImpl implements Event<Object> {
    private final Class<?> eventType;
    private final Annotation[] qualifiers;

    private EventImpl(final Class<?> eventType, final Annotation[] qualifiers) {
      this.eventType = eventType;
      this.qualifiers = qualifiers;
    }

    @Override
    public void fire(final Object event) {
      if (event != null) {
        CDI.fireEvent(event, qualifiers);
      }
    }

    @Override
    public void fireAsync(final Object event) {
      fire(event);
    }

    @Override
    public void fireAsync(final Object event, final NotificationOptions options) {
      fire(event);
    }

    @Override
    public Event<Object> select(final Annotation... qualifiers) {
      if (qualifiers == null) {
        return this;
      }
      return new EventImpl(eventType, concat(this.qualifiers, qualifiers));
    }

    @SuppressWarnings("unchecked")
    @Override
    public <U> Event<U> select(final Class<U> subtype, final Annotation... qualifiers) {
      return (Event<U>) new EventImpl(subtype, concat(this.qualifiers, qualifiers));
    }

    @Override
    public <U> Event<U> select(final TypeLiteral<U> subtype, final Annotation... qualifiers) {
      throw new UnsupportedOperationException("TypeLiteral-based select is not supported in Errai client Event");
    }

    private static Annotation[] concat(final Annotation[] a, final Annotation[] b) {
      if (a == null) {
        return b;
      }
      if (b == null) {
        return a;
      }
      final Annotation[] merged = new Annotation[a.length + b.length];
      System.arraycopy(a, 0, merged, 0, a.length);
      System.arraycopy(b, 0, merged, a.length, b.length);
      return merged;
    }
  }
}
