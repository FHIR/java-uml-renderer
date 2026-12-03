# 0200: `<style>` blocks, mindmap and WBS (WP-2.2, 2.3, 2.4)

Status: accepted. Builds on 0004, 0007, 0008 and the specs `docs/spec/style-blocks.md` and `docs/spec/mindmap.md`.
Evidence: stored official output only (`testdata/features/{mindmap,wbs}/*/official`, the corpus `official/` tree); the
oracle was not run.

## Result

Corpus (92 mindmap and WBS files): T0 92, T1 90, T2 90 (T2 gate of 90% met; T1 gate of 99% needs the two `!theme` files, see gaps).
Feature probes: MM-01 to MM-05 and 11 of 12 WBS-01 cases are identical to the official image; 85 of the 92 corpus files are byte-identical.

## Style sheet and cascade (`org.hl7.fhir.uml.style`)

- `StyleBlockReader` reads the lines of `<style>` blocks (nested braces, comma alternatives, comments, unclosed block
  error) into a `StyleSheet` of rules; `StyleSheet.get(Query, property)` resolves a property per element.
- A class selector beats element selectors; a rule inside the diagram wrapper beats the same rule at top level;
  `element` and `root` rank lowest; equal rank: the later rule wins. A block after the diagram content is ignored.
- Quirks kept because the oracle shows them: `RoundCorner` is halved to `rx`; a four value `Padding` drops the
  right value; an invalid colour is white.
- Skinparam stays the fallback: `Node*`, `Arrow*`, `roundCorner` and `defaultFont*` apply to trees when no style
  rule sets the property.
- `NamedColors` gains `application` (#C2F0FF) and `technology` (#C9FFC9): names the oracle accepts although they are
  not CSS keywords (corpus HL7-cz img-order).

## Tree parser (`org.hl7.fhir.uml.tree`)

One parser for mindmap and WBS: `*`, `+`, `-` bullets, `_` boxless, `[#colour]`, `*:` multi line nodes, indentation
lists, `left side` / `right side`, directions, `<<class>>` stereotypes. `** #pink A` is a numbered list item (the
parser reads `#x` as `# x`). A WBS reports `Bad tree structure` (skipped level) and
`WBS diagram only accepts one root first declared.` Several mindmap roots stack like children of an invisible root.

## Mindmap layout

Two sided tidy tree, left to right by default. The parent is centred on the margin-inflated union of its children's
extents (not on the first and last child). Sibling subtrees are stacked by `TreeLayout.stackOffsets` with a fitted
rule on four extents per subtree (own box, descendants, own depth size, descendant reach). A node's effective size is
its width plus 10 when it has children (the connector stub). Boxes never overlap; a box with a larger effective size
than the next node (which has children) also clears that node's descendants, and the other way round; descendants
clear each other once both reach beyond the wider node plus a stub. It matches every boxed simple corpus tree and
every boxless one in the corpus, and every MM-01 to MM-05 probe (the earlier per-level contour rule matched 39 of
53 trees). Connectors are drawn after the node's children, right side before left; the canvas is
`ceil(maxRight + 20)` (+70 when every root is childless) by `ceil(maxBottom + margin + 10)`. A connector takes the
classes of its parent node (corpus ansforge; MM-09/h).

## Furniture on trees

`FurnitureMetrics.TREE`: the title is 20 below the top, the frame furniture centres over is the unrounded body width
minus 1, the canvas is `ceil(frame) + 1` wide, the legend sits 2 below the body and the canvas 24 below the legend.
`legendPad` and `bottomTrail` became metrics fields (5 and 7 for the existing presets). `<style> legend { Padding n }`
sets the legend padding; blank legend lines (also a trailing one) keep their line and draw a space. The
`data-source-line` of tree furniture is numbered from the line after the start line. A single trailing space of node
text or of a link label stays in the box width but not in the drawn text. `<img ...>` draws the monospace text
`(Cannot decode)`; a single character outside the BMP gets a `textLength` (UTF-16 length rule); creole monospace text
is `font-family="monospace"`.

## WBS layout

`WbsLayout` follows spec section 11.3: first level children in a row joined by a bus, deeper levels as lists hanging
from a trunk at the middle of the parent (x = trunk + 10, pitch = height + 15), sibling subtrees 20 apart, margins 20,
the root centred over the bus and drawn after its children. Boxless WBS nodes have padding (1, 3, 1, 0).

## Other

- `TopUrl`: a tooltip equal to the written link target follows the prefixed target (MM-08/e).
- The dispatcher edit in `UmlRenderer` is one branch for the `mindmap` and `wbs` block kinds.
- Tests: `StyleSheetTest`, `TreeRendererTest`, `TreeSuiteTest` (probes, corpus floors; the corpus run needs
  `UML_CORPUS_DIR`). The scorecard goes to `target/` only; the baseline `scorecard.json` is not touched here.
- Two existing tests that used a mindmap as the "unsupported kind" now use `@startgantt`.

## Known gaps

- `!theme spacelab` and `!theme plain` (corpus `tests.plantuml`, `mindmap-topics.plantuml`): font, colours, margins
  and a global scale of 25/24 are not implemented; these are the two files below T1.
- WBS-01/n: the title offset of WBS differs by one pixel from the mindmap metrics; WBS trailing-space width
  (corpus `level.plantuml`, T2 passes).
- Shadow filters and handwritten output (MM-08/c, MM-10/b), `skinparam` page-level cases MM-10/e to o, `root` style
  `stroke:none`, `MaximumWidth` wrapping, Creole `***:` bullets without a space.
