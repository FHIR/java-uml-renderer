#!/usr/bin/env python3
"""Build a single-page side-by-side viewer of official and our SVG output, for manual review.

Python 3, standard library only. It only reads stored output (official/ and ours/ folders and
the conformance scorecards); it never runs PlantUML.

    python3 tools/review/build.py                 # all suites -> target/review/index.html
    python3 tools/review/build.py --suite corpus  # one suite (corpus, features, publisher)
    python3 tools/review/build.py --out DIR

Sources of each pair:
  corpus     official: testdata/corpus/official/<id>/<image>.svg
             ours:     newest of org.hl7.fhir.uml.conformance/target/conformance/ours-*corpus*/<id>/<image>.svg
             source:   testdata/corpus/src/<id>
  features   testdata/features/<area>/<case>/{case.puml,official/,ours/}
  publisher  testdata/publisher/<group>/<case>/{case.puml,official/,ours/}

The page refers to the SVGs by relative path, so open it from where it was written
(file:// works; no server needed). Sources are embedded.
"""

import argparse
import json
import os
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TESTDATA = ROOT / "testdata"
CONF = ROOT / "org.hl7.fhir.uml.conformance" / "target" / "conformance"
MAX_SOURCE = 400_000  # characters of source embedded per file


def read_json(p):
    try:
        return json.loads(p.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return None


def read_text(p):
    try:
        t = p.read_text(encoding="utf-8", errors="replace")
    except OSError:
        return None
    if len(t) > MAX_SOURCE:
        t = t[:MAX_SOURCE] + "\n... (truncated)"
    return t


def load_tiers():
    """case id -> tier record, from the committed baseline, overridden by any newer target scorecard."""
    tiers = {}
    files = [TESTDATA / "corpus" / "baseline" / "scorecard.json"]
    if CONF.is_dir():
        files += sorted(CONF.glob("scorecard*.json"), key=lambda p: p.stat().st_mtime)
    for f in files:
        d = read_json(f)
        if not d:
            continue
        suite = d.get("suite", "")
        group = "corpus" if suite.startswith("corpus") or f.parent.name == "baseline" else (
            "publisher" if suite == "publisher" else "features")
        for cid, rec in (d.get("cases") or {}).items():
            tiers[(group, cid)] = rec
    return tiers


class Builder:
    def __init__(self, out_dir):
        self.out_dir = out_dir
        self.items = []
        self.sources = []
        self.source_index = {}

    def rel(self, p):
        return Path(os.path.relpath(p, self.out_dir)).as_posix()

    def source(self, path):
        key = str(path)
        if key not in self.source_index:
            self.source_index[key] = len(self.sources)
            self.sources.append(read_text(path))
        return self.source_index[key]

    def add(self, suite, cid, src_path, image, official, ours, tier, notes):
        self.items.append({
            "suite": suite,
            "id": cid,
            "image": image,
            "ref": Path(os.path.relpath(src_path, ROOT)).as_posix() + "#" + image,
            "off": self.rel(official) if official else None,
            "ours": self.rel(ours) if ours else None,
            "src": self.source(src_path),
            "type": (tier or {}).get("diagramType") or "",
            "tiers": [tier.get(k) for k in ("t0", "t1", "t2", "t3")] if tier else None,
            "notes": notes,
        })


def ours_notes(folder):
    r = read_json(folder / "result.json") if folder else None
    if not r:
        return []
    out = [] if r.get("status") in (None, "ok") else ["status: " + str(r.get("status"))]
    return out + [str(n) for n in r.get("notes") or []]


def case_suite(b, suite, base, tiers):
    for case in sorted(base.rglob("case.puml")):
        d = case.parent
        cid = d.relative_to(base).as_posix()
        if suite == "features":
            cid = d.name  # scorecard ids for features are the bare case folder name
        names = sorted({p.name for sub in ("official", "ours") for p in (d / sub).glob("*.svg")})
        notes = ours_notes(d / "ours")
        for n in names:
            off, ours = d / "official" / n, d / "ours" / n
            b.add(suite, cid, case, n, off if off.exists() else None, ours if ours.exists() else None,
                  tiers.get((suite, cid)), notes)


def corpus_suite(b, tiers):
    official = TESTDATA / "corpus" / "official"
    src = TESTDATA / "corpus" / "src"
    ours_roots = sorted(p for p in CONF.glob("ours-*corpus*") if p.is_dir()) if CONF.is_dir() else []
    if not ours_roots:
        print("warning: no ours-*corpus* output under " + str(CONF) + "; run the corpus suites first", file=sys.stderr)
    for oj in sorted(official.rglob("oracle.json")):
        d = oj.parent
        cid = d.relative_to(official).as_posix()
        meta = read_json(oj) or {}
        if meta.get("status") == "duplicate":
            continue
        # newest ours folder that holds this case
        cands = [r / cid for r in ours_roots if (r / cid).is_dir()]
        ours_dir = max(cands, key=lambda p: p.stat().st_mtime) if cands else None
        names = {p.name for p in d.glob("*.svg")}
        if ours_dir:
            names |= {p.name for p in ours_dir.glob("*.svg")}
        notes = ours_notes(ours_dir)
        if meta.get("status") not in (None, "ok"):
            notes = ["oracle: " + str(meta.get("status"))] + [
                "oracle line %s: %s" % (e.get("line"), e.get("message")) for e in meta.get("errors") or []] + notes
        for n in sorted(names):
            off = d / n
            ours = ours_dir / n if ours_dir else None
            b.add("corpus", cid, src / cid, n, off if off.exists() else None,
                  ours if ours and ours.exists() else None, tiers.get(("corpus", cid)), notes)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--suite", action="append", choices=["corpus", "features", "publisher"],
                    help="suite to include (repeatable; default: all)")
    ap.add_argument("--out", default=str(ROOT / "target" / "review"), help="output folder")
    a = ap.parse_args()
    suites = a.suite or ["features", "publisher", "corpus"]
    out = Path(a.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    tiers = load_tiers()
    b = Builder(out)
    for s in suites:
        if s == "corpus":
            if (TESTDATA / "corpus" / "official").is_dir():
                corpus_suite(b, tiers)
            else:
                print("warning: testdata/corpus/official not present; corpus skipped", file=sys.stderr)
        else:
            case_suite(b, s, TESTDATA / s, tiers)
    data = {"built": time.strftime("%Y-%m-%d %H:%M"), "items": b.items, "sources": b.sources}
    blob = json.dumps(data, separators=(",", ":")).replace("</", "<\\/")
    template = (Path(__file__).parent / "viewer.html").read_text(encoding="utf-8")
    page = out / "index.html"
    page.write_text(template.replace("/*DATA*/null", blob), encoding="utf-8")
    counts = {}
    for it in b.items:
        counts[it["suite"]] = counts.get(it["suite"], 0) + 1
    print("pairs: " + ", ".join("%s %d" % kv for kv in counts.items()))
    print("open:  " + page.as_uri())


if __name__ == "__main__":
    main()
