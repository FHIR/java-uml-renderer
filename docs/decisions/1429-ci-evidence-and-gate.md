# 1429 CI collects every module's test evidence and still gates

Date: 2026-12-06. Implements item 11 of [decision 1427](1427-owner-answers-after-1426.md), the owner action that
[decision 1419](1419-font-dependent-test-evidence.md) left open ("Linux CI currently stops at core"). No application
code, test, baseline or test data changed.

## What changed

`.github/workflows/ci.yml`, job `verify`, now has four steps after the JDK setup.

1. **Build and test** (`id: build`, `shell: bash`) runs
   `./mvnw --batch-mode --no-transfer-progress verify -Dmaven.test.failure.ignore=true
   -Dmaven.test.redirectTestOutputToFile=true 2>&1 | tee maven.log`.
   - `maven.test.failure.ignore` sets surefire's `testFailureIgnore`. A failed test no longer stops the reactor, so
     CLI and conformance run their tests after core's font-dependent tests fail on Linux. A compilation error, an
     enforcer rule or a missing licence header still fails this step.
   - `maven.test.redirectTestOutputToFile` sets surefire's `redirectTestOutputToFile`. Each test class's standard
     output and error go to `target/surefire-reports/<class>-output.txt` instead of the console. Without it, Surefire
     3.5.2 forwards test output verbatim into the Maven log. A test could then print lines that look like Maven's own
     (a plugin line, a `Results:` block, a fork diagnostic) and mislead the gate. The property name matters: on
     Surefire 3.5.2, `-Dsurefire.redirectTestOutputToFile=true` had no effect, and only `maven.test.…` wrote the
     `-output.txt` files.
   - `shell: bash` makes GitHub Actions run the step with `-o pipefail`, so `tee` keeps Maven's exit status. The log
     copy is what the gate reads.
2. **Show font evidence** (`if: always()`, `shell: bash`) prints every `FONT-EVIDENCE ` line from
   `*/target/surefire-reports/*-output.txt` into the job log (`grep -h`). It prints nothing, and does not fail, when no
   such line or file exists. The `FontEvidence` extension (decision 1419) prints its records to standard output, so the
   redirect moves them into those files. This step brings every module's records back to the job log, where AGENTS.md
   and the user documentation tell readers to search. The extension's run files under `target/font-evidence/` are
   written directly, so the redirect does not affect them.
3. **Upload test evidence** (`actions/upload-artifact@v4`, `if: always()`) uploads one artifact named
   `test-evidence-attempt-<n>`, where `<n>` is `github.run_attempt`. It holds `maven.log` and every module's
   `target/surefire-reports/` and `target/font-evidence/`, with their module prefix. The reports folder includes the
   XML and text reports and the test output files. This is structured evidence to download next to the console log.
   The attempt number keeps a re-run from clashing with an earlier attempt's artifact.
   - `tee` creates `maven.log` as soon as the build step starts, so even a build that stops before any test uploads
     the log. `if-no-files-found: warn` applies only if the build step never ran its command.
   - Because of `always()`, the upload would also run after a failing gate. It is placed before the gate so the
     evidence is uploaded before the job is marked failed.
4. **Check test results** (`if: ${{ !cancelled() }}`) runs
   `python3 tools/ci/check_surefire.py --log maven.log --build-outcome <steps.build.outcome>`.

## The gate, `tools/ci/check_surefire.py`

The gate uses only the Python 3 standard library and parses the XML with `xml.etree.ElementTree`. It checks two
independent sources for every Maven module directly under the root that has a `pom.xml` and `src/test/java`. It reads
each module's artifactId from that `pom.xml`.

**The XML reports**, `target/surefire-reports/TEST-*.xml`:

- A report must be well-formed. Its root must be `<testsuite>`, and its `tests`, `failures`, `errors` and `skipped`
  attributes must be non-negative integers. Otherwise the report is unreadable and the gate fails.
- A non-zero `failures` or `errors` count, or a `<testcase>` child that holds a `<failure>` or `<error>`, fails the
  gate. Each failing case is printed as `classname#name`, or as the class name alone for a class-level error with an
  empty name.
- Test output stored in a report's `<system-out>` is element text, so markup quoted in it cannot fake or hide a result.

**Surefire's result per execution**, in the Maven log. The log is trustworthy because the redirect keeps test output
out of it.

- Each Surefire execution starts at its `--- surefire:<version>:test (<execution id>) @ <artifactId> ---` line. Older
  Maven prints `maven-surefire-plugin:` there, and the gate accepts both. The execution ends at the next plugin line,
  the reactor summary or the build result.
- Its result is the `Tests run: N, Failures: F, Errors: E, Skipped: S` line, optionally followed by `, Flakes: K`,
  that follows the execution's last `[INFO] Results:` line. Lines between the two are ignored, such as Surefire's
  failure list. Count lines anywhere else are ignored, such as the per-class lines.
- An execution ran tests if it printed the `T E S T S` banner or a `Running <class>` line.
- A module's result is the sum over its executions.

The job fails when:

- no XML report exists at all. The message points to the Maven step's log for the cause, and does not claim that no
  test ran;
- the Maven log is missing while the build step succeeded;
- a report is unreadable, or records a failure or error;
- an execution that ran tests has no result after `Results:`;
- an execution has a fork timeout or fork crash diagnostic. The gate looks for "There was a timeout", "timeout in the
  fork", "forked VM terminated", "forked process timed out", "Crashed tests:", `SurefireBooterForkException` or
  "Error occurred in starting fork". It matches them on an `[ERROR]` or `[WARNING]` line anywhere in the execution's
  section, and on any line after the execution's last `Results:` line. Surefire prints some continuation lines there
  without a level, for example after `[ERROR] There are test failures.`. Under `testFailureIgnore`, Maven can exit 0
  after a fork timeout;
- a module with tests has no report, or no result;
- a module's result records a failure or error. This is checked on its own, apart from the XML;
- a module's summed XML counts differ from its result. This is the reconciliation. It catches a report that
  Surefire could not write. One review reproduced this with Surefire 3.5.2: the failing class's file name exceeded
  the file system limit, Surefire logged the write error and wrote only the passing class's report, and Maven and the
  first version of this gate both exited 0.

**Output.** GitHub shows at most ten error annotations per step. The gate therefore keeps `::error::` annotations for
module-level errors, one per module and kind, and prints them first:

1. the build-step error;
2. module-level errors: fork problems (with their line count), unreadable reports (with their count), failing classes
   (with their count), a failing result, a count mismatch, a missing report or result;
3. warnings;
4. plain log lines, in three sections: "Fork problems reported by Surefire:", "Unreadable Surefire reports:" and
   "Failing test classes and cases:".

Annotation messages have `%`, CR and LF escaped. The gate ends with the number of reports, modules and tests it
checked.

When `--build-outcome` is not `success`, the gate prints one `::error::` line saying the Maven step did not succeed.
Modules without results, the absence of any report and a missing log then appear as `::warning::` lines. A Maven
that never started therefore produces a single error. Test failures that were recorded are still errors, and the
exit code is 1.

**History.** Each round came from independent reviews by Opus 5.5 and Sol 6.2:

- `d711842a`, the first version of this record, gated with inline `grep`/`awk` on the XML text and did not read the
  log.
- `1b73611b` moved the gate into this script and added the reconciliation with the log.
- `0de46b40` made the log reading track each Surefire execution and its `Results:` block, added the fork check and
  changed the output order.
- The last round added the test output redirect and the evidence step, the fork phrases after `Results:` on lines
  without a level, and one annotation per module and kind.

## Why

Before this change, Linux CI stopped at core's first failed test, so the evidence of decision 1419 covered core
only. Decision 1427 item 11 asks for the evidence of all three modules while CI still gates. Running with
`-Dmaven.test.failure.ignore=true` alone would make Maven succeed after a test failure. The gate makes the job fail
again. Reconciling with Surefire's own result means a lost report cannot turn a failure into a pass. Keeping test
output out of the log means a test cannot forge that result.

## Validation

Run on 2026-12-06 on macOS arm64 with JDK 21 and Maven 3.9.11 (wrapper), with no corpus in the checkout, on
`0de46b40` plus this fix. The workflow's step structure, `if` conditions and `env` were checked by loading it with
Ruby's YAML parser. The build and evidence commands were taken from it and run with
`bash --noprofile --norc -eo pipefail`, the shell options GitHub Actions uses for `shell: bash`.

`python3 tools/ci/test_check_surefire.py` passed 36 tests on synthetic reports and logs. They cover:

- **Results:** pass, failure, error, a class-level error with an empty name, and the output order (with 15 failing
  cases, 2 annotations, both before the case lines);
- **XML:** single-quoted attributes and a multi-line opening tag; CDATA and escaped `</testsuite>` and `<failure>` text
  in test output; a truncated report, a wrong root element and bad count attributes; NUL and invalid UTF-8; a report
  declared as ISO-8859-1. Twelve unreadable reports in one module give one annotation;
- **Reconciliation:** a missing module report; a missing class report caught by the log (the first round's blocker);
  a count mismatch without failures; a missing result;
- **Log reading:**
  - a count line with no `Results:` block;
  - a count line in test output, which is not double-counted;
  - a fake `Results:` block before the real one;
  - two executions summed, and a second execution that ran tests but has no result;
  - an execution that ran no tests;
  - per-class and other-plugin lines;
- **Fork problems:** five diagnostics, one on a `[WARNING]` line. Unprefixed continuation lines after
  `[ERROR] There are test failures.` give one annotation for two lines, and the dump-file note is not matched.
  Unprefixed fork text before `Results:` is ignored;
- **Accepted variants:** the older `maven-surefire-plugin:` prefix, `Flakes: N`, and CRLF line ends;
- **Missing inputs:** a missing log, an empty folder, a failed build step (one error, missing results as warnings), a
  Maven that never started (one error), and a failed build with recorded test failures;
- **Output:** annotation escaping and the command line's exit codes.

Each Maven run below used the workflow's build command, started from a clean `target/` (all `target/` folders
deleted first), and wrote its log through `tee`. The temporary test classes were deleted afterwards.

- **Full build with a noisy passing test.** A temporary `CiNoisyProbeTest` printed six lines:
  - a fake `[INFO] --- fake:1.0:test (spoof) @ org.hl7.fhir.uml.core ---` line;
  - a fake `Results:` block with `Tests run: 999`;
  - `[ERROR] There was a timeout in the fork`;
  - a fake reactor summary line;
  - a `FONT-EVIDENCE ` line.

  Maven exited 0. The results were core 1,209 tests (17 skipped, including the probe), CLI 48 and conformance 155
  (12 skipped). None of the probe's lines appeared in the Maven log; they went to its `-output.txt` file. The gate
  passed: "Checked 136 Surefire reports in 3 modules, 1412 tests." The XML totals of every real test class, including
  skipped, parameterized and dynamic tests, therefore match Surefire's results. The evidence step printed the probe's
  `FONT-EVIDENCE ` line and exited 0.
- **End to end with a failing font test.** The same build ran with the noisy test and a temporary
  `org.hl7.fhir.uml.text.CiGateProbeTest`. That test asserts a `JdkTextMeasurer` width of 1.0 for "probe" at 14 px,
  which always fails.
  - Maven exited 0 with all four reactor entries `SUCCESS`, and CLI and conformance still ran their tests.
  - The gate exited 1. It printed two annotations, "1 test classes record failures or errors" and "Surefire's result
    reports 1 failed", followed by `org.hl7.fhir.uml.text.CiGateProbeTest#failsOnPurpose (failure)`.
  - The Maven log held no `FONT-EVIDENCE ` line. The evidence step printed the real `FontEvidence` records: the
    failure with its evidence file, the host, the asserted value against the measured 39.75, and the text
    measurement.
  - The run file was written to `org.hl7.fhir.uml.core/target/font-evidence/`.
- **From earlier rounds, still valid:**
  - The blocker on real output: with the failing probe's report removed, the gate exited 1 on the count mismatch
    (tests 1208 against 1209).
  - A temporary test source with a syntax error, built with `-Dmaven.test.failure.ignore=true`, made Maven exit 1
    (`COMPILATION ERROR`).

## Limits

- **Linux CI stays red** until the cross-platform work ([decision 1397](1397-cross-platform-readiness.md),
  [decision 1414](1414-owner-answers-after-m7.md) item 5). The change makes the red run complete and gives it
  evidence. It does not make the run pass.
- The workflow itself was not run on GitHub here. The first push of this change is its first real run.
- **The gate trusts the Maven log only with test output redirected** (`-Dmaven.test.redirectTestOutputToFile=true`).
  Without it, a test's output reaches the log and can mislead the log reading. A local Maven run without the flag
  prints `FONT-EVIDENCE ` lines in its own output, as decision 1419 describes.
- **Running the gate locally** needs the same build CI runs:
  - every test of every module. A filtered run (`-Dtest=…`) or `-DskipTests` makes modules report a missing result
    or a count mismatch;
  - a clean `target/`. Stale reports from an earlier run fail the reconciliation (seen once during this work);
  - the redirect flag.
- **Several Surefire executions that run the same class** need distinct report file names (for example
  `reportNameSuffix`). Otherwise one execution's report replaces the other's and the reconciliation fails. The build
  has one Surefire execution per module today.
- The log reading depends on the console format of Surefire 3.5.2 and Maven 3.9. That covers:
  - the plugin line, including the older `maven-surefire-plugin:` prefix;
  - `[INFO] Results:` and the result line, including an optional `Flakes` count, with `[INFO]`, `[WARNING]` and
    `[ERROR]` levels;
  - LF or CRLF line ends.

  A format change would make the gate fail with "no Surefire result", never pass falsely. A parallel build (`-T`)
  interleaves module output, and CI does not use one.
- **Flaky-test reruns** (`rerunFailingTestsCount`) are not enabled in this build. With them, a report's header can
  count only the rerun while the console result counts both runs, and the reconciliation would fail falsely.
  Enabling reruns needs the gate to reconcile against `<testcase>` children instead of the header.
- The gate reads Surefire's results only. A failure outside Surefire that Maven does not report as a build error
  would not be caught. The reactor has no such step today: there is no failsafe and no exec step.
