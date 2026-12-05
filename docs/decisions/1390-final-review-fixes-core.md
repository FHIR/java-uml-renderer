# 1390 Final review fixes: activity placement, activity limits, I10 dpi, pending fidelity probes

Date: 2026-12-04. Implementation session (stored official output and feature cases only; the oracle was not run). Inputs: two
independent final reviews (Sol 6.2 and Opus 5.5) of the M5 work up to `7c04414c`, combined into six findings (F1 to F6). Each
finding was reproduced before it was fixed: a test written first and seen failing on the previous code (the previous file
restored in the working tree, the new test run, the fix put back), except where the table says otherwise.

## Result

Corpus run (`UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`, exit 0), compared case by case
and image by image (T0 to T3 and `rendered`, `perImage` T2 and T3) with the committed baseline approved at `7c04414c`: **no case and no
image gained or lost a tier**. The baseline is unchanged (no `--approve`).

| Tier | pass | accepted | failing |
|---|---:|---:|---:|
| T0 | 1699 -> 1699 | 0 | 0 |
| T1 | 1696 -> 1696 | 0 | 3 (1 partial) |
| T2 | 1658 -> 1658 | 40 | 1 |
| T3 | 1213 -> 1213 | 0 | 486 |

The family rows are unchanged (T2 graph 718 + 40 accepted of 758, rule-based 900 of 901 with activity 42 of 42 and sequence 762 of 762; T3
graph 272 of 758, rule-based 901 of 901). On the graph files that report an I10 unit, the 27 scaled files keep their units and tiers (only
`fhir-sdhr-resource-model` among them declares `dpi`, and its fitting form stays unknown, unit 1 as before); one unscaled file declares `dpi` (`WorldHealthOrganization/smart-anc` `styling.puml`,
`dpi 300` in a skinparam block): its unit is now 3.125 on both drawings instead of 1 (basis "declared"), and its tiers are unchanged.
`./mvnw verify` without the corpus: `BUILD SUCCESS`, core 1067 tests (17 skipped), cli 5, conformance 86 (12 skipped).

No corpus file has an arrow statement directly before a `label` (checked over the six corpus files that use `label`), so F1 moves no
corpus file; the F3 limits are far above any corpus file's nesting and element count.

## Findings

| # | Finding | Reproduced? | Fix | Test | Commit |
|---|---|---|---|---|---|
| F1 | an activity `label` discarded the style of the arrow before it in the placement model: `:A;` `-[#red]->` `label next` `:B;` drew a black edge (the structured layout and the same input without the label drew it red) | yes: the edge was `stroke:#181818`; in a branch that opens with the label the red elbow was lost too | `seq()` gives a label its empty mark with a plain style and keeps the pending arrow (style and label text) for the next drawable element, as the structured layout's flow does; `Seq.firstStyle()` skips labels, so a branch opening with a label keeps its entry style. A labelled arrow before a label still sends the diagram to the structured layout (the model places labelled arrows only where they end a sequence), which draws the text | `ReviewFixes1390Test.anArrowStyleCrossesALabel` (colour, dashed, dotted, bold; one and two labels; same strokes as without the label), `anArrowStyleCrossesALabelThatOpensABranch` (label before and after the arrow), `aLabelledArrowBeforeALabelKeepsItsText`, `aHiddenArrowCrossesALabelIntoDetach` | `a4fe5aa7` |
| F2 | the placement model could return an image after its deadline: one action with a note, an 80 ms budget and a measurer taking 150 ms on the note returned an image; an edgeless diagram never reached the edge loop's poll and nothing checked before returning | yes (an image came back, no timeout) | `ActivityPlacement.run` polls the deadline after the nominal pass, in both compressions (the span collection and the mapping), while drawing each primitive, and once more before it returns; `ActivityLayout.layout` checks at entry and after either layout, so a late result from the structured layout is the budget error as well (as decision 1374 F2 did for the legacy activity) | `ReviewFixes1390Test.anEdgelessPlacedDiagramChecksItsDeadlineBeforeReturning` (and the same diagram with a fast measurer draws); `theStructuredLayoutChecksItsDeadlineBeforeReturning` (passed on the previous code too: the structured layout already polled after its measuring; kept as coverage of the new final check) | `e45bc785` |
| F3 | the activity parser bypassed configured limits: with `maxNestingDepth=1` nested `if`, `fork` and `partition` rendered; two empty partitions rendered with `maxElements=1` | yes (all three; the parser never read `maxNestingDepth`, and the closing paths counted elements without the check) | one `push(Frame)` helper refuses more than `maxNestingDepth` open frames of any kind (`if`, `switch`, `while`, `repeat`, `repeat :A;`, `fork`, `split`, `partition`, `group`, `package`, `rectangle`, `card`) with "The diagram is nested too deeply (more than N levels)"; every closed frame goes through `add()` and so through the `maxElements` check, and the first action of a `repeat` and a `backward` action are counted too. Swimlanes are not frames (a lane statement is an element) | `ReviewFixes1390Test.everyFrameKindCountsTowardsTheNestingDepth` (each frame kind inside each other at depth 1, closed and left open at the end; 100 levels pass and 101 fail at the default), `everyClosedFrameCountsAsAnElement` (twelve shapes, closed and open at the end), `deepActivityInputIsRefusedCleanlyAndQuickly` (20,000 nested `if`, 10,000 `while`+`fork`, 20,000 partitions, 10,000 `repeat`+`split`: the "nested too deeply" error, each under 5 s). 19,000 actions still lay out in about 1 s cold, 0.45 s warm | `548f5c21` |
| F4 | I10 ignored `dpi` outside the exact fitting form: with `dpi 192` a default stroke measured 2 px while the comparator used unit 1; with `scale 0.5` as well, 1 px against 0.5 | yes (`LayoutUnit.units` returned 1 and 0.5) | `LayoutUnit.units` multiplies the unscaled unit and a declared factor by the `dpi` multiplier, read by the library's `SkinparamReader` as decision 1374 F9 reads it (flat, block, theme, include; applied in (0, 2400]); `ModelComparator` reports the layout unit metrics when `dpi` is not 96 as well as when the source scales | `LayoutUnitTest.dpiMultipliesTheUnscaledAndTheDeclaredUnits` | `f57f58c1` |
| F5 | `LayoutFidelityTest.PENDING` suppressed every violation of a pending block by prefix, so a new unrelated violation passed, and a listed block that became clean went unnoticed | yes, by reading: the prefix rule accepts any violation on a listed block and never looks at a clean one (the new gate test's synthetic outcomes would all have passed it) | `PENDING` maps each block id to the exact set of violations it shows today (invariant and named elements; the measured figures in parentheses are dropped, so `I1 main direction (bias official 1.47, ours 0.10)` is `I1 main direction`); `judge()` fails when a pending block's set differs (a new violation, a lost one, or a clean block whose entry must be removed) and when an entry's block is no longer among the probes. The causes stay documented (decisions 1381, 1384, 1387; width-fit.md section 21) | `LayoutFidelityTest.pendingBlocksMustShowExactlyTheirRecordedViolations`; `probesKeepTheOfficialInvariants` passes with the 13 recorded sets | `7995a3bc` |
| F6 | AGENTS.md's Build section still gave the M0 baseline ("2 tests passing") and its Status line was dated 2026-12-03 | n/a (documentation) | the Build baseline gives the four reactor entries and the test counts `./mvnw verify` prints now; the Status line is dated 2026-12-04 and gives the M5 state. No other rule changed | - | (this change) |

## Choices not covered by the plan

- **Exact sets, not "at least" sets (F5).** The finding asked to fail on a new violation and on a clean block. A pending block that loses one of
  two recorded violations also fails, so the recorded set stays what the block shows; the message says to update or remove the entry.
- **The structured layout gets the final check too (F2).** The finding named the placement model; the same late-image path existed for any
  layout whose last measuring step falls after the last poll, so `ActivityLayout.layout` checks after either layout.
- **Repeat and backward actions are elements (F3).** They were not counted before; counting them makes `maxElements` cover every node the
  layout draws.
- **Activity nesting is our limit, not oracle behaviour (F3).** Recorded in activity.md section 1.2 next to the oracle's own errors.

## Open points

1. A labelled arrow before a `label` still keeps the whole diagram on the structured layout (unchanged; the model places a labelled arrow only
   where it ends a sequence). No corpus file has one.
