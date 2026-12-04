# 1333 Class routing, anchors and themes: implementation

Status: accepted, 2026-12-03. Implements the findings of [1329](1329-class-routing-spec.md)
(spec/class.md 7.1, 11.1, 11.2; spec/themes.md 3 and 10 to 13).

## Decisions

1. **Positioned skinparams.** `SkinparamStore` records the write position of every key. `StyleResolver.font(prefixes, selector)`
   and `positionedAmong(names, selector)` pick the last written key among several groups; a stereotype-scoped key beats an
   unscoped one. This is the one mechanism behind font roles, arrow groups and `packageStyle` routing.
2. **Class font roles** (`ClassLook`): name = `class`, `classattribute`; stereotype = `classstereotype`, `classattribute`;
   members = `classattribute`. Objects and maps read the `object` group only. A `<style>` `class` rule writes all three roles.
3. **Arrow groups** for class links: `arrow`, `classarrow`, `componentarrow`, last written wins.
4. **Theme apply order.** `Theme.apply` writes the all-family keys first, then the family's own, so position competition
   is not decided by the alphabetical key order.
5. **Anchors.** `EntityBox` closes the class anchor around every visibility glyph group and gives each glyph an anchor of its
   own. Objects and maps with a braced body that has rows draw no class anchor (empty `{ }` bodies and `name : value` rows keep it).
6. **Spot glyph colour** is `defaultFontColor`.
7. **State** `[*]` initial and final take `themepseudobackgroundcolor` / `themepseudobordercolor` (`plain`: white, black).
8. **Description** goes through `DirectiveReplay` like the other families (`!theme`), `packageStyle` in
   rectangle, frame, node, cloud, database or card routes the package to that shape's skinparam group, and unquoted Verdana
   labels are written word by word (`TextDrawing.verdanaWords`, not for use cases).
9. **Sequence `plain`** geometry is data in `plain.properties` (`themeleftshift`, `themetopshift`, `themeextrawidth`,
   `themeextraheight`, `themeheadrightmargin`, `themelifelinegap`, `themeparticipantpadding`, divider and ref widths). The
   head padding applies to the head boxes only.
10. The handwritten banner uses NBSP for its blanks.

## Result

Corpus scorecard (1699 files): T0 1696 and T3 1696 unchanged, **T1 1633 to 1645**, **T2 1504 to 1506**. Baseline approved
forward only (no file lost a tier). The 137 probe cases of CLS-16/23/28 and THM-08..10 moved to 16 T1 and 8 T2 failures.

## Not done (D15: no movement after two attempts, or larger than the package)

- `layers` files (eab-ph-core, ph-core): `wrapWidth 150` label wrapping and left-to-right direction.
- logic-layers, use-cases-claude T2 (same-rank order), flowchart-debugging, mindmap-topics.
- `<style>` against `skinparam` competition by document position (style blocks still apply after skinparams).
- Generic `<T>` font (CLS-28/p); `<<Rectangle>>` package stereotype ordering and font (THM-08, THM-09/j); double-space wrap (THM-09/k).
- THM-10 plain: `#ddd` fill and `#181818` stroke of box defaults, `plain-actor-skin`; legend frame `none` under plain.
- CLS-23/g member-link anchor split; sequence divider x stays at 10 in the oracle.
