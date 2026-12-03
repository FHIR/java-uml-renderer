# 0360: Activity loop edges and the empty switch

Status: accepted. Evidence: stored official SVGs of ACT-04/i, ACT-05/a-l and ACT-06/a-k. Raised in review of the
side-by-side viewer (2026-12-03). Activity feature probes: T0 15, T1 14, T2 7 of 16 (was 16, 15, 8). Every drop is
ACT-04, and the cause is ACT-04/i, explained below. No other probe file changed tier. Every geometry rule fits the stored official output; none comes from a model of the oracle's algorithm.

- **A switch without a case is an error.** The oracle crashes on it and draws a stack-trace page. Before, we drew the
  hexagon and the `stop` with no edge between them: half a diagram that looked valid. The parser now reports
  `A switch needs at least one case` at the `switch` line. As for every other error, there is no image (decision 0017).
  The oracle's crash page still counts as an image in the scorecard. ACT-04 is therefore missing an image and fails
  every tier. The activity `FLOOR_T0` goes from 16 to 15. The T1 and T2 floors (14, 7) already allowed for the drop.
- **Mid-line arrowheads on `while` edges.** The vertical loop-back line has an upward arrowhead at its midpoint. The
  oracle's arrowhead is within 1.6 of the midpoint in every probe. The exception is a body that ends with a nested
  `while`: the loop-back line then continues the inner loop's exit line and has no arrowhead (ACT-06/f). A vertical exit
  line that runs down beside the body to the next element has a downward arrowhead at its midpoint (ACT-06/c, f).
- **Repeat bodies.**
  - An empty body has one edge from the opening diamond to the condition, not two edges that meet halfway (ACT-05/l).
  - A body closed by `stop` leaves 10 before the condition, as after any `stop`. Before, the gap was 0 and the
    condition touched the ring (ACT-05/g).
  - A trailing `break` draws the oracle's break route (ACT-05/k, exact): out of the body to the left of the
    condition, then into a merge diamond 20 below the condition, which the condition's exit also enters.

## Still open

- ACT-05/g: the oracle puts the `stop` 39.6 below the inner opening diamond (we use 20). It also draws no closing
  diamond for the outer unclosed `repeat`, and its loop-back starts below the inner closing diamond.
- `break` nested inside an `if` within a loop is not handled. (`break` ending a `while` body: decision 0361.)
- The exact arrowhead offset from the midpoint (up to 1.6 in `while`; up to 17 in `repeat` with `break` or with an
  empty or closed body).
