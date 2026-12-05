# 1406 Class budget review fixes, round 3: the direct parse polls the deadline

Date: 2026-12-05. Implementation session (stored official output and feature cases only; the oracle was not run). Inputs: the two
independent reviews of decision [1400](1400-class-budget-review-fixes.md) (Opus and Sol: approve with fixes). Each fix was
reproduced first. The new tests were run on the previous code and failed for the reason given in the table.

| Finding | Fix |
|---|---|
| 1. (Important, Opus; predates 1400) The direct class and object parses ignored the block's deadline, and every lookup copied the enclosing packages' ids. A quoted package name of 200,000 `x`, two classes and 19,000 `A --> B` took 26 s to parse, and the direct render returned the budget error only after that. | Both direct parses poll the deadline at every statement. A parse that ends at or after the deadline is the block's budget error, and no other family is tried (section 1). Lookups no longer build `prefix(group) + name` (section 2). Two quadratic steps in the scene's set-up also went: they made the same input overshoot the budget once the parse was fast (section 3). Decision 1400's "the parse is linear now" is corrected in place. |
| 2. (Important, Sol) Family dispatch hid the new name limit. A class body holding `\|x\|` sent the block to the activity fallback, which dropped the class parser's limit error and reported `Syntax Error?`. | `ClassParseResult.limitExceeded()` marks a size-limit failure, and the fallback reports it (section 4). |
| 3. (Important, Sol) With the deadline already passed, rendering `class A` still measured three texts before the budget error. | The renderer reads the deadline before the directive replay, before the object conversion, before the scene measures anything and before the furniture (section 5). |
| 4. (Nit, Sol; Opus nit 2) The title tests depended on wall-clock margins: a wake-up 20 ms after a timestamp taken before the source was built, and 60,000 skinparam lines that had to reach the title within 2 s. | A thread-scoped test clock (`LayoutClock`) drives expiry. The title tests no longer sleep or depend on the machine's speed (section 6). |

## Result

Measured on the development machine (Apple M4 Max, JDK 21), with the reviewers' inputs and a 2 s budget. Same-JVM runs, the
second of two.

| Input | Before: parse alone | Before: render | After: parse alone | After: render |
|---|---:|---:|---:|---:|
| class: package of 200,000 `x`, `class A`, `class B`, 19,000 `A --> B` (343 KB) | 19.6 s, 43.5 GB allocated | 19.4 s, budget error | 57 ms, 44 MB | 2.0 to 2.5 s, budget error |
| object: the same with `object`, 6,500 links (246 KB) | 2.2 s, 5.0 GB | 8.8 s, budget error | 17 ms, 15 MB | 0.7 to 1.3 s, image (in budget) |

The object input now draws within its budget, because its time went into copying ids in the parse and the scene, not into
the layout. The class input's remaining overshoot (up to about 0.5 s) comes from the polling granularity of the layout and of
the family probes before the class parse (activity, sequence, description). Those probes do not poll the deadline: open point 1.

`./mvnw verify` and the corpus run pass. All 1699 corpus cases match the baseline field by field (see Verification).

## 1. The direct parses poll the deadline

- `UmlRenderer.classBlock`, `noteOnlyBlock` and `objectBlock`, and the class parse that `descriptionBlock` uses to decide an
  erroneous description block, call `ClassParser.parse(pr, lim, end)` and the new `ObjectParser.parse(pr, lim, end)`. `end` is
  the block's absolute deadline (decision 1400).
- A parse that has passed the deadline stops at the next statement. The renderer then reads the deadline. If it has passed
  (a timed-out parse, or one that finished after the deadline), the block's result is "The layout time budget was exceeded" at
  the `@start` line, with no image. The block is treated as handled, so no other family is tried. This is what
  `classOverride` already did for the fallback.
- `ObjectParser` has the class parser's mechanism: a private `TimedOut` that its `RuntimeException` handler re-throws, and the
  public overload with a deadline turns it into an error. Its overloads without a deadline are unchanged.
- `noteOnlyBlock` used to parse the block twice: once to check that it holds only notes, then again in `classBlock`. It now
  draws from the one parse. The parse is deterministic, so the result is the same.

## 2. Lookups find ids by group and name

**Before.** `find`, `findExact`, `refId`, `lookup`, `noteTarget`, `ensureGroup`, group declarations and `create` built
`prefix(g) + name` for the current group and for every enclosing group. Each built string copies the group's id. A package id
of length L with n references cost O(n * L) time and allocation: 43.5 GB for the input above, although the ids themselves are
bounded by the name limit (decision 1400).

**After.** `org.hl7.fhir.uml.graph.QualifiedIds` is an index of the map's ids that both parsers keep in step with their entity,
node and group maps, as they keep `DottedTails`:

- A key stands for the text `head + "." + tail` (`tail` alone when the head is empty) without copying it. An id added with the
  group it was created in, when the id is that group followed by a dot, has the group as its head. Any other id is kept
  whole (empty head). A lookup key is `(group, name)`.
- Keys hash as `String.hashCode()` of the text they stand for, `h(s + t) = h(s) * 31^|t| + h(t)`, using the strings' cached
  hashes. They compare as the text: when both heads are the same string object (the usual case, because the parsers hand
  group ids around instead of rebuilding them) only the tails are compared, otherwise the texts are compared character by
  character. So `find(g, name)` returns exactly the id equal to `prefix(g) + name`, whatever group the id was created in. This
  includes ids made under `set separator none`, quoted dotted names, `.A`, `A.` and `a..b`.
- `Key` implements `Comparable<Key>` consistently with `equals`. Colliding hashes therefore fall back to the `HashMap`'s
  ordered bins, as they do for a map of strings.
- A dotted reference walked part by part (`lookup`: `prefix(...prefix(prefix(g) + p0)...) + pn`) becomes one lookup of
  `(g, joined(g, parts))`. `joined` reproduces the chain, including that a part with nothing before it (an empty group and
  only empty parts so far) adds no dot.
- Where an id is built (`create`, `ensureGroup`, group declarations), an existing group's or entity's id is reused, so only
  a new id is copied, and a new id is counted against the name limit.

The map stays the authority: the index only maps a `(group, name)` to an id string, which is then looked up in the map. A
removal (a class replaced by its package) also removes the index entry.

**Equivalence.** I reran the differential fuzz of decision 1400 with a new harness: 200,000 random inputs, seeds 1 to 200,000,
two thirds class and one third object. Half were grown statement by statement so the parse stays valid. Names were drawn from
`A`, `b.A`, `.A`, `A.`, `a..b`, `""`, `Aa`/`BB` (equal `String` hashes), `AaBB`, `::` ports and dotted paths. The inputs also
used `set separator none`/`::`/`.` mid-diagram, packages and namespaces (nested, reopened, quoted), aliases, notes and links.
Outcomes: class 87,903 CLASS, 31,878 ERROR, 13,553 NOT_CLASS; object 42,687 OBJECT, 17,543 ERROR, 6,436 NOT_OBJECT. The
outcome, model and issues of every run were compared with the pre-1394 scans (`1234547a^`) and with the parsers before this
change (`HEAD` at `451f6904`). **0 differences against either.**

Planted bugs, 40,000 runs each:
- `joined` dropping the empty-group rule: 248 differences.
- Comparing tails only, whatever the heads: 7,193.
- Ignoring the group: 40,000, and the parser looped forever on a group that had become its own parent.
- `remove` doing nothing, ignoring the creation group, and skipping the dot check: 0 differences. These cannot change a
  result: the map stays the authority, and the parsers always pass a group that is the id's real prefix. `QualifiedIdsTest`
  covers the dot check directly.

**Bound.** A lookup now costs O(length of the name), plus O(length of the group id) only when the two heads are equal strings
but different objects. Group ids are now reused wherever one exists, so that case is rare, and it is bounded per statement
by the name limit, with the parse polling the deadline between statements.

## 3. Two quadratic steps in the scene

With the parse fast, the class input spent 5 s in `ClassScene.associationTargets()` and the object input 2 s in the link
drawing. Both built a string from the link's end ids for every link: a `left + "\0" + right` pair key, and the `"e:" + id` key
of the creation numbers. Both are drawing set-up, so the class fallback had the same cost.

- The pair map is skipped when the diagram has no association class. Its key is a `Pair` record that compares the two ids,
  in either order, without joining them (`Comparable` for colliding hashes). The loop polls the scene's clock.
- `endNumber(id)` keeps the creation number of each link end, so the `"e:"`/`"n:"`/`"g:"` key is built once per id instead of
  once per link. The link drawing loop polls the scene's clock.

Neither change alters the output: the same numbers and the same pairs are found. The joined pair key was ambiguous only for
ids containing NUL, which the preprocessor does not produce.

## 4. A size limit survives family dispatch

`ClassParseResult` has a fourth component, `limitExceeded`. A three-argument constructor keeps the old calls. The class parser
sets it for its three limit failures: elements, nesting depth and the name limit. `classOverride` (the fallback of a rejected
activity) reports the class parser's issue as it stands, at its line and with no image, when the class parse failed on a
limit. Before, it returned false and the activity's error (`Syntax Error?`) was reported. A syntax error of the class parser
still gives way to the activity's error, as before.

The direct path already reported the class parser's errors. `descriptionBlock`, where an erroneous description block is
offered to the class parser, is unchanged: it reports the description error unless the class parser accepts the block. A
limit failure there is an open point (3).

## 5. No drawing work after the deadline

- `ClassRenderer.render` reads the deadline before the directive replay, again before the scene is built, after the scene
  (layout and drawing), before the furniture (which measures the title and legend), and after the SVG writer as before.
- `ClassScene.build()` starts with `checkDeadline()`. Its periodic `checkTime()` read the clock only every 16 entities, so up
  to 15 boxes were measured after expiry.
- `ObjectRenderer.render(..., deadline)` returns the budget error before converting the diagram. The new
  `ClassRenderer.passed(deadline)` and `ClassRenderer.budgetExceeded(pre)` give it the class renderer's check and error.

Within a stage, work started before the deadline can still measure text after it. A stage is bounded by its own polling, and
its result is discarded.

## 6. A controllable clock for the deadlines

`org.hl7.fhir.uml.layout.LayoutClock.nanoTime()` is `System.nanoTime()` unless `LayoutClock.with(clock, body)` has set a clock
for the current thread. This follows the pattern of the codebase's other scoped thread-local contexts (`WrapContext`,
`SpriteSet.within`). The class and object deadline reads use it: the parsers' polls, `UmlRenderer`'s fallback checks,
`ClassScene` and `ClassRenderer`. A supplied clock must be on the `nanoTime` scale. The test clock adds a controlled offset to
the real one, so the components that still read `System.nanoTime()` (the layout engine's own slices, the other families) only
see less time pass. The block's `end` is still counted from `System.nanoTime()` at the start of the source.

## Tests

`ClassLayoutBudgetTest` uses a `TestClock`: real time plus an offset that grows at the first read, by a step at every read,
or when a `Gate` measurer is reached. The budget is 60 s, so real time never decides a test.

- `aDirectClassParseStopsAtTheDeadline` / `aDirectObjectParseStopsAtTheDeadline`: a 2,000-character package, two elements
  and 5,000 links, with the clock moving 60 ms per read. The test asserts the budget error at line 1, no image, no measurer
  call, and at most expiry + 3 clock reads (expiry at read 1,000). On the previous code: an image came back.
- `aClassLimitFailureIsNotHiddenByTheActivityFallback`: with `maxExpandedChars` 512, a 90-character package and seven
  classes. The direct block and the block with a `|x|` class body both report the name limit at line 7, with no image, on the
  public render path. On the previous code the second block reported `Syntax Error?` at line 3.
- `anExpiredDeadlineMeasuresNothing`: a counting measurer sees 0 calls from `ClassRenderer`, `ObjectRenderer` and the public
  path (direct class, direct object, and the fallback, which is skipped with the activity's issues as decision 1374 F3 says).
  On the previous code: 3 calls.
- The title tests (`aClassDrawingFinishedAfterTheDeadlineIsNotReturned`, the object and fallback variants,
  `aFailureAfterTheDeadlineIsTheBudgetError`, `issuesFromBeforeTheRendererStayWithTheBudgetError`,
  `aLaterBlockReportsAtItsOwnFirstLine`) move the clock past the budget when the title is measured. Nothing sleeps.
- `theTimeBeforeTheSceneCountsAgainstTheBudget`: the clock moves 0.6 of the budget at its first read (in the class parse) and
  0.6 more at the title: no image. With 0.3 at the title, the image is returned.
- `aDirectClassDiagramWhoseLayoutRunsOutOfTimeFailsWithNoImage` and `manyFlatLinksStopNearTheBudget` keep real time on
  purpose. They check that a real layout stops near a real budget, with margins of 60x and 4x on the elapsed time.
- `ClassParserTest.referencesInALongPackageDoNotCopyItsName` and the object variant: a 20,000-character package and 2,000
  links, below 60 MB / 40 MB allocated (464 MB / 157 MB before, 6 MB / 4 MB now). `aLimitFailureIsMarkedAsOne`.
- `QualifiedIdsTest`: exact matches against joined strings over random groups and names with dots and colliding hashes,
  removal, a group that is not the id's prefix, and `joined` against the prefix chain.

## Choices not covered by the plan

- **A test seam in the library.** `LayoutClock` is public because the parsers, the scene and the renderer are in different
  packages. It is thread-confined and scoped, and does nothing unless a caller installs a clock.
- **All three size limits are typed**, not only the name limit. The elements and nesting limits were hidden behind the
  activity error in the same way.
- **Scene changes.** Section 3 goes beyond the parse because the reviewers' input still overshot by 5 s without it. I kept it
  to the two steps that the profile showed.

## Verification

- `./mvnw verify`: `BUILD SUCCESS`. Core has 1130 tests (17 skipped), cli 5, conformance 116 (12 skipped).
- `UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw verify`: `BUILD SUCCESS`. Core has 1130 tests (1 skipped), cli 5,
  conformance 116 (1 skipped).
- `python3 tools/corpus/merge_scorecards.py` (no `--approve`, run against the main checkout's corpus): exit 0. The union equals
  the committed baseline: 1699 cases, T0 1699, T1 1696, T2 1658 + 40 accepted, T3 1014. All 1699 cases match the baseline
  field by field (`rendered`, `images`, T0 to T3, `t3Score`, `t3Status`, `level`). The family rows are unchanged.
- The first two commits were each built and tested on their own with the focused tests (`ClassParserTest`,
  `ObjectParserTest`, `QualifiedIdsTest`, `ClassLayoutBudgetTest`, `ClassRendererTest`, and `GraphDispatchTest` and
  `UmlRendererTest` for the second).

## Open points (owner questions)

1. **Description, state and legacy activity diagrams drawn directly** still draw a degraded layout when their layout runs out
   of time (decisions 1394, 1400). Their parsers, and the activity, sequence and description probes that run before the class
   parse on every block, do not poll the deadline. Whether these families follow the class contract is an owner question.
2. **The id length limit shares `Limits.maxExpandedChars()`** (decision 1400). The owners may prefer a dedicated limit or a
   different value.
3. **A class limit failure inside `descriptionBlock`.** When the description parser errs and the class parser fails on a
   size limit, the description error is still reported. Whether the limit should win there too (as on the activity fallback)
   is open. No corpus file is near any limit. **Decided** by decision
   [1411](1411-class-index-bound-and-description-limit.md): the class parser's size-limit failure wins.
