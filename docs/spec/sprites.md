# Sprites: `sprite $name ...` and `<$name>`

Status: measured 2026-12-03 on the pinned oracle (PlantUML 1.2026.10, `!pragma layout smetana`, SANDBOX, macOS, Java 21,
1,447 fonts; see each `oracle.json`). Written for WP-5.3 (features TXT-15, CMP-15, OBJ-05 sprite part). It describes what
the output looks like, not how it is produced. Every number cites a probe as `TXT-15-<slug>/<block>` under
`testdata/features/text/` (source `case.puml`, output `official/<block>.svg`).

Related: [defaults.md](defaults.md) (fonts, line heights), [openiconic.md](openiconic.md) (the other inline icon form),
[description.md](description.md) section 11 (earlier CMP-15 probes), [sequence.md](sequence.md) (round 5, lane L: the
first sprite support), [decision 0130](../decisions/0130-sequence-round-5-lane-l.md),
[decision 1300](../decisions/1300-standard-library-icons-and-scope.md) (why the `jar:archimate` data comes from the
Archimate-PlantUML upstream).

All figures are at the default font (14 px sans-serif, line height 16.488, ascent 13.535, descent 2.953) unless a block
says otherwise. Fill values are written the way the oracle writes them (`#F00`, not `#FF0000`).

## 0. Summary

- A **sprite** is a named picture. Three definition forms exist; two matter here: an inline SVG
  (`sprite $s <svg ...>...</svg>`) and a library name (`sprite $s jar:archimate/<name>`). A third form, pixel sprites
  (`[WxH/16]` data), renders as an embedded PNG and has **no corpus use** (section 9).
- A sprite is used as `<$s>` inside any creole text (labels, names, notes, members, titles, edge labels), and as a
  stereotype `<<$s>>` on description elements.
- **Inline use** (label, note, title...) scales the sprite by `fontSize / 13` (times an optional `scale`), puts its
  **bottom on the bottom of the text line** (baseline + descent), and makes it one unit of width. **Stereotype use**
  draws the sprite at natural size in its own row above the name, centred.
- The sprite's layout box is `ceil(viewBox width) x ceil(viewBox height)`. The width and height attributes of the `<svg>`
  element are ignored when a viewBox exists. The viewBox origin is ignored too.
- Only `path`, `circle` and `ellipse` elements are drawn (as `path`/`ellipse` output elements); `rect`, `polygon`,
  `polyline`, `line`, `text` are not drawn but the box still takes its space. Output coordinates are absolute `M L C A`
  segments, no `Z` (section 3).
- The ArchiMate sprites of `jar:archimate/<name>` are, geometry for geometry, the SVG files of the Archimate-PlantUML
  upstream (section 7); the oracle accepts 8 extra hyphenated aliases.
- No corpus file fails T1 today because of sprites. The 5 `bdat*` files that define `jar:archimate` sprites fail T1
  for a different reason (section 8). Sprite support is needed for fidelity (`diagram-arrows`, stereotype sprites; and
  for hidden `jar:` definitions not to be errors), not for a scorecard number.

## 1. Defining sprites

| Source | Result | Probe |
|---|---|---|
| `sprite $s <svg viewBox="0 0 10 10">...</svg>` on one line | Accepted | svg-label/a-placement |
| Same, the `<svg>` tag and its children spread over several lines | Accepted; the whole text up to `</svg>` is the sprite | define/c-multi-line (and the ELGA corpus) |
| `sprite s <svg ...>` (no `$`) | Same sprite; it is used as `<$s>` (`<s>` is literal text) | define/b-no-dollar |
| Name characters | letters, digits, `_` and `-` (`$a-b` works, used as `<$a-b>`). A `.` in the name is a syntax error (`Syntax Error?`, the line of the definition) | define/e-names; define-dot |
| Sprite names in use | **Case sensitive**: `$MixedCase` is not found as `<$mixedcase>` or `<$MIXEDCASE>`; those tokens are dropped like any undefined name (4.2) | define/e-names |
| Defining a name twice | The later definition wins for **every** use, including uses written before it | define/d-redefinition |
| Use before definition | Works: all definitions are known before the first use | define/a-use-before-definition |
| `sprite $s jar:archimate/<name>` | Library sprite (section 7). Unknown name: error `No such internal sprite: archimate/<name>` on the definition line | archimate; jar-unknown |
| `sprite $s [WxH/16] ...` | Pixel sprite (section 9) | pixel |
| An `<svg>` without width/height and without a complete viewBox | **Crash** of the reference tool (`Cannot find height`, exit 200, no usable image). Seen for: no size at all, only `width`, only `height`, a viewBox with fewer than 4 numbers. We report an error issue; no case is stored because the oracle's output is a stack trace | probe |
| `<svg>` not closed by `</svg>` | Syntax error, the line of the definition (`Syntax Error?`) | probe |

A sprite that is defined but never used changes nothing in the picture (svg-label cases with unused definitions; archimate/a-defined-unused).
Defining a sprite emits no output by itself and never changes canvas size.

## 2. Size of a sprite

All numbers in sprite units (the SVG user unit); `s` is the scale of section 4 (inline) or section 5 (stereotype).

1. **Layout size** `(W, H)`:
   - if the `<svg>` has a `viewBox`: `W = ceil(vbWidth)`, `H = ceil(vbHeight)`, **whatever width/height attributes say**
     (`width="20" height="20" viewBox="0 0 10 10"` is 10 x 10; `width="10mm"` is ignored);
   - else `W = ceil(width)`, `H = ceil(height)` taken from the `width` and `height` attributes with a trailing `px` removed
     (`width="12px" height="14px"` is 12 x 14; a `%` is read as a plain number: `50%` is 50);
   - the two sizes are rounded **up** independently: `10.3 x 10.7` gives `11 x 11` (svg-label/b-sizes B3 and the
     archimate sprites: 19.995 x 19.928 gives 20 x 20; `motivation-driver`, 19.984 x 20.011, gives 20 x 21, so its row is
     one pixel taller, scratch probe of the 61 names).
2. **Drawing** is **not** rounded and not centred in the layout box: the drawn picture is the sprite's own coordinates times
   `s`, placed at the box's top-left. A sprite that is 10.3 wide has its box 11 wide and the picture ends 0.7 s short
   of the right edge (b-sizes B3: picture 11.092 wide in a 11.846 box at `s = 14/13`).
3. The viewBox origin is **not subtracted**: `viewBox="5 5 10 10"` with a path from `5 5` to `15 15` draws the path
   5 s right of and 5 s below the box's top-left, and the box is still 10 x 10 (b-sizes B7; stereotype a-sizes R5).
4. Overflow is not clipped.

## 3. What is drawn, and how

The oracle reads the sprite as SVG and draws a subset. For every drawn shape it writes one element; the unit of
conversion is `p' = M * p * s + (boxLeft, boxTop)` where `M` is the shape's accumulated transform (below) and `s` the
scale.

### 3.1 Elements

| Sprite element | Output | Probe |
|---|---|---|
| `<path d=...>` | one `<path d="..." fill="..."/>`, converted as section 3.2 | svg-shapes/a-elements |
| `<circle cx cy r>` | `<ellipse cx cy rx ry fill=... style="stroke:<fill colour>;stroke-width:0.5;"/>`: **a circle has a 0.5 outline in its own fill colour** (rx = ry = r * s) | svg-shapes (a-elements circ) |
| `<ellipse cx cy rx ry>` | one `<path>`: start at `(cx - rx, cy)`, four `A rx,ry 0 0 1` arcs to `(cx, cy - ry)`, `(cx + rx, cy)`, `(cx, cy + ry)` and back to `(cx - rx, cy)` | a-elements ell |
| `<rect>`, `<polygon>`, `<polyline>`, `<line>` | **not drawn** (no error; the box still takes its space). A `<text>` element **is** drawn by the oracle as a text run (a-elements a7, text `A` at font-size 15); the implementation does not draw it (decision 1315, open). The existing description probe `CMP-15-sprites/a-sprite-def-use` (a `rect` sprite) shows the width reserved and nothing drawn | a-elements |
| `<g>` | not drawn itself; its `transform` and its `fill` apply to the shapes inside (3.3, 3.4) | c-transform; b-paint |
| `<style>`, `class=`, `opacity`, `fill-opacity`, `fill-rule`, `stroke-linecap`, `stroke-dasharray`, ... | ignored (b-paint cls, opac, eo). `fill-rule="evenodd"` is not honoured: a second sub-path is a second contour of one filled path, drawn non-zero | b-paint |
| Several shapes in one sprite | several output elements, in source order | a-elements multi |

### 3.2 Path data

- Input commands: all of `M m L l H h V v C c S s Q q T t A a Z z`; numbers in compact SVG notation (`.5.5`,
  `1.66-1.34`, `-.5`); a command letter may be followed by several parameter sets (extra pairs after `m` are lines);
  `Z`/`z` then `m` starts relative to the sub-path start (d-path-commands).
- Output segments, always absolute, in order:
  - `M x,y` for a move; `L x,y` for `L l H h V v`;
  - `C x1,y1 x2,y2 x,y` for `C c S s`;
  - **`Q`/`T` are written as `C`** with both control points equal to the quadratic control point
    (`Q 6 6 7 5` from `5 5` becomes `C 6,6 6,6 7,5` in sprite units; for `T` the reflected control point is used the same way);
  - `A rx,ry rot large sweep x,y` for `A a` (`rx`, `ry` times `s`; rotation and flags unchanged as `0`/`1`);
  - **`Z` emits nothing**: the sub-path is not closed explicitly, and the next `M` is a new sub-path (d-path-commands/rel).
- Number format: at most three decimals, trailing zeros and a trailing `.` removed (`10`, `26.769`).
- Consecutive sub-paths of one `<path>` stay in one output `d` (`M ... M ...`).
- A malformed path: not probed. (The crash seen for a missing viewBox/height is a size problem, section 1.)

### 3.3 Transforms

`translate(tx [ty])`, `scale(sx [sy])`, `rotate(a [cx cy])`, `matrix(a b c d e f)` are honoured, on `<g>` (nested: inner
inside outer) and on `<path>` itself; the two compose as in SVG (group outside, path inside). Evidence:
c-transform (translate on path and on g, scale 2 on g, rotate 90 about the box centre, matrix, nested translate) and the
ArchiMate files: every one has `translate(-x -y)` on its `<g>` that cancels the Inkscape offset; `technology-material`
has a path-level `translate(0 20.018)` and `technology-equipment` a path-level `rotate(53 ...)`.
`skewX`/`skewY`, `<image>` and `<use>` not probed. Under a rotation the radii of tiny arcs were changed by the oracle (equipment: 0.4 becomes
0.241 for two arcs); ignore, no corpus use.

### 3.4 Paint

Each output element gets a fill, and a stroke when the shape asks for one. Let `ink` be the **text colour** of the
place the sprite is used (section 4.3), or the colour option.

| Sprite shape | Output paint | Probe |
|---|---|---|
| no `fill` | `fill="<ink>"` (default `#000`) | all |
| `fill="#ff0000"`, `fill="red"`, `style="fill:#abcdef"` on the shape | that colour, normalised (`#F00`, `#ABCDEF`) | b-paint |
| `fill="#00ff00"` on the **`<svg>`** root | ignored: `ink` | b-paint svgfill |
| `fill` on an enclosing `<g>` | inherited: used (`#F00`) | e-group-paint e1 |
| `fill="currentColor"` on the **shape** | **`#FFF`** (white). On the root `<svg>` it is ignored, so `ink` is used: the ELGA sprites (root `fill="currentColor"`) are drawn in `ink`. Do not reproduce "currentColor means ink" | b-paint fcc |
| `fill="none"` | `fill="none"` plus, when no stroke is given, `style="stroke:<ink>;stroke-width:0.5;"` | b-paint none |
| `stroke="#0000ff"` (with or without `stroke-width`) | `style="stroke:#00F;stroke-width:W;"` before `fill=`; `W` is `stroke-width * s` when given (`2` becomes `2.154` at 14 px), else `0.5` (not scaled); same for an ellipse written as a path | b-paint stroke; e-group-paint e4, e5 |
| `stroke-width` without a stroke colour | ignored | e-group-paint e6 |
| `<circle fill=... >` | fill as above and `stroke:<same colour>;stroke-width:0.5`; an explicit circle `stroke` gives `stroke:<colour>;stroke-width:W*s` with `fill="none"` when so asked | e-group-paint e2, e3 |

Colour option (section 4.2) replaces `ink`, and also replaces explicit `fill`/`stroke` colours of the shapes (b-paint
`fill-blue`: a red-filled path with `color=blue` is `#0000FE`; stroke likewise; `fcc-blue` is `#0000FE` too). The default
0.5 stroke of a circle follows the colour in effect (`<$circle,color=red>` gives a red fill and `stroke:#F00`).

Colour parsing for the option: `#rgb`, `#rrggbb` are literal and shortened as usual (`#0000ff` is `#00F`; `#112233` is
`#123`); an alpha part (`#ff000080`) is dropped (`#F00`); a CSS/PlantUML colour name is looked up (`red` `#F00`,
`lightblue` `#ADD8E6`, `green` `#008000`, `black` `#000`) **except that `blue` is `#0000FE`** (the creole `<color:blue>`
gives `#00F`; the two paths differ); `transparent` is `fill="none"`; an **unknown name or any unreadable colour is white,
`#FFF`** (svg-label/f-options F11). These are oracle behaviours measured, not designed.

## 4. Inline use `<$name>` in text

### 4.1 Where it works

`<$name>` is recognised in every creole text the oracle renders. Per place, with a sprite drawn (probe
`TXT-15-sprite-families` block):

| Family | Places drawn | Not drawn |
|---|---|---|
| Description (component/usecase/deployment) | element names (agent, rectangle, component, usecase, actor, node, database, cloud), cluster labels (package, rectangle), edge labels, notes | |
| Class | class name, field, method, section label (`-- <$s> sect --`), stereotype line `<<$s>>`, edge label, note, floating note, title, header, footer, caption, legend | |
| Object | name, field value, edge label, note | object stereotype `<<$s>>` (O2 shows its name only) |
| State | state name, `s : description` lines, composite state label, edge label, note | `state s <<$s>>` stereotype |
| Activity (new syntax) | action text, `if` condition, branch label, partition label, note | |
| Activity (legacy `(*) -->`) | action label | |
| Mindmap | node text | |
| Sequence | participant label, message, note (decision 0130) | |

Header and footer text is grey (`#888`): the sprite takes that colour (class a-class header/footer: `fill="#888"`).
Title, caption, legend: `#000`.

### 4.2 Token syntax and options

```
<$name>                 plain
<$name{scale=2}>        brace form
<$name,scale=2>         comma form
<$name,color=red>       colour, comma form (also {color=red})
<$name{scale=2,color=red}>  / <$name,scale=2,color=red>
```

- Scale `n` is a decimal number: `0.5` `2` `2.5` `3` all work; `scale=0` gives a degenerate (zero-size) picture and
  the token still occupies the blank before it; **negative or non-numeric scale leaves the whole token as literal text**
  (g-option-errors G1, G4).
- Any other key (`foo=bar`), two brace groups (`{scale=2}{color=red}`), a blank inside the token (`<$s >`, `< $s>`) is
  **not a sprite token**: it stays literal text, including the `<$`...`>` characters (g-option-errors G2, G3;
  define/f-token-blanks).
- A well-formed token with an **undefined name** (including a wrong-case name) is **dropped silently**: no picture, no
  error. The blank after it is **kept**: `<$nosuch> undefined` draws the word 4.430 right of the line start
  (g-option-errors G6: word at x 340.43 in a box at 326; the plain word G7 starts at box + 10).
- The token is recognised before creole: `<b><$s></b>`, `<u><$s> u</u>`, `**bold** <$s> //it//` all draw the sprite
  (j-creole).

### 4.3 Colour

The sprite is filled with the **text colour in effect where the token is**: the element's font colour
(`skinparam defaultFontColor` gives `#008000` in i-colour-inherit), a surrounding `<color:...>` or `<font color=...>`
(`#00F`, `#F00`), the grey of header/footer. An explicit `color=` option overrides it (section 3.4).
`skinparam <element>StereotypeFontColor` has no effect on a sprite (stereotype sprites are always `#000`, section 5).

### 4.4 Size, scale, position

Let `f` be the font size (px) of the run the token is in (a `<size:N>` run counts), `n` the `scale` option (default 1).

- Scale `s = f / 13 * n`. So 14 px gives `s = 1.0769`; 13 px (notes, edge labels) `s = 1`; 12 px (activity actions)
  `s = 0.923`; `<size:28>` gives 2.154; a 10 x 10 sprite is 10.769 at 14 px, 15.385 at 20 px, 7.692 at 10 px
  (svg-label/a-placement, c-font-size, d-font-size-small, e-size-markup, f-options: `{scale=2}` gives 21.538, `0.5` gives
  5.385, `2.5` gives 26.923).
- The token is one **atom** of width `W * s` (`W` = layout width of section 2; `10.3` wide at 14 px is `11 * 1.0769 = 11.846`).
  No margin is added: `X<$s>Y` has the sprite touching both letters (a-placement A5), `<$s><$s>` two sprites touching
  (A6).
- **Vertical position**: the bottom of the sprite's layout box sits on the **bottom of the line**, which is the baseline
  plus the font's descent (0.2109 f: 2.953 at 14 px, 2.742 at 13 px). Text on the line keeps its normal baseline
  relative to that bottom. Equivalent: sprite top = lineBottom - `H * s`.
- **Line height**: a line that holds text and a sprite is `max(text line height, H * s)` tall; the baseline is
  `lineBottom - descent` (so a sprite taller than the text lifts the baseline). Examples at 14 px: 10-unit sprite
  (10.769) leaves the line at 16.488; a 16-unit sprite (17.231) makes it 17.231 with the baseline at `+14.278`;
  `<size:28>` text with a 10-unit sprite (21.538) is 32.977 (the text's own) and the sprite is bottom aligned (e-size-markup).
- A line holding **only** sprites is exactly `H * s` tall, with no minimum of one text line (h-multiline: a
  sprite-only line is 10.769, the lines around it 16.488). **Blanks beside a sprite count as text** for the line height
  (a-elements a7 `<$s> <$s>` is 16.488 tall, not 10.769); corrected from the first draft by the implementation (decision 1315).
- **Leading** (measured on the sequence corpus, Arial 13 px, leading 0.425 px): the sprite sits a font descent *without
  leading* above the bottom of the line; when the sprite makes the line taller than the text, the leading is added after the
  line only to the position of the following lines, not to the block's height (corpus `patient_journey_overview`).
- **Width of blanks**: a blank before/after a sprite has the normal blank width (4.430 at 14 px; the oracle measures
  it with the line's font, as for any blank).
- **Emitted text**: the blank is emitted as a `<text>` element holding U+00A0 (no `textLength`) only when the blank stands
  **between two sprites** (a-placement A7) or between a sprite and a **differently styled** run (j-creole J1: bold word,
  blank, sprite, blank, italic word); a blank next to a plain word of the same style is not emitted, the word's `x` simply
  includes it (a-placement A2: sprite at 78.5, `X` at 93.699 = 78.5 + 10.769 + 4.430). The word text is emitted without
  its blank.
- **Alignment**: sprite lines are laid out like any other line of the label. Multi-line description labels
  (`agent "A\nB\n<$s>"`) are left aligned, so the sprite line starts at the label's left (h-multiline).
- The entity grows as a text of that height and width would: `agent "<$s> X"` is 43.963 x 36.488 for a 10 x 10 sprite
  (20 + 10.769 + 4.430 + 8.764 wide), `agent "<$s>"` is 30.769 x 30.769.

## 5. Stereotype sprites `<<$name>>`

Evidence: `TXT-15-sprite-stereotype`.

| Rule | Result | Probe |
|---|---|---|
| Where | description elements (rectangle, agent, component, usecase, node ...), cluster stereotypes (package, folder) and the class head (one sample). **Not** drawn for object, state (their boxes show only the name) | stereotype a, g, f; families a, b, c |
| Size | **natural**: scale 1, `W x H` = layout size (section 2). No font-size factor (a 10 x 10 sprite stays 10 x 10 at any font size) | a-sizes; h-font-size, i-font-size-large (10 x 10 at font 10 and 20) |
| Position in an element | its own **row above the name**, `H` high, horizontally **centred**; the row is `H` tall (no extra gap); name rows follow. `rectangle R <<$s>>`: 36.488 + 10 = 46.488 high; the sprite top is at box top + 10, the name baseline at sprite bottom + 13.535 (a-sizes R1: rect 13, sprite y 23, text 46.535) | a-sizes |
| Width | `max(text width, W)` + 20; a sprite wider than the name widens the element (a-sizes R3 `20 x 12` sprite) | a-sizes |
| Option | `<<$s{scale=3}>>` scales (30 x 30); `{scale=2,color=red}` scales and **ignores the colour** (`#000`); `<<$s,scale=3>>` and `<<$s,color=red>>` draw the sprite at natural size and black (options ignored); `<<$s{color=red}>>` alone is **not recognised**: the text `«$s{color=red}»` is shown as a normal stereotype | b-options |
| Colour | always `#000`, whatever `skinparam ...StereotypeFontColor` says | e-colour |
| Several stereotypes | **only the last sprite stereotype** is drawn; plain stereotype labels next to a sprite stereotype are not shown (`<<$s>><<foo>>` and `<<foo>><<$s>>` show the sprite only; `<<$s>><<$t>>` shows `$t` only) | c-several A1-A3 |
| Undefined name `<<$nosuch>>` | nothing drawn, no text, no error, no extra height | c-several A6; d-hide P3 |
| Mixed `<<foo $s>>` | not a sprite stereotype: shown as the plain text `«foo $s»` | c-several A5 |
| `hide stereotype` | hides plain stereotype texts but **not** a sprite stereotype (the corpus `diagram-arrows` relies on this) | d-hide P1/P2 |
| Colour spec after the stereotype (`<<$s>> #lightblue`) | normal fill | c-several A7 |

Class head sample (families/a-class, `class "<$s> Name" as A <<$s>>`): the stereotype sprite is drawn at natural size
at the top of the head (10 x 10 at x 22.765, y 95.51 in the box 6, 87.266), the circled `C` spot is not drawn, and the
name line (`<$s> Name`) follows; the divider line comes 5 below the name line. Not measured further.

## 6. Interaction with the rest

- Titles, headers, footers, captions, legends, notes and edge labels each use their own font size, hence a different `s`
  (notes and edge labels 13 px: 10 x 10 sprite stays 10; header/footer 10 px: 7.692; title 14 px).
- Activity actions are 12 px (9.231) and `if`/branch labels 11 px (8.462) (families/d-activity).
- A sprite is part of the text for wrapping and measurement: it counts its `W * s` in the width of its line.
- Openiconic `<&name>` and sprites can share a line (`<&star> <$s>`); the two kinds of atom follow their own rules
  (openiconic.md).

## 7. `jar:archimate/<name>`

### 7.1 Which sprites

The oracle's `jar:archimate/` set is exactly: the **61** files of the Archimate-PlantUML upstream directory
`dist/plantuml/src/main/resources/sprites/archimate/` (commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e`, v3.2.3) under
the same names without `.svg`, **plus 8 aliases** spelled with hyphens that the upstream directory does not have. All 8
aliases draw exactly the same picture as their target (compared path for path; `physical-distribution-network` is **not**
an alias):

| Alias accepted by the oracle | Same picture as |
|---|---|
| `application-data-object` | `application-dataobject` |
| `physical-equipment` | `technology-equipment` |
| `physical-facility` | `technology-facility` |
| `physical-material` | `technology-material` |
| `strategy-course-of-action` | `strategy-courseofaction` |
| `technology-communication-network` | `technology-communicationnetwork` |
| `technology-distribution-network` | `technology-distributionnetwork` |
| `technology-system-software` | `technology-systemsoftware` |

Names are **case sensitive** and exact: `Business-Process`, `BUSINESS-PROCESS`, `business_process`, `businessprocess`,
`technologysystemsoftware`, `technology-sy-stem-softw-are`, `business-process-`, `archimate/business-process`, and a trailing
`.svg` or `.png` are all `No such internal sprite: archimate/<name>` errors (a trailing extension crashes the tool: "You should
send a mail ..." - treat as an error). Names probed and **absent**: `other-junction`, `other-and-junction`,
`other-or-junction`, `strategy-value-stream`, `implementation-work-package`, `physical-distribution-network`,
`application-data`, `business-business-actor`, `technology-technology-service`. (`strategy-valuestream` and
`implementation-workpackage` exist.)

**`technology-system-software`**, the name the corpus uses and the upstream directory lacks, is **valid**: no error, no
blank, no message. The oracle's picture is the upstream `technology-systemsoftware.svg`. The full list of upstream names
is in `Archimate-PlantUML/.../sprites/archimate/` (61 files); the whole set (names and the alias table above) is the data
an implementation needs.

### 7.2 Geometry and version

For all 61 files the oracle's `d` equals the file's `<path d>` after the conversion of section 3 (group translate applied,
relative to absolute, `Q`/`T` to `C`, `Z` dropped, three decimals): largest difference 0.0005 over every number of 59 files
(the rounding), `technology-material` (path-level translate) 0.0005, and `technology-equipment` identical in every
coordinate except two tiny arcs whose radii the oracle changes under the path-level rotation (section 3.3). The
translate on the `<g>` is what puts the picture at `(0, 0)`: all upstream sprites have a viewBox origin of `0 0`.

So **observed output does not differ from the pinned upstream clone's SVGs**; the oracle's sprites correspond to the same
artwork (60 files at 19.995 x 19.928, `motivation-driver` at 19.984 x 20.011) as v3.2.3 and the only difference is the 8
extra alias names. Nothing about the oracle's ArchiMate library version can be deduced beyond that.

Layout size of an ArchiMate sprite is therefore 20 x 20 (21 high for `motivation-driver`). Used as a stereotype (natural
size) the element has a 20 x 20 picture row: `rectangle R <<$bp>>` is 40 x 56.488. Used inline at 14 px the picture is
21.538 square, so `agent "<$bp> X"` is a 41.538-high box with the picture's top at line top
(archimate/c-label). The `fill` is `#000` and there is no stroke or other attribute
(the upstream `stop-color`, `stroke-linecap`, `stroke-linejoin`, `stroke-dasharray` and `fill-rule` attributes are not
copied). `fill="none"` rects in the files are not drawn.

### 7.3 Corpus names

The corpus uses these 8 distinct names (all valid): `application-process`, `technology-artifact` (WHO
`diagram-arrows`); `business-process`, `application-service`, `business-service`, `application-component`,
`technology-service`, `technology-system-software` (the five `hl7-eu/xshare-ips-plus` `bdat*` files, each identical in
its sprite lines). Probe: archimate/b-stereotype (all eight as stereotype), c-label (all eight inline).

## 8. Corpus

Files that mention sprites (grep of `testdata/corpus/src`, 2026-12-03):

| File | Sprite use | Oracle | Scorecard tiers |
|---|---|---|---|
| `HL7Austria/ELGA-e-Medikation-R4/plantuml/patient_journey_overview` | 2 inline SVG (`document`, `capsule`), 8 `<$x>` uses in message labels (sequence) | draws them | T0-T3 pass (decision 0130) |
| `.../patient_journey` | 2 inline SVG; the only `<$face>` is inside a comment | no sprite drawn | T0-T3 pass |
| `hl7-eu/xshare-ips-plus/.../bdat`, `bdat-a`, `-b`, `-d`, `-t` | 6 `jar:archimate` definitions each (the 5 files are identical in these lines); **no `<$..>` use anywhere** | ok, no sprite in the output | T0 pass, **T1 fail**, T2 pass: see below |
| `WorldHealthOrganization/smart-ig-starter-kit/.../diagram-arrows` | 2 definitions (`$aProcess`, `$tArtifact`); `<<$aProcess>><<behavior>>` on 3 rectangles (Database, FlowsTo, NextActivity), `<<$bProcess>><<behavior>>` on 1 (not defined: nothing drawn), `<<tArtifact>>` (no `$`: plain stereotype, hidden by `hide stereotype`) | oracle says **CLASS** diagram; draws 3 sprites; rectangle height 56.488, sprite at x centre, y box + 10; the picture is the upstream `application-process` path at (left, top) exactly | **not in the scorecard** (see the note) |
| `tewhatuora/fhir-sdhr/.../api-logical-overview` | `$sprite="users"` as an argument of the C4 macros (and `!define` of remote sprite URLs) | **oracle error** `Cannot open URL` at line 26 (the URL/C4 include); no image | not rendered, T0-T3 pass (we report an error too) |

- **The `bdat*` T1 failure is not caused by sprites.** The single issue is `fill colour missing: #ffffcc` on
  `rectangle "Business" as bus <<this >>#Business`: the oracle fills it `#FFC`; our output keeps the default fill `#F1F1F1`
  (and the box is 2 wide). Case `TXT-15-bdat-stereotype-colour`: `<<this >>#Business`, `<<this>>#Business`, `<<this>> #Business` all give the
  Business fill and a `«this»` line. This is a description colour-spec issue (CMP-16), not a sprite. The `jar:archimate`
  definitions themselves already cost nothing: our output has the same four boxes, arrows and links.
- `diagram-arrows` is in no suite today: its manifest type is `component`, the oracle's diagram type is `CLASS`
  (`hide circle` makes it a class diagram), the class suite selects by manifest type and the description suite by oracle
  type. The same gap leaves 51 more corpus diagrams (42 manifest `component` / oracle `CLASS`, 8 `seq` / `CLASS`, 1 `seq` /
  `STATE`, all oracle ok) out of the scorecard. Not a sprite matter; reported to the orchestrator.
- Nothing else in the corpus has `sprite`. So **no scored file fails because of sprites**; sprite work buys fidelity of
  `diagram-arrows`, correct acceptance of the 6 `jar:archimate` definitions (`technology-system-software` must not be an
  error), and the general `<$name>` behaviour for users.

## 9. Pixel sprites (not built)

`sprite $g [2x2/16] {` then rows then `}` is valid and the oracle draws an embedded PNG: an `<image width="2" height="2"
x y xlink:href="data:image/png;base64,..."/>` (pixel size 1:1, not scaled by `f/13`; used inline the image sits 0.154 above
the line bottom, as a stereotype 2 x 2 at the row top). The one-line form `[2x2/16] 0123` is `Cannot read: [2x2/16] 0123`
(same text as the earlier CMP-15/c). No corpus file uses either; **recommendation: do not build pixel sprites** (plan §3:
features nobody uses are not built; treat `sprite ... [WxH/..]` as accepted syntax drawing nothing, or as an error
issue). Case: `TXT-15-sprite-pixel` (blocks a, b).

## 10. What an implementation session needs

Data:

1. The 61 SVGs of `Archimate-PlantUML/dist/plantuml/src/main/resources/sprites/archimate/` bundled **as pre-converted
   resources** (e.g. one TSV/JSON per sprite: `name`, `W`, `H` = the ceil'd layout size, and the paths already converted
   to absolute `M L C A` in sprite units with the group/path transform applied), generated by `tools/stdlib/` (lock file,
   THIRD-PARTY-NOTICES.md updated in the same change: the entry already lists `jar:archimate/...` as planned).
2. The alias table (section 7.1, 8 entries) and the exact-name, case-sensitive lookup.

Behaviour (shared text layer, so all families get it):

3. Sprite store per diagram: inline SVG parse (size rules of section 2: viewBox width/height ceil'd, attribute fallback,
   crash cases are errors), shape conversion (section 3: path with M L H V C S Q T A Z, circle, ellipse, transforms on `g`
   and `path`, `fill`/`stroke`/`style` rules). Existing code to generalise: `org.hl7.fhir.uml.sequence.Sprites` (decision 0130)
   converts paths only, scales to `width` x `height` (should be viewBox), and has a fixed rise of 13.245 above the baseline
   for 13 px text that equals the general rule "bottom at baseline + descent" only for a 16-unit sprite. Move it to the text
   package and apply: scale `f/13 * n`, box `ceil` x `ceil`, bottom on the line bottom, line height `max`, sprite-only line,
   blank handling.
4. Token recogniser: `<$name>`, `<$name{scale=n}>`, `<$name,scale=n>`, `<$name,color=c>`, `{color=c}`, `{scale,color}`,
   `,scale=,color=`; reject (leave literal) negative/non-numeric scale, unknown keys, double braces; drop undefined names.
   The existing `TOKEN` regex only accepts `{...}` and ignores the options.
5. Colour: ink = current text colour; option colour via the colour parser with the `blue` -> `#0000FE` quirk (only when the option **replaces an explicit shape colour**; as ink it stays `#00F`, decision 1315), unknown ->
   `#FFF`, `transparent` -> `none`; the option overrides explicit shape colours; the 0.5 circle stroke stays in its fill colour.
6. Stereotype sprites (description family first, then class head): section 5 rules (natural size, row above the name,
   centred, `{scale}` only, last sprite wins, plain stereotypes suppressed, not drawn for object/state, undefined drops
   silently, `hide stereotype` keeps them).
7. Definition errors: unknown `jar:archimate/<name>` is an error issue on the definition line
   (`Bundled sprite not found: archimate/<name>`); name characters outside `[A-Za-z0-9_]` are a syntax error; an `<svg>` size
   crash is an error issue.
8. Emission details for T1/T2 fidelity: the nbsp text element rule (section 4.4); `<ellipse ... style="stroke:...;stroke-width:0.5;">`
   for circles; per-shape `fill`/`style` attributes in the order `d`, `style`, `fill` (stroke cases) or `d`, `fill`.

Not needed: pixel sprites (section 9), `jar:` libraries other than `archimate`, sprites from URLs/files, `<img:...>`.

Order of work: (a) move/generalise `Sprites` and make the definition accepted in every family parser (`sprite` lines are
already a no-op in the description parser; a `jar:` definition must at least not error for a known name); (b) inline
`<$name>` in every family text path through the shared text layer; (c) stereotype sprites in description; (d) bundle the
ArchiMate resources. Step (a) alone removes any risk for the 6 corpus files; there is no scorecard movement from this spec.

## 11. Probe index

`testdata/features/text/` (oracle `1.2026.10`; blocks named in the cells above):

| Case | Blocks |
|---|---|
| `TXT-15-sprite-svg-label` | a-placement, b-sizes, c-font-size, d-font-size-small, e-size-markup, f-options, g-option-errors, h-multiline, i-colour-inherit, j-creole |
| `TXT-15-sprite-svg-shapes` | a-elements, b-paint, c-transform, d-path-commands |
| `TXT-15-sprite-stereotype` | a-sizes, b-options, c-several, d-hide, e-colour, f-containers, g-component-usecase |
| `TXT-15-sprite-archimate` | a-defined-unused, b-stereotype (8 corpus names), c-label, d-alias-stereotype, e-size-scale, f-redefine-and-alias |
| `TXT-15-sprite-families` | a-class, b-object, c-state, d-activity, e-legacy-activity, f-mindmap, g-sequence, h-component |
| `TXT-15-sprite-define` | a-use-before-definition, b-no-dollar, c-multi-line, d-redefinition, e-names, f-token-blanks |
| `TXT-15-sprite-define-dot` | error: `$a.b` is a syntax error |
| `TXT-15-sprite-jar-unknown` | error (ours `Bundled sprite not found: archimate/no-such-thing`) |
| `TXT-15-sprite-pixel` | a-pixel-block (ok), b-pixel-inline-invalid (ours `Invalid bitmap sprite data: [2x2/16] 0123`) |

These cases live under `text/`. The text suite (`TextSuiteTest`, decision 1315) now scans the `TXT-14` and `TXT-15`
folders: it keeps an `ours/` snapshot of each probe (approve with `-Dconformance.approve`) and enforces the feature score
floors (T0 23, T1 18, T2 20). A family that wants its own gate for a block copies it into
`testdata/features/<family>/` (for example `CMP-15-...`, `OBJ-05-...`) and approves it the same way. The probes not stored (private scratch): size variants of `width`/`height` without viewBox
that crash, `%` sizes, case-folding of library names, the full alias search, the 61-name comparison (quantities in
section 7.2).

## 12. Not measured

- Sprites in the sequence family beyond decision 0130's cases: participant boxes of other shapes, group labels, dividers,
  `autonumber`, teoz.
- Class and object/state **stereotype** sprite geometry beyond the one class-head sample (section 5); sprite inside a
  creole table cell or list item; sprite combined with `<size>` and `scale` together on a note/box wrap.
- `<$name>` in hyperlinks, in `legend` tables, in JSON/YAML/salt/WBS/gantt output.
- `skewX`/`skewY`, `<use>`/`<defs>`/`<symbol>` indirection, inline `style` other than `fill`, `href`, gradients, `clipPath`.
- Alpha colours and gradients in the colour option other than the dropped alpha of section 3.4.
- Exact behaviour of a sprite wider than the available line when text wraps (`maxMessageSize`, `wrapWidth`).
- Class head stereotype sprites under `hide circle`, a sprite wider than the 22 px spot slot, and `<<$s{scale=N}>>` on a
  class (description elements honour it); a linked OpenIconic icon under a custom `hyperlinkColor`; wrapping of icon runs
  (decision 1317).

## 13. Corrections found by the implementation (decision 1315)

- A sprite's `<text>` is drawn by the oracle (3.1); not built.
- Blanks beside a sprite count for the line height (4.4).
- The `blue` quirk applies to the colour option replacing an explicit shape colour, not to ink, and only to the name
  `blue`: a literal `#0000ff` stays `#00F` (3.4; decision 1317).
- Limits (decision 1317): a sprite over 2000 shapes, 100,000 segments, nesting depth or 10,000 units is an error, not a
  truncated drawing; a `sprite` line inside a multi-line note, legend, header, footer, title, caption or `ref` body is text.
- `mindmap` written inside `@startuml` is read by the oracle as an activity-type diagram; ours reports an error (f-mindmap).
- Usecase and node stereotype sprite geometry (g-component-usecase U, N) and the class head's horizontal offsets are
  approximate in the implementation (section 12).
