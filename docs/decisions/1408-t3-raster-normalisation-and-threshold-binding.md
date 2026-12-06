# 1408 Limit T3 break removal and bind the run threshold

Date 2026-12-05. Follow-up to [decision 1404](1404-t3-ratchet-parity-and-drift-band.md).

## Raster normalisation

Apply the workaround in memory before Batik renders either side. For an SVG
`text` element with a `textLength` attribute, remove U+200B from its trailing
sequence of break characters and XML whitespace. Keep the whitespace itself.
Text, CDATA and comments can split that sequence. The walk follows SVG
`tspan`, `a` and `textPath` children and keeps their elements and styling in
place. Plain labels with multiple text nodes or CDATA become a single text
node. Mid-label breaks and labels without `textLength` keep their characters.

Skip the workaround for the whole SVG if it declares an SVG font, font
face, glyph, missing glyph, alternate glyph or alternate glyph definition,
or has inline SVG stylesheet text containing `@font-face` (case-insensitive).
A custom font can make U+200B visible. The raster fixture with two different
embedded U+200B glyph paths must still show a difference.

## Threshold binding

The run scorecard carries the threshold used by the comparator. Java requires
a finite JSON number at `tolerances.t3Pass` when reading a scorecard. The run
and baseline thresholds must match before Java compares any flags. An explicit
comparison threshold must also match the run, and a writer cannot relabel the
run with different tolerances. Java and the Python merge exercise shared
fixtures for matching, different, missing and non-numeric thresholds.

## Trace evidence

Decision 1404's traced full-suite replay saw scores of 0.9047 and 0.9077 for
`UC_eMed_04_01_a_fehler` with byte-identical inputs across runs. The official
raster hash, canvas dimensions and backgrounds matched. All 2,380 changed
pixels in our raster were in two plain Arial labels ending in U+200B, both with
`textLength` set. Isolated worker replays, including concurrent JVMs and
varied warm-up histories, and six traced sequence-only replays were stable.
The first normalisation reproduced 0.9077 on two full corpus runs. The
other stable change, from 0.8665 to 0.8666 for `UC_eMed_04_01_a_normal`, was
recorded in the baseline by decision 1404.

## Drift band amendment

**Amended by [1422](1422-t3-near-miss-band.md):** the 0.005 band was narrowed to one stored decimal
(0.0001 at 0.90), and the raster worker now pins its default locale; then replaced by
[1428](1428-t3-near-miss-band-0001.md): a fixed 0.001.

The 0.0030 drift stayed above 0.90 and the raster normalisation resolved it
in the observed case. Keep the 0.005 band because the Batik or AWT layout state
that caused the switch remains unidentified and similar drift may affect other
text. The floor for a below-threshold result is still the greater of 0.895 and
the stored score minus 0.005. A genuine regression of up to 0.005 on any of the
19 baseline images with scores in [0.900, 0.905) can therefore fall below 0.90
without the suite ratchet flagging it. The merge reports it as
`RETAINED-NEAR-MISS`, and the raw result remains a failure. Approving that
result requires the explicit `--retire-near-miss` key from the report.

## Validation

Validation on 2026-12-05 used Maven 3.9.11, Microsoft JDK 21.0.6 targeting
Java 17, Batik 1.19, Python 3.14.3 and macOS 27.2.1 aarch64. Both focused
`ScorecardAndCliTest,RasterTest` runs passed all 39 tests. Plain
`./mvnw verify` and a second run with `UML_CORPUS_DIR` set to the main
checkout's corpus passed with 1,122 core, six CLI and 124 conformance
tests. The plain run skipped 17 core and 12 conformance tests. The
corpus run skipped one in each of those modules.

The read-only `python3 tools/corpus/merge_scorecards.py` run passed with
the same raster host as the committed baseline and no retained near-misses.
The merge's unit suite passed 62 tests. Every tier flag and all 1,680
measured T3 image scores reproduced at four decimals. The single raster
failure reproduced too. T3 passed for 1,014 of 1,699 cases, 973 of 1,658
rendered files and 995 of 1,681 images. The committed baseline stayed intact.
