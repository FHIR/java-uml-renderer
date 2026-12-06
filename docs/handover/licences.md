# Licence inventory

Part of the [hand-over package](README.md). Base commit `f0d703f334ded415a276f2106b352b9cdbe064cd` (refreshed from `9d67f7c1` by decision 1409, and from
`5dc0b0dd` by decision 1426; no bundled work, notice, generator or lock file changed in either interval; the parent POM's
`<licenses>` and one committed oracle output did, by decision 1418). The authoritative
attribution file is [THIRD-PARTY-NOTICES.md](../../THIRD-PARTY-NOTICES.md) (packaged in the core jar as the entry
META-INF/THIRD-PARTY-NOTICES.md); exact upstream commits and per-file hashes are in `tools/stdlib/lock/`. This page
summarises them for the licence decision (D12) and lists the open questions. It is not legal advice.

## The project's own licence

- **MIT** for now (decision D12, [plan §12](../plan.md#12-open-decisions)): [LICENSE](../../LICENSE), "Copyright (c) 2026
  java-uml-renderer contributors". Every Java file carries the MIT header from `etc/license-header.txt`, checked by
  `license-maven-plugin` in the build. The parent [pom.xml](../../pom.xml) declares four `<license>` entries, on the owners'
  answer ([1414](../decisions/1414-owner-answers-after-m7.md) item 11) and decision
  [1418](../decisions/1418-pom-licences-and-crash-report-svg.md), which replaces that part of
  [1402](../decisions/1402-font-metrics-review-fixes.md): `MIT` (the project, and the MIT-licensed bundled works:
  Archimate-PlantUML, Open Iconic, the community Material icons), `Apache-2.0` (Google's Material drawings),
  `Bitstream-Vera` (the DejaVu-derived metrics in `set-1/`, linked to the upstream `LICENSE` at tag `version_2_37`,
  which also holds the Arev terms and the public-domain grant) and `OFL-1.1` (the Liberation-derived metrics in
  `set-2/`). Each entry has a `<comments>` element naming what it covers, and a comment above the list says the entries
  are cumulative, each covering only the parts it names, not a choice among licences. The module POMs inherit the list;
  `ParentPomLicencesTest` (conformance) checks the four names and their https URLs. The verbatim texts stay in the
  notices.
- The two consumers (`org.hl7.fhir.core`, `fhir-ig-publisher`) are Apache-2.0 (plan §1); D12 is to be confirmed by the
  owners' review.

## Shipped in the core jar

| Work | Upstream and pin | Licence | Where in the jar | How it got there |
|-|-|-|-|-|
| Archimate-PlantUML library files | github.com/plantuml-stdlib/Archimate-PlantUML, commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e` (v3.2.3) | MIT, © 2019 Ebby Peter | `org/hl7/fhir/uml/preproc/stdlib/archimate/` (verbatim `.puml` files and themes) | `tools/stdlib/gen_archimate_puml.py`, lock `tools/stdlib/lock/archimate-puml.lock.json` |
| Archimate-PlantUML sprites | same commit | MIT | `org/hl7/fhir/uml/text/sprites/archimate.tsv` (61 SVG sprites and 8 aliases, as path data) | `tools/stdlib/gen_archimate_sprites.py`, lock `tools/stdlib/lock/archimate-sprites.lock.json` |
| Open Iconic | github.com/iconic/open-iconic, commit `1d1e8885c5031874b32f4e480e371ce2b1c24144` | MIT (the icons; the SIL OFL font files are not used) | `org/hl7/fhir/uml/text/openiconic/icons.tsv` | `tools/stdlib/gen_openiconic.py`, lock `tools/stdlib/lock/open-iconic.lock.json` |
| Material Design Icons (Google) | github.com/google/material-design-icons, commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` | Apache-2.0, © Google | 355 drawings in `org/hl7/fhir/uml/text/material/icons.tsv` (`source` column `google`) | `tools/stdlib/gen_material.py`, lock `tools/stdlib/lock/material-google.lock.json` |
| Material Design Icons (community) | github.com/Templarian/MaterialDesign-SVG, tag `v2.1.19`, commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e` | MIT, "Copyright (c) 2017 Austin Andrews" | 1,764 drawings in the same `icons.tsv` (`community`); the names of all 2,119 icons | same generator, lock `tools/stdlib/lock/material-community.lock.json` |
| DejaVu Fonts 2.37 (derived data) | github.com/dejavu-fonts/dejavu-fonts, tag `version_2_37`, commit `0eda8a319c08835009849583cd090bb5b141ce25`, TTF release archive | Bitstream Vera and Arev font licences; DejaVu changes in the public domain | `org/hl7/fhir/uml/text/fontmetrics/set-1/` (`advances.bin`, `spot-outlines.tsv`): advance widths, vertical metrics, printable-ASCII outlines of DejaVu Sans and Sans Mono; no font file | `tools/stdlib/gen_fontmetrics.py`, lock `tools/stdlib/lock/fontmetrics-dejavu.lock.json` |
| Liberation Fonts 2.1.5 (derived data) | github.com/liberationfonts/liberation-fonts, tag `2.1.5`, commit `4b0192046158094654e865245832c66d2104219e`, TTF release archive | SIL Open Font License 1.1 | `org/hl7/fhir/uml/text/fontmetrics/set-2/advances.bin`: advance widths and vertical metrics of Liberation Sans, Serif and Mono; no font file | same generator, lock `tools/stdlib/lock/fontmetrics-liberation.lock.json` |
| Our own data measured from oracle output | — | MIT (ours) | `org/hl7/fhir/uml/style/` (default look, theme values, skinparam names) | Written from [spec/defaults.md](../spec/defaults.md), [spec/themes.md](../spec/themes.md), the corpus survey ([disclosures.md §4](disclosures.md#4-reference-tool-output-reproduced-in-code-and-data)) |

No part of PlantUML is bundled, and the library has no runtime dependency (the core POM has only JUnit at test scope).

## In the repository but not shipped

| Item | Licence | Where | Note |
|-|-|-|-|
| Apache Batik 1.19 and its dependencies (XML Graphics Commons, Commons IO, Commons Logging, XML Commons APIs and extensions) | Apache-2.0; W3C and SAX notices for the XML APIs | resolved by Maven at test scope in `org.hl7.fhir.uml.conformance` only | Listed in `THIRD-PARTY-NOTICES.md` "Test-only SVG rasterisation" (decision 1370). |
| JUnit 5.11.4 (`junit-bom`) | EPL-2.0 | test scope in every module | Not in the notices (test-only, not bundled). |
| Maven wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/`) and build plugins | Apache-2.0 | build only | The wrapper scripts are checked in. |
| Oracle output | not stated by this repository | `testdata/features/**/official/`, `testdata/publisher/**/official/`, `org.hl7.fhir.uml.conformance/src/test/resources/fixtures/` (5,835 SVG files, 634 `oracle.json`) | Generated by PlantUML from our own case sources (the publisher cases from a model of HL7 code). The one crash report was reduced to its error status (decision 1418). See the open questions. |
| Corpus manifest and baseline | the manifest lists third-party paths and hashes, not content | `testdata/corpus/manifest.csv`, `testdata/corpus/baseline/` | The corpus files themselves are never committed (`.gitignore`); 1,179 of the 2,071 manifest rows (130 of 232 repositories) state no licence; the others are CC-BY-4.0, CC0-1.0, MIT, EUPL-1.2, CC-BY-SA-4.0 or Apache-2.0. |
| Survey | — | `docs/survey/uml-repos.csv`, `docs/survey/skinparams.csv` | Lists of repositories, paths and skinparam names with counts. |
| Python tooling | MIT (ours; no licence header is enforced on Python) | `tools/` | Standard library only. |

## The font-metrics licence split (decisions 1395, 1396, 1402, 1405)

- DejaVu-derived and Liberation-derived data are in **separate directories, one licence per file**:
  `org/hl7/fhir/uml/text/fontmetrics/set-1/` is wholly DejaVu (Bitstream Vera and Arev terms),
  `org/hl7/fhir/uml/text/fontmetrics/set-2/` wholly Liberation (OFL-1.1). Decision 1402 made this split because
  OFL section 5 places font software "in part or in whole" under the OFL, and an earlier single `advances.bin` mixed
  both. Both verbatim licence texts are in the notices.
- The resource names avoid the reserved font names (Bitstream, Vera, Arev; the Liberation reserved names); the upstream
  names are used only for attribution and to recognise requested SVG font families (decision 1395).
- The retired mixed file is excluded from the jar by `org.hl7.fhir.uml.core/pom.xml` and checked by
  `FontMetricsResourcesTest` (core) and `CoreJarContentsTest` (CLI) (decision 1405). It remains in git history.
- The mode is opt-in (`RenderRequest.builtInFontMetrics(true)`); the default JDK measurement uses no bundled font data.

## Open questions

The owners deferred all of these to their licence analysis ([decision 1414](../decisions/1414-owner-answers-after-m7.md)
item 16); they are still open.

1. **D12: does MIT stand?** The owners' review decides (plan §12). Points that bear on it: the jar carries data under
   MIT, Apache-2.0, the Bitstream Vera/Arev terms and OFL-1.1, each attributed; the POM now declares all four, each
   naming the parts it covers (decision 1418); MIT remains the licence of the project's own code.
2. **Font data under two font licences.** Both licences permit redistribution of the derived data bundled with
   software and forbid selling the font data by itself; the Bitstream/Arev terms add name and endorsement limits.
   Confirm that distributing derived metrics and outlines (not font files) under those terms, inside an MIT library
   consumed by Apache-2.0 projects, is acceptable to HL7.
3. **Brand logos in the community Material set** (`twitter`, `facebook`, `github_circle`, `google_chrome`, `linux`, …)
   are bundled for parity (decision 1355, kept by 1370). The MIT licence covers the vector files, not the trademarks;
   `THIRD-PARTY-NOTICES.md` says so. Owners may still choose to drop them.
4. **Apache-2.0 attribution for Google icons inside community icons** (1370 item 2: community icons that name Google as
   their original author stay); the notices carry Google's Apache-2.0 text.
5. **Committed oracle output.** The repository commits 5,835 SVG files generated by PlantUML from our own probe
   sources. They are test expectations, not shipped. Some include renderings of PlantUML's own bundled resources (for
   example material icons drawn by the oracle as PNG data URIs). The one crash report among them was reduced to its
   error status by decision 1418, so no committed file names the reference tool's internal classes; the original
   remains in git history. Confirm that keeping generated
   output in the repository raises no licence issue.
6. **Corpus.** Corpus files are never committed, and 130 of 232 source repositories state no licence; specs and
   decision records cite corpus file names and short fragments. Confirm this is acceptable for a public repository.
7. **Archimate `.puml` files** are third-party PlantUML-language source shipped verbatim under MIT; the notice carries
   the upstream copyright. Awaiting the owners' licence analysis
   ([1414](../decisions/1414-owner-answers-after-m7.md) item 16).
