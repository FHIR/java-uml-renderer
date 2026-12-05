# 1389 Fit first-rank state detours and close the microbiology width failure

Date 2026-12-04. Implements the passing parts of
[decision 1387](1387-width-fit-spec-round-2.md) from the stored feature and corpus SVGs.
Implementation started at `f1ce9f68` on branch `t3/width-fit-rules-implementation-1`.

## Rules and commits

| Rule | Commits | Result |
|---|---|---|
| O3 and A1 | `1c4eee2f`, reverted by `0ec952f5` | The target-order depth-first walk and forward-first parallel links lost T2 on the ATNA and referral graphs, and T3 on the HDR medication summary. |
| Shared L1 | `eb84a337`, reverted by `dde71fc0` | Midpoint labels with O3 put `SA`, `ARRARF` and `AC` in the expected order. The audit repository sink remained 290 units left of `ARRARF`, so the I3 failure persisted under the inferred LR axis. `orders-model` kept T2 in the combined trial. State midpoint labels from decision 1384 remain in use. |
| N1 | `545c96ac` | Top notes gather before the first noted member in reverse target order. STA-11/a–f and n–o cover note order, including reversed note declarations and unnoted chain members. |
| D2 and detour S2 | `93068ff2` | First-rank flat state edges route outside the column with the measured joint offset, corridor and cubic arms. Hidden transitions and hidden attached-note detours contribute their curve extremum to the width. STA-11/g–k match the stored canvas sizes and joint positions. |
| Attached note numbering | `6c85e2da` | Explicit pseudo state declarations take their numbers with the other declarations. Attached notes take their numbers after transitions and a link note is part of its transition. STA-05/g, STA-10/k and STA-11 cover the observed order. This resolves the seven remaining note-name differences in the microbiology T1 comparison. |
| General S2 | `d1e6700c`, reverted by `065b862f` | The trial fitted the existing route vertices, clipped the resulting spline and checked the sampled path against obstacles. It lost T3 on two class maps. S2 remains in the first-rank state detour corridor. |

## Corpus and targets

| Measure | Before | After |
|---|---:|---:|
| T0 | 1699 | 1699 |
| T1 | 1695 | 1696 |
| T2 | 1655 | 1656 |
| T3 | 1212 | 1212 |
| Graph T2 | 717 of 758 | 718 of 758 |

The only retained file and image tier changes are T1 and T2 gains for
`hl7-eu/laboratory/input/images-source/microbiology-workflow.plantuml` (`microbiology-workflow.svg`).
The comparator reports the same three note intersections in the stored and rendered drawings after the
generated note names align. It reports zero new invariant violations. The T2 exception was removed.
The natural width moved from about 1334.1 to 1329.2, against 1328.4 official. The measured T3 score
moved from 0.625263 to 0.615906. The other 1,679 paired image scores agree. One raster error remains
recorded for the SDHR corpus case.

| Other T1 target | Before | After | Remaining work |
|---|---|---|---|
| `TEHIK-EE/ig-ee-allergy/input/images-source/sample.plantuml` | Fail | Fail | The retained fit width is about 492.7. The general S2 trial gave 530.6 against 546.7 official. |
| `hl7ch/ch-vacd/input/images-source/concept-mappings.plantuml` | Fail | Fail | The retained layout fits below the width cap at unit scale. The stored output needs the two midpoint label slots and their rank's horizontal placement. |
| `tewhatuora/fhir-sdhr/input/images-source/fhir-sdhr-resource-model.plantuml` | Partial exception, failing | Partial exception, failing | R-D1 frame ranking and the separate date-text difference remain. |

### Trial tier differences

Each row names the corpus file and the changed image. O3+L1 is compared with the same baseline as O3.
General S2 is compared with the accepted state changes.

| File | Image | Trial change |
|---|---|---|
| `IHE/ITI.RESTfulATNA/input/images-source/ActorsAndTransactions.plantuml` | `ActorsAndTransactions.svg` | O3 and O3+L1 lost T2. |
| `uzinfocom-org/digital-health-ig/input/images-source/referral-states.plantuml` | `referral-states.svg` | O3 and O3+L1 lost T2. |
| `hl7-eu/hdr/_attic/images-source/MedicationSummary-map.plantuml` | `MedicationSummary-map.svg` | O3 and O3+L1 lost T3 (0.920128 to 0.402206). |
| `HL7/fhir-us-ndh/input/images-source/Evolution.plantuml` | `Evolution.svg` | O3 and O3+L1 gained T3. |
| `ansforge/IG-fhir-medicosocial-transfert-donnees-dui/input/images-source/bloc_periode_scolaire.plantuml` | `bloc_periode_scolaire.svg` | O3 and O3+L1 gained T3. |
| `ansforge/IG-fhir-medicosocial-transfert-donnees-dui/input/images-source/bloc_sejours.plantuml` | `bloc_sejours.svg` | O3 and O3+L1 gained T3. |
| `hl7-eu/idea4rc/input/images-source/Encounter-eu-i4rc_target.plantuml` | `Encounter-eu-i4rc_target.svg` | O3+L1 gained T3. |
| `HL7-cz/ps/input/images-source/PS_Attachements-map.plantuml` | `PS_Attachements-map.svg` | General S2 lost T3 (0.952280 to 0.288750). |
| `HL7-cz/ps/input/images-source/PS_map.plantuml` | `PS_map.svg` | General S2 lost T3 (0.968339 to 0.212187). |
| `ehealthsuisse/ch-epr-fhir/input/images-source/mCSD_actor_diagram.plantuml` | `mCSD_actor_diagram.svg` | General S2 gained T3. |

## Open probes and owner decisions

1. In `sample`, which box or virtual slot fixes the first long-edge lane at x 462.5 and the lower lane
   at x 455.5? Which in-edges determine the end disc at x 359.5? Vary the composite width and the other
   exit separately. This would distinguish a placement rule from the curve fit.
2. In `concept-mappings`, which adjacent-rank lanes set the x 151.755 start of the SCTVC/label rank,
   and which extent sets the left shift and the 4-unit right margin? Test the two opposing links
   independently while preserving the declared node order.
3. For the ordering retry, determine how a singleton sink aligns with its median predecessor's original
   node while its incoming dummy row also reserves the label widths to its right. For class graphs, check
   how the initial-order walk traverses a flat generalisation next to a longer hidden link. For state
   cycles, check when the note's ordering edge is visited.
4. For SDHR, [width-fit.md §21](../spec/width-fit.md#21-frame-ranking-sdhr-r-d1-with-clusters-still-not-derived-d15)
   lists the three unresolved frame-ranking questions. The owners can schedule another spec pass or review
   the stalled failures under D15. The existing T1 and T2 definitions suffice to measure the changes here.

## Validation

Maven 3.9.11, JDK 21.0.6 targeting Java 17, macOS arm64 and Batik 1.19. Final executable inputs were
`065b862f`. Corpus verification used the
main checkout's pinned corpus. Each trial ran all corpus suites, with file and per-image T0–T3
comparisons against the relevant prior run. The updated state snapshots pass their feature suite.
The read-only scorecard merge passes with the stale T2 exception removed. The committed scorecard
and comparator thresholds are unchanged.

The full reactor ran through two failures reproduced before these changes.
`ActivityPlacementTest.everyOtherConstructKeepsTheStructuredLayout` fails on the branch base, and
`LayoutFidelityTest` reports nine invariant differences in CLS-31/b–g on an archived copy of `f1ce9f68`.
CLS-30/b and g retain their existing pending handling. The final run continued after the test failures
to collect every suite and corpus result with
`UML_CORPUS_DIR=… ./mvnw verify -Dmaven.test.failure.ignore=true -Dfidelity.pending`. The read-only
`python3 tools/corpus/merge_scorecards.py` passed on those results. Local evidence is in
`scratch/1204-01/` (`final-full.log`, `final-merge.log`, `final.compare` and the per-run scorecards).
No oracle was run and no reference implementation source was inspected.
