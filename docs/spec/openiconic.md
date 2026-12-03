# OpenIconic icons `<&name>`

Status: measured 2026-12-03 on the pinned oracle (PlantUML 1.2026.10, `!pragma layout smetana`, SANDBOX, macOS,
Java 21, 1,447 fonts; see each `oracle.json`). Written for WP-5.3 (features TXT-14 and OBJ-05). This describes what the
output looks like, not how it is produced. Every number cites a probe case as `TXT-14-<slug>/<block>` under
`testdata/features/text/`; the source is `case.puml`, the output `official/<block>.svg`.

Related: [defaults.md](defaults.md) (text, fonts), [object.md](object.md) (map and object boxes),
[decision 1300](../decisions/1300-standard-library-icons-and-scope.md) (why the icon data comes from upstream),
[decision 1311](../decisions/1311-openiconic-spec.md) (bundle the whole set).

## 0. Summary

- `<&name>` and `<&name*N>` inside any creole text draw an **icon**: one `path` element filled with the current text
  colour, inline in the line, between the text before and after it.
- The icon is the upstream Open Iconic 8 x 8 SVG scaled by `fontSize / 12 * N`. Path data is the upstream path data
  exactly (section 1), so an implementation can generate it from the upstream SVG alone.
- The icon is `8s` wide and tall (`s` = scale), takes `8s + 2` of line width (1 px margin each side), sits with its
  bottom `N * fontSize / 4` above the bottom of the line, and an icon-only line is exactly as high as the icon
  (sections 2 and 3).
- A well-formed token with an unknown name is dropped; a malformed token stays as literal text (section 6).
- Corpus: 587 uses of 10 icons in 39 files. 27 files (all `ansforge` map diagrams) render in the oracle and fail T1 today
  only because of the icons (plus, for 2 of them, map colour specs); the other 12 (`IHE` class diagrams using
  `!includeurl`) are oracle errors and already pass (section 8).

## 1. Source of the shapes: upstream Open Iconic

Upstream: `https://github.com/iconic/open-iconic`, MIT for the icons (`ICON-LICENSE`, copyright 2014 Waybury; the font
files are SIL OFL and are not used). Checkout used for every comparison below: branch `master`, commit
`1d1e8885c5031874b32f4e480e371ce2b1c24144` (`Merge branch 'v1.1.1'`, 2014-07-02). Directory `svg/` has **223 files**,
each `<svg width="8" height="8" viewBox="0 0 8 8">` with exactly one `<path d="..."/>` and no other element.

The oracle's path data **is** the upstream path data. Probe `TXT-14-icon-all/a-size12` draws all 223 icons at scale
1.000; after removing the line offset, all 223 paths match the upstream paths (13,088 coordinates, maximum difference
0.000 after rounding to three decimals). A second run at scale 3.5 (all 223, not stored) matched equally. The icon
**name** is the upstream file name without `.svg` (`link-intact`, `arrow-thick-top`, ...); all 223 are accepted, so the
oracle's set contains the upstream set. Whether it contains more names cannot be probed without a list (only the set
above is known).

### 1.1 Transform from the upstream SVG to the output

Inputs per icon: path data `d` (always starts with an absolute `M`), and the optional `transform="translate(tx ty)"` on
the `<path>` element (73 of the 223 icons; forms seen: `translate(0 1)` x35, `translate(1)` x20, `translate(2)` x8,
`translate(1 1)` x4, `translate(0 2)` x3, `translate(0 3)` x2, `translate(-1)` x1; `ty` defaults to 0).

Output origin `(ox, oy)` is the top-left of the icon's `8s` x `8s` box, and `s` is the scale (section 3):

1. Parse `d` into absolute segments. All upstream commands occur: `M m L l H h V v C c S s A a Z z` (only lower-case
   `m`, `l`, `h`, `v`, `c`, `s`, `a`, `z` and a leading `M`). Numbers are compact (`.5.5`, `1.66-1.34`, `-.5`);
   a command letter may be followed by several parameter sets (repeated `c`, `s`, `a`; extra pairs after `m` are `l`).
   Relative coordinates are relative to the current point; after `z` the current point is the start of the sub-path
   (so a following `m` is relative to that start).
2. Emit, for every segment, in order:
   - `M x,y` for a move; `L x,y` for `l`, `h`, `v` (h and v become `L` with the other coordinate repeated);
   - `C x1,y1 x2,y2 x,y` for `c` and `s`;
   - `A rx,ry rot large sweep x,y` for `a` (radii multiplied by `s`, rotation and the two flags written as integers
     `0`/`1` unchanged; end point transformed like any point).
   - **`z` emits nothing.** The sub-path is not closed explicitly (`fill` closes it implicitly). Example: `clock` third
     sub-path ends 0.024 above its start and the output simply stops at its last `L`.
3. `s` (smooth cubic) with no preceding `c`/`C`/`s`/`S` in the same sub-path (it follows `M`, `m`, `l`, `a`, `h`, `v`,
   `z`, ...): the first control point is the **second** control point of the same segment (`C c2 c2 end`), not the
   current point. Seen in `link-intact`, `timer`, `beaker` (and any `s` after `l`). After a `c`/`s` the first control
   point is the usual reflection of the previous second control point about the current point.
4. Every point `(x, y)` (absolute, in the 8 x 8 system) is written as
   `X = round3((x + tx) * s + ox)`, `Y = round3((y + ty) * s + oy)`; arc radii as `round3(r * s)`. `round3` is rounding to
   three decimals; trailing zeros and a trailing `.` are dropped (`16.5`, `13`, `64.488`).
5. **A negative translate component is not applied** (it is treated as 0): `euro` (`translate(-1)`) is drawn as if it
   had no transform. Only this icon is affected. All positive components are applied before scaling, including the
   `y` ones, and the icon's reserved box is still `8s` x `8s` at `(ox, oy)` (a translated icon may reach `oy + (8+ty)*s`).
6. Output text: `M16.5,64.488 L16.5,67.988 L13,67.988 ...` (`M`/`L`/`C`/`A` letters directly followed by the first
   number, numbers of a point joined by `,`, parts joined by a single space, no trailing space, no `Z`); sub-paths follow
   each other in the same `d` separated by one space (`... L18.88,1114.528 M16.88,1116.828 ...`).
7. Element: `<path d="..." fill="#000"/>`, nothing else (no `transform`, no `class`). `fill` is the text colour (section 5).
   One element per icon, emitted in reading order, immediately before the text element that follows it on the line.

Probe: `TXT-14-icon-all/a-size12` (translate, arcs, `s`), `TXT-14-icon-all/b-default` (default size).

### 1.2 Bundling

Bundle **all 223** icons (decision 1311): the upstream path data totals 36,933 characters (about 37 KB before
compression, less than 15 KB gzipped), so there is no saving in carrying only the 10 observed names, and any IG
could use any other. Keep per icon: name, `d` (verbatim) and the translate pair. The generator in `tools/stdlib/` owns
the file format; this spec only fixes what must be recoverable from it (the `d` string and `tx`, `ty`, with the
negative-translate rule above applied at generation or draw time, as the implementation prefers).

## 2. Token syntax

Inside creole text (every place text is drawn with markup; section 4), after the normal handling of escapes:

| Source | Result |
|---|---|
| `<&name>` | Icon at scale 1 (times the font factor); the 223 names are all `[a-z-]+`; other characters in the name were not probed |
| `<&name*N>` | Icon at scale N; N is digits with an optional `.`: `2`, `2.0`, `.5`, `2.`, `0.5`, `10`, `0` all accepted |
| anything else beginning `<&` | Literal text: `<& plus>`, `<&plus >`, `<&>`, `<&plus*>`, `<&plus*abc>`, `<&plus*-1>`, `<&plus*+2>`, `<&plus*1e1>`, `<&plus*2*3>` |
| `<&PLUS>`, `<&Plus>`, `<&nosuchicon>` | Well-formed token, name unknown: **dropped** (section 6) |
| `~<&plus>` | The tilde is removed and the icon is still drawn: no escape for icons |
| `\<&plus>` | A literal backslash is shown and the icon is drawn |

Probes: `TXT-14-icon-scale/a-multipliers`, `b-invalid-forms`, `TXT-14-icon-unknown/a`, `b`, `c`.

Icons may be combined with every other markup: `<b>`, `<i>`, `<u>`, `<s>`, `//..//`, `**..**`, `<font:..>` leave the
icon unchanged (no bold, no underline, no strike through it; the style applies only to the text runs). Probe
`TXT-14-icon-colour/d-styles`, `TXT-14-icon-creole/c-mixed-styles`.

`data-qualified-name` of an entity declared with an icon in its name (`class "<&plus> Name"`) replaces each of `<`, `&`,
`>` by `.` (`..plus. Name`). `TXT-14-icon-class/b-name`.

## 3. Size, advance and vertical position

Let `f` be the font size in px of the text run the icon is in (after `<size:N>` and skinparam font sizes) and `m` the
multiplier (`1` without `*N`). Then:

- scale `s = f / 12 * m`; the icon box is `w = 8s` wide and `h = 8s` high (`f = 12, m = 1` gives a 1:1 icon: `a-size12`).
  At the default font size 14 the icon is 9.333 x 9.333 (`plus` path from 13 to 22.333 at x origin 12), at 13 it is 8.667,
  at 11 it is 7.333, at 10 it is 6.667, at 15 (creole heading) it is 10.
- **Advance**: `w + 2`. The icon box starts 1 px after the pen and the pen moves `w + 1 + 1`. Adjacent icons are 2 px apart
  (`<&plus><&plus>`: 13..22.333 and 24.333..33.667). The margin does not scale with `m`
  (`<&plus*3>`: box 13..41, next text pen at 42).
- Text after the icon is positioned by its own width, with the spaces as real characters: `<&plus> after` puts `after`
  at `pen + w + 2 + space` (space is 4.43 at 14 px DejaVu-like sans, 3.796 at 12 px, 4.113 at 13 px, i.e. measured like
  any other space). The text before an icon ends at its own width; a space before the icon counts (`before <&plus>`).
  Several spaces after an icon are all kept (`<&plus>  two` is two spaces wide).
- A `0` multiplier gives a zero-size path (a single point) and an advance of `2`.

### 3.1 Vertical rule

Let `d_t` be the descent of the line's text (so the normal line is `a_t + d_t` high, `a_t` the ascent; at 14 px 13.535 and
2.953, scale linearly) and `g = m * f / 4` (the icon's bottom gap: 3.5 at 14 px, `m = 1`).

1. A line that contains **any text run (even spaces)** besides icons: its height is
   `max(T, h + g)` where `T` is the height the same line has without icons (16.488 at 14 px, with the existing
   minimum row height in class bodies, 10, at small sizes: `TXT-14-icon-font-size`). The icon's bottom is `g` above the
   **bottom of the line**; so `oy = lineBottom - g - h`. The text baseline is `lineBottom - d_t`
   (or `lineTop + a_t` when `T` is the larger and a minimum applies; equal in all other cases).
2. A line that contains **only icons** (no text run at all, spaces included): the line is `h` high (the tallest icon)
   and the icon's top is the line top (`oy = lineTop`). No gap. Several icons: each icon's top is the line top.
3. For `m = 1` at 14 px: `T = 16.488 > h + g = 12.833`, so the icon bottom is 3.5 above the line bottom, i.e. 0.547
   above the text baseline; the line is not taller than a plain line. Reading the baseline: `iconBottom = baseline - 0.547`
   (14 px), `-0.508` (13 px), `-0.469` (12 px)... that is `baseline - (g - d_t)`.
   At `m = 2` (`18.667 + 7 = 25.667 > T`) the line grows to 25.667, the icon's top is the line top and the baseline is at
   `lineBottom - 2.953`; at `m = 3` the line is 38.5 high; at `m = 0.5` the icon bottom is 1.75 above the line bottom, which is 1.2
   **below** the baseline.
4. Where the line is taller than a plain one (m >= 2), the extra height is added to the line's container (class
   compartment, note, map row, ...) exactly like a taller line. A map row is `2 + lineHeight + 2` (`k5 => <&plus*2> big`:
   29.667 = 2 + 25.667 + 2 against 20.488 for a plain row).

Measured sweep (`TXT-14-icon-font-size`, `a`..`l`): for every font size 6..28 the icon bottom is exactly `f/4` above
the line bottom (rule 1; sizes 6 and 8 show the minimum row height 10: the plain line is 10 high, the icon bottom 1.5 and
2.0 above 10). Multiplier cases: `TXT-14-icon-scale/a-multipliers`.

## 4. Contexts

The icon follows the font size and colour of the surrounding text; the same 1 px margins and vertical rule apply
everywhere. The table lists where it was verified (all drawn as above; `f` is the run's font size).

| Context | f | Probe |
|---|---|---|
| Class member row, text origin at box x + 6 (+1 for the icon) | 14 | TXT-14-icon-inline, TXT-14-icon-class/a |
| Class name (header), centred as a unit; icon before the name; box widens by `w + 2` + space | 14 | TXT-14-icon-class/b |
| Class stereotype (`<<st <&clock>>>`: `«st`, icon, `»` in sequence) | 12 | TXT-14-icon-class/c |
| Object field row (`f = <&plus> v`: the `=` text stays, icon inline); leading icon `<&clock> g = x` | 14 | TXT-14-icon-object/a |
| Object name (header, `object "<&check> Obj"`) | 14 | same rules as class name; probed in the session, not a stored case |
| Map header (title row, centred), including `text : <&layers> text` | 14 | TXT-14-icon-object/c |
| Map value cell (the corpus form `key => <&plus> value`): text origin = divider + 5, icon at + 1 | 14 | TXT-14-icon-object/b |
| Map key cell: centred in the key column like any key; the icon is part of the centred content | 14 | TXT-14-icon-object/b |
| Map link row `<&layers> k *--> t` (no `=>`): the whole row is one centred item spanning both columns | 14 | TXT-14-icon-object/d |
| JSON key and value | 14 | TXT-14-icon-object/e |
| Title, caption, legend | 14 | TXT-14-icon-furniture/a, b |
| Header, footer (grey `#888`, so the icon is `#888`) | 10 | TXT-14-icon-furniture/a |
| Note (floating and attached) | 13 | TXT-14-icon-furniture/c |
| Relation label (`: <&plus> label`, `(<&plus>)`) | 13 | TXT-14-icon-furniture/d |
| Sequence: participant box name, message label, note, `== divider ==`, `... delay ...` | 14 / 13 / 13 / 13 / 11 | TXT-14-icon-sequence/a, b |
| Sequence group label (`alt [<&plus> cond]`, `else [..]`) | 11 | TXT-14-icon-sequence/c |
| Activity action (several lines, icon at the start of a line or at the end) | 12 | TXT-14-icon-activity/a |
| Activity `if` condition (11), branch label `(<&check> yes)` (11), partition title (14), note (13) | 11-14 | TXT-14-icon-activity/b, c |
| Component, use case, rectangle (multi-line `\n`), node (`[ ... ]` block) | 14 | TXT-14-icon-description/a, b |
| State name, state description line, transition label | 14 / 14 / 13 | TXT-14-icon-description/c |
| Creole table cell (`| <&plus> a | b <&clock> |`), header cell, bullet and numbered list items, heading | 13 / 15 | TXT-14-icon-creole/a, b |
| Mind map node | 14 | TXT-14-icon-mindmap |

Container sizes: nothing special. A class, object, note or box is as wide as the widest line's content plus the usual
padding, where the content width counts every icon as `8s + 2`: in `TXT-14-icon-inline` style class `A` with the line
`<size:28><&plus> big</size>`, the box is 84.702 wide = the line content (1 + 18.667 + 1 + 8.86 space + 43.176 =
72.703) + 12 (6 each side).
Map columns: key column width = widest key content + 10; value column width = widest value content + 10
(`TXT-14-icon-object/b`: 42.798 = 32.798 + 10 for `<&clock> k2`).

Only text is dropped from the tool's text output: an icon has **no `text` element**, so entity labels for the comparator
read without it (`dateEntree TDDUI-x` for `dateEntree => <&plus> TDDUI-x`).

Whitespace next to icons: the oracle writes the space between two icons (or between an icon and the end of a line) as a
separate `text` element holding only spaces (a space in class bodies, `&#160;` runs in creole notes) with no
`textLength`. These carry no visible content and do not change positions (consistent with [defaults.md](defaults.md) section 2: whitespace
between styled runs becomes an empty `text` element); a renderer may omit them if the comparator ignores
whitespace-only text.

## 5. Colour

The icon `fill` is the colour of the text run it is in:

| Situation | Icon fill | Probe |
|---|---|---|
| Default | `#000` (the font colour, here black) | TXT-14-icon-inline |
| `<color:red>` around it | `#F00` | TXT-14-icon-colour/a |
| `<color:#00AA00>` | `#0A0` (colours are normalised like text fill) | TXT-14-icon-colour/a |
| `<font color=red>` | `#F00` | TXT-14-icon-colour/a |
| skinparam font colour of the element (`ClassAttributeFontColor #0000FF`) | `#00F` | TXT-14-icon-colour/b |
| skinparam font colour of another part (`ClassFontColor`: the class name only) | `#000` (member icons unaffected) | TXT-14-icon-colour/e |
| Header and footer text colour | `#888` | TXT-14-icon-furniture/a |
| Inside a `[[url text]]` link | link colour (`#00F`) | TXT-14-icon-colour/c |
| `<color:..>` closed before the icon | default | TXT-14-icon-colour/a |
| `<b>`, `<i>`, `<u>`, `<s>`, `<font:monospaced>` | unchanged; no decoration drawn on the icon | TXT-14-icon-colour/d |

No stroke is used. The text colour is never applied to the icon with `fill-opacity` or any other attribute.

## 6. Unknown and malformed names

| Source | Output | Probe |
|---|---|---|
| `<&nosuchicon> after` | Nothing for the token; the space after it stays: `after` is drawn at pen + one space | TXT-14-icon-unknown/a |
| `a <&nosuch> b` | `a`, then two spaces of gap, then `b` (both spaces kept) | TXT-14-icon-unknown/a |
| `<&nosuchicon>` alone on a line | Empty line (the usual non-breaking-space row) | TXT-14-icon-unknown/a |
| `<&PLUS>`, `<&Plus>` | As unknown: names are case-sensitive, lower case only | TXT-14-icon-unknown/b |
| `<& plus>`, `<&plus >`, `<&>`, `<&plus*>` | Literal text, nothing dropped | TXT-14-icon-unknown/c |

No error, no warning image, no placeholder glyph. An implementation should report an issue (info or warning) for an
unknown name and render as above.

## 7. Open items

- The icon set of the oracle beyond the 223 upstream names is unknown (no listing is possible without opening the
  reference jar). Corpus names are all upstream.
- Strike/underline markup combined with an icon in a class member draws odd decoration segments on that line
  (`--<&plus> x--`); not studied, not in the corpus.
- `<&plus*0>` leaves the text baseline above the (degenerate) icon point; kept only as a negative case.
- Whether `euro`'s dropped translate is a general "negative translate is dropped" rule or specific to a single-number
  translate is not distinguishable with one icon (section 1.1, point 5).

## 8. Corpus

587 uses, 10 distinct names, 39 files. Counts: `plus` 111, `text` 96, `layers` 94, `list` 68, `ellipses` 60,
`person` 46, `link-intact` 44, `calendar` 34, `check` 28, `clock` 6. No multipliers, colours or sizes: every use is a
plain `<&name>` at the default 14 px, in these forms:

- map value `key => <&plus> value`, `key => item.item <&plus> value` (text before the icon): 25 `ansforge` files;
- map title `map "<&layers> text"` and `map "Name : <&layers> text"`: 5 files;
- map key rows with a link `<&layers> text *--> target`: 3 files;
- class member `|_ name 0..1 <&icon>` after the text, in 12 `IHE` files (`pharm-mm`, `pharm-mpd`, `pharm-medo`,
  `pharm-meow`), which use `!includeurl`: the oracle returns an error for them and they already pass.

Files that fail T1 today **only or partly because of icons** (from `testdata/corpus/baseline/scorecard.json` and
`org.hl7.fhir.uml.conformance/target/conformance/diff/corpus-object/ansforge/IG-fhir-medicosocial-transfert-donnees-dui/input/images-source/`):
27 files, all under `ansforge/IG-fhir-medicosocial-transfert-donnees-dui/input/images-source/`, all T0 pass, T1 fail, T2 pass:
`mapping_TDDUI` + `TaskTransportProfessionnel`, `TaskBilan`, `PractitionerRole`, `ObservationPeriodeScolaire`,
`SlotPresenceAbsence`, `EncounterSejour`, `GoalAttente`, `TaskAction`, `Organization`, `QuestionnaireResponse`, `Patient`,
`RelatedPersonContact`, `ObservationRepas`, `GoalProjetVie`, `EncounterEvenement`, `Practitioner`, `TaskPrestation`,
`TaskMoyenRessource`, `ServiceRequestDemandeOrientation`, `CarePlanProjetPerso`, `TaskTransportUsager`,
`BasicDroitDecision`, `ConsentAccord`, `ServiceRequestBesoin`, `TaskTransport`, `PatientINS`, `GoalObjectif`
(each `.plantuml`).

The T1 issues in all 27 are the same two: `text unexpected: <&icon>` (we draw the token as text) and `fill colour missing:
#000000` (the icon path), plus the `object missing/unexpected` pairs caused by the token inside the entity label. Two files
also fail on another cause that is not an icon: `mapping_TDDUIOrganization` and `mapping_TDDUIEncounterSejour` use the map
colour spec `#back:LightGoldenRodYellow;header:Gold` / `#back:AliceBlue;header:LightSkyBlue`, and the diff shows the
header and body fill colours missing (`fill colour missing: #fafad2, #ffd700` and `#87cefa, #f0f8ff` ...) with our
`#f1f1f1` unexpected. Fixing the icons alone moves 25 of the 27 files to T1; the other two need the `back:`/`header:`
map colour form (OBJ area, not covered here).

Implementation checklist for T1: draw the icon as a path (fill = text colour, black here), emit no `text` for the token,
and keep the entity label text without the token. Positions matter at T2/T3: use the geometry of sections 2-3 and
the map column rules of section 4.
