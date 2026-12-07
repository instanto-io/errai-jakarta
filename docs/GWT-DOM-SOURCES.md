# GWT DOM Sources

Errai UI uses the W3C DOM interfaces while handling templates. A JVM can use
these types from the JDK, but GWT also needs their Java sources in the library
JAR. `org/w3c/dom/Dom.gwt.xml` declares them as super-source under
`org/w3c/dom/super/org/w3c/dom`.

The build unpacks the DOM sources from `xml-apis:xml-apis:1.4.01:sources`,
matching the upstream BOM version. They are
packaged as resources, not added to the JVM compiler source roots. The source
archive's licence and notice files accompany them. As upstream does, extraction excludes
`bootstrap` and `ls`, which contain JVM-only code that GWT cannot translate.

The build runs `build-tools/VerifyGwtDomSources.java` during the Errai UI
module's `verify` phase. It checks the actual binary and source JARs for the
module declaration and core DOM types used by Errai, plus representative event,
CSS, HTML and SVG types. Its self-tests remove each required entry in turn to
ensure incomplete archives fail. This is a packaging check, not a substitute
for compiling a consumer application with GWT.

Run the affected build with JDK 21 from the repository root:

```sh
mvn -pl errai-jakarta/errai-ui-jakarta -am clean verify
```

Publication via Maven `deploy` also passes through this check, even when Java
unit tests are skipped. Do not repair a consumer by copying these sources into
its application: fix and republish the Errai UI artifact instead.
