# Default look of the oracle

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout, SANDBOX
profile, SVG without metadata, macOS, Java 21, 1,447 fonts; see each `oracle.json`). Written for
WP-0.7. This describes what the output looks like, not how it is produced. Every number cites the
probe case it was read from, as `DEF-nn/image` under `testdata/features/defaults/`; the source is
`<case>/case.puml` and the output `<case>/official/<image>.svg`.

Conventions: lengths are SVG user units (px). "FE2" means fill `#E2E2F0`. "S05" means
`stroke:#181818;stroke-width:0.5`. Coordinates are absolute. "Text width" is the `textLength`
the oracle writes (see section 2). Numbers are given to three decimals where the output has them.
Formulas below were fitted to the probes named; where a formula was checked on few probes it says so.

Related: [oracle-svg-structure.md](oracle-svg-structure.md) (markers, primitives).

## 1. Palette and stroke defaults (all families)

| Item | Value | Source |
|---|---|---|
| Page background | `#FFFFFF`, in root `style` (`background:#FFFFFF;`); no background `rect` in sequence/class output | DEF-01/a |
| Text colour | `#000` (attribute `fill="#000"`; omitted by none, written on every `text`) | DEF-01/a |
| Line / outline colour | `#181818` | DEF-01/a |
| Participant / entity fill | sequence participant `#E2E2F0`; class, component, state, activity node `#F1F1F1` | DEF-01/a, DEF-14/a, DEF-15/a |
| Note fill | `#FEFFDD`, outline S05 | DEF-05/a |
| Outline width | 0.5 for boxes, lifelines, notes, class/component/state/activity nodes; 1 for message shafts, class/state/activity links, activation bars, class icons; 1.5 for mindmap/WBS boxes, group frames, class packages, swimlane lines | all |
| Corner radius | 2.5 (participant, class, component, activation none); 12.5 (state, activity action, mindmap); 7.5 legend; `skinparam roundCorner 15` gives `rx=ry=7.5` on participants (half the value) | DEF-01/a, DEF-16/a, DEF-17/a, DEF-08/a, DEF-20/c |
| Gradients | none by default; no `defs` content | DEF-01/a |
| Shadows | none by default. `skinparam shadowing true` adds one `filter` to `defs` (Gaussian blur stdDeviation 2, colour matrix alpha 0.4, offset dx=4 dy=4, blend) and `filter="url(#id)"` on participant boxes and note bodies; the id is random | DEF-10/a |
| Root element | `data-diagram-type`, `preserveAspectRatio="none"`, `contentStyleType="text/css"`; content in `<g font-family="sans-serif" lengthAdjust="spacing">` | DEF-01/a |

Link styling (`[[url{tip} text]]`): the text is wrapped in `<a target="_top" href xlink:href xlink:type="simple" xlink:actuate="onRequest" xlink:show="new" title xlink:title>`; the linked text is `fill="#00F"` with `text-decoration="underline"` (the colour is not the default text colour; no other change). Tip is the `{...}` text, else the URL. A link that is a whole participant name keeps the box and links only its text (head and tail). The lifeline `title` of a linked participant contains a mangled form of the whole source label. DEF-09/a, DEF-05/b.

## 2. Fonts and text measurement

- Default family: the group attribute `font-family="sans-serif"`. A `text` carries its own `font-family` only when it differs (`monospace` for `""x""`, a named font from `skinparam defaultFontName`, even a font that does not exist). DEF-01/a, DEF-13/a, b, e, g.
- Default sizes (px): participant and actor name 14; message label 13; note 13; group keyword 13 bold; group secondary label `[..]` 11 bold; divider text 13 bold; delay text 11; `ref` body 12; autonumber 13 bold; title 14 bold; legend 14; caption 14; header and footer 10 in `#888`; class/state/component/usecase names 14, link labels 13, class stereotype 12 italic; new-style activity action 12, decision label 11, partition name 14, swimlane name 18; mindmap 14; WBS 12. DEF-01/a, DEF-06/a, DEF-07/a, DEF-08/a, DEF-14/b, DEF-17/a, b, DEF-18/a, c.
- Weights and styles: bold `font-weight="700"`, italic `font-style="italic"`, underline/strike/wave `text-decoration` = `underline` / `line-through` / `wavy underline`; `<back:c>` text gets `filter="url(#id)"`; `<size:n>` changes `font-size`; `<color:c>` changes `fill`; whitespace between styled runs becomes an empty `text` element. DEF-03/c, DEF-13/g.
- A run of text is one `text` element with `x` (left edge, baseline `y`) and `textLength` (width measured by the oracle at write time). **`textLength` is omitted when the run is a single character** (`A`, `m`, `x`). DEF-01/a (compare `Alice`), DEF-06/a.
- Widths are additive over characters (no kerning) and linear in font size: width("Alice", 14) = 32.724 equals the sum of its glyph widths from the 13 px table scaled by 14/13. Checked on DEF-01/a against DEF-11/a-regular-13.
- Width per character at 13 px (width of ten repeats / 10), regular face on the probe machine: DEF-11/a-regular-13.

  `a 7.179  b 8.182  c 6.659  d 8.182  e 7.243  f 4.780  g 8.106  h 8.068  i 3.758  j 3.955  k 7.598  l 3.758  m 12.137  n 8.068  o 7.985  p 8.182  q 8.182  r 5.319  s 6.627  t 4.862  u 8.068  v 6.728  w 10.017  x 7.973  y 6.792  z 7.452`

  `A 8.969  B 7.478  C 8.995  D 9.737  E 7.046  F 6.970  G 9.394  H 9.553  I 3.745  J 4.043  K 8.487  L 6.932  M 11.197  N 9.604  O 10.099  P 7.186  Q 10.099  R 8.220  S 7.002  T 8.220  U 9.007  V 8.500  W 11.121  X 8.138  Y 8.100  Z 7.858`

  `0-9 8.220 (all digits)  . , ; : ! 4.113  ? 5.484  ' 2.977  ( ) 4.228  @ 11.159  $ 8.220  % 8.690  ^ 8.220  & 9.064  + 10.334  # 8.221  = 10.334  | 4.856  " 4.856  space 4.114`

  (last four from DEF-12/a). Bold face (DEF-11/b): letters about 3-8 % wider, digits 8.576, `.` `,` `:` `;` 3.212, `!` 4.075, `?` 6.462. Italic equals regular for letters and digits (DEF-11/c). Monospace: every character 7.827 at 13 px, 0.602 em (DEF-11/d). Characters outside Latin (CJK, em dash, ellipsis, arrows) measure 1 em (13.0) in DEF-12/a.
- **Width depends on the font name.** `skinparam defaultFontName Arial` gives "Alice" 30.345 (default 32.724) and shortens boxes; `Courier` 42.144; an unknown name measures like the default. Box heights change too: head height 30.099 with Arial, 30.297 with Courier, 30.488 default. The numbers in this document are for the default sans-serif on the probe machine and are machine-dependent. DEF-13/a, b, e.
- Line height at 14 px = 16.488, at 13 px = 15.311 (head height 30.488 = 16.488 + 2*7; message pitch 29.311 = 15.311 + 14), at 20 px = 23.555 (head 37.555), at 10 px = 11.777 (head 25.777). DEF-13/c, d, DEF-03/a.
- Font skinparams: `defaultFontSize` scales all text including notes and messages (DEF-13/c); `ParticipantFontSize` and `noteFontSize` act (DEF-13/d, DEF-20/b); `ArrowFontSize` acts on messages (A-B spacing grows, DEF-20/a); `sequenceMessageFontSize` is silently ignored (no effect, DEF-13/d, DEF-20/d); `defaultFontColor` recolours every text, a more specific `...FontColor` wins (DEF-13/f).

## 3. Canvas

- Content starts at x=10, y=10 (margin 10) in sequence diagrams. Class, description and state diagrams start at 6 (class, DEF-08/c, DEF-14/a) and add their own padding; activity/mindmap/WBS start at 10 or 20 (DEF-17, DEF-18).
- Sequence width = floor(maxX + 10) + 1, where maxX is the right edge of the right-most drawn shape or text. Height = floor(maxY + 10) + 1, plus one more when the lowest drawn thing is a participant box rather than a lifeline end. Fits all of DEF-01/a-d, DEF-02/a-c, DEF-03/a (checked on 20+ probes; notes, groups and right-hand self-messages reserve extra space on the right, see sections 4.6, 4.9).
- Width and height are written as `NNNpx` integers in `width`, `height`, `style` and `viewBox`. DEF-01/a.
- Title, header, footer, caption, legend: section 5.

## 4. Sequence diagrams

### 4.1 Participant heads and tails

- Head box (participant): `rect` height = text height + 14 (30.488 for one 14 px line), width = text width + 14; text starts 7 right of the box and its baseline 20.535 below the top (one line). Box top y=10 for the tallest head; all heads share one bottom edge (shorter heads are lowered). DEF-01/a, DEF-02/b.
- Multi-line name (`participant X [ ... ]`, `\n`): lines centred, line pitch 16.488; box 46.977 high for two lines. DEF-02/b.
- Tail (footbox): the same box and text at the lifeline end; present by default, absent with `hide footbox` (then the canvas ends 10+1 below the lifeline). DEF-01/a, b.
- Stereotype `<<svc>>`: extra first line, italic, in guillemets, 14 px, centred; box is two lines high. DEF-02/c.
- Colour `#pink`: named colours become `#FFC0CB`; `#lightblue` `#ADD8E6`; `#red` `#F00`; `#lightgreen` `#90EE90`; `#aqua` `#0FF`; `#lightyellow` `#FFFFE0`. Short hex form is written when possible. DEF-02/c, DEF-04/c, DEF-05/a.
- Other shapes (all fill FE2, S05, centre line at the lifeline x; head and tail identical): DEF-02/a.
  - actor: head circle r=8 at top, stick body path (vertical 27 long, arms 26 wide, legs 15 down and 13 out); name below, 14 px; overall 69 high.
  - boundary: horizontal bar path 17 long plus vertical bar 24, circle r=12 to its right.
  - control: circle r=12 with a small arrowed polygon on top; entity: circle r=12 with a 24 wide line under it.
  - database: cylinder path, 36 wide, 46 high body, second arc 20 below the top (stroke-only).
  - collections: two offset rect copies (offset 4,4), 30.317 wide.
  - queue: rounded-end tube path, end arc 5 wide, second arc stroke-only.
  Names under or beside the glyph are not boxed.
- Gap between neighbouring heads: at least 10 between boxes (DEF-01/c: 56.724 to 66.724); more when a message label needs it (4.3). Heads x positions are fractional.

### 4.2 Lifelines

- A lifeline is `participant-lifeline`: a transparent `rect` (8 wide, fill `#000`, `fill-opacity="0"`, centred on the line) plus a `line` `stroke:#181818;stroke-width:0.5;stroke-dasharray:5,5`. It starts 1 below the head (41.488) and ends where the tail box starts. DEF-01/a.
- Distance from head to first message line: 29.311 with a 13 px label, 14 with none. Last message line to lifeline end: 18. DEF-01/a, c.
- Delay (`...`): the lifeline is cut into segments; the gap is drawn as `stroke-dasharray:1,4`, 28 high with no text, 41 with delay text (11 px, centred). Dashed segments around it keep 5,5. DEF-07/a.

### 4.3 Messages

- Shaft: `line`, `stroke:#181818;stroke-width:1`. Dotted (`--`): add `stroke-dasharray:2,2`. Shaft runs from the source lifeline x to 6 short of the target lifeline x (4 short for open heads: it ends at the head base). DEF-03/a.
- Filled head (`->`): `polygon` of four points (0,-4), (10,0), (0,+4), (4,0) relative to its left end, i.e. a 10 long, 8 wide arrowhead with a 4 deep notch; fill `#181818`, `stroke:#181818;stroke-width:1;stroke-linejoin:miter;stroke-miterlimit:10`. The tip is 2 short of the lifeline centre (or 2 short of the activation bar edge). DEF-01/a, DEF-03/a.
- Thin head (`->>`): two `line`s from the tip, 10 back and 4 off axis each side, stroke 1; the shaft extends 1 beyond the tip. DEF-03/a.
- Half heads (`-\`, `-/`): a three point polygon: upper = (0,-4), (10,0), (0,0); lower = (0,0), (10,0), (0,+4), relative to its left end. DEF-03/a.
- Lost (`->x`): two crossing `line`s, stroke-width 2, 10 square, ending 5 before the lifeline centre; shaft ends at the cross. Circle (`->o`): `ellipse` r=4, fill `#000`, stroke `#181818` width 1.5, plus the filled head 4 further in. DEF-03/a.
- Bidirectional (`<->`): two filled heads. Reversed (`<-`): the head at the left end, tip 2 right of the lifeline of the target, shaft starts 4 after the tip. DEF-03/a.
- Label: `text` 13 px, starting 7 right of the left lifeline (the arrow's left end for a reversed arrow: 12 right of the left tip, i.e. 12 after the lifeline), baseline 4.742 above the shaft. Multi-line labels stack at 15.311, the shaft sits below the last line. DEF-03/a, c.
- Label width drives participant spacing: distance between the two lifelines (adjacent participants) = widest label + 24 (7 before, 17 after), if that exceeds the head-based minimum. Over several participants the label may span them (A->C with a 223.406 label: lifelines 241.405 apart, DEF-19/a). DEF-01/a (30.812+24 = 54.811), DEF-03/c (widest label 122.205, lifelines 146.205 apart), DEF-19/a.
- Pitch between consecutive messages: label height + 14 (labelled one-liner 29.311; unlabelled 14; two-line 44.622). DEF-03/c, DEF-19/f.
- Self message (`A -> A`): three `line`s: out 42 to the right of the lifeline, down 13, back to 1 right of the lifeline, plus the head on the return; label above the first line; pitch is the normal pitch + 13. The loop is a fixed 42 wide; a longer label overhangs it and widens the canvas to label end + 17 when the participant is the right-most (DEF-19/b: width 288 for a label ending at 270.27). DEF-03/a, DEF-19/b, f.
- Incoming/outgoing `[->`, `->]`: shaft runs to the canvas margin (x=10) or to the right by a fixed stub; labels as above. Short `->?`: stub of 51. DEF-03/b.
- Arrow colour `-[#red]>`: shaft, polygon fill and polygon stroke all `#F00`; text unchanged. `-[bold]>` and `-[dashed]>`: bold has **no visible effect** (stroke 1); dashed gives `2,2`. The documentation does not mention `[bold]` either. DEF-03/a.
- Return (`return x`): dotted message back to the activation's caller, same geometry. DEF-03/d.
- Autonumber: the number is a separate bold `text` (13 px) at the usual label position, and the label starts after it with a gap (single-digit number: label x 41.405 instead of 28.83); the arrow is as before. DEF-07/c.

### 4.4 Activation bars

- `rect` 10 wide, `fill="#FFF"`, stroke S1 (width 1), centred on the lifeline; nested bars shifted 5 right per level. Starts at the activating message's shaft y, ends at the deactivating message's y; minimum height 14 (activate then deactivate on adjacent lines). `activate B #lightgreen` sets fill `#90EE90`. A message to an activated lifeline ends 2 left of the bar edge (tip) so it points at the bar. DEF-04/a, c.
- `destroy`: two crossing `line`s 18 square, `stroke:#A80036;stroke-width:2` (the old palette red; not `#181818`). DEF-04/b.
- `create`: the created participant's head sits on the creating message's line instead of at the top. DEF-04/b.

### 4.5 Notes

- Body `path` (folded corner, 10): M x,y L x,y+h L x+w,y+h L x+w,y+10 L x+w-10,y L x,y; second small `path` for the fold; both fill `#FEFFDD`, stroke S05. Text starts 6 right of the box, baseline = top + 17.568 (one line), 15.311 line pitch. DEF-05/a.
- Width = ceil(text width + 20); height = floor(text height + 10) (25 for one line, 40 for two). DEF-05/a.
- Position: `note over X` centred on the lifeline; `note left of X` ends about 5-6 left of the lifeline; `note right of X` starts 5 right of the lifeline (lifeline + 5 exactly). A left note on the left-most participant starts at x=15 and the participants shift right. Pitch: the next message line is 10.3 after the note bottom; consecutive notes 10.31 apart. A note on the right-most participant reserves 6 more than the margin (canvas = note right + 16). DEF-05/a, DEF-19/c, d, g.
- `hnote`: hexagon `polygon`, 10 slants, text 12 right of the left tip. `rnote`: plain `rect` (no fold), text 4 right, size = text + 8 (width 32, height 23). Fill `#FEFFDD`, S05. `note across`: spans all participants. DEF-05/a.
- Note colour `#aqua`: fill `#0FF`. Multi-line `end note`: lines left aligned. DEF-05/a.

### 4.6 Groups (alt, opt, loop, group, par, break, critical, ref)

- Frame: `rect` `fill="none"`, `stroke:#000;stroke-width:1.5`; note this is black (`#000`), not `#181818`. Starts 3 right of the margin (x=13) and encloses the messages with 16 left padding: the left-most lifeline moves right to frame+16 (29 for one level), nesting adds 19 per level for the inner frame, +16 for the lifeline. DEF-06/a, b.
- Tab: `path` pentagon (left edge, 17.31 high, 10 corner cut at the lower right), `fill="#EEE"`, stroke `#000` 1.5. Keyword text bold 13, 15 right of the frame; tab width = keyword width + 45 for keyword-only tabs (alt 62.139, opt 67.185, loop 74.447, par 67.166, break 83.010, critical 90.341); for `group My group` the tab was 112.888 for a 63.604 text (+49.284; the reason is not visible in the output). Secondary label `[cond]`: bold 11 px, 15 after the tab. DEF-06/a, i.
- Else separator: `line` over the full frame width, `stroke:#000;stroke-width:1;stroke-dasharray:2,2`; the else condition text is bold 11 px, 5 right of the frame. DEF-06/a.
- Vertical: the frame top is 12 below the previous message line; first inner message 14.6 below the tab bottom (31.3 from frame top to message line with label); frame bottom 8.9 below the last inner message line (plus 9 at `else`); next element 18 below frame bottom. DEF-06/a.
- `ref over`: `rect` frame `fill="none"` stroke 1.5, tab `path` with stroke-width 2 and `#EEE` fill, text `ref` bold 13, body text 12 px under the tab. DEF-06/b.
- Frame width: widest of its content incl. tab; minimum includes the tab plus label. DEF-06/a.

### 4.7 Dividers, spacing, boxes

- Divider (`== t ==`): a full-width double line (two `line`s 3 apart, stroke `#000` 1) over a `rect` 3 high (`fill=#EEE`, `stroke:#EEE`), with a centred `rect` (`fill="#EEE"`, stroke `#000` width 2, 23.311 high) holding bold 13 px text starting 6 right of the box. Total height about 30. DEF-07/a.
- `|||` and `||45||`: pitch between the surrounding labelled messages is 54.31 for `|||` (29.31 + 25) and 74.31 for `||45||` (29.31 + 45). DEF-07/a (m4 to m5, m5 to m6). DEF-07/a.
- Box (`box "T" #c`): `rect` `fill` as given (default `#DDD`), stroke S05, starts 6 right of the margin (x=16, y=11), 7 around its participants; title bold 13 centred at the top; heads inside move down by 25 (head top y=35). DEF-07/b, DEF-19/j.

## 5. Furniture (all families)

Positions measured on sequence (DEF-08/a, b, DEF-19/h) and class (DEF-08/c).

- Header and footer: 10 px, `fill="#888"`, no weight; header baseline y=14.668 (sequence; 9.668 in class); header default alignment right (right edge 119.58 when canvas 126), footer centred; `left`/`right`/`center` prefixes move them to x=5 (left, DEF-08/b) or the right margin. Header and footer groups are `g class="header"` / `"footer"`.
- Title: bold 14 px, black, centred over the content, `g class="title"`. Baseline y=28.535 when alone in a sequence diagram; content then starts at head top 47.488 (title block = 5 + 16.488 + 5, then 11). With a header the title baseline is 41.313 (header text first). Left padding is 15; canvas width at least title width + 30 (title "Only a title" 79.55 gives 111 px with a 23.659 wide head). Multi-line title: 16.488 pitch, lines centred; `<b>` inside a bold title splits into runs. DEF-19/h, DEF-08/a, b.
- Caption: 14 px, black, centred, below the legend, `g class="caption"`. DEF-08/a.
- Legend: `rect` `fill="#DDD"`, `stroke:#000;stroke-width:1`, `rx=ry=7.5`, text 14 px starting 5 right of the box, box padding about 5 around text (height = lines*16.488 + 10); centred by default, `legend left` moves it to x=20.456 in a 114 wide canvas; sits below the diagram body, above caption and footer. DEF-08/a, b, c.
- Order top to bottom: header, title, diagram, legend, caption, footer. DEF-08/a. With only a footer below the diagram (no legend or caption) its top is 5 above the unrounded body bottom, not 13 below the legend position (corpus hl7ch epd-*, decision 0050). `skinparam dpi D` multiplies the whole drawing by D/96 on top of `scale` (decision 0050). `scale 2/3` is a ratio and means the factor 0.6667: text of 14 px is drawn at 9.333 and the canvas is two thirds of the unscaled one (743.333 x 897.333; corpus `HL7/fhir-registry-protocols-ig` journeymap, a description diagram). Applied in every family through the common commands (decision 1326). The factor of `scale N width` / `height` / `W*H` / `max`, its cap of 4, the natural size it divides by and what a scaled drawing looks like: [scale.md](scale.md) (decision 1350).

## 6. Class diagrams (brief)

- Canvas margin 6; entity `rect` `fill="#F1F1F1"` S05 `rx=ry=2.5`; header section 32 high (one line with icon) with a 1 px inset divider `line` (S05) under it; then a fields compartment and a methods compartment, each divider drawn even when empty (empty compartment 8 high, the box then 48 high). DEF-14/a, b.
- Header: circle icon r=11 (`fill` by kind, stroke S1) at 15 from the box left, 16 from the top; class name starts 14 after the icon centre + 11... class name text at box x + 29 (no stereotype), centred in the remaining width. Kind colours: class `#ADD1B2`, interface `#B4A7E5`, abstract class `#A9DCDF`, enum `#EB937F`, annotation `#E3664A`. Glyph is a filled black `path`. Abstract and interface names are italic. DEF-14/b.
- Stereotype `<<s>>`: first header line, 12 px italic, guillemets; box 56.621 high. DEF-14/b.
- Members: 14 px, text at box x + 20; visibility icons at box x + 11: public field = ring r=3 `fill=none` stroke `#038048`; private field = 6 px square `fill=none` stroke `#C82930`; protected = diamond `#B38D22`; package = triangle `#1963A0`; methods same shapes with fill `#84BE84`, `#F24D5C` etc. Line pitch 16.488. Static = underlined, abstract = italic. Each member group has `data-visibility-modifier`. DEF-14/a.
- `hide empty members`: compartments removed, box 32 high. DEF-14/e.
- Relations: line `path` of cubic Beziers, stroke S1, `fill=none`; dotted `stroke-dasharray:7,7`. Heads: inheritance = hollow triangle `polygon` 12 wide 18 long, fill none stroke `#181818` 1; composition = filled diamond 8 wide 12 long (`#181818`); aggregation = hollow diamond; association/dependency arrow = filled four point arrow head 8 wide 9 long (`dependency` `data-link-type` for plain arrows); realization = dashed with hollow triangle. Label 13 px, 2 right of the line; multiplicities 13 px near the ends. DEF-14/c.
- Package cluster: `path` with rounded tab (r 3.75), `fill="none"`, `stroke:#000;stroke-width:1.5`, name bold 14 in the tab (tab 21.5 high), cluster padding about 16. DEF-14/d.
- Note: same shape and colour as the sequence note, 13 px, with a connector (dashed) to the entity; the note is an entity `GMNn`. DEF-14/d.

## 7. Component, deployment, use case, state, activity, mindmap (brief)

- Description diagrams (DEF-15): shapes use fill `#F1F1F1`, S05 unless noted. Component: `rect` rx 2.5 plus two small plug rects at the upper right (15x10 and two 4x2); label 14 px. Interface: ellipse r=8. Node: 3D box polygon with 10 deep corner cut and two accent lines. Database: cylinder (rx 24, ellipse 10 high). Cloud: Bezier outline. Folder, package: tab path (r 3.75, tab 21.5 wide fixed + text), tab line, text 14 (bold for package). Frame: rect with corner tab. Artifact: rect with page icon polygon. Queue: horizontal tube. Storage: rect with `rx=ry=35`. Rectangle: rect. Actor: same stick figure as sequence. Use case: ellipse with 14.659 vertical radius, label centred. Clusters (`rectangle Sys {}`): `rect` `fill="none"`, stroke S1 (width 1), bold 14 title; node/database clusters use their shape outline with stroke 1. DEF-15/a, b, c.
- Links: Bezier `path` stroke S1; dotted `7,7`; arrow head filled four point polygon 8 wide 9 long; label 13 px. DEF-15/a.
- State (DEF-16/a): rounded `rect` `rx=ry=12.5` `#F1F1F1` S05 with a divider under the name; initial state ellipse r=10 `fill=#222`; final = outer ring r=11 stroke `#222`, inner disc r=6 `#222`; choice = diamond 24 wide `#F1F1F1`; fork bar = `rect` 80x8 `fill="#555"`, no stroke. Composite state: header section with a path of two 12.5 arcs on top, a body outline rect. Note as in section 6.
- Activity, new style (DEF-17/a): action = rounded `rect` rx 12.5 `#F1F1F1` S05, 12 px text, 10 padding left, height 34.133; decision = diamond 24 wide `#F1F1F1` S05 with 11 px label above it; branch labels 11 px; start disc r=10 `#222`; stop = ring r=11 + disc r=6; fork/join bar = `rect` 6 high `fill=#555`, stroke `#555`, rx 2.5; flow = `line` S1 with a four point arrowhead polygon; partition = `rect` `fill=none` stroke `#000` 1.5 with tab path and 14 px name; swimlanes = vertical `line` stroke `#000` 1.5, names 18 px. Note as in section 6. No object markers.
- Mindmap (DEF-18/a, b): node `rect` `rx=ry=12.5`, `#F1F1F1`, stroke `#181818` 1.5, text 14 px, 10 padding left, height 36.488; connectors Bezier `path` S1 with 10 straight ends; boxless nodes (`_`) are text only. WBS: square `rect` (no radius) `#F1F1F1` stroke 1.5, 12 px text, 34.133 high, tree lines stroke 1.5.

## 8. Observed against documented

| Topic | Documentation | Observed |
|---|---|---|
| `-[bold]>` arrow | not documented (docs mention only colour and the arrow variants) | no effect; the shaft stays 1 wide (DEF-03/a) |
| `sequenceMessageFontSize` | not a documented name (docs name `ParticipantFontSize`, `ActorFontSize`, `ArrowFontSize`) | accepted and ignored; `ArrowFontSize` works (DEF-13/d, DEF-20/a, d) |
| Default palette | older documentation images show yellow participants with dark red lines | participants `#E2E2F0`, lines `#181818`; only the destroy cross keeps the old `#A80036` (DEF-04/b) |
| Unknown font name | falls back silently | measured as the default font but written as `font-family` (DEF-13/e) |
| Group `title [label]` | "text shown in the header, secondary label in brackets" | matches; tab width rule differs for `group` (section 4.6) |
| Corner radius skinparam `roundCorner N` | radius N | `rx=ry=N/2` (DEF-20/c) |

## 9. Gaps

Not measured: sequence `autoactivate`, `newpage`, teoz mode, `skinparam style strictuml`, `actorStyle`, `maxMessageSize` wrapping, `sequenceMessageAlign`, `responseMessageBelowArrow`, `lifelineStrategy`, boxPadding/participantPadding values, stereotype spots, `hide unlinked`, object diagrams, JSON/YAML/SALT, handwritten, monochrome, themes, image sprites and openiconic, Creole tables and lists, the class diagram sizing rules in detail (compartment padding, arrow label offsets), dependence of layout (positions) on the Smetana engine (see the graph-layout spec). Font widths are for the probe machine's sans-serif; a different JVM font mapping gives other `textLength` values, so implementations should treat the table above as one calibration point, not as a constant.

## 10. `wrapWidth` and `maxMessageSize` in the graph families (TXT-18-wrap-width-graph; 2026-12-03)

Probed on rectangle, usecase, actor, package, component, note, link label, class and state; blocks `w1-a` to `w2-h`.

- **`skinparam wrapWidth N` with N > 0 changes how text is written, even when nothing wraps**: each line of a label is written
  **word by word**: one `text` per word at 14 px (13 for notes and link labels), and between two words a one-character text
  item holding a no-break space (U+00A0) placed at the end of the previous word plus the gap (w1-a: `Alpha` at x 18.5, the gap
  at 57.438, `beta` at 61.867, the gap at 91.446, `gamma` at 95.876). Without the skinparam the same label is one `text`
  (`Alpha beta gamma`, w1-b). `wrapWidth 0` is as no skinparam (w2-h).
- Applies to: the labels of `rectangle`, `usecase`, `actor`, `component`, class names and members (also under `allowmixing`),
  package/cluster titles, note bodies and link labels, state names and the labels of an activity action. **Not** to a
  stereotype line (`«ster otype»` stays one 12 px text, w2-b), nor to `title`, `header`, `footer`, `caption` and `legend`
  (w2-a: `Delta epsilon`, `Alpha beta gamma`, `Zeta eta` each one text, 10 px for header/footer).
- Wrapping is greedy by measured width: a word moves to the next line when the line, a space and the word exceed N
  (w1-f with N 100: `aaaa bbbb` / `cccc dddd` / `eeee ffff gggg` / `hhhh iiii`; w1-c with N 60: a five-word label becomes five
  lines of one or two words). A word longer than N stays whole on its own line (w1-g, `Supercalifragilistic`). The lines are
  centred in the box with the 16.488 line step (14 px; 15.31 for 13 px text); the box width follows the widest line.
- An explicit `\n` still breaks, and creole inside a label survives (w1-d, w2-g).
- **`skinparam maxMessageSize N` does the same for link labels only** in the description family (w2-c: `label one two`
  word by word at 13 px; the node names stay one text). The bundled ArchiMate library sets `maxMessageSize 150`, so every
  link label of an ArchiMate diagram is word by word (description.md 15.2; corpus `overall-process`).
- Corpus files: `layers` (two files), `ehds-actors-usecases` and the four duplicates of it use `wrapWidth` (T1 text differs);
  `overall-process` uses the library (all 40 texts at 9.6 = 12 x 0.8 under `scale 0.8`, 14 of them NBSP runs).
