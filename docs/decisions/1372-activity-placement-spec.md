# 1372 Activity placement: a box model with global compression

Date: 2026-12-04. Spec session: the oracle was run, no library code was changed and no build was run. It follows decisions 1343, 1344, 1351 and
1357, where the activity placement causes stalled. The spec is [activity.md](../spec/activity.md) section 20 (placement model) and section 21
(bullet actions). At the start, activity stood at 25 of 42 rule-based files at T2.

## Decision

The new-syntax activity layout is specified as **one model** with four steps, in this order:

1. a nominal recursive box layout, in which every block reports its height, an open/closed flag and padded extents `EL`/`ER` to its parent;
2. a global horizontal compression, in which every gap wider than 10 in the x projection of all solid items shrinks to 10;
3. a global vertical compression, the same on y with 20;
4. a translation to the page margins, then the canvas.

The local rules of earlier rounds are what this model produces on their probes. Spec 20.15 lists the superseded statements.

## Rules (activity.md 20.2 to 20.10)

- Elements: action `w = textW + 20`, `EL = ER = max(w/2, 15)`. Hexagon `max(textW + 24, 48)`; an empty condition is 24 wide and spaced as 30.
- Sequence: nominal gap 35 after an open element, 10 after a closed one.
- `if`/`else`: `D = max(hw + 20, ER(then) + 20 + EL(else))`, with branches 10 below the hexagon and the join diamond 6 below the lower branch.
  `EL`/`ER` add 10 beyond the branches, or the label width beyond the tip.
- Straight-down branch (missing or empty else, empty then, or a branch that only ends): the branch starts 24 (24.478 with a label) below the hexagon,
  with the diamond nominally 24 below the branch. A branch that only ends is drawn beside the decision, at `max(22, label + 11)` from the tip.
- `elseif`: columns `max(sh, EL)` / `max(sh, ER, label)`, 20 apart, with a real or virtual else column. The axis is the middle of the row.
- `switch`: lanes packed 20 apart, no extra padding as a child.
- Notes: `20 + noteW` added to the element's extent; notes are solid.
- Solid set: boxes, circles, hexagons, diamonds, labels (`[baseline - 9.68, baseline + 1.5]`), notes, and the arrowheads between elseif hexagons
  and before a beside ring. The elseif join line is solid in y only. Edges and the else line are not solid.
- Margins: effective left 16 (labels and circles `x + 1`, a straight-down or first-elseif hexagon `tip - 9`); top 15 for a circle, 16 otherwise;
  `W = floor(R + 20)`, `H = floor(B + 19) + 1`. `!theme plain` uses 11 and 10, and the canvas is 5 smaller.
- Bullet actions (section 21): a line starting with `*` is an action whose text is the line minus one `*`. The rest is Creole, so `** b` is a level 1 bullet item.

## Evidence

Six new probe cases hold 88 images with oracle output: `ACT-03-placement-ifelse`, `-nested`, `-vertical`, `-beside`, `-elseif` and `ACT-12-placement-notes`.
`ACT-01-bullet-actions` adds 13 images. A scratch prototype of the model, reading text widths from the stored SVGs, reproduced every text within the T2 position
tolerance in:

- all 83 placement images;
- all probes of earlier rounds that were recorded as not derivable: `ACT-03-elseif-lane-grid` 54/54, `-elseif-lane-distance` 20/20,
  `-elseif-three-else` 18/18, `-nested-if-lanes` 19/19 and `-nested-if-else-rows` 17/17;
- six of the 17 failing corpus files: `Condition-flow-Patient`, `flowchart-debugging`, `3-way-focusing`, `dsa_breach`, `routing-mdm-t02` and `routing-oru-r01`.
  Their canvases are exact or within 2 %.

Most positions are exact to 0.01. The larger residuals, all under 2, come from one-character texts, whose widths the oracle does not write, and from a three-case switch with an empty label.

The two `davinci` files were checked by hand: they need a note on `start`, `label`, and a beside branch ending in `detach` after an action, none of which is in the model.
The other nine failing files need constructs that the model does not express yet. The per-file table is activity.md 20.13.

**Expected gain:** 6 files, to **31 of 42**, if the model replaces the current placement for the constructs it covers. The 95 % target (40 of 42) also needs
notes, fork/split, repeat/while, swimlanes, partitions, multi-line conditions and 10, 14 and 16 px metrics inside the model (20.14).
Most of those already have observed rules in sections 6 to 11 and 16a. The open work is to restate them as nominal values before compression.

## Open questions

1. Fork and split lane spacing: 28 for two small lanes, 10 for three lanes or a wide lane. This does not follow from compression (fork bars are probably
   solid, but that was not shown).
2. The nominal values of repeat and while bodies (16a gives drawn values).
3. A switch inside a branch with short labels puts its lanes at `hh + 20` from the switch axis instead of `hh + 15` (`ACT-04-switch-in-if-gap`, 0 of 9). A blocked
   switch has nominal case tops at 47.91 and a diamond 110 below. A single-case switch puts its lane to the right.
4. A branch ending in `detach` after actions is drawn beside the decision; its horizontal offset is open (222 in `davinci`; 16a gives 25.747 for ACT-11/c).
5. `label` appears to take one nominal 35 row (one file).
6. The `EL`/`ER` padding of an elseif chain nested in a branch (assumed +10), and the height of a closed straight-down branch (assumed +20).
7. A single action's canvas is 1 px narrower than the canvas rule gives.

## Design-contest recommendation

**Not contested on the model.** Three rounds (1343/1344, 1351, 1357) tried to patch local rules and stalled. The "pull", "clamp", "+15" and
"pass-one axis" effects they recorded are global: a gap closes only if nothing anywhere in the diagram spans it. A local rule can only approximate
that, and the approximations broke on the next probe. One model now reproduces 153 earlier probe images (128 of them recorded as not derivable) and 83 new ones, so alternative models
have nothing to compete on.

The implementation choice is narrower and does not need competing authors. `ActivityLayout.java` (3 053 lines) places elements with local rules.
The recommended route is a **single engineering owner**:

- Build the box model and the two compressions as a new placement pass for the constructs of 20.2 to 20.10. Keep the existing parser and SVG writer.
- Gate it on every `ACT-03` probe case and on the six corpus files above.
- Then move the remaining constructs (notes, fork/split, loops, swimlanes, partitions) onto it one at a time, restating each observed rule as a nominal
  value and re-checking its probes.

A diagram that holds a construct not yet ported keeps the current placement as a whole, so no file regresses. The ratchet holds this to "no tier drop".
Run a design contest only if the owner wants the incremental route and a rewrite compared. The evidence does not need one.
