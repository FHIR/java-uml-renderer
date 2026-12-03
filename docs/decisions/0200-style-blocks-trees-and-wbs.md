# 0200: `<style>` blocks, mindmap and WBS (WP-2.2, 2.3, 2.4)

Status: accepted. Builds on 0004, 0007, 0008 and the specs `docs/spec/style-blocks.md` and `docs/spec/mindmap.md`.
Evidence: stored official output only (`testdata/features/{mindmap,wbs}/*/official`, the corpus `official/` tree); the
oracle was not run.

## Result

Corpus (92 mindmap and WBS files): T0 92, T1 85, T2 72 (gates T1 >= 99% and T2 >= 90% are not reached; gaps below).
Feature probes: MM-01 to MM-05 and 11 of 12 WBS-01 cases are identical to the official image.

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
rule on four extents per subtree (own box, descendants, own depth size, descendant reach): boxes never overlap; a
box wider than the next node's stub (10) also clears that node's descendants and the other way round; descendants
clear each other once both reach beyond the wider node plus a stub. It matches 46 of the 53 simple corpus trees
(the earlier per-level contour rule matched 39) and every MM-01 to MM-05 probe. Connectors are drawn after the
node's children, right side before left; the canvas is `ceil(maxRight + 20)` (+70 when every root is childless)
by `ceil(maxBottom + margin + 10)`.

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

- Sibling stacking: 7 of 53 simple trees (the tall nw-gmsa and HL7-cz ones) still differ by 10 to 60 px.
- Furniture metrics for title, header and legend on trees (title `data-source-line`, legend padding), the `root` style
  `stroke:none`, `MaximumWidth` wrapping details, font family `monospace` versus `monospaced`.
- Creole `***:` bullets without a space, shadow filters, handwritten output, `!theme spacelab` and `plain`.
- WBS: a trailing space in node text widens the box without widening the text (corpus `level.plantuml`); title
  offset (WBS-01/n).
