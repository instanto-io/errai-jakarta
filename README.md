# Errai Jakarta

Errai Jakarta is an updated, tested version of the Errai components used to build
full-featured Java web applications. It keeps Errai's familiar programming model
while bringing those components to Jakarta APIs, modern GWT and WildFly.

This is an independent build, not an official Errai release. It corresponds to
the upstream **Errai 5.0.0.Final** sources and fixes problems that release still
has. See [how it differs from Errai 5.0.0.Final](docs/UPSTREAM-5.0.0-FINAL.md).

## Why this fork exists

Errai brings together client-side dependency injection, HTML templating, data
binding and communication between the browser and server. Those capabilities
remain useful, but its older Java EE stack had fallen behind the versions of
GWT and application servers needed by existing applications.

This fork began with Errai 4.18.0.Final and now builds from the upstream
5.0.0.Final sources. It updates dependencies, completes the move to Jakarta
APIs, and carries the fixes needed to use these parts together. It is built and
tested with **JDK 21** and **GWT 2.13.1** and runs on **WildFly 42.0.0.Final**.

## What this build fixes in Errai 5.0.0.Final

Upstream published Errai 5.0.0.Final to Maven Central in October 2026. In our
evaluation, these parts of that release do not work correctly. This build fixes
them:

- **Server-side `@RestrictedAccess`.** Upstream matches interface restrictions to
  methods by name only. With its interceptor enabled, it fails 8 of our 15
  security tests: 6 restricted calls are allowed (inherited and generic
  interfaces, superclasses, overridden methods, combined roles) and 2
  unrestricted calls are rejected. This build passes all 15.
- **Message bus buffer.** A failed or interrupted write leaves upstream's
  `TransmissionBuffer` stuck, and a slow writer can block another session.
  Upstream fails 5 of our 7 buffer tests; this build passes all 7.
- **Client persistence and data synchronization.** Upstream's client JPA
  generator and its server-side sync service are still built on
  `javax.persistence` and Hibernate 5, so they do not see Jakarta entities and
  cannot use the `EntityManager` of a Jakarta EE 10 server such as WildFly 27
  or later. This build uses `jakarta.persistence` throughout.
- **Leftover `javax` names in generated code.** Startup beans are detected as
  `javax.ejb.Startup` and the default `@Named` qualifier renders as
  `@javax.inject.Named`. This build uses the Jakarta names.

It also includes smaller improvements of its own, such as deployment classloader
support for application server layouts and merged `errai.ioc.scan.packages`.
The [comparison](docs/UPSTREAM-5.0.0-FINAL.md) lists every difference, how each
was tested and the known limits of this build.

## What is included

The scope is a working application stack rather than a complete update of every
module in the original Errai repository. The included modules cover:

- Dependency injection and client/server CDI integration.
- HTML templating, data binding and page navigation.
- Messaging, RPC, REST clients and marshalling.
- Security integration and validation.
- Client-side persistence and data synchronization.
- The Jakarta API bridges and code-generation support these features need.

Together, these provide the main building blocks for a substantial web
application. This does not mean every upstream integration, optional module or
demo has been modernized or tested.

[Upstream Errai](https://github.com/errai/errai) also has recent modernization work.
This repository is an independent Jakarta port incorporating that work, not an
official Errai release or a replacement for all upstream development.

## Build

Use JDK 21 and Maven 3.9 or newer:

```sh
mvn -B verify
java build-tools/VerifyNotices.java
```

The root reactor builds the Jakarta GWT bridges and Errai modules. Maven obtains
a checksum-pinned upstream source archive, translates the applicable Java EE namespaces, and applies
the maintained overrides. No other project checkout or private artifact server
is needed.

The default build runs the available JVM tests. It does not run the complete
upstream GWT browser suite or deploy an application server. Demo builds are optional:

```sh
mvn -B -Pwith-demos verify
```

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
[notice packaging](licenses/NOTICE.md) and
[repository publishing](docs/PUBLISHING.md).

### Artifact identity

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

### Getting started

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
[JPA to-do demo](errai-jakarta/errai-demos-jakarta/errai-jpa-demo-todo-list-jakarta)
shows this setup together with security, client persistence and data sync.
GWT's `-strict` option does not pass yet; see the
[known limits](docs/UPSTREAM-5.0.0-FINAL.md#known-limits).

The [JAX-RS CRUD demo](errai-jakarta/errai-demos-jakarta/errai-jaxrs-demo-crud-jakarta)
is laid out this way, with `shared`, `client` and `war` modules. In a
single-module application, as in upstream's demos, add `errai-server-jakarta`
and the WAR artifacts at `compile` scope, and `errai-client-jakarta` and the
client artifacts at `provided` scope. The WAR then receives the same JARs as in
the three-module layout.

### Build from source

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
   [what this build passes on](docs/UPSTREAM-5.0.0-FINAL.md#dependencies-passed-on-to-consumers).
7. Review the [known limits](docs/UPSTREAM-5.0.0-FINAL.md#known-limits).

## Source layout

- `errai-jakarta/`: fork modules, source overrides and optional demos.
- `build-tools/`: Java source preparation, translation, patching and verification tools.
- `jakarta-gwt/`: Jakarta API stubs and javax compatibility bridges for GWT.
- `.github/workflows/build.yml`: verification on pushes and pull requests.
- `.github/workflows/release.yml`: public release publishing on version tags.

See [the source maintenance notes](errai-jakarta/README.md) for the translation
workflow and [NOTICE](NOTICE) for attribution. Original source headers and
third-party notices are retained.

## Licensing

Errai is licensed under Apache License 2.0, which permits forks, modifications and
redistribution subject to its conditions. We retain upstream attribution and
identify this as a downstream fork, not an official Errai or WildFly release.

Some bundled API and compatibility sources have their own licenses. They are not
relicensed by the root Apache license. See [LICENSE](LICENSE), [NOTICE](NOTICE)
and [licenses/NOTICE.md](licenses/NOTICE.md) for the terms of each.

## Maintenance and security

The artifacts are built by translating upstream sources, applying maintained
patches, then compiling and packaging the result. The
[build and maintenance guide](docs/BUILD-AND-MAINTENANCE.md) explains that process,
how upstream and dependency updates are reviewed, and the current testing scope.

The **Dependency Audit** workflow runs OWASP Dependency-Check weekly and on demand.
Its separate runtime-scoped and full build-dependency reports are downloadable
as HTML and JSON from the workflow's **Artifacts**
section, including when vulnerabilities fail the audit. The guide also explains
how to run the same scan locally. The full build-dependency scan still fails
its CVSS 7 threshold because of build-time and provided dependencies. The
[runtime security guide](docs/RUNTIME-SECURITY.md) explains the scope split
and the WAR packaging check that rejects GWT compiler tooling.
