# 0011 Text: markup parser, rich-text model, measurement, block layout

Date: 2026-12-02. Work package: WP-1.4 (`org.hl7.fhir.uml.text`). Status: implemented.

## Decisions

1. **Measurement (D7).** `TextMeasurer` has three methods (`width`, `lineHeight`, `ascent`).
   `JdkTextMeasurer` uses `java.awt.Font` with a fractional-metrics `FontRenderContext`
   (no hinting rounding, no kerning). On the probe machine this reproduces the oracle's `textLength`
   exactly: a test (`OracleTextWidthTest`) checks every Latin-only `text` element with a `textLength`
   in all stored `testdata/features/defaults/*/official/*.svg` (over 500 runs, bold, italic,
   monospace, Arial, Courier) within the 0.5 px acceptance tolerance and passes; line heights
   (16.488 at 14 px, 15.311 at 13) and the head baseline offset (ascent 13.535 at 14 px) match
   `docs/spec/defaults.md`. Font names: `sans-serif`, `serif`, `monospace`/`monospaced` map to the JDK
   logical fonts; any other name goes to the JDK, which falls back to its default face for unknown
   names, matching the oracle ("unknown name measures like the default", spec section 2). The
   per-font cache is bounded because font names come from untrusted input.
   Non-Latin text is **not** calibrated: the oracle measures CJK, dashes and arrows as 1 em, the JDK
   measures the glyphs of whatever fallback font it picks (TXT-13, WP-5.5).
2. **Model.** `RichText` is a list of blocks: `Line` (runs plus alignment), `ListItem`, `Table`
   (rows, cells), `Rule`. `Run` = text + `TextStyle` (bold, italic, underline, strike, wave, mono,
   colour, background, size, family, link). Adjacent runs with equal style are merged. Whitespace is
   kept in runs; the oracle's "empty text element between styled runs" is a drawing concern.
3. **Syntax handled** (features TXT-02, 03, 06-10, 12, 19): inline markers `** // "" __ -- ~~`, tags
   `b i u s w color back size font` (also `<font color=.. size=.. face=..>`), links
   `[[url]]`, `[[url label]]`, `[[url{tip} label]]`, line terminators `\n \l \r` and real newlines, tables
   (header `|=`, row and cell `<#colour>`), lists `*` `**` `#`, rules (plain and titled), `<U+XXXX>` and
   `&#N;` / `&#xH;`. A marker or tag without a valid partner is literal text; nothing throws.
4. **Escape rule is evidence-limited.** DEF-12/a shows `~` removed before `-`, `_`, `/`, `*` and kept
   before `\`, `` ` `` and `~` (`a~~a` stays `a~~a`). The parser removes `~` before
   `* / _ - " < [ | # = & { }` and keeps it otherwise. The last eight characters are a guess from
   creole conventions; verify in a spec session (TXT-19). `<<`/`>>` stay literal in labels; stereotype
   handling belongs to element parsers (decision 0012).
5. **Block syntax only where asked.** `CreoleParser.parse` recognises tables, lists and rules;
   `parseLabel` is inline-only so that a message label such as `-- x --` stays strike-through text.
   Which diagram contexts use which mode (notes, legends and class bodies: block; message labels,
   names: inline) is for the diagram parsers.
6. **Layout (`TextBlockLayout`).** Lines stack with no gap; line height = tallest font on the line;
   baselines of mixed sizes align; empty lines keep the base height; per-line alignment from the
   terminator, else the block default. Output is block-local positions: text runs (left x, baseline y,
   measured width, font, style), rule segments, cell boxes. Wrapping (`wrapWidth`, TXT-18) is a
   greedy break at spaces, never inside a word, trailing spaces dropped, styles preserved; how a
   `maxMessageSize` / `wrapWidth` skinparam value maps to the width (units, padding) is not measured
   yet (spec gap) and is left to the caller.
7. **Provisional geometry.** The spec has no measurements for Creole tables, lists or rules
   (defaults.md section 9 lists them as gaps). Cell padding (2), list indent (12 per level), bullet
   glyphs and rule height (8) in `LayoutOptions` are placeholders chosen for plausibility, **not**
   oracle values. A spec session must measure them; until then tables, lists and rules are
   structurally right and numerically unverified.

## Verification summary

Unit tests: parser sections in the 13 hand-written `testdata/features/text/TXT-*` cases (official
output pending), layout tests (geometry derived from the spec numbers), hostile-input tests, and the
oracle width acceptance test above.
