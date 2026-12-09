# 1444 Release jars built from a GitHub release tag

Date: 2026-12-09. Owner request: build release jars when a GitHub release is published, and distribute them through
the GitHub release only for now (no Maven repository).

## What changed

1. **The pom is the only place the version is written.** `Version.VERSION` was a constant kept in step with the pom
   by hand. It is now read from `org/hl7/fhir/uml/version.properties`, which Maven fills from `${project.version}`
   (`org.hl7.fhir.uml.core/src/main/resources-filtered/`; only that folder is filtered, never the binary resources).
   `VersionTest` compares `Version.get()` with the version Surefire passes in. Reading a classpath resource is what the
   library already does for its other data, so `NoFileOrNetworkAccessTest` is unaffected. If the resource is missing,
   the version is `unknown` rather than an exception from a static initialiser.
2. **A `release` profile** (`-Prelease`) adds the core sources and javadoc jars (javadoc with `doclint` off, so it
   documents rather than gates) and a standalone CLI jar (`jar-with-dependencies`, `Main-Class` set, so
   `java -jar` works). The default build is unchanged. Plugin versions are pinned in the parent pom.
3. **`.github/workflows/release.yml`** runs when a release is published. The tag must be `v<major>.<minor>.<patch>`
   with an optional `-suffix`, never a SNAPSHOT. The workflow checks out the tag, sets the Maven version from the tag
   with `versions-maven-plugin` 2.18.0 (pinned on the command line), runs the same test build and gate as `ci.yml`
   (so Linux test failures are warnings, decision 1439), checks that the CLI reports the tag's version, and uploads:

   | File | Contents |
   |-|-|
   | `org.hl7.fhir.uml.core-<v>.jar` | The library |
   | `org.hl7.fhir.uml.core-<v>-sources.jar`, `-javadoc.jar` | Its sources and API documentation |
   | `java-uml-renderer-cli-<v>.jar` | The CLI with the library inside: `java -jar java-uml-renderer-cli-<v>.jar` |
   | `SHA256SUMS` | SHA-256 of each jar |

   Run by hand (`workflow_dispatch`), it is a dry run: it builds the chosen ref with a given version and keeps the
   files as a workflow artifact only.

## Why the version comes from the tag

The owner wants a release to be "create a tag and a release". Setting the version from the tag in the workflow means
`main` can stay on a `-SNAPSHOT` version and no release commit is needed. The cost: the source at the tag still says
`-SNAPSHOT`, so rebuilding a release locally needs the same `versions:set` command first (see `docs/releasing.md`).
The jars are reproducible apart from that step (`project.build.outputTimestamp` is fixed).

## Not done

- No Maven Central or GitHub Packages publishing, no signing. Both can be added to the same workflow later.
- The CLI's own thin jar is not attached; the standalone jar replaces it.
