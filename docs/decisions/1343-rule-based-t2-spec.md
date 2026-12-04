# 1343 Rule-based T2: causes, specs, and what is still open

Date: 2026-12-03. Spec session (oracle run, no library code). Inputs: `testdata/corpus/baseline/scorecard.json` (rule-based T2
853 of 900, the 95 % bar is 855, 2 files short), our output from a copy of the compiled classes, stored official output and the
probes below. Related: [1338](1338-sequence-clamp-spec.md), [1341](1341-t1-remaining-spec.md). The scorecard is unchanged by this session.

## What was measured

The 19 non-sequence rule-based files that fail T2 and the 28 sequence files of `sequence.md` 19.13 were reduced to a first difference.
Probe cases (official output committed, no `ours/` yet, as in 1341): `SEQ-24-divider-frame-left`, `SEQ-27-box-padding-gaps`,
`TXT-09-list-levels`, `THM-03-activity-plain-margins`, `ACT-03-nested-if-lanes`, `ACT-03-elseif-lane-distance`, `ACT-03-elseif-lane-grid`.
Specs extended: `sequence.md` 20, `creole-tables.md` 10b, `activity.md` 16d.

## Ranked fix list for the implementation session

"Files" are corpus files whose first difference is that cause; a file may carry a second cause behind it (stated).

| # | Repair | Files | Spec | Confidence |
|---|---|---|---|---|
| 1 | A frame with a divider anchors the diagram at x = 13 (19 per nesting level, box 22 inside the frame, wide divider widens the frame) | `nuts sequence-diagram-pull`, `-indexed-pull`, `NutsXzorgviewer` | sequence.md 20.1 | high: exact on 17 probes; the corpus files also use BoxPadding 20 (rule 2) |
| 2 | BoxPadding p: left of the first box p, next box / next lane +2p, p + 6 clearance before a box, note-driven +2p | same 3 files (needed together with 1) | sequence.md 20.2 | high on probes |
| 3 | Nested `*` list levels: square markers at 30 / 38 / 46, text 7 right, head boxes centre each list line | hl7-be `usecase-dispense-1`, `-2` | creole-tables.md 10b | high |
| 4 | `mindmap-topics`: Verdana text drawn word by word under `!theme plain` | 1 (`JohnMoehrke mindmap-topics`) | themes.md 9 (already specified) | high; implementation only, no new probe |
| 5 | `!theme plain` activity margins 5 smaller | `flowchart-debugging`, `MII-PRO` (each also needs nested-if lanes) | activity.md 16d | the margin is exact; the files need #6 too |
| 6 | Nested-if else lane: pull-in delta (clamp) | `cgm flow` (also `scale`), `routing-mdm-t02`, `routing-oru-r01`, `davinci` x2, `Condition-flow-Patient`, `UC_eMed` | activity.md 16d | medium: the rule fits 20 probes; which corpus files it fully repairs is not checked |
| 7 | `elseif` branch lane distances | `dsa_breach` (one `elseif`), maybe `3-way-focusing` (two, needs the unexplained +10) | activity.md 16d | medium for `dsa_breach`, low for `3-way-focusing` |

Candidates in total: 14 files. Rules 1 to 4 cover 6 files (853 + 6 = 859 if all land; 857 or 858 if one or two carry a second cause), so the bar
(855) is met with a margin of 2 to 4 files. Rules 5 to 7 are further margin but each leaves a second cause in most of its files. Honest estimate for
files realised by one implementation session: **5 to 7**.

## Not understood (stalled under D15, not specified)

- Nested-if tile gaps with the compaction regime when the inner `if` is in the **else** branch (`if-else-*`: growth 4.1 to 5.75 px per label character, not linear); `activity.md` 16d lists the numbers only.
- The three-branch `elseif` +10 (six of twelve chains) and the grid's four +3.1 cases.
- `tewhatuora` (3 files): fork/repeat rank gaps; no probe was run.
- JSON `pacio-adi structure`: nested object placement (first object 45.25 lower than ours); `data.md` says it is not fitted.
- `workflow-overview` (block named `Padding` text), `sf-activity` (swimlane banner), `3-way-focusing` beyond the elseif distance.
- Sequence files not addressed: teoz `?->` rows, cqf-measures x3 (G4), aphl-chronic x2, `image7`, `image8`, `Security-Design-seq`, others in 19.13.

## Choices

- Multi-diagram probe files (one `@startuml name` per factor) rather than one directory per probe, as in the existing SEQ and ACT cases.
  The `ACT-03-elseif-lane-grid` case carries 54 of the 81 combinations measured (cond 1 small or wide, the rest all three sizes), about 0.9 MB with
  the later `ours/`; the 27 combinations with a medium first condition were measured but are not committed.
- No tolerance, comparator or baseline change. No library code.
- Feature ids are the existing ones (SEQ-24, SEQ-27, TXT-09, ACT-03, THM-03); `docs/features.md` rows are unchanged.
