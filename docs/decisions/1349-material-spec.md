# 1349 Material icons: spec, pins, licence check and glyph measurement

Date: 2026-12-04. Work package: WP-5.6 step 3 and 5, spec session. Evidence: [docs/spec/material.md](../spec/material.md),
[docs/spec/material-shared-names.tsv](../spec/material-shared-names.tsv) and the cases `testdata/features/preproc/PRE-11-material-glyph-sets`,
`-material-names`, `-material-macro-forms`, `PRE-11-error-material-hyphen-name`, `-new-name`, `-two-args`, `-six-args`. Implements the
spec step of [decision 1348](1348-owner-answers-after-m5.md) section 1; amends the material parts of [1300](1300-standard-library-icons-and-scope.md)
and [1313](1313-stdlib-spec.md) item 7. Items marked **owner** need confirmation before the implementation session starts.

## Decisions

1. **Licence gate passed, with a different licence than the owner remembered at the newest release.** Read from each upstream's own repository:
   - **Community set:** `Templarian/MaterialDesign-SVG`. At **`v2.1.19`** (commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e`) `LICENSE` is
     `MIT License`, `Copyright (c) 2017 Austin Andrews`, the standard MIT text. The same text is in every release `v2.0.46` to `v4.9.95`.
     Releases `v5.0.45` to `v7.4.47` carry the **Pictogrammers Free License** (icons Apache 2.0, fonts Apache 2.0, non-font non-icon
     files MIT, with "some of the icons are redistributed under the Apache 2.0 license; all other icons are either redistributed under
     their respective licenses or are distributed under the Apache 2.0 license") so the newest icons are Apache-2.0, not MIT. `v1.9.32` and
     `v1.9.33` say "Unknown... doing research" (unusable). Both MIT and Apache-2.0 pass the gate; nothing stopped.
   - **Google set:** `google/material-design-icons` at `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7`: `LICENSE` is the Apache License 2.0
     with the boilerplate unfilled (no copyright holder named); the README states the icons are offered under Apache 2.0. The
     full text is now in `THIRD-PARTY-NOTICES.md`.
2. **Pin the community set at `v2.1.19`** (MIT), not `v7.4.47`. The oracle's `<material/...>` name list is that of the community
   release `v2.0.x`/`v2.1.x`: of 2,119 names of `v2.1.19` the oracle accepts 2,098 and rejects 21, and it accepts 7 names `v2.1.19` lacks (28 of
   2,126 differ), and it accepts none of 299 names sampled from releases after `v2.2.43`; `v7.4.47` lacks 189 names the oracle accepts and
   has 142 it rejects. Glyphs agree too (`share`, `facebook`, `home_outline` were redrawn after `v2.1.19`). Fallback if the owner
   objects to a 2017 release: `v7.4.47` (every measurement in the spec holds for it). **Owner** to confirm.
3. **Valid names are the community names** (2,119, hyphen to underscore). Google supplies the drawing when it has the same name (355 names, all
   accepted by the oracle). Google-only names (1,815: `vpn_key`, `qr_code`, `straighten`, ...) are rejected like the oracle does (a sample of 60
   was rejected, 0 accepted). This is the reading of 1348 "names follow the oracle ... a Google icon is used only when Google has the same
   name"; the other reading (union) would accept 1,815 names the oracle rejects and change `PRE-11-error-material-unknown-icon`. **Owner** to
   confirm.
4. **Corpus names:** `key` (Google has it, with a different drawing), `key_variant`, `qrcode`, `ruler` (community only). Used only by the three
   `litlfred/smart-trust` diagrams and their three WHO copies; the fourth "material" file in the corpus is a tupadr3 URL include, out of scope.
5. **Measurement (no switch made):** no tier result changes with the icon source. T0 does not depend on it; T1 and T2 do not read `<image>`
   (`SvgExtractor`); T3 moves by at most 0.002 (librsvg, both sides drawn) or 0.006 (Batik, as the comparator runs). Google's `key` overlaps the
   oracle's `key` 0.75, the community `key` 0.95. The oracle's `qrcode` matches neither set (0.06 community, 0.31 Google).
6. **Observation for the owners (not acted on):** the comparator's Batik has no `batik-codec`, so it cannot decode the oracle's PNG `<image>`s
   and draws the oracle side without icons (`Raster.render` fallback); with SVG icons on our side the best possible T3 of the three files is
   0.917 (`aggregation`), 0.954 (`business_rule_validation`) and 0.923 (`verification`), above the 0.90 pass line by 0.017 or more. Adding `batik-codec` to the conformance module would
   score the icons. Spec section 9.
7. **Spec corrections:** stdlib.md 5.2 said the glyph sits 2 px inside the PNG (48 + 2 + 2); the whole 24 x 24 grid fills the whole PNG. The icon
   macro takes exactly three to five arguments; named arguments and one or two arguments are not calls; an 8-digit alpha colour is drawn black.

## Consequences

- WP-5.6 step 3 can start (generator `tools/stdlib/gen_material.py`, two lock files, resource, `StandardLibrary` and the description renderer),
  working from `docs/spec/material.md` and the stored cases; no oracle needed. Only the 355 Google icons with a community name are read.
- `THIRD-PARTY-NOTICES.md` now lists both pins and carries both licence texts (Google: full Apache-2.0; community: MIT); the status says "pinned, not
  yet bundled" until the generator lands.
- Seven new feature cases (stored `official/`), none with an expected expansion or `ours/`; they fail T0 until the library is built, like the existing
  material cases, and do not move the suite floors.
- `docs/features.md` PRE-11 still says the owner decision is pending (spec 5.4); not edited here because another session has uncommitted edits in
  that file. It should read: `material` decided (decisions 1348, 1349), generator and resources pending.
- Plan §2 / D13 / WP-5.6 text still says "Google's SVGs" only; the source order of 1348 section 1 and the pins above supersede it.
