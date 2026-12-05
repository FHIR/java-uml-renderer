# 1394 Class layout budget error, the parsers' name lookups and the flat-arc deadline

Date: 2026-12-05. Implementation session (stored official output and feature cases only; the oracle was not run). Inputs: owner
decision [1392](1392-owner-answers-after-m5-round-3.md) item 3 ("a class diagram rendered directly that exceeds its layout budget
fails with a clear error issue and no image"), the open points 2 and 3 of decision [1374](1374-review-fixes-round-d.md), plan §11
R10 and D8. Each change was reproduced first: the new tests were run on the previous code (the previous files restored in the
working tree, the fix put back) and seen failing.

## Result

Corpus run (`UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`, exit 0), compared case by
case with the committed baseline: **no case moved**. All 1699 cases match on `rendered`, `images`, T0 to T3 and the T3 status, and no
T3 score changed. The baseline is unchanged (no `--approve`).

| Tier | pass | accepted | failing |
|---|---:|---:|---:|
| T0 | 1699 -> 1699 | 0 | 0 |
| T1 | 1696 -> 1696 | 0 | 3 (1 partial) |
| T2 | 1658 -> 1658 | 40 | 1 |
| T3 | 1212 -> 1212 | 0 | 487 |

Family rows unchanged (T2 graph 718 + 40 accepted of 758, rule-based 900 of 901; T3 graph 271 of 758, rule-based 901 of 901).
`./mvnw verify` without the corpus: `BUILD SUCCESS`, core 1082 tests (17 skipped), cli 5, conformance 93 (12 skipped); with the
corpus: core 1082 (1 skipped), cli 5, conformance 93 (1 skipped). No corpus file comes near its layout budget, so the new error
moves no corpus file.

## 1. The direct class path fails on its layout budget

**Before.** The class fallback of a rejected activity (`UmlRenderer.classOverride`, decision 1374 F3) runs within the block's one
absolute deadline and, when it passes, reports `Issue.error(file, <block start line>, "The layout time budget was exceeded")` and
drops the drawing and its issues. The direct path (`classBlock`/`objectBlock` -> `ClassRenderer`) only failed when the scene's own
polling (`ClassScene.checkTime`, every 16th call, decision 1345) or the check before the layout caught the deadline, and then at
line 0. A layout that ran out of time (`LayoutResult.degraded()`) was drawn from the straight-line result with the warning "the
layout time budget ran out; a simpler layout was used" whenever nothing polled after it: in practice a small drawing (fewer than 16
polls), or a deadline passing while the furniture (title, legend) was measured or the SVG written. Large diagrams mostly hit the
drawing loop's poll and failed at line 0.

**After.** One contract for the class and object families on both paths:

| | |
|---|---|
| Severity | error |
| File | the block's file |
| Line | the block's `@start` line (as the fallback and every other `UmlRenderer` budget error) |
| Message | `The layout time budget was exceeded` |
| Images | none for the block |
| Other issues | none from the renderer: the drawing's warnings go with the drawing. Parse warnings of the direct path, if any, are kept, as for every other render error of that path |

- `ClassScene.checkDeadline()` reads the clock at once. `ClassScene.build` calls it right after `LayeredLayoutEngine.layout`, so a
  layout that ran out of time is the budget error, not a simplified drawing.
- `ClassRenderer.render` calls it again once the SVG is written, so an image finished after the deadline is not returned
  (the furniture and the writer are inside the budget, as on the fallback, whose last check follows the whole render).
- The `BudgetExceeded` catch returns the budget error alone, at `pre.block().startLine()` (line 0 only without a block).
- Object diagrams are drawn by `ObjectRenderer` -> `ClassRenderer.renderObjects` -> `ClassScene`, so the same holds for them.
- A layout that degrades **within** the budget is still drawn simply and warned about: the vertex size cap (a long edge drawn
  DIRECT, the grid fallback of a cluster column, decisions 1367, 1369, 1374), the positioning's own 1.5 s network-simplex slice
  (`Positioning`, `Deadline.within`), a positioning order with a cycle, or a step that failed. The warning is reworded from "the
  layout time budget ran out; a simpler layout was used", which no longer happens, to "a step of the layout reached its limit; a
  simpler layout was used". Probing found degraded layouts well inside the budget on ordinary large inputs (800 classes with 3,200
  seeded random links, a 60 s budget), which is why degraded-within-budget is kept as a drawing: the owner's decision is about
  the layout budget.
- Diagrams within budget are unchanged: no oracle-parity error, image or issue other than that warning's text changes.

Specs: [errors.md](../spec/errors.md) 11 (the contract), [graph-layout.md](../spec/graph-layout.md) 21 (routing after the deadline).
No feature case: the budget error has no oracle counterpart (feature cases store `official/oracle.json`), and the conformance
suites have no per-case limits.

## 2. The parsers' name lookups are indexes

**Before.** `ClassParser.Run.find`, for a reference not found in the current package or an enclosing one, scanned every entity
id for the suffix `"." + name` and returned the first match in declaration order (`LinkedHashMap` order); every new name in a link
paid a full scan, so a parse of N new names was O(N^2) (the owner point since 1367, decision 1374 open point 2). The unique-package
fallback of `refId` scanned every group id the same way, and `hasRelation` (a class written before a package of its name) scanned
every relation. `ObjectParser.Run.find` and `findGroup` had the same two scans.

**After.** Same resolution, constant time per lookup:

- `entityTails`: each entity id under every dotted tail it has (`a.b.C` under `b.C` and `C`; `id.endsWith("." + name)` holds exactly
  when `name` is one of these tails), the ids of a tail in a `LinkedHashSet`. `putEntity` indexes a new id only (a replaced value
  keeps its place, as in the `LinkedHashMap`); `removeEntity` (the class replaced by its package) takes the id out of its tails. The
  first element of a tail's set is therefore the first id, in the order of `entities`, that ends with it: the old scan's answer.
- `groupTails` (class and object): the one group id under each dotted tail, or a marker when several have it; groups are never
  removed and a replaced group keeps its id, so the "only one has it" rule is unchanged.
- `relationEnds` (class): the ids at either end of a relation; relations are only added.
- `nodeTails` (object): the first node id under each tail; nodes are never removed.

All mutations of these maps go through `putEntity`, `removeEntity`, `putGroup`, `putNode` and `addRelation`.

| Input (parse only, development machine) | before | after |
|---|---:|---:|
| class: 40,000 links to new names (`"A" -right-> "Bi"`) | 24.8 s | 0.05 s |
| class: 20,000 nested packages, then 20,000 links to new names | 6.6 s | 0.07 s |
| object: 20,000 nested packages, then 40,000 links to new names | 12.0 s | 0.10 s |

The description parser's suffix match already looks only at the elements of the same last segment (`sameLastSegment`), so it is
not a scan of every element and was left as it is.

## 3. The flat-arc levels poll the deadline

The first corpus run with sections 1 and 2 failed `ReviewFixes1374Test.theClassFallbackOfARejectedActivityKeepsTheBlockDeadline`
(31.7 s against its 3 s bound; it passed in the run without the corpus, on a cold JVM). With the class parse linear, the
fallback's 40,000 flat links reach the layout, and `LevelLayout.run` gives the flat arcs of a rank their nesting levels by comparing
each arc with every shorter one before it, without polling: about 31 s with any budget from 600 ms to 4 s (a stack dump after the
budget showed the loop each time). The quadratic parse had stopped the render on the deadline before the layout. The loop now
polls the deadline; once it has passed, the remaining arcs take level 1 and the layout is degraded (so the class renderer reports the
budget error). Within the budget the levels are unchanged. Budgets of 300 ms to 20 s now end within about 0.1 s of the budget on that
input. Spec: [graph-layout.md](../spec/graph-layout.md) 21.

## Tests

- `ClassParserTest`: `manyNewNamesAreResolvedInLinearTime`, `manyNamesAgainstManyPackagesAreResolvedInLinearTime` (3 s bound; failed
  at 24.8 s and 6.6 s on the previous code); `aShortNameResolvesToTheFirstDeclaredMatch`, `aClassReplacedByItsPackageIsNoLongerFound`,
  `aDottedNameWithoutSeparatorIsMatchedByItsTail`, `anAliasIsFoundByItsSuffix` (resolution semantics; passed on the previous code
  and on the new one).
- `ObjectParserTest`: `manyNewNamesAreResolvedInLinearTime` (failed at 12.0 s), `aShortNameResolvesToTheFirstDeclaredMatch`.
- `ClassLayoutBudgetTest` (a measurer that sleeps on one text, after a warm-up, makes the deadline pass at a known point):
  `aClassDrawingFinishedAfterTheDeadlineIsNotReturned` and `anObjectDiagramOverItsBudgetFailsTheSameWay` (the title is measured
  after the layout; an image came back before), `theDirectAndTheFallbackBudgetErrorsAreTheSame` (identical issue lists),
  `aDirectClassDiagramWhoseLayoutRunsOutOfTimeFailsWithNoImage` (2,000 classes and 6,000 seeded random links, 150 ms; line 0
  before), `aLaterBlockReportsAtItsOwnFirstLine`, `withinTheBudgetTheDiagramsStillDraw`. Five of the six failed on the previous
  code; the last passes on both. `manyFlatLinksStopNearTheBudget` (section 3: `class A` and 40,000 `A -right-> Bi`, 3 s budget):
  3.3 s, 32.2 s with the previous `LevelLayout` (a shorter budget stops before the ranking ends, when no arc is flat yet).
- The existing budget tests (`Round4ReviewFixesTest.aSpentBudgetInTheClassSceneIsAnErrorNotASilentImage`, `ReviewFixes1374Test`)
  pass unchanged.

## Choices not covered by the plan

- **Time, not size.** "Layout budget" is `Limits.layoutBudget`, the time budget the fallback enforces. The vertex size cap and
  the positioning slice are sub-limits of one layout step that the fallback also draws through; failing them would turn drawings
  of large but well-formed inputs into errors without an owner decision.
- **Budget measured from the scene's start.** As before (decision 1345), the scene's deadline is the block's remaining budget
  counted from when the scene starts; the direct path's parse time is not charged to it (the fallback counts from the block's
  start). With the linear parse this is milliseconds on any input the element limit admits. *Superseded by decision
  [1400](1400-class-budget-review-fixes.md): both paths now end at the block's one absolute deadline, and a failure after it is
  the budget error.*
- **Parse warnings kept.** On the direct path the parser's warnings stay with the budget error, as with every other render error
  of that path; the fallback drops them because its parse is a second reading of a block another parser rejected.

## Open points

1. **Description, state and legacy activity diagrams drawn directly** still draw a degraded layout with the old warning text when
   their layout runs out of time (`DescriptionScene`, `StateScene`, `OldActivityScene`). The owner decision names the class
   diagram; whether these families follow is an owner decision.
2. Suggested status wording for the orchestrator: features grid, the hostile-input row (R10): "class and object diagrams over the
   layout budget fail with the budget error and no image (decision 1394); class and object name lookups linear".
