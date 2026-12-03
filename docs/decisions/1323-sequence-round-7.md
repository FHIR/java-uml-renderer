# 1323 Sequence round 7: build

Date: 2026-12-03. Status: accepted (plan §8 M5, WP-5.4; D15). Builds the spec of
[decision 1322](1322-teoz-spec.md) (`docs/spec/sequence.md` section 17, with the corrections of 17.13).

## What was built

In the ranked order of 17.11: nested boxes and box padding (including `note over` that widens a box and a self message
inside one), the legend in a sequence (`top`, `right`, either option order), multi-line group titles and secondary labels,
the created head offset and its lifeline end, `destroy` rows, parallel `&` rows and notes, anchor arrows (self message,
lifeline end, canvas), tab stops and the common-indent rule of multi-line furniture blocks, and the error for a lifecycle
command after a `...` delay. `!pragma teoz true` stays a no-op.

## Results

- Sequence feature cases: 56 files, T0 52, T1 52 (the other four are oracle probes drawn as other diagram kinds, decision
  0090), T2 43. All 16 round 7 case folders have an approved `ours/` snapshot; the suite floors move to 52 / 52 / 43.
- Corpus (sequence): T2 680 to 690 of 761 (the table pass of decision 1318 had moved it from 679 to 680 first); no file drops a tier. Merged scorecard: T0 1676, T1 1604, T2 1419 to 1429 of
  1681. The baseline moves forward by that amount.

## Decisions

1. The trailing-tab rule of round 3 is replaced: a trailing tab reaches the next stop (SEQ-07 c).
2. Tab stops are fixed distances (32.906 plain, 36.914 bold) from the start of the line. This is in the shared text
   layer, so every family follows it; no other family's snapshot or corpus file changed.
3. `legend right` and `legend top` are honoured in sequences only (the metrics switch in `FurnitureMetrics`).

## Open (stalled under the two-attempt rule, D15)

- SEQ-19 f and g (`skinparam defaultFontSize 18` with group labels): the label offset is not linear in the font size.
- Corpus boxes widened by a wide `note over` or a right note (box right = note right + 9, left clamp 16), actor first or
  last in a box (widths off by 4 to 8), and `!theme` plus padding combinations.
- SEQ-25 `i-four-dots-error`, `k-delay-only`, SEQ-31 g, SEQ-35 l, SEQ-36 o, SEQ-38 i: not part of round 7 and unchanged.
