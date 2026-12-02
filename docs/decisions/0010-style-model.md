# 0010 Style model: layers, names, default look as data

Date: 2026-12-02. Work package: WP-1.3 (`org.hl7.fhir.uml.style`). Status: implemented.

## Decisions

1. **One flat namespace of skinparam-style names.** Every style value, in every layer, is keyed by a
   lower-case skinparam name (`participantbackgroundcolor`, `defaultfontsize`, ...), optionally scoped
   to a stereotype (`classbackgroundcolor<<Resource>>`). The default look, a theme, the document's
   skinparams and an element's inline style are all `SkinparamStore` instances. A block
   (`skinparam class { BackgroundColor red }`) is stored as the flat name `classbackgroundcolor`, so
   both forms are identical after reading (decision follows STY-05 and the survey: both forms occur).
2. **Resolution order**, highest first: inline, skinparams, theme, default look
   (`StyleResolver`). Within one layer a stereotype-scoped value beats an unscoped one, and a
   family-prefixed name (`sequenceparticipantbackgroundcolor`) beats the generic one when the selector
   names a family. Stereotypes are tried in source order.
3. **Font fallbacks.** `<role>fontname|fontsize|fontstyle|fontcolor` falls back to the matching
   `default...` name. In the skinparam and theme layers the fallback is tried immediately after the
   specific name, so `defaultFontSize 20` overrides the default look's per-role sizes (13 for messages,
   14 for participants), while an explicit `ParticipantFontSize` still wins. This reproduces the
   evidence in `docs/spec/defaults.md` section 2 (DEF-13/c, d).
4. **Default look is data**: `style/default-look.properties`, transcribed from `docs/spec/defaults.md`
   (palette, role font sizes and styles, radii, stroke widths). Keys starting with `look.` are fixed
   geometry no skinparam changes. Values the spec calls provisional or does not give are not invented;
   they are absent and the consumer must say so.
5. **Unknown skinparams are recorded, stored and warned about, never fatal** (D8, STY-09). "Known"
   means: seen in the corpus survey (`known-skinparams.txt`, generated from
   `docs/survey/skinparams.csv`) or present in the default look. `sequenceMessageFontSize` is therefore
   unknown and ignored, as the oracle does (spec section 8). Being "known" does not mean "implemented":
   renderers decide what they act on.
6. **Colours.** `Color` parses names (the public W3C/SVG keyword list), `#RGB`, `#RRGGBB`,
   `#RRGGBBAA`, `transparent`, with the `#` optional. It writes the oracle's spelling: short hex when
   every pair doubles (`#F00`, `#0FF`), else six digits; alpha is returned separately; transparent is
   written `none` (assumption: matches the oracle's `fill="none"`; verify in the spec session).
   `Fill` adds two-colour gradients with the four separators (`/ | - \`). The separator-to-direction
   mapping is from the language documentation and is not yet checked against output (gradients are
   STY-02, M3).

## Not done / assumptions to verify

- Gradient direction mapping (above); `<style>` blocks (STY-07, WP-2.2); stereotype-scoped lookup is
  implemented but only unit-tested, no oracle case exists yet (STY-06, M3).
- Boolean parsing accepts `true/false/on/off/yes/no`; other values fall back to the caller's default.
- Style warnings are a small own type (`StyleWarning`), see decision 0012.
