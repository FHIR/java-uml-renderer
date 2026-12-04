# 1352 Graph T2 and T1: what the oracle shows, what is pinned, what is not derivable

Date: 2026-12-04. Spec session (oracle run, no library code, no build, comparator and baseline untouched). Follows owner answer
[1348](1348-owner-answers-after-m5.md) and the stalled causes of [1334](1334-note-placement-implementation.md), [1342](1342-t1-remaining-implementation.md),
[1345](1345-round-4-review-fixes.md). Spec: graph-layout.md 19, description.md 15.5, class.md 5. Probes (stored official output, no `ours/`
yet): `testdata/features/common/LAY-32-order-exhaustive-2x2` (96 blocks), `LAY-33-order-random-three-rank` (150), `LAY-34-order-random-wide`
(120), `LAY-35-cluster-rank-grid` (8), `CMP-09-port-label-side-lr` (9), `CMP-20-anonymous-group-names` (3). They are in `common/` because
the layout, class and description suites scan their own folders and treat a missing `ours/` snapshot as a failure; move each to its family with an
approved snapshot when the engine matches.

## How the failing set was measured

The stored run (`org.hl7.fhir.uml.conformance/target/conformance`, read only) was re-compared in a scratch copy of the comparator
(patched to take the direction rule and the I10 floor as options). The scratch copy reproduces 84 graph T2 failures where the scorecard has 92 (it
covers class, description and state, not every object and use-case file); the numbers below are of the copy and are relative. 81 files fail under the
owner rule (declared direction when present, else inferred), 42 of them contain a cluster.

## Ranked causes

| # | Cause | Files (declared rule) | Status | Expected files gained |
|-|-|-|-|-|
| 1 | **Comparator axis for undeclared diagrams** (19.1). 34 failures are "same rank in official, not in ours"; reading an undeclared diagram top to bottom clears 21 of them but fails 13 passing files | 34 (net 11 by the alternative rule) | measured; the comparator is the owner's to settle, not layout | 0 to 11 by a comparator change |
| 2 | **Clusters are laid out as boxes, the oracle ranks globally** (R-C1), the gap above a cluster's rank is 51 not 36 (R-C2), cluster order is creation order (R-C3), a second outside anchor on a cluster is ignored (R-C4) (19.2) | 42 clustered (36 with a rank difference) | R-C1 to R-C4 **pinned** on LAY-35; R-C1 is an architecture change (decision 0500's deviation), R-C2 and R-C3 are small and independent | not estimable from probes: the 42 files carry 8 "same rank", 17 I8, 10 I9, 6 I6, 4 I7, 8 containment, 6 area. Realistic first target: the 8 clustered "same rank" files and the `Slicer` shape; a further 10 to 20 only if R-C1 is built |
| 3 | **Order within a rank** (crossing tie-break) (19.3) | 8 flat files ("same rank" after the axis artifacts) | **partial / stalled**: breadth-first initial order plus an up-first sweep explains 96 of 96 exhaustive 2x2 blocks and about 85 % of random ones, but moves no corpus file | 0 (candidate exceptions, below) |
| 4 | I8 (edge through node) 23, I9 (label over node) 20, I6 6, I7 4, containment 8, area 7, main direction 8 | overlapping sets | **follows from 2 and 3**; no independent rule found; I did not probe them | with 2 |
| 5 | I10 gap floor applied scaled in the comparator (spec 13: the floor is 17 for every `scale`) | 2 to 8 | measured; comparator | 2 to 8 by a comparator change |
| 6 | T1 `using-rules`: anonymous group names `..N`, two ids per group (19.6, CMP-20) | 1 | **pinned** | 1 |
| 7 | T1 HL7Austria `interaction_overview` x 2: ports of a bodied component in a class-mixed diagram (description.md 15.5; label side 19.7) | 2 | **pinned** (the gap of decision 1345, label side now derived for left to right) | 2 (T1) |
| 8 | T1 `smart-trust` x 3: `!include <material/...>` icons; ours errors, the oracle draws | 3 | specified in decision 1349 (WP-5.6), not an exception | 3 |
| 9 | T1 scale-width x 8 (`flow`, `sample`, `order-statuses`, `microbiology-workflow`, `concept-mappings`, `2023genderharmony`, `gfe_coordination`, and `fhir-sdhr-resource-model`, `scale max 340 width`) | 8 | **not derivable** by themselves: each needs the layout width inside a window (decision 1350) | after causes 2 and 3 are done, if at all |

## Findings that change what to build

1. **The comparator is worth more than any single layout cause** (cause 1 and 5): under the owner's rule, 3 files gain; under "declared else top to
   bottom" 24 gain and 13 are lost; with an unscaled I10 floor 2 to 8 more. Recommend the owners re-read what "infer from the link geometry" should do when the geometry is
   ambiguous (wide trees read as left to right) before any layout work is measured against the T2 count.
2. **Cluster ranking is one change with three parts**: build R-C2 (51 gap) and R-C3 (creation order) first; they do not need the rank grid. R-C1 (one grid across
   clusters) is the architectural item and is where the D15 stall rule is most likely to apply.
3. The ordering rule is **not** worth another implementation attempt without new evidence: the probes are explained by it, the corpus is not (decision 1334 saw the same).

## Exception candidates (per file, owner decision 1348; nothing written to `exceptions.md`)

- **Axis artifacts** (cause 1): the 21 files that pass when an undeclared diagram is read top to bottom; no layout change is needed for them.
- **Crossing tie-break** (cause 3), only after a corrected axis, with the official order not derivable: `phrsfm-ig/relationships`,
  `uv-lab-rep-ig/document-overview`, `uv-lab-rep-ig/links-overview`, `idea4rc/IDEA4RC_ModelOverview`, `laboratory/document-overview`,
  `laboratory/links-overview`, `ch-core/ch-core-ext-entry-resource-cross-references`, `digital-health-integration/blood-service-model-en`.
- **Scale-width x 8** (cause 9), after the layout work, per file.

## Not done

I8/I9 rules, the T3-level effects, the order inside a cluster of `LAY-35/f` (two parallel vertical edges reverse the declaration order in both clusters: observed, not
explained), and rank placement of unlinked ports. No object or use-case file was analysed separately.
