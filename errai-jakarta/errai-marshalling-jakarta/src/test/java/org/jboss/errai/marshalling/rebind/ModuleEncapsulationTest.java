package org.jboss.errai.marshalling.rebind;

import java.lang.reflect.Proxy;
import java.lang.reflect.InaccessibleObjectException;
import java.util.concurrent.atomic.AtomicInteger;
import org.jboss.errai.codegen.meta.MetaClassFactory;
import org.jboss.errai.marshalling.rebind.api.impl.defaultjava.DefaultJavaDefinitionMapper;
import org.jboss.errai.marshalling.rebind.api.model.MappingDefinition;
import org.junit.Test;
import static org.junit.Assert.*;

public class ModuleEncapsulationTest {
  public static class Value {
    public int value;
  }

  private MappingDefinition map(Class<?> type) {
    DefinitionsFactory definitions = (DefinitionsFactory) Proxy.newProxyInstance(
        DefinitionsFactory.class.getClassLoader(), new Class<?>[]{DefinitionsFactory.class},
        (proxy, method, args) -> {
          switch (method.getName()) {
            case "hasDefinition": return false;
            case "isExposedClass": return true;
            case "mergeDefinition": return null;
            default: throw new AssertionError("Unexpected fixture call: " + method);
          }
        });
    return DefaultJavaDefinitionMapper.map(MetaClassFactory.get(type), definitions);
  }

  @Test
  public void inaccessibleJdkFieldDoesNotAbortDefinitionGeneration() throws Exception {
    try {
      AtomicInteger.class.getDeclaredField("value").setAccessible(true);
      fail("Fixture requires a closed java.util.concurrent.atomic package");
    } catch (InaccessibleObjectException expected) {
      // Establish that this exercises the upstream strong-encapsulation handler.
    }
    assertNotNull(map(AtomicInteger.class));
  }

  @Test
  public void ordinaryApplicationFieldStillHasReadableAndWritableMapping() {
    MappingDefinition result = map(Value.class);
    assertTrue(result.getMemberMappings().stream().anyMatch(
        member -> member.getKey().equals("value") && member.canRead() && member.canWrite()));
  }
}
