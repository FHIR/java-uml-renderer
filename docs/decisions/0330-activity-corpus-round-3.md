# 0330: Activity corpus burn-down, round 3

Status: accepted. Evidence: stored official SVGs of the corpus files named below and the ACT-16 probes. Activity corpus
before and after: T1 41 of 47 and 41 of 47, T2 10 and 23 of 47 (feature probes unchanged at T1 15 / T2 8 of 16, two
ACT-16 images now pass T2). No image dropped a tier.

- **Furniture.** `FurnitureMetrics.ACTIVITY` replaces `GRAPH` for activity diagrams: title, header and footer are inset
  10 (title baseline 33.535, body unchanged), furniture is centred over the canvas minus 1, a title wider than the body
  pads 20 each side and adds 2 (ACT-16/a, i; 14 corpus files with a title were 5 to 10 px off). A left or right legend is
  22 from the frame edge. The canvas with furniture is `floor(shift + natural size) + 1` rather than the shift plus the
  rounded body canvas (`floorCanvas`; the five `AsyncBatchExportActivityDiagram*` files were one pixel high). A top
  legend with no title starts 22 down and the body 3 below it (`authorization-model-evaluation`).
- **Banner.** The deprecated-syntax notice box reaches 13 + width + 10 + 16.97 (canvas `floor`, no `+ 1`); the two
  files measured agree to the pixel.
- **Notes.** The canvas reaches 20 beyond a note's right edge (19 for other shapes). A note taller than its action keeps
  10 from the previous element, so the gap before it is `max(20, 10 + excess)` (`authorization-model-evaluation`
  20.524). A frame whose first element has a note barely taller than the action starts the content at `tab + 16`
  (`max(16, 10 + excess)`; `CancerJourneyData1` last partition). A `floating note` sits 10 right of the widest simple
  element of its flow, not of its own action (`AsyncBatchExportActivityDiagram-submit`).
- **Text.** The continuation lines of an action written over several source lines keep the indentation beyond the least
  indented line of the statement, counting the first line (`HL7/cgm/flow`: 9 spaces under an 8-space `:` is one space;
  `overview-visit`: 4 and 6 under 2 gives 2 and 4; `single-member-match`: 10 under 2 gives 8). `<style> element {
  HorizontalAlignment center }` centres the lines of an action (`consent-network-activity`). `skinparam Padding N` adds N
  on every side of an action box and of a decision hexagon's text (`workflow-basic`; the action text moves N in and
  down), a decision's first gap grows by N.
- **Labels and branches.** A `label` that opens a branch pushes the branch's first element 35 down (`orders-activity`,
  both `member-match` files; at the top of a flow after `start` it adds nothing, ACT-14/a). An `else` branch ending in
  `detach` beside an open `then` branch is drawn right of the decision, 49.026 from its tip, with the decision 6 right of
  the open branch's axis (`workflow-basic`; the mirror of the first-branch case of decision 0310).

Open (exceptions, see the corpus report): swimlane widths when both branches of an `if` use the same lane
(`use-case-14-*`, `flow` in a lane-less form); the rank-based second branch spacing next to a label
(`orders-activity` right branch is 15 short); the `if` after a fork branch gap (`workflow-basic`); the old-syntax quoted
arrows (`LegacyActivity`, another session); wide forks with a `repeat` holding an `if` (`push-onboarding-flow`).
