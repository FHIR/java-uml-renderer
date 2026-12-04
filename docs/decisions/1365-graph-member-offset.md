# 1365 Graph layout: the per-member cross-axis offset, and what it did to the stalled causes of 1363

Date: 2026-12-04. Implementation session (specs, feature cases and stored official output only; the oracle was not run). Inputs: [1363](1363-graph-rules-implementation.md) (the stalled list and its owner points), [1361](1361-spec-round-3a.md) rules 4 and 5, [1362](1362-spec-round-3b.md) rule C2, graph-layout.md 20.2 to 20.4. Status words follow D15 (one bounded attempt per cause).

## Result

| Tier | Before | After |
|---|---|---|
| T0 | 1699 | 1699 |
| T1 | 1692 | 1692 |
| T2 | 1616 | **1620** |
| T3 | 1699 | 1699 |

Graph T2 711 to **715** of 758: class and object 459 to 460 of 484, description 229 to 232 of 248, state 12 of 15 and legacy activity 11 of 11 (unchanged). Rule-based T2 864 of 900 (unchanged). **Four files gained, none lost:** `HL7Austria/ELGA-e-Medikation-R4/interaction_overview`, `HL7/fhir-saner/PublicHealthPullFromHospitalStorage`, `hl7-eu/imaging-r4/ehds-actors-usecases`, `nw-gmsa/RIE-component`. The baseline moved forward in the same commit. `./mvnw verify` is green with and without the corpus; the huge-input budget tests of `LayoutPropertiesTest` are as fast as before (the offsets are stored only for segments that have one, so a graph without clusters pays nothing).

## Commit

| Commit | Change | Gain |
|---|---|---|
| `f33baed1` | the attach-offset mechanism, its use for members and anchors, the rank-gap rule for an anchored cluster, unit tests, `ours/` snapshots of 156 blocks re-approved | the four files above |

## The mechanism (step 1)

A cluster is one column of vertices in the layered graph, and its vertex x is the centre of its box. Edges to a member therefore met the box centre, not the member. Now:

- `Layers.edge(upper, lower, upperAt, lowerAt)` stores, per segment, the offsets at which the ends attach; the segment is straight when `x[upper] + upperAt == x[lower] + lowerAt`. Only the first and last segment of an edge chain carry one (the dummies in between are at 0); the chain segments of a column keep weight 1000 and no offset.
- `Positioning`: the exact placement (the network simplex of the auxiliary graph) carries the offset as the minimum lengths of the two arcs of the segment node (`lv - lu = shift`), the cost function and the two median passes (`pull`, `centre`) use the shifted positions. The first placement (Brandes and Köpf) does not know the offsets; it only seeds the exact placement, which is kept when it costs no more, and a graph too large for the exact placement (6000 vertices and segments) or an expired deadline falls back to the unshifted result (degraded, as before).
- `LevelLayout.LevelEdge.atU` / `atV` carry the offsets; `LayeredLayoutEngine.attachX` computes them from the child level that has already been laid out: the centre of the member relative to the cluster's centre (`pads[c][1] + x - width/2`, recursively for nested clusters), or for an edge that ends at the cluster itself its anchor, 24 from the box edge (graph-layout.md 20.2).
- Hidden hint edges of notes use the same offsets, so a `top of` / `bottom of` note is centred over its member.

Tests (`SpecConstantsTest`): a segment with offsets is straight at the offsets (`Positioning` on a hand-built `Layers`), `R --> A` puts `R` over the member `A` (LAY-40 `anchor-member-out`), `R --> P` puts `R` over the anchor (`anchor-head`).

## Uses (step 2)

- **(a) C2, the rest: done.** The outside node is centred on the anchor (within 0.5 px of the official `R`). The gap: a cluster that a link reaches from outside but whose members are an unranked grid was one plain item (box 36 away from the node above, members 43 further: 79); it now takes part in the gap rule like a ranked cluster (`LevelLayout.anchored`): the box is 8 below the node above, the members 51 (`anchor-head`, `-tail`, `-single`, `-three`, `-chain-inside`, `-both-ways`, `-two-in`: row distances equal the official ones). **Not matched:** the whole picture of an anchored cluster is off by 8 px in y: the oracle draws the node above it at y 4 (`anchor-head`: ours 12) and the cluster below a node at y 12 (`anchor-tail`: ours 4); the same cluster without a link is at y 4 in both (`anchor-none`); the cause is not derived; `anchor-label` is 10 px taller between node and cluster; the member order inside the cluster (C1, 1363 item 1) is unchanged. `ansforge/prescription` stays failing (its width is 1495 against 1046: the notes and the order, not the anchor).
- **(b) 1361 rule 5, the side of an outside-declared note of a member: stalled, reverted.** Built as "right of the cluster when a link from outside enters it, else left of it" in two predicates (any link with one end in the cluster; only links whose head is inside). Both lose the two `layers` files (`eab-ph-core`, `niccoreyes`: GMN120 is far left although its cluster is the head of a link, as the cluster of GMN117 that the oracle draws on the right) and gain nothing; a predicate that separates the two is not derivable from what is stored (graph-layout.md 20.4 now says so). The named files fail on other causes: `MII-PRO` (`top of calculatable_pattern`: the note's pointer crosses `loinc_pattern` because ours puts `calculatable` left of `variant`, the official has it in the middle: the order inside a rank), `screening-model-en/ru/uz` (N1 in the middle of a column between nodes: crossing order), `fhir-henvisning-logisk-model` (main direction differs, ours left to right, plus order). The code was reverted; nothing of it remains.
- **(c) LTR ports: done as far as offsets go.** `ELGA-e-Medikation` `interaction_overview` passes T2 (the edges end over the port squares). `CMP-09-port-label-side-lr` stays 0 of 7 exact: its 23 to 26 px offset is a cross-axis extent matter (the oracle's port node is as tall as its label above the square, so the cluster and the interfaces start 26 lower), not an attach offset.
- Tried and removed without evidence: the anchor of a cluster nested in the item that a link reaches (no probe, no corpus file changes).

## Still-failing graph T2 files (43, by cause)

Counts from the last run; the issue text is the comparator's.

- **O: crossing order / rank pairs, 30 files, each failing only on `same rank in official, not in ours` (1 to 4 pairs):** `OrganizationAffiliationIHE3`, `donnees_admin` (2), `state-diagram2`, `elpBody-map-cs`, `bloodpressure_profile`, `base_model`, `blood-service-model-en/ru/uz`, `forms-vol01-structure(-ru)`, `data-modelIDCO`, `protect-child-model-overview` (2), `CancerModel` (2), `authorization-model-layer2`, `GatewayModel`, `ig-dependencies`, `retrievalOfLabOrders`, `actors-transactions-prescription`, `aeob`, `OrganizationAffiliationPharm` (2), `phrsfm relationships` (4), `uv-lab-rep` and `laboratory` `links-overview` (3 each) and `document-overview`, `datasources`, `test123`, `how_plantuml_is_used`, `mapping-mos`. Evidence: no invariant is broken, only the pair that the oracle puts on one rank (the tie-break of 19.3, the comparator and the tie-break are out of scope by instruction).
- **N, order beside notes, 4 files (I6, I8, I9 with a note):** `screening-model-en/ru/uz` (N1 between `Condition` and `VitalSigns`, four issues each), `MII-PRO-Terminologie-Vergleichsmatrix` (3). Blocked by the order inside a rank, see (b).
- **N/D, 1 file:** `fhir-henvisning-logisk-model` (main direction left to right against top to bottom, notes over nodes, I6/I7/I8/I9: 9 issues).
- **N, state notes, 2 files:** `microbiology-workflow` (I6 two note pairs, I8), `referral-states` (I8: a note between `completed` and `revoked`).
- **R (rank-axis edge margin and order):** `IDEA4RC_DATAMODEL` (I8 x4, I9), `IDEA4RC_ModelOverview` (I8 x3, two rank pairs).
- **A, area:** `ansforge/prescription` (canvas area 1.91 against the 0.60 to 1.60 window: the width is 1495 against 1046; the official puts the notes of two cluster members right of the clusters and the first note in the top row).
- **C, containment:** `gravitate-health/overview` (`Data sources > Data sources.documents` added).
- **I9:** `fhir-sdhr-resource-model` (four labels over `allergyintolerance`, a node inside a label's route).
- **T, text position:** `fhir-henvisning-use-cases-claude` (its second image: three section titles 5 px off; a plain-theme text offset, not a layout cause).

## Stalled, with evidence

1. **R-N3 side predicate**: above, (b).
2. **C1, reversed member order inside a cluster**, unchanged from 1363 (net not positive without the R-N3 side).
3. **The 8 px difference of the top margin of a diagram with an anchored cluster** and **the `anchor-label` gap**: single probe families, not derived.
4. **Port node extent (`CMP-09`)**: the port node as tall as its label.

## Owner points

- A probe that decides R-N3: an outside-declared note of a member whose cluster is the *head* of a link from outside, in a diagram with at least two clusters side by side (the `layers` shape), with the oracle's x for the note; the existing LAY-53 probes have one cluster.
- The oracle's top margin of a diagram with an anchored cluster (`anchor-head` y 4 for the node, `anchor-tail` y 12 for the cluster, `anchor-none` y 4 for the cluster): what moves the picture by 8.
- Exceptions: the 30 files of cause O, the IDEA4RC pair and the order-blocked note files are candidates for `exceptions.md`; the other eleven are individually listed above.
- Integration (`org.hl7.fhir.core`, `fhir-ig-publisher`) is untouched (D14).
