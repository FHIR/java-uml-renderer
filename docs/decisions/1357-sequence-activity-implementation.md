# 1357 Sequence rules 1 to 6 of decision 1351 implemented; activity round 11 stays open

Date: 2026-12-04. Implementation session (no oracle run; stored official output only). Follows [1351](1351-activity-sequence-spec.md) (spec: [sequence.md](../spec/sequence.md) section 21,
[activity.md](../spec/activity.md) section 19), [1348](1348-owner-answers-after-m5.md), [1344](1344-rule-based-t2-implementation.md), [1335](1335-sequence-lanes-implementation.md) and
[1340](1340-sequence-clamp-implementation.md). The corrections to the spec are in [sequence.md](../spec/sequence.md) section 22.

## A. Sequence: what was built

Commits (one per rule group, `dev`, not pushed):

| rule (1351 / spec 21) | change | probes now exact |
|-|-|-|
| 21.3 arrow-form label offsets | label x is lane + 17 when the tail has a head or a cross; a circle at the right tail ends the shaft 5 short; the head decides the direction of `<-o` | `SEQ-09-arrow-both-ends`, `-arrow-heads` |
| 21.1 destination activation | `dstGap`: +5 rightward, 5 per level leftward, an explicit `activate` counts once | `SEQ-12-nested-activation-lane` |
| 21.2 self message after ended bars | `Placed.Message.endedLevel` adds 5 x the highest ended level to the self gap | `SEQ-08-self-message-lane-gap` |
| 21.4 nested boxes | padding added once per shared first / last lane (`raise`), shared left edge | `SEQ-27-box-nested-outside-gap`, `SEQ-27-box` |
| 21.5 empty nested frames | first lane takes `13 + 19 x level + half head`; frame left `13 + 19 x level`; canvas `ceil(right + 19)` | `SEQ-19-frame-nested-empty` |
| 21.6 `note left:` / `note right:` | a short note without `of` only shifts the diagram; bound to a frame after an `end` (right `x2 + 5`, left `x1 - 6`, y `y1 + 5`); canvas margin 16.0 past the **exact** note width, 25.2 after an `end` | `SEQ-21-note-left-of-message`, `SEQ-21-notes`, `SEQ-22-note-variants` |

Three things the spec had wrong or incomplete (all in sequence.md section 22): the destination gap is direction dependent; the 10 of a cross tail is label only, not lane gap; the
canvas margin of a right-hand note is measured from the exact width, not the drawn (rounded up) one. Two unit tests encoded the superseded 30 px lane push for a short `note left:` and
were rewritten (`SequenceContentTest`, `SequenceStructureRound4Test`): the lanes now keep the natural gap and the whole diagram moves right.

`SequenceSuiteTest` floors for the feature probes (99 case files) were 52 / 52 / 43 and are now **95 / 94 / 87** (T0 / T1 / T2), the stored result; they were far below the achieved
numbers since round 7 and the six rules moved the probes, so the floors now hold what is real.

## B. Results

| | before | after |
|-|-|-|
| cases / T0 / T1 / T2 / T3 | 1699 / 1699 / 1688 / 1571 / 1699 | 1699 / 1699 / 1688 / **1576** / 1699 |
| RULE family T2 | 859 of 900 | **864 of 900** (95 % = 855: met, with 9 to spare) |
| sequence T2 | 738 of 761 | **743 of 761** (95 % = 723) |
| activity / mindmap / JSON / YAML / WBS | 25 of 42 / 91 / 3 of 4 / 1 / 1 | unchanged |
| graph T2 | 671 of 758 | unchanged |

Files gained (5, all T2): `dicom-sr` `dicom_sr_measurement_report_inheritence_sequence`, `fhir-cqm` `payer-provider-scenario`, `fhir-subscription-backport-ig` `channel-websocket`,
`IHE/EMS-Overall` `push-processflow`, `IHE/RAD.IRA` `multi_app`. Files lost: 0. T0, T1 and T3 did not move. `./mvnw verify` is green with and without `UML_CORPUS_DIR`;
`merge_scorecards.py` reports a clean ratchet and `--approve` rewrote the baseline (five `t2` flags, `level` 1 to 3).

## C. What was derived and not built (D15)

- **A note bound to an inner frame inside an outer frame** (`cqf-measures` `data-element-submission`, `diagrams/` and `archived/`): the outer frame's right edge is the bound note's right edge
  + 30.4 (ours + 14.4) and lane 2 sits 9.0 right of that frame (920.08 against 701.44 between lanes 1 and 2; every later lane is displaced by the same 218.6). Both numbers come from one
  file, and the lane push needs a second solve after frames are measured. The enclosing frame now sees the bound note's position (commit `9fd04e9d`), which changes no output.
- **Rule 7, the imaging frame left edge** (32 against 23.6; `imaging_service_request_workflow`, lanes and canvas already equal): the spec says no probe reproduced 32. Not attempted.
- **Activity (spec 19):** one attempt per cause, no rule pinned, no code change (activity.md 19.7). Not tuned.

## D. Remaining sequence failures (18) by cause

| cause | files |
|-|-|
| bound note inside an outer frame (C above) | the two `data-element-submission` |
| imaging frame left edge 32 against 23.6 (21.7) | `imaging_service_request_workflow` |
| not reduced by 1351 (21.8); lane gaps off by 1.5 to 143 px | `image7` (3 lanes 143 px), `image8`, `usecase-5-diagram1` (18), `workflow-with-moh` (42.4), `uc_3` (canvas 10 wide), `actor-sequence` (6.5), `write_summary_list_error` (1.5), `NutsXzorgviewer`, `Security-Design-seq`, `aphl-chronic` x2, `usecase2-processflow`, `3_02_write_tcu`, `ex6-lab-order-flow-with-reference-lab` |
| teoz | `payload-comparison` (19.12) |

## E. Owner points

1. Floors of the sequence probe suite are raised to 95 / 94 / 87 (the previous 52 / 52 / 43 were from before round 7).
2. Rule 7 and the bound-note push (C) need either a probe that isolates the +16 and the lane push, or an accepted loss; it moves the two `data-element-submission` files only if nothing else in them fails.
3. Activity stays at 25 of 42; section 19 gives no rule, and the 17 failing files need either a global-placement model or accepted losses (D15).
