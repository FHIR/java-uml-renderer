#!/usr/bin/env bash
# Corpus runs of one macOS or Linux host for WP-7.3 and WP-7.4 (decisions 1397, 1415, 1419, 1426, 1435).
#
# Run from a clone checked out at the commit agreed for all hosts (the script finds the repository root itself):
#
#   bash tools/corpus/host-runs/run-host.sh [OUT_DIR]          # OUT_DIR defaults to scratch/1206-99
#
# Writes OUT_DIR/results-macos/ or OUT_DIR/results-linux/ (refuses to overwrite one), and on Linux also
# OUT_DIR/results-linux.tgz to bring back. Read the results with tools/corpus/host-runs/compare.sh OUT_DIR.
#
# macOS is the reference host: it uses the corpus and oracle output already in testdata/corpus/ (it checks them
# read-only and regenerates nothing). Linux fetches the corpus and regenerates the oracle output with the local
# PlantUML 1.2026.10 (PLANTUML_JAR, default /opt/plantuml/plantuml-1.2026.10.jar, else `plantuml` on the path),
# without font-metrics sidecars (decision 1433: sidecars are measured on the reference host only).
#
# Stops on a dirty work tree (ALLOW_DIRTY=1 overrides), a failed fetch, corpus check or oracle run, and on a Maven
# build error. Test failures do not stop it: on a host whose fonts differ, the font-dependent tests fail and their
# evidence is the point of the run. Never runs --approve-host (decision 1427 item 14).
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)
cd "$ROOT"
OUT=${1:-scratch/1206-99}
EXPECTED_PLANTUML=1.2026.10

case "$(uname -s)" in
  Darwin) HOST=macos ;;
  Linux) HOST=linux ;;
  *) echo "run-host.sh: unsupported OS $(uname -s); use run-host.ps1 on Windows" >&2; exit 2 ;;
esac

if [ -n "$(git status --porcelain --untracked-files=no)" ] && [ "${ALLOW_DIRTY:-0}" != 1 ]; then
  echo "run-host.sh: the work tree has uncommitted changes; the results must belong to one commit." >&2
  echo "Commit or stash them, or set ALLOW_DIRTY=1." >&2
  git status --short --untracked-files=no >&2
  exit 2
fi

mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)
R=$OUT/results-$HOST
if [ -e "$R" ]; then
  echo "run-host.sh: $R already exists; move it away first." >&2
  exit 2
fi

if [ "$HOST" = linux ]; then
  if [ -z "${PLANTUML_JAR:-}" ] && [ -f /opt/plantuml/plantuml-1.2026.10.jar ]; then
    export PLANTUML_JAR=/opt/plantuml/plantuml-1.2026.10.jar
  fi
  if [ -n "${PLANTUML_JAR:-}" ]; then
    pv=$(java -jar "$PLANTUML_JAR" -version 2>&1 || true)
  else
    pv=$(plantuml -version 2>&1 || true)
  fi
  if ! printf '%s\n' "$pv" | grep -Eq "(^|[^0-9.])${EXPECTED_PLANTUML//./\\.}([^0-9.]|$)"; then
    echo "run-host.sh: PlantUML $EXPECTED_PLANTUML is needed (set PLANTUML_JAR to its jar); found:" >&2
    printf '%s\n' "$pv" | head -3 >&2
    exit 2
  fi
fi
if [ "$HOST" = macos ] && [ ! -d testdata/corpus/official ]; then
  echo "run-host.sh: testdata/corpus/official/ is missing; the macOS reference run uses the stored oracle output." >&2
  echo "Fetch the corpus and run the oracle first (AGENTS.md, Full suite)." >&2
  exit 2
fi

mkdir -p "$R"
echo "Results: $R"
{
  echo "commit $(git rev-parse HEAD)"
  echo "dirty ${ALLOW_DIRTY:-0}"
  uname -a
  java -version
  python3 --version
  ./mvnw -v
  if [ "$HOST" = linux ]; then printf '%s\n' "$pv" | head -1; fi
} 2>&1 | tee "$R/versions.txt"
if command -v fc-list > /dev/null; then fc-list | sort > "$R/fonts-$HOST.txt"; fi

if [ "$HOST" = linux ]; then
  python3 tools/corpus/fetch.py 2>&1 | tee "$R/fetch.log"
fi
python3 tools/corpus/fetch.py --check 2>&1 | tee "$R/fetch-check.log"
if [ "$HOST" = linux ]; then
  python3 tools/oracle/run corpus --no-font-metrics 2>&1 | tee "$R/oracle.log"
fi

export UML_CORPUS_DIR=$ROOT/testdata/corpus
C=org.hl7.fhir.uml.conformance/target/conformance
MODULES="org.hl7.fhir.uml.core org.hl7.fhir.uml.cli org.hl7.fhir.uml.conformance"

save_run() {  # $1 = jdk or builtin, $2 = the folder holding this run's scorecards and digests
  local d=$R/$1 m
  mkdir "$d"
  # What compare_hosts.py and the per-host baseline need: the scorecards, digests and the candidate baseline.
  mkdir "$d/conformance"
  find "$C" -maxdepth 1 -type f -exec cp {} "$d/conformance/" \;
  if [ "$2" != "$C" ]; then
    mkdir "$d/conformance/$(basename "$2")"
    find "$2" -maxdepth 1 -type f -exec cp {} "$d/conformance/$(basename "$2")/" \;
  fi
  # The whole folder of this run (our SVGs, the diffs, the oracle copies), for a closer look at differences.
  tar czf "$d/conformance-full.tgz" -C "$(dirname "$2")" "$(basename "$2")"
  for m in $MODULES; do
    if [ -d "$m/target/surefire-reports" ]; then mv "$m/target/surefire-reports" "$d/$m-surefire-reports"; fi
    if [ -d "$m/target/font-evidence" ]; then mv "$m/target/font-evidence" "$d/$m-font-evidence"; fi
  done
}

merge() {  # $1 = log name, then merge_scorecards.py arguments; its exit status is recorded, not fatal
  local log=$R/$1 status=0
  shift
  python3 tools/corpus/merge_scorecards.py "$@" 2>&1 | tee "$log" || status=$?
  echo "merge_scorecards.py exit status $status" | tee -a "$log"
}

# Run 1: default mode (JDK font metrics, WP-7.3). `clean` so nothing of an earlier run is copied.
./mvnw clean verify -Dmaven.test.failure.ignore=true 2>&1 | tee "$R/verify-jdk.log"
merge merge-jdk.log
save_run jdk "$C"

# Run 2: built-in font metrics (WP-7.4); writes only target/conformance/built-in-font-metrics/.
./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false \
  -Dmaven.test.failure.ignore=true 2>&1 | tee "$R/verify-builtin.log"
merge merge-builtin.log --target "$C/built-in-font-metrics"
save_run builtin "$C/built-in-font-metrics"

grep -h 'FONT-EVIDENCE ' "$R/verify-jdk.log" "$R/verify-builtin.log" > "$R/font-evidence-lines.txt" || true
echo "FONT-EVIDENCE lines: $(wc -l < "$R/font-evidence-lines.txt" | tr -d ' ')"

if [ "$HOST" = linux ]; then
  tar czf "$OUT/results-linux.tgz" -C "$OUT" results-linux
  echo "Bring back $OUT/results-linux.tgz"
else
  echo "Done: $R"
fi
