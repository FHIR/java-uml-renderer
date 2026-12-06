# Material icons: `<material/...>`, `MA_*` and `$ma_*` (WP-5.6 step 3, step 5)

Behaviour spec and generator contract for the `material` standard library, written for an implementation session that does not
run the oracle. It extends [stdlib.md](stdlib.md) section 5 (interface and layout of the element, which stay as written there,
apart from the corrections in section 5 below) and records the source choice of [decision 1348](../decisions/1348-owner-answers-after-m5.md)
section 1. Decision record: [decision 1349](../decisions/1349-material-spec.md). Oracle: PlantUML 1.2026.10 (the runner's
configuration). Everything about the oracle below was observed on its output; none of it says how the reference tool works. The
two icon sets below were read from their own upstream repositories (decision 1300 D13); PlantUML's packaged material files and
jar were not opened.

## 1. What is decided and what is not

Decided by the owner (decision 1348 section 1): `<material/<icon>>` and `MA_<ICON>` look in Google's `google/material-design-icons`
first and fall back to the community Material Design Icons only for names Google does not have; names follow the oracle (the
community names, hyphens written as underscores); nothing is mapped between the two sets (`key` is not mapped to `vpn_key`); both
sets are built by the generator in `tools/stdlib/`, each with a lock file, and each generated icon records its upstream;
`THIRD-PARTY-NOTICES.md` lists both.

Chosen by this spec, with the evidence in sections 2, 4 and 7:

1. **Pin for the community set: `Templarian/MaterialDesign-SVG` tag `v2.1.19`** (commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e`,
   2017-12-06), not the last release `v7.4.47`. The oracle's name list is that release's (section 2.3), the licence is MIT
   (section 2.1), and its drawings are the ones the oracle draws.
2. **A name is valid when the community set has it** (section 4.1). Google supplies the drawing for the names both sets have.
   Names only Google has (`vpn_key`, `qr_code`, `straighten`, ...) are rejected as the oracle rejects them. **This reading of 1348
   is an owner decision to confirm** (section 9, question 1).
3. **No tier result changes** with either source for the three `smart-trust` files (section 7); the source of a glyph is a T3
   matter only.

## 2. Sources, pins and licences

### 2.1 Community set (the supplement, and the name list)

| | |
|---|---|
| Upstream | https://github.com/Templarian/MaterialDesign-SVG (the repository the owner named; its SVG distribution of the Material Design Icons by Austin Andrews / Pictogrammers) |
| Pin | tag `v2.1.19`, commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e` (lightweight tag, 2017-12-06, "Update v2.1.19") |
| Files read | `svg/*.svg` (2,119 files, one `<path>`, `viewBox="0 0 24 24"`, `width="24" height="24"`) and `LICENSE` |
| Licence | **MIT**, repository `LICENSE` at that commit (blob `f331410f88f29c1b28c03d2b6b0431fa0b972ac2`, SHA-256 `3d3124173572322b4dd2d04a1895e2b20079e473e40bc837189c43f0a5f271ec`); first line `MIT License`, second `Copyright (c) 2017 Austin Andrews`; the standard MIT text follows, unmodified. The same text is in every release from `v2.0.46` (2017-07-19) to `v4.9.95`. |
| Verdict | MIT: compatible; the licence gate of decision 1348 passes at this pin. Full text in `THIRD-PARTY-NOTICES.md`. |

What other pins would have said (the owner's remark that the community licence is MIT is true of the releases up to `v4.9.95`, not of
the current ones):

- `v1.9.32` and `v1.9.33` (2017-04/06): `LICENSE` says only `Unknown... doing research.` Not usable.
- `v5.0.45` to `v7.4.47`: the file is titled **Pictogrammers Free License**. It says: icons Apache 2.0, fonts Apache 2.0, code MIT
  (the MIT part applies to "all non-font and non-icon files"), with the sentence "Some of the icons are redistributed under the
  Apache 2.0 license. All other icons are either redistributed under their respective licenses or are distributed under the
  Apache 2.0 license." So the icons of `v7.4.47` (the last release, commit `9e04201d4557e729822fb57f62a316c3dea1d4a8`, 2023-12-26;
  `package.json` says `Apache-2.0`) are **Apache-2.0, not MIT**, with an unspecified "respective licenses" caveat for some
  icons and no copyright line. That is acceptable under the gate (MIT or Apache-2.0) and would be the fallback pin, but it is the
  weaker text and the worse match (section 2.3).

Third-party marks: the set contains brand logos (`twitter`, `facebook`, `github_circle`, `google_chrome`, ...). The MIT text covers the
vector files; the logos remain the marks of their owners. Nothing in this library depends on them, but the owner may want them left
out of the bundle (they are not in the corpus); the oracle accepts them (stdlib.md 5.4), so leaving them out would be a deliberate
difference (section 9, question 3).

### 2.2 Google set (first choice)

| | |
|---|---|
| Upstream | https://github.com/google/material-design-icons |
| Pin | commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` (2026-10-23, "Update Symbols"). The classic set under `src/` is "no longer updated" by Google (its README), so any recent commit has the same icons. |
| Files read | `src/<category>/<name>/materialicons/24px.svg` (the default, filled style, 24-unit grid: 2,170 icons, 2,170 distinct names, no name in two categories) and `LICENSE` |
| Not read | `materialiconsoutlined`, `round`, `sharp`, `twotone`; the 20 px files (698 icons also have one; every one of the 2,170 icons has a 24 px file), one 18 px and one 36 px file; `symbols/`, `png/`, `font/`, `android/`, `ios/` |
| Licence | **Apache-2.0**: `LICENSE` is the unmodified Apache License 2.0 text (201 lines, SHA-256 `58d1e17ffe5109a7ae296caafcadfdbe6a7d176f0bc4ab01e12a689b0499d8bd`) with the appendix boilerplate left unfilled, so the file names **no copyright holder**; the README says the icons are made available "under the Apache License Version 2.0" and that attribution is welcome, not required. |
| Verdict | Apache-2.0: compatible. `THIRD-PARTY-NOTICES.md` now carries the full text (written in this change) and names Google as the source, without a copyright line the upstream does not give. |

### 2.3 Why `v2.1.19` and not the newest community release

The oracle accepts a closed list of names. Probing it with names from every release (`<material/name>` accepted or `cannot include`):

| Probe | Result |
|---|---|
| 2,270 names, the union of the names of `v2.0.46`, `v2.1.19`, `v2.1.99`, `v2.2.43` | oracle accepts 2,105 |
| of the 2,119 names of `v2.1.19` | accepts **2,098**, rejects 21 (`account_star`, `biohazard`, `bitcoin`, `car_convertible`, `case_sensitive_alt`, `close_box`, `close_box_outline`, `finance`, `firefox`, `flag_variant_outline`, `guitar_pick`, `guitar_pick_outline`, `houzz`, `math_compass`, `motorbike`, `regex`, `stack_overflow`, `trophy`, `trophy_award`, `trophy_variant`, `wrap`) |
| accepted by the oracle but not in `v2.1.19` | 7: `appnet`, `burst_mode`, `car_convertable` (the old spelling of `car_convertible`), `flag_outline_variant`, `rdio`, `stackoverflow`, `vine` |
| names first added after `v2.2.43`, 299 sampled over every release up to `v7.4.47` | **0 accepted** |
| names of `v2.1.99` .. `v2.2.43` added after `v2.1.19`, 12 sampled | 0 accepted |
| `v7.4.47` (7,447 names) against the 2,270-name probe | the oracle accepts 189 names that `v7.4.47` does not have (`settings`, `github_circle`, `cash_usd`, brand and renamed icons) and rejects 142 names that it has |

So the oracle's list is the set of `v2.0.x` to `v2.1.x`, between the tags `v2.0.46` and `v2.1.19`, closest to `v2.1.19` (28 of
2,126 names differ). Every name the earlier probes of stdlib.md 5.4 saw (accepted: `key`, `key_variant`, `qrcode`, `qrcode_scan`,
`ruler`, `home`, `home_outline`, `account`, `settings`, `github_circle`, `home_assistant`, ...; rejected: `cog`, `cogs`, `github`, `docker`,
`ruler_triangle`, `settings_outline`, ...) agrees with `v2.1.19`.

Glyphs agree the same way (section 7.1): for the 336 icons compared, the drawing of `v2.1.19` is the oracle's in all but `qrcode` and `image`;
`v7.4.47` redrew `share`, `facebook`, `home_outline` and others (`facebook` 0.17 against 0.97, `home_outline` 0.57 against 0.85,
`share` 0.67 against 0.94, `key` 0.92 against 0.95 overlap).

## 3. Corpus and case inventory

Corpus (`testdata/corpus/src`, grep of `<material/`, `MA_`, `$ma_`): 6 distinct diagram files in 2 repositories, all the same three
diagrams: `litlfred/smart-trust/input/images-source/{aggregation,business_rule_validation,verification}.plantuml` and the byte-identical
copies under `WorldHealthOrganization/smart-trust/` (`duplicate_of` in the manifest). They are the **only** users of the
library. Names (all calls: colour `Black`, scale `1`, shape `rectangle`, 5 arguments):

| Icon | `aggregation` | `business_rule_validation` | `verification` | Google has it? | Community `v2.1.19` has it? |
|---|---|---|---|---|---|
| `key` | 4 | 1 | 1 | **yes** (a different drawing) | yes |
| `key_variant` | 4 | 1 | 1 | no | yes |
| `qrcode` | 0 | 1 | 1 | no | yes |
| `ruler` | 0 | 1 | 0 | no | yes |

So of the four corpus names, **one (`key`) is in Google's set; three (`key_variant`, `qrcode`, `ruler`) are community-only.** Google
names the same designs `vpn_key`, `qr_code`, `straighten`; none of them is a name the corpus or the oracle accepts. Under the
lookup of decision 1348 the corpus therefore draws Google's `key` and the community's other three.

One more corpus file mentions "material" in a URL, `HL7/fhir-shc-vaccination-ig/.../workflow.plantuml`
(`!includeurl .../tupadr3/plantuml-icon-font-sprites/v2.4.0/material/local_pharmacy.puml` and two others): a different library
(tupadr3, fetched from a URL, macro names `MATERIAL_*`). It is an oracle `error` file and out of scope here.

Feature cases that use the library (all under `testdata/features/preproc/`): the 7 existing `PRE-11-material-*`,
`PRE-11-archimate-with-material` and the 3 `PRE-11-error-material-*` of decision 1313, plus the seven added by this spec (section 8).
No `CMP-*`, `SPR-*` or other family case refers to material; `TXT-15-sprite-archimate` matched the search only on the word `MA_` inside
an ArchiMate name.

## 4. Names

### 4.1 Which names exist

The valid names are the names of the community set at the pin (2,119, written with `_` where the file name has `-`: `key-variant.svg`
is `key_variant`), and the glyph of a name is Google's when Google has an icon with the same name, else the community's.

| Set | Names | Note |
|---|---|---|
| Community `v2.1.19` | 2,119 | the oracle's list within 28 names (section 2.3) |
| Google, filled 24 px | 2,170 | |
| In both | **355** (all accepted by the oracle) | `key`, `home`, `lock`, `cloud`, `email`, `check`, `web`, `folder`, ... |
| Community only (Google lacks) | 1,764 | `key_variant`, `qrcode`, `ruler`, `account`, `database`, `home_outline`, `alert`, `file_document`, ... |
| Google only | 1,815 | `vpn_key`, `qr_code`, `straighten`, `3d_rotation`, `settings_outline`... The oracle rejects them (a sample of 60 of the 1,694 that no community release has: 0 accepted; and the three above, stdlib.md 5.4). |

The Google-only names are **not** valid under the rule above. If the owner reads decision 1348 the other way (every Google name is valid,
because Google is looked up first), 1,815 names are added that the oracle rejects, the case `PRE-11-error-material-unknown-icon`
(`<material/vpn_key>`) stops being an error and fails T0 against its stored oracle result, and the resource grows by about 1,800
icons (section 9, question 1).

### 4.2 Spelling rules (observed)

| Input | Result | Case |
|---|---|---|
| `<material/key_variant>`, `<material/KEY_VARIANT>`, `<MATERIAL/Key>` | same icon; library and file names are case-insensitive, extension optional (stdlib.md 2) | `PRE-11-material-include-forms`, `PRE-11-material-names` |
| `<material/key-variant>` (hyphen) | error `cannot include <material/key-variant>` at the include line, no image | `PRE-11-error-material-hyphen-name` |
| a Google-only name: `<material/vpn_key>`, `qr_code`, `straighten` | error `cannot include`, no image | `PRE-11-error-material-unknown-icon` |
| a name of the later community releases: `<material/cog>` | error `cannot include <material/cog>` | `PRE-11-error-material-new-name` |
| a name with digits and several underscores: `brightness_1`, `battery_charging_100`, `account_multiple_plus_outline` | accepted; macro `MA_BRIGHTNESS_1`, sprite `ma_brightness_1` (no name starts with a digit in the community set) | `PRE-11-material-names` |
| macro name | `MA_` + the name **upper-cased**, underscores kept; case-sensitive (`ma_key(...)`, `Ma_Key(...)` are plain text, stdlib.md 4) | |
| sprite name | `ma_` + the name lower-cased (`<$ma_key>`); case-sensitive (`<$MA_KEY>` draws nothing) | `PRE-11-material-sprite-direct` |
| stereotype text | `MA` + a space + the upper-cased name with the underscore kept: `«MA KEY»`, `«MA KEY_VARIANT»` (stdlib.md 5.3) | `PRE-11-material-stereotype-shown` |

An unknown name is an error issue **on the include line** naming the target as written (`Cannot include <material/key-variant>: ...`);
the unsupported-library wording of decision 1324 goes away for `material` when this is built.

## 5. The shape of an icon in the oracle output

stdlib.md 5.1 and 5.2 describe the macro and the element; this section adds what the generator needs and corrects one sentence.

**An icon is an `<image>`** whose `href` is a PNG data URI, `width` = `height` = the integer `round(51.692 x scale)` and `x`/`y` the
top left of the icon (positions: stdlib.md 5.2). The sprite form `<$ma_key{scale=2}>` inside a label is the same `<image>` (103 px), and
sits in the text line like any sprite. `scale` (the macro's second argument, the `scale=` of the sprite) multiplies the size: 0.25 gives
13 px, 0.5 gives 26, 1 gives 52, 1.5 gives 78, 2 gives 103, 4 gives 207, 0.01 gives 1.

**Correction of stdlib.md 5.2 ("the glyph is the 48 x 48 design grid, 2 px from the PNG edge").** The whole 24 x 24 viewBox is drawn
over the whole PNG, with no margin: 1 viewBox unit is `png / 24` pixels (2.1667 px at scale 1, 4.29 at scale 2). The `key` (shaft
from unit 1 to 23, y 6 to 18) has ink at x 2..49, y 13..38 of the 52 px PNG; at 103 px, x 4..98. So a glyph is placed by its own
coordinates and nothing but the viewBox needs normalising. The drawing is a soft-edged bitmap, so an exact pixel comparison with an SVG drawing is
not meaningful (section 7.1 uses an overlap measure).

**Colour.** The macro's first argument tints the glyph: a colour name (`Black`, `red`, a CSS-style name), `#rgb`, `#rrggbb`, `rrggbb`
without `#`; `#0A0` is `#00AA00`; an unknown name draws black; an 8-digit `#aarrggbb` is **not** a colour (drawn black); a quoted
colour works; the colour is the glyph's pure colour (anti-aliased edges are the colour with partial alpha). In a label, `<color:red><$ma_key></color>`
tints the sprite. (`PRE-11-material-macro-forms`, `-scale-colour`, `-sprite-direct`.)

**Macro surface** (the oracle):

| Call | Result |
|---|---|
| `MA_KEY(color, scale, alias, shape, label)` | the element (stdlib.md 5.1, 5.2) |
| `MA_KEY(color, scale, alias, shape)` and `MA_KEY(color, scale, alias)` | no label line; the shape of three arguments is `rectangle` (same size as the explicit one) |
| one or two arguments, `$name=value` arguments, `MA_KEY()` | **not a call** (`MA_KEY(Black,2)`: `Syntax Error? (Assumed diagram type: sequence)`; `MA_KEY()`: `Function not found MA_KEY`) |
| six or more arguments | error `Function not found MA_KEY` at the call line |
| a quoted `"2"` scale, a quoted `"red"` colour | accepted, same as unquoted |
| negative scale (`-1`), non-number scale | no macro error; the sprite is **not** drawn, the text `<$ma_key{scale=-1}>` stays in the label (stdlib.md 5.1) |

The corpus uses only the five-argument form. Cases: `PRE-11-material-macro-forms` (positive), `PRE-11-error-material-two-args`,
`PRE-11-error-material-six-args`.

**What our output must look like** (decision 1313 item 6, unchanged): the element and layout rules of stdlib.md 5.2 with an
`<image>` of the same `x`, `y`, `width`, `height` and an SVG data URI as `href`: `data:image/svg+xml;base64,...` of an `<svg
xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="W" height="W" fill="#rrggbb">` holding the glyph. T1 and T2 do not look at
`<image>` at all (section 7.2), so the data URI changes no tier result; no AWT and no PNG encoder are needed.

## 6. What the generator reads

Both sets are reduced to one resource (one line per icon, as `tools/stdlib/gen_openiconic.py` does), with the upstream of every icon
recorded. Suggested shape, subject to the implementer: `org/hl7/fhir/uml/text/material/icons.tsv`, `name<TAB>source<TAB>path data`,
`source` being `google` or `community`, sorted by name, LF, UTF-8, plus `lock/material-google.lock.json` and
`lock/material-community.lock.json` (URL, commit, licence with SHA-256 of the file, SHA-256 of every consumed SVG and of the resource).
Under the rule of 4.1 only the **355** Google icons that share a name are consumed; the other 1,815 are not read (the generator
should say so in the lock file). All glyphs are on the 24-unit grid, so the resource needs no viewBox column.

Input shapes the generator has to handle (surveyed over the two sets):

| Set | Elements and attributes |
|---|---|
| Community `v2.1.19` | `<svg version width height viewBox="0 0 24 24"><path d=.../></svg>`, one path, no `fill`, an XML declaration and a DOCTYPE in front of the root (the file text starts with `<?xml`); path data uses commas, e.g. `M7,14C5.9,14 5,13.1 5,12...` |
| Google `materialicons/24px.svg` | `<svg height width viewBox="0 0 24 24" enable-background?>`; `g` (2,273 elements), `path` (3,660), `rect` (1,124: most are the invisible 24 x 24 frame with `fill="none"`; some have `x`, `y`), `polygon` (174), `circle` (160), `ellipse` (4: `join_*`); every `fill` attribute is `fill="none"` (2,194: drop those shapes); `fill-rule` (31), `opacity` (5 paths), `display` (7 elements in `dynamic_feed`, `toys`, `wifi_2_bar`, `none` or `inline`), `transform="matrix(...)"` (24 `rect`s in 14 icons), `style` (2), `title` (4), `class` (1), `clip-rule` (1) |

Only the 355 shared names matter for Google, and they need less than the survey above: 348 have a `path`, 76 a `rect` (the frame or
a drawn rectangle), 8 a `polygon` (`airplay`, `diamond`, `flashlight_off`, `garage`, `hexagon`, `lan`, ...), 7 a `circle`
(`brightness_1`, `content_cut`, `garage`, `hot_tub`, `pool`, `priority_high`, ...), none an `ellipse`; `opacity` on 4 (`cast`, `cast_connected`,
`headset`, `watch`: a translucent part); a `matrix` transform on a rect in 2 (`gavel`, `percent`); no `display`, `style`, `fill-rule`,
`title` or `class`. `svg_to_icon` of `tools/stdlib/stdlib_common.py` handles `translate` only; the generator needs rect, circle and polygon to
path data, `fill="none"` shapes dropped, `matrix` on a rect, and a decision on the translucent parts of the 4 `opacity` icons (the
generator has to either keep the opacity, which the data URI can carry as a `fill-opacity`, or flatten it; not measured against the oracle).

A shared-name icon that the generator cannot convert exactly stops the run (as OpenIconic's does); it does not fall back silently
to the community glyph.

## 7. Measurement

### 7.1 Glyphs: what the oracle draws, what each source would draw

Method (scratch, not committed): for each name, the oracle rendered one `MA_<NAME>(Black,1,..)` element; its 52 x 52 PNG alpha was
compared with each candidate glyph rasterised at 52 x 52 (the whole 24 grid, as in section 5, `rsvg-convert`) by the
overlap (IoU) of the pixels with alpha >= 128. Identical drawings score 0.9 to 1.0 (the oracle bitmaps are soft); the figure is a
ranking, not a distance.

| | Community `v2.1.19` | Community `v7.4.47` | Google |
|---|---|---|---|
| the 4 corpus names | `key` 0.95, `key_variant` 0.91, `ruler` 0.90, **`qrcode` 0.06** | 0.92, 0.91, 0.90, 0.06 | `key` **0.75** (the others do not exist) |
| the 355 shared names, median | 0.92 | not computed for all | 0.88 |
| of the 355: 0.9 or more / below 0.7 / below 0.5 | 233 / 1 (`image`, 0.55) / 0 | | 147 / 87 / 60 |
| which is closer (more than 0.02) | community for 126, Google for 2; the other 227 within 0.02 | | |

[material-shared-names.tsv](material-shared-names.tsv) lists every shared name. Reading: the 355 shared names are mostly icons the
community set once took from Google's old set (same drawing: `folder`, `stop`, `label`, `home`, `email` 0.96 to 1.00), and a minority that
only share a name by accident, drawn differently (`priority_high` 0.05, `arrow_left` 0.10, `help` 0.23, `share` 0.18, `group` 0.21,
`facebook` 0.16, **`key` 0.75**). Using Google's icon for those changes the picture.

`qrcode`: **no drawing in either set is the oracle's.** The oracle's `qrcode` is three framed squares in the top left, top right and bottom left (each about 10 units wide, the frame about
2 units thick, a 2-unit dot in the centre) and a block of small modules in the lower right; every release of the community set
(`v1.9.32` to `v7.4.47`) has one different `qrcode` (squares 6 units wide with a 2-unit hole, modules between them), and Google's
`qr_code` is a third drawing (thick frames, a chequer of modules). The
closest drawings in the community set are `qrcode_minus`, `qrcode_plus`, `qrcode_edit`, `qrcode_remove` (overlap 0.67 to 0.70). The
community `qrcode` is the correct source under the rule; it will look different from the oracle's. The two corpus files that use `qrcode`
(`business_rule_validation`, `verification`) are affected equally whichever source is chosen.

### 7.2 Tier results

| Tier | Does the icon source change it? | Why |
|---|---|---|
| **T0** | no | the include and the macro call succeed either way |
| **T1** | no | `SvgExtractor` reads `text`, `a`, `rect`, `ellipse`, `circle`, `line`, `polygon`, `polyline`, `path` and ignores `<image>` (and its `href`); the colour sets come from those shapes. Glyph colour is inside the data URI |
| **T2** | no | boxes come from the same shapes; the icon's size and position follow the layout rules, which do not depend on the glyph |
| **T3** | yes, slightly; see below | rasterised |

T3 is tracked, not a gate, but the scorecard records it per file (`t3`, pass at similarity 0.90) and the ratchet includes it, so it
was measured. The three files currently fail T0, so every tier of theirs is false in the baseline.

Method: the oracle's own SVG of each file was rasterised (a) as it is, (b) with every `<image>` replaced by the candidate glyph at the
same `x`, `y`, `width`, `height` as an SVG data URI, tinted black; the comparator's ink F-measure (`Raster.similarity`: ink = distance to
the corner colour above 60, dilated by 2 px) was ported and applied. This is the **upper bound**: it assumes every other thing in our
picture equals the oracle's. Two rasterisers:

| File (scale applied by the comparator) | community `v2.1.19`, librsvg | Google first, librsvg | community, **Batik 1.19** | Google first, **Batik 1.19** |
|---|---|---|---|---|
| `aggregation` (1.0) | 1.0000 | 0.9984 | 0.917 | 0.923 |
| `business_rule_validation` (0.80) | 0.9953 | 0.9950 | 0.954 | 0.956 |
| `verification` (1.0) | 0.9892 | 0.9883 | 0.923 | 0.926 |

- With a rasteriser that draws both sides, the glyph source moves the similarity by at most 0.002, far from the 0.90 line.
- The experiment above used Batik without `batik-codec` and could not read the oracle's PNG data URIs ("URL data in
  unsupported format"), so `Raster.render` falls back to drawing the oracle's picture **without any `<image>`**; our SVG data URIs are
  readable, so our icons are drawn where the oracle's picture has none. That is what the Batik columns measure: 0.917, 0.954, 0.923,
  pass by 0.017 to 0.054 with a perfect layout, and the source of the glyph again moves it by 0.006 or less (Google first is
  slightly higher only because its `key` has less ink). If our `<image>`s were dropped too, the score would be 1.0 on this
  count; with the icons drawn, it is the figures above.
- Corpus T3 now uses `batik-codec` to decode these images and records any decode failure.
  [Decision 1371](../decisions/1371-t3-rasterisation.md).
- Conclusion of the original experiment: **no tier result changes if Google's glyphs are used for the names both sets have.** The owner decision "report rather
  than switch silently" is therefore not triggered. What the owner may want to know: (1) `key`, used 6 times in 3 files, will not look like
  the oracle's key (overlap 0.75 against 0.95); (2) `qrcode` will not look like the oracle's with either source; (3) T3 of these
  files is limited by the comparator not reading PNG `<image>`s, not by the glyph source (section 9, question 4).

## 8. Cases added by this spec

All under `testdata/features/preproc/`, each with `official/` (the PNG icons in the stored SVG are the oracle's drawings). They fail T0
at the time of the spec with the "not supported yet" error, like the existing material cases; none has an expected expansion file. Since [decision 1355](../decisions/1355-material-implementation.md) they pass, and the cases that render have `ours/` snapshots.

| Case | Shows |
|---|---|
| `PRE-11-material-glyph-sets` | 23 icons: the 4 corpus icons, 12 names both sets have (`folder`, `stop`, `label`, `home`, `email` same drawing; `priority_high`, `arrow_left`, `share`, `help`, `group`, `facebook` Google's drawing differs; `key` differs less), 8 community-only names; each label is the name. The generator's self-check against the oracle drawings (section 7.1) |
| `PRE-11-material-names` | names with digits and several underscores, the include in upper and mixed case, the sprite form in one label (two sprites on two lines) |
| `PRE-11-material-macro-forms` | 3, 4, 5 arguments, quoted colour and scale, `#0A0`, 8-digit colour (black), scale 0.25, 4, 0.01, -1 |
| `PRE-11-error-material-hyphen-name` | `<material/key-variant>` |
| `PRE-11-error-material-new-name` | `<material/cog>` (a later community name) |
| `PRE-11-error-material-two-args` | `MA_KEY(Black,2)`: `Syntax Error?` at the call line |
| `PRE-11-error-material-six-args` | six arguments: `No matching function for MA_KEY` at the call line in our renderer |

Existing cases that this spec relies on: `PRE-11-material-corpus-form`, `-scale-colour`, `-sprite-direct`, `-labels`, `-shapes`,
`-stereotype-shown`, `-include-forms`, `PRE-11-archimate-with-material`, `PRE-11-error-material-unknown-icon` (Google spelling `vpn_key`),
`-no-common`, `-macro-case`.

**Work limit (decision [1367](../decisions/1367-review-fixes-core.md)).** One use of an icon costs the sprite work limit what its `<image>` writes: the base64 href (exact, the colour
is always seven characters) plus 96 for the element, over 128 characters per unit. A diagram of more icon uses than the output limit can hold fails with the sprite limit error before
the image is built.

## 9. For the owner

1. **Which names are valid?** The spec reads decision 1348 as "a name is valid when the community set has it; Google supplies the
   drawing when it has the same name" (355 names). The other reading, "any Google name is valid too" (1,815 more names), deviates from
   the oracle and changes `PRE-11-error-material-unknown-icon`. Recommended: the first.
2. **Pin.** `v2.1.19` (MIT, name list within 28 of 2,126 names of the oracle's) instead of `v7.4.47` (Apache-2.0 with the "respective
   licenses" caveat, 189 oracle names missing, 142 rejected names present, `share`/`facebook`/`home_outline` redrawn). Recommended:
   `v2.1.19`. Say if the licence of a 2017 release is a concern; the fallback is `v7.4.47` and every figure in section 7 holds for it.
3. **Brand logos.** The community set includes third-party logos (section 2.1). Bundle them for parity, or leave them out.
4. **T3.** The comparator cannot decode the oracle's PNG `<image>`s (section 7.2), so every file with an icon is scored against a picture
   with no icons. Adding `batik-codec` to the conformance module would make the comparison meaningful; not done here (no build changes).
5. The oracle draws `qrcode` with a drawing that exists in neither set (section 7.1); accepted as a visible difference.

## 10. Not measured

- Google's other styles (`outlined`, `round`, `sharp`, `twotone`): not read; the filled set matches the oracle's flat community drawings best.
- Whether `<$ma_name>` sprites inside notes, class members or other families draw (the corpus uses only description elements).
- Glyph colour with alpha beyond the colour-name forms of section 5; text colour tags in other families.
- Names probed individually: the 355 shared names, the 2,270 names of four releases, 415 names spread over every release, 60 Google-only
  names. The 1,694 names no community release has were sampled (60), not all.

## 11. Probe index (scratch, not committed)

`scratch/m5/material/`: `accept.py` and `tagprobe.py` (oracle acceptance of names by bisecting includes), `compare_overlap.py`,
`metrics.py`, `glyph.py`, `pngio.py` (oracle PNGs against candidate drawings), `tags.py`, `tagnames.py`, `t3sim.py`, `t3batik.py`,
`jt/Rast.java` (the comparator's Batik path), result files `*.json`. Upstream checkouts, outside the repository, never committed:
`../MaterialDesign-SVG` (full history, read through `git archive`/`git show` of tags), `../material-design-icons` (sparse
checkout of `LICENSE`, `README.md`, `src/*/*/materialicons/24px.svg`).
