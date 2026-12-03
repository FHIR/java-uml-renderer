# 1100: Shared theme mechanism (WP-5.1)

Status: accepted. Builds on 0010 (style model), 0322 (the first `plain` handling) and `docs/spec/themes.md`, which is the
authority for every value. Evidence: stored official output only (`testdata/features/themes/THM-01..07`, the corpus
`official/` tree); the oracle was not run, no theme source was read.

## Model

- `org.hl7.fhir.uml.style.Theme` is a record: name, scale factor, and style values per diagram family
  (`ALL`, `SEQUENCE`, `ACTIVITY`, `CLASS`, `DESCRIPTION`, `STATE`, `MINDMAP`). A family's values are the `ALL` ones with
  its own on top.
- The values are **data**: `src/main/resources/org/hl7/fhir/uml/style/themes/{plain,spacelab,toy,vibrant}.properties`,
  keys `<family>.<skinparam name>` (the same format as `default-look.properties`), plus `scale` (`25/24` for spacelab).
  `Themes` loads and caches them. No code names a colour of a theme.
- Values use the skinparam names the family engines already read, so a theme needs no new reading code for colours,
  widths, fonts and corner radii. A few values no skinparam expresses are **theme-only keys** with a `theme` prefix
  (`themeactivationbackgroundcolor`, `themeparticipantpadding`, `themeleftshift`, `themenodepadding`,
  `themenodemargin`); a document skinparam of that name has no effect, which matters for the activation bar
  (SEQ-36/j: `skinparam activation { BackgroundColor }` does not colour the bar in the oracle, the theme does).

## Application order

A theme applies **at the position of its `!theme` line**: `Themes.apply(line, store, family)` writes the family's values
into the document's skinparam store at that point of the source-order replay. A `skinparam` before the line is replaced,
one after it wins (THM-07/skinthenplain, plainthenskin). A `<style>` block is above skinparams anyway (plainthenstyle,
checked for mindmap; the sequence engine does not read `<style>` blocks yet). The old separate theme layer
(`StyleResolver` theme argument) is no longer used by the engines; the resolver argument stays for API compatibility.

Per engine:

- sequence: `SequenceRenderer.replay` applies the theme in the directive order;
- activity: the parser keeps `!theme` lines among the directives, `ActivityRenderer` replays them in order;
  `ActivityDiagram.plainTheme` stays as the one flag the layout needs (decisions inherit the activity colours,
  white start and stop discs; decision 0322);
- tree (mindmap, WBS): `TreeParser` applies the theme to the skinparams it collects;
- class, description, state: their engines are being built; they call `Themes.apply(..., Theme.Family.CLASS /
  DESCRIPTION / STATE)` in their replay and read the theme's values from the same skinparam names. The data for those
  families is already in the property files (plain from spec section 3, the others from sections 4 to 6) and is
  unverified until a renderer consumes it.

## Scale

`spacelab` scales every length by 25/24 (spec section 4). The values in its file are the unscaled ones and the engines
draw as usual; `CommonCommands.withThemeScale(theme)` adds a `scale 25/24` when the document has no `scale` of its own
(a document scale replaces the theme's; not measured, a guess), and the furniture composer scales the drawing, writing
`width`/`height` with decimals and a truncated `viewBox` as the oracle does. Mindmap spacelab probes and the corpus file
match the official geometry exactly.

## Other shared changes

- `hyperlinkcolor` colours link text in mindmaps and WBS (`TextDrawing.withLinkColour`): spacelab links are `#FD7E14`.
- The sequence engine reads `themeactivationbackgroundcolor` and `...bordercolor` for the activation bar.
- Mindmap canvas margin follows the node margin a theme sets (plain: 5): left and top 2 x margin / margin, right and
  bottom margin + 10 / margin (THM-06/plain, `mindmap-topics`).

## Result

Corpus (stored official output, `UML_CORPUS_DIR`): mindmap and WBS T1 90 to 92 of 92 (both `!theme` files now pass),
T2 90 to 91 (spacelab geometry now exact); sequence (761) and activity (47) tiers unchanged. THM probes: mindmap passes
T0 to T2 under all five looks; sequence passes T1 under default, plain, toy and vibrant, T2 under default, toy and
vibrant.
