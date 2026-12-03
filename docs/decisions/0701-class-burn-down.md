# 0701 Class burn-down: rules found and causes left

Date: 2026-12-02. Work package: WP-3.8. Follows [decision 0700](0700-class-renderer.md). Each rule below was read from
stored official SVGs (probes and corpus) and fixed in our code. The oracle was not run.

## Drawing rules

- **Tree items `|_`.** The indentation gives the depth `d`. The text sits at `x + 18 + 8d`. The vertical line is at
  `x + 8 + 8d` and the horizontal line runs 8 to the right. A 2×2 rect in the entity fill sits at `x + 15 + 8d`.
  A run of tree items at the top of a compartment starts 10 below the divider and ends 2 above the next one. A body
  that holds tree items is split only at separators.
- **Separators** are drawn in the border colour.
- **Header fill** uses four rects: the header in its fill, stroked in the same colour; a strip of corner-radius
  height that squares the lower corners; then the outline again with no fill.
- **Mandatory dot.** A member starting with `*` (but not `**`) gets a dot, in any kind except enum. The dot is
  centred at the row centre + 1.5.
- **Guillemets.** `<<x>>` in names and members shows as `«x»`. A spaced `« x »` in a link label is dropped.
- **Handwritten.** `skinparam handwritten` adds a deprecation banner:
  - a rect at (3, 3), width = natural width − 15.669, height 16.641, fill `#FFC`, stroke `#FD8` at width 3;
  - a monospace 10 text at (10, 13.641);
  - the body moved down by 21.641.
- **Legend.** A legend with border thickness 0 draws no frame.

## Labels

- Labels are listed head first, then tail. An inverted (up or left) link lists the tail first.
- A quoted link label loses its quotes.
- A label containing `\n` keeps `>` and `<` as text; they are not direction arrows.
- A blank line in a multi-line label becomes a no-break space with no `textLength`.

## Notes

- A floating note linked once points at its partner. Linked twice or more, it gets ordinary link groups.
- A note on a member is placed by the layout beside its class. It is unnumbered and drawn loose at the member row.
  Before this it had no layout node and was silently dropped. Adding the node raised the corpus from T1 323 / T2 290
  to T1 327 / T2 292.

## Parser corrections (shared with decision 0600)

- `...` is a member line; `..` and `....` are separators.
- A doubled visibility marker (`--x`) is text.
- A quoted name without an alias is split at the package separator.
- A link may end at a package, including a nested one found by its last segment when that is unique.
- `[[url{tooltip} label]]` allows spaces in the tooltip.
- A direction word inside an arrow must be followed by `-`, `.`, `[` or a head. So `-[hidden]-replyPT` is a hidden
  link to `replyPT`, not a `-r` direction.

## Causes left open

Corpus T1, 44 files:

- **Legend tables.** Creole table cell spacing in idea4rc and medizininformatik legends, about 12 files. This is
  shared Creole code. A fix broke `FeatureCaseExpectationsTest` and `CreoleRound3Test` and was reverted. It belongs
  to the text owner.
- **Leading spaces.** Link labels with leading or doubled spaces (std2dle `"synchronize  1..*"`).
- **Style blocks.** fhir-gender-harmony `<style>` details.
- **Icon colours.** Person and student icon colours in the ERD and class probes.
- **Member spacing.** CancerModel member text spacing.
- **Text sizes.** imaging-r4 link targets and size-9 texts.
- **Composite names.** medcomdk henvisning.
- **Others.** A handful of single-file cases.

Corpus graph T2, 79 files. These are real layout differences, not tolerance artefacts:

- **I3, same rank lost.** The largest group, mostly on one-dash links inside clusters.
- **I8, I9, I10.** Label and edge overlaps.
- **Direction.** HL7-cz `Attach` maps, which the oracle lays out left to right while ours stays top to bottom.
- **Area and containment.** A few files.
