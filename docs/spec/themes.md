# Spec: built-in themes (`!theme`) and file themes

Status: WP-5.1 spec half. Source of truth is black-box oracle output (PlantUML 1.2026.10, SANDBOX profile, Smetana
layout; `oracle.json` records fonts and OS). Theme sources were never read; every value below was measured from the
SVG. Probes: `testdata/features/themes/THM-01..07` (`case.puml` + `official/`). Each of THM-01..06 holds five diagrams of
the same body: `default` (no theme), `plain`, `spacelab`, `toy`, `vibrant`; a citation such as `THM-01/plain` means
`THM-01-sequence/official/plain.svg`. Sections 10 to 13 were added by the WP-5.8-d spec session on 2026-12-03 (probes THM-08 to THM-10). Related: [defaults.md](defaults.md), [style-blocks.md](style-blocks.md),
[mindmap.md](mindmap.md), decisions 0006, 0060, 0322.

## 1. Corpus usage

| Theme | Files | Diagram families |
|-|-|-|
| `plain` | 23 lines in 21 files | sequence, class/object (ERD, profiles), activity (new and legacy), state, mindmap, use-case / description (layers, workflows), user-journey (`@startuml` body); IG training and MII-PRO |
| `spacelab` | 14 | mindmap only (`create-ig-training/.../tests.plantuml` copies) |
| `toy` | 1 | class (`fhir-gender-harmony`) |
| `vibrant` | 1 | class (`cancer-common`) |
| `ihe-ro from ./themes` | 5 | sequence and description (IHE RO.SMRT); **always an error under the oracle** (section 7) |

`!theme` is a preprocessor-level line: it is accepted anywhere before the first drawing statement and is not a
diagram element. It never produces output of its own.

## 2. How a theme applies (cross-cutting findings)

1. A theme is a layer between the built-in defaults and the document. A **`skinparam` or `<style>` placed after
   `!theme` wins** (THM-07/plainthenskin, plainthenstyle: participant fill `#FFC0CB`, theme outline `#000` width 1 kept).
   A **`skinparam` placed before `!theme` loses** (THM-07/skinthenplain: fill `#FFF`). Implementations must therefore
   apply a theme at the position of the `!theme` line, not as a global base layer.
2. Themes change colours, stroke widths, fonts and (spacelab only) scale. They do not change layout rules (gaps,
   padding) except through text metrics and, for `plain`, the Verdana line height.
3. Elements are changed per kind; a theme need not touch every kind (toy and vibrant leave class boxes alone).
4. Text rendered with `font-family` Verdana is measured by the oracle with the host's Verdana; the JVM fallback gives
   different `textLength` values, so only the T1 content class is promised (decision 0322).
5. An unknown theme name is an error for that diagram only: no image, message `Cannot load theme <name>` at the line
   of the `!theme` (THM-07/unknown). Other diagrams in the same file still render.

## 3. `plain`

Colour and stroke normalisation: everything is white (`#FFF`) with black (`#000`) outlines of width **1**, text black,
and the title becomes 22 px bold. No shadows, no gradients. Default font attribute `font-family="Verdana"` is added on
every `text` (it appears on each element, not on the root `g`). Canvas background stays `#FFFFFF`.

| Element | Default | `plain` | Probe |
|-|-|-|-|
| Font family (all text) | `sans-serif` (inherited) | `Verdana` | all THM-0x/plain |
| Title font size | 14 bold | **22** bold | THM-01..05 |
| Other font sizes | 14 / 13 / 11 | unchanged | THM-01 |
| Sequence participant box, actor head, database | `#E2E2F0`, `#181818` w 0.5 | `#FFF`, `#000` w 1; `rx` 2.5 kept | THM-01 |
| Participant head height | 30.488 | **27.015** (Verdana line height); canvas 171x459 becomes 181x475 | THM-01 |
| Lifeline | `#181818` w 0.5, dash 5,5 | `#000` w 1, dash 5,5 | THM-01 |
| Activation bar | `#FFF`, `#181818` w 1 | `#FFF`, `#000` w 1 | THM-01 |
| Message arrows, heads | `#181818` | `#000`, line w 1, head fill `#000` | THM-01 |
| Sequence note | `#FEFFDD`, w 0.5 | `#FFF`, `#000` w 1 | THM-01 |
| Group frame (`alt`) | `#000` w 1.5 | `#000` w 1 (frame also gets a `#FFF` underlay) | THM-01 |
| Class / interface / enum box | `#F1F1F1`, `#181818` w 0.5 | `#FFF`, `#000` w 1 | THM-02 |
| Class spot circles (C, I, E) | `#ADD1B2` / `#B4A7E5` / `#EB937F`, rx 11 | `#FFF`, `#000`, rx 9 | THM-02 |
| Visibility icons (`+`) | green `#038048` / `#84BE84` | `#000` outline, `#FFF` fill | THM-02 |
| Class relation lines, heads | `#181818` w 0.5 | `#000` w 1 | THM-02 |
| Class note | `#FEFFDD` | `#FFF`, `#000` w 1 | THM-02 |
| Activity action, decision | `#F1F1F1`, `#181818` w 0.5 | `#FFF`, `#000` w 1 | THM-03 |
| Activity arrows, heads | `#181818` | `#000` (width unchanged) | THM-03 |
| Activity start / stop | disc `#222` | disc `#FFF` with `#000` outline; ring `#000` | THM-03 |
| Activity note | `#FEFFDD` | `#FFF`, `#000` w 1 | THM-03 |
| State box | `#F1F1F1`, `#181818` w 0.5 | `#FFF`, `#000` w 1; `rx` 12.5 kept | THM-04 |
| State initial / final | disc `#222`, stroke `#222`; final ring `#222` stroke, inner disc `#222` | initial: ellipse r 10 **fill `#FFF`**, stroke `#000` w 1; final: ring r 11 fill none, stroke `#000` w 1, inner disc r 6 fill `#FFF`, stroke `#000` w 1 (THM-04/plain; corrected 2026-12-03, the earlier row read the outline as the fill) | THM-04 |
| State arrows, heads | `#181818` | `#000` w 1 | THM-04 |
| Description (component, node, use case, actor, rectangle) | `#F1F1F1`, `#181818` w 0.5 | `#FFF`, `#000` w 1 (rectangle container fill `#FFF`) | THM-05 |
| Mindmap node | `#F1F1F1`, `#181818` w 1.5, rx 12.5 | `#FFF`, `#000` w **1**, rx 12.5 kept | THM-06 |
| Mindmap connector | `#181818` w 1 | `#000` w 1 | THM-06 |
| Mindmap canvas | 330x133 for the probe | 291x105 (Verdana metrics) | THM-06 |

## 4. `spacelab`

Only mindmaps use it in the corpus, but it changes every family (THM-01..06 spacelab). It is the one theme that
**scales**: every length, stroke width, dash and font size is the default value times **25/24 = 1.0417** (font 12 -> 12.5,
stroke 1 -> 1.042, 3 -> 3.125, rx 4 -> 4.167, dash 5,5 -> 5.208,5.208), and the root `svg` has **no `background`** in its
`style` (transparent canvas). `width`/`height` attributes keep three decimals (282.292px) while `style` and `viewBox`
are truncated integers (282, 282). Fonts are `'Verdana'` (quoted) at 12.5; text is `#FFF` on element fills, `#EEE` on
mindmap nodes and class members. Fills are vertical linear gradients (`x1=50% y1=0% x2=50% y2=100%`, two stops at 0% and
100%), one `linearGradient` per distinct colour pair, ids random (`g<base36>i<n>`); a fill is `url(#id)`.

| Element | Fill (top -> bottom) | Stroke | Probe |
|-|-|-|-|
| Title | frame `#B8B8B8 -> #999`, stroke `#6B6B6B` w 1.042, rx 4.167; text `#304D6D` 20.833 bold | | THM-01..05 |
| Sequence participant, actor head, database | `#7C9AB9 -> #304D6D` | `#304D6D` w 1.042, rx 4.167; text `#FFF` 12.5 | THM-01 |
| Lifeline | | `#999` w 1.042, dash 5.208 | THM-01 |
| Activation bar | `#6B6B6B -> #6B6B6B` | `#304D6D` w 1.042 | THM-01 |
| Message line | | `#446E9B` w **3.125** (reply: dashed 2.083, w 3.125); head `#446E9B` w 1.042; text `#FFF` | THM-01 |
| Note | `#70B8F7 -> #246BAA` | `#246BAA` w 1.042; text `#FFF` | THM-01/02/03 |
| Group frame | `#B8B8B8 -> #6B6B6B` tab; frame `#446E9B` w 1.042 rx 4.167 | keyword text `#3399F3` bold, guard text `#333` bold | THM-01 |
| Class box | `#7C9AB9 -> #446E9B` (class), fill and stroke both the gradient; `#7C9AB9 -> #304D6D` for other boxes | `#304D6D` | THM-02 |
| Class members text | `#EEE`, size **11.458** | | THM-02 |
| Class spots | C `#E19E4D`/`#945200`, other kinds `#DC4E4D`/`#900100` and `#B8B8B8`/`#6B6B6B`, rx 10.417 | w 1.042 | THM-02 |
| Class relation | | `#446E9B` w 3.125 (dashed 7.292); head w 1.042 | THM-02 |
| Class compartment separators | | `#304D6D` w 1.042 | THM-02 |
| Activity action | `#7C9AB9 -> #304D6D` | `#304D6D` w 1.042 rx 4.167 | THM-03 |
| Activity decision | `#B8B8B8 -> #6B6B6B` | `#6B6B6B` | THM-03 |
| Activity arrows | | `#446E9B` w 3.125; heads w 1.042 | THM-03 |
| Activity start / stop | disc `#3399F3`, rx 10.417 (stop disc rx 10.417, ring rx 11.458) | `#304D6D` | THM-03 |
| State box | transparent body, outline `#304D6D` w 1.042 rx 4.167; title bar path gradient `#7C9AB9 -> #304D6D` | | THM-04 |
| State text | `#FFF`; sizes 11.458 (names, descriptions), 12.5 (labels) | | THM-04 |
| State initial / final | disc `#3399F3`, outline `#304D6D`; final ring `#3399F3` | | THM-04 |
| Description element | `#7C9AB9 -> #304D6D`, `#304D6D` w 1.042 rx 4.167; node text `#EEE`; rectangle container `#B8B8B8 -> #6B6B6B` stroke `#446E9B` w **2.083** | | THM-05 |
| Mindmap node | `#999` flat (no gradient), stroke `#EEE` w 1.042, rx 4.167; text `#EEE` 12.5 | | THM-06 |
| Mindmap connector | | `#446E9B` w 3.125 | THM-06 |
| Mindmap canvas (probe) | 330x133 becomes 376.042x156.25 | | THM-06 |

## 5. `toy`

Changes the **canvas** to `#DDD` (a full-size `rect` with `stroke:none` is emitted first, and the root `style`
background is `#DDDDDD`; mindmap, class, description, activity, state and sequence alike) and recolours connectors and a
few elements. Fonts, sizes and geometry are unchanged. Compartment and separator lines inside class, state and
description boxes keep `#181818` w 0.5 (only connectors change).

| Element | `toy` | Probe |
|-|-|-|
| Canvas | `#DDD`, no other background | THM-01..06 |
| Message / flow / state / relation arrows and heads | `#454645` w 1 (dashed keeps 2,2 or 7,7) | THM-01..05 |
| Sequence participant | fill `#FF6F61`, stroke `#454645` w 1.5, rx 3.5, text `#FFF`; actor head and database use fill `#454645` / `#98DDDE` and text `#454645` | THM-01 |
| Lifeline, group frame | `#454645` (lifeline w 0.5; frame w 1, rx 3.5); group text `#454645` | THM-01 |
| Note | sequence: `#90EE90`, stroke `#454645` w 1; class/activity note text `#454645`; class note `#90EE90` | THM-01..03 |
| Activity start / stop | `#222` disc, rx 6 / 10, ring rx 11, w 1 (as default colours, w 0.5 -> 1) | THM-03 |
| Class / state / description boxes, spots | **unchanged** from default (`#F1F1F1`, `#181818` w 0.5); `rx` 3.5 | THM-02/04/05 |
| Mindmap node | unchanged (`#F1F1F1`, `#181818` w 1.5); connector `#454645` w 1; node `rx` 3.5 (default 12.5) | THM-06 |

## 6. `vibrant`

Canvas stays white. Connectors are `#454645` (`#696969` for group frames and keyword text). Many boxes get a corner
radius of **3.5** (default 2.5 sequence, 12.5 activity/state/mindmap).

| Element | `vibrant` | Probe |
|-|-|-|
| Arrows, heads, relation lines | `#454645` (width unchanged, class/state/activity heads fill `#454645`) | THM-01..05 |
| Sequence participant | fill `#FF6347`, stroke `#454645` w 1.5, rx 3.5, text `#FFF`; database `#0FF`; actor head `#454645` | THM-01 |
| Lifeline, group frame | lifeline `#696969`; frame `#696969` w 1 rx 3.5; keyword `#454645`, guard `#696969` | THM-01 |
| Note | `#7FFFD4`, stroke `#454645` w 1.5, text `#454645` (sequence, class, activity) | THM-01..03 |
| Boxes of class, activity, state, description, mindmap | colours unchanged; `rx` 3.5 | THM-02..06 |
| Activity start/stop, state initial/final | colours unchanged | THM-03/04 |
| Use-case actor | text `#454645`; component `rx` 3.5; container rect stroke `#696969` | THM-05 |

## 7. `!theme <name> from <dir>` (PRE-10)

Under the oracle's SANDBOX profile (what the publisher uses) a theme from a directory **cannot be loaded**: the
diagram gets `Cannot load theme <name> in <dir>`, no image, and the file is recorded as an error at the `!theme` line
(THM-07/filetheme, with a real `puml-theme-mine.puml` next to the case; all 5 IHE RO files and decision 0006). The
implementation should therefore treat `!theme X from <path>` as a **diagram error with that message and never read the
file** (library input is untrusted); this equals the oracle in the publisher's sandbox. The theme file in the corpus
(`IHE/RO.SMRT/.../themes`) carries `<style>` blocks (`root`, `agent`, `sequenceDiagram`) and `!$var` colour constants;
rendering them is out of scope unless the sandbox is ever lifted (see style-blocks.md).

## 8. Gaps (not measured)

(Theme application order, decision 1333: the values of the `ALL` family are written first, then the family's own, so a setting
that competes by position, such as a class font role, lets the family's value win over the all-family default.)

- Per-kind detail is from small probes: no object, json/yaml, wbs, gantt, timing, salt; no usecase actor-stick
  (`:a:`) shapes beyond THM-05; no `legend`, `header`, `footer`, `caption`, swimlane, fork, partition, `repeat`,
  `while`, composite/concurrent state, history, choice, stereotypes, `package`/`namespace`, aggregation/composition
  heads, activation colours for `create`/`destroy`, dividers, delays, `ref`, `box`, `autonumber`.
- `toy` and `vibrant` were measured for the diff only; a few sequence lines (activation bar) were not re-checked.
- Other built-in themes (any not in the corpus) are unmeasured; treat an unknown name as the error in section 2.5.
- Gradient colour pairs (`spacelab`) are copied; the rule that derives the top stop from the base is not modelled.
- `plain` margins (title block, legend) were not measured separately from the Verdana line-height effect.
- Verdana text widths depend on the host fonts (`font_list_hash` in `oracle.json`).

## 9. Added while implementing (WP-5.1, from stored output; decisions 1100 to 1102)

- `plain` mindmap (THM-06/plain, corpus `mindmap-topics`): node margin **5** instead of 10. The first node starts at x = 5,
  the top node at y = 10, siblings are 10 apart vertically and parent to child 40 horizontally; the canvas adds 15 on the
  right and 5 below the last node's margin.
- `spacelab` mindmap (corpus `IG-fhir-annuaire/.../tests`): node **padding 15** before the 25/24 scale (text at 15.625,
  box 10.417 wider and higher than with padding 10); links are `#FD7E14` underlined (default `#00F`).
- `plain` sequence (THM-01/plain): participant heads are text width + 10 and line height + 10 (padding 5 per side instead
  of 7), every shape sits 10 px further right, and the lifeline spacing is that of the default look (not narrowed by the
  smaller heads). Verdana text widths match the host's Verdana exactly.
- Sequence group frame (spacelab, vibrant): the tab keyword and the `[guard]` have separate colours (keyword `#3399F3` /
  `#454645`, guard `#333` / `#696969`).
- An unquoted `Verdana` (plain) is written word by word (one `text` per word and per space, single characters without
  `textLength`); the quoted `'Verdana'` of spacelab is written as whole runs.

## 10. Corpus status of the `!theme` files (2026-12-03, stored output and the probes below)

Which files of the corpus use a theme and fail, and which part of the theme layer they need. "Ours" is the build at
`ff63f8f`. Probes: `testdata/features/themes/THM-08..10`; every row was confirmed by reading the official SVG against ours.

| File (`!theme plain` unless noted) | Family | Fails | Cause |
|---|---|---|---|
| `JohnMoehrke/testMermaid` observation-profiles | description | T1 | the description renderer does not take the theme layer: `node` stays `#F1F1F1` / `#181818`, official `#FFF` / `#000` w 1 (section 11); the blank-run text is the NBSP item of text-nonlatin |
| `eabuenaventura/eab-ph-core` layers, `niccoreyes/ph-core` layers | description | T1, T2 | the same (title 22, Verdana, white boxes), **and** `skinparam packageStyle rectangle` before `skinparam package { FontSize 12 }`: the official packages stay at 14 because the style routes to the `rectangle` group (section 13). Ours draws 12 |
| `medcomdk/dk-medcom-ref-lm` fhir-henvisning-use-cases-claude, block `FHIR_Henvisning_UC_Overview` | description | T1 | title 22 and Verdana missing (theme not applied) |
| same file, block `FHIR_Henvisning_Use_Cases` (a **sequence** diagram with `actor` and `participant`) | sequence | T1 | `== divider ==` fill `#EEE` where plain draws `#FFF`; `skinparam actor` colours keep the theme stroke width 1 (ours 0.5); see section 12 |
| `JohnMoehrke/testMermaid` state-processing | state | T1 | initial `[*]` ellipse is `#FFF` with a `#000` stroke under plain (ours `#222`); also fixed in the section 3 row |
| `JohnMoehrke/testMermaid` sequence-diagram, user-journey-login | sequence | T2 | geometry of `plain`: margins and row heights, section 12 |
| `JohnMoehrke/testMermaid` flowchart-debugging | activity | T2 | not probed in this pass |
| `JohnMoehrke/testMermaid` mindmap-topics | mindmap | T2 | unquoted Verdana is written word by word (decision 1102 gap) |
| `HL7/fhir-gender-harmony` 2023genderharmony (`toy`), `hl7-eu/cancer-common` CancerModel (`vibrant`) | class | T1 | not the theme: `scale N width` and blank-row NBSP |

`spacelab` (14 mindmap files) and the five `ihe-ro from ./themes` files pass or are errors as specified in sections 4 and 7.

## 11. `plain` for every description kind (THM-08-description-plain-kinds)

The probe draws actor, usecase, node, cloud, database, queue, folder, file, artifact, card, frame, component, interface,
package, a `<<Rectangle>>` package, rectangle, links, notes, a free note and a legend, once without a theme and once with
`plain`. The rule is uniform, not per kind:

- Every element fill (`#F1F1F1` boxes, `#FEFFDD` notes, the interface's `#FEFFDD` half circle and
  lollipop) becomes `#FFF`, including the component's two small rectangles, the file's folded corner, the artifact's
  tab and the card.
- The legend frame goes from `#DDD` to fill `none` (the `#000` w 1 stroke is kept).
- Every stroke becomes `#000` with width **1** (default 0.5); package outlines go from 1.5 to 1; the package fill goes
  from `none` to `#FFF`; arrow heads (`#181818` polygons) become `#000`.
- Corner radii, shapes and sizes are kept, except that Verdana changes text widths (an ellipse around `UC` is 17.605 wide
  against 17.148). The title is 22 bold, every other text keeps its size; family Verdana on every text.
- The `<<Rectangle>>` package stereotype text still prints `«Rectangle»` in plain.

So the implementation does not need a table per shape: map the default look's fill, stroke colour and stroke width
once. A `skinparam` written after `!theme` still wins for colours, but not for the stroke width: with
`skinparam actor { BorderColor #4B3F8A }` the actor keeps the theme's width 1 (THM-10/plain-actor-skin).

## 12. `plain` for sequence constructs and geometry (THM-10-sequence-plain-kinds, 2026-12-03)

Beyond THM-01 (participant, actor, database, activation, arrows, note, group), measured against the default look:

| Construct | default | `plain` |
|---|---|---|
| `control`, `entity`, `boundary`, `queue`, `collections` heads | `#E2E2F0`, `#181818` w 0.5 | `#FFF`, `#000` w 1 |
| `== divider ==` | `#EEE` rects (strokes `#EEE` w 1 and `#000` w 2) | `#FFF` rects (strokes `#FFF` w 1 and `#000` w 1), the two thin lines `#000` w 0.5 |
| `ref over` | frame `#000` w 1.5, header `#EEE` | frame `#000` w 1, header `#FFF` |
| `box "x" #E3F2FD` | `#E3F2FD`, `#181818` w 0.5 | explicit colour kept, stroke `#000` w 1; without a colour `#DDD` becomes `#FFF` |
| `hnote`, `rnote` | `#FEFFDD`, `#181818` w 0.5 | `#FFF`, `#000` w 1 |
| `legend` | frame `#DDD`, `#000` w 1 | frame fill **`none`**, `#000` w 1 |
| `group` / `loop` tab | `#EEE` path, `#000` w 1.5 frame | `#FFF` path, `#000` w 1 frame |
| `create`, `destroy` | `#A80036` w 2 | `#000` w 1 |

Geometry of a plain sequence diagram (official, one `participant A, B` with `A -> B: m1`, one-line labels). All numbers
are SVG units; "default" is the same source without a theme:

| Quantity | default | `plain` |
|---|---:|---:|
| Left and right canvas margin (first head x; canvas minus the last head's right edge, plus 0.8 text pad) | 10 | **20** |
| Top margin (head y) | 10 | **15** |
| Bottom margin (canvas minus the tail's bottom) | 11.7 | **16.2** |
| Head height | 30.488 | 27.015 |
| First message line below the head's bottom | 30.3 | **35.8** |
| Pitch of consecutive one-line messages | 29.3 | **29.8** |
| Pitch without labels | 14 | 14 |
| Self message: second line 13 below the first | 13 | 13 |
| Title: head y with a one-line title | 47.5 | **62.7** (title 22 bold) |
| Distance between the left edges of two heads (A, B) | 45.2 | **49.6** (heads 19.6 wide) |

The whole diagram is the default one shifted by (+10, +5) and with taller rows, so the T2 failures of
`JohnMoehrke` sequence-diagram (canvas 264x174 against our 250x146) and user-journey-login are these three effects: right
margin 20 (ours 10), top margin 15 (ours 10), message rows 35.8 / 29.8 (ours 26.8 / 25.8). Decision 1102's "shapes sit 10 px
further right" holds; the right margin and the vertical numbers were missing.

How it is built (decision 1333): the lifeline gap below a head is 5 and the head padding (-2) applies to the head boxes only,
not to message rows (the pitch is label height + 14); the body is translated by (+10, +5), the right margin is the last head's
right edge + 10 + 10, extra height 10, and the canvas is `floor(natural) + 1`. The `== divider ==` keeps its x at 10 in the official
output, while a global translate moves ours (open, one probe).

## 13. `skinparam packageStyle X` selects the shape's skinparam group (THM-09-package-style-group, 2026-12-03)

Applies to **description** diagrams (a `package` that holds `rectangle`, `node`, `component`, ...). In a **class**
diagram (a package that holds only classes) `packageStyle rectangle` keeps reading the `package` group (stroke `#008000`
1.5, font 12 when so set; class.md section 5; i-class-diagram-rectangle-style).

For `packageStyle` in {`rectangle`, `frame`, `node`, `cloud`, `database`, `card`} the package is drawn as that shape
and its look comes from the shape's group, not from `package*`:

| Property | Rule (probe) |
|---|---|
| Font size, font colour | **only** from `<shape>FontSize` / `<shape>FontColor` (a, b). `packageFontSize 12` is ignored: the title and the `«Layer»` stereotype stay 14 |
| Border thickness | **only** from `<shape>BorderThickness`; `packageBorderThickness` is ignored (b-only-package-*: width 1) |
| Background colour, border colour | the shape's value, else the `package` value, else the default (b: `packageBackgroundColor pink` and `packageBorderColor green` apply; with both set the shape wins, a) |
| Stereotype-scoped (`<<L>>`) | the same, scoped on either group (e, f) |
| Block form `skinparam rectangle { ... }` | the same as the flat form (d) |

Defaults with no skinparam (l-default-*): stroke `#181818` width **1**, fill none, text 14 `#000`, for all six; `rx` 2.5 for
rectangle, frame and card (`node` is a polygon, `cloud` and `database` are paths). The default folder style keeps
`#000` w 1.5. Styles other than the six (`folder`, `component`, `file`, `hexagon`, `label`, `queue`, `stack`, `collection`)
draw the folder look and read the `package*` group. A `<<Rectangle>>` **stereotype** on the package does not route: the
font stays that of `packageFontSize` (j). Package size follows the text size, so the 12-versus-14 difference moves the
packages of a `layers` diagram: with `plain`, `packageStyle rectangle` and `package { FontSize 12 }` the oracle's package
titles are 14 (k-plain-layers-like).

Ours reads `package*` for every style, so a description diagram with `packageStyle rectangle` draws stroke `#000` w 1.5
where the oracle draws `#181818` w 1 (25 corpus files set `packageStyle`, all `rectangle`; the ones that hold shapes
rather than only classes are affected).



## 14. Legend frame by theme (THM-11-legend-frame; 2026-12-03)

The frame of a `legend` block is a `rect` whose fill, stroke and radius come from the theme and skinparams, **not** from the
note rules of the entity palette. Measured for one class `A` and `legend LEG` (a class diagram, default font 14):

| Block | Legend `rect` fill | Stroke / width | `rx` | Canvas background |
|---|---|---|---|---|
| a default | `#DDD` | `#000` 1 | 7.5 | `#FFFFFF` |
| b `!theme vibrant` | **none** | `#000` 1 | 3.5 | `#FFFFFF` |
| c `!theme plain` | **none** | `#000` 1 | 7.5 | `#FFFFFF` (the class box is `#FFF`, rx 2.5) |
| d `!theme toy` | **none** | `#000` 1 | 3.5 | `#DDDDDD` |
| e `!theme spacelab` | `#999` | `#6B6B6B` 1.042 (scale 1.042) | 4.167 | none written |
| f `skinparam backgroundColor #FFFFFF` | `#DDD` | `#000` 1 | 7.5 | `#FFFFFF` |
| g `skinparam backgroundColor #EEEEFF` | `#DDD` | `#000` 1 | 7.5 | `#EEEEFF` (the legend keeps `#DDD`) |
| h `skinparam roundCorner 4` | `#DDD` | `#000` 1 | 2 | |
| i `skinparam legendBackgroundColor #FFFFCC` | `#FFC` | `#000` 1 | 7.5 | |
| j `skinparam defaultFontName Arial` | `#DDD`, 38.014 x 26.099 | `#000` 1 | 7.5 | |
| k `allowmixing` + `componentStyle uml2` | `#DDD` | `#000` 1 | 7.5 | |

So `vibrant`, `plain` and `toy` take the legend fill **away** (`fill="none"`; the radius is 3.5 under vibrant and toy, 7.5 under plain), `spacelab` colours it `#999`; the legend text is not affected. The legend is 35.17 wide and 26.488 high around one
14 px line `LEG` (the same as the default); `roundCorner N` sets `rx = N / 2` here as for the other shapes.
Corpus: `hl7-eu/cancer-common` `CancerModel` (`!theme vibrant`): the legend fill is the only T1 difference (official `none`, ours
`#DDD`). The earlier row of section 10 that blamed `scale N width` and the blank-row NBSP for it is wrong for this file; for
`2023genderharmony` (`toy`) the causes are in class.md section 15.6 and the scale coupling of graph-layout.md section 18.

## 15. `!theme plain` and the heads of plain actors (THM-12-plain-actor-heads, 2026-12-04; decision [1362](../decisions/1362-spec-round-3b.md))

Probe `THM-12-plain-actor-heads` (15 images, a default-theme control for each). Answers request 9 (`medcomdk/fhir-henvisning-use-cases-claude`, 18 differences of 3.5 to 8.8 px).

**Rule T1 (pinned on the 8 paired images): the margins of section 12 (left/right 20, top 15, row pitch) belong to the participant rectangle; an `actor` head under `plain` is the default head with a small offset.**
Measured, `plain` against default, same source:

| Diagram | default canvas, head centres | `plain` canvas, head centres |
|---|---|---|
| two actors `H -> S` (`two-actors`) | 85 x 221, cx 23.5, 60.5 (step 37) | **87 x 224**, cx **24**, **62** (step 38) |
| one actor, self message (`actor-only`) | 84 x 234, cx 23.5 | 85 x 237, cx 24 |
| two participants (`part-only`) | 76 x 131, rect x 10, y 10 | **111 x 144**, rect x **20**, y **15** (margin 20/15, section 12) |
| actor `H` then participant `S` (`actor-part`) | 79 x 221, S rect 47 | **98 x 224**, S rect 58 (+11) |

So an actor does **not** move by (+10, +5): its first centre is +0.5, the step to the next head +1, the lifelines +0.5 (rect x 20.5 against 20), the head ellipse +1.53 lower (y 88.015 against 86.488) and the canvas +3 taller (237 against 234). The causes are two: the label of a plain diagram carries `font-family="Verdana"`
(the label of an actor `H` is 0.2 wider, which makes the step +1 and the centre +0.5), and the line height of that font is 1.5 larger. A participant rectangle sitting beside an actor takes the +10 of its own left margin (S at 58 against 47, +11 with the actor's +1).
A note over an actor keeps the default offset from the lifeline (`plain-note-over-actor`); title above an actor adds the title height in both themes (`*-title-actor`); labels of one and four letters (`*-label-a`, `*-label-abcd`) follow the same offsets.

**Our need:** in a plain diagram, apply the participant margin (20/15, section 12) to participant-style rectangles only, not to the actor figure; measure the actor label in the plain font. Gains: `fhir-henvisning-use-cases-claude` (1 file; its 18 differences are the participant spacing next to plain actors), and possibly the two MII `Workflow_Capability` files (same shape, not run).
Status: pinned for the offsets above (one font, eight images); partial for other label lengths (the Verdana width is a font measurement, not a rule).

**Implemented (decision [1364](../decisions/1364-non-graph-rules-implementation.md), `Placed.Head.flat`, `plain.properties` `themeactorpadding`):** model derived from the probe: a plain **participant** box has a 10 side margin and a 5 top and bottom margin (a slot of `w + 20` by `h + 10`), a **stick figure** none but a padding of 0.5 (minimum width 28, height +1, figure +0.5, head label +1; a border of 1); the lifelines of two participants are `(s1 + s2) / 2 + 10` apart with `s` the slot width (so 20 more than the boxes alone), figure and participant 10 more, two figures 0 more; a tail figure starts at the lifeline end (no 5 gap) and the canvas is 5 shorter below it. All 15 images of `THM-12-plain-actor-heads` pass T1 and T2 (the message text baseline differs by 0.012 and the title-actor lifeline by 0.2: font measures). The other participant shapes (boundary, control, entity, database, queue, collections) keep the old spacing: not probed with a margin (`THM-01` plain: DB right edge canvas 3 px wider than the oracle's). 0 corpus files gained: `fhir-henvisning-use-cases-claude` is a description diagram, not a plain sequence.
