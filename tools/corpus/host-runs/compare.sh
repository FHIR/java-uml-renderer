#!/usr/bin/env bash
# Compare the Linux and Windows corpus runs with the macOS reference run (decisions 1397, 1415, 1435).
#
#   bash tools/corpus/host-runs/compare.sh [OUT_DIR]
#
# OUT_DIR defaults to scratch/1206-99; a relative OUT_DIR is taken from the repository root. It holds results-macos/
# (from run-host.sh on the macOS host) and results-linux.tgz or results-linux/ and results-windows.tgz or
# results-windows/ (an archive is unpacked when its folder is absent; a folder older than its archive is refused).
# Every host's versions.txt must name the same commit. Each mode is compared with the same mode; the reports go to
# OUT_DIR/<host>-<mode>.txt and .json. Both built-in comparisons must end in a PASS with "WP-7.4 cross-host gate met"
# (judged on byte identity and T0; a T1 difference in a case with images whose SVGs are byte-identical on both hosts
# is reported as tolerated, not failed).
# Exit status 0 when both hosts are present and every comparison passed, 1 otherwise, 2 for unusable input.
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)
cd "$ROOT"
OUT=${1:-scratch/1206-99}
M=$OUT/results-macos
if [ ! -d "$M/jdk/conformance" ] || [ ! -d "$M/builtin/conformance/built-in-font-metrics" ]; then
  echo "compare.sh: $M is missing or incomplete; run tools/corpus/host-runs/run-host.sh on the macOS host first." >&2
  exit 2
fi

commit_of() {  # the commit a results folder's versions.txt records (UTF-16 from Windows PowerShell 5.1, or UTF-8)
  python3 - "$1/versions.txt" <<'PY' 2>/dev/null || true
import re, sys
b = open(sys.argv[1], "rb").read()
t = b.decode("utf-16") if b[:2] in (b"\xff\xfe", b"\xfe\xff") else b.decode("utf-8", "replace")
m = re.search(r"^commit ([0-9a-f]+)", t.lstrip("\ufeff"), re.M)
print(m.group(1) if m else "")
PY
}
ref_commit=$(commit_of "$M")
[ -n "$ref_commit" ] || { echo "compare.sh: $M/versions.txt records no commit" >&2; exit 2; }
echo "== reference: macOS at $ref_commit"

overall=0
for h in linux windows; do
  d=$OUT/results-$h a=$OUT/results-$h.tgz
  if [ -d "$d" ] && [ -f "$a" ] && [ "$a" -nt "$d/versions.txt" ]; then
    echo "compare.sh: $a is newer than $d; remove the folder to unpack the archive again." >&2
    exit 2
  fi
  if [ ! -d "$d" ] && [ -f "$a" ]; then
    tar xzf "$a" -C "$OUT"
  fi
  if [ ! -d "$d" ]; then
    echo "== $h: no results in $OUT (gate incomplete)"
    overall=1
    continue
  fi
  c=$(commit_of "$d")
  if [ "$c" != "$ref_commit" ]; then
    echo "== $h: made at commit '${c:-unknown}', not $ref_commit; not compared"
    overall=1
    continue
  fi
  for mode in jdk builtin; do
    if [ "$mode" = jdk ]; then
      x=$M/jdk/conformance y=$d/jdk/conformance
    else
      x=$M/builtin/conformance/built-in-font-metrics y=$d/builtin/conformance/built-in-font-metrics
    fi
    status=0
    python3 tools/corpus/compare_hosts.py "$x" "$y" --json "$OUT/$h-$mode.json" > "$OUT/$h-$mode.txt" 2>&1 || status=$?
    [ "$status" -eq 0 ] || overall=1
    echo "== $h $mode (exit $status): $(tail -1 "$OUT/$h-$mode.txt")"
    if [ "$mode" = builtin ] && ! grep -q 'WP-7.4 cross-host gate met' "$OUT/$h-$mode.txt"; then
      echo "   WP-7.4 cross-host gate NOT met"
      overall=1
    fi
  done
done
exit "$overall"
