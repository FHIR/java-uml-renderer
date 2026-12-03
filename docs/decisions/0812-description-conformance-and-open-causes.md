# 0812 Description conformance results and open causes

Date: 2026-12-02. Work packages: WP-4.5, WP-4.2.

`DescriptionSuite` (copy of the `ClassSuite` pattern) scores the corpus files whose official SVG is typed `DESCRIPTION`
(`corpus-description`) and the probe folders (`features-description`), with `ours/` snapshots. T2 for this family means
invariants only, counted when the official output does not violate them as well (decision 0003).

| Suite | Cases | T0 | T1 | T2 |
|-|-|-|-|-|
| corpus-description | 248 | 243 | 210 | 190 |
| features-description (folders) | 19 | 15 | 13 | 13 |

The floors in `DescriptionSuiteTest` equal these numbers.

## Open causes

- T0: five files use `!include <archimate/Archimate>` (standard library, unsupported); probe CMP-02/h, where the oracle
  draws an activity-typed image with an error banner.
- T1: legend table spacing (shared Creole); the lollipop link type (CMP-08/d); a leading space in note Creole
  (j-note-creole); whitespace-only container titles; text sizes under `scale`; double-spaced names; a link from an
  unnamed `?` end; one `#eeeeee` fill.
- T2 (about 59 cases): shared layout-engine behaviour: lost same-rank constraints, direction-bias flips, gaps, notes in
  I6/I8, containment (I7) and area ratio.
