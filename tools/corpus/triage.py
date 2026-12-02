#!/usr/bin/env python3
"""Corpus triage report (WP-0.5). Python 3, standard library only.

Reads testdata/corpus/manifest.csv, the fetched sources in testdata/corpus/src/ and the oracle
output in testdata/corpus/official/ (read-only), and prints the evidence behind
docs/features.md and docs/decisions/0002-corpus-triage.md.

    python3 -I tools/corpus/triage.py [section ...]
    python3 -I tools/corpus/triage.py --skinparams docs/survey/skinparams.csv

Sections: types, unknown, failures, reconcile, features, skinparams, samples.
Default: all but samples. `samples` is `features` plus the matching source lines, so the
patterns can be checked by eye. The oracle is never run; only its stored output is read.

Counting rules. A "file" is a distinct content hash among role=diagram rows whose status is ok
(1,728 of them). A "repo" is a distinct repository among every row with that content, so a
diagram copied into five repositories is one file used by five repositories. A file's type is
the `data-diagram-type` PlantUML wrote into its SVG when the oracle rendered it, falling back
to the survey's classification (marked `?`) for files the oracle did not render. Comments
(`'` lines and `/' ... '/` blocks) are removed before pattern matching.
"""
import csv
import glob
import json
import os
import re
import sys
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from corpus_common import CORPUS, MANIFEST, local_path  # noqa: E402

OFFICIAL = os.path.join(CORPUS, "official")
SURVEY_TO_FAMILY = {"seq": "SEQUENCE", "class": "CLASS", "object": "CLASS", "component": "DESCRIPTION",
                    "usecase": "DESCRIPTION", "state": "STATE", "mindmap": "MINDMAP",
                    "newact": "ACTIVITY", "oldact": "ACTIVITY", "json/yaml": "JSON", "wbs": "WBS",
                    "salt": "SALT"}


def read(repo, path):
    try:
        with open(local_path(repo, path), "rb") as f:
            return f.read().decode("utf-8", "replace")
    except OSError:
        return None


def strip_comments(text):
    text = re.sub(r"/'.*?'/", "", text, flags=re.S)
    return "\n".join(l for l in text.split("\n") if not l.lstrip().startswith("'"))


def oracle_dir(row):
    return os.path.join(OFFICIAL, row["repo"], *row["path"].split("/"))


def oracle_json(row):
    try:
        with open(os.path.join(oracle_dir(row), "oracle.json")) as f:
            return json.load(f)
    except OSError:
        return None


def svg_types(row):
    out = set()
    for s in glob.glob(os.path.join(oracle_dir(row), "*.svg")):
        with open(s, errors="replace") as f:
            out |= set(re.findall(r'data-diagram-type="([^"]+)"', f.read(4000)))
    return out


class Corpus:
    def __init__(self):
        with open(MANIFEST, newline="") as f:
            self.rows = list(csv.DictReader(f))
        self.diagrams = [r for r in self.rows if r["role"] == "diagram" and r["status"] == "ok"]
        self.oracle = {}
        for r in self.diagrams:
            o = oracle_json(r)
            if o:
                self.oracle[r["id"]] = o
        groups = defaultdict(list)
        for r in self.diagrams:
            groups[r["sha256"]].append(r)
        self.unique = [r for r in self.diagrams if not r["duplicate_of"]]
        self.repos_of = {r["id"]: {x["repo"] for x in groups[r["sha256"]]} for r in self.unique}
        self.type = {}
        self.text = {}
        for r in self.unique:
            o = self.oracle.get(r["id"])
            t = svg_types(r) if o and o["status"] == "ok" else set()
            self.type[r["id"]] = ("/".join(sorted(t)) if t else
                                  "?" + SURVEY_TO_FAMILY.get(r["diagram_type"], r["diagram_type"] or "none"))
            self.text[r["id"]] = read(r["repo"], r["path"])

    def family(self, r):
        return self.type[r["id"]].lstrip("?")

    def of_type(self, *types):
        return [r for r in self.unique if self.family(r) in types]

    def nrepos(self, rows):
        s = set()
        for r in rows:
            s |= self.repos_of[r["id"]]
        return len(s)

    def lines(self, r):
        return strip_comments(self.text[r["id"]] or "").split("\n")


def fr(c, rows):
    return "%d files / %d repos" % (len(rows), c.nrepos(rows))


# ---------------------------------------------------------------- sections

def sec_types(c):
    print("## Oracle type of each unique file vs the survey's type\n")
    ct = Counter((r["diagram_type"] or "-", c.type[r["id"]]) for r in c.unique)
    for (s, o), n in sorted(ct.items()):
        print("  survey %-10s oracle %-22s %d" % (s, o, n))
    print("\n  oracle type totals (unique files):")
    for k, v in Counter(c.type[r["id"]] for r in c.unique).most_common():
        print("    %-24s %d" % (k, v))


def sec_unknown(c):
    print("## The survey's 'unknown' files\n")
    allu = [r for r in c.diagrams if r["diagram_type"] == "unknown"]
    uu = [r for r in c.unique if r["diagram_type"] == "unknown"]
    print("  rows %d, unique contents %d" % (len(allu), len(uu)))
    for r in uu:
        t = c.text[r["id"]] or ""
        n = len([l for l in t.splitlines() if l.strip()])
        print("  %s %-34s %-52s %-14s nonblank=%d" % (r["id"], r["repo"][:34], r["path"][-52:],
                                                       c.type[r["id"]], n))


def start_blocks(t):
    return len(re.findall(r"^\s*@start\w+", t, re.M)), len(re.findall(r"^\s*@end\w+", t, re.M))


def sec_failures(c):
    print("## Oracle statuses\n")
    print("   all rows:", dict(Counter(o["status"] for o in c.oracle.values())))
    uo = [c.oracle[r["id"]] for r in c.unique if r["id"] in c.oracle]
    print("   unique contents rendered:", len(uo), dict(Counter(o["status"] for o in uo)))
    print("   images from ok files (unique):", sum(len(o["images"]) for o in uo if o["status"] == "ok"))
    print("   unique files with non-publisher extensions (never rendered):",
          sum(1 for r in c.unique if r["id"] not in c.oracle))
    print("\n## Errors (unique files)\n")
    cl = Counter()
    for r in c.unique:
        o = c.oracle.get(r["id"])
        if not o or o["status"] != "error":
            continue
        e = o["errors"][0] if o["errors"] else {"line": 0, "message": ""}
        lines = (c.text[r["id"]] or "").splitlines()
        src = lines[e["line"] - 1].strip()[:70] if 0 < e["line"] <= len(lines) else ""
        print("  %s %-22s %-42s line %-3s %s | %s | repos=%d" % (
            r["id"], r["repo"][:22], r["path"][-42:], e["line"], e["message"][:56], src,
            len(c.repos_of[r["id"]])))
        cl[re.sub(r"theme \S+", "theme X", e["message"])] += 1
    print("\n  error message classes:")
    for k, v in cl.most_common():
        print("   %3d %s" % (v, k))
    print("\n## no-diagram files (unique)\n")
    for r in c.unique:
        o = c.oracle.get(r["id"])
        if not o or o["status"] != "no-diagram":
            continue
        t = c.text[r["id"]] or ""
        s, e = start_blocks(t)
        first = next((l.strip() for l in t.splitlines() if l.strip()), "")[:50]
        print("  %s %-24s %-46s bytes=%-5d start=%d end=%d first=%r" % (
            r["id"], r["repo"][:24], r["path"][-46:], len(t.encode()), s, e, first))


def sec_reconcile(c):
    print("## Reconciliation inputs\n")
    allrows = [r for r in c.rows if r["role"] == "diagram"]
    print("  survey diagram rows", len(allrows), "; gone", sum(1 for r in allrows if r["status"] == "gone"))
    print("  unique contents available:", len(c.unique))
    pub = [r for r in c.unique if r["rendered_by_publisher"] == "true"]
    non = [r for r in c.unique if r["rendered_by_publisher"] != "true"]
    print("  unique, .plantuml/.puml:", len(pub))
    print("  unique, other extensions:", len(non), dict(Counter(os.path.splitext(r["path"])[1] for r in non)))
    kinds = Counter()
    for r in non:
        s, e = start_blocks(c.text[r["id"]] or "")
        kinds["complete @start..@end" if s and e else "fragment (no @startuml/@enduml)"] += 1
    print("   other-extension files:", dict(kinds))
    print("  status among unique .plantuml/.puml:",
          dict(Counter(c.oracle[r["id"]]["status"] for r in pub if r["id"] in c.oracle)))
    imgs = Counter()
    for r in pub:
        o = c.oracle.get(r["id"])
        if o:
            imgs[o["status"]] += len(o["images"])
    print("  images by status, unique files:", dict(imgs))
    tot = 0
    for r in c.diagrams:
        o = c.oracle.get(r["id"])
        if o and o["status"] == "duplicate":
            o = c.oracle.get(o["duplicate_of"]["id"], o)
        if o:
            tot += len(o["images"])
    print("  images summed over all publisher rows, duplicates counted again:", tot)
    blocks_all = sum(start_blocks(c.text[r["id"]] or "")[0] for r in c.unique)
    blocks_pub = sum(start_blocks(c.text[r["id"]] or "")[0] for r in pub)
    print("  @start blocks in unique sources: all %d, .plantuml/.puml %d" % (blocks_all, blocks_pub))
    print("  multi-image files:", [(len(c.oracle[r["id"]]["images"]), r["path"][-40:]) for r in pub
                                   if r["id"] in c.oracle and len(c.oracle[r["id"]]["images"]) > 1])
    mism = []
    for r in pub:
        o = c.oracle.get(r["id"])
        if o and o["status"] == "ok":
            s, _ = start_blocks(c.text[r["id"]] or "")
            if s != len(o["images"]):
                mism.append((r["path"][-40:], s, len(o["images"])))
    print("  ok files whose @start count != image count:", mism)
    for r in pub:
        o = c.oracle.get(r["id"])
        if o and o["status"] != "ok" and o["images"]:
            print("  failed file that still produced images:", r["path"], len(o["images"]))
    inc = [r for r in pub if re.search(r"^\s*!include", c.text[r["id"]] or "", re.M)]
    print("  unique .plantuml/.puml with !include*:", len(inc), dict(Counter(
        c.oracle.get(r["id"], {}).get("status") for r in inc)))
    std = [r for r in pub if re.search(r"^\s*!(include|import)\w*\s+<", c.text[r["id"]] or "", re.M)]
    print("  stdlib includes <...>:", fr(c, std), dict(Counter(c.oracle.get(r["id"], {}).get("status") for r in std)))
    th = [r for r in pub if re.search(r"^\s*!theme\b", c.text[r["id"]] or "", re.M)]
    print("  !theme:", fr(c, th), dict(Counter(c.oracle.get(r["id"], {}).get("status") for r in th)))
    url = [r for r in pub if re.search(r"^\s*!include\w*\s+https?:|<img\s+https?:|\bhttps?://\S+\.(?:puml|iuml|plantuml)", c.text[r["id"]] or "", re.M)]
    print("  URL includes:", fr(c, url), dict(Counter(c.oracle.get(r["id"], {}).get("status") for r in url)))


# ---------------------------------------------------------------- features

ARROW = r"(?:<<|<|\\\\|//|\\|/)?-+(?:\[[^\]]*\])?-*(?:>>|>|\\\\|//|\\|/)?"
NOT_MSG = ("skinparam", "!", "title", "note", "participant", "actor", "legend", "header", "footer")


def scan(c, rows, pred):
    hit, samples = [], []
    for r in rows:
        for l in c.lines(r):
            if pred(l):
                hit.append(r)
                samples.append((r, l.strip()))
                break
    return hit, samples


def class_body_separators(c, rows):
    sep = re.compile(r"^\s*(--+|==+|\.\.+|__+)(\s*[^-=._\s].*?\s*(--+|==+|\.\.+|__+))?\s*$")
    opener = re.compile(r"^\s*(abstract\s+class|abstract|class|interface|enum|entity|struct|annotation|"
                        r"protocol|exception|metaclass|stereotype|object|map|json|artifact|component|node|"
                        r"rectangle)\b.*\{\s*$", re.I)
    hit, samples = [], []
    for r in rows:
        depth = 0
        for l in c.lines(r):
            if depth == 0:
                if opener.match(l):
                    depth = 1
                continue
            if re.match(r"^\s*\}\s*$", l):
                depth = 0
            elif sep.match(l):
                hit.append(r)
                samples.append((r, l.strip()))
                break
    return hit, samples


def sec_features(c, show=False):
    seq, cls, desc = c.of_type("SEQUENCE"), c.of_type("CLASS"), c.of_type("DESCRIPTION")
    st, act, mm = c.of_type("STATE"), c.of_type("ACTIVITY"), c.of_type("MINDMAP")
    print("## Type populations (unique files)\n")
    for n, rows in (("SEQUENCE", seq), ("CLASS", cls), ("DESCRIPTION", desc), ("STATE", st),
                    ("ACTIVITY", act), ("MINDMAP", mm)):
        print("  %-12s %s" % (n, fr(c, rows)))

    def report(name, pop, hit, samples):
        print("  %-52s %s  (of %d in scope)" % (name, fr(c, hit), len(pop)))
        if show:
            for r, l in samples[:60]:
                print("      %s %s: %s" % (r["id"], r["repo"].split("/")[1][:20], l[:110]))

    print("\n## SEQ-13 activation shortcuts (sequence files)\n")
    for kind, tok in (("any", r"(?:\+\+|--|\*\*|!!)"), ("++", r"\+\+"), ("--", r"--"), ("**", r"\*\*"),
                      ("!!", r"!!")):
        after = re.compile(r"\S\s*" + ARROW + r"\s*\S.*?\s" + tok + r"\s*(?:#\w+|\[#?\w+\])?\s*(?::.*)?$")
        glued = re.compile(r"\S\s*(?:->|-->|->>|<-|<--|<<-)" + tok + r"\s*\S")
        ok = lambda l: not l.lstrip().startswith(NOT_MSG)
        hit, s = scan(c, seq, lambda l: ok(l) and bool(after.search(l) or glued.search(l)))
        report("shortcut %s" % kind, seq, hit, s)

    print("\n## CLS-04 body separators (inside { } of class-like declarations)\n")
    hit, s = class_body_separators(c, cls + desc)
    report("separators -- == .. __ inside bodies", cls + desc, hit, s)
    print("     in CLASS-type files: %s" % fr(c, [r for r in hit if c.family(r) == "CLASS"]))
    kinds = defaultdict(set)
    for r in hit:
        for l in c.lines(r):
            m = re.match(r"^\s*(--+|==+|\.\.+|__+)", l)
            if m and class_body_separators(c, [r])[0]:
                kinds[m.group(1)[0] + ("" if len(m.group(1)) == 2 else "+")].add(r["id"])
    print("     by first token (`.+` = three or more dots): " + ", ".join(
        "%s %d" % (k, len(v)) for k, v in sorted(kinds.items())))
    titled = [r for r in hit if any(re.match(r"^\s*(--+|==+|\.\.+|__+)\s*[^-=._\s].*?(--+|==+|\.\.+|__+)\s*$", l)
                                    for l in c.lines(r))]
    print("     with a title (-- text --): %s" % fr(c, titled))

    print("\n## CLS-10 crow's-foot ends (class and description files)\n")
    end = r"(?:\}o|\}\||\|\||\|o|o\||o\{|\|\{)"
    crow = re.compile(r"(?:^|[\s\w\"])" + end + r"\s*(?:--|\.\.|-|\.)|(?:--|\.\.|-|\.)" + end + r"(?:\s|$|\")")
    pop = cls + desc
    hit, s = scan(c, pop, lambda l: bool(crow.search(l)) and not l.lstrip().startswith(("title", "note", "skinparam", "!")))
    report("crow's-foot link ends", pop, hit, s)
    ent = [r for r in pop if any(re.match(r"^\s*entity\s", l) for l in c.lines(r))]
    report("`entity` declarations", pop, ent, [])
    print("     crow's-foot and entity together: %s" % fr(c, [r for r in hit if r in ent]))

    print("\n## STA-06 state concurrent regions\n")
    hit, s = scan(c, st, lambda l: bool(re.match(r"^\s*(--+|\|\|)\s*$", l)))
    report("`--` / `||` alone on a line (state files)", st, hit, s)
    hit, s = scan(c, c.unique, lambda l: bool(re.match(r"^\s*\|\|\s*$", l)))
    report("`||` alone on a line (any file)", c.unique, hit, s)

    print("\n## ACT-13 SDL shapes\n")
    newact = [r for r in act if any(re.match(r"^\s*start\b", l) for l in c.lines(r))]
    hit, s = scan(c, newact, lambda l: bool(re.match(r"^\s*(?:#\w+)?\s*:.*[|<>/\]}]\s*$", l)))
    report("action line ending in | < > / ] }", newact, hit, s)

    print("\n## ACO-04 old activity syntax\n")
    old = [r for r in act if r not in newact]
    print("  ACTIVITY files without `start` (old syntax):", fr(c, old))
    hit, s = scan(c, old, lambda l: bool(re.search(r"===\s*\S+\s*===", l)))
    report("=== B1 === sync bars", old, hit, s)
    hit, s = scan(c, old, lambda l: bool(re.match(r"^\s*partition\b", l)))
    report("partition", old, hit, s)

    print("\n## MM-02..06, 09 mindmap syntax\n")
    flags = (("`*` hierarchy", r"^\*+[\s_\[]"), ("`+` hierarchy", r"^\++[\s_\[]"),
             ("`-` hierarchy", r"^-+[\s_\[]"), ("indented `*` (markdown style)", r"^[ \t]+\*[\s_\[]"),
             ("indented `+`/`-`", r"^[ \t]+[+-][\s_\[]"), ("boxless `_` after marker", r"^\s*[*+-]+_"),
             ("colour `[#..]` after marker", r"^\s*[*+-]+(_)?\[#"), ("multi-line node `*:`", r"^\s*[*+-]+:"),
             ("`left side`", r"^\s*left side\s*$"), ("`right side`", r"^\s*right side\s*$"),
             ("`left to right direction`", r"^\s*left to right direction"),
             ("`top to bottom direction`", r"^\s*top to bottom direction"),
             ("`right to left direction`", r"^\s*right to left direction"),
             ("`<style>`", r"^\s*<style>"), ("`<<class>>` on a node", r"^\s*[*+-].*<<\w+>>"))
    got = {}
    for name, rx in flags:
        hit, s = scan(c, mm, lambda l, rx=rx: bool(re.match(rx, l)))
        got[name] = {r["id"] for r in hit}
        report(name, mm, hit, s)
    star, plus, minus = got["`*` hierarchy"], got["`+` hierarchy"], got["`-` hierarchy"]
    print("     only `*`: %d; `*` with `+`/`-`: %d; only `+`/`-`: %d" % (
        len(star - plus - minus), len(star & (plus | minus)), len((plus | minus) - star)))

    print("\n## TXT-11 Creole tree `|_`\n")
    for name, rx in (("`|_` anywhere", r"\|_"), ("`|_` then space", r"(^|[:\"\s\\n])\|_\s"),
                     ("`|_` then word char", r"\|_\w")):
        hit, s = scan(c, c.unique, lambda l, rx=rx: bool(re.search(rx, l)))
        report(name, c.unique, hit, s)


# ---------------------------------------------------------------- skinparams

SKIN = re.compile(r"^\s*skinparam\s+([A-Za-z_][\w.]*)(?:\s+(\S.*?))?\s*$", re.I)


def skinparams(c):
    """lowercase name -> ids and types. Handles `skinparam x v` and `skinparam x { y v }`
    (the block form is recorded as x+y, e.g. class { BackgroundColor } -> classbackgroundcolor)."""
    out = defaultdict(lambda: {"ids": set(), "types": Counter()})

    def add(name, r):
        out[name.lower()]["ids"].add(r["id"])
        out[name.lower()]["types"][c.family(r)] += 1

    for r in c.unique:
        block = None
        for l in c.lines(r):
            if block is not None:
                if re.match(r"^\s*\}\s*$", l):
                    block = None
                else:
                    m = re.match(r"^\s*([A-Za-z_]\w*)\b", l)
                    if m:
                        add(block + m.group(1), r)
                continue
            m = SKIN.match(l)
            if not m:
                continue
            rest = (m.group(2) or "").strip()
            if rest == "{" or rest.endswith("{") and " " not in rest.rstrip("{").strip():
                block = m.group(1)
            else:
                add(m.group(1), r)
    return out


def sec_skinparams(c):
    sp = skinparams(c)
    rows = {r["id"]: r for r in c.unique}
    print("## Skinparams\n")
    print("  distinct names: %d; files using any: %d" % (len(sp), len({i for v in sp.values() for i in v["ids"]})))
    ranked = sorted(sp.items(), key=lambda kv: (-len(kv[1]["ids"]), kv[0]))
    for k, v in ranked[:45]:
        rs = [rows[i] for i in v["ids"]]
        print("   %-30s %4d / %-3d %s" % (k, len(rs), c.nrepos(rs), dict(v["types"])))
    print("\n  -- prefix families --")
    fam = defaultdict(set)
    for k, v in sp.items():
        for p in ("class", "note", "sequence", "rectangle", "usecase", "participant", "actor", "component",
                  "state", "package", "object", "arrow", "activity", "database", "node", "mindmap",
                  "default", "swimlane", "partition", "legend", "cloud", "folder", "frame", "interface"):
            if k.startswith(p):
                fam[p] |= v["ids"]
    for k, ids in sorted(fam.items(), key=lambda kv: -len(kv[1])):
        rs = [rows[i] for i in ids]
        print("   %-14s %4d / %d" % (k + "*", len(rs), c.nrepos(rs)))
    print("\n## linetype\n")
    for val in ("ortho", "polyline", "other"):
        ids = set()
        for r in c.unique:
            for l in c.lines(r):
                m = re.match(r"^\s*skinparam\s+linetype\s+(\w+)", l, re.I)
                if m:
                    v = m.group(1).lower()
                    if v == val or (val == "other" and v not in ("ortho", "polyline")):
                        ids.add(r["id"])
        rs = [rows[i] for i in ids]
        print("  linetype %-9s %s   by oracle type %s" % (val, fr(c, rs), dict(Counter(c.family(r) for r in rs))))
        if val == "ortho":
            print("     by survey type", dict(Counter(r["diagram_type"] for r in rs)))
    print("\n## Skinparams in mindmap files\n")
    mm = {r["id"] for r in c.of_type("MINDMAP")}
    used = set()
    out = []
    for k, v in sp.items():
        ids = v["ids"] & mm
        if ids:
            used |= ids
            out.append((k, ids))
    print("  mindmap files with any skinparam: %d of %d" % (len(used), len(mm)))
    for k, ids in sorted(out, key=lambda x: (-len(x[1]), x[0])):
        rs = [rows[i] for i in ids]
        print("   %-30s %3d / %d" % (k, len(rs), c.nrepos(rs)))


def write_skinparams(c, path):
    sp = skinparams(c)
    rows = {r["id"]: r for r in c.unique}
    with open(path, "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["skinparam", "files", "repos", "by_oracle_type"])
        for k, v in sorted(sp.items(), key=lambda kv: (-len(kv[1]["ids"]), kv[0])):
            rs = [rows[i] for i in v["ids"]]
            w.writerow([k, len(rs), c.nrepos(rs), "; ".join("%s:%d" % kv for kv in sorted(v["types"].items()))])
    print("wrote %s (%d skinparams)" % (path, len(sp)))


def main(argv):
    c = Corpus()
    if argv[:1] == ["--skinparams"]:
        write_skinparams(c, argv[1])
        return
    sections = {"types": sec_types, "unknown": sec_unknown, "failures": sec_failures,
                "reconcile": sec_reconcile, "features": sec_features, "skinparams": sec_skinparams,
                "samples": lambda c: sec_features(c, show=True)}
    for s in argv or ["types", "unknown", "failures", "reconcile", "features", "skinparams"]:
        if s not in sections:
            sys.exit("unknown section " + s)
        sections[s](c)
        print()


if __name__ == "__main__":
    main(sys.argv[1:])
