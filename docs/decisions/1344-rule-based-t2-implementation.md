# 1344 Rule-based T2: implementation of the ranked causes

Date: 2026-12-03. Implementation session (no oracle). Inputs: the ranked list of [1343](1343-rule-based-t2-spec.md) (spec commit 9dae1b9c), the stored official output, the probe
cases `SEQ-24-divider-frame-left`, `SEQ-27-box-padding-gaps`, `TXT-09-list-levels`, `THM-03-activity-plain-margins`, `ACT-03-nested-if-lanes`, `ACT-03-elseif-lane-*`.

## Result

| | Before | After |
|---|---|---|
| Rule-based T2 (plan 5 bar: 855 of 900) | 853 | **859** (95.4 %) |
| per family: sequence | 733 of 761 | 738 |
| activity | 25 of 42 | 25 |
| mindmap | 90 of 91 | 91 |
| WBS, JSON, YAML | 1 of 1, 3 of 4, 1 of 1 | unchanged |
| Corpus T0 / T1 / T2 / T3 (1699 files) | 1696 / 1685 / 1560 / 1696 | 1696 / 1685 / **1566** / 1696 |

The ratchet is clean without `--force`; the baseline moves forward by exactly the six files below and loses none. `./mvnw verify` is green (no skip, no ignore), with and without `-Dconformance.approve`.

Files that gained T2 (6): nuts `nl-360-ig` `sequence-diagram-pull` and `sequence-diagram-indexed-pull`, nuts `nl-zorginzage-ig` `sequence-diagram-pull` (a file the list did not name), hl7-be `usecase-dispense-1` and `-2`,
`JohnMoehrke/testMermaid` `mindmap-topics`.

## What changed

1. **Divider frames (spec sequence 20.1).** A frame that holds a divider, or one that holds such a frame, starts at the first lane: left edge `first head left - 16 - 19 reach` (`reach` = levels down to the
   deepest divider frame in it); lane 0 sits at head left `13 + 16 + 19 D` for the deepest divider frame `D`; a first box sits 22 (plus BoxPadding) right of the frame; a wide divider text widens
   its frame (`box width + 56`). The old per-lane term for a divider frame (`hasDivider`, 16 left of the lowest involved head) is gone. All 17 `SEQ-24-divider-frame-left` probes are exact.
2. **BoxPadding (20.2).** Clearance before a box after an outside lane is `p` (was `2p`); a note right of the last lane of a box adds `2p` to its lane distance. Two corrections the spec lacked, found on the nuts
   files: that note-driven distance includes half the title surplus of a box starting at the next lane (+17.935 in `sequence-diagram-pull`), and a note left of the first lane of a box whose previous lane is in a *sibling*
   box starts 10 further right (the box starts 12 after the other box). All 17 `SEQ-27-box-padding-gaps` probes are exact.
3. **Nested list levels (creole-tables 10b).** Unordered level n >= 2: a 3.5 px square (`Bullet` gets a `square` flag; drawn as a `rect`), text at `8 n` from the unit's left edge, the square 7 before it; the items of a
   centred block (a participant head) are centred as a unit. Bullet height follows the text size. `TXT-09-list-levels` 7 of 7 exact. `TXT-09-list-levels` joins the text suite (prefix list and floors raised
   to 55 / 48 / 48).
4. **`mindmap-topics`.** `TreeDrawing` writes unquoted Verdana word by word under `!theme plain` only (spacelab's quoted Verdana stays whole: `ansforge` `tests` guards it).
5. **Plain-theme activity margin.** The axis, the first element and the right and bottom margin move by 5 (`pl-a` to `pl-c` exact). Neither target file (`flowchart-debugging`, `MII-PRO`) passes: both need the nested-if rules below.
6. **Nested-if else lane (activity 16d).** For an outer `if` whose then branch is one inner `if`: else lane `max(spread + 0.85, inner spread / 2 + 60)` and the pull-in `clamp((w - 71.2) / 2, 0, 10.84)`. All nine `if-then-n*` probes and
   `ACT-03-if/d` are exact. No corpus file moved (see stalled).
7. **`elseif` lanes.** Lane gap 20 before a hexagon and 10 before a box; else lane right of the else label, of the last action (+10) and of the last branch label (+10, which the spec did not know:
   `ACT-03-if/c`). `chain-a` to `chain-h` lanes are exact; the start circle is not. No corpus file moved.

New suite entries: `THM-03-activity-plain-margins` in `ThemeSuite.IMPLEMENTED`, `TXT-09-list-levels` in `TextSuiteTest`; every approved `ours/` that changed is a case this work touched on purpose
(`ACT-03-if/d` now exact, `THM-03-activity/plain`, and the bullet height of `ACT-16-title-links-creole/e`, `MM-08-links-creole/g`, `STA-01-state/i-creole-description`, `TXT-08-legend-table-mixed/f-rule-and-list`; a 0.21 px move).

## Stalled (D15) and not repaired

- `NutsXzorgviewer`: lanes right up to the 8th now; then a `note right` beside the last lane of an outer box holding inner boxes widens neither the box nor moves the next lane in the oracle (gap 186.5, ours 281.4). No probe.
- `flowchart-debugging`, `MII-PRO`: nested `if` in an `else` branch (`if-else-*`, not linear); `pl-d` (24.68 and 11.06 against ours 24.48 and 10.64) and `pl-e` of the plain probes; a title under `!theme plain`
  (also 5 higher in the oracle, content 15.8 lower).
- The seven nested-if candidates (`cgm`, `routing-mdm-t02`, `routing-oru-r01`, `davinci` x2, `Condition-flow-Patient`, `UC_eMed`): the then-branch rule fits only a branch that is one inner `if`. In
  `routing-mdm-t02` an action precedes it and the oracle's else lane is 8 further right than ours.
- `dsa_breach`: lanes now exact, the start circle and the rows below the chain are not (canvas 576 against 596, height 617 against 610). The pass-one else axis rule is not fitted. `3-way-focusing` still needs the +10.
- Not touched: tewhatuora (3), `pacio-adi structure`, `workflow-overview`, `sf-activity`, the other sequence files of 20.4.

## Choices

- The 0.85 in the nested-if spread and the extra 10 for a note beside a sibling box are measured, not derived; the probes and the corpus files they come from are named in the specs.
- No tolerance, comparator or tier change. Rule-based T2 is above the plan 5 bar with a margin of 4 files.
