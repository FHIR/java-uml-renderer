# Corpus exceptions

Every corpus file the oracle renders (stored `oracle.json` status `ok`, not a duplicate) is in
`scorecard.json`, except the files listed here. Plan §5 requires each exception to be listed with a reason; the
release bar (M7) is measured over the scorecard plus these entries. `python3 tools/corpus/merge_scorecards.py` fails
when an oracle-ok file is in neither place. A line that starts with `- ` and names the file in backticks as
`repo/path` is an entry.

## Entry grammar (decision 1353)

An entry is a bullet (a line that starts with `- `; an indented continuation line joins its bullet), and there are two kinds.
A **file-level** entry says the file is not in the scorecard (the oracle renders it, we do not), or documents an accepted loss
that is scored; any number of files may be named in one bullet. A **per-tier** entry excuses one scored file from the tiers it
fails: one file per bullet, the tiers, the cause, and a reference to the decision or spec section that records the cause. The
file stays in the scorecard and is scored as before; the entry only reclassifies the failing tier as *accepted*.

```
  - `repo/path` — T1: cause in a sentence — decision 13xx
  - `repo/path` — T1, T2: cause in a sentence — docs/spec/<area>.md section n
```

(The example is indented so that tools reading the bullets of this file, `merge_scorecards.py` and `tools/review/build.py`, skip it.)

The parts are separated by an em dash (or ` - `); the tiers are `T0` to `T3` joined by `,` or `/`. `python3
tools/corpus/merge_scorecards.py` fails on an entry for a file that is not in `manifest.csv` or not in the scorecard, on a listed
tier the file passes (a stale exception: delete the entry), on a tier listed twice, and on a per-tier entry with no decision or
spec reference. It prints the tier counts raw, with the accepted failures counted apart from the failing ones, and as a rate with
the accepted files taken out of the denominator. An accepted tier stays under the ratchet: once the file passes it, it may not drop
again.

## Scored files with an accepted failing tier (per-tier entries)

The file is in the scorecard and fails the tier; the cause is outside the library's control and the owners accepted it
(decision 1348 sections 2 and 7).

### T1

- `tewhatuora/fhir-sdhr/input/images-source/fhir-sdhr-resource-model.plantuml` — T1: `%date('dd/MM/yyyy')` prints the day the oracle ran (`02/12/2026`), so the text can match only on that day (the clock is injectable and read once per render, UTC; the file also fails today on font sizes that follow the layout width under `scale N width`, decision 1341 owner decision 1) — decision 1346

Generated note ids (decision 1348 section 7 expected three files): no entry. Decision 1342 item 6 made a note on a link take no
entity number, and none of the 14 files that fail T1 now fails on a note name (`GMN`, `GN`; checked in the stored diffs, decision
1353). An entry for a file that passes the tier is a stale exception and `merge_scorecards.py` rejects it. If a file turns up that
fails on generated note ids, list it here.

### T2 (graph)

Not yet listed: the graph T2 exceptions are chosen after the burn-down (decision 1348 section 2, owner session to follow). Each one
is a bullet as in the grammar above, for example `- `repo/path` — T2: cause — docs/spec/graph-layout.md section n`.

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
