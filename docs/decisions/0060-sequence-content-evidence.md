# 0060 - Sequence content corrections from corpus evidence

Status: accepted (WP-1.12 burn-down round 2, lane E)

Content failures of tier T1 that are not about scale, fixed from the stored
official SVGs and comparator diffs. No oracle runs. Details of each rule are in
`docs/spec/sequence.md` (2.1, 2.4, 4.3, 8.1, 11 and 12a).

Changes:

- Blank runs are texts (a lone space without `textLength`, longer runs with
  it); a label or title that ends in a line break keeps its empty last line;
  an empty line inside a label is one space. Colour tags stop at the end of a
  line.
- Participant bodies: lines are stripped, `=Title` is a bold heading four
  larger than the body font, rules span the box in the line colour. `<<x>>` in
  a name shows as guillemets. A database name ignores `ParticipantFontColor`.
- Quoted names resolve by id or alias only; a declaration after first use does
  not change the implicit participant. Qualified names keep letters, digits,
  `_`, space, `.`, `-` and write everything else as `.`.
- Calls and returns: an explicit `--` or `deactivate` pops the call; a return
  repeats an open head of its call; activating the sender of the last message
  opens no call.
- Notes: stereotype styles (`Note<<x>>`) apply; `\n` in a multi-line note block
  (not in table rows) stays text; a `&` note after a `&` message shares its row
  (a `NaN` row used to blank the canvas).
- Drawing: `usecase { ArrowColor }` beats the default arrow colour; same-colour
  neighbouring branch sections are one shape and middle sections are outlined
  rectangles with an eight-digit stroke colour; `control` glyphs use the border
  colour; `..text..` labels draw two short dotted rules; `&` messages share the
  row of the previous message.
- `!theme plain` is a built-in theme layer: white participants and notes,
  black outlines and lifelines of width 1. Its font (Verdana) and head height
  are not reproduced.

Result on 761 corpus sequence files: T1 633 -> 696 (91.4%), T2 344 -> 347.
New unit tests: `SequenceContentTest` (below-arrow labels, left-note spacing,
title quotes and en dash, `~]` links, and the rules above).

Remaining non-scale T1 failures (15): sprites in labels (ELGA patient journey),
a malformed link (`[[url] text]`), table rows with `\n` inside a cell, a leading
blank before `**` (hl7-be dispense), `return` after every bar was deactivated,
activation bar colours with `autoactivate` and a dotted first message,
and five smart-anc files whose styling include sets a scale. 52 further T1
failures contain `scale` (lane D). T2 is geometry and belongs to lanes C and D.
