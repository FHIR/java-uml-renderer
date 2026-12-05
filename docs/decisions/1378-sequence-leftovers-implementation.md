# 1378 Implement the sequence leftover rules

Date 2026-12-04. Implements [decision 1373](1373-sequence-leftovers-spec.md) and [sequence spec §23](../spec/sequence.md).
The reference inputs were the stored feature and corpus SVGs.

## Results

| Scope | T0 | T1 | T2 | T3 |
|-|-|-|-|-|
| Sequence family, 762 corpus files | 762 → 762 | 762 → 762 | 743 → 760 | 752 → 761 |
| All 1699 scored files | 1699 → 1699 | 1692 → 1693 | 1626 → 1643 | 1193 → 1202 |
| Sequence features, 117 case folders | 113 → 113 | 112 → 112 | 88 → 105 | Feature rasterisation disabled |

All 18 round 12 feature folders pass T0 through T2, including the existing `scale` cases. The feature run
scores 1,322 images. Coverage for the 99 earlier case folders holds at 95 / 94 / 87. The combined probe floors are 113 / 112 / 105. The corpus gates
record no tier loss. The only other-family tier change is the T1 gain for `gfe_coordination` from the
previous width-fit merge (decision 1379), included in this baseline approval.

| Corpus files newly passing T2 | Change |
|-|-|
| `3_02_write_tcu`, `workflow-with-moh` | Lane requirements are solved from their own start lanes in lane order. |
| `surveillance-workflow`, `surveillance-workflow-measure`, `usecase2-processflow` | Natural box-note geometry, reversed notes and clearance beside a box. |
| `Security-Design-seq`, `NutsXzorgviewer` | Unbound notes leave boxes untouched. Create rows, activation edges, and the drawable extent of self arrows account for the remaining differences. |
| `usecase-5-diagram1`, `image7` | Delay-only frames leave lane spacing intact. Explicit frame-left notes reserve room relative to the preceding lane. |
| `ex6-lab-order-flow-with-reference-lab`, `actor-sequence`, `write_summary_list_error`, `imaging_service_request_workflow`, `uc_3` | Note whitespace, alignment, padding, shadow footprint, widened heads and canvas geometry. |
| Both `data-element-submission` copies | Exact bound-note extents and the 9 px clearance after the measured frame stack. |
| `image8` | The frame header's width is measured from the first note's left extent. Its multiline divider text is left-aligned within the divider. |

The sequence-family total includes a mixed description/sequence corpus file under `medcomdk/dk-medcom-ref-lm`.
Its sequence image also misses T2 and was outside the 18 pure-sequence files listed in decision 1373.

## Remaining probe

`payload-comparison` passes T0 and T1. The incoming arrows now reproduce the official span lengths, including the
parallel chain and the effect of Padding 2. The outgoing shaft also has the official length of 431.266 px.
All four lifelines still share a 438.734 px translation (`S` is at 92.500 in ours and 531.234 in the stored image).
The shift is uniform after resolving the relative lane constraints. The other corpus files carrying the same
pragma provide no second example with the bare outgoing arrow and this incoming chain.

For the next spec session, vary the bare `S -> : label`, `S ->]`, and a named destination, with and without
the pragma. Measure the first lane and the outgoing tip after removing the incoming chain, the
`ParticipantPadding 30` warning banner, and the bottom note row one at a time. Determine which item reserves
the region to the left of `S` before proposing a lane bound.

## Validation

Maven wrapper 3.9.11, Microsoft OpenJDK 21.0.6 targeting Java 17, macOS aarch64. The focused
`SequenceSuiteTest`, `SequenceParserTest`, and `ReviewFixes1367Test` runs exercised the layout changes.
`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify` ran the full reactor. The only foreign failure was
`LayoutFidelityTest` on three direction assertions for `CLS-30-nested-cluster-rank` in the concurrent
width-fit spec. That run finished at 20:31:45 CST. An opt-in graph sweep stayed skipped. The focused corpus run
against the approved baseline passed at 20:33:04 CST after a retry for Batik raster worker timeouts. The scorecard
merge validated corpus coverage and the per-file and family ratchets before approval. The source for these numbers is the per-suite scorecards under
`org.hl7.fhir.uml.conformance/target/conformance` and the [approved baseline](../../testdata/corpus/baseline/scorecard.json).
