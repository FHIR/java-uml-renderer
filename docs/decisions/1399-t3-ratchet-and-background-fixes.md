# 1399 Protect T3 baseline passes and reconcile raster backgrounds

Date 2026-12-05. Follow-up to [decision 1398](1398-t3-metric-review-fixes.md).

## T3 ratchet and approval

On comparable hosts, a measured baseline pass is retained when the new score reaches
the greater of 0.899 and the stored baseline score minus 0.001. Java checks a file
against its baseline minimum and requires every image to meet that floor. The Python
merge also tests each matched image against its own baseline score, and credits a
retained near-miss in family rows only for the same family and diagram type. Legacy
passes without a stored score use the threshold minus 0.001 if the new score falls
below the raw pass threshold. Image-free cases continue to use their recorded pass flags.

The scorecard stores scores rounded down to four decimal places. The stored 0.9000
for `push-processflow` retains its pass down to 0.8990 for ratchet purposes, while a
drop from 0.9900 to 0.8995 is a regression. Raw T3 still requires 0.90. The merge
reports retained raw failures as `RETAINED-NEAR-MISS` with the file or image and its old
and new scores. Ordinary `--approve` refuses to overwrite any such pass. Explicit
`--approve --force` records the raw failure and retires that pass's protection for the
next run. The host-change flag remains a separate approval requirement.

## Shared raster background

Canvas paint can appear as a full-canvas rectangle, CSS background or several shapes.
The latter can escape SVG background detection and make identical paint produce
different ink masks even when the rasters differ by only one pixel. When the resolved
backgrounds differ, count the exact flattened RGB colours along each raster border,
including each corner once. If one colour occupies more than half of each border,
use it as the shared background for the ink masks and the colour comparison. The
strict majority makes the result deterministic in either input order. If the borders
provide no shared majority, use the original background estimates. Actual canvas
recolouring still contributes to the colour score in that case.

Decision 1398 now states explicitly that the colour sample cutoff and match tolerance
of 24 refer to the sum of absolute RGB channel differences. A blank raster compared
with one stray ink pixel still scores zero because ink precision is zero. This case
is outside the scope of the background fix. The cause of the previously observed
run-to-run raster drift remains open.

## Corpus and validation

The successful full corpus run reproduced all 1,680 stored image scores and the
one stored raster error. The resolved background colours agreed in all scored
pairs. The existing baseline therefore still matches, with 1,014 of 1,699 cases,
973 of 1,658 rendered files and 995 images passing T3. Every file and named image
retained its T3 pass. T0 through T2 also reproduced their existing results.

The first full corpus run flagged `UC_eMed_04_01_a_fehler` because its stored score
moved from 0.9077 to 0.9047, still a raw pass. The focused sequence rerun and the
second full corpus run both reproduced 0.9077. The observation leaves the underlying
drift unresolved.

Validation used Maven 3.9.11, Microsoft JDK 21.0.6+7-LTS targeting Java 17, Batik 1.19,
macOS 27.2.1 aarch64 and the baseline font fingerprint
`52986d89-ec2f-3df5-b6ca-ff160145c691`. The focused Java run passed 26 tests and the
Python merge tests passed 57. Plain `./mvnw verify` passed with 1,082 core, five CLI
and 109 conformance tests, including 17 core and 12 conformance skips. The successful
full corpus run had one skip each in core and conformance. The read-only merge and
an independent comparison of raw flags and named-image scores both passed. Local
validation logs are in `target/t3-1399/`.
