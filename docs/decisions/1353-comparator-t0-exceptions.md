# 1353 Comparator direction, first error line in T0, per-tier exceptions

Date: 2026-12-04. Implementation session (no oracle). Implements the owner answers of [1348](1348-owner-answers-after-m5.md)
sections 2, 5, 6 and 7 (the exceptions part). Related: [1316](1316-scorecard-coverage.md), [1320](1320-same-rank-spec.md),
[1332](1332-error-parity-implementation.md), [1345](1345-round-4-review-fixes.md), [1346](1346-date-builtin-clock.md).

## Result

Corpus scorecard, 1699 cases, before and after the three changes (the committed baseline was rewritten twice, once per
tier-affecting change; the second only adds the `t0Reason` of the three T0 failures):

| | T0 | T1 | T2 | T3 |
|---|---|---|---|---|
| start | 1696 | 1685 | 1566 | 1696 |
| after | 1696 | 1685 | 1568 | 1696 |

**Files gained: 2 (both T2). Files lost: none.** `./mvnw verify` with and without `UML_CORPUS_DIR` and the ratchet are clean
(see Limits for the probes other sessions had in flight).

| Gained | Tier | Why |
|---|---|---|
| `HL7Austria/ELGA-AustrianPatientSummary-R4/input/images-source/aps-uml.plantuml` | T2 | declared direction: its same-rank constraints were read on the wrong axis |
| `sfaassn2025-source/VFS-IG/input/images-source/usecase-cra.plantuml` | T2 | same |

### The numbers the owner asked for (1348 section 3: the 95 % bar, all rule-based files or per family)

Rule-based T2 over all rule-based files that produced an image (plan section 5, bar 95 % = 855 of 900): **859 of 900
(95.4 %)**, at the start 859 and now 859 (the direction change does not touch the rule-based family). Per family
(`merge_scorecards.py` prints this table now):

| Rule-based family | T2 pass | files | rate |
|---|---:|---:|---:|
| Sequence | 738 | 761 | 97.0 % |
| Activity (new) | 25 | 42 | 59.5 % |
| Mindmap | 91 | 91 | 100 % |
| WBS | 1 | 1 | 100 % |
| JSON | 3 | 4 | 75.0 % |
| YAML | 1 | 1 | 100 % |
| **all** | **859** | **900** | **95.4 %** |

Taken per family, activity (17 failing files) is far under 95 % and JSON misses by one file; taken over all files the bar is met by
four files. The decision is the owners'; both readings are reported.

Graph T2 (plan bar: 100 % of graph files satisfy the invariants): **668 of 758 (88.1 %)**, 666 at the start. By type: class
and object 439 of 484, description 208 of 248, state 12 of 15, legacy activity 9 of 11. 90 files still fail; 131 of all 1658
files that produced an image fail T2.

## 1. The comparator takes the declared direction (1348 section 5)

- `compare/DeclaredDirection` reads `left to right direction` and `top to bottom direction` from the source block of each
  image. Comments (`'` lines and `/' '/` blocks) are skipped, a later declaration wins, the text must be the whole statement,
  and a relative `!include` of a file next to the source is followed to depth 3 (one corpus diagram, `dk-medcom-ref-lm`
  `overview.puml`, gets its direction from `common.iuml`). Preprocessor conditionals and library includes are not evaluated.
  `skinparam rankdir` is ignored on purpose: it has no effect in the oracle (graph-layout.md section 2). No other control of the
  main direction occurs in the corpus (`right to left` and `bottom to top` are mindmap keywords; `LAYOUT_LANDSCAPE()` is C4,
  an error file).
- The source is found next to the case (`case.puml` beside `official/`) or through `oracle.json` (`repo` and `source` locate
  `corpus/src/...`; the suites symlink the official files, so the link is resolved). An image maps to the block whose name is the
  image stem, else to the block at the `_NNN` index of the stem, else to the first block. Nothing found: no declaration.
- `ModelComparator.geometry(family, off, ours, declaredLtr)`: the rank axis of the invariants (I2 to I4, I10) and of
  `rankConstraints` is the declared direction when there is one, else the inference of 16.7 (links' extents, factor 1.3). The T2
  result carries the metric `rankAxis` ("left to right (declared)" and so on). The I1 main-direction check compares the two
  drawings and is unchanged.
- 90 of the 758 graph images declare a direction (72 left to right, 18 top to bottom); 14 of them fail T2.

### Literal reading versus "undeclared means top to bottom"

The owner answer says to infer the direction from the links "only when there is none". That is implemented literally, and it
moves only the two files above, because the 273 files that 16.7 identified as having the wrong axis are the ones with **no**
declaration: the oracle draws them top to bottom (spec section 2) but wide, and they keep the geometric inference. Measured
alternative (not adopted, nothing committed): treat an undeclared diagram as top to bottom. It gains 23 files and loses 12 at T2
(net +11): lost `HL7-cz/img-order` `imgOrderAttach-map` and `-map-cs`, `HL7-cz/img` `imgReportAttach-map` and `-map-cs`,
`HL7/Vulcan-schedule-ig` `high-level-overview`, `HL7/fhir-gender-harmony` `2023genderharmony`, `HL7/fhir-saner` `FHIRServer` and
`Slicer`, `IHE/ITI.Finance` and `IHE/ITI.PCF` `ActorsAndTransactions`, `IHE/pharm-medo` `data-model`, `hl7-eu/idea4rc`
`IDEA4RC_ModelOverview-no-colors`. They are the real same-rank and cross-container failures 16.7 predicted (45 with the real
axis), which the inferred axis hides today. **Question for the owner:** keep the literal rule (no loss, +2), or adopt
"undeclared is top to bottom" (+11 net; 12 files move from pass to fail, each needing a baseline edit and a stated reason)? A
one-line change in `ModelComparator.graphGeometry` makes it.

## 2. T0 includes the first error line (1348 section 6)

- `CaseComparator`: when both sides have status `error`, the oracle's `errors` list is non-empty and its first line is above 0,
  our first error line must equal it. A mismatch (or no error line on our side) fails T0 with
  `first error line: official 4 (...), ours 6 (...)`; the metrics `officialFirstErrorLine` and `oursFirstErrorLine` are recorded.
  Line 0 means the oracle names no line (an unknown block kind, a runner failure) and requires none of us; this is the rule
  `ErrorSuiteTest` already used (it compares lines above 0). A `result.json` or `oracle.json` without an `errors` list is not
  checked (files written by other tools); a status mismatch keeps its own message.
- Every suite that writes `result.json` (`SequenceSuite`, `DataSuite`, `ActivitySuite`, `TreeSuite`, so also the class, object,
  description, state and error suites) now records `errors: [{line, message}]` in the order reported.
- **Scorecard:** a case that fails T0 carries `t0Reason`, the first T0 issue. The HTML report already printed the T0 issues of a
  failing case. The three T0 failures of the baseline read `outcome: official ok, ours error` (the three `litlfred/smart-trust`
  files that need the material icons, decision 1300).
- Corpus: T0 stays 1696 of 1699, and `ErrorSuiteTest` still passes for all 23 corpus error files: no corpus file moved.
- Feature cases that newly fail T0: `ERR-12-kind-dot-body-error` (accepted, already listed in `KNOWN_DIFFERENT`: the oracle
  fails at line 2 of a dot body, we at the start line), **`PRE-06-define`** (the oracle's first error is at line 12, the
  `!definelong` call whose body has two `title` lines; ours is at line 13: **not understood and not fixed**, it needs a spec
  probe of what is wrong at the call), and `PRE-11-error-material-macro-case` and `PRE-11-error-material-no-common` (the
  unsupported material library is reported at the include line, the oracle fails two lines later; they should disappear with the
  material resources of 1348 section 1). Floors: `ErrorSuiteTest` 93 of 103 cases (was 92 of 101 plus two new cases), the preproc
  floors in `DescriptionSuiteTest` are three lower on every tier (32, 28, 31), each with its reason in the test.

## 3. Per-tier exceptions (1348 sections 2 and 7)

- **Grammar** (also at the top of `testdata/corpus/baseline/exceptions.md`): a bullet
  `- ` + `` `repo/path` `` + ` — T1[, T2]: cause — decision 13xx` (or a `docs/spec/...` reference); an em dash or ` - `
  separates the parts, tiers are `T0` to `T3` joined by `,` or `/`, one file per bullet, an indented line continues the bullet. File-level
  bullets (any number of files, no tier clause) work as before. A fenced example is skipped, and the example is indented so that
  `tools/review/build.py` (the review viewer, which parses the same bullets) skips it too; its parser reads this grammar as is.
- **`merge_scorecards.py`** parses them and fails on: an entry for a file that is not in `manifest.csv`; a file not in the
  scorecard; a listed tier the file **passes** (stale exception); a tier listed twice; a per-tier bullet with no decision or
  spec reference; plus everything it checked before. It prints the tier counts raw, with *accepted* (failing, with an exception)
  apart from *failing*, and as a rate with the accepted files taken out of the denominator, once for all 1699 scored cases and once
  for the 1658 that produced an image; and T2 by family (this record's table). Accepted tiers stay under the ratchet.
  `tools/corpus/test_merge_scorecards.py` (stdlib `unittest`) tests the grammar, the checks and the report.
- **Entries added:** `tewhatuora/fhir-sdhr/input/images-source/fhir-sdhr-resource-model.plantuml`, T1, `%date('dd/MM/yyyy')`
  (decision 1346; the file also fails on `scale N width` font sizes until that is fixed, 1348 section 7). With it the report reads
  T1 1685 pass, 1 accepted, 13 failing (99.23 % without the accepted file).
- **Generated note ids: no entry, on purpose.** 1348 section 7 expects three files, from decision 1339. Decision 1342 item 6
  (a note on a link takes no entity number) fixed them, and none of the 14 files that fail T1 now has a `GMN`/`GN` difference in
  its stored diff (the failures are the `scale N width` font sizes of 8 files, `using-rules` clusters, 3 `litlfred` material
  files and the two ELGA `interaction_overview` files). An entry would be a stale exception and the tool rejects it. If the
  owners know of three files that still differ by note id they are not in the current run; list them with the file names.
- **Graph T2 exceptions:** only the section header and the grammar are in place (section "T2 (graph)" of `exceptions.md`);
  the later session lists them after the burn-down.

## Not done / limits

- The scorecard JSON carries no exception data (it is the measured result; `exceptions.md` is the single source for what is
  accepted), so the review data needs no change beyond what `tools/review/build.py` already reads.
- The direction scan is textual and does not evaluate `!if` or library macros (`LAYOUT_LEFT_RIGHT()` would not be seen; the corpus
  only has it commented out).
- Other sessions were adding probes during this run (`ACT-03-*`, `SEQ-09-arrow-both-ends`, `SEQ-12-nested-activation-lane`,
  `SEQ-08-self-message-lane-gap`, `COM-09-scale-fit`, `COM-10-scale-forms`); their `ours/` snapshots do not exist until the Maven
  owner approves them (`-Dconformance.approve`), and `CommonCasesTest` needs the `expected.properties` of `COM-09-scale-fit`.
  Those are theirs; none of these touches the comparator or the baseline.
