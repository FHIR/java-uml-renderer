# 0801 Description diagram shape library

Date: 2026-12-02. Work package: WP-4.3. Authority: [spec/description.md](../spec/description.md) sections 4 and 5.2.

## What was built

Package `org.hl7.fhir.uml.draw.shapes`: pure display-list builders. `Shapes.entity(kind, textWidth, textHeight, style)`
returns a `Shape` (size, elements relative to its top left corner, text position); `ContainerShapes.outline(kind, w, h,
titleWidth, fill, line, rx)` returns the outline of a container and where its title goes. Kinds: rectangle/agent, card,
storage, file, artifact, database, queue, stack, collections, folder, node, frame, component (UML2, UML1, rectangle),
action, process, person, cloud, use case, actor (stick, awesome, hollow), interface, boundary, control, entity, label.
Sizes and offsets are the measured ones from the spec.

## Fidelity (`ShapeFidelityTest`, stored official SVGs, oracle not run)

- Entity shapes: 145 (probe, label) pairs over CMP-01/02/03/04/06/08 (five label sizes each) match the official element
  kinds, coordinates (tolerance 0.002; person 0.01) and stroke widths: 0 differ. Overall sizes match too.
- Containers: 16 cluster outlines of CMP-05 match within 0.002.
- Use case ellipse: exact (0.01) for the one-line labels, within 0.9 px (multi-line, wide labels up to 1.1 px in rx) for
  the others. Regime C is fitted, not derived.
- Cloud: only the size class is checked (within 6 x 8 px); the outline is the measured one stretched.

## Gaps

- Cloud outline is an approximation; the use case ellipse formula for 2 and 3 lines and very wide labels is a fit; the
  business use case mark, the package entity shape, hexagon and label sizes are unverified; fonts and text measuring are
  not part of this package.
