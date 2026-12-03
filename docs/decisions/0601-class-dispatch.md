# 0601 Class diagram dispatch

Date: 2026-12-02. Work package: WP-3.7. Complements [decision 0600](0600-class-parser-and-model.md) and
decisions 0014 and 0017.

## Rule

`UmlRenderer.renderBlock` still asks the sequence renderer first. A tiny hook then offers the block to the class parser
in two places only (`classBlock`):

- the sequence parser said `NOT_SEQUENCE`: the class parser decides. `CLASS` gives the error "Class diagrams are not
  yet supported" at the `@start` line (drawing is not built); `ERROR` gives the class parser's own issue (the oracle's
  line); `NOT_CLASS` keeps the previous "not yet supported (only sequence diagrams)" message.
- the sequence parser said `ERROR` (it does not know `struct`, `exception`, `metaclass`, `protocol`, `stereotype`,
  `diamond`, `circle`, `entity En {`, ER arrows ...): the class parser is asked too, and its result wins only when it
  is `CLASS` with `ClassDiagram.classSyntax()` (a class declaration, a member by colon or an arrow with an extension,
  composition or aggregation end was seen) or `ERROR`. A plain `A -> B` that failed in the sequence renderer (an
  internal error, say) is not taken for a class diagram.

Other work packages add their own hooks (activity, JSON, mindmap) ahead of the sequence call; this one only touches the
two switch cases after it. When class drawing lands, `classBlock` becomes a call to the class renderer.

## Class parser's own detection

The first class-family statement decides ("class", "interface", ... or a relation or a member by colon). A diagram that
starts with a statement of another family (`component`, `usecase`, `actor`, `artifact`, `node X` without braces, `state`,
`start`, `[comp]`, `:actor:`, `(usecase)`, a quoted name followed by `->[label]`, ...) is `NOT_CLASS` at once. A
diagram whose first statements are neutral (`package P { }`, `skinparam`, `hide`, notes) is decided by what follows;
with no entity at all it is `NOT_CLASS` (CLS-19/v: a lone `package P` is a description diagram to the oracle). `object`
and `map` do not decide: with a class-family declaration the diagram is a class diagram, without one it is
`NOT_CLASS` (an object diagram). An error found before any class evidence (a declaration, a member by colon, an
extension, composition or aggregation arrow, `diamond`, `circle`) is `NOT_CLASS`, not an error, so another family's
syntax is never reported by this parser.

## Measured

`ClassCasesTest` follows the renderer's order (decision 0600 has the table): of the 414 probe blocks and 354 corpus
class blocks, all but one reach the class parser through one of the two routes above. The exception is
CLS-07/s (`entity En` alone): the sequence parser takes a lone `entity` for a sequence participant (decision 0014:
participant kinds other than `participant` do not decide, so a diagram of nothing else stays a sequence diagram), while
the oracle draws a class. That is a sequence-parser rule and is left to its owner; the fix would be "a diagram of
only `entity`, `database`... participants with no message is not a sequence diagram" in the sequence decision.

Probes the sequence parser alone does not hand on (it reports an error for them): CLS-07 f, h, i, j, k; CLS-10 a to e,
g to j; CLS-20 c, d; CLS-21 t; CLS-24 k; CLS-29 a, b, d, f to j; CLS-03 e. Corpus: 12 files (for example `hl7-be/referral`
`simple`, `hl7-eu/imaging-r4` `example-structured-base`). All are reached through the second route.
