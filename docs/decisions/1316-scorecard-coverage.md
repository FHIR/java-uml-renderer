# 1316 Scorecard coverage of every file the oracle renders

Date: 2026-12-03. Status: accepted (plan §5 release bar: "measured over every corpus file the oracle renders"; D15).
Evidence: the read-only discovery of 53 unscored files, `tools/corpus/merge_scorecards.py` output, the corpus run of
this change.

## Problem

53 corpus files that the oracle renders (stored `oracle.json` status `ok`, not duplicates) were in no suite and so
missing from `testdata/corpus/baseline/scorecard.json`: 51 drawn as class diagrams by the oracle but surveyed as
`component` (42), `seq` (8) or `usecase` (1); one state diagram surveyed as `seq`; one Salt diagram. The suites
selected files by the survey's manifest type, not by what the oracle drew. The union baseline was also built by
hand: no committed code produced it, and its `totals` header was stale (1542 against 1547 T1 cases since the
sprite change).

## Decisions

1. **Suites select by oracle family as well as by manifest type.** `ClassSuite.classEntries` takes manifest `class`
   files and every file whose first official image has `data-diagram-type="CLASS"`, except manifest `object` files
   (those stay with `ObjectSuite`, so no file is in two suites). `GraphFamilySuite` (state) takes manifest `state`
   files and `STATE` family files. Same mechanism as `SequenceSuite`; the comparator, `Family.of`, tiers and
   tolerances are unchanged. The family is read from the head of the official SVG (`ClassSuite.officialFamily`).
2. **Salt is a documented exception, not a scorecard case.** Adding it would need a suite for a family we do not
   build and would put a known T0 failure in the baseline. `testdata/corpus/baseline/exceptions.md` (new) lists it
   with the reason (D10), and lists the C4 and URL-include files for completeness (those are scored: the oracle
   errors, we error).
3. **The baseline is reproducible.** `tools/corpus/merge_scorecards.py` unions the per-suite
   `target/conformance/scorecard-corpus*.json` (written by `UML_CORPUS_DIR=… ./mvnw verify`), fails on a file in
   two suites, on an oracle-ok file in neither the scorecard nor `exceptions.md`, and on any tier drop against the
   committed baseline; `--approve` rewrites the baseline and recomputes `totals` from the cases. Its JSON format is
   byte-identical to the previous baseline's.
4. **`-Pcorpus` does not exist.** No pom defines a profile; AGENTS.md and plan §7/§10 named one by plan. The real
   commands are `UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify` and the merge script above;
   `-Dconformance.approve` only rewrites feature-case `ours/` snapshots. AGENTS.md, plan.md and this record now say so.

## Result

Corpus scorecard: 1629 -> 1681 cases (+52: 51 class-family, 1 state); no existing case changed or dropped.

| | files | T0 | T1 | T2 |
|---|---|---|---|---|
| CLASS family (before) | 433 | 433 | 389 | 346 |
| CLASS family (after) | 484 | 484 | 416 | 387 |
| STATE (before) | 14 | 14 | 11 | 10 |
| STATE (after) | 15 | 15 | 11 | 11 |
| **All corpus cases (before)** | 1629 | 1624 | 1547 | 1376 |
| **All corpus cases (after)** | 1681 | 1676 | 1574 | 1418 |

(The T0 gap of 5 is the description family's 5 stdlib files, unchanged. T3 equals T0 here: the scorecard run has no
raster tier.) Floors: `ClassSuiteTest` 371/331/292 -> 422/358/333, `StateSuiteTest` 14/11/10 -> 15/11/11.

**All 52 new files pass T0.** 27 of the 51 new class files pass T1 and 41 pass T2; the state file passes T2 and
fails T1. The 25 new files failing T1 are the next burn-down groups:

| Files | Group and likely cause (from the stored diffs) |
|---|---|
| 13 `hl7-eu/idea4rc` mapping diagrams | `legend` text: the oracle keeps the leading and repeated blanks (`"  Source Profile   Target Profile"`), ours collapses them |
| 6 (`HL7-cz/hdr` composition x2, `frankoemig` vital-signs x2, `ELGA` interaction_overview x2) | bold element names or labels containing parentheses are split or lost (`(Base)`, `Discharge Report`): creole in a component/class name |
| 3 `hl7-eu/cancer-common` `*_LM` | a `\|` text run missing (member or table text) |
| 1 `using-rules` | extra `#0`, `#1`, `#3` runs: a `#` colour or table syntax taken as text |
| 1 `insranceplanPayByService` | three entities missing (object-with-stereotype syntax) |
| 1 `smart-anc/styling.puml` | classifier bug: oracle draws CLASS, ours picks SEQUENCE (also fails T2, area 7.7x) |
| 1 `state-processing` (state) | fill and stroke `#222222` present in ours only (a style/theme colour) |

T2-only failures among the new files: `BatchAnalysis`, `Stability` (oracle lays out left to right, ours top to
bottom), `data-modelIDCO` (same-rank), `ext-resolution-conflict-elements` (label over a node), `TestSimpleDiagram`
(canvas area 1.71 against the 1.6 bound), `MII-PRO-Terminologie-Vergleichsmatrix` (containment added).

## Not covered (reported, not changed)

- Oracle `error` and `no-diagram` files have no SVG, so no family selects them. 15 of the 23 error files and 8 of the
  18 no-diagram files are scored (their manifest type is class, object or newact) and all pass T0, i.e. we report an
  error or nothing where the oracle does. The other 8 `error` (5 `IHE/RO.SMRT` theme-load errors, 2 syntax errors, 1 URL
  include) and 10 `no-diagram` files (survey types component, seq, usecase, unknown) are in no suite, so the T0 check
  "error where the oracle errors" is not run on them. They are named in `exceptions.md`. Fixing this needs a selection
  by oracle status (files with no image and no other suite); left for the owners, since it adds cases that may fail T0
  and the plan's bar counts files the oracle renders.
- `tools/corpus/merge_scorecards.py` reads `exceptions.md` entries (lines `- ` with the file in backticks); the C4 and
  URL entries are in the scorecard already and are only documentation.
