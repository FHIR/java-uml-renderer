#!/usr/bin/env python3
"""Tests of the exceptions.md grammar and checks in merge_scorecards.py (stdlib unittest, no corpus needed).

    python3 tools/corpus/test_merge_scorecards.py
"""
import contextlib
import io
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from decimal import Decimal
from pathlib import Path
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


    def test_legacy_skips_are_replaced_but_measured_passes_are_ratchet_baselines(self):
        skipped = dict(case(), t3Skipped=True)
        measured = dict(case(), t3Status="scored", t3Score=1)
        failed = dict(case(), t3=False, t3Status="scored", t3Score=0.6)
        self.assertEqual([], m.case_ratchet({"a": skipped}, {"a": failed}))
        self.assertEqual(["a dropped T3"], m.case_ratchet({"a": measured}, {"a": failed}))
        self.assertEqual(["a dropped T3"], m.case_ratchet({"a": measured}, {"a": skipped}))

    def test_coverage_requires_outcomes_and_accepts_a_recorded_oracle_error(self):
        scored = dict(case(), images=1, t3Status="scored", t3Score=0.9)
        names = {"x": ["x.svg"]}
        self.assertEqual([], m.check_t3_coverage({"x": scored}, names, 0.9))
        self.assertTrue(m.check_t3_coverage({"x": dict(scored, t3Score=0.89999)}, names, 0.9))
        self.assertTrue(m.check_t3_coverage({"x": dict(scored, t3Skipped=True)}, names, 0.9))
        self.assertTrue(m.check_t3_coverage({"x": dict(scored, rendered=False)}, names, 0.9))
        error = dict(scored, t3=False, t3Status="raster-error", t3Errors={"oracle": "unsupported paint"})
        del error["t3Score"]
        self.assertEqual([], m.check_t3_coverage({"x": error}, names, 0.9))
        self.assertTrue(m.check_t3_coverage({"x": dict(error, t3Errors={})}, names, 0.9))

    def test_family_t3_drop_is_caught_inside_an_already_failing_case(self):
        prior = dict(two_families(), t3=False)
        graph, rule = prior["perImage"]
        graph.update(t3=True, t3Status="scored", t3Score=0.95)
        rule.update(t3=False, t3Status="scored", t3Score=0.8)
        after = dict(prior, perImage=[dict(graph, t3=False, t3Score=0.85), rule])
        self.assertEqual([], m.case_ratchet({"x": prior}, {"x": after}))
        self.assertIn("T3 family GRAPH: 0 units pass, 1 in the baseline",
                      m.family_ratchet({"x": prior}, {"x": after}))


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


class Decision1369Grammar(unittest.TestCase):
    """Decision 1369 S4: a malformed entry is an error and never a waiver."""

    def parse(self, text):
        return ParseExceptions.parse(self, text)

    def assert_error(self, text, needle):
        fl, tiered, errors = self.parse(text)
        self.assertEqual((set(), {}), (fl, tiered), text)
        self.assertTrue(any(needle in e for e in errors), (text, errors))

    def test_a_docs_reference_must_be_an_existing_file(self):
        self.assert_error("- `a/x.puml` — T2: cause — docs/spec/\n", "does not exist")
        self.assert_error("- `a/x.puml` — T2: cause — docs/spec/nope.md\n", "does not exist")
        _, tiered, errors = self.parse("- `a/x.puml` — T2: cause — docs/spec/graph-layout.md#section-19\n")
        self.assertEqual(([], {"t2"}), (errors, set(tiered["a/x.puml"])))

    def test_a_decision_number_is_exactly_four_digits(self):
        self.assert_error("- `a/x.puml` — T2: cause — decision 134812\n", "not a reference")
        self.assert_error("- `a/x.puml` — T2: cause — decision 134\n", "not a reference")

    def test_a_reference_in_the_cause_followed_by_prose_is_no_reference(self):
        self.assert_error("- `a/x.puml` — T2: order inside a rank, decision 1365 — see the notes\n", "not a reference")

    def test_a_lowercase_tier_is_the_same_tier_here_and_in_the_viewer(self):
        _, tiered, errors = self.parse("- `a/x.puml` — t2: cause — decision 1365\n")
        self.assertEqual(([], {"t2"}), (errors, set(tiered["a/x.puml"])))
        sys.path.insert(0, os.path.join(m.ROOT, "tools", "review"))
        import build
        self.assertEqual([2], build.parse_exceptions("- `a/x.puml` — t2: cause — decision 1365\n")["a/x.puml"][0]["t"])
        # a malformed entry is no exception in the viewer either
        self.assertNotIn("a/x.puml", build.parse_exceptions("- `a/x.puml` — T2: cause — decision 134812\n"))

    def test_an_empty_partial_cause_is_an_error(self):
        self.assert_error("- `a/x.puml` — T1: date (partial: also fails for) — decision 1346\n", "partial marker")
        self.assert_error("- `a/x.puml` — T1: date (partial) — decision 1346\n", "partial marker")

    def test_a_tier_like_entry_that_fails_the_grammar_is_an_error(self):
        self.assert_error("- `a/x.puml`, `a/y.puml` — T2: shared cause — decision 1365\n", "malformed tier list")
        self.assert_error("- `a/x.puml` T2: no separator — decision 1365\n", "malformed tier list")
        self.assert_error("- `a/x.puml` — t5: cause — decision 1365\n", "malformed tier list")

    def test_emphasis_and_path_delimiters_do_not_turn_a_tier_waiver_into_a_file_waiver(self):
        for lead in ("`a/x.puml` — **T2**", "`a/x.puml` — _T2_", "`a/x.puml` — `T2`",
                     "`a/x.puml` / `a/y.puml` — T2", "`a/x.puml`, `a/y.puml` — **T2**"):
            with self.subTest(lead=lead):
                self.assert_error("- %s: cause — decision 1365\n" % lead, "malformed tier list")

    def test_the_committed_exceptions_file_is_clean(self):
        fl, tiered, errors = m.parse_exceptions(m.entry_lines())
        self.assertEqual([], errors)
        self.assertTrue(tiered)


def mixed(images, t0=True):
    """A case with the given (family, type, t2) images."""
    c = case(t0=t0, t2=all(i[2] for i in images), family=images[0][0])
    c["perImage"] = [{"name": "%d.svg" % n, "family": f, "diagramType": d, "t1": True, "t2": ok, "t3": True}
                     for n, (f, d, ok) in enumerate(images)]
    return c


class Decision1369Accounting(unittest.TestCase):
    """Decision 1369 S3: rows count each file once per row; the overall T2 is per case."""

    def test_a_mixed_graph_file_is_one_graph_file(self):
        g = m.family_groups({"x": mixed([("GRAPH", "STATE", True), ("GRAPH", "CLASS", False)])}, {})
        self.assertEqual([0, 0, 0, 1], g["GRAPH"])
        self.assertEqual([1, 0, 0, 1], g["GRAPH / STATE"])
        self.assertEqual([0, 0, 0, 1], g["GRAPH / CLASS"])

    def test_a_graph_exception_does_not_accept_a_failing_sequence_image(self):
        cases = {"x": mixed([("GRAPH", "DESCRIPTION", False), ("RULE", "SEQUENCE", False)])}
        tiered = {"x": {"t2": "c — decision 1365"}}
        with mock.patch.object(m, "manifest_keys", return_value={"x"}):
            self.assertEqual([], m.check_tier_exceptions(cases, tiered))
        # the case: not accepted, partial and failing
        self.assertEqual((0, 0, 1, 1), m.tier_counts(cases, tiered)["t2"])
        g = m.family_groups(cases, tiered)
        self.assertEqual([0, 1, 0, 1], g["GRAPH"])
        self.assertEqual([0, 0, 0, 1], g["RULE"])
        # with only the graph image failing the case is accepted
        only_graph = {"x": mixed([("GRAPH", "DESCRIPTION", False), ("RULE", "SEQUENCE", True)])}
        self.assertEqual((0, 1, 0, 0), m.tier_counts(only_graph, tiered)["t2"])

    def test_the_ratchet_holds_family_rows(self):
        base = {"x": mixed([("RULE", "SEQUENCE", True), ("RULE", "SEQUENCE", False)]),
                "y": mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", False)])}
        self.assertEqual([], m.family_ratchet(base, base))
        # y's graph image drops: the case failed T2 already, the family row catches it
        worse = dict(base, y=mixed([("GRAPH", "CLASS", False), ("RULE", "SEQUENCE", False)]))
        problems = m.family_ratchet(base, worse)
        self.assertIn("T2 family GRAPH: 0 units pass, 1 in the baseline", problems)
        self.assertIn("T2 family GRAPH / CLASS: 0 units pass, 1 in the baseline", problems)



class Decision1374Grammar(unittest.TestCase):
    """Decision 1374 F4, F5: malformed tier entries are errors in both tools, references resolve inside docs/, the
    partial flag is one flag read by both tools."""

    def parse(self, text):
        return ParseExceptions.parse(self, text)

    def assert_error(self, text, needle):
        fl, tiered, errors = self.parse(text)
        self.assertEqual((set(), {}), (fl, tiered), text)
        self.assertTrue(any(needle in e for e in errors), (text, errors))
        self.assertEqual({}, self.viewer(text), text)

    def viewer(self, text):
        sys.path.insert(0, os.path.join(m.ROOT, "tools", "review"))
        import build
        return build.parse_exceptions(text)

    def test_an_en_dash_before_a_tier_is_an_error_not_a_waiver(self):
        self.assert_error("- `a/x.puml` \u2013 T2: cause \u2014 decision 1365\n", "malformed tier list")
        self.assert_error("- `a/x.puml` \u2013 t2: cause \u2014 decision 1365\n", "malformed tier list")

    def test_adjacent_paths_before_a_tier_are_an_error(self):
        self.assert_error("- `a/x.puml` `a/y.puml` \u2014 T2: cause \u2014 decision 1365\n", "malformed tier list")

    def test_the_viewer_takes_the_shared_path_list(self):
        text = "- `a/x.puml` \u2014 out of scope (`@startsalt`, `!include x/y`)\n"
        fl, _, errors = self.parse(text)
        self.assertEqual(([], {"a/x.puml"}), (errors, fl))
        self.assertEqual(["a/x.puml"], sorted(self.viewer(text)))
        # a backticked word that is no path is no file in either tool
        text = "- `a/x.puml`, `word` \u2014 out of scope\n"
        self.assertEqual({"a/x.puml"}, self.parse(text)[0])
        self.assertEqual(["a/x.puml"], sorted(self.viewer(text)))

    def test_docs_references_stay_inside_docs(self):
        self.assert_error("- `a/x.puml` \u2014 T2: cause \u2014 docs/../pom.xml\n", "docs")
        self.assert_error("- `a/x.puml` \u2014 T2: cause \u2014 docs/spec/../../pom.xml\n", "docs")
        with tempfile.TemporaryDirectory() as d:
            outside = os.path.join(d, "outside.md")
            with open(outside, "w", encoding="utf-8") as fh:
                fh.write("# 1 x\n")
            docs = os.path.join(d, "docs")
            os.makedirs(os.path.join(docs, "spec"))
            os.symlink(outside, os.path.join(docs, "spec", "link.md"))
            e = m.parse_entry("- `a/x.puml` \u2014 T2: cause \u2014 docs/spec/link.md\n", docs)
            self.assertEqual("error", e[0], e)

    def test_section_numbers_are_whole_and_lists_are_kept_together(self):
        self.assert_error("- `a/x.puml` \u2014 T2: cause \u2014 docs/spec/scale.md section .\n", "not a reference")
        for refs in ("docs/spec/scale.md section 2", "docs/spec/scale.md sections 2, 3",
                     "docs/spec/scale.md sections 2 and 3", "docs/spec/scale.md sections 2, 3.1 and 4",
                     "decision 1365, docs/spec/scale.md sections 2, 3", "docs/spec/scale.md sections 2, 3, decision 1365"):
            text = "- `a/x.puml` \u2014 T2: cause \u2014 %s\n" % refs
            _, tiered, errors = self.parse(text)
            self.assertEqual(([], {"t2"}), (errors, set(tiered.get("a/x.puml", {}))), refs)
            self.assertEqual([2], self.viewer(text)["a/x.puml"][0]["t"], refs)
        self.assert_error("- `a/x.puml` \u2014 T2: cause \u2014 docs/spec/scale.md sections 2, 99\n", "no section 99")

    def test_a_partial_marker_in_the_references_is_an_error_in_both_tools(self):
        self.assert_error("- `HL7/a/b.plantuml` \u2014 T2: label placement differs \u2014 decision 1348 "
                          "(partial: also fails for edge order)\n", "partial marker")

    def test_both_tools_read_one_partial_flag(self):
        text = ("- `a/p.puml` \u2014 T2: order (partial: also fails for labels) \u2014 decision 1365\n"
                "- `a/f.puml` \u2014 T2: order \u2014 decision 1365 (round 3A)\n")
        _, tiered, errors = self.parse(text)
        self.assertEqual([], errors)
        cases = {"a/p.puml": case(t2=False), "a/f.puml": case(t2=False)}
        self.assertEqual((0, 1, 1, 1), m.tier_counts(cases, tiered)["t2"])
        g = m.family_groups(cases, tiered)
        self.assertEqual([0, 1, 1, 2], g["GRAPH"])
        v = self.viewer(text)
        self.assertEqual((True, False), (bool(v["a/p.puml"][0].get("p")), bool(v["a/f.puml"][0].get("p"))))
        self.assertEqual((True, False), (tiered["a/p.puml"]["t2"].partial, tiered["a/f.puml"]["t2"].partial))


class Decision1374Ratchet(unittest.TestCase):
    """Decision 1374 F7: the family ratchet compares images, not only row totals."""

    def test_an_image_that_drops_inside_a_failing_file_is_caught(self):
        base = {"x": mixed([("RULE", "SEQUENCE", True), ("RULE", "SEQUENCE", False)])}
        new = {"x": mixed([("RULE", "SEQUENCE", False), ("RULE", "SEQUENCE", False)])}
        problems = m.family_ratchet(base, new)
        self.assertTrue(any("x" in p and "image 0" in p and "RULE / SEQUENCE" in p for p in problems), problems)

    def test_one_file_improving_does_not_hide_another_regressing(self):
        base = {"x": mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", True)]),
                "y": mixed([("GRAPH", "CLASS", False), ("RULE", "SEQUENCE", True)])}
        new = {"x": mixed([("GRAPH", "CLASS", False), ("RULE", "SEQUENCE", True)]),
               "y": mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", True)])}
        problems = m.family_ratchet(base, new)
        self.assertTrue(any(p.startswith("T2 image") and "x" in p and "image 0" in p for p in problems), problems)
        self.assertFalse(any("y" in p.split(":")[0] for p in problems if p.startswith("T2 image")), problems)

    def test_a_changed_image_count_is_left_to_the_row_check(self):
        base = {"x": mixed([("RULE", "SEQUENCE", True), ("RULE", "SEQUENCE", True)])}
        new = {"x": mixed([("RULE", "SEQUENCE", True)])}
        self.assertFalse(any(p.startswith("T2 image") for p in m.family_ratchet(base, new)))

    def test_t3_images_are_compared_too(self):
        base = {"x": mixed([("RULE", "SEQUENCE", True), ("RULE", "SEQUENCE", True)])}
        new = {"x": mixed([("RULE", "SEQUENCE", True), ("RULE", "SEQUENCE", True)])}
        new["x"]["perImage"][1]["t3"] = False
        new["x"]["t3"] = False
        self.assertTrue(any(p.startswith("T3 image") and "image 1" in p for p in m.family_ratchet(base, new)))

class FinalReviewImageRatchet(unittest.TestCase):
    def test_a_named_image_drop_still_counts_when_an_image_is_added(self):
        base = mixed([("GRAPH", "CLASS", True), ("GRAPH", "CLASS", False)])
        base["perImage"][1]["t3"] = base["t3"] = False
        new = mixed([("GRAPH", "CLASS", False), ("GRAPH", "CLASS", False), ("GRAPH", "CLASS", True)])
        new["perImage"][0]["t3"] = new["perImage"][1]["t3"] = new["t3"] = False
        problems = m.family_ratchet({"x": base}, {"x": new})
        for tier in ("T2", "T3"):
            self.assertTrue(any(tier + " image regression" in p and "0.svg" in p for p in problems), problems)

    def test_reordering_named_images_is_not_a_regression(self):
        base = mixed([("GRAPH", "CLASS", True), ("GRAPH", "CLASS", False)])
        new = dict(base, perImage=list(reversed(base["perImage"])))
        self.assertEqual([], m.family_ratchet({"x": base}, {"x": new}))

    def test_inventory_reports_added_and_removed_names_even_when_the_count_is_equal(self):
        base = mixed([("GRAPH", "CLASS", True), ("GRAPH", "CLASS", True)])
        new = dict(base, perImage=[base["perImage"][0], dict(base["perImage"][1], name="replacement.svg")])
        self.assertEqual((["x: baseline image removed: 1.svg"], ["x: image added: replacement.svg"]),
                         m.image_inventory_changes({"x": base}, {"x": new}))

    def test_legacy_unnamed_records_are_matched_by_position(self):
        base = mixed([("GRAPH", "CLASS", True), ("GRAPH", "CLASS", False)])
        new = mixed([("GRAPH", "CLASS", False), ("GRAPH", "CLASS", False)])
        for c in (base, new):
            for image in c["perImage"]:
                del image["name"]
        self.assertTrue(any("T2 image regression" in p and "image 0" in p
                            for p in m.family_ratchet({"x": base}, {"x": new})))


class T3RatchetTolerance(unittest.TestCase):
    def test_near_miss_retains_baseline_pass_for_all_ratchets_but_is_still_a_raw_failure(self):
        base = dict(case(), name="diagram.svg", images=1, t3Status="scored", t3Score=0.9)
        new = dict(base, t3=False, t3Score=0.8999)  # within 0.001 of the stored score (decision 1428)
        old_cases, new_cases = {"x": base}, {"x": new}
        self.assertEqual([], m.case_ratchet(old_cases, new_cases))
        self.assertEqual([], m.family_ratchet(old_cases, new_cases))
        self.assertEqual([], m.check_t3_coverage(new_cases, {"x": ["diagram.svg"]}, 0.90))
        self.assertEqual(0, m.totals(new_cases)["t3"])
        self.assertEqual(0, m.family_groups(new_cases, {}, "t3")["GRAPH"][0])
        self.assertEqual([{"key": "x", "oldScore": 0.9, "newScore": 0.8999}],
                         list(m.retained_near_misses(old_cases, new_cases, 0.90)))

        legacy = dict(base)
        del legacy["name"]
        self.assertEqual([], m.family_ratchet({"x": legacy}, new_cases))

        for changed in (dict(new, t3Score=0.8989), dict(new, t3Score=0.8949), dict(new, t3Status="raster-error"),
                        dict(new, t0=False)):
            with self.subTest(changed=changed):
                self.assertIn("x dropped T3", m.case_ratchet(old_cases, {"x": changed}))
                self.assertTrue(any(p.startswith("T3 image") for p in m.family_ratchet(old_cases, {"x": changed})))
                self.assertTrue(any(p.startswith("T3 family") for p in m.family_ratchet(old_cases, {"x": changed})))

    def test_the_band_is_a_fixed_thousandth_and_agrees_with_the_java_scorecard(self):
        # decision 1428; the same fixture drives ScorecardAndCliTest.theNearMissBandIsAFixedThousandthAndAgreesWithTheMerge
        fixture = os.path.join(m.ROOT, "org.hl7.fhir.uml.conformance", "src", "test", "resources",
                               "t3-near-miss-band.json")
        with open(fixture, encoding="utf-8") as fh:
            rows = json.load(fh)["cases"]
        for row in rows:
            with self.subTest(row=row):
                threshold, score = row["threshold"], row["score"]
                old = dict(case(), images=1)
                if row["stored"] is not None:
                    old.update(t3Status="scored", t3Score=row["stored"])
                new = dict(case(t3=score >= threshold), images=1, t3Status="scored", t3Score=score)
                self.assertEqual([] if row["retained"] else ["x dropped T3"],
                                 m.case_ratchet({"x": old}, {"x": new}, threshold))
        self.assertEqual(Decimal("0.001"), m.t3_band())
        self.assertEqual(0.899, m.t3_floor({}, 0.9))
        self.assertEqual(0.899, m.t3_floor({"t3Score": 0.9}, 0.9))
        self.assertEqual(0.8997, m.t3_floor({"t3Score": 0.9007}, 0.9))  # the binary difference is 0.8996999999999999
        self.assertEqual(0.89905, m.t3_floor({"t3Score": 0.90005}, 0.90005))
        # the anchor is rounded down to the stored grid: a baseline of 0.90015 anchors at 0.9001 (review of 1428)
        self.assertEqual(0.8991, m.t3_floor({"t3Score": 0.90015}, 0.9))
        self.assertEqual(0.89905, m.t3_floor({"t3Score": 0.900057}, 0.90005))
        self.assertEqual(4, m.t3_decimals(0.9))
        self.assertEqual(5, m.t3_decimals(0.90005))
        self.assertEqual(4, m.t3_decimals(1.0E-4))
        self.assertEqual(5, m.t3_decimals(1E-5))
        # the grid is capped at twelve places in both tools: extreme thresholds never raise and agree with Java
        for threshold in (1e-28, 5e-324, 0.9000000000001, 0.1234567890123456):
            with self.subTest(threshold=threshold):
                self.assertEqual(12, m.t3_decimals(threshold))
        self.assertEqual(12, m.t3_decimals(0.123456789012))
        self.assertEqual(0.999, m.t3_floor({"t3Score": 1.0}, 1e-28))
        self.assertEqual(-0.001, m.t3_floor({}, 5e-324))
        old = dict(case(), images=1, t3Status="scored", t3Score=1.0)
        new = dict(case(t3=False), images=1, t3Status="scored", t3Score=0.0)
        self.assertEqual(["x dropped T3"], m.case_ratchet({"x": old}, {"x": new}, 1e-28))

    def test_a_t3_pass_threshold_outside_zero_to_one_is_refused_as_in_java(self):
        # decision 1428: a threshold is a similarity, a finite number in (0, 1] (Tolerances.requireT3Pass in Java)
        for good in (1, 1.0, 0.9, 1e-28, 5e-324):
            with self.subTest(good=good):
                self.assertTrue(m.valid_t3_pass(good))
                self.assertEqual(good, m.require_t3_pass(good))
        for bad in (0, 0.0, -0.0, -0.5, 1.0000001, 1.5, 1e30, float("nan"), float("inf"), float("-inf"), True, "0.9",
                    None):
            with self.subTest(bad=bad):
                self.assertFalse(m.valid_t3_pass(bad))
                for call in (m.require_t3_pass, m.t3_decimals, lambda t: m.t3_floor({"t3Score": 0.95}, t)):
                    with self.assertRaisesRegex(ValueError, r"must be a finite number in \(0, 1\]"):
                        call(bad)

    def test_unnamed_singleton_and_multi_image_pairings_are_reported_as_positional(self):
        single = dict(case(), images=1, t2=False, t3Status="scored", t3Score=0.99)
        multi = mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", False)])
        multi.update(images=2, t3=False, t3Score=0.2)
        good, bad = multi["perImage"]
        good.update(t3Status="scored", t3Score=0.99)
        bad.update(t3=False, t3Status="scored", t3Score=0.2)
        match = "T3 image regression: x image 0 (matched by position), row GRAPH / CLASS"

        single_fail = dict(single, t3=False, t3Score=0.8995)
        self.assertEqual([], m.case_ratchet({"x": multi}, {"x": single_fail}))
        self.assertIn(match, m.family_ratchet({"x": multi}, {"x": single_fail}))
        multi_fail = dict(multi, perImage=[dict(good, t3=False, t3Score=0.8995), bad])
        self.assertEqual(["x dropped T3"], m.case_ratchet({"x": single}, {"x": multi_fail}))
        self.assertIn(match, m.family_ratchet({"x": single}, {"x": multi_fail}))

    def test_stored_score_floor_applies_only_below_the_raw_pass_threshold(self):
        record = dict(case(), name="diagram.svg", images=1, t3Status="scored", t3Score=0.99)
        base = {"x": record}
        for score in (0.90, 0.9047, 0.91, 0.95, 0.9889):
            with self.subTest(score=score):
                new = {"x": dict(record, t3Score=score)}
                self.assertEqual([], m.case_ratchet(base, new))
                self.assertEqual([], m.family_ratchet(base, new))
        new = {"x": dict(record, t3=False, t3Score=0.8991)}
        self.assertEqual(["x dropped T3"], m.case_ratchet(base, new))
        self.assertTrue(any(p.startswith("T3 image") for p in m.family_ratchet(base, new)))
        del new["x"]["t0"]
        self.assertEqual(["x dropped T0", "x dropped T3"], m.case_ratchet(base, new))

    def test_retained_image_near_miss_is_reported_inside_an_already_failing_file(self):
        base = mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", True)])
        base.update(t3=False, t3Score=0.2)
        before_pass, before_fail = base["perImage"]
        before_pass.update(t3Status="scored", t3Score=0.9)
        before_fail.update(t3=False, t3Status="scored", t3Score=0.2)
        new = dict(base, perImage=[dict(before_pass, t3=False, t3Score=0.8999), before_fail])
        self.assertEqual([], m.family_ratchet({"x": base}, {"x": new}))
        self.assertEqual([{"key": "x#0.svg", "oldScore": 0.9, "newScore": 0.8999}],
                         list(m.retained_near_misses({"x": base}, {"x": new}, 0.9)))

    def approval_fixture(self, old_cases):
        host = dict(dict.fromkeys(m.T3_HOST_FIELDS, "same-host"), secondsPerImage=10)
        baseline = {"oracle": {"t3Host": host}, "cases": old_cases, "totals": {},
                    "tolerances": {"t3Pass": 0.9}}
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        path = os.path.join(directory.name, "baseline.json")
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(baseline, fh)

        def run(cases, *args, rejection=None, run_host=host):
            inventory = {key: [im["name"] for im in m.image_records(record)] for key, record in cases.items()}
            union = {"t3Host": run_host, "host": platform_block("macosx-aarch64-000000000001")}
            with mock.patch.object(m, "BASELINE", path), \
                    mock.patch.object(m, "load_union", return_value=(cases, union, [])), \
                    mock.patch.object(m, "oracle_ok_files", return_value=inventory), \
                    mock.patch.object(m, "entry_lines", return_value=[]), \
                    mock.patch.object(sys, "argv", ["merge_scorecards.py", "--approve", *args]), \
                    contextlib.redirect_stdout(io.StringIO()) as out:
                with open(path, encoding="utf-8") as fh:
                    previous = json.load(fh)
                if rejection:
                    with self.assertRaises(SystemExit) as exc:
                        m.main()
                    self.assertIn(rejection, exc.exception.code)
                else:
                    m.main()
                with open(path, encoding="utf-8") as fh:
                    stored = json.load(fh)
                if rejection:
                    self.assertEqual(previous, stored)
                else:
                    self.assertIn("baseline written", out.getvalue())
                return stored, out.getvalue()

        return run

    def test_retirement_and_force_are_independent_and_retirement_is_recorded(self):
        high = dict(case(), name="diagram.svg", images=1, t3Status="scored", t3Score=0.91)
        old = {"x/drop": high, "x/near": dict(high, t3Score=0.9), "x/other": dict(high, t3Score=0.9)}
        run = self.approval_fixture(old)
        new = {key: dict(value, t3=False, t3Score=0.8999) for key, value in old.items()}
        retire = ["--retire-near-miss", "x/near"]
        _, out = run(new, *retire, rejection="ratchet fails")
        self.assertIn("FAIL x/drop dropped T3", out)
        self.assertIn("RETAINED-NEAR-MISS x/near: T3 0.9 -> 0.8999", out)
        run(new, "--force", rejection="require --retire-near-miss")
        run(new, "--force", *retire, rejection="x/other")
        run(new, "--force", "--retire-near-miss", "x/drop", rejection="keys do not match")
        stored, _ = run(new, "--force", *retire, "--retire-near-miss", "x/other")
        self.assertEqual(new, stored["cases"])
        self.assertEqual([{"key": key, "oldScore": 0.9, "newScore": 0.8999}
                          for key in ("x/near", "x/other")], stored["retiredNearMisses"])
        later, _ = run(new)
        self.assertEqual(stored, later)

    def test_successive_approvals_preserve_passes_in_cases_and_in_failing_files(self):
        single = dict(case(), name="diagram.svg", images=1, t3Status="scored", t3Score=0.99)
        multi = mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", True)])
        multi.update(images=2, t3=False, t3Score=0.2)
        good, bad = multi["perImage"]
        good.update(t3Status="scored", t3Score=0.99)
        bad.update(t3=False, t3Status="scored", t3Score=0.2)
        run = self.approval_fixture({"x/single": single, "x/multi": multi})

        def at_score(score):
            return {"x/single": dict(single, t3=score >= 0.9, t3Score=score),
                    "x/multi": dict(multi, perImage=[bad, dict(good, t3=score >= 0.9, t3Score=score)])}

        run(at_score(0.8999), rejection="ratchet fails")
        for score in (0.9893, 0.9886, 0.95, 0.9047, 0.9001):
            stored, _ = run(at_score(score))
            self.assertTrue(stored["cases"]["x/single"]["t3"])
            self.assertTrue(stored["cases"]["x/multi"]["perImage"][1]["t3"])
        # 0.001 below the stored score (decision 1428): from 0.9001 down to 0.8991, from 0.9000 down to 0.8990
        run(at_score(0.899), rejection="ratchet fails")
        stored, _ = run(at_score(0.9))
        self.assertTrue(stored["cases"]["x/single"]["t3"])
        near = at_score(0.8999)
        _, out = run(near, rejection="require --retire-near-miss")
        self.assertIn("RETAINED-NEAR-MISS x/single: T3 0.9 -> 0.8999", out)
        self.assertIn("RETAINED-NEAR-MISS x/multi#0.svg: T3 0.9 -> 0.8999", out)
        run(near, "--force", "--retire-near-miss", "x/single", rejection="x/multi#0.svg")
        run(at_score(0.8989), rejection="ratchet fails")
        stored, _ = run(near, "--retire-near-miss", "x/single", "--retire-near-miss", "x/multi#0.svg")
        self.assertFalse(stored["cases"]["x/single"]["t3"])
        self.assertFalse(stored["cases"]["x/multi"]["perImage"][1]["t3"])

    def test_host_change_skips_near_miss_retirement(self):
        before = dict(case(), name="diagram.svg", images=1, t3Status="scored", t3Score=0.9)
        run = self.approval_fixture({"x": before})
        new = {"x": dict(before, t3=False, t3Score=0.8995)}
        host = dict(dict.fromkeys(m.T3_HOST_FIELDS, "different-host"), secondsPerImage=10)
        run(new, run_host=host, rejection="--allow-t3-host-change")
        stored, out = run(new, "--allow-t3-host-change", run_host=host)
        self.assertNotIn("RETAINED-NEAR-MISS", out)
        self.assertNotIn("retiredNearMisses", stored)
        self.assertEqual(new, stored["cases"])

    def test_reordered_images_receive_tolerance_only_for_matched_passes(self):
        base = mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", True)])
        base["perImage"][1]["t3"] = base["t3"] = False
        before_pass, before_fail = base["perImage"]
        new = dict(base, perImage=[
            dict(before_fail, t3Status="scored", t3Score=0.8999, family="GRAPH", diagramType="CLASS"),
            dict(before_pass, t3=False, t3Status="scored", t3Score=0.8999)])
        problems = m.family_ratchet({"x": base}, {"x": new})
        self.assertTrue(any(p.startswith("T3 family GRAPH") for p in problems), problems)
        self.assertFalse(any(p.startswith("T3 image") for p in problems), problems)

    def test_raster_failure_on_one_image_is_not_hidden_by_the_case_minimum(self):
        base = mixed([("GRAPH", "CLASS", True), ("RULE", "SEQUENCE", True)])
        good, bad = base["perImage"]
        new = dict(base, t3=False, t3Score=0.899, perImage=[
            dict(good, t3=False, t3Status="scored", t3Score=0.899),
            dict(bad, t3=False, t3Status="raster-error")])
        self.assertIn("x dropped T3", m.case_ratchet({"x": base}, {"x": new}))


RASTER = dict(os="macOS", osVersion="1", arch="aarch64", javaVersion="21", fontListHash="first", batikVersion="1.19",
              secondsPerImage=10)


def platform_block(hid, t3=None, version="1.2026.10", fonts="oracle-fonts"):
    """A complete host block as the conformance suites write it (decisions 1397, 1421), on the raster host t3."""
    t3 = t3 or RASTER
    return {"id": hid, "os": t3["os"], "osVersion": t3["osVersion"], "arch": t3["arch"], "javaVendor": "Vendor",
            "javaVersion": t3["javaVersion"], "fontFamiliesHash": t3["fontListHash"], "fontMetrics": "jdk",
            "fontMetricsHash": "metrics", "oracleVersion": version, "oracleOs": "Darwin",
            "oracleOsDetail": "Darwin 27.2.0 (arm64)", "oracleJava": "21.0.6", "oracleFontListHash": fonts}


def run_block(hid, t3=None, version="1.2026.10", fonts="oracle-fonts"):
    return {"t3Host": dict(t3 or RASTER), "host": platform_block(hid, t3, version, fonts) if hid else None,
            "version": version, "fontListHash": fonts}


class HostRun(unittest.TestCase):
    """Runs main() against a temporary baseline, hosts folder and target, with a mocked union."""

    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)
        self.baseline = os.path.join(self.dir.name, "scorecard.json")
        self.hosts = os.path.join(self.dir.name, "hosts")
        self.target = os.path.join(self.dir.name, "target")

    def write_baseline(self, oracle, cases):
        with open(self.baseline, "w", encoding="utf-8") as fh:
            json.dump({"oracle": oracle, "cases": cases, "totals": {}, "tolerances": {"t3Pass": 0.9}}, fh)

    def main(self, cases, run, *args, problems=()):
        with mock.patch.multiple(m, BASELINE=self.baseline, HOSTS=self.hosts), \
                mock.patch.object(m, "load_union", return_value=(cases, run, list(problems))), \
                mock.patch.object(m, "oracle_ok_files", return_value={}), \
                mock.patch.object(m, "entry_lines", return_value=[]), \
                mock.patch.object(sys, "argv", ["merge_scorecards.py", "--target", self.target, *args]), \
                contextlib.redirect_stdout(io.StringIO()) as out:
            try:
                m.main()
                code = None
            except SystemExit as exc:
                code = exc.code
        return code, out.getvalue()


class InvalidBaselineThreshold(HostRun):
    def test_the_merge_refuses_a_baseline_threshold_outside_zero_to_one(self):
        # decision 1428: a FAIL line naming the file and the value, never a decimal exception
        for bad in (0, -0.5, 1.5, 1e30, "0.9", None):
            with self.subTest(bad=bad):
                with open(self.baseline, "w", encoding="utf-8") as fh:
                    json.dump({"oracle": {}, "cases": {}, "totals": {}, "tolerances": {"t3Pass": bad}}, fh)
                code, _ = self.main({}, {})
                self.assertIsInstance(code, str)
                self.assertIn("FAIL ", code)
                self.assertIn("tolerances.t3Pass must be a finite number in (0, 1]: %r" % (bad,), code)


class ForeignRasterHost(HostRun):
    """Decision 1391: on the baseline's host (same host id) a different raster host makes only T3 non-comparable."""

    def test_check_and_approval_separate_t3_drops_from_other_tiers(self):
        self.write_baseline({"t3Host": RASTER, "host": {"id": "macosx-aarch64-000000000001"}}, {"x": case()})
        run = run_block("macosx-aarch64-000000000001", dict(RASTER, fontListHash="second"))
        for args, code, phrase, t2, coverage in [
                ([], 0, "NON-COMPARABLE", True, []),
                ([], 1, "dropped T2", False, []),
                ([], 1, "missing image coverage", True, ["missing image coverage"]),
                (["--approve", "--force"], "different", "--allow-t3-host-change", True, []),
                (["--approve", "--allow-t3-host-change"], None, "baseline written", True, [])]:
            with self.subTest(args=args, t2=t2):
                got, out = self.main({"x": case(t2=t2, t3=False)}, run, *args, problems=coverage)
                if isinstance(code, str):
                    self.assertIn(code, got)
                    out += got
                else:
                    self.assertEqual(code, got, out)
                self.assertIn(phrase, out)
                self.assertIn("first", out)
                self.assertIn("second", out)


class LegacyBaselineHost(HostRun):
    """Decision 1397 (c): the committed baseline has no host id yet; on its raster host with the same oracle the run
    is on the baseline's host and every tier is ratcheted exactly as before."""

    def test_the_documented_host_is_unchanged(self):
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"},
                            {"x": dict(case(), t3Status="scored", t3Score=0.95)})
        run = run_block("macosx-aarch64-000000000001")
        code, out = self.main({"x": dict(case(), t3Status="scored", t3Score=0.95)}, run)
        self.assertEqual(0, code, out)
        self.assertNotIn("HOST:", out)
        self.assertNotIn("NON-COMPARABLE", out)
        code, out = self.main({"x": case(t2=False, t3=False)}, run)
        self.assertEqual(1, code)
        self.assertIn("FAIL x dropped T2", out)
        self.assertIn("FAIL x dropped T3", out)
        self.assertFalse(os.path.exists(self.target), "no candidate on the baseline's own host")
        self.assertFalse(os.path.exists(self.hosts))

    def test_the_documented_host_keeps_the_t3_near_miss_rules(self):
        # decisions 1403 and 1404 apply unchanged on the committed baseline's host
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"},
                            {"x": dict(case(), name="d.svg", images=1, t3Status="scored", t3Score=0.9)})
        run = run_block("macosx-aarch64-000000000001")
        near = {"x": dict(case(t3=False), name="d.svg", images=1, t3Status="scored", t3Score=0.8999)}
        code, out = self.main(near, run)
        self.assertEqual(0, code, out)
        self.assertIn("RETAINED-NEAR-MISS x: T3 0.9 -> 0.8999", out)
        self.assertNotIn("per-host", out)
        code, out = self.main(near, run, "--approve")
        self.assertIn("require --retire-near-miss for: x", code)
        code, out = self.main({"x": dict(near["x"], t3Score=0.8949)}, run)
        self.assertEqual(1, code, out)
        self.assertIn("FAIL x dropped T3", out)
        code, out = self.main(near, run, "--approve-host")
        self.assertIn("use --approve", code)

    def test_approval_on_the_documented_host_records_the_host_id(self):
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}, {"x": case()})
        code, out = self.main({"x": case()}, run_block("macosx-aarch64-000000000001"), "--approve")
        self.assertIsNone(code, out)
        with open(self.baseline, encoding="utf-8") as fh:
            written = json.load(fh)
        self.assertEqual("macosx-aarch64-000000000001", written["oracle"]["host"]["id"])
        self.assertEqual("1.2026.10", written["oracle"]["version"])

    def test_approval_records_the_full_platform_and_the_next_check_matches_by_id(self):
        # decision 1421: OS name and version, architecture, Java vendor and version, oracle version and fonts, host id
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}, {"x": case()})
        run = run_block("macosx-aarch64-000000000001")
        code, out = self.main({"x": case()}, run)
        self.assertEqual(0, code, out)
        self.assertIn("BASELINE-WITHOUT-PLATFORM", out)
        code, out = self.main({"x": case()}, run, "--approve")
        self.assertIsNone(code, out)
        with open(self.baseline, encoding="utf-8") as fh:
            written = json.load(fh)["oracle"]
        self.assertEqual(platform_block("macosx-aarch64-000000000001"), written["host"])
        for field in m.PLATFORM_FIELDS:
            self.assertTrue(written["host"][field], field)
        self.assertEqual(("1.2026.10", "oracle-fonts", RASTER), (written["version"], written["fontListHash"],
                                                                 written["t3Host"]))
        code, out = self.main({"x": case()}, run)
        self.assertEqual(0, code, out)
        self.assertNotIn("BASELINE-WITHOUT-PLATFORM", out)
        self.assertNotIn("HOST:", out)
        # with the platform recorded, the id decides: the same raster host under another id is another host
        code, out = self.main({"x": case()}, run_block("macosx-aarch64-000000000009"))
        self.assertIn("HOST: this run is on macosx-aarch64-000000000009", out)

    def test_approval_refuses_incomplete_or_user_specific_platform_information(self):
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}, {"x": case()})
        with open(self.baseline, encoding="utf-8") as fh:
            before = fh.read()
        home = os.path.expanduser("~")
        variants = {
            "osVersion": lambda h: h.pop("osVersion"),
            "javaVendor": lambda h: h.update(javaVendor=""),
            "not written by the conformance suites: userHome": lambda h: h.update(userHome="x"),
            "oracleOsDetail holds a home directory path": lambda h: h.update(oracleOsDetail="Darwin " + home),
            "javaVendor holds a home directory path": lambda h: h.update(javaVendor="/home/someone/jdk"),
        }
        for phrase, change in variants.items():
            with self.subTest(phrase=phrase):
                run = run_block("macosx-aarch64-000000000001")
                change(run["host"])
                code, _ = self.main({"x": case()}, run, "--approve")
                self.assertIn("incomplete or unsafe platform information", code)
                self.assertIn(phrase, code)
                with open(self.baseline, encoding="utf-8") as fh:
                    self.assertEqual(before, fh.read(), "nothing written")
        legacy_run = run_block("macosx-aarch64-000000000001")
        legacy_run["host"] = None
        code, _ = self.main({"x": case()}, legacy_run, "--approve")
        self.assertIn("records no platform information", code)
        # review of 1422: malformed optional metadata, nested paths and a malformed raster host are refused too
        malformed = {
            "platform field not a string: oracleOsDetail": lambda o: o["host"].update(
                oracleOsDetail={"path": "C:\\Users\\someone\\jdk"}),
            "oracleOsDetail.path holds a home directory path": lambda o: o["host"].update(
                oracleOsDetail={"path": "C:\\Users\\someone\\jdk"}),
            "oracleJava[0] holds a home directory path": lambda o: o["host"].update(oracleJava=["/home/x/jdk"]),
            "raster host field not written by the conformance suites: home": lambda o: o["t3Host"].update(
                home="x"),
            "raster host field missing or not a number: secondsPerImage": lambda o: o["t3Host"].update(
                secondsPerImage="10"),
        }
        for phrase, change in malformed.items():
            with self.subTest(phrase=phrase):
                run = run_block("macosx-aarch64-000000000001")
                change(run)
                code, _ = self.main({"x": case()}, run, "--approve")
                self.assertIn(phrase, code)
                with open(self.baseline, encoding="utf-8") as fh:
                    self.assertEqual(before, fh.read(), "nothing written")
        raster_path = run_block("macosx-aarch64-000000000001")
        raster_path["t3Host"]["osVersion"] = "~/x"
        self.assertEqual(["t3Host.osVersion holds a home directory path; not recorded"],
                         m.platform_problems(raster_path, "/Users/someone"))
        self.assertEqual([], m.platform_problems(dict(run_block("macosx-aarch64-000000000001"),
                                                      host=dict(platform_block("macosx-aarch64-000000000001"),
                                                                oracleJava=None)), "/Users/someone"),
                         "a null optional field is allowed")

    def test_user_and_machine_names_are_warnings_and_match_whole_words(self):
        oracle = {"host": platform_block("macosx-aarch64-000000000001"), "t3Host": dict(RASTER)}
        self.assertEqual([], m.platform_problems(oracle, "/Users/someone"))
        self.assertEqual([], m.platform_warnings(oracle, ["someone", "box-7", "Darwin2"]))
        oracle["t3Host"]["osVersion"] = "1 (box-7.local)"
        oracle["host"]["javaVendor"] = "Someone's build"
        self.assertEqual(["javaVendor", "t3Host.osVersion"],
                         [w.split()[2] for w in m.platform_warnings(oracle, ["box-7", "someone"])])
        self.assertEqual([], m.platform_problems(oracle, "/Users/someone"), "names alone never refuse")
        self.assertNotIn("localhost", m.user_markers())
        with mock.patch.object(m.socket, "gethostname", return_value="box-7.example.net"), \
                mock.patch.object(m.platform, "node", return_value="box-7.example.net"):
            self.assertIn("box-7", m.user_markers(), "the first label of the host name warns too")
            self.assertIn("box-7.example.net", m.user_markers())
        # a machine named like its OS warns at approval and still writes the baseline
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}, {"x": case()})
        with mock.patch.object(m, "user_markers", return_value=["macOS"]):
            code, out = self.main({"x": case()}, run_block("macosx-aarch64-000000000001"), "--approve")
        self.assertIsNone(code, out)
        self.assertIn("WARNING platform: os holds a word equal to the user or machine name", out)
        self.assertIn("baseline written", out)

    def test_a_java_vendor_change_is_another_raster_host_only_with_platform_on_both_sides(self):
        # review of 1422: same version string, another vendor -> T3 NON-COMPARABLE; a legacy baseline is unaffected
        record = dict(case(), name="d.svg", images=1, t3Status="scored", t3Score=0.95)
        dropped = {"x": dict(case(t3=False), name="d.svg", images=1, t3Status="scored", t3Score=0.5)}
        other = run_block("macosx-aarch64-000000000001")
        other["host"]["javaVendor"] = "Another vendor"
        self.write_baseline(dict(run_block("macosx-aarch64-000000000001"), host=platform_block(
            "macosx-aarch64-000000000001")), {"x": record})
        code, out = self.main(dropped, other)
        self.assertEqual(0, code, out)
        self.assertIn("NON-COMPARABLE x dropped T3", out)
        self.assertIn("  Java vendor:   baseline Vendor, run Another vendor", out)
        code, out = self.main(dropped, run_block("macosx-aarch64-000000000001"))
        self.assertIn("FAIL x dropped T3", out, "the same vendor is comparable")
        self.write_baseline({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}, {"x": record})
        code, out = self.main(dropped, other)
        self.assertIn("FAIL x dropped T3", out, "a legacy baseline records no vendor and stays comparable")
        self.assertEqual(["raster host (T3 only) differs: javaVendor: baseline Vendor, run Another vendor"],
                         m.host_differences(run_block("macosx-aarch64-000000000001"), other))

    def test_platform_field_lists_agree_with_the_java_host_identity(self):
        # review of 1422: PLATFORM_FIELDS / HOST_FIELDS / T2_DETERMINANTS here, the same lists in HostIdentity.java,
        # and T3_HOST_FIELDS in Scorecard.java
        compare = ("src", "main", "java", "org", "hl7", "fhir", "uml", "conformance", "compare")
        # HostIdentity moved to the shared test-support module with decision 1419; Scorecard stays in conformance
        java_dirs = {"HostIdentity.java": os.path.join(m.ROOT, "tools", "java-test-support", *compare),
                     "Scorecard.java": os.path.join(m.ROOT, "org.hl7.fhir.uml.conformance", *compare)}

        def java_list(file, name):
            with open(os.path.join(java_dirs[file], file), encoding="utf-8") as fh:
                text = fh.read()
            found = re.search(r"\b%s\s*=\s*List\.of\(([^)]*)\)" % name, text)
            self.assertIsNotNone(found, name)
            return tuple(re.findall(r'"([^"]*)"', found.group(1)))

        ids = java_list("HostIdentity.java", "ID_FIELDS")
        recorded = java_list("HostIdentity.java", "RECORDED_FIELDS")
        self.assertEqual(m.T2_DETERMINANTS, ids)
        self.assertEqual(set(m.PLATFORM_FIELDS), set(java_list("HostIdentity.java", "PLATFORM_FIELDS")))
        self.assertEqual(set(m.HOST_FIELDS), {"id", *ids, *recorded})
        self.assertEqual(m.T3_HOST_FIELDS, java_list("Scorecard.java", "T3_HOST_FIELDS"))
        self.assertEqual(m.LEGACY_T2_HOST_FIELDS, java_list("Scorecard.java", "LEGACY_T2_HOST_FIELDS"))

    def test_another_oracle_is_another_host(self):
        base = {"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}
        self.assertTrue(m.same_host(base, run_block("h")))
        self.assertFalse(m.same_host(base, run_block("h", fonts="linux-oracle-fonts")))
        self.assertFalse(m.same_host(base, run_block("h", version="1.2026.11")))
        self.assertFalse(m.same_host({"host": {"id": "a"}}, run_block(None)))
        self.assertTrue(m.same_host({}, {}))

    def test_an_os_or_jdk_update_keeps_the_legacy_t2_host_and_t3_stays_strict(self):
        # decision 1410: the OS, JDK and Batik versions decide the T3 raster host, not the T2 host
        base = {"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}
        updated = run_block("macosx-aarch64-000000000001", dict(RASTER, osVersion="2", javaVersion="21.0.7"))
        self.assertTrue(m.same_host(base, updated))
        self.assertTrue(m.same_host(base, run_block("h", dict(RASTER, batikVersion="1.20"))))
        self.assertFalse(m.same_host(base, run_block("h", dict(RASTER, fontListHash="other families"))))
        self.assertFalse(m.same_host(base, run_block("h", dict(RASTER, arch="amd64"))))
        builtin = dict(run_block("h"), host={"id": "h", "fontMetrics": "builtin"})
        self.assertFalse(m.same_host(base, builtin), "a built-in run is never on a JDK baseline's host")
        self.write_baseline(base, {"x": dict(case(), name="d.svg", images=1, t3Status="scored", t3Score=0.95)})
        # T2 is ratcheted after the update, T3 is not comparable on the changed raster host
        code, out = self.main({"x": dict(case(t2=False, t3=False), name="d.svg", images=1)}, updated)
        self.assertEqual(1, code, out)
        self.assertIn("FAIL x dropped T2", out)
        self.assertIn("NON-COMPARABLE x dropped T3", out)
        self.assertNotIn("FAIL x dropped T3", out)
        self.assertNotIn("HOST:", out)
        code, out = self.main({"x": dict(case(t3=False), name="d.svg", images=1)}, updated)
        self.assertEqual(0, code, out)
        self.assertIn("T3 NON-COMPARABLE", out)
        self.assertFalse(os.path.exists(self.target), "no candidate on the baseline's own T2 host")

    def test_a_metrics_change_is_another_host_and_names_its_determinants(self):
        base = {"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts",
                "host": {"id": "macosx-aarch64-000000000001", "os": "macOS", "arch": "aarch64",
                         "fontFamiliesHash": "first", "fontMetrics": "jdk", "fontMetricsHash": "m1",
                         "oracleVersion": "1.2026.10", "oracleOs": "Darwin", "oracleFontListHash": "oracle-fonts"}}
        self.write_baseline(base, {"x": case()})
        run = run_block("macosx-aarch64-000000000002", dict(RASTER, javaVersion="21.0.7"))
        run["host"] = dict(base["host"], id="macosx-aarch64-000000000002", fontMetricsHash="m2", javaVersion="21.0.7")
        code, out = self.main({"x": case(t2=False)}, run)
        self.assertEqual(0, code, out)
        self.assertIn("NO-BASELINE-FOR-HOST macosx-aarch64-000000000002", out)
        self.assertIn("  determinant differs: fontMetricsHash: baseline m1, run m2", out)
        self.assertIn("  raster host (T3 only) differs: javaVersion: baseline 21, run 21.0.7", out)
        self.assertNotIn("determinant differs: os", out)
        self.assertEqual(["determinant differs: fontMetricsHash: baseline m1, run m2",
                          "raster host (T3 only) differs: javaVersion: baseline 21, run 21.0.7"],
                         m.host_differences(base, run))
        legacy = m.host_differences({"t3Host": RASTER, "version": "1.2026.10", "fontListHash": "oracle-fonts"}, run)
        self.assertIn("determinant not recorded by the baseline: fontMetricsHash (run m2)", legacy)
        self.assertIn("determinant not recorded by the baseline: oracleOs (run Darwin)", legacy)


LINUX = "linux-amd64-0123456789ab"


class OtherHost(HostRun):
    """Decision 1397 (b): on another host T0/T1 must be identical, T2/T3 have a per-host baseline or none."""

    def setUp(self):
        super().setUp()
        self.write_baseline({"t3Host": RASTER, "host": {"id": "macosx-aarch64-000000000001"}},
                            {"x": dict(case(), t3Status="scored", t3Score=0.95), "y": case(t2=False, t3=False)})
        self.run_ = run_block(LINUX, dict(RASTER, os="Linux", arch="amd64", fontListHash="linux"))

    def test_t2_and_t3_without_a_host_baseline_are_reported_and_a_candidate_is_written(self):
        code, out = self.main({"x": case(t2=False, t3=False), "y": case(t2=True, t3=False)}, self.run_)
        self.assertEqual(0, code, out)
        self.assertIn("NO-BASELINE-FOR-HOST %s: T2 and T3 are reported, not ratcheted" % LINUX, out)
        self.assertIn("  determinant differs: os: baseline macOS, run Linux", out)
        self.assertNotIn("FAIL", out)
        candidate = os.path.join(self.target, "host-baseline-%s.json" % LINUX)
        with open(candidate, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual(LINUX, doc["oracle"]["host"]["id"])
        self.assertEqual({"t2": 1, "t3": 0}, {k: doc["totals"][k] for k in ("t2", "t3")})
        self.assertFalse(os.path.exists(self.hosts), "a check never writes the committed hosts folder")

    def test_t0_and_t1_must_be_identical_a_gain_too(self):
        code, out = self.main({"x": case(t1=False), "y": case(t2=False, t3=False)}, self.run_)
        self.assertEqual(1, code)
        self.assertIn("FAIL x: T1 fails here, passes in the committed baseline", out)
        code, out = self.main({"x": case(), "y": case(t2=False, t3=False), "z": case()}, self.run_)
        self.assertEqual(1, code)
        self.assertIn("z: not in the committed baseline", out)
        code, out = self.main({"x": case()}, self.run_)
        self.assertIn("FAIL missing from this run: y", out)

    def test_a_multi_image_t1_difference_is_reported_by_image(self):
        base = two_families()
        self.write_baseline({"host": {"id": "macosx-aarch64-000000000001"}}, {"x": base})
        changed = two_families()
        changed["perImage"][1]["t1"] = False
        code, out = self.main({"x": changed}, self.run_)
        self.assertEqual(1, code)
        self.assertIn("x#b.svg: T1 fails here, passes in the committed baseline", out)

    def test_approve_host_writes_the_per_host_baseline_and_then_ratchets_against_it(self):
        cases = {"x": case(t2=False, t3=False), "y": case(t2=True, t3=True)}
        code, out = self.main(cases, self.run_, "--approve")
        self.assertIn("--allow-t3-host-change", code)
        code, out = self.main(cases, self.run_, "--approve-host")
        self.assertIsNone(code, out)
        host_file = os.path.join(self.hosts, LINUX + ".json")
        self.assertTrue(os.path.isfile(host_file))
        code, out = self.main(cases, self.run_)
        self.assertEqual(0, code, out)
        self.assertIn("compared with", out)
        code, out = self.main({"x": case(t2=False, t3=False), "y": case(t2=False, t3=True)}, self.run_)
        self.assertEqual(1, code)
        self.assertIn("FAIL y dropped T2", out)
        code, out = self.main({"x": case(t2=False, t3=False), "y": case(t2=False, t3=True)}, self.run_,
                              "--approve-host")
        self.assertIn("--force", code)
        # a T1 difference is never approved for a host
        code, out = self.main({"x": case(t1=False, t2=False, t3=False), "y": case()}, self.run_, "--approve-host")
        self.assertIn("T0/T1 differ", code)

    def test_approve_host_records_the_full_platform_and_refuses_an_incomplete_one(self):
        cases = {"x": case(t2=False, t3=False), "y": case(t2=True, t3=True)}
        incomplete = dict(self.run_, host=dict(self.run_["host"]))
        del incomplete["host"]["javaVersion"]
        code, _ = self.main(cases, incomplete, "--approve-host")
        self.assertIn("platform field missing or empty: javaVersion", code)
        self.assertFalse(os.path.exists(self.hosts))
        code, out = self.main(cases, self.run_, "--approve-host")
        self.assertIsNone(code, out)
        with open(os.path.join(self.hosts, LINUX + ".json"), encoding="utf-8") as fh:
            self.assertEqual(self.run_["host"], json.load(fh)["oracle"]["host"])

    def test_approve_host_is_refused_on_the_baselines_own_host(self):
        run = run_block("macosx-aarch64-000000000001")
        code, out = self.main({"x": case(), "y": case(t2=False, t3=False)}, run, "--approve-host")
        self.assertIn("use --approve", code)

    def test_a_run_without_a_host_identity_cannot_be_placed(self):
        code, out = self.main({"x": case(), "y": case(t2=False, t3=False)}, run_block(None, dict(RASTER, os="Linux")))
        self.assertEqual(1, code)
        self.assertIn("records no host identity", out)

    def scored(self, score, threshold=0.9):
        return dict(case(t2=False, t3=score >= threshold), name="d.svg", images=1, t3Status="scored", t3Score=score)

    def test_the_per_host_t3_ratchet_has_the_near_miss_band_and_retirement(self):
        y = case(t2=False, t3=False)
        code, out = self.main({"x": self.scored(0.9), "y": y}, self.run_, "--approve-host")
        self.assertIsNone(code, out)
        host_file = os.path.join(self.hosts, LINUX + ".json")
        with open(self.baseline, encoding="utf-8") as fh:
            committed = fh.read()
        # within 0.001 of the stored score (decision 1428): retained, a raw failure, reported
        code, out = self.main({"x": self.scored(0.8999), "y": y}, self.run_)
        self.assertEqual(0, code, out)
        self.assertIn("RETAINED-NEAR-MISS x: T3 0.9 -> 0.8999 (per-host baseline)", out)
        # below the band: a drop against the per-host baseline
        code, out = self.main({"x": self.scored(0.8949), "y": y}, self.run_)
        self.assertEqual(1, code, out)
        self.assertIn("FAIL x dropped T3", out)
        # approval needs every retained near-miss retired, and records it in the per-host baseline only
        code, _ = self.main({"x": self.scored(0.8999), "y": y}, self.run_, "--approve-host")
        self.assertIn("require --retire-near-miss for: x", code)
        code, _ = self.main({"x": self.scored(0.8999), "y": y}, self.run_, "--approve-host",
                            "--retire-near-miss", "y")
        self.assertIn("keys do not match", code)
        code, out = self.main({"x": self.scored(0.8999), "y": y}, self.run_, "--approve-host",
                              "--retire-near-miss", "x")
        self.assertIsNone(code, out)
        with open(host_file, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual([{"key": "x", "oldScore": 0.9, "newScore": 0.8999}], doc["retiredNearMisses"])
        self.assertFalse(doc["cases"]["x"]["t3"])
        with open(self.baseline, encoding="utf-8") as fh:
            self.assertEqual(committed, fh.read(), "--approve-host never writes the committed baseline")
        # a later candidate keeps the retirement record
        code, out = self.main({"x": self.scored(0.8999), "y": y}, self.run_)
        with open(os.path.join(self.target, "host-baseline-%s.json" % LINUX), encoding="utf-8") as fh:
            self.assertEqual(doc["retiredNearMisses"], json.load(fh)["retiredNearMisses"])

    def test_a_per_host_baseline_with_another_t3_threshold_is_rejected(self):
        os.makedirs(self.hosts)
        with open(os.path.join(self.hosts, LINUX + ".json"), "w", encoding="utf-8") as fh:
            json.dump({"oracle": dict(self.run_), "tolerances": {"t3Pass": 0.85},
                       "cases": {"x": self.scored(0.86, 0.85)}}, fh)
        code, out = self.main({"x": self.scored(0.86), "y": case(t2=False, t3=False)}, self.run_)
        self.assertEqual(1, code, out)
        self.assertIn("%s.json: T3 pass threshold differs from baseline" % LINUX, out)

    def test_a_threshold_mismatch_with_a_per_host_baseline_is_a_finding_not_a_crash(self):
        # decision 1410 (the Java ratchet crashed on this combination): committed 0.91, run and per-host 0.90
        target = self.target
        os.makedirs(target)
        raster = dict(RASTER, os="Linux", arch="amd64", fontListHash="linux")
        card = {"oracle": dict(self.run_, t3Host=raster), "tolerances": {"t3Pass": 0.90},
                "cases": {"x": case(), "y": case(t2=False, t3=False)}}
        with open(os.path.join(target, "scorecard-corpus.json"), "w", encoding="utf-8") as fh:
            json.dump(card, fh)
        os.makedirs(self.hosts)
        with open(os.path.join(self.hosts, LINUX + ".json"), "w", encoding="utf-8") as fh:
            json.dump(dict(card, oracle=dict(self.run_, t3Host=raster)), fh)
        with open(self.baseline, encoding="utf-8") as fh:
            committed = json.load(fh)
        for primary, per_host, expected in [(0.91, 0.90, "corpus: T3 pass threshold differs from baseline"),
                                            (0.90, 0.91, "%s.json: T3 pass threshold differs from baseline" % LINUX)]:
            with self.subTest(primary=primary, per_host=per_host):
                with open(self.baseline, "w", encoding="utf-8") as fh:
                    json.dump(dict(committed, tolerances={"t3Pass": primary}), fh)
                with open(os.path.join(self.hosts, LINUX + ".json"), "w", encoding="utf-8") as fh:
                    json.dump(dict(card, oracle=dict(self.run_, t3Host=raster), tolerances={"t3Pass": per_host}), fh)
                with mock.patch.multiple(m, BASELINE=self.baseline, HOSTS=self.hosts), \
                        mock.patch.object(m, "oracle_ok_files", return_value={}), \
                        mock.patch.object(m, "entry_lines", return_value=[]), \
                        mock.patch.object(sys, "argv", ["merge_scorecards.py", "--target", target]), \
                        contextlib.redirect_stdout(io.StringIO()) as out:
                    with self.assertRaises(SystemExit) as exit_:
                        m.main()
                self.assertEqual(1, exit_.exception.code, out.getvalue())
                self.assertTrue(any(line.startswith("FAIL ") and line.endswith(expected)
                                    for line in out.getvalue().splitlines()), out.getvalue())

    def test_a_built_in_run_is_a_diagnostic_never_ratcheted_or_approved(self):
        # decisions 1396 and 1397: --target .../built-in-font-metrics checks coverage only
        builtin = dict(self.run_, host={"id": "macosx-aarch64-00000000000b", "fontMetrics": "builtin"})
        cases = {"x": case(t1=False, t2=False, t3=False), "y": case(t2=False, t3=False)}
        code, out = self.main(cases, builtin)
        self.assertEqual(0, code, out)
        self.assertIn("FONT METRICS: builtin", out)
        self.assertNotIn("FAIL", out)
        self.assertFalse(os.path.exists(self.target), "no candidate per-host baseline")
        code, out = self.main(cases, builtin, problems=["missing image coverage"])
        self.assertEqual(1, code)
        for flag in ("--approve", "--approve-host"):
            code, _ = self.main(cases, builtin, flag)
            self.assertIn("never approved", code)
        self.assertFalse(os.path.exists(self.hosts))

    def test_retire_near_miss_needs_an_approval(self):
        with contextlib.redirect_stderr(io.StringIO()) as err:
            code, _ = self.main({}, self.run_, "--retire-near-miss", "x")
        self.assertEqual(2, code)
        self.assertIn("requires --approve or --approve-host", err.getvalue())

    def test_t2_exceptions_are_informational_on_another_host(self):
        info = []
        with mock.patch.object(m, "manifest_keys", return_value={"a"}):
            problems = m.check_tier_exceptions({"a": case()}, {"a": {"t2": "c", "t1": "c"}}, info)
        self.assertEqual(["stale exception: a passes T1"], problems)
        self.assertEqual(["stale exception: a passes T2"], info)


class UnionHost(unittest.TestCase):
    def test_load_union_refuses_duplicate_json_keys(self):
        with tempfile.TemporaryDirectory() as target:
            suite = Path(target, "scorecard-corpus.json")
            suite.write_text('{"cases": {"r/a.puml": null, "r/a.puml": {}}}', encoding="utf-8")
            with self.assertRaises(SystemExit) as refusal:
                m.load_union(target, 0.9)
            self.assertIn("could not load JSON from %s" % suite, str(refusal.exception))
            self.assertIn("duplicate JSON key 'r/a.puml'", str(refusal.exception))

    def write(self, d, name, host, version="1.2026.10"):
        card = {"oracle": {"t3Host": RASTER, "host": host, "version": version, "fontListHash": "f"},
                "tolerances": {"t3Pass": 0.9}, "cases": {name: case()}}
        with open(os.path.join(d, "scorecard-corpus-%s.json" % name), "w", encoding="utf-8") as fh:
            json.dump(card, fh)

    def test_suites_must_agree_on_the_host_identity(self):
        with tempfile.TemporaryDirectory() as d:
            self.write(d, "a", {"id": LINUX})
            self.write(d, "b", {"id": LINUX})
            cases, run, errors = m.load_union(d, 0.9)
            self.assertEqual(([], LINUX, "1.2026.10"), (errors, run["host"]["id"], run["version"]))
            self.assertEqual(RASTER, run["t3Host"])
            self.write(d, "c", {"id": "linux-amd64-ffffffffffff"})
            _, _, errors = m.load_union(d, 0.9)
            self.assertTrue(any("host identity differs" in e for e in errors), errors)

    def test_union_target_is_a_literal_directory(self):
        names = [("bundle [Windows]", "bundle W")]
        if os.name != "nt":
            names += [("star *", "star sibling"), ("question ?", "question x")]
        with tempfile.TemporaryDirectory() as root:
            for name, sibling_name in names:
                target = Path(root, name)
                target.mkdir()
                self.write(target, "wanted", {"id": LINUX})
                for with_sibling in (False, True):
                    if with_sibling:
                        sibling = Path(root, sibling_name)
                        sibling.mkdir()
                        self.write(sibling, "unwanted", {"id": "wrong-host"})
                    with self.subTest(name=name, with_sibling=with_sibling):
                        cases, run, errors = m.load_union(target, 0.9)
                        self.assertEqual(({"wanted"}, LINUX, []), (set(cases), run["host"]["id"], errors))

    def test_host_ids_that_are_no_safe_file_names_have_no_host_baseline(self):
        self.assertIsNone(m.host_baseline_path("../../x"))
        self.assertIsNone(m.host_baseline_path(None))
        self.assertTrue(m.host_baseline_path(LINUX).endswith(LINUX + ".json"))


class BuiltInFontMetricsReport(unittest.TestCase):
    """The opt-in built-in font metrics corpus run (decision 1396) writes its scorecards to a subdirectory of the
    target, which the merge never reads: it is a diagnostic, never compared with the JDK-mode baseline."""

    def card(self, cases):
        host = {k: "x" for k in m.T3_HOST_FIELDS}
        host["secondsPerImage"] = 1
        return {"oracle": {"t3Host": host}, "tolerances": {"t3Pass": 0.9}, "cases": cases, "totals": {}}

    def test_the_built_in_subdirectory_is_ignored(self):
        with tempfile.TemporaryDirectory() as target:
            with open(os.path.join(target, "scorecard-corpus-class.json"), "w", encoding="utf-8") as f:
                json.dump(self.card({"r/a.puml": case()}), f)
            sub = os.path.join(target, "built-in-font-metrics")
            os.makedirs(sub)
            with open(os.path.join(sub, "scorecard-corpus-class.json"), "w", encoding="utf-8") as f:
                json.dump(self.card({"r/a.puml": case(t2=False), "r/b.puml": case()}), f)
            cases, host, errors = m.load_union(target, 0.9)
            self.assertEqual(errors, [])
            self.assertEqual(sorted(cases), ["r/a.puml"])
            self.assertTrue(cases["r/a.puml"]["t2"])

    def test_deep_json_in_each_merge_input_exits_with_a_diagnostic(self):
        with tempfile.TemporaryDirectory() as scratch:
            root = Path(scratch)
            script = root / "tools" / "corpus" / "merge_scorecards.py"
            script.parent.mkdir(parents=True)
            shutil.copyfile(m.__file__, script)
            shutil.copyfile(Path(m.__file__).with_name("corpus_common.py"), script.with_name("corpus_common.py"))
            corpus = root / "testdata" / "corpus"
            baseline = corpus / "baseline" / "scorecard.json"
            per_host = baseline.parent / "hosts" / ("%s.json" % LINUX)
            per_host.parent.mkdir(parents=True)
            (corpus / "manifest.csv").write_text("repo,path,duplicate_of\nr,a.puml,\n", encoding="utf-8")
            oracle = corpus / "official" / "r" / "a.puml" / "oracle.json"
            oracle.parent.mkdir(parents=True)
            oracle.write_text('{"status": "ok", "images": []}', encoding="utf-8")
            suite = root / "run" / "scorecard-corpus.json"
            suite.parent.mkdir()
            card = self.card({"r/a.puml": case()})
            card["oracle"]["host"] = {"id": "macosx-aarch64-000000000001"}
            baseline.write_text(json.dumps(card), encoding="utf-8")
            card["oracle"]["host"]["id"] = LINUX
            for path in (suite, per_host):
                path.write_text(json.dumps(card), encoding="utf-8")
            for path in (baseline, suite, per_host, oracle):
                with self.subTest(path=path):
                    original = path.read_bytes()
                    path.write_text('{"cases":' + "[" * 200_000 + "0" + "]" * 200_000 + "}", encoding="utf-8")
                    cli = subprocess.run([sys.executable, str(script), "--target", str(suite.parent)],
                                         capture_output=True, text=True)
                    path.write_bytes(original)
                    self.assertEqual(1, cli.returncode, cli.stdout + cli.stderr)
                    self.assertIn("could not load JSON from %s" % path, cli.stderr)
                    self.assertNotIn("Traceback", cli.stderr)

    def test_builtin_diagnostic_prints_under_cp932(self):
        with tempfile.TemporaryDirectory() as target:
            card = self.card({"r/a.puml": case()})
            card["oracle"]["host"] = {"id": "test-id", "fontMetrics": "builtin"}
            with open(os.path.join(target, "scorecard-corpus-class.json"), "w", encoding="utf-8") as fh:
                json.dump(card, fh)
            # This approval exits after the diagnostic and before any baseline writes.
            cli = subprocess.run([sys.executable, m.__file__, "--target", target, "--approve-host"],
                                 capture_output=True, encoding="cp932",
                                 env={**os.environ, "PYTHONIOENCODING": "cp932:strict"})
        self.assertEqual(1, cli.returncode, cli.stdout + cli.stderr)
        self.assertIn("FONT METRICS: builtin", cli.stdout)
        self.assertIn("never approved", cli.stderr)

    def test_ascii_stdout_escapes_labels_and_candidate_precedes_announcement(self):
        with tempfile.TemporaryDirectory() as scratch:
            root = Path(scratch)
            script = root / "tools" / "corpus" / "merge_scorecards.py"
            script.parent.mkdir(parents=True)
            shutil.copyfile(m.__file__, script)
            shutil.copyfile(Path(m.__file__).with_name("corpus_common.py"), script.with_name("corpus_common.py"))
            corpus = root / "testdata" / "corpus"
            baseline = corpus / "baseline"
            baseline.mkdir(parents=True)
            (baseline / "exceptions.md").touch()
            (corpus / "manifest.csv").write_text("repo,path,duplicate_of\n", encoding="utf-8")
            key = "r/hôte.puml"
            card = self.card({key: case()})
            card["oracle"]["host"] = {"id": "macosx-aarch64-000000000001", "os": "macOS"}
            (baseline / "scorecard.json").write_text(json.dumps(card), encoding="utf-8")
            target = root / "hôte"
            target.mkdir()
            card["oracle"]["host"] = {"id": LINUX, "os": "hôte"}
            (target / "scorecard-corpus.json").write_text(json.dumps(card), encoding="utf-8")
            candidate = target / ("host-baseline-%s.json" % LINUX)
            hook = """
import builtins, json, runpy, sys
from pathlib import Path
sys.argv = sys.argv[1:]
sys.path.insert(0, str(Path(sys.argv[0]).parent))
candidate = Path(sys.argv.pop())
original_print = builtins.print
def checked_print(*args, **kwargs):
    if args and args[0].startswith("candidate per-host baseline written:"):
        report = json.loads(candidate.read_text(encoding="utf-8"))
        assert "r/hôte.puml" in report["cases"]
    original_print(*args, **kwargs)
builtins.print = checked_print
runpy.run_path(sys.argv[0], run_name="__main__")
"""
            cli = subprocess.run([sys.executable, "-c", hook, str(script), "--target", str(target), str(candidate)],
                                 capture_output=True, encoding="ascii",
                                 env={**os.environ, "PYTHONIOENCODING": "ascii:strict"})
            self.assertEqual(0, cli.returncode, cli.stdout + cli.stderr)
            self.assertIn("NO-BASELINE-FOR-HOST", cli.stdout)
            self.assertIn("determinant differs: os: baseline macOS, run " + r"h\xf4te", cli.stdout)
            self.assertIn("candidate per-host baseline written:", cli.stdout)
            self.assertIn(key, json.loads(candidate.read_text(encoding="utf-8"))["cases"])

    def test_union_threshold_binding_agrees_with_the_java_scorecard_fixtures(self):
        fixture = os.path.join(m.ROOT, "org.hl7.fhir.uml.conformance", "src", "test", "resources",
                               "t3-threshold-scorecards.json")
        with open(fixture, encoding="utf-8") as f:
            data = json.load(f)
        card = data["scorecard"]
        thresholds = data["tolerances"]
        result = card["cases"]["a"]
        run_score = result["t3Score"]
        with tempfile.TemporaryDirectory() as target:
            for name, tolerances in thresholds.items():
                with self.subTest(name=name):
                    card["tolerances"] = tolerances
                    result["t3Score"] = data["baselineScore"] if name == "default" else run_score
                    with open(os.path.join(target, "scorecard-corpus-class.json"), "w", encoding="utf-8") as f:
                        json.dump(card, f)
                    _, _, errors = m.load_union(target, thresholds["default"]["t3Pass"])
                    expected = {"default": [], "lower": ["corpus-class: T3 pass threshold differs from baseline"]}.get(
                        name, ["corpus-class: tolerances.t3Pass must be a finite number in (0, 1]: %r"
                               % (tolerances.get("t3Pass"),)])
                    self.assertEqual(expected, errors)
                    if name == "lower":
                        self.assertEqual([], m.load_union(target, tolerances["t3Pass"])[2])

if __name__ == "__main__":
    unittest.main()
