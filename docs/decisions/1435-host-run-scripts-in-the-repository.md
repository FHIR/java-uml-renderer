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

`OUT_DIR` defaults to `scratch/1206-99`, relative to the repository root. The results folder layout is the one of
1426 (`jdk/conformance`, `builtin/conformance/built-in-font-metrics`, each module's surefire reports and font
evidence under the run's mode), so the comparisons of 1426 "Reading the results" are unchanged.

What changed from the 1426 scripts:

- **No clone, no checkout.** The scripts find the repository root from their own location and run on the checked-out
  commit, recorded in `versions.txt`. They stop on uncommitted changes to tracked files (`ALLOW_DIRTY=1` or
  `-AllowDirty` overrides) and refuse to overwrite an existing results folder.
- **No font-metrics sidecars on Linux and Windows.** The oracle step is `tools/oracle/run corpus --no-font-metrics`:
  sidecars are measured on the reference host (1433), and the corpus runs do not read them.
- **The macOS reference run is the same script.** On macOS it regenerates nothing: it checks the corpus read-only
  (`fetch.py --check`) and uses the stored oracle output, which is the committed baseline's.
- **PlantUML version check.** Linux and Windows stop unless the PlantUML they would run reports 1.2026.10.
- **Run 1 is `clean verify`**, so no file of an earlier run is copied as this run's result.
- **Smaller copies.** Each mode's `conformance/` copy holds the top-level files only (scorecards, digests, the
  candidate per-host baseline), which is what `compare_hosts.py` and item 14 need; the whole folder of the run (our
  SVGs, diffs, oracle copies) goes beside it as `conformance-full.tgz`. This keeps the Windows copies short: the
  deepest paths under `target/conformance/` are about 250 characters below the repository root, so `run-host.ps1`
  stops when the root is longer than 10 characters (`C:\jur` is 6; `-AllowLongRoot` overrides).
- **Font evidence summary.** `font-evidence-lines.txt` collects the `FONT-EVIDENCE ` lines of both console logs.
- **One archive format.** Windows archives with `tar.exe` (Windows 10 1803 or later) as `.tgz`, like Linux, and
  `compare.sh` unpacks either archive when its folder is absent.

The 1426 scripts stay in that record as written, superseded by these.

## Verification

`bash -n` passes for both shell scripts on the macOS host (GNU bash 3.2). `compare.sh` was run on stand-in result
folders built from a real corpus run's scorecards and digests (a packed Linux archive, no Windows folder): it unpacked
the archive, wrote the reports, skipped Windows and failed the built-in comparison for lacking the WP-7.4 gate line,
as it must for a same-host jdk-mode stand-in. `run-host.sh`'s refusal of an existing results folder and `save_run`'s
copies, archive and moves were exercised with stand-in folders. The full runs were not made here, and PowerShell is not
available on this host, so `run-host.ps1` was neither run nor syntax-checked.
