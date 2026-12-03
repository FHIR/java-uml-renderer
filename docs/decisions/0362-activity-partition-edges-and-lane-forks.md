# 0362: Partition edges meet inner content; forks across swimlanes

Status: accepted. Evidence: stored official SVGs of ACT-08/o and ACT-09/a-s. Raised in a side-by-side review
(2026-12-03). Activity feature probes: T0 15, T1 14, T2 8 of 16 (T2 was 7). The activity corpus passes the
ratchet unchanged (47 files: T0 47, T1 46, T2 28). Each rule fits the stored official output; none comes from a
model of the oracle's algorithm.

- **Edges through frames (ACT-09/g, h, exact).** Before, the edge into a partition whose first element is another
  partition ended on the inner frame's top, and the edge out of a partition always started at the frame's bottom.
  The frames have no fill, so this looked like the start connecting to `Inner` and the end to `Outer` or `P`. Now
  the entering edge ends on the innermost first element (recursively through nested frames). The leaving edge
  starts at the bottom of the innermost last element: frame bottom minus its bottom pad (12 for `partition` and
  `group`, 20 for the others) and the half note excess, recursively. Every edge line of ACT-09 now matches.
- **Fork across swimlanes (ACT-08/o, exact).** Before, the bars spanned the whole fork in the fork's lane, while a
  branch in another lane was drawn there. Its edges ended in the air, and the join stayed in the first lane. Now a
  bar fork (not `split`, not `end merge`) whose branches start or end outside its lane, or that ends in another
  lane, draws:
  - a fork bar in its own lane that holds the branches starting there; a branch starting in another lane leaves
    the bar 15 beside the fork axis (toward that lane), runs 4 down, then across and down to its first element;
  - a join bar in the lane current at `end fork`, centred like the fork in that lane's coordinates, holding the
    branches that end there; a branch ending in another lane runs 6 down from its end, then across to 16 beside the
    join axis, then down;
  - each bar extends 7 past such a link point; the lane widths count these bar parts;
  - the element after the fork is reached from the join's axis.

## Still open

- The 15 / 16 link offsets come from one probe. Several branches in other lanes share one link point.
- `split` and `end merge` across lanes keep the single-lane drawing.
