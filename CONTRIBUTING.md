# Contributing to java-uml-renderer

This document describes guidelines for contributing to this repository, a FHIR Foundation project.

To ensure a welcoming environment, we follow the [HL7 Code of Conduct](https://www.hl7.org/legal/code-of-conduct.cfm)
and expect contributors to do the same.

Before making a contribution, please familiarise yourself with this document, as well as our [LICENSE](LICENSE) and
[README](README.md). One rule overrides everything else: this is a **clean-room** implementation. Please read that
section before you write any code.

## Clean-room rules

PlantUML's observable output is the target; its implementation is not. The full rules are in
[docs/plan.md §2](docs/plan.md). In short:

**Never use as input:**

- PlantUML source code in any form or licence variant, including Smetana, its themes and its packaged standard
  library;
- decompiled, unpacked or listed PlantUML jars;
- code from PlantUML ports or forks, and Graphviz source code;
- code snippets from PlantUML's issues, forum, pull requests or history;
- PlantUML documentation text or examples copied into this repository.

**Allowed:**

- the documentation on plantuml.com, read but not copied;
- running PlantUML as a separate process and observing its output (spec work only);
- the corpus, the UML and SVG specifications, and the graph-drawing literature;
- HL7's own Apache-licensed code;
- third-party libraries read from their own upstream under a compatible licence (see
  [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)).

If you have read PlantUML or Graphviz source, say so before contributing code; you can still help with reports, test
cases and documentation.

## Creating issues

- **DO** use a descriptive title that identifies the problem or the requested feature.
- **DO** write a detailed description: the expected and the actual behaviour, and every issue (error or warning) the
  renderer reported.
- **DO** follow [docs/user/reporting-problems.md](docs/user/reporting-problems.md) for a diagram that renders wrongly:
  it lists what to include and has a template.
- **DO** say why a feature matters to your implementation guide; scope is set by evidence of use.
- **DO** subscribe to notifications for issues you create in case there are follow-up questions.
- **DO NOT** paste PlantUML source code or documentation text. Describing what PlantUML *draws*, or attaching the SVG
  it produced, is welcome.
- **DO NOT** report security issues in public; see [SECURITY.md](SECURITY.md).

## Building and testing

Java 17 or later is required; Maven comes with the wrapper. [AGENTS.md](AGENTS.md) is the reference for every build,
test and tooling command.

```sh
./mvnw verify                                              # all modules and tests
./mvnw verify -pl org.hl7.fhir.uml.core                    # one module
./mvnw verify -pl org.hl7.fhir.uml.core -Dtest=VersionTest # one test class
```

Do not run `./mvnw install`: it leaves snapshot jars in `~/.m2` that later `-pl` builds silently pick up.

The corpus runs need the corpus fetched (`python3 tools/corpus/fetch.py`) and the oracle output produced; see
[AGENTS.md](AGENTS.md#test). Corpus files and oracle output under `testdata/corpus/` are never committed.

## How work is done

- **Spec first.** Behaviour is written down in `docs/spec/<area>.md` from observed oracle output before it is
  implemented. Implementation works from specs, feature cases and stored oracle output, and never runs the oracle.
- **Evidence sets scope.** A feature is built when the corpus uses it; [docs/features.md](docs/features.md) records the
  evidence and status.
- **The ratchet only moves forward.** A change that makes any corpus file drop a tier fails, unless the same change
  updates `testdata/corpus/baseline/` and says why.
- **Decisions are recorded.** A design choice not covered by the plan gets a short record in `docs/decisions/`.
- **Keep the docs current.** Update `docs/features.md`, the relevant spec and the user guide with the change.

## Code conventions

- Java 17; the shipped library has no dependency beyond the JDK, produces SVG only and treats its input as untrusted.
  The library has no file, network or process access.
- Package root `org.hl7.fhir.uml`. Names follow [docs/plan.md](docs/plan.md), never the reference tool's structure.
- Every `.java` file carries the MIT licence header (`./mvnw license:format` adds it; the build checks it).
- Match the surrounding code.
- Bundling third-party data means adding it to [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) in the same change.

## Submitting pull requests

- **DO** submit all changes via pull requests (PRs) against `main`. They will be reviewed and potentially merged by
  the maintainers after a peer review that includes at least one maintainer.
- **DO** give PRs short but descriptive names.
- **DO** write a useful but brief description of what the PR is for and how it was verified.
- **DO** refer to any relevant issues and use
  [keywords](https://docs.github.com/en/issues/tracking-your-work-with-issues/linking-a-pull-request-to-an-issue) that
  close them automatically when the PR is merged.
- **DO** ensure each commit builds. The entire PR must pass all checks (CI runs `./mvnw verify`) before it is merged.
- **DO** address PR feedback in additional commits instead of amending.
- **DO** add an entry under `[Unreleased]` in [CHANGELOG.md](CHANGELOG.md) for user-visible changes.
- **DO NOT** submit "work in progress" PRs. A PR should only be submitted when it is considered ready for review.
- **DO NOT** mix independent and unrelated changes in one PR.

PRs are merged with a merge commit, so the individual commits are kept. Write each one to stand on its own:

- a plain imperative subject of 72 characters or fewer (no `feat:` style prefix), a blank line, then a short `- `
  bullet list of what changed;
- one logical change per commit.

## Licence

By contributing, you agree that your contributions are licensed under the project's [MIT licence](LICENSE).
