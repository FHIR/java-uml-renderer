# Creole tables in legends and notes (TXT-08, COM-04)

Behaviour spec for the Creole table engine as the oracle draws it inside `legend ... endlegend` blocks and
inside notes. Written from oracle probes (PlantUML 1.2026.10, Smetana layout, sandbox profile) and the corpus'
stored official output. It says what the output looks like, not how it is computed. Probe cases are
`testdata/features/text/TXT-08-legend-table-<set>/` and are cited as `<set>/<image>`
(`basic`, `markup`, `mixed`, `skin`, `families`). Numbers are for the probe machine's sans-serif; Arial
(`defaultFontName Arial`, corpus fhir-cow-ig) shifts every width by the font, not by the rules. A **space**
below means the width of one blank in the active font and style: 14 px regular 4.43, 14 px bold 4.614,
14 px Arial 3.889, 13 px regular 4.115 (they scale linearly with font size).

The same engine draws tables in legends of every diagram family and in notes. The geometry below is the
same in all of them (families/e-sequence, f-activity, g-state, h-usecase, i-object, j-class-note,
l-sequence-note); only the enclosing frame differs (section 8).

## 1. Row recognition and cell splitting

- A table row is a line that, after leading blanks are removed, starts with `|` and ends with `|`
  (trailing blanks ignored). Indentation before the first `|` is dropped (basic/o-indented: the table is at the
  legend's left margin). A line that starts with `|` but does not end with `|` is plain text
  (basic/l-no-trailing-pipe: `| a | b` is drawn as text, the next row is a table).
- Rows of consecutive table lines form one table; plain lines before and after are separate blocks, and a
  second run of table lines after plain text is a second table with its own column widths
  (mixed/d-two-tables, e-adjacent-tables).
- A real line break inside a row ends the row; `| a | b` / `c |` is two plain text lines, not a two-line cell
  (basic/p). A cell gets several lines only through the `\n` escape (`| a | b\nline2 |`, basic/m): the extra
  lines of that cell are cell lines, the row is as tall as its tallest cell, and the continuation line starts at
  the cell's left edge with no leading blank (so `line2` is not indented, while ` b` is).
- Every `|` separates cells, also inside text (`| a <|-- b | c |` has three cells `a <`, `-- b`, `c`;
  basic/n; corpus hl7-eu/cancer-common).
- An **empty** cell (nothing between two pipes, `||`) is dropped: `| a || b |` has two cells and `|| x | y |` has
  `x` in the first column (basic/i, row 2; probe s01, s02). A cell of blanks only (`|  |`) is kept and is that
  many spaces wide (basic/i row 1). A cell that holds only a colour tag and no blank (`|<#red>|`) is kept and
  counts as **one space** (basic/h row 2; markup/g-named-colours).
- A row `||` is an empty row: it adds no height but draws its separator line twice (basic/k).
- Rows with fewer cells than the widest row leave the right columns empty; the full grid is still drawn
  (basic/j).

## 2. Cell text, padding and alignment

- **There is no padding.** Cell content is the text between the pipes *with its blanks*; a column is as wide
  as its widest cell content (blanks included), and `| a |` is "space, `a`, space" wide: 4.43 + 7.731 + 4.43 =
  16.591 at 14 px (basic/a, b). `|a|` has no blanks and is 7.731 wide (basic/b).
- A column is as wide as its widest cell over all rows of the table, header rows included. The table width is
  the sum of the column widths.
- Text is **left aligned** in every cell. `|<` and `|>` are not alignment markers: `< l` and `> r` are plain text
  (basic/e). Header cells (`|=`) are left aligned too, not centred (basic/d: header `x` starts at the cell's left
  plus one bold space).
- Where a cell's text is drawn: the first glyph of a run starts at the cell's left edge plus the width of the
  blanks that precede it in the cell. The `<text>` is emitted without those blanks (trimmed) and with the x of
  the first visible glyph (basic/a: `a` at table x + 4.43). `textLength` is omitted for one-character texts.
- Blanks that belong to a **separate run** are emitted as their own `<text> </text>` element(s): a run whose only
  content is blanks is written as **no-break spaces** (U+00A0, one per blank; `textLength` = blanks width, omitted for
  exactly one blank; every blank-only text in the TXT-08 official output is U+00A0). Runs split
  wherever style changes, so a cell such as `| **bold** |` is three texts: one blank, `bold` (bold), one blank
  (markup/a). A cell of plain text only (`| Logical Model |`) is one text, trimmed (basic/a, h).
  The comparator's object text for a legend is the concatenation of these texts, so the blank-only texts matter
  for T1 (`" Logical Model  Profile"` for basic/h-like legends; the corpus idea4rc `*-map` files).
- A header marker `|=` makes the cell bold; the blank after the `=` stays in the cell (header `|= H1 |` is
  " H1 " in bold: bold blank 4.614 each side; basic/c: column 1 = 20.159 + 2 × 4.614 = 29.387). An empty header
  cell `|= |` is one bold blank drawn as its own text (corpus IDEA4RC_ModelOverview: `<text ... font-weight="700"> </text>`).

## 3. Cell colour tags

- A cell that starts (after optional blanks) with `<#colour>` gets a background rectangle covering the **whole
  cell** (column width × row height), drawn before that cell's text, `style="stroke:none;"`. The tag and the
  blank directly before it are removed from the cell text, the rest is kept: `| <#red> a |` is `a` at +4.43 (one
  blank), `| <#FFCC00> |` leaves " " (one blank, drawn as its own text, cell 4.43 wide), `|<#red>   |` leaves
  three blanks (markup/g, basic/g, h). Named colours use the oracle's palette (see section 9), `#RRGGBB` as given.
- A colour after a comma (`<#red,#blue>`) is ignored: only the first colour is used and no border colour appears
  (markup/c).
- The same tag works on header cells (`|= <#red> H1 |`; markup/b).
- A row prefix `<#colour>|...|` colours every cell of the row: one rectangle spanning the whole row width
  (basic/f). It must be at the very start of the line.
- Backgrounds are drawn per cell/row in row order, each immediately before the texts of its row; borders come
  after all texts (section 5).

## 4. Row heights and vertical placement

- A row is as tall as its tallest cell; a cell line is as tall as its tallest run (line height 1.1777 × font
  size: 14 px 16.488, 13 px 15.311, 20 px 23.554, 24 px 28.266, 18 px 21.199, 16 px 18.84). **No vertical
  padding** inside rows.
- Cells are top aligned in the row. Inside a line, runs of smaller size are **bottom aligned** with the tallest
  run: 14 px blanks next to `<size:24>` text sit 109.266 − 16.488 below the line top, i.e. the same bottom as
  the big run (markup/d; corpus Paketabhaengigkeiten row with `<size:20>⇢`).
- A cell with several lines (via `\n`) stacks them; an empty continuation line is one blank, drawn as a
  one-blank text at the cell's left edge (markup/h, `| <back:#SkyBlue>sky\n |`).

## 5. Border lines

- Lines are 1 px (the diagram scale applies; 0.5 px inside a sequence note, decision 1318), colour = the legend/note **font colour** (black by default; blue
  with `skinparam legendFontColor blue`, skin/a), not the legend border colour and not affected by
  `legendBorderThickness` (probe y01). The `style` is `stroke:#000;stroke-width:1;` for black.
- All lines are drawn after all cell texts, in this order: one horizontal line per row boundary (top of the first
  row, between rows, bottom of the last row, each spanning the table width), then one vertical line per column
  boundary (left edge, between columns, right edge, each spanning the full table height). A multi-line cell does
  not add lines inside the row. An empty row `||` repeats the same y line (basic/k).
- The frame lines, not a rectangle, form the table border; the table has no fill of its own.

## 6. Vertical rhythm inside the legend

Legend box content margin 5 px on every side (text legends: height = lines × line height + 10).
**A table block adds 2 px above and 2 px below itself** (so a legend made only of a table is 14 px taller than
the table: 7 above and below, 5 left and right; mixed/a). Between blocks: plain line, then +2, table, +2, plain
line (mixed/a: text 79 → 95.488, table 97.488 → 113.977, text from 115.977). Two tables separated by text each
get their own 2 px margins (mixed/d). A table directly after another block adds only its own 2.

Heading lines (`= Heading` 18 px bold, `== Sub` 16 px bold; indentation before `=` is dropped) are ordinary text
blocks above the table (mixed/b, c; corpus Informationsmodell: `Legende` at 18 px, table 2 px below).

Rules inside a legend: exactly `----` is a rule (black 1 px line from the legend **box** left edge to its right
edge, 10 px high block, line in the middle); `====` is two lines 2 apart; `....` is dotted (`stroke-dasharray:1,2`);
`--` and `---` are literal text; `-----` is the struck-through text `-`; `---------` is a struck `-` followed by
the plain text `----` (mixed/g; corpus IDEA4RC_DATAMODEL, where the 9-dash line is therefore **not** a rule).
The `====` and `....` forms were measured in a legend, and only the four-character `-` form against the corpus; `____` and the use of these rules outside a legend (notes, class bodies) follow by analogy and are not measured (decision 1326).
List items `* item` draw a bullet (ellipse r 2.5 at x+5.5) and indent the text by 12 (mixed/f).

## 7. Inline markup in cells

Cells accept the usual Creole inline markup (`**bold**`, `//italic//`, `<b>`, `<color:red>`, `<size:N>`,
`<back:...>`; markup/a, d). Two deviations to reproduce:
- `<back:colour>` with a colour name or `#RRGGBB` (6 hex digits) is a text background (`filter="url(#...)"`
  with an `feFlood` in the defs); `<back:#name>` (a `#` followed by a colour *name*) and `<back:#ff0>`
  (3-digit hex) are **not** recognised: the whole tag is literal text, the closing `</back>` stays literal too
  (markup/e, f; corpus tewhatuora fhir-sdhr `<back:#GhostWhite>ghost white`). `<color:#red>` is fine (markup/e).
- A `<back:...>` in a cell is a run, so it splits the cell's blanks into their own texts like any other markup.
  The filter region starts at (0, 0) and has width and height 1 in the text's object bounding box. The flood
  fills that region and `feComposite` paints the source text over it. In markup/f the bounds belong to a
  three-NBSP text run in the first row and to the visible `xx` run in the second. In markup/e both yellow
  runs reference the same filter. This also appears on ordinary sequence labels in `TXT-07-html-tags` and
  `DEF-13-font-overrides/g-font-tags`, and in a mindmap node in `MM-08-links-creole/c`.

## 8. The enclosing legend and note

- Legend rectangle: `rx=ry=7.5` (scaled), default `fill #DDD`, stroke `#000` 1 px; content origin 5 px in. Width =
  content width + 10, height = content height + 10 (+4 when the content is a lone table block, i.e. the two 2 px
  margins). A table legend positions exactly like a text legend of the same width (`legend left|right|center|top`,
  families/a-d; defaults.md section 5 and decision 0013): the table does not change the rules, only the width
  and height. (Implementation note, decision 1318: the stored output shows that the older graph-family constants
  were wrong for *every* legend, text or table: the frame a centred legend sits in is the box plus 24, not plus 34,
  and a legend that is the last thing in the image leaves 19 px below its box, not 7; the text-legend cases
  CMP-19 x, TXT-14-icon-furniture b and ACT-16 g now match the stored output exactly.)
- Legend background colour: if the colour equals the page background (white default; `none`, `white`, `#White`,
  `#FFFFFF` all count; `#FEFEFE` on a `#FEFEFE` page) the rect is `fill="none"`; on a different page colour it is
  drawn as given (`#FFF` on a red page; skin/b-f; corpus Informationsmodell, eab-ph-core layers).
- `skinparam legendFontName/defaultFontName` put `font-family` on every legend text, spaces included, and set the
  space width (skin/g, `Courier`: 8.43 per blank). Legend style (`legendFontSize`, `legendFontColor`,
  `legendBackgroundColor`, `legendBorderColor`) applies to table cells and lines as to text (skin/a).
- Notes: the table is a block like any other: the note's text origin is 6 px right of the note's left edge and
  7 px below its top (5 + 2 table margin), the note is table height + 14 tall (plain text: lines + 10) and the
  table's right edge is 15 px from the note's right edge (families/j-class-note vs k-class-note-plain, l vs m).
  Cell geometry inside the note is the same as in legends, at the note's 13 px font.
  The first row of families/l-sequence-note has two bold headers and sits within the same grid as the plain
  rows beneath it. Families/j-class-note uses the same header treatment.

## 9. Colour palette quirk

`<#MediumPurple>` (and `#MediumPurple` anywhere: class, note, legend cell) is drawn **#9370D8**, not the CSS
`#9370DB` (markup/g; probe r01; corpus Paketabhaengigkeiten). Other named colours seen in tables match the CSS
values (LightGray D3D3D3, LightGreen 90EE90, LightBlue ADD8E6, LightPink FFB6C1, Orange FFA500, LightSalmon
FFA07A, Red → F00 as short form).

## 10. Concrete reference numbers

| Case | Result |
|-|-|
| `basic/a-plain`, 14 px | table x 17 (legend x 12 + 5), y 81 (74 + 7); rows 16.488 tall; columns 16.591 / 17.671; legend 44.262 × 30.488 for the one-row `b` variant |
| `basic/c-header` | header texts at +4.614, bold; column 1 = 29.387; lines at y 81, 97.488, 113.977 |
| `basic/h-colour-only-cells` | colour cell 4.43 wide, " " text at the cell's left edge, next cell's text 4.43 into its column |
| `mixed/a-text-around` | text 79 (baseline 92.535), table 97.488…113.977, text from 115.977; legend 87.267 × 63.465 |
| `mixed/b-heading` | heading baseline 96.402 (18 px), `Sub` 115.668, table top 121.043 |
| corpus `idea4rc/AdverseEvent-map` (scale 1) | legend 116.825 × 46.977; colour cells 4.43 wide, rows 16.488; texts `" "`, `Logical Model`, `" "`, `Profile` |
| corpus `HL7/fhir-cow-ig` (Arial 14) | 5 rows of 16.099; column 1 = 86.4; blank = 3.889; cells with colour tags emit the blank texts |

## 10b. Nested list levels (decision 1343)

Measured in `TXT-09-list-levels` (`l-a` to `l-g`). Notes and participant names use the same shapes. Let `base` be the x of the left edge of the
level 1 bullet circle (note: 9 right of the note's left edge; participant head: 10 right of the head's left edge).

| Item | Shape and position |
|-|-|
| `* text` (level 1) | circle r 2.5, left edge at `base`; text at `base + 9` (note: left 15, circle centre 26.5, text 33) |
| `** text` and deeper, level n >= 2 | **filled square 3.5 x 3.5** (a `rect`, fill `#000`) at x = `base + 6 + 8 (n - 2)`; text at square x + 7. In a note (base 24): squares at 30, 38, 46, text at 37, 45, 53 (`l-a`) |
| square y | top = text baseline - 7.26 for 13 px text (7.05 for 14 px); a level 1 circle has centre y = baseline - 4.76 (13 px) or - 4.55 (14 px) |
| `# text` | label `1.` then the text one label width right (16.447 at 13 px); each deeper level starts one label width further right (`l-b`: labels at 21, 37.447, 53.894; texts at 37.447, 53.894, 70.34). Already built |
| mixed `*` and `#` | the level counts the characters of the prefix, whatever they are; a `#` under a `*` is numbered from 1 (`l-f`) |
| `**` alone with no level-1 item | level 2 anyway (`l-e`: square at 30, text at 37) |
| `* item` with a leading space (` ** lead`) | not a list: literal text, drawn at the left (`l-c`) |
| a trailing `**` in a list item | stays literal text (`Beta **`, `l-d`); no bold toggle |

Inside a participant head box the lines of a list are **centred as a unit**: the unit spans the marker's left edge to the end of the text. The box is
`16 + 7 + widest text` (level 2 item) or `10 + 9 + text + 7` wide (level 1): `l-d` head 104.074 = 16 + 7 + 74.074 + 7 (Gamma, level 2) and the narrower
Beta line sits with its own unit centred on the same axis (marker 39.665, text 46.665, centre 66.54 for both lines). A head box holding both kinds has the
widest of the two requirements.

Implemented in decision 1344 (all seven `l-*` probes exact; hl7-be `usecase-dispense-1`, `-2` pass T2): the text of an unordered level n >= 2 starts `8 n` after the left edge of its
unit, the square 7 before it; in a centred block every unordered item is centred as the unit `[left edge, end of text]` (a level 1 item with its unchanged 12). The bullet circle of a level 1
item is `4.758 - 0.212 (size - 13)` above the baseline (4.55 at 14 px), the square top `7.26 - 0.21 (size - 13)` above it.

## 11. What the implementation did differently before decision 1318 (kept for the record)

Items 1-9 and 10 (partly) were done in decision 1318; open: the `<back:colour>` highlight (`filter` and `feFlood`
are not drawn), the `legend {}` / `title {}` blocks of `<style>` in class diagrams (IDEA4RC_DATAMODEL,
IDEA4RC_ModelOverview-no-colors) and the theme font (`!theme plain` gives the legend Verdana in the oracle; ours has
no theme in description diagrams).

Measured against the 22 corpus files that miss T1 and have a legend (stored diffs, not re-run):

1. Table geometry is provisional (`LayoutOptions` cell padding 2 px each side, 2 px row padding): replace with
   sections 2, 4 and 6 (no padding, blanks are content, 2 px block margins).
2. Cell text is stripped, so blank-only texts and the leading/trailing blank texts of marked-up cells are lost
   (the T1 object text of the idea4rc `*-map` files, fhir-cow-ig, Informationsmodell, Paketabhaengigkeiten,
   IDEA4RC_ModelOverview).
3. No border lines are drawn (section 5).
4. `CELL_COLOUR` in `CreoleParser` has no DOTALL, so a cell that contains a `\n` loses its `<#colour>` tag and
   shows it as text (hl7-eu laboratory microbiology-workflow).
5. `<back:#name>` / `<back:#ff0>` must stay literal (section 7); ours turns them into a background and drops the
   tag text (tewhatuora fhir-sdhr).
6. Legend background equal to the page background is `fill="none"` (section 8); `#White` is not recognised as
   equal to the white page (Informationsmodell).
7. `MediumPurple` is `#9370D8` (section 9; Paketabhaengigkeiten).
8. Rules: only exactly `----` is a rule (section 6); `---------` is struck text (IDEA4RC_DATAMODEL).
9. Legend text carries `font-family` from `defaultFontName` / theme (eab-ph-core and niccoreyes layers).
10. A `legend { ... }` block inside `<style>` (`FontSize`, `BackGroundColor`, `Margin`, `Padding`) is ignored
    (IDEA4RC_DATAMODEL, IDEA4RC_ModelOverview-no-colors).

The ranked list with the files each item repairs is in the session report and in `docs/features.md` (TXT-08).
