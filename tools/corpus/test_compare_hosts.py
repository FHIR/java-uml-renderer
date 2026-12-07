#!/usr/bin/env python3
"""Tests of compare_hosts.py with fabricated scorecards and digest manifests (stdlib unittest, no corpus needed).

    python3 tools/corpus/test_compare_hosts.py
"""
import contextlib
import hashlib
import io
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import compare_hosts as c  # noqa: E402


def case(t0=True, t1=True, t2=True, t3=True, name="A.svg", **extra):
    """A single-image case record as a corpus scorecard stores it (`images` and `name` are its image inventory)."""
    return dict({"rendered": True, "family": "RULE", "diagramType": "SEQUENCE", "images": 1, "name": name, "t0": t0,
                 "t1": t0 and t1, "t2": t0 and t2, "t3": t0 and t3}, **extra)


def multi(*names):
    return case(name=None, images=len(names), perImage=[{"name": n, "t1": True, "t2": True, "t3": True}
                                                        for n in names])


def sha(n):
    """A fabricated SHA-256 digest."""
    return "%064x" % n


GATE_SUITES = ("corpus", "corpus-activity", "corpus-class", "corpus-data", "corpus-description", "corpus-errors",
               "corpus-object", "corpus-oldactivity", "corpus-state", "corpus-tree")


def gate_results():
    """One scored case and SVG for each required suite."""
    cases = {"r/%02d.puml" % n: case() for n in range(len(GATE_SUITES))}
    return cases, {key: {"A.svg": sha(n)} for n, key in enumerate(cases, 1)}


class Hosts(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.expected_cases = os.path.join(self.tmp.name, "expected-scorecard.json")
        cases, _ = gate_results()
        with open(self.expected_cases, "w", encoding="utf-8") as fh:
            json.dump({"cases": cases}, fh)

    def side(self, name, host_id, cases, digests=None, mode="jdk", suites=None, java=None):
        """A result directory like target/conformance: scorecards split over `suites` files, one digest manifest
        per suite."""
        if suites is None:
            suites = GATE_SUITES if mode == "builtin" else ("corpus",)
        d = os.path.join(self.tmp.name, name)
        os.makedirs(d)
        keys = sorted(cases)
        for n, suite in enumerate(suites):
            part = {k: cases[k] for k in keys[n::len(suites)]}
            host = {"id": host_id, "fontMetrics": mode, "os": name}
            if java is not None:
                host["javaVersion"] = java
            card = {"suite": suite, "oracle": {"host": host}, "cases": part}
            with open(os.path.join(d, "scorecard-%s.json" % suite), "w", encoding="utf-8") as fh:
                json.dump(card, fh)
            if digests is not None:
                doc = {"schema": 1, "suite": suite, "algorithm": "sha256", "fontMetrics": mode,
                       "hostId": host_id, "images": {k: digests.get(k, {}) for k in part}}
                with open(os.path.join(d, "digests-%s.json" % suite), "w", encoding="utf-8") as fh:
                    json.dump(doc, fh)
        return d

    def run_main(self, *argv):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err), \
                mock.patch.object(c, "EXPECTED_CASES", self.expected_cases):
            code = c.main(list(argv))
        return code, out.getvalue(), err.getvalue()

    def test_identical_results_pass(self):
        cases = {"r/a.puml": case(), "r/b.puml": case(t2=False, name="B.svg")}
        digests = {"r/a.puml": {"A.svg": sha(1)}, "r/b.puml": {"B.svg": sha(2)}}
        a = self.side("mac", "macosx-aarch64-000000000001", cases, digests, suites=GATE_SUITES[:2])
        b = self.side("linux", "linux-amd64-000000000002", cases, digests)
        code, out, err = self.run_main(a, b)
        self.assertEqual(0, code, out)
        self.assertIn("VERDICT: PASS - T0/T1 identical on 2 cases; T2 differs in 0 files", out)
        self.assertIn("2 images compared, 0 differ in bytes", out)

    def test_a_t1_difference_fails_and_is_listed_by_case_and_image(self):
        two = multi("x.svg", "y.svg")
        changed = json.loads(json.dumps(two))
        changed["perImage"][1]["t1"] = False
        changed["t1"] = False
        digests = {"r/a.puml": {"x.svg": sha(1), "y.svg": sha(2)}, "r/b.puml": {"A.svg": sha(3)}}
        a = self.side("mac", "m-a-000000000001", {"r/a.puml": two, "r/b.puml": case()}, digests)
        b = self.side("win", "w-a-000000000002", {"r/a.puml": changed, "r/b.puml": case(t0=False)}, digests)
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out)
        self.assertIn("r/a.puml: T1 A pass, B fail", out)
        self.assertIn("r/a.puml#y.svg: T1 A pass, B fail", out)
        self.assertIn("r/b.puml: T0 A pass, B fail", out)
        self.assertIn("VERDICT: FAIL - 3 images compared; 4 T0/T1 differences", out)

    def test_a_case_on_one_side_only_fails(self):
        a = self.side("mac", "m-a-000000000001", {"r/a.puml": case(), "r/b.puml": case()},
                      {"r/a.puml": {"A.svg": sha(1)}, "r/b.puml": {"A.svg": sha(2)}})
        b = self.side("linux", "l-a-000000000002", {"r/a.puml": case()}, {"r/a.puml": {"A.svg": sha(1)}})
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out)
        self.assertIn("cases scored on A only: 1", out)
        self.assertIn("r/b.puml", out)

    def test_t2_and_t3_differences_are_listed_with_their_origin_and_pass(self):
        a_cases = {"r/a.puml": case(), "r/b.puml": case(name="B.svg"), "r/c.puml": case(name="C.svg")}
        b_cases = {"r/a.puml": case(t2=False), "r/b.puml": case(t2=False, t3=False, name="B.svg"),
                   "r/c.puml": case(name="C.svg")}
        a = self.side("mac", "m-a-000000000001", a_cases,
                      {"r/a.puml": {"A.svg": sha(1)}, "r/b.puml": {"B.svg": sha(2)}, "r/c.puml": {"C.svg": sha(3)}})
        b = self.side("linux", "l-a-000000000002", b_cases,
                      {"r/a.puml": {"A.svg": sha(1)}, "r/b.puml": {"B.svg": sha(9)}, "r/c.puml": {"C.svg": sha(8)}})
        report = os.path.join(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", report)
        self.assertEqual(0, code, out)
        self.assertIn("r/a.puml: T2 A pass, B fail  [our SVGs identical on both hosts: the oracle output differs]", out)
        self.assertIn("r/b.puml: T2 A pass, B fail  [our SVGs differ: our text measurement differs]", out)
        self.assertIn("T3 differences by file: 1", out)
        self.assertIn("r/b.puml: T3 A pass, B fail", out)
        self.assertIn("3 images compared, 2 differ in bytes (expected with jdk font metrics on two font environments)",
                      out)
        self.assertIn("T2 differs in 2 files (1 where our SVGs differ, 1 where they are identical), T3 in 1 files",
                      out)
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual([["r/b.puml", "B.svg"], ["r/c.puml", "C.svg"]], doc["bytes"]["differ"])
        self.assertEqual([], doc["failures"])
        self.assertEqual(3, doc["imagesCompared"])

    def test_byte_differences_fail_on_the_same_host(self):
        cases = {"r/a.puml": case()}
        a = self.side("run1", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": sha(1)}})
        b = self.side("run2", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": sha(2)}})
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out)
        self.assertIn("same host id", out)
        self.assertIn("VERDICT: FAIL - 1 images compared; 1 images differ in bytes under the same host", out)
        self.assertNotIn("JDK versions differ", out)

    def test_same_host_jdk_byte_difference_mentions_a_jdk_version_change(self):
        cases = {"r/a.puml": case()}
        a = self.side("run1", "same-host", cases, {"r/a.puml": {"A.svg": sha(1)}}, java="21.0.6")
        b = self.side("run2", "same-host", cases, {"r/a.puml": {"A.svg": sha(2)}}, java="21.0.7")
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out)
        self.assertIn("VERDICT: FAIL", out)
        self.assertIn("JDK versions differ (A 21.0.6, B 21.0.7)", out)

    def test_byte_differences_fail_under_built_in_metrics_on_any_two_hosts(self):
        cases, digests = gate_results()
        cases["r/01.puml"] = case(t0=False)
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        # T0 fail: the renderer's actual images can differ from the oracle's inventory.
        b = self.side("win", "win-id", cases,
                      {**digests, "r/00.puml": {"A.svg": sha(99)}, "r/01.puml": {"extra.svg": sha(2)}},
                      mode="builtin")
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out)
        self.assertIn("mode builtin: our output must be byte-identical on every host", out)
        self.assertIn("3 images differ in bytes under font metrics builtin", out)
        self.assertIn("images on one side only: 2", out)

    def test_identical_built_in_digests_on_two_hosts_meet_the_cross_host_gate(self):
        cases, digests = gate_results()
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin")
        b = self.side("linux", "l-a-000000000002", cases, digests, mode="builtin")
        error_case = case(rendered=False, images=0, name=None, family="", diagramType="", level=3)
        errors = {"r/error-%02d.puml" % n: error_case for n in range(17)}
        errors["r/05.puml"] = error_case
        cases.update(errors)
        for side in (a, b):
            self.rewrite_json(side, "scorecard-corpus-errors.json", cases=errors)
            self.rewrite_json(side, "digests-corpus-errors.json", images={key: {} for key in errors})
        with open(self.expected_cases, "w", encoding="utf-8") as fh:
            json.dump({"cases": cases}, fh)
        report = os.path.join(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", report)
        self.assertEqual(0, code, out)
        self.assertIn("font metrics builtin: all 9 images compared are byte-identical across hosts "
                      "(WP-7.4 cross-host gate met)", out)
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
            self.assertEqual("builtin", doc["fontMetrics"])
            self.assertEqual(27, doc["casesBoth"])
            self.assertEqual(self.expected_metadata(self.expected_cases, 27, "default-baseline", applied=True),
                             doc["expectedCases"])
        self.assertIn("expected cases from default-baseline %s (27 keys, SHA-256 %s)" % (
            self.expected_cases, doc["expectedCases"]["sha256"]), out)
        merged = self.merged_scorecard(cases, "m-a-000000000001")
        code, out, err = self.run_main(merged, b, "--digests-a", a)
        self.assertEqual(0, code, out)
        self.assertIn("WP-7.4 cross-host gate met", out)

    def test_built_in_cross_host_t1_differences_with_identical_bytes_are_tolerated(self):
        cases, digests = gate_results()
        changed = dict(cases)
        changed["r/03.puml"] = case(t1=False)
        two = multi("x.svg", "y.svg")
        diff = json.loads(json.dumps(two))
        diff["perImage"][0]["t1"] = False
        diff["t1"] = False
        cases["r/04.puml"], changed["r/04.puml"] = two, diff
        digests["r/04.puml"] = {"x.svg": sha(40), "y.svg": sha(41)}
        with open(self.expected_cases, "w", encoding="utf-8") as fh:
            json.dump({"cases": cases}, fh)
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin")
        b = self.side("linux", "l-a-000000000002", changed, digests, mode="builtin")
        report = os.path.join(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", report)
        self.assertEqual(0, code, out)
        self.assertIn("T0/T1 differences (must be none): 0", out)
        self.assertIn("T1 differences tolerated because our SVGs are byte-identical on both hosts (not failed): 3",
                      out)
        self.assertIn("r/03.puml: T1 A pass, B fail", out)
        self.assertIn("r/04.puml#x.svg: T1 A pass, B fail", out)
        self.assertIn("VERDICT: PASS - T0 identical on 10 cases; 3 T1 differences in 2 cases tolerated because our "
                      "SVGs are byte-identical on both hosts, T1 identical otherwise;", out)
        self.assertTrue(out.rstrip().endswith("(WP-7.4 cross-host gate met)"), out)
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual("builtin-cross-host", doc["t0t1Rule"])
        self.assertEqual(3, len(doc["t0t1"]))
        self.assertEqual(doc["t0t1"], doc["t1ToleratedIdenticalBytes"])
        self.assertEqual([], doc["t0t1Failing"])
        self.assertEqual([], doc["failures"])

    def test_built_in_cross_host_t1_difference_with_differing_bytes_fails(self):
        cases, digests = gate_results()
        changed = dict(cases, **{"r/03.puml": case(t1=False)})
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin")
        b = self.side("linux", "l-a-000000000002", changed, dict(digests, **{"r/03.puml": {"A.svg": sha(99)}}),
                      mode="builtin")
        report = os.path.join(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", report)
        self.assertEqual(1, code, out)
        self.assertIn("T0/T1 differences (must be none): 1", out)
        self.assertIn("1 T0/T1 differences", out)
        self.assertIn("1 images differ in bytes under font metrics builtin", out)
        self.assertNotIn("WP-7.4 cross-host gate met", out)
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual([], doc["t1ToleratedIdenticalBytes"])
        self.assertEqual([["r/03.puml", None, "t1", True, False]], doc["t0t1Failing"])

    def test_built_in_cross_host_t0_difference_fails_even_with_identical_bytes(self):
        cases, digests = gate_results()
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin")
        b = self.side("linux", "l-a-000000000002", dict(cases, **{"r/03.puml": case(t0=False)}), digests,
                      mode="builtin")
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out)
        self.assertIn("r/03.puml: T0 A pass, B fail", out)
        # The accompanying T1 difference of a T0 difference is not tolerated.
        self.assertIn("T0/T1 differences (must be none): 2", out)
        self.assertIn("2 T0/T1 differences", out)
        self.assertNotIn("WP-7.4 cross-host gate met", out)

    def test_an_image_free_case_never_qualifies_for_the_t1_tolerance(self):
        # Validated evidence couples an image-free case's T1 to its T0; compare() itself must not rely on that.
        free = case(images=0, name=None)
        a_cases = {"r/a.puml": case(), "r/free.puml": free}
        b_cases = {"r/a.puml": case(), "r/free.puml": dict(free, t1=False)}
        digests = {"r/a.puml": {"A.svg": sha(1)}, "r/free.puml": {}}
        a = c.load_side(self.side("mac", "m-a-000000000001", a_cases, digests, mode="builtin", suites=("corpus",)))
        b = c.load_side(self.side("linux", "l-a-000000000002", b_cases, digests, mode="builtin", suites=("corpus",)))
        with contextlib.redirect_stdout(io.StringIO()) as out:
            code, report, verdict = c.compare(a, b)
        self.assertEqual(1, code, out.getvalue())
        self.assertEqual([["r/free.puml", None, "t1", True, False]], report["t0t1Failing"])
        self.assertEqual([], report["t1ToleratedIdenticalBytes"])
        self.assertIn("1 T0/T1 differences", verdict)

    def test_jdk_and_same_host_built_in_t1_differences_with_identical_bytes_fail(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        for mode, ids in (("jdk", ("m-a-000000000001", "l-a-000000000002")), ("builtin", ("same-host", "same-host"))):
            a = self.side("a-" + mode, ids[0], cases, digests, mode=mode, suites=("corpus",))
            b = self.side("b-" + mode, ids[1], {"r/a.puml": case(t1=False)}, digests, mode=mode, suites=("corpus",))
            report = os.path.join(self.tmp.name, "report-%s.json" % mode)
            code, out, err = self.run_main(a, b, "--json", report)
            self.assertEqual(1, code, out)
            self.assertIn("r/a.puml: T1 A pass, B fail", out)
            self.assertIn("VERDICT: FAIL - 1 images compared; 1 T0/T1 differences", out)
            self.assertNotIn("tolerated because", out)
            with open(report, encoding="utf-8") as fh:
                doc = json.load(fh)
            self.assertEqual("strict", doc["t0t1Rule"])
            self.assertEqual([], doc["t1ToleratedIdenticalBytes"])
            self.assertEqual(doc["t0t1"], doc["t0t1Failing"])

    def merged_scorecard(self, cases, host_id, mode="builtin", filename="merged.json"):
        path = os.path.join(self.tmp.name, filename)
        with open(path, "w", encoding="utf-8") as fh:
            json.dump({"suite": "corpus", "cases": cases,
                       "oracle": {"host": {"id": host_id, "fontMetrics": mode}}}, fh)
        return path

    def test_the_cross_host_gate_refuses_a_suite_omitted_from_both_bundles(self):
        cases, digests = gate_results()
        del cases["r/09.puml"]
        suites = GATE_SUITES[:-1]
        a = self.side("mac", "mac-id", cases, digests, mode="builtin", suites=suites)
        b = self.side("linux", "linux-id", cases, digests, mode="builtin", suites=suites)
        self.assertRefused(*self.run_main(a, b), "evidence problems on A", "evidence problems on B",
                           "WP-7.4 cross-host gate: missing suites: corpus-tree")

    def test_the_cross_host_gate_refuses_a_suite_omitted_from_only_merged_evidence(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        os.remove(os.path.join(a, "digests-corpus-tree.json"))
        del cases["r/09.puml"]
        merged = self.merged_scorecard(cases, "mac-id")
        result = self.run_main(merged, b, "--digests-a", a)
        self.assertRefused(*result, "evidence problems on A", "2 problems on A, 0 on B",
                           "WP-7.4 cross-host gate: missing suites: corpus-tree")

    def test_same_host_builtin_partial_run_passes_as_a_determinism_check(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("first", "same-host", cases, digests, mode="builtin", suites=("corpus",))
        b = self.side("second", "same-host", cases, digests, mode="builtin", suites=("corpus",))
        code, out, err = self.run_main(a, b)
        self.assertEqual(0, code, out + err)
        self.assertIn("same host id", out)
        self.assertIn("VERDICT: PASS", out)
        self.assertNotIn("cross-host gate met", out)

    def test_the_cross_host_gate_refuses_an_empty_suite_in_both_input_kinds(self):
        cases, digests = gate_results()
        del cases["r/09.puml"]
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        self.assertRefused(*self.run_main(a, b), "corpus-tree has no cases")
        merged_a = self.merged_scorecard(cases, "mac-id")
        merged_b = self.merged_scorecard(cases, "linux-id", filename="merged-b.json")
        self.assertRefused(*self.run_main(merged_a, merged_b, "--digests-a", a, "--digests-b", b),
                           "corpus-tree has no cases")

    def test_the_cross_host_gate_accepts_matching_t0_failures_with_no_images_in_a_suite(self):
        cases, digests = gate_results()
        cases["r/09.puml"] = case(t0=False, t1=False, t2=False, t3=False, rendered=False, images=0, name=None)
        digests["r/09.puml"] = {}
        Path(self.expected_cases).write_text(json.dumps({"cases": cases}), encoding="utf-8")
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        merged = self.merged_scorecard(cases, "mac-id")
        code, out, err = self.run_main(merged, b, "--digests-a", a)
        self.assertEqual(0, code, out + err)
        self.assertIn("WP-7.4 cross-host gate met", out)
        self.rewrite_json(b, "scorecard-corpus-tree.json", cases={"r/09.puml": case()})
        self.rewrite_json(b, "digests-corpus-tree.json", images={"r/09.puml": {"A.svg": sha(1)}})
        code, out, err = self.run_main(merged, b, "--digests-a", a)
        self.assertEqual(1, code, out + err)
        self.assertIn("r/09.puml: T0 A fail, B pass", out)

    def test_the_cross_host_gate_refuses_incomplete_or_invalid_case_records(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        key = "r/09.puml"
        complete = case(t0=False, t1=False, rendered=False, images=0, name=None)
        for side in (a, b):
            self.rewrite_json(side, "digests-corpus-tree.json", images={key: {}})
        for record, field in (({}, "t0"), (None, "object"), (dict(complete, t0=0), "t0"),
                              (dict(complete, t1="false"), "t1"),
                              ({k: v for k, v in complete.items() if k != "t1"}, "t1"),
                              (dict(complete, t2=1), "t2"),
                              ({k: v for k, v in complete.items() if k != "t2"}, "t2"),
                              (dict(complete, t3="false"), "t3"),
                              ({k: v for k, v in complete.items() if k != "t3"}, "t3"),
                              ({k: v for k, v in complete.items() if k != "images"}, "images")):
            with self.subTest(record=record):
                for side in (a, b):
                    self.rewrite_json(side, "scorecard-corpus-tree.json", cases={key: record})
                merged = self.merged_scorecard({**cases, key: record}, "mac-id")
                for result in (self.run_main(a, b), self.run_main(merged, b, "--digests-a", a)):
                    self.assertRefused(*result, "corpus-tree: %s" % key, field, "1 problems on A, 1 on B")

    def test_directory_scorecard_suite_must_match_the_filename_and_manifest(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        for declared in ("corpus-state", None):
            with self.subTest(declared=declared):
                self.rewrite_json(a, "scorecard-corpus-tree.json", suite=declared)
                self.assertRefused(*self.run_main(a, b), "scorecard-corpus-tree.json records suite %r" % declared)

    def expected_metadata(self, path, count, source, *, applied=False, read=True):
        digest = hashlib.sha256(Path(path).read_bytes()).hexdigest() if read and os.path.isfile(path) else None
        return {"path": os.path.abspath(path), "sha256": digest, "count": count, "source": source, "applied": applied}

    def test_a_reduced_override_is_disclosed_on_pass_and_fail(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        Path(self.expected_cases).write_text(json.dumps({"cases": {**cases, "omitted.puml": case()}}), encoding="utf-8")
        self.assertRefused(*self.run_main(a, b), "missing 1 expected cases")
        override = Path(self.tmp.name, "override.json")
        override.write_text(json.dumps({"cases": {"r/00.puml": case()}}), encoding="utf-8")
        report = Path(self.tmp.name, "report.json")
        for status in (0, 1):
            with self.subTest(status=status):
                if status == 1:
                    self.rewrite_json(b, "digests-corpus-tree.json", images={"r/09.puml": {"A.svg": sha(99)}})
                code, out, err = self.run_main(a, b, "--expected-cases", str(override), "--json", str(report))
                self.assertEqual(status, code, out + err)
                doc = c.read_json(report)
                self.assertEqual("FAIL" if status else "PASS", doc["verdict"])
                self.assertIn("expected cases from override %s (1 key," % override, out.splitlines()[-1])
                self.assertEqual(self.expected_metadata(override, 1, "override", applied=True), doc["expectedCases"])

    def test_an_unused_override_is_recorded_without_naming_it_in_the_verdict(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        report = Path(self.tmp.name, "report.json")
        pairs = (
            (self.side("mac", "mac-id", cases, digests), self.side("linux", "linux-id", cases, digests)),
            (self.side("builtin", "mac-id", cases, digests, mode="builtin", suites=("corpus",)),) * 2,
        )
        for a, b in pairs:
            with self.subTest(side=a):
                code, out, err = self.run_main(a, b, "--expected-cases", self.expected_cases, "--json", str(report))
                self.assertEqual(0, code, out + err)
                self.assertNotIn("override", out.splitlines()[-1])
                notice = "Expected-cases override %s is not applied" % self.expected_cases
                self.assertEqual(1, sum(line.startswith(notice) for line in out.splitlines()), out)
                self.assertEqual(self.expected_metadata(self.expected_cases, None, "override", read=False),
                                 c.read_json(report)["expectedCases"])

    def test_missing_unreadable_and_empty_overrides_are_refused(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        empty = Path(self.tmp.name, "empty.json")
        empty.touch()
        no_cases = Path(self.tmp.name, "no-cases.json")
        no_cases.write_text('{"cases": {}}', encoding="utf-8")
        report = Path(self.tmp.name, "report.json")
        for override, count in ((Path(self.tmp.name, "missing.json"), None), (Path(a), None),
                                (empty, None), (no_cases, 0)):
            with self.subTest(override=override):
                self.assertRefused(*self.run_main(a, b, "--expected-cases", str(override), "--json", str(report)),
                                   "could not load expected cases", str(override))
                self.assertEqual(self.expected_metadata(override, count, "override"),
                                 c.read_json(report)["expectedCases"])

    def test_the_cross_host_gate_refuses_cases_omitted_from_both_bundles(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        expected = os.path.join(self.tmp.name, "override.json")
        missing = {"r/omitted-%02d.puml" % n: case() for n in range(7)}
        with open(expected, "w", encoding="utf-8") as fh:
            json.dump({"cases": {**cases, **missing}}, fh)
        original = self.expected_cases
        self.expected_cases = expected
        self.assertRefused(*self.run_main(a, b), "missing 7 expected cases")
        self.expected_cases = original
        report = os.path.join(self.tmp.name, "report.json")
        self.assertRefused(*self.run_main(a, b, "--expected-cases", expected, "--json", report),
                           "missing 7 expected cases", "r/omitted-00.puml", "r/omitted-04.puml")
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual(0, doc["imagesCompared"])
        self.assertEqual(self.expected_metadata(expected, 17, "override", applied=True), doc["expectedCases"])
        for side in ("a", "b"):
            self.assertIn("missing 7 expected cases", doc["refused"][side][0])
            self.assertNotIn("r/omitted-05.puml", doc["refused"][side][0])

    def test_the_cross_host_gate_refuses_changed_image_inventories_on_both_sides(self):
        key = "r/00.puml"
        cases, digests = gate_results()
        expected = self.merged_scorecard({**cases, key: multi("A.svg", "B.svg")}, "reference",
                                         filename="expected.json")
        for label, record, images, problems in (
                ("omitted", case(), {"A.svg": sha(1)}, ["B.svg: expected image missing"]),
                ("renamed", multi("A.svg", "C.svg"), {"A.svg": sha(1), "C.svg": sha(2)},
                 ["B.svg: expected image missing", "C.svg: image absent from expected inventory"]),
                ("added", multi("A.svg", "B.svg", "C.svg"), {"A.svg": sha(1), "B.svg": sha(2), "C.svg": sha(3)},
                 ["C.svg: image absent from expected inventory"])):
            with self.subTest(label=label):
                records = {**cases, key: record}
                hashes = {**digests, key: images}
                a = self.side(label + "-mac", "mac-id", records, hashes, mode="builtin")
                b = self.side(label + "-linux", "linux-id", records, hashes, mode="builtin")
                merged = self.merged_scorecard(records, "mac-id")
                for inputs in ((a, b), (merged, b, "--digests-a", a)):
                    self.assertRefused(*self.run_main(*inputs, "--expected-cases", expected),
                                       *["corpus: %s#%s" % (key, problem) for problem in problems])
                    with mock.patch.object(self, "expected_cases", expected):
                        self.assertRefused(*self.run_main(*inputs),
                                           *["corpus: %s#%s" % (key, problem) for problem in problems])

    def test_gate_refuses_invalid_expected_inventory(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        expected = self.merged_scorecard({**cases, "r/00.puml": case(images=2)}, "reference",
                                         filename="expected.json")
        self.assertRefused(*self.run_main(a, b, "--expected-cases", expected),
                           "could not load expected cases", "r/00.puml", "perImage must contain 2")

    def test_the_cross_host_gate_accepts_an_image_inventory_after_a_baseline_t0_failure(self):
        cases, digests = gate_results()
        reference = {**cases, "r/00.puml": case(t0=False, images=0, name=None)}
        expected = self.merged_scorecard(reference, "reference", filename="expected.json")
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        code, out, err = self.run_main(a, b, "--expected-cases", expected)
        self.assertEqual(0, code, out + err)
        self.assertIn("WP-7.4 cross-host gate met", out)

    def test_matching_t0_failures_cannot_hide_a_missing_expected_digest(self):
        key = "r/00.puml"
        cases, digests = gate_results()
        cases[key] = case(t0=False, rendered=False)
        digests[key] = {}
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        merged = self.merged_scorecard(cases, "mac-id")
        report = Path(self.tmp.name, "report.json")
        for inputs in ((a, b), (merged, b, "--digests-a", a)):
            with self.subTest(inputs=inputs):
                code, out, err = self.run_main(*inputs, "--json", str(report))
                self.assertEqual(1, code, out + err)
                self.assertIn("r/00.puml: T0 expected pass, A fail, B fail", out)
                self.assertIn("VERDICT: FAIL", out)
                self.assertNotIn("VERDICT: PASS", out)
                doc = c.read_json(report)
                self.assertEqual(9, doc["imagesCompared"])
                self.assertEqual([[key, False, False]], doc["expectedT0Failures"])

    def test_a_renderer_failure_is_reported_even_without_shared_images(self):
        key = "r/00.puml"
        cases = dict.fromkeys(gate_results()[0], case(rendered=False, images=0, name=None))
        cases[key] = case()
        Path(self.expected_cases).write_text(json.dumps({"cases": cases}), encoding="utf-8")
        a = self.side("mac", "mac-id", cases, {key: {"A.svg": sha(1)}}, mode="builtin")
        b = self.side("linux", "linux-id", {**cases, key: case(t0=False, rendered=False)}, {}, mode="builtin")
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out + err)
        self.assertIn("r/00.puml: T0 expected pass, A pass, B fail", out)
        self.assertIn("r/00.puml#A.svg", out)
        self.assertIn("VERDICT: FAIL - 0 images compared", out)

    def test_matching_t0_failures_with_complete_expected_digests_fail_the_gate(self):
        cases, digests = gate_results()
        # An expected image-free error case has complete coverage with an empty digest entry.
        cases["r/05.puml"] = case(rendered=False, images=0, name=None)
        digests["r/05.puml"] = {}
        Path(self.expected_cases).write_text(json.dumps({"cases": cases}), encoding="utf-8")
        cases["r/05.puml"] = case(t0=False, rendered=False, images=0, name=None)
        # On a T0 failure the scorecard may describe different oracle images from the renderer's output.
        cases["r/00.puml"] = case(t0=False, name="other-oracle.svg")
        digests["r/00.puml"]["extra.svg"] = sha(99)
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        report = Path(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", str(report))
        self.assertEqual(1, code, out + err)
        self.assertIn("r/00.puml: T0 expected pass, A fail, B fail", out)
        self.assertIn("VERDICT: FAIL", out)
        self.assertEqual([["r/00.puml", False, False], ["r/05.puml", False, False]],
                         c.read_json(report)["expectedT0Failures"])

    def test_the_cross_host_gate_refuses_matching_counts_with_cases_in_different_suites(self):
        cases, digests = gate_results()
        swapped = (*GATE_SUITES[:-2], "corpus-tree", "corpus-state")
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin", suites=swapped)
        merged = self.merged_scorecard(cases, "mac-id")
        for result in (self.run_main(a, b), self.run_main(merged, b, "--digests-a", a)):
            self.assertRefused(*result, "corpus-state case keys differ", "corpus-tree case keys differ")

    def test_differing_image_counts_per_suite_fail_and_list_the_exact_images(self):
        cases, digests = gate_results()
        cases["r/08.puml"] = cases["r/09.puml"] = case(t0=False)
        digests["r/08.puml"]["extra.svg"] = sha(99)
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        digests["r/09.puml"]["extra.svg"] = digests["r/08.puml"].pop("extra.svg")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        merged = self.merged_scorecard(cases, "mac-id")
        for code, out, err in (self.run_main(a, b), self.run_main(merged, b, "--digests-a", a)):
            self.assertEqual(1, code, out + err)
            self.assertIn("VERDICT: FAIL", out)
            self.assertIn("r/08.puml#extra.svg", out)
            self.assertIn("r/09.puml#extra.svg", out)

    def test_duplicate_cases_across_suites_are_refused(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "same-host", cases, digests, suites=GATE_SUITES[:2])
        b = self.side("second-run", "same-host", cases, digests)
        # The later suite would overwrite both the failing T1 and the distinct digest.
        self.rewrite_json(a, "digests-corpus-activity.json", images={"r/a.puml": {"A.svg": sha(2)}})
        self.rewrite_json(a, "scorecard-corpus-activity.json", cases={"r/a.puml": case(t1=False)})
        self.assertRefused(*self.run_main(a, b), "r/a.puml", "scorecard-corpus.json",
                           "scorecard-corpus-activity.json")

    def test_a_later_scorecard_with_another_mode_is_refused(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "mac-id", cases, digests, suites=GATE_SUITES[:2])
        b = self.side("linux", "linux-id", cases, digests, suites=GATE_SUITES[:2])
        self.rewrite_json(b, "scorecard-corpus.json",
                          oracle={"host": {"id": "linux-id", "fontMetrics": "builtin"}})
        self.assertRefused(*self.run_main(a, b), "font metrics modes differ (A jdk, B builtin,jdk)")

    def test_null_and_absent_font_metrics_default_to_jdk_even_with_host_ids(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "mac-id", cases, digests, mode=None)
        b = self.side("linux", "linux-id", cases, digests)
        self.rewrite_json(b, "scorecard-corpus.json", oracle={"host": {"id": "linux-id"}})
        manifest = os.path.join(b, "digests-corpus.json")
        with open(manifest, encoding="utf-8") as fh:
            doc = json.load(fh)
        del doc["fontMetrics"]
        with open(manifest, "w", encoding="utf-8") as fh:
            json.dump(doc, fh)
        code, out, err = self.run_main(a, b)
        self.assertEqual(0, code, out + err)
        self.assertIn("mode jdk", out)

    def test_matching_invalid_digests_are_refused(self):
        cases = {"r/a.puml": case()}
        for n, digest in enumerate(("pending", "a" * 63, "a" * 65, "g" * 64, "a" * 64 + "\n", 1)):
            with self.subTest(digest=digest):
                digests = {"r/a.puml": {"A.svg": digest}}
                a = self.side("mac%d" % n, "mac-id", cases, digests)
                b = self.side("linux%d" % n, "linux-id", cases, digests)
                self.assertRefused(*self.run_main(a, b), "r/a.puml#A.svg: no SHA-256 digest")

    def test_digest_hexadecimal_case_does_not_change_the_comparison(self):
        cases = {"r/a.puml": case()}
        a = self.side("run1", "same-host", cases, {"r/a.puml": {"A.svg": sha(10)}})
        b = self.side("run2", "same-host", cases, {"r/a.puml": {"A.svg": sha(10).upper()}})
        code, out, err = self.run_main(a, b)
        self.assertEqual(0, code, out)
        self.assertIn("1 images compared, 1 identical", out)

    def test_malformed_t0_failure_digest_entries_are_refused_in_both_input_kinds(self):
        cases = {"r/a.puml": case(), "r/b.puml": case(t0=False)}
        digests = {"r/a.puml": {"A.svg": sha(1)}, "r/b.puml": "pending"}
        a = self.side("mac", "mac-id", cases, digests)
        b = self.side("linux", "linux-id", cases, {"r/a.puml": {"A.svg": sha(1)}})
        merged = self.merged_scorecard(cases, "mac-id", mode="jdk")
        for result in (self.run_main(a, b), self.run_main(merged, b, "--digests-a", a)):
            self.assertRefused(*result, "r/b.puml: the digest entry is not an object")

    def test_digest_keys_must_be_plain_svg_basenames(self):
        key = "r/00.puml"
        image_free = case(rendered=False, images=0, name=None)
        cases = dict.fromkeys(gate_results()[0], image_free)
        expected = self.merged_scorecard({k: record for k, record in cases.items() if k != key}, "reference",
                                         filename="expected.json")
        for t0 in (False, True):
            records = {**cases, key: case() if t0 else dict(image_free, t0=False, t1=False, t2=False, t3=False)}
            a = self.side("mac-%s" % t0, "mac-id", records, {}, mode="builtin")
            b = self.side("linux-%s" % t0, "linux-id", records, {}, mode="builtin")
            merged = self.merged_scorecard(records, "mac-id")
            for name in ("", ".svg", "img.png", "folder/A.svg", r"folder\A.svg",
                         " A.svg", "A.svg ", "A\0.svg"):
                for side in (a, b):
                    self.rewrite_manifest(side, images={key: {name: sha(1)}})
                for inputs in ((a, b), (merged, b, "--digests-a", a)):
                    with self.subTest(t0=t0, name=name, inputs=inputs):
                        self.assertRefused(*self.run_main(*inputs, "--expected-cases", expected),
                                           "corpus: %s: invalid digest image name %r" % (key, name))

    def test_dots_and_colons_inside_a_digest_image_name_are_valid(self):
        # final review: the library names an image from `@startuml report..draft` or `@startuml a:b` literally, so
        # these names are valid renderer output and must not make a bundle REFUSED
        record = {"t0": True, "images": 3, "name": None}
        digests = {"report..draft.svg": sha(1), "a:b.svg": sha(2), "..svg": sha(3)}
        problems = [p for p in c.coverage_problems("x", record, digests) if "invalid digest image name" in p]
        self.assertEqual([], problems)
        for name in ("a/b.svg", "a\\b.svg", "", ".svg"):
            self.assertTrue([p for p in c.coverage_problems("x", record, {name: sha(1)})
                             if "invalid digest image name" in p], name)

    def assertRefused(self, code, out, err, *phrases):
        self.assertEqual(2, code, out + err)
        self.assertEqual("", err)
        self.assertIn("VERDICT: REFUSED", out)
        self.assertNotIn("VERDICT: PASS", out)
        self.assertNotIn("cross-host gate met", out)
        for phrase in phrases:
            self.assertIn(phrase, out)

    def test_evidence_is_refused_without_digests_in_both_modes(self):
        for mode in ("builtin", "jdk"):
            with self.subTest(mode=mode):
                cases, digests = gate_results()
                a = self.side("mac-" + mode, "m-a-000000000001", cases, None, mode=mode)
                b = self.side("lin-" + mode, "l-a-000000000002", cases, digests, mode=mode)
                self.assertRefused(*self.run_main(a, b), "no digests-corpus*.json", "1 problems on A, 0 on B")

    def test_empty_digest_manifests_are_refused_in_both_modes(self):
        # decision 1410: two scorecards with a rendered image and empty manifests used to meet the gate
        cases = {"r/a.puml": case()}
        for mode in ("builtin", "jdk"):
            with self.subTest(mode=mode):
                a = self.side("mac-" + mode, "m-a-000000000001", cases, {}, mode=mode)
                b = self.side("lin-" + mode, "l-a-000000000002", cases, {}, mode=mode)
                self.assertRefused(*self.run_main(a, b), "r/a.puml#A.svg: rendered image without a digest")
                self.rewrite_manifest(a, images={})
                self.assertRefused(*self.run_main(a, b), "r/a.puml: scored, no digest entry")

    def test_partial_manifests_are_refused(self):
        cases, full = gate_results()
        cases["r/00.puml"] = multi("x.svg", "y.svg")
        Path(self.expected_cases).write_text(json.dumps({"cases": cases}), encoding="utf-8")
        full["r/00.puml"] = {"x.svg": sha(1), "y.svg": sha(2)}
        a = self.side("mac", "mac-id", cases, full, mode="builtin")
        partial = {**full, "r/00.puml": {"x.svg": sha(1)}, "r/02.puml": {"A.svg": ""}}
        b = self.side("lin", "linux-id", cases, partial, mode="builtin")
        self.assertRefused(*self.run_main(a, b), "corpus: r/00.puml: 1 digests for 2 images",
                           "r/00.puml#y.svg: rendered image without a digest",
                           "r/02.puml#A.svg: no SHA-256 digest", "0 problems on A, 3 on B")
        # a suite whose manifest is missing
        os.remove(os.path.join(a, "digests-corpus-activity.json"))
        b2 = self.side("lin2", "linux-id", cases, full, mode="builtin")
        self.assertRefused(*self.run_main(a, b2), "scorecard-corpus-activity.json has no digests-corpus-activity.json")

    def test_matching_single_digests_cannot_cover_a_case_declaring_two_images(self):
        cases = {"r/a.puml": case(images=2), "r/b.puml": case()}
        digests = {key: {"A.svg": sha(1)} for key in cases}
        a = self.side("mac", "mac-id", cases, digests)
        b = self.side("linux", "linux-id", cases, digests)
        merged = self.merged_scorecard(cases, "mac-id", mode="jdk")
        for result in (self.run_main(a, b), self.run_main(merged, b, "--digests-a", a)):
            self.assertRefused(*result, "corpus: r/a.puml: perImage must contain 2 image records",
                               "1 problems on A, 1 on B")

    def test_multi_image_records_must_cover_each_named_image_with_explicit_tiers(self):
        key = "r/a.puml"
        complete = multi("A.svg", "B.svg")
        first, second = complete["perImage"]
        digests = {key: {"A.svg": sha(1), "B.svg": sha(2)}}
        a = self.side("mac", "mac-id", {key: complete}, digests)
        b = self.side("linux", "linux-id", {key: complete}, digests)
        records = [
            ({k: v for k, v in complete.items() if k != "perImage"}, "perImage must contain 2"),
            (dict(complete, perImage=[first]), "perImage must contain 2"),
            (dict(complete, perImage=[first, first]), "duplicate image name"),
            (dict(complete, perImage=[first, dict(second, name=2)]), "non-empty string names"),
            (dict(complete, perImage=[first, dict(second, name="")]), "non-empty string names"),
            (dict(complete, perImage=[first, dict(second, name="C.svg")]), "C.svg: rendered image without a digest"),
        ]
        for tier in ("t1", "t2", "t3"):
            message = "perImage 'B.svg': %s must be an explicit boolean" % tier
            records.append((dict(complete, perImage=[first, dict(second, **{tier: 0})]), message))
            records.append((dict(complete, perImage=[first, {k: v for k, v in second.items() if k != tier}]), message))
        for record, message in records:
            with self.subTest(record=record):
                self.rewrite_json(b, "scorecard-corpus.json", cases={key: record})
                merged = self.merged_scorecard({key: record}, "linux-id", mode="jdk")
                for result in (self.run_main(a, b), self.run_main(a, merged, "--digests-b", b)):
                    self.assertRefused(*result, "corpus: " + key, message)

    def test_aggregate_tiers_must_agree_with_the_image_tiers(self):
        key = "r/a.puml"
        digests = {key: {"A.svg": sha(1), "B.svg": sha(2)}}
        a = self.side("mac", "mac-id", {key: multi("A.svg", "B.svg")}, digests)
        b = self.side("linux", "linux-id", {key: multi("A.svg", "B.svg")}, digests)
        for tier in ("t1", "t2", "t3"):
            for aggregate in (False, True):
                with self.subTest(tier=tier, aggregate=aggregate):
                    record = multi("A.svg", "B.svg")
                    record[tier] = aggregate
                    record["perImage"][1][tier] = not aggregate
                    for side in (a, b):
                        self.rewrite_json(side, "scorecard-corpus.json", cases={key: record})
                    merged = self.merged_scorecard({key: record}, "mac-id", mode="jdk")
                    for result in (self.run_main(a, b), self.run_main(merged, b, "--digests-a", a)):
                        self.assertRefused(*result, "corpus: %s: %s must agree with perImage" % (key, tier))

    def test_image_free_tiers_match_t0_and_t0_failures_have_no_passing_tiers(self):
        key = "r/a.puml"
        cases = {key: case(), "r/b.puml": case()}
        digests = {k: {"A.svg": sha(1)} for k in cases}
        a = self.side("mac", "mac-id", cases, digests)
        b = self.side("linux", "linux-id", cases, digests)
        for record, phrase in (
                (dict(case(t0=False), t1=True), "t1 must be false when T0 fails"),
                (case(images=0, name=None, t3=False), "t3 must agree with T0 for a case with no images"),
                (dict(multi("A.svg", "B.svg"), t0=False, t1=False, t2=False, t3=False),
                 "perImage 'A.svg': t1 must be false when T0 fails")):
            with self.subTest(record=record):
                self.rewrite_json(a, "scorecard-corpus.json", cases={**cases, key: record})
                self.assertRefused(*self.run_main(a, b), "corpus: " + key, phrase)

    def test_image_t3_differences_are_reported_when_both_cases_fail_t3(self):
        key = "r/a.puml"
        a_record = multi("A.svg", "B.svg")
        b_record = multi("A.svg", "B.svg")
        for record, index in ((a_record, 0), (b_record, 1)):
            record["t3"] = False
            record["perImage"][index].update(t3=False, t3Status="raster-error", t3Errors={"ours": "timeout"})
        digests = {key: {"A.svg": sha(1), "B.svg": sha(2)}}
        a = self.side("mac", "mac-id", {key: a_record}, digests)
        b = self.side("linux", "linux-id", {key: b_record}, digests)
        report = Path(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", str(report))
        self.assertEqual(0, code, out + err)
        self.assertIn("T3 differences by file: 0", out)
        self.assertIn("T3 differences by image: 2", out)
        self.assertEqual([[key, "A.svg", "t3", False, True], [key, "B.svg", "t3", True, False]],
                         c.read_json(report)["t3Images"])

    def test_a_single_image_case_cannot_omit_its_name(self):
        cases = {"r/a.puml": case(), "r/b.puml": case(name=None)}
        digests = {key: {"A.svg": sha(1)} for key in cases}
        a = self.side("mac", "mac-id", cases, digests)
        b = self.side("linux", "linux-id", cases, digests)
        self.assertRefused(*self.run_main(a, b), "corpus: r/b.puml: a case must have a name")

    def test_a_case_without_images_cannot_record_a_name(self):
        cases = {"r/a.puml": case(images=0), "r/b.puml": case()}
        digests = {"r/a.puml": {}, "r/b.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "mac-id", cases, digests)
        self.assertRefused(*self.run_main(a, a), "corpus: r/a.puml: a case must have a name")

    def test_a_case_name_must_match_its_explicit_image_inventory(self):
        for names in (("A.svg",), ("A.svg", "B.svg")):
            with self.subTest(names=names):
                cases = {"r/a.puml": dict(multi(*names), name="B.svg")}
                digests = {"r/a.puml": {name: sha(1) for name in names}}
                a = self.side("mac%d" % len(names), "mac-id", cases, digests)
                self.assertRefused(*self.run_main(a, a), "corpus: r/a.puml: name must match the sole perImage name")

    def test_case_level_single_image_tiers_are_compared_to_explicit_per_image_tiers(self):
        key = "r/a.puml"
        digests = {key: {"A.svg": sha(1)}}
        a = self.side("mac", "mac-id", {key: case()}, digests)
        record = multi("A.svg")
        record["t1"] = False
        record["perImage"][0]["t1"] = False
        b = self.side("linux", "linux-id", {key: record}, digests)
        code, out, err = self.run_main(a, b)
        self.assertEqual(1, code, out + err)
        self.assertIn("r/a.puml#A.svg: T1 A pass, B fail", out)

    def test_extra_keys_are_refused(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": sha(1)}}, mode="builtin")
        extra_image = self.side("lin", "l-a-000000000002", cases, {"r/a.puml": {"A.svg": sha(1), "Z.svg": sha(9)}},
                                mode="builtin")
        self.assertRefused(*self.run_main(a, extra_image), "r/a.puml#Z.svg: digest of an image the scorecard does not "
                                                           "name")
        extra_case = self.side("lin2", "l-a-000000000002", cases, {"r/a.puml": {"A.svg": sha(1)}}, mode="builtin")
        path = os.path.join(extra_case, "digests-corpus.json")
        with open(path, encoding="utf-8") as fh:
            doc = json.load(fh)
        doc["images"]["r/other.puml"] = {"O.svg": sha(5)}
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(doc, fh)
        self.assertRefused(*self.run_main(a, extra_case), "r/other.puml: digest entry, not scored")
        with open(os.path.join(extra_case, "digests-corpus-9.json"), "w", encoding="utf-8") as fh:
            json.dump(dict(doc, suite="corpus-9", images={}), fh)
        self.assertRefused(*self.run_main(a, extra_case), "digests-corpus-9.json has no scorecard-corpus-9.json")

    def rewrite_manifest(self, directory, **changes):
        self.rewrite_json(directory, "digests-corpus.json", **changes)

    def rewrite_json(self, directory, filename, **changes):
        path = os.path.join(directory, filename)
        with open(path, encoding="utf-8") as fh:
            doc = json.load(fh)
        doc.update(changes)
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(doc, fh)

    def test_manifests_of_another_suite_host_or_mode_are_refused(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin")
        for n, (change, phrase) in enumerate([
                ({"suite": "corpus-class"}, "digests-corpus.json records suite 'corpus-class'"),
                ({"hostId": "l-a-00000000000f"}, "digests-corpus.json records host l-a-00000000000f, the scorecards "
                                                 "l-a-000000000002"),
                ({"algorithm": "md5"}, "unknown digest algorithm 'md5'")]):
            with self.subTest(change=change):
                b = self.side("lin%d" % n, "l-a-000000000002", cases, digests, mode="builtin")
                self.rewrite_manifest(b, **change)
                self.assertRefused(*self.run_main(a, b), phrase)
        # a manifest of another mode than its scorecards: the modes of the side disagree
        b = self.side("lin-mode", "l-a-000000000002", cases, digests, mode="builtin")
        self.rewrite_manifest(b, fontMetrics="jdk")
        code, out, err = self.run_main(a, b)
        self.assertEqual(2, code, out)
        self.assertIn("font metrics modes differ (A builtin, B builtin,jdk)", out)

    def test_built_in_evidence_needs_a_host_id(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin")
        b = self.side("lin", None, cases, digests, mode="builtin")
        self.assertRefused(*self.run_main(a, b), "built-in evidence must name its host")

    def test_zero_images_compared_is_refused_in_both_modes(self):
        cases = {"r/a.puml": case(rendered=False, images=0, name=None)}
        for mode in ("builtin", "jdk"):
            with self.subTest(mode=mode):
                a = self.side("first-" + mode, "same-host", cases, {"r/a.puml": {}}, mode=mode)
                b = self.side("second-" + mode, "same-host", cases, {"r/a.puml": {}}, mode=mode)
                code, out, err = self.run_main(a, b)
                self.assertRefused(code, out, err, "VERDICT: REFUSED - 0 images compared")

        cases = dict.fromkeys(gate_results()[0], case(rendered=False, images=0, name=None))
        Path(self.expected_cases).write_text(json.dumps({"cases": cases}), encoding="utf-8")
        a = self.side("mac", "mac-id", cases, {}, mode="builtin")
        b = self.side("linux", "linux-id", cases, {}, mode="builtin")
        self.assertRefused(*self.run_main(a, b), "VERDICT: REFUSED - 0 images compared")

    def test_jdk_byte_differences_between_hosts_are_expected(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": sha(1)}})
        b = self.side("linux", "l-a-000000000002", cases, {"r/a.puml": {"A.svg": sha(2)}})
        code, out, err = self.run_main(a, b)
        self.assertEqual(0, code, out)
        self.assertIn("mode jdk: our output depends on the host's fonts", out)
        self.assertIn("1 images compared, 1 differ in bytes (expected with jdk font metrics", out)

    def test_two_modes_are_unusable_input(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": sha(1)}}, mode="builtin")
        b = self.side("lin", "l-a-000000000003", cases, {"r/a.puml": {"A.svg": sha(1)}}, mode="jdk")
        report = os.path.join(self.tmp.name, "report.json")
        code, out, err = self.run_main(a, b, "--json", report)
        self.assertRefused(code, out, err, "font metrics modes differ (A builtin, B jdk)", "built-in-font-metrics/")
        self.assertTrue(out.splitlines()[-1].startswith("VERDICT: REFUSED"))
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual(0, doc["imagesCompared"])
        self.assertIn("font metrics modes differ (A builtin, B jdk)", doc["refused"][0])

    def test_mode_mismatch_writes_json_with_restricted_stdout_encoding(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("win", "win-id", cases, digests)
        for encoding in ("cp932", "ascii"):
            with self.subTest(encoding=encoding):
                report = os.path.join(self.tmp.name, encoding + ".json")
                cli = subprocess.run([sys.executable, c.__file__, a, b, "--json", report], capture_output=True,
                                     encoding=encoding, env={**os.environ, "PYTHONIOENCODING": encoding + ":strict"})
                self.assertRefused(cli.returncode, cli.stdout, cli.stderr, "font metrics modes differ")
                with open(report, encoding="utf-8") as fh:
                    self.assertEqual(0, json.load(fh)["imagesCompared"])

    def test_ascii_stdout_escapes_host_labels_and_json_precedes_the_verdict(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("hôte", "mac-id", cases, digests)
        b = self.side("win", "win-id", cases, digests)
        report = os.path.join(self.tmp.name, "report.json")
        # Observe the complete report at the call to print, before stdout can buffer the verdict.
        script = """
import builtins, json, runpy, sys
from pathlib import Path
sys.argv = sys.argv[1:]
sys.path.insert(0, str(Path(sys.argv[0]).parent))
original_print = builtins.print
def checked_print(*args, **kwargs):
    if args and args[0].startswith("VERDICT:"):
        report = json.loads(Path(sys.argv[-1]).read_text(encoding="utf-8"))
        assert report["verdict"] == "PASS"
        assert report["imagesCompared"] == 1
    original_print(*args, **kwargs)
builtins.print = checked_print
runpy.run_path(sys.argv[0], run_name="__main__")
"""
        cli = subprocess.run([sys.executable, "-c", script, c.__file__, a, b, "--json", report],
                             capture_output=True, encoding="ascii",
                             env={**os.environ, "PYTHONIOENCODING": "ascii:strict"})
        self.assertEqual(0, cli.returncode, cli.stdout + cli.stderr)
        self.assertIn("VERDICT: PASS", cli.stdout)
        self.assertIn(r"h\xf4te", cli.stdout)
        self.assertEqual(a, c.read_json(report)["a"]["label"])

    def test_unknown_font_metrics_modes_are_refused_even_when_they_match(self):
        cases = {"r/a.puml": case()}
        for n, mode in enumerate(("built-in", "", 1, False, [])):
            with self.subTest(mode=mode):
                a = self.side("mac%d" % n, "mac-id", cases, {"r/a.puml": {"A.svg": sha(1)}}, mode=mode)
                b = self.side("linux%d" % n, "linux-id", cases, {"r/a.puml": {"A.svg": sha(2)}}, mode=mode)
                self.assertRefused(*self.run_main(a, b), "unknown font metrics mode", repr(mode))

    def test_a_merged_scorecard_file_with_separate_digests(self):
        cases = {"r/a.puml": case(), "r/b.puml": case(name="B.svg")}
        digests = {"r/a.puml": {"A.svg": sha(1)}, "r/b.puml": {"B.svg": sha(2)}}
        mac = self.side("mac", "m-a-000000000001", cases, digests, suites=GATE_SUITES[:2])
        merged = os.path.join(self.tmp.name, "scorecard.json")
        with open(merged, "w", encoding="utf-8") as fh:
            json.dump({"suite": "corpus", "oracle": {"t3Host": {"os": "Mac OS X"}, "version": "1.2026.10"},
                       "cases": cases}, fh)
        lin = self.side("linux", "l-a-000000000002", cases, digests)
        code, out, err = self.run_main(merged, lin)
        self.assertRefused(code, out, err, "no digests-corpus*.json (name their directory with --digests-a / --digests-b)")
        code, out, err = self.run_main(merged, lin, "--digests-a", mac)
        self.assertEqual(0, code, out)
        self.assertIn("no host id (legacy scorecard)", out)
        self.assertIn("2 images compared, 2 identical", out)
        # the manifests together must cover the merged file's cases exactly
        part = self.side("part", "m-a-000000000001", {"r/a.puml": cases["r/a.puml"]}, digests)
        code, out, err = self.run_main(merged, lin, "--digests-a", part)
        self.assertRefused(code, out, err, "r/b.puml: scored, no digest entry")

    def test_digest_overrides_require_a_merged_scorecard(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        a = self.side("mac", "mac-id", cases, digests)
        b = self.side("linux", "linux-id", cases, digests)
        cards_only = self.side("cards", "mac-id", cases)
        self.assertRefused(*self.run_main(a, b, "--digests-a", a), "digest override requires a merged scorecard", a)
        self.assertRefused(*self.run_main(a, b, "--digests-b", b), "digest override requires a merged scorecard", b)
        self.assertRefused(*self.run_main(cards_only, b, "--digests-a", a),
                           "digest override requires a merged scorecard", cards_only)

    def test_result_and_digest_directories_are_literal_paths(self):
        cases = {"r/a.puml": case()}
        digests = {"r/a.puml": {"A.svg": sha(1)}}
        reference = self.side("reference", "same-host", cases, digests)
        merged = self.merged_scorecard(cases, "same-host", mode="jdk")
        names = [("bundle [Windows]", "bundle W")]
        if os.name != "nt":
            names += [("star *", "star sibling"), ("question ?", "question x")]
        for name, sibling in names:
            directory = self.side(name, "same-host", cases, digests)
            for with_sibling in (False, True):
                if with_sibling:
                    self.side(sibling, "wrong-host", {"r/other.puml": case()}, {"r/other.puml": {"A.svg": sha(2)}})
                for inputs in ((directory, reference), (merged, reference, "--digests-a", directory)):
                    with self.subTest(inputs=inputs, with_sibling=with_sibling):
                        code, out, err = self.run_main(*inputs)
                        self.assertEqual(0, code, out + err)
                        self.assertIn("1 images compared, 1 identical", out)
                        self.assertNotIn("wrong-host", out)

    def test_unusable_input(self):
        a = self.side("mac", "mac-id", {"r/a.puml": case()}, {"r/a.puml": {"A.svg": sha(1)}})
        report = os.path.join(self.tmp.name, "report.json")
        malformed = Path(self.tmp.name, "malformed.json")
        malformed.write_text("{", encoding="utf-8")
        wrong_shape = Path(self.tmp.name, "wrong-shape.json")
        wrong_shape.write_text('{"cases": null}', encoding="utf-8")
        for invalid, phrase in ((os.path.join(self.tmp.name, "nope"), "no such file or directory"),
                                (self.tmp.name, "holds no scorecard-corpus"),
                                (str(malformed), "could not load"),
                                (str(wrong_shape), "cases object")):
            with self.subTest(invalid=invalid):
                code, out, err = self.run_main(a, a, "--json", report)
                self.assertEqual(0, code, out + err)
                self.assertRefused(*self.run_main(invalid, a, "--json", report), phrase)
                doc = c.read_json(report)
                self.assertEqual("REFUSED", doc["verdict"])
                self.assertIn(phrase, doc["refused"][0])
                self.assertEqual(0, doc["imagesCompared"])
                self.assertEqual(self.expected_metadata(self.expected_cases, None, "default-baseline", read=False),
                                 doc["expectedCases"])

    def test_deep_json_in_any_input_refuses_and_replaces_a_stale_report(self):
        cases, digests = gate_results()
        a = self.side("mac", "mac-id", cases, digests, mode="builtin")
        b = self.side("linux", "linux-id", cases, digests, mode="builtin")
        report = Path(self.tmp.name, "report.json")
        override = Path(self.expected_cases)
        for path, extra, message in (
                (Path(a, "scorecard-corpus.json"), [], "could not load corpus evidence"),
                (Path(a, "digests-corpus.json"), [], "could not load corpus evidence"),
                (override, ["--expected-cases", str(override)], "could not load expected cases")):
            with self.subTest(path=path):
                self.assertEqual(0, self.run_main(a, b, "--json", str(report), *extra)[0])
                original = path.read_bytes()
                path.write_text('{"cases":' + "[" * 200_000 + "0" + "]" * 200_000 + "}", encoding="utf-8")
                cli = subprocess.run([sys.executable, c.__file__, a, b, "--json", str(report), *extra],
                                     capture_output=True, text=True)
                path.write_bytes(original)
                self.assertRefused(cli.returncode, cli.stdout, cli.stderr, message, str(path))
                doc = c.read_json(report)
                self.assertEqual("REFUSED", doc["verdict"])
                self.assertEqual(0, doc["imagesCompared"])
                self.assertIn(str(path), doc["refused"][0])

    def test_expected_cases_are_read_and_validated_only_at_the_cross_host_gate(self):
        cases, digests = gate_results()
        jdk_a = self.side("jdk-mac", "mac-id", cases, digests)
        jdk_b = self.side("jdk-linux", "linux-id", cases, digests)
        builtin_a = self.side("builtin-mac", "mac-id", cases, digests, mode="builtin")
        builtin_b = self.side("builtin-linux", "linux-id", cases, digests, mode="builtin")
        report = Path(self.tmp.name, "report.json")
        for data, error in (
                ('{"cases":' + "[" * 200_000 + "0" + "]" * 200_000 + "}", "could not load expected cases"),
                ('{"cases": {"r/a.puml": {}, "r/a.puml": {}}}', "duplicate JSON key")):
            Path(self.expected_cases).write_text(data, encoding="utf-8")
            for extra, source in (([], "default-baseline"), (["--expected-cases", self.expected_cases], "override")):
                for a, b in ((jdk_a, jdk_b), (builtin_a, builtin_a)):
                    with self.subTest(error=error, source=source, a=a):
                        code, out, err = self.run_main(a, b, "--json", str(report), *extra)
                        self.assertEqual(0, code, out + err)
                        self.assertEqual({"path": self.expected_cases, "source": source, "sha256": None,
                                          "count": None, "applied": False}, c.read_json(report)["expectedCases"])
                self.assertRefused(*self.run_main(builtin_a, builtin_b, *extra), error, self.expected_cases)

    def test_duplicate_json_keys_cannot_overwrite_corpus_evidence(self):
        key = "r/a.puml"
        side = self.side("mac", "mac-id", {key: case()}, {key: {"A.svg": sha(1)}})
        for path in (Path(side, "scorecard-corpus.json"), Path(side, "digests-corpus.json")):
            with self.subTest(path=path):
                original = path.read_text(encoding="utf-8")
                data = original.replace('"' + key + '":', '"' + key + '": null, "' + key + '":')
                path.write_text(data, encoding="utf-8")
                self.assertRefused(*self.run_main(side, side), "duplicate JSON key %r" % key, str(path))
                path.write_text(original, encoding="utf-8")

    def test_legacy_skipped_t3_is_no_pass(self):
        self.assertFalse(c.passes(case(t3Skipped=True), "t3"))
        self.assertTrue(c.passes(case(), "t3"))


if __name__ == "__main__":
    unittest.main()
