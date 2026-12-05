# 1398 Fix T3 metric review findings

Date 2026-12-05. Follow-up to [decision 1393](1393-t3-canvas-and-colour.md), using the
stored official SVGs.

| Review finding | Resolution |
|---|---|
| Identical pixels could score zero when SVGs painted their backgrounds differently. | Equal-size rasters with identical flattened pixels score 1 in all components. The overlay uses a shared ink mask. |
| An exact ink score of 0.90 could round below the threshold. | Evaluate the harmonic mean from integer counts with one final division. Canvas and colour already use single ratios. Tests cover all three exact boundaries. |
| The documented pass count and historical means were stale. | Update the features index, SVG spec and build count. Amend decision 1393 to show the committed graph mean of 0.62521 and YAML mean of 0.96624, and specify that its repeatability probe ran sequentially in one process. |
| Run-to-run drift could flip a baseline pass. | On comparable hosts, the Java case ratchet and Python case, image and family ratchets allow a measured baseline pass down to 0.899. |
| Colour matches could disappear at the sample cutoff. | Keep the foreground sample cutoff at a sum of absolute RGB channel differences of 24. Match each sample against any actual pixel in the other raster within two pixels on each axis and with a sum of absolute RGB channel differences at most 24. Test local fills, full-canvas paint, recolouring and the spatial limit. |
| Transparent input to the similarity API was treated as black ink. | Composite alpha over white before classifying pixels. |

The ink mask still uses a distance greater than 60 from the resolved background in both
rasters. A small colour change that crosses that cutoff can lower the ink score even when
colour matches. In a probe with a black mark and a separate pale fill, changing `#f0f0f0`
to `#e8e8e8` yields ink 0.47059 and colour 1. Letting arbitrary non-ink pixels satisfy
ink matches would weaken the ink placement check. A softer ink metric needs its own
calibration.

## Raster variation and ratchet

The review observed scores of about 0.8513849 and 0.8514012 for `RelResource2` with fixed
SVGs. The difference is about 0.0000163, close to the 0.0000171 margin on the previous
baseline pass for `push-processflow`. The 0.001 ratchet margin is about 61 times the
observed spread and lowers the comparable-host regression floor from 0.90 to 0.899.
A newly measured pass still requires 0.90. Raster errors and failed T0 still fail the
ratchet for an existing measured pass. Family rows grant the margin to matched baseline
passing images in the same family and type. Raw pass totals and coverage checks still
use the normal threshold.

The corpus stores scores rounded down to four decimal places to reduce small numerical
changes in the committed baseline. Rounding down preserves the side of both the 0.90
pass threshold and the 0.899 regression floor. Java evaluates the calculated score
before writing the quantised value.

The cause of the drift remains unknown. On the baseline host, the fixed
`RelResource2` inputs gave the same SVG and flattened raster SHA-256 values and
the same decision 1393 score of 0.851401185931281. The 416 isolated comparisons
covered direct serial and concurrent Batik calls, one and four raster workers,
the default 256 MiB worker heap and the JVM default heap, and interpreted workers.
A further 200 comparisons interleaved the fixed pair with 249 stored description
pairs per run across two shuffled orders each with one and eight workers. Their
hashes and scores agreed with the isolated probe. These runs leave the reported
suite-level variation unresolved.

## Corpus

The committed baseline is regenerated in this change to record the corrected
metric and quantised scores. Before this change, 1,010 of 1,699 cases passed T3,
including 969 of 1,658 rendered cases. After it, 1,014 of 1,699 cases pass, including
973 of 1,658 rendered cases. Every previous file and image pass is retained.
T0, T1 and T2 remain 1,699, 1,696 and 1,658. The same cases and named images keep
their T0 through T2 results. Both baselines have 1,680 measured image scores and
one raster error, `fhir-sdhr-resource-model.svg`, from unsupported `wavy underline`
decoration.

| Layout family / comparator type | Rendered files | T3 passes before | T3 passes after |
|---|---:|---:|---:|
| **All rendered files** | **1658** | **969** | **973** |
| **Graph** | **758** | **193** | **193** |
| Class and object | 484 | 151 | 151 |
| Description | 248 | 41 | 41 |
| State | 15 | 1 | 1 |
| Legacy activity | 11 | 0 | 0 |
| **Rule-based** | **901** | **777** | **781** |
| Sequence | 762 | 643 | 646 |
| Activity | 42 | 38 | 39 |
| JSON | 4 | 3 | 3 |
| Mindmap | 91 | 91 | 91 |
| WBS | 1 | 1 | 1 |
| YAML | 1 | 1 | 1 |

Row passes are by file. A mixed-family file appears in both family rows and once
in the all-rendered row. The four gains are `read_summary_list`,
`UC_eMed_01_01_plancheck`, `IHE/QRPH.CCG`'s `image7` and `get-before-put`.
`push-processflow` retains its raw pass and is stored as 0.90.

## Validation

Maven 3.9.11 and Microsoft JDK 21.0.6+7-LTS on macOS 27.2.1 aarch64, targeting
Java 17. Batik 1.19 used font fingerprint `52986d89-ec2f-3df5-b6ca-ff160145c691`.
The focused Java run passed 39 tests. Plain `./mvnw verify` passed with 1,067
core, 5 CLI and 107 conformance tests, with 17 core and 12 conformance skips.
The full corpus command passed with the same counts and one skip each in core
and conformance. The Python suite passed 54 tests. The read-only merge passed
before and after baseline approval. Approval required no override. A focused
description and sequence corpus rerun passed all seven tests and reproduced the
quantised image scores and T3 pass flags in both scorecards. The final read-only
merge also passed. Local validation logs and raster hash probes are in
`target/t3-1398/`.
