# Differences from upstream Errai 5.0.0.Final

Evaluated 7 December 2026.

Upstream Errai published `org.jboss.errai:*:5.0.0.Final` to Maven Central on
12 October 2026. It is built for Java 17 and targets Jakarta APIs. A
`5.0.1.Final` tag exists on the same commit but was not published. Upstream
`main` is now `5.1.0-SNAPSHOT`.

This page records what our build changes compared with that release, and the
evidence for each claim.

## Source baseline

Our modules are prepared from upstream commit `945bbbe5`. The `5.0.0.Final` tag
(`cb8d6d0f`) is five commits later. Inside the 25 upstream module paths we
build, the only source change in those commits is `8595ab95` (annotation
processor registration), which this repository applies. The others change CI,
POMs, documentation and the `errai-annotation-processors` module, which we do
not build. Our sources therefore correspond to `5.0.0.Final`.

## Method

1. Diff each of our `-sources.jar` files against upstream's
   `5.0.0.Final-sources.jar` from Maven Central, ignoring whitespace and
   comments.
2. Scan both sets of class files for Java EE `javax.*` references that a
   Jakarta EE 10 server does not provide.
3. Run our regression tests against upstream's classes: remove our override
   and the build step that deletes the upstream file, so upstream's version is
   compiled instead.

## What does not work in upstream 5.0.0.Final

### Server-side `@RestrictedAccess` enforcement

Upstream's `SecurityAnnotationExtension` copies interface annotations onto the
first implementation method with the same *name*. Its interceptor has no
`@Priority`, so the application must enable it in `beans.xml`.

We ran our 15 Weld 5 tests against upstream's extension and interceptor, with
the interceptor enabled. Upstream fails 8; our build passes all 15.

| Result with upstream | Cases |
| --- | --- |
| Restricted call allowed | Inherited interfaces and superclass implementations; generic interface; generic superclass; overriding a restricted superclass method; class and method roles on an inherited method (roles not combined) |
| Unrestricted call rejected with `IllegalArgumentException` | An unrestricted overload of a restricted method; an unrestricted method on a restricted interface's implementation |
| Wrong failure | A `null` authentication result throws `NullPointerException` rather than `UnauthenticatedException` |

See [server security](SERVER-SECURITY.md) for the rules our implementation
enforces.

### Message bus transmission buffer

We ran our 7 `TransmissionBufferPublicationTest` cases against upstream's
`TransmissionBuffer`. Upstream fails 5; our build passes all 7.

- A writer whose input fails after reserving space leaves the buffer stuck:
  later writes block (the test times out after 5 seconds).
- A slow writer can block writes for a different session's color.
- An interrupted writer is not rejected before reserving space.
- Short input and an allocation size that overflows `int` are accepted.

### Client persistence and data synchronization

Upstream's client JPA generator (`ErraiEntityManagerGenerator`,
`ErraiPersistenceUnitInfo`, `TypedQueryFactoryGenerator`) and the client
entity manager still import `javax.persistence`. Its POM depends on
`hibernate-entitymanager`, which exists only for Hibernate 5 (`javax`), and
also declares `jakarta.persistence-api`. As a result, the generator reads
`javax.persistence` metadata and does not recognize entities annotated with
`jakarta.persistence`.

Upstream's `errai-jpa-datasync` server class `DataSyncServiceImpl` references
`javax.persistence.EntityManager` while its POM provides only
`jakarta.persistence-api`. WildFly 27 and later do not provide
`javax.persistence`.

Our build uses `jakarta.persistence` throughout and adds the Jakarta
Persistence API emulation the client needs. It leaves out upstream's GWT copy
of the JPA 2.0 `javax.persistence` API, which nothing uses any more and which
was compiled into the JAR as real `javax.persistence` classes that could hide
the real API on a classpath. This finding comes from the class files and POMs.
The upstream modules were not run.

### Remaining `javax` names in generated code

- The IOC bootstrap generator recognizes startup beans by the name
  `javax.ejb.Startup`, so `jakarta.ejb.Startup` is not recognized.
- The default `@Named` qualifier renders as `@javax.inject.Named`.

## Changes that are ours rather than upstream fixes

These are improvements or compatibility changes, not corrections of broken
upstream behaviour:

- `errai.ioc.scan.packages` values from several `ErraiApp.properties` files are
  merged instead of replaced.
- Template element type mismatches are logged once, at `FINE`.
- The module annotation processor tolerates a resource that was already written
  (incremental compilation).
- `EmbeddedWildFlyLauncher` keeps client-only classes in dependency JARs out of
  server discovery.
- Generated-class and server marshaller loading try the deployment classloader
  first (application server VFS layouts).
- Server-side marshaller generation accepts package and type exclusions.
- GWT type discovery tolerates a missing `javax.annotation.Generated`.
- Optional `window.erraiVerbose` tracing in IOC contexts and navigation.
- Navigation links (`TransitionAnchor`) leave Ctrl/Cmd/Shift/Alt-clicks,
  middle-clicks and `target="_blank"` to the browser, so they open in a new tab.
  With push-state enabled, their `href` is a path rather than `#token`, and a
  `#/path` address is opened at that path. Checked in a browser on WildFly
  42.0.0.Final with a two-page test application, in hash and push-state modes.
- Additional GWT validation compatibility types.
- Data sync applies the new IDs the server gives to entities created in the
  browser all at once, and first moves any other local entity that already
  holds one of those IDs to a new local ID. Upstream applies them one at a time
  and fails with `EntityExistsException` when an ID is taken: for example by
  items another user left in the browser, or when two new entities swap IDs.
  Two new GWT tests cover this; upstream's code fails both.

## Dependencies passed on to consumers

Our module POMs pass on, with `compile` scope, the Errai modules upstream passes
on, and the libraries our code uses at run time or during the consumer's GWT
compilation. Unlike upstream, these are not passed on:

- Jakarta EE APIs, which the server provides, except `jakarta.ws.rs-api`
  from `errai-jaxrs-client-jakarta`: its code generator needs the real REST
  classes during the GWT compile;
- the GWT SDK (`gwt-user`, `gwt-dev`), which the application chooses;
- test libraries (upstream passes on `junit`);
- the Dev Mode class-hiding agent (`errai-client-local-class-hider`).

The `jakarta.*-gwt` and `javax-*-gwt-bridge` artifacts contain Jakarta API
classes for the GWT compiler. Only `errai-client-jakarta` brings them, with the
full CDI API ahead of them for Errai's code generators, so they reach the GWT
client module and not the WAR. A WAR built with `errai-server-jakarta` contains
no Jakarta API JARs; this was checked with the JAX-RS CRUD demo on WildFly
42.0.0.Final.

`jakarta.ws.rs-gwt` holds upstream's browser versions of `Response`,
`MultivaluedMap` and `PathSegment`, and the string constants of `MediaType`. It
ships them as Java sources only, so they cannot hide the real REST API on a
classpath.

Netty (Errai's own WebSocket server), JGroups (bus clustering) and the Eclipse
compiler (generating server classes at run time) are optional: add them if you
use those features. Without the Eclipse compiler, application servers use
dynamic serialization; with it, WildFly attempts a run-time compilation that
fails before falling back to dynamic serialization.

Two POMs pass on less than upstream's, so that optional features add only
their own JARs to a WAR. `errai-jpa-datasync-jakarta` does not pass on
`errai-jpa-client-jakarta` or `errai-cdi-client-jakarta`; upstream's passes
on both, and with them Hibernate 5. Its server classes use neither, and the
GWT client adds `errai-jpa-client-jakarta` itself. `errai-security-shared-jakarta`
does not pass on `errai-ui-jakarta`, as upstream's security server does not:
it only supplies a meta-annotation of `@RestrictedAccess`. A WAR with security
and data sync was checked on WildFly 42.0.0.Final.

As with upstream, the WildFly integration module `errai-jboss-as-support-jakarta`
is the application's choice. Without it, Errai's class scanning cannot read
WildFly's `vfs:` URLs.

## Known limits

- Client `Event.fireAsync()` delivers synchronously and returns a completed
  future.
- `Event.select(TypeLiteral, ...)` and `Instance.select(TypeLiteral, ...)`
  throw `UnsupportedOperationException`.
- Data sync only covers the entities its query selects. It does not remove
  entities other users left in the browser; an application should call
  `ClientSyncManager.clear()` when a user signs out, as the to-do demo does.
  It also cannot tell that the server's database was recreated: items the
  browser had synced before are then removed from the browser, not sent again.
- WebSockets are untested in this build. Errai's own WebSocket server (Netty,
  off by default) has no `Origin` check, tokens that do not expire and no idle
  timeout. Use the default transports, long polling or server-sent events,
  until [issue #2](https://github.com/instanto-io/errai-jakarta/issues/2) is
  done.
- The browser's `MediaType` has only its string constants, such as
  `MediaType.APPLICATION_JSON`. Client code cannot use `MediaType` values such
  as `APPLICATION_JSON_TYPE`.
- Client persistence emulates a subset of Jakarta Persistence: several newer
  `EntityManager` operations throw `UnsupportedOperationException`.
- GWT validation keeps `javax.validation` at the GWT boundary. Some newer
  constraints and executable validation are not supported.
- The server does not repeat client-side validation. The browser checks
  `javax.validation` constraints, which the server's `jakarta.validation`
  ignores.
- Client persistence runs named queries with its own small query engine. It
  applies only the `WHERE` and `ORDER BY` clauses, to stored entities of the
  query's result type, and ignores the `FROM` clause. A query with a join,
  more than one range variable, or a selection other than its `FROM` entity
  compiles, but gives a different answer in the browser than on the server.
  [Using Errai Jakarta](USING.md#getting-started) lists what the engine
  supports.
- The default build runs JVM tests only. It does not run upstream's GWT browser
  suite; the JAX-RS demo, the JPA to-do demo and the navigation checks above
  were run by hand on WildFly 42.0.0.Final. The to-do demo, compiled with GWT's
  `-strict` option, covered sign-up and sign-in, validation messages, adding,
  completing and archiving items, reloading them from the server through data
  sync, opening each page directly by its URL, and signing out, which clears
  the browser's copy of the items.

## Artifact identity

None of our artifact IDs is used by upstream. We compared all 41 published IDs
with the 95 IDs upstream has published under `org.jboss.errai` on Maven
Central and the 63 POMs on upstream `main`. Modified upstream modules carry a
`-jakarta` suffix. Our other artifacts (`errai-build-parent`,
`errai-jakarta-build`, `errai-jakarta-gwt`, `errai-bom-jakarta`, the starters
`errai-shared-jakarta`, `errai-client-jakarta` and `errai-server-jakarta`,
`jakarta.*-gwt` and `javax-*-gwt-bridge`) have no upstream equivalent.
