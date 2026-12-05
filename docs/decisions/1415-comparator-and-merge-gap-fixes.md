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
