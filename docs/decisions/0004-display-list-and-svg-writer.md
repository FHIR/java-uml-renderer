# 0004 Display list and SVG writer

Date: 2026-12-02. Work package: WP-1.5. Packages: `org.hl7.fhir.uml.draw`, `org.hl7.fhir.uml.svg`.

## Decisions

- **Display list is plain immutable data.** Sealed `Element` with `Rect`, `Line`, `Polygon`,
  `Ellipse`, `PathShape`, `TextRun`, `Group` (structural markers, tooltip) and `Anchor` (link). Records and
  copied lists; no behaviour beyond small factories (`ArrowHeads`, `Rect.rounded`). Java 17 means no pattern
  `switch`; the writer uses an `instanceof` chain.
- **Hostile values cannot be represented.** Colours are `Paint` (only `none`, `#rgb`, `#rrggbb`,
  normalised to upper-case short form), outlines are `Stroke` (numbers only; the `style` attribute is
  built by the writer), paths are `PathData` (command letters and numbers). Strings that remain (text,
  tooltips, marker values, hrefs) are escaped; diagram type, `target`, id prefix and font family are cut
  down to a safe alphabet.
- **Escaping.** `&`, `<`, `>` always; `"` and `'` in attributes; tab, LF in attributes and CR everywhere
  as character references. Characters XML 1.0 forbids (and lone surrogates) become U+FFFD, so a document
  is always well formed.
- **Link allow-list (SEC-03).** `http`, `https`, `mailto` (scheme match is case-insensitive), relative
  references and fragments. Refused: any other scheme, control characters anywhere (browsers delete tabs
  and newlines inside a scheme), backslashes, protocol-relative `//host`, length over 4096. A refused link
  keeps its content and loses the `a`; the writer returns a warning per refusal in `SvgDocument.warnings()`.
  The caller turns warnings into `Issue`s.
- **Anchor attributes follow the reference output**: `target`, `href`, `xlink:href`, `xlink:type="simple"`,
  `xlink:actuate="onRequest"`, `xlink:show="new"`, `title`, `xlink:title`. `xlink:href` is kept because
  it is observable in the oracle and harmless.
- **Byte stability (OUT-06).** One number formatter (three decimals, trailing zeros removed, no exponent,
  no `-0`, NaN and infinity written as 0, magnitude clamped to 1e7); fixed attribute order per element
  kind; list order preserved; one newline after every element and tag, none inside `text`; no
  timestamps, randomness or generated ids. Ids come from the caller (`Markers.id`).
- **Unique ids per image (OUT-02).** `SvgOptions.idPrefix` is prepended to every written `id`. Gradient
  and filter definitions (OUT-07, M3) must take their ids through the same prefix. `<defs/>` is written
  empty for now.
- **Root sizing (OUT-05).** Fixed mode (default, `svgDimensionStyle true`): `style="width:Wpx;height:Hpx;
  background:..;"`, `width`, `height`, `viewBox`. Responsive mode (`svgDimensionStyle false`): only
  `viewBox` (measured on corpus output). *Assumption*: with a background colour in responsive mode the
  writer still writes `style="background:..;"`; not observed in the corpus. The writer does not round the
  canvas to integers; the caller does (WP-1.6), as the oracle writes whole pixels. Non-positive or
  non-finite sizes are written as 1 with a warning.
- **Not written, on purpose**: XML declaration, DOCTYPE, comments, the `<?plantuml ...?>` instruction
  (OUT-01: no embedded metadata), `foreignObject`, scripts, event attributes, `image`, `use`, `style`
  elements.
- **`textLength`** is written when the caller provides a measured width, and omitted for single-character
  runs, as the oracle does (`docs/spec/defaults.md` section 2).
- **Expected files are hand-written.** Cases OUT-01..06, SEC-03, SEC-04 live under
  `testdata/features/output/<ID>-<slug>/` with `case.puml`, `case.md` and `expected/`. There is no
  `official/` (no oracle available to this session), so the conformance suite ignores them; the unit test
  `OutputCasesTest` builds each display list in code and compares byte for byte. When the pipeline exists
  and the oracle has been run for these sources, `official/` can be added beside `expected/`.

## Integration seams

- **Colours and fonts** (`style`): the style package resolves to its own colour type; the layout code
  converts with `Paint.orElse(text, fallback)`. Gradients and shadows are not in the model yet (OUT-07).
- **Text** (`text`): `TextMeasure` is a one-method interface in `draw`; adapt the text package's
  `TextMeasurer` where `TextRun.measured` is called. Rich text becomes one `TextRun` per style run.
- **Issues** (`source`): `SvgDocument.warnings()` carries plain strings; map them to `Issue` (severity
  warning) in the API layer (WP-1.11).
- **Furniture, scale, `topurl`** (WP-1.6): produce `Group`s with `class` `title`, `legend`, `caption`,
  `header`, `footer` and set `DisplayList` width, height and background; `topurl` is applied to
  `Anchor.href` before writing, so the allow-list sees the final target.
- **Markers per family** (OUT-08): layout/drawing code fills `Markers` (`class`, `data-qualified-name`,
  `data-entity-uid`, `data-entity-1/2`, `data-link-type`) following `docs/spec/oracle-svg-structure.md`.
