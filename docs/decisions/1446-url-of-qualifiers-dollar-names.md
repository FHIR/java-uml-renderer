# 1446 `url of` on classes, qualifiers and names that start with `$`

Date: 2026-12-09. From items 2, 5 and 7 of "Documentation discrepancies found" in
[plantuml-feature-inventory.md](../plantuml-feature-inventory.md), all found by probes of the command-line runner at
`76010e99`. Implementation session: no oracle run; evidence is the stored official output, specs and decisions.

## `url of X is [[...]]` (TXT-05)

**Evidence.** The stored official output of `testdata/features/text/TXT-05-url-of` (`class Patient` then
`url of Patient is [[http://example.org/patient.html{Patient}]]`, PlantUML 1.2026.10) wraps everything inside the
class's `<g class="entity">` in one `<a>` with `href`, `xlink:href`, the `xlink:type`/`actuate`/`show` attributes and
`title`/`xlink:title` from the tooltip: the same anchor the class renderer writes for `class X [[url]]` (TXT-04).

**Before.** The class parser recognised the line, kept it only as a directive for the replay of shared statements
(which ignores it), and the class got no link. The object parser (`ObjectParser`) and the description scene already
set the element's link.

**Decision.** `ClassParser` also records each `url of` (and `url for`, with or without `is`) line's target and link,
and when the block ends sets the link of the entity with that id, or else the first entity whose id ends with
`.` + the name (so a class inside a package is found). The line may come before or after the declaration, as in the
description scene; a name that is no entity is ignored, as in the object parser, and creates nothing. The class is then
drawn exactly as with the inline link: a test compares the two SVGs byte for byte.

**Review round 2.** The first version resolved the name from the root, so with classes `P.A` and `Q.A`, `url of A`
written inside package `Q` linked `P.A`, while `B --> A` in the same package means `Q.A`. Each line now keeps the
package it was written in, and the name is resolved at the end of the block from that package with the lookup a
relation uses (`ClassParser.findFrom`: that package and its parents, then the first id ending in `.` + the name). The
object parser had its own form: only `url of`, applied at once, so a line before `object A` was dropped and `url for`
was not read. It now records the line the same way (`url of` or `url for`, with or without `is`, the enclosing
package) and applies it when the block ends with `ObjectParser.findFrom`. The description scene is unchanged: it
matches the name against each element's full id and its last part, without packages, so a short name links every
element of that name (documented in [text-and-creole.md](../user/text-and-creole.md)).

**Sequence diagrams.** No stored output, spec or decision records `url of` in a sequence diagram, and no feature or
publisher case uses it. The line stays `Syntax Error?`; the user documentation now says so and points to
`participant P [[url]]` (TXT-04). Open question for a spec session: does PlantUML accept `url of P is [[...]]` after
`participant P`, and if so, does it link the participant head, the lifeline, or both?

## Qualified associations (CLS-24)

**Evidence.** `testdata/features/class/CLS-24-lollipop-association-class` blocks `g-qualified` (`A [key] -- B`) and
`h-qualified-both` (`A [k1] -- [k2] B`) have stored official output (1.2026.10): two classes and one `association`
link path, and no qualifier box or text. The two images are identical apart from `data-source-line`. Our committed
`ours/` snapshots of both blocks match that (no qualifier drawn).

**Decision.** No code change: the renderer already matches the stored output. The user page said the qualifier box
"was not measured" and the inventory listed the dropped qualifier as a gap; both now say the qualifier is read and not
drawn, as in PlantUML's stored output for those two undirected lines. [spec/class.md](../spec/class.md) §14 records
the observation. Open: other placements (a qualifier on a directed or styled link such as `A [key] --> B`, in a
package) were not probed; the renderer drops the qualifier there too.

## Names that start with `$`

**Cause.** The preprocessor leaves a `$name` that no `!$name = ...` set as written (as PlantUML does for
`Foo $undefined`, spec description.md §16.1). The description parser's bare-element rule
(`DescriptionParser.tryBareElement`, from spec description.md §16.1 and decision 1364) reads a keyword-less name
followed by `$tag` words as an actor. So `participant $p` and `class $p` are read as an actor named `participant`
or `class` with the tag `$p`. The class parser takes the block instead when it holds other class syntax (another
class declaration, before or after, or a body `class $p {`), and then `class $p` is a class named `$p`. The sequence
parser does not accept `$` in a bare participant name: with other sequence lines `participant $p`,
`participant $p as P` and `A -> $p` are `Syntax Error?`. A quoted name (`participant "$p" as P`,
`class "$p" as P`) works everywhere.

**Evidence of PlantUML's behaviour.** Spec description.md §16.1 records `Foo $undefined` as an actor `Foo` with a
tag. Nothing records `participant $p`, `class $p` or `A -> $p`: whether PlantUML's sequence or class reader claims
these lines before its description reader does is not known.

**Decision.** No code change. The user pages ([syntax-sequence.md](../user/syntax-sequence.md),
[syntax-class-object.md](../user/syntax-class-object.md), [preprocessor.md](../user/preprocessor.md)) describe what
happens and the workaround (quote the name). Open question for a spec session: run `participant $p`,
`participant $p as P`, `A -> $p`, `class $p` alone, `class $p` with `class B`, and `class $p` with `$p --> B`, and
record the diagram type and names PlantUML draws.

## Tests

- `ClassParserTest.urlOfSetsTheEntityLink`: before and after the declaration, without `is`, upper case, inside a
  package, and an unknown name.
- `ClassRendererTest.urlOfLinksTheWholeClassLikeTheInlineLink`: the anchor wraps the entity's shapes as in the TXT-05
  official output, the SVG equals the one for `class Patient [[...]]`, and the link also appears before the
  declaration, in a package, with `url for`, and on an object.
- `ClassParserTest.urlOfIsScopedLikeARelation` and `ObjectParserTest.urlOfFormsOrderAndScope` (round 2): the same short
  name in two packages, the line inside each package and outside both, before and after the declaration, a qualified
  name, `url for`, and an unknown name.

## Corpus

`url of` on a class or object now draws an `<a>` around the element (features.md: about 15 files use `url of`
overall). Nothing else changes in drawing.
