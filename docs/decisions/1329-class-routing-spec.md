# 1329 Class font routing, class-link anchors and theme gaps: what the implementation should model

Date: 2026-12-03. Status: proposed (WP-5.8-d spec step; no library code changed). Evidence: [spec/class.md](../spec/class.md)
sections 7.1, 11.1 and 11.2, [spec/themes.md](../spec/themes.md) sections 10 to 13, 137 oracle probe diagrams kept as
`testdata/features/class/CLS-16-class-arrow-group`, `CLS-23-class-link-anchors`, `CLS-28-class-font-routing`,
`CLS-28-class-font-order-matrix` and `testdata/features/themes/THM-08` to `THM-10`. Builds on [decision 1100](1100-theme-mechanism.md)
and [0700](0700-class-renderer.md).

## Findings that shape the decisions

- The triage grouped the class-name-font files and the per-compartment anchors as "needs a probe". Both are small, closed rules
  (class.md 11.1 and 7.1). The anchor files are not an anchor-per-compartment but an anchor split at each visibility glyph.
- A third cause nobody had named: the `class` group form of the arrow skinparams (`skinparam class { ArrowColor ... }`) is
  ignored by our class links. It is the "fill colour `#181818` unexpected" of two imaging-r4 files and the extra stroke of the
  `medcomdk` henvisningsmodel-henviser-visitator file.
- The theme files in the corpus are not a theme problem in the data: the description renderer never calls the theme layer, and
  `skinparam packageStyle rectangle` moves a package into the rectangle skinparam group, which is why the two `layers` files fail
  with or without `plain`.
- `!theme plain` data for the state initial/final row of the spec was transcribed wrongly (outline read as fill) and is
  corrected in themes.md section 3.

## Decisions (proposed)

1. **Font roles for a class box are three roles with four properties each, written in document order.** The skinparam store
   keeps, for font size, name, colour and style, which setting wrote last into each role (name, stereotype, members) instead of
   a fixed precedence list. `default*` writes all three, `classAttribute*` all three, `class*` the name, `classStereotype*` the
   stereotype, `<style> class` all three. A fixed precedence (specific over default) is wrong for the order cases in class.md 11.1
   but is right for all 13 corpus files; the implementation may take the cheaper rule "`classAttribute*` over `class*` for name and
   stereotype" first, and the order store when a diagram appears that needs it. The same order store would also give the sequence
   and component rule "a later `defaultFont*` replaces an earlier specific one" (one probe each, no corpus file relies on it).
2. **The anchor wrapper is a sequence of runs, not an element.** The SVG writer closes the entity `a` before a
   `data-visibility-modifier` group, writes that group's `a` around the glyph and reopens the entity `a` after it
   (class.md 7.1). Objects and maps with a body write no class-level `a`.
3. **The `class` group form of `Arrow*` skinparams is read by class links** (colour, thickness, font colour, size, name,
   style), competing with the plain `Arrow*` by position (class.md 11.2).
4. **Package style routing is a description-only rule.** In a description diagram `packageStyle` in {rectangle, frame, node,
   cloud, database, card} reads the shape's group for font, thickness, colours (colours fall back to `package*`); class
   diagrams keep `package*` (themes.md 13).
5. **No data change to the comparator.** The anchor rule makes the oracle's link list longer; the comparator is unchanged and
   T1 follows when the writer does.

## Consequences

Ranked implementation list in the session report that accompanies this record. The theme work (description renderer on
`DirectiveReplay`, state initial/final, sequence plain geometry) needs no new design: the data and the numbers are in themes.md.
