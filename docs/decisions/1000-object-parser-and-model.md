# 1000 Object diagram parser and model

Date: 2026-12-02. Work package: WP-3.9 (parser half). Evidence: `docs/spec/object.md`, the stored oracle output of
`testdata/features/object/*` and the corpus (`ObjectCasesTest`; the oracle is never run). Package
`org.hl7.fhir.uml.graph.object`. Complements [decision 0600](0600-class-parser-and-model.md) and
[decision 0601](0601-class-dispatch.md).

## What was built

A hand-written, line-oriented parser (`ObjectParser`) over the preprocessor's `SourceLine`s. It returns an
`ObjectParseResult`: `OBJECT` with an immutable `ObjectDiagram`, `NOT_OBJECT`, or `ERROR` with one `Issue` (D8: the first
problem ends the block; `SourceLine.report` gives file and line, so an included file reports line 0 plus the origin).
Nothing is thrown; an unexpected exception becomes an error issue. Nesting uses an explicit frame stack, no recursion.

Model (records): `ObjectNode` (id, display, kind `OBJECT`, `MAP`, `CLASS`, `DIAMOND` or `CIRCLE`, stereotypes, colour as
written, link, `ObjectField` rows, `MapRow` rows, package id, implicit and body flags), `ObjectField` (text row,
separator with its line character and title, blank row; the visibility marker removed from `text` as for class rows; `name`
and `value` split at the first `=`), `MapRow` (key, value, or target and arrow length for `key *-> target`),
`ObjectRelation` (a `clazz.Relation` plus the row named on each side after `::` and an `inBody` flag), and the diagram
(groups, notes, hide and show, `together` blocks, raw shared `Directive`s, direction, separator, pragmas).

Shared with the class package rather than copied: `Relation`, `Group`, `Note`, `HideShow`, `Stereotype`, `Link`, the
visibility enum, and the arrow grammar (`ArrowSyntax`, made `public`: the only edit in the class package). Shared with the
state and activity parsers: `SharedStatements` (title, skinparam, `<style>`, scale, direction ...), `NoteReader`,
`LineCursor`, `GraphFail`. `hide` and `show` are read here, not by `SharedStatements`, so that a target keeps its case
(as in decision 0600).

## Rules

- **An object diagram** declares at least one `object` or `map`. A class-family declaration (`class`, `interface`,
  `enum`, `abstract`, `entity`, `exception`, `metaclass`, `stereotype`, `struct`, `protocol`), a description element or a
  statement of another family makes it `NOT_OBJECT`: the diagram is the class parser's (decision 0600 already claims
  every diagram that has a class declaration and an object) or another family's. `diamond`, `circle` and `<>` do not
  count as class declarations (the same rule as decision 0601; corpus `FHIR-us-pq-cmc-fda/legend` mixes objects and a
  diamond): they become `DIAMOND` and `CIRCLE` nodes.
- **A name never declared** that a relation or a colon member (`o1 : x = 1`) mentions becomes a node of kind `CLASS` with
  `implicit` set, as the oracle draws it (OBJ-01/n). `o1 : x = 1` alone has no object, so it is `NOT_OBJECT` and the class
  parser claims it.
- **References** resolve as in decision 0600 (current package and parents, then a unique last segment). `m::key` splits
  at the first `::` into the node `m` and the row `key`; the row is kept as written and `ObjectNode.rowIndex` finds it
  (key of a map, field name of an object); an unknown row is accepted (`Professionnel::rle -u-> rôle` is in the corpus and
  drawn). A base that does not exist is created.
- **Map rows**: the first `=>` splits key and value (both trimmed, either may be empty, blank lines skipped). Without `=>`
  the row must be `key *-> target` with one or more dashes (`*->`, `*-->`); the target must already exist. It adds an
  anchored `MapRow` and an `ObjectRelation` (composition glyph at the map end, arrow at the target, `inBody`). Anything else
  in a map body (a separator `--`, a hint `*-right->`, a plain arrow `->`, an undeclared target) is an error:
  `A map row needs a key followed by '=>' and a value` or `Unknown map target: X`. **The oracle reports these at the line that closes
  the map**, not at the row (OBJ-02/p, OBJ-03/j, k, m); the parser records the first one and raises it at the closing `}`
  (at the row when the map is never closed).
- **Object bodies** keep every row as text (no field and method split); `..`, `--`, `==`, `__` and the titled forms are
  separators; a blank line is a blank row (as in class bodies); a `+ - # ~` marker followed by more text is removed into
  `visibility`.
- **Colours** on `object` and `map` declarations: an unknown name is "No such color"; `#pink;line:red` is also "No such
  color" (OBJ-01/e2) while `#back:LightGoldenRodYellow;header:Gold` (corpus `ansforge` mapping files) is accepted. The
  rule used: a `;` in the colour is an error unless the part before it contains `:` (a `back:` or `header:` form). Two
  samples only; revise when more evidence arrives.
- **Tolerated as by the oracle**: an unclosed `{` (the node or package stays open to the end), a stray `}`, a lone `{` on
  the line after a declaration, `url of p [[...]]` (sets the link of `p`; an unknown `p` is ignored), `allowmixing`
  (ignored), packages and containers with bodies, a package without a body.
- JSON objects: not evidenced in any object file or probe; not read. A `json` statement is a foreign statement.

## Dispatch

`UmlRenderer.classBlock` (decision 0601) keeps its two call sites (after `NOT_SEQUENCE`; after a sequence `ERROR` that the
class parser claims only with class syntax). Its `default` branch (class parser says `NOT_CLASS`) now calls a tiny
`objectBlock`: `ERROR` reports the object parser's issue, `OBJECT` reports "Object diagrams are not yet supported (the
diagram was read but cannot be drawn yet)" at the `@start` line, `NOT_OBJECT` hands on to the state and legacy-activity
parsers. The order for a block is therefore: activity, sequence, class, object, state, legacy activity. When drawing
lands `objectBlock` becomes a call to the object renderer.

## T0 agreement with the oracle

`ObjectCasesTest` replays the dispatch (a block the sequence or class parser claims never reaches the object parser; the
corpus tests skip when `testdata/corpus/src` is absent, `UML_CORPUS_DIR` as for the other corpus tests). An object diagram
parses when the oracle drew it and the class parser said `NOT_CLASS`; a block the oracle rejected must be an `ERROR` on the
same file line.

| Suite | Blocks | Object | Class parser first | Fail as the oracle failed (same line) | Disagreements |
|---|---|---|---|---|---|
| Object probes OBJ-01..05 | 92 | 83 | 4 (OBJ-01/n, s; OBJ-04/s; OBJ-05/h: class syntax) | 5 | 0 |
| Corpus, manifest type `object`, oracle output stored | 79 | 79 | 0 | 0 | 0 |
| Corpus, manifest type `object`, no oracle output | 11 blocks | 11 | 0 | 0 | 0 |

- 15 of the 94 manifest object files have no oracle image (`.pu` and `.wsd` extensions the runner skips, and four
  `microscopyObservation` files where the oracle found no diagram); the 11 blocks they hold still parse as object diagrams.
- **14 more corpus blocks are drawn by the oracle as object diagrams but typed `usecase` or `component` in the manifest**
  (they use `allowmixing`, objects inside `node` and `package`; `FHIR-us-pq-cmc-fda`, `fhir-us-ndh/UsecaseRel`). All 14
  parse as object diagrams and the oracle's `data-diagram-type` for each is `CLASS`, as for every object diagram (it never
  says `OBJECT`). Together with the 79 that is 93 object diagrams the oracle drew
  (the manifest has 94 object files; the 15 without an oracle image are listed above).
- Every block of the corpus the oracle drew as another kind (53 activity, 243 description, 15 state) and that reaches the
  object parser is `NOT_OBJECT`. The 4 blocks drawn `CLASS` that stay `NOT_OBJECT` are the description-syntax diagrams of
  decision 0600 (they belong to the description parser).
- State, legacy-activity, description, sequence and class results are unchanged (the existing `GraphCasesTest`,
  `ClassCasesTest` and `SequenceCasesTest` pass unchanged).

Disagreements: none open.

## Not built, gaps

- Layout and drawing (WP-3.9 second half): the renderer reports object diagrams as not yet supported.
- Rows are stored as written. Creole, `<&icon>`, `\n` and `[[links]]` inside names, fields, keys and values belong to the
  text stage (OBJ-05, TXT-14); `ObjectField.name` and `value` split at the first `=` even inside Creole markup.
- No `{static}`, `{abstract}` or `{field}` modifiers on object rows (no probe; the oracle draws them as text). A map row
  `key => value` whose value names a node (`subject => Patient`) is plain text, as drawn.
- `m::key` with a key that does not exist is accepted; the anchor is only a hint (spec section 3).
- Colon members on a map (`m : x => y`) are read as map rows.
- `together { }` blocks and groups without bodies other than `package` follow the class rules without object evidence.
