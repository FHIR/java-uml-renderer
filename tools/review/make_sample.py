#!/usr/bin/env python3
"""Write the review sample lists of testdata/corpus/baseline/review/ from the scorecard, the manifest and exceptions.md.

Python 3, standard library only. Reads only committed files (no corpus content, never runs PlantUML), and the output
is a function of those inputs: running it twice gives the same lists (decision 1366).

    python3 tools/review/make_sample.py            # rewrite the lists
    python3 tools/review/make_sample.py --check    # exit 1 if a committed list differs from what would be written

Lists (one viewer reference per line, `testdata/corpus/src/<repo>/<path>`; open each with build.py --list):
  m3-sample.txt             gate M3 visual review: 30 class and 15 object files
  m4-sample.txt             gate M4 visual review: 30 description-family (component) files and every state file
  exceptions.txt            every file with a per-tier exception (plan section 5: each exception is reviewed)
  m1-failing-tN.txt         sequence files failing tier N (gate M1), one list per tier that has failures
  m2-failing-tN.txt         mindmap, activity, JSON, YAML and WBS files failing tier N (gate M2)

Selection rule of the M3/M4 samples, per pool:
  pools     class = scorecard type CLASS with survey type `class`; object = CLASS with survey type `object`;
            component = scorecard type DESCRIPTION (every survey type of the description family); state = STATE (all).
  strata    failing (any tier T0..T3 fails, accepted exceptions included) and passing.
  quotas    failing gets min(failing files, ceil(N / 3)); passing gets the rest (and failing tops up if passing runs out).
  order     the failing stratum alternates between files with an exception (first) and failing files without one, so
            both kinds are in the sample. Within each part the files are dealt round-robin
            over repositories: repositories ordered by sha256(SEED + repo), files within a repository by
            sha256(SEED + file id), one file per repository per round. This spreads the sample over repositories and
            is reproducible; changing SEED is the only way to draw another sample.
"""
import argparse
import csv
import hashlib
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build import parse_exceptions  # noqa: E402  (the viewer's own reader of exceptions.md)

ROOT = Path(__file__).resolve().parents[2]
CORPUS = ROOT / "testdata" / "corpus"
OUT = CORPUS / "baseline" / "review"
SEED = "1366"
TIERS = ("t0", "t1", "t2", "t3")
M2_TYPES = ("MINDMAP", "ACTIVITY", "JSON", "YAML", "WBS")


def key(seed, text):
    return hashlib.sha256((seed + text).encode("utf-8")).hexdigest()


def failing(case):
    return [t for t in TIERS if case.get(t) is False]


def spread(ids, seed=SEED):
    """Round-robin over repositories (the part of the id before the first `/` after the owner, i.e. `owner/repo`)."""
    by_repo = {}
    for cid in ids:
        by_repo.setdefault(repo_of(cid), []).append(cid)
    queues = [sorted(by_repo[r], key=lambda c: key(seed, c)) for r in sorted(by_repo, key=lambda r: key(seed, r))]
    out = []
    while any(queues):
        for q in queues:
            if q:
                out.append(q.pop(0))
    return out


def interleave(first, second):
    """first[0], second[0], first[1], second[1], ...; the rest of the longer list at the end."""
    out = []
    for i in range(max(len(first), len(second))):
        out += first[i:i + 1] + second[i:i + 1]
    return out


def repo_of(cid):
    parts = cid.split("/")
    return "/".join(parts[:2])


def pick(pool, cases, exceptions, n, seed=SEED):
    """The sample of n files from pool (ids), by the rule in the module docstring. Returns the ids in sample order."""
    fail = [c for c in pool if failing(cases[c])]
    ok = [c for c in pool if not failing(cases[c])]
    order_fail = interleave(spread([c for c in fail if c in exceptions], seed),
                            spread([c for c in fail if c not in exceptions], seed))
    order_ok = spread(ok, seed)
    if n >= len(pool):
        return order_fail + order_ok
    nf = min(len(fail), math.ceil(n / 3))
    nf = max(nf, n - len(ok))
    return order_fail[:nf] + order_ok[:n - nf]


def ref(cid):
    return "testdata/corpus/src/" + cid


def pools(cases, survey):
    graph = {c: v for c, v in cases.items() if v.get("family") == "GRAPH"}
    return {
        "class": sorted(c for c, v in graph.items() if v["diagramType"] == "CLASS" and survey.get(c) == "class"),
        "object": sorted(c for c, v in graph.items() if v["diagramType"] == "CLASS" and survey.get(c) == "object"),
        "component": sorted(c for c, v in graph.items() if v["diagramType"] == "DESCRIPTION"),
        "state": sorted(c for c, v in graph.items() if v["diagramType"] == "STATE"),
    }


def describe(cid, cases, exceptions):
    c = cases[cid]
    f = failing(c)
    tag = "fails " + " ".join(t.upper() for t in f) if f else "passes"
    if cid in exceptions:
        tiers = sorted({t for e in exceptions[cid] for t in e["t"]})
        tag += ", exception " + (" ".join("T%d" % t for t in tiers) if tiers else "(file-level)")
    return tag


def section(title, ids, cases, exceptions):
    lines = ["", "# %s: %d files" % (title, len(ids))]
    for cid in ids:
        lines.append("# %s: %s" % (cid.rsplit("/", 1)[-1], describe(cid, cases, exceptions)))
        lines.append(ref(cid))
    return lines


HEADER = ["# Review list, generated by tools/review/make_sample.py (decision 1366); do not edit by hand.",
          "# Open: python3 tools/review/build.py --suite corpus --list <this file> --out target/review/<name>.html"]


def build_lists(cases, survey, exceptions, seed=SEED):
    """name -> file text."""
    p = pools(cases, survey)
    out = {}
    m3 = [("class, pool of %d" % len(p["class"]), pick(p["class"], cases, exceptions, 30, seed)),
          ("object, pool of %d" % len(p["object"]), pick(p["object"], cases, exceptions, 15, seed))]
    m4 = [("component (description family), pool of %d" % len(p["component"]),
           pick(p["component"], cases, exceptions, 30, seed)),
          ("state, all of %d" % len(p["state"]), pick(p["state"], cases, exceptions, len(p["state"]), seed))]
    for name, parts, gate in (("m3-sample.txt", m3, "M3"), ("m4-sample.txt", m4, "M4")):
        lines = HEADER + ["# Gate %s visual review sample (plan section 8). Seed %s." % (gate, seed)]
        for title, ids in parts:
            lines += section(title, ids, cases, exceptions)
        out[name] = "\n".join(lines) + "\n"
    exc = sorted(c for c, es in exceptions.items() if c in cases and any(e["t"] for e in es))
    lines = HEADER + ["# Every scored file with a per-tier exception in testdata/corpus/baseline/exceptions.md."]
    for t in TIERS:
        ids = [c for c in exc if any(int(t[1]) in e["t"] for e in exceptions[c])]
        if ids:
            lines += section("exception %s" % t.upper(), ids, cases, exceptions)
    out["exceptions.txt"] = "\n".join(lines) + "\n"
    for gate, types in (("m1", ("SEQUENCE",)), ("m2", M2_TYPES)):
        for t in TIERS:
            lines = HEADER + ["# Gate %s: files failing %s (accepted exceptions marked)." % (gate.upper(), t.upper())]
            total = 0
            for ty in types:
                ids = sorted(c for c, v in cases.items()
                             if v.get("family") == "RULE" and v["diagramType"] == ty and v.get(t) is False)
                if ids:
                    total += len(ids)
                    lines += section("%s failing %s" % (ty.lower(), t.upper()), ids, cases, exceptions)
            if total:
                out["%s-failing-%s.txt" % (gate, t)] = "\n".join(lines) + "\n"
    return out


def load():
    cases = json.loads((CORPUS / "baseline" / "scorecard.json").read_text(encoding="utf-8"))["cases"]
    with open(CORPUS / "manifest.csv", encoding="utf-8", newline="") as fh:
        survey = {r["repo"] + "/" + r["path"]: r["diagram_type"] for r in csv.DictReader(fh)}
    exceptions = parse_exceptions((CORPUS / "baseline" / "exceptions.md").read_text(encoding="utf-8"))
    return cases, survey, exceptions


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="compare with the committed lists, write nothing")
    ap.add_argument("--out", default=str(OUT), help="output folder (default testdata/corpus/baseline/review)")
    a = ap.parse_args()
    lists = build_lists(*load())
    out = Path(a.out)
    stale = sorted(p.name for p in out.glob("*.txt") if p.name not in lists) if out.is_dir() else []
    if a.check:
        bad = [n for n, text in lists.items()
               if not (out / n).is_file() or (out / n).read_text(encoding="utf-8") != text] + stale
        for n in bad:
            print("differs: " + n)
        sys.exit(1 if bad else 0)
    out.mkdir(parents=True, exist_ok=True)
    for n in stale:
        (out / n).unlink()
        print("removed " + n)
    for n, text in sorted(lists.items()):
        (out / n).write_text(text, encoding="utf-8")
        print("%-26s %d files" % (n, sum(1 for line in text.splitlines() if line and not line.startswith("#"))))


if __name__ == "__main__":
    main()
