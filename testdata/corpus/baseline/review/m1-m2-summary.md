# Gates M1 and M2: failing files and exceptions (2026-12-04)

For the owners' review of gates M1 and M2 (plan section 8), decision 1366, corrected by decision 1368 (families are read per image:
the sequence image of `fhir-henvisning-use-cases-claude`, a description file, counts under M1 and is no exception). Numbers equal
the committed `scorecard.json`. The file lists are in this folder (`m1-failing-t2.txt`, `m2-failing-t1.txt`,
`m2-failing-t2.txt`); the README says how to open them in the viewer. Causes are the ones recorded in the decisions named; "not
reduced" means the spec session could not isolate a rule (D15 stall).

**Accepted exceptions: none.** No sequence, activity, mindmap, JSON, YAML or WBS file has an entry in `../exceptions.md`; the owners
authorised exceptions for graph T2, generated note ids and `%date` only (decision 1348 sections 2 and 7).

| Gate | Type | Files | T0 | T1 | T2 | T3 | Plan gate (T0 / T1 / T2) |
|-|-|-:|-:|-:|-:|-:|-|
| M1 | sequence (761 files + 1 sequence image of a description file) | 762 | 762 | 762 | 743 (97.5 %) | 762 (not rasterised) | 100 % / 99 % / 90 %: met |
| M2 | activity (new) | 42 | 42 | 41 | 25 (59.5 %) | 42 | |
| M2 | mindmap | 91 | 91 | 91 | 91 | 91 | |
| M2 | JSON | 4 | 4 | 4 | 3 | 4 | |
| M2 | YAML, WBS | 1, 1 | all | all | all | all | |
| M2 | **all M2 types** | 139 | 139 (100 %) | 138 (99.3 %) | 121 (87.1 %) | 139 | 100 % / 99 % / 90 %: **T2 not met** |

The plan text counts 785 sequence and 147 M2 files (survey counts); the scored figures above are the files the suites select.
Release bar (plan section 5, rule-based T2 95 %): over all 901 rule-based units 864 (95.9 %); per family activity and JSON are
under it. T3 is not measured: the corpus suites do not rasterise (decision 1368). Whether the bar applies across all rule-based files or per family is still open (decision 1348 section 3).

## M1: sequence, T2 (19 files; no sequence image fails another tier)

Causes from decision 1357 section D (and 1351, `sequence.md` 21.5 to 21.8).

| File | Cause |
|-|-|
| `HL7/cqf-measures/diagrams/data-element-submission.puml` | a note bound to an inner frame inside an outer frame: the outer frame's right edge and the next lane's push are not derived (1357 C) |
| `HL7/cqf-measures/archived/diagrams/data-element-submission.puml` | the same |
| `HL7/imaging-service-request-ig/input/images-source/imaging_service_request_workflow.plantuml` | frame left edge 32 against 23.6 (rule 7, no probe reproduced 32; 1357 C) |
| `HL7/fhir-subscription-backport-ig/input/images-source/payload-comparison.plantuml` | teoz layout (sequence.md 19.12) |
| `IHE/QRPH.CCG/input/images-source/image7.plantuml` | lane gaps off (3 lanes, 143 px); not reduced (1351, 21.8) |
| `IHE/QRPH.CCG/input/images-source/image8.plantuml` | lane gaps off; not reduced |
| `IHE/pharm-supply/input/images-source/usecase-5-diagram1.plantuml` | lane gaps off (18 px); not reduced |
| `vadi2/MRI-Scheduling/input/images-source/workflow-with-moh.plantuml` | lane gaps off (42.4 px); not reduced |
| `IHE/ITI.PIXm/input/images-source/uc_3.plantuml` | canvas width off by 10 px (1357 D); not reduced |
| `HL7/fhir-patient-correction/input/images-source/actor-sequence.plantuml` | lane gap 6.5 px; not reduced |
| `HL7Austria/ELGA-e-Diagnose-R4/input/images-source/write_summary_list_error.plantuml` | lane gap 1.5 px; not reduced |
| `RIVO-Noord/zorgviewer-ig/input/images-source/NutsXzorgviewer.plantuml` | a `note right` beside the last lane of an outer box holding inner boxes widens neither box nor next lane in the oracle (1344 stalled); not reduced |
| `RIVO-Noord/zorgviewer-ig/input/images-source/Security-Design-seq.plantuml` | not reduced (1351) |
| `cqframework/aphl-chronic-ig/docs/surveillance-workflow.puml` | not reduced (1351) |
| `cqframework/aphl-chronic-ig/docs/surveillance-workflow-measure.puml` | not reduced (1351) |
| `IHE/ITI.RESTfulATNA/input/images-source/usecase2-processflow.plantuml` | not reduced (1351) |
| `ehealthsuisse/ch-epr-fhir/input/images-source/3_02_write_tcu.plantuml` | not reduced (1351) |
| `HL7/fhir-cow-ig/input/images-source/ex6-lab-order-flow-with-reference-lab.plantuml` | the comparator reports an element order difference; not reduced (1357 D) |
| `medcomdk/dk-medcom-ref-lm/input/plantuml/fhir-henvisning-use-cases-claude.puml` (image `FHIR_Henvisning_Use_Cases`) | three section titles 5 px off: the plain-theme text offset (1365 T, 1360 spec request 9); its description image passes; listed as a graph T2 exception until decision 1368 |

## M2: activity, JSON (T1 1 file, T2 18 files)

Causes from decisions 1344 ("Stalled"), 1351 ("Do not derive"), 1356 and 1357 (activity.md 19.7: no rule pinned; a global-placement
model or accepted losses, 1357 owner point 3).

| File | Tier | Cause |
|-|-|-|
| `HL7/cgm/input/images-source/flow.plantuml` | T1, T2 | T1: font sizes under `scale N width` follow the natural width, which is outside the window because the activity layout differs (1356, 1364 stalled item 4); T2: nested `if` candidate (1344), canvas height 3.4 % |
| `HL7/davinci-epdx/input/images-source/member-match-consent-decision-flow.plantuml` | T2 | nested `if` (the then-branch rule fits only one inner `if`; 1344); not derived (1351) |
| `HL7/davinci-epdx/input/images-source/pdex/single-member-match-consent-decision-flow.plantuml` | T2 | the same |
| `HL7/fhir-us-ndh/input/images-source/Condition-flow-Patient.plantuml` | T2 | nested `if` (1344); not derived (1351) |
| `HL7Austria/ELGA-e-Medikation-R4/plantuml/UC_eMed_01_01_plancheck.plantuml` | T2 | nested `if` (1344) |
| `nw-gmsa/nw-gmsa.github.com/input/images-source/routing-mdm-t02.plantuml` | T2 | nested `if` after an action: the else lane is 8 further right in the oracle (1344) |
| `nw-gmsa/nw-gmsa.github.com/input/images-source/routing-oru-r01.plantuml` | T2 | nested `if` (1344) |
| `JohnMoehrke/testMermaid/input/images-source/flowchart-debugging.plantuml` | T2 | nested `if` in an `else` branch, and the title under `!theme plain` (5 higher, content 15.8 lower; 1344) |
| `medizininformatik-initiative/kerndatensatzmodul-proms/input/Images/MII-PRO-Terminologie-Entscheidungsbaum.plantuml` | T2 | nested `if` in an `else` branch (1344) |
| `hl7-eu/gravitate-health/input/images-source/3-way-focusing.plantuml` | T2 | three-branch `elseif`: last lane against the else width is not linear (1351), the +10 (1344) |
| `litlfred/smart-trust/input/images-source/dsa_breach.plantuml` | T2 | lanes exact; the start circle and the rows below the chain are not (1344, 1351) |
| `HL7/fhir-patient-correction/input/images-source/workflow-basic.plantuml` | T2 | not derived (1351) |
| `HL7/fhir-subscription-backport-ig/input/images-source/workflow-overview.plantuml` | T2 | not touched (1344); not derived (1351) |
| `ansforge/interop-ig-portabilite/input/images-source/sf-activity-pdlgc-export-archive-portabilite.plantuml` | T2 | not touched (1344); not derived (1351) |
| `tewhatuora/fhir-sdhr/input/images-source/patient-historic-load-activity-diagram.puml` | T2 | not touched (1344); not derived (1351) |
| `tewhatuora/fhir-sdhr/input/images-source/practice-hostoric-load-activity-diagram.puml` | T2 | the same |
| `tewhatuora/fhir-sdhr/input/images-source/push-onboarding-flow.puml` | T2 | the same |
| `HL7/fhir-pacio-adi/input/images-source/structure.plantuml` (JSON) | T2 | nested object placement (first object 45 px lower than ours); `data.md` says it is not fitted (1343, 1351) |

## For the owner

- M1 meets its gate numbers; the 19 T2 files are reviewable with `m1-failing-t2.txt`.
- M2 misses T2 (87.1 % against 90 %) because of activity (25 of 42). The options recorded in 1357 (owner point 3) are a
  global-placement model for activity or accepted losses; neither is decided. No M2 file is an exception today.
- `flow` is the only M2 T1 failure and is one of the seven `scale N width` files the owners asked to be fixed, not excepted.
