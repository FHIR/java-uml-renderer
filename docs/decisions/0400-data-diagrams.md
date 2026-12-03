# 0400 JSON and YAML diagrams

Date: 2026-12-02. Work package: WP-2.7. Package: `org.hl7.fhir.uml.data`. Spec: `docs/spec/data.md`. No oracle was run;
everything below comes from the stored official output.

## Result

| Suite | Cases | T0 | T1 | T2 | T3 |
|---|---|---|---|---|---|
| `testdata/features/json` (46 images, scored per case file) | 2 | 2 | 2 | 2 | 2 |
| corpus data files (5 distinct files, the 3 copies of `structure.plantuml` count once) | 5 | 5 | 5 | 4 | 5 |

Every one of the 46 probe images passes T0 to T2 on its own. The corpus gap is the large FHIR resource example
(`structure.plantuml`, 16 boxes, 4 nesting levels): T0 and T1 pass, T2 fails because the boxes of the upper left half are
placed 45 px lower than in the oracle (the right half is within 2 px). See "Vertical placement" below. T2 is 80% on the
corpus against the plan's 90% target for this milestone; the other four corpus files and all probes are within 1 px.

## Reading the data

- `JsonReader`: strict JSON, one value is the whole body. All escapes, surrogate pairs, numbers kept as written,
  duplicate keys kept in order. Nesting limit 200, value budget `Limits.maxElements`; anything else (trailing text,
  second value, truncated) is "not JSON". Hand written, recursion bounded, `StackOverflowError` caught.
- `YamlReader`: the subset the probes and the corpus show: block mappings and sequences by indentation (including
  `- key: v` items and a sequence at the key's own indent), plain and quoted scalars (quotes dropped), `[a, b]` inline
  sequences of plain items, `#` comments. Flow mappings, `a: [` and every other scalar stay text. `---`, block scalars
  (`|`, `>`), tabs in the indent and stray deeper lines give "not YAML". A repeated key replaces the earlier value in
  place (JSN-02/n shows one row; the spec text said both are drawn, the stored output is the authority). Every YAML
  scalar is text, so `true` and `null` are drawn as written (unlike JSON, JSN-02/b).
- Text that is not data is not an error: one line of monospace text, as drawn by the oracle (spec section 4).

## Drawing

- Cells are Creole (`CreoleParser.parseLabel`) laid out with the text package, so bold, links and `<color:..>` work.
  Strings with a line feed or no visible characters are single plain runs; a line feed has no advance (JSN-01/t, u), the
  empty string is one no-break space.
- Table geometry, canvas and element order follow the spec; links are drawn after all boxes, the links of a box after
  those of its descendants (postorder), per the stored output. Link curve control points and the arrow head are
  approximated from two fitted examples; the tip is placed on the target's left edge (the oracle clips at the box
  outline, so for very wide targets it differs). Shapes without text are not compared by T2.
- The children column is `round(parent column right) + 37`; a box is centred in its column (snapped to half a pixel);
  empty `{}` and `[]` are 30 x 15 boxes (JSN-01/f), placed at the column start plus half the width difference.
- `title`, `header`, `footer`, `caption`, `legend`, `scale` come from the common command parser. A data diagram keeps the
  quotes of a quoted title (corpus `its_v2`), unlike the other families, so `DataBlock` restores them. The furniture
  composer got a `DATA` preset (inset 10, title side pad 20); `FurnitureMetrics` gained a seventh component `sidePad`
  with a six argument constructor kept for the existing presets. Skinparams are read and, as in the probes, have no
  visible effect (page colour included).
- `<style>`: `jsonDiagram` / `yamlDiagram` with `node`, `highlight` and `arrow` rules and the properties
  `BackgroundColor`, `LineColor`, `FontColor` (`DataStyle`); only `node.BackgroundColor` is evidenced (JSN-01/q).
- `#highlight "a" / "b"`: path of keys, array indexes as `"0"`; the row at the end of the path gets the rectangle.
  Style variants (`<<name>>`) are ignored.

## Vertical placement (the one approximation)

The oracle lays the boxes out as a left to right layered graph: one column per nesting level, boxes in source order,
18 apart, each link leaving from its row (rows 20 apart, centred on the box) and arriving at the centre of the child.
Observed rules, all checked on the probes: centre positions are integers in the oracle's units with box heights rounded
to whole pixels for the spacing (`gap = round(h1)/2 + round(h2)/2 + 18`); a parent sits where the links to its children
want it (c: the midpoint of the flat range, rounded down); a chain of single children is straight.

The implementation minimises the total link length exactly (`LinkLengthSolver`): the problem is the dual of a minimum
cost circulation (unit flows on the links, unbounded on the column constraints), cancelled along negative cycles, positions
taken as the midpoint of the two extreme potentials. Bounded: 400 boxes and the layout budget; beyond that, alternating
median sweeps (L1 isotonic regression per column) are used. A final balancing pass moves each box to the middle of the
flat part of its own cost.

The shortest total length is not unique for large trees: the left cluster of `structure.plantuml` can slide 130 px
without changing the cost, and the oracle sits at a point of that plateau that we have not been able to predict (not the
middle, not an end; the oracle's own total is within rounding of ours). Variants tried and rejected: preferring the
parent link, the child link, deeper or shallower ranks, boxes with more rows, taller boxes, larger source index, and
balance sweeps in other orders. An implementation of the oracle's own tie-break would need its source, which is out of
bounds; the next step would be more evidence (more nested corpus files) to fit a rule. The probes and every corpus file
with up to 5 boxes are exact.

## Dispatch

`UmlRenderer.renderBlock` sends `@startjson` and `@startyaml` blocks to `renderData` (one helper, three lines in the
dispatcher). The block kind comes from the splitter; no type detection beyond that is needed. The sequence path is
unchanged.

## Harness

`DataSuite` / `DataSuiteTest` in the conformance module follow `SequenceSuite`: render the feature probes
(`testdata/features/json`), write and compare the committed `ours/` snapshots (`-Dconformance.approve` rewrites them), score
per file, and, when `UML_CORPUS_DIR` is set, score the corpus files whose official output is JSON or YAML (floors: T0
100%, T1 99%, T2 80%). `testdata/corpus/baseline/scorecard.json` is not touched.

## Not done

Highlight style variants and `<style>` properties beyond the three colours; long string wrapping; YAML anchors, aliases,
multi-document streams, flow mappings and tags (all as the spec lists them in section 8); the exact link curves; the
plateau tie-break above. `!theme plain` for sequence output already exists (`SequenceRenderer.themeOf`), so WP-5.1-lite
needed no work.
