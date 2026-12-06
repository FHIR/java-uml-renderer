# Clean-room disclosures and provenance

Part of the [hand-over package](README.md). Base commit `f0d703f334ded415a276f2106b352b9cdbe064cd` (refreshed from `9d67f7c1` by
[decision 1409](../decisions/1409-m7-hardening-round-status.md), with no change to the disclosures, and from `5dc0b0dd` by
[decision 1426](../decisions/1426-owner-answers-pass-summary.md) for the owners' answers of
[decision 1414](../decisions/1414-owner-answers-after-m7.md): error texts (§4), the drawn notices (§4), the crash
report (§5), the class names (§1.3) and the kind and library lists (§1.1, §1.2)).

This page lists every clean-room disclosure and provenance statement found in the repository, each with a pointer and
a plain-language summary of what may need the owners' attention. "Disclosure" here means a place where the record says
that something came close to a forbidden input, came from somewhere other than our own probes and design, or
reproduces the reference tool's output on purpose. The list was built by reading the records named in the brief for
this package and then searching `docs/decisions/`, `docs/spec/`, code comments, `tools/` and commit messages for the
terms in [§8](#8-how-this-list-was-found).

"The oracle" is PlantUML run as a separate process ([plan §3.3](../plan.md#33-oracle)); "observed" means read from its
output, which plan §2 allows (allowed input 2).

## 0. What this package cannot establish

- **It cannot prove the absence of recall.** A model that saw PlantUML source in training could reproduce a structure,
  a constant or a special case without anyone, including the model, knowing it. No record can exclude that. What the
  records can show is a recorded, allowed source for most knowledge in the code; this page marks where that record is
  thin.
- **It relies on the sessions' own statements.** That a session did not run the oracle, or did not open a forbidden
  source, is recorded by the session itself in its decision record. There is no independent log of tool use in the
  repository (session transcripts were kept in private scratch areas, not here).
- **It does not compare the code with PlantUML's source.** Doing so is exactly what the clean-room rules forbid to the
  project's agents. A comparison, if the owners want one, has to be made by someone permitted to read that source,
  outside this repository's process.
- **Some evidence is not in the repository.** Review reports of the review rounds, scratch probes that were not
  committed (marked `scratch` in the specs) and fetched documentation pages are referred to but not stored.

## 1. Disclosures the owners have already accepted

Decision [1348](../decisions/1348-owner-answers-after-m5.md) item 8: "Clean-room disclosures accepted (decision 1336,
the `StandardLibrary` names, `SvgPath`/`SpriteSvg`). No action beyond the owners' manual analysis (WP-7.5)." The three
items are therefore expected on the owners' list; they are described here so the analysis can close them. The
class names were renamed afterwards, in decision 1425 (§1.3).

### 1.1 The `@start<kind>` list (decision 1336)

- **Where:** `UmlRenderer.KNOWN_KINDS` in [UmlRenderer.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/UmlRenderer.java#L300);
  per-entry sources in [spec/errors.md, "Provenance of the kind list"](../spec/errors.md#provenance-of-the-kind-list);
  record [1336](../decisions/1336-start-kind-provenance.md); fix round [1337](../decisions/1337-round-3-review-fixes.md);
  cases `testdata/features/errors/ERR-12-*` (18).
- **What happened:** an earlier version of the list had entries with no checkable source (`def`, `flow`, `project`,
  `wire`, `hcl`, `eer`, `network`, `jcckit`, `chronology`); a reviewer flagged it as a provenance risk. A spec session
  then gave every entry a source: a plantuml.com page (URL in the spec) or a committed black-box probe. The list now
  encodes what the oracle *does* (renders or reports a line) rather than what is documented, so four entries were
  removed and one added. Seven entries (`board`, `flow`, `git`, `hcl`, `def`, `project`, `wire`) have no documentation
  page; they rest on committed probes only.
- **Method notes in the record:** while probing, the output of the tool's documented command-line flag that prints
  its keyword list was seen once; the record says no entry is sourced from it. Two documentation pages (gantt,
  mindmap) were read through a fetch tool's summary rather than the page text, which is why those two entries rest on
  probes as well. Review [1345](../decisions/1345-round-4-review-fixes.md) (Opus N7) judged the keyword-list sighting
  "acceptable as disclosed".
- **For the owners:** the effect of the list is small (it only chooses between line 0 and the start line in an error
  for a diagram kind we cannot draw), and dropping the seven probe-only entries would change only that line number.
  The thing to judge is whether a list that matches the reference tool's set of kinds closely is acceptable when every
  entry is individually sourced.
- **Owner answer:** [decision 1414](../decisions/1414-owner-answers-after-m7.md) item 15 keeps the seven probe-only
  entries as disclosed; nothing changed.

### 1.2 The `StandardLibrary` names

- **Where:** `StandardLibrary.RECOGNISED` and `BUNDLED` in [StandardLibrary.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/preproc/StandardLibrary.java#L58);
  source recorded in [spec/stdlib.md](../spec/stdlib.md) section 2 and in review fix [1326](../decisions/1326-round-2-review-fixes.md)
  (Opus I3).
- **What it is:** the names of the standard libraries the reference tool ships (`c4`, `tupadr3`, `awslib`, `aws`,
  `azure`, `cloudinsight`, `cloudogu`, `edgy`, `elastic`, `kubernetes`, `logos`, `office`, `osa`, `material`;
  `archimate` and `material` are bundled). The list only chooses the wording of a refusal ("not supported" versus
  "unknown library"). It was checked against plantuml.com/stdlib on 2026-12-03 and cut down to the names the page text
  showed; several earlier names were dropped because the page text did not show them.
- **Disclosed limit:** the record says the last three names of the page "were read from a model summary of its tail,
  not the page text". [Decision 1414](../decisions/1414-owner-answers-after-m7.md) item 15 keeps these three names as
  disclosed.
- **Which names come from where:** none of these names is ours; they are the third-party libraries' own names as the
  documentation lists them. Of the libraries, only Archimate-PlantUML is read from its own upstream (allowed input 6)
  and bundled verbatim; `material` is regenerated from Google's and the community's SVG sets ([§2](#2-material-icons-decisions-1348-1349-1355-1370)).
  The library-internal names that we expose are: the Archimate macro, sprite and theme names (verbatim from the
  upstream `.puml` files and sprite file names, see `tools/stdlib/lock/archimate-puml.lock.json` and
  `archimate-sprites.lock.json`), the eight hyphenated Archimate sprite aliases (decision [1315](../decisions/1315-sprites-implementation.md):
  names used by corpus files and accepted by the oracle; one of them, `technology-system-software`, has no file in the
  upstream checkout, decision [1300](../decisions/1300-standard-library-icons-and-scope.md)), and the material entry
  points `<material/common>`, `<material/<icon>>`, `$ma_<icon>` and `MA_<ICON>(…)` (observed and documented interface,
  [spec/material.md](../spec/material.md)). The icon names themselves are the community set's file names with `-`
  written as `_` (decision 1349 item 3).
- **For the owners:** the names are an interface the corpus depends on; the question is only whether the sourcing
  (documentation page plus a model summary for three names) is good enough.

### 1.3 The class names `SvgPath` and `SpriteSvg` (now `PathSegments` and `SpriteMarkupReader`)

- **History:** the two classes were added under the names `SvgPath` and `SpriteSvg` with the sprites implementation
  (decision [1315](../decisions/1315-sprites-implementation.md), commit `f73ec9a4`). A clean-room review remark questioned the names; decision [1317](../decisions/1317-sprite-limits-and-review-fixes.md)
  "Not done" recorded: "The class names `SvgPath` and `SpriteSvg` (clean-room review remark) are the owners' decision;
  not renamed." Decision [1348](../decisions/1348-owner-answers-after-m5.md) item 8 accepted them as disclosed. Decision
  [1414](../decisions/1414-owner-answers-after-m7.md) item 14 then asked for names of our own, and decision
  [1425](../decisions/1425-rename-path-and-sprite-reader-classes.md) renamed them: `SvgPath` is now `PathSegments`
  and `SpriteSvg` is now `SpriteMarkupReader`. The rename changed only the names (files moved with `git mv`); the
  behaviour and the SVG output are unchanged.
- **Where:** [PathSegments.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/text/PathSegments.java),
  [SpriteMarkupReader.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/text/SpriteMarkupReader.java).
- **What the classes implement:** `PathSegments` parses SVG path data (`d` attribute) into absolute `M`/`L`/`C`/`A`
  segments: relative commands made absolute, `z` emits nothing, a smooth cubic without a preceding cubic uses its own
  control point, quadratics become cubics ([spec/sprites.md](../spec/sprites.md) 3.2). The grammar is the public SVG
  1.1 path grammar; the normalisation choices are ours and recorded in the spec. `SpriteMarkupReader` reads the SVG of
  an inline sprite definition: `path`, `circle`, `ellipse` drawn; `g` passes transform, fill, stroke and width down;
  everything else skipped; box from `viewBox` or `width`/`height` ([spec/sprites.md](../spec/sprites.md) sections 1 to
  3, which record what the oracle draws for each construct). Its parsing conventions (one linear pass, hand-written
  attribute scanner, possessive number patterns, bounded nesting) were chosen for hostile input in decision 1317, not
  for parity.
- **What the remark was about:** the review report is not in the repository; the record says only that the names were
  raised as a clean-room remark. The new names say what the classes are in our design: the absolute segment list of a
  path (shared by the Open Iconic icons and the sprites), and the reader of a sprite's SVG markup.
- **For the owners:** the rename is done (1425). What remains is the history: the earlier names were in the code from
  1315 until 1425, so they appear in the git history and in the decision records of that period.

## 2. Material icons (decisions 1348, 1349, 1355, 1370)

- **Where:** [1348](../decisions/1348-owner-answers-after-m5.md) item 1 (source order), [1349](../decisions/1349-material-spec.md)
  (spec), [1355](../decisions/1355-material-implementation.md) (implementation), [1370](../decisions/1370-owner-answers-after-m5-round-2.md)
  items 2, 3, 5; [spec/material.md](../spec/material.md); generator `tools/stdlib/gen_material.py`; resource
  `org/hl7/fhir/uml/text/material/icons.tsv`; code `MaterialIcons`, `StandardLibrary.resolveMaterial`,
  `Preprocessor.materialCall`, `Sprite.image`, `draw/ImageShape`.
- **Provenance rule:** PlantUML's own packaged material library (its `.puml` files and compressed sprites) is forbidden
  and was never read (decision 1300 item 3). Our icons are regenerated from two upstreams: Google's
  `material-design-icons` SVGs (Apache-2.0) first, the community `Templarian/MaterialDesign-SVG` at tag `v2.1.19`
  (MIT) for the rest. 355 drawings are Google's, 1,764 the community's, 2,119 names in all.
- **What mirrors the oracle on purpose:**
  - The **set of valid names** is the community set, because that is what the oracle accepts (oracle parity). A name
    only Google has (`vpn_key`, `qr_code`) is an unknown icon.
  - The **macro interface** `MA_<ICON>(color, scale, alias, shape, label)` and its argument rules come from
    documentation, corpus use and oracle observation. Its expansion is our own: one description line with a quoted
    label whose leading `\l` makes the label block left-aligned with one space of indent, which reproduces the oracle's
    observed layout without layout code of our own (1355 item 3). The record also notes a first attempt with a
    `[ … ]` body was abandoned because it changed the oracle-observed diagram type.
  - The **icon as an `<image>` with an SVG `data:` URI** (the oracle writes PNG data URIs). The output-safety invariant
    of the fuzz tests was narrowly relaxed to allow exactly that form (1355 item 5); documented for consumers in
    [docs/integration-notes.md](../integration-notes.md) (1370 item 5).
- **Owner decisions already made:** brand logos in the community set (`twitter`, `github_circle`, …) stay, for parity
  (1355 item 3, 1370 item 3); community icons that name Google as their original author stay (1370 item 2).
- **Known visible differences:** Google's `key` differs from the oracle's drawing, `qrcode` matches neither source
  (spec/material.md 7.1).
- **For the owners:** the trademark status of the logos (the MIT text covers the vector files, not the marks; see
  [licences.md](licences.md#open-questions)); otherwise this is the best-documented provenance in the repository.

## 3. Other third-party material and provenance statements

| Item | Where | Summary | Attention |
|-|-|-|-|
| Third-party libraries may be read from their own upstream (D13) | [1300](../decisions/1300-standard-library-icons-and-scope.md) item 2, [plan §2](../plan.md#2-clean-room-rules) allowed input 6 | Archimate-PlantUML, Google Material, community Material `v2.1.19`, Open Iconic; PlantUML's packaged copies stay forbidden. | The distinction "upstream versus PlantUML's packaged copy" is the whole safeguard here; the generators enforce pins (next row). |
| `tools/stdlib` generators | [tools/stdlib/README.md](../../tools/stdlib/README.md), `tools/stdlib/lock/*.lock.json`, [1317](../decisions/1317-sprite-limits-and-review-fixes.md) item 6 | Each generator refuses a checkout that is not at its pinned commit or has local changes, reads the pinned commit's blobs (`git cat-file`), and writes a lock file with the upstream URL, commit, licence hash and the SHA-256 of every file consumed. The font generator reads two pinned release archives offline and checks their hashes. | Verifiable: rerunning with `--check` against the same pins must give byte-identical resources. |
| Archimate library files bundled verbatim | `org/hl7/fhir/uml/preproc/stdlib/archimate/` (`Archimate.puml`, `ArchimateSequenceDiagramSupport.puml`, `ArchimateSprites.puml`, `themes/*.puml`), `tools/stdlib/gen_archimate_puml.py`, [1324](../decisions/1324-stdlib-implementation.md) | Third-party `.puml` macro code (MIT, © 2019 Ebby Peter) from its own upstream, copied byte for byte so that `!include <archimate/…>` works. Its version constant says 3.2.1 while the oracle's packaged copy reports 3.2.2 ([spec/stdlib.md](../spec/stdlib.md)); accepted (decision 1313). | Not PlantUML code, but it is PlantUML-language code in the jar; it is the only non-generated third-party text shipped. |
| Archimate sprites | `org/hl7/fhir/uml/text/sprites/archimate.tsv`, `tools/stdlib/gen_archimate_sprites.py`, [1315](../decisions/1315-sprites-implementation.md) | The 61 upstream SVG sprites plus eight hyphenated aliases (see 1.2). | — |
| Open Iconic | `org/hl7/fhir/uml/text/openiconic/icons.tsv`, `tools/stdlib/gen_openiconic.py`, [1311](../decisions/1311-openiconic-spec.md), [1314](../decisions/1314-openiconic-implementation.md) | All 223 upstream icons (the oracle accepts all 223). The generator applies the upstream `translate`, with one rule taken from the oracle: a negative translate component is dropped (only `euro`). "No oracle-derived data is stored." | One oracle-derived rule in otherwise upstream data. |
| Built-in font metrics | `org/hl7/fhir/uml/text/fontmetrics/set-1/`, `org/hl7/fhir/uml/text/fontmetrics/set-2/`, `tools/stdlib/gen_fontmetrics.py`, [1395](../decisions/1395-font-metrics-design.md), [1396](../decisions/1396-font-metrics-implementation.md), [1402](../decisions/1402-font-metrics-review-fixes.md), [1405](../decisions/1405-font-metrics-review-fixes-2.md), [spec/font-metrics.md](../spec/font-metrics.md) section 5 | Advance widths, vertical metrics and printable-ASCII outlines derived from DejaVu Sans/Sans Mono 2.37 and Liberation Sans/Serif/Mono 2.1.5, read from the pinned release archives; one licence per resource directory since 1402; the retired mixed file is kept out of the jar by a build exclusion and two tests since 1405. The font choice was made by measuring candidate fonts against the widths in 1,682 stored oracle SVGs (1395). | Licence split, see [licences.md](licences.md). The retired mixed-licence file remains in git history (before commit `9991a667`). |
| Publisher test cases | `testdata/publisher/example-scenario/generate_cases.py`, [testdata/README.md](../../testdata/README.md) "Publisher suite provenance" | The 12 publisher cases are produced by a hand-written Python model of `ExampleScenarioRenderer.toPlantUml` in `org.hl7.fhir.core` (HL7, Apache-2.0, allowed input 5), derived from that code's logic rather than captured from a run. | Allowed input; worth knowing that the test model mirrors HL7 code. |
| Oracle runner include rules | `tools/oracle/run`, [tools/oracle/README.md](../../tools/oracle/README.md), [0008](../decisions/0008-preprocessor.md) | Include expansion follows the publisher's `ImageSourceRenderer` (HL7, Apache-2.0); the library's preprocessor follows the same rules (0008: "Include rules are the publisher's"). | Allowed input 5. |
| Graph layout literature | `layout` package Javadoc ([NetworkSimplex.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/layout/NetworkSimplex.java), [Ordering.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/layout/Ordering.java), [Positioning.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/layout/Positioning.java), [Ranking.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/layout/Ranking.java)), [plan §6.5](../plan.md#65-graph-layout), [0500](../decisions/0500-layered-layout-engine.md) | Network-simplex ranking and the balancing step (Gansner, Koutsofios, North, Vo 1993), barycenter sweeps with transposition (Gansner et al.; Sugiyama et al. 1981), crossing counting (Barth, Jünger, Mutzel 2002), coordinate assignment after Brandes and Köpf (2001) with a simpler compaction, tidy trees (contour packing) for mindmaps. Papers are allowed input 4; Graphviz code is forbidden. | See [§6](#6-where-the-code-mirrors-observed-behaviour-where-to-look-hardest): the same papers underlie the layout engine family the oracle was run with (`!pragma layout smetana`), so resemblance at algorithm level is expected; resemblance in helper structure, constants or special cases beyond the papers is what to look for. |
| Test-only Batik | conformance `pom.xml`, `THIRD-PARTY-NOTICES.md` "Test-only SVG rasterisation", [1370](../decisions/1370-owner-answers-after-m5-round-2.md) item 1, [1371](../decisions/1371-t3-rasterisation.md) | Apache Batik and its dependencies rasterise SVG for the T3 tier at test scope only; not shipped. | — |
| User documentation | [1401](../decisions/1401-user-documentation.md) "Clean room" | No PlantUML source, jar, issue, forum post or documentation page was opened and the oracle was not run; examples are new. | — |
| Survey and corpus | [docs/survey/](../survey/), `testdata/corpus/manifest.csv`, [testdata/corpus/README.md](../../testdata/corpus/README.md) | Corpus files (third-party IG diagrams) are never committed; the manifest records each source repository's licence. Specs and decision records cite corpus file names and measurements, occasionally short source fragments. | See [licences.md](licences.md#open-questions). |
| Committed oracle output | `testdata/features/**/official/`, `testdata/publisher/**/official/`, `org.hl7.fhir.uml.conformance/src/test/resources/fixtures/` | 5,839 oracle-generated SVG files (5,836 in feature and publisher cases, 3 conformance fixtures) and 637 `oracle.json` files are committed as the expected output of our own case sources (tracked files under an `official/` folder at the base commit; 52 SVG files and 16 `oracle.json` files came with the image-name cases of [1417](../decisions/1417-image-name-clash-spec.md)). The one crash report among them was reduced to its error status by [1418](../decisions/1418-pom-licences-and-crash-report-svg.md) (§5). `CommittedOracleOutputTest` reads every `*.svg` and `oracle.json` file directly inside an `official/` folder under `testdata/features/`, `testdata/publisher/` and the conformance fixtures, which are all the files counted here, and fails on a Java stack frame (a qualified name followed by `(Name.java:N)`) or the reference tool's package prefix; since `abc5aad3` it reads every such `oracle.json`, before that only the one beside an SVG and only for the prefix. It does not read the git-ignored corpus output (`testdata/corpus/official/`). The `font-metrics.json` sidecar beside the images of each feature and publisher folder with images (536 files; the conformance fixtures have none; [1433](../decisions/1433-font-metrics-sidecar.md)) is not oracle output and is not counted here: it holds our JDK's measurements of the stored SVG text, made from the SVG files without running the oracle. | Output of the reference tool stored in the repository; see [licences.md](licences.md#open-questions) and the next section. The licence questions are deferred to the owners' licence analysis ([1414](../decisions/1414-owner-answers-after-m7.md) item 16). |

## 4. Reference-tool output reproduced in code and data

These are the places where the code or its data reproduce something taken from the oracle's *output* on purpose, for
parity. All are allowed inputs (observed behaviour), but they are where our text or data is identical to the reference
tool's by design, so a reviewer should know them.

| What | Where in code / data | Where the observation is recorded | Note |
|-|-|-|-|
| **Error message texts** | Short functional labels, kept: `Syntax Error?` (40 sites), `No such color` (8), `Cannot find if` (3), `Cannot find fork` (2), `Cannot create group` (2), `Missing starting box` (1), `Bad indentation` (4), `Bad tree structure` (3), `error42L` (1), `No class <id>` (4) and `Not known: <member>` (1), in the parsers (`graph/GraphFail`, `sequence/Fail`, `ClassParser`, `DescriptionParser`, `TreeParser`, `OldActivityParser`, …) | [decision 1424](../decisions/1424-diagnostic-wording.md) (the audit: 618 committed feature `oracle.json` files and the stored corpus results, the two tables of kept and replaced texts); [spec/errors.md](../spec/errors.md) | **Resolved by owner decision** ([1414](../decisions/1414-owner-answers-after-m7.md) item 12): short functional messages of about three words may equal the oracle's text, because authors and tooling match on them; longer messages are in our own words. Decision 1424 kept the 11 short labels above and reworded the 19 longer templates (27 sites) that equalled an oracle message, among them the former `Use 'allowmixing' …`, `After create command …`, `WBS diagram only accepts …`, `Port can only be used …`, `Function not found …` and `No such element …`. `ErrorSuiteTest#longerDiagnosticsUseOurOwnWording` fails when a message longer than three words, or any five-word run of one, equals a stored oracle error. |
| **Warnings drawn as diagram text** | SVG text drawn by the renderers, not issue messages: the sequence `/` note-merge banner (`sequence/SequenceRenderer.banner`); the legacy activity colour notice (`#pink:A;`) and its multi-line form (`activity/ActivityParser`, action banners); the `skinparam ParticipantPadding` notice with its style example (`SequenceRenderer`, `ActivityRenderer`, `DescriptionRenderer`); the `skinparam handwritten` notice (`ClassRenderer`, `DescriptionRenderer`); the activity group's missing-`{` and `end group` notices (`ActivityParser`); the JSON/YAML invalid-data notice (`data/DataRenderer.draw`) | [decision 1434](../decisions/1434-drawn-warning-texts-reworded.md) (each old and new text, the measured tier differences); [decision 1424](../decisions/1424-diagnostic-wording.md) "Drawn warning texts that match the oracle's SVG text" (the feature evidence per text) | **Resolved by owner decision** ([1427](../decisions/1427-owner-answers-after-1426.md) item 6): the texts are **no longer reproduced**. Decision 1434 reworded every one in our own words; the banners keep their place, role and geometry, and each line keeps its number of characters, so the drawn size is unchanged (monospace text). What the code still shares with the oracle's banners is the language's own syntax that a user must write: the five lines of the `<style>` example (`<style>`, `participant {`, `Padding N`, `}`, `</style>`), the quoted forms (`'!option handwritten true'`, `<<#pink>>`, `'group G'`, `'{'`, `'}'`, `'&'`), and the banner geometry and colours (measured). The 49 corpus files whose T1 now fails for this reason are per-tier exceptions in `testdata/corpus/baseline/exceptions.md`, citing decision 1427 item 6; the feature cases that change are named in decision 1434 and the feature floors lowered with them. |
| **`%version()`** | `Expr.ORACLE_VERSION = "1.2026.10"` ([Expr.java](../../org.hl7.fhir.uml.core/src/main/java/org/hl7/fhir/uml/preproc/Expr.java#L46)) | [spec/stdlib.md](../spec/stdlib.md) (built-ins), decision [1313](../decisions/1313-stdlib-spec.md) item 5 | The preprocessor reports the reference tool's version string, because library code tests it. |
| **The kind list and library names** | see [§1.1](#11-the-startkind-list-decision-1336), [§1.2](#12-the-standardlibrary-names) | | |
| **Built-in theme names and values** | `style/Themes`, `org/hl7/fhir/uml/style/themes/{plain,spacelab,toy,vibrant}.properties` | [spec/themes.md](../spec/themes.md): "Theme sources were never read; every value below was measured from the SVG" (probes THM-01 to THM-10 in `testdata/features/themes/`); decisions [1100](../decisions/1100-theme-mechanism.md), [1101](../decisions/1101-unknown-and-file-themes.md), [1102](../decisions/1102-theme-data-and-gaps.md) | The four names are the reference tool's theme names; the values are colours, fonts, strokes and a scale factor read from rendered output. Forbidden input 1 includes "its bundled themes"; the record says they were not read. |
| **Default look** | `org/hl7/fhir/uml/style/default-look.properties`, `style/DefaultLook` | [spec/defaults.md](../spec/defaults.md), every number citing a `DEF-nn` probe | Colours, fonts, paddings and radii measured from output. |
| **Skinparam names** | `org/hl7/fhir/uml/style/known-skinparams.txt`, `style/KnownSkinparams` | [docs/survey/skinparams.csv](../survey/skinparams.csv) (names seen in the corpus) | The language's interface vocabulary, taken from corpus use. |
| **SVG structure and markers** | `draw/Markers`, `svg/SvgWriter` (`group`, attribute order, `blankAsNbsp`), `graph/GraphDraw.ent` (`ent0007` ids) | [spec/oracle-svg-structure.md](../spec/oracle-svg-structure.md) (measured over all 1,682 corpus SVGs) | Our SVG reproduces the oracle's structural markup (`data-diagram-type`, `data-qualified-name`, `data-entity-uid`, `data-entity-1/2`, `data-link-type`, `data-source-line`, ids like `ent0001`, `lnk7`, `msg1`), element and attribute order, and text conventions (no-break spaces for blank runs) so that the comparator can match elements. |
| **Drawing order and numbering** | e.g. `ActivityLayout` ("the oracle's order"), `TreeDrawing`, `DescriptionScene` (one counter in creation order, up/left links stored reversed), `OldActivityScene`, `StateScene` | the family specs (oracle-svg-structure.md, activity.md, description.md, state.md, activity-legacy.md) | The order of elements in the SVG follows the observed output. |
| **Text drawn as outlines** | `draw/GlyphOutline`, `furniture/TextDrawing.centredGlyph` | [spec/class.md](../spec/class.md) section 1 (class spot letters), [spec/activity.md](../spec/activity.md) section 13 (connector names) | The oracle draws these letters as filled paths; we do the same with the JDK's outlines (or the bundled DejaVu outlines). |
| **Text measurement through the JDK** | `text/JdkTextMeasurer` | [plan §6.4](../plan.md#64-text-measurement), [spec/defaults.md](../spec/defaults.md) section 2, [1395](../decisions/1395-font-metrics-design.md) | The reference tool's output carries Java font-system widths; we measure with the same JDK API and map the logical names the same way, so widths match on the same host. |
| **Diagram-type decision** | `UmlRenderer.renderBlock`, `descriptionBlock`, `classBlock`, `classOverride`; `DescriptionParser.classDiagramStatement` | [spec/description.md](../spec/description.md) 12.1, [spec/class.md](../spec/class.md), decisions [0601](../decisions/0601-class-dispatch.md), [0811](../decisions/0811-description-dispatch-and-shared-drawing.md), [0902](../decisions/0902-state-and-legacy-dispatch.md) | Which family draws a `@startuml` block follows the oracle's observed `data-diagram-type`, including its quirks (mixed diagrams drawn by the class engine, "scale -3" read as a link). |

## 5. The oracle-execution policy and how it was followed

**The policy** ([plan §2](../plan.md#2-clean-room-rules) "Working method: spec first"; [AGENTS.md](../../AGENTS.md)
"Spec first, separate sessions"). Spec sessions may read the documentation, write probe diagrams, run the oracle and
write `docs/spec/<area>.md` describing what the output looks like, never how it is computed. Implementation sessions
work only from specs, feature cases and stored official output, and never run the oracle. The oracle runs as a
separate process (`tools/oracle/run`); its jar is never opened, and the Maven enforcer bans `net.sourceforge.plantuml:*`
from the reactor ([0001](../decisions/0001-build-scaffold.md)).

**Who ran the oracle, per the records.**

- **The oracle runner** produced the stored corpus output (`testdata/corpus/official/`, git-ignored, so not in a clean checkout; WP-0.3/0.5,
  [0006](../decisions/0006-corpus-triage.md)) and the `<case>/official/` folders of the feature and publisher cases.
- **Spec sessions** wrote the specs and their probe cases: the first specs (`defaults.md`, `sequence.md`, `activity.md`,
  `mindmap.md`, `data.md`, `style-blocks.md`, `class.md`, `object.md`, `graph-layout.md`, `description.md`, `state.md`,
  `activity-legacy.md`, `oracle-svg-structure.md`, `themes.md`, `openiconic.md`, `sprites.md`, `text-nonlatin.md`,
  `creole-tables.md`) and the later spec rounds recorded in decisions [1311](../decisions/1311-openiconic-spec.md),
  [1313](../decisions/1313-stdlib-spec.md), [1320](../decisions/1320-same-rank-spec.md), [1322](../decisions/1322-teoz-spec.md),
  [1328](../decisions/1328-error-parity-spec.md), [1329](../decisions/1329-class-routing-spec.md), [1330](../decisions/1330-sequence-lane-spec.md),
  [1331](../decisions/1331-note-placement-spec.md), [1336](../decisions/1336-start-kind-provenance.md), [1338](../decisions/1338-sequence-clamp-spec.md),
  [1341](../decisions/1341-t1-remaining-spec.md), [1343](../decisions/1343-rule-based-t2-spec.md), [1349](../decisions/1349-material-spec.md),
  [1350](../decisions/1350-scale-width-spec.md), [1351](../decisions/1351-activity-sequence-spec.md), [1352](../decisions/1352-graph-t2-spec.md),
  [1361](../decisions/1361-spec-round-3a.md), [1362](../decisions/1362-spec-round-3b.md), [1372](../decisions/1372-activity-placement-spec.md),
  [1373](../decisions/1373-sequence-leftovers-spec.md), [1380](../decisions/1380-activity-spec-round-2.md), [1381](../decisions/1381-width-fit-spec-probes.md),
  [1382](../decisions/1382-activity-spec-round-3.md), [1386](../decisions/1386-sequence-json-leftovers-spec.md), [1387](../decisions/1387-width-fit-spec-round-2.md).
  The oracle is PlantUML 1.2026.10 throughout (SANDBOX profile, Smetana layout pragma, macOS, Java 21, recorded in
  each `oracle.json`).
- **The font-metrics design session** ([1395](../decisions/1395-font-metrics-design.md)) ran black-box oracle probes of
  text widths *and* ran our renderer and comparator on stored output in the same session. It is a design session, not
  an implementation session, and wrote no renderer code; the implementation record ([1396](../decisions/1396-font-metrics-implementation.md))
  says its generator and acceptance tests use no oracle execution.
- **Implementation sessions:** 65 of the 157 decision records state explicitly that no oracle was run ("No oracle was
  run", "The oracle was not run"). The others are spec, owner, review or tooling records, or implementation records
  that do not mention the oracle. No implementation record was found that says the oracle was run. Where an
  implementation round needed new evidence it wrote probe *requests* for a spec session instead (for example
  [1379](../decisions/1379-width-fit-layout-fixes.md) answered by [1381](../decisions/1381-width-fit-spec-probes.md)).
- **Records added or revised after the first edition** (refresh, decision 1409):
  [1400](../decisions/1400-class-budget-review-fixes.md) and [1406](../decisions/1406-class-budget-review-fixes-3.md)
  state that the oracle was not run; [1397](../decisions/1397-cross-platform-readiness.md),
  [1403](../decisions/1403-t3-ratchet-semantics.md), [1404](../decisions/1404-t3-ratchet-parity-and-drift-band.md) and
  [1408](../decisions/1408-t3-raster-normalisation-and-threshold-binding.md) are tooling records that work from the
  stored official output and record no oracle run. Decision 1397 changed the oracle runner itself (a Windows-safe
  timeout in `tools/oracle/oracle_common.py`) without running it, and its owner action asks the owners, not an agent,
  to run PlantUML 1.2026.10 on Linux and Windows. Decision 1408's raster normalisation (removing a trailing U+200B
  before Batik draws a label with `textLength`) works around a Batik behaviour seen in our own rasters; it does not
  reproduce anything of the reference tool.
- **Records of the owner answers pass** (refresh, decision 1426): [1417](../decisions/1417-image-name-clash-spec.md) is a
  spec session that ran the oracle (PlantUML 1.2026.10) as a separate process on 66 probe inputs and read only its
  written files, exit codes and `-stdrpt` output; it also read HL7's Apache-licensed `fhir-ig-publisher`
  (`ImageSourceRenderer`) for the IG's naming code (allowed input 5). [1416](../decisions/1416-layout-budget-and-limits.md),
  [1419](../decisions/1419-font-dependent-test-evidence.md) and [1423](../decisions/1423-cli-font-metrics-limits-clock-options.md)
  state that the oracle was not run; [1420](../decisions/1420-implement-image-name-clash-handling.md) worked from the
  spec and its stored official output only. [1424](../decisions/1424-diagnostic-wording.md) compared our messages with
  the stored `oracle.json` error fields and stored corpus results, without running the oracle.
  [1415](../decisions/1415-comparator-and-merge-gap-fixes.md), [1421](../decisions/1421-platform-information-in-the-baseline.md),
  [1422](../decisions/1422-t3-near-miss-band.md) and [1428](../decisions/1428-t3-near-miss-band-0001.md) are tooling records that ran our renderer and comparator only;
  [1418](../decisions/1418-pom-licences-and-crash-report-svg.md) edited one stored oracle output (above) and
  [1425](../decisions/1425-rename-path-and-sprite-reader-classes.md) renamed two classes.

**Edge cases recorded in the specs.**

- [spec/stdlib.md](../spec/stdlib.md) clean-room note: two probes made the oracle print diagnostics instead of an image;
  an unknown library printed a **Java stack trace** on stderr. The spec says nothing of their content is used.
- One committed oracle output was a **crash report image**: `testdata/features/activity/ACT-04-switch/official/i.svg`
  (a switch without a case) showed a Java stack trace naming the reference tool's internal classes, and
  [spec/sequence.md](../spec/sequence.md) section 1.3 quotes a one-line crash message (an error status naming a JDK
  exception class, no frames). Until decision 1418, implementation sessions that read stored output could see those
  internal names. For this package the identifiers in those frames were compared mechanically with every class and
  method name in our main code: the only shared word of more than three letters is the generic `shape`. On the owners'
  answer ([1414](../decisions/1414-owner-answers-after-m7.md) item 13), decision
  [1418](../decisions/1418-pom-licences-and-crash-report-svg.md) replaced the file with a 742-byte SVG holding only the
  error status (`An error has occurred`, `PlantUML (1.2026.10) has crashed.`); the case's tiers are unchanged because
  the comparator reads only the file list, status and first error line. A sweep of every tracked SVG found no other
  error or crash page with frames or internal names. `CommittedOracleOutputTest` keeps the committed official output
  that way: it fails on a stack frame or the package prefix in any SVG or `oracle.json` directly inside an `official/`
  folder of the feature cases, publisher cases and conformance fixtures (§3); SVG files outside `official/` folders
  (our own `ours/` snapshots) and the git-ignored corpus output are not read. The old file
  remains in git history; a forced re-run of the oracle on ACT-04 would write it again and must be reduced the same
  way.
- [spec/text-nonlatin.md](../spec/text-nonlatin.md) and [spec/width-fit.md](../spec/width-fit.md) use some probes that were
  not committed (marked `scratch`; width-fit ran the oracle on scratch copies of five corpus files with the `scale`
  line removed). Their results are recorded, the probes are not.
- [1386](../decisions/1386-sequence-json-leftovers-spec.md): corpus files "were only reduced in the scratch slot to find
  the cause".
- Documentation pages read through a fetch tool's summary rather than verbatim: two in [1336](../decisions/1336-start-kind-provenance.md),
  the tail of plantuml.com/stdlib in [1326](../decisions/1326-round-2-review-fixes.md).

## 6. Where the code mirrors observed behaviour (where to look hardest)

Code that implements a public specification can be checked against that specification. Code that reproduces the
reference tool's observable behaviour can only be checked against our specs, the probes they cite and the stored
output; these are the parts where recalled knowledge would be hardest to tell from measured knowledge. Ordered
roughly by how much of the output's exact geometry they carry.

| Area | Main code | Built from | Why look here |
|-|-|-|-|
| Sequence layout and drawing | `sequence/SequenceLayout` (about 3,900 lines), `SequenceDrawing`, `SeqStyle` | [spec/sequence.md](../spec/sequence.md) (about 1,950 lines of measured gaps, offsets and rules), decisions 0014 to 0140, 1323, 1330, 1335, 1338, 1340, 1378, 1388 | Exact coordinates are the target (rule-based family). Many small constants; each should trace to a spec number. |
| Activity (new syntax) | `activity/ActivityLayout` (about 3,500 lines), `ActivityPlacement` (about 2,100), `ActivityParser` | [spec/activity.md](../spec/activity.md), decisions 0300 to 0362, 1351, 1357, 1372, 1377, 1380 to 1385 | Records [0310](../decisions/0310-activity-layout-round-2.md), [0340](../decisions/0340-activity-corpus-round-4.md) and [0350](../decisions/0350-activity-end-symbol-and-switch-lanes.md) say their rules are "empirical fits to the stored official output", "none from a model of the oracle's algorithm". Fits should be explainable from the cited files. |
| Graph layout engine | `layout/LayeredLayoutEngine`, `LevelLayout`, `Ranking`, `Ordering`, `Positioning`, `NetworkSimplex`, `Geometry`, `FlatDetour`, `Obstacles` | [plan §6.5](../plan.md#65-graph-layout) literature; [spec/graph-layout.md](../spec/graph-layout.md) (rules R-*), [spec/width-fit.md](../spec/width-fit.md); decisions 0500, 1325, 1334, 1359, 1363, 1365, 1384, 1389 | Implements the same papers as the layout engine family of the oracle; the tie rules, rank-band rounding, note placement and routing repairs are where the spec rules meet the code. Graph diagrams are matched on invariants, not coordinates, so there was less pressure to copy exact behaviour. |
| Class, object, description, state, old-activity scenes | `graph/clazz/ClassScene`, `EntityBox`, `ClassLook`, `LinkDrawing`; `graph/description/DescriptionScene`, `draw/shapes/Shapes`, `ContainerShapes`; `graph/state/StateScene`, `StateBox`; `graph/oldactivity/OldActivityScene` | [spec/class.md](../spec/class.md), [object.md](../spec/object.md), [description.md](../spec/description.md), [state.md](../spec/state.md), [activity-legacy.md](../spec/activity-legacy.md) | Box geometry, shape outlines (actor, database, cloud, folder, …) and arrow heads reproduce observed drawings; [spec/description.md](../spec/description.md) says some `+1` rules are "fitted to the probes, not derived". |
| Text and Creole | `text/CreoleParser`, `TextBlockLayout`, `furniture/TextDrawing`, `furniture/FurnitureComposer`, `FurnitureMetrics` | [spec/defaults.md](../spec/defaults.md) (formulas "fitted to the probes named"), [creole-tables.md](../spec/creole-tables.md), [text-nonlatin.md](../spec/text-nonlatin.md), [scale.md](../spec/scale.md); decisions 0011, 0013, 1318, 1327 | Markup rules and line metrics are observed behaviour. |
| Trees and data | `tree/TreeLayout`, `WbsLayout`, `TreeStyle`; `data/DataLayout`, `LinkLengthSolver` | [spec/mindmap.md](../spec/mindmap.md), [spec/data.md](../spec/data.md); decisions 0200, 0400 | Tidy-tree packing is from the literature; the gaps and the link lengths are observed. |
| Parsers and error lines | every `*Parser`, `Preprocessor`, `SkinparamReader`, `model/CommonCommandParser` | the family specs, [spec/errors.md](../spec/errors.md) | Which input is accepted and at which line an error is reported follow the oracle; recogniser order follows the specs (plan §6.3). |
| Themes and default look data | `org/hl7/fhir/uml/style/` resources | [spec/themes.md](../spec/themes.md), [spec/defaults.md](../spec/defaults.md) | See [§4](#4-reference-tool-output-reproduced-in-code-and-data). |

By contrast, these parts implement public specifications or our own design and are lower risk: `svg/Xml` and the XML
escaping (XML 1.0), `svg/Numbers`, `svg/LinkPolicy` (our link sanitising), `style/NamedColors` (the W3C SVG/CSS colour
keywords), `text/PathSegments` (SVG 1.1 path grammar), `data/JsonReader` and `YamlReader` (JSON and a YAML subset), the
public API (`UmlRenderer`, `RenderRequest`, `Limits`, `IncludeResolver`, decision 0017), the limits and deadlines
(decisions 1200, 1210, 1317, 1347, 1416), `text/BuiltInTextMeasurer` and `FontMetricsData` (decision 1395 and the font
files), and the CLI.

**Numeric constants measured from oracle output.** The specs record each measured number with the probe it was read
from, as a citation of the probe case (for example `DEF-07/b` in `docs/spec/defaults.md` means
`testdata/features/defaults/DEF-07-*/official/b.svg`). The probe method is the same everywhere: a tiny purpose-written
diagram (`case.puml`) is run through `tools/oracle/run`, and the number is read from the SVG (coordinates, `textLength`,
path data), sometimes fitted to a formula over several probes (the spec then says so). The code then cites the spec
section, the decision or the probe in a comment; for example `SequenceParser.spacing` (25 px for `|||`) or
`LayeredLayoutEngine.selfLoop` (loop offsets). The traceability pages give, per feature, the spec sections where these
measurements are written.

## 7. Naming

The plan's rule is "our own design, our own names" (plan §2, §6.3); package names follow plan §6.3 exactly
(`source`, `preproc`, `text`, `style`, `model`, `sequence`, `activity`, `tree`, `data`, `graph`, `layout`, `draw`,
`svg`, plus `furniture` and the `graph.*` family packages). The only naming remark on record is `SvgPath`/`SpriteSvg`,
renamed in decision 1425 to `PathSegments`/`SpriteMarkupReader`
([§1.3](#13-the-class-names-svgpath-and-spritesvg-now-pathsegments-and-spritemarkupreader)). No decision record discusses any other naming coincidence or a
constant that looked recalled. Generic names (`Element`, `Box`, `Link`, `Note`, `Group`, `Direction`) occur in several
packages.

## 8. How this list was found

1. Read the records named in the hand-over brief: 1336, 1355, 1348, 1317, 1326, 1300, 1349, 1370, 1395, 1396, 1402,
   1405, `THIRD-PARTY-NOTICES.md`, `tools/stdlib/README.md`, plan §2 and AGENTS.md.
2. Searched `docs/decisions/`, `docs/spec/`, `docs/*.md`, `tools/`, `testdata/README.md` and every Java file for:
   provenance, disclos, recall, clean-room / clean room, third-party, upstream, licence / license, copyright,
   "from the documentation", plantuml.com, documentation page, model summary, summarised, observed, measured, oracle,
   "reference tool", empirical, fitted, tuned, calibrat, coincid, resembl, stack trace, crash.
3. Searched the commit history (`git log --all --grep`) for clean room, provenance, disclos and recall (five commits,
   all covered above).
4. Checked mechanically that each reproduced error message occurs in a committed `oracle.json`, and compared the
   identifiers in the committed crash report with our class and method names ([§5](#5-the-oracle-execution-policy-and-how-it-was-followed)).
5. Refresh of decision 1426: read decisions 1414 to 1425 in full (each one's follow-ups, owner decisions and owner
   confirmations), and took the error-text and drawn-text inventories from decision 1424 rather than re-deriving them.
