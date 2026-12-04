# Legacy activity diagrams: observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-4.1. This describes
what the output looks like and what input the oracle accepts, not how it is produced. Clean-room: every
statement comes from probes we wrote (`testdata/features/activity-legacy/`), from the corpus, and from the
public language documentation used only as a list of feature names.

"Legacy" is the old activity syntax built on `(*)` start and end tokens, quoted activity names and arrows.
The new syntax (`start`, `:action;`, `if () then`) is a different feature and is specified in
[activity.md](activity.md). Related: [defaults.md](defaults.md), [state.md](state.md) (shared start and end
drawing), [description.md](description.md) (notes, link heads).

Corpus weight (features.md): ACO-01 about 8 files, ACO-02 1, ACO-03 5, ACO-04 `partition` 4 (bars 0).

## 0. Conventions

- A probe is cited as `ACO-nn/image`: folder `testdata/features/activity-legacy/ACO-nn-<slug>/`, source
  `case.puml`, output `official/<image>.svg`. A block the oracle rejects has no SVG and is named in
  `oracle.json`; it is a deliberate case. Folders are indexed in section 10.
- Root `data-diagram-type` is `ACTIVITY`. Activity text is 12 px: line pitch 14.133; link labels are 11 px:
  pitch 12.96; titles and partition names 14 px bold (pitch 16.488). `n` is the number of text lines.
- "Exact" means every probe checked agrees to within 0.01.

## 1. Source recognition and errors

- A diagram is legacy activity when it has `(*)` or `(*top)` tokens, or arrows between quoted names with
  `if "..." then`, `partition`, or `===bar===` (ACO-01 to ACO-04).
- Tokens: `(*)` start when it is the source, end when it is the target; `(*top)` is the start placed at the
  top (ACO-01/h-start-top). `(*) --> (*)` draws a start and an end (ACO-01/k-start-start).
- Activities are quoted names `"Text"` (Creole, `\n` line breaks, ACO-01/c, j) or bare words
  (`new`, `a`, ACO-01/e, o). Bare words are drawn as the word.
- Alias: `"First step" as s1` at the first use; later links use `s1` (ACO-01/d). Declaring the alias on its
  own line before use (`"Declared" as d`) is an error: the oracle falls back to a component diagram
  (ACO-01/l-declared-first).
- Colour after a first use: `"A" #pink` (ACO-01/f).
- Arrows: `-->`, `->`, `..>`; with a label before the target `-->[label] "B"` or before the arrow
  `--> [label] "B"` (ACO-02/b, d); direction hints `-up->`, `-down->`, `-left->`, `-right->` and `-u->`,
  `-d->`, `-l->`, `-r->`, any case (ACO-03/a, b, h); arrow style in brackets `-[#red]->`,
  `-[dashed]->`, `-[bold]->`, `-[dotted]->`, `-[hidden]->`, combined with a hint and a label
  (`-[#red]r->[label]`, ACO-02/i, j; ACO-03/e, g).
- `if "cond" then` ... `else` ... `endif` (ACO-02/a to h). `if "c" as id then` is accepted (ACO-02/g).
  Inside the branch the first arrow has no source: `--> "Yes branch"` continues from the decision.
  After `endif`, a bare `--> "T"` continues from the join of the branches (ACO-02/f).
- Sync bars: `===NAME===` as an activity (ACO-04/a, e, g). The name is used only for identity; no text is
  drawn.
- `partition Name { ... }` and `partition "Quoted" #colour { ... }`, nestable (ACO-04/b to d, f).
- `left to right direction` (ACO-03/d), `title` and notes (ACO-01/m, p), `skinparam` (ACO-01/q, r).
- An undeclared name in `A --> B` is created as an activity (ACO-01/o, e).

## 2. Activities (ACO-01)

- Not wrapped in a `g` group (in contrast to states): a bare `rect` and its `text` lines in the root group.
- `rect` rx=ry=12.5, fill `#F1F1F1`, stroke `#181818` width 0.5.
- Width `W = tw + 20` where tw is the widest line (ACO-01/c: `Longer label right here` tw 133.014 gives
  153.014; `A` 8.279 gives 28.279). Single glyphs have no `textLength` (defaults.md).
- Height `H = 14.133 n + 20` (ACO-01/c: one line 34.133, two 48.266, three 62.398).
- Text left aligned at `x = left + 10`; first baseline `top + 21.602`; lines at pitch 14.133 (ACO-01/c).
  Lines are left aligned within the box even though the box is wider than a short line (the box is as wide as
  its widest line, so only the shorter lines show it).
- Box centre on the rank axis: `left = axis - W/2` (ACO-01/c: axis 82.5, `Medium` left 49 for W 66.693 gives
  centre 82.35; the position is rounded to a half unit). Rounding rule not fitted.
- Colour `#pink` etc. replaces the fill only (ACO-01/f). Creole is applied (ACO-01/j: bold `font-weight`).

## 3. Start, end and spacing

- Start: `g class="start_entity"`, `data-qualified-name="start"` (inside a partition `P.start`), `ellipse` r=10,
  fill and stroke `#222`, width 1 (ACO-01/a: centre 37.5, 22).
- End: `g class="end_entity"` `end`: `ellipse` r=11 fill none, stroke `#222` width **1.5**, plus `ellipse` r=6
  fill `#222` (ACO-01/a: centre y=153). There is one start and one end group per diagram, however many links use the
  token (ACO-01/g: two `(*) -->` links share one start disc, two `--> (*)` links share one end ring).
- Rank gaps (top-to-bottom): start bottom (32) to a box top 40; box bottom to the next box top 35.867
  (ACO-01/f: 106.133 to 142); box bottom to end ring top 35.867 (176.133 to 212).
- A one-line 11 px link label adds 16 to the gap, a two-line label adds 29 (ACO-02/d: start to A 56, A to B
  64.867).
- Canvas: a box at x=6 of width 62.82 gives canvas width 85 (ACO-01/a, so right edge + 16 once the box is
  placed at 6.18; the oracle's x positions are half-unit rounded). Height = end ring bottom + 18 (ACO-01/a:
  164 + 18 = 182). A rule for the column axis is not fitted: it is the centre of the widest box in the
  column (ACO-01/c: axis 82.5, widest box `Longer label right here` 153.014 at x=6 gives axis 82.5).
- Left to right (ACO-03/d): the same geometry rotated; horizontal rank gap about 36 (start right 26 to A left
  62; A right 90.279 to B left 126); the row is centred on y=28/29, canvas 227 by 62.

## 4. Links

- Group `g class="link"`, `data-entity-1/2`, `data-link-type="dependency"`; a cubic `path`; a 5-point
  arrow head `polygon` length 9, half width 4, notch 5 back (as state.md section 5); stroke `#181818` 1.
- Straight rank links are vertical, shaft x equal to the axis.
- Label: 11 px text, left aligned at `x = shaftX + 2` for a vertical shaft (ACO-02/d: x=22 for a shaft at 20),
  vertically centred in the gap; two lines stack at 12.96 with the second line indented
  (`second` at x=22, `label` at 28.196: the lines are centred relative to each other).
- Hints: `-up->` places the target above the source on the previous rank; `-left->` and `-right->` put it on
  the same rank to the left or right with a horizontal link (ACO-03/a: L left of C, R right of C, U above,
  D below). Short and long hint spellings are identical (ACO-03/b); `-UP->` is accepted (ACO-03/h).
- A hint on the start token (`(*) -d-> "A"`) is accepted (ACO-03/c).
- Styles: `-[#red]->` colours the stroke and head; `-[dashed]->`, `-[dotted]->` change the dash; `-[bold]->`
  thickens; `-[hidden]->` draws nothing but keeps the layout constraint (ACO-03/e, g). Exact dash arrays
  and widths are those of description.md section 7 (not re-measured here).
- Several links with labels between the same two activities are drawn as separate curves (ACO-02/k).
- `skinparam ArrowColor` and `ArrowFontColor` apply (ACO-01/r).

## 5. Branches (ACO-02)

- `if "cond?" then`: the condition is a decision node: `g class="entity"` named `.N` (N is the entity
  number), a `polygon` diamond 24 by 24 (points centre +-12), fill `#F1F1F1`, stroke `#181818` 0.5
  (ACO-02/a: centre 98,154).
- The condition text is drawn as an 11 px label of the link into the diamond, to the left of the shaft with
  its right edge on the shaft (ACO-02/a: `cond?` tw 30.782 at x=67, shaft x=98; ACO-02/f: `c?` tw 10.275 at
  x=11, shaft 22), baseline 3.6 above the link end (139.623 for an end at 136.988 + 2.6; not fitted).
- The two branches leave the diamond diagonally: the first branch target is placed left, the second right,
  on the next rank, at 12 each side of the axis in the arrow geometry (ACO-02/a: `Yes branch` box 6..90, `No
  branch` 108..188 around axis 98). Branch labels `yes` and `no` are 11 px text placed beside the curves at
  y 198.635 (ACO-02/b).
- Branches rejoin at the next element; if both end in `(*)` there is a single end ring centred on the axis
  (ACO-02/a: end at 98,283; ACO-02/b: 107 because the label widths move the join).
- A condition without `else` draws the diamond and the `then` branch straight down the axis, with no bypass
  link (ACO-02/f: S, diamond, A, T, end all on one axis). Nested `if`s nest decisions (ACO-02/e).
- `[label]` as `-->[label]` or as a prefix (ACO-02/d): the same label rules as plain links.

## 6. Synchronisation bars (ACO-04/a, e, g)

- `===NAME===` draws a `rect` 80 by 8 with fill `#555` and no stroke, without a group; no text (the name is
  not drawn, ACO-04/g: a long name does not widen the bar).
- Rank gaps in ACO-04/a: start bottom 32 to bar top 72 (40); box bottom 166.133 to bar top 202 (35.87); bar
  bottom to the next box top 52 (80 to 132, 210 to 262 the end ring). A bar is centred on the axis.
- Links from a bar to two targets leave near the centre of the bar edge, 5.7 either side of the axis
  (ACO-04/a: starts at x 53.279 and 64.721 for axis 59) and run diagonally to the boxes; the links into the
  second bar end 5.7 either side of the axis as well. Arrow heads are the normal head on every link
  (rotated for diagonals, ACO-04/a).

## 7. Partitions (ACO-04/b to d, f)

- `g class="cluster"` `data-qualified-name` the partition name (nested: `P1.P2`). A single `polygon` outlines
  the cluster with a tab on the top left: points
  `x,y  x+tabW,y  x+tabW+7,y+22.488  x+W,y+22.488  x+W,y+H  x,y+H`; fill none (or the colour), stroke `#000`
  width 1.5; a `line` at `y+22.488` from `x` to `x+tabW+7` closes the tab; the title text is bold 14 px at
  `x+4`, baseline `y+15.535`.
- Tab: the top edge ends at `x + tw + 6` (ACO-04/b: x=14, `Part1` tw 38.09, 58.09; ACO-04/c: tw 68.981,
  88.981); the outline then runs diagonally to `x + tw + 13` at `y + 22.488` (65.09 and 95.981) and along the
  tab line to the cluster's right edge.
- Colour `#lightblue` fills the polygon (`#ADD8E6`, ACO-04/c).
- The cluster contains its own start: `data-qualified-name="P.start"`, when the `(*)` is used inside it
  (ACO-04/b). The end token used outside the partition stays outside.
- Cluster width observed: 60 for the 38.09 title (ACO-04/b), 84 for the 68.981 title (ACO-04/c), 92 for
  nested P1 around P2 of 60 (ACO-04/d: P1 14..106, P2 30..90); not fitted.
- Vertical: the first child's top is `y + 43` (ACO-04/b: top 12, start disc top 55; ACO-04/d: P2 top 55 =
  P1 top 12 + 43, its start disc top 98). The cluster bottom is 16 below the last child bottom (ACO-04/b:
  219.133 to 235; ACO-04/d: 192.133 to 208 to 224).
- Nested partitions are inset by 16 on each side (ACO-04/d: P1 at 14, P2 at 30; P1 right 106, P2 right 90).
- Partitions are in the order of declaration down the page (ACO-04/f).

## 8. Notes, title, styling

- Title: bold 14 px centred above, shifts everything down by 37.488 (ACO-01/m: start centre 59.488 instead of 22).
- Note: the shape of description.md section 8 (fill `#FEFFDD`, folded corner), 13 px text, beside its
  target activity (ACO-01/m: note at x=52 for a box ending at 34.279, vertically centred on the box; a note
  written after `(*) --> "A"` attaches to `A`; ACO-01/p: `note left: on A`, not tabulated).
- `skinparam activity { BackgroundColor, BorderColor, FontColor, StartColor, EndColor, BarColor }`
  (ACO-01/q): `BackgroundColor` fills the activity (`#FED`), `BorderColor` strokes it (`#F00`) and also the
  end ring, `StartColor` fills the start disc (`#008000`), `EndColor` is ignored (the inner disc stays
  `#222` and the ring stays stroke `#F00` from `BorderColor`). `BarColor` and `FontColor` effects were not
  separately verified.
- `skinparam ArrowColor red` colours link stroke and head (ACO-01/r).

**Update (M5, 2026-12-03).** The note is an entity `GN<n>` here (LAY-29/o, p: 46.8 by 25.3, right of "First" at x 51.3 and
left at x 6.0); the rank, order and pointer rules of graph-layout.md section 17 apply, and `note left`/`note right` with
a colon and no target attach to the last activity (LAY-28).

## 8a. Findings from the renderer work (WP-4.7)

- Numbering is one counter in source order. A partition takes one number at its line; each link takes its new
  endpoints in order (source, target) and then its own number (ACO-01/b: start 1, First 2, link 3, Second 4, link 5).
  An up or left link takes two numbers and swaps `data-entity-1/2` (ACO-03/a). A decision takes a name number n
  (`.n`) and the entity number n+1, an aliased one a single number and the alias as name (ACO-02/a, g). A note takes
  three numbers: block form `GMN`, `note left: text` form `GN` (ACO-01/m, p).
- Activity boxes sit at lefts rounded to a half unit (ACO-01/b: 14.5 and 11.5 around the axis 37).
- A branch that ends in a closed nested `if` has no open end: after the outer `endif` a bare `-->` links only from
  the last branch (ACO-02/e: one link into the end ring).
- The draw order is clusters, then groups outside any partition, then those inside (end ring before the partition's
  start, ACO-04/b), then links by number.

## 9. Not measured

- The branch geometry (diamond to branch offsets) beyond the cases shown; wide branches; unbalanced labels.
- Whether the centring rounds to a half unit in general (section 2).
- Partition tab width formula and partition margins (section 7); more than two nested levels.
- Bar width growth with many fan-out links (the bar stays 80 in the probes).
- Dash arrays and widths of styled arrows in this diagram type.
- Notes on bars, partitions or branches; multi-line notes; `skinparam` names beyond section 8.
- The `[bold]` / `[dashed]` rendering details (probe ACO-03/e exists; values were not tabulated).
- Text widths are for the probe machine's font (defaults.md).

## 10. Case index

All folders are `testdata/features/activity-legacy/<id>-<slug>/`. Error blocks are named in the cell.

| Folder | Images | Error blocks |
|-|-|-|
| `ACO-01-basic` | 17 | l-declared-first |
| `ACO-02-branches` | 12 | - |
| `ACO-03-hints` | 8 | - |
| `ACO-04-bars-partitions` | 7 | - |
