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
   keeps a re-run from clashing with an earlier attempt's artifact. A run that broke before any test leaves a warning
   rather than failing this step.
   - Because of `always()`, the upload would also run after a failing gate. It is placed before the gate so the
     evidence is uploaded before the job is marked failed.
3. **Check test results** (`if: ${{ !cancelled() }}`) runs
   `python3 tools/ci/check_surefire.py --log maven.log --build-outcome <steps.build.outcome>`.

## The gate, `tools/ci/check_surefire.py`

The gate uses only the Python 3 standard library and parses the XML with `xml.etree.ElementTree`. It checks two
independent sources for every Maven module directly under the root that has a `pom.xml` and `src/test/java`:

- **The XML reports**, `target/surefire-reports/TEST-*.xml`. A report must be well-formed. Its root must be
  `<testsuite>`, and its `tests`, `failures`, `errors` and `skipped` attributes must be non-negative integers.
  Otherwise the report is unreadable and the gate fails. A non-zero `failures` or `errors` count, or a `<testcase>`
  child that holds a `<failure>` or `<error>`, fails the gate. Each failing case is printed as `classname#name`, or as
  the class name alone for a class-level error with an empty name. Test output in `<system-out>` is element text, so
  markup quoted in it cannot fake or hide a result.
- **Surefire's own aggregate line** per module in the Maven log: `Tests run: N, Failures: F, Errors: E, Skipped: S`,
  the line after `Results:` that has no `Time elapsed` part. The gate assigns each line to the module named on the
  preceding `--- surefire:…:test (…) @ <artifactId> ---` line. It reads the artifactId from each module's `pom.xml`.

The job fails when:

- no XML report exists at all. The message points to the Maven step's log for the cause, and does not claim that no
  test ran;
- the Maven log is missing;
- a module with tests has no report, or no aggregate line;
- a report is unreadable or records a failure or error;
- an aggregate line records a failure or error. This is checked on its own, apart from the XML;
- a module's summed XML counts differ from its aggregate line. This is the reconciliation. It catches a report that
  Surefire could not write. One review reproduced this with Surefire 3.5.2: the failing class's file name exceeded
  the file system limit, Surefire logged the write error and wrote only the passing class's report, and Maven and the
  first version of this gate both exited 0.

When `--build-outcome` is not `success`, the gate prints one `::error::` line saying the Maven step did not succeed.
Modules without results, and the absence of any report, then appear as `::warning::` lines rather than one error per
module that never ran. Test failures that were recorded are still errors, and the exit code is 1. Every message is a
GitHub Actions annotation with `%`, CR and LF escaped. The gate ends with the number of reports, modules and tests it
checked.

The first version of this record (commit `d711842a`) gated with inline `grep`/`awk` on the XML text and without the
log. Two independent reviews (Opus 5.5 and Sol 6.2) replaced it with this script.

## Why

Before this change, Linux CI stopped at core's first failed test, so the evidence of decision 1419 covered core
only. Decision 1427 item 11 asks for the evidence of all three modules while CI still gates. Running with
`-Dmaven.test.failure.ignore=true` alone would make Maven succeed after a test failure. The gate makes the job fail
again. Reconciling with Surefire's summary means a lost report cannot turn a failure into a pass.

## Validation

Run on 2026-12-06 on macOS arm64 with JDK 21 and Maven 3.9.11 (wrapper), on `d711842a` plus this fix, with no corpus
in the checkout. The workflow's step structure, `if` conditions and `env` were checked by loading it with Ruby's YAML
parser.

- `python3 tools/ci/test_check_surefire.py` passed 21 tests. They use synthetic reports and logs to cover:
  - pass, failure, error, and a class-level error with an empty name;
  - single-quoted attributes and a multi-line opening tag;
  - CDATA and escaped `</testsuite>` and `<failure>` text in test output;
  - a truncated report, a wrong root element and bad count attributes;
  - NUL and invalid UTF-8, and a report declared as ISO-8859-1;
  - a missing module report, and a missing class report caught by the log (the reviewed blocker);
  - a count mismatch without failures, a missing summary, and per-class or other-plugin lines that are not taken as
    summaries;
  - a missing log and an empty folder;
  - a failed build step (one error, with missing results reported as warnings) and a failed build with recorded test
    failures;
  - annotation escaping and the command line's exit codes.
- The full build, `./mvnw verify -Dmaven.test.failure.ignore=true` piped through `tee` with `pipefail`, exited 0. Its
  aggregate lines were core 1,208 tests (17 skipped), CLI 48 and conformance 155 (12 skipped). The gate passed on that
  log and the reports: "Checked 135 Surefire reports in 3 modules, 1411 tests." The XML totals of every real test
  class, including skipped, parameterized and dynamic tests, therefore match Surefire's summaries.
  - The first gate run on that log failed with a count mismatch in core. The cause was a stale report of an earlier
    local probe test in the uncleaned `target/`. The reconciliation caught it, so the check also guards against stale
    reports locally. CI always starts from a fresh checkout.
- **End to end:** a full run with a temporary core test that always fails (`CiGateProbeTest`, deleted afterwards
  with its reports). Maven exited 0 with all four reactor entries `SUCCESS`, and the CLI and conformance modules still
  ran their tests. The gate exited 1, naming `org.hl7.fhir.uml.CiGateProbeTest#failsOnPurpose (failure)` and the core
  summary's 1 failure.
- **The blocker on real output:** the gate ran on that run's log after the probe's report was removed. It exited 1
  with the summary failure and "the XML reports (tests 1208, …) do not match Surefire's summary (tests 1209,
  failures 1, …)".
- An empty folder exited 1 with "No Surefire XML report was found …; see the Maven step's log for the cause".
  `--build-outcome failure` exited 1 with the single build-step error.
- From the first version, still valid because the Maven step only gained `tee`: a temporary test source with a
  syntax error, built with `-Dmaven.test.failure.ignore=true`, made Maven exit 1 (`COMPILATION ERROR`).

## Limits

- **Linux CI stays red** until the cross-platform work ([decision 1397](1397-cross-platform-readiness.md),
  [decision 1414](1414-owner-answers-after-m7.md) item 5). The change makes the red run complete and gives it
  evidence. It does not make the run pass.
- The workflow itself was not run on GitHub here. The first push of this change is its first real run.
- The reconciliation depends on the console format of Surefire 3.5.2 and Maven 3.9. That covers the
  `--- surefire:<version>:test (<execution>) @ <artifactId> ---` line, with the older `maven-surefire-plugin:` prefix
  also accepted, and the aggregate line, with an optional `Flakes` count. A future change of that format would make
  the gate fail with "no Surefire result summary", never pass falsely. A parallel build (`-T`) would interleave
  module output, and CI does not use one.
- The gate reads Surefire's results only. A failure outside Surefire that Maven does not report as a build error
  would not be caught. The reactor has no such step today: there is no failsafe and no exec step.
