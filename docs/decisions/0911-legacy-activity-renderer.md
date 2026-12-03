# 0911 Legacy activity renderer

Date: 2026-12-02. Work package: WP-4.7. Builds on [decision 0901](0901-legacy-activity-parser-and-model.md); drawing
helpers are shared as in [decision 0912](0912-shared-graph-drawing.md). Rules were read from stored probes
(`testdata/features/activity-legacy`, 44 images) and the corpus; the oracle was not run.

- `OldActivityScene` lays out nodes, partitions (clusters) and notes with the layered engine; start, end and bars take a
  24 unit slot on the rank axis with the shape at the top, as in state diagrams. Decision diamonds are 24 by 24.
- Numbering is one counter in source order: partitions, then for each link its new ends (from, to) and the link, then
  notes. A decision without alias takes two numbers (name `.n`, entity n+1); an aliased one takes one and is named by
  the alias. A note takes three (name, entity, attachment) and is `GN` for the `note left: text` form, `GMN` for the
  block form. An up or left link takes two numbers.
- Activities and bars are not wrapped in a group. Start and end carry `data-source-line`; decisions do not.
- The condition of an `if` is drawn left of the shaft into the decision, ending at the shaft, and does not take layout
  space. Other link labels are 11 px unless `ArrowFontSize` is set.
- Partition: polygon with a tab (width title + 13, 22.488 high), stroke `#000` 1.5, bold 14 px title, children 43
  below the top and 16 inset; cluster minimum width title + 15.
- Parser correction (decision 0901): a branch that ends in a closed nested `if` has no open end, so the continuation
  after the outer `endif` links only from the last open branch (probe ACO-02/e). Applies at `else` and `endif` only
  when the nested `endif` was the previous statement.

## Open causes

- Activity boxes are placed at half-unit lefts by the oracle; our engine snaps to whole pixels (T0 to T2 do not see it).
- A top-level partition starts at y 4 in our layout and at 12 in the oracle.
- Corpus verification-status-flow: a bottom note collides with an edge (graph T2 invariant I8).
- Links into and out of bars use the engine's ports, not the oracle's 5.7 offsets.
