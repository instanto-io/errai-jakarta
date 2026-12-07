# Runtime security checks

Build tooling and deployed code need separate reports. Removing compiler tooling
from a runtime report is not a declaration that its vulnerabilities are harmless:
that tooling still runs during builds. We retain the full build-dependency report
and its CVSS 7 failure threshold alongside the runtime-scoped report.

## Report scopes

| Report | Included dependency scopes | Output directory |
| --- | --- | --- |
| Full build-dependency | Compile, runtime and provided | `target/dependency-check` |
| Runtime-scoped | Compile and runtime | `target/dependency-check-runtime` |

Both exclude test-only dependencies. Neither audits Maven plugin dependencies.
Activate `dependency-audit,runtime-audit` together for the runtime report;
`runtime-audit` alone only changes configuration and does not execute a scan.
The scheduled/manual GitHub workflow runs both scopes independently, retains
HTML and JSON artifacts for 90 days, and preserves the same failure threshold
for each. No blanket vulnerability suppression is applied.

## What a clean runtime report does not cover

A runtime-scoped report without findings does **not** clear a consuming
application or its server:

- A consuming application can introduce or override dependencies and package
  something this reactor declares as provided. Scan its final dependency set and
  archive separately.
- WildFly supplies runtime code outside the WAR. Review the actual deployed
  server distribution, not just the API versions used to compile these libraries.
- A library reached through both tooling and runtime dependency paths still
  belongs in the runtime review. Do not suppress it merely because `gwt-dev`
  also uses it.

## Keep compiler tooling out of deployments

The [packaging guard](../build-tools/VerifyRuntimePackaging.java) inspects an
explicit finished WAR, including nested JARs and unpacked compiler classes.
Its CI self-tests cover clean packaging and named, renamed, shaded-prefix,
metadata-only, nested and unpacked development artifacts, plus invalid input.
See the [build guide](BUILD-AND-MAINTENANCE.md#checking-an-application-war) for commands.

Passing that guard establishes that its `gwt-dev` markers were absent. It does
not identify every build-only transitive library or replace an application
vulnerability scan. Library CI tests the guard; the consumer's deployment
pipeline must run it on the actual artifact being deployed.
