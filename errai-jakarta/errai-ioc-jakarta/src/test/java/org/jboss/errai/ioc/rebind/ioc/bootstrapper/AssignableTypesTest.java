package org.jboss.errai.ioc.rebind.ioc.bootstrapper;

import java.lang.reflect.Proxy;
import java.util.Optional;
import org.jboss.errai.codegen.Context;
import org.jboss.errai.codegen.meta.MetaClassFactory;
import org.jboss.errai.ioc.rebind.ioc.graph.api.Injectable;
import org.junit.Test;
import static org.junit.Assert.*;

public class AssignableTypesTest {
  private String generatedTypes(Class<?> type) {
    Injectable injectable = (Injectable) Proxy.newProxyInstance(
        Injectable.class.getClassLoader(), new Class<?>[]{Injectable.class},
        (proxy, method, args) -> {
          if (method.getName().equals("getAnnotatedObject")) return Optional.empty();
          if (method.getName().equals("getInjectedType")) return MetaClassFactory.get(type);
          throw new AssertionError("Unexpected fixture call: " + method);
        });
    return AbstractBodyGenerator.getAssignableTypesArrayStmt(injectable).generate(Context.create());
  }

  @Test
  public void stringOmitsJdkConstantInterfacesButRetainsEmulatedTypes() {
    String source = generatedTypes(String.class);
    assertFalse(source, source.contains("Constable"));
    assertFalse(source, source.contains("ConstantDesc"));
    assertTrue(source, source.contains("String.class"));
    assertTrue(source, source.contains("CharSequence.class"));
    assertTrue(source, source.contains("Object.class"));
  }

  @Test
  public void integerRetainsNumberAndComparable() {
    String source = generatedTypes(Integer.class);
    assertFalse(source, source.contains("Constable"));
    assertTrue(source, source.contains("Integer.class"));
    assertTrue(source, source.contains("Number.class"));
    assertTrue(source, source.contains("Comparable.class"));
  }
}
