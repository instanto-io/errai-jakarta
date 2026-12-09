/*
 * Copyright (c) 2013 Oracle, Inc. All rights reserved.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v1.0 and Eclipse Distribution License v. 1.0
 * which accompanies this distribution.  The Eclipse Public License is available
 * at http://www.eclipse.org/legal/epl-v10.html and the Eclipse Distribution License
 * is available at http://www.eclipse.org/org/documents/edl-v10.php.
 */

/* Modified for Errai Jakarta: package changed from javax.persistence to jakarta.persistence. */
package jakarta.persistence.criteria;

/**
 * Criteria query for a bulk delete.
 * <p>
 * Errai's client entity manager does not run criteria queries, so this client
 * copy declares only the type.
 *
 * @param <T> the entity type that is the target of the delete
 * @since JPA 2.1
 */
public interface CriteriaDelete<T> {
}
