# 1325 Same-rank engine: soft flat edges, creation-order ranks, straight edges, one grid across containers

Date: 2026-12-03. Session type: IMPLEMENTATION (no oracle run; stored official output only). Work: M5, release bar D15.
Implements the fix list of decision 1320 (spec `docs/spec/graph-layout.md` section 16; probes `testdata/features/layout/LAY-18`
to `LAY-22`). Reference: Gansner, Koutsofios, North, Vo (1993), the layered-drawing paper already cited by decision 0500.

## What changed (all in `org.hl7.fhir.uml.layout`)

1. **Ranking** (`Ranking`, `LevelLayout`). Same-rank edges are no longer merged in statement order. A flat edge is a directed
   constraint of minimum length 0, a directed edge of length L has minimum L - 1 (hints per spec 16.1); the rank is the
   network-simplex optimum of the total length, and a balanced node takes the feasible rank with the fewest nodes, then the
   median rounded up (the fewest-nodes part is ours, see spec 16.1: the median alone broke `bloc_identification`).
   Parallel edges collapse per unordered pair (any flat wins, else the longest). Directed edges decide the cycle removal;
   flat edges and flat edges touching a container are added afterwards, in statement order, and a later one that would close
   a cycle is dropped (reported as "same-rank constraint not honoured"). Notes stay strict same-rank merges.
2. **Order** (`Ordering`). Initial order by creation order, dummy nodes just after the node above; crossing removal sweeps
   only the real-node layers and re-derives the dummy layers (raised T2 by about 15 files over sweeping all layers);
   hints and flat edges insert in statement order, a plain flat edge with a lone tail goes before its head's block.
3. **Straight edges** (`Positioning.optimise`): after the Brandes-Koepf and pull passes, the node-placement network simplex
   of Gansner et al. on an auxiliary graph (one node per edge segment; weights 1, 2 and 8 for real-real, real-dummy and
   dummy-dummy segments), kept only when its cost is not above the previous result, then a weighted-median centring.
   Bounded: size cap 6000 nodes plus segments and a 1.5 s sub-deadline (`Deadline.within`), so decisions 1201/1210 hold.
   A 500-node, 748-edge layout rose from about 70 ms to about 600 ms; the 4000-node hostile test is unchanged (degrades at
   its deadline).
4. **One rank grid across containers** (`LayeredLayoutEngine`, `LevelLayout`): a cluster aligns on the member a flat or
   left/right edge reaches (`LevelLayout.anchor`), so containers hang lower when needed (LAY-21 all pass).
5. **Band tops** are rounded to the nearest pixel instead of floored (exact node y matches 1974 to 2699, tiers unchanged).

## Result (corpus, 1681 files, tiers T0 / T1 / T2 / T3)

| Family | Before | After |
|---|---|---|
| CLASS (484) | 484 / 445 / 387 / 484 | 484 / 445 / **427** / 484 |
| DESCRIPTION (248) | 245 / 216 / 191 / 245 | 245 / 216 / **204** / 245 |
| ACTIVITY (53) | 53 / 52 / 33 / 53 | 53 / 52 / **34** / 53 |
| STATE (15) | 15 / 11 / 11 / 15 | 15 / 11 / **12** / 15 |
| all other families | unchanged | unchanged |
| **Total** | 1678 / 1604 / 1430 / 1678 | 1678 / 1604 / **1485** / 1678 |

59 files gained T2, 4 lost it. Probes: 751 fidelity blocks, 743 clean; LAY-19, 20, 21, 22 and 29 of 34 LAY-18 blocks pass
every invariant. `ours/` snapshots of 251 files were rewritten (`-Dconformance.approve`); they follow from the new ranks,
orders and x positions of every layered family and were reviewed as a set against the probe and corpus scores (no T0
change anywhere).

## Accepted regressions (baseline edited, ratchet `--force`)

Net +55 T2; four files lose T2. None has a layout fix that moved the scorecard; each is a candidate for the next
round, none is a reason to hold the 59 gains (D15):

- `HL7/fhir-registry-protocols-ig/.../journeymap.plantuml`: the file has `scale 2/3`, which the description family does not
  apply at all (area ratio 2.15). It passed T2 by luck before; the cause is a missing feature (COM-05 for the description
  family), not layout. Recommended fix: apply `scale` in the description renderer.
- `ansforge/.../bloc_droits_sociaux_sante.plantuml`, `tewhatuora/fhir-sdhr/.../fhir-sdhr-resource-model.plantuml`,
  `hl7-eu/medtechlabel-wp2-im/.../infomodel.plantuml`: an end label (I9) now lands over a neighbouring node because the rank
  rows differ by a tie (`infomodel`: the oracle has 8 ranks, we 6; `spare`/`manual` tie placement) or by 1 px.
- Probe `PRE-12-local-library`: the T2 floor of the preproc probes goes 35 to 34 (spec 16.9): the oracle keeps the two nodes
  of `a -[hidden]R- b` plus two directed edges on two ranks, the collapse rule puts them on one.

## Stalled causes (D15, two attempts or no gain)

- LAY-18/q, y, z, zc (spec 16.9, the oracle puts the first hub on the second's rank at +1 total length) and k (a right hint
  0.1 px off): listed in `LayoutFidelityTest.PENDING` by block id; every other block passes, so a regression anywhere else fails.
- Fix 6 (gap floor for labelled flat edges; side-note separation) only as far as the band rounding.
- The axis question below.

## Open question for the owners (D16, nothing changed)

The comparator infers the rank axis from link geometry (bias above 1.3, tolerance 6 px). 273 of 331 files the survey calls
"left-to-right" do not contain `left to right direction`; the spec (16.7) shows 59 of the 81 same-rank failures were that
artifact. The engine now matches the oracle for the cases with the real direction; whether the comparator should take the
source direction is the owners' decision.

## Tests

`SpecConstantsTest` (hub on the lowest-rank partner, parallel collapse, creation-order ranks, centred chain),
`LayoutPropertiesTest` (parallel pairs skipped when one of them is flat), `LayoutFidelityTest` (`-Dfidelity.pending=1`,
`-Dfidelity.ranks=1|boxes`, `-Dfidelity.debug=<block>` print the pending blocks and rank/box diffs).
