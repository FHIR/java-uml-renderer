# java-uml-renderer

An **EXPERIMENTAL** clean-room Java library that renders the PlantUML-syntax diagrams FHIR implementation guides use to SVG, in pure
Java, with no runtime dependency beyond the JDK.

It exists so that the [FHIR IG publisher](https://github.com/HL7/fhir-ig-publisher) and
[`org.hl7.fhir.core`](https://github.com/hapifhir/org.hl7.fhir.core) can render the diagrams in implementation guides
without bundling PlantUML. The target is the output of PlantUML 1.2026.1 or later (the *oracle*), measured on a corpus
of 1,730 diagram files from 232 FHIR IG repositories. Scope is set by that corpus: features no IG uses are not built.

> **Status: pre-release (`0.1.0-SNAPSHOT`).** Every diagram type the corpus uses is implemented, and the corpus runs
> on Linux and Windows have passed the cross-host gate against the macOS reference. The owners' clean-room analysis and the 1.0 release are still to come, and
> integration into the IG publisher and `org.hl7.fhir.core` waits for the owners to review the results with the other
> committers. See [docs/roadmap.md](docs/roadmap.md).

## FHIR Foundation Project Statement

- Maintainers: Gino Canessa and Grahame Grieve.
- Issues / Discussion: submit issues on [GitHub](https://github.com/FHIR/java-uml-renderer/issues). Discussion can
  happen here on GitHub or on the [#tooling stream on chat.fhir.org](https://chat.fhir.org/#narrow/channel/179239-tooling).
- License: this software is offered under the [MIT License](LICENSE); bundled third-party data keeps its own licences
  (see [Licence](#licence)).
- Contribution Policy: see [Contributing](#contributing).
- Security Information: see [Security](#security).

## What it renders

| Block | Diagram types |
|-|-|
| `@startuml` ... `@enduml` | sequence, class, object, component, deployment, use case, state, activity (current and legacy syntax) |
| `@startmindmap` ... `@endmindmap` | mindmap |
| `@startwbs` ... `@endwbs` | work breakdown structure |
| `@startjson` ... `@endjson`, `@startyaml` ... `@endyaml` | JSON and YAML data |

Also: the preprocessor (`!include`, variables, procedures), Creole text, `skinparam` and `<style>` styling, themes,
Open Iconic icons, sprites, and the ArchiMate and Material libraries. Unsupported diagram types (Salt, Gantt, timing
and others), other standard libraries, URL includes and non-SVG output produce an error issue and no image, never a
crash. The [user guide](docs/user/README.md) has the full syntax pages,
[known differences](docs/user/differences.md) and [accepted losses](docs/user/accepted-losses.md).

## Quick start

Requirements: Java 17 or later. Maven is not needed; the repository ships the Maven wrapper.

```sh
./mvnw verify                                                                      # build and test everything
./mvnw -q -DskipTests -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.cli -am package   # just the jars
```

### Java API

```java
UmlRenderer renderer = UmlRenderer.builder().build();     // immutable, thread-safe; share it

RenderResult result = renderer.render(RenderRequest.of(source).sourceName("flow.plantuml"));

for (RenderedImage image : result.images()) {
  Files.write(Path.of(image.name()), image.bytes());        // flow.svg
}
result.issues().forEach(System.out::println);               // errors and warnings, with line numbers
```

`render` never throws for any input. Includes are answered by an `IncludeResolver` you supply; the library itself does
no file, network or process access. Input size, layout time and other work are bounded by `Limits`. See the
[Java quick start](docs/user/README.md#quick-start-java-api) and the [error model](docs/user/error-model.md).

### Command line

Download `java-uml-renderer-cli-<version>.jar` from the [releases](https://github.com/FHIR/java-uml-renderer/releases):

```sh
java -jar java-uml-renderer-cli-<version>.jar render flow.plantuml -o out
```

From a source build:

```sh
CP=org.hl7.fhir.uml.core/target/org.hl7.fhir.uml.core-0.1.0-SNAPSHOT.jar:org.hl7.fhir.uml.cli/target/org.hl7.fhir.uml.cli-0.1.0-SNAPSHOT.jar
java -cp "$CP" org.hl7.fhir.uml.cli.Main render flow.plantuml -o out
java -cp "$CP" org.hl7.fhir.uml.cli.Main --help
```

Options and exit codes are in the [command-line quick start](docs/user/README.md#quick-start-command-line).

## Modules

| Module | Contents |
|-|-|
| [`org.hl7.fhir.uml.core`](org.hl7.fhir.uml.core) | The library. Public API in the package `org.hl7.fhir.uml`. No runtime dependencies. |
| [`org.hl7.fhir.uml.cli`](org.hl7.fhir.uml.cli) | A thin command-line runner over the library. |
| [`org.hl7.fhir.uml.conformance`](org.hl7.fhir.uml.conformance) | Conformance tooling: compares the renderer's output with the oracle's on the feature, publisher and corpus suites. Not shipped. |

## Documentation

| Where | What |
|-|-|
| [docs/user/](docs/user/README.md) | User guide: supported syntax, styling, fonts, error model, known differences, reporting a problem |
| [docs/plan.md](docs/plan.md) | Architecture, clean-room rules, what "match" means, test data, work packages |
| [docs/features.md](docs/features.md) | Feature grid with corpus evidence and status |
| [docs/roadmap.md](docs/roadmap.md) | Milestones and gates |
| [docs/spec/](docs/spec) | Behaviour specs, one per area |
| [docs/decisions/](docs/decisions) | One record per design decision |
| [docs/handover/](docs/handover/README.md) | Hand-over package for the owners' clean-room analysis |
| [AGENTS.md](AGENTS.md) | Build, test and convention reference for contributors and automated agents |

## Clean room

This is a clean-room implementation. PlantUML's observable output is the target, but its source code, its packaged
standard library, its documentation text and examples, and code from its issues, forum or forks are forbidden input,
as is Graphviz source. Read [CONTRIBUTING.md](CONTRIBUTING.md) and [docs/plan.md §2](docs/plan.md) before
contributing.

## Contributing

There are many ways to contribute:

- [Report a diagram that renders wrongly](docs/user/reporting-problems.md) or
  [submit other bugs](https://github.com/FHIR/java-uml-renderer/issues), and help verify fixes as they land.
- Review the [source code changes](https://github.com/FHIR/java-uml-renderer/pulls).
- Engage with users and developers on the [#tooling stream on chat.fhir.org](https://chat.fhir.org/#narrow/channel/179239-tooling).
- Contribute features or fixes: see [CONTRIBUTING.md](CONTRIBUTING.md), and read its clean-room rules first.

To ensure a welcoming environment, we follow the [HL7 Code of Conduct](https://www.hl7.org/legal/code-of-conduct.cfm)
and expect contributors to do the same.

## Security

To report a security issue, please use the GitHub Security Advisory
["Report a Vulnerability"](https://github.com/FHIR/java-uml-renderer/security/advisories/new) tab. See
[SECURITY.md](SECURITY.md) for what counts and what to include.

## Licence

The project's own code is under the [MIT licence](LICENSE). The core jar also bundles third-party data (ArchiMate
library files and sprites, Open Iconic, Material Design Icons, and font metrics derived from DejaVu and Liberation
fonts) under their own licences; each work, its upstream pin and its licence text are in
[THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md). Changes are recorded in [CHANGELOG.md](CHANGELOG.md).

## More information

FHIR&reg; is the registered trademark of HL7 and is used with the permission of HL7.
