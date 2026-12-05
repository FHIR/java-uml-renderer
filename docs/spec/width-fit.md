# Width-fit: why five fitted graphs have the wrong natural width

Status: measured 2026-12-04 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX profile, SVG without
metadata, macOS, Java 21). Spec session of decision [1381](../decisions/1381-width-fit-spec-probes.md), answering the five
probe requests of decision 1379 (branch `t3/width-fit-layout-fixes`). Clean-room: every statement comes from purpose-written
probes, from the oracle run on scratch copies of the five corpus files with the `scale` line removed (natural output, not
stored), and from the stored corpus output. Our numbers come from the CLI of the 2026-12-04 `dev` build; for these
families its output is byte-identical to the committed `ours/` snapshots.

Feature cases (stored official output and `ours/` snapshots):

| Case | Blocks | Rules |
|---|---:|---|
| `testdata/features/state/STA-09-width-fit-order` | 15 | O1, O2, L1, S1 |
| `testdata/features/state/STA-10-ltr-rank-gaps-notes` | 14 | W1, G1, F1, D1 |
| `testdata/features/description/CMP-21-label-rank` | 9 | L1, G1, D1, label term |
| `testdata/features/class/CLS-30-nested-cluster-rank` | 9 | G1, L1, cluster-rank stall (section 8) |

Related: [scale.md](scale.md) section 10 (the natural width `X` as a maximum of terms; the fit divides the target by `X`),
[graph-layout.md](graph-layout.md) sections 3, 11, 16, 17, 19.3, 20 (rank length, labels, notes, order, cycle breaking, rule C1),
[state.md](state.md) section 3.2, which section 2 below corrects.

Conventions: "slot" is the rounded box of scale.md 10.1 (`W = round(w)`, the drawn box left-aligned in it). "Rank" counts
along the rank axis (vertical in TB, horizontal in LTR). When a diagram has an edge label, ranks are doubled: rank `2k` holds the nodes of
original rank `k`, and odd ranks hold label nodes (graph-layout 11.1). "Ours" is the current `dev` behaviour.

## 1. Summary

| # | Rule | Status | Ours today | Files it affects |
|---|---|---|---|---|
| W1 | `hide empty description`: empty state is `max(50, tw + 10)` wide | pinned | `tw + 20` | `microbiology-workflow` |
| G1 | In a diagram with any edge label, **every** rank gap is `2*ceil(ranksep/2) + m` (`m` = label slot, or 1 when the gap holds no label) | pinned | `ranksep` in gaps without a label; `ranksep + m` with one | `microbiology-workflow`, every labelled graph |
| F1 | LTR fork or join bar: rank slot 16, bar drawn at the slot's left edge | pinned | slot 24, bar centred | `microbiology-workflow` |
| L1 | Label node rank: exact middle of the edge's doubled span, with a top-level composite counted as one rank | pinned | first label rank of the span (the middle gap for odd spans) | `concept-mappings`, `sample` |
| O1 | Initial order: depth-first by creation order, out-edges in statement order, an edge to a composite before the others | partial (tie rule) | long edges passed on the left | `sample` |
| O2 | Order in a composite: reverse declaration order, then the head of a flat link placed right after its tail | pinned | the unlinked member moved to the end | `order-statuses` |
| D1 | A curve, hidden or drawn, that bulges left of the boxes: drawing shifted until the curve's extremum is at x 6; then `X = R + 5` | partial | not modelled | `microbiology-workflow`, `concept-mappings` |
| S1 | Self-loop label in a composite: label left = slot right + 20, composite right = label right + 17 | pinned | + 20.3 from the real right, + 19 | `sample` (2.6 px) |
| — | Ranks of a nested frame reached by mixed up and down edges | **not derived** (D15); nested members as first search roots explains 3 of 4 probes | | `fhir-sdhr-resource-model` |

## 2. W1: empty states under `hide empty description`

An empty state (no description, not composite, not a pseudo state) under `hide empty description` is a `rect` of width
`max(50, tw + 10)` and height `max(40, n * 16.4885 + 10)` for `n` text lines. The text block is centred in the box, with its lines left-aligned in the block. So
with `W > 50` the text starts at `x + 5`.

| Block | Text width | Box (official) | Ours |
|---|---:|---|---|
| STA-01 `p-hide-empty-widths` `Medium` | 54.476 | 64.476 | 74.476 |
| `p` `Longer label right here` | 155.183 | 165.183 | 175.183 |
| `p` `Two\nLines` (2 lines) | 35.137 | 50 x 42.977, text at `x + 7.432` (centred) | 55.137 x 40 |
| STA-10 `a` `Some long label` | 108.370 | 118.370 | 128.370 |
| STA-10 `a` `Two\nlines here` | 66.165 | 76.165 x 42.977, text at `x + 5` | |
| corpus `microbiology-workflow` `Susceptibility (0..*)` (Arial 12) | 99.369 | 109.369 | 119.369 |

state.md 3.2 says `max(50, tw + 20)`. The stored official output of its own probe contradicts that, and this section supersedes it.
Every empty state in `microbiology-workflow` is 10 px too wide in ours. That moves the rank boundaries wherever a state is the
widest member of its rank.

## 3. G1: rank gaps in a labelled diagram

When a diagram contains at least one edge label (a `: text` on a link or a `note on link`), every rank gap is `2 * ceil(ranksep / 2) + m`, where
`m` is the slot of the widest label node in that gap (along the rank axis) and `m = 1` when the gap holds no label. Without any label in the diagram the
gap stays `ranksep`. This is the same in TB and LTR, and in state, description and class diagrams.

| `ranksep` | gap without label, unlabelled diagram | gap without label, labelled diagram | gap with label `lk` (`m` 19) |
|---:|---:|---:|---:|
| 20 | 20 | **21** | 39 |
| 25 | 25 | **27** | 45 |
| 30 | 30 | **31** | 49 |
| 31 | 31 | **33** | 51 |
| 36 (default) | 36 | **37** | 55 |
| 45 | 45 | **47** | 65 |

Probes: STA-10 `f` to `i` (ranksep 30, 25, 36), CMP-21 `f`, CLS-30 `h` (TB, all families), STA-10 `j` and `k` (LTR: a right note after a labelled
rank is `ranksep + 1` away). The rows for 20, 31 and 45 come from scratch probes of the same shape. Ours has the `m` term but uses `ranksep` without the rounding. Its gaps without a label are 1 px short (2 px for odd
`ranksep`), and its labelled gaps are 1 px short for odd `ranksep` (`h`: 44 against 45).

A `note on link` is a label node whose slot is the note width + 10 (5 on each side). For `l2` (scratch) and
`microbiology-workflow`, the gap is `30 + (87 + 10) = 127` around the note on the culture link. Ours already has this.

## 4. F1: fork and join bars left to right

Left to right, a `<<fork>>` or `<<join>>` bar (8 wide, 80 tall) occupies a rank slot of **16** along the rank axis and is drawn at the slot's left
edge. STA-10 `c`: `A` slot right 56, `+30` gives the bar at x 86..94, and the next rank starts at `86 + 16 + 30 = 132`. In `d`, the bar is first: x 6..14,
and the next rank starts at 52. Ours uses a slot of 24 with the bar centred (bar at 94, next rank at 140): 8 px more per fork rank. Top to bottom (`e`), the
rank slot is 24 and the bar is drawn at its top edge. Ours already matches. Left to right, the bar is also centred across the rank on its
neighbours (`c`: y 31..111 between `B` and `C`). Ours draws it from the rank's top edge.

## 5. Validation on `microbiology-workflow` (question 3)

Natural oracle output. LTR, `ranksep 30`, labelled because of the `note on link`, so every gap without a label is 31. Rank centres (slot
centres, `left + W/2`) and the rule chain, starting from rank 0 at centre 87.371 (section 7 explains that offset):

| Rank | Widest member (slot) | Centre | Rule step |
|---|---|---:|---|
| 0 | start note, W 140 | 87.371 | (D1 offset) |
| 1 | top note of `check`, W 131 | 253.871 | `87.371 + 70 + 31 + 65.5` |
| 2 | `fork1` | slot left 350.371 | `253.871 + 65.5 + 31` (F1) |
| 3 | left note of `culture`, W 133 | 463.871 | `350.371 + 16 + 31 + 66.5` |
| 4 | top note of `culture`, W 120 | 621.371 | `463.871 + 66.5 + 31 + 60` |
| 5 | `identification`, W 107 | 861.871 | `621.371 + 60 + (30 + 97) + 53.5` (G1, note on link 87 + 10) |
| 6 | `fork2`, `fork3` | slot left 946.371 | `861.871 + 53.5 + 31` |
| 7 | top note of `susceptibility`, W 136 | 1061.371 | `946.371 + 16 + 31 + 68` |
| 8 | right note of `orgProps1`, W 163 | body left 1160.371 | `1061.371 + 68 + 31` |

Every step matches the stored geometry to 0.001. The note's drawn right is `1160.371 + 163.054 = 1323.425`, and `X = 1323.425 + 5 = 1328.425` (D1).
That is the natural width of the stored scaled SVG (`1100 / 1328.425`, title font 16 → 13.249). The 1379 reading of a "right-note slot with +5" is
D1, not a note rule. Without the shift, a right note counts `+ 15`, as in STA-10 `j`, `k` and the scratch reductions `c`
and `k-*`.

Ours, by the same chain, is 21 px longer from rank 0 to the note: +10 (W1 on `identification`), +16 (F1, two fork ranks) and −7
(G1, seven gaps without a label), with 2 px from ours' own note placement in rank 0. Its rank 0 also starts at 6 instead of 17.371. W1 + F1 + G1
alone would bring ours to about `X = 1327.1`, 1.2 px under the window 1328.3–1333.3 of scale.md 10.4. The rest is D1.

## 6. L1: the rank of a label node

An edge from rank `a` to rank `b` (doubled ranks, `b − a = 2k`) puts its label node on rank `a + k`, **the exact middle**. When `k` is even, that is
a node rank, and the label sits beside the nodes of that rank. When `k` is odd, it is a label rank. For the middle, a **top-level composite
state counts as one rank**. When the middle falls on the composite, the label goes to the middle of the composite's expanded span.

| Probe | Edge (doubled ranks) | Official label rank | Ours |
|---|---|---|---|
| CMP-21 `a`, `b`, STA-09 `l`, CLS-30 `i` | `A` 0 → `C` 4 (and reversed) | 2, beside `B` | 1 |
| CMP-21 `c` | 0 → 6 | 3 | 3 |
| CMP-21 `e` | `A→C` 0 → 4, `B→D` 2 → 6, `A→D` 0 → 6 | 2, 4, 3 | 1, 3, 3 |
| STA-09 `o` (chain) | `A→Z` 0 → 10, `B→Z` 2 → 10 | 5, 6 (beside `C2`) | 5, 5 |
| STA-09 `n` (composite `Box`) | `A→Z`, `B→Z` with `Box` as one rank (0, 2, 4, 6) | 3 (above `Box`), middle of `Box` (between `in1` and `in2`) | 3, 3 |

**Validation, `concept-mappings` (question 4).** Natural oracle: `SMVC` rank 0, `SCTVC` and `SMIG` rank 2, `TD` rank 4, `OSVC` rank 6. All eight
labels are on L1's rank: `SMVC→TD` and `TD→SMVC` on rank 2 (y 147.6 to 178.2, the band of `SCTVC`/`SMIG`), `SCTVC→TD` and `SMIG→TD` on 3,
`OSVC↔TD` on 5, `SMVC↔SCTVC` on 1. Rank 2 is, left to right, `SCTVC` (x 151.755), label `SMVC→TD` (448.755), label `TD→SMVC` (609.755), `SMIG`
(781.755). The two label slots in `SMIG`'s rank push it about 370 px right of ours, where both labels are on rank 1 and rank 2 holds only `SCTVC` and `SMIG`.
The label texts and the node widths already agree (1379). The order of that rank (labels between the two nodes) follows the
crossing reduction and is not derived separately here.

**Validation, `sample` (question 1).** `State1` rank 0, `State2` rank 2, the composite `State3` rank 4 as one rank, the end rank 6 collapsed.
`State1→[*]` (0 → 6) has its label on rank 3 (y 199.6, beside the `State2→State3` label). `State2→[*]` (2 → 6) has its label in the middle of the composite
(y 370.6, beside `long1`). `State2→State3` (2 → 4) is on rank 3, and the two composite exits are on the rank after the composite. All four match.

## 7. D1: a curve on the left shifts the drawing

When an edge's spline bulges left of every box (a detour around a note between two stacked nodes, or a long back edge),
the drawing is translated right until the curve's **true extremum** is at x 6. That is the extremum of the Bézier curve, not of its control polygon.
Hidden edges count: the curve is routed and measured but not drawn.

- STA-10 `m` (visible `s1 -> s2`, `note top of s2` between them, LTR): the curve `12.898,80 → 3.701 → 3.701 → 12.898,122` has its extremum
  `0.25 * 12.898 + 0.75 * 3.701 = 6.000`. The node box of rank 0 starts at 27.898, so the shift is `s = 21.898`. STA-10 `l` (the same link `[hidden]`) is identical. In `n` (the note
  on `s1`, above the column) there is no detour and no shift. Ours places the top note of `s2` above the whole rank, so it has no detour.
- CMP-21 `i` (a back edge with a label): the curve's extremum is at 6.000. `concept-mappings`: the `SMVC→SCTVC` curve (control x 2.195) has its extremum at
  6.03 (sampled), and all boxes sit at `x.755`.
- `microbiology-workflow`: `s1 -[hidden]> s2` with `note top of s2` between them. Rank 0 starts at 17.371 (shift 11.371).

**Width with a shift (partial).** Let `R` be the largest drawn right edge after the shift. Then `X = R + max(15 − s, 5)` fits `l`/`m` (`282.898 + 5`, canvas 288
against 277 unshifted) and `microbiology-workflow` (`1323.425 + 5 = 1328.425`, exact). Put another way, the canvas grows by `max(0, s − 10)`. It does **not** fit
`concept-mappings`: `X = 1046.004 = R + 4` with `R` = `SMIG`'s drawn right 1042.004 (the X1 node term `781.755 + 260 + 15 = 1056.755` is not
applied either; scale.md 10.3). The margin after a shift is 5 in two cases and 4 in one. Its rule, and the shift amount, are open. The shift is a
property of the router's curve, not a formula of the boxes.

## 8. SDHR (question 5): nested frame ranks, not derived (D15)

The natural oracle ranks of `fhir-sdhr-resource-model` are `condition` 0, `medicationrequest` 1, `allergyintolerance`/`observation` 2,
`medicationdispense`/`immunization` 3, and the frames `NationalIdentifier` and `Notes` 4. In ours, `condition`/`allergyintolerance`/`observation` are on 0,
`medicationrequest`/`immunization` on 1, the frames on 2 and `medicationdispense` on 3. The hidden flat links (`-[hidden]right-`) between `condition` and `allergyintolerance` and between
`medicationrequest` and `medicationdispense` are **not** honoured by the oracle. For the class family, the pair rule R-D2 (graph-layout 20.1) would make
`medicationrequest`/`medicationdispense` flat, and CLS-30 `a`, the same member graph without the nested frame, is flat as R-D2 says (members on two ranks,
`m1` beside `d1`). So the SDHR ranks are produced by the twelve links between the members and the nested frame's two classes (`-down--`,
`--down--`, `-up--`), not by the member links.

Reduction: three members and one nested class `p`.

| CLS-30 block | Links to `p` | Official ranks | R-D1 (creation order) | R-D1, nested members as first roots | Ours |
|---|---|---|---|---|---|
| `c` (p not nested) | `x1 -d- p`, `x2 -up-- p`, `x3 --> p` | x3 1, p 2 | p 2 | (not nested) | p 2 |
| `b`, `g` (p in frame `G`) | the same | x1 x2 0, **x3 1, p 1** | p 2 | x2 3, p 1 | p 2 |
| `d` (G) | `x1 -d- p`, `x3 --> p` | p 2 | p 2 | p 2 | p 2 |
| `e` (G) | `x2 -up-- p`, `x3 --> p` | **p 0**, x1 x2 2, x3 3 | p 2 | p 0, x2 2, x3 3 | p 2 |
| `f` (G) | `x2 -up-- p` | p 0 | p 0 | p 0 | p 0 |

A nested frame changes the cycle breaking. Running the depth-first search of R-D1 with the nested frame's members as its **first roots** reproduces
`d`, `e` and `f`. In `e` the search starts at `p`, keeps `p → x2` and reverses `x3 --> p`. `b`/`g` still break every reading: the oracle keeps
`x1 -d- p`, violates both `x3 --> p` (same rank) and the `up` link, and leaves `x2` beside `x1`. That is not a cycle reversal with lengths kept. The readings
tried were R-D1 in creation or statement order, nested members first, edges to the frame collapsed to one node, cluster edges first, and member links only
with the frame below. None gives `b`. Applied by hand to SDHR, "nested members first" ranks `Patient` and `HPI` apart, while the oracle keeps both frames on
one rank below everything. **Stall (D15):** the rank rule for a nested frame reached by conflicting up and down links is not derived.
`fhir-sdhr-resource-model` stays a layout failure. The `SDHRFrame` right edge (1209 against 1390) follows from these ranks. Its date text
keeps its separate partial T1 exception.

## 9. O1 and O2: order inside a rank (questions 1 and 2)

**O1 (partial).** The initial order of every rank comes from one depth-first search. Roots are taken in creation order. Out-edges are followed in statement order,
but an edge to a composite goes before the node's other edges. A long edge's virtual nodes take their place when the edge is followed. With no crossing to remove,
that order is final. Probes (STA-09; positions from the stored output):

| Block | Statements that matter | Official | Ours |
|---|---|---|---|
| `a` (= the `sample` structure) | `Pa → Pb`, then `Pa → [*]`; `Pb → Box`, then `Pb → [*]` | `Box`, then both long edges to its right | `Pa`'s long edge left of `Box` |
| `b` | `Pa → Zed` (long), then `Pa → Pb`, `Pb → Box` | long edge left, `Box` right | long edge left |
| `c` | `Pb → Zed` (long), then `Pb → Box` | **`Box` left** (composite edge first) | `Box` left |
| `d` / `e` | `Pb → Zed` then `Pb → Q`, or the reverse (plain `Q`) | long edge left / `Q` left (statement order) | long edge left in both |
| `f` | `state Q` declared first, `Pb → Box` before `Pb → Q` | `Q` left of `Box` (creation order) | `Q` left |

Scratch variants agree: the start link, labels, the self-loop, the composite's own end links and the declaration position of
the composite (`s03` to `s10`, `t-b`, `t-c`, `w-c` to `w-g`) do not change the side. The partial status is the tie rule: in `c`, a plain depth-first search would put the
long edge first, and only the "composite edge first" clause explains the result.

**Validation, `sample`.** Doubled ranks, natural oracle: rank 0 `[*]`, `State1`; rank 1 label `Succeeded`, `State1`'s long edge; rank 2
`State2`, long edge; rank 3 label `State2→State3`, `State2`'s long edge, label `State1→[*]`; ranks 4–8 composite, `State2`'s long edge, `State1`'s long edge. That is O1's
order everywhere (x 312.5 < 392.7 < 472.5 on rank 3), and it puts `State1` and `State2` right of the composite (x 402.5 and 360.5; ours 44 and 347). The width
itself is the path term of the `State1→[*]` curve (control point 541.719 + 5 = 546.719, scale.md 10.2). That is a routing result, which O1 does not give.

**O2 (pinned).** Inside a composite, members are ordered in **reverse declaration order** (rule C1). Then the head of each flat link (`-r->`, or
`-l->` read reversed) moves to directly after its tail. The order of the external start's links does not matter. At top level, declaration order is kept and
the same flat move applies.

| STA-09 block / scratch | Declaration (inside `Outer`) | Official rank of the start's targets | Ours |
|---|---|---|---|
| `g` (= `order-statuses`) | act hold fin err mid unk | unk, mid, err | mid, err, unk |
| `h` | the same, start links swapped | unk, mid, err | mid, err, unk |
| `i` | act hold fin mid unk err | unk, mid, err (reversed: err unk mid; `err` follows `mid`) | mid, err, unk |
| `j` | unk mid err fin hold act | mid, err, unk | mid, err, unk |
| scratch `o-c`, `o-k` | … err unk mid / … mid err unk | mid, err, unk / unk, mid, err | |
| `k` (top level) | act hold err mid unk | mid, err, unk | mid, err, unk |

The external start sits at the mean of its two targets' centres (`g`: 102 = (68 + 136)/2). The rank is centred over the nested
composite below (`g`: row 43..229, `fin` 30.5..241.5, both centred at 136).

**Validation, `order-statuses`.** Declaration `active onhold ended error draft unknown`, reversed `unknown draft error ended onhold active`. The flat
`draft -r-> error` keeps `error` after `draft`, so the first rank is `unknown` (34..116.3), `draft` (134.5..187.2), `error` (206..340.4). The second rank is
`active`, `onhold` (`active -r-> onhold`). The start is at x 118 = (75.16 + 160.83)/2. `error`'s slot ends at `206 + 134 = 340`, `ended` ends at 340, and the composite ends at
`340 + 16 = 356`. With a link crossing its border vertically, `X = 356 + 7 = 363` (scale.md 10.2), the stored natural width (`600 / 363`, font 23.140).
Ours puts `unknown` at the end (x 382), which makes the composite 481 and gives `X` 488. With O2, the remaining positions are the engine's own placement, which
already centres a row over a nested composite in these probes (`g` ours: `fin` 30..241).

## 10. S1: a self-loop label inside a composite

STA-09 `m` and the `sample` composite: the label of `w --> w` starts at the slot right of `w` + 20 (`12 + 148 + 20 = 180`; `sample`: `12 + 190 + 20 = 222`).
The composite ends at the label's right + 17 (`214.29 + 17 = 231.29`; `sample`: `281.935 + 17 = 298.935`). Ours measures from the real right (+20.3) and adds 19, so
its composite is 2.6 px wider in `sample` (295.5 against 292.9).

## 11. Smaller findings

- **Description label term.** CMP-21 `h` (`A --> B : "short"`): official canvas 63 = label right 55.862 + 7 (scale.md 10.2). Ours 72. Our description
  renderer adds about 16 after a label where the class and state renderers add 7.
- **Creole link text in a rectangle** (`[[url text]]`) does not change the rectangle (CMP-21 `g`, scratch `u1` to `u3`: same box and canvas as plain text).
- **LTR right note** sits on the next rank, `ranksep` after the target's rank (`ranksep + 1` under G1). Its pointer starts at the target's right edge.
  Ours places it at `ranksep` without G1's +1: STA-10 `j` and `k`, note body 1 px left. The canvas is the same there only because of the integer rounding.

## 12. What remains unexplained

1. **SDHR**: ranks of a nested frame reached by conflicting up and down links (section 8; CLS-30 `b`, `g`). Stalled under D15. File:
   `tewhatuora/fhir-sdhr/fhir-sdhr-resource-model`.
2. **D1 margin and shift**: the right margin after a left shift (5 in two cases, 4 in `concept-mappings`), and the shift itself, which is the extremum of a
   routed curve. Files: `hl7-eu/laboratory/microbiology-workflow` (needs the shift for its last 1.2 px), `hl7ch/ch-vacd/concept-mappings`.
3. **Order of label nodes inside a rank** (`concept-mappings` rank 2, labels between `SCTVC` and `SMIG`): crossing reduction (graph-layout 19.3).
4. **Exact positions after the order is right** (`sample`, `order-statuses`): these come from the placement and routing of our own engine. In `sample`, the width
   is the extremum of one curve (`State1→[*]`, control point 541.719), which only a matching route reproduces.
5. **O1 tie rule**: why an edge to a composite is followed before a node's earlier long edge (`c`). It is pinned by observation only.

## 13. Probe index

STA-09: `a`–`f` (O1), `g`–`k` (O2), `l`, `n`, `o` (L1), `m` (S1). STA-10: `a`, `b` (W1), `c`–`e` (F1), `f`–`k` (G1), `l`–`n` (D1).
CMP-21: `a`–`e` (L1), `f` (G1), `g` (link text), `h` (label term), `i` (D1). CLS-30: `a`–`g` (section 8), `h` (G1), `i` (L1). The scratch reductions of the five
corpus files (natural renders, rank-0 bisection of `microbiology-workflow`, `s*`/`t-*`/`v-*`/`w-*`/`o-*`/`c*`/`d*` variants) were not stored.
Each rule above has a stored block.
