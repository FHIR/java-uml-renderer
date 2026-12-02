# STY-01: colour spellings and the colour written to SVG

Hand-written case (not copied from PlantUML documentation). Style package unit tests
(`FeatureCaseExpectationsTest`) read `case.puml` and compare against the expectation file in this
folder, which was written by hand from `docs/spec/defaults.md` and `docs/features.md`.

**Official output is pending a spec session**: no `official/` folder exists yet because
implementation sessions never run the oracle. A spec session should run `tools/oracle/run` on this
folder and check the expectation file against it.
