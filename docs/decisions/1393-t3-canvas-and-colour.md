# 1393 Compare canvas size and colour in T3

Date 2026-12-05. Implemented from `ab3d64a5` using the stored official SVGs. Implements
[owner decision 1392 §2](1392-owner-answers-after-m5-round-3.md) and resolves the appearance
probes in [1391](1391-final-review-fixes-t3.md).

## Measurement

Preview and corpus comparisons use the same metric on their Batik rasters. The pair shares
a scale of at most 1×, with the longest side capped at 1000 pixels. All distances and
neighbourhoods below are in those raster pixels.

- **Ink.** Retain the F-measure from [1371](1371-t3-rasterisation.md), using each raster's
  resolved background from [1391](1391-final-review-fixes-t3.md). An ink pixel differs by more
  than 60 in summed absolute RGB channel distance from its background. Count matches within
  ±2 pixels on both axes.
- **Canvas.** For width and height independently, divide the smaller dimension plus two
  pixels by the larger dimension and cap the result at 1. The canvas score is the lower
  result. The two-pixel allowance absorbs raster rounding and small margins. At the default
  threshold, the larger dimension may exceed the smaller by up to 10% of the larger
  dimension plus two pixels. This measures the two axes before padding, so added blank
  space counts even when the ink still agrees.
- **Colour.** A foreground sample differs from its own background by more than 24 in
  summed absolute RGB channel distance. For each foreground sample in both rasters,
  look for a foreground sample in the other raster within ±2 pixels on both axes and
  RGB distance at most 24. The foreground score is the fraction of samples that match,
  counting both directions together, or 1 when both rasters have no foreground samples.
  The background score is `(255 − largest absolute RGB channel difference) / 255`.
  The colour score is the lower of foreground and background. Comparing foreground
  samples locally detects recolouring that preserves the ink mask and pale fills such
  as `#f0f0f0` on white. It gives antialiased edges some positional and colour tolerance.
  Scoring the background separately lets it affect the result without letting the
  largest, blank part of most diagrams dilute foreground mismatches.

The image score is the minimum of ink, canvas and colour. An image with a score of
0.90 or higher passes the tracked metric. A file passes when all its images pass,
and the same rule applies to the images in each family and type row. Image-free cases still
contribute only to all-case bookkeeping. The per-image diff records the components and the
two actual raster sizes. The scorecard continues to record one scalar, its per-file minimum,
and explicit raster errors. The existing same-host ratchet and human release review apply.

## Corpus

The original corpus run at `ab3d64a5` reproduced every committed tier and T3 image score
and error on the documented host. Both metrics use macOS 27.2.1 aarch64, Microsoft JDK
21.0.6+7-LTS, Batik 1.19 and Java font fingerprint
`52986d89-ec2f-3df5-b6ca-ff160145c691`. The per-SVG raster budget is 10 seconds.

| Layout family / comparator type | Rendered files | T3 passes before | T3 passes after | Mean image score before | Mean image score after |
|-|-:|-:|-:|-:|-:|
| **All rendered files** | **1658** | **1171** | **969** | **0.86672** | **0.81141** |
| **Graph** | **758** | **271** | **193** | **0.70496** | **0.62521** |
| Class and object | 484 | 203 | 151 | 0.74024 | 0.65735 |
| Description | 248 | 66 | 41 | 0.65810 | 0.58477 |
| State | 15 | 2 | 1 | 0.49836 | 0.43347 |
| Legacy activity | 11 | 0 | 0 | 0.49445 | 0.38749 |
| **Rule-based** | **901** | **901** | **777** | **0.99938** | **0.96412** |
| Sequence | 762 | 762 | 643 | 0.99958 | 0.95913 |
| Activity | 42 | 42 | 38 | 0.99655 | 0.97999 |
| JSON | 4 | 4 | 3 | 0.97920 | 0.94974 |
| Mindmap | 91 | 91 | 91 | 1.00000 | 1.00000 |
| WBS | 1 | 1 | 1 | 1.00000 | 1.00000 |
| YAML | 1 | 1 | 1 | 0.98617 | 0.96624 |

Row passes are by file. A mixed-family file appears in both family rows, and all-file
counts include it once. The means use each scored image in the respective row. There
are 1,680 scores and one raster error in both runs. The error is the stored SVG's
unsupported `wavy underline` decoration in `fhir-sdhr-resource-model`. The 41 image-free
cases bring the all-case T3 count from 1,212 to 1,010 of 1,699. T0, T1 and T2 hold at
1,699, 1,696 and 1,658 of 1,699, with every file and named image retaining its results.

This metric revision explains the 202 lost file passes and zero gains. Of the 203 images
that lost their pass, 201 fall below threshold on colour alone and two graph class
images fall below threshold on canvas and colour. By image, the colour-only losses
are 50 graph class/object, 25 description, one state, four rule-based activity,
one JSON and 120 sequence. An affected sequence file contains two such images.
Legacy activity, mindmap, WBS and YAML retain their pass counts.

In `fhir-cow-ig/group-groupedrequests`, the 556 × 95 oracle raster and 556 × 112 renderer
raster yield canvas 0.8661, colour 0.8219 and ink 0.9097. In `FHIR/ig-guidance/sequence`,
both rasters measure 703 × 623. Ink scores 0.9956 and colour scores 0.8500. The local
colour score captures visible differences such as stroke coverage and nearby raster hues,
including differences where the SVGs declare the same stroke colour.

The read-only merge against the previous baseline reported only T3 drops. The
same-host approval uses `merge_scorecards.py --approve --force` for this metric change.
The final passing corpus run was recorded with a second `--approve` and reproduced
all pass counts. Two graph scores differed between the new-metric runs by less than
0.00002 (`forms-vol06-structure-uz.svg` and `RelResource2.svg`). In 12 repeated strict
sequential in-process comparisons per pair using the fixed SVGs from the final run,
each score was exactly repeatable. Both scores stayed below threshold in both corpus
runs. [Decision 1398](1398-t3-metric-review-fixes.md) records the follow-up.

Suggested status wording: T3 measures ink, canvas size and colour for every corpus
image with a raster or explicit raster error. The comparable-host ratchet now tracks
969 of 1,658 rendered files at or above 0.90. Release appearance review uses the gallery.

## Validation

Maven 3.9.11 built for Java 17 on the recorded raster host. The final
`UML_CORPUS_DIR=<fetched corpus> ./mvnw verify` passed in 2m24s, with 1,067 core,
5 CLI and 98 conformance tests and two skips in total. The read-only merge passed
the union, coverage and ratchet checks. Plain `./mvnw verify` passed in 1m48s with
the same test totals and 17 core, zero CLI and 12 conformance skips. Conformance
had 93 tests at `ab3d64a5`, seven above the count in AGENTS.md before these five
new tests. The Python merge-tool suite passed all 51 tests. Local logs and the
score analysis are in `target/t3-1393/`.

## Files

`Raster.java` implements the three comparisons, `CaseComparator.java` reports the scores
and measured dimensions in both raster modes, and `RasterTest.java` covers the metric
and tolerance boundaries. `ComparatorTest.java` verifies the measured result and dimensions.
The conformance specification in [plan §5](../plan.md#5-what-match-means)
and [§7.3](../plan.md#73-comparator) describes the comparison. The committed union scorecard
is regenerated on the same host for the new definition.
