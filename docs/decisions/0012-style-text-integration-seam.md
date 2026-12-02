# 0012 Integration seam of `.style` and `.text` with the shared API

Date: 2026-12-02. Work packages: WP-1.3, WP-1.4. Status: implemented as described; needs a small
adapter when WP-1.1 (`Issue`) and the public API land.

`.style` and `.text` were built while `.source`, `.preproc` and `.draw`/`.svg` were built in parallel
sessions, so they depend on nothing outside the JDK and each other (`.text` uses `.style.Color`;
`.style` does not use `.text`). The seams:

| Seam | What exists | Integration step |
|---|---|---|
| Issues | `style.StyleWarning(line, message)` returned by `SkinparamReader.warnings()` | The statement dispatcher converts each to a WARNING `Issue` carrying the source origin of `line` (an expanded-line number the caller maps through the line-origin map, PRE-13). Per D8, unknown skinparams are warnings. |
| Line feed | `SkinparamReader.accept(lineNo, line)` is stateful and returns whether it consumed the line; `finish()` reports an unterminated block | The common-command recogniser offers each expanded line to it before other recognisers. |
| `TextMeasurer` | Interface in `org.hl7.fhir.uml.text` (plan 6.3 puts it in the root package) | Move or re-export to `org.hl7.fhir.uml` when the API package exists; the interface has three methods, the move is mechanical. `JdkTextMeasurer` stays here. |
| Fonts | `style.ResolvedFont(name, size, bold, italic, color)` vs `text.FontSpec(family, size, bold, italic)` | Two small types on purpose (`.style` must not depend on `.text`); the draw layer maps one to the other. |
| Colours in text | `text.TextStyle` holds `style.Color` for `<color>` and `<back>` | None. |
| Drawing | `text.TextLayout` gives positioned `Text` runs (left x, baseline y, width, font, style), rule lines and cell boxes in block-local coordinates | `.draw` translates by the block origin and emits display-list text. Spec rules the draw layer applies: omit `textLength` for one-character runs, whitespace between styled runs becomes its own empty element, `<a>` wrapping for `TextStyle.link` (defaults section 1, 2). |
| Stereotype guillemets | `CreoleParser` leaves `<<x>>` literal | The element parser strips `<<` `>>` into stereotype names (needed for STY-06) and the draw layer shows them as guillemets (spec 4.1, 6). |
