# 0310: Activity layout round 2 (loops, frames, branches that end)

Status: accepted. Fitted from the activity probes and the corpus official SVGs (no oracle runs); evidence and
numbers are in `docs/spec/activity.md` section 16a. Builds on 0301.

- Loops: repeat return-line position now follows the first action and the body (`repeatXb`), nested repeats clear
  each other, `not (no)` costs 12.135, `backward` keeps only the last action and has its own geometry in repeat
  and while. Two actions in a loop body are spaced by `max(20, K - (hB - hA) / 2)` (K per loop kind); this is an
  empirical fit of what is probably a rank constraint of the oracle's layout, not a derived rule.
- Frames: tab height is title height + 3 (multi-line titles), title-dominated frames sit 0.453 lower and are
  `title + 15` wide, a decision inside a frame widens it (10.86 left, 2 right), `package` reserves 11 right.
- Decisions: no join diamond when exactly one branch ends; a first branch ended by `detach`/`kill` is drawn beside
  the hexagon; the element after `detach` is 10 below; an empty condition is a 24 wide hexagon that spaces lanes as 30.
- Canvas: loops report their return line plus 12 as right extent and call `bound` for the 3 px the canvas keeps
  beyond it; an if-else at the root reserves 0.5 less than its tile (the tile carries 2 for containers).
- Frames with a note taller than the first or last element start 10 below the tab plus half the excess.
- Swimlanes: lane width `max(title + 10, c + 10, c / 2 + 25)`, content-driven axis at left + 6 + c / 2, multi-line titles left aligned, canvas `ceil` rules;
  decisions get 10 more above their branches in swimlane diagrams. Swimlane lane widths with an if (ACT-08/f, o) remain unfitted.
- Unit tests: `ActivityLoopGeometryTest` pins the probe sizes. `ours/` snapshots re-approved after spot checks of
  coordinates against the official SVGs.

Empty-then ifs reuse the if-without-else layout; elseif chains with an else lane use 16.698 on the right for the axis but reserve 1 for the canvas.

Result at this commit: features (16 files) T0 16, T1 14, T2 8 (was 7); images T2 110/135 (was 83); corpus (47) T0 44,
T1 26, T2 9 (was 8). Still open: nested-if spacing (ACT-03/d), the bare `repeat` without `while` (ACT-05/g), `break`
in loops (ACT-05/k, ACT-06/g), nested while (ACT-06/f: exit joins the outer return line, inner first gap 32.135), `break` and empty while bodies (ACT-06/g, i; ACT-05/k), goto/label (ACT-14), swimlane probes with decisions (ACT-08/f, o), switch (case labels start at the lane axis, multi-line labels shift cases), fork lanes.
