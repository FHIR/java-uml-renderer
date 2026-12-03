# 0083: Sequence geometry fits, burn-down round 3 (lane G)

Status: accepted. Builds on 0015, 0016, 0020, 0030, 0040, 0050, 0060. Evidence: stored official SVGs in
`testdata/corpus/official` compared through the T2 diff JSON and a text/object position diff; no oracle runs.

## Result

Corpus sequence (761 files): T1 734 to 735, T2 450 to 538 (gate: T1 >= 99%, T2 >= 90%). No file went from
passing to failing at either tier.

## Fitted rules

- **Gap solver**: a message over several lifelines gives its shortfall to the last gap only; the gaps before it keep
  what their own messages need (botswana dataFlow; the equal spread of 0015 fitted only equal defaults).
- **Self message, bars opened after it**: loop `42 + 5 d`, label `x0 + 7 + 5 d`, next lifeline `x0 + 5 d + 7 + w + 7`
  (`d` = bars opened right after); the bar starts at row + 13; closing it at once does not undo the move; a close after
  a frame ended does not lower the return line.
- **Self message in a frame**: when the frame ends at that participant, frame right = label end + 16 and the next
  lifeline = label end + 25 (+18 over the unframed gap). Solved after the walk, when the frame's last participant is
  known. The frame extent no longer adds 7 past the label.
- **Right-to-left with a sender bar**: the next gap grows by 5 when the sender opens a bar at the message row.
- **Return from a nested bar**: the shaft leaves from the bar of its level (`rx - 6 + 5 (L - 1)`), not level 1.
- **Centred alignment**: the midpoint is taken between bar edges; the lines of a multi-line label are centred
  inside the block.
- **Double heads**: a `<->` style label starts at `lx + 17`.
- **Numbered labels with `skinparam Padding N`**: gap constraint `w + 24 + 4N` (plain labels `2N`).
- **Dividers**: box `wB13 + 14`, plus 4.285 when blanks precede the closing `==`.
- **Participant bodies**: a `----` row is 10 high (was 8); trailing blanks of a body line count for centring;
  the blank-line detector ignores gaps that hold a rule.
- **Labels**: trailing `\t` sequences do not widen the label.

## Rejected or left

- Return arrow of a `->o` call: the arrowhead sits 5.5 further right and a circle is drawn at the bar, and the call's own
  circle is 5 / 0.75 off; one shift alone does not pass (mXDE, two files), so it was not kept.
- Deactivation after a frame: official ends the bar at the frame bottom in pharm-supply usecase-3, but the participant
  mapping is unclear; not fitted.

## Remaining causes (about 223 files)

- `skinparam Padding N` with groups and numbering: group label +2/+2, number offset, tail 4 early (patient-correction).
- Fonts: `defaultFontName Arial` size 14 files (ELGA, `[ja]`/`alt` text positions), Cyrillic widths, title width.
- `ref over` with link text: the frame is wider and shifted (ELGA, 5 files).
- `teoz` layout (nl-generic-functions gfi), `scale`/`dpi` files (lane F), `box` (lane F).
- Groups with bars opened in them: the frame left edge extra 5 (ehi-scenarios, pharm-supply usecase-6) and notes over
  two participants with multi-line heads.
- Group text/else offsets after tall self messages (labOrder, print_new: +18..+270 vertical).
