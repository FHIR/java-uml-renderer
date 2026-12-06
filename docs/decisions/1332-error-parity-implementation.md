# 1332 Error parity implementation (WP-5.7): ErrorSuite, first-line test, six renderer repairs

Date: 2026-12-03. Status: implemented. Implements [decision 1328](1328-error-parity-spec.md) step A and decision 3, and the
ranked repairs of [spec/errors.md](../spec/errors.md) section 6. Step B (a first-line comparison in T0) is **not** taken: it
tightens T0's definition, which is the owners' call (D16).

## Decisions

1. **`ErrorSuite` (conformance module, test sources).** Corpus entries are the non-duplicate manifest rows whose stored oracle
   status is `error` or `no-diagram` and whose manifest type is not `class`, `object`, `newact`, `state` or `oldact` (the types the
   other suites score). It renders them as `ClassSuite.renderSource` does (a source with no image is recorded `no-diagram`), compares
   with the unchanged comparator and writes `scorecard-corpus-errors.json`; `merge_scorecards.py` needed no change. The 83 `ERR-*`
   cases run the same way (`scorecard-features-errors.json`). Baseline: cases 1681 to 1699, T0 1678 to 1696, T1 1615 to 1633, T2 1486 to
   1504, T3 1678 to 1696; `rendered` stays 1658 (the 18 pass T1 to T3 vacuously, like the 23 already scored error cases). No tier or
   tolerance changed. Floors: corpus 18 of 18 at T0; cases 82 of 83 at T0 (the one that differs is `ERR-07-c4-include-only`, the
   accepted C4 loss).
2. **First error line is a test, not a tier.** `ErrorSuiteTest` asserts that our first error line equals the oracle's for the 23
   corpus error files (the oracle's first error line greater than 0) and for every `ERR-*` case the oracle rejects at a line
   (except `ERR-07-c4-include-only`, where the oracle does not reject). This checks plan WP-5.7 "a line number that matches" without
   changing T0.
3. **An unsupported library is reported after later preprocessor errors.** `!include <lib/file>` of a library the reference tool
   ships and we do not bundle (`C4`, `material`, `aws`, ...; `StandardLibrary.isUnsupportedLibrary`) expands to nothing; the error is
   remembered and appended after the block's other preprocessor errors (or alone if there are none). An unknown library name stays an
   immediate error. `api-logical-overview` now reports line 26 like the oracle. C4 is still not supported (decision 1300).
4. **Class bodies.** In the class parser a body left open at the end of the block (class, abstract class, enum, interface; the object
   parser likewise for object and map bodies) is a syntax error at the line of its opening `{`, and a body with text after the `{` on the
   opening line (`class A { +x }`) is a syntax error at that line. `class A {}` and `class A { }` stay accepted. Open packages,
   namespaces, rectangles and similar groups stay accepted. Not changed: an object body written on one line (no oracle evidence).
5. **`skinparam <name>` with no value** is a syntax error at its line in the sequence, class, object, description, state, legacy
   activity and new activity parsers (`SkinparamReader.isNameOnly`). Block openers (`skinparam x {`) and valued forms are not affected.
   Mindmap, WBS and data blocks were not changed (no case).
6. **Unbalanced `(`.** The description parser's `( ... )` form requires the parenthesis to be closed counting nested pairs, and a statement
   that starts with an unbalanced `(` is an error at its line even before a diagram family is established.
7. **`@startuml` inside an open block** is ignored by the block splitter (it is neither content nor a new block); line numbers
   are unaffected.
8. **Unknown block kind** (a kind in none of the reference tool's documented block kinds, `UmlRenderer.KNOWN_KINDS`) is an error
   at line 0, as the oracle's generic failure; a documented kind we do not render (salt, gantt, ...) keeps its start line and "not yet
   supported".

## Not matched

- `ERR-07-c4-include-only`: the oracle has the C4 library and renders; we report an error (decision 1300, accepted).
- Salt and Gantt blocks (out of scope, `testdata/corpus/baseline/exceptions.md`).

## Message wording

Short functional messages may match the oracle. Longer messages use our own words. See
[decision 1414 item 12](1414-owner-answers-after-m7.md#decisions) and [decision 1424](1424-diagnostic-wording.md).
The oracle's assumed diagram type is unscored.
