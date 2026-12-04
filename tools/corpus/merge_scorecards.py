#!/usr/bin/env python3
"""Merge the per-suite corpus scorecards into the committed corpus baseline, and check coverage.

The conformance suites each score the corpus files they select and write
`org.hl7.fhir.uml.conformance/target/conformance/scorecard-corpus*.json` when the unit tests run with
`UML_CORPUS_DIR` set (see AGENTS.md). The committed `testdata/corpus/baseline/scorecard.json` is the union
of those files. This tool builds the union, so the baseline is reproducible from committed code.

    python3 tools/corpus/merge_scorecards.py             # check: coverage, double counting, ratchet (read-only)
    python3 tools/corpus/merge_scorecards.py --approve   # rewrite the baseline from the union

Checks (exit status 1 when any fails; nothing is written unless --approve):
  * a corpus file in two suites is an error (double counting);
  * every non-duplicate corpus file whose stored oracle.json has status `ok` must be in the union, or be listed in
    `testdata/corpus/baseline/exceptions.md` (a line `- `repo/path` ...` naming it);
  * ratchet: no baseline case may be missing from the union or drop a tier (T0 to T3). --approve is refused while
    the ratchet fails unless --force is given (the same change must then say why).

Standard library only. Never runs the oracle.
"""
import argparse
import csv
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CORPUS = os.path.join(ROOT, "testdata", "corpus")
BASELINE = os.path.join(CORPUS, "baseline", "scorecard.json")
EXCEPTIONS = os.path.join(CORPUS, "baseline", "exceptions.md")
TARGET = os.path.join(ROOT, "org.hl7.fhir.uml.conformance", "target", "conformance")
TIERS = ("t0", "t1", "t2", "t3")


def load_union(target):
    files = sorted(glob.glob(os.path.join(target, "scorecard-corpus*.json")))
    if not files:
        sys.exit("no scorecard-corpus*.json in %s: run the unit tests with UML_CORPUS_DIR set first" % target)
    cases, owner, errors = {}, {}, []
    for f in files:
        name = os.path.basename(f)[len("scorecard-"):-len(".json")]
        for key, case in json.load(open(f, encoding="utf-8"))["cases"].items():
            if key in cases:
                errors.append("double counted: %s (in %s and %s)" % (key, owner[key], name))
            cases[key] = case
            owner[key] = name
    return cases, owner, errors


def totals(cases):
    t = {"cases": len(cases), "rendered": sum(1 for c in cases.values() if c["rendered"])}
    for k in TIERS:
        t[k] = sum(1 for c in cases.values() if c[k])
    return t


def rendered_tiers(cases):
    """The tier counts of the files that produced an image: the image-free error files pass the tiers vacuously
    (exceptions.md), so a release-bar figure is read from here, not from the totals."""
    drawn = [c for c in cases.values() if c["rendered"]]
    t = {"rendered": len(drawn)}
    for k in TIERS:
        t[k] = sum(1 for c in drawn if c[k])
    return t


def exception_keys():
    keys = set()
    if os.path.isfile(EXCEPTIONS):
        for line in open(EXCEPTIONS, encoding="utf-8"):
            if line.startswith("- "):
                keys.update(re.findall(r"`([^`]+)`", line))
    return keys


def oracle_ok_files():
    out = []
    with open(os.path.join(CORPUS, "manifest.csv"), encoding="utf-8", newline="") as fh:
        for row in csv.DictReader(fh):
            if row["duplicate_of"]:
                continue
            key = row["repo"] + "/" + row["path"]
            j = os.path.join(CORPUS, "official", key, "oracle.json")
            if os.path.isfile(j) and json.load(open(j, encoding="utf-8")).get("status") == "ok":
                out.append(key)
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--approve", action="store_true", help="rewrite the baseline from the union")
    ap.add_argument("--force", action="store_true", help="with --approve: write although the ratchet fails")
    ap.add_argument("--target", default=TARGET, help="directory holding the per-suite scorecards")
    args = ap.parse_args()

    cases, _, problems = load_union(args.target)
    base = json.load(open(BASELINE, encoding="utf-8"))
    ratchet = []
    for key, old in base["cases"].items():
        new = cases.get(key)
        if new is None:
            ratchet.append("missing from this run: " + key)
            continue
        for k in TIERS:
            if old[k] and not new[k]:
                ratchet.append("%s dropped %s" % (key, k.upper()))
    allowed = exception_keys()
    uncovered = [k for k in oracle_ok_files() if k not in cases and k not in allowed]
    problems += ["not scored and not an exception: " + k for k in uncovered]

    print("union: %s" % totals(cases))
    print("union, files that produced an image only: %s" % rendered_tiers(cases))
    print("baseline header: %s ; baseline cases: %s" % (base["totals"], totals(base["cases"])))
    print("exceptions listed: %d" % len(allowed))
    for p in problems + ratchet:
        print("FAIL " + p)
    if args.approve:
        if ratchet and not args.force:
            sys.exit("ratchet fails; not writing the baseline (--force to override)")
        if problems:
            sys.exit("coverage problems; not writing the baseline")
        out = dict(base)
        out["cases"] = dict(sorted(cases.items()))
        out["totals"] = totals(cases)
        with open(BASELINE, "w", encoding="utf-8") as fh:
            fh.write(json.dumps(out, indent=2, sort_keys=True, ensure_ascii=False))
        print("baseline written: %s" % out["totals"])
        return
    sys.exit(1 if problems or ratchet else 0)


if __name__ == "__main__":
    main()
