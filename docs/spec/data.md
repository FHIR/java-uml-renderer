# JSON and YAML diagrams: observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-2.1. This describes
what the output looks like and what input the oracle accepts, not how it is produced. Clean-room: every
statement comes from probes we wrote (`testdata/features/json/`), from the corpus (7 files: 6 `@startjson`
and 1 `@startyaml`; four of the JSON files are FHIR resource examples with `#highlight` lines and links, one is a small chart data file) and from the public language
documentation used only as a list of feature names.

Related: [defaults.md](defaults.md), [oracle-svg-structure.md](oracle-svg-structure.md), [style-blocks.md](style-blocks.md),
[sequence.md](sequence.md) (same conventions).

## 0. Conventions

- Lengths are SVG user units; `w` is a measured text width (`textLength`, omitted by the oracle for one character runs); 14 px line = 16.488.
- A probe is cited as `JSN-nn/image`: folder `testdata/features/json/JSN-nn-<slug>/` (`JSN-01-json`, `JSN-02-yaml`), source `case.puml`
  (one `@startjson <image>` / `@startyaml <image>` block per variant), output `official/<image>.svg`. The oracle never reports an error for
  these two diagram types: invalid data renders a one line message (section 4).
- Root `svg` has `data-diagram-type="JSON"` for `@startjson` and `data-diagram-type="YAML"` for `@startyaml`, and the usual attributes (oracle-svg-structure.md).

## 1. Input accepted

### 1.1 JSON (`@startjson`)

- One JSON value (object, array, string, number, `true`, `false`, `null`) is the whole body (JSN-01/a-e, l). Standard escapes are decoded (`\"` shows `"`, `\\` shows `\`, `é` shows `é`, JSN-01/i).
- Text outside the value before it: `#highlight "key" / "key2"` lines (section 6), `title`, `header`, `footer`, `caption`, `legend` and `<style>` are read (JSN-01/n, o, p, q); a `skinparam` line is accepted and had no visible effect (`skinparam backgroundColor`, JSN-01/z).
- Duplicate keys are both drawn (JSN-01/k). Keys are shown without quotes, in source order; a key with `\n` in it is a line break (JSN-01/t)
- Two top level values, a truncated value (`{ "a": 1,`) or anything that is not JSON give the message `Your data does not sound like JSON data` (JSN-01/j, y; the oracle's text: the renderer draws it in its own words, decision 1434).
- Creole in strings: `<b>`, `**x**`, `//x//` and `[[url text]]` work in string values (JSN-01/m: the value `<b>bold</b> and **cr** //it//` is drawn bold, bold and italic; a link value is wrapped in the usual `<a>` with `#00F` underlined text, as in defaults.md section 1; the URL is the tooltip); `<b>List` is the corpus way to emphasise `resourceType`.

### 1.2 YAML (`@startyaml`)

- Block mappings `key: value`, nested by indentation (JSN-02/a-c, l); block sequences `- item` (top level, JSN-02/d; under a key, JSN-02/c; items that are mappings, JSN-02/e, q); inline sequences `[x, y, z]` become a list child (JSN-02/f);
  an inline mapping `{k: v}` is **text** (JSN-02/f); quoted strings (`"..."`, `'...'`) lose their quotes (JSN-02/g); plain text with spaces is a value (JSN-02/g); keys can be digits, `_`, `..` (JSN-02/i, the corpus file its_v2).
- `#` comments (full line and trailing) are ignored (JSN-02/j); a document marker `---` gives the message of section 4 (JSN-02/r: `Your data does not sound like YAML data`). Block scalars `a: |` / `a: >` give the message (JSN-02/h).
- `a: [` (unclosed) shows the text `[` (JSN-02/m); a duplicate key is drawn twice (JSN-02/n); `~`, `""` and an empty value: `~` is shown as `~`, `""` and an empty value as one no-break space (JSN-02/t).
- Scalars keep inner spaces (`spaced   value`, JSN-02/s); the value of a key without a value that has a nested block is the "reference" cell of section 3.

## 2. The box (JSN-01/a-b, JSN-02/a)

- Every mapping or sequence is one box: a `rect` `fill #F1F1F1`, `style stroke:#F1F1F1;stroke-width:1.5`, `rx=ry=5`; later (after all row content) a second `rect` over it with `fill none`, `stroke:#000;stroke-width:1.5`, `rx=ry=5` (the visible black outline).
- Row height 20.488 (16.488 + 4). Row `i` (0 based) starts at `y + 20.488 i`; first baseline at `y + 15.535` (14 px), then + 20.488 per row. Rows are separated by `line` `stroke:#000;stroke-width:1` over the full box width at `y + 20.488 k` (k = 1..n-1).
- Object: two columns. Keys are **bold** (`font-weight="700"`) at `x + 5`. The column separator is a vertical `line` (stroke `#000` 1) at `x + 5 + maxKeyWidth + 5`, drawn per row. Values at `x + 5 + maxKeyWidth + 5 + 5` (separator + 5). Box width = 5 + maxKey + 5 + 5 + maxValue + 5. Exact on JSN-01/a, b, g, i
  (b: keys `name`, `age`, `ok`, `none` -> maxKey 39.204, values `Alice` 32.724, `30`, `☑ true` 43.504; separator x = 59.204, box 102.708 x 81.953).
- Array (and YAML sequence): one column of values at `x + 5`, box width = 5 + maxValue + 5 (18.853 for `1`, `2`, `3`); row lines as above, no vertical line (JSN-01/d).
- A top level string or number is a one row box without key (JSN-01/e, l: `just a string` 91.478 = 81.478 + 10).
- Values: strings and numbers are plain text; `true` is `☑ true`, `false` is `☐ false`, `null` is `␀` (U+2400) (JSN-01/b, w). An empty string is one no-break space (JSN-01/v). Numbers keep their written spelling (`1.5`, `-2`, `1e3`, JSN-01/i).
  An empty object or array value is the three no-break-space cell of section 3.
- Canvas: left and top margin 10; `W = ceil(maxRight + 11)`, `H = ceil(maxBottom + 11)` (JSN-01/a 59 x 42, b 124 x 103, c 139 x 142, d 40 x 83, e 113 x 42, g 288 x 62).

## 3. Nested values (JSN-01/c, f, h, r, JSN-02/c, e, f, l)

- A value that is an object or array is not drawn in the row. The row's value cell holds three no-break spaces (`w` 13.289), the box of the nested value is drawn separately to the right and joined with a dashed curve.
- Link: a `path` `fill none`, `stroke:#000;stroke-width:1;stroke-dasharray:3,3` from the cell, with an `ellipse` r = 3 `fill #000` at the start (x about 7 right of the value column start, y = row centre + 0.26) and a filled arrowhead `path`
  (`fill #000`) at the target's left edge. The curve is `M sx,sy L sx+13,sy C ...` to the target box's left edge (JSN-01/c: `M40,54.5 L53,54.5 C63.116,54.5 73.46,50.994 82.381,46.662`, target box at x = 89).
- Children are drawn in one column to the right of their parent box, at `x = round(parentRight) + 37` (JSN-01/c: 52 + 37 = 89; f: 111 + 37 = 148; JSN-02/e: 33 + 37 = 70; JSN-02/i: 172 + 37 = 209; all child x are integers), each child box stacked in source order with a vertical gap that depends on the sizes
  (JSN-01/c: first child y = 10, second y = 68.768 after a 40.977 high box: gap 17.791). A parent is placed so that it is roughly centred on its children column (JSN-01/c: parent y = 44; JSN-02/e: parent y = 34 for children at 10 and 69.256). The exact vertical rule (gap between sibling boxes, parent centring) was
  **not fitted**; the probes JSN-01/c, f, h, p, r, x and JSN-02/c, e, f, i, l, q give the coordinates.
- Chains of nested objects (`a: b: c: d`) go left to right with 80 between box starts for 20.488 high boxes (JSN-02/l: x = 10, 89, 169).
- An array of arrays (`[[1,2],[3,4]]`, JSN-01/h) and arrays of objects (`list: [x, y, {k: v}]`, JSN-01/f) draw child boxes the same way; an element that is an object inside an array gets its own box and link.

## 4. Messages instead of diagrams

Invalid data within the resource limits draws one line of 14 px text, no box, at x = 15, baseline y = 24.995: `Your data does not sound like JSON data` or `... like YAML data` (words separated by no-break spaces, so `textLength` covers the whole line: 328.72);
canvas `W = ceil(15 + 328.72 + 15)` = 359, `H` 41 (JSN-01/j, y; JSN-02/h, r). The message is the oracle's; the renderer draws it in its own words, with the same number of characters (decision 1434).

The renderer reports an error and produces no SVG if the reader exceeds `maxElements` or `maxNestingDepth`, or
the complete SVG exceeds `maxOutputChars`. See [decision 1430](../decisions/1430-deadline-and-limits-coverage.md)
for the counts and messages.

## 5. Page level

- `title T` (bold 14 px, x = 20, baseline y = 33.535) shifts the box down by 37.488 (JSN-01/n: box at y = 47.488; JSN-02/k: the box is centred under the wider title: box x = 24.892, canvas W = 88). Header, footer, caption and legend are positioned as in defaults.md section 5.
- `<style> jsonDiagram { node { BackgroundColor lightblue } }` fills the box (`fill #ADD8E6`, stroke the same colour 1.5, JSN-01/q). See [style-blocks.md](style-blocks.md).
- `skinparam` lines inside the data block: no visible effect on the probes tried (JSN-01/z).

## 6. Highlight (JSN-01/o, p; corpus HL7/smp-ig)

- `#highlight "key"` before the data (path elements separated by ` / `, array indexes as quoted strings such as `"0"`, the corpus writes `"entry" / "0" / "item" / "resourceType"`) draws an extra `rect` behind the row: `fill #CCFF02`, `stroke:#CCFF02;stroke-width:1`, `rx=ry=2`, from `x + 1.5` to
  `x + width - 1.5` (36.129 wide in a 38.129 wide box, JSN-01/o), full row height (20.488), at the row `y`. It is drawn after the box background and before the row text. Paths into nested boxes highlight the row of the nested box that holds that key (JSN-01/p).
- Only one path per probe was measured (section 8).

## 7. Probe index

| Case | Probes | Rows |
|---|---|---|
| `json/JSN-01-json` | a-z | JSN-01, JSN-03 |
| `json/JSN-02-yaml` | a-t | JSN-02 |
| `data/JSN-01-nested-chain-plateau` | chains of single-row objects between a parent row and a tall child (section 9); not read by the data suite yet | JSN-01 |

## 8. Not measured or not understood

- Vertical placement of nested boxes (gap between siblings, centring of a parent over a column of children; the point the oracle picks inside a flat range is section 9) and the exact curve of the dashed link beyond the one fitted segment; large documents (the corpus FHIR resource examples have up to 60 rows and four nesting levels).
- Highlight of several paths at once, highlight style variants (`#highlight "k" <<name>>`), `<style>` `highlight`; JSON `<style>` properties other than `BackgroundColor`; long string wrapping; very long numbers; arrays inside arrays beyond one level.
- YAML: anchors, aliases, multi document streams, flow mappings, tags, tabs.

## 9. The one failing corpus file: where a box sits inside a flat range (decision 1386)

Spec session 2026-12-04 (same oracle and settings as above; our output from a CLI jar built from `HEAD` f690969b).
The T2 comparator for data diagrams is the rule-based one: it matches text items between the two SVGs (box rectangles
and links carry no text and are not matched), and fails on an item more than 2 px off after scaling, a pairwise order
flip of matched items on either axis, or a canvas more than 2 % off.

**What is wrong.** `HL7/fhir-pacio-adi/input/images-source/structure.plantuml` (16 boxes, 5 columns) passes T0 and T1;
T2 lists 56 position and 322 order violations, largest 68.1 px, canvas height 0.3 %. Every box has the right x. In
y, seven boxes move together: the root, `subject`, `source`, `practitioner`, the `entry` array and the objects
`entry[0]` and `entry[1]` sit 44.25 to 45.25 lower in ours; `entry[3]` sits 70.4 higher; the other boxes are within
2.5. The order flips are the text rows of the moved boxes against those of the boxes beside them.

**Why it is a tie.** The seven boxes form one rigid group that can slide without changing the total link length: of
the four links that leave the group, two point up (`entry[0]` to its `item`, `entry[1]` to its `item`) and two point
down (the `entry` array rows 2 and 3 to `entry[2]` and `entry[3]`). Measured on the stored output with links aimed at
the child's centre and sibling centres at least `round(h1)/2 + round(h2)/2 + 18` apart (section 3, decision 0400), the
group can move 46.047 up (until the `entry[1]` link is straight) and 92.0 down (until `entry[1]` and `entry[2]` touch).
The oracle sits at 0 of that range `[-46.047, +92.0]`; its midpoint is +22.98; ours is +44.5. `entry[3]` (one row,
between the array row at 504.686 and its `item` centre at 894.686, at least 631.685 because of `entry[2]`) is at
831.685 in the oracle (63.0 above straight), 761.31 in ours (near the midpoint 763.185). No tight constraint ties the
group to the other boxes in the stored output, so the oracle's point is not an end of the range either. The stored
output is the same with Graphviz `dot` 16.1.2 as with the Smetana pragma (byte-identical SVG), and the links are
Bézier curves between integer end points.

**Probes** (`data/JSN-01-nested-chain-plateau`, `{"a": {"k": T}, "b": {"m": T}}` with `T` an object of `n` rows):
the one-row object between the root row and its tall child (a chain box) is neither at an end nor at the middle of its
range, and the offset depends on the whole tree:

| image | child height | chain box centre | from the child centre | from the parent row's link start | ours |
|-|-|-|-|-|-|
| `chain-two-height-3` | 61.465 | 50.732 | 9.999 | 19.0 | fails |
| `chain-two-height-4` | 81.953 | 66.0 | 15.023 | 24.0 | fails |
| `chain-two` (8 rows) | 163.906 | 128.0 | 36.047 | 45.0 | 132.449, fails |
| `chain-two-height-12` | 245.859 | 189.0 | 56.07 | 65.0 | fails |
| `chain-two-spread-root` (two plain rows between `a` and `b`) | 163.906 | 152.0 | 60.047 | 15.0 | fails |
| `chain-three` (three chains, 6 rows) | 122.93 | 122.5 (outer), 212.5 (middle, straight) | 51.035 | 69.5 | passes (0.465 off) |

`chain-one` (a single chain: straight) and `two-tall`, `two-tall-gap` (no chain box) pass. In the symmetric
`chain-two` family the distance to the parent row exceeds the distance to the child by 9.0, 8.98, 8.95 and 8.93 for 3,
4, 8 and 12 rows (the box sits about 4.5 nearer the child than the middle of its range); spreading the root's rows by 40 moves it to 15 from the parent row. A local rule (fixed fraction,
fixed offset, midpoint, end) fits none of these together.

**Verdict.** Not derived (D15 stall). The file stays failing T2; the cause is the tie-break of the vertical
placement, as decision 0400 found. Exact questions for a later session:

1. Which end points does the oracle's objective use for a link: the child's centre, the point where the arrow meets
   the child's outline, or the start row rounded to an integer (the link starts are integers: 173, 193)?
2. Are all links weighted alike, or does a link into a box with more rows, or from a box deeper in the tree, weigh
   more?
3. After a minimum is reached, what step picks the point inside a flat range: the `chain-two` family suggests a
   point about 4.5 nearer the child than the midpoint, `chain-two-spread-root` a different one.
4. Evidence that would settle 1 to 3: the `chain-two` family with unequal children, with the chain box made two rows
   tall, and with a third column behind the children; then the seven-box group of the corpus file reduced to its four
   outgoing links.

The case folder is under `testdata/features/data/` because the data suite (`DataSuiteTest`) expects exactly its two
`json/` case folders to pass T0 to T2; moving it to `json/` belongs to the session that implements the rule.
