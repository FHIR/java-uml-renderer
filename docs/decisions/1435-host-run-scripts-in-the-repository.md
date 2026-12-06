# 1435 — Host corpus run scripts in the repository

Status: accepted (2026-12-06, owner request)

## Context

The Linux and Windows corpus runs of [1397](1397-cross-platform-readiness.md) were carried out by two scripts
printed in [1426](1426-owner-answers-pass-summary.md#owner-commands-for-the-linux-and-windows-runs), to be saved by
hand in an empty folder. Each cloned the repository itself and wrote its results beside the clone. The macOS
reference run was a separate list of commands in 1397. Since [1433](1433-font-metrics-sidecar.md) the oracle runner
also writes font-metrics sidecars and refuses to start without core's compiled test classes, so the printed scripts'
`tools/oracle/run corpus` step no longer starts on a fresh clone.

The owner asked for scripts that run from an existing clone and write their results to one folder, by default
`scratch/1206-99`.

## Decision

Three scripts in `tools/corpus/host-runs/`, run from a clone checked out at the commit agreed for all hosts:

| Script | Host | Writes |
|-|-|-|
| `run-host.sh [OUT_DIR]` | macOS (the reference) or Linux | `OUT_DIR/results-macos/`, or `OUT_DIR/results-linux/` and `results-linux.tgz` |
| `run-host.ps1 [OutDir]` | Windows | `OutDir\results-windows\` and `results-windows.tgz` |
| `compare.sh [OUT_DIR]` | macOS, after the others come back | `OUT_DIR/<host>-<mode>.txt` and `.json` |

`OUT_DIR` defaults to `scratch/1206-99`; a relative one is taken from the repository root. Each results folder holds
`versions.txt` (with the commit), the console logs, and one folder per mode:

- `jdk/conformance/`: the default run's scorecards, digests and, off the reference host, the candidate per-host
  baseline `host-baseline-<host id>.json` (item 14);
- `builtin/conformance/built-in-font-metrics/`: the built-in run's scorecards and digests;
- in each mode folder, each module's surefire reports and font evidence, and `conformance-full.tgz`.

So the macOS sides of the 1426 "Reading the results" commands are now `results-macos/jdk/conformance` and
`results-macos/builtin/conformance/built-in-font-metrics`, and Windows brings back a `.tgz`. `compare.sh` runs those
comparisons.

What changed from the 1426 scripts:

- **No clone, no checkout.** The scripts find the repository root from their own location and run on the checked-out
  commit, recorded in `versions.txt` with the work tree's state. They stop on changes to tracked files, or untracked
  files under `pom.xml`, `tools/` or a module (the output folder is not ignored in every clone, so it does not
  count); `ALLOW_DIRTY=1` or `-AllowDirty` overrides. They refuse to overwrite an existing results folder.
- **No font-metrics sidecars on Linux and Windows.** The oracle step is `tools/oracle/run corpus --no-font-metrics`:
  sidecars are measured on the reference host (1433). Scoring never reads them; the corpus font diagnostics use them
  when present, so on those hosts the diagnostics read without reference measurements.
- **PlantUML check.** Linux and Windows make `PLANTUML_JAR` absolute (the oracle runs each diagram from its own
  temporary folder) and stop unless `--version` prints `PlantUML version 1.2026.10` (its exit status is not used: PlantUML's `--version` exits non-zero even when it works, as the first GitHub run showed).
- **The macOS reference run is the same script.** On macOS it regenerates nothing: it checks the corpus read-only
  (`fetch.py --check`), checks that every stored `oracle.json` records PlantUML 1.2026.10, and stops after run 1 when
  the merge check fails, since 1397 requires it to pass unchanged on the baseline's host.
- **Run 1 is `clean verify`**, so no file of an earlier run is copied as this run's result.
- **Smaller copies.** Each mode's copy holds the top-level files of its folder only, which is what
  `compare_hosts.py`, `merge_scorecards.py` and item 14 read; the whole folder of the run (our SVGs, diffs, oracle
  copies, with links followed so it reads on another host) goes beside it as `conformance-full.tgz`, best effort.
- **Windows.** Every needed tool (`git`, `java`, `py`, `tar.exe`) is checked up front, and each checked step resets
  `$LASTEXITCODE` first, so a step that could not start fails. As a precaution the script stops when the repository
  root is longer than 8 characters (`C:\jur` is 6; `-AllowLongRoot` overrides): the deepest paths under
  `target/conformance/` are about 250 characters below the root, more in built-in mode. Java handles long paths
  itself; `tar.exe` may not, so a full archive that fails is dropped with a warning.
- **Partial results are packed.** On Linux and Windows a run that stops early still packs what it has.
- **Font evidence summary.** `font-evidence-lines.txt` collects the `FONT-EVIDENCE ` lines of both console logs.
- **`compare.sh` gates the whole set.** It needs every host's `versions.txt` to name the macOS commit, unpacks an
  archive when its folder is absent and refuses a folder older than its archive, and exits 0 only when both Linux and
  Windows are present, every comparison passes and both built-in comparisons report the WP-7.4 gate.

The 1426 scripts stay in that record as written, superseded by these. The Linux and Windows runs can also run on GitHub-hosted runners ([1436](1436-host-runs-on-github-runners.md)).

## Verification

`bash -n` passes for both shell scripts on the macOS host (GNU bash 3.2). `compare.sh` was run on stand-in result
folders built from a real corpus run's scorecards and digests: it unpacked a Linux archive, wrote the reports, failed
the built-in comparison for lacking the WP-7.4 gate line (as it must for a same-host jdk-mode stand-in), reported
Windows missing with exit status 1, refused a host made at another commit, and refused a folder older than its
archive. In `run-host.sh`, the refusals of an existing results folder and of a dirty work tree, the stored-oracle
version check (passes on this host's 2027 `oracle.json` files, fails for another version), the PlantUML banner match
and `save_run`'s copies, followed links, archives and moves were exercised; the full runs were not made here.
PowerShell is not available on this host, so `run-host.ps1` was neither run nor syntax-checked. Both reviews (Sol 6.2
and Opus 5.5) were applied.
