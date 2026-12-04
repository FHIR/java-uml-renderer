#!/usr/bin/env python3
"""Tests of the exceptions.md grammar and checks in merge_scorecards.py (stdlib unittest, no corpus needed).

    python3 tools/corpus/test_merge_scorecards.py
"""
import contextlib
import io
import os
import sys
import tempfile
import unittest
from unittest import mock

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import merge_scorecards as m  # noqa: E402


def case(t0=True, t1=True, t2=True, t3=True, family="GRAPH", rendered=True):
    return {"rendered": rendered, "family": family, "diagramType": "CLASS", "t0": t0, "t1": t1, "t2": t2, "t3": t3}


class ParseExceptions(unittest.TestCase):
    def parse(self, text):
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "exceptions.md")
            with open(p, "w", encoding="utf-8") as fh:
                fh.write(text)
            with mock.patch.object(m, "EXCEPTIONS", p):
                return m.parse_exceptions(m.entry_lines())

    def test_file_level_entries_keep_working(self):
        fl, tiered, errors = self.parse(
            "# t\n\n- `a/b/x.puml` — Salt, out of scope.\n- URL includes: `a/b/y.puml`, `a/b/z.puml`\n  continued\n")
        self.assertEqual({"a/b/x.puml", "a/b/y.puml", "a/b/z.puml"}, fl)
        self.assertEqual({}, tiered)
        self.assertEqual([], errors)

    def test_per_tier_entry(self):
        fl, tiered, errors = self.parse("- `a/b/x.puml` — T1: why it fails — decision 1346\n")
        self.assertEqual(set(), fl)
        self.assertEqual({"a/b/x.puml": {"t1": "why it fails — decision 1346"}}, tiered)
        self.assertEqual([], errors)

    def test_several_tiers_and_a_continuation_line(self):
        _, tiered, errors = self.parse(
            "- `a/b/x.puml` — T1, T2: long cause\n  more words — docs/spec/graph-layout.md section 16\n")
        self.assertEqual({"t1", "t2"}, set(tiered["a/b/x.puml"]))
        self.assertEqual([], errors)

    def test_an_ascii_separator_is_accepted(self):
        _, tiered, _ = self.parse("- `a/x.puml` - T2/T3: cause - decision 1353\n")
        self.assertEqual({"t2", "t3"}, set(tiered["a/x.puml"]))

    def test_a_reference_is_required(self):
        _, _, errors = self.parse("- `a/b/x.puml` — T1: because\n")
        self.assertEqual(1, len(errors))
        self.assertIn("reference", errors[0])

    def test_a_tier_twice_is_an_error(self):
        _, _, errors = self.parse("- `a/x.puml` — T1, T1: c — decision 1346\n")
        self.assertTrue(any("twice" in e for e in errors))

    def test_a_fenced_example_is_not_an_entry(self):
        fl, tiered, _ = self.parse("```\n- `a/x.puml` — T1: example — decision 1346\n```\n")
        self.assertEqual((set(), {}), (fl, tiered))


class Checks(unittest.TestCase):
    def check(self, cases, tiered, manifest):
        with mock.patch.object(m, "manifest_keys", return_value=manifest):
            return m.check_tier_exceptions(cases, tiered)

    def test_a_failing_listed_tier_is_accepted(self):
        self.assertEqual([], self.check({"a/x": case(t1=False)}, {"a/x": {"t1": "c"}}, {"a/x"}))

    def test_a_listed_tier_that_passes_is_stale(self):
        problems = self.check({"a/x": case()}, {"a/x": {"t1": "c"}}, {"a/x"})
        self.assertEqual(["stale exception: a/x passes T1"], problems)

    def test_a_file_outside_the_corpus_or_the_scorecard_fails(self):
        self.assertIn("not in the corpus manifest", self.check({}, {"a/x": {"t1": "c"}}, set())[0])
        self.assertIn("not in the scorecard", self.check({}, {"a/x": {"t1": "c"}}, {"a/x"})[0])


class Report(unittest.TestCase):
    def test_counts_are_raw_and_without_the_accepted_files(self):
        cases = {"a": case(), "b": case(t1=False), "c": case(t1=False), "d": case()}
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            m.tier_report(cases, {"b": {"t1": "c"}}, "label")
        t1 = [ln for ln in out.getvalue().splitlines() if ln.strip().startswith("T1")][0].split()
        # pass 2, accepted 1, failing 1, raw 50 %, 66.67 % of 3
        self.assertEqual(["T1", "2", "1", "1"], t1[:4])
        self.assertIn("50.00%", t1)
        self.assertIn("66.67%", t1)


if __name__ == "__main__":
    unittest.main()
