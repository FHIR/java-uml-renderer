# 0014 Sequence parser and model

Date: 2026-12-02. Work package: WP-1.8. Evidence: `docs/spec/sequence.md`, the stored oracle output of
`testdata/features/sequence/*`, `testdata/publisher/*` and the corpus (`SequenceCasesTest`; the oracle is never
run). Package `org.hl7.fhir.uml.sequence`.

## What was built

A hand-written, line-oriented parser (`SequenceParser`, with `MessageSyntax` for the arrow grammar) that reads the
preprocessor's `SourceLine`s and returns a `ParseResult`: `SEQUENCE` with an immutable `SequenceDiagram`,
`NOT_SEQUENCE`, or `ERROR` with one `Issue`. Nothing is thrown; an unexpected exception becomes an error issue. The
first problem ends the block (D8), reported against the diagram file at the offending line through
`SourceLine.report`, so a line in an included file gives line 0 plus "(at line N of name)".

Model, all immutable records: `Participant` (id, raw display, kind, stereotype, colour, link, `order`, multi-line
body, box, implicit/created flags), `Box`, and the sealed `Item` tree (`Message`, `AnchorArrow`, `Lifecycle`,
`Return`, `Note`, `Group` with `Branch`es, `Ref`, `Divider`, `Delay`, `Spacing`, `AutoNumber`, `AutoActivate`,
`NewPage`). Groups own their items, so the item list is a tree; an unclosed group is closed at the end (it renders in
the oracle). Participants come out in page order (first appearance, stably sorted by `order`).

Messages are stored by meaning, not spelling: `from`/`to` are already the sender and receiver (`B <- A` has
`from=A`, `reversed=true`), heads are `Head` values by what they look like (`\` at the right end and `/` at the left
end are both `HALF_UPPER`), a marker (`x`, `o`) is separate, and `[`/`]`/stub ends are `End` values. Activation
shortcuts are resolved to a participant at parse time (`++`, `**`, `!!` the receiver, `--` the sender).

Text is raw: labels, titles, notes, participant names, links and `\n` are left for the text package. Colours are kept
as written (with `#`) after validation with `style.Color`; an unknown name is the oracle's `No such color`.

## Decisions

- **Common commands.** `org.hl7.fhir.uml.model` (WP-1.6) is not on `dev`, so title, header, footer, caption,
  legend, skinparam (single line and `{ }` block), hide, show, scale, mainframe, skin, `<style>`, `sprite`,
  `!theme` and `left to right direction` go to `SequenceDiagram.directives()` as raw `Directive`s. `hide footbox`,
  `show footbox` and `hide unlinked` also set the `footbox` and `hideUnlinked` flags. Re-pointing the hook list at
  the model types is mechanical.
- **Diagram kind (spec 1.2).** The parser decides from the statements: the first deciding statement settles it.
  `participant`, a valid message, `activate`, notes, groups and the other sequence-only statements decide
  "sequence". The other participant kinds do not (a diagram of `database` and `agent` is a description diagram);
  nor does a delay (a diagram of delays only is a description diagram). Before it is decided, a statement of another
  family (class, state, component keywords), an arrow line whose names are not plain (`my-a -> my-b`,
  `Svc:One -> Svc:Two`), `-[dashed]>`, `-[dotted]>`, `-[plain]>`, `-[thickness=N]>`, or `database X [ ... ]` or
  `entity X {` give `NOT_SEQUENCE`; an arrow line that is spelled like an arrow after a plain name is a sequence
  error. This is the part most likely to need work when the type detector (plan 6.2 step 3) is written: it should own
  the decision and call this parser only for sequence blocks.
- **`hide unlinked` with no message or note** is an error at the first statement after it (the oracle reads a class
  diagram and stops there).
- **Name characters** of unquoted names: letters, digits, `_`, `.` and `@`. The `@` is not in the spec; a corpus
  generator uses `Dr.Who@x` as an alias and the oracle accepts it (publisher case `key-escaping`).
- **Beyond the spec, seen in corpus files the oracle renders:** `end opt`, `end loop for text`, `endbox` close groups
  and boxes; `ref over A, B` closes with plain `end` as well as `end ref`; `title: text` and `note left: text` with the
  colon attached; `note left <<stereotype>> #colour`; any colour word on a note (an unknown one is not an error
  there); `x-x` and `-x` markers without a head; `<[#black]-` (style bracket after the left head); `?->` with no space;
  `participant "n" as A [[url]]` (kept as `Participant.link`); multi-line `sprite ... <svg>`; bare `deactivate`
  (participant null: the last one).
- **Errors reproduced:** `Syntax Error?`, `No such color`, `Cannot create group`, `Missing starting box`,
  missing caller before the first message, the required message after `create`, and the empty participant body
  (reported on the closing `]` line). See [decision 1424](1424-diagnostic-wording.md) for current wording.
  The create error is reported at the statement after `create`, as the oracle does.
- **Limits.** Participants plus items are bounded by `Limits.maxElements()` (error beyond it). Nesting uses an
  explicit stack, not recursion.
- **Not built (no corpus use or unmeasured):** `\n` handling and `maxMessageSize` wrapping (text/layout),
  `autonumber` format semantics (layout), full teoz (`&`, `{anchor}` and `{a} <-> {b}` are parsed; they are layout
  rules), arrow colour gradients, `participant` kinds beyond the eight in spec 2.1.

## T0 agreement with the oracle

`SequenceCasesTest` (skipped for the corpus when `testdata/corpus/src` is absent; `UML_CORPUS_DIR` as in
`CorpusPreprocTest`). A block the oracle rendered must parse as a sequence diagram or, where the oracle drew another
kind, be `NOT_SEQUENCE` (the probes' list is explicit in the test); a block the oracle rejected must be `ERROR` on the
same file line.

| Suite | Blocks | Parse as rendered | Fail as the oracle failed | Another kind | Disagreements |
|---|---|---|---|---|---|
| Feature probes (SEQ-01..40) | 518 | 472 | 39 | 7 | 0 (same error line on all 39) |
| Publisher cases | 12 | 12 | 0 | 0 | 0 |
| Corpus, manifest type `seq` (764 files with stored output) | 783 | 771 | 0 | 12 | 0 |

The corpus has no sequence file the oracle rejects, so only the probes exercise failure agreement.

Disagreements, none open. Two groups are excluded from the count rather than agreed:

- 4 corpus blocks (`IHE/RO.SMRT`: `RO-SMRT-01-seq`, `RO-SMRT-02-seq`, `process_message_wf`, `usecase1-processflow`) fail in
  the oracle with `Cannot load theme ihe-ro`. Resolving `!theme` belongs to the style stage; the parser accepts
  them. They are skipped in the test and will agree once the theme stage reports that error.
- 12 corpus blocks the manifest labels `seq` are not sequence diagrams to the oracle either (entity-relationship,
  description, state, `agent`/`database` mixes: `CardX-CIED` data models, `ITI.DSUBm` models, `ITI.PCF/sls-pre`,
  `ITI.aIPS/on-demand`, `testMermaid/state-processing`, `cancer-common` `*_LM`, `dk-medcom-ref-lm` use cases). They
  come out `NOT_SEQUENCE`, which matches.

Not measured: whether the other 800 corpus files (class, component, ...) give `NOT_SEQUENCE` or an error here; the
type detector will own that.
