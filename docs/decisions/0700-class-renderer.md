# 0700 Class renderer: pipeline, numbering and dispatch

Date: 2026-12-02. Work package: WP-3.8. Builds on [decision 0600](0600-class-parser-and-model.md) (parser and
model), [decision 0601](0601-class-dispatch.md) (dispatch), [decision 0500](0500-layered-layout-engine.md) (layout
engine) and [decision 0013](0013-furniture-and-common-commands.md) (furniture). The evidence is the stored official
output of the class and layout probes and the corpus. The oracle was not run.

## Pipeline

`ClassRenderer.render(ClassDiagram, PreprocessResult, Limits, TextMeasurer)` runs these steps:

1. Replay the diagram's directives. Skinparam lines go to `SkinparamReader`, other lines to `CommonCommandParser`
   (title, legend, caption and so on), and `<style>` lines to `ClassStyleBlocks`. These feed one `StyleResolver`,
   which `ClassLook` wraps for the class lookups.
2. `ClassScene` applies hide, show and remove, numbers every object (see below), and measures each box:
   - `EntityBox` for classes (header, compartments, tree items, visibility icons and spots);
   - `NoteBox` for notes;
   - `ClusterShape` for package titles.
3. The scene builds a `LayoutGraph`: entities, notes and packages without braces become nodes, packages that hold
   something become clusters, relations become edges, and attached notes become `NoteSpec`s. It runs
   `LayeredLayoutEngine` with the diagram's direction, `nodesep` and `ranksep`.
4. The scene draws the result in the oracle's DOM order with the oracle's markers (`class="entity"`,
   `class="cluster"`, `class="link"`, `data-qualified-name`, `data-entity-1/2`, `data-link-type`,
   `data-source-line`, `id="entNNNN"` and `lnkN`). `LinkDrawing` draws edges, heads, end labels and labels.
5. `FurnitureComposer` adds title, legend and the like with the `GRAPH` metrics. The background rect is added and
   `SvgWriter` writes the document.

Any runtime failure is caught and becomes one error issue ("internal error while drawing the class diagram"). The
renderer never throws to the caller.

## Numbering

The oracle draws from one counter in creation order, and ids and DOM order follow it. The scene reproduces this:

- An entity, a package and a relation each take one number.
- An unnamed note takes two numbers and an aliased note takes one. Attaching a note to a target takes one more.
- A link written up or left takes two numbers. Its id is the second, and `data-entity-1/2` are swapped (the
  oracle stores it reversed).
- An association class `(A, B) .. C` takes five numbers: one unused, the point, then three links. The links are
  `A` to point, point to `B`, and point to `C`. The original `A -- B` link is replaced by the first two, drawn
  through a 4×4 point node.
- A note on a member (`note right of A::field`) takes no number. It is laid out as a note beside its class, and
  drawn after all nodes, outside any group, pointing at the member row.

Qualified names join package segments with `.`. Any character outside `[A-Za-z0-9 _.-]` becomes `.`. A note's name is
qualified by the package block it is written in, not by its target's package.

DOM order:

1. Clusters, in number order.
2. Nodes: top-level ones first, then package by package in declaration order, each by number.
3. Loose member notes.
4. Links.

## Dispatch

`UmlRenderer` keeps the hook of decision 0601 and changes it as little as possible. `classBlock` now calls
`ClassRenderer` and adds its image in place of the "not yet supported" error. A new `classOverride` runs when the
activity parser reports a syntax error: if the class parser takes the block, the class image wins. Some corpus class
files start with lines the activity parser reads as broken activity syntax.

## Geometry

Box, compartment, note, cluster-tab and arrow-head sizes are measured from the stored official SVGs of the probes and
the corpus, never taken from the reference tool. `EntityBox` lays its text with `TextBlockLayout`. Where the SVG
shows a fixed offset, the code names it as a constant, and the scratch evidence is the probe it came from.
[Decision 0701](0701-class-burn-down.md) lists the rules found during the burn-down.

## Conformance

`ClassSuite` and `ClassSuiteTest` (conformance module) cover the 24 class probes, the 16 layout probes and the 371
corpus class files. The probes have floors per family and `ours/` snapshots. The corpus check has floors and runs
behind `UML_CORPUS_DIR`. The graph T2 tier uses `GraphInvariants` and counts only violations the official output does
not also have. The rank slack is 6 px ([decision 0003](0003-comparator-tolerances.md), revision of 2026-12-02).

Results at the end of WP-3.8:

| Suite | Files | T0 | T1 | T2 |
|---|---:|---:|---:|---:|
| Corpus class | 371 | 371 | 327 | 292 |
| Class probes | 24 | 23 | 14 | 22 |
| Layout probes | 16 | 16 | 15 | 14 |

The corpus baseline (`testdata/corpus/baseline/scorecard.json`) is not rewritten here. The orchestrator merges the
per-family baselines.
