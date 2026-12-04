# 1341 Remaining T1 failures: causes, specs and what needs an owner

Date: 2026-12-03. Spec session (oracle run, no library code). Inputs: `testdata/corpus/baseline/scorecard.json` (T1 1666 of 1699,
the 99 % bar is 1682, 16 files to gain), our output from a copy of the compiled classes, the stored official output and
the probes below. Related: [1339](1339-t1-burn-down.md), [0002](0002-comparator-design.md).
The scorecard is unchanged by this session.

## What was measured

All 33 files that still fail T1 were reduced to a concrete first difference. about 22 are specified by new rules (below); the rest are
layout-bound or parked (section "Owner decisions"). Probes (cases with official output, no `ours/` yet):
CLS-17-hide-targets, CLS-17-hide-target-errors, CLS-19-empty-braced-package, CLS-21-note-on-link-ids, CLS-24-association-dot,
CLS-28-class-header-colour, CMP-09-port-class-mixing, CMP-10-link-label-quotes, CMP-16-archimate-library, ERR-05-styling-only-blocks,
ERR-05-autonumber-only, STY-01-colours-archimate-names, STY-07-style-blocks-class-furniture, TXT-18-wrap-width-graph,
TXT-19-furniture-quotes, THM-11-legend-frame. Specs extended: class.md 15, description.md 15, themes.md 14, defaults.md 10,
errors.md 9, style-blocks.md 6, graph-layout.md 18.

## Ranked fix list for the implementation session

Files gained is the count of corpus files whose T1 reason is that cause alone (no second cause behind it).

| # | Repair | Files | Where (our code) | Spec |
|---|---|---|---|---|
| 1 | Colour names `PHYSICAL` `#97FF97`, `STRATEGY` `#F8E7C0`, `IMPLEMENTATION` `#FFE0E0` | 2 (`pharm-mm`) | `style/NamedColors.java` | description.md 15.3 |
| 2 | Legend fill under `vibrant`/`plain`/`toy` is none, `#999` under `spacelab` | 1 (`CancerModel`) | the legend drawing in the class family and the theme layer | themes.md 14 |
| 3 | Header rects (the class-name band) only when the header colour differs from the body | see class.md 15.4 | class renderer | class.md 15.4 |
| 4 | Association-class node is a filled dot (r 2) with the ids and links listed there | 2 (`medtechlabel`) + CLS-24 e, f | class renderer | class.md 15.1 |
| 5 | Empty braced package is an entity-look leaf | 2 (`vital-signs-demo`) | class renderer | class.md 15.2 |
| 6 | Note on a link consumes no entity ids | 3 | class and description renderers | class.md 15.5 |
| 7 | A block with no drawing statement is a CLASS canvas 10 x 10 x scale x dpi/96; `autonumber` alone is an error at line 2 | 1 (`smart-anc`), plus every statement-less block | classifier, empty-diagram renderer | errors.md 9 |
| 8 | `wrapWidth` and `maxMessageSize` word-by-word text in the graph families, including the ArchiMate library effects (link font 12, fill `#FFF`) | 4 to 6 (`layers` x2, `ehds-actors-usecases`, `overall-process`, plus duplicates) | description, class, state renderers; stdlib style | defaults.md 10, description.md 15.2 |
| 9 | Class and object `<style>` furniture and the `header` name font | 2 (`idea4rc`) | style layer for CLASS | class.md 15.7, style-blocks.md 6 |
| 10 | `hide "quoted"` targets, furniture quote stripping, NBSP for blank note lines, `%date()` | 1 (`2023genderharmony`, partly `fhir-sdhr`) | class parser, furniture | class.md 15.3, 15.6 |
| 11 | Description link label quote parse (judged per line) | 1 (`gfe_coordination`, also layout-bound) | description parser | description.md 15.4 |
| 12 | ArchiMate icon (path, right aligned under the library) | 1 (`Functionaliteiten`) | description renderer, sprites | description.md 15.1 |
| 13 | Ports in a class-mixed component | 2 (`HL7Austria`) | class renderer | description.md 15.5 |

Items 1 to 7 and 10 to 12 are mechanical; 8, 9 and 13 touch more code. The file counts are first-difference counts from the stored
output; a file may have a second cause behind the first (marked in the table), so the gain per item is an upper bound and was not
measured by implementing. The whole list covers 22 of the 33 files; the 16 needed for the 99 % bar are reachable only if most of it lands.

## Owner decisions (causes that no rule repairs)

1. **`scale N width` natural-width coupling** (graph-layout.md 18): 8 files (`gfe_coordination`, `order-statuses`, `sample`, `flow`,
   `fhir-sdhr`, `microbiology-workflow`, `2023genderharmony`, `concept-mappings`) fail because our natural width differs from the
   oracle by 1.3 to 37 %, and T1 includes the font size, which is `N / natural`. Options: pursue the layout (very uneven value), list in
   `exceptions.md` as accepted losses, or have the comparator round sizes (not allowed here: no tolerance changes). Recommendation: list the five
   largest differences as exceptions and re-measure after the layout work in progress.
2. **`fhir-sdhr`**: `%date('dd/MM/yyyy')` prints the day the oracle ran (02/12/2026). It can never match on another date. Recommendation: list in `exceptions.md`.
3. **`using-rules`**: layout stalled (D15). Recommendation: exception.
4. **`litlfred` smart-trust x3** (material icons parked in decision 1300): exception until WP-5.6.
5. **Unknown theme names**: the oracle renders `!theme cerulean` (and other bundled themes) where ours reports an error; the effect on the corpus is nil,
   but it is a status mismatch on the probe THM-11 if a case adds it. Out of scope unless the corpus needs it.
6. **ArchiMate icon vs text**: whether to draw the icon (description.md 15.1) as the oracle does or keep the text; the corpus only needs the icon in one file
   (`Functionaliteiten`). Recommendation: draw it (the sprite data exist, decision 1300).

## Characterisations asked for (not decisions)

- "Link label font sizes under `scale`": one file, `overall-process`, and it is not `scale`: the library's `arrow { FontSize 10 }` is not applied by the
  oracle (labels 12) and `maxMessageSize 150` writes them word by word (defaults.md 10, description.md 15.2). The other files that look the same are the layout coupling above.
- "Generated GMN note ids": a note on a link takes no entity number, so every later id moves down (class.md 15.5; CLS-21-note-on-link-ids).

## Not done / limits

The new cases have no `ours/` snapshots: the implementation session approves them with `./mvnw verify -Dconformance.approve`.
The rule that chooses the side of a port label (above or below, description.md 15.5) was not derived; the port geometry otherwise is.
