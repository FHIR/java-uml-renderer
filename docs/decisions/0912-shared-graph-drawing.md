# 0912 Shared graph drawing and the unlinkedRanked layout option

Date: 2026-12-02. Work packages: WP-4.6, WP-4.7.

- New package-level helpers in `org.hl7.fhir.uml.graph`, extracted from the class renderer so state and legacy
  activity diagrams draw nodes, edges and notes the same way: `GraphLook` (prefix based style access), `GraphDraw`
  (arrow head, polygon, cubic path, `entNNNN` ids), `NoteShape` (note outline and fold), `GraphFrame` (replays the
  skinparam and common commands, composes furniture with `FurnitureMetrics.GRAPH`, writes the SVG).
- The class renderer keeps its own `ClassLook` and now delegates its arrow head and note outline to the shared helpers;
  its output is unchanged (class corpus T0 371, T1 327, T2 292; probes T0 23/T1 14/T2 22 and 16/15/14).
- `LayoutOptions.withUnlinkedRanked(true)` (default false) puts nodes without any edge on rank 0 in one row, centred,
  instead of the class-style grid. State and legacy activity diagrams use it (STA-01, ACO probes).
