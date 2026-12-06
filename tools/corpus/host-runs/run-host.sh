#!/usr/bin/env bash
# Corpus runs of one macOS or Linux host for WP-7.3 and WP-7.4 (decisions 1397, 1415, 1419, 1426, 1435).
#
# Run from a clone checked out at the commit agreed for all hosts (the script finds the repository root itself):
#
#   bash tools/corpus/host-runs/run-host.sh [OUT_DIR]
#
# OUT_DIR defaults to scratch/1206-99; a relative OUT_DIR is taken from the repository root. Writes
# OUT_DIR/results-macos/ or OUT_DIR/results-linux/ (refuses to overwrite one), and on Linux also
# OUT_DIR/results-linux.tgz to bring back (packed even when the run stops early). Read the results on the macOS host
# with tools/corpus/host-runs/compare.sh OUT_DIR.
#
# macOS is the reference host: it uses the corpus and oracle output already in testdata/corpus/ (it checks them
# read-only and regenerates nothing) and stops when the merge check fails, since a reference that does not match the
# committed baseline is no reference. Linux fetches the corpus and regenerates the oracle output with the local
# PlantUML 1.2026.10 (PLANTUML_JAR, default /opt/plantuml/plantuml-1.2026.10.jar, else `plantuml` on the path),
# without font-metrics sidecars (decision 1433: sidecars are measured on the reference host only).
#
# Stops on uncommitted changes (ALLOW_DIRTY=1 overrides), a failed fetch, corpus check or oracle run, and on a Maven
# build error. Test failures do not stop it: on a host whose fonts differ, the font-dependent tests fail and their
# evidence is the point of the run. Never runs --approve-host (decision 1427 item 14).
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)
cd "$ROOT"
OUT=${1:-scratch/1206-99}
EXPECTED_PLANTUML=1.2026.10
MODULES="org.hl7.fhir.uml.core org.hl7.fhir.uml.cli org.hl7.fhir.uml.conformance"

case "$(uname -s)" in
  Darwin) HOST=macos ;;
  Linux) HOST=linux ;;
  *) echo "run-host.sh: unsupported OS $(uname -s); use run-host.ps1 on Windows" >&2; exit 2 ;;
esac

# Tracked changes anywhere, and untracked files where the build or the tools would pick them up. The output folder
# (scratch/ by default) is not ignored in every clone, so other untracked files do not count.
tracked=$(git status --porcelain --untracked-files=no)
# shellcheck disable=SC2086
untracked=$(git ls-files --others --exclude-standard -- pom.xml tools $MODULES)
if { [ -n "$tracked" ] || [ -n "$untracked" ]; } && [ "${ALLOW_DIRTY:-0}" != 1 ]; then
  echo "run-host.sh: the work tree has changes; the results must belong to one commit." >&2
  echo "Commit, stash or remove them, or set ALLOW_DIRTY=1." >&2
  printf '%s\n' "$tracked" "$untracked" | sed '/^$/d' >&2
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
    PLANTUML_JAR=/opt/plantuml/plantuml-1.2026.10.jar
  fi
  if [ -n "${PLANTUML_JAR:-}" ]; then
    # The oracle runs each diagram from its own temporary folder, so the jar path must be absolute.
    [ -f "$PLANTUML_JAR" ] || { echo "run-host.sh: PLANTUML_JAR $PLANTUML_JAR does not exist" >&2; exit 2; }
    PLANTUML_JAR=$(cd "$(dirname "$PLANTUML_JAR")" && pwd)/$(basename "$PLANTUML_JAR")
    export PLANTUML_JAR
    probe=(java -jar "$PLANTUML_JAR" --version)
  else
    probe=(plantuml --version)
  fi
  # PlantUML's --version exits non-zero even when it works (the oracle runner ignores the status too), so only the
  # banner counts.
  pv=$("${probe[@]}" 2>&1 || true)
  if ! printf '%s\n' "$pv" | grep -Eq "PlantUML version 1[.]2026[.]10([^0-9]|$)"; then
    echo "run-host.sh: PlantUML $EXPECTED_PLANTUML is needed (set PLANTUML_JAR to its jar); found:" >&2
    printf '%s\n' "$pv" | head -3 >&2
    exit 2
  fi
fi
if [ "$HOST" = macos ]; then
  if [ ! -d testdata/corpus/official ]; then
    echo "run-host.sh: testdata/corpus/official/ is missing; the macOS reference run uses the stored oracle output." >&2
    echo "Fetch the corpus and run the oracle first (AGENTS.md, Full suite)." >&2
    exit 2
  fi
  # The stored oracle output must be the committed baseline's PlantUML version, all of it.
  python3 - "$EXPECTED_PLANTUML" <<'EOF'
import glob, json, sys
want, bad, n = sys.argv[1], [], 0
for f in glob.glob("testdata/corpus/official/**/oracle.json", recursive=True):
    n += 1
    v = json.load(open(f, encoding="utf-8")).get("version")
    if v != want:
        bad.append("%s: %s" % (f, v))
if n == 0 or bad:
    sys.exit("run-host.sh: stored oracle output is not all PlantUML %s (%d files, %d differ)\n%s"
             % (want, n, len(bad), "\n".join(bad[:10])))
print("stored oracle output: %d oracle.json files, all PlantUML %s" % (n, want))
EOF
fi

mkdir -p "$R"
echo "Results: $R"

packed=0
pack() {
  if [ "$HOST" = linux ]; then
    tar czf "$OUT/results-linux.tgz" -C "$OUT" results-linux && packed=1
  fi
}
on_exit() {
  local st=$?
  if [ "$st" -ne 0 ] && [ "$packed" = 0 ] && [ "$HOST" = linux ]; then
    echo "run-host.sh: stopped with exit status $st; packing the partial results" >&2
    pack || true
    [ "$packed" = 1 ] && echo "Bring back $OUT/results-linux.tgz (partial)" >&2
  fi
}
trap on_exit EXIT

{
  echo "commit $(git rev-parse HEAD)"
  echo "allow-dirty ${ALLOW_DIRTY:-0}"
  echo "git status:"
  printf '%s\n' "$tracked" "$untracked" | sed '/^$/d'
  uname -a
  java -version
  python3 --version
  ./mvnw -v
  if [ "$HOST" = linux ]; then printf '%s\n' "$pv" | head -1; fi
} 2>&1 | tee "$R/versions.txt"
if command -v fc-list > /dev/null; then
  fc-list | sort > "$R/fonts-$HOST.txt"
elif [ "$HOST" = macos ]; then
  ls /System/Library/Fonts /Library/Fonts "$HOME/Library/Fonts" > "$R/fonts-macos.txt" 2>&1 || true
fi

if [ "$HOST" = linux ]; then
  python3 tools/corpus/fetch.py 2>&1 | tee "$R/fetch.log"
fi
python3 tools/corpus/fetch.py --check 2>&1 | tee "$R/fetch-check.log"
if [ "$HOST" = linux ]; then
  python3 tools/oracle/run corpus --no-font-metrics 2>&1 | tee "$R/oracle.log"
fi

export UML_CORPUS_DIR=$ROOT/testdata/corpus
C=org.hl7.fhir.uml.conformance/target/conformance

save_run() {  # $1 = jdk or builtin, $2 = the folder holding this run's scorecards and digests
  local d=$R/$1 dest f m
  # What compare_hosts.py and the per-host baseline need: the scorecards, digests and the candidate baseline.
  if [ "$2" = "$C" ]; then dest=$d/conformance; else dest=$d/conformance/$(basename "$2"); fi
  mkdir -p "$dest"
  for f in "$2"/*; do
    if [ -f "$f" ]; then cp "$f" "$dest/"; fi
  done
  # The whole folder of this run (our SVGs, the diffs, the oracle copies, links followed so it reads on another
  # host), for a closer look at differences. Best effort.
  if ! tar czhf "$d/conformance-full.tgz" -C "$(dirname "$2")" "$(basename "$2")"; then
    echo "run-host.sh: warning: conformance-full.tgz for $1 failed; the run goes on" >&2
    rm -f "$d/conformance-full.tgz"
  fi
  for m in $MODULES; do
    if [ -d "$m/target/surefire-reports" ]; then mv "$m/target/surefire-reports" "$d/$m-surefire-reports"; fi
    if [ -d "$m/target/font-evidence" ]; then mv "$m/target/font-evidence" "$d/$m-font-evidence"; fi
  done
}

merge() {  # $1 = log name, then merge_scorecards.py arguments; sets merge_status
  local log=$R/$1
  shift
  merge_status=0
  python3 tools/corpus/merge_scorecards.py "$@" 2>&1 | tee "$log" || merge_status=$?
  echo "merge_scorecards.py exit status $merge_status" | tee -a "$log"
}

# Run 1: default mode (JDK font metrics, WP-7.3). `clean` so nothing of an earlier run is copied.
./mvnw clean verify -Dmaven.test.failure.ignore=true 2>&1 | tee "$R/verify-jdk.log"
merge merge-jdk.log
save_run jdk "$C"
if [ "$HOST" = macos ] && [ "$merge_status" -ne 0 ]; then
  echo "run-host.sh: the merge check failed on the reference host (see $R/merge-jdk.log); stopping." >&2
  exit 1
fi

# Run 2: built-in font metrics (WP-7.4); writes only target/conformance/built-in-font-metrics/.
./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false \
  -Dmaven.test.failure.ignore=true 2>&1 | tee "$R/verify-builtin.log"
merge merge-builtin.log --target "$C/built-in-font-metrics"
save_run builtin "$C/built-in-font-metrics"

grep -h 'FONT-EVIDENCE ' "$R/verify-jdk.log" "$R/verify-builtin.log" > "$R/font-evidence-lines.txt" || true
echo "FONT-EVIDENCE lines: $(wc -l < "$R/font-evidence-lines.txt" | tr -d ' ')"

if [ "$HOST" = linux ]; then
  pack
  echo "Bring back $OUT/results-linux.tgz"
else
  echo "Done: $R"
fi
