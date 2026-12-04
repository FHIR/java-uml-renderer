# 1356 Scale fit: registration of the spec-round probes, the cap, the unrounded size, the state canvas, invalid statements

Date: 2026-12-04. Implementation session (no oracle run; stored official output only). Follows [1350](1350-scale-width-spec.md) (spec: [scale.md](../spec/scale.md)),
[1351](1351-activity-sequence-spec.md) and [1352](1352-graph-t2-spec.md) (the probes registered here), [1348](1348-owner-answers-after-m5.md) section 7,
[1353](1353-comparator-t0-exceptions.md), [1355](1355-material-implementation.md). Corpus baseline: **unchanged** (no file gained or lost, `--approve` rewrote identical bytes).

## A. The tree is green with the spec-round probes registered

- The probe directories of this round were committed without `ours/` snapshots. `ActivitySuiteTest` and `SequenceSuiteTest` read their own folders and need a snapshot per case, so
  `ACT-04-switch-in-if-gap`, `ACT-08-split-lanes-in-branches` and `SEQ-08-self-message-lane-gap`, `SEQ-12-nested-activation-lane`, `SEQ-19-frame-nested-empty`,
  `SEQ-19-note-over-actor-head`, `SEQ-21-note-left-of-message`, `SEQ-27-box-nested-outside-gap` got theirs (approved from current output; no existing snapshot changed; the activity
  and sequence floors held, `ACT-03-*`, `SEQ-09` already had theirs).
- `testdata/features/common` had **no suite** of its own: only `CommonCasesTest` (core module, paper cases with `expected.properties`) read it, and it failed on the first directory without one.
  The directories without `expected.properties` (COM-09, COM-10, LAY-32 to LAY-35, CMP-09-port-label-side-lr, CMP-20) are oracle probes: `CommonCasesTest` now skips them, and the new
  `CommonProbesSuiteTest` (conformance module) renders the whole folder, compares it with the stored official output, requires the `ours/` snapshots and holds floors. This is the
  convention of the family suites; the probes stay in `common/` (1352) until the engine matches, then move with their snapshots. `ours/` was also added for COM-01 to COM-08 (they have stored output).
- Floors (16 case files, a file passes a tier when all its images do): at registration **13 / 9 / 10** (T0 / T1 / T2), after B **15 / 11 / 13**. Known gaps, held by the floors, not passes:
  T0 `CMP-09-port-label-side-lr` (ours refuses ports the oracle draws: 1352 cause); T1 `CMP-20-anonymous-group-names`, `COM-06`, `COM-08`, `COM-09`; T2 `COM-03`, `LAY-35-cluster-rank-grid`.
  `LAY-32`, `LAY-33`, `LAY-34` (366 blocks of node-order permutations) already pass every tier.

## B. What was implemented

1. **Cap 4 for every form** (`ScaleSpec.factor`): `scale 5`, `scale 8/2`, a plain factor after the dpi, all equal the oracle (COM-09 `*-plain-5`, `-ratio-8-2`, `-dpi-plain-5`); `max` still wins first.
   Unit tests in `CommonCommandParserTest`.
2. **Unrounded natural size for the graph families.** `LayoutResult.exactWidth/exactHeight` (the extent before `ceil`) now feed `Body.naturalWidth/Height` in the class, description, state and
   legacy activity scenes; the written canvas is unchanged (`ceil`). `scale N width` therefore divides by the extent, not by the canvas (`class-w100` 100 / 78.705 = 1.2705 where
   it was 100 / 79; the oracle has 100 / 78). Activity, sequence, tree and data bodies already passed an unrounded size.
3. **State canvas +5.** `StateScene.crossesBorderVertically`: a transition between a state inside a composite and one outside it (neither end the composite, no side hint, not hidden),
   top to bottom: the canvas is 5 wider, `X` unchanged (scale.md 3.3). Evidence beyond COM-09 (whose `st-cross-*` canvases now equal the oracle's width): the three older state probes
   `STA-01` q-dotted-leaf-names (official 141 against ours 136), `STA-04` f-edge-crossing (109 against 104) and `STA-05` d-history (189 against 184) are exactly 5 narrower in ours
   and now equal; their `ours/` were re-approved (the only snapshots outside `common/` that moved). The corpus has this shape in `order-statuses`; its T1 stays failing for the
   natural width below. T2 numbers did not move. Not done: `left to right direction`.
4. **Invalid `scale` is a syntax error** (`CommonCommandParser.isScaleStatement`): COM-10's five `err-*` blocks and COM-05 `g-invalid` are errors in the oracle and now in ours (state,
   description, activity, sequence parsers). `100width` was accepted by our regex (`\s*` before `width`); it needs a space now. Class and object parsers still ignore a bad statement
   (no probe; the oracle must be probed before changing them). T0 of COM-05 and COM-10 passes (before: "official error, ours ok").
5. **Checks (item 4 of the brief):** `scale max`, `W*H`/`WxH`, `N height`, last statement wins, and `dpi` after the cap are implemented as spec'd and verified through COM-09/COM-10 on
   activity and sequence (every activity and sequence image of COM-09 passes T1; all the T1 failures are graph-family blocks, below), and on the state, class and component probes for
   the cap and the transform. COM-09: 116 of 116 images pass T2 and 65 of 116 pass T1 (the 51 failing are graph blocks).

## C. Results

Corpus run (`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`): BUILD SUCCESS; without the corpus also green.

| | before | after |
|---|---|---|
| cases | 1699 | 1699 |
| T0 | 1699 | 1699 |
| T1 | 1688 | 1688 |
| T2 | 1571 | 1571 |
| T3 | 1699 | 1699 |
| graph T2 (files that produced an image) | 671 of 758 | 671 of 758 |
| rule-based T2 | 859 of 900 | 859 of 900 (sequence 738/761, activity 25/42, mindmap 91/91, JSON 3/4, YAML 1/1, WBS 1/1) |

Files gained: none. Files lost: none. The work moves the feature probes (COM-09 canvases, COM-10 errors, three state probes), not the corpus tiers.

## The eight `scale N width` files: none can pass by a cheap cause (stall rule D15)

Implied natural width of ours (from the written font sizes) against the window of scale.md 6, after this work:

| File | ours `X` | window | cause (all layout, none scale) |
|---|---|---|---|
| `flow` (activity) | 699.4 | 719.0 to 725.4 | activity layout widths/heights (T2 also fails: canvas height 3.4 %, 23 positions) |
| `sample` (state) | 517.5 | 543.7 to 547.2 | rank order: oracle places `State1`/`State2` right of the composite (x 402 and 360), ours left (x 44 and 347); not a width formula |
| `order-statuses` (state) | 489 | 362.9 to 364.4 | a 126 px / 26 % arrangement difference of the cluster and the rank (1341) |
| `microbiology-workflow` (state) | 1347.1 | 1328.3 to 1333.3 | +1.4 %; T2 also fails |
| `concept-mappings` (description) | 730, unscaled | 1045.2 to 1051.6 | the link-label nodes (URL labels, three-line `\n` labels, antiparallel `TD`/`SMVC` pairs) are far narrower in ours; `max 800` then never scales. A layout difference of the rank, not of `scale` |
| `2023genderharmony` (class) | `Y` 502.5 | up to 501.96 | 0.6 px: ours places some nodes 0.5 higher than the oracle (rect y 50.55 against 51.05 for `Person`) and writes a canvas of 503 against 502; a node-position rounding (scale.md 3.1, stalled cause 1) |
| `gfe_coordination` (description) | 1138.6 | 1124.4 to 1132.9 | +0.7 %; T2 also fails; also the link-label quote of description.md 15.4 |
| `fhir-sdhr-resource-model` (class) | about 1279 | about 1239 (derived: `dpi 300`, `max 340 width`, base font 12) | the whole arrangement differs (every node at another place), +3.2 %, T2 fails |

**Stalled causes (listed, not moved):**

1. *The oracle's `X` is a whole number or a half where our extent is fractional.* Hypothesis tested: `X = round(extent)` (matches the node-only probes `state-natural`, `class-natural`,
   `comp-natural`, `class-two-natural`). Over 182 corpus and probe images whose canvas is within 2 px of the oracle's, `round` matches the canvas in 88, ours (`ceil`) in 53, `floor + 1`
   in 64, because edges, labels and clusters set the extent in the others. No rule is justified; no constant was tuned. Would need an oracle probe set that separates node-box extent from
   edge extent (spec session). It bears on `2023genderharmony`, `gfe_coordination`, `microbiology-workflow` (1 to 20 px).
2. *Rank order and long link labels* (`sample`, `concept-mappings`, `fhir-sdhr-resource-model`, `order-statuses`): the T2 graph burn-down (1352), not scale work.
3. *Activity layout* (`flow`): activity T2 (25/42), 1351.

## Files that cannot pass (legitimate, no exception added; a later session decides)

All eight above, T1 (and for `flow`, `microbiology-workflow`, `gfe_coordination`, `fhir-sdhr-resource-model` also T2). The first four to be considered by the owner for `exceptions.md` if the
layout work does not reach them: `order-statuses` and `concept-mappings` (arrangement), `fhir-sdhr-resource-model` (arrangement). `sample` is a rank-order case (T2 passes, T1 fails
only by the font).

## Open points

- **Owner/spec:** a probe set for the oracle's `X` (node-box width in layout units against edge and label extent) would settle stalled cause 1; a probe of `scale abc`-style statements in class
  and object blocks would allow the same syntax error there; a `left to right direction` state probe for the +5.
- `COM-09` is the first scored baseline for scaled graphs: 51 of its 116 images fail T1 for the layout widths above; they become passes as the natural width converges, not by editing the floor.
- `scale -3`: the oracle reports the line after the statement (class-mixing message), ours the statement line. T0 passes (first error line of the block).
- Documentation: scale.md 3.1 and 7, features.md COM-05.
