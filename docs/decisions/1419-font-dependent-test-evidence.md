# 1419 Record font measurements when tests fail

Date: 2026-12-05. Implements item 5 of [decision 1414](1414-owner-answers-after-m7.md) and leaves the Linux CI
repair with the cross-platform work in [decision 1397](1397-cross-platform-readiness.md). The assertions, tolerances,
floors, snapshots, skip rules and reactor failure policy keep their existing values and behavior.

## Read the CI log

Search for `FONT-EVIDENCE ` anywhere on a line (for a downloaded log, `rg 'FONT-EVIDENCE ' verify-linux.log`).
GitHub Actions adds timestamps before the message. Each record carries `test=Class#method` and parameterized or
dynamic records carry the invocation index. The first record names the failure type and the evidence file. The
`host` record appears once per mode per test JVM, followed by `hostRef` on later failures. It has the OS
name and version, architecture, Java vendor and runtime version, JDK font family and measurement fingerprints,
metrics mode and fingerprint, locale, time zone, and the corpus-format `id`. The id uses the same code as the
corpus scorecard, with the pinned feature reference's oracle version, OS and font-list hash for ordinary test
runs. A measured corpus comparison includes its scorecard's actual id as `scorecardHostId`.

- A unit failure includes JUnit's numerical expected and actual values where available. Checks that express a
  number as an SVG substring, regular expression or range supply it explicitly, along with the corresponding SVG
  geometry. `measured candidate` identifies the SVG element with the closest values for the pinned attributes.
  Each unit failure includes at most 12 direct text measurements, with text, requested family, style and size,
  width, line height and ascent. Observed vertical values are distinguished from remeasurements. Where a test
  pins a text metric directly, its expected number is shown.
  A test that only pins derived geometry has an expected geometry value and measured font inputs.
- A snapshot failure prints a summary with the differing image count and the first three image details per suite.
  The full file lists every differing image. Each detail includes measured and stored canvas geometry, the first
  differing SVG element, and the first differing text run's font, positions and text width. When the SVG omits
  `textLength`, the measured side can report a fresh measurement with the run's font mode, marked `(remeasured)`.
  The stored side labels values recovered from the SVG and gives a reason for each quantity it omits.
  Nominal measurements from the spec appear separately as `nominalReference(spec: …)`.
- A T2 floor failure prints the measured count and expected floor when the assertion has one. The comparator
  lists the images with failed T2 results, pairing their measured geometry with the stored official geometry.
  This includes any cases already allowed by the floor, so the list is evidence to inspect when locating the drop.

Core and conformance each write a run file under `target/font-evidence/` when there is evidence. Find its name
on the failure record in the Maven console. Surefire 3.5.2 already forwards test console output, so its
configuration is unchanged.

**Linux CI currently stops at core.** CLI and conformance evidence appears only if core passes or the run
continues past failed tests. Owner action for a complete CI evidence run: change the Maven step to
`./mvnw verify -Dmaven.test.failure.ignore=true`. The flag lets Maven exit successfully after test failures,
so the workflow would need a separate failure check if the run still serves as a CI gate.
*Superseded by [decision 1429](1429-ci-evidence-and-gate.md): CI now runs every module and gates on the surefire reports
and the Maven log summary.*

## Implementation

A JUnit 5 extension in the shared test sources captures a bounded sample of measurements on the test thread.
The JDK and built-in measurers have a package-private, thread-local observation seam. With no observer it makes
one lookup and returns the existing result. On failure the extension reads the sample after detaching the observer,
so it can query line heights and ascents without recording more measurements. Passing and aborted tests emit no
records. Conformance registers the SVG diagnostics for later evaluation and opens the pairs only on failure.
The existing `HostIdentity` class moved to the shared source tree so the core test classpath and conformance
scorecard can use the same implementation while the core jar keeps the same dependencies.

## Finding the font-sensitive tests

In a scratch copy of `ce055516`, repeated the perturbation from decision 1397. Scaled JDK widths by 1.0288 and
vertical metrics by 0.98842, then ran `./mvnw verify -Dmaven.test.failure.ignore=true`. Inspected the failed test
names and stack locations in Surefire XML and checked the pinned numbers and SVG geometry in the test sources.
The uniform perturbation reproduces the known failure set and can also affect advances that are specified as an
em fraction. Linux can differ by glyph and font family. The extension observes measurements at runtime, so it
does not require a maintained list of failing classes.

| Module and area | Failing classes in the simulation |
|---|---|
| Core, activity | `ActivityBulletTest`, `ActivityLoopGeometryTest`, `ActivityPlacementTest`, `ActivityRound3Test`, `ActivitySwitchAndEndTest` |
| Core, sequence | `SequenceContentTest`, `SequenceGeometryRound3Test`, `SequenceParallelRowTest`, `SequenceRendererTest`, `SequenceRound3Test`, `SequenceRound6Test`, `SequenceStructureRound4Test` |
| Core, text and other diagrams | `DataDiagramsTest`, `FeatureCaseExpectationsTest`, `FuzzRegressionTest`, `NonLatinTextTest`, `OpenIconicTest`, `OracleTextWidthTest`, `SpriteTest`, `StateRendererTest`, `TextBlockLayoutTest` |
| Conformance | `ActivitySuiteTest`, `ClassSuiteTest`, `CommonProbesSuiteTest`, `DataSuiteTest`, `DescriptionSuiteTest`, `ObjectSuiteTest`, `OldActivitySuiteTest`, `SequenceSuiteTest`, `StateSuiteTest`, `TextSuiteTest`, `ThemeSuiteTest`, `TreeSuiteTest` |

The 19 classes identified by decision 1397 account for 69 core failures and one error. Two more core assertions
fail in the uniform perturbation. `FuzzRegressionTest` checks the fixed width of lone surrogate code units and
`NonLatinTextTest` checks defined advances for typographic spaces. The simulation scales these advances too.
The conformance result is 16 failing snapshot assertions and one T2 floor assertion. The CLI tests pass.

## Validation

macOS 27.2.1 (aarch64), Microsoft JDK 21.0.6+7-LTS, Maven 3.9.11, Java release target 17. The corpus was absent.
The oracle was not run. No snapshot or baseline was approved.

- Plain `./mvnw verify` succeeds. Core runs 1,155 tests (17 skipped), CLI runs 7, and conformance runs 140
  (12 skipped). The three additional tests cover single-line UTF-8 evidence and numeric details for changed
  and missing SVGs. The passing build emits zero `FONT-EVIDENCE` records.
- Before and after the diagnostics, the scratch run reported the same 89 failing invocations and the same
  Surefire failure summaries after normalizing source line numbers. The instrumented run has 89 evidence blocks
  and no diagnostic errors. It logs 16 snapshot summaries for 5,482 differing images and one floor summary
  for 9 images. The console contains 51 image details. The conformance evidence file has all 5,491 image details.
- A focused perturbed run of `TextBlockLayoutTest#singleLineMatchesHeadGeometry` with Maven's default failure policy
  emits the expected and measured width, height and ascent, then fails the build at the original width assertion.
- The ordinary build log is `uml-font-1419-complete-verify.log`. In the isolated simulation work folder,
  `baseline-sim.log`, `validated-sim.log` and `red-unit.log` contain the console receipts. Each failing module's
  `target/font-evidence/` holds its detailed run file.

Short excerpts from the Maven console of the scratch simulation (long image records abbreviated):

```text
FONT-EVIDENCE test=TextBlockLayoutTest#singleLineMatchesHeadGeometry layout text="Alice" family="sans-serif" style=plain size=14.0 expected width=32.724 height=16.488 ascent=13.535
FONT-EVIDENCE test=TextBlockLayoutTest#singleLineMatchesHeadGeometry text="Alice" family="sans-serif" style=plain size=14.0 measured width=33.666073437499996 height=16.297346953125 ascent=13.378419140624999
FONT-EVIDENCE test=TextSuiteTest#everyDrawnBlockStaysAboveItsFloor T2 expectedMinimum=189 measured=188
FONT-EVIDENCE test=TextSuiteTest#everyDrawnBlockStaysAboveItsFloor comparison suite=blocks-text tier=T2 differingImages=9
FONT-EVIDENCE test=TextSuiteTest#everyDrawnBlockStaysAboveItsFloor image="TXT-08-legend-table-families__m-sequence-note-plain/m-sequence-note-plain.svg" canvas measured width="150px" height="180px" … expected width="147px" height="181px" … firstText=0 text="Alice" family="sans-serif" style=plain size=14.0 measured width=33.666 height=16.297346953125 ascent=13.378419140624999 … expected text="Alice" … width="32.724" …
FONT-EVIDENCE test=TextSuiteTest#featureProbeSnapshotsMatch snapshot suite=ours-features-text differingImages=223
FONT-EVIDENCE test=TextSuiteTest#featureProbeSnapshotsMatch image="STY-01-colours-archimate-names/a-class-skinparam-names.svg" canvas measured width="207px" height="270px" … expected width="206px" height="270px" … firstElement=0 measured <svg> … firstText=0 text="«p»" family="sans-serif" style=italic size=12.0 measured width=20.707 height=13.96915453125 ascent=11.46721640625 … expected text="«p»" … width="20.127" …
```

## Follow-ups for the final docs pass

The Linux and Windows owner runs remain the cross-platform gate. Keep the present Linux failure behavior until
that work. The test-support sources are in `tools/java-test-support/`. The renderer feature grid and behavior
specifications have no new rendering behavior to record.

## Review fixes

- The parallel determinism test samples the single-threaded render and each worker render separately. The worker
  returns the failing source index and its measurement sample to the assertion. The console prioritizes mismatched
  widths and labels the two sides `side=worker` and `side=reference`. Other tests can use the same explicit sample
  wrapper for asynchronous renders. Dynamic tests get their own capture through JUnit's dynamic invocation interceptor.
  The current source/preprocessing factory and the synthetic common-layout factory have no JDK measurement to report.
- The expected width comes from the stored text run's `textLength`. For the documented macOS oracle font-list
  fingerprint, expected nominal line height and ascent come from the SansSerif observations in
  [defaults](../spec/defaults.md), [sequence](../spec/sequence.md) and [activity](../spec/activity.md) §22.1,
  the logical Menlo measurements in [1395](1395-font-metrics-design.md), or the plain Arial and Verdana ratios in
  activity §22.1. These are nominal per-face metrics. SVG baseline position and enclosing box dimensions are
  logged separately. The second review below tightens the labels for these nominal values. Feature snapshots
  use the same JDK metrics mode as their render even when the corpus-only
  built-in option is set. Corpus comparisons use the selected run's measurer.
- The scorecard emits diagnostics from the comparable T2/T3 drops it already reports. A T3 row includes the
  current score, raw pass threshold, applicable near-miss floor and stored baseline score. It can report a T3
  drop with passing T2. The original host matching, ratchet rules and returned failure messages govern the tests.
- Console and artifact output are independent. A blocked or failed artifact produces a short diagnostic and
  the console still shows the bounded evidence. Host probe failures likewise produce a diagnostic and preserve
  the measurements and original test failure. The tests exercise a blocked path, a host initialization error,
  detail limits, passing and aborted invocations, preservation of the original throwable, SVG fragment matching,
  and numerical floors.

### Owner decision needed

- The advance is marked `not recovered` when stored SVG text omits `textLength`, including single-glyph labels.
  This is the largest remaining gap. In the red simulation, 3,534 of the 5,491 compared image records had
  a selected expected text without `textLength`.
- SVG text using families or styles outside the recorded reference metrics (including custom fonts and styled
  Arial/Verdana), or SVG with missing or different oracle font metadata, leaves the original nominal line box
  and ascent undetermined. Mixed inline runs, font fallback and icon/sprite rows can have a layout line box that
  differs from the nominal metrics. Outlined letters and embedded symbols with no `text` element have no
  recoverable text metrics from SVG geometry alone.

*Approved by [decision 1427](1427-owner-answers-after-1426.md) item 12 and implemented by
[decision 1433](1433-font-metrics-sidecar.md): `official/font-metrics.json` beside each official folder's SVGs. Where
it is bound to the stored SVG's digest, the advance and the vertical metrics are reported from it, and each failure
with references gets a `fontClassification=` verdict with its coverage (`defect` only when every measurement used has
a matching reference). The owners accepted re-measured values checked against each run's `textLength` instead of an
oracle re-run (2026-12-06). Assertions are unchanged.*

The owners can approve a sidecar format and location in a decision record. The sidecar would measure the stored
SVG text runs with the JDK and fonts on the oracle host. It would store width, line height and ascent per text
run and bind them to the SVG digest and the host and font fingerprints. Measuring text with the JDK is within
[plan §2](../plan.md#2-clean-room-rules) and can be done now. The feature oracle metadata and corpus baseline share
one font-list fingerprint, and `OracleTextWidthTest` verifies this JDK reproduces stored oracle widths within
tolerance. For an existing snapshot, the sidecar would identify those values as reference remeasurements.
Values captured during future snapshot generation could instead record the original measurement provenance.

### Review validation

The review used the same macOS/JDK/Maven setup and no corpus or oracle run. Plain verification covers
1,160 core tests (17 skipped), 7 CLI tests, and 142 conformance tests (12 skipped), with zero
`FONT-EVIDENCE` lines. Review adds five core tests and two conformance tests.

The full scratch perturbation uses the original 1.0288 width and 0.98842 vertical factors and
`-Dmaven.test.failure.ignore=true` so it reaches both test modules. The enabled and disabled runs returned
the same 89 failure summaries, matching the pre-extension baseline after normalizing source line numbers.
The enabled run logged 89 evidence blocks, 5,482 snapshot differences, and 51 console image details. Its
conformance file contains 5,491 image details, including the 9 T2 comparisons. The disabled run emitted zero
evidence lines. The console receipts are `review-final-scale.log` and `review-no-extension.log` (with
`-Djunit.jupiter.extensions.autodetection.enabled=false`). The worker-only
scratch probe adds 80 px to `hello` on the pool threads. `worker-before.log` shows the previous 30.8115234375 px
reference mislabeled as measured. `worker-after.log` shows both sides and the same failed assertion.
`t3-dynamic-final.log` covers a synthetic same-host T3-only drop and a deliberately failing JUnit dynamic test.
The normal verification receipt is `uml-font-review-final-verify.log`.

First-review console lines, with ellipses omitting part of an individual image record. The second review
below supersedes the vertical metric labels in these excerpts:

```text
FONT-EVIDENCE test=TextBlockLayoutTest#singleLineMatchesHeadGeometry layout text="Alice" family="sans-serif" style=plain size=14.0 expected width=32.724 height=16.488 ascent=13.535
FONT-EVIDENCE test=TextBlockLayoutTest#singleLineMatchesHeadGeometry text="Alice" family="sans-serif" style=plain size=14.0 measured width=33.666073437499996 height=16.297346953125 ascent=13.378419140624999
FONT-EVIDENCE test=TextSuiteTest#everyDrawnBlockStaysAboveItsFloor invocation="#1" T2 expectedMinimum=189 measured=188
FONT-EVIDENCE test=TextSuiteTest#everyDrawnBlockStaysAboveItsFloor invocation="#1" image="TXT-08-legend-table-families__m-sequence-note-plain/m-sequence-note-plain.svg" … measured width=33.666 height=16.297346953125 ascent=13.378419140624999 … width="32.724" expected(derived: SVG textLength) height=16.488 expected(derived: defaults.md section 2) ascent=13.535 expected(derived: sequence participant baseline 20.535 minus 7 px padding) …
FONT-EVIDENCE test=TextSuiteTest#featureProbeSnapshotsMatch invocation="#1" snapshot suite=ours-features-text differingImages=223
FONT-EVIDENCE test=TextSuiteTest#featureProbeSnapshotsMatch invocation="#1" image="STY-01-colours-archimate-names/a-class-skinparam-names.svg" canvas measured width="207px" height="270px" … expected width="206px" height="270px" … measured width=20.707 height=13.96915453125 ascent=11.46721640625 … width="20.127" expected(derived: SVG textLength) height=14.133 expected(derived: activity.md section 22.1) ascent=11.602 expected(derived: activity.md section 22.1) …
FONT-EVIDENCE test=UmlRendererTest#parallelRendersAreDeterministic side=worker text="hello" family="sans-serif" style=plain size=13.0 measured width=110.8115234375 height=15.310546875 ascent=12.568359375
FONT-EVIDENCE test=UmlRendererTest#parallelRendersAreDeterministic side=reference text="hello" family="sans-serif" style=plain size=13.0 expected width=30.8115234375 height=15.310546875 ascent=12.568359375
FONT-EVIDENCE test=SvgFontEvidenceTest#reportsTheT3RatchetDropEvenWhenT2PassesAndOmitsRetainedImages tier=T3 rasterScore=0.88 rawPassThreshold=0.9 ratchetFloor=0.965 baselineScore=0.97 image="dropped/a.svg" …
FONT-EVIDENCE test=FontEvidenceTest#dynamicProbe invocation="#1" asserted expected="100.0" measured="30.38623046875"
```

### Final docs pass

- In `AGENTS.md`, add a layout row for `tools/java-test-support/` for the shared `HostIdentity` and JUnit
  diagnostics. Refresh the plain verification counts (after the second review this branch measures
  core 1,163/17 skipped, CLI 7, conformance 145/12 skipped).
- In `docs/handover/code-map.md` near line 251, identify `HostIdentity` as shared source under
  `tools/java-test-support/src/main/java/` compiled into conformance. The module-local comparator directory
  has 9 Java files and 2,411 lines (10 and 2,596 including the shared `HostIdentity`). Near line 259, add the
  shared Java test-support directory (2 Java files, 683 lines, and 2 JUnit resources), and qualify the
  outside-reactor/Python-only heading. Remeasure these counts after integration.


### Second review

- Expected text width is labelled as coming from SVG `textLength`. The sibling `official/oracle.json` can
  qualify a spec reference but neither identifies the host that produced a committed `ours/` snapshot nor
  supplies the snapshot's own line height or ascent. The report gives an explicit reason for each missing
  vertical metric. The regression probe uses a snapshot with a 16.296875 px box and a 12.9951171875 px baseline
  so the test can detect the previous misattribution of the 16.488 px and 13.535 px spec values.
- The observer records distinct observed line heights and ascents separately, keyed by measurer and font.
  A fresh query is labelled `remeasured`. A dynamic failure reports while the outer observer is detached
  and includes the display name and invocation index.
- The SVG reporter strips CSS quotes and uses the first font family for both the reference lookup and
  remeasurement. The regression test compares plain Verdana, single-quoted Verdana, and double-quoted
  Verdana followed by a fallback family. Missing raster and baseline scores carry the recorded reason
  or an explicit indication that the baseline row omits the score.

Scratch baselines and probes are in `before.log` and `second-probes.log`. Excerpts (omitted image fields shown
as ellipses):

```text
FONT-EVIDENCE test=SvgFontEvidenceTest#officialMetadataDoesNotDescribeTheVerticalMetricsOfAnOursSnapshot image="a.svg" … expected <rect> height="16.296875" … height=unavailable(reason: snapshot SVG does not record its measured line height) ascent=unavailable(reason: snapshot SVG does not record its measured ascent) … y="12.9951171875" … nominalHeight=16.488 nominalReference(spec: defaults.md section 2) nominalAscent=13.535 nominalReference(spec: sequence participant baseline 20.535 minus 7 px padding)
FONT-EVIDENCE test=FontEvidenceTest#secondReviewVerticalProbe invocation="#1" display="observed height" family="sans-serif" style=plain size=13.0 measured width=notMeasured(reason: test measured vertical metrics only) height=99.0 (observed) ascent=12.568359375 (observed)
FONT-EVIDENCE test=SvgFontEvidenceTest#quotedFontFamilyListsUseTheSameFirstFamilyAsPlainNames side=quoted … text="Alice" family="Verdana" style=plain size=14.0 … nominalHeight=17.015 nominalReference(spec: activity.md section 22.1) nominalAscent=14.075 nominalReference(spec: activity.md section 22.1)
FONT-EVIDENCE test=SvgFontEvidenceTest#reportsTheRecordedRasterFailureAndWhyTheBaselineScoreIsAbsent tier=T3 rasterScore=unavailable(reason: "ours rasterisation failed: timed out after 10 seconds") rawPassThreshold=0.9 ratchetFloor=0.895 baselineScore=unavailable(reason: selected baseline row has no recorded raster score)
```

Plain `./mvnw verify` succeeded on macOS with zero evidence lines. Core ran 1,163 tests (17 skipped),
CLI ran 7, and conformance ran 145 (12 skipped). The scratch runs used the same perturbation and command
options as the first review. `second-scale.log` and `second-no-extension.log` contain the same 89 failure
summaries, also matching the pre-extension baseline after source line numbers are normalized. The enabled
run logged all 89 evidence blocks and 5,482 snapshot differences, with no diagnostic errors. The disabled run
emitted zero evidence lines. The green console receipt is `uml-font-second-verify.log`.
