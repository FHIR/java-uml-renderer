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
- **The floor is exact.** Both tools compute it in decimal from the shortest representation of the stored score
  (`BigDecimal.valueOf` in Java, `Decimal(repr(...))` in Python) and convert it back once, so 0.9 − 0.001 is the
  double nearest 0.899, not the binary difference. For 0.9007 the binary difference is 0.8996999999999999; the floor
  is 0.8997. No epsilon is added: scores are stored rounded down, so an in-memory comparison in the Java ratchet and
  the merge's comparison against the stored score fall on the same side of a decimal floor, and an epsilon would let
  them disagree.
- **Stored precision is unchanged.** Scores are still stored rounded down to four decimals, or the threshold's own if
  it has more. `Scorecard.t3Band()` and `merge_scorecards.t3_band()` no longer take the threshold.

## Effect on the committed baseline

None. No baseline number is edited and no corpus run is needed: the band applies only when a baseline pass falls
below the threshold, and the committed runs reproduce every T3 pass (1422). The three raw failures stored in
[0.899, 0.900) (0.8995, 0.8996, 0.8996) were never passes and stay failures.

## Files

- `org.hl7.fhir.uml.conformance/.../compare/Scorecard.java`: `T3_BAND`, `t3Band()`, the floor.
- `tools/corpus/merge_scorecards.py`: `T3_BAND`, `t3_band()`, `t3_floor`; the unused `T3_SCORE_DECIMALS` removed.
- `org.hl7.fhir.uml.conformance/src/test/resources/t3-near-miss-band.json`: the shared fixture, rewritten.
- Tests: `ScorecardAndCliTest`, `HostIdentityTest`, `SvgFontEvidenceTest` (the reported ratchet floor, 0.969 from
  0.97), `tools/corpus/test_merge_scorecards.py`.
- Docs: AGENTS.md, `docs/plan.md`, `docs/features.md`, `docs/user/differences.md`,
  `docs/user/cross-platform-and-fonts.md`, `docs/handover/code-map.md`, `docs/handover/disclosures.md`, a status
  line in 1422.

## Tests

| Test | Proves |
|-|-|
| `ScorecardAndCliTest.theNearMissBandIsAFixedThousandthAndAgreesWithTheMerge`, `test_the_band_is_a_fixed_thousandth_and_agrees_with_the_java_scorecard` | the shared fixture in both languages: exactly 0.001 below the stored score retained, 0.0011 below and the next double below the floor dropped, no stored score, stored scores above the threshold (0.9001, 0.9007, 0.9009, 0.9047, 0.99), and the thresholds 0.85, 0.90005, 0.905, 1.0E-4 and 0.005 |
| `ScorecardAndCliTest.t3RatchetToleratesNearMisses...`, `...RejectsDropsBelowTheStoredPassMinusEpsilon` | 0.899 kept from 0.9000, 0.89899 and 0.8989 dropped; 0.8993 kept and 0.8992 dropped from 0.9003; 0.898 and 0.8999 dropped from 0.903 |
| `HostIdentityTest.thePerHostT3RatchetKeepsTheNearMissBandAndTheThresholdCheck` | the same band against a per-host baseline |
| Python `T3RatchetTolerance` and per-host tests | reports, family rows, `--retire-near-miss` and successive approvals at the new band; the decimal floor |

Run on the macOS development host (JDK 21, Python 3):

- `python3 tools/corpus/test_merge_scorecards.py`: 94 tests, OK.
- `python3 tools/corpus/test_compare_hosts.py`: 64 tests, OK.
- `./mvnw verify -pl org.hl7.fhir.uml.conformance -am`: BUILD SUCCESS, no corpus: `core` 1,208 tests,
  17 skipped; `conformance` 155 tests, 12 skipped; no `FONT-EVIDENCE ` line.
