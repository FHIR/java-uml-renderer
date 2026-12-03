# 1317 Sprite limits and the fixes from the icons and sprites review

Date: 2026-12-03. Status: accepted. Follows decisions 1314 (OpenIconic) and 1315 (sprites). Input: two independent
reviews of commits `b408a80..a3bf56d` (one blocker, several important findings; reports kept in the private scratch
area). Plan 6.7 governs: untrusted input is bounded, and a limit that is exceeded is an error issue, never an
unbounded computation.

## Decisions

1. **The work a sprite can cause is bounded by the `Limits`, before anything is built.**
   - A sprite has a *weight*: one, plus its shapes and path segments (`Sprite.weight`).
   - The work limit is `max(1000, maxOutputChars / 128)` (262,144 with the defaults; about 128 output characters per
     drawn shape or segment). It bounds, separately, (a) the weights of all definitions of a diagram and (b) the weights of
     all *uses*: `SpriteSet.find` charges each successful lookup, so every `<$s>` and every `<<$s>>` costs the sprite's weight
     whatever the family. Once the uses exceed the limit `find` returns null, nothing more is expanded, and
     `UmlRenderer` replaces the diagram with one error issue (`The sprites used by the diagram draw more than N shapes and
     path segments in all`). This closes the blocker: the display list can no longer grow past what the output limit allows.
   - A definition over its bound is an error issue and the diagram has no image: more than 2000 shapes, more than 100,000
     path segments (also capped by what is left of the definitions' share), svg nesting deeper than
     `Limits.maxNestingDepth()`, a box side over 10,000 units, or definitions that together exceed the work limit. These used
     to truncate silently (shapes, segments) or clamp (size); decision 1315 item 4 listed the numbers, not the outcome.
   - A path is read only up to the bound (`SvgPath.parse(d, max)`), so a 2-million-segment path is refused without building
     it, and the segment check happens while parsing, not after.
   - `SequenceRenderer` now also refuses an image over `maxOutputChars` (class, description and graph already did).
2. **Reading sprite text is linear and checks the clock.** Findings measured quadratic cases (unclosed comments, a long
   unclosed multi-line svg, long blank runs, many unmatched closing tags).
   - The svg end is found line by line with an incremental scanner (`SvgEnd`): the first `</svg>` outside a comment; an
     unclosed comment runs to the end; no re-scan of the buffer.
   - `SpriteSvg` reads tags with one indexOf-based pass instead of a regex with a lazy comment alternative, attributes with
     one hand-written pass per tag (the old attribute regex was quadratic on a long run of name characters), and a
     stack bounded by the nesting limit (so `lastIndexOf` is bounded).
   - The definition line is split by hand (the old `(.*?)\s*$` backtracked over blank runs). Number patterns on input
     (`SvgPath`, `SpriteSvg`, the sprite and icon scale tokens, the stereotype scale option) are possessive, so a failed
     match never retries shorter digit runs.
   - `SpriteSet.collect` takes the `Limits` and a deadline (`start + layoutBudget`) and checks the clock every 256 lines
     and every 256 tags; exceeding it is the error `The layout time budget was exceeded`. A source with no `sprite` line
     is not scanned further. Data blocks (`@startjson`, `@startyaml`) are not scanned at all.
3. **A multi-line body is text.** A note, legend, header, footer, title, caption or `ref` that opens without text and has
   a later `end ...` line (found by one pass and a binary search) keeps all its lines for the family parser; a `sprite`
   line inside is literal. Unterminated openers and one-line forms (`note left of A : text`, `note "t" as N`,
   `title Text`) do not start a body.
4. **A caller's sprite scope is kept.** `SequenceRenderer.render` collects only when no scope is active
   (`SpriteSet.inScope`): the facade has collected already, so a diagram with a pixel and an SVG definition keeps the SVG
   sprite and the pixel warning is reported once.
5. **Smaller correctness items.** The root `viewBox` must be exactly four finite numbers (blanks or commas); a bad one is
   ignored and `width`/`height` size the sprite; a non-finite or oversized size is an error (was a silent maximum). A
   non-finite `stroke-width` is ignored. The `blue` recolour applies to the colour option written as the *name* `blue`
   only (kept as `Sprite.BLUE`); a literal `#0000ff` is `#00F` everywhere (spec 3.4). A sprite on a wrapped line counts its
   width like a word and starts a new line when it does not fit (spec 6). The leading below a sprite taller than the text no
   longer depends on the order of two such sprites on a line.
6. **The text suite enforces its feature floors** (T0 23, T1 18, T2 20) next to the snapshot comparison. The stdlib
   generators read the SVG and licence **blobs of the pinned commit** (`git ls-tree`/`cat-file`) instead of the working
   tree, so a change `git status` does not show cannot reach the output.
7. **`== text` is a heading in every family** (found by decision 1314's `OBJ-05`/note probes, commit `4ff5dd0`; not listed
   in 1314): a line `== text` without closing marks is a bold heading two sizes larger in notes, legends and every other
   creole text (`spec/creole-tables.md`). Recorded here so the cross-family effect is on the record.
8. **The baseline file is two-space JSON.** `a3bf56d` rewrote the whole `scorecard.json` because the file had been written
   with one-space indentation by an earlier tool; the harness (`Json.java`) and `tools/corpus/merge_scorecards.py` both write two
   spaces, so that is the stable form and later approvals do not churn it. The only data change in that commit was the five
   `bdat*` files (T1 1542 to 1547).

## Not done (needs oracle evidence, or the owners)

- Class head stereotype sprites (review finding 5): the sprite is drawn in the circled-letter slot only (not under
  `hide circle`), a wide sprite is not measured into the head, and `<<$s{scale=N}>>` is shown as text. Spec 5 measured one
  class-head sample; the header geometry for other sizes, `hide circle` and the scale option needs an oracle probe
  (spec 12).
- Icon (`<&name>`) wrapping: a long run of icons on a wrapped line is not broken (spec 6 covers sprites only).
- A linked OpenIconic icon is always `#00F`, while the text beside it follows `skinparam hyperlinkColor`; and the base-font
  rule for icon rows under a 6 px class member font (review nit 11). Both need a probe.
- The class names `SvgPath` and `SpriteSvg` (clean-room review remark) are the owners' decision; not renamed.
- Open: the `<text>` element of a sprite and the usecase/node stereotype geometry stay as recorded in 1315.
