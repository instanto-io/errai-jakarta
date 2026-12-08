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
import org.jboss.errai.demo.todo.shared.RegistrationException;
import org.jboss.errai.demo.todo.shared.SignupService;
import org.jboss.errai.demo.todo.shared.TodoListUser;
import org.jboss.errai.security.shared.service.AuthenticationService;
import org.slf4j.Logger;

@Stateless @Service
public class SignupServiceImpl implements SignupService {

  @Inject private EntityManager entityManager;
  @Inject private AuthenticationService authService;

  @Inject Logger logger;

  @TransactionAttribute(TransactionAttributeType.REQUIRED)
  @Override
  public TodoListUser register(TodoListUser newTodoListUser, String password) throws RegistrationException {
    final String email = newTodoListUser.getEmail().trim().toLowerCase();
    if (entityManager.find(UserCredential.class, email) != null) {
      throw new RegistrationException("A user with email '" + email + "' is already registered");
    }

    //users login with their email address
    newTodoListUser.setLoginName(email);
    newTodoListUser.setEmail(email);

    entityManager.persist(new UserCredential(email, password));

    entityManager.persist(newTodoListUser);
    entityManager.flush();
    entityManager.detach(newTodoListUser);

    logger.info("Saved new user " + newTodoListUser + " (id=" + newTodoListUser.getEmail() + ")");

    return (TodoListUser) authService.login(email, password);
  }

}
