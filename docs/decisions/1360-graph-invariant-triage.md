# 1360 Graph T2 invariant triage: what the 74 failing files were, what was fixed, what is left

Date: 2026-12-04. Implementation session (no oracle run; stored official output, the specs and the feature cases only). Follows [1358](1358-graph-t1-residue-and-i10.md) (owner point 1: the I10 floor),
[1359](1359-graph-clusters-implementation.md) and [1352](1352-graph-t2-spec.md); the invariants are in [graph-layout.md](../spec/graph-layout.md) 13 and 19.

Result: graph T2 **684 to 702 of 758** (class + object 447 to 457 of 484, description 216 to 224 of 248, state 12 and legacy activity 9 unchanged); whole corpus T2 1589 to 1607 of 1699. 18 files gained, none lost;
T0 1699, T1 1691 and T3 1699 unchanged; rule-based 864 of 900 unchanged. Four commits: the I10 floor (28ad1d33), the cloud container (fb17fdab), note-aware routing and label placement (0c4fc5d1), the baseline (4f097192).

## 1. The per-file table (the 74 files that failed graph T2 at the start)

`status`: `fixed` = passes now; `remains` = still fails, with the cause code. Margins are measured at the start (ours against the official image, the same measures `GraphInvariants` uses; tolerances: overlap 1, same rank 6 px,
I10 floor 17, area 0.6 to 1.6, I8 box shrunk by 2, I9 slack 1). Cause codes: **O** order inside a rank (crossing tie-break, excluded by the task), **N** notes in clusters and floating-note placement (oracle choice we cannot derive), **H** direction
hints and linetype (oracle reading of the hint set), **F** a wide floating note with a pointer, **A** canvas area, **C** cluster layout, **L** label over a node, **P** ports of a bodied component, **R** routing through notes or nodes, **S** sequence-style drift (not graph),
**I** the I10 floor under a declared nodesep, **K** the cloud container.

| # | file | type | failed invariants | margin at the start | cause | status | exception candidate |
|-|-|-|-|-|-|-|-|
| 1 | `ansforge/prescription` | class | area | area 1.95 (0.6-1.6) | area ratio 1.95 (1427 x 420 against 1046 x 294), two clusters: width of ours is larger, cause not isolated | remains (A) | ?: needs a cluster width probe (spec request 5) |
| 2 | `medcomdk/TestSimpleDiagram` | class | area | area 1.71 (0.6-1.6) | area ratio 1.71: three nested clusters with no links, left to right; ours 671 x 499 against 301 x 652 (unlinked members: arrangement inside a cluster) | remains (A) | ?: spec request 6 |
| 3 | `hl7-eu/overview` | description | cont | I7 x0, containment x1 | a node is inside a cluster in ours that the official draws outside (containment added); canvas 717 against 626 | remains (C) | ?: spec request 5 |
| 4 | `hl7ch/ext-resolution-conflict-elements` | class | I9 | I9 x1: overlap 12.0-12.0 px | label over a member box by 12 x 13 px in a diagram of 12 nested clusters; our canvas is 1261 x 811 against 1494 x 610 (cluster layout differs) | remains (C) | ?: spec request 5 |
| 5 | `uzinfocom-org/screening-model-en` | class | I8,I9,I6 | I8 x1: depth 31.7-31.7 px; I9 x2: overlap 22.7-22.7 px; I6 x2: 72.4 x 26.5, 72.4 x 9.0 | floating note N1 546 wide (with its pointer) overlaps two nodes (72 x 27 px) and edges and labels cross it; the oracle puts N1 elsewhere (17.5, 17.11) | remains (F) | N: spec request 4 |
| 6 | `uzinfocom-org/screening-model-ru` | class | I8,I9,I6 | I8 x1: depth 34.4-34.4 px; I9 x2: overlap 22.7-22.7 px; I6 x2: 72.4 x 26.5, 72.4 x 9.0 | as screening-model-en (706 wide) | remains (F) | N: spec request 4 |
| 7 | `uzinfocom-org/screening-model-uz` | class | I8,I9,I6 | I8 x1: depth 33.7-33.7 px; I9 x2: overlap 22.7-22.7 px; I6 x2: 72.4 x 26.5, 72.4 x 9.0 | as screening-model-en (652 wide) | remains (F) | N: spec request 4 |
| 8 | `IHE/ActorsAndTransactions` | description | dir | direction | linetype ortho with a hidden left link and a norank link: the oracle is top to bottom, ours left to right | remains (H) | N: spec request 2 |
| 9 | `IHE/actorDiagram` | description | area,dir | area 0.52 (0.6-1.6); direction | two links between one pair with hints right and up (and left and up): the oracle reads the pair as plain top to bottom, ours puts all three in one row; area 0.52 | remains (H) | N: spec request 1 |
| 10 | `IHE/actors-transactions-prescription` | description | rank | RANK x1: 390-390 px (tol 6) | hint links `-d-`, `-[hidden]r-` with long labels: same-rank pair 390 px apart, areas 0.78 | remains (H) | ?: spec request 2 |
| 11 | `IHE/interoperabilitymodel` | activity | area | area 0.53 (0.6-1.6) | legacy activity with `-[#c]r->[x]` and `-d->` hints: ours draws one row (1522 x 97 against 774 x 357), area 0.53 | remains (H) | N: spec request 10 |
| 12 | `IHE/state_transition_ihe_pharm_whitepaper_hospital` | activity | area | area 0.53 (0.6-1.6) | legacy activity with direction hints: area 0.53 (597 x 183 against 582 x 357) | remains (H) | N: spec request 10 |
| 13 | `tewhatuora/fhir-sdhr-resource-model` | class | I9 | I9 x2: overlap 5.1-59.7 px | edge labels over a member box by 60 and 5 px; canvas 1599 against 1516 (cluster layout) | remains (L) | ?: spec request 5 |
| 14 | `HL7Chile/seguridad-mhd-xroad` | description | I8,cont | I8 x3: depth 2.6-12.7 px; I7 x0, containment x2 | notes GMN34 and GMN37 are inside the consumer and provider clusters in ours (containment added) and edges cross them; the oracle draws them outside (17.9) | remains (N) | N: spec request 4 |
| 15 | `eabuenaventura/layers` | description | cont | I7 x0, containment x4 | three notes are inside clusters in ours (containment added x4); the file also needs wrapWidth 150 and left to right (1333, stalled) | remains (N) | N: spec request 4 |
| 16 | `frankoemig/base_model` | class | I8,I9 | I8 x1: depth 66.9-66.9 px; I9 x1: overlap 19.3-19.3 px | notes in clusters: edge through a note by 67 px and a label over a note by 19 px, the notes sit elsewhere (canvas 1853 against 1467) | remains (N) | N: spec request 4 |
| 17 | `hl7-eu/ehds-actors-usecases` | description | I8,cont | I8 x2: depth 6.5-10.2 px; I7 x0, containment x1 | a note is inside the cluster of its target in ours (containment added) and two edges cross notes (7 and 10 px) | remains (N) | N: spec request 4 |
| 18 | `hl7-eu/microbiology-workflow` | state | I8,I6 | I8 x1: depth 47.1-47.1 px; I6 x2: 100.5 x 51.6, 13.2 x 51.4 | three notes overlap each other (I6 100 x 52 px) and an edge crosses one (47 px) | remains (N) | N: spec request 4 |
| 19 | `medcomdk/fhir-henvisning-logisk-model` | class | I8,I9,I6,I7,dir | I8 x4: depth 6.0-78.5 px; I9 x3: overlap 6.0-57.4 px; I6 x1: 201.5 x 75.2; I7 x1, containment x0; direction | note GMN45 is 600 x 157 in ours (a pointer to a far target) and overlaps a node and a foreign cluster; undeclared direction read left to right against top to bottom | remains (N) | N: spec request 4 |
| 20 | `medizininformatik-initiative/MII-PRO-Terminologie-Vergleichsmatrix` | class | I8,I9,I6 | I8 x1: depth 61.9-61.9 px; I9 x2: overlap 23.6-195.3 px; I6 x3: 2.4 x 9.2, 94.5 x 145.1, 32.0 x 8.2 | notes overlap nodes (I6 94 x 145 px) and a 712 x 276 note is crossed by edges and labels: note placement in clusters | remains (N) | N: spec request 4 |
| 21 | `niccoreyes/layers` | description | cont | I7 x0, containment x4 | as eab-ph-core layers | remains (N) | N: spec request 4 |
| 22 | `uzinfocom-org/referral-states` | state | I8 | I8 x1: depth 47.8-47.8 px | an edge crosses a note GMN18 (48 px); the note sits on the rank below and right of its state (17.11) | remains (N) | N: spec request 4 |
| 23 | `FHIR/how_plantuml_is_used` | description | rank | RANK x1: 31-31 px (tol 6) | same-rank pair 31 px apart (19.3) | remains (O) | Y |
| 24 | `HL7-cz/elpBody-map-cs` | class | rank | RANK x1: 228-228 px (tol 6) | same-rank pair 228 px apart: order inside a rank (crossing tie-break, 19.3) | remains (O) | Y: 1352 list |
| 25 | `HL7/OrganizationAffiliationIHE3` | object | rank | RANK x1: 378-378 px (tol 6) | same-rank pair 378 px apart (19.3) | remains (O) | Y |
| 26 | `HL7/OrganizationAffiliationPharm` | description | rank | RANK x2: 86-171 px (tol 6) | two same-rank pairs 86 and 171 px apart (19.3) | remains (O) | Y |
| 27 | `HL7/PublicHealthPullFromHospitalStorage` | description | rank | RANK x1: 126-126 px (tol 6) | same-rank pair in clusters, 126 px apart (19.2, 19.3) | remains (O) | Y |
| 28 | `HL7/aeob` | description | rank | RANK x1: 74-74 px (tol 6) | same-rank pair 74 px apart (19.3) | remains (O) | Y |
| 29 | `HL7/data-modelIDCO` | class | rank | RANK x1: 87-87 px (tol 6) | same-rank pair 87 px apart: order (19.3) | remains (O) | Y |
| 30 | `HL7/datasources` | description | rank | RANK x2: 44-193 px (tol 6) | two same-rank pairs inside clusters, 44 and 193 px apart (19.2, 19.3) | remains (O) | Y |
| 31 | `HL7/document-overview` | description | rank | RANK x1: 72-72 px (tol 6) | same-rank pair 72 px apart (19.3) | remains (O) | Y: 1352 list |
| 32 | `HL7/links-overview` | description | rank | RANK x3: 92-292 px (tol 6) | three same-rank pairs 92 to 292 px apart (19.3) | remains (O) | Y: 1352 list |
| 33 | `HL7/relationships` | description | rank | RANK x4: 7-93 px (tol 6) | 243 nodes, nodesep 10: four same-rank pairs 7 to 93 px apart and I10 gaps of 7.5 to 12.5 (below the declared 10 less 1) | remains (O) | ?: spec request 8 |
| 34 | `HL7/state-diagram2` | state | rank | RANK x1: 122-122 px (tol 6) | same-rank pair 122 px apart (19.3) | remains (O) | Y |
| 35 | `TEHIK-EE/test123` | description | rank | RANK x1: 31-31 px (tol 6) | same-rank pair 31 px apart (19.3) | remains (O) | Y |
| 36 | `ansforge/donnees_admin` | object | rank | RANK x2: 46-550 px (tol 6) | two same-rank pairs 46 and 550 px apart, inside clusters (19.2, 19.3) | remains (O) | Y |
| 37 | `ansforge/mapping-mos` | description | rank | RANK x1: 114-114 px (tol 6) | same-rank pair 114 px apart (19.3) | remains (O) | Y |
| 38 | `frankoemig/bloodpressure_profile` | class | rank | RANK x1: 205-205 px (tol 6) | same-rank pair 205 px apart (19.3) | remains (O) | Y |
| 39 | `hl7-eu/CancerModel` | class | rank | RANK x2: 95-363 px (tol 6) | two same-rank pairs 95 and 363 px apart (19.3) | remains (O) | Y |
| 40 | `hl7-eu/IDEA4RC_ModelOverview` | object | rank,I8 | RANK x2: 72-493 px (tol 6); I8 x3: depth 4.2-12.1 px | two same-rank pairs and three edges through nodes (4 to 12 px); canvas 946 against 700 | remains (O) | Y after 7 |
| 41 | `hl7-eu/document-overview` | description | rank | RANK x1: 72-72 px (tol 6) | same-rank pair 72 px apart (19.3) | remains (O) | Y: 1352 list |
| 42 | `hl7-eu/links-overview` | description | rank | RANK x3: 93-292 px (tol 6) | three same-rank pairs 93 to 292 px apart (19.3) | remains (O) | Y: 1352 list |
| 43 | `hl7-eu/protect-child-model-overview` | class | rank | RANK x2: 76-130 px (tol 6) | two same-rank pairs inside clusters, 76 and 131 px apart (19.2 order inside a cluster, 19.3) | remains (O) | Y |
| 44 | `hl7ch/ig-dependencies` | description | rank | RANK x1: 51-51 px (tol 6) | same-rank pair 51 px apart (nodesep 40, ranksep 60) (19.3) | remains (O) | Y |
| 45 | `hl7dk/GatewayModel` | class | rank | RANK x1: 161-161 px (tol 6) | same-rank pair 161 px apart (19.3) | remains (O) | Y |
| 46 | `jembi/retrievalOfLabOrders` | description | rank | RANK x1: 439-439 px (tol 6) | same-rank pair 439 px apart in clusters (19.2, 19.3) | remains (O) | Y |
| 47 | `nuts-foundation/authorization-model-layer2` | class | rank | RANK x1: 61-61 px (tol 6) | same-rank pair 61 px apart (19.3) | remains (O) | Y |
| 48 | `nw-gmsa/RIE-component` | description | rank | RANK x1: 6-6 px (tol 6) | same-rank pair 6.04 px apart, 0.04 over the 6 px tolerance (accepted tolerance, decision 1320) | remains (O) | Y |
| 49 | `uzinfocom-org/blood-service-model-en` | class | rank,I9 | RANK x1: 94-94 px (tol 6); I9 x1: overlap 4.0-4.0 px | same-rank pair 94 px apart (19.3); the label overlap (4 px) is fixed | remains (O) | Y |
| 50 | `uzinfocom-org/blood-service-model-ru` | class | rank | RANK x1: 65-65 px (tol 6) | same-rank pair 65 px apart (19.3) | remains (O) | Y |
| 51 | `uzinfocom-org/blood-service-model-uz` | class | rank | RANK x1: 46-46 px (tol 6) | same-rank pair 46 px apart (19.3) | remains (O) | Y |
| 52 | `uzinfocom-org/forms-vol01-structure` | class | rank | RANK x1: 21-21 px (tol 6) | same-rank pair 21 px apart (19.3) | remains (O) | Y |
| 53 | `uzinfocom-org/forms-vol01-structure-ru` | class | rank | RANK x1: 28-28 px (tol 6) | same-rank pair 28 px apart (19.3) | remains (O) | Y |
| 54 | `HL7Austria/interaction_overview` | class | I8 | I8 x1: depth 3.8-3.8 px | port squares 26 px lower than the oracle in a bodied component, an edge crosses the neighbouring port (1358 D; R-C1 residual) | remains (P) | N: spec request 3 |
| 55 | `hl7-eu/IDEA4RC_DATAMODEL` | object | I8,I9 | I8 x4: depth 0.4-59.8 px; I9 x3: overlap 1.9-7.6 px | five edges through nodes (0.4 to 60 px) and a label over a node; our layout is 286 px wider than the official | remains (R) | N: spec request 7 |
| 56 | `medcomdk/fhir-henvisning-use-cases-claude` | description | pos | position drift | sequence-style participants: 18 position differences of 3.5 to 8.8 px (rule-based comparator); not a graph-layout cause | remains (S) | ?: spec request 9 |
| 57 | `bvdh/simplified-document-actors` | description | I10 | I10 x1: gap 10.0-10.0 (floor 17) | same-rank gap 10 under a declared nodesep 5 | fixed (I) | fixed |
| 58 | `bvdh/simplified-resource-actors` | description | I10 | I10 x8: gap 9.5-10.0 (floor 17) | six same-rank gaps 9.5 to 10 under a declared nodesep 5 | fixed (I) | fixed |
| 59 | `euridice-org/simplified-resource-actors` | description | I10 | I10 x8: gap 9.5-10.0 (floor 17) | six same-rank gaps 9.5 to 10 under a declared nodesep 5 | fixed (I) | fixed |
| 60 | `nuts-foundation/authorization-model-bridge` | class | I10 | I10 x3: gap 14.2-15.0 (floor 17) | three same-rank gaps of 14.2 to 15.0 under a declared nodesep 14 | fixed (I) | fixed |
| 61 | `RIVO-Noord/Functionaliteiten` | description | I7,cont | I7 x5, containment x5 | cloud container narrower than its members | fixed (K) | fixed |
| 62 | `RIVO-Noord/Zorgviewer-comp-1` | description | I7,cont | I7 x2, containment x2 | cloud container narrower than its members | fixed (K) | fixed |
| 63 | `jgsuess/architecture` | description | I7,cont | I7 x2, containment x2 | cloud container narrower than its members | fixed (K) | fixed |
| 64 | `ansforge/bloc_droits_sociaux_sante` | class | I9 | I9 x1: overlap 5.8-5.8 px | end label over a node, ours 5.8 px: label avoidance tried one other place | fixed (L) | fixed |
| 65 | `frankoemig/body_weight_profile` | class | I9 | I9 x1: overlap 6.4-6.4 px | end label over a node, ours 6.4 x 2.0 px | fixed (L) | fixed |
| 66 | `hl7-eu/infomodel` | class | I9 | I9 x1: overlap 6.4-6.4 px | end label over a node, ours 6.4 x 6.5 px | fixed (L) | fixed |
| 67 | `nuts-foundation/authorization-model-nictiz` | class | I9 | I9 x1: overlap 4.6-4.6 px | label over a note, ours 4.6 px | fixed (L) | fixed |
| 68 | `HL7/gfe_coordination` | description | I8 | I8 x1: depth 11.0-11.0 px | edge through the pointer of its own note (11 px) | fixed (R) | fixed |
| 69 | `HL7/relationships` | description | I8,I10 | I8 x1: depth 4.5-4.5 px; I10 x33: gap 7.5-13.5 (floor 17) | edges through nodes (nodesep 10) | fixed (R) | fixed |
| 70 | `medcomdk/henvisningsmodel` | class | I8 | I8 x5: depth 8.1-59.8 px | edges through notes (depth 6 to 60 px) | fixed (R) | fixed |
| 71 | `medcomdk/henvisningsmodel m organisationer` | class | I8,I9 | I8 x6: depth 2.8-84.5 px; I9 x1: overlap 4.6-4.6 px | edges through notes (depth 3 to 85 px) | fixed (R) | fixed |
| 72 | `uzinfocom-org/cancer-model-en` | class | I8,I9 | I8 x1: depth 32.3-32.3 px; I9 x1: overlap 34.1-34.1 px | edge and label through a floating note (32 px) | fixed (R) | fixed |
| 73 | `uzinfocom-org/cancer-model-ru` | class | I8,I9 | I8 x1: depth 34.5-34.5 px; I9 x1: overlap 34.1-34.1 px | edge and label through a floating note (34 px) | fixed (R) | fixed |
| 74 | `uzinfocom-org/cancer-model-uz` | class | I8,I9 | I8 x1: depth 34.3-34.3 px; I9 x1: overlap 34.1-34.1 px | edge and label through a floating note (34 px) | fixed (R) | fixed |

### 1.1 Summary by root cause

| code | cause | at the start | fixed | remain |
|-|-|-|-|-|
| O | order inside a rank (crossing tie-break 19.3; excluded, stalled in 1352) | 31 | 0 | 31 |
| N | notes in clusters, note placement and size (oracle choice, spec request 4) | 9 | 0 | 9 |
| H | hint and linetype reading, activity canvas (spec requests 1, 2, 10) | 5 | 0 | 5 |
| F | wide floating note with its pointer (spec request 4) | 3 | 0 | 3 |
| A | canvas area (spec requests 5, 6) | 2 | 0 | 2 |
| C | cluster layout (spec request 5) | 2 | 0 | 2 |
| P | ports of a bodied component (spec request 3) | 1 | 0 | 1 |
| S | sequence-style drift, not graph (spec request 9) | 1 | 0 | 1 |
| R | routing through notes or nodes | 8 | 7 | 1 (`IDEA4RC_DATAMODEL`, spec request 7) |
| L | label over a node | 5 | 4 | 1 (`fhir-sdhr-resource-model`, spec request 5) |
| I | I10 floor under a declared `nodesep` | 4 | 4 | 0 |
| K | cloud container narrower than its members | 3 | 3 | 0 |
| | **total** | **74** | **18** | **56** |

By tag (a file may have several), files carrying it at the start / among the files that still fail (a remaining file keeps its initial tags in this count, though a tag may be cleared inside it, e.g. the I9 of
`blood-service-model-en`): same rank or order 32 / 32, I8 20 / 13, I9 18 / 10, containment 8 / 5, I6 6 / 6, I10 5 / 0, area 5 / 5, I7 4 / 1, direction 3 / 3.
Remaining by type: description 24, class 23, object 4, state 3, activity 2.

## 2. What was fixed, and why it is derived and not tuned

**I10: the floor from a declared `nodesep` (4 files; 1358 owner point 1).** The oracle's same-rank gap is the declared `nodesep` (spec 7: `nodesep` for N >= 1), so a diagram with `skinparam nodesep 14` or `5` has gaps
of 14 or 5 in the official image as well, below the constant 17, and the comparator flagged ours for a distance the oracle also keeps. Rule (`LayoutUnit.gapFloor`): the floor is `min(17, nodesep - 1)` when `nodesep` is declared
at 1 or more (last declaration wins, comments ignored), otherwise 17; the 1 px is the same slack that gives 17 from the default 18. It is scaled by the layout unit as before. A stricter floor for `nodesep` above 18 was
**deliberately not adopted**: 17 already holds for every such corpus file and a higher floor would add failures for no evidence. Files: `bvdh` and `euridice-org` `simplified-*-actors` (nodesep 5), `authorization-model-bridge` (14);
`ehrsfm relationships` (nodesep 10) clears I10, its I8 was routing. The unit test `LayoutUnitTest.aDeclaredNodesepLowersTheGapFloor` covers it. Not a tolerance chase: no file-specific number, the floor follows a declared input.

**Cloud container (3 files).** The cloud outline of a container was the shape of a node of the box size (its curve extent is smaller than the control-point hull), so members stuck out and I7 and containment failed. `Shapes.cloudContainer` scales
the same control points so the curve extent spans the box (description.md 4.3). Files: `Functionaliteiten`, `Zorgviewer-comp-1`, `jgsuess/architecture`; five feature snapshots re-approved.

**Edges and labels against notes and nodes (11 files).**
- The router saw a note as its body box only; the drawn note reaches its pointer tip. `LayeredLayoutEngine` now keeps two obstacle sets, the node boxes and the same with each placed note (and each floating note joined to one partner,
  `LayoutGraph.pointers`) extended to its pointer tip. Detours (`repair`) keep using the real boxes (an experiment putting the extended boxes inside `repair` gained 2 and lost 2 files: the naive detours left the canvas).
- When the detours still cross an extended box, the edge is replaced by the shortest way round the nearby boxes (corners of the boxes grown by 5, Dijkstra over at most 48 boxes), then clipped to the ends as before.
- `repair` skipped a segment whose start lay in the 6 px halo of a node; it now skips only when the point is in the real box.
- Labels: a label moves along the edge and to either side to the first place that keeps 4 px from every node (and note with pointer); end labels also try the other side and further along. Files: `gfe_coordination`, both `henvisningsmodel`,
  three `cancer-model-*`, `ehrsfm relationships` (R); `bloc_droits_sociaux_sante`, `body_weight_profile`, `infomodel`, `authorization-model-nictiz` (L).
- 34 feature snapshots re-approved; each is still T1 and T2 against the stored official output, `LAY-23/i-wide-note` goes from one T2 issue to none. Unit test `SpecConstantsTest.anEdgeKeepsClearOfTheNoteAndItsPointer` (fails without the fallback).

D15 stall rule: one honest attempt each for I8 routing (the experiment above, then the fallback), I9 (the label search), containment and I6/I7 for notes (not derivable, see spec request 4), direction (not derivable, requests 1 and 2), the area bound (requests 5 and 6).
No file-specific constant. No file went from pass to fail.

## 3. Spec requests (need an oracle observation; specification session)

1. **Two links between one pair with a right hint and an up hint** (`IHE/actorDiagram`): the oracle reads the pair as plain top to bottom, ours draws one row (area 0.52). Probe: `A -right-> B` and `A -up-> B` together, with and without a third node; record the rank direction and which hint wins.
2. **Direction under `linetype ortho` with hidden and `norank` links** (`IHE/ActorsAndTransactions`, `IHE/actors-transactions-prescription`): the oracle stays top to bottom where ours turns left to right; the second also has a same-rank pair 390 px apart. Probe: `-[hidden]left-`, `-[norank]-` and `-d-` with long labels under `linetype ortho`.
3. **Ports of a bodied component** (`HL7Austria/interaction_overview`): the port squares sit 26 px lower in ours and an edge touches the neighbouring port (I8 3.8 px). Probe: a component with a body, two ports on the left, one edge to each, in left to right and top to bottom; record the square's offset from the title and the rank gap to the ports.
4. **Notes in clusters, floating notes and pointer size** (12 files: `screening-model-en/ru/uz`, `base_model`, `fhir-henvisning-logisk-model`, `MII-PRO-Terminologie-Vergleichsmatrix`, `seguridad-mhd-xroad`, both `layers`, `ehds-actors-usecases`, `microbiology-workflow`, `referral-states`).
   Probe: (a) a note linked to a node inside a cluster, record whether the note is in or outside the cluster; (b) a floating note linked to a far node (the note box and pointer; ours makes 546 to 706 wide notes); (c) two notes on one target in a cluster; (d) a note on a state on a rank below.
5. **Cluster layout and canvas width** (`ansforge/prescription` area 1.95, `hl7-eu/overview` containment, `ext-resolution-conflict-elements` 12 nested clusters, `fhir-sdhr-resource-model`): ours is wider or places a member in a cluster the oracle draws outside. Probe: two sibling clusters with cross edges, a node linked into a cluster from outside, three levels of nesting; record cluster widths against the member widths.
6. **Unlinked members inside a cluster, left to right** (`medcomdk/TestSimpleDiagram`, area 1.71): ours 671 x 499 against 301 x 652. Probe: three nested clusters with no links, with and without `left to right direction`; record how unlinked members are arranged.
7. **Edge routing and width of a large object diagram** (`hl7-eu/IDEA4RC_DATAMODEL`, also `IDEA4RC_ModelOverview` once ordering is settled): our layout is 286 px wider and five edges cross nodes. Probe: an object diagram with fan-in to one object and edges that skip a rank, record the rank of the sources and the edge paths.
8. **A very wide graph with a small `nodesep`** (`phrsfm-ig/.../relationships`, 243 nodes, nodesep 10): I10 gaps of 7.5 to 12.5 against a declared 10 less 1. Probe: 40 same-rank nodes with `nodesep 10` and edges of mixed span; record the smallest gap in the official image (is it exactly the declared value for every pair, or does the oracle squeeze below it).
9. **Participant positions in a description file that looks like a sequence** (`medcomdk/fhir-henvisning-use-cases-claude`, 18 differences of 3.5 to 8.8 px): not a graph cause; a rule-based probe on the participant spacing with long labels and `participant ... as`.
10. **Legacy activity with direction hints** (`IHE/interoperabilitymodel`, `IHE/state_transition_ihe_pharm_whitepaper_hospital`, area 0.53): `-[#c]r->[x]` and `-d->` hints; ours draws one row. Probe: `(*) -right-> "A"` followed by `-down->` mixed on one chain; record the rank assignment.

## 4. Candidate exceptions (for the owners; this record writes no exceptions.md entry)

Under 1348 section 2 an exception is a file whose oracle result we cannot derive from specs and observations, or whose cause is outside this project. Of the 56 files that remain:

- **30 candidates, rank and order (O)**: the crossing tie-break (19.3) is not derivable from the stored output; the 1352 list of document-overview and links-overview (5 files) is already settled. `IDEA4RC_ModelOverview` has an extra I8 (spec request 7), so it is "after 7".
  `RIE-component` is 0.04 px over the 6 px same-rank tolerance (see owner point 2).
- **18 not candidates yet, derivable once an observation exists**: requests 4 (12 files), 10 (2), 1, 2, 3, 7 (one each).
- **8 undecided, need the observation first**: requests 5 (3 files and `ansforge/prescription`), 2 (`actors-transactions-prescription`), 6, 8, 9.

## 5. Owner points

1. The exceptions list (section 4): confirm the 30 order files as accepted failures, so the baseline can name them.
2. `nw-gmsa/RIE-component` fails the same-rank check by 0.04 px (6.04 against the 6 px tolerance): widen the tolerance (a decision on the comparator, not on layout) or accept the file.
3. `phrsfm relationships` (request 8) is one file with 243 nodes: if the oracle is shown to squeeze below `nodesep`, the I10 floor needs a second rule; until then it stays a failure of ours.
4. A stricter I10 floor for `nodesep` above 18 was considered and not adopted (section 2).
