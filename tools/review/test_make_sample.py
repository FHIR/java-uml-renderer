#!/usr/bin/env python3
"""Tests of make_sample.py on synthetic data (no corpus, no oracle). Run: cd tools/review && python3 -m unittest"""
import unittest

import make_sample as ms


def case(dtype, family="GRAPH", fail=()):
    c = {"diagramType": dtype, "family": family, "rendered": True}
    for t in ms.TIERS:
        c[t] = t not in fail
    return c


def corpus():
    """40 class files over 8 repositories (6 failing T2, 3 of them excepted, 1 failing T1), 20 object, 5 state."""
    cases, survey, exc = {}, {}, {}
    for i in range(40):
        cid = "org%d/repo/f%02d.puml" % (i % 8, i)
        fail = ("t2",) if i < 6 else ("t1",) if i == 6 else ()
        cases[cid], survey[cid] = case("CLASS", fail=fail), "class"
        if i < 3:
            exc[cid] = [{"t": [2], "r": "order inside a rank — decision 1365"}]
    for i in range(20):
        cid = "obj%d/repo/o%02d.puml" % (i % 3, i)
        cases[cid], survey[cid] = case("CLASS"), "object"
    for i in range(5):
        cid = "st/repo/s%d.puml" % i
        cases[cid], survey[cid] = case("STATE", fail=("t2",) if i == 0 else ()), "state"
    cases["seq/repo/a.puml"] = case("SEQUENCE", family="RULE", fail=("t2",))
    cases["act/repo/b.puml"] = case("ACTIVITY", family="RULE", fail=("t1", "t2"))
    return cases, survey, exc


def refs(text):
    return [line for line in text.splitlines() if line and not line.startswith("#")]


class PickTest(unittest.TestCase):
    def setUp(self):
        self.cases, self.survey, self.exc = corpus()
        self.pool = ms.pools(self.cases, self.survey)["class"]

    def test_size_and_no_duplicates(self):
        got = ms.pick(self.pool, self.cases, self.exc, 30)
        self.assertEqual(len(got), 30)
        self.assertEqual(len(set(got)), 30)

    def test_failing_quota_is_a_third_and_exceptions_lead(self):
        got = ms.pick(self.pool, self.cases, self.exc, 15)
        failing = [c for c in got if ms.failing(self.cases[c])]
        self.assertEqual(len(failing), 5)
        self.assertIn(got[0], self.exc)
        self.assertNotIn(got[1], self.exc)  # alternates with failing files that have no exception
        self.assertEqual(got[:5], failing)

    def test_whole_pool_when_n_exceeds_it(self):
        pool = ms.pools(self.cases, self.survey)["state"]
        got = ms.pick(pool, self.cases, self.exc, 99)
        self.assertEqual(sorted(got), sorted(pool))
        self.assertEqual(got[0], "st/repo/s0.puml")  # the failing one first

    def test_spread_over_repositories(self):
        ok = [c for c in self.pool if not ms.failing(self.cases[c])]
        first8 = ms.spread(ok)[:8]
        self.assertEqual(len({ms.repo_of(c) for c in first8}), 8)

    def test_deterministic_and_seeded(self):
        a = ms.pick(self.pool, self.cases, self.exc, 20)
        self.assertEqual(a, ms.pick(list(reversed(self.pool)), self.cases, self.exc, 20))
        self.assertNotEqual(a, ms.pick(self.pool, self.cases, self.exc, 20, seed="other"))


class ListsTest(unittest.TestCase):
    def setUp(self):
        self.lists = ms.build_lists(*corpus())

    def test_names(self):
        self.assertEqual(sorted(self.lists), ["exceptions.txt", "m1-failing-t2.txt", "m2-failing-t1.txt",
                                              "m2-failing-t2.txt", "m3-sample.txt", "m4-sample.txt"])

    def test_m3_m4_composition(self):
        self.assertEqual(len(refs(self.lists["m3-sample.txt"])), 30 + 15)
        self.assertEqual(len(refs(self.lists["m4-sample.txt"])), 5)  # no description files here, all 5 states

    def test_references_are_viewer_source_paths(self):
        for name, text in self.lists.items():
            for r in refs(text):
                self.assertTrue(r.startswith("testdata/corpus/src/"), (name, r))

    def test_exceptions_and_failing_lists(self):
        self.assertEqual(len(refs(self.lists["exceptions.txt"])), 3)
        self.assertEqual(refs(self.lists["m1-failing-t2.txt"]), ["testdata/corpus/src/seq/repo/a.puml"])
        self.assertEqual(refs(self.lists["m2-failing-t1.txt"]), ["testdata/corpus/src/act/repo/b.puml"])

    def test_lists_parse_as_viewer_lists(self):
        import build
        for text in self.lists.values():
            self.assertEqual(build.parse_list(text), refs(text))

    def test_reproducible(self):
        self.assertEqual(self.lists, ms.build_lists(*corpus()))



class OwnerListsTest(unittest.TestCase):
    def test_inferred_change_declared_change_and_same_rank_appear_once(self):
        cases = {cid: case("ACTIVITY", family="RULE", fail=("t1",)) for cid in ms.SCALE_CASES}
        cases.update({cid: case("STATE", family="RULE", fail=("t3",)) for cid in ms.SCALE_LAYOUT_CASES})
        cases["o/r/gain.puml"] = self.graph(False, True, "inferred", "LR", 1)
        cases["o/r/loss.puml"] = self.graph(True, False, "inferred", "LR", 0)
        cases["o/r/declared.puml"] = self.graph(True, False, "declared", "LR", 0)
        cases["o/r/rank.puml"] = self.graph(False, False, "inferred", "TB", 2)
        cases["o/r/pass.puml"] = self.graph(True, True, "inferred", "TB", 0)
        exc = {"o/r/rank.puml": [{"t": [2], "r": "order inside a rank"}]}
        lists = ms.owner_lists(cases, cases, exc)
        text = lists["direction.txt"]
        self.assertIn("Opposite axis: 3 changes. Undeclared means TB: 1 gains, 1 losses.", text)
        self.assertIn("Same-rank failures under the scored axis: 2.", text)
        self.assertIn("rank.puml: fails T2, exception T2", text)
        self.assertEqual(refs(text), [ms.ref("o/r/" + name) for name in
                                     ("declared.puml", "gain.puml", "loss.puml", "rank.puml")])
        scale = lists["scale.txt"]
        self.assertEqual(refs(scale), [ms.ref(cid) for cid in (*ms.SCALE_CASES, *ms.SCALE_LAYOUT_CASES)])
        self.assertIn("Layout and T3 review", scale)
        self.assertIn("State2 straddles its right edge", scale)
        self.assertIn("# sample.plantuml: fails T3", scale)
        with self.assertRaisesRegex(ValueError, "missing graph direction diagnostics"):
            cases["o/r/pass.puml"].pop("review")
            ms.owner_lists(cases, cases, exc)

    def test_direction_is_aggregated_over_graph_images(self):
        graph = self.graph(False, True, "inferred", "LR", 1)
        graph["perImage"] = [
            {"name": "graph.svg", "family": "GRAPH", "t2": False},
            {"name": "sequence.svg", "family": "RULE", "t2": False},
        ]
        self.assertEqual(ms.direction_outcomes(graph), (False, True, True, True))

    @staticmethod
    def graph(used, alternate, source, axis, rank):
        c = case("CLASS", fail=() if used else ("t2",))
        c["review"] = {"graph.svg": {"direction": {
            "t2UnderUsedAxis": used, "t2UnderAlternative": alternate, "source": source, "axis": axis,
            "sameRankViolations": rank,
        }}}
        return c


class Decision1368(unittest.TestCase):
    def test_a_sequence_image_of_a_description_file_is_in_m1(self):
        cases, survey, exc = corpus()
        c = case("DESCRIPTION", fail=("t2",))
        c["perImage"] = [{"name": "a.svg", "family": "GRAPH", "diagramType": "DESCRIPTION", "t1": True, "t2": True, "t3": True},
                         {"name": "b.svg", "family": "RULE", "diagramType": "SEQUENCE", "t1": True, "t2": False, "t3": True}]
        cases["mix/repo/two.puml"], survey["mix/repo/two.puml"] = c, "component"
        lists = ms.build_lists(cases, survey, exc)
        self.assertIn("testdata/corpus/src/mix/repo/two.puml", refs(lists["m1-failing-t2.txt"]))
        self.assertIn("mix/repo/two.puml", ms.pools(cases, survey)["component"])

    def test_the_component_pool_is_the_survey_component_files(self):
        cases, survey, exc = corpus()
        cases["d/r/comp.puml"], survey["d/r/comp.puml"] = case("DESCRIPTION"), "component"
        cases["d/r/uc.puml"], survey["d/r/uc.puml"] = case("DESCRIPTION"), "usecase"
        self.assertEqual(["d/r/comp.puml"], ms.pools(cases, survey)["component"])

    def test_exceptions_list_each_file_once_and_unscored_file_level_entries(self):
        cases, survey, exc = corpus()
        first = sorted(exc)[0]
        exc[first] = exc[first] + [{"t": [1], "r": "date (partial: also fails for fonts) — decision 1346", "p": True}]
        survey["salt/repo/s.puml"] = "salt"
        exc["salt/repo/s.puml"] = [{"t": [], "r": "a Salt diagram"}]
        exc["@startsalt"] = [{"t": [], "r": "not a file"}]
        text = ms.build_lists(cases, survey, exc)["exceptions.txt"]
        r = refs(text)
        self.assertEqual(len(r), len(set(r)))
        self.assertEqual(4, len(r))
        self.assertIn("testdata/corpus/src/salt/repo/s.puml", r)
        self.assertIn("(partial: T1)", text)

    def test_out_removes_only_files_it_wrote(self):
        import tempfile
        from pathlib import Path
        with tempfile.TemporaryDirectory() as d:
            out = Path(d)
            (out / "notes.txt").write_text("my own notes\n", encoding="utf-8")
            (out / "old-list.txt").write_text(ms.HEADER[0] + "\nx\n", encoding="utf-8")
            (out / "m3-sample.txt").write_text(ms.HEADER[0] + "\n", encoding="utf-8")
            self.assertEqual(["old-list.txt"], ms.stale_lists(out, {"m3-sample.txt": ""}))
            self.assertEqual([], ms.stale_lists(out / "missing", {}))


if __name__ == "__main__":
    unittest.main()
