# Object and map diagrams

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, `!pragma layout smetana`, SANDBOX). Written for
WP-3.1. Layout of the boxes (ranks, gaps, hints, hidden edges, canvas) is the same engine as class diagrams and is in
[graph-layout.md](graph-layout.md); drawing of relations and their ends is in [class.md](class.md) section 4. This file
covers the object and map boxes and edges that start at a map row.

## 0. Conventions

- `OBJ-nn/x` cites `testdata/features/object/OBJ-nn-<slug>/`, block starting with `x`, output `official/<block>.svg`.
- Objects and maps are `g class="entity"` groups like classes (`data-qualified-name` is the name or alias). An object is
  recognised as soon as the first element is `object` or `map`. Declare names first: `o1 : x = 1` on an undeclared name
  creates a **class**, not an object (OBJ-01/n).
- Known errors (the oracle draws an error image): `object q #pink;line:red` (objects do not take inline `;line:` styles:
  "No such color", OBJ-01/e2), a separator `--` inside a map (OBJ-02/p), a direction hint or a plain arrow inside a map
  body (`a *-right-> t1`, `a -> t1`: "Map definition should contains key => value", OBJ-03/j, k), and an in-body link
  to an undeclared target (OBJ-03/m).

## 1. Object box (OBJ-01)

| Source | Result | Probe |
|---|---|---|
| `object o` | Box 22.6 x 36.488 for the name `o`: no icon, name centred, header 20.488, empty body 16 | OBJ-01/a |
| `object o { }` | Same as without a body | OBJ-01/g |
| `object o { name = "x" ... }` | Header 20.488 then one divider line, then rows | OBJ-01/b |
| `o : name = "x"` (one per line, object declared) | Same as the body form | OBJ-01/c |
| `object "Long Name" as o` | Alias; the link ends use `o` | OBJ-01/d, m |
| `object o #pink`, `#FFAA00` | Fill (colour map as class.md section 1) | OBJ-01/e |
| `object o <<svc>>` | `«svc»` line above the name; box 50.621 high | OBJ-01/f |
| `hide circle` | No effect on the object header (it has no icon); body unchanged | OBJ-01/r |
| `[[url]]` | Link wrapping the box, as class.md section 7 | OBJ-01/p |
| `object o { m() ; f = 1 }` | No method distinction: both rows are text | OBJ-01/t |
| `object o { +pub = 1 / -priv = 2 }` | The marker is removed from the text and a small visibility icon is drawn at the left (text at x + 20, as class rows) | OBJ-01/q |
| `-- ` in a body | Divider line, as in a class (width 1) | OBJ-01/j |
| Lines without `=` | Plain text rows | OBJ-01/i |
| `\n` in a value | The literal `\n` is a line break: the field becomes two rows (`k = "line1` and `line2"`), 16.488 apart | OBJ-01/l |

Metrics:

- Header: 20.488 high, the name 14 px text at y + 20.5 baseline, centred, left pad 7 against the name (width = name + 14).
- Rows: 16.488 each, text at x + 6 (or 20 with a marker icon); compartment height = 8 + 16.488 n, but an **empty** body is 16.
- Width: `max(name + 14, widest row + 12)` (OBJ-01/b: 88.323 for `name = "x"` rows; OBJ-01/i: 78.486).
- One divider line after the header (OBJ-01/b), with separators one more per `--` (OBJ-01/j: two lines, height 69.465 for
  two rows plus one separator).
- Stroke `#181818` width 0.5, fill `#F1F1F1` as the class palette (defaults.md).
- Object-to-object relations, labels, hints, hidden, length, colour and the rest are as for classes (OBJ-04, section 5).

## 2. Map box (OBJ-02)

`map m { key => value ... }` is a two-column table.

| Source | Result | Probe |
|---|---|---|
| `a => 1` rows | One row each; header 20.488, rows 20.489; table width W = 5 + K + 10 + V + 5 | OBJ-02/a |
| Key column | Keys are **centred** in a column of width K (widest key) | OBJ-02/r |
| Value column | Values are left aligned at x + 11 + K + 10 (as measured: 137.845 wide for the probe) | OBJ-02/a, e, r |
| Row dividers | A `line` of width 1 between rows, plus one vertical line at the column boundary | OBJ-02/a |
| `a=>1` (no spaces) | Same as with spaces | OBJ-02/g |
| Keys with spaces | Allowed; the key column widens | OBJ-02/d |
| `a =>` (empty value) | Row kept; the cell text is a non-breaking space | OBJ-02/j |
| `=> 1` (empty key) | Row kept with a non-breaking space key | OBJ-02/k |
| `map m { }` | Header only: 27.07 x 20.488, no dividers | OBJ-02/c |
| `map "Long Name" as m` | Alias | OBJ-02/b |
| `map m #pink` | Fill | OBJ-02/f |
| `map m <<s>>` | Stereotype line above the name (header 34.6) | OBJ-02/n |
| Creole in values (`**bold**`, `//it//`) | Rendered | OBJ-02/l |
| `[[url x]]` in a value | Link element, text underlined | OBJ-02/o |
| `\n` in a value | Value spans two lines (the row grows) | OBJ-02/h |
| Several maps and `o --> m` | Ordinary nodes, ordinary edges | OBJ-02/i, q |
| Row separator `--` | **Error** | OBJ-02/p |

## 3. Row-anchored edges (OBJ-03, LAY-15)

There are two ways to relate a row to another node:

1. **In-body**: `key *-> target` inside the map (the target must be declared **before** the map; it replaces the value
   cell). The edge is drawn from the row.
2. **Outside**: `m::key --> target` or `target --> m::key`, also for object fields (`o::y --> t1`, `t1 --> o::y`).

Observed (OBJ-03/a to x):

- Only the **single-dash** in-body form (`a *-> t1`) starts at the box's right edge at the vertical centre of the row;
  the target is then on the same rank, to the right (single-dash = same rank, graph-layout.md section 3). With two rows
  both anchored (`b`, `n`, `p`) the exits are at the two row centres, but the placement of the two targets is irregular
  (one may be placed lower); the oracle does not always keep each target level with its row.
- Longer forms (`*-->`, `m::b --> t1`, `m::a --> t1`, `o::y --> t1`) start at the **bottom centre of the box**, not at
  the row; the row name is only an anchor in the source and is ignored geometrically (OBJ-03/c to g, x).
- `t1 --> o::y` (to a field): the arrow ends at the box top, not at the row (OBJ-03/h).
- Row to row (`m::b --> n::y`, OBJ-03/t) and map to map (`b *-> n`, OBJ-03/i, q) draw as box to box edges
  plus the single-dash exit rule above.
- Direction hints and plain arrows are errors in the body (section 0); hints on the outside form work as usual
  (OBJ-03/s: `m::b -right-> t1`), `[hidden]` hides (OBJ-03/r), colour and dotted work (OBJ-03/v, w), a label on the outside
  form is placed as an edge label (OBJ-03/l).
- LTR (OBJ-03/p, u): the in-body arrows exit at the right edge still, rotated layout otherwise as usual.
- Bidirectional (OBJ-03/o): the in-body edge and `t1 --> m` form two strands (graph-layout.md 11.4).

For the T2 graph bar this only matters for edge start points; ranks and boxes follow the normal rules.

## 4. Icons in text (OBJ-05)

`<&name>` (open-iconic icon) in an object field, an object or map name, a map key or value, a class member or an edge
label draws a vector `path` in the text colour at text size (about 14 px wide, occupying the width of one character
cell of 1.1 x font size) and advances the text. `<&name*2>` scales the icon (the row grows to fit), `<&name,color=red>`
colours it, two icons side by side are drawn side by side, an **unknown** name draws blank space. Icon geometry
comes from the icon font; the paths for the names in the corpus are in OBJ-05/a to j `official/` and are fixtures for
the text spec (TXT-14).

## 5. Relations between objects (OBJ-04)

Arrows, hints, hidden edges, labels, colour, length, extension and composition glyphs, end labels, packages, notes, LTR,
`nodesep`, `ranksep`, self loops and mixing classes, objects and maps work exactly as for classes: the same figures as in
class.md section 4 and graph-layout.md (OBJ-04/a to s). Differences in drawing: the link group has `data-link-type`
as for classes; object-to-object `--` has the same end glyph sizes; a self loop is the usual bump on the right
(OBJ-04/r).

## 6. Gaps

- In-body anchoring with several rows is irregular and was sampled only (OBJ-03/b, n, p).
- Map header centring and the key column centring have a sub-pixel residual not fitted; the map width formula was
  verified on one probe (137.845).
- Object members: the oracle has no field/method split and no `{static}` handling was probed.
- Icon paths are not specified, only their size and effect on the row.
