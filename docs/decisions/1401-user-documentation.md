# 1401 User documentation

Date 2026-12-05. Work package 7.6 of [plan.md](../plan.md) ("supported syntax, known differences, how to report a
diagram that renders wrongly"), written from dev `d3006aa0`.

## Scope

`docs/user/` is documentation for two readers: IG authors who write diagrams, and developers who embed the library or
the CLI. It describes what **this** renderer accepts and draws, how it reports problems, and how its output relates
to PlantUML's. It does not describe PlantUML, and it does not change code, specs, the feature grid's Status column or
the roadmap.

## Structure

| Page | Content |
|-|-|
| `README.md` | What the library is and its scope, Java API and CLI quick starts, security stance, determinism, contents |
| `syntax-sequence.md`, `syntax-class-object.md`, `syntax-description.md`, `syntax-state.md`, `syntax-activity.md`, `syntax-mindmap.md`, `syntax-wbs.md`, `syntax-json-yaml.md` | One page per diagram type group: what is accepted, what is not and what happens, with examples |
| `text-and-creole.md`, `styling.md`, `preprocessor.md`, `icons-and-libraries.md`, `pages-and-file-names.md`, `non-latin-text.md` | Cross-cutting syntax |
| `differences.md` | The tiers in reader terms, what is guaranteed, graph layout under D1, what T3 does and does not mean, fonts, styling gaps, the open D15 causes, SVG structure consumers should know |
| `accepted-losses.md` | URL includes, C4 and other non-bundled libraries, Salt, other undrawn diagram types: exact messages and workarounds |
| `error-model.md` | Issues, error against warning, which line is reported, included files, limits, the layout time budget, internal errors |
| `reporting-problems.md` | What to include, finding the feature ID, a minimal-reproduction recipe, how maintainers sort reports by tier, checklist, template |
| `cross-platform-and-fonts.md` | Why default output depends on host fonts, the opt-in built-in metrics, what they guarantee, their measured cost, the pending cross-host check |

Every page ends with an Evidence footer naming the feature IDs, spec sections and decisions it rests on.
`docs/features.md` links the guide from its "Related:" line.

## Sources

- The feature grid ([features.md](../features.md)) for feature IDs and the constructs in scope.
- The behaviour specs in `docs/spec/` for what is accepted and the expected error lines.
- Decision records, in particular 1300, 1348, 1349 and 1355 (bundled libraries), 1371, 1391 to 1393, 1398 and 1399
  (T3), 1394 (layout budget), 1395 and 1396 (built-in font metrics), and the D15 stall records 1381, 1385, 1386 and
  1389.
- `testdata/corpus/baseline/scorecard.json` and `exceptions.md` at `d3006aa0` for every corpus number.
- The public API and CLI sources (`org.hl7.fhir.uml`, `org.hl7.fhir.uml.cli`) for names, defaults, messages and exit
  codes.
- Observed behaviour of this renderer: the core and CLI jars built from `d3006aa0`
  (`./mvnw -q -DskipTests -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.cli -am package`; no `install`), run on probe
  sources kept outside the repository.

## How claims were verified

- **Examples.** The guide holds 74 diagram examples (61 that render, 13 labelled error examples) and 4 include files.
  A script outside the repository extracted every `plantuml` block from `docs/user/*.md`, wrote the include files
  (marked `<!-- include-file: path -->`) next to the diagrams, rendered each diagram with the CLI under the source name
  `diagram.puml` (or the name the page states), and checked that each renders without an error, or, for blocks marked
  `<!-- expect-error -->`, that it fails and every error message the CLI prints is quoted in the page. Result: 74 of
  74 as stated. Image names stated in the pages (`multi.svg`, `overview.svg`, `multi_001.svg`, `flow_001.svg`) were
  compared with the files written.
- **Java.** The README's quick-start program was compiled and run against the built jars. The name clash below and the limit
  messages were checked through the API with small Java programs.
- **Prose claims.** Each statement about accepted syntax or a message was either rendered in a probe or quoted from the
  code; where a page quotes a message from the code without rendering it, the page says so (`maxExpandedChars`,
  `maxMacroSteps`). Corpus numbers were read from the committed scorecard and the cited decisions.
- **Links.** A script outside the repository checked every relative link and anchor in `docs/user/*.md` and in
  `docs/features.md` (582 links): 0 broken in `docs/user/`, apart from the link to decision 1397, which is intentional
  (below). `docs/features.md` has two links to `decisions/0002-corpus-triage.md`, which does not exist; they predate
  this work and were left alone.

## Clean room

No PlantUML or Graphviz source, jar, issue, forum post or documentation page was opened for this work, and the oracle
was not run. Every sentence and every example was written for this guide from the sources above; the example
diagrams use this project's own subjects (patients, portals, orders) and were checked only against this renderer.
Where the guide states what PlantUML does, it repeats what the specs and the stored corpus output record.

## Not verified

- Cross-host output. The pages state that byte identity of built-in metrics across operating systems is pending
  decision 1397, which is not in the repository at `d3006aa0`; `cross-platform-and-fonts.md` links
  `1397-cross-platform-readiness.md` on purpose so the link resolves once that record lands.
- PlantUML's behaviour where no spec records it, for example `newpage` outside sequence diagrams (an error here).
- T3 figures are host-specific (macOS arm64, JDK 21, Batik 1.19) and are quoted, not re-measured.

## Discrepancies found (reported, not fixed)

1. **Image-name clash.** An unnamed block containing `newpage` followed by another unnamed block gives two images
   named `<stem>_001.svg`; the CLI writes the second over the first. Page numbers and unnamed-block numbers share one
   counter in `source.ImageNames` and clashes are not resolved. What PlantUML does is not recorded in the specs.
   `pages-and-file-names.md` warns about it.
2. **Sequence `<style>`.** Only `note` alignment is honoured in sequence diagrams; `participant`, `lifeLine`, `group`,
   `arrow` and page-furniture rules are ignored, where [spec/style-blocks.md](../spec/style-blocks.md) §4 records that
   PlantUML applies them.
3. **No warnings for ignored settings.** `skinparam monochrome`, `handwritten`, unknown `skinparam` names, unknown
   `<style>` rules and unknown Open Iconic names are dropped silently (ERR-03 "Not started"; D8;
   [spec/openiconic.md](../spec/openiconic.md) §6 suggests a warning).
4. **Built-in functions.** `%size()` and `%dec2hex()` are listed as PlantUML built-ins in
   [spec/stdlib.md](../spec/stdlib.md) §3.3 but are not implemented; they stay in the text as written.
5. **Budget warning text.** Description, state and legacy activity still fall back with the warning `the layout time
   budget ran out; a simpler layout was used` rather than an error (decision 1394, open point 1).
6. **Unclosed `<style>`.** Reported as `Syntax Error?` at the opening line; the stored oracle output reports
   `Unclosed <style> block`. The check compares the first error line. See [decision 1424](1424-diagnostic-wording.md) for current wording.
7. **Out-of-date message.** A `salt` block inside `@startuml` is reported as
   `This diagram type is not yet supported (only sequence diagrams can be rendered)` (`UmlRenderer`), a message from
   before the other diagram types were built.
8. **Feature grid.** These rows' Status values lag behind observed behaviour; they were not edited:
   - STY-02 gradients, "Not started", but `#FFFFFF/#C0C0FF` renders a `linearGradient`;
   - STY-03 inline style works;
   - STY-14 and STY-15 work;
   - COM-10 `left to right direction` works;
   - SRC-09 type detection works;
   - TXT-11 `|_` is handled;
   - API-02 and SEC-02 say "Done for sequence" but apply to every diagram type.

   `SEQ-12` appears twice (two identical rows). The intro's "1,730 unique files" compares with 1,728 distinct `ok`
   diagram rows in the current manifest, four rows being `gone`.

## Questions for the owners

- Should the image-name clash (item 1) be resolved, and how? The answer needs PlantUML's behaviour from a spec
  session.
- Confirm D10 (Salt, C4 and URL includes as losses). The plan still lists it as provisional; `accepted-losses.md`
  says so.
- Should the CLI expose `builtInFontMetrics`, limits or a fixed clock? Today they are API-only, and the guide says so.
- Where should the guide be published (repository only, a site, the release notes)? It is plain Markdown with relative
  links and works in any of them.
- Keeping the guide current: plan §10's definition of done could add "update `docs/user/` when a supported construct,
  message or limit changes".
