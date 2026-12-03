# 0130 Sequence round 5, lane L: sprites, bar colours, padding, reversed self messages

Status: provisional (evidence from stored official SVGs and comparator diffs only; no oracle runs). Builds on
0016, 0040, 0050, 0070, 0083, 0090, 0100, 0110. The rules are in `docs/spec/sequence.md` (round 5, lane L).

## Result

Corpus sequence (761 files): T1 757 to 760, T2 631 to 652 (gate: T1 >= 99% = 754, met; T2 >= 90% = 685). No file went
from passing to failing at any tier against the committed baseline. The baseline file was not rewritten.

## Fixed

- gh-dicom-2 (T1): the plain `#FFF` bar after an unrelated `deactivate`, the two-lower short `rnote` row advance and the
  list `rnote` as a note shape make the natural height equal, so the `scale` factor (and so the dash lengths) match.
- contribute-write-workflow (T1): a translucent group body with `else` is one `rect` with the alpha stroke.
- patient_journey_overview (T1, T2): inline sprites (new `Sprites` helper: marker character, measurer, SVG path converter).
- comm-rest-request (T2): reversed self message on an activated lifeline and its frame.
- ehealthsuisse (12 files), channel-email, other `Padding` files: note, box and actor padding.
- GFI-001, GFI-003: order of a participant named first by `activate`.

- fhircast ContentExchange*: a self message that opens a bar (`++`) counts the extra bar levels in the label term of the
  next lifeline distance; a box starts half its extra width before the first head (no extra 4).

## Not done

- tewhatuora consent-sequence (T1): fonts differ by 0.12% because the `scale max 300 width` natural width is 1 px
  short; the three alt frames and the divider all end 0.93 px (scaled) short, cause not found.
- ehealthsuisse `3_02_read_smartonfhir_*` (the first gap is 4 too wide), `3_02_write_tcu` (a head-driven gap 66 too
  wide): box start/end rules under `Padding` are only partly fitted.
- teoz parallel layout, autoactivate bar offsets (IUA-processflow), sprites with alpha box colours: not reached.
