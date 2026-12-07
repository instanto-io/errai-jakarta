/*
 * Copyright (C) 2012 Red Hat, Inc. and/or its affiliates.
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
 * Original authors: Mike Brock
 */
package org.jboss.errai.config.rebind;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.jboss.errai.codegen.meta.MetaClass;
import org.jboss.errai.codegen.meta.MetaClassCache;
import org.jboss.errai.codegen.meta.MetaClassFactory;
import org.jboss.errai.codegen.meta.impl.gwt.GWTClass;
import org.jboss.errai.codegen.meta.impl.java.JavaReflectionClass;
import org.jboss.errai.common.metadata.RebindUtils;
import org.jboss.errai.common.rebind.CacheStore;
import org.jboss.errai.common.rebind.CacheUtil;

import com.google.gwt.core.ext.GeneratorContext;
import com.google.gwt.core.ext.TreeLogger;
import com.google.gwt.core.ext.typeinfo.JClassType;
import com.google.gwt.core.ext.typeinfo.TypeOracle;

public abstract class MetaClassBridgeUtil {
  private MetaClassBridgeUtil() {
  }

  public synchronized static void populateMetaClassFactoryFromTypeOracle(final GeneratorContext context,
      final TreeLogger logger) {

    final GWTTypeOracleCacheStore tOCache = CacheUtil.getCache(GWTTypeOracleCacheStore.class);

    if (context.equals(tOCache.populatedFrom)) {
      return;
    }

    final TypeOracle typeOracle = context.getTypeOracle();
    final MetaClassCache cache = MetaClassFactory.getMetaClassCache();

    if (typeOracle != null) {
      final Map<String, MetaClass> classesToPush = new HashMap<String, MetaClass>(typeOracle.getTypes().length);
      final Set<String> translatable = new HashSet<String>(RebindUtils.findTranslatablePackages(context));
      translatable.remove("java.lang");
      translatable.remove("java.lang.annotation");
      final Set<String> reloadable = RebindUtils.getReloadablePackageNames(context);

      for (final JClassType type : typeOracle.getTypes()) {
        if (!translatable.contains(type.getPackage().getName())) {
          continue;
        }

        if (type.isAnnotation() != null || type.getQualifiedSourceName().equals("java.lang.annotation.Annotation")) {

          if (!MetaClassFactory.canLoadClass(type.getQualifiedBinaryName())
              && !"javax.annotation.Generated".equals(type.getQualifiedSourceName())) {
            throw new RuntimeException("a new annotation has been introduced (" + type.getQualifiedSourceName() + "); "
                + "you cannot currently introduce new annotations in devmode. Please restart.");
          }

          if (MetaClassFactory.canLoadClass(type.getQualifiedBinaryName())) {
            final MetaClass clazz = JavaReflectionClass
                .newUncachedInstance(MetaClassFactory.loadClass(type.getQualifiedBinaryName()));

            if (isReloadable(clazz, reloadable)) {
              classesToPush.put(clazz.getFullyQualifiedName(), clazz);
            } else if (!cache.isKnownType(clazz.getFullyQualifiedName())) {
              cache.pushCache(clazz);
            }
          }
        } else {
          logger.log(TreeLogger.Type.DEBUG, "Caching translatable type " + type.getQualifiedSourceName());
          final MetaClass clazz = GWTClass.newUncachedInstance(typeOracle, type);

          if (isReloadable(clazz, reloadable)) {
            classesToPush.put(clazz.getFullyQualifiedName(), clazz);
          } else if (!cache.isKnownType(clazz.getFullyQualifiedName())) {
            cache.pushCache(clazz);
          }
        }
      }

      cache.updateCache(classesToPush);
    }
    tOCache.populatedFrom = context;

    CacheUtil.getCache(EnvUtil.EnvironmentConfigCache.class).clear();
  }

  private static boolean isReloadable(final MetaClass clazz, final Set<String> reloadablePacakges) {
    for (final String packageName : reloadablePacakges) {
      if (clazz.getPackageName().startsWith(packageName)) {
        return true;
      }
    }

    return false;
  }

  public static class GWTTypeOracleCacheStore implements CacheStore {
    volatile GeneratorContext populatedFrom;

    @Override
    public void clear() {
      populatedFrom = null;
    }
  }
}
