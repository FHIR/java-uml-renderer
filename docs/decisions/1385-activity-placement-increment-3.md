# 1385 Activity placement, increment 3

Date: 2026-12-04. Implementation session (no oracle runs; worked from spec activity section 23, the feature cases' stored official
output and the stored corpus oracle output). Implements [1382](1382-activity-spec-round-3.md) on the `ActivityPlacement` pass of
[1377](1377-activity-placement-implementation.md) and [1383](1383-activity-placement-increment-2.md).

## Decision

The round-3 rules are implemented in 1382's order, one family per commit. Each family was gated by its feature cases (T2) and by the
ratchet (no passing file drops a tier, T3 included). A diagram that holds any construct the model does not take still keeps the
structured layout as a whole. Swimlanes stay on the structured layout (`ActivityLayout`), which takes the 23.6 and 23.7 rules there.

| family | commit | gate |
|-|-|-|
| refresh of the round-3 probe snapshots (rendered before increment 2; no rule change) | d4ed7467 | - |
| plain-theme title 5 higher over an unmoved body (1382 order 1) | a33091d4 | corpus `MII-PRO` title exact; `THM-03-activity/plain` title exact |
| note lines indented beyond the common indentation (23.2) | 03c5863c | `ACT-12-placement-notes-tall` 7/7 |
| partition title and content modes, tab overhang (23.1) | 418298c9 | `ACT-09-placement-partition-frame` 7/7 |
| lane header band, labelled edges in the flow and between lanes, in-lane decisions (23.6, 23.7, 22.1) | 22474a2c | `ACT-10-placement-edge-labels` 6/6; corpus `sf-activity` |
| `label` and an `if` left open at `@enduml` (23.4) | 5636ce41 | `ACT-14-placement-label` 2/2 |
| a one-action detached branch beside its decision (23.3) | 3e19544e | `ACT-11-placement-detach-beside` 8/9; corpus `davinci-epdx` both files |
| `skinparam Padding` and centred text (23.5) | abca5a49 | `ACT-15-placement-padding` 5/5, `ACT-11-placement-detach-beside` 9/9 |
| notice banner leading blanks as an x offset (23.7) | e1660214 | `ACT-08-placement-lanes/banner` |
| lanes opened inside `split` branches (23.7) | 0f9e4866 | `ACT-08-placement-lanes` 5/5, `ACT-08-split-lanes-in-branches` 5/5; corpus `workflow-overview` |
| straight-down branch ending closed (23.8) | d6a15545 | `ACT-03-placement-closed-down` 3/3 |
| stall rule: `workflow-basic`'s trailing arrows and bare repeat | 84799349 | corpus `workflow-basic` (T2 and T3) |
| unit tests, floors, scorecard, this record | (this change) | full suite |

## Deviations from spec section 23

These are the values that reproduce the stored official output where the spec's statement did not, or where the spec left a choice open.

1. **Plain-theme title (furniture).** The 5 px of `THM-03-activity/plain` and `MII-PRO` is a title raise, not a body shift: `FurnitureMetrics`
   gained a `titleRaise` component, and activity diagrams in the plain theme draw the title 5 higher over an unmoved body. Only activity uses it.
2. **Note indentation (23.2).** A line keeps only the leading blanks **beyond the note's common indentation**. `MII-PRO` indents every line of
   its notes in the source, and the oracle does not shift them; the indented line of `indented-lines` is shifted by its own extra blanks.
3. **Partitions (23.1).**
   - 22.6's 0.453 drop of a title-wide frame applies only when the title is actually wider than the content's frame (`extra > 0`).
   - A decision, beside branch, chain or switch that opens the diagram's **first** partition starts 1.776 lower than an action would
     (`threshold-above` and `tab-overhang`, `B` 2.1 off without it). Observed only.
   - The tab's end reaches the canvas 1 px beyond it, as the frame lines do (`tab-overhang` 166, which 23.1's `floor(145.766 + 20)` misses by one).
4. **Lane header band (23.7).** As specified (13.5 + desc, 16 with a Padding, below a banner after it). With a Padding the title's own
   height grows by 2P as well as the band.
5. **Labelled edges between lanes (23.6).** The elbow is drawn 15 above the target; the label at the source axis + 4. A labelled edge inside
   a lane uses the in-flow gap.
6. **Wider lane spacing (23.9, sf-activity).** Only a decision whose branches name a lane keeps the wider lane spacing (+20 top, +4, join + 10).
   A decision inside its lane is spaced as without lanes.
7. **`label` (23.4)** is an open element of size 0 that is solid in neither projection, so the edges run through it and the 35 row it holds
   compresses wherever nothing beside it holds the gap. As a solid point it broke `ACT-14-label-goto/e`, where two labels compress to a plain 20.
8. **Missing `endif` (23.4).** As specified; the open branch's line runs to 48 below its end and turns to the axis, and the canvas reaches 1 below.
9. **Beside detached branch (23.3).**
   - Eligibility is decided on the nodes: the one-action branch ends in `detach` or `kill` and the other branch does not end closed. An
     **empty** other branch is allowed (`workflow-basic`). Both branches ending in `detach` stays on the structured layout.
   - The box's "solid in y only from the hexagon top" is a solid piece from the hexagon top over the box width; the box itself is placed
     relative to it (a new anchored primitive, not solid in y).
   - With an empty other branch the block is as tall as the box from the hexagon top, and that branch's arrow label is not drawn
     (`workflow-basic`; 23.10 "only one label drawn").
10. **Padding (23.5).** As specified; additionally a labelled arrow that ends a repeat body sits at the axis + 4 + P.
11. **Lanes inside `split` (23.7).** A branch that names no lane takes the lane named before the split. Columns are 35 apart and centred,
    then compressed to 20 where nothing beside them holds the gap. A lane title wider than its content sets the width at title + 10. The canvas
    right margin beyond the last lane (23.10, unexplained: 28.08 and 30.576 in the probes) is approximated, within T2's 2 % canvas tolerance.
12. **Straight-down branch ending closed (23.8).** As specified, with the measured constants (28.434 / 27.434, 22, 30.478) held by solid spacers
    through the compression. An empty else's label is drawn at the right tip.
13. **Repeat (workflow-basic).** A labelled arrow that ends a repeat body is the 23.6 in-flow gap into the condition. A bare `repeat while`
    followed by a hidden arrow into `detach` or `kill` draws no diamond, and the canvas reaches 1 below its return line. Other labelled or hidden
    arrows between elements still keep the structured layout.
14. **Text order.** T2 matches duplicate texts by document order. A repeat's first action is now emitted after its body, and a beside
    decision's down branch before its hexagon, which is the oracle's order (`workflow-basic`'s three `Fulfiller` texts). The feature snapshots
    this changed only reorder their elements.

## Results

Activity corpus, the 42 rule-based files: T0 / T1 / T2 / T3 **42 / 42 / 42 / 42** (committed baseline before: 42 / 41 / 31 / 32;
increment 2's gains had not been approved). The activity suite as a whole (47 files): T2 47 of 47, T3 44 of 47 (41 and 39 at the end of
increment 2); the three T3 misses are graph-family files of the suite. Every other family's scorecard row is unchanged.

The approved scorecard (`testdata/corpus/baseline/scorecard.json`) moves T1 1694 to 1695, T2 1644 to 1655 and T3 1202 to 1212 of 1699, with
no tier dropped anywhere. It includes increment 2's unapproved gains:

- `HL7/cgm` flow: T1, T2, T3;
- `UC_eMed_01_01_plancheck`: T2;
- the three `tewhatuora fhir-sdhr` files: T2, T3;
- `CancerJourneyData2`: T3.

This increment's gains:

- `MII-PRO-Terminologie-Entscheidungsbaum`: T2;
- `davinci-epdx` member-match and single-member-match: T2, T3;
- `fhir-patient-correction` workflow-basic: T2, T3;
- `fhir-subscription-backport-ig` workflow-overview: T2, T3;
- `ansforge` sf-activity: T2, T3.

Activity features: 546 of 561 images pass T2 (518 at the start of this increment). Case files T0 / T1 / T2: 42 / 42 / 36 of 43. The
`ActivitySuiteTest` floors were raised from 34 / 34 / 27 to these values. Every round-3 probe case passes T2, and so does
`ACT-08-split-lanes-in-branches`, which is newly passing. The 15 images still failing were all failing before this increment, with
their `ours/` unchanged since increment 2 (the `ACT-14-label-goto/e` canvas moved from 57 to 61 against the oracle's 64):

- `ACT-04-switch-in-if-gap` (7): a switch in a branch;
- `ACT-05-repeat/g`;
- `ACT-06-while/f`, `i`;
- `ACT-14-label-goto/c`, `e`: canvas width;
- `ACT-15-style-skinparam/v`;
- `ACT-16-title-links-creole/f`, `g`: furniture.

## Stall rule

No family stalled. The rule-based goal (40 of 42 at T2) was passed with 42 of 42. Two leftovers of `workflow-basic` were not isolated by
1382's probes and are implemented as observed (deviations 9 and 13), under the stall rule:

- the bare `repeat while` before a hidden exit;
- the single arrow label on an empty branch.

Both are marked in spec 23.10.

## Probe questions for a spec session

1. A bare `repeat while` (no condition) followed by something other than a hidden arrow into `detach`: does it draw a diamond?
2. A one-action detached branch beside an **empty** branch whose arrow carries a label, and an arrow label after `endif`: which label
   is drawn, and where?
3. A decision as the first element of the diagram's first partition: is the 1.776 a property of the partition or of the hexagon's tip
   labels, and does it apply to a nested or a later partition?
4. The canvas right margin of lanes opened inside `split` without a banner (23.10: 28.08 and 30.576).
5. A switch inside a branch (`ACT-04-switch-in-if-gap`, still failing) and a switch with one case.
6. `label` with a note, and `label` as the last element of a branch before a closed sibling.

## Notes

- `LayoutFidelityTest` reports 9 new violations, all in the class probe case `CLS-31-frame-rank-probes`, which a concurrent width-fit session
  added (d79d0cda, decision 1387). This increment does not touch class layout.

- Commit 418298c9's first bullet contains an editing slip ("... no: when tw + 5 > TL + TR"); the rule is the second half. History is not
  rewritten.
- One `./mvnw install -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.cli -DskipTests` was run during the session to refresh the local repository for
  a scoped conformance run. It is not an `AGENTS.md` command; it wrote only to `~/.m2`.
