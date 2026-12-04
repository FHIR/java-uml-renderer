# 1358 Graph T1 residue (anonymous groups, class-mixed ports) and the I10 gap floor of the comparator

Date: 2026-12-04. Implementation session (no oracle run; stored official output and the specs only). Follows [1352](1352-graph-t2-spec.md) (spec: [graph-layout.md](../spec/graph-layout.md)
19.1, 19.6, 19.7; [description.md](../spec/description.md) 15.5), [1348](1348-owner-answers-after-m5.md) and [1356](1356-scale-fit-implementation.md). Corrections to the specs are noted at the end.

## A. Anonymous groups (CMP-20)

`rectangle { }` with no name takes two ids (a hidden one N, then the group) and is named `..N`; members `..N.B`; a nested one is `..N...M`. The class parser names an unnamed group by its
index in creation order and the scene numbers ids by one counter in creation order, with a hidden event for each anonymous group. The qualified name is derived from the id order, not from a count of groups.
Result: `CMP-20-anonymous-group-names` a, c, d exact at T0 to T2 (the `ours/` snapshots changed accordingly); corpus `HL7/data-access-policies/.../using-rules` passes T1 (+1 T1).

## B. Ports in a class-mixed component (HL7Austria `interaction_overview`, two files)

An `allowmixing` diagram is drawn by the class parser and scene. A component **with a body** is now a cluster (`GroupKind.COMPONENT`, drawn as the component outline with its bold title,
`ClassLook.component*`), `port`/`portin`/`portout` lines are entities of kind `PORT` (12 x 12 `#F1F1F1`, stroke 1.5, named `S.p1`), no longer member text. The component is class evidence for the dispatcher,
so a diagram that says `component` and `port` without a class keyword is no longer a syntax error.

- Left to right: the squares sit on the left border (centre = cluster left + 3, or 16 when a label is wider than the bold title), one per 42 px, labels by the rule of graph-layout.md 19.7 (first ceil(n/2) above, the rest below,
  a single port below). The side is decided by the **vertical position** of the square after layout, not by declaration order: the layered engine reverses components in `LR`, and `ELGA-e-Medikation` declares `p4, p3, p2, p1`.
  `ClassScene.orderPorts` fills the slots of one cluster in declaration order, top first.
- A port box is as wide as its label when that is wider than 12 (otherwise the neighbour ports would overlap, I6), and the edge ends are clipped to the centred 12 x 12 square (`NodeShape.PORT`, `Geometry`).
- Top to bottom: the squares sit on the bottom border, labels below (approximate: no corpus file; the probe `b` is not exact).

Result: both `interaction_overview` files pass T0 and T1 (+2 T1); `ELGA-e-Diagnose` also passes T2. `CMP-09-port-label-side-lr` is now T0 for all 7 blocks and the label sides of all of them match the oracle;
the file still fails T2 on geometry (see D). The two unlinked probes u2 and u3 (not specified) now render.

## C. The I10 gap floor in the comparator (decision: fix)

The question: is the floor of 17 (spec: nodesep 18 less a tolerance) wrongly read in output pixels for a diagram drawn with `scale`? Evidence (stored official output, all measured from the files, no oracle run):
`scale` multiplies every number in the image (scale.md 1), so the same layout has gaps of about 18 x s. Measured on the files the official drawing at `scale 0.5` has same-rank gaps of ~9.1 and at `scale 0.8` of ~14.5, never
above 17, so the floor fires on the **official** image too, so a faithful drawing of ours is charged an I10 the oracle has itself. The clear case: two corpus files
(`hl7-eu/cancer-common` `CancerDataEvolution2`, `CancerDataEvolution5`) fail T2 only on I10 with gaps 8.6 to 9.1 at `scale 0.5`. The evidence is unambiguous, so the comparator is changed:

- `compare/LayoutUnit` reads the case source block for a `scale` statement (comments, block comments and `skinparam scale` are not statements) and for `defaultFontSize` (the base font, 14 by default) and estimates the unit of each
  image as mode(font size) / base font, but only for a source that scales. A source without `scale` has unit 1 (the font sizes of such a file say nothing about its gaps).
- `GraphInvariants` uses `GAP_FLOOR * unit` for ours and for the official model separately; the metrics `layoutUnitOurs` / `layoutUnitOfficial` are recorded.
- `ModelComparator.geometry` / `graphGeometry` take `LayoutUnit.Hints`; `CaseComparator` builds them with `LayoutUnit.forCase`. The old overloads keep the old behaviour (unit 1). Tested in `LayoutUnitTest`.

Files that move (whole corpus, every other file unchanged): **`CancerDataEvolution2` and `CancerDataEvolution5` gain T2**; none is lost. This is the "2 gained" of graph-layout.md 19.1. The 3 to 8 further scaled files of 19.1
fail for other causes.

**Question for the owner (not changed here).** The same logic applies to **unscaled** files that set a small `nodesep`: the oracle then draws gaps of `nodesep` + label, below 17, and the fixed floor charges ours a violation.
Five corpus files look like that (they stay T2 failures for now). The comparator should derive the floor from the declared `nodesep` (as a layout quantity) rather than from the constant 17; this is a rule decision (what the floor
is for a `nodesep` file), so it is left open. See graph-layout.md 19.1.

## D. What did not close (D15: one attempt per cause, then stop)

| cause | files | note |
|-|-|-|
| **`ELGA-e-Medikation` T2** | 1 | **A recorded loss: baseline T2 true to false, forced in `merge_scorecards.py --approve --force`.** Before this change the file failed T1 (`port` words as members) and passed T2 (the old drawing had no port entities to compare, so the two I8 below could not arise). Now T1 passes (honest) and T2 fails on two I8 (`IDurchgAbgabe -> Server.p3` through `Server.p2`; `IList -> Server.p4` through `IMedicationRequest`): the ports sit about 26 px lower than the oracle's and the edges route through the cluster boundary. Root cause is R-C1 (the engine lays a cluster out as one box, graph-layout.md 19.2), not the port drawing. Net T1 +1 (this file), T2 -1; `ELGA-e-Diagnose` gains T1 and keeps T2. |
| `CMP-09-port-label-side-lr` T2 | 1 | rank gap between the interfaces and the ports (8 to 9 against 36), a single-port cluster 67 high, a 26 px offset above the ports; same R-C1 family |
| `CMP-09-port-class-mixing` T1/T2 | 1 | T0 now passes; the ports geometry of `b` (top to bottom) is approximate |
| `CMP-20` | | 1 px and cluster order in the nested case; a, c, d are exact, no tie-break change (out of scope) |

## E. Results (corpus run `UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `merge_scorecards.py --approve --force`)

| | before | after |
|-|-|-|
| cases | 1699 | 1699 |
| T0 | 1699 | 1699 |
| T1 | 1688 | **1691** (+`using-rules`, +`ELGA-e-Diagnose`, +`ELGA-e-Medikation`) |
| T2 | 1576 | **1577** (+`CancerDataEvolution2`, +`CancerDataEvolution5`, -`ELGA-e-Medikation`) |
| T3 | 1699 | 1699 |
| graph T2 (of 758) | 671 | **672** |
| rule-based T2 (of 900) | 864 | 864 |

Feature probes: `CommonProbesSuiteTest` floors 15 / 11 / 13 go to **16 / 13 / 13** (T0 / T1 / T2); `DescriptionSuiteTest` keeps `CMP-09-port-class-mixing` as a recorded gap (T0 passes; T1 and T2 do not).
`smart-trust` and the other files not named above are unchanged (every tier identical to the baseline).

## F. Spec corrections

- graph-layout.md 19.6: implemented; the group number comes from the one id counter, with a hidden event for each anonymous group. 19.7: the label side follows the vertical position, which is declaration order only when the engine does not reverse
  the component (corpus `Medikation` declares `p4..p1`). 19.1: the unscaled I10 floor row is decided (C above); the nodesep-floor question is open.
- description.md 15.5: the cluster outline is `ceil(title + 9)` wide and its x is the port centre minus 3 (or 16 when a label is wider than the title); a port box is as wide as its label.
- class.md 5: anonymous groups are implemented.
