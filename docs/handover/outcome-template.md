# Outcome template for the clean-room analysis

Part of the [hand-over package](README.md). Copy this file to `docs/decisions/<number>-clean-room-analysis.md`, with the
number the owners allocate, and fill it in. Delete the guidance in italics.

---

# NNNN Outcome of the owners' clean-room analysis (WP-7.5)

Date: YYYY-MM-DD. Reviewers: *names or roles*. Decision record of the hand-over package:
[1407](../decisions/1407-handover-package.md).

## Scope

- Repository commit reviewed: `<full commit hash>` *(the package must have been refreshed to this commit)*.
- Modules and paths reviewed: *for example all of `org.hl7.fhir.uml.core/src/main/`, the CLI, the conformance module,
  `tools/stdlib/`, the bundled resources, the feature-case sources*.
- Out of scope, and why: *anything not reviewed*.

## Method

*How the review was done: reading order, which parts were read line by line and which sampled, whether anyone
permitted to read PlantUML source compared anything (and if so, outside this repository's process), tools used.*

## Findings

| # | Location | Finding | Severity | Disposition |
|-|-|-|-|-|
| 1 | *file / class / method* | *what was found* | *blocker / to fix / to note* | *fixed in decision NNNN / accepted because … / to be reworded* |

## Disclosures reviewed

*For each item of the package's [disclosures.md](../handover/disclosures.md) (1.1 to 7), the owners' conclusion:
accepted, accepted with a change, or rejected (with the change required).*

## Licence decision (D12)

- Project licence: *MIT confirmed / changed to …*.
- Bundled third-party data (see [licences.md](../handover/licences.md)): *accepted as is / changes required*.
- Open questions 1 to 7 of licences.md: *answer per question*.

## Conclusion

*Whether the code is accepted as clean, with which conditions.*

## Follow-up

- *Fix rounds required (each gets its own decision record and a package refresh).*
- *Changes to `docs/features.md`, `docs/plan.md` §12 (D9, D12) and `docs/roadmap.md` (M7) that follow from this record.*
