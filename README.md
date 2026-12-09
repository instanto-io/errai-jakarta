# Errai Jakarta

Errai brought up to date: Jakarta EE 10, GWT 2.13.1 and JDK 21, with demos
tested on WildFly 42 and its Hibernate ORM 7 and Hibernate Validator 9.

Errai is a framework for Java web applications written for the browser with
GWT: dependency injection, HTML templates, data binding, page navigation,
messaging between browser and server, security, validation, and client-side
persistence with data synchronization. This repository builds those parts from
the upstream Errai 5.0.0.Final sources and addresses issues with it. It is an
independent build, not an official Errai release.

**Current release: [5.0.0](docs/releases/5.0.0.md)**. The release note has the
download links, what changed, the test results and the quality scans.

## Quick start

Add the public Maven repository (no account needed) and import the BOM:

```xml
<repositories>
  <repository>
    <id>instanto-releases</id>
    <url>https://releases.instanto.io/</url>
  </repository>
</repositories>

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

Then add one starter to each part of the application, with `<type>pom</type>`
and no version: `errai-shared-jakarta` for shared types, `errai-client-jakarta`
for the GWT client and `errai-server-jakarta` for the WAR.
[Using Errai Jakarta](docs/USING.md) covers optional features, validation and
moving an existing Errai application.

## Documentation

- [Release note for 5.0.0](docs/releases/5.0.0.md)
- [Using Errai Jakarta](docs/USING.md)
- [Differences from upstream Errai 5.0.0.Final](docs/UPSTREAM-5.0.0-FINAL.md),
  with the known limits
- [Building and maintaining](docs/BUILD-AND-MAINTENANCE.md)
- [Runtime security](docs/RUNTIME-SECURITY.md) and
  [server security](docs/SERVER-SECURITY.md)
- [Publishing](docs/PUBLISHING.md)
- Demos: [JPA to-do list](errai-jakarta/errai-demos-jakarta/errai-jpa-demo-todo-list-jakarta)
  and [JAX-RS CRUD](errai-jakarta/errai-demos-jakarta/errai-jaxrs-demo-crud-jakarta)

## Build

With JDK 21 and Maven 3.9 or newer:

```sh
mvn -B verify
```

Add `-Pwith-demos,with-jpa-demos` to build the demos too.

## Licence

Errai is licensed under the Apache License 2.0. This build keeps upstream's
attribution and notices. Some bundled API sources have their own licences; see
[LICENSE](LICENSE), [NOTICE](NOTICE) and [licenses/NOTICE.md](licenses/NOTICE.md).
