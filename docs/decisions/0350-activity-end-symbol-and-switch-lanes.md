# 0350: Activity `end` symbol and switch lanes

Status: accepted. Evidence: stored official SVGs of ACT-02/b, h, i, ACT-11/g, h, ACT-04/a-h, j and of the corpus files
`routing-mdm-t02` and `routing-oru-r01`. Raised in review of the side-by-side viewer (2026-12-03). Activity feature
probes stay at T1 15 / T2 8 of 16, activity corpus at T1 46 / T2 28 of 47; no image dropped a tier. Every rule is an
empirical fit to the stored official output; none comes from a model of the oracle's algorithm.

- **`end` is not `stop`.** `Node.Stop` gains `crossed`. `end` draws a circle r = 10 (stroke 1.5) holding a diagonal cross
  (stroke 2.5); it is 20 high where the `stop` ring is 22. The earlier spec statement that both draw the same was wrong.
- **After a closed flow.** An element following `stop` or `end` in the same flow is 10 below it (was 20), like after
  `detach`; there is still no edge.
- **Switch lanes** (`SwitchPlan`). One plan per switch, shared by measuring and drawing, replaces the symmetric
  equal-gap placement:
  - a case label lies right of its lane line and counts toward the lane's right extent, so labels no longer cover the
    line and labelled lanes stand further apart;
  - lanes are packed 20 apart and the hexagon is centred on the packed row; outer lanes keep at least 15 beyond the
    hexagon tips, and with three or more cases an outer lane is drawn in to 10 from a tip that stands clear of the middle
    lanes;
  - a lane starts one label height below a common lead, so an unlabelled case starts higher than a labelled one;
  - middle cases leave the hexagon's bottom and enter the **top** of the join diamond; only the first and last cases use
    the side tips. Before, a middle case shared the first case's side tip;
  - the join is 10 (two cases) or 20 (three or more) below the lowest lane and is written as the oracle's 7-point polygon;
  - a lone case copies the oracle's placement right of the hexagon.

## Still open

- Canvas width: 1 px short as for other activity diagrams, 2 to 5 px when the last lane has no or a short label.
- Four or more cases, labels of three or more lines, and the reason the lead and label baseline vary (spec section 5).
- The switch as a whole inside an `if` branch still inherits the nested-lane spacing gap of decision 0340.
