# 1412 Reserve built-in connector outlines and state the byte-identity contract

Date 2026-12-05. Follows [decision 1405](1405-font-metrics-review-fixes-2.md). The final whole-range review (Sol:
reject pending fixes) raised two findings on the opt-in built-in font metrics of
[decisions 1395](1395-font-metrics-design.md) and [1396](1396-font-metrics-implementation.md). This record covers
both. The [specification](../spec/font-metrics.md) stays at contract revision 3: its section 7 (implementation notes)
records the change, and the contract is unchanged.

## Findings and fixes

1. **Built-in ASCII connector outlines could be clipped (important).** Decisions 1402 and 1405 reserved the width of a
   connector name only when the built-in mode drew it as a text run (a name that is not printable ASCII). A printable
   ASCII name is drawn as a bundled outline centred on the connector, and its connector reserved only the radius 10. A
   connector named `Continue here` (outline 97.7 wide at plain 14) as the widest element of its column drew a path
   that reached x = -22.863 in a viewBox starting at 0.
   - **Measurement.** `BuiltInTextMeasurer.outlineWidth(text, bold, size)` returns the width of the glyph box that
     `outline` centres on its point. It shares one private `glyphBox` helper with `outline`, so the two cannot drift
     apart. The glyph box is the union of each glyph's stored bounds on the unkerned pen, and the stored bounds cover
     all of a glyph's points, on and off the curve. Every coordinate of the path therefore lies within half that width
     either side of the centre, up to the three-decimal rounding. The brief asked for the advance sum. The glyph box
     was chosen instead because it is the measurement the outline is placed by: the advance sum includes side bearings
     and is not centred where the ink is, so it neither bounds the ink nor matches the centring.
   - **One width for both drawings.** `TextDrawing.centredGlyphTextWidth` became `centredGlyphWidth`. With the
     built-in measurer it returns the glyph-box width for an outlined name and the run width for a text run, so the
     width always matches what `centredGlyph` draws. It returns 0 for a name of spaces only and for every other
     measurer.
   - **Layout.** `ActivityLayout.connectorHalf` is the only caller. It already feeds the connector's own size, its
     column width, its notes' placement, the canvas bounds and the swimlane widening of decision 1405, so an outlined
     name now gets all of these too, and stays centred on the connector. The comments of the swimlane widening say
     "name" instead of "text run".
   - **JDK mode.** With any other measurer the width is 0 and `connectorHalf` stays 10, so JDK output is unchanged:
     every feature-case `ours/` snapshot and the corpus scorecards are byte-identical. The JDK outline of a long name
     can still extend past its connector, as it did before. That is the existing JDK behaviour, and this decision does
     not change it.
   - **Tests.** `BuiltInFontMetricsTest.activityConnectorOutlinesStayInsideTheCanvas` renders 11 diagrams in built-in
     mode. They cover a single connector, one after `start`, one with a left and one with a right note, a 64-character
     `W` name (the longest outline), `WMWMWMWM`, a connector in an `if` branch, three swimlane layouts (including the
     `switch` case in another lane of decision 1405) and a wide Chinese text-run name in a lane. For each, it checks
     that every path coordinate (M, L, Q, C and arc end points) and every text run lies in [0, viewBox width]. It also
     checks that the label is centred on the connector and wider than it, that a note does not overlap the label, and
     that no lane border crosses it. With the previous `connectorHalf` restored, the test fails on its first diagram.
     `CentredGlyphTest.builtInWidthCoversTheTextRunOrTheOutline` replaces the old width test. For seven names in both
     weights it checks that the drawn path's leftmost and rightmost coordinates are the centre minus and plus half the
     reported width, to within the rounding.
   - **Digests.** No pinned built-in digest changed. The one sample with an outline wider than the connector is
     `activity.puml`: `(Long)`, 31.5 wide. It sits in a column and lane already widened by the action `:done;`, so its
     bytes are the same. The built-in output of the 22 corpus sources with connector-like lines (10 images) was
     compared before and after the change, and none differ.
   - **Other call sites.** `TextDrawing.centredGlyph` has two callers. The second is the class spot letter in
     `graph/clazz/EntityBox`. A spot letter is one code point centred in the spot circle (radius 11), which sits at
     least 4 inside the entity box, and it reserves nothing more in either mode. A scan of every scalar at bold 17 in
     built-in mode found 153 wider than the circle (22). Ten of them are wider than 30, so they can cross the box's left
     border. One, U+E000 (47.35, a private-use glyph), starts at x = -2.674 in a class at the canvas edge. This brief
     does not own `graph/`, so that case is listed here and in the specification as a known limit and is not fixed.
     The fix would reserve the excess half-width on each side of the spot slot in the head's minimum width and offsets.
     Nothing else draws a bundled outline or a centred fallback run.
2. **The user quick start promised byte identity on any machine (important, docs).** Decision 1405 guarantees
   host-independent font measurement only. The `RenderRequest.builtInFontMetrics` Javadoc and spec revision 3 already
   say so. `docs/user/README.md` said that the same request "gives byte-identical SVG on any machine", and
   `docs/user/cross-platform-and-fonts.md` promised identical output "everywhere" and "under any default locale".
   - Both pages now state the API contract. Font measurement in opt-in mode is host-independent. Byte identity of the
     whole SVG is verified for the tested configurations, not promised. Those configurations are separately launched
     JVMs of one JDK with other locales and time zones, a `java.base`-only JVM and concurrent requests, each with a
     fixed clock and the same include inputs and limits.
   - The pages also say what is not guaranteed: the JDK's Unicode tables (`%upper`, `%lower` and the parsers'
     character classes), the seven unaudited `Math.sin`, `cos`, `tan` and `atan2` calls, and the wall-clock layout
     budget.
   - The page heading, its first sentence and the "Which mode to use" row now say "host-independent measurement"
     instead of identical output everywhere. Only the byte-identity sentences changed.

## Verification

- Focused: `./mvnw -o verify -pl org.hl7.fhir.uml.core -Dtest='CentredGlyphTest,BuiltInFontMetricsTest,BuiltInTextMeasurerTest'`
  passed: 27 tests, including the pinned digests and the forked-JVM checks.
- `./mvnw -o verify`: BUILD SUCCESS. Core ran 1,136 tests (17 skipped), the CLI 7 and conformance 134 (12 skipped).
  The working tree shows no changed `ours/` snapshot.
- `UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw -o verify`, then `python3 tools/corpus/merge_scorecards.py`
  (without `--approve`): BUILD SUCCESS. Core ran 1,136 tests (1 skipped), the CLI 7 and conformance 134 (1 skipped).
  The merge exited 0, and the union equals the committed baseline: T0 1,699, T1 1,696, T2 1,658 and T3 1,014 of
  1,699, with no family-row change.
