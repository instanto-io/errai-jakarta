# Publishing Maven artifacts

Released versions are published to a public, read-only Maven repository:

```text
https://releases.instanto.io/
```

It is a static Maven tree served from Cloudflare R2. Consumers need no account,
token or `settings.xml` server entry. `-SNAPSHOT` versions are not published
publicly.

```text
org/jboss/errai/errai-bus-jakarta/5.0.0/
  errai-bus-jakarta-5.0.0.jar
  errai-bus-jakarta-5.0.0.pom
  errai-bus-jakarta-5.0.0-sources.jar
  maven-metadata.xml
  *.sha1
```

## Release process

1. Set the reactor version to a non-snapshot value, for example `5.0.0`.
2. Write the release note as `docs/releases/5.0.0.md`. The workflow refuses to
   run without it.
3. Commit, then tag the commit as `v5.0.0` and push the tag.
4. `.github/workflows/release.yml` checks that the tag matches
   `v${project.version}`, refuses a `-SNAPSHOT` version, builds and tests,
   verifies notices, stages the repository locally and syncs it to R2. Versioned
   files are cached for a year as immutable; `maven-metadata.xml` for five
   minutes.
5. The workflow refuses to run if the version is already published; releases
   are write-once.
6. Once the files are published, the workflow creates the GitHub release for
   the tag, with the release note as its text.
7. Set the reactor version to the next snapshot, for example `5.0.1-SNAPSHOT`,
   and commit.

The workflow runs in the `release` GitHub environment, which needs a reviewer's
approval and allows only `v*` tags. Its secrets (`R2_ENDPOINT`,
`R2_RELEASE_ACCESS_KEY_ID`, `R2_RELEASE_SECRET_ACCESS_KEY`) belong to that
environment, so no other workflow can read them.

## Consuming releases

```xml
<repository>
  <id>instanto-releases</id>
  <url>https://releases.instanto.io/</url>
</repository>
```

Maven's default is releases enabled and snapshots disabled, so no extra flags
are needed.

## Verifying

```sh
curl -fsS https://releases.instanto.io/org/jboss/errai/errai-bus-jakarta/maven-metadata.xml
```

The repository root has no directory index. Request a known artifact path.
