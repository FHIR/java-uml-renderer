# Corpus exceptions

Every corpus file the oracle renders (stored `oracle.json` status `ok`, not a duplicate) is in
`scorecard.json`, except the files listed here. Plan §5 requires each exception to be listed with a reason; the
release bar (M7) is measured over the scorecard plus these entries. `python3 tools/corpus/merge_scorecards.py` fails
when an oracle-ok file is in neither place. A line that starts with `- ` and names the file in backticks as
`repo/path` is an entry.

## Oracle renders it, we do not (not in the scorecard)

- `ansforge/interop-ig-portabilite/input/images-source/struct-arborescence.plantuml` — a Salt diagram
  (`@startsalt`, a tree table). Salt is out of scope (plan D10, decision 1300): `render` reports an unsupported-diagram
  error where the oracle draws a `SALT` image, so T0 would fail. No suite selects the file. This is the only Salt file
  in the corpus.

## Accepted losses that are scored (T0 passes: the oracle errors too)

These are not exceptions to the tiers: the oracle itself reports an error, so we are right to report one, and the file
is in the scorecard as an error case. They are listed because D10 names them. The oracle message is `Cannot open URL`
for all of them (sandboxed oracle, network blocked; PRE-05, SEC-01).

- `tewhatuora/fhir-sdhr/input/images-source/api-logical-overview.plantuml` — `!include` of the C4 standard library by
  URL (C4 stays an error, plan D6 and D10). The one C4 file.
- URL includes (`!include https://…`, `!includeurl`), scored as errors: `hl7-be/core-clinical/input/images-source/overview-BEModel-short.plantuml`,
  `hl7-be/medication/input/images-source/overview-BEModel.plantuml`,
  `hl7-be/medication/input/images-source/overview-BEModel-short.plantuml`,
  `IHE/pharm-medo/input/images-source/overview-model.plantuml`, and the eight `IHE/pharm-mm/input/images-source/*`
  files `dm-dispense`, `dm-prescription`, `dm-prescription-ml`, `dm-prescription-sl`, `multiline`,
  `multiline-singleline`, `multiline-singleline_all`, `single-line` (`.plantuml`).

## Files with no oracle image

Not exceptions (the oracle renders nothing). The 41 files whose stored `oracle.json` status is `error` (23) or `no-diagram`
(18) are all in the scorecard as T0 cases (a case with no image passes T1 to T3 vacuously). 23 are scored by the class,
object and activity suites, which select by survey type; the other 18 (eight `error` files: `HL7/fhir-shc-vaccination-ig/input/images-source/workflow.plantuml`
(`Cannot open URL`), `HL7/fhir-saner/input/images-source/technology-environment.plantuml` and
`HL7/us-safr/archive/images-source/usfr-2.plantuml` (syntax error), five `IHE/RO.SMRT/input/images-source/*` files
(`Cannot load theme ihe-ro`); ten `no-diagram` files: five `HL7/cqf-measures`, three `HL7/imaging-service-request-ig` including
the empty file, `IHE/RO.SMRT/themes/puml-theme-ihe-ro.puml`, `medcomdk/chatgpt_allInOne`) are scored by `ErrorSuite`
(decision 1328 step A, decision 1332). The first error line of every oracle `error` file equals the oracle's
(`ErrorSuiteTest`, not a tier).
