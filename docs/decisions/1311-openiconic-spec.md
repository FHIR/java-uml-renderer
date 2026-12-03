# 1311 OpenIconic: bundle the whole set, one fidelity rule for translates

Date: 2026-12-03. Status: accepted (spec session for WP-5.3). Evidence: `docs/spec/openiconic.md`,
`testdata/features/text/TXT-14-icon-*`.

## Decisions

1. **Bundle all 223 upstream icons, not only the 10 the corpus uses.** The upstream path data is 36,933 characters
   (about 37 KB), so carrying the whole set costs nothing noticeable in the jar, and an IG can use any icon of the
   set (the oracle accepts all 223 names). Source: `iconic/open-iconic` commit
   `1d1e8885c5031874b32f4e480e371ce2b1c24144` (v1.1.1), `svg/*.svg`, MIT (decision 1300, D13).
2. **The path data is reproduced from the upstream SVG alone.** The oracle's output for all 223 icons equals the
   upstream path scaled and translated (spec section 1.1), so no oracle-derived data is stored. The generator applies
   the upstream `transform="translate(..)"` of the 73 icons that carry one, with one rule taken from the oracle: a
   **negative** translate component is dropped (only `euro`, `translate(-1)`, is affected).
3. **Unknown names are dropped and reported, not rendered as text** (spec section 6): the oracle draws nothing for a
   well-formed token whose name is not in the set; we do the same and add an issue so the omission is visible (D8).

## Why

- All-or-nothing keeps the behaviour simple and removes a future "icon X is missing" class of bug.
- Applying the transform at generation keeps the runtime a pure scale-and-translate of absolute coordinates.
- Dropping unknown names matches the oracle exactly; the issue is our addition and does not change the SVG.
