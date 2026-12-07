# Server authorization

`errai-security-server-jakarta` enforces `@RestrictedAccess` through Jakarta CDI
interception. The extension activates the interceptor when restrictions are
specified on an interface or an inherited declaration, even if the implementation
method has no annotation of its own.

## Policy rules

- A restriction without roles still requires a logged-in user.
- An anonymous or null authentication result is rejected before role providers run.
- All applicable roles are required, including roles supplied by
  `RequiredRolesProvider`. Method, class and interface policies are cumulative.
- An implementation or overriding method cannot remove inherited restrictions by
  omitting the annotation or declaring fewer roles.
- An interface-level annotation covers the methods exposed by that interface,
  including inherited methods. It does not restrict unrelated implementation
  methods. A class-level annotation covers that class and its subclasses.
- Methods are matched by name and resolved parameter types, not name alone.
  Overloads remain separate. Generic interface and superclass bindings are
  retained when inspecting container-generated proxies.
- If an activated interceptor cannot resolve a policy for an authenticated call,
  it fails closed rather than proceeding with an empty role set.

The CDI extension adds a binding to the affected method, not a copy of one
interface's roles. The interceptor reads the original declarations through the
same resolver, so several policies cannot accidentally overwrite each other.

Upstream matches interface restrictions by method name only, so declarations
it did not enforce can deny calls with this build. Check the roles assigned to
users rather than removing restrictions to restore access.

## Verification

`SecurityInterceptionTest` runs 15 tests in Weld SE 5.1.7.Final as part of the normal
Maven test phase. It uses real CDI-managed services, the production interceptor
and the production role-provider extractor. Only authentication is a test fixture.

The suite covers interface/class/method restrictions, overloads, inherited and
overridden methods, default methods, generic contracts, cumulative roles, a
CDI-created role provider and null authentication. Rejected invocations must not
execute the service body; authorized invocations must execute it. It also checks
the extension's service registration resource. The isolated container explicitly
registers the extension to avoid booting unrelated upstream extensions.

As a negative control, replacing only the extension with an empty one
causes ten tests to fail because restricted calls execute without rejection.

From the repository root:

```sh
mvn -B -ntp -pl errai-jakarta/errai-security-server-jakarta -am test
```

Weld is a test-only dependency. Its Jakarta API is explicitly selected to avoid
the old javax-era Weld API brought in through the upstream provided dependencies.
It is not bundled into the server library.

These are container authorization tests, not a complete application security
audit. They do not cover transport authentication, a live WildFly/EJB deployment,
or browser RPC delivery. As with other CDI interception, calls on manually
constructed objects and ordinary self-invocation are not secured by this
interceptor. Applications must invoke secured services through managed references.
Dependency vulnerability reports remain a separate check.
