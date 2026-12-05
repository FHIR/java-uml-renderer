# 1382 Activity placement spec, round 3

Date: 2026-12-04. Spec session (oracle observed as a separate process, PlantUML 1.2026.10, smetana pragma, SANDBOX). Follows
[1380](1380-activity-spec-round-2.md) (spec activity section 22) and [1377](1377-activity-placement-implementation.md). Spec:
[activity.md](../spec/activity.md) section 23.

## Decision

The placement model is extended with the rules the seven activity corpus files left unexplained by 1380 need. As in 1380, every rule gives the nominal values
before compression and the items that are solid in each projection.

| rule (spec) | summary |
|-|-|
| 23.1 partition frames | `w = max(TL + TR + 20, tw + 20)` centred on the content's middle `(TR - TL)/2`, not the axis. Frame lines solid 2 px inward. Title mode (`tw + 5 > TL + TR`): title solid to `left + tw + 3`; content mode: only a 1 px piece at `left + tw + 3`. The tab can overhang a compressed frame and counts for the canvas. Corrects 22.6 |
| 23.2 notes | Line widths include trailing blanks. `* ` / `** ` list items indent 12 / 16; other leading blanks are an x offset. A note rising above its element is solid in y except its top 10, so the element sits `max(20, e + 10)` below the previous one |
| 23.3 detach beside | A branch of exactly one action + `detach`/`kill`, with the other branch open, is drawn beside: box left `hh + max(lw + 2P + w/2, w)`, centred on the hexagon, solid in y only below the hexagon top, no join. `ER = (box left - hh) + w + max(hh + 12, ER(down) + 22)` |
| 23.4 label, missing endif | `label` is an open element of size 0 (a nominal 35 follows). A missing `endif` joins at the open branch bottom + 48 with no diamond; `H = floor(join + 20) + 1` |
| 23.5 Padding, centre alignment | `skinparam Padding P`: action and hexagon `+2P`, multi-line hexagon height `n LH + 2P`, tip labels `±P`, down branch and label `+P`, two-branch join `+2P`, beside label term `+2P`, lane band `+2P`. `DefaultTextAlignment center` centres action and hexagon lines |
| 23.6 arrow labels | In the flow: gap `n LH + desc + 26`, baseline `source bottom + LH + 8.5`. Between lanes: gap `30.25 - desc + 0.75 n LH`, baseline `source bottom + 8.75 + asc - 0.25 n LH`. Both at `x = source axis + 4` |
| 23.7 swimlanes | Band top `13.5 + desc(fsw)` (16 with Padding, banner + 8 below a banner), height `n LH(fsw) + 2P`. Lanes opened in `split`: the first lane `6 + content + 15`, the others `6 + content + 4`; split line at band + 5; branches centred; bottom + 20. Banner lines keep leading blanks |
| 23.8 straight-down closed | Verifies 1377's assumptions: no join diamond (confirmed); the else line returns **22** below the closer (not 20), with the closer 28.434 below and the next element 20 below. Blocked: 35 / 30.478 / 35 |

## Evidence

Eight new feature cases with stored official output (44 images, all written for this round):

- `ACT-09-placement-partition-frame` (7)
- `ACT-12-placement-notes-tall` (7)
- `ACT-11-placement-detach-beside` (9)
- `ACT-14-placement-label` (2)
- `ACT-15-placement-padding` (5)
- `ACT-10-placement-edge-labels` (6)
- `ACT-08-placement-lanes` (5)
- `ACT-03-placement-closed-down` (3)

Their `ours/` snapshots are today's output of the committed renderer (da65a113). Maven could not be run in this shared checkout, so the renderer was compiled with `javac` from
`git archive HEAD`. It reproduces all 35 existing activity snapshots byte for byte. These cases are the implementer's gate: every image should pass T2 once its rule is in.
Further scratch probes (about 250 images: partition series, detach-beside in fork lanes with 1 to 40 character branches and three hexagon widths, tall notes, lane fonts) fixed the
constants and are summarised in the spec.

## Prototype accuracy

The scratch prototype of 1380 (text widths read from the stored SVG, T2 rule) was extended with 23.1 to 23.5:

- new cases with modelled constructs: **29 of 30** images. `missing-endif` has exact texts unscaled, but the prototype lacks 23.4's canvas.
- lanes, arrow labels and 23.8 (14 images): not in the prototype; every image was checked by hand against the formulas.
- all older activity cases: unchanged or better (`ACT-11-detach-kill` 9 of 9, was 7; `ACT-03-if` 19 of 20, was 18).
- corpus: **32 of 42** files predicted (was 22).

The seven files (spec 23.9):

| file | verdict |
|-|-|
| `cgm flow` | predicted 34/34, canvas exact |
| `davinci` member-match | predicted 25/25 |
| `davinci` single-member-match | predicted 22/22 |
| `workflow-basic` | predicted 55/55, canvas 655 vs 654 |
| `MII-PRO-Terminologie-Entscheidungsbaum` | predicted 111/111, canvas 3510 vs 3511 |
| `workflow-overview` | hand-verified, every text |
| `sf-activity-pdlgc-export-archive-portabilite` | hand-verified, every text; canvas 973 vs 974 |

**Seven of seven covered.** Projection: 35 of 42 after section 22, plus 7, gives **42 of 42**. The 95 % target (40 of 42) holds even if two slip.

## Implementation order

Ordered by files gained per unit of work. Each step has its own gate case:

1. **23.2 note widths and list items** (`ACT-12-placement-notes-tall`): MII. Small; the build already places MII's notes. Do it together with the two-line tip-label fix of 22.1, which MII also needs.
2. **23.1 partition frames** (`ACT-09-placement-partition-frame`): cgm. Replaces 22.6's centring and title solid width.
3. **23.6 inter-lane labels, 23.7 header band, 22.1 branch tops** (`ACT-10-placement-edge-labels`, `ACT-08-placement-lanes` header images): sf-activity. Its x positions are already right.
4. **23.3 detach beside, 23.4 label and missing endif, 23.2 tall notes** (`ACT-11-placement-detach-beside`, `ACT-14-placement-label`): both davinci files.
5. **23.5 Padding and centre alignment, 23.3 in fork lanes** (`ACT-15-placement-padding`): workflow-basic.
6. **23.7 lanes in split, banner leading blanks** (`ACT-08-placement-lanes` split images): workflow-overview.
7. **23.8** (`ACT-03-placement-closed-down`): no corpus file; correct the 1377 assumption when touching that code.

## Stall rule

Not pursued after a bounded attempt, listed in 23.10:

- the `+1` of the beside `ER` at the minimum hexagon;
- the canvas width of lanes opened in `split` (28.08 / 30.576 beyond the last lane);
- the derivation of 23.8's constants;
- the empty `repeat while` and the arrow label after an empty else branch (both reproduced in `workflow-basic`, not isolated).

`ACT-04-switch-in-if-gap` and the one-case switch were not probed in this round. They are left open, with no corpus file depending on them.

## Open questions

1. Swimlanes now sit partly in the model (23.7) and partly in the existing lane code. Should the implementation fold the lane rules into the placement pass,
   or keep the existing lane layout and patch the three measurements (band top, inter-lane label, lanes in split)? Patching is the smaller change.
2. The arrow-label gaps of 23.6 were measured in free columns only. Whether a labelled edge's gap compresses against a sibling branch is unknown. No corpus file in the seven needs it.
3. `skinparam Padding` was observed at 2 only; the rules are written linearly in P.
