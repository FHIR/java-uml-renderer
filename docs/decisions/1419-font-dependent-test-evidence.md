# 1419 Record font measurements when tests fail

Date: 2026-12-05. Implements item 5 of [decision 1414](1414-owner-answers-after-m7.md) and leaves the Linux CI
repair with the cross-platform work in [decision 1397](1397-cross-platform-readiness.md). The assertions, tolerances,
floors, snapshots, skip rules and reactor failure policy keep their existing values and behavior.

## Read the CI log

Search for `^FONT-EVIDENCE ` (for a downloaded log, `rg '^FONT-EVIDENCE ' verify-linux.log`). Each record carries
`test=Class#method`. The first record names the failure type and the evidence file. The `host` record has the OS
name and version, architecture, Java vendor and runtime version, JDK font family and measurement fingerprints,
metrics mode and fingerprint, locale, time zone, and the corpus-format `id`. The id uses the same code as the
corpus scorecard, with the pinned feature reference's oracle version, OS and font-list hash for ordinary test
runs. A measured corpus comparison includes its scorecard's actual id as `scorecardHostId`.

- A unit failure includes JUnit's numerical expected and actual values where available. Checks that express a
  number as an SVG substring, regular expression or range supply it explicitly, along with the corresponding SVG
  geometry. `measured candidate` identifies the SVG element with the closest values for the pinned attributes.
  Each unit failure includes at most 12 direct text measurements, with text, requested family, style and size,
  width, nominal line height and ascent. Where a test pins a text metric directly, its expected number is shown.
  A test that only pins derived geometry has an expected geometry value and measured font inputs.
- A snapshot failure prints a summary with the differing image count and the first three image details per suite.
  The full file lists every differing image. Each detail includes measured and stored canvas geometry, the first
  differing SVG element, and the first differing text run's font, positions and text width. When the SVG omits
  `textLength`, the measured side can report a fresh measurement with the run's font mode, marked `(remeasured)`.
  The stored side shows `unrecorded` for fields absent from SVG, including line height and ascent.
- A T2 floor failure prints the measured count and expected floor when the assertion has one. The comparator
  lists the images with failed T2 results, pairing their measured geometry with the stored official geometry.
  This includes any cases already allowed by the floor, so the list is evidence to inspect when locating the drop.

Core and conformance each write a run file under `target/font-evidence/` when there is evidence. Find its name
on the failure record in the Maven console. Surefire 3.5.2 already forwards test console output, so its
configuration is unchanged. A normal Maven invocation stops the reactor at a failing module. The documented
cross-platform command with `-Dmaven.test.failure.ignore=true` reaches conformance and still records the
individual failures.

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
