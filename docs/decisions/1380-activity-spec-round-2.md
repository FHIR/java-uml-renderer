# 1380 Activity placement spec, round 2

Date: 2026-12-04. Spec session (oracle observed as a separate process, PlantUML 1.2026.10, smetana pragma, SANDBOX). Follows
[1372](1372-activity-placement-spec.md) (the placement model, spec activity section 20) and adopts the corrections of
[1377](1377-activity-placement-implementation.md). Spec: [activity.md](../spec/activity.md) section 22.

## Decision

The placement model of section 20 is extended to the constructs that the eleven activity files still failing after 1377 need. Every rule is given as
nominal values before compression, plus the items that are solid in each projection. That way an implementer adds one block per construct to
`ActivityPlacement` without the oracle.

| rule (spec) | summary |
|-|-|
| 22.1 metrics | `LH = k f`, `asc = a f` per family (sans 1.17775 / 0.96683, Arial 1.14993 / 0.938, plain Verdana 1.21533 / 1.00533). Each text kind has its own size role: actions, conditions, labels, notes and partition titles. Multi-line hexagons: `h = max(24, n LH)`, text block centred. A tip label's block ends at the hexagon centre and is solid in y from `first baseline - LH + 11.5` |
| 22.2 closed decisions | both branches closed: `h = max(tb, eb) + 6` with a `trail` of 6 (accumulating through nested both-closed decisions). The gap after a closed child is `10 - trail`; a fork lane ends at `h - trail`. The beside `+4` becomes `max(4, t)` (agrees with 1377 C5) |
| 22.3 fork / split | lanes laid out by true extents, 28 apart, 14 outer margins, axis at the bar centre. Lanes 20 below the bar, centred vertically; bottom bar `+20` (any lane open or empty) or `+10`. Only 2 px at each bar end is solid, so the 28 and the margins compress where free (the "10" and "28" of 20.14 are one rule). An empty lane is a solid arrowhead. A split draws a y-solid line between the outer lane axes |
| 22.4 repeat | gaps of 48 nominal, return line at `max(first right, hexagon half, ER(body)) + 12` (not solid), arrowheads solid as stated, `ER = xb + 12`, hexagon page reserve 9 |
| 22.5 notes | 20 from the element, solid over the pointer gap; floating notes are solid only over their box, so their gap compresses (the old "10"). Solid in y from the element top. A taller note centres its action. A side-less `note` is a left note (corrects section 11) |
| 22.6 partitions | tab `LH(14) + 3`, content at tab + 17 (tab + 10 first in diagram), frame `max(content + 10, (title + 20)/2)` each side, bottom + 12, 10 before. The title is solid in x to `textW + 5`, which explains the 5 px off-centre frame |
| 22.7 canvas | one action alone: `W = floor(box right + 20)`; this is 1377's C2 |

## Evidence

Five new feature cases with stored official output, all images written for this round: `ACT-07-placement-fork` (71), `ACT-05-placement-repeat` (40),
`ACT-15-placement-fonts` (13), `ACT-12-placement-notes-side` (7), `ACT-09-placement-partition` (8). Their `ours/` snapshots were rendered from the
committed renderer (73c555bb), which refuses these constructs in the placement pass, so the snapshots show today's structured layout. They are the
implementer's gate for this round: every image should pass T2 once the matching rule is in. The corpus files cited in 22.9 were also used.

## Prototype accuracy

A scratch prototype extending the one of 1372 (text widths read from the stored SVG, T2 rule: every text within 2 px after canvas scaling, canvas within 2 %):

- new cases: **139 of 139** images;
- section 20 gate cases: 178 of 178, unchanged;
- older probe cases: `ACT-12-notes` 15 of 17 (was 12 of 16 modelled), `ACT-05-repeat` 9 of 13, `ACT-07-fork-split` 12 of 16, `ACT-11-detach-kill` 7 of 9, `ACT-03-if` 18 of 21;
- corpus: **22 of 42** files, of which **10 of the 17** formerly failing ones (22.9). The 12 others already passed before 1377; the remaining 13 passing files use constructs the prototype
  does not model and that the implementation already handles.

Projection: 31 of 42 today (1377). Implementing 22 adds `UC_eMed` and the three `fhir-sdhr` files: **35 of 42 (83 %)**. The 95 % target (40 of 42) is not reachable
with what is pinned. Seven files stay open (`cgm`, `davinci` x 2, `workflow-basic`, `workflow-overview`, `sf-activity`, `MII`).

## Stall rule

Applied per construct after a bounded fitting attempt each:
- swimlanes inside `split` and two-line lane headers (`workflow-overview`, `sf-activity`);
- the `davinci` combination (note on `start`, `label`, detach-beside, switch in a branch);
- a split inside a partition with notes (`cgm`);
- notes beside a long elseif chain with Creole lists (`MII`);
- the 5-lane `workflow-basic`;
- a three-deep nested closed decision (scratch probe, centring 10 off).

They are listed in 22.10 with what was observed. `while`, `end merge`, `end fork {and}`, nested forks, `backward` and `break` were not probed.

## Open questions

1. Swimlanes: the implementation passes `ch-vacd` with its own lane rules. Should the next spec round express lanes in the model or keep them outside it?
   Only two corpus files (rows 5 and 9) need lanes inside the model.
2. `skinparam Padding 2` makes an action `textW + 24` by `LH + 24` (`workflow-overview`). Its effect on gaps is unknown. One probe case would settle it.
3. The tip-label solid top `first baseline - LH + 11.5` fits sizes 10 to 16 exactly. A form in terms of the hexagon would be nicer; none was found.

## Implementation order (prioritised)

1. **22.1 metrics and multi-line labels/hexagons**: lift the 12 / 11 px refusal. Gate: `ACT-15-placement-fonts`. Unlocks `UC_eMed` together with 2.
2. **22.5 notes** (attached, floating, side-less, tall): gate `ACT-12-placement-notes-side`, `ACT-12-placement-notes`, `ACT-12-notes`.
3. **22.2 closed-decision trail**: small, and needed by 4 and 5.
4. **22.3 fork / split**: gate `ACT-07-placement-fork`, `ACT-07-fork-split` (all but c, g, h, n).
5. **22.4 repeat**: gate `ACT-05-placement-repeat`. Steps 3 to 5, with the deprecation banner placed as page furniture (section 16) and 16 px, unlock the three `fhir-sdhr` files.
6. **22.6 partitions**: gate `ACT-09-placement-partition`. No new corpus file. The prototype predicts `simpleBoxDiagram` but not the three `CancerJourneyData` files (a note taller than its action, first or last inside a frame). Those pass today, so keep them on the structured layout if the pass would regress them (ratchet).
7. Leave swimlanes, while, goto, labelled arrows and stereotype shapes on the structured layout (the 1377 predicate) until a spec round pins them.

One engineering owner fits: the steps share `ActivityPlacement` and must be serialised.
