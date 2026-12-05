# 1410 Host ratchet and gate evidence fixes

Date 2026-12-05. Follow-up to [decision 1397](1397-cross-platform-readiness.md), from the final whole-range review
(Sol: reject pending fixes; Opus: approve with fixes). Three findings concerned 1397's area. This record fixes them
and corrects 1397 where it stated the merged behaviour wrongly; the corrections are marked in 1397 itself. The T3
near-miss rules of [1403](1403-t3-ratchet-semantics.md), [1404](1404-t3-ratchet-parity-and-drift-band.md) and
[1408](1408-t3-raster-normalisation-and-threshold-binding.md) are unchanged. On an unchanged macOS host the ratchet
behaves exactly as before.

## 1. The cross-host gate accepted incomplete evidence (Blocker)

`compare_hosts.py` compared bytes only where both digest manifests had entries. Two result folders whose scorecards
each record a rendered image, with empty manifests, printed `WP-7.4 cross-host gate met` after comparing no image at
all.

**Fix.** Before any verdict, each side's digest manifests are checked against its scorecards, in both font metrics
modes:

- A result folder needs one `digests-<suite>.json` per `scorecard-<suite>.json`, and no other. For a merged scorecard
  file, the manifests named with `--digests-a/-b` must cover its cases exactly, each case once.
- Each manifest records the suite of its file name, the scorecards' host id and the scorecards' font metrics mode,
  and uses `sha256`. A built-in side's scorecards must record a host id. A legacy jdk-mode file without one (the
  committed baseline) is accepted when its manifests all name one host.
- Every scored case has a manifest entry, and no other case does. For a case with T0 pass, every image it names
  (`name`, or the names in `perImage`) has a non-empty digest, and no other image does. A case that names no image
  needs as many digests as its `images` count, so an unrendered case needs none. A case with T0 fail only needs its
  entry: our images were not paired with the oracle's, so they are compared as they are.

Missing, partial, extra or mismatched evidence prints each problem under `evidence problems on A/B` and
`VERDICT: REFUSED`, with exit status 2 (unusable input, as for two different modes). A comparison of zero images is
refused the same way. Every verdict names the number of images compared, for example `1681 images compared, 0 differ
in bytes` or `font metrics builtin: all 1681 images compared are byte-identical across hosts (WP-7.4 cross-host gate
met)`. A side without digests is refused in jdk mode too: the T2 cause list ("our SVGs identical or not") needs
them, and the owner runs always produce them.

The rule matches the real output. A corpus run of this branch produced manifests for all ten suites that cover
1,699 cases and 1,681 images exactly. [Decision 1413](1413-preserve-parser-limits-and-validate-gate-evidence.md)
requires all ten suites on each side of a WP-7.4 comparison. The suite file names are `corpus` (sequence),
`corpus-activity`, `corpus-class`, `corpus-data`, `corpus-description`, `corpus-errors`, `corpus-object`,
`corpus-oldactivity`, `corpus-state` and `corpus-tree`.

## 2. The per-host ratchet crashed on a threshold mismatch (Important)

`Scorecard.regressions(Path, …)` compared T0 and T1 with the committed baseline, then appended the per-host findings
to that list. When the run's T3 pass threshold differed from the committed baseline's, the first call returned the
immutable `List.of(threshold finding)`, and `addAll` threw `UnsupportedOperationException`. This happened with a
committed baseline at 0.91 and run and per-host baseline at 0.90.

**Fix.** A threshold that differs from the committed baseline's is now checked first and returned as the only
finding, on every host, as on the baseline's own host. Every threshold finding is a mutable list. Java tests cover
three cases: committed 0.91 with run and per-host baseline 0.90, the reverse (committed 0.90, run and per-host
0.91), and a per-host-only mismatch. The Python merge had no such pattern: suite thresholds are checked in
`load_union` and per-host thresholds after it. A new Python test runs both mismatches through `main()` and
expects a `FAIL` line and exit status 1.

## 3. An OS or JDK update on the baseline's machine stopped the T2 ratchet (Important)

The committed baseline has no host id, so 1397 matched a run against it the legacy way: the whole T3 raster host
(OS version, JDK version and Batik version included), the oracle version and the oracle fonts. Host ids also
covered `javaVersion`. After a macOS point update or a JDK patch update (21.0.6 to 21.0.7), the owner's own machine
became "another host". T2 drops were then only printed, the absolute corpus T2 floors were skipped, and the merge
exited 0. Before 1397, T2 was always ratcheted on that machine. 1397 also said that an OS or JDK-vendor update
"keeps the id", which was wrong for a JDK version change.

**Decided design.** The T2 host test depends only on what determines text metrics and layout. T3 keeps the stricter
raster host comparison.

| | Decides | Fields |
|-|-|-|
| T2 host, both sides with a host id | the ids, computed from the T2 determinants (`HostIdentity.ID_FIELDS`) | `os`, `arch`, `fontFamiliesHash`, `fontMetrics`, `fontMetricsHash`, `oracleVersion`, `oracleOs`, `oracleFontListHash` |
| T2 host, baseline without a host id (the committed baseline today) | the legacy rule | the raster host's `os`, `arch` and `fontListHash` (the JDK font families), the oracle `version` and `fontListHash`, and a run measured with the JDK (`fontMetrics` absent or `jdk`) |
| T3 raster host (1391, unchanged) | on top of the T2 host | `batikVersion`, `os`, `osVersion`, `arch`, `javaVersion`, `fontListHash` |

- **The id format is unchanged:** `<os>-<arch>-<12 hex>`, a SHA-256 over the id fields, one `key=value` line each.
  The fields lose `javaVersion`. `osVersion`, `javaVendor`, `javaVersion`, `oracleOsDetail` and `oracleJava` are still
  recorded (`HostIdentity.RECORDED_FIELDS`). On the documented host the default-mode id changes from
  `macosx-aarch64-abc4615234bc` to `macosx-aarch64-bb6b15a7138c`, with the same font metrics fingerprint `7a515ffc…`.
  The built-in mode's id changes from `macosx-aarch64-40a8a899106d` to `macosx-aarch64-8cfb4f415e6e` (`d44db347…`). No
  per-host baseline is committed and the committed baseline records no id, so nothing committed refers to an old id.
  A `host-baseline-<id>.json` candidate made before this change carries an old id and must be regenerated.
- **A metrics-neutral update keeps the T2 host.** A JDK patch or OS point update that leaves `fontMetricsHash` and
  `fontFamiliesHash` alone keeps the id and keeps the legacy match. T2 is ratcheted, and the absolute corpus T2 floors
  apply, because `SequenceSuite.corpusT2FloorsApply` uses the same test. T3 is `NON-COMPARABLE` on the changed raster
  host, as it was before 1397, and `--approve` then needs `--allow-t3-host-change` (1391). When both scorecards
  record a host id, a change to the font metrics fingerprint or font families hash gives the run another host id.
  The legacy rule for the committed baseline compares the raster OS, architecture and font list hash, plus the
  oracle version and font list hash, and requires JDK font metrics mode.
- **No baseline for the host is loud but not failing.** On another host without
  `testdata/corpus/baseline/hosts/<id>.json`, both the merge and the Java suites print
  `NO-BASELINE-FOR-HOST <id>: T2 and T3 are reported, not ratcheted (…)`, followed by one line per difference from the
  baseline's host:
  - `determinant differs: <field>: baseline …, run …`;
  - `determinant not recorded by the baseline: <field> (run …)`: a legacy baseline records no `fontMetricsHash` and
    no `oracleOs`;
  - `raster host (T3 only) differs: <field>: baseline …, run …`.

  So a determinant change can be told apart from a version change that only affects T3. The merge's exit status
  stays 0, because the owner's first Linux and Windows runs depend on report-only, and the candidate per-host baseline
  is still written.

Tests: `HostIdentityTest` (Java) covers a JDK patch update with the same id and same T2 host, and a font metrics or
font families change as another host. It also covers T3 staying `NON-COMPARABLE` after a JDK or Batik update while
T2 is ratcheted, the legacy rule (an OS or JDK update keeps it, another font family set, another oracle and a
built-in run do not), and the difference lines. `test_merge_scorecards.py` (Python) checks the same rules through
`same_host` and `main()`, and the `NO-BASELINE-FOR-HOST` lines.

## Validation

All runs on the documented host (macOS 27.2.1 aarch64, Microsoft JDK 21.0.6+7-LTS, Maven 3.9.11 with a Java 17
release target), on this branch (dev `809f314c` plus the four commits of this change). The corpus was the main
checkout's, read-only. `merge_scorecards.py` read its `official/` through a temporary symbolic link, removed
afterwards.

- **Plain `./mvnw verify`** succeeds: core 1,135 tests (17 skipped), CLI 7, conformance 138 (12 skipped).
- **`UML_CORPUS_DIR=<corpus> ./mvnw verify`, twice**, succeeds both times: core 1,135 (1 skipped), CLI 7,
  conformance 138 (1 skipped). No suite printed `T2 floors not applied` or `NO-BASELINE-FOR-HOST`. The only
  `NON-COMPARABLE` lines came from unit tests.
- **`merge_scorecards.py` after each run** exits 0, read-only, with no `HOST:`, `NON-COMPARABLE`, `RETAINED-NEAR-MISS`
  or `FAIL` line. The union equals the committed baseline: 1,699 cases, T0 1,699, T1 1,696, T2 1,658 (40 accepted),
  **T3 1,014 of 1,699**. The baseline was not approved, because no baseline field had to change.
- **`compare_hosts.py`, default mode**, between the two runs: same host id `macosx-aarch64-bb6b15a7138c`,
  `VERDICT: PASS`, 1,681 images compared, 0 differ in bytes.
- **Built-in corpus report, twice** (the owner action's command): `compare_hosts.py` between the two runs gives the
  same host id `macosx-aarch64-8cfb4f415e6e` and `VERDICT: PASS`, with all 1,681 images compared byte-identical.
  `merge_scorecards.py --target …/built-in-font-metrics` exits 0 with `FONT METRICS: builtin`: T0 1,699, T1 1,634,
  T2 836, T3 177. A default run against a built-in run exits 2.
- **Finding 1 reproduced and refused.** Two copies of the first built-in run, with every manifest's `images`
  emptied and the second copy given another host id, give `VERDICT: REFUSED` (1,699 problems on each side) and exit
  status 2.
- **Foreign-host simulation.** The first default run was copied with host id `linux-amd64-0123456789ab`, OS
  `Linux`, other font families, another font metrics fingerprint and JDK 17, and one T2 pass removed in each suite.
  `merge_scorecards.py --target <scratch>` exits 0. It prints `HOST:`, `NO-BASELINE-FOR-HOST
  linux-amd64-0123456789ab`, five determinant lines (os, arch and fontFamiliesHash differ; fontMetricsHash and
  oracleOs are not recorded by the baseline), and four raster-host lines. It writes the candidate to the scratch
  target and nothing under `testdata/`.
- **JDK patch simulation.** The first default run was copied with `javaVersion` 21.0.7+6-LTS and `osVersion` 27.2.2
  in both host blocks (same id), and one T2 pass removed. `merge_scorecards.py --target <scratch>` matches the legacy
  baseline. It prints `T3 NON-COMPARABLE` with both raster hosts, and `FAIL … dropped T2` plus the image and
  family-row T2 findings, and exits 1. Under 1397 the same input printed `no baseline for this host` and exited 0.
- **Python.** `tools/corpus`: 101 tests (`test_merge_scorecards.py` 82, `test_compare_hosts.py` 19);
  `tools/oracle/test_oracle_common.py` 3; `tools/stdlib` 41 (5 skipped without the pinned archives); `tools/review` 39.
  All pass.

## Owner steps

The owner action of 1397 is unchanged. On the first run of each new machine, the merge log shows
`NO-BASELINE-FOR-HOST` and the differing determinants. That is expected and exits 0. A `VERDICT: REFUSED` from
`compare_hosts.py` means a result folder is incomplete: bring back the scorecards and `digests-corpus*.json` of the
same run together. After an OS or JDK update on the macOS development machine, the corpus run keeps ratcheting T2.
T3 then reports `NON-COMPARABLE` until the baseline is re-approved there with `--allow-t3-host-change` (1391).
