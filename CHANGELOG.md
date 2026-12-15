# Changelog

All notable changes to this project are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

Design decisions behind each change are in [docs/decisions/](docs/decisions); progress against the milestones is in
[docs/roadmap.md](docs/roadmap.md).

## [Unreleased]

The current development version is `0.0.3`.

## [0.0.2] - 2026-12-15

### Added

- [docs/plantuml-feature-inventory.md](docs/plantuml-feature-inventory.md): documented PlantUML features compared with
  what this renderer does, with the gaps that are candidates to add, the features already decided out of scope, and
  places where the existing documentation disagrees with the renderer's behaviour.

### Changed

- `scratch/` is ignored through `.gitignore` instead of each clone's `.git/info/exclude`.
- User documentation corrected to match the renderer (decision 1448): the `<style>` rules class and object diagrams
  honour, the inputs that get the out-of-date "only sequence diagrams can be rendered" message, `!definelong` with
  arguments (supported), and `skinparam lifelineStrategy` (accepted, no effect, as in PlantUML).

### Fixed

- Unlabelled parallel links between supported neighbouring nodes in the same container can fan out in declaration
  order in class, object, description, state and legacy activity diagrams. This includes member-qualified class
  links, map-row links and supported nodes stacked in left-to-right layouts.
- `url of X is [[...]]` now links a class in a class diagram, as `class X [[...]]` does; before, the line was accepted
  and the class got no link. `url of` and `url for` in class and object diagrams resolve a short name from the package
  the line is written in, as a relation does, and work before the element's declaration in object diagrams too
  (decision 1446). The user documentation now says that the line is an error in sequence diagrams, that a qualifier
  (`A [key] -- B`) is read and not drawn (as in PlantUML's stored output), and what happens to a bare participant or
  class name that starts with `$`.
- Draw Creole `<back:colour>` highlights in labels, notes, legends and table cells, and accept single-column tables
  in sequence notes; before, only tables of one-cell rows failed (decision 1447).
- Preserve single-column tables in multi-line notes, including stereotyped notes, and keep pipe rows in member bodies
  and Creole text in bracketed descriptions from selecting the activity diagram family (decision 1447).
- Plain component and deployment diagrams draw `port`, `portin` and `portout` on container borders, with their
  labels and links. [Decision 1445](docs/decisions/1445-description-diagram-ports.md)

## [0.0.1] - 2026-12-09

First release, marked experimental in the README. Work in this release, by milestone:

### Added

- **M0 Foundations.** Maven build with the wrapper, three modules (`org.hl7.fhir.uml.core`, `.cli`, `.conformance`)
  and a licence-header check; a pinned corpus manifest of 1,730 PlantUML files from 232 FHIR IG repositories with
  fetch tooling; an oracle runner outside the reactor; feature and publisher test cases with committed oracle output;
  and the tiered comparison harness (outcome, content, geometry, raster) with a ratcheted corpus scorecard.
- **M1 Sequence diagrams** and the shared pipeline: preprocessor (`!include`, variables, conditionals, procedures,
  `%date()`), Creole text, text measurement, `skinparam` and `<style>` styling, and SVG output.
- **M2 Trees and flows:** mindmaps, current-syntax activity diagrams, JSON and YAML diagrams, work breakdown
  structures.
- **M3 Graph layout engine** with class and object diagrams.
- **M4 Remaining graph types:** component, deployment, use case and state diagrams, and legacy-syntax activity
  diagrams.
- **M5 Long tail:** themes, `monochrome`, Open Iconic icons and sprites in every family, teoz-only sequence syntax,
  `newpage` and multi-block files, non-Latin text, the ArchiMate and Material libraries with rerunnable generators in
  `tools/stdlib/`, and error parity on files the oracle rejects.
- **M7 Hardening:** `Limits` on input size, expansion, nesting, elements, macro work, output size and layout time;
  optional built-in font metrics for host-independent text measurement; a command line with options for every limit,
  built-in font metrics and a fixed clock; user documentation in `docs/user/`; the hand-over package for the owners'
  clean-room analysis in `docs/handover/`; font-metrics sidecars and font evidence on test failures; and cross-host
  corpus runs on Linux and Windows with committed per-host baselines.

- **External review hardening:** `Issue.code()`, a stable kind for each issue (an image generated more than once, a
  changed or too-long image name, time budgets, internal errors); `RenderBudget`, a total time budget shared by many
  renders (CLI `--total-budget`); `IdPrefix`, optional prefixes that make each image's ids unique (`off`, `auto`, or
  a value; CLI `--id-prefix`); the CLI reads `SOURCE_DATE_EPOCH` when `--clock` is not given; a user guide page on
  hosting the renderer. `Issue` equality now includes the code, so an `Issue` built without one (`GENERAL`) no longer
  equals a coded issue with the same text.
- **Release builds:** publishing a GitHub release tagged `v<version>` builds that version and attaches the core jar,
  its sources and javadoc jars, a standalone CLI jar (`java -jar`) and `SHA256SUMS` to the release
  ([docs/releasing.md](docs/releasing.md)).

### Changed

- Image names are portable: characters that some platform forbids in file names (such as `:`) become `_`, and Windows
  device names get a `_`, with a warning; names longer than 255 UTF-8 bytes are an error. **Images whose declared
  name held such a character are renamed** (`UseCase 1: ePRO` is now `UseCase 1_ ePRO.svg`).
- An `OutOfMemoryError` during a render is no longer turned into an issue; it reaches the caller.
- JSON and YAML blocks stop at their own layout budget instead of only bounding each step separately.
- Raw SVG attribute values are checked against a safe alphabet before they are written.
- The CLI writes paths under its start folder relative to it in diagnostics.
- `Version.get()` reports the Maven project version the jar was built with, so the pom is the only place the version
  is set.

- The repository moved from a personal account to the [FHIR organisation](https://github.com/FHIR/java-uml-renderer).
- CI uses the current GitHub Actions releases, pinned to commit SHAs, with Dependabot proposing updates. Test failures
  on the Linux CI runner are reported as warnings until the cross-platform work makes the font-dependent tests pass
  there; build errors and missing or inconsistent test results still fail the job.

### Not yet done

- Font-dependent tests pass only on the macOS reference host; making them pass on Linux, so CI can gate on test
  failures again, is open (decision 1439).
- The owners' clean-room analysis of the hand-over package (WP-7.5) and the 1.0 release (WP-7.7).
- Integration into `org.hl7.fhir.core` and the FHIR IG publisher (M6), deferred until the owners socialise a complete
  pass.

[Unreleased]: https://github.com/FHIR/java-uml-renderer/compare/v0.0.1...HEAD
[0.0.1]: https://github.com/FHIR/java-uml-renderer/releases/tag/v0.0.1
