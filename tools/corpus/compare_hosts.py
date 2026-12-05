#!/usr/bin/env python3
"""Compare two hosts' corpus results: tiers, per-file T2/T3 differences and our output bytes (decision 1397).

Plan section 8, WP-7.3: on Linux, macOS and Windows, T0 and T1 must be identical and T2 differences explained by
fonts. Each side is the result of one corpus run (`UML_CORPUS_DIR=... ./mvnw verify`):

  * a directory holding the per-suite `scorecard-corpus*.json` and, from decision 1397 on, `digests-corpus*.json`
    (`org.hl7.fhir.uml.conformance/target/conformance/`, or a copy of it brought back from another machine); or
  * one merged scorecard file (the committed `testdata/corpus/baseline/scorecard.json`, a per-host baseline
    `testdata/corpus/baseline/hosts/<host id>.json`, or a `host-baseline-<host id>.json` candidate). A file has no
    digests; name the directory holding them with --digests-a / --digests-b.

    python3 tools/corpus/compare_hosts.py MAC_DIR LINUX_DIR
    python3 tools/corpus/compare_hosts.py testdata/corpus/baseline/scorecard.json WIN_DIR --digests-a MAC_DIR
    python3 tools/corpus/compare_hosts.py A B --list 100 --json report.json

Font metrics modes. Each side is either a default run (`fontMetrics: jdk`: text measured with the JDK's font system,
`target/conformance/`) or the opt-in built-in metrics corpus report (`fontMetrics: builtin`: run with
`-Dconformance.builtInFontMetrics=true`, decisions 1396 and 1402, which writes to
`target/conformance/built-in-font-metrics/`). Both sides must have the same mode; comparing a jdk run with a builtin
run is unusable input (exit status 2).

Reported: the two hosts and the mode; cases scored on one side only; T0/T1 differences per case and per named image
(there must be none); T2 and T3 pass differences per file, each T2 one marked by whether our SVGs of that file are
byte-identical on both hosts (then the difference comes from the oracle's output, else from our measurement); and the
images whose bytes differ. The last line is the verdict, by mode:

  jdk      VERDICT: FAIL when T0/T1 differ, the scored cases differ, or two runs on the same host id differ in bytes
                    (the output must be deterministic); VERDICT: PASS otherwise. Byte differences between two hosts
                    are expected (their fonts differ) and reported, not failed.
  builtin  VERDICT: FAIL when T0/T1 differ, the scored cases differ, a side has no digests, or any image differs in
                    bytes or exists on one side only, on any two hosts; VERDICT: PASS otherwise. A PASS between two
                    hosts is the WP-7.4 cross-host gate: built-in-mode output byte-identical across hosts.

Exit status 0 for PASS, 1 for FAIL, 2 for unusable input. Standard library only; never runs the oracle.
"""
import argparse
import glob
import json
import os
import sys

TIERS = ("t0", "t1", "t2", "t3")


class Side:
    """One host's results: cases, host block, T3 raster host, digests (or None) and the font metrics mode."""

    def __init__(self, label, cases, oracle, digests, modes, digest_host):
        self.label = label
        self.cases = cases
        self.oracle = oracle or {}
        self.digests = digests
        self.modes = modes
        self.digest_host = digest_host

    @property
    def host(self):
        h = self.oracle.get("host")
        return h if isinstance(h, dict) else {}

    @property
    def host_id(self):
        return self.host.get("id") or self.digest_host

    @property
    def mode(self):
        """The font metrics mode: from the digest manifests and the scorecards' host block; `jdk` when neither
        records one (a scorecard before decision 1397). Several modes are joined with commas (unusable input)."""
        modes = set(self.modes)
        if self.host.get("fontMetrics"):
            modes.add(self.host["fontMetrics"])
        return ",".join(sorted(modes)) if modes else "jdk"


def read_json(path):
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def load_digests(directory):
    """(images {case: {image: sha256}}, fontMetrics modes, host id) of the digest manifests in a directory, or
    (None, set(), None) when it holds none."""
    files = sorted(glob.glob(os.path.join(directory, "digests-corpus*.json")))
    if not files:
        return None, set(), None
    images, modes, host = {}, set(), None
    for f in files:
        doc = read_json(f)
        if doc.get("algorithm", "sha256") != "sha256":
            raise ValueError("%s: unknown digest algorithm %r" % (f, doc.get("algorithm")))
        modes.add(doc.get("fontMetrics") or "jdk")
        host = host or doc.get("hostId")
        for key, per in doc.get("images", {}).items():
            images.setdefault(key, {}).update(per)
    return images, modes, host


def load_side(path, digests_dir=None):
    """A Side from a result directory or a merged scorecard file."""
    if os.path.isdir(path):
        files = sorted(glob.glob(os.path.join(path, "scorecard-corpus*.json")))
        if not files:
            raise ValueError("%s holds no scorecard-corpus*.json" % path)
        cases, oracle = {}, None
        for f in files:
            card = read_json(f)
            oracle = oracle or card.get("oracle", {})
            cases.update(card.get("cases", {}))
        digests, modes, dhost = load_digests(digests_dir or path)
    elif os.path.isfile(path):
        card = read_json(path)
        cases, oracle = card.get("cases", {}), card.get("oracle", {})
        digests, modes, dhost = load_digests(digests_dir) if digests_dir else (None, set(), None)
    else:
        raise ValueError("no such file or directory: %s" % path)
    return Side(path, cases, oracle, digests, modes, dhost)


def passes(record, tier):
    """Whether a case or image record passes a tier (a legacy skipped T3 is a placeholder, not a pass)."""
    return bool(record.get(tier)) and (tier != "t3" or not (
        record.get("t3Skipped") or record.get("t3Status") == "skipped"))


def named_images(case):
    return {i["name"]: i for i in case.get("perImage") or () if i.get("name")}


def tier_differences(a, b, tiers):
    """[(case, image or None, tier, a passes, b passes)] for the cases scored on both sides."""
    out = []
    for key in sorted(a.cases.keys() & b.cases.keys()):
        ca, cb = a.cases[key], b.cases[key]
        for t in tiers:
            if passes(ca, t) != passes(cb, t):
                out.append((key, None, t, passes(ca, t), passes(cb, t)))
        ia, ib = named_images(ca), named_images(cb)
        for name in sorted(ia.keys() & ib.keys()):
            for t in tiers:
                if passes(ia[name], t) != passes(ib[name], t) and t != "t0":
                    out.append((key, name, t, passes(ia[name], t), passes(ib[name], t)))
    return out


def byte_differences(a, b):
    """(compared, differing [(case, image)], only_a [(case, image)], only_b [(case, image)]) over the cases scored
    on both sides, or None when a side has no digests."""
    if a.digests is None or b.digests is None:
        return None
    compared, differing, only_a, only_b = 0, [], [], []
    for key in sorted(a.cases.keys() & b.cases.keys()):
        da, db = a.digests.get(key, {}), b.digests.get(key, {})
        for name in sorted(da.keys() | db.keys()):
            if name not in db:
                only_a.append((key, name))
            elif name not in da:
                only_b.append((key, name))
            else:
                compared += 1
                if da[name] != db[name]:
                    differing.append((key, name))
    return compared, differing, only_a, only_b


def file_bytes_identical(a, b, key):
    """True when our SVGs of a file are byte-identical on both sides, False when they differ, None when unknown."""
    if a.digests is None or b.digests is None or key not in a.digests or key not in b.digests:
        return None
    return a.digests[key] == b.digests[key]


def word(ok):
    return "pass" if ok else "fail"


def show(title, items, limit, fmt=None):
    print("%s: %d" % (title, len(items)))
    for item in items[:limit]:
        print("  " + (fmt(item) if fmt else str(item)))
    if len(items) > limit:
        print("  ... and %d more" % (len(items) - limit))


def describe_host(side):
    h = side.host
    if h:
        keys = ("os", "osVersion", "arch", "javaVendor", "javaVersion", "fontFamiliesHash", "fontMetrics",
                "fontMetricsHash", "oracleVersion", "oracleOsDetail", "oracleFontListHash")
        return "%s  %s" % (h.get("id"), ", ".join("%s=%s" % (k, h.get(k)) for k in keys if h.get(k) is not None))
    t3 = side.oracle.get("t3Host") or {}
    return "no host id (legacy scorecard): raster %s; oracle %s, fonts %s" % (
        json.dumps(t3, sort_keys=True), side.oracle.get("version"), side.oracle.get("fontListHash"))


def compare(a, b, limit=40):
    """Prints the report; returns (passed, report dict)."""
    mode = a.mode
    builtin = mode == "builtin"
    print("A: %s" % a.label)
    print("   host %s" % describe_host(a))
    print("   font metrics %s; digests %s" % (a.mode, "yes" if a.digests is not None else "no"))
    print("B: %s" % b.label)
    print("   host %s" % describe_host(b))
    print("   font metrics %s; digests %s" % (b.mode, "yes" if b.digests is not None else "no"))
    same_host = bool(a.host_id) and a.host_id == b.host_id
    if same_host:
        print("same host id: every difference below is run-to-run, not host-to-host")
    if builtin:
        print("mode builtin: our output must be byte-identical on every host (WP-7.4 cross-host gate)")
    else:
        print("mode jdk: our output depends on the host's fonts; byte differences between hosts are expected")

    only_a = sorted(a.cases.keys() - b.cases.keys())
    only_b = sorted(b.cases.keys() - a.cases.keys())
    show("cases scored on A only", only_a, limit)
    show("cases scored on B only", only_b, limit)

    fmt = lambda d: "%s%s: %s A %s, B %s" % (d[0], "#" + d[1] if d[1] else "", d[2].upper(), word(d[3]), word(d[4]))
    t01 = tier_differences(a, b, ("t0", "t1"))
    show("T0/T1 differences (must be none)", t01, limit, fmt)

    t2 = [d for d in tier_differences(a, b, ("t2",)) if d[1] is None]
    origin = {True: "our SVGs identical on both hosts: the oracle output differs",
              False: "our SVGs differ: our text measurement differs",
              None: "no digests"}
    t2_cause = {}
    for d in t2:
        t2_cause[d[0]] = file_bytes_identical(a, b, d[0])
    show("T2 differences by file", t2, limit, lambda d: fmt(d) + "  [" + origin[t2_cause[d[0]]] + "]")
    t2_images = [d for d in tier_differences(a, b, ("t2",)) if d[1] is not None]
    if t2_images:
        show("T2 differences by image of multi-image files", t2_images, limit, fmt)
    t3 = [d for d in tier_differences(a, b, ("t3",)) if d[1] is None]
    show("T3 differences by file", t3, limit, fmt)

    raw = byte_differences(a, b)
    if raw is None:
        print("bytes: not compared (a side has no digests-corpus*.json)")
    else:
        compared, differing, img_a, img_b = raw
        print("bytes: %d images compared, %d identical, %d differ; %d images on A only, %d on B only" % (
            compared, compared - len(differing), len(differing), len(img_a), len(img_b)))
        show("images whose bytes differ", differing, limit, lambda d: "%s#%s" % d)
        if img_a or img_b:
            show("images on one side only", [*img_a, *img_b], limit, lambda d: "%s#%s" % d)

    reasons = []
    if t01:
        reasons.append("%d T0/T1 differences" % len(t01))
    if only_a or only_b:
        reasons.append("%d cases scored on one side only" % (len(only_a) + len(only_b)))
    if raw is None and builtin:
        reasons.append("bytes not compared: built-in font metrics need digests-corpus*.json on both sides")
    if raw is not None:
        compared, differing, img_a, img_b = raw
        if (same_host or builtin) and (differing or img_a or img_b):
            why = "the same host" if same_host else "font metrics builtin"
            reasons.append("%d images differ in bytes under %s" % (len(differing) + len(img_a) + len(img_b), why))
    t2_ours = sum(1 for v in t2_cause.values() if v is False)
    t2_oracle = sum(1 for v in t2_cause.values() if v is True)
    report = {
        "fontMetrics": mode, "sameHost": same_host,
        "a": {"label": a.label, "hostId": a.host_id, "fontMetrics": a.mode},
        "b": {"label": b.label, "hostId": b.host_id, "fontMetrics": b.mode},
        "casesBoth": len(a.cases.keys() & b.cases.keys()), "casesOnlyA": only_a, "casesOnlyB": only_b,
        "t0t1": [list(d) for d in t01], "t2": [list(d) for d in t2], "t2Images": [list(d) for d in t2_images],
        "t3": [list(d) for d in t3],
        "t2OursDiffer": t2_ours, "t2OursIdentical": t2_oracle,
        "bytes": None if raw is None else {"compared": raw[0], "differ": [list(d) for d in raw[1]],
                                           "onlyA": [list(d) for d in raw[2]], "onlyB": [list(d) for d in raw[3]]},
        "failures": reasons,
    }
    if reasons:
        print("VERDICT: FAIL — " + "; ".join(reasons))
        return False, report
    if raw is None:
        tail = "bytes not compared"
    elif builtin:
        tail = "font metrics builtin: all %d images byte-identical%s" % (
            raw[0], "" if same_host else " across hosts (WP-7.4 cross-host gate met)")
    else:
        tail = "%d of %d images differ in bytes%s" % (
            len(raw[1]), raw[0], " (expected with jdk font metrics on two font environments)"
            if raw[1] and not same_host else "")
    print("VERDICT: PASS — T0/T1 identical on %d cases; T2 differs in %d files (%d where our SVGs differ, %d where "
          "they are identical), T3 in %d files; %s" % (
              report["casesBoth"], len(t2), t2_ours, t2_oracle, len(t3), tail))
    return True, report


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("a", help="host A: a result directory or a merged scorecard file")
    ap.add_argument("b", help="host B: a result directory or a merged scorecard file")
    ap.add_argument("--digests-a", help="directory with host A's digests-corpus*.json (when A is a file)")
    ap.add_argument("--digests-b", help="directory with host B's digests-corpus*.json (when B is a file)")
    ap.add_argument("--list", type=int, default=40, help="list at most N entries per section (default 40)")
    ap.add_argument("--json", help="also write the report as JSON to this file")
    args = ap.parse_args(argv)
    try:
        a = load_side(args.a, args.digests_a)
        b = load_side(args.b, args.digests_b)
    except (OSError, ValueError) as e:
        print("compare_hosts: %s" % e, file=sys.stderr)
        return 2
    if a.mode != b.mode or "," in a.mode:
        print("compare_hosts: the font metrics modes differ (A %s, B %s): compare a default run "
              "(target/conformance/) with a default run, and a built-in run (target/conformance/built-in-font-metrics/) "
              "with a built-in run" % (a.mode, b.mode), file=sys.stderr)
        return 2
    ok, report = compare(a, b, args.list)
    if args.json:
        with open(args.json, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(report, fh, indent=2, sort_keys=True)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
