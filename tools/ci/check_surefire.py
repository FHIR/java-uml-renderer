#!/usr/bin/env python3
"""CI test gate: fail when the Surefire results of any module record a failure or error (decision 1429).

    python3 tools/ci/check_surefire.py --log maven.log [--root .] [--build-outcome success]

CI runs Maven with -Dmaven.test.failure.ignore=true, so Maven itself succeeds after failed tests. This script restores
the gate from two independent sources:

- the XML reports, ``<module>/target/surefire-reports/TEST-*.xml`` of every module directly under ``--root`` that has
  a ``pom.xml`` and ``src/test/java``;
- Surefire's own aggregate line per module in the Maven console log (``Tests run: N, Failures: F, Errors: E,
  Skipped: S`` after ``Results:``), attributed to a module by the preceding ``--- surefire:...:test ... @ <artifactId>
  ---`` line.

It fails when no report exists, a report is unreadable, a report or an aggregate line records a failure or error, a
module with tests has no report or no aggregate line, or a module's report totals differ from its aggregate line (a
report Surefire could not write). It prints GitHub Actions annotations. When ``--build-outcome`` says the Maven step
did not succeed, it says so once and reports modules without results as warnings; the exit code is still 1.

Python 3 standard library only.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

COUNT_KEYS = ("tests", "failures", "errors", "skipped")

# "[INFO] --- surefire:3.5.2:test (default-test) @ org.hl7.fhir.uml.core ---" (older Maven: maven-surefire-plugin:...)
PLUGIN_LINE = re.compile(r"^\[INFO\] --- (?P<goal>\S+)(?: \([^)]*\))? @ (?P<artifact>\S+) ---\s*$")
# The aggregate line has no ", Time elapsed" part, unlike the per-class lines.
AGGREGATE_LINE = re.compile(r"^\[(?:INFO|WARNING|ERROR)\] Tests run: (?P<tests>\d+), Failures: (?P<failures>\d+), "
                            r"Errors: (?P<errors>\d+), Skipped: (?P<skipped>\d+)(?:, Flakes: \d+)?\s*$")
POM_NS = re.compile(r"^\{[^}]*\}")


class Gate:
    """Collects annotations; ``failed`` turns true on the first error."""

    def __init__(self, out):
        self.out = out
        self.failed = False

    @staticmethod
    def _escape(message):
        return message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")

    def error(self, message):
        self.failed = True
        print("::error::" + self._escape(message), file=self.out)

    def warning(self, message):
        print("::warning::" + self._escape(message), file=self.out)

    def info(self, message):
        print(message, file=self.out)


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
    """{artifactId: summed aggregate counts} from a Maven console log."""
    summaries = {}
    current, surefire = None, False
    with open(log, encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.rstrip("\n")
            m = PLUGIN_LINE.match(line)
            if m:
                current, surefire = m.group("artifact"), "surefire" in m.group("goal")
                continue
            m = AGGREGATE_LINE.match(line)
            if m and current and surefire:
                total = summaries.setdefault(current, dict.fromkeys(COUNT_KEYS, 0))
                for key in COUNT_KEYS:
                    total[key] += int(m.group(key))
    return summaries


def describe(counts):
    return ", ".join("%s %d" % (key, counts[key]) for key in COUNT_KEYS)


def check(root, log, build_outcome, out):
    gate = Gate(out)
    build_failed = build_outcome not in (None, "", "success")
    if build_failed:
        gate.error("The Maven build step did not succeed (outcome: %s); see its log for the cause. Missing test "
                   "results below are reported as warnings." % build_outcome)
    missing = gate.warning if build_failed else gate.error

    if log is None or not Path(log).is_file():
        gate.error("Maven console log not found: %s" % log)
        summaries = {}
    else:
        summaries = read_log(log)

    modules = modules_with_tests(root)
    report_count = 0
    tests = 0
    for directory, artifact in modules:
        reports = sorted((directory / "target" / "surefire-reports").glob("TEST-*.xml"))
        report_count += len(reports)
        totals = dict.fromkeys(COUNT_KEYS, 0)
        readable = True
        for report in reports:
            shown = report.relative_to(root)
            try:
                counts, failing, suite = read_report(report)
            except ValueError as e:
                gate.error("Unreadable Surefire report %s: %s" % (shown, e))
                readable = False
                continue
            for key in COUNT_KEYS:
                totals[key] += counts[key]
            if counts["failures"] or counts["errors"] or failing:
                gate.error("%s: %d failed, %d in error (%s)" % (suite, counts["failures"], counts["errors"], shown))
                for label, kind in failing:
                    gate.info("    %s (%s)" % (label, kind))
        tests += totals["tests"]
        name = directory.name
        summary = summaries.pop(artifact, None)
        if not reports:
            missing("%s has tests but wrote no Surefire XML report." % name)
        if summary is None:
            missing("%s has tests but the Maven log has no Surefire result summary for %s." % (name, artifact))
            continue
        if summary["failures"] or summary["errors"]:
            gate.error("%s: Surefire's summary reports %d failed and %d in error." % (name, summary["failures"],
                                                                                     summary["errors"]))
        if reports and readable and totals != summary:
            gate.error("%s: the XML reports (%s) do not match Surefire's summary (%s); a report is missing or "
                       "incomplete." % (name, describe(totals), describe(summary)))

    for artifact, summary in sorted(summaries.items()):
        if summary["failures"] or summary["errors"]:
            gate.error("%s: Surefire's summary reports %d failed and %d in error." % (artifact, summary["failures"],
                                                                                     summary["errors"]))

    if report_count == 0:
        (gate.warning if build_failed else gate.error)(
            "No Surefire XML report was found under %s; see the Maven step's log for the cause." % root)
    gate.info("Checked %d Surefire reports in %d modules, %d tests." % (report_count, len(modules), tests))
    return 1 if gate.failed else 0


def main(argv=None, out=None):
    parser = argparse.ArgumentParser(
        description="Fail when any module's Surefire results record a failure or error (decision 1429).")
    parser.add_argument("--root", default=".", help="the reactor root (default: current directory)")
    parser.add_argument("--log", required=True, help="the Maven console log of the build step")
    parser.add_argument("--build-outcome", default=None, help="the build step's outcome (GitHub steps.<id>.outcome)")
    args = parser.parse_args(argv)
    return check(Path(args.root), args.log, args.build_outcome, out or sys.stdout)


if __name__ == "__main__":
    sys.exit(main())
