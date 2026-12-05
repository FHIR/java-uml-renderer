# 1373 Sequence T2 leftovers: rules from the oracle

Date: 2026-12-04. Spec session (oracle `plantuml` 1.2026.10, `!pragma layout smetana`; no build run, no Java).
Behaviour is in [docs/spec/sequence.md](../spec/sequence.md) section 23; this record keeps the decisions,
the evidence and what stays open.

## Context

The committed baseline and the current corpus scorecard list **18** sequence files that miss T2 on the
rule-based comparator (the brief for this round said 19; no 19th file is in either scorecard). Earlier rounds
(1338, 1343, 1351, 1357, 1363, 1367) left them as "reduced but not derived" (spec 21.8) or as single-file
evidence (spec 22.7). This round reduced each file against the oracle, pinned each cause with purpose-written
probes, and checked the resulting rule against the file's stored official output by hand.

## Decisions

1. **Eighteen rules are pinned** (spec 23.2 to 23.20), each with a feature case holding stored official output:
   R-ORDER (lane spacing is a longest path, not message order), R-DFRAME (a delay-only or empty nested frame is
   laid out after the lanes), R-BLANK (blank note lines and the common indent), R-ALIGN (centre and right note
   alignment, centred labels), R-PADNOTE and R-PADCMT (`Padding` in frames and bracket-comment headers),
   R-SHADOW (note footprint +3), R-IMG (a heads-driven note over gives only its heads item to a frame),
   R-BOXSPAN (note over box members: `B_l + 9 + 5(m - 1) + 5 [leaves]`, on the natural geometry), R-REV
   (reversed note over from a box member), R-FRAMEBOX (frame left at or right of the box before it), R-NBOX
   (unbound `note right` beside a box's last member adds nothing), R-BOXCANVAS, R-BOXFRAME, R-NLFRAME (`note
   left of` in a frame never shifts the diagram), R-INC (incoming `?->` labels, `&` chaining), R-CREATE (the
   row after a create), R-NESTNOTE (a note bound to an inner frame widens the enclosing frames `+31`, then
   `+25` each), R-TALL (lifelines end 10 below a tall bound note).
2. **Coverage.** 13 files are covered completely by these rules; 5 are partial (the two
   `data-element-submission` copies, `surveillance-workflow-measure`, `image8`, `payload-comparison`). The
   per-file table is spec 23.1.
3. **Corrections to earlier records.**
   - 1367 item 6c / spec 22 review fix (c): a tall frame-bound note keeps the lifelines **10.0** past its
     bottom, not 15 (spec 23.20).
   - Spec 19.3.1: a heads-driven note over is not itself a frame item; only its heads item is (23.9).
     Spec 21.7 (imaging frame left edge) is resolved by this.
   - Spec 19.5 bullets 1 and 2 are generalised by R-BOXSPAN (23.10); the old numbers are its `m = 1` and
     `m = 2` cases.
   - Spec 22.7 (outer frame `note right + 30.4`): it is `+31` past the note's **exact** right edge
     (`inner x2 + 5 + T + 20`), `+25` for each further frame.
4. **Feature cases carry `ours/` snapshots generated with the CLI jar**, not with
   `-Dconformance.approve`, because this session may not run Maven (another session owns the build). The CLI
   output is byte-identical to the approved snapshots on three existing cases checked; the jar was built from
   the sources at 18:14 on this date, and the sequence code has not changed since (later commits touched the
   activity, class layout and macro preprocessor only). If a snapshot check fails on these cases, re-approve
   them; the official output is the reference.

## Answers to the open questions of the brief

- **(a) A tall frame-bound note** (1367 6c): lifelines end `max(normal end, note bottom + 10.0)`; the canvas
  follows 19.6; an enclosing outer frame's bottom does not grow; a note bound to a message keeps the normal
  `+15.864`; `note over` and `note right of` after a frame are ordinary rows. Case `SEQ-21-note-bound-tall`.
- **(b) `scale -> Bob`, `scale --> Bob`, `scale -[#red]> Bob`**: a message from a participant named `scale`,
  as first line or later, with or without a label (red arrow `#FF0000`). Ours already matches on all 8 cases.
  Case `SEQ-07-scale-as-participant`.
- **(c) A note declared outside a box.** Sequence: `note over A` before the `box` that declares `A` attaches
  to `A`, `A` joins the box, and R-BOXSPAN applies; a floating `note "x" as N` is an error. **Graph
  (flagged for a graph session):** an outside-declared note linked to a package member takes that member's
  column in the rank above, and the package members are reversed (C1 of 1363), so `N .. A` puts `N` right
  and `N .. B` left; ours puts `N` left with the members in declared order. Six scratch probes; no case is
  stored here because graph is outside this round's scope.
- **(d) A note bound to an inner frame inside outer frames**: right, enclosing frame `note exact right + 31`,
  `+25` per further level, at depth 2 to 4 and for the middle of three; left, note exact right `= inner frame
  left - 6`, note left `18 + 19 k`, enclosing frames `note left - 24`, then `- 19`. Case
  `SEQ-21-note-bound-nested-frame`.

## Open questions

1. The lane after a stack of frames with a bound note: `F_r + 6.173` on the natural geometry in every probe,
   `F_r + 9.0` in `data-element-submission`. A probe that shows 9.0 is missing.
2. `image8`: lane `cps` is 89 off for a `note over cpc, cps` that spans a box from a lane before it.
3. `payload-comparison`: lane `S` shifted 440 by an outgoing message under teoz.
4. `surveillance-workflow-measure`: lane `ECR` is only partly predicted.
5. `3_02_write_tcu`: `Padding 1` on an implicit lane, 2 px (inside tolerance on its own).
6. A single-member box spanned by a note that leaves it: margin 2.57 larger than R-BOXSPAN, cause unknown.
7. The delay-only nested frame's x (`x + 17.736` from the self-message lane) is from one case.
8. Implementation defects seen on the way (not new rules): ours over-pushes the lane after a frame that holds
   only a note (spec 23.25 item 7).

## Evidence

Feature cases (stored official output, `ours/` snapshot): `SEQ-07-overlapping-spans`,
`SEQ-07-scale-as-participant`, `SEQ-10-incoming-label`, `SEQ-16-create-next-row`, `SEQ-19-frame-after-box`,
`SEQ-19-note-box-first-in-frame`, `SEQ-19-note-left-of-in-frame`, `SEQ-19-note-over-widened-frame`,
`SEQ-21-note-blank-lines`, `SEQ-21-note-bound-nested-frame`, `SEQ-21-note-bound-tall`,
`SEQ-21-note-shadowing`, `SEQ-25-delay-frame-lane-push`, `SEQ-27-box-canvas`, `SEQ-27-box-note-right-unbound`,
`SEQ-27-box-note-span`, `SEQ-31-text-alignment-center`, `SEQ-33-padding-frame`. All diagram text is written
for this round; no corpus or PlantUML documentation text is copied. Clean-room rules (plan §2) were followed:
the oracle was run as a separate process and only its SVG output was read.
