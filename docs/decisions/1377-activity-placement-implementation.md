# 1377 Activity placement model and bullet actions implemented (increment 1)

Date: 2026-12-04. Implementation session (no oracle run; stored official output only). Follows [1372](1372-activity-placement-spec.md)
(spec: [activity.md](../spec/activity.md) sections 20 and 21). Design record 1376 is unused: the spec session found the design uncontested and
recommended one engineering owner.

## Decision

1. **A new placement pass**, `activity/ActivityPlacement`, implements the four steps of spec 20.1: a nominal recursive box layout
   (each block reports `h`, `EL`, `ER`, open, and where its outgoing edge leaves), the global horizontal compression (gaps wider than 10
   shrink to 10), the global vertical compression (20), then the margins and the canvas. It reuses the parser and the drawing helpers of
   `ActivityLayout` (actions, hexagons, circles, diamonds, labels, edges), which became package-private. Edges and the else lines are not
   solid: they are drawn after the compressions from the compressed positions of the solid items, so they never take part in them.
2. **Supported-construct predicate.** `ActivityPlacement.unsupported(layout, diagram)` names the first construct the model does not place,
   or returns null. A diagram with any such construct keeps today's structured layout **as a whole**. Refused today: notes, `while`,
   `repeat`, `fork`/`split`, swimlanes, partitions, `label`/`goto`/`break`/connectors, labelled or hidden arrows, multi-line conditions and
   `if`/`elseif` labels, font sizes other than 12 (actions) and 11 (labels, conditions), a banner (deprecated `#color:` prefix and other
   notices), `conditionEndStyle hline`, `shadowing`, the style `Padding`, a `conditionStyle` other than `inside`, a branch ending in
   `detach`/`kill` after other elements (20.14), a switch with one case, an `if` without `else` whose branch is empty or only ends, an
   empty `else` with a label, a beside branch other than one `stop`/`end`, both branches only closers, and an elseif chain with an empty
   `else`. `ActivityPlacementTest` pins the predicate. A later increment moves a construct onto the pass by adding one `Blk` subclass that
   reports its nominal values and adds its solid items, then dropping it from the refusal list.
3. **Bullet actions** (spec 21): a line whose first non-blank character is `*` is an action whose text drops the first star; the rest is
   Creole, so `** b` draws a level 1 bullet. Such a line decides that a `@startuml` block is an activity diagram only outside multi-line
   notes, legends, headers, footers, titles and braced bodies: `object X { * a }` member lines (corpus `ch-emed repeated-dispense`) and
   bullet lists in sequence notes stay what they were.

## Corrections and additions to spec 20 found while implementing

All are measured on stored official output; none needed the oracle.

| # | spec | finding | evidence |
|-|-|-|-|
| C1 | 20.8 | A switch packs its lanes with each element's **own half width** (`w/2`), not the `max(w/2, 15)` an element reserves in a branch. Nested blocks keep their `EL`/`ER`. | `ACT-04-switch` a to d, f to h exact (lanes 30.14, 78.628, 132.126 in `a`); the 1.9 residual of 20.12 / 20.14 for `c` disappears |
| C2 | 20.10 | The canvas reaches **15 beyond every vertical edge**. This replaces "action boxes `max(x + w, centre + 15)`" and "the else line `x + 15`": an action with an edge through it reaches `centre + 15`, a lone action only its box. | `ACT-01-bullet-actions/one` 62 (box right + 20), `after-action` 64; explains "canvas of a single action 1 px narrower" of 20.14 |
| C3 | 20.7 | In a chain **without else** the virtual column only places the axis; its line is drawn **14 right of the last tip or of what the last column draws**, whichever is further right, and a labelled column starts **32.135** below the hexagon bottom (32.955 with an else). | `ACT-03-if/o`, `ACT-03-elseif-lane-distance/chain-f` (canvas 190, line at 155 = tip 141 + 14), `ACT-03-elseif-three-else/e-none` (line 14 right of a wide action) |
| C4 | 20.4 | With exactly one branch closed the open branch is **drawn** bending to the axis 5 below the lower end (the block height stays `+ 6`). | `ACT-03-placement-vertical/one-closed`: bend at 170.133 under a stop ending at 165.133 |
| C5 | 20.5 | The `+ 4` a beside decision reserves as the last element of a branch is reserved **once**: when its down branch itself ends in such a decision, nothing more is added. | `Condition-flow-Patient`: join diamond 10 below the last box; this is the "canvas height after closed branches, 4 more" of 20.14 (742 against 738, now 738) |
| C6 | 20.3 | `detach`/`kill` add no gap before themselves; the element after them follows 10 below the previous element. | `ACT-11-detach-kill/e` 65 x 195 exact |

Assumed, not measured (no probe isolates them): a straight-down branch that is closed draws no diamond and the else line comes back to
the axis at `bottom + 20`; the `+ 10` of an elseif chain's `EL`/`ER` as a child; a middle switch label 1 lower at `min(lane, axis)` (section 5).

## Results

| | before | after |
|-|-|-|
| activity corpus T2 (rule-based, 42 files) | 25 | **31** |
| activity corpus T3 | 28 of 42 | 32 of 42 |
| whole corpus T0 / T1 / T2 / T3 | 1699 / 1692 / 1620 / 1189 | 1699 / 1692 / **1626** / 1193 |
| rule-based family T2 | 864 of 901 | 870 of 901 |
| activity probe images passing T0 to T2 | 255 of 378 | 355 of 378 (0 lost) |
| activity probe case files T0 / T1 / T2 | 28 / 28 / 10 | 29 / 29 / 20 |
| common probes T0 / T1 / T2 | 22 / 18 / 15 | 23 / 19 / 16 (COM-14 passes) |
| themes probes T2 | 9 | 10 (THM-03 `pl-d`, `pl-e`) |

Every other family is unchanged. The gate probe cases all pass T2: `ACT-03-placement-ifelse` 15/15, `-nested` 20/20, `-vertical` 21/21,
`-beside` 13/13, `-elseif` 14/14, `ACT-03-elseif-lane-grid` 54/54, `-elseif-lane-distance` 20/20, `-elseif-three-else` 18/18,
`-nested-if-lanes` 19/19, `-nested-if-else-rows` 17/17, `ACT-03-if` 21/21, `ACT-01-bullet-actions` 13/13; most positions are exact to 0.01.
`ACT-12-placement-notes` 3/5 is unchanged (notes are refused). Floors raised: `ActivitySuiteTest` 15/14/8 to 29/29/20,
`CommonProbesSuiteTest` 22/18/15 to 23/19/16. Two old unit tests encoded values the oracle contradicts and were corrected
(`ActivityLoopGeometryTest`: ACT-11/e is 65 wide, not 64). The committed corpus baseline was approved with this change.

## The 17 formerly failing activity files

| file | status | why |
|-|-|-|
| `fhir-us-ndh Condition-flow-Patient` | **T2** | model; C5 fixed the last 4 px |
| `testMermaid flowchart-debugging` | **T2** | model, `!theme plain` margins |
| `gravitate-health 3-way-focusing` | **T2** | model, elseif chain |
| `smart-trust dsa_breach` | **T2** | model, elseif with an empty condition |
| `nw-gmsa routing-mdm-t02` | **T2** | model, switch with a two-line case label |
| `nw-gmsa routing-oru-r01` | **T2** | model, three-case switch |
| `HL7/cgm flow` | fails | partitions, `split`, 10 notes: refused, unchanged. Its `scale 500 width` T1 width-fit failure is untouched by this pass |
| `davinci-epdx member-match-consent-decision-flow`, `pdex/single-member-match-...` | fail | `#color:` prefix (banner), note on `start`, `label`, a branch ending in `detach` after an action, a switch in a branch (20.14, 19.3) |
| `fhir-patient-correction workflow-basic` | fails | fork, repeat, while, switch, labelled arrows, `Padding` |
| `fhir-subscription-backport-ig workflow-overview` | fails | swimlanes inside `split`, kill, hidden arrows, `Padding` |
| `ELGA UC_eMed_01_01_plancheck` | fails | 14 px fonts, two-line conditions, a note |
| `interop-ig-portabilite sf-activity` | fails | swimlanes, other font sizes |
| `kerndatensatzmodul-proms MII-PRO-Terminologie-Entscheidungsbaum` | fails | 15 notes, two-line conditions and labels, font size 10 |
| `tewhatuora fhir-sdhr` (three files) | fail | fork, repeat, while, detach, `#Color:` prefix, `defaultFontSize 16` |

## D15

Nothing stalled inside increment 1: every gate passed. Not attempted: `ACT-04-switch-in-if-gap` (19.3, not superseded by the spec; its x positions
are now exact, the y offsets come from the two-case label baseline that a branch switch takes from the three-case rule) and the one-case switch.
The 95 % target (40 of 42) needs at least nine of the eleven remaining files; each needs constructs of spec round 2 (decision 1380, section 22),
which had not landed when this increment passed its gates.

## Owner points

1. The six corrections C1 to C6 belong in spec 20 (the spec session owns `activity.md`).
2. The canvas rule C2 makes "canvas 15 beyond every vertical edge" a structural rule; the next constructs (loops, forks) should be checked
   against it rather than given their own canvas terms.
