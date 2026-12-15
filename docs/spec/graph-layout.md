# Graph layout: observable behaviour

Status: sections 0 to 15 measured 2026-12-02, section 16 (same-rank constraint semantics, rank order, alignment, and the
T2 failure analysis) and section 17 (note placement, order, pointer, unlinked nodes) measured 2026-12-03, all on the pinned oracle (PlantUML 1.2026.10, `!pragma layout smetana`, SANDBOX profile,
SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-3.1. This describes what the output
looks like and which constraints it honours, not how the reference tool computes it. Clean-room: every statement comes
from probes we wrote (`testdata/features/layout/`, `class/`, `object/`), from the stored corpus output, and from the
public language documentation used only as a list of feature names.

Related: [class.md](class.md) and [object.md](object.md) (what is drawn inside the boxes and at the edge ends),
[defaults.md](defaults.md) (palette, fonts), [oracle-svg-structure.md](oracle-svg-structure.md) (markers),
[../decisions/0003-comparator-tolerances.md](../decisions/0003-comparator-tolerances.md) (tolerances). The T2 bar for
the graph family is invariants only (plan section 5); this document is the list of those invariants and the numbers an
implementation can fit to.

## 0. Conventions

- Lengths are SVG user units as in the oracle output. A probe is cited as `LAY-nn/x`: folder
  `testdata/features/layout/LAY-nn-<slug>/`, block `x-...` of `case.puml`, output `official/<block>.svg`. `CLS-nn/x`
  and `OBJ-nn/x` are the same for `class/` and `object/`. A letter alone cites the block whose name starts with it.
- "Rank" is a row of nodes at the same distance along the main direction. In a top-to-bottom (TB) diagram a rank is a
  row (same centre y); in left-to-right (LTR) it is a column. "Rank gap" is the clear distance between the nearest edges
  of two consecutive ranks; "pitch" is the distance between their top edges when all nodes are 48 high.
- "Node" is the first `rect` of a `g class="entity"` (notes and lollipops use their path bounding box). Box `x`, `y`
  are usually whole numbers (the layout works in whole pixels, widths come from text and are fractional).
- Numbers for text widths are for the probe machine's sans-serif (defaults.md section 2). Node boxes in the probes are
  mostly `class X` (height 48, width 36 to 60); spacings below do not depend on the size.
- "Exact" means every probe agrees to within 0.01 (the integer positions, usually). Other fits state a residual.
- All probes declare their classes first (a bare `A --> B` makes a sequence diagram, SEQ-04). Declaring the classes first
  or leaving them implicit gives the same layout (LAY-01/m versus the same graph with implicit names, spot-checked).

## 1. Method and what was run

- Every case was rendered with `tools/oracle/run features`. Measurements are from `official/*.svg`: node boxes,
  cluster paths, link paths (cubic Beziers; the end points and the control polygon were used), label `text` positions.
- Corpus statistics (section 11) use the 800 CLASS, DESCRIPTION, STATE and ACTIVITY (graph form) files of
  `testdata/corpus/official/` and, for source-derived statistics, the 721 of them that have a single `@startuml` and no
  `!include` (so the source line is the one rendered). Scripts were scratch Python and are not committed; the T2
  numbers in 11.1 come from the project's own comparator run oracle against oracle.
- Same-machine determinism: 14 of 14 randomly chosen corpus class and component files re-rendered byte-identical
  (after masking the random gradient, filter and clip ids); LAY-16 blocks `a`, `b`, `d` (a comment between edges) and
  `e`, `f` (duplicate blocks in one file) are pairwise identical. Declaration and edge order matter: LAY-16/c (same graph,
  edges listed in reverse) differs. Section 10 lists the order rules.

## 2. Main direction

| Source | Result | Probe |
|---|---|---|
| (nothing) | Ranks run top to bottom; first-declared nodes at the left of a rank | LAY-01/b, LAY-05/c |
| `left to right direction` | Ranks run left to right; rank gap is horizontal | LAY-05/a |
| The same line after some nodes or edges | Same as at the top | LAY-05/j |
| `top to bottom direction` | Same as default | LAY-05/f |
| `skinparam rankdir LR` | **No effect** (stays top to bottom) | LAY-05/i |

LTR consequences (all LAY-05 and LAY-03/l unless noted):

- A fan-out `R --> A`, `R --> B`, `R --> C` puts the targets in one column, first declared at the **top** (LAY-05/b).
- Unconnected components are stacked with the **last declared on top** (LAY-02/m: `E --- F` above `C --> D` above
  `A -> B`). In TB they run left to right in declaration order (LAY-01/g).
- Rank gap and node gap swap axes: gap along x is the rank gap (default 36), gap along y is the node gap (default 18).
  Nodes in a column are centred on the rank's centre line, so a tall node does not move its neighbours' centres
  (LAY-05/k: A 114 high, B 48 high, centres equal).
- Direction hints rotate by a quarter turn, section 4.2.

## 3. Rank distance from arrow length

An arrow is a run of `-` (or `.`) with optional ends. Its **length** L is the total number of `-` or `.` characters of
the body, counting both sides of a direction word or `[hidden]` (so `-up->` has L = 2, `--up-->` has L = 4), excluding
head and tail glyphs.

| L | Effect on the target node (TB, default) | Probe |
|---|---|---|
| 1 (`->`, `-`, `.>`, `<-`, `*-`, `<|-`) | **Same rank**, to the right of the source (LAY-02/a: B at x=66, gap 18). Undirected `-` and `.` behave the same (LAY-02/j) | LAY-02/a, r, j |
| 2 (`-->`, `--`, `..>`, `<|--`, ...) | Next rank | LAY-02/b |
| L >= 2 | `L - 1` ranks below the source | LAY-02/b to e |
| L >= 2 with `<` or an end glyph on the left (`<---`, `*---`) | Same: the left operand is above the right one | LAY-02/l |

- Positions (probes with a single edge): pitch 84 for L = 2, then +37 per extra rank: 121, 158, 195 (LAY-02/b to e).
  The extra rank is empty, and an empty rank adds `ranksep + 1` (37 at the default) instead of a full node height
  plus gap. In a diagram where other components put nodes in those ranks, the pitch is the full 84 per rank
  (LAY-02/i, j, p: `...>` and `---` pitch 168 when other edges occupy rank 1); that is, **all connected components share
  one rank grid** and a rank is as tall as its tallest node.
- Direction is left operand to right operand, whichever way the arrowhead points: `A <-- B` puts A above B (LAY-02/l).
- The length is read from the dash count, never from the end glyphs: `<|--` and `-->` and `*--` and `..|>` all have L = 2
  (CLS-09, all 52 rows: pitch 84 for every two-dash form).
- Section 16 refines this: a single-dash edge is a **preference with a floor**, not an equality, and several rules about
  conflicting and parallel edges are in 16.1 to 16.4. The rest of this section stays true for non-conflicting graphs.
- A same-rank edge (`A - B`) is a constraint the layout **drags other nodes to satisfy**: with `X --> A`, `X --> Y`,
  `Y --> B`, `A - B`, node A is pulled two ranks below X so that it shares B's rank (LAY-02/s). It is not a soft hint.
  It also holds against a cycle (LAY-02/u: P - Q - R in one row, edge R-P drawn as a bow above the row) and for a fan
  (LAY-02/v: A with three same-rank partners; order along the row is C, D reversed, section 10).
- Two same-rank edges plus a down edge: `A - B`, `A --> C`, `B --> D` gives two rows (LAY-02/x).
- A back edge in a chain (`A --> B --> C`, `C - A`) cannot be honoured and C is simply placed below (LAY-02/w).
- The oracle is not perfectly consistent: in the corpus 66% of single-dash edges between two nodes of the same
  container end up on one centre line within 2 px (80% within 6 px); the rest are on different ranks (section 11.2).
  The comparator must therefore derive "forced same rank" from the **official output**, as the plan says.
- Corpus: 96.9% of plain `-->` edges (1,924 of 1,986, no clusters or same container) point down; 57 point up
  (cycle reversal) and 5 are flat.

## 4. Direction hints

### 4.1 Syntax accepted

All forms below are accepted and no probe produced an error (LAY-03, LAY-04, CLS-16):

- Words `up`, `down`, `left`, `right` and the initials `u`, `d`, `l`, `r`; case-insensitive (`-UP->`, `-Down->`,
  LAY-03/o). Placed inside the body: `-up->`, `-up-`, `.left.>`, `-u-`.
- A hint with a style: `-right[#red]->` and `-[#blue]right->` both work (LAY-03/n); `-[#green]down->`, `-down[#green]->`
  (CLS-16/i, j); `-[dashed]right->` (CLS-16/t).
- Hint plus ends: `<|-up-`, `*-up-`, `o-down-`, `<-up-` (LAY-03/g, m).
- Dash counts on either side of the word add to the length (section 3): `--up-` and `-up--` both have L = 3 and put the
  target two ranks away (LAY-03/u to y).

### 4.2 Meaning

`X -dir- Y` places **Y** (the right operand) in direction `dir` from **X** (the left operand), whichever way the arrow
points (`A <-up- B` puts B above A, LAY-03/g; `A -up- B` puts B above A, LAY-03/c).

| Hint | TB diagram | LTR diagram (`left to right direction`) | Probe |
|---|---|---|---|
| `up` | Y one or more ranks above X | Y left of X (an earlier rank) | LAY-03/a; LAY-03/l |
| `down` | Y below X | Y right of X | same |
| `left` | Y on X's rank, left of X | Y above X (same column) | same |
| `right` | Y on X's rank, right of X | Y below X | same |

- `left` and `right` put both nodes on one rank at gap 18 (LAY-03/d: B at 66 = 48 + 18), regardless of length:
  `A -right-- B` and `A -right- B` are the same (matrix of 4 by 3 forms run during this work; LAY-03/d, i).
- `up` and `down` follow the length rule: `-up-` is one rank, `--up-` and `-up--` two, `--up--` three
  (LAY-03/u to x). A `down` with L = 3 is two ranks (LAY-03/y: B at 133, pitch 121).
- `X -up-> Y` and `Y -down-> X` give the same picture (LAY-03/t).
- Other edges still apply: `A --> B`, `A --> C`, `B -right-> C` gives B and C one rank, A above both (LAY-03/p).
- Several hints from one node: the targets fill the row on that side with the **first declared farthest from the
  source**: `C -right-> E1,E2,E3` gives C, E3, E2, E1 from left to right (LAY-03/i); `A -left-> B`, `A -left-> C` gives
  B, C, A (LAY-03/q).
- Conflicting hints (a cycle of `right` hints): two are honoured and the one that closes the cycle is drawn as an arc
  against the hint, `A -right-> B`, `B -right-> C`, `C -right-> A` gives A B C with the last edge bowed (LAY-03/e).
  Which edge of the cycle loses depends on order (LAY-03/z: C->A, B->C, A->B gives C A B, so the **second** statement
  lost). The comparator's own rule (derive constraints from the official output) covers this.
- Opposite hints on the same pair (`A -right-> B`, `B -left-> A`) are consistent and give one row (LAY-03/r).

### 4.3 Oracle compliance

On the 721 source-checkable corpus files, 663 hints (`up`, `down`, `left`, `right`, not hidden, not self edges) could be
matched to two entities (a further 265 could not, mostly through aliases):

| Where | Hints | Not honoured |
|---|---:|---:|
| Diagram without containers | 439 | 3 (0.7%) |
| Both ends in the same container | 41 | 1 (2.4%) |
| Ends in different containers | 183 | 43 (23.5%) |

Honouring was tested by the centre relation of section 4.2 (LTR rotation applied; comment lines removed). The
violations without containers are two `-right->` between nodes that ended up in different rows and one `-left->`.
Inside a container the hint is nearly always kept; across container borders it is regularly lost (the 43 include
`<-left-` pairs where the target ends up on the other side). So **cross-container hints are a weak constraint** and the
comparator must not require them unless the official output has them.

## 5. Hidden edges

- `-[hidden]->`, `-[hidden]-`, `-[hidden]right->`, `-right[hidden]->`, `.[hidden].`, `.[hidden].>`,
  `-[hidden]up->` are all accepted (LAY-04/a, b, e, g, k, l).
- A hidden edge is **not in the SVG** at all: no `g class="link"` (LAY-04/c: only A to B and C to D are present).
- It constrains the layout exactly like a visible edge of the same length: `A --> B`, `C --> D`, `B -[hidden]-> C` gives
  a four-node column (LAY-04/c); `-[hidden]right->` puts the nodes on one rank at gap 18 (LAY-04/b); `-[hidden]left->`
  and `-[hidden]up->` mirror (LAY-04/e, k).
- Length follows section 3 with `[hidden]` contributing no dashes: `-[hidden]-` (L = 2) is one rank (LAY-04/o),
  `-[hidden]--` and `--[hidden]-` (L = 3) two ranks (LAY-04/p, r), `--[hidden]--` (L = 4) three (LAY-04/q). A
  hidden `-[hidden]->` beside a visible `-->` between the same nodes draws only the visible one and changes nothing
  (LAY-04/h).
- In LTR the hidden arrow ranks along x like a visible one (LAY-04/s).
- `hide unlinked` does **not** remove an unlinked class (LAY-04/n, CLS-17/r: C is drawn).
- Corpus: 225 files use hidden edges (148 class); they are pure layout control (features.md CLS-14).

## 6. Components, unlinked nodes and ordering

- Weakly connected components are laid out together on one rank grid, **top-aligned** (rank 0 of each at the same y),
  left to right in order of first declaration, 18 apart (LAY-01/g: A, X at y=12, x = 6 and 66).
- Nodes with **no edge at all** (hidden edges count as edges) are arranged in a grid, row by row in declaration order,
  with `ceil(sqrt(N))` columns where N is the number of unlinked nodes (LAY-01/q: N = 2, 3, 4 give 2 columns; 5 to 9
  give 3; 10 to 16 give 4; 17 to 25 give 5; 30 gives 6; 40 gives 7). Cells are `nodesep` (18) apart horizontally and
  `ranksep` (36) vertically; **columns are centre-aligned** (a node's centre x is the centre of its column) and a node
  is centred in its row (LAY-01/p, 17). Within a row the x start differs by a few pixels from row to row.
  The grid sits to the right of the linked components, top aligned (LAY-01/o: A, B at x=6, the grid at x=66 and 136).
  Inside a package the unlinked nodes use the same rule (LAY-10/s: seven nodes, three columns).
- **Corrected 2026-12-03 (16.5):** the order inside a rank follows the order in which the *nodes were created* (explicit
  `class` lines first-come, a node first seen in an edge is created there), not the order of the edges. LAY-01/b and k
  declared nodes and edges in the same order, so they could not tell the two apart. Nodes are not sorted by name
  (LAY-01/l: Z, M, A gives Z above M and A, M left of A).

## 7. Spacing

All values are the oracle's output with no skinparam; fits are exact unless stated.

| Quantity | Default | Skinparam | Rule | Probe |
|---|---:|---|---|---|
| Gap between neighbours on a rank | 18 | `nodesep N` | gap = N for N >= 1 (N = 1..80 all exact); `0`, `-5`, `7.5` and non-numeric are ignored (gap 18) | LAY-11/a, o, n, s |
| Gap between ranks, no labels | 36 | `ranksep N` | gap = max(N, 8) for N >= 1 (1..8 all give 8, 9 gives 9); `0` is ignored (36); non-numeric ignored | LAY-11/b, m, r |
| Extra rank (empty), no labels | +37 | | + (ranksep + 1) per empty rank: 10 -> 21, 36 -> 73, 80 -> 161 for L = 3 | LAY-11/g, u |
| Gap between ranks with a one-line label | 55 | `ranksep N` | max(N, 16) + 3.7 + n_lines x 15.311 (N = 20 -> 39, 36 -> 55, 40 -> 59, 60 -> 79, 80 -> 99, 100 -> 119; N <= 16 -> 35) | LAY-11/t, f |
| Same in LTR (the label's width replaces its height) | | | gap = max(N, 16) + w_label + 4.1 | LAY-06/g, h, i; LAY-11/y |
| Same-rank edge with a label (TB) | | | gap = nodesep + w_label + 4.2 (LAY-06/q: 18 + 30.12 + 4.2 = 52.3) | LAY-06/p, q |

- `nodesep`/`ranksep` apply in LTR with the axes swapped: `ranksep` is the horizontal gap (LAY-11/w), `nodesep` the
  vertical gap between nodes of a column (LAY-11/x).
- The floor holds in the corpus: in 219 class files without `nodesep`, `rankdir` or scale, none of the 740 adjacent
  same-row node pairs is closer than 17.5 (minimum 17.51, median 18.6).
- Rank positions: first rank top at y=12 and first node at x=6 (see section 9).
- A rank is as tall as its tallest node; shorter nodes are centred on the rank's centre line (CLS-17/b: boxes of 32
  and 56 at y=24 and y=12).

## 8. Containers (packages, clusters)

Probes: LAY-10, CLS-19, LAY-11/h, i. Only `package` and `rectangle` containers were probed here; component and
deployment containers share the rule (they appear in the corpus statistics) and are re-probed in the M4 spec.

- A container is drawn as a `g class="cluster"` whose children are not nested: membership is geometric
  (oracle-svg-structure.md). Names are qualified: `Outer.Inner.A`; `class a.b.C` creates clusters `a` and `a.b`
  (CLS-01/j).
- Padding of a folder-style package (default): left, right and bottom **16**; top **43** (the 22.5 high title tab plus
  20.5). Width = max(content width + 32, tab width + 12). Nested containers repeat this per level (LAY-10/c, k: Outer
  106 = 74 + 32, 138 = 106 + 32).
- Position: the cluster's left edge is at **x = 14** and its top at **y = 4** (so it hangs 8 left and 8 above the usual
  origin of 6 and 12); the canvas is the cluster's right edge **+ 8** and bottom edge **+ 24** when the cluster is the
  extreme item (LAY-10/h: cluster 14..88 by 4..111, canvas 96 by 135). With other nodes the usual node margins apply.
- Ranks: inside a cluster the usual gaps apply (pitch 84, gap 18). Between a node outside and a cluster border the gap
  is **8** instead of 36, and between two clusters one under the other 8 (LAY-10/b: P1 bottom 111, P2 top 119; /d: X
  bottom 52, P top 60). Rank gap node to node across a border is therefore 16 + 8 + 43 = 67 (LAY-10/b: A bottom 95, B top
  162). The layout engine treats the cluster as a box with these margins.
- Siblings: clusters at one level side by side keep 8 (LAY-10/n: P1 15..147, P2 14..148 with an extra 8 above).
- Edges crossing a border are ordinary edges; the cluster does not change their rank (LAY-10/d, o, q).
- Direction hints inside a container are kept (LAY-10/i); across containers they are weak (section 4.3).
- A package with an empty body is **not drawn but still takes room**: LAY-10/g, X sits at x=89, y=14 on a canvas of
  146 by 81 (the empty container is laid out as an unlinked node of about 67 by 48). A `package P` with no braces is a
  node (a folder-shaped entity 50.5 by 39.5, CLS-19/v).
- Styles change the outline, not the padding rule (CLS-19: frame, rectangle, folder, node, cloud, database have
  different sizes; sizes in class.md section 13).

## 9. Canvas, origin and margins

- Origin: the leftmost node's box starts at **x = 6** and the topmost at **y = 12**. The canvas is the rightmost
  extent + **16** wide and the lowest extent + **16** high (535 of 580 node-only probe outputs; the rest are
  explained below). So `W = x_max + 16`, `H = y_max + 16` with x_max, y_max the largest right and bottom edge of the
  nodes.
- Items other than nodes extend the extents: edge labels (LAY-06/c: width 236 for a 187 wide label), end labels (their
  left edge becomes the origin: LAY-06/l shifts the nodes right by 76 so that the label sits at x=7), notes (the note
  rectangle including the pointer), self loops (a loop on the right adds 9 to the right margin: LAY-12/a canvas 73 =
  47.7 + 25.3), and edges that loop above the row (LAY-03/e: the row shifts down by 13, to y=25, and the canvas grows by
  13; LAY-03/i: the row of three right hints shifts to y=38). The canvas is the layout's own bounding box, not the
  drawn ink: the arc of LAY-03/e reaches y=1.8 and stays inside the canvas.
- For a cluster at the edge the margins are 14 / 4 / +8 / +24 (section 8).
- Node placement is deterministic given the graph. Coordinates inside a rank come from centring on neighbours:
  a parent sits over the midpoint of its children (LAY-01/b: R at 149, children centres 31.5..307.5, centre 169.5 = R's
  centre), a child with two parents over their midpoint (LAY-01/d). Positions are rounded to whole pixels, so two
  nodes that are "centred" differ by up to 0.5 (LAY-01/a: A centre 26.83, B centre 27.03).

### 9.1 Canvas size against node count

LAY-17 (generated graphs of 10 to 200 nodes, one 48-high node per class, widths 40 to 60):

| Shape | 10 | 25 | 50 | 100 | 200 | Canvas area / sum of node areas |
|---|---:|---:|---:|---:|---:|---|
| Chain (`N0 --> N1 ...`) | 73 x 832 | 82 x 2092 | 82 x 4192 | 82 x 8392 | 91 x 16792 | 2.4 to 2.5, H = 84 N - 8 exactly |
| Ternary tree (N(i-1)/3 --> N(i)) | 418 x 244 | 1191 x 328 | 2539 x 412 | 5074 x 412 | 11091 x 496 | 4.2 to 9.0 |
| Grid (right and down edges, sqrt(N) columns) | 211 x 412 | 376 x 748 | 550 x 1084 | 775 x 1588 | 1168 x 2260 | 3.5 to 4.3 |
| Random (1.5 N edges, seed 5) | 259 x 664 | 416 x 1084 | 1181 x 1336 | 2316 x 1924 | 3877 x 2764 | 6.7 to 17.4 |

The ratio for a layered layout grows with the width of the widest rank, so a graph with many parallel branches (trees)
and many long edges (random) is sparse. The T2 area bound 0.6x to 1.6x (plan section 5) is relative to the official
output, so these ratios matter only as a sanity check on our own output.

### 9.2 Cost

Oracle wall time (one JVM per file, 1.0 s start-up): 200 nodes 1.1 to 1.6 s; random 400 nodes and 600 edges 6.5 s;
800 nodes and 1,200 edges 39.6 s (LAY-17 and scratch runs). The oracle's time is clearly super-linear; LAY-17 in the plan
asks for a bounded time and memory for untrusted input, so the library should cap node and edge counts (a limit of
about 500 nodes is consistent with what the reference tool survives in a build).

## 10. Ordering rules (what decides left to right inside a rank)

Not part of the T2 bar, but they make the picture look the same, and they are what LAY-16/c changes.

- Roots and fan-out targets are ordered by the order their nodes were created, not their edges (16.5; LAY-19/a, b, e, k);
  a node first named in an edge is created at that edge.
- Within a hint row, first declared is farthest from the source (section 4.2).
- Siblings of `A - B`, `A - C`, `A - D` (single-dash edges) appear **reversed**: LAY-02/v shows A at 6, then D at 66, C at 126, B at 186, so the partners follow A in reverse order.
- Parallel components: declaration order left to right (TB), reverse top to bottom (LTR) (section 2).
- Notes are placed like nodes (section 12).
- Determinism: the same source gives the same coordinates on the same machine. Across fonts the widths differ and
  therefore the positions (decision 0003).

## 11. Edge labels, end labels, line types

### 11.1 Labels on edges (TB)

Probes LAY-06. A label is a node of its own in the middle of the rank gap; its size widens the gap (section 7).

- Gap with one label: 55, two lines 70, three lines 85 (`15.311` per extra line, centred lines, LAY-06/b, d, e).
- The first label baseline is at **source bottom + 32.6** for L = 2 and a one-rank edge; each extra rank adds 19
  (LAY-06/v: 111.6, w: 130.6; the gap between nodes grows by 38 per extra rank, 37 without a label).
- Label x: the label's left edge is **2 right of the edge's x** at the label's height (LAY-06/b: edge x=27, text x=29).
  For a bent edge the label stays at the edge's bend: LAY-06/j has the edge to C at (107,39) to (218,110) and its label at
  x=215.
- Lines of a multi-line label are centred on each other (LAY-06/e: `one`, `two` at x=33.7 and `three` at 29.0).
- In LTR the label sits **above** the edge line: left edge = source right + 20.3, last baseline 4.4 above the line
  (LAY-06/g: baseline 31.6 on an edge at y=36; two lines at 16.6 and 31.9). Gap is section 7.
- A label on a same-rank (single-dash) edge sits above the line, text x = 59, baseline 28.6 (LAY-06/p, q).
- `skinparam ArrowFontSize 24` raises the label height and the gap (LAY-06/s: 68 = 36 + 3.7 + 28.3).
- A trailing or leading `<` or `>` in the label text is **removed** and no glyph is drawn (CLS-12): `: label >`,
  `: label <`, `: < label`, `: > label` all give the text `label`; `: < label >` gives `label >` (only the first marker
  removed); `label>` (no space) and `label >>` keep the marker. The label position and the gap are those of the text
  without the marker.
- A multi-edge fan labels each edge independently (LAY-06/j) and labels never overlap nodes in the probes, but see
  section 12.3.

### 11.2 End labels (multiplicities)

- Source end label: left edge **9 left of the edge**, baseline = source bottom + 13.8 (LAY-06/k: edge x=30, label
  x=21.0, baseline 73.8; node bottom 60).
- Target end label: left edge at x = edge x - 23 (the label is put to the **left** of the edge in LAY-06/k: x=7.0,
  baseline 92.5; target top 96), baseline = target top - 3.5. Both labels hang left of the edge (their right edge about
  2 left of it).
- End labels do **not** change the rank gap (LAY-06/k: gap 36). They do widen the canvas to the left if needed
  (LAY-06/l: node moved right 76 for a 90 wide label) and each one is 13 px.
- In LTR they sit below the line, next to the nodes (LAY-06/n: `1` at x=49.1, `0..*` at x=60.9, baseline 49.6).
- With both an edge label and end labels, the edge label is right of the edge and the end labels left (LAY-06/m, x).
- A label with only a source end label is fine (LAY-06/y).

### 11.3 Line types

`skinparam linetype ortho`, `polyline`, `spline` and `curved` have **no effect at all** on the oracle's output. Evidence:
the 16 graphs of LAY-07 (no `linetype`), LAY-08 (`polyline`) and LAY-09 (`ortho`) are byte-identical apart from
random ids and `data-source-line`; LAY-07/z (`spline`) equals LAY-07/a; CLS-25 a to f (ortho, polyline, none, curved,
spline) are identical; in the corpus 48 of 48 files that set `ortho` or `polyline` render identically with the line
removed (21 of 24 ortho files compared equal and the other 3 differed only in random filter ids; 23 of 23 polyline
files). So **edge routing is the same curved routing for every graph** and WP-3.5 (orthogonal routing) is not needed
for parity; it can stay a later option. This applies only to the Smetana configuration the publisher uses.

### 11.4 Edge paths

- A link is a `path` of cubic Beziers (`M x,y C ...`). A straight vertical edge is one segment `C` with its two control
  points at 1/3 and 2/3 (LAY-01/a: `M27,60.279 C27,71.453 27,79.802 27,90.947`... exact numbers in class.md section 6).
- The start point is on the source box edge (+0.28), the tip of the arrow head is 0 to 0.05 from the target box; the path
  itself stops about 5 before the tip for a four-point arrowhead (class.md).
- A long edge across ranks is a multi-segment Bezier through points in the empty ranks (LAY-02/c: 4 points; LAY-01/j:
  the edge A to C runs beside B, 10 points).
- Parallel edges between one pair on **different ranks** are separated by **12.3** at the centre (on one rank, a flat
  pair, they fan out by the box height instead: 16.3.1): LAY-12/f gives x = 20.8 and 33.2 around a
  centre 27; /r (four edges) 15.8, 28.1, 40.4, 52.7. Opposite edges A to B and B to A are two such strands (LAY-12/h).
  A parallel edge with a label takes the label's route (LAY-12/g).
- Self loop: a small bump on the right of the node, start at (right, cy - 8.9), widest 18.3 right of the node,
  end at (right + 5, cy + 9); with a label the label is at x = loop right + 2 (LAY-12/a, b). In LTR the loop is above
  the node (LAY-12/c: node moved down 6, loop top at y=0). Two loops on one node are nested (LAY-12/e). End labels on
  a loop are placed as usual (LAY-12/n).
- A hidden link is not drawn (section 5).

Implementation update ([decision 1379](../decisions/1379-width-fit-layout-fixes.md)). A repaired
detour may push its cubic controls past the node- and cluster-determined width. The renderer tries its
visibility route in that case and replaces an already clear detour only if the replacement fits
within the box width budget after clipping and smoothing. The full rendered control polygon still
contributes to the natural extent. In the stored `gfe_coordination` drawing, routes nest inside the
rightmost node's width and the node sets the scale factor (scale.md §13).

## 12. Notes as attached nodes (LAY-14, CLS-21)

- `note left/right/top/bottom of X` is a node. Left and right: on the same rank as X, **nodesep (18) away** from X's
  side, centred on X's centre line, with the pointer (a notch in the note's outline) pointing at X. Top and bottom:
  one rank above or below, at the rank gap 36 minus about 0.3, and centred on X. The note's position follows
  `rank` rules of the notes' own height (LAY-14/a to d: note 25.3 high at y 23.5 beside A at 12..60; note above A at
  y=12, A at y=73).
- Size: width = widest line + 21, height = 15.311 per line + 10 (LAY-14/a: 29.07 x 25.31; /e: 80.67 x 55.9 for three
  lines). The fold corner is 10. Text is at box.x + 6.
- The note is an entity named `GMN<n>`; there is no link element for the pointer (LAY-14/a). The numbering is source
  order and unstable; do not compare it.
- Two notes on the same side stack their ranks outward (LAY-14/i); notes on all four sides of one class are laid out
  around it (LAY-14/t).
- A note with an alias linked to a class by `..` or `-` is also drawn with a pointer and **no** link element, placed
  as a top note over the class (CLS-21/f, g, q, r, t); a note on a package is linked with a dashed `link` element
  (CLS-21/u).
- `note on link` is drawn like an edge label: a note-sized node in the middle of the gap, to the right of the edge, with a
  fold and no pointer (LAY-14/g: gap 71 = 36 + 3.7 + 25.3 + 6; note at x = edge + 5, 88 wide). Variants `left on link`,
  `top on link` change only the side (LAY-14/o, CLS-21/i, v). It is part of the link group in the SVG.
- A note inside a package belongs to the cluster (LAY-14/p: `P.GMN3`).
- Errors seen: `note right of A::g` for a member is "Not known" (LAY-14/r, CLS-21/o).

### 12.3 Where the oracle violates its own rules

Notes are the main source of violations: of the first three violation examples recorded per file, 30 of 37 "edge
through a node" and 7 of 17 "node overlap" involve a note.

## 13. Invariants

The comparator extracts these from SVG. A violation in ours counts only if the **official output** does not violate it
for the same objects (that is how ModelComparator already works).

| ID | Invariant | Check | Oracle breaks it |
|---|---|---|---|
| I1 | Main direction: TB or LTR | Sign of the sum over links of the rank-axis difference (the comparator's bias test) | never seen |
| I2 | Every explicit `-up/down/left/right-` hint holds (section 4.2, LTR rotated) | centre relation of the link's two nodes | 0.7% (no containers), 23.5% across containers |
| I3 | `-` (L = 1) edges: ends on one rank | centre-line difference <= 6 (2 px is too tight, section 11.2) | ~20% in the corpus; and see 16.7: the comparator reads the rank axis from link geometry and gets it wrong for 273 of 750 files |
| I4 | Plain edges `-->`: target after source along the rank axis, except edges the oracle itself reversed | official direction per link | 3.1% reversed |
| I5 | Edges of L >= 3: rank difference at least that of the official output | rank = cluster of centre coordinates | not measured separately |
| I6 | No two nodes overlap | box overlap, tolerance 1 | CLASS 8 of 484 files, STATE 6 of 15 |
| I7 | Containment: members are inside their container, non-members outside, containers nest or are disjoint | boxes by qualified name | CLASS 1 container overlap in 484 |
| I8 | No edge passes through a node that is not one of its ends | sampled Bezier against the box shrunk by 2 | CLASS 13 of 484 files, mostly notes |
| I9 | No label overlaps a node | label box (x, y - 0.93 size, textLength, 1.18 size) | CLASS 21 of 484 files |
| I10 | Same-rank neighbours are at least nodesep apart (18) | adjacent gap in a rank | 0 of 740 pairs |
| I11 | Hidden edges absent from the output | no `link` without a drawn path | by construction |
| I12 | Canvas area within 0.6x to 1.6x of the official | W x H | n/a |

### 13.1 The oracle's own violations, from the project's comparator

`ConformanceCli --suite corpus` with the official output as both sides (so `officialInvariantViolations` is the
number of node overlaps, edges through nodes and labels over nodes in the oracle's own output):

| Type | Files | Files with at least one violation | Violations |
|---|---:|---:|---:|
| CLASS | 484 | 24 (5.0%) | 77 |
| DESCRIPTION | 248 | 8 (3.2%) | 30 |
| STATE | 15 | 7 (47%) | 36 |
| ACTIVITY (graph form) | 11 | 1 | 2 |

State diagrams are worst because a composite state is both a node and a container (`node overlap ready / ready.queued`).
For class and description the examples are: edge through `GMN` note 30 of 37, node overlap 17 (7 with a note),
label over a node 6. Overall the oracle breaks at least one of I6, I8, I9 in one class file in twenty. **The achievable
T2 bar for the graph family is therefore "no violation that the official output does not also have", not "no
violations"**, and the plan's goal of "100% of graph files satisfy all invariants" is only sensible with that exemption
(it is what ModelComparator does today).

### 13.2 Other numbers from the corpus

- Same-rank single-dash edges: 73 of 111 within 2 px, 89 within 6 px (80%), 22 on other ranks.
- Plain arrows: 1,924 of 1,986 down, 57 up, 5 flat (section 3).
- Same-row node gaps: none under 17.5.

## 14. Proposed conformance check for the invariants

What the comparator must extract from a graph-family SVG (some already exists in `SvgExtractor`/`ModelComparator`):

1. **Nodes**: name (`data-qualified-name`), box (first `rect`, else path bounding box), kind (entity or note `GMN`),
   container name (qualified-name prefix).
2. **Clusters**: name and box (path bounding box including the title tab), the set of nodes inside (by box).
3. **Links**: end names (`data-entity-1`, `data-entity-2`), `data-link-type`, the path as a polyline sampled from the
   Beziers (8 samples per curve), arrow-head polygons, label boxes (text origin, `textLength`, font size).
4. **Ranks**: cluster the node centre coordinates along the rank axis with a 6 px merge distance (main direction known
   from I1); rank index = order of the clusters. For clusters, rank within the container.
5. **Source constraints** (our parser's model, not the SVG): per link, hint, hidden, length L, same-rank. These are
   evaluated on **both** SVGs; a constraint is "required" for ours only if the official output satisfies it.
6. **Checks**: I1 to I12 above; each returns the list of objects violating, so a report line names the nodes. The score
   is per file: pass when ours has no violation absent from the official output. Record also, as metrics:
   count of official violations, area ratio, rank-count difference, mean link-direction agreement (all but the last exist).
7. **Tolerances** (calibrated on the probes): overlap 1; same rank 6 (the comparator uses 2 today, which would flag ~12%
   of the oracle's own single-dash edges; set it to 6 or use interval overlap: two boxes are on one rank if their
   extents along the rank axis overlap by at least half the shorter box); node gap floor 17 (rounded 18); canvas area
   0.6 to 1.6.
8. **Output**: per-invariant counts in `diff/*.json` so the scorecard ratchet can name which invariant regressed.
9. **A fixture for each probe**: LAY-02, LAY-03, LAY-04 (rank), LAY-05 (direction), LAY-10 (containment), LAY-11
   (gaps) are checkable directly: they are small, have a known expected rank structure, and the comparator should also
   assert the constants of section 7 against the stored official output for the spacing rows.

## 15. Gaps

- Label placement for a label on a bent edge, with long labels in a dense fan, is only sampled (LAY-06/j, u).
- Container-to-container edge routing (how the Bezier threads the cluster title) is not specified beyond "ordinary
  edge"; component and deployment containers (M4) will add `rectangle`, `node`, `cloud` frames with different paddings.
- The oracle's choice of which node of a conflicting hint cycle loses (LAY-03/e, z) and why 20% of single-dash edges
  are not on one rank in the corpus is not understood; the comparator uses the official output.
- Node ordering inside ranks for general graphs (crossing minimisation) is not specified; only the tie rules of section 10.
- `norank` arrows (CLS-16/m), `hide unlinked` (no effect observed), `skinparam nodesep` with units, and the
  maximum size the oracle survives are not characterised. The measured time curve is in section 9.2.
- Multi-line `together` is covered: it has no effect (LAY-13, 9 of 9 probes identical with and without it; 7 of 7
  corpus files too), so no layout feature is needed for `together`.

## 16. Same-rank constraints, rank order and alignment (M5, measured 2026-12-03)

Purpose: the largest cause of graph-family T2 misses is the same-rank invariant (I3). This section says what the oracle
does for the rank constraints authors rely on, with measured numbers, and what the T2 failures of the stored corpus run
(scorecard of 2026-12-03, 162 of 758 graph files failing T2) are made of. It describes outputs only. Probes (all
`testdata/features/layout/`, official output stored): LAY-18 same-rank conflicts (33 blocks), LAY-19 rank order (11),
LAY-20 vertical alignment (16), LAY-21 same rank across containers (10), LAY-22 hidden hints and parallel edges (38).
No tolerance or definition of the comparator is changed by this section; where a definition looks wrong (16.7) it is
reported, not altered.

### 16.1 What a single-dash edge is: a preference with a floor, not an equality

Write each edge `X op Y` as a constraint from the left operand X to the right operand Y with a **minimum length m** in
ranks: m = 0 for L = 1 (`-`, `.`, `->`, `<|.`, `.*` ...) and for `-left-`, `-right-` (`l`, `r`) of any length; m = L - 1
for L >= 2 and for `-up-`, `-down-`. `-left-` and `-up-` read the other way round (the right operand is the source of
the constraint: `H -left-> C` is `C` to `H`, `H -up- C` is `C` to `H`). Then:

> The oracle's rank assignment is a feasible assignment (no length below its minimum) with the smallest total length
> (sum over edges of rank(Y) - rank(X)).

Measured fit, by brute force over ranks 0 to 6 on the 29 LAY-18 blocks of at most seven nodes whose sources a small
reader can parse (not the LTR block and three later ones): one is infeasible (/n, a cycle: it keeps `H - C1` and lets
`C3 - H` point upward), **24 of the other 28 are an optimum of this problem and the official output is never
infeasible**; the 4 misfits are in 16.9. The consequences, all probed on a chain `C0 --> C1 --> C2 --> C3` and a hub `H`:

| Hub edges | Hub lands on | Probe |
|---|---|---|
| `H <|. C1`, `H <|. C0`, `H <|. C2` in any order, declared before or after, `-` or `<|.` or `-r->` or hidden chain | the **lowest-rank partner** (C0, rank 0), whatever the order of the edges (the order of the statements changes nothing) | LAY-18/a to e, h, i, k, j |
| partners C2 and C1 (or C3 and C1) | the lower of them (C1) | LAY-18/f, g |
| the hub is the **right** operand (`C1 - H`, `C0 - H`, `C2 - H`) | the **highest-rank partner** (C2) | LAY-18/m |
| `H -l-> C1`, `H -l-> C2` | the highest (C2), the hint reads the other way | LAY-18/o |
| `H -up- C2`, `H -up- C3` | one rank **below** the lowest-placed partner (rank 4), not beside | LAY-18/p |
| `H -- C1` (L = 2) and `H - C2` | on C0's row (rank 0): the L = 2 edge to C1 keeps H one rank above C1 | LAY-18/r |
| two hubs `H1 - C2`, `H1 - C3`, `H2 - H1` | H1 and H2 both with C2 | LAY-18/t |
| `H2 - C1`, `H2 - H1`, `H1 - C2` | H2 with C1, H1 with C2 (an edge of length 1 is accepted) | LAY-18/u |
| `H1 - C2`, `H1 - C3`, `H2 - C1`, `H1 - H2` | H1 and H2 both with C1 | LAY-18/w |
| a back flat edge in a chain (`C3 - H` and `H - C1`) | the later statement is lost, H with C1 | LAY-18/n |

A single hub with several partners on different ranks of one path is therefore laid out against **at most one** of
them (the lowest-rank one); the other edges run diagonally. A same-rank edge is honoured exactly only when it does not
conflict, which is what LAY-02/s, u, v and x showed. Corpus: the 10 `Head-map` files of the HL7-cz implementation guides
(one hub `<|.` to 5 to 8 profiles that a hidden `-d[hidden]->` chain separates) are this case; ours puts the hub with
the **first-declared** partner (62 px, one rank pitch, off in all ten).

**Ties.** When several ranks give the same total length, the fit of the probes is: among the feasible ranks of a
balanced node take the one with the **fewest nodes**, and among equals the **median of the tied range, rounded up**
(the balancing step of Gansner et al. 1993, section 2.3). LAY-18/u H1 in {1, 2} takes 2, /x H2 in {2, 3} takes 3, /za
{1, 2} takes 2, /zd a free node between A (rank 0) and D (rank 3) on a four-node chain, tied over {1, 2}, takes 2, /zf
tied over {1, 2, 3} takes 2, and LAY-02/s A in {1, 2} takes 2. Never the earliest. The "fewest nodes" part was added in
the implementation (decision 1325): the median alone failed a corpus file (`bloc_identification`), and trying the
variants over the probes and 1681 corpus files gave the fewest rank differences for fewest-nodes-then-median.

### 16.2 Left and right hints

Same table: they are flat edges with m = 0 from the operand named first (`-right->`) or the operand named second
(`-left->`), no stronger than `-`. They give a strict same rank only when nothing else pulls (LAY-03/d, i). Cross-container
hints are weak (4.3) except when the global grid makes them cheap (16.6).

### 16.3 Parallel edges between one pair

Several edges between the same two nodes, in either direction, with any mix of lengths, hints and `[hidden]`, collapse to
**one** constraint:

- if **any** of them is flat (L = 1, `-left-`, `-right-` of any length), the pair is on **one rank** (LAY-22/g `P -- A` plus
  `P -r[hidden]-> A`; /r, /s, /t `P -- A` with `P - A` or `A - P`; /v, /w `P - A` with `P -d[hidden]-> A`; /x, /y `-down->` with
  `-right->`; /za, /zb `---` with `-right->`; /zc, /zd `.>` with `-d->`; /zz and /zy the same in LTR as one column);
- otherwise the **longest** wins (LAY-22/p, q: `--` with `---` is 2 ranks apart, 121 high at the default; /u `P -- A` with
  `A -- P` is one rank, A below P);
- one refinement from the corpus (decision 1325): a flat edge that touches a **container** (an item that is a cluster) is
  weak and loses to a directed edge between the same pair (`concept-mappings`: the directed edges between a package and a
  node decide the direction and the flat edge only orders); and a flat edge that would close a cycle with directed edges is
  dropped, the later statement losing (as in LAY-02/w and LAY-18/n);
- `[norank]` has **no** effect on ranks: `-[norank]->` alone is one rank like `-->` (LAY-22/p-norank), and beside a flat edge it is
  absorbed (LAY-22/r-composition, /v-norank).

This is why the authors of hidden-edge families (`Presented Form -- Attachments` plus `-r[hidden]->`, `<|.` plus
`-d[hidden]->`) get **all nodes in one row**: LAY-22/a and /c reproduce the IG file `Attachment-map`: four nodes on one
row, P 26, A 85, C 145, H 205. In the corpus 8 of the 19 failures of "main direction only" are exactly these
(official links all flat: bias 100, ours stacked), and 26 of the 162 T2 failures are from the one HL7-cz family that
uses the pattern (11 same rank, 12 main direction, 2 canvas, 1 gap).

### 16.3.1 How the links of a flat pair are drawn (measured 2026-12-10)

16.3 says where the nodes of a pair go. This subsection covers how the links are drawn once the pair is **flat**:
two **neighbours** in one rank with n >= 2 links between them. Section 11.4 covers parallel links between different
ranks. The oracle draws the n links as a **fan** of n curves. The report that raised this was a community class
diagram with two side-by-side classes and 11 `EHDS::x -r-> BE::y` links (3 of them `.r.>`).

Probes: the 26 blocks of the proposed case `LAY-12-flat-parallel-edges`
([decision 1449](../decisions/1449-flat-parallel-edges-probes-pending-reference-capture.md)), plus about 90 throwaway
blocks. They were rendered with PlantUML 1.2026.10 on a **Windows host**. The proposed case awaits capture on the
macOS reference host (1449). Committed LAY-50 and OBJ-03 output also provides evidence. Text widths on Windows differ
from the reference host (an empty class `A` is 41.338 wide
there and 41.659 on the reference host), so the coordinates below are that host's. The rule is stated in box
geometry only and does not depend on the host.

**Which links count.** All links between the two nodes form one fan, numbered i = 0 .. n-1 in **declaration order**.
Every one of these is included:

- any direction or direction hint that 16.3 leaves flat (`A -r-> B`, `B -l-> A`, `A <-r- B`: /i; `A -r-> B`,
  `A -u-> B`, `A <|-r- B`, `A -l- B` in one fan: /u);
- with or without a head (`A - B`: /j), and solid or dotted (/j);
- any form 16.3 makes flat (`->`, `-r->`, `-right->`, and a `-->` absorbed by a flat one: /l);
- member-qualified ends (`A::f -r-> B::x`; the end is the class, with no row anchoring: /m, /n), and map rows (`m`
  with rows `a *-> t1`, `b *-> t1`, `c *-> t1`: the strands leave the map's box and use dependency
  arrowheads with a 5 px shaft inset: /y and committed OBJ-03/n, o, v);
- a `[hidden]` link: it takes its index and is not drawn (/k: the two visible links of three are at the outer
  positions, the middle one is empty).

**Which nodes.** The rule works on each node's **layout box** (its slot), not on the shape drawn, and clips against
that box. It is measured for:

| Node | Layout box | Evidence |
|---|---|---|
| class, object, interface and the other class-diagram boxes | the drawn box | /a to /u |
| map | the whole map box; rows are ignored | /y (H 86, crossings 26.93 from `cy`), committed OBJ-03/n |
| agent and rectangle (the other description boxes, such as component or node, are unmeasured and keep their ordinary routes) | the drawn box | committed LAY-50 h1-e |
| state | the drawn box | probe `b2-states-three` (50 x 50, crossings 17.5 from `cy`) |
| class-diagram `circle` | 18 x 24, centred on the circle's centre x and 3 below its centre y; the name under the circle is outside it | /v (crossings 30.888, 24, 17.112 for a circle centred at y 21), scope probes a and a2, and committed LAY-50 h4-right-up-circle (all CLASS) |
| state `[*]`, old-activity `(*)` | 20 x 24, the circle at its top | /w (`[*] -r-> A` x 3, crossings 5.658 from `cy`, D 53), probe `c-old-activity-start-three` (6.607, D 42) |
| actor, usecase | actor 27 x 78 (the name inside), usecase as drawn | probe `g-usecase-actor` |

The circle, start-circle and actor boxes are **inferred** from where the crossings fall (the y offsets and the x
of the clipped ends). They are not set out anywhere else in these specs. Node kinds not in the table were not
probed and are outside this rule. The class-diagram circle, start-circle and actor boxes are measured
top to bottom only; in left-to-right layouts those links keep their ordinary routes (decision 1450).

**The rule (top to bottom).** Use node slots as in scale.md 10.1: `W = round(w)` and `H = round(h)`, with the box
drawn at the left and top of its slot.

- L is the **left** node of the pair and R the right one. Which node is the link's origin, its head or declared
  first does not matter for the fan's shape (/f, /g, /h, /u).
- `cxL` and `cxR` are the slot centres, and `D = cxR - cxL`.
- `cy` is the rank's centre line. Both slots are centred on it, and a single flat link is drawn on it.
- `H_L` is the slot height of L, and only of L: `f` (L short, R tall) and `g` (L tall, R short) give different fans
  for the same pair of boxes.

Link i has the offset `o_i = H_L x (1/2 - i / (n - 1))`, with y growing downwards. The **first declared link is the
lowest** (`cy + H_L/2`) and the last the highest (`cy - H_L/2`), with even spacing between them. When n is odd, the
middle link is straight on `cy`, identical to a single link (/b). Its unclipped curve is the cubic

    P0 = (cxL, cy)   P1 = (cxL + D/3, cy + o_i)   P2 = (cxL + 2D/3, cy + o_i)   P3 = (cxR, cy)

so `x(t) = cxL + t D` and `y(t) = cy + 3 t (1 - t) o_i`. The drawn piece is the part of this curve between the point
where it leaves L's slot and the point where it enters R's slot, written as one `C` segment whose control points are
those of that piece (the curve cut at both parameters). Both crossings lie on the curve, 0 to 0.36 **outside** the
slot edge (never inside). The straight single link shows the same offset (/b: start x 47.242 for a slot ending at
47).

**Path direction.** The fan's shape is fixed by L and R, but each path is written **from the link's origin** (its
`data-entity-1`) to the other node:

- The origin is the **left operand** for `->`, `-r->`, `-right->`, `-d->`, `-down->`, `--`, `-` and their dotted
  forms, whatever decoration is written at either end (`A <-r- B`, `A <|-r- B`, `A *-r- B`, `A o-r- B`, `A x-r- B`
  all start at A).
- The origin is the **right operand** for `-l-`/`-left-` and `-u-`/`-up-` with any decoration, and with none
  (`A -l- B` starts at B).
- So the path runs right to left when the origin is R. Examples: /h (`B -l-> A`, B on the right: from B), /u
  (`A -u-> B`: 121.797 to 47.297; `A -l- B`: 126.755 to 47.297), committed LAY-50 h4-plain-up-class and
  h5-g-opposing-flat-three, and LAY-22 t (`A - P` with A on the right: from A).

Decorations stay at the end where they are written. At an end with an arrowhead, the tip is the crossing point, and
that end of the path and the control point next to it move back together along the tangent at the tip: 5 px for
`>` and `<` (class.md), about 16.8 for `|>` and `<|`, about 11.2 for `*` and `o`. When the head is at the origin, it
is the path's **start** that moves back, so a path can start at its head end and its first point is off the slot
(/u: `A <|-r- B` starts at 65.146 with the tip on A at 47.297; `A -u-> B` starts 4.96 short of B at 121.797). An end
without a head is the crossing point itself (/j). The origin rule is not special to flat pairs. Of the links
between two rectangular nodes, 6955 of 6964 in the committed feature and publisher output and 297 of 302 in these
probes (including 29 link forms in one throwaway probe) start at `data-entity-1`. Every exception is a short link
whose pull-back carries its start past the middle of the drawn piece, so the start lies nearer the other node: the
nodesep-1 links below, and committed CLS-09 04, 21, 31 and 47, CLS-10 c, CMP-10 c, LAY-18 zz-ltr-hub-partners-1-0-2,
LAY-22 d and k.

**Narrow gap.** With `skinparam nodesep 1` (/x: two `A -r-> B`, slots 6..47 and 48..89) the fan still holds: the
crossings are 18.0 from `cy`, which is `24 x 3t(1-t)` at t about 0.49. The drawn piece is then shorter than the
arrowhead's 5 px pull-back, so the path runs **backwards**: `M47.172,53.996 C47.394,54.002 42.618,54.14 42.84,54.133`,
with the tip at 47.838 on B's slot and the head lying over A. With L taller than R (probe `d2-nodesep-1-three-tall`),
the outer links reach R through its top and bottom (tips at y 64.779 and 113.221), and the middle link is the same
kind of backwards stub.

**Consequences** (all measured):

- **Pitch.** On each side the crossings that meet the same vertical face are evenly spaced. Their pitch is `H_L / (n - 1) x 3 t (1 - t)`, where t is
  that side's crossing parameter, so each end has its own pitch. Crossings that
  clip against a shorter box's top or bottom side (see below) share that side's y and are not on this pitch.
- **Box size and gap.** The pitch grows with H_L and with the boxes' widths, and shrinks as the gap grows.
- **Count.** For one pair of boxes, more links only fill in the same outermost positions (/a, /b, /c, /d all start
  the outer links at y = 52.414 and 19.586 around `cy` 36).
- **Top and bottom sides.** An outer curve can leave or enter a **shorter** box through its top or bottom side:
  in /g the tip is on B's bottom edge at (78.434, 113.353), on a slot bottom of 113.

| Block | n | H_L | D | crossings on L (y) | crossings on R, tips (y) |
|---|---|---|---|---|---|
| a, two | 2 | 48 | 59 | 52.414, 19.586 | 52.37, 19.63 |
| d, eleven | 11 | 48 | 59 | 52.414, 49.131 ... 19.586 (pitch 3.283) | 52.37, 49.096 ... 19.63 |
| e, nodesep 140 | 3 | 48 | 181 | 43.232, 36, 28.768 | 43.289, 36, 28.711 |
| f, L short, R tall | 3 | 48 | 59 | 105.414, 89, 72.586 | 105.37, 89, 72.63 |
| g, L tall, R short | 3 | 154 | 59 | 141.389, 89, 36.611 | (78.434, 113.353) on B's bottom, 89, (78.434, 64.647) on B's top |
| h, `B -l-> A`, tail B tall, right | 3 | 48 | 59 | tips 105.414, 89, 72.586 (heads on L) | path starts 105.37, 89, 72.63 |
| n, 11 member links, nodesep 140 | 11 | 295 | 181 | 203.278, 194.523 ... 115.722 | 204.975, 195.88 ... 114.025 |
| community diagram (Windows render) | 11 | 388 | 373 | 340.465 ... 71.535 (pitch 26.893), x 276.14 | 318.755 ... 93.245 (pitch 22.551), x 415.976 |

Over blocks a to q, u to y and the throwaway probes, every neighbouring flat pair without a label matches the rule
to within 0.353 px at both ends. That covers 1 to 6 and 11 links, equal and unequal heights, wide boxes, nodesep 1,
18, 60, 80, 100, 140 and 300, the node kinds in the table above, and the community diagram (0.138).

**Left to right.** The flat pair stands one above the other. With x and y swapped, the same rule gives the fan's
**shape**:

- The curve runs between the two slot centres. They share the column centre `cx`, and D is the vertical distance
  between them.
- The offsets are horizontal, `o_i = W_low x (1/2 - i / (n - 1))` towards +x. `W_low` is the **slot width of the
  lower node**, and only of that one.
- The **first declared link is the rightmost**.
- Each link is clipped at both slots in the same way.

Evidence:

- /p: three links at x = 44.604, 30.335 and 16.067 on 41-wide slots.
- /q: the 191-wide node is lower, so the outer curves leave the narrow upper box through its sides (x 122.071) and
  enter the wide one through its top.
- The throwaway probes `x-ltr-wide-top` and `x2-ltr-wide-bottom`: swapping which node is wide swaps the fan.

In both LTR blocks the origin is the left operand and is on top, so the paths run downwards; this agrees with the
origin rule above, but a `-l-`, `-u-` or head-at-origin link in a left-to-right flat pair was not probed. In
left-to-right diagrams `-d->` links run between ranks and keep 11.4.

**Not covered by the rule.**

- **Pairs that are not neighbours.** The rule needs the two nodes next to each other in the rank. With another node
  between them the links run above the middle node as two- and three-segment curves (/t). A package can cause this
  even when the source does not suggest it: in /z, tall `A` and short `C` are in package `P` and tall `B` is
  outside, with two `A -r-> B`. The rank order comes out B, C, A (x 6, 79.5, 140), so A and B are not neighbours and
  both links are three-segment curves over C, not a fan. Without the package (probe `e2-node-between-unlinked`) the
  order is A, B, C and the pair fans as the rule says (141.389, 36.611).
- **Labelled flat parallel links** take another route. The gap widens to fit the labels. The first labelled link is
  straight on `cy` with its label above it. Further labelled links alternate below and above as three-segment curves,
  with label baselines 26 apart (/r: 41.495, 67.495, 15.495; the first link is at y 49). When the set mixes labelled
  and unlabelled links, the labelled one takes the centre and the others bend round its label, unevenly (/s: the
  first starts 1.3 below `cy`, the third rises to 23 above it).

### 16.4 Rank spread of the rest (confirmed, unchanged)

`--` and longer, `-up-`, `-down-` and hidden forms keep sections 3 to 5. The new probes add: three flat edges among
three nodes put all three on one rank (LAY-22/m, o); a flat edge to a node that has no other constraint puts it on the
chain node's rank (LAY-18/ze: N beside B).

### 16.5 Order inside a rank

Measured (LAY-19):

- Within a rank the initial order is the order in which the nodes were **created**: explicit `class` (or other
  declaration) lines in their order, a node first named in an edge at that edge. A fan-out `R --> N3, N1, N5, N2, N4` over
  nodes declared N1..N5 draws N1 N2 N3 N4 N5 (LAY-19/a); declared N5..N1 it draws N5..N1 (/b); with implicit nodes it
  draws them in edge order (/c); N2 declared and the rest implicit draws N2, then N3 N1 N4 in edge order (/e); a root
  declared last changes nothing (/d); fan-in is the same (/f); two levels draw each rank in creation order and children
  stay under their parent (/g: B before A because B was declared first, B2 B1 A2 A1).
- The order is then improved only by removing crossings: LAY-19/j (P2, P1 declared; P1 - X, P2 - X, P2 - Y) draws P1 P2 /
  X Y with no crossing, against the creation order P2 P1; LAY-19/h (a complete 2 by 2) keeps the creation order (the
  crossing cannot be removed); /i keeps B before C (declared) although the edge to C came first.
- Implementation notes (decision 1325): the order is seeded by node creation order (a long edge's dummy nodes sit just after
  the node above them), crossing removal sweeps only the real-node layers and re-derives the dummy layers from them, and a
  hint or flat edge puts its target right beside its source in statement order; a plain flat edge whose tail is alone and
  whose head already stands in a block goes right before the head (LAY-22/c, the `Attachment-map` file).
- The statement in section 10 that siblings follow the order of the edges was wrong (LAY-01/b, k had edges and nodes in one
  order); the corrected rule above is what LAY-01 shows too (LAY-01/k declares A5 first and gets A5 on the left).

### 16.6 One rank grid across containers

Measured (LAY-21): the oracle ranks **all nodes of the diagram on one grid** and draws containers around the ranks their
members occupy. A flat edge or a `-left-`/`-right-` hint between nodes in different containers is honoured by putting the
two nodes on the same rank, which shifts the whole container down:

- `A1 - B1` with chains A0 to A2 in P1 and B0 to B1 in P2: B0 shares a row with A0 and B1 with A1 (LAY-21/c: y 47, 131).
- `A2 -right-> B1`: B1 on A2's row and B0 on A1's, so P2 hangs one rank lower and the gap A0 to A1 inside P1 is 99 instead of
  84 (LAY-21/d: A at y 47, 146, 230; B at 146, 230; the canvas is 15 taller than in /c).
- A node outside a package on a flat edge with a package member is on that member's row (LAY-21/f: X at y 131 with A1);
  inside a nested package the same (LAY-21/g: B0 on A1's row 189).
- LTR the same by columns (LAY-21/i: A2 and B1 in the column x = 204).
- When both ends are the first rank of their containers nothing special happens (LAY-21/a, b, h, j).

Corpus: with the rank axis read correctly 26 of the 76 failing files have the failing pair across containers (usually
`-right->`/`-r-` between actors or use cases in two packages) and 1 more has both kinds (16.7).

Implementation note: a container that holds the endpoint of a flat or left/right edge is aligned on that member, not
on its top edge, so that a container whose first member is not on the shared row hangs lower (LAY-21 all pass);
fractional rank positions are rounded to the nearest pixel (the oracle's band tops are, floor was 1 px off).

### 16.7 Vertical alignment (straight edges) and what "same rank" means to the comparator

LAY-20 (edge by edge, difference of centre x, official / ours; |d| <= 1.5 means straight):

| Shape | Official | Ours |
|---|---|---|
| chain (any widths), single child under wide parent | 0.2, -0.2, -0.1 / 0.0 | same |
| parent with 2, 3, 4 children | centred (+-30), middle child straight (3), midpoint of the middle pair (4) | same to 1.5 |
| unbalanced tree R, A with 3 children | A over its middle child (-0.1) | -4.6 |
| diamond, fan-out then merge | straight over the middle | same |
| `A -> B -> C` with a long `A -> C` | A and C straight, B 23.8 off | B 13.8 off |
| R with two children each with one child | 2.1 and 2.9 off | 8.6 and 0.4 |
| P, Q with C; Q with D (LAY-20/m) | P over C exactly (0.0), Q over D exactly (0.3), Q-C diagonal (-60.1) | C between the parents: +12.0, -47.6, +12.8 |

The oracle moves each parent over **one** of its children (and a child under one parent) where that costs nothing else,
so several edges are exactly vertical at once; ours settles on compromise positions between several neighbours. This is
a property of the x coordinates, not of the ranks. In 2,883 edges between consecutive ranks of the cluster-free TB
files of the corpus the oracle draws 492 (17%) exactly vertical (80% of the chains of one parent to one child), ours 462,
but **the sets differ**: 140 vertical in the oracle only, 110 in ours only.

**The comparator's rank axis.** `ModelComparator.graphGeometry` and `GraphInvariants.violations` take the diagram as
left-to-right when the summed horizontal extent of the links exceeds 1.3 times the vertical one. That holds for 331 of
the 750 graph files with an SVG on both sides, but only 70 sources say `left to right direction`: **273 files get the
wrong axis**. For those, "ends on one rank" becomes "ends with the same centre x" (a vertical edge) and the invariant
asks ours to be straight in every edge the oracle draws straight (to within 6). Of the 81 files failing I3, **59 fail
only on that artifact and 22 on a real same-rank edge** (20 forced by a `-`, a hint or a flat parallel edge, 2 incidental).
Using the real direction (from the source) the same measurement (a re-implementation of the check that agrees with the
stored verdict on 747 of 750 files) gives 76 failing files, but a different set: 31 stay, 47 now pass and 45 fail that pass today (mostly the HL7-cz hub files and the cross-container ones of 16.6,
which are real). Definition change is the owners' decision (D16); the numbers above are the evidence.
The owners decided (1348 section 5): the declared direction sets the axis, the links only when the source declares none; implemented in decision 1353, which also measures what treating an undeclared diagram as top to bottom would do.

### 16.8 The T2 failures of the stored corpus run (2026-12-03)

Graph family: 758 files, 596 pass T2, 162 fail. Files per invariant (a file can fail several): same rank 81, edge
through a node (I8) 29, node gap < 17 (I10) 29, main direction 23, label over a node (I9) 18, containment 11, canvas area
9, no SVG 5, containment of a cluster (I7) 5, overlap (I6) 3. Exclusive classes:

| Class | Files | Notes |
|---|---:|---|
| same rank only, comparator axis artifact | 51 | 20 class, 25 description, 5 object, 1 state; 16.7 |
| same rank only, real same-rank edge | 20 | 16 class, 4 description; 16.1, 16.3, 16.6 |
| same rank and other invariants | 10 | 7 class |
| main direction only | 19 | 8 where **every** link is flat in the oracle (16.3), 11 others (all TB sources; ours is taller) |
| node gap (I10) only | 14 | 8 involve a note `GMN*` that ours puts beside its node with gap 0.0 where the oracle has it elsewhere; flat labelled edges 15 to 16.6 px (section 7: gap = nodesep + label + 4.2) |
| canvas area only | 9 | 2 activity (area 0.53), 5 class, 2 description; `styling.puml` 7.7, `emsBody-map` 4.5 |
| no SVG | 5 | description |
| the rest (edges through nodes, labels over nodes, containment, overlap) | 34 | not rank constraints |

Sizes of the same-rank misses (the 81 files, by largest miss of a file in px along the comparator's axis): 6 to 10: 2; 10
to 20: 3; 20 to 40: 11; 40 to 80: 17; 80 to 160: 16; 160 to 320: 19; over 320: 12; 116 failing pairs, median 83. **None
is jitter**: the 6 px tolerance is not what separates the files; a node is in another place. Real same-rank edges miss by
whole ranks (62 = one rank of 26.5 high nodes and the default gap in the HL7-cz family, 92, 105, 124 in the attachment
maps). BatchAnalysis and Stability (main direction, ours 1513 by 1527 and 2126 by 1694 against 2433 by 1034 and 2722
by 1137) are a different cause: package-to-package edges in a mixed object and use-case diagram, where the oracle's
containers span several ranks of the one grid and overlap in extent along the rank axis, while ours stacks each container
as one box (decision 0500 deviation); they belong with 16.6.

### 16.9 Not explained

- Status after decision 1325: LAY-18/q, y, z, zc and k are the only probe blocks of LAY-18 to LAY-22 the engine does not
  match (k: a right hint 0.1 px off after positioning). PRE-12 (`a -[hidden]R- b` beside `a --> b` and `b ..> a`) is the
  one probe the new model moved away from the oracle: the oracle keeps the two nodes on two ranks, which 16.3 ("any flat
  edge makes the pair flat") does not predict; the headless hidden edge with an initial after the bracket may not be a
  hint at all.
- LAY-18/q, y, z, zc: a hub H1 with two lower partners and a second hub H2 on a flat edge to H1: the oracle puts H1 on
  H2's rank (one rank above the optimum of 16.1, total length +1). Edge order does not matter (q, y, z). It looks as if
  a flat edge between two hubs is honoured at the expense of the hub's other flat edges; /u (one partner) and /t do not
  show it.
- The tie rule in 16.1 is a fit to six observations (median rounded up), not a derivation.
- Why the oracle straightens edges as it does (16.7): the objective that explains LAY-20/i (the long edge straight, the
  short chain node pushed aside) and /m (each parent over one child) is the classic "sum of weighted horizontal edge
  lengths, long edges counting more" from the node-placement step of Gansner, Koutsofios, North and Vo (1993); that is a
  hypothesis from the probes, not a measured rule.

## 17. Notes in graph diagrams: placement, order, pointer (M5, measured 2026-12-03)

Scope: class, object, description (component, deployment, use case), state and old-style activity diagrams. Probes:
`LAY-23` (side notes beside siblings), `LAY-24` (top and bottom), `LAY-25` (floating notes), `LAY-26` (note on link),
`LAY-27` (notes and containers), `LAY-28` (note attached to the last element), `LAY-29` (the other families), `LAY-30`
(unlinked nodes, found on the way), `LAY-31` (controls for the crossing rule). Same oracle and conventions as section 0.
This section completes section 12; where they differ, this one is the newer measurement. `docs/decisions/1331-note-placement-spec.md`
holds the design choices.

### 17.1 What a note is

- A note is a node of the layered layout, drawn as an outline path (rectangle with a folded top-right corner and, for an
  attached note, a **pointer** notch) plus a fold path. Its size is section 12's (width = widest line + 21, height = 15.311
  per line + 10).
- Its entity id is `GMN<n>` with n equal to the entity's own id minus one, and that id is one counter shared with links
  (each side note in the probes took three ids: LAY-23/a `GMN8`, /j `GMN6`, `GMN9`, `GMN12`). Do not compare names (T1-J).
- A **side or top/bottom note** has a pointer and **no `link` element** (LAY-23/a). A **floating note with one link**
  has a pointer and no link element either, whatever the link: `N .. X` (LAY-25/a to c), `N - X`, `N ... X` (e to g) and
  `N --> X` (q); the `link` elements of those diagrams are only the ordinary edges. A floating note with **two or more
  links** stays a free note: no pointer, plain fold outline, and one dashed `association` link element per target
  (LAY-25/h: `N .. B`, `N .. C` give two links from the note's bottom to the tops of B and C). A note on a **package**
  has a dashed `link` and no pointer (LAY-27/c, l). A **note on link** is part of the link group, has a fold and no
  pointer (17.7).
- The note is created at its statement, after everything declared before it. For ordering this matters (17.3).

### 17.2 Rank and offset

TB diagrams (LTR in 17.6):

| Statement | Rank | Position |
|---|---|---|
| `note left of X` | X's rank | a node of the rank, in X's rank slot to the left of X: body right edge to X's left edge gap 18.4 (17.5 to 19.2, 33 measured pairs) |
| `note right of X` | X's rank | body left edge to X's right edge gap 18.4 (same) |
| `note top of X` | rank above X | centred over X when nothing forces it away (LAY-24/b: X centre 26.0, note body 11.5 to 40.6); rank gap from the note's bottom to X's top 35.9 (36) |
| `note bottom of X` | rank below X | same, gap 36 (LAY-24/k: X bottom 144.0, note top 180.0) |

- Top and bottom notes take the adjacent rank. When that rank holds other nodes the note is one more node of it, placed
  by the order rule of 17.3, and it is **not** forced above its target: LAY-24/a (`note bottom of A`, A with children B
  and C) puts the note on the children's rank to the right of C (body x 124.5, y centred on the rank at 107.5), the
  pointer slanting back to A's bottom at (100.3, 60.3); LAY-24/b (`note top of B`) puts it on A's rank, left of A
  (body x 11.5 to 40.6, centred over B at 26.0 only because A was pushed to the right, A at x 61). Only in an otherwise
  empty rank (LAY-24/d, e, j, n) is the note centred on its target.
- A note does **not** move any node to another rank (LAY-23/a to e: A, B, C, D at the same y with and without the
  note; only x moves). Ranks are decided first. A left/right note is an edge of length 0 between the note and its target
  (a flat edge, section 16.1); a top/bottom note is an up/down hint edge of length 1, exactly like `-left-`, `-right-`,
  `-up-`, `-down-` between ordinary nodes (sections 4 and 16.1). Every observation of LAY-23 and LAY-24 (36 blocks) is
  consistent with that equivalence for the rank.
- Heights do not matter for the rank: a note 132.5 high beside a node (LAY-23/h) is centred on the rank line like any node
  and widens the band (the canvas reaches 244).
- The gap is measured from the note's body, not from the text; a 325.7 wide note (LAY-23/m) is placed at the same
  18.4 gap.

### 17.3 Order: a note is a hint edge with a newly created node

The order inside a rank is the creation order with hint edges applied (16.5), the note being a node created at its
statement, so **after** every node declared before it. In statement order:

- `note right of X` acts as `X -right-> N`: N is inserted **directly after X**, X keeps its place.
- `note left of X` acts as `N -right-> X`: X, **with the hint block it already heads**, moves to directly after N; N
  stays at its creation position, which is the end of the rank's nodes created so far.
- Top/bottom notes: the same in the adjacent rank (`X -down-> N`, `N -down-> X`).

Measured (LAY-23, TB, A the parent, siblings created in the order shown, note last; `[ ]` marks a block):

| Block | Statement | Rank order, left to right |
|---|---|---|
| a | siblings B C D, `right of C` | B [C N] D |
| b | siblings B C D, `left of C` | B D [N C] (C jumps behind D) |
| c | siblings B C, `right of C` | B C N |
| d | siblings B C, `left of B` | C [N B] (B jumps behind C) |
| e | siblings B C, `right of B` | [B N] C |
| k | `right of B`, `left of C` | B N1 N2 C |
| l | `left of B`, `right of C` | C N2 N1 B |
| j | siblings B C, `right of B` (one), `right of B` (two), `left of B` (three) | C N3 [B N2 N1] |

Block j shows two more points: several notes on the **same side** of one target stack outward with the **first declared
the farthest** (each new `right` note is inserted directly after the target, pushing the earlier one away), and a hint
block moves as a unit. The pointer is decoration; no position depends on it. The statement of 16.5 already covers
ordinary hint edges; the implementation can treat a note exactly as the edge it is equivalent to (fix 2).

### 17.4 The pointer

- Tip position: the point where the line from the target's centre to the note's centre crosses the target's border. For
  a note on the same rank (centres at the same y) that is the middle of the target's side with a horizontal pointer
  (LAY-23/a: C spans x 64.0 to 105.7 at centre y 120.0, tip at (106.1, 120.0)).
- The tip is **not exactly on the drawn edge** of the target and the offset is not constant: for the 33 straight
  pointers of the stored corpus the tip is -0.41 to +0.78 from the edge (median +0.25), and the probes give +0.4 to +0.6
  (LAY-23/a: C's right edge 105.66, tip 106.1; LAY-29/a: 55.66 and 56.36; LAY-29/g state: 56.0 and 56.4; LAY-29/m object:
  39.7 and 40.2). It looks like the pointer is computed from the target's unsnapped position while the box is drawn
  at a whole-pixel x; I could not fit the offset exactly, so the exact rule is **unexplained**. Our renderer puts the tip
  exactly on the edge (offset 0.0), which makes the node-gap invariant I10 report a gap of exactly 0.0 where the oracle's
  pair has -0.14 to -0.35 or +0.2 (a negative gap does not fire I10): 10 corpus files fail only because of that
  (17.11). Moving our tip 0.2 **into** the target (the pointer base `at +- 4` unchanged) fixed all 10 when applied to
  the stored snapshots of our output (753 graph-family files: +10 at T2, none lost at T0 to T3). That is an engineering
  choice that makes the pair's gap negative, not the oracle's rule (decision 1331, alternative 2).
- The pointer base is on the note side that faces the target, 8 wide, at the note's vertical centre for same-rank notes.
  For a note on another rank (top, bottom, floating) the pointer slants from the facing side of the note body to the tip
  on the target border (LAY-24/a, f, g: tips (100.3, 60.3), (105.6, 95.8), (61.4, 95.8)). The base geometry of slanted
  pointers is measured only through its tips and is **not specified**.

### 17.5 Floating notes (`note "text" as N`, `N .. X`)

The edge decides the rank like any edge between ordinary nodes (16.1), the note being an ordinary node of an edge
that has no link element:

| Statement | Result | Probe |
|---|---|---|
| `N .. X` (note first) | N one rank above X, tip at X's top | LAY-25/a, b, c, j (`N -down- X`), m |
| `X .. N` | N one rank below X | LAY-25/d |
| `N - X`, `X - N` | N on X's rank, N left of X for `N - X` | LAY-25/e, f |
| `N -left- X` and `X -left- N` | same rank, hint order | LAY-25/k, l |
| two floating notes, each with one link, to one target | the same rank above, left to right in creation order | LAY-25/o (N1 x 66, N2 x 128) |
| note not linked | an unlinked node: part of the unlinked-grid rule, 17.10 | LAY-25/p |
| two targets of one note (`N .. B`, `N .. C`) | N one rank above the upper target, free note with two dashed links, no pointer (17.1) | LAY-25/h, i |
| LTR | rotated like any edge | LAY-25/t, u |

### 17.6 LTR (`left to right direction`)

The sides of `left/right/top/bottom of X` are **the sides on the page**, not in the rank direction (LAY-23/n to q).
Because the rank axis is horizontal there, a `left` or `right` note goes to the rank before or after X's (it is a hint
edge between ranks) and a `top` or `bottom` note is a neighbour of X inside X's rank, above or below it. LAY-23/n: A, B,
C with `right of B`, `left of C`, `top of B`, `bottom of C`: the right note at x 162 (tip on B's right edge, at B's
centre y 79.5), the left note of C at x 14.5 to 39.3 in A's column (tip on C's left edge 83.8), the top note at y 12 to 37.3
and the bottom note at y 188 to 213.3 in the columns of B and C (gap to the target 18.2 along the cross axis). The gaps
along the rank axis are the ordinary rank gap. Implemented (decision 1334): the engine no longer rotates the note hints in LTR.

### 17.7 Note on a link

`note on link` / `note left|right|top|bottom on link` (LAY-26):

- TB: the note body is **edge x + 5**, 88 wide for the one-word text of the probes, at mid-height of the edge.
  The rank gap **grows to 71** (36 plus 3.7 plus 25.3 plus 6, LAY-26/a: A bottom 60, B top 131). Because the note
  sits right of the edge, the canvas right margin is **+6** (ours +16).
- A labelled edge plus a note: gap 88 (LAY-26/e: A bottom 60, B top 148): the label (text x 68.5, baseline 91.6) and the
  note below it (y 100.3 to 125.3) are stacked to the right of the edge; the label is not displaced sideways.
- A two-rank edge (`--->`): the note sits at the mid-height of the long edge, gap 109 from 60 to 169 (LAY-26/g).
- Flat edge (`->`, LAY-26/d): the note sits **above the line**, the two nodes' gap becomes note width + 28.3 (116.3 for
  the probe: A right 47.7, B left 164.0) and the canvas height does not grow.
- `note on link` binds to the **last link written before it** (LAY-26/b: the second of two edges; /c: the second edge of
  a chain; /l: each note on its own link; a note on link after a note on link of another statement is independent). With
  no link at all the oracle reports an error (the probe was dropped, no SVG). A node note written after a link note
  is drawn as usual (LAY-26/k: `GMN4` right of A on A's rank). Implemented (decision 1334): the label is stacked above the
  floor-sized note box, the note x is edge+5, the canvas margin is label right + 7 (the oracle's is +6 in the file; the 7 is
  the engineering choice that keeps the stored cases within a pixel).
- `note bottom on link` and `note right on link` (LAY-26/i, j) put the note at the same place as the plain form (body
  x 32, y 83 to 108); only the text differs, which is why those canvases are narrower (70 and 68). The side words of
  section 12 are therefore not a position in TB diagrams; `left on link` in LTR is LAY-26/f only.
- Multi-line, coloured (`#pink`) and bidirectional-edge variants (LAY-26/h, m, n) differ only in the note's size, fill
  and the edge's two arrowheads.

### 17.8 Crossing removal: where the oracle and our engine differ

The orders of section 16.5 (creation order, then crossing removal) hold for notes as for plain nodes. The probes of
LAY-31 isolate the one case where the two results differ; the note is not the cause, a plain node behaves the same:

| Block | Source | Oracle (rank 0 / rank 1) | Ours |
|---|---|---|---|
| a | `A B C N`, `A-->B`, `A-->C`, `N .. B` (N a class) | N A / B C | A N / C B |
| b | the same with a floating note N | N A / B C | A N / C B |
| g | `A B C N`, `A-->B`, `A-->C`, `N --> B` | N A / B C | A N / C B |
| c, d, h | the same with N **declared first** | N A / B C | N A / B C (same) |
| i | `N --> C` (the last child) | A N / B C | A N / B C (same) |
| e, f | an X of two chains, `U1-->L2`, `U2-->L1` | U1 U2 / L2 L1 | the same |

So, when a node N declared last (the creation order starts A N, B C and the edge N-B crosses A-C) has to be uncrossed,
the oracle moves **N in front of A** and keeps the lower rank in creation order (B C); we reorder the lower rank (C B) and
leave N behind A. Both orders have no crossing; the difference is which of the two layers gives way. A sweep that starts
with the *upper* layer would explain a, b and g but not e (there the oracle's result is the lower layer reordered); no
single sweep direction explains all, so the rule is **not understood** (the same 16.9 family). It is the main unknown
behind the six N1 corpus files (17.11).

**Attempted in decision 1334 (D15, two attempts):** a sweep that starts with the upper layer reproduces LAY-31/a, b and g.
On the corpus it loses files (T2 -4/+1, then -3/+0 with a narrower variant; the I10 pairs depend on which neighbour gets
which side). Reverted; the rule stays unexplained. Also found: LAY-31/e and f are separate components (the X cross is
not connected to the fan), so they do not constrain the sweep direction.

### 17.9 Notes and containers

- A note declared **inside** a package block, or next to a member by qualified name, is a member of the cluster
  (LAY-27/a, b, e, h; `P.GMN5`).
- A note declared **outside** the package whose member it names is drawn **left of the cluster, whatever side was
  written**: `right of A` with A in P (LAY-27/f, /j) and `left of A` (/d) all give the note on the rank of A, at the far
  left or just right of earlier nodes (/d: X at x 6, note 65 to 94, `P.A` at 126.5), the pointer tip (pointing right)
  on A's left border (/f: 67.2, A at 67.5; /d: 126.2). In /d the order is X [N A] as in 17.3 (N created last and
  `left of`, A moves behind it). The rank grid is global (16.6), so the note's presence moves the whole cluster right.
- A note on a package (`note right of P`, LAY-27/c; `top of Q`, /g) is drawn at the far left of the rank, no pointer,
  with a dashed link to the cluster. `note left of P` (LAY-27/l, P with an edge to X below) put the note on the **right**
  of the package instead, centred on the member A's rank (y 97.4). That is **unexplained**: both probes are one
  observation each for packages.
- Padding of a cluster that contains a note: 16 on the sides and bottom, 43 on top (title), equal to a cluster of nodes.
- A bottom note inside a package adds a rank **to the cluster** (LAY-27/b: P from 4 to 172 for one member and one note),
  and an outside node linked from the member shares that rank beside the cluster (LAY-27/k: X at the note's rank,
  y 131). Our engine stacks a cluster as one box (decision 0500) and cannot reproduce that; fix 6 stalled for these.

**Implemented in class diagrams (decision 1334):** an outside note is a root-level node, ordered as a hint to the
cluster (left of it whatever side was written) and anchored on the member's row; the cluster no longer widens. A
counter-example is CLS-28/o: `note right of A` outside P, with an edge `A --> B` to a root-level B, is drawn **right** of
P in the oracle's output; the rule above gives left, and the difference is not explained. Description diagrams still put
the note in the target's container. **Refined in 20.4 (R-N1, R-N3):** the membership follows the text for description diagrams too, and the side of an outside-declared note (far left or right of the cluster) depends on whether an outside node is linked to the cluster; the CLS-28/o counter-example is the anchored case.

### 17.10 Unlinked nodes (found in LAY-30, not note-specific)

Section 6 says unlinked nodes sit in a grid. The grid is not at the right of the diagram: **a run of consecutive
unlinked nodes in creation order is one component, its position follows its first node's creation index among the
components**, a component being any connected group (or a note with its target). Measured:

| Block | Source order | Result |
|---|---|---|
| a | A, B, C unlinked then `B --> C` | A, then the linked component (B above C) to the right |
| b | B, C linked, A last | linked component first, A right of it |
| c | A, D (two unlinked), then B-C | A D one row, then component B-C |
| k, l | three and four unlinked, then B-C | grid of 2 columns (3: A D / E; 4: A D / E F), then B-C |
| e | B, note right of B, then A | the pair (B + note), then A at the right |
| m | the same with LTR | same, along the cross axis |

The grid is two columns wide for n = 2 (one row), 3 and 4 (two rows), filled in creation order, rows on the ordinary
rank pitch (y 12 and 96 in LAY-30/k, l); I measured n up to 4 only, `ceil(sqrt(n))` is a guess for larger n. Ours puts
the unlinked grid at the right regardless of creation order. Implemented (decision 1334, `LevelLayout`): runs and components share one
sequence by first creation (a component with a note follows the head of the note's hint block), reversed in LTR.

### 17.11 The 19 corpus files and what explains each

Measured against the stored corpus run (`testdata/corpus/official` against the conformance snapshot, 2026-12-03).

| Group | Files | Cause | Rule |
|---|---|---|---|
| Tip only (10) | `HL7-cz/ps` `PS_Header-map`; `HL7/fhir-gender-harmony` `2023genderharmony`; `IHE-Germany/ITI.XDS.VS` `metadata`; `cqframework/cms-qmd` `logic-layers`; `hl7-eu/cancer-common` `CancerLogicalModel_LM` and `_LM_refs`; `hl7-eu/idea4rc` `EpisodeEvent-map`, `HospitalPatientRecords-map`, `Radiotherapy-map`; `servicewell...frenda-wof-connect-flc` `hsCharacteristics-bestpractice` | The one failing pair is a note and its target whose gap is exactly 0.0 in ours (tip on the edge, I10 with gap 0) and −0.14 to −0.35 or +0.2 in the oracle (a negative gap does not fire I10) | 17.4: tip 0.2 inside the target's edge. Simulated: all 10 gain T2, nothing else moves |
| N1 floating notes (6) | `uzinfocom-org/digital-health-integration` `screening-model-{en,ru,uz}`, `cancer-model-{en,ru,uz}` | The note-over-edge violations differ because the whole rank order differs: floating notes `N .. X` plus the crossing tie-break | 17.5, 17.8; needs the crossing rule (unexplained) |
| State (1) | `uzinfocom-org/digital-health-ig` `referral-states` | A note in the rank below and to the right of its state; I8 (edge through node) from an edge | State diagrams: rank rules of 17.2 apply; needs routing with the note as an obstacle |
| Other (2) | `nuts-foundation` `authorization-model-nictiz` (note 1.5 px off, plus a label overlap I9, G-4); `medcomdk/dk-medcom-ref-lm` `henvisningsmodel` (cluster layout differs, G-8) | Not note rules | Out of scope here |

### 17.12 Ranked fix list for the implementation session

1. **Pointer tip inset** (`graph/NoteShape.outline`): tip 0.2 inside the target edge (sign: toward the target's
   interior); base `at ± 4` unchanged. Expected **+10 T2** (the ten tip-only files), 0 losses in the 753-file simulation.
   Smallest change; do it first.
2. **Notes as hint edges, visual sides in LTR** (`layout/LayeredLayoutEngine` around lines 301 to 314,
   `layout/LevelLayout` around 189 to 224, `layout/Ranking`): a note is a node created at its statement;
   left/right of X is a flat hint `N -right-> X` / `X -right-> N`, top/bottom an up/down hint; the strict same-rank merge of
   notes in `Ranking` goes (the soft model of 16.1 already handles it); in LTR the visual side is not rotated.
   Probes LAY-23, 24, 28, 31 (partly). Expected: the order and rank of every side note; no single corpus file is isolated
   by it, but it is a precondition for 4 and 6 and for N1.
3. **Unlinked-run components** (`layout/LevelLayout`, `graph` builders): order components by first creation and form the
   grid from runs. Probes LAY-30. Expected: a general layout gain (not note-specific), unknown count, measure on the corpus.
4. **Note on link** (`graph` builder + `LayeredLayoutEngine`): the canvas right margin +6 instead of +16, the flat-edge
   case (note above the line, node gap = note width + 28.3), the edge label that is lost when a note is on the link, and the
   node note missing after a link note. LAY-26. Expected: a handful of files, none isolated yet.
5. **Crossing tie-break** (`layout/Ordering`): when a last-declared node must be uncrossed the oracle moves that node,
   we reorder the lower rank (LAY-31/a, b, g, LAY-25/b); follow-up of LAY-19. Unexplained; research first. Expected: the 6 N1 files plus an unknown number of ordinary diagrams.
6. **Cross-container notes and cluster rank sharing** (17.9; `LayeredLayoutEngine`): the note outside the package goes to
   the far left, a bottom note adds a rank to the cluster. Overlaps the old 0500 deviation; expect a stall (D15).
7. **GMN numbering** (T1-J): n = entity id − 1 with ids shared with links (17.1); only affects T1 name comparison.

**Reachable from the 19 files:** 10 solid (fix 1); 0 to 2 more if fix 5 happens to settle the N1 group (6 files, which
also need the crossing rule); 7 to 9 not reachable by note rules (referral-states needs routing, `authorization-model-nictiz`
and `henvisningsmodel` are other causes).

## 18. `scale N width` couples the font size to the natural width (T1 consequence, 2026-12-03)

`scale N width` multiplies the whole drawing by N / natural width, text included, so a T1 text word is `size x N / natural`. Two
layouts whose natural widths differ by 1 % give font sizes that differ by 1 % and fail T1 (the font size is part of the word
identity, decision 0002); the canvas is not in T1. Every corpus file below is therefore "correct except for the layout
width": the cause is not scaling, and not the link label font size of decision 1339 (which, apart from `overall-process`
= library `arrow` style, description.md 15.2, is the same coupling).

| File | Our natural width against the official | Remark |
|---|---|---|
| `davinci-pct/gfe_coordination` | 37 % wider | also the quote bug of description.md 15.4 |
| `order-statuses` | 34 % wider | |
| `sample` | 5 % narrower | |
| `flow` | 3.3 % narrower | |
| `fhir-sdhr` (the 2026-12-02 diagram) | 3.2 % | plus `%date('dd/MM/yyyy')`, which cannot match across days |
| `microbiology-workflow` | 1.5 % | |
| `2023genderharmony` | 1.3 % | plus blank-note-line NBSP and `hide "quoted"` (class.md 15.3, 15.6) |
| `concept-mappings` | natural 730 under the `scale 800 width` target, official 1047 | scale up in ours, down in the official |

These are layout matches of the graph engine (sections 16 and 17); none is fixed by a rule in this file. The files
whose natural width is within 0.3 % of the official pass. Decision for the owners: whether to pursue them or list them in
`exceptions.md`; see decision 1341.

**Update 2026-12-04 (decision 1350, [scale.md](scale.md)).** The rule is measured: `f = N / X` with `X` the unrounded natural width (canvas =
`floor(X) + 1`), `max` as `min(1, f)`, a cap of 4 for every form, last statement wins; ours implements it, so there is no scale-specific cause
for any of the seven files. What each needs is the natural width inside a window, because T1 rounds a font size to 0.1: `flow` `X` 719.0 to 725.4
(official 723.4, ours 699.4), `sample` 543.7 to 547.2 (546.7, ours 518.0), `order-statuses` 362.9 to 364.4 (363, ours 489), `microbiology-workflow`
1328.3 to 1333.3 (1328.4, ours 1348.0), `concept-mappings` 1045.2 to 1051.6 (1046.0, ours natural 730, so unscaled under `max 800`),
`2023genderharmony` height 500.6 to 502.0, in practice 501.96 (501.6, ours 503.0), `gfe_coordination` 1124.4 to 1132.9 (1131.0, ours 1139.0). The
table above is from the 2026-12-03 run and is superseded by scale.md section 6 (for example `gfe_coordination` is 0.7 % wider now, not 37 %).

## 19. Remaining graph T2 and T1 causes (spec session, 2026-12-04)

Spec session (oracle run, no library code, no build, baseline and comparator untouched). Source: the stored run of the graph
suites (class, description, state; 81 failing T2 files by a scratch re-run of the comparator, the scorecard counts 92), the stored official
output, and six probe cases under `testdata/features/common/` (`LAY-32` to `LAY-35`, `CMP-09-port-label-side-lr`, `CMP-20-anonymous-group-names`).
They sit in `common/` so that no suite scans them before an `ours/` snapshot exists; move them to `layout/` and `description/` with
the engine change. Decision: [1352](../decisions/1352-graph-t2-spec.md).

### 19.1 The comparator decides 21 of the files before layout does

Re-running the comparator in a scratch copy (stored `ours/` and `official/`, 755 files) with the three direction rules and the I10 floor:

| Rule | Graph T2 failures | Change |
|-|-|-|
| as built (infer from link extent, bias over 1.3) | 84 | |
| declared direction when present, else inferred (owner decision 1348) | 81 | 3 files gained, none lost |
| declared when present, else top to bottom | 72 | 24 gained, 13 lost |
| inferred, I10 floor not scaled by `scale` | 79 | 2 gained |
| declared else top to bottom, floor not scaled | 64 | 20 gained over the first row |

Only 13 of the 81 failing files declare a direction. Of 34 failures of "same rank in official, not in ours", 21 (18 flat, 3 clustered)
disappear when an undeclared diagram is read top to bottom, the PlantUML default; the 13 files lost by the same rule are
`imgReportAttach*`, `imgOrderAttach*` (link-extent bias 100 in the official drawing), `ActorsAndTransactions`, `Slicer`, `FHIRServer`,
`overview`, `data-model`, `high-level-overview`, `2023genderharmony` and `IDEA4RC_ModelOverview-no-colors`, where the inferred axis
passes and top to bottom does not (their real axis was not examined). Neither rule is the oracle's; the oracle knows the direction, the
comparator does not. **Status: measured, owner-decided (1348); the two rules differ by 11 files, so the inferred-else-top-to-bottom
disagreement is worth a second look at the comparator, not at the layout.** The unscaled I10 floor (spec 13: the gap floor is 17 for every
`scale`) accounts for 2 to 8 files that fail only because a scaled diagram's gap floor is scaled in the comparator.
**Decided (decision 1358): the comparator now reads the floor in layout units (`LayoutUnit`); `CancerDataEvolution2` and `5` gain T2, none is lost. Open for the owner: the same for an unscaled file with a small `nodesep` (5 files), which needs a floor derived from `nodesep`.**

### 19.2 Clusters rank globally; the engine lays each cluster out as a box

Probe `LAY-35-cluster-rank-grid` (8 blocks, `pr/cl1`); numbers are official unless marked.

- **R-C1 One rank grid across clusters.** Two clusters joined by `A1 --> B2` (e) are side by side with `A1`, `B1` on y 47 and `A2`, `B2` on
  y 131; P1 and P2 are both 195 wide. Ours stacks P2 below P1 (y 246, 330), as if the cross edge ranked the whole of P2 under P1.
  Edges between clusters are min-length constraints on the nodes (spec 16), not on the boxes. Same in `h` (flat links between the
  nodes: matches ours), `f` (`A1 --> B1`, `A2 --> B2`: stacked, 162 = 47 + 115; matches).
- **R-C2 The gap above a rank where a cluster starts is 51, not 36.** `d` (`X --> Y --> Z`, `Y - A2`, `A1`, `A2` in a package): `X` y 12 to 60,
  `Y` y 111, `Z` y 195 (to 243): `X` to `Y` is 51, `Y` to `Z` is 36. The cluster top sits 8 below `X` and its content 43 below that
  (spec 8: title 43, gap 8): 8 + 43 = 51. Ours adds the 43 to the usual 36 (79). `g` is the same inside one diagram: `A1` y 47 to 95, `A2` y 146 (gap 51)
  and `A3` y 230 (gap 36), because `A2` is on the rank where `P2` starts (`B1`, flat with `A2`). Pinned on two probes (d, g) and consistent with the
  8 / 43 numbers of section 8. Not probed: a cluster that starts below a cluster, a cluster whose first rank has a note.
- **R-C3 Cluster order is creation order.** `a` (two clusters, `B1 -> A1` and `B2 -> A2`, flat `==` inside each): P1 (created first) is left, x 14 to 86;
  P2 right, x 102 to 172; ours swaps them. The edge direction between the clusters does not reorder them. One probe; the corpus
  `Slicer` has the same signature.
- **R-C4 Two outside anchors on one cluster.** `c` (`X - A2`, `Y - A3`, `A1 --> A2 --> A3` in P1): `X` y 131 on `A2`'s rank, `Y` y 215 on `A3`'s,
  `X` and `Y` at x 6 stacked vertically. Ours puts `Y` on `A2`'s rank (y 148 beside `X`): the second flat link to the same cluster is not
  honoured. This is the corpus `Slicer` failure. `b` (two packages, `A2 - B3`, `A3 - B1` as in a "ladder") likewise: official `B1` y 230 on `A3`,
  `B3` y 398; ours aligns `B3` with `A2` and leaves `B1` at the top.
- **Not derived: the order inside a cluster in `f`.** `A1 --> B1` and `A2 --> B2` with no other links: P1 holds `A2` (x 30) left of `A1` (x 99), and P2 holds
  `B2` left of `B1`: the declaration order is reversed in both clusters (ours keeps it). `e` and `h` keep the order. The difference is two parallel
  vertical edges; compare section 19.3 (the same reversal of a pair of siblings).

**Implementation status (2026-12-04, decision 1359).** R-C1 (one rank grid; the parent level constrains members by row offset), R-C2 and R-C3 are built: every box of the probes has the official y, and T2 gained 12 files in all. The rank half of R-C4 follows from R-C1 (`c`: `Y` on `A3`'s rank); the side of the outside anchor and the order inside a cluster (`d`, `f`, `g`) are ordering questions that remain (19.3).

**Status (spec).** R-C1 to R-C4 pinned on the probes; they are the shared signature of the 36 clustered files with rank differences (42 clustered
files of the 81 fail). They are a change of the engine from box to rank grid (decision 0500's deviation), which is the largest item and the one most likely to stall;
R-C2 and R-C3 are independent of it and can be done first. The expected gain is not estimable from the probes: the corpus files combine
several effects (the 42 clustered failures split 8 on "same rank", 17 on I8, 10 on I9, 6 on I6, 4 on I7, 8 on containment and 6 on area).

### 19.3 Order within a rank (crossing removal): partial, not derivable as an algorithm

Probes `LAY-32-order-exhaustive-2x2` (all 96 distinct 2 x 2 graphs with a fixed creation order), `LAY-33` (150 random 3-rank graphs) and
`LAY-34` (120 random wider graphs). Findings:

- The initial order is not creation order. A breadth-first initial order from the first created node, followed by the median passes starting
  upwards (a bottom-up pass first), reproduces **all 96** of the 2 x 2 blocks and about 85 % of the random blocks.
- The remaining random blocks differ by a tie that the probes do not separate (equal medians, equal crossing counts, a different pick). A
  patched scratch engine (`-Dord.bfs`, `-Dord.upfirst`) that does exactly this moves **no corpus T2 file** (the failing count stays at 81). The up-first sweep also costs files, as decision 1334 found.
- **Status: partial; the tie-break is not derivable from outputs, and the rule that explains the probes does not explain the corpus.** The
  reversal in 19.2 (`f`) and the up-first sweep are the same kind of observation: a pair of siblings is placed the other way round when nothing
  separates them. Candidate exceptions (per file, decision 1348): a file whose only failure is "same rank in official, not in ours" with the
  rank axis measured as correct and a tie in the order; the flat files in that state (8 after the axis artifacts of 19.1) are listed in decision 1352.

### 19.4 Edge and label invariants (I8, I9) and the I10 floor

Updated 2026-12-04 ([decision 1360](../decisions/1360-graph-invariant-triage.md)). Not an oracle rule but what the comparator measures and what our drawing must therefore keep:

- **A note is the box that reaches its pointer tip.** The drawn note outline includes the pointer, so an edge or label that avoids only the body can still cross the pointer. The router keeps clear of the body plus the pointer for notes placed by a
  note attachment and for a floating note joined to one partner. Where the usual detours still cross a drawn box, the shortest path round the nearby boxes (corners of the boxes grown by 5) is used.
- **A label keeps 4 px from every node and note box.** It slides along the edge and to either side to the first place that fits; an end label also tries the other side and a place further along. Where no such place exists the first place is kept.
- **I10 floor from a declared `nodesep`.** The oracle keeps the declared `nodesep` between same-rank nodes (spec 7), so the floor is `min(17, nodesep - 1)` for a declared `nodesep` of 1 or more, otherwise 17, scaled by the layout unit. A stricter floor for `nodesep` above 18 is not used.
- **Remaining I8 and I9 failures** (13 and 10 files, per-file table in decision 1360) are note placement in clusters and floating-note size (spec request 4), cluster layout (request 5) or ordering (19.3).

### 19.5 T1 files of the graph family (13)

| File | Cause | Status |
|-|-|-|
| `using-rules` | anonymous group names: the oracle consumes two ids per `rectangle {`; see 19.6 | pinned (`CMP-20`) |
| `interaction_overview` (HL7Austria, 2 files) | `port` inside a bodied component in a class-mixed diagram is not drawn; also the label side; see 19.7 | pinned (spec description.md 15.5, `CMP-09-port-label-side-lr`) |
| `flow`, `sample`, `order-statuses`, `microbiology-workflow`, `concept-mappings`, `2023genderharmony`, `gfe_coordination` | natural width must sit in a window (decision 1350, scale.md 6) | **not derivable**: depends on the layout width of the file; candidate exceptions after the layout work, not before |
| `fhir-sdhr-resource-model` | `scale max 340 width` (475 texts differ in size, an eighth scale-width file: layout width) and a footer `%date(...)` (the clock rule is decision 1346); I9 of a link label (19.4) | **not derivable** (width) |
| `smart-trust` (3 files: `aggregation`, `verification`, `business_rule_validation`) | the oracle draws the material icons (`!include <material/...>`); ours reports an error and writes no SVG | not an exception: the material resources of decision 1349 (WP-5.6) |

### 19.6 Anonymous groups: names and ids (CMP-20)

`rectangle { ... }` with no name consumes **two** ids: a hidden one (N), then the group (N + 1). The group's `data-qualified-name` is `..N`; its members are
`..N.B`. In `d`: `..1`, id `ent0002`, member `..1.B` `ent0003`. In `a` (an entity `A`, a group, `C`, a group with two members, `F`): `A` ent0001, `..2` ent0003,
`..2.B` ent0004, `C` ent0005, `..6` ent0007, `..6.D` ent0008, `..6.E` ent0009, `F` ent0010. Nested (`c`): the child is `..1...4` (the parent's name, a dot, then
its own `..4`), id `ent0005`, its member `..1...4.D`. Ours writes `.0`, `.1`, `.3` (a single dot, a count that does not follow the hidden id) and one id per group. An anonymous
`package { }` is an oracle error in this version (not a case: the block was dropped from the probe because the oracle reports an error for the whole file).
Corpus: `using-rules` (3 groups `..1`, `..4`, `..9`) fails T1 on these names (12 objects missing, 12 unexpected, links by name). **Expected gain: 1 file.**
**Implemented (decision 1358):** the number comes from the one id counter, a hidden event per anonymous group; `using-rules` passes T1.

### 19.7 Port labels in a bodied component (CMP-09-port-label-side-lr)

Extends description.md 15.5. A component with a body is a cluster with a bold title (700), its ports 12 x 12 squares (fill `#F1F1F1`) on the boundary; in the
left-to-right layout the squares are stacked 42 apart. Labels, by declaration order, `A` above the square (baseline 15 above its top, 47.0 for a square at 62) or
`B` below (baseline 25.5 below its top, 171.5 for a square at 146): `n = 1` B; 2 AB; 3 AAB; 4 AABB; 5 AAABB; 6 AAABBB; 7 AAAABBB. The first
ceil(n/2) labels are above, except a single port, which is below. Probes `u2` and `u3` (ports with no link) are not this rule: `u3` is two columns, its labels B, A, B in declaration order; not specified. The corpus (4 ports, linked) is AABB, as the rule gives.
**Expected gain: 2 T1 files; their T2 is a different matter.**
**Implemented (decision 1358), with one correction:** the side follows the vertical position of the square after layout (the top ceil(n/2) are above), which is declaration order only when the engine does not reverse the component; the corpus `Medikation` declares `p4..p1`. The cluster outline is `ceil(title + 9)` wide and starts at the port centre - 3 (or - 16 when a label is wider than the title); a port box is as wide as its label.

## 20. Spec round 3A (2026-12-04): requests 1, 2, 3, 4 and 10 of decision 1360

Observation session (oracle 1.2026.10, smetana). Probes: `LAY-50` to `LAY-55` in `testdata/features/common/`, plus ad-hoc subsets of the `interoperabilitymodel` links (8100
renderings, not kept: described in 20.2). Each rule says whether it is **pinned** (a probe and the corpus agree), **partial** or **not derivable**. Decision:
[1361](../decisions/1361-spec-round-3a.md).

### 20.1 Cycles are broken by one DFS over all edges, flat ones included (requests 1 and 2; LAY-50, LAY-51)

**Model** (pinned: the blocks quoted below are reproduced by hand with it, none contradicts it; hint probes LAY-50 `h1` to `h5`, cycle probes `cy`, `tr`, `ch`, `lo`).

- Every link is a constraint `tail -> head` with a **length**: 0 for a flat link (`-`, `->`, `-left-`, `-right-`), `L - 1` otherwise (spec 16.1). `-up-` and `-left-` swap tail and head
  when the link is read; `[hidden]` links take part like any other (`h1/m`).
- **R-D1 (cycle breaking).** One depth-first search over **all** edges, flat ones included, decides which edge of every cycle is reversed. Roots are visited in **creation order** (an
  entity created by a `state "x" as y` or `agent` line counts at that line, an implicit one at its first link). The out-edges of a node are visited in **statement order**. An edge to a node
  still on the DFS path is a back edge: it is **reversed and keeps its length** (a reversed flat edge stays flat, a reversed length-1 edge stays length 1).
- **R-D2 (parallel edges between one pair, DESCRIPTION and STATE).** After R-D1 the edges of a pair that point the same way collapse to the **longest** (a pair is flat only when every edge is flat).
  This differs from the CLASS family (class, object, interface, circle), where **any flat edge makes the whole pair flat** (`pt-class-*`: `A -right-> B` with `A -up-> B` is one row, in the
  three orders; `pt-agent-*` and `pt-state-*` are one column, A above B). A link of the opposite direction in the same pair is not collapsed: R-D1 has already reversed it.
- Flat edges stay **weak preferences** whatever the DFS decides: in `tr/c-XYZ` the flat `X -r-> Y` is not honoured (Y is one rank below X), the length-1 edge is.
- `norank`, `linetype ortho` and `linetype polyline` change nothing in the rank (LAY-51 `a`, `b`, `c`, `d`, `f`, `h`, `k`): a `norank` link is simply not a constraint, a long arrow
  `Reader --> Repository` and a plain one give the same drawing.

Worked numbers (agent nodes, unit 72 per rank, A at y 12 is rank 0):

| Probe | Statements | Result |
|-|-|-|
| `h1/b-right-up` | `A -right-> B`, `A -up-> B` | A y 12, B y 84: the `up` edge (B -> A) is the back edge of the DFS from A, so it is reversed to A -> B and keeps length 1 |
| `h1/c-up-right` | `A -up-> B`, `A -right-> B` | the same (A y 12, B y 84): the creation-order root A decides, not the statement order |
| `h1/f-left-up` | `A -left-> B`, `A -up-> B` | A y 84, B y 12: both read B -> A, no conflict, length 1 |
| `h1/e-right-left` | `A -right-> B`, `A -left-> B` | one row (A x 6, B x 54): both flat, the cycle is a pair of flat edges |
| `cy/a-flat-tree-directed-back` | `A - B`, `B --> C`, `C --> A` | A and B y 12, C y 84: the DFS from A reverses `C --> A`; a ranking that takes the directed edges first sees `B --> C --> A` as a chain and gives three rows |
| `cy/c-created-C-first` | the same with C created first | C y 12, A and B y 84: the root changes the answer |
| `tr/c-XYZ` | `X -r-> Y`, `Y -r-> Z`, `Z -d-> X` | X y 12, Y and Z y 84: the length-1 edge is the one reversed (X -> Z), the flat edges stay |
| `h3/l-cycle3` | `A -down-> B`, `B -down-> C`, `C -> A` | A y 12, B y 84, C y 156: the closing flat edge is the back edge and loses (flat edges are weak preferences, spec 16): the chain keeps its three ranks |

**Corpus.** The three files are one cause:

| File | Why |
|-|-|
| `IHE/ITI.NPFS/actorDiagram` (request 1) | two links `-right->` and `-up->` between one pair, and `-left->` with `-up->` between another: R-D2 reads each pair as one non-flat edge, the diagram is top to bottom (area ratio 0.52 in ours came from a one-row reading) |
| `IHE/RAD.IDR/ActorsAndTransactions` (request 2) | `-down->`, `-up->`, `-[hidden]left->` and a `-[norank]->` link: top to bottom in every variant (LAY-51 `a` to `h`: with and without `linetype ortho`, with a plain, a long or no `norank` link, Reader created first or last); the `norank` link is not a constraint and the hidden flat link ranks Reader with Consumer |
| `IHE/pharm-mm/actors-transactions-prescription` (request 2) | `-d-` then a hidden flat chain `-[hidden]r-` and a `-u-` closing it (LAY-51 `j`): the `-u-` edge is the back edge of the DFS from P and is reversed, so C is one rank **below** S (y 156 against 84), which is the same-rank-pair distance of the stored RANK failure; without the `-u-` edge (`l`) all three are in one row. `linetype ortho` changes nothing (`k` = `j`) |

Status: **pinned**. Implementation note: `Ranking.breakCycles` runs the DFS over the directed edges only and adds the flat edges afterwards with a path check; that is the difference to R-D1. Expected gain: up to 3 files (decision 1360 table rows 8, 9, 10; the rule fixes the rank, the other invariants of the file are not checked here).

### 20.2 Legacy activity with direction hints (request 10; LAY-52)

A legacy activity `"A" -r->[label] "B"` is ranked by the same model as 20.1 (`-r-` flat, `-d-` length 1, `-u-` reversed length 1). A block with labels (`LAY-52/c`) is drawn as an activity diagram (one canvas,
no entity names); the same statements without `[label]` are a class-like diagram (`d`, equal to the class probe `b`), which is not the corpus case.

- `IHE/state_transition_ihe_pharm_whitepaper_hospital`: the only cycle is `In Progress -r-> Suspended` with `Suspended -d-> In Progress`; R-D1 reverses the second (the edge closing the cycle in statement order), as the oracle does. **Pinned** (the whole file is explained by 20.1, 1 file).
- `IHE/pharm-mm/interoperabilitymodel`: a cycle of two flat edges and one length-1 closing edge in which the oracle **keeps the length-1 edge and cuts a flat edge**. R-D1 (roots in creation order, out-edges in statement order) fits 94.6 % of 4869
  random subsets of its 13 links drawn from the stored output, which means it is right for most cycles but the file contains the others. Variations tried and rejected (one attempt each, D15): out-edges by hint class, by length, by head index or in reverse order;
  roots by in-degree or out-degree; incremental insertion with every natural edge order; a greedy feedback arc set. **Stalled: not derivable** from observations; the cause is the DFS's own visit order, which is unknown for this shape. 0 files.

### 20.3 Ports of a bodied component (request 3)

Extends 19.7. Measured on `CMP-09-port-label-side-lr` (left to right, ports linked to nodes outside) and on the `Medikation` ports of `ELGA-e-Medikation-R4/interaction_overview`.

- **Height of the bodied component** (pinned, 7 data points): `n` ports on one side: `n = 1`: **67**; `n >= 2`: `42 * (n - 1) + 36`, that is 78, 120, 162, 204, 246, 288 for `n = 2` to 7. The 12 x 12 squares are 42 apart, the first and last square
  18 from the top and bottom (`ELGA`: cluster 266.1 to 428.1 = 162 for four ports, centres 284.1, 326.1, 368.1, 410.1).
- **Vertical position** (pinned, 9 data points, each within 0.5 px): a port square is a node whose layout box is 6 lower than the drawn square (the box centre is the square's centre + 6). The cluster top is the midpoint of the **median interval** of the
  vertical positions that the linked nodes imply for the cluster, minus 6: for each linked edge take the partner's centre y minus the port's offset inside the cluster; sort; the interval is `[v((n-1)/2), v(n/2)]` (equal for an odd count); the cluster top is `(lo + hi) / 2 - 6`. Example `CMP-09-port-label-side-lr` with 2 ports: interval
  [44, 68], midpoint 56, cluster y **50**; 4 ports: [49, 73], 61, cluster y 55; 7 ports: [97, 97], 97, y 91; the single port: [25, 25], cluster y 19.
- **Width gap** (the x distance from the neighbouring column to the cluster): the corpus value 55.9 is **not derivable** (one observation, depends on the label widths and the rank gap together; the probes use one value).
- **Top to bottom**: the ports of a bodied component in a diagram without `left to right direction` are not measured here; the only observation is the corpus file. **Partial.**

Status: LTR **pinned**, TB **partial**. Expected gain: `HL7Austria/interaction_overview` (decision 1360 row 54; two stored files share the source): the I8 of 3.8 px is the port square 26 lower; with the position rule above the square should land within 0.5 px, so **1 file if the x gap is not needed for its edges** (not guaranteed).

### 20.4 Notes in clusters (request 4)

Probes: `LAY-53` (96 blocks: class and component, plain and with an outside node linked to the cluster, `note left/right/top/bottom of A/B/C`, note **declared inside** the package block `in-*` and **outside** it `out-*`), `LAY-54` (a floating note `note as N1`
with and without a link, inside and outside), `LAY-55` (`left to right direction`, 32 blocks). Class and component results are identical (the table below is class).

**R-N1 (membership, pinned).** A note is a member of the cluster **if and only if it is written inside the cluster's block**, for `note ... of X` and for `note as N`. This holds for description diagrams exactly as for class diagrams (all 96 blocks of `LAY-53`;
the corpus agrees where checked by geometry: `base_model` inside-declared notes inside, `MII-PRO`, `seguridad-mhd-xroad`, `layers` GMN117 and GMN120 and `ehds-actors-usecases` outside-declared notes outside, `layers` GMN17 declared inside inside). The note does not become a member because its target is one. It follows that an outside-declared note of a member is a **root-level node** (not inside any cluster box: `I7` is not violated by a note outside) and
that the stored output of `seguridad-mhd-xroad` (GMN34 y 41 to 156 above the consumer cluster y 172 to 383; GMN37 beside the provider), `layers` (GMN117, GMN120 outside, GMN17 inside `FHIR R4 Base` where it is written inside), `ehds-actors-usecases` (all three outside) and `MII-PRO` (all five
outside, above or below the packages) draw them that way. Our description path puts such notes in the target's container ("containment added" in 1360 rows 14, 15, 17, 21): **fix: apply R-N1 in the description diagrams**.

**R-N2 (inside-declared note, pinned).** It is an ordinary node of the cluster's level, with the rank rules of 17.2 to 17.4 applied inside: `left of A` is a flat edge `N -> A`, `right of A` a flat edge `A -> N`, `top of A` one rank above, `bottom of A` one rank below
(`LAY-53/in-*`). The cluster grows to hold it with the usual padding (16 on the sides and bottom, 43 on top). A floating note `note as N1` written inside is a member too: unlinked it is in the cluster's **first row, left of the other members** (`LAY-54/in-none`: N at x 30, A at x 94 on the same row; corpus `base_model`: `N1` of `orc` x 102 left of `bw` x 252 on the same row, `N2` of `Participation` x 154 on the row of `pers`, left of it). With `N .. B` it is also in the first row (the link has length 1, B is one rank below). With `N .. X` where X is an outside node already above the cluster by another link, `N .. X` is the **conflicting** edge of
R-D1 in the cluster grid (the note and its target's successor are on one row) and is reversed (consistent with both blocks, class and component): the note is below X, on the first row of the cluster (`LAY-54/in-X`, 2 of 2).

**R-N3 (outside-declared note of a member, pinned for the cases measured).** The note is a root-level node on the **rank** of its target (`left`, `right`) or one rank above (`top`) or below (`bottom`) it, the sides written for `left` and `right` are **not used** (the outputs of `left` and `right` are identical). Class, TB:

| Case (target in P, P of 3 classes A -> B, A -> C) | no link to P from outside | an outside node X linked to A (`X --> A`) |
|-|-|-|
| `left/right of A` | note on A's row at the **far left** (x 6 to 52), P shifted right by 54 (= note width + 8) | note on A's row **right of P** (x 162, P unchanged, 16 from its edge) |
| `left/right of B, C` | the same, on the row of B and C | the same, on that row (`anchored-left-B`: the tip is on B's top edge, (66, 187), the pointer slants over C) |
| `top of A` | note above P (y 4), cluster shifted down 33, centred on A | at the rank of X, right of it (x 88) |
| `top of B, C` | far left, on A's row (one rank above B) | right of P, on A's row |
| `bottom of A` | right of P (x 162), on the row of B and C | the same |
| `bottom of B, C` | below P, centred under B or C (y 223) | below P (y 279) |

The pointer tip is on the border of the target (17.4): for `left of A` at the middle of A's left side (84, 71 in the probe), on the border of the member that the line from its centre to the note's centre crosses. Left to right (`LAY-55`): the rank axis is horizontal; for a note **inside** the package `top of A` is one slot below A in the same rank and `bottom of A` one slot above A (a reversal of the sides on the page that the TB case does not show: `LAY-55/class-in-top-A` note y 124, A y 58; `bottom` note y 58, A y 102); `left` and `right` are the rank before and after. For an outside-declared note in LTR `top` and `bottom` of A give the same drawing, the note below the cluster (`out-top-A` = `out-bottom-A`, note y 202).
**Side tried and not applied (1365).** "Right of the cluster when a link from outside enters it, else on the left" was built (any of: a link with one end in the cluster, only links whose head is inside) against the corpus: it loses the two `layers` files (`eab-ph-core`, `niccoreyes`) and gains none. GMN120 (note right of `DownstreamPatient`) is drawn far left although `DownstreamPatient` is the head of a link from `PHCorePatient` in dot's direction (`--up-|>` reverses it), exactly like the cluster of GMN117, which is drawn on the right: the predicate is not "a link enters the cluster". `prescription` (notes right of two members of clusters that `FRMedicationRequest` links to as a whole) is drawn on the right in the oracle, in line with the probes; the difference to `layers` is not derived. `MII-PRO`, `screening-model-*` and `fhir-henvisning-logisk-model` fail on the order of nodes inside a rank (and, for the last, the main direction), not on the side of a note.
Status: **partial**: the rows above are measured on two shapes and agree with the corpus (`layers` GMN120: note x 11 to 152, far left, pointer to (1408, 884) across the diagram; `layers` GMN117: note right of the cluster's first rank). The choice between "far left" and "right of the cluster" for notes **in a larger diagram** (an outside anchor that reaches the cluster from another rank) is the crossing tie-break of 19.3 and is **not derivable**.

**R-N4 (floating note outside, standard).** `N1 .. X` makes N1 the rank before X (17.5), measured again on `screening-model-en` (left to right: N1 x 218 to 508 in the column before `ScreeningObservation` x 772; tip (771.3, 206.2) is the border point on the line from X's centre to the note's centre, 17.4). The vertical place within the column (between `ScreeningDocumentReference` and `ScreeningBreastBiopsyProcedure`) is crossing order: **not derivable** (19.3). **Pointer size**: not a rule: the tip is on the target and the base is the note's facing side, so the "546 wide" of ours is the note body plus the distance to the target; the stored bounding box of N1 (x 218 to 771) is the same.

**Per-file expectations** (the 12 files; what the rules above fix, what they do not):

| File | R-N1 | Other |
|-|-|-|
| `seguridad-mhd-xroad` | pinned: notes are outside the clusters (removes the two containment errors) | the two I8 crossings need the notes' ranks: LR `bottom of` an outside note is placed **above** its target here (y 41 above SSConsumer y 305) because the clusters are in one rank grid with other nodes: order, 19.3. Expected: containment fixed, I8 open |
| `eab-ph-core` / `niccoreyes` / `UPM-NTHC` `layers` | pinned: GMN117 and GMN120 are outside, GMN17 inside `FHIR R4 Base` | the file also needs `wrapWidth 150` and LTR (decision 1333, stalled) |
| `ehds-actors-usecases` | pinned: the three notes are outside (the cluster `Consumer actor...` is the only one) | two I8 crossings: `bottom of` a use case sits one rank below it, on the row of other use cases: 19.3 |
| `base_model` | pinned: three notes written inside `calc2`/`Participation` are members, `N1` and `N2` are first-row floating members | I8/I9 (the edge through a note by 67 px): ranks of the inside notes are 17.2 (e.g. `Note bottom of ambbp` y 799 to 855 is two rows below ambbp, which is the rank grid of 19.2): partial |
| `MII-PRO-Terminologie-Vergleichsmatrix` | pinned: the five notes are outside the packages, `top of` above and `bottom of` below | wide notes overlap nodes in ours: placement of root-level notes against the cluster boxes is R-N3 (the unlinked case): partial |
| `screening-model-en`, `-ru`, `-uz` | none (the cluster is `Pathology`, N1 is outside) | rank pinned (R-N4), vertical place not derivable (19.3) |
| `fhir-henvisning-logisk-model` | three outside-declared `bottom of`/`right of` notes | the file also reads an undeclared direction: partial |
| `microbiology-workflow`, `referral-states` (state) | no cluster | `note top of s1` and `note bottom of active` follow 17.2; in `referral-states` the note (x 452 to 829) is on the rank below `active`, **between** `completed` x 333 and `revoked` x 847: order, 19.3. The cycle `active --> onhold`/`onhold --> active` is reversed so that `onhold` is above `active`: R-D1 with the root `onhold` (declared by `state ... as onhold` first) |

### 20.5 Ranked by files that the rules could gain

| Rank | Rule | Status | Files that could gain (T2) |
|-|-|-|-|
| 1 | R-D1 and R-D2 (20.1, 20.2) | pinned | `actorDiagram`, `ActorsAndTransactions`, `actors-transactions-prescription`, `state_transition_..._hospital` (4, and the state-diagram order of `referral-states`) |
| 2 | R-N1 for description diagrams (20.4) | pinned | `seguridad-mhd-xroad`, 2 or 3 `layers` copies, `ehds-actors-usecases`: containment only, the other errors of each may remain (up to 4 to 6 files) |
| 3 | R-N2 inside-declared notes as members, first row | pinned | `base_model` (partial) |
| 4 | R-N3 outside-declared note placement and R-N4 | partial | `MII-PRO`, `screening-model-*` (3), `fhir-henvisning-logisk-model`: need the order of 19.3 |
| 5 | ports (20.3) | LTR pinned, TB partial | `interaction_overview` (1) |
| 6 | `interoperabilitymodel` | stalled | 0 |

## 20. Clusters, order, braced siblings, rank height, nodesep (spec session 3B, 2026-12-04, decision [1362](../decisions/1362-spec-round-3b.md))

Probes `testdata/features/layout/LAY-40-cluster-anchor-and-order` (28 blocks) and `LAY-41-nodesep-note-rank-arrow-style` (12 blocks), stored official output; numbers are canvas
sizes and text positions in the SVG. Status per rule: **pinned** / **partial** / **not derived** (D15). Answers requests 5, 6, 7 and 8 of decision 1360 section 3.

### 20.1 Rule C1 (pinned): order inside a cluster is reversed, both flat and linked

Members of a cluster are laid out in the **reverse** of their declaration order, within one rank, where the same members at the top level keep declaration order.
- Unlinked members, `package P { class n1 n2 n3 }` (`order-cluster-unlinked-3`): left to right `n3 n2 n1`; the same three classes at the top level: `n1 n2 n3`.
- Pairs joined by a flat link, `a1 - a2`, `b1 - b2` (`order-cluster-pairs`, canvas 307 x 135): `b1 b2 a1 a2` (x 59, 127, 195.5, 262.5): the pairs reverse, **the order inside each pair does not**.
  Top level (`order-top-pairs`, 274 x 76): `a1 a2 b1 b2`.
- Children of one parent, `G --> c`, `G --> a`, `G --> b` with `a b c` in the cluster (`order-cluster-children`): `c b a` (x 59.5, 116.5, 176) under `G`; at the top level
  (`order-top-children`): `a b c` (x 35, 93.5, 152.5), the declaration order, not the link order, decides in both cases.
- Braced empty rectangles in a cluster (`braced-in-cluster-top`, `p1`..`p5`): x 264, 208, 152, 96, 40, that is `p5 p4 p3 p2 p1` left to right; at the top level (`braced-top-5`, 269 x 64, `r1`..`r5`)
  `r1 .. r5` left to right with a step of 53. So **empty braced rectangles are siblings on one rank, never a grid** (the top-level five are 269 wide, one row), and a cluster reverses them.
- Two unlinked clusters `N1 {a1 a2}`, `N2 {b1 b2}` (`order-two-clusters-unlinked`): the clusters themselves keep declaration order; only the contents reverse.

**Our need:** reverse the member order inside every cluster (class package, `node`/`rectangle` container, description cluster) before the rank's tie-break; do not reverse across the top level. Gains: `medcomdk/TestSimpleDiagram` (request 6: three nested
clusters with no links, the members of one rank in reverse), `ansforge/prescription` and `hl7-eu/overview` partly (their member order inside clusters). It does not fix the crossing tie-break (19.3, 20.7).

**Implementation findings (2026-12-04, [decision 1363](../decisions/1363-graph-rules-implementation.md)).** (1) The claim above is too broad for **unlinked classes in a package**: the stored official output of `order-cluster-unlinked-3` is `n1 n2` over `n3` (the grid of unlinked nodes keeps declaration order inside a cluster); only braced empty rectangles (`braced-in-cluster-*`) and linked members reverse. (2) Reversing whole components inside a cluster (entries of the run list) fixes `ext-resolution-conflict-elements` but, with the note side of R-N3 unknown, costs `eab`/`niccoreyes` `layers` or `IHE/pharm-mm/dependencies`: not applied (D15). (3) Left to right, the grid of unlinked nodes is rotated (the first declared is at the bottom left).

### 20.2 Rule C2 (pinned top to bottom, partial left to right): a link whose head or tail is a cluster goes through an anchor node

`R --> P` with `P` a package (`anchor-head`, canvas 188 x 191), `P --> R` (`anchor-tail`, 188 x 203). The edge ends on an **invisible anchor node, 16 wide, the first node of the cluster's first rank**, to the left of the members, with the usual `nodesep` 18 between it and the first member.
The package is therefore drawn 16 + 18 = **34 further right of its first member's left edge** than a package without such a link, and the outside node is centred on the anchor. Measured (class boxes, x of the left edge):

| Block | outside node | members | canvas |
|---|---|---|---|
| `anchor-none` (no link) | `R` x 6 | `B` 79.5, `A` 137.5 (reversed order, C1), cluster right edge 195.5 | 211 x 135 |
| `anchor-head`, `R --> P` | `R` **x 17.5** (centre 37.95), y 4 | `B` **64**, `A` 122, y 103; cluster right 180 | 188 x 191 |
| `anchor-tail`, `P --> R` | `R` x 17.5, y 139 (below) | `B` 64, `A` 122, y 55 | 188 x 203 |
| `anchor-single` (one member) | `R` x 17.5 | `A` 64 | 130 x 191 |
| `anchor-three` (three members in two rows) | `R` x 17.5 | 64 / 124 and 64 (second row) | 188 x 275 |
| `anchor-two-in` (two sources) | `R` x 6, `S` x 65.5 | 81.5, 139.5 | 213 x 191 |
| `anchor-member-out` (`R --> A`, a member, no anchor) | `R` x 88.5 above `A` (x 88) | `A` 88, `B` 30 | 154 x 191 |

The anchor's left edge is at x 30 and its centre at 38: `R` (width 40.9) sits at 38 - 20.45 = 17.55, and the first member at 30 + 16 + 18 = 64. A label on the link (`anchor-label`) only lengthens the edge (rank gap 37 larger, canvas 228); a link in both directions, a chain inside the cluster
and a link to a member as well (`anchor-and-member`) keep the single anchor. **Two clusters, two links** (`anchor-two-clusters`) give one anchor per cluster. A link to a **member** (`anchor-member-out`) makes no anchor: `R` is centred over `A`.
**Left to right** (`anchor-ltr`, 157 x 243): the anchor is first on the **rank axis**, here vertical, `R` at y 167 below the members (`A` y 47, `B` y 113): the same 16 + 18 offset applies on the vertical axis (plus an extra 8 measured, not explained: partial, one probe).

Where it matters: description and class files with `R --> cluster` (`hl7-eu/overview`, the cluster rows of `ansforge/prescription`): ours attaches the edge to the cluster's box, so the outside node is not centred over the anchor and the members sit 34 px further left than in the oracle.
**Our need:** insert an invisible node of width 16 and the cluster's rank height as the first node of the first rank of a cluster for each distinct endpoint cluster, route the edge to it, drop it before drawing. Not probed: nested clusters as endpoints.

**Implemented (1363):** the cluster is `16 + nodesep` wider on the left of its members when a link ends at it from outside (width matches the probes: `anchor-single` 130, `anchor-head` 189 against 188). **Not implemented:** the outside node centred on the anchor (positioning has no per-member x offset) and the 8 px gap between the outside node and the cluster top (`anchor-head` is 36 px taller in ours: the rank gap is added to the cluster title padding instead of replacing it).

**Implemented (1365, completes C2 for the outside node and the gap).** (1) The layered engine has a per-segment **attach offset**: the column vertex of a cluster is the centre of its box, an edge ends at the member it reaches (its centre) or at the cluster's anchor (centre at 24 from the box edge: 16 of padding plus half of the 16-wide anchor), and the placement keeps `x[upper] + at == x[lower] + at'` (`Layers.edge(upper, lower, at, at')`, `Positioning`: the network simplex arcs carry the offsets as minimum lengths, the pull and centring passes shift the neighbours' medians). `anchor-head` now has `R` centred over the anchor (x 18.0 against 17.5), `anchor-member-out` has `R` over `A`. (2) A cluster whose members form an unranked grid, reached from outside, takes part in the rank-gap rule like a ranked one: its box is 8 below the node above (51 to the first member row; `anchor-tail` 20 above the node below). Open: the whole picture of an anchored cluster is 8 px off in y (the oracle: the node above at y 4, ours 12, `anchor-head`; the cluster below a node at y 12, ours 4, `anchor-tail`; unlinked cluster at 4 in both; not derived); `anchor-label` has 10 px more between the node and the cluster than the oracle (45 against 55 box to box: the label gap does not add the cluster padding the way ours does); the anchor of a cluster nested in the item that the link reaches is not offset (no probe).

### 20.3 Rule C3 (pinned): rank height includes a tall note

`rank-note-tall` (`A --> B`, a 3-line note right of `A`): `A` is at y 16 (the default chain `default-chain` has it at 12), `B` at y 104 (default 96), canvas 138 x 168: the first rank is as tall as the note (rank 56 against 48), so the second rank starts 8 lower and `A` is centred 4 lower in it.
Inside a cluster (`rank-note-in-cluster`, note right of `B`): `A` y 4 and `B` y 103, `R` y 191, canvas 168 x 283. Our ranks use the node height only, so ours is shorter around a note by the difference between the note and the node. Not run for two notes on one node.

### 20.4 Rule C4 (pinned for the floor): nodesep and a wide graph (`phrsfm relationships`, request 8)

**Status (1363):** already met by the engine (ours gaps in the three `LAY-41` trees are `nodesep` to `nodesep + 1`, never below the floor; `phrsfm relationships` has a minimum gap of 9.636). That file fails on four I3 pairs (a child centred under its parent is 100 px away: horizontal compaction of a wide tree), not on the floor. C3 holds for `rank-note-tall` (canvas 139 x 168); `rank-note-in-cluster` differs by the C2 gap above.

`LAY-41-nodesep5-tree` (31 nodes, `ROOT` plus 30 children of mixed width, canvas 3228 x 160), `nodesep10-tree` (3373 x 160), `nodesep10-mixed` (2189 x 244): the gap between neighbouring boxes on one rank is, over 29, 29 and 28 pairs,
minimum **nodesep - 0.469** (4.531, 9.531, 9.531) and maximum nodesep + 0.94 (5.937, 10.937) or +4.4 in the mixed case (14.437: a wider pair spread by a long edge span). With the lattice of scale.md 10.1 the centre distance is `ceil((W1 + W2)/2 + nodesep)`
and the box is left-aligned in its slot, so a gap can be `nodesep - 0.5` (the second box is up to 0.5 narrower than its rounded slot), never less. **The oracle never squeezes below `nodesep - 0.5`.**
`phrsfm relationships` shows 7.5 to 12.5 against 10 in ours: the 7.5 gaps are ours (the floor is `nodesep - 0.5`, I10 checker floor `nodesep - 1`). Status: pinned (three diagrams).

### 20.5 Rule C5 (pinned, negative): `<style> arrow { Padding / Margin }` has no layout effect

`arrow-plain`, `-padding50`, `-margin50` (an object diagram with two labelled arrows): identical output, 84 x 228, boxes at the same coordinates. `FontSize 18` (`arrow-fontsize18`, `arrow-all`) widens the labels only (97 x 234, boxes +1.17 right, the label is larger).
`linetype ortho` on a plain chain (`ortho-chain`) gives the same boxes as `default-chain` (64 x 244). Not a cause for `IDEA4RC_DATAMODEL`.

### 20.6 Request 7 (`IDEA4RC_DATAMODEL`)

A large object diagram with a fan-in and edges that skip a rank: in the probe the rank of every source is the longest path to it plus one (as in 16.1); the 286 px of extra width in ours is the **order inside the rank** (the crossing tie-break, 19.3). The edge control-point margin of X2
(scale.md 10.2) is 5 in the oracle and 8 in ours, worth 3 px on that file. Status: partial; cause O, **candidate exception** with the other order files.

### 20.7 Not derivable here

The crossing tie-break within a rank (O), notes in clusters (`ansforge/prescription`, request 4's domain), the vertical slot of a note (scale.md 10.3). 

## 21. Review fixes (decision [1367](../decisions/1367-review-fixes-core.md))

- **Vertex budget.** The 400,000 vertices a layout may add beyond its items now count the column vertices of clusters over several ranks as well as edge dummies. A long edge the
  budget cannot hold is drawn DIRECT (degraded, as before); a cluster column it cannot hold ends the layout with the grid fallback, issue "layout simplified: size cap reached".
  A level laid out a second time (`placeCluster`, the parent's bands) gets the budget its first run started with, so both runs build the same chains.
  Decision [1374](../decisions/1374-review-fixes-round-d.md) F1: a rank pre-pass finds every level's bands, and so every cluster column of the
  natural pass, before any long edge takes vertices; all columns are committed first (a column set that cannot fit ends the layout at once with
  the size-cap issue), and a long edge draws only on the budget less the columns still to be built. Siblings no longer depend on their order.
- **Routing after the deadline (decision 1374 F3).** The routing loop polls the deadline; once it has passed, the remaining edges are straight
  lines between the centres of their ends, as in the grid fallback, and the layout is degraded.
  A class or object diagram whose layout ran out of time is not drawn from that result: the renderer reports the budget error with no
  image (decision [1394](../decisions/1394-class-layout-budget-error.md), errors.md 11). Description, state and legacy activity diagrams
  do the same since decision [1416](../decisions/1416-layout-budget-and-limits.md); before, they kept the degraded drawing.
- **Flat-arc levels after the deadline (decision 1394).** The nesting levels of the flat arcs of a rank (each arc compared with the shorter ones
  before it) poll the deadline; once it has passed, the remaining arcs take level 1 and the layout is degraded.
- **Reversed constraints and member offsets.** A constraint `tail -> head` of length `base + offset` (the offset being the member rank of the tail minus that of the head, 20.2)
  that the cycle-breaking search reverses keeps the members' distance: `head -> tail` of `base - offset`.
- **Legacy activity (20.2).** A self arrow is no rank constraint; the rank model and the grid placement run inside the render's layout budget.

## 22. Width-fit rank and extent rules

The observations and probe measurements are in [width-fit.md](width-fit.md). [Decision 1384](../decisions/1384-width-fit-rules-implementation.md)
records the implementation and the corpus results. G1 applies to the state, class and description renderers.
State diagrams also use the L1 midpoint rank and the O1 initial depth-first order at the top level.
The class and description midpoint trial is recorded with its two T2 regressions. D1 measures the
leftmost point on the routed cubic and includes a hidden detour in left-to-right state diagrams with notes.
The width after translation uses the measured state-note margin rule. The description margin and
nested-frame ranking remain open.

[Decision 1389](../decisions/1389-width-fit-rules-implementation-2.md) implements N1 and D2 in left-to-right
state layouts. A first-rank flat edge that spans intervening slots uses the rank-gap joint offset and
the S2 cubic fit in its measured corridor. Hidden state note attachments in that corridor contribute
to D1. The broad O3, shared L1 and general spline trials lost corpus tiers. The remaining placement
and frame-ranking questions are in [width-fit.md section 24](width-fit.md#24-implementation-and-validation).
