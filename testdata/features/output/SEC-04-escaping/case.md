# SEC-04 Text and attribute escaping

Hand-written expectations, no oracle output (see OUT-01 `case.md`). The source shows what an author may
type; the unit test builds the display list directly with hostile strings so the writer is exercised on
its own.

Rules: in text and `title` content `&`, `<`, `>` become entities (`>` always, so `]]>` cannot occur); in
attribute values also `"` and `'`, and tab, newline and carriage return as character references (so they
survive attribute-value normalisation). Characters XML 1.0 cannot carry (C0 controls other than tab,
newline, CR; lone surrogates; U+FFFE, U+FFFF) are replaced by U+FFFD, so the output is always well
formed. Values with a restricted alphabet are cleaned instead of escaped: the diagram type, the target
and the id prefix keep only letters, digits, `_` and `-`; font family also keeps space, comma and period.
Colours cannot be hostile because the display list only accepts `none`, `#rgb` and `#rrggbb`.
