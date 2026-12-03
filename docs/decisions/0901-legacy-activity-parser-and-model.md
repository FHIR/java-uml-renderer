# 0901 Legacy activity parser and model

Date: 2026-12-02. Work package: WP-4.7 (parser and model). Evidence: `docs/spec/activity-legacy.md`, the stored oracle
output of `testdata/features/activity-legacy/*` and the corpus (`GraphCasesTest`; the oracle is never run). Package
`org.hl7.fhir.uml.graph.oldactivity`. Replaces the detection and parsing half of the placeholder of
[decision 0320](0320-legacy-arrow-activity-placeholder.md); the placeholder's drawing stays until a renderer exists
(see [decision 0902](0902-state-and-legacy-dispatch.md)).

## What was built

`OldActivityParser` returns an `OldActivityParseResult`: `OLD_ACTIVITY` with an immutable `OldActivityDiagram`,
`NOT_OLD_ACTIVITY`, or `ERROR` with one `Issue` (D8, as for state and class).

Model: `Node` (id, raw text, `Kind` = activity, start, end, bar, decision; colour as written, enclosing partition,
`top` for `(*top)`), `Link` (ids, `ArrowSpec`, raw label, `generated` for the link into a decision), `Partition` (qualified
id, name, colour, parent), `Note` (a `GraphNote` with the node it is on), plus the shared directives, `hide`/`show`,
direction and pragmas.

- **Operands**: `(*)` and `(*top)`, quoted text with an optional `as alias` and a trailing `#colour`, bare words (letters,
  digits, `_`, and `.` or `-` between them: `entered-in-error` is one word, and `"entered-in-error"` is the same node),
  `===NAME===` bars. A node is identified by its alias, else its text; later references by alias or by the text resolve
  to it.
- **Arrows** are the shared `ArrowSpec`; a label is `[text]` directly after the arrow or after a space and before the
  target (`-->[a] "B"`, `-d-> [a] B`). Both spellings are the same label.
- **Start and end**: one start node and one end node per partition scope (`start`, `end`, `P.start`), however many links
  use the token (spec section 3).
- **Branches.** `if "cond" [as id] then` makes a decision node and a generated link from the open ends into it; an arrow
  with no source continues from the "open ends": the decision after `if` and after `else`, otherwise the target of the
  previous link (none after `(*)`). `endif` unites the ends of the branches (no bypass link without `else`, spec
  section 5); an `if` that is never closed is tolerated (corpus: `ig-guidance/plantuml.plantuml`, which has no
  `endif`). A sourceless arrow with no open end is a syntax error.
- **Partitions** `partition Name {`, `partition "Q" #colour {`, nested; a node belongs to the partition it was first
  used in.
- **Notes** (`note right`, `note left: text`, a block, `note right of X`) attach to the last node used unless an
  `of` target is given.

## Kind inference

The block is a legacy activity diagram when it uses `(*)` or `(*top)`, a bar as an arrow operand, `if "..." then`, or an
arrow between two quoted names that carries a hint, a style or a label (so the three corpus files of decision 0320 are
claimed; a plain `"A" --> "B"` is left to the sequence parser, which is asked first). Outside notes and legends.

`ActivityParser` (new syntax) now answers `NOT_ACTIVITY` as soon as a statement is an arrow from or to `(*)`: without
that, a legacy diagram with `partition ... {` was claimed by the new parser (which treats `partition` as deciding) and
failed. This is the only edit to the activity package; the placeholder detection (`LegacyActivity.detect`) is untouched
and still claims the three quoted-arrow files first.

## Errors reproduced (the 1 probe failure, same line)

`"Declared" as d` on a line of its own (ACO-01/l): the oracle reads it as a component-diagram statement and reports the
**next** statement (`(*) --> d`, line 55, not the declaration at 54). The parser remembers the lone declaration and fails on
the following statement, or on the declaration itself when it is the last.

## T0 agreement with the oracle

| Suite | Blocks | Parse as rendered | Fail as the oracle failed (same line) | Disagreements |
|---|---|---|---|---|
| Legacy probes (ACO-01..04) | 45 | 44 | 1 | 0 |
| Corpus blocks the oracle drew as `ACTIVITY` that the new-syntax parser does not take, plus the three placeholder files | 11 | 11 | - | 0 |

The 11 are `ig-guidance/plantuml`, `ch-vacd/verification-status-flow`, six ELGA `workflow_*` files (labels before the
target, bare hyphenated names, `-d->` hints on `(*)`) and the three `pharm-mm` quoted-arrow files. Every legacy probe is
claimed by this parser and by nothing earlier except the three placeholder blocks (ACO-02/i, j, k). The manifest's
`oldact` type lists 9 files; `terminology-fundamentals-ig` and the `pharm-mpd` copies have no oracle output of their own.
Disagreements: none open.

## Accepted without evidence

Reversed arrows (`<--`) are read (the roles swap); a sourceless reversed arrow is an error; `else` and `endif` with
labels, `elseif`, `repeat` and notes on bars are not read; hint spellings other than `up down left right` and initials
are rejected by `ArrowSpec`.

## Not built, gaps

Layout and drawing (WP-4.9); a pure `"A" --> "B"` diagram with nothing legacy in it is not claimed here (it is a
sequence diagram to the dispatcher); the join node after `endif` is implicit (no node), as the spec's drawing needs
only the branch ends.
