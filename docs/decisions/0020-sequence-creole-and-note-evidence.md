# 0020 - Creole and note corrections from corpus evidence

Status: accepted (WP-1.12, lane A)

Corrections made from the stored official SVGs and comparator diffs. No
oracle runs.

- A `\t` escape advances 8 spaces of the run's font and is not drawn. Real tab
  characters in note lines count as 8 spaces after common indentation is removed.
- `|_` tree items render as a text prefix, a 2x2 rect and connector lines.
  Unordered list bullets are ellipses (r=2.5).
- Links may span `\n` lines; lines are left aligned inside a centred block.
  `~]` is an escaped bracket.
- Mono and sans runs on one line are bottom aligned; the line is as tall as
  its tallest run.
- Titles drop one pair of wrapping quotes; an en dash becomes `-`.
- Qualified participant names map `@`, `/`, `\` and non-ASCII to `.`.
- A note beside a message pushes the next item down by the note height.
  Left notes keep 30 px from the previous lifeline.
- Frame right edge: note width + 15, plus 7 per bar level for right notes;
  bars widen a frame only when opened inside it. Notes inside a frame start at
  least 21 px inside its left edge.
- With `responseMessageBelowArrow` and a reversed arrow the label hangs below
  the shaft and the cursor advances label height + 2.
- Output is written in source order.

Result on 761 corpus sequence files: T1 519 -> 563, T2 286 -> 325.
Wrapped-label residual: no corpus file uses `maxMessageSize`; left as is.
Open: caption/database canvas height (about 24 px), autonumber text, fill
colours and default font skinparams (lane B), `scale max`, boxes, teoz.
