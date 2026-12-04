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
            "- `a/b/x.puml` — T1, T2: long cause\n  more words — docs/spec/graph-layout.md section 13\n")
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


class Validation(unittest.TestCase):
    """Decision 1368 item 6: strict tiers, a cause, resolving references, file-level paths in the manifest."""

    def parse(self, text):
        return ParseExceptions.parse(self, text)

    def test_a_bad_tier_token_is_an_error_not_a_file_level_entry(self):
        for bad in ("T22", "T4", "T2a"):
            fl, tiered, errors = self.parse("- `a/x.puml` — %s: cause — decision 1346\n" % bad)
            self.assertEqual((set(), {}), (fl, tiered), bad)
            self.assertTrue(any("malformed tier list" in e for e in errors), (bad, errors))

    def test_a_cause_is_required(self):
        _, _, errors = self.parse("- `a/x.puml` — T2: decision 1346\n")
        self.assertTrue(any("without a cause" in e for e in errors), errors)
        _, _, errors = self.parse("- `a/x.puml` — T2:  — decision 1346\n")
        self.assertTrue(any("without a cause" in e for e in errors), errors)

    def test_references_must_resolve(self):
        _, _, errors = self.parse("- `a/x.puml` — T2: cause — decision 9999\n")
        self.assertTrue(any("decision 9999 does not exist" in e for e in errors), errors)
        _, _, errors = self.parse("- `a/x.puml` — T2: cause — docs/spec/nope.md section 1\n")
        self.assertTrue(any("does not exist" in e for e in errors), errors)
        _, _, errors = self.parse("- `a/x.puml` — T2: cause — docs/spec/graph-layout.md section 99.9\n")
        self.assertTrue(any("no section 99.9" in e for e in errors), errors)
        _, _, errors = self.parse("- `a/x.puml` — T2: cause — decision 1365, docs/spec/graph-layout.md sections 19.2 and 19.3\n")
        self.assertEqual([], errors)

    def test_file_level_paths_must_be_in_the_manifest_and_words_are_not_files(self):
        fl, _, _ = self.parse("- `a/b/x.puml` — Salt (`@startsalt`, `SALT`, `!include https://x/y`), `%date('d/M')`\n")
        self.assertEqual({"a/b/x.puml"}, fl)
        self.assertEqual([], m.check_file_level(fl, {"a/b/x.puml"}))
        self.assertIn("not in the corpus manifest", m.check_file_level({"a/b/*"}, {"a/b/x.puml"})[0])


class Partial(unittest.TestCase):
    def test_a_partial_exception_counts_as_failing(self):
        cases = {"a": case(), "b": case(t1=False), "c": case(t1=False)}
        tiered = {"b": {"t1": "date (partial: also fails for font sizes) — decision 1346"}}
        self.assertEqual((1, 0, 1, 2), m.tier_counts(cases, tiered)["t1"])
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            m.tier_report(cases, tiered, "label")
        self.assertIn("accepted 0, partial 1, failing 1 (+1 partial) = 2 not accepted", out.getvalue())

    def test_a_full_exception_is_accepted(self):
        cases = {"b": case(t1=False)}
        self.assertEqual((0, 1, 0, 0), m.tier_counts(cases, {"b": {"t1": "date — decision 1346"}})["t1"])


def two_families(t2_graph=True, t2_seq=False):
    c = case(t2=t2_graph and t2_seq, family="GRAPH")
    c["perImage"] = [{"name": "a.svg", "family": "GRAPH", "diagramType": "DESCRIPTION", "t1": True, "t2": t2_graph, "t3": True},
                     {"name": "b.svg", "family": "RULE", "diagramType": "SEQUENCE", "t1": True, "t2": t2_seq, "t3": True}]
    return c


class Families(unittest.TestCase):
    """Decision 1368 item 1: a file is counted once in each family it has an image of."""

    def test_a_two_family_file_counts_in_both(self):
        g = m.family_groups({"x": two_families()}, {})
        self.assertEqual([1, 0, 0, 1], g["GRAPH"])
        self.assertEqual([0, 0, 0, 1], g["RULE"])
        self.assertEqual([0, 0, 0, 1], g["RULE / SEQUENCE"])

    def test_a_t2_exception_cannot_accept_a_rule_based_image(self):
        cases = {"x": two_families()}
        with mock.patch.object(m, "manifest_keys", return_value={"x"}):
            problems = m.check_tier_exceptions(cases, {"x": {"t2": "c — decision 1365"}})
        self.assertTrue(any("rule-based" in p for p in problems), problems)
        g = m.family_groups(cases, {"x": {"t2": "c — decision 1365"}})
        self.assertEqual([0, 0, 0, 1], g["RULE"])

    def test_a_failing_graph_image_can_be_accepted(self):
        cases = {"x": two_families(t2_graph=False, t2_seq=True)}
        with mock.patch.object(m, "manifest_keys", return_value={"x"}):
            self.assertEqual([], m.check_tier_exceptions(cases, {"x": {"t2": "c — decision 1365"}}))
        self.assertEqual([0, 1, 0, 1], m.family_groups(cases, {"x": {"t2": "c — decision 1365"}})["GRAPH"])


class T3Reporting(unittest.TestCase):
    def test_skipped_t3_passes_are_reported_as_not_rasterised(self):
        a, b = case(), case()
        a["t3Skipped"] = True
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            m.tier_report({"a": a, "b": b}, {}, "label")
        self.assertIn("passed (not rasterised: 1 skipped)", out.getvalue())
        self.assertEqual(1, m.totals({"a": a, "b": b})["t3Skipped"])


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
