# 1318 Creole tables and legends: implementation

Date: 2026-12-03. Status: accepted (implementation of the spec in `docs/spec/creole-tables.md`, probes
`testdata/features/text/TXT-08-legend-table-*`).
Evidence: the five probe sets (all 56 images compared with the stored output), 30 corpus files that turned T1.

## Decisions

1. **Table geometry follows the spec, not the provisional constants.** A cell's text is the text between the bars with
   its blanks; a column is as wide as its widest cell line; a row is as tall as its tallest cell; no padding; the table
   block adds 2 px above and 2 px below itself. `LayoutOptions.cellPadX/cellPadY` are no longer read (the record keeps
   them so other callers compile).
2. **Cells are not stripped.** `CreoleParser.tableRow` keeps blanks, drops an empty cell (nothing between two bars),
   keeps a blank-only cell, removes `<#colour>` and the blanks before it (a cell left empty keeps one blank), takes the
   first colour of `<#a,#b>`, and gives an empty continuation line one blank. The cell colour pattern has DOTALL (cells
   with `\n`). A row starts with a bar (a row colour tag only at the very start) and **ends** with a bar; a real line
   break ends the row, only the `\n` escape lets a cell go on (the parser's segments now remember which kind of break
   ended them, and `FurnitureComposer` no longer rewrites `\n` into a real newline before parsing).
3. **Drawing order.** `TextLayout` carries `Box`, `RuleLine` and the new `GridLine` with the number of texts before
   them; `TextDrawing` draws a cell or row background just before the text of its cell, the frame (row lines, then
   column lines, `stroke:#000;stroke-width:1` in the font colour; 0.5 inside a sequence note) after the texts of its
   table, and rules in block order. A background rectangle writes `style="stroke:none;"` (`Stroke.NONE_WRITTEN`,
   a negative width, because `Stroke.of(NONE, 0)` writes nothing for every other shape).
4. **Blank-only texts in a cell are written as U+00A0** (a flag on `TextLayout.Text`); the spec said "verbatim" and was
   corrected. Blank lines of titles and legends use a different placeholder (`NBSP` + zero-width space) so that the two
   do not meet in `plainSpaces`. Runs of different sizes in a cell sit on the bottom edge of the line (spec 4).
5. **Rules**: exactly four `- = . _` characters; in a legend `====` is two lines two apart, `....` is dotted
   (`stroke-dasharray:1,2`) and every rule spans the legend box, not the content (`TextDrawing.draw(..., ruleBleed)`);
   in other contexts a rule is still one plain line (STA-01 m shows one line for `====`). A "titled rule" whose title is
   the rule's own character is a run of it: `-----` is a struck `-`, `---------` a struck `-` plus `----` (a marked
   run must hold a character).
6. **`<back:colour>`** accepts a name or `#RRGGBB`; `#name` and `#ff0` stay literal. **MediumPurple** is `#9370D8`.
7. **Legend background** equal to the page colour (white unless set, `none`, `#FFFFFF`, `#FEFEFE` on a `#FEFEFE` page)
   is `fill="none"`.
8. **Frame and trail of a legend (found while comparing, applies to text legends too).** The stored output of every
   probe (and of CMP-19 x, TXT-14-icon-furniture b, ACT-16 g, which are text legends) shows that a legend widens the
   frame to its box plus 24 in class-like diagrams (not 34), and that a legend that is the last furniture leaves 19 px
   below its box in class-like, sequence and activity diagrams (not 7). `FurnitureMetrics` now carries these
   (`legendFrameExtra`, `legendBottomTrail`); other presets keep their old values. A `legend top` with no title is 12
   down and the body starts 13 below it (class-like).
9. **Caption lift** (decision 1314 open item): a caption with no legend above it in a class-like diagram is 25 px
   higher than after a legend (`captionLift`); `TXT-14-icon-furniture/a` caption and footer now sit where the oracle's
   do.

## Not done

- `<back:colour>` highlight (`filter` / `feFlood`): the text is drawn without the background, as before. Affects the
  T2/T3 look of markup/e, f (the T1 text is unaffected).
- Title/header/caption width with icons (decision 1314 open item): the frame is 10 wider than the oracle's for
  `<&plus> Title <&clock>`; the block widths are equal, the oracle's frame is the block plus 22, ours plus 30. Not
  derivable from one probe, left.
- `legend {}` (and `title {}`, `caption {}`) in a `<style>` block of a class diagram: `<style>` is read by the tree
  family only. IDEA4RC_DATAMODEL and IDEA4RC_ModelOverview-no-colors keep failing on this and on layout.
- `!theme plain` in description diagrams (layers.plantuml, two files) gives no Verdana font; a theme problem, not a
  table one.
- `legend right` in a sequence diagram (`families/e-sequence`): the oracle places it right, ours centred (the
  sequence metrics say the alignment is ignored; this probe says otherwise for tables).
- Remaining probe differences: `families/a-c` canvas 1 px wider (class body, not the legend); `mixed/f` bullet 0.2 px;
  `markup/e`, `f` the `filter` attributes.

## Result

Corpus (baseline moved forward): T0 1676, T1 1574 -> 1604, T2 1418 -> 1419, T3 1676; no file dropped a tier. CLASS T1
416 -> 445, DESCRIPTION 215 -> 216, the rest unchanged. The new probes are in `TextSuiteTest` (floors raised).
Snapshots changed (approved) in ACT-16 g and p (legend canvas now equals the stored output), CMP-19 x and
TXT-14-icon-furniture b (text legends now equal the stored output), TXT-14-icon-creole a (a note table, now equal),
TXT-14-icon-furniture a (caption), and byte-order of lines in CLS-21 s, SEQ-06 b, STA-01 m (rules are drawn in block
order now).
