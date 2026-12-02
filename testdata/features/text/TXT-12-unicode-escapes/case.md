# TXT-12: unicode escapes

Hand-written case (not copied from PlantUML documentation). Text package unit tests
(`FeatureCaseExpectationsTest`) read the expectation file in this folder (`expected.txt` sections:
`== parse|label|wrap`, input, `----expected----`, a compact dump of the parsed rich text or the
wrapped lines; `expected.tsv` for measurement). Expectations were written by hand from
`docs/features.md`, `docs/spec/defaults.md` and the stored official output of the defaults probes.
`case.puml` shows the diagram form of the same feature.

**Official output is pending a spec session**: no `official/` folder exists yet because
implementation sessions never run the oracle. A spec session should run `tools/oracle/run` on this
folder and reconcile the expectation file with the output.
