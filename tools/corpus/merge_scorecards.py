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
  * per-tier exceptions (decision 1353; strict grammar of decision 1369 S4, `parse_entry`, shared with the review
    viewer): an entry `- `repo/path` — T1: cause — decision 13xx` accepts that failure of a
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
  * T2 by family counts each file once in every row (family, family / type) it has an image in, passing there when
    all its images of that row pass (the conformance scorecard records the family of each image of a multi-image file
    under `perImage`). The overall T2 counts are per case: a T2 exception accepts a case only when every failing image
    of it is a graph image, else the case is partial and failing (decision 1369 S3); T3 prints how many passes were not rasterised
    (`t3Skipped`, decision 1368);
  * ratchet: no baseline case may be missing from the union or drop a tier (T0 to T3), and no T2 family row may pass
    fewer units than in the baseline (image-level, decision 1369). --approve is refused while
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

# One per-tier entry: "- `repo/path` — T1[, T2]: cause — reference[, reference]" (an em dash, " -- " or " - " between the
# parts). The tier tokens are case-insensitive (`t2` is T2) here and in the review viewer, which imports parse_entry.
# The first backticked span is the file; an entry that names files and then a tier-like token but does not match is
# an error, never a file-level waiver; any other entry is file-level (every backticked path in it is a file the
# scorecard need not hold). Decision 1369 S4.
TIER_ENTRY = re.compile(
    r"^-\s+`(?P<file>[^`]+)`\s+(?:—|--?)\s+(?P<tiers>[Tt][0-3](?:\s*[,/]\s*[Tt][0-3])*)\s*:\s*(?P<rest>.*)$")
# What looks like a per-tier entry: backticked files, an optional separator, then T and a digit (`T22:`, `t4:`, `T2 x`,
# two files sharing `T2:`).
TIER_LIKE = re.compile(r"^-\s+`[^`]+`(?:\s*(?:,|and|&)\s*`[^`]+`)*\s*(?:(?:—|--?)\s*)?[Tt]\d")
# One reference of the reference part: `decision NNNN` (exactly four digits) with optional qualifiers (`item 5`,
# `item (a)`, `section 2`, `owner decision 1`), or a repository file `docs/...` (an optional `#anchor`) with optional
# `section n` / `sections n and m`; either may end in one parenthetical remark.
REF_ITEM = re.compile(
    r"^(?:decision\s+(?P<num>\d{4})(?![\d\w])(?:\s+(?:item|section|owner decision)\s+[\w().]+)*"
    r"|(?P<path>docs/[\w./-]+)(?:#[\w.-]+)?(?:\s+sections?\s+(?P<sections>[\d.]+(?:\s*(?:,|and)\s*[\d.]+)*))?)"
    r"(?:\s+\([^)]*\))?$", re.I)
PARTIAL = re.compile(r"\(partial:\s*also fails for\s+[^)\s][^)]*\)", re.I)
PARTIAL_LIKE = re.compile(r"\(\s*partial\b", re.I)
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


def entry_lines(text=None):
    """The entries of exceptions.md (or of `text`) as single strings (an indented continuation line joins its entry; a
    fenced block is skipped)."""
    out = []
    open_entry = False
    fenced = False
    if text is None and os.path.isfile(EXCEPTIONS):
        with open(EXCEPTIONS, encoding="utf-8") as fh:
            text = fh.read()
    if text is not None:
        for line in text.splitlines():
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


def split_references(refs):
    """The items of a reference part: split at commas and semicolons outside parentheses."""
    out, depth, cur = [], 0, ""
    for ch in refs:
        depth += ch == "("
        depth -= ch == ")"
        if ch in ",;" and depth == 0:
            out.append(cur.strip())
            cur = ""
        else:
            cur += ch
    out.append(cur.strip())
    return out


def reference_problems(refs, docs=None):
    """The problems of a reference part (decision 1369 S4): every item must be a reference (REF_ITEM); `decision NNNN`
    needs docs/decisions/NNNN-*.md; a `docs/...` path must be an existing file of the repository; a `section n` must be
    a heading of it. An empty list means the part is well formed and resolves."""
    docs = docs or DOCS
    out = []
    for ref in split_references(refs):
        m = REF_ITEM.match(ref)
        if not m:
            out.append("not a reference (decision NNNN or an existing docs/ file): %r" % ref[:80])
            continue
        if m.group("num"):
            if not glob.glob(os.path.join(docs, "decisions", m.group("num") + "-*.md")):
                out.append("decision %s does not exist" % m.group("num"))
            continue
        path = m.group("path")
        f = os.path.join(docs, path[len("docs/"):])
        if not os.path.isfile(f):
            out.append("%s does not exist" % path)
            continue
        if m.group("sections"):
            with open(f, encoding="utf-8") as fh:
                heads = [ln for ln in fh.read().splitlines() if ln.startswith("#")]
            for n in re.findall(r"\d+(?:\.\d+)*", m.group("sections")):
                pat = re.compile(r"^#+\s+" + re.escape(n) + r"(?:[\s.]|$)")
                if not any(pat.match(h) for h in heads):
                    out.append("%s has no section %s" % (path, n))
    return out


def parse_entry(line, docs=None):
    """One entry of exceptions.md (decision 1369 S4), shared with tools/review/build.py. Returns one of
    ("tier", file, [tiers as "t0".."t3"], rest, partial), ("file", [paths]) or ("error", message). A per-tier entry is
    `- `file` SEP tiers: cause SEP references`: the cause is everything before the last separator and must hold a
    word; the references after it must all resolve; a partial marker must name the other cause. An entry that looks
    tiered and does not match is an error."""
    m = TIER_ENTRY.match(line)
    if not m:
        if TIER_LIKE.match(line):
            return ("error", "malformed tier list (one file, a separator, T0 to T3, then a colon): " + line[:120])
        return ("file", [s for s in re.findall(r"`([^`]+)`", line) if is_path(s)])
    key = m.group("file")
    tiers = [t.lower() for t in re.findall(r"[Tt][0-3]", m.group("tiers"))]
    rest = m.group("rest").strip()
    rest_sp = " " + rest  # a separator right after the colon still separates (an empty cause)
    seps = list(SEPARATOR.finditer(rest_sp))
    if not seps:
        if not reference_problems(rest, docs):
            return ("error", "exception without a cause (cause, then a separator, then the reference): " + line[:120])
        return ("error", "exception without a decision or spec reference: " + line[:120])
    cause, refs = rest_sp[:seps[-1].start()].strip(), rest_sp[seps[-1].end():].strip()
    if not re.search(r"\w", cause) or REF_ITEM.match(cause):
        return ("error", "exception without a cause (cause, then a separator, then the reference): " + line[:120])
    problems = reference_problems(refs, docs) if refs else ["no reference after the last separator"]
    if problems:
        return ("error", "%s: %s" % (key, "; ".join(problems)))
    partial = bool(PARTIAL.search(cause))
    if PARTIAL_LIKE.search(cause) and not partial:
        return ("error", "%s: a partial marker must read (partial: also fails for <cause>)" % key)
    if len(set(tiers)) != len(tiers):
        return ("error", "%s lists a tier twice" % key)
    return ("tier", key, tiers, rest, partial)


def parse_exceptions(lines, docs=None):
    """Returns (file_level, tiered, errors): file_level is the set of paths named by file-level entries; tiered maps a
    key to {tier: cause}; errors are grammar problems (decisions 1368, 1369: strict tiers, a cause, resolving
    references). An entry with an error excuses nothing."""
    file_level, tiered, errors = set(), {}, []
    for line in lines:
        e = parse_entry(line, docs)
        if e[0] == "error":
            errors.append(e[1])
        elif e[0] == "file":
            file_level.update(e[1])
        else:
            _, key, tiers, rest, _ = e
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
    """The image units of a case: (family, diagram type, t2) per image (one for a case without `perImage`). An image
    passes T2 when it does and the case passes T0."""
    per = case.get("perImage")
    if not per:
        return [(case.get("family") or "?", case.get("diagramType") or "?", bool(case.get("t2")))]
    return [(im.get("family") or "?", im.get("diagramType") or "?", bool(im.get("t2")) and bool(case.get("t0")))
            for im in per]


def row_units(key, case):
    """The family-row units of a case (decision 1369 S3): row name -> (passes, family). A case contributes one unit to
    each row it has an image in (`GRAPH`, `GRAPH / CLASS`, ...): a file with a state and a class image is one file in
    the `GRAPH` row, which it passes only when both images pass, and one in each of the two type rows."""
    rows = {}
    for fam, dtype, ok in units(key, case):
        for g in (fam, fam + " / " + dtype):
            rows[g] = (rows.get(g, (True, fam))[0] and ok, fam)
    return rows


def t2_accepted(case, cause):
    """Whether a T2 exception accepts a failing case (decision 1369 S3): the exception is full (not partial) and every
    failing image of the case is a graph image (only graph T2 failures can be excepted, decision 1348)."""
    if cause is None or is_partial(cause):
        return False
    return all(f == "GRAPH" for f, _, ok in units(None, case) if not ok)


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
    """Per tier: (pass, accepted, partial, failing), per case. A partial exception's file still counts as failing;
    failing includes it (so pass + accepted + failing = cases). A T2 exception of a case that also has a failing
    non-graph image does not accept the case: it is counted as partial, and failing (decision 1369 S3)."""
    out = {}
    n = len(cases)
    for k in TIERS:
        acc = part = 0
        for key, tiers in tiered.items():
            case = cases.get(key)
            if case is None or k not in tiers or case[k]:
                continue
            if is_partial(tiers[k]) or k == "t2" and not t2_accepted(case, tiers[k]):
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
    """group name -> [pass, accepted, partial, total] over the row units (row_units) of the files that produced an
    image. Only a graph row can be accepted (graph T2 exceptions only, decision 1348)."""
    groups = {}
    for key, c in cases.items():
        if not c["rendered"]:
            continue
        exc = tiered.get(key, {}).get("t2")
        for g, (ok, fam) in row_units(key, c).items():
            row = groups.setdefault(g, [0, 0, 0, 0])
            row[3] += 1
            if ok:
                row[0] += 1
            elif exc is not None and fam == "GRAPH":
                row[2 if is_partial(exc) else 1] += 1
    return groups


def family_ratchet(base_cases, cases):
    """Image-level non-regression (decision 1369): no family row may pass fewer units than in the baseline, so a drop
    inside a multi-image case whose case-level T2 already failed is caught too."""
    old = family_groups(base_cases, {})
    new = family_groups(cases, {})
    return ["T2 family %s: %d units pass, %d in the baseline" % (g, new.get(g, [0])[0], row[0])
            for g, row in sorted(old.items()) if new.get(g, [0])[0] < row[0]]


def family_t2(cases, tiered):
    """T2 by layout family and diagram type (the owner's bar question, 1348 item 3). A file counts once in each family
    it has an image of (decision 1368 item 1)."""
    groups = family_groups(cases, tiered)
    print("T2 by family (files that produced an image; a file counts once in each row it has an image in):")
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
    ratchet += family_ratchet(base["cases"], cases)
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
