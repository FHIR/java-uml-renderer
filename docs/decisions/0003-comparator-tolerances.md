# 0003 Comparator tolerances: calibration and proposal

Date: 2026-12-02. Work package: WP-0.4. **Status: ACCEPTED for the first pass at gate M0 (2026-12-02), explicitly provisional.** For sign-off at gate M0. Design: `0002-comparator-design.md`.

## What was measured

Plan section 5 asks for calibration by comparing the oracle against itself across two environments.
Only one machine and one PlantUML version (1.2026.10) were available, so the "second environment"
was produced by running the `plantuml` command as a black box with one setting changed. Same
invocation as `tools/oracle/run` (`--svg --disable-metadata --no-error-image`, SANDBOX, config file),
on 214 corpus files without `!include` (40 per type, fewer where the corpus has fewer: SEQUENCE 40,
CLASS 40, DESCRIPTION 40, MINDMAP 40, STATE 14, ACTIVITY 40 of which 31 rule-based and 9 graph),
seed 7. Each variant is compared with the stored official output:

| Variant | Setting added to the config | What it stands for |
|---|---|---|
| control | `!pragma layout dot` | For SEQUENCE, MINDMAP and new ACTIVITY the layout engine plays no role, so this is a plain re-render |
| helvetica | `skinparam defaultFontName Helvetica` | Another sans font with nearly Arial widths |
| verdana | `skinparam defaultFontName Verdana` | A wide sans font |
| courier | `skinparam defaultFontName Courier New` | Extreme: monospace |
| dot | (the control; for graph types) | Another layout engine, Graphviz `dot`, instead of Smetana; stands for "a different implementation of the layout" |

The calibration script is not committed (it is ten lines of Python around the commands above). The
corpus selection and numbers can be reproduced with `--suite` runs of `ConformanceCli` between a copy
of the official files and each variant.

## Results

Rule-based family (111 files per variant):

| Comparison | Canvas width delta, median / p90 / max | Canvas height delta, median / p90 | Largest element shift, median / p90 | Files passing T2 at 2% / 2 px |
|---|---|---|---|---|
| control (re-render) | 0 / 0 / 0 | 0 / 0 | 0 / 0 | 111 of 111 |
| helvetica | 5.4-6.3% / 6.9-8.9% / 11.9% | 2.9-5.4% / 5.6-7.8% | 6.7-7.9 px / 14-20 px | 8 of 111 |
| verdana | 2.9-3.3% / 4.1-5.2% / 8.2% | 0.8-1.3% / 1.7-2.2% | 2.7-4.5 px / 10-13 px | 14 of 111 |
| courier | 11-13% / 15-20% / 25.6% | 0.9-1.6% / 2.3-10.6% | 11-17 px / 28-37 px | 8 of 111 |

Graph family (103 files per variant), area ratio ours/official, new invariant violations
(ours has it, the oracle's own output does not), "same rank" violations:

| Comparison | Area ratio min / median / max | Files with a new invariant violation | Files with a rank violation | Files passing T2 |
|---|---|---|---|---|
| helvetica | 0.78 / 0.87-0.94 / 1.03 | 0 | 1 | 102 of 103 |
| verdana | 0.96 / 1.03-1.06 / 1.13 | 1 | 0 | 102 of 103 |
| courier | 0.94 / 1.08-1.12 / 1.22 | 0 | 1 | 102 of 103 |
| dot vs smetana | 0.77 / 1.00-1.22 / 2.07 | 3 | 5 | 93 of 103 |

T1 (hard gate): 205, 204, 204 and 205 of 214 files pass for the four variants. The failures are real
content differences between settings, not tolerance problems: with the font change some activity
diagrams (rule-based form) are drawn at a different scale, so their font sizes differ (5 of 31), two
sequence diagrams differ similarly, and with `dot` the oracle itself draws different links than with
Smetana (class and state diagrams gain or lose links to notes, and gain dashed lines).

T3 similarity (F-measure of ink within 2 px): control 1.000 for every file; font variants median
0.54-0.81, p10 0.35-0.61; `dot` for graph diagrams median 0.47. T3 is highly sensitive to any text
width change, as expected.

Oracle-versus-itself on the full corpus (1,700 cases, 1,659 rendered; 327 duplicates skipped): T0, T1,
T2 100%; T3 100% (similarity exactly 1.0 for every image). Comparing the committed fixtures with
mutations: changed text, link target, colour or a removed link fail T1; a 1 px shift passes and a 6 px
shift fails T2; moving one participant past another fails T2 on order; a wider canvas fails T2 by family;
overlapping nodes fail the graph invariants; an invisible change in the model only (stroke made
transparent) fails T3 alone; missing or extra images, or error versus success, fail T0.

## Findings

1. **The rule-based bar (2% canvas, 2 px) is only meaningful with identical font metrics.** Across
   fonts the canvas moves 3 to 13% and elements move 3 to 17 px at the median; no choice of a
   tolerance that is still a useful check absorbs that. On the same machine, font set and settings the
   oracle reproduces itself exactly (zero deviation), so the starting values are not too tight for the
   case that matters: our renderer measuring text the way the oracle does (plan section 6.4).
2. **Graph invariants are robust to font changes** (area ratio 0.77 to 1.22, one new violation in 103) and
   mostly robust even to a different layout engine (area up to 2.07 once; 5 of 103 rank violations,
   3 of 103 new invariant violations). The 0.6 to 1.6 band holds for all font variants.
3. **The oracle breaks the plan's invariants itself in 5% of graph images** (145 violations in 40 of
   758 corpus images: edges through nodes, labels on nodes, overlapping nodes). Judging ours only
   against violations the official does not have is the workable form of the gate.
4. **Inferring the main direction from the drawing is unreliable for near-square layouts**: with a plain
   comparison, 5 of 103 graph files flipped under the Courier font. It is now enforced only when the
   official is clearly one way (links' horizontal extent more than 1.3 times the vertical, or the
   reverse).
5. **Per-run noise is nil, cross-environment noise is large.** The scorecard therefore records the oracle
   version, layout engine and font hash, and the CLI warns when a baseline was made against another.

## Proposed final numbers (for sign-off)

| Setting | Starting value | Proposal | Basis |
|---|---|---|---|
| Rule canvas width/height | 2% | keep 2% | Exact re-render; font-dependent otherwise |
| Rule element position | 2 px | keep 2 px | Same |
| Rule element order | tie within 2 px | keep | |
| Graph area ratio | 0.6 to 1.6 | keep 0.6 to 1.6 | Font variants 0.77 to 1.22; one dot outlier at 2.07, one at 1.61 |
| Graph overlap slack | 1 px | keep | |
| Same-rank slack | 2 px | keep | |
| Direction margin | (none) | 1.3 | Finding 4 |
| T3 pass | 0.90, tracked | keep 0.90 as a "review this" flag, never a gate | T3 results above; sensitive to any text change |
| Invariants | all must hold | must hold unless the official breaks the same one | Finding 3 |

Two further proposals:

- **Pinned fonts for the gate.** The M7 numbers (95% of rule-based files within tolerance) can only be
  reached if the official output and our text metrics come from the same font set. The baseline records the font
  hash; a gate run against a baseline made with another hash should be reported as
  "not comparable", not as a regression. Calibration against a second machine (Linux, no Arial) is
  still open and should be done when one is available.
- **Wrapping.** T1 compares text word by word so that wrapping does not matter; T2 matches wrapped runs
  by their text, so differently wrapped labels are simply unmatched and the "at least half matched"
  rule guards against a vacuous pass. If measurements of our renderer show wrapping differing often,
  matching by word position is the next step.

## Limits of this calibration

- One machine, one oracle version; the "second environment" is a changed font or layout engine, not
  another operating system or Java version. Differences caused by those (anti-aliasing, hinting,
  `textLength` rounding) are not measured.
- 214 files of 1,659; file selection was random per type, not stratified by size or feature.
- Only files without `!include` were used, since the runner's include expansion lives in the runner.
- Font substitution rules differ by platform; "Helvetica" and "Verdana" exist on this macOS machine.
- The graph T2 bar is checked on shape, not on ours: the oracle's alternative layout is a proxy for a
  clean-room layout, and a clean-room layout may differ more than Graphviz does from Smetana.
- Per-edge direction hints are not checked (need the source); `linkDirectionAgreement` is recorded only.

## Revision record (provisional acceptance)

The numbers in "Proposed final numbers" are accepted as working values only. They were calibrated on one
machine, one oracle version (1.2026.10) and a 214-file sample. They MUST be revisited:

1. After the first real scorecard exists (end of M1), against our renderer's actual deviations.
2. At every milestone gate (M1-M5), alongside the plan's D1 re-examination.
3. After the owners' manual review of the finished renderer (WP-7.5), and after the cross-platform run (WP-7.3),
   which supplies the second machine/font set this calibration lacked.

Any change to a tolerance is made here (dated entry below) and in the comparator defaults in the same commit,
and the baseline scorecard is re-approved with the reason stated. Never loosen a tolerance silently to pass a file.

| Date | Change | Reason |
|---|---|---|
| 2026-12-02 | Initial values accepted | Gate M0 |
| 2026-12-02 | Flagged for revision (no change yet): graph-family same-rank tolerance of 2 px is too tight | WP-3.1 found only 66% of single-dash edges in the corpus land within 2 px of the same rank in the oracle itself (80% within 6 px), and direction hints across container borders are broken 23.5% of the time. The graph T2 bar must be judged against violations the official output does not also have. Revise when the graph comparator is first run on our output (M3). See `docs/spec/graph-layout.md`. |
| 2026-12-02 | Graph-family T2 (WP-3.8): same-rank slack 2 px -> 6 px (`Tolerances.rankPx` default and `GraphInvariants.SAME_RANK`). The graph check now runs `GraphInvariants` (graph-layout.md section 13) on both drawings and counts only violations ours has and the official does not. Without the source, same-rank constraints are read from the official: a link whose ends lie within 1 px on the rank axis there must be within 6 px in ours. Forward and up constraints are not read, because the oracle's ranks cannot tell them apart from incidental placement. I1 (direction) and I12 (area) are left to the existing direction and area checks. | First run of the graph comparator on our output (371 rendered corpus class files). The old rule (2 px, every link the official holds on one rank) failed 56 files on rank, 50 of them on rank alone; corpus T2 was 281/371. Reading forward and up constraints from the official's ranks as well was too strict (T2 256). The adopted rule gives T2 290/371. The 81 remaining files are I3 39 (32 on I3 alone), I10 18, I8 16, direction 15, I9 15, area 6, containment 3 and I6 1: real layout differences, not tolerance artefacts. This is a loosening of 4 px for rank only, measured against the WP-3.1 evidence that the oracle itself puts just 66% of one-rank edges within 2 px (80% within 6 px). Other graph numbers are unchanged. |
