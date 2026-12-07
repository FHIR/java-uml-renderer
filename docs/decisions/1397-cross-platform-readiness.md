# 1397 Cross-platform readiness: host-aware ratchet and output digests

Date 2026-12-05. **Status: readiness-blocked.** WP-7.3 of [plan §8 M7](../plan.md#m7--hardening-and-release)
("Cross-platform run (Linux, macOS, Windows): T0 and T1 identical everywhere; T2 differences explained by fonts"),
with [plan §6.4](../plan.md#64-text-measurement), D7, and the cross-host gate of WP-7.4. First implemented from dev
`06f58309`, then ported onto dev `6c1e59a0`, after the T3 ratchet rounds
([1398](1398-t3-metric-review-fixes.md), [1399](1399-t3-ratchet-and-background-fixes.md),
[1403](1403-t3-ratchet-semantics.md), [1404](1404-t3-ratchet-parity-and-drift-band.md)) and the opt-in built-in
font metrics ([1395](1395-font-metrics-design.md), [1396](1396-font-metrics-implementation.md),
[1402](1402-font-metrics-review-fixes.md)). This record describes the merged behaviour. Everything that can be done
on the macOS development machine is done. The Linux and Windows runs need machines agents may not provision. The
single unblock step is the [owner action](#owner-action-the-single-unblock-step) below. How to make plain
`./mvnw verify` pass on Linux CI is a separate [owner decision](#owner-decision-linux-ci-is-red).

## What was already known

- T3 was host-gated by [1371](1371-t3-rasterisation.md) and [1391](1391-final-review-fixes-t3.md): a different
  raster host (OS and version, architecture, JDK, Batik, Java font families) made T3 drops `NON-COMPARABLE`. T2 was
  not host-gated, and the corpus suites hold absolute T2 floors set on macOS.
- Since 1403 and 1404, T3 is a ratchet on the pass flag. A below-threshold score retains a baseline pass when it
  reaches max(0.895, stored score − 0.005) at the 0.90 threshold. A retained near-miss is reported
  (`RETAINED-NEAR-MISS`), stays a raw failure, and approving it needs `--retire-near-miss KEY`, which records it under
  `retiredNearMisses`. A run or suite scored under another T3 pass threshold than the baseline's is rejected, in Java
  and in Python.
- Since 1396 and 1402, `-Dconformance.builtInFontMetrics=true` with `UML_CORPUS_DIR` renders every corpus suite with
  the built-in tables and writes work files and scorecards to `target/conformance/built-in-font-metrics/`. That mode
  is a diagnostic: its floors and ratchet are skipped and the default merge never reads it.
- **Linux evidence exists.** The repository's CI (`ubuntu-latest`, Temurin 17) ran once, on dev `64a5e28b`
  (decision 1369, run 47455185016, 2026-12-05). `org.hl7.fhir.uml.core` failed with 59 failures and 1 error in
  1016 tests across 15 classes, and the CLI and conformance modules were skipped. Every failure pins a macOS JDK
  text metric. Two examples: sans-serif 14 px `Alice` measures 32.724 on macOS and 33.667 on the runner, and the
  13 px line height is 16.488 against 16.297. Plain `./mvnw verify` does not pass on Linux today; see the
  [owner decision](#owner-decision-linux-ci-is-red).

## Design

### Host identity

Every measured corpus scorecard records `oracle.host` (class `HostIdentity` in the conformance module):

| Field | Source | In the id |
|-|-|-|
| `os`, `arch` | `os.name`, `os.arch` | yes |
| `osVersion`, `javaVendor` | `os.version`, `java.vendor` | no |
| `javaVersion` | `java.runtime.version` | no (yes before [1410](1410-host-ratchet-and-gate-evidence-fixes.md)) |
| `fontFamiliesHash` | the JDK's installed font families (the T3 `fontListHash` of 1371) | yes |
| `fontMetrics` | the text measurement of the run: `jdk` by default, `builtin` in the corpus report mode of 1396 | yes |
| `fontMetricsHash` | SHA-256 over the width of a probe string and the line height, ascent and descent that the run's measurer reports for sans-serif, serif and monospace, plain, bold and italic, at 13 and 14 px: `JdkTextMeasurer` for `jdk`, `BuiltInTextMeasurer` for `builtin` (pinned as `d44db347…` in `HostIdentityTest`, the same on every host) | yes |
| `oracleVersion`, `oracleOs`, `oracleFontListHash` | the official output's `oracle.json` files (`oracleOs` is the system name only, such as `Darwin`) | yes |
| `oracleOsDetail`, `oracleJava` | the same, with release and machine | no |

The id is `<os>-<arch>-<12 hex>`, for example `macosx-aarch64-…`: a readable prefix and the start of a SHA-256 over
the identity fields, one `key=value` line each. **Corrected by [1410](1410-host-ratchet-and-gate-evidence-fixes.md):** as first merged, `javaVersion` was an
id field, so any JDK version change (a patch update such as 21.0.6 to 21.0.7 too) changed the id; this record said
that an OS or JDK-vendor update keeps it. Since 1410 the id fields are the T2 determinants only, the fields marked yes
above, so an OS or JDK update that leaves the font metrics and font families alone keeps the id; one that changes
them changes `fontMetricsHash` or `fontFamiliesHash`. Because `fontMetrics` is an id field, a built-in run never
shares an id, and so never a baseline, with a JDK run on the same machine. The T3 raster-host check of 1391 still
applies on top, so T3 stays comparable only on the same OS version, JDK version and Batik version.

### Ratchet

`tools/corpus/merge_scorecards.py` and the Java per-suite ratchet (`Scorecard.regressions(Path, …)`) decide alike:

| Run | T0, T1 | T2 | T3 | Writes |
|-|-|-|-|-|
| The committed baseline's host | ratchet against the committed baseline | ratchet | ratchet with the near-miss band, `RETAINED-NEAR-MISS`, `--retire-near-miss`; `NON-COMPARABLE` on another raster host (1391) | `--approve`: the committed baseline |
| Another host, `hosts/<id>.json` committed | **identical** to the committed baseline (Python; Java: no drop) | ratchet against `hosts/<id>.json` | the same T3 rules against `hosts/<id>.json` | candidate; `--approve-host`: `hosts/<id>.json` |
| Another host, no `hosts/<id>.json` | **identical** to the committed baseline (Python; Java: no drop) | reported, not failed | reported, not failed | candidate; `--approve-host`: `hosts/<id>.json` |
| `fontMetrics: builtin` | coverage and double counting only | reported | reported | nothing; approvals refused |

- **The committed baseline's own host is unchanged.** The committed `scorecard.json` has no host id yet. A baseline
  without one is on the run's host when the T3 raster host, the oracle version and the oracle font fingerprint all
  match (**corrected by [1410](1410-host-ratchet-and-gate-evidence-fixes.md):** that made a routine OS or JDK update on the baseline's machine another host, and
  T2 report-only; since 1410 the OS name, architecture and JDK font families of the raster host, the oracle facts and
  a JDK-measured run decide the T2 host, and the full raster host only T3). That holds on the documented macOS host, so every tier, including the T3 rules of 1403 and 1404, is
  ratcheted exactly as on dev. The next same-host `--approve` writes `oracle.host`, and from then on the ids decide.
  (**Amended by [1421](1421-platform-information-in-the-baseline.md):** approval now requires a complete platform
  block and refuses one with a home directory path; a check against a baseline without one prints
  `BASELINE-WITHOUT-PLATFORM`.)
  This change did not approve the baseline: no baseline field had to change.
- **The T3 pass threshold is checked on every host.** A suite or a `hosts/<id>.json` stored under another
  `tolerances.t3Pass` than the committed baseline's is a failure (`T3 pass threshold differs from baseline`), in Java
  and in Python, whatever host the run is on.
- **On another host**, `merge_scorecards.py`:
  - requires T0 and T1 to be **identical** to the committed baseline, by case and by named image. A gain is a
    difference too: approve it on the baseline's host first. The same cases must be scored.
  - ratchets T2 and T3 against `testdata/corpus/baseline/hosts/<host id>.json` when it exists, with the rules of the
    baseline's host: T3 near-miss band, retained near-misses reported with `(per-host baseline)`, image and
    family-row ratchets, and the T3 raster-host check against the raster host stored in that file. Otherwise it
    prints `NO-BASELINE-FOR-HOST <id>` and the T2 determinants that differ from the baseline's host (since [1410](1410-host-ratchet-and-gate-evidence-fixes.md);
    first `T2/T3: no baseline for this host <id>`) and does not fail on them: the exit status stays 0.
  - reports stale or rule-based T2/T3 exceptions as `INFO`, because they were judged on the baseline's host.
  - always writes the candidate `<target>/host-baseline-<host id>.json` for the owner to review, keeping the
    `retiredNearMisses` of an existing `hosts/<id>.json`. `--approve-host` writes it to
    `testdata/corpus/baseline/hosts/<host id>.json`. That needs identical T0/T1 and full coverage; `--force`
    overrides a T2/T3 drop against an existing per-host baseline; every retained near-miss against it needs
    `--retire-near-miss KEY`, recorded under that file's `retiredNearMisses`. `--approve-host` never writes the
    committed baseline and is refused on the committed baseline's host. `--approve` on another host still needs
    `--allow-t3-host-change` (1391) and rehomes the committed baseline.
- **The Java per-suite ratchets match.** `Scorecard.regressions(Path, …)` compares T0/T1 with the committed
  baseline (a drop fails; the identity check is the merge's), and T2/T3 with it on its own host or with the per-host
  baseline elsewhere, under the same near-miss band and threshold check. The absolute corpus T2 floors apply only on
  the committed baseline's host (`SequenceSuite.corpusT2FloorsApply`). On another host T2 drops against the
  committed baseline print `NON-COMPARABLE`.
- A per-host baseline has the committed baseline's schema, with `oracle.host` carrying the id. The owner commits
  it after review. A run whose official output was copied from another machine records that machine's oracle OS and
  fonts, so it gets its own id and can never be mistaken for a regenerated run.
- **A built-in run is a diagnostic.** `merge_scorecards.py --target …/built-in-font-metrics` (the check 1396 ran)
  prints `FONT METRICS: builtin`, checks coverage, double counting and the T3 outcomes, reports the tiers, and
  ratchets nothing. Exception findings are informational, no candidate is written, and `--approve` and
  `--approve-host` refuse.

### Output digests and the comparison tool

- Each measured corpus suite writes `digests-<suite>.json` next to its scorecard, about 200 bytes per image:
  `{schema, suite, algorithm: sha256, fontMetrics, hostId, images: {corpus file: {image: sha256}}}`. A default run
  writes them to `target/conformance/` with `fontMetrics: jdk`; the built-in corpus report writes them to
  `target/conformance/built-in-font-metrics/` with `fontMetrics: builtin`. The digests are never part of the
  committed baseline.
- `tools/corpus/compare_hosts.py A B` takes two result directories, or a merged scorecard file plus
  `--digests-a/-b`. It reports cases scored on one side only, T0/T1 differences, T2 and T3 differences by file, and
  the images whose bytes differ or exist on one side only. Each T2 difference is marked by whether our SVGs of that
  file are byte-identical on both hosts: identical SVGs mean the oracle output differs; differing SVGs mean our
  measurement differs.
- Both sides must have the same font metrics mode: a `jdk` side against a `builtin` side is unusable input (exit
  status 2, with the two folders to use). The verdict depends on the mode:

| Mode | `VERDICT: FAIL` when | Byte differences between two hosts |
|-|-|-|
| `jdk` | T0/T1 differ; the scored cases differ; two runs with the same host id differ in bytes (output must be deterministic) | expected (the fonts differ), reported, not failed |
| `builtin` | T0/T1 differ (**amended by [1437](1437-font-dependent-t1-across-hosts.md):** between two distinct hosts, a T1 difference in a case whose SVGs are byte-identical and whose T0 agrees is tolerated and reported); the scored cases differ; any image differs in bytes or exists on one side only, on any two hosts | none allowed. A PASS between two hosts prints `WP-7.4 cross-host gate met` |

  Exit status is 0 for PASS, 1 for FAIL and 2 for unusable input. **Amended by [1410](1410-host-ratchet-and-gate-evidence-fixes.md):** as first merged, two
  sides with empty digest manifests met the gate with zero images compared. Since 1410 the digest manifests of each
  side must cover its scorecards exactly (same suite, host id and mode; every image of every case), in both modes;
  otherwise, or when zero images are compared, the verdict is `VERDICT: REFUSED` with exit status 2, and every
  verdict names the number of images compared. [Decision 1413](1413-preserve-parser-limits-and-validate-gate-evidence.md)
  also requires complete suite coverage for WP-7.4 and names missing suites in the refusal. The comparison needs
  `corpus` (sequence), `corpus-activity`, `corpus-class`, `corpus-data`, `corpus-description`, `corpus-errors`,
  `corpus-object`, `corpus-oldactivity`, `corpus-state` and `corpus-tree` on both sides. **The cross-host gate of
  WP-7.4 is a `builtin` PASS between the macOS run and each of the Linux and Windows runs.**

## Host-dependence audit

**Fixed** (each with a test):

1. `LegacyActivity` formatted entity ids with `String.format("ent%04d")` in the default locale, so Persian or Arabic
   locales wrote `ent۰۰۰۱`. Dev fixed the same line with `Locale.ROOT` in the built-in metrics change (1396). The port
   kept dev's line and this decision's test: `HostIndependence1397Test` renders four diagram kinds under `fa`,
   `ar-EG`, `tr-TR` and `de-DE` in JDK mode and requires bytes identical to `Locale.ROOT` (1396's forked-JVM test
   covers the built-in mode).
2. The CLI let an `InvalidPathException` escape when an image name is not a legal file name. Windows refuses `:`,
   `*` and `?` in `@startuml` names. That stopped the whole run with a stack trace. It is now a per-image error.
3. The corpus suites linked official files with `Files.createSymbolicLink`. Windows refuses that without the
   symlink privilege (Developer Mode). They now copy when the link is refused (`SequenceSuite.linkOrCopy`).
4. The oracle runner's timeout used `os.killpg` and `signal.SIGKILL`, which do not exist on Windows. A timed-out
   file was recorded as a runner error, and its JVM was left running. It now uses a new process group and
   `taskkill /T /F` there (`tools/oracle/test_oracle_common.py`).
5. `merge_scorecards.py --approve` wrote the baseline in text mode, so on Windows every line end would have become
   CRLF. Scorecards and per-host baselines are now written with LF line ends.
6. A root `.gitattributes` (`* -text`, with CRLF for `*.cmd`/`*.bat`) checks files out byte-exact. Git for
   Windows defaults to `core.autocrlf=true`, which would break the byte-compared `ours/` snapshots. Existing
   checkouts are unaffected.

**Checked, no defect:** SVG numbers (`svg/Numbers`, locale independent), every case conversion (`Locale.ROOT`), no
default-charset API, `lineSeparator` or `%n` in output, the clock (UTC; the suites pin `%date()`), image-name
counters (`Locale.ROOT`), path handling in the suites and the CLI include resolver (`\` normalised to `/`, includes
contained by real path), and the Batik worker launch (platform classpath separator, `java.home`). The corpus
manifest has no paths that differ only in case, no names Windows refuses, and no two images of one file that differ
only in case.

**Flagged, not fixed:**

- **A.** Plain `./mvnw verify` is red on Linux CI and expected red on Windows: see the
  [owner decision](#owner-decision-linux-ci-is-red). Until it is taken, the owner run below uses
  `-Dmaven.test.failure.ignore=true` so the reactor reaches the corpus suites. The failing-test list is part of the
  evidence.
- **B.** `HashMap` iteration in the core (about 220 uses) was not audited site by site. String keys iterate the same
  way on every JDK host. Identity-hashed keys would vary run to run. Two corpus runs on this host produced
  byte-identical output in both modes (below), and `compare_hosts.py` fails same-host byte differences.
- **C.** `mvnw.cmd` is a hand-written minimal wrapper that has never run on Windows. It passes the Maven path
  through a shared `%TEMP%\mvnw-path.txt` file and verifies no checksum. If it fails, install Maven 3.9.11 and
  run `mvn` instead.
- **D.** On case-insensitive file systems (macOS default, Windows), two images of one source that differ only in
  case would overwrite each other. There are none in the corpus.
- **E.** Windows path length. The deepest conformance output path is about 300 characters below the repository root
  in the built-in mode's subfolder, and Java handles long paths itself. The Python tools write at most about 230
  characters, so clone to a short path such as `C:\jur`.
- **F.** The six `Math.sin`, `cos`, `tan` and `atan2` call sites in geometry (1396) could in principle differ in the
  last bit between processors. They are not audited here; the `builtin` byte comparison of the owner run measures
  exactly that, and any differing image is a WP-7.4 work item.

## Owner decision: Linux CI is red

*Since [decision 1429](1429-ci-evidence-and-gate.md) CI runs every module and gates on the surefire reports and the
Maven log summary.*

`ubuntu-latest` CI fails `org.hl7.fhir.uml.core` (run 47455185016), so the CLI and conformance modules never run
there. The tests below pin a value only the macOS JDK fonts produce. The counts were measured on this branch by
simulation, because no Linux machine is available: `JdkTextMeasurer` was temporarily patched (never committed) to scale
every width by 1.0288 and the line height, ascent and descent by 0.98842, the ratios the CI run showed (33.667/32.724
and 16.297/16.488), and plain `./mvnw verify -Dmaven.test.failure.ignore=true` was run. The simulation reproduces all
15 classes of the CI run and finds 4 more that were added since `64a5e28b`. A real Linux font environment differs per
glyph, not by one ratio, so it can add a few tests that happen to survive a uniform scale; it cannot remove any of these.

| Category | Module | Classes (failing tests / tests in class) | Failing |
|-|-|-|-|
| Activity layout geometry | core | `activity.ActivityLoopGeometryTest` (17/20), `activity.ActivitySwitchAndEndTest` (6/6), `activity.ActivityPlacementTest` (4/10), `activity.ActivityRound3Test` (2/9), `activity.ActivityBulletTest` (1/5) | 30 |
| Sequence layout geometry | core | `sequence.SequenceRound3Test` (12/17), `sequence.SequenceRendererTest` (5/36), `sequence.SequenceGeometryRound3Test` (1/11), `sequence.SequenceParallelRowTest` (1/8), `sequence.SequenceRound6Test` (1/10), `sequence.SequenceStructureRound4Test` (1/12), `sequence.SequenceContentTest` (1 error/26) | 22 |
| Text measurement and text blocks | core | `text.OpenIconicTest` (5/16), `text.TextBlockLayoutTest` (4/28), `text.OracleTextWidthTest` (3/3, widths checked against the oracle's `textLength`), `text.SpriteTest` (2/17), `text.FeatureCaseExpectationsTest` (1/2) | 15 |
| Other diagram geometry | core | `graph.state.StateRendererTest` (2/11), `data.DataDiagramsTest` (1/19) | 3 |
| **Core total** | core | **19 classes** | **69 failures + 1 error of 1,121 tests** |
| Feature and publisher `ours/` snapshots (byte compare) | conformance | `SequenceSuiteTest` (2: features, publisher), `ClassSuiteTest` (2), `DescriptionSuiteTest` (2), `TreeSuiteTest` (2: WBS, mindmap), `ActivitySuiteTest`, `CommonProbesSuiteTest`, `DataSuiteTest`, `ObjectSuiteTest`, `OldActivitySuiteTest`, `StateSuiteTest`, `TextSuiteTest`, `ThemeSuiteTest` (1 each) | 16 assertions: **418 of 423 snapshot case directories, 5,482 of 5,521 committed `ours/*.svg`** |
| Feature T2 floors | conformance | `TextSuiteTest` (T2 188 against its floor). In every other suite the snapshot assertion runs first and fails, so the floors are not reached; they pin macOS T2 counts as well | 1 (more masked) |
| **Conformance total** | conformance | **12 classes** | **17 failures of 129 tests** |
| CLI | cli | none | 0 of 6 |

On CI the core failures stop the reactor, so the conformance failures never show there today.
*Since [decision 1429](1429-ci-evidence-and-gate.md) they no longer stop it: every module's failures reach the CI log.*

The options, for the owners. None is implemented here.

| Option | What changes | Cost | What it keeps and loses |
|-|-|-|-|
| **1. Pin a font host** | CI runs in a container image with a fixed, documented font set (for example a pinned Linux image with DejaVu/Liberation and a pinned JDK). That host becomes the reference: the 70 core tests, the 418 snapshot directories and the feature floors are re-pinned to its metrics, and `testdata/corpus/baseline/hosts/<id>.json` is committed for it | Re-derive about 70 expected values by hand (each was checked against the oracle on macOS) and re-approve 5,482 snapshots in one change; maintain the image. The macOS development machine then fails the same tests locally unless each test carries per-host values (doubling the pinned numbers) or the developers work in the container | Keeps every assertion running on CI; loses the property that the expected values are the oracle's on the same machine (the image's PlantUML output would have to be regenerated and checked too) |
| **2. macOS CI job** | Add (or switch to) a `macos-latest` job; keep `ubuntu-latest` for the font-independent parts or drop it | No test changes **if** the runner's JDK and fonts give the documented `fontMetricsHash` (`7a515ffc…`). That is not guaranteed: the runner's macOS and JDK versions differ from the development machine's, so a first run must compare host ids, and the JDK may need pinning. macOS runner minutes cost about ten times Linux minutes on private repositories | Keeps every test meaningful; Linux and Windows stay untested in CI; the CI host must be kept in step with the development machine |
| **3. Font-pinned tests in built-in mode** | The 70 core tests measure with `BuiltInTextMeasurer` (or `builtInFontMetrics(true)`) and pin built-in values; the feature `ours/` snapshots are re-approved in built-in mode (or a built-in snapshot set is added beside the JDK set) | Work comparable to option 1 (70 values, 5,482 snapshots), but done once: the values are the same on every host. Depends on the WP-7.4 cross-host gate (the owner run below) actually passing. `OracleTextWidthTest` (3 tests) checks JDK widths against the oracle and cannot move; it needs option 4. A second snapshot set doubles about 5,500 files in the repository | Gains host-independent CI on every OS; loses the byte guard on the JDK path, which is the shipped default and the one compared with PlantUML, unless both snapshot sets are kept |
| **4. Skip on non-macOS** | A JUnit assumption skips the 70 core tests, the 16 snapshot assertions and the feature floors unless the JDK's `fontMetricsHash` equals the documented host's (better than testing `os.name`) | Smallest: one helper and an annotation or call in 31 classes; CI turns green at once | Loses all font-dependent regression detection on CI: a layout regression would be found only on the documented host. The skipped count is visible in every run |

Options 3 and 4 combine naturally: built-in pins where a value is a layout regression guard, an assumption where a
test checks the JDK against the oracle. Option 2 is the only one with no test changes.

## Owner action (the single unblock step)

Current scripts for the macOS, Linux and Windows runs: `tools/corpus/host-runs/`, [1435](1435-host-run-scripts-in-the-repository.md) (they replace the scripts of [1426](1426-owner-answers-pass-summary.md#owner-commands-for-the-linux-and-windows-runs)).

**Run the corpus in both font metrics modes on one Linux and one Windows machine at the same commit as a macOS
reference run, and bring back the result folders.** Use dev at or after the merge of this decision
(`git log --oneline --grep 1397 dev`). Use the same commit on every machine.

**Prerequisites on each machine:** JDK 17 or later (Temurin 17 matches CI), Python 3.9 or later, Git, network access
to GitHub and Maven Central, and PlantUML **1.2026.10**, the version of the committed baseline, as a jar run by
that JDK. Layout is smetana, so Graphviz is not needed. Install no extra fonts: the run records the machine as it is.

**Regenerate the oracle output on each machine.** Plan §6.4 compares oracle and renderer output made on the same
machine, and T2 is "explained by fonts" only that way. If PlantUML cannot be installed, copy `testdata/corpus/official/`
from the macOS machine instead. T0, T1 and the byte comparison of our output stay meaningful, because our SVGs do
not depend on the official output. T2 and T3 then compare macOS oracle fonts with the local fonts, so they do not
answer WP-7.3. The run gets a host id with `oracleOs=Darwin`. Do **not** `--approve-host` such a run.

Each machine makes two corpus runs. The default run writes `org.hl7.fhir.uml.conformance/target/conformance/`; the
built-in run (property **`conformance.builtInFontMetrics`**, decisions 1396 and 1402) writes only its subfolder
`target/conformance/built-in-font-metrics/` and leaves the default run's files in place. It runs the conformance
suites only (`-Dtest='*SuiteTest'`; the core has no such class).

### macOS reference (the documented host)

```sh
git checkout <commit>
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify
python3 tools/corpus/merge_scorecards.py            # must pass unchanged: this is the baseline's host
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false
python3 tools/corpus/merge_scorecards.py --target org.hl7.fhir.uml.conformance/target/conformance/built-in-font-metrics
cp -R org.hl7.fhir.uml.conformance/target/conformance ../results-macos
```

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

In `cmd.exe` the steps are `set UML_CORPUS_DIR=C:\jur\testdata\corpus`, `set PLANTUML_JAR=...`,
`mvnw.cmd verify -Dmaven.test.failure.ignore=true > verify-windows.log 2>&1` and
`mvnw.cmd verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance -Dconformance.builtInFontMetrics=true
-Dtest=*SuiteTest -Dsurefire.failIfNoSpecifiedTests=false -Dmaven.test.failure.ignore=true > verify-windows-builtin.log 2>&1`
(one line). PowerShell needs the `-D` arguments quoted because it would otherwise split them at the dot. If
`mvnw.cmd` fails (flag C), run Maven 3.9.11 directly with `mvn verify ...`. The `built-in-font-metrics` folder in
the archive also holds that run's work files; only its `scorecard-corpus*.json` and `digests-corpus*.json` are read.

### Reading the results

Unpack each archive into `results-linux/` and `results-windows/`, and point at the `conformance` folder inside each
(`L` and `W` below; `M` is `../results-macos`). Then compare each mode with the same mode:

```sh
python3 tools/corpus/compare_hosts.py M L --json linux-jdk.json            # default mode, WP-7.3
python3 tools/corpus/compare_hosts.py M W --json windows-jdk.json
python3 tools/corpus/compare_hosts.py M/built-in-font-metrics L/built-in-font-metrics --json linux-builtin.json   # WP-7.4 gate
python3 tools/corpus/compare_hosts.py M/built-in-font-metrics W/built-in-font-metrics --json windows-builtin.json
```

- **Default mode, `VERDICT: PASS`**: T0 and T1 are identical, so WP-7.3's first criterion holds for that pair. Byte
  differences are expected (`mode jdk: … expected`). The T2 list says, file by file, whether our SVGs differ (our
  measurement) or are identical (the oracle's output differs). That list is the "explained by fonts" evidence.
- **Default mode, `VERDICT: FAIL`** with T0/T1 differences is a host-dependence defect in the renderer or the
  comparator. Each listed file is a work item.
- **Built-in mode, `VERDICT: PASS … WP-7.4 cross-host gate met`**: every image is byte-identical on both hosts.
  Both pairs passing closes the cross-host part of WP-7.4.
- **Built-in mode, `VERDICT: FAIL`**: the listed images differ in bytes (or exist on one side only). Each is a WP-7.4
  defect: the built-in path read something from the host (flag F is the first suspect). T0 differences fail here
  too; a T1 difference fails only where our bytes differ ([1437](1437-font-dependent-t1-across-hosts.md)).
- `merge-<os>.log` on that machine shows the default run's checks. `HOST:` names the host. FAIL lines are T0/T1
  differences and coverage problems only. `NO-BASELINE-FOR-HOST` (with the determinants that differ, decision 1410)
  is expected on a first run.
- **`VERDICT: REFUSED`** (exit status 2, decision 1410): a result folder's digest manifests are missing, incomplete
  or from another suite, host or mode, or no image was compared. Bring back the whole folder, scorecards and
  `digests-corpus*.json` of the same run, and compare again.
- After review, commit each `host-baseline-<id>.json` of a **default** run as
  `testdata/corpus/baseline/hosts/<id>.json`, or run `merge_scorecards.py --approve-host` on that machine. Later
  runs on that host then ratchet T2 and T3 with the near-miss rules. Built-in runs are never approved. Record the
  outcome, and the answer to the owner decision above, in a follow-up decision.

## Validation

All runs used the documented host: macOS 27.2.1 on aarch64, Microsoft JDK 21.0.6+7-LTS, Maven 3.9.11 with a
Java 17 release target, and Python 3.14.3, on this branch (dev `6c1e59a0` plus the four port commits). The corpus was
the main checkout's fetched corpus, read-only; `merge_scorecards.py` read its `official/` through a temporary symbolic
link that was removed afterwards. The default-mode host id was `macosx-aarch64-abc4615234bc` (font metrics fingerprint
`7a515ffc…`, unchanged from the first implementation; `macosx-aarch64-bb6b15a7138c` since 1410 dropped `javaVersion`
from the id); the built-in mode's was `macosx-aarch64-40a8a899106d` (`macosx-aarch64-8cfb4f415e6e` since 1410)
(`d44db347…`).

- **Plain `./mvnw verify`** succeeds: core 1,121 tests (17 skipped), CLI 6, conformance 129 (12 skipped).
- **`UML_CORPUS_DIR=<corpus> ./mvnw verify` twice** succeeds both times, in 163 s and 165 s: core 1,121 (1 skipped),
  CLI 6, conformance 129 (1 skipped). No suite printed `T2 floors not applied` or a host line: the legacy baseline
  matched by raster host and oracle, so every floor and the full ratchet applied.
- **`merge_scorecards.py` after each run** exits 0, read-only, with no `HOST:`, `NON-COMPARABLE`,
  `RETAINED-NEAR-MISS` or `FAIL` line. The union equals the committed baseline: 1,699 cases, T0 1,699, T1 1,696,
  T2 1,658 (40 accepted) and **T3 1,014 of 1,699**. The baseline was not approved: no field had to change.
- **Determinism, default mode.** `compare_hosts.py` between the two runs: same host id, `VERDICT: PASS`, 0 of 1,681
  images differ in bytes. The ten digest manifests take 317 kB.
- **Foreign-host simulation.** The first run's scorecards and digests, copied to a scratch target with the host id
  `linux-amd64-0123456789ab`, the raster OS `Linux`, and one T2 pass removed in each of the ten suites:
  `merge_scorecards.py --target <scratch>` exits 0, prints `HOST: this run is on linux-amd64-0123456789ab`, `T0 and
  T1 are compared with the committed baseline and must be identical` and `T2/T3: no baseline for this host`, writes
  the candidate `host-baseline-linux-amd64-0123456789ab.json` to the scratch target and nothing under `testdata/`.
  `compare_hosts.py` lists the 10 T2 differences (our SVGs identical, so "the oracle output differs") and passes.
  The per-host ratchet with the near-miss band, `--retire-near-miss` with `--approve-host`, and the threshold check
  are covered by unit tests in both languages (below).
- **Built-in corpus report, twice** (the command of the owner action, 52 s and 46 s, 32 conformance tests, 1
  skipped): its scorecards and ten `digests-corpus*.json` (`fontMetrics: builtin`) are in
  `target/conformance/built-in-font-metrics/`. `compare_hosts.py` between the two runs: same host id, `mode builtin`,
  `VERDICT: PASS`, all 1,681 images byte-identical. `merge_scorecards.py --target …/built-in-font-metrics` exits 0
  with `FONT METRICS: builtin` and no ratchet: T0 1,699, T1 1,634, T2 836, T3 177 of 1,699 (1396 recorded T3 175
  before the T3 rounds 1398 to 1404). `compare_hosts.py` between a default and a built-in run exits 2.
- **Python.** `tools/corpus`: 92 tests (`test_merge_scorecards.py` 79, of which 62 came from dev;
  `test_compare_hosts.py` 13); `tools/oracle/test_oracle_common.py` 3; `tools/stdlib` 41 (5 skipped without the
  pinned archives); `tools/review` 39. All pass.
- **New Java tests.** `HostIdentityTest` (8: the id, both font metrics modes with the pinned built-in fingerprint,
  same-host rules, the per-host ratchet with the near-miss band and the threshold check, unsafe ids, the digest
  manifest in both modes), `LinkOrCopyTest` (2), `HostIndependence1397Test` (core) and the CLI image-name test.
- **CI-red counts** come from the simulation described in the owner decision above (the patch was reverted; the
  plain run above is on unpatched code).

## Suggested status wording

WP-7.3 (features/roadmap): "Readiness-blocked: host-aware T2/T3 ratchet with per-host baselines (T3 near-miss rules on
every host), per-image output digests in both font metrics modes and `compare_hosts.py` in place, and four Windows
defects fixed (decision 1397). Waiting for the owner's Linux and Windows corpus runs, default and built-in. Plain
`./mvnw verify` is not yet portable: 70 core tests in 19 classes, 17 conformance assertions and 5,482 of the 5,521 feature snapshots pin macOS font metrics (owner decision in 1397)."

WP-7.4: add "cross-host digest gate: `compare_hosts.py` on two hosts' built-in runs (decision 1397), waiting for the
owner's runs".
