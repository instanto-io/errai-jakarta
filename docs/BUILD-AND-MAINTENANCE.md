# Building and maintaining the fork

## How artifacts are made

The build is a source-based port, not a bytecode transformer or a complete copy
of the upstream reactor. Each module's POM defines its inputs and overrides.

1. Maven builds the Jakarta GWT bridges and orders the Errai modules by their
   dependencies. Upstream sources are pinned by commit (`945bbbe5`, which
   matches 5.0.0.Final in the modules built here) and SHA-256 in
   `build-tools/upstream.properties`.
2. Each default-reactor Errai module prepares its Java sources and resources from
   the verified GitHub source archive in `target/generated-sources/upstream`.
   Old generated files are removed first and checked-in overrides take precedence.
   Preparation fails on a bad checksum or missing module.
3. The namespace translator changes the applicable Java EE references from
   `javax.*` to `jakarta.*`. Java compiler namespaces and intentional `compat/javax`
   shims are excluded. Original legal texts and leading source headers are preserved.
4. Module-specific build steps apply maintained source overrides and remove
   generated files that would duplicate checked-in replacements. A Java build
   helper also applies the targeted code-generation patch. Translation alone does
   not reproduce the port.
5. The compiler builds the generated and checked-in sources together. Modules
   with locally maintained sources, including the API bridges, compile those
   directly instead of unpacking upstream sources.
6. Maven packages binaries, Java sources and GWT module resources. GWT consumers
   need Java source resources as well as compiled classes. Original licenses and
   notices are included in binary and source JARs without resource filtering.
7. CI runs the available JVM tests and the notice-preservation checks. Version
   tags publish releases to the public repository at
   `https://releases.instanto.io/`.

The module POM is authoritative about ordering and exceptions. Some translation
steps also visit checked-in directories, so inspect `git diff` after a build.
Do not edit `target/generated-sources`: a clean build replaces it.

```sh
mvn -B clean verify
java build-tools/VerifyNotices.java
```

The default build does not run every upstream browser or server integration test.
It runs the JVM tests, including [server authorization tests](SERVER-SECURITY.md)
in an embedded Weld 5.1.7.Final container. These exercise CDI interception but not a live WildFly
deployment or an authenticated Errai RPC request.

## Moving forward

Prefer incorporating upstream fixes over growing a permanent set of overrides.
[Differences from upstream 5.0.0.Final](UPSTREAM-5.0.0-FINAL.md) lists the
overrides this build keeps and why.

For each update:

1. Pin and review the upstream source changes, including original notices.
2. Compare every affected local override with its upstream equivalent. Retire an
   override only when upstream supplies the same required behaviour.
3. Review dependencies and scopes as well as source imports. A namespace match
   does not establish API or runtime compatibility.
4. Run a clean reactor build, notice checks and the vulnerability audit.
5. Compile a consuming GWT application and test its client/server behaviour on
   the supported WildFly version before publishing it as a tested update.
6. Record the changed baseline, removed patches, dependency updates and test results.

Dependency families to watch include the upstream Errai source/runtime artifacts;
GWT and its compiler-facing APIs; Jakarta CDI, Inject, Annotation, Servlet and REST
APIs; WildFly/Weld and persistence integration; and shared libraries such as
Jackson, Guava, validation and logging. Maven plugins and the JDK are also build
inputs. Keep fork module versions aligned, but do not blanket-bump upstream
artifacts or server-provided Jakarta APIs to the fork's version.

## Vulnerability reports

OWASP Dependency-Check is retained as an opt-in `dependency-audit` profile, rather
than delaying every normal build with an NVD update. GitHub runs it every Monday
at 04:23 UTC and on demand through the **Dependency Audit** workflow.

To run locally, first install this reactor's artifacts so the aggregate scan can
resolve its sibling modules, then run the audit:

```sh
mvn -B -DskipTests install
# Full build-dependency report (includes provided dependencies)
mvn -B -Pdependency-audit -DskipTests verify
# Runtime-scoped report (excludes provided and test dependencies)
mvn -B -Pdependency-audit,runtime-audit -DskipTests verify
```

Supply the NVD API key through the `nvdApiKey` property in a private, active Maven
settings profile, or through `NVD_API_KEY` in the environment. The GitHub
workflow reads an optional `NVD_API_KEY` secret. Do not put the key in a POM or
command-line argument.
Without a key, public NVD requests are slower and can encounter rate limits.

Reports are written to:

- `target/dependency-check/dependency-check-report.html`
- `target/dependency-check/dependency-check-report.json`
- `target/dependency-check-runtime/dependency-check-report.html`
- `target/dependency-check-runtime/dependency-check-report.json`

The workflow runs both scopes as separate jobs and uploads their reports under
its **Artifacts** section, including when the
CVSS threshold fails, and retains them for 90 days. Reports stay with the repository's workflow runs; they are not published to a public website or Maven.
A failed scan without reports is a scanner/feed failure, not a clean result.

The full build-dependency scan includes compile, runtime and provided dependencies: provided APIs and
upstream libraries matter to this source-based build even when the final server
supplies them. Test-only dependencies and Maven plugin dependencies are not part
of this report. NVD and RetireJS analysis remain enabled; OSS Index is disabled
because it needs separate credentials. No suppression file is used.

Findings at CVSS 7 or above fail the audit. Review the actual dependency path and
whether the affected code is shipped or reached before choosing a fix. Suppress
only demonstrated false positives, with evidence and an expiry. Keep the report
and scan date with the review; a successful build is not a vulnerability clearance.

## Deployment packaging

`gwt-dev` is compiler tooling and must not enter a deployed WAR. Check the actual
archive after packaging and before deployment, rather than relying on Maven
scopes alone:

```sh
java build-tools/VerifyRuntimePackaging.java /absolute/path/application.war
```

Alternatively, from this repository:

```sh
mvn -B -N -Pruntime-packaging-check \
  -Druntime.war=/absolute/path/application.war verify
```

The check rejects named development JARs, renamed JARs identified by Maven
metadata or compiler classes, and nested or unpacked compiler classes. It fails
if the requested WAR is missing. This is a packaging guard, not a vulnerability
scanner or a guarantee against arbitrary obfuscation.

This reactor produces libraries, not an application WAR. Its normal CI runs the
guard's self-tests; consuming applications must invoke the guard on their own
WAR before deployment. The profile is opt-in and requires an explicit WAR path.

See [runtime security scope](RUNTIME-SECURITY.md) for what the two dependency
reports establish and what still needs checking on a deployed application.
