#!/usr/bin/env bash
# Compare the Linux and Windows corpus runs with the macOS reference run (decisions 1397, 1415, 1435).
#
#   bash tools/corpus/host-runs/compare.sh [OUT_DIR]          # OUT_DIR defaults to scratch/1206-99
#
# OUT_DIR holds results-macos/ (from run-host.sh on the macOS host) and results-linux.tgz or results-linux/ and
# results-windows.tgz or results-windows/ (an archive is unpacked when its folder is absent). Each mode is compared
# with the same mode; the reports go to OUT_DIR/<host>-<mode>.txt and .json. Both built-in comparisons must end in
# a PASS with "WP-7.4 cross-host gate met". Exit status 0 when every comparison passed, else 1.
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)
cd "$ROOT"
OUT=${1:-scratch/1206-99}
M=$OUT/results-macos
if [ ! -d "$M/jdk/conformance" ] || [ ! -d "$M/builtin/conformance/built-in-font-metrics" ]; then
  echo "compare.sh: $M is missing or incomplete; run tools/corpus/host-runs/run-host.sh on the macOS host first." >&2
  exit 2
fi

overall=0
found=0
for h in linux windows; do
  if [ ! -d "$OUT/results-$h" ] && [ -f "$OUT/results-$h.tgz" ]; then
    tar xzf "$OUT/results-$h.tgz" -C "$OUT"
  fi
  [ -d "$OUT/results-$h" ] || { echo "== $h: no results in $OUT, skipped"; continue; }
  found=1
  for mode in jdk builtin; do
    if [ "$mode" = jdk ]; then
      a=$M/jdk/conformance b=$OUT/results-$h/jdk/conformance
    else
      a=$M/builtin/conformance/built-in-font-metrics b=$OUT/results-$h/builtin/conformance/built-in-font-metrics
    fi
    status=0
    python3 tools/corpus/compare_hosts.py "$a" "$b" --json "$OUT/$h-$mode.json" > "$OUT/$h-$mode.txt" 2>&1 || status=$?
    [ "$status" -eq 0 ] || overall=1
    echo "== $h $mode (exit $status): $(tail -1 "$OUT/$h-$mode.txt")"
    if [ "$mode" = builtin ] && ! grep -q 'WP-7.4 cross-host gate met' "$OUT/$h-$mode.txt"; then
      echo "   WP-7.4 cross-host gate NOT met"
      overall=1
    fi
  done
done
[ "$found" = 1 ] || { echo "compare.sh: no Linux or Windows results in $OUT" >&2; exit 2; }
exit "$overall"
