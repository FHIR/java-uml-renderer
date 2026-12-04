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
    (otherwise the exception is stale), name only the tiers T0 to T3, give a cause, and carry a decision or spec
    reference that resolves (decision 1368: `decision NNNN` names a file of docs/decisions/, `docs/spec/x.md` an existing
    file, `section n` a heading of it). A T2 exception needs a failing graph image: rule-based failures are not
    exceptions (decisions 1348, 1366). An entry whose cause holds `(partial: also fails for <cause>)` is a partial
    exception: the file also fails the tier for a cause that is not accepted, so it is counted as failing (decision
    1368). Accepted failures are reported apart from failing ones, and the per-tier counts are printed raw and with the
    accepted files left out of the denominator;
  * file-level entries: every backticked span that is a path (holds a `/`, is no URL, does not start with `!`, `%` or
    `@`) must be a file of the manifest; other backticked words are not files and are not counted;
  * T2 by family counts each file once in every family it has an image of (the conformance scorecard records the
    family of each image of a multi-image file under `perImage`); T3 prints how many passes were not rasterised
    (`t3Skipped`, decision 1368);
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
    r"^-\s+`(?P<file>[^`]+)`\s+(?:—|--?)\s+(?P<tiers>T[0-3](?:\s*[,/]\s*T[0-3])*)\s*:\s*(?P<rest>.*)$")
# What looks like a per-tier entry: a file, a separator, then a word starting with T and a digit (catches `T22:`, `T4:`).
TIER_LIKE = re.compile(r"^-\s+`[^`]+`\s+(?:—|--?)\s+T\d")
REFERENCE = re.compile(r"decision\s+\d{4}|docs/spec/|spec/[\w.-]+\.md|decisions/\d{4}", re.I)
DECISION_REF = re.compile(r"(?:decisions?\s+|decisions/)(\d{4})", re.I)
SPEC_REF = re.compile(r"((?:docs/)?spec/[\w.-]+\.md)(?:\s+sections?\s+([\d.]+(?:\s*(?:,|and)\s*[\d.]+)*))?", re.I)
PARTIAL = re.compile(r"\(partial:\s*also fails for\s+[^)]+\)", re.I)
SEPARATOR = re.compile(r"\s+(?:—|--?)\s+")
DOCS = os.path.join(ROOT, "docs")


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
    t["t3Skipped"] = sum(1 for c in cases.values() if c.get("t3") and c.get("t3Skipped"))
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


def is_path(span):
    """Whether a backticked span of a file-level entry names a file: it holds a `/`, is no URL and is no directive."""
    return "/" in span and "://" not in span and not span.startswith(("!", "%", "@"))


def reference_problems(text, docs=None):
    """The references of an entry that do not resolve: `decision NNNN` with no docs/decisions/NNNN-*.md, a spec file
    that does not exist, a `section n` that is no heading of that spec."""
    docs = docs or DOCS
    out = []
    for num in DECISION_REF.findall(text):
        if not glob.glob(os.path.join(docs, "decisions", num + "-*.md")):
            out.append("decision %s does not exist" % num)
    for path, sections in SPEC_REF.findall(text):
        rel = path[len("docs/"):] if path.startswith("docs/") else path
        f = os.path.join(docs, rel)
        if not os.path.isfile(f):
            out.append("%s does not exist" % path)
            continue
        if sections:
            with open(f, encoding="utf-8") as fh:
                heads = [ln for ln in fh.read().splitlines() if ln.startswith("#")]
            for n in re.findall(r"\d+(?:\.\d+)*", sections):
                pat = re.compile(r"^#+\s+" + re.escape(n) + r"(?:[\s.]|$)")
                if not any(pat.match(h) for h in heads):
                    out.append("%s has no section %s" % (path, n))
    return out


def parse_exceptions(lines, docs=None):
    """Returns (file_level, tiered, errors): file_level is the set of paths named by file-level entries; tiered maps a
    key to {tier: cause}; errors are grammar problems (decision 1368: strict tiers, a cause, resolving references)."""
    file_level, tiered, errors = set(), {}, []
    for line in lines:
        m = TIER_ENTRY.match(line)
        if not m:
            if TIER_LIKE.match(line):
                errors.append("malformed tier list (T0 to T3 only, then a colon): " + line[:120])
                continue
            file_level.update(s for s in re.findall(r"`([^`]+)`", line) if is_path(s))
            continue
        key = m.group("file")
        tiers = [t.lower() for t in re.findall(r"T[0-3]", m.group("tiers"))]
        rest = m.group("rest").strip()
        parts = SEPARATOR.split(rest)
        if not REFERENCE.search(rest):
            errors.append("exception without a decision or spec reference: " + line[:120])
        elif len(parts) < 2 or not re.search(r"\w", parts[0]) or REFERENCE.match(parts[0].strip()):
            errors.append("exception without a cause (cause, then a separator, then the reference): " + line[:120])
        errors += ["%s: %s" % (key, p) for p in reference_problems(rest, docs)]
        for t in tiers:
            if t in tiered.setdefault(key, {}):
                errors.append("%s lists %s twice" % (key, t.upper()))
            tiered[key][t] = rest
    return file_level, tiered, errors


def is_partial(cause):
    """A partial exception (decision 1368): the cause says the file also fails the tier for a cause not accepted."""
    return bool(PARTIAL.search(cause or ""))


def exception_keys():
    file_level, tiered, _ = parse_exceptions(entry_lines())
    return file_level | set(tiered)


def manifest_keys():
    with open(os.path.join(CORPUS, "manifest.csv"), encoding="utf-8", newline="") as fh:
        return {row["repo"] + "/" + row["path"] for row in csv.DictReader(fh)}


def check_file_level(file_level, manifest):
    """File-level entries must name manifest files (decision 1368)."""
    if manifest is None:
        return []
    return ["file-level exception names a path that is not in the corpus manifest: " + k
            for k in sorted(file_level) if k not in manifest]


def units(key, case):
    """The family units of a case: (family, diagram type, t2) once per family (and type) it has an image of. A file
    with images of two families counts once in each; it passes T2 there when all its images of that family pass."""
    per = case.get("perImage")
    if not per:
        return [(case.get("family") or "?", case.get("diagramType") or "?", bool(case.get("t2")))]
    out = {}
    for im in per:
        u = (im.get("family") or "?", im.get("diagramType") or "?")
        out[u] = out.get(u, True) and bool(im.get("t2")) and bool(case.get("t0"))
    return [(f, d, ok) for (f, d), ok in out.items()]


def check_tier_exceptions(cases, tiered):
    """Problems of the per-tier entries against the union: not in the corpus, not scored, listed tier passes, a T2
    exception with no failing graph image."""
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
            elif t == "t2" and not any(f == "GRAPH" and not ok for f, _, ok in units(key, case)):
                problems.append("T2 exception for %s, whose T2 failure is rule-based (graph T2 only, decisions 1348, "
                                "1366)" % key)
    return problems


def tier_counts(cases, tiered):
    """Per tier: (pass, accepted, partial, failing). A partial exception's file still counts as failing; failing
    includes it (so pass + accepted + failing = cases)."""
    out = {}
    n = len(cases)
    for k in TIERS:
        acc = part = 0
        for key, tiers in tiered.items():
            case = cases.get(key)
            if case is None or k not in tiers or case[k]:
                continue
            if is_partial(tiers[k]):
                part += 1
            else:
                acc += 1
        p = sum(1 for c in cases.values() if c[k])
        out[k] = (p, acc, part, n - p - acc)
    return out


def tier_report(cases, tiered, label):
    """Prints per-tier counts: raw, accepted (failing with an exception), partial (an exception that leaves another
    cause, still failing), failing, and the rate with the accepted files taken out of the denominator. T3 says how many
    of its passes were not rasterised."""
    n = len(cases)
    print("%s (%d cases)" % (label, n))
    print("  tier  pass   accepted  failing  raw rate   rate without accepted")
    for k, (p, acc, part, fail) in tier_counts(cases, tiered).items():
        extra = ""
        if part:
            extra = "   [accepted %d, partial %d, failing %d (+%d partial) = %d not accepted]" % (
                acc, part, fail - part, part, fail)
        if k == "t3":
            skipped = sum(1 for c in cases.values() if c.get("t3") and c.get("t3Skipped"))
            if skipped:
                extra += "   [passed (not rasterised: %d skipped)]" % skipped
        print("  %-4s %5d  %8d  %7d  %7.2f%%  %7.2f%% (%d of %d)%s" % (
            k.upper(), p, acc, fail, 100.0 * p / n if n else 0.0,
            100.0 * p / (n - acc) if n - acc else 0.0, p, n - acc, extra))


def family_groups(cases, tiered):
    """group name -> [pass, accepted, partial, total] over the family units of the files that produced an image. Only
    a graph unit can be accepted (graph T2 exceptions only, decision 1348)."""
    groups = {}
    for key, c in cases.items():
        if not c["rendered"]:
            continue
        exc = tiered.get(key, {}).get("t2")
        for fam, dtype, ok in units(key, c):
            names = [fam, fam + " / " + dtype]
            for g in names:
                row = groups.setdefault(g, [0, 0, 0, 0])
                row[3] += 1
                if ok:
                    row[0] += 1
                elif exc is not None and fam == "GRAPH":
                    row[2 if is_partial(exc) else 1] += 1
    return groups


def family_t2(cases, tiered):
    """T2 by layout family and diagram type (the owner's bar question, 1348 item 3). A file counts once in each family
    it has an image of (decision 1368 item 1)."""
    groups = family_groups(cases, tiered)
    print("T2 by family (files that produced an image; a file with images of two families counts in each):")
    for g in sorted(groups):
        p, acc, part, total = groups[g]
        print("  %-26s %4d of %4d  (accepted %d, failing %d%s)" % (
            g, p, total, acc, total - p - acc, ", of them partial %d" % part if part else ""))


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
    manifest = manifest_keys() if os.path.isfile(os.path.join(CORPUS, "manifest.csv")) else None
    uncovered = [k for k in oracle_ok_files() if k not in cases and k not in allowed]
    problems += ["not scored and not an exception: " + k for k in uncovered]
    problems += grammar
    problems += check_tier_exceptions(cases, tiered)
    problems += check_file_level(file_level, manifest)

    print("union: %s" % totals(cases))
    print("union, files that produced an image only: %s" % rendered_tiers(cases))
    print("baseline header: %s ; baseline cases: %s" % (base["totals"], totals(base["cases"])))
    named = {k for k in allowed if manifest is None or k in manifest}
    partial = sum(1 for t in tiered.values() for c in t.values() if is_partial(c))
    print("exceptions listed: %d corpus files (%d file-level only, %d per-tier entries covering %d tiers, %d partial)" % (
        len(named), len(named - set(tiered)), len(tiered), sum(len(t) for t in tiered.values()), partial))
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
