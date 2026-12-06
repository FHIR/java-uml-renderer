# 1426 Summary of the owner answers pass, and what is still open

Date 2026-12-05. Documentation session (final docs package of the pass), from dev `f0d703f3` ("Record the platform
information in the committed corpus baseline"). No application code, test, baseline or test data changed and the
oracle was not run; the corpus run quoted below is the orchestrator's integration run. This record indexes the pass
that carried out the owners' answers of [decision 1414](1414-owner-answers-after-m7.md) to the questions of
[decision 1409](1409-m7-hardening-round-status.md#owner-decisions-needed), gives the measured counts, and collects in one
place every owner confirmation or decision the pass left open.

## The pass, by record

First-parent history of dev from `ce055516` (the 1414 record) to `f0d703f3`:

| 1414 item | Record | What it did | Merge (first parent) |
|-|-|-|-|
| 11, 13 | [1418](1418-pom-licences-and-crash-report-svg.md) | The parent POM lists four licences (MIT, Apache-2.0, Bitstream-Vera, OFL-1.1), each naming what it covers; the ACT-04 crash report reduced to its error status; `ParentPomLicencesTest`, `CommittedOracleOutputTest` | `05a61c0e`, review follow-ups `12277f37` |
| 18 | [1415](1415-comparator-and-merge-gap-fixes.md) | `compare_hosts.py` checks image inventories, digest names and tier consistency against the expected scorecard; the merge refuses duplicate JSON keys; the owners' cross-host commands | `11be1cd7` |
| 17 | [1417](1417-image-name-clash-spec.md) | Spec session on image names: the command line counts images, not blocks; clashes are last-wins and silent in the oracle; [spec/image-names.md](../spec/image-names.md), 16 cases in `testdata/features/errors/` | `08acf630` |
| 5 | [1419](1419-font-dependent-test-evidence.md) | `FontEvidence` JUnit extension and the `MeasurementObserver` seam: a failing font-dependent test logs `FONT-EVIDENCE ` lines and writes `target/font-evidence/`; `HostIdentity` moved to `tools/java-test-support/` | `9674b7b7` |
| 17 | [1420](1420-implement-image-name-clash-handling.md) | `ImageNames.Counter`, the start token to the first white space, last-wins with a warning, case-only warning, CLI warnings across files; error suite 109 of 119 at T0 | `e05d5c79` |
| 1, 2, 3 | [1416](1416-layout-budget-and-limits.md) | Description, state and legacy activity diagrams over budget fail with the budget error; every family parser and probe polls the block deadline (`LayoutClock.polled`); `Limits.maxIdChars`; item 3 was already in place (1411) | `a1c7529d` |
| 14 | [1425](1425-rename-path-and-sprite-reader-classes.md) | `SvgPath` is `PathSegments`, `SpriteSvg` is `SpriteMarkupReader`; disclosure updated | `6f895f14`, scope correction `840c8ab0` |
| 6, 7 | [1421](1421-platform-information-in-the-baseline.md), [1422](1422-t3-near-miss-band.md) | Approval writes and requires the full platform block; `BASELINE-WITHOUT-PLATFORM` note for older baselines; the T3 near-miss band narrowed to one stored decimal (0.0001 at 0.90) after the locale dependence of the raster worker was found and pinned | `995d4b0c` |
| 8 | [1423](1423-cli-font-metrics-limits-clock-options.md) | CLI options `--built-in-font-metrics`, `--clock <instant>` and one option per `Limits` setting; `MainOptionsTest` | `402bdedc` |
| 12 | [1424](1424-diagnostic-wording.md) | 11 short functional labels kept, 19 longer templates (27 sites) reworded; `ErrorSuiteTest#longerDiagnosticsUseOurOwnWording` | `216b53ed` |
| 6 | — | The committed baseline re-approved on the macOS reference host: `oracle.host` with host id `macosx-aarch64-bb6b15a7138c`, OS, architecture, Java vendor and version; no case, tier or score changed | `f0d703f3` |
| 9, 10, 15, 16 | — | No work: no other faces or scripts; built-in metrics stay a diagnostic; the probe-only kind entries and the three library names kept as disclosed; the licence questions deferred to the owners' licence analysis | — |
| 4 | — | Owner action: the Linux and Windows runs, now unblocked (below) | — |

Item 17's other parts: D10 is confirmed (moved to the Answered table of [plan §12](../plan.md#12-open-decisions) by
this record), the guide stays in `docs/user/`, and plan §10 item 7 now requires keeping `docs/user/` current.

## This documentation package

- [AGENTS.md](../../AGENTS.md): status, the `tools/java-test-support/` layout row, the baseline and CLI rows, the test
  counts below, the baseline's platform information and the near-miss band in the Test section, the `FONT-EVIDENCE `
  lines and the CLI options.
- [features.md](../features.md): SRC-02, SRC-03, SRC-04, the new SRC-12, ERR-06, API-06 and TXT-01, verified against
  the feature-case scorecard of this session's `./mvnw verify` (`scorecard-features-errors.json`: the 2 `SRC-02-*`,
  5 `SRC-04-*`, 6 `SRC-12-*` and 7 `ERR-06-*` cases in `features/errors` pass T0 to T2; feature T3 is not measured);
  an intro paragraph for the pass. SEC-02, PRE-10 and the T3 band line were already edited by 1416, 1424 and 1422 and
  were checked against the code (`Limits.maxIdChars`, `Themes` wording, `Scorecard.t3Band`). SRC-04 stays
  `In progress`: `newpage` in a class diagram is `Syntax Error?` where PlantUML draws one image (1420).
- [roadmap.md](../roadmap.md): status line, the M7 row (7.3 to 7.6) and the corpus paragraph.
- [plan.md](../plan.md) §12: D10 answered.
- [docs/handover/](../handover/README.md): refreshed from `5dc0b0dd` to `f0d703f3`. 258 of 671 line anchors re-mapped
  by a line diff of each changed file; 662 re-mapped anchors hit the identical line, 5 the same declaration with a new
  signature, 4 were fixed by hand. The SRC-02 to SRC-04, SRC-12, ERR-06, API-06 and SEC-02 rows rewritten by hand;
  coverage over 269 IDs. Code map: sizes at the new commit, the `MeasurementObserver` seam, `LayoutClock` additions and
  the polled line list, `Limits.maxIdChars`, `NameBudget`, `ImageNames.Counter` and the start token, `PathSegments` and
  `SpriteMarkupReader`, the CLI options and `MainOptionsTest`, the scorecard's band and platform fields and the shared
  band fixture, `tools/java-test-support/`, and the `compare_hosts.py` and `merge_scorecards.py` changes. Disclosures:
  the error texts (resolved by 1414 item 12 and 1424), the drawn warning texts (open, below), the crash report (resolved
  by 1418), the kind and library lists (kept, item 15), the records of the pass. Licences: the four POM licences, the
  reduced crash report, the open questions marked as deferred.
- [docs/user/](../user/README.md): checked for the limits, CLI options, image names, error messages, the near-miss
  band and the cross-platform page; one stale statement fixed (the committed baseline now records its platform).
- [Decision 1409](1409-m7-hardening-round-status.md) gets a status pointer to 1414 and this record;
  [decision 1402](1402-font-metrics-review-fixes.md) a pointer to 1418, which replaces its POM paragraph.

## Measurements

**Corpus**, measured by the orchestrator at the integration of the pass; read-only
`python3 tools/corpus/merge_scorecards.py --target <main checkout>/org.hl7.fhir.uml.conformance/target/conformance`
run in this session against that run (official output reached through a temporary symbolic link, removed afterwards):
exit 0, no `BASELINE-WITHOUT-PLATFORM`, `HOST:`, `NON-COMPARABLE`, `RETAINED-NEAR-MISS` or `FAIL` line.

| Tier | Before the pass (1409, 1414) | After the pass |
|-|-|-|
| T0 | 1,699 of 1,699 | 1,699 of 1,699 |
| T1 | 1,696 (2 failing, 1 partial exception) | 1,696 (the same 3) |
| T2 | 1,658 of the 1,659 not exceptions, plus 40 accepted | the same |
| T3 | 1,014 of 1,699; 973 of 1,658 rendered files | the same |

The 1,681 per-image SVG digests of the integration run equal those of the orchestrator's stored bundle from before
the pass (`scratch/1205-pass/baseline-bundle/`, compared in this session file by file: 1,681 of 1,681 identical). T3
image outcomes: 1,680 scored, 1 raster error.

| Family / type | T2 (files with an image) | T3 |
|-|-|-|
| GRAPH | 718 of 758 (40 accepted, 0 failing) | 193 of 758 |
| GRAPH / ACTIVITY | 11 of 11 | 0 of 11 |
| GRAPH / CLASS | 460 of 484 (24 accepted) | 151 of 484 |
| GRAPH / DESCRIPTION | 233 of 248 (15 accepted) | 41 of 248 |
| GRAPH / STATE | 14 of 15 (1 accepted) | 1 of 15 |
| RULE | 900 of 901 (1 failing) | 781 of 901 |
| RULE / ACTIVITY | 42 of 42 | 39 of 42 |
| RULE / JSON | 3 of 4 (1 failing) | 3 of 4 |
| RULE / MINDMAP | 91 of 91 | 91 of 91 |
| RULE / SEQUENCE | 762 of 762 | 646 of 762 |
| RULE / WBS | 1 of 1 | 1 of 1 |
| RULE / YAML | 1 of 1 | 1 of 1 |

**Tests**, measured in this session on macOS 27.2.1 aarch64, Microsoft JDK 21.0.6 (release 17), Maven 3.9.11:

- Plain `./mvnw verify` at `f0d703f3` (no corpus in the worktree): `BUILD SUCCESS` for all four reactor entries;
  core 1,196 tests (17 skipped), CLI 48, conformance 155 (12 skipped); zero `FONT-EVIDENCE ` lines. Before the pass:
  1,154 (17), 7 and 138 (12).
- With the corpus present (orchestrator's integration run): core 1,196 (1 skipped), CLI 48, conformance 155 (1
  skipped).
- `python3 tools/corpus/test_compare_hosts.py` 63 tests OK; `python3 tools/oracle/test_oracle_common.py` 3 OK;
  `cd tools/review && python3 -m unittest` 39 OK.
- `python3 tools/corpus/test_merge_scorecards.py`: 94 tests, **1 error**.
  `test_platform_field_lists_agree_with_the_java_host_identity` (decision 1421's parity check) reads `HostIdentity.java`
  under `org.hl7.fhir.uml.conformance/src/main/java/`, where decision 1419 moved it out to
  `tools/java-test-support/src/main/java/`. The two packages were merged separately and the Maven build does not run
  this Python suite, so the integration did not see it. The fix is one path in the test (follow-up below); this
  package changes no test.

**Links**, checked with a link checker kept outside the repository (the checks of decision 1409: relative links,
`#L` line anchors within the file, the method name on the anchored line where the link text is `Class.method` or
`Class#method`, heading anchors, back-quoted repository paths; validated on a probe page holding the pre-refresh
traceability rows, which it reports as stale):

| Scope | Files | Links | Line anchors | Method names checked | Heading anchors | Paths (git-ignored, counted only) | Broken |
|-|-:|-:|-:|-:|-:|-:|-:|
| `docs/handover/` | 22 | 3,756 | 699 | 613 | 37 | 145 (2) | 0 |
| `docs/user/` | 20 | 219 | 0 | 0 | 51 | 21 (1) | 0 |
| `docs/features.md`, `docs/roadmap.md`, `AGENTS.md` | 3 | 495 | 0 | 0 | 9 | 61 (10) | 0 |
| this record, decisions 1402 and 1409 | 3 | 77 | 0 | 0 | 16 | 33 (5) | 0 |

## Owner confirmation / decisions still open

Each item names the record that raised it. None blocks the Linux and Windows runs.

**Image names** ([1417](1417-image-name-clash-spec.md#owner-confirmation-needed), implemented by
[1420](1420-implement-image-name-clash-handling.md) as proposed):

1. **Across files: last or first wins.** The CLI writes in argument order, so the later file's image replaces the
   earlier one, with a warning naming both sources. The oracle races (with `--threads 1` the last wins); the publisher
   keeps the first, compared ignoring case, and warns.
2. **Within one source: last or first wins.** The library keeps the last image of a repeated name and warns, as the
   command line the templates ran (silently) did; today's publisher keeps the first. Once integrated, an IG would show
   the later diagram where it shows the earlier today.
3. **Names differing only in case** keep both images with a warning naming the first spelling; on a case-insensitive
   file system one replaces the other on disk. The publisher compares ignoring case and keeps the first.
4. **Folder names flattened:** `a/x` and `b/x` both give `x.svg` (the later wins, with a warning); the oracle writes
   two folders.
5. **A folder-only name counts as unnamed** (stem and unnamed counter); the oracle treats it as named.

Related follow-ups, not owner decisions: `newpage` in a class diagram (ours `Syntax Error?`, the oracle one image;
class spec owner); the oracle runner could refuse or report two outputs with the same base name in different
subfolders; a Linux observation of the case-only clash during the cross-host work, for the record; the publisher's
block numbering and first-wins (D14, at integration).

**Diagnostics** ([1424](1424-diagnostic-wording.md#drawn-warning-texts-that-match-the-oracles-svg-text---owner-decision)):

6. **The drawn warning texts that equal the oracle's SVG text**: the five reviewed banners (sequence `/` note-merge
   deprecation, legacy activity colour, `'skinparam ParticipantPadding' is ignored` with its style example,
   `'skinparam handwritten' is deprecated`, `'end group' is deprecated`), plus the activity opening-brace and
   multi-line colour notices and the JSON/YAML invalid-data notice. They are drawn content compared by T1. Keep and
   disclose them as compatibility content (recommended by 1424, and disclosed in
   [disclosures.md §4](../handover/disclosures.md#4-reference-tool-output-reproduced-in-code-and-data)), or reword them
   and accept and record the affected SVG and tier differences.

**Layout budget and limits** ([1416](1416-layout-budget-and-limits.md#second-review-round),
[1423](1423-cli-font-metrics-limits-clock-options.md#follow-ups-for-the-final-docs-pass)):

7. **Activity and sequence between parse and draw.** A block whose activity or sequence parse ends in time is drawn
   under the family's own layout budget even when the block deadline passes before the drawing starts
   (`GraphBudget1416Test.anActivityOrSequenceParsedInTimeIsDrawnAfterTheDeadline`). Should these two families also stop
   at the block deadline there?
8. **JSON and YAML over `maxElements`** are drawn as `Your data does not sound like JSON data` (or YAML) with no issue
   and exit status 0. Should they report the limit as an error?
9. **`maxOutputChars` and `maxNestingDepth` coverage:** `maxOutputChars` is not read by current-syntax activity,
   mindmap, WBS, JSON or YAML blocks; `maxNestingDepth` is not read by mindmap, WBS, JSON or YAML blocks. Should they
   read them? The user guide's error model describes the current behaviour.

A known bound, recorded and not a decision: one huge element overshoots the deadline by the time it takes (45 to 67 ms
measured for one note of 90,000 lines), because the deadline is read between lines and scene steps.

**Cross-platform** ([1397](1397-cross-platform-readiness.md#owner-action-the-single-unblock-step),
[1415](1415-comparator-and-merge-gap-fixes.md#owner-cross-host-runs), [1419](1419-font-dependent-test-evidence.md),
[1422](1422-t3-near-miss-band.md)):

10. **The Linux and Windows corpus runs** (1414 item 4; WP-7.3 and the WP-7.4 cross-host gate). Commands below.
11. **Linux CI evidence:** to see CLI and conformance evidence as well as core's, change the CI Maven step to
    `./mvnw verify -Dmaven.test.failure.ignore=true`; the flag lets Maven exit successfully after test failures, so the
    workflow then needs a separate failure check if it remains a gate (1419). Linux CI stays red until the
    cross-platform work (1414 item 5).
12. **A font-metrics sidecar** for expected text metrics (1419 "Owner decision needed"): 3,534 of 5,491 compared image
    records in the red simulation had an expected text without `textLength`, so the expected advance is
    `not recovered`, and families or styles outside the recorded reference metrics leave the line box and ascent
    undetermined. The owners can approve, in a decision record, a sidecar format and location that stores the JDK's
    width, line height and ascent per stored text run on the oracle host, bound to the SVG digest and the host and font
    fingerprints.
13. **A raster fingerprint in the T3 raster host** (1422 "Owner decision possible"): the worker would rasterise a fixed
    probe SVG and record a pixel hash, so a font rasteriser update makes T3 `NON-COMPARABLE` instead of failing the
    ratchet. It changes every baseline's raster host and needs a re-approval on each host. Until then 1422 describes
    the failure signature and the `--approve-host --force` escape after review.
14. **Per-host baselines** are reviewed by the owners before they are committed (1414 item 6, 1397).

**Hand-over and licences:**

15. **The clean-room analysis** of [docs/handover/](../handover/README.md) (WP-7.5), refreshed here.
16. **The licence questions** of [licences.md](../handover/licences.md#open-questions), deferred to the owners'
    licence analysis (1414 item 16): D12, the two font licences, brand logos in the community Material set, Apache-2.0
    attribution inside community icons, committed oracle output, corpus licensing, the verbatim Archimate files.

**Carried over from 1409, unchanged:** the deferred gate reviews (D16: the M5 stratified visual review and the M3/M4
reviews in `testdata/corpus/baseline/review/`); the stalled long-tail causes (D15: the three width-fit T1 files, the
JSON file `HL7/fhir-pacio-adi` `structure`, the nested-frame ranking, two activity `switch` cases); the release
(WP-7.7, D14); the statuses 1409 could not verify (ERR-03, the TXT and STY rows that read "official output pending",
the SEQ, CLS, MM and LAY rows, COM-11, COM-12, TXT-17, SRC-10).

**Follow-ups for the agents, not owner decisions:**

- Fix the path in `test_platform_field_lists_agree_with_the_java_host_identity` (`tools/corpus/test_merge_scorecards.py`)
  to read `HostIdentity.java` from `tools/java-test-support/src/main/java/org/hl7/fhir/uml/conformance/compare/`
  (measurements above).
- Two core test helpers lower-case with `toLowerCase()` instead of `toLowerCase(Locale.ROOT)` (`FeatureCaseTest` and
  `RichTextDump`), so `./mvnw verify` fails under a Turkish default locale (1422); fix if the owners want the build to
  be locale-independent.
- The oracle runner documentation could say that a forced re-run of ACT-04 writes the crash page again, which must
  then be reduced (1418).

## Owner commands for the Linux and Windows runs

From [decision 1397](1397-cross-platform-readiness.md#owner-action-the-single-unblock-step), verbatim; the built-in
commands are those of [decision 1415](1415-comparator-and-merge-gap-fixes.md#owner-cross-host-runs). Use one commit
at or after `f0d703f3` on all three machines (macOS reference, Linux, Windows), with PlantUML 1.2026.10; the
prerequisites and the macOS reference commands are in 1397.

### Linux

```sh
git clone https://github.com/GinoCanessa/java-uml-renderer.git jur && cd jur && git checkout <commit>
java -version; python3 --version
python3 tools/corpus/fetch.py && python3 tools/corpus/fetch.py --check
PLANTUML_JAR=/opt/plantuml/plantuml-1.2026.10.jar python3 tools/oracle/run corpus
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -Dmaven.test.failure.ignore=true 2>&1 | tee verify-linux.log
python3 tools/corpus/merge_scorecards.py 2>&1 | tee merge-linux.log
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false \
  -Dmaven.test.failure.ignore=true 2>&1 | tee verify-linux-builtin.log
fc-list > fonts-linux.txt
C=org.hl7.fhir.uml.conformance/target/conformance
tar czf results-linux.tgz $C/scorecard-corpus*.json $C/digests-corpus*.json $C/host-baseline-*.json \
  $C/built-in-font-metrics/scorecard-corpus*.json $C/built-in-font-metrics/digests-corpus*.json \
  */target/surefire-reports verify-linux.log verify-linux-builtin.log merge-linux.log fonts-linux.txt
```

### Windows (PowerShell)

```powershell
git clone -c core.autocrlf=false https://github.com/GinoCanessa/java-uml-renderer.git C:\jur
cd C:\jur; git checkout <commit>
java -version; py -3 --version
py -3 tools\corpus\fetch.py; py -3 tools\corpus\fetch.py --check
$env:PLANTUML_JAR = "C:\tools\plantuml-1.2026.10.jar"
py -3 tools\oracle\run corpus
$env:UML_CORPUS_DIR = "C:\jur\testdata\corpus"
.\mvnw.cmd verify "-Dmaven.test.failure.ignore=true" *>&1 | Tee-Object verify-windows.log
py -3 tools\corpus\merge_scorecards.py *>&1 | Tee-Object merge-windows.log
.\mvnw.cmd verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance "-Dconformance.builtInFontMetrics=true" `
  "-Dtest=*SuiteTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" `
  *>&1 | Tee-Object verify-windows-builtin.log
$C = "org.hl7.fhir.uml.conformance\target\conformance"
Compress-Archive -DestinationPath results-windows.zip -Path "$C\scorecard-corpus*.json", "$C\digests-corpus*.json",
  "$C\host-baseline-*.json", "$C\built-in-font-metrics", "org.hl7.fhir.uml.core\target\surefire-reports",
  "org.hl7.fhir.uml.conformance\target\surefire-reports", verify-windows.log, verify-windows-builtin.log,
  merge-windows.log
```

### Reading the results

`M`, `L` and `W` are the three collected `conformance` folders, as in 1397. Both built-in comparisons must report
`WP-7.4 cross-host gate met`.

```sh
python3 tools/corpus/compare_hosts.py M L --json linux-jdk.json
python3 tools/corpus/compare_hosts.py M W --json windows-jdk.json
python3 tools/corpus/compare_hosts.py M/built-in-font-metrics L/built-in-font-metrics --json linux-builtin.json
python3 tools/corpus/compare_hosts.py M/built-in-font-metrics W/built-in-font-metrics --json windows-builtin.json
```

### Where the font evidence appears

On a machine whose fonts differ from the reference host, the font-dependent tests fail in the default run (the
`-Dmaven.test.failure.ignore=true` above keeps the run going), and each failure prints its evidence (decision 1419):

- in the console log (`verify-linux.log`, `verify-windows.log`, and the CI log): lines containing `FONT-EVIDENCE `
  anywhere on the line, for example `rg 'FONT-EVIDENCE ' verify-linux.log` or
  `Select-String 'FONT-EVIDENCE ' verify-windows.log`; GitHub Actions prefixes a timestamp;
- per module, a run file under `org.hl7.fhir.uml.core/target/font-evidence/` and
  `org.hl7.fhir.uml.conformance/target/font-evidence/`, named on the first evidence record.

The archive commands of 1397 predate decision 1419 and do not collect `target/font-evidence/`. The logs carry the
bounded console evidence; to bring back the full run files too, add `*/target/font-evidence` to the Linux `tar`
command and `"org.hl7.fhir.uml.core\target\font-evidence", "org.hl7.fhir.uml.conformance\target\font-evidence"` to
the Windows `-Path` list.
