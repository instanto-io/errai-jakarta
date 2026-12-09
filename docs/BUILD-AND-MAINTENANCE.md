# Building and maintaining Errai Jakarta

## Building

You need JDK 21 and Maven 3.9 or newer. From the repository root:

```sh
mvn -B verify
java build-tools/VerifyNotices.java
```

The first command builds every module and runs the tests. The second checks
the licence and notice files in the JARs it produced. Add
`-Pwith-demos,with-jpa-demos` to build the two demo applications as well;
`-Pwith-demos` alone builds only the JAX-RS CRUD demo.

The build needs network access the first time, to download the upstream Errai
sources. It keeps them in `target/upstream-cache` afterwards.

## What the build does

This repository does not contain a full copy of Errai. Each module starts from
upstream's source and changes only what it has to:

1. **Download upstream.** The build downloads upstream Errai's source archive
   for one fixed commit and checks it against a SHA-256 checksum. Both are
   recorded in [`build-tools/upstream.properties`](../build-tools/upstream.properties),
   together with the upstream directory each of our modules comes from. A
   `<module>.include` key there limits a module to some upstream paths, and a
   `<module>.exclude` key leaves paths out. Both take comma-separated path
   prefixes.
2. **Extract each module.** The module's upstream sources are extracted to
   `target/generated-sources/upstream`. That directory is rebuilt on every
   run, so never edit it.
3. **Rename `javax` to `jakarta`.** Java EE package names are changed to their
   Jakarta names. JDK packages that still start with `javax` (such as
   `javax.annotation.processing`) and legal headers are left alone.
4. **Use our versions where we have them.** A file under a module's
   `src/main/java` or `src/main/resources`, or under
   `errai-jakarta/patch-sources/<upstream module>`, replaces the upstream file
   with the same path. Where a replacement needs it, the module POM deletes the upstream
   copy, and one code-generation class is patched in place. To drop an upstream
   file, add its path to the module's `exclude` key: deleting our copy of a
   file brings upstream's back.

   The Apache License asks that every changed file says so. A replacement that
   differs from upstream's file carries a notice after the licence header, such
   as `Modified for Errai Jakarta from Errai 5.0.0.Final.`, with a short note of
   what changed where that helps. The translator (step 3) and the
   `ClassChangeUtil` patch add the same notice to the files they change. A
   replacement that matches upstream's file needs none; a file of our own
   needs none either.
5. **Compile, test and package.** Each module is compiled, tested and packaged
   as a JAR and a sources JAR. GWT applications need both: the compiler reads
   the Java sources.
6. **Check the result.** The Errai UI module checks that its JARs contain the
   browser DOM sources GWT needs, and `VerifyNotices` checks the licence and
   notice files in every JAR.

[Differences from upstream 5.0.0.Final](UPSTREAM-5.0.0-FINAL.md) lists what
our versions change and why. [Maintaining the Jakarta sources](../errai-jakarta/README.md)
covers working on a module.

## Where things are

- `errai-jakarta/`: our Errai modules, their source overrides, the BOM, the
  starters and the optional demos.
- `jakarta-gwt/`: the Jakarta API copies and `javax` bridges the GWT compiler
  needs.
- `build-tools/`: the Java tools that prepare, translate and check the sources.
- `.github/workflows/`: `build.yml` checks every push and pull request,
  `release.yml` publishes a release from a version tag, and
  `dependency-audit.yml` runs the dependency scans.

## The build tools

The tools in `build-tools/` are single Java files. Maven runs most of them for
you; you can also run any of them with `java build-tools/<Tool>.java`, and
`--self-test` runs a tool's own tests.

| Tool | What it does | When it runs |
| --- | --- | --- |
| `PrepareUpstreamSources` | Downloads and checks the pinned upstream archive, then extracts one module's sources, skipping files we replace (steps 1, 2 and 4) | Every module, before compiling |
| `JakartaSourceTranslator` | Renames Java EE `javax` packages to `jakarta` (step 3) | Every module, before compiling |
| `PatchCodegenClassChangeUtil` | Makes `ClassChangeUtil` try the application server's class loader before scanning files, so generated classes load on WildFly | `errai-codegen-jakarta`, before compiling |
| `VerifyGwtDomSources` | Checks that the Errai UI JARs contain the DOM sources GWT needs; see [GWT DOM sources](GWT-DOM-SOURCES.md) | `errai-ui-jakarta`, after packaging |
| `VerifyNotices` | Checks that every JAR carries `LICENSE`, `NOTICE` and the third-party licence texts byte for byte, and that protected notices and source headers have not changed | By hand after `mvn verify`, and in CI before publishing |
| `VerifyRuntimePackaging` | Fails if an application WAR contains the GWT compiler (`gwt-dev`); see [checking an application WAR](#checking-an-application-war) | Self-test in CI; on your own WAR by hand |
| `ReportUpstreamStatus` | Reports whether upstream `main` has moved on from our pinned commit, with a link to the changes | By hand; writes `target/upstream-status/upstream-status.md` |

`ReportUpstreamStatus` also compares upstream's `5.0.0-SNAPSHOT` with the
marker in `build-tools/upstream-snapshot.properties`. Upstream has since
released 5.0.0.Final and moved to `5.1.0-SNAPSHOT`, so that second check is out
of date; the source check is the useful one.

## Updating to a newer upstream

1. Run `java build-tools/ReportUpstreamStatus.java .` and read the linked
   upstream changes.
2. Set the new `commit` and `sha256` in `build-tools/upstream.properties`.
3. For every file we replace, compare our version with upstream's new one. Drop
   ours only when upstream now does the same thing; keep the tests that prove it.
4. Review dependency versions and scopes as well as sources. Matching package
   names do not mean the APIs or runtime behaviour match.
5. Run a clean build, the notice checks and the vulnerability audit.
6. Build a GWT application against the result and test it on WildFly before
   releasing.
7. Update [Differences from upstream 5.0.0.Final](UPSTREAM-5.0.0-FINAL.md),
   and the upstream version named in the modification notices: in our
   replacements, and in `NOTICE_TEXT` and `NOTICE` in the translator and the
   `ClassChangeUtil` patch.

Keep all of this repository's modules on one version. Do not move upstream
artifacts, or Jakarta APIs the server provides, to our version number.

## What the tests cover

`mvn verify` runs the JVM tests, including the
[server authorization tests](SERVER-SECURITY.md) in an embedded Weld 5.1.7.Final
container and the message bus buffer tests. It does not run upstream's GWT
browser tests or deploy to an application server.

The data sync GWT tests run in HtmlUnit with the `gwt-tests` profile, after the
modules are installed:

```sh
mvn -B -DskipTests install
mvn -B -Pgwt-tests test -pl errai-jakarta/errai-jpa-datasync-jakarta
```

## Checking dependencies for vulnerabilities

OWASP Dependency-Check runs in the **Dependency Audit** workflow every Monday at
04:23 UTC, and on demand. It produces two reports:

- **Runtime:** compile and runtime dependencies, which is what ships with an
  application.
- **Full build:** also includes `provided` dependencies, which matter because
  this build compiles against them.

Either report fails on a finding with a CVSS score of 7 or more. The workflow
keeps both reports, as HTML and JSON, under the run's **Artifacts** for 90 days,
including when the audit fails.

To run the audit locally, install the modules first so the scan can find them:

```sh
mvn -B -DskipTests install
mvn -B -Pdependency-audit,runtime-audit -DskipTests verify   # runtime report
mvn -B -Pdependency-audit -DskipTests verify                 # full build report
```

The reports are written to `target/dependency-check-runtime/` and
`target/dependency-check/`. An NVD API key makes the scan faster and avoids rate
limits: set `NVD_API_KEY` in the environment, or the `nvdApiKey` property in a
private Maven settings profile. Never put the key in a POM. The workflow reads
an optional `NVD_API_KEY` secret.

Test and Maven plugin dependencies are not scanned. NVD and RetireJS analysis
are on; OSS Index is off because it needs its own credentials. No suppression
file is used. Before fixing a finding, check how the dependency is reached and
whether the affected code ships. Suppress only a proven false positive, with the
evidence and an expiry date. A passing build is not a vulnerability clearance.
[Runtime security](RUNTIME-SECURITY.md) explains what the runtime report does and
does not cover.

## Checking an application WAR

`gwt-dev` is the GWT compiler. It is needed to build an application but must
not be deployed with it. To check a finished WAR:

```sh
java build-tools/VerifyRuntimePackaging.java /absolute/path/application.war
```

or, from this repository:

```sh
mvn -B -N -Pruntime-packaging-check \
  -Druntime.war=/absolute/path/application.war verify
```

The check rejects `gwt-dev` JARs, renamed copies recognised by their Maven
metadata or compiler classes, and compiler classes nested in other JARs or
unpacked into the WAR. It fails if the WAR does not exist. It is a packaging
check, not a vulnerability scan. Run it in your own deployment pipeline on the
WAR you actually deploy.
