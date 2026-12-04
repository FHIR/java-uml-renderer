# 1335 Sequence lane, frame and box extents: implementation

Date: 2026-12-03. Status: accepted (plan §8 M5; D15). Implements the ranked list of `docs/spec/sequence.md` §18.10
(decision 1330). Tolerances, comparator and tiers unchanged.

## What was built

1. **Boxes.** The title surplus is measured on the natural head span (heads 10 apart) and added to the actual span
   for every box, not only for a box that holds another box. A `note right of` the last member widens the box to 9.75
   past the note and the next lane clears the box by 16 (a note beside an earlier member leaves the box alone). The
   box bottom uses the tallest head of the diagram, not the first. The actor-at-box-end rule was already met.
2. **Frame right edge (18.2).** Frame right = note left + text width + 42 for a note right, over or across, the old
   `15 + 7 x level` kept for a note after a self message (seven cow and davinci files fail with the new rule there).
3. **Delays (18.4).** A delay is a stretch centred on the middle of the outer lifelines inside its frame: 16 either
   side without text, `text / 2 + 19.48` with text. This explains the self-message probe j and the frame left of the
   pharm-supply files as well.
4. **Links (18.6).** A linked line after another linked line in a centred block starts where that line started
   (`TextBlockLayout`, shared by every diagram family; corpus checked for all of them).
5. **x.plantuml (18.8).** A divider or a delay ends the message an `activate` can attach to; the arrow above it is no
   longer shortened for the bar.
6. **Banner under a theme (found on the way).** The banner of `ParticipantPadding` stays at 8,8 under `!theme plain`
   and sets the canvas width itself (SEQ-33 k).

## Not built

- Fix 2, `note over` several lanes in a frame, stalled (D15): no single clamp reproduces the stored 1_2, 1_4, 2_4 and
  3_4 lanes (spec 18.3). The three cow `messaging-rest` files and the candidates behind it stay failing (the 34 px
  clamp of a framed note over lanes is 2.7 too tight there). `SEQ-19-group-note-over-heads` has `ours/` snapshots that
  pin the present output; 13 of its 15 images still miss.
- Frame right edge when a wide note passes the last lane (18.3, open) and the vertical-only group (18.7).

## Evidence

Sequence corpus T2 692 to 713 of 761 (T1 760 to 761, T0 761); rule-based T2 812 to 833 of 900 (bar 855); no file lost
a tier. Feature cases: all stored cases of SEQ-27-box-*, SEQ-19-group-note-over-clamp and -right-extent,
SEQ-25-delay-in-frame, SEQ-38-link-multiline-blanks and SEQ-33-participant-padding-lane pass T2; the ten new
`ours/` folders are committed.
