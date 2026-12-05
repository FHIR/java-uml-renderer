# 1368 Review fixes in the conformance tooling, the review lists and the records (two-model review, scope B)

Date: 2026-12-04. Implementation and documentation session (stored official output, decisions and specs only; the oracle was not
run). Inputs: the combined findings of two independent reviews (Opus 5.5 and Sol 6.2) of `git diff 44a581c4..HEAD` without the core
library's main code (scope B: the comparator, the suites, `tools/corpus`, `tools/review`, `tools/stdlib`, the baseline and the
records); decisions [1348](1348-owner-answers-after-m5.md), [1353](1353-comparator-t0-exceptions.md),
[1355](1355-material-implementation.md), [1358](1358-graph-t1-residue-and-i10.md), [1366](1366-exceptions-and-review-samples.md),
[1367](1367-review-fixes-core.md). Each finding was checked against the code or the stored output before it was fixed; all eleven
held.

## Result

Corpus run (`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`): **no file gained or lost a tier**
(T0 1699, T1 1692, T2 1620, T3 1699 of 1699 cases, as before). Two things changed: how the counts are classified, and the baseline
format. `--approve` rewrote `scorecard.json` with the same tier results plus two new fields, `perImage` on the three
multi-image cases and `t3Skipped`; the ratchet passed.

| Tier | pass | accepted | partial (failing) | failing, all | raw rate | rate without accepted |
|---|---:|---:|---:|---:|---:|---:|
| T0 | 1699 | 0 | 0 | 0 | 100.00 % | 100.00 % |
| T1 | 1692 | 0 | 1 | 7 (6 + 1 partial) | 99.59 % | 99.59 % (1692 of 1699) |
| T2 | 1620 | 42 | 0 | 37 | 95.35 % | 97.77 % (1620 of 1657) |
| T3 | 1699, passed (not rasterised: 1658 skipped) | 0 | 0 | 0 | not measured | not measured |

Over the 1658 files that produced an image: T1 1651 (99.58 %), T2 1579 (95.24 %, 97.71 % without the 42 accepted files).

T2 by family. A file now counts once in each family it has an image of. `fhir-henvisning-use-cases-claude` has a description image
and a sequence image, so it is in both.

| Family / type | pass | accepted | failing | of |
|---|---:|---:|---:|---:|
| graph, all | **716** | **42** | 0 | 758 |
| graph: class and object | 460 | 24 | 0 | 484 |
| graph: description | 233 | 15 | 0 | 248 |
| graph: state | 12 | 3 | 0 | 15 |
| graph: legacy activity | 11 | 0 | 0 | 11 |
| rule-based, all | **864** (95.9 %) | 0 | 37 | 901 |
| sequence | 743 (97.5 %) | 0 | 19 | 762 |
| activity | 25 (59.5 %) | 0 | 17 | 42 |
| JSON | 3 (75 %) | 0 | 1 | 4 |
| mindmap, WBS, YAML | 91, 1, 1 (all) | 0 | 0 | 93 |

**Graph T2: 716 pass + 42 accepted = 758 graph files, none failing without a listed reason.** Read this as "N pass + M accepted",
never as 758 passing. **Rule-based T2:** 864 of 901 across all rule-based files (95.9 %, above the 95 % bar). Per family, activity
(59.5 %) and JSON (75 %) are under it. The 95 % question of 1348 section 3 stays open; both readings are reported here.

The accounting change compared with 1366: one file moves from "graph T2 accepted" (43) to "rule-based T2 failing" (36 to 37,
sequence 18 to 19). Its graph image passes, so the graph unit counts 715 to 716 pass. This is not a tier loss: the file failed T2
before and still does. Only its classification changed.

## Findings

1. **A rule-based failure was filed as a graph T2 exception.** Confirmed: the stored diffs of
   `fhir-henvisning-use-cases-claude.puml` show `FHIR_Henvisning_UC_Overview` (GRAPH, DESCRIPTION) passing every tier, and
   `FHIR_Henvisning_Use_Cases` (RULE, SEQUENCE) failing T2 on three section titles 5 px off. `CaseComparator` gave the case the
   family of its first image. Fix: the entry is removed. `Scorecard` writes `perImage` (name, family, type, T1 to T3) for a
   case with several images. `merge_scorecards.py` counts family units per image and rejects a T2 exception that has no failing
   graph image. The viewer marks each image with its own tiers. `make_sample.py` reads families per image for the pools and the
   M1/M2 lists, so the file is now in `m1-failing-t2.txt`. The numbers are corrected in 1366 (note), `features.md`, `roadmap.md`,
   `m1-m2-summary.md` and the review README.
2. **The `%date()` exception hid a second T1 cause.** Confirmed: the stored T1 issues of `fhir-sdhr-resource-model` include
   the font sizes under `scale max 340 width` (1341 owner decision 1, which the owners asked to have fixed, not excepted). Fix:
   the grammar gets a partial marker, `(partial: also fails for <cause>)`, documented at the top of `exceptions.md`.
   `merge_scorecards.py` counts a partial exception as failing and prints `accepted 0, partial 1, failing 6 (+1 partial) = 7
   not accepted`. The viewer shows `FAIL (partial exception)` and `exception (partial)`. The entry keeps the `%date` cause.
   T1 is 99.59 %, not 99.65 %.
3. **`make_sample.py --out` could delete foreign `*.txt` files.** Confirmed: it removed every `.txt` in the folder that it
   would not write. Fix: it removes only `.txt` files whose first line is its own header line (`stale_lists`, test
   `test_out_removes_only_files_it_wrote`).
4. **The I10 layout unit read typography as scale.** Confirmed in code (the unit was the most common font size over the base
   size, and `SCALE` matched `scale -3` and `scale : int`). The stored output shows the error in practice:
   `microbiology-workflow` and `concept-mappings` (`scale max N width`) had units of 0.710, but their edges and their 14 px
   texts say 0.828 and 0.765. Fix: `LayoutUnit` reads the last `scale` statement with the renderer's statement grammar
   (scale.md sections 2 and 11): `scale N` and `A/B` give the factor, capped at 4. A link (`scale -3`), a member
   (`scale : int`), a stray word or `scale 0` is no statement. For the fitting forms, whose factor depends on the natural size
   that the output does not carry, the unit is the most common stroke width of the paths inside link groups. That width is 1
   by default and is scaled like every number; on the eleven fit-form graph files of the corpus it equals the 14 px text ratio
   wherever that is unambiguous. Font sizes are no longer used. Tests: half scale with 7 pt labels gives 0.5, not 0.25; link and
   member lines; fit form from the edges. Corpus: no file changed T2.
5. **Missing error metadata let T0 pass.** Confirmed (`FirstErrorLineTest` expected the pass). Fix: where the oracle names a
   first error line, a missing, empty or malformed `errors` list on our side fails T0 with a `t0Reason`. Tests updated
   (`FirstErrorLineTest`, `ComparatorTest`). The suites' metadata path is fixed too. `SequenceSuite.firstError` no longer
   falls back to a warning (a generic line-0 error instead). `errorsJson` and the notes arrays of the sequence, activity,
   data and tree suites use the new `Json.quote`, which escapes `"`, tab, CR and every control character. No corpus or
   feature file fails T0 under the stricter rule (T0 1699).
6. **Exception validation accepted malformed entries.** Confirmed: `T22:` became a file-level waiver, and `T2: decision 9999`
   passed. The printed "65 files" counted `@startsalt`, `SALT`, `dm-dispense` and similar words. Fix: a tier list must be
   `T0` to `T3` followed by a colon (anything else that starts `T<digit>` is an error). A per-tier entry needs a cause before
   its reference. `decision NNNN` must name an existing `docs/decisions/NNNN-*.md`, and `docs/spec/x.md section n` an
   existing file with a heading numbered `n`. In a file-level entry every path-like backticked span must be a manifest file;
   other words are not counted. The abbreviated `IHE/pharm-mm/input/images-source/*` entry now lists its eight files in full,
   which also fixes the viewer's non-matching entry noted in 1366. Count now: 56 corpus files (42 per-tier, 14 file-level only).
   Ten new tests in `test_merge_scorecards.py`.
7. **Review package gaps.** Confirmed: the viewer made no item for a case with no SVG on either side (the scored T0 failure
   `ERR-12-kind-dot-body-error` was invisible to `failing`). Such a case is now one item with no image, marked `no image on
   either side`. The M4 component pool was the whole description family; it is now survey type `component` with a graph
   `DESCRIPTION` image (206 files; the sample draws 30: 10 failing, 8 of them with an exception, from 29 repositories). `exceptions.txt` now lists each file once (the `%date` file was listed twice) and adds the
   Salt file under "file-level exception (the oracle renders it, we do not)". Lists regenerated; `--check` is clean.
8. **`DeclaredDirection` followed includes outside the source root.** Confirmed (absolute paths, `..` and symbolic links were
   all followed, with no size cap). Fix: an include is read only when its real path is inside the root that the suites' include
   resolver uses (the case folder, the corpus `src/`), as `SequenceSuite.resolver` does. No file over four times the renderer's
   source limit in characters is read. Test `includesStayInsideTheSourceRoot`.
9. **Docs.** Plan section 5 now states the graph T2 bar with listed exceptions (1348 section 2), the per-tier and partial rule,
   and the per-image family. The roadmap gate text follows. 1364's link points to `1353-comparator-t0-exceptions.md`. The
   "758 of 758" claim is restated as "716 pass + 42 accepted".
10. **T3 was reported as measured.** Confirmed: every stored corpus diff has T3 `skipped`. The tier definition is unchanged
    and rasterisation stays off. Reporting: `CaseResult.t3Skipped()`; the scorecard writes `t3Skipped` per case and in the
    totals; `merge_scorecards.py` prints `passed (not rasterised: N skipped)`. 1355's claim that the three Material files
    "pass T3" is corrected there.
11. **Community icons whose upstream author is Google.** Confirmed by reading `meta.json` of the pinned checkout
    (`../MaterialDesign-SVG` at `v2.1.19`, commit `78b94a6f…`, through `git cat-file`): 485 of the 1,764 icons drawn from the
    community set have `author: "Google"` (771 Austin Andrews, 194 Cody, 70 Michael Richins, and 20 other names for the remaining 244; corrected by decision 1369).
    `gen_material.py` now records the counts and the 485 names under `upstream_author` in
    `tools/stdlib/lock/material-community.lock.json` (regenerated; the resource is byte-identical; `--check` is clean).
    `THIRD-PARTY-NOTICES.md` states the fact and points to the Apache-2.0 text already reproduced. The licence classification
    is unchanged (owner point).

## Open points for the owners

1. **T3 is not measured on the corpus.** All 1658 drawn files "pass" T3 only because the suites do not rasterise. Turning
   rasterisation on, and adding `batik-codec` so that the oracle's PNG icons decode (1349 item 6, 1355), is a dependency and
   tier decision for the owners.
2. **485 community icons carry `Google` as upstream author** (item 11). Whether they should be classified as Apache-2.0
   (Google) rather than MIT (community), or redrawn from the Google set, is the owners' decision.
3. **The 95 % rule-based bar:** 95.9 % across all rule-based files, under it per family for activity and JSON (1348 section 3).
4. **`fhir-sdhr-resource-model` T1** stays failing on its scale-width font sizes (partial exception); it waits on the layout,
   as do the six other scale-width files (1356, 1364).
