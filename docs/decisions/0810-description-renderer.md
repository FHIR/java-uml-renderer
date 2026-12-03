# 0810 Description renderer: pipeline, numbering and drawing rules

Date: 2026-12-02. Work packages: WP-4.5, WP-4.2. Builds on [decision 0800](0800-description-parser-and-model.md),
[0801](0801-description-shape-library.md) and the class renderer decisions (06xx).

## Pipeline

`DescriptionRenderer` (package `org.hl7.fhir.uml.graph.description`) mirrors `ClassRenderer`: the directives are replayed
into the skinparam reader, `ClassStyleBlocks.apply` (with a description prefix function) reads `<style>` blocks, a
`DescriptionScene` builds a `LayoutGraph` (nodes, clusters, edges, notes), `LayeredLayoutEngine` places it, and the scene
draws in the oracle's DOM order. Furniture comes from `FurnitureComposer` with `FurnitureMetrics.GRAPH`.
`DescriptionLook` wraps `ClassLook` and answers only user-set styles (the default look store carries sequence defaults
such as the `#E2E2F0` actor fill, which the oracle does not use here).

## Numbering and DOM order

One counter in creation order gives the ids `entNNNN` and `lnkN`. Events are sorted by (source line, kind, sequence)
with kinds cluster, leaf, link, note. An unnamed note takes two numbers and attaching it one more; an up or left link
takes one extra number and its `data-entity-1/2` are swapped (probe CMP-10/f); a note on a container gets a dashed
link numbered note + 1. The DOM lists clusters first, then nodes, then links.

## Drawing rules taken from stored output

- Link labels are left aligned (class: centred); a quoted label loses its quotes; `<<x>>` becomes a guillemet pair; `\l`
  and `\r` break lines. An empty line draws a single space with no `textLength`; a line of only spaces draws nothing; a
  label of only spaces gives a bare 20 x 20 box.
- Bracket bodies: open styles end with the line; `----` is a solid and `....` a dotted (1,2) rule across the box in the
  outline colour.
- A stereotype on a non-tabbed container is an italic centred line above the bold title and grows the top padding.
- Container padding: top 26.5 + title height (+ stereotype), node +9, sides +10, bottom +4, database +15, minimum width
  floor(text width) + 16. A cloud is the shape library cloud stretched to the box.
- A package without braces has stroke 0.5 and its alias in a bold tab (alias width + 12.5 + 13).
- Any "." in an arrow body makes the link dotted. `usecase`, `component` and `deployment` `ArrowColor` act as the arrow
  colour. Inline colour `back:` is accepted. `url of X is [[...]]` wraps the entity in an anchor.
- `skinparam ParticipantPadding` draws the multi-line warning banner (the oracle ignores it).
- A description diagram with no plain leaf is drawn with description shapes but typed `CLASS`; a lone `package P` is
  typed `DESCRIPTION`.
