# 0030 Sequence colours, skinparam breadth, autonumber formats and actor styles

Date: 2026-12-02. Work package: WP-1.12 lane B. Evidence: stored official output only (no oracle runs).

## What was built

- Unnamed `skinparam { ... }` blocks are replayed; `defaultFontSize` sets the document font size for participants, notes, refs and group labels (read from the user and theme layers only, so the built-in default layer does not mask it).
- `roundCorner N` gives radius N/2 on frames, notes and refs; note fold radius is half of that; the group tab has a top-left arc.
- Gradients (`#a-b`, `#a|b`, `#a/b`, `#a\b`) are written as `linearGradient` defs with `url(#gN)` fills; colour alpha is written as `fill-opacity`; a non-default page colour adds a full-canvas rect.
- `groupBodyBackgroundColor` and per-branch `else #colour` fill the frame body; coloured branches are separate fill paths without stroke.
- Lifeline border colour and thickness are read from `sequence`-family names only (the flat name has no effect).
- Multi-level autonumber (`1.1.1`, `inc A`, `inc B`), colour in format strings, plain numbers when the format has no placeholder.
- `actorStyle awesome` and `hollow` glyphs, widths and heights.
- `data-qualified-name` keeps only `[A-Za-z0-9_ .-]`; other characters become ".".
- Ref tab width is round(tag width + 44.1), tag font bold at the document size; leading blanks in note and ref lines are trimmed.
- Boxes extend over self-message labels and to the lifeline end.

## Evidence limits and deferred items

- No sequence corpus file contains a `<style>` block, so STY-07 is not built for sequences. Two files use `!theme plain`; plain-theme colours need measurement first.
- Shadows (3 files) are not drawn.
- A note over two participants with multi-line heads is wider than text + 20 in the official output; the formula is unknown.
- About 100 `scale` files fail T1 on small natural-width differences, because the scale factor changes text and dash sizes.
- Colour alpha is applied to fills only.
- Ref tab baseline and height are linear fits in the font size.
- Not examined: reversed self message, response-below placement.

## Hand-offs to the furniture lane

- With a title the canvas width is floor(frame + 2), giving W + 1 against the official (epd-find-all-vaccination-docs).
- The footer sits about 25 px too low when an actor tail is the tallest element.
- `FurnitureComposer.look` ignores `defaultFontSize`.

## Result

Corpus sequence files (761): T0 761 (unchanged), T1 519 to 591, T2 286 to 326. Feature probes T2 floor 20 to 21.
