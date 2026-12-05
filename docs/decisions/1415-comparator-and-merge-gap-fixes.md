# 1415 Validate cross-host image inventories and tier evidence

Date 2026-12-05. This implements item 18 of [1414](1414-owner-answers-after-m7.md) and closes the residual
comparator and merger findings in [1413](1413-preserve-parser-limits-and-validate-gate-evidence.md).

## Comparison rules

- WP-7.4 checks every expected case against each host's result. A case that passes T0 in both the expected
  scorecard and the host result must have the same image count and exact names. Validated names are unique, so
  equality of the name sets also proves equality of the counts. Missing and unexpected names produce a refusal
  with the suite, case and image. The matching digest requirement still applies to each T0 pass.
- An explicit T0 failure on either record exempts that pair from matching the expected image inventory.
  `CaseComparator` follows the oracle's names when it compares images, and a comparator error can produce
  an empty failed case. The run still needs the case, a manifest entry and valid hashes for any SVGs it
  produced. The two hosts' T0 flags and their actual digest entries still participate in the comparison.
- `--digests-a` and `--digests-b` apply only to a merged scorecard file. A result directory supplies its own
  manifests. Having one source per input form avoids silently shadowing local evidence, including when the
  override happens to point to the same directory.
- `CaseResult` and `Scorecard` write the raw T1, T2 and T3 outcomes independently. Each case-level flag equals
  T0 and the conjunction of the image flags for that tier. An image-free case copies T0 to all three tiers.
  A compact single-image record carries the case and image outcomes in the same flags. A T0 failure forces
  every case and image flag beyond T0 to false. The consistency check uses raw flags, so skipped T3 can still
  be represented as the writer stored it. The comparison continues to discount skipped T3 placeholders.
- The comparator reads the default scorecard or `--expected-cases` override only for a built-in comparison
  across distinct host ids. Either source is checked for duplicate keys, excessive nesting and invalid case
  records. Outside the gate the report retains the configured path and source, with null hash and count.
- The merger uses the comparator's duplicate-key decoder hook. A duplicate key in a per-suite scorecard
  exits with status 1 and a diagnostic naming the file and key.

## Verification

Run on 2026-12-05, based on `ce055516`, on macOS arm64 with Python 3.14.3, JDK 21.0.6 and Maven 3.9.11.
The new defect regressions failed against the original tools before the fixes. The two existing name
validation branches were verified by removing each branch independently.

- `python3 tools/corpus/test_compare_hosts.py` passed 58 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 86 tests.
- `python3 tools/oracle/test_oracle_common.py` passed 3 tests.
- `cd tools/review && python3 -m unittest` passed 39 tests.
- `./mvnw verify` passed all four reactor entries. Core reported 1,154 tests with 17 skipped, CLI reported 7
  tests, and conformance reported 138 tests with 12 skipped. The implementation worktree had no corpus.

Eighteen independent mutations in temporary copies each failed their targeted test. The mutations removed
missing-name and unexpected-name checks, expected-record validation, each of the two T0 inventory exemptions,
the merged-only digest override, the T0-fail case and image tier checks, the image-free tier check, the three
aggregate tier checks individually, the compact and explicit case-name branches near base lines 221 and 237,
the lazy expected-scorecard read, the duplicate-key and nesting checks for expected evidence, and the merger's
duplicate-key check.

The completed owner-pass run supplied all ten scorecard/manifest pairs from the conformance module. With
copies in a temporary directory, the following passed with 1,699 cases and 1,681 identical SVG digests each.

```sh
python3 tools/corpus/compare_hosts.py "$bundle" "$bundle" --json "$report"
python3 tools/corpus/compare_hosts.py "$baseline" "$bundle" --digests-a "$bundle" --json "$report"
python3 tools/corpus/compare_hosts.py "$bundle" "$baseline" --digests-b "$bundle" --json "$report"
python3 tools/corpus/compare_hosts.py "$synthetic_linux" "$synthetic_windows" --json "$report"
```

The fourth command used copies marked `builtin` with distinct synthetic Linux and Windows host ids. It
exercised the gate logic against the committed expected scorecard. Its bytes came from the same macOS run.
Logs, reports and mutation results are under `target/decision-1415/`.

## Owner cross-host runs

Prepare the same commit, corpus inputs and local oracle output on each machine as described in
[1397](1397-cross-platform-readiness.md#owner-action-the-single-unblock-step). Use its default-mode run and
archive commands to collect WP-7.3 evidence. The WP-7.4 built-in run commands from that decision are below.

### macOS

```sh
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false
python3 tools/corpus/merge_scorecards.py --target org.hl7.fhir.uml.conformance/target/conformance/built-in-font-metrics
```

### Linux

```sh
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance \
  -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false \
  -Dmaven.test.failure.ignore=true 2>&1 | tee verify-linux-builtin.log
```

### Windows PowerShell

```powershell
$env:UML_CORPUS_DIR = "C:\jur\testdata\corpus"
.\mvnw.cmd verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance "-Dconformance.builtInFontMetrics=true" `
  "-Dtest=*SuiteTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dmaven.test.failure.ignore=true" `
  *>&1 | Tee-Object verify-windows-builtin.log
```

Use `M`, `L` and `W` for the three collected conformance directories, as in [1397](1397-cross-platform-readiness.md#reading-the-results).
Both built-in comparisons must report `WP-7.4 cross-host gate met`.

```sh
python3 tools/corpus/compare_hosts.py M L --json linux-jdk.json
python3 tools/corpus/compare_hosts.py M W --json windows-jdk.json
python3 tools/corpus/compare_hosts.py M/built-in-font-metrics L/built-in-font-metrics --json linux-builtin.json
python3 tools/corpus/compare_hosts.py M/built-in-font-metrics W/built-in-font-metrics --json windows-builtin.json
```

The Linux and Windows runs remain the owner action under 1397.

## Review fixes

This round supersedes the T0 inventory exemption in the original comparison rules above. When the expected
case passes T0, each host's digest manifest must contain every expected name, including for a result that fails
T0. The comparator refuses missing digest evidence with the suite, case and image. For a T0 pass the existing
exact count and name checks still apply. For a T0 failure the host's scorecard can describe a different oracle
inventory, and the manifest can contain additional renderer outputs. Those extra hashes are validated and
participate in the byte comparison. With complete evidence, a T0 failure against an expected pass produces
`FAIL`, even if both hosts report the failure. An expected image-free case needs only a valid digest entry.
If the expected case itself fails T0, it supplies no required image inventory and the regular cross-host
T0 and byte comparisons apply.

Both tools escape the directory part of each evidence glob, leaving the filename patterns active. This
preserves literal bundle paths, including names with brackets on Windows and names with asterisks or question
marks where the filesystem allows them. It applies to comparison scorecards, bundled or separately supplied
manifests, and merge targets. The comparator also prints one notice for an explicit expected-cases override
outside the gate. The JSON report keeps `expectedCases.applied` false there.

Verification used Python 3.14.3 and macOS arm64. The regressions reproduced the review findings on `e83cc2c4`.
Removing each change in a temporary copy independently failed its regression test. The six mutations removed
T0-failure manifest completeness, the failure verdict for a complete T0 regression, each of the three literal
path escapes, and the notice for an unused override.

- `python3 tools/corpus/test_compare_hosts.py` passed 61 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 87 tests.
- `python3 tools/oracle/test_oracle_common.py` passed 3 tests.
- `cd tools/review && python3 -m unittest` passed 39 tests.
- `./mvnw verify` passed with JDK 21.0.6 and Maven 3.9.11. Core reported 1,154 tests with 17 skipped,
  CLI reported 7 tests, and conformance reported 138 tests with 12 skipped. The worktree had no corpus.

The four real-bundle comparisons above passed again from temporary directories with bracketed names, each with
1,699 cases and 1,681 identical digests. In the synthetic built-in pair, changing both copies of the guidance
sequence case to T0 failure with the digests present produced `FAIL` with 1,681 images compared. Removing
`sequence.svg` from both manifests then produced `REFUSED` and named the same missing image on both sides.
The built-in comparisons used synthetic host ids on copies of the macOS bytes. The real Linux and Windows
runs remain with the owners. Review-fix logs are under `target/decision-1415/review-fixes/`.

### Second review round

This round supersedes the requirement above for a T0-failing result to include the baseline image names in
its manifest. The manifest records the renderer's actual SVGs, so an honest renderer error can produce a valid
empty entry. WP-7.4 still fails a result that drops an expected T0 pass, even if both hosts report that failure
or no images can be compared. The report retains the T0 outcomes and the actual byte comparison. A T0 pass
still needs exact evidence for the scorecard inventory and, when the baseline T0 also passes, for the expected
inventory. An absent manifest or case entry remains grounds for refusal.

Each digest name must have a non-empty stem and a literal lowercase `.svg` suffix, matching the file selection
in `DigestManifest.java`. Names with surrounding whitespace, double dots, either path separator, a colon
(Windows drive or stream syntax), or a NUL character are refused with the suite, case and offending name.
This applies regardless of T0 and to both directory and merged-scorecard inputs. A fabricated name can no
longer supply byte evidence for an image-free comparison.

On macOS arm64 with Python 3.14.3, the new regressions failed on `514c1d8e`. Eleven independent mutations
triggered the targeted regression tests. These removed each of the eight filename checks independently,
removed the failure verdict for zero shared images or matching T0 failures, and restored the superseded
baseline digest requirement for T0 failures.

- `python3 tools/corpus/test_compare_hosts.py` passed 63 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 87 tests.
- `python3 tools/oracle/test_oracle_common.py` passed 3 tests.
- `cd tools/review && python3 -m unittest` passed 39 tests.
- `./mvnw verify` passed with 1,154 core tests (17 skipped), 7 CLI tests, and 138 conformance tests
  (12 skipped). The worktree had no corpus.

The four bundle comparisons again passed with 1,699 cases and 1,681 identical digests. In the synthetic built-in
pair, a simulated renderer failure for the guidance sequence case left an empty manifest entry on Windows.
The comparison returned `FAIL`, named the T0 regression and the SVG present on the other host, and compared
1,680 images. Simulating the same error on both sides also returned `FAIL` at 1,680 images. The real Linux and
Windows runs remain with the owners. Logs are under `target/decision-1415/review-fixes-2/`.
