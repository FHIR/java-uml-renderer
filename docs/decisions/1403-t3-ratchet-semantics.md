# 1403 Ratchet on T3 passes and corroborate the raster background

Date 2026-12-05. Follow-up to [decision 1399](1399-t3-ratchet-and-background-fixes.md).

## T3 pass retention

The band below was amended by [decision 1404](1404-t3-ratchet-parity-and-drift-band.md)
and its rationale by [decision 1408](1408-t3-raster-normalisation-and-threshold-binding.md).

On comparable hosts a raw pass at or above 0.90 retains a baseline pass. A lower
score retains it only if the score reaches the greater of 0.899 and the stored
baseline score minus 0.001. With an older pass that has no score, use 0.899.
A raster error, skipped raster or T0 failure cannot claim this tolerance. The
scorecard and reports keep the raw pass flags and scores.

Both Java and the Python merge check a passing file and its matched images.
The file check uses the stored minimum and requires measured outcomes for every
image to retain a below-threshold result. The image check uses each matched
image's stored score and also runs inside files that already fail T3. Both match
by name when both inventories have names and use ordinal positions for legacy
unnamed inventories. The merge additionally checks the image inventory and
family totals. A retained image near-miss contributes to the family ratchet if
the image stays in the same family and diagram type.

An ordinary approval can update the diagnostic score of a pass, including a
series of decreases above 0.90. The latest stored score classifies a later
near-miss. Ordinary approval still requires the raw pass at every step.
For example, a direct change from 0.9900 to 0.8991 fails the ratchet. After
approving a raw pass at 0.9001, 0.8991 is a retained near-miss and still needs an
explicit override to record the loss. The same rule protects an individual image
in a failing file.

## Approving a retained near-miss

Supply `--approve --retire-near-miss KEY` for every key printed as
`RETAINED-NEAR-MISS` in that run. Use the corpus path for a file and the printed
`path#image` form for an image. The flag can be repeated. The merge rejects keys
absent from the current near-miss report and rejects approvals that omit any
reported key. The committed baseline keeps an append-only `retiredNearMisses`
list of the keys and old and new scores in report order. This records each
retirement without a timestamp. Use `--force` to override ordinary ratchet
drops. A run with both kinds of loss requires both overrides. T3 on a different
raster host is non-comparable. Approval with `--allow-t3-host-change` replaces
those T3 results without per-key retirement, with T0 through T2 and coverage
still checked.

## Shared background inference

A shared colour must equal one of the two independently resolved backgrounds
and have a strict majority of the opaque RGB pixels on both borders and
inside both borders. The interior excludes the outermost row and column on
each side. This preserves the tiled-fill case and keeps a shared one-pixel
frame from replacing two different canvas colours. A noisy border without a
shared majority still uses the independent background estimates.

## Validation

On the corpus, T3 stayed at 1,014 of 1,699 cases, 973 of 1,658 rendered files
and 995 of 1,681 images. Every T0 through T2 case flag and every T3 case and
image flag reproduced. The first full run again measured
`UC_eMed_04_01_a_fehler` at 0.9047 instead of the stored 0.9077. Both scores
pass T3. A focused sequence rerun restored 0.9077, and all 1,680 measured
image scores and the one raster error then matched the baseline. The baseline
was left intact. The cause of the run-to-run drift remains open.

Against the prior raster implementation, the review fixtures reproduced a score
of 1.0000 for different backgrounds with a shared frame and a score of zero for
the one-pixel difference. The guarded comparison gives 0.8118 and 0.9725,
respectively. The noisy-border score stayed at 0.0349 and the tiled-fill tests
passed.

Validation passed with Maven 3.9.11, Microsoft JDK 21.0.6 targeting Java 17,
Batik 1.19, Python 3.14.3 and macOS 27.2.1 aarch64. The focused Java run passed
31 tests and the merge tests passed 60. The plain and corpus Maven runs each
reported 1,102 core, five CLI and 115 conformance tests. The plain run had
17 core and 12 conformance skips. The corpus run had one skip in each of those
modules. The read-only merge passed after both the full corpus run and the
focused sequence rerun. Local validation logs are in `target/t3-1403/`.
