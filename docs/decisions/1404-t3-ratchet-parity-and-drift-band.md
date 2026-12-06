# 1404 Align the T3 ratchets and widen the drift band

Date 2026-12-05. Follow-up to [decision 1403](1403-t3-ratchet-semantics.md).

## Ratchet parity

Java reads the saved T3 pass threshold and rejects a comparison when the
run threshold differs, matching the Python merge. A CLI run at 0.85
therefore cannot use its raw pass flag to retain a pass recorded at 0.90.

Java and Python treat a legacy record with `images: 1` as a singleton,
including when its name is missing. They can then protect the image
paired by position when either inventory is a singleton and the other
contains multiple images. Regressions from this fallback explicitly say
the images were matched by position. Named matches still use names.

## Drift band

**Amended by [1422](1422-t3-near-miss-band.md):** the band is now one unit in the last stored decimal
place (0.0001 at 0.90), set from repeated corpus runs; then replaced by
[1428](1428-t3-near-miss-band-0001.md): a fixed 0.001.

At the corpus threshold of 0.90, a below-threshold measurement retains
an existing pass if it reaches the greater of 0.895 and the stored
score minus 0.005. For a legacy pass without a valid stored score, the
floor is 0.895. The band covers possible drift in other text while the
underlying layout state remains unidentified (decision 1408).
A new pass still needs 0.90. A retained near-miss is a raw failure and
approving it still requires an explicit
`--retire-near-miss` for each reported key under decision 1403.

Nineteen passing baseline images have scores in [0.9000, 0.9050), where
a decline of at most 0.0050 could create a retained near-miss. Ten of
these are below 0.9030, where a drop of 0.0030 could cross the pass
threshold. The repository distinguishes the two
`usecase1-processflow.svg` images.

| Stored T3 | Image |
| ---: | --- |
| 0.9000 | `push-processflow.svg` |
| 0.9004 | `get-before-put.svg` |
| 0.9005 | `UC_eMed_01_01_plancheck.svg` |
| 0.9006 | `read_summary_list.svg` |
| 0.9008 | `wf-full.svg` |
| 0.9024 | `bloc_autorisations_administratives.svg` |
| 0.9025 | `hsCharacteristics-bestpractice.svg` |
| 0.9026 | `dir-org-specific-endpoint-self.svg` |
| 0.9027 | `referral-sequence.svg` |
| 0.9029 | `model_profile.svg` |
| 0.9031 | `usecase1-processflow.svg` (IHE/ITI.Finance) |
| 0.9033 | `ProductSubmissionDocumentLogicalModel.svg` |
| 0.9034 | `Query-Information-flow.svg` |
| 0.9041 | `UC_eMed_04_01_c.svg` |
| 0.9042 | `volume-2-radxx-interaction-diagram.svg` |
| 0.9043 | `RelPractitionerRole.svg` |
| 0.9043 | `usecase1-processflow.svg` (IHE/ITI.RESTfulATNA) |
| 0.9046 | `actors.svg` |
| 0.9047 | `ConceptualModel.svg` |

## Raster drift

The two full corpus runs before raster normalization scored
`UC_eMed_04_01_a_fehler` at 0.9047 and 0.9077, respectively. Both sides
had byte-identical SVG inputs, and the raster dimensions and resolved
backgrounds matched.

An isolated worker replay used the production worker protocol, the
same 256 MiB heap limit and fixed SVG inputs. The flattened raster
hashes matched from cold start through 400 intervening rasters in one
JVM, and across eight concurrent JVMs with different warm-up orders.
Moving the first use until after the warm-up also matched, including
with compilation disabled, first-tier compilation only, and the
Java2D Marlin thread-local cache disabled. Six traced sequence-corpus
replays requested the pair at different points in the workers' request
histories. They produced identical flattened rasters and all scored
0.9077 to four decimals.

A traced replay of the full conformance suite order captured both
variants. The official raster hash was identical. On our side, all
2,380 changed pixels fell in the two visible labels whose
`textLength` run ends in U+200B (zero-width space). A short replay
with each SVG first in its own worker was stable, so splitting the
pair across workers alone was insufficient to explain the switch.
The underlying Batik or AWT state that selects the glyph layout
remains unidentified.

The T3 transcoder removes trailing U+200B from plain SVG text runs
with `textLength` before Batik lays out the glyphs. The discarded
characters are trailing break opportunities. This applies to both
sides and only to their in-memory raster documents.

## Validation

Validation used Maven 3.9.11, Microsoft JDK 21.0.6 targeting Java 17,
Batik 1.19, Python 3.14.3 and macOS 27.2.1 aarch64. The focused Java
run passed 34 tests and the Python merge suite passed 62 tests. Plain
`./mvnw verify` passed with 1,102 core tests (17 skipped), five CLI
tests, and 118 conformance tests (12 skipped).
The trailing-space regression fixture produced a similarity of 0.3655
with the previous transcoder and 1.0000 with the normalization.

Both full corpus builds and both read-only merges passed. Each corpus
build ran the same test counts, with one skip each in core and
conformance. Both corpus runs reproduced every tier flag and recorded
1,699 T0, 1,696 T1, 1,658 T2 and 1,014 T3 passing cases out of 1,699.
T3 also passed for 973 of 1,658 rendered files and 995 of 1,681 images.
One image reported the same raster failure in both runs.

The two normalized runs matched at four decimals for all 1,680
measured images, including 0.9077 for `UC_eMed_04_01_a_fehler`. The
single stable change from the committed baseline was
`UC_eMed_04_01_a_normal`, which moved from 0.8665 to 0.8666 after
both sides discarded the trailing break opportunity. The baseline
records that measured score.

[Decision 1408](1408-t3-raster-normalisation-and-threshold-binding.md#trace-evidence)
records the trace evidence and its relationship to the drift band.
