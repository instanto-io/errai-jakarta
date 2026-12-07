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

import static org.junit.Assert.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Dependent;

import org.jboss.errai.security.shared.api.RequiredRolesProvider;
import org.jboss.errai.security.shared.api.Role;
import org.jboss.errai.security.shared.api.RoleImpl;
import org.jboss.errai.security.shared.api.annotation.RestrictedAccess;
import org.jboss.errai.security.shared.api.identity.User;
import org.jboss.errai.security.shared.api.identity.UserImpl;
import org.jboss.errai.security.shared.exception.UnauthenticatedException;
import org.jboss.errai.security.shared.exception.UnauthorizedException;
import org.jboss.errai.security.shared.service.AuthenticationService;
import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.environment.se.WeldContainer;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/** Exercises the actual CDI activation path, not a manually invoked interceptor. */
public class SecurityInterceptionTest {
  private static final AtomicInteger calls = new AtomicInteger();
  private static WeldContainer container;

  @BeforeClass
  public static void startContainer() {
    container = new Weld().disableDiscovery()
            .addExtension(new SecurityAnnotationExtension())
            .addBeanClasses(ServerSecurityRoleInterceptor.class, ServerRequiredRolesExtractorImpl.class,
                    TestAuthentication.class, Services.class, ChildService.class, ClassService.class,
                    GenericService.class, GenericChild.class, OverrideService.class, AuditRoleProvider.class)
            .initialize();
  }

  @AfterClass
  public static void stopContainer() {
    if (container != null) container.close();
  }

  @Before
  public void anonymous() {
    container.select(TestAuthentication.class).get().logout();
    calls.set(0);
  }

  @Test
  public void extensionIsRegisteredInTheArtifact() throws Exception {
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(
            SecurityAnnotationExtension.class.getClassLoader().getResourceAsStream(
                    "META-INF/services/jakarta.enterprise.inject.spi.Extension"), StandardCharsets.UTF_8))) {
      assertTrue(reader.lines().anyMatch(SecurityAnnotationExtension.class.getName()::equals));
    }
  }

  @Test
  public void interfaceTypeRequiresLoginButDoesNotRestrictUnrelatedMethods() {
    Services bean = bean();
    denied(UnauthenticatedException.class, bean::loginOnly);
    bean.publicOperation();
    assertEquals(1, calls.get());
    login();
    bean.loginOnly();
    assertEquals(2, calls.get());
  }

  @Test
  public void interfaceMethodChecksRolesWithoutRestrictingOtherOverloads() {
    Services bean = bean();
    denied(UnauthenticatedException.class, () -> bean.edit("value"));
    bean.edit(42);
    assertEquals(1, calls.get());
    login("reader");
    denied(UnauthorizedException.class, () -> bean.edit("value"));
    login("editor");
    bean.edit("value");
    assertEquals(2, calls.get());
  }

  @Test
  public void rolesFromMultipleInterfacesAndImplementationAreAllRequired() {
    login("editor", "reviewer");
    denied(UnauthorizedException.class, bean()::publish);
    login("editor", "approver");
    denied(UnauthorizedException.class, bean()::publish);
    login("reviewer", "approver");
    denied(UnauthorizedException.class, bean()::publish);
    login("editor", "reviewer", "approver");
    bean().publish();
    assertEquals(1, calls.get());
  }

  @Test
  public void inheritedInterfacesAndSuperclassImplementationsRemainProtected() {
    ChildService bean = container.select(ChildService.class).get();
    denied(UnauthenticatedException.class, bean::inherited);
    login("reader");
    denied(UnauthorizedException.class, bean::inherited);
    login("editor");
    bean.inherited();
    assertEquals(1, calls.get());
  }

  @Test
  public void childInterfaceTypeRestrictionCoversItsInheritedMethods() {
    denied(UnauthenticatedException.class, bean()::childRestricted);
    login();
    denied(UnauthorizedException.class, bean()::childRestricted);
    login("editor");
    bean().childRestricted();
    assertEquals(1, calls.get());
  }

  @Test
  public void directImplementationMethodStillWorks() {
    denied(UnauthenticatedException.class, bean()::direct);
    login();
    denied(UnauthorizedException.class, bean()::direct);
    login("editor");
    bean().direct();
    assertEquals(1, calls.get());
  }

  @Test
  public void classAndMethodRolesAreCumulativeEvenForInheritedMethods() {
    ClassService bean = container.select(ClassService.class).get();
    login("editor");
    denied(UnauthorizedException.class, bean::classRestricted);
    login("reviewer");
    denied(UnauthorizedException.class, bean::classRestricted);
    login("editor", "reviewer");
    bean.classRestricted();
    assertEquals(1, calls.get());
  }

  @Test
  public void genericInterfaceIsResolvedWithoutRestrictingAnUnrelatedOverload() {
    GenericService bean = container.select(GenericService.class).get();
    GenericContract<String> contract = bean;
    denied(UnauthenticatedException.class, () -> contract.save("value"));
    bean.save(42);
    assertEquals(1, calls.get());
    login();
    denied(UnauthorizedException.class, () -> contract.save("value"));
    login("editor");
    contract.save("value");
    assertEquals(2, calls.get());
  }

  @Test
  public void genericSuperclassContractIsResolved() {
    GenericChild bean = container.select(GenericChild.class).get();
    denied(UnauthenticatedException.class, () -> bean.save("value"));
    login();
    denied(UnauthorizedException.class, () -> bean.save("value"));
    login("editor");
    bean.save("value");
    assertEquals(1, calls.get());
  }

  @Test
  public void providersAreEvaluatedAlongsideStaticRoles() {
    login("editor");
    denied(UnauthorizedException.class, bean()::audit);
    login("auditor");
    denied(UnauthorizedException.class, bean()::audit);
    login("editor", "auditor");
    bean().audit();
    assertEquals(1, calls.get());
  }

  @Test
  public void overridingSuperclassMethodDoesNotRemoveItsRestriction() {
    OverrideService bean = container.select(OverrideService.class).get();
    denied(UnauthenticatedException.class, bean::classRestricted);
    login();
    denied(UnauthorizedException.class, bean::classRestricted);
    login("editor");
    bean.classRestricted();
    assertEquals(1, calls.get());
  }

  @Test
  public void defaultInterfaceMethodIsProtected() {
    denied(UnauthenticatedException.class, bean()::defaultRestricted);
    login();
    denied(UnauthorizedException.class, bean()::defaultRestricted);
    login("editor");
    bean().defaultRestricted();
    assertEquals(1, calls.get());
  }

  @Test
  public void interfaceTypeAndMethodRolesAreCumulative() {
    login("editor");
    denied(UnauthorizedException.class, bean()::combined);
    login("reviewer");
    denied(UnauthorizedException.class, bean()::combined);
    login("editor", "reviewer");
    bean().combined();
    assertEquals(1, calls.get());
  }

  @Test
  public void nullAuthenticationResultFailsClosed() {
    container.select(TestAuthentication.class).get().setUser(null);
    denied(UnauthenticatedException.class, bean()::loginOnly);
  }

  private static Services bean() {
    return container.select(Services.class).get();
  }

  private static void login(String... roles) {
    container.select(TestAuthentication.class).get().setUser(new UserImpl("test",
            Arrays.stream(roles).map(RoleImpl::new).collect(Collectors.toList())));
  }

  private static void denied(Class<? extends Throwable> exception, Runnable invocation) {
    int before = calls.get();
    assertThrows(exception, invocation::run);
    assertEquals("Denied calls must not execute application code", before, calls.get());
  }

  @ApplicationScoped
  public static class TestAuthentication implements AuthenticationService {
    private User user = User.ANONYMOUS;
    public void setUser(User user) { this.user = user; }
    public User getUser() { return user; }
    public User login(String name, String password) { throw new UnsupportedOperationException(); }
    public boolean isLoggedIn() { return user != null && !User.ANONYMOUS.equals(user); }
    public void logout() { user = User.ANONYMOUS; }
  }

  @RestrictedAccess
  public interface LoginContract { void loginOnly(); }
  public interface EditContract {
    @RestrictedAccess(roles = "editor") void edit(String value);
    void edit(int value);
  }
  public interface PublishContract { @RestrictedAccess(roles = "editor") void publish(); }
  public interface ReviewContract { @RestrictedAccess(roles = "reviewer") void publish(); }
  public interface ParentContract { void childRestricted(); }
  @RestrictedAccess(roles = "editor")
  public interface RestrictedChildContract extends ParentContract { }
  public interface DefaultContract {
    @RestrictedAccess(roles = "editor")
    default void defaultRestricted() { calls.incrementAndGet(); }
  }
  @RestrictedAccess(roles = "editor")
  public interface CombinedContract {
    @RestrictedAccess(roles = "reviewer") void combined();
  }
  public interface AuditContract {
    @RestrictedAccess(roles = "editor", providers = AuditRoleProvider.class) void audit();
  }

  @ApplicationScoped
  public static class Services implements LoginContract, EditContract, PublishContract, ReviewContract,
          RestrictedChildContract, AuditContract, DefaultContract, CombinedContract {
    public void loginOnly() { calls.incrementAndGet(); }
    public void publicOperation() { calls.incrementAndGet(); }
    public void edit(String value) { calls.incrementAndGet(); }
    public void edit(int value) { calls.incrementAndGet(); }
    @RestrictedAccess(roles = "approver")
    public void publish() { calls.incrementAndGet(); }
    public void childRestricted() { calls.incrementAndGet(); }
    public void audit() { calls.incrementAndGet(); }
    public void combined() { calls.incrementAndGet(); }
    @RestrictedAccess(roles = "editor")
    public void direct() { calls.incrementAndGet(); }
  }

  @RestrictedAccess(roles = "editor")
  public interface InheritedContract { void inherited(); }
  public interface InheritedChildContract extends InheritedContract { }
  public static class BaseService implements InheritedChildContract {
    public void inherited() { calls.incrementAndGet(); }
  }
  @ApplicationScoped
  public static class ChildService extends BaseService { }

  public static class ClassBase {
    @RestrictedAccess(roles = "editor")
    public void classRestricted() { calls.incrementAndGet(); }
  }
  @ApplicationScoped
  @RestrictedAccess(roles = "reviewer")
  public static class ClassService extends ClassBase { }

  @ApplicationScoped
  public static class OverrideService extends ClassBase {
    @Override
    public void classRestricted() { calls.incrementAndGet(); }
  }

  public interface GenericContract<T> {
    @RestrictedAccess(roles = "editor") void save(T value);
  }
  @ApplicationScoped
  public static class GenericService implements GenericContract<String> {
    public void save(String value) { calls.incrementAndGet(); }
    public void save(Integer value) { calls.incrementAndGet(); }
  }
  public static class GenericBase<T> implements GenericContract<T> {
    public void save(T value) { calls.incrementAndGet(); }
  }
  @ApplicationScoped
  public static class GenericChild extends GenericBase<String> { }

  @Dependent
  public static class AuditRoleProvider implements RequiredRolesProvider {
    public Set<Role> getRoles() { return new HashSet<>(Collections.singleton(new RoleImpl("auditor"))); }
  }
}
