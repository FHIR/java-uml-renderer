# 0600 Class diagram parser and model

Date: 2026-12-02. Work package: WP-3.7. Evidence: `docs/spec/class.md`, the stored oracle output of
`testdata/features/class/*` and the corpus (`ClassCasesTest`; the oracle is never run). Package
`org.hl7.fhir.uml.graph.clazz` (the model and the parser; the dispatch is in [decision 0601](0601-class-dispatch.md)).

## What was built

A hand-written, line-oriented parser (`ClassParser`, with `ArrowSyntax` for the arrow grammar) over the preprocessor's
`SourceLine`s. It returns a `ClassParseResult`: `CLASS` with an immutable `ClassDiagram`, `NOT_CLASS`, or `ERROR` with
one `Issue`. Nothing is thrown (an unexpected exception becomes an error issue); the first problem ends the block (D8)
and is reported through `SourceLine.report`, so a line in an included file gives line 0 plus "(at line N of name)".

Model, all immutable records: `Entity` (id, display, `EntityKind`, generic, `Stereotype`s with custom spots, colour as
written, `Link`, members, group, implicit and body flags), `Member` (field, method, separator with its line character and
title, blank row; visibility, static, abstract), `Relation` (operands in source order, `End` glyph per side, dotted,
length, direction hint, hidden, norank, `Style`, quoted end labels, qualifiers, label with its direction marker removed,
`generated` for `extends` and `implements`), `Association` (`(A, B) .. C`), `Group` (package, namespace and the other
containers, also those made by dotted names), `Note`, `HideShow` (hide, show and remove in order, split into scope,
feature and "empty"), `Directive`, and the diagram (`together` blocks, direction, separator).

- **Text stays raw.** Names, members, labels, notes, links and `\n` are not interpreted (Creole and links belong to the
  text and links stages). A member keeps its original line in `raw`; `text` is what the spec says is drawn: modifiers
  removed, and the visibility marker removed unless a single character is left (`+x` keeps `+`, CLS-05).
- **Shared statements are raw `Directive`s** (title, header, footer, caption, legend, skinparam single line or block,
  `<style>`, scale, mainframe, skin, sprite, `!theme`, `url of`), each with its lines, so the renderer can replay them
  into `SkinparamReader` and `CommonCommandParser` as the sequence renderer does (decisions 0012, 0013). `hide`, `show`
  and `remove` are **not** forwarded to the common parser: its list lower-cases the target, which would lose the class
  name, and class diagrams have scope, kind and stereotype targets the common model does not know.
- **Names.** Entities are qualified by their packages with `.` (`P.A`, `a.b.C`); the `data-qualified-name` of the oracle
  uses the same form. A reference resolves in this order: exact id in the current package and its parents, global
  exact, then a unique entity whose last segment matches (`A` finds `P.A`), else a new implicit class in the current
  package. `set separator` and `set namespaceSeparator` change or switch off the dotted split. A port `A::f` refers to `A`.
  An alias is the id; the quoted text is the display name.
- **Relations are matched first**, before the keyword statements, because entities may be called `Header`, `Title`,
  `Note`: `Header --> Patient: "1..1"` is in the corpus. A lower-case command word followed by a single-character arrow
  (`scale 0.5`, `title - x`) is the command. `A : text` (colon after a space) is a member of an entity, also for
  `Title : x`; `title: text` with the colon attached is the title.
- **Limits.** The element limit counts entities, members, relations and notes. Nesting uses an explicit frame stack,
  no recursion; the long-line test shows the regular expressions are linear on hostile lines.

## Arrow grammar

`left-end body right-end`, the ends optional. Which glyph may stand at which end is part of the grammar:

| Left end | Right end |
|---|---|
| `<\|` `<<` `<` `*` `o` `+` `#` `x` `^` `0` `()` `(` `}` `{` `}o` `}\|` `\|\|` `\|o` `o\|` | `\|>` `>>` `>` `*` `o` `+` `#` `x` `^` `0` `()` `(` `{` `}` `o{` `\|{` `\|\|` `\|o` `o\|` |

`^` is the extension triangle (CLS-09/05 draws `extension`). So `A |>-- B` is not an arrow and the line is a syntax error
(the oracle's CLS-09/38). The body is a run of `-` or `.`; inside it a direction word (`up down left right`, initials,
any case), `[...]` (style, `hidden`, `norank`, `thickness=N`, colours, `dashed dotted bold plain`) or a lollipop
`(0)`, `0)`, `(0`. `length` counts the dashes on both sides of a word or bracket (graph-layout.md section 3). A colour in
brackets must be a colour (`-[#red;#blue]->` is the oracle's error). A label after `:` that is empty is an error
(CLS-11/i); a trailing or leading `<`/`>` marker is removed (only the first, only when blank-separated, CLS-12).

## Errors reproduced (all 11 probe failures, same line)

| Source | Rule |
|---|---|
| `class A <<S>> #pink [[url{t}]]` | A link after a colour on a declaration. (A link before the colour, `[[url]] #pink`, is accepted: CLS-23/n.) |
| `class A as B` | `as` with two bare names; one of them must be a quoted long name. |
| `A:+f:int` | A visibility marker directly after a colon that is directly after the name. |
| `class B<T> extends A<T>` | A generic on a name after `extends` or `implements`. |
| `A \|>-- B` | See the arrow grammar. |
| `A --> B :` | Empty label. |
| `A -[#red;#blue]-> B` | Not a colour. |
| `note right of A::g` | The member `g` is a method. The corpus has `note left of CancerPatient::sexAtBirth` where the field exists, and `Evaluation::resultat` for a field `resultatEvaluation`, both accepted, so a port matches a **field** by prefix; no matching field gives "Not known: A::g". |
| `A ()- I`, `I -() A`, `A ()- I : x` | The entity at the other end of a `()` must already exist ("No class I"). `A -( I` is not a lollipop and is accepted. |

An unknown colour name in a declaration, a note or a bracket is "No such color", with the archimate names
(`#Business`, `#Application`, `#Technology`, ...) accepted: the oracle knows them without the include that defines them
(corpus: `diagram-arrows`, `bdat`, `actors_and_transactions`).

## Tolerated, as by the oracle (corpus evidence)

- A `{` that is never closed: the package or class stays open to the end of the block
  (`CareCommunicationNewMessage.puml`: the package is never closed and the oracle draws it).
- A stray `}` with nothing open (`SubstanceGeneral.plantuml`).
- A `{` alone on the next line after `class A` opens the body (`ClassSbdBasic.plantuml`).
- `rectangle {` with no name; `package A as B #LightPink {` (both names bare: only entities reject that);
  `#colour{` glued to the brace; `class X <<s>> ##[dashed]` and `#LightSalmon ##[bold]` line styles (kept in `colour`).
- `note top #PaleTurquoise [[url]]` with no `of`, no colon (`Header-map`, 31 files): colour and link on the note line, the
  text in a block.
- `(Group, CountableEntity) .. Characteristic : label` (a label on an association class).
- `url of p [[...]]` and `url of p is [[...]]`.

## Differences from the spec

- **`<> D`** is recognised: CLS-29/d draws a grey diamond for it (a `polygon` before the class), the same as
  `diamond D`. Spec section 8 says it is "not recognised". The parser reads it as `diamond`.
- Spec section 2 says a body "blank line is a blank row". Kept (a `Member.Kind.BLANK`); a blank first or last line of a
  body is kept too, the oracle's treatment of those was not probed.

## T0 agreement with the oracle

`ClassCasesTest` (the corpus part is skipped when `testdata/corpus/src` is absent; `UML_CORPUS_DIR` as for the other
corpus tests). A block the oracle rendered as a class diagram must parse; a block it rejected must be an `ERROR` on the
same file line; a block the oracle drew as another kind (its `data-diagram-type`) must be `NOT_CLASS`.

| Suite | Blocks | Parse as rendered | Another kind to the oracle | Fail as the oracle failed | Disagreements |
|---|---|---|---|---|---|
| Class probes (CLS-01..29) | 414 | 402 | 1 (CLS-19/v, a lone `package P`) | 11 (same line on all 11) | 0 |
| Corpus, manifest type `class` with stored output (367 files) | 354 | 354 | 0 | 0 | 0 |

The other 13 of the 367 corpus files are the ones the oracle itself could not draw (`Cannot open URL`, a network fetch
in its sandbox: the `hl7-be`, `pharm-mm`, `pharm-medo` and `fhir-sdhr` overviews); they cannot be compared and are
skipped. The corpus has no class file the oracle rejects on syntax, so failure agreement rests on the probes.

A second test runs every corpus block the oracle drew (any kind) past the sequence and class parsers, the way the
renderer does (decision 0601): nothing the oracle drew as sequence, activity, description, state or JSON and that reaches
the class parser comes out `CLASS`. Of the blocks the oracle drew as `CLASS`, 386 parse and 97 are `NOT_CLASS`: 94 are
object diagrams (object and map statements only, built in a later work package) and four are description-syntax
diagrams the oracle happens to draw with the class engine (`agent [ ]`, nested `component`, `card [ ]`, `rectangle`
with only containers). Those belong to the description parser.

Disagreements: none open.

## Not built, gaps

- **Object diagrams.** `object` and `map` are parsed as entities with member rows when mixed with classes (corpus
  `dicom_sr_..._inheritance`), but a diagram of objects only is `NOT_CLASS`. `map` bodies (`key => value`, the oracle's
  "Map definition should contains key => value" error) and `object` row anchors are not read.
- Qualified associations `A [k] -- B` are stored (`leftQualifier`, `rightQualifier`) but have no corpus use and no
  drawing evidence.
- `hide` and `show` are stored; which compartment is dropped and the `hide unlinked` no-effect rule are the renderer's.
- Note targets that name nothing are kept as written (the oracle's behaviour for them was not probed); `note ... of`
  a package id is resolved to the package.
- Hyphens inside a bare name (`my-class`) are accepted when a name character follows; `A-down->B` written without
  spaces reads `A-down` as the name.
- `...` in a body is a dotted separator, as the spec's CLS-04 row says; the oracle's treatment of three dots was not
  re-checked against the stored output here.
- `skinparam` and `<style>` content is not read by this package; only the lines are kept.
