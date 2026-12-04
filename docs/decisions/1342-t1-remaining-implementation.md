# 1342 Remaining T1 failures: implementation

Date: 2026-12-03. Implements the ranked list of [1341](1341-t1-remaining-spec.md). Related: [1339](1339-t1-burn-down.md).

## Result

Corpus (1699 files), before and after, with `UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify` and
`python3 tools/corpus/merge_scorecards.py` (ratchet clean without `--force`, no file loses a tier):

| Type | files | T1 before | T1 after | T2 before | T2 after |
|---|---|---|---|---|---|
| CLASS | 484 | 465 | 479 | 437 | 439 |
| DESCRIPTION | 248 | 238 | 243 | 206 | 206 |
| ACTIVITY | 53 | 52 | 52 | 34 | 34 |
| STATE | 15 | 12 | 12 | 12 | 12 |
| all others (sequence, mindmap, json, yaml, wbs, error cases) | 899 | unchanged | unchanged | unchanged | unchanged |
| **Total** | 1699 | 1666 | **1685** | 1558 | **1560** |

T1 is above the 99 % bar (1682); 14 files still fail T1 (bar allows 17). The baseline moves forward (T1 +19, T2 +2:
`fhir-saner/Model`, `smart-anc/styling`) because every gained file is a repair of the causes below.
`./mvnw verify` passes with no skip flag; the 16 probe cases have their `ours/` snapshots where the case runs in a suite
(CLS-17, 19, 21, 24, 28, CMP-09, 10, 16); ERR-05, STY-01, STY-07, TXT-18, TXT-19 and THM-11 are not in a snapshot suite.

## What was built (item numbers of 1341)

1. `PHYSICAL`, `STRATEGY`, `IMPLEMENTATION` in `NamedColors`.
2. Class legend fill, border and font colour in `vibrant`, `plain` and `spacelab` theme data.
3. `EntityBox`: header band only when its colour differs from the body fill.
4. `ClassScene`: association node is a filled dot (r 2) with the ids of class.md 15.1.
5. `ClassScene`/`ClusterShape`: an empty braced package is an entity-look leaf.
6. Note on a link takes no entity id (`ClassScene.number`).
7. A block with no drawing statement is a CLASS canvas 10 x 10; `autonumber` alone is an error at line 2
   (`ClassParser`, `SequenceParser`: `autonumber` and `newpage` no longer decide a sequence diagram).
8. `WrapContext` (thread local) and `LayoutOptions.wordByWord`: `wrapWidth` and `maxMessageSize` write text word by word in
   the class, state, legacy activity and description renderers; a `maxMessageSize` label never breaks (`NEVER_BREAK`),
   a `""` link label is a blank label; the ArchiMate library sets link font 12 and fill `#FFF`.
9. `ClassStyleBlocks`: `title`, `header`, `footer`, `caption`, `legend` selectors in class and object diagrams; a `header`
   font size also sets the class and object name font (`idea4rc`).
10. Quoted `hide "Name" circle`, one pair of quotes dropped from `header`/`footer`/`caption`, `%date(fmt)` built-in
    (`Expr`), blank note lines as NBSP lines (`NoteBox`), name-scoped `hide X stereotype` has no effect.
11. Description link label: an unclosed quote in a label is not joined with the next line (`DescriptionParser`).
12. ArchiMate icon (sprite data of decision 1300) right aligned in the box.

## Deviations from the spec

- **Hide target errors** (class.md 15.3) are raised for the circle form only (not the bare `hide Name`, which returns before the check: corrected in [1345](1345-round-4-review-fixes.md)): CLS-17-hide-show/y
  hides the methods of a class declared later and the oracle draws it, so the member forms are not checked. `spot` is a
  scope word (`hide spot`, `IDEA4RC_ModelOverview`).
- **`%date('yyyy')`**: implemented with the JDK date formatter; the stored output of TXT-19/g says 2026, so that block
  will differ on 2027-01-01 (it is not in a snapshot suite). Superseded by [1346](1346-date-builtin-clock.md): an injectable clock in UTC; the suites pin it.
- **Class parser test**: `hideShowRemove` declares `B` before `remove B`; `ClassCasesTest` expects 14 rejected probes
  (three new blocks of CLS-17-hide-target-errors).

## Differences left in the new cases

- CLS-19/e: a stereotyped empty package leaf (frame outline) is not derived: T1 differs.
- CMP-09 (a, b, e, f, c, d): ports in a component of a class or description diagram are not drawn (item 13 below); the snapshots
  record our output, which fails every tier for a, b, e, f and T0 and T1 for c, d.
- CMP-16/i: ArchiMate grouping nested in a library group: one T1 difference; CMP-16/c: the canvas ratio differs at T2.
- ERR-05: furniture on an otherwise empty block differs in size from the oracle's canvas.
- TXT-19 c and e (sequence, activity): T2 canvas height 10 to 12 % over (furniture spacing in those families), T1 passes.

## Not done (D15: not moving the scorecard, or owner decisions)

- **13 Ports in a class-mixed component** (`HL7Austria` interaction_overview x2): needs port nodes on the cluster border in
  the layered layout and the above-or-below label rule (not derived, description.md 15.5). Both files pass T0, T2 and T3 today;
  a port cluster drawn with the wrong layout would drop T2, which the ratchet forbids. Left as a listed loss.
- **Layout-bound or owner decisions** (1341 "Owner decisions"): `flow`, `sample`, `order-statuses`, `microbiology-workflow`,
  `concept-mappings`, `2023genderharmony`, `gfe_coordination` (`scale N width` natural-width coupling), `fhir-sdhr`
  (`%date` is the oracle's run day), `using-rules` (layout), `smart-trust` x3 (material icons, WP-5.6).
- Unknown theme names (1341, decision 5): unchanged.
