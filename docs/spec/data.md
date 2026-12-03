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
- Two top level values, a truncated value (`{ "a": 1,`) or anything that is not JSON give the message `Your data does not sound like JSON data` (JSN-01/j, y).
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

Invalid data draws one line of 14 px text, no box, at x = 15, baseline y = 24.995: `Your data does not sound like JSON data` or `... like YAML data` (words separated by no-break spaces, so `textLength` covers the whole line: 328.72);
canvas `W = ceil(15 + 328.72 + 15)` = 359, `H` 41 (JSN-01/j, y; JSN-02/h, r).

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

## 8. Not measured or not understood

- Vertical placement of nested boxes (gap between siblings, centring of a parent over a column of children) and the exact curve of the dashed link beyond the one fitted segment; large documents (the corpus FHIR resource examples have up to 60 rows and four nesting levels).
- Highlight of several paths at once, highlight style variants (`#highlight "k" <<name>>`), `<style>` `highlight`; JSON `<style>` properties other than `BackgroundColor`; long string wrapping; very long numbers; arrays inside arrays beyond one level.
- YAML: anchors, aliases, multi document streams, flow mappings, tags, tabs.
