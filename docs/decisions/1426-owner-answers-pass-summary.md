# 1426 Summary of the owner answers pass, and what is still open

Date 2026-12-05. Documentation session (final docs package of the pass), from dev `f0d703f3` ("Record the platform
information in the committed corpus baseline"); revised in a docs fix round from dev `abc5aad3` ("Check every
committed oracle.json for stack frames and tool names"). No application code, test, baseline or test data changed and the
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
- [docs/handover/](../handover/README.md): refreshed from `5dc0b0dd` to `f0d703f3`. line anchors re-mapped by a
  line diff of each changed file (258 of the 671 anchors moved); of the 671 anchors after re-mapping, 662 hit the
  identical line, 5 the same declaration with a new signature, and 4 were fixed by hand. The SRC-02 to SRC-04, SRC-12, ERR-06, API-06 and SEC-02 rows rewritten by hand;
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
- Docs fix round, from `abc5aad3`: the owner commands below rewritten as two complete scripts (1397 gets a one-line
  pointer to them); the band-widening alternative beside item 13; the measurements give the commit of each count;
  [decision 1407](1407-handover-package.md) gets a pointer to 1418 at the crash-report finding; SRC-12 reads "Done
  (as specified; owner confirmation open, 1426)" in features.md and the traceability pages; three plan.md heading
  links fixed; the disclosures say exactly what `CommittedOracleOutputTest` reads (it was extended in `abc5aad3`);
  AGENTS.md gives the counts for the three corpus setups and what the default `merge_scorecards.py` writes; the
  cross-platform user page says which baseline each tier is checked against and what is written where; licences.md
  open question 7 awaits the owners' licence analysis; the roadmap's graph T2 wording.

## Measurements

**Corpus**, measured by the orchestrator at the integration of the pass, on the code of `216b53ed` (the last code
merge; its scorecards are dated just after it, and `f0d703f3` changed only the baseline); read-only
`python3 tools/corpus/merge_scorecards.py --target <main checkout>/org.hl7.fhir.uml.conformance/target/conformance`
run in this session at `f0d703f3` against that run (official output reached through a temporary symbolic link, removed afterwards):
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
- With `UML_CORPUS_DIR` set (the orchestrator's integration run above, code of `216b53ed`): core 1,196 (1 skipped), CLI 48,
  conformance 155 (1 skipped).
- Plain `./mvnw verify` at `abc5aad3` with a copy of the corpus in the worktree's `testdata/corpus/src/` and
  `official/` and no `UML_CORPUS_DIR` (core finds the corpus there, conformance does not): `BUILD SUCCESS`; core
  1,196 (1 skipped), CLI 48, conformance 155 (12 skipped); zero `FONT-EVIDENCE ` lines. The copy was removed
  afterwards. (Symbolic links in place of the copy do not work: core's corpus tests then find no files and fail.)
- At `abc5aad3`, Python 3.14.3: `python3 tools/corpus/test_compare_hosts.py` 64 tests OK (63 at `f0d703f3`;
  `d22e8c67` added one); `python3 tools/corpus/test_merge_scorecards.py` 94 OK; `python3
  tools/oracle/test_oracle_common.py` 3 OK; `cd tools/review && python3 -m unittest` 39 OK.
- `python3 tools/corpus/test_merge_scorecards.py` at `f0d703f3`: 94 tests, 1 error.
  `test_platform_field_lists_agree_with_the_java_host_identity` (decision 1421's parity check) read `HostIdentity.java`
  under `org.hl7.fhir.uml.conformance/src/main/java/`, where decision 1419 moved it out to
  `tools/java-test-support/src/main/java/`. The Maven build does not run this Python suite, so the integration did not
  see it. Fixed by the orchestrator in `d22e8c67` (94 tests OK).

**Links**, checked with a link checker kept outside the repository (the checks of decision 1409: relative links,
`#L` line anchors within the file, the method name on the anchored line where the link text is `Class.method` or
`Class#method`, heading anchors, back-quoted repository paths; validated on a probe page holding the pre-refresh
traceability rows, which it reports as stale):

| Scope | Files | Links | Line anchors | Method names checked | Heading anchors | Paths (git-ignored, counted only) | Broken |
|-|-:|-:|-:|-:|-:|-:|-:|
| `docs/handover/` | 22 | 3,757 | 699 | 613 | 37 | 148 (3) | 0 |
| `docs/user/` | 20 | 219 | 0 | 0 | 51 | 21 (1) | 0 |
| `docs/features.md`, `docs/roadmap.md`, `AGENTS.md` | 3 | 495 | 0 | 0 | 10 | 62 (11) | 0 |
| this record, decisions 1397, 1402, 1407 and 1409 | 5 | 109 | 0 | 0 | 23 | 57 (16) | 0 |
| `docs/plan.md` | 1 | 57 | 0 | 0 | 30 | 33 (5) | 0 links; 2 paths |

Counts after the docs fix round, at `abc5aad3` plus its edits. `docs/plan.md` was checked in that round: its three
links to §7.2 and §7.3 named anchors that GitHub does not generate (`#72-oracle-runner`, `#73-comparator`) and now
name the generated ones. The 2 path findings in it are the back-quoted publisher documents 03-repository-tour.md and
11-feature-map.md in work package 6.5 (plan §9), files of the publisher repository, not of this one. No handover line
anchor points into a file changed between `f0d703f3` and `abc5aad3`.

## Owner confirmation / decisions still open

**Answered 2026-12-06 in [decision 1427](1427-owner-answers-after-1426.md)** (items 1 to 9 and 11 to 14; items 10, 15 and 16
stay open).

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
    ratchet. It changes every baseline's raster host and needs a re-approval on each host. The alternative is to widen
    the near-miss band again: change `Scorecard.t3Band` (conformance) and `t3_band` in
    `tools/corpus/merge_scorecards.py` together, with the shared fixture
    `org.hl7.fhir.uml.conformance/src/test/resources/t3-near-miss-band.json` and the two tests it drives
    (`ScorecardAndCliTest.theNearMissBandIsOneStoredDecimalAndAgreesWithTheMerge` and
    `test_the_band_is_one_stored_decimal_and_agrees_with_the_java_scorecard`); a wider band tolerates small rasteriser
    drift without a new host field, at the cost of retaining larger T3 score drops. Until the owners choose, 1422
    describes the failure signature and the `--approve-host --force` escape after review.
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

- The two core test helpers that lower-cased without a locale (`FeatureCaseTest`, `RichTextDump`) now use
  `Locale.ROOT` (orchestrator, after 1426), so the build no longer depends on the default locale for them.
- `d22e8c67` also lets a digest image name hold consecutive dots or colons (`@startuml report..draft`), found by the
  final review; the separator checks stay.
- The oracle runner documentation could say that a forced re-run of ACT-04 writes the crash page again, which must
  then be reduced (1418).

## Owner commands for the Linux and Windows runs

> **Superseded (2026-12-06) by [1435](1435-host-run-scripts-in-the-repository.md):** run
> `tools/corpus/host-runs/run-host.sh` (macOS, Linux) or `run-host.ps1` (Windows) from a clone, then
> `compare.sh`. The scripts below clone the repository themselves and predate 1433: their oracle step needs
> `--no-font-metrics` to start.

These scripts carry out the runs of [decision 1397](1397-cross-platform-readiness.md#owner-action-the-single-unblock-step),
with the built-in run of [decision 1415](1415-comparator-and-merge-gap-fixes.md#owner-cross-host-runs) and the font
evidence of [decision 1419](1419-font-dependent-test-evidence.md). They replace the archive commands of 1397, which
predate 1419 and collect each module's test reports once, after the built-in run has overwritten part of them. The
prerequisites (JDK 17 or later, Python 3.9 or later, Git, network access, PlantUML 1.2026.10 as a jar, no extra
fonts) and the macOS reference commands are in 1397.

**Which commit.** Use one commit on all three machines (macOS reference, Linux, Windows), at or after the commit that
merges this record into dev (`git log --oneline --grep 1426 origin/dev` in a clone). This revision of the record was
written from dev `abc5aad3`.

**What each script does.** It clones the repository, records the tool versions, fetches the corpus and checks it,
regenerates the oracle output with the local PlantUML, then makes the two corpus runs:

1. the default run (`./mvnw verify -Dmaven.test.failure.ignore=true` with `UML_CORPUS_DIR` set; text measured with
   the JDK; WP-7.3), followed by the merge check `merge_scorecards.py`, which on a host other than the baseline's
   writes the candidate `org.hl7.fhir.uml.conformance/target/conformance/host-baseline-<host id>.json`;
2. the built-in run (`-Dconformance.builtInFontMetrics=true`, the conformance suites only; WP-7.4), followed by
   `merge_scorecards.py --target .../built-in-font-metrics`, which checks coverage only.

After each run it copies `org.hl7.fhir.uml.conformance/target/conformance/` (with the candidate) to `jdk/conformance`
or `builtin/conformance` in the results folder, and moves each module's `target/surefire-reports/` and
`target/font-evidence/` there under the module's name, so the two runs' reports never mix. The console logs go to the
same folder; at the end the folder is archived.

It stops on a failed clone, checkout, fetch, corpus check or oracle run, and on a Maven build error (compilation,
enforcer). Test failures do not stop it (`-Dmaven.test.failure.ignore=true`): on a machine whose fonts differ from the
reference host the font-dependent tests fail, and their evidence is the point of the run. The merge check's exit status
is written to its log and does not stop it either: 1 means T0 or T1 differ from the committed baseline, or a coverage
error, which is itself the evidence. Do not run `--approve-host` on these machines; per-host baselines are reviewed
by the owners first (item 14).

### Linux

Save as `run-linux.sh` in an empty folder and run `bash run-linux.sh <commit>`; set `PLANTUML_JAR` first if the jar
is not at `/opt/plantuml/plantuml-1.2026.10.jar`. Bring back `results-linux.tgz`.

```bash
#!/usr/bin/env bash
# Linux corpus runs (decisions 1397, 1415, 1419, 1426). Save as run-linux.sh in an empty folder, then:
#   bash run-linux.sh <commit>
set -euo pipefail
COMMIT=${1:?usage: bash run-linux.sh <commit>}
export PLANTUML_JAR=${PLANTUML_JAR:-/opt/plantuml/plantuml-1.2026.10.jar}

mkdir results-linux
R=$PWD/results-linux
git clone https://github.com/GinoCanessa/java-uml-renderer.git jur
cd jur
git checkout "$COMMIT"
{ git rev-parse HEAD; java -version; python3 --version; ./mvnw -v; } 2>&1 | tee "$R/versions.txt"
fc-list > "$R/fonts-linux.txt"

python3 tools/corpus/fetch.py 2>&1 | tee "$R/fetch.log"
python3 tools/corpus/fetch.py --check 2>&1 | tee "$R/fetch-check.log"
python3 tools/oracle/run corpus 2>&1 | tee "$R/oracle.log"

export UML_CORPUS_DIR=$PWD/testdata/corpus
C=org.hl7.fhir.uml.conformance/target/conformance

save_run() {  # $1 = jdk or builtin: copy the result folder, move this run's evidence folders out of target/
  mkdir "$R/$1"
  cp -R "$C" "$R/$1/conformance"
  for m in org.hl7.fhir.uml.core org.hl7.fhir.uml.cli org.hl7.fhir.uml.conformance; do
    if [ -d "$m/target/surefire-reports" ]; then mv "$m/target/surefire-reports" "$R/$1/$m-surefire-reports"; fi
    if [ -d "$m/target/font-evidence" ]; then mv "$m/target/font-evidence" "$R/$1/$m-font-evidence"; fi
  done
}

# Run 1: default mode (JDK font metrics, WP-7.3). Test failures are recorded; a build error stops the script.
./mvnw verify -Dmaven.test.failure.ignore=true 2>&1 | tee "$R/verify-jdk.log"
status=0
python3 tools/corpus/merge_scorecards.py 2>&1 | tee "$R/merge-jdk.log" || status=$?
echo "merge_scorecards.py exit status $status" | tee -a "$R/merge-jdk.log"
save_run jdk

# Run 2: built-in font metrics (WP-7.4); writes only target/conformance/built-in-font-metrics/.
./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false \
  -Dmaven.test.failure.ignore=true 2>&1 | tee "$R/verify-builtin.log"
status=0
python3 tools/corpus/merge_scorecards.py --target "$C/built-in-font-metrics" 2>&1 \
  | tee "$R/merge-builtin.log" || status=$?
echo "merge_scorecards.py exit status $status" | tee -a "$R/merge-builtin.log"
save_run builtin

cd ..
tar czf results-linux.tgz results-linux
echo "Bring back results-linux.tgz"
```

### Windows (PowerShell)

Save as `run-windows.ps1` and run `powershell -ExecutionPolicy Bypass -File run-windows.ps1 <commit>` (or `pwsh`
instead of `powershell`). It clones to `C:\jur`, because the deepest `official/` paths are about 230 characters below
the repository root ([tools/oracle/README.md](../../tools/oracle/README.md) "Windows"), and writes `C:\results-windows`
and `C:\results-windows.zip`; set `PLANTUML_JAR` first if the jar is not at `C:\tools\plantuml-1.2026.10.jar`. Bring
back `C:\results-windows.zip`. Windows PowerShell 5.1 writes the `Tee-Object` logs as UTF-16, which `Select-String`
and `rg` read.

```powershell
# Windows corpus runs (decisions 1397, 1415, 1419, 1426). Save as run-windows.ps1, then:
#   powershell -ExecutionPolicy Bypass -File run-windows.ps1 <commit>
param([Parameter(Mandatory = $true)][string]$Commit)
if (-not $env:PLANTUML_JAR) { $env:PLANTUML_JAR = "C:\tools\plantuml-1.2026.10.jar" }
function Check([string]$What) {
  if ($LASTEXITCODE -ne 0) { throw "$What failed with exit status $LASTEXITCODE" }
}

$R = "C:\results-windows"
New-Item -ItemType Directory $R -ErrorAction Stop | Out-Null
git clone -c core.autocrlf=false https://github.com/GinoCanessa/java-uml-renderer.git C:\jur; Check "git clone"
Set-Location C:\jur
git checkout $Commit; Check "git checkout"
& { git rev-parse HEAD; java -version; py -3 --version; .\mvnw.cmd -v } *>&1 | Tee-Object "$R\versions.txt"
Check "version probe"

py -3 tools\corpus\fetch.py *>&1 | Tee-Object "$R\fetch.log"; Check "fetch.py"
py -3 tools\corpus\fetch.py --check *>&1 | Tee-Object "$R\fetch-check.log"; Check "fetch.py --check"
py -3 tools\oracle\run corpus *>&1 | Tee-Object "$R\oracle.log"; Check "oracle run"

$env:UML_CORPUS_DIR = "C:\jur\testdata\corpus"
$C = "org.hl7.fhir.uml.conformance\target\conformance"

function Save-Run([string]$Mode) {
  # copy the result folder, move this run's evidence folders out of target\
  $D = Join-Path $R $Mode
  New-Item -ItemType Directory $D -ErrorAction Stop | Out-Null
  Copy-Item -Recurse $C (Join-Path $D "conformance") -ErrorAction Stop
  foreach ($m in "org.hl7.fhir.uml.core", "org.hl7.fhir.uml.cli", "org.hl7.fhir.uml.conformance") {
    foreach ($f in "surefire-reports", "font-evidence") {
      if (Test-Path "$m\target\$f") { Move-Item "$m\target\$f" (Join-Path $D "$m-$f") -ErrorAction Stop }
    }
  }
}

# Run 1: default mode (JDK font metrics, WP-7.3). Test failures are recorded; a build error stops the script.
.\mvnw.cmd verify "-Dmaven.test.failure.ignore=true" *>&1 | Tee-Object "$R\verify-jdk.log"
Check "mvnw verify (default mode)"
py -3 tools\corpus\merge_scorecards.py *>&1 | Tee-Object "$R\merge-jdk.log"
"merge_scorecards.py exit status $LASTEXITCODE" | Tee-Object "$R\merge-jdk-status.txt"
Save-Run "jdk"

# Run 2: built-in font metrics (WP-7.4); writes only target\conformance\built-in-font-metrics\.
.\mvnw.cmd verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance "-Dconformance.builtInFontMetrics=true" `
  "-Dtest=*SuiteTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" `
  *>&1 | Tee-Object "$R\verify-builtin.log"
Check "mvnw verify (built-in font metrics)"
py -3 tools\corpus\merge_scorecards.py --target "$C\built-in-font-metrics" *>&1 | Tee-Object "$R\merge-builtin.log"
"merge_scorecards.py exit status $LASTEXITCODE" | Tee-Object "$R\merge-builtin-status.txt"
Save-Run "builtin"

Set-Location C:\
Compress-Archive -Path $R -DestinationPath C:\results-windows.zip -ErrorAction Stop
"Bring back C:\results-windows.zip"
```

The PowerShell `-D` arguments are quoted because PowerShell would otherwise split them at the dot (1397).

**Verification of these scripts.** Every option was checked against decisions 1397, 1415 and 1419, the `--help` of
`tools/corpus/fetch.py`, `merge_scorecards.py` and `compare_hosts.py`, and
[tools/oracle/README.md](../../tools/oracle/README.md) (`run corpus`, `PLANTUML_JAR`, `py -3` on Windows). The Linux
script passes `bash -n` on this macOS host (GNU bash 3.2), and its exit-status handling and `save_run` were exercised
with stand-in commands and folders: a failing merge check is logged and the script goes on, any other failing pipeline
stops it. The clone, fetch, oracle and corpus steps were not run here (no oracle or corpus runs in this session).
PowerShell is not available on this host, so the Windows script was not run or syntax-checked.

### Reading the results

Unpack `results-linux.tgz` and `results-windows.zip` beside the macOS reference folder of 1397 (`results-macos`, the
copy of `target/conformance` after both macOS runs). Compare each mode with the same mode; both built-in comparisons
must report `WP-7.4 cross-host gate met`.

```sh
python3 tools/corpus/compare_hosts.py results-macos results-linux/jdk/conformance --json linux-jdk.json
python3 tools/corpus/compare_hosts.py results-macos results-windows/jdk/conformance --json windows-jdk.json
python3 tools/corpus/compare_hosts.py results-macos/built-in-font-metrics \
  results-linux/builtin/conformance/built-in-font-metrics --json linux-builtin.json
python3 tools/corpus/compare_hosts.py results-macos/built-in-font-metrics \
  results-windows/builtin/conformance/built-in-font-metrics --json windows-builtin.json
```

1397 "Reading the results" says what each verdict means. The candidate per-host baselines are
`results-linux/jdk/conformance/host-baseline-<host id>.json` and the Windows equivalent; `compare_hosts.py` also
accepts one as a side (with `--digests-a` or `--digests-b` naming the digests folder).

### Where the font evidence appears

On a machine whose fonts differ from the reference host, each failing font-dependent test prints its evidence
(decision 1419):

- in the console logs (`verify-jdk.log`, `verify-builtin.log` and the CI log): lines containing `FONT-EVIDENCE `
  anywhere on the line, for example `rg 'FONT-EVIDENCE ' results-linux/verify-jdk.log` or
  `Select-String 'FONT-EVIDENCE ' C:\results-windows\verify-jdk.log`; GitHub Actions prefixes a timestamp;
- as run files (`run-*.log`) in `jdk/org.hl7.fhir.uml.core-font-evidence/`,
  `jdk/org.hl7.fhir.uml.conformance-font-evidence/` and the same folders under `builtin/`, moved there from each
  module's `target/font-evidence/`. A folder is absent when the run had no evidence.
