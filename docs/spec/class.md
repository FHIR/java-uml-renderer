# Class diagrams: syntax and drawing

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, `!pragma layout smetana`, SANDBOX). Written for
WP-3.1. Placement of boxes, ranks and spacing is in [graph-layout.md](graph-layout.md); this file covers what is
parsed and what is drawn inside and around a class box. Object and map diagrams are in [object.md](object.md).
Colours, fonts and the default text metrics are in [defaults.md](defaults.md). Clean-room: only our own probes and the
stored corpus were used.

## 0. Conventions

- `CLS-nn/x` cites `testdata/features/class/CLS-nn-<slug>/`, the block whose name starts with `x`, output in
  `official/<block>.svg`. `CLS-09` has an extra `ops.txt` listing the 52 operators and the block of each.
- A class diagram is recognised when the first element is a class-family keyword. A bare `A --> B` is a sequence
  diagram, so every probe declares its classes first.
- Sizes are SVG units. "Header" is the top compartment of a class box. Default font 14 px for names and members; the
  line pitch is 16.488 (14 px text).
- Known parse failures (the oracle draws an error image; our parser should reject the same input, or accept a superset):
  `class A <<S>> #pink [[url{t}]]` (CLS-01/q), `class A as B` without a quoted long name (CLS-01/u), `A:+f:int` with the
  marker directly after the colon (CLS-03/g), `class B<T> extends A<T>` (CLS-08/f), `A |>-- B` (CLS-09/38),
  `A --> B :` with an empty label (CLS-11/i), `-[#red;#blue]->` (CLS-16/s), `note right of A::g` (CLS-21/o),
  `A ()- I` where `I` is undeclared (CLS-24/a, b, j).

## 1. Declaration (CLS-01, CLS-07, CLS-08)

| Source | Result | Probe |
|---|---|---|
| `class A` | Box with a circle icon, name centred | CLS-01/a |
| `class "Long Name" as A` and `class A as "Long Name"` | Displayed name is the quoted text, link ends use the alias | CLS-01/b, c |
| `class A #pink`, `class A #FFAA00` | Box fill. Colour names map to the 6-digit value (`#pink` -> `#FFC0CB`), short forms keep short (`#FFAA00` -> `#FA0`) | CLS-01/d |
| `class A #red/blue` | Gradient fill, `url(#id)` with two stops | CLS-01/e |
| `class A #pink;line:red;line.bold;line.dashed(7,7);line.dotted(1,3);text:blue` | Inline style: border colour, thickness 2 for bold, dash array, text colour | CLS-01/e |
| `class A <<S>>` | Stereotype line above the name, section 9 | CLS-01/f |
| `class A <<(X,#FF7700) S>>` | Custom spot, section 10 | CLS-18 |
| `class a.b.C` | Creates clusters `a` and `a.b`; the qualified name is `a.b.C` | CLS-01/j |
| `class A` repeated | Same entity, no second box | CLS-01/g |
| Class name with `_`, digits, `$`, unicode letters | Accepted | CLS-01/h |
| `class A extends B`, `class A implements B, C` | Accepted; the keywords make the relations | CLS-08/g, h |

Kinds (CLS-07): `abstract class`, `interface`, `enum`, `annotation`, `exception`, `metaclass`, `stereotype`, `struct`,
`protocol`, `entity`, `class` all give a box of the same structure; they differ in the icon (circle) fill and the name
style:

| Kind | Icon fill | Name |
|---|---|---|
| class | `#ADD1B2` | normal |
| interface | `#B4A7E5` | italic |
| abstract class | `#A9DCDF` | italic |
| enum | `#EB937F` | normal |
| annotation | `#E3664A` | normal |
| exception | `#D94321` | normal |
| metaclass | `#CCC` | normal |
| stereotype | `#F7F` | normal |
| struct, protocol | `#F1F1F1` | normal |
| entity | `#ADD1B2` | normal |

The icon letter is C, I, A (abstract), E, @ (annotation), and so on; letters are drawn as vector paths (CLS-07/a to l).
An `enum` has one compartment of values (text at +6, no icons). An `entity` shows `*` marker lines as a black dot and
`--` as a full-width line of width 1 (CLS-07/k, CLS-10/a). The oracle uses `<<abstract>>` style via `abstract` keyword
only for the name and icon, not as a stereotype line.

Generics (CLS-08): `class A<T>` draws `T` in 12 px italic at the right of the name (+9), raised (y = 21.6 against the
name baseline 25 to 29) and widens the box by the generic's width; the header grows by nothing in height unless a
stereotype is present. Multiple generic parameters `<K, V>` are one text.

## 2. Box structure and metrics (CLS-02, CLS-04, CLS-05)

A class box is a `g class="entity"` with: a `rect` (fill from the palette, stroke `#181818` width 0.5), an icon
`ellipse` plus `path` (unless hidden), the name `text`, divider `line`s of width 0.5, then member `text`s.

| Part | Height | Notes |
|---|---:|---|
| Header, with icon | 32 | Circle r=11 centred at (box.x + 15, box.y + 16); name text baseline at y + 21.5 |
| Header, circle hidden (`hide circle`) | 26.488 | Name pad 3 above |
| Header with one stereotype line | 56.621 | Stereotype 12 px italic above the name |
| Header with two stereotypes (`<<a>> <<b>>`) | 70.754 | |
| Empty fields or methods compartment | 8 | |
| Compartment with n lines | 8 + 16.488 n | |

- Order: header, fields, methods. A divider `line` (stroke width 0.5) follows the header and the fields. If a class has
  **only fields** no second divider is drawn; with **only methods** the fields compartment is still a divider and an
  8-high empty compartment (CLS-02/c, d). An empty body `{}` gives the two empty compartments (header 32 + 8 + 8 = 48,
  as the default `class X`).
- Width: `max(29 + name width + 3, member left pad + widest member + 6)`. The header text is centred with a residual
  of up to 1 px against `x + w/2` (fit of the oracle's centring uncertain, see gaps). Member left pad is 6 for text
  members and 20 where a visibility icon is drawn.
- Members are single `text` lines at x = box.x + 6 (no icon) or box.x + 20 (icon); baselines at compartment top +
  13.1 + 16.488 k.
- A **method** is a member containing `(`; everything else is a field. `{field}` and `{method}` override (CLS-06/c, d).
- A blank line in a body is a blank row of 16.488 (CLS-02/g).
- Members by colon (CLS-03): `A : name` and `A : +method()` add to the class in order of appearance, mixing with a body
  gives body members first then colon members only if the class was declared earlier (CLS-03/e). Adding to an undeclared
  name creates a class (CLS-03/a). `A:+f:int` is an error (section 0).
- Separators in bodies (CLS-04): `--`, `..`, `==`, `__` each start a new compartment: `--` and `..` a width-1 line (`..`
  dotted 1,3), `==` two lines 2 px apart (a double line), `__` a thin line. A titled separator `-- Title --` adds a row of
  20.49 with the title centred between two lines. The compartments are not additional "fields/methods" compartments; the
  first separator is the first divider.
- Visibility (CLS-05): `+` public, `-` private, `#` protected, `~` package. When the marker is followed by a name the
  marker is **removed from the text** and an icon is drawn at x + 6 (size 11 by default): public a ring (stroke
  `#038048`; filled `#84BE84` for a method), private a square (`#C82930` stroke, `#F24D5C` fill), protected a diamond
  (`#B38D22`, `#FFFF44`), package a triangle (`#1963A0`, `#4177AF`). Fields use an unfilled (white) inner and methods the
  filled one. A **single character** member with a marker (`+x`) keeps the marker as text and draws no icon
  (CLS-05/h). `skinparam classAttributeIconSize 0` keeps the marker character as text at +6 with no icon; `20` makes
  the icon 16 px (radius 8); `5` makes it 0 wide (CLS-05/e, f, g).
- Modifiers (CLS-06): `{static}` and `{classifier}` underline the member, `{abstract}` makes it italic, they are
  removed from the text; an unknown `{foo}` stays as text.
- Members' text may contain Creole markup (bold, italic, colour); see text.md when written.

## 3. hide, show, remove (CLS-17)

| Source | Effect | Probe |
|---|---|---|
| `hide circle` | No icon; header 26.488, text pad 3 | CLS-17/a |
| `hide empty members` | Empty compartments removed: box is the header only (32) | CLS-17/b |
| `hide empty fields`, `hide empty methods` | Only the named empty compartment removed | CLS-17/c, d |
| `hide fields`, `hide methods`, `hide members` | The compartment is dropped (and its divider); `hide members` leaves the header | CLS-17/e, f, g |
| `hide stereotype` | Stereotype lines removed from all classes | CLS-17/h |
| `hide <<x>> stereotype` | Only classes with that stereotype | CLS-17/i |
| `hide A` | Class not drawn but its layout space is **kept**; links to it are not drawn either | CLS-17/m |
| `remove A` | Class not drawn and **removed from the layout** | CLS-17/n |
| `show` of the same targets | Undoes an earlier `hide` of the same thing | CLS-17/o |
| `hide unlinked`, `hide empty description` | **No effect** on class diagrams | CLS-17/r |

## 4. Relations (CLS-09, CLS-10, CLS-15, CLS-16)

All 52 operators of CLS-09 (listed in its `ops.txt`) draw; only `A |>-- B` errors. A relation is
`left_end body right_end`. Rank effects of the body length and the hint words are in graph-layout.md sections 3 and 4;
the end glyphs never change the rank.

| Source token | Glyph at that end | Probe |
|---|---|---|
| `<\|` / `\|>` | Hollow triangle 12 wide x 18 long (`extension`) | CLS-09/a |
| `*` | Filled diamond 8 x 12 (`composition`) | CLS-09/c |
| `o` | Hollow diamond (`aggregation`) | CLS-09/d |
| `<` / `>` | Filled arrow 8 x 9 (`dependency` when dotted) | CLS-09/e |
| `<<` / `>>` | Open (two-line) head 6 wide | CLS-09/f |
| `+` | Circle r=8 with a plus (`nested`) | CLS-09/g |
| `x` | Two crossing lines | CLS-09/h |
| `#` | Square 10 x 10 | CLS-09/i |
| `0` | Circle r=6 | CLS-09/j |
| `}`, `{` | Crow's foot (three lines) | CLS-10 |
| `()` , `(0)` | Lollipop, section 8 | CLS-24 |

- The body `--` is solid, `..` dashed with array 7,7 (see the arrow style table), `-` or `.` single is a rank constraint.
- `A <-- B` has the head near A and keeps A above B. `data-entity-1` is the left operand, `data-entity-2` the right
  operand, regardless of the head side (CLS-09/e). The `link` group carries `data-link-type`: `dependency`, `extension`,
  `association`, `composition`, `aggregation`, `crowfoot`, `nested`.
- Combinations at both ends (`<|--|>`, `*--o`, `o--*`, `}o--o{`, `||--|{`) draw both glyphs (CLS-09, CLS-10/a to f).
- The path ends where the head begins; the head polygon tip touches the node border (within 0.05). The path starts
  about 0.3 outside the source box.
- Style in brackets: `[dashed]` array 7,7, `[dotted]` 1,3, `[bold]` width 2, `[thickness=N]`, `[#colour]` (colour names
  map as in section 1: `#red` -> `#F00`), and combinations separated by commas, in any order (CLS-16/a to h, t).
  `skinparam ArrowColor`, `ArrowThickness` give the same (CLS-16/m, n); `skinparam ArrowFontSize` changes the label
  font. The semicolon form `-[#red;#blue]->` errors.
- Crow's foot (CLS-10): `||`, `|o`, `o|`, `}o`, `o{`, `|{`, `}|` end glyphs; lines are perpendicular bars and fan
  lines of the same colour as the edge; `entity` boxes with `*` primary-key bullets are in CLS-07/CLS-10.
- Labels (CLS-11): `A "1" -- "0..*" B : text`; the edge label is placed right of the edge 13 px from it (positions in
  graph-layout.md 11.1); the end labels are 13 px text near the end boxes. A label may contain `\n` for several lines
  and Creole. An empty label (`: `) errors. The direction markers `<`, `>` in the label are removed without glyph
  (CLS-12, graph-layout.md 11.1).

## 5. Packages (CLS-19, CLS-20)

- `package P { ... }` draws a `g class="cluster"` with a folder outline (tab 22.488 high, stroke `#000` width 1.5 for the
  default style) and the title in the tab. Layout padding is in graph-layout.md section 8.
- Styles: `package P <<Frame>>` rectangle with a corner tab; `<<Rectangle>>` a plain rectangle; `<<Folder>>` folder;
  `<<Node>>` a 3D box; `<<Cloud>>` a cloud path; `<<Database>>` a cylinder. A stereotype-selected style draws the border
  `#181818` width 1 and does **not** print the stereotype; `skinparam packageStyle X` instead uses stroke `#000` width
  1.5 (CLS-19/a to h, n).
- `#colour` after the package name fills the body (CLS-19/i). `skinparam package { BackgroundColor ... }` also works.
- `namespace N { }` is accepted and behaves as a package with qualified names (CLS-20/a); `set separator ::` or `none`
  changes how dotted names become clusters (CLS-20/b, c).
- Nested packages repeat the padding per level; an empty `package P {}` is not drawn but reserves room; `package P` without a
  body is an ordinary node (a folder-shaped entity 50.5 x 39.5, CLS-19/v).

## 6. Notes (CLS-21)

Placement and sizing in graph-layout.md section 12. Syntax accepted: `note left of A`, `note right of A`, `note top of
A`, `note bottom of A` (one line or `end note` block), `note "text" as N` plus `N .. A` or `N - A`, `note on link` (and
`left|right|top|bottom on link`), notes on packages, `note ... of A : one-line`. Note text supports `\n`, Creole, and
`<<` handled as text. The note fill is `#FEFFDD`, stroke `#181818` width 0.5, corner fold 10. Floating note linked with
`..` draws like a top note with a pointer; there is no separate `link` group for the pointer, but a note linked to a
**package** has a dashed `link` group (CLS-21/u). Member notes (`A::f`) are errors. `hide` has no effect on notes.

**Update (M5, 2026-12-03).** Placement, order among siblings, the hint-block rule, pointer tips, floating notes with one or
two links, notes on links and notes in packages are specified in graph-layout.md section 17 (probes LAY-23 to LAY-31).
A floating note joined by `-`, `...` or `-->` is drawn like the `..` one (pointer, no link element, LAY-25/e to g, q); with
two or more links it stays a free note with one dashed `association` link per target (LAY-25/h).

## 7. Links and hyperlinks (CLS-23)

`[[url]]`, `[[url label]]`, `[[url{tooltip} label]]` and `[[{_blank}url label]]` produce an `a` element with `target="_top"`
(or the given target), `href`, `xlink:href`, `xlink:type="simple"`, `xlink:actuate="onRequest"`, `xlink:show="new"`,
`title` and `xlink:title` (the tooltip, or the url when none). On a class or package declaration (CLS-23/a to c, i, j, l)
the link wraps the whole entity and nothing is underlined. Where the link is **text** (a member, a relation label, a
note, a name, text inside a body: CLS-23/d, e, f, h, m) the link text is drawn underlined. Relative urls and `#anchor`
are kept verbatim (CLS-23/g, l). `class A <<S>> [[url]]` is accepted (CLS-23/k); with a colour the combination
`#pink [[url{t}]]` errors (CLS-01/q). Sanitising of URLs is a security rule (SEC-03), not a layout rule.

### 7.1 Anchor structure of a class-level link (CLS-23-class-link-anchors, measured 2026-12-03)

The class-level `[[url]]` is not one `a` around the whole box. Every `a` of one box carries the same attributes
(`href`, `title` = the tooltip or the url, `target`) and they are laid out as a sequence inside `g class="entity"`:

- **One `a` holds a run of drawn items** (box rectangle, circle and its letter, stereotype and name texts, divider
  `line`s, member texts, the closing `line`). The run is cut only by a **visibility glyph**: each member that draws a
  glyph (the `+ - # ~` icons and the `*` bullet) is drawn as `g data-visibility-modifier="..."` holding its **own** `a`
  with the glyph shape only (`ellipse`, `rect` or `polygon`). The `a` of the surrounding run closes just before that `g`
  and a new one opens just after it. (Implemented 2026-12-03, decision 1333; the member-link split of g is not.)
- So a box with glyph members reads: `a`(header run up to and including the first divider) `g`(`a`(glyph)) `a`(text of
  member 1) `g`(`a`(glyph)) `a`(text of member 2 and the following divider lines) and so on. The last `a` ends with the
  closing divider `line`. Rows that draw no glyph (plain members, `-- text` rows, single-character `+x`, every member
  when `classAttributeIconSize 0`, a blank row) stay inside the run of the neighbouring text; a box with no glyph
  members is one `a`.
- `--`, `..` separators and titled separators do not cut the run (CLS-23-class-link-anchors/e).
- Text counts for the comparator per `a`: the header `a` reads `<stereotype> <name>` (with the divider), each glyph `a` is
  empty text, each member `a` is the member text (consecutive plain rows share one `a`).
- A link written on a **member** (`+f1 [[url2]]`) is an `a` of its own **beside** the class `a`s, never nested: the
  class `a` closes before the member link text and a new one opens after it (CLS-23-class-link-anchors/g).
- Tooltip and label: `[[url{tip} label]]` gives `title` = `tip` on every `a` of the box and the label is not drawn
  (f). Without a tooltip the title is the url.
- `enum`, `interface`, `abstract class` follow the same rule (h). `hide circle` (i), `hide members` (m) and a class
  without members (k) do not change it.
- **Objects and maps with a braced body that has rows draw no `a` at all** for a class-level `[[url]]` (l: `object O [[u]] { k = 1 }`,
  `map M [[u]] { a => b }`); a bodiless `object P [[u]]`, one with an empty `{ }` body, and one whose rows come from later
  `name : value` lines keep one `a` around the box (corpus: idea4rc, RelatedPersonConsent). Implemented in `EntityBox`, decision 1333.
- A package link wraps the tab only (`path`, `line`, title), not the contents (p).

Corpus: only the `hl7-eu/imaging-r4` family draws glyph members under a class-level link (five official files: example-
semi-structured, example-structured-base, example-structured, data-format-basic-metadata, example-unstructured).
A comparator "link" is one `a`, so a single-`a` box fails every one of them.

## 8. Lollipop, association class, diamonds (CLS-24, CLS-29)

- `A ()- I` and `A -() I` with `I` declared: the interface end is drawn as a small circle (16 x 16 entity, or 10 x 10
  for the `Ilol` form) on the edge end; `-(0)-` both ends (CLS-24/c to g).
- `(A, B) .. C` creates the association class: a hidden node between A and B (the generated node), links A-node,
  node-B and a dashed link node-C (CLS-24/h, i).
- `diamond D` and `circle C` declare n-ary association nodes: a diamond about 24 tall that occupies a rank, a circle
  about 16 across; `<> D` is **not** recognised (CLS-29/a to d).

## 9. Stereotypes (CLS-01/f, CLS-17/h)

`<<name>>` after the class name adds a line in 12 px italic, text `«name»`, centred above the class name; header height
section 2. Several stereotypes stack. Stereotype-specific skinparam (`BackgroundColor<<x>>`) recolours that class.

## 10. Custom spot (CLS-18)

`class A << (X,#FF7700) Name >>` draws the icon circle in `#FF7700` with the letter `X` and the stereotype text
`Name`. Without a colour the default class colour applies.

## 11. Class skinparams (CLS-27, CLS-28)

| Parameter | Effect | Probe |
|---|---|---|
| `skinparam class { BackgroundColor, BorderColor, FontColor, FontSize, FontName }` and flat `classBackgroundColor ...` | Box fill and stroke, name text (FontSize changes the **name only**) | CLS-28/a, b |
| `BackgroundColor<<x>>`, `BorderColor<<x>>` | Per-stereotype | CLS-28/c |
| `ClassAttributeFontSize/Color/Name`, `ClassStereotypeFont*` | Members and stereotype text | CLS-28/d, e |
| `ClassHeaderBackgroundColor` | Fills a rectangle behind the header | CLS-28/f |
| `roundCorner N` | Rectangle `rx` = N/2 | CLS-28/g |
| `shadowing true` | Adds a `filter` shadow (random id) | CLS-28/h |
| `classBorderThickness N` | Border width | CLS-28/i |
| `monochrome true` | Icon fills `#C2C2C2` and grey palette | CLS-28/j |
| `<style> classDiagram { class { ... } } </style>` | Works like skinparam | CLS-28/k |
| `skinparam handwritten true` | Changes the drawing (wobbly paths) | CLS-28/l |
| `sameClassWidth true` | **No effect** | CLS-27/a |
| `minClassWidth N` | Minimum box width N (ignored when the box is already wider) | CLS-27/b, c |
| `classAttributeIconSize` | See section 2 | CLS-05/e to g |

### 11.1 Which font setting reaches which text (CLS-28-class-font-routing, CLS-28-class-font-order-matrix; 2026-12-03)

A class box has three text roles: the **name** (header line(s), including the second line of a display name written
`"A\n<<B>>"`, whose `<<B>>` is drawn as plain `«B»` in the name role, and the generic `<T>`), the **stereotype** (`«S»`
line, the name of a custom spot) and the **members** (field and method rows, enum values, titled-separator text).
Each role has four independent properties: size, family, colour, style. Defaults: name 14, stereotype 12 italic, members
14, colour `#000`, family inherited.

Which setting writes which role:

| Setting | Name | Stereotype | Members |
|---|:-:|:-:|:-:|
| `defaultFontSize/Name/Color` | yes | yes (the value, not 12) | yes |
| `classAttributeFontSize/Name/Color/Style` (also `skinparam class { AttributeFontSize ... }`) | **yes** | **yes** | yes |
| `classFontSize/Name/Color/Style` (also `skinparam class { FontSize ... }`) | yes | no | no |
| `classStereotypeFontSize/Name/Color/Style` | no | yes | no |
| `<style> classDiagram { class { FontSize ... } }` | yes | yes | yes |

- `defaultFontStyle` is not a parameter (no effect, CLS-28-class-font-order-matrix/style-only-default).
- **Last writer wins, per role and per property, in document order.** A later `classAttribute*` replaces an earlier
  `class*` on the name, an earlier `classStereotype*` on the stereotype and an earlier `default*` on all three. A later
  `class*` replaces an earlier `classAttribute*` on the name only (stereotype and members keep the attribute value); a later
  `classStereotype*` replaces the stereotype only; a later `default*` replaces **everything earlier** on all three roles,
  including the more specific ones. Unwritten properties keep the value another setting gave them.
  Examples (size, `class 16 / attr 9 / stereo 8 / default 20`, name-stereotype-member): `class, attr` 9-9-9; `attr, class`
  16-9-9; `attr, stereo` 9-8-9; `default, class` 16-20-20; `class, default` 20-20-20; `only class` 16-12-14;
  `only attr` 9-9-9. Colour follows the same table; style differs only in that the stereotype's default italic is
  **replaced** by an explicit style: `classAttributeFontStyle bold` draws the stereotype bold and upright, `plain` draws it
  upright.
- Stereotype-scoped forms (`classAttributeFontColor<<S>>`, `classFontColor<<S>>`) act the same way for the classes
  carrying `<<S>>` only: `classAttributeFontSize<<S>> 9` reaches name, stereotype and members of the `<<S>>` class and leaves
  the others at 14; `classFontColor<<S>>` and `classFontSize<<S>>` reach that class's name only (CLS-28-class-font-routing/zb, zc).
- `<style>` and skinparam compete by position as well: the later wins (y, z). A style `class` rule reaches all three roles, unlike
  `classFont*`.
- Roles that are **not** reached by any of these: relation labels (`ArrowFont*`, 13), notes, package titles, objects and
  maps (their text stays 14 even with `classAttributeFontSize` set, CLS-28-class-font-routing/o; they read the `object` font
  group only).
- The letter in the spot circle takes the colour of `defaultFontColor`, not of any class font role.
- The box measures what it draws: `classAttributeFontSize 9` shrinks name, stereotype and members together, which is how a
  corpus diagram with `defaultFontSize 10` and `classAttributeFontSize 9` shows every class text at 9.
- Corpus (13 files set `classAttributeFont*`; 4 are in the scorecard and fail T1, the other 9 are not scored: `hl7-eu/imaging-r5` and `oijauregui` copies):
  `hl7-eu/imaging-r4` data-format-basic-metadata, data-format-section-structured, example-unstructured (`defaultFontSize 10`,
  `classAttributeFontSize 9`: name, `«stereotype»` and members at 9) and `medcomdk` fhir-henvisning-logisk-model (names,
  stereotype and members at 10 in `#3D4E63`, name bold from `classFontStyle bold`; header fill from `ClassHeaderBackgroundColor`
  is unchanged).

### 11.2 Arrow settings under the class group (CLS-16-class-arrow-group)

In a class diagram the `class` group also carries the link settings: `skinparam class { ArrowColor ... }` is the same
as `skinparam classArrowColor ...`, and likewise `ArrowThickness`, `ArrowFontColor`, `ArrowFontSize`, `ArrowFontName`,
`ArrowFontStyle`. They colour the line **and the arrow head** (head fill and stroke) and set the label font; thickness
applies to the line only (the head stays 1). They compete with the plain `ArrowColor` by position, last wins (e, f).
The stereotype-scoped `classArrowColor<<S>>` has no effect on links (g), and a `component { ArrowColor }` block also
colours links of a class diagram (i). Implemented 2026-12-03 (decision 1333): `ClassLook` reads the `arrow`, `classarrow` and `componentarrow` groups and the last
written wins.

## 12. Layout-related rows covered elsewhere

CLS-13 (hints), CLS-14 (hidden), CLS-15 (arrow length), CLS-22 (`together`) and CLS-26 (`nodesep`, `ranksep`) are
specified in graph-layout.md (LAY-03, LAY-04, LAY-02, LAY-13, LAY-11). CLS-25 (`linetype`) has **no effect**
(graph-layout.md 11.3; CLS-25 a to f are identical).

## 13. Package sizes (CLS-19)

Measured outer boxes for a package holding one `class A` (box 36 x 48): default folder 68 x 107 (6 + padding, tab 22.5),
Rectangle/Frame/Folder/Node/Cloud/Database each differ by a few pixels in the title band; the exact numbers are in
`official/` for CLS-19/a to h and should be taken from there by the fixture test rather than a formula.

## 14. Gaps

- The header name centring (x of the name text against the box centre) has a residual of about 1 px that was not
  fitted to a formula; the oracle seems to centre on the text width including the generic and spot.
- `classAttributeIconSize` between 0 and 20 is sampled at 0, 5, 20 only.
- Package style sizes are listed, not fitted; `skinparam package*` variants not exhaustive.
- Creole inside members, link underline and tooltip details belong to the text and links specs.
- Qualified associations `[q]` were not probed (zero corpus use).
- Arrow-head geometry: sizes are measured on a few edge directions; heads on diagonal edges are rotated polygons whose
  exact corner coordinates are not fitted.
- Name family (`FontName`) routing was measured on name and stereotype only; members under a font family were not part of
  the order matrix. `classFontStyle` / `classAttributeFontStyle` take `bold`, `italic`, `plain`; combined values untested.
- Whether a later `defaultFont*` also replaces earlier specific font skinparams of other families is true for sequence
  participants and description components (one probe each, 2026-12-03) but no corpus file relies on it; see 11.1.

