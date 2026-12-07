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
   layouts whose widths differ by 1 % give sizes that differ by 1 %. T1 can account for one common scale ratio
   when it compares font sizes and dash lengths (section 7).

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
was derived (decision 1356, stalled cause 1). **Superseded by section 10** (round 3B, decision 1362): the rule is derived there
(`X` is a maximum of node, cluster, label and path terms, and a node counts with its width rounded to a whole number).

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
extra 5 is in the **width only**. The height has the usual 1.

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
extra width matters to the fitted-root check in section 7 and when an implementation takes `X` from its own written canvas (then `order-statuses` would be 6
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
- These historical windows used the original T1 rule, which compared the size at 0.1 (a 12 px base: +-0.4 % of `f`;
  a 23 px size: +-0.2 %). Each file has several sizes, and the window is the intersection of the ranges that let
  each size round the same way.
- `2023genderharmony`: ours `Y` is 503.0, an integer equal to the written canvas height. If our layout is integral there and the
  oracle's convention (section 3.1: `canvas = floor(Y) + 1`) is applied, `Y` becomes 502, still above the 501.96 bound; it needs the
  layout 1 px lower as well. It is the only one of the seven where the rule's rounding is of the same size as the gap.
- Not explained by `scale`: `gfe_coordination` has also the link-label quote of description.md 15.4; `2023genderharmony` the
  NBSP and `hide "quoted"` of class.md 15.3, 15.6. They are listed in decision 1341.

## 7. For the implementer (what to change, what cannot be changed)

Decision [1356](../decisions/1356-scale-fit-implementation.md) implemented items 1 to 3. Item 4 records the layout
targets under the original comparator. Item 6 describes the current T1 rule.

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
   **Implemented in decision [1364](../decisions/1364-non-graph-rules-implementation.md) (rules 6 and 7).** **Superseded by section 11:** `scale -3` is not a scale statement at all (it is the link `scale - 3`), class and object blocks do reject `scale abc`, and a plain `scale 0` is an error too.

6. **T1 comparison for scaled diagrams.** The original T1 rules still accept font sizes rounded to tenths and
   literal dash sets. A variable fit gets a second comparison when those rules fail. The comparator reads directives
   from the effective preprocessed diagram and excludes note, furniture and multiline text bodies. It pairs visible
   strokes by structural owner, shape kind, fill, stroke paint and solid or dashed role. Within each role, dash
   patterns must agree under the same scale as the paired widths. The stroke measurements constrain a single ratio
   for font sizes and dash lengths within SVG rounding (0.0005 on each side). The ratio stays between
   `1 / 1.18` and `1.18`, covering the largest archived Windows built-in fit differences (a factor of about 1.171).
   Fit diagrams with no comparable strokes use ratio 1. Colours, words, styles, links and objects still use exact checks.

   A nonunit ratio also requires compatible fitted roots. After removing DPI, the binding side lands between the
   target and that target plus one natural canvas unit multiplied by the factor (§4). In a box fit, each drawing
   may bind on a different axis, and both sides must respect their limits. A measurable source-defined link width
   narrows the absolute factor. Otherwise the factor is bounded by the scale cap and the rounding implied by the
   SVG root. The check uses the floored interval for a viewBox-only dimension. An unreduced `max` can pair with a
   reduced drawing at factor 1 on the unreduced side. State widths account for the extra canvas at a vertical
   composite-border crossing (§3.3). In our drawing, a rightmost transition label can also set the fitted width
   at its right edge plus 7 while the canvas reserves the regular right margin of 16 (§10 and §12). That case
   requires the measured label edge to account for both the target and the written root.

   The rule is cause-agnostic. If our output scales all fonts, strokes and dashes by the same supported ratio and
   the fitted root still lands on target, T1 cannot distinguish it from a change to the natural canvas. For example,
   a label at 12 becoming 13 and its declared stroke of 2 becoming 2.167 can pass even when their coordinates and
   the canvas are identical. T2 compares geometry and T3 compares the rendered appearance. The TEHIK-EE `sample`
   gains T1 because our state layout changes the natural width, and it remains in the layout and T3 review.

   Corpus comparisons explicitly pass the source path for T1 and T2. This gives copied Windows fixtures the same
   source hints as symlinked fixtures on macOS and Linux. Windows T2 outcomes can change when a source hint was
   previously missing, for example when a declared left-to-right direction determines the rank axis.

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

## 10. The natural size `X`: the rule (round 3B, decision [1362](../decisions/1362-spec-round-3b.md))

Measured 2026-12-04 on the pinned oracle. Probes `testdata/features/common/COM-13-natural-width` (33 blocks, stored output; `X` itself is
measured as in section 3.1, `N x canvas / scaled width`, and checked here from the stored natural canvas, `floor(X) + 1`), plus the
older COM-09 probes and the stored corpus output. Statuses: **pinned** (every probe and every checked corpus image agrees), **partial**
(most do, the exceptions are named), **not derived**.

### 10.1 Rule X1 (pinned): a node counts with its width rounded to a whole number

The layout works with whole-number node boxes: a node `i` of drawn width `w_i` and height `h_i` occupies a slot of `W_i = round(w_i)` by
`H_i = round(h_i)` (nearest integer; `.5` never occurred). Consequences, all measured:

- **Single node.** The node is drawn at `x = 6`, `y = 12` (the first one; furniture and clusters move this). Then
  `X = 6 + W + 15 = W + 21` and `Y = 12 + H + 15`. Sweep (`node-N`, class named `W` x N): `w` 55.953, 67.93, 91.883, 127.813, 175.719, 271.531,
  391.297 give `X` 77, 89, 113, 149, 197, 293, **412** (`round(391.297) = 391`, not 392: this is what separates `round` from `ceil`);
  `Y` with a member row, `h` 64.488, 80.977, 97.465 give 91, 108, 124 (`H` 64, 81, 97).
- **Two nodes in one rank.** The distance between the centres of two neighbours is a whole number:
  `d = ceil((W1 + W2) / 2 + nodesep)` (nodesep 18 by default). The node is drawn **left-aligned in its slot** (`x = slot left`, not centred on its
  real width): second box at `x = 6 + W1 + 18` when `W1 + W2` is even and `6 + W1 + 18.5` when it is odd. Twelve pairs (`pair-N`): `W1, W2` =
  44/56 gives the second box at 68; 56/68 at 80; 68/48 at 92; 48/48 at 72; 48/92 at 72; **92/49 at 116.5**; 49/56 at 73.5; 56/72 at 80; 72/77 at 96.5;
  77/86 at 101.5; 86/83 at 110.5. `X = x2 + W2 + 15`: 139, 163, 155, 135, 179, 180.5, 144.5, 167, 188.5, 202.5, 208.5. The whole numbers and half numbers of
  the natural widths in section 3.1 (119, 78, 100, 150.5) are this.
- **Different ranks.** A chain `A -> B` aligns the slot **centres** (integer differences): `state-natural` A `w` 98.374 (`W` 98) at `x = 6`, B `w` 50 at
  `x = 6 + 49 - 25 = 30` (the official 30; a centring on the real width would give 30.187). The drawn box of B is left-aligned in its slot, so a real
  centre differs from the slot centre by up to 0.5 (`2023genderharmony`: ours is 0.5 higher on the nodes whose `h` has a fraction, `y 159.555` against the
  official `160.055`: the oracle draws the box at the top of its slot).
- Verified against the stored corpus: of 199 class images with rectangles only, no furniture, no `scale` or `dpi`, a bound built from the rounded
  nodes alone gives the written canvas (`floor(bound) + 1`) in 171 where nodes decide; **no image fits an alternative** (`ceil` 74, `floor` 97, the real width 115
  of the same 171). Description: 67 of 87 images with `rectangle`/`component` entities (the misses are in 10.3).

### 10.2 Rule X2 (pinned for the terms below, partial for their interplay): `X` is a maximum of terms

`X = max( nodes + 15, clusters, labels + 7, path control points + 5, notes + 15, furniture )` taken on the same coordinates the SVG is written in
(`x` for the width, `y` for the height). The canvas is `floor(X) + 1`. Terms:

| Term | Value | Evidence |
|---|---|---|
| node (and note) box | `left + round(w) + 15` | 33 of 33 probe blocks; 184 of 199 class images (92 %, the rest in 10.3) |
| link label | **text left + `textLength` + 7** (not rounded) | `label-*`: 133.049, 222.088, 301.097 exactly; a label wider than the node sets `X`, a fraction survives |
| path (the whole `C` control polygon, not the curve) | **largest control point `x` + 5** | corpus `sample` (state): `X` 546.719 = 541.719 + 5 exactly; IDEA4RC: a control point 1321.791 gives 1326.79, canvas 1327 |
| package / folder cluster (class, description) | `cluster right + 7` | `pkg-single`: cluster 14..146, `X` 153, canvas 154; corpus `profile-layers` 339 + 7 = 346 |
| state composite | `right + 15` (a node-like box, left at 6) **unless a link crosses its border vertically**, then `right + 7`, the box is drawn 8 further in (x 14) and the canvas is `X + 6` (3.3) | `st-inner-link` 174 + 15 = 189; `st-cross-in` 96 + 7 = 103; `order-statuses` 356 + 7 = 363 |
| legacy activity partition | `right + 19` | `flow`: 704.422 + 19 = 723.422 (one file, not generalised) |
| title, header, legend, caption | their width plus the margins of section 3.1 | unchanged (title wider than the body sets `X`) |

`Y` follows the same shape with `bottom + 15` for nodes (`Y = 12 + round(h) + 15`; a title or header adds its height to the node `y` first,
`title-above`: `y = 49.488`, `Y = 49.488 + 48 + 15 = 112.488`, so a furniture offset is not rounded). Notes (`note right`, `note bottom`) follow the node term
with their own box: `note-right`: 247.445.

Corpus check of the maximum: 179 of 190 class images without clusters or notes are explained by nodes and labels alone; with cluster and path terms 184 of 199. Where
the term of **ours** differs from the oracle's, this is what an implementation has to change (section 10.4): ours takes **8** beyond an edge control point where
the oracle takes 5, adds a margin of 16.4 below a note where the oracle's note slot ends 15.4 above `Y`, and uses real node widths.

### 10.3 What is not derived

- **Description nodes with a long link label or `[[url text]]`** (`concept-mappings`: the widest node, `x` 781.755, `w` 260.249, gives 1056.755 by X1 but the
  oracle's `X` is 1046.004, 4 beyond its right edge): the node term is not universal for description rectangles that carry a creole link. 20 of 87
  description images miss by 7 to 12 (`document-overview`, `link-overview`, `immunization-*-elements` with a note or a rank of ports).
- **Where a note decides `Y`** (`2023genderharmony`): `Y = 501.555`, the note's drawn bottom is 486.107, the node bound is 378: 15.448 below the drawn bottom.
  The note's slot is not its drawn box (drawn top 403.055, height 83.052, a slot of 83 would end at 486.055 and give 501.055). Half a pixel between two readings; the
  window of 6 admits both (10.5).
- `scale` with `dpi`: `X` is the undpi'd size (3.2); the node rounding is on the undpi'd coordinates (not probed with `dpi`).
- Mindmap, WBS, JSON, YAML: not graph layout, no node rounding observed (section 8 unchanged).

### 10.4 Per-file verdicts (the eight files of section 6 and decision 1356)

"Rule on ours" is X2 applied to **our own natural output** (the build of 2026-12-04, scale statement removed); the window is the one of section 6.

| File | Official `X` and its term | Rule on ours | Window | Verdict |
|---|---|---|---|---|
| `flow` | 723.421 = partition right 704.422 + 19 | ours canvas 700 (24 narrower: activity layout) | 719.0 to 725.4 | **no**: activity layout width, rule irrelevant |
| `sample` | 546.719 = path control point 541.719 + 5 | 518 (node 424, label 508.5, path 497.5) | 543.7 to 547.2 | **no**: rank order (State1, State2 right of the composite), layout |
| `order-statuses` | 363.000 = cluster 356 + 7 (vertical crossing, canvas 369) | cluster 481, 488 | 362.9 to 364.4 | **no**: arrangement, 126 px |
| `microbiology-workflow` | 1328.425 = right note outline 1323.425 + 5 (§13) | 1336.1 (rightmost corner 1331.055 + 5; written canvas 1348 because ours adds about 17) | 1328.3 to 1333.3 | **no**, 2.8 px over: the corner is 7.6 px further right in ours (layout); the 5 instead of ours 17 is worth 12 px and is necessary |
| `concept-mappings` | 1046.004 | 730, unscaled | 1045.2 to 1051.6 | **no**: link-label nodes far narrower in ours (layout); the oracle's own node term is not derived for this file (10.3) |
| `2023genderharmony` | `Y` 501.555 = note bottom 486.107 + 15.448 | ours `Y` 502.5 (note bottom 486.107 + 16.39) | 500.6 to 502.0 (501.96 from the title) | **plausible yes**: a 15 margin below the note's slot gives 501.1, inside the window; arithmetic on the official layout, not run |
| `gfe_coordination` | 1131.000 = node 1115.637 -> 1116 + 15 | 1135.6 (a control point at 1130.641 + 5; nodes 1132) | 1124.4 to 1132.9 | **no**, 2.7 px over: ours routes a curve out to x 1130.6 where the oracle's edges stay below 976 (routing); with margin 5 instead of 8 it is 1135.6. Routing fixed in §13 |
| `fhir-sdhr-resource-model` | about 1239 (`max 340`, `dpi 300`) | about 1279 | derived 1239 | **no**: the arrangement differs |

**Ranked by files gained: X1 + X2 on their own gain 0 of the 8 and at most 1 (`2023genderharmony`).** They remove sub-pixel noise (ours is 0 to 1 px wide on every
node-only diagram) and the 8-versus-5 path margin, which together are worth 1 to 12 px; none of the other seven are within a few pixels of the window by layout.
Say it plainly (D15): the other seven need their layout fixed first (`sample`, `order-statuses`, `concept-mappings`, `fhir-sdhr`, `flow`), or a routing
change (`gfe_coordination`, `microbiology-workflow`: 2.7 and 2.8 px, both a path point further out in ours).

## 11. Statement forms: `scale abc`, `scale 0`, `scale -3`, and the `left to right` state canvas (round 3B)

Probes `COM-14-scale-statement-errors` (49 blocks: seven families times seven statements) and `COM-13-natural-width` (`st-*` kept in COM-09).

| Statement (own line, first statement of the block) | class, object, component, sequence | state, activity (new), mindmap |
|---|---|---|
| `scale abc`, bare `scale`, `scale 2 x` | **error at the statement line**, "Syntax Error?" | the same |
| `scale 0` | **error at the statement line** (oracle `Scale cannot be zero`, ours `Use a nonzero scale factor`) | the same |
| `scale 0 width`, `scale 1 width` | accepted (section 2) | the same |
| `scale -3` | **accepted, and drawn as a link**: `scale -3` is the link `scale - 3`, an element `scale` and an element `3` joined by a flat link (a class diagram with classes `scale`, `3`, `A`, `B` in a class block; a description element each in a component block; a **sequence block becomes a class diagram**) | **error at the line after** the statement: the first line makes the block a class diagram, the next `state`, `start` or `* x` line is rejected ("Use 'allowmixing'..." for `state`, "Syntax Error?" for the others, class assumed) |

So the line after the statement in decision 1356 is not a special rule: `scale -3` is simply not a scale statement. The same is true of any line `word -number`
(`word - number`). Our parsers: class and object blocks must reject `scale abc` and `scale 0` at the statement line (today dropped); `scale -3` must create the two elements
(or, as the first statement of a state, activity or mindmap block, fail on the next line).

**`left to right direction` and the state canvas.** The 5 of 3.3 depends on the **drawn** direction of the crossing link, not on the keyword. `COM-09` and the
new probes (all state, `S { a }`, `x` outside): top to bottom `x --> a`: canvas 109 = `X + 6` (103); `left to right direction` with `x --> a`, `a --> x`, `[*] --> a`,
`x -d-> a`, a chain `x --> a --> y`: canvas = `X + 1` (the link is horizontal: no extra); `left to right direction` with `x -r-> a`: canvas 109 x 203, `X + 6` (in left to
right mode the hint `-r->` turns the link vertical, `-d->` horizontal). Rule: the extra 5 appears when the link crossing the composite border is **vertical in the
drawing**. Inner links (`a --> b` inside) and a link to the composite itself never have it. Pinned on ten blocks (probe `lr-*` and `tb-*` of the session, kept in
COM-09 as `st-cross-*`).

## 12. Implementation notes (decision [1364](../decisions/1364-non-graph-rules-implementation.md))

- **Rule X2 (section 10) in ours.** `LayeredLayoutEngine` reports a natural size (`LayoutResult.exactWidth/exactHeight`, used only by the scale fit and the written
  canvas of a graph body) built from the terms of 10.2: node `x + round(w) + 15` (so also a note box in a class or description diagram), cluster `right + 7`, link label
  `right + 7`, path every control point `+ 5` (ours took the anchors only, `+ 16`); `Y` keeps `+ 16` below a label or a path. The ours canvas (`lr.width`, `lr.height`) keeps its
  own margins. The natural height adds the **unrounded** header / title offset to the body before the canvas is rounded (`FurnitureComposer`): `2023genderharmony` is
  header 24.555 + 477 = 501.555, not 502. Gain: `2023genderharmony` passes T1 (the only expected gain); the other seven are unchanged (layout and routing causes of 10.4).
  Half of rule X1 only: node **positions** are not on the whole-number grid of 10.1 (`d = ceil((W1 + W2) / 2 + nodesep)`), so a two-node natural width is within one
  unit of the oracle's, and component nodes (`[Hello]`, slot `79` where ours measures `78.2`) round one below; on COM-09 and COM-10 the summed relative size error
  against the oracle fell from 1.62 to 1.49 over 127 images, 29 improved, 30 worse by under 1.5 %.
- **State canvas by drawn direction (section 11).** `StateScene.crossesBorderVertically`: the extra 5 appears when a transition across a composite's border is drawn vertically
  (no side hint when top to bottom, a side hint when `left to right`). No stored probe has a left-to-right state (the `lr-*` blocks of the spec session are not in
  `COM-09`), so the left-to-right half is derived from the table above, not tested; no corpus file changes.
- **Statement errors (section 11).** `CommonCommandParser.scaleProblem` / `isScaleLink`; class, object, description, state, activity and sequence parsers; `scale -3` as the first statement
  is the link `scale - 3` (a sequence block then renders as a class diagram; a state, activity or mindmap block fails one statement later). `COM-14-scale-statement-errors` matches
  the oracle in 47 of 49 blocks; `mind-zero-width` / `mind-one-width` draw an **activity** diagram of the bullet lines `* a` / `** b` that no spec describes.

- **Family dispatch (decision [1367](../decisions/1367-review-fixes-core.md)).** Only a first line whose minus sign is followed by a name (`scale -3`, `scale - 3`, the probed forms)
  turns a block into a class or description diagram before the family parsers run. `scale -> Bob`, `scale --> Bob`, `scale -[#red]> Bob` are left to the family parsers: a
  message in a sequence block, an arrow from `scale` in a class block, as before. Not probed: spec request 2 of 1367.

## 13. Width set by a repaired route (decision [1379](../decisions/1379-width-fit-layout-fixes.md))

The full control polygon remains a width term (+5, §10.2). In the stored `gfe_coordination` SVG
the rightmost node's rounded slot, plus 15, sets the width of 1131. Our previous detours to
`uscorepractitionerrole` reached x 1150.5 in their controls and made the width about 1155.5.
The router now tries an alternate obstacle-clear path when a repaired route would grow the
width already reserved by the node and cluster boxes. The same control-point rule then gives
a width of 1132 from the rightmost node. The scale factor still uses the largest extent.

For `microbiology-workflow`, the polygon at x 1323.4 belongs to the note to the right of
`orgProps1` (source line 74). The ordinary state note probes predict a greater margin than
the observed 5 and do not explain the placement of that last rank. For `concept-mappings`
the measured text widths already agree. Link label placements differ and the drawn rightmost
rectangle ends about 4 px inside the fit extent. Decision 1379 records the remaining probes.

## 14. Width-fit rank and route updates (decision 1384)

[Width-fit.md](width-fit.md) measures the named rank and extent rules. The ranked composite row
in `order-statuses` now fits within its nested body's width, and its T1 comparison passes.
A left detour contributes its true extremum to the left extent. In the measured note case, a
shift of `s` leaves `max(15 − s, 5)` to the right of the rightmost drawn extent.
[Decision 1384](../decisions/1384-width-fit-rules-implementation.md) records the remaining fit widths.

## 15. First-rank state detours (decision 1389)

For a flat edge spanning the first rank in a left-to-right state graph, the detour's joints lie
outside the column by half the rank gap, or half the rounded half-gap when the graph has labels.
A hidden top-note attachment can also set the left extent. The detour fit and the state-note margin
give a natural width of about 1329.2 in `microbiology-workflow` against about 1328.4 in the stored
output. All text passes the existing T1 comparison. The file's remaining T1 differences were the
generated note names, which now follow the observed numbering
([decision 1389](../decisions/1389-width-fit-rules-implementation-2.md)).
