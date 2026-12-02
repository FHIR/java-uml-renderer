#!/usr/bin/env python3
"""Download the corpus files listed in testdata/corpus/manifest.csv.

Each file is fetched from GitHub at the commit the manifest pins, checked against the
manifest's sha256, and written to testdata/corpus/src/<owner>/<repo>/<path>. That folder is
git-ignored: the files belong to their source repositories (see the manifest's license
column) and are not redistributed here.

Usage:
  python3 tools/corpus/fetch.py                 fetch everything not already present
  python3 tools/corpus/fetch.py --repo HL7/cdmh fetch one repository
  python3 tools/corpus/fetch.py --check         verify what is on disk, download nothing
"""
import argparse
import csv
import os
import sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import corpus_common as c


def handle(row, check_only):
    dest = c.local_path(row["repo"], row["path"])
    if os.path.isfile(dest):
        with open(dest, "rb") as f:
            if c.sha256(f.read()) == row["sha256"]:
                return "present"
        if check_only:
            return "changed"
    elif check_only:
        return "missing"
    data = c.download(row["repo"], row["commit"], row["path"])
    if data is None:
        return "not-found"
    if c.sha256(data) != row["sha256"]:
        return "hash-mismatch"
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with open(dest, "wb") as f:
        f.write(data)
    return "fetched"


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--repo", help="only this owner/repo")
    ap.add_argument("--check", action="store_true", help="verify only; download nothing")
    ap.add_argument("--jobs", type=int, default=8)
    args = ap.parse_args()

    with open(c.MANIFEST, newline="", encoding="utf-8") as f:
        rows = [r for r in csv.DictReader(f) if r["status"] == "ok"]
    if args.repo:
        rows = [r for r in rows if r["repo"] == args.repo]

    counts = {}
    problems = []
    with ThreadPoolExecutor(max_workers=args.jobs) as pool:
        for row, result in zip(rows, pool.map(lambda r: handle(r, args.check), rows)):
            counts[result] = counts.get(result, 0) + 1
            if result not in ("present", "fetched"):
                problems.append("%s  %s/%s" % (result, row["repo"], row["path"]))
    print(", ".join("%s: %d" % kv for kv in sorted(counts.items())) or "nothing to do")
    for p in problems:
        print(p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
