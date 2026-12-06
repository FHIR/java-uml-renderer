# 1428 Widen the T3 near-miss band to a fixed 0.001

Date: 2026-12-06. This implements item 13 of [1427](1427-owner-answers-after-1426.md) (question 13 of
[1426](1426-owner-answers-pass-summary.md#owner-confirmation--decisions-still-open)). It replaces the band of
[1422](1422-t3-near-miss-band.md), one unit in the last stored decimal. The ratchet semantics of
[1403](1403-t3-ratchet-semantics.md) are unchanged: a raw pass keeps a pass, a retained near-miss is reported as
`RETAINED-NEAR-MISS`, stays a raw failure, and approving it needs `--retire-near-miss KEY`. The anchor and the
threshold binding of [1404](1404-t3-ratchet-parity-and-drift-band.md) and
[1408](1408-t3-raster-normalisation-and-threshold-binding.md) are unchanged too.

## Decision

- **The band is a fixed 0.001**, whatever the pass threshold and however many decimals scores are stored with. A
  baseline T3 pass is kept by a below-threshold score that reaches its stored score (or the threshold, for a pass
  without a stored score) minus 0.001; anything lower is a drop. At the corpus threshold of 0.90, a pass stored at
  0.9000 keeps scores down to 0.8990, and one stored at 0.9005 keeps scores down to 0.8995.
- **Why** (owner decision 1427 item 13): the owners chose a slightly wider band over a raster fingerprint in the raster
  host (the option 1422 left open). It tolerates a small rasteriser change, such as a font rasteriser update on Linux,
  without a `--force` approval, at the cost of hiding a genuine regression of up to 0.001 below the threshold. In the
  macOS baseline 5 passing images score in [0.900, 0.901): 0.9000, 0.9004, 0.9005, 0.9006 and 0.9008.
- **The floor is exact.** Both tools compute it in decimal from the stored score as written by `Double.toString`
  (`BigDecimal.valueOf` in Java; shortest for the stored scores, also on JDK 17) and by `repr`
  (`Decimal(repr(...))` in Python), and convert it back once, so 0.9 − 0.001 is the double nearest 0.899, not the
  binary difference. For 0.9007 the binary difference is 0.8996999999999999; the floor is 0.8997. No epsilon is
  added: scores are stored rounded down, so an in-memory comparison in the Java ratchet and the merge's comparison
  against the stored score fall on the same side of a decimal floor, and an epsilon would let them disagree.
- **The floor stays on the stored grid.** Before subtracting the band, both tools round the anchor down to the
  decimals a score is stored with (four, or the threshold's own if more; `Scorecard.t3Decimals`,
  `merge_scorecards.t3_decimals`). Otherwise a baseline stored with more decimals than a run writes would split the
  two tools: from a baseline score of 0.90015 the Java ratchet would keep a live 0.89915, but the run's scorecard
  writes it as 0.8991 and the merge would report a drop. With the anchor at 0.9001 the floor is 0.8991, and the live
  score and its written value are both retained. Rejecting such a baseline instead was not chosen: committed and
  per-host baselines are written by the scorecard, so this only guards hand-edited or legacy files, and rounding
  down keeps them usable without a re-approval.
- **The grid is capped at twelve decimals** in both tools (`T3_MAX_DECIMALS`). Beyond that `Double.toString` and
  `repr` can disagree on a threshold's digits (the smallest double is `4.9E-324` in Java, 325 places, and `5e-324`
  in Python, 324), so an uncapped grid could split the tools on an extreme custom threshold. A threshold with more
  than twelve decimals stores scores and computes the floor on a twelve-decimal grid; the corpus threshold of 0.90
  is unaffected. The merge sizes its decimal context to the anchor and the grid, so it never raises for a valid
  threshold (a threshold of 1E-28 used to raise `decimal.InvalidOperation`; it now reports the same drop as Java).
- **The valid thresholds are (0, 1].** T3 scores are similarities, so the pass threshold must be a finite number
  greater than 0 and at most 1. Java refuses anything else with an `IllegalArgumentException`
  (`Tolerances.requireT3Pass`: the `Tolerances` record, `Tolerances.load`, the `Scorecard` constructor,
  `t3Decimals` and `t3Floor`) and `Scorecard.read` with an `IOException` naming the file and the value. The merge
  refuses it with a `ValueError` (`require_t3_pass`, in `t3_decimals` and `t3_floor`), a `FAIL <file>: ...` exit for
  the committed baseline and an error line for a suite scorecard; a non-number (string, boolean, missing) is refused
  the same way. Without the bound, JDK 17's `Double.toString`, which is not shortest for some large doubles, put a
  threshold such as 1.803024996877095E16 one ULP away from Python's floor.
- **Stored precision is unchanged** for thresholds of up to twelve decimals. Scores are still stored rounded down to
  four decimals, or the threshold's own if it has more. `Scorecard.t3Band()` and `merge_scorecards.t3_band()` no
  longer take the threshold.

## Effect on the committed baseline

None. No baseline number is edited and no corpus run is needed: the band applies only when a baseline pass falls
below the threshold, and the committed runs reproduce every T3 pass (1422). The three raw failures stored in
[0.899, 0.900) (0.8995, 0.8996, 0.8996) were never passes and stay failures.

## Files

- `org.hl7.fhir.uml.conformance/.../compare/Scorecard.java`: `T3_BAND`, `t3Band()`, the floor, `T3_MAX_DECIMALS`.
- `tools/corpus/merge_scorecards.py`: `T3_BAND`, `T3_MAX_DECIMALS`, `t3_band()`, `t3_decimals`, `t3_floor`.
- `org.hl7.fhir.uml.conformance/src/test/resources/t3-near-miss-band.json`: the shared fixture, rewritten.
- Tests: `ScorecardAndCliTest`, `HostIdentityTest`, `SvgFontEvidenceTest` (the reported ratchet floor, 0.969 from
  0.97), `tools/corpus/test_merge_scorecards.py`.
- Docs: AGENTS.md, `docs/plan.md`, `docs/features.md`, `docs/roadmap.md`, `docs/user/differences.md`,
  `docs/user/cross-platform-and-fonts.md`, `docs/handover/README.md`, `docs/handover/code-map.md`,
  `docs/handover/disclosures.md`, status lines in 1404, 1408 and 1422.

## Tests

| Test | Proves |
|-|-|
| `ScorecardAndCliTest.theNearMissBandIsAFixedThousandthAndAgreesWithTheMerge`, `test_the_band_is_a_fixed_thousandth_and_agrees_with_the_java_scorecard` | the shared fixture in both languages: exactly 0.001 below the stored score retained, 0.0011 below and the next double below the floor dropped, no stored score, stored scores above the threshold (0.9001, 0.9007, 0.9009, 0.9047, 0.99), stored scores with more decimals than the grid (0.90015, 0.90019999; 0.900057 at 0.90005), the thresholds 0.85, 0.90005, 0.905, 1.0E-4 and 0.005, and the capped grid at the extreme thresholds 1E-28, 4.9E-324 and 0.9000000000001; in Java also the written round trips (live 0.89915 and stored 0.8991 both retained from 0.90015; live 0.899051 and stored 0.89905 from 0.900057 at 0.90005) |
| `ScorecardAndCliTest.t3RatchetToleratesNearMisses...`, `...RejectsDropsMoreThanTheBandBelowTheStoredPass` | 0.899 kept from 0.9000, 0.89899 and 0.8989 dropped; 0.8993 kept and 0.8992 dropped from 0.9003; 0.898 and 0.8999 dropped from 0.903 |
| `HostIdentityTest.thePerHostT3RatchetKeepsTheNearMissBandAndTheThresholdCheck` | the same band against a per-host baseline |
| Python `T3RatchetTolerance` and per-host tests | reports, family rows, `--retire-near-miss` and successive approvals at the new band; the decimal floor on the stored grid; the twelve-place cap and no exception for thresholds of 1E-28 or 5e-324 |
| `ScorecardAndCliTest.aT3PassThresholdOutsideZeroToOneIsRefusedAsInTheMerge`, `test_a_t3_pass_threshold_outside_zero_to_one_is_refused_as_in_java`, `test_the_merge_refuses_a_baseline_threshold_outside_zero_to_one`, the threshold-binding fixture (`t3-threshold-scorecards.json`: zero, negative, above 1) | 0, −0, negative, above 1, 1E30, NaN and infinities refused in both languages; a baseline threshold outside (0, 1] is a `FAIL` line of the merge, a suite one an error line |

Run on the macOS development host (JDK 21, Python 3):

- `python3 tools/corpus/test_merge_scorecards.py`: 94 tests, OK.
- `python3 tools/corpus/test_compare_hosts.py`: 64 tests, OK.
- `./mvnw verify -pl org.hl7.fhir.uml.conformance -am`: BUILD SUCCESS, no corpus: `core` 1,208 tests,
  17 skipped; `conformance` 155 tests, 12 skipped; no `FONT-EVIDENCE ` line.
