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
`target/conformance/built-in-font-metrics/`). Absent or null `fontMetrics` means `jdk`. Both sides must have the same
known mode. An unknown mode or a comparison of different modes is refused (exit status 2).

Digest evidence (decisions 1410 and 1413). Before any verdict, each side's digest manifests are checked against its
scorecards: one `digests-<suite>.json` per `scorecard-<suite>.json` (a merged file: the manifests together cover its
cases exactly). The directory filenames and declared suites must agree, as must the recorded host and font metrics
mode. Each case belongs to one suite and has a manifest entry, explicit tier booleans and an image count.
Single-image cases can store the image name and tiers on the case itself. Multi-image cases must record one
named `perImage` entry with explicit T1/T2/T3 booleans for every image. Each case tier beyond T0 passes when
T0 passes and every recorded image passes that tier. Image-free cases inherit T0 for those tiers. Every digest
names a plain SVG basename and records a SHA-256 hash. For a T0 pass the digest names and count must match the
scorecard exactly. For a T0 fail the manifest lists what the renderer actually wrote and can be empty.
Built-in mode needs a host id in the scorecards. Both modes refuse missing or malformed evidence
(exit status 2, `VERDICT: REFUSED`). Zero compared images also cause a refusal unless a result fails an
expected T0 pass. A verdict names the number of images compared.

Reported: the two hosts and the mode; cases scored on one side only; T0/T1 differences (there must be none,
except the built-in gate's T1 differences tolerated because our SVGs are byte-identical on both hosts, below,
reported in their own section);
T2 and T3 pass differences; and the images whose bytes differ. Tier differences include both case and image
records. Case-level T2 differences indicate whether our SVGs are byte-identical on both hosts (then the
difference comes from the oracle's output, else from our measurement). The last line is the verdict, by mode:

  jdk      VERDICT: FAIL when T0/T1 differ, the scored cases differ, or two runs on the same host id differ in bytes
                    (the output must be deterministic); VERDICT: PASS otherwise. Byte differences between two hosts
                    are expected (their fonts differ) and reported, not failed.
  builtin  VERDICT: FAIL when T0 differs, T1 differs, the scored cases differ, or any image differs in bytes or exists
                    on one side only, on any two hosts; VERDICT: PASS otherwise. Between two distinct hosts the gate
                    is judged on the byte identity of our output and T0: a T1 difference in a case that has
                    images and whose SVGs are byte-identical on both hosts does not fail. T1 compares our SVG with
                    each host's own oracle output (and comparator input); identical SVGs show that our output
                    matched, so the difference lies on the other side of that comparison. It is reported as
                    tolerated because our SVGs are byte-identical on both hosts. A T1 difference in a case whose
                    bytes differ, whose images exist on one side only, that has no images, or whose T0 differs
                    still fails, and a T0 difference always fails. On the same host id every T1 difference
                    fails. A PASS between two
                    hosts is the WP-7.4 cross-host gate and requires all ten suites on both sides:
                    corpus, corpus-activity, corpus-class, corpus-data, corpus-description, corpus-errors,
                    corpus-object, corpus-oldactivity, corpus-state and corpus-tree. Each must contain at least one
                    scored case, which may have zero images. Both sides must contain every case in the committed
                    baseline scorecard (or the scorecard given by --expected-cases) and agree on the case keys in
                    each suite. When the expected case and a result pass T0, the result's scorecard and digest
                    manifest must match the expected image count and names exactly. A result that fails T0
                    against an expected pass fails the gate even when both hosts record the failure.
                    For a merged scorecard, the manifests supply suite membership.

The JSON report records the verdict, `t0t1` (every T0/T1 difference, as before), `t1ToleratedIdenticalBytes`
(the subset tolerated because our SVGs are byte-identical on both hosts; empty unless that rule applied),
`t0t1Failing` (the rest, which fail the verdict) and `t0t1Rule` (`strict`: every T0/T1 difference fails;
`builtin-cross-host`: T1 differences with byte-identical SVGs on both hosts are tolerated), the expected-case
scorecard's source and path, and whether the gate applied it. The expected scorecard is read only for the distinct-host built-in gate, which also reports its
SHA-256 and key count when available. An unused explicit override is announced in the console.
Exit status 0 for PASS, 1 for FAIL, 2 for unusable input or refused evidence. Standard library only; never runs the oracle.
"""
import argparse
import glob
import hashlib
import json
import os
import re
import sys

from corpus_common import CORPUS, unique_json_object

# The sequence suite writes "corpus". Keep this list in step with the corpus runners and decisions 1397/1410.
GATE_SUITES = frozenset({
    "corpus", "corpus-activity", "corpus-class", "corpus-data", "corpus-description", "corpus-errors",
    "corpus-object", "corpus-oldactivity", "corpus-state", "corpus-tree",
})
EXPECTED_CASES = os.path.join(CORPUS, "baseline", "scorecard.json")
SHA256_HEX = re.compile(r"[0-9a-fA-F]{64}")
IMAGE_TIERS = ("t1", "t2", "t3")


def scorecard_host(card):
    host = (card.get("oracle") or {}).get("host")
    return host if isinstance(host, dict) else {}


def font_mode(record):
    mode = record.get("fontMetrics")
    return "jdk" if mode is None else mode


class Side:
    """One host's results: the scorecards by suite, their cases, host block and T3 raster host, the digest
    manifests by suite (or none) and the font metrics mode."""

    def __init__(self, label, cards, manifests, merged):
        self.label = label
        self.cards = cards
        self.merged = merged
        self.cases = {}
        for card in cards.values():
            self.cases.update(card.get("cases", {}))
        self.oracle = next(iter(cards.values())).get("oracle", {}) or {}
        self.manifests = manifests
        self.images_by_suite = {suite: doc["images"] for suite, doc in manifests.items()
                                if isinstance(doc.get("images"), dict)}
        self.digests = {} if manifests else None
        for images in self.images_by_suite.values():
            for key, per in images.items():
                # Preserve malformed entries so merged scorecards get the same validation as directories.
                self.digests[key] = {name: digest.lower() if isinstance(digest, str) else digest
                                     for name, digest in per.items()} if isinstance(per, dict) else per
        self.font_modes = [font_mode(scorecard_host(card)) for card in cards.values()]
        self.font_modes.extend(font_mode(doc) for doc in manifests.values())

    @property
    def host(self):
        return scorecard_host(next(iter(self.cards.values())))

    @property
    def digest_host(self):
        ids = sorted({doc.get("hostId") for doc in (self.manifests or {}).values() if doc.get("hostId")})
        return ",".join(ids) or None

    @property
    def host_id(self):
        return self.host.get("id") or self.digest_host

    @property
    def mode(self):
        """The modes from all scorecards and digest manifests, once validated."""
        return ",".join(sorted(set(self.font_modes)))


def read_json(path):
    with open(path, encoding="utf-8") as fh:
        try:
            doc = json.load(fh, object_pairs_hook=unique_json_object)
        except (ValueError, RecursionError, MemoryError) as e:
            raise ValueError("%s: %s" % (path, e)) from e
    if not isinstance(doc, dict):
        raise ValueError("%s must contain a JSON object" % path)
    return doc


def load_expected_cases(metadata):
    """Read expected case inventories and record the provenance of those bytes."""
    with open(metadata["path"], "rb") as fh:
        data = fh.read()
    metadata["sha256"] = hashlib.sha256(data).hexdigest()
    card = json.loads(data.decode("utf-8"), object_pairs_hook=unique_json_object)
    cases = card.get("cases") if isinstance(card, dict) else None
    if isinstance(cases, dict):
        metadata["count"] = len(cases)
    if not isinstance(cases, dict) or not cases:
        raise ValueError("must contain a non-empty cases object")
    inventories = {}
    for key, record in cases.items():
        problem = record_problem(record)
        if problem:
            raise ValueError("%s: %s" % (key, problem))
        inventories[key] = frozenset(named_images(record)) if record["t0"] else None
    return inventories


def suite_of(path, prefix):
    return os.path.basename(path)[len(prefix):-len(".json")]


def load_manifests(directory):
    """{suite: manifest} of the `digests-<suite>.json` files in a directory (empty when it holds none)."""
    manifests = {}
    for path in sorted(glob.glob(os.path.join(glob.escape(directory), "digests-corpus*.json"))):
        doc = read_json(path)
        if doc.get("hostId") is not None and not isinstance(doc["hostId"], str):
            raise ValueError("%s: hostId must be a string" % path)
        manifests[suite_of(path, "digests-")] = doc
    return manifests


def load_scorecard(path):
    card = read_json(path)
    if not isinstance(card.get("cases"), dict):
        raise ValueError("%s must contain a cases object" % path)
    oracle = card.get("oracle")
    if oracle is not None and not isinstance(oracle, dict):
        raise ValueError("%s: oracle must be an object" % path)
    host_id = scorecard_host(card).get("id")
    if host_id is not None and not isinstance(host_id, str):
        raise ValueError("%s: oracle.host.id must be a string" % path)
    return card


def load_side(path, digests_dir=None):
    """A Side from a result directory or a merged scorecard file."""
    if os.path.isdir(path):
        if digests_dir is not None:
            raise ValueError("%s: a digest override requires a merged scorecard file" % path)
        files = sorted(glob.glob(os.path.join(glob.escape(path), "scorecard-corpus*.json")))
        if not files:
            raise ValueError("%s holds no scorecard-corpus*.json" % path)
        cards = {suite_of(f, "scorecard-"): load_scorecard(f) for f in files}
        return Side(path, cards, load_manifests(path), False)
    if os.path.isfile(path):
        card = load_scorecard(path)
        return Side(path, {"merged": card}, load_manifests(digests_dir) if digests_dir else {}, True)
    raise ValueError("no such file or directory: %s" % path)


def record_problem(record):
    """Explain why a record cannot supply case-tier or image inventory evidence."""
    if not isinstance(record, dict):
        return "the case record must be an object"
    for tier in ("t0", *IMAGE_TIERS):
        if not isinstance(record.get(tier), bool):
            return "%s must be an explicit boolean" % tier
    count = record.get("images")
    if type(count) is not int or count < 0:
        return "images must be a non-negative integer"
    name = record.get("name")
    if name is not None and (not isinstance(name, str) or not name):
        return "name must be a non-empty string"
    images = record.get("perImage")
    if count <= 1 and "perImage" not in record:
        if (name is not None) != (count == 1):
            return "a case must have a name exactly when it records one image without perImage"
        images = []
    elif not isinstance(images, list) or len(images) != count:
        return "perImage must contain %d image records" % count
    names = set()
    for image in images:
        if not isinstance(image, dict) or not isinstance(image.get("name"), str) or not image["name"]:
            return "perImage must contain image objects with non-empty string names"
        image_name = image["name"]
        if image_name in names:
            return "perImage contains duplicate image name %r" % image_name
        names.add(image_name)
        for tier in IMAGE_TIERS:
            if not isinstance(image.get(tier), bool):
                return "perImage %r: %s must be an explicit boolean" % (image_name, tier)
            if not record["t0"] and image[tier]:
                return "perImage %r: %s must be false when T0 fails" % (image_name, tier)
    if "perImage" in record and name is not None and names != {name}:
        return "name must match the sole perImage name"
    for tier in IMAGE_TIERS:
        if not record["t0"] and record[tier]:
            return "%s must be false when T0 fails" % tier
        if count == 0 and record[tier] != record["t0"]:
            return "%s must agree with T0 for a case with no images" % tier
        # Scorecard writes raw flags. The separate tier comparison discounts legacy skipped T3 placeholders.
        if images and record[tier] != all(image[tier] for image in images):
            return "%s must agree with perImage" % tier
    return None


def coverage_problems(key, record, digests):
    """The digest coverage problems of one case."""
    if not isinstance(digests, dict):
        return ["%s: the digest entry is not an object" % key]
    out = []
    for name, digest in sorted(digests.items()):
        if (len(name) <= len(".svg") or not name.endswith(".svg") or name != name.strip()
                or any(c in name for c in "/\\\0")):
            out.append("%s: invalid digest image name %r (expected a plain .svg basename)" % (key, name))
        if not isinstance(digest, str) or not SHA256_HEX.fullmatch(digest):
            out.append("%s#%s: no SHA-256 digest" % (key, name))
    if not record["t0"]:
        # Digests describe the actual renderer outputs, even when the renderer produced nothing.
        return out
    if len(digests) != record["images"]:
        out.append("%s: %d digests for %d images" % (key, len(digests), record["images"]))
    want = named_images(record).keys()
    out += ["%s#%s: rendered image without a digest" % (key, n) for n in sorted(want - digests.keys())]
    out += ["%s#%s: digest of an image the scorecard does not name" % (key, n) for n in sorted(digests.keys() - want)]
    return out


def evidence_problems(side, expected_cases):
    """Find inconsistent digest evidence and, at the gate, incomplete suites, cases or image inventories."""
    out = []
    manifest_owners = {}
    if side.merged:
        for suite, images in sorted(side.images_by_suite.items()):
            for key in images:
                if key in manifest_owners:
                    out.append("%s: in digests-%s.json and digests-%s.json" % (key, manifest_owners[key], suite))
                manifest_owners[key] = suite
    owners = {}
    invalid = set()
    ids = set()
    for suite, card in side.cards.items():
        if not side.merged and card.get("suite") != suite:
            out.append("scorecard-%s.json records suite %r" % (suite, card.get("suite")))
        ids.add(scorecard_host(card).get("id"))
        for key, record in card["cases"].items():
            if key in owners:
                out.append("%s: in scorecard-%s.json and scorecard-%s.json" % (key, owners[key], suite))
            owners[key] = suite
            problem = record_problem(record)
            if problem:
                out.append("%s: %s: %s" % (manifest_owners.get(key, suite), key, problem))
                invalid.add((suite, key))
    if len(ids) > 1:
        out.append("the scorecards record several host ids: %s" % ", ".join(sorted(map(str, ids))))
    if expected_cases is not None:
        suites = side.manifests if side.merged else side.cards
        missing = GATE_SUITES - suites.keys()
        if missing:
            out.append("WP-7.4 cross-host gate: missing suites: %s" % ", ".join(sorted(missing)))
        for suite in sorted(GATE_SUITES & suites.keys()):
            cases = side.images_by_suite.get(suite) if side.merged else side.cards[suite]["cases"]
            if cases == {}:
                out.append("WP-7.4 cross-host gate: %s has no cases" % suite)
        missing_cases = sorted(expected_cases.keys() - side.cases.keys())
        if missing_cases:
            out.append("WP-7.4 cross-host gate: missing %d expected cases: %s%s" % (
                len(missing_cases), ", ".join(missing_cases[:5]), ", ..." if len(missing_cases) > 5 else ""))
        for key in sorted(expected_cases.keys() & side.cases.keys()):
            want = expected_cases[key]
            suite = owners[key]
            record = side.cases[key]
            if want is None or (suite, key) in invalid or not record["t0"]:
                continue
            actual = named_images(record).keys()
            label = "%s: %s" % (manifest_owners.get(key, suite), key)
            out += ["%s#%s: expected image missing" % (label, n) for n in sorted(want - actual)]
            out += ["%s#%s: image absent from expected inventory" % (label, n) for n in sorted(actual - want)]
    if not side.manifests:
        hint = " (name their directory with --digests-a / --digests-b)" if side.merged else ""
        return out + ["no digests-corpus*.json%s" % hint]
    hid = side.host.get("id")
    mode = font_mode(side.host)
    if not hid and mode == "builtin":
        out.append("the scorecards record no host id: built-in evidence must name its host")
    if not hid and len({doc.get("hostId") for doc in side.manifests.values()}) > 1:
        out.append("the digest manifests come from several hosts")
    for suite, doc in sorted(side.manifests.items()):
        name = "digests-%s.json" % suite
        if doc.get("algorithm", "sha256") != "sha256":
            out.append("%s: unknown digest algorithm %r" % (name, doc.get("algorithm")))
        if doc.get("suite") != suite:
            out.append("%s records suite %r" % (name, doc.get("suite")))
        doc_mode = font_mode(doc)
        if doc_mode != mode:
            out.append("%s records font metrics %s, the scorecards %s" % (name, doc_mode, mode))
        if hid and doc.get("hostId") != hid:
            out.append("%s records host %s, the scorecards %s" % (name, doc.get("hostId"), hid))
        if suite not in side.images_by_suite:
            out.append("%s has no images object" % name)
    if side.merged:
        pairs = [("merged", side.cases, side.digests or {})]
    else:
        for suite in sorted(side.cards.keys() - side.manifests.keys()):
            out.append("scorecard-%s.json has no digests-%s.json" % (suite, suite))
        for suite in sorted(side.manifests.keys() - side.cards.keys()):
            out.append("digests-%s.json has no scorecard-%s.json" % (suite, suite))
        pairs = [(s, side.cards[s]["cases"], side.images_by_suite[s])
                 for s in sorted(side.cards.keys() & side.images_by_suite.keys())]
    for suite, cases, images in pairs:
        out += ["%s: scored, no digest entry" % k for k in sorted(cases.keys() - images.keys())]
        out += ["%s: digest entry, not scored" % k for k in sorted(images.keys() - cases.keys())]
        for key in sorted(cases.keys() & images.keys()):
            if (suite, key) not in invalid:
                label = "%s: %s" % (manifest_owners.get(key, suite), key)
                out += coverage_problems(label, cases[key], images[key])
    return out


def gate_suite_problems(a, b):
    """Compare suite inventories after validating each side's digest coverage."""
    out = []
    for suite in sorted(a.images_by_suite.keys() | b.images_by_suite.keys()):
        images_a = a.images_by_suite.get(suite, {})
        images_b = b.images_by_suite.get(suite, {})
        if images_a.keys() != images_b.keys():
            out.append("%s case keys differ (A %d, B %d cases)" % (suite, len(images_a), len(images_b)))
    return out


def passes(record, tier):
    """Whether a case or image record passes a tier (a legacy skipped T3 is a placeholder, not a pass)."""
    return bool(record.get(tier)) and (tier != "t3" or not (
        record.get("t3Skipped") or record.get("t3Status") == "skipped"))


def named_images(case):
    if "perImage" in case:
        return {image["name"]: image for image in case["perImage"]}
    return {case["name"]: case} if case["images"] else {}


def tier_differences(a, b, tiers):
    """[(case, image or None, tier, a passes, b passes)] for the cases scored on both sides."""
    out = []
    for key in sorted(a.cases.keys() & b.cases.keys()):
        ca, cb = a.cases[key], b.cases[key]
        for t in tiers:
            if passes(ca, t) != passes(cb, t):
                out.append((key, None, t, passes(ca, t), passes(cb, t)))
        if ca.get("perImage") or cb.get("perImage"):
            ia, ib = named_images(ca), named_images(cb)
            for name in sorted(ia.keys() & ib.keys()):
                for t in tiers:
                    if t != "t0" and passes(ia[name], t) != passes(ib[name], t):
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


def compare(a, b, limit=40, expected_cases=None):
    """Print comparison details and return (exit status, report dict, verdict line) for validated evidence."""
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
    # Distinct-host builtin (WP-7.4): T1 compares our SVG with each host's own oracle output. When our SVGs of the case
    # are byte-identical on both hosts, our output matched and a T1 difference does not fail. Image-free cases never
    # qualify: two empty digest entries are no evidence.
    rule = "builtin-cross-host" if builtin and not same_host else "strict"
    t0_cases = {d[0] for d in t01 if d[2] == "t0"}
    t1_tolerated = [d for d in t01 if rule == "builtin-cross-host" and d[2] == "t1" and d[0] not in t0_cases
                    and a.digests.get(d[0]) and b.digests.get(d[0]) and file_bytes_identical(a, b, d[0]) is True]
    t01_failing = [d for d in t01 if d not in t1_tolerated]
    show("T0/T1 differences (must be none)", t01_failing, limit, fmt)
    if rule == "builtin-cross-host":
        show("T1 differences tolerated because our SVGs are byte-identical on both hosts (not failed)",
             t1_tolerated, limit, fmt)
    expected_t0_failures = [
        (key, a.cases[key]["t0"], b.cases[key]["t0"])
        for key, names in sorted((expected_cases or {}).items())
        if names is not None and not (a.cases[key]["t0"] and b.cases[key]["t0"])
    ]
    if expected_t0_failures:
        show("T0 failures against expected passes", expected_t0_failures, limit,
             lambda d: "%s: T0 expected pass, A %s, B %s" % (d[0], word(d[1]), word(d[2])))

    t2_differences = tier_differences(a, b, ("t2",))
    t2 = [d for d in t2_differences if d[1] is None]
    origin = {True: "our SVGs identical on both hosts: the oracle output differs",
              False: "our SVGs differ: our text measurement differs",
              None: "no digests"}
    t2_cause = {}
    for d in t2:
        t2_cause[d[0]] = file_bytes_identical(a, b, d[0])
    show("T2 differences by file", t2, limit, lambda d: fmt(d) + "  [" + origin[t2_cause[d[0]]] + "]")
    t2_images = [d for d in t2_differences if d[1] is not None]
    if t2_images:
        show("T2 differences by image of multi-image files", t2_images, limit, fmt)
    t3_differences = tier_differences(a, b, ("t3",))
    t3 = [d for d in t3_differences if d[1] is None]
    show("T3 differences by file", t3, limit, fmt)
    t3_images = [d for d in t3_differences if d[1] is not None]
    if t3_images:
        show("T3 differences by image", t3_images, limit, fmt)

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
    if t01_failing:
        reasons.append("%d T0/T1 differences" % len(t01_failing))
    if expected_t0_failures:
        reasons.append("%d cases failed T0 against an expected pass" % len(expected_t0_failures))
    if only_a or only_b:
        reasons.append("%d cases scored on one side only" % (len(only_a) + len(only_b)))
    if raw is not None:
        compared, differing, img_a, img_b = raw
        if (same_host or builtin) and (differing or img_a or img_b):
            why = "the same host" if same_host else "font metrics builtin"
            reason = "%d images differ in bytes under %s" % (len(differing) + len(img_a) + len(img_b), why)
            java_a, java_b = a.host.get("javaVersion"), b.host.get("javaVersion")
            if not builtin and java_a and java_b and java_a != java_b:
                reason += ". JDK versions differ (A %s, B %s), which may explain the byte differences" % (
                    java_a, java_b)
            reasons.append(reason)
    t2_ours = sum(1 for v in t2_cause.values() if v is False)
    t2_oracle = sum(1 for v in t2_cause.values() if v is True)
    report = {
        "fontMetrics": mode, "sameHost": same_host,
        "a": {"label": a.label, "hostId": a.host_id, "fontMetrics": a.mode},
        "b": {"label": b.label, "hostId": b.host_id, "fontMetrics": b.mode},
        "casesBoth": len(a.cases.keys() & b.cases.keys()), "casesOnlyA": only_a, "casesOnlyB": only_b,
        "t0t1": [list(d) for d in t01], "t0t1Failing": [list(d) for d in t01_failing],
        "t1ToleratedIdenticalBytes": [list(d) for d in t1_tolerated], "t0t1Rule": rule,
        "t2": [list(d) for d in t2], "t2Images": [list(d) for d in t2_images],
        "expectedT0Failures": [list(d) for d in expected_t0_failures],
        "t3": [list(d) for d in t3], "t3Images": [list(d) for d in t3_images],
        "t2OursDiffer": t2_ours, "t2OursIdentical": t2_oracle,
        "bytes": None if raw is None else {"compared": raw[0], "differ": [list(d) for d in raw[1]],
                                           "onlyA": [list(d) for d in raw[2]], "onlyB": [list(d) for d in raw[3]]},
        "failures": reasons,
    }
    compared = 0 if raw is None else raw[0]
    report["imagesCompared"] = compared
    if compared == 0 and not expected_t0_failures:
        # Passing the gate requires byte evidence. An observed T0 regression can fail it by itself.
        report["refused"] = ["0 images compared"]
        return 2, report, "VERDICT: REFUSED - 0 images compared: no byte evidence for a verdict"
    if reasons:
        return 1, report, "VERDICT: FAIL - %d images compared; %s" % (compared, "; ".join(reasons))
    if builtin:
        tail = "font metrics builtin: all %d images compared are byte-identical%s" % (
            compared, "" if same_host else " across hosts (WP-7.4 cross-host gate met)")
    else:
        tail = "%d images compared, %d differ in bytes%s" % (
            compared, len(raw[1]), " (expected with jdk font metrics on two font environments)"
            if raw[1] and not same_host else "")
    if t1_tolerated:
        head = ("T0 identical on %d cases; %d T1 differences in %d cases tolerated because our SVGs are "
                "byte-identical on both hosts, T1 identical otherwise" % (
                    report["casesBoth"], len(t1_tolerated), len({d[0] for d in t1_tolerated})))
    else:
        head = "T0/T1 identical on %d cases" % report["casesBoth"]
    verdict = ("VERDICT: PASS - %s; T2 differs in %d files (%d where our SVGs differ, %d where "
               "they are identical), T3 in %d files; %s" % (
                   head, len(t2), t2_ours, t2_oracle, len(t3), tail))
    return 0, report, verdict


def compare_evidence(a, b, limit, expected_cases):
    problems = {"a": evidence_problems(a, expected_cases), "b": evidence_problems(b, expected_cases)}
    if problems["a"] or problems["b"]:
        for side, label in ((a, "A"), (b, "B")):
            show("evidence problems on %s (%s)" % (label, side.label), problems[label.lower()], limit)
        verdict = "VERDICT: REFUSED - incomplete or mismatched corpus evidence (%d problems on A, %d on B)" % (
            len(problems["a"]), len(problems["b"]))
        return 2, {"fontMetrics": a.mode, "refused": problems, "imagesCompared": 0}, verdict
    if expected_cases is not None:
        cross_host = gate_suite_problems(a, b)
        if cross_host:
            show("WP-7.4 cross-host suite inventory mismatches", cross_host, limit)
            verdict = "VERDICT: REFUSED - %d WP-7.4 cross-host suite inventory mismatches" % len(cross_host)
            report = {"fontMetrics": a.mode, "refused": dict(problems, crossHost=cross_host), "imagesCompared": 0}
            return 2, report, verdict
    return compare(a, b, limit, expected_cases)


def compare_inputs(args, metadata):
    """Load both sides and compare them, returning a report even when loading fails."""
    mode = None
    try:
        a = load_side(args.a, args.digests_a)
        b = load_side(args.b, args.digests_b)
    except (OSError, ValueError) as e:
        reason = "could not load corpus evidence: %s" % e
    else:
        unknown = sorted({repr(m) for m in a.font_modes + b.font_modes if m not in ("jdk", "builtin")})
        if unknown:
            reason = "unknown font metrics mode: %s (expected jdk or builtin)" % ", ".join(unknown)
        elif a.mode != b.mode or "," in a.mode:
            reason = ("the font metrics modes differ (A %s, B %s): compare a default run "
                      "(target/conformance/) with a default run, and a built-in run "
                      "(target/conformance/built-in-font-metrics/) with a built-in run" % (a.mode, b.mode))
        else:
            mode = a.mode
            if mode != "builtin" or a.host_id == b.host_id:
                if args.expected_cases is not None:
                    print("Expected-cases override %s is not applied outside built-in comparisons between distinct hosts"
                          % metadata["path"])
                return compare_evidence(a, b, args.list, None)
            try:
                expected_cases = load_expected_cases(metadata)
            except (OSError, ValueError, RecursionError, MemoryError) as e:
                reason = "WP-7.4 cross-host gate: could not load expected cases from %s: %s" % (metadata["path"], e)
            else:
                metadata["applied"] = True
                return compare_evidence(a, b, args.list, expected_cases)
    return 2, {"fontMetrics": mode, "refused": [reason], "imagesCompared": 0}, "VERDICT: REFUSED - " + reason


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("a", help="host A: a result directory or a merged scorecard file")
    ap.add_argument("b", help="host B: a result directory or a merged scorecard file")
    ap.add_argument("--digests-a", help="directory with host A's digests-corpus*.json (merged scorecard A only)")
    ap.add_argument("--digests-b", help="directory with host B's digests-corpus*.json (merged scorecard B only)")
    ap.add_argument("--expected-cases", metavar="PATH",
                    help="scorecard with required WP-7.4 cases and images (distinct-host built-in comparisons only;"
                         " default: committed baseline)")
    ap.add_argument("--list", type=int, default=40, help="list at most N entries per section (default 40)")
    ap.add_argument("--json", help="also write the report as JSON to this file")
    args = ap.parse_args(argv)
    override = args.expected_cases is not None
    metadata = {
        "path": os.path.abspath(args.expected_cases if override else EXPECTED_CASES),
        "source": "override" if override else "default-baseline", "sha256": None, "count": None, "applied": False,
    }
    status, report, verdict = compare_inputs(args, metadata)
    report["verdict"] = ("PASS", "FAIL", "REFUSED")[status]
    report["expectedCases"] = metadata
    if args.json:
        with open(args.json, "w", encoding="utf-8", newline="\n") as fh:
            json.dump(report, fh, indent=2, sort_keys=True)
    if metadata["applied"]:
        provenance = "expected cases from %s %s (%d %s, SHA-256 %s)" % (
            metadata["source"], metadata["path"], metadata["count"],
            "key" if metadata["count"] == 1 else "keys", metadata["sha256"])
        if override and status in (0, 1):
            verdict += "; " + provenance
        else:
            print(provenance)
    print(verdict)
    return status


if __name__ == "__main__":
    # Corpus keys and host labels can contain characters unavailable in the terminal's encoding.
    sys.stdout.reconfigure(errors="backslashreplace")
    sys.exit(main())
