# 1363 Graph rules of spec rounds 3A and 3B: implementation

Date: 2026-12-04. Implementation session (specs, feature cases and stored official output only; the oracle was not run). Inputs: [1361](1361-spec-round-3a.md), [1362](1362-spec-round-3b.md), graph-layout.md 20 (both sections). Status words follow D15.

## Result

| Tier | Before | After |
|---|---|---|
| T0 | 1699 | 1699 |
| T1 | 1691 | 1691 |
| T2 | 1607 | **1616** |
| T3 | 1699 | 1699 |

Graph T2 702 of 758 to **711**: class and object 457 to 459 of 484, description 224 to 229 of 248, state 12 of 15 (unchanged), legacy activity 9 to 11 of 11. Rule-based T2 864 of 900 (unchanged). **Nine files gained, none lost**:
`seguridad-mhd-xroad`, `actorDiagram`, `ActorsAndTransactions`, `interoperabilitymodel`, `state_transition_ihe_pharm_whitepaper_hospital`, `eab-ph-core/layers`, `niccoreyes/layers`, `ext-resolution-conflict-elements`, `TestSimpleDiagram`.
The committed baseline moved forward in the same commits (T2 1614 after the cycle and note rules, 1615, 1616).

## Commits

| Commit | Rule | Gain |
|---|---|---|
| `fc4a6008` | the round 3A/3B probes registered with `ours/` snapshots and restated floors | none (green with and without the corpus) |
| `95228253` | **R-D1** one DFS over all links, flat ones included (roots in creation order, out-edges in statement order, a reversed edge keeps its length); **R-D2** the parallel pair collapses per diagram type (longest in description, state, legacy activity; a flat one wins in class and object); `linetype ortho` and `norank` change nothing. Legacy activity rows come from the same ranking (`LinkRanks`) | `actorDiagram`, `ActorsAndTransactions`, `interoperabilitymodel`, `hospital` |
| `cbe26628` | **R-N1** a note is in a container only when written inside its block | `seguridad-mhd-xroad`, 2 `layers` |
| `f6d50ba8` | braced empty rectangles are siblings on one rank (`NodeSpec.solo`); a left-to-right component with one port is 67 high | `TestSimpleDiagram` |
| `572c76ac` | **C2** (width part): a cluster reached by a link from outside has `16 + nodesep` more room left of its members | `ext-resolution-conflict-elements` |

## Rules not implemented, with the evidence (D15: one honest attempt each)

1. **C1, reversed member order inside a cluster.** Built two ways: reversing the layer insertion order inside components (no effect on any probe or corpus file) and reversing whole components of a level (the entry list, which is what `order-cluster-pairs` shows). The second gained `ext-resolution-conflict-elements` (also gained by C2) and `TestSimpleDiagram`, and cost `IHE/pharm-mm/dependencies` unless the note of R-N3 sat on the right, which in turn flipped the inferred direction (bias 1.37 against 0.39 in the official output). With the left side the two `layers` files fail again. Net not positive: **not applied**. Also: the claim of graph-layout.md 20.1 about unlinked classes is too broad (the official `order-cluster-unlinked-3` is `n1 n2` over `n3`): corrected in the spec.
2. **R-N2 and R-N3** (a floating note's first row, the far-left or right placement of an outside-declared note): which side the oracle chooses is not derived (it depends on a link reaching the cluster from outside only in some files); the vertical slot is not derived either.
3. **C2, the rest**: the outside node centred on the anchor needs a per-member x offset in the positioning (it has none; also the cause of the 26 px offset of the ports in `CMP-09-port-label-side-lr`), and the gap between the outside node and the cluster top is 8 in the oracle and 44 in ours (`anchor-head` is 36 px taller). The anchor as a real node was not built: an unlinked anchor would be a grid cell, and a linked one needs the member offset. `ansforge/prescription` stays at area 2.04.
4. **C3** (tall note raises the rank): already true for `rank-note-tall` (139 x 168 against 138 x 168); `rank-note-in-cluster` differs only by the C2 gap.
5. **C4** (nodesep floor): already met (gaps in the three `LAY-41` trees are `nodesep` to `nodesep + 1`; `phrsfm relationships` minimum 9.636 with nodesep 10). That file fails on four I3 pairs, a wide-tree compaction (a child 100 px from where the parent's centre puts it).
6. **1361 rule 5** (cross-axis position of ports) not attempted: it needs the same member offset as item 3.
7. LAY-50 `lo-*` and `interoperabilitymodel` DFS order beyond the cases gained; the actor-only `-right->` block type (3 LAY-50 blocks); `actors-transactions-prescription` (the inferred direction and a same-rank pair); the LTR port label side and TB ports beyond the heights (`CMP-09`: 0 of 9 exact).
8. Left-to-right ports: the engine keeps its reversal of the port order (removing it loses `ELGA-e-Diagnose/interaction_overview`).

## Still-failing graph T2 files by cause (47 in the last merge)

- **O, crossing tie-break (about 31):** `elpBody-map-cs`, `data-modelIDCO`, `CancerModel`, `protect-child-model-overview`, `bloodpressure_profile`, `GatewayModel`, `authorization-model-layer2`, `blood-service-model-en/ru/uz`, `forms-vol01-structure(-ru)`, `how_plantuml_is_used`, `test123`, `aeob`, `datasources`, `PublicHealthPullFromHospitalStorage`, `OrganizationAffiliationPharm`, `OrganizationAffiliationIHE3`, `document-overview` and `links-overview` (uv-lab-rep, laboratory), `mapping-mos`, `ig-dependencies`, `retrievalOfLabOrders`, `RIE-component`, `donnees_admin`, `IDEA4RC_ModelOverview`, `state-diagram2`, `phrsfm relationships` (compaction).
- **N, notes (9):** `screening-model-en/ru/uz`, `base_model`, `fhir-henvisning-logisk-model`, `MII-PRO-Terminologie-Vergleichsmatrix`, `ehds-actors-usecases`, `microbiology-workflow`, `referral-states`.
- **A and C, cluster layout (3):** `ansforge/prescription` (area), `gravitate-health/overview` (containment), `fhir-sdhr-resource-model` (I9).
- **P, ports (1):** `ELGA-e-Medikation/interaction_overview`.
- **R (1):** `IDEA4RC_DATAMODEL` (I8, the rank-axis edge margin 5 against 8 and the order).
- **H (1):** `actors-transactions-prescription`.

## Owner points

- The C1/R-N3 trade needs a decision: apply C1 and accept the loss of `IHE/pharm-mm/dependencies` (the oracle itself draws that file with violations), or keep the current state. A probe for the side of an outside-declared note with a link into the cluster would settle R-N3.
- A per-member x offset in `LevelLayout` positioning is the common prerequisite of C2 (centre on the anchor), of 1361 rule 5 and of the ports offset; it is the next structural item.
