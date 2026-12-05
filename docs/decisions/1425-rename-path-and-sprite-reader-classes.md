# 1425 Rename the path segment and sprite reader classes

Date: 2026-12-05. Status: accepted (decision [1414](1414-owner-answers-after-m7.md) item 14).

The owners asked for names of our own in place of `SvgPath` and `SpriteSvg`. A clean-room review remark raised the
names in [1317](1317-sprite-limits-and-review-fixes.md), and [1348](1348-owner-answers-after-m5.md) item 8 accepted
them as a disclosure. Both classes are package-private in `org.hl7.fhir.uml.text`, so the rename does not touch the
public API.

| Old name | New name | What the class is in our design |
|-|-|-|
| `SvgPath` | `PathSegments` | The absolute segment list of one path: `parse(d)` and `parse(d, max)` turn path data into `M`/`L`/`C`/`A` segments (record `Seg`). The Open Iconic icons and the sprites share it. |
| `SpriteSvg` | `SpriteMarkupReader` | The reader of a sprite definition's SVG markup. It reads the drawn subset (`path`, `circle`, `ellipse`, `g`), finds the box and enforces the sprite bounds of decision 1317. |

The names say what each class holds or does here. `PathSegments` is named for its result, which is the value every
caller uses (`Sprite.Shape`, `OpenIconic`), rather than for the input format. `SpriteMarkupReader` follows the
`*Reader` names of the other hand-written input scanners in this code base (`SkinparamReader`, `JsonReader`,
`YamlReader`). Neither name puts a format name and a domain noun together the way the old names did.

What changed:

- The two files moved with `git mv`: `text/SvgPath.java` became `text/PathSegments.java`, and `text/SpriteSvg.java`
  became `text/SpriteMarkupReader.java`. Every use in main and test code now uses the new names (`Sprite`,
  `SpriteSet`, `SpriteLibrary`, `OpenIconic`, `SpriteTest`, `SpriteLimitsTest`). One test line was rewrapped to keep
  it under 120 characters. No main source file changed its line count, so no handover line anchor moved.
- [handover/disclosures.md](../handover/disclosures.md) §1.3 now gives the history (names added with
  [1315](1315-sprites-implementation.md), remark in 1317, accepted in 1348, renamed here) and the new names. §1, §6
  and §7 point to the new names. The heading and its anchor changed; the two links to it
  (§7 and [handover/README.md](../handover/README.md)) were updated.
- [handover/code-map.md](../handover/code-map.md) lists the new names among the `.text` main classes. No line anchor
  points into the renamed files, and the anchors into `SpriteSet.java` (L203, L240) and `OpenIconic.java` (L88) in the
  traceability pages still hit the same lines. The traceability pages do not name either class.
- `docs/spec/` and `docs/user/` did not name either class. Historical decision records (1317, 1348, 1405, 1407, 1409,
  1414) keep the old names as written.

Behaviour is unchanged. The rename touches only identifiers that do not appear in any output. The conformance feature
suites compare each rendered SVG with its `ours/` snapshot, and every committed `ours/` snapshot matched without `-Dconformance.approve`. (A case without a committed snapshot, such as `THM-04-state`, is rendered but not compared.)

## Other names in the same package

Decision 1414 item 14 asks only for the two renames and the disclosure update. This package added a check of the other class names in `org.hl7.fhir.uml.text` as an extra step. The check reviewed
the names in that package (`Align`, `BuiltInTextMeasurer`, `CreoleParser`, `FontMetricsData`, `FontSpec`, `Guillemets`,
`JdkTextMeasurer`, `LayoutOptions`, `MaterialIcons`, `MeasurementObserver`, `OpenIconic`, `RichText`, `Run`, `Sprite`,
`SpriteLibrary`, `SpriteSet`, `TextBlockLayout`, `TextLayout`, `TextMeasurer`, `TextStyle`, `WrapContext`) and the
nested types of the renamed classes (`Seg`, `Result`, `Mat`, `Attrs`). Under the clean-room rules this check can
compare names only with public vocabulary, never with the reference tool's source. It found no other renaming
candidate. `Creole`, `sprite`, `OpenIconic`, the material icons and guillemets are terms from the public syntax
documentation or the bundled icon sets, which users type in diagrams. The other names are generic or describe our
own split (the measurer seam of decisions 0012 and 1395, the text block layout of decision 0011). Nothing was renamed
beyond the two classes.

## Verification

Run on 2026-12-05 on macOS arm64 with JDK 21 and Maven 3.9.11 (wrapper), based on `a1c7529d`, with no corpus in the
checkout.

- `git grep -nE 'SvgPath|SpriteSvg'` finds the old names only in historical decision records, in this record, and in
  the history sections of `docs/handover/disclosures.md` and `docs/handover/README.md`.
- `./mvnw verify` passed all four reactor entries. Core reported 1,196 tests with 17 skipped, CLI reported 15 tests and
  conformance reported 149 tests with 12 skipped, all passing. `git status` showed no change under any
  `ours/` folder afterwards.
