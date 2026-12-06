#!/usr/bin/env python3
"""Tests of the font-metrics sidecar writer (font_metrics.py) and its use by the runner (stdlib unittest). They never
run PlantUML or Java: the probe is a small Python script speaking the probe's protocol.

    python3 tools/oracle/test_font_metrics.py
"""
import hashlib
import importlib.machinery
import importlib.util
import json
import re
import os
import shutil
import sys
import tempfile
import textwrap
import time
import unittest
from unittest import mock

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import font_metrics as fm  # noqa: E402
import oracle_common as oc  # noqa: E402


def load_runner():
    loader = importlib.machinery.SourceFileLoader("oracle_run", os.path.join(HERE, "run"))
    spec = importlib.util.spec_from_loader("oracle_run", loader)
    assert spec is not None
    module = importlib.util.module_from_spec(spec)
    loader.exec_module(module)
    return module


# Answers like FontMetricsProbe: width FAKE_WIDTH (7) px per character, fixed vertical metrics per size, the SVG's
# textLength as written and, for a run with a line break, the width without line breaks. A font-size that is not a
# number is an unreadable font.
# File name prefixes: `fail-` is refused, `broken-` is unreadable XML, `list-` gets a JSON array, `slow-` never gets
# an answer. FAKE_PROBE_WRONG_SHA reports another digest, FAKE_OS_VERSION another recorded OS version,
# FAKE_METRICS another fontMetricsHash.
FAKE_PROBE = textwrap.dedent(r'''
    import hashlib, json, os, re, sys, time
    print(json.dumps({"ready": True, "protocol": 2}), flush=True)
    for line in sys.stdin:
        req = json.loads(line)
        data = open(req["svg"], "rb").read()
        sha = hashlib.sha256(data).hexdigest()
        base = os.path.basename(req["svg"])
        host = {"id": "fakeos-arch-000000000000", "os": "FakeOS", "arch": "arch", "fontFamiliesHash": "families",
                "fontMetrics": "jdk", "fontMetricsHash": os.environ.get("FAKE_METRICS", "metrics"),
                "awtFontMetricsHash": "awt", "osVersion": os.environ.get("FAKE_OS_VERSION", "1"),
                "oracleFontListHash": req["oracle"]["font_list_hash"]}
        if os.environ.get("FAKE_PROBE_WRONG_SHA"):
            sha = "0" * 64
        if base.startswith("slow-"):
            time.sleep(60)
        if base.startswith("list-"):
            print(json.dumps(["not", "an", "object"]), flush=True)
            continue
        if base.startswith("broken-"):
            print(json.dumps({"ok": True, "sha256": sha, "host": host, "runs": None,
                              "unreadable": "cannot parse SVG"}), flush=True)
            continue
        if base.startswith("fail-"):
            print(json.dumps({"ok": False, "error": "cannot parse SVG"}), flush=True)
            continue
        if sha != req["sha256"] and not os.environ.get("FAKE_PROBE_WRONG_SHA"):
            print(json.dumps({"ok": False, "error": "SHA-256 mismatch"}), flush=True)
            continue
        runs = []
        for attrs, text in re.findall(r"<text([^>]*)>([^<]*)</text>", data.decode("utf-8")):
            size = re.search(r'font-size="([^"]*)"', attrs)
            tl = re.search(r'textLength="([^"]*)"', attrs)
            tl = tl.group(1) if tl else None
            try:
                s = float(size.group(1)) if size else 13.0
            except ValueError:
                runs.append([text, None, None, None, None, None, None, None, tl, None])
                continue
            w = float(os.environ.get("FAKE_WIDTH", "7"))
            joined = re.sub("[\n\r\u000b\u000c\u0085\u2028\u2029]", "", text)
            runs.append([text, "sans-serif", s, False, False, w * len(text), s * 1.25, s * 0.75, tl,
                         w * len(joined) if joined != text else None])
        print(json.dumps({"ok": True, "sha256": sha, "host": host, "runs": runs}), flush=True)
''')

SVG_A = '<svg><text font-size="14" textLength="35.004">Alice</text><text font-size="12">Bob</text></svg>'
SVG_B = '<svg><text font-size="14">Carol</text></svg>'
FONTS = "f" * 64
REFERENCES = [{"id": "ref", "os": "FakeOS", "arch": "arch", "fontMetrics": "jdk", "fontFamiliesHash": "families",
               "fontMetricsHash": "metrics", "oracleFontListHash": "x," + FONTS}]


def check(m, host):
    return fm.check_reference(m, host, REFERENCES)


def sha(data):
    return hashlib.sha256(data.encode("utf-8")).hexdigest()


class Base(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp(prefix="font-metrics-test-")
        self.addCleanup(shutil.rmtree, self.tmp)
        self.script = os.path.join(self.tmp, "fake_probe.py")
        with open(self.script, "w", encoding="utf-8") as f:
            f.write(FAKE_PROBE)
        self.probe = self.new_probe()
        self.official = os.path.join(self.tmp, "case", "official")
        os.makedirs(self.official)

    def new_probe(self, timeout=fm.PROBE_TIMEOUT, **env):
        with mock.patch.dict(os.environ, env):
            probe = fm.Probe([sys.executable, self.script], timeout=timeout)
        self.addCleanup(probe.close)
        return probe

    def store(self, images, status="ok", meta_sha=None, fonts: "str | None" = FONTS):
        """Writes official output as the runner does; returns oracle.json's content."""
        listed = []
        for name, svg in images.items():
            with open(os.path.join(self.official, name), "w", encoding="utf-8", newline="\n") as f:
                f.write(svg)
            listed.append({"name": name, "bytes": len(svg), "sha256": (meta_sha or {}).get(name, sha(svg))})
        meta = {"artifact": "plantuml", "version": "1.2026.1", "os": "Darwin 27.2.0 (arm64)", "java": "21.0.6",
                "font_list_hash": fonts, "status": status, "images": listed, "errors": []}
        with open(os.path.join(self.official, "oracle.json"), "w", encoding="utf-8") as f:
            json.dump(meta, f, indent=2)
        return meta

    def snapshot(self):
        """Every file of the folder with its bytes."""
        out = {}
        for fn in sorted(os.listdir(self.official)):
            with open(os.path.join(self.official, fn), "rb") as f:
                out[fn] = f.read()
        return out

    def without_sidecar(self):
        return {k: v for k, v in self.snapshot().items() if k != fm.FILE_NAME}

    def sidecar(self):
        with open(os.path.join(self.official, fm.FILE_NAME), encoding="utf-8") as f:
            return json.load(f)

    def write_raw_sidecar(self, text):
        with open(os.path.join(self.official, fm.FILE_NAME), "w", encoding="utf-8") as f:
            f.write(text)


class Writer(Base):
    def test_writes_runs_bound_to_digests_and_only_adds_the_sidecar(self):
        meta = self.store({"a.svg": SVG_A, "b.svg": SVG_B})
        before = self.snapshot()
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED, host_check=check))
        self.assertEqual(before, self.without_sidecar(), "SVGs and oracle.json untouched, only the sidecar added")
        doc = self.sidecar()
        self.assertEqual((1, "font-metrics-sidecar", "remeasured", "jdk", "px"),
                         (doc["schema"], doc["format"], doc["provenance"], doc["measurer"], doc["units"]))
        self.assertEqual({"version": "1.2026.1", "os": "Darwin 27.2.0 (arm64)", "java": "21.0.6",
                          "font_list_hash": FONTS}, doc["oracle"])
        self.assertEqual("awt", doc["host"]["awtFontMetricsHash"])
        self.assertEqual({"textLength": {"tolerance": 0.01, "runs": 3, "checked": 1, "agreed": 1, "multiLine": 0,
                                         "emFraction": 0, "noTextLength": 2}}, doc["checks"])
        self.assertEqual([{"family": "sans-serif", "size": 14.0, "bold": False, "italic": False,
                           "lineHeight": 17.5, "ascent": 10.5},
                          {"family": "sans-serif", "size": 12.0, "bold": False, "italic": False,
                           "lineHeight": 15.0, "ascent": 9.0}], doc["fonts"])
        self.assertEqual([{"name": "a.svg", "sha256": sha(SVG_A), "runs": [["Alice", 0, 35.0], ["Bob", 1, 21.0]]},
                          {"name": "b.svg", "sha256": sha(SVG_B), "runs": [["Carol", 0, 35.0]]}], doc["images"])
        self.assertFalse([f for f in os.listdir(self.official) if f.endswith(".tmp")], "no temporary file is left")

    def test_the_text_is_deterministic_with_one_run_per_line(self):
        meta = self.store({"a.svg": SVG_A})
        fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        with open(os.path.join(self.official, fm.FILE_NAME), encoding="utf-8") as f:
            text = f.read()
        self.assertIn('\n      ["Alice", 0, 35.0],\n', text)
        self.assertEqual(text, fm.dumps(json.loads(text)))

    def refused(self, svg, pattern):
        meta = self.store({"a.svg": svg})
        with self.assertRaisesRegex(fm.Refused, pattern, msg=svg):
            fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)), svg)

    def test_a_width_that_disagrees_with_text_length_refuses_the_folder(self):
        self.refused(SVG_A.replace("35.004", "35.02"), r"textLength is 35.02 \(tolerance 0.01 px\)")

    def test_every_present_text_length_must_be_a_non_negative_number(self):
        for value in ("", " ", "wide", "-35", "35px", "3.5e1", "nan", "inf", "35.0.0"):
            self.refused(SVG_A.replace("35.004", value), "textLength %s is not a non-negative number"
                         % re.escape(repr(value)))
        meta = self.store({"a.svg": SVG_A.replace("35.004", "35.")})
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED))

    def test_a_run_whose_font_cannot_be_read_is_refused_with_or_without_text_length(self):
        for svg in ('<svg><text font-size="huge" textLength="900">odd</text></svg>',
                    '<svg><text font-size="huge">odd</text></svg>'):
            self.refused(svg, "font cannot be read from the SVG")

    def test_a_multi_line_run_is_checked_without_its_line_breaks(self):
        svg = '<svg><text font-size="14" textLength="%s">multi\nline</text></svg>'
        meta = self.store({"a.svg": svg % "63.004"})        # 9 characters without the break
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED))
        self.assertEqual({"tolerance": 0.01, "runs": 1, "checked": 1, "agreed": 1, "multiLine": 1, "emFraction": 0,
                          "noTextLength": 0}, self.sidecar()["checks"]["textLength"])
        self.assertEqual([["multi\nline", 0, 70.0]], self.sidecar()["images"][0]["runs"])   # the run's own width
        os.remove(os.path.join(self.official, fm.FILE_NAME))
        self.refused(svg % "70", r"without its line breaks as 63.0 px, the SVG's textLength is 70 ")
        self.refused(svg % "not-a-length", "is not a non-negative number")
        self.refused(svg % "", "is not a non-negative number")

    def test_a_run_of_only_en_em_and_thin_spaces_is_checked_within_a_per_character_bound(self):
        spaces = " " * 10                               # 70 px here; bound 10 x 0.01 px
        svg = '<svg><text font-size="13" textLength="%s">' + spaces + '</text></svg>'
        meta = self.store({"a.svg": svg % "70.09"})
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED))
        self.assertEqual(1, self.sidecar()["checks"]["textLength"]["emFraction"])
        os.remove(os.path.join(self.official, fm.FILE_NAME))
        self.refused(svg % "70.2", r"tolerance 0.1 px")
        self.refused(svg % "900", r"tolerance 0.1 px")
        self.refused(svg % "x", "is not a non-negative number")
        # a thin space inside other text gets the plain tolerance
        self.refused('<svg><text font-size="13" textLength="21.05">a b</text></svg>', r"tolerance 0.01 px")
        self.assertEqual("emFraction", fm.text_length_kind("   "))
        self.assertEqual("multiLine", fm.text_length_kind("a b"))
        self.assertIsNone(fm.text_length_kind(""))
        self.assertIsNone(fm.text_length_kind("a b"))

    def test_an_svg_with_another_digest_than_oracle_json_is_refused_and_nothing_is_written(self):
        meta = self.store({"a.svg": SVG_A}, meta_sha={"a.svg": "1" * 64})
        before = self.snapshot()
        with self.assertRaisesRegex(fm.Refused, "not the 1111"):
            fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED, host_check=check)
        self.assertEqual(before, self.snapshot())

    def test_a_missing_or_unlisted_svg_is_refused(self):
        meta = self.store({"a.svg": SVG_A})
        os.remove(os.path.join(self.official, "a.svg"))
        with self.assertRaisesRegex(fm.Refused, "missing"):
            fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        meta = self.store({"a.svg": SVG_A})
        with open(os.path.join(self.official, "stray.svg"), "w") as f:
            f.write(SVG_B)
        with self.assertRaisesRegex(fm.Refused, "stray.svg is not listed"):
            fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)))

    def test_an_empty_font_list_is_refused(self):
        for fonts in ("", None):
            meta = self.store({"a.svg": SVG_A}, fonts=fonts)
            with self.assertRaisesRegex(fm.Refused, "no font_list_hash"):
                fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
            with self.assertRaisesRegex(fm.Refused, "no font_list_hash"):
                fm.check_reference(meta, {}, REFERENCES)

    def test_bytes_the_probe_reports_with_another_digest_are_refused(self):
        meta = self.store({"a.svg": SVG_A})
        probe = self.new_probe(FAKE_PROBE_WRONG_SHA="1")
        with self.assertRaisesRegex(fm.Refused, "measured bytes with SHA-256 0000"):
            fm.write_sidecar(self.official, meta, probe, fm.CAPTURED)
        self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)))

    def test_malformed_probe_answers_are_refusals(self):
        meta = self.store({"fail-a.svg": SVG_A})
        with self.assertRaisesRegex(fm.Refused, "cannot parse SVG"):
            fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        os.remove(os.path.join(self.official, "fail-a.svg"))
        meta = self.store({"list-a.svg": SVG_A})
        with self.assertRaisesRegex(fm.Refused, "answered list, not an object"):
            fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        good = {"ok": True, "sha256": "s", "host": {k: "x" for k in fm.REQUIRED_HOST_FIELDS}, "runs": []}
        good["host"]["fontMetrics"] = "jdk"
        self.assertEqual([], fm.validated("a.svg", "s", good)[1])
        self.assertEqual(1, len(fm.validated("a.svg", "s", dict(good, runs=[["a\nb", "f", 13, False, False, 1, 2, 3,
                                                                              None, 0.5]]))[1]))
        for broken in (dict(good, host=["corrupt"]), dict(good, host={"id": "x"}), dict(good, runs="x"),
                       dict(good, runs=[["t", "f", 13, False, False, 1, 2, 3, None]]),
                       dict(good, runs=[["t", "f", 13, "no", False, 1, 2, 3, None, None]]),
                       dict(good, runs=[["t", "f", 13, False, False, float("nan"), 2, 3, None, None]]),
                       dict(good, runs=[["t", "f", 13, False, False, 1, 2, 3, 35, None]]),
                       dict(good, runs=[["t", "f", 13, False, False, 1, 2, 3, None, 1.0]]),
                       dict(good, runs=[["a\nb", "f", 13, False, False, 1, 2, 3, None, None]]),
                       dict(good, runs=[["t", None, None, None, None, None, None, None, None, 1.0]]),
                       dict(good, runs=None)):
            with self.assertRaises(fm.Refused, msg=repr(broken)):
                fm.validated("a.svg", "s", broken)

    def test_a_probe_that_does_not_answer_times_out(self):
        meta = self.store({"slow-a.svg": SVG_A})
        probe = self.new_probe(timeout=1)
        t0 = time.time()
        with self.assertRaisesRegex(fm.ProbeError, "did not answer within 1 s"):
            fm.write_sidecar(self.official, meta, probe, fm.CAPTURED)
        self.assertLess(time.time() - t0, 30)
        with self.assertRaises(fm.ProbeError):
            fm.Probe([sys.executable, "-c", "print('stray output')"])
        with self.assertRaisesRegex(fm.ProbeError, "did not answer"):
            fm.Probe([sys.executable, "-c", "import time; time.sleep(60)"], timeout=1)

    def test_an_svg_that_is_not_xml_is_bound_without_runs(self):
        meta = self.store({"broken-a.svg": "<svg>]]></svg>", "b.svg": SVG_B})
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED))
        doc = self.sidecar()
        self.assertEqual({"name": "broken-a.svg", "sha256": sha("<svg>]]></svg>"), "unreadable": "cannot parse SVG",
                          "runs": []}, doc["images"][0])
        with open(os.path.join(self.official, fm.FILE_NAME), encoding="utf-8") as f:
            self.assertEqual(f.read(), fm.dumps(doc))

    def test_output_without_images_gets_no_sidecar(self):
        meta = self.store({}, status="error")
        self.assertEqual("no-images", fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED))
        self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)))

    def test_an_up_to_date_sidecar_keeps_its_provenance_and_a_stale_one_is_replaced(self):
        meta = self.store({"a.svg": SVG_A})
        fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        written = self.snapshot()[fm.FILE_NAME]
        probe = self.new_probe(FAKE_OS_VERSION="2")   # recorded versions alone do not matter
        self.assertEqual("up-to-date", fm.write_sidecar(self.official, meta, probe, fm.REMEASURED, host_check=check))
        self.assertEqual(written, self.snapshot()[fm.FILE_NAME])
        self.assertEqual("written", fm.write_sidecar(self.official, meta, probe, fm.REMEASURED, force=True,
                                                     host_check=check))
        self.assertEqual("remeasured", self.sidecar()["provenance"])
        meta = self.store({"a.svg": SVG_B})          # new output: the old sidecar is bound to other bytes
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED,
                                                     host_check=check))
        self.assertEqual(sha(SVG_B), self.sidecar()["images"][0]["sha256"])

    def test_an_invalid_existing_sidecar_is_stale_never_an_error_and_never_kept(self):
        meta = self.store({"a.svg": SVG_A})
        fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        valid = self.sidecar()
        tl = valid["checks"]["textLength"]
        image = valid["images"][0]

        def changed(**members):
            return json.dumps(dict(valid, **members))

        for broken in ('{"host": ["corrupt"], "images": 3}', "[1, 2]", "{", changed(host=["x"]),
                       changed(checks=None), changed(images=[{"name": 1}]),
                       changed(checks={"textLength": dict(tl, checked=None, agreed=None)}),
                       changed(checks={"textLength": dict(tl, noTextLength=0)}),
                       changed(checks={"textLength": dict(tl, runs=99)}),
                       changed(checks={"textLength": dict(tl, tolerance=1)}),
                       changed(checks={"textLength": dict(tl, agreed=0)}),
                       changed(images=[dict(image, runs=[["Alice", 99, 35.0], ["Bob", 1, 21.0]])]),
                       changed(images=[dict(image, runs=[["Alice", None, None], ["Bob", 1, 21.0]])]),
                       changed(images=[dict(image, runs=[["Alice", True, 35.0], ["Bob", 1, 21.0]])]),
                       changed(images=[dict(image, sha256="0" * 64)]),
                       changed(fonts=valid["fonts"][:1]), changed(fonts=[valid["fonts"][0]] * 2),
                       changed(oracle=dict(valid["oracle"], version="1.2026.2")),
                       changed(host=dict(valid["host"], awtFontMetricsHash="")),
                       changed(schema=2), changed(provenance="guessed"), changed(units="pt")):
            self.write_raw_sidecar(broken)
            self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED,
                                                         host_check=check, keep_bound=True), broken)
            self.assertEqual(valid["images"], self.sidecar()["images"])
            self.assertEqual("remeasured", self.sidecar()["provenance"], broken)
            self.write_raw_sidecar(broken)
            self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED,
                                                         host_check=check), broken)
        self.write_raw_sidecar(json.dumps(valid))
        self.assertEqual("kept", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED, host_check=check,
                                                  keep_bound=True))

    def test_a_valid_captured_sidecar_is_replaced_only_with_force(self):
        meta = self.store({"a.svg": SVG_B})                 # no textLength: a width change passes every check
        fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        captured = self.snapshot()[fm.FILE_NAME]
        probe = self.new_probe(FAKE_WIDTH="8")
        with self.assertRaisesRegex(fm.Refused, "valid captured sidecar records other measurements"):
            fm.write_sidecar(self.official, meta, probe, fm.REMEASURED, host_check=check)
        self.assertEqual(captured, self.snapshot()[fm.FILE_NAME])
        self.assertEqual("written", fm.write_sidecar(self.official, meta, probe, fm.REMEASURED, force=True,
                                                     host_check=check))
        self.assertEqual(("remeasured", 40.0), (self.sidecar()["provenance"], self.sidecar()["images"][0]["runs"][0][2]))
        # a remeasured sidecar with other measurements is replaced by the next checked remeasure
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED,
                                                     host_check=check))

    def test_a_sidecar_whose_widths_or_coverage_no_longer_match_its_svgs_is_never_kept(self):
        meta = self.store({"a.svg": SVG_A})
        fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        valid = self.sidecar()
        tl = valid["checks"]["textLength"]
        image = valid["images"][0]
        alice_999 = dict(image, runs=[["Alice", 0, 999.0], ["Bob", 1, 21.0]])
        for tampered in (
                # the checked width altered and the run moved into noTextLength: counts still add up
                dict(valid, images=[alice_999], checks={"textLength": dict(tl, checked=0, agreed=0, noTextLength=2)}),
                dict(valid, images=[alice_999]),                                      # width altered only
                dict(valid, checks={"textLength": dict(tl, checked=0, agreed=0, noTextLength=2)}),  # coverage only
                dict(valid, images=[dict(image, runs=[["Alicia", 0, 35.0], ["Bob", 1, 21.0]])])):  # another text
            self.write_raw_sidecar(json.dumps(tampered))
            self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED,
                                                         host_check=check, keep_bound=True))
            self.assertEqual(valid["images"], self.sidecar()["images"])
            self.assertEqual(valid["checks"], self.sidecar()["checks"])

    def test_svg_runs_select_text_elements_like_svg_text_runs(self):
        path = os.path.join(self.official, "ns.svg")
        with open(path, "w", encoding="utf-8") as f:
            f.write('<s:svg xmlns:s="http://www.w3.org/2000/svg"><s:g><s:text textLength="bad">x</s:text></s:g>'
                    '<o:text xmlns:o="urn:other">foreign</o:text><text textLength="">plain</text>'
                    '<s:text>a<s:tspan>b</s:tspan></s:text></s:svg>')
        self.assertEqual([("x", "bad"), ("plain", ""), ("ab", None)], fm.svg_runs(path))
        for text in ("<svg>]]></svg>", '<!DOCTYPE svg><svg><text>x</text></svg>'):
            with open(path, "w", encoding="utf-8") as f:
                f.write(text)
            self.assertIsNone(fm.svg_runs(path))

    def test_svg_runs_reject_a_document_type_only_where_the_parser_sees_one(self):
        path = os.path.join(self.official, "d.svg")
        with open(path, "w", encoding="utf-8") as f:   # the literal in a comment or CDATA is no declaration
            f.write('<svg><!-- <!DOCTYPE x> --><text textLength="1">a<![CDATA[<!DOCTYPE y>]]></text></svg>')
        self.assertEqual([("a<!DOCTYPE y>", "1")], fm.svg_runs(path))
        with open(path, "wb") as f:                     # a real declaration in UTF-16, as the JDK refuses it
            f.write('<?xml version="1.0" encoding="UTF-16"?><!DOCTYPE svg><svg><text>x</text></svg>'
                    .encode("utf-16"))
        self.assertIsNone(fm.svg_runs(path))
        with open(path, "wb") as f:
            f.write('<?xml version="1.0" encoding="UTF-16"?><svg><text>x</text></svg>'.encode("utf-16"))
        self.assertEqual([("x", None)], fm.svg_runs(path))

    def test_an_svg_in_an_unknown_encoding_is_unreadable_and_its_sidecar_is_remeasured(self):
        svg = '<?xml version="1.0" encoding="x-no-such-encoding"?><svg><text font-size="14">Carol</text></svg>'
        meta = self.store({"a.svg": svg})
        self.assertIsNone(fm.svg_runs(os.path.join(self.official, "a.svg")))
        fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED, host_check=check)
        before = self.sidecar()
        self.write_raw_sidecar(json.dumps(dict(before, images=[dict(before["images"][0], runs=[["Carol", 0, 1.0]])])))
        # never kept (and never raising): a sidecar of an SVG this writer cannot read is re-measured
        self.assertEqual("written", fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED,
                                                     host_check=check, keep_bound=True))
        self.assertEqual(before, self.sidecar())

    def test_a_capture_written_while_remeasuring_is_not_replaced(self):
        # runner invocations on one folder must not run concurrently; the publish re-reads the destination anyway
        meta = self.store({"a.svg": SVG_B})
        fm.write_sidecar(self.official, meta, self.probe, fm.CAPTURED)
        captured = self.snapshot()[fm.FILE_NAME]
        os.remove(os.path.join(self.official, fm.FILE_NAME))
        real_build = fm.build

        def build_then_capture(*a):
            out = real_build(*a)
            with open(os.path.join(self.official, fm.FILE_NAME), "wb") as f:
                f.write(captured)
            return out

        for env, outcome in (({"FAKE_WIDTH": "8"}, "refused"), ({}, "up-to-date")):
            if os.path.exists(os.path.join(self.official, fm.FILE_NAME)):
                os.remove(os.path.join(self.official, fm.FILE_NAME))
            probe = self.new_probe(**env)
            with mock.patch.object(fm, "build", side_effect=build_then_capture):
                if outcome == "refused":
                    with self.assertRaisesRegex(fm.Refused, "captured sidecar was written while measuring"):
                        fm.write_sidecar(self.official, meta, probe, fm.REMEASURED, host_check=check)
                else:
                    self.assertEqual("up-to-date", fm.write_sidecar(self.official, meta, probe, fm.REMEASURED,
                                                                    host_check=check))
            self.assertEqual(captured, self.snapshot()[fm.FILE_NAME])
            self.assertFalse([f for f in os.listdir(self.official) if f.endswith(".tmp")])
        with mock.patch.object(fm, "build", side_effect=build_then_capture):
            self.assertEqual("written", fm.write_sidecar(self.official, meta, self.new_probe(FAKE_WIDTH="8"),
                                                         fm.REMEASURED, force=True, host_check=check))
        self.assertEqual("remeasured", self.sidecar()["provenance"])

    def test_remeasuring_needs_a_host_check(self):
        meta = self.store({"a.svg": SVG_A})
        with self.assertRaisesRegex(ValueError, "host check"):
            fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED)

    def test_remeasuring_needs_the_baseline_host_of_the_output_font_list(self):
        meta = self.store({"a.svg": SVG_A})
        here = {"os": "FakeOS", "arch": "arch", "fontFamiliesHash": "families", "fontMetricsHash": "metrics"}
        self.assertEqual("ref", fm.check_reference(meta, here, REFERENCES)["id"])
        for changed in ({"fontMetricsHash": "other"}, {"os": "Linux"}, {"arch": "x86"}):
            with self.assertRaisesRegex(fm.Refused, "JDK font fingerprints"):
                fm.check_reference(meta, dict(here, **changed), REFERENCES)
        with self.assertRaisesRegex(fm.Refused, "no committed baseline host records"):
            fm.check_reference(dict(meta, font_list_hash="e" * 64), here, REFERENCES)
        with self.assertRaisesRegex(fm.Refused, "no committed baseline host records"):
            fm.check_reference(meta, here, [dict(REFERENCES[0], fontMetrics="builtin")])
        with self.assertRaisesRegex(fm.Refused, "JDK font fingerprints"):
            fm.check_reference(meta, {}, [dict(REFERENCES[0], os="")])

    def test_reference_hosts_are_read_from_the_committed_baselines(self):
        root = self.tmp
        base = os.path.join(root, "testdata", "corpus", "baseline")
        os.makedirs(os.path.join(base, "hosts"))
        with open(os.path.join(base, "scorecard.json"), "w") as f:
            json.dump({"oracle": {"host": {"id": "a"}}}, f)
        with open(os.path.join(base, "hosts", "b.json"), "w") as f:
            json.dump({"oracle": {"host": {"id": "b"}}}, f)
        for name, text in (("broken.json", "{"), ("list.json", "[1]"), ("odd.json", '{"oracle": [1]}')):
            with open(os.path.join(base, "hosts", name), "w") as f:
                f.write(text)
        self.assertEqual(["a", "b"], [h["id"] for h in fm.reference_hosts(root)])
        self.assertEqual([], fm.reference_hosts(os.path.join(root, "nothing")))

    def test_a_refused_host_writes_nothing(self):
        meta = self.store({"a.svg": SVG_A})
        refuse = lambda m, host: fm.check_reference(m, host, [])  # noqa: E731
        with self.assertRaises(fm.Refused):
            fm.write_sidecar(self.official, meta, self.probe, fm.REMEASURED, host_check=refuse)
        self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)))

    def test_the_probe_must_be_built_before_the_runner_starts_it(self):
        with self.assertRaisesRegex(SystemExit, "test-compile"):
            fm.probe_command(self.tmp)
        root = self.tmp
        compiled = os.path.join(root, "org.hl7.fhir.uml.core", "target", "test-classes",
                                *fm.PROBE_CLASS.split(".")) + ".class"
        os.makedirs(os.path.dirname(compiled))
        os.makedirs(os.path.join(root, "org.hl7.fhir.uml.core", "target", "classes"))
        source = os.path.join(root, "tools", "java-test-support", "src", "X.java")
        os.makedirs(os.path.dirname(source))
        for path in (source, compiled):
            open(path, "w").close()
        os.utime(source, (1000, 1000))
        os.utime(compiled, (2000, 2000))
        cmd = fm.probe_command(root)
        self.assertEqual(fm.PROBE_CLASS, cmd[-1])
        self.assertIn("-Djava.awt.headless=true", cmd)
        os.utime(source, (3000, 3000))
        with self.assertRaisesRegex(SystemExit, "older than its sources"):
            fm.probe_command(root)


class Runner(Base):
    def setUp(self):
        super().setUp()
        self.run_module = load_runner()
        self.job = self.run_module.Job("case", os.path.join(self.tmp, "case", "case.puml"), self.official,
                                       [os.path.join(self.tmp, "case")])
        with open(self.job.source, "w", encoding="utf-8") as f:
            f.write("@startuml\nA -> B\n@enduml\n")
        self.env = {"artifact": "plantuml", "version": "1.2026.1", "command": "plantuml",
                    "os": "Darwin 27.2.0 (arm64)", "java": "21.0.6", "font_list_hash": FONTS, "font_count": 1,
                    "layout_engine": oc.LAYOUT_ENGINE, "security_profile": oc.SECURITY_PROFILE}

    def render(self, images):
        return mock.patch.object(self.run_module.oc, "render", return_value={
            "status": "ok", "errors": [], "images": [(n, s.encode("utf-8")) for n, s in images.items()]})

    def render_one(self, probe, references=REFERENCES):
        return self.run_module.render_one(self.job, self.env, 10, False, ["plantuml"], probe, references)

    def test_a_render_captures_the_sidecar_and_drops_the_stale_one(self):
        self.write_raw_sidecar("stale")
        with self.render({"case.svg": SVG_A}):
            _, status, state, side = self.render_one(self.probe)
        self.assertEqual(("ok", "rendered", "written"), (status, state, side))
        doc = self.sidecar()
        self.assertEqual("captured", doc["provenance"])
        self.assertEqual(sha(SVG_A), doc["images"][0]["sha256"])

    def test_up_to_date_output_gets_a_checked_remeasured_sidecar_without_rendering(self):
        with self.render({"case.svg": SVG_A}):
            self.render_one(None)
        self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)))
        before = self.snapshot()
        with mock.patch.object(self.run_module.oc, "render", side_effect=AssertionError("must not render")):
            _, _, state, side = self.render_one(self.probe, references=[])
            self.assertEqual("skipped-fresh", state)
            self.assertTrue(side.startswith("refused: no committed baseline host records"), side)
            self.assertEqual(before, self.snapshot())
            _, _, state, side = self.render_one(self.probe)
        self.assertEqual(("skipped-fresh", "written"), (state, side))
        self.assertEqual("remeasured", self.sidecar()["provenance"])
        self.assertEqual(before, self.without_sidecar())

    def test_up_to_date_output_never_replaces_a_valid_captured_sidecar(self):
        with self.render({"case.svg": SVG_A}):
            self.render_one(self.probe)
        captured = self.snapshot()[fm.FILE_NAME]
        probe = self.new_probe(FAKE_METRICS="a JDK change that keeps the oracle font list")
        for references in (REFERENCES, [dict(REFERENCES[0], fontMetricsHash="a JDK change that keeps the oracle "
                                                                            "font list")]):
            with mock.patch.object(self.run_module.oc, "render", side_effect=AssertionError("must not render")):
                _, _, state, side = self.render_one(probe, references)
            self.assertEqual(("skipped-fresh", "kept"), (state, side))
            self.assertEqual(captured, self.snapshot()[fm.FILE_NAME])
        # --font-metrics-only with --force replaces it only after the full check
        _, _, side = self.run_module.measure_only(self.job, REFERENCES, probe, True)
        self.assertTrue(side.startswith("refused: this host's OS, architecture and JDK font fingerprints"), side)
        self.assertEqual(captured, self.snapshot()[fm.FILE_NAME])

    def test_font_metrics_only_never_runs_plantuml_and_checks_the_host(self):
        self.store({"case.svg": SVG_A})
        before = self.snapshot()
        never = mock.Mock(side_effect=AssertionError("must not run PlantUML"))
        with mock.patch.object(self.run_module.oc, "render", never), \
                mock.patch.object(self.run_module.oc, "run_process", never), \
                mock.patch.object(self.run_module.oc, "probe_oracle", never):
            other = [dict(REFERENCES[0], fontFamiliesHash="elsewhere")]
            _, _, side = self.run_module.measure_only(self.job, other, self.probe, False)
            self.assertTrue(side.startswith("refused: this host's OS, architecture and JDK font fingerprints"), side)
            self.assertEqual(before, self.snapshot())
            _, status, side = self.run_module.measure_only(self.job, REFERENCES, self.probe, False)
        self.assertEqual(("ok", "written"), (status, side))
        self.assertEqual(before, self.without_sidecar())

    def test_a_sidecar_problem_never_touches_the_oracle_output(self):
        meta = self.store({"case.svg": SVG_A}, meta_sha={"case.svg": "1" * 64})
        before = self.snapshot()
        side = self.run_module.sidecar(self.job, meta, self.probe, fm.REMEASURED, host_check=check)
        self.assertTrue(side.startswith("refused: case.svg has SHA-256"), side)
        self.assertEqual(before, self.snapshot())
        os.remove(os.path.join(self.official, "oracle.json"))
        self.assertEqual("no-oracle-output", self.run_module.measure_only(self.job, REFERENCES, self.probe, False)[2])

    def test_any_sidecar_failure_during_a_render_leaves_the_new_oracle_json_intact(self):
        for name, failure in (("list-case.svg", None), ("case.svg", AttributeError("'list' object has no 'get'")),
                              ("case.svg", RuntimeError("anything"))):
            for fn in os.listdir(self.official):
                os.remove(os.path.join(self.official, fn))
            patch = mock.patch.object(self.run_module.fm, "write_sidecar", side_effect=failure) if failure \
                else mock.patch.dict(os.environ, {})
            with self.render({name: SVG_A}), patch:
                _, status, state, side = self.render_one(self.probe)
            self.assertEqual(("ok", "rendered"), (status, state))
            self.assertTrue(side.startswith("refused: "), side)
            with open(os.path.join(self.official, "oracle.json"), encoding="utf-8") as f:
                meta = json.load(f)
            self.assertEqual(("ok", [name]), (meta["status"], [i["name"] for i in meta["images"]]))
            self.assertFalse(os.path.exists(os.path.join(self.official, fm.FILE_NAME)))
        self.write_raw_sidecar('{"host": ["corrupt"]}')       # a malformed old sidecar is replaced by the render
        with self.render({"case.svg": SVG_A}):
            _, _, _, side = self.run_module.render_one(self.job, self.env, 10, True, ["plantuml"], self.probe,
                                                       REFERENCES)
        self.assertEqual("written", side)


if __name__ == "__main__":
    unittest.main()
