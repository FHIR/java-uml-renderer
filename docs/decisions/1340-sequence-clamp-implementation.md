# 1340 Sequence note clamp, frame edges, boxes and canvas height: implementation

Date: 2026-12-03. Status: accepted (plan §8 M5; D15). Implements the ranked list of `docs/spec/sequence.md` §19.11
(decision 1338). Tolerances, comparator and tiers unchanged. Corrections to the spec are in §19.13.

## Result

Corpus sequence T2 713 to 733 of 761 (T0 and T1 unchanged at 761); rule-based family 833 to 853 of 900 (bar 855, two
short). The committed baseline moves T2 1538 to 1558 of 1699 (T0 1696, T1 1666, T3 1696 unchanged); no file dropped a
tier, and the ratchet passes without `--force`.

## What was built

1. **Box-relative notes (19.5).** A note over or beside a box member bounds against the box clearances (15, 20.0, 24, 25,
   26.1, and 9.75 to the right of the last box note), a left note on the lane after a box sits 25 right of the box's last
   head, and `placeBoxes` pulls the box left or right only for a note whose first or last lane is the box's.
2. **`note over` several lanes (19.2 to 19.4).** The push uses the natural width `W0`; the frame edges come from the
   items' intervals (`frameExtent`), with the relative clearance (25 per enclosing frame) applied only to a frame's
   leftmost or rightmost note (guards on `minIndex` and `maxIndex`), a strict natural threshold for a note written right
   to left, and the left term clamped to `13 + 19 * level` when a multi-lane note is inside.
3. **Right notes in frames.** The gap tail is `30.5 + 25 * outerEnds` (23.5 after a self loop), counting only the frames
   that end at the lane.
4. **Canvas height (19.6).** `FurnitureComposer` rounds a sequence canvas as `ceil(shiftY + unrounded height)`;
   `OracleFurnitureTest.sequenceTitleOnly` now passes the body's real unrounded height.
5. **`ref` label (19.7)** drawn 14.57 below the tab top.
6. **Parallel `&` notes (19.8)**: the row takes the `max` of the natural first arrow and the note rows.
7. **Frame header and message label rise above font size 14 (19.9)**: `4.742 + 0.208 * (size - 13)`.
8. **Multi-line box titles** are left aligned on one x, the block centred on its widest line (SEQ-27-box f; found in the
   corpus on Zorgviewer-seq-1-viplive).

## Process notes

- Commit `20daa4dc` ("Round a titled sequence canvas height ...") also carried the earlier framed-note change in
  `SequenceLayout`; it was committed together by accident, not a separate decision.
- `-Dconformance.approve=false` still approves (the property is tested for presence); only intended folders were
  committed: the 23 SEQ-19 probe folders, SEQ-27-box f, PRE-01, TXT-13 (two) and THM-01-sequence.
- Failures seen in the last `./mvnw verify` that this work did not touch: the `CLS-17`, `CLS-19`, `CLS-21`, `CLS-24`,
  `CLS-28`, `CMP-09`, `CMP-10` and `CMP-16` probes added by `cf447ce5` (no `ours/` yet; class and description cases), and
  `ERR-05-autonumber-only` (first error line 2 against -1; not investigated, not a sequence layout path). They make
  `./mvnw verify` fail in `org.hl7.fhir.uml.core` and the conformance suites until those cases are implemented, so the
  corpus run used `-Dmaven.test.failure.ignore=true` (tests still run; it is not a skip flag).
- THM-01-sequence `plain` and `spacelab` snapshots changed with the canvas height rule and were approved; both still
  differ from the oracle (the theme cases were already failing).

## Not built (D15)

Everything in spec §19.13 "Still failing": 28 sequence files, among them teoz `?->` rows (`payload-comparison`), the box
title and lane x of the nuts and Zorgviewer files, `Security-Design-seq`, the G4 files and the G5 files. Each needs a
second probe round before a rule can be written.
