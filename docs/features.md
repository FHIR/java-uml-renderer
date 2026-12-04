# Feature grid

Every feature the renderer needs, why it is needed, and where it stands. This is the working checklist for implementation: the orchestrating agent updates the **Status** column as work packages land (see [plan.md](plan.md) §10).

Related: [roadmap.md](roadmap.md) (milestones) · [plan.md](plan.md) (how each feature gets built and tested).

## How to read this

**Evidence** is the number of unique diagram files / repositories that use the feature, out of 1,730 unique files in 232 FHIR IG repositories.

- Plain numbers (`785 / 139`) come from the survey in [survey/uml-repos.csv](survey/uml-repos.csv).
- Numbers with a tilde (`~157`) come from a regex scan of 1,714 of those files on 2026-12-02. They are estimates: good enough to rank work, not exact. Where a pattern is known to over-match, the row says so.
- `—` means the feature was not measured or does not occur.

**Priority**

| Code | Meaning |
|---|---|
| P0 | Needed by 50+ files, or a whole diagram type or the publisher integration cannot work without it |
| P1 | 10–49 files |
| P2 | 1–9 files |
| P3 | Not seen in the corpus; build only if it falls out of other work |
| X | Out of scope (see [§17](#17-out-of-scope)) |

**Milestone** refers to [roadmap.md](roadmap.md). **Status** is one of: `Not started` · `Spec` (behaviour spec written) · `In progress` · `Done` (feature cases pass and corpus scorecard updated) · `Won't do`.

Sequence corpus after round 6: T1 760, T2 679 of 761 ([decision 0140](decisions/0140-sequence-round-6.md)). After round 11 ([decision 1357](decisions/1357-sequence-activity-implementation.md)): T2 743 of 761 (rule-based family 864 of 900).

Everything is `Not started` as of 2026-12-02, except the STY and TXT rows marked `In progress` (WP-1.3, WP-1.4: library code and hand-written cases done; official output pending a spec session). The SEQ-01 to SEQ-40 rows are `In progress` as of WP-1.10: the parser and model agree with the oracle on every probe and corpus sequence file ([decision 0014](decisions/0014-sequence-parser-and-model.md)), and layout, drawing and the `SequenceRenderer` facade are built ([decision 0015](decisions/0015-sequence-layout-and-drawing.md)); the publisher suite passes T0 to T2 and the corpus sequence files are scored in `testdata/corpus/baseline/scorecard.json` ([decision 0016](decisions/0016-sequence-fit-and-gaps.md)).

The CLS rows are `In progress` as of WP-3.8. The class parser and model agree with the oracle on every class probe and every corpus class file ([decision 0600](decisions/0600-class-parser-and-model.md)). `ClassRenderer` draws class diagrams through the layered layout engine ([decision 0700](decisions/0700-class-renderer.md)). Of the 422 corpus files the oracle draws as class diagrams (371 typed `class` plus 51 typed `component`, `seq` or `usecase` by the survey, scored since [decision 1316](decisions/1316-scorecard-coverage.md)), T0 422, T1 358 and graph T2 333 pass; graph T2 is judged by invariants per the 2026-12-02 revision of [decision 0003](decisions/0003-comparator-tolerances.md). The class probes pass T0 23, T1 14, T2 22 of 24 and the layout probes T0 16, T1 15, T2 14 of 16. Corpus after [decision 1342](decisions/1342-t1-remaining-implementation.md): class T1 479 and T2 439 of 484, whole corpus T1 1685 and T2 1560 of 1699. After [decision 1360](decisions/1360-graph-invariant-triage.md) (2026-12-04): graph T2 702 of 758 (class and object 457 of 484, description 224 of 248, state 12 of 15, legacy activity 9 of 11), whole corpus T1 1691 and T2 1607 of 1699; the 56 failing graph files are listed with cause and exception candidacy in that record. A row moves to `Done` once its feature cases pass every tier.

The OBJ-01 to OBJ-04 rows are `In progress` as of WP-3.9 (parser half): the object parser and model agree with the oracle on every object probe and every corpus object file ([decision 1000](decisions/1000-object-parser-and-model.md)); layout and drawing are not built, so the renderer reports object diagrams as not yet supported.

The STA-01 to STA-07 and ACO-01 to ACO-04 rows are `In progress` as of WP-4.6 and WP-4.7 (drawing half): the state and legacy-activity (`(*)`) parsers agree with the oracle on every probe and corpus file of their kind ([decision 0900](decisions/0900-state-parser-and-model.md), [decision 0901](decisions/0901-legacy-activity-parser-and-model.md), dispatch in [decision 0902](decisions/0902-state-and-legacy-dispatch.md)), and `StateRenderer` and `OldActivityRenderer` draw them through the layered layout engine ([decision 0910](decisions/0910-state-renderer.md), [decision 0911](decisions/0911-legacy-activity-renderer.md), shared helpers in [decision 0912](decisions/0912-shared-graph-drawing.md)). Of the 15 corpus state files (14 typed `state` plus one surveyed as `seq`), T0 15, T1 11 and graph T2 11 pass; of the 8 legacy activity files, T0 8, T1 8 and T2 7. The 8 state probe cases pass T0 8, T1 8, T2 8 and the 4 legacy probe cases T0 4, T1 4, T2 4 (every one of the 98 state and 44 legacy images passes every tier on its own; the oracle's per-folder error status only hides this in the folder totals). The three quoted-arrow files keep the placeholder drawing of decision 0320. A row moves to `Done` once its feature cases pass exact geometry as well.
The CMP rows are `Drawn` as of WP-4.5/4.2: the description renderer lays out and draws component, deployment and use case diagrams ([decision 0810](decisions/0810-description-renderer.md)); conformance is tracked by the `corpus-description` and `features-description` suites ([decision 0812](decisions/0812-description-conformance-and-open-causes.md)).

Rows marked **(M0)** were re-measured by the corpus triage on 2026-12-02 ([decision 0002](decisions/0002-corpus-triage.md), `python3 -I tools/corpus/triage.py`). That measurement counts unique file contents among the 1,728 diagram files available, scopes each pattern by the diagram type PlantUML itself reports (not the survey's label), and strips comments first. "Repos" counts every repository that holds a copy of the content, so it can exceed the number of files.

## Summary by diagram type

| Diagram type | Unique files | Repos | Share of corpus | Layout family | Milestone |
|---|---:|---:|---:|---|---|
| Sequence | 785 | 139 | 45% | Rule-based (lifelines) | M1 |
| Class | 372 | 74 | 22% | Graph (layered) | M3 |
| Component / deployment | 255 | 119 | 15% | Graph (layered, nested) | M4 |
| Object (incl. `map`) | 94 | 18 | 5% | Graph (layered) | M3 |
| Mindmap | 91 | 35 | 5% | Tree | M2 |
| Activity, new syntax | 50 | 29 | 3% | Structured flow | M2 |
| Use case | 28 | 14 | 2% | Graph (layered) | M4 |
| Unclassified by the survey | 26 | — | 2% | Classified in M0 (decision 0002): 12 sequence, 9 component / use case, 3 old-syntax activity, 2 empty or fragment | M1 / M4 |
| State | 14 | 16 | 1% | Graph (layered, nested) | M4 |
| Activity, old syntax | 8 | 5 | <1% | Graph (layered) | M4 |
| JSON / YAML | 5 | — | <1% | Tree-table | M2 |
| WBS | 1 | — | <1% | Tree | M2 |
| Salt | 1 | — | <1% | — | Out of scope |

Rule-based, tree and structured-flow layouts (sequence, mindmap, activity, JSON, WBS) cover 54% of files and can be matched closely. Graph-layout types cover 46% and are matched on structure and layout constraints, not coordinates. See [plan.md](plan.md) §5 for what "match" means in each case.

---

## 1. Source handling

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| SRC-01 | `@startuml` … `@enduml` blocks | ~1,607 / 194 | The basic container. Everything outside a block is ignored. | P0 | M1 | Done |
| SRC-02 | Named blocks: `@startuml name` sets the output file name | ~333 / 47 | The publisher writes `name.svg` into `_includes`; pages reference that name. A wrong name is a broken include in the IG. | P0 | M1 | Done |
| SRC-03 | Several blocks in one file, numbered `_001`, `_002` | ~3 / 1 | Output naming contract of the current publisher code. | P2 | M1 | Done |
| SRC-04 | `newpage` producing several images from one block | 2 / 1 | Same naming contract. | P2 | M5 | In progress |
| SRC-05 | Other block kinds: `@startmindmap`, `@startjson`, `@startyaml`, `@startwbs` | ~97 / 26 | Selects the diagram type. | P0 | M2 | In progress |
| SRC-06 | Files with no `@start` line | ~7 / 5 | The oracle decides what happens (likely no image); we must do the same, not crash. | P2 | M1 | Done |
| SRC-07 | Comments: `'` line comments and `/' … '/` block comments | ~427 / 82 | Very common; a parser that trips on them fails a quarter of the corpus. | P0 | M1 | Done |
| SRC-08 | Encodings and line endings: UTF-8, BOM, CRLF | ~340 / 67 non-ASCII | A fifth of files contain non-ASCII text. | P0 | M1 | Done |
| SRC-09 | Diagram-type detection for `@startuml` blocks | 1,730 | One block keyword covers nine diagram types; the type is inferred from content. A wrong guess renders nothing useful. | P0 | M1–M4 | Not started |
| SRC-10 | File extensions `.plantuml`, `.puml` rendered; `.pu`, `.wsd`, `.iuml`, `.txt` only as include targets | 1,922 + 109 rendered; 34 others | Matches what the publisher renders today. | P0 | M6 | Not started |
| SRC-11 | Mixed diagram elements (`allowmixing`) | ~20 / 7 | Class and component elements in one diagram. | P1 | M4 | Not started |

## 2. Preprocessor

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| PRE-01 | `!include` of a local file, through a caller-supplied resolver | 84 / 19 (`./style.iuml` alone: ~52 / 8) | Shared styling files are the main use. The resolver replaces the publisher's own expansion code and keeps file access confined to the image-source folders. | P0 | M1 | Done |
| PRE-02 | `!include_once`, `!include_many` | ~7 / 1 | Same mechanism, different repeat rule. | P2 | M1 | Done |
| PRE-03 | Include only the `@startuml…@enduml` part of an included file | — | Existing publisher behaviour. | P0 | M1 | Done |
| PRE-04 | Include depth limit and cycle protection | — | Untrusted input must not loop. Current limit is 20. | P0 | M1 | Done |
| PRE-05 | URL includes (`!include https://…`, `!includeurl`) rejected with a clear error | ~24 / 5 | Network access is deliberately blocked. The diagram must fail the same way it does today, with a message naming the include. | P0 | M1 | Done |
| PRE-06 | `!define NAME value` constants (no arguments) | ~73 / 15 | Mostly defines icon-library base URLs; needed to recognise the URL include and report it properly. | P0 | M1 | Done; call forms specified in round 3B ([decision 1362](decisions/1362-spec-round-3b.md), [stdlib.md 12](spec/stdlib.md), case `PRE-06-definelong-call-forms`): a function-like define (`!define N()`, `!definelong N`) is called only as `N()`, an object-like one only by its bare name; the line-12 / line-13 difference of `PRE-06-define` follows from it, implementation pending |
| PRE-07 | `!$var = value` and `$var` substitution | ~3 / 1 | Small; shares code with PRE-06. | P2 | M1 | Done; the bare element line `Foo #fff` (an actor) is specified in round 3B ([description.md 16.1](spec/description.md), case `PRE-07-bare-element-lines`), implementation pending |
| PRE-08 | `!pragma` (accept and ignore `layout smetana`; honour `teoz true`) | 25 / 8 | Must not be an error. See SEQ-40 for teoz. | P1 | M1 | Done |
| PRE-09 | `!theme <name>` built-in themes | 24 / 8 (`plain` 21 / 5; `spacelab`, `toy`, `vibrant` 1 each) | `plain` changes every colour in the diagram. | P1 | M5 | Done for sequence, activity and mindmap ([spec](spec/themes.md); shared theme layer `style.Theme` / `Themes`, [decision 1100](decisions/1100-theme-mechanism.md), [1102](decisions/1102-theme-data-and-gaps.md)); all four themes are data, `plain` and `spacelab` mindmaps pass T1 in the corpus; class, state and description take the theme layer when their renderers land; description takes the theme layer and state the initial/final colours since [decision 1333](decisions/1333-class-routing-implementation.md); open: `layers` files, `<style>`-vs-skinparam order, legend frame under `plain` (spec 10 to 13, probes THM-08 to THM-10) |
| PRE-10 | `!theme <name> from <path>` local theme file | ~5 / 1 | A local include by another name. | P2 | M5 | Done: always the error `Cannot load theme <name> in <dir>` at the `!theme` line, no image, nothing read ([spec](spec/themes.md) section 7, [decision 1101](decisions/1101-unknown-and-file-themes.md)) |
| PRE-11 | Standard-library includes `!include <lib/file>` | ~12 / 4 (`material` 9 / 1, `archimate` 2 / 2, `C4` 1 / 1) | Decided (D6, [decision 1300](decisions/1300-standard-library-icons-and-scope.md), [1348](decisions/1348-owner-answers-after-m5.md)): `archimate` and `material` bundled, `C4` an accepted loss. | P2 | M5 | `archimate` done ([decision 1324](decisions/1324-stdlib-implementation.md): the nine library files bundled verbatim, `<lib/file>` resolution, errors naming the library or file; both corpus files now T0); `material` decided in 1348 and [1349](decisions/1349-material-spec.md) and now implemented ([decision 1355](decisions/1355-material-implementation.md)): `tools/stdlib/gen_material.py` bundles the 2,119 community names with Google's drawing for the 355 shared ones, `<material/common>`, `<material/name>` and `MA_NAME(...)` (3 to 5 arguments) work, the icon is an `<image>` with an svg data URI; the three `litlfred/smart-trust` files pass all four tiers; `C4` stays an error (accepted loss). [spec](spec/stdlib.md), cases `PRE-11-*` |
| PRE-12 | `!procedure`, `!function`, `!if`, `!while`, `%builtin()` | 0–1 | Not used directly; only needed if PRE-11 is approved. | P3 | — | Done for the subset the libraries need ([decision 1324](decisions/1324-stdlib-implementation.md)): `!procedure`, `!unquoted procedure`, `!function`, `!return`, `!if`/`!elseif`/`!else`, `!global`, `!option` (ignored), `%true() %false() %n() %version()` and a few more built-ins, bounded by `Limits.maxMacroDepth` / `maxMacroSteps` (per source file, charged by characters copied) / `maxExpandedChars` and the layout time budget ([decision 1326](decisions/1326-round-2-review-fixes.md)); `!while`, `!foreach`, `!local`, `!assert` and the rest stay errors naming the statement. [spec](spec/stdlib.md) section 3, cases `PRE-12-*` |
| PRE-13 | Line-origin map: every expanded line knows its file and line | — | Error messages must point at the author's file and line, as they do today. | P0 | M1 | Done |

## 3. Text and Creole

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| TXT-01 | Text measurement behind an interface | all | Every layout depends on text width and height. See [plan.md](plan.md) §6.4. | P0 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-02 | `\n` line breaks in labels; `\l`, `\r` aligned variants | ~748 / 116 | In 43% of files. | P0 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-03 | Links `[[url]]`, `[[url label]]`, `[[url{tooltip} label]]` | 458 / 75 (label ~300, tooltip ~41) | IG diagrams link to profile and artifact pages. A lost link is a functional regression, not a cosmetic one. | P0 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-04 | Link on a whole element (`class X [[url]]`, `participant P [[url]]`) | ~283 | Same. | P0 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-05 | `url of X is [[…]]` | ~15 | Older link form. | P1 | M3 | In progress (library done in WP-1.4; official output pending) |
| TXT-06 | Bold `**x**`, italic `//x//`, monospace `""x""`, underline `__x__`, strike `--x--`, wave `~~x~~` | 268 / 57 (bold ~233, italic ~46, mono ~43) | Common emphasis. | P0 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-07 | HTML-like tags `<b> <i> <u> <s> <color> <back> <size> <font>` | 180 / 44 (`b` 112, `color` 42, `back` 19, `i` 15, `font` 13, `size` 7) | Same role as TXT-06. | P0 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-08 | Creole tables `\|a\|b\|`, header cells `\|=`, cell colours | ~86–133 / 23 | Used in class bodies, notes and legends. (The survey counted these as "swimlanes".) | P0 | M1 | Done for legends and notes (decision 1318: no cell padding, blanks are content, frame lines, 2 px block margins, cell/row colours, `\n` cells; cases `TXT-08-legend-table-*` match the stored output except `<back:>` highlights; the small remaining probe differences (a 1 px wider canvas in `families/a-c`, a 0.2 px bullet, `filter` attributes, `legend right` in a sequence diagram) are listed in decision 1318; see [creole-tables.md](spec/creole-tables.md)) |
| TXT-09 | Lists `*`, `#`, nested | ~73 / — | Notes and legends. | P0 | M1 | In progress (library done in WP-1.4; nested `*` levels as 3.5 px squares and head items centred per [decision 1344](decisions/1344-rule-based-t2-implementation.md), spec creole-tables 10b; `TXT-09-list-levels` 7 of 7 exact) |
| TXT-10 | Horizontal rules `----`, `====`, `....`, titled separators | ~24 / 5 | Notes and class bodies. | P1 | M1 | In progress (legend rules done, decision 1318: exactly `----` is a rule, `====` two lines, `....` dotted, `-----` struck text; notes and class bodies still draw one plain line) |
| TXT-11 | Tree drawing `\|_` | 65 / 14 (M0) | All real: `\|_ name 0..*` lines in class and object bodies that show nested FHIR element paths (`pharm-*`, `smart-ig-starter-kit`, `medication`, `fhir-cow-ig`). Consider pulling it into M3 with class bodies. | P1 | M5 | Not started |
| TXT-12 | Unicode escapes `<U+XXXX>`, `&#NNN;` | ~11 | Small. | P1 | M1 | In progress (library done in WP-1.4; official output pending) |
| TXT-13 | Non-Latin scripts (CJK, Cyrillic, Arabic) measured and emitted correctly | ~44 / 10 | Text must not be dropped or mis-measured. Right-to-left shaping is a known hard case; see risk R6. | P1 | M5 | Implemented ([spec/text-nonlatin.md](spec/text-nonlatin.md), decision [1327](decisions/1327-nonlatin-implementation.md); 26 probes `testdata/features/text/TXT-13-*` with `ours/` snapshots, 21 of them at T0-T2 against the stored output): the JDK measurer already equals the oracle for every script on the probe machine (plus a zero-width filter: variation selectors, soft hyphen, keycap); RTL is emitted in logical order with no shaping or direction attributes (R6 does not bite); blank runs are written as no-break spaces (corpus T1 +11: IHE pharm-mm x6, pharm-supply, ch-vacd ig-dependencies, ansforge, imaging-r4/r5 example-structured-findings); one guillemet normaliser; en dash as a source rewrite; quoted font-family; NBSP as syntax space in sequence statements. A package stereotype in a class diagram is an italic `«X»` line (decision [1339](decisions/1339-t1-burn-down.md)). Open: wrapping per script (TXT-18), a link whose url is followed by two spaces, runs of U+2000-U+200A as blanks, literal tabs in titles |
| TXT-14 | OpenIconic icons `<&name>` | ~33 / 3 | Icon set is MIT-licensed; bundle from its own upstream. | P1 | M5 | Built in every family ([decision 1314](decisions/1314-openiconic-implementation.md), [spec/openiconic.md](spec/openiconic.md), probes `testdata/features/text/TXT-14-*`); open: furniture offsets with icons, unknown-name issue. Icons generated from the Open Iconic SVG upstream by `tools/stdlib/` ([decision 1300](decisions/1300-standard-library-icons-and-scope.md)) |
| TXT-15 | Sprites: `sprite $name […]` definitions and `<$name>` use | 41 / 6 (survey, includes OpenIconic); ~6 definitions | Inline pixel icons. | P2 | M5 | Built in every family ([decision 1315](decisions/1315-sprites-implementation.md); spec [spec/sprites.md](spec/sprites.md), probes `testdata/features/text/TXT-15-*`): `sprite` SVG definitions (inline and multi-line), `jar:archimate/<name>` (61 sprites + 8 aliases bundled, [THIRD-PARTY-NOTICES.md](../THIRD-PARTY-NOTICES.md)), `<$name{scale,color}>` in labels, notes, member rows, activity and state text, stereotype sprites; pixel sprites are reported as unsupported (warning), not drawn |
| TXT-16 | `<img …>` | ~1 | Reads a file or URL; blocked by the sandbox today. Reject with an error. | P2 | M5 | Not started |
| TXT-17 | `<code>`, `<sub>`, `<sup>`, `<plain>` | ~2 | Rare. | P2 | M5 | Not started |
| TXT-18 | Text wrapping (`maxMessageSize`, `wrapWidth`) | ~13 | Changes layout when present. | P1 | M1 | Done in the graph families ([spec/defaults.md](spec/defaults.md) 10, decision [1342](decisions/1342-t1-remaining-implementation.md)): words and single blanks are written one by one under `skinparam wrapWidth` (a stereotype line stays whole, decision [1345](decisions/1345-round-4-review-fixes.md)); probes `TXT-18-wrap-width-graph` with `ours/` snapshots |
| TXT-19 | Escapes: `~` escape character, quoted names, `<<`/`>>` guillemets | — | Parser correctness. | P0 | M1 | Done: one pair of quotes round a `header`/`footer`/`caption` is dropped in every family (`TXT-19-furniture-quotes`, snapshots); `%date(fmt)` reads an injectable clock in UTC (decision [1346](decisions/1346-date-builtin-clock.md)) |
| TXT-20 | Emoji `<:name:>`, LaTeX, AsciiMath | 0 | Not used. | X | — | Won't do |

## 4. Colour and styling

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| STY-01 | Colours: `#RGB`, `#RRGGBB`, `#RRGGBBAA`, named colours, `transparent` | 516 / 99 (named ~330 / 49) | A third of files colour elements inline. | P0 | M1 | In progress (library done in WP-1.3; official output pending) |
| STY-02 | Gradients `#a/#b`, `#a\|#b`, `#a-#b`, `#a\\#b` | ~39 | Emitted as SVG gradients. | P1 | M3 | Not started |
| STY-03 | Inline element style `#back;line:red;line.dashed;text:blue` | ~12 | Small but visible. | P1 | M3 | Not started |
| STY-04 | `skinparam name value` | 871 / 144 | In half of all files. See STY-10 for which parameters. | P0 | M1 | In progress (library done in WP-1.3; official output pending) |
| STY-05 | `skinparam group { … }` blocks | ~282 | The common way to style sequence and class diagrams. | P0 | M1 | In progress (library done in WP-1.3; official output pending) |
| STY-06 | Stereotype-scoped skinparams `BackgroundColor<<x>>` | ~179 | The standard way IG class diagrams colour profiles, extensions and resources differently. | P0 | M3 | Not started |
| STY-07 | `<style>` blocks (CSS-like) | 21 / 13; mindmaps 6 / 4 (M0) | Mostly mindmap and activity. | P1 | M2 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| STY-08 | Default look (colours, fonts, paddings, corner radii) matching the oracle version | all | Without it nothing matches. Captured by black-box measurement, see [plan.md](plan.md) §3.3. | P0 | M1 | In progress (library done in WP-1.3; official output pending) |
| STY-09 | Unknown skinparam is ignored, not an error | — | Authors use old and misspelt names; the oracle tolerates them. | P0 | M1 | In progress (library done in WP-1.3; official output pending) |
| STY-10 | Skinparams in use (M0: 185 distinct names in 855 files; full list with counts by diagram type in [survey/skinparams.csv](survey/skinparams.csv)). Files / repos: `linetype` 255/57 (ortho 180, polyline 80, other 5), `svgDimensionStyle` 183/50, `class*` 218/37 (`classBackgroundColor` 167/34, `classBorderColor` 37/19, `classAttributeIconSize` 33/8), `default*` 138/40 (`defaultFontName` 95/18, `defaultFontSize` 67/18, `defaultFontColor` 41/3, `defaultTextAlignment` 24/15), `sequence*` 115/24 (`sequenceMessageAlign` 44/9), `shadowing` 115/36, `roundCorner` 100/10, `note*` 95/22, `backgroundColor` 83/24, `responseMessageBelowArrow` 66/8, `boxPadding` 57/6, `ranksep` 48/22, `participant*` 46/9, `actor*` 41/17, `hyperlink*` 39/3, `style strictuml` 38/2, `node*` 36/21 (`nodesep` 35/21), `padding` 35/9, `topurl` 31/5, `lifelineStrategy` 30/3, `component*` 30/20 (`componentStyle` 26/17), `package*` 28/17, `rectangle*` 27/20, `noteTextAlignment` 22/4, `dpi` 17/2, `sameClassWidth` 14/3, `usecase*` 14/9, `arrowColor` 13/7 | 855 | This list is the skinparam backlog in priority order. Each one gets a feature case. | P0–P1 | M1–M4 | In progress (the sequence parameters act since WP-1.10) |
| STY-11 | `skinparam monochrome true/reverse` | 4 / 2 (M0) | Changes every colour. | P1 | M5 | Not started |
| STY-12 | `skinparam handwritten true` | 4 / 4 (M0) | Jittered lines. Proposal: ignore with a warning (D8). | P2 | M5 | Not started |
| STY-13 | `skinparam shadowing` on/off | 115 / 36 (M0) | Mostly used to turn shadows off; the current default is already off, so mainly must not error. | P0 | M1 | In progress (library done in WP-1.3; official output pending) |
| STY-14 | `hide` / `show` / `remove` framework | 698 / 116 | Used in 40% of files; per-diagram meanings listed below. | P0 | M1 | Not started |
| STY-15 | Stereotypes `<<x>>` on elements, shown or hidden | 296 / 62 | Drives STY-06. | P0 | M3 | Not started |

## 5. Common diagram furniture

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| COM-01 | `title` (single and multi-line) | 599 / 82 | A third of files. | P0 | M1 | Done (WP-1.6: parsed and placed; validated on DEF-08, DEF-19 h) |
| COM-02 | `header`, `footer` with alignment | 94 / 11 (with caption) | — | P0 | M1 | Done (WP-1.6; sequence and class positions validated on DEF-08) |
| COM-03 | `caption` | ~37 | — | P1 | M1 | Done (WP-1.6; DEF-08 a, c) |
| COM-04 | `legend` with position (`top/bottom`, `left/right/center`) | 172 / 30 (positioned ~142) | Usually holds a Creole table explaining colours. | P0 | M1 | Done (WP-1.6; bottom/centre validated, left/right/top partly assumed, see decision 0013; frame width and bottom trail of a legend corrected in decision 1318) |
| COM-05 | `scale` factor, `scale N width/height`, `scale max N` | 95 / 16 (ratio ~21, constrained ~74) | Sets the SVG size; pages embed at that size. | P0 | M1 | Done (WP-1.6; width/height/factor forms from corpus numbers, box form unverified; the ratio form `scale 2/3` is the factor 2/3, decision 1326); rule measured in [spec/scale.md](spec/scale.md) (decision 1350, cases `COM-09-scale-fit`, `COM-10-scale-forms`): `f = N / X` on the unrounded natural size, `max`, last statement wins, cap 4 for every form; implemented in decision [1356](decisions/1356-scale-fit-implementation.md): the cap, the unrounded natural size for the graph families, the state canvas +5 for a vertical link through a composite's border, and an invalid `scale` statement as a syntax error (state, description, activity, sequence). The eight `scale N width` corpus files still fail T1: they need their layout's natural width within 0.1 % to 5 % of the oracle's, which is layout work (1356); round 3B ([decision 1362](decisions/1362-spec-round-3b.md), [scale.md 10 and 11](spec/scale.md)) derived the natural-width rule (node rounding, margins 15 / 7 / 7 / 5) and the statement forms: it gains at most one of the eight files, the rest need their layout or routing fixed first |
| COM-06 | `skinparam svgDimensionStyle false` (no fixed width/height on the root `<svg>`) | ~199 / 40 | Makes diagrams responsive in the IG page. Heavily used. | P0 | M1 | Done (WP-1.6; corpus roots) |
| COM-07 | `skinparam topurl` (prefix for relative links) | 31 / 5 | Link correctness. | P1 | M1 | Done (WP-1.6; corpus hrefs) |
| COM-08 | `skinparam backgroundColor`, incl. `transparent` | 83 / 18 | — | P0 | M1 | Done (WP-1.6; transparent and default validated on corpus roots) |
| COM-09 | `skinparam dpi` | 17 / 2 | Scales the output. | P1 | M5 | Done for sequence (multiplies `scale`, decision 0050) |
| COM-10 | `left to right direction` / `top to bottom direction` | 97 / 38 | Rotates graph layouts. | P0 | M3 | Not started |
| COM-11 | `mainframe` | 0 | — | P3 | — | Not started: no family draws the frame, so an otherwise empty (styling-only) class block is a blank 10 x 10 image where the oracle draws the frame (ERR-05 probe `t-m-mainframe`, 48 x 70); recorded in decision [1345](decisions/1345-round-4-review-fixes.md) |
| COM-12 | Footer variables `%page%`, `%date%` | ~1 | — | P2 | M5 | Not started |

## 6. Sequence diagrams — 785 files, 139 repos (M1)

Also the only diagram type the FHIR core library generates itself (`ExampleScenarioRenderer`), so it is on the critical path for removing the dependency.

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| SEQ-01 | `participant`, with `as` alias and quoted names | 722 / 110 | Core. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); spanning-message gaps, kind fonts and group fonts per [decision 0070](decisions/0070-sequence-round-3-spacing-and-fonts.md)) |
| SEQ-02 | `actor` | 315 / 54 | Core; also generated by the core library. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-03 | `database` 41/14, `control` 15/6, `entity` 7/4, `boundary` 6/4, `collections` 4/2, `queue` | ~70 | Participant shapes. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-04 | Implicit participants (declared by first use) | most | Core. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-05 | Participant colour, stereotype, `order N` | ~178 colour, 8 stereotype, ~7 order | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-06 | Multi-line participant body `participant X [ … ]` | ~15 | — | P1 | In progress (headings, rules and stripped lines per [decision 0060](decisions/0060-sequence-content-evidence.md); rule height and trailing blanks per [decision 0083](decisions/0083-sequence-geometry-round-3.md)) |
| SEQ-07 | Messages `->`, `-->`, reversed `<-`, `<--` | all (reversed ~184) | Core. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md), spec (docs/spec/sequence.md §17: tab stops 17.9) |
| SEQ-08 | Self messages | ~448 / 90 | Over half of sequence files. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); self messages in frames and after bars per [decision 0083](decisions/0083-sequence-geometry-round-3.md)); round 11 (a self message widens the gap to the next lane by 5 per level of a bar that ended on its lane) per [decision 1357](decisions/1357-sequence-activity-implementation.md) |
| SEQ-09 | Arrow heads: thin `->>`, bidirectional `<->`, half `-\`, `-/`, lost/found `->x`, `->o` | ~20, ~46, ~9, ~25 | — | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); label clearance for double heads per [decision 0083](decisions/0083-sequence-geometry-round-3.md); round 4 fits per [decision 0110](decisions/0110-sequence-round-4-structure-geometry.md)); round 11 (arrow-form label offset 7 / 17, tail markers at a bar, the head decides the direction of `<-o`) per [decision 1357](decisions/1357-sequence-activity-implementation.md) |
| SEQ-10 | Incoming/outgoing `[->`, `->]`, short `?->` | ~1 | — | P2 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 4 fits per [decision 0110](decisions/0110-sequence-round-4-structure-geometry.md)) |
| SEQ-11 | Arrow colour and style `-[#red]>`, `-[bold]>` | ~41 | — | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-12 | `activate` / `deactivate`, nested activations, activation colour | 369 / 65 (colour ~8) | Half of sequence files. Also generated by the core library. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 4 fits per [decision 0110](decisions/0110-sequence-round-4-structure-geometry.md)); round 11 (a destination activation adds 5 to the label-driven gap, direction dependent) per [decision 1357](decisions/1357-sequence-activity-implementation.md) |
| SEQ-13 | Shortcuts `++`, `--`, `**`, `!!` on messages | 16 / 10 (M0): `++` 12, `--` 14, `**` 1, `!!` 0 | Written as `A -> B ++ : text` or `B --> A -- : text`. | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 3 in [decision 0090](decisions/0090-sequence-round-3-lane-h.md)) |
| SEQ-12 | `activate` / `deactivate`, nested activations, activation colour | 369 / 65 (colour ~8) | Half of sequence files. Also generated by the core library. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); bar and gap rules per [decision 0083](decisions/0083-sequence-geometry-round-3.md); round 4 fits per [decision 0110](decisions/0110-sequence-round-4-structure-geometry.md)) |
| SEQ-13 | Shortcuts `++`, `--`, `**`, `!!` on messages | 16 / 10 (M0): `++` 12, `--` 14, `**` 1, `!!` 0 | Written as `A -> B ++ : text` or `B --> A -- : text`. | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-14 | `autoactivate on` | 26 / 5 | — | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-15 | `return` | ~36 / 11 | Needs the activation stack. | P1 | In progress (call stack and open heads per [decision 0060](decisions/0060-sequence-content-evidence.md); a return after every bar was deactivated answers the call ended last, [decision 0090](decisions/0090-sequence-round-3-lane-h.md)) |
| SEQ-16 | `create`, `destroy` | 2 / 1, 3 / 2 | — | P2 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)); round 5 in [decision 0120](decisions/0120-sequence-round-5-lane-k.md); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md), spec (docs/spec/sequence.md §17: create head offset and destroy rows 17.6) |
| SEQ-17 | `autonumber` plain | 283 / 44 | A third of sequence files. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 3 in [decision 0090](decisions/0090-sequence-round-3-lane-h.md)) |
| SEQ-18 | `autonumber` with start, increment, format string; `stop`, `resume`, `inc` | ~100 with arguments; ~14 stop/resume | — | P0 | In progress (multi-level numbers and colour formats in [decision 0030](decisions/0030-sequence-colours-and-numbering.md)) |
| SEQ-19 | Grouping: `alt`/`else`, `opt`, `loop`, `group`, `par`, `break`, `critical`, nested | 314 / 79 (`group` 148, `alt` 121, `loop` 69, `opt` 31, `par` 4) | Also generated by the core library (`group`). | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 4 fits per [decision 0110](decisions/0110-sequence-round-4-structure-geometry.md)); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md), spec (docs/spec/sequence.md §17: multi-line group titles 17.7); round 8 (frame right edge: note text end + 36) per [decision 1335](decisions/1335-sequence-lanes-implementation.md), spec (docs/spec/sequence.md §18.2, §18.3; `note over` several lanes in a frame still open); round 9 (note clamp, frame edges, canvas ceiling, frame header at other fonts) per [decision 1340](decisions/1340-sequence-clamp-implementation.md), spec (docs/spec/sequence.md §19.13); round 11 (empty frames take room, nested ones step by 19) per [decision 1357](decisions/1357-sequence-activity-implementation.md) |
| SEQ-20 | Group header with secondary label `group Title [label]` and links in the title | — | The core library puts a `[[link]]` in group titles. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-21 | Notes `note left/right/over`, multi-line, coloured | 248 / 62 (`over` ~157) | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 4 fits per [decision 0110](decisions/0110-sequence-round-4-structure-geometry.md)); round 5 in [decision 0120](decisions/0120-sequence-round-5-lane-k.md); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md), spec (docs/spec/sequence.md §17: note over wide, indent, comment lines 17.5, 17.10); round 9 (box-relative notes, `note over` several lanes, parallel `&` note rows) per [decision 1340](decisions/1340-sequence-clamp-implementation.md), spec (docs/spec/sequence.md §19.2 to 19.5, 19.8); round 11 (`note left:` / `note right:` without `of`, notes after an `end`, canvas margin from the exact note width) per [decision 1357](decisions/1357-sequence-activity-implementation.md) |
| SEQ-22 | `note across`, `hnote`, `rnote`, notes aligned with `/` | ~5, ~1 | — | P2 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)); round 5 in [decision 0120](decisions/0120-sequence-round-5-lane-k.md) |
| SEQ-23 | `ref over` | ~18 / 3 | — | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)); round 9 (`ref` label baseline +1.37) per [decision 1340](decisions/1340-sequence-clamp-implementation.md), spec (docs/spec/sequence.md §19.7) |
| SEQ-24 | Dividers `== text ==` | ~109 / 34 | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 3 in [decision 0090](decisions/0090-sequence-round-3-lane-h.md)) |
| SEQ-24 | Dividers `== text ==` | ~109 / 34 | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); box width per [decision 0083](decisions/0083-sequence-geometry-round-3.md); frames holding a divider anchored at the first lane per [decision 1344](decisions/1344-rule-based-t2-implementation.md), spec docs/spec/sequence.md §20.1) |
| SEQ-25 | Delays `...`, `... text ...` | ~66 / 23 | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)); round 8 (a delay stretches its frame around the diagram middle) per [decision 1335](decisions/1335-sequence-lanes-implementation.md), spec (docs/spec/sequence.md §18.4) |
| SEQ-26 | Spacing `\|\|\|`, `\|\|45\|\|` | ~49 / 13 | — | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-27 | `box "name" #colour` … `end box` | 93 / 21 | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md), spec (docs/spec/sequence.md §17: nested boxes and title padding 17.5); round 8 (box padding on widened lanes, right note, tallest tail) per [decision 1335](decisions/1335-sequence-lanes-implementation.md), spec (docs/spec/sequence.md §18.5); round 9 (notes next to box members, left-aligned multi-line titles) per [decision 1340](decisions/1340-sequence-clamp-implementation.md), spec (docs/spec/sequence.md §19.5, §19.13); round 10 (BoxPadding gaps) per [decision 1344](decisions/1344-rule-based-t2-implementation.md), spec (docs/spec/sequence.md §20.2); round 11 (nested boxes add nothing outside and share their left edge) per [decision 1357](decisions/1357-sequence-activity-implementation.md) |
| SEQ-28 | `hide footbox` | ~382 | Half of sequence files. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-29 | `hide unlinked` | 0 | — | P3 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-30 | `skinparam responseMessageBelowArrow` | 66 / 7 | Moves labels. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-31 | `skinparam sequenceMessageAlign` (incl. `direction`, `center`) | 43 / 8 (+15 as `…Alignment`) | Moves labels. | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); centred multi-line labels per [decision 0083](decisions/0083-sequence-geometry-round-3.md)) |
| SEQ-32 | `skinparam lifelineStrategy solid/nosolid` | 30 / 3 | — | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-33 | `skinparam boxPadding`, `participantPadding` | 57 / 6, 36 / 5 | Changes widths. | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 3 in [decision 0090](decisions/0090-sequence-round-3-lane-h.md)); round 5 in [decision 0120](decisions/0120-sequence-round-5-lane-k.md); round 8 (banner under a theme) per [decision 1335](decisions/1335-sequence-lanes-implementation.md), spec (docs/spec/sequence.md §18.8) |
| SEQ-34 | `skinparam style strictuml` | 38 / 2 | Changes arrow heads and removes actor footers. | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-35 | `skinparam maxMessageSize` | ~10 | Wraps message labels. | P1 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-36 | `skinparam sequence { … }` block: arrow, lifeline, participant, actor, group colours, fonts, thickness | ~59 / 14 | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md)) |
| SEQ-37 | `skinparam actorStyle awesome/hollow` | 27 / 8 (all types) | Different actor glyph. | P1 | Built (awesome and hollow, [decision 0030](decisions/0030-sequence-colours-and-numbering.md)) |
| SEQ-38 | Links in messages, notes, participants | 124 files | — | P0 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 3 in [decision 0090](decisions/0090-sequence-round-3-lane-h.md)); round 8 (continuation lines of a link in a head) per [decision 1335](decisions/1335-sequence-lanes-implementation.md), spec (docs/spec/sequence.md §18.6) |
| SEQ-39 | `newpage` in a sequence | 1 | — | P2 | In progress (renderer built in WP-1.10; gaps in [decision 0016](decisions/0016-sequence-fit-and-gaps.md); round 3 in [decision 0090](decisions/0090-sequence-round-3-lane-h.md)) |
| SEQ-40 | `!pragma teoz true`: parallel messages `&`, anchors `{start}`/`{end}`, nested boxes | 18 / 4 (anchors ~29, over-matches) | Not a different mode in the oracle: the pragma is a no-op (decision 1322). One engine; `&`, anchors and nested boxes are ordinary syntax. | P1 | In progress (`&` rows share the previous row since [decision 0060](decisions/0060-sequence-content-evidence.md); anchor arrows `{a} <-> {b}` built, [decision 0090](decisions/0090-sequence-round-3-lane-h.md); there is no teoz-only layout: the pragma is a no-op; nested boxes are built in round 7); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md) (an `&` row's bars, crosses and created heads follow its final shaft: decision 1326), spec (docs/spec/sequence.md §17: teoz is a no-op, parallel rows and anchors 17.1, 17.3, 17.4 (decision 1322)) |
| SEQ-41 | Legend, header, footer, caption around a sequence | 12 legend, 50 header/footer | Covered by COM-*. | P0 | In progress (furniture wired in WP-1.10; publisher suite passes); round 7 built per [decision 1323](decisions/1323-sequence-round-7.md), spec (docs/spec/sequence.md §17: legend in a sequence 17.8) |

## 7. Class diagrams — 372 files, 74 repos (M3)

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| CLS-01 | `class`, with alias, quoted name, colour, stereotype, link | 368 / 67 | Core. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-02 | Class body `{ … }` with fields and methods | ~206 | — | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-03 | Members added by `Class : member` | ~132 | — | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-04 | Body separators `--`, `..`, `==`, `__`, with titles | 48 / 25 (M0): `--` 34, `..` 16 (nine of them `...` ellipsis lines), `==` 0, `__` 0; with a title 3 | Only inside `{ }` bodies; `--` lines are most common. | P1 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-05 | Visibility markers `+ - # ~` and `skinparam classAttributeIconSize` | ~64 / 25; 33 / 5 | Icon or plain character. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-06 | `{static}`, `{abstract}`, `{field}`, `{method}` | ~7 | — | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-07 | `abstract`, `interface`, `enum`, `annotation`, `struct`, `entity` | 16/9, 3/3, 2/2, 1, 1, 15/5 | Different header glyph and style. | P1 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-08 | Generics `class X<T>`; `extends` / `implements` keywords | ~4 | — | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-09 | Relations: `--`, `..`, `-->`, `<\|--`, `*--`, `o--`, `--#`, `--x`, `--^`, `--+`, both ends | all (extension ~42, composition ~47, aggregation ~42) | Core. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-10 | Crow's-foot ends `}o`, `\|\|`, `\|{` | 7 / 3 (M0); `entity` declarations 5 / 5 | ER-style diagrams: `\|\|--\|{`, `}\|..\|\|`, `\|\|--o{`. Rare. | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-11 | Relation labels and end labels (multiplicities) `A "1" -- "0..*" B : label` | ~291 / 58 | In most class diagrams; FHIR cardinalities are the point of the diagram. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-12 | Label direction arrows `: label >` | ~21 | — | P1 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-13 | Direction hints `-up->`, `-l->`, `-right->` | 178 / 54 (all graph types) | Authors use these to fix layout; ignoring them rearranges the diagram. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-14 | Hidden relations `-[hidden]-` | 225 / 56 (all graph types; 148 in class) | Same: pure layout control. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-15 | Arrow length `--`, `---`, `-` (rank distance) | ~15 explicit; implicit everywhere | `-` vs `--` decides same-rank or next-rank. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-16 | Arrow colour and style `-[#red,dashed,thickness=2]->` | 80 / 29 (all types) | — | P1 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)); the `class` group form of the arrow skinparams (`skinparam class { ArrowColor ... }`) is read, last written wins ([decision 1333](decisions/1333-class-routing-implementation.md), [spec 11.2](spec/class.md), CLS-16-class-arrow-group) |
| CLS-17 | `hide circle`, `hide empty members/fields/methods`, `hide stereotype`, `hide <<x>> stereotype`, `hide members` | ~244, ~120, ~167, ~219 | In three quarters of class diagrams. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-18 | Custom spot `<< (X,#color) name >>` | ~1 | — | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-19 | `package` (styles: default, `<<Frame>>`, `<<Rectangle>>`, `<<Folder>>`, `<<Node>>`, `<<Cloud>>`, `<<Database>>`), nested | 59 / 19 (styled ~17); `packageStyle` 21 / 11 | Needs cluster layout. | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-20 | `namespace`, `set separator` | 0 | — | P3 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-21 | Notes: `note left of X`, `note "…" as N`, `note on link`, on members | 80 / 24 | — | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-22 | `together { … }` | ~8 / 4 (all types) | Layout control. | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-23 | Links in members and on classes | 175 files; in-body ~53 | — | P0 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)); a class-level link is split into one `a` per glyph member run ([decision 1333](decisions/1333-class-routing-implementation.md), [spec 7.1](spec/class.md), CLS-23-class-link-anchors, 5 corpus files); the member-link split (probe g) is open |
| CLS-24 | Lollipop interfaces `()-`, association classes `(A, B) .. C`, qualified associations `[q]` | ~6; — | — | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-25 | `skinparam linetype ortho` / `polyline` | ~205, ~97 | Changes every edge in the diagram. Needs its own routing. | P0 | In progress (WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-26 | `skinparam nodesep`, `ranksep` | 35 / 19, 50 / 20 | Spacing. | P0 | In progress (WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-27 | `skinparam sameClassWidth`, `minClassWidth` | 16 / 3 | — | P1 | In progress (WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |
| CLS-28 | `skinparam class { … }` and stereotype variants | 197 / 35; block `BackgroundColor` 163 / 26 | See STY-06. | P0 | In progress (WP-3.8, [decision 0700](decisions/0700-class-renderer.md)); `classAttributeFont*` also drives the class name and stereotype, last writer wins ([decision 1333](decisions/1333-class-routing-implementation.md), [spec 11.1](spec/class.md), CLS-28-class-font-routing and CLS-28-class-font-order-matrix); open: `<style>` against skinparam by position, generic `<T>` font |
| CLS-29 | `diamond`, `circle` elements; n-ary associations | 2 / 1, 2 / 1 | — | P2 | In progress (parsed in WP-3.7, [decision 0600](decisions/0600-class-parser-and-model.md); drawn through the layered engine in WP-3.8, [decision 0700](decisions/0700-class-renderer.md)) |

## 8. Object diagrams — 94 files, 18 repos (M3)

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| OBJ-01 | `object` with fields (`{ … }` and `Obj : field = value`) | 83 / 15 | Core. | P0 | Done (parsed and drawn, [decision 1000](decisions/1000-object-parser-and-model.md), [decision 1010](decisions/1010-object-renderer.md)) |
| OBJ-02 | `map` tables with `key => value` rows | 36 / 4 | A third of object diagrams. | P1 | Done (parsed and drawn, [decision 1000](decisions/1000-object-parser-and-model.md), [decision 1010](decisions/1010-object-renderer.md)) |
| OBJ-03 | Links from a map row `key *-> Other` | ~48 (with OBJ-02) | Edges that start at a row, not at the box. | P1 | In progress: boxes and links drawn, rows do not yet anchor edges (parsed and drawn, [decision 1000](decisions/1000-object-parser-and-model.md), [decision 1010](decisions/1010-object-renderer.md)) |
| OBJ-04 | Relations, hints, hidden edges (same as class) | hints 41, colours 40 | Shared with CLS. | P0 | Done (parsed and drawn, [decision 1000](decisions/1000-object-parser-and-model.md), [decision 1010](decisions/1010-object-renderer.md)) |
| OBJ-05 | Icons in object text `<&icon>` | 27 files | See TXT-14. | P1 | Built (see TXT-14; 27 corpus files at T1) |

## 9. Component, deployment and use-case diagrams — 283 files (M4)

One element model and one layout for all three: boxes of different shapes, nested containers, edges.

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| CMP-01 | `agent` | 117 / 43 | The most-used element here. | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-02 | `rectangle` (also as container) | 85 / 36 | — | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-03 | `component` and `[Name]` shorthand; `skinparam componentStyle` (`uml1`, `uml2`, `rectangle`) | 25 / 17, shorthand within ~80; 21 / 14 | — | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-04 | `package`, `node`, `cloud`, `folder`, `frame`, `database`, `card`, `storage`, `artifact`, `file`, `collections`, `queue`, `stack`, `hexagon`, `person`, `label` | package 36/21, node 22/12, cloud 17/13, card 14/5, storage 9/3, database 8/7, artifact 8/5, file 5/3, others ≤3 | Each has its own outline. | P0–P2 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-05 | Nested containers, any depth | ~62 | Needs compound-graph layout. The hardest layout feature. | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-06 | `actor` and `:Name:` shorthand; `actorStyle` | 30 / 13; 27 / 8 | — | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-07 | `usecase` and `(Name)` shorthand | 37 / 12 | — | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-08 | `interface` and `()` shorthand | 3 / 3, ~6 | — | P2 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-09 | `port`, `portin`, `portout` | ~2 / 2 | — | P2 | Drawn for plain description diagrams (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)). **Label side, left to right (2026-12-04):** the first ceil(n/2) labels above, the rest below, one port below (graph-layout.md 19.7, `CMP-09-port-label-side-lr`). **Class-mixed (2026-12-04, [decision 1358](decisions/1358-graph-t1-residue-and-i10.md)):** the ports of a bodied component in an `allowmixing` diagram are drawn (cluster with title, 12 x 12 squares, label above/below by vertical position); the two `HL7Austria` `interaction_overview` files pass T1. **Gap:** the geometry (rank gaps to the ports, TB ports) is approximate, `CMP-09-port-class-mixing` and `CMP-09-port-label-side-lr` pass T0 and fail T2, `ELGA-e-Medikation` loses T2 (R-C1); `DescriptionSuiteTest` keeps that gap explicit (decision [1345](decisions/1345-round-4-review-fixes.md)) |
| CMP-10 | Edges: `-->`, `..>`, `--`, `-(0)-`, labels, direction hints, hidden, length, colour/style | hints 75 + 7, hidden 41, styling 20 | Shared with CLS-09…16. | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-11 | Edges to and from containers | — | Clipped at the container border. | P1 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-12 | `left to right direction` | 38 + 23 | Nearly every use-case diagram. | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-13 | Notes | 20 + 4 | — | P1 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-14 | `together { … }` | 8 / 4 | — | P2 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-15 | Sprites and icons inside elements | 6 definitions | See TXT-15. | P2 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248 after the sprite work: stereotype sprites, `#Business` colour, [decision 1315](decisions/1315-sprites-implementation.md), open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |
| CMP-16 | ArchiMate elements (`archimate #color "x" <<type>>`) | ~8 / 2 | The library macros (`Business_Event(...)` and the rest) now expand through the bundled library ([decision 1324](decisions/1324-stdlib-implementation.md)); `overall-process` and `Functionaliteiten` pass T0. T1 (decision [1339](decisions/1339-t1-burn-down.md)): a stereotype the library knows is replaced by the icon and keeps its row (corpus Functionaliteiten passes T1). Decision [1342](decisions/1342-t1-remaining-implementation.md) applies the library's minimum width and link font and draws the icon. Open: CMP-16/i (a grouping nested in a library group, one T1 difference), CMP-16/c (canvas ratio, T2); the `@-->>`, `--\\` and tilde arrow words. | P2 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md); the `#Business` colour name added in [1315](decisions/1315-sprites-implementation.md)) |
| CMP-17 | `skinparam rectangle/component/usecase/agent { … }`, `roundCorner` | 32/18, —, 14/6, —; 100/10 | — | P0 | Drawn (WP-4.5/4.2, [decision 0810](decisions/0810-description-renderer.md), [0811](decisions/0811-description-dispatch-and-shared-drawing.md); corpus T0 243 / T1 215 / T2 190 of 248, open causes in [0812](decisions/0812-description-conformance-and-open-causes.md)) |

## 10. State diagrams — 14 files, 16 repos (M4)

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| STA-01 | `state`, with alias and description lines `State : text` | 14 / 11 | Core. | P1 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |
| STA-02 | Start and end `[*]` | ~13 | — | P1 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |
| STA-03 | Transitions with labels, direction hints | hints 3 | — | P1 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |
| STA-04 | Composite states `state X { … }` | ~6 | Shares CMP-05. | P2 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |
| STA-05 | `<<choice>>`, `<<fork>>`, `<<join>>`, `<<end>>`, history | ~4 | — | P2 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |
| STA-06 | Concurrent regions `--`, `\|\|` | 0 (M0) | Not used in any of the 15 state diagrams. | P3 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |
| STA-07 | Notes, `hide empty description` | 2, ~4 | — | P2 | In progress (parser, model and drawing done, decisions 0900, 0910; exact geometry open) |

## 11. Activity diagrams, new syntax — 50 files, 29 repos (M2)

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| ACT-01 | Actions `:text;` single and multi-line, coloured `#color:text;` | all; colour 13 | Core. | P0 | In progress |
| ACT-02 | `start`, `stop`, `end` | 35 / 18, 34 / 18 | Core. | P0 | In progress |
| ACT-03 | `if (…) then (yes) … else (no) … endif`, `elseif` | 25 / 16; `elseif` 2 | Half of activity files. | P0 | In progress (decisions 0330, 0340; nested then-branch else lane and `elseif` lane distances per [decision 1344](decisions/1344-rule-based-t2-implementation.md), spec activity 16d; nested `if` in an `else` branch not fitted) |
| ACT-04 | `switch` / `case` | 4 / 2 | — | P2 | In progress |
| ACT-05 | `repeat` … `repeat while`, `backward` | 6 / 3 | — | P2 | In progress |
| ACT-06 | `while` … `endwhile` | 2 / 1 | — | P2 | In progress |
| ACT-07 | `fork` / `fork again` / `end fork`; `split` | 5 / 2, 2 / 2 | — | P2 | In progress |
| ACT-08 | Swimlanes `\|Name\|`, coloured | 6 (the survey's 97 is mostly Creole tables) | Changes the whole layout when present. | P2 | In progress |
| ACT-09 | `partition`, `group`, `package`, `rectangle` blocks | 6 / 3 | — | P2 | In progress |
| ACT-10 | Arrows `->`, `-> label;`, `-[#color,dashed]->` | styling 4 | — | P1 | In progress |
| ACT-11 | `detach`, `kill` | 7 / 3, 1 | — | P2 | In progress |
| ACT-12 | Notes `note left/right`, `floating note` | 9 / 6; floating ~5 | Canvas, gaps and column rules of decision 0330. | P2 | In progress |
| ACT-13 | SDL end shapes `\|`, `<`, `>`, `/`, `]`, `}` | 2 / 1 (M0) | One repository (`IHE/ITI.Finance`); one of its two files is an oracle syntax error, so one usable case. | P2 | In progress |
| ACT-14 | `label` / `goto`, connectors `(A)` | 3 / 2; 0 | A `label` opening a branch costs 35 (decision 0330); `goto` back edges unbuilt. | P2 | In progress |
| ACT-15 | `<style>` and `skinparam activity*` (`ActivityDiamondBackgroundColor` 14 / 2) | 5; 14 | Own minimal `<style>` reader in `ActStyle` (single-line rules, `.class`, diagram background, `element` HorizontalAlignment/MinimumWidth); `skinparam Padding`; `shadowing` on start, actions and stop; `conditionEndStyle hline`; `!theme plain` built in; decisions 0321, 0322, 0330, 0340. | P1 | In progress |
| ACT-16 | Title, links, Creole in actions | 19, 6, 9 | Shared. `title:` form, legend look, `scale` cap, title/legend furniture offsets (decision 0330) done; `<&icon>` and tables unbuilt (not in the corpus). | P0 | In progress |

## 12. Activity diagrams, old syntax — 8 files, 5 repos (M4)

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| ACO-01 | `(*) --> "Activity"`, named activities, `as` | 8 / 5 | A plain graph; reuses the graph engine. | P2 | In progress (parser, model and drawing done, decisions 0901, 0911; exact geometry open) |
| ACO-02 | Branches `if "…" then … else … endif`, labels `-->[label]` | 1 | — | P2 | In progress (parser, model and drawing done, decisions 0901, 0911; exact geometry open) |
| ACO-03 | Direction hints `-down->`, `-right->` | 5 | — | P2 | In progress (parser, model and drawing done, decisions 0901, 0911; exact geometry open) |
| ACO-04 | Synchronisation bars `=== B1 ===`, partitions | bars 0; `partition` 4 / 2 (M0) | Counted over the 20 activity files that use no `start`. | P2 | In progress (parser, model and drawing done, decisions 0901, 0911; exact geometry open) |

## 13. Mindmap, WBS, JSON, YAML (M2)

| ID | Feature | Evidence | Why it is needed | Pri | Status |
|---|---|---|---|---|---|
| MM-01 | `*` / `**` / `***` hierarchy | 91 / 35 | Core. | P0 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-02 | `+` / `-` hierarchy (branches on right and left) | 11 / 8 (M0): `+` 8, `-` 8; 3 mix them with `*` | Decides which side a branch is on. | P1 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-03 | Indentation (markdown-style) hierarchy | 1 (M0) | — | P2 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-04 | `left side` / `right side` switch; `left to right`, `top to bottom` direction | 0 (M0) | Not used. Default layout only. | P3 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-05 | Boxless nodes `*_` | 34 / 13 (M0) | — | P1 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-06 | Node colour `*[#color]` | 15 (M0) | — | P1 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-07 | Multi-line nodes `*: … ;` | 0 | — | P3 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-08 | Links and Creole in nodes | 40, 13 | Nearly half of mindmaps link out. | P0 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-09 | `<style>` with `mindmapDiagram { node, :depth(n), .class }` and `<<class>>` on nodes | 6; ~3 | — | P2 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| MM-10 | `skinparam` on mindmaps | 37 files (M0): `topurl` 31, `svgDimensionStyle` 5, `monochrome` 1, `shadowing` 1 | `topurl` is the link prefix; the others are page-level. No mindmap-specific skinparam (`mindmap*`, `node*`) is used. | P1 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| WBS-01 | `@startwbs` tree (shares the mindmap parser; different layout) | 1 | Cheap once MM exists. | P2 | In progress (WP-2.2 to 2.4, [decision 0200](decisions/0200-style-blocks-trees-and-wbs.md)) |
| JSN-01 | `@startjson` rendering of objects, arrays, nesting | 4 / 3 | Small, self-contained. | P2 | Done (WP-2.7: all 26 probes pass T0 to T2, corpus JSON files T0 and T1 100%; one large nested file is placed 45 px off, see [decision 0400](decisions/0400-data-diagrams.md)) |
| JSN-02 | `@startyaml` | 1 | Needs a small YAML subset parser. | P2 | Done (WP-2.7: all 20 probes pass T0 to T2, the corpus file passes; subset in [decision 0400](decisions/0400-data-diagrams.md)) |
| JSN-03 | `#highlight` in JSON | — | — | P3 | Done (WP-2.7: one row highlight per path; the corpus resource examples match T1) |

## 14. Graph layout engine (M3–M4)

Shared by class, object, component, deployment, use-case, state and old-activity diagrams: about 800 files, 46% of the corpus. No diagram of these types can be drawn without it.

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| LAY-01 | Layered layout: cycle removal, ranking, crossing reduction, coordinate assignment | ~800 files | Core. | P0 | M3 | In progress |
| LAY-02 | Rank constraints from arrow length (`-` same rank, `--` next, `---` two) | all | Authors rely on this. | P0 | M3 | In progress |
| LAY-03 | Direction hints (`up`, `down`, `left`, `right`) reverse or flatten an edge | 178 / 54 | See CLS-13. | P0 | M3 | In progress |
| LAY-04 | Hidden edges take part in layout but are not drawn | 225 / 56 | See CLS-14. | P0 | M3 | In progress |
| LAY-05 | `left to right direction` | 97 / 38 | — | P0 | M3 | In progress |
| LAY-06 | Edge labels and end labels placed without overlap | ~291 | — | P0 | M3 | In progress |
| LAY-07 | Curved edge routing (default) | default | — | P0 | M3 | In progress |
| LAY-08 | Polyline routing | 80 / 25 (M0): 66 class/object, 14 component | — | P0 | M3 | In progress |
| LAY-09 | Orthogonal routing | 180 / 42 (M0): 148 class/object (122 class, 11 object by the survey's label), 25 component/use case, 2 state; 5 sequence files set it to no effect | Mainly class diagrams, so it is on the M3 critical path, not M4. | P0 | M3 | In progress |
| LAY-10 | Clusters (containers), nested, with edges crossing borders | ~62 nested; packages 95+ | — | P0 | M4 | In progress |
| LAY-11 | `nodesep`, `ranksep` | 35 / 19, 50 / 20 | — | P0 | M3 | In progress |
| LAY-12 | Self loops, multi-edges | — | Correctness. | P1 | M3 | In progress |
| LAY-13 | `together` groups | 8 / 4 | — | P2 | M4 | In progress |
| LAY-14 | Notes attached to nodes and edges | 100+ | — | P0 | M3 | In progress |
| LAY-15 | Ports and row-anchored edges (map rows, component ports) | ~50 | — | P1 | M4 | Spec |
| LAY-16 | Deterministic output: same input, same coordinates, on every platform | — | The publisher's builds are compared run to run. | P0 | M3 | In progress |
| LAY-17 | Bounded time and memory on large or hostile graphs | — | Untrusted input; one diagram must not stall a build. | P0 | M3 | In progress |
| LAY-18 | Same-rank constraints as soft flat edges: hub conflicts (lowest-rank partner wins), median-rounded-up ties | 81 of 162 failing graph T2 files (M5) | Authors rely on `-` and `<|.` with hidden chains (graph-layout.md 16.1). | P0 | M5 | Done, bar the LAY-18 q/y/z/zc/k probes ([decision 1325](decisions/1325-same-rank-engine.md)) |
| LAY-19 | Order inside a rank: node creation order, then crossing removal only | all graph files | Decides which nodes line up; was mis-specified as edge order (16.5). | P0 | M5 | Done, bar the LAY-18 q/y/z/zc/k probes ([decision 1325](decisions/1325-same-rank-engine.md)) |
| LAY-20 | Vertical alignment: parents over one child, long edges straight | all graph files | Centre-x equality is what the comparator measures on 273 files (16.7). | P0 | M5 | Done, bar the LAY-18 q/y/z/zc/k probes ([decision 1325](decisions/1325-same-rank-engine.md)) |
| LAY-21 | One rank grid across containers: flat edges and left/right hints between packages | 26 failing files (M5) | Actors and use cases in two packages (16.6). | P0 | M5 | Done, bar the LAY-18 q/y/z/zc/k probes ([decision 1325](decisions/1325-same-rank-engine.md)) |
| LAY-22 | Parallel edges between one pair collapse (flat wins, else longest); `[norank]` has no effect | 26 HL7-cz files (M5) | Hidden-edge families put all nodes on one row (16.3). | P0 | M5 | Done, bar the LAY-18 q/y/z/zc/k probes ([decision 1325](decisions/1325-same-rank-engine.md)) |
| LAY-23 | Side notes among siblings: order, hint blocks, gap 18.4 (`note left/right of X`) | 100+ files (M5 T2 note group) | Notes beside a node decide the rank order (graph-layout.md 17.2, 17.3). | P0 | M5 | Done for the order and the invariants: notes are hint edges to a new node, page sides in LTR ([decision 1334](decisions/1334-note-placement-implementation.md)); a few positions are 1 to 4 px off |
| LAY-24 | Top and bottom notes: adjacent rank, centring, order | as LAY-23 | Graph-layout.md 17.2. | P0 | M5 | Done for the order and the invariants (decision 1334); a few positions are 1 to 4 px off |
| LAY-25 | Floating notes (`note as N`, `N .. X`, `-`, `-->`, hints, two links) | 6 uzinfocom files | Rank above or beside the target, pointer or two dashed links (17.1, 17.5). | P0 | M5 | In progress: same engine as LAY-23; the 6 uzinfocom files still wait for the crossing tie-break (decision 1334) |
| LAY-26 | `note on link`: right of the edge, rank gap 71, flat edge, labelled edge | 100+ files | Graph-layout.md 17.7. | P1 | M5 | Done for class, description and state: edge+5, whole-pixel box, stacked label, canvas margin +7 (decision 1334) |
| LAY-27 | Notes and containers: inside, outside, on a package | ~15 files | Graph-layout.md 17.9. | P1 | M5 | In progress: an outside note stays outside its cluster (class); cluster rank sharing and `left of` a package open (decision 1334) |
| LAY-28 | Note attached to the last declared element (`note right` with no target) | many | Same rules as LAY-23 with the implicit target. | P0 | M5 | Done with LAY-23 (decision 1334) |
| LAY-29 | Notes in description, state, object and old-style activity diagrams | ~30 files | Same rank rules as class; per-family differences measured. | P1 | M5 | In progress: same rules in the other families, a few positions off (decision 1334) |
| LAY-30 | Unlinked nodes: a run of consecutive unlinked nodes is one component ordered by first creation | all graph files with unlinked nodes | Rule of 17.10, built in `LevelLayout`. | P0 | M5 | Done (decision 1334) |
| LAY-31 | Crossing removal controls (plain node versus note, X cross, fans) | as LAY-19 | Where the oracle moves the last node instead of reordering the lower rank (17.8). | P1 | M5 | Rule unexplained; an up-first sweep matches the probes but costs corpus T2 files (decision 1334) |
| LAY-32 | Order within a rank: exhaustive 2 x 2 graphs and random 3-rank and wide graphs | graph files with crossings | Breadth-first initial order plus an up-first sweep explains the 96 exhaustive blocks and about 85 % of the random ones, not the corpus (graph-layout.md 19.3). | P1 | M5 | Spec; partial, tie-break not derivable (decision 1352; probes `LAY-32` to `LAY-34`, in `common/` until `ours/` exists) |
| LAY-35 | Clusters rank globally: cross-cluster edges, gap 51 above a cluster's rank, cluster order, second outside anchor | 42 clustered failing files | R-C1 to R-C4 of graph-layout.md 19.2. | P0 | M5 | R-C1 rank grid, R-C2 gap and R-C3 order done ([1359](decisions/1359-graph-clusters-implementation.md)); the order inside and beside a cluster (R-C4 side, 19.3) remains |
| CMP-20 | Anonymous groups: `rectangle { }` is `..N`, two ids per group | `using-rules` | graph-layout.md 19.6. | P2 | M5 | Done (decision [1358](decisions/1358-graph-t1-residue-and-i10.md)): probes a, c, d exact; `using-rules` passes T1 |

**Engine status (WP-3.2, 3.3, 3.4, 3.6, 2026-12-02).** `org.hl7.fhir.uml.layout` implements the rows marked *In progress*
behind `LayoutEngine` (decision [0500](decisions/0500-layered-layout-engine.md)): ranking with lengths, hints, hidden
edges and same-rank constraints, LR, labels and end labels, spline routing (LAY-07; LAY-08/09 need nothing more because
`linetype` has no effect, graph-layout.md 11.3), nested clusters, `nodesep`/`ranksep`, self loops and multi-edges,
notes, determinism and a time budget. `together` (LAY-13) needs no layout feature. A row becomes *Done* when the class
renderer (WP-3.8) draws through the engine and the feature cases and corpus scorecard pass. LAY-15 (ports, row anchors)
is not built. **M5 (2026-12-03):** LAY-18 to LAY-22 are specified in graph-layout.md section 16 with probes under
`testdata/features/layout/`; the engine does not match them yet (decision [1320](decisions/1320-same-rank-spec.md)). **Notes (2026-12-03):** LAY-23 to LAY-31 (note placement, floating notes, note on link, notes and containers, unlinked-node order, crossing controls) are specified in graph-layout.md section 17 (decision [1331](decisions/1331-note-placement-spec.md)); the engine matches the note probes (LAY-23 to LAY-31 are off `LayoutFidelityTest.PENDING`) except the crossing controls and the container cases listed in decision [1334](decisions/1334-note-placement-implementation.md).

## 15. SVG output

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| OUT-01 | SVG 1.1 output, UTF-8, no embedded source or metadata | all | The publisher writes it into `_includes` and pages inline it. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| OUT-02 | Safe to inline in HTML: no XML declaration problems, no DOCTYPE, ids unique per image | all | Several diagrams are inlined on one page; duplicate ids break gradients and filters. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| OUT-03 | Links as `<a href target title>` | 458 / 75 | See TXT-03. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| OUT-04 | Text as real `<text>` (searchable, selectable), with measured length | all | Accessibility and search; also how the reference output behaves. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| OUT-05 | Root sizing: `width`/`height`/`viewBox`/`style`, honouring COM-05 and COM-06 | all | — | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| OUT-06 | Byte-stable output: fixed number formatting, ordering, ids | — | Lets the publisher skip unchanged files and makes regression tests possible. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| OUT-07 | Gradients, shadows (filter), dashed and dotted strokes, rounded corners | ~39, few, common, 100 | — | P1 | M3 | Not started |
| OUT-08 | Structural markers in the SVG (element kind and name on groups) | — | Makes automated comparison and later tooling possible. Kept compatible with the reference output where that is observable. | P1 | M1 | Partly (WP-1.5: `Markers` in the display list and writer; emitted per diagram family later) |
| OUT-09 | PNG and other formats | 0 | The publisher only produces SVG. | X | — | Won't do |

## 16. Library API, errors and security

| ID | Feature | Evidence | Why it is needed | Pri | MS | Status |
|---|---|---|---|---|---|---|
| API-01 | Java 17 library, no runtime dependencies beyond the JDK, MIT-licensed | — | Must drop into `fhir-ig-publisher` and `org.hl7.fhir.core`, both Java 17 and Apache-2.0. MIT is compatible with both. | P0 | M0 | Done (WP-1.11: no runtime dependencies; MIT) |
| API-02 | Render source text to a list of named SVG images plus a list of issues | — | Replaces `SourceStringReader` use in `ImageSourceRenderer` (publisher) and `ExampleScenarioRenderer` (core, two copies). | P0 | M1 | Done for sequence diagrams (WP-1.11: `UmlRenderer.render`); other kinds give a "not yet supported" error issue |
| API-03 | Include-resolver interface supplied by the caller | — | Keeps the publisher's folder confinement. The library never opens a file itself. | P0 | M1 | Done (WP-1.11: wired through the pipeline; URLs never reach the resolver) |
| API-04 | Thread-safe, no global state, no system properties | — | The current code has to set a global security property before anything else runs; the replacement should not need that. | P0 | M1 | Done (WP-1.11: `JdkTextMeasurer` no longer sets `java.awt.headless`; parallel-render test) |
| API-05 | Nothing written to stdout or stderr | — | The current code has to redirect both to silence the renderer. | P0 | M1 | Done (WP-1.11: stdout/stderr capture test) |
| API-06 | Command-line runner | — | For authors and for the conformance harness. | P1 | M1 | Done (WP-1.11: `render <file...> [-o dir]`) |
| ERR-01 | Syntax errors reported with file and line, no image produced | ~40–105 corpus files fail today | The publisher turns each into a build error on the right line of the right file. | P0 | M1 | Done for sequence diagrams (WP-1.11); WP-5.7: every oracle-rejected corpus file is rejected by us, all 41 scored at T0 (`ErrorSuite`, decision 1328 step A), and the first error line equals the oracle's on all 23 error files (`ErrorSuiteTest`; part of T0 since [decision 1353](decisions/1353-comparator-t0-exceptions.md)) ([spec](spec/errors.md), [decision 1332](decisions/1332-error-parity-implementation.md); cases `ERR-01-*`) |
| ERR-02 | Errors inside included files reported against the including diagram with "at line N of file" | — | Existing behaviour. | P0 | M1 | Done (WP-1.11) |
| ERR-03 | Warnings for accepted-but-ignored features | — | New capability: tells authors what was not honoured (D8). | P1 | M1 | Not started |
| ERR-04 | Any internal failure becomes an issue, never an exception that stops the build | — | Existing behaviour. | P0 | M1 | Done (WP-1.11: includes `StackOverflowError` and `OutOfMemoryError`; tests) |
| ERR-05 | Block outcomes: no `@startuml`, no `@enduml`, stray `@enduml`, empty block, text outside, `@start` inside a block | 18 corpus `no-diagram` files | A file with no complete block gives no image and no issue; an empty block gives an empty image. [spec](spec/errors.md) section 3 | P0 | M5 | Done: a `@startuml` inside an open block is ignored, an unknown `@startfoo` kind is an error at line 0 (decision 1332); cases `ERR-05-*` |
| ERR-06 | Several blocks in one file: a failing block does not stop the others, its name is still used, each failing block has its own error | — | The good images must still be produced and named as before. | P0 | M5 | Done; cases `ERR-06-*` |
| ERR-07 | Preprocessor errors and their lines: URL include, missing include or part, unknown statement, `!endif` without `!if`, C4 include | 14 corpus URL-include files, 5 theme files | The line is the include line. A C4 include is not an error in the oracle, so the first error after it is the one reported. | P0 | M5 | Done, with one accepted difference: a C4 include is an error for us where the oracle renders (`ERR-07-c4-include-only`; decision 1300). An unsupported library's error is reported after the later preprocessor errors, so `api-logical-overview` reports line 26 like the oracle (decision 1332); cases `ERR-07-*`, [decision 1328](decisions/1328-error-parity-spec.md) |
| ERR-09 | Unterminated constructs: error at the opening line (note, title, legend, header, ref, `skinparam {`, action without `;`), or accepted (alt, loop, group, box, if, while, package, namespace, state, rectangle, partition) | 4 corpus syntax-error files | Authors' commonest mistakes; the line must be where the construct opened. | P1 | M5 | Done, including unclosed or one-line class, object, enum and interface bodies (error at the opening `{`, decision 1332); cases `ERR-09-*` |
| ERR-10 | `skinparam` with a name and no value, or a namespace alone, is an error at that line | — | Probe only. | P2 | M5 | Done in every family that reads skinparams (decision 1332); cases `ERR-10-*` |
| ERR-11 | Use-case forms with an unbalanced `(` are errors | — | Probe only. | P2 | M5 | Done (decision 1332); cases `ERR-11-*` |
| ERR-12 | Block kinds: an unknown `@start<kind>` is an error at line 0; a recognised kind we do not render reports its start line; the list of recognised kinds has a source per entry | — | Probe and plantuml.com pages only. | P2 | M5 | Spec done, 18 cases `ERR-12-*` ([decision 1336](decisions/1336-start-kind-provenance.md)); `KNOWN_KINDS` follows the spec list (decision 1336) |
| SEC-01 | No file, network, process or reflection access from diagram content | 11+ files try URL includes | IG content is untrusted and built on shared infrastructure. | P0 | M1 | Done (WP-1.11: URL include tests; the library does no I/O) |
| SEC-02 | Resource limits: input size, element count, include depth, layout time | — | Same reason. | P0 | M1 | Done for sequence diagrams (WP-1.11: whole-source layout budget; hostile-input tests); round 4 (decision [1345](decisions/1345-round-4-review-fixes.md)): the class scene (association numbering, hide/show, box and text building) checks the layout budget and reports an error, the sprite work limit also counts the automatic ArchiMate icons, hide/show targets, the description element index and sequence boxes are looked up in constant time, wrapped text is measured in linear time, and the dpi factor stays inside the side cap; WP-7.1/7.2 round 2 (decision [1347](decisions/1347-fuzzing-and-timing-round-2.md)): the state and legacy activity renderers are fuzzed and given hostile inputs (about 1.6 million fuzz inputs, about 400 hostile cases), the routing grid no longer fills cell by cell with huge boxes, unpaired surrogates are no longer laid out one by one, sequence boxes nest at most `maxNestingDepth` levels, and a pseudo state with a body and a zero `ref` font size no longer end as internal errors |
| SEC-03 | Link sanitising: `javascript:` and similar schemes not emitted as `href` | — | SVG is inlined into published pages. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |
| SEC-04 | Text and attribute escaping in SVG | — | Same reason. | P0 | M1 | Done (WP-1.5: display list + writer; pipeline wiring in WP-1.6/1.10) |

## 17. Out of scope

| Feature | Evidence | Why not |
|---|---|---|
| Ditaa, ELK layout, external Graphviz | 0 | Not used anywhere. `!pragma layout smetana` is accepted and ignored. |
| Gantt, timing, network (nwdiag), EBNF, regex, chronology, Chen ER, git, board, files, math, LaTeX | 0 | Not used anywhere. |
| Salt wireframes | 1 file | One file does not justify a separate layout system. Reported as an unsupported-diagram error. Revisit if usage grows. |
| PNG, PDF, EPS, ASCII-art output | 0 | The publisher only produces SVG. |
| Emoji, LaTeX and AsciiMath in text | 0 | Not used. |
| `<img>` and URL includes actually fetching content | ~25 files | Blocked today on purpose; they stay blocked and produce the same kind of error. |
| Coordinate-identical graph layouts | — | Would require reproducing the reference layout algorithm exactly, which cannot be done without its source. See [plan.md](plan.md) §5. |
| Standard library (C4, Material, ArchiMate, AWS, …) | ~12 files / 4 repos | Decided (D6, decisions 1300, 1348): `archimate` and `material` are in 1.0 ([decision 1324](decisions/1324-stdlib-implementation.md), [1355](decisions/1355-material-implementation.md)); `C4` and the other libraries get a clear error. |

## 18. Items settled in M0

Every open question from the first draft was answered by the corpus triage (WP-0.5); the answers are in the rows above (marked **(M0)**) and in [decisions/0002-corpus-triage.md](decisions/0002-corpus-triage.md). Nothing remains to confirm.

| Question | Answer | Where |
|---|---|---|
| Real counts: sequence shortcuts, class body separators, crow's-foot, state regions, SDL shapes, mindmap `+`/`-`, Creole tree | 16, 48, 7, 0, 2, 11, 65 files | SEQ-13, CLS-04, CLS-10, STA-06, ACT-13, MM-02, TXT-11 |
| What the 26 "unknown" files are | 12 sequence, 9 component / use case, 3 old-syntax activity, 2 empty or fragment | Summary table; decision 0002 |
| Skinparams on mindmaps | `topurl` 31, `svgDimensionStyle` 5, `monochrome` 1, `shadowing` 1 | MM-10 |
| Full skinparam list | 185 names | STY-10; [survey/skinparams.csv](survey/skinparams.csv) |
| `linetype ortho`: class or component? | Class and object (148 of 180 files) | LAY-09 (stays on M3) |
| Oracle failures with includes expanded as the publisher does | 41 of 1,700 files: 23 errors, 18 no-diagram | Decision 0002 |
