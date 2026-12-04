# 1351 Activity and sequence: the rules that were pinned, and the causes that stall

Date: 2026-12-04. Spec session (oracle run, no library code, no build, baseline untouched). Follows decisions 1343 and 1344 (rule-based T2 spec and implementation; the "Stalled (D15)"
list) and owner answer 1348. Specs: [sequence.md](../spec/sequence.md) 21, [activity.md](../spec/activity.md) 19. State at the start: rule-based T2 859 of 900 (sequence 738 of 761,
activity 25 of 42).

## Method

Every failing sequence and activity corpus file was reduced with delta-debugging (a predicate of "the oracle and a copy of the current jar still differ on lanes, a message or the
canvas"), the reduction was read as a cause, and one-factor probes were run on the oracle with stored output. Reductions find *a* cause, not always the dominant one for a file, and a
reduction that keeps an empty note or an empty box is usually an artefact of the reducer. Rules are written with numbers in the specs; none is implemented here.

## Pinned (small, independent, ready to implement)

| # | rule | spec | probe case | corpus files |
|-|-|-|-|-|
| 1 | `note left:` / `note right:` (no `of`) after a message: `left` anchors to the message's leftmost lane, never pushes an earlier lane, and shifts the whole diagram so the note's left edge is 15; after a closing `end` the note is beside the **frame** (x = frame right + 5, y = frame top + 5; canvas margin 25.2; left: edge 18, 5.9 from the frame) | seq 21.6 | `SEQ-21-note-left-of-message` | fhir-cqm `payer-provider-scenario`, cqf-measures `data-element-submission` x2 (with 5) |
| 2 | destination activation: gap +5, flat, not per level | seq 21.1 | `SEQ-12-nested-activation-lane` | `push-processflow` |
| 3 | self message: gap + 5 + 5 per open level (+5 for a bar that ended earlier) | seq 21.2 | `SEQ-08-self-message-lane-gap` | `multi_app` |
| 4 | arrow forms: label starts at 7 (tail plain or `o`) or 17 (cross at the tail, or leftward arrow) | seq 21.3 | `SEQ-09-arrow-both-ends` | `channel-websocket` |
| 5 | empty nested frames: left edges at 13, 32, 51, 70; lanes +19 per level; canvas ceil(right + 19) | seq 21.5 | `SEQ-19-frame-nested-empty` | cqf-measures x2 |
| 6 | nested boxes add nothing outside (gap equals a single box) | seq 21.4 | `SEQ-27-box-nested-outside-gap` | `dicom_sr` (with 2) |

Provisional gain if all six are implemented and each file has no other cause: up to **7 sequence files** (`payer-provider-scenario`, the two cqf-measures, `push-processflow`,
`multi_app`, `channel-websocket`, `dicom_sr`). That is **unverified** until a full run; a file whose reduction showed one cause can have a second one under it. A small side finding:
the canvas rounding for a right-hand note is `ceil(note right + 16.18)` in the oracle (`r-ret`, 409 against ours 408), so our margin constant is about 0.3 low.

## Partial

- Imaging frame left edge (seq 21.7): the candidate is the first lane's head half-width, the probes did not reproduce the 8.4 px of the corpus. 0 to 2 files.
- Nested `if` (act 19.2): both branches holding an `if` are placed at the midpoint rule already in the spec; `if` in an `else` after an action is not explained.
- `switch` in an `if` branch (act 19.3): data for nine variants, no closed form.

## Do not derive (stall, D15)

- Activity: the three-branch `elseif` last lane versus the else width (480.4, 478.9, 475.65, 472.4, 470.52: not linear, probably a global fit; `3-way-focusing`), `dsa_breach` start
  circle and rows, tewhatuora x3, `Condition-flow-Patient`, `davinci` x2, `sf-activity`, `cgm flow`, `workflow-basic`, `workflow-overview`, `pacio-adi structure`, the plain-theme title
  offset (title 5 higher, content 15.8 lower), the +15 rank gap (not a constant). **Expected activity gain from this round: 0.**
- Sequence: `NutsXzorgviewer`, `Security-Design-seq`, `image7`, `image8`, aphl-chronic x2, `usecase-5-diagram1`, `actor-sequence`, `write_summary_list_error`, `uc_3`, `3_02_write_tcu`,
  `usecase2-processflow`, `workflow-with-moh`, teoz `payload-comparison`: the reductions either did not reproduce, or kept an empty note, frame or box (the oracle's layout of those is
  in seq 21.5 and 21.6, which may explain a part). They are not new causes yet.

## Choices

- Probe cases carry `official/` only (this session did not build); the implementation session adds `ours/` through `-Dconformance.approve` after repairing a rule.
- `docs/features.md` needs no change: no status or count moved. No Java, baseline or `exceptions.md` edit.
- Nothing in this round used PlantUML source, a jar or its documentation text; the oracle was run as a process and its SVG read.
