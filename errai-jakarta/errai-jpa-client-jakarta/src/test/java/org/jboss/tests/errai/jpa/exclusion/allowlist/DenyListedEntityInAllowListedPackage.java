/*
 * Copyright (C) 2015 Red Hat, Inc. and/or its affiliates.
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

/* Modified for Errai Jakarta from Errai 5.0.0.Final. */
package org.jboss.tests.errai.jpa.exclusion.allowlist;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.jboss.errai.ioc.client.api.TestOnly;

/**
 * @author Divya Dadlani <ddadlani@redhat.com>
 */
@TestOnly @Entity
public class DenyListedEntityInAllowListedPackage {

  @GeneratedValue
  @Id
  private long id;

  public long getId() {
    return id;
  }

  public void setId(long id) {
    this.id = id;
  }

  public DenyListedEntityInAllowListedPackage(){

  }
}
