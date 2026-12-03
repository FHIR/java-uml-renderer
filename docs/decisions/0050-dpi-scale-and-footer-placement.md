# 0050 dpi, scale composition and footer-only placement

Date: 2026-12-02. Work package: burn-down round 2, lane D (`scale` files). Evidence: stored official
SVGs in the corpus (no oracle runs).

## Findings

- **`skinparam dpi D` multiplies the whole drawing by D / 96 on top of `scale`.** Every corpus file
  that sets `dpi` also sets `scale`, so the earlier "0.9507 mystery" for `scale 300*500`
  (decision 0013, nhi-change-sequence, `dpi 300`) is simply the box factor min(300/w, 500/h) times
  300/96. Evidence: get-before-put (`dpi 100` then `dpi 300`, `scale max 150 width`): official width
  469.487, ours before the change 150.23, ratio 3.1252 = 300/96; the last `dpi` wins. access-information
  (`dpi 400`, `scale max 260 width`): 1083.879 / 260.177 = 4.1659 = 400/96. participate-with-enrolment
  (`dpi 400`, `scale max 400 width`, then `scale 300*500`): the last `scale` wins and the ratio is again
  400/96. Text, strokes, dash arrays and `textLength` all carry the product (get-before-put title
  18.197 = 20 * 0.9098 = 20 * (150/natural) * 3.125).
- **`max` and the width/box ratios use the natural size without dpi.** `scale max 150 width` on a 516 px
  diagram shrinks it to 150 (factor 0.2907) and dpi then enlarges to 0.9084 x natural. A `max` scale is
  not compared with the dpi-enlarged size (a diagram is never "already below 150" because of dpi).
  Assumption: no corpus example has a natural size below N together with `dpi` above 96.
- **Rounding**: unchanged from decision 0013 (the `width`/`height` attributes carry the exact product,
  `style` and `viewBox` its floor; the pre-scale canvas is `floor(natural) + 1`). With the dpi product the
  fit is within 0.001 % on get-before-put, search-by-identifier and search-by-parameters.
- **Furniture width when the body is widest.** With a title or footer narrower than the body the
  canvas is the body canvas (`floor(natural) + 1`), not `canvas - 1 + 2`. The old rule gave 644 for a
  643 px official sequence (epd-immunizationadmin-*, unscaled). The `floor(frame + trail)` rule is kept
  only when the furniture is the widest item (DEF-08).
- **Footer without legend or caption**: the footer top is the unrounded body bottom (including the
  title shift) minus 5, so its baseline is 4.4 px below the rounded canvas edge. The old rule
  (legend-style gap, +6.287 +13 from the rounded canvas) put the footer 24.4 px too low on every
  sequence ending in an actor (epd-*: dy 24.4 .. 25.3, scatter explained by the 0..1 rounding slack)
  and 14 px too low on box diagrams. Checked exactly (height and `y`) on 16 hl7ch files, including four
  unscaled ones (390, 423, 423, 423 and 374 px). Legend or caption present: unchanged (DEF-08).

## Remaining causes among `scale` files (not scale arithmetic)

- hl7ch `TC*` (25 files): `box` groups. Official natural layout has 10 px more left margin and
  20 px between boxes than ours; width/height are otherwise equal, so the scale factor is wrong only
  because the natural width is. (Box lane.)
- tewhatuora: natural sizes differ (autonumber with colour format, `ArrowFontSize`, notes
  `Time passes` positions, creole bullet lists in `rnote` in gh-dicom-2); the scale/dpi arithmetic
  is right (widths agree to 0.01 %).
- `epd-find-all-vaccination-docs`, `epd-save-and-replace-vaccination-doc`: 3-4 px natural layout
  differences (tail positions), not scale.

## Tests

COM-05 h and i (dpi alone, dpi with `scale max`), existing COM-02 and DEF-08 cases unchanged.
