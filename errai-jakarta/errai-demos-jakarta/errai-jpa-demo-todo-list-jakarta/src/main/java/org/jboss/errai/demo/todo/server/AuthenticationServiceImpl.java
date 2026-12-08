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

package org.jboss.errai.demo.todo.server;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import org.jboss.errai.bus.server.annotations.Service;
import org.jboss.errai.demo.todo.shared.TodoListUser;
import org.jboss.errai.security.shared.api.identity.User;
import org.jboss.errai.security.shared.exception.AlreadyLoggedInException;
import org.jboss.errai.security.shared.exception.FailedAuthenticationException;
import org.jboss.errai.security.shared.service.AuthenticationService;

@Stateless @Service
public class AuthenticationServiceImpl implements AuthenticationService {

  @Inject private SignedInUser signedInUser;
  @Inject private EntityManager entityManager;

  @TransactionAttribute(TransactionAttributeType.REQUIRED)
  @Override
  public User login(String username, String password) {
    if (signedInUser.isSignedIn()) {
      throw new AlreadyLoggedInException("Already logged in as " + signedInUser.getLoginName());
    }

    final String loginName = username == null ? "" : username.trim().toLowerCase();
    final UserCredential credential = entityManager.find(UserCredential.class, loginName);
    if (credential == null || password == null || !credential.matches(password)) {
      throw new FailedAuthenticationException();
    }

    signedInUser.setLoginName(loginName);
    return lookupTodoListUser(loginName);
  }

  @Override
  public boolean isLoggedIn() {
    return signedInUser.isSignedIn();
  }

  @Override
  public void logout() {
    signedInUser.setLoginName(null);
  }

  @TransactionAttribute(TransactionAttributeType.REQUIRED)
  @Override
  public User getUser() {
    if (signedInUser.isSignedIn()) {
      return lookupTodoListUser(signedInUser.getLoginName());
    }
    else {
      return User.ANONYMOUS;
    }
  }

  private TodoListUser lookupTodoListUser(String email) {
      final TodoListUser todoListUser = entityManager
              .createNamedQuery("userByEmail", TodoListUser.class)
              .setParameter("email", email)
              .getSingleResult();

      return todoListUser;
  }
}
