# 0013 Furniture, common commands, scale and canvas rounding

Date: 2026-12-02. Work package: WP-1.6. Packages: `org.hl7.fhir.uml.model`,
`org.hl7.fhir.uml.furniture`, plus `draw.DisplayTransform` and an `exactWidth`/`exactHeight` pair on
`draw.DisplayList`.

## Decisions

- **Parser.** `model.CommonCommandParser.accept(line, text)` is fed every expanded line after the
  skinparam reader declined it (same contract as `SkinparamReader`, decision 0012). It consumes
  `title`, `header`, `footer`, `caption` (one-line, or block with `end title` / `endtitle`), `legend
  [top|bottom] [left|right|center]` blocks, `scale` and `hide`/`show`. Block bodies are consumed whole
  (a block line that looks like a command stays text). Later statements replace earlier ones;
  `hide`/`show` are kept as an ordered list (`isHidden`: last statement wins). Bad `scale` lines and
  unterminated blocks give warnings (`CommandWarning(line, message)`), never exceptions.
- **Settings.** `model.CommonSettings.from(StyleResolver)` reads `svgDimensionStyle`, `topurl` and
  `backgroundColor` (gradient flattened to its first colour, `transparent` becomes `Paint.NONE`).
- **Composition.** `furniture.FurnitureComposer.compose(type, Body, commands, settings, style,
  measurer, FurnitureMetrics)` returns the final `DisplayList` (plus whether the root is fixed size).
  `Body` carries the family's drawn elements, its whole-pixel canvas and its unrounded natural size.
  Output order is the oracle's: header, title, (top legend,) body, legend, caption, footer. Text goes
  through the existing Creole parser and `TextBlockLayout`; `furniture.TextDrawing` turns a
  `TextLayout` into display-list elements (this is the "draw translates by block origin" step of 0012;
  it lives in `furniture` because `draw` must not depend on `text`). `skinparam topurl` is applied last
  (`furniture.TopUrl`) so the writer's link allow-list sees the final target.
- **Two metric presets** (`FurnitureMetrics.SEQUENCE`, `GRAPH`) because the oracle frames them
  differently; a family picks one. Families are not asked to share a body convention beyond `Body`.
- **Scale is baked into the numbers**, as in the oracle: `DisplayTransform.scale` multiplies
  coordinates, radii, stroke widths, dash lengths, font sizes and text lengths (corpus: stroke 1.5
  becomes 1.037 under `scale 500 width`; no `transform` attribute). `translate` is the companion.

## Measured model (what the numbers are)

All lengths px; sources are `DEF-08` a/b/c and `DEF-19` h (stored official output) unless a corpus
file is named. "Frame" is the width the furniture is centred over.

- **Frame width** = max(body canvas width - trim, title + 30, caption + 30, legend rect + 4 + 30,
  header + 2 x inset, footer + 2 x inset); trim is 1 (sequence) or 7 (graph).
- **Canvas width** = max(floor(frame + 2) for sequence, floor(frame + 7) for graph, ceil(shift + body
  width)). Fits 111 (DEF-19 h), 126, 114 (DEF-08 a, b) and 63 (DEF-08 c).
- **Body shift x** = max(0, (frame - body frame) / 2) (sequence a: 23.291 vs official 23.295).
- **Header**: text top = inset (sequence 5, graph 0), default right edge = frame - inset; `left`
  puts it at inset. Footer default centred, same left/right rules.
- **Title**: text top = header bottom + 11 with a header, else 10 + inset (15 in a sequence diagram,
  extrapolated for graph). Centred over the frame, block width = widest line.
- **Body shift y** = title (or header) text bottom + 6 + (5 - inset). Reproduces head top 47.488
  (title only), 60.266 (header + title) and the class box at 62.266.
- **Legend**: rect = text + 10 by lines x line height + 10, radius 7.5, fill `#DDD`, stroke `#000`
  width 1 (skinparams `legendBackgroundColor`, `legendBorderColor`, `legendBorderThickness` honoured);
  top = body canvas bottom + gap (6.287 sequence, 6 graph); text at +5, +5.
- **Caption**: text top = previous bottom + 14, centred. **Footer**: text top = caption bottom + 2, or
  legend bottom + 13 (an earlier note in the spec said 12.66; the correct baseline subtraction is
  13).
- **Canvas height** = max(floor(last text bottom + 7), ceil(shift y + body height)) when something sits
  below the body; fits 281, 262 (DEF-08 a, b) and 210 (c).
- **Scale** (corpus `scale` files): `scale N width` gives factor N / natural width, where natural is
  the unrounded width and the canvas is `floor(natural) + 1`; the `width` attribute is the exact
  product (500.4), `style` and `viewBox` hold the whole-pixel floor (500). `scale F` multiplies.
  `scale max N width` never enlarges (a 761 wide diagram stays 761 under `scale max 800 width`). With
  both `scale 320 width` and `scale 320 height` the last wins (corpus gh-dicom-2). The writer therefore
  gets `DisplayList.exactWidth/exactHeight`.
- **svgDimensionStyle false**: root carries only `viewBox`; with the default white background no
  `style` at all (corpus: euridice-org files). With an explicit non-default background the composer
  keeps the background so the writer emits `style="background:..;"`: an assumption (no corpus
  example), as in decision 0004.
- **topurl**: relative targets get the prefix (`StructureDefinition-` + `LMHeaderOrder.html`, corpus
  HL7-cz). Targets with a scheme, `#`, `/` or `?` start are untouched (assumption).
- **Background**: `transparent` writes no `background` in `style` (corpus pharm-medo); a non-default
  colour is written by the writer. The oracle writes `#DDDDDD`; `Paint` normalises to `#DDD`
  (same colour, comparator must normalise).

## Known gaps and assumptions (to be settled by a spec session)

- `legend left/right` is ignored for sequence (DEF-08 b: the box stays centred, contradicting the
  spec sentence "moves it to x=20.456"; that value is the centred x) but honoured for graph diagrams
  in the corpus (left at 12 or 22, right edge at canvas - 19). The graph preset uses 12 and
  frame - 12; the 22 case (`orderBodyDiagram`) is unexplained.
- `legend top` placement is a guess (rect at the body start, body pushed down by rect + 10); the
  corpus shows other offsets with a title present.
- Caption or legend as the last bottom item: the +7 canvas trail is assumed from the footer case.
- Header-only, caption-only and legend-only vertical gaps are extrapolated from the combined cases.
- `scale W*H` form: the corpus case `scale 300*500` (nhi-change-sequence, after `scale max 200
  width`) gives factor 0.9507, which no obvious reading explains; implemented as min of the two ratios.
- The unrounded body size (`Body.naturalWidth/Height`) must come from the family engine; `Body.of`
  assumes half a pixel of rounding slack, which can move a `scale N width` result by up to 0.1 %.
- `skinparam dpi` (COM-09), `mainframe` (COM-11), `%page%`, `%date%` (COM-12) and
  `left to right direction` (COM-10) are not handled here.
- The text measurer used in tests derives single-character widths from the official positions, so x
  checks for those characters are circular; canvas sizes, y positions and the legend box are not.

## Tests

`OracleFurnitureTest` (DEF-08 a, b, c and DEF-19 h against stored official, tolerance 0.5 px and
exact canvas; one corpus scale case), `CommonCasesTest` over `testdata/features/common/COM-01..08`
(hand-computed expectations, simple measurer), `CommonCommandParserTest` (forms, blocks, hide/show,
transform).
