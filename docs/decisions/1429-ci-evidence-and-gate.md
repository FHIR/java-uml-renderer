# 1429 CI collects every module's test evidence and still gates

Date: 2026-12-06. Implements item 11 of [decision 1427](1427-owner-answers-after-1426.md), the owner action that
[decision 1419](1419-font-dependent-test-evidence.md) left open ("Linux CI currently stops at core"). No application
code, test, baseline or test data changed.

## What changed

`.github/workflows/ci.yml`, job `verify`, now has three steps after the JDK setup:

1. **Build and test** (`id: build`, `shell: bash`) runs
   `./mvnw --batch-mode --no-transfer-progress verify -Dmaven.test.failure.ignore=true 2>&1 | tee maven.log`.
   - The flag sets surefire's `testFailureIgnore`. A failed test no longer stops the reactor, so CLI and conformance
     run their tests after core's font-dependent tests fail on Linux, and every module's `FONT-EVIDENCE ` lines reach
     the log.
   - The flag covers test failures only. A compilation error, an enforcer rule or a missing licence header still
     fails this step.
   - `shell: bash` makes GitHub Actions run the step with `-o pipefail`, so `tee` keeps Maven's exit status. The log
     copy is what the gate reconciles against.
2. **Upload test evidence** (`actions/upload-artifact@v4`, `if: always()`) uploads one artifact named
   `test-evidence-attempt-<n>`, where `<n>` is `github.run_attempt`. It holds `maven.log` and every module's
   `target/surefire-reports/` and `target/font-evidence/`, with their module prefix. This is structured evidence to
   download: the per-class XML and text reports and the evidence files, next to the console log. The attempt number
   keeps a re-run from clashing with an earlier attempt's artifact.
   - `tee` creates `maven.log` as soon as the build step starts, so even a build that stops before any test uploads
     the log. `if-no-files-found: warn` applies only if the build step never ran its command.
   - Because of `always()`, the upload would also run after a failing gate. It is placed before the gate so the
     evidence is uploaded before the job is marked failed.
3. **Check test results** (`if: ${{ !cancelled() }}`) runs
   `python3 tools/ci/check_surefire.py --log maven.log --build-outcome <steps.build.outcome>`.

## The gate, `tools/ci/check_surefire.py`

The gate uses only the Python 3 standard library and parses the XML with `xml.etree.ElementTree`. It checks two
independent sources for every Maven module directly under the root that has a `pom.xml` and `src/test/java`. It reads
each module's artifactId from that `pom.xml`.

**The XML reports**, `target/surefire-reports/TEST-*.xml`:

- A report must be well-formed. Its root must be `<testsuite>`, and its `tests`, `failures`, `errors` and `skipped`
  attributes must be non-negative integers. Otherwise the report is unreadable and the gate fails.
- A non-zero `failures` or `errors` count, or a `<testcase>` child that holds a `<failure>` or `<error>`, fails the
  gate.
- Each failing case is printed as `classname#name`, or as the class name alone for a class-level error with an empty
  name.
- Test output in `<system-out>` is element text, so markup quoted in it cannot fake or hide a result.

**Surefire's result per execution**, in the Maven log:

- Each Surefire execution starts at its `--- surefire:<version>:test (<execution id>) @ <artifactId> ---` line. Older
  Maven prints `maven-surefire-plugin:` there, and the gate accepts both. The execution ends at the next plugin line,
  the reactor summary or the build result.
- Its result is the `Tests run: N, Failures: F, Errors: E, Skipped: S` line, optionally followed by `, Flakes: K`,
  that follows the execution's last `[INFO] Results:` line. Lines between the two are ignored, such as Surefire's
  failure list. Count lines anywhere else are ignored. This covers the per-class lines, test output shaped like a
  count, and an earlier `Results:` block printed by a test.
- An execution ran tests if it printed the `T E S T S` banner or a `Running <class>` line.
- A module's result is the sum over its executions.

The job fails when:

- no XML report exists at all. The message points to the Maven step's log for the cause, and does not claim that no
  test ran;
- the Maven log is missing while the build step succeeded;
- a report is unreadable, or records a failure or error;
- an execution that ran tests has no result after `Results:`;
- an execution's section has a fork timeout or fork crash diagnostic: an `[ERROR]` or `[WARNING]` line with "There
  was a timeout", "timeout in the fork", "forked VM terminated", "forked process timed out", "Crashed tests:",
  `SurefireBooterForkException` or "Error occurred in starting fork". Under `testFailureIgnore`, Maven can exit 0
  after a fork timeout. Test output carries no Maven level, so it cannot trigger this check;
- a module with tests has no report, or no result;
- a module's result records a failure or error. This is checked on its own, apart from the XML;
- a module's summed XML counts differ from its result. This is the reconciliation. It catches a report that
  Surefire could not write. One review reproduced this with Surefire 3.5.2: the failing class's file name exceeded
  the file system limit, Surefire logged the write error and wrote only the passing class's report, and Maven and the
  first version of this gate both exited 0.

**Output.** The gate prints in this order:

1. the build-step error;
2. module-level errors, as `::error::` annotations;
3. warnings;
4. the failing classes and cases, as plain log lines under "Failing test classes and cases:".

GitHub shows at most ten error annotations per step, so the decisive module-level errors always reach the annotation
panel. A module with failing XML reports gets one module-level error that counts its failing classes. Annotation
messages have `%`, CR and LF escaped. The gate ends with the number of reports, modules and tests it checked.

When `--build-outcome` is not `success`, the gate prints one `::error::` line saying the Maven step did not succeed.
Modules without results, the absence of any report and a missing log then appear as `::warning::` lines. A Maven
that never started therefore produces a single error. Test failures that were recorded are still errors, and the
exit code is 1.

**History.** The first version of this record (commit `d711842a`) gated with inline `grep`/`awk` on the XML text and
without the log. Independent reviews by Opus 5.5 and Sol 6.2 replaced it with this script (`1b73611b`). A second
review round then made the log reading track each Surefire execution and its `Results:` block, added the
fork-diagnostic check and changed the output order.

## Why

Before this change, Linux CI stopped at core's first failed test, so the evidence of decision 1419 covered core
only. Decision 1427 item 11 asks for the evidence of all three modules while CI still gates. Running with
`-Dmaven.test.failure.ignore=true` alone would make Maven succeed after a test failure. The gate makes the job fail
again. Reconciling with Surefire's own result means a lost report cannot turn a failure into a pass.

## Validation

Run on 2026-12-06 on macOS arm64 with JDK 21 and Maven 3.9.11 (wrapper), with no corpus in the checkout, on
`1b73611b` plus this fix. The workflow's step structure, `if` conditions and `env` were checked by loading it with
Ruby's YAML parser.

`python3 tools/ci/test_check_surefire.py` passed 34 tests on synthetic reports and logs. They cover:

- **Results:** pass, failure, error, a class-level error with an empty name, and the output order (with 15 failing
  cases, 2 annotations, both before the case lines);
- **XML:** single-quoted attributes and a multi-line opening tag; CDATA and escaped `</testsuite>` and `<failure>` text
  in test output; a truncated report, a wrong root element and bad count attributes; NUL and invalid UTF-8; a report
  declared as ISO-8859-1;
- **Reconciliation:** a missing module report; a missing class report caught by the log (the first round's blocker);
  a count mismatch without failures; a missing result;
- **Log reading:**
  - a count line with no `Results:` block;
  - a count line in test output, which is not double-counted;
  - a fake `Results:` block in test output, superseded by the real one;
  - two executions summed, and a second execution that ran tests but has no result;
  - an execution that ran no tests;
  - four fork diagnostics, and fork-like text without a Maven level;
  - per-class and other-plugin lines;
- **Accepted variants:** the older `maven-surefire-plugin:` prefix, `Flakes: N`, and CRLF line ends;
- **Missing inputs:** a missing log, an empty folder, a failed build step (one error, missing results as warnings), a
  Maven that never started (one error), and a failed build with recorded test failures;
- **Output:** annotation escaping and the command line's exit codes.

Each Maven run below started from a clean `target/` (all module `target/` folders deleted first), and its output went
through `tee` with `pipefail`:

- **Full build:** `./mvnw --batch-mode --no-transfer-progress verify -Dmaven.test.failure.ignore=true` exited 0. Its
  results were core 1,208 tests (17 skipped), CLI 48 and conformance 155 (12 skipped). The gate passed on that log
  and the reports: "Checked 135 Surefire reports in 3 modules, 1411 tests." The XML totals of every real test class,
  including skipped, parameterized and dynamic tests, therefore match Surefire's results.
- **End to end:** the same full build with a temporary core test that always fails (`CiGateProbeTest`, deleted
  afterwards with its reports). Maven exited 0 with all four reactor entries `SUCCESS`, and CLI and conformance still
  ran their tests. The gate exited 1. It printed two annotations, "1 test classes record failures or errors" and
  "Surefire's result reports 1 failed", followed by `org.hl7.fhir.uml.CiGateProbeTest#failsOnPurpose (failure)`.
- **The blocker on real output:** the gate ran on that run's log after the probe's report was removed. It exited 1
  with core's result failure and "the XML reports (tests 1208, …) do not match Surefire's result (tests 1209,
  failures 1, …)".
- **From the first version, still valid** because the Maven step only gained `tee`: a temporary test source with a
  syntax error, built with `-Dmaven.test.failure.ignore=true`, made Maven exit 1 (`COMPILATION ERROR`).

## Limits

- **Linux CI stays red** until the cross-platform work ([decision 1397](1397-cross-platform-readiness.md),
  [decision 1414](1414-owner-answers-after-m7.md) item 5). The change makes the red run complete and gives it
  evidence. It does not make the run pass.
- The workflow itself was not run on GitHub here. The first push of this change is its first real run.
- **Running the gate locally** needs the same build CI runs:
  - every test of every module. A filtered run (`-Dtest=…`) or `-DskipTests` makes modules report a missing result
    or a count mismatch;
  - a clean `target/`. Stale reports from an earlier run fail the reconciliation (seen once during this work).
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
