# State diagrams: observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-4.1. This describes
what the output looks like and what input the oracle accepts, not how it is produced. Clean-room: every
statement comes from probes we wrote (`testdata/features/state/`), from the corpus, and from the public
language documentation used only as a list of feature names.

Related: [defaults.md](defaults.md) (palette, fonts, canvas), [oracle-svg-structure.md](oracle-svg-structure.md)
(markers), [description.md](description.md) (clusters, notes and link heads share geometry with it),
[sequence.md](sequence.md) (format example). Numbers settled there are repeated only where this document
adds a condition.

Corpus weight (features.md): states are rare in the FHIR corpus (STA-01 14 files, STA-02 about 13, STA-04
about 6, STA-05 about 4, STA-06 none). Priorities follow: STA-01 to STA-03 first.

## 0. Conventions

- A probe is cited as `STA-nn/image`: folder `testdata/features/state/STA-nn-<slug>/`, source `case.puml`
  (one `@startuml <image>` block per variant), output `official/<image>.svg`. A block the oracle rejects has
  no SVG; `official/oracle.json` lists the error. Those blocks are deliberate cases: our parser must fail on
  them too. Folders are indexed in section 12.
- Lengths are SVG user units. `tw` is a measured text width (the oracle's `textLength`; a single glyph has
  no `textLength` attribute, see defaults.md). Line pitches: 14 px = 16.488, 13 px = 15.311, 12 px = 14.133.
  `n` is the number of text lines.
- "Exact" means every probe checked agrees to within 0.01.
- Root `data-diagram-type` is `STATE`. Canvas: the far edge of the last box plus 16 in both directions
  (STA-08/b: boxes end at 124 and 62, canvas 140 by 78). When the last object is an end ring the canvas is
  18 beyond its bottom edge (STA-02/a: ring bottom 180, canvas 198); when the outermost object is a
  composite the canvas adds 8 on the right and 24 below, as in description.md section 3.

## 1. Source recognition and errors

- The diagram is `STATE` when it has any `state` declaration, a `[*]` pseudo state, or a `[H]` / `[H*]` token
  (STA-02/a, STA-05/d). `A --> B` alone is a sequence diagram (description.md section 1).
- `state Name`, `state "Long name" as Alias`, `state Alias : text` (description line), `Alias : text` after
  declaration (repeatable; each is one description line), `state X <<stereo>>` (STA-01/a to k).
- A name may be a bare word or quoted. `state ""` is an error (STA-01/n-empty-name-error).
- `state A [` ... `]` bracketed bodies are an error here (STA-01/l-body-brackets): the oracle falls back to
  a sequence diagram and reports a syntax error. Description lines use `:` only.
- Undeclared names used in a transition are created as plain states (STA-03/a).
- Transitions: `A --> B`, `A -> B`, `A ..> B` (not allowed between composites, see 6.4), `A -[#red]-> B`,
  `A -[dashed]-> B`, `A -[bold]-> B`, `A -left-> B` and `-l->` (direction hints, section 5), `: label` after
  the target (STA-03/a to m). Label text is Creole; `\n` is a line break (STA-03/g, j).
- Pseudo states: `[*]` (start when source, end when target), `[H]` (history), `[H*]` (deep history),
  `<<choice>>`, `<<fork>>`, `<<join>>`, `<<entryPoint>>`, `<<exitPoint>>`, `<<end>>`, `<<start>>`
  (STA-05). `<<inputPin>>` and `<<outputPin>>` are a syntax error (STA-05/j-pins-error).
- Composite: `state X { ... }`; `--` or `||` on a line of its own inside the body splits concurrent regions
  (section 7). Dotted names `A.b.c` are a nesting shorthand (section 6.5).
- `[*] --> P.q.r` (dotted target used before any declaration) is a syntax error and falls back to a sequence
  diagram (STA-04/s-dotted-in-transitions). Declaring the dotted composite first and then linking
  `P.q --> X.y` to an undeclared dotted name gives `Declare a dotted state under 'X' to reference 'X.y'`
  (STA-04/t-dotted-explicit-then-use). A declaration such as `state X.z` can appear later in the block.
- A star with a colour (`A --> [*] #red`) is an error (STA-02/i2-star-colour-error); a colour on a declared
  state (`state A #pink`) is accepted.
- `hide empty description` is accepted and changes the drawing of empty states (section 3.3).
- `left to right direction` is accepted (STA-03/i, STA-02/g, STA-05/c).
- Case insensitivity and Creole in descriptions follow the sequence rules; one description line per `:`
  statement.

## 2. Canvas and spacing

- A first element starts at x=6, y=12 (top margin 12, left margin 6) for diagrams without a title; the
  start disc centre is at y=22 (disc top at 12).
- Vertical rank gap (bottom edge of one box to the top of the next in a top-to-bottom chain): plain boxes 36
  (STA-03/l-chain: A bottom 62, B top 98, C top 184, B bottom 148). Start disc bottom to next box top: 40
  (STA-02/a: 32 to 72). Box bottom to end ring top: 36 (122 to 158; ring centre 169, r=11).
- A labelled rank grid uses `2 * ceil(ranksep / 2) + m` for a gap, with `m` the largest label slot there
  or 1 for a gap without a label. See [width-fit G1](width-fit.md#3-g1-rank-gaps-in-a-labelled-diagram) for the
  measured gaps, including notes on links. A separately laid-out composite uses the labels in its own grid.
- The cross-axis gap between ordinary boxes on a rank defaults to 18 (STA-08/b: boxes at 6 and 74).
  In left to right the rank gap runs horizontally and follows G1.
- Centring: single elements are centred on the rank axis; children of a rank are laid out left to right in
  declaration order with 18 between boxes (STA-02/b-two-starts, STA-03/m-fan).

## 3. States

### 3.1 Plain state box (STA-01/a to o)

- Element group `entity`, `data-qualified-name` the state name (dotted path inside a composite, e.g. `C.A`).
- `rect` rx=ry=12.5, fill `#F1F1F1`, stroke `#181818` width 0.5.
- Width `W = max(50, tw + 20)` where tw is the widest of the name line and each description line
  (STA-01/d-alias-forms: tw 87.063 gives W=107.063; STA-01/b-description-lines: the widest description line, tw 140.854, gives W=160.854, so description lines count too).
- Height: `H = max(50, header + descLines*16.488 + 10)` with `header = n*16.488 + 10` where n is the number of
  name lines (STA-01/b: 26.488 + 2 x 16.488 + 10 = 69.465). With no description the box is 50 high (header 26.488 plus the empty body).
- A horizontal `line` separates the header from the body at `y_top + header` (STA-01/b: y=38.488 for a one
  line name at y_top=12). It is drawn even when the body is empty.
- Name text: centred, `x = left + (W - tw)/2`, first baseline `y_top + 18.535` (30.535 at top 12; the name is
  not bold). Multi-line names repeat at pitch 16.488 (STA-01/a).
- Description lines: left aligned at `x = left + 5`, first baseline `header_bottom + 18.535` (STA-01/b: 38.488 to
  57.023, then 73.512), pitch 16.488.
- Stereotype `<<s>>` is not drawn on a state box (STA-01/h-stereotype); it only selects `skinparam ...<<s>>`
  overrides (section 9).
- Colour `state A #pink`: fill `#FFC0CB` (names normalised to short hex as in sequence.md) (STA-01/e).
- Alias form `state "Long name" as L`: the box shows the quoted text; links use `L`; the
  `data-qualified-name` is `L` (STA-01/d; `state ua as "x"` is accepted too, and `state "Plain"` without alias uses the text as name).
- Multi-line names with `\n` are separate text lines (STA-01/a).
- Creole in descriptions is applied (STA-01/i).
- Implicit states (created by a transition) are plain boxes (STA-01/g); a `[[url]]` on a state wraps it in a link (STA-01/k); `A : text` after the first use is accepted (STA-01/m).

### 3.2 `hide empty description` (STA-01/f, p-hide-empty-widths, STA-07/m)

- An empty state (no description, not composite) is drawn as a plain `rect` (no group, no header line), rx
  12.5, width `max(50, tw + 10)`, height `max(40, textHeight + 10)`. The name block is centred in the rectangle
  and its lines are left-aligned. At the default font, `textHeight = n * 16.4885` and the one-line baseline is
  top + 25.5. A state with a description keeps the full header drawing. Probes: STA-01/f, p and STA-10/a, b.
- It does not apply to composites (STA-04/r-composite-hide-empty).

### 3.3 Dotted names (STA-01/q-dotted-leaf-names, STA-04/i-dotted-name)

- `state A.b.c` creates the implicit composites `A` and `A.b` (clusters with bold titles) and the leaf `c`
  inside. The leaf shows only its last segment as text. `data-qualified-name` carries the full path.
- Implicit composites have the same drawing as explicit ones (section 6).

## 4. Start, end and pseudo states

### 4.1 Start and end (STA-02)

- Start: `g class="start_entity"` with `data-qualified-name=".start."` (inside composite `C`: `C..start.C`), one
  `ellipse` r=10, fill and stroke `#222`, stroke width 1.
- End: `g class="end_entity"` `.end.`: `ellipse` r=11 fill none stroke `#222` width 1, plus `ellipse` r=6 fill
  `#222` (STA-02/a). (The legacy activity ring uses stroke width 1.5, see activity-legacy.md.)
- Each `[*] -->` creates its own start; each `--> [*]` its own end (STA-02/b, j). A star as both ends of one
  link draws a start and an end (STA-02/j-star-to-star).
- `<<end>>` stereotype on a declared state draws the end shape (STA-05/g).
- A link label on a start or end link is placed as for any link (STA-02/d).
- `StartColor` / `EndColor` inside `skinparam state` are ignored (STA-08/a): the discs stay `#222`.

### 4.2 Choice, fork, join (STA-05/a, b, c, h, i, k-n)

- Choice (`state c <<choice>>`): `g entity`, a `polygon` diamond 24 by 24 (points centre +-12), fill
  `#F1F1F1`, stroke `#181818` 0.5. No text.
- Fork and join (`<<fork>>`, `<<join>>`): a `rect` 80 by 8 in top-to-bottom, 8 by 80 in left-to-right, fill
  `#555`, stroke none, with no `g` wrapper (STA-05/b, c). Sets of links to one bar fan across the bar width.
  Left to right the bar is drawn at the left of a 16-unit slot and centred across its fan. Top to bottom
  the bar is drawn at the top of a 24-unit slot. Colour via `#colour` on the state sets the fill (STA-05/l).
  See [width-fit F1](width-fit.md#4-f1-fork-and-join-bars-left-to-right).
- Labels on links leaving a choice are placed beside each link, left or right depending on the side
  (STA-05/h-choice-labels: `yes` at x=55, `no` at x=85 around the diamond centre 65; the two links leave
  the diamond as curves bending outward).

### 4.3 History (STA-05/d-history, e-history-inside)

- `[H]` and `[H*]` (STA-05/d): `ellipse` r=11, fill `#F1F1F1`, stroke `#181818` 0.5, with the text `H`
  or `H*` (14 px, centred) on its own, no group; as link ends they are ordinary link targets.

### 4.4 Entry and exit points (STA-05/f)

- `<<entryPoint>>`: ellipse r=6, stroke width 1.5. `<<exitPoint>>`: the same with an X drawn inside. On the
  border of a composite when declared inside it.

## 5. Transitions (STA-03)

- Group `g class="link"`, `data-entity-1`, `data-entity-2`, `data-link-type="dependency"`; a `path` (cubic
  curve) and a `polygon` arrow head; stroke `#181818` width 1.
- Head: a 5-point polygon, length 9, half width 4, notch 5 back from the tip (STA-08/c, vertical shaft:
  tip 31,116.645; sides 27 and 35 at 107.645; notch 31,111.645); fill is the link colour, stroke width 1.
- Dash: `..>` draws `stroke-dasharray`; `-[dashed]->` and `-[dotted]->` likewise; `-[bold]->` thicker;
  `-[#red]->` coloured stroke and head fill (STA-03/e, f).
- Label: 13 px text beside a vertical shaft, left aligned at `x = shaftX + 2` (STA-02/d: x=33 for a shaft at
  x=31), vertically centred in the gap (baseline 68.568 for the gap 32 to 91 of STA-02/d, i.e. gap middle
  + 7). Multi-line labels stack at 15.311 (STA-03/g).
- Reverse links in a two-state graph are drawn as two curves bowed apart, labels on the outer side
  (STA-03/a, h).
- Self transition (STA-03/c-self): a small loop on the right side of the box (reaches x=74 for a box ending
  at 56), label at x=76 to its right.
- Direction hints `-up->`, `-down->`, `-left->`, `-right->` and the first-letter forms steer the rank
  relationship (STA-03/b). `-l->` on a target puts it to the left on the same rank; if hints conflict the
  oracle keeps drawing without error.
- Chains place states one rank per transition; fan-outs put targets on one rank (STA-03/m).
- Guard syntax `[x>0]` in a label is plain text (STA-05/a shows `[x>0]` verbatim).
- `skinparam ArrowColor`, `ArrowThickness`, `ArrowFontColor` apply (STA-08/c: stroke and head `#F00`, stroke
  width 3, head unchanged in size).

## 6. Composite states (STA-04)

### 6.1 Drawing

- `g class="cluster"` `data-qualified-name=C`. Contents in drawing order: a header `path` (rounded top:
  `M x+12.5,y L x+W-12.5,y A12.5 ... L x+W,top+26.488 L x,top+26.488 ... `) filled `#F1F1F1`; an outline
  `rect` rx 12.5, fill none, stroke `#181818` 0.5; a divider `line` at `y + 26.488` across the width; the
  title text centred, 14 px, first baseline `y + 18.535`.
- Header height 26.488 for a one-line title (n*16.488 + 10).
- Children are inside the cluster group when declared in the body; their `data-qualified-name` is
  `C.child`.
- Children margins: left 6, right 19, top 11 below the header line, bottom 15 (STA-07/g: header bottom 38.488, first child top 49.488; in a concurrent composite the first child top is
  55.488, STA-06/a).
- Width `W = max(childrenWidth + 25, titleWidth + 20)`; height = header + 11 + children + 15.
- With a description line inside a composite (`C : text`) the text is drawn under the header (STA-04/p-description-inside, d-with-description).
- Composite colour: `state C #lightblue` fills both the header path and the body path
  (STA-04/h-colour; STA-08/j: a header path and a body path both take the fill, the outline `rect` stays
  fill none).
- Stereotype on a composite: not drawn (STA-04/n-composite-stereotype). `[[url]]` wraps the group in a link
  (STA-04/o-composite-url).
- Empty composite `state C { }` draws header plus a body of default height (STA-04/j-empty).
- Depth: nesting continues with the same margins (STA-04/c-nested, l-depth3).
- A start inside a composite is `C..start.C` with the disc inside the margins (STA-04/m-star-internal).

### 6.2 Links to composites (STA-04/e-edge-to-composite, f-edge-crossing)

- A link to a composite ends on its outline (clipped at the rect), with the head touching the border. The
  composite then takes part in ranking as one box (STA-04/q: two composites linked vertically).
- A transition label takes the middle of the doubled rank span. A separately laid-out composite counts as one rank.
  A label on that rank uses the middle of the composite slot. See [width-fit L1](width-fit.md#6-l1-the-rank-of-a-label-node).

### 6.3 Layout inside

- Children are ranked as a separate graph inside the cluster; the cluster is as wide as that layout plus the
  margins. A transition from outside to a child crosses the border (STA-04/f).
- Reverse the creation order of members in a ranked composite, then apply flat-link adjacency. Unlinked children
  inside a separately laid-out body keep their declaration order. A common external start can align its sibling targets
  on one rank, centred over the following nested composite (STA-09/g–j).
- In a single-region composite, a top-to-bottom self-loop label starts 20 units after the rounded state slot
  and the frame leaves 17 to the right of that label (STA-09/m).
- The stored top-level probes establish target creation order in the initial depth-first walk (O3 in
  [width-fit.md section 17](width-fit.md#17-o3-the-initial-order-replaces-o1s-statement-order)).
  The renderer still seeds the walk in statement order with priority for composite targets. The O3 trial
  dropped T2 on a state diagram with antiparallel transitions and an attached note
  ([decision 1389](../decisions/1389-width-fit-rules-implementation-2.md)).

### 6.4 Dotted names in transitions

- See section 1: an undeclared dotted state in a link is a syntax error (STA-04/s, t); declare it with
  `state P.q.r` first.

## 7. Concurrent regions (STA-06)

- `--` (horizontal division) or `||` (vertical division) lines inside a composite.
- The composite is divided: after the first region the remaining regions' children are named
  `C.CONC1.B` (STA-06/a), `C.CONC2.X` for the third, and so on (STA-06/c). The first region keeps `C.A`.
- Separator: a `line`, stroke `#181818` width 1.5, `stroke-dasharray="8,10"`. `--` is horizontal across the
  inner width (x from 5 inside the left to 5 inside the right: 11..86 for a 95 wide cluster at x=6), at
  `y` between regions (STA-06/a: line at y=121.488 between child bottoms 105.488 and 133.488, the midpoint).
  `||` is vertical (STA-06/b: x=78, y from header+5 to bottom-5, between region content at 68 and 85).
- Region children are centred in their region (STA-06/a).
- Stacked regions (STA-06/a, c): child tops at 55.488, 133.488, 211.488 (pitch 78 = 50 + 28); separators at
  121.488 and 199.488, 16 below the previous child bottom and 12 above the next child top; two regions give
  a cluster 192.488 high, three 270.488.
- Transitions across regions are allowed (STA-06/d); left to right mixes the orientation (STA-06/e).
- Bars with ltr: the separator orientation follows the declared token (`||` stays vertical) (STA-06/f).

## 8. Notes (STA-07)

- Same note shape as description.md section 8: a `path` with the folded corner of 10, fill `#FEFFDD`, stroke
  `#181818` 0.5; text 13 px left aligned at `x = noteLeft + 6`; width `tw + 21`; height `n*15.311 + 10`
  (STA-07/a: `a note` tw 39.451, box 60.451 by 25.311).
- Placement: `right of` puts the note 18 to the right, vertically centred on the target (STA-07/a: target
  centre 37, note 24.5..49.811). `left of`: mirrored (STA-07/b). `top of` and `bottom of`: centred above or
  below the target with a rank gap of 36 (STA-07/c).
- Connector: a pointer inside the note path from the note edge to the target edge (the notch in the outline)
  for `right/left of`; a spike pointing up or down for `top/bottom`.
- `note ... end note` blocks (STA-07/d) and Creole content (STA-07/j) follow the sequence rules.
- Floating notes `note "free" as N` have no pointer; a link-note `note on link` is placed right of the link
  midpoint, 5 to the right of the link label (STA-07/e, f, l).
- Note colour `#pink`: `#FFC0CB` fill (STA-07/i).
- Notes inside a composite are children of the cluster group and add to the layout (STA-07/g); a note on a
  composite is placed outside it (STA-07/h).
- A note on `[*]` or on a state linked from the start is placed as for any state (STA-07/k).

**Update (M5, 2026-12-03).** Same rank, order and pointer rules as the class family, graph-layout.md section 17 (LAY-29/g,
h, i, k, l: note body 18.5 right of the state, top and bottom notes at the rank gap, a note on a composite placed outside
it at x 99 for a cluster ending at 81). State diagrams' states are not nodes for the comparator's node-gap check, so the
tip offset of 17.4 does not matter there. A floating note with `..` in a state diagram is a syntax error in the oracle
(LAY-29 block j was dropped).

**Update (decision 1389).** In left-to-right diagrams, the top notes of a flat chain gather before its
first noted member, with the note of the last noted member outermost (STA-11/a–f).
When an attachment spans intervening first-rank slots, its hidden detour contributes to the width
([width-fit.md sections 15–16](width-fit.md#15-n1-top-notes-in-a-left-to-right-flat-chain)).
Explicit start and end declarations are numbered with other declarations (STA-05/g). Attached note
entities are numbered after transitions, in note order (STA-11), and a link note consumes no entity
number (STA-10/k).

## 9. Styling (STA-08)

- `skinparam state { BackgroundColor, BorderColor, FontColor, FontSize, ... }` applies to boxes
  (STA-08/a: fill `#FED`, stroke `#F00`, font size 16 gives line pitch 18.844 and a divider at +28.844); the
  box height and width follow the larger font.
- `BackgroundColor<<s>>` selects states with that stereotype (STA-08/a, j: composite fill `#ADD8E6`).
- `AttributeFontColor` is accepted; `StartColor` / `EndColor` are ignored (STA-08/a).
- `skinparam roundCorner 0` removes `rx` (STA-08/b: no rx attribute on the rect).
- `skinparam defaultFontName/Size` apply to names and description lines (STA-08/d: size 20 grows the box to
  68.164 by 66.563).
- `shadowing true` has no visible effect on this output (STA-08/e is identical to the plain case).
- `ActivityBarColor black` recolours fork bars to `#000` (STA-08/f-activitybar).
- `scale 600 width` scales every length, stroke width and font by one factor (STA-08/g: factor 4 on a 72 wide
  diagram; the relation between 600 and 4 is not measured).
- `linetype ortho` and `ranksep` / `nodesep` produce no visible change in these probes (STA-08/h, i).

## 9a. Corpus findings (WP-4.6)

Read from the stored corpus output after the renderer was built (decision 0910).

- A state with an empty body (`state X {}` or `state X #c { }`) is drawn as a full box with its title rule and an
  entity group, also under `hide empty description`; only a plain state without a body loses the group and the rule.
- A link label with `<back:#RRGGBB>` is a Creole background (a filter flood behind the text, the tag is not shown); a
  tag with a colour name or a theme colour is shown as text.
- Implicit containers of a dotted name are bold group clusters when an explicit composite sits below them, and also
  when they sit inside an explicit composite that is a cluster (hl7-be servicerequeststatus: `active.Task`,
  `active.Task.status`).
- `scale N width` divides N by the natural width, so it depends on the layout width of the whole diagram (IHE
  order-statuses: factor 1.6529 on 600 / 363). The full rule, including the 5 px of canvas that a link through a composite
  state's border adds and the scale does not see: [scale.md](scale.md) 3.3.

## 10. Not measured

- Label placement formula for transitions (only examples are given, section 5); multi-label parallel links.
- Exact rank spacing growth for labels above one line; the horizontal gap formula beyond the cases listed.
- Curve control points of transitions (paths are produced by the layout engine; values differ per case).
- Long composite titles with description and nested concurrent regions together.
- `entryPoint` / `exitPoint` on nested borders, `<<sdlreceive>>` and the SDL stereotypes beyond the probes
  (STA-05/k).
- Skinparam names beyond those listed; `hide` / `show` of other items.
- (`scale` factor rules: measured, see [scale.md](scale.md).)
- Sprites and links in descriptions.
- Text widths are for the probe machine's font (defaults.md).

## 11. Corrections to earlier documents

None found that change a number in defaults.md. The end ring stroke width is 1 in state diagrams and 1.5 in
legacy activity diagrams.

## 12. Case index

All folders are `testdata/features/state/<id>-<slug>/`. Error blocks are named in the cell.

| Folder | Images | Error blocks |
|-|-|-|
| `STA-01-state` | 15 | l-body-brackets, n-empty-name-error |
| `STA-02-start-end` | 10 | i2-star-colour-error |
| `STA-03-transitions` | 13 | - |
| `STA-04-composite` | 18 | s-dotted-in-transitions, t-dotted-explicit-then-use |
| `STA-05-pseudo` | 13 | j-pins-error |
| `STA-06-concurrent` | 6 | - |
| `STA-07-notes` | 13 | - |
| `STA-08-skinparams` | 10 | - |
