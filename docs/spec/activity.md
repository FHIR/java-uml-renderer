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
and similar statements is an activity diagram (corpus: `@startuml`). A diagram of only `:A;` lines is an activity diagram (ACT-01/a), and so is one of bullet lines `* a` / `** b` (section 21).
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

**Our resource limits** (not oracle behaviour; input is untrusted): more than `maxNestingDepth` open frames of any kind (`if`, `switch`, `while`,
`repeat`, `fork`, `split`, `partition`, `group`, `package`, `rectangle`, `card`) is the error `The diagram is nested too deeply (more than N levels)` at
the line that opens the deepest one. A stack-safety ceiling of 128 frames applies when the configured limit is higher.
More than `maxElements` elements (every statement node, every closed frame, the first action of a `repeat` and a
`backward` action) is `Too many elements in the diagram (limit N)`. A layout that ends after its budget is `layout budget exceeded`, never a late
image (decision 1390). The probe that decides whether a block is an activity diagram, and the parse, poll the block's deadline at every
line. The renderer also checks the deadline after a successful parse, before drawing. If it has passed, the block
reports `The layout time budget was exceeded` at its `@start` line and no other family is tried. An SVG longer than
`maxOutputChars` is refused with `the drawing is too large (more than N characters)`. See
[decision 1416](../decisions/1416-layout-budget-and-limits.md) and [decision 1430](../decisions/1430-deadline-and-limits-coverage.md).

### 1.3 Colour prefix syntax is ignored with a banner

`#pink:A;`, `#FF0000:C;`, `#lightblue/pink:A;`, `#lightblue|pink:A;` and even `#nosuchcolor:A;` draw the action **uncoloured** (`#F1F1F1`, stroke `#181818`)
and a warning banner at the top of the image (ACT-01/f, t, u, v; ACT-03/u; ACT-04 corpus pattern `#pink:return 422...;`). The banner has the text
`This syntax is deprecated and the color is ignored: write ':A; <<#pink>>' instead of '#pink:A;'` (one banner line per statement, `<` written
`&lt;`, the user's own colour spelling is copied). Banner geometry: `rect` at (13, 13), `fill #FFC`, `stroke:#FD8;stroke-width:3`, `rx=ry=2.5`, width = widest
line + 10 (606.03 for a 596.03 wide line); each line is a 10 px `monospace` text at x = 20, first baseline y = 23.641, pitch 21.64; height
16.641 for one line and 38.281 for two. Everything else is shifted down by the banner height + 5 (ACT-01/f: first action at y = 59.281). The canvas
width is banner right edge + 17.97 (`ACT-01/f` 637). The text above is the oracle's; the renderer draws this banner in its own words, with the same number of characters per line (decision 1434).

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

The placement model of section 20 supersedes the distances below; they are what it produces for flat branches.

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

Superseded by 20.5 and 20.7. The numbers below are observations the model reproduces.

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
- Keywords: `group` is the same shape and a banner `Missing '{': write 'group G {' and close it with '}'` + `'end group' is deprecated: close the group with '}' instead` when written with `end group` (ACT-09/c; the renderer draws this banner in its own words, with the same number of characters per line (decision 1434)); `package` draws a folder:
  polygon `25,45 46.921,45 53.921,67.488 73.279,67.488 73.279,135.621 25,135.621` with a line under the tab (`25,67.488` to `53.921,67.488`, the tab's slanted end), content offset 10 further right (ACT-09/d); `rectangle` draws a plain frame with the title centred at the top (no tab, height +8, ACT-09/e); `card` draws
  a frame with a line under a centred title (ACT-09/k).
- Colour: `partition #pink P {` fills the frame; `partition "P" #lightblue {` also accepted; `#pink;line:red` was not an error (ACT-09/f, l, q; q renders).
- Nested partitions (ACT-09/g): the inner frame is 10 inside the outer, outer top tab then inner tab 29.941 below. A partition containing `if` (ACT-09/h), two partitions in a row (ACT-09/i), an empty partition (ACT-09/j), `stop` inside (ACT-09/p), `start` inside (ACT-09/s) render.
- `<style> partition { BackgroundColor; LineColor }` and `skinparam PartitionBackgroundColor`, `PartitionBorderColor` (ACT-15/e, o).
- Fits: ACT-09/a 84 x 243; ACT-09/b 188 x 244; ACT-09/g 109 x 231.

## 11. Notes (ACT-12)

- `note right: text` or `note right` ... `end note`, `note left`, plain `note` (no side = **left**, ACT-12/k, `ACT-12-placement-notes-side/nd`; corrected in 22.5), `floating note left|right`. `hnote`, `rnote`, `note over` are **errors** (ACT-12/p, q, r).
- Attached note (`note right`): a `path` for the body with a pointer `M x,top L x,cy-4 L x-20,cy L x,cy+4 L x,bottom L x+w,bottom L x+w,top+10 L x+w-10,top L x,top` (fold of 10 at the top right, `fill #FEFFDD`,
  `stroke:#181818;stroke-width:0.5`) and a second `path` for the fold. Geometry (ACT-12/a): the body's left `x` is 20 right of the action's right edge (44.279 + 20 = 64.279), width = text width + 21, height = 15.311 x lines + 10 (25.311 for one line,
  40.622 for two), vertically centred on the action centre (action y 55..89.133, centre 72.066, note 59.411..84.722). Text 13 px at x + 6, first baseline top + 17.568. The pointer tip touches the action's edge at its centre.
  A left note (ACT-12/b) mirrors it: body right edge 20 left of the action's left edge; the diagram shifts right (the note box starts at x = 15).
- A note taller than the action pushes the next element down by half the excess on each side (ACT-12/c: two lines, 40.622 vs 34.133: gap to the next element 23.244 instead of 20). A note shorter than the action changes nothing.
- `floating note right: t` (ACT-12/d): the same box without a pointer and only 10 right of the action (x = 54.279), vertically centred on it.
  This 10 is a compressed 20 (22.5); next to a wider element it stays 20.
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
  `single-member-match-consent-decision-flow`; the renderer draws this banner in its own words, with the same number of characters per line (decision 1434)). Banner lines of the ParticipantPadding notice use pitch 11.64, colour notices 21.64.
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
| `activity/ACT-01-bullet-actions` | 13 named images (section 21) | ACT-01 |
| `activity/ACT-03-placement-ifelse` | 15 named images (20.4, 20.9, 20.11 A) | ACT-03 |
| `activity/ACT-03-placement-nested` | 20 named images (20.4, 20.5) | ACT-03 |
| `activity/ACT-03-placement-vertical` | 21 named images (20.3, 20.6) | ACT-03 |
| `activity/ACT-03-placement-beside` | 13 named images (20.5) | ACT-03 |
| `activity/ACT-03-placement-elseif` | 14 named images (20.7, 20.11 C) | ACT-03 |
| `activity/ACT-12-placement-notes` | 5 named images (20.8) | ACT-12 |
| `activity/ACT-07-placement-fork` | 71 named images (22.2, 22.3) | ACT-07 |
| `activity/ACT-05-placement-repeat` | 40 named images (22.2, 22.4) | ACT-05 |
| `activity/ACT-15-placement-fonts` | 13 named images (22.1) | ACT-15, ACT-03 |
| `activity/ACT-12-placement-notes-side` | 7 named images (22.5) | ACT-12 |
| `activity/ACT-09-placement-partition` | 8 named images (22.6) | ACT-09 |

## 18. Not measured or not understood

- Section 20 (decision 1372) now covers the canvas width (except a diagram of one action alone, still 1 px narrower than 20.10 gives), nested `if`, `if` without `else`, empty branches and `elseif` chains; the rest of this item is kept for history.
  The width rule of the canvas (`W`); one action alone is 1 px narrower than the same diagram with an edge. Exact positions of nested `if` (ACT-03/d: the outer lane distance is 98.046, 12.4 more than the formula gives, unexplained) and of `if` with an empty `then` (ACT-03/j); how branch widths propagate through three or more nesting levels. These matter: 25 corpus files use `if`/`else`; the ACT-03 numbers are fitted for the plain two-branch case only.
- (Covered by 20.5 and 20.7.) Vertical branch geometry for `if` without `else`: the first branch element is 24.478 (label `yes`) or 32.955 (when elseif exists) below the hexagon and the formulas are only fitted on those probes.
- `while`: the position of the element after the loop (exit lane) is read from three probes; `repeat while` without a condition; the exit label `not (no)`.
- `switch` (section 5): why the lead and the label baseline change with the case count and label height; four or more cases.
- Two-lane (28) versus three-lane (10) spacing in `fork` and `split` (still open, 20.14).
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

**Superseded by section 20 (decision 1372)** for the lane distances, the exceptions, the pass-one else axis and the nested pull/clamp: the
placement model reproduces all of these probes (20.12). The plain-theme margins stay valid and are part of 20.10.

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

**Superseded by section 20 (decision 1372)** for 19.1, 19.2 and 19.4: the placement model reproduces `ACT-03-elseif-three-else` and
`ACT-03-nested-if-else-rows`, and the +15 row gap is a nominal 35 kept open by the other branch. 19.3 and 19.5 stay open (20.14).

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

## 20. Placement model (decision 1372)

Spec session of 2026-12-04 on the pinned oracle. This section replaces the local gap rules of 4.2, 4.3, 16a (decisions), 16d and 19 for
every construct it covers. Where an older statement disagrees, this section wins; the older numbers stay as observations because they are
what the model produces on those probes. Probe cases: `ACT-03-placement-ifelse`, `-nested`, `-vertical`, `-beside`, `-elseif`,
`ACT-12-placement-notes` (index in section 17). The model also reproduces the stored probes of earlier rounds that were recorded as not
derivable (20.12).

### 20.1 The idea and the order of evaluation

The new-syntax activity layout does not use the graph engine: dot and smetana give the same output. Every position follows from four steps,
always in this order:

1. **Nominal layout.** A recursive box model. Each block (an element, a sequence, a decision, a switch) is laid out in local coordinates
   with its axis at x = 0 and its top at y = 0. It reports its height `h`, whether it is *open* (the flow continues below it) or *closed*,
   and two padded extents `EL` (left of the axis) and `ER` (right of the axis). A parent places its children using only their `h`, `EL`, `ER` and open flag.
   Nominal vertical gaps are larger than the drawn ones (35, not 20), and nominal lane distances can be larger than the drawn ones.
2. **Global horizontal compression.** All *solid* items of the whole diagram (20.9) are projected onto the x axis. Wherever the projection has
   a gap wider than **10**, the gap shrinks to 10, and every item that starts at or right of the gap moves left by the excess.
3. **Global vertical compression.** The same on the y axis with **20**: every gap wider than 20 in the y projection of all solid items
   shrinks to 20, and everything below it moves up by the excess.
4. **Translation and canvas.** The result is moved so that the leftmost item sits on the left margin and the first item on the top margin (20.10);
   the canvas follows from the extents.

Compression is what made the old local rules look irregular. For example, an element is 20 below the previous one only when nothing in another branch
overlaps that gap in y. Inside a branch whose sibling branch has an element spanning the gap, the drawn gap stays at the nominal 35 (20.11, example B).
Likewise a lane is drawn closer than its nominal distance whenever the x gap between the columns is empty over the whole height of the diagram.
Because compression works on the whole diagram, a long action far above a decision can stop the decision's lanes from being drawn in (20.11, example A).

Notation: `textW(s)` is the measured width of `s` (defaults.md; condition text and branch labels at 11 px, action text at 12 px, note text at 13 px).
`hexHalf` is half the drawn hexagon width.

### 20.2 Elements

| element | drawn box (local, axis 0, top 0) | h | EL = ER | open |
|-|-|-|-|-|
| action | `w = max line textW + 20`, `x = -w/2`; text at `x + 10`, first baseline `21.602`, further lines `+ 14.133` | `14.133 lines + 20` | `max(w/2, 15)` | yes |
| `start` | circle r 10 | 20 | 15 | yes |
| `stop` | rings r 11 | 22 | 15 | no |
| `end` | crossed circle r 10 | 20 | 15 | no |
| `detach`, `kill` | nothing | 0 | 0 | no |
| hexagon | `w = max(textW(cond) + 24, 48)`; empty condition: `w = 24`, spaced as 30 in an elseif chain; text centred (`x = -textW/2`), baseline `16.157` | 24 | (part of its decision) | - |
| join diamond | 24 x 24 centred on the axis | 24 | - | - |

A branch label is a solid item 11 px high in the projections. Horizontally it spans its text (`[x, x + textW]`). Vertically it spans `[baseline - 9.68, baseline + 1.5]`.

### 20.3 Sequence

Children are stacked on the common axis. The gap after a child is **35** if the child is open and **10** if it is closed. A sequence's `EL` and `ER`
are the maxima over its children, its height is the sum, it is open when its last child is open, and it is empty when it has no child. These are nominal values: 35 becomes the familiar 20 after
vertical compression whenever nothing else spans the gap.

### 20.4 `if` / `else` with two normal branches

Let `T` and `E` be the laid-out branch sequences, `hw` the hexagon width and `hh = hw/2`. The rule applies when neither branch is empty and neither branch is
*only* closers (20.5).

```
D       = max(hw + 20, ER(T) + 20 + EL(E))       lane distance
c1, c2  = -D/2, +D/2                             branch axes; hexagon centred on 0, top 0
T, E    top at 34  (hexagon bottom + 10)
labels  then label right-aligned at the left tip (x = -hh - textW), else label at the right tip (x = hh); both baselines 9.68
join    both branches open:  diamond top = max(bottom T, bottom E) + 6; h = diamond bottom; open
        exactly one closed:  no diamond; h = max(bottom T, bottom E) + 6; open
        both closed:         no diamond; h = max(bottom T, bottom E); closed
EL      = max(D/2 + EL(T) + 10, hh + textW(then label))
ER      = max(D/2 + ER(E) + 10, hh + textW(else label))
```

The "+ 10" in `EL`/`ER` is the only padding an `if` adds around its branches. A nested `if` therefore pushes its neighbour lane exactly `10` further
than its own widest element. In `ACT-03-placement-nested`, `else-if-a12` and `then-if-b16` show the inner label term taking over from the
branch term.

### 20.5 One branch straight down: `if` without `else`, an empty branch, a branch that only ends

**Straight down.** Applies when the `else` is missing or empty (the then branch goes down), when the `then` is empty (the else branch goes down
and the then label moves to the right tip, as in 16a), and when one branch consists only of closers (`stop`, `end`, `detach`, `kill`). In that
last case the other branch goes down.

- The down branch starts at y = `24 + 24` (no label) or `24 + 24.478` (with a label); its label is at `x = 4`, baseline `24 + 10.635`. Free gaps then compress
  (24 to 20); the drawn 24.478 of ACT-03/b is the case where the label blocks it.
- The decision hexagon of a straight-down `if` reserves **9** left of its left tip for the page margin (only matters when it is the leftmost item,
  20.10).

**Without a beside branch** (missing or empty else):

```
else line  x = max(hh + 12, rightmost drawn x in the down branch + 10)       (not solid)
diamond    top = bottom of down branch + 24 (nominal), when the down branch is open; h = diamond bottom
           down branch closed: h = bottom + 20 (not measured)
EL         = max(hh, EL(down) + 10)
ER         = max(hh + 12, ER(down) + 22, 4 + textW(down label))
```

**Closed branch drawn beside** (a branch that is only `stop`/`end`/`detach`/`kill`):

```
gap        = max(22, textW(beside label) + 11)
ring       stop: circle r 11 with left x = hh + gap, top 1;  end: r 10, top 2 (vertically centred on the hexagon)
arrowhead  10 long, ending at the ring (solid)
label      the beside branch's label at the tip (x = hh), baseline 9.68
h          = bottom of down branch + (4 when this if is the last element of an enclosing branch, else the same 24 / 24.478 as the top offset)
EL         = max(hh, EL(down) + 10)
ER         = max(hh + gap + 34, ER(down) + gap + 44)
open       = down branch open
```

At top level the gap compresses from 22 to 20 (the ring is then 20 from the tip). `ACT-03-placement-beside` covers labels from 1 to 10
characters (`label-*`), condition widths (`ext-*`), two in a row (`two-in-a-row`) and a beside `if` as the last element of a branch (`in-branch`, `nested-last`).
A branch that ends in `detach` **after** other elements is also drawn beside the decision, vertically centred on it (16a; corpus `davinci`). Its
horizontal offset is not covered here (20.14). **Resolved, 23.3.**

### 20.6 Vertical compression and blocking (worked through in `ACT-03-placement-vertical`)

The 35 / 10 nominal gaps and the 24 / 24.478 decision offsets combine with step 3. Element pairs drawn 20 apart are pairs whose nominal 35 gap
had nothing else in it. Pairs drawn further apart (35, or anything between) have a gap that is partly covered by a sibling branch's element. Examples from the case:

- `rows-3` (then: a three-line action and `A2`; else: `B`, `B2`, `B3`): `A2` is 35 below the three-line action, because `B2` covers that gap in y;
  `B2` and `B3` are 35 apart because `A2` covers theirs. No y gap exceeds 20, so nothing moves.
- `blocked-seq`, `blocked-beside`, `blocked-noelse`, `blocked-ifelse`, `blocked-one-closed`: a tall action in the other branch keeps every
  nominal gap of the observed branch visible (35 after an element, 24 / 24.478 below a straight-down hexagon, the one-closed `+ 6`), which is how
  the nominal values above were measured.
- `one-closed`, `both-closed`: after a decision with one closed branch the next element is drawn 20 below the lower branch end (nominal 6 + 35,
  compressed); with both closed the decision is closed and the next element follows 10 below.

### 20.7 `elseif` chains

For each condition branch `i` (hexagon width `hw_i`, branch sequence `B_i`, label `l_i`):

```
sh_i    = max(hw_i, 30) / 2
colL_i  = max(sh_i, EL(B_i))
colR_i  = max(sh_i, ER(B_i), textW(l_i))
x_1     = 0;  x_(i+1) = x_i + colR_i + 20 + colL_(i+1)       hexagons side by side, each on its column axis
then top  = 24 + 20 (unlabelled) or 24 + 32.955 (labelled), measured from the hexagon top
labels  at x_i + 4, baseline 24 + 10.635
else    column axis xe = x_last + colR_last + 20 + EL(Else); right = xe + ER(Else); else label at the last right tip, baseline 9.68
        else top = 24 + 23 (no then label in the chain) or 24 + 29.477 (any then label), minus (first element height - 34.133) / 2
no else a virtual column: xe = x_last + colR_last + 35, right = xe + 15
axis    = (x_1 - colL_1 + right) / 2          all hexagons are shifted so that this is 0
join    a horizontal line at max(branch bottoms) + 20, from x_1 to xe (solid in y only); h = that line
EL, ER  = axis distances to the row's left and right edges + 10 (assumed; no probe isolates it)
```

The arrowheads between neighbouring hexagons are solid, which keeps their 20 gaps from compressing. The first hexagon reserves the same 9 page margin
as a straight-down decision. Example C (20.11) works one chain through. This reproduces all 54 measured cases of `ACT-03-elseif-lane-grid`, the 20 of
`ACT-03-elseif-lane-distance` and the 18 of `ACT-03-elseif-three-else`. The "+10 on lane 3" and the "pass-one else axis" of 16d and 19.1 come from
`colR` taking the then label and from the virtual else column.

### 20.8 `switch` and notes inside the model

**switch** (geometry of section 5, placed in the model):

```
case lanes   packed: line_1 = 0; line_(i+1) = line_i + max(ER(B_i), textW(label_i)) + 20 + EL(B_(i+1))
axis         middle of [line_1 - EL(B_1), line_n + max(ER(B_n), textW(label_n))]; hexagon centred on it
             with 2 or more cases, the first and last lanes are at least hh + 15 from the axis
lane top     24 + lead + 12.955 (label lines of that case), lead = max(30 (2 cases) | 22.955 (3 or more), 8.865 + 12.955 x max label lines)
label        at the lane axis; baseline 24 + 21.455 (24 + 16.112 with 3 or more cases whose labels are all one line) + 12.955 per further line
diamond      top = max lane bottom + 10 (2 cases) or 20 (3 or more)
EL, ER       = the outer lane extents, no extra padding
```

Compression then draws the outer lanes in toward the hexagon tips, which is the "10 from the tip" of section 5.

**Notes.** A note keeps the geometry of section 11 relative to its element. In the model a right note adds `20 + noteW` to its element's `ER`,
where `noteW = textW at 13 px + 21`; a left note adds the same to `EL`. Notes are solid in both projections. These two rules were hand-checked on
`ACT-12-placement-notes` `then-right-blocked` and `then-right-free`. The prototype of 20.12 does not place notes, so the case is stored but not
verified end to end (20.14).

### 20.9 The solid set

Solid in **both** projections: action boxes, start/stop/end circles, hexagons, join diamonds, branch labels, notes, the arrowheads between
elseif hexagons and the arrowhead before a beside ring. Solid in **y only**: the join line of an elseif chain. **Not solid**: edges, the else line of a
straight-down `if`, and text, which moves with its box. An item moves when its own start coordinate (left x, or top y) is at or after the gap. A label's
vertical start is its `baseline - 9.68`.

### 20.10 Translation, margins and canvas

- Left: `x0` makes the smallest *effective left* equal to **16**. The effective left is the box left for actions and diamonds,
  `x + 1` for labels and circles (they reach 15), and `left tip - 9` for a straight-down or first-elseif hexagon (hexagon at x = 25 when it is leftmost).
- Top: the first item's top is 15 for a circle and 16 for anything else. A title or other page furniture above the flow follows section 16; it
  shifts the whole block and is already right in our output.
- Canvas: `W = floor(R + 20)` where `R` is the maximum over action boxes of `max(x + w, centre + 15)`, hexagons and diamonds `x + w`, labels `x + w + 1`,
  circles `x + w`, and the else line of a straight-down `if` `x + 15`. `H = floor(B + 19) + 1` where `B` is the lowest bottom of boxes, hexagons, diamonds,
  circles and the elseif join line.
- `!theme plain`: margins 11 and 10 instead of 16 and 15, canvas 5 smaller in both directions, action line height 14.584 and first baseline 22.064,
  hexagon baseline 16.375, label baseline 9.69 (16d).

### 20.11 Worked examples

**A. `ACT-03-placement-ifelse/then-24`** (`start`, `if (C?) then (yes)`, then: a 24-letter action, else (no): `:B;`, `stop`).

- Nominal: `hw = 48` (`C?` is 12.251, so the 48 minimum applies), `ER(T) = 218.703/2 = 109.352`, `EL(E) = max(26.902/2, 15) = 15`.
  So `D = max(68, 109.352 + 20 + 15) = 144.352`, `c1 = -72.176` and `c2 = 72.176`. The then box spans -181.527 to 37.176 and the else box 58.725 to 85.627.
  Label `yes` spans -41.483 to -24 and `no` spans 24 to 37.583. The hexagon is at y 55 (35 below the start circle), the branches at 89, the diamond at 129.133 and the stop ring at 188.133.
- x compression: the projection has one gap wider than 10, from the end of `no` (37.583) to the else box (58.725). It is 21.142 wide, so everything from 58.725 on
  moves 11.142 left.
- y compression: start circle bottom 20 to label top 55 (64.68 - 9.68): 35, so 15 is cut. Diamond bottom 153.133 to the ring at 188.133: 35, so 15 is cut.
- Translation: then box left -181.527 goes to 16, so `x0 = 197.527`. Drawn values: `B` box at 58.725 - 11.142 + 197.527 = 245.110 (text 255.110, oracle 255.111),
  hexagon at 173.527 (oracle polygon 173.527, 55), ring centre y 184.133.
- Canvas: `R = B centre + 15 = 273.561`, so `W = 293`. `B = 195.133`, so `H = 215`. The oracle canvas is 293 x 215.

**B. `ACT-03-placement-vertical/rows-3`** (see 20.6): every gap in the y projection is 6 to 7, so nothing is cut. The drawn gap between
the three-line action and `A2` is the nominal 35, and the canvas is 139 x 353 as in the oracle.

**C. `ACT-03-placement-elseif/label-1`** (an 800 px action above `if (C1?) then (yyyyyyyyyy) :A; elseif (C2?) then :B; else :E;`):

- `sh = 24` for both hexagons. Column 1: `colL = 24`, `colR = max(24, 15, 57.471) = 57.471`. Column 2: `colL = colR = 24`.
  So `x_2 = 57.471 + 20 + 24 = 101.471`, `xe = 101.471 + 24 + 20 + 15 = 160.471`, `right = 175.471`, and the axis is `(-24 + 175.471)/2 = 75.736`.
- Tops: `A` 24 + 32.955 below the hexagon top (labelled), `B` 24 + 20, `E` 24 + 29.477 (the chain has a label).
- The wide action above covers the whole row in x, so no x gap opens. Drawn: hexagons at 326.624 and 428.095, `A` text 346.485, `B` 448.644, `E` 507.843
  (oracle 346.484, 448.644, 507.843). Canvas 856 x 282 in both.

### 20.12 Verification

A scratch prototype implemented 20.1 to 20.10 for actions, start, stop, end, detach, `if`/`elseif`/`else` and `switch`, reading text widths from the
stored SVG so that only placement was tested. It compared every text position against the oracle with the T2 tolerance (2 px) and found:

| probe case | modelled | exact | not exact |
|-|-|-|-|
| `ACT-03-placement-ifelse`, `-nested`, `-vertical`, `-beside`, `-elseif` | 83 | 83 | - |
| `ACT-03-elseif-lane-grid` (16d) | 54 | 54 | - |
| `ACT-03-elseif-lane-distance` (16d) | 20 | 20 | - |
| `ACT-03-elseif-three-else` (19.1) | 18 | 18 | - |
| `ACT-03-nested-if-lanes` (16d) | 19 | 19 | - |
| `ACT-03-nested-if-else-rows` (19.2) | 17 | 17 | - |
| `ACT-03-if` | 20 | 18 | `h` (`is (yes) then` not parsed by the prototype), `m` (two-line condition) |
| `ACT-04-switch` | 9 | 7 | `e`, `j` (a single case) |
| `ACT-04-switch-in-if-gap` (19.3) | 9 | 0 | all; see 20.14 |
| `ACT-12-placement-notes` | 5 | 1 | notes are not in the prototype |

Of the 2 006 compared texts in the `ACT-03` rows above, 1 714 are within 0.01 of the oracle, 62 within 0.5, and 230 more than 0.5 off (all under 2).
Every deviation over 0.5 that was inspected (in `-vertical`, `-elseif-lane-grid`, `-nested-if-lanes`, `-nested-if-else-rows`) traces back to one-character texts. The oracle writes no `textLength` for them, so the prototype estimated
their widths. An implementation with real font metrics should not see these. In `ACT-04-switch` (`c`: three cases, one with an empty label) a residual of up to
1.9 is in the model itself (20.14). The label top `baseline - 9.68` replaced an earlier `- 10`, which was 0.32 off in `ACT-03-placement-ifelse/then-24`.

### 20.13 The 17 failing rule-based corpus files

Activity stands at 25 of 42 at T2. For each failing file: the rules it needs, and whether the model predicts it. "Predicted" means the prototype reproduced every text
within 2 px and the canvas within 2 %. Six files are predicted and two more were checked by hand. The other nine need constructs outside the model.

| # | file | needs | verdict |
|-|-|-|-|
| 1 | `HL7/cgm flow` | partitions, `split`, 10 notes, `scale 500 width` | not predicted (partitions, split, notes) |
| 2 | `davinci-epdx member-match-consent-decision-flow` | note left of `start`, `label`, a branch ending in `detach` after an action (beside), a switch in the else branch, missing `endif`, `#color:` prefix | not predicted, hand-checked: the closed then branch (action + `stop`) is exact at x 26. With the note on `start` dropped from the input, the oracle's hexagons are 10 right of the model, which is the note's extent. With `label` removed, the inner `if` is 35 lower in the oracle than in the model, so `label` costs one uncompressed 35 row. The detached action sits 222 right of its decision tip (20.14). |
| 3 | `davinci-epdx pdex/single-member-match-consent-decision-flow` | as 2 | not predicted, hand-checked as 2 (hexagon offset 13.8) |
| 4 | `fhir-patient-correction workflow-basic` | fork, repeat, while, switch, detach, `Padding` block | not predicted |
| 5 | `fhir-subscription-backport-ig workflow-overview` | swimlanes inside `split`, kill, hidden arrows, `Padding` | not predicted |
| 6 | `fhir-us-ndh Condition-flow-Patient` | nested `if`/`else`, one-closed branches, beside `stop` | **predicted** (30 of 30 texts exact; canvas H 742 against 738, within 2 %) |
| 7 | `ELGA UC_eMed_01_01_plancheck` | Arial 14 px, two-line hexagons, an empty then branch, a right note, title | not predicted (multi-line hexagon, 14 px metrics, notes) |
| 8 | `testMermaid flowchart-debugging` | `!theme plain`, nested `if` in an else, `end` | **predicted** (26 of 26; canvas 629 x 743 exact with the plain rule; one x cut of 30) |
| 9 | `interop-ig-portabilite sf-activity` | swimlanes | not predicted |
| 10 | `gravitate-health 3-way-focusing` | `elseif` chain with two `elseif` | **predicted** (12 of 12; canvas 923 x 243 exact) |
| 11 | `smart-trust dsa_breach` | title, `elseif ()` with an empty condition, `stop` | **predicted** (18 of 18; canvas 596 x 610 exact) |
| 12 | `kerndatensatzmodul-proms MII-PRO-Terminologie-Entscheidungsbaum` | `!theme plain`, 15 notes with Creole lists, two-line conditions and labels, font size 10, title, `scale` | not predicted |
| 13 | `nw-gmsa routing-mdm-t02` | title, nested `if`, a switch with a two-line case label in a then branch | **predicted** (19 of 19; canvas 704 x 625 exact) |
| 14 | `nw-gmsa routing-oru-r01` | as 13, three cases | **predicted** (19 of 19; one action 1.9 off, canvas 870 x 513 exact) |
| 15-17 | `tewhatuora fhir-sdhr` (three files) | fork, repeat, while, detach, `#Color:` prefix, title, `defaultFontSize 16`, `scale` | not predicted |

If the model is implemented as written, activity should reach **31 of 42** (reached by decision 1377; 22.9 has the round 2 verdicts). The 95 % target needs 40 of 42, so at least nine of the eleven remaining files would
also have to pass. Those need notes, fork/split, repeat/while, swimlanes, partitions, multi-line conditions and non-12 px metrics inside the model.

### 20.14 Not explained

Round 2 (section 22, decision 1380) resolves the notes, fork / split, repeat, partition frame, multi-line label, font size, canvas-after-closed-branches,
`#Color:` row and single-action canvas rows below; 22.8 gives the status of every row and 22.10 what stays open.

| construct | what is missing | files |
|-|-|-|
| notes in the model | only the extent and solidity rules are stated; the prototype differs on 4 of 5 `ACT-12-placement-notes` images; a tall note's row effect (11) is not combined with compression | 1, 2, 3, 7, 12, 4, 5 |
| fork / split | lane distances 28 (two small lanes) and 10 (three lanes, or a wide lane) do not follow from 20.4 or compression | 1, 4, 5, 15-17 |
| repeat / while | the 16a rules are observed (drawn) values; their nominal values under compression are not established | 4, 15-17 |
| swimlanes, partitions | not expressed in the model | 1, 5, 9 |
| multi-line conditions and labels; 10, 14 and 16 px fonts | hexagon height and baselines, label lead | 7, 12, 15-17 |
| a branch ending in `detach` after actions, drawn beside | horizontal offset (222 from the tip in `davinci`, kept open by the switch below) | 2, 3 |
| `label` | appears to take one nominal 35 row (one file) | 2, 3 |
| switch in a branch with short labels | `ACT-04-switch-in-if-gap`: lanes at `hh + 20` from the switch axis, not `hh + 15`; a vertically blocked switch (`stswitch` probe) has case tops at hexagon bottom + 47.91 and its diamond 110 below the lanes | - (19.3) |
| switch with one case | the case lane goes to the right (`ACT-04-switch/e`, `j`) | - |
| a wide action above a switch | 1.9 left of the switch axis | 14 (within tolerance) |
| switch label baseline | 1 lower for a one-line label when another label has two lines | 14 (within tolerance) |
| canvas height after closed branches | 4 more than the oracle | 6 (within 2 %) |
| elseif chain as a child | `EL`/`ER` padding `+10` assumed | - |
| straight-down branch that is closed | height `+ 20` assumed | - |
| `#Color:` prefix row | +15 before such an action (16d) | 15-17 |
| canvas of a single action | 1 px narrower than 20.10 (ACT-01/a 64 against 65) | - |

### 20.15 What this supersedes

- 4.2: `c2 - c1 = max(hw + 20, w1/2 + w2/2 + 20)` is 20.4 for two flat branches; the "20 apart" rows of section 2 are the compressed 35.
- 4.3, 18 (nested `if`, `if` without `else` offsets), 16a "Decisions" (5 + 15 below a one-closed decision is the nominal `+ 6` then 35, compressed to 20 in all; the 25.747
  offset of a detached branch with actions is **not** explained, 20.14), 16d (the lane distance formula and its exceptions, the "pass-one else axis", the `if-then-nNN` pull and clamp),
  19.1, 19.2 and 19.4 (the +15 row gap is a nominal 35 kept open by the other branch). All of these numbers are what the model produces on those probes.
- Not superseded: 19.3 (switch in a branch) and 19.5 (swimlanes in split).

## 21. Bullet actions (decision 1372)

Case `ACT-01-bullet-actions` (13 images, all rendered by the oracle).

- In an activity `@startuml` block a line whose first non-blank character is `*` is an **action**. Its text is the line with leading blanks and the **first** `*` removed, then leading
  blanks removed: `* a` is the action `a`, `*a` is the same, and an indented `  ** b` is the same as `** b`.
- The remaining text is Creole (creole-tables.md, lists): `** b` is an action holding a level 1 bullet item `b`, `*** c` a level 2 item `c`.
  In the box, a level 1 item draws `ellipse` r 2.5 `fill #000` centred at (box x + 15.5, box top + 16.633), with text at box x + 22. The box is `textW + 32` wide:
  `b` is 39.553, against 26.627 for `a`. A level 2 item draws `rect` 3.5 x 3.5 `fill #000` at (box x + 19, box top + 14.132), with text at box x + 26 and a box `textW + 36` wide.
  Height, baseline and rounding are those of any one-line action.
- Bullet actions are ordinary actions in the flow: 20 apart, centred on the lane, mixed freely with `:x;`, `start`, `stop` and `title`
  (`start-stop`, `after-action`, `before-action`, `title`). Canvas: `one-two` 75 x 124, `three-levels` 78 x 178, `two-only` 75 x 70.
- `# a` / `## b` are not actions: the oracle reports `Syntax Error?`, and so do we.
- Today we reject every bullet block with `Syntax Error?`. That is the COM-14 `mind-zero-width` / `mind-one-width` T0 failure of decision 1364. Those two
  probes add `scale 0 width` and `scale 1 width` to `one-two`; scale.md covers the scaling.

## 22. Placement model, round 2 (decision 1380)

Spec session of 2026-12-04 on the pinned oracle (1.2026.10). This section extends the model of section 20 to fork and split, repeat,
closed decisions in loops and lanes, notes, partitions, multi-line labels and font sizes other than 12 px, and fixes the canvas of a one-element diagram.
It keeps the four steps of 20.1: nominal layout, x compression (10), y compression (20), then translation and canvas. Every rule below gives the
**nominal** values and says which items are **solid**, that is, which items take part in the compression projections (20.9).
Where a statement of sections 6, 8, 10, 11 or 16a disagrees, this section wins.

New probe cases (each image's `official/` output is stored; all 139 images are reproduced by the scratch prototype, see 22.11):
`ACT-07-placement-fork` (71 images), `ACT-05-placement-repeat` (40), `ACT-15-placement-fonts` (13), `ACT-12-placement-notes-side` (7),
`ACT-09-placement-partition` (8).

### 22.0 Corrections C1 to C6 of decision 1377 are adopted

The implementation session of decision 1377 found six corrections to section 20 on stored output: C1 switch lanes packed with each element's own
half width, C2 the canvas reaching 15 beyond every vertical edge, C3 the line of an elseif chain without else, C4 the one-closed bend 5 below the lower end,
C5 the beside `+ 4` reserved once, C6 no gap before `detach` / `kill`. They are part of the model from now on. Where this section touches the same
point (22.2 for C5, 22.7 for C2) it agrees with them; 1377 holds the evidence.

### 22.1 Fonts and text metrics

The model needs the line height `LH(f)` and the ascent `asc(f)` of a font size `f`. Both are linear in `f`:

| font family (how it is selected) | LH(f) | asc(f) |
|-|-|-|
| default (sans-serif) | 1.17775 f | 0.96683 f |
| `skinparam defaultFontName "Arial"` | 1.14993 f | 0.93800 f |
| `!theme plain` (Verdana) | 1.21533 f | 1.00533 f |

At 12 px sans-serif this gives the 14.133 and 11.602 of section 0 (`10 + asc(12) = 21.602` is the first action baseline). A blank in a text run is
`3.797 f / 12` wide.

Each kind of text has its own size. A skinparam that is not set falls back as listed:

| role | size |
|-|-|
| action text `fa` | `activity { FontSize }` / `ActivityFontSize`, else `defaultFontSize`, else 12 |
| condition text `fc` (hexagons) | as `fa`, but the final fallback is 11 |
| branch, case and loop labels `fl` | `defaultFontSize`, else 11 (an activity font size does not change them) |
| note text `fn` | `note { FontSize }` / `NoteFontSize`, else `defaultFontSize`, else 13 |
| partition title | 14 |

With these the element rules of 20.2 become, for any size:

```
action    w = max line textW(fa) + 20;  h = n LH(fa) + 20;  line i baseline = top + 10 + asc(fa) + i LH(fa)
hexagon   h = max(24, n LH(fc));  w = max(max line textW(fc) + 24, 48)
          text block centred vertically: first baseline = top + (h - n LH(fc))/2 + asc(fc)
          one line: centred on the axis;  several lines: all lines start at axis - (widest line)/2 (left aligned in a centred block)
tip label (then label at the left tip, else label at the right tip, a beside branch's label, the `is (...)` label of a repeat)
          the label block ends at the hexagon's vertical centre: first baseline = top + h/2 - n LH(fl) + asc(fl)
down label (straight-down branch, `not (...)` of a repeat)
          first baseline = hexagon bottom + asc(fl), x = axis + 4
note      w = max line textW(fn) + 21;  h = n LH(fn) + 10;  text at x + 6, first baseline top + 5 + asc(fn)
```

The `ACT-03` rules of section 20 are these formulas at 12 / 11 / 13 px. `ACT-15-placement-fonts` checks them at 10, 12, 14 and 16 px default size,
Arial 14, the plain theme at 10 and 12, and an activity-only 14 (`af14`: actions and conditions grow, labels stay 11).

**Solid span of a tip label (new).** A tip label is solid in y from `first baseline - LH(fl) + 11.5` down to `last baseline + 0.136 fl`.
At 11 px and one line, that top is 8.2 below the hexagon top, so a one-line label never blocks anything the hexagon does not already block. A label of `n`
lines reaches `n LH(fl) - h/2 - 9.2` (at 11 px) above the hexagon. The next gap therefore compresses to 20 against the **label**, and the hexagon sits that much lower:

| image (`ACT-15-placement-fonts`) | label lines / size | drawn gap from the item above to the hexagon top |
|-|-|-|
| `c2`, `c3` (two and three line *conditions*, one-line label) | 1 / 11 | 20 |
| `l2` | 2 / 11 | 24.730 |
| `l3` | 3 / 11 | 37.685 |
| `m10`, `m12`, `m14`, `m16` (two-line condition and label) | 2 / 10, 11, 14, 16 | 22.164, 23.776, 27.942, 30.719 |

The old rule (`baseline - 9.68`) stays for down labels and for the x projection of every label (20.2).

### 22.2 Closed decisions: trailing space

A decision whose two branches are both closed (20.4, "both closed") is not flush with its lowest branch end. It carries **6** of trailing space:

Let `tb = 34 + h(T)` and `eb = 34 + h(E)` (branch tops at hexagon bottom + 10, 20.4). Then

```
h      = max(tb, eb) + 6
trail  = 6 + trail of the branch that gave the maximum (tb >= eb: T, else E)
```

`trail` is the part of `h` below the last drawn item. It accumulates through nested both-closed decisions (two levels: 12). It is used in three places:

- **Sequence.** The gap after a closed child is `10 - trail(child)` instead of 10 (so the next item is still 10 below the last drawn item).
- **Fork lanes** (22.3). A lane ends at `h - trail` for the bottom bar.
- **Enclosing decisions.** An enclosing `if` sees the full `h` (trail included). For example, a one-open `if` whose then branch ends in a both-closed `if` adds its own `+ 6`
  after the inner `+ 6` (`ACT-05-placement-repeat/v4`: the loop condition is 60 below the inner stop rings: 6 + 6 + the 48 loop gap).

The beside-closed rule of 20.5 is completed the same way. A beside `if` that is the last element of an enclosing branch has `h = bottom of down branch - t + max(4, t)` and
`trail = max(4, t)`, where `t` is the trail of its down branch. Nested beside decisions therefore do not add 4 twice. This removes the 4 px canvas excess of
`Condition-flow-Patient` (20.13 row 6: now 670 x 738, exact).

A sequence that ends with such a child has the child's trail. Open blocks have trail 0.

### 22.3 `fork` and `split`

Let `B_1 .. B_n` be the laid-out lanes (sequences). Each lane has **true extents** `TL`, `TR`, the drawn half-widths, not the padded `EL`/`ER`: an action contributes `w/2`
(no minimum 15), a circle its radius, a decision or loop its padded `EL`/`ER`, a note its far edge. An **empty** lane (`fork again` immediately followed by `fork again` or `end fork`)
has width 0.

```
x       = 14;  for each lane: axis_i = x + TL_i;  x = axis_i + TR_i + 28        (empty lane: axis_i = x; x = x + 28)
right   = x - 28 + 14                                    bar spans [0, right]; diagram axis = right / 2
bar     fork: rect 6 high at y 0 (top bar) and at y = bottomBar (bottom bar)
        split: no rect (height 0); a plain line from axis_1 to axis_n at each of the two bar positions
top     = barHeight + 20                                  lane tops
Hl      = max h(B_i)
lane i  placed at top + (Hl - h(B_i)) / 2                 shorter lanes are centred vertically
bottomBar = top + max_i((Hl - h(B_i))/2 + h(B_i) - trail(B_i)) + (20 if any lane is open or empty, else 10)
h       = bottomBar + barHeight;  always open;  EL = ER = TL = TR = right / 2
```

An empty lane draws a solid arrowhead 8 wide and 10 high, tip down, ending on the bottom bar at the lane's axis (x `axis_i - 4`, y `bottomBar - 10`).

**Solid set.** The bars are solid only at their two ends: a 2 px wide piece at each end of each bar is solid in both projections; the rest of the bar is not solid.
After compression the bar is redrawn from its left end piece to its right end piece. A `split` line is solid in y only and does not count for the canvas;
after compression it runs between the outer lane axes again (ACT-07/f: three lanes 10 apart, the line from 30.140 to 105.333). This is why lanes come out closer than their nominal 28. The x gap between
two lanes compresses to 10 unless something on the diagram's axis (a start or stop circle, an action above or below the fork) or in another row covers it.
Likewise, the 14 outer margins compress to 12 (bar end piece 2 + gap 10).

Worked example, `ACT-07-placement-fork/fa03` (`start`, `fork`, `:AAA;`, `fork again`, `:BBBBBBBBBBBB;`, `end fork`, `stop`):

- Nominal x: `AAA` is 44.838 wide and `BBBBBBBBBBBB` 102.828. So axis_1 = 14 + 22.419 = 36.419 and axis_2 = 36.419 + 22.419 + 28 + 51.414 = 138.252. The bar spans 0 to 203.666 and the axis is 101.833.
- x compression: bar end 2 to `AAA` 14 is a gap of 12, so 2 is cut. `AAA` (58.838) to `BBB` (86.838) is 28, so 18 is cut (the start circle at the axis, 91.833 to 111.833, lies inside `BBB`).
  `BBB` (189.666) to the right end piece (201.666) is 12, so 2 is cut. The bar becomes 181.666 wide (oracle `rect w=181.666`), `AAA` is at 28 and `BBB` at 82.838, the axis at 97.833.
- y: bar 35 below the start circle, compressed to 20 (bar at 55). Lanes at 61 + 20 = 81. Bottom bar at 81 + 34.133 + 20 = 135.133 (the lanes are open). Stop ring 20 below the bar.
  Canvas 217 x 203, as in the oracle.

`ACT-07-placement-fork` covers asymmetric lanes (`fa*`, `fb*`), three and four lanes, a wide action above or below the fork that keeps the 28 open (`b-*`, `x*`), empty lanes (`i*`),
decisions and closed lanes inside lanes (`fi*`, `c*`, `t1`, `t2`) and `split` (`s-*`, `u*`).

### 22.4 `repeat`

```
first     the action of `repeat :x;`, or a 24 x 24 diamond for a plain `repeat`, at top 0
body      at first.h + 48 when the body is not empty
cond      a hexagon (or a 24 x 24 diamond for an empty `repeat while`) at
            body bottom + 48 when the body is open, body bottom + 10 when it is closed, first.h + 48 when the body is empty
          the hexagon reserves 9 left of its left tip for the page margin, like a straight-down decision (20.5)
labels    `is (y)`: a tip label at the right tip (22.1);  `not (n)`: a down label (x = axis + 4, baseline hexagon bottom + asc(fl))
return    xb = max(right edge of first, hexagon half-width, ER(body)) + 12;  the return line at x = xb is not solid
          arrowhead into the first element: 10 x 8 at (right edge of first, first centre - 4), solid
          arrowhead on the return line: 8 x 10 at (xb - 4, midpoint between first centre and hexagon centre), solid in x;
            in y only its base (the point 10 below its top) is solid
h         = hexagon bottom;  open;  EL = max(EL(first), EL(body), hexagon half);  ER = xb + 12
canvas    the return line counts as x = xb + 15 (as the else line of 20.10)
```

The two 48 gaps compress to 20 when nothing else covers them. A blocked loop shows the 48 (`ACT-05-placement-repeat/v*`, next to a 40-line action).
Worked example `ACT-05-placement-repeat/r1` (`repeat :A;`, `:B;`, `repeat while (C?)`): `xb = max(14.140, 24, 15) + 12 = 36`, drawn at axis + 36 (85 against axis 49). `B` is 20 below `A` and the
hexagon is 20 below `B` (both 48, compressed). The canvas is 120 x 261 (85 + 15 + 20).

`ACT-05-placement-repeat` covers bodies with decisions (`r*`), loops in fork lanes and forks in loops (`n*`) and vertically blocked loops (`v*`).

### 22.5 Notes

This replaces the placement rules of section 11; the shapes stay as described there.

```
right note   x = element right + 20 (element = the action box or circle); left note: x = element left - 20 - w
             vertically centred on the element
element      a note taller than its action makes the block taller: block h = note h; the action is centred in it (top (note h - h)/2)
EL / ER      the side's extent grows to the note's far edge (padded and true extents alike)
side         `note:` / `note` without a side is a LEFT note (corrects section 11, which says right; ACT-12/k, ACT-12-placement-notes-side/nd)
floating     `floating note left|right` is placed exactly like an attached note (20 away) but has no pointer
```

**Solid set.** An attached note is solid in x over the note **and its 20 px pointer gap**, so that gap never compresses. A floating note is solid only over its box, so the
20 compresses to 10 when nothing else covers the gap. That is the "10 right" of section 11 (ACT-12/d). Next to a wider action above it, the floating note stays 20 from its own
action (`ACT-12-placement-notes-side/nfl`). In y every note is solid from its element's top to the note's bottom. The part of a note that rises above its element is not solid.

`ACT-12-placement-notes-side`: right, left, side-less, tall, floating, in a branch, wider than its action.

### 22.6 Partitions

```
title     14 px, at x = frame left + 3, baseline frame top + asc(14) + 1
tab       height LH(14) + 3 (the title band; drawn to frame left + textW + 10)
content   top at tab + 17, or tab + 10 when the partition is the first element of the diagram
frame     left = -max(TL(content) + 10, (textW + 20)/2),  right = max(TR(content) + 10, (textW + 20)/2)     centred on the axis
          bottom = content bottom + 12
gap       a partition is 10 below the previous element (whatever that element is); after it the usual 35 / 10
EL, ER    = TL, TR = the frame's distances from the axis;  open as its content (an empty partition is open)
```

**Solid set.** The frame's top and bottom lines are solid in y and its left and right lines are solid in x. The tab band is solid in y. In x, the title is solid
from the frame left to `frame left + textW + 5`. So, when the title sets the width and nothing else covers the frame's right part, the right side compresses by 5.
The drawn frame is then `textW + 15` wide and 5 off-centre (`ACT-09-placement-partition/q1`, `q2`, `q3`). Under a wider action it stays centred at `textW + 20` (`q4`).
Canvas: the frame's right line and bottom line count as right and bottom extents.

### 22.7 Canvas of a one-element diagram

This is C2 of decision 1377 (the canvas reaches 15 beyond every vertical edge, not beyond every action centre). A diagram whose only element is one action
has no edge, and its canvas uses the box alone: `W = floor(box right + 20)` (ACT-01/a 64, d 102, e 77, n 59). With two or more elements an edge runs through
every action's centre (ACT-01/b 65). The repeat return line of 22.4 and the else line of 20.5 are vertical edges, which is where their `+ 15` comes from.

### 22.8 What 20.14 asked, and the answers

| 20.14 item | status |
|-|-|
| notes in the model | **resolved**, 22.5 (`ACT-12-placement-notes` 5 of 5, `ACT-12-notes` 15 of 17; `l`, `m` are two notes on one element, section 11) |
| fork / split | **resolved**, 22.3: the 28 and the observed 10 are the same nominal 28, compressed where the gap is free |
| repeat | **resolved**, 22.4 (nominal 48) |
| while | open: not probed in this round |
| partitions | **resolved** for frames, titles and notes inside (22.6); a `split` inside a partition (corpus `cgm`) is not reproduced |
| swimlanes | open: not modelled; the current implementation already passes the four `ch-vacd` files, keep its rules |
| multi-line conditions and labels; 10, 14, 16 px | **resolved**, 22.1 |
| a branch ending in `detach` after actions, drawn beside | open (`davinci`, 2 files). **Resolved, 23.3** |
| `label` | open; `goto` that ends a flow is section 13. **Resolved, 23.4** |
| switch in a branch with short labels; switch with one case | open (unchanged) |
| canvas height after closed branches | **resolved**, 22.2 (nested beside decisions) |
| elseif chain as a child; straight-down closed branch | unchanged (assumed values; no corpus file depends on them). Straight-down closed branch **corrected, 23.8** |
| `#Color:` prefix row (+15) | **not a rule**: the three `fhir-sdhr` files are reproduced without it; the extra space is the nominal 35 held open by the other lane |
| canvas of a single action | **resolved**, 22.7 |

### 22.9 The 17 formerly failing corpus files

"Predicted" means the prototype reproduced every text position within 2 px and the canvas within 2 % after the comparator's scaling (the T2 rule). Page furniture
(title, warning banner) is taken from the oracle, as in 20.12.

| # | file | needs | verdict |
|-|-|-|-|
| 1 | `HL7/cgm flow` | partitions with notes, `split` in a partition, `scale 500 width` | **not predicted**: 24 of 34 texts off and the height is 21 too large before scaling; the first partition and its note are exact, the error starts at the second partition's note |
| 2 | `davinci-epdx member-match-consent-decision-flow` | note on `start`, `label`, a branch ending in `detach` after an action (beside), a switch in a branch, missing `endif` | **not predicted** (25 of 25 off) |
| 3 | `davinci-epdx pdex/single-member-match-...` | as 2 | **not predicted** (22 of 22 off) |
| 4 | `fhir-patient-correction workflow-basic` | 5-lane fork, repeat, `<<task>>`, centred text, `skinparam Padding 2`, Creole, arrow labels | **not predicted** (50 of 50 off) |
| 5 | `fhir-subscription-backport-ig workflow-overview` | swimlanes inside `split`, `kill`, hidden arrows, `Padding 2` | **not predicted**. Observation: with `skinparam Padding 2` an action is `textW + 24` wide and `LH + 24` high (38.133) |
| 6 | `fhir-us-ndh Condition-flow-Patient` | nested decisions, beside `stop` | **predicted** (30 of 30; canvas 670 x 738 exact) |
| 7 | `ELGA UC_eMed_01_01_plancheck` | Arial 14, two-line conditions, empty then branch, right note, title | **predicted** (26 of 26; canvas 788 x 614 against 613) |
| 8 | `testMermaid flowchart-debugging` | plain theme, nested `if`, `end` | **predicted** (26 of 26; canvas exact) |
| 9 | `interop-ig-portabilite sf-activity` | swimlanes with two-line headers | **not predicted** (swimlanes) |
| 10 | `gravitate-health 3-way-focusing` | elseif chain | **predicted** (12 of 12) |
| 11 | `smart-trust dsa_breach` | elseif with an empty condition | **predicted** (18 of 18) |
| 12 | `kerndatensatzmodul-proms MII-PRO-Terminologie-Entscheidungsbaum` | plain theme 10 px, 15 notes with Creole lists and emoji, a long elseif chain, two-line labels | **not predicted**: the height is now exact (569); the width is 4690 against 3511 (the notes beside the chain columns) |
| 13 | `nw-gmsa routing-mdm-t02` | nested `if`, switch with two-line labels | **predicted** (19 of 19) |
| 14 | `nw-gmsa routing-oru-r01` | as 13 | **predicted** (19 of 19) |
| 15 | `tewhatuora fhir-sdhr patient-historic-load-activity-diagram` | fork, repeat, nested both-closed decisions, 16 px, title | **predicted** (31 of 31; canvas 1602 x 784 exact) |
| 16 | `tewhatuora fhir-sdhr practice-hostoric-load-activity-diagram` | fork, repeat with a closed decision inside, 16 px | **predicted** (27 of 27; canvas 1379 x 931 against 932) |
| 17 | `tewhatuora fhir-sdhr push-onboarding-flow` | fork with an empty lane, repeat, 16 px | **predicted** (17 of 17; canvas 901 x 804 exact) |

**10 of the 17 are predicted.** Six of them (rows 6, 8, 10, 11, 13, 14) already pass since decision 1377, which brought activity to 31 of 42.
The four that 22 adds are `UC_eMed` (22.1 metrics, multi-line hexagons, notes) and the three `fhir-sdhr` files (22.2 to 22.4, 16 px, notes, the deprecation banner as page furniture).
The 25 files that passed before 1377 stay as they are. The prototype itself reproduces 12 of them (the five `HCPD` files, `simpleBoxDiagram`, `SymptomDiagnosis`,
`publication`, `CancerJourney`, `scenarios`, `overview-careplan`, `LTW-usecase-2`). The other 13 use constructs it does not model (swimlanes, while, goto, arrow labels, stereotype
shapes). The implementation must keep its current behaviour for those constructs; the corpus ratchet guards them. If 22 is implemented without
regressions, activity reaches **35 of 42** at T2 (83 %), from 31 today. The 95 % target (40 of 42) is not reachable with what is pinned here. It needs at least five of the seven files above, and each of
those needs a construct this round could not pin.

### 22.10 Still not explained

| construct | what is missing | files |
|-|-|-|
| swimlanes in the model | lane widths, header heights (two-line headers), lanes inside `split`; the existing implementation passes the `ch-vacd` files with its own rules. **Resolved, 23.7** (header band, lanes in `split`) | 5, 9 |
| `skinparam Padding` | only the action box (22.9 row 5) observed; its effect on gaps is not. **Resolved, 23.5** | 4, 5 |
| `while` | not probed in this round | (`overview-visit` passes today) |
| `label` / `goto` mid-flow | `label` seems to cost one nominal 35 row (one file). **Resolved for `label`, 23.4** | 2, 3 |
| a branch ending in `detach` after actions, drawn beside | horizontal offset. **Resolved, 23.3** | 2, 3 |
| a note on `start` | the hexagons below are 10 right of the model; not isolated. **Resolved, 23.2** (tall notes) | 2, 3 |
| notes beside an elseif chain; Creole lists and emoji in notes | the chain's columns are far too wide in the model. **Resolved, 23.2** | 12 |
| `split` inside a partition with notes | heights 21 too large. **Resolved, 23.1 and 23.9** (the 21 was the `scale`) | 1 |
| a note taller than its action as the first or last element of a frame | 16a observes the frame; the prototype does not combine it with 22.5 / 22.6 (the three `CancerJourneyData` files pass today on the structured layout) | - |
| three nested closed decisions whose innermost is a beside decision | the shorter fork lane's centring is 10.24 off; the bars and canvas are right (scratch probe `t3`, not stored) | - |
| arrow labels on edges inside the model | section 12 gives the drawn length; the nominal value is not established. **Resolved, 23.6** (free gaps) | 4 |
| `end merge`, `end fork {and}`, a fork nested in a fork lane, `backward`, `break` | not fitted (ACT-07/c, g, h, n; ACT-05/d, k, m) | 4 (nested lanes) |

### 22.11 Verification

The scratch prototype of 20.12 was extended with 22.1 to 22.7 (still reading text widths from the stored SVG). Results with the T2 rule (every text within 2 px after canvas scaling, canvas within 2 %):

| cases | images | predicted |
|-|-|-|
| new: `ACT-07-placement-fork`, `ACT-05-placement-repeat`, `ACT-15-placement-fonts`, `ACT-12-placement-notes-side`, `ACT-09-placement-partition` | 139 | 139 |
| section 20 cases: `ACT-03-placement-*` (five cases), `ACT-03-elseif-lane-grid`, `ACT-03-nested-if-lanes`, `ACT-03-nested-if-else-rows`, `ACT-12-placement-notes` | 178 | 178 |
| `ACT-03-elseif-lane-distance`, `ACT-03-elseif-three-else` | 38 | 36 (`chain-f`, `e-none`: one-letter label widths the prototype estimates) |
| `ACT-03-if` | 21 | 18 (`h`, `o`; `q` not parsed) |
| `ACT-12-notes` | 17 | 15 (`l`, `m`: two notes on one element) |
| `ACT-05-repeat` | 13 | 9 (`d`, `m` `backward`, `k` `break`; `g` a `repeat` closed by a bare `repeat`, not parsed) |
| `ACT-07-fork-split` | 16 | 12 (`c` `end merge`, `g` / `h` `end fork {and}` / `{or}`, `n` a fork inside a fork lane) |
| `ACT-11-detach-kill` | 9 | 7 (`c`, `d`: a branch that starts with `detach`, drawn beside) |
| corpus, the 42 rule-based activity files | 42 | 22 (22.9) |

The prototype does not model swimlanes, while, goto, arrow labels or stereotype shapes. Its numbers on `ACT-06`, `ACT-08`, `ACT-10`, `ACT-13`, `ACT-14`, `ACT-16` mean nothing and are not
listed.

## 23. Placement model, round 3 (decision 1382)

Spec session of 2026-12-04 on the pinned oracle (1.2026.10). This section pins the rules the seven activity corpus files still unexplained after section 22
need (22.9 rows 1 to 5, 9 and 12), and checks two assumptions of decision 1377. It keeps the four steps of 20.1: nominal layout, x compression (10),
y compression (20), translation and canvas. As in section 22, every rule gives the **nominal** values and says which items are **solid**. Where a statement
of sections 9, 11, 12, 20 or 22 disagrees, this section wins.

New probe cases (each image's `official/` output is stored; `ours/` holds today's rendering from the committed renderer, da65a113):

| case | images | rules |
|-|-|-|
| `ACT-09-placement-partition-frame` | 7 | 23.1 |
| `ACT-12-placement-notes-tall` | 7 | 23.2 |
| `ACT-11-placement-detach-beside` | 9 | 23.3 |
| `ACT-14-placement-label` | 2 | 23.4 |
| `ACT-15-placement-padding` | 5 | 23.5 |
| `ACT-10-placement-edge-labels` | 6 | 23.6 |
| `ACT-08-placement-lanes` | 5 | 23.7 |
| `ACT-03-placement-closed-down` | 3 | 23.8 |

In the formulas below, `tw` is the drawn width of a text (its `textLength`), `hh` the half width of a hexagon, `TL` / `TR` the true extents of a block (22.3),
`EL` / `ER` its padded extents (20.2), `LH`, `asc` the metrics of 22.1 and `desc(f) = LH(f) - asc(f)` (0.21092 f for sans-serif).

### 23.1 Partition frames (corrects 22.6)

22.6 centres the frame on the axis and makes the title solid to `textW + 5`. Both are approximations that only hold when the content is symmetric. The exact rule:

```
frame     w = max(TL + TR + 20, tw + 20)                    (TL, TR: the content's true extents; tw: the title, 14 px)
          centred on (TR - TL) / 2, the middle of the content's extent (not on the axis)
title     x = frame left + 3; baseline as 22.6. It moves with the frame left under compression
tab       drawn to frame left + tw + 10 (unchanged), even when that is beyond a compressed frame's right line;
          the tab's right end counts for the canvas
```

**Solid set (replaces the 22.6 paragraph).**

- The frame's left line is solid in x over `[left, left + 2]`, its right line over `[right - 2, right]`. Top, bottom and tab band stay solid in y as in 22.6.
- **Title mode**, when `tw + 5 > TL + TR`: the title is solid in x over `[left, left + tw + 3]`.
- **Content mode**, otherwise: only a 1 px piece `[left + tw + 3, left + tw + 4]` is solid. It keeps the frame's left part from compressing past the title.
- The switch lies between `tw + 4.98` and `tw + 5.24` (`threshold-below`, `threshold-above`; the scratch g series narrowed it to that interval).

Consequences:

- Content-driven: an `if` inside compresses to **12** from the frame line (the 2 px band + 10), unless the 1 px title piece sits in that gap. An action's own nominal 10 stays 10.
- Title-driven: the frame is drawn `tw + 15` wide. The 20 compresses by 5 against the right band, which is 22.6's "5 off-centre".

Worked examples (`ACT-09-placement-partition-frame`):

- `title-wide`: `tw` 299.414. The frame is 314.414 wide (`tw + 15`). The two branches are centred under the content middle, not under the title.
- `tab-overhang`: `tw` 119.766 in content mode. The frame compresses to 127.870 but the tab still ends at `16 + 119.766 + 10 = 145.766`. Canvas `floor(145.766 + 20) = 166`.
- `threshold-below` (`AAf`, title mode): frame 134.766 = `tw + 15`. `threshold-above` (`AAn`, content 3 px wider, content mode): frame 127.766, the left branch box 12 from the frame.
- `content-mode` (`T`) against `title-mode` (a 202.576 title): the same content. In content mode the left box sits 20 from the frame; the 1 px title piece blocks the compression.

### 23.2 Notes: trailing blanks, list items, indentation, tall notes (extends 22.5)

```
width     every line's width includes its trailing blanks (a blank is 3.797 fn / 12, or 0.3516 fn in the plain theme);
          the note body is still max line width + 21
list      a line "* text" is drawn with a bullet and its text indented by 12; "** text" by 16 (filled square bullet);
          the indent counts for the width
indent    any other line keeps its leading blanks as an x offset (n blanks x blank width), and they count for the width
emoji     a one-character emoji run has the width of its glyph advance (reproduced in MII from the stored SVG)
```

`trailing-blanks`: "Short line" plus 8 blanks at 13 px gives a body of `60.176 + 8 x 4.113 + 21 = 114.082`. `list-items`: "first choice" starts at note left + 6 + 12,
"nested choice" at + 6 + 16. `indented-lines`: the continuation line keeps its three leading blanks.

**Tall notes (corrects the last sentence of 22.5).** The part of an attached note that rises above its element is solid in y **except its top 10 px**. The note
is solid in y from `min(element top, note top + 10)` to its bottom. Let `e = (note h - element h) / 2` be how far it rises. After the 20 compression:

```
element top  = previous element bottom + max(20, e + 10)
note top     = previous element bottom + 10          when e >= 10
```

`tall-right`, `tall-left` (three-line note on `B`) and `taller-*` (six lines) follow this exactly. A note on `start` is the same rule with the circle as the element. It is what
moved the `davinci` hexagons (22.10).

### 23.3 A branch of one action and `detach` drawn beside the decision (resolves 20.5's open offset)

**When.** One branch is exactly one action followed by `detach` or `kill`, and the other branch is open (or missing). In that case the one-action branch is drawn beside
the decision and the other goes straight down.

- Two actions before `detach` (`two-actions-not-beside`) is a normal two-branch `if` (20.4). So is an action followed by `stop` (`stop-not-beside`).
- If both branches end in `detach`, neither is beside (`ACT-11-detach-kill/f`).

```
down branch   as 20.5 straight down: top = H + 24 (no label) or 24.478 (label) + P;  its label at x = 4 + P, baseline H + asc(fl) + P
side label    at the tip (x = hh + P), baseline as a tip label (22.1)
box           left = hh + max(lw + 2P + w/2, w)      (lw: side label width; w: box width; P: 23.5)
              vertically centred on the hexagon
arrowhead     10 long ending at the box left (solid)
join          none: no diamond, no else line (the branch ends at the box)
h             = down bottom + (top - H) when the down branch is open, else down bottom
EL            = max(hh, EL(down) + 10)
ER            = (box left - hh) + w + max(hh + 12, ER(down) + 22)        (+1 to the first term when hh = 24, the minimum hexagon)
TL, TR        = EL, ER
```

**Solid set.** The box is solid in x over its width. In y it is solid only from the hexagon top down, so its upper part, which sticks out above the hexagon, blocks nothing. The arrowhead is solid.
Unblocked, the gap from the side label's end (or the tip) to the arrowhead compresses to 10.

Worked examples (`ACT-11-placement-detach-beside`):

- `else-short`: hexagon 73.817 (hh 36.909), label "nothing" 41.390, box 89.023. The arrowhead starts at the label end + 10 = 150.207; box left 160.207.
- `blocked`: a wide action below holds the gap open. Box left = tip + `max(41.390 + 44.512, 89.023)` = tip + 89.023, so 562.557.
- `fork-lane-down-wide`, `fork-lane-hexagon-wide`: inside a fork lane the `ER` decides the lane width. With a narrow down branch the lane ends at box right + 13 (hh 24) or + 12 (any wider hexagon). With a down action wider than the hexagon it ends at `box right - hh + ER(down) + 22`.
  These two images pinned the 20.51 px axis offset of `workflow-basic`.

### 23.4 `label`, and a missing `endif`

```
label        an element of width 0 and height 0, open; it takes part in the sequence like any element
             (35 before the next element, compressing as usual)
```

As the first element of a branch it holds a nominal 35 row, so the branch content lands lower than the other branch's (`label-first-in-branch`, the lower `B`).
A label draws nothing and the edges run through it, so an arrow statement before it (`-[#red]->`, `-> text;`) styles and labels the edge into the next
drawable element, however many labels stand between (decision 1390).
`goto` is unchanged (section 13).

**Missing `endif`.** An `if` still open at `@enduml` is closed there. The open branch's line runs down to that branch's bottom + 48 and turns to the axis. No diamond is drawn and nothing follows it.
The canvas is one more than usual: `H = floor(join y + 20) + 1` (`missing-endif`: join 171.133, H 192). Both `davinci` files end this way.

### 23.5 `skinparam Padding` and `DefaultTextAlignment center`

`skinparam Padding P` (0 by default) adds space inside every text-carrying element and shifts some offsets. The full list, all observed at P = 2:

```
action        w = tw + 20 + 2P,  h = n LH + 20 + 2P,  text at x + 10 + P, baselines + P
hexagon       w = max(tw + 24 + 2P, 48)      h = max(24, n LH(fc) + 2P)
tip labels    at -(hh + P) / hh + P, baseline - P
down branch   top + P (20.5 and 23.3); down label x = 4 + P, baseline + P
two-branch if the join diamond 2P lower: dy = max(tb, eb) + 6 + 2P (20.4)
beside box    label term lw + 2P (23.3)
lane header   band height + 2P, title baseline + P; band top 16 (23.7)
```

`DefaultTextAlignment center` centres each line of an action in its box (`x = box left + 10 + P + (widest - tw)/2`) and each line of a multi-line hexagon on the axis.
The default left-aligned block of 22.1 then does not apply.

`ACT-15-placement-padding`: `actions`, `decision-labels`, `down-label`, `center-aligned`, `center-padding` (two-line hexagon 29.910 = `2 x 12.955 + 4`).

### 23.6 Arrow labels (`-> text;`)

Section 12 gives the drawn edge. In the model a labelled edge is a taller gap. `f` is the label size `fl` (11, or `defaultFontSize`) and `n` its line count.

**In the flow** (both elements in the same lane, or no lanes):

```
gap        = n LH(f) + desc(f) + 26            (drawn gap in a free column, in place of the compressed 20)
baseline   first line at source bottom + LH(f) + 8.5, then + LH(f) per line
x          source axis + 4
```

Both forms were measured with nothing beside the edge; how they combine with blocking is not probed.

`no-lanes`: `12.955 + 2.320 + 26 = 41.275`, baseline 89.133 + 21.455 = 110.588. `in-flow-12-two`: 56.797. A diagram with a single swimlane is drawn without lanes (`in-lane` is
identical to `no-lanes`).

**Between lanes** (the target is in another lane):

```
gap        = 30.25 - desc(f) + 0.75 n LH(f)
baseline   first line at source bottom + 8.75 + asc(f) - 0.25 n LH(f), then + LH(f) per line
x          source axis + 4                     (not the target axis; the elbow's height does not matter for T2)
```

`inter-lane-12`: 38.318, baseline 126.115. `inter-lane-12-three`: 59.517. `inter-lane-16-two`: 55.140, baselines 134.359 and 153.203.

### 23.7 Swimlanes: header band, lanes opened inside `split`, banner

These rules sit on top of section 9 and the current implementation, which already passes the four `ch-vacd` files.

```
band top     13.5 + desc(fsw)    (fsw: the lane title size, 18 by default, defaultFontSize when set; 16.031 at 12, 16.453 at 14, 17.297 at 18)
             16 when Padding is set (observed at 2, no banner); banner bottom + 8 below a notice banner
band height  n LH(fsw) + 2P      (n: lines of the tallest title, `\n` separated)
title        first baseline band top + asc(fsw) + P, then + LH(fsw); x as section 9
first element  start circle at band bottom + 15
```

`header-three-lines`: band 42.398 = `3 x 14.133`, baselines 27.633, 41.766, 55.898.

**Lanes opened inside `split` branches** (each branch opens its own lane with `|Name|` and ends in `kill`; corpus `workflow-overview`):

```
split line   y = band bottom + 5, drawn from the first lane's axis to the first lane's content right + 10 (a phantom axis)
branch top   split line + 15, or + 5 when the branch starts with a hidden arrow
first lane   width 6 + content + 15; its title does not widen it
other lanes  width 6 + content + 4, content centred in [left + 6, right - 4]; a title wider than that sets the width (+1 observed)
branches     vertically centred against the tallest one (as fork lanes, 22.3)
bottom       lane lines end at the last element's bottom + 20
```

`split-three`: lanes 113.721 (`6 + 92.721 + 15`), 54.703, 140.496. `split-padding`: band 25.199 at top 16, title baseline 35.402. `banner`: band top 95.844 = banner bottom 87.844 + 8.

**Notice banner.** The deprecation notice (20.12 page furniture) keeps a line's leading blanks as an x offset: two blanks of 10 px monospace are 12.041
(`banner`: "Padding 50" at 32.041). The banner's rectangle right + 18 can set the canvas width (`banner` 414).

### 23.8 A straight-down branch that ends closed (corrects decision 1377's assumption)

1377 assumed this case by analogy with 20.5 and gave it a join diamond with the else line returning 20 below. Observed:

```
no join diamond                                            (1377: confirmed)
free     closer top = last element bottom + 28.434 (27.434 for `end`);  else line joins 22 below the closer bottom;  next element 20 below that
blocked  35, 30.478 and 35 for the same three gaps
else line  x = max(hh + 12, ...) as 20.5
```

`then-stop` and `then-stop-empty-else`: A bottom 137.611, stop top 166.044, return line 210.044, `Z` 230.044. `blocked`: 35 / 30.478 / 35.
These constants are measured, not derived; the free values are not a plain compression of the blocked ones. No corpus file depends on them.

### 23.9 The seven files

"Predicted" has the meaning of 22.9 (the T2 rule on the scratch prototype, text widths from the stored SVG). "Hand-verified" means the y and x chain of every text was computed from
23.6 and 23.7 by hand against the stored output, because the prototype does not model lanes or arrow labels.

| # | file | rules | verdict |
|-|-|-|-|
| 1 | `HL7/cgm flow` | 23.1, 23.2 (trailing blanks) | **predicted**: 34 of 34 texts, canvas exact. The 21 px error of 22.9 was an artefact of `scale 500 width`; unscaled, the heights match |
| 2 | `davinci-epdx member-match-consent-decision-flow` | 23.2 (tall note on `start`, indentation), 23.3, 23.4 | **predicted**: 25 of 25, canvas 728 against 729 |
| 3 | `davinci-epdx pdex/single-member-match-...` | as 2 | **predicted**: 22 of 22 |
| 4 | `fhir-patient-correction workflow-basic` | 23.3 in a fork lane, 23.5 | **predicted**: 55 of 55, canvas 1100 x 655 against 654 |
| 5 | `fhir-subscription-backport-ig workflow-overview` | 23.5, 23.7 | **hand-verified**: every text position; canvas 414 from the banner |
| 9 | `interop-ig-portabilite sf-activity` | 23.6 (between lanes), 23.7 (header band), 22.1 tip labels | **hand-verified**: the y chain of all 15 texts; canvas 973 against the formula's 974. The current build already gets x right. It needs three y fixes: the band top, the inter-lane label gap and label x, and branch tops at hexagon bottom + 10 (it uses + 20) |
| 12 | `kerndatensatzmodul-proms MII-PRO-Terminologie-Entscheidungsbaum` | 23.2 (list items, emoji, plain-theme blank) | **predicted**: 111 of 111, canvas 3510 x 569 against 3511 x 569. The current build already places the notes; it fails on two-line tip labels (22.1) |

**All seven are covered.** The prototype predicts five and the other two are hand-verified. With section 22 (35 of 42 projected) this gives a projected **42 of 42** activity files at T2,
and 40 of 42 (95 %) even if two of the seven slip. The prototype count over the 42 files rises from 22 (22.11) to **32**. The ten others use swimlanes, while, goto or stereotype shapes,
which it does not model and the implementation already handles (two of the seven, `sf-activity` and `workflow-overview`, are among them).

### 23.10 Still not explained

| construct | what is missing | files |
|-|-|-|
| `ER` of a beside box: the `+1` at the minimum hexagon (hh 24) | measured, not derived | - |
| canvas width of lanes opened in `split` | `split-three` ends 28.08 beyond the last lane, `split-padding` 30.576; the header band is 1.848 / 3.847 wider than the lanes | - (`workflow-overview` takes its width from the banner) |
| straight-down closed branch | the constants of 23.8 are measured, not derived | - |
| an empty `repeat while` | draws no diamond; reproduced in `workflow-basic` without a rule of its own. **Implemented as observed, decision 1385** (only before a hidden arrow into `detach`) | 4 |
| arrow labels on an empty else branch and after `endif` (only one label drawn) | observed once in `workflow-basic` (baseline 16.456 below the branch end); not isolated. **Implemented as observed, decision 1385** (the beside block is the box height from the hexagon top; the label 23.6 below that) | 4 |
| `switch` in a branch with short labels (`ACT-04-switch-in-if-gap`), switch with one case | not probed in this round (stall rule) | - |
| `while`, `end merge`, `end fork {and}`, nested forks, `backward`, `break` | unchanged from 22.10 | - |

### 23.11 Verification

The scratch prototype of 22.11 was extended with 23.1 to 23.5 (lanes, arrow labels and 23.8 are not in it). Results with the T2 rule:

| cases | images | predicted |
|-|-|-|
| new: `ACT-09-placement-partition-frame`, `ACT-12-placement-notes-tall`, `ACT-11-placement-detach-beside`, `ACT-15-placement-padding` | 28 | 28 |
| new: `ACT-14-placement-label` | 2 | 1 (`missing-endif`: texts exact unscaled, the prototype's canvas lacks 23.4's join; 185 against 192) |
| new: `ACT-10-placement-edge-labels`, `ACT-08-placement-lanes`, `ACT-03-placement-closed-down` | 14 | not modelled; every image checked by hand against 23.6 to 23.8 |
| every older activity case | - | unchanged or better: `ACT-11-detach-kill` 9 of 9 (was 7; `c`, `d` are 23.3), `ACT-03-if` 19 of 20 (was 18) |
| corpus, the 42 rule-based activity files | 42 | 32 (was 22) |

The prototype's comparison aligns on the first text before scaling. That can hide a constant offset at the top of a diagram, so the implementation gate is the stored
official output of the cases above, not the prototype.
