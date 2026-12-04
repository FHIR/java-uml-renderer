# 1361 Spec round 3A: cycle breaking, ports, notes in clusters, legacy activity hints

Date: 2026-12-04. Spec session (oracle 1.2026.10, smetana; stored official output first). Answers requests 1, 2, 3, 4 and 10 of [1360](1360-graph-invariant-triage.md) section 3. The rules are in
[graph-layout.md](../spec/graph-layout.md) section 20 (20.1 to 20.5); this record keeps the decisions and the stalls. A second spec session (3B, decision 1362) works the other requests in the
same checkout; probe numbers `LAY-50` to `LAY-55` are mine.

## A. What was decided

| # | Decision | Status |
|-|-|-|
| D1 | Cycles are broken by **one DFS over all edges, flat ones included**; roots in creation order, out-edges in statement order; a reversed edge keeps its length; flat edges stay weak preferences. Parallel edges of a pair collapse to the longest in DESCRIPTION and STATE and to flat if any is flat in the CLASS family (20.1). | pinned |
| D2 | `linetype ortho` and `norank` do not change a rank (20.1, LAY-51). Requests 1 and 2 are the same cause (D1). | pinned |
| D3 | Legacy activity `"A" -r->[x] "B"` is ranked like D1; `state_transition_..._hospital` is explained by it; `interoperabilitymodel` is not (20.2). | 1 pinned, 1 stalled |
| D4 | Ports of a bodied component: height `67` for one port, `42 (n - 1) + 36` for `n >= 2`; vertical position by the median interval rule, minus 6 (20.3). The x gap and TB are not derived. | LTR pinned, TB partial |
| D5 | A note is a member of a cluster **iff written inside its block**, in class and description diagrams alike (R-N1). Inside notes are ordinary cluster nodes in the first row when floating (R-N2). Outside notes of a member are root-level nodes whose side depends on an outside anchor (R-N3). | R-N1, R-N2 pinned; R-N3 partial |

## B. Probes (`testdata/features/common/`, with stored official output)

`LAY-50-pair-hints-and-cycles` (146 blocks: pair hints, cycles, triangles, chains, loops, class/agent/state pair kinds), `LAY-51-ortho-and-norank` (13), `LAY-52-legacy-activity-hints` (4), `LAY-53-note-cluster-membership` (96),
`LAY-54-note-floating-in-cluster` (12), `LAY-55-note-cluster-left-to-right` (32). They have no `ours/` snapshots: `CommonProbesSuiteTest` compares every `case.puml` under `common/` with an `ours/` folder
and keeps floors of 16 case files (T1 13, T2 13), so the implementation session that registers them must run `-Dconformance.approve` and raise or restate the floors (nothing was built in this session). Known
differences from the oracle are expected in LAY-50 (class pair rule and ranking), LAY-53/54/55 (notes in clusters).

The 8100 renderings of subsets of the 13 `interoperabilitymodel` links (scratch, 4869 distinct) were used for 20.2 only and are not kept.

## C. Stalled, with evidence (D15)

- **`IHE/pharm-mm/interoperabilitymodel`** (request 10): D1 fits 94.6 % of 4869 subsets of its links but not the full set; hypotheses tried, one attempt each: out-edges ordered by hint class, by length, by head index, reversed;
  roots by degree; incremental insertion in six edge orders; a greedy feedback arc set. The remaining cause is the unknown visit order of the oracle's DFS for this shape (a cycle of two flat edges and one length-1 closing edge in which the length-1 edge is kept). Not derivable.
- **Vertical place of a note in a column or rank** (`screening-model-*`, `referral-states`, `microbiology-workflow`, `seguridad-mhd-xroad`, `ehds-actors-usecases`, `fhir-henvisning-logisk-model`, `MII-PRO`): the crossing order of 19.3.
- **Far left or right of the cluster for an outside-declared note** in a diagram where the anchor reaches the cluster through other ranks (`layers` GMN120 is far left although the cluster has outside links): 19.3; the two clean cases are in 20.4.
- **Port x gap** (`interaction_overview` 55.9): one observation, not derivable. TB ports: not measured.

## D. Corrections to earlier text

- graph-layout.md 17.9 said that an outside-declared note is drawn left of the cluster whatever side was written and that description diagrams put the note in the target's container; 20.4 refines the first (right of the cluster when an outside node is linked to it, the CLS-28/o case) and
  corrects the second (R-N1).
- The survey of notes of 1360 row N counted notes whose bounding box **including the pointer** is inside a cluster as inside; the note body, as written in the source, decides (20.4).

## E. Expected gain, ranked (T2 files, not promised)

1. D1/D2 (requests 1, 2, 10): `actorDiagram`, `ActorsAndTransactions`, `actors-transactions-prescription`, `state_transition_..._hospital`: up to 4.
2. R-N1 for description: `seguridad-mhd-xroad`, the `layers` copies, `ehds-actors-usecases`: containment errors only; up to 4 to 6 files depending on the remaining errors.
3. R-N2: `base_model` (partial).
4. Ports LTR: `interaction_overview` (1, not guaranteed).
5. R-N3/R-N4: `MII-PRO`, `screening-model-*` (3), `fhir-henvisning-logisk-model`: need 19.3.
