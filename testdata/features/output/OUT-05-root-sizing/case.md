# OUT-05 Root sizing and `svgDimensionStyle`

Hand-written expectations, no oracle output (see OUT-01 `case.md`).

- `fixed.svg`: default (`svgDimensionStyle true`): `width`, `height` (in `px`), a matching `style`
  (`width:..px;height:..px;background:..;`) and `viewBox="0 0 W H"` (`docs/spec/defaults.md` section 3).
- `responsive.svg`: `skinparam svgDimensionStyle false` (COM-06). Measured on the corpus (for example
  `euridice-org/eu-health-data-api` sequence and description files): the root has only `viewBox`, no
  `width`, `height` or size `style`.
- `responsive-bg.svg`: the same with a background colour. Not observed in the corpus; the writer keeps
  the background in `style` (`background:#..;`) and drops only the size. This is an assumption, recorded in
  `docs/decisions/0004-display-list-and-svg-writer.md`.
- `fractional.svg`: sizes are written with the writer's number formatting, so a fractional canvas is not
  rounded here; rounding to whole pixels (the oracle writes integers) is the caller's job (WP-1.6).

`scale` (COM-05) is a layout-side transformation and changes the numbers passed in, not the writer.
