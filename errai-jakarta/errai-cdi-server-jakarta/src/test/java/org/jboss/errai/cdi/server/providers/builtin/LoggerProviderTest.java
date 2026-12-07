package org.jboss.errai.cdi.server.providers.builtin;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.spi.Bean;
import jakarta.inject.Inject;
import org.jboss.errai.common.client.api.annotations.NamedLogger;
import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.environment.se.WeldContainer;
import org.junit.Test;
import org.slf4j.Logger;
import static org.junit.Assert.*;

public class LoggerProviderTest {
  @ApplicationScoped
  public static class Consumer {
    @Inject Logger normal;
    @Inject @NamedLogger("integration.named") Logger named;
    public String normalName() { return normal.getName(); }
    public String namedName() { return named.getName(); }
  }

  @Test
  public void serverClasspathContainsOnlyOneSlf4jApi() throws Exception {
    assertEquals(1, java.util.Collections.list(Logger.class.getClassLoader()
        .getResources("org/slf4j/Logger.class")).size());
  }

  @Test
  public void providerHasBeanDefiningScopeForAnnotatedDiscovery() {
    assertTrue(LoggerProvider.class.isAnnotationPresent(ApplicationScoped.class));
  }

  @Test
  public void producesDefaultAndNamedLoggersInWeld() {
    try (WeldContainer container = new Weld().disableDiscovery()
        .addBeanClasses(LoggerProvider.class, Consumer.class).initialize()) {
      Consumer consumer = container.select(Consumer.class).get();
      assertEquals(Consumer.class.getName(), consumer.normalName());
      assertEquals("integration.named", consumer.namedName());
      Bean<?> provider = container.getBeanManager().resolve(
          container.getBeanManager().getBeans(LoggerProvider.class));
      assertEquals(ApplicationScoped.class, provider.getScope());
    }
  }
}
