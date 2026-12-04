# 1359 Graph clusters: gap above a cluster rank, cluster order, second anchor, and the global rank grid

Date: 2026-12-04. Implementation session (no oracle run; stored official output and the specs only). Follows [1352](1352-graph-t2-spec.md) (spec: [graph-layout.md](../spec/graph-layout.md) 19.2, rules R-C1 to R-C4,
probes `LAY-35-cluster-rank-grid`), [1358](1358-graph-t1-residue-and-i10.md) and the engine decisions [1325](1325-same-rank-engine.md), [1329](1329-class-routing-spec.md), [1333](1333-class-routing-implementation.md), [1334](1334-note-placement-implementation.md).
Order of work (D15: one honest attempt per cause, then stop and list it): R-C2 / R-C3, R-C4, R-C1.

## A. R-C2 and R-C3 (done)

**R-C3, cluster order.** A plain flat edge (`-`, `->` with no direction hint) whose two ends are both clusters no longer inserts one beside the other: clusters stay in creation order. A flat edge
between a node and a cluster still orders them (`LAY-35/d`: `Y - A2` puts the chain `X Y Z` left of `P1` although `P1` was created first), and `-left-` / `-right-` hints between clusters still order (LAY-21). `LevelLayout`, one condition.

**R-C2, the gap above a cluster rank, generalised.** The probes give 51 above a rank where a cluster starts (8 + 43) but 36 below it (`d`: `Y` to `Z`), and the stored corpus says the
same thing from the other side: 8 above a cluster is the common gap from a node, 20 below it is common (9 files) and 8 below it is rare. Both follow from one rule:
**the rank gap is measured between the member rows (36), and the padding a cluster adds beyond its members counts against the gap**, with the cluster box 8 away from any neighbour at least.

- per cluster item `inkTop` / `inkBottom`: the distance from its edge to the nearest plain node inside it (padding 43 / 16 plus the nested clusters' own), computed in `LayeredLayoutEngine` when a level is laid out and passed to the parent `LevelLayout`;
- the gap between rank `r` and `r + 1` (when no label sits between them) is `max(36 - minBelow(r) - minAbove(r + 1), 8 - slack)`, where `minBelow` / `minAbove` are the least distance from the band's edge to the ink of a plain item or edge point, and the
  second term only applies when a cluster is on either side. It equals the old gap 36 for plain bands and 8 for cluster-only bands (cluster over cluster); the cases that change are a cluster above a plain node (36 - 16 = 20, was 8) and a cluster starting on a
  rank that also holds a plain node (51, was 79).

Tests: `SpecConstantsTest.gapAboveAClusterRankIs51AndBelowItIs36`, `aFlatEdgeBetweenClustersDoesNotReorderThem`. Probes: `LAY-35/a` and `d` are now exact in every box (a: x and y of all 6; d: y of all 6; x of `P1`'s members is R-C4 / order).
Same-package probes of other families that moved are all closer to the official (`LAY-10` c, e, q; `LAY-27/f`; `CMP-12/c`; `COM-09` st-nested-start): none is worse. The `ours/` snapshots of 37 blocks are re-approved.

Corpus (`UML_CORPUS_DIR`, `merge_scorecards.py --approve`): T2 **1577 to 1579** (`hl7ch/ch-emr` `document`, `HL7/dicom-sr` `dicom_sr_resource_relationships`), nothing lost; T0, T1, T3 unchanged. Graph T2 672 to 674 (class + object 440 to 441, description 211 to 212).

## B. R-C1, clusters on one rank grid (done; R-C4's rank half included)

**Design.** Decision 0500 laid every cluster out as a box: levels bottom-up, each cluster one item of its parent level, so an edge to a member was an edge to the box. The oracle ranks all members on one grid (graph-layout.md 19.2).
The change keeps the bottom-up structure (a cluster is still laid out first, internally top-to-bottom, left-to-right by transposing) and changes what the parent level sees:

- **Members are addressed by row offset.** `LayeredLayoutEngine.execute()` records for every edge that crosses a cluster boundary the end that lies inside, as an *offset* (rank of the member within its cluster, from the cluster's first row). The parent `LevelLayout` receives edges as `LevelEdge(u, v, ..., offU, offV)` and constrains `rank(v) + offV >= rank(u) + offU + len` instead of `rank(v) >= rank(u) + len`. Parallel constraints still collapse per node pair to the longest (`PairKey`). Flat edges keep their weak, preference status and use the same offsets.
- **A cluster occupies a column of vertices** in the layered graph: one vertex per rank it spans (`chainV`, item `-(i+2)`), tied by weight 1000 in `Positioning.weight` so the column stays straight, and `straightenColumns` pushes columns apart when two share a layer. `Layers.owner(v)` maps a column vertex to its cluster. Edge routing sees the cluster box, as before, so label and route code is unchanged.
- **Ranks.** `Ranking.compute` takes `dFlat` separately from `dWeak` (a flat edge has length 0, a weak edge touches a cluster); the offsets enter as the lengths. Blocks (same-rank sets, 1325) join items at *effective* ranks; a block that would join items at different effective ranks (a cluster inserted with conflicting offsets) skips the conflicting insert (`blockOff`).
- **Heights.** The gap rule of section A is applied between member rows; the cluster box top/bottom (`boxTop`, `boxBottom`) is kept separately from the content rows, so `bbox` and the parent gap use the box and the rank grid uses the rows. A cluster that holds nothing linked from outside sits on the unlinked grid (`touchedInside` marks nested clusters reached only through an inner edge).
- **Column order.** After crossing minimisation `orderColumns` gives the columns of two clusters one left-to-right order (mean relative position over the layers they span) and re-seats the column vertices in the slots they already occupy. Without it `straightenColumns` never converged on `protect-child-model-overview` (columns crossed between layers) and the width ran away to 100000; on non-convergence the pass now restores the unpushed positions and flags `degraded`.

**Invariants.** I8/I9 (edge and label geometry) depend only on the box and the member endpoint, which are unchanged; I6/I7 (the order of siblings and containment) are unchanged by construction (the order stage sees the same units, plus the columns) and measured by the corpus: no I6/I7 file was lost. The existing properties (`LayoutPropertiesTest`: no overlaps, a non-member never overlaps a cluster, determinism) hold and were what found the conflicting-offset and column-crossing bugs.

**Results.** Probes `LAY-35` a to h: every box has the official y (and x of a, e, h exactly; widths within 1 px are the comparator's). Still differing: x order inside a cluster (d, f, g: the "declaration order reversed" of 19.2 and 19.3, an ordering matter), the side of a flat-anchored outside node (c, b: `Y` is on `A3`'s rank as official, but on the right of the cluster, not stacked under `X`) and cluster x after those. These are order, not rank; the probes stay in `common/`.

Corpus: T0 1699, T1 1691 (unchanged), **T2 1589 (+10, none lost)**, T3 1699. Graph T2 674 to 684 of 758 (class + object 441 to 447, description 212 to 216; state 12, activity 9 unchanged). Gained: `fhir-saner` ActorsMultilevelReporting, `ITI.PCF` preferences-workflow, `ch-core` cross-references, `dk-medcom-ref-lm` fhir-henvisning-use-cases, `FHIR-us-pq-cmc-fda` BatchAnalysis and Stability, `Vulcan-schedule-ig` form-hierarchy, `pharm-mm` dependencies, `bloodpressure` calculation_model, `medtechlabel-wp2-im` abstractmodel. `ELGA-e-Medikation-R4` (T2 lost in 1358) is not regained: it is I8 (edge geometry), not rank.

Tests: `SpecConstantsTest.anOutsideEdgeConstrainsTheMemberNotTheBox`, `clustersDoNotCrossWhenSeveralRanksSpan`; the `ours/` snapshots of the cluster cases re-approved (the LAY-35 probes were compared box by box against the official output; the other snapshots were approved on the corpus result, not individually).

## C. Stalled, with evidence (D15)

- **Order inside and beside a cluster** (LAY-35 b, c, d, f, g; 8 of the clustered "same rank" files): the rank grid is right but the left-to-right order differs. Needs the crossing tie-break (19.3), out of scope by instruction.
- **R-C4, side of an outside anchor**: the rank half works; the side is the same ordering problem.
- **`CMP-09-port-label-side-lr`**: a port in a bodied component laid out left-to-right (19.7) is not a cluster-rank matter; untouched.
