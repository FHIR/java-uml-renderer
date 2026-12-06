"""Font-metrics sidecars of official output (decision 1433). Standard library only.

`official/font-metrics.json` records, for every text run of every stored SVG of the folder, the width, line height
and ascent the JDK measures on the oracle host, bound to the SVG's SHA-256 and to the host and font fingerprints.
Font-dependent tests on another host read it to tell a font difference from a defect.

The measuring is done by `org.hl7.fhir.uml.text.FontMetricsProbe` (shared Java test support, compiled into the core
module's test classes) in one long-lived JVM: it measures with the renderer's own JDK text measurer, reads the SVG
bytes itself and refuses bytes whose SHA-256 is not the requested one. PlantUML is never involved here.

The writer only ever adds or replaces `font-metrics.json`: it never writes, moves or deletes an SVG or `oracle.json`.
It refuses a folder (writing nothing) whose SVGs do not have the SHA-256 recorded in `oracle.json`, whose
`font_list_hash` is empty, whose probe answers are malformed, which has a text run whose font cannot be read, or
where a `textLength` is not a non-negative number or disagrees with the measured width (see check_run). Remeasuring
stored output also needs the host check, and never replaces a valid `captured` sidecar without `force`.
"""
import hashlib
import json
import math
import os
import queue
import re
import subprocess
import tempfile
import threading
from xml.parsers import expat

FILE_NAME = "font-metrics.json"
SCHEMA = 1
FORMAT = "font-metrics-sidecar"
CAPTURED = "captured"        # measured in the runner invocation that rendered the SVG
REMEASURED = "remeasured"    # measured later, for stored output of a checked host
MEASURER = "jdk"
PROBE_CLASS = "org.hl7.fhir.uml.text.FontMetricsProbe"
PROBE_PROTOCOL = 2
PROBE_TIMEOUT = 120          # seconds the probe may take to start or to answer one request
BUILD_COMMAND = "./mvnw -q -pl org.hl7.fhir.uml.core test-compile"
ORACLE_FIELDS = ("version", "os", "java", "font_list_hash")
REQUIRED_HOST_FIELDS = ("id", "os", "arch", "fontFamiliesHash", "fontMetrics", "fontMetricsHash",
                        "awtFontMetricsHash")
SAME_ENVIRONMENT = ("fontFamiliesHash", "fontMetricsHash", "awtFontMetricsHash")
BASELINE_MATCH = ("os", "arch", "fontFamiliesHash", "fontMetricsHash")
IMAGE_STATUSES = ("ok", "error")

# The cross-check of every measured run against the SVG's textLength (owner answer of 2026-12-06, decision 1433).
TEXT_LENGTH_TOLERANCE = 0.01                 # px; per character for a run made only of en, em and thin spaces
LINE_BREAKS = frozenset("\n\r\u000b\u000c\u0085\u2028\u2029")   # as SvgTextRuns.LINE_BREAKS
EM_FRACTION_SPACES = frozenset("\u2002\u2003\u2009")
CHECK_COUNTS = ("runs", "checked", "agreed", "multiLine", "emFraction", "noTextLength")
_TEXT_LENGTH = re.compile(r"(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)\Z")


class Refused(Exception):
    """A folder's sidecar cannot be written; nothing was written for it."""


class ProbeError(Exception):
    """The measuring JVM failed or answered out of protocol."""


# ---------------------------------------------------------------- the measuring JVM

def _newest_mtime(paths):
    newest = 0.0
    for top in paths:
        for dp, _, fn in os.walk(top):
            for f in fn:
                if f.endswith(".java"):
                    newest = max(newest, os.path.getmtime(os.path.join(dp, f)))
    return newest


def probe_command(root):
    """The command that starts the probe from the core module's compiled classes. Exits with the build command to
    run when they are missing or older than the sources they are compiled from."""
    target = os.path.join(root, "org.hl7.fhir.uml.core", "target")
    classes, tests = os.path.join(target, "classes"), os.path.join(target, "test-classes")
    compiled = os.path.join(tests, *PROBE_CLASS.split(".")) + ".class"
    if not os.path.isfile(compiled) or not os.path.isdir(classes):
        raise SystemExit("oracle: the font-metrics probe is not built; run `%s` first (or pass --no-font-metrics)"
                         % BUILD_COMMAND)
    sources = [os.path.join(root, "org.hl7.fhir.uml.core", "src", "main", "java"),
               os.path.join(root, "tools", "java-test-support", "src")]
    if _newest_mtime(sources) > os.path.getmtime(compiled):
        raise SystemExit("oracle: the font-metrics probe is older than its sources; run `%s` first" % BUILD_COMMAND)
    home = os.environ.get("JAVA_HOME")
    java = os.path.join(home, "bin", "java") if home else "java"
    return [java, "-Djava.awt.headless=true", "-cp", os.pathsep.join([classes, tests]), PROBE_CLASS]


class Probe:
    """One probe JVM, shared by the runner's worker threads (requests are serialised). Every read is bounded by
    `timeout`; a probe that does not answer in time is killed."""

    def __init__(self, cmd, timeout=PROBE_TIMEOUT):
        self._lock = threading.Lock()
        self._timeout = timeout
        self._p = subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE)
        self._lines = queue.Queue()
        threading.Thread(target=self._pump, daemon=True).start()
        try:
            ready = self._read()
        except ProbeError:
            self.close()
            raise
        if not isinstance(ready, dict) or ready.get("ready") is not True or ready.get("protocol") != PROBE_PROTOCOL:
            self.close()
            raise ProbeError("font-metrics probe did not start: %r" % (ready,))

    def _pump(self):
        out = self._p.stdout
        assert out is not None
        for line in iter(out.readline, b""):
            self._lines.put(line)
        self._lines.put(b"")

    def _read(self):
        try:
            line = self._lines.get(timeout=self._timeout)
        except queue.Empty:
            self._p.kill()
            raise ProbeError("font-metrics probe did not answer within %s s" % self._timeout)
        if not line:
            self._lines.put(b"")          # later reads see the end too
            raise ProbeError("font-metrics probe ended unexpectedly (exit %s)" % self._p.poll())
        try:
            return json.loads(line.decode("utf-8"))
        except ValueError as e:
            raise ProbeError("font-metrics probe answered out of protocol: %s" % e)

    def measure(self, svg, sha256, oracle):
        """The probe's answer for one SVG, as parsed JSON (validated by the caller)."""
        request = json.dumps({"svg": os.path.abspath(svg), "sha256": sha256, "oracle": oracle}) + "\n"
        with self._lock:
            try:
                stdin = self._p.stdin
                assert stdin is not None
                stdin.write(request.encode("utf-8"))
                stdin.flush()
            except OSError as e:
                raise ProbeError("font-metrics probe is not reading: %s" % e)
            return self._read()

    def close(self):
        try:
            if self._p.stdin is not None:
                self._p.stdin.close()
        except OSError:
            pass
        try:
            self._p.wait(timeout=30)
        except subprocess.TimeoutExpired:
            self._p.kill()
            self._p.wait()
        if self._p.stdout is not None:
            self._p.stdout.close()


# ---------------------------------------------------------------- binding to the stored output

def _sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def has_images(meta):
    return isinstance(meta, dict) and meta.get("status") in IMAGE_STATUSES and bool(meta.get("images"))


def verified_images(official, meta):
    """[(name, path, sha256)] of the images oracle.json lists, each checked against its file. Refused when one is
    missing, has another SHA-256, or an SVG of the folder is not listed."""
    out, listed = [], set()
    images = meta.get("images")
    if not isinstance(images, list):
        raise Refused("oracle.json has no image list")
    for image in images:
        name = image.get("name") if isinstance(image, dict) else None
        sha = image.get("sha256") if isinstance(image, dict) else None
        if not isinstance(name, str) or os.path.basename(name) != name or not name \
                or not isinstance(sha, str) or not sha:
            raise Refused("oracle.json lists an image without a plain name or SHA-256: %r" % (image,))
        path = os.path.join(official, name)
        if not os.path.isfile(path):
            raise Refused("%s is listed in oracle.json but missing" % name)
        actual = _sha256_file(path)
        if actual != sha:
            raise Refused("%s has SHA-256 %s, not the %s recorded in oracle.json" % (name, actual, sha))
        out.append((name, path, sha))
        listed.add(name)
    for fn in sorted(os.listdir(official)):
        if fn.lower().endswith(".svg") and fn not in listed:
            raise Refused("%s is not listed in oracle.json" % fn)
    return out


BASELINE = os.path.join("testdata", "corpus", "baseline")


def reference_hosts(root):
    """The host blocks of the committed corpus baselines (scorecard.json and hosts/*.json): each records a host's
    JDK font fingerprints next to the oracle font list (oracleFontListHash) of the output approved on it."""
    paths = [os.path.join(root, BASELINE, "scorecard.json")]
    hosts_dir = os.path.join(root, BASELINE, "hosts")
    if os.path.isdir(hosts_dir):
        paths += [os.path.join(hosts_dir, f) for f in sorted(os.listdir(hosts_dir)) if f.endswith(".json")]
    out = []
    for path in paths:
        try:
            with open(path, encoding="utf-8") as f:
                doc = json.load(f)
        except (OSError, ValueError):
            continue
        oracle = doc.get("oracle") if isinstance(doc, dict) else None
        host = oracle.get("host") if isinstance(oracle, dict) else None
        if isinstance(host, dict):
            out.append(host)
    return out


def font_list(meta):
    fonts = meta.get("font_list_hash") if isinstance(meta, dict) else None
    if not isinstance(fonts, str) or not fonts:
        raise Refused("oracle.json has no font_list_hash")
    return fonts


def check_reference(meta, host, references):
    """Remeasuring stored output is equivalent to measuring it when it was rendered only in the font environment it
    was rendered in. A committed baseline host block ties the output's oracle font list (font_list_hash, shared by
    feature oracle metadata and the corpus baseline) to that host's OS, architecture and JDK font fingerprints; this
    host must have the same ones. No PlantUML is run for this check."""
    fonts = font_list(meta)
    candidates = [r for r in references if r.get("fontMetrics", MEASURER) == MEASURER
                  and fonts in str(r.get("oracleFontListHash", "")).split(",")]
    if not candidates:
        raise Refused("no committed baseline host records the oracle font list %s; measure while rendering on the "
                      "oracle host instead" % fonts[:12])
    for r in candidates:
        if all(r.get(k) and r.get(k) == host.get(k) for k in BASELINE_MATCH):
            return r
    raise Refused("this host's OS, architecture and JDK font fingerprints (%s) are not those of the baseline host %s "
                  "that records the oracle font list %s"
                  % (", ".join(str(host.get(k))[:12] for k in BASELINE_MATCH), candidates[0].get("id"), fonts[:12]))


def oracle_block(meta):
    return {k: meta.get(k) for k in ORACLE_FIELDS}


# ---------------------------------------------------------------- probe answers and the textLength cross-check

def _number(v):
    return isinstance(v, (int, float)) and not isinstance(v, bool) and math.isfinite(v)


def validated(name, sha, answer):
    """(host, runs, unreadable) of a probe answer; Refused when it is not a well-formed answer for these bytes."""
    if not isinstance(answer, dict):
        raise Refused("%s: the probe answered %s, not an object" % (name, type(answer).__name__))
    if answer.get("ok") is not True:
        raise Refused("%s: %s" % (name, answer.get("error", "the probe refused it")))
    if answer.get("sha256") != sha:
        raise Refused("%s: the probe measured bytes with SHA-256 %s, not %s" % (name, answer.get("sha256"), sha))
    host = answer.get("host")
    if not isinstance(host, dict) or any(not isinstance(host.get(k), str) or not host.get(k)
                                         for k in REQUIRED_HOST_FIELDS) or host.get("fontMetrics") != MEASURER:
        raise Refused("%s: the probe's host block lacks %s" % (name, ", ".join(REQUIRED_HOST_FIELDS)))
    runs = answer.get("runs")
    if runs is None:
        unreadable = answer.get("unreadable")
        if not isinstance(unreadable, str) or not unreadable:
            raise Refused("%s: the probe returned no runs and no reason" % name)
        return host, [], unreadable
    if not isinstance(runs, list):
        raise Refused("%s: the probe's runs are not a list" % name)
    for i, row in enumerate(runs):
        ok = isinstance(row, list) and len(row) == 10 and isinstance(row[0], str) \
            and (row[8] is None or isinstance(row[8], str))
        if ok and row[1] is None:
            ok = all(v is None for v in row[2:8]) and row[9] is None
        elif ok:
            ok = isinstance(row[1], str) and _number(row[2]) and row[2] > 0 and isinstance(row[3], bool) \
                and isinstance(row[4], bool) and all(_number(v) for v in row[5:8]) \
                and (_number(row[9]) if multi_line(row[0]) else row[9] is None)
        if not ok:
            raise Refused("%s: run %d of the probe's answer is malformed: %r" % (name, i, row))
    return host, runs, None


def multi_line(text):
    return any(c in LINE_BREAKS for c in text)


def text_length_kind(text):
    """How a run's width is compared with its textLength:
    - "multiLine": the text holds a line break. One SVG text element is laid out as several lines, and the oracle's
      textLength is the width of the text without its line breaks, which JdkTextMeasurer (measuring one line, a break
      as a space) gives for the text with the breaks removed. Compared within TEXT_LENGTH_TOLERANCE.
    - "emFraction": the text is made only of en, em and thin spaces, which JdkTextMeasurer sizes by a fixed em
      fraction rather than from the font; the oracle's thin space is slightly wider. Compared within
      TEXT_LENGTH_TOLERANCE per character.
    - None: any other run, compared within TEXT_LENGTH_TOLERANCE."""
    if multi_line(text):
        return "multiLine"
    if text and all(c in EM_FRACTION_SPACES for c in text):
        return "emFraction"
    return None


def check_run(name, i, row, counts):
    """Check one measured run against its textLength and count it; Refused on an unmeasurable font, a textLength
    that is not a non-negative number, or a disagreement beyond the run's tolerance."""
    text, text_length = row[0], row[8]
    counts["runs"] += 1
    if row[1] is None:
        raise Refused("%s run %d %r: its font cannot be read from the SVG, so the run cannot be measured"
                      % (name, i, text[:40]))
    if text_length is None:
        counts["noTextLength"] += 1
        return
    if not _TEXT_LENGTH.match(text_length):
        raise Refused("%s run %d: textLength %r is not a non-negative number" % (name, i, text_length))
    expected = float(text_length)
    kind = text_length_kind(text)
    if kind == "multiLine":
        width, tolerance, what = row[9], TEXT_LENGTH_TOLERANCE, "without its line breaks "
    elif kind == "emFraction":
        width, tolerance, what = row[5], TEXT_LENGTH_TOLERANCE * len(text), ""
    else:
        width, tolerance, what = row[5], TEXT_LENGTH_TOLERANCE, ""
    counts["checked"] += 1
    if kind:
        counts[kind] += 1
    if not abs(width - expected) <= tolerance:
        raise Refused("%s run %d %r: the JDK measures it %sas %r px, the SVG's textLength is %s (tolerance %s px)"
                      % (name, i, text[:40], what, width, text_length, round(tolerance, 6)))
    counts["agreed"] += 1


def new_counts():
    return {k: 0 for k in CHECK_COUNTS}


def build(meta, provenance, measured, counts):
    """The sidecar document: measured is [(name, sha256, host, runs, unreadable)]."""
    fonts, font_index, images, host = [], {}, [], None
    for name, sha, answer_host, runs, unreadable in measured:
        if host is None:
            host = answer_host
        elif any(answer_host.get(k) != host.get(k) for k in SAME_ENVIRONMENT):
            raise Refused("font fingerprints changed while measuring")
        if unreadable is not None:      # not well-formed XML: bound, but without runs
            images.append({"name": name, "sha256": sha, "unreadable": unreadable, "runs": []})
            continue
        rows = []
        for row in runs:
            text = row[0]
            family, size, bold, italic, width, line_height, ascent = row[1:8]
            key = (family, float(size), bold, italic)
            i = font_index.get(key)
            if i is None:
                i = font_index[key] = len(fonts)
                fonts.append({"family": family, "size": float(size), "bold": bold, "italic": italic,
                              "lineHeight": line_height, "ascent": ascent})
            elif (fonts[i]["lineHeight"], fonts[i]["ascent"]) != (line_height, ascent):
                raise Refused("font %r measured with two line heights" % (key,))
            rows.append([text, i, width])
        images.append({"name": name, "sha256": sha, "runs": rows})
    checks = {"textLength": dict({"tolerance": TEXT_LENGTH_TOLERANCE}, **{k: counts[k] for k in CHECK_COUNTS})}
    return {"schema": SCHEMA, "format": FORMAT, "provenance": provenance, "measurer": MEASURER, "units": "px",
            "oracle": oracle_block(meta), "host": host or {}, "checks": checks, "fonts": fonts, "images": images}


def _js(value):
    s = json.dumps(value, ensure_ascii=False)
    try:
        s.encode("utf-8")
        return s
    except UnicodeEncodeError:     # a lone surrogate: keep the file valid UTF-8
        return json.dumps(value)


def _inline(block):
    return "{%s}" % ", ".join("%s: %s" % (_js(k), _inline(v) if isinstance(v, dict) else _js(v))
                              for k, v in block.items())


def dumps(sidecar):
    """Deterministic text: members in a fixed order, one font and one run per line."""
    lines = ["{"]
    for key in ("schema", "format", "provenance", "measurer", "units"):
        lines.append("  %s: %s," % (_js(key), _js(sidecar[key])))
    for key in ("oracle", "host", "checks"):
        lines.append("  %s: %s," % (_js(key), _inline(sidecar[key])))
    lines.append('  "fonts": [')
    fonts = [_js(f) for f in sidecar["fonts"]]
    lines.extend("    %s%s" % (f, "," if i + 1 < len(fonts) else "") for i, f in enumerate(fonts))
    lines.append("  ],")
    lines.append('  "images": [')
    for n, image in enumerate(sidecar["images"]):
        unreadable = (", %s: %s" % (_js("unreadable"), _js(image["unreadable"]))) if "unreadable" in image else ""
        lines.append("    {%s: %s, %s: %s%s, \"runs\": [" % (_js("name"), _js(image["name"]), _js("sha256"),
                                                           _js(image["sha256"]), unreadable))
        runs = [_js(r) for r in image["runs"]]
        lines.extend("      %s%s" % (r, "," if i + 1 < len(runs) else "") for i, r in enumerate(runs))
        lines.append("    ]}%s" % ("," if n + 1 < len(sidecar["images"]) else ""))
    lines.append("  ]")
    lines.append("}")
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------- an existing sidecar

def _existing(target):
    """The existing sidecar as parsed JSON; None when there is none or it is not a JSON object (malformed: stale)."""
    try:
        with open(target, encoding="utf-8") as f:
            doc = json.load(f)
    except (OSError, ValueError):
        return None
    return doc if isinstance(doc, dict) else None


def _count(v):
    return isinstance(v, int) and not isinstance(v, bool) and v >= 0


SVG_NAMESPACE = "http://www.w3.org/2000/svg"


class _DocumentType(Exception):
    """An SVG with a document type declaration, which SvgTextRuns refuses."""


def svg_runs(path):
    """[(text, textLength or None)] of an SVG's text elements, selected and ordered as SvgTextRuns does (local name
    `text` in the SVG namespace or in none, below the root, in document order; the text of all descendants). None when
    the SVG cannot be read here: not well-formed XML, a document type declaration (rejected by the parser, as
    SvgTextRuns does), or an encoding expat does not know. Needs no JDK and never raises. An SVG the JDK reads but
    this does not makes a sidecar stale, so it is re-measured rather than kept, unless the sidecar already records
    that SVG as unreadable."""
    try:
        with open(path, "rb") as f:
            data = f.read()
    except OSError:
        return None
    runs, open_runs = [], []
    parser = expat.ParserCreate(namespace_separator=" ")

    def start(name, attrs):
        uri, _, local = name.rpartition(" ")
        if open_runs and local == "text" and uri in ("", SVG_NAMESPACE):
            runs.append(([], attrs.get("textLength")))
            open_runs.append(runs[-1][0])
        else:
            open_runs.append(None)

    def end(_name):
        open_runs.pop()

    def characters(text):
        for parts in open_runs:
            if parts is not None:
                parts.append(text)

    def doctype(*_):
        raise _DocumentType()

    parser.StartElementHandler = start
    parser.EndElementHandler = end
    parser.CharacterDataHandler = characters
    parser.StartDoctypeDeclHandler = doctype
    try:
        parser.Parse(data, True)
    except (expat.ExpatError, _DocumentType, LookupError, UnicodeError, ValueError):
        return None
    return [("".join(parts), text_length) for parts, text_length in runs]


def _consistent_with_svgs(listed, images, check):
    """Whether the stored runs agree with the bound SVGs as far as they can be checked without the JDK: the same run
    texts, the coverage counts recomputed from the SVGs' textLength attributes, and every stored width within its
    tolerance of the textLength (a multi-line run's stored width, measured with its breaks as spaces, cannot be)."""
    recount = new_counts()
    for (_, path, _), image in zip(images, listed):
        parsed = svg_runs(path)
        if "unreadable" in image:
            if parsed is not None:
                return False
            continue
        if parsed is None or len(parsed) != len(image["runs"]):
            return False
        for (text, text_length), row in zip(parsed, image["runs"]):
            if text != row[0]:
                return False
            recount["runs"] += 1
            if text_length is None:
                recount["noTextLength"] += 1
                continue
            if not _TEXT_LENGTH.match(text_length):
                return False
            kind = text_length_kind(text)
            recount["checked"] += 1
            recount["agreed"] += 1
            if kind:
                recount[kind] += 1
            if kind == "multiLine":
                continue
            tolerance = TEXT_LENGTH_TOLERANCE * (len(text) if kind == "emFraction" else 1)
            if not abs(row[2] - float(text_length)) <= tolerance:
                return False
    return all(check[k] == recount[k] for k in CHECK_COUNTS)


def _valid_existing(old, meta, images):
    """Whether an existing sidecar is fully valid for this folder's stored output: schema 1 with a known provenance,
    the folder's oracle block, a full host block, a well-formed font table, exactly these images with these SHA-256,
    every run naming a font of the table, a passed textLength check whose counts add up to the runs, and runs that
    agree with the bound SVGs (_consistent_with_svgs)."""
    try:
        if old.get("schema") != SCHEMA or old.get("format") != FORMAT or old.get("measurer") != MEASURER \
                or old.get("units") != "px" or old.get("provenance") not in (CAPTURED, REMEASURED):
            return False
        if old.get("oracle") != oracle_block(meta):
            return False
        host = old["host"]
        if not isinstance(host, dict) or host.get("fontMetrics") != MEASURER \
                or any(not isinstance(host.get(k), str) or not host.get(k) for k in REQUIRED_HOST_FIELDS):
            return False
        fonts, keys = old["fonts"], set()
        if not isinstance(fonts, list):
            return False
        for f in fonts:
            key = (f["family"], f["size"], f["bold"], f["italic"])
            if not isinstance(f["family"], str) or not f["family"] or not _number(f["size"]) or f["size"] <= 0 \
                    or not isinstance(f["bold"], bool) or not isinstance(f["italic"], bool) \
                    or not _number(f["lineHeight"]) or not _number(f["ascent"]) or key in keys:
                return False
            keys.add(key)
        listed = old["images"]
        if not isinstance(listed, list) or [(i["name"], i["sha256"]) for i in listed] \
                != [(name, sha) for name, _, sha in images]:
            return False
        runs = 0
        for image in listed:
            rows = image["runs"]
            if not isinstance(rows, list) or ("unreadable" in image and (rows or not isinstance(
                    image["unreadable"], str) or not image["unreadable"])):
                return False
            for row in rows:
                if not isinstance(row, list) or len(row) != 3 or not isinstance(row[0], str) \
                        or not _count(row[1]) or row[1] >= len(fonts) or not _number(row[2]):
                    return False
            runs += len(rows)
        check = old["checks"]["textLength"]
        if not isinstance(check, dict) or check.get("tolerance") != TEXT_LENGTH_TOLERANCE \
                or not all(_count(check.get(k)) for k in CHECK_COUNTS):
            return False
        return check["agreed"] == check["checked"] and check["runs"] == runs \
            and check["checked"] + check["noTextLength"] == runs \
            and check["multiLine"] + check["emFraction"] <= check["checked"] \
            and _consistent_with_svgs(listed, images, check)
    except (AttributeError, TypeError, KeyError, IndexError):
        return False


def _same_measurements(old, new):
    """Whether an existing sidecar holds the same measurements of the same SVG bytes in the same font environment
    (its provenance and the host's recorded versions may differ)."""
    try:
        oh, nh = old["host"], new["host"]
        return all(oh.get(k) == nh.get(k) for k in SAME_ENVIRONMENT) and old.get("oracle") == new["oracle"] \
            and old.get("checks") == new["checks"] and old.get("fonts") == new["fonts"] \
            and old.get("images") == new["images"]
    except (AttributeError, TypeError, KeyError):
        return False


def write_sidecar(official, meta, probe, provenance, force=False, host_check=None, keep_bound=False):
    """Measure the folder's images and write its sidecar. Returns
    - "written",
    - "up-to-date": an existing valid sidecar holds the same measurements and is left as it is, provenance included,
    - "kept": with keep_bound, an existing fully valid sidecar bound to the stored bytes is left unmeasured,
    - "no-images".
    A remeasure (provenance REMEASURED) needs host_check(meta, host block), which may refuse the measuring host.
    A remeasure never replaces a valid `captured` sidecar with other measurements unless `force`: it is refused.
    Raises Refused; a malformed or invalid existing sidecar is stale, never an error."""
    if provenance == REMEASURED and host_check is None:
        raise ValueError("remeasuring stored output needs the host check")
    if not has_images(meta):
        return "no-images"
    font_list(meta)
    images = verified_images(official, meta)
    target = os.path.join(official, FILE_NAME)
    old = _existing(target)
    old_valid = old is not None and _valid_existing(old, meta, images)
    if keep_bound and old_valid and not force:
        return "kept"
    oracle = oracle_block(meta)
    counts = new_counts()
    measured = []
    for name, path, sha in images:
        host, runs, unreadable = validated(name, sha, probe.measure(path, sha, oracle))
        for i, row in enumerate(runs):
            check_run(name, i, row, counts)
        measured.append((name, sha, host, runs, unreadable))
    for name, path, sha in images:       # the measured bytes are still the stored ones
        if _sha256_file(path) != sha:
            raise Refused("%s changed while it was measured" % name)
    sidecar = build(meta, provenance, measured, counts)
    if host_check is not None:
        host_check(meta, sidecar["host"])
    if not force and old_valid:
        if _same_measurements(old, sidecar):
            return "up-to-date"
        if old["provenance"] == CAPTURED and provenance == REMEASURED:
            raise Refused("a valid captured sidecar records other measurements of these SVGs; it is kept (--force "
                          "replaces it, after the same checks)")
    fd, tmp = tempfile.mkstemp(prefix=".font-metrics-", suffix=".tmp", dir=official)
    try:
        with os.fdopen(fd, "w", encoding="utf-8", newline="\n") as f:
            f.write(dumps(sidecar))
        # Runner invocations on one output folder must not run concurrently (no locking, as for the CLI). Re-reading
        # the destination right before publishing only narrows the window in which a capture written meanwhile
        # could be replaced by this remeasure.
        latest = _existing(target)
        if not force and provenance == REMEASURED and latest is not None and latest.get("provenance") == CAPTURED \
                and _valid_existing(latest, meta, images):
            os.remove(tmp)
            if _same_measurements(latest, sidecar):
                return "up-to-date"
            raise Refused("a valid captured sidecar was written while measuring; it is kept (--force replaces it)")
        os.replace(tmp, target)
    except BaseException:
        if os.path.exists(tmp):
            os.remove(tmp)
        raise
    return "written"
