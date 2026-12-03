# 1314 OpenIconic: implementation

Date: 2026-12-03. Status: accepted (implementation of WP-5.3, spec in `docs/spec/openiconic.md`, decision 1311).
Evidence: `testdata/features/text/TXT-14-icon-*`, `testdata/features/object/OBJ-05-icons-in-text`, 27 ansforge corpus
files.

## Decisions

1. **An icon is a run of its own in the text model.** The Creole parser turns a well-formed `<&name>` or `<&name*N>`
   token into a run whose style carries the icon (name, multiplier); layout measures it as a box of `8s` with an advance
   of `8s + 2` (`s = fontSize / 12 * N`) and the drawing emits one `<path>` per icon with the data scaled and translated
   to the box. One code path serves every diagram family, so the families only need the token to survive their own line
   parsing (`OpenIconic.indexOfClose` keeps a `>` inside a token from ending a stereotype or label early).
2. **Line height follows the spec's vertical rules**: a line with text is as high as the larger of the text line and
   the icon box plus its gap, the extra goes above the baseline; a line of icons alone is as high as the icon box with the
   icon top at the line top. Class and object member rows keep the 10-point minimum row height
   (`LayoutOptions.minLineHeight`). A line of unknown names only draws the no-break space of an empty line, as the oracle
   does in class and object rows.
3. **Path conversion**: relative commands become absolute, `z` emits nothing (the closing line is explicit), `s` with no
   preceding cubic reuses its own second control point, numbers are rounded to 3 places by the SVG writer.
4. **Generator rule (decision 1311, item 2) is done in `tools/stdlib/`**: a negative translate component is ignored
   (`euro`); the bundled `icons.tsv`, the lock file and the generator tests were regenerated and `--check` passes.
5. **Attribution ships in the jar**: `THIRD-PARTY-NOTICES.md` is packaged as `META-INF/THIRD-PARTY-NOTICES.md` in the
   core module (decision 1300, item 5).
6. **Also fixed because the files needed it**: a note-only diagram is dispatched to the class parser; note text lines
   have leading blanks stripped (CMP-13 d/j move toward the stored output); the map colour spec `#back:X;header:Y`
   fills the body and the header band (2 ansforge files).

## Open

- An unknown icon name is dropped silently; decision 1311 item 3 asked for a reported issue, but the text layer has no
  issue channel yet. Output matches the oracle either way.
- Furniture around a diagram: the title/header/caption width with icons is about 10 wider than the stored output
  (`TXT-14-icon-furniture/a`, `b`, `c` differ by 5-10 px); class diagrams with a caption put the caption about 25 px lower
  than the oracle with or without icons (for example corpus `hepatitis-model-en`). Both are furniture offsets, not icon
  drawing, and are left for the furniture owner.
- Map `link` rows (`TXT-14-icon-object/c`, `d`) differ by 1 px.

## Result

Corpus T1 1515 -> 1542 (all 27 ansforge files with icons, all CLASS-type); T0, T2 and T3 unchanged; no file regressed.
Snapshot changes of other cases (ACT-16 m, MM-08 d, CMP-13 d/i/j) are icons now drawn or notes closer to the stored
output (CMP-13 d width 190 -> 186 against 185 stored).
