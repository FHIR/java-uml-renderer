# OUT-04 Text as real `text` elements with measured length

Hand-written expectations, no oracle output (see OUT-01 `case.md`). Rules taken from
`docs/spec/defaults.md` section 2: one `text` per run, `x` is the left edge, `y` the baseline, no
`text-anchor`; `textLength` is written when known but omitted for a single-character run; bold is
`font-weight="700"`, italic `font-style="italic"`; decorations are `underline`, `line-through`,
`wavy underline`; `font-family` only when it differs from the group default. Attribute order: x, y, fill,
font-size, textLength, font-weight, font-style, text-decoration, font-family (as in the official files).
