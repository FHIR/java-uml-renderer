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
  * per-tier exceptions (decision 1353): an entry `- `repo/path` — T1: cause — decision 13xx` accepts that failure of a
    scored file. It must name a file of the corpus manifest that is in the union, name a tier the file actually fails
    (otherwise the exception is stale), and carry a decision or spec reference. Accepted failures are reported apart
    from failing ones, and the per-tier counts are printed raw and with the accepted files left out of the denominator;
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

# One per-tier entry: "- `repo/path` — T1[, T2]: cause — reference" (an em dash, or " - ", between the parts).
# The first backticked span is the file; a line that does not match is a file-level entry (every backticked span in it
# is a file the scorecard need not hold).
TIER_ENTRY = re.compile(
    r"^-\s+`(?P<file>[^`]+)`\s+(?:—|--?)\s+(?P<tiers>T[0-3](?:\s*[,/]\s*T[0-3])*)\s*:\s*(?P<rest>.+)$")
REFERENCE = re.compile(r"decision\s+\d{4}|docs/spec/|spec/[\w.-]+\.md|decisions/\d{4}", re.I)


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


def entry_lines():
    """The entries of exceptions.md as single strings (an indented continuation line joins its entry)."""
    out = []
    open_entry = False
    fenced = False
    if os.path.isfile(EXCEPTIONS):
        with open(EXCEPTIONS, encoding="utf-8") as fh:
            lines = fh.read().splitlines()
        for line in lines:
            if line.startswith("```"):
                fenced = not fenced  # a fenced example of the grammar is not an entry
                open_entry = False
            elif fenced:
                continue
            elif line.startswith("- "):
                out.append(line)
                open_entry = True
            elif open_entry and line.startswith((" ", "\t")) and line.strip():
                out[-1] += " " + line.strip()
            else:
                open_entry = False
    return out


def parse_exceptions(lines):
    """Returns (file_level, tiered, errors): file_level is the set of keys of file-level entries; tiered maps a key to
    {tier: (cause, line)}; errors are grammar problems."""
    file_level, tiered, errors = set(), {}, []
    for line in lines:
        m = TIER_ENTRY.match(line)
        if not m:
            file_level.update(re.findall(r"`([^`]+)`", line))
            continue
        key = m.group("file")
        tiers = [t.lower() for t in re.findall(r"T[0-3]", m.group("tiers"))]
        rest = m.group("rest").strip()
        if not REFERENCE.search(rest):
            errors.append("exception without a decision or spec reference: " + line[:120])
        for t in tiers:
            if t in tiered.setdefault(key, {}):
                errors.append("%s lists %s twice" % (key, t.upper()))
            tiered[key][t] = rest
    return file_level, tiered, errors


def exception_keys():
    file_level, tiered, _ = parse_exceptions(entry_lines())
    return file_level | set(tiered)


def manifest_keys():
    with open(os.path.join(CORPUS, "manifest.csv"), encoding="utf-8", newline="") as fh:
        return {row["repo"] + "/" + row["path"] for row in csv.DictReader(fh)}


def check_tier_exceptions(cases, tiered):
    """Problems of the per-tier entries against the union: not in the corpus, not scored, listed tier passes."""
    problems = []
    manifest = manifest_keys() if os.path.isfile(os.path.join(CORPUS, "manifest.csv")) else None
    for key, tiers in sorted(tiered.items()):
        if manifest is not None and key not in manifest:
            problems.append("exception for a file that is not in the corpus manifest: " + key)
            continue
        case = cases.get(key)
        if case is None:
            problems.append("exception for a file that is not in the scorecard: " + key)
            continue
        for t in tiers:
            if case[t]:
                problems.append("stale exception: %s passes %s" % (key, t.upper()))
    return problems


def tier_report(cases, tiered, label):
    """Prints per-tier counts: raw, accepted (failing with an exception), failing, and the rate with the accepted
    files taken out of the denominator."""
    accepted = {k: 0 for k in TIERS}
    for key, tiers in tiered.items():
        case = cases.get(key)
        if case is None:
            continue
        for t in tiers:
            if not case[t]:
                accepted[t] += 1
    n = len(cases)
    print("%s (%d cases)" % (label, n))
    print("  tier  pass   accepted  failing  raw rate   rate without accepted")
    for k in TIERS:
        p = sum(1 for c in cases.values() if c[k])
        fail = n - p - accepted[k]
        print("  %-4s %5d  %8d  %7d  %7.2f%%  %7.2f%% (%d of %d)" % (
            k.upper(), p, accepted[k], fail, 100.0 * p / n if n else 0.0,
            100.0 * p / (n - accepted[k]) if n - accepted[k] else 0.0, p, n - accepted[k]))


def family_t2(cases, tiered):
    """T2 by layout family and, for the rule-based family, by diagram type (the owner's bar question, 1348 item 3)."""
    groups = {}
    for key, c in cases.items():
        if not c["rendered"]:
            continue
        fam = c.get("family") or "?"
        groups.setdefault(fam, []).append((key, c))
        if fam == "RULE":
            groups.setdefault("RULE / " + (c.get("diagramType") or "?"), []).append((key, c))
    print("T2 by family (files that produced an image):")
    for g in sorted(groups):
        rows = groups[g]
        p = sum(1 for _, c in rows if c["t2"])
        acc = sum(1 for k, c in rows if not c["t2"] and "t2" in tiered.get(k, {}))
        print("  %-22s %4d of %4d  (accepted %d, failing %d)" % (g, p, len(rows), acc, len(rows) - p - acc))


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
    file_level, tiered, grammar = parse_exceptions(entry_lines())
    allowed = file_level | set(tiered)
    uncovered = [k for k in oracle_ok_files() if k not in cases and k not in allowed]
    problems += ["not scored and not an exception: " + k for k in uncovered]
    problems += grammar
    problems += check_tier_exceptions(cases, tiered)

    print("union: %s" % totals(cases))
    print("union, files that produced an image only: %s" % rendered_tiers(cases))
    print("baseline header: %s ; baseline cases: %s" % (base["totals"], totals(base["cases"])))
    print("exceptions listed: %d files (%d file-level, %d per-tier entries covering %d tiers)" % (
        len(allowed), len(file_level - set(tiered)), len(tiered), sum(len(t) for t in tiered.values())))
    tier_report(cases, tiered, "tiers, all scored cases")
    tier_report({k: c for k, c in cases.items() if c["rendered"]}, tiered, "tiers, files that produced an image")
    family_t2(cases, tiered)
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
