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
64-hex-character SHA-256 format. Hexadecimal case has no effect on byte comparison. A scorecard with a host id
must record its mode. A legacy scorecard still defaults to JDK mode.

Every WP-7.4 comparison needs all ten suites named in [decision 1397](1397-cross-platform-readiness.md).
For directories, each needs a scorecard and its matching manifest. For a merged scorecard, the separate
manifests must name every suite and cover the merged cases exactly. Missing suites cause exit 2 and are listed
in the refusal. The gate applies to built-in mode across distinct host ids.

A same-host byte difference in JDK mode still fails. When both scorecards record different Java runtime versions,
the failure points out that difference as a possible cause. The legacy T2 host comparison in decision 1410
continues to use its recorded raster and oracle fields.

## Verification

Run on 2026-12-05 on macOS arm64 with JDK 21.0.6, Maven 3.9.11, JUnit 5.11.4 and Python 3.14.3.
The two implementation commits are `26c3f65b` and `3bf780f2`, based on `0fa59569`.
The package regression and the Python regressions for the review findings failed with the original code.

- `python3 tools/corpus/test_compare_hosts.py` passed 25 tests.
- `python3 tools/corpus/test_merge_scorecards.py` passed 82 tests.
- `./mvnw verify -pl org.hl7.fhir.uml.core -Dtest='ClassIndexBound1411Test,ClassParserTest,ObjectParserTest,DottedTailsTest' -Dsurefire.failIfNoSpecifiedTests=false`
  passed 76 tests.
- `./mvnw verify` passed all four reactor entries. Core reported 1,153 tests with 17 skipped, CLI reported 7 tests,
  and conformance reported 138 tests with 12 skipped. The checkout had no corpus. Maven logs are under
  `target/decision-1413/`, with per-test reports under each module's `target/surefire-reports/`.

The Linux and Windows corpus runs remain with the owners under decision 1397.
