#!/usr/bin/env python3
"""Tests of compare_hosts.py with fabricated scorecards and digest manifests (stdlib unittest, no corpus needed).

    python3 tools/corpus/test_compare_hosts.py
"""
import contextlib
import io
import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import compare_hosts as c  # noqa: E402


def case(t0=True, t1=True, t2=True, t3=True, **extra):
    return dict({"rendered": True, "family": "RULE", "diagramType": "SEQUENCE", "t0": t0, "t1": t1, "t2": t2,
                 "t3": t3}, **extra)


class Hosts(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)

    def side(self, name, host_id, cases, digests=None, mode="jdk", suites=1):
        """A result directory like target/conformance: scorecards split over `suites` files, one digest manifest
        per suite."""
        d = os.path.join(self.tmp.name, name)
        os.makedirs(d)
        keys = sorted(cases)
        for n in range(suites):
            part = {k: cases[k] for k in keys[n::suites]}
            card = {"oracle": {"host": {"id": host_id, "fontMetrics": mode, "os": name}}, "cases": part}
            with open(os.path.join(d, "scorecard-corpus-%d.json" % n), "w", encoding="utf-8") as fh:
                json.dump(card, fh)
            if digests is not None:
                doc = {"schema": 1, "suite": "corpus-%d" % n, "algorithm": "sha256", "fontMetrics": mode,
                       "hostId": host_id, "images": {k: digests.get(k, {}) for k in part}}
                with open(os.path.join(d, "digests-corpus-%d.json" % n), "w", encoding="utf-8") as fh:
                    json.dump(doc, fh)
        return d

    def run_main(self, *argv):
        out = io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(out):
            code = c.main(list(argv))
        return code, out.getvalue()

    def test_identical_results_pass(self):
        cases = {"r/a.puml": case(), "r/b.puml": case(t2=False)}
        digests = {"r/a.puml": {"A.svg": "11"}, "r/b.puml": {"B.svg": "22"}}
        a = self.side("mac", "macosx-aarch64-000000000001", cases, digests, suites=2)
        b = self.side("linux", "linux-amd64-000000000002", cases, digests)
        code, out = self.run_main(a, b)
        self.assertEqual(0, code, out)
        self.assertIn("VERDICT: PASS — T0/T1 identical on 2 cases; T2 differs in 0 files", out)
        self.assertIn("0 of 2 images differ in bytes", out)

    def test_a_t1_difference_fails_and_is_listed_by_case_and_image(self):
        multi = case(perImage=[{"name": "x.svg", "t1": True, "t2": True, "t3": True},
                               {"name": "y.svg", "t1": True, "t2": True, "t3": True}])
        changed = json.loads(json.dumps(multi))
        changed["perImage"][1]["t1"] = False
        changed["t1"] = False
        a = self.side("mac", "m-a-000000000001", {"r/a.puml": multi, "r/b.puml": case()})
        b = self.side("win", "w-a-000000000002", {"r/a.puml": changed, "r/b.puml": case(t0=False)})
        code, out = self.run_main(a, b)
        self.assertEqual(1, code)
        self.assertIn("r/a.puml: T1 A pass, B fail", out)
        self.assertIn("r/a.puml#y.svg: T1 A pass, B fail", out)
        self.assertIn("r/b.puml: T0 A pass, B fail", out)
        self.assertIn("VERDICT: FAIL — 3 T0/T1 differences", out)

    def test_a_case_on_one_side_only_fails(self):
        a = self.side("mac", "m-a-000000000001", {"r/a.puml": case(), "r/b.puml": case()})
        b = self.side("linux", "l-a-000000000002", {"r/a.puml": case()})
        code, out = self.run_main(a, b)
        self.assertEqual(1, code)
        self.assertIn("cases scored on A only: 1", out)
        self.assertIn("r/b.puml", out)

    def test_t2_and_t3_differences_are_listed_with_their_origin_and_pass(self):
        a_cases = {"r/a.puml": case(), "r/b.puml": case(), "r/c.puml": case()}
        b_cases = {"r/a.puml": case(t2=False), "r/b.puml": case(t2=False, t3=False), "r/c.puml": case()}
        a = self.side("mac", "m-a-000000000001", a_cases,
                      {"r/a.puml": {"A.svg": "1"}, "r/b.puml": {"B.svg": "2"}, "r/c.puml": {"C.svg": "3"}})
        b = self.side("linux", "l-a-000000000002", b_cases,
                      {"r/a.puml": {"A.svg": "1"}, "r/b.puml": {"B.svg": "9"}, "r/c.puml": {"C.svg": "8"}})
        report = os.path.join(self.tmp.name, "report.json")
        code, out = self.run_main(a, b, "--json", report)
        self.assertEqual(0, code, out)
        self.assertIn("r/a.puml: T2 A pass, B fail  [our SVGs identical on both hosts: the oracle output differs]", out)
        self.assertIn("r/b.puml: T2 A pass, B fail  [our SVGs differ: our text measurement differs]", out)
        self.assertIn("T3 differences by file: 1", out)
        self.assertIn("r/b.puml: T3 A pass, B fail", out)
        self.assertIn("2 of 3 images differ in bytes (expected with jdk font metrics on two font environments)", out)
        self.assertIn("T2 differs in 2 files (1 where our SVGs differ, 1 where they are identical), T3 in 1 files",
                      out)
        with open(report, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual([["r/b.puml", "B.svg"], ["r/c.puml", "C.svg"]], doc["bytes"]["differ"])
        self.assertEqual([], doc["failures"])

    def test_byte_differences_fail_on_the_same_host(self):
        cases = {"r/a.puml": case()}
        a = self.side("run1", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": "1"}})
        b = self.side("run2", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": "2"}})
        code, out = self.run_main(a, b)
        self.assertEqual(1, code)
        self.assertIn("same host id", out)
        self.assertIn("1 images differ in bytes under the same host", out)

    def test_byte_differences_fail_under_built_in_metrics_on_any_two_hosts(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": "1"}}, mode="builtin")
        b = self.side("win", "w-a-000000000002", cases, {"r/a.puml": {"A.svg": "2", "extra.svg": "3"}},
                      mode="builtin")
        code, out = self.run_main(a, b)
        self.assertEqual(1, code)
        self.assertIn("mode builtin: our output must be byte-identical on every host", out)
        self.assertIn("2 images differ in bytes under font metrics builtin", out)
        self.assertIn("images on one side only: 1", out)

    def test_identical_built_in_digests_on_two_hosts_meet_the_cross_host_gate(self):
        cases = {"r/a.puml": case(), "r/b.puml": case(t2=False)}
        digests = {"r/a.puml": {"A.svg": "1"}, "r/b.puml": {"B.svg": "2"}}
        a = self.side("mac", "m-a-000000000001", cases, digests, mode="builtin", suites=2)
        b = self.side("linux", "l-a-000000000002", cases, digests, mode="builtin")
        report = os.path.join(self.tmp.name, "report.json")
        code, out = self.run_main(a, b, "--json", report)
        self.assertEqual(0, code, out)
        self.assertIn("font metrics builtin: all 2 images byte-identical across hosts (WP-7.4 cross-host gate met)",
                      out)
        with open(report, encoding="utf-8") as fh:
            self.assertEqual("builtin", json.load(fh)["fontMetrics"])

    def test_built_in_metrics_without_digests_fail(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, None, mode="builtin")
        b = self.side("linux", "l-a-000000000002", cases, {"r/a.puml": {"A.svg": "1"}}, mode="builtin")
        code, out = self.run_main(a, b)
        self.assertEqual(1, code)
        self.assertIn("built-in font metrics need digests-corpus*.json on both sides", out)

    def test_jdk_byte_differences_between_hosts_are_expected(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": "1"}})
        b = self.side("linux", "l-a-000000000002", cases, {"r/a.puml": {"A.svg": "2"}})
        code, out = self.run_main(a, b)
        self.assertEqual(0, code, out)
        self.assertIn("mode jdk: our output depends on the host's fonts", out)
        self.assertIn("1 of 1 images differ in bytes (expected with jdk font metrics", out)

    def test_two_modes_are_unusable_input(self):
        cases = {"r/a.puml": case()}
        a = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": "1"}}, mode="builtin")
        b = self.side("lin", "l-a-000000000003", cases, {"r/a.puml": {"A.svg": "1"}}, mode="jdk")
        code, out = self.run_main(a, b)
        self.assertEqual(2, code, out)
        self.assertIn("font metrics modes differ (A builtin, B jdk)", out)
        self.assertIn("built-in-font-metrics/", out)

    def test_a_merged_scorecard_file_with_separate_digests(self):
        cases = {"r/a.puml": case()}
        mac = self.side("mac", "m-a-000000000001", cases, {"r/a.puml": {"A.svg": "1"}})
        merged = os.path.join(self.tmp.name, "scorecard.json")
        with open(merged, "w", encoding="utf-8") as fh:
            json.dump({"oracle": {"t3Host": {"os": "Mac OS X"}, "version": "1.2026.10"}, "cases": cases}, fh)
        lin = self.side("linux", "l-a-000000000002", cases, {"r/a.puml": {"A.svg": "1"}})
        code, out = self.run_main(merged, lin)
        self.assertEqual(0, code, out)
        self.assertIn("no host id (legacy scorecard)", out)
        self.assertIn("bytes: not compared", out)
        code, out = self.run_main(merged, lin, "--digests-a", mac)
        self.assertEqual(0, code, out)
        self.assertIn("1 images compared, 1 identical", out)

    def test_unusable_input(self):
        code, out = self.run_main(os.path.join(self.tmp.name, "nope"), self.tmp.name)
        self.assertEqual(2, code)
        self.assertIn("no such file or directory", out)
        code, out = self.run_main(self.tmp.name, self.tmp.name)
        self.assertEqual(2, code)
        self.assertIn("holds no scorecard-corpus", out)

    def test_legacy_skipped_t3_is_no_pass(self):
        self.assertFalse(c.passes(case(t3Skipped=True), "t3"))
        self.assertTrue(c.passes(case(), "t3"))


if __name__ == "__main__":
    unittest.main()
