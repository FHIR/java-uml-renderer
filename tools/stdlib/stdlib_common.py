"""Shared helpers for the bundled-icon generators in tools/stdlib/. Standard library only.

A generator (one per upstream, e.g. gen_openiconic.py) reads a pinned upstream checkout, turns its
SVG sources into compact resources under org.hl7.fhir.uml.core/src/main/resources/, and writes a lock
file under tools/stdlib/lock/. Everything here is deterministic: sorted order, LF newlines, UTF-8,
no timestamps, so a rerun against the same pin is byte-identical.
"""
import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from decimal import Decimal

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RESOURCES = os.path.join(ROOT, "org.hl7.fhir.uml.core", "src", "main", "resources")
LOCK_DIR = os.path.join(ROOT, "tools", "stdlib", "lock")

SVG_NS = "http://www.w3.org/2000/svg"


class StdlibError(Exception):
    """A condition the user must resolve; reported without a traceback."""


# ---------------------------------------------------------------- hashing / files

def sha256_bytes(data):
    return hashlib.sha256(data).hexdigest()


def sha256_file(path):
    with open(path, "rb") as f:
        return sha256_bytes(f.read())


def read_bytes(path):
    with open(path, "rb") as f:
        return f.read()


def write_bytes(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def rel_to_root(path):
    return os.path.relpath(path, ROOT).replace(os.sep, "/")


# ---------------------------------------------------------------- git checkout handling

def _git(checkout, *args):
    try:
        r = subprocess.run(["git", "-C", checkout] + list(args), capture_output=True, text=True)
    except FileNotFoundError:
        raise StdlibError("git is not on the path")
    if r.returncode != 0:
        raise StdlibError("git %s failed in %s: %s" % (" ".join(args), checkout, r.stderr.strip()))
    return r.stdout


def ensure_checkout(checkout, url, commit, allow_clone):
    """Return the checkout path, cloning at the pin when it is missing and cloning is allowed."""
    if not os.path.isdir(checkout):
        if not allow_clone:
            raise StdlibError("no upstream checkout at %s (run without --check to clone it)" % checkout)
        print("cloning %s into %s" % (url, checkout))
        r = subprocess.run(["git", "clone", "--quiet", url, checkout])
        if r.returncode != 0:
            raise StdlibError("git clone failed")
        _git(checkout, "-c", "advice.detachedHead=false", "checkout", "--quiet", commit)
    return checkout


def verify_checkout(checkout, commit, paths):
    """Refuse unless the checkout is at the pin and `paths` (relative) are unmodified."""
    head = _git(checkout, "rev-parse", "HEAD").strip()
    if head != commit:
        raise StdlibError(
            "checkout %s is at %s, but the pin is %s; run `git -C %s checkout %s`"
            % (checkout, head, commit, checkout, commit))
    dirty = _git(checkout, "status", "--porcelain", "--", *paths).strip()
    if dirty:
        raise StdlibError("checkout %s has local changes under %s:\n%s" % (checkout, " ".join(paths), dirty))


def list_blobs(checkout, commit, directory, suffix):
    """Sorted paths (relative to the repository root) of the files under `directory` in `commit`'s tree."""
    out = _git(checkout, "ls-tree", "-r", "--name-only", commit, "--", directory)
    return sorted(p for p in out.splitlines() if p.endswith(suffix) and p.startswith(directory.rstrip("/") + "/"))


def blob_bytes(checkout, commit, path):
    """The bytes of `path` as committed in `commit`: what a generator consumes, whatever the working tree holds."""
    try:
        r = subprocess.run(["git", "-C", checkout, "cat-file", "blob", "%s:%s" % (commit, path)],
                           capture_output=True)
    except FileNotFoundError:
        raise StdlibError("git is not on the path")
    if r.returncode != 0:
        raise StdlibError("no %s at %s in %s: %s" % (path, commit, checkout, r.stderr.decode(errors="replace").strip()))
    return r.stdout


# ---------------------------------------------------------------- lock file

def lock_bytes(lock):
    """Canonical lock-file bytes: sorted keys, 2-space indent, LF, trailing newline."""
    return (json.dumps(lock, indent=2, sort_keys=True, ensure_ascii=True) + "\n").encode("utf-8")


def tsv_bytes(header_lines, rows):
    """Resource bytes: '# ' header lines, then one tab-separated row per entry, LF newlines."""
    out = []
    for h in header_lines:
        out.append("# " + h + "\n")
    for row in rows:
        for cell in row:
            if "\t" in cell or "\n" in cell or "\r" in cell:
                raise StdlibError("cell contains a tab or newline: %r" % cell)
        out.append("\t".join(row) + "\n")
    return "".join(out).encode("utf-8")


# ---------------------------------------------------------------- SVG -> path data

_NUM = r"[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?"
_NUM_RE = re.compile(_NUM)
_ARGC = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}


def _fmt(d):
    """Decimal as the shortest plain string, with no leading zero before the point (SVG style)."""
    if d == 0:
        return "0"
    s = format(d.normalize(), "f")
    if s.startswith("0."):
        s = s[1:]
    elif s.startswith("-0."):
        s = "-" + s[2:]
    return s


def _tokenize_path(d):
    """Yield (command, [argument strings per chunk]) pairs; chunks are lists of argument strings."""
    pos, n = 0, len(d)
    ws = re.compile(r"[\s,]*")
    out = []
    while True:
        pos = ws.match(d, pos).end()
        if pos >= n:
            return out
        cmd = d[pos]
        if cmd.upper() not in _ARGC:
            raise StdlibError("unexpected %r in path data at offset %d" % (cmd, pos))
        pos += 1
        argc = _ARGC[cmd.upper()]
        chunks = []
        if argc == 0:
            out.append((cmd, chunks))
            continue
        while True:
            pos = ws.match(d, pos).end()
            if pos >= n or not (d[pos] in "+-." or d[pos].isdigit()):
                break
            chunk = []
            for i in range(argc):
                pos = ws.match(d, pos).end()
                if cmd.upper() == "A" and i in (3, 4):
                    if pos >= n or d[pos] not in "01":
                        raise StdlibError("bad arc flag at offset %d" % pos)
                    chunk.append(d[pos])
                    pos += 1
                    continue
                m = _NUM_RE.match(d, pos)
                if not m:
                    raise StdlibError("bad number in path data at offset %d" % pos)
                chunk.append(m.group(0))
                pos = m.end()
            chunks.append(chunk)
        if not chunks:
            raise StdlibError("command %s without arguments" % cmd)
        out.append((cmd, chunks))


def translate_path(d, tx, ty):
    """Return path data `d` with a translate(tx, ty) baked in (exact decimal arithmetic).

    Absolute commands shift; relative commands and arc radii/rotation/flags do not. An initial
    relative 'm' is an absolute position and shifts too.
    """
    tx, ty = Decimal(tx), Decimal(ty)
    parts, first = [], True
    for cmd, chunks in _tokenize_path(d):
        up = cmd.upper()
        absolute = cmd.isupper()
        shift_all_pairs = absolute and up in "MLCSQT"
        out_chunks = []
        for chunk in chunks:
            c = list(chunk)
            if first and cmd == "m":
                shift = {0: tx, 1: ty}
            elif shift_all_pairs:
                shift = {i: (tx if i % 2 == 0 else ty) for i in range(len(c))}
            elif absolute and up == "H":
                shift = {0: tx}
            elif absolute and up == "V":
                shift = {0: ty}
            elif absolute and up == "A":
                shift = {5: tx, 6: ty}
            else:
                shift = {}
            for i, delta in shift.items():
                c[i] = _fmt(Decimal(c[i]) + delta)
            out_chunks.append(" ".join(c))
            first = False
        first = False
        parts.append(cmd + " ".join(out_chunks))
    return "".join(parts)


def _parse_translate(value):
    m = re.fullmatch(r"\s*translate\(\s*(%s)(?:[\s,]+(%s))?\s*\)\s*" % (_NUM, _NUM), value)
    if not m:
        raise StdlibError("unsupported transform %r (only translate is handled)" % value)
    return Decimal(m.group(1)), Decimal(m.group(2) or "0")


def _local(tag):
    return tag.split("}", 1)[1] if tag.startswith("{") else tag


def _num(el, name, default="0"):
    v = el.get(name, default).strip()
    if not re.fullmatch(_NUM, v):
        raise StdlibError("%s: unsupported value %r for %s" % (_local(el.tag), v, name))
    return Decimal(v)


def shape_to_path(el):
    """Path data for one basic shape element (path, rect, circle, ellipse, line, polyline, polygon)."""
    tag = _local(el.tag)
    if tag == "path":
        d = el.get("d")
        if d is None:
            raise StdlibError("path without d")
        return " ".join(d.split())
    if tag == "rect":
        x, y, w, h = _num(el, "x"), _num(el, "y"), _num(el, "width"), _num(el, "height")
        rx = _num(el, "rx", el.get("ry", "0")) if (el.get("rx") or el.get("ry")) else Decimal(0)
        ry = _num(el, "ry", el.get("rx", "0")) if (el.get("rx") or el.get("ry")) else Decimal(0)
        rx, ry = min(rx, w / 2), min(ry, h / 2)
        f = _fmt
        if rx == 0 or ry == 0:
            return "M%s %sH%sV%sH%sz" % (f(x), f(y), f(x + w), f(y + h), f(x))
        return ("M%s %sH%sA%s %s 0 0 1 %s %sV%sA%s %s 0 0 1 %s %sH%sA%s %s 0 0 1 %s %sV%sA%s %s 0 0 1 %s %sz" % (
            f(x + rx), f(y), f(x + w - rx), f(rx), f(ry), f(x + w), f(y + ry), f(y + h - ry),
            f(rx), f(ry), f(x + w - rx), f(y + h), f(x + rx),
            f(rx), f(ry), f(x), f(y + h - ry), f(y + ry),
            f(rx), f(ry), f(x + rx), f(y)))
    if tag in ("circle", "ellipse"):
        cx, cy = _num(el, "cx"), _num(el, "cy")
        rx = _num(el, "r") if tag == "circle" else _num(el, "rx")
        ry = rx if tag == "circle" else _num(el, "ry")
        f = _fmt
        return "M%s %sA%s %s 0 1 0 %s %sA%s %s 0 1 0 %s %sz" % (
            f(cx + rx), f(cy), f(rx), f(ry), f(cx - rx), f(cy), f(rx), f(ry), f(cx + rx), f(cy))
    if tag == "line":
        f = _fmt
        return "M%s %sL%s %s" % (f(_num(el, "x1")), f(_num(el, "y1")), f(_num(el, "x2")), f(_num(el, "y2")))
    if tag in ("polyline", "polygon"):
        nums = _NUM_RE.findall(el.get("points", ""))
        if len(nums) < 2 or len(nums) % 2:
            raise StdlibError("%s: bad points" % tag)
        pts = ["%s %s" % (nums[i], nums[i + 1]) for i in range(0, len(nums), 2)]
        return "M" + "L".join(pts) + ("z" if tag == "polygon" else "")
    raise StdlibError("unsupported element <%s>" % tag)


_SHAPES = {"path", "rect", "circle", "ellipse", "line", "polyline", "polygon"}


def svg_to_icon(data, drop_negative_translate=False):
    """Parse one icon SVG into (viewBox, path data). Shapes are concatenated in document order.

    Only translate() transforms are accepted (on shapes or <g>), and are baked into the path data.
    With `drop_negative_translate` a negative component of any translate() is treated as 0 (the
    reference output does this for Open Iconic's `euro`, spec/openiconic.md 1.1 point 5).
    Any other construct raises StdlibError so a new upstream surprise is loud, not silent.
    """
    root = ET.fromstring(data)
    if _local(root.tag) != "svg":
        raise StdlibError("root element is <%s>, not <svg>" % _local(root.tag))
    vb = root.get("viewBox")
    if vb is None:
        vb = "0 0 %s %s" % (root.get("width"), root.get("height"))
    vb = " ".join(vb.replace(",", " ").split())
    if len(vb.split()) != 4:
        raise StdlibError("bad viewBox %r" % vb)
    paths = []

    def walk(el, tx, ty):
        for child in el:
            tag = _local(child.tag)
            cx, cy = tx, ty
            if child.get("transform"):
                dx, dy = _parse_translate(child.get("transform"))
                if drop_negative_translate:
                    dx, dy = max(dx, Decimal(0)), max(dy, Decimal(0))
                cx, cy = tx + dx, ty + dy
            if tag == "g":
                walk(child, cx, cy)
            elif tag in _SHAPES:
                d = shape_to_path(child)
                if cx != 0 or cy != 0:
                    d = translate_path(d, cx, cy)
                paths.append(d)
            elif tag in ("title", "desc"):
                continue
            else:
                raise StdlibError("unsupported element <%s>" % tag)

    walk(root, Decimal(0), Decimal(0))
    if not paths:
        raise StdlibError("no shapes found")
    return vb, " ".join(paths)


# ---------------------------------------------------------------- command line scaffolding

def make_parser(description, env_var, default_checkout):
    p = argparse.ArgumentParser(description=description)
    p.add_argument("--checkout", default=os.environ.get(env_var) or default_checkout,
                   help="upstream checkout (default: $%s, else %s)" % (env_var, default_checkout))
    p.add_argument("--check", action="store_true",
                   help="read-only: verify the checkout is at the pin and the committed resources and "
                        "lock file match what the generator produces; write nothing, never clone")
    return p


def run_main(fn):
    try:
        return fn()
    except StdlibError as e:
        print("error: %s" % e, file=sys.stderr)
        return 1
