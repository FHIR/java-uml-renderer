# 1320 Same-rank constraints: spec, diagnosis of our engine, and the fix order for M5

Date: 2026-12-03. Session type: SPEC (oracle run, no library code, no Maven). Work: M5 long tail, release bar D15.
Evidence: `docs/spec/graph-layout.md` section 16; probes `testdata/features/layout/LAY-18` to `LAY-22` (official output
stored); the stored corpus run of 2026-12-03 (`org.hl7.fhir.uml.conformance/target/conformance`, copied to `scratch/`)
and the committed baseline. Clean-room: every statement comes from probes we wrote and from stored output; our own
`org.hl7.fhir.uml.layout` was read as our code; the single outside reference is the 1993 layered-drawing paper already
cited by decision 0500.

## Decisions taken

1. **The target for ranks is the soft model of graph-layout.md 16.1**, not "same-rank edges merge nodes". Each edge is a
   minimum-length constraint from its left operand to its right operand (0 for L = 1 and for `-left-`/`-right-`, L - 1
   otherwise, `-left-` and `-up-` read the other way); the rank assignment is a feasible one with the smallest total edge
   length; ties take the median of the tied range rounded up. It fits 24 of the 28 feasible LAY-18 blocks the fit check could read (the oracle is
   never infeasible); the four misfits (16.9) are recorded as known differences, not targets.
2. **Parallel edges collapse** per unordered pair before ranking (16.3): any flat edge makes the pair flat, otherwise the
   longest wins; `[norank]` is ignored for ranking.
3. **Order inside a rank starts from node creation order** (16.5); the earlier statement in section 10 ("edge order") is
   withdrawn.
4. **Same rank across containers is global** (16.6). The 0500 deviation "each cluster is its own rank grid" is the cause
   of 26 failing files; it stays a deviation until fix 4 below is attempted.
5. **No tolerance or definition is changed** (D16). Section 16.7 reports that the comparator's rank axis (bias > 1.3)
   disagrees with the source for 273 of 750 graph files and that 59 of the 81 same-rank failures are only that; the
   decision whether to pass the source direction into T2 is the owners'. Evidence for it: with the real direction the
   check fails 76 files instead of 78 (my re-implementation), 31 in both, 47 only today, 45 only then, and the 45 are
   real (hub conflicts, cross-container).
6. **Probe cases are checked in without `ours/` snapshots**, because the Maven owner approves them
   (`./mvnw verify -Dconformance.approve`). `LayoutFidelityTest` gets a `PENDING` list (folder prefixes of LAY-18 to LAY-22)
   so that the new probes are not counted as new violations until the engine matches them; the implementation session
   removes a prefix when its probes pass. This is the only code touched.

## Diagnosis: what in our engine produces each mismatch

Measured on the engine as built (jar of 2026-12-03, run on the probe sources) against the same 28 feasible LAY-18
blocks: ours violates a minimum length in 15, is feasible but not optimal in 2, optimal in 11.

| # | Behaviour of ours | Where | Seen in |
|---|---|---|---|
| A | A flat edge merges its two items into one group **in statement order**; the first partner of a hub wins, later ones are dropped when a directed path joins the groups (`Ranking.compute` step 2 and the path search, lines 65 to 131; `LevelLayout.run` puts L = 1 edges and left/right hints into `sA`/`sB`, lines 200 to 227) | `Ranking.java`, `LevelLayout.java` | LAY-18/a to k, m, o, w, zb: hub on the wrong partner (62 px in ten HL7-cz `Head-map` files) |
| B | Parallel edges are not combined: `P -- A` plus a flat edge between P and A keeps the directed edge and **drops** the flat one (a path already joins them), so the rank gap stays | `LevelLayout.run` lines 179 to 228 (each `LevelEdge` classified alone), `LayeredLayoutEngine` edge assembly lines 268 to 305 | LAY-22/a to o, p to zd; 8 files of "main direction only" (all links flat in the oracle), most of the 26 HL7-cz files |
| C | Ties go to the earliest rank (network simplex result as is) | `NetworkSimplex.rank`, no tie pass | LAY-18/u, x, za, zd, zf |
| D | Initial order in a rank is a depth-first walk in **edge order**, not creation order | `Ordering.initial()` lines 55 to 100 (`g.downs` is in edge order) | LAY-19/a to g, i, k; changes which child sits under which parent |
| E | A removable crossing survives the sweeps: LAY-19/j (P2, P1 declared, P1 - X, P2 - X, P2 - Y) ends with P2 P1 / X Y (one crossing) where P1 P2 / X Y has none | `Ordering.sweep`/`barycenter` on the doubled layers (check why the best order is not improved; may be a tie rule) | LAY-19/j |
| F | Each cluster is ranked on its own and then placed as one box; a flat edge or hint between members of two clusters constrains only the clusters, not the member rows | `LayeredLayoutEngine` bottom-up levels (lines 229 to 336), decision 0500 design 1 | LAY-21/c, d, f, g, i; 26 files; BatchAnalysis and Stability (package-to-package edges, ours much taller) |
| G | x coordinates are the median of four Brandes-Koepf alignments, which gives compromise positions between several neighbours and never a parent exactly over one child; the oracle aligns edges exactly | `Positioning` (`combine`, `pull`) | LAY-20/g, i, j, m; 140 corpus edges straight in the oracle only; 59 files fail only because of this under the comparator's axis |
| H | A note beside its node with gap 0.0 (nodesep 18 in the oracle), and flat labelled edges 15 to 16.6 px apart (floor 17) | `LevelLayout` flat label extras (lines 302 to 309) and the note separation; note placement in the class/object builders | 14 files of "node gap only" (8 with a `GMN` note) |

Not rank constraints and not in this list: edges through nodes (34 files with the labels, containment and overlap), canvas
area only (9), no SVG (5). They belong to routing, containers and the renderers.

## Ranked fixes for the implementation session

Gate every step with `./mvnw verify` and the corpus run (`UML_CORPUS_DIR=... ./mvnw verify`, then
`merge_scorecards.py`); the ratchet must not drop a file. Probe fit check: a brute-force evaluation of the LAY-18 and
LAY-22 blocks (minimise total length over ranks 0..6 under the minimum lengths of 16.1, compare the oracle and our ranks
as sets of optimal solutions) was how the model was verified; make it a unit test in `SpecConstantsTest` style
(sources parsed with the `LayoutFidelityTest` reader, official ranks from the SVG).

1. **Parallel-edge collapse** (B). In `LayoutGraph`/`LayeredLayoutEngine` edge assembly (or the start of
   `LevelLayout.run`), group edges by unordered node pair at their level: flat if any is flat, else the longest
   minimum length; keep every edge for drawing and routing. Files: `LevelLayout.java`, `LayeredLayoutEngine.java`.
   Expected: the 8 "all links flat" direction files and most of the 26 HL7-cz files move; smallest change, do it first.
2. **Soft flat edges** (A, C). Replace group merging for L = 1 edges and `-left-`/`-right-` hints by directed edges with
   minimum length 0 (left hints reversed) in the network simplex; cycle removal as now; keep strict merging only for notes
   on a side (they are not edges). After the simplex, apply the tie rule (median of the cost-neutral range, rounded
   up) per node. Files: `Ranking.java` (remove the path search and the quotient step), `NetworkSimplex.java` (a tie pass),
   `LevelLayout.java` (stop filling `sA`/`sB` for edges; the order-insertion list `inserts` stays, it already checks
   `rank[x] == rank[y]` after ranking). Expected: the hub family (10 files), `-r-` and `-left-` conflicts
   (patient-monitoring, pharm-mm overall-model, bloodpressure), medicosocial `-`, 20 "real" same-rank files in all, with
   fix 1 about 36 files. Update `SpecConstantsTest` rows that assumed merging (same-rank drag LAY-02/s, hint cycles);
   LAY-02/s must still give A on B's rank (it is a tie: median rounded up).
3. **Creation order and crossing removal** (D, E). `Ordering.initial()`: per layer, real vertices sorted by their
   creation index (the item slot, which `LayeredLayoutEngine` already keeps in declaration order); dummies at the
   position of the nearer upper neighbour; sweeps then only on strict improvement. Find why LAY-19/j keeps its crossing.
   Files: `Ordering.java`, `Layers.java`. Expected: removes the creation-order mismatches that put the wrong child under a
   parent (sarcoma and the other `-->` fans), and is a precondition of fix 5.
4. **Cross-container rows** (F). Minimum change: after the bottom-up layouts, for each flat edge or left/right hint
   between members of two sibling clusters at one level, shift the second cluster along the rank axis by whole rank
   pitches so the two members share a row, then recompute the shared band; this reproduces LAY-21/c, d, f, g, i, which have
   equal paddings. A ranking over all nodes with clusters as rank spans (compound layout) is the proper fix and was
   rejected in 0500; reconsider only if the shift fails on the corpus. Files: `LayeredLayoutEngine.java`,
   `LevelLayout.java`. Expected: up to 26 files (with fixes 1 and 2); BatchAnalysis and Stability need the global grid.
   D15 stall rule applies: stop and report if the shift regresses files.
5. **Straight edges** (G). Replace the median combination in `Positioning` by minimising the weighted sum of horizontal
   edge lengths (real-real 1, real-dummy 2, dummy-dummy 8) under the separations, as a network simplex on an auxiliary
   graph (the existing `NetworkSimplex` can carry it); a vertex solution puts parents exactly over one child (LAY-20/m).
   Files: `Positioning.java`, `NetworkSimplex.java`. Success measure: of the oracle's exactly vertical edges (492 in the
   2,883 consecutive-rank edges of the cluster-free TB corpus files) ours straight in at least 90%, ours-only
   vertical edges (110) fewer. Largest risk: positions of the 596 files that pass T2 move; gate on the ratchet. Do this
   last, or not at all if the owners pass the source direction to T2 (decision 5 above), in which case it only matters
   for appearance.
6. **Gap floor** (H). `LevelLayout` (flat labelled edges: gap = nodesep + label width + 4.2, section 7) and the
   side-note separation (nodesep, not 0); `GMN` notes the oracle places on another row (LAY-14, CLS-21) are builder
   issues. Expected: up to 14 "node gap only" files.

## Open questions for the owners

- Pass the source direction (or `left to right direction` found by the parser) into the T2 graph check instead of the
  link-extent bias? Without it 59 files stay red unless fix 5 reproduces the oracle's straight edges nearly exactly.
- Is LAY-18/q, y, z, zc (hub-to-hub flat edge honoured at the expense of the other hub edges) worth a rule? It costs
  4 probe blocks and no corpus file that was identified.
- The new probe blocks need `ours/` snapshots: run `./mvnw verify -Dconformance.approve` once, and review that only
  `LAY-18` to `LAY-22` change.
