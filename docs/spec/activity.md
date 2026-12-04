# Activity diagrams (new syntax): observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-2.1. This describes
what the output looks like and what input the oracle accepts, not how it is produced. Clean-room: every
statement comes from probes we wrote (`testdata/features/activity/`), from the corpus (58 new-syntax files,
50 usable in the publisher) and from the public language documentation used only as a list of feature names.

Scope: the new activity syntax (`:action;`, `start`, `if`, `while`, `repeat`, `fork`, `split`, `switch`, swimlanes,
`partition`, notes, arrows). The legacy syntax (`(*) --> "x"`) is another session's work (`activity-legacy/`).

Related: [defaults.md](defaults.md) (palette, fonts, text widths), [oracle-svg-structure.md](oracle-svg-structure.md),
[style-blocks.md](style-blocks.md), [sequence.md](sequence.md) (same method and conventions).

## 0. Conventions

- Lengths are SVG user units. `w` is a measured text width (`textLength`, omitted by the oracle for one-character
  runs). Line heights: 12 px 14.133, 11 px 12.96, 13 px 15.311, 14 px 16.488, 16 px 18.844, 18 px 21.2.
- A probe is cited as `ACT-nn/image`: folder `testdata/features/activity/ACT-nn-<slug>/`, source `case.puml`
  (one `@startuml <image>` block per variant), output `official/<image>.svg`. A block the oracle rejects has no SVG;
  `official/oracle.json` lists the error. Those blocks are deliberate cases: our parser must fail on them too.
  Index in section 17.
- "Exact" means every probe checked agrees to within 0.001. A "lane" is a vertical column of the flow.
- Drawing order in the SVG: first all node shapes (start, actions, decisions, bars, partitions, notes) in the order they
  were created by the layout, **then all connectors** (each a `line` or several `line`s, then its arrowhead `polygon`), then
  edge label texts interleaved with their line. oracle-svg-structure.md lists attribute spelling.
- Common shape vocabulary (all measured, ACT-02/a, ACT-01/a):
  - Start: `ellipse` r = 10, `fill #222`, `style stroke:#222;stroke-width:1`. Stop: an `ellipse` r = 11 `fill none` stroke
    `#222` 1 plus an `ellipse` r = 6 `fill #222` stroke `#222` 1 (same centre). End (ACT-02/b, i, ACT-11/g, h): an `ellipse` r = 10 `fill none`
    stroke `#222` 1.5 plus two diagonal `line`s stroke `#222` 2.5 from `centre -+ 6.187` to `centre +- 6.187` (a cross ending 1.25 inside the circle).
  - Action: `rect`, `rx = ry = 12.5`, `fill #F1F1F1`, `style stroke:#181818;stroke-width:0.5`; text 12 px, x = box + 10; first
    baseline = box top + 21.602; width = text width + 20; height = 14.133 x lines + 20 (34.133, 48.266, 62.398); further lines + 14.133
    (ACT-01/a, d, i). Lines are left aligned.
  - Arrow: `line` stroke `#181818` width 1, then a `polygon` (tip at the end, `x-4,y-10  x,y  x+4,y-10  x,y-6`, fill `#181818`,
    `stroke-linejoin:miter;stroke-miterlimit:10`): 10 long, 8 wide, notch 4. For a horizontal arrow rotate the same shape.

## 1. Source recognition and errors (ACT-01, ACT-02)

### 1.1 What makes the diagram an activity diagram

A block holding `start`, `stop`, `end`, `:text;`, `if (..) then`, `while`, `repeat`, `fork`, `split`, `switch`, swimlane `|x|`, `partition`
and similar statements is an activity diagram (corpus: `@startuml`). A diagram of only `:A;` lines is an activity diagram (ACT-01/a).
`#pink;line:red:A;` is read as a sequence/other statement and fails with `Syntax Error?` (ACT-01/r, s).

### 1.2 Errors the oracle reports

| Message | Cause (probe) |
|---|---|
| `Syntax Error?` | `;` alone (ACT-01/h); a text line outside `:...;` (ACT-01/q); `#pink:start` (ACT-02/l); `#pink;line:red:A;` (ACT-01/r, s); `hnote`, `rnote`, `note over` (ACT-12/p, q, r); `:B|` followed by lines that never end with `;` (ACT-13/g, h) |
| `No such color` | unknown colour in `<<#name>>` (ACT-01/y) and in arrows `-[plain]->`, `-[thickness=3]->`, `-[#nosuch]->` (ACT-10/k, m, p) |
| `Cannot find if` | `else` inside `switch` (ACT-04/k) |
| (crash) | `switch` with no `case` (ACT-04/i): the oracle draws a stack-trace page. We report the error `A switch needs at least one case` at the `switch` line and draw no image |
| `Cannot find fork` | `end merge` closing a `split` (ACT-07/m; `end merge` closing a `fork` is accepted, section 8) |

Not errors (they render): a missing `endif` at the end of the diagram (ACT-03/r, s: no `endif`, the diagram is closed implicitly); `start` twice or
`start` after `stop` (ACT-02/h, k); `start` alone; `stop` alone; `end` after `stop`; `stop` or `end` without `start` (ACT-02/c-e, i); `:;` (ACT-01/n); an
empty `while`, `repeat` or `case` (ACT-04/j; ACT-05/l; ACT-06/i); a goto to an unknown label (ACT-14/d); a second `label` with the same name
(ACT-14/e); an unknown stereotype `<<unknown>>` (ACT-13/q).

### 1.3 Colour prefix syntax is ignored with a banner

`#pink:A;`, `#FF0000:C;`, `#lightblue/pink:A;`, `#lightblue|pink:A;` and even `#nosuchcolor:A;` draw the action **uncoloured** (`#F1F1F1`, stroke `#181818`)
and a warning banner at the top of the image (ACT-01/f, t, u, v; ACT-03/u; ACT-04 corpus pattern `#pink:return 422...;`). The banner has the text
`This syntax is deprecated and the color is ignored: write ':A; <<#pink>>' instead of '#pink:A;'` (one banner line per statement, `<` written
`&lt;`, the user's own colour spelling is copied). Banner geometry: `rect` at (13, 13), `fill #FFC`, `stroke:#FD8;stroke-width:3`, `rx=ry=2.5`, width = widest
line + 10 (606.03 for a 596.03 wide line); each line is a 10 px `monospace` text at x = 20, first baseline y = 23.641, pitch 21.64; height
16.641 for one line and 38.281 for two. Everything else is shifted down by the banner height + 5 (ACT-01/f: first action at y = 59.281). The canvas
width is banner right edge + 17.97 (`ACT-01/f` 637).

The accepted way to colour an action is the stereotype form (ACT-01/w):

- `:A; <<#pink>>` fills the action `#FFC0CB`; `<<#pink;line:red>>` also sets the border (`stroke:#F00;stroke-width:0.5`);
  `;text:blue` sets the text fill (`fill="#00F"`); `;line.bold` and `;line.dashed` were accepted and gave no visible change in the probe (bold is not
  visible, as in sequence diagrams); `<<#pink|lightblue>>` gives a linear gradient fill `url(#id)`. An unknown colour name is `No such color`.
- The same `<<...>>` suffix names a style class (`<<task>>` with `.task { }`, ACT-15/j) and, for seven keywords, a shape (section 14).

## 2. Actions (ACT-01)

- `:text;` is an action. The text may span lines until the `;` (ACT-01/d, i); `\n` inside is a line break (ACT-01/e). Both give the same box
  (14.133 per extra line). A `:` inside the text is allowed (ACT-01/l); `|`, `/`, `]`, `>`, `<`, `}` inside are ordinary characters (ACT-01/p).
- Spaces are **not trimmed**: `:  leading spaces;` is a 113.369 wide box whose text starts 7.594 (two spaces) after the padding (x = 34.807), and
  `:trailing spaces   ;` is 115.795 wide, i.e. three trailing spaces (3 x 3.797) are in the width (ACT-01/k). Keywords are case-insensitive (`Start`, `STOP`, ACT-02/j).
- Text is Creole: bold `**`, italic `//`, links `[[url text]]`, colours, tables, lists, `<&icon>`, `<size:n>` (ACT-16/b-e, m, n, p). `<size:20>` inside gives the
  line the 20 px height. A link draws an `<a>` with the usual attributes and `#00F` underlined text (defaults.md section 1).
- Vertical flow: first element top at y = 15 (ellipse) or 16 (action); then **every consecutive pair of elements is 20 apart** (bottom edge to top
  edge of the next element, ACT-01/c: A 16-50.133, Second action 70.133, C 124.266). The arrow joins them in the lane centre.
- Lane centre: the horizontal centre of the widest element in the lane (ACT-01/c: `Second action` is 101.012 wide at x = 16, the lane centre is 66.506,
  A and C are centred on it). Narrower elements are centred on the lane centre (A at 52.366).
- Canvas: `H = floor(maxBottom + 19) + 1` (190 of 228 probes exact; the rest are probes with notes, labels or branches whose `maxBottom` is
  understated by my bounding box); `W` is about `maxRight + 20` and is exact in 81 of 213 probes with that formula. Single action (ACT-01/a): 64 x 70;
  two actions (ACT-01/b): 65 x 124; `start; :A; stop` (ACT-02/a): 65 x 151; `start` alone: 55 x 55; `stop` alone: 57 x 57. The width rule is not
  solved: a diagram of one action is one pixel narrower than the same action with an arrow (section 18).
- Colour and font properties: `skinparam ActivityBackgroundColor`, `ActivityBorderColor`, `ActivityFontColor`, `ActivityFontSize` (ACT-15/l); in
  `<style>`: `activity { BackgroundColor, LineColor, FontColor, FontSize }` (ACT-15/b). `skinparam roundCorner 0` removes `rx`/`ry` (ACT-15/p). `shadowing true` (ACT-15/p) adds the
  drop-shadow filter of [defaults.md](defaults.md) to `defs` and `filter="url(#id)"` on the start disc, the action outline and the
  stop's outer ring (not its inner disc, edges, arrowheads or text). Each shadowed shape reaches 6 further right and down, so the
  canvas grows by 6 in both directions (70 × 157 instead of 64 × 151). Diamonds, bars, notes and partitions are not probed.

## 3. start, stop, end, detach, kill (ACT-02, ACT-11)

- `start`: the start ellipse; `stop`: the end ring; `end`: the crossed circle (20 high, not 22). Position: first at the top. Edge `start` to the next element 20 long (35 -> 55).
- An element written after `stop` or `end` in the same flow follows **10** below it and no edge is drawn (ACT-02/h: `start` at 141.133 under a ring ending at 131.133;
  ACT-02/i: `stop` ring centre 150.133 under the crossed circle ending at 129.133).
- A flow that ends without `stop` simply stops after the last element; `H` follows `maxBottom`.
- `detach` and `kill` after an action draw **nothing** in the probes (ACT-11/a, b: only the action and the edge into it); the canvas ends 20 below the action. Inside
  a branch the detached branch is drawn without its outgoing edge and the other branch continues; the detached branch's boxes may move up beside the decision
  rather than below it (ACT-11/c: action `A` at y = 49.934, right of the decision; `B` below at y = 103.478). `end` inside a branch: the branch has no ring in the
  probes (ACT-11/g-i were rendered but not measured beyond that).
- `stop` inside a branch: the branch is closed with its own ring and the other branch continues to the join (ACT-11/i, ACT-03/k).

## 4. if / elseif / else (ACT-03)

Grammar accepted: `if (cond) then (label)`, `if (cond) is (label) then`, `if (cond) then` (no label), `else (label)`, `else`, `elseif (c) then (l)`, `endif`, `end if`,
`if (cond)` alone (ACT-03/q), `if () then (yes)` (empty condition, ACT-03/n), `\n` in the condition (ACT-03/m), colour stereotype inside branches (ACT-03/u), a missing
`endif` (ACT-03/s), an empty `then` branch (ACT-03/j).

### 4.1 The condition shape (default `conditionStyle inside`)

A flat hexagon, `fill #F1F1F1`, `style stroke:#181818;stroke-width:0.5`, drawn as a `polygon` of six points:
`(x+12, y) (x+12+w, y) (x+24+w, y+12) (x+12+w, y+24) (x+12, y+24) (x, y+12)` where `w` is the width of the condition text at 11 px (`Cond?` w = 32.758 gives a
56.758 wide hexagon) and the height is always 24. The text is 11 px at x + 12, baseline y + 16.157. A condition with `\n` has more lines (ACT-03/m, hexagon
taller; not fitted). `skinparam conditionStyle diamond` gives a 24 x 24 diamond with the text **above** it (ACT-15/v); `inside` is the default (ACT-15/u).

### 4.2 Two branches (`then` and `else`, both non empty) - fitted on ACT-03/a, f, g, i, k, l, o, t

- Branch lanes are the two columns of the content of each branch. Their lane centres are `c1` and `c2`. The condition hexagon and the join diamond are
  centred on `(c1 + c2) / 2`. The edge into the hexagon is the normal 20 long one from the previous element.
- `c2 - c1 = max(hexagonWidth + 20, w1/2 + w2/2 + 20)` where `w1`, `w2` are the lane widths (widest element in each branch, e.g. 50.68 and 205.953 in ACT-03/f:
  gap between the two lanes exactly 20). In ACT-03/a the hexagon (56.758) decides: lanes 76.758 apart; in ACT-03/i (hexagon 194.21) 214.21 apart; in ACT-03/f the lanes
  decide.
- Branch edges: from the hexagon's left tip `(x, y+12)` a `line` horizontally to `c1`, a vertical `line` down to the top of the first branch element (arrowhead
  there); right branch likewise from the right tip. Vertical distance hexagon bottom to the first branch element top: 10 (ACT-03/a: hexagon bottom 79, action top 89).
  Branch labels (11 px): the left label is right aligned and ends at the left tip (`yes`: x = tip x - label width, ACT-03/a 22.657 = 40.14 - 17.483), the right label starts at the
  right tip x (`no` at x = 96.898); both baselines are hexagon top + 9.68 (64.68).
- Branch content: the normal flow (20 gaps) in each lane, left branch first. Lanes top at the same y (hexagon bottom + 10).
- Join: a diamond (24 x 24, `fill #F1F1F1`, stroke `#181818` 0.5) whose **top is 6 below the bottom of the lower branch** (centre 18 below it; ACT-03/a: action bottom 123.133,
  diamond y 129.133 to 153.133, centre 141.133). Each branch edge leaves its last element's bottom centre, goes straight down to the diamond's centre y, turns toward
  the diamond and ends with a horizontal arrowhead on the diamond's side tip. The shorter branch's vertical edge is longer (ACT-03/g). The next element is 20 below the diamond.
- If both branches are `stop`ped (ACT-03/k) the diamond is still drawn when only one branch ends.
- `skinparam conditionEndStyle hline` replaces the diamond by joining the branches without a shape (ACT-15/w: the next element is 12 higher: the ring at 172.133 instead of 184.133).
  Both branches end with their arrowheads 18 below the lower branch's bottom, on a horizontal line between the two branch axes,
  and the next edge leaves that line on the main axis (branches end 123.133, line at 141.133, next edge 141.133 to 161.133);
  `diamond` is the default (ACT-15/x).
- Colours: `skinparam ActivityDiamondBackgroundColor`, `ActivityDiamondBorderColor`, `ActivityDiamondFontColor` and `<style> diamond { BackgroundColor, LineColor }` colour **both** the
  hexagon and the join diamond (ACT-15/c, m).
- Fits (exact): ACT-03/a canvas 141 x 215; ACT-03/f 312 x 269; ACT-03/g 145 x 323; ACT-03/i 279 x 215.

### 4.3 `if` without `else` (ACT-03/b, q) and with `elseif` (ACT-03/c, o)

- `if (Cond?) then (yes) :A; endif` (ACT-03/b): the `then` branch runs **straight down** from the hexagon's bottom centre; its label `yes` is at (x + 4, line start + 10.635) to the
  right of that edge; the first branch element is 24.478 below the hexagon (103.478 vs hexagon bottom 79). The `else` path is a line from the right tip `+12` right, down to
  the join diamond's centre level, then left to the diamond's right tip (arrowhead). The lane centre of the main column is the hexagon centre; the join diamond is below the `then` branch
  (its top 6 below the last element). The empty else path adds `12 + ...` to the canvas width (ACT-03/b 128 x 243).
- `elseif` (ACT-03/c, o): the hexagons of the conditions are laid **side by side** (first at x = 25, second 20 to its right: hexagon 1 right tip 73, hexagon 2 left tip 93, a horizontal edge
  with arrowhead between them), each `then` branch runs straight down from its own hexagon, the `else` branch from the last hexagon's right tip down. All branches end in one
  join diamond below the lowest (ACT-03/c: three branch bottoms at 146.088, 146.088, 142.61; the join drawn as a horizontal line at y = 166.088 from the first to the last branch
  and an edge down to the next element). Heights: the `yes`/`maybe` labels sit below their hexagons (x = hexagon centre + 4, y = hexagon bottom + 10.635); `no` (else) right of the last
  hexagon tip. Only measured on two probes; treat as a worked example, not a formula.
- A nested `if` inside a branch (ACT-03/d, p): the inner hexagon/branches are laid out as a flow inside the branch lane; the outer lane widths are the inner structure widths. Positions
  are measured but not fitted (section 18).

## 5. switch / case (ACT-04)

Fitted on ACT-04/a-h, j and the corpus files `routing-mdm-t02` (two cases) and `routing-oru-r01` (three cases); decision 0350.
Positions below are relative to the hexagon: `axis` its centre x, `hb` its bottom, `half` half its width.

- `switch (T)` draws the same hexagon (11 px text); every `case (label)` is a vertical lane below it, in source order from left to right.
- **Lane extents.** A lane reaches `l` left of its line (the body's left extent) and `r = max(body right extent, label width)` right of it:
  the case label is drawn **right of the line, starting on it** (`text x` = line x; ACT-04/a `one` at 30.14, `three` at 132.126).
- **Lane positions.** Lanes are packed 20 apart (`line[i] = line[i-1] + r[i-1] + 20 + l[i]`) and the hexagon axis is the centre of the packed row
  (first lane's left extent to last lane's right extent). ACT-04/a: lines 30.14, 78.628, 132.126 with `r` = 19.712, 19.347, 27.699.
  Then: the first lane is at least `half + 15` left of the axis and the last at least `half + 15` right (ACT-04/b, d, h: both lanes exactly 15 beyond the tips).
  With three or more cases, when a hexagon tip stands clear of the neighbouring middle lane (tip left of that lane's left extent, or right of its right extent),
  the outer lane on that side is drawn in until its extent is 10 from the tip (ACT-04/a first lane: label end 49.852, tip 59.852; ACT-04/c last lane:
  box 118.675, tip 108.675). When the tip is above the middle lane the packed 20 stays (`routing-oru-r01`).
- **Tops.** A label line takes 12.955. Lane top = `hb + lead + own label height`, `lead = max(30 for two cases | 22.955 for three or more, 8.865 + tallest label)`.
  ACT-04/b: 42.955; a: 35.91; c: the unlabelled `case ()` at 22.955; both corpus files (tallest label two lines): 47.73 and 60.685.
- **Entry edges.** First case: left tip -> lane line -> down to the lane top (arrowhead). Last case: the same from the right tip. Middle cases: from the hexagon's
  bottom centre down to the bend (`hb + 11.97`; `hb + 15.154` when the tallest label has two lines), across to the lane line, down to the top.
- **Label baselines** (first line): `hb + 21.455`; `hb + 16.112` for three or more cases whose labels are all one line. A middle case's label is 1 lower and
  starts at `min(lane line, axis)` (ACT-04/a: 78.628 = line; c: 82.952 = axis).
- **Join.** A diamond on the axis, written as a 7-point polygon with the top and bottom points doubled (`x,t x,t x+12,c x,b x,b x-12,c x,t`), its top
  10 (two cases) or 20 (three or more) below the lowest lane bottom, closed lanes included (ACT-04/f). Open first and last lanes go down to the diamond's centre
  level and into its side tip (arrowhead); an open middle lane goes down to 15 above the diamond, across to the axis and into the top (arrowhead;
  ACT-04/a: `78.628,149.043 -> 154.043 -> 85.575,154.043 -> 169.043`). The next element is 20 below the diamond.
- **One case** (ACT-04/e, j): the lane is right of the hexagon, `half + 15` from the axis (`+ 14` for an empty case); a straight edge from `(lane, hb)` to the top at
  `hb + 20 + label height`; the label 4 right of the line, baseline 12.32 above the top; the join diamond is on the hexagon axis, 20 below the lane bottom, entered
  by an edge that starts on the axis at the lane-bottom level. The switch reaches `half + 9` left of the axis.
- Not fitted: the canvas is 1 to 4 px wider than the rightmost drawn extent suggests when the last lane has no or a short label (ACT-04/c, h, j); four or more
  cases (all middle lanes are treated like the single middle lane); labels of three or more lines.

## 6. repeat (ACT-05)

- `repeat` ... `repeat while (cond) is (yes) not (no)`: an opening 24 x 24 diamond `(x, 55)..(x, 79)` right under the previous element, the body below it (20 gap), the closing hexagon with
  the condition text (ACT-05/a). The back edge leaves the hexagon's right tip `+12` right (label `yes` right of the tip, 4 above the line: `x = tip x + 0`, baseline hexagon centre - 2.32), goes up to the opening
  diamond's centre level and left into the diamond's right tip (arrowhead). `repeat while` without a condition draws the closing diamond only (ACT-05/f, not measured). Exit below the hexagon with
  20 gap and no label in the probes (the `not (no)` label was written in ACT-05/b but not measured).
- `repeat :Start action;` (ACT-05/c): the first action replaces the opening diamond (box at y = 55, 20 below `start`); the back edge returns into the right edge of this action at its vertical centre
  (`114.322,72.066 -> 102.322,72.066`, arrowhead). The body is 20 below that action.
- `backward :Back;` (ACT-05/d, m): an extra action drawn to the right of the loop body, level with the first body element (ACT-05/d: body A at x = 39.009..67.288, `Back` at x = 105.296, y = 99); the back edge goes
  hexagon right tip -> right to the centre x of `Back` (128.641), up to its bottom edge, then from its top edge up to the opening diamond's level (y = 67) and left into the diamond's right tip (arrowhead).
- Empty body (ACT-05/l): one edge from the opening diamond straight to the condition, which is 40 below it.
- A body that ends closed (`stop`, ACT-05/g) has no edge to the condition, which is 10 below the body (as after any `stop`).
- `break` as the last statement of a `repeat` body (ACT-05/k, exact): no edge from the body to the condition, which is 20.433 below the body. The break
  edge leaves the body bottom, goes 15.433 down, left to `hexagon left tip - 10`, down to the centre of a merge diamond (24 x 24, on the axis, its top
  20 below the condition) and right into its left tip (arrowhead). The condition's exit is an edge from its bottom to the diamond's top; the next
  element is 20 below the diamond.
- The loop-back line carries an upward arrowhead halfway between the condition centre and the opening centre (ACT-05/a-c, f, h-j; off by up to 17 in k, l, g).
- `break` inside `while`: see section 7 (ACT-06/g); `repeat` nested (ACT-05/h) and with an `if` inside (ACT-05/j) render.
- Fits (exact): ACT-05/a canvas 128 x 239; ACT-05/c 149 x 249; ACT-05/d 171 x 249.

## 7. while (ACT-06)

- `while (cond) is (yes)` ... `endwhile (no)` (ACT-06/a, exact coordinates): hexagon (40 to 96.296, y 55 to 79) on the lane centre (68.148); `yes` (11 px) at x = lane centre + 4, baseline hexagon bottom + 10.635 (89.635); body below (A at y = 115.955,
  i.e. 36.955 under the hexagon); **without** the `is (yes)` label the body is 20 below (ACT-06/b: 99).
- Loop back: from the body's last element bottom (150.088) 10 down, right to `hexagon right tip + 12` (108.296), up to the hexagon's centre level (67) and left into the right tip (arrowhead).
  The vertical part carries an upward arrowhead halfway (within 1.6 of the midpoint, ACT-06/a-d, h-k), except when the body ends with a nested `while` whose exit line it continues (ACT-06/f).
- When the exit runs down beside the body to the element below the loop (not into a `stop` placed beside it), that vertical exit line carries a downward arrowhead halfway (ACT-06/c, f).
- Exit: from the left tip (40, 67) left to x = 29 and down; the label `no` (11 px) is right aligned ending at the tip (x = 26.417) with baseline 64.68. The element after the loop (here the end ring, centre (29, 114)) is placed in that exit lane
  **beside the loop body** (its top is 24 below the hexagon, not below the body); the canvas height follows the loop-back edge (193 = 160.088 + ~33).
  This is not a simple flow layout; ACT-06/a-d, h are the references (section 18).
- `backward` in `while` (ACT-06/e), `end while` (ACT-06/k), `not (done)` (ACT-06/j) render.
- Nested `while` (ACT-06/f, every x exact): the exit line sits `max(hexagon half width + 12, body left extent + 13)` left of the axis, so the outer exit
  passes left of the inner loop's exit line (outer exit at 29, inner at 54, axis 94.052). The loop-back line sits 12 right of the hexagon tip or of the
  body's own loop-back line, whichever is further (inner 134.103, outer 146.103). When the body ends with the inner loop, the inner exit line runs
  straight on as the outer loop-back line, at the inner loop's bottom (no 10 drop, no arrowhead). The canvas width does not grow for the outer line (169).
- `break` ending a `while` body (ACT-06/g, exact): no loop-back. From the body bottom 14 down, then left into the exit line (arrowhead pointing left).
  The exit line turns to the axis 23 below the body (not 22) and the next element is 15 below that turn. The right extent is hexagon half width + 11 (canvas 128).

## 8. fork and split (ACT-07)

- `fork` / `fork again` / `end fork`: a **bar** `rect`, 6 high, `fill #555`, `stroke:#555;stroke-width:1`, `rx=ry=2.5`, 20 below the previous element (y = 55) and a second bar 20 below the longest branch (ACT-07/a: bars at y = 55 and
  135.133, branches 81 to 115.133). Branch tops are 20 below the top bar's bottom (61 -> 81). Each branch is a lane: its edge leaves the bar at the lane centre (a vertical `line` 20 long + arrowhead).
  Bar width = lanes span + 24 (12 each side: ACT-07/a bar x = 16, 107.182 wide, lanes from x = 28 to 111.181).
- Lane spacing: with **two** lanes the lanes are separated by 28 (ACT-07/a: A right 56.279, B left 84.279; ACT-07/d: 28); with **three** lanes by 10 (ACT-07/b: 10, 10); with a very wide lane by 10 (ACT-07/j: 10).
  The two-lane value 28 versus the three-lane value 10 is not explained (section 18). The next element after the join bar is 20 below it; the bar centre is the diagram lane centre.
- A fork with one branch (ACT-07/k) is a 52.279 wide bar pair around the single lane. Nested forks (ACT-07/n) and an `if` inside a branch (ACT-07/q) render.
- `end fork {and}` / `{or}`: the text `{and}` (11 px, `w` 26.979) is drawn right of the closing bar (x = bar right + 5, baseline bar y + 4.16) (ACT-07/g, h).
- `end merge` after a `fork` draws **no closing bar** but a merge diamond (24 x 24) on the axis, its top 10 below the longest branch. Each open branch runs down
  to the diamond's centre level and into its side tip (arrowhead); the next element is 20 below the diamond (ACT-07/c, exact: diamond 125.133..149.133, ring at 180.133). After a `split`: error.
- Elements inside one branch of a fork with two or more branches are **35** apart, not 20 (ACT-07/d: A1 to A2; ACT-07/i: A to `stop`). An `if` after an
  action keeps 20 (ACT-07/q has 22.566, not fitted).
- A shorter branch is centred vertically on the longest one: its top is `(longest - own height) / 2` lower and its edges from and to the bars grow
  (ACT-07/d: B at 115.566; ACT-07/i: B at 109.5; nested fork ACT-07/n: C at 107; all exact). In ACT-07/q, B is 5 lower than the oracle's.
- `split` / `split again` / `end split` (ACT-07/e, f, p): no bars. A `line` stroke 1.5 spans from the first to the last lane centre at y = 55 (the top "bar") and another at the bottom of the longest branch + 20; branch
  edges start 1.5 below the top line (y = 56.5) and the edge after the join starts 1.5 below the bottom line. Lane spacing is again 28 for two lanes and 10 for three (ACT-07/e, f).
- `detach` inside split branches (ACT-07/o) renders.
- Fits: ACT-07/a canvas 143 x 203; ACT-07/b 163 x 203; ACT-07/e 120 x 191; ACT-07/g 176 x 203 (the `{and}` label widens the canvas).

## 9. Swimlanes (ACT-08)

- `|Name|` switches lane; `|#colour|Name|` colours it (the colour covers the lane's header and body; later `|Name|` without the colour keeps it, ACT-08/n). Lanes are created in order of first appearance and drawn left to right in that order; a lane
  holding no element still takes its width (ACT-08/g: lane `L2` holds only `stop`... it is 31 wide, title driven). `start` belongs to the lane named before it.
- Drawing: a header band `rect` (x = 20, y = 17.297, width = all lanes, height 21.199 per header line, `fill none`) and, when lanes are coloured, one `rect` per coloured lane from the header top to the
  bottom (fill = colour, `stroke` same colour 1). Lane separators are vertical `line`s at the lane boundaries (x = 20, then each lane right edge) from y = 17.297 to the bottom of the content, `stroke:#000;stroke-width:1.5`
  (the lane lines are black, not `#181818`). Lane title: `text`, **18 px**, centred in the lane, first baseline y = 34.699 (second line + 21.199, ACT-08/i).
- Lane width = max(title width + 10, content width + 12) - the content starts 6 right of the lane's left line; the right padding was 4.0 to 5.55 (ACT-08/e: 4.0; ACT-08/d, g: 4.86, 5.549; not
  understood). Content flows are as usual, with the first element 5 below the header band (first element top 43.496 = band bottom 38.496 + 5, start ellipse r = 10).
- A transition between lanes is drawn as an elbow edge: from the source element's bottom centre down 5, horizontally to the target's centre x, down to the target's top (ACT-08/a: `51.635,117.629 -> 122.629 -> 114.179,122.629 -> 137.629`).
  The next element in another lane is still 20 below the previous element's bottom (137.629 = 117.629 + 20). Edges back to a lane use the same shape mirrored.
- A lane with no element on its own axis that holds branch columns of an `if` (ACT-08/f: B from the `then` branch and C from the `else` branch in Lane2)
  packs those columns left to right in branch order, 10 apart, starting 6 inside the lane (B centre 136.174, C centre 173.777). The decision's edges
  go to where the branch's elements are drawn: the `else` edge runs from the tip to C's centre and down. A branch that ended in another lane than it
  started returns from its last element 4 down, across to its first element's x + 4, then down to the join diamond (ACT-08/f: `136.174,215.762 -> 219.762 -> 44.14 -> 237.762`).
- Content x centre per lane is the lane centre +0.2 to +0.6 (51.635 vs 51.06 for ACT-08/a): not understood.
- `W = ceil(lastLaneRightLine + 27.8)` (ACT-08/a 173, c 235, d 294, e 347, g 118, i 220); `H = ceil(bottom + 20)` where bottom is the end of the lane lines (the last element's bottom).
- `skinparam SwimlaneTitleBackgroundColor` fills the title band (ACT-15/r), `SwimlaneTitleFontColor` colours titles; `SwimlaneBorderColor` was not seen to act (ACT-15/r); `<style> swimlane { BackgroundColor pink; LineColor red }` colours the first
  lane's band and **all** lane separators red (ACT-15/f).
- Fits (exact): ACT-08/a 173 x 288; ACT-08/b 173 x 234; ACT-08/g 118 x 180; ACT-08/i 220 x 255.

## 10. partition, group, package, rectangle, card (ACT-09)

- `partition Name {` ... `}` draws a frame `rect` (no radius, `fill none`, `stroke:#000;stroke-width:1.5`) around its content with a tab: a `path` `M tabRight,top L tabRight,top+9.488 L tabRight-10,top+19.488 L left,top+19.488`
  (stroke `#000` 1.5, `fill none`); tab right = left + title width + 10; the title is regular weight 14 px at x = left + 3, first baseline = top + 14.535 (ACT-09/a, b).
- Frame: left = lane left - 10 (x = 16 for content at 26), top = previous element bottom + 10 (start bottom 35 -> 45); content (first element top) = frame top + 36.488 (tab 19.488 + 17); frame bottom = last element bottom + 12 (ACT-09/a: frame height 136.754 for two
  actions). Width = max(content + 20, title width + 15). The edge from the previous element to the first element crosses the frame border (one 20 + 26.488 long edge, ACT-09/a).
  Edges in and out of a frame always meet its innermost content: the edge entering nested frames ends on the first
  element inside the innermost one, and the edge leaving starts at the bottom of the last element inside the innermost
  one (a merge diamond for a frame ending in an `if`), crossing every frame border (ACT-09/g, h; decision 0362).
- Elements after the partition are 20 below the frame bottom (ACT-09/b).
- Keywords: `group` is the same shape and a banner `Missing '{': write 'group G {' and close it with '}'` + `'end group' is deprecated: close the group with '}' instead` when written with `end group` (ACT-09/c); `package` draws a folder:
  polygon `25,45 46.921,45 53.921,67.488 73.279,67.488 73.279,135.621 25,135.621` with a line under the tab (`25,67.488` to `53.921,67.488`, the tab's slanted end), content offset 10 further right (ACT-09/d); `rectangle` draws a plain frame with the title centred at the top (no tab, height +8, ACT-09/e); `card` draws
  a frame with a line under a centred title (ACT-09/k).
- Colour: `partition #pink P {` fills the frame; `partition "P" #lightblue {` also accepted; `#pink;line:red` was not an error (ACT-09/f, l, q; q renders).
- Nested partitions (ACT-09/g): the inner frame is 10 inside the outer, outer top tab then inner tab 29.941 below. A partition containing `if` (ACT-09/h), two partitions in a row (ACT-09/i), an empty partition (ACT-09/j), `stop` inside (ACT-09/p), `start` inside (ACT-09/s) render.
- `<style> partition { BackgroundColor; LineColor }` and `skinparam PartitionBackgroundColor`, `PartitionBorderColor` (ACT-15/e, o).
- Fits: ACT-09/a 84 x 243; ACT-09/b 188 x 244; ACT-09/g 109 x 231.

## 11. Notes (ACT-12)

- `note right: text` or `note right` ... `end note`, `note left`, plain `note` (no side = right, ACT-12/k), `floating note left|right`. `hnote`, `rnote`, `note over` are **errors** (ACT-12/p, q, r).
- Attached note (`note right`): a `path` for the body with a pointer `M x,top L x,cy-4 L x-20,cy L x,cy+4 L x,bottom L x+w,bottom L x+w,top+10 L x+w-10,top L x,top` (fold of 10 at the top right, `fill #FEFFDD`,
  `stroke:#181818;stroke-width:0.5`) and a second `path` for the fold. Geometry (ACT-12/a): the body's left `x` is 20 right of the action's right edge (44.279 + 20 = 64.279), width = text width + 21, height = 15.311 x lines + 10 (25.311 for one line,
  40.622 for two), vertically centred on the action centre (action y 55..89.133, centre 72.066, note 59.411..84.722). Text 13 px at x + 6, first baseline top + 17.568. The pointer tip touches the action's edge at its centre.
  A left note (ACT-12/b) mirrors it: body right edge 20 left of the action's left edge; the diagram shifts right (the note box starts at x = 15).
- A note taller than the action pushes the next element down by half the excess on each side (ACT-12/c: two lines, 40.622 vs 34.133: gap to the next element 23.244 instead of 20). A note shorter than the action changes nothing.
- `floating note right: t` (ACT-12/d): the same box without a pointer and only 10 right of the action (x = 54.279), vertically centred on it.
- Notes on `start` (ACT-12/f), `stop` (ACT-12/g), in branches (ACT-12/h), in loops (ACT-12/s), a left and a right note on one action (ACT-12/l), Creole in notes (ACT-12/i), a coloured note `note right #pink: t` (ACT-12/j), several lines (ACT-12/t) all render; positions follow the same rule relative to
  the element. The canvas grows to `noteRight + 20`.
- Two notes on the same side of one element (ACT-12/m) stack vertically instead: one column starting 10 beside the element, each note centred in the column (width of the widest), 20 apart, no pointer;
  the stack counts 10 above and below for spacing (its height is the notes plus 20 each), is centred on the element, and the canvas reaches 30 beyond the column.
- A loop's return line passes 12 right of the notes in its body (ACT-12/s: note right edge 147.989, line at 159.989).
- `skinparam NoteBackgroundColor`, `NoteBorderColor` and `<style> note { BackgroundColor }` act (ACT-15/g, s).

## 12. Arrows and labels (ACT-10)

- `-> label;` puts a label on the next edge: 11 px at x = line + 4, the edge gets longer: A bottom 89.133, label edge 41.275 long (ACT-10/a: next element 41.275 below instead of 20; the label baseline is 21.455 below A's bottom). Several lines are allowed (ACT-10/i).
  `-->` and `->` without text are the plain edge (ACT-10/h, n).
- `-[#red]->`: line and arrowhead fill and stroke `#F00` (ACT-10/b). `-[dashed]->`: stroke width 1.5, `stroke-dasharray:7,7`; `-[dotted]->`: 1.5, `1,3`; `-[bold]->`: stroke width 2 (ACT-10/c-e). Combined `-[#blue,bold]->`, `-[#green,dashed]->` work
  (ACT-10/g, j, o). `-[hidden]->`: the edge is not drawn and the elements it joins are 20 apart without it (ACT-10/f: no `line`, B at y = 109.133). Unknown option words and `thickness=` are `No such color` (ACT-10/k, m, p).
- Creole in labels: `<color:red>` and `**bold**` accepted (ACT-10/q). An arrow statement opening a branch labels the first edge of the branch: its label replaces the branch label in the same place (`then (y)` + `-> label in branch;` shows only `label in branch`, right aligned at the left tip), its style stays on the edge (ACT-10/l). An arrow that is the whole branch (`else (no)` then `-> Continue;` before `endif`) instead labels the edge leaving the branch and the guard label stays (corpus `fhir-patient-correction/workflow-basic`).
- `skinparam ArrowColor red` and `<style> arrow { LineColor; LineThickness }` restyle every edge (line, arrowhead fill and stroke, thickness 3 gives `stroke-width:3`, arrowhead stroke stays 1, ACT-15/d, n).

## 13. label, goto, connectors (ACT-14)

All forms render (no error): `label L` / `goto L`, `(A)` connectors, undefined labels, duplicate labels. Measured:

- A connector `(A)` is a circle: `ellipse` r = 10, `fill #F1F1F1`, `stroke:#181818;stroke-width:0.5`; its name is drawn as a **vector `path`** (fill `#000`), not as text: plain sans-serif
  about 14 px (cap height 10.117), centred on the circle within half a pixel (ACT-14/c `A`, ACT-14/f `X`). Elements join it with ordinary edges (20 gaps).
- `label` draws nothing visible.
- A `goto` that **ends its flow** (nothing drawn follows it in that flow) closes the flow with an edge to nowhere: an ordinary 20 long edge with its arrowhead,
  leaving the last element and ending at nothing (ACT-14/a, d: A bottom 89.133, tip 109.133). This holds whether or not the label exists (d: `goto L9` is undefined).
  The canvas reserves 1 below the tip (height 130 = floor(110.133 + 19) + 1). Its invisible target keeps 13 either side of the edge: a branch holding only
  `goto` is a closed branch of width 26, so `if (C?) then (y) goto L1 else (n) :C; endif` lays out as an if/else whose `y` lane (10 outside the left tip) ends at
  the branch top with an arrowhead, and `C` bends to the axis 5 below its bottom with no join diamond (ACT-14/b, left lane at 29, canvas 132).
- Back edges to the label are not drawn as such: ACT-14/a adds a zero-length line at the tip and a line from y = 40 to the tip, both lying on the lane (not drawn by us).
  A `goto` followed by more of its flow (ACT-14/g) still closes the flow before it with the same 20-long edge to nowhere
  (A bottom 89.133, tip 109.133); the next element starts unconnected 10 below the tip (B top 119.133), as after `detach`.

## 14. Shapes by stereotype (ACT-13)

- SDL end characters (`:text|`, `:text<`, `:text>`, `:text/`, `:text]`, `:text}`) are **not recognised** by this oracle: the line is continued until a `;` appears (ACT-13/a-f render `A|` and `:B` as the two lines of one action; ACT-13/g, h fail with
  `Syntax Error?` because no `;` comes). The corpus files of IHE/ITI.Finance are oracle errors for this reason.
- The same shapes exist as stereotypes after the `;`: `:A; <<input>>`, `<<output>>`, `<<procedure>>`, `<<load>>`, `<<save>>`, `<<continuous>>`, `<<task>>` (ACT-13/i-p). For text width `t` (8.279 for `A`), height `h` = 34.133, top-left (x, y), text at x + 10:
  - `input`: polygon `x,y  x+t+30,y  x+t+20,y+h/2  x+t+30,y+h  x,y+h`  (a notch at the right; `t + 30` wide)
  - `output`: polygon `x,y  x+t+20,y  x+t+30,y+h/2  x+t+20,y+h  x,y+h`  (an arrow point at the right)
  - `procedure`: plain `rect` without radius (same size as an action) plus a vertical bar 5 inside each side (`line` x + 5 and x + w - 5, full height, ACT-13/l)
  - `load`: parallelogram `x,y  x+t+10,y  x+t+20,y+h  x+10,y+h` (ACT-13/m: `25,55 43.279,55 53.279,89.133 35,89.133`)
  - `save`: parallelogram `x+10,y  x+t+20,y  x+t+10,y+h  x,y+h` (ACT-13/n: `35,55 53.279,55 43.279,89.133 25,89.133`)
  - `continuous`: `t + 20` wide from point to point, no rectangle: one `path` of two open brackets `M x+5,y L x,y+h/2 L x+5,y+h M x+t+15,y L x+t+20,y+h/2 L x+t+15,y+h`
    (`M20,55 L15,72.066 L20,89.133 M38.279,55 L43.279,72.066 L38.279,89.133`, ACT-13/o); the fill colours only the two bracket wedges, the text area stays white; text at x + 10
  - `task`: plain `rect` without radius (ACT-13/p, ACT-15/j).
  All have `fill #F1F1F1`, stroke `#181818` 0.5 and the text at x + 10; the shapes are 20 to 30 wider than the plain action and the lane is centred on them (ACT-13/j-p).
- An unknown stereotype changes nothing (ACT-13/q). Two stereotypes: the first one wins (ACT-13/r). A multi line action with `<<input>>` grows the polygon height (ACT-13/s).

## 15. Styles and skinparams (ACT-15)

`<style>` selectors that acted (details in [style-blocks.md](style-blocks.md)): `activityDiagram { BackgroundColor }` (paints the whole canvas **and** the start ellipse, actions and stop disc: the colour is inherited by everything, ACT-15/a), `activity { BackgroundColor, LineColor, FontColor, FontSize }`
(ACT-15/b), `diamond { BackgroundColor, LineColor }` (ACT-15/c), `arrow { LineColor, LineThickness }` (ACT-15/d), `partition { BackgroundColor, LineColor }` (ACT-15/e), `swimlane { BackgroundColor, LineColor }` (ACT-15/f), `note { BackgroundColor }` (ACT-15/g), `.task { }` for `<<task>>` (ACT-15/j),
`start { BackgroundColor }` colours the start ellipse fill (ACT-15/i); `end { }` did not touch the stop ring; `fork { BackgroundColor red }` did not change the bars (ACT-15/k; use `skinparam ActivityBarColor`).
`element { MinimumWidth 150 }` (used by ch-vacd) makes every action 150 wide, centred on the lane (ACT-15/h: boxes 16 to 166, lane centre 91).

Skinparams that acted: `ActivityBackgroundColor`, `ActivityBorderColor`, `ActivityFontColor`, `ActivityFontSize` (ACT-15/l), `ActivityDiamondBackgroundColor`, `ActivityDiamondBorderColor`, `ActivityDiamondFontColor` (ACT-15/m), `ArrowColor` (line, arrowhead fill and stroke), `ActivityStartColor green` (start fill `#008000`; the
stop ring unchanged by `ActivityEndColor`), `ActivityBarColor`, `PartitionBackgroundColor`, `PartitionBorderColor` (ACT-15/n, o), `roundCorner 0` (ACT-15/p), `defaultFontName`/`defaultFontSize` (ACT-15/q), `SwimlaneTitleBackgroundColor`, `SwimlaneTitleFontColor` (ACT-15/r), `NoteBackgroundColor`, `NoteBorderColor` (ACT-15/s),
`conditionStyle` and `conditionEndStyle` (section 4). `monochrome true` changed nothing visible (ACT-15/t); `shadowing true` shadows the start, actions and the stop ring (section 2, ACT-15/p).

## 16. Page level and furniture (ACT-16)

- `title T` (bold 14 px): in ACT-16/a the 58.126 wide `My Title` is at x = 20 in a 100 wide canvas, baseline y = 33.535, and the flow is shifted down by 76.488 (first action at y = 92.488 instead of 16); the horizontal centring rule is not measured.
  With header, title and caption (ACT-16/f): header 10 px `#888` (y = 19.668), title baseline 46.313, caption 14 px centred below the flow (y = 204.934); the flow starts 89 down. Legend: `#DDD` rect, 7.5 radius, below the flow (ACT-16/g). Same furniture rules as defaults.md section 5.
- `scale 2` multiplies every coordinate, stroke width, font size and radius by 2 (ACT-16/j: 130 x 302; `rx` 25, font 24); `scale 800 width` gave a factor 4 (260 x 604, ACT-16/k; the factor is not 800/65); `scale max 100 width` did not scale a 65 wide diagram (ACT-16/l). The numbers are written already scaled, no `transform`.
- `skinparam svgDimensionStyle false` removes `width`, `height`, `style` from the root (ACT-16/o).
- Links in conditions and labels (`[[url text]]`) render as links (ACT-16/h); a Creole table inside an action (ACT-16/p) and `<&icon>` (ACT-16/m) render.

## 16b. Corpus evidence added in round 2 (decisions 0320 to 0322)

Measured on the stored official output of the 47 corpus files; each point names its file.

- Colour notice: one line per distinct message; for an action written over several source lines the message is
  `This syntax is deprecated, you must add <<#pink>> at the end of the line, after the ';'` (`member-match-consent-decision-flow`,
  `single-member-match-consent-decision-flow`). Banner lines of the ParticipantPadding notice use pitch 11.64, colour notices 21.64.
- `skinparam ParticipantPadding N` prints the six-line style notice (`workflow-overview`), as in sequence.md 1.4.
- In an action over several source lines a written `\n` is literal text (`overview-visit`).
- `title: text` is a title (`tewhatuora`); the title stays 14 px bold under `defaultFontSize 16` (`push-onboarding-flow`).
- Font sizes: branch and case labels take `defaultFontSize` when set, else 11; text inside a decision takes `activity FontSize`,
  else `defaultFontSize`, else 11; swimlane titles take `defaultFontSize`, else 18 (`UC_eMed_01_01_plancheck`, `MII-PRO`, `sf-activity`).
  Decision label colour is the default font colour; `ActivityDiamondFontColor` colours only the text inside (ACT-15/m).
- Decisions take `ActivityBackgroundColor` and `ActivityBorderColor` unless `ActivityDiamond...` is set (`sf-activity`, `MII-PRO`).
  `activity { ArrowColor }` colours edges (`UC_eMed`). The start ring and stop ring are `#222`; `ActivityStartColor` sets the start fill only,
  `ActivityEndColor` does nothing (ACT-15/n).
- `!theme plain`: white shapes, black outlines (width 1), black arrows, white start and stop symbols with black rings, Verdana text, title 22 px
  (`flowchart-debugging`, `MII-PRO`).
- `<style>`: `activityDiagram { BackgroundColor c }` also colours start, actions and stop disc (ACT-15/a); `start { BackgroundColor c }` on one line works
  (ACT-15/i); `.task { BackgroundColor c }` colours actions with `<<task>>` (ACT-15/j).
- `scale N width` enlarges by at most 4 (ACT-16/k); the cap is 4 for every `scale` form and the rule is in [scale.md](scale.md). The canvas of ACT-15/a and ACT-16/k is one unit wider than the plain `:A;` diagram (65 against 64); the rule is not known.
- Legend: lines keep their indentation relative to the least indented one; no fill when the document sets `backgroundColor`; corner radius is half of
  `roundCorner`; a legend at the top with no title starts 22 down (see 16b).
- Old-syntax arrows between quoted names (`"A" -[#cyan]r->[label] "B"`, three `IHE/pharm-mm` files): see decision 0320 and activity-legacy.md.
- A trailing arrow with a label before `repeat while` (`workflow-basic`) is drawn by the oracle and dropped by us (geometry lane).
- Not in the corpus, so not built: `<&icon>` glyphs, Creole tables in actions.
## 16a. Layout round 2: loops, frames, branches that end (decision 0310)

Measured on the probes cited; every number is exact to 0.001 on them.

- **Repeat.** The return line sits at `xb = max(hexagon tip, first-action right edge, widest body element right edge + 12) + 12`
  from the axis; a body decision adds 2 to its right edge and a nested repeat contributes its own `xb + 6` (ACT-05/h, j, c). Without a condition the closing
  diamond's return line is 14.14 beyond its tip instead of 12 (ACT-05/f). The `not (no)` exit label pushes the next element 12.135 further down (ACT-05/b, i).
  The return edge has an up arrowhead at the middle of its vertical segment (ACT-05/b, f).
- **Backward.** Only the last `backward` action is drawn (ACT-05/m). Repeat: with `repeat while (c) is (yes)` the action starts 24 right of the hexagon tip, without the label 10; the
  closing hexagon sits 10 lower than without `backward` (ACT-05/d, m). While: the action starts 12 right of the tip, its top is 10 below the hexagon, the body starts 22 below (not 20) when no `is` label is given, and the
  line from the hexagon tip enters the action's top (ACT-06/e).
- **Gap inside loop bodies.** Two consecutive actions in a loop body are `max(20, K - (hB - hA) / 2)` apart, with `hA`, `hB` their heights. `K = 27.5 - (hexH - 24) / 4` for repeat
  (ACT-05/e; corpus `fhir-registry-protocols-ig/workflow` gives the same K with 2-line conditions) and `K = 29.022` for `while ... is (yes)` (ACT-06/c); in that while the
  first body element is 32.135 below the hexagon instead of 36.955. Other element kinds in loop bodies are not fitted.
- **Frames.** Tab height = title text height + 3 (a 2-line title: 35.2 for Arial 14; content starts tab + 17 below the top). A frame whose title decides its width
  (`title + 15 > content + 20`) is drawn 0.453 lower, its width is `title + 15` and it is left aligned in a tile of `title + 20` (ACT-09/b, j). A partition holding an `if` is 10.86 wider on the left and 2 on the right (ACT-09/h).
  `package` reserves 11 right of its frame for the canvas (ACT-09/d). First child partition: content offset = tab + 10 (+0.453 if its title decides the width) (ACT-09/g, partly fitted).
- **Decisions.** An empty condition draws a 24 wide hexagon but still spaces the lanes as if it were 30 (ACT-03/n). The right extent of an if-else is 2 more than its widest element (ACT-03/n, k).
  When exactly one branch ends (`stop`, `end`, `kill`, `detach`) there is **no join diamond**: the open branch drops to 5 below the lower end of the branches, bends to the axis, and the next element is 15 below that (ACT-03/k, ACT-11/i, h).
  If the **first** branch ends with `detach`/`kill`, it is drawn beside the hexagon (25.747 right of the right tip, vertically centred on the hexagon) and the other branch runs straight below, labelled like an `if` without `else` (ACT-11/c, d).
- An if whose `then` branch is empty and whose `else` branch is not draws like an if without else around the `else` branch; the empty path carries the `then` label at the right tip (ACT-03/j).
- An elseif chain with an else lane: the axis is the centre of the extents with the right extent 16.698 beyond the else lane's right edge, but the canvas only reserves 1 beyond the drawn edge (ACT-03/c, exact).
- After `detach` or `kill` the next element is 10 below the previous element (ACT-11/e).
- **Notes in frames.** When the first (last) element of a frame carries a note taller than itself, the frame's content starts at tab + 10 (not tab + 17) plus
  half the excess, and half the excess is added below; the frame is tab + 10 + note height + 12 tall for one element (corpus `cancer-common/CancerJourneyData3`, scale 0.6).
- **Swimlanes.** A lane is `max(title + 10, c + 10, c / 2 + 25)` wide for content width `c` (a `stop` ring counts 12): ACT-08/g lane 1 39.14 for a 28.279 action, ACT-08/d
  lane B 38.451, ACT-08/e 236.221. A content-driven lane puts its axis at left + 6 + c / 2, a title-driven lane at its centre + 0.57. A multi-line title keeps its lines left aligned and is centred as a block (ACT-08/i).
  The canvas is `ceil(lastLaneRight + 27.8)` by `ceil(bottom + 20)`. An if-else in a swimlane diagram starts its branches 20 (not 10) below the hexagon and the join diamond is 4 lower (ACT-08/f, heights only; the lane widths of that probe are not fitted).

## 17. Probe index

| Case | Probes | Rows |
|---|---|---|
| `activity/ACT-01-actions` | a-y (h, q, r, s, y are errors) | ACT-01, ACT-16 |
| `activity/ACT-02-start-stop` | a-l (l is an error) | ACT-02 |
| `activity/ACT-03-if` | a-u | ACT-03 |
| `activity/ACT-04-switch` | a-j (k is an error) | ACT-04 |
| `activity/ACT-05-repeat` | a-m | ACT-05 |
| `activity/ACT-06-while` | a-k | ACT-06 |
| `activity/ACT-07-fork-split` | a-q (m is an error) | ACT-07 |
| `activity/ACT-08-swimlanes` | a-o | ACT-08 |
| `activity/ACT-09-partition-group` | a-s | ACT-09 |
| `activity/ACT-10-arrows` | a-q (k, m, p are errors) | ACT-10 |
| `activity/ACT-11-detach-kill` | a-i | ACT-11 |
| `activity/ACT-12-notes` | a-t (p, q, r are errors) | ACT-12 |
| `activity/ACT-13-sdl-shapes` | a-s (g, h are errors) | ACT-13 |
| `activity/ACT-14-label-goto` | a-g | ACT-14 |
| `activity/ACT-15-style-skinparam` | a-x | ACT-15 |
| `activity/ACT-16-title-links-creole` | a-p | ACT-16 |

## 18. Not measured or not understood

- The width rule of the canvas (`W`); one action alone is 1 px narrower than the same diagram with an edge. Exact positions of nested `if` (ACT-03/d: the outer lane distance is 98.046, 12.4 more than the formula gives, unexplained) and of `if` with an empty `then` (ACT-03/j); how branch widths propagate through three or more nesting levels. These matter: 25 corpus files use `if`/`else`; the ACT-03 numbers are fitted for the plain two-branch case only.
- Vertical branch geometry for `if` without `else`: the first branch element is 24.478 (label `yes`) or 32.955 (when elseif exists) below the hexagon and the formulas are only fitted on those probes.
- `while`: the position of the element after the loop (exit lane) is read from three probes; `repeat while` without a condition; the exit label `not (no)`.
- `switch` (section 5): why the lead and the label baseline change with the case count and label height; four or more cases.
- Two-lane (28) versus three-lane (10) spacing in `fork` and `split`.
- Swimlane content centring (+0.2 to +0.6) and the right padding of a lane (4.0 to 5.5); swimlane plus `partition`, plus notes (ACT-08/f is fitted, section 9).
- Swimlane plus `fork` is fitted on one probe only (ACT-08/o, decision 0362): the fork bar holds the branches that
  start in the fork's lane, the join bar is drawn in the lane current at `end fork` and holds the branches that end
  there. A branch in another lane leaves the fork bar 15 beside its axis (4 down, across, down) and reaches the join
  bar 16 beside the join axis (6 down, across, down); each bar extends 7 past such a point, and the next element's
  edge starts at the join's axis. `split`, `end merge` and three or more lanes are not probed.
- `goto`/`label` routing; `kill` in branches; `skinparam SwimlaneBorderColor`; shadows on shapes other than start, action and stop; `monochrome`; `handwritten`; themes (`!theme` appears in 2 corpus activity files).
- Colour of notes attached to partitions, `legend` inside swimlanes, `<style>` `title`, `header`, `footer`, `caption`.

## 16b. Corpus round 3 (decision 0330)

- **Title and furniture.** Title baseline 33.535 (14 px bold; 10 lower than the sequence and class rule), centred over canvas - 1; wider than the body it pads 20
  each side (ACT-16/a: 100 wide for the 58.126 title; ACT-16/i). Header and footer are inset 10. The canvas is `floor(shift + natural) + 1` in both axes.
  A left or right legend is 22 from the frame edge (ACT-16/g, `authorization-model-evaluation`); a top legend with no title starts 22 down and the body 3 below it.
  A bottom legend and caption (ACT-16/f, g: legend 4.9 higher, caption about 30 higher than our placement) are still unfitted.
- **Banner.** The notice box ends at 13 + width + 10 and the canvas at `floor(13 + box + 16.97)`; with a wider body the box stretches to the canvas (`single-member-match`: 1202.55 wide in a 1233 canvas, not fitted).
- **Notes.** The canvas grows to 20 beyond a note. The gap before an action whose note is taller is `max(20, 10 + excess)`; a frame starts its first note-bearing action at `tab + max(16, 10 + excess)`.
  A floating note is 10 right of the widest simple element of the flow (the column), an attached note of its own action.
- **Text lines.** Continuation lines of a multi-line action keep the indentation beyond the least indented line of the statement (the first line counts).
  `element { HorizontalAlignment center }` centres action lines; `skinparam Padding N` is N more on each side of an action (text N in) and of a hexagon.
- **Branches.** A `label` first in a branch adds 35 above that branch's first element, and in `orders-activity` the other branch's second element is 15 lower (not modelled).
  An `else` ending in `detach` beside an open `then`: the else branch sits right of the decision, 49.026 from the tip, centred on the decision's row; the decision is 6 right of the `then` axis, the edge down starts on the axis.
- Open: swimlane columns when one lane holds both branches of an `if` (`use-case-14-*`); a 35 (not 20) gap before an `if` inside a fork branch (`workflow-basic`); `fork` with an empty branch (`push-onboarding-flow`).

## 16c. Corpus round 4 (decision 0340)

- **Sibling branches.** Simple actions in the two branches of an `if` share a rank; a `label` opening a branch makes the sibling's second element 15 lower;
  a note taller than a branch's first action moves it down by half the excess.
- **Empty `else`.** One path from the left tip (label right-aligned there), `max(hexW/2 + 19.2, b.l + 10)` left of the axis; the else-less branch is drawn before the hexagon.
- **Swimlanes.** Drawn per lane (band, shapes, left border), right border last. Lane content is the union of decision branch columns at half the branch spacing either side of the axis
  (spacing `max(max(hexW,30) + 20, b1.r + b2.l + 20)`), labels included; a lane with no own-axis element packs columns 10 apart.
- **Trailing labelled arrow** before `repeat while` (no exit label) draws its label 6 right of the axis, 26 below the last element. A `split` in a frame adds 14 each side.
- Open: nested-if lane spacing, `!theme plain`, trailing spaces in notes, banner stretch, empty fork branch, `elseif ()` (see decision 0340).

## 16d. Rule-based T2 round (decision 1343)

Probe cases: `THM-03-activity-plain-margins` (`pl-a` to `pl-e`), `ACT-03-elseif-lane-grid` (`grid-xxxx`, 54 of the 81 combinations
measured), `ACT-03-elseif-lane-distance` (`chain-a` to `chain-h`, `three-y1` to `three-y13`), `ACT-03-nested-if-lanes`
(`if-then-nNN`, `if-else-a` to `if-else-j`). All numbers exact to 0.05 unless a tolerance is stated.

### Plain theme: smaller page margin

`!theme plain` moves every element 5 up and 5 left, and the canvas is 10 smaller each way (`pl-a`, one action: canvas 65 x 141; the same
diagram without the theme is 75 x 151): start circle centre at y 20 (default 25), action left edge at 11 (default 16). The text
height is the Verdana 34.584 for an action (not 34.133) in both. The file pair
`flowchart-debugging` and `MII-PRO-Terminologie-Entscheidungsbaum` (both `!theme plain`) differ from us by exactly this at their first element
(start circle at 20 against 25, and 94.475 against 99.475). Everything else in them needs the nested-if rules below.
`pl-d` (`if` without `else`): the action under the hexagon is 24.68 below it (ours 24.48) and the `yes` label is 11.06 below the hexagon bottom
(ours 10.64); `pl-e` (an `if` inside an `else`): the inner hexagon centre is 119.10 against 107.3 for ours after the margin is corrected, not understood.

### Lane distances in an `if` with `elseif` (ACT-03)

Branch lanes are numbered from the left; `h` is a decision hexagon's drawn width, `b` an action box's drawn width; each lane's centre is the
centre of both its hexagon and its action box. For adjacent branch lanes i and i + 1 the distance is

```
d(i, i+1) = max( h_i/2 + h_(i+1)/2 + 20,
                 b_i/2 + h_(i+1)/2 + 20,
                 h_i/2 + b_(i+1)/2 + 10,
                 b_i/2 + b_(i+1)/2 + 10 )
```

that is, the gap is 20 when the **second** element is a hexagon and 10 when it is a box. This reproduces 50 of the 54 `grid-*` cases and 6 of the 12 three-branch
chains (`three-y*`) exactly. The distance from the last branch lane to the `else` lane (else action `:E;`, label `(c)` or `(x)`; 14.1 half width) is

```
d(last, else) = max( h_last/2 + 28.89,  b_last/2 + 23.27 )
```

(all 54 grid cases and 11 of the 12 chains within 0.02). The constants 28.89 and 23.27 were measured with a one-letter else action only.

**Exceptions, measured and not explained.**

- Four grid cases `grid-lmmm`, `-lmsm`, `-lsmm`, `-lssm` (cond 1 wide, an action of the second branch of medium width): 3.1 more than the formula.
- In a three-branch chain the distance between lanes 2 and 3 is 10 more than the formula (the gap before the box is 20, not 10) in
  `three-y1`, `-y3`, `-y4`, `-y6`, `-y7`, `-y12`, and exactly the formula in `-y5`, `-y8`, `-y9`, `-y10`, `-y11`, `-y13`. The two groups differ in the widths of lane 1's
  elements and of lane 3's hexagon, not in any one of them (`-y12` +10 with h2 medium, b3 medium; `-y8` +0 with h2 wide, b3 medium; `-y13` +0 with h2 medium, b3 wide). Real file:
  `3-way-focusing` (two `elseif`) belongs here: our canvas is 892 wide against 923, and the +10 above would explain 10 of the 31.
- The `else` lane's left edge relative to the last hexagon tip is exact in 81 of 81 grid cases (tip + else label width + 10).

The start circle and the outer decision hexagon sit at the midpoint of the first branch lane's axis and a **pass-one** else-lane axis
(`last hexagon tip + 26`, whatever the boxes are), not of the drawn else lane (grid: for `lllm` the drawn else box is 3.8 further right than the
midpoint, for the wide-else-action case 4.4).

**Implementation (decision 1344).** The plain margin is implemented as a shift of 5 on the axis, the first element and the right and bottom margin (`pl-a` to `pl-c` exact; `pl-d`, `pl-e` and
a title under `!theme plain` are not: the title is also 5 higher in the oracle and the content below it 15.8 lower). The chain distance rule is implemented as written (`chain-a` to `chain-h`
lanes exact). Two corrections: the else action also clears **the label of the last branch** (drawn 4 right of that lane's axis) by 10 (`ACT-03-if/c`: `maybe` 35.14 wide, else lane 180.29), and the
else action clears the last branch action by 10. The start circle and the outer hexagon are still at the midpoint of the **drawn** lanes, which is wrong by 0.8 to 8 px in the chain probes (the
pass-one else axis is `tip + 26` for small actions and about `last action right + e.l + 12.2 + 0.03 e.l` for wide ones; not fitted).

### Nested `if`: the else lane of an inner decision

Case `if-then-nNN`: an outer `if` whose then branch holds an inner `if (Inner?) then (y) :A; else (n...n) :B; endif`, the outer else holds `:C;`.
`NN` is the number of `n` characters in the inner else label (6.83 px per `n` at 13 px).

- Lane axes for NN <= 10: A 30.14, inner hexagon 68.19, B 106.23 (A to B 76.09), outer else box C at `B + max(60.0, label width + 25)` (label width = 6.83 NN):
  NN 3 to 5: 166.23; NN 6: 172.19; NN 8: 185.85; NN 10: 199.50. The outer hexagon and the start circle are at `(68.19 + Cnominal) / 2` where `Cnominal` is that
  value (NN 3: 117.21; NN 10: 133.84).
- For NN > 10 the drawn else box moves **left** and the inner hexagon moves **right** by the same amount
  `delta = clamp((6.83 NN - 71.2) / 2, 0, 10.84)`: NN 11 delta 1.96 (hexagon 70.15, C 204.37 against nominal 206.33); NN 12 5.37; NN 14 and above 10.84
  (hexagon 79.03; NN 16 C 229.61, NN 24 C 284.22, NN 28 C 311.53). The start circle stays at the midpoint of the nominal values (NN 24: 181.63; NN 28: 195.28).
  The A and B boxes do not move. We place the else box and hexagon as for NN <= 10 plus the label width, so the lane is up to 10.84 too far right and the circle too far left
  (candidates, not checked file by file: `cgm flow`, `routing-mdm-t02`, `routing-oru-r01`, the `davinci` pair, `Condition-flow-Patient`; the clamp constants
  71.2 and 10.84 are measured, their origin is not known).
  Implemented in decision 1344 for a then branch that is one inner decision (all nine `if-then-n*` probes and `ACT-03-if/d` exact): the else lane is `max(spread + 0.85, inner spread / 2 + 60)` from the
  inner axis, less the pull. The first of the two terms is the old label-driven distance plus 0.85, the second is the 60 of `NN` 3 to 5 (we had 49.6). The corpus files of the list above
  are **not** repaired by it: `routing-mdm-t02` has an action before the inner `if` (the else lane is 8 further right in the oracle than ours: 30.0 between the inner else box and the outer else
  box against our 22.0), `cgm flow`, `Condition-flow-Patient` and the `davinci` pair differ in other ways.

Case `if-else-*` (an inner `if` in the outer **else**; outer then `:C;` is the leftmost lane): A, B inner action boxes at 90.15 and 166.24 (76.09 apart); then box C at 30.15
(60.0 left of A); inner hexagon centre 128.20 and outer hexagon / start 79.17 for short labels. The inner then label grows the lanes only past 4 characters:
`yyyy` as `y`; 8 `y`: inner hexagon 139.17, A 101.13, B 177.22; 12: 162.16, 124.12, 200.21; 16: 178.66, 140.62, 216.71; 24: 220.28, 182.23, 258.32 (growth 4.1 to 5.75 px per
character, not a straight line; the then box C stays at 30.15 and the start circle moves from 79.17 to 119.79). A wide inner then action (`AAAAAAAA`, `if-else-b`) gives
A 118.27 (86.2 wide), B 196.39, hexagon 157.33, start 93.74. Not fitted; a straight-line fit was tried and missed by up to 10 px (D15).

### Not probed or not fitted in this round

- `tewhatuora fhir-sdhr` (three files): fork and repeat rank gaps 9.5 larger than ours and 15 more before an action with a `#Color` prefix; no probe case, so no rule.
- `pacio-adi structure` (JSON, first object 45.25 lower than ours), `cgm flow` (`scale`), `sf-activity` (swimlane banner), `subscription-backport workflow-overview` (an unknown block starting
  with `Padding`): data-family and banner rules, not activity; see `data.md` and decision 1343.

## 19. Round 11: what the activity probes showed and what stays open (decision 1351)

Spec session on the oracle. Activity stands at 25 of 42 (T2, rule-based family). The aim was to turn the open causes of 16d and decision 1344 into rules. **No new rule is pinned in this
round**; four causes now have probe data that bounds them, and none of the 17 failing files is expected to move on the data below. The numbers are stored (`official/`) so the next
attempt can start from them. Honest reading (D15): the four causes behave like a global placement (a lane position depends on widths that are not neighbours), not like a local gap rule.

### 19.1 `if` with two `elseif` and an `else`: the last lane depends on the else width (`ACT-03-elseif-three-else`)

`e-base`: `if (C?)` / `elseif (A really quite long condition text here?)` / `elseif (C?)` with a long action / `else (x)` with `:E;`. Lanes of the chain: hexagons at 49.0 and 208.8 and a
chain axis at 231.6, last lane (the third branch) at **480.4**. Changing only the **else action width** `E` moves only the last lane:

| else action width (`w-0` to `w-7`, `e-*`) | 26.5 | 33.01 | 39.51 | 46.02 | 52.52 |
|-|-|-|-|-|-|
| last lane x | 480.4 | 478.9 | 475.65 | 472.4 | 470.52 |

Steps of -1.5, -3.25, -3.25, -1.88 for +6.5 of width each: **not a straight line**, so it is not one `max(...)` of two terms; the first two lanes do not move. A missing else label
(`e-none`) gives the same 480.4 as `e-base`; `w-3` and `w-7` (wider else actions) and `e-wide` give 470.52, the smallest value seen. Corpus
`3-way-focusing` needs +10 on one lane; no probe value reproduces +10 from the else width alone, so the cause is **not derivable** with these probes (the lane looks pulled left by the else width and saturating at 470.52, which suggests a global fit; not shown).

### 19.2 A nested `if` in **both** branches (`ACT-03-nested-if-else-rows`, `v-a` to `v-m`, `s-a` to `s-d`)

`v-a` / `v-b`: the then branch and the else branch each hold the same inner `if (D?)`: inner diamonds at 64.34 and 202.34 (138 apart; each inner `if` has its action boxes 68 apart, at 30.34 and 98.34, 168.34 and 236.34) and the outer
diamond at 133.34, i.e. **at the midpoint of the two inner diamonds**. An extra action before the inner `if` in the else branch (`v-a` against `v-b`) changes **no lane**, only the
rows below. `s-a` to `s-d` vary the inner `if` in one branch only: the outer diamond then sits at the midpoint of the two inner lanes as well (`s-a`: 116.6 for lanes 68.13 and 165.08).
This agrees with the rule in 16d (outer axis = midpoint of the first and else lanes). The probes were not reduced further: how the else lane of a nested `if` inside an `else` is derived
(the case `flowchart-debugging` and `MII-PRO` need) is **not** established by `v-*`. The corpus files with an action before the nested `if` and one lane 8 further right
(`routing-mdm-t02` of decision 1344) are not explained: no probe in `v-*` reproduces an 8 offset. **Partial.**

### 19.3 `switch` inside a `then` branch, and the else lane (`ACT-04-switch-in-if-gap`, `w-00` to `w-08`)

Outer diamond centre `O`, switch diamond centre `Sw` (from the stored output; the else action is `E` or a long text):

| probe | what is long | canvas W | `Sw` | `O` | `O - Sw` |
|-|-|-|-|-|-|
| `w-00` | nothing | 191 | 69.14 | 112.86 | 43.72 |
| `w-01` | 2nd case label | 307 | 69.14 | 176.5 | 107.36 |
| `w-02` | 2nd case action | 307 | 127.46 | 205.69 | 78.23 |
| `w-03` | 2nd label and 2nd action | 362 | 149.16 | 238.24 | 89.08 |
| `w-04` | 1st case label | 286 | 116.88 | 184.82 | 67.94 |
| `w-05` | 1st case action | 315 | 136.77 | 214.66 | 77.89 |
| `w-06` | else action | 356 | 69.14 | 154.02 | 84.88 |
| `w-07` | else action and 2nd label | 483 | 69.14 | 217.66 | 148.52 |
| `w-08` | else action and 2nd action | 483 | 127.46 | 246.85 | 119.39 |

Observed only: a long second-case label or action grows `O` (`w-01`: `O` +63.64 for a label 58 wider than `c2`), a long first-case label or action grows `Sw` (`w-04`, `w-05`),
a long else action grows `O` without moving `Sw` (`w-06`, `w-07`). No closed form was fitted; routing-oru-r01 and routing-mdm-t02 are two of the 17 files that have this shape. **Partial** (data only).

### 19.4 `if` with an empty branch body (`UC_eMed`) and the +15 row gap

- An `if` whose then or else body is empty (`UC_eMed`): in the oracle the branch label sits left of the arrow tip and the merge diamond is 16 below the decision (measured in the
  reduction of the corpus file; no stored probe case). Not fitted into a rule.
- Rank gaps of +15 over ours (and +9.5 for a fork in tewhatuora, decision 1344) appear in the failing files when a block follows a branch (tewhatuora x3, `Condition-flow-Patient`,
  `davinci` x2). The cases of this round did not isolate the offset, and it is not a constant over the reductions. **Not derivable.**

### 19.5 Swimlane switch inside a `split` branch (`ACT-08-split-lanes-in-branches`, `p1` to `p5`)

`p1`: `split` with `|Server|` before the first branch and `|Client|` in the second (`kill` ends); `p2` to `p5` move the lane statement across the `split`/`split again` boundary and add
actions. The probes are stored with official output (lane widths of `p4`, `p5`, the shapes of `sf-activity` and `workflow-overview`, are in the SVGs); no rule was isolated. **Not derivable**; no corpus file is expected to move.

### 19.6 What stays out of reach

| cause | files | status |
|-|-|-|
| the plain-theme title offset (title 5 higher in the oracle, content 15.8 lower under `!theme plain`) | the plain-theme files of 16d | **not derivable** (one probe family, two differences with unknown shared cause) |
| `dsa_breach` (`elseif ()` with an empty condition label, `if` / `elseif` / `else` with the chain and a trailing `stop`): start circle and rows below the chain | `dsa_breach` | **not derivable** (the pass-one else axis rule of 16d; the lanes are exact) |
| the three-branch `elseif` +10 (19.1) | `3-way-focusing` | **not derivable** |
| the nested-if sevens (`cgm`, `routing-mdm-t02`, `routing-oru-r01`, `davinci` x2, `Condition-flow-Patient`, `UC_eMed`) | 7 | **partial** (19.2, 19.3, 19.4) |
| `tewhatuora` x3, `pacio-adi structure`, `workflow-overview`, `sf-activity`, `cgm` (`scale`), `workflow-basic` | 7 | not probed beyond 19.4 and 19.5; the data-family and banner causes belong to `data.md` |

Expected activity files gained by the next implementation session from this round: **0 with confidence**; 19.2 and 19.3 may each move a file once the nested placement is
implemented, but neither has a fitted number.

### 19.7 Implementation round (decision 1357): nothing pinned, nothing built

One attempt per cause on the stored probes, no code change. `ACT-03-nested-if-else-rows` `v-a`: the else branch of the outer `if` is 19.5 right of ours and its nested `if` row sits 15 lower
than ours (`D?` 228.4 against 213.4) when **both** branches hold a nested `if` and the else branch has two actions before it; `v-b` (one action each side, identical branches) has the
19.5 lane shift and no vertical gap, `v-c` and `v-d` (a nested `if` in the else branch only) have an 11.5 lane shift and our existing +15 matches. So the +15 depends on both branches
holding an `if` and on the action count, and the lane shift on the then branch's inner extent: two parameters that the probes do not separate. `ACT-03-elseif-three-else` (12 of 18
images pass), `ACT-04-switch-in-if-gap` (2 of 9) and `ACT-08-split-lanes-in-branches` (0 of 5) stay as 19.1, 19.3 and 19.5 describe them. No corpus activity file moves (25 of 42).
