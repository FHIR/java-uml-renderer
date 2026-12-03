# 0811 Description dispatch and shared drawing with the class renderer

Date: 2026-12-02. Work packages: WP-4.5, WP-4.2. Complements [decision 0810](0810-description-renderer.md) and
[decision 0601](../decisions/0601-class-dispatch.md).

## Dispatch

`UmlRenderer.descriptionBlock` now draws every block the description parser claims (`DESCRIPTION`), including the blocks
both the description and class parsers accept: the oracle draws those with description shapes (typed `CLASS` when the
description has no plain leaf). The `bothAccept` helper is gone. On `ERROR` the class parser is tried first; only if it
rejects too is the description issue reported. In `classOverride` a description claim wins and otherwise the old class
path runs unchanged. Class corpus totals are unchanged (371 / 371 / 327 / 292) and so are the class probes.

## Shared code instead of copies

To reuse the class drawing, these became public (no behaviour change): `LinkDrawing` (inset, linkType, glyph,
labelLayout with an alignment overload, drawLabel, drawRoute, wrapLink), `ClassLook` (constructor and style getters,
`InlineStyle`), `NoteBox` (new constructor for a colour and link), `ClassStyleBlocks.apply` (a prefix-function overload),
`ClassRenderer.withBanner` (multi-line overload, `withBackgroundRect`). `ClassScene` delegates its label and route drawing
to `LinkDrawing`. `Note` gained the `group` field (container where written); `Arrows` marks any "." body dotted;
`InlineStyle.parse` accepts `back:`.
