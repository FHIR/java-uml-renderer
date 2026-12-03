# 0900 State diagram parser and model

Date: 2026-12-02. Work package: WP-4.6 (parser and model). Evidence: `docs/spec/state.md`, the stored oracle output of
`testdata/features/state/*` and the corpus (`GraphCasesTest`; the oracle is never run). Package
`org.hl7.fhir.uml.graph.state`; shared helpers in `org.hl7.fhir.uml.graph` ([decision 0902](0902-state-and-legacy-dispatch.md)).

## What was built

A hand-written, line-oriented parser (`StateParser`) over the preprocessor's `SourceLine`s. It returns a
`StateParseResult`: `STATE` with an immutable `StateDiagram`, `NOT_STATE`, or `ERROR` with one `Issue`. Nothing is thrown
(an unexpected exception becomes an error issue); the first problem ends the block (D8) and is reported through
`SourceLine.report`, so a line in an included file gives line 0 plus "(at line N of name)".

Model, all immutable records: `State` (qualified id, text, `StateKind` = state, start, end, choice, fork, join, history,
deep history, entry point, exit point, SDL; stereotypes, colour as written, url, description lines, parent composite,
`composite`, concurrent `region` and, on a composite, its `dividers` string of `-` and `|`, `implicit`), `Transition`
(ids in flow order, the `ArrowSpec`, raw label, colour after the target, enclosing composite), `StateNote` (a `GraphNote`
with the resolved state, or the link index for `note on link`), and the diagram (shared `Directive`s, `HideShow`s,
`leftToRight`, pragmas).

- **Text stays raw** (names, descriptions, labels, notes: Creole, `\n` and `[[url]]` belong to the text and link stages).
- **Ids.** A state inside a composite is `C.child`; a quoted text or an alias is an id as written (never split at dots);
  a bare dotted name `A.b.c` makes the implicit composites `A` and `A.b` and the leaf. Each `[*]` makes its own start
  or end state (`[*]start1`, `[*]end2`, suffixed `@composite` inside one); `[H]` / `[H*]` and `C[H]` / `C[H*]` make one
  history state per composite (`C.[H]`).
- **Reference resolution.** Innermost composite outwards, then the global id, then a state whose id ends in `.name`
  (this is how `X --> A` reaches a child declared in a composite, STA-04/f), else a new implicit state in the current
  composite. A declaration reuses only a state of the current scope.
- **Concurrent regions.** `--` or `||` (two or more) on a line of its own inside a composite adds a divider; states made
  afterwards carry the new region index. The oracle's `CONC1` naming is a drawing matter and is not in the model.
- **Shared statements** (title, header, footer, caption, legend, skinparam, `<style>`, scale, mainframe, skin, sprite,
  `!theme`, `hide`, `show`, `left to right direction`) are kept raw as `Directive`s / `HideShow`s by `SharedStatements`
  for the renderer to replay into `SkinparamReader` and `CommonCommandParser`, as the class parser does (decision 0600).

## Kind inference

A block is a state diagram when a statement starts with `state` followed by a space or a quote, or a `[*]` token, or a
`[H]` / `[H*]` token in an arrow line appears anywhere outside note and legend bodies (spec section 1). Otherwise the
result is `NOT_STATE` and the next family is tried; once a block is a state diagram every problem is an error. The
class parser already answers `NOT_CLASS` for `state`, `[*]` and `[` starts, so exactly one of them claims a block
(measured in `GraphCasesTest`: the 15 corpus blocks the oracle drew as `STATE` are claimed by the state parser and by
nothing earlier, and no block of another kind is claimed by it).

## Errors reproduced (all 6 probe failures, same line)

| Source | Rule |
|---|---|
| `state ""` | An empty quoted name. |
| `state A [` | A line that ends in a bracket body; the oracle falls back to a sequence diagram and fails on that line. |
| `A --> [*] #red` | A colour on a `[*]` end. |
| `state p <<inputPin>>` (also `outputPin`, `expansionInput`, `expansionOutput`) | The pin stereotypes. |
| `[*] --> P.q.r` | See next section. |
| `P.q --> X.y` after `state P.q { }` | The same rule; the oracle's message is "The state X.y cannot be used here." |

### The dotted-name rule is inferred

The spec records that a dotted name used in a transition before any declaration is a syntax error (STA-04/s, t) and the
corpus has `[*] --> ServiceRequest.status.draft` accepted (`servicerequeststatus.plantuml`). The two cannot be told apart
by the statement. What differs is the rest of the diagram: the corpus file also has `state ServiceRequest.status.active {`
and description lines `ServiceRequest.status.draft : ...`. The parser therefore applies this rule, which agrees with
all 3 cases: **an undeclared dotted name in a transition is an error unless its first segment is introduced somewhere in
the diagram by a `state` declaration or a description line** (`P.q.x : text`); transitions alone introduce nothing. This
is a hypothesis fitted to three data points; a spec session should probe it (for example `[*] --> P.q.r` plus a later
`state P.x`).

## Accepted without evidence (a probe would settle each)

- A colour after a transition's target that is not `[*]` (`A --> B #red`); an empty label (`A --> B :`).
- `state X as Y` with two bare names (the first is the text, the second the id).
- Arrows with a head at both ends or none (`A -- B`, `A <--> B`) are not accepted: nothing in the evidence uses them.
- A note whose target names no state is kept with an empty `targetId`; a closing brace with nothing open is ignored and an
  unclosed composite stays open to the end, as the class parser does.
- `hide` and `show` words are stored, not interpreted; only `hide empty description` has a helper.

## T0 agreement with the oracle

`GraphCasesTest` (the corpus part is skipped when the corpus is absent; `UML_CORPUS_DIR` as for the other corpus tests).

| Suite | Blocks | Parse as rendered | Fail as the oracle failed (same line) | Disagreements |
|---|---|---|---|---|
| State probes (STA-01..08) | 104 | 98 | 6 | 0 |
| Corpus blocks the oracle drew as `STATE` | 15 | 15 | - | 0 |

The manifest lists 19 `state` files; four have no oracle output of their own (duplicates of drawn files or fetch
failures) and cannot be compared. Disagreements: none open.

## Not built, gaps

- Layout and drawing (WP-4.8 onwards); the renderer reports state diagrams as "not yet supported".
- Skinparam names, colours and stereotype overrides are not validated (an unknown colour is not an error here, unlike the
  class parser's "No such color"; the oracle's behaviour for states was not probed).
- A `{` alone on the line after a declaration opens the body; `state A [` bodies are an error as the spec says;
  `<<sdlreceive>>` kin map to `SDL` with the word kept in `stereotypes`.
- Sprites, `[[url]]` inside descriptions and `scale` factors are kept raw.
