#!/usr/bin/env python3
"""Build testdata/corpus/manifest.csv from the usage survey (docs/survey/uml-repos.csv).

Maintainer tool; most people only need fetch.py. It:
  1. resolves each repository branch or tag in the survey to its current commit
     (git ls-remote),
  2. downloads every surveyed file at that commit into testdata/corpus/src/,
  3. follows local !include / !theme ... from lines and adds the files they name,
  4. records sha256, size, duplicates and (with --licenses, via the gh CLI) each
     repository's licence.

Re-running moves every pin to the branch's latest commit, so the result should be reviewed
before it is committed. Files the survey lists that are no longer on the branch get
status "gone".
"""
import argparse
import csv
import json
import os
import posixpath
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import corpus_common as c

INCLUDE = re.compile(r'^\s*!include(?:_once|_many)?\s+(.+?)\s*$', re.I)
THEME_FROM = re.compile(r'^\s*!theme\s+(\S+)\s+from\s+(.+?)\s*$', re.I)


def resolve(repo_ref):
    """The commit a branch or tag currently points at ("" if the ref no longer exists)."""
    repo, ref = repo_ref
    cmd = ["git", "ls-remote", "https://github.com/%s.git" % repo,
           "refs/heads/" + ref, "refs/tags/" + ref, "refs/tags/" + ref + "^{}"]
    for attempt in range(3):
        out = subprocess.run(cmd, capture_output=True, text=True, timeout=120)
        if out.returncode == 0:
            break
    found = dict(reversed(line.split("\t")) for line in out.stdout.splitlines() if "\t" in line)
    # a branch wins over a tag of the same name; an annotated tag is peeled to its commit
    for name in ("refs/heads/" + ref, "refs/tags/" + ref + "^{}", "refs/tags/" + ref):
        if name in found:
            return repo_ref, found[name]
    return repo_ref, ""


def license_of(repo):
    out = subprocess.run(["gh", "api", "repos/" + repo, "--jq", ".license.spdx_id // \"none\""],
                         capture_output=True, text=True, timeout=60)
    v = out.stdout.strip()
    return repo, ("none" if v in ("", "NOASSERTION") and out.returncode == 0 else v or "unknown")


def include_targets(path, text):
    """Repository paths of the local files this source includes."""
    base = posixpath.dirname(path)
    found = []
    for line in text.splitlines():
        m = THEME_FROM.match(line)
        if m:
            target = posixpath.join(m.group(2).strip('"'), "puml-theme-%s.puml" % m.group(1))
        else:
            m = INCLUDE.match(line)
            if not m:
                continue
            target = m.group(1).strip('"')
        if target.startswith("<") or "://" in target or any(ch in target for ch in "$%!"):
            continue
        target = posixpath.normpath(posixpath.join(base, target))
        if not target.startswith("../") and not target.startswith("/"):
            found.append(target)
    return found


def fetch_row(row):
    data = c.download(row["repo"], row["commit"], row["path"]) if row["commit"] else None
    if data is None:
        row["status"] = "gone"
        return row, None
    dest = c.local_path(row["repo"], row["path"])
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with open(dest, "wb") as f:
        f.write(data)
    row.update(status="ok", sha256=c.sha256(data), bytes=str(len(data)),
               lines=str(data.count(b"\n") + (0 if data.endswith(b"\n") or not data else 1)))
    return row, data.decode("utf-8", errors="replace")


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--licenses", action="store_true", help="look up repository licences with gh")
    ap.add_argument("--jobs", type=int, default=8)
    args = ap.parse_args()

    with open(c.SURVEY, newline="", encoding="utf-8") as f:
        survey = list(csv.DictReader(f))

    pool = ThreadPoolExecutor(max_workers=args.jobs)
    commits = dict(pool.map(resolve, sorted({(r["repo"], r["branch"]) for r in survey})))

    rows = {}
    for r in survey:
        key = (r["repo"], r["path"])
        rows[key] = dict.fromkeys(c.COLUMNS, "")
        rows[key].update(
            id=c.file_id(*key), repo=r["repo"], ref=r["branch"],
            commit=commits[(r["repo"], r["branch"])], path=r["path"], role="diagram",
            rendered_by_publisher=str(c.is_rendered(r["path"])).lower(),
            diagram_type=r["diagram_type"], features=r["features"])

    todo = list(rows.values())
    while todo:
        new = []
        for row, text in pool.map(fetch_row, todo):
            if text is None:
                continue
            for target in include_targets(row["path"], text):
                key = (row["repo"], target)
                if key not in rows:
                    rows[key] = dict.fromkeys(c.COLUMNS, "")
                    rows[key].update(id=c.file_id(*key), repo=row["repo"], ref=row["ref"],
                                     commit=row["commit"], path=target, role="include",
                                     rendered_by_publisher="false")
                    new.append(rows[key])
        todo = new

    # an include target that does not exist is simply not part of the corpus
    rows = {k: v for k, v in rows.items() if not (v["role"] == "include" and v["status"] == "gone")}

    ordered = sorted(rows.values(), key=lambda r: (r["repo"].lower(), r["path"]))
    first = {}
    for r in ordered:
        if r["status"] == "ok" and r["role"] == "diagram":
            r["duplicate_of"] = first.setdefault(r["sha256"], r["id"])
            if r["duplicate_of"] == r["id"]:
                r["duplicate_of"] = ""

    licenses = {}
    if args.licenses:
        licenses = dict(pool.map(license_of, sorted({r["repo"] for r in ordered})))
    for r in ordered:
        r["license"] = licenses.get(r["repo"], "unknown")

    os.makedirs(c.CORPUS, exist_ok=True)
    with open(c.MANIFEST, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=c.COLUMNS, lineterminator="\n")
        w.writeheader()
        w.writerows(ordered)

    summary = {}
    for r in ordered:
        k = "%s/%s" % (r["role"], r["status"])
        summary[k] = summary.get(k, 0) + 1
    print(json.dumps(summary, sort_keys=True))


if __name__ == "__main__":
    sys.exit(main())
