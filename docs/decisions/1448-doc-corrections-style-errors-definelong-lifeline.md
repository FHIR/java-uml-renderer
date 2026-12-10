# 1448 Documentation corrections: class `<style>`, the "only sequence diagrams" message, `!definelong`, `lifelineStrategy`

Date: 2026-12-09. Source: four entries of "Documentation discrepancies found" in
[plantuml-feature-inventory.md](../plantuml-feature-inventory.md) (items 4, 6, 8 and 10 of the first version). In each
case the renderer's behaviour stays as it is and the documentation is corrected to describe it. No Java code changed.
Each claim was checked by reading the code named below and by rendering probes with the command-line runner built
from `76010e99` (ad hoc, not committed). The oracle was not run.

## The corrections

1. **`<style>` in class diagrams.** [user/styling.md](../user/styling.md) said only the page furniture and
   `arrow { FontSize }` act in class and object diagrams. `ClassStyleBlocks` (called by `ClassRenderer` for class and
   object diagrams) maps the rules to skinparams: `class` (and `interface`, `enum`, `abstract`, `entity`), a `.name`
   stereotype selector alone or nested, `note`, `arrow`, `package` (and `folder`, `namespace`, `rectangle`, `frame`),
   `stereotype`, `root` / `element` / `document` (font properties only) and the furniture selectors, with or without a
   `classDiagram` wrapper; properties `BackgroundColor` (not on `arrow`), `LineColor`, `LineThickness`, the four font
   properties and `RoundCorner`. Probes: class, `.foo`, `root { FontColor }`, `note`, `arrow { LineColor }`,
   `package { BackgroundColor }` and `class { RoundCorner }` changed the image; `LineStyle`, `MinimumWidth`,
   `root { BackgroundColor }` and `classDiagram { BackgroundColor }` did not. In an object diagram `object { ... }` leaves the
   object boxes unchanged and `class { ... }` reaches them only through `RoundCorner` (corrected after review), while `root` font rules and `note` rules act. The table in
   styling.md now has separate class and object rows. [spec/style-blocks.md](../spec/style-blocks.md) is unchanged: it
   records the class rules as unmeasured (section 3), which is still true of the oracle side, and class.md section 11
   already records `classDiagram { class { ... } }` as working like skinparam (CLS-28/k).
2. **The "only sequence diagrams" message.** `UmlRenderer.renderParsed` reports
   `This diagram type is not yet supported (only sequence diagrams can be rendered)` at the `@startuml` line when the
   sequence parser returns `NOT_SEQUENCE` (the first statement that decides the type belongs to another family, or the
   block has only delays) and the description, class, object, state and legacy activity parsers all decline the block.
   So a first-statement `salt`, a slanted message (`A ->(10) B`) before any declaration or message, a one-line
   `digraph G { a -> b }` and a first-statement `json` block give it; after a message or a declared participant, or
   after a class, component, use case, node or state element, the same constructs are `Syntax Error?` at their line,
   and a multi-line `digraph` is `Syntax Error?` at the `digraph` line. [user/accepted-losses.md](../user/accepted-losses.md)
   recorded it only for Salt; it now has a section listing these inputs, saying the wording predates the other
   renderers and what to write instead. [user/error-model.md](../user/error-model.md) gives example messages only and
   is unchanged.
3. **`!definelong` with arguments.** [user/preprocessor.md](../user/preprocessor.md) listed it as an unsupported
   statement. `Preprocessor` reads `!definelong NAME(params)` with `defineParams` and expands `NAME(args)` with
   `applyDefine`: exact arity (else `No matching function for NAME`), whole-word substitution in a multi-line body,
   the call on its own line or inside one, no space before the parenthesis, no default values (`y=7` is
   `Cannot read the parameter 'y=7' of D`) and positional arguments only (`D(x=1)` puts in `x=1`). The oracle expands it
   too: block `definelong-arg` of `testdata/features/preproc/PRE-06-definelong-call-forms`. preprocessor.md, features.md
   PRE-06 and the list of statements outside the subset in [spec/stdlib.md](../spec/stdlib.md) section 3 (which said
   "an error issue for us") are corrected.
4. **`lifelineStrategy`.** [user/syntax-sequence.md](../user/syntax-sequence.md) listed `lifelineStrategy solid` /
   `nosolid` among the settings read and used it in an example. The code never reads it (unknown skinparams are
   ignored); probes with `solid` and `nosolid` gave output identical to the control apart from source-line attributes,
   which is what PlantUML does ([spec/sequence.md](../spec/sequence.md) §10.3). The page now says it is accepted and has
   no effect, and the example no longer uses it. features.md SEQ-32 moves from "In progress" to "Done" on the same
   ground; the STY-10 row only counts its use and is unchanged.

The four entries are removed from the inventory's discrepancy list and the affected rows point to the corrected pages.
No row changed status, so the summary counts are unchanged.

## Open

- **Wording of the "only sequence diagrams" message** (a suggestion for the owners, not done here because it changes
  output that callers may match): reword it to something like "This diagram type is not supported", or report
  `Syntax Error?` at the first statement no family accepts, which is what the other arrangements of the same input get.
  Whether PlantUML reports these inputs at the `@startuml` line or at the construct's line would need a spec session
  with the oracle.
- **Class `<style>` rules against the oracle.** Which class selectors and properties PlantUML honours, and whether
  `LineStyle`, `MinimumWidth` or `root { BackgroundColor }` act there, is unmeasured; a spec session would probe each
  selector and property of item 1 in a class and in an object diagram.
- **`!definelong` defaults and named arguments.** Whether the oracle accepts `!definelong D(x, y=7)` or a call
  `D(x=1)` is unmeasured.
