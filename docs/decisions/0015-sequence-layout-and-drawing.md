# 0015 Sequence layout, drawing and the facade

Date: 2026-12-02. Work packages: WP-1.9 (layout) and WP-1.10 (drawing and wiring). Evidence: `docs/spec/sequence.md`
and the stored oracle output of the probes, the publisher suite and the corpus (the oracle is never run). Package
`org.hl7.fhir.uml.sequence`.

## What was built

The pipeline is parse (`SequenceParser`) -> style -> layout -> drawing -> `FurnitureComposer` -> `SvgWriter`, behind
one call: `SequenceRenderer.render(PreprocessResult, Limits[, TextMeasurer])` returns the outcome, one SVG per page
and the issues. It never throws: a layout budget overrun, an unexpected exception or a parse error becomes an error
`Issue`; another diagram kind comes back as `NOT_SEQUENCE` with no pages.

- `SequenceLayout` turns the parsed diagram into a positioned model (`Placed`): heads, bars, messages, notes, frames,
  refs, dividers, delays, boxes. A vertical cursor walks the items (the spec's `cur` rules), horizontal needs are
  collected as constraints (`Constraint(lo, hi, distance)` plus per-participant minimum x) and solved by spreading a
  shortfall over the gaps between the two participants, shortest spans first. Groups are walked recursively with a
  depth cap, and the layout checks its time budget so hostile input ends in an issue, not a hang.
- `SequenceDrawing` turns the positioned model into the display list: eight participant shapes (heads and tails),
  lifelines (a hit rectangle and dashed segments per stretch between delays), bars (open boxes where a delay cuts
  them), destroy crosses, frames with their tab, else lines and secondary labels, refs, dividers, delays, notes
  (`note`, `hnote`, `rnote`), messages with every head and marker kind, self messages, and links. Markers follow
  `oracle-svg-structure.md`: `participant-head`/`-tail`/`-lifeline` carry the participant id (not the display text) as
  `data-qualified-name` with `@` and `/` written as `.`; messages carry `data-entity-1/2` and `msgN`.
- `SeqStyle` resolves a skinparam through the `sequence` family selector (and the stereotype form
  `participant<<svc>>`); `SeqText` lays out labels (inline Creole) and blocks (notes, refs) with `TextBlockLayout`.
  Gradients are flattened to their first colour because the display list has none.
- `SequenceRenderer.replay` feeds the parser's raw `Directive`s to `SkinparamReader` and `CommonCommandParser` as the
  lines they were written as (decisions 0012 and 0013), so skinparams and title, header, footer, caption and legend
  take effect (STY-10 sequence backlog). `style`, `theme`, `sprite`, `mainframe`, `skin` and `direction` are ignored.
- Several pages (`newpage`) are laid out one at a time. Every page draws all participants at the same places, so a
  first pass over all pages takes the widest gap between each pair of neighbours and the second pass uses it as a
  floor.

## Decisions

1. **One layout engine, teoz syntax tolerated.** `&` parallel messages and anchors parse and render as ordinary
   sequential items; the teoz layout mode is deferred to M5 (SEQ-40 stays partial). Nothing crashes.
2. **Positions are exact, not rounded.** The layout keeps the spec's constants (message pitch 14 + label height, group
   12/8/6, note 13, divider 18, delay 28, lifeline end +18) and lets the writer format numbers. A canvas is
   `floor(maxX + 10) + 1`.
3. **Option-level facts are measured, not assumed.** Where the spec was wrong or silent, the stored official output
   decided (decision 0016 lists the corrections). Fixes go into the spec in the same change.
4. **Document-order text.** The comparator names an object from its texts in order, so empty lines inside a head name
   are written as a single-space text in their place, as the oracle does.
5. **The conformance harness lives in the test tree of the conformance module** (`SequenceSuite`, `SequenceSuiteTest`):
   it renders the probes, the publisher suite and, when `UML_CORPUS_DIR` names a fetched corpus, the sequence files of
   the corpus, then runs the comparator. The publisher suite must stay at 100% on T0 to T2; the probes may not fall
   under their floors; the corpus may not drop a tier against the committed baseline (tier 3 is left out of the test
   because it depends on the machine's fonts).

## Not built (kept out on purpose)

`<style>` blocks and `!theme`, gradients, shadows, `actorStyle awesome` and `hollow`, the participant spot in
stereotypes, teoz anchors and parallel layout, the table `|_` tree prefix and Creole headings inside dividers (text
package), the reversed self message, response-below-arrow placement for messages with several lines.
