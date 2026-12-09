# Releasing

Releases are built by GitHub Actions from a release tag and distributed as files on the GitHub release
(decision 1444). There is no Maven repository yet.

## Make a release

1. Make sure CI is green on the commit you want to release, and move the `[Unreleased]` entries in `CHANGELOG.md` under
   a heading for the new version (for example `## [0.1.0] - 2026-12-10`), on `main`.
2. On GitHub, **Releases → Draft a new release**. Choose a new tag `v<version>` (for example `v0.1.0`, or
   `v0.2.0-rc.1` for a pre-release) on that commit, write the notes, and **Publish release**.
3. The **Release** workflow builds the tag with the Maven version set to `<version>`, runs the tests, and attaches the
   jars and `SHA256SUMS` to the release within a few minutes. Watch it under **Actions → Release**.

The version in the poms on `main` stays `x.y.z-SNAPSHOT`; you do not commit a release version. After a release, bump
it to the next snapshot when convenient:

```sh
./mvnw org.codehaus.mojo:versions-maven-plugin:2.18.0:set -DnewVersion=0.2.0-SNAPSHOT -DgenerateBackupPoms=false -DprocessAllModules=true
```

If the workflow fails, fix the cause, then re-run the failed workflow run (it uploads with `--clobber`), or delete the
release and tag and publish again.

## Release files

| File | Use |
|-|-|
| `org.hl7.fhir.uml.core-<v>.jar` | The library; no dependencies beyond the JDK |
| `org.hl7.fhir.uml.core-<v>-sources.jar`, `-javadoc.jar` | Sources and API documentation for IDEs |
| `java-uml-renderer-cli-<v>.jar` | Command line, library included: `java -jar java-uml-renderer-cli-<v>.jar render diagram.plantuml -o out` |
| `SHA256SUMS` | Check with `sha256sum -c SHA256SUMS` |

## Dry run

**Actions → Release → Run workflow** on any branch, with a version such as `0.1.0-dryrun`, builds the same files and
keeps them as a workflow artifact; nothing is attached to a release.

## Build release files locally

```sh
./mvnw org.codehaus.mojo:versions-maven-plugin:2.18.0:set -DnewVersion=0.1.0 -DgenerateBackupPoms=false -DprocessAllModules=true
./mvnw -Prelease -DskipTests -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.cli -am package
git checkout -- pom.xml '*/pom.xml'     # back to the snapshot version
```

The files are in `org.hl7.fhir.uml.core/target/` and `org.hl7.fhir.uml.cli/target/` (the standalone CLI is
`org.hl7.fhir.uml.cli-<v>-jar-with-dependencies.jar`).
