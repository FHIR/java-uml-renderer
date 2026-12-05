# Built-in font metrics (WP-7.4)

Contract revision 3, 2026-12-05; section 7 records the implementation (decisions 1396, 1402, 1405 and 1412). [D7](../plan.md#12-open-decisions) and
[decision 1395](../decisions/1395-font-metrics-design.md) define an opt-in measurement mode for byte-identical SVG
generation across hosts. The mode guarantees host-independent font measurement. Byte identity of the whole SVG is
verified for the tested configurations only; section 7 lists them and the known limits (decision 1405).
The existing JDK mode remains the default for oracle conformance. This specification covers
SVG generation. Viewers still resolve the SVG's font names and shape and rasterise ordinary text on their own systems.

## 1. Request API and rendering

```java
RenderResult result = UmlRenderer.builder().build().render(
    RenderRequest.of(source).builtInFontMetrics(true));
```

`RenderRequest.builtInFontMetrics(boolean)` returns an immutable copy and the overload without arguments returns
the current flag. New requests start with `false`. The other request copy methods preserve the flag, and this setter
preserves their values. A request with `false` uses the renderer's configured `TextMeasurer`. A request with `true`
selects the built-in measurer for all blocks, including blocks reached through includes. A caller can
reuse the same renderer for simultaneous requests with different settings. The built-in choice takes precedence over
a custom builder measurer for that request only.

Select one measurer inside `UmlRenderer.render`'s error boundary and pass it through the existing render dispatch
to activity, sequence, class and object, description, state, old activity, tree, data, furniture and banner paths.
Direct family entry points that construct a JDK measurer keep their current default. The built-in implementation
uses read-only classpath resources and implements `TextMeasurer`. If a required resource is absent, invalid or
incompatible, report an internal render error through the existing boundary. Initialise the default JDK measurer
only on the JDK path, including when building a renderer before issuing its first built-in request. Source
directives do not select this mode. The CLI's `--built-in-font-metrics` sets the request option for every file it
renders (decision 1423).

The selected tables affect advance, baseline and layout. Use the existing SVG family, size, weight, italic, links,
decoration, text escaping and run segmentation. In particular, the measurement alias does not become a new SVG
font name and no font or web font reference is embedded.

## 2. Face selection

The source data is DejaVu Fonts 2.37 and Liberation Fonts 2.1.5. Select by the existing `FontSpec` bold and
italic booleans independently, including bold italic. Use the static regular, bold, oblique and bold-oblique
DejaVu files, and the static regular, bold, italic and bold-italic Liberation files.

| Measurement family | Recognised names | Source face |
|---|---|---|
| Default sans | `sans-serif`, `sansserif`, `sans`, `DejaVu Sans` | DejaVu Sans |
| Generic monospace | `monospace`, `monospaced`, `mono`, `Courier`, `Menlo`, `DejaVu Sans Mono` | DejaVu Sans Mono |
| Arial-like sans | `Arial`, `Helvetica`, `Helvetica Neue`, `Liberation Sans` | Liberation Sans |
| Generic serif | `serif`, `Times`, `Times New Roman`, `Liberation Serif` | Liberation Serif |
| Courier New | `Courier New`, `Liberation Mono` | Liberation Mono |

A value longer than 1,024 UTF-16 code units uses default sans and is not read. Otherwise trim ASCII whitespace and
match names without ASCII case distinctions. To scan a list, split it at commas and take the tokens in order: trim
each token, remove one matching single or double quote pair that encloses the whole token, trim again, and take the
first recognised token. A value without commas is one token. When one matching quote pair encloses the entire value (a
quoted list such as `'Arial, serif, Unknown'`), scan the list inside it first, so that list is Arial. When that finds
nothing, or no pair encloses the value, scan the whole value, so `"Foo", "Arial"` is Arial. Empty names,
unrecognised lists, and other names use default sans. This is a measurement mapping for the listed names. The
implementation does not need a general CSS family parser.

## 3. Advance width and vertical metrics

Decode Java strings in code-point order. Look up Unicode scalar values in the selected face's Unicode cmap and use
the corresponding unsigned `hmtx` advance in that face's `head.unitsPerEm`. For glyph indices beyond the long-metric
records use the final long-metric advance, as specified by OpenType. A cmap glyph ID of zero means absent. Retain
covered zero-advance entries. The run width is additive, with no contextual shaping, kerning, ligatures, bidi
reordering, hinting or normalisation. Positive finite font sizes use `FontSpec`'s existing clamp. Empty runs have
width zero.

Apply these rules in order before the ordinary width lookup.

1. `TextMeasurer.TAB` (U+E000) and a raw U+0009 each advance eight times the selected face's U+0020. This is
   a fixed advance. Existing rich text splitting still controls where a tab is drawn or omitted.
2. U+00AD, U+034F, U+180E, U+200B–U+200F, U+202A–U+202E, U+2060–U+2069, U+20E3, U+FE00–U+FE0F,
   U+FEFF and U+E0100–U+E01EF have zero advance. U+0000–U+001F and U+007F–U+009F also have zero advance
   after the tab rule. These rules affect the measurement only.
3. U+2002 and U+2003 advance 1/2 and 1 em respectively, U+2009 advances 1/5 em, and U+3000 advances 1 em.
   Apply these values inside mixed runs as well. Other spaces, including U+00A0, look up their own advances.
4. A covered scalar uses its table entry. An uncovered scalar in U+0300–U+036F, U+1AB0–U+1AFF,
   U+1DC0–U+1DFF, U+20D0–U+20FF or U+FE20–U+FE2F has zero advance. This fixed rule covers the standard
   combining mark blocks without a host Unicode category query. Other uncovered scalars and lone UTF-16
   surrogates advance 1 em each. A valid surrogate pair counts once. No other family or host font is consulted.

The tables give broad Latin, Greek and Cyrillic coverage and face-dependent coverage for punctuation, symbols and
some other scripts. Unmapped ideographs and kana therefore get full-em advances. Hangul, Arabic, Indic scripts,
missing combining marks outside the listed blocks and emoji sequences can have different advances from the JDK
mode. An unsupported supplementary scalar gets the same fallback as an unsupported BMP scalar. The glyphs
and spacing a viewer displays can differ even when two SVG files are identical.

Sum all advances as a `long` in tenths of font design units. Quantities of 1/2, 1/5 and 1 em are integral on
that grid. Compute `(total / (10.0 * unitsPerEm)) * size` once per run. Ascent, descent and line height come from
the same face's `hhea`. Scale `ascent`, `-descender`, and `ascent - descender + max(0, lineGap)`,
respectively, by dividing by units per em and multiplying by size. Descent excludes line gap. Text and script
do not change these vertical metrics. Downstream SVG formatting retains the writer's existing three-decimal
rounding. Do not round individual advances, full run widths or line metrics before layout.

## 4. Glyphs drawn as paths

The production font calls are in `JdkTextMeasurer` and `draw/GlyphOutline`. The latter currently supplies class
and object stereotype spot letters through `EntityBox`, and activity connector names through `ActivityLayout`.
Both drawing paths already hold the selected measurer. Add a centred-glyph method to
`furniture/TextDrawing` that dispatches on the built-in measurer in one place and keeps the existing JDK outline
and paint behavior for the other measurers. In built-in mode, use the following rules.

- The built-in resource carries static DejaVu Sans regular and bold outlines for U+0021–U+007E. U+0020 has
  advance and no contour. Keep filled, stroke-free outlines for printable ASCII spot letters (bold 17 px)
  and connector names (plain 14 px), with the existing positions and paints.
- Place glyphs along an unkerned pen with the corresponding table advance. Centre the union of the translated
  nonempty glyph bounds on the circle centre, invert the font's y axis, scale by the requested size and feed the
  display list as one compound path. Preserve contour winding and close each contour. Emit nothing for an empty
  name or one with only spaces. Use the existing SVG number formatting.
- For a name containing any other code point or more than 64 code points, use a single ordinary centred
  `TextRun` for the entire name. The run starts at `cx - width / 2` with a baseline at
  `cy + (ascent - descent) / 2`. Use the existing text output and normal built-in width even if the glyph
  is unavailable locally. No outline request in this mode reaches AWT. This fallback can change the
  primitive observed by T1 for an unusual spot letter or connector.

Other text sizing already carries the supplied measurer, including furniture and the display-list
`draw/TextMeasure` adapter. Test-only rasterisers and font fingerprints may continue to use AWT.

## 5. Generated resources and provenance

Ship data in `org/hl7/fhir/uml/text/fontmetrics/` under core resources, in one directory per upstream so that
each file is derived from exactly one upstream and is under exactly one licence (decision 1402). Use three resources:
`set-1/advances.bin` (DejaVu, families 0 and 1), `set-1/spot-outlines.tsv` (DejaVu) and `set-2/advances.bin`
(Liberation, families 2 to 4). Directory and file names are neutral and carry no font or reserved names.

- Each `advances.bin` uses big-endian integers. Header is four ASCII bytes `UFMT`, a u16 format version (1),
  and a u16 face count (8 in `set-1`, 12 in `set-2`). Each face record contains u8 family ID (0–4 in the order
  in §2; `set-1` holds 0 and 1, `set-2` holds 2 to 4), u8 style bitmask (bold = 1, italic = 2), u16 units per
  em, s16 ascent, s16 descender, s16 line gap, and u32 row count. Each row is a u32 scalar and u16 advance. Sort
  faces by family ID then style, with four styles of each family and no gap, and rows by increasing scalar. Store
  arrays with binary lookup or an equivalent immutable representation. The loader rejects a file whose faces are
  not exactly its set's families, and a family 0 regular or bold face (the outline faces) that does not map every
  scalar U+0020–U+007E.
- `set-1/spot-outlines.tsv` starts with `# java-uml-renderer glyph outlines v1`, then rows of
  `style<TAB>scalar<TAB>xMin<TAB>yMin<TAB>xMax<TAB>yMax<TAB>path` sorted by style (0 then 1) and
  scalar. Scalars are decimal. Bounds and path coordinates are integers in half-design-unit increments
  (multiply original font coordinates by two). The path uses uppercase absolute M/L/Q/Z commands
  and decimal integers with ASCII single spaces between tokens. Keep font-space y-up coordinates in the file.
  Bounds come from the original `glyf` point box. No hint programs or original font names are included.
- Enforce a maximum of 512 KiB for the uncompressed resources combined, and 192 KiB for their compressed
  entries in the core jar, excluding notices. The measured cmap counts total about 62,000 rows before
  removing non-scalars, about 365 KiB for advances. Keep the limits bounded in the generator and reject
  invalid input lengths, counts, ordering and incomplete faces during resource loading. Reuse the same
  decoded immutable resources across requests, with no per-string cache.

Implement `tools/stdlib/gen_fontmetrics.py` using Python 3 standard library and the shared stdlib hashing and
canonical lock formatting. Accept explicit paths to the two verified upstream release archives, using
`--dejavu-archive` and `--liberation-archive`. Run offline in both modes. Read named tar entries in memory,
verify archive and licence SHA-256 values before extraction, and read only the required font tables from the
allowlisted static TTF members. Read OpenType `cmap` formats 4 and 12 from the first available Unicode subtable
among (platform, encoding) pairs (3,10), (0,4), (3,1) and (0,3), in that order. The TTF glyph 0 and any surrogate mapping
are excluded. For the outlines read `loca` and simple `glyf` contours, including repeated flags and implied
on-curve midpoints. The 94 glyphs of each pinned face were checked to be simple glyphs. Reject unsupported
formats, point sequences or mismatched pins. The table formats are described in Microsoft's
[OpenType specification](https://learn.microsoft.com/en-us/typography/opentype/spec/).

Use `lock/fontmetrics-dejavu.lock.json` and `lock/fontmetrics-liberation.lock.json` with upstream URL, tag,
commit, release archive URL and hash, licence path and hash, each used TTF member and hash, generated row counts
and the hashes of that upstream's own resources (`set-1/` and `set-2/` respectively). Write only the three resources
and two lock files, and remove the retired single-file layout, which `--check` reports. `--check` recomputes their bytes and compares
them with disk without writes or downloads. Use LF, fixed ordering, UTF-8 and no timestamps. Add the full
upstream notices as specified by [decision 1395](../decisions/1395-font-metrics-design.md) in that same change.

## 6. Verification and conformance

- Check exact advances for each style and family, quoted names and lists, unknown names, empty text, tabs,
  combining and zero-width cases, CJK, emoji, lone surrogates, fractional and clamped sizes, and the separate
  ascent/descent/line-height formulas. Check resource validity, generator repeatability and jar size, spot and
  connector paints and centring, fallback text, builder-measurer precedence and simultaneous mixed-mode requests.
- Check SVGs from the normal library API using repository-owned sources and includes. Cover every family the
  dispatcher emits, including mixed blocks and multiple pages, linked and wrapped labels, a table, a sprite,
  custom font names, non-Latin text, geometry near formatting boundaries, an include and `%date()`. Pin
  source name, source and include bytes, resolver identities, fixed UTC instant, limits, renderer revision and
  generated resource hashes. Use generous time/work budgets for byte comparisons. Environment-induced
  timeout or resource exhaustion can affect whether an SVG is produced.
- Compare ordered image filenames and SHA-256 of `RenderedImage.bytes()` over raw UTF-8 bytes, including
  line endings, across independent macOS arm64, Linux and Windows JDK 17 processes with differing font sets.
  Record OS, architecture, JDK and input identities. Also compare in separately launched processes with a
  differing locale and timezone, including a locale with non-ASCII decimal digits. Include a forked
  `--limit-modules java.base` smoke test for representative built-in renders, including the two outline sites,
  to catch accidental `java.desktop` dependencies. Resolve reproducible ordering, locale or geometry drift
  before closing the gate. In particular, audit `Math` transcendental/hypot calls in geometry and sprite
  transforms for platform variation and `LegacyActivity`'s default-locale ID formatting.
- Add a conformance test hook with `-Dconformance.builtInFontMetrics=true` plus `UML_CORPUS_DIR`.
  Run the existing corpus discovery, comparison and T3 measurement with the same stored oracle, applying
  the request option wherever the suite uses `UmlRenderer`. Generalise direct family helpers to take
  `TextMeasurer` and select the same `text.BuiltInTextMeasurer` for paths such as Sequence and Data.
  Score the same cases with the same tolerances and capture T0–T3, T3 host identity and per-image scores/errors. Verify mode
  coverage for every scored family and no missing or multiply owned oracle case. Keep output under
  `target/conformance/built-in-font-metrics/` so the default scorecard merger never sees it. Use this
  run to measure differences and retain corpus T3 coverage checks. Evaluate default-mode floors, snapshots
  and the committed ratchet with JDK measurements. The WP-7.4 release gate is the byte comparison above.

## 7. Implementation record (decision 1396)

Implemented as specified in [decision 1396](../decisions/1396-font-metrics-implementation.md), with these
clarifications of the text above.

- **Measurer selection (section 1).** `UmlRenderer.render` selects the measurer inside its error boundary and runs the
  request on a per-request renderer copy that holds it, so every dispatch path below receives the selected measurer
  unchanged. The JDK default measurer is created on the first request that needs it. A resource that fails loading
  fails each built-in request with `Internal error: java.lang.IllegalStateException: ...`.
- **Family names (section 2).** After removing an enclosing quote pair, the value is trimmed of ASCII whitespace again,
  so `' Arial '` is Arial. The lowercase comparison folds only `A`–`Z`. Decision 1402 fixed lists of quoted names
  (`"Arial", "serif"` was measured with the default sans because the first and last quotes were removed as a pair
  before splitting): quotes are now removed per token. Decision 1405 restored the original meaning of a wholly quoted
  list. Decision 1402 scanned its outer tokens first, so `'Arial, serif, Unknown'` became `serif`. Now every value the
  original scan recognised keeps its family, and a test compares the two scans. The scan works on index ranges of the
  name without allocating. Because the value is at most 1,024 characters, a measurement reads a bounded number of
  characters whatever the name holds. Without that cap, 400 measurements with a one-million-character family took
  3.7 s.
- **Outline resource (section 5).** A contour whose last point is on curve ends with an explicit `L` back to its start
  before `Z`; the drawn shape is the same. The generator measures the compressed limit with zlib's default level, the
  level a jar entry uses. Python's `zlib.compress` adds a 6-byte header and checksum per file, giving 126,517 bytes.
  A core test measures raw deflate data with Java's `Deflater`, as a jar entry stores it, giving 126,499 bytes.
- **Packaging (section 5, decision 1405).** Maven's resources step never deletes old output, so a build over a
  `target/` directory made before decision 1402 still holds the retired `fontmetrics/advances.bin`, which mixed both
  licences, and `fontmetrics/spot-outlines.tsv`. The core POM excludes both paths from the jar. A core test fails on
  any file under `fontmetrics/` other than the three resources, and a CLI test checks the packaged core jar.
- **Outlines (section 4).** `furniture.TextDrawing.centredGlyph` is the only caller of `draw.GlyphOutline`. Outline
  coordinates are rounded to three decimals, as the JDK outline path does. The fallback text run uses the default
  family (no `font-family` attribute), the requested size and weight, and the built-in width as its `textLength`.
  An activity connector whose built-in name is wider than the connector's radius 10 takes half the name's width on
  each side, in its own size, its column, its lane and its notes' placement, so the label stays centred on the
  connector and inside the canvas. The width is the run's width for a name drawn as that text run (decision 1402),
  and the glyph box the outline is centred on for a name drawn as a bundled outline (decision 1412): every outline
  point lies inside it, up to the three-decimal rounding. Every other measurer keeps the radius 10.
  Swimlane sizing places a branch's elements by their measured columns, which do not always match where they are drawn
  (a `switch` case in another lane). When such a name leaves its lane, the diagram is laid out once more with that lane
  wide enough to hold it (decision 1405). A class spot letter is one code point centred in the spot circle (radius 11,
  at least 4 inside the box) and reserves nothing more in either mode. In built-in mode 153 scalars are wider than the
  circle at bold 17, 10 are wider than 30 and can cross the box's left border, and one, U+E000 (47.35), starts left of
  the viewBox in a class at the canvas edge (decision 1412: a known limit, left to the class layout's owner).
- **Platform drift (section 6).** The forked-JVM locale test reproduced one drift: legacy activity element IDs
  (`ent0001`) were formatted with the default locale and came out in Thai digits under `th_TH_TH`. They are now
  formatted with `Locale.ROOT`, which changes nothing in an ASCII-digit locale. The audit of `Math.sin`, `cos`, `tan`
  and `atan2` (7 calls, counted again in decision 1405; `Math.hypot` delegates to `StrictMath`) is left to the cross-host gate.
- **Known limits of byte identity (decisions 1402 and 1405).** The built-in tables make font measurement independent
  of the host and JDK, and that is the only guarantee. Other inputs are still the JDK's own. The preprocessor's `%upper` and `%lower` and the parsers' letter,
  digit and whitespace classes (`\p{L}`, `\p{N}`, `Character.isLetterOrDigit`, `Character.isWhitespace`) use the
  running JDK's Unicode tables. JDK 17 has Unicode 13 and JDK 21 has Unicode 15, so a character assigned or given a
  case mapping in between can render differently. For example, with a fixed clock `%upper` in a title left U+10597
  unchanged on JDK 17.0.5 and produced U+10570 on JDK 21.0.6. The reproducibility tested here is: one JDK, separately
  launched JVMs with other locales, time zones and file encodings, a `java.base`-only JVM, a fixed clock and the same
  resolver inputs and limits. Seven calls to `Math.sin`, `cos`, `tan` and `atan2`, in sprite transforms and arrow
  heads, may differ in the last bit between hosts. They are not yet audited, and the cross-host gate is open. The layout budget is wall-clock time,
  so equal limits can still end one run in a timeout and not another. Whole-SVG byte identity across hosts or JDKs is
  therefore described as verified for the tested configurations, not promised. The preprocessor's behaviour is
  unchanged.
- **Corpus report mode (section 6).** Every conformance corpus run honours `-Dconformance.builtInFontMetrics=true`:
  the suites that render through `UmlRenderer` set the request option, the sequence and data suites pass
  `BuiltInTextMeasurer.instance()` to the family renderer. Work files and scorecards go to
  `target/conformance/built-in-font-metrics/`, from the JUnit corpus tests and from every suite's standalone `main`
  alike (decision 1402: a standalone built-in run used to write `scorecard-corpus*.json` to the given output directory,
  where the default merge reads it); the corpus floors and the ratchet are not applied in that mode, and the
  measurement-independent first-error-line check runs only in the JDK-mode run.
