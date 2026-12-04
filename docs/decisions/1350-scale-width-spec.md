# 1350 `scale N width`: the rule, and why it does not fix the seven files by itself

Date: 2026-12-04. Spec session (oracle run, no library code, no build, baseline untouched). Follows owner answer
[1348](1348-owner-answers-after-m5.md) section 7 ("fix the font sizes that follow the layout width under `scale N width`, 7 files")
and the characterisation in [1339](1339-t1-burn-down.md), [1341](1341-t1-remaining-spec.md) and graph-layout.md 18. Spec:
[scale.md](../spec/scale.md). Probes: `testdata/features/common/COM-09-scale-fit` (116 blocks, stored official output),
`COM-10-scale-forms` (17 blocks, 12 drawn and 5 errors), beside the older `COM-05-scale`.

## What was measured

1. **The rule.** `scale N width`: every number of the drawing is multiplied by `f = N / X`, where `X` is the diagram's **unrounded**
   natural width (the integer canvas is `floor(X) + 1`; furniture is inside `X`, `dpi` is not). `height`: `N / Y`. `W*H`:
   `min(W / X, H / Y)`. `max`: `min(1, f)`. A cap of 4 holds for **all** forms including a plain `scale 5` and `scale 8/2`. The last `scale`
   statement wins. `f` is not quantised; sizes are `base x f` written with three decimals. The root `width`/`height` are `f` times the
   natural integer canvas, `style` and `viewBox` the floor of them. `dpi` multiplies after the cap. All of it on five probed families
   (state, class, sequence, activity, component; object spot-checked for the transform), every numeric attribute compared.
2. **The seven files follow it exactly.** For each, the oracle's scaled output equals its own unscaled output times `N / X`
   (`flow`, `sample`, `order-statuses`, `microbiology-workflow`, `concept-mappings`, `2023genderharmony`, `gfe_coordination`;
   worked numbers in scale.md 6).
3. **Our implementation already has the same rule** (`ScaleSpec.factor`, `FurnitureComposer`): the sizes it writes are `base x N / our X`.
   So no scale rule produces the oracle's size; **what differs is our natural width**, and T1 rounds a size to 0.1, so each file has a
   window for `X` (scale.md 6): `flow` 719.0 to 725.4 (ours 699.4), `sample` 543.7 to 547.2 (518.0), `order-statuses` 362.9 to 364.4 (489.0),
   `microbiology-workflow` 1328.3 to 1333.3 (1348.0), `concept-mappings` 1045.2 to 1051.6 (730, unscaled under `max`),
   `2023genderharmony` height up to 501.96 (503.0), `gfe_coordination` 1124.4 to 1132.9 (1139.0). Distance: +3.4 %, +5.5 %, -25.8 %,
   -1.5 %, +43 %, -0.3 %, -0.7 %.
4. **Two small differences in our rule were found** (neither is in the seven except possibly one): plain `scale F` above 4 is not capped by
   us (oracle `scale 5` = 4); and ours fits against a value up to 1 larger than the oracle's `X` where the natural canvas is integral
   (class `scale 100 width`: 1.26582 against 1.28205). The second matters for `2023genderharmony` only (a 1 to 2 px window).
5. **State diagrams with a vertical link through a composite's border** have a canvas 5 wider than `floor(X) + 1` (the scale does not
   see the 5): `order-statuses` is such a file (`X` 363, canvas 369).

## Consequence for decision 1348 section 7

The seven files cannot be repaired by a scale rule: after items 1 and 2 of scale.md 7 (the cap and the unrounded `X`) at most
`2023genderharmony` moves, and only if its layout is also 1 px lower. For the others the layout natural width has to move by
the amounts above. Options for the owners, in order of cost:

- `2023genderharmony`, `gfe_coordination`, `microbiology-workflow` (1 to 20 px; they also have other causes, 1341 items 10 and 11):
  worth a layout pass with the windows as the target.
- `flow`, `sample` (24 to 29 px, 3 to 5 %): layout work in the activity and state engines.
- `order-statuses` (a 126 px / 26 % difference: the official is far narrower) and `concept-mappings` (ours 730 against 1046, 30 % narrower):
  a different arrangement of the cluster and of the rank, not a refinement; recommendation as in 1341: accepted losses in
  `exceptions.md` unless the layout work reaches them.

Nothing here changes the comparator (no tolerance change).

## Not done / limits

- No Java source, baseline or `ours/` snapshot was changed; the new cases have no `ours/` and are for the implementation session.
- The trigger of the 5 px state canvas is described from probes (scale.md 3.3), not derived.
- Not probed with `scale`: mindmap, WBS, JSON, YAML, salt, data, `newpage`.
- The "ours" numbers come from the stored corpus output of the last run (`org.hl7.fhir.uml.conformance/target`) and a copy of the compiled
  classes for the probe comparison; both predate any change made by sessions running in parallel with this one.
