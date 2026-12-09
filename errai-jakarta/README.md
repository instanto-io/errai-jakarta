# Maintaining the Jakarta sources

Each module here is prepared from a pinned upstream Errai source archive,
combined with checked-in Jakarta sources and maintained overrides. Namespace
translation alone does not reproduce these modules.

## Normal build

From the repository root:

```sh
mvn -B verify
```

The default reactor includes `../jakarta-gwt`. During `generate-sources`,
[`PrepareUpstreamSources.java`](../build-tools/PrepareUpstreamSources.java)
downloads the archive named in [`upstream.properties`](../build-tools/upstream.properties),
checks its SHA-256 and extracts each module's upstream path into
`target/generated-sources/upstream`. The [translator](../build-tools/JakartaSourceTranslator.java)
then rewrites the applicable `javax` namespaces, and the module POM removes or
replaces individual files where an override under `src/` or `patch-sources/`
is maintained. The result is compiled together with the module's own sources.

The translator preserves Java compiler namespaces such as
`javax.annotation.processing`, `javax.lang.model` and `javax.tools`, and skips
compatibility shims under `compat/javax/`.

Some modules also pass their checked-in source/resource directories to the
translator. Review `git diff` after a build or an upstream update; do not assume
all translation is confined to `target/`.

## Updating upstream

1. Change `commit` and `sha256` in `build-tools/upstream.properties`.
2. Build and compare the prepared sources with the checked-in overrides. To
   drop an upstream file, list its path under the module's `exclude` key in
   `upstream.properties`; deleting a checked-in override brings upstream's
   file back.
3. Keep an override only while upstream lacks the behaviour it provides. An
   override that differs from upstream's file carries a notice after its
   licence header, such as `Modified for Errai Jakarta from Errai 5.0.0.Final.`;
   update the version it names.
4. Run the reactor tests and build a consuming GWT application against the result.

Optional IOC diagnostics in `AbstractContext` are enabled with
`window.erraiVerbose = true` before application startup.

## BOM and starters

`errai-bom-jakarta` and the starters `errai-shared-jakarta`,
`errai-client-jakarta` and `errai-server-jakarta` are POMs only; they contain no
upstream sources. When a published module is added or removed, update the BOM.
When every client or every server needs a module, add it to that starter. The
JAX-RS CRUD demo takes Errai only through the BOM and starters, so building the
demos checks that the starters are complete.

## Demos

Demos are not published. `-Pwith-demos` builds the JAX-RS CRUD demo, and
`-Pwith-demos,with-jpa-demos` the JPA to-do demo as well.
