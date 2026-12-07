/*
 * Copyright (C) 2026 Errai Jakarta contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.jboss.errai.security.server;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Array;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.jboss.errai.security.shared.api.annotation.RestrictedAccess;

/** Shared policy lookup for CDI activation and runtime authorization. */
final class RestrictedAccessResolver {
  private RestrictedAccessResolver() {
  }

  static Collection<RestrictedAccess> resolve(Class<?> beanClass, Method invokedMethod) {
    final Map<Class<?>, Map<TypeVariable<?>, Type>> hierarchy = new LinkedHashMap<>();
    collectTypes(beanClass, Collections.emptyMap(), hierarchy);
    final Class<?>[] signature = parameters(invokedMethod, hierarchy);
    final Set<RestrictedAccess> restrictions = new LinkedHashSet<>();
    for (Class<?> type : hierarchy.keySet()) {
      if (!type.isInterface()) {
        add(type, restrictions);
      }
      // getMethods includes inherited interface methods: a restriction on a child
      // interface also covers the contract it inherits, but not unrelated methods.
      for (Method candidate : type.isInterface() ? type.getMethods() : type.getDeclaredMethods()) {
        if (!Modifier.isStatic(candidate.getModifiers()) && !Modifier.isPrivate(candidate.getModifiers())
                && candidate.getName().equals(invokedMethod.getName())
                && Arrays.equals(signature, parameters(candidate, hierarchy))) {
          add(candidate, restrictions);
          if (type.isInterface()) {
            add(type, restrictions);
          }
        }
      }
    }
    return restrictions;
  }

  private static void add(AnnotatedElement element, Set<RestrictedAccess> restrictions) {
    final RestrictedAccess restriction = element.getAnnotation(RestrictedAccess.class);
    if (restriction != null) {
      restrictions.add(restriction);
    }
  }

  private static void collectTypes(Type type, Map<TypeVariable<?>, Type> inherited,
          Map<Class<?>, Map<TypeVariable<?>, Type>> hierarchy) {
    if (type == null) {
      return;
    }
    final Class<?> raw = type instanceof ParameterizedType
            ? (Class<?>) ((ParameterizedType) type).getRawType() : (Class<?>) type;
    if (hierarchy.containsKey(raw)) {
      return;
    }
    final Map<TypeVariable<?>, Type> bindings = new LinkedHashMap<>(inherited);
    if (type instanceof ParameterizedType) {
      final Type[] arguments = ((ParameterizedType) type).getActualTypeArguments();
      final TypeVariable<?>[] variables = raw.getTypeParameters();
      for (int i = 0; i < variables.length; i++) {
        bindings.put(variables[i], substitute(arguments[i], inherited));
      }
    }
    hierarchy.put(raw, bindings);
    // Container proxies can repeat interfaces as raw types. Prefer the actual
    // superclass contract so those copies do not erase its generic bindings.
    collectTypes(raw.getGenericSuperclass(), bindings, hierarchy);
    for (Type parent : raw.getGenericInterfaces()) {
      collectTypes(parent, bindings, hierarchy);
    }
  }

  private static Class<?>[] parameters(Method method, Map<Class<?>, Map<TypeVariable<?>, Type>> hierarchy) {
    final Type[] types = method.getGenericParameterTypes();
    final Class<?>[] result = new Class<?>[types.length];
    final Map<TypeVariable<?>, Type> bindings = hierarchy.getOrDefault(method.getDeclaringClass(), Collections.emptyMap());
    for (int i = 0; i < types.length; i++) {
      result[i] = erase(types[i], bindings);
    }
    return result;
  }

  private static Type substitute(Type type, Map<TypeVariable<?>, Type> bindings) {
    while (type instanceof TypeVariable<?> && bindings.containsKey(type) && bindings.get(type) != type) {
      type = bindings.get(type);
    }
    return type;
  }

  private static Class<?> erase(Type type, Map<TypeVariable<?>, Type> bindings) {
    type = substitute(type, bindings);
    if (type instanceof Class<?>) {
      return (Class<?>) type;
    }
    if (type instanceof ParameterizedType) {
      return (Class<?>) ((ParameterizedType) type).getRawType();
    }
    if (type instanceof GenericArrayType) {
      return Array.newInstance(erase(((GenericArrayType) type).getGenericComponentType(), bindings), 0).getClass();
    }
    if (type instanceof TypeVariable<?>) {
      return erase(((TypeVariable<?>) type).getBounds()[0], bindings);
    }
    throw new IllegalArgumentException("Cannot resolve security method parameter " + type);
  }
}
