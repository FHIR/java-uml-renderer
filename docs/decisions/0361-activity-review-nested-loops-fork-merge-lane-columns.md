# 0361: Nested loops, while break, fork merge and lane columns

Status: accepted. Evidence: stored official SVGs of ACT-06/f, g, ACT-07/c, d, i, n, q and ACT-08/f. Raised in a
side-by-side review (2026-12-03). Activity feature probes are unchanged (T0 15, T1 14, T2 7 of 16), and the
activity corpus passes the ratchet (47 files: T0 47, T1 46, T2 28). Each rule below fits the stored official output.
None comes from a model of the oracle's algorithm.

- **Nested `while` (ACT-06/f).** Before, both loops used the hexagon tips for their side lines. The inner loop's
  lines then lay on top of the outer loop's, and the inner exit line crossed the outer loop's `stop`. Now the exit line
  sits 13 left of the body's left extent, and the loop-back line sits 12 right of the body's own loop-back line, when
  either is further out than the hexagon rule. A body that ends with a nested loop continues the inner exit line
  as its own loop-back line. Every x coordinate is exact.
- **`break` ending a `while` body (ACT-06/g, exact).** The body leaves 14 down and left into the exit line, with no
  loop-back. Before, we drew a loop-back to the condition.
- **`end merge` (ACT-07/c, exact).** A merge diamond 10 below the longest branch, and the branches enter its side
  tips. Before, nothing was drawn and the branch edges ended in the air.
- **Fork branches (ACT-07/d, i, n, exact).** Elements inside a branch are 35 apart, and a shorter branch is centred
  vertically on the longest one. Before, the gap was 20 and every branch was top aligned. Split branches are not
  changed, because no probe shows them with more than one element.
- **Branch columns in a lane (ACT-08/f, exact).** A lane with no element on its own axis now packs the `if` branch
  columns it holds, 10 apart. Before, each element was placed at its column offset from the decision. That put B on
  the lane line and C past the right edge of the lane. The decision's edges now go to where the branch's elements
  are drawn. A branch that changed lanes returns along the oracle's 4-step route.

## Still open

- ACT-06/f: the inner body is 4.8 lower than the oracle's (the 36.955 versus 32.135 first gap after a label).
- ACT-07/q: B is 5 lower than the oracle's, and the `if` after A is 22.566 below it (we use 20).
- The 4-step return of a branch that changed lanes is fitted from one probe.
