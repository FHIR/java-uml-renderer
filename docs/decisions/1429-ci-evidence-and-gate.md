# 1429 CI collects every module's test evidence and still gates

Date: 2026-12-06. Implements item 11 of [decision 1427](1427-owner-answers-after-1426.md), the owner action that
[decision 1419](1419-font-dependent-test-evidence.md) left open ("Linux CI currently stops at core"). No application
code, test, baseline or test data changed.

## What changed

`.github/workflows/ci.yml`, job `verify`, now has three steps after the JDK setup:

1. **Build and test** runs `./mvnw --batch-mode --no-transfer-progress verify -Dmaven.test.failure.ignore=true`. The
   flag sets surefire's `testFailureIgnore`. A failed test no longer stops the reactor, so CLI and conformance run
   their tests after core's font-dependent tests fail on Linux, and every module's `FONT-EVIDENCE ` lines reach the
   log. The flag covers test failures only. A compilation error, an enforcer rule or a missing licence header still
   fails this step.
2. **Upload test evidence** (`actions/upload-artifact@v4`, `if: always()`) uploads every module's
   `target/surefire-reports/` and `target/font-evidence/` as one artifact named `test-evidence-attempt-<n>`, where `<n>` is
   `github.run_attempt`. The paths keep their module prefix. The attempt number keeps a re-run from clashing with the
   artifact of an earlier attempt. A run that broke before any test leaves a warning rather than failing this step.
3. **Check test results** (`if: ${{ !cancelled() }}`, inline bash, no dependencies) is the gate. It fails the job
   when:
   - no `*/target/surefire-reports/TEST-*.xml` exists at all (the build stopped before any test ran);
   - a module with `src/test/java` wrote no report;
   - a report has no readable `<testsuite>` element with `tests`, `failures` and `errors` counts, or no closing tag
     (for example, a truncated file);
   - a report's `failures` or `errors` count is not zero. For each such report it prints a GitHub `::error::` line
     with the test class, the counts and the report path, and then the name of each failing or erroring test case.

   It ends with the number of reports and tests checked. The counts come from the `<testsuite>` element's attributes,
   not from searching for `<failure` text, so test output captured in a report cannot fake or hide a failure.

The upload step runs before the gate so that the order of the two `always`-style steps does not matter.

## Why

Before this change, Linux CI stopped at core's first failed test, so the evidence of decision 1419 covered core
only. Decision 1427 item 11 asks for the evidence of all three modules while CI still gates. Running with
`-Dmaven.test.failure.ignore=true` alone would make Maven succeed after a test failure. The separate check makes the
job fail again, and the uploaded reports keep the evidence after the log expires.

## Validation

Run on 2026-12-06 on macOS arm64, JDK 21, Maven 3.9.11 (wrapper), bash 3.2 and BSD awk, from `2384496e` plus this
change. The gate's script was taken from the workflow with Ruby's YAML parser, which also confirmed the step
structure and the `if` conditions, and run with `bash --noprofile --norc -eo pipefail`, the shell options GitHub
Actions uses for `shell: bash`.

- `./mvnw verify -Dtest='VersionTest,MainOptionsTest,FontMetricsModeTest' -Dsurefire.failIfNoSpecifiedTests=false`
  wrote one passing report per module. Result: the gate passed ("Checked 3 surefire reports, 36 tests.").
- Copies of those reports in a temporary folder (not committed) were edited to test the failure cases. Each one
  failed the gate:
  - an added `<failure>` element and `failures="1"` (named `org.hl7.fhir.uml.VersionTest` and `versionIsExposed`);
  - an added `<error>` element and `errors="1"` in the CLI report (named the class and the test case);
  - an empty folder ("No surefire reports found");
  - the conformance reports removed ("has tests but wrote no surefire report");
  - the core report cut to 300 bytes ("Unreadable surefire report").
- End to end, a temporary core test that always fails (deleted afterwards) was run with
  `./mvnw verify -Dmaven.test.failure.ignore=true` and the same focused selectors plus that test. Maven exited 0 with
  all four reactor entries `SUCCESS`, and CLI and conformance still ran their tests. The gate then failed and named
  `org.hl7.fhir.uml.CiGateProbeTest` and `failsOnPurpose`.
- A temporary test source with a syntax error, built with `-Dmaven.test.failure.ignore=true`, made Maven exit 1
  (`COMPILATION ERROR`). A build error still fails the Maven step.

## Limits

- **Linux CI stays red** until the cross-platform work ([decision 1397](1397-cross-platform-readiness.md),
  [decision 1414](1414-owner-answers-after-m7.md) item 5). The change makes the red run complete and gives it
  evidence. It does not make the run pass.
- The workflow itself was not run on GitHub here, and the gate was not run under bash 5 and mawk (the
  `ubuntu-latest` defaults) because no container runtime was running on the development host. The script uses only
  features that bash 3.2 and POSIX awk share (`match`, `RSTART`, `RLENGTH`, bracket character classes). The first
  push of this change is the first real run.
- The gate reads surefire's reports only. A failure outside surefire that Maven does not report as a build error
  would not be caught. The reactor has no such step today: there is no failsafe and no exec step.
