# Sequence diagrams: observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-1.7. This
describes what the output looks like and what input the oracle accepts, not how it is produced.
Clean-room: every statement comes from probes we wrote (`testdata/features/sequence/`), from the corpus,
and from the public language documentation used only as a list of feature names.

Related: [defaults.md](defaults.md) (palette, fonts, widths, canvas), [oracle-svg-structure.md](oracle-svg-structure.md)
(markers). Numbers already settled in defaults.md are repeated only where this document adds a condition
or a correction. Corrections to defaults.md found while writing this spec are listed in section 13.

## 0. Conventions

- Lengths are SVG user units, absolute, as in the oracle output. "Lifeline x" is the x of the dashed line
  (the centre of the head box). `M` is the y of a message shaft. `Mp` is the `M` of the previous message.
  `w` is a measured text width (the oracle's `textLength`); `wB13` is the width in bold 13 px.
- A probe is cited as `SEQ-nn/image`: folder `testdata/features/sequence/SEQ-nn-<slug>/`, source `case.puml`
  (one `@startuml <image>` block per variant), output `official/<image>.svg`. A block the oracle rejects has
  no SVG; `official/oracle.json` lists the error. Those blocks are deliberate cases: our parser must fail on
  them too. Case folders are indexed in section 15.
- "Exact" means every probe checked agrees to within 0.01. Other fits state a residual.
- Numbers that depend on text width are for the probe machine's sans-serif (defaults.md section 2).
- Line heights: 13 px line `L13` = 15.311; 14 px line = 16.488; 12 px line = 14.133; 11 px line = 12.96.
- `headBottom` = 40.488 for a one line plain participant (heads of other kinds: section 2.2).

## 1. Source recognition and errors

### 1.1 General rules

- Keywords are case-insensitive (`Alt` / `End`, SEQ-19/z). Participant names are case-sensitive (SEQ-04/i).
- One statement per line, except bodies between `[` and `]` (SEQ-06) and `note ... end note` / `ref ... end ref` blocks.
- A label starts after the first `:`; later colons belong to the label (`A -> B : x : y` shows `x : y`, SEQ-07/h).
  An empty label equals no label (SEQ-07/k). Spaces around arrows and colons are optional (SEQ-07/b).
- `\n` inside a label, note, divider, delay, group title or participant name is a line break
  (SEQ-07/l, SEQ-21/p, SEQ-25/h, SEQ-01/e). Label text is Creole (bold, italic, links, lists).
- Arrow length is irrelevant: `->`, `--->` draw the same; two or more dashes make the shaft dotted (SEQ-07/m).
- Colours are `#name` or `#rgb` / `#rrggbb`. They are written in the shortest hex form (`red` becomes `#F00`,
  `lightblue` `#ADD8E6`, `pink` `#FFC0CB`, `orange` `#F80`, `lightgreen` `#90EE90`, `Crimson` `#DC143C`).
  An unknown name is the error `No such color` (SEQ-05/j).

### 1.2 Which kind of diagram it is

The input carries no kind marker (the corpus uses `@startuml`). The oracle decides from the statements:

| Source | Result | Probe |
|---|---|---|
| Only message lines between words of letters, digits, `_`, `.` or non-ASCII letters (`Äpfel`, `1`, `my_a`, `a.b`) | sequence | SEQ-04/e, g, q, s |
| `my-a -> my-b` (hyphen in an unquoted name) | CLASS diagram, no error | SEQ-04/h, r |
| `Svc:One -> Svc:Two` (colon in an unquoted name) | STATE diagram | SEQ-04/d |
| The same names in double quotes | sequence | SEQ-04/n, o |
| `A -[dashed]> B`, `A -[thickness=3]> B` with undeclared names | CLASS diagram | SEQ-11/c-dashed-dotted-undeclared-is-class |
| The same lines after `participant A` / `participant B` | sequence | SEQ-11/c2, e2 |
| `participant my-svc` (unquoted hyphen, even in a declaration) | error `Syntax Error?` at that line | SEQ-04/m |
| `...` as the only statement | DESCRIPTION diagram | SEQ-25/k |
| `hide unlinked` and then declarations only | error `Syntax Error?` (assumed type: class) | SEQ-29/d |

For the corpus, declarations are nearly always present. The implementation rule: any sequence-only statement
(participant keywords, `activate`, notes over participants, groups, `autonumber`, ...) makes the diagram a sequence
diagram; a diagram of bare messages is a sequence diagram only when both names pass the pattern in row 1. The decision for
mixed input is unmeasured (section 14). A bare name `A` alone is an error (SEQ-04/j, l).

### 1.3 Errors the oracle reports

`oracle.json` gives the 1-based file line of the offending statement and a message. No image is written for that block.

| Message | Cause (probe) |
|---|---|
| `Syntax Error?` | no rule matches: bare name `A` (SEQ-04/j, l); `participant ""` (SEQ-01/i); `A - > B` (SEQ-07/g); `A -->>> B` (SEQ-09/g); `A ->\ B` (SEQ-09/c2); `A ?-> B`, `? -> A` (SEQ-10/d, d2, d3); `A --> ] -- : x` with a space before `]` (SEQ-10/g2); `-[bogus]>` and `-[thickness=0.5]>` (SEQ-11/j, e3); `activate B #FFBBBB;line:red` (SEQ-12/n); `autonumber abc` (SEQ-18/o); `par` + `and` (SEQ-19/e-par-err-and); `and` outside a group (SEQ-19/y); `note over : text` (SEQ-21/f2); `note right of B` without text (SEQ-21/t); `ref over A, B #c : text` (SEQ-23/h); `\|\| 45 \|\|` (SEQ-26/j); `participant "n" as Y [` body (SEQ-06/c, k); `participant X [` never closed (SEQ-06/f) |
| `No such color` | unknown colour name; also every `;line:..`, `;text:..`, `;line.bold`, `;line.dashed` suffix on a participant colour (SEQ-05/c, c2-c5, j) and `-[plain]>` and `-[thickness=3]>` in a sequence (SEQ-11/c3, e2) |
| `Cannot create group` | `end` or `else` with no open group (SEQ-19/t, u) |
| `Missing starting box` | `end box` with no `box` (SEQ-27/m) |
| `Nowhere to return to.` | `return` before any message (SEQ-15/h) |
| `After create command, you have to send a message to "C"` | `create C` not followed by a message to C (SEQ-16/g) |
| `You should send a mail to plantuml@gmail.com with this log (V1.2026.10) java.lang.IllegalArgumentException` | `participant X [` followed directly by `]` (SEQ-06/e) |

Not errors (they render): `deactivate` of something not active (SEQ-12/f); a second `destroy` (SEQ-16/h); a message to a destroyed
participant (SEQ-16/i); an unclosed `activate` or group (SEQ-12/e, SEQ-19/s); a group with no messages (SEQ-19/j); `||0||`
(SEQ-26/d); `====` with no text (SEQ-24/d); `....` (SEQ-25/i); a bad value of `sequenceMessageAlign`, `lifelineStrategy` or
`actorStyle` (ignored, SEQ-31/j, SEQ-32/g, SEQ-37/g); `A ->` with no target (a stub with a head, SEQ-04/k, section 3.5);
`A -> B -- : x` when nothing is active (SEQ-13/k); `note right of Zed` with an undeclared name (creates `Zed`, SEQ-21/u).

### 1.4 Warning banners drawn into the diagram

Three inputs are accepted but the oracle draws a notice at the top of the image:

- Geometry: a `rect` at (8, 8), height `5 + 11.64 n` for `n` lines, width = widest line + 10, `fill="#FFC"`,
  `stroke:#FD8;stroke-width:3`, `rx=ry=2.5`. Each line is a 10 px `text` with `font-family="monospace"` at x=15, first baseline
  y=18.64, pitch 11.64. Everything else is shifted down by `height + 5` (21.64 for one line, 79.84 for six).
- `skinparam ParticipantPadding N` (any case; the corpus uses it in 36 places): ignored, with six lines:
  `'skinparam ParticipantPadding' is ignored: use a style instead`, `<style>`, `participant {`, `Padding N`, `}`, `</style>`
  (SEQ-33/b, d, e, f, h, j). Participant spacing is unchanged.
- A note written with a leading `/` (`/ note right of B : x`): one line, `The leading '/' note-merge syntax is deprecated; use '&' to place notes on the same row instead.`
  The note is placed on the previous note's row (section 8.2). SEQ-22/d, h.
- The two texts above are the oracle's; the renderer draws both banners in its own words, with the same number of
  characters per line (the five style lines are unchanged; decision 1434).

## 2. Participants (SEQ-01 to SEQ-06)

### 2.1 Declaration forms (SEQ-01, SEQ-02, SEQ-03)

Keywords: `participant`, `actor`, `database`, `control`, `entity`, `boundary`, `collections`, `queue`.

- `participant Name`; `participant "Any text" as Alias`; `participant Alias as "Any text"`. The unquoted form `participant N as O`
  displays `N` and names it `O` (SEQ-01/b). A name that is neither declared nor an alias creates a new participant (SEQ-01/b: `N` in `O -> N`).
- A second declaration reusing an existing alias is ignored (first wins; SEQ-01/j renders `A`, `A`: the first `A` and the implicit `A` of `X -> A`).
  Declaring the same display name with another alias adds a participant (SEQ-01/d).
  A **quoted name finds only an id or alias**, never a display text: with `participant "Data Consumer" as Client`, a later `"Data Consumer" -> X` creates a third participant named `Data Consumer` (corpus QRPH-60; decision 0060). A `participant X as "Y"` written after `X` was already used (`activate X`) is ignored: the participant keeps its first, implicit look (corpus gfi-001).
- Page order is the order of first appearance in a declaration, a message or a note (SEQ-01/c, SEQ-04/a, b, SEQ-07/e: `A -> D` then `B -> C` gives A, D, B, C), then modified by `order` (2.3).
- Names like `note1`, `end1`, `Title` are fine (SEQ-01/g). Unquoted names: letters, digits, `_`, `.`, non-ASCII letters. Anything else must be quoted
  (SEQ-01/h: `"Q&A <svc>"`, `"a/b-c.d"`; SEQ-04/o, p). A quoted name may hold `:` and `-`.
- `"Two\nLines"` makes a two line name (SEQ-01/e, SEQ-02/d). Display text is Creole; a `[[url text]]` link makes only its text the link (section 9).
- Every kind takes the same colour, stereotype, alias and `order` parts (SEQ-02/b, c, SEQ-03/i, k).
- `create` accepts a kind (`create actor C`, SEQ-16/c).

### 2.2 Head and tail geometry (SEQ-02, SEQ-03)

Plain `participant`: defaults.md 4.1 (box `w + 14` wide, `L14 + 14` = 30.488 high, text 7 in, baseline 20.535 below the top, neighbours at least 10 apart).
Head and tail (footbox) are the same drawing. Outlines are stroke 0.5 `#181818`, fill `#E2E2F0` unless coloured. The lifeline passes
through the centre of the glyph and starts 1 below the head's drawn bottom.

| Kind | Drawing | Probe |
|---|---|---|
| `actor` | circle r=8 at the top; body: vertical 27 long, arms 26 wide, legs 15 down and 13 out (one `path`, `fill none`); name 14 px, left edge at the glyph centre minus half the text; whole head 69 high | SEQ-02/a |
| `boundary` | vertical bar 24 high, horizontal bar 17 long, circle r=12 to the right; name under the glyph | SEQ-03/d |
| `control` | circle r=12 with a small filled arrow polygon (6 wide, 10 high) on its top | SEQ-03/b |
| `entity` | circle r=12 with a 24 long line 14 under its centre | SEQ-03/c |
| `database` | cylinder 36 wide, 46 high, top arc `path` 20 below the top (stroke only) | SEQ-03/a |
| `collections` | two `rect`s offset (4, 4), both `w + 14` wide (36.33 for `Col`), no `rx`; the text on the front one | SEQ-03/e |
| `queue` | rounded tube `path`, end arc 5 wide, second arc stroke only; name on the tube | SEQ-03/f |

In a diagram that mixes kinds a plain box is lowered until all heads share one bottom edge (SEQ-03/h: box top y=55 next to an actor). A colour `#c` fills the glyph shape only
(SEQ-03/i, SEQ-02/c). The text of actor, control, entity, boundary and database is under or beside the glyph and has no box. Multi-line names stack 16.488 apart (SEQ-02/d).
A stereotype adds an italic `«name»` line above the name (SEQ-03/k).

### 2.3 Colour, stereotype, order, spot (SEQ-05)

- `#colour` fills the head and tail (SEQ-05/a). `#c1/c2`, `#c1|c2`, `#c1\c2` are two-stop linear gradients, `fill="url(#id)"` with a random id: `/` runs from top left to bottom right (`x1=0% y1=0% x2=100% y2=100%`), `|` left to right (`y1=y2=50%`), `\` from bottom left to top right (`y1=100% y2=0%`). SEQ-05/b.
- `;line:red`, `;text:blue`, `;line.bold`, `;line.dashed` after a participant colour are all `No such color` errors on this oracle (SEQ-05/c, c2-c5).
- `<<name>>` after the name adds a first line `«name»` (guillemets, 14 px, same weight as the name). The box is 46.977 high (one stereotype line plus a one line name); a two line name gives 63.465 (SEQ-05/d, h).
  The stereotype is centred over the longer line. On an `actor` the stereotype is drawn above the name, under the figure (SEQ-05/k).
- `<< (C,#ADD1B2) text >>` draws a spot: circle r=11 with the glyph outline path, left of the text, then `«text»` (SEQ-05/g). `<< (X,orange) >>` draws the spot with no text.
- `order N`: participants are sorted by `order` ascending; participants without `order` count as 0 and keep declaration order among themselves; ties keep declaration order; negative values sort first
  (SEQ-05/e, f, l, m, n). Implicit participants take part in the same sort.
- All parts together: `participant A as "Name" <<s>> order 5 #lightgreen` (SEQ-05/i).

### 2.4 Multi-line body (SEQ-06)

`participant X [` ... `]` (closing bracket alone on its line): lines centred, pitch 16.488; box width = widest line + 14 (SEQ-06/a: 91.22 for `second line`). Creole is interpreted
(`=Title` or `= Title` a bold line 4 px larger than the body font (18 for 14), `----` a rule across the whole box in the line colour `#181818`, width 1, SEQ-06/b and the corpus `[ =Title ---- [stereo] ]` bodies). Leading blanks of a body line are dropped (they do not change the result); **trailing blanks are kept for centring** (`[X]  ` is placed 4.43 left of `[X]` at 14 px; the drawn text has no `textLength` for them; corpus DSUBm `usecase4-processflow`); a `----` rule row is **10 high** (the rule at its middle), the lines under it start 2 lower than with an 8 high row (corpus DSUBm, patient-correction; decision 0083); in a **quoted** multi-line name blanks are kept: each blank run is its own text (a lone space has no `textLength`, a longer run has one), the leading one of `" **Pharmacy** \n  **System**  "` included (corpus hl7-be medication). A name between `<<` and `>>` is shown with guillemets (`«Name»`, corpus Consent-seq). The name colour of a `database` ignores `ParticipantFontColor` (corpus iti-65). Colour and stereotype may precede `[` (SEQ-06/h, i); `actor X [..]` works (SEQ-06/g). **`database X [..]` is not sequence
syntax: the diagram becomes a description diagram (SEQ-06/d).** A body after `"n" as Y` is an error (SEQ-06/c, k); an empty body an internal error (SEQ-06/e).

### 2.5 Implicit participants (SEQ-04)

A name used in a message, a note position or `activate` and not declared is created in order of first use and drawn as a plain `participant` (SEQ-04/a-c, SEQ-21/u, SEQ-12/m).

## 3. Messages (SEQ-07 to SEQ-11)

### 3.1 Vertical placement (exact)

- First message line: `M1 = headBottom + 15 + 15.311 L` (`L` = label lines, 0 if unlabelled): 70.80 one line, 55.49 unlabelled, 101.42 three lines (SEQ-07/l, SEQ-08/d, SEQ-07/b). With an actor head (bottom 85.49): 115.80.
- Next message line: `M = Mp + 15.311 L + 14` (29.311 for one line, 14 unlabelled, 44.622 for two). The last label line's baseline is 4.742 above the shaft; further lines are 15.311 apart above it (SEQ-07/l).
- A self message adds 13 after its own line: `M = Mp + 13 + 15.311 L + 14` (SEQ-08/a, d, l).
- `|||`, `||N||` add 25, N before the next message; `...` adds 28 and more (sections 8.4, 8.5).
- A hidden message (`-[hidden]>`) keeps its row (SEQ-11/k: 70.8 then 129.42 with one hidden in between) and draws nothing.
- A hidden label keeps the row: label-less message pitch is 14, not 0 (SEQ-07/b).

### 3.2 Horizontal placement

- First participant: lifeline `10 + w/2` (21.83 for a 23.66 head). Between neighbours: `d = max(w1/2 + w2/2 + 10, wMax + 24)`, `wMax` the widest single-line label of messages **between that pair**. Exact on 47 plain probes (max residual 0.001, section 12 F1).
  The 24 is 7 before and 17 after the label.
- When the target lifeline carries an activation bar the label-driven distance grows by 5 (SEQ-12/l, SEQ-15/a: +5.00; the head-driven minimum is not changed, SEQ-12/a).
- A message over several lifelines (`A -> D`) needs the sum of the gaps to be at least `w + 24`; the shortfall goes to the **last** gap, so the lifelines before it keep the gaps their own messages need (corpus botswana dataFlow: gap 1 stays 108.75 while gap 2 grows to 155.64; SEQ-07/e had equal defaults so it could not tell; decision 0083). Box padding is part of the gaps before the shortfall is computed (corpus hl7ch cds-flow, decision 0070).
- Label start x: left-to-right message: left lifeline + 7 (bar right edge + 7 when the left end is activated). Right-to-left message (head at the left): left lifeline + 17 (SEQ-07/a `B --> A`: 38.83 for a lifeline at 21.83; SEQ-07/j: 38.03 for 21.03).
  This depends on direction on the page, not on spelling: `B <-- A` drawn left to right starts at +7 (SEQ-07/a `rev dotted`). A message with a head at **both** ends starts at +17 as well (`A o<-[#red]->o B`, corpus hl7ch TC*; decision 0070).
- Shafts: filled head: shaft ends 6 before the target lifeline (tip 2 before); with a bar on the target the tip is the bar's left edge. Open heads end the shaft at the tip + 1 (thin) (section 3.4).
  A right-to-left shaft starts 4 after the head tip (tip at lifeline + 1, shaft start at lifeline + 5). Leaving an activated lifeline the shaft starts at the bar's edge (+0 right edge going right; bar left edge minus 1 going left, SEQ-12/a: 26.83 = 16.83 + 10; 48.69 = 49.69 - 1).

### 3.3 Self messages (SEQ-08)

- Shape: three `line`s: out to `x0 + 42`, down 13, back to `x0 + 1` (the head on the return, tip at `x0 + 1`). `x0` is the lifeline x, or the right edge of the active bar. Dotted self messages dash all three lines (SEQ-08/c, i).
- Label above the first line at `x0 + 7`; multi-line labels grow upward (SEQ-08/d). Pitch: 3.1.
- Extent: the next lifeline is at least `x0 + 50` away, or `labelEnd + 7` when the label is longer than the loop (SEQ-08/l: loop 63.83, next lifeline 71.83; SEQ-08/k: label ends 367.41, next lifeline 374.42; SEQ-08/h: label ends 260.14, next lifeline 267.14).
  For the right-most participant `maxX = max(x0 + 50, labelEnd + 7)` feeds the canvas formula (SEQ-08/b: 160 wide).
- Reversed (`A <- A`): the loop is drawn **left** of the lifeline (out line to `x - 42`, back to `x - 2`, shaft 62.42 to 102.42 for a lifeline at 103.42, head on the right end); the label ends 7 left of the lifeline (`x - 7 - labelWidth`, which is x=17 when the participant is first) and the lifeline is at least `max(50, labelWidth + 14)` from the previous one or from the margin (SEQ-08/f; decision 0040).
- With activation (SEQ-08/i, `A -> A ++` twice, then `--` twice): the out line starts at the right edge of the bar active before the message (21.83, 26.83, 31.83, 26.83) and is 42 long, or 47 when the message creates a bar (5 more for the new bar: 21.83 to 68.83, 26.83 to 73.83).
  The return line ends at the right edge of the bar that is active afterwards (27.83 and 32.83 for the two created bars, 26.83 and 21.83 for the two that end).
- Any arrow head may be used on a self message with the loop unchanged (SEQ-08/g: thin, half, lost, circle, both).
- A self message with no label has the 13 drop and no label height (SEQ-08/e).
- Bars opened right after a self message (round 3, corpus saner usecase4-processflow, Request_with_Comserver, transaction-5-seq): each one moves the loop out and the label right by 5 (`42 + 5 d`, label `x0 + 7 + 5 d`, `d` = bars opened), the next lifeline needs `x0 + 5 d + 7 + w + 7`, and the bar starts at the end of the loop (row + 13). A bar closed straight after still keeps the moved label and loop (`activate A` then `deactivate A`: label +5); a close after a frame ended does not lower the return line.
- A self message inside a group frame that is the right-most thing in it: the frame ends at the label's right edge + 16 and the next lifeline is a further 9 away, i.e. the gap is `x0 + 7 + w + 25` (corpus forms-vol*: +18 against the unframed `+ 7`). When the frame continues to a lifeline right of the participant, nothing changes (forms-vol05).
- A right-to-left message whose sender opens a bar at the message row needs 5 more between the two lifelines; a message with a head at **both** ends starts its label at `lx + 17` (10 later than a plain left-to-right one, corpus cow-ig `<-->`).

### 3.4 Head shapes (SEQ-09)

Coordinates relative to the head's left end at the message line; polygons `fill="#181818"`, stroke 1, miter joins.

| Syntax | Drawing | Probe |
|---|---|---|
| `->` | four point polygon (0,-4) (10,0) (0,4) (4,0) | SEQ-07/a |
| `->>` `-->>` | two `line`s from the tip, 10 back and 4 off axis; shaft extends 1 past the tip | SEQ-09/a |
| `-\` | upper half head: polygon (0,-4) (10,0) (0,0) | SEQ-09/c |
| `-/` | lower half head: (0,0) (10,0) (0,4) | SEQ-09/c |
| `-\\` `-//` | the same halves as thin `line`s | SEQ-09/c |
| `/-` `/--`, `\-` `\--` | at the left end: `/` upper half, `\` lower half (polygons) | SEQ-09/h |
| `//-` `//--`, `\\-` | thin half heads at the left end (`//` upper, `\\` lower) | SEQ-09/c |
| `->x` | two crossing `line`s, stroke-width 2, 10 square, centre 5 before the lifeline; the shaft ends at the centre | SEQ-09/d |
| `->o` | `ellipse` r=4, `fill #000`, stroke `#181818` 1.5, centre 7 past the filled head's tip (the tip sits beside a bar, so the circle moves with it), 0.75 above the shaft; a self message puts it 1.5 left of the loop's return x (SEQ-08/g); the `return` of a `->o` call draws the circle at the caller end (corpus mXDE usecase-processflow; decision 0110) | SEQ-09/d |
| `o->o`, `x->x`, `<->x`, `<->o` | the above at each end | SEQ-09/b, d, e |
| `<->`, `<-->`, `<->>` | an arrow head at each end | SEQ-09/b |
| `<<-`, `x<-`, `o<-` | reversed forms, mirrored | SEQ-09/a, h |
| `->\` , `-->>>` | syntax errors | SEQ-09/c2, g |

Dotted adds `stroke-dasharray:2,2` to the shaft only. `strictuml` removes the notch of filled heads (10.4).

### 3.5 Incoming and outgoing (SEQ-10)

- `[-> A : text`: the shaft starts at the left margin x=10 and ends 6 before A's lifeline. The label's **right edge** is 17 before A's lifeline; A is placed at `10 + wMax + 24` where `wMax` is the widest incoming label (SEQ-10/a: 134.41 = 10 + 100.41 + 24; the shorter label is right aligned, 62.43 to 117.41). Dotted `[-->` as usual. Works in the middle of a diagram (SEQ-10/e, f).
- `A ->] : text`: label at lifeline + 7; the shaft ends at the same x for every outgoing message: tip = lifeline + 7 + wMax + 15 (SEQ-10/b: 136.33); canvas width `floor(tip + 12) + 1`.
- `A <-] : text`, `[<- A : text`: mirror forms with the head at the left (SEQ-10/c).
- `A ->? : text` is accepted (51 long stub, defaults); `A ?-> B` and `? -> A` are syntax errors (SEQ-10/d, d2, d3). `A ->` with no target is a stub with a head that runs to the right edge of the other content minus 2 and no less than 22 right of its lifeline (SEQ-04/k is the one-participant case; corpus pharm-supply usecase-3 and 8, RAD.IRA step5; decision 0110). It does not widen a frame.
- With activation (`[-> A ++`, `A ->] --`) bars behave as for a normal message (SEQ-10/g3).

### 3.6 Arrow colour and style (SEQ-11)

- `-[#red]>`, `-[#0000FF]->`, `-[#Crimson]>`: shaft, head fill and head stroke take the colour; label stays black (SEQ-11/a, f, i). Also on reversed arrows, half heads and `->x` crosses (SEQ-11/g), and on self messages (SEQ-11/h).
- `-[dashed]>` and `-[dotted]>` both draw `2,2`; they combine with a colour in either order (`-[dashed,#red]>`, `-[#red,dotted]>`, SEQ-11/c2).
- `-[bold]>` and `-[#red,bold]>` are accepted with no visible effect (SEQ-11/b).
- `-[hidden]>` draws nothing and keeps its row (SEQ-11/d, k).
- `-[thickness=N]>` and `-[plain]>` are errors in a sequence diagram (`No such color`, SEQ-11/c3, e2); `-[bogus]>` a syntax error (SEQ-11/j). Without declarations these lines are class links (1.2).
- Default arrow colour comes from the skinparams (10.7); an explicit colour wins (SEQ-36/q).

## 4. Activation, return, create, destroy (SEQ-12 to SEQ-16)

### 4.1 Bars (SEQ-12)

- Geometry: `rect` 10 wide, `fill="#FFF"`, stroke 1 `#181818`, centred on the lifeline; nested bars shift 5 right per level (SEQ-12/b: x = 49.69, 54.69, 59.69; heights 68, 41, 14).
- A bar starts at the shaft y of the message that activates it (SEQ-12/a). `activate X` before any message touching X starts the bar at `headBottom + 9` = 49.49 (6 above the first unlabelled message line, SEQ-12/g, m).
- `deactivate X` ends the bar at the y of the last message drawn before it (SEQ-12/a); 8 lower when that message does not involve X, and 5 below the bottom of a `ref` that follows it (corpus ehi-scenarios, ELGA UC_eMed_02_02; decision 0110). `activate` directly followed by `deactivate` gives a bar 13 high (SEQ-12/h). A bar still open at the end stops 18 below the last message line (SEQ-12/e: 69.49 + 18).
  A bar spans every message and nested element between its ends (SEQ-12/d).
- `activate X #colour` fills the bar (SEQ-12/c, o, p; each nesting level has its own colour). `;line:` forms are errors (SEQ-12/n).
- `activate` on an active participant nests (SEQ-12/b, i); the bar of a participant with a self message: 3.3.
- Notes beside an activated participant: right note starts at the bar's right edge + 5 (lifeline + 10); the left note keeps ending 5 before the lifeline (SEQ-12/j).
- A delay cuts the bar into two `rect`s with `fill #FFF` and a white stroke around the gap (SEQ-25/g).

### 4.2 Shortcuts (SEQ-13)

`A -> B ++ : text` activates B; `B --> A -- : text` deactivates the sender B; `A -> B ** : text` creates B (head moved to the message, 4.4); `A -> B !! : text` destroys B (4.4). `++ #colour` colours the bar
(SEQ-13/e); `--++` deactivates and re-activates on one message (SEQ-13/g: bars at 52.49 and 57.49 on B); the shortcuts work on reversed arrows (`B <- A ++` activates B, SEQ-13/h), self messages (SEQ-13/j) and without a label (SEQ-13/i).
`--` with nothing active is ignored (SEQ-13/k).

### 4.3 autoactivate and return (SEQ-14, SEQ-15)

- `autoactivate on`: every message activates its target and the matching `return` or reply deactivates; a message never replied to leaves its bar open (ends 18 below the last message, SEQ-14/f); `autoactivate off` stops it (SEQ-14/c). Explicit `activate` / `deactivate` still work (SEQ-14/g).
- `return text`: a dotted message from the callee back to the caller of the innermost open activation, label `text` (SEQ-15/a); `return` alone has no label (SEQ-15/b); nesting pairs innermost first (SEQ-15/c); with two callers the second caller is answered first (SEQ-15/g).
  After a message with no activation `return` answers the sender (SEQ-15/d); after a self message it returns to the same participant (SEQ-15/e). `return` before any message is an error (SEQ-15/h).
- A `return` deactivates the bar it answers.
- A return takes the head kind of its call when that is open (`A ->> B` then `return` draws two lines, not a polygon; corpus channel-rest-hook). An explicit `--` on a message or a `deactivate` ends the call it names, so a later `return` answers the call below it (corpus nl-360 pull diagrams). `activate S` for the **sender** of the previous message opens no call to answer (corpus GetPatientList: `RS -> RSDC`, `activate RSDC`, `activate RS`, `return` is `RSDC -> RS`). `return` after a `deactivate` of every open bar answers the call that was ended last (corpus recuperacion-resumen: `SIGO -> usuario`; decision 0090). Under `autoactivate`, a dotted message that answers no open call opens no bar (corpus ClientRegistration-dGA).

### 4.4 create and destroy (SEQ-16)

- `create [kind] Name` must be followed by a message to Name. The head of Name is drawn at that message: head top = `M - 21.31`, head left edge 6 after the shaft end (SEQ-16/a: shaft ends 123.33, head x=129.33); the lifeline starts at the head's top; the tail is drawn at the normal bottom.
  `create` first in the source puts the created participant leftmost, head at its message (SEQ-16/f); an actor created is drawn at its message too (SEQ-16/c).
- `destroy X`: two `line`s 18 square (`stroke:#A80036;stroke-width:2`) centred on X's lifeline at the y of X's last message; X's lifeline ends 8 below the cross centre; **the tail box is still drawn at the bottom** (SEQ-16/b, d).
  A destroyed active participant's bar ends at the cross (SEQ-16/e). A second `destroy` is ignored (SEQ-16/h). A message to a destroyed participant is drawn to the lifeline x (SEQ-16/i).
- `**` and `!!` after the arrow are the shortcuts (SEQ-13/c, d).

## 5. Autonumber (SEQ-17, SEQ-18)

### 5.1 Plain

- The number is a separate **bold** 13 px `text` at the label's start x; the label follows at `xNumber + wNumber + 4` (SEQ-17/a: 28.83 + 8.58 + 4 = 41.41; two digits `w` = 17.15, label at 49.98; three digits `w` = 25.73).
  Bold digits are 8.576 wide at 13 px (a single digit has no `textLength`).
- The number counts as part of the label width for spacing (F1 with `wLabel = wNumber + 4 + w`).
- A message with no label shows the number followed by a non-breaking space run and keeps the one line pitch (SEQ-17/d: pitch 29.311, x = 41.41).
- Multi-line labels: the number's baseline is the mean of the first and last label baselines (SEQ-35/k: 104.33 for baselines 66.06 and 142.61); the label lines start after the number.
- Numbers apply to every message, including self, incoming, outgoing, reversed and `return` messages (SEQ-17/g, i, k, l). They do not apply to notes, groups, dividers, delays (SEQ-17/f, j). `autonumber` in the middle of a diagram starts there (SEQ-17/h).

### 5.2 Arguments

| Syntax | Effect | Probe |
|---|---|---|
| `autonumber N` | start at N | SEQ-17/b, SEQ-18/h |
| `autonumber S I` | start S, step I (10 5 gives 10, 15, 20); `autonumber 1 3` gives 1, 4, 7 | SEQ-18/a, k |
| `autonumber "fmt"` | format: each `0` is a digit (zero padded, `"000"` gives `001`), `#` is a digit, other characters literal (`"(#)"` gives `(1)`, `"A-00"` gives `A-01`); the whole text is one `text` run; **bold only if the format contains `<b>`** (SEQ-18/b); `<font color=red>` colours the run (SEQ-18/l) | SEQ-18/b, i, j, l, m |
| `autonumber S "fmt"` | both | SEQ-18/c, n |
| `autonumber stop` | following messages unnumbered | SEQ-18/d, e, n |
| `autonumber resume` | continue after the last used number | SEQ-18/d |
| `autonumber resume "fmt"` | continue with a new format; a number before the format is ignored (SEQ-18/e shows 11 after 10 although 20 was given) | SEQ-18/e, n |
| `autonumber 1.1.1`, `autonumber inc A`, `inc B` | multi-level numbers: `inc A` raises the first level and resets the rest (2.1.1), `inc B` raises the second (2.2.1) | SEQ-18/f |
| `autonumber abc` | syntax error | SEQ-18/o |
| `autonumber N` again | restarts, also inside a group (SEQ-18/h, p) | |

Format characters other than digits, `#` and tags are literal, but a `.` between placeholders and text behaves as a level separator: `"No. 00"` with start 5 gave `No5.00`; `"##.00"` gave `1.00` (SEQ-18/c, g). Avoid relying on `.` in formats.

## 6. Groups (SEQ-19, SEQ-20)

### 6.1 Syntax

`alt`, `opt`, `loop`, `group`, `par`, `break`, `critical` open a frame; `end` closes it; `else` adds a branch (any group kind takes it; `par` uses `else`, not `and`: SEQ-19/e2, p valid, e-par-err-and error). `end` or `else`
without an open group is `Cannot create group` (SEQ-19/t, u). An unclosed group renders (SEQ-19/s). The oracle
probes cover nested groups (SEQ-19/h, o). This renderer counts open fragments against `maxNestingDepth`
independently of participant boxes. The limit error points to the fragment that would exceed it. With a limit
above 120, the renderer draws the first 120 levels of frames and lays out the contents of deeper fragments without
their frames. See [decision 1430](../decisions/1430-deadline-and-limits-coverage.md).
Corpus counts: `group` 389, `else` 326, `alt` 247, `loop` 132, `opt` 57, `par` 5.

Title text after the keyword:

- `alt`, `opt`, `loop`, `par`, `break`, `critical`: the keyword is the tab text; the title is the secondary label `[title]` (bold 11 px) (SEQ-19/a, c, f, g).
- `group`: the title replaces the keyword in the tab (`group my group` shows `my group`, SEQ-19/d); a `[text]` after the title is the secondary label (`group Title [secondary label]`, SEQ-20/a). `group Order [[#node1{tip} details]]`
  (the publisher form) shows `Order` in the tab and the link text `details` as the secondary label, drawn as written: a link with **no** brackets (SEQ-20/j, k; the publisher suite). The secondary label of every other form is wrapped in `[` `]` as source text: `group Title [label]` is one text `[label]` (SEQ-20/a), `group Title [[[url{tip} text]]]` is `[`, link, `]` (SEQ-20/e), `alt [[url]] cond` is `[`, link, `cond]` (SEQ-20/c) and `alt [cond]` becomes the link `cond` (SEQ-20/f). Measured in WP-1.10; decision 0016.
- `group#pink g` (colour attached to the keyword) fills the tab (SEQ-20/i); `group #Pink title` (with a space) colours the frame body like `loop #lightblue` (corpus; WP-1.10). `loop #lightblue 3 times` colours the frame **body** with a `rect` under it (fill and stroke `#ADD8E6`) and the label is `[3 times]` (SEQ-20/g).
- `alt [cond]` is interpreted as a link to `cond` (SEQ-20/f); no corpus file writes titles that way.
- Creole in titles works (SEQ-20/h); `group [just secondary]` and `group [[url text]]` (no tab title) draw a degenerate tab (6.3).

### 6.2 Geometry (exact on SEQ-19 a, d, h, i, j, k, l, m, o, p, v, w, x)

- Frame top: `Mp + 12`; 53.49 when first; a nested frame directly after its parent's tab is 14 below that tab's bottom (SEQ-19/h: 70.8 then 84.8).
- Tab: `path` 17.311 high, the lower right corner cut by 10, `fill #EEE`, stroke `#000` 1.5; width `45 + wB13(tab text)` (alt 62.139, opt 67.185, loop 74.447, par 67.166, break 83.01, critical 90.341; `my group` 109.41); tab text at frame x + 15, baseline frame top + 13.57.
- Secondary label (bold 11 px, `GroupFontSize`; the tab text is `GroupHeaderFontSize`, 13 bold): at tab right + 15, baseline frame top + 12.63 (for a larger size add its extra ascent, about 0.97 per px); the text includes its brackets.
- First message in the frame: `tabBottom + 31.311` for a one line label (frame top + 48.62). Else line: previous message line + 9, `stroke:#000;stroke-width:1;stroke-dasharray:2,2`, full frame width; the first message of the branch is 26.311 below it, or 39.27 when the else carries a condition (SEQ-19/a: 140.42 to 179.69; SEQ-19/i: 111.11 to 137.42).
  The condition text (bold 11 px) is at frame x + 5, baseline else line + 12.64.
- Frame bottom: last inner message line + 8; a parent frame ends 14 below a nested frame's bottom (SEQ-19/h: 172.73, 186.73). After a frame the next one-line message is `bottom + 35.311` (SEQ-19/a, k). An empty frame is 27.31 high (SEQ-19/j).
- Horizontal: left edge = leftmost lifeline of messages **inside** the frame - 16, but the participants move right until the frame starts at x >= 13 (SEQ-19/a: A at 29). Each nesting level is 19 further in on the left (13, 32, 51) and ends 25 before its parent on the right (246.25, 221.25, 196.25).
- Round 4 (decision 0110): a bar opened **inside** the frame (between its top and bottom) is the only one that moves the left edge a further 5; the tab and the label keep the next lifeline 9 clear of the frame (`x(next) - x(min) >= tab + 9`, plus `label + 15` for a label; exact on SEQ-19/k, l); `activate` or `deactivate` inside the frame brings the participant into it; a frame with only a delay inside is a stub 16 left of the middle of the outer lifelines (corpus pharm-supply usecase-8, usecase-9); an `activate` right after the frame opens starts inside it (corpus ehi-scenarios).
  Right edge = max(right-most involved lifeline, self loop right, any message label end) + 16, tab right + 16, secondary or else label right + 16 (SEQ-19/d: 122.41 + 16 = 138.41; SEQ-19/w: 364.49 + 16; SEQ-19/l: 71 + 16 = 87).
  A frame around A and B only stops at B even if C exists (SEQ-19/k: 13 to 162.23).
- A `note over X` in a frame ends the frame 21 past the note's right edge (symmetric with the 21 on the left; corpus tewhatuora consent-sequence, decision 0070). A `note right of` the right-most participant the frame touches keeps the next lifeline outside the frame: its distance is 5 + note width + 30.5 (corpus davinci-epdx credential-consent-flow). A `note left of` the third or a later participant may cover the lifeline before it.
- Content: notes in a frame start at frame left + 21 (SEQ-19/r); a ref at frame left + 18 (SEQ-23/g); a divider keeps starting at x=10 and ends 9 past the frame's right edge (SEQ-24/g: 10 to 136.86, frame to 127.86).
- The outline is a `rect` `fill="none"`, stroke `#000` 1.5, written both before and after the tab `path` in the output; else lines and texts follow.

### 6.3 Degenerate titles (SEQ-20)

`group [[https://example.org/a link text]]` and `group [just secondary]` have no tab text: the tab is 45 wide and 2 high (`M13,53.488 L58,53.488 L58,45.488 L48,55.488 L13,55.488`), the frame is 41.31 high with the first message 31.31 below the frame top, and the secondary label is at tab + 15 (SEQ-20/b, d).
The publisher always puts a title before the link, so this form is rare.

## 7. ref (SEQ-23)

- `ref over A, B : text` and the block form `ref over A, B` / `end ref`: a `rect` (`fill none`, stroke `#000` 1.5) with a tab `path` (63 wide, 17 high, cut 10, `fill #EEE`, stroke width 2) holding bold 13 px `ref` at frame x + 13. The body is 12 px, centred, first baseline tab bottom + 15.6, pitch 14.133 (SEQ-23/a, c).
- Width `max(63.92, w12 + 8)`. For two or more participants the frame runs from `max(12, leftHeadLeft + 2)` to `rightHeadRight - 2` (the heads as drawn: 9.83 and 9.03 from the lifelines for the one letter probes; corpus smart-anc and ELGA with actors and long names, decision 0070) and the participants are pushed apart to fit a wide text (SEQ-23/a: 12 to 75.92; SEQ-23/d: 235.59 wide; SEQ-23/e). For one participant the frame starts at `lifeline - 9.03` and extends right by the width (SEQ-23/b: 45.66 to 109.58).
- Height 39.44 for one body line, +14.133 per line. Top `Mp + 8`; the next one-line message is `bottom + 26.311` (SEQ-23/a: 118.24, 144.55). A ref first in the diagram starts at 49.49 (SEQ-23/i).
- Creole and links in the body (SEQ-23/f, j). A colour after the participants is a syntax error (SEQ-23/h); `skinparam sequenceReference` (10.7).

## 8. Notes, dividers, delays, spacing, boxes, pages, footbox

### 8.1 Notes (SEQ-21)

Shape, fill, text offsets and the width rule are in defaults.md 4.5 (width `ceil(w + 20)`, text 6 right of the box, baseline top + 17.57, lines 15.311 apart).

- Syntax: `note left of X`, `note right of X`, `note over X`, `note over X, Y`; text after `:` or in a block ending `end note`. The old form `note right of B: text` (no space) works (SEQ-21/n). `note over` with no participant and `note right of B` with no text are syntax errors (SEQ-21/f2, t).
  A colour (`#lightblue`) after the position fills the note (SEQ-21/d). Creole and lists work; `\n` breaks a line in the one-line form **and in table rows**, but stays the two characters `\n` in a multi-line block (SEQ-21/p; corpus Security-Design-seq); a blank line in a block is kept as a non-breaking space line (SEQ-21/h, p, q).
- Short form (directly after a message): `note right : t` is right of the right-most participant of the previous message, `note left : t` left of the left-most (SEQ-21/e, f, v, w). A short-form note is on the **same row** as that message: top `M - 16.31`, no added pitch (SEQ-21/e: 54.49 against M 70.8). Right notes start at lifeline + 5.
- Vertical (long form): first note top = `M + 13`; consecutive notes' tops are `h + 10` apart with `h = 10 + 15.311 L` (25.311 for one line, 40.622 for two; the drawn path is 25 and 40); the next one-line message is at `noteTop + h + 26.311` (SEQ-21/a, g, o). Before the first message: top 54.49, message at 106.11 (SEQ-21/l).
- Horizontal: `over X` is centred on X; `over X, Y` is centred on the midpoint of the two lifelines and may be wider than their distance (SEQ-21/j: 15 to 209 for lifelines 95.49 and 129.16 with a 173.65 text). `right of X` starts 5 after the lifeline; `left of X` ends 5.64 before it for the left-most participant (SEQ-21/a: 15 to 56, lifeline 61.64). No note starts left of x=15: participants move right until it fits.
- A note on the right-most participant: canvas `noteRight + 16`. A note after a self message starts at the loop's right extent + 5 (lifeline + 55, SEQ-08/j). A note in a group: 8.1 and 6.2.
- Lifeline end after a last note: `noteTop + h + 15` (SEQ-21/a: 215.04 + 15 = 230.04).
- A note is two `path`s (body, fold) plus text runs. Notes before any message, or a note only (`note over A` alone), are valid (SEQ-21/l, m).

### 8.2 Note variants (SEQ-22)

- `note across : t`: spans from first lifeline - 6.84 to last lifeline + 6.44; text starts 7.46 after the left edge (SEQ-22/a, e).
- `hnote`: hexagon `polygon` with 10 wide points at each end, 23 high, text 12 right of the left tip. `rnote`: plain `rect` (no fold), 23 high, `w + 8` wide, text 4 in. Colours as for notes (SEQ-22/b, c, f, g, i). They advance like a normal note (25.311).
- `/ note ...` (leading slash): the note is on the previous note's row at the same top; the banner of 1.4 is drawn (SEQ-22/d, h).

### 8.3 Dividers (SEQ-24)

- `== text ==`: two full-width `line`s (stroke 1 `#000`, 3 apart, at `M + 28.65` and `M + 31.65`) over a `rect` 3 high (`fill #EEE`, stroke `#EEE`), and a centred box (`rect` `fill #EEE`, stroke `#000` 2, top `M + 18`, 23.311 high, width `wB13 + 18.29`) holding the bold 13 px text 6 in from the box's left (baseline top + 16.57).
  The next one-line message is at `M + 72.62`. Two dividers in a row are 43.31 apart. The lines span x=10 to the right edge of the diagram; the box is centred on that span (SEQ-24/a, b, c, f). The diagram is at least `10 + boxWidth + 24` wide: the box keeps 12 clear on each side (SEQ-24/a, c; decision 0090).
- `====` (no text): only the double line, on a box of 8: lines at `M + 21`, the next one-line message at `M + 57.31` (SEQ-24/d). `=== text ===` leaves `= text =`, which is a Creole heading: text `text =`, bold 17 px, the box `wB17 + 14` wide (SEQ-24/h).
- `== text ==`: two full-width `line`s (stroke 1 `#000`, 3 apart, at `M + 28.65` and `M + 31.65`) over a `rect` 3 high (`fill #EEE`, stroke `#EEE`), and a centred box (`rect` `fill #EEE`, stroke `#000` 2, top `M + 18`, 23.311 high, width `wB13 + 14`, plus 4.285 when blanks sit between the text and the closing `==`: `==X==` and `== X==` are `wB13 + 14`, `== X ==` is `wB13 + 18.285`; corpus, 221 dividers; decision 0083) holding the bold 13 px text 6 in from the box's left (baseline top + 16.57).
  The next one-line message is at `M + 72.62`. Two dividers in a row are 43.31 apart. The lines span x=10 to the right edge of the diagram; the box is centred on that span (SEQ-24/a, b, c, f).
- `====` (no text): only the double line (SEQ-24/d). `=== text ===` renders as a heading (text `text =`, 17 px): do not rely on it (SEQ-24/h).
- A wide divider text widens the canvas but does not move participants (SEQ-24/c). In a group: 6.2.

### 8.4 Delays (SEQ-25)

- `...` or `... text ...`: the lifelines are cut: the band starts `M + 8` and is 28 high with no text, 40.95 with one 11 px line, + 12.96 per further line; band segments use `stroke-dasharray:1,4`, the ordinary `5,5` resumes after. The next one-line message line is `M + 29.311 + band` (SEQ-25/a, b, d, h).
- Text is centred between the first and the last lifeline, its top at band top + 14 (publisher `pause-steps`); a text wider than the diagram moves the participants so that they are centred on it (SEQ-25/e: lifelines 143.44 and 175.29 for a 292.77 text). A bar that a delay crosses is drawn as separate open boxes: each piece is a `rect` with the fill as stroke plus border `line`s on the two sides and, on the outer edge only, a top or bottom line; the lifeline hit `rect` is split at the same places (SEQ-25/g).
- At the start or end of the diagram a delay keeps its 28 (SEQ-25/c). In a group it continues the frame (SEQ-25/f). `....` is accepted (SEQ-25/i). Creole in the text (SEQ-25/j).

### 8.5 Spacing (SEQ-26)

`|||` adds 25 to the pitch, `||N||` adds N (0 adds none, 200 adds 200); consecutive ones add up; at the start or end the lifelines are longer by the amount (SEQ-26/a-f); in groups too (SEQ-26/g). `|| 45 ||` is a syntax error.

### 8.6 Boxes (SEQ-27)

- `box ["title"] [#colour]` ... `end box` encloses the participants declared or first used inside it. `rect` fill `#DDD` (a colour as given, `none` for `#transparent`), stroke 0.5 `#181818`; left edge x = 16 (margin + 6, plus `boxPadding`), top y = 11; title bold 13 px centred, baseline 23.57; the heads move down 20.31 (head top 30.31; +15.31 per extra title line; no title: 5 above the heads, SEQ-27/d; decision 0040). The title baseline is the box top (y1) plus 12.57. The first head's left edge sits `4 + extra/2` right of the box edge and the box is centred on the heads when the title is the wider part (`extra = titleW + 14 + 10 n - (span + 8)`). The colour must start with `#` (`box "Named" red` makes `"Named" red` the title, SEQ-27/l).
- Width (exact on 14 probes): `max(headsSpan + 8, wB13(title) + 14 + 10 n)`, `n` = participants in the box (+24 for one, +34 for two, +44 for three, +54 for four; SEQ-27/s0-s8, t0-t5, u0, u1, o, p, q); `headsSpan` from the first head's left edge to the last head's right edge.
  A self message inside covers its loop plus 12 on the right (SEQ-27/h, k, l, n).
- Height: from y=11 to the lifeline end + 8, footbox included (135.6 with one message and a footbox, SEQ-27/a). Between two boxes 12; from a box to the next head 16 (the default 10 plus 6).
- Boxes nest (`box` in `box` draws a second `rect`, SEQ-27/i, SEQ-40/e). `end box` alone is `Missing starting box`. Multi-line (`\n`) and Creole titles work (SEQ-27/f, n). `hide footbox` shortens the box (SEQ-27/k).
- `boxPadding N`: 10.5.
- Box bottom is the lifeline end + 7 (+8 with the border); the canvas adds 6.1 beyond the last box edge (decision 0040).

### 8.7 hide footbox, hide unlinked, newpage (SEQ-28, SEQ-29, SEQ-39)

- `hide footbox` removes the tail boxes of every kind. The canvas is `floor(lifelineEnd + 10) + 1`, the lifeline ends 18 below the last element. It may appear anywhere (SEQ-28/d). `show footbox` restores (SEQ-28/b, c). Default: shown.
- `hide unlinked` removes participants that appear in no message and no note (SEQ-29/a, c: a note keeps its participant); position independent (SEQ-29/e). Declarations only is the error of 1.2.
- `newpage [title]` splits the diagram into separate images (see [image naming](image-names.md#43-numbering)). **Every page draws all participants of the whole diagram** (SEQ-39/h). Page boundaries are marked with a `line` (stroke 0.5, `2,2`) from x=10 to the right edge: at the bottom of every page but the last (at `lastMessage + 18`) and at the top of every page but the first (y=51.49); the first message of such a page is 13 lower than normal (83.8). A title after `newpage` is the next page's title; the first page's title is the `title` command (SEQ-39/b, d). A bar open at the break is drawn on both pages: on the next page it starts at the lifeline top (y 41.488) and ends where the message closes it (SEQ-39/e, built). A leading `newpage` makes an empty first page (SEQ-39/g). Header and footer repeat (SEQ-39/f).

## 9. Links in sequence text (SEQ-38)

`[[url text]]` and `[[url{tooltip} text]]` work in message labels, notes, participant names (head and tail), group tab and secondary labels, dividers, delays, refs, box titles.

- The linked run is wrapped in `<a target="_top" href xlink:href xlink:type="simple" xlink:actuate="onRequest" xlink:show="new" title xlink:title>`; its `text` is `fill="#00F"` `text-decoration="underline"`. The tooltip is the `{...}` text, else the URL. Text outside the markup stays separate runs (SEQ-38/f).
  Several links in one label are several `a`s (SEQ-38/k). A link with no text shows its URL (SEQ-38/e). Relative and fragment targets are kept (`page.html`, `#node1`, SEQ-38/g, r).
- **A `javascript:` target is written as `href=""`** with the original in `title` (SEQ-38/n): the sandbox refuses it. Our allow-list rule (SEC-03) corresponds, and we write the same anchor (decision 0090).
- A participant whose whole name is a link keeps the box and links only the text, in head and tail; the lifeline `data-qualified-name` is the participant id (the alias), never the display text, with `@` and `/` written as `.` (SEQ-38/c, h, q; corpus). A link written after the declaration (`participant X as Y [[url text]]`) wraps the whole head and tail shape in the link and draws no link text (corpus).
- Publisher anchors (`#a_X{Tip} Name X`, `#node1{tip} details`) are ordinary targets (SEQ-38/q, r, SEQ-20/j).

## 10. Skinparams (SEQ-30 to SEQ-37)

### 10.1 responseMessageBelowArrow (SEQ-30)

`true`: a message written with a **reversed arrow** (`B <- A`, `B <-- A`) has its label below the shaft: the shaft is `Mp + 12.0` for the first message (53.49 first: no label height above the shaft, so `M = Mp + 29.311 - 17.31`..., measured 53.49 and 82.8), label baseline `M + 13.57`, further lines stacking down (SEQ-30/e).
**Messages written with a forward arrow keep the default placement even when drawn right to left** (`B --> A`, SEQ-30/b, c, d, h, k) and so do incoming messages (SEQ-30/h). SEQ-30/l is the discriminating probe (`A <- B`, `A <-- B`, `B -> A`, `B --> A`). `false` equals absent (SEQ-30/f).

### 10.2 sequenceMessageAlign (SEQ-31)

`sequenceMessageAlign` and `sequenceMessageAlignment` are the same (SEQ-31/e). Values:

- `left`: default.
- `center`: label centred on the midpoint of the two lifelines (SEQ-31/b: centre 70.53 for lifelines 21.83 and 119.23, both directions); with bars the midpoint is taken between the bar edges (left end `lifeline + 5 L`, right end bar left edge, i.e. `lifeline - 5 + 5 (L - 1)`; corpus Request_with_Comserver); the lines of a multi-line label are centred within the label block (corpus ack-ig Gateways2). Self-message labels stay at `x0 + 7` (SEQ-31/f).
- `right`: label right edge at the right lifeline - 17 for left-to-right messages and - 7 for right-to-left messages written with a forward arrow (SEQ-31/c: `back` ends 112.23 = 119.23 - 7); multi-line labels align as a block (SEQ-31/g).
- `direction`: left-to-right is `left`, right-to-left (forward spelling) is `right` (SEQ-31/d); `<-` spelling stays left aligned at lifeline + 17 (SEQ-31/i).
- Unknown values are ignored (SEQ-31/j); `sequenceReplyMessageAlign` is accepted with no effect on `-->` (SEQ-31/k).

### 10.3 lifelineStrategy (SEQ-32)

`solid` and `nosolid` are accepted and change nothing: lifelines stay `5,5` dashed in all nine probes. Ignore.

### 10.4 style strictuml (SEQ-34)

- Filled heads lose the notch: polygon (0,-4) (10,0) (0,4) (SEQ-34/b, c, e, f). Other heads and groups, notes, bars unchanged (SEQ-34/g, h, c).
- No footbox for any participant kind (SEQ-34/b, e, i); actor figures and glyphs are as usual. `hide footbox` has nothing to remove (SEQ-28/f).

### 10.5 boxPadding, participantPadding (SEQ-33)

`boxPadding N`: the first box starts at `16 + N`, the gap from a box to the next head is `16 + 2N`, between boxes `12 + 2N` (SEQ-33/c N=20, SEQ-33/i N=50: 112; SEQ-33/g N=0 equals the default). `participantPadding`: ignored with a banner (1.4).

### 10.6 maxMessageSize (SEQ-35)

`maxMessageSize N` wraps each message label line (after explicit `\n`) greedily: a word moves to the next line when the line plus space plus word would exceed N (SEQ-35/b: `a message` 66.4, adding ` label` gives 100.6 > 100). A word longer than N stays alone (SEQ-35/e). `0` or a large N: no wrapping (SEQ-35/h, j).
Wrapped lines are separate `text`s (each word its own run, a `&#160;` run between words) at the label start, pitch 15.311; the shaft is 4.742 under the last line. The participant gap uses the widest wrapped line + 24 (SEQ-35/b observed 122.50, predicted 120.53: a +1.97 residual, unexplained). Self messages wrap too (SEQ-35/d). Notes and refs are not wrapped by it; `wrapWidth` wraps notes (SEQ-35/i, l). The autonumber stays one run (SEQ-35/k).

### 10.7 `sequence { }` block and flat names (SEQ-36)

`skinparam sequence { Name Value }` equals `skinparam sequenceName Value` (SEQ-36/i). Observed to act:

| Name | Effect | Probe |
|---|---|---|
| `ArrowColor`, `ArrowThickness` | shaft stroke colour and width; head fill follows colour (`ArrowThickness 3` gives `stroke-width:3`) | SEQ-36/a, i |
| `ArrowFontColor`, `ArrowFontSize`, `ArrowFontStyle`, `ArrowFontName` | message label font and the autonumber font; the pitch follows the line height (18 px bold: baseline 70.2, shaft 76.44) | SEQ-36/h |
| `LifeLineBorderColor` | lifeline `line` stroke colour | SEQ-36/b, j |
| `ParticipantBackgroundColor`, `ParticipantBorderColor`, `ParticipantFontColor`, `ParticipantFontSize`, `ParticipantFontStyle` | head and tail box, text; 18 px gives a 35.2 high box | SEQ-36/c |
| `ParticipantBorderThickness` | head and tail outline width | SEQ-36/l |
| `ActorBackgroundColor`, `ActorBorderColor`, `ActorFontColor` | actor figure fill, outline, name | SEQ-36/d |
| `GroupBackgroundColor` (tab fill), `GroupBorderColor` (frame, tab, else line), `GroupHeaderFontColor` (tab text), `GroupFontColor` (secondary and else text) | | SEQ-36/e |
| `GroupBorderThickness` | the frame only (tab stays 1.5) | SEQ-36/l |
| `GroupHeaderFontSize`, `GroupFontSize` | tab text (13 bold) and secondary or `else` text (11 bold); the secondary text sits lower by its extra ascent (corpus tewhatuora, decision 0070) | corpus |
| `ControlFontSize`, `EntityFontSize`, `BoundaryFontSize`, `DatabaseFontSize`, `ActorFontSize` | the name of that kind (14 by default); `ParticipantFontSize` does not reach them (corpus tewhatuora, decision 0070) | corpus |
| `DividerBackgroundColor`, `DividerBorderColor`, `DividerFontColor`, `DelayFontColor` | divider and delay | SEQ-36/f |
| `BoxBackgroundColor`, `BoxBorderColor`, `BoxFontColor` | box | SEQ-36/g |
| `skinparam note { BackgroundColor BorderColor FontColor }` | note | SEQ-36/k |
| `skinparam sequenceReference { BackgroundColor BorderColor FontColor HeaderBackgroundColor }` | ref | SEQ-36/k |
| flat `participantBackgroundColor`, `participantBorderColor`, `actorBackgroundColor` | same as the block names | SEQ-36/n |
| `participant<<svc>> { BackgroundColor }` | participants with that stereotype only | SEQ-36/m |
| `roundCorner N` | head `rx=ry=N/2` | SEQ-36/p |
| `ParticipantShadowing true` | shadow filter on heads | SEQ-36/o |
| `skinparam activation { BackgroundColor BorderColor }` | **no effect** on the bar | SEQ-36/j |
| `LifeLineBorderThickness`, `BoxBorderThickness` | no visible change in the probe | SEQ-36/l |

### 10.8 actorStyle (SEQ-37)

`awesome`: filled head circle r=16 on a rounded body `path` 54 wide, head 72 high (canvas +2); `hollow`: small figure (head circle r=4.5, body `path` shaped as a cross with a hollow base), name above the glyph (canvas -54 at a footbox); `stick` and unknown values: the default figure (SEQ-37/b, c, g, i). Colour fills head and body (SEQ-37/d, e); multi-line names and stereotypes work in all styles (SEQ-37/f, j); `hide footbox` works (SEQ-37/h).

## 11. teoz and parallel messages (SEQ-40)

- Corpus: `&` rows share the row of the previous message (label baselines equal, autonumbers still count) and a note after a `&` message sits on that row; `skinparam Note<<name>> { FontSize 14 FontName Consolas }` styles a note written `note left <<name>>` (corpus fhir-cow-ig ex7).
- `!pragma teoz true`: on every probe where both can be compared the output equals classic mode apart from ids and `data-source-line` (SEQ-40/a with b; also e, f, g, h, i, p, q). A renderer that ignores the pragma matches the oracle on everything probed. The oracle's configuration does not honour teoz: all 18 corpus files render identically without the pragma (17.1).
- `&` at the start of a line puts that message on the previous message's row (`M` equal, pitch of one row): SEQ-40/c, k (three in a row), n. It works without the pragma (SEQ-40/n, t) and on notes (SEQ-40/s). When the second message is a self message the first is lowered by 2.5 (73.3 against 70.8, SEQ-40/o).
- `{name}` before a message and `{a} <-> {b} : text`: a vertical arrow with heads at both ends (notched polygons) spanning from `M_a + 2` to `M_b - 2`, label to its right at the vertical middle; the right-hand message ends are +5 further (SEQ-40/d, m, r). The arrow x is the mean of the four end lifeline x (start message from and to, end message from and to): 57.19 on SEQ-40/d (`(A + B + C + A) / 4`) and 55.46 on SEQ-40/m (exact, decision 0090). The line and the text are written twice, before the lifelines and after the messages; the heads are 10 long and 8 wide, 6 notched.
- Nested boxes: outer 16 to 112.73, inner 53.82 to 112.73, heads inset (SEQ-40/e); same output without the pragma (SEQ-27/i).
- `!pragma teoz false` is accepted (SEQ-40/j).

## 12. Formulae and residuals

| # | Quantity | Formula | Residual | Probes |
|---|---|---|---|---|
| F1 | Lifeline distance of neighbours | `max(w1/2 + w2/2 + 10, wMax + 24)` (+5 if the target is activated and label-driven) | max 0.001 on 47 plain pairs; the 15 non-conforming probes are explained: bars (+5), hidden labels, create, links split into runs, other newpage pages | SEQ-07, 08, 10, 17, 30, 31 |
| F2 | First message line | `40.488 + 15 + 15.311 L` | 0.005 | SEQ-07/b, l, SEQ-08/d |
| F3 | Message pitch | `15.311 L + 14`, `+ 13` after a self message | 0.01 | SEQ-07, 08 |
| F4 | Note height and next message | `h = 10 + 15.311 L`; next `M = noteTop + h + 26.311` | 0.005 | SEQ-21/a, g, o |
| F5 | Group frame | tab `45 + wB13`; frame bottom `M_last + 8`; next message `bottom + 35.311`; right = max(...) + 16 | 0.01 | SEQ-19 |
| F6 | Box | `max(headsSpan + 8, wB13 + 14 + 10 n)` | 0.01 on 14 probes | SEQ-27 |
| F7 | Autonumber label x | `xNumber + wNumber + 4` | 0.1 | SEQ-17, 18 |
| F8 | Divider | box `wB13 + 18.29` wide, 23.311 high, top `M + 18`, next message `M + 72.62` | 0.005 | SEQ-24 |
| F9 | Ref | width `max(63.92, w12 + 8)`, height `39.44 + 14.133 (L - 1)` | 0.01 | SEQ-23 |
| F10 | Delay | band 28 or 40.95 (+ 12.96 per extra line) | 0.01 | SEQ-25 |
| F11 | Banner | height `5 + 11.64 n`, content shift `height + 5` | 0.01 | SEQ-22/d, SEQ-33/b |
| F12 | Canvas | width `floor(maxX + 10) + 1`, height `floor(maxY + 10) + 1` (defaults.md 3) | exact | all |

## 12a. Text and drawing evidence from the corpus (decision 0060)

- A blank run is a text: `""mono"" **bold**` writes `mono`, ` ` (plain, no `textLength`), `bold`; a label ending in `\n` (and a title block whose last line is blank or a tab) keeps that last line as one space (bold in a title), and `\n\n` writes one space for the empty line.
- A colour tag does not span lines: after `<color X>text\n <color X>more` the leading blank of line two is a plain-colour text of its own.
- `..text..` as a whole one-line label: `text` between two dotted rules of 7 px (`stroke-dasharray:1,2`, message colour) 4.4 above the baseline; the label is 14 px wider. A label with a `\n` keeps the dots as text (corpus Zorgviewer).
- `skinparam usecase { ArrowColor X }` colours sequence arrows and heads; it beats the default arrow colour but not `ArrowColor` of `sequence`.
- Coloured `else` branches: neighbouring sections of the same colour are one shape; a middle section is a `rect` with the section fill, `fill-opacity` and the colour with its alpha as eight hex digits for the stroke (`stroke:#34738D4E;stroke-width:1`); first and last sections are paths without outline.
- `control` participants draw the arrow glyph in the border colour (fill and stroke).
- `data-qualified-name`: letters, digits, `_`, space, `.` and `-` stay, anything else (`( ) : ' @ / \` and non-ASCII) is `.`.
- `!theme plain` (stored output of two corpus files): participants and notes white with black outlines of width 1, lifelines and arrows black, width 1, font family Verdana, canvas `#FFFFFF`; the head height is 27.015 (not 30.488), which is not reproduced.

## 13. Corrections to defaults.md

- A right-to-left message's label starts at the left lifeline + 17, not +12 (3.2). The "12 after the tip" statement was a mis-reading of one case.
- A frame's `group` tab shows the title, not the keyword; the 49.284 mystery of the tab width is `45 + wB13(title)` (6.2).
- `lifelineStrategy` has no visible effect on this oracle (10.3); `participantPadding` is ignored with a banner (1.4).
- `destroy` keeps the tail box (4.4).

- Activation: a bar opened by the sender of a self or ordinary message shifts the message label by 5 and the next gap by 5; an `activate` on a participant not on the last message row starts 8 below the cursor (decision 0040).
- `skinparam Padding N`: heads grow `2N` (text offset `N`), each message row `2N` (label `+N`, numbered `+3N`), non-empty group branches `2N`, delays `2N`; the banner lists it (decision 0040).
- A top legend sits 17 below the title band and the body 8 below it; footbox furniture counts database and actor tails 25 shorter than drawn (caption/footer 25 higher than the lowest tail), decision 0040.

## 14. Unmeasured and open

- Full diagram-type inference for input that mixes sequence statements with the statements of other kinds; names with other punctuation (`+`, `/`, `@`) unquoted.
- Autonumber formats with HTML other than `<b>` and `<font color>`; the exact meaning of `.` in a format; `inc` with letters beyond A and B; `autonumber stop` combined with multi-level numbers.
- Skinparam names not in 10.7 (fonts of dividers, delays, groups, notes, refs, boxes; `Shadowing` of groups and notes; `ActivationBackgroundColor` style names), stereotype-scoped forms beyond `participant<<svc>>`, themes.
- `note over` with four or more participants; `note across` width rule beyond SEQ-22/a; notes on `create` and `destroy` rows; `wrapWidth` inside groups.
- Footbox of kinds with tall tails under `hide footbox` beyond actor and database; `hide unlinked` with groups and boxes.
- Activation: bars across newpage pages beyond SEQ-39/e; bars with notes `over` the participant; `return` inside groups.
- `create` with an unlabelled message (the 21.31 head offset is measured with a label only); `create` and `destroy` inside groups.
- Delay with groups deeper than one level; spacing inside boxes; dividers in nested groups.
- `maxMessageSize` exactly equal to a line width (tie rule); non-Latin text; the +1.97 residual in 10.6; the `.` in autonumber formats.
- Teoz proper does not exist in this oracle (17.1); the open items are the parallel-row and box rules of section 17.
- Reversed-arrow and alignment interactions beyond SEQ-30 and SEQ-31 (`center` with `<-`; the below-arrow rule for `-->>` reversed).
- Legend, header, footer, caption, title around a sequence (SEQ-41, COM-*); `scale`, `dpi`, themes (STY-*, PRE-*). Limits and untrusted input (SEC-*, ERR-*): only accept or reject is recorded here.

## 15. Case index

All folders are `testdata/features/sequence/<id>-<slug>/`. Error blocks are named in the cell.

| Feature | Folder | Images |
|---|---|---|
| SEQ-01 | `SEQ-01-participant` | a-plain, b-alias, c-order-decl, d-redeclare, e-quoted-multiline, f-quoted-in-message, g-keywordlike-names, h-unicode-punct, i-empty-name-error (error), j-dup-alias-error |
| SEQ-02 | `SEQ-02-actor` | a-actor, b-actor-alias, c-actor-colour, d-actor-multiline, e-actor-only |
| SEQ-03 | `SEQ-03-participant-kinds` | a-database, b-control, c-entity, d-boundary, e-collections, f-queue, g-long-names, h-mixed-heights, i-kind-colour, j-kind-multiline, k-kind-stereotype, l-no-footbox-kinds |
| SEQ-04 | `SEQ-04-implicit-participants` | a-s; j, l, m errors; d (state), h, r (class) are other kinds |
| SEQ-05 | `SEQ-05-participant-colour-stereo-order` | a, b, d-i, k-n valid; c, c2-c5, j errors |
| SEQ-06 | `SEQ-06-participant-multiline-body` | a, b, g-j valid; d description; c, e, f, k errors |
| SEQ-07 | `SEQ-07-messages` | a-m (g error) |
| SEQ-08 | `SEQ-08-self-messages` | a-l |
| SEQ-09 | `SEQ-09-arrow-heads` | a-h; c2, g errors |
| SEQ-10 | `SEQ-10-incoming-outgoing` | a-i, g3; d, d2, d3, g2 errors |
| SEQ-11 | `SEQ-11-arrow-colour-style` | a, b, c2, d, e3 (error), f-i, k; c3, e2, j errors; two `-undeclared-is-class` cases |
| SEQ-12 | `SEQ-12-activation` | a-m, o, p (n error) |
| SEQ-13 | `SEQ-13-activation-shortcuts` | a-k |
| SEQ-14 | `SEQ-14-autoactivate` | a-g |
| SEQ-15 | `SEQ-15-return` | a-g (h error) |
| SEQ-16 | `SEQ-16-create-destroy` | a-f, h-k (g error) |
| SEQ-17 | `SEQ-17-autonumber-plain` | a-l |
| SEQ-18 | `SEQ-18-autonumber-formats` | a-n, p (o error) |
| SEQ-19 | `SEQ-19-groups` | a-z (e-par-err-and, t, u, y errors) |
| SEQ-20 | `SEQ-20-group-secondary-label` | a-l |
| SEQ-21 | `SEQ-21-notes` | a-w (f2, t errors) |
| SEQ-22 | `SEQ-22-note-variants` | a-i |
| SEQ-23 | `SEQ-23-ref` | a-j (h-ref-colour-err) |
| SEQ-24 | `SEQ-24-dividers` | a-j |
| SEQ-25 | `SEQ-25-delays` | a-k (k is a description diagram) |
| SEQ-26 | `SEQ-26-spacing` | a-i (j error) |
| SEQ-27 | `SEQ-27-box` | a-r, s0-s8, t0-t5, u0, u1 (m error) |
| SEQ-28 | `SEQ-28-hide-footbox` | a-j |
| SEQ-29 | `SEQ-29-hide-unlinked` | a-c, e (d-all-unlinked-err error) |
| SEQ-30 | `SEQ-30-response-below-arrow` | a-l |
| SEQ-31 | `SEQ-31-message-align` | a-k |
| SEQ-32 | `SEQ-32-lifeline-strategy` | a-i |
| SEQ-33 | `SEQ-33-padding` | a-j (banner on every participantPadding image) |
| SEQ-34 | `SEQ-34-strictuml` | a-i |
| SEQ-35 | `SEQ-35-max-message-size` | a-l |
| SEQ-36 | `SEQ-36-sequence-skinparams` | a-q |
| SEQ-37 | `SEQ-37-actor-style` | a-j |
| SEQ-38 | `SEQ-38-links` | a-r |
| SEQ-39 | `SEQ-39-newpage` | a-h (several images each) |
| SEQ-40 | `SEQ-40-teoz` | a-t; round 7 in 17.12 (`SEQ-40-parallel-rows`, `-parallel-notes`, `-anchor-durations`, `-anchor-dotted-error`) |
| SEQ-41 | covered by COM-* | not probed |

## 12b. Round 3 evidence (decision 0090)

- Creole: `*text` (one star, no space) at the start of a note line is a bullet (corpus gender-harmony dicom-2); `**x**` stays bold. A blank before doubled stars (` **  System  **`) makes bold markers, not a nested bullet; without the blank (`** Pharmacy **`) it is a nested bullet whose text keeps the trailing `**` (corpus hl7-be medication).
- A `[[` whose text up to the next `]]` contains another `[[` is no link: `[[https://a.pdf] one two] [[https://b.pdf]]` shows the first part as text (`//` pairs inside it are italic) and links only the second (corpus IHE PCC.PCS).
- A table row broken with `\n` goes on in the following lines until one ends with `|`; each cell then has several lines and the row is as tall as its tallest cell (corpus aphl-chronic-ig).
- `#motivation` is `#CCCCFF`.
- The `skinparam ParticipantPadding` banner widens the canvas: the banner rect (x 8, width text + 10) ends 12 short of the canvas width; the six lines are 11.6406 apart (SEQ-33/b, e, f, h, j).
- A numbered message with no label draws the number and then a plain blank text; the label width counts `number + 4 + width(" ")` (SEQ-17/d: 40.689 between lifelines).
- `A ->x A`: the cross on a self message is centred 10 right of the tip (SEQ-08/g).
- `A -> B ** : x` creates B at that row exactly as `create B` does (SEQ-13/c).
- A header alone: the heads start 12.777 below the canvas top (SEQ-39/f), 10 less than the title rule would give.
- A multi-line `title` block keeps the trailing blanks of each line for the width and the centring; they are not drawn (corpus fhir-cow-ig ex1).
- Probes the oracle draws as another kind: SEQ-04/d (state), h and r (class), SEQ-06/d (class), SEQ-11/c and e (class), SEQ-25/i and k (description). They cannot match in tier 0 or 1.


### Round 4 corrections (decision 0100)

- Global `skinparam Padding N`: group tab +2N (width and height), numbers +N (self +2N), title text +N and body +2N, first group branch +2N, no group end pad. This supersedes earlier Padding wording.
- A frame with a divider starts 16 left of the lowest head; a ref over one head starts 2 inside the head edge; box canvas margin is 6.


### Round 5 corrections, lane L (decision 0130)

Evidence: stored official SVGs of the corpus (no oracle runs); each rule names the files it was fitted on.

- `rnote` holding a creole list is drawn like a `note` (path with fold, `w + 20` wide, bullets as `ellipse` r 2.5, list text 12 in); a plain `rnote` stays a `rect`. A short-form `rnote` leaves 2 less before the next row than a note (gh-dicom-2). The gap to the next lifeline after a framed `note right of` the right-most participant of the frame counts the note's real start (after a self message: label end + 12; with a bar: `5 L + 5`) instead of 5 (gh-dicom-2: 116 from the lifeline).
- A bar opened by `activate X #colour` after a `deactivate` of a participant that is neither end of the last message loses its colour (white, `#FFF`) (gh-dicom-2: `pet -> dose`, `deactivate PACS`, `activate dose`).
- A group body background with an alpha and `else` branches but no branch colours is one `rect` with the alpha in `fill-opacity` and in the stroke text (`stroke:#EEEEFF50`), not section paths (tewhatuora contribute-write-workflow).
- Inline SVG sprites: `sprite name <svg ...>` and `<$name>` in a label or note. The token is one unit as wide as the sprite's `width`; the oracle draws its `path` elements converted to absolute `M L C Q A` (no `Z`, subpaths restart from the start point), filled with the text colour, top 13.245 above the baseline of 13 px text, scaled with the font size, and the text before and after it as separate runs with the blank between kept as its width. A line with a sprite is as tall as the sprite requires above the baseline (ascent raised to 13.245; line height grows by the same) (ELGA patient_journey_overview).
- `A <- A` on an activated lifeline: loop, tip and label move left by 5 per bar level. When it is the left-most thing in its frame the frame starts 16 left of the label and at least 9 right of the previous lifeline: next lifeline distance `labelWidth + 32 + 5 L` (HL7 comm-rest-request).
- A participant first named by `activate`/`deactivate` and declared later (`participant X as "Y"`) keeps its plain name but takes the declaration's place in the row (nuts-foundation GFI-001, GFI-003).
- `skinparam Padding N` (further to round 4): a note is `2N` wider and `2N` taller (the next row moves `2N`), its text moves `N` right and `N` down; a box title moves `N` down, the heads of a box move `4N` lower, the box edge is `N` further from the first head and `2N` wider, its bottom `2N` lower; an actor head is `2N` wider with its label `N` higher; a tail label of an actor is `N` lower; the blank text of a numbered message without label sits `2N` further right; the next lifeline after a self message in a box needs `4N` more; a message into a bar it opens adds the number padding (`4N`) to its lifeline distance (ehealthsuisse ch-epr-fhir, ch-health-dossier; fhir-subscription-backport channel-email).
- A self message that opens a bar (`A -> A ++`) moves its label and loop by 5 per new level and the next lifeline distance counts it; a box with a wide title starts half of the extra width before its first head (fhircast ContentExchange*).

### Round 5 corrections, lane K (decision 0120)

- 8.1/8.2: a note over two participants or across is max(text + 20, outer head extent - 10) wide, centred 0.5 left of the lifeline midpoint; text stays at the narrow position unless `NoteTextAlignment left`; frames use the narrow width. A note left that does not fit shifts all lifelines.
- 10.5: `boxPadding N`: first box at 16+N, 2N more between boxes.
- Blank note lines next to table rows are nbsp lines; a blank between two table rows is empty.
- A linked line among plain lines of a head is centred. Numbered `..text..` labels keep the text at the plain position, rule in the number gap.
- `create Name as Alias` places the head at the message row. A self message ending a frame skips the next-lifeline clearance when a `note left` follows.

## 16. Round 6 rules (decision 0140)

Padding adds 2N to a self-message gap (4N when numbered) and to an empty last else; boxes do not widen with Padding and the box bottom adds 2N; the actor figure shifts by 2N. A right note followed by `activate` of its participant sits one bar level in. A note after a self message uses a 23.5 tail. A bar-less last-participant self label widens its frame to label end + 21 + Padding when the bar opened inside the frame. Left notes of box members pull the box edge to 9 before the note. Drawing follows walk order. Ordered-list indent unit is the marker width times 4/3. See decision 0140 for the evidence and the open items.

## 17. Round 7: teoz, parallel rows and the remaining corpus failures (decision 1322)

Evidence: the oracle (PlantUML 1.2026.10, smetana layout, SANDBOX) on the 16 case folders listed in 17.12, and the 82 sequence corpus files that miss T2 in `testdata/corpus/baseline/scorecard.json` (761 sequence files: T0 761, T1 760, T2 679). Positions are in px; `M` is the shaft y of a one-line message, `L` the number of label lines, and the plain first message is `M = 55.49 + 15.311 L`.

### 17.1 `!pragma teoz true` does nothing in this oracle

- The 18 corpus files that carry the pragma render **identically** (modulo element ids and `data-source-line`) when the pragma line is removed. Probes SEQ-40/a-t agree. `&` rows and `{a} <-> {b}` arrows work with or without it; `!pragma teoz false` is accepted. So there is no second layout engine to build: every teoz failure in the corpus is an ordinary cause listed in 17.2.
- Of the 18 files, 8 pass T2 (care-services-use-case-1/2, gfi-001/003/004/005/006, localization-internist-registration). The 10 failures are: four with `&` rows (overview-task-negotiation-1-2, 1-2-3, overview-getting-data-from-careteam-members, workflow-base-f), payload-comparison (`create` with `skinparam Padding`, `&`), Checklist-Epic (box), NutsXzorgviewer and Security-Design-seq (nested boxes, `destroy`, wide notes), usecase-medicationschema-3 (`create`, delay), localization-cardiologist-search (notes with `'` lines, dividers).

### 17.2 Where the 82 files fail

A file lists every construct it uses, so the counts overlap (a file can be in several rows). "Flat" is the number of those files whose first divergence is horizontal only (no vertical drift once the arrowhead-vertex order artefact is ignored: 51 of the 82 files are flat, 31 drift).

| Construct present in a failing file | Files | Flat | Rule |
|---|---|---|---|
| `box` (nested: 3) | 34 | 19 | 17.5 |
| `note over` | 28 | 14 | 17.5, 8.1 |
| dividers `==` | 27 | 14 | 8.3 (no new rule; always together with another row) |
| `create` or `**` | 22 | 15 | 17.6 |
| delays `...` | 17 | 11 | 8.4 (as above) |
| `skinparam sequenceMessageAlign` other than left | 12 | 9 | not a cause (rides along); no rule change |
| tab characters | 12 | 5 | 17.9 |
| `legend` | 10 | 10 | 17.8 |
| `skinparam roundcorner` / `actorStyle` | 9 / 7 | | not causes |
| group, `else` or `loop` titles containing `\n` | 7 | 2 | 17.7 |
| `endnote` or `endbox` closing forms | 6 | 3 | 17.10 (the notes inside carry tabs) |
| `&` parallel rows | 5 | 1 | 17.3, 17.4 |
| `[hidden]` arrows | 5 | 4 | not a cause on its own |
| `destroy` or `!!` | 3 | 0 | 17.6 |
| `!theme` (the two JohnMoehrke testMermaid files) | 2 | 0 | out of scope here (STY): the theme changes the head and lifeline geometry by 5 px |

First vertical divergence of the 31 drifting files: `&` rows +72 to +144 (overview-task-negotiation x2, careteam-members, workflow-base-f); title or group title with a second line -15.31 (ex6, ddcc workflows, subscriptions-general) and -25.25 (CCG image17: a `loop` title with `\n`); a destroy row -18 (ITI.VHL ActorsAndTransactions); a `create` after `skinparam Padding 2` -4 (workflow-r4, r4b); smaller drifts of 0.7 to 3 px (CCG image7 and image8, consent-sequence, actor-sequence, write_summary_list_error, 3_02_write_tcu) and one -60.93 (dicom_sr_measurement_report) are **not yet attributed**.

### 17.3 Parallel rows (SEQ-40-parallel-rows, SEQ-40-parallel-notes)

- A message that starts with `&` joins the row of the message before it; the row is as tall as its tallest member, no further rows are added. Several `&` can follow one message (all share the row). The autonumber counts every member. What an earlier member does on its shaft (an activation bar start, a `!!` cross, the head of a `create`d participant) is on the row's final shaft, so a taller later member moves it too. A frame, divider, delay, reference or a new branch ends the row: an `&` after one of them is a message of its own (our rule: the oracle was not probed at these boundaries; decision 1326).
- Plain rows (no self message): both shafts sit at `S = max(M_first, M_second)` where each `M` is the value for that message's own line count. A one-line message next to a two-line one therefore sits at the two-line value (b, c: 86.109); the next message is at `S + 29.311` for one line, i.e. the same pitch as an ordinary message of the same height.
- A self message in a row: the self loop **starts 2.5 above** the row's shaft, `S = max(M_other, M_self + 2.5)`, and the next message is at `selfTop + 42.311` for a one-line self message, whatever the other member's height (e, f, g, i: self top 70.799, other 73.299, next 113.109; d: 4-line message 116.73, 2-line self top 114.23, next 156.541; j: 3-line self top 101.42, message 103.92, next 143.73). The 2.5 applies whichever member is first.
- Heights are decided per row, not per message: a 2-line label in the second member lowers the first member too (c).
- A note joined with `&`: the note is **centred on the row's shaft**, `h = 10 + 15.311 n` for `n` text lines, row shaft `S = max(M_prev, M_prev - 16.312 + h/2)`, and the next message is at `noteTop + h + 26.311` (h_msg_note: shaft 70.799, note top 58.14, next 109.765). Left, right and `over` notes behave the same (SEQ-40-parallel-notes m3, m4).

### 17.4 Anchors and duration arrows (SEQ-40-anchor-durations)

- `{name}` in front of a message names its shaft y. `{a} <-> {b} : text` draws a vertical double-headed arrow from `M_a + 2` to `M_b - 2` (arrow heads 10 long, 8 wide) and takes **no vertical space** of its own.
- Its x is the mean of the four lifeline x values of the two messages' ends (start message from and to, end message from and to); the label starts 4 to the right of the arrow, vertically centred. The arrow and the label are written twice, before the lifelines and after the messages.
- On a self message the shaft value used is the loop's top line **+ 2.5** (b: loops at 70.799 and 142.42 give an arrow from 75.299 to 142.92). Cases c (multi-line labels), g (inside a group) and h (with notes) follow the same rule; they are recorded, not reduced further.
- `{s} --> {e}` (dotted form) is a **syntax error** (SEQ-40-anchor-dotted-error); only `<->` is accepted.

### 17.5 Boxes: nesting and padding (SEQ-27-box-nested, SEQ-27-box-title-pad, SEQ-21-note-over-wide)

- Each level of nesting adds one title row: the heads sit `20.311 x depth` below the top (head top 30.311, 50.621, 70.932 for depth 1, 2, 3, taken from the deepest level of the diagram so every head is on one line). Every box has its **own top** (`y = 11 + 20.311 x (depth - 1)`) but all nested boxes **end at the same y** (lifeline end + 8); a box inside a box is not shorter at the bottom (a: outer 11 to 196.2, inner 31.311 to 196.2; e: three boxes, tops 11, 31.311, 51.621, bottom 200.219).
- Horizontally the inner box starts 6 after the right edge of the previous head and the next head or box starts 16 after its right edge (10 plus 6); the outer box surrounds with 4 on each side of the heads (head left = box left + 4, a: outer x=16, A at 20). When the inner box is the last thing inside the outer one, the two right edges coincide (c: both end at 368.63).
- Box width is `max(headsSpan + 8, wB13(title) + 14 + 10 n)` (8.6), applied to the heads it holds; when the title is wider the surplus is split evenly left and right around the heads (d: a 22.05 wide head gets 18.43 on each side with the 'Inner' title). For an outer box the padding is symmetric around **everything inside it, inner boxes included** (c: outer 111.28 on each side of the head span, A at 127.279 and the inner box's right edge at the outer's right edge); the inner box then has what is left (6 after A, B at 235.3).
- With two or more boxes in one diagram each keeps its own padding and the participants between them keep the 16 gap (SEQ-27-box-title-pad a: box 1, `EER`, box 2 at 142.7, 283.0, 357.2). `endbox` closes a box too (17.10).
- A note over a participant that is wider than the room it has is drawn from x=15 and the lifelines move right until the note is centred on its participant: note 15 to 459 for a 444 wide note over `B` (SEQ-21-note-over-wide a), lifelines A, B at 201.454 and 237.28; the canvas is the note's right edge + 16. When the participant is far enough right (a long head name before it) nothing moves (c: note 53.254 to 497.254). Inside a box the box widens to contain the note and the heads move with it (the corpus failures in 17.2 with `box` and `note over` fail on this).

### 17.6 create and destroy extras (SEQ-16-create-head-offset, SEQ-16-destroy-rows, SEQ-16-destroy-after-delay, SEQ-16-create-reverse-error)

- The head of a created participant is placed so that its top is `M - 21.311 - 15.311 (L - 1) - 2P`, with `L` the lines of the creating message's label and `P` the value of `skinparam Padding` (0 by default). So a one-line message has the head 21.311 above the shaft (4.4), a two-line one 36.62, a three-line one 51.93; `Padding 2` adds 4 (workflow-r4 fails by exactly 4). The head top is always the previous row's shaft + 8 (+2P), which is what the first value says. The same in groups and after `else` (d, e, g), with autonumber (h), for `create actor` (j) and for `create Name as Alias` (f).
- `create X` followed by anything but a message **to** X gives `Put a message to "X" immediately after its create command` (SEQ-16-create-reverse-error: `C -> A` after `create C` is an error).
- `destroy X`: the cross is 18 square, drawn in `#A80036` with stroke 2, centred on X's lifeline.
  - If X took part in the last message statement (notes do not count, a `destroy` of another participant does not count), the cross is centred on that message's shaft and takes no row (a, c, h in a group, g after a note).
  - Otherwise the destroy gets **its own row**: the cross starts 8 below the current cursor (the last shaft, or the end of the last frame/divider: 6 below a frame's bottom edge in b; 43.31 below the shaft of a divider in f), is centred 17 below it, and the next message is **18 lower** than it would have been (b: 192.73 against 174.73; f: 161.42 against 143.42; d, j).
  - The destroyed lifeline ends 8 below the cursor (`cursor + 8`), not at the cross centre: in e the second destroy is attached to `C`'s message (cross centred at 100.109) but `C`'s lifeline runs to 126.109 because the first destroy's row lengthened the cursor by 18. The tail box is still drawn.
- `destroy` straight after a `...` delay is an error (`'destroy' cannot immediately follow a delay`, SEQ-16-destroy-after-delay).

### 17.7 Multi-line group titles (SEQ-19-group-title-lines)

Baselines: a one-line `group Title text` has its first inner message at 131.42 (shaft of the message before: 70.799); a one-line `loop until done` or `alt Title text` the same.

- `group Title text\nsecond line`: the name has two lines and the first inner message is **15.311** lower (146.73, b).
- `alt`, `loop` and the other keyword frames: the text after the keyword is the comment (11 px lines). One more line adds **10.91** (`alt Title text\nsecond line`: 142.33; `loop until done in\n Apply Guideline Response`: 142.33; `group Title [comment\nsecond]`: 142.33), a third line adds **12.955** more (155.285, e of the `fs13` probes). Measured from the frame top: first inner message 48.62, 59.53 and 72.49 below it for one, two and three lines.
- An `else other\nbranch two` label adds **12.955** for its second line (the next message at 192.641 against 179.686). Two-line title and two-line `else` add up (203.551 in c).
- `skinparam defaultFontSize 18` scales the pitch and the heads: head top 10, heads 35.199 high, first message at 81.398 (f, g). The 10.91 and 12.955 increments there are not rescaled by a simple factor; take them from the probes.
- A wide title widens the canvas and moves participants as for dividers (8.3).

### 17.8 Legend in a sequence (SEQ-41-legend-canvas)

- `legend` ... `end legend` is a rounded rect (rx 7.5, fill `#DDD`, stroke `#000` 1), 26.488 high for one 14 px line, `textWidth + 22` wide, at **x = 17** regardless of `left`, `right` or `center` (a, e, f, h are identical); text at x=22.
- At the bottom (the default): top = tail bottom + 18 (137.287 for a footbox bottom of 119.287); with `hide footbox` top = lifeline end + 17 (105.799). Canvas height = `ceil(legendBottom + 18)` (182 and 151). Canvas width = legend right + 18.5 when wider than the participants (622 for a 586.66 wide legend), else unchanged.
- `legend top`: the rect is at y=17 and the whole diagram moves down by **51.488** (heads at 61.49, messages at 122.287, canvas height unchanged at 182 for one message).

### 17.9 Tabs (SEQ-07-tab-stops)

- A tab inside a message label, note or title advances to the next multiple of 32.906 measured from the start of the text (that is eight spaces of the 13 px plain font; the bold 14 px of a title has 36.914, again eight spaces: so our rule is eight spaces of the run's own font, which is a derivation for any other size or family, not a measurement): a leading tab puts the text at start + 32.906 (a, b: 61.736 against 28.83), a middle tab puts the second word at the second stop (e: 94.642), a trailing tab adds to the canvas but not to the text position (c: width 166 against 152). The widened label takes part in the lifeline gap like any other label. Two spaces are not a tab (f).
- In a multi-line `title` block a tab-only line is drawn as one non-breaking-space line (16.49 below the previous, canvas 17 higher; SEQ-07-tab-stops h) and a tab at the start of the first line does not move it (h: text at 15, as with no tab); lines with one and two leading tabs sit at 38.29 and 51.91 (k, canvas 135) and an inline `title \tText` at 51.91 (j). This is not reduced to a rule: the four cases h to k record it. The three COW files whose titles begin with a tab line (ex2, ex6, ex7) fail on it.

### 17.10 Note bodies: common indent and comment lines (SEQ-21-note-indent, SEQ-21-note-comment-lines)

- A multi-line note body drops the **common leading whitespace counted in characters** (a tab is one character). The remaining leading spaces stay as spaces (4.113 each at 14 px), a remaining tab is a tab stop: lines `"\tPayer2 searches"` and `"  for details"` give the second line 4.113 right of the first (a, SEQ-21-note-indent); `"  line one"` / `"  \tline two"` give the second line a 32.906 offset (c).
- Lines in a note body that start (after the indent) with `'` are comments and are dropped like in the main text; a note whose first line is a comment starts at the next line (c, SEQ-21-note-comment-lines).
- `endnote` and `end note` close a note alike; `endbox` and `end box` close a box alike (the corpus files with `endnote` fail on the tab indent above, not on the keyword).

### 17.11 Ranked fixes for an implementation session

Counts are files that contain the construct (upper bound); "repair" is the realistic number of T2 passes gained. Files overlap, so the sums are not additive.

| # | Fix | Files touched | Expected repair |
|---|---|---|---|
| 1 | Box geometry: nesting (17.5), title padding around the heads, note over inside a box | 34 (3 nested) | 12 to 20 |
| 2 | Legend placement and canvas in sequences (17.8) | 10 | 6 to 10 |
| 3 | Group title and comment line heights (17.7) | 7 | 4 to 7 |
| 4 | `create` head offset with `Padding` and multi-line labels (17.6) | 22 (6 direct) | 4 to 8 |
| 5 | Parallel rows: self, note, multi-line members, autonumber (17.3) and anchors (17.4) | 5 teoz + 1 | 3 to 5 |
| 6 | Tab stops and the note common-indent / comment-line rules (17.9, 17.10) | 12 + 6 | 4 to 8 |
| 7 | `destroy` rows (17.6) | 3 | 1 to 3 |
| 8 | `!theme` mermaid for sequences | 2 | 0 to 2 (STY) |

**The 95% bar.** The rule-based family is 799 of 900 at T2 (88.8%); 95% needs 855, 56 more. Sequence holds 82 of the family's 101 failures. Items 1 to 7 give an expected 34 to 61 repaired sequence files, so the family lands between 833/900 (92.6%) and 860/900 (95.6%): **reachable only at the optimistic end, and not from sequence alone with certainty**. The other 19 family failures (activity, description) must supply the difference if the sequence fixes land at the low end. About 12 sequence files remain unattributed (17.2); they need an implementation session to diff after items 1 to 7 land.

### 17.12 Round 7 case index

All under `testdata/features/sequence/`; images are the block names.

| Folder | Images |
|---|---|
| `SEQ-40-parallel-rows` | a-j |
| `SEQ-40-parallel-notes` | n1-n5 (amp, plain, short), m, m2-m4 |
| `SEQ-40-anchor-durations` | a-h, j |
| `SEQ-40-anchor-dotted-error` | i (error) |
| `SEQ-16-create-head-offset` | a-j (create in groups, kinds, aliases), a_padding to e_ls |
| `SEQ-16-create-reverse-error` | k (error) |
| `SEQ-16-destroy-rows` | a-h, j |
| `SEQ-16-destroy-after-delay` | i (error) |
| `SEQ-19-group-title-lines` | a-e (titles), a_fs13 to g_fs18 (comment lines) |
| `SEQ-27-box-nested` | a-f |
| `SEQ-27-box-title-pad` | a-c |
| `SEQ-21-note-over-wide` | a-f |
| `SEQ-21-note-indent` | a-d |
| `SEQ-21-note-comment-lines` | a-d |
| `SEQ-41-legend-canvas` | a-h |
| `SEQ-07-tab-stops` | a-k |

### 17.13 Corrections and additions found while building round 7 (decision 1323)

These replace or sharpen the matching statements above; the numbers are checked by the round 7 cases.

- **Boxes (17.5).** A self message's label widens its box to `loopOut + 12` (not 20). A box that holds other boxes takes
  its padding from the natural gaps inside it and surrounds all of them; an inner box that holds the outer box's last
  head ends at the outer box's right edge. Each nesting level lowers every head by 20.311.
- **Create (17.6).** The gap before a created participant needs only the head's half width beyond the label (no extra
  constant). A created head is written at its creating message in walk order, not with the other heads. Its lifeline ends
  at least 11 below the head's bottom, and a created head taller than the rest (an actor) makes the head row taller.
- **Destroy (17.6).** `destroy X` takes the last message only when no group edge, divider, delay or reference came in
  between; the cross on its own row is centred 17 below the cursor and the lifeline ends 8 below it.
- **Group labels (17.7).** The tab height grows with the lines of the name. A multi-line secondary label places the first
  inner row at `max(tab, 2.31 + labelHeight)` below the frame top; a one-line 14 px label keeps the old `+1.098`. The two
  `defaultFontSize 18` probes (SEQ-19 f, g) are not reduced: the label offset is not linear in the font size (2.31 at
  11 px, about 3.1 at 14 px, about 6.0 at 18 px) and stay open.
- **Legend (17.8).** In a sequence `legend top` is placed like a titled block (17 down, body 8 below), and `legend right`
  puts the rect's right edge 17 inside the frame (TXT-08 e-sequence: x=50.364).
- **Anchors (17.4).** The lifelines end 20 below the lower end of the arrow. A self message's arrow end sits 50 right of
  its lifeline in the x mean. The canvas ends 0.6 past the right edge of the span label.
- **Tabs (17.9).** The stop is 32.906 in a plain run and 36.914 in a bold one (a title). A trailing tab does count: it
  moves to the next stop (this replaces the round 3 "trailing tab does not widen" rule; the corpus is unaffected). A
  multi-line `title`, `header`, `footer`, `caption` or `legend` block drops the leading whitespace its lines share, counted
  in characters, and then draws the remaining tabs (SEQ-07 k; a tab only on the first line does not move it).

## 18. Round 8: why the sequence T2 files miss, and what the extents are (decision 1330)

Evidence: oracle 1.2026.10, probes of this session in the folders listed in 18.9. All numbers are px at the default
fonts. This section replaces nothing; it adds the missing frame, box and lane-extent rules and ranks the work.

### 18.1 Grouping of the failing sequence files

Of the 71 sequence files whose stored output differs from the oracle in canvas width, a lane, a frame, a note or a box
(the vertical-only files are counted in 18.7), 17 have the same canvas width, 23 differ by 12 px or less and 31 by more.
The big differences are almost always several of the causes below added up along one row of lanes. Causes, with the
files each explains outright ("sure": the rule below reproduces every number of a probe that has the same shape) and
the files that probably contain it ("candidates", not checked line by line):

| Cause | Rule | Sure | Candidates |
|---|---|---|---|
| Frame right edge when a right note or note over is the widest thing in it | 18.2 | 4 (davinci-epdx and pdex `authorization-consent`, ex7, request-fulfiller-subscriptions) | 0 |
| Frame edges and lanes for a `note over` across several lanes | 18.3 | 3 (the three cow `messaging-rest` files) | 5 to 8 (IUA ITI-71, imaging workflow, actor-sequence, ex2, overview, usecase2-processflow, payload-comparison) |
| A delay that is wider than its frame | 18.4 | 3 (pharm-supply `usecase1`, `usecase-4-diagram`, `usecase-medicationschema-3`) | 0 |
| Box width: title padding kept when lanes widen, notes widen boxes, actors at box ends | 18.5 | 7 (medcomdk k1, k3, k4, k6_, k7, k8, k9) | 5 to 7 (dicom-sr inheritance, uc_3, uc3b, uc5, Checklist-Epic, ITI.PCF usecase3, RIVO-Noord) |
| Link text across lines in a head | 18.6 | 2 (hl7-eu `cooperation`, `cooperation2`) | 0 |
| Numbered label under `sequenceMessageAlign center` | 18.8 | 1 (medcomdk `x`) | 0 |
| Vertical only (same canvas width, rows differ) | 18.7 | 0 | 10 |
| Several of the above on one diagram | | 0 | about 20 of the 31 big ones |

Sure total: 20 files (the cow row is the shape of probes 3_4 and 2_4; the others match their probes to the pixel). Plus candidates: up to 20 more. The earlier triage tables that blamed autonumber for the
cow-ig and davinci-epdx files were wrong: those are the frame causes.

### 18.2 Frame right edge (checked in SEQ-19-group-note-right-extent a to l, SEQ-19-group-note-over-clamp)

- A group (or any frame) whose widest content on the right is a note ends **36 right of the note's text end**; the
  text end is the note left edge plus 6 plus the text width. Equivalently, left edge + text width + 42.
  Each outer frame adds 25 (b: 396.042, nested c: 440.042, the notes having moved 19 right).
  **Correction (decision 1335):** the 36 does not hold for a note written right after a self message of its lane
  (a `note right of` placed beside the self message's label): there the frame ends 29 past the text end (the
  older rule, kept: cow `ex1` to `ex8`, davinci `bulk-p2p-exchange`; 7 corpus files fail without it).
- This holds for `note right of` the last lane (a, b, g, l), `note over` the last lane (d), and `note over` all lanes
  (clamp b, c, d: 762.41 with a 686.41 text). It does not depend on an activation bar (g), a self message (l), or the
  lines of the note (f).
- A `note right of` the first lane puts the note 5 right of the lifeline; the frame then ends where the 36 rule says
  (e). A `note left of` a lane puts the note's right edge 5 left of the lifeline and moves the lanes right so the
  note starts at 34 (i: right edge 339 against the lifeline 344.216; j the same for the middle lane).
- The canvas ends **41.17 right of the note's right edge** when a frame encloses the note (a, b, c, d); 15.3 without a
  frame (h). The canvas is not derived from the frame edge: 19.96 past it in b, 19.27 in a.
- A `note over` wider than the lane span is centred on the span; the lanes move right until the note's left edge is
  15 (no frame) or 34 (frame at 13, nested: 53 with the outer at 13 and the inner at 32), see clamp a to e. In a frame
  the note left edge is therefore 21 right of the frame left edge, and 21.4 short of its right edge.

### 18.3 `note over` across several lanes inside a frame (SEQ-19-group-note-over-heads, 15 probes)

Six lanes P1 to P6 (names of different widths), one message `Pi -> Pj`, then `note over Pi, Pj : s` inside a group.
The note is a short text, so its width comes from the lanes it spans (122 for P1 and P2, 163 for P1 to P3, 351 for P1
to P4, and so on), centred on the lane span (to 0.3 px).

- Frame left. Let `hl` be the left head edge of the leftmost spanned lane. If the note's left edge is at or right of
  `hl`, the frame starts at `hl - 16` (never left of 13). If the note starts left of `hl`, the frame starts 9 right of
  the lifeline before that lane (3_4: 96.655 + 9 = 105.655; 2_4: 25.295 + 9 = 34.295), or at 13 when it is the first
  lane (1_2, 1_4).
- Frame right. The right head edge of the rightmost spanned lane plus 16 (1_2: 172.103 + 16 = 188.103; 3_4; 4_5).
  Cases where the note reaches farther right than that (2_6: 5.7 past; 4_6: 27.0 past) give 485.835 and 508.27: in
  4_6 the frame is 11.5 right of the note, in the 686-wide note of 18.2 it is 21.4 right. **Open:** the rule that
  separates these (the data are in the folder). Decision 1335 tried to fit one clamp to the stored numbers (the note at 21, 6 or
  16 right of the frame's left, a clamp relative to the previous lane, a clamp tied to the first head) and none
  explains 1_2 (29.0), 1_4 (19.0), 2_4 (45.3) and 3_4 (121.66) together. What the data do show: the note width is the
  heads span less 10, rounded down to a whole pixel, and the note is centred on the lifelines' middle (0.1 to 0.4 left
  of it); a note over P1 .. is not clamped at 34 when the lanes are already past it (corpus cow `messaging-rest`: 31.29).
- Lanes move right when a note over the first lanes would cross the clamp: the note left edge is 19 in 1_4 and 34
  in 1_3, against 29.6 in 1_6, where the head of P1 is at 29. **Open:** what decides 19 and 34.
- A lane to the right of the note moves with the note's extent (4_5: P6 at 468.549, against 445.786 in the others).

### 18.4 A delay inside a frame (SEQ-25-delay-in-frame a to j)

- A delay without text changes nothing (a, i identical frames). A short text (b) changes nothing.
- A delay text wider than the frame's natural width makes the frame cover `text width + 2 x 19.48`, centred on the
  midpoint of the leftmost and rightmost lifelines of the diagram, not on the frame's own lanes (c: text 235.952,
  frame 78.76 to 353.67, lifeline midpoint 216.214; the text starts 98.238).
- Nesting keeps the usual +19 / -25 (g: 159.62 to 299.45 around 178.62 to 274.45). The `alt`/`else` (h) probe is
  stored and is reproduced by the same rule.
- **General form (decision 1335):** a delay counts, for the frame around it, as a stretch centred on the middle of the
  outermost lifelines: 16 either side when it has no text, `text width / 2 + 19.48` either side when it has. The frame
  takes the union with the rest of its content (j: frame 189.84 to 285.49 = middle 205.84 minus 16, and the self
  message's end; corpus pharm-supply `usecase1`: the frame left is 22.6 left of its first lane for the same reason).
- The group label (`g`) moves with the frame's left edge (c: 93.757, against 193.624 when it is not widened).

### 18.5 Boxes (SEQ-27-box-lane-extent a to k, SEQ-27-box-title-span a to l, SEQ-27-box-actor-ends a to k)

- Default box: heads span plus 4.3 each side (88.316 = 80.32 + 8), centred on the heads. A longer message label into
  or out of the box moves the lanes but not the box width (a, c).
- Long title: the extra width is computed once, from the **natural** lane span (the heads 10 apart, no message labels),
  and added to the actual span plus 8: width = actual head span + 8 + extra, extra = title width + 14 + 10 n - (natural
  span + 8). (The values below are the stored ones; decision 1335 implements exactly this.) Examples: h (no label) 444.07 for a span of 79.72; g (label
  into the first lane, span unchanged) 444.07; i (inner label widening the span from 79.72 to 320.34) 684.697 =
  320.34 + 364.36, where 364.36 = 444.07 - 79.72. The box stays centred on the heads' span (g, h, i).
- A note inside the box widens it: right edge = the note's right edge + 9.75 (e: 473.99 / 483.738; k: 651.87 /
  661.615), left edge = the note's left edge - 9.0 (f: 47.76 / 38.764). The box is not clamped right of 16.
  The right rule applies to a `note right of` the **last** member of the box only; a note right of the first of two
  members leaves the box alone (corpus davinci-epdx `burdenReduction`). The lane after the box clears the box by 16.
- The box bottom is the lifeline end + the tallest head of the diagram + 7 (an actor tail is taller than a plain one,
  also when the actor is outside the box).
- An actor at either end of a box is measured from its name text, not its head: the box edge lies 4 beyond the name's
  half width (actor-ends a: lifeline 104.695 + 51.036 + 4 = 159.731; b: lifeline 71.036 - 51.036 - 4 = 16). One or two
  lines of name give the same edges (a = c, b = d); the left edge is never left of 16.
- Actor-last lanes outside a box (SEQ-02-actor-last-names): the actor lifeline is 113.489 right of 21.83 with `hello
  there` and the canvas ends the name's half width plus 10 right of it (175); two-line names do not change the lane
  (a = b); a plain participant with the same two-line name is 3 wider (c: 179).

### 18.6 Links across lines in a head (SEQ-38-link-multiline-blanks a to g)

A `[[url text]]` whose text has several lines is **left aligned** in the head, and the blanks at the start of a
continuation line count 4.43 each (text x 34.719 = 17 + 4 x 4.43 in b). The same text without the link is centred with
its blanks measured (a: 44.986; centring width = text + 4 x 4.43). Without leading blanks a link continuation line also
starts at the head's text left (c).

### 18.7 Vertical only differences and the rest

Ten files have the same canvas width and lanes and differ only in rows (channel-websocket, image17, first-contact,
registration, 3_02_write_tcu second image, workflows, overview-getting-data, overview-task-negotiation, ex6 order flips,
smart-anc `ref over`). They were not probed in this session and none of the probes above moves a row, so no file of this group is counted in
18.1 as repaired by any fix of 18.10.

### 18.8 Numbers, `sequenceMessageAlign` and the participant skinparams (SEQ-17-autonumber-lane-width, SEQ-33-participant-padding-lane)

- `autonumber` widens the label by the bold number plus 4: 12.575 for `1`, 21.151 for `10` (lane gap 229.918 plain, 242.493
  with `1`, 251.069 with `10`; reversed and self messages the same).
- `sequenceMessageAlign center`: the label of an unnumbered message moves 5 right of its left-aligned place when the
  lane gap was set by the label (d: 33.83 against 28.83); numbered, the number moves with it (c: 33.83 and 46.405).
  `x.plantuml` differed by 2.5 in the label and 5 in the arrow end on the actor lane: resolved in decision 1335: an
  `activate` of the target that comes after a `==` divider or a delay is not the bar of the message above it, so
  that message ends 6 short of the lifeline like any other.
- `skinparam ParticipantPadding N` is the banner of section 1 in every combination, with or without `!theme`
  (SEQ-33-participant-padding-lane b, c, d, h, i, k: canvas 404).
- The warning banner of section 1 stays at x 8, y 8 under `!theme plain`; only the diagram below it is indented (10, 5)
  and widened; the canvas is the banner's right edge + 12 when that is wider (k: 404).
- `skinparam ParticipantFontSize 20`: head width = text + 14, head height 37.555 (14 px: 30.488); the lane gaps are
  unchanged when a label sets them (e: 54.81 both).
- Two-line names: head width = the wider line + 14, height 46.977, the second line centred (g).
- `!theme plain`: head x 20 (not 10), y 15, head width = text + 10, height 27.015, Verdana, the lane gap rule unchanged
  (label + 24, j: 54.996), canvas ends 20 right of the last head and 15 below the footer (+1 rounded up).

### 18.9 Case folders of this round

| Feature | Folder | Images |
|---|---|---|
| SEQ-19 | `SEQ-19-group-note-over-clamp` | a-e |
| SEQ-19 | `SEQ-19-group-note-right-extent` | a-l |
| SEQ-19 | `SEQ-19-group-note-over-heads` | o_over_1_2 to o_over_5_6 (15) |
| SEQ-25 | `SEQ-25-delay-in-frame` | a-j |
| SEQ-27 | `SEQ-27-box-lane-extent` | a-k |
| SEQ-27 | `SEQ-27-box-title-span` | a-l |
| SEQ-27 | `SEQ-27-box-actor-ends` | a-k |
| SEQ-02 | `SEQ-02-actor-last-names` | a-f |
| SEQ-17 | `SEQ-17-autonumber-lane-width` | a-h |
| SEQ-33 | `SEQ-33-participant-padding-lane` | a-k |
| SEQ-38 | `SEQ-38-link-multiline-blanks` | a-g |

### 18.10 Ranked fix list for an implementation session

| # | Fix | Files repaired (sure / with candidates) | Where |
|---|---|---|---|
| 1 | Box width: padding from the natural span, note widening (+9.75 / -9.0), actor name edges (18.5) | 7 / 12 to 14 | `SequenceLayout` box pass |
| 2 | Frame left and right for `note over` several lanes (18.3, finish the two open cases first) | 3 / 8 to 11 | frame pass, lane pass |
| 3 | Frame right = note text end + 36 (+25 per level), canvas 41.17 after a framed note (18.2) | 4 / 4 | frame pass, canvas |
| 4 | Delay wider than the frame (18.4) | 3 / 3 | frame pass |
| 5 | Left aligned multi-line links with 4.43 blanks (18.6) | 2 / 2 | text layer for heads |
| 6 | `x.plantuml` (18.8) | 1 / 1 | label x |

Reaching the bar. The bar needs 855 of 900 rule-based files and the count now is about 810: 45 more. The six fixes repair
20 files for certain and about 30 to 35 if the candidates are the same causes. That leaves the bar within reach only
when nearly every candidate falls (about 840 to 845 is the likely result), and the last 10 to 15 files must come from
the vertical group (18.7), which this session did not specify, and from the SEQ-19 f and g font-size offset, which was
not probed either. On the evidence here, 95 percent from the sequence family alone is **not** assured; plan for 835 to 845.

### 18.11 Result of the implementation (decision 1335)

Fixes 1, 3, 4, 5 and 6 are built; fix 2 (`note over` several lanes in a frame) is not. The corpus sequence T2 count went
from 692 to 713 of 761 (T1 760 to 761), the rule-based family from 812 to 833 of 900 (bar 855). Two causes beyond the
list were found on the way: the delay rule generalises (18.4) and the plain theme moved the banner (18.8).

## 19. Round 9: the note clamp, frame edges, boxes and the vertical-only group (decision 1338)

Evidence: oracle 1.2026.10, probes of this session (folders in 19.10; each folder is one `case.puml` with several
`@startuml name` blocks, `official/<name>.svg` per block). All numbers are px at the default fonts. This section adds
to 17 and 18 and replaces nothing; where it corrects 18.3 it says so.

### 19.1 The 48 sequence files that still miss T2 (rule-based family 833 of 900, bar 855)

Verified by reading the stored official and our SVGs side by side (lane, frame, note and row deltas). "M" = the rule
below reproduces the numbers of the real file; "P" = the cause is isolated by a probe and the rule is given, the
whole file was not recomputed; "S" = same signature (lane deltas, frame and note kinds), cause not probed.

| # | Group (cause) | Files | Count |
|---|---|---|---|
| G1 | `note over` several lanes in a frame (19.2, 19.3) **M** | cow `messaging-rest-general-task-at-fulfiller`, `-at-placer`, `request-fulfiller-messaging-rest-task-at-placer`, cow `ex2-single-lab-order-flow-with-phlebotomist`, ehealthsuisse `IUA_ActorDiagram_ITI-71` | 5 |
| G1s | same family, single lane or less clear **S** | imaging `imaging_service_request_workflow`, aphl-chronic `surveillance-workflow`, `surveillance-workflow-measure`, `IHE multi_app`, `EMS push-processflow` | 5 |
| G2 | Vertical only, rule isolated **P** (19.6 to 19.8) | `smart-anc` registration and first-contact (dpi 300 height, `ref` label), nuts `overview-getting-data-from-careteam-members` and `overview-task-negotiation-1-2` (`&` note rows), `QRPH.CCG image17` (font size 18 frame header) | 5 |
| G3 | Notes over/near box members (19.5) **M for uc4, S for the rest** | RAD.IMR `uc3b`, `uc4`, `uc5`, ITI.PCF `usecase3-processflow`, ITI.mXDE `usecase-processflowC`, PIXm `uc_3`, `usecase2-processflow`, `QRPH.CCG image8`, `dicom_sr ... inheritence_sequence`, RIVO-Noord `NutsXzorgviewer`, `Security-Design-seq`, `Zorgviewer-seq-1-fhir`, `-viplive`, `-zp`, nuts `nl-360 sequence-diagram-pull`, `-indexed-pull`, nl-zorginzage `sequence-diagram-pull` | 17 |
| G4 | `note left/right of` and frame after the note **S** | cqf-measures `data-element-submission` (two copies), `payer-provider-scenario`, `ITI.Finance overview`, `pharm-supply usecase-5-diagram1`, `vadi2 workflow-with-moh` | 6 |
| G5 | Vertical or small, cause not isolated **S** | cow `ex6` (order flips), ELGA `write_summary_list_error`, subscription `channel-websocket`, `3_02_write_tcu`, nuts `workflow-base-f`, hl7-be `usecase-dispense-1`, `-2` | 7 |
| G6 | Other | `actor-sequence` (patient-correction), `payload-comparison` (teoz, 481 px), `QRPH.CCG image7` | 3 |
| | | | 48 |

### 19.2 `note over` several lanes: width and position (SEQ-19-note-over-span, -first-lane, -single, -text-vs-heads)

Lanes `i` to `k`, `m = k - i - 1` lanes between, `hw` the head widths, `L` the lane x.

- Width: heads-driven `W_h = (L_k - L_i) + (hw_i + hw_k)/2 - 10` or text-driven `W_t = T + 21` (T the widest text line);
  the note is the larger. `note across` is `note over` the first to the last lane (same numbers).
- Position: centred on the middle of `L_i` and `L_k`.
- **The natural width `W0`** is the same width computed with the lanes at their message-free spacing (heads 10
  apart). A message label that widens a gap widens the note (`W` grows) but not `W0`.

### 19.3 Frame edges and the lane push (SEQ-19-group-note-over-heads, SEQ-19-note-over-*, SEQ-19-frame-*)

Corrects 18.3 (the clamp is not on the note's left edge; it is on the note placed at its natural width).

1. **Frame edges.** Every item gives an interval; the frame is `[min left, max right]`. A message gives
   `[x_from - 16, x_to + 16]` (a self message the lane), a note over `[left - pad, right + pad]` with
   `pad = 16 - 5m` when the note is heads-driven and `pad = 21` when it is text-driven, and a `note over` with `k > i`
   adds the heads item `[head_left_i - 16, head_right_k + 16]`. Nested frames: outer left = inner left - 19, outer
   right = inner right + 25. See 23.9 and 23.27 for notes over lanes widened by a message.
2. **Push from the left edge (first involved lane is lane 0).** The lanes move right until the **natural** note
   (`W0`, centred where the note is) satisfies `centre >= 13 + 19(d-1) + pad + W0/2`, `d` the frame depth
   (unframed: left edge `>= 10 - 5m` heads-driven, `>= 15` text-driven, i.e. 15 for a plain single-lane note).
   The shift moves every lane. Probe, four lanes `User, User Agent, Authorization Client, Authorization Server`,
   `group g`, a message, then `note over` first to last (W0 = 448.6, bound centre 243.7):

   | variant | lane 1 | lane 4 | note left | note width | centre | verdict |
   |---|---|---|---|---|---|---|
   | message P2 to P4 label 0 to 3 repeats of the digits | 61.40 | 426.03 | 19.00 | 449 | 243.72 | at the bound |
   | P2 to P3 label of 10 `m` | 53.67 | 433.76 | 11.27 | 464 | 243.72 | at the bound, partial push (6.49) |
   | P2 to P3 label of 14 `m` | 47.18 | 475.81 | 4.78 | 513 | 261.50 | above the bound, no push |
   | P2 to P4 label of 5 repeats | 47.18 | 571.28 | 4.78 | 608 | 309.23 | above, no push |
   | P1 to P2 label of 1 repeat | 47.18 | 445.37 | 4.78 | 482 | 246.28 | above, no push |

   The pushed amount falls by half a pixel for every pixel the labels widen the span, to zero (SEQ-19-note-over-push-threshold,
   `d_10` to `d_14`). Real file: IUA ITI-71 has a 935 px note whose centre (472.6) is far above the bound 243.7, so
   its note sits at 4.78 and the frame at 13 with the lanes unmoved; this was the "contradiction" noted in 18.3.
3. **Frame left clamp.** The frame left is not below 13, nested 13 + 19(d-1) for the innermost, 13 for the outer.
4. **Push from a lane that is not lane 0 (SEQ-19-frame-prev-lane, SEQ-19-note-over-uninvolved).** Only the lanes
   from the first involved lane move, so that for the frame of depth level `e'` (1 plus the ancestors that also
   enclose the lane) `F_l >= x_p + 9 + 25(e'-1)` and `F_r <= x_q - 9 - 25(e'-1)`, `x_p` the lane before the first and
   `x_q` the lane after the last involved lane. Checked on all 634 official corpus frames, 0 violations; this is the
   rule that makes ex2 move 25 per nesting level.
5. **Canvas.** Framed `ceil(F_r_outer + 19)`; unframed `ceil(last head right + 10)`.

Worked real files: cow `messaging-rest-general-task-at-*`: lane 1 floor 29 (head left), note left 31.29, outer frame
right = Fulfiller head right + 16 = 969.271; ex2: lanes move 25 at each of two nesting levels (-25, -49.62).

### 19.4 Note over, no frame

Unframed `note over` several lanes: the lanes move until the natural note's left edge is `>= 10 - 5m`
(heads-driven) or `>= 15` (text-driven) (SEQ-19-note-over-first-lane, `nf_*` blocks); nothing else changes.

### 19.5 Notes next to box members (SEQ-19-note-over-box-prev-lane, SEQ-19-note-box-members)

Without a box nothing changes (the 15 left bound). With a box, **the bound is relative to what is left of the box**,
and the lanes that move are those from the note's lane on (not every lane):

- `note over` the first member of a box that has a lane before it: note left `= previous head right + 15`
  (`box_actor`: 52.00 = 23.5 + 13.5 + 15; `box_part`: 48.7 = 21.8 + 11.8 + 15.1), independent of the text width; the
  member lane moves right instead of the diagram. A box at the left edge: note left `>= 25`.
- `note over E, F` both inside the box: note left `= previous head right + 20.1` (53.7 for a participant before).
- `note over` the last member: the lane after the box clears the note: its head left `= note right + 9.75 + 16`
  (t1: note right 111.8, next lane 149.4, head half 11.8: 111.8 + 9.75 + 16 + 11.8 = 149.35). Our stored output does
  not widen for this form; it does for `note right of`.
- `note over` a lane after a box: left `= last head of the box right + 24.0` (one box, one participant after).
  With two boxes side by side and the note on the second: `previous head right + 26.1`.
- Real file uc4 (RAD.IMR): Clinician is lane 0 (head half 32.077); the note over EMR (the first member, 526 wide)
  has left 89.153 = 42.077 + 32.077 + 15; EMR sits at 352.5 = note centre. We put the note at 15 and move everything
  by 48.9, which is the whole -74 lane error of the file.

### 19.6 Canvas height rounding (SEQ-19-title-*-height, SEQ-19-dpi-height-rounding)

Official canvas height, at any `dpi`, in unscaled units: **`ceil(lowest lifeline end + 10)`** with `hide footbox`;
**`ceil(bottom of the lowest head box + 11)`** with the footbox. 285 corpus files with `hide footbox` and 186 with a
footbox agree exactly; 45 + 45 probes (one to three title lines x plain, alt, alt/else, loop, group x one to three
messages) agree. We are 1 high in 18 of the 45 `hide footbox` probes and in 12 of the 45 footbox ones (a title is present in
all of them). At dpi 300 one unit is 3.125 px, so this alone fails smart-anc `registration` (2262.5 against 2259.375) and
`first-contact`: the comparator scales positions by the canvas ratio and the bottom rows move 3 px.

### 19.7 `ref over` label baseline (SEQ-19-dpi-frame-labels, SEQ-19-ref-font-sizes)

The word `ref` in a `ref over` tab sits **1.37 below** where we draw it (units, default fonts; -2.14, -2.85, -4.28 px at
dpi 150, 200, 300). Invisible at dpi 96 (inside the tolerance), the second miss of first-contact. `ref over` also
ignores `defaultFontSize` when we size the gap it needs between its lanes (probe df9, df10, df12: our second lane
5.75, 2.15 right of the oracle for 10 and 12; zero at 13): the label scales with the default font.

### 19.8 Parallel `&` notes and the first arrow (SEQ-19-parallel-note-rows, SEQ-19-teoz-autonumber-rows)

A message followed by `& note over C` with the note of `n` lines, the message label of `l` lines, plain first arrow at
`70.80 + 15.31 (l - 1)` and a second message below:

- First arrow y = **`max(70.80 + 15.31 (l - 1), 59.5 + 7.65 n)`** (the arrow is centred on the note when the note is the
  taller). We add the two: for `l >= 2`, 4 too low per probe (`l=2, n=2`: 86.11 official, 90.1 ours).
- Second arrow = first arrow + `39.0 + 7.65 (n - 1)`, independent of `l` (we match).
- Same with or without `!pragma teoz true` and `autonumber`. This is the first row error of the nuts overview files.

### 19.9 Frame header at a font size other than 13 (SEQ-19-fontsize-frame-rows, SEQ-19-group-font-sizes)

`skinparam defaultFontSize 18` (image17) and `GroupFontSize 18`: the first message after a frame header is lower than
ours: frame top to first arrow 48.9 (size 13, same as ours), **66.6** (size 18, ours 61.5), **87.8** (size 24, ours 75.6);
each further header line adds 15.4 / 21.2 / 28.2 (ours 0.79 less each). The message label baseline is
`4.7 / 5.8 / 7.0` above the arrow at 13 / 18 / 24 (ours fixed 4.7). Sizes 9 to 14 and `GroupHeaderFontSize` or
`ArrowFontSize` alone agree with ours.

### 19.10 Case index

All under `testdata/features/sequence/`, ids SEQ-19-*:
`note-over-span`, `note-over-first-lane`, `note-over-single`, `note-over-text-vs-heads`, `note-over-nesting`,
`note-over-uninvolved`, `note-over-after-message`, `note-over-label-gaps`, `note-over-push-threshold`,
`frame-edges-plain`, `frame-prev-lane`, `note-over-box-prev-lane`, `note-box-members`, `title-frame-height`,
`title-hide-height`, `title-alt-height`, `dpi-height-rounding`, `dpi-frame-labels`, `ref-font-sizes`,
`parallel-note-rows`, `teoz-autonumber-rows`, `fontsize-frame-rows`, `group-font-sizes`. They carry `official/` only;
`ours/` is approved by the implementation session (`-Dconformance.approve`). Probes of this session that our code
does not reproduce yet: all of 19.5 to 19.9 and `note-over-text-vs-heads/fr_wide_label`, `nf_wide_label` (a wide
message label under a heads-driven note, left open: 18.3 text-driven wide label unmodelled).

### 19.11 Ranked fix list and honest estimate

| Rank | Fix | Rule | Files it should repair | Confidence |
|---|---|---|---|---|
| 1 | Box-relative note bound and the lane after a box | 19.5 | uc4 (M), then uc3b, uc5, usecase3, processflowC, uc_3, usecase2, image8, Zorgviewer x3, nuts x3, NutsXzorgviewer, Security-Design, dicom_sr (S) | uc4 high; the 16 others 8 +/- 4 |
| 2 | `note over` several lanes: centre bound on the natural width, frame edge items, relative clearance | 19.2 to 19.4 | cow x3, ex2, IUA (M); imaging, surveillance x2, multi_app, push-processflow (S) | 5 high, 5 about 3 |
| 3 | Canvas height rule `ceil(lifeline end + 10)` / `ceil(head bottom + 11)` and the `ref` label +1.37 | 19.6, 19.7 | registration, first-contact (2) | high |
| 4 | Parallel note row as `max` | 19.8 | overview-getting-data, overview-task-negotiation (2) | medium-high (more rows may follow) |
| 5 | Frame header and label baseline at other font sizes | 19.9 | image17 (1) | medium |
| 6 | Unprobed: G4 (6), G5 (7), G6 (3) | none | a few of 16 perhaps | low |

Estimate for 833 to 855 (22 needed): the rules above give **5 + 1 (M) + 2 + 2 + 1 = 11 sure to probable**, and about
**8 + 3 = 11 more if the signature guesses hold**. A realistic landing is **845 to 850**; **855 needs nearly every
signature guess to be right** and the G4 and G5 files (13) to yield at least two. Not reachable from this spec alone
without a second round on G4, G5 and the rest of G3 (the box rules of 19.5 were probed on notes only, not on dividers,
delays, activations or a note inside a nested box stack).

### 19.12 Stalled or open

- 18.3's frame right edge when a note passes the last lane is unchanged; the left clamp of 19.3 explains the cow
  rows and IUA but not the case of a wide message label under a heads-driven note (open).
- `channel-websocket` (label offset on a `x -> x` self message across two lanes), dicom_sr (20 px at the end of nested boxes),
  `ex6` order flips, ELGA 8 px in height and `3_02` were not probed (D15: not worth another grid before the ranked
  fixes land).

### 19.13 Result of the implementation and corrections (decision 1340)

Built from 19.2 to 19.9. The corpus sequence T2 count went from 713 to 733 of 761 (T0 and T1 stay 761 of 761), the
rule-based family from 833 to 853 of 900 (bar 855, **2 short**). Corrections found while implementing:

- **19.3, who gets the rule-4 clearance.** The relative clearance (the frame edge keeps its distance from the note, 25 per
  enclosing frame) applies only to a note that is the frame's leftmost (`minIndex` = its first lane) or rightmost
  (`maxIndex` = its last lane) member. A note that merely sits in the frame, or a framed leftmost note at a lane after
  the first, takes no push from its left need; applying the clearance to every note regressed about 40 corpus files.
- **19.3, reversed notes.** A `note over` whose lanes are written right to left (`note over C, A`) keeps the strict natural
  threshold for the push; the heads item uses the actual lane positions, `W0` only bounds the push.
- **19.3, a multi-note frame** clamps its left term to `13 + 19 * level` when a `note over` several lanes is inside.
- **19.5, box values.** Clearances 15, 20.0, 24, 25 and 26.1 as probed; a note at the right end of a box ends 9.75 before
  the box edge (`x2 = note right + 9.75`, only when the note's last lane is the box's last); a left note or the left pull
  of a box applies only when the note's first lane is the box's first.
- **19.5, a left note on the lane after a box** sits 25 right of the box's last head (not the head's centre).
- **Right notes in frames:** the gap tail is `30.5 + 25 * outerEnds`, where `outerEnds` counts the enclosing frames that
  end at that lane (23.5 after a self loop), not 25 per level.
- **19.6.** The canvas is `ceil(shiftY + unrounded body height)` for a sequence diagram; the body's rounded height plus the
  furniture is 1 high for a title or a legend. A test body must carry its unrounded height.
- **19.7.** The `ref` tab label baseline is 14.57 below the tab top (was 13.2).
- **19.9.** Above font size 14 the message label rise is `4.742 + 0.208 * (size - 13)`.
- **New: multi-line box titles are left aligned.** The lines of a `box "a\nb"` title share one x; the block is centred on
  its widest line (SEQ-27-box f, corpus Zorgviewer-seq-1-viplive: both lines at 266.589).

Still failing (28 of 761), grouped by cause: teoz `?->` rows (`payload-comparison`, 481 px wide), nuts `sequence-diagram-pull`
x3 and `NutsXzorgviewer` (box title and lane x 10 to 19 off), `Security-Design-seq` (54 y shift), cqf-measures
`data-element-submission` x2 and `payer-provider-scenario` (G4), aphl-chronic `surveillance-workflow` x2 (G1s, canvas width
64 px), `QRPH.CCG` `image7` and `image8`, `multi_app`, `push-processflow`, PIXm `uc_3`, `usecase2-processflow`,
`imaging_service_request_workflow`, `dicom_sr`, `ex6`, `ELGA write_summary_list_error`, `channel-websocket`, `3_02_write_tcu`,
hl7-be `usecase-dispense-1` and `-2`, `pharm-supply usecase-5-diagram1`, `vadi2 workflow-with-moh`, `patient-correction
actor-sequence`, nuts `indexed-pull`. These need a second probe round (D15: no cause that did not move the scorecard after
two attempts was kept in the code).

## 20. Round 10: divider frames shift the diagram; BoxPadding gaps (decision 1343)

Measured on the oracle (PlantUML 1.2026.10), one factor at a time. Cases:
`SEQ-24-divider-frame-left` (`f-a` to `f-j`, `fb-a` to `fb-g`) and `SEQ-27-box-padding-gaps` (`n-a` to `n-g`, `g-sn` to `g-u20`).
Every number is exact to 0.1 on those cases. Section 19.13 lists the corpus files these rules are expected to move.

### 20.1 A frame that holds a divider anchors the whole diagram (R-DIV)

Section 18.2 says a frame with a divider starts 16 left of the leftmost head. What was missing is that this frame, not the lane,
is what sits at the canvas edge:

- The **outermost** frame that (directly or through nested frames) holds a `==` divider has its left edge at **x = 13**, whatever
  the lanes are. The lanes are shifted right to make that true: with one frame level, the first head's left edge is at 29
  (frame 13 + 16), so a plain `participant A` has lane x 40.8 (head width 23.6), not 29.0 (`f-c`, `f-d`; the same diagram without
  the divider, `f-b`, has the frame left at lane - 16 = 13 and lane x 29.0).
- Each **additional nesting level** of frames between the outermost frame and the frame that holds the divider moves the heads 19
  right: inner frame left = 13 + 19 (`f-h`: outer 13, inner 32, first head left 48, lane x 59.8; `f-i` the same with a message
  before the inner loop). A divider in the outer frame after a closed inner loop (`f-j`) does not count the inner level: lane x 40.8.
- The frame starts at the **first lane of the diagram**, also when the framed messages only involve later lanes (`f-d`: loop over
  B and C, A is outside; the frame still starts at 13 and A is at 40.8).
- A divider that is **outside** every frame moves nothing (`f-g`: lanes as without the divider).
- When the first lane is inside a `box`, the **box** left edge is 22 right of the frame left (13 + 22 = 35 with one level; 13 + 19 + 22 = 54
  with two, `fb-f`), and the first head is 4 right of the box edge (lane x 50.8 for a one-letter participant, `fb-a`).
  `skinparam BoxPadding p` adds p more (`fb-b`, p = 20: box left 55, lane 70.8, frame still 13).
- A divider label wider than the frame needs widens it: the frame is at least **divider rectangle width + 56** wide, with the rectangle
  31 right of the frame left and 25 left of its right edge (`f-f`: text rectangle 44 to 371.6, frame 13 to 396.6, canvas 416).
  The divider rectangle is centred on the frame centre **+ 3** (`f-c`: frame centre 73.0, rectangle centre 76.0). Our output keeps the
  frame at 120 wide and draws the rectangle at 22.

Corrections found in the implementation (decision 1344; all 34 probes of `SEQ-24-divider-frame-left` and `SEQ-27-box-padding-gaps` are now exact):

- Not only the frame that holds the divider: **every frame that holds a divider or holds a frame that does** starts at the first lane. With `reach` the number of
  frame levels between a frame and the deepest divider frame inside it, its left edge is `first lane frame - 19 reach`; the lanes sit at
  `13 + 16 + 19 D` (head left) for the deepest divider frame `D` of the diagram (corpus nuts `sequence-diagram-pull`: frames at 13, 32, 51, then an ordinary frame at its own lane - 16).
- In a box the frame is `box left - 22 - BoxPadding`.

Failure of the current renderer on these cases (before decision 1344): `f-d`, `f-e`, `fb-g` (lanes 19 too far left because the frame's own members do not
include the first lane), `f-h`, `f-i`, `fb-f` (no 19 per nesting level), `fb-a` to `fb-c` (box not moved 22 inside the frame), `f-f`
(frame not widened).

### 20.2 BoxPadding p (R-BOX)

`skinparam BoxPadding p` (default 0), boxes of two participants. Distances are between lane x values unless an edge is named; "natural"
is the same diagram with p = 0.

| Where | Rule | Cases |
|-|-|-|
| Left of the first box (first thing in the diagram) | box left = 16 + p | `g-tn`, `g-t5`, `g-t10`, `g-t30`: 16, 21, 26, 46 |
| Last lane of a box to the first lane of the **next box** | natural + 2p | `g-tn` to `g-t30`: 42.9, 52.9, 62.9, 102.9 |
| Last lane of a box to the next **outside lane** | natural + 2p (box right to the next head left: 16 + 2p) | `g-s10`: Q at 161.5 against 142.4; `g-s20`, `g-s30` slope 2 |
| Outside lane to the first lane of the **next box** | max(natural, half head of the outside lane + p + 6 + 4 + half head of the box's first lane); that is, the box left edge is at least p + 6 right of the outside head's right edge | `g-s10` 0 added, `g-s20` +8.4, `g-s30` +18.4 on lane A |
| Right of the last box | unchanged (no padding) | canvas of `g-t30` is 286 = last box right edge 269.7 + 16.3, as for p = 0 |
| Lane distance driven by a **message label** | not increased by the padding | `g-un`, `g-u20`: B to C 275.9 in both; D to E +2p = 40 |
| Lane distance driven by a **note at the right of the last lane of a box** | the padding is added on top: natural note-driven distance + 2p | `n-b`/`n-d` (+40), `n-c`/`n-e` (+40), `n-g` (p = 0, same as `n-b`) |

The canvas of `n-d` is 451 against 391 for `n-b`: left +p, between +2p, right +0 = +3p = +60.
Corrections found in the implementation (decision 1344): the clearance **before a box after an outside lane** is p, not 2p (`g-s10` to `g-s30`); a **note right of
the last lane of a box** adds `2p` to its distance and, when the next lane starts a box with a wide title, the title surplus of that box halved (corpus nuts
`sequence-diagram-pull`, box B: +17.935); a **note left of the first lane of a box whose previous lane is in a sibling box** starts 10 further right than after a plain lane
(box starts 12 after the other box, corpus `NutsXzorgviewer`).

Failures of the current renderer (before decision 1344): the "outside lane to next box" rule (ours adds 2p - 11.6 past the natural distance, the oracle p - 11.6 and nothing
below p = 11.6: lane A of `g-s10` is 73.6 against 65.2, of `g-s30` 113.6 against 83.6, and the following lanes carry it), and the note-driven +2p (`n-d`, `n-e`, `n-f`: canvas 40 narrow).

### 20.3 Lists in notes and participant names (R-LIST)

Nested `*` levels beyond the first are drawn with square markers and a different indent. The rule is in `creole-tables.md`
section 11. Cases `TXT-09-list-levels`. Failing corpus files: hl7-be `usecase-dispense-1` and `-2` (participant names written as
`** Pharmacy **\n**  System  **`).

### 20.4 What is still failing (23 files) and what this round did not find

Result of decision 1344: 20.1 and 20.2 repaired nuts `sequence-diagram-pull` and `-indexed-pull` and `nl-zorginzage-ig` `sequence-diagram-pull`; 20.3 repaired hl7-be `usecase-dispense-1` and
`-2`. `NutsXzorgviewer` is not repaired: its lanes now match the official up to the 8th, and then differ because a `note right` beside the last lane (`MitzLocalisatie`) of an outer box
that holds inner boxes neither widens the box nor moves the next lane in the official output (gap 186.5 against ours 281.4); not probed.

Expected before the implementation: nuts `sequence-diagram-pull`, `sequence-diagram-indexed-pull`, `NutsXzorgviewer`
(BoxPadding 20 with a divider inside a loop; the bisect of `sequence-diagram-pull` is the one in `f`/`fb`/`g` cases) and hl7-be
`usecase-dispense-1`, `-2`. The remaining 23 stay as listed in 19.13 (teoz `?->` rows, cqf-measures x3 (G4), aphl-chronic x2 (G1s),
`image7`, `image8`, `Security-Design-seq`, and the rest). Probes ran only for the groups above; none of the others was re-probed
in this round (D15: one-factor probes need a cause first, and the 19.13 causes for them are not simple).

## 21. Round 11: activation and self-message lane gaps, arrow-form label offsets, nested boxes, empty frames, `note left:` (decision 1351)

Spec session on the oracle (`plantuml` 1.2026.10, `!pragma layout smetana`), no build run. The rule-based family stands at 738 of 761 sequence files; 23 miss T2. Each section below
is a cause found by reducing a failing corpus file (delta-debugging against the oracle on a copy of the current jar), then one-factor probes with stored official output. Every number is
from the oracle's SVG. Probe folders are named at the end of each section; the case index is 21.9.

### 21.1 A destination activation adds a flat 5 to the label-driven lane gap (S2; SEQ-12-nested-activation-lane)

Where the gap between two lanes is set by a message label (the label does not fit between the lifelines), the gap is the label width plus the usual terms. If the **destination** lane of
that message carries an activation bar at that point, the gap is **5 larger**, however deep the nesting:

| probe | no activation | destination activated | note |
|-|-|-|-|
| label-driven distance, `autonumber` on | 227.06 | 232.06 | +5 |
| same, no `autonumber` | 214.49 | 219.49 | +5 |
| a later activation on the destination (`u-1`) | | +5 | the bar need not be open at the arrow's start, only on the lane |
| an activation that ended earlier (`u-2`) | | 0 | closed before the message: nothing |
| two nested levels on the destination (`u-8`) | | +5 | not +10: nesting does not add for a destination |

Rule: `gap += 5` when the message's destination lane has an activation bar open at the message's row (the bar is 8 wide, centred on the lane). Corpus: `IHE_ITI.RESTfulATNA push-processflow` (every lane gap after the first activation is 5 short in ours). **Pinned.**

### 21.2 A self message adds 5 for each nesting level of the sender's activation (S3; SEQ-08-self-message-lane-gap)

A self message `A -> A: long label` widens the gap to the **next** lane (the label sits to the right of the loop). When the lane is activated the loop moves right by the bars:

| probe | activation state | extra over the unactivated gap |
|-|-|-|
| `s-1`, `t-2`, `t-3` | an activation that ended earlier | +5 (observed; the reason is not known) |
| `v-1` | one open level | +10 |
| `v-2` | two nested levels | +15 |
| `v-3` | one level, then a return | +10 |

Rule: `gap += 5 + 5 x level` for an open bar (level = nesting depth at the message), `+5` for a bar that ended earlier on that lane. The base gap is the unchanged
label-driven distance (480.9 for the long label in the probe's `Special` lane). Corpus: `HL7_fhir-clinical-guidelines multi_app` (the `Hub` to `Special` gap, which looked like a 4.41 diff
and is a flat 5 once the self message is found). **Pinned** for levels 0 to 2; deeper levels are expected to follow +5 each, not probed.

### 21.3 Arrow forms and where the label starts (S1; SEQ-09-arrow-both-ends)

The label of a message is placed at `lifeline x + k`. `k` depends only on the **tail** form of the arrow (the end drawn at the sender):

| arrow forms | `k` for a rightward message | note |
|-|-|-|
| `->`, `->x`, `->o`, `o->`, `o->o`, `o->x` | 7 | `o` at the tail, or anything at the head, changes nothing |
| `x->`, `x-x`, `x->o` | 17 | a cross at the **tail** adds 10 |
| every leftward-pointing form (`<-`, `<-x`, `x<-` ...) | 17 | the label starts after the head instead of the tail |

`skinparam Padding p`: shaft end `+p`, label start `+2p` (spec 18.8 stands). The lane gap is the label width plus `k` plus the usual terms, so a cross at the tail makes a label-driven
gap 10 larger. Corpus: `channel-websocket` (`->x` and `x->` in one diagram). **Pinned** on 12 forms in the probe.

### 21.4 Nested boxes add nothing (S5; SEQ-27-box-nested-outside-gap)

A `box` that holds inner boxes has the same effect on the lane gap **outside** the box as a single box: nesting depth adds no gap (`d1` to `d5`: the gap after the outer box is the same
116.03 at every depth; `t2`, `t3`: 84.57; `m2`, `n2`: 114.77, equal to the single box `s1`; `o3`: 58.26, equal to `o0`). The nesting does not push the first member right or the next
lane left. `s2` (member lanes inside one box): gaps 32.09, 79.48, 127.22, equal to the single-box case. Corpus: `HL7_dicom-sr` (needs the
`activate patient` rule of 21.1 as well; that one is the file's last 5 px). **Pinned**; the corpus file is expected to need 21.1 too.

### 21.5 Empty nested frames push the lanes (S6; SEQ-19-frame-nested-empty)

A frame (`loop`, `group`, `alt`) with **no rows inside** still takes room at the left, and each level of nesting takes 19 more:

| nesting depth of empty frames above the first message | centre of the first lane `A` | frame left edges |
|-|-|-|
| 1 | 24.83 | 13 |
| 2 | 43.83 | 13, 32 |
| 3 | 62.83 | 13, 32, 51 |
| 4 | 81.83 | 13, 32, 51, 70 |

Frame left edges begin at 13 (10 + 3) and step 19; the innermost frame is 151.1 wide in the probe; the canvas is `ceil(right edge of the outermost frame + 19)`. The lanes move right by the
same 19 per level (the first lane is at `frame left + 11.83`). With rows inside, spec 19.3 already gives the frame/lane relation; the new fact is that the frames are laid out even
when empty and that **nested** ones step by 19. Corpus: the two cqf-measures `data-element-submission` files (a `group` holding a `group` with a note). **Pinned.**

### 21.6 `note left:` and `note right:` without `of` (S7; SEQ-21-note-left-of-message)

A note written as `note left: text` or `note right: text` (no `of X`) after a message is attached to that message. It does **not** follow the `note left of X` rules of 19.5:

1. **Right.** `note right:` is placed at `x = right edge of the message's rightmost lifeline + activation (95.822 where the lifeline is at 91.32)`, at the message's row, and
   the canvas is `ceil(note right + 16.18)` as for the usual `note right of`. For a self message the lane is the sender's; the next lane is pushed (`r-self-first`: B moves from 54.69
   to 71.83), as for `note right of`. Matches ours already (`n-right`, `r-rl`, `r-lr`, `r-self`, `r-self-last`, `r-self-first`).
2. **Left.** `note left:` is anchored to the message's leftmost lifeline `L`: its right edge is `L - 6` (`l-rl`: lifeline B 312.475, note right edge 306; note 291 wide, left edge 15).
   **The note never pushes a lane to the right of an earlier lane.** If it does not fit the left margin, **the whole diagram is shifted right** so that the note's left edge is 15; the
   lanes to the left of `L` stay where they are relative to `L`, under the note:

   | probe | oracle heads | ours | oracle W / ours |
   |-|-|-|-|
   | `l-rl` (`C -> B: m`, then `note left:`) | A 279.12, B 311.98, C 348.11 | A 21.83, B 348.8, C 384.94 | 370 / 407 |
   | `l-self` (`B -> B`) | A 279.12, B 311.98, C 361.98 | 21.83, 348.8, 398.8 | 384 / 421 |
   | `n-left` (declared lane `MA` before the involved lanes) | MA 249.3, Provider 312.0, Payer 382.0, note 15 to 306 | 27.9, 354.8, 424.8 | 418 / 460 |
   | `n-left-of` (`note left of Provider`) | equal to ours | | exact |

   Rule: `shift = max(0, 15 + noteWidth + 6 - L_x)`; add `shift` to every lane and the canvas; do **not** apply the `note left of` lane push (which would put `A` at 21.83 and push `B`
   by the whole note width). Ours takes the `of` path for both forms, which pushes `B`.
3. **After a closing `end` (frame-bound note).** `note right:` / `note left:` written after the `end` of a `loop` / `alt` is attached to the **frame**, not to the last row:

   | probe | oracle note | note y | canvas |
   |-|-|-|-|
   | `r-after-end`, `f-short`, `f-long-label`, `f-nested` | `x = frame right + 5` (163.785 for frame right 158.785; 306.492 for 301.493; 176.391 for 171.391) | frame top + 5 (58.488, frame top 53.488), **not** the last row (ours 85.8 / 117.1) | `ceil(note right + 25.2)` (480 = 454.785 + 25.2; 221 = 195.785 + 25.2) against 16.18 for a note beside a lane |
   | `l-after-end`, `f-lshort` | note left edge **18** (not 15); `note right edge = frame left - 5.9` (309 against 314.975; 50 against 55.826) | frame top + 5 | whole diagram shifted so the note fits |

   Inside the frame (`f-inside`, `f-inside-wide`) ours already matches. The canvas margin 25.2 is from four right-hand probes (it lies in (25.0, 25.2]); the left edge 18 and the 5.9
   gap come from two, and the 0.15 spread between them (5.826 and 5.975) is not explained (inside the 2 px T2 tolerance).
   `r-ret` (`C --> B` as the last message): oracle 409, ours 408 (a 0.31 px difference in the canvas rounding: oracle note right 392.11, margin lies in (15.89, 16.18]; ours rounds
   the same value down). Not repaired by this round; ours `ceil` takes the margin as 15.8 and should take 16.18.

Corpus: `HL7_fhir-cqm payer-provider-scenario` (G4 of 19.12: heads 27.9 against 249.3 in the reduction), and the `note right` after a frame in the cqf-measures pair.
**Pinned** for the forms probed (`<-`, `<->`, self, multi-line, a short note; `n-left-short` differs by 1.2 px of text width, not a layout rule).

### 21.7 `note over` before the lane head, and the imaging frame (S4; SEQ-19-note-over-actor-head)

The candidate rule for `imaging-r4/r5` (a frame's left edge 32 against ours 23.6) is that the frame's left edge follows the first lane's **head** half-width (a lane drawn as an actor is
wider than its lifeline) when `note over` spans the first two lanes. The probes in `SEQ-19-note-over-actor-head` did not reproduce the 8.4 px difference, so the cause is **partial**:
the head-width term is right in direction and wrong in size, and no probe shows the corpus value. D15: not repaired without a case that shows 32.

### 21.8 Causes that were reduced and that stay open

Delta-debugging reduced these files, but the reductions do not yet separate a rule (several keep a degenerate empty note or an empty `box`, which are not what the file contains):

- `NutsXzorgviewer`, `Security-Design-seq`: a note beside the last lane of an outer box that holds inner boxes, and `->x` self messages; 21.4 and 21.6 may explain part (not shown).
- `image7`, `image8`, `aphl-chronic` x2, `usecase-5-diagram1`, `actor-sequence`, `write_summary_list_error`, `uc_3`, `3_02_write_tcu`, `usecase2-processflow`, `workflow-with-moh`: reductions are
  either fragments of the same group, empty-body frames or notes (the oracle lays them out as in 21.5), or did not reproduce. `payload-comparison` (teoz): see 19.12.
- A reduction that shifts every lane by 3 (`oracle 13.00 against ours 10.00`) shows up with a `note left of F` that has an **empty text**: the oracle's empty note is 0 wide and still
  moves the left margin by 3. Probably the same margin rule as 21.5 (frame left 13 = 10 + 3); not probed with text.

### 21.9 Case index

| case | probes | section |
|-|-|-|
| `SEQ-12-nested-activation-lane` | activation on source or destination, nesting, earlier-ended | 21.1 |
| `SEQ-08-self-message-lane-gap` | self message with and without open or closed bars (`s-`, `t-`, `v-`) | 21.2 |
| `SEQ-09-arrow-both-ends` | 12 arrow forms, `Padding` | 21.3 |
| `SEQ-27-box-nested-outside-gap` | nested boxes, depth 1 to 5 (`d`, `m`, `n`, `o`, `s`, `t`) | 21.4 |
| `SEQ-19-frame-nested-empty` | empty frames, depth 1 to 4 | 21.5 |
| `SEQ-21-note-left-of-message` | `note left:` / `note right:` after a message, a self message, an `end`, a frame (`n-`, `l-`, `r-`, `f-`) | 21.6 |
| `SEQ-19-note-over-actor-head` | `note over` over actor heads | 21.7 |

Stored official output only; no `ours/` snapshots (this round did not build).

### 21.10 Ranked fix list for the implementation session

| # | cause | corpus files | status | files gained if repaired (unverified until a full run) |
|-|-|-|-|-|
| 1 | `note left:` / `note right:` after a message or an `end` (21.6) with empty-frame stepping (21.5) | cqf-measures `data-element-submission` x2, fhir-cqm `payer-provider-scenario` | pinned | up to 3 |
| 2 | Activation of the destination, flat +5 (21.1) | `push-processflow` | pinned | 1 |
| 3 | Self message +5 per level (21.2) | `multi_app` | pinned | 1 |
| 4 | Arrow-form label offset 7 or 17 (21.3) | `channel-websocket` | pinned | 1 |
| 5 | Nested boxes add nothing, plus 21.1 (21.4) | `dicom_sr` | pinned | 1 |
| 6 | Imaging frame left edge (21.7) | `imaging-r4`, `imaging-r5` | partial | 0 to 2 |
| 7 | NutsXzorgviewer, Security-Design-seq, image7, image8, aphl-chronic x2, and the rest of 21.8 | 12 | not derived | 0 |

Rules 1 to 5 are small and independent; implement each with its probe case as the test.

## 22. Round 11 implementation: corrections to section 21 (decision 1357)

Implementation session, stored official output only. Section 21 stands except for these points, which the probes and the corpus showed once the rules were built.

1. **21.1 is direction dependent, not a flat 5.** The +5 is added for a message that goes **right** (`from < to`) when the destination lane has a bar open at the row. A message that
   goes **left** needs 5 per open level of the destination (the arrow ends at the bar's right edge `lifeline + 5 L`), and an explicit `activate` after the message counts once. A
   flat +5 broke `SEQ-12` n-5 and c-g3dest and three corpus files (`IUA_ActorDiagram_ITI-71`, `Request-Response_with_Ack_and_Gateways2`, `epd-find-all-vaccination-docs`).
2. **21.2:** the "+5 for a bar that ended earlier" is `5 x` the highest level that **ended** on the sender's lane since the previous message on that lane (`Placed.Message.endedLevel`),
   added to the 5 per open level. This explains `s-1`, `t-2`, `t-3` (one level ended: +5) and `SEQ-08` r-e, where a hand-opened self bar is answered by a `return` that belongs to
   the message that went elsewhere.
3. **21.3:** a circle at the **right** tail with no head (`E <-o C`) ends the shaft 5 short of the right edge, and a marker at a bar on the right shifts by `5 (L - 1)`. The head
   decides the direction of an arrow with a head only at one end (`<-o` is a message from C to E, the parser's `forward` flag follows the head, not the tail). The cross tail adds
   10 to the **label x only**, not to the lane gap (adding it to the gap put the lanes 10 px past the oracle).
4. **21.4:** nested boxes that share their first or last lane add the padding once, as the widest, and share the minimum left edge.
5. **21.5:** the empty frame also moves the first lane (`13 + 19 x level + head width / 2`); the canvas is `ceil(right + 19)`.
6. **21.6:**
   - The canvas margin of a right-hand note is **16.0 past the note's exact width** (`tw + 20`, plus `2 pad` for a `note` shape), not past the drawn width, which is rounded up. Using
     the drawn width moved about 14 `of`-note snapshots by 1 px; the exact width is exact on all of them. A note after an `end` keeps 25.2.
   - `note left:` with no `of` only shifts the whole diagram right (`shift = max(0, 15 + noteWidth + 6 - L)`); the older rule that pushed lane 1 by 36 + note width is gone.
   - A note after an `end` is bound to the frame: right `frame.x2 + 5`, left note right edge `frame.x1 - 6`; y is `frame.y1 + 5`; it never moves `lastNoteTop`.
7. **Still open after this round (D15):**
   - **A note bound to an inner frame, inside an outer frame** (`cqf-measures data-element-submission`, both copies): the oracle's outer frame ends `note right edge + 30.4`
     (ours `+ 14.4`, 16 short) and the **next lane** is `outer frame x2 + 9.0` further right (lane 2 at 1146.8 against ours 928.2, a gap of 920.08 against 701.44). The cause is
     derived (a bound note is part of the enclosing frame, and the frame pushes the lane to its right, as the frame/lane term already does for other contents) but the +16 and the
     lane push are one file's evidence. Not implemented: the lane push needs a second solve after the frames are measured.
   - The imaging frame left edge (21.7): the probes did not show 32 against 23.6.

**Review fixes (decision [1367](../decisions/1367-review-fixes-core.md)).** (a) A short `note left:` / `note right:` binds to a frame only when it comes right after the frame's `end`:
any other item in between (a message, frame, divider, delay, ref, lifecycle, spacing) ends that; the autonumber and autoactivate switches do not. (b) An empty frame's left edge
(`13 + 19 x level`, 21.5) moves with the shift that makes room for a bound `note left:`, so the note starts at 18 as after a frame with contents. (c) A bound note lower than the
lifelines would otherwise end keeps them running past its bottom. The probes in 23.20 set the margin at 10 px.

## 23. Round 12: the 18 sequence T2 leftovers (decision 1373)

Spec session on the oracle (`plantuml` 1.2026.10, `!pragma layout smetana`), no build run. 18 sequence files miss T2 (the committed baseline and the current corpus scorecard agree on the 18; the brief for this round said 19) on the rule-based comparator (an item off by more than 2 px, a
pairwise order flip, or a canvas off by more than 2 %). Each file was reduced against the oracle on a copy of the current jar, then the cause was pinned with purpose-written probes and
checked against the file's stored official output. The probes that pin each rule are stored as feature cases with official output (23.24); every number below is from the oracle's
SVG of those cases unless it names a corpus file. `x_P` is the lifeline x of lane `P`; "head right" is the right edge of the head box (or of the actor figure or label, whichever is
wider); `T` is the widest text line of a note; "exact width" of a note is `T + 20` (22.6), the drawn rectangle is that rounded up.

### 23.1 The 18 files

| corpus file | cause(s) | rule | prediction checked on the file | status |
|-|-|-|-|-|
| `HL7/cqf-measures/archived/diagrams/data-element-submission.puml` | note bound to an inner frame inside an outer frame | 23.19 | outer frame right `1106.817 + 31 = 1137.817` (exact) | frame pinned; lane push after the stack open (23.25 item 1) |
| `HL7/cqf-measures/diagrams/data-element-submission.puml` | same file content | 23.19 | same | same |
| `HL7/fhir-cow-ig/.../ex6-lab-order-flow-with-reference-lab.plantuml` | blank note line made only of the common tab indent | 23.4 | one NBSP at x 813.781, no `textLength` (ours 24 NBSPs, 98.719) | covered |
| `HL7/fhir-patient-correction/.../actor-sequence.plantuml` | `DefaultTextAlignment center`, `Padding 2` in a frame, bracket comment header | 23.5, 23.6, 23.7 | note `+9` (centre) `+4` (`2p`) = the file's 6.5 lane offset per side (4.5 + 2); rows 1.955 lower | covered |
| `HL7/fhir-subscription-backport-ig/.../payload-comparison.plantuml` | `?->` incoming labels with `&`; a 440 px shift of lane `S` | 23.17 | incoming part predicted | partial (23.25 item 3) |
| `HL7/imaging-service-request-ig/.../imaging_service_request_workflow.plantuml` | heads-driven `note over` in a frame, widened lanes | 23.9 | actor label left 48, frame left `48 - 16 = 32` (ours 23.6) | covered; resolves 21.7 |
| `HL7Austria/ELGA-e-Diagnose-R4/.../write_summary_list_error.plantuml` | `skinparam note { Shadowing true }` | 23.8 | 3 notes: canvas `+9` tall, lanes `+1.5` | covered |
| `IHE/ITI.PIXm/.../uc_3.plantuml` | canvas of a box around a right note | 23.14 | height `ceil(box bottom + 14) = 285`; width `ceil(note exact right + 16)` | covered |
| `IHE/ITI.RESTfulATNA/.../usecase2-processflow.plantuml` | reversed `note over Y, X` from a box member; frame after the box | 23.11, 23.12 | box right `R = 329.93`; lane `HIS = R + 63.28 = 393.21` | covered |
| `IHE/QRPH.CCG/.../image7.plantuml` | `note left of X` in a frame | 23.16 | note left `x_gf + 30 = 177.207`, `x_cps + 30 = 539.597`; frames `x_gf + 9`, `x_cps + 9` | covered |
| `IHE/QRPH.CCG/.../image8.plantuml` | `note over` the first member of a box in a frame; a note over two lanes spanning the box | 23.15 | lane `gf = 131.145 + W/2 = 265.57` | partial (23.25 item 2: `cps` +89) |
| `IHE/pharm-supply/.../usecase-5-diagram1.plantuml` | a nested frame that holds only a delay | 23.3 | lane `AI = 690.359 + 9 = 699.359` | covered |
| `RIVO-Noord/zorgviewer-ig/.../NutsXzorgviewer.plantuml` | `note right` (no `of`) after a message to a box's last member | 23.13 | box `Opvrager` right 1808.948 (ours 1963.293); lane `Adressering` 94.9 left of ours | covered |
| `RIVO-Noord/zorgviewer-ig/.../Security-Design-seq.plantuml` | same as Nuts; row after a `create` | 23.13, 23.18 | lane `AOBron` 21.2 left of ours; height `+53.82` over ours | covered |
| `cqframework/aphl-chronic-ig/docs/surveillance-workflow-measure.puml` | note over box members at the left edge | 23.10 | note left 30 (ours 15) in the reduction; lane `ECR` | partial: the reduction is covered, `ECR -33.94` only partly (23.25 item 4) |
| `cqframework/aphl-chronic-ig/docs/surveillance-workflow.puml` | note over box members, natural anchor | 23.10 | the predicted move of lane `SR` is `-63.609`, the file's error is `-63.61` | covered |
| `ehealthsuisse/ch-epr-fhir/.../3_02_write_tcu.plantuml` | spanning labels in a different message order | 23.2 | the reduction (`AC -> AuthServer` then `pixmconsumer <- ref_mgr`) is 33.2 too wide in ours | covered; a 2 px `Padding 1` term on an implicit lane stays (23.25 item 5) |
| `vadi2/MRI-Scheduling/.../workflow-with-moh.plantuml` | spanning labels in a different message order | 23.2 | `x_MoH = max(x_HMO + 612.16, x_MRI + 486.617) = 1041.80` | covered |

Count: **13 covered** (every failing item of the file is predicted by a rule: ex6, actor-sequence, imaging, write_summary_list_error, uc_3, usecase2-processflow, image7,
usecase-5-diagram1, NutsXzorgviewer, Security-Design-seq, surveillance-workflow, 3_02_write_tcu, workflow-with-moh) and **5 partial** (both data-element-submission copies: the frame
width is pinned, the lane after it is not; surveillance-workflow-measure; image8; payload-comparison). The corpus checks are by hand on the stored official SVG; they are
predictions, not a run of an implementation.

### 23.2 Lane spacing does not depend on message order (R-ORDER; SEQ-07-overlapping-spans)

Every label, note and frame gives a requirement `x_q - x_p >= d` between two lanes. The lane x are the **longest path** over all requirements, in lane order, whatever row the
requirement comes from. Lanes `A B C D`; `C -> A` needs `x_C >= x_A + 196.6`; `B -> D` with a wider label needs `x_D >= x_B + 398.835`:

| case | A | B | C | D |
|-|-|-|-|-|
| `inner-first` (`C -> A` then `B -> D`), `right-inner-first` | 21.830 | 54.686 | 218.422 | 453.521 |
| `outer-first` (`B -> D` then `C -> A`), `right-outer-first` | 21.830 | 54.686 | 218.422 | 453.521 (ours 584.388) |

Ours places a spanning message's lane relative to the inner lane where it stood when the message was read, so a later push of the inner lane carries the outer one along (+130.867).
Corpus: `workflow-with-moh` (`x_MoH = max(x_HMO + 612.16, x_MRI + 486.617)`; ours takes the gap 612.161 from where the inner lane then was), `3_02_write_tcu` (reduced: +33.2).

### 23.3 A nested frame holding only a delay, or nothing, does not cancel the outer frame's push (R-DFRAME; SEQ-25-delay-frame-lane-push)

19.3.4 pushes the lane after a frame: `x_q >= F_r + 9`. A nested frame inside that frame whose only contents are a delay (`...`), or which is empty, is laid out **after** the lanes are
fixed: the lanes are as if it were absent. Lanes `P Q R`, a two-line self message on `Q` in `group Outer`:

| case | x_R | outer frame | inner frame |
|-|-|-|-|
| `self-in-frame` (no inner frame) | 222.529 | 77.442 .. 213.529 (`x_R - 9`) | |
| `self-then-delay-frame` | 222.529 (ours 204.529) | 77.442 .. 232.090 (inner right + 25, past `x_R`) | 111.178 .. 207.090 (ours 9 to the left) |
| `self-then-empty-frame` | 244.529 (ours 226.529) | 13 .. 235.529 (`x_R - 9`) | 32 .. 127.912, title width only (ours to 242.529) |
| `self-then-message-frame`, `self-and-delay` | match ours | | |

Rule: solve the lanes without such frames, then draw them: an empty one is title-wide at `outer left + 19` (21.5); a delay-only one is title-wide at `x_Q + 17.736` (the
self-message lane; one case, the 17.736 is measured, not explained); the outer frame then covers it (`inner right + 25`) even past the next lane. Ours drops the outer push by 18.
Corpus: `usecase-5-diagram1`, lane `AI = 690.359 + 9 = 699.359` (the outer frame right without the delay frame).

### 23.4 Blank lines in a note body (R-BLANK; SEQ-21-note-blank-lines)

The common indent `c` of a note body (the leading whitespace removed from every line, 17.10) is computed over the lines that hold something other than whitespace. Each line then
loses up to `c` leading characters, and the remainder decides what is drawn:

| remainder | drawn | width counted | case |
|-|-|-|-|
| empty | one `<text>` holding a single NBSP, no `textLength` | 0 | `tab-indent-blank-tabs`, `space-indent-blank-spaces`, `blank-shorter-than-indent` (ours 24 or 8 NBSPs with a length) |
| spaces only | an NBSP run with its `textLength` (4.113 a space) | the run | `blank-spaces-longer` (4 spaces 16.453), `no-indent-blank-spaces` |
| tabs only | **no** `<text>` element | 8 spaces a tab (32.906 a tab) | `blank-tabs-longer` (2 tabs, note width `65.8 + 20` = 86), `no-indent-blank-tabs` (3 tabs, 119) |
| empty line in the source | nothing (as today) | 0 | `empty-line` |

The empty line's row height is kept in every case. Corpus: `ex6`, a `\t\t\t` line in a note indented by three tabs: the oracle draws one NBSP; ours draws 24 NBSPs with
`textLength 98.719`, which flips the order of the `t|#82` text items (the only T2 failures of the file).

### 23.5 Note text alignment (R-ALIGN; SEQ-31-text-alignment-center)

`skinparam DefaultTextAlignment center` or `skinparam NoteTextAlignment center`:

- every note is **9 wider** (exact width `T + 29`), its text block starts at `note left + 15` (not `+ 6`), and each line is centred on the widest line: `default-center`, note over A
  76.619 .. 233.619 (157 against 148), first line at 91.619, `short` at `91.619 + (127.912 - 32.862)/2 = 139.144`. The 9 does not scale with the font (`center-font-20`: 226 against 217);
- a message label is centred on the midpoint of its two lifelines, each line separately (`label-two-lines`: `first line` at 90.292, the second at 33.83); the lane gap does not change.
  A self message label stays at `lane + 7` (`label-self`).

`DefaultTextAlignment right`: the note width does not change; the text block starts at `note left + 10` and each line is right-aligned to `note right - 10.088` (`default-right`:
`short` at 177.169). `<style> note { HorizontalAlignment center }` centres the lines inside the block without widening the note (`style-center`: `short` at 125.644, first line at
`left + 6`). Corpus: `actor-sequence` (centre).

### 23.6 `skinparam Padding` and a note in a frame (R-PADNOTE; SEQ-33-padding-frame)

`Padding p` widens a note by `2p`. Inside a frame the text-driven note's interval is still `[left - 21, right + 21]`, and the frame's left edge stays at 13 (`note-in-frame-2`: frame
13 .. 220.645, ours 11; `note-in-frame-5`: frame 13, ours 8); the lanes move right by `p` instead (A 116.823 against ours 114.823). Ours subtracts `p` from the frame's left edge.

### 23.7 A frame header with a bracket comment under `Padding` (R-PADCMT; SEQ-33-padding-frame)

`group Title [comment]` with `Padding p`: the frame is **`4p`** wider than at `p = 0` (ours `2p`: `comment-header-1` 231.282 against ours 229.282; `-4` 243.282 against 235.282), and the
first row inside the frame is `max(0, 2p - 2.045)` lower than ours (`p = 1`: 0; 2: 1.955; 4: 5.955; 6: 9.955; the frame bottoms 157.375, 177.375, 197.375 against ours 155.42, 171.42,
187.42). The plain header (`plain-header-p`) already matches. Corpus: `actor-sequence`, with 23.5 and 23.6.

### 23.8 Note shadowing (R-SHADOW; SEQ-21-note-shadowing)

`skinparam note { Shadowing true }` makes every note's **footprint** 3 wider and 3 taller for layout; the drawn path is unchanged. `over-shadow`: lanes `+1.5` (A 104.473 against
102.973 without shadow), canvas `+3` each way; `three-shadow`: three notes, canvas height `+9`, lanes `+1.5`. Corpus: `write_summary_list_error` (three notes: height +9, lanes +1.5).

### 23.9 A heads-driven `note over` in a frame contributes only its heads item (R-IMG; SEQ-19-note-over-widened-frame)

Corrects 19.3.1 for a heads-driven note: when the note's width is set by the lanes (`W_h > W_t`), its own interval `[left - pad, right + pad]` is **not** an item of the frame; only the
heads item `[head_left_i - 16, head_right_k + 16]` is. A label that widens the lanes therefore does not move the frame's left edge with the widened note:

| case | first head | frame left | ours |
|-|-|-|-|
| `actor-widened` (actor `Ab`, figure half 13.5 wider than the label) | 357.153 - 13.5 = 343.653 | 327.653 | 298.150 (`note left - 16`) |
| `participant-widened` | 340.918 | 324.918 | 296.782 |
| `natural`, `actor-two-line-widened` (text-driven or not widened) | | match | |

Corpus: `imaging_service_request_workflow`: the actor's label left is 48, the frame left is 32. 21.7 is resolved by this rule.

### 23.10 `note over` box members from the box's first member (R-BOXSPAN; SEQ-27-box-note-span)

Generalises the first two bullets of 19.5. A `note over` whose first lane is the **first member** of a box, spanning `m` lanes in total, has its left edge at

    note left >= B_l + 9 + 5 (m - 1) + 5 [the span leaves the box]

where `B_l` is the box's left edge (16 for a box at the diagram's left edge, `previous head right + 6` otherwise). It holds for text-driven and heads-driven notes:

| case | m | leaves | note left |
|-|-|-|-|
| `one-lane` | 1 | no | 25 |
| `two-members`, `heads-driven` | 2 | no | 30 (ours 15; heads-driven 19.636) |
| `three-members` | 3 | no | 35 |
| `member-and-outside` | 3 | yes | 40 |
| `member-and-two-outside` | 4 | yes | 45 |
| `lane-before-two-members` (B_l 37.738) | 2 | no | 51.738 |
| `lane-before-member-outside` | 3 | yes | 61.738 (ours 51.738) |
| `second-member` (note over the second member) | | | no box term (15) |

- **Natural anchor.** The bound is checked on the **natural** geometry (the note at `W0`, the lanes at their message-free spacing, 19.2): a self message that widens the gap
  inside the span does not move the first lane. `natural-anchor`: `x_E` stays 195.371 (as in `lane-before-two-members`) and only `F` moves (497.568); ours puts `E` at 60.047.
  The drawn note is then centred on the actual lanes (`centre - 0.406`, as for any note over).
- **Single-member box.** When the box has one member and the span leaves it, the margin is **2.57 larger** (`single-member-outside` 37.57, `single-member-two-outside` 42.57).
  Measured on two cases; not explained (23.25 item 6).

Corpus: `surveillance-workflow` (the predicted move of `SR` is `-63.609`, the file's error `-63.61`), `surveillance-workflow-measure` (reduced: box at the left edge, note over
`ECR, MR`: note left 30, ours 15).

### 23.11 A reversed `note over` from a box member (R-REV; SEQ-27-box-note-span `reversed-*`)

`note over Y, X` written with the later lane first, where `X` is the last member of a box and `Y` is to the right of the box: the box's right edge is

    R = x_X + (h_X + h_Y)/2 + T/2 + sum of h over the lanes between + 19.5

`h` half head widths. `reversed-20` (20 `m`, `T = 242.73`, `h_A = 63.044`, `h_Z = 37.133`, `h_M = 13.03`): `R = 83.044 + 50.089 + 121.367 + 13.03 + 19.5 = 287.03` (oracle 287.030);
`reversed-10`, `-40` step by `T/2`. The lanes after the box start from `R` as after any box; the note is centred on its lanes. Without a box (`reversed-no-box`) the reversed note is
the normal one. Corpus: `usecase2-processflow`, `R = 329.93`.

### 23.12 A frame after a box (R-FRAMEBOX; SEQ-19-frame-after-box)

A frame whose first involved lane is the first lane after a box has `F_l >= R` (the box's right edge), in addition to `F_l >= x_p + 9` (19.3.4). `note-in-frame`: frame left
150.089 = box right (ours 115.273), `x_B = 211.931` (ours 177.115). The message form (`message-in-frame`) already satisfies it (frame left `x_B - 16`). Corpus: `usecase2-processflow`,
`x_HIS = R + 63.28 = 393.21`.

### 23.13 `note right` without `of` after a message to a box's last member (R-NBOX; SEQ-27-box-note-right-unbound)

An unbound `note right` (21.6.1) after a message whose rightmost lane is the last member of a box is **not** a box member's note: the box keeps its width (`box-note-right`: box right
82.993 = head right of B + 4) and the next lane is not pushed (`x_C = 110.836`, ours 346.560; `box-note-right-destroy` the same). `note right of B` grows the box (to 318.330) and
pushes `C` (346.173), as ours does for both. Without a box, both forms already match. Corpus: `NutsXzorgviewer` (box `Opvrager` right 1808.948, ours 1963.293; `Adressering` 94.9 to the
left of ours), `Security-Design-seq` (`AOBron` 21.2).

### 23.14 The canvas when a box holds a right note (R-BOXCANVAS; SEQ-27-box-canvas)

- Width: `ceil(note exact right + 16)` as without a box (`box-note-right`: note right 283.966, canvas 300, ours 310 from the box). The box ends `note right + 9.212` (293.178).
- Height with a box: `ceil(box bottom + 14)` (`box-note-right` 196 from 181.908; `box-note-right-no-footbox` 165 from 150.420, ours 164; `box-only-no-footbox` 130, ours 129).

Corpus: `uc_3` (285 = `ceil(box bottom + 14)`; the note there measures the trailing space of `"determined "`).

### 23.15 A note over a box's first member inside a frame (R-BOXFRAME; SEQ-19-note-box-first-in-frame)

19.5's `note left = previous head right + 15` still holds inside frames; the frame bound (19.3.2) is a second lower bound and the larger wins. `one-frame`: note left 71.696, as
unframed (ours 63.348, the frame bound alone), frame left `71.696 - 21`; `two-frames`: the frame bound (88.348) is larger, ours matches. Corpus: `image8`, lane `gf` from its widest
note (`131.145 + W/2 = 265.57`).

### 23.16 `note left of X` inside a frame (R-NLFRAME; SEQ-19-note-left-of-in-frame)

A `note left of X` inside a frame never shifts the whole diagram. Its interval in the frame is `[note left - 21, ...]`, bounded by `F_l >= x_p + 9` (`x_p` the lane before the frame's
first involved lane), so `note left >= x_p + 30`, and the lanes from `X` on move right to make room (`X = note right + 5.564`, the usual `note left of` gap):

| case | x_A | x_C | note | frame |
|-|-|-|-|-|
| `unframed`, `note-only` | 224.839 | 290.564 | 15 .. 285 | |
| `framed` (frame involves B..D) | 21.830 (ours 243.839) | 327.394 | 51.830 .. 321.830 | 30.830 (`x_A + 9`) |
| `framed-nested-after` (a nested frame after the note) | 21.830 | 327.394 | same | outer 19.686 = nested left `x_B - 16` - 19 |
| `framed-note-only` (frame involves only C) | 21.830 | 360.250 | 84.686 .. | 63.686 (`x_B + 9`); ours pushes D by 78.9 |

Corpus: `image7`: note left of `cps` at `x_gf + 30 = 177.207`, `x_cps = note right + 5.39` (Arial notes); note left of `gp` at `x_cps + 30 = 539.597`; frames `x_gf + 9 = 156.207`,
`x_cps + 9 = 518.597`. Depth 1 only is pinned.

### 23.17 Incoming `?->` labels (R-INC; SEQ-10-incoming-label)

`?-> X : label`: the arrow starts at x 10, the label at 17; `x_X >= 17 + w + 17` (`single`: `x_F = 17 + 112.131 + 17 = 146.131`, ours 83.881). With `&` the next incoming message
starts at the previous target's lifeline: `x_next >= x_prev + 7 + w + 17` (`parallel`: `x_I = 73.133 + 7 + 46.96 + 17 = 144.093`, `x_F = 144.093 + 7 + 86.09 + 17 = 254.187`). Without
`&` each reserves its distance from x = 10. Its actual shaft starts at the target minus that distance when earlier lanes
already make the target sit farther right (`sequential`: x = 10, 31.984 and 22.620). Horizontal `Padding p` adds `2p`
to the required span and `p` to the label inset (stored `payload-comparison`). Corpus: `payload-comparison` (the incoming part; the rest is 23.25 item 3).

### 23.18 The row after a `create` (R-CREATE; SEQ-16-create-next-row)

After a message that creates its target (`create B` or `A -> B **`), the created head's top is `shaft - 21.311`; the **next** row's shaft is at least `created head bottom + 22.311`.
For a one-line head that is 2.178 lower than ours (`one-line-head` canvas 162 against 160), for two lines 18.667 (`two-line-head`, `create-keyword`, `then-activate`: 212 against 193),
three lines 35.155 (`three-line-head`: 261 against 232). Corpus: `Security-Design-seq` (canvas height 53.82 over ours, from its creates).

### 23.19 A note bound to an inner frame inside outer frames (R-NESTNOTE; SEQ-21-note-bound-nested-frame; open question d)

A frame-bound note (21.6.3) after the `end` of an inner frame that is itself inside other frames:

- **Right.** The enclosing frame's right edge is `note exact right + 31` (exact right `inner x2 + 5 + T + 20`); each further enclosing frame `+25`. `right-depth-2`: note exact right
  226.947, outer frame 257.947 (ours 248.947, +22); `right-depth-3` 276.947, 301.947; `right-depth-4` +25 again; `right-middle-of-3` (bound to the middle frame) the same `+31`, then
  `+25`. The lane after the stack is `outermost F_r + 6.173` **on the natural geometry**: `right-label-widened` (a label widens `A`–`B`, the note and frames move right) keeps
  `x_C = 264.120`; `right-long-head` keeps it too.
- **Left.** `note left` bound to an inner frame: note exact right `= inner frame left - 6` (22.6); the note's left edge is `18 + 19 k`, `k` the number of enclosing frames
  (`left-depth-1` 18, `-2` 37, `-3` 56); each enclosing frame's left edge is `note left - 24` then `- 19` (13, 32). The lanes left of the note move with the shift (`x_A = 128.954 + 19 k`);
  ours puts `A` at 21.83 for `k >= 1`.

Corpus: both `data-element-submission` copies: note exact right 1106.817, outer frame 1137.817. The lane after the stack is `F_r + 9.0` there against 6.173 in every probe (23.25 item 1).

### 23.20 A tall frame-bound note and the lifeline end (R-TALL; SEQ-21-note-bound-tall; open question a)

Corrects 1367 6c / 22 review fix (c) ("15 past"): when a frame-bound note (after an `end`) reaches below where the lifelines would end, the lifelines end **10.0** below the note's
bottom (`right-after-last-frame`: note bottom 159.488, lifeline end 169.488; ours 175.352, `+15.864`); the canvas then follows 19.6 (footbox `ceil(tail bottom + 11)` = 211;
`right-no-footbox` `ceil(lifeline end + 10)` = 180). The same for `left-after-last-frame`, `right-then-message`. An enclosing outer frame's bottom does not grow for it
(`right-bound-inner-frame`; the width there is 23.19). A note bound to a message (`right-of-message`, `right-inside-frame`) keeps its normal row and matches ours; `note over` and
`note right of` after a frame are normal rows (`over-after-frame`, `right-of-after-frame`: match).

### 23.21 `scale ->` is a message (open question b; SEQ-07-scale-as-participant)

`scale -> Bob`, `scale --> Bob`, `scale -[#red]> Bob`, alone or followed by other lines, with or without a label, are a message from a participant named `scale` to `Bob` (the coloured
form draws the arrow `#FF0000`). Ours matches on all 8 cases (canvas and lanes equal); no rule needed.

### 23.22 A note declared outside a box (open question c)

- **Sequence.** `note over A` written before the `box` that declares `A` attaches to `A`; `A` joins the box when the box is read, and 23.10 applies (note left 25 for a box at the
  edge). A floating `note "x" as N` is an error in a sequence diagram (the oracle reports the line).
- **Graph (flagged, not sequence).** In a class/object diagram an outside-declared note `N` linked to a member of a `package` takes the column of the linked member in the rank above, and the
  package's members are laid out reversed (`B, A` for declared `A, B`; C1 of 1363): `N .. A` puts `N` right (x 59), `N .. B` left (x 6); ours puts `N` left and the members in
  declared order. Pinned by six scratch probes, not stored as a case here (graph is outside this sequence round); recorded for a graph session.

### 23.23 Order of evaluation

1. **Sizes** (before any lane is placed): note width and footprint from text, alignment (23.5), `Padding` (23.6), shadow (23.8), blank lines (23.4); frame header width (23.7).
2. **Natural geometry**: heads at their message-free spacing; `W0` of each note over (19.2); the box-span bound (23.10), the reversed-note box edge (23.11) and the note-over-first-
   member bound (19.5, 23.15) are evaluated here and become fixed lane requirements.
3. **Lane solve**: all requirements (labels, incoming labels 23.17, notes, the box terms, frame pushes 19.3.4 with 23.12 and 23.16) as one longest path in lane order (23.2).
   Frames holding only a delay or nothing are left out (23.3); an unbound `note right` beside a box's last member adds nothing (23.13).
4. **Frames**: item intervals (23.9: a heads-driven note over gives only its heads item), nesting, then frame-bound notes (23.19), which widen the enclosing frames; the lane after a
   frame stack is pushed from the natural-geometry frame (`+6.173`, 23.19).
5. **Rows**: create rows (23.18), shadow heights, the bracket-comment header (23.7), the lifeline end below a tall bound note (23.20).
6. **Canvas**: 19.6, with 23.14 for a box.

### 23.24 Case index

| case | probes | section |
|-|-|-|
| `SEQ-07-overlapping-spans` | spanning labels in both orders, both directions | 23.2 |
| `SEQ-25-delay-frame-lane-push` | self message in a frame, then a delay-only, empty or message frame | 23.3 |
| `SEQ-21-note-blank-lines` | tab or space indents with blank, shorter or longer whitespace lines | 23.4 |
| `SEQ-31-text-alignment-center` | `DefaultTextAlignment` / `NoteTextAlignment` center and right, `<style>`, label forms | 23.5 |
| `SEQ-33-padding-frame` | `Padding` 0 to 6 with a note in a frame and with a bracket-comment header | 23.6, 23.7 |
| `SEQ-21-note-shadowing` | shadowed notes over, right, three | 23.8 |
| `SEQ-19-note-over-widened-frame` | heads-driven note over an actor or participant in a widened frame | 23.9 |
| `SEQ-27-box-note-span` | note over box members, 1 to 4 lanes, in and out of the box, natural anchor, single-member box, reversed | 23.10, 23.11 |
| `SEQ-19-frame-after-box` | note or message in a frame after a box | 23.12 |
| `SEQ-27-box-note-right-unbound` | `note right` and `note right of` beside a box's last member | 23.13 |
| `SEQ-27-box-canvas` | box with a right note, with and without footbox | 23.14 |
| `SEQ-19-note-box-first-in-frame` | note over a box's first member, unframed and in one or two frames | 23.15 |
| `SEQ-19-note-left-of-in-frame` | `note left of` in a frame, nested frame after, note only | 23.16 |
| `SEQ-10-incoming-label` | `?->` single, sequential, parallel | 23.17 |
| `SEQ-16-create-next-row` | create with one- to three-line heads | 23.18 |
| `SEQ-21-note-bound-nested-frame` | bound note right/left at depth 1 to 4, widened, long head, no lane after | 23.19 |
| `SEQ-21-note-bound-tall` | tall bound note after a frame, footbox, inner frame, message-bound, `over` / `right of` | 23.20 |
| `SEQ-07-scale-as-participant` | `scale ->` forms | 23.21 |

Each case stores official output and an `ours/` snapshot of the current renderer (generated with the CLI jar built from the current sources; see decision 1373), so the snapshot check
passes and an implementation's diff shows the change.

### 23.25 Open at the end of the spec session

1. **The lane after a stack of frames with a bound note** (23.19): `outermost F_r + 6.173` in every probe (anchored to the natural geometry), `F_r + 9.0` in `data-element-submission`.
   A probe that reproduces 9.0 is missing; the 9.0 may be the 19.3.4 push with the actual geometry when a lane between is involved.
2. **image8, lane `cps` +89**: a `note over cpc, cps` in a frame spanning the box `gf, ge`; 23.10 and 23.15 do not cover a note whose first lane is before the box and whose last is after
   it.
3. **payload-comparison, lane `S` shifted 440**: an outgoing `S -> ]` (or `->]`) under `!pragma teoz true`; not reduced to a rule.
4. **surveillance-workflow-measure, `ECR -33.94`**: 23.10 explains the reduced note; the full file's `ECR` error is only partly predicted (an edge box whose margin is beyond 16 in ours).
5. **3_02_write_tcu, 2 px**: `skinparam Padding 1` on an implicitly declared lane adds 2 px in the oracle; inside T2 tolerance on its own.
6. **Single-member box, +2.57** (23.10): constant in two cases, cause unknown.
7. **Ours over-pushes the lane after a frame that holds only a note** (`SEQ-19-frame-after-box` `no-box` C +42.257, `SEQ-19-note-left-of-in-frame` `framed-note-only` D +78.9, the
   `usecase2-processflow` lane `ARR1` 292.785 against `F_r + 9 = 278.438`). The oracle follows 19.3.4 (`max(natural, F_r + 9)`); ours adds the note's own push as well. Not a new
   rule, an implementation defect.
8. **Canvas 1 px** in `SEQ-31-text-alignment-center` `plain` (237 against 236): a pre-existing rounding of a `note left of` near the right margin, not a cause of any of the 19.
9. **The delay-only frame's x** (23.3: `x_Q + 17.736`) is measured on one case.

### 23.26 Ranked fix list for an implementation session

| # | rule | corpus files | effort |
|-|-|-|-|
| 1 | R-ORDER (23.2): longest-path lane solve | workflow-with-moh, 3_02_write_tcu | medium (solver change, many snapshots may move) |
| 2 | R-BOXSPAN, R-REV, R-FRAMEBOX, R-BOXFRAME (23.10 – 23.12, 23.15) | surveillance-workflow x2, usecase2-processflow, image8 (part) | medium |
| 3 | R-NBOX, R-CREATE (23.13, 23.18) | NutsXzorgviewer, Security-Design-seq | small |
| 4 | R-DFRAME (23.3), R-NLFRAME (23.16) | usecase-5-diagram1, image7 | small |
| 5 | R-BLANK, R-ALIGN, R-PADNOTE, R-PADCMT, R-SHADOW, R-IMG, R-BOXCANVAS (23.4 – 23.9, 23.14) | ex6, actor-sequence, write_summary_list_error, imaging, uc_3 | small each |
| 6 | R-NESTNOTE, R-TALL (23.19, 23.20) | data-element-submission x2 (frame term only) | small; lane push open |
| 7 | R-INC (23.17) | payload-comparison (part) | small |


### 23.27 Round 12 implementation (decision 1378)

- For a heads-driven note spanning adjacent lanes, use only the heads item when a message in the same frame widens
  that pair beyond its natural gap. Keep the note item for the natural-width and intermediate-lane cases in 19.3.
  Those older probes place the frame tab from the note.
- A box-spanning note ending in another box keeps the first box's 9 px inset. A note across the whole box determines
  a symmetric extent from the first and last lanes on their natural spacing. The widest spanning note supplies the
  extent, including a note inside a frame. A reversed span straight from a box onto the immediately following lane
  puts that lane at `2 * boxRight - lastMemberX + 12` in `reversed-no-middle`.
- A frame header starts at the frame's item edge. For a note over its first lane, that edge can be left of
  `firstLaneX - 16`; measure the header's right edge from there before adding the next lane's 9 px clearance.
  In `image8` the inner frame starts at 121.024, its header ends at 780.922, and `cps` sits at 789.922.
  The same file places both lines of its divider label at x = 403.930, aligned to the left within the divider.
- The left edge of an unlabelled delay-only nested frame follows the midpoint of the outermost lanes minus 16.
  In `self-then-delay-frame` that is `(31.827 + 222.529)/2 - 16 = 111.178`.
- An activation on the creation row moves the drawn participant head 5 px to the bar edge. A delay only interrupts
  a lifeline during that participant's lifetime. A short right note after an activated, cross-ended self message
  clears the active lane by 5 px per activation level.
- The enclosing frame of a nested bound note clears its exact right edge by 31 px. In the simple pair-of-lanes
  probes the following lane is 6.173 px past the natural frame stack, measured with the bound frame's own labels.
  In the `data-element-submission` files the bound frame contains other notes and a self message. Measuring the
  contents of the frame stack and clearing its actual right edge by 9 px gives x = 1146.817 for the next lane.

Both surveillance workflow files and both `data-element-submission` copies now pass corpus T2. The outgoing arrow in
`payload-comparison` and the three incoming arrows all match the stored horizontal spans. Every lane is 438.734 px
left of the stored output. A separate spec probe is needed to identify the source of that horizontal translation
under `teoz`.

## 24. Round 13: the two sequence T2 leftovers after round 12 (decision 1386)

Spec session on the oracle (`plantuml` 1.2026.10, `!pragma layout smetana`, SANDBOX), no build run. After decision 1378
the corpus has two sequence images that miss T2: `payload-comparison` (all lanes 438.734 px left of the stored output)
and the sequence image of a mixed file under `medcomdk` (three divider labels 5 px off). Both were reproduced with a
CLI jar built from `HEAD` (f690969b) with plain `javac`, reduced against the oracle with purpose-written probes, and
the resulting rules were checked by hand against the stored official SVG. The probes are stored as feature cases
(24.8); every number below is from their official output unless it names a corpus file.

Notation as in 23: `x_P` is the lifeline x of lane `P`. For a message `m`, `req(m)` is the horizontal room its label
asks for between its two lifelines: `w + 24` for a label of width `w` (the `7 + w + 17` of 23.17), `24` for a message
without a label or with an empty one (`A -> B :`). Horizontal `skinparam Padding p` adds `2p` to the `req` of a
labelled message only (an unlabelled one stays 24).

### 24.1 The two files

| corpus image | cause | rule | prediction checked on the stored file | status |
|-|-|-|-|-|
| `HL7/fhir-subscription-backport-ig/.../payload-comparison.plantuml` | two `&` groups of reversed messages that all point at the first lane `S` | 24.3, 24.4 | `x_S = 531.235` (stored 531.234), every other lane keeps its gap to `S` | covered |
| `medcomdk/dk-medcom-ref-lm/input/plantuml/fhir-henvisning-use-cases-claude.puml`, image `FHIR_Henvisning_Use_Cases` | `!theme plain`: the divider bar starts at x = 10, not at the theme's content margin 20 | 24.6 | bars `10 .. 1033.069`, label boxes centred on them: `443.165`, `444.082`, `410.922` (ours +5) | covered |

The comparator run on our current output (the conformance `ModelComparator`, compiled from `HEAD` into the scratch
slot) lists exactly these items: 53 position and 17 order violations in `payload-comparison` (all from the uniform
shift), and `t|Sektion 1 · Henviser`, `t|Sektion 2 · Visitator`, `t|Sektion 3 · Udvekslingsdialog` off by 5.0 in the
`medcomdk` image. Neither the outgoing arrow, the incoming chain, the `ParticipantPadding` warning banner nor the
closing note row of `payload-comparison` moves `S`: removing each one alone leaves the oracle's `x_S` unchanged (the
incoming chain only sets the gaps right of `E`, 23.17; the banner, the note row and the outgoing arrow only change the
canvas height).

### 24.2 Two overlapping messages joined by `&` (R-PAR; SEQ-40-parallel-shift)

Two lane-to-lane messages on one `&` row whose spans overlap by more than a point push lanes apart, even though both
arrows still sit on the same row. Let `x°(P)` be the x of lane `P` solved with every requirement of the diagram
**except** those of the other messages of the same `&` group, raised by the `req` of each group message whose right
lane is `P`. Call the message with the longer lane span the outer one, the other the inner one. Then:

- the outer message points right (its tip is its right lane): the inner message's left lane gets the lower bound
  `x ≥ x°(right lane of the outer)`;
- the outer message points left (its tip is its left lane): the outer message's left lane gets the lower bound
  `x ≥ x°(right lane of the inner)`.

In words: the inner message is moved past the outer message's tip, in the outer message's direction. The bound is a
fixed number taken from the first solve; the lanes are then solved again with it, so every lane at or right of the
bounded lane moves by the same amount and lanes left of it stay. Lanes `Aa Bb Cc Dd` (natural x 25.695, 66.823,
107.684, 149.761):

| image | messages | bound | official |
|-|-|-|-|
| `rev-two` | `Bb --> Aa : w` & `Cc --> Aa :` | `x_Aa ≥ x°(Bb) = 25.695 + 97.398` | `Aa` 123.093 |
| `rev-two-swapped` | `Cc --> Aa` & `Bb --> Aa` | `x_Aa ≥ x°(Bb) = 66.823` (the nearer source, whatever the order) | 66.823 |
| `fwd-same-target` | `Aa -> Cc` & `Bb -> Cc : w2` | `x_Bb ≥ x°(Cc) = 66.823 + 147.602` | `Bb` 214.424, `Aa` stays |
| `fwd-nested` | `Aa -> Dd` & `Bb -> Cc : w2` | `x_Bb ≥ x°(Dd) = 149.761` (the label of `Bb -> Cc` is not in `x°(Dd)`) | `Bb` 149.761 |
| `rev-nested` | `Dd -> Aa : w1` & `Cc -> Bb` | `x_Aa ≥ x°(Cc) = 107.684` | `Aa` 107.684 |
| `rev-then-fwd` | `Bb -> Aa` & `Aa -> Cc : w2` | `x_Aa ≥ x°(Cc) = 25.695 + 147.602` | 173.297 |
| `fwd-then-rev` | `Aa -> Bb : w1` & `Cc -> Aa` | `x_Aa ≥ x°(Bb) = 25.695 + 128.184` | 153.879 |
| `rev-prior-row` | an earlier row `Aa -> Bb` with a wide label, then `Bb --> Aa` & `Cc --> Aa` | `x°(Bb)` includes the other row: 253.525 | 253.525 |

No bound when the two messages share their source (`fan-out` `Aa -> Bb` & `Aa -> Cc`; `fan-in-reversed-source`
`Cc -> Aa` & `Cc -> Bb`), when they only touch (`chain` `Aa -> Bb` & `Bb -> Cc`) or when they are disjoint in either
order (`disjoint-swapped`): ours already matches those four. Rows of `&` notes (19.8) and `?->` chains (23.17) are not
messages between two lanes and never give a bound. The `!pragma teoz true` line makes no difference (scratch probes with
and without it give the same lanes; of the stored images only `rev-padding` carries it).

### 24.3 Three or more reversed messages into one lane, and later groups (R-PARCHAIN; SEQ-40-parallel-shift)

A group `m1 & m2 & ... & mn` of messages that all end at the same lane `T` and start at lanes right of it, written
nearest source first, gives a running bound `K` on `x_T`:

1. the second message: `K = x°(source of m1)` (24.2);
2. each further message `mk` (`k ≥ 3`): `K = K + req(m1) + ... + req(m(k-1))`;
3. the first link of a later such group in the same diagram, also after rows in between: `K = max(K + req(m1),
   x°(source of m1))`, then step 2 inside that group.

The final `K` is the lower bound of `x_T`; the lanes are solved again with it (24.2). It is a cumulative quantity, not
a lane position: with four unlabelled messages the increments are 48 and 72.

| image | group(s) | `K` | official `x_Aa` |
|-|-|-|-|
| `rev-three-first` | `Bb --> Aa : w` & `Cc --> Aa :` & `Dd --> Aa :` | `123.093 + 97.398 + 24` | 244.491 |
| `rev-three-mid` | label on the second | `66.823 + 24 + 97.398` | 188.221 |
| `rev-three-labels` | `w` on the first, a wider `w'` (`req` 202.471) on the second | `123.093 + 97.398 + 202.471` | 422.962 |
| `rev-four` | four unlabelled, sources `Bb Cc Dd Ee` | `66.823 + 48 + 72` | 186.823 |
| `rev-two-groups` | `Bb --> Aa` & `Cc --> Aa`, twice | `max(66.823 + 24, 66.823)` | 90.823 |
| `rev-groups-apart` | the same with `Aa -> Dd` between the groups | as `rev-two-groups` | 90.823 |
| `rev-groups-differ` | then `Cc --> Aa` & `Dd --> Aa` | `max(66.823 + 24, x°(Cc) = 107.684)` | 107.684 |
| `rev-group-labels` | the second group's first message carries `w` | `x°(Bb) = 123.093` (the other group's label counts), then `max(123.093 + 97.398, 123.093)` | 220.491 |

The label of the third message (`three-rev-last-wide` in the scratch probes) enters only `x°`, never `K`.

### 24.4 Padding (SEQ-40-parallel-shift `rev-padding`)

`skinparam Padding 2`, `!pragma teoz true`, a three-message group and a two-message group, labels `w` on the first
message of each: natural `x_Aa = 27.695`, `req(w) = 97.398 + 4 = 101.398`, unlabelled `req = 24`:
`K = 129.093`, then `129.093 + 101.398 + 24 = 254.491`, then `max(254.491 + 101.398, 129.093) = 355.889` (official
355.889). Scratch probes with `Padding 0` and `5` give 341.889 and 376.889 the same way.

**Corpus check, `payload-comparison`.** `x°` from the first solve: `x_S = 57.476`, `x_E = 57.476 + 170.486 = 227.962`
(the `S --> E : Return FHIR Resources` label, `142.486 + 24 + 4`). First group `E --> S : HTTP 200: OK & I --> S: &
F --> S:`: `K = 227.962`, then `+ (88.766 + 28) + 24 = 368.728`. Second group `E -> S: Fetch FHIR Resources & I -> S:`:
`K = max(368.728 + 134.507 + 28, 227.962) = 531.235`. Stored `x_S = 531.234`; `x_E = x_S + 170.486 = 701.72` as
stored. The group `S --> E & S --> I` shares its source and gives no bound; the closing `note over S` row is an
absolute clamp (`x_S ≥ 92.5`) that `K` already exceeds (in a reduction without the first group the oracle gives
`x_S = K = 161.853` against a note clamp of 76.339: the larger wins). The canvas and the outgoing `S -> :` arrow follow
the lanes.

### 24.5 A bare outgoing message (R-BARE; SEQ-10-outgoing-bare)

`A -> : label` (no target, no `]`) is laid out exactly like `A ->] : label`: the label starts at `x_A + 7`, the shaft
ends at `label right + 11` (tip `+ 15`) and reserves that room, the canvas grows with it (`bare` and `bracket`: shaft 36.469 .. 153.651, canvas 170; same
for a dashed arrow, `bare-dashed`: shaft to 206.527, canvas 223; with the pragma, `bare-teoz`). Ours draws the bare
form short (to 109.758, canvas 126) and only the bracket form long. Without a label the bare form already
matches (`bare-no-label`; the bracket form without a label was not probed). Ours' `bracket` canvas is 168 against 170: a 2 px canvas difference inside T2, not studied.
No corpus file fails on this; `payload-comparison` uses the bare form, and ours already reaches the right edge there
because the canvas is wider than the arrow.

### 24.6 The divider bar under `!theme plain` (R-DIVBAR; SEQ-24-divider-theme-plain)

A divider bar (`== text ==`) spans `[10, W - 10]`, where `W` is the exact (unrounded) canvas width, and its label box is
centred on the bar. This holds with and without `!theme plain`. The theme moves the content (heads, frames, notes) 10
further in on each side (`W = content right + 20`, ours already does this), but the bar keeps the outer margin 10.
Ours starts the bar at the content margin 20 under the theme and ends it at the content's right edge or at `W - 10`
depending on the element that ends the row:

| image | official bar | ours | label box x |
|-|-|-|-|
| `plain` | 10 .. 149.539 (`W` 159.539) | same | same |
| `theme`, `theme-title`, `theme-round`, `theme-actor` (heads end the row) | `10 .. W - 10` | `20 .. W - 20` | same centre, T2 passes |
| `theme-self` (self-message label ends the row) | 10 .. 304.654 | 20 .. 304.654 | 117.176 (ours 122.255) |
| `theme-note` (a right note) | 10 .. 290.626 | 20 .. 290.833 | 110.163 (ours 115.345) |
| `theme-alt` (an `alt` frame) | 10 .. 165.697 | 20 .. 165.697 | 47.698 (ours 52.777) |
| `theme-wide-label`, `theme-two-dividers` (a divider label ends the row) | `10 .. 10 + box + 24`, `W = box + 44`: canvas 348, 316 | `20 .. 20 + box + 24`: canvas 358, 326 | 22 (ours 32) |
| `plain-wide-label` | 10 .. 314.411, canvas 325 | same | same |

`roundCorner 8` gives the bar and the label box `rx = ry = 4` (`theme-round`; ours draws them square; T1 does not see
it). Under the theme the label box is `text + 18.443` wide against `text + 18.285` without it (0.158, both
`theme-*` images and the `medcomdk` file with its own font show no larger difference); not explained, inside tolerance.

Corpus: `medcomdk` image `FHIR_Henvisning_Use_Cases`: `W = 1043.069` (canvas 1044), bars `10 .. 1033.069`, label box
centres `521.535`: `443.165 + 156.74 / 2`, as stored. Ours draws `20 .. 1033.069` and centres on 526.535.

### 24.7 Order of evaluation

1. Solve the lanes as today (23.23), and keep that solve as `x°` (24.2), with each `&` group's own messages left out.
2. Walk the `&` groups in source order, computing the bounds of 24.2 and the running `K` of 24.3.
3. Solve again with the bounds as lower limits on their lanes; absolute clamps (note margins, 19.6) combine by `max`.
4. Dividers (24.6) and the canvas follow the final lanes.

### 24.8 Case index

| case | probes | section |
|-|-|-|
| `SEQ-40-parallel-shift` | 21 images: two-message overlaps of every kind, three and four reversed messages, several groups, `Padding 2`, the four no-bound patterns | 24.2, 24.3, 24.4 |
| `SEQ-10-outgoing-bare` | `A -> :` against `A ->] :`, dashed, with the pragma, without a label | 24.5 |
| `SEQ-24-divider-theme-plain` | dividers with and without `!theme plain`, ended by heads, a self label, a note, a frame, the divider label | 24.6 |

Each case stores official output and an `ours/` snapshot from the CLI jar built from `HEAD` f690969b (the jar
reproduced 63 existing snapshots byte for byte first, in `SEQ-10-incoming-label`, `SEQ-21-note-blank-lines`,
`SEQ-24-dividers`, `SEQ-40-parallel-rows`, `THM-01-sequence` and `JSN-01-json`). Currently failing T2: 17 of the 21
`SEQ-40` images (all but the four no-bound ones), `bare`, `bare-teoz`, `bare-dashed`, and the five divider images
whose label centre or canvas moves.

### 24.9 Open at the end of the spec session

1. A three-or-more group of reversed messages written farthest source first (24.3 is measured nearest first; the two
   message case does not depend on the order, `rev-two-swapped`).
2. Whether `K` carries across a group of another kind (24.2 patterns) or only across reversed same-target groups.
3. Groups of three or more that mix the 24.2 patterns (for example two overlapping forward messages and one reversed).
4. A self message inside an overlapping `&` group (the corpus `nl-generic-functions-ig` files have self messages in
   chains, which pass today and must keep passing).
5. The 0.158 wider divider label box under `!theme plain` (24.6) and the 2 px `->]` canvas (24.5).

### 24.10 Implementation order

| # | rule | corpus | effort |
|-|-|-|-|
| 1 | R-DIVBAR (24.6) | `medcomdk` sequence image | small: bar from 10 to `W - 10` in every theme, label box centred, label-driven canvas `box + 44` |
| 2 | R-PAR, R-PARCHAIN (24.2 - 24.4) | `payload-comparison` | medium: one extra solve; restrict to lane-to-lane messages with overlapping spans and distinct sources, so the chains, fan-outs and self messages of the passing corpus files stay as they are |
| 3 | R-BARE (24.5) | none | small |

### 24.11 Round 13 implementation (decision 1388)

- All 21 parallel probes match the stored lifeline coordinates to the displayed precision. The lane solver omits
  each eligible group's message constraints when it measures that group's reference lane. It carries reversed
  chain bounds by target lane. The final solve combines these bounds with the other lane and note constraints.
- A labelled bare arrow reserves at least 15 px from the label's right edge to the tip. It still reaches the
  existing right edge when other content sets a wider canvas, as in `payload-comparison` and the pharm-supply
  diagrams. A bare arrow from an activated lane retains its label's offset from the active bar.
- The divider bar follows the unrounded body width before titles and other furniture position the body. Plain-theme
  dividers honour `roundCorner`. Unthemed divider corners keep their existing rendering for the passing corpus.
