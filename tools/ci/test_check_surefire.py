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


def summary_block(artifact, tests, failures=0, errors=0, skipped=0):
    level = "ERROR" if failures or errors else ("WARNING" if skipped else "INFO")
    return ("[INFO] --- surefire:3.5.2:test (default-test) @ %s ---\n"
            "[INFO] Tests run: %d, Failures: %d, Errors: %d, Skipped: %d, Time elapsed: 0.1 s -- in x.Y\n"
            "[INFO] \n[INFO] Results:\n[INFO] \n[%s] Tests run: %d, Failures: %d, Errors: %d, Skipped: %d\n"
            "[INFO] \n[INFO] --- jar:3.4.2:jar (default-jar) @ %s ---\n"
            % (artifact, tests, failures, errors, skipped, level, tests, failures, errors, skipped, artifact))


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

    def write_log(self, *blocks):
        self.log.write_text("[INFO] Scanning for projects...\n" + "".join(blocks) + "[INFO] BUILD SUCCESS\n")

    def passing(self):
        """Both modules pass: core 2 tests in one class, cli 1 test."""
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("one", None), ("two", None)]))
        self.put("mod.cli", "b.CliTest", report("b.CliTest", [("only", None)]))
        self.write_log(summary_block("mod.core", 2), summary_block("mod.cli", 1))

    def run_gate(self, outcome="success", log=True):
        out = io.StringIO()
        code = c.check(self.root, str(self.log) if log else None, outcome, out)
        return code, out.getvalue()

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
        self.assertIn("::error::a.CoreTest: 1 failed, 0 in error", out)
        self.assertIn("    a.CoreTest#two (failure)", out)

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
        self.assertIn("::error::Unreadable Surefire report mod.core/target/surefire-reports/TEST-a.CoreTest.xml", out)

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
        self.assertIn("::error::mod.core: Surefire's summary reports 1 failed and 0 in error.", out)
        self.assertIn("::error::mod.core: the XML reports (tests 2, failures 0, errors 0, skipped 0) do not match "
                      "Surefire's summary (tests 3, failures 1, errors 0, skipped 0)", out)

    def test_count_mismatch_without_failures_fails(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2, skipped=1), summary_block("mod.cli", 1))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("do not match Surefire's summary", out)

    def test_missing_summary_for_a_module_fails(self):
        self.passing()
        self.write_log(summary_block("mod.core", 2))
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("::error::mod.cli has tests but the Maven log has no Surefire result summary for mod.cli.",
                      out)

    def test_per_class_lines_and_other_plugins_are_not_summaries(self):
        self.passing()
        self.log.write_text(
            "[INFO] --- surefire:3.5.2:test (default-test) @ mod.core ---\n"
            "[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.1 s -- in a.CoreTest\n"
            "[INFO] --- exec:3.1:exec (other) @ mod.cli ---\n"
            "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0\n")
        code, out = self.run_gate()
        self.assertEqual(code, 1)
        self.assertIn("no Surefire result summary for mod.core", out)
        self.assertIn("no Surefire result summary for mod.cli", out)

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
        self.assertIn("::error::The Maven build step did not succeed (outcome: failure)", out)
        self.assertIn("::warning::mod.core has tests but wrote no Surefire XML report.", out)
        self.assertIn("::warning::No Surefire XML report was found", out)

    def test_failed_build_still_reports_test_failures_as_errors(self):
        self.put("mod.core", "a.CoreTest", report("a.CoreTest", [("two", "failure")]))
        self.write_log(summary_block("mod.core", 1, failures=1))
        code, out = self.run_gate(outcome="failure")
        self.assertEqual(code, 1)
        self.assertIn("::error::a.CoreTest: 1 failed", out)
        self.assertIn("::warning::mod.cli has tests but wrote no Surefire XML report.", out)

    def test_annotation_messages_are_escaped(self):
        out = io.StringIO()
        c.Gate(out).error("100% line1\nline2")
        self.assertEqual(out.getvalue(), "::error::100%25 line1%0Aline2\n")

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
