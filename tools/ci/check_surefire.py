#!/usr/bin/env python3
"""CI test gate: fail when the Surefire results of any module record a failure or error (decision 1429).

    python3 tools/ci/check_surefire.py --log maven.log [--root .] [--build-outcome success] [--informational-failures]

CI runs Maven with -Dmaven.test.failure.ignore=true, so Maven itself succeeds after failed tests. This script restores
the gate from two independent sources:

- the XML reports, ``<module>/target/surefire-reports/TEST-*.xml`` of every module directly under ``--root`` that has
  a ``pom.xml`` and ``src/test/java``;
- the Maven console log. Each Surefire execution starts at its ``--- surefire:<version>:test (<execution id>) @
  <artifactId> ---`` line (``maven-surefire-plugin:`` in older Maven) and ends at the next plugin line or the reactor
  summary. Its result is the ``Tests run: N, Failures: F, Errors: E, Skipped: S`` line (optionally ``, Flakes: K``)
  that follows its last ``Results:`` line; count lines anywhere else are ignored. A module's result is the sum over
  its executions.

The log is trusted only because CI runs Maven with -Dmaven.test.redirectTestOutputToFile=true: Surefire then writes
test output to ``target/surefire-reports/*-output.txt`` instead of the console, so a test cannot print lookalike
plugin lines, ``Results:`` blocks or fork diagnostics into it.

It fails when:

- no report exists, a report is unreadable, or a report records a failure or error;
- a Surefire execution that ran tests (it printed the ``T E S T S`` banner or a ``Running`` line) has no result after
  ``Results:``;
- an execution's section has a fork timeout or fork crash diagnostic: on an ``[ERROR]`` or ``[WARNING]`` line
  anywhere in the section, or on any line after its last ``Results:`` line (Surefire prints some continuation lines
  without a level);
- a module with tests has no report or no result, a result records a failure or error, or the module's report totals
  differ from its result (a report Surefire could not write).

With ``--informational-failures`` (decision 1439), test failures and errors recorded by a report or a result are
reported as ``::warning::`` annotations and do not fail the gate; everything else above still does: a build step that
did not succeed, a missing or unreadable report, a missing result, a fork timeout or crash, and report totals that
differ from the result. CI uses it on Linux until the font-dependent tests pass there (decision 1414 item 5).

GitHub Actions shows only the first ten error annotations of a step, so ``::error::`` annotations are kept for
module-level errors, one per module and kind, and printed first; the individual fork diagnostics, unreadable reports
and failing test cases follow as plain log lines. When ``--build-outcome`` says the Maven step did not succeed, the
gate says so once and reports missing results (and a missing log) as warnings; the exit code is still 1.

Limits:

- the build must run every test of every module (no -Dtest, no -DskipTests, no -T) from a clean ``target/``, as CI
  does; stale reports or filtered runs fail the reconciliation;
- several Surefire executions that run the same class must give their reports distinct file names (for example
  with ``reportNameSuffix``), or one report replaces the other and the reconciliation fails;
- flaky-test reruns (rerunFailingTestsCount) are not enabled in this build; with them the XML header can count only
  the rerun while the console counts both, and the reconciliation would fail.

Python 3 standard library only.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Dict, List, Optional

COUNT_KEYS = ("tests", "failures", "errors", "skipped")

PLUGIN_LINE = re.compile(r"^\[INFO\] --- (?P<goal>\S+)(?: \((?P<execution>[^)]*)\))? @ (?P<artifact>\S+) ---\s*$")
SECTION_END = re.compile(r"^\[INFO\] (?:Reactor Summary|BUILD SUCCESS|BUILD FAILURE)")
RESULTS_LINE = re.compile(r"^\[INFO\] Results:\s*$")
AGGREGATE_LINE = re.compile(r"^\[(?:INFO|WARNING|ERROR)\] Tests run: (?P<tests>\d+), Failures: (?P<failures>\d+), "
                            r"Errors: (?P<errors>\d+), Skipped: (?P<skipped>\d+)(?:, Flakes: \d+)?\s*$")
RAN_TESTS_LINE = re.compile(r"^\[INFO\] (?: T E S T S\s*$|Running \S)")
FORK_PHRASE = re.compile(r"There was a timeout|timeout in the fork|forked VM terminated|forked process timed out|"
                         r"Crashed tests:|SurefireBooterForkException|Error occurred in starting fork", re.IGNORECASE)
LEVEL_PREFIX = re.compile(r"^\[(?:ERROR|WARNING)\] ")
POM_NS = re.compile(r"^\{[^}]*\}")

FORK_SECTION = "Fork problems reported by Surefire:"
UNREADABLE_SECTION = "Unreadable Surefire reports:"
FAILING_SECTION = "Failing test classes and cases:"


class Gate:
    """Collects messages; module-level errors print before per-class detail, which prints as plain lines."""

    def __init__(self, out):
        self.out = out
        self.failed = False
        self.first = []   # build-step error
        self.errors = []
        self.warnings = []
        self.details: Dict[str, List[str]] = {}

    @staticmethod
    def _escape(message):
        return message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")

    def error(self, message, first=False):
        self.failed = True
        (self.first if first else self.errors).append("::error::" + self._escape(message))

    def warning(self, message):
        self.warnings.append("::warning::" + self._escape(message))

    def detail(self, section, message):
        self.details.setdefault(section, []).append(message)

    def flush(self, closing):
        for line in self.first + self.errors + self.warnings:
            print(line, file=self.out)
        for section in (FORK_SECTION, UNREADABLE_SECTION, FAILING_SECTION):
            if section in self.details:
                print(section, file=self.out)
                for line in self.details[section]:
                    print(line, file=self.out)
        print(closing, file=self.out)


class Execution:
    """One Surefire execution's section of the Maven log."""

    def __init__(self, artifact, execution):
        self.artifact = artifact
        self.execution = execution or "?"
        self.ran_tests = False
        self.after_results = False
        self.seen_results = False
        self.result: Optional[Dict[str, int]] = None
        self.fork_problems: List[str] = []
        self.tail: List[str] = []   # unprefixed lines after the last Results: line

    def close(self):
        """Add the fork phrases found on unprefixed lines after the execution's last Results: line."""
        self.fork_problems.extend(line for line in self.tail if FORK_PHRASE.search(line))
        self.tail = []


def artifact_id(pom):
    """The project's own artifactId from a pom.xml (not the parent's), or None."""
    try:
        root = ET.parse(pom).getroot()
    except (ET.ParseError, OSError):
        return None
    for child in root:
        if POM_NS.sub("", child.tag) == "artifactId":
            return (child.text or "").strip() or None
    return None


def modules_with_tests(root):
    """[(directory, artifactId)] of the Maven modules directly under root that have src/test/java."""
    found = []
    for directory in sorted(p for p in root.iterdir() if p.is_dir()):
        if (directory / "pom.xml").is_file() and (directory / "src" / "test" / "java").is_dir():
            found.append((directory, artifact_id(directory / "pom.xml") or directory.name))
    return found


def read_report(path):
    """(counts, [(failing case label, kind)], suite name) of one Surefire XML report.

    Raises ValueError when the file is not a readable report: not well-formed, a root other than <testsuite>, or a
    count attribute that is missing or not a non-negative integer.
    """
    try:
        root = ET.fromstring(path.read_bytes())
    except (ET.ParseError, OSError) as e:
        raise ValueError("not well-formed XML (%s)" % e)
    if root.tag != "testsuite":
        raise ValueError("root element is <%s>, not <testsuite>" % root.tag)
    counts = {}
    for key in COUNT_KEYS:
        value = root.get(key, "")
        if not value.isdigit() or not value.isascii():
            raise ValueError("attribute %s=%r is not a non-negative integer" % (key, value))
        counts[key] = int(value)
    suite = root.get("name") or path.name
    failing = []
    for case in root.iter("testcase"):
        kinds = [child.tag for child in case if child.tag in ("failure", "error")]
        if kinds:
            cls = case.get("classname") or suite
            name = case.get("name") or ""
            failing.append(("%s#%s" % (cls, name) if name else cls, kinds[0]))
    return counts, failing, suite


def read_log(log):
    """[Execution] of every Surefire execution in a Maven console log, in log order."""
    executions = []
    current = None
    with open(log, encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.rstrip("\r\n")
            m = PLUGIN_LINE.match(line)
            if m or SECTION_END.match(line):
                if current is not None:
                    current.close()
                current = None
                if m and "surefire" in m.group("goal") and m.group("goal").endswith(":test"):
                    current = Execution(m.group("artifact"), m.group("execution"))
                    executions.append(current)
                continue
            if current is None:
                continue
            if RESULTS_LINE.match(line):
                # The last Results block of the execution is Surefire's own summary.
                current.after_results, current.result, current.seen_results = True, None, True
                current.tail = []
                continue
            if current.after_results and current.result is None:
                m = AGGREGATE_LINE.match(line)
                if m:
                    current.result = {key: int(m.group(key)) for key in COUNT_KEYS}
                    current.after_results = False
                    continue
            if RAN_TESTS_LINE.match(line):
                current.ran_tests = True
            if LEVEL_PREFIX.match(line):
                if FORK_PHRASE.search(line):
                    current.fork_problems.append(line)
            elif current.seen_results:
                current.tail.append(line)
    if current is not None:
        current.close()
    return executions


def describe(counts):
    return ", ".join("%s %d" % (key, counts[key]) for key in COUNT_KEYS)


def check(root, log, build_outcome, out, informational_failures=False):
    gate = Gate(out)
    # test failures and errors: errors, or warnings when they are informational (decision 1439)
    failed_tests = gate.warning if informational_failures else gate.error
    build_failed = build_outcome not in (None, "", "success")
    if build_failed:
        gate.error("The Maven build step did not succeed (outcome: %s); see its log for the cause. Missing test "
                   "results below are reported as warnings." % build_outcome, first=True)
    missing = gate.warning if build_failed else gate.error

    executions = []
    if log is None or not Path(log).is_file():
        missing("Maven console log not found: %s" % log)
    else:
        executions = read_log(log)

    summaries = {}
    fork_lines = {}
    for ex in executions:
        where = "%s (surefire execution %s)" % (ex.artifact, ex.execution)
        for problem in ex.fork_problems:
            fork_lines[ex.artifact] = fork_lines.get(ex.artifact, 0) + 1
            gate.detail(FORK_SECTION, "    %s: %s" % (where, problem))
        if ex.result is None:
            if ex.ran_tests:
                gate.error("%s ran tests but the Maven log has no result line after its Results: block." % where)
            continue
        total = summaries.setdefault(ex.artifact, dict.fromkeys(COUNT_KEYS, 0))
        for key in COUNT_KEYS:
            total[key] += ex.result[key]
    for artifact, count in sorted(fork_lines.items()):
        gate.error("%s: Surefire reported a fork timeout or crash (%d diagnostic lines, listed in the log)."
                   % (artifact, count))

    modules = modules_with_tests(root)
    report_count = 0
    tests = 0
    for directory, artifact in modules:
        name = directory.name
        reports = sorted((directory / "target" / "surefire-reports").glob("TEST-*.xml"))
        report_count += len(reports)
        totals = dict.fromkeys(COUNT_KEYS, 0)
        unreadable = 0
        contradictory = 0
        failing_classes = 0
        for report in reports:
            shown = report.relative_to(root)
            try:
                counts, failing, suite = read_report(report)
            except ValueError as e:
                gate.detail(UNREADABLE_SECTION, "    %s: %s" % (shown, e))
                unreadable += 1
                continue
            for key in COUNT_KEYS:
                totals[key] += counts[key]
            kinds = [kind for _, kind in failing]
            if kinds.count("failure") > counts["failures"] or kinds.count("error") > counts["errors"]:
                # a report whose test cases fail while its header says fewer did: it cannot be trusted
                gate.detail(UNREADABLE_SECTION, "    %s: %d failing and %d erroring test cases, but the header has "
                            "failures=%d errors=%d" % (shown, kinds.count("failure"), kinds.count("error"),
                                                       counts["failures"], counts["errors"]))
                contradictory += 1
            if counts["failures"] or counts["errors"] or failing:
                failing_classes += 1
                gate.detail(FAILING_SECTION, "%s: %d failed, %d in error (%s)"
                            % (suite, counts["failures"], counts["errors"], shown))
                for label, kind in failing:
                    gate.detail(FAILING_SECTION, "    %s (%s)" % (label, kind))
        if unreadable:
            gate.error("%s: %d Surefire reports are unreadable (listed in the log)." % (name, unreadable))
        if contradictory:
            gate.error("%s: %d Surefire reports list more failing test cases than their header counts (listed in "
                       "the log)." % (name, contradictory))
        if failing_classes:
            failed_tests("%s: %d test classes record failures or errors in their XML reports (listed in the log)."
                       % (name, failing_classes))
        tests += totals["tests"]
        summary = summaries.pop(artifact, None)
        if not reports:
            missing("%s has tests but wrote no Surefire XML report." % name)
        if summary is None:
            missing("%s has tests but the Maven log has no Surefire result for %s." % (name, artifact))
            continue
        if summary["failures"] or summary["errors"]:
            failed_tests("%s: Surefire's result reports %d failed and %d in error." % (name, summary["failures"],
                                                                                    summary["errors"]))
        if reports and not unreadable and totals != summary:
            gate.error("%s: the XML reports (%s) do not match Surefire's result (%s); a report is missing, stale or "
                       "incomplete." % (name, describe(totals), describe(summary)))

    for artifact, summary in sorted(summaries.items()):
        if summary["failures"] or summary["errors"]:
            failed_tests("%s: Surefire's result reports %d failed and %d in error." % (artifact, summary["failures"],
                                                                                    summary["errors"]))

    if report_count == 0:
        missing("No Surefire XML report was found under %s; see the Maven step's log for the cause." % root)
    closing = "Checked %d Surefire reports in %d modules, %d tests." % (report_count, len(modules), tests)
    if informational_failures:
        closing += " Test failures and errors are informational (--informational-failures)."
    gate.flush(closing)
    return 1 if gate.failed else 0


def main(argv=None, out=None):
    parser = argparse.ArgumentParser(
        description="Fail when any module's Surefire results record a failure or error (decision 1429).")
    parser.add_argument("--root", default=".", help="the reactor root (default: current directory)")
    parser.add_argument("--log", required=True, help="the Maven console log of the build step")
    parser.add_argument("--build-outcome", default=None, help="the build step's outcome (GitHub steps.<id>.outcome)")
    parser.add_argument("--informational-failures", action="store_true",
                        help="report test failures and errors as warnings; every other check still fails the gate")
    args = parser.parse_args(argv)
    return check(Path(args.root), args.log, args.build_outcome, out or sys.stdout, args.informational_failures)


if __name__ == "__main__":
    sys.exit(main())
