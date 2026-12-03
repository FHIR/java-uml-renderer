# 0902 State and legacy activity dispatch, shared graph helpers

Date: 2026-12-02. Work packages: WP-4.6, WP-4.7. Complements [decision 0900](0900-state-parser-and-model.md),
[decision 0901](0901-legacy-activity-parser-and-model.md), [decision 0601](0601-class-dispatch.md) and
decision 0017.

## Dispatch

`UmlRenderer.renderBlock` keeps its order: the new-syntax activity renderer, then the sequence renderer. A tiny hook,
`graphBlock`, is offered the block in the two places the class hook (decision 0601) is: after `NOT_SEQUENCE` (after the
class hook) and after a sequence `ERROR` (after the class hook). It asks the state parser, then the legacy activity
parser; `ERROR` reports their issue (the oracle's line), `STATE` / `OLD_ACTIVITY` report "not yet supported" at the
`@start` line, `NOT_*` hands on. When drawing lands the hook becomes a call to the renderers; the dispatcher otherwise
does not change.

The three quoted-arrow files of decision 0320 are still taken by the activity renderer's placeholder before this hook
is reached, so their output is unchanged (T0 to T3 of the activity corpus suite: unchanged, 47 of 47 at T0).

`ActivityParser` answers `NOT_ACTIVITY` for a block with a statement that is an arrow from or to `(*)` (the one edit in
the activity package, decision 0901). Exactly one family claims each corpus block that matters: `GraphCasesTest`
replays the renderer's order (activity, sequence, class, state, legacy activity) on every corpus block the oracle drew
and checks that the state parser claims all and only the oracle's `STATE` blocks and that the legacy parser claims
all and only the legacy `ACTIVITY` ones.

## Shared helpers (package `org.hl7.fhir.uml.graph`)

State and legacy activity share these, so they live beside the class package rather than in it (the class parser,
being built by another work package, was not touched; it keeps its own copies, and a later cleanup can move it over):

- `LineCursor` (a position in the lines, so multi-line statements can read the lines after the first) and `GraphFail`.
- `SharedStatements` (title, header, footer, caption, legend, skinparam, `<style>`, scale, mainframe, skin, sprite,
  `!theme`, hide, show, direction) producing `Directive` and `HideShow`.
- `NoteReader` and `GraphNote` (`note right of A : t`, blocks, `on link`, side-only, floating).
- `ArrowSpec`: `-->`, `->`, `..>`, `<--`, `-[#red,bold]->`, `-left->`, `-l->`, `-[hidden]r->`, `---->` (any case of the
  direction word), with length, style flags and the colour as written.

## Observations for the owners of other parsers

In the same replay the new-syntax `ActivityParser` answers something other than `NOT_ACTIVITY` (`ACTIVITY` or `ERROR`)
for corpus blocks the oracle drew as other kinds: about 100 drawn as `CLASS`, 6 as `DESCRIPTION`, 1 as `SEQUENCE`
(counts printed by `GraphCasesTest`). They predate this work (the edit here only narrows what it takes). As the
renderer asks the activity renderer first, those blocks currently get an activity-parser error instead of reaching the
class or description parsers; the activity owner should look at which statement makes `deciding` too eager (`:` starts
and `partition` are the likely ones).
