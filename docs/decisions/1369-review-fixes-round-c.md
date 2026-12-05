# 1369 Review fixes, round C (re-review of rounds A and B)

Date: 2026-12-04. Implementation session (specs, feature cases and stored official output only; the oracle was not run). Inputs:
two independent re-reviews of fix rounds A ([1367](1367-review-fixes-core.md)) and B ([1368](1368-review-fixes-tooling.md)): Sol 6.2
(eight findings it rated important, S1 to S8) and Opus 5.5 (seven nits; it disputed none of the Sol items). Each finding was
reproduced before it was fixed: a unit test written first and seen failing on the previous code (for S2 and S3/S4 the new tests
were also run against the `HEAD` copy of the file to confirm the failure).

## Result

Corpus run (`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`): **no file gained or lost a tier,
and no accounting figure moved**; the ratchet (now also per family row) passes; the baseline is unchanged (no `--approve`).
`./mvnw verify` is green with and without the corpus; the three Python suites are green; `make_sample.py --check` is clean.

| Tier | pass | accepted | partial (failing) | failing, all | raw rate | rate without accepted |
|---|---:|---:|---:|---:|---:|---:|
| T0 | 1699 | 0 | 0 | 0 | 100.00 % | 100.00 % |
| T1 | 1692 | 0 | 1 | 7 (6 + 1 partial) | 99.59 % | 99.59 % |
| T2 | 1620 | 42 | 0 | 37 | 95.35 % | 97.77 % (1620 of 1657) |
| T3 | 1699, passed (not rasterised: 1658 skipped) | 0 | 0 | 0 | not measured | not measured |

Over the 1658 files that produced an image: T1 1651, T2 1579 (+ 42 accepted, 37 failing). T2 by family: graph 716 pass + 42 accepted
of 758 (class 460 + 24 of 484, description 233 + 15 of 248, state 12 + 3 of 15, legacy activity 11 of 11); rule-based 864 of 901
(sequence 743 of 762, activity 25 of 42, JSON 3 of 4, mindmap 91, WBS 1, YAML 1, all passing). No multi-image corpus file mixes two
graph types or pairs an excepted graph image with a failing rule-based one, so S3 changes no corpus figure.

## Findings

| # | Finding | Held? | Fix | Test | Commit |
|---|---|---|---|---|---|
| S1 | optional long-edge dummies took the vertex budget a required cluster column needed | yes (a 50,000-rank root link before a cluster with an 80,000-rank link: grid fallback, cluster geometry lost) | a level's long edges draw only on the budget left after its own cluster columns and the columns the levels above build for its cluster (`ancestors x (2 x bands - 2)`, `LevelLayout.ancestors`); they degrade to DIRECT first. The one 400,000 pool, the cap error for a column that still cannot fit, and the second-run rule of 1367 are unchanged | `LayoutPropertiesTest.aRequiredClusterColumnComesBeforeAnOptionalLongEdge` (the 1367 huge-input tests unchanged and in time) | `3d8362bc` |
| S2 | macro templates checked against the room left before substitution | yes (`!define F(parameter) parameter`, a 65,531-character prefix, `F(x)`: refused; a `!definelong` template over 65,536 that its parameter shrinks: refused; an unused `!definelong` body over 65,536: the file failed) | `applyDefine` bounds the result, not the template, while it is built (the room includes what the line already holds); a parameterless body is the result and is still checked whole; the read-time cap on `!definelong` bodies is removed (their size is bounded by the source limits and charged to the work budget) | `MacroTest.aTemplateLongerThanTheRoomLeftExpandsWhenItsResultFits`; `aDefinelongBodyIsBoundedAsItIsReadAndAsItIsExpanded` now asserts the spec (an unused 70K body is accepted, calling it fails, results over the limit fail); the 65K x 30K growth case still refuses in < 5 s under 64 MB | `2e9cd85b` |
| S3 | family rows double-counted a mixed graph file; the overall T2 accepted a case whose sequence image also fails | yes (both scenarios as tests) | rows: a file counts **once in every row it has an image in** (`GRAPH`, `GRAPH / CLASS`, ...) and passes a row when all its images of that row pass (`row_units`). Overall T2 is per case: an exception accepts a case only when **every** failing image of it is a graph image (`t2_accepted`); otherwise the case counts as partial and failing | `test_merge_scorecards.py`: `Decision1369Accounting` (state pass + class fail is one failing graph file; graph excepted + sequence failing is partial/failing overall, accepted in the graph row) | `496fc44a` |
| S4 | malformed exceptions still became waivers | yes (`docs/spec/`, `decision 134812`, a reference only in the cause followed by prose, lowercase `t2:` read as file-level while the viewer read it as tiered, `(partial: also fails for)` a full acceptance) | one strict grammar, `parse_entry` in `merge_scorecards.py`, imported by `tools/review/build.py`: the cause is everything before the **last** separator, the part after it holds only references (`decision NNNN` with exactly four digits and an existing `docs/decisions/NNNN-*.md`; an existing file `docs/...`, optional `#anchor`, optional `section n` that must be a heading); tier tokens case-insensitive in both tools; a partial marker must name its cause; an entry that names files and then a tier-like token but breaks the grammar (also two files sharing one tier list, no separator) is an error and excuses nothing | `Decision1369Grammar` (one test per case, plus the committed `exceptions.md` parses with no error); viewer fixture updated | `496fc44a` |
| S5 | the I10 unit of a fitting `scale` read the link stroke, which `ArrowThickness` and `thickness=` change | yes (`ArrowThickness 2` at half scale read as unit 1) | no styling-independent quantity exists in one drawing (scale.md 4: every number is multiplied; the root is the factor times an integer canvas the output does not state), so a fitting form is resolved only where it is exact: a `max` form whose drawing is under its target was not reduced (unit 1, times `dpi / 96`); one exact side gives the other through the ratio of the two drawings' common link strokes (shared styling cancels); the default link stroke (1 x factor) is read only when the source declares nothing that can restyle a link stroke (`thickness` of any kind, `bold`, `<style>`, `!theme`, `!include`, `handwritten`); otherwise the unit is 1 and the metric `layoutUnitBasis` says "unknown". A blanket fallback to 1 was tried first and turned `gfe_coordination` (true factor 0.905) to failing, which is why the unstyled-source reading is kept | `LayoutUnitTest.aFittingFormIsExactOrOne`, `arrowThicknessUnderHalfScaleIsNotReadAsUnitOne`; the 27 scaled graph files (10 of them fitting forms) compared before and after on the stored output: T2 identical (18 pass) | `4fa4d997` |
| S6 | a malformed later oracle error entry discarded a well-formed first error line | yes (`[{"line":7}, null]` against ours `[{"line":8}]` passed T0) | `CaseComparator.errors` reads the leading well-formed entries and stops at the first malformed one; only an unusable **first** entry counts as malformed | `FirstErrorLineTest.aMalformedLaterEntryDoesNotHideTheFirstLine` | `a4f6dbda` |
| S7 | legacy activity: no poll after the ranks; the class fallback started on a fresh budget | yes (40,000 boxes, 500 ms budget: 15.7 s through `UmlRenderer`) | `LegacyActivity` polls in measurement, placement, label gaps and drawing; `ActivityRenderer` passes the budget left after parsing (the Opus nit on 1367 item 8b: the code now does what the decision says) and reports `Result.timedOut`; `UmlRenderer` does not retry a timed-out block as a class diagram, and the class fallback of a rejected activity gets only the time left of the block's deadline | `ReviewFixes1367Test.theRendererStopsALegacyActivityTimeoutWithoutAFreshFallback` (500 ms now) | `e89a71d1` |
| S8 | a corpus source named `case.puml` got the feature-case include root | yes (`owner/repo/diagrams/case.puml` including `../common.puml` lost the direction) | `DeclaredDirection.rootOf` takes the case folder only for a `case.puml` next to an `official/` folder (the place `locate` finds a feature case), not by name | `DeclaredDirectionTest.aCorpusSourceNamedCasePumlIncludesFromTheCorpusRoot` | `953e5871` |
| O1 | per-image counts not under the ratchet | yes | `family_ratchet`: no T2 family row may pass fewer units than the baseline's (rows from `perImage`) | `Decision1369Accounting.test_the_ratchet_holds_family_rows` | `496fc44a` |
| O2 | 1367 "400,000 for the whole layout" while a cluster's two runs each get up to the budget | yes, as wording | reworded below; not bounded jointly (the second run must rebuild the same chains, 1367 item 3) | none | this record |
| O3 | 1368 "the rest 21 other names" | yes (24 author keys; without Google, Austin Andrews, Cody and Michael Richins, 20 names for 244 icons) | corrected in 1368 | none | this record |
| O4 | `MaterialTest` message said "must pass" for an assertion of refusal | yes | message reads "must be refused by the work limit" | the test | `802822c8` |
| O5 | the I10 unit confuses thickness and scale (Opus nit 1) | the same as S5 | S5 | S5 | `4fa4d997` |
| O6 | 1367 item 8b says "remaining budget" while `ActivityRenderer` passed the full one | yes | the code, S7 | S7 | `e89a71d1` |
| O7 | an unused `!definelong` body over 65,536 failed the file | yes | S2 | S2 | `2e9cd85b` |

## The vertex budget, stated precisely (O2, S1)

One pool of 400,000 vertices serves a layout's **natural pass** (every level once, innermost first): edge dummies and cluster
columns are charged to it, columns first (S1). Each cluster is then laid out a second time in its parent's bands with the budget
its natural run started with, and gives back what the second run takes (1367 item 3). The second run makes the same decisions, so
it rebuilds at most what the cluster's natural run built. The vertices built in one layout are therefore at most 400,000 for the
natural pass plus as many again for the second runs: under 800,000. Decision 1367's "400,000 for the whole layout" means the
natural pass.

## Choices not covered by the plan

- **Reservation, not a second pool (S1).** Columns and edges stay in one pool, so the 400,000 bound is unchanged. A level reserves
  what its own columns need and, for each level above it, a column as long as its own bands (every ancestor's column spans at least
  that). The reservation is conservative: near the cap a long edge may go DIRECT although the columns would have left room. Below
  the cap nothing changes: no corpus file or feature case comes near it.
- **Rows by file, not by image (S3).** The reviewer's wording "per image" with "one image-row to each family it has" was read as one
  unit per file per row. Counting images would add 22 sequence units through the two 12-image files and move the rule-based
  figure from 864 of 901 to 886 of 923 without any file changing.
- **Lowercase tiers accepted (S4)** rather than rejected: both tools read `t2:` as `T2:`, so no entry can mean one thing in the
  check and another in the viewer.
- **Unit 1 for a styled fitting form (S5).** The reviewer allowed this fallback. It is reported in `layoutUnitBasis`; on the
  corpus it applies to `2023genderharmony` (`!theme toy`), `fhir-sdhr-resource-model` and `microbiology-workflow`. The first passes T2
  either way, and the other two fail T2 either way, for listed causes.

## Open points

1. **The vertex reservation is conservative (S1)**: near the cap, a long edge may go DIRECT although the columns would have left
   room. Exact accounting needs the ancestors' spans before the inner levels are laid out. Not needed by any input seen.
   (Corrected by [1374](1374-review-fixes-round-d.md) F1: the reservation also missed siblings; all columns are now committed first.)
2. **A styled fitting form has no measured unit (S5)**: unit 1, reported. A styling-independent unit for these needs the natural
   size, which only the renderer knows. Making our renderer report the factor it applied (an API or result-metadata change) would
   anchor both sides through the stroke ratio. That is an owner decision; it was not done.
3. Unchanged from 1367 and 1368: the class parser's quadratic suffix match (now unreachable from a timed-out legacy activity, S7),
   T3 not rasterised, the 485 Google-authored community icons, and the 95 % rule-based bar per family.
