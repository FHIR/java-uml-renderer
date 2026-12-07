#!/usr/bin/env python3
"""Tests of check_surefire.py with synthetic Surefire reports and Maven logs (stdlib unittest).

    python3 tools/ci/test_check_surefire.py
"""
import io
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_surefire as c  # noqa: E402

MODULES = ("mod.core", "mod.cli")


def report(cls, cases, failures=None, errors=None, skipped=0, tests=None, extra=""):
    """A Surefire XML report; cases is a list of (name, kind) with kind None, 'failure', 'error' or 'skipped'."""
    body = []
    for name, kind in cases:
        if kind is None:
            body.append('  <testcase name="%s" classname="%s" time="0.001"/>' % (name, cls))
        else:
            body.append('  <testcase name="%s" classname="%s" time="0.001">\n    <%s message="m" type="T">trace</%s>'
                        '\n  </testcase>' % (name, cls, kind, kind))
    count = lambda k: sum(1 for _, kind in cases if kind == k)  # noqa: E731
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<testsuite name="%s" time="0.1" tests="%d" errors="%d" '
            'skipped="%d" failures="%d">\n%s%s\n</testsuite>\n'
            % (cls, len(cases) if tests is None else tests, count("error") if errors is None else errors,
               skipped or count("skipped"), count("failure") if failures is None else failures,
               "\n".join(body), extra))


def header(artifact, execution="default-test", goal="surefire:3.5.2:test"):
    return "[INFO] --- %s (%s) @ %s ---\n" % (goal, execution, artifact)


def run_lines(tests, failures=0, errors=0, skipped=0, output=""):
    """The part of a Surefire execution before its Results block: banner, one class, its count line."""
    return ("[INFO] \n[INFO] -------------------------------------------------------\n[INFO]  T E S T S\n"
            "[INFO] -------------------------------------------------------\n[INFO] Running x.Y\n%s"
            "[INFO] Tests run: %d, Failures: %d, Errors: %d, Skipped: %d, Time elapsed: 0.1 s -- in x.Y\n"
            % (output, tests, failures, errors, skipped))


def results(tests, failures=0, errors=0, skipped=0, flakes=None):
    level = "ERROR" if failures or errors else ("WARNING" if skipped or flakes else "INFO")
    detail = "[ERROR] Failures: \n[ERROR]   Y.two:33 expected: <1> but was: <2>\n[INFO] \n" if failures else ""
    return ("[INFO] \n[INFO] Results:\n[INFO] \n%s[%s] Tests run: %d, Failures: %d, Errors: %d, Skipped: %d%s\n"
            "[INFO] \n" % (detail, level, tests, failures, errors, skipped,
                           "" if flakes is None else ", Flakes: %d" % flakes))


def summary_block(artifact, tests, failures=0, errors=0, skipped=0, execution="default-test", output=""):
    return (header(artifact, execution) + run_lines(tests, failures, errors, skipped, output)
            + results(tests, failures, errors, skipped) + "[INFO] \n" + header(artifact, "default-jar", "jar:3.4.2:jar"))


class GateTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        (self.root / "pom.xml").write_text("<project><artifactId>parent</artifactId></project>")
        for m in MODULES:
            (self.root / m / "src" / "test" / "java").mkdir(parents=True)
            (self.root / m / "target" / "surefire-reports").mkdir(parents=True)
            (self.root / m / "pom.xml").write_text(
                '<project xmlns="http://maven.apache.org/POM/4.0.0"><parent><artifactId>parent</artifactId></parent>'
                "<artifactId>%s</artifactId></project>" % m)
        self.log = self.root / "maven.log"

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, module, cls, text):
        path = self.root / module / "target" / "surefire-reports" / ("TEST-%s.xml" % cls)
        path.write_bytes(text if isinstance(text, bytes) else text.encode("utf-8"))
        return path

    def write_log(self, *blocks, newline="\n"):
        text = "[INFO] Scanning for projects...\n" + "".join(blocks) + "[INFO] Reactor Summary\n[INFO] BUILD SUCCESS\n"
        self.log.write_bytes(text.replace("\n", newline).encode("utf-8"))

    def passing(self):
        """Both modules pass: core 2 tests in one class, cli 1 test."""
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", None)]))
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", None)]))
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1))

    def run_gate(self, outcome="success", log=True, informational=False):
        out = io.StringIO()
        code = c.check(self.root, str(self.log) if log else None, outcome, out, informational)
        return code, out.getvalue()

    # Passing and failing results

    def test_passing_reports_and_log_pass(self):
        self.passing()
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)
        self.assertNotIn("::error::", out)
        self.assertIn("Checked 2 Surefire reports in 2 modules, 3 tests.", out)

    def test_failure_names_class_and_method(self):
        self.passing()
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", "failure")]))
        self.write_log(summary_block("mod.core", 2, failures=1), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core: 1 test classes record failures or errors", out)
        self.assertIn("::error::mod.core: Surefire's result reports 1 failed and 0 in error.", out)
        self.assertIn("\na.CoreTest: 1 failed, 0 in error", out)
        self.assertIn("\n    a.CoreTest#two (failure)", out)

    def test_error_is_reported(self):
        self.passing()
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", "error")]))
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1, errors=1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("    b.CliTest#only (error)", out)

    def test_class_level_error_with_empty_name_falls_back_to_class(self):
        self.passing()
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("", "error")]))
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1, errors=1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("    b.CliTest (error)", out)
        self.assertNotIn("b.CliTest#", out)

    def test_module_errors_print_before_case_lines_and_cases_are_not_annotations(self):
        """GitHub shows ten annotations per step: the module-level errors come first, the cases are plain lines."""
        cases = [("t%d" % i, "failure") for i in range(15)]
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", cases))
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", None)]))
        self.write_log(summary_block("mod.core", 15, failures=15), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        lines = out.splitlines()
        annotations = [i for i, line in enumerate(lines) if line.startswith("::")]
        cases_at = lines.index("Failing test classes and cases:")
        self.assertEqual(len(annotations), 2, out)
        self.assertTrue(all(i < cases_at for i in annotations), out)
        self.assertEqual(sum(1 for line in lines if line.startswith("    a.CoreTest#t")), 15)

    # XML parsing

    def test_single_quotes_and_multi_line_opening_tag_are_parsed(self):
        self.passing()
        self.put("mod.cli", "b.CliTest", "<?xml version='1.0'?>\n<testsuite\n  name='b.CliTest'\n  tests='1'\n"
                                         "  errors='0' skipped='0'\n  failures='1'>\n<testcase name='only' "
                                         "classname='b.CliTest'><failure/></testcase></testsuite>")
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1, failures=1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("    b.CliTest#only (failure)", out)

    def test_test_output_mentioning_failure_markup_does_not_count(self):
        self.passing()
        noise = ("\n  <system-out><![CDATA[</testsuite>\n<failure message='x'/>\n<testsuite tests=\"9\">]]>"
                 "</system-out>\n  <system-err>&lt;failure&gt; &lt;/testsuite&gt;</system-err>")
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", None)], extra=noise))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_truncated_report_fails(self):
        self.passing()
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", None)])[:150])
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core: 1 Surefire reports are unreadable (listed in the log).", out)
        self.assertIn("Unreadable Surefire reports:\n    mod.core/target/surefire-reports/TEST-a.CoreTest.xml: not "
                      "well-formed XML", out)
        self.assertNotIn("do not match", out)

    def test_unreadable_reports_of_a_module_share_one_annotation(self):
        self.passing()
        for i in range(12):
            self.put("mod.core", "a.Broken%d" % i, "<testsuite")
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertEqual(out.count("::error::"), 1, out)
        self.assertIn("::error::mod.core: 12 Surefire reports are unreadable", out)
        self.assertEqual(sum(1 for line in out.splitlines() if "TEST-a.Broken" in line), 12)

    def test_wrong_root_or_bad_counts_fail(self):
        for text in ('<testsuites tests="1" failures="0" errors="0" skipped="0"/>',
                     '<testsuite tests="1" failures="0" errors="0"/>',
                     '<testsuite tests="1" failures="-1" errors="0" skipped="0"/>',
                     '<testsuite tests="x" failures="0" errors="0" skipped="0"/>'):
            with self.subTest(text=text):
                self.passing()
                self.put("mod.cli", "b.CliTest", text)
                code, out = self.run_gate()
                self.assertEqual(code, 1)
                self.assertIn("Unreadable Surefire report", out)

    def test_nul_and_invalid_utf8_fail_as_unreadable(self):
        for raw in (b'<?xml version="1.0" encoding="UTF-8"?>\n<testsuite tests="1"\x00/>',
                    b'<?xml version="1.0" encoding="UTF-8"?>\n<testsuite name="\xff\xfe" tests="1" failures="0" '
                    b'errors="0" skipped="0"/>'):
            with self.subTest(raw=raw):
                self.passing()
                self.put("mod.cli", "b.CliTest", raw)
                code, out = self.run_gate()
                self.assertEqual(code, 1)
                self.assertIn("Unreadable Surefire report", out)

    def test_declared_latin1_report_is_read(self):
        self.passing()
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("caf\xe9", None)])
                 .replace("UTF-8", "ISO-8859-1").encode("latin-1"))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    # Reconciliation with the log

    def test_missing_module_report_fails(self):
        self.passing()
        (self.root / "mod.cli" / "target" / "surefire-reports" / "TEST-b.CliTest.xml").unlink()
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.cli has tests but wrote no Surefire XML report.", out)

    def test_missing_class_report_is_caught_by_the_log(self):
        """Surefire could not write the failing class's report: the XML alone passes, the log does not."""
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", None)]))
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", None)]))
        self.write_log(summary_block("mod.core", 3, failures=1), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core: Surefire's result reports 1 failed and 0 in error.", out)
        self.assertIn("::error::mod.core: the XML reports (tests 2, failures 0, errors 0, skipped 0) do not match "
                      "Surefire's result (tests 3, failures 1, errors 0, skipped 0)", out)

    def test_count_mismatch_without_failures_fails(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2, skipped=1), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("do not match Surefire's result", out)

    def test_missing_summary_for_a_module_fails(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.cli has tests but the Maven log has no Surefire result for mod.cli.", out)

    def test_count_line_without_results_block_is_not_a_result(self):
        """An aggregate-shaped line outside a Results: block (here the only one) does not count."""
        self.passing()
        self.write_log(summary_block("mod.core", 2),
                       header("mod.cli") + run_lines(1) + "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0\n")
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.cli (surefire execution default-test) ran tests but the Maven log has no result "
                      "line after its Results: block.", out)
        self.assertIn("no Surefire result for mod.cli", out)

    def test_count_line_in_test_output_is_not_double_counted(self):
        self.passing()
        noise = "[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0\n"
        self.write_log(summary_block("mod.core", 2, output=noise), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_fake_results_block_in_test_output_is_superseded_by_the_real_one(self):
        self.passing()
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", "failure")]))
        fake = "[INFO] Results:\n[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0\n"
        self.write_log(summary_block("mod.core", 2, failures=1, output=fake), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core: Surefire's result reports 1 failed and 0 in error.", out)
        self.assertNotIn("do not match", out)

    def test_two_executions_are_summed(self):
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", None)]))
        self.put("mod.core", "a.SlowTest", report("a.SlowTest", [("three", None)]))
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", None)]))
        self.write_log(summary_block("mod.core", 2), summary_block("mod.core", 1, execution="slow-tests"),
                       summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_second_execution_without_result_fails(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2), header("mod.core", "slow-tests") + run_lines(1)
                       + "[INFO] \n" + header("mod.core", "default-jar", "jar:3.4.2:jar"), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core (surefire execution slow-tests) ran tests but the Maven log has no result",
                      out)

    def test_execution_that_ran_no_tests_needs_no_result(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2), header("mod.core", "none") + "[INFO] No tests to run.\n",
                       summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_fork_problems_fail(self):
        for diagnostic in ("[ERROR] There was a timeout in the fork",
                           "[WARNING] The forked VM terminated without saying properly goodbye. VM crash or "
                           "System.exit called?",
                           "[ERROR] ExecutionException The forked VM terminated without properly saying goodbye. "
                           "VM crash or System.exit called?",
                           "[ERROR] Crashed tests:",
                           "[ERROR] org.apache.maven.surefire.booter.SurefireBooterForkException: There was an error "
                           "in the forked process"):
            with self.subTest(diagnostic=diagnostic):
                self.passing()
                block = summary_block("mod.cli", 1)
                cut = block.index("[INFO] --- jar")
                self.write_log(summary_block("mod.core", 2), block[:cut] + diagnostic + "\n" + block[cut:])
                code, out = self.run_gate()
                self.assertEqual(code, 1)
                self.assertIn("::error::mod.cli: Surefire reported a fork timeout or crash (1 diagnostic lines, "
                              "listed in the log).", out)
                self.assertIn("Fork problems reported by Surefire:\n    mod.cli (surefire execution default-test): "
                              + diagnostic, out)

    def test_unprefixed_fork_lines_after_results_fail_and_share_one_annotation(self):
        """Surefire prints continuation lines without a level after "There are test failures."."""
        self.passing()
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", "failure")]))
        tail = ("[ERROR] There are test failures.\n\nSee /w/mod.core/target/surefire-reports for the individual test "
                "results.\nSee dump files (if any exist) [date].dump, [date]-jvmRun[N].dump and [date].dumpstream.\n"
                "ExecutionException The forked VM terminated without properly saying goodbye. VM crash or "
                "System.exit called?\nCommand was /bin/sh -c cd /w/mod.core && java -jar surefirebooter.jar\n"
                "Crashed tests:\na.CoreTest\n")
        block = summary_block("mod.core", 2, failures=1)
        cut = block.index("[INFO] --- jar")
        self.write_log(block[:cut] + tail + block[cut:], summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core: Surefire reported a fork timeout or crash (2 diagnostic lines", out)
        self.assertIn("    mod.core (surefire execution default-test): Crashed tests:", out)
        self.assertNotIn("dumpstream", out.split("Fork problems reported by Surefire:")[1].split("Failing")[0])

    def test_unprefixed_fork_text_before_results_is_not_a_diagnostic(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2, output="There was a timeout in the fork\n"),
                       summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_per_class_lines_and_other_plugins_are_not_results(self):
        self.passing()
        self.log.write_text(
            header("mod.core") + run_lines(2) + header("mod.cli", "other", "exec:3.1:exec") + results(1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("no Surefire result for mod.core", out)
        self.assertIn("no Surefire result for mod.cli", out)

    # Accepted log variants

    def test_older_plugin_prefix_is_accepted(self):
        self.passing()
        old = lambda a, n: (header(a, goal="maven-surefire-plugin:2.22.2:test") + run_lines(n)  # noqa: E731
                            + results(n))
        self.write_log(old("mod.core", 2), old("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_flakes_count_is_accepted(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2),
                       header("mod.cli") + run_lines(1) + results(1, flakes=1))
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    def test_crlf_log_is_accepted(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1), newline="\r\n")
        code, out = self.run_gate()
        self.assertEqual(code, 0, out)

    # Missing inputs and a failed build

    def test_missing_log_fails(self):
        self.passing()
        code, out = self.run_gate(log=False)
        self.assertEqual(code, 1)
        self.assertIn("::error::Maven console log not found", out)

    def test_empty_directory_fails(self):
        with tempfile.TemporaryDirectory() as empty:
            log = Path(empty) / "maven.log"
            log.write_text("[INFO] BUILD FAILURE\n")
            out = io.StringIO()
            code = c.check(Path(empty), str(log), "success", out)
        self.assertEqual(code, 1)
        self.assertIn("::error::No Surefire XML report was found", out.getvalue())
        self.assertIn("see the Maven step's log for the cause", out.getvalue())

    def test_failed_build_reports_once_and_demotes_missing_results(self):
        self.write_log()
        code, out = self.run_gate(outcome="failure")
        self.assertEqual(code, 1)
        self.assertEqual(out.count("::error::"), 1, out)
        self.assertTrue(out.startswith("::error::The Maven build step did not succeed (outcome: failure)"), out)
        self.assertIn("::warning::mod.core has tests but wrote no Surefire XML report.", out)
        self.assertIn("::warning::No Surefire XML report was found", out)

    def test_maven_that_never_started_gives_only_the_build_error(self):
        code, out = self.run_gate(outcome="failure", log=False)
        self.assertEqual(code, 1)
        self.assertEqual(out.count("::error::"), 1, out)
        self.assertIn("::warning::Maven console log not found", out)

    def test_failed_build_still_reports_test_failures_as_errors(self):
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("two", "failure")]))
        self.write_log(summary_block("mod.core", 1, failures=1))
        code, out = self.run_gate(outcome="failure")
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.core: Surefire's result reports 1 failed", out)
        self.assertIn("    a.CoreTest#two (failure)", out)
        self.assertIn("::warning::mod.cli has tests but wrote no Surefire XML report.", out)

    # Informational test failures (decision 1439)

    def test_informational_failures_are_warnings_and_pass(self):
        self.passing()
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", "failure")]))
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", "error")]))
        self.write_log(summary_block("mod.core", 2, failures=1), summary_block("mod.cli", 1, errors=1))
        code, out = self.run_gate(informational=True)
        self.assertEqual(code, 0, out)
        self.assertNotIn("::error::", out)
        self.assertIn("::warning::mod.core: 1 test classes record failures or errors", out)
        self.assertIn("::warning::mod.cli: Surefire's result reports 0 failed and 1 in error.", out)
        self.assertIn("    a.CoreTest#two (failure)", out)
        self.assertIn("Test failures and errors are informational", out)

    def test_informational_failures_still_fail_on_everything_else(self):
        self.passing()
        self.write_log(summary_block("mod.core", 3), summary_block("mod.cli", 1))
        code, out = self.run_gate(informational=True)
        self.assertEqual(code, 1, out)
        self.assertIn("::error::mod.core: the XML reports", out)
        self.write_log(summary_block("mod.core", 2))
        code, out = self.run_gate(informational=True)
        self.assertEqual(code, 1, out)
        self.assertIn("::error::mod.cli has tests but the Maven log has no Surefire result", out)
        self.passing()
        code, out = self.run_gate(outcome="failure", informational=True)
        self.assertEqual(code, 1, out)
        self.assertIn("::error::The Maven build step did not succeed", out)

    def test_informational_failures_still_fail_on_a_crash_or_a_bad_report(self):
        self.passing()
        block = summary_block("mod.cli", 1)
        cut = block.index("[INFO] --- jar")
        self.write_log(summary_block("mod.core", 2), block[:cut] + "[ERROR] There was a timeout in the fork\n"
                       + block[cut:])
        code, out = self.run_gate(informational=True)
        self.assertEqual(code, 1, out)
        self.assertIn("::error::mod.cli: Surefire reported a fork timeout or crash", out)
        self.passing()
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", None)])[:150])
        code, out = self.run_gate(informational=True)
        self.assertEqual(code, 1, out)
        self.assertIn("::error::mod.core: 1 Surefire reports are unreadable", out)
        self.passing()
        (self.root / "mod.cli" / "target" / "surefire-reports" / "TEST-b.CliTest.xml").unlink()
        code, out = self.run_gate(informational=True)
        self.assertEqual(code, 1, out)
        self.assertIn("::error::mod.cli has tests but wrote no Surefire XML report.", out)

    def test_a_report_whose_cases_fail_beyond_its_header_fails_in_both_modes(self):
        for informational in (False, True):
            with self.subTest(informational=informational):
                self.passing()
                self.put("mod.core", "a.CoreTest",
                         report("a.CoreTest", [("one", None), ("two", "failure")], failures=0))
                code, out = self.run_gate(informational=informational)
                self.assertEqual(code, 1, out)
                self.assertIn("::error::mod.core: 1 Surefire reports list more failing test cases than their header "
                              "counts", out)
                self.assertIn("1 failing and 0 erroring test cases, but the header has failures=0 errors=0", out)

    def test_informational_failures_on_the_command_line(self):
        self.passing()
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", "failure")]))
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1, failures=1))
        script = os.path.join(os.path.dirname(os.path.abspath(__file__)), "check_surefire.py")
        run = subprocess.run([sys.executable, script, "--root", str(self.root), "--log", str(self.log),
                              "--informational-failures"], capture_output=True, text=True)
        self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
        self.assertIn("::warning::mod.cli: Surefire's result reports 1 failed", run.stdout)

    # Output

    def test_annotation_messages_are_escaped(self):
        out = io.StringIO()
        gate = c.Gate(out)
        gate.error("100% line1\nline2")
        gate.flush("done")
        self.assertEqual(out.getvalue(), "::error::100%25 line1%0Aline2\ndone\n")

    def test_command_line_exit_code(self):
        self.passing()
        script = os.path.join(os.path.dirname(os.path.abspath(__file__)), "check_surefire.py")
        ok = subprocess.run([sys.executable, script, "--root", str(self.root), "--log", str(self.log)],
                            capture_output=True, text=True)
        self.assertEqual(ok.returncode, 0, ok.stdout + ok.stderr)
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", "failure")]))
        bad = subprocess.run([sys.executable, script, "--root", str(self.root), "--log", str(self.log),
                              "--build-outcome", "success"], capture_output=True, text=True)
        self.assertEqual(bad.returncode, 1, bad.stdout + bad.stderr)


if __name__ == "__main__":
    unittest.main()
