/*
 * Copyright (C) 2014 Red Hat, Inc. and/or its affiliates.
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

/* Modified for Errai Jakarta compatibility relative to Errai 4.18.0.Final.
 * Original authors: Max Barkley <mbarkley@redhat.com>; edewit@redhat.com
 */
package org.jboss.errai.security.server;

import java.lang.reflect.Modifier;

import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.spi.Extension;
import jakarta.enterprise.inject.spi.ProcessAnnotatedType;
import jakarta.enterprise.util.AnnotationLiteral;
import jakarta.interceptor.Interceptor;

import org.jboss.errai.security.shared.api.RequiredRolesProvider;
import org.jboss.errai.security.shared.api.annotation.RestrictedAccess;

/** Activates server interception for restrictions declared on inherited contracts. */
public class SecurityAnnotationExtension implements Extension {

  // Interface-only policies require observing otherwise unannotated bean types.
  public <T> void propagateRestrictions(@Observes ProcessAnnotatedType<T> event) {
    final Class<T> beanClass = event.getAnnotatedType().getJavaClass();
    if (beanClass.isInterface() || event.getAnnotatedType().isAnnotationPresent(Interceptor.class)) {
      return;
    }
    event.configureAnnotatedType().filterMethods(method -> {
      final int modifiers = method.getJavaMember().getModifiers();
      return !Modifier.isStatic(modifiers) && !Modifier.isPrivate(modifiers)
              && !method.isAnnotationPresent(RestrictedAccess.class)
              && !RestrictedAccessResolver.resolve(beanClass, method.getJavaMember()).isEmpty();
    }).forEach(method -> method.add(Binding.INSTANCE));
  }

  // Members are @Nonbinding. Retain the original policies in the resolver rather
  // than replacing several interface policies with whichever one CDI sees first.
  private static final class Binding extends AnnotationLiteral<RestrictedAccess> implements RestrictedAccess {
    private static final long serialVersionUID = 1L;
    private static final Binding INSTANCE = new Binding();

    @Override
    public String[] roles() {
      return new String[0];
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<? extends RequiredRolesProvider>[] providers() {
      return new Class[0];
    }
  }
}
