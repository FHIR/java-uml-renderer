# 0090 - Sequence round 3, lane H: content fixes, probe fits, ours snapshots

Status: accepted (WP-1.12 burn-down round 3, lane H)

Fixes made from the stored official SVGs and comparator diffs only; no oracle
runs. Corpus sequence files before and after: T1 734 to 741 of 761, T2 450 to
453 (the remaining T1 failures belong to the scale, tewhatuora, epd and box
lanes, plus the sprite case below). Feature probes: T1 32 to 36 of 40, T2 22 to
24 (T0 and T1 cannot pass for SEQ-04, 06, 11 and 25: the oracle draws one probe
in each as a class, state or description diagram, which this engine does not
produce; those probes are deliberate and stay as documentation).

## Content (tier T1)

- Creole: `*text` with no space is a bullet (a single star; `**x**` stays
  bold). A blank before doubled stars (` **  System  **`) makes them bold
  markers, not a nested bullet (corpus hl7-be medication, usecase-dispense).
  A `[[` link whose body holds another `[[` is not a link; the text stays and a
  later well-formed link still works (corpus IHE PCC.PCS).
- A Creole table row may continue over `\n` lines until a line ends with `|`;
  the cell then has several lines (`RichText.Cell.more`) and the row grows.
  A row that never gets a closing bar is not joined to the lines after it
  (corpus aphl-chronic-ig).
- `#motivation` is a colour name: `#CCCCFF` (corpus gh-dicom-2).
- A refused link target (`javascript:` and the like) keeps the anchor, with
  `href=""` and the original as the title, as the oracle does (SEQ-38/n). This
  replaces the earlier rule of dropping the anchor (plan section 6.7, case
  SEC-03; its golden file and `case.md` were updated). No attribute navigates to
  the refused target.
- Calls: after every call was ended by hand (`deactivate` of each open bar) a
  `return` answers the call that was ended last (corpus recuperacion-resumen).
  A dotted message under `autoactivate` that answers no open call opens no bar
  (corpus ClientRegistration-dGA).
- A bar open at a `newpage` is drawn again at the top of the next page
  (SEQ-39/e), carried through the pre-pass that already measures every page.
- `A -> B ** : x` creates B like `create B` (SEQ-13/c). The lowered head is
  right; the message after a created target is still 2.2 px high in one probe.

## Geometry and furniture (tier T2)

- Dividers: the box needs `boxWidth + 24` of canvas (not +9); an empty divider
  (`====`) is a box of 8, its lines at `M + 21`, the next message at `M + 57.31`;
  `=== text ===` leaves `= text =`, a heading drawn 17 px with a box 14 wider
  than the text (SEQ-24/a-j, 8 of 10 now fit; the divider inside a group is
  still 7.7 px short).
- The banner (the `skinparam ParticipantPadding` warning) widens the canvas:
  its right edge is 12 short of it, and its lines are 11.6406 apart (SEQ-33/b).
- A numbered message without a label counts the blank text after the number:
  `numberWidth + 4 + width(" ")` (SEQ-17/d).
- A lost-message cross (`->x`) on a self message sits 10 right of the tip.
- Anchor arrows `{a} <-> {b} : text` (teoz syntax, also without the pragma):
  a vertical double arrow from the first anchor's message `y + 2` to the
  second's `y - 2`, at the mean x of the four end lifelines, label 4 right of
  it, centred vertically; written twice (before everything and after the
  messages), as the oracle does. The x is exact on the two-participant probes
  and on d-anchors (SEQ-40/d, m, r).
- A header alone shifts the body by `headerBottom - 4` (SEQ-39/f: heads at
  22.777), not `+ 6`; with a title the old rule holds.
- A title line keeps its trailing blanks for the width and the centring but not
  for the drawing (corpus fhir-cow-ig ex1: line one centred 2.3 left of line two
  by a bold space of 4.62).
- `FurnitureComposer` reads the role's font size from the document or theme and
  falls back to `defaultFontSize`, as `SeqStyle` already did. No probe measures
  a title, header or legend under `defaultFontSize` (DEF-13/c has none): this is
  the consistent reading, not a measurement. The corpus has no file that
  differs.

## `ours/` snapshots (plan section 4)

`SequenceSuiteTest` now keeps the rendered images of the feature and publisher
cases next to their sources as `ours/<image>.svg` and fails when they differ.
`./mvnw verify -Dconformance.approve` rewrites them (surefire passes the
property to the test JVM). Only the images are kept, not `result.json`. About
2.4 MB of SVG for the probes; the publisher suite is small. The corpus suite
does not snapshot (plan: other people's content). After merging lanes the
snapshots need one approve run.

## Not done

- Sprites in labels (`<$name>`, corpus patient_journey_overview: 16 px inline
  image after a blank; the same file also needs `box` colours with an alpha
  suffix, owned by the box lane).
- Teoz layout proper (`&` rows with notes, nested boxes) and the dividers
  inside frames (the frame is 7.7 px wider in the oracle).
- The 2 px offset of the first message after a created target when it is a self
  message (SEQ-13/c).
