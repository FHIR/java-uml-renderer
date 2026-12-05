# 1413 Preserve parser limits and validate cross-host gate evidence

The review of [1411](1411-class-index-bound-and-description-limit.md) found that a package can reach the class
parser's name budget before a class declaration. The parser treated the failure as a family mismatch, or reported
`Syntax Error?` after an initial link-scale directive. It now returns the typed size-limit error at the package
line. With `maxExpandedChars=800`, a quoted package with 101 dot-separated parts fails at its declaration and
produces no image. The same diagram renders at the default limit.

Class entities and packages share the same exception path. Object nodes and packages report index limit failures
directly through `GraphFail`. The description parser indexes only the last segment and has no dotted-parts budget.

The review of [1410](1410-host-ratchet-and-gate-evidence-fixes.md) found that comparison could discard a duplicate
case, overlook a scorecard's font metrics mode, or accept a placeholder as a SHA-256 digest. The tool now refuses
duplicate cases within a side, inconsistent modes across scorecards and manifests, and digests outside the
64-hex-character SHA-256 format. Hexadecimal case has no effect on byte comparison. The third review round below
defines how a missing mode is handled.

Every WP-7.4 comparison needs all ten suites named in [decision 1397](1397-cross-platform-readiness.md).
For directories, each needs a scorecard and its matching manifest. For a merged scorecard, the separate
manifests must name every suite and cover the merged cases exactly. Missing suites cause exit 2 and are listed
in the refusal. The gate applies to built-in mode across distinct host ids.

A same-host byte difference in JDK mode still fails. When both scorecards record different Java runtime versions,
the failure points out that difference as a possible cause. The legacy T2 host comparison in decision 1410
continues to use its recorded raster and oracle fields.

## Verification

Run on 2026-12-05 on macOS arm64 with JDK 21.0.6, Maven 3.9.11, JUnit 5.11.4 and Python 3.14.3.
The two implementation commits are `7f0e1638` and `c08bdda2`, based on `fcf287c7`.
The package regression and the Python regressions for the review findings failed with the original code.

- `python3 tools/corpus/test_compare_hosts.py` passed 25 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 82 tests.
- `./mvnw verify -pl org.hl7.fhir.uml.core -Dtest='ClassIndexBound1411Test,ClassParserTest,ObjectParserTest,DottedTailsTest' -Dsurefire.failIfNoSpecifiedTests=false`
  passed 76 tests.
- `./mvnw verify` passed all four reactor entries. Core reported 1,153 tests with 17 skipped, CLI reported 7 tests,
  and conformance reported 138 tests with 12 skipped. The checkout had no corpus. Maven logs are under
  `target/decision-1413/`, with per-test reports under each module's `target/surefire-reports/`.

The Linux and Windows corpus runs remain with the owners under decision 1397.

## Second review round

The second round added per-suite inventory checks for a built-in comparison across distinct host ids. The third
round below defines the current checks. A same-host built-in comparison of a subset of suites can pass as a
determinism check.

`merge_scorecards.py` writes a flat case map and drops suite ownership from the merged scorecard. For that
input, the comparator derives suite ownership from the supplied digest manifests, which must cover the merged
cases exactly and assign each case to one suite. For directories, exact coverage is checked per suite against
its scorecard. Both input forms reject a non-object digest entry even if the case fails T0.

Only `jdk` and `builtin` are valid font metrics modes. Mode refusals print the verdict on stdout and record
the reason and zero compared images in the requested JSON report.

The class parser preserves every typed size-limit error it reaches, including name character and parts budgets,
element counts, and nesting depth. This applies before class evidence and after an initial link-scale command.
An activity diagram with four nested packages can therefore report the class parser's element or depth limit
at the fourth package. The regression test checks both errors and the absence of an SVG. The parser behavior
is the same as in the first round.

Verification on 2026-12-05 used macOS arm64, JDK 21.0.6, Maven 3.9.11, JUnit 5.11.4 and Python 3.14.3.
The second-round changes are `52ec6067` and `79a78240`, based on `0e231fcd`. The Python tests reproduced
the behavioral defects against the base revision.

- `python3 tools/corpus/test_compare_hosts.py` passed 33 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 82 tests.
- `./mvnw verify -pl org.hl7.fhir.uml.core -Dtest='ClassIndexBound1411Test,ClassParserTest' -Dsurefire.failIfNoSpecifiedTests=false`
  passed 52 tests.
- `./mvnw verify` passed all four reactor entries. Core reported 1,154 tests with 17 skipped, CLI reported 7 tests,
  and conformance reported 138 tests with 12 skipped. The checkout had no corpus.
- A read-only comparison of the existing JDK corpus bundle against itself passed with 1,699 cases and 1,681
  identical SVGs.

Logs are under `target/decision-1413-round2/`.

## Third review round

The WP-7.4 gate requires at least one scored case in each of its ten suites. Each case needs a digest manifest
entry. A T0 pass needs exact image coverage, including an empty entry for a case with zero images. This allows
the 18 image-free cases in `corpus-errors`. A suite whose cases all fail T0 can satisfy the suite requirement
through valid manifest entries. Differing T0 outcomes still fail the comparison, and the gate refuses any pair
with zero images compared across the bundle.

Both sides must include every case key in `testdata/corpus/baseline/scorecard.json`. The tool resolves that path
from the repository root and accepts a replacement scorecard with `--expected-cases PATH`. A refusal reports
how many expected keys are missing from each side with omissions and lists up to five of those keys per side.
Different case keys in a suite still result in `REFUSED` (exit 2). With complete matching suite inventories,
the byte comparison reports each extra or different image as a comparison difference and returns `FAIL` (exit 1)
when at least one image was compared.

Absent or null `fontMetrics` defaults to `jdk` for every scorecard and manifest, including records with a host
id. Both corpus tools use ASCII punctuation in their diagnostics and escape characters unavailable in stdout's
encoding. The comparator writes the requested JSON report before printing the verdict.

Verification on 2026-12-05 used Python 3.14.3 on macOS arm64. The implementation is `8e867849`, based on
`e1f00dfe`. The regression tests reproduced the review findings against the base revision.

- `python3 tools/corpus/test_compare_hosts.py` passed 36 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 83 tests.
- The existing JDK bundle passed a read-only self-comparison with 1,699 cases and 1,681 identical SVGs.
- Two copies of that bundle with built-in mode and distinct synthetic host ids passed the gate with the same
  case and SVG totals. The base revision refused the pair because `corpus-errors` had zero digest images.
  This simulation verifies the gate logic. The Linux and Windows corpus runs remain with the owners.

## Fourth review round

Each case must record boolean T0 through T3 outcomes and a non-negative integer image count. Only an explicit
T0 failure exempts a case from the exact image coverage check. The refusal identifies the suite and case.
For directory input, each scorecard and digest manifest must declare the suite named in its filename.
For merged input, the manifests still supply suite membership.

The comparator records the expected-case scorecard's absolute path, SHA-256, key count and source in every
JSON report. The PASS verdict names an override, and the text output identifies the default baseline when read.
An invalid override is refused. Unavailable metadata is recorded as null. A refusal replaces any prior JSON
report at the requested path, including when a scorecard or manifest cannot be loaded.

Verification on 2026-12-05 used Python 3.14.3 on macOS arm64, based on `79acfe0e`.

- `python3 tools/corpus/test_compare_hosts.py` passed 41 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 84 tests.
- Targeted reversions in scratch copies reproduced the comparator failures. Both tools' subprocess tests failed
  when stdout escaping was removed or the JSON write was moved after its verdict or announcement.
- The existing JDK bundle passed a read-only self-comparison with 1,699 cases and 1,681 identical SVG digests.
  Two copies marked as built-in and assigned distinct synthetic host ids passed the gate with the same totals.
  The simulation checked the comparison logic. The Linux and Windows corpus runs remain with the owners.

The reports and test evidence are under `scratch/1205-01/`.

## Fifth review round

Both input forms validate the case image inventory. `Scorecard.java` stores a single image's name and tiers on
the case record. Multiple images require one uniquely named `perImage` record per declared image, each with
explicit T1, T2 and T3 booleans. Raster errors still carry the T3 boolean. The raster score and related outcome
details remain optional. For a T0 pass, digest names and counts must match the validated inventory. On a T0
failure the scorecard can describe a different set of oracle images from the renderer's output, so the manifest
must still contain the case and every supplied digest must be valid. Refusals for incomplete image evidence
identify the suite and case.

The comparator refuses duplicate JSON keys that could overwrite case, tier or digest evidence. It reports
image-level T3 differences in the text and under `t3Images` in JSON, even when the case-level outcomes agree.
The JSON field `expectedCases.applied` records whether the gate checked the supplied case keys. Both PASS and
FAIL verdicts name an override when the gate applied it. JSON loading errors caused by excessive nesting produce
a refusal with a fresh JSON report in the comparator and a controlled error in the merger.

Verification on 2026-12-05 used Python 3.14.3 on macOS arm64, based on `907b0bd8`.

- `python3 tools/corpus/test_compare_hosts.py` passed 50 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 85 tests.
- Twenty-three targeted reversions in scratch copies triggered regression failures, including independent
  reversions for each image tier and for case-level T2 and T3.
- The existing JDK bundle passed both its read-only self-comparison and the comparison against the committed
  baseline with that bundle's digest manifests. Each compared 1,699 cases and 1,681 identical SVG digests.
- Copies of the same bundle marked as built-in with synthetic Linux and Windows host ids met the cross-host
  gate with the same totals. The real cross-host corpus runs remain with the owners.

The reports and test evidence are under `scratch/1205-02/`.

## Known residual gaps after the fifth review round

The review loop on `tools/corpus/compare_hosts.py` stopped after five rounds. The remaining findings harden a
gate that nobody has yet run on a second host. The fifth-round reviewers (Sol 6.2 and Opus 5.5, independent
passes) reported the following, and they were deliberately not fixed. The owners or a later round decide.

1. Sol, important, pre-existing: both result bundles can omit the same expected image, with its scorecard
   record and digest manifest entry missing on both sides, and still meet WP-7.4. The baseline completeness check
   compares case keys only (`compare_hosts.py`, near line 294). A fix would compare each case's image count and
   names against the committed baseline.
2. Sol, important, pre-existing: `--digests-a` and `--digests-b` can silently replace digest manifests that a
   result directory already holds (near line 198). A fix would refuse when both a directory manifest and an
   override exist, or apply the override only to merged-scorecard input. The CLI help describes the option for
   scorecard files only.
3. Sol, pre-existing: contradictory tier evidence is accepted. An aggregate T1 flipped on both sides while the
   per-image T1 stays unchanged passes (near line 233).
4. Sol, pre-existing: `load_union` in `merge_scorecards.py` accepts duplicate JSON keys (near line 208). The real
   scorecard writer cannot produce them.
5. Opus, nits: two validation branches (`compare_hosts.py`, near lines 221 and 237) have no test that fails
   without them. The default expected-cases file is handled inconsistently: nesting that is too deep refuses
   `jdk` and same-host comparisons that do not use the file, while a duplicate key in it does not.

No finding overlaps between the two reviewers beyond item 5. Opus found no gate bypass. At `HEAD` the real `jdk`
self-comparison, the comparison against the committed baseline with `--digests-a`, and a simulated built-in pair
(copies of the bundle with two host ids) each pass with 1,699 cases and 1,681 digests. The owner question is item
18 of [1409](1409-m7-hardening-round-status.md#owner-decisions-needed).
