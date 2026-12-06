#!/usr/bin/env python3
"""Merge the per-suite corpus scorecards into the committed corpus baseline, and check coverage.

The conformance suites each score the corpus files they select and write
`org.hl7.fhir.uml.conformance/target/conformance/scorecard-corpus*.json` when the unit tests run with
`UML_CORPUS_DIR` set (see AGENTS.md). The committed `testdata/corpus/baseline/scorecard.json` is the union
of those files. This tool builds the union, so the baseline is reproducible from committed code.

    python3 tools/corpus/merge_scorecards.py             # check: coverage, double counting, ratchet (read-only)
    python3 tools/corpus/merge_scorecards.py --approve   # rewrite the baseline from the union
    python3 tools/corpus/merge_scorecards.py --approve-host  # on another host: write its per-host baseline

Checks (exit status 1 when any fails; nothing is written unless --approve):
  * JSON inputs with duplicate object keys are refused;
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
    1368); the marker belongs to the cause (in the references it is an error), and the flag parse_entry reads is the
    one both tools use (decision 1374). A tier-like token after files and any dash makes the entry per-tier: if it
    then breaks the grammar it is an error, never a file-level waiver; `docs/` references stay inside docs/. Accepted failures are reported apart from failing ones, and the per-tier counts are printed raw and with the
    accepted files left out of the denominator;
  * file-level entries: every backticked span that is a path (holds a `/`, is no URL, does not start with `!`, `%` or
    `@`) must be a file of the manifest; other backticked words are not files and are not counted;
  * T2 by family counts each file once in every row (family, family / type) it has an image in, passing there when
    all its images of that row pass (the conformance scorecard records the family of each image of a multi-image file
    under `perImage`). The overall T2 counts are per case: a T2 exception accepts a case only when every failing image
    of it is a graph image, else the case is partial and failing (decision 1369 S3);
  * T3 coverage requires a similarity or an explicit failure for each oracle image in a scored case. The union
    reports measured T3 by family and diagram type (decision 1371);
  * ratchet: no baseline case may be missing from the union or drop a tier. Images are matched by name, or by
    position for legacy records without names. Added and removed names are reported. Drops at T2 or T3 on a matched
    image, missing baseline images and fewer passes in a T2 or T3 family row fail the ratchet. A raw T3 pass
    retains a baseline pass regardless of score drift. Below threshold the score may fall at most 0.001 below
    its stored score and the pass threshold. A retained near-miss remains a raw failure. Approval requires
    --retire-near-miss KEY for each such case or image (decisions 1403, 1404, 1422 and 1428).
  * a different raster host (OS/version, architecture, JDK version, Batik or font fingerprint, and the JDK vendor when
    both sides record a host block) makes T3 NON-COMPARABLE.
    The report shows both hosts and flags T3 drops without failing on them.
    --approve requires --allow-t3-host-change to replace a measured baseline on a different raster host.
    --force overrides ratchet drops (the same change must then say why).
  * host-aware T2 and T3 (decisions 1397, 1410). Each run records its host (`oracle.host`: OS, architecture, JDK, the
    font environment the JDK measures with, the oracle that made the official output) under an id computed from the
    T2 determinants only: OS name and architecture, the JDK font families and font metrics fingerprint, the font
    metrics mode and the oracle's version, OS and fonts. An OS or JDK update that leaves the metrics alone keeps the
    id; the T3 raster host above still compares the OS, JDK and Batik versions. On the committed baseline's own host
    everything above applies unchanged, including the T3 near-miss band and --retire-near-miss.
    On another host:
      - T0 and T1 must be identical to the committed baseline, case by case and image by image (a gain fails too:
        approve it on the baseline's host first); the same cases must be scored;
      - T2 and T3 are ratcheted against `testdata/corpus/baseline/hosts/<host id>.json` when it exists, with the same
        rules as on the baseline's host (near-miss band, retained near-misses reported, family rows, its own T3 pass
        threshold must equal the committed one), else a `NO-BASELINE-FOR-HOST <id>` line and the determinants that
        differ from the baseline's host are printed, and T2/T3 are reported, not failed (exit status 0);
      - stale or rule-based T2/T3 exceptions are reported, not failed (they were judged on the baseline's host);
      - a candidate per-host baseline is written to `<target>/host-baseline-<host id>.json` for the owner to review;
        --approve-host writes it to `testdata/corpus/baseline/hosts/<host id>.json` (T0/T1 identity and coverage must
        hold; --force overrides a T2/T3 drop against an existing per-host baseline; a retained near-miss against it
        needs --retire-near-miss and is recorded under its `retiredNearMisses`).
    A baseline without a host id (before its first approval under decision 1397) is on the run's host when the OS
    name, architecture and JDK font families of the T3 raster host, the oracle version and the oracle font
    fingerprint all match and the run measured with the JDK; the check says so in a `BASELINE-WITHOUT-PLATFORM` line.
  * platform information (decision 1421): --approve and --approve-host write the run's host block into the baseline
    they write, and refuse a run whose block lacks a field of PLATFORM_FIELDS (the host id and its T2 determinants,
    OS version, Java vendor and version), holds a field the conformance suites do not write, or holds a path into a
    home directory; a value holding the user name or the machine's network name as a word is printed as a WARNING.
  * a run whose host records `fontMetrics: builtin` (the opt-in corpus report, `-Dconformance.builtInFontMetrics=true`,
    decisions 1396 and 1402; `--target org.hl7.fhir.uml.conformance/target/conformance/built-in-font-metrics`) is a
    diagnostic: coverage, double counting and the T3 outcomes are checked and the tiers are reported; no tier is
    ratcheted, exception findings are informational, no candidate is written, and --approve / --approve-host refuse.

Standard library only. Never runs the oracle.
"""
import argparse
import csv
from decimal import ROUND_DOWN, Decimal, localcontext
import getpass
import glob
import json
import math
import os
import platform
import re
import socket
import sys

from corpus_common import unique_json_object

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CORPUS = os.path.join(ROOT, "testdata", "corpus")
BASELINE = os.path.join(CORPUS, "baseline", "scorecard.json")
EXCEPTIONS = os.path.join(CORPUS, "baseline", "exceptions.md")
TARGET = os.path.join(ROOT, "org.hl7.fhir.uml.conformance", "target", "conformance")
HOSTS = os.path.join(CORPUS, "baseline", "hosts")
HOST_ID = re.compile(r"^[a-z0-9]+-[a-z0-9]+-[0-9a-f]{12}$")
TIERS = ("t0", "t1", "t2", "t3")
T3_SCORE_DECIMALS = 4
T3_MAX_DECIMALS = 12
T3_BAND = Decimal("0.001")


def t3_band():
    """The T3 near-miss band (decision 1428, owner decision 1427 item 13; Scorecard.t3Band in Java): a fixed 0.001,
    whatever the pass threshold. Other hosts use their own baselines."""
    return T3_BAND


def valid_t3_pass(value):
    """Whether a T3 pass threshold is a similarity: a finite number in (0, 1] (decision 1428; Tolerances.validT3Pass in
    Java). Booleans are not numbers here."""
    return type(value) in (int, float) and math.isfinite(value) and 0 < value <= 1


def require_t3_pass(value):
    if not valid_t3_pass(value):
        raise ValueError("T3 pass threshold must be a finite number in (0, 1]: %r" % (value,))
    return value


def t3_decimals(threshold):
    """The decimal places a T3 score is stored with under a pass threshold (Scorecard.t3Decimals in Java): four, or
    the threshold's own if it has more, at most twelve; trailing zeros do not count (`1e-04`, `0.0001`, `0.00010`
    alike). Beyond twelve places Java's Double.toString and repr can disagree on a threshold's digits (4.9E-324 and
    5e-324), so both tools cap the grid identically (decision 1428)."""
    places = -Decimal(repr(float(require_t3_pass(threshold)))).normalize().as_tuple().exponent
    return min(T3_MAX_DECIMALS, max(T3_SCORE_DECIMALS, places))


def t3_floor(baseline, threshold):
    """The lowest below-threshold score that keeps a baseline T3 pass (decision 1428): the stored score (or the
    threshold, without one), rounded down to the stored-decimal grid, minus the band. Computed in decimal from the
    float's repr, as Java's BigDecimal.valueOf (Double.toString), so 0.9 - 0.001 is exactly 0.899 in both languages.
    The floor stays on the grid a run's scores are written with, so a live score and its rounded-down stored value
    fall on the same side of it (a baseline score of 0.90015 anchors at 0.9001)."""
    require_t3_pass(threshold)
    score = baseline.get("t3Score")
    anchor = score if type(score) in (int, float) and threshold <= score <= 1 else threshold
    places = t3_decimals(threshold)
    value = Decimal(repr(float(anchor)))
    with localcontext() as ctx:
        # enough digits for the anchor on the grid (Java's BigDecimal is unbounded)
        ctx.prec = max(ctx.prec, value.adjusted() + places + 3)
        return float(value.quantize(Decimal(1).scaleb(-places), rounding=ROUND_DOWN) - t3_band())

# One per-tier entry: "- `repo/path` — T1[, T2]: cause — reference[, reference]" (an em dash, " -- " or " - " between the
# parts). The tier tokens are case-insensitive (`t2` is T2) here and in the review viewer, which imports parse_entry.
# The first backticked span is the file; an entry that names files and then a tier-like token (after any dash-like
# separator: hyphen, en dash, em dash) but does not match is an error, never a file-level waiver; any other entry is
# file-level (every backticked path in it is a file the scorecard need not hold). Decisions 1369 S4, 1374 F4.
TIER_ENTRY = re.compile(
    r"^-\s+`(?P<file>[^`]+)`\s+(?:—|--?)\s+(?P<tiers>[Tt][0-3](?:\s*[,/]\s*[Tt][0-3])*)\s*:\s*(?P<rest>.*)$")
# What looks like a per-tier entry: backticked files (joined by `,`, `/`, `and`, `&` or nothing), an optional dash-like
# separator (an en dash too, which the grammar does not accept), then T and a digit (`T22:`, `t4:`, `T2 x`, two files
# sharing `T2:`, `– T2:`).
TIER_LIKE = re.compile(r"^-\s+`[^`]+`(?:\s*(?:[,/]|and|&)?\s*`[^`]+`)*\s*(?:(?:—|–|--?)\s*)?[*_`~]*[Tt]\d")
# One reference of the reference part: `decision NNNN` (exactly four digits) with optional qualifiers (`item 5`,
# `item (a)`, `section 2`, `sections 2, 3`, `owner decision 1`), or a repository file `docs/...` (an optional `#anchor`)
# with optional `section n` / `sections n, m and k`; section numbers are whole (`2`, `19.3`, never `.`); either may end
# in one parenthetical remark (decision 1374 F5).
SECTION_NUMS = r"\d+(?:\.\d+)*(?:\s*(?:,|and)\s*\d+(?:\.\d+)*)*"
REF_ITEM = re.compile(
    r"^(?:decision\s+(?P<num>\d{4})(?![\d\w])(?:\s+(?:item|owner decision)\s+[\w().]+|\s+sections?\s+"
    + SECTION_NUMS + r")*"
    r"|(?P<path>docs/[\w./-]+)(?:#[\w.-]+)?(?:\s+sections?\s+(?P<sections>" + SECTION_NUMS + r"))?)"
    r"(?:\s+\([^)]*\))?$", re.I)
# A section list still open at a comma: the comma continues it when a number follows (`sections 2, 3`).
SECTION_LIST_OPEN = re.compile(r"\bsections?\s+" + SECTION_NUMS + r"\s*$", re.I)
PARTIAL = re.compile(r"\(partial:\s*also fails for\s+[^)\s][^)]*\)", re.I)
PARTIAL_LIKE = re.compile(r"\(\s*partial\b", re.I)
SEPARATOR = re.compile(r"\s+(?:—|--?)\s+")
DOCS = os.path.join(ROOT, "docs")
T3_HOST_FIELDS = ("batikVersion", "os", "osVersion", "arch", "javaVersion", "fontListHash")
# The T2 determinants a host id is computed from (HostIdentity.ID_FIELDS, decision 1410), and the raster host fields a
# baseline without a host id is matched on for T2.
T2_DETERMINANTS = ("os", "arch", "fontFamiliesHash", "fontMetrics", "fontMetricsHash", "oracleVersion", "oracleOs",
                   "oracleFontListHash")
LEGACY_T2_HOST_FIELDS = ("os", "arch", "fontListHash")
# The platform information an approved baseline must carry (decision 1421): the host id, its T2 determinants, and the
# OS version and the Java vendor and version (HostIdentity.RECORDED_FIELDS in Java). The oracle's OS detail and Java
# version are recorded when the official output names them. No other field may be written into a baseline.
PLATFORM_FIELDS = ("id", *T2_DETERMINANTS, "osVersion", "javaVendor", "javaVersion")
HOST_FIELDS = (*PLATFORM_FIELDS, "oracleOsDetail", "oracleJava")


def comparable_t3_hosts(baseline, run):
    return all(baseline.get(k) and baseline[k] == run.get(k) for k in T3_HOST_FIELDS)


def java_vendors(baseline_oracle, run_oracle):
    """(baseline, run) Java vendor when both oracle blocks carry a host block (decision 1397), else None: a legacy
    baseline records no vendor and stays comparable on its raster host (review of decision 1422)."""
    a, b = (baseline_oracle or {}).get("host"), (run_oracle or {}).get("host")
    if isinstance(a, dict) and isinstance(b, dict):
        return a.get("javaVendor"), b.get("javaVendor")
    return None


def comparable_raster(baseline_oracle, run_oracle):
    """Whether T3 is comparable (decision 1391; Scorecard.comparableRaster in Java): the same raster host fields and,
    when both sides record it, the same Java vendor. A JDK of another vendor with the same version string rasterises
    differently enough to cross the near-miss band (review of decision 1422)."""
    vendors = java_vendors(baseline_oracle, run_oracle)
    return comparable_t3_hosts((baseline_oracle or {}).get("t3Host") or {}, (run_oracle or {}).get("t3Host") or {}) \
        and (vendors is None or bool(vendors[0]) and vendors[0] == vendors[1])


def host_id(oracle):
    """The host id an `oracle` block records (decision 1397), or None."""
    h = (oracle or {}).get("host")
    return h.get("id") if isinstance(h, dict) and isinstance(h.get("id"), str) else None


def same_host(baseline, run):
    """Whether the run is on the host a baseline was recorded on for T2 (decisions 1397, 1410; Scorecard.sameHost in
    Java). Host ids decide when both have one (an id covers the T2 determinants only); a baseline without one is on
    the run's host when the OS name, architecture and JDK font families of the T3 raster host, the oracle version and
    the oracle font fingerprint match and the run measured with the JDK (the OS, JDK and Batik versions are left to
    the T3 raster host check); two blocks with no host information at all are on the same host."""
    a, b = host_id(baseline), host_id(run)
    if a is not None and b is not None:
        return a == b
    if a is not None:
        return False
    bt, rt = (baseline or {}).get("t3Host"), (run or {}).get("t3Host")
    if not bt and not rt and not (baseline or {}).get("host") and not (run or {}).get("host"):
        return True
    return (font_metrics(run) == "jdk"
            and all((bt or {}).get(k) and bt[k] == (rt or {}).get(k) for k in LEGACY_T2_HOST_FIELDS)
            and baseline.get("version") == run.get("version")
            and baseline.get("fontListHash") == run.get("fontListHash"))


def determinants(oracle):
    """The T2 determinants of an `oracle` block: from its host block, or for one without (a legacy baseline) from its
    T3 raster host and oracle facts, with None for what it does not record (Scorecard.determinants in Java)."""
    oracle = oracle or {}
    h = oracle.get("host")
    if isinstance(h, dict) and h.get("os") is not None:
        return {k: h.get(k) for k in T2_DETERMINANTS}
    t3 = oracle.get("t3Host") or {}
    return {"os": t3.get("os"), "arch": t3.get("arch"), "fontFamiliesHash": t3.get("fontListHash"),
            "fontMetrics": "jdk", "fontMetricsHash": None, "oracleVersion": oracle.get("version"), "oracleOs": None,
            "oracleFontListHash": oracle.get("fontListHash")}


def jtext(v):
    """A value as Java's string concatenation prints it, so both tools print the same lines."""
    return "null" if v is None else str(v)


def host_differences(baseline, run):
    """What differs between a baseline's host and a run's, one line each (decision 1410; Scorecard.hostDifferences):
    the T2 determinants that differ or the baseline does not record, then the T3 raster host fields that differ."""
    out = []
    a, b = determinants(baseline), determinants(run)
    for k in T2_DETERMINANTS:
        if a[k] is None and b[k] is not None:
            out.append("determinant not recorded by the baseline: %s (run %s)" % (k, jtext(b[k])))
        elif a[k] != b[k]:
            out.append("determinant differs: %s: baseline %s, run %s" % (k, jtext(a[k]), jtext(b[k])))
    old, new = (baseline or {}).get("t3Host") or {}, (run or {}).get("t3Host") or {}
    for k in T3_HOST_FIELDS:
        if old.get(k) != new.get(k):
            out.append("raster host (T3 only) differs: %s: baseline %s, run %s" % (k, jtext(old.get(k)),
                                                                                    jtext(new.get(k))))
    vendors = java_vendors(baseline, run)
    if vendors and vendors[0] != vendors[1]:
        out.append("raster host (T3 only) differs: javaVendor: baseline %s, run %s" % tuple(map(jtext, vendors)))
    return out


HOME_PATHS = re.compile(r"(?:^|[\\/])(?:Users|home)[\\/]|^~", re.I)


def user_markers():
    """Names that would identify the user or the machine if they reached a baseline (decision 1421): the user name
    and the machine's network name. Names shorter than three characters and `localhost` are left out."""
    markers = set()
    try:
        markers.add(getpass.getuser())
    except (KeyError, OSError, ImportError):
        pass
    for name in (socket.gethostname(), platform.node()):
        markers.update((name, name.split(".")[0]))  # with and without the domain; a warning only
    return sorted(m for m in markers if m and len(m) >= 3 and m.lower() != "localhost")


def platform_values(oracle):
    """(path, value) for every string anywhere in the host block and the T3 raster host of an `oracle` block, nested
    objects and lists included (review of decision 1422: a malformed value must not hide a path)."""
    out = []

    def walk(path, value):
        if isinstance(value, str):
            out.append((path, value))
        elif isinstance(value, dict):
            for k, v in value.items():
                walk("%s.%s" % (path, k) if path else str(k), v)
        elif isinstance(value, list):
            for i, v in enumerate(value):
                walk("%s[%d]" % (path, i), v)

    walk("", (oracle or {}).get("host"))
    walk("t3Host", (oracle or {}).get("t3Host"))
    return out


def raster_problems(raster):
    """Why the T3 raster host of a run may not be written into a baseline (review of decision 1422), or []: an object
    holding exactly T3_HOST_FIELDS as non-empty strings and `secondsPerImage` as a number."""
    if not isinstance(raster, dict):
        return ["the run records no T3 raster host (oracle.t3Host)"]
    out = ["raster host field missing or not a non-empty string: " + k for k in T3_HOST_FIELDS
           if not isinstance(raster.get(k), str) or not raster[k].strip()]
    if type(raster.get("secondsPerImage")) not in (int, float):
        out.append("raster host field missing or not a number: secondsPerImage")
    out += ["raster host field not written by the conformance suites: " + k for k in sorted(raster)
            if k not in (*T3_HOST_FIELDS, "secondsPerImage")]
    return out


def platform_problems(oracle, home=None):
    """Why a run's platform information may not be written into a baseline (decision 1421), or []: the host block
    must hold every field of PLATFORM_FIELDS as a non-empty string and no field outside HOST_FIELDS, the id must be a
    safe host id, the optional fields must be strings (or null), the T3 raster host must have its written shape
    (raster_problems), and no string anywhere in either may hold a path into a home directory (the user's own,
    `/Users/`, `/home/`, `\\Users\\`, `~`)."""
    host = (oracle or {}).get("host")
    if not isinstance(host, dict):
        return ["the run records no platform information (oracle.host): rebuild and rerun the corpus suites"]
    out = ["platform field missing or empty: " + k for k in PLATFORM_FIELDS
           if not isinstance(host.get(k), str) or not host[k].strip()]
    out += ["platform field not written by the conformance suites: " + k for k in sorted(host)
            if k not in HOST_FIELDS]
    out += ["platform field not a string: " + k for k in HOST_FIELDS
            if k not in PLATFORM_FIELDS and host.get(k) is not None and not isinstance(host[k], str)]
    if isinstance(host.get("id"), str) and not HOST_ID.match(host["id"]):
        out.append("unsafe host id: %r" % host["id"])
    out += raster_problems((oracle or {}).get("t3Host"))
    home = os.path.expanduser("~") if home is None else home
    out += ["%s holds a home directory path; not recorded" % k for k, v in platform_values(oracle)
            if HOME_PATHS.search(v) or len(home) > 1 and home in v]
    return out


def platform_warnings(oracle, markers=None):
    """The platform fields whose value holds the user name or the machine's network name as a whole word (decision
    1421). A warning, not a refusal: a machine may be named like its OS (`Mac`) and a user like a JDK vendor
    (`ubuntu`). The owners review the written baseline before it is committed."""
    markers = user_markers() if markers is None else markers
    return ["WARNING platform: %s holds a word equal to the user or machine name; check it before committing" % k
            for k, v in platform_values(oracle)
            if any(re.search(r"(?<![A-Za-z0-9])%s(?![A-Za-z0-9])" % re.escape(n), v, re.I) for n in markers)]


def legacy_baseline_note(oracle):
    """The line a check prints when the committed baseline records no platform information (decision 1421), or None:
    it was approved before decision 1397 and is matched the legacy way (Scorecard.legacyBaselineNote in Java)."""
    if host_id(oracle) is not None:
        return None
    return ("BASELINE-WITHOUT-PLATFORM: the committed baseline records no host id or platform information; it is "
            "matched by its T3 raster host, oracle version and oracle fonts (decisions 1397, 1410). A same-host "
            "--approve records them (decision 1421)")


def host_label(oracle):
    return host_id(oracle) or "legacy (raster %s, oracle %s, oracle fonts %s)" % (
        json.dumps((oracle or {}).get("t3Host"), sort_keys=True), (oracle or {}).get("version"),
        (oracle or {}).get("fontListHash"))


def read_json(path):
    try:
        with open(path, encoding="utf-8") as fh:
            return json.load(fh, object_pairs_hook=unique_json_object)
    except (OSError, ValueError, RecursionError, MemoryError) as e:
        sys.exit("could not load JSON from %s: %s" % (path, e))


def load_union(target, threshold):
    """(cases, run oracle block, errors). The run block holds the T3 raster host (`t3Host`), the host identity
    (`host`, decision 1397) and the oracle `version` and `fontListHash`; every suite must agree on all of them."""
    files = sorted(glob.glob(os.path.join(glob.escape(target), "scorecard-corpus*.json")))
    if not files:
        sys.exit("no scorecard-corpus*.json in %s: run the unit tests with UML_CORPUS_DIR set first" % target)
    cases, owner, errors = {}, {}, []
    host = None
    run = {}
    for f in files:
        name = os.path.basename(f)[len("scorecard-"):-len(".json")]
        card = read_json(f)
        for k in ("host", "version", "fontListHash"):
            v = card.get("oracle", {}).get(k)
            if k not in run:
                run[k] = v
            elif run[k] != v and v and run[k] and k != "host":
                run[k] = ",".join(sorted(set(run[k].split(",")) | set(v.split(","))))
            elif run[k] != v and k == "host":
                errors.append(name + ": host identity differs between suites (decision 1397)")
        suite_host = card.get("oracle", {}).get("t3Host")
        required = (*T3_HOST_FIELDS, "secondsPerImage")
        if not isinstance(suite_host, dict) or not all(suite_host.get(k) for k in required):
            errors.append(name + ": missing T3 raster host metadata")
        elif host is None:
            host = suite_host
        elif host != suite_host:
            errors.append(name + ": T3 raster host metadata differs between suites")
        suite_threshold = card.get("tolerances", {}).get("t3Pass")
        if not valid_t3_pass(suite_threshold):
            errors.append("%s: tolerances.t3Pass must be a finite number in (0, 1]: %r" % (name, suite_threshold))
        elif suite_threshold != threshold:
            errors.append(name + ": T3 pass threshold differs from baseline")
        for key, case in card["cases"].items():
            if key in cases:
                errors.append("double counted: %s (in %s and %s)" % (key, owner[key], name))
            cases[key] = case
            owner[key] = name
    run["t3Host"] = host
    return cases, run, errors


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
    """The items of a reference part: split at commas and semicolons outside parentheses, except a comma that continues
    a section list (`sections 2, 3`: a number follows; decision 1374 F5)."""
    out, depth, cur = [], 0, ""
    for i, ch in enumerate(refs):
        depth += ch == "("
        depth -= ch == ")"
        if ch == "," and depth == 0 and SECTION_LIST_OPEN.search(cur) and re.match(r"\s*\d", refs[i + 1:]):
            cur += ch
        elif ch in ",;" and depth == 0:
            out.append(cur.strip())
            cur = ""
        else:
            cur += ch
    out.append(cur.strip())
    return out


def reference_problems(refs, docs=None):
    """The problems of a reference part (decision 1369 S4): every item must be a reference (REF_ITEM); `decision NNNN`
    needs docs/decisions/NNNN-*.md; a `docs/...` path must be an existing file inside docs/ (no `..`, no absolute
    path, no symlink out of docs/; decision 1374 F5); a `section n` must be a heading of it. An empty list means the
    part is well formed and resolves."""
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
        rel = path[len("docs/"):]
        root = os.path.realpath(docs)
        f = os.path.join(docs, rel)
        if rel.startswith("/") or ".." in rel.split("/") or \
                os.path.commonpath([os.path.realpath(f), root]) != root:
            out.append("%s leaves docs/" % path)
            continue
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
    if PARTIAL_LIKE.search(refs):
        # one place for the marker, so both tools read one flag (decision 1374 F5)
        return ("error", "%s: a partial marker belongs to the cause, before the last separator" % key)
    problems = reference_problems(refs, docs) if refs else ["no reference after the last separator"]
    if problems:
        return ("error", "%s: %s" % (key, "; ".join(problems)))
    partial = bool(PARTIAL.search(cause))
    if PARTIAL_LIKE.search(cause) and not partial:
        return ("error", "%s: a partial marker must read (partial: also fails for <cause>)" % key)
    if len(set(tiers)) != len(tiers):
        return ("error", "%s lists a tier twice" % key)
    return ("tier", key, tiers, Waiver(rest, partial), partial)


class Waiver(str):
    """The text of a per-tier entry after its tiers, carrying the entry's partial flag as parse_entry read it, so the
    counts here and the review viewer use one flag (decision 1374 F5)."""

    def __new__(cls, text, partial):
        w = super().__new__(cls, text)
        w.partial = bool(partial)
        return w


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
    """A partial exception (decision 1368): the cause says the file also fails the tier for a cause not accepted. A
    parsed entry carries the flag parse_entry read (Waiver); for plain text the marker counts only in the cause, the
    part before the last separator, as parse_entry reads it (decision 1374 F5)."""
    if isinstance(cause, Waiver):
        return cause.partial
    text = " " + (cause or "")
    seps = list(SEPARATOR.finditer(text))
    return bool(PARTIAL.search(text[:seps[-1].start()] if seps else text))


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


def units(key, case, tier="t2"):
    """The image units of a case: (family, diagram type, pass) per image."""
    per = case.get("perImage")
    if tier == "t3" and case.get("t3Skipped"):
        return []
    if not per:
        return [(case.get("family") or "?", case.get("diagramType") or "?", tier_passes(case, tier))]
    return [(im.get("family") or "?", im.get("diagramType") or "?", tier_passes(im, tier) and bool(case.get("t0")))
            for im in per]


def row_units(key, case, tier="t2"):
    """The family-row units of a case (decision 1369 S3): row name -> (passes, family). A case contributes one unit to
    each row it has an image in (`GRAPH`, `GRAPH / CLASS`, ...): a file with a state and a class image is one file in
    the `GRAPH` row, which it passes only when both images pass, and one in each of the two type rows."""
    rows = {}
    for fam, dtype, ok in units(key, case, tier):
        for g in (fam, fam + " / " + dtype):
            rows[g] = (rows.get(g, (True, fam))[0] and ok, fam)
    return rows


def t2_accepted(case, cause):
    """Whether a T2 exception accepts a failing case (decision 1369 S3): the exception is full (not partial) and every
    failing image of the case is a graph image (only graph T2 failures can be excepted, decision 1348)."""
    if cause is None or is_partial(cause):
        return False
    return all(f == "GRAPH" for f, _, ok in units(None, case) if not ok)


def check_tier_exceptions(cases, tiered, info=None, info_tiers=("t2", "t3")):
    """Problems of the per-tier entries against the union: not in the corpus, not scored, listed tier passes, a T2
    exception with no failing graph image. With `info` (a list; another host than the baseline's, decision 1397) the
    T2 and T3 findings are appended there instead: those exceptions were judged on the baseline's host."""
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
            out = info if info is not None and t in info_tiers else problems
            if case[t]:
                out.append("stale exception: %s passes %s" % (key, t.upper()))
            elif t == "t2" and not any(f == "GRAPH" and not ok for f, _, ok in units(key, case)):
                out.append("T2 exception for %s, whose T2 failure is rule-based (graph T2 only, decisions 1348, "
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


def family_groups(cases, tiered, tier="t2"):
    """group name -> [pass, accepted, partial, total] over the row units (row_units) of the files that produced an
    image. Only a graph row can be accepted (graph T2 exceptions only, decision 1348)."""
    groups = {}
    for key, c in cases.items():
        if not c["rendered"]:
            continue
        exc = tiered.get(key, {}).get("t2") if tier == "t2" else None
        for g, (ok, fam) in row_units(key, c, tier).items():
            row = groups.setdefault(g, [0, 0, 0, 0])
            row[3] += 1
            if ok:
                row[0] += 1
            elif exc is not None and fam == "GRAPH":
                row[2 if is_partial(exc) else 1] += 1
    return groups


def image_records(case):
    """Records in scorecard order, or None for a legacy singleton with an unknown inventory."""
    if case.get("perImage"):
        return case["perImage"]
    if case.get("name") or case.get("images") == 1:
        return [case]
    if case.get("images") == 0:
        return []
    return None


def named_images(records):
    return {i["name"]: (pos, i) for pos, i in enumerate(records or ()) if i.get("name")}


def image_inventory_changes(base_cases, cases):
    removed, added = [], []
    for key in sorted(base_cases.keys() & cases.keys()):
        before, after = image_records(base_cases[key]), image_records(cases[key])
        if before is None or after is None:
            continue
        old, new = named_images(before), named_images(after)
        if len(old) != len(before) or len(new) != len(after):
            continue  # a legacy unnamed record does not establish the image's identity
        removed.extend(f"{key}: baseline image removed: {name}" for name in sorted(old.keys() - new.keys()))
        added.extend(f"{key}: image added: {name}" for name in sorted(new.keys() - old.keys()))
    return removed, added


def matched_images(old, new):
    before, after = image_records(old) or [], image_records(new) or []
    old_names, new_names = named_images(before), named_images(after)
    if old_names and new_names:
        return [(pos, new_names[name][0], im, new_names[name][1], name)
                for name, (pos, im) in old_names.items() if name in new_names]
    return [(pos, pos, a, b, None) for pos, (a, b) in enumerate(zip(before, after))]


def family_ratchet(base_cases, cases, threshold=0.90):
    """Ratchet image passes within each case and file passes by family and type."""
    regressions = []
    t3_cases = dict(cases)
    for key in sorted(base_cases.keys() & cases.keys()):
        old, new = base_cases[key], cases[key]
        retained = set()
        for pos, new_pos, before, after, matched_name in matched_images(old, new):
            for tier in ("t2", "t3"):
                if not old.get("t0") or not tier_passes(before, tier):
                    continue
                passes = new.get("t0") and tier_passes(after, tier)
                if tier == "t3":
                    raw_pass = passes
                    passes = new.get("t0") and retains_t3(before, after, threshold)
                    if passes and not raw_pass and (before.get("family"), before.get("diagramType")) == (
                            after.get("family"), after.get("diagramType")):
                        retained.add(new_pos)
                if not passes:
                    fam, dtype = before.get("family") or "?", before.get("diagramType") or "?"
                    regressions.append("%s image regression: %s image %d (%s), row %s / %s" % (
                        tier.upper(), key, pos, matched_name or "matched by position", fam, dtype))
        # Give only matched baseline passes the tolerance when checking row totals.
        if retained:
            if new.get("perImage"):
                t3_cases[key] = dict(new, perImage=[dict(im, t3=True) if pos in retained else im
                                                   for pos, im in enumerate(new["perImage"])])
            else:
                t3_cases[key] = dict(new, t3=True)
    for tier in ("t2", "t3"):
        old = family_groups(base_cases, {}, tier)
        new = family_groups(t3_cases if tier == "t3" else cases, {}, tier)
        regressions.extend(
            "%s family %s: %d units pass, %d in the baseline" % (tier.upper(), g, new.get(g, [0])[0], row[0])
            for g, row in sorted(old.items()) if new.get(g, [0])[0] < row[0])
    return regressions


def tier_passes(record, tier):
    """Legacy skipped T3 passes are placeholders. Recorded T3 failures and measured passes take their place."""
    return bool(record.get(tier)) and (tier != "t3" or not (
        record.get("t3Skipped") or record.get("t3Status") == "skipped"))


def measured_at_least(image, floor):
    score = image.get("t3Score")
    return image.get("t3Status") == "scored" and type(score) in (int, float) and floor <= score <= 1


def retains_near_miss(old, new, threshold):
    floor = t3_floor(old, threshold)
    return not (new.get("t3Skipped") or new.get("t3Status") == "skipped") and all(
        measured_at_least(im, floor) for im in (new.get("perImage") or [new]))


def retains_t3(old, new, threshold):
    return tier_passes(new, "t3") or retains_near_miss(old, new, threshold)


def retained_near_misses(base_cases, cases, threshold):
    for key in sorted(base_cases.keys() & cases.keys()):
        old, new = base_cases[key], cases[key]
        if not new.get("t0"):
            continue
        records = [(key, old, new)]
        if old.get("t0") and (old.get("perImage") or new.get("perImage")):
            records.extend((f"{key}#{before.get('name') or pos}", before, after)
                           for pos, _, before, after, _ in matched_images(old, new))
        for label, before, after in records:
            if tier_passes(before, "t3") and not tier_passes(after, "t3") and retains_near_miss(
                    before, after, threshold):
                yield {"key": label, "oldScore": before.get("t3Score"), "newScore": after.get("t3Score")}


def case_ratchet(old_cases, cases, threshold=0.90):
    regressions = []
    for key, old in old_cases.items():
        new = cases.get(key)
        if new is None:
            regressions.append("missing from this run: " + key)
            continue
        for tier in TIERS:
            if not tier_passes(old, tier):
                continue
            passes = new.get("t0") and retains_t3(old, new, threshold) if tier == "t3" else tier_passes(new, tier)
            if not passes:
                regressions.append("%s dropped %s" % (key, tier.upper()))
    return regressions


def identity_differences(base_cases, cases):
    """T0 and T1 differences from the committed baseline, on another host (decision 1397): they must be identical
    everywhere, so a gain is a difference too. Per case, and per named image of a multi-image case; a case missing
    from either side is a difference."""
    out = []
    word = {True: "passes", False: "fails"}
    for key in sorted(base_cases.keys() | cases.keys()):
        old, new = base_cases.get(key), cases.get(key)
        if new is None:
            out.append("missing from this run: " + key)
            continue
        if old is None:
            out.append("%s: not in the committed baseline (approve it on the baseline's host first)" % key)
            continue
        for t in ("t0", "t1"):
            if bool(old.get(t)) != bool(new.get(t)):
                out.append("%s: %s %s here, %s in the committed baseline" % (
                    key, t.upper(), word[bool(new.get(t))], word[bool(old.get(t))]))
        if old.get("perImage") and new.get("perImage"):
            for _, _, before, after, _ in matched_images(old, new):
                if bool(before.get("t1")) != bool(after.get("t1")):
                    out.append("%s#%s: T1 %s here, %s in the committed baseline" % (
                        key, before.get("name", "?"), word[bool(after.get("t1"))], word[bool(before.get("t1"))]))
    return out


T23 = re.compile(r"(?:^T[23] | dropped T[23]$)")
T3 = re.compile(r"(?:^T3 | dropped T3$)")


def font_metrics(run):
    """The text measurement a run used (decision 1397): `jdk` by default, `builtin` for the opt-in corpus report."""
    h = (run or {}).get("host")
    return (h.get("fontMetrics") if isinstance(h, dict) else None) or "jdk"


def host_baseline_path(hid):
    if not hid or not HOST_ID.match(hid):
        return None
    return os.path.join(HOSTS, hid + ".json")


def host_baseline(base, cases, run, previous=None, retired=()):
    """The per-host baseline document of this run (decision 1397): the union with the run's host identity, the T3
    raster host and the oracle facts, under the committed baseline's tolerances. The near-misses an earlier approval
    retired against the per-host baseline (`previous`) are kept, and `retired` ones are appended (decision 1404)."""
    doc = {
        "schema": base.get("schema", 1),
        "suite": "corpus",
        "oracle": {**{k: v for k, v in base.get("oracle", {}).items() if k not in ("t3Host", "host")},
                   "version": run.get("version"), "fontListHash": run.get("fontListHash"),
                   "t3Host": run.get("t3Host"), "host": run.get("host")},
        "tolerances": base["tolerances"],
        "totals": totals(cases),
        "cases": {key: {k: v for k, v in case.items() if k != "review"} for key, case in sorted(cases.items())},
    }
    kept = [*(previous or {}).get("retiredNearMisses", []), *retired]
    if kept:
        doc["retiredNearMisses"] = kept
    return doc


def near_miss_refusal(near_misses, requested):
    """Why an approval must stop over the retained T3 near-misses (decisions 1403, 1404), or None: every retained
    near-miss needs its --retire-near-miss key, and every key must name one of them."""
    keys = {miss["key"] for miss in near_misses}
    unknown = set(requested) - keys
    if unknown:
        return "--retire-near-miss keys do not match this run: " + ", ".join(sorted(unknown))
    missing = keys - set(requested)
    if missing:
        return "retained T3 near-misses require --retire-near-miss for: " + ", ".join(sorted(missing))
    return None


def write_json(path, doc):
    """Writes a scorecard as the committed baseline is written: sorted keys, two-space indent, LF line ends on every
    host (a text-mode write on Windows would turn every line end into CRLF)."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(json.dumps(doc, indent=2, sort_keys=True, ensure_ascii=False))


def check_t3_coverage(cases, oracle_ok, threshold):
    """Require one consistent score or explicit failure per stored oracle image in a scored file."""
    problems = []
    for key, names in oracle_ok.items():
        case = cases.get(key)
        if case is None:
            continue  # file-level coverage handles unscored files
        if not case.get("rendered") or not names or case.get("images") != len(names) or case.get("t3Skipped"):
            problems.append(key + ": missing measured T3 image coverage")
            continue
        images = case.get("perImage") or ([case] if len(names) == 1 else [])
        if len(images) != len(names) or (
                (images != [case] or "name" in case) and {i.get("name") for i in images} != set(names)):
            problems.append(key + ": T3 images differ from oracle image names")
            continue
        scores = []
        for image in images:
            status, score = image.get("t3Status"), image.get("t3Score")
            if status == "scored" and type(score) in (float, int) and 0 <= score <= 1:
                scores.append(score)
                valid = image.get("t3") is (case["t0"] is True and score >= threshold)
            elif status == "raster-error":
                errors = image.get("t3Errors")
                valid = (score is None and image.get("t3") is False and isinstance(errors, dict) and bool(errors)
                         and all(side in ("oracle", "ours") and isinstance(msg, str) and msg.strip()
                                 for side, msg in errors.items()))
            else:
                valid = (status == "unavailable" and score is None and image.get("t3") is False
                         and bool(image.get("t3Reason")))
            if not valid:
                problems.append("%s%s: missing or inconsistent T3 outcome" % (
                    key, "#" + image["name"] if "name" in image else ""))
        if case.get("t3") is not all(i.get("t3") is True for i in images):
            problems.append(key + ": inconsistent case T3 pass")
        if case.get("t3Score") != (min(scores) if scores else None):
            problems.append(key + ": inconsistent minimum T3 score")
    return problems


def report_t3(cases):
    print("T3 by family (a file passes a row when all its images in that row pass):")
    for group, (passed, _, _, count) in sorted(family_groups(cases, {}, "t3").items()):
        print("  %-26s %4d of %4d" % (group, passed, count))
    outcomes = {}
    for case in cases.values():
        if case["rendered"]:
            for image in case.get("perImage") or [case]:
                status = image.get("t3Status", "missing")
                outcomes[status] = outcomes.get(status, 0) + 1
    print("T3 image outcomes: %s" % dict(sorted(outcomes.items())))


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
    out = {}
    with open(os.path.join(CORPUS, "manifest.csv"), encoding="utf-8", newline="") as fh:
        for row in csv.DictReader(fh):
            if row["duplicate_of"]:
                continue
            key = row["repo"] + "/" + row["path"]
            j = os.path.join(CORPUS, "official", key, "oracle.json")
            if os.path.isfile(j):
                meta = read_json(j)
                if meta.get("status") == "ok":
                    out[key] = [i["name"] for i in meta["images"]]
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--approve", action="store_true", help="rewrite the baseline from the union")
    ap.add_argument("--approve-host", action="store_true",
                    help="on another host than the baseline's: write testdata/corpus/baseline/hosts/<host id>.json")
    ap.add_argument("--force", action="store_true", help="with --approve or --approve-host: record ratchet drops")
    ap.add_argument("--retire-near-miss", action="append", default=[], metavar="KEY",
                    help="with --approve or --approve-host: retire a reported T3 case or image pass (repeat per key)")
    ap.add_argument("--allow-t3-host-change", action="store_true",
                    help="with --approve: replace the T3 baseline on a different raster host")
    ap.add_argument("--target", default=TARGET, help="directory holding the per-suite scorecards")
    args = ap.parse_args()
    if args.retire_near_miss and not (args.approve or args.approve_host):
        ap.error("--retire-near-miss requires --approve or --approve-host")

    base = read_json(BASELINE)
    threshold = base.get("tolerances", {}).get("t3Pass")
    if not valid_t3_pass(threshold):
        sys.exit("FAIL %s: tolerances.t3Pass must be a finite number in (0, 1]: %r"
                 % (os.path.relpath(BASELINE, ROOT), threshold))
    cases, run, problems = load_union(args.target, threshold)
    host = run.get("t3Host")
    base_oracle = base.get("oracle", {})
    metrics = font_metrics(run)
    diagnostic = metrics != "jdk"
    home = same_host(base_oracle, run) and not diagnostic
    hid = host_id(run)
    base_host = base_oracle.get("t3Host")
    comparable = home and comparable_raster(base_oracle, run)
    infos = []
    host_file, host_doc = None, None
    near_misses = []
    if legacy_baseline_note(base_oracle) and not diagnostic:
        print(legacy_baseline_note(base_oracle))
    if diagnostic:
        # the opt-in built-in metrics corpus report (decisions 1396, 1402) is never ratcheted or approved (1397)
        print("FONT METRICS: %s - a diagnostic corpus report: coverage, double counting and the T3 outcomes are "
              "checked; no tier is ratcheted and nothing is approved. Compare two hosts' built-in runs with "
              "compare_hosts.py (decision 1397)" % metrics)
        if args.approve or args.approve_host:
            sys.exit("a %s font metrics run is never approved; approve a default (jdk) run" % metrics)
        ratchet = []
    elif home or args.allow_t3_host_change:
        ratchet = case_ratchet(base["cases"], cases, threshold) + family_ratchet(base["cases"], cases, threshold)
        if not comparable:
            print("T3 NON-COMPARABLE - raster host differs or is unknown")
            print("  baseline host: %s" % json.dumps(base_host, sort_keys=True))
            print("  run host:      %s" % json.dumps(host, sort_keys=True))
            vendors = java_vendors(base_oracle, run)
            if vendors and vendors[0] != vendors[1]:
                print("  Java vendor:   baseline %s, run %s" % (jtext(vendors[0]), jtext(vendors[1])))
            for difference in ratchet:
                if T3.search(difference):
                    print("NON-COMPARABLE " + difference)
            ratchet = [r for r in ratchet if not T3.search(r)]
        else:
            near_misses = list(retained_near_misses(base["cases"], cases, threshold))
        if not home:
            print("HOST: another host than the baseline's; --allow-t3-host-change compares every tier with it")
    else:
        print("HOST: this run is on %s; the committed baseline was recorded on %s (decision 1397)" % (
            hid or "an unidentified host", host_label(base_oracle)))
        print("  T0 and T1 are compared with the committed baseline and must be identical")
        ratchet = identity_differences(base["cases"], cases)
        host_file = host_baseline_path(hid)
        if hid is None:
            problems.append("the run records no host identity (decision 1397): rebuild and rerun the corpus suites")
        elif host_file is None:
            problems.append("unsafe host id: %r" % hid)
        if host_file and os.path.isfile(host_file):
            host_doc = read_json(host_file)
            hb_oracle = host_doc.get("oracle", {})
            if host_id(hb_oracle) != hid:
                problems.append("%s records host %s" % (os.path.relpath(host_file, ROOT), host_id(hb_oracle)))
            print("  T2 and T3 are compared with %s" % os.path.relpath(host_file, ROOT))
            if host_doc.get("tolerances", {}).get("t3Pass") != threshold:
                # the same protection as a suite whose threshold differs from the committed baseline's (1403)
                problems.append("%s: T3 pass threshold differs from baseline" % os.path.relpath(host_file, ROOT))
            t3_ok = comparable_raster(hb_oracle, run)
            drops = [r for r in case_ratchet(host_doc["cases"], cases, threshold)
                     + family_ratchet(host_doc["cases"], cases, threshold) if T23.search(r)]
            if not t3_ok:
                print("T3 NON-COMPARABLE - raster host differs from the per-host baseline's")
                for d in drops:
                    if T3.search(d):
                        print("NON-COMPARABLE " + d)
                drops = [d for d in drops if not T3.search(d)]
            else:
                near_misses = list(retained_near_misses(host_doc["cases"], cases, threshold))
            ratchet += drops
        elif host_file:
            # loud, but exit status 0: a first run on a new host is report-only (decision 1410)
            print("NO-BASELINE-FOR-HOST %s: T2 and T3 are reported, not ratcheted (no %s; decisions 1397, 1410)" % (
                hid, os.path.relpath(host_file, ROOT)))
            for difference in host_differences(base_oracle, run):
                print("  " + difference)
    removed, added = image_inventory_changes(base["cases"], cases)
    for change in (removed + added if diagnostic else added):
        print("INFO " + change)
    if not diagnostic:
        ratchet += removed
    oracle_ok = oracle_ok_files()
    problems += check_t3_coverage(cases, oracle_ok, threshold)
    file_level, tiered, grammar = parse_exceptions(entry_lines())
    allowed = file_level | set(tiered)
    manifest = manifest_keys() if os.path.isfile(os.path.join(CORPUS, "manifest.csv")) else None
    uncovered = [k for k in oracle_ok if k not in cases and k not in allowed]
    problems += ["not scored and not an exception: " + k for k in uncovered]
    problems += grammar
    problems += check_tier_exceptions(cases, tiered, None if home else infos,
                                      TIERS if diagnostic else ("t2", "t3"))
    problems += check_file_level(file_level, manifest)

    print("union: %s" % totals(cases))
    print("union, files that produced an image only: %s" % rendered_tiers(cases))
    print("baseline header: %s ; baseline cases: %s" % (base["totals"], totals(base["cases"])))
    if host_doc is not None:
        print("per-host baseline: %s" % totals(host_doc["cases"]))
    named = {k for k in allowed if manifest is None or k in manifest}
    partial = sum(1 for t in tiered.values() for c in t.values() if is_partial(c))
    print("exceptions listed: %d corpus files (%d file-level only, %d per-tier entries covering %d tiers, %d partial)" % (
        len(named), len(named - set(tiered)), len(tiered), sum(len(t) for t in tiered.values()), partial))
    tier_report(cases, tiered, "tiers, all scored cases")
    tier_report({k: c for k, c in cases.items() if c["rendered"]}, tiered, "tiers, files that produced an image")
    family_t2(cases, tiered)
    report_t3(cases)
    near_miss_source = "" if host_doc is None else " (per-host baseline)"
    for miss in near_misses:
        print(("RETAINED-NEAR-MISS {key}: T3 {oldScore} -> {newScore}" + near_miss_source).format(**miss))
    for i in infos:
        print("INFO host-dependent exception check (judged on the baseline's host): " + i)
    for p in problems + ratchet:
        print("FAIL " + p)
    if not home and not args.allow_t3_host_change and hid and host_file:
        candidate = os.path.join(args.target, "host-baseline-%s.json" % hid)
        write_json(candidate, host_baseline(base, cases, run, host_doc))
        print("candidate per-host baseline written: %s" % candidate)
    if args.approve_host:
        if home:
            sys.exit("this run is on the committed baseline's host; use --approve")
        if not host_file:
            sys.exit("no usable host id; not writing a per-host baseline")
        t01 = [r for r in ratchet if not T23.search(r)]
        if t01:
            sys.exit("T0/T1 differ from the committed baseline; not writing the per-host baseline")
        if ratchet and not args.force:
            sys.exit("T2/T3 ratchet fails against the per-host baseline; not writing it (--force to override)")
        refusal = near_miss_refusal(near_misses, args.retire_near_miss)
        if refusal:
            sys.exit(refusal)
        if problems:
            sys.exit("coverage problems; not writing the per-host baseline")
        refusal = platform_problems(run)
        if refusal:
            sys.exit("incomplete or unsafe platform information; not writing the per-host baseline: "
                     + "; ".join(refusal))
        for warning in platform_warnings(run):
            print(warning)
        write_json(host_file, host_baseline(base, cases, run, host_doc, near_misses))
        print("per-host baseline written: %s" % os.path.relpath(host_file, ROOT))
        return
    if args.approve:
        if not comparable and not args.allow_t3_host_change and (base_host or any(
                c.get("t3Status") in ("scored", "raster-error") for c in base["cases"].values())):
            sys.exit("T3 baseline uses a different or unknown host; approval requires --allow-t3-host-change")
        if ratchet and not args.force:
            sys.exit("ratchet fails; not writing the baseline (--force to override)")
        refusal = near_miss_refusal(near_misses, args.retire_near_miss)
        if refusal:
            sys.exit(refusal)
        if problems:
            sys.exit("coverage problems; not writing the baseline")
        refusal = platform_problems(run)
        if refusal:
            sys.exit("incomplete or unsafe platform information; not writing the baseline: " + "; ".join(refusal))
        for warning in platform_warnings(run):
            print(warning)
        out = dict(base)
        if near_misses:
            out["retiredNearMisses"] = [*base.get("retiredNearMisses", []), *near_misses]
        # Review diagnostics describe the local run and are not part of the ratchet.
        out["cases"] = {key: {k: v for k, v in case.items() if k != "review"}
                        for key, case in sorted(cases.items())}
        out["totals"] = totals(cases)
        # the platform of this run replaces the baseline's (decision 1421); the oracle facts are the run's too
        out["oracle"] = {**base["oracle"], "version": run.get("version"), "fontListHash": run.get("fontListHash"),
                         "t3Host": host, "host": run["host"]}
        write_json(BASELINE, out)  # LF line ends on every host (decision 1397)
        print("baseline written: %s" % out["totals"])
        return
    sys.exit(1 if problems or ratchet else 0)


if __name__ == "__main__":
    # Corpus keys and host labels can contain characters unavailable in the terminal's encoding.
    sys.stdout.reconfigure(errors="backslashreplace")
    main()
