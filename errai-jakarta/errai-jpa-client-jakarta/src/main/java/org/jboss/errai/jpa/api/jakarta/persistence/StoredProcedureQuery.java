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
package jakarta.persistence;

/**
 * Interface used to control stored procedure query execution.
 * <p>
 * The browser has no stored procedures, so this client copy declares only the
 * type. Errai's client entity manager throws UnsupportedOperationException from
 * every method that would return one.
 *
 * @since JPA 2.1
 */
public interface StoredProcedureQuery extends Query {
}
