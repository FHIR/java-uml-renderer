# Code map

Part of the [hand-over package](README.md). Base commit `5dc0b0dd79081a982572f50b536d2d4e7027a01a` (refreshed from
`9d67f7c1` by decision 1409). Sizes are lines of Java including the 22-line licence header of every file, at the base
commit; they will drift.

## Modules

| Module | Purpose | Main code | Tests | Dependencies |
|-|-|-|-|-|
| `org.hl7.fhir.uml.core` | The library: PlantUML-subset text in, SVG out. The only shipped artifact that matters. | 264 files, 61,332 lines | 106 files, 22,564 lines | none beyond the JDK at runtime (plan §1, enforced by review); JUnit 5 at test scope |
| `org.hl7.fhir.uml.cli` | A thin command-line runner (`render <file…>`), decision [0017](../decisions/0017-public-api-and-cli.md) | 2 files, 229 lines | 2 files, 203 lines (one checks the packaged core jar's contents, decision [1405](../decisions/1405-font-metrics-review-fixes-2.md)) | core |
| `org.hl7.fhir.uml.conformance` | The comparator (tiers T0 to T3), scorecards and the suite harnesses that run the feature, publisher and corpus cases against stored oracle output (plan §7.3, decisions [0002](../decisions/0002-comparator-design.md), [0003](../decisions/0003-comparator-tolerances.md), [1371](../decisions/1371-t3-rasterisation.md)) | 19 files, 4,148 lines | 42 files, 8,878 lines | core; Apache Batik at test scope (T3 rasterisation, decision 1370) |

Build: the parent [pom.xml](../../pom.xml) pins Java 17 and bans `net.sourceforge.plantuml:*` through the Maven enforcer;
`com.mycila:license-maven-plugin` checks the MIT header of every Java file (decision [0001](../decisions/0001-build-scaffold.md)).
The core module also packages [THIRD-PARTY-NOTICES.md](../../THIRD-PARTY-NOTICES.md) as the jar entry META-INF/THIRD-PARTY-NOTICES.md
and excludes the retired mixed-licence font file from the jar ([org.hl7.fhir.uml.core/pom.xml](../../org.hl7.fhir.uml.core/pom.xml)).

## Pipeline

[plan §6.2](../plan.md#62-pipeline): source text → `source` (blocks, names, line origins) → `preproc` (includes,
defines, comments, themes, standard library) → family dispatch in `UmlRenderer` → family parser and model
(`sequence`, `activity`, `tree`, `data`, `graph.*`) → layout (family layout, or the `layout` engine for graph families)
→ display list (`draw`) with furniture (`furniture`) → `svg`. Text (`text`) and style (`style`) are used by every stage
after preprocessing.

## Packages of `org.hl7.fhir.uml` (core)

Each row: what the package is for, its main classes (largest first), size, what drove it (spec and decisions), and
bundled data. All paths are under `org.hl7.fhir.uml.core/src/main/`.

### `org.hl7.fhir.uml` — public API (8 files, 1,295 lines)

- **For:** the library's public surface (plan §6.6): `UmlRenderer` (builder, `render`, family dispatch), `RenderRequest`,
  `RenderResult`, `RenderedImage`, `Issue`, `IncludeResolver`, `Limits`, `Version`.
- **Main classes:** [UmlRenderer](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/UmlRenderer.java) (about 640
  lines: `render`, `renderAll`, `renderBlock`, the `*Block` dispatch methods, `KNOWN_KINDS`),
  [Limits](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/Limits.java),
  [RenderRequest](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/RenderRequest.java) (including
  `builtInFontMetrics`).
- **Drove it:** plan §6.6, decisions [0017](../decisions/0017-public-api-and-cli.md), [1332](../decisions/1332-error-parity-implementation.md),
  [1336](../decisions/1336-start-kind-provenance.md), [1346](../decisions/1346-date-builtin-clock.md) (clock),
  [1395](../decisions/1395-font-metrics-design.md); spec [errors.md](../spec/errors.md).

### `.source` — blocks and line origins (5 files, 467 lines)

- **For:** decoding (UTF-8, BOM, line endings), splitting `@start…`/`@end…` blocks, image names (`name`, `_001`), line
  origins. **Main classes:** `BlockSplitter`, `ImageNames`, `SourceText`, `SourceLine`, `SourceBlock`.
- **Drove it:** decision [0007](../decisions/0007-source-layer.md) (its heading says "0004", an old number), spec
  [errors.md](../spec/errors.md) section 3.

### `.preproc` — preprocessor and standard library (4 files, 2,113 lines)

- **For:** `!include` family through the caller's resolver, `!define`, variables, `!if`, the macro subset the Archimate
  library needs (`!procedure`, `!function`, …), `!pragma`, `!theme` lines, comments, the standard library and the
  material macros. **Main classes:** [Preprocessor](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/preproc/Preprocessor.java)
  (about 1,340 lines), `Expr` (expressions and built-ins), [StandardLibrary](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/preproc/StandardLibrary.java).
- **Drove it:** decisions [0008](../decisions/0008-preprocessor.md), [1313](../decisions/1313-stdlib-spec.md),
  [1324](../decisions/1324-stdlib-implementation.md), [1349](../decisions/1349-material-spec.md),
  [1355](../decisions/1355-material-implementation.md), [1346](../decisions/1346-date-builtin-clock.md); spec
  [stdlib.md](../spec/stdlib.md), [material.md](../spec/material.md).
- **Bundled data:** `org/hl7/fhir/uml/preproc/stdlib/archimate/` — the Archimate-PlantUML library files, verbatim from
  their upstream (MIT), 10 files, about 137 KB, written by `tools/stdlib/gen_archimate_puml.py`.

### `.text` — markup, rich text, measurement, icons, sprites (22 files, 5,493 lines)

- **For:** the Creole and HTML-like markup parser, the rich-text model, text-block layout (lines, wrapping, lists,
  tables, tree rows), text measurement (`TextMeasurer`: `JdkTextMeasurer` by default, `BuiltInTextMeasurer` opt-in),
  OpenIconic icons, material icons, sprites (pixel and SVG). **Main classes:** `CreoleParser`, `TextBlockLayout`,
  `SpriteMarkupReader`, `SpriteSet`, `BuiltInTextMeasurer`, `FontMetricsData`, `Sprite`, `PathSegments`,
  `JdkTextMeasurer`, `OpenIconic`, `SpriteLibrary`, `MaterialIcons`, `Guillemets`.
- **Drove it:** decisions [0011](../decisions/0011-text-model-and-layout.md), [0012](../decisions/0012-style-text-integration-seam.md),
  [1311](../decisions/1311-openiconic-spec.md), [1314](../decisions/1314-openiconic-implementation.md),
  [1315](../decisions/1315-sprites-implementation.md), [1317](../decisions/1317-sprite-limits-and-review-fixes.md),
  [1318](../decisions/1318-creole-table-implementation.md), [1327](../decisions/1327-nonlatin-implementation.md),
  [1395](../decisions/1395-font-metrics-design.md), [1396](../decisions/1396-font-metrics-implementation.md),
  [1402](../decisions/1402-font-metrics-review-fixes.md); specs [defaults.md](../spec/defaults.md),
  [creole-tables.md](../spec/creole-tables.md), [text-nonlatin.md](../spec/text-nonlatin.md),
  [openiconic.md](../spec/openiconic.md), [sprites.md](../spec/sprites.md), [material.md](../spec/material.md),
  [font-metrics.md](../spec/font-metrics.md).
- **Bundled data** (all generated by `tools/stdlib/`, see [licences.md](licences.md)):
  `org/hl7/fhir/uml/text/openiconic/icons.tsv` (Open Iconic, 41 KB),
  `org/hl7/fhir/uml/text/sprites/archimate.tsv` (Archimate sprites, 81 KB),
  `org/hl7/fhir/uml/text/material/icons.tsv` (Google and community Material, 690 KB),
  `org/hl7/fhir/uml/text/fontmetrics/set-1/` (DejaVu-derived, 261 KB) and `org/hl7/fhir/uml/text/fontmetrics/set-2/` (Liberation-derived, 167 KB): one upstream and one
  licence per directory (decision 1402); `FontMetricsResourcesTest` (core) and `CoreJarContentsTest` (CLI) fail on any other
  file under `fontmetrics/`, such as the retired mixed file of a stale build (decision 1405).

### `.style` — colours, skinparams, `<style>`, themes (15 files, 1,919 lines)

- **For:** colours and gradients, the skinparam store and reader, the `<style>` block reader and style sheet, the
  default look as data, built-in themes, style resolution. **Main classes:** `StyleResolver`, `StyleBlockReader`,
  `StyleSheet`, `Themes`, `SkinparamReader`, `Color`, `Theme`, `Fill`, `NamedColors` (W3C keywords), `SkinparamStore`,
  `DefaultLook`, `KnownSkinparams`.
- **Drove it:** decisions [0010](../decisions/0010-style-model.md), [0012](../decisions/0012-style-text-integration-seam.md),
  [0200](../decisions/0200-style-blocks-trees-and-wbs.md), [1100](../decisions/1100-theme-mechanism.md),
  [1101](../decisions/1101-unknown-and-file-themes.md), [1102](../decisions/1102-theme-data-and-gaps.md); specs
  [defaults.md](../spec/defaults.md), [style-blocks.md](../spec/style-blocks.md), [themes.md](../spec/themes.md).
- **Bundled data (ours, measured from oracle output):** `org/hl7/fhir/uml/style/default-look.properties`,
  `known-skinparams.txt` (names from the corpus survey), `themes/{plain,spacelab,toy,vibrant}.properties`
  ([disclosures.md §4](disclosures.md#4-reference-tool-output-reproduced-in-code-and-data)).

### `.model` — common commands (5 files, 651 lines)

- **For:** statements every family shares: `title`, `header`, `footer`, `caption`, `legend`, `scale`, `skinparam`-level
  settings. **Main classes:** `CommonCommandParser`, `CommonCommands`, `ScaleSpec`, `CommonSettings`.
- **Drove it:** decisions [0013](../decisions/0013-furniture-and-common-commands.md), [0050](../decisions/0050-dpi-scale-and-footer-placement.md),
  [1350](../decisions/1350-scale-width-spec.md), [1356](../decisions/1356-scale-fit-implementation.md); specs
  [defaults.md](../spec/defaults.md) section 5, [scale.md](../spec/scale.md).

### `.furniture` — title, legend, header, footer, canvas (7 files, 1,173 lines)

- **For:** composing a family's drawing with its furniture, canvas rounding, `scale`, `topurl`, background.
  **Main classes:** `FurnitureComposer`, `TextDrawing` (text runs, icons, sprites, glyph outlines), `FurnitureMetrics`,
  `TopUrl`. Not in plan §6.3's table (the plan puts furniture under `.draw`); split out in decision 0013.
- **Drove it:** decisions 0013, 0050; spec [defaults.md](../spec/defaults.md).

### `.sequence` — sequence diagrams (22 files, 8,431 lines)

- **For:** parser, model, layout and drawing of sequence diagrams, including teoz mode. **Main classes:**
  [SequenceLayout](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/sequence/SequenceLayout.java) (about 3,900
  lines), `SequenceParser` (one method per statement kind), `SequenceDrawing`, `SequenceRenderer`, `Placed`,
  `MessageSyntax`, `Item`, `SeqStyle`.
- **Drove it:** spec [sequence.md](../spec/sequence.md); decisions [0014](../decisions/0014-sequence-parser-and-model.md)
  to [0140](../decisions/0140-sequence-round-6.md), [1322](../decisions/1322-teoz-spec.md), [1323](../decisions/1323-sequence-round-7.md),
  [1330](../decisions/1330-sequence-lane-spec.md), [1335](../decisions/1335-sequence-lanes-implementation.md),
  [1338](../decisions/1338-sequence-clamp-spec.md), [1340](../decisions/1340-sequence-clamp-implementation.md),
  [1373](../decisions/1373-sequence-leftovers-spec.md), [1378](../decisions/1378-sequence-leftovers-implementation.md),
  [1386](../decisions/1386-sequence-json-leftovers-spec.md), [1388](../decisions/1388-sequence-leftovers-implementation-2.md).

### `.activity` — activity diagrams, new syntax (8 files, 7,912 lines)

- **For:** parser, model, structured layout with swimlanes, and the placement model. **Main classes:**
  [ActivityLayout](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/activity/ActivityLayout.java) (about 3,540
  lines), [ActivityPlacement](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/activity/ActivityPlacement.java)
  (about 2,060), `ActivityParser`, `LegacyActivity` (the placeholder for quoted-arrow legacy diagrams of decision 0320),
  `ActStyle`, `ActivityRenderer`.
- **Drove it:** spec [activity.md](../spec/activity.md); decisions [0300](../decisions/0300-activity-parser-and-model.md)
  to [0362](../decisions/0362-activity-partition-edges-and-lane-forks.md), [1351](../decisions/1351-activity-sequence-spec.md),
  [1357](../decisions/1357-sequence-activity-implementation.md), [1372](../decisions/1372-activity-placement-spec.md),
  [1377](../decisions/1377-activity-placement-implementation.md), [1380](../decisions/1380-activity-spec-round-2.md) to
  [1385](../decisions/1385-activity-placement-increment-3.md), [1405](../decisions/1405-font-metrics-review-fixes-2.md) (a lane is
  widened once when a built-in connector label would leave it).

### `.tree` — mindmap and WBS (9 files, 1,695 lines)

- **For:** the tree parser (bullets, `+`/`-`, indentation, boxless, colours, multi-line nodes), the mindmap tidy-tree
  layout, the WBS layout, drawing. **Main classes:** `TreeParser`, `TreeLayout`, `TreeStyle`, `WbsLayout`,
  `TreeRenderer`, `TreeDrawing`.
- **Drove it:** spec [mindmap.md](../spec/mindmap.md); decision [0200](../decisions/0200-style-blocks-trees-and-wbs.md);
  tidy trees after Buchheim, Jünger, Leipert (2002) per plan §6.5.

### `.data` — JSON and YAML (10 files, 1,837 lines)

- **For:** `@startjson` / `@startyaml`: readers, the table-tree layout, `#highlight`, drawing. **Main classes:**
  `DataLayout`, `YamlReader`, `JsonReader`, `LinkLengthSolver`, `DataDrawing`, `DataBlock`.
- **Drove it:** spec [data.md](../spec/data.md); decision [0400](../decisions/0400-data-diagrams.md).

### `.graph` — shared graph-family code (15 files, 1,788 lines)

- **For:** what the class, object, description, state and legacy-activity families share: arrow specs, notes, shared
  statements (`skinparam`, `hide`/`show`, `left to right direction`, …), drawing helpers, look. **Main classes:**
  `DottedTails`, `QualifiedIds` (the class and object parsers' id indexes, decisions 1400 and 1406), `GraphLook`, `SharedStatements`, `GraphFrame`, `NoteReader`, `ArrowSpec`, `GraphDraw`, `NoteShape`,
  `DirectiveReplay`, `HideShow`, `GraphFail`.
- **Drove it:** decisions [0811](../decisions/0811-description-dispatch-and-shared-drawing.md), [0912](../decisions/0912-shared-graph-drawing.md),
  [1011](../decisions/1011-graph-theme-hook.md).

### `.graph.clazz` — class diagrams (25 files, 6,854 lines)

- **For:** class parser and model, the scene that maps a class diagram onto the layout graph, class boxes, links and
  their ends, clusters (`package`, `namespace`), notes. **Main classes:** `ClassParser` (about 1,810 lines), `ClassScene`,
  `EntityBox`, `ClassLook`, `LinkDrawing`, `ClassRenderer`, `ArrowSyntax`, `ClassStyleBlocks`, `ClusterShape`, `NoteBox`.
  (`clazz` because `class` is a keyword.)
- **Drove it:** spec [class.md](../spec/class.md), [graph-layout.md](../spec/graph-layout.md); decisions
  [0600](../decisions/0600-class-parser-and-model.md), [0601](../decisions/0601-class-dispatch.md), [0700](../decisions/0700-class-renderer.md),
  [0701](../decisions/0701-class-burn-down.md), [1329](../decisions/1329-class-routing-spec.md), [1333](../decisions/1333-class-routing-implementation.md),
  [1394](../decisions/1394-class-layout-budget-error.md), [1400](../decisions/1400-class-budget-review-fixes.md),
  [1406](../decisions/1406-class-budget-review-fixes-3.md) (the layout-budget error on one absolute block deadline).

### `.graph.object` — object and map diagrams (10 files, 1,811 lines)

- **For:** the object parser and model (`object`, `map`, rows), adapted onto the class scene. **Main classes:**
  `ObjectParser` (about 1,230 lines), `ObjectAdapter`, `ObjectNode`, `ObjectRenderer`.
- **Drove it:** spec [object.md](../spec/object.md); decisions [1000](../decisions/1000-object-parser-and-model.md),
  [1010](../decisions/1010-object-renderer.md), [1406](../decisions/1406-class-budget-review-fixes-3.md) (deadline polling in the parse).

### `.graph.description` — component, deployment, use case (17 files, 3,650 lines)

- **For:** the description parser (keywords and shorthands such as `[Name]`, `(Name)`, `:Actor:`), containers, links,
  `together`, notes; the scene and drawing. **Main classes:** `DescriptionParser` (about 1,370 lines),
  `DescriptionScene`, `DescriptionLook`, `Arrows`, `DescriptionRenderer`.
- **Drove it:** spec [description.md](../spec/description.md); decisions [0800](../decisions/0800-description-parser-and-model.md),
  [0801](../decisions/0801-description-shape-library.md), [0810](../decisions/0810-description-renderer.md),
  [0811](../decisions/0811-description-dispatch-and-shared-drawing.md), [0812](../decisions/0812-description-conformance-and-open-causes.md).

### `.graph.state` — state diagrams (9 files, 2,654 lines)

- **For:** the state parser and model (composite states, regions, history, notes), the scene with nested levels.
  **Main classes:** `StateScene`, `StateParser`, `StateBox`.
- **Drove it:** spec [state.md](../spec/state.md); decisions [0900](../decisions/0900-state-parser-and-model.md),
  [0902](../decisions/0902-state-and-legacy-dispatch.md), [0910](../decisions/0910-state-renderer.md).

### `.graph.oldactivity` — activity diagrams, old syntax (5 files, 1,365 lines)

- **For:** `(*)` diagrams: parser, model, scene. **Main classes:** `OldActivityScene`, `OldActivityParser`,
  `OldActivityDiagram`.
- **Drove it:** spec [activity-legacy.md](../spec/activity-legacy.md); decisions [0901](../decisions/0901-legacy-activity-parser-and-model.md),
  [0911](../decisions/0911-legacy-activity-renderer.md).

### `.layout` — the graph layout engine (31 files, 6,916 lines)

- **For:** a layered layout of nodes, edges and nested clusters that knows nothing about UML (plan §6.5, decision D2):
  cycle removal, network-simplex ranking, crossing reduction, coordinate assignment, clusters bottom-up, edge routing
  (spline, polyline, orthogonal), labels, notes, a deadline. **Main classes:**
  [LevelLayout](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/layout/LevelLayout.java) (about 1,500 lines),
  [LayeredLayoutEngine](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/layout/LayeredLayoutEngine.java) (about
  1,430), `Positioning`, `Ordering`, `NetworkSimplex`, `Geometry`, `LayoutGraph`, `Ranking`, `LayoutOptions`, `Layers`,
  `Obstacles`, `Deadline`, `FlatDetour`, `LayoutClock` (a thread-scoped clock for the class and object deadlines, so tests
  can drive expiry, decision 1406).
- **Drove it:** the literature in [plan §6.5](../plan.md#65-graph-layout) (cited in the Javadoc of each step); spec
  [graph-layout.md](../spec/graph-layout.md), [width-fit.md](../spec/width-fit.md); decisions [0500](../decisions/0500-layered-layout-engine.md),
  [1320](../decisions/1320-same-rank-spec.md), [1325](../decisions/1325-same-rank-engine.md), [1331](../decisions/1331-note-placement-spec.md),
  [1334](../decisions/1334-note-placement-implementation.md), [1359](../decisions/1359-graph-clusters-implementation.md),
  [1363](../decisions/1363-graph-rules-implementation.md), [1365](../decisions/1365-graph-member-offset.md),
  [1384](../decisions/1384-width-fit-rules-implementation.md), [1389](../decisions/1389-width-fit-rules-implementation-2.md).

### `.draw` and `.draw.shapes` — display list and shape library (23 + 7 files, 1,477 + 947 lines)

- **For:** the immutable display list (`Rect`, `Line`, `Polygon`, `Ellipse`, `PathShape`, `TextRun`, `ImageShape`,
  `Group`, `Anchor`), paint and stroke, structural markers, arrow heads, transforms, glyph outlines; the shape library
  (actor, database, cloud, folder, node, …) and container shapes. **Main classes:** `Paint`, `DisplayTransform`,
  `Markers`, `GlyphOutline`, `ArrowHeads`, `PathData`; `shapes/Shapes`, `ContainerShapes`.
- **Drove it:** decisions [0004](../decisions/0004-display-list-and-svg-writer.md), [0801](../decisions/0801-description-shape-library.md);
  spec [oracle-svg-structure.md](../spec/oracle-svg-structure.md), [description.md](../spec/description.md).

### `.svg` — SVG writer (7 files, 884 lines)

- **For:** writing the display list as SVG 1.1 (attribute order, number formatting, escaping, gradients, shadows, link
  sanitising). **Main classes:** `SvgWriter`, `LinkPolicy`, `Xml`, `SvgOptions`, `Numbers`, `SvgDocument`.
- **Drove it:** decision [0004](../decisions/0004-display-list-and-svg-writer.md); spec
  [oracle-svg-structure.md](../spec/oracle-svg-structure.md).

## CLI and conformance packages

| Package | Files / lines | For |
|-|-|-|
| `org.hl7.fhir.uml.cli` | 2 / 229 | `Main` (argument handling, render to files, exit codes; an image name the file system refuses is a per-image error, decision 1397), `FolderIncludeResolver` (includes confined to a folder). Decision 0017. |
| `org.hl7.fhir.uml.conformance` | 2 / 295 | `Json` (a small JSON writer and reader for scorecards). |
| `….conformance.svg` | 3 / 728 | `SvgExtractor`, `SvgModel`: reads an SVG (ours or the oracle's) into a comparable model (spec oracle-svg-structure.md). |
| `….conformance.compare` | 10 / about 2,470 | `ModelComparator`, `LayoutUnit`, `Scorecard`, `DeclaredDirection`, `CaseResult`, `Tolerances`, `TierResult`, `Family`: the tiers T0 to T2 and the scorecard ratchet (decisions 0002, 0003, 1316, 1348, 1353, 1403, 1404, 1408); `HostIdentity` (the host id a corpus scorecard records: OS, architecture, JDK, Java font fingerprint and font metrics mode) and `DigestManifest` (SHA-256 of every SVG a corpus run produces), decision 1397. T3 rasterisation lives in the test tree (`compare/Raster`, Batik; the composite ink, canvas and colour score of decisions 1393 and 1398, the U+200B normalisation of 1408). |
| `….conformance.graph` | 3 / 467 | `GraphInvariants`, `GraphDrawing`, `Constraint`: the invariant checks used as graph T2 (decision 0003 revision, spec graph-layout.md). |
| `….conformance.report` | 1 / 184 | `HtmlReport`. |

The suite harnesses (`SequenceSuite`, `ClassSuite`, `ErrorSuite`, `GraphFamilySuite`, …) and their tests are in
`org.hl7.fhir.uml.conformance/src/test/java/`; they run the feature, publisher and corpus cases (see the runner map in
[traceability.md](traceability.md)).

## Tooling under `tools/` (outside the Maven reactor; Python 3, standard library only)

| Folder | Files | For | Notes |
|-|-|-|-|
| [tools/corpus/](../../tools/corpus/) | `fetch.py`, `build_manifest.py`, `triage.py`, `merge_scorecards.py` (+ tests), `compare_hosts.py` (+ tests), `corpus_common.py`; about 3,250 lines | Fetch the pinned corpus files (never committed), build the manifest with each repository's licence, triage, merge per-suite scorecards into the committed baseline with the ratchet (per host since decision 1397), and compare two hosts' corpus results of one font metrics mode (decisions 0002, 0006, 1316, 1366, 1368, 1397, 1403, 1404, 1408). | Reads GitHub; never runs the oracle. |
| [tools/oracle/](../../tools/oracle/) | `run`, `oracle_common.py` (+ tests; works on Windows since decision 1397), `README.md` | Runs `plantuml` (1.2026.1 or later) as a separate process the way the publisher configures it and stores `<case>/official/` output and `oracle.json`. | The only place the oracle is invoked; used by spec sessions and for the stored corpus output. Include rules follow the publisher's `ImageSourceRenderer` (HL7). |
| [tools/review/](../../tools/review/) | `build.py`, `make_sample.py`, `viewer.html` (+ tests) | The static side-by-side review viewer and the review sample lists in `testdata/corpus/baseline/review/` (decisions 1366, 1375). | Owner review tooling. |
| [tools/stdlib/](../../tools/stdlib/) | `gen_openiconic.py`, `gen_archimate_sprites.py`, `gen_archimate_puml.py`, `gen_material.py`, `gen_fontmetrics.py`, `stdlib_common.py` (+ tests), `lock/*.lock.json` | Rerunnable generators for every bundled third-party resource, from pinned upstream checkouts or release archives, with a lock file per upstream (decisions 1300, 1311, 1315, 1324, 1349, 1355, 1395, 1396, 1402, 1405). | `--check` mode is read-only and must reproduce the committed resources byte for byte. See [licences.md](licences.md). |

Test data: [testdata/README.md](../../testdata/README.md) (three suites: features, publisher, corpus).
