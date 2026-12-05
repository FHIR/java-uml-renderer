# 1388 Complete the remaining sequence geometry rules

Date 2026-12-04. Implements [decision 1386](1386-sequence-json-leftovers-spec.md) and
[sequence spec §24](../spec/sequence.md). The implementation used the stored SVGs and feature cases.

## Changes

- R-DIVBAR sets the bar to `[10, body width - 10]` before furniture positions the body. A divider-led canvas
  needs the label box plus 44 px. The plain theme applies the specified corner radius.
- R-PAR measures each eligible parallel group's reference without that group's ordinary message constraints.
  R-PARCHAIN carries a running lower bound for each target of a reversed chain. The final lane solve uses the
  fixed bounds alongside the existing constraints. Multi-page diagrams include them in the shared lane floor.
- R-BARE reserves space for a labelled bare arrow using the bracket arrow's clearance. A wider body can
  still set the tip position, and an activated sender retains its label offset. An explicit `->?` keeps its
  existing geometry and SVG markers.

## Corpus results

| Scope | T0 | T1 | T2 | T3 |
|-|-|-|-|-|
| Sequence images, grouped by the 762 files that contain them | 762 → 762 | 762 → 762 | 760 → 762 | 761 → 762 |
| All 1699 scored files, measured from the starting revision | 1699 → 1699 | 1695 → 1695 | 1654 → 1656 | 1211 → 1212 |
| Sequence features, 120 case folders | 116 → 116 | 114 → 114 | 105 → 108 | Feature rasterisation disabled |

The sequence tiers changed on these two files.

| Corpus file | Image | New tiers |
|-|-|-|
| `HL7/fhir-subscription-backport-ig/input/images-source/payload-comparison.plantuml` | `payload-comparison.svg` | T2, T3 |
| `medcomdk/dk-medcom-ref-lm/input/plantuml/fhir-henvisning-use-cases-claude.puml` | `FHIR_Henvisning_Use_Cases.svg` | T2 |

The payload comparison lifeline `S` sits at x = 531.234, matching the stored output. All 14 sequence SVGs
from `nuts-foundation/nl-generic-functions-ig` are byte-identical to the starting revision's output.

All 37 images in the three new feature folders pass T2. These 25 images newly pass T2.

- `SEQ-10-outgoing-bare`: `bare`, `bare-dashed`, `bare-teoz`.
- `SEQ-24-divider-theme-plain`: `theme-alt`, `theme-note`, `theme-self`, `theme-two-dividers`, `theme-wide-label`.
- `SEQ-40-parallel-shift`: `fwd-nested`, `fwd-same-target`, `fwd-then-rev`, `rev-four`, `rev-group-labels`,
  `rev-groups-apart`, `rev-groups-differ`, `rev-nested`, `rev-padding`, `rev-prior-row`, `rev-then-fwd`,
  `rev-three-first`, `rev-three-labels`, `rev-three-mid`, `rev-two-groups`, `rev-two-swapped`, `rev-two`.

The existing `bracket.svg` T1 mismatch is in endpoint metadata. Its canvas is 2 px narrower than the
stored image and remains within T2 tolerance. Unthemed corner rounding, the plain label box's 0.158 px
width difference, and unmeasured parallel-row combinations remain outside these changes.

### Other gains already present at the starting revision

These files already gained tiers against the committed scorecard on `88823fe0`. Both validation runs
recorded the same gains.

| Corpus file | Image | New tiers |
|-|-|-|
| `HL7/cgm/input/images-source/flow.plantuml` | `flow.svg` | T1, T2, T3 |
| `HL7/davinci-epdx/input/images-source/member-match-consent-decision-flow.plantuml` | `member-match-consent-decision-flow.svg` | T2, T3 |
| `HL7/davinci-epdx/input/images-source/pdex/single-member-match-consent-decision-flow.plantuml` | `single-member-match-consent-decision-flow.svg` | T2, T3 |
| `HL7/fhir-subscription-backport-ig/input/images-source/workflow-overview.plantuml` | `workflow-overview.svg` | T2, T3 |
| `HL7Austria/ELGA-e-Medikation-R4/plantuml/UC_eMed_01_01_plancheck.plantuml` | `UC_eMed_01_01_plancheck.svg` | T2 |
| `ansforge/interop-ig-portabilite/input/images-source/sf-activity-pdlgc-export-archive-portabilite.plantuml` | `sf-activity-pdlgc-export-archive-portabilite.svg` | T2, T3 |
| `hl7-eu/cancer-common/input/images-source/CancerJourneyData2.plantuml` | `CancerJourneyData2.svg` | T3 |
| `medizininformatik-initiative/kerndatensatzmodul-proms/input/Images/MII-PRO-Terminologie-Entscheidungsbaum.plantuml` | `MII-PRO-Terminologie-Entscheidungsbaum.svg` | T2 |
| `tewhatuora/fhir-sdhr/input/images-source/patient-historic-load-activity-diagram.plantuml` | `patient-historic-load-activity-diagram.svg` | T2, T3 |
| `tewhatuora/fhir-sdhr/input/images-source/practice-historic-load-activity-diagram.plantuml` | `practice-historic-load-activity-diagram.svg` | T2, T3 |
| `tewhatuora/fhir-sdhr/input/images-source/push-onboarding-flow.plantuml` | `push-onboarding-flow.svg` | T2, T3 |

## Validation

Maven 3.9.11, Microsoft OpenJDK 21.0.6 targeting Java 17, macOS aarch64. The comparison uses the
starting revision `88823fe0` and the sequence code through `6acf63aa`. The focused sequence tests
and all 32 suite tests passed. The suite run used `UML_CORPUS_DIR` with
`./mvnw verify -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false` and finished at 21:50:17 CST.
`python3 tools/corpus/merge_scorecards.py` verified coverage and the per-file, per-image and family ratchets.
The scorecards are under `org.hl7.fhir.uml.conformance/target/conformance`.

The unrestricted `UML_CORPUS_DIR=… ./mvnw verify` stopped on
`ActivityPlacementTest.everyOtherConstructKeepsTheStructuredLayout`, which failed with the same assertion
on an archive of `88823fe0`. The committed corpus baseline awaits the orchestrator's approval.
