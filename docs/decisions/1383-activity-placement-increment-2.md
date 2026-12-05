# 1383 Activity placement, increment 2

Date: 2026-12-04. Implementation session (no oracle runs; worked from spec activity section 22, the feature cases' stored official
output and the stored corpus oracle output). Implements [1380](1380-activity-spec-round-2.md) on the `ActivityPlacement` pass of
[1377](1377-activity-placement-implementation.md).

## Decision

The round-2 constructs are moved onto the placement model one family at a time, in 1380's order. Each family was gated by its feature cases
(T2) and by the ratchet (no passing file drops). A diagram that holds any construct the model does not take still keeps the structured
layout as a whole.

| family | commit | gate |
|-|-|-|
| font metrics per text kind, multi-line conditions and labels; notes (22.1, 22.5) | 8fd29dbb | `ACT-15-placement-fonts` 13/13, `ACT-12-placement-notes` 5/5, `ACT-12-placement-notes-side` 7/7 |
| closed-decision trail and fork / split (22.2, 22.3) | ebd39c32 | `ACT-07-placement-fork` 71/71 |
| repeat (22.4) | 949a588a | `ACT-05-placement-repeat` 40/40 |
| colour-prefix banner as page furniture (22.8) | 9146fabd | the three `fhir-sdhr` files |
| partitions (22.6) | ca1e6ffc | `ACT-09-placement-partition` 8/8, `ACT-09-partition-group` 19/19 (`g` newly passing) |
| stall rule: trailing note blanks, partition title solid span | 48408e7f | corpus `HL7/cgm` flow |
| stall rule: blank note line as one NBSP | 942c6bd0 | corpus `MII-PRO` body exact |

Structure: each block reports its height, padded and true extents, entry, exit, open flag, `trail` and `rise` (the part of a tip label
above the block's first element). New blocks: `ForkBlk`, `RepeatBlk`, `PartBlk`. New primitives: bar ends, bars, split lines, frame side
pieces, frame top and bottom, title tab and note. Each primitive knows whether it is solid in x, solid in y, or page furniture.

## Deviations from spec section 22

These are the values that reproduce the stored official output where the spec's statement did not.

1. **Switch and elseif keep 11 px labels.** Only those two blocks still refuse a label font other than 11 px. No probe covers them at other sizes.
2. **Down-branch top**: `hex.h + (label ? 18 + n LH / 2 : 24)`. With one line and 11 px this is 1377's value; multi-line labels need the `n LH / 2`
   (`ACT-15-placement-fonts`).
3. **Label solid bottom** `baseline + 1.5 fl / 11`, not `0.136 fl`. This keeps every committed exact value (`ACT-04/b` 121.955), which `0.136 fl`
   rounds off. A tip label taller than its hexagon raises the block (`rise`) so the block starts at the label top (`l2`, `l3` of the fonts case).
4. **Tall notes** are solid in y from `min(element top, note top + 10)`, not from the element top (`ntall`).
5. **Note margins.** A note reaches 15 at the page margins, like circles and labels. It reaches 1 px beyond its box in the canvas (right and
   bottom). A left note's effective left edge is `x + dx + 1` (`ACT-12-notes` f, g).
6. **A floating note** stays 20 from its own action even under a wider action above it. `ActivityRound3Test` was changed to
   `aFloatingNoteStaysTwentyFromItsOwnActionUnderAWiderOne`, because the old assertion contradicted 22.5.
7. **Repeat**: the return line sits at `max(first right, hw / 2, body.trueR()) + 12`, using the body's true right extent, not its padded
   `ER`. An empty body counts as height 0, so the hexagon top is `first h + 96` (`ACT-05-repeat/l`). The return arrowhead is solid only at
   its base (a point at `mid + 10`). Making it fully solid broke `r7`, `r7b` and `e`.
8. **Partitions:**
   - an empty partition is `tab + 12` high (`ACT-09-partition-group/j`);
   - the frame is the content's true extents + 10 each side; a wider title widens both sides by half the excess (corpus
     `fhir-registry-protocols-ig` workflow: content wider on one side);
   - a frame whose title is wider than its content sits **0.453** lower than the 10 below its predecessor (`p3`, `p4`, `q1`–`q4`, `b`,
     `j`). Observed only, not explained;
   - a nested first partition starts at `tab + 10 + drop`;
   - the side lines are 2 px solid pieces, so the right side can sit at content + 12 (`ACT-09-partition-group/h`).
9. **Partition title solid span.** 22.6 makes the title solid in x up to `textW + 5`. That holds only for a title that sets the frame width. Under
   wider content only a 2 px piece 3 beyond the text's end is solid. Otherwise a long title keeps the content's side gaps open: corpus `cgm` has
   its widest frame 12 left of its widest action, against 20 when the full title is solid. The narrower span also makes
   `ACT-09-partition-group/h` exact (it was 0.122 off).
10. **Note width counts trailing blanks.** In a multi-line note, a line's trailing blanks widen the note without being drawn. Corpus `cgm`:
    `e.g., every 2 weeks` followed by eight blanks makes the note 32.9 wider. Kept in `Node.Note.padded`.
11. **A blank note line** is one `text` holding a single NBSP, with no `textLength`. This is the class and sequence rule, applied to activity
    notes (corpus `MII-PRO`). It applies to the structured layout too.
12. **The colour-prefix banner** (`#color:` on an action) is page furniture through the renderer's offset. It no longer keeps a diagram on the
    structured layout.

## Results

Activity features: 503 of 524 images pass T2 (430 before). Case files T0 / T1 / T2: 34 / 34 / 27 of 35. The `ActivitySuiteTest` floors were
raised from 29 / 29 / 20 to these values. Activity corpus suite: T2 41 of 47 (36 before); T1 47 of 47 and T0 47 of 47, unchanged. Newly
passing T2: `UC_eMed_01_01_plancheck`, the three `tewhatuora fhir-sdhr` files and `HL7/cgm` flow. No file dropped a tier.

## Stall rule

Each remaining file got a bounded look at the stored oracle output:

| file | refusal or residual | status |
|-|-|-|
| `HL7/cgm` flow | placed; trailing note blanks and the title solid span | **passes** (deviations 9, 10) |
| `MII-PRO-Terminologie-Entscheidungsbaum` | placed; the body (canvas, every element, the NBSP lines) is exact | fails on the title only: our two-line `plain` title is 5 lower than the oracle's (text top 20 against 15), with the body at the same y. `THM-03-activity/plain` shows the same 5 px. That code is shared furniture (`FurnitureComposer`), outside this work package |
| `davinci-epdx` member-match, single-member-match | `label`, then a branch ending in `detach` after an action | open in the spec (22.10): `label` costs an uncompressed 35 row, so it cannot simply be skipped; the beside offset of a detached branch with actions (222 from the tip) is unexplained; note on `start`; switch in a branch |
| `fhir-patient-correction` workflow-basic | `Padding 2`, `<<task>>` stereotypes, five-lane fork in a repeat with detach and while | not modelled |
| `fhir-subscription-backport-ig` workflow-overview | `Padding 2`, swimlanes inside `split`, hidden arrows, `kill` | not modelled. The oracle also draws the literal text `<style> Padding 50 </style>` (from `ParticipantPadding 50`) |
| `ansforge` sf-activity | swimlanes, a labelled dashed arrow across lanes | structured layout: x exact; y 1.27 low from the two-line bold lane header, +5.4 after the labelled arrow, +15.4 after the decision; the arrow label is 395 off in x |

## Probe questions for a spec session

1. `label L` between two elements, at top level and inside a branch with a sibling: does it add a nominal row (35 in davinci), and does that row
   compress when the sibling leaves it free?
2. A branch that ends in `detach` after one or more actions, drawn beside the decision: how far right of the tip does it go, as a function of the
   action width, the other branch's width and anything below the decision (davinci: 222, held open by a switch)?
3. A `note left` on `start`: is it solid like an action note, and what does it add to the left margin (davinci: hexagons 10 right)?
4. A switch inside an `else` branch, with short and long case labels.
5. A `!theme plain` title of one and of two lines over an activity diagram: the title text top and the gap to the body (MII-PRO, THM-03 plain:
   oracle top 15, ours 20). This is a furniture question.
6. `skinparam Padding 2`: action size and every gap (workflow-basic, workflow-overview).
7. Swimlanes: the header height of a two-line bold lane title at 12 px; the gap added by a labelled arrow that changes lane; the x of that label
   (sf-activity). Also swimlanes inside `split` with hidden arrows (workflow-overview).

## Notes

- The `LayoutFidelityTest` failures in the CLS-30 class cases are pre-existing on the base commit 12dec959 and unrelated.
- Commit 48408e7f lacks the agent `Co-Authored-By` trailer. History is not rewritten to add it.
