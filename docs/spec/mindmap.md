# Mindmap and WBS diagrams: observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-2.1. This describes
what the output looks like and what input the oracle accepts, not how it is produced. Clean-room: every
statement comes from probes we wrote (`testdata/features/mindmap/`, `testdata/features/wbs/`), from the corpus
(107 `@startmindmap` files, 1 `@startwbs` file) and from the public language documentation used only as a list
of feature names.

Related: [defaults.md](defaults.md) (palette, fonts, text widths), [oracle-svg-structure.md](oracle-svg-structure.md),
[style-blocks.md](style-blocks.md) (the `<style>` block language, shared with activity and JSON),
[sequence.md](sequence.md) (same method and conventions).

## 0. Conventions

- Lengths are SVG user units as in the oracle output. `w` is a measured text width (the `textLength` of the
  text run; it is omitted by the oracle for one-character runs, defaults.md section 2). `L` is the line height:
  14 px text 16.488, 12 px text 14.133, 11 px 12.96, 16 px 18.844, 18 px 21.2, 20 px 23.555.
- A probe is cited as `MM-nn/image`: folder `testdata/features/mindmap/MM-nn-<slug>/`, source `case.puml`
  (one `@startmindmap <image>` block per variant), output `official/<image>.svg`. WBS probes are `WBS-01/image`
  under `testdata/features/wbs/`. A block the oracle rejects has no SVG; `official/oracle.json` lists the
  error. Those blocks are deliberate cases: our parser must fail on them too. Index in section 12.
- "Exact" means every probe checked agrees to within 0.001.
- Drawing order in the SVG: `rect`s and their `text`s node by node in tree order (a node, then its children,
  depth first, right side before left side), each connector `path` straight after its child node; no `defs`
  unless a filter is used. See oracle-svg-structure.md for attribute spelling.

## 1. Source recognition and errors

### 1.1 Syntax accepted

| Form | Meaning | Probe |
|---|---|---|
| `* text`, `** text`, `*** text` | node whose depth is the number of `*`; root is depth 1 | MM-01/a-f |
| `*text` (no space) | the same node | MM-01/m |
| leading spaces or tabs before `*` / `**` | ignored for `**` and deeper; with a single `*` they carry the nesting (section 1.3) | MM-01/n, MM-03 |
| `+`, `-` as the bullet character | same tree, but `+` puts the branch on the right of the root and `-` on the left (section 3) | MM-02 |
| `**_ text` | boxless node (text only, section 5) | MM-05 |
| `**[#colour] text` | node fill colour (section 6) | MM-06 |
| `**: line one` ... `last line;` | multi line node (section 7) | MM-07 |
| `text <<name>>` at the end of a node | stereotype, used by `<style>` classes (section 9) | MM-09/b |
| `left side`, `right side` on their own line | switch the side of the following nodes of the root | MM-04/a, b, g |
| `left to right direction`, `right to left direction`, `top to bottom direction`, `bottom to top direction` | layout direction (section 4) | MM-04/c-h |
| `title`, `header`, `footer`, `caption`, `legend ... end legend`, `scale`, `skinparam`, `<style>` | page level (section 10) | MM-10 |

- Keywords are the same as for the other families: comment lines `'...` and `/' ... '/` are ignored (corpus); the
  corpus never uses anything else between nodes.
- Node text is Creole (bold, italic, links, colours, sizes; section 8). A `\n` in the text is a line break
  (MM-07/g). `&amp;`, `&lt;` are written escaped in the SVG (MM-08/h).
- Leading and trailing spaces of the text are removed. Exception: the **first line of a multi line node
  keeps its leading space** (the space after the `:`) and so does the text before a trailing `<<stereotype>>`
  (the node text is `A ` with a trailing space, which widens the box by one space width, MM-09/b, MM-09/w).
- An empty text (`**` alone, MM-01/k; `**_` alone, MM-05/i) draws a node whose text is one no-break space
  (` `, width 4.429 at 14 px), so the box is 24.429 wide and 36.488 high.
- A line `* ` with nothing after it is an empty-text node, not an error (MM-01/l).

### 1.2 Several roots

Each line with a single bullet (`*`, or `+`, or `-`) at depth 1 starts a new tree. The trees are drawn one under
the other in one column at x = 10, in source order, separated like siblings (section 2.3). No connector joins
them (MM-01/i, l; MM-02/g, h: `* R` then `+ A` then `- B` are three roots).
For WBS a second root is an error (section 11.2).

A first line deeper than `*` (`** Not a root`) is accepted: that node is the root and the next `**` line is its
child (MM-01/h).

### 1.3 Indentation and level skipping

- A tree written with indented single stars (`  * Sub1`, `    * Sub1a`) is nested by indentation (MM-03/a, k, m,
  n). The indentation unit is whatever the first indented line uses (2, 4 or 1 spaces, or one tab); every
  indented line must then be a multiple of it and at most one level deeper than the line before. Evidence:
  indents 0, 2, 4 and 0, 4, 8 and 0, 1, 2 and tabs are accepted (MM-03/a-d, k, m, n); 0, 4, 6 is `Bad indentation`
  (MM-03/l); 0, 2, 6 is `error42L` (MM-03/h); 0, 2, 1 is `Bad indentation` (MM-03/i); `  * A` followed by
  `** B` is `Bad indentation` (MM-03/p).
- `**` and deeper bullets ignore indentation and use their star count (MM-03/e, o, q: `  ** A1` is a sibling of `** A`).
- Indented `+` and `-` bullets are a plain `Syntax Error?` (MM-03/f, g). A text line with no bullet is `Syntax Error?`
  (MM-03/j).
- Skipping levels: `* R` then `*** S` then `*** T` is accepted and draws S and T as children of R (MM-01/w). Any other
  skip is an error: `** A` then `**** B` is `error42L` (MM-01/x, y); `* R`, `*** S`, `** T` is `Bad indentation`
  (MM-01/g); `* R`, `*** S`, `**** T` is `Bad indentation` (MM-01/z). Implementation rule: a node more than one level
  deeper than the previous node is an error unless the previous node is the root; a node shallower than its
  predecessor must be one of the levels already opened (otherwise `Bad indentation`). Unmeasured: skipping
  directly after a root with other depths mixed (section 13).

### 1.4 Errors the oracle reports

| Message | Cause (probe) |
|---|---|
| `Bad indentation` | a level that does not match an opened level or the indentation unit (MM-01/g, z; MM-03/i, l, p) |
| `error42L` | a level jump of more than one (MM-01/x, y; MM-03/h) |
| `Syntax Error?` | indented `+`/`-` bullet (MM-03/f, g); bullet-less line (MM-03/j); `left side` in WBS (WBS-01/e) |
| `No such color` | an unknown colour name in `[#...]` (MM-06/e) |
| `Bad tree structure` | WBS: a level skipped (WBS-01/j) |
| `WBS diagram only accepts one root first declared.` | WBS: a second root (WBS-01/k) |

Not errors (they render): a colour spec that is not `[#word]` (`[pink]`, `[#a-b]`, `[#red/blue]`, `[#pink;line:red]`,
`[#F00;line.dashed]`) is **literal text**, bracket and all (MM-06/d, g, j: the node text is `[#a-b] R`); `**_: x;` and
`**: x;` on a single line are literal text (section 7); an unknown skinparam; an unknown `<style>` property or
element (MM-09/r).

## 2. Tree layout (left to right, the default)

### 2.1 Node box

- Boxed node: `rect` with `rx = ry = 12.5`, `fill #F1F1F1`, `style="stroke:#181818;stroke-width:1.5;"`. Width = text
  width + 20; height = `L` x lines + 20 (one 14 px line: 36.488). Text at x = box x + 10, first baseline = box y + 23.535
  (14 px), further lines + 16.488 (MM-01, all). With `<size:N>` text the height follows the tallest line, e.g. `<size:20>`
  gives 43.555 (MM-08/c). Text is left aligned (MM-07).
- Colours, corner radius, padding and thickness can be changed by colour tags, `<style>` and skinparams
  (sections 6, 9, 10).
- Multi line node: all lines left aligned at x + 10; the first line starts after its leading space (MM-07/a: `First line`
  is at x + 14.429 because the source is `: First line`).

### 2.2 Depth axis (x)

A child's box starts `parent right edge + 50` to the right of its parent, independent of the depth columns of
other branches (MM-01/e: `B1` at 88.853 + 28.053 + 50 = 166.905 while `A1` is at 168.512). In general the gap is
`30 + marginRight(parent) + marginLeft(child)`, where the margin of a boxed node is 10 on every side and
`Margin` in a style changes it (MM-09/d: Margin 5 gives gap 40; MM-09/s: Margin 20 gives 70; MM-09/u: Margin
`10 20 30 40` gives 30 + 20 + 40 = 90). For a boxless node the horizontal margin is 10 (gap 50 to and from boxless
nodes, MM-05/a, b), the vertical margin 0 (section 5).

The root box is at x = 10 (right side layouts) and its connector starts at its right edge.

### 2.3 Breadth axis (y): contour packing

The layout is a tidy tree packed by contours. For every node:

1. The node's subtree is laid out with its children stacked in source order.
2. A child subtree is placed as high as possible but so that at **every depth** its boxes are not closer to the
   boxes of the earlier sibling subtrees at that depth than `bottomMargin(upper) + topMargin(lower)` (20 between two
   boxed nodes, 10 between a boxed and a boxless one, 0 between two boxless ones). Only nodes at the same
   depth constrain each other, so a small sibling does not reserve the height of a tall neighbour's descendants
   (MM-01/f: `A` is at y = 20 and `B` at 76.488 although `B` has three children at 20, 76.488, 132.977; MM-01/q, v).
3. The parent box is centred (vertical centre) on the middle of the vertical extent of **all** its children's subtrees
   (the union of the children's subtree extents, margins excluded), not on the middle of the first and last child
   (MM-01/t: `R` centre 122.976 = middle of 20..225.953 although the children centres are 66.488 and 122.976).
   Exact on MM-01/a-v (22 probes): the largest residual is 0.001.
4. Finally the drawing is translated so that its top is at y = 10 + the top margin of the topmost node (boxed: 20).

Leaf pitch for boxed one line nodes is 56.488 (36.488 + 20). Root-level trees (several roots) are stacked with the same
rule at depth 0, in one column at x = 10 (MM-01/i: `R2` at y = 76.488 after `R1` at 20).

### 2.4 Connectors

Each child is joined to its parent by one `path`, `fill="none"`, `style="stroke:#181818;stroke-width:1;"`:

`M px,py L px+10,py C px+25,py cx-25,cy cx-10,cy L cx,cy`

where `(px, py)` is the middle of the parent's right edge and `(cx, cy)` the middle of the child's left edge (MM-01/b:
`M38.853,38.244 L48.853,38.244 C63.853,38.244 63.853,38.244 78.853,38.244 L88.853,38.244`). The stubs are 10 and the
control points 15 beyond the stubs whatever the gap (MM-09/d, gap 40: `C71.646,.. 61.646,..`). A straight connector
(same y) still uses the cubic. Boxless nodes are joined at the same height as boxed nodes of the same y centre
(MM-05/a: the connector ends at the centre of the text line, x = text x - 3).

### 2.5 Canvas

- Left margin 10 (the left-most box starts at x = 10); right: `W = ceil(maxRight + 20)` where `maxRight` is the largest
  right edge of a box (for boxless nodes the end of the text). Margins on the horizontal axis do not scale with `Margin`
  (MM-09/d, s).
- Top: the first box top is at `10 + marginTop` (20 boxed, 10 boxless); bottom: `H = ceil(maxBottom + marginBottom + 10)`
  (boxed: +20; boxless: +10; MM-05/h gives H = 39 for 18.488 high boxless text at y = 10).
- A diagram whose root has **no children** is wider: `W = ceil(rootRight + 70)` (MM-01/a: 109 for a 28.853 wide box at 10;
  MM-01/u: 322). The same extra 50 applies for a boxless lone root (MM-05/h: text ends 133.066 -> W = 204).
- `W`, `H` are integers written as `NNNpx`; `viewBox` has the same integers (oracle-svg-structure.md).

Fits (probes with W): MM-01/b 139, d 139, e 425, f 224, j 756, p 171; heights 77, 190, 190, 190, 133, 416.

## 3. Sides: `+`, `-`, `left side`, `right side`

- `+` bullets (and `*` bullets) go to the right of the root, `-` bullets to the left (MM-02/a-e). A `-` node at depth 2
  or more is on the side of the branch it belongs to; the side is decided by the bullet character of the **depth-2** node
  (MM-02/d: `** A`, `-- B`, `** C`, `-- D`, `** E` gives A, C, E right and B, D left). The bullet character of deeper nodes does
  not move them (MM-02/e: `+++ A1` under `++ A` stays on the right).
- Equivalently `left side` / `right side` before a depth-2 node set the side of that node and of the following depth-2
  nodes until the next switch (MM-04/a, g). `right side` alone changes nothing (MM-04/b).
- A left branch mirrors the right layout: boxes are right aligned at `parent left edge - 50`, connectors are the mirror
  image (MM-02/b: root x = 89.659, children at x = 10 and 11.606, both ending at 39.659; the left connector starts at the
  parent's left edge). Left children keep source order from top to bottom.
- The two sides are laid out separately and centred on the same y. The root's vertical centre is the middle of the **taller**
  side; the shorter side is centred on it (MM-02/c, d, i, k, l, m: root centre 122.976 for a right side of height 205.953 and a
  left side of a single box).
- Left side branches enlarge the canvas to the left: the left-most box is at x = 10, the root is at `10 + width of the
  left subtree columns` (MM-02/b root at 89.659).
- Roots of `+`/`-` form: `+ R` as the first line is a right root; `- R` as the first line puts the children on the left
  (MM-02/b). A lone `+`/`-` line at depth 1 after another root is another root (MM-02/g, h).

## 4. Directions (MM-04)

- `left to right direction` is the default and changes nothing (MM-04/c).
- `right to left direction` and `bottom to top direction` both mirror the horizontal layout: children on the left of
  the root (MM-04/f, h: the output is identical to MM-02/b).
- `top to bottom direction` lays the tree out with the root at the top and the children in a row below (MM-04/d, e):
  - sibling gap 20 (horizontal), vertical gap between a parent's bottom edge and its children's top edge 25;
    a node's subtree is centred under it by the same contour rule (children row extent centred on the parent, 3 siblings
    A, B, C at x = 20, 69.659, 117.712 with `R` centred at 83.7);
  - connectors: `M px,pb L px,pb+3 C px,pb+10 cx,ct-10 cx,ct-3 L cx,ct` (parent bottom `pb`, child top `ct`);
  - margins: left 20, top 10, right 30, bottom 10: first box at x = 20, y = 10; `W = ceil(maxRight + 30)`,
    `H = ceil(maxBottom + 10)` (MM-04/d: 178 x 180);
  - `++` children are below the root and `--` children are **above** it (MM-04/e: C, D at y = 10, `R` at 71.488, A, B at
    132.977).
  - Deeper levels of this mode (grandchildren beside each other) are measured only on MM-04/d (B1 under B).

## 5. Boxless nodes `*_` (MM-05)

- `**_ text` draws only the text (no `rect`, no stroke). The node still takes part in the layout and the connector.
  Width = text width + 3 (3 at the left, 0 at the right); height = `L + 2` (14 px: 18.488). The text is at x = node x + 3, first
  baseline = node y + 14.535 (14 px). The connector enters at the node's left edge x (3 before the text).
- Vertical margin 0: two boxless neighbours touch (pitch 18.488), a boxless and a boxed neighbour are 10 apart
  (MM-05/a, d, i). Horizontal margin 10 (gap 50 as for boxed nodes, MM-05/a, b).
- A boxless root is allowed: `*_ R` puts the text at x = 13 and starts the connector at the end of the text (MM-05/b).
- Boxless nodes keep all other style rules: font colour from `boxless { FontColor green }` works (MM-09/f); `node { FontStyle
  italic }` also applies to them (MM-09/x). A `Margin` in a `boxless { }` block was not seen to move anything (MM-09/x).
- A colour on a boxless node has no visible effect (there is no shape): `**[#lightgreen]_ A` is not even a colour spec - the
  order must be `*_` then `[` ... but the written order `**[#c]_` renders `A` boxless and uncoloured (MM-06/b). The reverse
  order `**_[#c]` was not probed (section 13).

## 6. Colours (MM-06)

- `**[#colour] text` replaces the **fill** of the node: named colours and `#rgb`/`#rrggbb`; written in the short form
  (`pink` -> `#FFC0CB`, `lightblue` -> `#ADD8E6`, `red` -> `#F00`, `#F80` stays). The border stays `#181818` 1.5 (MM-06/a).
- Works on `+`, `-` bullets and on multi line nodes (`**[#pink]: ...`), root and deeper (MM-06/a, c, f, h). Spaces after the
  `]` are optional (MM-06/i).
- `[#FF000080]` (alpha) is accepted and the alpha is dropped (`fill="#F00"`, MM-06/j); `[#transparent]` gives `fill="none"`.
- Everything else inside `[` `]` (names without `#`, gradients `#a-b`, `#a/b`, line or text options) is **literal text** (MM-06/d,
  g, j). An unknown name after `#` is `No such color` (MM-06/e).
- An inline colour beats a style rule (MM-09/i, w).
- `** #pink A` is **not** a colour: the `#` at the start of the text is the Creole numbered-list marker and renders `1.`
  followed by `pink A` (MM-06/g).

## 7. Multi line nodes `*:` (MM-07)

- `**: first line` + more lines + a line **ending in `;`**: one node whose text is the lines joined with line breaks (the `;`
  is dropped). Applies to `*`, `+`, `-` and `_` bullets and to a colour tag (`**_: ...`, `**[#pink]: ...`, MM-07/a, b, d, MM-06/f).
- The block ends at the first line that ends with `;`; lines in between are raw text, even if they look like nodes
  (MM-07/f: `***: nested` inside an open block is Creole text, a third level bullet, not a node).
- A block opened but never closed, or opened and closed on the **same** line (`**:  one;`) is not a multi line node: the line is
  ordinary text and shows the `:` (and `;`) (MM-07/c, e).
- Box: width = widest line + 20 (the first line includes the leading space), height = 20 + 16.488 x lines (52.977 for two
  lines, 69.465 for three); lines left aligned at x + 10 except the first (+ the leading space).
- `\n` inside a one-line node gives the same box without the leading space (MM-07/g).

## 8. Links and Creole in nodes (MM-08)

Node text is Creole as in the other diagrams (defaults.md section 2): bold `**`, italic `//`, `""mono""`, `--strike--`,
`__under__`, `~~wave~~`, `<b>`, `<i>`, `<u>`, `<color:c>`, `<size:n>`, `<back:c>`, lists, `<&icon>`, tables, horizontal rule; probes
MM-08/b, c, d, g. Points specific to mindmaps:

- A `[[url text]]` link draws an `<a>` around the linked text (blue `#00F`, underlined) with the same attribute set as in
  defaults.md section 1; `[[url]]` shows the URL as text; `[[url{tip} text]]` sets the tooltip (MM-08/a).
- `skinparam topurl <prefix>` is prepended to every link that is not absolute (`page.html` -> `http://base.example/page.html`);
  an absolute `http://...` link is unchanged; a link beginning with `/` is **concatenated** (`http://base.example//root/x`,
  MM-08/e). It has no effect on nodes without links (MM-10/a). Used by 31 corpus files.
- `<size:20>` raises the box height to 43.555 for that line; a node mixing sizes is as high as its tallest line plus 20
  (MM-08/c).
- Bullet text `* bullet` inside a node is a Creole list item (an `ellipse` r=2.5 bullet and a 6.5 indent, MM-08/g); `----` draws a
  30 x 30 box with a rule through it; `1. x` stays text.
- `<img:...>` (16 corpus files use it) was not probed: the sandbox profile forbids loading files, section 13.

## 9. Styles (MM-09)

The `<style>` block is described in [style-blocks.md](style-blocks.md). Mindmap specifics, measured:

- Selectors used in `mindmapDiagram { }` (or at top level without the wrapper, MM-09/k): `node` (every box and boxless node,
  root included, MM-09/a), `rootNode`, `leafNode`, `boxless`, `arrow` (connectors), `.class` (stereotype), `:depth(n)` (root is depth 0:
  MM-09/c colours depth 1 and 2 only).
- Precedence for one node: inline `[#colour]` > `.class` > `node`/`rootNode`/`leafNode`/`:depth(n)` (equal rank, **the later rule in the
  source wins**: MM-09/e where `node` came last all boxes are blue, MM-09/l where `rootNode` and `leafNode` came last R is orange,
  the leaves green and A blue; MM-09/m `.x` beats a later `node`, a later `node` beats an earlier `:depth(1)`, MM-09/v a later
  `:depth(1)` beats an earlier `node`).
- Several stereotypes combine (`<<a>><<b>>`: fill from `.a`, line colour from `.b`, MM-09/h `C`); `<<a,b>>` is one stereotype named `a,b`
  and matches nothing. The stereotype text is removed from the label but leaves the preceding space.
- Properties seen to work on `node`: `BackgroundColor`, `LineColor`, `LineThickness` (stroke width), `LineStyle 5` (stroke-dasharray
  `5,5`), `FontColor`, `FontSize`, `FontStyle bold|italic`, `FontName`, `Padding` (top right bottom left or one value),
  `Margin` (same), `RoundCorner` (0 removes `rx`/`ry`), `MaximumWidth` (wraps the text greedily at that text width, word
  separators drawn as separate empty text runs on the first line, MM-09/n), `HorizontalAlignment center` (MM-09/o).
  `Shadowing 3` had no effect (MM-09/p). `Padding 1 2 3 4` gave top 1, left 4, bottom 3 and no right padding (MM-09/u): the horizontal
  values are not understood (section 13). `arrow { LineColor, LineThickness }` restyles connectors (MM-09/g).
- `root { BackgroundColor pink }` (the document root): paints a full canvas `rect` (x=0, y=0, canvas size, `style="stroke:none;"`) and the
  nodes inherit the colour (MM-09/j).
- `Property: value` with a colon and a trailing `;` are accepted (MM-09/q, r).
- No other mindmap-specific skinparam exists in the corpus. The skinparams `NodeBackgroundColor`, `NodeBorderColor`,
  `NodeFontColor`, `NodeFontSize`, `ArrowColor`, `ArrowThickness`, `roundCorner` (rx = half of the value) work (MM-10/k, r, s, t, u, v);
  `rectangle*` and `mindmapBackgroundColor` do not (MM-10/p).

## 10. Page level (MM-10)

- `title T`: bold 14 px, one line: baseline y = 33.535 (x = 39.693 in a 139 wide canvas) and the whole
  drawing moves down 37.488 (nodes start at y = 57.488). With header, caption, footer: header text 10 px `#888` right aligned
  (x = 120.163 in a 139 wide canvas), nodes 12.777 lower, caption 14 px centred, footer 10 px centred (MM-10/e, f). `legend`
  is a `#DDD` rect below the diagram, 7.5 radius, centred (MM-10/g). Same furniture rules as defaults.md section 5; no mindmap
  specific value was found.
- `skinparam shadowing true` adds a filter and applies it to boxes (the filter id is random); `shadowing false` is the default;
  `skinparam monochrome true` changed nothing visible; `skinparam handwritten true` prints the banner `'skinparam handwritten'
  is deprecated: write '!option handwritten true' instead` (10 px monospace, x = 20, y = 23.641) and jitters lines (section 13);
  `skinparam svgDimensionStyle false` removes `width`, `height` and `style` from the root `svg` (the `viewBox` stays);
  `skinparam BackgroundColor c` paints a full canvas `rect` (MM-10/b-d, g, j, o).
- `skinparam defaultFontName Arial` changes text widths and box heights (36.099 for 14 px Arial); `defaultFontSize 20` gives
  43.555 high boxes (MM-10/h, i).
- `scale 2` multiplies **every number** in the drawing (font size 28, stroke 3, radius 25, coordinates) and the canvas (MM-10/n);
  the output is not a `transform`.
- `!theme spacelab` (14 corpus files) and `!theme plain` change fonts (`Verdana`), colours (`#999` fill, `#EEE` stroke, `#446E9B`
  connectors, `#EEE` text, font size 12.5, stroke 1.042, `rx` 4.167 for spacelab; white fill and black strokes for plain) and scale the
  whole drawing by 1.042 (canvas 163.542 x 88.542 for spacelab). Themes are a separate piece of work; the two probes are
  MM-10/l, m. Not specified here.

## 11. WBS (WBS-01)

### 11.1 Syntax

Same bullet syntax as the mindmap (`*`, `**`, `+`, `-`, `_` boxless, `[#c]` colour, `*:` multi line, `<style>`, title).
`+`/`-` bullets place the child right or left of the previous one: `+ R`, `++ A`, `-- B` draws B **before** A (WBS-01/f).

### 11.2 Errors

- `Bad tree structure`: a level skipped (`* R`, `**** skip`, WBS-01/j).
- A second root (WBS-01/k) gives `A WBS diagram must have a single root`.
- `Syntax Error?`: `left side` (WBS-01/e).

### 11.3 Layout (org chart)

- Box: `rect` without radius, `fill #F1F1F1`, stroke 1.5 `#181818`; text 12 px, x = box + 10, first baseline box y + 21.602;
  width text + 20, height 34.133 (one line), 48.266 for two lines. Tree lines are `line` stroke 1.5.
- The root is at the top (y = 20); the first level children form a row. Bus: a horizontal line at y = root bottom + 20 from the centre of
  the first child to the centre of the last child; every child has a 20 long vertical line from the bus to its top; the root has a 20 long
  line from its bottom to the bus. First level row top = root bottom + 40 (94.133).
- Row gaps: 20 between a child's whole subtree and the next sibling subtree (WBS-01/c: `A` subtree right 80.007, `B` at 100.007).
- Root x: the root box is centred over the bus (WBS-01/a: root centre 57.935 = (34.14 + 81.73) / 2).
- Depth 2 and deeper: a vertical "trunk" line at the **centre** of the parent box, from the parent's bottom down to the centre of
  the last child; each child box starts 10 to the right of the trunk (x = trunk + 10) with a 10 long horizontal stub at its vertical
  centre; children are stacked, the first 15 below the parent's bottom, pitch = child height + 15 (49.133, WBS-01/c, h). The same
  stacking applies to every deeper level (trunk at the centre of the deeper parent, WBS-01/c: B1's child B11).
- Left margin 20, top margin 20; `W = ceil(maxRight + 20)`, `H = ceil(maxBottom + 20)` (WBS-01/a 116 x 149, c 213 x 247, h 147 x 296).
  A lone root draws a 20 long stub line below it (to y = 74.133) and `H = ceil(74.133 + 40)` (WBS-01/i: 87 x 115).
- `_` boxless children: only text, centred trunk (WBS-01/d, partly measured: section 13).
- `<style>`: `wbsDiagram { node { ... } }` applies (WBS-01/l); `[#pink]` colours the fill (WBS-01/g); title as in other diagrams
  (WBS-01/n).

## 12. Probe index

| Case | Probes | Rows |
|---|---|---|
| `mindmap/MM-01-hierarchy` | a-w render; g, x, y, z are errors | MM-01 |
| `mindmap/MM-02-plus-minus` | a-m | MM-02 |
| `mindmap/MM-03-indentation` | a-e, k, m, n, o, q render; f, g, h, i, j, l, p are errors | MM-03 |
| `mindmap/MM-04-direction` | a-h | MM-04 |
| `mindmap/MM-05-boxless` | a-i | MM-05 |
| `mindmap/MM-06-colour` | a-j (e is an error) | MM-06 |
| `mindmap/MM-07-multiline` | a-h | MM-07 |
| `mindmap/MM-08-links-creole` | a-h | MM-08 |
| `mindmap/MM-09-style` | a-x | MM-09 |
| `mindmap/MM-10-skinparam-page` | a-w | MM-10 |
| `wbs/WBS-01-tree` | a-o (e, j, k are errors) | WBS-01 |

## 13. Not measured or not understood

- Mindmap: `<img:...>` nodes; `**_[#c]` order; the "skip one level directly under the root" rule for mixes with deeper nodes; connectors and
  grandchildren in `top to bottom direction` beyond MM-04/d; centred `+`/`-` interplay with `left side` inside deeper branches;
  `Padding` with four values; `Margin` on `boxless`; very large trees (the contour rule is verified to 22 probes of up to 8 nodes and
  the 107 corpus files only through the shapes already listed); text wrapping of `MaximumWidth` with long words; handwritten jitter;
  themes; `skinparam monochrome` on mindmaps (no change observed); `!option`.
- WBS: boxless children layout; deep trees beyond three levels; width of a root wider than its children row (centring only
  measured with the root narrower, WBS-01/b is the only wide-root probe and is fitted by the same bus rule).

## 14. Renderer limits

Mindmap and WBS count each root as nesting level one. Each child adds one level along its actual path from the
root. Exceeding `maxNestingDepth` reports an error at the offending node. An SVG longer than `maxOutputChars`
is refused with an error. See [decision 1430](../decisions/1430-deadline-and-limits-coverage.md).
