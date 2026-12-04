# `scale`: factor, fit to width or height, and what it changes in the output

Status: measured 2026-12-04 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX profile, SVG without
metadata, macOS, Java 21). Spec session of decision [1350](../decisions/1350-scale-width-spec.md). Clean-room: every statement
comes from probes we wrote (`testdata/features/common/COM-09-scale-fit`, `COM-10-scale-forms`, plus the older `COM-05-scale`)
and from the stored corpus output; the public language documentation is used only as a list of statement names.

Related: [defaults.md](defaults.md) section 5 (furniture, `dpi`), [graph-layout.md](graph-layout.md) section 18 (the T1
consequence), [oracle-svg-structure.md](oracle-svg-structure.md), [errors.md](errors.md) section 9 (statement-less blocks).
Older statements about `scale` in activity.md 16, state.md 9a and mindmap.md are consistent with this file and are superseded by it.

## 1. Summary

1. `scale` computes one number, the **factor** `f`, from the statement and the diagram's **natural size** `X` x `Y`.
2. **Every number in the drawing is multiplied by `f`**: coordinates, sizes, radii, `stroke-width`, `font-size`, `textLength`, dash
   arrays, path data. There is no `transform`. `f` is not quantised, not rounded to a step, and not snapped to a size; the only
   rounding is the usual three decimals of each written number.
3. For `scale N width`, `f = N / X`. For `scale N height`, `f = N / Y`. For `scale W*H`, `f = min(W / X, H / Y)`. `max` turns an
   enlargement into 1. `f` is capped at 4 for **every** form. The last `scale` statement wins.
4. `X` is the **unrounded** canvas width (furniture included, `dpi` not included), not the integer canvas written in the file. The
   integer canvas is `floor(X) + 1`. Where the drawing has a link crossing a composite state's border, the written canvas is a further
   5 wider than that (section 3.3).
5. The consequence for text: a font size is `base size x N / X`, so it is a function of the **layout width** of the diagram. Two
   layouts whose widths differ by 1 % give sizes that differ by 1 %. The T1 comparator rounds a size to 0.1, which is the only
   slack there is (section 7).

## 2. The statement

| Form | Factor before the cap | Probe |
|---|---|---|
| `scale N` (a number, `.5`, `0.5`, `3.99`) | `N` | COM-09 `state-plain-*` |
| `scale A/B` | `A / B` (`scale 3/2` = 1.5, `scale 8/2` = 4 after the cap) | `state-ratio-*` |
| `scale N width` | `N / X` | `*-w100`, `*-w200`, `*-w300` |
| `scale N height` | `N / Y` | `*-h150` |
| `scale W*H` (also `WxH`, `W * H`) | `min(W / X, H / Y)` | `*-box-*`, COM-10 `ok-box-*` |
| `scale max N width`, `max N height`, `max W*H` | the same value, then `min(1, f)`: a diagram already smaller than the target is left alone | `*-max-*` |

- Keywords are case-insensitive (`Width`, `MAX`) and accept repeated spaces. `scale 100width` (no space), `scale 100 width x`, `scale 1e2`,
  `scale -3` and `scale abc` are syntax errors for the whole block (COM-10 `err-*`). `scale 0 width` is accepted and means 1 (no
  scaling): a zero or non-positive result leaves the drawing alone. `scale 1 width` is accepted: there is **no lower bound** on `f`
  (`scale 0.001` gives a 0.12 x 0.164 root; viewBox `0 0 0 0`).
- **The last `scale` statement wins**, whatever its form: `scale 100 width` then `scale 150 height` gives the height rule (f 0.92024),
  the reverse order gives the width rule (0.84033), `scale 100*100` then `scale 2` gives 2 (`state-last-wins-*`; corpus
  `2023genderharmony` has width then height and follows the height).
- **The cap is 4 and is not specific to fitting.** `scale 5`, `scale 4.5`, `scale 8/2`, `scale 1000 width` and `scale 600*600` on
  a diagram that would need more all give `f` = 4 exactly (`state-plain-5`, `-plain-4`, `-ratio-8-2`, `-w1000`, `-box-600x600`:
  `f` 3.681 = `min(5.04, 3.681)`, below the cap). `scale 3.99` gives 3.99. The cap comes after `min` and `max`.
  This extends activity.md 16b ("`scale N width` enlarges by at most 4") to every form.
- The empty-diagram canvas (errors.md 9, 10 x 10) is scaled the same way: COM-05 `a-factor` 20 x 20, `b-width` 40 x 40 (cap 4).

## 3. The natural size `X` x `Y`

### 3.1 Definition

`X` is the width the oracle holds **before** it writes the integer canvas, and the canvas is `floor(X) + 1` (so an exactly integral
`X` gives `X + 1`, a fractional one the next integer). `Y` likewise for the height. The factor is `N / X`, not `N / canvas`.

Measured as `X = N x canvas / (width written under scale)`, which is exact to 0.003 because the scaled root width is `f` times the
integer canvas (section 4):

| Block (COM-09) | Natural canvas | `X` | `canvas - X` |
|---|---|---|---|
| `state-natural` (box 98.374 wide plus a second state) | 120 x 164 | 119.000 x 163.000 | 1 |
| `class-natural` | 79 x 160 | 78.000 | 1 |
| `comp-natural` | 101 x 156 | 100.000 | 1 |
| `class-two-natural` | 151 x 76 | 150.500 | 0.5 |
| `seq-natural` | 117 x 131 | 116.19 | 0.81 |
| `seq-three-natural` | 290 x 160 | 289.919 | 0.081 |
| `act-natural` | 136 x 124 | 135.67 | 0.33 |
| `act-long-natural` | 219 x 70 | 218.517 | 0.483 |
| `state-title-natural` (title narrower than the box) | 120 x 201 | 119.000 (unchanged by the title) | 1 |
| `state-title-wide-natural` (title wider than the box) | 358 x 201 | 357.58 | 0.42 |
| `state-legend-natural` | 128 x 215 | 127.32 | 0.68 |

`canvas - X` is in (0, 1] in all of them: **the canvas is `floor(X) + 1`**. In graph families `X` is very often an exact integer
(a box's width and the margins are laid out in whole units by the layout engine), so `canvas - X` is 1; with a link label or a
wide text it is fractional.

**Why ours is not the oracle's `X` (section 7 item 2).** In the node-only probes the oracle's `X` is a whole number or a half
(`state-natural` 119, `class-natural` 78, `comp-natural` 100, `class-two-natural` 150.5) where our layout extent is 120.374, 78.705,
101.163 and 150.513: our node boxes keep their text widths (98.374 for the state), and the oracle's layout seems to place them on
integers. `round(extent)` matches the canvas in all four, but over the 182 corpus and probe images whose canvas is within 2 px of the
oracle's it matches 88 of 182 (`ceil`, which ours writes, 53; `floor + 1`, 64), because edges, labels and clusters also set the extent. No rule
was derived (decision 1356, stalled cause 1).

Furniture (title, header, footer, legend, caption) is part of `X` and `Y`: `state-title-wide-w100` is fitted to the title's
width. A title narrower than the body changes only `Y` (`state-title-w200`: `f` 1.68068 = 200 / 119, the same as without a
title, while the canvas is 201 tall).

### 3.2 `dpi` is outside `X`

`skinparam dpi D` multiplies the drawing by `D / 96` **after** the scale statement is resolved, and `X` is the undpi'd size:
`state-dpi-w200` (`dpi 192`): `f` = 200 / 119 x 2 = 3.361 (root 403.361 = 3.361 x 120), not 200 / 238 x 2. The cap applies to the
scale factor alone: `dpi 192` with `scale 5` or `scale 1000 width` gives 4 x 2 = 8 (960 x 1312). `dpi 192` with `scale max 100 width`
gives 0.84034 x 2 = 1.68067 (root 201.681). (defaults.md 5 already has `dpi` as a multiplier on top of `scale`.)

### 3.3 A composite state with a link through its border: the canvas is 5 wider than `X + 1`

In **state** diagrams, when a link joins a state **inside** a composite state to something **outside** it, entering or leaving
through the top or bottom of the composite (an arrow from `[*]`, from another state, a `-d->` hint), the integer canvas is
`floor(X) + 6` instead of `floor(X) + 1`: the border adds 5 to the written width and the scale does not see them. The
extra 5 is in the **width only**; the height has the usual 1.

| Block (COM-09) | Natural canvas | `X` | `canvas - X` |
|---|---|---|---|
| `st-cross-in` (`x --> a`, `a` inside `S`) | 109 x 195 | 103 | 6 |
| `st-cross-out` (`a --> x`) | 109 x 207 | 103 | 6 |
| `st-cross-start` (`[*] --> a`) | 109 x 169 | 103 | 6 |
| `st-cross-two` (`x -d-> a`, `x -d-> b`) | 177 x 195 | 171 | 6 |
| `st-nested-start` (`[*] --> a`, `e --> [*]`, two levels) | 271 x 265 | 265 | 6 |
| corpus `order-statuses` | 369 x 437 | 363 | 6 |
| `st-cross-side` (`x -r-> a`, a side link) | 170 x 137 | 169 | 1 |
| `st-to-cluster` (`x --> S`, to the composite itself) | 97 x 216 | 96 | 1 |
| `st-inner-link` (`a --> e`, both inside `S`) | 190 x 268 | 189 | 1 |
| `cls-pkg-cross`, `cmp-pkg-cross` (a link into a **package**) | 94 x 191, 102 x 187 | 93, 101 | 1 |

The rule is stated from these probes only; which link geometries trigger it (a side link does not, a vertical one does) was not
derived. Class and component packages do not have it. The effect on a scaled drawing is only the root size (`f` is `N / X`); the
effect on T1 is none; it matters when an implementation takes `X` from its own written canvas (then `order-statuses` would be 6
wide in `X`, 1.7 %, which is eight times the T1 slack).

## 4. What a scaled output looks like

All verified by comparing a natural and a scaled rendering of the same block (state, class, sequence, activity, component, object:
every numeric attribute of every element, 63 to 272 values each; the only values that did not move by `f` were colour digits, the
`stroke-miterlimit` 10 and the arc flags of path data).

- **Root.** `width` = `f` x the **integer natural canvas** `W0`, three decimals; `height` likewise. They are therefore not `N`: for
  `scale 100 width` on `state-natural` the root is 100.84 x 137.815 (`f` 0.84034 x 120 and x 164), and `style="width:100px;height:137px"`
  and `viewBox="0 0 100 137"` carry the **floor** of the root values (not the rounded ones: 201.681 gives 201, 609.917 gives 609,
  1100.476 gives 1100). The written root width is therefore `N + f x (W0 - X)` (`N` plus the 0 to 1 px of rounding, scaled): the
  fitted width itself is `f x X = N`. When `f` is an integer and `X + 1` an integer the root is exact (`comp-w200`: 202 x 312, `f` 2).
- **Inside.** Every coordinate, length, radius, `rx`/`ry`, `stroke-width` (0.5 becomes 0.84 at 1.68), `font-size`, `textLength`, `x`/`y` and
  dash length is `unscaled x f`, written with three decimals. `lengthAdjust="spacing"` is unchanged. A font size is `size x f`
  (14 x 1.680672 = 23.529, written `23.529`); sizes that print with fewer decimals (`23.14` for 23.1405) are the three-decimal
  value with trailing zeros dropped.
- `skinparam svgDimensionStyle false` still removes `width`, `height` and `style` from the root and keeps the (floored) `viewBox`
  (`state-dimension-style-w200`: `viewBox="0 0 201 275"`).
- The layout is **not** redone: the drawing under `scale` is the natural drawing times `f`. The oracle's scaled output of every
  corpus file reproduces from the unscaled run (all seven files of section 6: scaled canvas = `f` x natural canvas to 0.001).

## 5. Worked numbers (probes)

`state-natural` is 120 x 164 with `X` 119, `Y` 163, base font 14:

| Block | `f` | Root | Font |
|---|---|---|---|
| `state-w100` | 100 / 119 = 0.84034 | 100.84 x 137.815 | 11.765 |
| `state-w200` | 1.68067 | 201.681 x 275.63 | 23.529 |
| `state-w119` | 1 | 120 x 164 | 14 |
| `state-w120`, `-w118` | 1.00840, 0.99160 | 121.008 x 165.378, 118.992 x 162.622 | |
| `state-w1000`, `-plain-5`, `-ratio-8-2` | 4 (cap) | 480 x 656 | 56 |
| `state-h150` | 150 / 163 = 0.92024 | 110.429 x 150.92 | 12.883 |
| `state-h163`, `state-max-h163` | 1 | 120 x 164 | 14 |
| `state-box-200x100` | `min(1.681, 0.6135)` = 0.6135 | 73.62 x 100.613 | 8.589 |
| `state-box-600x600` | `min(5.04, 3.681)` = 3.681 | 441.718 x 603.681 | |
| `state-max-w100`, `-max-box-100x300` | 0.84034 | as `w100` | |
| `state-max-w500`, `-max-h163` | 1 (no enlargement) | 120 x 164 | 14 |
| `state-plain-3p99` | 3.99 | 478.8 x 654.36 | |
| `state-ratio-3-2` | 1.5 | 180 x 246 | |

Fitting width on other families (base font 14, activity 12; `X` in brackets): class (78) `w100` 1.28205, `w300` 3.84615; sequence
(116.19) `w100` 0.86068 (root 100.699 x 112.749), `w300` 2.58203; activity (135.67) `w100` 0.73710 (100.246 x 91.401); component
(100) `w100` 1, `w200` 2, `w300` 3; the cap at `w1000` is 4 in all five families.

## 6. The seven corpus files

Every one is "correct except for the natural width": the scaled output of the oracle equals its own natural output times `N / X`
(`scale` removed, rendered with the same settings, `f` x canvas matches the scaled root to 0.001). `X` is the official natural
width (or height, for `2023genderharmony`), the window is the range of `X` for which **every** font size of the file rounds
(to 0.1, the comparator's resolution) to the official one, and "ours" is the natural width our output implies (`N` / our
factor, from the stored output of the last corpus run; it predates this session).

| File (id) | Statement | Official natural canvas | Official `X` | Official `f` | Window for `X` | Ours `X` | Ours against the official | Fonts, base to official |
|---|---|---|---|---|---|---|---|---|
| `flow` (cgm) | `scale 500 width` | 724 x 871 | 723.421 | 0.69116 | 719.0 to 725.4 | 699.4 | -24.1 (-3.3 %) | 11, 12, 13, 14 to 7.603, 8.294, 8.985, 9.676 |
| `sample` (TEHIK-EE) | `scale 600 width` | 547 x 604 | 546.719 | 1.09746 | 543.7 to 547.2 | 518.0 | -28.7 (-5.3 %) | 13, 14 to 14.267, 15.364 |
| `order-statuses` (pharm-mm) | `scale 600 width` | 369 x 437 | 363.000 (canvas - 6, section 3.3) | 1.65289 | 362.9 to 364.4 | 489.0 | +126 (+34.7 %) | 14 to 23.14 |
| `microbiology-workflow` (laboratory) | `scale max 1100 width` | 1329 x 589 | 1328.425 | 0.82805 | 1328.3 to 1333.3 | 1348.0 | +19.6 (+1.5 %) | 12, 14, 16 to 9.937, 11.593, 13.249 |
| `concept-mappings` (ch-vacd) | `scale max 800 width` | 1047 x 457 | 1046.004 | 0.76482 | 1045.2 to 1051.6 | 730 (no scale: `max`, below 800) | -316 (-30 %) | 13, 14 to 9.943, 10.707 |
| `2023genderharmony` (fhir-gender-harmony) | `scale 320 width` then `scale 320 height`: **height** | 1868 x 502 | `Y` 501.555 | 0.63802 | 500.6 to 502.0 (upper bound 501.96 from the 20 px title) | 503.0 | +1.4 (+0.3 %) | 13, 14, 20 to 8.294, 8.932, 12.76 |
| `gfe_coordination` (davinci-pct) | `scale 1024 width` | 1132 x 803 | 1131.000 | 0.90539 | 1124.4 to 1132.9 | 1139.0 | +8.0 (+0.7 %) | 13, 14 to 11.77, 12.676 |

Reading the table:

- The rule in ours (`ScaleSpec.factor`, `FurnitureComposer` 256) is **the same rule**: `f = N / natural`, `max`, cap 4; the sizes
  ours writes are `base x N / ours X`. There is no scale-specific cause for any of the seven. All seven need the layout's natural
  width within the window: **+3.4 % wider** (`flow`), **+5.5 %** (`sample`), **-25.8 %** (`order-statuses`, `X` 363 against 489; ours is 34.7 % wider),
  **-1.5 %** (`microbiology-workflow`), **+43 %** (`concept-mappings`: ours natural 730 against 1046; with `max 800` it only starts
  to scale once ours is above 800, and then `f` = 800 / `X`), **-0.3 %** (`2023genderharmony`, 1 to 2 px), **-0.7 %**
  (`gfe_coordination`).
- The windows are narrow because T1 compares the size at 0.1 (a 12 px base: +-0.4 % of `f`; a 23 px size: +-0.2 %). Each file has
  several sizes and all must round the same way; the window is their intersection.
- `2023genderharmony`: ours `Y` is 503.0, an integer equal to the written canvas height. If our layout is integral there and the
  oracle's convention (section 3.1: `canvas = floor(Y) + 1`) is applied, `Y` becomes 502, still above the 501.96 bound; it needs the
  layout 1 px lower as well. It is the only one of the seven where the rule's rounding is of the same size as the gap.
- Not explained by `scale`: `gfe_coordination` has also the link-label quote of description.md 15.4; `2023genderharmony` the
  NBSP and `hide "quoted"` of class.md 15.3, 15.6. They are listed in decision 1341.

## 7. For the implementer (what to change, what cannot be changed)

Status (decision [1356](../decisions/1356-scale-fit-implementation.md)): items 1 to 3 are implemented; item 4 stands.

1. **Cap the plain factor at 4.** Done: `ScaleSpec.factor` caps every form (`scale 5`, `scale 8/2`, `*-plain-5`, `-ratio-8-2` and the dpi
   combinations of section 3.2 now equal the oracle). No corpus file is affected (the largest plain factor is 0.9 and 2/3 in the corpus).
2. **Use the unrounded natural size.** Done for the graph families: `LayoutResult.exactWidth/exactHeight` (the layout's extent before the
   canvas rounding) is the body's natural size; activity, sequence and the tree families already passed an unrounded size. The
   fix does not reproduce the oracle's `X` itself: our layout extent is a fraction larger than the oracle's whole-unit one (section 3.1 note
   below), so `class-w100` is 100 / 78.705 = 1.2705 (oracle 1.28205), no longer 100 / 79.
3. **`order-statuses`-like state diagrams** (section 3.3): done. A top-to-bottom state diagram with a transition between a state inside a
   composite and one outside it (neither end the composite itself, no `-l-` / `-r-` hint, not hidden) has a canvas 5 wider than
   `floor(X) + 1`, and `X` (so the scale) is unchanged. Three older state probes confirm the 5 independently of COM-09
   (`STA-01` q-dotted-leaf-names, `STA-04` f-edge-crossing, `STA-05` d-history: the official canvas is 5 wider than our old one in each),
   the COM-09 `st-cross-in`, `-out`, `-start`, `-two` natural canvases now equal the oracle's width. Not done: `left to right direction`
   (no probe), and the `st-nested-start` 6 (ours 270, official 271: a 1 px layout difference).
4. **No rule change fixes the seven files.** They need the layout's natural width to land in the window of section 6. The
   quantities in the table are the targets. Nothing else, no quantisation, no minimum size, no second pass, makes the size follow
   anything other than `N / X`. After items 1 to 3 the natural widths of ours are (from the corpus run of decision 1356, `X` of ours
   implied by the written font sizes): `sample` 517.5 (window 543.7 to 547.2), `order-statuses` 489 (362.9 to 364.4), `microbiology-workflow`
   1347.1 (1328.3 to 1333.3), `concept-mappings` 730, unscaled (1045.2 to 1051.6), `2023genderharmony` `Y` 502.5 (up to 501.96),
   `gfe_coordination` 1138.6 (1124.4 to 1132.9), `flow` 699.4 (719.0 to 725.4); `fhir-sdhr-resource-model` (`scale max 340 width` and
   `skinparam dpi 300`, a class diagram: official natural width 1239, ours 1279, 3.2 % too wide).
5. **An invalid statement is an error.** `scale 100 width x`, `scale 100width`, `scale 1e2`, `scale -3` and `scale abc` are syntax errors
   for the whole block (COM-10 err-*, COM-05 g-invalid). Done in the state, description (and so component, use case), activity and sequence
   parsers (`CommonCommandParser.isScaleStatement`; a bare `scale` word and `scale -> Bob` in a sequence diagram keep their old meaning).
   Not done for class and object blocks (the class parser reads the line and drops it; no oracle probe for them). For `scale -3` the
   oracle reports the line after the statement (a class-mixing message at the `state` line, COM-10 err-negative), ours reports the statement
   line itself; T0 compares the first error line only for the block, and COM-10 passes every tier.

## 8. Not measured, not derived

- Which link geometries produce the 5 of section 3.3 (probes: vertical entry and exit do, a side link and a link to the composite
  itself do not). Layout-engine detail.
- Why `X` is an exact integer in so many graph diagrams (the layout engine works in whole units for the node boxes; the probes
  `state-natural`, `class-natural`, `comp-natural`).
- Families not probed with `scale`: mindmap, WBS, JSON, YAML, salt, data (mindmap.md 10 measured `scale 2` only). The five probed
  families and the common commands give the same rule; the corpus has no scaled file in the others except the fixed factors above.
- A page with several `newpage` blocks and `scale`.
- Handwritten and `monochrome` drawings.

## 9. Probe index

`COM-09-scale-fit` (116 blocks): `<family>-natural` and `<family>-<form>` for state, class, seq, act, comp; the fractional extents
`class-two`, `act-long`, `seq-three`; the composite state links `st-cross-*`, `st-to-cluster`, `st-inner-link`, `st-nested-start`,
`cls-pkg-cross`, `cmp-pkg-cross`; furniture and `dpi` (`state-title-*`, `-header-footer-*`, `-legend-*`, `-dpi-*`,
`-dimension-style-w200`). `COM-10-scale-forms` (17 blocks): keyword case, spacing, box separators, zero and tiny values, and the
five error forms (no SVG; the five errors are in its `oracle.json`). `COM-05-scale` (older): the empty diagram.
