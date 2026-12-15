# 1450 Route flat parallel links as a fan

Date: 2026-12-10. Implements [graph-layout.md §16.3.1](../spec/graph-layout.md#1631-how-the-links-of-a-flat-pair-are-drawn-measured-2026-12-10)
from the stored probes in [decision 1449](1449-flat-parallel-edges-probes-pending-reference-capture.md).

The router groups links by their unordered endpoint pair in declaration order. Hidden links reserve slots in the fan.
The leaves must share a container and be neighbours on its final rank. Placement and an obstacle check account for
intervening items. Explicit hints and mixed flat and rank-spanning links in a triangle can fan between the final
neighbours. An implicit flat link that absorbs a rank-spanning link keeps its previous route if a two-hop flat
chain goes in the same direction as the implicit link. This preserves the P–C routes in LAY-22/a and o, where
the reference puts A between P and C despite our layout placing P and C next to each other. In LAY-22/a the
absorbed link is a hidden down hint.

The supported endpoints are class and object boxes including maps, description agents, rectangles and use cases,
plain states and legacy activity actions. Class-diagram circles use an 18 × 24 slot
centred 3 px below the circle's centre and supported stick-figure actors use a 27 × 78 slot. State and legacy
activity start and end circles use 20 × 24 slots with the circle at the top. These special slots apply only in
top-to-bottom layouts. Description circles and circles in object diagrams keep their ordinary routes, as do links
in blocks containing only two legacy actions and their links (scope probe c2, whose stored reference is CLASS).
Both slot centres must agree within 0.5 px across the rank axis. Cross-container pairs, other shapes, ports,
labelled pairs and cross-rank links also use ordinary routing. If a strand intersects unrelated ink, only that
strand keeps its ordinary route.

The fan uses the left slot's rounded height, or the lower slot's rounded width in a left-to-right layout. Each curve
clips at the first crossing of each slot, including crossings through a shorter slot's top or bottom. A head pulls
back the shaft end and its adjacent control point together along the tangent. Each control retains its arm of one
third of the clipped parameter span, even if the shaft runs backwards in a short gap. Generated map-row links
clip against the whole map box. Fanned strands use a dependency arrowhead and a 5 px inset, as in probe /y and
OBJ-03/n, o and v. Other map-row routes retain their filled diamond. The SVG path starts at the origin used in
`data-entity-1`. Decorations stay at their written ends.

Core geometry tests cover slot validation, clipping and control points, hidden links, narrow gaps, triangles,
and adjacency within and across containers. Public-renderer tests cover SVG path origins and endpoint geometry in
class, object, description, state and legacy activity diagrams, including mixed circle and rectangle pairs and map
arrowheads. Capture and approve `LAY-12-flat-parallel-edges` on the macOS reference host following decision 1449.
On that host, also review and approve the changed `ours/` snapshots below and run the corpus ratchet check.

## Changed feature snapshots

The Windows comparison against clean main changed 47 distinct feature snapshots. The endpoint comparison
covered 50 SVG outputs, three of which are duplicate object-block renders. No measured shaft endpoint or
matched arrow tip moved farther from the reference relative to its box.

- [CLS-30-nested-cluster-rank/ours](../../testdata/features/class/CLS-30-nested-cluster-rank/ours) contains
  `a-weak-flats-member-ranks.svg`.
- [LAY-50-pair-hints-and-cycles/ours](../../testdata/features/common/LAY-50-pair-hints-and-cycles/ours)
  contains `h1-e-right-left.svg`, `h1-i-right-right.svg`, `h3-e-implicit-right-up.svg`,
  `h3-f-implicit-reverse.svg`, `h4-left-down-class.svg`, `h4-plain-up-class.svg`, `h4-right-up-circle.svg`,
  `h4-right-up-class.svg`, `h4-right-up-interface.svg`, `h4-right-up-object.svg`,
  `h5-d-b-first-flat-flat.svg`, `h5-e-b-first-left-right.svg`, `h5-f-b-first-right-left.svg`,
  `h5-g-opposing-flat-three.svg`, `pt-class-pu.svg`, `pt-class-ru.svg`, `pt-class-ur.svg`.
- [LAY-03-direction-hints/ours](../../testdata/features/layout/LAY-03-direction-hints/ours) contains
  `r-opposite-hints.svg`.
- [LAY-22-hidden-rank-hints/ours](../../testdata/features/layout/LAY-22-hidden-rank-hints/ours) contains
  `a-attachment-map-replica.svg`, `b-without-right-hidden.svg`, `c-without-dash-dash.svg`,
  `g-dash-dash-and-hidden-right.svg`, `l-dotted-single-and-two-hidden-down.svg`,
  `r-composition-dotted-single-and-norank.svg`, `r-two-then-one.svg`, `s-one-then-two.svg`,
  `t-two-then-reversed-one.svg`, `v-norank-single-dash-flavour.svg`, `v-one-then-hidden-down.svg`,
  `w-hidden-down-then-one.svg`, `x-down-then-right.svg`, `y-right-then-down.svg`, `za-three-then-right.svg`,
  `zb-right-then-three.svg`, `zc-dotted-single-then-down-hint.svg`, `zd-down-hint-then-dotted-single.svg`,
  `zy-ltr-dotted-single-and-hidden-down.svg`, `zz-ltr-dash-dash-and-hidden-right.svg`.
- [OBJ-03-row-anchored-edges/ours](../../testdata/features/object/OBJ-03-row-anchored-edges/ours) contains
  `n-two-rows-same-target.svg`, `o-bidirectional.svg`, `v-colour.svg`.
- [STA-09-width-fit-order/ours](../../testdata/features/state/STA-09-width-fit-order/ours) contains
  `g-members-reversed.svg`, `h-members-start-swapped.svg`, `i-members-flat-head-follows-tail.svg`,
  `j-members-declared-forward.svg`, `k-top-level-not-reversed.svg`.
