# 1210 Hostile-input limits for the graph families

Date: 2026-12-02. Follows decision 1200 (fuzzing and hostile input) and 1201 (corpus timing). No oracle was run.

## Problem

Decision 1200 hardened the families that were drawn at the time. The class, description and object drawers landed
afterwards, and `HostileResourceTest.deepNestingIsContained` case "class 20k nested packages" (`package p {` repeated
20,000 times) then rendered for 675 s and produced a 413M-character SVG. Cause: every cluster carries its qualified name
(`p.p.p...`) and its ids, so the drawing grows with the square of the depth (800 levels already give 1.1M characters,
2,000 dotted-name levels 5M), and the layout and draw phases walk the cluster chain for each cluster.

## Decisions

1. **`Limits.maxNestingDepth()` (default 100).** Real diagrams nest a handful of levels. The class, object,
   description, state and legacy-activity parsers refuse a deeper diagram with the error issue "The diagram is nested
   too deeply (more than N levels)" before anything is laid out. The check is in each parser's `count()` (called for
   every element and for every frame a `{` or `together {` opens) and, for dotted names that create implicit packages
   (`a.b.c.d`, class, object, state), on the number of separator parts plus the open frames. Depth is therefore bounded
   at parse time and the scene, layout and draw phases never see a deep tree; their quadratic walks over the cluster
   chain are bounded by 100.
2. **`Limits.maxOutputChars()` (default 32M characters).** The class and description renderers (the object renderer
   goes through the class one) refuse a drawing whose SVG text is longer: "the drawing is too large (more than N
   characters)". The depth cap and the element cap (20,000) already keep this far away; it is the backstop for
   combinations we did not think of. Both limits have `with...` setters on `Limits`.
3. **Layout engine, last defence for direct users.** `LayoutGraph.Builder` now places a cluster nested deeper than 1,000
   levels (or in a cycle) at the top level and reports it in `issues()`. The parent-walk of the cycle check was
   quadratic in the depth (20,000 chained clusters); it is now bounded by that depth. The engine already honours its
   deadline in ranking, ordering and positioning; scene building and drawing are linear in the element count after the
   caps, so they take no deadline of their own.
4. **State drawing.** State diagrams are parsed but not drawn yet (`UmlRenderer.graphBlock`); the parser limits above
   protect them now, and the size backstop of decision 2 belongs in the state renderer when it lands.
5. **Name pattern.** The name patterns of the class, object and state parsers (`(?:[\p{L}...]++|\.(?=...)|...)+`) were
   still recursive per `.` or `-` separator, so a 5,000-segment dotted name ended as "Internal error while reading the
   diagram" (the gap noted in 1200). The outer repetition is now possessive (`++`), which Java runs iteratively. The
   conformance tiers are unchanged by it.

## Tests

- `HostileResourceTest.deepNestingIsRefusedInTheGraphFamilies`: 20k nested packages, namespaces, rectangles, nodes,
  `together`, states, each must end with the nesting error; 50 and 90 levels still draw; a 5,000-part dotted name is
  refused.
- `HostileResourceTest.bigGraphDiagramsAreContained`: per family many nodes, many edges, a star, a complete graph, many
  members, many packages, long labels and long names (class, object, description, state).
- `HostileResourceTest.anOutputOverTheLimitIsRefused` for the size limit.
- `LayoutPropertiesTest.clusterNestingBeyondTheCapIsFlattenedAndLaidOutInTime`: 20,000 chained clusters in the engine.
- `RenderFuzzTest` with `-Dfuzz.iterations=5000` (seeds 1, 2, 3) and `30000` (seeds 11, 12): no failure.
- `CorpusTimingTest -Dtiming.corpus=true`: see the figures below.

## Corpus timing (rerun)

Run of 2026-12-02 (macOS, JDK 21, `-Dtiming.corpus=true`), now 1,629 files drawn without error (class, description and
object included):

| | total | p50 | p95 | max |
|-|-|-|-|-|
| ours, first pass (includes JIT warm-up) | 1.8 s | 0.4 ms | 1.8 ms | 499 ms |
| ours, second pass | 0.6 s | 0.2 ms | 0.8 ms | 5.9 ms |
| oracle, same files | 1,612.8 s | mean 990 ms | | |

The first-pass maximum is an activity diagram paying for class loading; the slowest graph-family file is 30 ms. No file
is near the 30 s layout budget.

## Known, not changed here

`DescriptionSuiteTest.featureProbesStayAboveTheirFloors` fails on `dev` itself (`ours/` snapshots of CMP-18 and CMP-19
carry `text-decoration="underline"` that the current drawer no longer writes); confirmed on a clean checkout of `dev`,
independent of this change. The snapshots were not approved here.
