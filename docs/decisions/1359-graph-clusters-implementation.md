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
