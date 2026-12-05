# 1418 List the bundled data licences in the POM and reduce the crash-report SVG

Date 2026-12-05. Carries out owner answers 11 and 13 of [decision 1414](1414-owner-answers-after-m7.md).

## 1. The POM lists every licence of the shipped artifacts (1414 item 11)

The parent `pom.xml` used to declare one `<license>`, MIT, with a comment explaining why
[decision 1402](1402-font-metrics-review-fixes.md) kept the bundled data's licences out of the list. The owners chose
the fuller declaration, so this record replaces that part of 1402. `<licenses>` now has four entries. Each entry has a
short XML comment and a `<comments>` element, which reaches the published metadata, naming the bundled data it covers:

| `<name>` | `<url>` | Covers (per `THIRD-PARTY-NOTICES.md`) |
|-|-|-|
| `MIT` | https://opensource.org/licenses/MIT | The project's own code and data; Archimate-PlantUML (library files and sprites), Open Iconic (icons), the community Material Design Icons (Templarian/MaterialDesign-SVG v2.1.19) |
| `Apache-2.0` | https://www.apache.org/licenses/LICENSE-2.0 | Google Material Design Icons drawings (`text/material/icons.tsv`, `source` column `google`) |
| `Bitstream-Vera` | https://github.com/dejavu-fonts/dejavu-fonts/blob/version_2_37/LICENSE | DejaVu Fonts 2.37 derived metrics, `text/fontmetrics/set-1/` (Bitstream Vera and Arev font licences; DejaVu changes in the public domain) |
| `OFL-1.1` | https://opensource.org/licenses/OFL-1.1 | Liberation Fonts 2.1.5 derived metrics, `text/fontmetrics/set-2/` |

- The names are SPDX identifiers. SPDX has no single identifier for the DejaVu licence file, which joins the
  Bitstream Vera terms, the Arev terms and a public-domain grant. The entry therefore uses `Bitstream-Vera` and links to
  the upstream `LICENSE` at the pinned tag, which holds all three texts. The comment names the Arev terms. The link
  was checked to exist at that tag. The project's MIT and the third-party MIT works share one entry, so MIT is not
  listed twice.
- The comment above `<licenses>` says the entries are cumulative and each covers only the parts it names. It is not a
  choice among licences, which was 1402's concern. The verbatim texts stay in `META-INF/THIRD-PARTY-NOTICES.md`.
- No module POM declares `<licenses>`, so core, CLI and conformance all inherit the same list. The CLI does not
  shade core, so the core jar is the only artifact that carries bundled data.
  `./mvnw help:effective-pom -pl org.hl7.fhir.uml.core` shows all four entries.
- The four bundled works match the notices: each row's licence agrees with its section and with the upstream licence
  files checked out locally (Open Iconic `ICON-LICENSE`, MaterialDesign-SVG, material-design-icons). No inconsistency
  was found, and `THIRD-PARTY-NOTICES.md` is unchanged. The test-only Batik dependencies are not shipped and are not
  listed.
- `ParentPomLicencesTest` (conformance) checks the four names, in order, and that each has an https URL. It fails on
  the previous POM, which had one entry.

## 2. The ACT-04/i crash report holds the error status only (1414 item 13)

`testdata/features/activity/ACT-04-switch/official/i.svg` was the oracle's crash page for a `switch` with no `case`
(14,540 bytes). It held a JDK index-out-of-bounds message, runtime and environment details, a contact address, an
embedded raster image and 38 stack frames, most of them naming the reference tool's internal packages and classes.

**How the case uses it.** The comparator reads the file list of `official/`, the `status` and the first reported error
line of `oracle.json` here; it never opens the crash page. Our renderer reports the error `A switch needs at least one case` and draws no image
([decision 0360](0360-activity-loop-edges-and-empty-switch.md), spec/activity.md section 1.2). ACT-04 is therefore
missing image `i` and fails every tier, as `ActivitySuiteTest`'s floors already allow. No comparator code reads the
content of this page. For the case to stay as it was, the file must exist. Its content does not matter.

**Replacement.** A 742-byte SVG with the same root element shape, the oracle's version processing instruction and two
text lines: the generic error marker `An error has occurred` and the line `PlantUML (1.2026.10) has crashed.`, which
names the tool only by its public name and version. An XML comment in the file says it was reduced and why. The
`bytes` and `sha256` of `i.svg` in the case's `oracle.json` now describe the committed file. Status (`error`), error
line, version and source hashes are unchanged. ACT-04 keeps its ten images, its status and its tier results. The
`ours/` snapshots are unchanged.

`CommittedOracleOutputTest` (conformance) scans every committed `official/*.svg` (features, publisher and conformance
fixtures) for a Java stack frame, a qualified method followed by `(Name.java:N)`. It fails on the previous file with
38 matches and passes on the 5,783 committed official images.

**Caveat.** `tools/oracle/run` skips the case while its `expanded_sha256` and environment are unchanged. A forced or
version-changing re-run would write the crash page again. Whoever re-runs the oracle must reduce it the same way.

## 3. Repository sweep

`git grep -I -E` over all tracked files, counting hits with the patterns written generically here:

| Pattern (generic) | Hits | Verdict |
|-|-:|-|
| The reference tool's Java package prefix | 7 in 6 files | All legitimate: the enforcer rule in `pom.xml` and its descriptions (AGENTS.md, plan, decision 0001, handover code map and disclosures), and plan section 1's list of the consumers' current dependency coordinates |
| Stack frame line prefix `at` + that prefix; `Exception in thread`; `.java:N)` frame suffix; `java.base/` frames | 0 | None |
| The reference tool's diagram-system, graphics-context, entity-model, activity-tile and drawing-library internal names | 0 | None |
| Text-block class name | 92 in 39 files | All are our own class `TextBlockLayout` (core `text` package) and references to it |
| The bundled layout engine's capitalised name | 28 in 22 files | Its public, documented name (selected by a documented pragma, and recorded as `layout_engine` in every `oracle.json`); no internals |
| `java.lang.*Exception` | 3 in 3 files | spec/font-metrics.md quotes our own internal-error text. spec/sequence.md and the `SEQ-06-participant-multiline-body` `oracle.json` quote a one-line oracle error status that names a JDK exception class. That is the error status itself, with no frames and no reference-tool class, so it is left as is |
| Crash or error-page text (`has crashed`, `An error has occurred`) | 1 file | Only the reduced ACT-04/i |
| Prose mentions of stack traces or crashes in docs and tools | about 30 lines | All describe behaviour without quoting frames or class names, such as spec/stdlib.md's note that a stack trace appeared on stderr |

Separately, every tracked `.svg` (11,316, of which 5,783 are under an `official/` directory) was scanned. The scan
looked at `<text>` content for `.java`, `Exception`, `has crashed`, `An error has occurred`, the package prefix and
the oracle's contact address, and at raw content for frames, the package prefix and `Exception`. Only the reduced
ACT-04/i matches, on its two status lines. No other official SVG is an error or crash page holding a stack trace or
internal names. No oracle output had to be listed as impossible to reduce.

## Verification

Run on 2026-12-05 on macOS arm64 with JDK 21, Maven 3.9.11 via the wrapper, no corpus in the checkout.

- `./mvnw help:effective-pom -pl org.hl7.fhir.uml.core` lists the four licences.
- With the previous `pom.xml` and `i.svg` restored, `./mvnw verify -pl org.hl7.fhir.uml.conformance -am
  -Dtest='ParentPomLicencesTest,CommittedOracleOutputTest' -Dsurefire.failIfNoSpecifiedTests=false` failed both tests:
  one licence `MIT License` instead of four, and ACT-04/i holding stack frames. With the new files both pass.
- `./mvnw verify` passed all four reactor entries. Core reported 1,154 tests with 17 skipped, CLI 7, and conformance
  140 with 12 skipped. Conformance counts the two new tests. The licence-header plugin and the enforcer pass.

## Follow-ups for the final docs pass

- `docs/handover/licences.md`, section "The project's own licence": the POM now declares four `<license>` entries (MIT,
  Apache-2.0, Bitstream-Vera with the DejaVu `LICENSE` link, OFL-1.1), each naming the data it covers, per 1414 item 11
  and this record. It no longer declares only MIT. Open question 1's "the POM declares only MIT with an explanatory
  comment" needs the same update. Open question 5's "and one crash report" should say that the crash report was reduced to its
  error status.
- `docs/handover/disclosures.md` (around line 222) and decision 1407 item 2's present-tense description: the crash
  report image no longer shows a stack trace. It holds the error status only (this record).
- AGENTS.md test counts: conformance now reports 140 tests (12 skipped without the corpus), up from 138, because of
  `ParentPomLicencesTest` and `CommittedOracleOutputTest`.
- The oracle runner documentation (or `tools/oracle/run`) could note that a re-run of ACT-04 restores the crash page,
  which must then be reduced again (section 2, caveat).

## Review follow-up

Both review passes found no blocker. The orchestrator made three small changes: `CommittedOracleOutputTest` also
fails when an official image or its `oracle.json` contains the reference tool's package prefix (assembled in the test
so the file names no internal class); `ParentPomLicencesTest` reads only the `<license>` elements under
`/project/licenses`; and the paragraph above now says the comparator also reads the first reported error line. The
handover documents named under "Follow-ups for the final docs pass" are updated in the final docs package.
