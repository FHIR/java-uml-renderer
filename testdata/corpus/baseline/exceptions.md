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
tier the file passes (a stale exception: delete the entry), on a tier listed twice, on a tier token other than `T0` to `T3`
(`T22:` is an error, not a file-level entry), on a per-tier entry with no cause before its reference, and on a reference that does
not resolve (`decision NNNN` needs `docs/decisions/NNNN-*.md`, `docs/spec/<area>.md section n` needs that file and a heading
numbered `n`; decision 1368). Decision 1369 makes the grammar strict and shared by both tools (`parse_entry`): the tier tokens are
case-insensitive (`t2:` is `T2:`); the cause is everything before the **last** separator and the part after it holds only
references, separated by commas (`decision NNNN` with exactly four digits, optionally `item n` / `section n`; or an existing file
`docs/...`, an optional `#anchor`, optionally `section n` / `sections n and m`; either may end in one parenthetical remark); a
partial marker must name its other cause; and an entry that names files and then a tier-like token but breaks the grammar (two files
sharing a tier list, no separator, `T4:`) is an error, never a file-level entry. Decision 1374 tightens it: a tier-like token
counts after any dash (hyphen, en dash or em dash) and after files written side by side, so `` `a/x` – T2:`` (an en dash) or
`` `a/x` `a/y` — T2:`` is an error; a `docs/` reference must stay inside `docs/` (no `..`, no absolute path, no symlink out of it);
section numbers are whole numbers (`2`, `19.3`; `section .` is an error) and a list reads `sections 2, 3` or `sections 2 and 3`;
the partial marker belongs to the cause (after the last separator it is an error) and both tools read the one flag the grammar
sets; the viewer marks a file-level entry for exactly the paths the check reads. A T2 entry needs a failing **graph** image: the owners authorised graph T2 exceptions only (decision
1348), and the tool reads the family of each image of a multi-image file. In a file-level entry every backticked span that is a
path (it holds a `/`, is no URL and does not start with `!`, `%` or `@`) must be a file of `manifest.csv`; other backticked words
(`@startsalt`) are not files. It prints the tier counts raw, with the accepted failures counted apart from the failing ones, and as
a rate with the accepted files taken out of the denominator. An accepted tier stays under the ratchet: once the file passes it, it
may not drop again.

**Partial exception (decision 1368).** When a file fails a tier for an accepted cause and also for one that is not accepted, the
entry keeps the accepted cause and says so in its cause text with the marker `(partial: also fails for <cause>)`. A partial
exception does not excuse the tier: the file is counted as failing (printed as `accepted A, partial P, failing F (+P partial)`),
the viewer marks it `partial`, and the entry goes stale like any other once the file passes.

## Scored files with an accepted failing tier (per-tier entries)

The file is in the scorecard and fails the tier; the cause is outside the library's control and the owners accepted it
(decision 1348 sections 2 and 7). The one exception is the T1 subsection "Drawn warning banners in our own words": there
the difference is chosen, by owner decision 1427 item 6.

### T1

- `tewhatuora/fhir-sdhr/input/images-source/fhir-sdhr-resource-model.plantuml` — T1: `%date('dd/MM/yyyy')` prints the day the oracle ran (`02/12/2026`), so the text can match only on that day (the clock is injectable and read once per render, UTC) (partial: also fails for font sizes that follow the layout width under `scale max 340 width`, decision 1341 owner decision 1, which the owners asked to be fixed and not excepted) — decision 1346, decision 1368

#### Drawn warning banners in our own words (49 files)

The owners chose to reword the warning banners the oracle draws inside the image (decision 1427 item 6), so these
files fail T1 by decision, not for a cause outside the library's control: T1 compares the words of every text, and
the banner's words now differ. Each new banner line has as many characters as the oracle's, so the banner and the
layout keep their size, and no T0, T2 or T3 result changed (decision 1434 gives the measurement). These are exactly the
49 scored corpus files whose stored oracle SVG carries one of the reworded banners: 35 with the `skinparam
ParticipantPadding` notice, 8 with the legacy activity colour notice, 1 with its multi-line form, 1 with both, and 4
with the `skinparam handwritten` notice. An entry goes stale, and must be deleted, if the file passes T1 again.

- `HL7/fhir-patient-correction/input/images-source/actor-sequence.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/restful-minimal.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/use-case-1.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/use-case-2.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/use-case-3.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/use-case-4.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/use-case-5.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/use-case-6.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-patient-correction/input/images-source/workflow.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/channel-email.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/channel-messaging.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/channel-rest-hook.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/channel-websocket.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/error-missing-event.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/error-no-communication.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/payload-comparison.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/publish.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/time-shifted-services.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/unstandardized-query.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/workflow-overview.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/workflow-r4.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhir-subscription-backport-ig/input/images-source/workflow-r4b.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/fhircast-docs/input/images-source/DeniedSubscriptionSequence.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `IHE/ITI.PDQm/input/images-source/MPI-Based-Process-Flow-in-PDQm-Profile.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `IHE/ITI.PDQm/input/images-source/PDQm-Actor-Diagram.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `IHE/ITI.PDQm/input/images-source/Search-Process-Flow-in-PDQm-Profile.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/access-information-workflow.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/contribute-write-workflow.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/initial-facility-historical-load.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/participate-sequence-hnzoptoff.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/participate-sequence-pmsoptoff.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/participate-sequence-pmsrecordwithheld.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/participate-sequence-with-enrolment-simplified.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/patient-historical-reload.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/verification-workflow-overview.plantuml` — T1: the oracle's `skinparam ParticipantPadding` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `AuDigitalHealth/HCPD/input/images-source/AsyncBatchExportActivityDiagram-results.plantuml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `AuDigitalHealth/HCPD/input/images-source/AsyncBatchExportActivityDiagram-status.plantuml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `AuDigitalHealth/HCPD/input/images-source/AsyncBatchExportActivityDiagram-submit.plantuml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `WorldHealthOrganization/smart-ig-starter-kit/input/images-source/authoring_sequence.plantuml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `WorldHealthOrganization/smart-ig-starter-kit/input/images-source/publication.plantuml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/patient-historic-load-activity-diagram.puml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/practice-hostoric-load-activity-diagram.puml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `tewhatuora/fhir-sdhr/input/images-source/push-onboarding-flow.puml` — T1: the oracle's legacy activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/davinci-epdx/input/images-source/pdex/single-member-match-consent-decision-flow.plantuml` — T1: the oracle's multi-line activity colour banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `HL7/davinci-epdx/input/images-source/member-match-consent-decision-flow.plantuml` — T1: the oracle's legacy activity colour banners (one-line and multi-line forms) are drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `hl7-eu/imaging-r4/input/images-source/data-format-basic-metadata.plantuml` — T1: the oracle's `skinparam handwritten` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `hl7-eu/imaging-r4/input/images-source/data-format-section-structured.plantuml` — T1: the oracle's `skinparam handwritten` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `hl7-eu/imaging-r4/input/images-source/ehds-actors-usecases.plantuml` — T1: the oracle's `skinparam handwritten` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434
- `hl7-eu/imaging-r4/input/images-source/example-unstructured.plantuml` — T1: the oracle's `skinparam handwritten` banner is drawn in our own words, at the same size — decision 1427 item 6, decision 1434

Generated note ids (decision 1348 section 7 expected three files): no entry. Decision 1342 item 6 made a note on a link take no
entity number, and none of the 14 files that failed T1 at decision 1353 failed on a note name (`GMN`, `GN`; checked in the stored diffs, decision
1353). Of the 52 files that fail T1 now, 49 are the banner files listed above and 3 the width-fit files
(decision 1434). An entry for a file that passes the tier is a stale exception and `merge_scorecards.py` rejects it. If a file turns up that
fails on generated note ids, list it here.

### T2 (graph)

Every graph file that fails T2 after the burn-down of decisions 1352 to 1365 (42 of 758 at decision 1366, which lists them; decision 1368
removed `fhir-henvisning-use-cases-claude`, whose failing image is a sequence diagram, and later fixes removed the stale entries,
leaving 40: 30 O, 5 N and 5 others; the owners authorised graph T2 exceptions in
decision 1348 sections 2 and 7). Each was given one bounded attempt per cause (D15); the causes are
the ones the decisions and specs record, grouped by the cause codes of decisions 1360 and 1365. The comparator's issue text names the
pair, edge or note. An entry goes stale, and must be deleted, the day the file passes.

#### O: order inside a rank (30 files)

The only failure is one to four pairs that the oracle draws on one rank and ours does not ("same rank in official, not in ours"). No
other invariant is broken. The order within a rank is the crossing tie-break, which is not derivable from the outputs
(graph-layout.md 19.3, 20.7); inside a cluster the order also follows the cluster grid (19.2).

- `HL7/fhir-us-ndh/input/images-source/OrganizationAffiliationIHE3.plantuml` — T2: one same-rank pair (ig2, OrgAff5): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7/fhir-us-ndh/input/images-source/OrganizationAffiliationPharm.plantuml` — T2: two same-rank pairs: order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `ansforge/IG-fhir-medicosocial-transfert-donnees-dui/input/images-source/donnees_admin.plantuml` — T2: two same-rank pairs inside clusters: order inside a rank and the cluster grid — decision 1365, docs/spec/graph-layout.md sections 19.2 and 19.3
- `HL7/fhir-patient-correction/input/images-source/state-diagram2.plantuml` — T2: one same-rank pair across two composite states (denied, disagreement_logged): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7-cz/elp/input/images-source/elpBody-map-cs.plantuml` — T2: one same-rank pair: order inside a rank (listed in decision 1352) — decision 1365, docs/spec/graph-layout.md section 19.3
- `frankoemig/bloodpressure/input/images-source/bloodpressure_profile.plantuml` — T2: one same-rank pair (bp, cType): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `frankoemig/bloodpressure/input/images-source/base_model.plantuml` — T2: one same-rank pair with a cluster member (bp, calc2.ambbp): order inside a rank and the cluster grid; the note crossings of decision 1360 are gone — decision 1365, docs/spec/graph-layout.md sections 19.2 and 19.3
- `uzinfocom-org/digital-health-integration/input/images-source/blood-service-model-en.plantuml` — T2: one same-rank pair (Comp, Unit): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `uzinfocom-org/digital-health-integration/input/images-source/blood-service-model-ru.plantuml` — T2: one same-rank pair (Comp, Unit): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `uzinfocom-org/digital-health-integration/input/images-source/blood-service-model-uz.plantuml` — T2: one same-rank pair (Comp, Unit): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `uzinfocom-org/digital-health-integration/input/images-source/forms-vol01-structure.plantuml` — T2: one same-rank pair (F096, F003a): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `uzinfocom-org/digital-health-integration/input/images-source/forms-vol01-structure-ru.plantuml` — T2: one same-rank pair (F096, F003a): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7/CardX-CIED/input/images-source/data-modelIDCO.plantuml` — T2: one same-rank pair (IDCO, Patient): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `hl7-eu/protect-child/input/images-source/protect-child-model-overview.plantuml` — T2: two same-rank pairs inside clusters: order inside a cluster and inside a rank — decision 1365, docs/spec/graph-layout.md sections 19.2 and 19.3
- `hl7-eu/cancer-common/input/images-source/CancerModel.plantuml` — T2: two same-rank pairs: order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `nuts-foundation/nl-generic-functions-ig/input/images-source/authorization-model-layer2.plantuml` — T2: one same-rank pair: order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `hl7dk/kl-gateway/puml/GatewayModel.puml` — T2: one same-rank pair (condition, careFollowUpObservation): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `hl7ch/ch-vacd/input/images-source/ig-dependencies.plantuml` — T2: one same-rank pair (chcore, chips): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `jembi/botswana-hie-fhir-ig/input/images-source/retrievalOfLabOrders.plantuml` — T2: one same-rank pair in two clusters: order inside a rank and the cluster grid — decision 1365, docs/spec/graph-layout.md sections 19.2 and 19.3
- `IHE/pharm-mm/input/images-source/actors-transactions-prescription.plantuml` — T2: one same-rank pair (OrderConsumer, orderresponder): order inside a rank; decision 1363 item 7 also names the reading of its hints under linetype ortho as not reproduced — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7/davinci-pct/input/images-source/aeob.plantuml` — T2: one same-rank pair: order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7/phrsfm-ig/input/images-source/relationships.plantuml` — T2: four same-rank pairs in a 243-node graph with nodesep 10: horizontal compaction of a wide tree and order inside a rank (the nodesep floor is met) — decision 1363 item 5, docs/spec/graph-layout.md sections 19.3 and 20.4 (round 3B)
- `HL7/uv-lab-rep-ig/input/images-source/links-overview.plantuml` — T2: three same-rank pairs: order inside a rank (listed in decision 1352) — decision 1365, docs/spec/graph-layout.md section 19.3
- `hl7-eu/laboratory/input/images-source/links-overview.plantuml` — T2: three same-rank pairs: order inside a rank (listed in decision 1352) — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7/uv-lab-rep-ig/input/images-source/document-overview.plantuml` — T2: one same-rank pair (PractitionerRole, Practitioner): order inside a rank (listed in decision 1352) — decision 1365, docs/spec/graph-layout.md section 19.3
- `hl7-eu/laboratory/input/images-source/document-overview.plantuml` — T2: one same-rank pair (PractitionerRole, Practitioner): order inside a rank (listed in decision 1352) — decision 1365, docs/spec/graph-layout.md section 19.3
- `HL7/fhir-registry-protocols-ig/input/images-source/datasources.plantuml` — T2: one same-rank pair inside a cluster: order inside a rank and the cluster grid — decision 1365, docs/spec/graph-layout.md sections 19.2 and 19.3
- `TEHIK-EE/ig-ee-medication-scheme/input/images-source/test123.plantuml` — T2: one same-rank pair (svg, page): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `FHIR/ig-guidance/input/images-source/how_plantuml_is_used.plantuml` — T2: one same-rank pair (svg, page): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3
- `ansforge/IG-fhir-annuaire/input/images-source/mapping-mos.plantuml` — T2: one same-rank pair (eg, dsa): order inside a rank — decision 1365, docs/spec/graph-layout.md section 19.3

#### N: notes placed by the order inside a rank (5 files)

- `uzinfocom-org/digital-health-integration/input/images-source/screening-model-en.plantuml` — T2: the floating note N1 sits between Condition and VitalSigns in ours (I6 twice, I8, I9); its rank is pinned (R-N4) but its place within the column is crossing order — decision 1365, docs/spec/graph-layout.md section 20.4 (round 3A)
- `uzinfocom-org/digital-health-integration/input/images-source/screening-model-ru.plantuml` — T2: as screening-model-en: N1 between Condition and VitalSigns (I6, I8, I9), place within the column not derivable — decision 1365, docs/spec/graph-layout.md section 20.4 (round 3A)
- `uzinfocom-org/digital-health-integration/input/images-source/screening-model-uz.plantuml` — T2: as screening-model-en: N1 between Condition and VitalSigns (I6, I8, I9), place within the column not derivable — decision 1365, docs/spec/graph-layout.md section 20.4 (round 3A)
- `medizininformatik-initiative/kerndatensatzmodul-proms/input/Images/MII-PRO-Terminologie-Vergleichsmatrix.plantuml` — T2: the pointer of the note top of calculatable_pattern crosses loinc_pattern (I6, I8, I9) because ours puts calculatable left of variant where the oracle has it in the middle: order inside a rank — decision 1365 item (b), docs/spec/graph-layout.md section 20.4 (round 3A)
- `medcomdk/dk-medcom-ref-lm/input/plantuml/fhir-henvisning-logisk-model.puml` — T2: undeclared main direction read left to right where the oracle draws top to bottom, and the wide note GMN45 over nodes and a foreign cluster (I6, I7, I8, I9): direction and order, partial — decision 1365, docs/spec/graph-layout.md section 20.4 (round 3A)

#### R, A, C, I9: the other five files

- `hl7-eu/idea4rc/input/images-source/IDEA4RC_DATAMODEL.plantuml` — T2: four edges through nodes and a label over a node (I8, I9); ours is 286 px wider: the order inside the rank (crossing tie-break), plus an edge control-point margin of 5 in the oracle against 8 in ours — decision 1365, docs/spec/graph-layout.md section 20.6 (round 3B)
- `hl7-eu/idea4rc/input/images-source/IDEA4RC_ModelOverview.plantuml` — T2: two same-rank pairs and three edges through nodes (I8): order inside a rank and the rank-axis edge margin, as IDEA4RC_DATAMODEL — decision 1365, docs/spec/graph-layout.md section 20.6 (round 3B)
- `ansforge/interop-ig-fhir-ePrescription/input/images-source/prescription.plantuml` — T2: canvas area 1.91 against the 0.60 to 1.60 window (width 1495 against 1046): the oracle puts the notes of two cluster members right of the clusters and the first note in the top row; the side of such a note is not derived (R-N3) — decision 1365 item (a), docs/spec/graph-layout.md section 20.4 (round 3A)
- `hl7-eu/gravitate-health/input/images-source/overview.plantuml` — T2: containment added (Data sources > Data sources.documents): a node ours places inside a cluster that the oracle draws outside; cluster layout and member order (C1 not applied, decision 1363 item 1) — decision 1365, docs/spec/graph-layout.md section 20.1 (round 3B)
- `tewhatuora/fhir-sdhr/input/images-source/fhir-sdhr-resource-model.plantuml` — T2: four edge labels over allergyintolerance (I9): the whole arrangement differs from the oracle's (every node elsewhere, 3.2 % wider) — decision 1365, decision 1356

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
  `IHE/pharm-medo/input/images-source/overview-model.plantuml`, and eight files of the IHE pharm-mm repository:
  `IHE/pharm-mm/input/images-source/dm-dispense.plantuml`, `IHE/pharm-mm/input/images-source/dm-prescription.plantuml`,
  `IHE/pharm-mm/input/images-source/dm-prescription-ml.plantuml`, `IHE/pharm-mm/input/images-source/dm-prescription-sl.plantuml`,
  `IHE/pharm-mm/input/images-source/multiline.plantuml`, `IHE/pharm-mm/input/images-source/multiline-singleline.plantuml`,
  `IHE/pharm-mm/input/images-source/multiline-singleline_all.plantuml`, `IHE/pharm-mm/input/images-source/single-line.plantuml`.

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
