# 1422 Narrow the T3 near-miss band to one stored decimal

**Replaced by [1428](1428-t3-near-miss-band-0001.md):** owner decision 1427 item 13 widened the band to a fixed
0.001. The evidence, the locale pin and the review fixes below still hold.

Date: 2026-12-05. This implements item 7 of [1414](1414-owner-answers-after-m7.md) (question 7 of
[1409](1409-m7-hardening-round-status.md#owner-decisions-needed)). It amends the band of
[1404](1404-t3-ratchet-parity-and-drift-band.md) and [1408](1408-t3-raster-normalisation-and-threshold-binding.md).
The ratchet semantics of [1399](1399-t3-ratchet-and-background-fixes.md) and
[1403](1403-t3-ratchet-semantics.md) are unchanged: a raw pass keeps a pass, a retained near-miss is reported as
`RETAINED-NEAR-MISS`, stays a raw failure, and approving it needs `--retire-near-miss KEY`.

## Before

A baseline T3 pass was kept by a below-threshold score down to max(0.895, stored score − 0.005). 1404 widened the
band from 0.001 to 0.005 after one drift: `UC_eMed_04_01_a_fehler` scored 0.9047 in some full runs and 0.9077 in
others, with byte-identical SVGs. 1404 traced it to two Arial labels whose `textLength` run ends in U+200B, and the
transcoder now removes trailing U+200B before Batik lays out text (1408). That fixed the observed case. 1408 kept the
0.005 band because the Batik or AWT state that switched the glyph layout was never identified. The cost of the band:
a genuine regression of up to 0.005 on any of the 19 baseline images stored in [0.9000, 0.9050) could fall below 0.90
without failing the suite ratchet.

## Evidence

Nine full corpus runs of this pass and the orchestrator's stored bundle (`UML_CORPUS_DIR=<corpus> ./mvnw verify`,
all ten corpus suites, 1,722 image records, 1,680 scored images, one raster error) on the documented host: macOS 27.2.1 aarch64, Batik 1.19, the same fonts.
Each run was made from a clean copy of the tree, read-only on the corpus. Scores are compared as stored, rounded down
to four decimals: that is the precision the ratchet sees, and the per-image diff files carry no more. "Bytes" is
`compare_hosts.py` between our SVG digests of the run and of run 1.

| Run | JVM environment | T3 records differing from run 1 | Largest change | Pass flips | Our SVGs |
|-|-|-:|-:|-:|-|
| bundle | the stored run (JDK 21.0.6, default) | 0 | – | 0 | – |
| 1 | JDK 21.0.6, default (en-US, local time zone, tiered JIT) | – | – | – | – |
| 2 | Turkish locale, `Pacific/Chatham`, C1 only | 10 | 0.0005 | 0 | identical (1,681) |
| locale | Turkish locale only | 10 (the same as run 2, same values) | 0.0005 | 0 | identical |
| tz | `-Duser.timezone=Pacific/Chatham` only | 0 | – | 0 | identical |
| c1 | `-XX:TieredStopAtLevel=1` only | 0 | – | 0 | identical |
| default2 | default again | 0 | – | 0 | identical |
| 3 | JDK 17.0.5 (same vendor), default | 62 | 0.0015 | 0 | identical (same host id) |
| fixed | this change, default | 0 | – | 0 | identical |
| fixed-tr | this change, Turkish locale | 0 | – | 0 | identical |

Run 1, the bundle and default2 also equal the committed baseline in every T3 record. The ten records the Turkish
locale moved (by −0.0004 to +0.0005): `HL7-cz/hdr/.../composition-cs`, the two ELGA `interaction_overview` files,
`UC_eMed_04_01_a_normal`, `UC_eMed_05_01_a`, `UC_eMed_05_01_b`, and four `nuts-foundation/nl-generic-functions-ig`
authorization diagrams. All contain italic Arial labels.

**The locale dependence is explained and fixed.** Our SVGs were byte-identical, so the change was in rasterisation.
The raster workers are separate JVMs that inherit the environment, including `JAVA_TOOL_OPTIONS`. A new test
(`RasterTest.theWorkerRastersAlikeWhateverTheDefaultLocaleOfItsJvm`) rasterises italic and upright Arial,
Helvetica and sans-serif labels in a default worker and in one started with `-Duser.language=tr -Duser.country=TR`
ahead of its own options, as `JAVA_TOOL_OPTIONS` would be. Before the fix 5,950 of 99,200 pixels differed. The worker
command (`RasterWorkers.javaCommand`) now pins `-Duser.language=en -Duser.country=US` with empty variant and script,
the documented host's default locale, so the baseline's scores are unchanged; command-line options override
`JAVA_TOOL_OPTIONS`. With the fix the test finds no differing pixel, and the Turkish-locale corpus run (fixed-tr) equals run 1 in every
T3 record. Which Batik or AWT code reads the locale was not traced further; the pin removes the input. The read-only
`merge_scorecards.py` of this change passed on both fixed runs (exit 0, no `RETAINED-NEAR-MISS`, `NON-COMPARABLE` or
`FAIL` line; T3 1,014 of 1,699), and so did each run's own per-suite Java ratchet.

**The distribution near the threshold** (committed baseline, scored images):

| Range | Images | Status |
|-|-:|-|
| [0.8950, 0.9000) | 15 | raw failures, nearest 0.8996 |
| [0.9000, 0.9001) | 1 | `push-processflow.svg` at 0.9000 |
| [0.9000, 0.9010) | 5 | |
| [0.9000, 0.9030) | 10 | |
| [0.9000, 0.9050) | 19 | the 19 images of 1404's table, unchanged |

## Decision

- **The band is one unit in the last stored decimal place**: 0.0001 at the corpus threshold of 0.90. A
  below-threshold score keeps a baseline pass when it reaches the stored score (or the threshold, for a legacy pass
  without one) minus that unit. In practice only a pass stored at exactly 0.9000 can be kept, at 0.8999; a pass
  stored at 0.9001 or higher keeps no below-threshold score. Scores are stored rounded down, so a last-bit difference
  in a score that sits on a stored decimal can move it down by one unit; the band absorbs exactly that and nothing
  else. The evidence above supports no wider band: in the documented configuration every stored score repeated
  exactly, and the one environment input that moved scores is now pinned.
- **Bound to the threshold as before.** The unit follows the scorecard's stored precision, four decimals or the
  threshold's own if it has more (`Scorecard.t3Band`, `merge_scorecards.t3_band`), and the stored-score anchor and
  the threshold check of 1404 and 1408 are unchanged. Java and Python share a fixture,
  `org.hl7.fhir.uml.conformance/src/test/resources/t3-near-miss-band.json`, of retained and dropped cases at the 0.90,
  0.85 and 0.90005 thresholds.
- **Other hosts need no wider band here.** T3 is compared only on the same raster host (1391): OS and version,
  architecture, JDK version, Batik version and font families. Run 3 shows why: a JDK update with identical SVGs moved
  62 scores by up to 0.0015, and the ratchet reports such a run as `NON-COMPARABLE` instead of applying any band.
  Linux and Windows runs ratchet against their own `hosts/<id>.json` (1397), so the main host's band does not have to
  cover cross-host variance. If a per-host run shows run-to-run variance of its own, that run's evidence reopens the
  band for that host.
- **What this costs and gains.** A drift like 1404's, if an unidentified cause ever returned, would now fail the
  suite ratchet and the merge (`dropped T3`) instead of being reported as a retained near-miss: loud, rerunnable,
  and approvable only with `--force` and a reason. In exchange a genuine regression of more than 0.0001 below 0.90 is
  no longer hidden on any of the 19 images in [0.9000, 0.9050).

## Effect on the committed baseline

None. No baseline number is edited. Every committed T3 pass and failure is reproduced by the default runs, so no
file or image changes pass or fail, none becomes a retained near-miss, and the baseline has no `retiredNearMisses`.
Under the old band the same runs produced no `RETAINED-NEAR-MISS` either.

## Tests

| Test | Proves |
|-|-|
| `ScorecardAndCliTest.theNearMissBandIsOneStoredDecimalAndAgreesWithTheMerge`, `test_the_band_is_one_stored_decimal_and_agrees_with_the_java_scorecard` | the shared fixture in both languages, and the unit at two thresholds |
| `ScorecardAndCliTest.t3RatchetToleratesNearMisses...`, `...RejectsDropsBelowTheStoredPassMinusEpsilon` | 0.8999 kept from 0.9000; 0.8998, 0.89989 and 0.895 dropped; 0.898 and 0.8999 dropped from 0.903 (kept under the old band) |
| `HostIdentityTest.thePerHostT3RatchetKeepsTheNearMissBandAndTheThresholdCheck` | the same band against a per-host baseline |
| Python `T3RatchetTolerance` tests | reports, family rows, `--retire-near-miss` and successive approvals at the new band |
| `RasterTest.theWorkerRastersAlikeWhateverTheDefaultLocaleOfItsJvm` | the worker's raster does not depend on its JVM's default locale (5,950 pixels differed before the pin) |

## Found on the way, not fixed

Under the Turkish locale two core tests fail on their own formatting, not on renderer output:
`FeatureCaseTest` line 173 and `RichTextDump` line 48 lower-case enum names with `toLowerCase()` instead of
`toLowerCase(Locale.ROOT)` (the dump read `issue warnıng` for `issue warning`). The rendered SVGs were byte-identical in that run.

## Review fixes

Two independent reviews found no output change on this host: all 1,722 T3 records still equal the committed baseline.
Fixed after review:

- **`_JAVA_OPTIONS` restored the locale drift.** HotSpot applies `_JAVA_OPTIONS` after the command line, so the
  command-line pin did not hold against it (5,950 of 99,200 pixels on the test fixture again). The worker now pins the
  locale at entry, before AWT or Batik starts (`RasterWorkers.pinLocale`): `Locale.setDefault(Locale.US)` for the
  default, format and display categories, and the `user.language`, `user.country`, `user.variant` and `user.script`
  properties with their `.format` and `.display` variants, which the JDK's font configuration reads when AWT starts.
  The command-line options stay. The test now runs the worker three ways: with the Turkish locale ahead of its options,
  in `JAVA_TOOL_OPTIONS`, and in `_JAVA_OPTIONS`. `RasterWorkers` takes extra environment variables for that.
- **Java and Python derived different bands at some thresholds.** Java read the scale of `BigDecimal.valueOf(1.0E-4)`
  (`1.0E-4`, five places) and Python the exponent of `Decimal("0.0001")` (four). Both now ignore trailing zeros
  (`stripTrailingZeros`, `Decimal.normalize`). The shared fixture gained thresholds 0.90 written as `0.90`, 0.905,
  `1.0E-4`, 0.0001 and `1E-5`. Stored scores use the same places, so a threshold like `1.0E-4` now stores four.
- **A JDK vendor change kept the raster host.** `javaVendor` was recorded but not compared, so a JDK of another
  vendor with the same version string would have been ratcheted with the one-decimal band. T3 is now non-comparable
  when both sides carry `oracle.host` and their `javaVendor` differs (`Scorecard.comparableRaster`,
  `merge_scorecards.comparable_raster`); the report and `hostDifferences` name the two vendors. A legacy baseline
  records no vendor and stays comparable on its raster host, so the committed baseline is unaffected until it is
  re-approved.
- **The legacy-baseline note** of [1421](1421-platform-information-in-the-baseline.md) prints once per baseline file
  and JVM, not once per suite.

**The preview raster path is not pinned.** Feature suites and `ConformanceCli` render previews in the test JVM
(`Raster.render`), whose locale is the build's. Those images are not part of the corpus scorecards or their ratchet.
Pinning the test JVM's locale would change what the core and feature tests run under, so it is left alone.

## Reopening the band (font rasteriser updates)

The raster host records the OS and its version, the architecture, the JDK version and vendor, Batik and the JDK's
font families. It does not record the system's font rasteriser. On Linux a FreeType, hinting or anti-aliasing package
update can change how the same fonts are drawn without changing any of those fields. With a one-decimal band, a later
run on that host then fails.

- **Failure signature:** `dropped T3` (per-host ratchet, `(per-host baseline)` on any near-miss line) on a host
  whose `compare_hosts.py` between the old and the new run shows T0/T1 identical and **0 images differing in bytes**.
  Unchanged SVG digests with moved T3 scores mean the rasteriser changed, not the renderer.
- **Escape hatch that exists today:** after that check, `merge_scorecards.py --approve-host --force` rewrites that
  host's `hosts/<id>.json`, and the owners review and commit it with the reason. On the committed baseline's host the
  same is `--approve --force`.
- **Widening the band**, if the owners prefer: change `Scorecard.t3Band` (Java) and `t3_band`
  (`tools/corpus/merge_scorecards.py`) together, update `org.hl7.fhir.uml.conformance/src/test/resources/t3-near-miss-band.json`
  and the band tests, and record the new evidence. A per-host band would need a new field read by both tools; it
  is not built.

## Owner decision possible

- **A raster fingerprint in the raster host.** The worker could rasterise a fixed probe SVG (text in the logical
  fonts, italic and bold, at a few sizes) and record a hash of the pixels in `t3Host`. A rasteriser update would
  then make T3 `NON-COMPARABLE` on its own instead of failing the ratchet. Not built here: it changes the raster host
  of every baseline and so needs a re-approval on each host.

## Follow-ups for the final docs pass

- `docs/decisions/1409-m7-hardening-round-status.md` question 7 and its status row: answered by 1414 item 7 and
  implemented here.
- AGENTS.md mentions "the same T3 near-miss rules"; no number is quoted there, so no change is needed unless the
  final pass wants the value.
- The two locale-sensitive test helpers above, if the owners want `./mvnw verify` to pass under a Turkish locale.
