# 1436 — Linux and Windows corpus runs on GitHub-hosted runners

Status: accepted (2026-12-06, owner request)

## Context

The owners have no Linux machine at hand for the runs of [1397](1397-cross-platform-readiness.md), now made by the
scripts of [1435](1435-host-run-scripts-in-the-repository.md). GitHub-hosted runners offer Linux and Windows.

## Decision

`.github/workflows/corpus-host-runs.yml` runs `run-host.sh` on `ubuntu-latest` and `run-host.ps1` on
`windows-latest` (Windows PowerShell 5.1, from a clone at `C:\jur`) with Temurin 17 and Python 3.12, and uploads
`results-linux.tgz` and `results-windows.tgz` as the artifacts `results-linux` and `results-windows`, also when a run
stops early. The owners download them into `scratch/1206-99/` beside the macOS reference run and run `compare.sh`.

- **Trigger.** A push to the branch `corpus-host-runs` (`git push -f origin <commit>:corpus-host-runs`), and by hand
  once the file is on the default branch (`workflow_dispatch` needs that; `main` is far behind `dev`). It is not part
  of CI: the jobs take hours (the 2027 stored oracle renders took 28 minutes of single-process time on the macOS host,
  before both corpus builds).
- **Oracle.** PlantUML 1.2026.10, the committed baseline's version, is downloaded from Maven Central and checked
  against its pinned SHA-1 (`448b84da8e2288e380b43748bea9a7bd285c9a59`, Maven Central's published checksum). It runs
  only as a separate process under `tools/oracle/run`, as on an owner's machine; the jar is never opened and never
  enters the Maven reactor (plan §2, the enforcer ban).
- **Fonts as installed.** The runner images are used as they are, so the results describe those images. Their host
  ids are the runners', and a per-host baseline approved from them (item 14) is the one Linux CI would ratchet against,
  which is a step toward a green Linux CI (decision 1414 item 5). A runner image update can change the fonts and so the
  host id.

## Verification

The workflow parses as YAML (Ruby's parser; no `actionlint` on this host). It has not run yet: its first run is its
test.
