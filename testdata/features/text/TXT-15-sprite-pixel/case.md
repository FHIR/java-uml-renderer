# TXT-15-sprite-pixel

Hand-written probes (not copied from PlantUML documentation) for feature TXT-15 (sprites): pixel sprites (`[WxH/16]`): block form renders an embedded PNG (a); one-line form is an error (b). Not planned.

Spec: `docs/spec/sprites.md`. Official output was produced by `tools/oracle/run`; this folder is deliberately under `text/`, which no conformance suite scans, so there is no `ours/` snapshot. To gate a block for a family, copy it into `testdata/features/<family>/` and approve it there.
