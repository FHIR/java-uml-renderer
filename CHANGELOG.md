# Changelog

All notable changes to this project are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project will use
[Semantic Versioning](https://semver.org/spec/v2.0.0.html) from its first release.

Design decisions behind each change are in [docs/decisions/](docs/decisions); progress against the milestones is in
[docs/roadmap.md](docs/roadmap.md).

## [Unreleased]

No version has been released yet. The current development version is `0.1.0-SNAPSHOT`. Work so far, by milestone:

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

### Changed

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

[Unreleased]: https://github.com/FHIR/java-uml-renderer/commits/main
