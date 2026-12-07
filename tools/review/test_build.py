"""Unit tests for the review viewer's exception parser, filter modes and sample-list parsing.

    cd tools/review && python3 -m unittest

Python 3, standard library only. The JavaScript filter rule in viewer.html is also run under `node` when it is
on the path (the test is skipped otherwise).
"""

import json
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

import build

HERE = Path(__file__).parent

SAMPLE = """# Corpus exceptions

## Oracle renders it, we do not

- `a/b/salt.plantuml` — a Salt diagram
  (`@startsalt`), out of scope.

## T1

- `r/p/notes.plantuml` — T1: generated note ids — decision 1348
- `r/p/date.plantuml` — T1, T2: `%date()` output differs — decision 1346
- `r/p/slash.plantuml` — T0/T3: both tiers — decision 1353
- `r/p/plain.plantuml` - reason with hyphen separator
- `r/p/one.plantuml`, `r/p/two.plantuml` — T2: shared cause — decision 1365
- URL includes (`!include https://x`), scored as errors: `u/one.plantuml`,
  `u/two.plantuml` (the second line continues the entry)
- `r/p/notes.plantuml` — T3: a second entry for the same file — decision 1348

Prose paragraph with `r/p/not-an-entry.plantuml` is ignored.
"""


class ParseExceptions(unittest.TestCase):
    def setUp(self):
        self.ex = build.parse_exceptions(SAMPLE)

    def test_file_level_entry_has_no_tiers_and_joins_continuation_lines(self):
        e = self.ex["a/b/salt.plantuml"]
        self.assertEqual(len(e), 1)
        self.assertEqual(e[0]["t"], [])
        self.assertIn("a Salt diagram", e[0]["r"])
        self.assertIn("out of scope", e[0]["r"])

    def test_tier_prefix(self):
        self.assertEqual(self.ex["r/p/notes.plantuml"][0], {"t": [1], "r": "generated note ids — decision 1348"})
        self.assertEqual(self.ex["r/p/date.plantuml"][0]["t"], [1, 2])
        self.assertEqual(self.ex["r/p/slash.plantuml"][0]["t"], [0, 3])
        self.assertEqual(self.ex["r/p/date.plantuml"][0]["r"], "`%date()` output differs — decision 1346")

    def test_hyphen_separator(self):
        self.assertEqual(self.ex["r/p/plain.plantuml"][0], {"t": [], "r": "reason with hyphen separator"})

    def test_several_paths_cannot_share_a_per_tier_entry(self):
        # decision 1369 S4: one file per per-tier entry; a tiered entry that fails the grammar excuses nothing
        self.assertNotIn("r/p/one.plantuml", self.ex)
        self.assertNotIn("r/p/two.plantuml", self.ex)

    def test_prose_entry_applies_to_every_named_file(self):
        for f in ("u/one.plantuml", "u/two.plantuml"):
            self.assertEqual(self.ex[f][0]["t"], [])
            self.assertIn("URL includes", self.ex[f][0]["r"])
            self.assertIn("continues the entry", self.ex[f][0]["r"])

    def test_same_file_twice_keeps_both(self):
        self.assertEqual([e["t"] for e in self.ex["r/p/notes.plantuml"]], [[1], [3]])

    def test_non_entry_paragraphs_are_ignored(self):
        self.assertNotIn("r/p/not-an-entry.plantuml", self.ex)

    def test_long_reason_is_cut(self):
        e = build.parse_exceptions("- `x/y` — " + "w " * 500)["x/y"][0]
        self.assertLessEqual(len(e["r"]), build.MAX_REASON)

    def test_real_exceptions_file_parses(self):
        ex = build.load_exceptions()
        self.assertIsInstance(ex, dict)
        for entries in ex.values():
            for e in entries:
                self.assertTrue(all(t in (0, 1, 2, 3) for t in e["t"]))


def item(fail=(), exc=()):
    return {"fail": list(fail), "exc": [{"t": [], "r": "x"} for _ in exc]}


ITEMS = [item(), item(fail=[1]), item(exc=[1]), item(fail=[2], exc=[1])]


class Select(unittest.TestCase):
    def pick(self, mode):
        return [ITEMS.index(i) for i in build.select(ITEMS, mode)]

    def test_modes(self):
        self.assertEqual(self.pick("all"), [0, 1, 2, 3])
        self.assertEqual(self.pick("failing"), [1, 3])
        self.assertEqual(self.pick("exceptions"), [2, 3])
        self.assertEqual(self.pick("either"), [1, 2, 3])

    def test_failing_tiers(self):
        self.assertEqual(build.failing_tiers({"t0": True, "t1": False, "t2": None, "t3": False}), [1, 3])
        self.assertEqual(build.failing_tiers(None), [])
        self.assertEqual(build.failing_tiers({"t0": True}), [])

    @unittest.skipUnless(shutil.which("node"), "node not on the path")
    def test_viewer_rule_matches_python(self):
        html = (HERE / "viewer.html").read_text(encoding="utf-8")
        block = re.search(r"// <filter-logic>.*?\n(.*?)// </filter-logic>", html, re.S).group(1)
        script = block + "\nconst items = %s;\nconsole.log(JSON.stringify(MODES.map(m => items.map(i => filterMode(i, m)))));" % json.dumps(ITEMS)
        out = subprocess.run(["node", "-e", script], capture_output=True, text=True, check=True).stdout
        got = json.loads(out)
        self.assertEqual(len(got), len(build.FILTER_MODES))
        for m, row in zip(build.FILTER_MODES, got):
            self.assertEqual([i for i, v in enumerate(row) if v], [ITEMS.index(i) for i in build.select(ITEMS, m)], m)


class SampleList(unittest.TestCase):
    def test_parse_list(self):
        refs = build.parse_list("# comment\n\n./testdata/a/case.puml\r\n  r/p/f.plantuml#x.svg \n# \ntestdata/a/case.puml\nr\\p\\g.plantuml\n")
        self.assertEqual(refs, ["testdata/a/case.puml", "r/p/f.plantuml#x.svg", "r/p/g.plantuml"])

    def test_list_keys(self):
        self.assertEqual(build.list_keys("testdata/a/case.puml#x.svg"), {"testdata/a/case.puml#x.svg", "testdata/a/case.puml"})

    def test_builder_keeps_only_listed_pairs(self):
        b = build.Builder(build.ROOT, wanted=["testdata/corpus/src/r/p/one.plantuml", "r/p/two.plantuml#b.svg"])
        for cid, img in (("r/p/one.plantuml", "a.svg"), ("r/p/one.plantuml", "b.svg"), ("r/p/two.plantuml", "a.svg"),
                         ("r/p/two.plantuml", "b.svg"), ("r/p/three.plantuml", "a.svg")):
            b.add("corpus", cid, build.TESTDATA / "corpus" / "src" / cid, img, None, None, {"t1": False}, [])
        self.assertEqual([(i["id"], i["image"]) for i in b.items],
                         [("r/p/one.plantuml", "a.svg"), ("r/p/one.plantuml", "b.svg"), ("r/p/two.plantuml", "b.svg")])
        self.assertEqual(b.items[0]["fail"], [1])

    def test_builder_attaches_exceptions_to_corpus_only(self):
        ex = {"r/p/one.plantuml": [{"t": [1], "r": "why"}]}
        b = build.Builder(build.ROOT, exceptions=ex)
        src = build.TESTDATA / "corpus" / "src" / "r/p/one.plantuml"
        b.add("corpus", "r/p/one.plantuml", src, "a.svg", None, None, None, [])
        b.add("features", "r/p/one.plantuml", src, "a.svg", None, None, None, [])
        self.assertEqual(b.items[0]["exc"], ex["r/p/one.plantuml"])
        self.assertEqual(b.items[1]["exc"], [])


class Decision1368(unittest.TestCase):
    def test_partial_marker(self):
        ex = build.parse_exceptions("- `r/p/d.plantuml` — T1: date (partial: also fails for font sizes) — decision 1346\n"
                                    "- `r/p/e.plantuml` — T1: date — decision 1346\n")
        self.assertTrue(ex["r/p/d.plantuml"][0].get("p"))
        self.assertNotIn("p", ex["r/p/e.plantuml"][0])

    def test_a_case_without_images_is_an_item_and_is_failing(self):
        b = build.Builder(build.ROOT)
        b.add("corpus", "r/p/err.plantuml", build.TESTDATA / "corpus" / "src" / "r/p/err.plantuml", "", None, None,
              {"t0": False, "t1": False, "t2": False, "t3": False}, [])
        self.assertEqual(1, len(b.items))
        self.assertEqual("testdata/corpus/src/r/p/err.plantuml", b.items[0]["ref"])
        self.assertEqual([b.items[0]], build.select(b.items, "failing"))

    def test_each_image_takes_its_own_tiers(self):
        rec = {"t0": True, "t1": True, "t2": False, "t3": True, "family": "GRAPH", "perImage": [
            {"name": "a.svg", "family": "GRAPH", "diagramType": "DESCRIPTION", "t1": True, "t2": True, "t3": True},
            {"name": "b.svg", "family": "RULE", "diagramType": "SEQUENCE", "t1": True, "t2": False, "t3": True}]}
        b = build.Builder(build.ROOT)
        src = build.TESTDATA / "corpus" / "src" / "r/p/two.plantuml"
        b.add("corpus", "r/p/two.plantuml", src, "a.svg", None, None, rec, [])
        b.add("corpus", "r/p/two.plantuml", src, "b.svg", None, None, rec, [])
        self.assertEqual([[], [2]], [i["fail"] for i in b.items])
        self.assertEqual(["DESCRIPTION", "SEQUENCE"], [i["type"] for i in b.items])



class Decision1374(unittest.TestCase):
    def test_a_t2_exception_marks_only_graph_images(self):
        """F6: a case with a failing class image and a failing sequence image: the graph T2 exception labels the class
        image, the sequence image is a plain failure."""
        rec = {"t0": True, "t1": True, "t2": False, "t3": True, "family": "GRAPH", "perImage": [
            {"name": "a.svg", "family": "GRAPH", "diagramType": "CLASS", "t1": True, "t2": False, "t3": True},
            {"name": "b.svg", "family": "RULE", "diagramType": "SEQUENCE", "t1": True, "t2": False, "t3": True}]}
        ex = {"r/p/two.plantuml": [{"t": [2], "r": "order \u2014 decision 1365"},
                                   {"t": [1, 2], "r": "both \u2014 decision 1365"},
                                   {"t": [], "r": "file-level"}]}
        b = build.Builder(build.ROOT, exceptions=ex)
        src = build.TESTDATA / "corpus" / "src" / "r/p/two.plantuml"
        b.add("corpus", "r/p/two.plantuml", src, "a.svg", None, None, rec, [])
        b.add("corpus", "r/p/two.plantuml", src, "b.svg", None, None, rec, [])
        graph, rule = b.items
        self.assertEqual([[2], [1, 2], []], [e["t"] for e in graph["exc"]])
        self.assertEqual([[1], []], [e["t"] for e in rule["exc"]])
        self.assertFalse(any(2 in e["t"] for e in rule["exc"]))

class OwnerPagesTest(unittest.TestCase):
    def test_direction_annotation_uses_the_image_and_keeps_its_exception(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp)
            cid = "test/repo/graph.puml"
            src = build.TESTDATA / "corpus" / "src" / cid
            svg = out / "graph.svg"
            direction = {"axis": "LR", "source": "inferred", "t2UnderAlternative": True}
            exc = {cid: [{"t": [2], "r": "order inside a rank"}]}
            builder = build.Builder(out, [cid], exc, build.review_page("# Review page: direction"))
            card = {"perImage": [{"name": "graph.svg", "family": "GRAPH", "t2": False},
                                 {"name": "seq.svg", "family": "RULE", "t2": False}],
                    "review": {"graph.svg": {"direction": direction}}}
            builder.add("corpus", cid, src, "seq.svg", svg, svg, card, [])
            builder.add("corpus", cid, src, "graph.svg", svg, svg, card, [])
            self.assertEqual(len(builder.items), 1)
            self.assertEqual(builder.items[0]["direction"], direction)
            self.assertEqual(builder.items[0]["exc"], exc[cid])
            self.assertEqual(builder.hit, {cid})
            with self.assertRaisesRegex(ValueError, "missing direction diagnostics"):
                builder.add("corpus", cid, src, "graph.svg", svg, svg, {"family": "GRAPH"}, [])

    def test_scale_annotation_uses_each_svg_and_i10_diagnostics(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp)
            cid = "hl7ch/ch-vacd/input/images-source/concept-mappings.plantuml"
            src = build.TESTDATA / "corpus" / "src" / cid
            for name, size, font in (("official", 800, 10.707), ("ours", 730, 14)):
                (out / name).write_text(
                    f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}px" height="400px" '
                    f'viewBox="0 0 {size} 400"><text font-size="{font}">A</text></svg>', encoding="utf-8")
            builder = build.Builder(out, [cid], review="scale")
            tier = {"t1": False, "review": {"graph.svg": {
                "layoutUnitOfficial": 0.765, "layoutUnitOurs": 1, "layoutUnitBasis": "stroke ratio",
                "t1Issues": ["text missing"],
            }}}
            builder.add("corpus", cid, src, "graph.svg", out / "official", out / "ours", tier, [])
            diag = builder.items[0]["scale"]
            self.assertEqual(diag["form"], "capped width fit")
            self.assertEqual(diag["oracle"]["fontSizes"], [10.707])
            self.assertEqual(diag["ours"]["viewBox"], "0 0 730 400")
            self.assertEqual(diag["layoutUnitBasis"], "stroke ratio")
            self.assertEqual(builder.items[0]["fail"], [1])

            layout_case = next(iter(build.SCALE_LAYOUT_CASES))
            layout = build.Builder(out, [layout_case], review="scale")
            layout.add("corpus", layout_case, src, "sample.svg", out / "official", out / "ours",
                       {"t1": True, "t3": False}, [])
            annotation = layout.items[0]["scale"]
            self.assertTrue(annotation["layoutReview"])
            self.assertIn("State2 straddles its right edge", annotation["diagnosis"])
            self.assertEqual(layout.items[0]["fail"], [3])


if __name__ == "__main__":
    unittest.main()
