# 0070 - Sequence spacing and font corrections, round 3 lane F

Status: accepted (WP-1.12 burn-down round 3, lane F)

Layout and font rules measured on the stored official SVGs and comparator diffs
(hl7ch ch-vacd TC*, tewhatuora fhir-sdhr, davinci-epdx). No oracle runs. The
rules are in `docs/spec/sequence.md` 3.2, 6.2 and 10.7.

Changes:

- Box padding is added to the gaps **before** the message constraints are
  solved, so a spanning message no longer counts the padding twice (hl7ch
  cds-flow: 129 between boxes, not 147). The shortfall-to-last-gap rule and the
  label offset 17 for a message with a head at both ends were found on both
  lanes; decision 0083 and lane H carry them, they are not repeated here.
- A line break at the end of a link text in a participant name
  (`[[url Result\nRecord\n]]`) adds no line.
- The autonumber takes the message font (name and size), not a fixed 13.
- `control`, `entity`, `boundary` and `database` names read `ControlFontSize`,
  `EntityFontSize`, `BoundaryFontSize`, `DatabaseFontSize` (14 by default).
  `ParticipantFontSize` no longer reaches them.
- Group frames: the tab text uses `GroupHeaderFont*` (13 bold), the secondary
  label and the `else` text use `GroupFont*` (11 bold). A secondary label larger
  than 11 sits lower by its extra ascent.
- A frame around a `note over X` reaches 21 past the note (was 15). (A frame
  around a self message of the last participant was also tried at label + 16;
  with lane G's self-message rules it moved 20 corpus files down a tier, so it
  was dropped in the merge.)
- A `note left of` the third or a later participant keeps no distance from the
  lifeline before it (the note may cover it); the second participant keeps 30
  from the first.
- A `note right of` the right-most participant a frame touches puts the next
  lifeline 5 + note width + 30.5 away, outside the frame (davinci-epdx
  credential-consent-flow).
- A `ref over A, B` runs from 2 inside the left head to 2 inside the right head
  (it was lifeline - 9.83 to lifeline + 9.03, true only for one letter heads),
  and the wide-text push between the two lifelines uses the same extents.
- An empty line in a note is drawn as one text of a non-breaking space with no
  text length (it was not drawn; SEQ-21/q shows it).
- The group tab text sits lower or higher by the ascent difference of
  `GroupHeaderFontSize` (13 is the measured size).
- Bullets `*item` and the colour `motivation` were fixed on lane H as well and
  are not repeated here.
- Word-wrapped labels (`MaxMessageSize`) write the blanks at either end of a
  styled run as one-space texts (`GET`, ` `, bold `ANY`, ` `, `Resource`).

Merged with lanes G and H (integration): see the commit message for the corpus
T1 and T2 totals.

Not done, with the evidence: a note over two participants (tewhatuora
`Time passes`, lane G); the leading tab and blanks of note lines
(credential-consent-flow: first line at the note margin, later lines 4.1 in,
we keep the full indent); davinci-epdx bulk-p2p-exchange and
provider-access-api (widths 10% off, cause not found); gh-dicom-2 (the gap
before EHR is 106 natural larger than ours: a note right of an activated
participant with a self message, cause not found); smart-anc dpi 300 files.
