# TXT-15-sprite-svg-shapes

Hand-written probes (not copied from PlantUML documentation) for feature TXT-15 (sprites): which SVG elements, paint rules and transforms the oracle draws for an inline sprite; path command conversion.

Spec: `docs/spec/sprites.md`. Official output was produced by `tools/oracle/run`; this folder is deliberately under `text/`, which no conformance suite scans, so there is no `ours/` snapshot. To gate a block for a family, copy it into `testdata/features/<family>/` and approve it there.
