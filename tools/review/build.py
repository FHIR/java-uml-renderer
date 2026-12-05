#!/usr/bin/env python3
"""Build a single-page side-by-side viewer of official and our SVG output, for manual review.

Python 3, standard library only. It only reads stored output (official/ and ours/ folders and
the conformance scorecards); it never runs PlantUML.

    python3 tools/review/build.py                 # all suites -> target/review/index.html
    python3 tools/review/build.py --suite corpus  # one suite (corpus, features, publisher)
    python3 tools/review/build.py --out DIR       # output folder, or a file name ending in .html
    python3 tools/review/build.py --list FILE     # only the files named in FILE (a sample), one reference per line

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
import re
import sys
import time
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[2]
TESTDATA = ROOT / "testdata"
CONF = ROOT / "org.hl7.fhir.uml.conformance" / "target" / "conformance"
MAX_SOURCE = 400_000  # characters of source embedded per file
EXCEPTIONS = TESTDATA / "corpus" / "baseline" / "exceptions.md"
TIER_NAMES = ("t0", "t1", "t2", "t3")
REVIEW_HEADER = "# Review page: "
# Owner's seven width-fit cases (decision 1370 §4). See decision 1375 for the SVG evidence.
SCALE_CASES = {
    "HL7/cgm/input/images-source/flow.plantuml":
        ("scale 500 width", "The partition is narrower in ours, which increases the fit factor. "
                            "The canvas height and activity positions also differ."),
    "TEHIK-EE/ig-ee-allergy/input/images-source/sample.plantuml":
        ("scale 600 width", "State1 shifts to the left of the composite and State2 straddles its right edge. "
                            "The oracle puts both states to the right, where a curve sets the fit width."),
    "IHE/pharm-mm/input/images-source/order-statuses.plantuml":
        ("scale 600 width", "The composite and its adjacent rank set a much wider natural drawing in ours. "
                            "The vertical border-crossing canvas adjustment cannot account for that gap."),
    "hl7-eu/laboratory/input/images-source/microbiology-workflow.plantuml":
        ("scale max 1100 width", "The rightmost state note sits farther out in natural coordinates. Note slots "
                                 "also overlap, and a transition crosses a note."),
    "hl7ch/ch-vacd/input/images-source/concept-mappings.plantuml":
        ("scale max 800 width", "The URL labels and the ranks of the opposing links occupy less width in ours, "
                                "so our natural drawing stays below the fit cap."),
    "HL7/davinci-pct/input/images-source/gfe_coordination.plantuml":
        ("scale 1024 width", "An outward curve in ours extends farther right than the nodes. "
                             "The oracle width is set by a node instead."),
    "tewhatuora/fhir-sdhr/input/images-source/fhir-sdhr-resource-model.plantuml":
        ("scale max 340 width", "A different class arrangement increases the natural width before the dpi adjustment. "
                                "The T1 clock exception covers the date alone."),
}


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
            if group == "corpus" and re.fullmatch(r"corpus(?:-[a-z]+)*", suite):
                ours = "ours-activity-corpus" if suite == "corpus-activity" else "ours-" + suite
                rec = dict(rec, oursRoot=ours)
            tiers[(group, cid)] = rec
    return tiers


# --- exceptions ------------------------------------------------------------------------------------------
# The grammar is the one of tools/corpus/merge_scorecards.py (`entry_lines`, `parse_entry`; decision 1369 S4): the
# viewer and the coverage check accept exactly the same per-tier entries, tier tokens case-insensitive, references
# resolved, one partial flag. An entry that looks tiered but fails the grammar excuses nothing here either, and the files
# of a file-level entry are the shared parser's path list (decision 1374 F4). Accepted shapes:
#   - `repo/path` — reason                              file-level (every tier)
#   - `repo/path` — T1: cause — decision 13xx           per tier; `T1, T2:` / `T1/T2:` for several
# An entry that starts with prose and merely names files (`- URL includes ...: `a`, `b``) applies to each path
# named in backticks, as a file-level exception with the whole text as its reason.

sys.path.insert(0, str(ROOT / "tools" / "corpus"))
import merge_scorecards as grammar  # noqa: E402  (the shared exceptions.md grammar)

_LEADING_PATHS = re.compile(r"^((?:`[^`]+`(?:\s*(?:,|and|&)\s*)?)+)\s*(?:[—–]|--|-)?\s*(.*)$", re.S)
MAX_REASON = 400


def _cut(reason):
    reason = re.sub(r"\s+", " ", reason).strip()
    return reason[:MAX_REASON - 3] + "..." if len(reason) > MAX_REASON else reason


def parse_exceptions(text):
    """exceptions.md text -> {path: [{"t": [tier numbers, empty = file-level], "r": reason}]}; an entry with the
    partial marker `(partial: also fails for <cause>)` also has "p": True (decision 1368). Malformed per-tier entries
    are left out (decision 1369 S4)."""
    out = {}
    for line in grammar.entry_lines(text):
        e = grammar.parse_entry(line)
        if e[0] == "error":
            continue
        if e[0] == "tier":
            _, path, tiers, rest, partial = e
            rec = {"t": sorted(int(t[1]) for t in tiers), "r": _cut(rest)}
            if partial:
                rec["p"] = True
            out.setdefault(path, []).append(rec)
            continue
        body = line[2:].strip()
        m = _LEADING_PATHS.match(body)
        reason = m.group(2) if m else body.replace("`", "")
        for path in e[1]:
            out.setdefault(path, []).append({"t": [], "r": _cut(reason)})
    return out


def load_exceptions(path=EXCEPTIONS):
    try:
        return parse_exceptions(path.read_text(encoding="utf-8"))
    except OSError:
        return {}


def failing_tiers(tier):
    """Tier numbers (0..3) the scorecard record fails; a tier that is absent or null is not failing."""
    return [i for i, k in enumerate(TIER_NAMES) if tier and tier.get(k) is False]


def image_tiers(tier, image):
    """The tier record of one image: the case record, with T1 to T3 taken from its `perImage` entry when the case has
    several images (decision 1368), so each image is marked failing only for its own tiers."""
    if not tier or not image:
        return tier
    for im in tier.get("perImage") or []:
        if im.get("name") == image:
            rec = dict(tier)
            for k in ("t1", "t2", "t3", "family", "diagramType", "t3Status", "t3Score", "t3Errors", "t3Reason"):
                if k in im:
                    rec[k] = im[k]
                elif k.startswith("t3") and k != "t3":
                    rec.pop(k, None)
            return rec
    return tier


# The viewer's filter modes. viewer.html carries the same rule in filterMode(); the unit test runs both.
FILTER_MODES = ("all", "failing", "exceptions", "either")


def select(items, mode):
    keep = {
        "all": lambda it: True,
        "failing": lambda it: bool(it["fail"]),
        "exceptions": lambda it: bool(it["exc"]),
        "either": lambda it: bool(it["fail"] or it["exc"]),
    }[mode]
    return [it for it in items if keep(it)]


# --- --list ---------------------------------------------------------------------------------------------

def parse_list(text):
    """A sample list: one file reference per line, blank lines and `#` comment lines ignored. A reference is a
    repo-relative source path (testdata/features/.../case.puml, testdata/corpus/src/<repo>/<path>), a corpus id
    (<repo>/<path>), or either followed by `#<image name>` to pick one image."""
    refs = []
    for line in text.splitlines():
        line = line.strip().replace("\\", "/")
        if not line or line.startswith("# ") or line == "#":
            continue
        while line.startswith("./"):
            line = line[2:]
        if line not in refs:
            refs.append(line)
    return refs


def review_page(text):
    """The optional review-page marker travels with the list when it is renamed."""
    for line in text.splitlines():
        if line.startswith(REVIEW_HEADER):
            kind = line[len(REVIEW_HEADER):]
            if kind not in ("direction", "scale"):
                raise ValueError("unknown review page " + kind)
            return kind
    return None


def svg_dimensions(path):
    root = ElementTree.parse(path).getroot()
    return {
        "width": root.get("width"),
        "height": root.get("height"),
        "viewBox": root.get("viewBox"),
        "fontSizes": sorted({float(text.attrib["font-size"]) for text in root.iter("{http://www.w3.org/2000/svg}text")
                             if "font-size" in text.attrib}),
    }


def scale_annotation(cid, diag, official, ours):
    directive, diagnosis = SCALE_CASES[cid]
    return {
        "directive": directive,
        "form": "capped width fit" if directive.startswith("scale max ") else "width fit",
        "diagnosis": diagnosis,
        "oracle": svg_dimensions(official),
        "ours": svg_dimensions(ours),
        **{key: value for key, value in diag.items() if key != "direction"},
    }


def list_keys(ref):
    """The strings a list entry can be matched against for one viewer item."""
    return {ref, ref.split("#", 1)[0]}


class Builder:
    def __init__(self, out_dir, wanted=None, exceptions=None, review=None):
        self.out_dir = out_dir
        self.wanted = wanted  # None, or the list of references (see parse_list)
        self.hit = set()
        self.review = review
        self.exceptions = exceptions or {}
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
        """One pair. `image` is empty for a case with no SVG on either side (an error case): it still gets an item, so
        a scored failure without images is in the failing selection."""
        tier = image_tiers(tier, image)
        exc = self.exceptions.get(cid, []) if suite == "corpus" else []
        if (tier or {}).get("family") != "GRAPH":
            exc = graph_only(exc)
        ref = Path(os.path.relpath(src_path, ROOT)).as_posix() + ("#" + image if image else "")
        if self.wanted is not None:
            keys = list_keys(ref) | {cid, cid + "#" + image}
            hits = [w for w in self.wanted if w in keys]
            if not hits:
                return
        annotation = {}
        if self.review:
            family = (tier or {}).get("family")
            if self.review == "direction" and family != "GRAPH":
                return
            if not (official and ours):
                raise ValueError("missing SVG pair for " + ref + "; run the corpus suites first")
            diag = (tier or {}).get("review", {}).get(image, {})
            if self.review == "direction" and "direction" in diag:
                annotation["direction"] = diag["direction"]
            elif self.review == "scale" and cid in SCALE_CASES and "t1Issues" in diag:
                annotation["scale"] = scale_annotation(cid, diag, official, ours)
            else:
                raise ValueError("missing " + self.review + " diagnostics for " + ref + "; run the corpus suites first")
        if self.wanted is not None:
            self.hit.update(hits)
        self.items.append({
            **annotation,
            "suite": suite,
            "id": cid,
            "image": image,
            "ref": ref,
            "fail": failing_tiers(tier),
            "exc": exc,
            "off": self.rel(official) if official else None,
            "ours": self.rel(ours) if ours else None,
            "src": self.source(src_path),
            "type": (tier or {}).get("diagramType") or "",
            "tiers": [tier.get(k) for k in ("t0", "t1", "t2", "t3")] if tier else None,
            "t3Score": (tier or {}).get("t3Score"),
            "notes": notes + [
                "T3 " + side + " rasterisation: " + reason
                for side, reason in (tier or {}).get("t3Errors", {}).items()
            ] + (["T3: " + tier["t3Reason"]] if tier and tier.get("t3Reason") else []),
        })


def graph_only(exc):
    """The exceptions of a case as they apply to an image that is not a graph image: T2 is left out of every per-tier
    entry (T2 exceptions are for graph images only, decision 1348), so a failing rule-based image shows a plain FAIL;
    an entry left with no tier is dropped, a file-level entry stays (decision 1374 F6)."""
    out = []
    for e in exc:
        if not e["t"]:
            out.append(e)
        elif any(t != 2 for t in e["t"]):
            out.append(dict(e, t=[t for t in e["t"] if t != 2]))
    return out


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
        for n in names or [""]:
            off, ours = (d / "official" / n, d / "ours" / n) if n else (None, None)
            b.add(suite, cid, case, n, off if off and off.exists() else None, ours if ours and ours.exists() else None,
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
        tier = tiers.get(("corpus", cid))
        if b.review:
            # Diagnostics and SVGs must come from the same suite.
            owner = (tier or {}).get("oursRoot")
            ours_dir = CONF / owner / cid if owner else None
        else:
            cands = [r / cid for r in ours_roots if (r / cid).is_dir()]
            ours_dir = max(cands, key=lambda p: p.stat().st_mtime) if cands else None
        names = {p.name for p in d.glob("*.svg")}
        if ours_dir:
            names |= {p.name for p in ours_dir.glob("*.svg")}
        notes = ours_notes(ours_dir)
        if meta.get("status") not in (None, "ok"):
            notes = ["oracle: " + str(meta.get("status"))] + [
                "oracle line %s: %s" % (e.get("line"), e.get("message")) for e in meta.get("errors") or []] + notes
        for n in sorted(names) or [""]:
            off = d / n if n else None
            ours = ours_dir / n if ours_dir and n else None
            b.add("corpus", cid, src / cid, n, off if off and off.exists() else None,
                  ours if ours and ours.exists() else None, tier, notes)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--suite", action="append", choices=["corpus", "features", "publisher"],
                    help="suite to include (repeatable; default: all)")
    ap.add_argument("--out", default=str(ROOT / "target" / "review"),
                    help="output folder (writes index.html in it) or a file name ending in .html")
    ap.add_argument("--list", metavar="FILE", help="text file of file references, one per line: build only those")
    a = ap.parse_args()
    suites = a.suite or ["features", "publisher", "corpus"]
    out = Path(a.out).resolve()
    if out.suffix.lower() in (".html", ".htm"):
        page, out = out, out.parent
    else:
        page = out / "index.html"
    out.mkdir(parents=True, exist_ok=True)
    wanted, review = None, None
    if a.list:
        try:
            text = Path(a.list).read_text(encoding="utf-8")
            wanted, review = parse_list(text), review_page(text)
        except (OSError, ValueError) as e:
            sys.exit("cannot read list: %s" % e)
        if not wanted:
            sys.exit("list %s holds no references" % a.list)
    tiers = load_tiers()
    b = Builder(out, wanted, load_exceptions(), review)
    try:
        for s in suites:
            if s == "corpus":
                if (TESTDATA / "corpus" / "official").is_dir():
                    corpus_suite(b, tiers)
                else:
                    print("warning: testdata/corpus/official not present; corpus skipped", file=sys.stderr)
            else:
                case_suite(b, s, TESTDATA / s, tiers)
    except (OSError, ValueError, ElementTree.ParseError) as e:
        sys.exit(str(e))
    if wanted is not None:
        for w in wanted:
            if w not in b.hit:
                if review:
                    sys.exit("review list entry matches no annotated pair: " + w)
                print("warning: list entry matches no pair: " + w, file=sys.stderr)
        order = {w: i for i, w in enumerate(wanted)}
        # keep the list's order (a sample may be ordered on purpose); stable within one entry
        b.items.sort(key=lambda it: min([order[k] for k in list_keys(it["ref"]) | {it["id"], it["id"] + "#" + it["image"]}
                                         if k in order] or [len(order)]))
        if not b.items:
            sys.exit("no pair matches any entry of " + a.list)
    data = {"built": time.strftime("%Y-%m-%d %H:%M"), "items": b.items, "sources": b.sources,
            "list": Path(a.list).name if a.list else None, "review": review}
    blob = json.dumps(data, separators=(",", ":")).replace("</", "<\\/")
    template = (Path(__file__).parent / "viewer.html").read_text(encoding="utf-8")
    page.write_text(template.replace("/*DATA*/null", blob), encoding="utf-8")
    counts = {}
    for it in b.items:
        counts[it["suite"]] = counts.get(it["suite"], 0) + 1
    print("pairs: " + ", ".join("%s %d" % kv for kv in counts.items()))
    print("filters: " + ", ".join("%s %d" % (m, len(select(b.items, m))) for m in FILTER_MODES))
    print("open:  " + page.as_uri())


if __name__ == "__main__":
    main()
