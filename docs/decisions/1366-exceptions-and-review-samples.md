# 1366 Graph T2 exceptions and the gate review samples

Date: 2026-12-04. Implementation and documentation session (stored official output, the decisions and the specs only; the oracle
was not run). Implements decision [1348](1348-owner-answers-after-m5.md) sections 2 and 7 (the exceptions and the review viewer data)
on the state left by [1365](1365-graph-member-offset.md); grammar and checks of [1353](1353-comparator-t0-exceptions.md). Library code,
the comparator and the tiers are unchanged.

> **Corrected by decision [1368](1368-review-fixes-tooling.md).** `fhir-henvisning-use-cases-claude` fails T2 only in its
> sequence image, so it is not a graph T2 exception: 42 graph T2 exceptions, graph T2 716 pass + 42 accepted of 758, rule-based
> 864 of 901 (sequence 743 of 762). The `%date` entry is a partial exception (the file also fails T1 on `scale N width` font
> sizes), so T1 has 0 accepted and 7 failing (99.59 %). T3 was not rasterised. The M4 component pool is survey type `component`
> (206). The figures below are kept as recorded on the day.

## Result

The corpus run of this session (`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`) reproduced the
committed baseline exactly: 1699 cases, T0 1699, T1 1692, T2 1620, T3 1699; no tier moved, so the baseline is not rewritten.

| Tier | pass | accepted (exception) | failing | raw rate | rate without accepted |
|---|---:|---:|---:|---:|---:|
| T0 | 1699 | 0 | 0 | 100.00 % | 100.00 % |
| T1 | 1692 | 1 | 6 | 99.59 % | 99.65 % (1692 of 1698) |
| T2 | 1620 | 43 | 36 | 95.35 % | 97.83 % (1620 of 1656) |
| T3 | 1699 | 0 | 0 | 100.00 % | 100.00 % |

Over the 1658 files that produced an image: T1 1651 (99.58 %, 99.64 % without the accepted file), T2 1579 (95.24 %, 97.77 % without
the 43 accepted files).

T2 by type (files that produced an image):

| Family / type | pass | accepted | failing |
|---|---:|---:|---:|
| graph, all | 715 of 758 | 43 | 0 |
| graph: class and object (CLASS) | 460 of 484 | 24 | 0 |
| graph: description | 232 of 248 | 16 | 0 |
| graph: state | 12 of 15 | 3 | 0 |
| graph: legacy activity | 11 of 11 | 0 | 0 |
| rule-based, all | 864 of 900 | 0 | 36 |
| sequence | 743 of 761 | 0 | 18 |
| activity | 25 of 42 | 0 | 17 |
| JSON | 3 of 4 | 0 | 1 |
| mindmap, WBS, YAML | 91, 1, 1 (all) | 0 | 0 |

**Graph T2 with the exceptions: 715 pass + 43 accepted = 758 of 758; no graph file fails without a listed reason.** The rule-based
failures are not exceptions (the owners authorised exceptions for graph T2, generated note ids and `%date` only).

## 1. Graph T2 exceptions (1348 sections 2, 5 and 7)

`testdata/corpus/baseline/exceptions.md`, section "T2 (graph)": one per-tier entry per file, 43 files, in the grammar of 1353
(file, `T2`, cause, decision and spec reference). The causes are copied in brief from the records that found them; none is new:

| Code | Cause | Files | Source |
|---|---|---:|---|
| O | only "same rank in official, not in ours" (1 to 4 pairs): order inside a rank, the crossing tie-break, not derivable; inside clusters also the cluster grid | 30 | 1365, graph-layout.md 19.2, 19.3 (`phrsfm relationships`: 1363 item 5, wide-tree compaction, 20.4 of round 3B) |
| N | notes whose slot within a rank is crossing order (I6, I8, I9): `screening-model-en/ru/uz`, `MII-PRO`, `fhir-henvisning-logisk-model` (also the main direction), the state files `microbiology-workflow`, `referral-states` | 7 | 1365, graph-layout.md 20.4 (round 3A) |
| R | `IDEA4RC_DATAMODEL`, `IDEA4RC_ModelOverview`: order inside the rank and the edge control-point margin (5 against 8) | 2 | 1365, graph-layout.md 20.6 (round 3B) |
| A | `ansforge/prescription`: canvas area 1.91, note side of R-N3 not derived | 1 | 1365 item (a), 20.4 |
| C | `gravitate-health/overview`: containment added (cluster layout, C1 not applied) | 1 | 1365, 1363 item 1, 20.1 (round 3B) |
| I9 | `fhir-sdhr-resource-model`: edge labels over a node, the arrangement differs | 1 | 1365, 1356 |
| T | `fhir-henvisning-use-cases-claude`: three section titles 5 px off (plain-theme text offset, not layout) | 1 | 1365, 1360 request 9 |
| | **total** | **43** | |

By type and cause: class and object 24 (O 15, N 5, R 2, A 1, I9 1), description 16 (O 14, C 1, T 1), state 3 (O 1, N 2). Each entry names the pair, note or edge the
comparator reports so that a reviewer can find it in the viewer. `fhir-sdhr-resource-model` now has two entries (T1 `%date`, T2);
`microbiology-workflow` has a T2 entry and still fails T1 (below).

**Generated note ids (1348 section 7): no entry.** As in 1353, none of the seven files that fail T1 in this run has a generated
note name (`GMN`, `GN`) in its T1 issues (checked in the stored reports); an entry would be a stale exception and
`merge_scorecards.py` rejects it. **`%date`:** the entry for `tewhatuora/fhir-sdhr/.../fhir-sdhr-resource-model.plantuml` stands
(its T1 issues still contain the oracle's date `02/12/2026`).

**Not exceptions, still failing T1 (`scale N width` font sizes, 1348 section 7 "fix"):** `HL7/cgm/.../flow.plantuml` (activity),
`TEHIK-EE/ig-ee-allergy/.../sample.plantuml`, `IHE/pharm-mm/.../order-statuses.plantuml`,
`hl7-eu/laboratory/.../microbiology-workflow.plantuml` (state), `hl7ch/ch-vacd/.../concept-mappings.plantuml`,
`HL7/davinci-pct/.../gfe_coordination.plantuml` (description), and `fhir-sdhr-resource-model` (class; accepted for `%date`, and
fails on the same font sizes). Causes in 1356 and 1364 (stalled item 4): the natural width of the layout is outside the scale window.

**Not exceptions, rule-based T2 (36):** sequence 18 (1357 section D), activity 17 (1351, 1357), JSON 1. They are listed for the
owner in the M1/M2 summary (section 2).

## 2. Review viewer data (1348 section 2)

**Filter.** `python3 tools/review/build.py` reads the new entries with its own parser (no code change needed): over the corpus the
`exceptions` selection holds 45 pairs of 44 files (the 43 graph T2 files, one of them with two images, and the Salt file-level
entry; the `%date` file is one of the 43). Checked headless (Chrome `--headless --dump-dom` on
`index.html#ref=...elpBody-map-cs...&filter=exceptions`): the position reads `11 / 45`, the badges `T0 pass`, `T1 pass`,
`T2 FAIL (exception)`, `T3 pass`, `failing: T2`, `exception`, and the exception line shows the tier and the cause from
`exceptions.md`. The abbreviated `IHE/pharm-mm/.../*` file-level entry still matches nothing in the viewer (known, README).

**Review lists**, under `testdata/corpus/baseline/review/` (references only, never corpus content), generated by
`tools/review/make_sample.py` (stdlib, deterministic; `--check` for drift; `tools/review/test_make_sample.py`, 11 unittest cases on
synthetic data), with a README holding the selection rule and the open commands:

| List | Files | Failing | With an exception | Repositories |
|---|---:|---:|---:|---:|
| `m3-sample.txt`: class (pool 354) | 30 | 10 | 10 | 30 |
| `m3-sample.txt`: object (pool 79) | 15 | 4 | 4 | 11 |
| `m4-sample.txt`: description family (pool 248) | 30 | 10 | 8 (+2 failing T1 only: `gfe_coordination`, `concept-mappings`) | 29 |
| `m4-sample.txt`: state (all) | 15 | 5 | 3 | 12 |
| `exceptions.txt` | 44 (43 T2, 1 T1, one file in both) | 44 | 44 | |
| `m1-failing-t2.txt` (sequence) | 18 | 18 | 0 | |
| `m2-failing-t1.txt` (activity) | 1 | 1 | 0 | |
| `m2-failing-t2.txt` (activity 17, JSON 1) | 18 | 18 | 0 | |

Selection rule (M3/M4): pools by scorecard type and survey type (class = `CLASS` + survey `class`; object = `CLASS` + survey
`object`; component = every `DESCRIPTION` file; state = all `STATE`); failing files (any tier, accepted included) get
`min(failing, ceil(N / 3))` places; the failing part alternates exception files and failing files without one; each part is dealt
round-robin over repositories ordered by `sha256("1366" + name)`. The 51 files the oracle draws as class but the survey types as
component, sequence or use case are in no pool (their class-family results are covered by the scorecard and, where failing, by
`exceptions.txt`). Every exception is in `exceptions.txt`, so plan section 5 ("every exception") is met by that list together
with the samples.

`m1-m2-summary.md` (same folder) lists the M1 and M2 failing files with their recorded causes (1343, 1344, 1351, 1356, 1357, 1364)
and the gate arithmetic: M1 meets its numbers (T2 743 of 761, 97.6 %); M2 is T0 139, T1 138 (99.3 %), T2 121 of 139 (87.1 %),
under the 90 % of plan section 8 because of activity (25 of 42). No M1 or M2 file is an exception.

## 3. Documentation, baseline

- `docs/features.md` (reading notes) and `docs/roadmap.md` (below the progress table) point to the exceptions and the review
  lists; `tools/review/README.md` has a section on `make_sample.py`; `AGENTS.md` repository layout now names
  `testdata/corpus/baseline/review/` and `tools/review/` (the latter had no row). `docs/plan.md` needs no change: section 5 already
  describes the exceptions and the T3 sample.
- No tier moved, so `merge_scorecards.py --approve` was not run and `scorecard.json` is unchanged. `merge_scorecards.py` passes
  (no stale, unknown or unreferenced entry); `tools/corpus/test_merge_scorecards.py` and the `tools/review` unittests pass.

## Open points for the owners

1. **Review the 43 graph T2 exceptions** (`exceptions.txt` in the viewer). 30 are crossing-order files whose only failure is a
   same-rank pair; the other 13 have a recorded partial cause each. An entry becomes stale the day its file passes, and the tool
   then asks for its deletion.
2. **M2 T2 is 87.1 %**, under the 90 % gate, because of activity (25 of 42); decision 1357 owner point 3 (a global-placement model
   or accepted losses) is still open, as is the 95 % bar reading (1348 section 3).
3. **The seven `scale N width` T1 files** stay failing as instructed (1348 section 7, "fix"); they wait on the layout (1356, 1364).
4. **Generated note ids**: no file fails T1 for them; if the owners know of three such files, the run of 1366 does not show them.
5. **Sample pools**: the M4 sample draws from the whole description family (component, use case, deployment and the few
   survey-unknown files); if the owners want component diagrams only (survey type `component`, 206 files), change the pool in
   `make_sample.py` and regenerate.
