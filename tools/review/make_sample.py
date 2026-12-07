#!/usr/bin/env python3
"""Write the review sample lists of testdata/corpus/baseline/review/ from the scorecard, the manifest and exceptions.md.

Python 3, standard library only. Reads the committed baseline and local corpus scorecards (for direction).
The lists are deterministic from these inputs. No corpus content is read and PlantUML is never run.

    python3 tools/review/make_sample.py            # rewrite the lists
    python3 tools/review/make_sample.py --check    # exit 1 if a committed list differs from what would be written

Lists (one viewer reference per line, `testdata/corpus/src/<repo>/<path>`; open each with build.py --list):
  m3-sample.txt             gate M3 visual review: 30 class and 15 object files
  m4-sample.txt             gate M4 visual review: 30 component files (survey type `component`) and every state file
  exceptions.txt            every file with an exception (plan section 5: each exception is reviewed), once each: the
                            per-tier entries and the file-level entries for files the oracle renders and we do not
  m1-failing-tN.txt         sequence files failing tier N (gate M1), one list per tier that has failures
  m2-failing-tN.txt         mindmap, activity, JSON, YAML and WBS files failing tier N (gate M2)
  direction.txt             graph T2 axis changes and same-rank failures (requires fresh corpus scorecards)
  scale.txt                 the owners' width-fit T1 failures and layout/T3 review cases

Families are read per image (decision 1368): a file with a description image and a sequence image is in the component
pool for the first and in the M1 list when the second fails. --out removes only `.txt` files that carry this tool's own
header line (files it wrote), never another file in the folder.

Selection rule of the M3/M4 samples, per pool:
  pools     class = scorecard type CLASS with survey type `class`; object = CLASS with survey type `object`;
            component = scorecard type DESCRIPTION with survey type `component` (plan section 8, gate M4: 30
            component diagrams; decision 1368); state = STATE (all). The type is that of a graph image of the file.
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
from build import CONF, REVIEW_HEADER, SCALE_CASES, SCALE_LAYOUT_CASES, parse_exceptions  # noqa: E402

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


def units(case):
    """(family, diagram type, tiers) once per family and type the case has an image of; tiers maps t0..t3 to the
    result over those images only (the case's own tiers when it records no `perImage`, decision 1368)."""
    per = case.get("perImage")
    if not per:
        return [(case.get("family"), case.get("diagramType"), {t: case.get(t) for t in TIERS})]
    out = {}
    for im in per:
        u = out.setdefault((im.get("family"), im.get("diagramType")), {"t0": case.get("t0"), "t1": True, "t2": True,
                                                                         "t3": True})
        for t in ("t1", "t2", "t3"):
            u[t] = u[t] and bool(im.get(t))
    return [(f, d, tiers) for (f, d), tiers in out.items()]


def has_unit(case, family, dtype):
    return any(f == family and d == dtype for f, d, _ in units(case))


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
    def of(dtype, kind=None):
        return sorted(c for c, v in cases.items()
                      if has_unit(v, "GRAPH", dtype) and (kind is None or survey.get(c) == kind))
    return {
        "class": of("CLASS", "class"),
        "object": of("CLASS", "object"),
        "component": of("DESCRIPTION", "component"),
        "state": of("STATE"),
    }


def describe(cid, cases, exceptions):
    c = cases.get(cid)
    if c is None:
        tag = "not scored"
    else:
        f = failing(c)
        tag = "fails " + " ".join(t.upper() for t in f) if f else "passes"
    if cid in exceptions:
        tiers = sorted({t for e in exceptions[cid] for t in e["t"]})
        tag += ", exception " + (" ".join("T%d" % t for t in tiers) if tiers else "(file-level)")
        part = sorted({t for e in exceptions[cid] if e.get("p") for t in e["t"]})
        if part:
            tag += " (partial: " + " ".join("T%d" % t for t in part) + ")"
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
    m4 = [("component (survey type component), pool of %d" % len(p["component"]),
           pick(p["component"], cases, exceptions, 30, seed)),
          ("state, all of %d" % len(p["state"]), pick(p["state"], cases, exceptions, len(p["state"]), seed))]
    for name, parts, gate in (("m3-sample.txt", m3, "M3"), ("m4-sample.txt", m4, "M4")):
        lines = HEADER + ["# Gate %s visual review sample (plan section 8). Seed %s." % (gate, seed)]
        for title, ids in parts:
            lines += section(title, ids, cases, exceptions)
        out[name] = "\n".join(lines) + "\n"
    tiered = sorted(c for c, es in exceptions.items() if c in cases and any(e["t"] for e in es))
    # file-level entries for files not in the scorecard: the oracle renders them and we do not (a manifest file)
    unscored = sorted(c for c, es in exceptions.items() if c not in cases and c in survey and not any(e["t"] for e in es))
    lines = HEADER + ["# Every file with an exception in testdata/corpus/baseline/exceptions.md, once each."]
    if tiered:
        lines += section("per-tier exception (scored)", tiered, cases, exceptions)
    if unscored:
        lines += section("file-level exception (the oracle renders it, we do not; not scored)", unscored, cases,
                         exceptions)
    out["exceptions.txt"] = "\n".join(lines) + "\n"
    for gate, types in (("m1", ("SEQUENCE",)), ("m2", M2_TYPES)):
        for t in TIERS:
            lines = HEADER + ["# Gate %s: files failing %s (accepted exceptions marked)." % (gate.upper(), t.upper())]
            total = 0
            for ty in types:
                ids = sorted(c for c, v in cases.items()
                             if any(f == "RULE" and d == ty and tiers.get(t) is False for f, d, tiers in units(v)))
                if ids:
                    total += len(ids)
                    lines += section("%s failing %s" % (ty.lower(), t.upper()), ids, cases, exceptions)
            if total:
                out["%s-failing-%s.txt" % (gate, t)] = "\n".join(lines) + "\n"
    return out


def direction_outcomes(case):
    """Graph-image T2 under the current axis, the opposite axis and the historical default-TB policy."""
    graphs = [im for im in case.get("perImage") or [case] if im.get("family") == "GRAPH"]
    review = case.get("review", {})
    if case.get("perImage"):
        directions = [review.get(im["name"], {}).get("direction") for im in graphs]
    else:
        directions = [diag["direction"] for diag in review.values() if "direction" in diag]
    if len(directions) != len(graphs) or any(d is None for d in directions):
        raise ValueError("missing graph direction diagnostics")
    for im, d in zip(graphs, directions):
        if im["t2"] != (case["t0"] and d["t2UnderUsedAxis"]):
            raise ValueError("direction diagnostics disagree with T2")
    used = case["t0"] and all(d["t2UnderUsedAxis"] for d in directions)
    opposite = case["t0"] and all(d["t2UnderAlternative"] for d in directions)
    default_tb = case["t0"] and all(
        d["t2UnderAlternative"] if d["source"] == "inferred" and d["axis"] == "LR" else d["t2UnderUsedAxis"]
        for d in directions
    )
    return used, opposite, default_tb, any(d["sameRankViolations"] for d in directions)


def owner_lists(baseline, cases, exceptions):
    """Use corpus-run diagnostics for direction and the committed results for the fit review."""
    for cid, c in baseline.items():
        if c["rendered"] and any(f == "GRAPH" for f, _, _ in units(c)):
            current = cases.get(cid)
            if not current or not current["rendered"] or not any(f == "GRAPH" for f, _, _ in units(current)):
                raise ValueError("missing rendered graph case " + cid)
    axis, default, rank = set(), set(), set()
    gains, losses = 0, 0
    for cid, c in cases.items():
        if not c["rendered"] or not any(f == "GRAPH" for f, _, _ in units(c)):
            continue
        try:
            used, opposite, default_tb, same_rank_bad = direction_outcomes(c)
        except ValueError as e:
            raise ValueError(cid + ": " + str(e)) from e
        if used != opposite:
            axis.add(cid)
        if used != default_tb:
            default.add(cid)
            gains += default_tb
            losses += used
        if same_rank_bad:
            rank.add(cid)
    lines = HEADER + [REVIEW_HEADER + "direction",
                      "# Owner review (decisions 1370 and 1375).",
                      "# Opposite axis: %d changes. Undeclared means TB: %d gains, %d losses." % (
                          len(axis), gains, losses),
                      "# Same-rank failures under the scored axis: %d." % len(rank)]
    lines += section("axis-sensitive or same-rank failure", sorted(axis | default | rank), cases, exceptions)
    for cid in SCALE_CASES:
        if baseline.get(cid, {}).get("t1") is not False:
            raise ValueError("stale scale-width review entry: " + cid)
    scale = HEADER + [REVIEW_HEADER + "scale", "# Owner review (decisions 1370 and 1375)."]
    scale += section("width-fit T1 failures", SCALE_CASES, baseline, exceptions)
    scale += ["", "# Layout and T3 review"]
    for cid, (_, diagnosis) in SCALE_LAYOUT_CASES.items():
        scale += ["# %s: %s" % (cid.rsplit("/", 1)[-1], describe(cid, baseline, exceptions)),
                  "# " + diagnosis, ref(cid)]
    return {"direction.txt": "\n".join(lines) + "\n", "scale.txt": "\n".join(scale) + "\n"}


def load_corpus_run():
    cases = {}
    for path in sorted(CONF.glob("scorecard-corpus*.json")):
        current = json.loads(path.read_text(encoding="utf-8"))["cases"]
        if cases.keys() & current.keys():
            raise ValueError("duplicate corpus case in " + path.name)
        cases.update(current)
    return cases


def load():
    cases = json.loads((CORPUS / "baseline" / "scorecard.json").read_text(encoding="utf-8"))["cases"]
    with open(CORPUS / "manifest.csv", encoding="utf-8", newline="") as fh:
        survey = {r["repo"] + "/" + r["path"]: r["diagram_type"] for r in csv.DictReader(fh)}
    exceptions = parse_exceptions((CORPUS / "baseline" / "exceptions.md").read_text(encoding="utf-8"))
    return cases, survey, exceptions


def generated(path):
    """Whether a file was written by this tool: its first line is the tool's own header line."""
    try:
        with open(path, encoding="utf-8") as fh:
            return fh.readline().rstrip("\n") == HEADER[0]
    except (OSError, UnicodeDecodeError):
        return False


def stale_lists(out, lists):
    """The `.txt` files of `out` this tool wrote earlier and would not write now; never a file it did not write."""
    if not out.is_dir():
        return []
    return sorted(p.name for p in out.glob("*.txt") if p.name not in lists and generated(p))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="compare with the committed lists, write nothing")
    ap.add_argument("--out", default=str(OUT), help="output folder (default testdata/corpus/baseline/review)")
    a = ap.parse_args()
    baseline, survey, exceptions = load()
    lists = build_lists(baseline, survey, exceptions)
    try:
        lists.update(owner_lists(baseline, load_corpus_run(), exceptions))
    except (OSError, ValueError) as e:
        sys.exit(str(e) + "; run the corpus suites first")
    out = Path(a.out)
    stale = stale_lists(out, lists)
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
