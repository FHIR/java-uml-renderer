#!/usr/bin/env python3
"""Tests of the exceptions.md grammar and checks in merge_scorecards.py (stdlib unittest, no corpus needed).

    python3 tools/corpus/test_merge_scorecards.py
"""
import contextlib
import io
import json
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
        new = dict(base, t3=False, t3Score=0.895)
        old_cases, new_cases = {"x": base}, {"x": new}
        self.assertEqual([], m.case_ratchet(old_cases, new_cases))
        self.assertEqual([], m.family_ratchet(old_cases, new_cases))
        self.assertEqual([], m.check_t3_coverage(new_cases, {"x": ["diagram.svg"]}, 0.90))
        self.assertEqual(0, m.totals(new_cases)["t3"])
        self.assertEqual(0, m.family_groups(new_cases, {}, "t3")["GRAPH"][0])
        self.assertEqual([{"key": "x", "oldScore": 0.9, "newScore": 0.895}],
                         list(m.retained_near_misses(old_cases, new_cases, 0.90)))

        legacy = dict(base)
        del legacy["name"]
        self.assertEqual([], m.family_ratchet({"x": legacy}, new_cases))

        for changed in (dict(new, t3Score=0.8949), dict(new, t3Status="raster-error"), dict(new, t0=False)):
            with self.subTest(changed=changed):
                self.assertIn("x dropped T3", m.case_ratchet(old_cases, {"x": changed}))
                self.assertTrue(any(p.startswith("T3 image") for p in m.family_ratchet(old_cases, {"x": changed})))
                self.assertTrue(any(p.startswith("T3 family") for p in m.family_ratchet(old_cases, {"x": changed})))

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
        host = dict.fromkeys(m.T3_HOST_FIELDS, "same-host")
        baseline = {"oracle": {"t3Host": host}, "cases": old_cases, "totals": {},
                    "tolerances": {"t3Pass": 0.9}}
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        path = os.path.join(directory.name, "baseline.json")
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(baseline, fh)

        def run(cases, *args, rejection=None, run_host=host):
            inventory = {key: [im["name"] for im in m.image_records(record)] for key, record in cases.items()}
            with mock.patch.object(m, "BASELINE", path), \
                    mock.patch.object(m, "load_union", return_value=(cases, run_host, [])), \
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

        run(at_score(0.8991), rejection="ratchet fails")
        for score in (0.9893, 0.9886, 0.95, 0.9047, 0.9001):
            stored, _ = run(at_score(score))
            self.assertTrue(stored["cases"]["x/single"]["t3"])
            self.assertTrue(stored["cases"]["x/multi"]["perImage"][1]["t3"])
        near = at_score(0.8951)
        _, out = run(near, rejection="require --retire-near-miss")
        self.assertIn("RETAINED-NEAR-MISS x/single: T3 0.9001 -> 0.8951", out)
        self.assertIn("RETAINED-NEAR-MISS x/multi#0.svg: T3 0.9001 -> 0.8951", out)
        run(near, "--force", "--retire-near-miss", "x/single", rejection="x/multi#0.svg")
        run(at_score(0.895), rejection="ratchet fails")
        stored, _ = run(near, "--retire-near-miss", "x/single", "--retire-near-miss", "x/multi#0.svg")
        self.assertFalse(stored["cases"]["x/single"]["t3"])
        self.assertFalse(stored["cases"]["x/multi"]["perImage"][1]["t3"])

    def test_host_change_skips_near_miss_retirement(self):
        before = dict(case(), name="diagram.svg", images=1, t3Status="scored", t3Score=0.9)
        run = self.approval_fixture({"x": before})
        new = {"x": dict(before, t3=False, t3Score=0.8995)}
        host = dict.fromkeys(m.T3_HOST_FIELDS, "different-host")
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
            dict(before_fail, t3Status="scored", t3Score=0.899, family="GRAPH", diagramType="CLASS"),
            dict(before_pass, t3=False, t3Status="scored", t3Score=0.899)])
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


class ForeignRasterHost(unittest.TestCase):
    def test_check_and_approval_separate_t3_drops_from_other_tiers(self):
        host = dict(os="macOS", osVersion="1", arch="aarch64", javaVersion="21",
                    fontListHash="first", batikVersion="1.19", secondsPerImage=10)
        old = {"oracle": {"t3Host": host}, "cases": {"x": case()}, "totals": {},
               "tolerances": {"t3Pass": 0.9}}
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, "baseline.json")
            with open(path, "w", encoding="utf-8") as fh:
                json.dump(old, fh)
            run_host = dict(host, fontListHash="second")
            cases = {"x": case(t3=False)}
            for args, code, phrase, t2, coverage in [
                    ([], 0, "NON-COMPARABLE", True, []),
                    ([], 1, "dropped T2", False, []),
                    ([], 1, "missing image coverage", True, ["missing image coverage"]),
                    (["--approve", "--force"], "different", "--allow-t3-host-change", True, []),
                    (["--approve", "--allow-t3-host-change"], None, "baseline written", True, [])]:
                cases["x"]["t2"] = t2
                with mock.patch.multiple(m, BASELINE=path), \
                        mock.patch.object(m, "load_union", return_value=(cases, run_host, coverage.copy())), \
                        mock.patch.object(m, "oracle_ok_files", return_value={}), \
                        mock.patch.object(m, "entry_lines", return_value=[]), \
                        mock.patch.object(sys, "argv", ["merge_scorecards.py", *args]), \
                        contextlib.redirect_stdout(io.StringIO()) as out:
                    if code is None:
                        m.main()
                    else:
                        with self.assertRaises(SystemExit) as exc:
                            m.main()
                        if isinstance(code, int):
                            self.assertEqual(code, exc.exception.code)
                        else:
                            self.assertIn(code, exc.exception.code)
                            print(exc.exception.code)
                    self.assertIn(phrase, out.getvalue())
                    self.assertIn("first", out.getvalue())
                    self.assertIn("second", out.getvalue())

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
                    expected = [] if name == "default" else ["corpus-class: T3 pass threshold differs from baseline"]
                    self.assertEqual(expected, errors)
                    if name == "lower":
                        self.assertEqual([], m.load_union(target, tolerances["t3Pass"])[2])

if __name__ == "__main__":
    unittest.main()
