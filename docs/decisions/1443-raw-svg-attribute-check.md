# 1443 Raw SVG attribute values are checked against their alphabet

Date: 2026-12-07. Owner request, from item 3 of a first-pass external review ("`SvgWriter.rawAttr` writes values
unescaped; what can we do for defence?").

## Context

`SvgWriter.rawAttr` writes an attribute value without escaping. Every caller builds the value from a safe alphabet:
formatted numbers, colours that `Paint.of` validated, fixed words, ids from `token()`, and font families that
`family()` cleaned to letters, digits and a few marks, quoted with `'`. That safety rested on each caller. A future
caller that passed author text, or a validation gap upstream, would write markup into the SVG.

## Decision

`rawAttr` now passes every value through `SvgWriter.safeRaw`. It accepts ASCII letters and digits, space, and
`# % ( ) , . : ; _ - / ' + !`. Any other character, in particular `"`, `<`, `>`, `&`, `=`, a control character or a
non-ASCII character, throws `IllegalStateException`. The renderer's boundary turns that into an `INTERNAL_ERROR` issue
and no image (decision 1440). It fails closed: an unsafe value can never be written. Escaping instead would have hidden
a broken caller, and the value would still be wrong.

The check costs one pass over each raw value. Values escaped through `attr` (author text, links, tooltips, the `data-*`
attributes) are unchanged.

## Tests

`SvgWriterTest.rawAttributeValuesAreCheckedAgainstTheirAlphabet`: the shapes real values take are accepted, and each
dangerous character is refused. All feature, publisher and corpus suites run through the check, so a value outside the
alphabet in any of them would fail.
