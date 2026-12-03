# 1102: What the theme data covers and what it does not (WP-5.1)

Status: accepted. Evidence: stored official output (THM probes, corpus). Complements decision 1100.

## Measured while implementing (added to the data, see `docs/spec/themes.md` section 9)

- `plain` mindmap: node margin 5 (not 10), so the canvas edge is 5 and nodes are 5 apart vertically and 40 horizontally.
- `spacelab` mindmap: node padding 15 (not 10), before the 25/24 scale; links `#FD7E14`.
- `plain` sequence: participant heads are text + 10 wide and high (padding 5 each side, not 7) and the whole diagram sits
  10 px further from the left edge; the lifeline spacing does **not** shrink with the narrower heads.
- The activation bar takes its colours from the theme only (plain `#FFF`/`#000`, spacelab gradient `#6B6B6B`/`#304D6D`);
  `skinparam activation` does not recolour it (SEQ-36/j).
- Group frame text: the tab keyword reads `GroupHeaderFontColor`, the `[guard]` label reads `GroupFontColor` in the
  sequence engine (spacelab keyword `#3399F3`, guard `#333`).
- In activity diagrams `roundCorner` is the corner radius itself (engine convention): toy and vibrant 3.5, spacelab 4.

## Per-family status

| Family | plain | toy | vibrant | spacelab |
|-|-|-|-|-|
| mindmap | T0..T2 in probe and corpus | T0..T2 | T0..T2 | T0..T2 (probe), T1 and T2 (corpus) |
| sequence | T1; T2 open (message line heights in Verdana) | T0..T2 | T0..T2 | T1 open: gradient group frame stroke, title box |
| activity | T1 open for all themes: `note right` is not parsed yet (the default look fails the same way) | colours and radius as measured | as measured | colours as measured; start/stop outline and decision stroke width open |
| class, description, state | data only, no renderer yet | | | |

## Gaps

- The `'Verdana'` quoting of spacelab text (`font-family="'Verdana'"`) is not written; the unquoted name is. The oracle
  also writes unquoted-Verdana text word by word (separate runs for each word and for the spaces) while quoted runs
  stay whole; this is the only reason the `plain` mindmap corpus file misses T2 (geometry is exact). Not modelled.
- Spacelab: title frame (gradient box), gradient strokes (group frame), the decision stroke width and the start/stop
  outlines, state and class details beyond the colours in the data. The rule that derives a gradient's top stop is not
  modelled (pairs are copied).
- A document `scale` replaces a theme's scale; whether they multiply is not measured.
- `<style>` blocks are not read by the sequence engine, so `!theme plain` followed by a participant style
  (THM-07/plainthenstyle) is not reproduced for sequence diagrams (mindmap is).
- The root `background:` style is written in short hex (`#DDD`) where the oracle writes six digits (`#DDDDDD`); the
  comparator normalises it and the writer is shared with every family, so it was left alone.
- Class, state and description data is transcribed from the spec tables and untested.
