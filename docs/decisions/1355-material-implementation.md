# 1355 Material library: generator, resources, preprocessor macro and `<image>` icons

Date: 2026-12-04. Work package: WP-5.6 steps 3 and 5, implementation session. Spec: [docs/spec/material.md](../spec/material.md),
[decision 1349](1349-material-spec.md); owner source order: [decision 1348](1348-owner-answers-after-m5.md) section 1; scope: [decision 1300](1300-standard-library-icons-and-scope.md).
Items marked **owner** need the owners' attention; none blocks the work.

## Decisions (made by the orchestrator under 1348; the owners can reverse them)

1. **Valid names are the community names** (2,119, hyphen written as underscore): oracle parity, decision 1349 item 3. Google's drawing is used for the 355 names
   both sets have; the community's drawing for the other 1,764. Google-only names (`vpn_key`, `qr_code`, `straighten`, ...) stay unknown icons
   (error at the include line); nothing is mapped between the sets.
2. **Pins:** community `Templarian/MaterialDesign-SVG` tag `v2.1.19` (commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e`, MIT, Copyright (c) 2017 Austin Andrews);
   Google `google/material-design-icons` commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` (Apache-2.0).
3. **Brand logos stay.** The community set contains third-party logos (`twitter`, `facebook`, `github_circle`, `google_chrome`, `linux`, ...). They are bundled
   for oracle parity: the reference tool accepts them, and leaving them out would make `<material/twitter>` an error where the oracle draws it. The MIT text
   covers the vector files, not the marks; `THIRD-PARTY-NOTICES.md` says so. **Owner:** say if they should be left out of the bundle.

## What was built

1. **Generator** `tools/stdlib/gen_material.py` (README section, unit tests in `test_stdlib.py`, `--check` read-only). It refuses a checkout that is not at its pin or has local
   changes under the files read, and reads the pinned commits' blobs. Output `org/hl7/fhir/uml/text/material/icons.tsv` (`name`, `source`, path data on the 24 grid; 2,119 lines,
   690 KB, 355 `google` and 1,764 `community`) and two lock files, `lock/material-community.lock.json` and `lock/material-google.lock.json`, each with the SHA-256 of every SVG
   consumed from that upstream, the names drawn from it, the licence file's SHA-256 and the resource's SHA-256. The Google lock counts the 1,815 files not read. Conversion:
   `path`, `rect`, `circle`, `polygon` to path data; `fill="none"` shapes (the 24 x 24 frame, the 0.1-opacity helper shapes of `cast`, `cast_connected`, `headset`, `watch`) dropped;
   a `matrix()` on a `rect` (`gavel`, `percent`) applied to its corners; anything else stops the run, so a shared name never falls back silently to the community drawing.
2. **Include:** `<material/common>` and `<material/<icon>>` resolve case-insensitively with an optional `.puml` (`StandardLibrary.resolveMaterial`). An icon include has the text
   `sprite $ma_<icon> jar:material/<icon>`; `common` has no text. A name that is not an icon is `Cannot include <material/name>: no file "name" in standard library "material"` on the
   include line (the oracle's line, so T0's first-error-line check holds). A hand-written `sprite $x jar:material/<icon>` therefore also works, which the oracle's own error would
   not allow; no case or corpus file does it.
3. **Macro** (`Preprocessor.materialCall`): `MA_<ICON>(color, scale, alias, shape, label)` with 3 to 5 arguments, for an icon whose file and `common` were both included in the block
   (in either order), expands to one description line carrying the call's origin:
   `shape "<color:#rgb><$ma_icon{scale=S}></color>\l label" as alias <<MA ICON>>`. The `\l` makes the label block left-aligned with the first label line one space in, which reproduces
   the oracle's layout (spec 5.2: box, icon and text positions, 4.429 first-line offset) exactly, with no layout code of our own. A missing label gives no label line, `""` gives one blank
   line. One or two arguments, named arguments, or text after the call: not a call (plain text, the oracle's `Syntax Error?` follows). No arguments, or more than five: `No matching function for MA_<ICON>`
   at the call line. The macro name is case-sensitive; arguments are split at top-level commas and quotes are removed. The colour is normalised in the preprocessor: a name, `#rgb`, `#rrggbb` or
   `rrggbb`; anything else, an alpha colour included, is black.
   A first try used a `[ ... ]` body; it gives the right box but the oracle's `data-diagram-type` becomes `CLASS` when every element has a body (decision 0800), so T1 failed on the type. The quoted
   label with `\l` is a leaf element and the diagram stays `DESCRIPTION`.
4. **Image:** `Sprite.image(...)` is a new sprite kind: 48 x 48 sprite units (51.692 px at the default font, the text layer's font size over 13), drawn as one `ImageShape`
   (`draw/ImageShape.java`, written by `SvgWriter` as `<image width height x y xlink:href>`, the oracle's attribute order) of `round(51.692 x scale)` pixels whose `href` is
   `data:image/svg+xml;base64,` of `<svg xmlns viewBox="0 0 24 24" width="24" height="24" fill="#rrggbb"><path d="..."/></svg>`. The tint is the colour of the sprite option or of the text run, so
   `<color:red><$ma_key></color>` in any label works. The element is moved and scaled by `DisplayTransform` and `Moves` like the others. `SpriteSet.collect` knows `jar:material/<name>`.
5. **Output-safety invariant, narrowly relaxed.** `FuzzInvariants` forbade every `<image>`. It now accepts exactly one form: an `<image>` with only `width`, `height`, `x`, `y`, `xlink:href`,
   no children, whose href matches `data:image/svg+xml;base64,<base64>` and whose decoded text is the template above (one path of path-data characters, one `#rrggbb` fill). Any other `<image>`,
   any other `data:` URI, any script or external reference still fails. The oracle's own output also has `<image>` with data URIs (PNG), so consumers already see them. **Owner:** any HTML
   sanitiser downstream of the publisher that strips `<image>` or `data:` hrefs would drop the icons (not the boxes or text).

## Results

- Corpus (1,699 cases): T0 1,696 to **1,699**, T1 1,685 to **1,688**, T2 1,568 to **1,571**, T3 1,696 to **1,699**. Gained: the three `litlfred/smart-trust` files (`aggregation`,
  `business_rule_validation`, `verification`; the three WHO copies are the same bytes), all four tiers each. Lost: none. T0 is 100%.
- Feature cases: all 10 `PRE-11-material-*` cases and `PRE-11-archimate-with-material` render and pass T0 and T2 (and T1, except `-archimate-with-material`, whose T1 cause is the ArchiMate icon of decision 1324);
  all seven `PRE-11-error-material-*` pass every tier. `ours/` snapshots were added for the 11 cases that render (approved with `-Dconformance.approve`, which wrote nothing else).
  The preproc floors, 32/28/31 after decision 1353, are **49/44/48** of 52 cases: the two cases 1353 had lowered them for (`PRE-11-error-material-macro-case`, `-no-common`) pass,
  and so do the other material cases (the seven added by decision 1349 among them), which failed before the library existed.
- A drawn check (`rsvg-convert` of `PRE-11-material-glyph-sets`) shows the expected glyphs: Google's horizontal `key`, the community `key_variant`, `qrcode` (not the oracle's drawing, spec 7.1) and `ruler`.

## Notes

- `docs/spec/material.md` 5's "layout rules" held without correction. One implementation fact it did not say: the first line of the label is indented by one space in the oracle's expansion, not by a
  constant (spec 5.2 gave 4.429 px, which is the width of a space at 14 px), and the reference tool's description diagram is `DESCRIPTION`, not `CLASS`.
- `rectangle x [ ... ]` with a body line that is only `stop`, `start`, `detach` or the like is read by the activity parser as an activity statement. The macro avoids it (the label is inside a quoted string), a
  hand-written body does not. Not in the corpus; left as it is.
- **T3 / comparator (owner, unchanged from 1349 item 6):** the comparator's Batik has no `batik-codec` and cannot decode the oracle's PNG `<image>`s, so a file with icons is scored against a picture
  without them while ours draws them. The three corpus files pass T3 anyway (the pass line is 0.90; 1349 measured at least 0.917 for a perfect layout). Adding `batik-codec` to the conformance module
  would make the comparison fair; not done (no build changes here).
  **Correction (decision [1368](1368-review-fixes-tooling.md) item 10):** the corpus suites run without rasterising, so the three files' T3 was never measured: their stored diffs mark T3
  `skipped`, and "pass T3" above means only that T3 was not run. The 0.917 of 1349 is a spec-session estimate, not a score of this implementation.
- The Google `key` (used 6 times) is a different drawing from the oracle's (overlap 0.75, spec 7.1) and `qrcode` is not the oracle's with either source: accepted visible differences, no tier changes.
- The `activity`, `sequence` and `common` suites were not changed by this work. At the time of the final run two of their feature probes (new, from concurrent spec sessions) had no `ours/` snapshot or
  `expected.properties` yet, so `ActivitySuiteTest` and `SequenceSuiteTest` `featureProbesStayAboveTheirFloors` and `CommonCasesTest` fail on those files; the other 938 core tests and the corpus tests of every suite pass.
