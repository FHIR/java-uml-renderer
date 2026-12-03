# 0910 State renderer

Date: 2026-12-02. Work package: WP-4.6. Builds on [decision 0900](0900-state-parser-and-model.md) and follows the steps
of [decision 0700](0700-class-renderer.md). Every rule below was read from stored official SVGs (the 98 state probe
images and the corpus); the oracle was not run.

## Structure

- `StateRenderer` is the entry: style frame, `StateScene` (classify, number, lay out, draw), furniture, SVG.
- `StateBox` measures and draws one state of any kind. `StateScene` owns structure and numbering.
- The scene lays out with `LayeredLayoutEngine`, `FurnitureMetrics.GRAPH`, and the new option `unlinkedRanked`
  (decision 0912).

## Numbering (one counter, two passes)

- Pass 1: `state` declarations (composites included), region dividers (`CONCk` groups) and the implicit containers of a
  dotted name above a plain leaf (numbered right after the leaf, innermost first).
- Pass 2: the entities that links, notes and descriptions create, then links and notes in line order. Implicit
  containers that are "group type" (below) are numbered here, outermost first.
- An up or left link takes two numbers; its id is the second and `data-entity-1/2` are swapped. A reversed arrow
  (`B <-- A`) counts as a left hint. An unnamed note takes name n, entity n+1 and one more number.
- One start disc and one end ring per container and region, shared by every `[*]` use.

## Composites

- A state with a body is laid out on its own and enters the outer graph as one node sized header + content +
  margins. It becomes a cluster of the outer graph when a transition crosses its border, when it has entry or exit
  ports, or when it is group type. A composite with an empty body is a plain box (it still draws its title rule, also
  under `hide empty description`).
- Group type: an implicit container of a dotted name that has an explicit composite descendant, or that sits inside a
  group-type or explicit cluster. Group clusters have bold titles and no `data-source-line`.
- Concurrent regions: pads 12 left, 17 below the header, 28 between stacked regions, 21 at the bottom; the cross axis
  adds 8. Separators are dashed (8,10) lines of width 1.5 carrying the divider's number.

## Link labels and style

- A link label shows `<back:...>` as written unless the colour is `#RRGGBB`, in which case it is a Creole background
  (corpus imgOrder_StatusMan; probe STA-03/j uses a colour name and shows the tag).
- Inline state colours `#fill;line:c;text:c;line.dashed;line.bold`; a composite title ignores `text:`.

## Open causes

- Node order inside a rank differs from the oracle in some fan-outs from a start disc (corpus IHE order-statuses,
  IHE-Germany workflow); this also changes the `scale N width` factor of order-statuses.
- Large cross-cluster graphs (microbiology-workflow, referral-states) break invariants I6/I8/I9 of the graph T2.
- Entry/exit port positions, cross-region transitions and the position of a note on a link are fitted from few probes.
- `<style>` blocks are ignored for state diagrams.
- Exact coordinates: the oracle snaps boxes differently from our whole-pixel snap in several probes (T0 to T2 do not
  compare them).
