# 0040: Sequence geometry fits, burn-down round 2 (lane C)

Status: accepted. Builds on 0015, 0016, 0020, 0030. Evidence: stored official SVGs in
`testdata/corpus/official` compared through the T2 diff JSON; features SEQ-08, SEQ-12, SEQ-27.

## Result

Corpus sequence (761 files): T1 633 to 633, T2 344 to 427. No oracle runs; every formula was
fitted from stored official output.

## Fitted rules

- **Reversed self messages** (`A <- A`): loop out to `x - 42`, back to `x - 2`, label right edge
  at `x - 7`; lifeline at least `max(50, labelWidth + 14)` from its left neighbour or the margin.
- **Activation geometry**: a source bar opened at the message row shifts the label and the next
  gap by 5; target bars add `5 * level` to the label constraint (`labelWidth + 24 + 5*level`);
  `activate` on a participant not on the last message row starts at cursor + 8; a self message
  followed by a deactivate lowers the return level.
- **Frames**: the left edge takes the extra 5 only when a bar was opened inside the frame.
- **Heads**: trailing blank lines in a multi-line head add one line height each.
- **Boxes**: width `max(span + 8, titleW + 14 + 10n)`, centred on the heads; first head `4 + extra/2`
  from the edge; no title leaves 5; bottom = lifeline end + 7; self messages widen the box to
  `max(loopOut + 20, labelEnd + 11)`; canvas adds 6.1 past the box.
- **skinparam Padding N**: heads `2N` taller, message rows `2N` (label `+N`, numbered `+3N`),
  non-empty group branches `2N`, delays `2N`.
- **Furniture**: a top legend sits 17 below the title band, body 8 under it; with a footbox,
  database and actor tails count 25 shorter than drawn, so caption/footer sit 25 higher.
- **Banner** spans `max(width, maxX - 10)`.

## Rejected (caused T2 regressions)

Frame depth +25 for wide self labels in `alt`; left-to-right source bar +5 as a general rule.

## Remaining causes (not fitted)

About 46 files have exact canvases but position-only diffs: +18 gaps for Cyrillic self labels
inside frames (forms-vol*), notes over two participants with multi-line heads, +5/-5/+-4 gaps
(Request_with_Comserver, chemotherapyOrderAdminMMA, 3_02_* files), title width +1, FurnitureComposer
ignoring defaultFontSize, the 920px Extractor to Evaluator gap in data-element-submission, and
the dpi-300 smart-anc files (scale lane).
