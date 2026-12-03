# 0500 Layered graph layout engine

Date: 2026-12-02. Work packages: WP-3.2 (core), 3.3 (routing), 3.4 (labels and notes), 3.6 (clusters). Evidence:
`docs/spec/graph-layout.md`, `class.md`, `description.md` section 5, and the stored official output of the layout,
class and object probes (the oracle was never run). Decision D2 (own engine behind an interface) is still provisional;
this is the engine it asks for. Package `org.hl7.fhir.uml.layout`, JDK only, knows nothing about UML.

## Interface (the contract with WP-3.7 and later)

- `LayoutGraph.builder()`: `node(NodeSpec)` (id, size in the drawing's frame, `NodeShape` RECTANGLE / ELLIPSE /
  DIAMOND for clipping, cluster id), `cluster(ClusterSpec)` (id, parent, padding top/left/right/bottom, minimum size),
  `edge(EdgeSpec)` (from, to, `minLength` = dashes minus one, `Hint`, hidden, label / tail label / head label sizes,
  tail and head insets for arrowheads), `note(NoteSpec)` (an existing node attached LEFT / RIGHT / TOP / BOTTOM of a
  node or cluster). Edge ends may be clusters. Declaration order (nodes and clusters share one sequence) and edge
  order are significant. Bad input is repaired and listed in `LayoutGraph.issues()`.
- `LayoutOptions`: direction, `nodeSep` (18), `rankSep` (36; the engine uses `max(rankSep, 8)`), time budget (the
  caller passes `Limits.layoutBudget()`), canvas margins for nodes (6, 12, 16, 16) and clusters (14, 4, 8, 24).
- `LayoutEngine.layout(graph, options)` returns `LayoutResult`: canvas size, node and cluster boxes, an `EdgeRoute`
  per edge (cubic Bezier path from `from` to `to`, outline points `tailPoint`/`headPoint`, label boxes; empty for a
  hidden edge), the rank of each node within its cluster, issues, and a `degraded` flag. It never throws.

The class session maps `-` to `minLength 0`, `--` to 1, and so on, `[hidden]` to `hidden`, direction words to `Hint`,
packages to clusters (padding top = title height rule of class.md / description.md 5.3), notes to nodes plus
`NoteSpec`, and `note on link` to an edge label of the note's size.

## Design

1. **Clusters bottom-up.** Each cluster level (the top level and every cluster) is an independent layered layout of
   its direct members; a child cluster is one box (its own layout plus padding, whole pixels). An edge belongs to the
   level where its ends meet (lowest common cluster) and constrains the members of that level that contain its ends.
   Positions are then assigned top-down. This gives containment and disjoint sibling clusters by construction
   (invariant I7) and matches the spec's "the layout engine treats the cluster as a box with these margins" (section
   8). It replaces the compound-graph method of Sander/Forster, which needs border dummies per rank.
2. **Ranking** (per level): depth-first cycle removal in declaration and edge order (Gansner et al. 1993); same-rank
   constraints (`minLength 0`, LEFT, RIGHT, side notes) merge items into groups in source order unless a directed path
   already joins them (then they are dropped and reported, as LAY-02/w shows the reference does); network simplex on
   the groups with subtree-balance cut values. Each connected component starts at rank 0 and all components share one
   rank grid (section 6).
3. **Ordering units.** LEFT/RIGHT hints, one-dash edges and side notes insert the target immediately beside the
   source, so later statements end up nearer the source: `C -right-> E1,E2,E3` gives C E3 E2 E1 and `A - B, A - C,
   A - D` gives A D C B (sections 4.2 and 10). The resulting chains are ordering units that stay contiguous.
4. **Doubled layers.** Rank r is layer 2r; odd layers hold edge dummies and label dummies, so labels get room in the
   rank gap and neighbouring labels and edges do not collide.
5. **Ordering:** a depth-first initial order (sources first, declaration and edge order), barycenter sweeps up and
   down with a transpose pass, best order kept, accumulator-tree crossing count (Barth, Jünger, Mutzel).
6. **Coordinates:** Brandes-Köpf alignment (type-1 conflicts, four alignments, median combination); compaction is a
   longest-path placement of the block graph instead of the paper's class shifting; then separations are enforced,
   a median pull straightens edges inside the free space, and real boxes snap to whole pixels.
7. **Vertical:** a rank is as tall as its tallest member; nodes centred on the rank line; gap = `max(ranksep, 8)`, or
   `max(ranksep, 16) + 3.7 + label height` with a label, or 8 next to a rank holding only clusters; an empty rank
   (dummies only) is 1 high, which gives the spec's `+ (ranksep + 1)` per extra rank. Positions are floored, which
   reproduces 55 / 70 / 85 for one, two and three label lines.
8. **Unlinked items** (no edge or note anywhere) go in a `ceil(sqrt(N))`-column grid right of the components,
   columns centre-aligned, cells `nodesep` by `ranksep` apart.
9. **Routing:** the polyline through the edge's dummy points, ends clipped to the end shapes, detours inserted
   around nodes it would cross (box inflated by 6, at most 48 repairs per edge), smoothed into a Catmull-Rom spline
   converted to cubic Beziers; if the smooth curve touches a node the straight segments are used. A two-point edge is
   one Bezier with controls at one and two thirds, as the reference draws it. Parallel edges are separated by the
   dummy spacing (12.3, LAY-12/f). Self loops are a bump on the right (above in LR), 18.3 wide, nested loops wider;
   space is reserved beside the node. Same-rank edges are straight between neighbours and an arc above the rank
   otherwise (the rank moves down 13 per nesting level, LAY-03/e, i). An edge between a cluster and its own member
   ends on the cluster's nearest side.
10. **Labels:** an edge label sits 2 right of its dummy in the middle of the gap (above the line in LR); a flat edge's
    label is centred above the line and widens the gap by `width + 4.2`; end labels sit 2 off the outline and 2 beside
    the edge, on the side opposite the edge label (sections 11.1, 11.2). A label box that overlaps a node is moved to
    the other side or along the rank axis when that clears it.
11. **Direction:** left-to-right is computed top-to-bottom with every size transposed, then transposed back; hint
    words keep their meaning under the transposition (graph-layout.md 4.2), components are stacked last-declared on
    top (section 2).
12. **Canvas:** each item kind has its own margins (nodes and labels 6 / 12 / 16 / 16, clusters 14 / 4 / 8 / 24);
    the offset is the largest needed by any item (whole pixels), the size the largest extent plus margin, and the
    drawn ink of edges stays inside.
13. **Bounds:** the deadline is polled in network simplex, tight-tree growth, same-rank path checks, ordering sweeps
    and route repair; when it expires each step returns its current (always valid) state and the result is marked
    `degraded`. A dummy budget (400,000) turns longer edges into direct ones. Recursion is avoided (iterative DFS),
    hash maps are used for lookups only, and an unexpected exception yields a grid fallback with an issue.

## Deviations from the spec and why

| Spec | Engine | Why |
|---|---|---|
| Cluster drawn at x 14, y 4 while nodes start at 6, 12 and a node above a cluster at y 4 (LAY-10/d) | Per-kind canvas margins; nodes always at least 6 / 12 from the edge | The reference's offset rule for mixed node/cluster extremes is not understood; T2 judges invariants, not positions |
| Rank grid shared across cluster borders (LAY-10/d, o) | Each cluster is its own rank grid | Bottom-up clusters (design 1); cross-container constraints are weak in the reference too (section 4.3: 23.5% of hints lost) |
| Hint cycle loses the second statement (LAY-03/z) | Loses the statement that closes the cycle (matches LAY-03/e, not /z) | The rule is not understood (section 15); listed as a known difference in `LayoutFidelityTest` |
| Cycle removal order | Depth-first in declaration order | Reproduces the reference's rank count on the 10 to 100 node random probes exactly; on random-200 it gives 38 ranks against 32 (canvas area 1.8). A greedy feedback-arc-set (Eades, Lin, Smyth) was tried and was further from the reference |
| Siblings of one-dash fans reversed, right hints first-declared farthest | Same, through insertion | — |
| Label baseline offsets (32.6, 13.8, ...) | Label boxes; the renderer derives baselines from the box | The engine knows sizes, not fonts |
| Arc canvas growth 13 per arc | 13 per nesting level of arcs over one rank | Same on the probes; nesting rule is our generalisation |

## Verification

- `SpecConstantsTest` (core): pitch 84, same-rank gap 18, `+37` per empty rank, label gap 55, `nodesep`/`ranksep`
  rules, LR, every hint, right-hint order, same-rank drag and back-edge loss, hidden edges, the unlinked grid column
  counts, component placement, cluster padding and canvas (LAY-10/h exactly), cluster gap 8, self loop, notes,
  parallel edges.
- `LayoutPropertiesTest` (core): 60 generated graphs (5 to 64 nodes, nested clusters, all edge kinds, labels) with no
  overlap, full containment, every down/up/length constraint held and every same-rank or side constraint held or
  reported; under 2% edges through nodes (4 of 2,616) and no label over a node; LR containment; byte-identical
  results on repeated and rebuilt graphs; 500 nodes and 750 edges in about 100 ms; a 4,000-node graph stops at a
  300 ms budget (about 0.6 s) with a degraded result; hostile input (NaN sizes, duplicate ids, cluster cycles,
  400-deep nesting, unknown references, hint cycles) never throws.
- `LayoutFidelityTest` (conformance): the probe sources of `testdata/features/{layout,class,object}` are read with a
  small test-only reader, node, label, note and title sizes are taken from the official SVG, and the result is judged
  with `GraphInvariants` against the official drawing: 640 of 643 readable blocks have no new violation; the three
  known ones are LAY-03/z (above), LAY-17/random-200 (above) and CLS-28/r (handwritten outlines give the reader wrong
  sizes). 205 blocks use syntax the reader does not cover (generics, URLs, `note on link`, floating notes, member
  notes, empty packages); they are skipped, not failed.
- `CorpusLayoutSweepTest` (opt-in, `-Dcorpus.official=<dir>`): graphs are rebuilt from the 744 class, description and
  state SVGs of the corpus alone (sizes, clusters by qualified name, rank distances and directions read off the
  official drawing, link texts as labels). 633 have no new violation, none falls back, the slowest takes 6 ms. The
  rest: canvas area (92 files, mostly object maps with row-anchored edges, LAY-15, and state diagrams whose composite
  states are both node and cluster), same rank across containers (16), edges through nodes (4). Main direction is not
  judged there because it cannot be known without the source.

## Gaps and follow-ups

- Ports and row-anchored edges (LAY-15) and state-diagram composites (a node that is also a cluster) are not modelled.
- `note on link` is an edge label of note size; floating notes linked by `..` are ordinary nodes and edges for the
  caller to build.
- Edge-label placement is the dummy rule only; a label on a long bent edge in a dense fan is not optimised.
- The graph checker is standalone; wiring it into `ModelComparator`'s T2 (per-invariant counts in `diff/*.json`) and
  revising the 2 px same-rank tolerance (decision 0003 revision note) belong with the first real class scorecard
  (WP-3.8/3.10), when our SVGs exist.
- Brandes-Köpf class shifting is not implemented; layouts of wide graphs may be wider than the reference.
