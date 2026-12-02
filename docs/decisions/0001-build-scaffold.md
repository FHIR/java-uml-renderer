# 0001 Build scaffold: wrapper, enforcer, licence header

Date: 2026-12-02. Work package: WP-0.1.

## Decisions

- **Maven wrapper, script only.** `mvnw` and `mvnw.cmd` are small hand-written
  scripts that read `distributionUrl` from `.mvn/wrapper/maven-wrapper.properties`
  (Maven 3.9.11 from Maven Central, SHA-512 pinned) and cache it under
  `~/.m2/wrapper/dists`. No `maven-wrapper.jar` is committed.
- **Java 17.** `maven.compiler.release=17` in the parent POM, so JDK 17 or later
  can build; the enforcer requires Java 17+ and Maven 3.9+.
- **Enforcer rules.** Ban `net.sourceforge.plantuml:*` (transitive too; clean-room
  rule, plan section 2), `banDuplicatePomDependencyVersions`, `dependencyConvergence`.
  `requirePluginVersions` was tried and dropped: it demands versions for Maven's
  default lifecycle plugins (clean, install, site, deploy) with no benefit here.
- **Licence header check.** `com.mycila:license-maven-plugin` (Maven Central),
  goal `check` in the `validate` phase, over `**/*.java`. The header text is
  `etc/license-header.txt` (matches `LICENSE`); the style is a `/* ... */` block.
  To add headers to new files run `./mvnw license:format`. Chosen over an
  antrun or custom enforcer rule because it needs no scripting and gives a
  `format` goal.
- **Tests.** JUnit 5 (Jupiter) via the `junit-bom`.

## Consequences

Every `.java` file must start with the header or the build fails. The core module
has no dependencies other than test scope.
