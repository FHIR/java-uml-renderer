# 0140: Sequence round 6 and the M1 exceptions list

Status: provisional. Date: 2026-12-02.

## Result

Corpus sequence files (761): T1 760 to 760, T2 665 to 679. The T2 gate (90%, 685) is
not met: 6 files short. What is left is mostly single files or small groups whose
cause is unresolved (below).

## Rules fitted (each has a unit test in `SequenceRound6Test`)

- Self message under `skinparam Padding N`: the gap grows by 2N (4N when numbered).
- An empty last `else` under Padding advances 2N like a branch with items.
- A note on the right of a participant, followed (past other participants'
  lifecycle items) by `activate` of the same participant, sits one bar level in.
- A note after a self message uses a 23.5 tail instead of 30.5.
- A bar-less self label on the last participant widens its frame to label end
  + 21 + Padding when the participant's bar was opened inside the frame.
- Elements are drawn in walk order (included files, frames, else marks, dividers,
  delays, refs, notes), so text matching by (string, occurrence) holds.
- Box: Padding does not widen the box; a left note on a box member pulls the box
  edge to 9 before the note; box bottom adds 2N.
- Actor stick figure shifts by 2N with Padding; `DefaultTextAlignment` aligns
  multi-line head names; wide notes in frames use the wide span for the left margin.
- Ordered lists in notes: indent unit and marker width fitted (presc-use-case-1/-2).

## Tried and rejected (ratchet losses)

- Self label +21 on every last-participant self message (many losses; gated instead).
- Frame +7 for a note after a self message (7 losses).
- Wide-note left margin for all notes (losses; frames only).
- Box grows symmetrically for a right note (k1 box 1 equals k3 box 1 regardless).
- Box right edge = self label end + 34.19 for last-member self messages with a bar
  (explains no file of the IHE group; lost epd-find-all-vaccination-docs).

## Exceptions list (corpus sequence files not at T2, 82)

Reasons are by group; the T1 exception is `consent-sequence` (1 px canvas width).

- Unresolved box or frame right edge, +23.2 after a last-member self message:
  IHE RAD.IMR uc3b, uc4, uc5; pharm-supply usecase-5-diagram1.
- medcomdk ehmi k1, k3, k4, k6_, k7, k8, k9, x: box width is title + about 77
  (ours title + 34); box 2 right edge in k3 is 4.3 beyond ours.
- fhir-cow-ig messaging-rest-general-task-at-fulfiller/placer,
  request-fulfiller-messaging-rest-task-at-placer: first lifeline 8.1 right, nested
  frames 27.1 inside the outer one (ours 19). ex2, ex6, ex7, request-fulfiller-subscriptions,
  subscriptions-general: frame edge offsets (ex7 frame right edge, ex2 +25).
- data-element-submission (2 copies): note right after a group end, 243.6 gap.
- nl-360 / nl-zorginzage sequence-diagram-pull, indexed-pull: box A offset.
- pharm-supply Product 1 frame left edge; pharm-mm pharm-7 (tab characters in link
  labels, 7.1 px wider), pharm-9, alternative1.
- Teoz or non-default font: overview-task-negotiation-1-2 and -1-2-3 (Arial, teoz),
  nl-generic-functions overview-getting-data-from-careteam-members,
  localization-cardiologist-search, workflow-base-f.
- zorgviewer-ig (6 files): large single gaps (up to +205 px), not diagnosed.
- aphl-chronic-ig surveillance-workflow, surveillance-workflow-measure: gaps
  of +133 / +207 px, not diagnosed.
- ITI.VHL ActorsAndTransactions, usecase-processflow (legend bottom canvas 12 px);
  ITI.PCF usecase3-processflow; ITI.RESTfulATNA usecase2-processflow;
  ITI.Finance overview; EMS push-processflow; ITI.PIXm uc_3; ITI.mXDE
  usecase-processflowC; ELGA write_summary_list_error: 1.5 to 96 px single gaps.
- ehealthsuisse 3_02_write_tcu (2 copies), IUA_ActorDiagram_ITI-71; hl7ch
  epd-find-all-vaccination-docs: remaining offsets after the first-gap fix.
- smart-anc first-contact, registration, pharm-supply usecase-4, usecase1: scaled
  canvas only (a 0.2% width error scales positions past the 2 px tolerance).
- Remaining single files: dicom-sr inheritence sequence, imaging-service-request
  workflow, fhir-patient-correction actor-sequence, subscription-backport
  channel-websocket, payload-comparison, workflow-r4, workflow-r4b, cqm
  payer-provider-scenario, davinci-epdx authorization-consent (2 copies: frame right
  +7 for a note right of the last participant), QRPH.CCG image7, image8, image17,
  RAD.IRA multi_app, JohnMoehrke testMermaid (2), litlfred ddcc (3), hl7-be medication
  (3), hl7-eu medtechlabel cooperation (2), vadi2 workflow-with-moh.

Diagnoses for the untouched groups are in decisions 0120 and 0130 and in the
diff JSON under `target/conformance/diff`.
