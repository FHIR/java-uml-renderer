# 1010 Object renderer

Date: 2026-12-02. Work package: WP-3.9 (drawing half). Builds on [decision 1000](1000-object-parser-and-model.md) (parser and
model), [decision 0700](0700-class-renderer.md) and [0701](0701-class-burn-down.md) (class renderer) and
`docs/spec/object.md`. Evidence: the stored official output of `testdata/features/object/*` and the corpus. The oracle was not run.

## Design

An object diagram is drawn by the class pipeline. `ObjectAdapter.toClassModel` converts the parsed `ObjectDiagram` into a
`ClassDiagram` (objects and maps become `OBJECT` and `MAP` entities; every link, package, note and statement carries over)
and `ObjectRenderer` calls `ClassRenderer.renderObjects`, which runs the same scene, layout, furniture and SVG steps with
one flag. The flag makes `EntityBox` size and draw an object or map as the spec says; every other class path is unchanged.
`UmlRenderer.objectBlock` now calls the renderer (a small edit; it became an instance method for the measurer).

## Rules found (all measured from stored output)

- **Object box.** Header is text height + 4 (20.488 for one line), width `max(name + 14, widest row + 12)`, one compartment
  (8 + rows, or 16 when empty) behind one divider; no spot, no underline, no method compartment. Rows are text; the visibility
  icon is the class one. The class renderer used to underline an object name (`__name__`); the oracle never does (OBJ-01/s,
  corpus), so that was removed for every diagram. A blank line of a row (including the one a trailing `\n` leaves) is a line of
  one no-break space with no `textLength`.
- **Map box.** Header as above, then one row per `key => value`: key column width K (widest key) with keys centred, a
  vertical line at `x + K + 10`, values 5 right of it, width `K + V + 20`, row height text + 4, a full-width line under the
  header and under each row but the last. A key written twice keeps its first place and takes the later value (corpus
  obs-neonat-ig). An anchored row (`key *-> t`) has no value cell, no vertical line and its key is centred on the whole row.
- **In-body links.** `key *-> t` is drawn with a filled diamond at the target end and no arrow, typed `dependency`
  (OBJ-03 a, c, i). The scene marks these through `Relation.generated` (only the adapter sets it, only in object mode).
- **Parser fixes** found while drawing: a link may end at a package (found by id or last segment, as in the class parser);
  a quoted link label loses its quotes; a label with `\n` keeps its arrow character; `...` is a row, not a separator.
- **Shared with class output** (class corpus T1 327 to 331, nothing lost): `<<x>>` in a link label shows as a guillemet pair; a
  `diamond` takes `activityDiamond*` colours; a gradient stroke is written as `url(#id)` and the header strokes use the
  border thickness.

## Conformance

`ObjectSuite` and `ObjectSuiteTest` (conformance module) cover the 5 object probes (`ours/` snapshots), every block the
oracle drew as its own case (a probe holding a rejected block compares nothing as a whole: 87 blocks) and the 79 corpus
object files (`scorecard-corpus-object.json` in the run output; the union baseline is the orchestrator's).

| Suite | Files | T0 | T1 | T2 |
|---|---:|---:|---:|---:|
| Corpus object | 83 | 83 | 52 | 75 |
| Probe blocks | 87 | 87 | 76 | 76 |
| Probes as cases | 5 | 5 | 3 | 4 |

## Causes left open

- **Icons `<&name>`** (TXT-14, text stage): 27 of the 31 corpus T1 misses, and the 10 OBJ-05 blocks. Drawn as the literal text.
- **Same rank with parallel edges** (OBJ-03 o, v; corpus T2 8 files): the oracle keeps both ends of a pair of edges on one
  rank when one of them is single-dash; the layout engine takes the longer.
- **Creole across `\n`** (`<b>` ends at a line break in the oracle), **style blocks** (`scale`, title colour in
  idea4rc) and **legend tables**: shared text and furniture stages.
- **Row-anchored edge start**: only the single-dash form leaves from the row; longer forms leave from the box, which the
  generic routing already does. Several anchored rows place their targets irregularly in the oracle and are not modelled.
