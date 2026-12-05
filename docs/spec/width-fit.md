# Width-fit: why five fitted graphs have the wrong natural width

Status: measured 2026-12-04 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX profile, SVG without
metadata, macOS, Java 21). Spec session of decision [1381](../decisions/1381-width-fit-spec-probes.md), answering the five
probe requests of decision 1379 (branch `t3/width-fit-layout-fixes`). Clean-room: every statement comes from purpose-written
probes, from the oracle run on scratch copies of the five corpus files with the `scale` line removed (natural output, not
stored), and from the stored corpus output. Our numbers come from the CLI of the 2026-12-04 `dev` build; for these
families its output is byte-identical to the committed `ours/` snapshots.

Round 2 ([decision 1387](../decisions/1387-width-fit-spec-round-2.md)) is in sections 14 to 23: note order (N1), first-rank detours (D2),
the router's cubic fit (S2), the initial order (O3, A1, replacing O1's statement order) and per-file verdicts.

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
| O1 | Initial order: depth-first by creation order, out-edges in statement order, an edge to a composite before the others | **superseded by O3** (section 17: out-edges by target creation order) | long edges passed on the left | `sample` |
| O2 | Order in a composite: reverse declaration order, then the head of a flat link placed right after its tail | pinned | the unlinked member moved to the end | `order-statuses` |
| D1 | A curve, hidden or drawn, that bulges left of the boxes: drawing shifted until the curve's extremum is at x 6; then `X = R + 5` | partial; the shift is D2 (section 16), the margin is open (section 22) | not modelled | `microbiology-workflow`, `concept-mappings` |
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
   `tewhatuora/fhir-sdhr/fhir-sdhr-resource-model`. *Round 2: more probes (CLS-31, section 21), still open.*
2. **D1 margin and shift**: the right margin after a left shift (5 in two cases, 4 in `concept-mappings`), and the shift itself, which is the extremum of a
   routed curve. Files: `hl7-eu/laboratory/microbiology-workflow` (needs the shift for its last 1.2 px), `hl7ch/ch-vacd/concept-mappings`.
   *Round 2: the shift is resolved (N1 and D2, sections 15 and 16); the margin is still open (section 22).*
3. **Order of label nodes inside a rank** (`concept-mappings` rank 2, labels between `SCTVC` and `SMIG`): crossing reduction (graph-layout 19.3).
   *Resolved in round 2: it is the initial order of O3 and A1 (section 17).*
4. **Exact positions after the order is right** (`sample`, `order-statuses`): these come from the placement and routing of our own engine. In `sample`, the width
   is the extremum of one curve (`State1→[*]`, control point 541.719), which only a matching route reproduces.
   *Round 2: S2 reproduces that control point exactly from four vertices (section 20); the vertices are x placement.*
5. **O1 tie rule**: why an edge to a composite is followed before a node's earlier long edge (`c`). It is pinned by observation only.
   *Round 2: O1's statement order is replaced by target creation order (O3); the composite exception remains observed only.*

## 13. Probe index

STA-09: `a`–`f` (O1), `g`–`k` (O2), `l`, `n`, `o` (L1), `m` (S1). STA-10: `a`, `b` (W1), `c`–`e` (F1), `f`–`k` (G1), `l`–`n` (D1).
CMP-21: `a`–`e` (L1), `f` (G1), `g` (link text), `h` (label term), `i` (D1). CLS-30: `a`–`g` (section 8), `h` (G1), `i` (L1). The scratch reductions of the five
corpus files (natural renders, rank-0 bisection of `microbiology-workflow`, `s*`/`t-*`/`v-*`/`w-*`/`o-*`/`c*`/`d*` variants) were not stored.
Each rule above has a stored block.

## 14. Round 2: what decision 1384 left open (decision 1387)

Measured 2026-12-04 on the same pinned oracle (PlantUML 1.2026.10, Smetana pragma, SANDBOX, macOS, Java 21). Spec session of
decision [1387](../decisions/1387-width-fit-spec-round-2.md). Sources: purpose-written probes, the stored corpus output, natural
renders of the four corpus files with the `scale` line removed (scratch only, not stored), and our CLI from a scratch build of
`84799349` (its output reproduces the committed `ours/` snapshots of STA-07, STA-09, STA-10, CMP-21, CLS-19 and CLS-30 byte for
byte). The reverted L1 trial `800ff27b` was built the same way and scored with the repository's comparator (no raster) on the
files it lost.

New feature cases (stored official output and `ours/` snapshots):

| Case | Blocks | Rules |
|---|---:|---|
| `testdata/features/state/STA-11-ltr-note-gather-detour` | 15 | N1 (`a`–`f`), D2 (`f`–`o`) |
| `testdata/features/state/STA-12-sibling-creation-order` | 5 | O3 |
| `testdata/features/description/CMP-22-initial-order` | 10 | O3, A1 |
| `testdata/features/class/CLS-31-frame-rank-probes` | 8 | frame ranking (section 21) |

| # | Rule | Status | Ours today | Files |
|---|---|---|---|---|
| N1 | Left to right, every `note top of` note of a flat chain sits before the chain's first noted member, the note of the last member outermost | pinned | each note directly before its own target | `microbiology-workflow` |
| D2 | A flat edge spanning nodes of the first rank is routed outside the rank: joints at `ranksep/2` (unlabelled) or `ceil(ranksep/2)/2` (labelled) outside the column, curve arms 4/9 of the chord, halved until the curve stays in its corridor | pinned on visible probes; corridor partial | fixed joints 9 outside, own bulge | `microbiology-workflow` |
| O3 | Initial order: depth-first search, roots in creation order, a node's out-edges in **creation order of their targets**; replaces O1's statement order | pinned | state: statement order; class and description: creation order per rank without the search | `concept-mappings`, `ActorsAndTransactions`, `sample` |
| A1 | Of two antiparallel edges, the one kept by cycle breaking is ordered before the reversed one | pinned | reversed first in some shapes | `concept-mappings` |
| S2 | Every fitted cubic of the router has arms of `4/9 × chord × 2^-k`, with bisector tangents at interior vertices | pinned (visible probes, corpus statistics) | own router | `sample` (sets its width exactly), every curve term |

## 15. N1: top notes in a left-to-right flat chain

Left to right, `->` links make a chain of members on one rank, and a `note top of` member note is a node of the same rank. When
several members of one chain have top notes, **all of them sit immediately before the first noted member**, ordered by
descending chain position of their targets: the note of the last noted member is outermost. Declaration order of the notes and
of the links does not matter. With a single note this is simply "directly before its target", which is STA-10 `l` and `m`.

| STA-11 block | Notes on | Official order along the rank | Ours |
|---|---|---|---|
| `a`, `b` (notes declared in either order) | s1, s2 | n2, n1, s1, s2 | n1, s1, n2, s2 |
| `c` | s2, s3 of three | s1, n3, n2, s2, s3 | s1, n2, s2, n3, s3 |
| `d` | s2, s4 of four | s1, n4, n2, s2, s3, s4 | s1, n2, s2, s3, n4, s4 |
| `e` | s1, s2, s3 | n3, n2, n1, s1, s2, s3 | n1, s1, n2, s2, n3, s3 |

Eleven scratch chains (`c1`–`c11`: every subset of three members, two four-member chains, both declaration orders) agree. In
`microbiology-workflow` the rank-0 order is `GMN61` (top note of `s2`), `GMN58` (top note of `s1`), `s1`, `s2` (y 170.9, 233.9,
296.9, 345.9). Ours puts `s2`'s note between `s1` and `s2`.

## 16. D2: the detour of a flat edge in the first rank

A flat edge whose ends are not neighbours in their rank is routed outside the rank, on the side of the previous rank (left in
a left-to-right diagram). On the first rank this is outside the drawing, so D1 shifts the drawing by the detour's reach. Which
edge detours follows from N1: with notes on both `s1` and `s2` the hidden `s1 -> s2` is between neighbours and is straight
(scratch `n03`, the same layout drawn visibly), and the detour is the **hidden link from the outer note to its target** (`n2 -> s2`)
around the inner note and `s1`. With one note between (STA-10 `l`, `m`) it is the `s1 -> s2` link around the note, as section 7 says.

### 16.1 Joints

The curve has joints on the **joint line** `J = column left − off`, at the first spanned slot's top and the last spanned slot's
bottom (in-rank axis), where `off = ranksep / 2` in a diagram without edge labels and `off = ceil(ranksep / 2) / 2` in a labelled
one (the doubled grid of G1). Visible probes, measured on the drawn curve:

| Block | `ranksep` | Labels | Column left | `J` | `off` |
|---|---:|---|---:|---:|---:|
| STA-11 `g` | 30 | no | 27.099 | 12.099 | 15 |
| STA-11 `k` | 20 | no | 21.583 | 11.583 | 10 |
| STA-11 `i` | 30 | yes | 18.800 | 11.300 | 7.5 |
| STA-11 `j` | 31 | yes | 19.358 | 11.358 | 8 |
| scratch `L02`, `L06`, `L04`, `f03`, `f04` | 40 / 60 / 20 / 40 / 60 | yes / yes / yes / no / no | | | 10 / 15 / 5 / 20 / 30 |

This is why the `microbiology-workflow` shift is small: its `note on link` makes the diagram labelled. The bisection of the
file on scratch copies shows it (rank-0 shift 27.30 up to the ranks before `culture`, 11.42 once `culture` and its `note on link`
are in), and STA-11 `n` against `o` is the same pair reduced: 11.415 labelled, 27.442 unlabelled.

### 16.2 Curve fitting (rule S2)

Every curve the oracle's router draws is a chain of cubics through vertices of a polyline. For one cubic from `P0` to `P3`:

- `P1 = P0 + a · t0` and `P2 = P3 − a · t3`, with **`a = (4/9) · |P3 − P0| · 2^−k`**, `k = 0, 1, 2, 3` (arms 4/9, 2/9, 1/9, 1/18 of the chord).
  The first `k` whose cubic stays inside the routing corridor is taken; if none does, the polyline is split at an interior vertex.
- At an interior split vertex the tangent is the **bisector of the unit vectors** of the two polyline legs that meet there (also
  when a neighbouring vertex is not itself a joint).
- At the true ends (the node centres) the tangent is zero: `P1 = P0` for the first cubic, `P2 = P3` for the last. The drawn curve
  is that cubic clipped at the node outline (STA-11 `g`: the clipped first leg's last arm is `0.336 ×` the unclipped one on both
  axes).

Corpus check, interior cubics of the stored official output (first 400 class SVGs): arm ratio pairs (4/9, 4/9) 37.8 %, (2/9, 2/9)
4.2 %, (1/9, 1/9) 2.6 %, (1/18, 1/18) 1.0 %; the rest are straight segments written as cubics (0/1 and about 1/3) from other
edge shapes. The 15 state SVGs found by the same scan: (4/9, 4/9) 56 % of interior cubics.

### 16.3 Corridor (partial)

The checks that decide `k` and the split use this corridor (left-to-right coordinates, the detour bulging to −x):

- the tail's box and the head's box span the whole rank column and their own slot extended by `nodesep / 2` along the rank;
- between those boxes and the spanned nodes, anything left of the column; along the spanned nodes, anything left of `J`;
- an outer limit at `column left − 2 · off`.

When the straight leg from a centre would cut a corner of this corridor, the polyline gets a vertex at the column edge, `nodesep / 2`
beyond the tail's or head's slot (scratch `L05`, `V01`, `V02`: STA-11 `l` and `m`).

A throwaway prototype of 16.1 to 16.3 (scratch only) reproduces the measured reach `column left − curve extremum`:

| Block | Official | Model | Block | Official | Model |
|---|---:|---:|---|---:|---:|
| STA-11 `g` | 21.099 | 21.099 | STA-11 `a` (hidden note link) | 23.861 | 23.784 |
| STA-11 `h` | 25.490 | 25.490 | STA-11 `f` (hidden, labelled) | 13.741 | 13.713 |
| STA-11 `i` | 12.800 | 12.800 | STA-11 `o` (hidden, start discs) | 27.442 | 27.230 |
| STA-11 `j` | 13.358 | 13.358 | STA-11 `n` (hidden, labelled, start discs) | 11.415 | 12.479 |
| STA-11 `k` | 15.583 | 15.583 | STA-10 `m` | 21.898 | 21.898 |
| STA-11 `l` | 12.752 | 12.812 | `microbiology-workflow` (hidden) | 11.371 | 12.479 |
| STA-11 `m` | 27.583 | 27.718 | | | |

The open part is the split choice: in `l`, `n` and `microbiology-workflow` the oracle splits at the tail-side corner vertex and the
last joint, the prototype (largest distance from the trial cubic) at the first joint and the head-side corner. The half-pixel
slot conventions of start discs are also inferred (their slot bottom 3.5 below the drawn disc in `l`, `m`).

### 16.4 Verdict, `microbiology-workflow`

With the stored geometry, every rank from 1 to 8 of ours is at the official position + 5.695, and the rank-0 note column at + 5.695
(`s1` 2 px off centre); the right note is 0.433 wider and 0.433 further left, so its drawn right is the official + 5.695 too. The whole
difference is the shift: ours 17.066 (the `s1 -> s2` detour around the misplaced note), official 11.371. With D1's margin
`X = R + max(15 − s, 5)`, the natural width is `X = 1317.054 + s` for any shift `s ≥ 10`, and the T1 window 1328.3 to 1333.3 is
**`s` from 11.25 to 16.25**. N1 plus the detour of 16.1 to 16.3 gives `s = 12.479`, `X = 1329.53`: inside the window. Any
implementation that puts the joints 7.5 outside the column and bulges them by 3.75 to 8.75 passes; ours after N1 without the
labelled joint offset (its joints sit 9 outside) is not guaranteed to.

## 17. O3: the initial order (replaces O1's statement order)

The initial order of every rank comes from one depth-first search:

1. Roots in **creation order** (O1, unchanged).
2. A node's out-edges are followed in **creation order of their targets**, not in statement order. An edge reversed by cycle
   breaking (R-D1) comes after the node's forward out-edges, the edges otherwise keeping that order (A1).
3. An edge to a composite state is followed before a long edge whose sink was created earlier (STA-09 `a`, `c`; this exception
   is observed, not explained). It does not override creation order against a plain sibling (STA-12 `e`, STA-09 `f`).
4. Nodes and the virtual and label nodes of each edge are appended to their ranks as the search reaches them. With no crossing to
   remove that order is final.

| Block | Shape | Official | Ours |
|---|---|---|---|
| CMP-22 `i`, STA-12 `a` | `S → Y`, `S → X`, `S → Z`; created X, Z, Y | X, Z, Y | description X, Z, Y; **state Y, X, Z** |
| STA-12 `b` | the same, created at the links | Y, X, Z | Y, X, Z |
| CMP-22 `e` / `f` | `S → X`, `S → Y` (long), `X → Y`; Y created after / before X | X left / long edge left | long edge left in both |
| CMP-22 `g` | `f` without labels | long edge left | long edge left |
| STA-12 `c` / `d` | `Pb → Q` then `Pb → Zed` (long), Zed created first / Q created first | long edge left / Q left | Q left / long edge left (statement order) |
| CMP-22 `h` | `S → X`, `S → Y` (long), `X → Y`, `R → Y`; created S, Y, R, X | rank of X: X, R (the search reaches X before the root R) | R, X |
| CMP-22 `a`–`d` | antiparallel pairs, either declared first | the kept edge left, the reversed one right | `b`, `c`: reversed left |
| CMP-22 `j` | `f` with `S <--> X` | as `f` | as `f` |

STA-09 `b`, `d`, `e`, `f` (section 9) are consistent with O3 because their creation order equals their statement order.

**Validation, `IHE/ITI.RESTfulATNA/ActorsAndTransactions`** (created SN, ARR, ARRARF, AC, SA; doubled ranks). `SN`'s out-edges by
target creation: `SN → ARR` (ARR is 2nd) before `SN <--> SA` (SA is 5th). The search gives rank 1: `SN → ARR` chain, label of
`SN–SA`; rank 2: label of `SN → ARR` (L1), `SA`, then the roots `ARRARF`, `AC`; rank 3: chain, labels of `SA → ARR`, `ARRARF → ARR`,
`AC → ARR` twice. That is exactly the stored order (x 19.4 / 197.7; 30.7, 212.7, 384.2, 708.7; 19.4, 299.7, 478.7, 677.7, 857.7).

**Validation, `hl7ch/ch-vacd/concept-mappings`** (created SMVC, OSVC, SCTVC, TD, SMIG). R-D1 keeps `SMVC → TD`, `TD → OSVC`,
`SMVC → SCTVC` and reverses the other edge of each pair. `SMVC`'s out-edges by target: `→ SCTVC` (3rd), reversed `SCTVC → SMVC`,
then `→ TD` (4th), reversed `TD → SMVC`; `TD`'s: `→ OSVC`, then the reversed `OSVC → TD`. The search gives rank 1: labels of
`SMVC → SCTVC`, `SCTVC → SMVC`, then the two long edges; rank 2: `SCTVC`, labels of `SMVC → TD`, `TD → SMVC`, then the root `SMIG`;
rank 3: labels of `SCTVC → TD`, `SMIG → TD`; rank 5: labels of `TD → OSVC`, `OSVC → TD`. All four ranks are the stored order
(rank 2: x 151.755, 448.755, 609.755, 781.755). This answers section 12 item 3: the label order inside a rank is the initial order.

**What O3 does not say.** R-D1 (graph-layout 20.1) follows out-edges in statement order to break cycles, and graph-layout 20.2
rejected head order once for cycle breaking on `interoperabilitymodel`. O3 is measured on the initial order only. Every probe here
has the same cycle-breaking result under either order.

## 18. Placement of a sink with several in-edges (partial)

In `ActorsAndTransactions` the sink `ARR` (rank 4) has five in-edges whose last segments come from x 19.4, 299.7 (label left), 476.7
(the straight `ARRARF → ARR`), 677.7 and 857.7. `ARR` is centred on 476.7, the **median**, which is what a network-simplex x
placement with equal weights gives. Ours at `HEAD` happens to align `ARR` with `ARRARF` (3.6 apart); the L1 trial put it at 200
against `ARRARF`'s 333.6, between the medians of a different order.

## 19. L1 in class and description diagrams: why two files lost T2

The trial `800ff27b` placed every label on L1's rank. Scored with the repository's comparator against the stored official output:

| File | `HEAD` | L1 trial | Failing check in the trial |
|---|---|---|---|
| `IHE/ITI.RESTfulATNA/ActorsAndTransactions` | T2 pass | **fail** | "same rank in official, not in ours: `ARRARF -> ARR`" under the inferred left-to-right axis (bias 1.95) |
| `nw-gmsa/nw-gmsa.github.com/orders-model` | T2 pass | **fail** | main direction: our bias 1.34 against the threshold 1.3 (official 0.76; `HEAD` 1.21); canvas 1768 against 1653 at `HEAD`, 1589 official |
| `hl7ch/ch-vacd/concept-mappings` | T2 pass, T1 fail | T2 pass, T1 fail | |

Neither loss is L1's rank. In `ActorsAndTransactions` the stored label of `SN → ARR` **is** on L1's rank (rank 2, beside `SA`), and the
trial put it there. The trial lost because its rank 2 was `[label, ARRARF, AC, SA]` instead of O3's `[label, SA, ARRARF, AC]`, which
moved `ARR` 133 px from `ARRARF`. The comparator reads that file as left to right, so `ARRARF` above `ARR` is a "same rank" pair. With
O3, `ARRARF` keeps the middle slot of `ARR`'s in-edges, and section 18 places `ARR` under it. **Corrected rule: L1 together with O3.**
Expected to keep the pass; not run (no Java in this session).

`orders-model` was already more horizontal than the oracle's at `HEAD` (its arrangement across three nested frames differs; same
family of cause as section 8). L1's label slots widened the ranks by 115 px and crossed the bias threshold. L1 is right there too.
The file stays sensitive to any widening until its frame arrangement is fixed; treat a loss there as the frame arrangement, not L1.

## 20. `sample`: the width is one fitted cubic (exact)

`State1 → [*]` passes the vertices (462.5, 80), (462.5, 99) and (455.5, 509), then ends at the end disc's centre (359.5, 575). Rule S2
with those four points gives the cubic from (462.5, 99) to (455.5, 509): arm `4/9 × 410.060 = 182.249`, tangent at (462.5, 99) the
bisector of (0, 1) and (−7, 410), tangent at (455.5, 509) the bisector of (−7, 410) and (−96, 66). The result is `P1` (460.944, 281.242)
and `P2` (**541.719**, 348.436), the stored control points to 0.001, so `X = 541.719 + 5 = 546.719` (scale.md 10.2), exactly the official
width. The window 543.7 to 547.2 tolerates −2.1 to +0.4 px on the last vertex's x (1.19 px of `X` per px) and roughly ±1.5 px on the end
centre. So `sample` needs (1) O3 and L1 (ours already has the label ranks), (2) an x placement that puts the long edge's virtual nodes at
462.5 (rank 1) and 455.5 (rank 8, the composite's bottom) with the end disc at 359.5, and (3) the S2 fit. Ours places that chain
straight under `State1` at x 433 and its `State2` at 329 (official 360.5).

## 21. Frame ranking (SDHR, R-D1 with clusters): still not derived (D15)

CLS-31 varies one thing at a time around CLS-30 `b` (`x1`, `x2`, `x3` in frame `F`, `p` in frame `G`; hidden `x1 - x2` flat, hidden
`x2 down x3`). Links: A = `x1 -[hidden]down- p`, B = `x2 -up-- p`, C = `x3 --> p`. Positions are the boxes' top y.

| CLS-31 block | `G` | Links | Official y of x1, x2, x3, p | Reading | Ours |
|---|---|---|---|---|---|
| `a` | nested in F | A, B | 47, 267, 351, 146 | A and B kept, the flat `x1 - x2` dropped | same |
| `b` | sibling of F | A, B | 183, 183, 267, 47 | B kept, **A violated** (p above x1) | p at the bottom (246) |
| `c` | sibling | A, B, C | 47, 47, 146, 146 | = CLS-30 `b`: A kept, B and C violated | p at the bottom |
| `d`, `e` | nested | C, B, A / B, A, C | 47, 47, 146, 146 | as `c` | p at 230 |
| `f` | nested | A visible | 47, 47, 146, 146 | as `c` | p at 230 |
| `g` | nested | B as `-up-` (length 1) | 47, 47, 146, 146 | as `c` | p at 230 |
| `h` | sibling | B, C | 47, 47, 131, 246 | C kept, B violated | same |

Facts added: the statement order of the three links, A's visibility and B's length do not matter (`d`–`g`); a sibling frame gives
the same anomaly as a nested one when all three links are present (`c`), but not with B and C only (`h` against CLS-30 `e`: the
nested `p` goes to the top, the sibling `p` to the bottom); with A and B only, the sibling frame keeps B and the nested one keeps A
(`a`, `b`). No reading tried fits all eight: R-D1 with creation-order roots, with `G`'s members as first roots (1381), with O3's
target order, with the frame collapsed to one node whose cross edges keep their lengths, and "edges that close a cycle through a frame
are dropped" (fits CLS-30 `b`, `e` but not `c`, where C is violated although nothing else conflicts once B is dropped).

Remaining questions: (1) in `c`/`d`, why is C (`x3 --> p`) not honoured once B is violated, while A is? (2) Why does nesting decide
between A and B in `a`/`b`? (3) Does the oracle rank a frame as one collapsed node whose cross-edge lengths are adjusted by the members'
ranks inside it, and with which sign? A probe that separates (3): a frame with two members on two internal ranks, linked from outside
to the lower member only, swept over the outside link's length. `fhir-sdhr-resource-model` stays a layout failure.

## 22. Per-file verdicts after round 2

| File | What makes it pass T1 | Status |
|---|---|---|
| `microbiology-workflow` | N1, D2 joints at `ceil(ranksep/2)/2` with a bulge of 3.75 to 8.75 (S2 gives 4.98) | **explained**; prediction `X` 1329.53 in 1328.3–1333.3 |
| `sample` | O3 order, x placement of `State1`'s long edge (462.5, 455.5) and the end disc (359.5), S2 fit | **explained** to the vertex level; needs x placement and S2 |
| `concept-mappings` | L1 (labels on ranks 2 and 5), O3 + A1 order (explained), then an x placement that starts rank 2 at 151.755 (it is placed, not packed: the trial packed it and got 828), and the right margin | order explained; x placement and margin open |
| `fhir-sdhr-resource-model` | frame ranking (section 21) | not derived (D15) |

The D1 margin stays open: `X − R` is 5 in STA-10 `l`, `m` and `microbiology-workflow` and 4 in `concept-mappings` (`R` = `SMIG`'s
drawn right 1042.004). In `concept-mappings` the leftmost curve extremum is 6.032, not 6.000, so the shift there is set by something
other than that curve (the label node of `SMVC → SCTVC`, whose text starts at 18.755, is the candidate). Question: what is at x 6 in
`concept-mappings`, and is the margin `15 − s` measured from it?

## 23. Probe index, round 2

STA-11: `a`–`e` (N1), `f`, `n`, `o` (hidden detours, labelled and not), `g`–`k` (D2 joints and S2 on visible detours), `l`, `m` (corridor
corners). STA-12: `a`–`e` (O3 in state diagrams). CMP-22: `a`–`d` (A1), `e`–`j` (O3). CLS-31: `a`–`h` (section 21). Scratch only: `c1`–`c11`,
`n01`–`n09` (N1), `f01`–`f10`, `L01`–`L06`, `V01`–`V03` (D2), `k0`–`k6` and `m00`–`m06` (bisection of `microbiology-workflow`), `o01`–`o21` (O3),
`r01`–`r09` (section 21).

## 24. Implementation and validation

[Decision 1389](../decisions/1389-width-fit-rules-implementation-2.md) records the implementation
and corpus results. Sections 14–23 describe the observations before implementation.

- N1 gathers notes from the existing flat ordering unit. D2 routes first-rank detours in
  left-to-right state graphs. It measures hidden note links as well as visible and hidden transitions.
  The fitter checks the piecewise corridor and splits a cubic at a polyline vertex when its arms
  cannot be shortened enough. The five visible joint probes (STA-11/g–k) match the stored canvas
  sizes and the joint offsets. The wide-tail and start-disc probes still differ in the endpoint
  slots and some split positions.
- `microbiology-workflow` fits a natural width of about 1329.2. All T1 text matches by D2.
  STA-10/k and STA-11 show that the attached notes take their numbers after the transitions and a
  link note consumes no entity number. With those markers, the corpus file passes T1 and T2.
- The broad O3 and shared L1 trials were withdrawn. With both rules, the ATNA rank is ordered as
  observed but the audit repository sink still fails T2. Its middle incoming dummy is at x 300.8,
  left of its source at x 498.6, and the sink is at x 208.2. Determine how to align the incoming
  lane with its source while making room for the two following label slots.
- The general S2 trial brought `sample` from a fit width of about 492.7 to 530.6 against 546.7
  official. It dropped the T3 tier on two class maps and was withdrawn. For `sample`, measure which
  neighbouring slot fixes the long edge at x 462.5 near the top and x 455.5 at the bottom of the
  composite, and which incoming lanes place the end disc at x 359.5. For `concept-mappings`, measure
  which upstream lanes shift the rank with SCTVC and both midpoint labels away from x 6, and which
  left extent yields the 4-unit right margin. Frame ranking remains open in section 21.
