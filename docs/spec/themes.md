# Spec: built-in themes (`!theme`) and file themes

Status: WP-5.1 spec half. Source of truth is black-box oracle output (PlantUML 1.2026.10, SANDBOX profile, Smetana
layout; `oracle.json` records fonts and OS). Theme sources were never read; every value below was measured from the
SVG. Probes: `testdata/features/themes/THM-01..07` (`case.puml` + `official/`). Each of THM-01..06 holds five diagrams of
the same body: `default` (no theme), `plain`, `spacelab`, `toy`, `vibrant`; a citation such as `THM-01/plain` means
`THM-01-sequence/official/plain.svg`. Related: [defaults.md](defaults.md), [style-blocks.md](style-blocks.md),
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
| State initial / final | `#222` | initial disc `#000`; final ring `#000`, inner disc `#FFF` | THM-04 |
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
