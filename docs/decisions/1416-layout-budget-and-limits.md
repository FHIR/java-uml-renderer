# 1416 Layout budget for the other graph families, and the id limit's own field

Date: 2026-12-05. Implementation session (feature cases, stored official output and unit tests only; the oracle was not
run). Inputs: owner decision [1414](1414-owner-answers-after-m7.md) items 1 to 3, the open points of decisions
[1394](1394-class-layout-budget-error.md), [1406](1406-class-budget-review-fixes-3.md) and
[1411](1411-class-index-bound-and-description-limit.md), and questions 1 to 3 of
[1409](1409-m7-hardening-round-status.md#owner-decisions-needed). Every new test that can fail on the base revision
(`ce055516`) was run there and failed; item 3 was already in place, see section 3.

| Owner item | Result |
|---|---|
| 1. Description, state and legacy activity diagrams drawn directly fail with the budget error, as class diagrams do; their parsers and the probes before the class parse poll the block deadline | Done (section 1) |
| 2. The class and object id limit gets its own `Limits` field, default unchanged | `Limits.maxIdChars`, 4,194,304 (section 2) |
| 3. A size limit of the class parser wins over the description parser's error | Already the behaviour since decision 1411; two more tests (section 3) |

## 1. The budget error for description, state and legacy activity diagrams

**Before.** `DescriptionScene`, `StateScene` and `OldActivityScene` gave the layout engine `limits.layoutBudget()`
counted from the start of the layout, and drew a degraded layout with the warning "the layout time budget ran out; a
simpler layout was used". Their renderers did not read the clock after the layout, so a drawing finished after the
block's deadline was returned. The activity, sequence, description, state and legacy activity parsers did not read the
clock at all, so the probes that run on every block before the class parse were unbounded by the deadline.

**After.** The class contract of decisions 1394, 1400 and 1406 holds for the three families:

| | |
|---|---|
| Severity, message | error, `The layout time budget was exceeded` |
| File, line | the block's file, the block's `@start` line |
| Images | none for the block |
| Other issues | none from the renderer (the drawing's warnings go with the drawing); parse warnings and the preprocessor's issues stay |

- `UmlRenderer` passes the block's one absolute deadline `end` to `descriptionBlock`, `graphBlock` and the description
  parse of `classOverride`, as it already did for the class and object paths.
- `DescriptionRenderer`, `StateRenderer` and `OldActivityRenderer` have a new overload with a `long deadline`. They read
  it before the directive replay, before the scene, after the scene, around the furniture and after the SVG writer
  (`GraphFrame.finish` has a deadline overload for the state and legacy activity furniture). A failure caught after the
  deadline is the budget error, not an internal error. The overloads without a deadline count the budget from their own
  call, like the class renderer's.
- The scenes take the deadline. `build()` reads it first, polls it every 16 steps of their measuring loops (elements and
  links; for the state scene also its quadratic classification and numbering loops), gives each layout only the time
  left (`LayoutClock.left`), and reads it again after each layout.
- A layout that degrades within the budget is still drawn. It now carries the class warning "a step of the layout reached
  its limit; a simpler layout was used", because the old text ("the layout time budget ran out") can no longer be true:
  a layout that runs out of time is the error.
- Each parser has a `parse(PreprocessResult, Limits, long deadline)` overload. It polls the deadline at every statement
  (and the description parser inside a quoted name that spans lines). Once the deadline has passed it returns an error
  ("The layout time budget was exceeded", line 0), as `ClassParser` does. The overloads without a deadline do not poll.
- The probes: the activity parser polls at every line of its four detection passes (`usesStartToken`, `decides`,
  `bulletStatement`, `LegacyActivity.detect`) and of its parse. The sequence parse polls at every statement.
  `ActivityRenderer` and `SequenceRenderer` have deadline overloads that pass the deadline to their parse only. Their
  layouts keep their own budgets and messages ("layout budget exceeded" at line 0, decisions 1369, 1390).
- `UmlRenderer` reads the deadline after each probe that did not draw. Past it, the block's result is the budget error
  at the `@start` line, and no other family is tried. For the activity probe, `ActivityRenderer` returns that error
  marked `timedOut`. For the sequence probe, any outcome other than a drawn sequence diagram is replaced by the budget
  error once the deadline has passed. Before, the description, class, state and legacy activity attempts ran next, and
  the class parse (which polled since 1406) usually ended with the same budget error.
- `LayoutClock` gains `NO_DEADLINE`, `check(deadline)` (throws `LayoutClock.Expired`), `left(deadline)` and
  `after(budget)`. Every parser that polls rethrows `Expired` past its catch-all for internal errors.

**Within the budget nothing changes.** The only behaviour on the in-budget path that the code reads differently is the
layout's budget: the time left until the deadline instead of the block's remaining budget counted from the layout's
start. The layout engine uses the budget only to decide when to degrade, so a layout that finishes in time is the same.
The conformance module's feature-case snapshot comparison (`ours/`, `./mvnw verify` below) passes without
`-Dconformance.approve`, so those images are byte-identical, and every existing in-budget test passes unchanged.

### Expectation changed

`ClassLayoutBudgetTest.anExpiredDeadlineMeasuresNothing`: the block `class C0 { |x| }` with a clock past the deadline
from its first read. Before: `Syntax Error?` at line 2, then the budget error (the activity probe ran to its error, then
the class fallback was skipped, decision 1374 F3). Now: the budget error alone, because the activity probe polls the
deadline and stops at its first line. Decision 1374 F3 itself is unchanged: when the activity parse ends in time and the
deadline passes before the fallback, the activity's error comes before the budget error
(`GraphBudget1416Test.aRejectedActivityWhoseFallbackHasNoTimeKeepsItsError`).

## 2. `Limits.maxIdChars`

**Before.** `NameBudget` counted the characters of a diagram's class and object ids against `maxExpandedChars`
(decision 1400), and their dot-separated parts against `maxExpandedChars / 8` (decision 1411). Lowering the text limit
lowered the id limit, and the other way round.

**After.** `Limits.maxIdChars()` with `withMaxIdChars(int)`, validated positive like the other fields, default
`4 << 20` (4,194,304), listed in the Javadoc of `Limits.defaults()` and in the limits table of the user guide's error
model. `NameBudget` reads it for the characters and derives the parts bound from it: `max(1, maxIdChars / 8)`, still
524,288 by default. `maxExpandedChars` bounds only the expanded text. The messages are unchanged.

**Why the parts bound follows the new field.** Decision 1411 derived the parts from the same limit as the characters,
because both bound the same indexes. The owners asked for the coupling to the text limit to go, so both id bounds now
follow `maxIdChars`, and neither moves when `maxExpandedChars` does. A caller who raises the id limit raises the parts
in proportion, as before.

Tests that set the id limit through `maxExpandedChars` now set `maxIdChars`, with the same values and expectations:
`ClassIndexBound1411Test` (the parts cases, the package before a class, the description and activity fallbacks),
`ClassLayoutBudgetTest.aClassLimitFailureIsNotHiddenByTheActivityFallback`, `DottedTailsTest.partsCountTheSegments`
and `theBudgetCountsCharactersThenParts`, and `ClassParserTest.aLimitFailureIsMarkedAsOne`.

## 3. The class size limit inside `descriptionBlock`

Decision 1411 already made `descriptionBlock` report the class parser's size-limit failure instead of the description
parser's error (`c.limitExceeded() ? c.issues() : d.issues()`), with the names-limit test
`ClassIndexBound1411Test.aClassLimitFailureIsNotHiddenByADescriptionError`. Question 3 of 1409 predates that
decision. No code changes were needed. `DescriptionFallbackLimit1416Test` adds two blocks that the description parser
rejects at their last line:

- a package named by 101 dot-separated parts: with `maxIdChars` 800 the parts limit at the package line, at the defaults
  the description's `Syntax Error?`;
- an interface named by 101 parts (it sits in 100 packages): the nesting limit at its line at the defaults, the
  description's `Syntax Error?` with `maxNestingDepth` 200.

Both pass on the base revision, as expected. Both fail when `descriptionBlock` is changed back to report the
description's error. Blocks led by `set separator none` or `scale -3` do not reach that branch: the description parser
leaves them to the class parser, which reports the limit directly.

## Tests

- `GraphBudget1416Test` (new, 9 tests):
  - `aDrawingFinishedAfterTheDeadlineIsNotReturned`: a measurer moves the clock past the budget when the title is
    measured. The description, state and legacy activity diagrams give the budget error at line 1 with no image.
    Before: an image.
  - `theProbesAndParsersPollTheDeadline`: a clock that is past the deadline from the first read made inside one class
    (`ActivityParser`, `SequenceParser`, `DescriptionParser`, `StateParser`, `OldActivityParser`). Each ends the render
    with the budget error before anything is measured. Before: nothing in them read the clock, and an image came back.
  - `theScenesPollTheDeadline`: the same for the three scenes.
  - `aLongDiagramStopsNearTheDeadline`: 5,000 links in each family, the clock moving 60 ms per read. The render stops
    within 3 reads of the expiry, with no measurer call. Before: an image.
  - `aLayoutThatRunsOutOfTimeFailsWithNoImage`: 2,000 components or states and 6,000 random links in real time, with a
    150 ms budget. The budget error comes back in well under the 10 s bound. Before: an image and the old warning.
  - `aLaterBlockReportsAtItsOwnFirstLine`, `theRenderersKeepTheDeadlineTheyAreGiven` (the new overloads; a passed
    deadline measures nothing), `withinTheBudgetTheDiagramsStillDraw` and
    `aRejectedActivityWhoseFallbackHasNoTimeKeepsItsError` (both pass on the base revision too: they pin what must not
    change).
- `IdCharsLimit1416Test` (new, 3 tests): a 512-character text limit leaves the id limit alone (the diagram draws), a
  512-character id limit holds under an 8 Mi text limit, and the parts bound follows `maxIdChars`, not
  `maxExpandedChars`. All three fail with `NameBudget` reading `maxExpandedChars`.
- `LimitsTest.theIdLimitIsItsOwnField` (new): default, the other `with` methods keep it, `withMaxExpandedChars` does
  not move it, non-positive values are refused.
- `DescriptionFallbackLimit1416Test` (new, 2 tests): section 3.

## Choices not covered by the plan

- **The probes stop with the renderer's budget error.** A probe that passes the deadline does not know the block's
  family, so the error is the renderer-level one at the `@start` line. This also applies to an activity or sequence
  diagram whose own parse passes the deadline. Their layout errors keep their own text.
- **The sequence probe.** After a sequence attempt that did not draw, the deadline is read once. Past it, the budget
  error replaces whatever the attempt returned, including the sequence layout's own "layout budget exceeded". Before,
  the class attempt that followed reported the same budget error in nearly every case, because its parse polled the
  deadline.
- **Polling granularity.** The parsers poll at every statement or line (one clock read, a few tens of nanoseconds). The
  scenes poll every 16 steps, like `ClassScene`. The layout engine keeps its own `Deadline`, which reads
  `System.nanoTime()` directly.
- **The degraded-layout warning text** changed for the three families (section 1). It is an issue message, not part of
  the image. No test or snapshot holds the old text.

## Verification

Run on 2026-12-05 on macOS arm64 with JDK 21 and Maven 3.9.11 (wrapper), without the corpus (no corpus run: the
orchestrator runs it at integration).

- Focused: `GraphBudget1416Test`, `IdCharsLimit1416Test`, `DescriptionFallbackLimit1416Test`, `LimitsTest`,
  `ClassLayoutBudgetTest`, `ClassIndexBound1411Test`, `DottedTailsTest`, `ClassParserTest`, `ObjectParserTest`.
- Base revision: the new tests were run in a separate worktree at the parent commit (with the one test that needs the new
  overloads removed, since it cannot compile there). Every case of every new test failed there, apart from the two
  pinning tests named above and section 3.
- `./mvnw verify -pl org.hl7.fhir.uml.core`: `BUILD SUCCESS`, 1169 tests, 17 skipped.
- `./mvnw verify`: `BUILD SUCCESS` for all four reactor entries. Core has 1169 tests (17 skipped), cli 7, conformance 138
  (12 skipped), against the AGENTS.md baseline of 1154 (17 skipped), 7 and 138 (12 skipped): 15 new core tests. The
  log is under `target/decision-1416/`.

## Follow-ups for the final docs pass

- `docs/features.md`, the hostile-input row (R10): description, state and legacy activity diagrams over the layout
  budget now fail like class diagrams. The family probes poll the block deadline. The id limit is `Limits.maxIdChars`.
- `docs/handover/` code map: `LayoutClock` (now also `check`, `left`, `after`, `Expired`) and the deadline overloads of
  the description, state, legacy activity, activity and sequence parsers and renderers.
- AGENTS.md test counts grow by 15 in `core` (1169 without the corpus).
- The CLI package can expose `Limits.maxIdChars` alongside the other limits (owner item 8).

## Review fixes

The review of the sections above found one blocker, three important findings and a nit. Each is fixed below.

1. **Blocker: multi-line statements did not poll.** The parsers checked the deadline once per statement, so a reader of
   continuation lines, blocks, bodies or notes ran to its end past the deadline. Examples: an activity action of many
   lines, `ref over` and `skinparam` blocks in sequence diagrams, `legend`/`skinparam`/`style`/`sprite` blocks, bracket
   bodies and notes in description diagrams, and `SharedStatements` and `NoteReader` blocks in state, legacy activity
   and object diagrams.
   - Fix: `LayoutClock.polled(lines, deadline)` wraps a parser's line list in a read-only view whose every `get` checks
     the deadline.
   - Where it is used: the activity probe and parse, and the sequence, description, state, legacy activity, class and
     object parsers, which all read their lines through it. Every loop that reads a line therefore polls, whatever
     reads it. The per-statement checks and the deadline parameters of the probe helpers are gone.
   - The scenes now also poll inside the description note loops (measuring, note links, nodes of links, note boxes) and
     inside the dividers loop of `StateScene.number()`.
   - `GraphBudget1416Test.aDeadlineInsideAMultiLineStatementStopsTheParse` covers 11 paths. For each, the clock goes past
     only once the multi-line reader is on the stack, and the block then draws nothing and has the budget error at its
     `@start` line. Each body draws without errors when the clock is not moved.
   - `aLongDiagramStopsNearTheDeadline` now moves the clock only at reads made inside the family's own parser
     (description, state, legacy activity), so it fails if that parser does not poll.
2. **Important: decision 1374 F3 was lost when the deadline passed right after a completed activity rejection.** Before,
   that rejection became the budget error alone. `ActivityParser.Result` now has a `timedOut` component (a three-argument
   constructor keeps the old form, set to false). Only an `Expired` caught in the parse sets it.
   - `ActivityRenderer`'s deadline overload returns a completed rejection as it is.
   - `UmlRenderer` reads the clock before the class fallback: past the deadline, the result is the activity's issues
     followed by the budget error.
   - `aRejectedActivityKeepsItsErrorWhenTheDeadlinePassesRightAfterItsParse` turns the clock past at the first read made
     outside the activity parser after the parser has read it, wherever that read is. The existing F3 test covers expiry
     on the read in `UmlRenderer`.
3. **Important: a huge `Duration` threw.** `Duration.toNanos()` overflows past about 292 years, so `Duration.ofDays(200_000)`
   made the direct description, state and legacy activity overloads throw `ArithmeticException`.
   - Fix: `LayoutClock.nanos(Duration)` clamps the budget to `Long.MAX_VALUE / 4` nanoseconds (about 73 years), and
     `LayoutClock.after(Duration)` adds it to the clock. A null budget means the same.
   - The same overflow was there before this decision, at every other site that turned the budget into nanoseconds.
     These now use the clamp too: `UmlRenderer` (the block's share and its deadline), `ClassScene.deadlineFrom`,
     `Preprocessor`, `DataRenderer`, `SequenceLayout.deadlineFor` and the `ActivityLayout` constructor.
   - `aHugeBudgetStillDraws` covers the three direct overloads, the class renderer, and the public path for the
     description, state, legacy activity, class, object, sequence, activity, mind map and JSON families.
4. **Important: documentation.**
   - `docs/features.md` row SEC-02 cites this decision and `maxIdChars`, and no longer says that the three families draw
     a simpler layout.
   - The parts bound is stated as `max(1, maxIdChars / 8)` in `docs/spec/errors.md` and `docs/user/error-model.md`.
   - The activity and sequence statements now say exactly what is true, checked by
     `theActivityAndSequenceLayoutsKeepTheirOwnBudgets`. Both layouts' own deadlines are set when their drawing starts,
     after the block's. A drawing that finishes after the block's deadline but within its own budget is returned with its
     image. A sequence layout that runs out is always past the block's deadline too, so through `UmlRenderer` it is the
     budget error at `@start`, and the sequence message "layout budget exceeded" is not reachable there. An activity
     layout that runs out keeps "layout budget exceeded" at line 0.
   - `docs/user/syntax-activity.md` now says which legacy diagrams are which: one with `(*)` is a graph-family diagram,
     and one with quoted names only is drawn by the activity layout.
5. **Nit:** `LayoutClock.left(deadline)` now throws only when the clock is past the deadline, as `check` and `passed`
   do, and returns zero when the deadline is now (`theTimeLeftAgreesWithTheCheck`).

The polling granularity choice above changes accordingly: the parsers poll at every line read, which is one clock read
(a few tens of nanoseconds) per read.

Changed expectations: none in existing tests. `aLongDiagramStopsNearTheDeadline` was rewritten as the review asked. The
`PastInside` helper now takes frames as `class` or `class#method`, and all of them must be on the stack.

Verification of the review fixes, on the same host and toolchain as above:

- `./mvnw verify`: `BUILD SUCCESS` for all four reactor entries. Core has 1174 tests (17 skipped), cli 7, conformance
  138 (12 skipped): 5 more core tests than the first round's 1169. The log is
  `target/decision-1416/review-verify.log`.
- Base revision (a separate worktree at the first round's last commit, with the new `GraphBudget1416Test`):
  - These tests fail there: `aDeadlineInsideAMultiLineStatementStopsTheParse` (all 11 cases, each run on its own: the
    clock is never read inside the multi-line reader), `aRejectedActivityKeepsItsErrorWhenTheDeadlinePassesRightAfterItsParse`
    (the budget error alone), `aHugeBudgetStillDraws` (`ArithmeticException`) and `theTimeLeftAgreesWithTheCheck`
    (`Expired` at the deadline).
  - These pass there, as expected: `aLongDiagramStopsNearTheDeadline`, because the per-statement polls were already
    inside the parsers, and `theActivityAndSequenceLayoutsKeepTheirOwnBudgets`, which pins documented behaviour that did
    not change.
- The AGENTS.md test count in the follow-ups above becomes 1174 in `core`.

## Second review round

The re-checks (Sol 6.2 and Opus 5.5) confirmed the first round's fixes. They found in-budget output identical over
2,067 corpus and 616 feature sources (digests and scorecards), no unpolled line reads and negligible overhead. These
were left, and are fixed or recorded here:

1. **Important (Sol): decision 1374 F3 was lost at the second read after an activity rejection.** The renderer read the
   clock once to decide whether to skip the class fallback, and `classOverride` read it again before the class parse.
   A deadline that passed between the two dropped the activity's error, although the class parser never ran.
   - Fix: one read (`until`) decides whether the fallback starts. With no time left, it is skipped with the activity's
     issues and the budget error. Otherwise `classOverride` takes the limits that read produced and starts the class
     parse with no other check.
   - A fallback that has started and then runs out of time is still the budget error alone, as in decision 1374
     (`ReviewFixes1374Test.theClassFallbackOfARejectedActivityKeepsTheBlockDeadline`).
   - `aRejectedActivityKeepsItsErrorWhenTheDeadlinePassesRightAfterItsParse` covers both timings:
     - Past at the first read after the parse: the activity's error, then the budget error.
     - Past at the second read: that read is now the class parser's, so the fallback has started, and the result is
       the budget error alone.

     At the previous commit, the second read was the check at the start of the fallback, and the test fails there.
2. **Important (Sol): the error model overstated the whole-source budget for JSON and YAML.** These blocks never read
   it. Their layout gets the whole `layoutBudget` from the moment it starts, its link-length solver simplifies when that
   runs out, and nothing is an error for time.
   - `docs/user/error-model.md` now limits the shared budget and the "no budget left" row to `@startuml`,
     `@startmindmap` and `@startwbs` blocks. A new row describes JSON and YAML, and the bound is listed in
     `docs/spec/errors.md`.
   - `dataBlocksDoNotReadTheWholeSourceBudget` pins it. A first JSON block whose title takes 300 ms of a 100 ms budget
     is drawn, and so are a YAML and a second JSON block after it. A class block after them is the budget error at its
     `@startuml` line.
   - This is documentation of existing behaviour; the code is unchanged.
3. **Nit (Opus): a zero time left meant the default 30 s.** `LayoutOptions.withBudget` ignores a zero duration, so at a
   deadline that was exactly now, the description, state and legacy activity scenes ran on the default budget.
   - Fix: `LayoutClock.left` now returns at least one nanosecond while the deadline has not passed.
   - `aFrozenClockAtTheDeadlineLeavesTheLayoutNoTime` covers the three direct renderers with the clock frozen at the
     deadline: each draws the simpler layout, with its warning. It fails at the previous commit.
   - `theTimeLeftAgreesWithTheCheck` now expects one nanosecond at the deadline instead of zero. This is the one changed
     expectation, in a test added by the first review round.
4. **Recorded, not changed: activity and sequence between the parse and the drawing (Sol).** An activity or sequence
   parse that accepts the block inside the budget, with the clock passing the deadline before the drawing starts, is
   drawn under the family's own layout budget and returned with its image: nothing reads the block's deadline in
   between. Owner item 1 covers description, state and legacy activity only, and these two families keep their own
   layout budgets by design.
   - Reproductions: `start`, `:a;`, `stop` and `Alice -> Bob : hi`, with a test clock past the deadline from the end of
     their parse on (`anActivityOrSequenceParsedInTimeIsDrawnAfterTheDeadline`).
   - Owner confirmation possible: should activity and sequence also stop at the block deadline between the parse and
     the drawing?
5. **Recorded: one huge element overshoots (Opus, nit 2).** The deadline is read between lines and between scene steps,
   not inside one element's measuring or layout. A single huge element overshoots it by the time it takes: 45 to 67 ms
   were measured for one note of 90,000 lines before the budget error. It is a known bound in `docs/spec/errors.md`.

Verification: `./mvnw verify` gives `BUILD SUCCESS` for all four reactor entries. Core has 1177 tests (17 skipped), cli
7, conformance 138 (12 skipped): 3 more core tests than the first review round's 1174. The log is
`target/decision-1416/review2-verify.log`. With the previous commit's `UmlRenderer` and `LayoutClock` put back, three
tests fail: `aRejectedActivityKeepsItsErrorWhenTheDeadlinePassesRightAfterItsParse`,
`aFrozenClockAtTheDeadlineLeavesTheLayoutNoTime` and `theTimeLeftAgreesWithTheCheck`. The other two new tests pin
documented behaviour that did not change: `dataBlocksDoNotReadTheWholeSourceBudget` and
`anActivityOrSequenceParsedInTimeIsDrawnAfterTheDeadline`.
