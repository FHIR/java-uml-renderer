# 1315 Sprites: implementation

Date: 2026-12-03. Status: accepted (implementation of WP-5.3, spec in `docs/spec/sprites.md`, decisions 0130, 1300, 1314).
Evidence: `testdata/features/text/TXT-15-*`, `testdata/features/description/CMP-15-sprites`, `CMP-16-archimate`,
corpus `HL7Austria/ELGA-e-Medikation-R4/plantuml/patient_journey_overview`, `hl7-eu/xshare-ips-plus` `bdat*`.

## Decisions

1. **Definitions are collected before any family parser runs.** `SpriteSet.collect` scans the preprocessed lines for
   `sprite $name <svg …>` (one or several lines) and `sprite $name jar:archimate/<name>`, builds the set, and returns the
   lines with the handled definitions removed. `UmlRenderer.renderBlock` installs the set in a thread-local scope
   (`SpriteSet.within`) for the rest of the render; `SequenceRenderer.render` does the same when called directly (the
   conformance harness does) and keeps a caller's scope when the block defines none. Pixel definitions stay in the lines so
   the family parsers' own checks run; they produce a warning issue and are not drawn.
2. **A sprite is an `Icon` of the text model.** `TextStyle.Icon` gained a `Sprite` and a colour option; the Creole parser
   recognises `<$name>`, `{scale=,color=}` and `,scale=,color=` and turns a well-formed token into a run of its own
   (anything else stays literal text; an undefined name is dropped and its blank kept). `TextBlockLayout` measures it as
   `ceil(W) * s` wide (`s = font/13 * scale`), puts its bottom on the line's bottom and makes the line
   `max(text, H*s)` tall; `TextDrawing.drawSprite` emits the shapes. One path for every family, as decision 1314.
3. **The sequence-only `Sprites` class (decision 0130) is removed.** The marker-character trick is gone; sequence labels
   and notes go through the shared layer. The sequence corpus file that uses sprites (`patient_journey_overview`) still
   matches the oracle within 0.013 px after two rules found on it: the sprite sits a **font descent without leading** above the
   line bottom and the line's text is bottom-aligned by the same descent (`TextMeasurer.descent`, new); when the sprite
   makes a line taller than its text the leading moves the following lines, not the block's end; a message number is centred on
   such a taller line (`SeqText.spriteRise`).
4. **Shapes**: path, circle and ellipse only (spec 3). Paint rules, transforms (translate, scale, rotate, matrix, skew),
   `Q`/`T` as cubics, colour option rules (unknown gives `#FFF`, `transparent` gives `none`, alpha dropped,
   `blue` is `#0000FE` only when it replaces an explicit shape colour). Bounds: 2000 shapes, 100000 segments, size 10000 (input is untrusted).
5. **Archimate sprites are bundled** by `tools/stdlib/gen_archimate_sprites.py` (pin `12f7a140…`, v3.2.3; `--check`;
   lock `lock/archimate-sprites.lock.json`; resource `text/sprites/archimate.tsv`: 61 sprites, 8 alias lines). Only the
   viewBox, transforms and path data are kept. An unknown `jar:archimate/<name>` is an error issue
   (`Bundled sprite not found: archimate/<name>`), a bad name or unclosed `<svg` is `Syntax Error?`. The `!include <archimate/…>`
   macros stay WP-5.6.
6. **Stereotype sprites** (description family; class head): natural size, a row above the name, centred, always black; only
   `{scale=N}` is honoured; the last sprite stereotype wins and plain ones are suppressed next to it; the shape is not widened
   by 2; `hide stereotype` does not hide it. `DescriptionScene.stereotypeLayout` replaces two duplicated stereotype blocks.
7. **`TXT-15-bdat-stereotype-colour`** was not a stereotype problem: `#Business` is a colour name (`#FFFFCC`) that was unknown,
   so the fill was lost. `NamedColors` now has `business` (the `application` and `technology` ones existed). Five
   `bdat*` files move to T1 and the CMP-16 snapshots now carry `#FFC`.

## Open

- A sprite's `<text>` element is drawn by the oracle (spec 3.1 was wrong); not built.
- `mindmap` inside `@startuml` is an activity-type quirk of the oracle (TXT-15 f-mindmap); ours reports an error.
- Usecase and node stereotype sprite geometry (g-component-usecase U, N) differs; class head sprite x is about 0.6 and name x
  about 5.4 off against the one stored sample.
- Activity `note right:` after a partition block is not drawn (pre-existing); note-corner stroke 1 against 0.5 (pre-existing).
- A literal token with `>` is written `&gt;` by us, raw by the oracle.
- Pixel sprites: warning only.

## Result

Corpus (union of all suites, 1629 files): T0 1624 -> 1624, T1 1542 -> 1547 (the five `bdat*` files, DESCRIPTION 210 -> 215),
T2 1376 -> 1376, T3 1624 -> 1624. No file regressed in any family or tier. The baseline moves forward by those five T1 files only.
`TextSuiteTest` now also covers `TXT-15-*` (floors 102/96/97 blocks, 23/18/20 features).
