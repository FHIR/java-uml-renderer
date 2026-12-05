# 1328 Error parity: score the unscored error files, compare error lines, order the C4 error

Date: 2026-12-03. Status: step A and decision 3 implemented by decision 1332; step B open (owners). Evidence: [spec/errors.md](../spec/errors.md), the 41
stored oracle `error`/`no-diagram` corpus runs, 116 oracle probes, 83 kept as `testdata/features/errors/ERR-*`.
Builds on [decision 1316](1316-scorecard-coverage.md) ("Not covered"). Plan section 5: T0 is "100%" of the files the oracle
renders and "an error where the oracle reports one"; WP-5.7 adds "with a line number that matches".

## Findings that shape the decisions

- All 41 files already agree on status (41 of 41). The first error line agrees on 22 of 23 error files.
- 18 of the 41 (8 error, 10 no-diagram) are in no suite, because the suites select by manifest type or by the oracle's image
  family, and an error file has no image. T0 is therefore not run on them.
- T0 compares status and image names only. A line number that differs is invisible to every scorecard.

## Decisions (proposed)

1. **Step A: an `ErrorSuite` selects by oracle status.** The corpus entries are the non-duplicate manifest rows whose stored
   `oracle.json` status is `error` or `no-diagram` and that no other suite selects: manifest type not `class`, `object`,
   `newact`, `state` or `oldact` (equivalently, not in `ClassSuite.classEntries`, `ObjectSuite`'s, `ActivitySuite`'s `newact` and
   `GraphFamilySuite`'s entries). Today this is exactly the 18 files. It renders them as `ClassSuite.renderSource` does (a
   source with no image and no error is recorded as `no-diagram`), compares with the unchanged comparator and writes
   `scorecard-corpus-errors.json`. `merge_scorecards.py` needs no change (it unions `scorecard-corpus*.json` and fails on
   a double-counted file). The same suite runs the `testdata/features/errors` cases (floor T0 69 of 83: 14 differ in status, 2 more in the
   line only, all in the table in spec section 6; a first run sets T1/T2 floors).
   Baseline effect: cases 1681 to 1699, T0 1678 to 1696; T1, T2 and T3 rise by 18 each because an error case passes those tiers
   vacuously, as the 23 scored error cases already do. `rendered` stays 1658, which is the denominator plan section 5 means
   for T1 to T3; report ratios over `rendered`. No tier and no tolerance changes.
2. **Step B (needs the owners' sign-off, since it tightens T0): compare the first error line.** Suites write the errors into
   `result.json` as `errors: [{line, message}]` (today only the text of `notes`), and the comparator fails T0 when both sides are
   `error`, the oracle's first error has a line greater than 0 and ours has a different first line. Messages are not compared.
   Rationale: plan section 8 WP-5.7 requires matching lines and nothing measures it. Cost: one corpus file fails until the
   C4 change below lands (`api-logical-overview`: 26 against 25). If the owners decline, the lines stay a documented property
   checked by the `ERR-*` cases' `official/oracle.json` and a unit test.
3. **C4 and any unsupported library: report its error after the other preprocessor errors.** The preprocessor keeps going past
   an unsupported `!include <lib/...>` (the include expands to nothing), collects the errors it finds, then appends the library
   error. If it finds none, the library error is the result, at its line. The oracle has the C4 library, so the first error
   it reports after a C4 include is the later one; this order reproduces that without supporting C4 (decision 1300 stands).
   Not done: dropping the library error when another exists (the author still needs to know C4 is unsupported).

## Not decided here

- The ranked renderer repairs (spec section 6, "Order of repair") are an implementation session's to schedule.

## Message wording

Short functional messages may match the oracle. Longer messages use our own wording. See
[decision 1414 item 12](1414-owner-answers-after-m7.md#decisions) and [decision 1424](1424-diagnostic-wording.md).
The oracle's assumed diagram type is unscored.
