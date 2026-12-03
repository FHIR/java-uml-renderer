# 0120: Sequence wide notes and large-gap causes, burn-down round 5 (lane K)

Status: accepted. Builds on 0015, 0016, 0040, 0050, 0060, 0070, 0083, 0090, 0100, 0110. Evidence: stored official SVGs
compared through the T2 diff JSON and element-by-element position diffs; no oracle runs.

## Result

Corpus sequence (761 files), measured on the lane L tree (decision 0130) after integration: T1 760 (unchanged), T2 652
to 665. No case dropped a tier against dev or the baseline. Lane K alone went 631 to 643. Snapshots moved closer to the
official image: SEQ-21 r, s; SEQ-22 a, e; SEQ-16 c, j; SEQ-33 c, d, i; SEQ-12 j.

Integration with lane L: `boxPadding` is separate from lane L's `Padding` and both apply (box start `half extra +
2*boxPadding`, lane L having dropped the extra 4); wide notes keep lane L's `asNote` shape and `Padding` text offsets, and
frames use the narrow note position (`noteFrameX`).

## Fitted rules

- **Wide notes**: a note over two participants, or across, is as wide as the outer extent of the two end heads minus 10
  when that exceeds the text width plus 20, centred 0.5 left of the lifeline midpoint. The text stays at the narrow
  position unless `skinparam NoteTextAlignment left`. Frames still use the narrow width.
- **`skinparam boxPadding N`**: the first box starts at 16+N and a box clears its right neighbour by 2N more.
- **Note left that does not fit** moves every lifeline right, not only its own.
- **`create participant X`, `create Name as Alias`** place the head at the message row.
- **Blank note line** next to table rows is a non-breaking space line; only a blank between two table rows is empty.
- **Linked head line** among plain lines is centred; only a block made entirely of links keeps lines at the left edge.
- **Self message** ending a frame skips the next-lifeline clearance when a `note left` follows it.
- **Numbered `..text..` label**: the rule sits in the number gap, the text stays at the plain-label position (14 narrower).

## Tried and rejected (ratchet losses)

Left notes clearing the previous lifeline for i >= 2 (tewhatuora, davinci); relaxing the right-note frame rule (8
losses); dropping the self-message frame clearance (about 20 losses); frame right +21.3 for a right note on the last
participant (1 gain, 8 losses).

## Unresolved causes (evidence, not fixed)

- nl-360 / zorginzage: box A starts +19 / +57 right; a box must contain `note right`; frames extend to x=13 when boxes
  exist (21 of 23 box+group files).
- data-element-submission: `note right` after a group `end` is placed right of the frame at the header row; the KR
  lifeline sits 920 px right of Submitter.
- pharm-supply usecase1/4: "Product 1" frame left is 38.6 left of the lifeline, ours 16.
- cow-ig ex7: frame right is 6.3 beyond a right note on the last participant; condition unknown.
- ehmi k3: `note left` of the 4th participant clears the previous lifeline (34 + 6); condition unknown.
- ITI.VHL usecase-processflow: canvas 12 px taller in official with `legend bottom` (bottom margin 19 vs 7).
- Lane L areas: reversed self label, `Padding`, box titles, teoz.

## Measurement population (tolerances unchanged)

116 T2 failures among T1-pass files. Largest position delta (scaled): 10 files at <= 2.5 px (backport channel-messaging,
error-no-communication, channel-email; EMS push-processflow; overview-task-negotiation 1-3; ehmi k5, k2, x;
Zorgviewer-seq-4; RAD.IDR usecase1-processflow), 2 at 2.5-3.0 (pharm-7, mXDE usecase-processflowC), 6 at 3-4, 8 at 4-5.
All have canvas deltas <= 0.8%. Only 3 have all texts equal unscaled while failing on canvas size: use-case-4 (Padding),
ITI.VHL (legend bottom), smart-anc registration (height 2259 vs 2262, dpi 300).
