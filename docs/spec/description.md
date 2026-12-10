# Description diagrams: component, deployment, use case

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX profile, SVG
without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-4.1. This describes what the output looks like
and what input the oracle accepts, not how it is produced. Clean-room: every statement comes from probes we wrote
(`testdata/features/description/`), from the corpus, and from the public language documentation used only as a list of
feature names. No PlantUML, Smetana or Graphviz source, jar or issue text was consulted.

Related: [defaults.md](defaults.md) (palette, fonts, canvas, section 7 brief), [oracle-svg-structure.md](oracle-svg-structure.md)
(markers), [sequence.md](sequence.md) (same method; Creole, notes, furniture). The positions of nodes and the routes of
edges come from the layered layout; that is the subject of the planned `graph-layout.md` (WP-3.1). This document gives the
*sizes* of everything, the *drawing* of everything, the observable layout constants, and the exact rules wherever a rule
could be fitted. Where an outcome belongs to the layout engine it says so.

Family and scope: the oracle writes `data-diagram-type="DESCRIPTION"` for 248 corpus files. The survey called 254
"component", 28 "usecase" and some "unknown" (ADR 0006); by the oracle's own type the description family is the set
below. Corpus counts (files that contain the keyword, from the 248): `agent` 116, `skinparam` 103, `rectangle` 74, `title`
63, `left to right direction` 46, `usecase` 37, `hide` 31, `actor` 28, `package` 23, `note` 22, `component` 19, `cloud` 17,
`card` 15, `database` 9, `node` 9, `artifact` 8, `storage` 7, `together` 7, `file` 5, `sprite` 5, `folder` 2, `frame` 2,
`collections` 2, `control` 2, `person`/`hexagon`/`circle` 1 each. Arrow words: `-->` 776 uses, `*--` 219, `-down->` 100,
`-[hidden]down->` 84, `-right->` 64, `-up->` 60, `-[dotted]->` 42, `o--` 36. Shorthands: `[x]` 126 lines, `(x)` 44, `:x:` 16.
No corpus file uses `port`, `portin`, `portout`, `allowmixing` in a description diagram (22 `allowmixing` files are drawn as class
diagrams, section 12), `archimate` as a keyword, or `interface` as a keyword other than a handful.

## 0. Conventions

- Lengths are SVG user units, absolute, as in the oracle output. `tw` is the width of the widest line of the name text
  (the oracle's `textLength`; a single glyph carries no `textLength`, its width is taken from defaults.md section 2: `A` 9.659,
  `B` 8.053 ...). `n` is the number of lines of the name block (a stereotype line counts as a line). `L` is the 14 px line pitch,
  **16.488** (16.4883). The first baseline of a 14 px text sits 13.535 below the top of its line box, the descent below the last
  baseline is 2.953.
- A probe is cited as `CMP-nn/image`: folder `testdata/features/description/CMP-nn-<slug>/`, source `case.puml` (one `@startuml <image>`
  block per variant), output `official/<image>.svg`. Blocks the oracle rejects have no SVG; `official/oracle.json` lists the error.
  These are deliberate cases: our parser must fail on them too. The folder index is in section 14.
- "Exact" means every probe checked agrees to within 0.01 (the oracle prints three decimals). Other fits state a residual.
- "Entity bbox" is the bounding box of everything an entity group draws except its label when the label sits outside the shape.
- Numbers that depend on text width are for the probe machine's sans-serif (defaults.md section 2).
- Fill `#F1F1F1`, outline `#181818` width 0.5 for element shapes; containers (clusters) are `fill="none"` and outline width 1 (1.5 for
  tabbed kinds, section 5.2); link width 1; note fill `#FEFFDD` (defaults.md section 1).

## 1. Which diagram type the input is

The input carries no kind marker. The oracle decides from the statements (probes CMP-19):

| Source | Result | Probe |
|---|---|---|
| `agent`, `rectangle`, `node`, `cloud`, `component`, `card`, `artifact`, ... then anything | DESCRIPTION | CMP-19/a, m |
| `actor A` then `agent B` | DESCRIPTION | CMP-19/b |
| `(U1)` first, `[C1]` first, `:Act:` first | DESCRIPTION | CMP-19/c, d, e |
| `interface I` / `database D` / `queue Q` / `collections Co` / `boundary Bo` / `circle Ci` first, followed by `agent B` | DESCRIPTION | CMP-19/f-k |
| `"Do it" as (doit)` | DESCRIPTION (use case) | CMP-19/n |
| `[A] --> [B]`, `(A) --> (B)`, `:A: --> :B:` only | DESCRIPTION | CMP-19/p, q, r |
| `A --> B` only; `"A b" --> "C d"` only | SEQUENCE | CMP-19/o, z |
| `actor A`, `actor B`, `A --> B` (no other description statement) | SEQUENCE | CMP-06/h |
| One lone element of `actor`, `boundary`, `control`, `entity`, `database`, `collections`, `queue` (`database S` and nothing else) | SEQUENCE | CMP-19/zz-lone-actor, -boundary, -control, -entity, -database, -collections, -queue |
| One lone `interface S` or `circle S` | CLASS | CMP-19/zz-lone-interface, -circle |
| One lone `agent`, `rectangle`, `component`, `usecase`, `person`, `label`, `hexagon`, `node`, `package`, `cloud`, `card`, `storage`, `artifact`, `file`, `folder`, `frame`, `stack` | DESCRIPTION | CMP-19/zz-lone-* |
| `class K`, `object`, `interface` or `enum` **first**, then description keywords | CLASS (needs `allowmixing`, section 12) | CMP-18/a, CMP-19/u |
| `title` / `legend` / `footer` / `scale` / `hide ...` before or after the first element | no effect on the decision | CMP-19/w, x, y |

The implementation rule: a diagram is a description diagram when it contains at least one statement only a description diagram
has (`agent`, `rectangle`, `node`, `cloud`, `component`, `card`, `artifact`, `storage`, `folder`, `frame`, `file`, `person`, `stack`,
`hexagon`, `usecase`, `package`, `[x]`, `(x)`, `:x:`, `port`, `together`, ...). A diagram made only of the keywords that sequence
also has (`actor`, `boundary`, `control`, `entity`, `database`, `collections`, `queue`) or only of bare links is a sequence diagram. The
decision for the remaining mixes is in section 12 and the gaps list (section 13).

### 1.1 Errors the oracle reports

`oracle.json` gives the 1-based file line of the offending statement. No image is written for that block.

| Message | Cause (probe) |
|---|---|
| `Syntax Error?` | `agent ""` (CMP-01/h); `agent my-svc` with an unquoted hyphen (CMP-01/i); `A : text` description line under an agent (CMP-01/f); `agent B : text` as first statement (CMP-01/f2); `rectangle C : text` (CMP-02/h); `collections`, `person`, `agent`, `namespace`, `label` used as a container with `{ }` (CMP-05/k, o, r, s, t); `A -(- I` (CMP-10/t); `archimate "Name" as bp <<stereo>>` (alias before the stereotype is accepted only in the order `"Name" <<stereo>> as bp`, CMP-16/a); `class K` after a leading `rectangle R` (CMP-19/l); `class C` after `actor`s (CMP-19/s); `state S` after agents (CMP-19/t) |
| `This element (A) is already defined` | `agent A`, `rectangle A`, `component A` in one diagram (CMP-01/m) |
| `Port can only be used inside an element and not at the root` | `port p` outside a container (CMP-09/e) |
| `Cannot read: [8x4/16z] ...` | a `sprite` body that is not valid data (CMP-15/b, c); the valid inline SVG sprite of CMP-15/a is accepted |
| `Use 'allowmixing' if you want to mix classes and other UML elements` | `class C` then `component K` (CMP-18/b), `class C` then `agent A` (CMP-19/u) |
| `No such color` | `#Data` after a rectangle (CMP-16/e); the colour names that do work are in section 12.2 |

Not errors: an undeclared name in a link line after at least one declaration (it is created, section 7.7); unknown stereotypes; `hide stereotype`;
a second container with the same title as an element in another scope (alias scoping is by qualified name, `P.A`).

## 2. Declaration syntax

Keywords are case-insensitive; names are case-sensitive. One statement per line. All the keywords below declare an *element*
with the same grammar: `keyword [name | "label" as alias | alias as "label"] [<<stereotype>>]* [#colour] [{ body }]`.

### 2.0 Word-by-word labels under `plain`

Under the `plain` theme an unquoted `Verdana` description label is written word by word: one `text` per word, an NBSP `text` per
space, and no `textLength` on a space or a single character (use-case labels are not split). The banner of
`skinparam handwritten` uses NBSP for its blanks too (decision 1333).

### 2.1 Element keywords in use

| Keyword | Shape (section 4) | Can contain `{ }` | Corpus files |
|---|---|---|---|
| `agent` | rectangle | no | 116 |
| `rectangle` | rectangle | yes | 74 |
| `usecase`, `(x)` | ellipse | no | 37 |
| `actor`, `:x:` | stick figure | no | 28 |
| `package` | folder-tab outline | yes | 23 |
| `component`, `[x]` | rectangle with plug | yes | 19 |
| `cloud` | irregular cloud | yes | 17 |
| `card` | rectangle, thin | yes | 15 |
| `database` | cylinder | yes | 9 |
| `node` | 3-D box | yes | 9 |
| `artifact` | rectangle with page icon | yes | 8 |
| `storage` | rounded rectangle | yes | 7 |
| `file` | page with folded corner | yes | 5 |
| `folder` | folder | yes | 2 |
| `frame` | rectangle with tab | yes | 2 |
| `collections` | two overlaid rectangles | no | 2 |
| `control`, `person`, `hexagon`, `circle` | see section 4 | `person`, `collections`, `agent`, `label`, `namespace` cannot contain | 1-2 |
| `queue`, `stack`, `action`, `process` | section 4 | yes | 0 (probed) |
| `interface`, `()` | circle r=8 | no | 3, ~6 |
| `boundary`, `entity`, `label`, `port`, `portin`, `portout` | section 4 / 6 | no | 0 (probed) |

`diamond` and `business` are rejected as element keywords (exploration probes, not stored). `class`, `abstract`, `enum`, `interface` (as a class),
`object`, `map`, `annotation`, `struct`, `exception`, `metaclass`, `protocol`, `stereotype` start a CLASS diagram when they come first;
`clock`, `binary`, `concise`, `robust` a TIMING diagram.

### 2.2 Names, aliases, labels (CMP-01/b, k, CMP-04, CMP-07/f)

- `agent Unquoted`: the name is the label. Unquoted names accept letters, digits, `_`, `.`; a hyphen needs quotes (`agent my-svc` is
  `Syntax Error?`, CMP-01/i). `agent "Plain Quoted"` has the label and the identity `Plain Quoted`.
- `agent "Quoted Alias" as qa` and `agent ua as "Alias First"` both show the quoted text and are addressed as `qa` / `ua`.
- A label is Creole (bold, italic, underline, strike, `<b>`, `<i>`, `<u>`, `<color:..>`, `<sup>`, `<sub>`, `\n`), drawn as in sequence.md
  section 9 (CMP-01/l): runs of one line are separate `text` elements with their own x; a space between styled runs is its own run.
  `\n` makes a line break. A blank line (`\n\n`) is a line of 16.488 height.
- Characters other than letters and digits are fine inside quotes (`"A & B <x>"`, `"a/b.c:d"`, non-ASCII; CMP-01/k).
- `[Comp A]` declares a component named `Comp A`; `[Comp B] as cb`; `[Two\nLines] as t2`. A bracket body does not need quotes. Within a link line the
  bracket form refers to the element by its name or alias (CMP-03/d). `(Alone)`, `(Wide Use Case Name) as w`, `(Two\nLines) as t` declare use cases
  (CMP-07/b). `:Alone:`, `:Wide Actor Name: as w` declare actors (CMP-06/b).
- `"Generate a report" as (create)` declares a use case with label `Generate a report` and alias `create` (CMP-07/f; 9 corpus files, ADR 0006).
  `"X" as (y)` is the quoted-label form of the use case shorthand. The same form for actors (`"X" as :y:`) was not probed.
- A second element of the same name in the same scope is an error (`Duplicate element declaration for 'A'`). The same name in a
  different container is a different element, `P.A` (CMP-05/zf).
- An element keyword spelled with a trailing `/` (`actor/ "Biz" as b`, `usecase/ "Biz" as b`, `:Biz2:/ as b2`, `(Biz2)/ as b2`) is the
  *business* variant (section 4.7).

### 2.3 Stereotypes, colours, URLs, bodies

- `<<svc>>` after the name adds an italic 14 px `«svc»` line **above** the name (guillemets are part of the text), centred over the
  name block. Several stereotypes are several lines in order (CMP-01/c). The box grows by one line per stereotype and by 2 in width
  (`w = max(tw, tw_stereo) + 22` for an agent, one unit more each side than without: CMP-01/c, CMP-02/b, CMP-03/e: dw 42 for uml2 component, 27 for uml1;
  exact on 11 probes). `hide stereotype` suppresses the lines and the growth (CMP-17/t).
- A colour `#name` / `#rgb` / `#rrggbb` after the name sets the fill (`#pink` becomes `#FFC0CB`, `#lightblue` `#ADD8E6`, `#FF0000` `#F00`).
  Forms: `#fill;line:colour;text:colour` (`#lightblue;line:red;text:blue` gives fill `#ADD8E6`, stroke `#F00`; the text colour is applied as `fill` on the `text` elements
  only when different from `#000`), `#fill/fill2` gradient (`linearGradient` x1=0% y1=0% x2=100% y2=100%, `url(#id)` with a random id, as in sequence.md 2.3),
  `#line:green;back:yellow` (stroke `#008000`, fill `#FF0`), `#line.dashed;line:blue` (stroke `#00F`, width 1, `stroke-dasharray:7,7`), `#line.bold` (stroke width 2)
  (CMP-01/d). Not the sequence rule: `line.dashed` and `line.bold` are accepted here. Unknown colour names are `No such color`. On a container
  the colour fills the whole cluster body (CMP-05/ze, `fill="#FFC0CB"` on the outline path or polygon).
- `[[url]]`, `[[url{tooltip} label]]` after the element wraps the whole entity group in an `a` element (`target="_top"`, `xlink:href`, `title` = tooltip or url).
  The visible text stays the name (CMP-01/g).
- `agent A [` ... `]` with the closing bracket alone on its line is a multi-line body, Creole (`=Title` is a bold line 4 px larger, `----` a rule across
  the box, stroke width 1 at box.x+1 .. box.x+w-1), lines left-aligned, box `w = widest + 20`, `h = sum + 20` (CMP-01/e: 145.241 x 52.977; the `=Title` case 121.698 x 65.688, title 18 px 700, rule at y +31.199).
- `A : text` lines (state-style descriptions) are `Syntax Error?` in description diagrams (CMP-01/f).
- `skinparam`, `hide`, `show`, `title`, `legend`, `scale`, `left to right direction`, `top to bottom direction`, `!pragma`, `!include`, comments, `allowmixing` are
  statements that may occur anywhere (section 9; furniture in defaults.md section 5).

## 3. Geometry conventions of the element table

All numbers are for one element drawn alone; its place on the canvas comes from the layout. `x`, `y` are relative to the entity bbox top left.
Text is left-aligned inside its block unless `defaultTextAlignment` says otherwise (section 9.1); the block of name lines is placed as a
unit (all lines start at the same x). First baseline `ty` = `pad_top + 13.535`; successive lines add `L`. Heights are `h = n L + c`.

## 4. Element shapes (CMP-01 to CMP-08)

Probes `CMP-04/a..y` draw every kind with five labels (`A`, `Medium`, `Longer label right here`, `Two\nLines`, `Three\nshort\nlines`); `CMP-01/a`, `CMP-02/a`,
`CMP-03/a-c` repeat that for agent, rectangle and the three component styles.

### 4.1 Boxed kinds: exact sizes

| Kind | w | h (n lines) | text x | first baseline | Residual |
|---|---|---|---|---|---|
| `agent`, `rectangle` | `tw + 20` | `nL + 20` | 10 | 23.535 | exact (15 labels) |
| `card` | `tw + 20` | `nL + 6` | 10 | 16.535 | exact |
| `storage` | `tw + 20` | `nL + 20` | 10 | 23.535 | exact |
| `file` | `tw + 20` | `nL + 20` | 10 | 23.535 | exact |
| `artifact` | `tw + 30` | `nL + 23` | 10 | 26.535 | exact |
| `database` | `tw + 20` | `nL + 29` | 10 | 37.535 | exact |
| `queue` | `tw + 20` | `nL + 10` | 5 | 18.535 | exact |
| `stack` | `tw + 50` | `nL + 20` | 25 | 23.535 | exact |
| `collections` | `tw + 20` (front rect `tw + 16`) | `nL + 20` (front `nL + 16`) | 8 | 21.535 | exact |
| `folder` (entity) | `max(70, tw + 30)` | `nL + 38` | 10 | 41.535 | exact; 70 is the minimum (CMP-04/c: `A`, `Two\nLines`, `Three..` are all 70) |
| `node` | `tw + 40` | `nL + 30` | 15 | 33.535 | exact |
| `frame` (entity) | `tw + 40` | `nL + 30` | 15 | 33.535 | exact |
| `component` uml2 (default) | `tw + 40` | `nL + 30` | 15 | 33.535 | exact |
| `component` uml1 | `tw + 25` (bbox, includes the 5 left of the body) | `nL + 20` | 15 | 23.535 | exact |
| `component` rectangle style | as `rectangle` | | | | exact (CMP-03/c) |
| `action` | `tw + 30` | `nL + 20` | 10 | 23.535 | exact |
| `process` | `tw + 40` | `nL + 20` | 20 | 23.535 | exact |
| `person` | `tw + 20` | `h_rect + 2r`, `h_rect = nL + 20`, `r = 0.21 sqrt(w h_rect)` | 10 | `2r + 23.535` | exact (6 labels, 4 sig. digits) |
| `package` (empty, without braces) | `max(tw, tab) + 30`, 2 text lines | see 4.5 | 10 | 16.535 | one probe family only |
| `hexagon`, `label` (entity) | **no shape is drawn**; only the label | | | | CMP-04/m, o |

Stereotype lines (section 2.3) add `L` per line to `h` and 2 to `w` (the text x moves 1 right); with a stereotype the first baseline is the stereotype's
and every other value shifts by `L`.

### 4.2 Drawings

Coordinates relative to the entity bbox top left, `w`, `h` the entity bbox. All shapes `fill=#F1F1F1`, `stroke:#181818;stroke-width:0.5` unless stated.

| Kind | Drawing |
|---|---|
| `agent`, `rectangle`, `card`, `storage` | one `rect` (0, 0, w, h) with `rx=ry=2.5`; `storage` has `rx=ry=35` (a constant that the renderer clips to `h/2`, so the ends are half circles); `card` is the plain rect, 22.488 high for one line |
| `component` uml2 | `rect` rx 2.5 plus a plug: `rect` (w-20, 5, 15, 10) and two `rect` (w-22, 7, 4, 2), (w-22, 11, 4, 2) (CMP-03/a) |
| `component` uml1 | body `rect` (5, 0, w-5, h) rx 2.5 plus two `rect` (0, 5, 10, 5) and (0, h-10, 10, 5) (CMP-03/b) |
| `node` | `polygon` (0,10) (10,0) (w,0) (w,h-10) (w-10,h) (0,h) (0,10); three `line`s: (w-10,10)-(w,0), (0,10)-(w-10,10), (w-10,10)-(w-10,h) |
| `cloud` | one closed Bezier `path` with eight bumps; see 4.3 |
| `folder` (entity) | `path` M(2.5,0) L(43.5,0) A3.75 -> (46,2.5) L(53,21) L(w-2.5,21) A2.5 ... rounded body to (2.5,0); `line` (0,21)-(53,21). The tab is 53 wide and 21 high regardless of the text (CMP-04/c) |
| `frame` (entity) | `rect` rx 2.5; tab `path` M(tx,0) L(tx,5) L(tx-7,12) L(0,12) with `tx` 15.847 for `S` and 17.745 for `Fr`: the corner tab is a small empty tab whose width tracks the name; formula not fitted (gap, section 13) |
| `database` | two `path`s: body `M0,10 C0,0 w/2,0 w/2,0 C w/2,0 w,0 w,10 L w,h-10 C w,h w/2,h w/2,h C w/2,h 0,h 0,h-10 L 0,10` and lid `M0,10 C0,20 w/2,20 w/2,20 C w/2,20 w,20 w,10` (stroke only). The label starts 27 below the top (`ty` 37.535) |
| `artifact` | `rect` rx 2.5 plus page icon `polygon` (w-17, 5) (w-17, 19) (w-5, 19) (w-5, 11) (w-11, 5) (w-17, 5) and two `line`s (w-11,5)-(w-11,11), (w-5,11)-(w-11,11) |
| `file` | `path` page outline with a cut corner (10) top right plus a fold `path` (the fold is rounded, r 2.5): see CMP-04/i |
| `collections` | back `rect` (4, 4, w-4, h-4), front `rect` (0, 0, w-4, h-4), both rx 2.5 |
| `queue` | tube `path` with end arcs 5 wide, plus a second arc `path` (stroke only) 10 before the right end |
| `stack` | `rect` (15, 0, w-30, h) with `stroke:none`, and one `path` of the two side brackets: `M0,0 L12.5,0 A2.5 -> (15,2.5) L(15,h-2.5) A.. L(w-15..)` etc. (CMP-04/l) |
| `process`, `action` | `process`: `polygon` (0,0) (w-10,0) (w,h/2) (w-10,h) (0,h) (10,h/2); `action` the same without the left notch (10,h/2) |
| `person` | head `ellipse` (cx w/2, cy r, r, r), body `rect` (0, 2r, w, h_rect) with `rx = r` |

### 4.3 Cloud

The cloud outline is a closed cubic Bezier path with eight rounded bumps whose positions vary with the size of the box in
a way that cannot be reproduced from the label: the same label width gives different bump layouts. Measured boxes (bbox of the
path, text starts inside, centred):

| Label | tw | bbox w x h | text x, first baseline (from bbox) |
|---|---|---|---|
| `S` | 7.54 | 46.864 x 44.757 | 19.140, 26.566 |
| `A` | 9.659 | 49.982 x 52.450 | 19.969, 29.269 |
| `Medium` | 54.476 | 88.903 x 52.737 | 14.262, 27.257 |
| `Longer label right here` | 155.183 | 189.446 x 55.040 | 15.842, 29.793 |
| `Two\nLines` | 35.137 | 72.591 x 66.225 | 19.171, 27.472 |
| `Three\nshort\nlines` | 38.869 | 78.942 x 91.363 | 23.173, 32.776 |

Rule of thumb for layout: `w ~ tw + 36 (+-4)`, `h ~ nL + 36 (+-4)`, the label centred. A cloud is therefore matched at tier 1 (content,
geometry class), not at tier 2 coordinates (plan section 5). Cloud container (CMP-05/c) uses the same irregular outline around its children
(box 94.241 x 102.416 around a 54.938 x 36.488 child).
The curve of a cloud covers less than the hull of its control points, so a **container** drawn as a node of the box size lets its members stick out. The container outline is the same path scaled so that
the **curve extent** equals the box (`Shapes.cloudContainer`, decision 1360); the members then lie inside it (RIVO-Noord `Functionaliteiten`, `Zorgviewer-comp-1`, `jgsuess/architecture`).

### 4.4 Use case ellipse (CMP-07, CMP-04/x, scratch sweep x5)

The label is centred in an `ellipse`; the entity bbox is the ellipse. With `u = (tw + 3 sqrt 2) / 2`, `v = (nL + 3 sqrt 2) / 2` (3 sqrt 2 = 4.243):

- **Regime A (exact)**: `rx = u sqrt 2`, `ry = v sqrt 2`, i.e. the ellipse passes through the corners of the label rectangle grown by 4.243 and has the label's aspect ratio. Exact (<= 0.001)
  whenever `rx / ry` lies between about 1.2 and the cap below: 1-line labels of `tw` 32 to 55 (`Medium` 54.476: 41.520 x 14.659), 2-line labels of `tw` 86 to 146
  (63.644 x 26.318, 88.001 x 26.318, 106.195 x 26.318), 3-line labels of `tw` 86 to 244.
- **Regime B (wide labels)**: when `2 ry < 2 rx / 5 + 4.8` the ellipse is made taller: `ry = rx / 5 + 2.4` and `rx` is the solution of `u^2/rx^2 + v^2/ry^2 = 1`.
  Residual of this model against 11 probes: `rx` within 1.14 (0.9%), `ry` within 0.23; `tw` 85.8: 62.481 x 14.896 measured, 62.582 x 14.916 modelled;
  `tw` 243.7: 131.650 x 28.730 measured, 132.787 x 28.957 modelled; `tw` 776.5: 393.436 x 81.087 measured, 393.602 x 81.120 modelled (CMP-07/h, scratch x5).
- **Regime C (short labels)**: when `u / v` is below about 1.2 the ellipse is rounder than the label: measured (rx, ry): `A` (tw 9.659, n 1) 14.381 x 12.105; `AB` (17.712) 16.588 x 13.870;
  2 lines `tw` 32.6: 29.288 x 24.030; 2 lines `Two`/`Lines`: 29.087 x 23.870; 3 lines `tw` 17.7: 35.159 x 28.727; 3 lines `tw` 32.6: 37.958 x 30.966; 3 lines `Three/short/lines`: 38.657 x 31.526.
  The ratio `rx / ry` in this regime is 1.19 (n 1), 1.21-1.22 (n 2), 1.22-1.23 (n 3). A formula was not found (gap, section 13).
- Text: centred horizontally on the ellipse centre; first baseline = `cy - 8.244 n + 12.988` (n=1: `cy + 4.744`; n=2: `cy - 3.500`; n=3: `cy - 11.744`), lines `L` apart. Exact.
- Fill `#F1F1F1`, stroke S05. A use case inside `rectangle Sys { }` is the same ellipse (CMP-07/i).
- A body `usecase A [ ... ]` lays the lines out left-aligned inside the ellipse (CMP-07/g, 166.428 wide for a 125.241 line).

### 4.5 Actor and the other figure kinds

Text is **below** the figure, left edge such that the block is centred on the figure (single-line labels are centred; the block of a multi-line label is centred as a unit
and its lines left-aligned); lines `L` apart.

| Kind | Figure bbox | Drawing | First baseline below the figure top |
|---|---|---|---|
| `actor` stick (default) | 26 x 58 | `ellipse` (13, 8, 8, 8); one `path` `M13,16 L13,43 M0,24 L26,24 M13,43 L0,58 M13,43 L26,58` stroke only (the sequence figure) | 73.035 (58 + 15.035) |
| `actor` awesome | 54 x 60 | `ellipse` (27, 16, 16, 16); a closed body `path` (rounded torso: `M27,36 C31,36 34,36 38,32 C46,32 54,40 54,48 L54,52 C54,56 50,60 46,60 L8,60 C4,60 0,56 0,52 L0,48 C0,40 8,32 16,32 C20,36 23,36 27,36`) | 74.035 |
| `actor` hollow | 25 x 32 | `ellipse` (12.5, 4.5, 4.5, 4.5); one closed `path` of a cross-shaped body (`M0,11 L0,16 L9.5,16 L9.5,18.257 L0,27.757 L4.243,32 L12.5,23.743 L20.757,32 L25,27.757 L15.5,18.257 L15.5,16 L25,16 L25,11 L0,11`) | 46.035 |
| `actor/` (business) | 26 x 58 | stick figure plus a `line` (11.056, 15.76)-(20.76, 6.056) across the head | 73.035 |
| `interface`, `circle`, `()`, undeclared link end | 16 x 16 | `ellipse` (8, 8, 8, 8) | 38.535 (16 + 22.535) |
| `boundary` | 41 x 24 | `path` `M0,0 L0,24 M0,12 L17,12` stroke only; `ellipse` (29, 12, 12, 12) | 41.535 (24 + 17.535) |
| `control` | 24 x 29 | `ellipse` (12, 17, 12, 12); arrow `polygon` (8,5) (14,0) (12,5) (14,10) (8,5) filled `#181818` | 46.535 (29 + 17.535) |
| `entity` | 24 x 26 | `ellipse` (12, 12, 12, 12); `line` (0, 26)-(24, 26) | 41.535 (26 + 15.535) |

The label for `actor`, `interface`, `circle` etc. is the element's *full* name in 14 px regular; an alias shows only the label. A stereotype is an italic line **above the figure**
(CMP-06/f: at y -3.453 for an actor, CMP-08/f at y -11.953 for an interface; centred on the figure). `skinparam actorStyle awesome|hollow|stick` selects the figure for every
actor of the diagram (CMP-06/c, d; CMP-17/y shows the skinparam turns the diagram into a *sequence* diagram when no other description statement exists). `actorStyle` is
global (last value wins); its effect on the business actor is unmeasured (section 13). The probe CMP-06/h shows `actor A`, `actor B`, `A --> B` is a sequence diagram.

### 4.6 Containers as elements

A container keyword with a `{ }` body is a *cluster* (section 5); the same keyword without a body is an entity box of section 4.1. An empty container (`rectangle R { }`) is drawn as
the entity box (CMP-02/f: 28.853 x 36.488, the `rect` of a plain rectangle). `package P` without braces draws the package outline of section 5.2 with the **alias** in the bold tab and
the quoted label as body text (CMP-04/p). `namespace`, `label`, `agent`, `person`, `collections` cannot be containers.

### 4.7 Business variants

`actor/`, `usecase/`, `:x:/`, `(x)/`: same shapes as the plain kind plus a mark: the business actor above; for `usecase/` the ellipse is drawn with a diagonal `line` through the left
part (measured in CMP-07/c; coordinates not fitted, section 13).

## 5. Containers (clusters) (CMP-05, CMP-02/e-g, CMP-11)

### 5.1 Which keywords, nesting

`rectangle`, `package`, `node`, `cloud`, `folder`, `frame`, `database`, `card`, `storage`, `artifact`, `file`, `queue`, `stack`, `hexagon`, `component`, `action`, `process` accept `{ }` and
may be nested to any depth (CMP-05/x-z: depth 4 with siblings). `collections`, `person`, `agent`, `label`, `namespace` and `port` cannot (`Syntax Error?`). A container's children get
qualified names `Outer.Inner.Leaf` in `data-qualified-name` (CMP-05/x: `O.I.A`); the cluster group itself is `g class="cluster"` with `data-qualified-name` `O.I`. Elements declared in a body belong to that
cluster; an element of the same name outside is a different element.

### 5.2 Outline per kind (fill `none`, the child shapes are drawn on top)

Coordinates relative to the cluster rectangle top left, `W x H` the cluster size (5.3). Title text bold 14 px (`font-weight="700"`), black.

| Kind | Outline | Stroke | Title position |
|---|---|---|---|
| `rectangle` | `rect` rx 2.5 | `#181818` 1 | centred, baseline 15.535 |
| `card` | `rect` rx 2.5 plus `line` (0, 20.488)-(W, 20.488) | `#181818` 1 | centred, 15.535 |
| `storage` | `rect` rx 35 | `#181818` 1 | centred, baseline 20.535 |
| `artifact` | `rect` rx 2.5 plus page icon (W-17, 5)..(W-5, 19) | `#181818` 1 | centred, 15.535 |
| `component` | `rect` rx 2.5 plus the plug `rect`s (W-20, 5, 15, 10), (W-22, 7, 4, 2), (W-22, 11, 4, 2) | `#181818` 1 | centred, 26.535 (10 lower, below the plug) |
| `frame` | `rect` rx 2.5 plus tab `path` M(tw+10, 0) L(tw+10, 9.488) L(tw, 19.488) L(0, 19.488) | `#181818` 1 | x 3, baseline 14.535 (in the tab, left aligned) |
| `package`, `folder` | `path` M(2.5,0) L(tw+2.5-... ) tab: top edge to `tw + 2.5 + 3.75`, arc r 3.75, slant to (tw+13, 22.488), then the body edge; rounded body r 2.5; plus `line` (0, 22.488)-(tw+13, 22.488) | `#000` **1.5** | x 4, baseline 15.535 |
| `node` | `polygon` as the node entity (10 cut) plus the three `line`s | `#181818` 1 | centred on the front face (W-10) plus 1: x 33.679 for W 108, baseline 26.535 |
| `database` | cylinder body and lid, lid arc 10 deep | `#181818` 1 | centred, baseline 35.535 |
| `cloud` | irregular Bezier (4.3) | `#181818` 1 | centred, baseline 29.769 (for the measured case) |
| `file` | page outline path, cut corner 10 | `#181818` 1 | centred, 15.535 |
| `queue` | tube `path` (end arcs 5 wide) plus the arc `path` 10 before the right end | `#181818` 1 | centred, 15.535 |
| `stack` | side bracket `path`; the background `rect` (15, 0, W-30, H) has `stroke:none` | `#181818` 1 | centred, 26.535 |
| `hexagon` | `path` (0, H/2) (11, 0) (W-11, 0) (W, H/2) (W-11, H) (11, H) | `#181818` 1 | centred, 15.535 |
| `action`, `process` | `polygon` (0,0) (W-10,0) (W, H/2) (W-10, H) (0, H) (plus the left notch (10, H/2) for `process`) | `#181818` 1 | centred, 15.535 |

The tabbed kinds (`package`, `folder`) have a tab width `tw + 13` where `tw` is the bold title width, tab height 22.488, and a left title offset of 4.
A package with a stereotype adds the `«s»` line **under the tab, left to the middle**: x 38.097, baseline 42.023 in CMP-05/ze (the cluster is then taller by `L`).
Cluster outline stroke width follows the kind; a `#colour` fills the outline (section 2.3), `#line:` colours the stroke.

### 5.3 Size and margins (CMP-05, scratch sweeps x4)

Children are laid out by the layout engine; the cluster is the bounding box of its contents plus margins, with integer-snapped dimensions.

- **Margins** (child bbox to cluster edge): left and right 16 each (both nominally 16, the child centre sits within 0.25 of the cluster centre); top `26.5 + nL_title` (43 for a one-line title, 59 for two:
  CMP-05/zc); bottom 15.512 (16 minus the fractional part of the child height). Kind additions: `node` +10 left/right, +9 top, +4 bottom; `database` +15 top; `cloud` irregular; all
  others as `rectangle`.
- **Width** `W = max(wl + 32 + (wl odd ? 1 : 0), floor(tw_title) + 16)` where `wl = round(child_w)`; the title term applies to `rectangle` and `package` alike. 21 of 21 cluster widths in the sweep fit
  (title 50.08: 66; 83.351: 99; 119.93: 135; 166.523: 182; 328.146: 344; child 36.864: 70; 207.229: 240; 381.074: 414).
- **Height** `H = floor(top + sum of children rows + 16)`: one 36.488 child under a one-line title 95 (43 + 36.488 + 16 = 95.488), under a two-line title 111, a container holding that cluster 154 (43 + 95 + 16).
- The cluster `x`, `y` are not margins from the canvas: the outermost cluster starts at x 14 and y 4 (so that a cluster 8 outside the layout box of its content plus 6 canvas margin); entities start at x 6 and y 12.
- Nested clusters: the inner cluster is inset by 16 left and right, 43 top, 16 bottom (CMP-05/x: `O` 94 x 154 around `I` 62 x 95).
- Siblings without links inside a cluster are placed right to left in declaration order (CMP-03/k, l: `[X]` at x 77.5, `[Y]` at x 30.5); that is layout behaviour (graph-layout.md).
- An empty container is the entity box (4.6). An empty `package`, `node`, `cloud`, `folder`, `frame`, `database` is drawn as that kind's entity shape (CMP-05/zd: 59.644 x 39.488 package-with-alias,
  56.440 x 46.488 node...).

### 5.4 Canvas

For an element-only diagram the canvas is the extent of the shapes plus 15 to 16 on the right and bottom, left/top content origin (6, 12) (`W - maxX`: 16 in 139 of 227 probes, 8 in 30 (a cluster
outermost), 15 in 14, 24 in 6 (bottom, cluster outermost)). Exact rule: `W = ceil(maxX_layout) + 15`/`16`, where `maxX_layout` uses the layout's own rounded node widths; the residual against the drawn extent is
at most 1. When the outermost object is a cluster the canvas is `x2 + 8` wide and `y2 + 24` tall (CMP-05/x: cluster to 108 x 158, canvas 116 x 182). Furniture (title, legend, footer) as defaults.md section 5.

## 6. Ports (CMP-09)

`port`, `portin`, `portout` declare a port **inside a component** (or other container) body; outside it the error is `Declare the port within an element body` (CMP-09/e). A port is a 12 x 12
`rect` (`#F1F1F1`, stroke `#181818` width **1.5**, no radius) centred on the cluster border: the probe CMP-09/a puts ports on the **bottom** edge (cluster y 4..53, ports y 47..59), reversed
order (the first port at the right). `port`, `portin` and `portout` use the same square. Centre the label (14 px) below
it (for `p1`, the 17.664 px label starts at square x − 2.832 and its baseline is at square y + 25.535). The container
stays a cluster with its own children. CMP-09/a has a 70 × 49 component outline with its title. Links can start or end
at a port (CMP-09/c and CMP-09/d: the links from above the container cross its top border and meet the upper
half of the port on the bottom edge). A `node` with a port and a component puts the port on its outer right edge,
with a gap between the port and the component (CMP-09/f). The left-to-right probes in
section 15.5 put the ports on the left border. Port positions and the cluster widening to fit them are layout (LAY-15).
Entity group class `entity`, `data-qualified-name` `C.p1`.

## 7. Links (CMP-10, CMP-11, CMP-12)

### 7.1 Syntax

`left [head] body [head] right`, spaces optional around; label after the first `:` (later colons belong to it). Bodies: `-` (flat when length 1), `--`, `---`..., dotted `.`, `..`; direction words between the dashes or after the first dash: `-up->`, `-down->`, `-left->`, `-right->`, short `-u->`, `-d->`, `-l->`, `-r->`, upper case accepted
(`-UP->`, ACO-03/h), `--up-|>`, `-down-*`, `.left.>`; a bracket group in the body `-[#red]->`, `-[dashed]->`, `-[dotted]->`, `-[bold]->`, `-[thickness=3]->`, `-[#blue,dashed,thickness=2]->`,
`-[#black,plain]->`, `-[hidden]->`, `-[hidden]down->`, `-[#green]right->` (CMP-10/j, k, v). Heads (left end first):

| Text | Meaning | `data-link-type` | Drawing at the end (section 7.3) |
|---|---|---|---|
| `>` | arrow | `dependency` | filled four point arrowhead |
| none | plain line | `association` | none |
| `<|` or `|>` | extension | `extension` | hollow triangle |
| `*` | composition | `composition` | filled diamond |
| `o` | aggregation | `aggregation` | hollow diamond |
| `#` | square | none | 10 x 10 white square, stroke 1.5 |
| `+` | nested | `nested` | circle r=8 with a cross |
| `^` | extension (alternative) | `extension` | hollow triangle |
| `x` | not navigable | `not_navigable` | cross |
| `0` | circle | none | white circle r=6, stroke 1.5 |
| `(0)`, `-(0)-`, `-0)-`, `-(`, `)-`, `-()` | lollipop (interface link) | `association` / none | half circle r=9 and a short line, section 7.5 |

`A --> B`, `A -> B`, `A -- B`, `A ..> B`, `A .. B`, `G <-- A`, `H <--> A`, `A <|-- B`, `A *-- C`, `A o-- D`, `A --|> E`, `A --* F`, `A --o G`, `A ..|> H` are accepted (CMP-10/a, b). `A -(- I` is
`Syntax Error?` (CMP-10/t). A plain `-` (one dash) forces both ends on the **same rank** (flat arrow: `A -> C` puts C beside A, CMP-10/a, i); `--` is the next rank, `---` the rank after next
(CMP-10/i: A y 12; B (`->`) y 12 beside it; C (`-->`) y 84; D (`--->`) y 156; E (`---->`) y 228).

### 7.2 Hints, hidden, undeclared names (CMP-10/f-h, s, CMP-12)

- A direction word places the target relative to the source: `C -up-> U` puts U above C, `-down->` below, `-left->` and `-right->` on the same rank to the left and right (CMP-10/f; short forms identical, CMP-10/g). The probe
  gives a rank pitch of 72 (node top to node top) and a gap of about 18 between flat neighbours (L x2 33.465, C x 51.5; C x2 81.875, R x 100).
- `-[hidden]-> B` (any head) draws nothing but takes part in layout: `A -[hidden]-> B`, `A -[hidden]down-> C` put B and C below A (CMP-10/h: B at y 84).
- `left to right direction` turns every rank into a column: ranks run left to right with a gap of 36.3 between boxes, nodes of a rank stacked vertically (CMP-12/a: A x 6, B x 72, C x 136 in a chain). `top to bottom direction` is the
  default (CMP-12/d). The directive may come after elements (CMP-12/e). A link label is placed beside the arrow, above it in left to right mode (CMP-12/f: label 30.12 wide at x 56, the rank gap grows to 100).
- An **undeclared name** in a link is created at that point as the 16 x 16 circle element (`ellipse r=8`, label below): `agent A` then `A --> B` draws B as a circle (CMP-10/s). A name used in `[x]`, `(x)`, `:x:` form
  creates the element of that shorthand.
- Probes accepted with no change: `skinparam linetype ortho` and `polyline` (CMP-17/j, k: identical to the default for a three node tree), `skinparam shadowing true` (no filter), `skinparam agentPadding/agentMargin`.

### 7.3 Link drawing (CMP-10/a-c, j, k, d)

A link is `g class="link"` with `data-entity-1`, `data-entity-2` (entity ids), `id` `lnkN`, `data-link-type`. Its children: head `polygon`s / marks, then one `path` with the line (cubic Bezier, `fill="none"`, stroke
`#181818` width 1), then the labels.

- Stroke patterns: `..`, `.`: `stroke-dasharray:7,7`; `-[dashed]`: `7,7`; `-[dotted]`: `1,3`; `-[bold]`: width 2; `-[thickness=3]`: width 3; `-[plain]`: solid, width 1; `-[#blue,dashed,thickness=2]`:
  stroke `#00F`, width 2, `7,7`. A `-[#red]` colour sets both line and head fill/stroke (`#F00`).
- Arrowhead `>`: filled `polygon` with five points, tip T, base centre B at 9 back, half width 4, notch 5 back: `T, B+4n, N, B-4n, T` where for a vertical arrow pointing down at tip (x, y): `x,y x+4,y-9 x,y-5 x-4,y-9 x,y`
  (CMP-10/a: `50.5,101.786 54.5,92.786 50.5,96.786 46.5,92.786 50.5,101.786`). The **line ends at the notch** (5 before the tip, `y-5`), not at the tip. The tip is 0.2 before the target border (`y` 101.786 for a box top at 102).
  Fill and stroke `#181818`, stroke width 1.
- `<|`/`|>`/`^` head: hollow `polygon` (three points + close), fill `none`, base 12 wide, length 18: `162,83.896 168,65.896 156,65.896 162,83.896`; the line ends at the base centre.
- `*` head: filled diamond `polygon` four points + close: 8 wide, 12... (CMP-10/b: `146.737,42.247 139.533,42.586 137.076,49.365 144.279,49.026`), fill `#181818`. `o`: the same hollow (`fill none`).
- `#` head: `rect` 10 x 10 `#FFF` stroke 1.5. `0` head: `ellipse` r=6 `#FFF` stroke 1.5. `+` head: `ellipse` r=8 `#FFF` stroke 1 and two crossing `line`s of length 16 through the centre. `x` head: a `path` of two crossing
  segments (`M151.049,77.515 L139.948,75.333 M144.408,81.974 L146.59,70.873`), stroke 1.
- Both ends heads: two head polygons, the line between the two notches (CMP-10/a `H2 <--> A`).
- Link ends sit on the shape border; for a vertical link they leave and enter at the centre x of the box (`x 50.5` for a 89.021 wide box at x 6): the start is clipped to the source border, the path end is `y_tip - 5`.
- Labels: 13 px, black, left aligned; one `text` per line, lines 15.311 apart; the label block sits to the right of a vertical line (x = line x + 2: CMP-10/d label at x 99.306 for a line
  at x 97.306) at about the middle of the span (baseline 88.068 for a span 48.173..112.801). A label forces extra rank distance: A to B gap grows from 35.5 to 54.5 for a one-line 13 px label (CMP-10/p: B y 103, label baseline 80.568), and
  larger for `\n` labels (CMP-10/d 118). Label width is added on the side the layout puts it.
- End labels `A "from" --> "to" B : mid`: `from` at the source end (x 7, baseline 61.728), `to` at the target end (x 25, baseline 99.461), `mid` beside the line (x 40, baseline 80.568), all 13 px (CMP-10/e).
- Self link `A --> A : self`: a loop on the right of the box: path `M36.275,23.672 C45.406,22.266 54,24.375 54,30 C54,35.625 50.348,38.495 41.217,37.089`, head at the end, label to the right at x 56 (CMP-10/l).
  The canvas grows by 24 to the right of the box.
- Parallel links (`A --> B` twice and `B --> A` once, CMP-10/m): the middle link is straight; the others bend out to the left and to the right of it, each label next to its own path.
- A **link to a container** `X --> R` (R a cluster) ends on the cluster border and is a normal link (CMP-11/a, b, f, i: `data-entity-2` is the cluster's entity id; the cluster also gets an `ent` id).
  A link from inside to outside crosses the cluster border without any marker (CMP-11/c, h). Labels crossing the border sit on the link (CMP-11/g).

### 7.4 Observed rank spacing

The labelled rank grid follows [width-fit G1](width-fit.md#3-g1-rank-gaps-in-a-labelled-diagram). The stored
midpoint-label probes specify [L1](width-fit.md#6-l1-the-rank-of-a-label-node). The description renderer retains
its prior slot placement pending resolution of the T2 regression in [decision 1384](../decisions/1384-width-fit-rules-implementation.md).

Top to bottom, no label, nodes 36.488 high: node top to node top 72 (gap 35.512). Flat (same rank) siblings: gap about 17.95-18.4 between boxes (0.25 inch). With `skinparam ranksep 100` the pitch is 136 and
with `nodesep 100` the gap 100 (CMP-17/l). Left to right: gap 36.34 between boxes without label (CMP-12/a: A x2 35.659, B x 72).

### 7.5 Lollipop and interface links (CMP-08/d, e, CMP-10/t)

`C -() I` draws no head on C's side: an `association` link from C to I whose route curves around (CMP-08/d) and `[D] -( I` a half circle: `path M138.705,43.085 A9,9 0 0 0 138.705,59.998` (stroke 1.5, `fill=none`), then a short line
`M124.188,51.541 C130.053,51.541 125.918,51.541 131.783,51.541` towards D. `A -0)- I`, `A -(0- I` are accepted. The interface circle is the 16 x 16 circle of 4.5; label under it.
A plain `A --> IF` to an interface is an ordinary arrow ending at the circle (CMP-08/e).

## 8. Notes (CMP-13)

Same note shape as defaults.md section 4.5 and sequence.md section 8, 13 px, `#FEFFDD`, stroke S05, corner fold 10:
`path` M(0,0) L(0,h) L(w,h) L(w,10) L(w-10,0) close plus fold `path`. Text left aligned, 6 from the left and 15 from the right (`w = tw + 21`, `h = nL13 + 10` with `L13` 15.311; `a note` 60.451 x 25.311; 2 lines 40.621).

- `note right of A : text`, `note left of`, `note top of`, `note bottom of`, `note right of A` ... `end note` block, `note "text" as N` floating, `note as N` ... `end note`, `note on link : text`, `note left on link`, `note right of A #pink : text`.
  A note is an entity `GMNn` (id `ent000n`), a link to its target is drawn as a short pointer built into the note outline when adjacent (`path` M54,26 L36.258,30 L54,34: the pointer tip touches the target, CMP-13/a),
  or as a `link` `g` when not adjacent. A floating `note as N1` ... `end note` connected with `N1 .. A` is a dashed link (`stroke-dasharray:7,7`, width 1, no head); the floating note's fold `path` has stroke width 1, the attached note's 0.5 (CMP-13/i).
- A note on a container sits beside the cluster (CMP-13/h); a note on a link sits beside the link (CMP-13/f: note at x 26, 5 right of the link at x 21, vertically at the link's middle). A note whose target is
  an actor, use case etc. is the same (CMP-13/n, o).
- Colour and Creole as in sequence.md; `<b>`, `* bullet` accepted (CMP-13/j).
- Note placement beside the target: adjacent at 0.6 (`A` right edge 35.659, note pointer tip x 36.258).

**Update (M5, 2026-12-03).** The body of a side note is 18.4 (17.5 to 19.2) from the target, not adjacent: the 0.6 above
is the pointer **tip** (LAY-29/a: A right edge 55.66, tip 56.36, body 74.5). Rank, order and pointer rules are those of
graph-layout.md section 17; `note right : text` with no target attaches to the last declared element (LAY-29/f, LAY-28);
use-case and actor targets in LTR follow the visual-side rule of 17.6 (LAY-29/e).

## 9. Styling (CMP-17)

### 9.1 `skinparam` names measured

| Name | Effect | Probe |
|---|---|---|
| `skinparam rectangle { BackgroundColor, BorderColor, FontColor, FontSize, BorderThickness, RoundCorner }` | fill `#FED` (`#FFEEDD`), stroke `#F00`, width 3, `rx=7.5` (half of 15), text size 16 (box 31.039 x 38.844) | CMP-17/a |
| `skinparam agent { ... FontStyle bold, FontName Courier }` | fill, stroke, bold text; `rx` stays 2.5 | CMP-17/b |
| `skinparam component { BackgroundColor, BorderColor, FontColor, Style rectangle }` | colours applied; `Style rectangle` inside the block turns components into plain rectangles (no plug); font size unchanged | CMP-17/c |
| `skinparam usecase {...}`, `skinparam actor {...}` | ellipse fill `#FED`, stroke `#F00`; actor `ellipse` fill `#DFE`, figure stroke `#008000` | CMP-17/d |
| `skinparam roundCorner 20` (global) | `rx=10` on rectangle, agent, card, component; `node` unchanged | CMP-17/e |
| `skinparam defaultFontName Courier`, `defaultFontSize 20` | all text 20 px (agent 32.041 x 43.281; label 20 px) | CMP-17/f |
| `skinparam ArrowColor`, `ArrowFontColor`, `ArrowFontSize`, `ArrowThickness` | stroke and head `#F00`, thickness 3, label 20 px | CMP-17/m |
| `skinparam note { BackgroundColor, BorderColor, FontColor }` | note fill `#FED`, stroke `#F00` | CMP-17/n |
| `skinparam package { BackgroundColor, BorderColor, BorderThickness }` | fill `#FED`, stroke `#F00`, width 3 (outline and tab line) | CMP-17/o |
| `skinparam backgroundColor #EEEEFF` | root `style` `background:#EEEEFF;` and one full canvas `rect` | CMP-17/p |
| `skinparam rectangle<<this>> { BackgroundColor pink, BorderThickness 3 }` | only elements with that stereotype; the `«this»` line is still shown | CMP-17/h |
| `<style> agent { BackgroundColor pink; LineColor red; FontColor blue; RoundCorner 15 } </style>` | same as skinparam; `rx` 7.5 | CMP-17/v |
| `skinparam handwritten true` | **deprecated banner** drawn on the canvas (monospace 10 px `'skinparam handwritten' is deprecated: write '!option handwritten true' instead`; the renderer draws this banner in its own words, with the same number of characters per line (decision 1434)) and wobbly outlines (polygons) | CMP-17/q |
| `skinparam svgDimensionStyle false` | root `svg` without `width`/`height`/`style` size (only `viewBox`) | CMP-17/r |
| `skinparam defaultTextAlignment left` (default), `center`, `right` | alignment of the lines of a multi-line label inside one element; **left is the default**; last assignment in the file wins for the whole diagram; `agentTextAlignment` is ignored | CMP-17/s1-s5 |
| `skinparam linetype ortho`/`polyline`, `shadowing true`, `agentPadding`, `agentMargin`, `minClassWidth 100`, `nodesep`, `ranksep` | see 7.2/7.4; shadowing, agentPadding, agentMargin have no effect; `minClassWidth 100` makes agent and rectangle boxes 120 wide (`max(tw, 100) + 20`) | CMP-17/g, i, j, k, l, u |
| inline colour on an element overrides skinparam | `agent A #pink` over `skinparam agent { BackgroundColor yellow }` | CMP-17/w |
| `skinparam rectangleFontSize 20`, `rectangleFontStyle italic` | 20 px, `font-style="italic"` on the text (box 33.799 x 43.555) | CMP-17/x |
| `skinparam handwritten`, `skinparam svgDimensionStyle`, `defaultFontName`, `defaultFontSize`, `shadowing`, `roundCorner`, `backgroundColor` | corpus use 23, 13, 13, 23, 10, 10 files | survey |

Text and box sizes under a changed font size follow the same formulas with the font's line pitch (`16` px: 18.844 line, 20 px: 23.281 line; `w = tw + 20`, `h = n pitch + 20`).

### 9.2 Stereotype scoped styling

`skinparam rectangle<<this>>` (also `agent<<x>>`, `actor<<x>>` in the corpus) styles only the elements carrying the stereotype (CMP-17/h): `A <<this>>` pink with stroke width 3; `B` and `C <<other>>` default.

## 10. `together` (CMP-14)

`together { agent A  agent B }` groups elements for layout. The probe drawing has no visible frame and in the small probes no change in positions against the same diagram without `together` (CMP-14/a vs e: identical);
the effect is on large layouts only (layout spec). A `together` inside a container is accepted (CMP-14/c). Do not draw anything for it.

## 11. Sprites and icons (CMP-15)

`sprite $name <svg viewBox="0 0 10 10">...</svg>` is accepted; `<$name>` inside a label embeds it before the text (CMP-15/a: `agent "<$s1> X"` is 43.963 wide and the `X` starts at x 25.2 from the box). The gray-scale `[8x4/16z]` compressed form must be valid or the oracle says `Cannot read: ...` (CMP-15/b, c).
Corpus: 5 files define sprites, mostly `sprite $x jar:archimate/...` (standard library) with `<$x>` uses; the standard library is decision D6; probes only record that an inline SVG sprite and a stereotype sprite
`<<$name>>` are accepted. Not measured: sprite drawing metrics (section 13).

## 12. `allowmixing`, ArchiMate, mixed kinds

### 12.1 `allowmixing` (CMP-18)

`allowmixing` (also `allow_mixing`) before the first element lets class-family and description-family elements share one diagram. The oracle then writes **`data-diagram-type="CLASS"`** (every `allowmixing` probe: CLASS; 22 of 25
corpus `allowmixing` files are CLASS, the other 3 are the new activity diagram). The elements are drawn by the class diagram renderer with the description shapes: `component` is the 49.140 x 46.488 box of 4.1 with the plug,
`usecase` the ellipse (28.778 x 24.224 for `U`), `actor` the 26 x 58 figure, `state` a 50 x 50 rounded box, `object` a 24.876 x 36.488 box, `class` the class box with icon (41.687 x 48). Links are ordinary arrows (CMP-18/a, c-e).
Without `allowmixing`, `class C` then `component K` gives `Add 'allowmixing' before combining classes with other UML elements` (CMP-18/b). The reverse mix `rectangle R` then `class K` gives `Syntax Error?` (CMP-19/l). The class-family layout and furniture belong to the class spec (M3).

### 12.2 ArchiMate

- `archimate #Business "Name" <<business-actor>> as a`: an element drawn as a rectangle (rx 2.5, S05) of the colour, 40 wide and 56.488 high for a one-glyph name (an icon from the stereotype is drawn inside); the alias comes last (CMP-16/a rejects the other order).
- Colour names accepted on any element (CMP-16/b, d): `#Business` `#FFC`, `#Application` `#C2F0FF`, `#Technology` `#C9FFC9`, `#Motivation` `#CCF`, `#Strategy` `#F8E7C0`, `#Physical` `#97FF97`, `#Implementation` `#FFE0E0`. `#Data` is not accepted (`No such color`, CMP-16/e). Corpus: `#Business`, `#Application`, `#Technology`.
- `!include <archimate/Archimate>` followed by `Business_Event(id, "Evidence")`, `Business_Process`, `Rel_Triggering(a, b, "label")` expands (standard library, decision D6) to rectangles 140 wide (minimum), 12 px text, fill `#FFC`,
  `rx=12.5`, with an icon `path` at the top right; `Rel_Triggering` is a filled-triangle arrow with a 12 px label (CMP-16/c: 140 x 54.584 boxes, label `defines` 12 px, head `fill=#000`). We do not reproduce the library's source; the
  library decision (plan D6) is open. Corpus: 3 files.

- **The icon itself, its place and the library's effects on other elements are in section 15.1 and 15.2** (the build of 2026-12-03 draws no icon at all; the corpus `Functionaliteiten` fails T1 on it).
- A stereotype the library knows (`<<business-event>>` and the rest) is drawn as the icon and no text, but its row keeps its size: the box is taller by one text line than the same element without a stereotype (corpus: 112 x 43.7 at scale 0.8, the stereotype row laid out and not drawn). One it does not know is written (decision 1339).
- Bracket bodies (`[ ... ]`): the first non-blank line's indent is removed from every line; a blank line draws a no-break space line.

## 13. Gaps (not measured; rules unfinished)

- Positions of nodes and the routes of edges in general (layered layout, crossing reduction, label placement) belong to graph-layout.md; the constants of 7.4 are single observations.
- The rule for the extra +1 in the canvas size (5.4) and the +1 in `W` for odd child widths (5.3) is fitted to the probes, not derived.
- Cloud outline (4.3) and the `frame` entity tab width (4.2) have no formula. Business `usecase/` mark, `person` stereotype, `agent` multi-line alignment under `actorStyle`.
- Use case ellipse regime C (4.4) and the transition between regimes A, B, C.
- Containers: titles with stereotypes inside clusters beyond `package`; `cloud` / `database` margins with stereotypes; clusters with several children, their margins and widths (probes have one or two children); `component`
  clusters in `uml1` style: the plug rects are drawn in the cluster outline (CMP-03/k: `rect` plus two 10 x 5 plugs) and the cluster is 109 wide for two children of 28.7 and 28.8.
- Edge geometry: end clipping for non-rectangular shapes (ellipse, cylinder, cloud, actor); labels of links to containers; parallel edges beyond three; link `==` bold bodies; `-[#red,bold]` combinations beyond measured.
- Link arrows to ports; port positions on non-bottom sides; `portin`/`portout` placement rules (the probes always put them on the bottom).
- Sprites in labels (image, size) and `<<$sprite>>` stereotypes; the full ArchiMate set; legend/footer/header/caption around a description diagram (common spec).
- Diagram-type inference for mixes not in the table of section 1 (for example `database` first then bare `A --> B`).
- Names: unquoted names with `+`, `/`, `@`; `agent` keywords with attributes.
- `skinparam` names beyond section 9.1: `actorBorderColor` families, `FontColor<<s>>`, `stereotypeFontSize`, `ArrowThickness` per link, `shadowing` per element.
- `linetype ortho` for larger graphs (the probes show no change; the corpus uses it in 25 description files); `hide @unlinked`, `remove @unlinked`.
- Thumbnail of the behaviour of `left to right direction` with clusters.

## 14. Case index

All folders are `testdata/features/description/<id>-<slug>/`. Error blocks are named in the cell.

| Folder | Images | Error blocks |
|-|-|-|
| `CMP-01-agent` | 9 | f-colon-description-error, f2-inline-colon-description, h-empty-name-error, i-hyphen-unquoted, m-same-keywords-diff-kind |
| `CMP-02-rectangle` | 8 | - |
| `CMP-03-component` | 12 | - |
| `CMP-04-element-shapes` | 25 | - |
| `CMP-05-nested` | 32 | k-collections, o-person, r-agent, s-namespace, t-label |
| `CMP-06-actor` | 10 | - |
| `CMP-07-usecase` | 9 | - |
| `CMP-08-interface` | 7 | - |
| `CMP-09-port` | 5 | e-port-outside |
| `CMP-10-edges` | 22 | t-lollipop-styles |
| `CMP-11-edges-containers` | 9 | - |
| `CMP-12-left-to-right` | 6 | - |
| `CMP-13-notes` | 15 | - |
| `CMP-14-together` | 5 | - |
| `CMP-15-sprites` | 1 | b-sprite-gray, c-sprite-stereo |
| `CMP-16-archimate` | 4 | e-colour-data-error |
| `CMP-17-skinparams` | 29 | - |
| `CMP-18-allowmixing` | 6 | b-without-allowmixing-error |
| `CMP-19-kind-inference` | 48 | l-rectangle-first, s-actor-then-class, t-dollar-keyword-mixed, u-class-then-agent |

## 15. T1 burn-down findings (spec session, 2026-12-03)

Probes: `CMP-16-archimate-library`, `STY-01-colours-archimate-names`, `CMP-10-link-label-quotes`, `CMP-09-port-class-mixing`,
`TXT-18-wrap-width-graph` (wrapping is in [defaults.md](defaults.md) section 10). Block letters name the probe.

### 15.1 The ArchiMate icon (CMP-16-archimate-library, CMP-16-archimate)

`archimate #colour "label" <<name>> as id` with a `name` the library knows (the `jar:archimate/<name>` set of
[sprites.md](sprites.md) section 7) draws the sprite as one `path` (`fill="#000"`, the sprite's own path data with its
transform applied, sprites.md 7) and **no stereotype text**. The sprite is 20 x 20 and gets its own row above the label:

| | Raw keyword (no library include) | After `!include <archimate/Archimate>` |
|-|-|-|
| Icon left | box x + (box width - 20) / 2 (centred; e: box 6, 55.137 wide, sprite origin 23.569) | box right - 30 (10 from the right edge; a: box 6..146, origin 116) |
| Icon top | box y + 10 | box y + 10 |
| Row added to the height | 20 (g: one 14 px line 36.488 becomes 56.488; e: two lines 52.977 becomes 72.977) | 20 (a: one 12 px line 34.584 becomes 54.584; f: two lines 69.168) |
| Label | 14 px, left padding 10 | 12 px Verdana, centred, box at least 140 wide |
| `rx` | 2.5 | 0.5 for the keyword; 12.5 for the library's round-cornered kinds (event, process, function, interaction, service) |

(Source of the right alignment: the library's `skinparam StereotypeAlignment right` and its `element { stereotype {
HorizontalAlignment right } }`, stdlib.md 4.3. The same figures hold for the macro form: CMP-16/c, `Functionaliteiten`.)
Not an icon case: a name the library does not know (`<<nonsense-thing>>`, k) is written as the stereotype line
`«nonsense-thing»` above the label, 14 px, and the box grows by that line (52.977 against 36.488 without it, j); and an
ordinary `rectangle "R" <<business-actor>>` shows `«business-actor»` as text, no icon (b, 140 x 49.168).
The corpus files that need the icon: `RIVO-Noord/zorgviewer-ig/Functionaliteiten` (17 icons, T1 fill `#000`).

### 15.2 What the library include changes for plain elements (CMP-16-archimate-library c, d)

After `!include <archimate/Archimate>` every element and container of the diagram, not only the ArchiMate ones, follows the
library's `root` and `element` styles:

- a plain `rectangle` is `#FFF` (not `#F1F1F1`) with the `#181818` 0.5 stroke, `rx` 0.5, 12 px text, 140 x 34.584 for a
  one-line label (c: `Plain`, `Inner`; d: `C1`, `F1`, `G1`);
- a **container is filled `#FFF`** instead of unfilled: a `package` (stroke `#000` 1.5), `folder` (the same), `cloud`
  (`#181818` width 1, c, d), a `frame` (a `rect` `#181818` width 1 rx 2.5 with the tab path), and a nested package inside a
  `cloud`. The same five fills are the missing `#FFF` of `Functionaliteiten` (T1 "fill colour missing: #ffffff");
- the arrow labels stay **12 px** (CMP-16/c: `defines` 12; our build wrote 10 from the library's `arrow { FontSize 10 }`,
  which the oracle does not apply) and, because the library sets `skinparam maxMessageSize 150`, every label is written
  word by word (defaults.md 10) even when it does not wrap. This is what the corpus `overall-process` shows with its
  `scale 0.8`: all 40 texts at 9.6 (12 x 0.8), 14 of them the no-break-space runs between words; ours wrote 8 (10 x 0.8)
  and whole labels. It is the whole of the "link label font sizes under `scale`" item of decision 1339 for the
  corpus: one failing file; `scale` is not involved.

### 15.3 Colour names `PHYSICAL`, `STRATEGY`, `IMPLEMENTATION` (STY-01-colours-archimate-names)

The oracle accepts these names, case-insensitively, wherever a colour is accepted: `#Physical` on a `class` or
`rectangle`, `skinparam class { BackgroundColor<<p>> PHYSICAL }`, `BorderColor`, `FontColor`, `HeaderBackgroundColor`.
Values: `PHYSICAL` `#97FF97`, `STRATEGY` `#F8E7C0`, `IMPLEMENTATION` `#FFE0E0` (with `MOTIVATION` `#CCF`, `BUSINESS` `#FFC`,
`APPLICATION` `#C2F0FF`, `TECHNOLOGY` `#C9FFC9`, already known). Our colour table lacks the first three, so a
`skinparam class<<MP>> { BackgroundColor PHYSICAL }` falls back to the default fill (the two `IHE/pharm-mm` files: 9
classes `#F1F1F1` for `#97FF97`; every other class fill of those files already agrees, including `BUSINESS` and
`APPLICATION`). The stereotype-scoped skinparam machinery is not at fault.

### 15.4 Link labels: quotes belong to the line (CMP-10-link-label-quotes)

For `A --> B : "text"` and `A --> B: "text"` one pair of double quotes round the whole label is removed (a, b, d); a
label with an opening quote only keeps it (`"lab two 0..*`, c, d). Each line is judged **alone**: a label with an
unclosed quote on one line followed by a line `A --> C: "y 1..1"` leaves `"x 0..*` and `y 1..1` (CMP-10/d-a, e-a and the class
variants c-a to c-d). Our description parser pairs the unclosed quote with the next line's quote, producing the label
`x 0..*` and a second label made of the whole next statement (corpus `davinci-pct/gfe_coordination`, lines 42 and 43). The class parser is right.

### 15.5 Ports in a component of a class (`allowmixing`) diagram (CMP-09-port-class-mixing)

`allowmixing` with `interface "I" as I { members }`, `component "Srv" as S { port "p" as p ... }` and links `p -up- I`
is a CLASS diagram whose component is the **cluster** of section 6 (not a class box, not a member text): our build reads the
`port ...` lines as members, which is the corpus failure of the two `HL7Austria/.../interaction_overview` files
(T1: `port "List" as p1` words). Measured (a left to right, b top to bottom, e no links, f colour):

- Cluster `rect` `rx` 2.5, stroke `#181818` width **1**, fill `none` (the same with and without `skinparam componentStyle uml2`); the three tab `rect`s sit top right: 15 x 10 at (right - 20, top + 5) and two 4 x 2 at (right - 22, top + 7)
  and (right - 22, top + 11). A fill `#e97232bd` is `fill="#E97232"` plus `fill-opacity="0.741"` (189 / 255) on all four rects
  (f; also the corpus). `skinparam roundCorner 4` makes the radius 2.
- Each port is a `g class="entity"` named `S.p1`: its `text`s then a 12 x 12 `rect` (`#F1F1F1`, stroke `#181818` width 1.5).
  Left to right: the squares sit on the **left** border (centre x = cluster left + 3; the interfaces are on that side for `-up-`
  links), one per 42 px (a: y 62 and 104), the cluster is `36 + 42 (n - 1)` high (n = 2: 78; n = 4: 162, ELGA) with
  the first square 12 below the top; top to bottom they sit on the **bottom** border (b: x 41.5 and 75.5, y 119, cluster
  70 x 49). The cluster is about 9.5 wider than its bold title (32 for `Srv`).
- Labels: 14 px (12 under `defaultFontSize 12`), centred on the square: left to right the first label is above the
  square (baseline 15 above its top), the second below (13.5 under its bottom); with four ports (corpus ELGA) the first two
  are above and the last two below. Top to bottom the labels sit below the squares (baseline 144.5 for squares ending at 131).
  The rule that chooses above or below is derived for the left-to-right layout in graph-layout.md 19.7 (`CMP-09-port-label-side-lr`: the first
  ceil(n/2) labels above, the rest below, a single port below); the top-to-bottom case is all below. Unlinked ports are not specified.
- A link ends on the square's border (a: `M51.337,60.771 ... 86.998,71.829`, the right end at x 87).
**Implemented (decision 1358):** ports are `PORT` entities of a `COMPONENT` cluster in the class scene; sides by vertical position, outline `ceil(title + 9)` wide at port centre - 3 (- 16 when a label is wider than the title), a port box as wide as its label when that exceeds 12.
The same cluster and ports in a plain description diagram (c, d) are the CMP-09 shapes. A cluster of only ports with no link
is 32 x 78 (e). Rank placement of the interfaces against the ports is layout (LAY-15); it is not specified here.

## 16. Bare element lines and ArchiMate arrow words (spec session 3B, 2026-12-04; PRE-07-bare-element-lines, PRE-11-archimate-arrow-words, decision [1362](../decisions/1362-spec-round-3b.md))

### 16.1 Rule B1 (pinned): a bare element line is `actor Name ...`

A line that is a single name with decorations and no keyword is read as an **actor**: `Foo #fff` draws an actor (stick figure, `ellipse rx=8`, fill `#FFF`, name below) and the block is a description diagram. Probe `PRE-07-bare-element-lines` (26 blocks, 17 images):

| Line | Result |
|---|---|
| `Foo #fff`, `Foo #red;line:blue`, `Foo $undefined`, `Foo $a $b`, `Foo $t #fff`, `Foo <<s>>`, `Foo <<s>> #fff`, `"A B" #fff`, `foo #fff`, `1x #fff` | an actor; `<<s>>` shows `«s»` above, a tag adds nothing visible, `#colour` fills the head (`bare-two-tags` fill `#F1F1F1`: tags only) |
| `Foo-Bar #fff`, `foo.bar #fff` | **not actors** (correction of the first reading, implementation session, decision 1364): a class diagram with a **one-dash / one-dot link** between `Foo` and `Bar` (`foo` and `bar`), stroke `#FFF` from the colour, `stroke-dasharray:7,7` for the dot; a name that glues two words with `-` or `.` is the link `Foo - Bar` |
| `Foo` (name alone), `Foo Bar`, `Foo #fff $t` (a colour then a tag), `Foo #fff text`, `Foo # fff`, `Foo #ff` | error. `Foo` and `Foo Bar` and the three trailing forms: `Syntax Error? (Assumed diagram type: sequence)`; `Foo #ff`: `No such color (Assumed diagram type: component)` |
| `Foo #fff` after `class X` | `Syntax Error? (Assumed diagram type: class)` (the block is already a class diagram) |
| `Foo` after an element in a description block (`bare-repeated`, `bare-after-usecase-plain`) | `Syntax error: Foo (Assumed diagram type: component)`, at the bare line |
| `Foo #fff` after `usecase U` | an actor next to the use case |

So: a bare name needs at least a colour, a `$tag` or a `<<stereotype>>` to be an element; the order **stereotype, then tag, then colour** is the one accepted (`$t #fff` yes, `#fff $t` no). The same line with the keyword (`actor Foo #fff`) draws the identical image (`actor-equivalent`).
Corpus: the files that use `!$var` colours with bare names (`variables-as-in-case`) resolve the variable first, then read the line this way.
**Our need:** the description parser reads a keyword-less single-name line with decorations as `actor`; otherwise the usual unknown-line error. 0 files gained directly (feature case). **Implemented (decision [1364](../decisions/1364-non-graph-rules-implementation.md)):** `DescriptionParser.tryBareElement`; `Foo-Bar #fff` / `foo.bar #fff` and a coloured link after a class-diagram name are read by `ClassParser` (a glued link with a trailing colour); not done: after a bare actor, an undeclared link target is an actor (`bare-then-link`: ours draws a circle), and the `«stereotype»` above a bare actor moves the head down 17 (a description renderer gap).

### 16.2 Rule B2 (pinned for the 37 words probed): ArchiMate relation arrow words

The library's `Rel_` macros write the link as `$source $direction $target : "$label"` with an arrow assembled from `-`, `.`, `~`, `@`, `>`, `>>`, `|>`, `\\` and a direction word between the body halves. The oracle reads them as ordinary description arrows (probe `PRE-11-archimate-arrow-words`, 37 blocks,
`index.txt` maps block to word; every measurement below is from the stored SVG):

| Part | Rendering |
|---|---|
| body `-` / `--` | solid line, no dash |
| body `.` / `..` | dashed `stroke-dasharray:7,7` |
| body containing `~` (`~`, `~~`, `~->`, `<-~`, `-~`, `~UP->`, `<~LEFT~>`) | dotted `stroke-dasharray:1,3`; a single `~` is enough |
| head `>` (`-->`, `..>`, `~->`, `~~>`) | the usual filled arrow: a **5-point polygon**, fill `#181818` |
| head `>>` (`-->>`, `..>>`, `~~>>`, `->>`, `-RIGHT->>`) | a **small filled triangle**: 4 points, base 6, height 8 (`20.5,102.9 23.5,94.9 17.5,94.9`) |
| head `|>` (`--|>`, `~~|>`, `~DOWN~|>`, `-RIGHT-|>`) | a **hollow triangle**: 4 points, `fill="none"` (`~~|>` base 12, height 18) |
| tail `<` or `<<` (`<-~`, `<<--`, `<~~>`) | the same shapes at the source end (`<<--`: small filled triangle at the tail; `<~~>`: an arrow at each end) |
| `@` at a tail or head (`@--`, `@-->`, `@-->>`, `@->>`) | a **filled circle**, `rx = ry = 6`, fill `#181818`, at that end; combines with any other end |
| `\\` (two backslashes: `--\\`, `-UP-\\`, `..\\`) | a **one-sided half arrow** at that end (two lines from the tip: to `tip - 9u - 4n` and to `tip - 8u`, the line stops 8 short; correction of the first reading "no end decoration", decision 1364: the stored SVG has the two lines); `<--\\` draws the half arrow at the tail |
| `\` (one backslash, `--\`) | `Syntax Error? (Assumed diagram type: component)` at the link line |
| direction word (`-UP->`, `~DOWN~|>`, `-RIGHT-\\`, `.UP.>>`) | between the two halves of the body: the direction hint as in 7.1; the rest of the word is read as above |

Status: **pinned** for the 37 words (and so for every arrow the bundled `Archimate.puml` writes: `-->>`, `@-->>`, `--\\`, `~~|>`); combinations beyond the index (`@~->>`, `|>` with `@`) not probed. 0 corpus files gained: the two corpus ArchiMate files already pass; needed for the feature case and for the
arrow parser, which must accept `\\` as a decoration-less end and reject a single `\`.
