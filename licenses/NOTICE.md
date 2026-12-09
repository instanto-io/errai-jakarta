# Third-party license texts

The root LICENSE is retained from the upstream Errai 4.18.0.Final tag.
The original notices beside source files remain authoritative. These copies do
not relicense those files or select a different license on their behalf.

- `LICENSE-CDDL-GPL-Classpath.txt` is copied unchanged from `META-INF/LICENSE.txt`
  in `javax.annotation:javax.annotation-api:1.3.2:sources`. It contains the CDDL,
  GPL version 2 and accompanying Classpath exception. The browser copies of
  `Response`, `MultivaluedMap` and `PathSegment` in `jakarta.ws.rs-gwt` refer to
  these terms in their own headers.
- `LICENSE-W3C-2002.html` is the full page retrieved from
  https://www.w3.org/copyright/software-license-2002/ on 7 September 2026, the
  dated license referenced by the bundled W3C DOM sources.
- `LICENSE-EPL-1.0.html` is the full license retrieved from
  https://www.eclipse.org/legal/epl-v10.html on 7 September 2026. The persistence
  API headers refer to EPL 1.0 and EDL 1.0; their original EDL `license.txt` is
  retained alongside those sources.

Every library binary and source JAR includes the root LICENSE and NOTICE under
META-INF. To avoid overwriting notices with identical names, the repository's
third-party texts are also copied under META-INF/third-party-notices with their
repository-relative paths. This shared collection covers the reactor; inclusion
of a text does not mean its terms apply to every file in every module.

Files changed from upstream Errai say so in a notice after their licence
header, for example `Modified for Errai Jakarta from Errai 5.0.0.Final.` The
build adds the same notice to the upstream files it changes. The Jakarta
Persistence API copies in the JPA client say that their package changed from
`javax.persistence` to `jakarta.persistence`.

Notices from a module's unpacked upstream sources are copied separately under
META-INF/upstream-notices, retaining their relative paths. Resource filtering is
disabled so Maven does not expand or rewrite the legal texts.

The original texts are pinned in original-notices.sha256. The archive check also
checks these hashes, so deleting a notice from the source tree or changing its
text cannot silently shrink the expected archive contents. Update the checksum
list only after reviewing the corresponding upstream notice change.
