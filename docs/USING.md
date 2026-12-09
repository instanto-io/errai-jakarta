# Using Errai Jakarta

This guide explains how to add Errai Jakarta to an application, what each part
of the application needs, and how to move an existing Errai application to it.
The [release note](releases/5.0.0.md) lists what the current release contains
and how it was tested.

## Maven artifacts

The current release is `5.0.0`. Development versions on `main` end in
`-SNAPSHOT` and are not published publicly. GitHub Actions builds and tests
every push and pull request.

Released versions are published to the public Maven repository:

```text
https://releases.instanto.io/
```

The release repository is anonymous: consumers do not need an account, token or
`settings.xml` server entry. It is a static read-only Maven tree served from
Cloudflare R2. Sources JARs and parent POMs are published alongside the binary
JARs. Binary and source JARs carry the original license and notice texts; CI
checks these against the source files byte for byte before publication. See
[notice packaging](../licenses/NOTICE.md) and
[repository publishing](PUBLISHING.md).

## Artifact identity

The fork retains the upstream `org.jboss.errai` Maven group ID and
`org.jboss.errai.*` Java package names. None of its artifact IDs is used by
upstream Errai: we checked every ID upstream has published to Maven Central and
every module on upstream `main`. We do not claim ownership of Errai; this
repository provides compatibility builds that make the selected upstream code
usable with Jakarta APIs, current WildFly, modern GWT and the associated persistence
stack.

Modified Errai modules are published with distinct `-jakarta` artifact IDs,
for example `org.jboss.errai:errai-bus-jakarta`. The artifact suffix, rather
than the version alone, separates these builds from upstream artifacts such as
`org.jboss.errai:errai-bus`. The build must never publish a modified module
under an unsuffixed upstream artifact ID. Genuine upstream dependencies retain
their original coordinates and versions.

## Getting started

Add the public repository. No credentials are required, and only released
versions are published there:

```xml
<repositories>
  <repository>
    <id>instanto-releases</id>
    <url>https://releases.instanto.io/</url>
  </repository>
</repositories>
```

Import the BOM, which keeps every Errai Jakarta artifact on one version:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.jboss.errai</groupId>
      <artifactId>errai-bom-jakarta</artifactId>
      <version>5.0.0</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
```

Then add one starter to each part of the application. A starter is a POM
that brings the Errai artifacts that part needs, so you do not list them one
by one.

| Part of the application | Starter | What it brings |
| --- | --- | --- |
| Shared module: types and interfaces used by client and server | `errai-shared-jakarta` | `@Portable` and the other marshalling annotations, and `@Remote` for RPC interfaces |
| GWT client module | `errai-client-jakarta` | Dependency injection, CDI events, the message bus, marshalling, templates, data binding, navigation, the JAX-RS client, and the Jakarta API copies the GWT compiler needs |
| Server WAR | `errai-server-jakarta` | The message bus and CDI integration, and the JAX-RS provider |

Each starter is added with `<type>pom</type>` and no version:

```xml
<dependency>
  <groupId>org.jboss.errai</groupId>
  <artifactId>errai-client-jakarta</artifactId>
  <type>pom</type>
</dependency>
```

What the application adds itself:

- **Client:** `gwt-user`, and `gwt-dev` at `provided` scope, at the GWT
  version you build with (we test 2.13.1). The module file inherits the Errai
  modules it uses, for example `org.jboss.errai.enterprise.CDI` and
  `org.jboss.errai.enterprise.Jaxrs`; no Jakarta API modules are needed.
- **Shared module and WAR:** the Jakarta APIs your own code uses, for example
  `jakarta.ws.rs-api` for REST interfaces, at `provided` scope. The server
  provides them, and the client starter brings their GWT copies. No Jakarta API
  JAR needs to be deployed in the WAR.
- **On WildFly:** `errai-jboss-as-support-jakarta` in the WAR, as with
  upstream.
Optional features are added on the side that uses them. The BOM supplies
their versions.

| Feature | GWT client | WAR |
| --- | --- | --- |
| Security | `errai-security-client-jakarta` | `errai-security-server-jakarta` |
| Validation | `errai-validation-jakarta` | |
| Client persistence | `errai-jpa-client-jakarta` | |
| Data sync | `errai-jpa-client-jakarta` and `errai-jpa-datasync-jakarta` | `errai-jpa-datasync-jakarta` |

A shared module adds what its own types use: `errai-security-shared-jakarta`
for `@RestrictedAccess` on shared interfaces, `jakarta.persistence-api` at
`provided` scope for entities, and `javax.validation:validation-api` at
`provided` scope for constraints. Client-side validation uses the
`javax.validation` constraints that GWT supports.

GWT checks those constraints with Hibernate Validator 4.1, so a GWT client
that uses validation also adds, at `provided` scope:

- `org.hibernate:hibernate-validator:4.1.0.Final`, both the JAR and its
  `sources` classifier, each with all of its own dependencies excluded.
  Hibernate Validator 4.1 brings an old `slf4j-api` that would replace the one
  Errai's code generators need, and every generator would then fail.
- `javax.xml.bind:jaxb-api` (2.3.1). Hibernate Validator 4.1 uses JAXB, which
  Java 11 and later no longer include.

The GWT module then inherits `org.hibernate.validator.HibernateValidator`. The
[JPA to-do demo](../errai-jakarta/errai-demos-jakarta/errai-jpa-demo-todo-list-jakarta)
shows this setup together with security, client persistence and data sync,
and compiles with GWT's `-strict` option.

Client-side validation checks the `javax.validation` constraints on shared
classes in the browser only. The server's Bean Validation, Hibernate
Validator 9 on WildFly 42, reads only `jakarta.validation` constraints and
ignores them. So the server does not repeat the browser's checks, and a caller
that bypasses the browser, for example by calling a REST endpoint directly, is
not validated. If the server must enforce the same rules, it has to check
them itself.

Client persistence runs named queries in the browser with a small query engine
that GWT generates when it compiles. For each query, the engine reads every
stored entity of the query's result type, keeps the ones that match the
`WHERE` clause, and sorts them by `ORDER BY`. In those clauses it supports:

- comparisons, `AND`, `OR`, `NOT`, `BETWEEN`, `IN`, `LIKE` and
  `IS [NOT] NULL`;
- named parameters such as `:userId`;
- the entity's own basic attributes, and its single-valued relations compared
  as a whole;
- the functions `trim`, `lower`, `upper`, `concat`, `substring`, `length` and
  `locate`.

Anything else in those clauses, such as positional parameters, embedded or
collection attributes, or other functions, stops the GWT compile with an
error that names the query.

The engine ignores the `FROM` clause and what the query selects. A query that
joins entities, declares more than one range variable, or selects something
other than its `FROM` entity still compiles, but gives a different answer in
the browser than on the server. The to-do demo's sharing queries are like
this, and only the server runs them. Keep such queries out of code that runs
in the browser. Data sync runs its query on both sides, so a data sync query
must stay within this subset too.

The [JAX-RS CRUD demo](../errai-jakarta/errai-demos-jakarta/errai-jaxrs-demo-crud-jakarta)
is laid out this way, with `shared`, `client` and `war` modules. In a
single-module application, as in upstream's demos, add `errai-server-jakarta`
and the WAR artifacts at `compile` scope, and `errai-client-jakarta` and the
client artifacts at `provided` scope. The WAR then receives the same JARs as in
the three-module layout.

## Build from source

To build and install a version into the local Maven repository instead:

```sh
git clone https://github.com/instanto-io/errai-jakarta.git
cd errai-jakarta
mvn -B -ntp -DskipTests install
```

## Migrating an existing Errai application

1. Add the public Maven repository and import `errai-bom-jakarta`, as in
   [Getting started](#getting-started).
2. Replace the Errai dependencies with the starters for the shared, client and
   server modules. For anything the starters do not cover, use the matching
   `-jakarta` artifact, for example `errai-security-server` →
   `errai-security-server-jakarta`, without a version.
3. Update `javax.*` imports to `jakarta.*` where the application uses the
   migrated APIs.
4. Build against GWT 2.13.1 and JDK 21, and run on WildFly 42.0.0.Final or
   another Jakarta EE 10 server.
5. Do not mix `-jakarta` artifacts with upstream Errai artifacts.
6. On WildFly, add `errai-jboss-as-support-jakarta`, as with upstream. Add Netty,
   JGroups or the Eclipse compiler only if you use Errai's own WebSocket server,
   bus clustering or run-time class generation; see
   [what this build passes on](UPSTREAM-5.0.0-FINAL.md#dependencies-passed-on-to-consumers).
   WebSockets are untested in this build, so keep the bus on its default
   transports, long polling or server-sent events
   ([issue #2](https://github.com/instanto-io/errai-jakarta/issues/2)).
7. Review the [known limits](UPSTREAM-5.0.0-FINAL.md#known-limits).
