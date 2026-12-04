# 1338 Sequence note clamp, box notes and vertical rules: spec

Date: 2026-12-03. Status: accepted (plan §8 M5; D15). Spec session after decision 1335; adds `docs/spec/sequence.md`
§19 and 23 probe case folders. Tolerances, comparator and tiers unchanged; no library code.

## Choices

1. **The note clamp is stated on the natural note, not on the note as drawn.** The stored 15 over-heads probes and the
   new grids are all reproduced by one rule: the lanes move until the note at message-free spacing (`W0`) is at its
   centre bound; a message label that widens the span widens the note but does not relax or tighten the bound by
   itself, so the push falls by half a pixel per pixel of widening. A rule on the drawn left edge (decision 1330's
   "34 px clamp") cannot reproduce IUA ITI-71, the cow files and ex2 together; this one does (spec 19.3).
2. **Frame left and right come from item intervals plus a relative clearance to the neighbouring lane** instead of
   absolute clamps for any note that does not start at lane 0 (19.3 item 4). The rule held on all 634 official corpus
   frames, which is the evidence for treating it as the definition rather than a fit.
3. **Boxes are a second reference edge.** A note beside a box member is bounded by the right edge of what lies left of
   the box (head right + 15), not by the canvas margin; a note over the last member widens the box and moves the next
   lane (19.5). This is stated from notes only; dividers, delays and activations in boxes are not probed.
4. **Case ids stay in SEQ-19** (the lane family) with a new slug each. Probe grids that were synthesised from corpus
   files (IUA, smart-anc registration) were not kept: the committed folders are synthetic only, in keeping with
   "corpus files are never committed".
5. **No `ours/` for the new cases.** They record the oracle's numbers; the implementation session approves `ours/`
   with `-Dconformance.approve` once the fixes land. Until then the snapshot assertion of `SequenceSuiteTest` reports
   the new folders (expected, not a regression).

## Not decided

The estimate to 855 and the G4, G5 and G6 files of 19.1 are in the spec, with the stalled items of 19.12.
