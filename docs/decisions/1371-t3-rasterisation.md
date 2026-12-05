# 1371 Measure corpus T3 with test-only Batik

Date 2026-12-04. Implementation session using stored official SVGs and existing fixtures.

[Decision 1391](1391-final-review-fixes-t3.md) amends canvas paint, worker lifetime and baseline
comparison. The corpus results below record the original T3 rollout.

## Decision

[Owner decision 1370](1370-owner-answers-after-m5-round-2.md) puts Batik 1.19 and its PNG codec on the
conformance test classpath. Maven dependency trees show only JUnit dependencies in core and only core
and JUnit in the renderer CLI. The reactor's enforcer checks passed. The dependency versions and
licences are listed in [Third-party notices](../../THIRD-PARTY-NOTICES.md).

The comparator CLI now launches from the conformance test classpath with the same options, exit codes
and diagnostic picture behavior. The corpus suites use the original SVGs on both sides. They record
the affected side when Batik rejects CSS, fails to decode an image or exceeds the image budget.
The diagnostic CLI's existing workarounds remain available. Its launch command is in
[decision 0002](0002-comparator-design.md#running).

## Measurement and ratchet

Use the T3 ink F-measure and inclusive 0.90 threshold. Compute one scale for the SVG pair, at most
1× and capped at 1000 px on the longest side. Compare the top-left-aligned rasters at that scale.
The rasteriser composites each SVG against the solid outer SVG CSS background or a white matte.
A solid leading rectangle that covers the canvas supplies the reference colour for that side.
A pixel counts as ink when the sum of absolute RGB differences from that reference exceeds 60.
Precision and recall count matches within a two-pixel square neighbourhood. Their harmonic mean
gives the similarity.

The measure tracks ink placement. Identical ink masks can score 1 when a canvas gains blank
space or the ink changes colour. A very pale fill can sit below the RGB-distance threshold.
[Decision 1391](1391-final-review-fixes-t3.md) records the probes and the owner question on adding
canvas-size or colour checks.

The corpus suites compare four files concurrently and give each SVG ten seconds after a worker
accepts it. A timed-out subprocess is killed and reaped before its slot is reused. Affected images
are retried once, serially after the parallel pass. Persistent failures remain explicit
`raster-error` outcomes. Corpus rasterisation permits document-local references and inline data
images. The host metadata includes the operating system, architecture, JDK, Java font-family
fingerprint, Batik version and image time budget.

The scorecard retains full score precision, the case minimum over scored images, and each result
for multi-image cases. A raster failure has a side and reason. A case with one failing image
fails T3. Error-only cases retain the cumulative tier bookkeeping and contribute no appearance
measurement. The union checks image coverage, outcome consistency and matching host metadata
across suites. It ratchets T3 passes by case, named image and family and type row on a matching
raster host. Cross-host T3 differences are reported as non-comparable and require explicit
authorisation to approve. M1 and M2 have T3 failure lists, and the M3 and M4 samples use the
measured results when drawing their passing and failing strata.

## Measured baseline

The reactor with the corpus ran in **1 min 54 s**, including 20 s in conformance. The raster host
was macOS 27.2.1 on aarch64 with JDK 21.0.6+7-LTS. The union and ratchet passed before and after
approval. T0, T1 and T2 held at **1,699**, **1,692** and **1,620** of 1,699 respectively.

**1,148 of 1,658 rendered files passed T3 (69.24%).** Before this decision all 1,658 were
unmeasured. The all-case scorecard has 1,189 T3 passes because it also includes 41 matching
error-only cases. Of the 510 failing rendered files, 509 scored below threshold and one
failed rasterisation. A mixed description and sequence file counts in both corresponding rows.
There are 1,681 images across the rendered files.

| Family or comparator type | T3 pass | Rendered files |
|-|-:|-:|
| **Graph** | **272** | **758** |
| Class and object | 203 | 484 |
| Description | 67 | 248 |
| State | 2 | 15 |
| Legacy activity | 0 | 11 |
| **Rule-based** | **877** | **901** |
| Sequence | 752 | 762 |
| Activity | 28 | 42 |
| JSON | 4 | 4 |
| Mindmap | 91 | 91 |
| WBS | 1 | 1 |
| YAML | 1 | 1 |

Using the source survey classification, which assigns one type per file, the pass counts are
class 138/354, object 49/79, component 75/248, use case 3/27, state 2/14, legacy activity 0/8,
sequence 740/760, new activity 32/47, JSON/YAML 5/5, mindmap 91/91, WBS 1/1 and unknown 12/24.

| Image similarity | Images |
|-|-:|
| Below 0.25 | 32 |
| 0.25 to below 0.50 | 184 |
| 0.50 to below 0.75 | 165 |
| 0.75 to below 0.90 | 128 |
| 0.90 to below 0.99 | 143 |
| 0.99 to below 1.00 | 202 |
| Exactly 1.00 | 826 |
| Raster error | 1 |

The 1,680 scored images ranged from 0.09188 to 1.00, with median 0.99999 and mean 0.86170.

## Failure groups and review

- **Graph placement and routing.** 485 graph images scored below 0.90. Of those, 445 met the T2
  invariants. Disagreement is broadest in legacy activity and state. The two Czech
  `imgReportAttach-map` variants score about 0.092. In the Czech-language variant the canvases differ
  from 593 × 206 to 416 × 228 while T1 and T2 pass. The three Smart Trust PNG icon cases score
  0.6741, 0.5474 and 0.3781. Both sides rasterised in all three. In `aggregation`, two icons
  move horizontally from x=360 to x=324 despite identical 52 px icon widths.
- **Rule-based placement.** All ten sequence T3 failures already fail T2. Nine have canvas-width
  errors over 2%. `payload-comparison` is 49.1% narrower with much of the ink shifted and scores
  0.1487. Thirteen of the fourteen new activity failures already fail T2, with narrower
  member-match flows and displaced labels and lanes among the observed differences.
- **Unsupported SVG.** The sole raster error is `fhir-sdhr-resource-model`. Both SVGs use
  `text-decoration="wavy underline"`, which Batik rejects. It is one failed pair and one
  oracle-side failure. There were zero recorded PNG decode failures and zero timeouts.
- **Fonts.** Seven of 509 below-threshold image pairs differ in the set of directly declared font
  names after lowercasing. Four differ only in quoting a single name. Two use generic `monospace`
  versus `monospaced`, and one quotes a whole Helvetica/Arial fallback list on one side. These
  cases also have layout differences. The run did not isolate a cause solely due to font choice,
  and installed-font effects were not measured across hosts.

Owner review remains the human appearance gate. Future rebaselines across font environments can
use the recorded raster host and font fingerprint when investigating a drop. The remaining
appearance failures stay visible at the existing threshold.
