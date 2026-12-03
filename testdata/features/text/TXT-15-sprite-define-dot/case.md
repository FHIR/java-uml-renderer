# TXT-15-sprite-define-dot

Hand-written probes (not copied from PlantUML documentation) for feature TXT-15 (sprites): a `.` in a sprite name is a syntax error (the oracle rejects it; no image).

Spec: `docs/spec/sprites.md`. Official output was produced by `tools/oracle/run`; this folder is deliberately under `text/`, which no conformance suite scans, so there is no `ours/` snapshot. To gate a block for a family, copy it into `testdata/features/<family>/` and approve it there.
