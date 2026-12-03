# 0800 Description diagram parser, model and dispatch

Date: 2026-12-02. Work package: WP-4.4. Follows [decision 0600](0600-class-parser-and-model.md) and
[0601](0601-class-dispatch.md); authority is [spec/description.md](../spec/description.md).

## What was built

Package `org.hl7.fhir.uml.graph.description`: a hand-written, line-oriented parser over the preprocessor's `SourceLine`s
and an immutable model (`DescriptionDiagram`: elements with qualified ids and parents, links, notes, directives,
`together` groups). Outcomes are `DESCRIPTION`, `NOT_DESCRIPTION` and `ERROR` (one issue with file and line, D8; the
first error ends the block). Skinparam and `<style>` lines are kept raw as directives for the existing readers. All
arrow forms, direction hints, hidden/norank, labels and end labels, notes (including a target in parentheses),
stereotypes, colours (before the name and after the right operand of a link), `as` in either case, multi-line quoted
names (joined with a literal `\n`), ports, nesting to any depth, `allowmixing` (read as "not mine") and the shorthands
`[x]`, `(x)`, `:x:`, `()` are handled. Input is untrusted: nothing throws; the hostile-input test covers deep nesting and
very long lines.

## Detection

A block is claimed when it has a statement only description diagrams have (evidence). Kinds that class and description
diagrams share (`actor`, `boundary`, `control`, `entity`, `database`, `collections`, `queue`, `interface`, `circle`) are
ambiguous and count only with evidence. A class declaration before any description evidence turns a later description
keyword into the oracle's error ("Use 'allowmixing' ..."). `[*]`, `[H]` and `(*)` are state markers, so not mine.
Dispatch order in `UmlRenderer`: activity, sequence, description, class (description before class because the class
parser also accepts interface-first and container-only blocks). Until drawing lands a `DESCRIPTION` block reports "not yet
supported".

`DescriptionDiagram.classEngine`: when no element is a plain leaf (all containers or `[ ... ]` bodies), the oracle draws
the diagram with its class engine. 8 corpus blocks are like that; they need the class renderer later.

## Changes outside the package

- `UmlRenderer`: a `descriptionBlock` hook in the two places `classBlock` is called.
- `ActivityParser.deciding()`: a line `:Name:` that matches the actor shorthand (no `;`) is not an activity action.
  Without this the activity parser claimed use case actors.

## T0 agreement (stored oracle output; the oracle was not run)

`DescriptionCasesTest` simulates the dispatch over every block and compares with the oracle's diagram type.

- Feature probes (`testdata/features/description`): 281 blocks, 0 wrong claims; 237 oracle DESCRIPTION blocks are
  claimed as description; 20 oracle errors are reproduced on the same line.
- Corpus: 1588 blocks in 1682 files, 0 wrong claims, 243 oracle DESCRIPTION blocks claimed (including the 26 that were
  previously unknown); the 8 class-engine ones are predicted as such.

### Disagreements and quirks (3 corpus blocks, 1 probe excluded as known quirks)

- `rectangle C : text` (CMP-02/h): the oracle yields an activity-typed image with an error banner; we give an error.
- usfr-2: a one-line `package { node }` fails on line 9 in the oracle for a reason not found; we accept it.
- RO.SMRT: the oracle's theme-load error is a runner artefact.
- Both description and class parsers accept interface-first and circle-first diagrams (3 probes, 4 corpus files); the
  dispatch order resolves them as description, as the oracle does.
- Observation outside this work package: in the simulated dispatch the activity parser claims 101 corpus blocks that
  the oracle draws as class diagrams (activity lane's issue).

## Heuristics and gaps

- Sprite definitions: `[WxH/Nz]` data must decode as base64 plus inflate (unverified); the uncompressed bracket form
  with same-line data is an error.
- ArchiMate stdlib (`!include <...>`) is not available to the preprocessor, so those files are skipped.
- Link to note edge cases, port layout and drawing are for the layout work.
