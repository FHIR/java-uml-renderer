# 1411 Class and object id index bound, the description path's size limit, and the internal clock

Date: 2026-12-05. Implementation session (stored official output and feature cases only; the oracle was not run). Inputs: the
final whole-range reviews of decisions 1394, 1400 and 1406 (Sol: reject pending fixes; Opus: approve with fixes). Each
finding was reproduced first. The new render-path tests fail on the previous code for the reason given in the table.

| Finding | Fix |
|---|---|
| 1. (Important, Sol) The dotted-tail index could exhaust a constrained heap within the text limit. The parsers counted the ids' characters against `maxExpandedChars` (4 Mi), but the trie takes a node and a membership for each dot, so millions of entries fit: one id of 4,000,000 dots, or 20,000 ids of 195 dots each. | The ids' dot-separated parts are counted, before they are indexed, against `maxExpandedChars / 8` (524,288 by default). Passing it is a typed size-limit failure at the element's line. The index polls the parse's deadline every 4,096 parts within one id (section 1). |
| 2. (Nit, Opus) A class size-limit failure was hidden behind a description diagram's error: when both parsers rejected a block, `descriptionBlock` reported the description's error (decision 1406 open point 3). | The class parser's size-limit failure wins, as on the activity fallback (section 2). Open point 3 of 1406 is decided by the owners' instruction in the review brief. |
| 3. (Nit, Opus) `layout.LayoutClock` is public API. | Its Javadoc marks it internal, outside the supported API (the package `org.hl7.fhir.uml`), with `with` as a test seam. A new test shows that a clock set in one thread is not seen by another and is removed after an exception (section 3). |

## Result

Measured on the development machine (Apple M4 Max, JDK 21) with the class and object parsers called directly at the default
limits, `set separator none` and quoted names (so a dot does not make a package). Allocation from
`ThreadMXBean.getCurrentThreadAllocatedBytes`, the second of two runs in the same JVM. "Heap" is the smallest of 32, 48, 64,
128, 256 and 512 MB with which the parse finished.

| Input (about 4 Mi characters) | Index entries before | Before | After |
|---|---:|---|---|
| one class, a name of 4,000,000 dots | 8.0 M | 204 MB allocated, 256 MB heap | the parts error at line 2: 12 MB, 18 ms |
| 19,990 classes `"x<i>" + 195 dots` (shared tails: each tail holds every id) | 3.9 M | 402 MB, 256 MB heap | the parts error at line 2,676: 61 MB, 43 ms |
| 19,990 classes `195 dots + "x<i>"` (a new node at every dot) | 7.8 M | 256 MB, 256 MB heap | the parts error at line 2,676: 34 MB, 20 ms |
| the same three for objects | 8.0 M / 0.02 M / 7.8 M | 204 / 47 / 235 MB | the parts error: 12 / 31 / 31 MB |

The worst inputs that stay **within** the new bound (2,674 ids of 196 parts, or one id of 524,286 dots) parse in 20 to 70 ms,
allocate 27 to 62 MB and finish in a 32 MB heap. Their index holds at most 2 entries per part, about a million.

## 1. The ids' parts are bounded before they are indexed

**Before.** `countName` counted each new id's characters against `maxExpandedChars`. The indexes then allocate per part, not
per character: `DottedTails` a node (for a new tail) and a membership (an ordered index keeps every id of a tail in a
`LinkedHashSet`) for each dot, and `QualifiedIds` one key for each id. Ids of one-character or empty segments fit about one
part per character into the text limit.

**After.** `org.hl7.fhir.uml.graph.NameBudget` replaces the two parsers' `nameChars` counters:

- A new id is counted before it is indexed (`putEntity`, `putNode`, `putGroup`, as before). Its characters are checked
  first, with the message as before. Then its parts, one more than its dots (`a.b.C` 3, `a..b` 3, `.` 2), are added to the
  diagram's total. When the total passes `maxParts = max(1, maxExpandedChars / 8)` the element is an error at its line: "The
  names in the diagram have more than 524288 dot-separated parts". The class parser marks it `limitExceeded()` (decision
  1406), so family dispatch reports it. The object parser reports it as it reports its other limits.
- Counting the dots costs one pass over the id, which the character limit already bounds.
- Both counts only grow. An id removed (a class replaced by its package) and added again is counted again, so the nodes it
  left in the trie are bounded too.
- Each part costs the indexes at most one `QualifiedIds` key (the id's first part) or one trie node and one membership (each
  dot). `DottedTails.entries()` counts the nodes created and memberships added.

**Why `/ 8`, and why no new `Limits` field.** Decision 1400 tied the id characters to `maxExpandedChars` instead of adding a
limit, and the brief asked for a minimal API change: the bound is derived, so a caller who raises the text limit raises it in
proportion. At the default the indexes stay at a few tens of megabytes, and the diagram must already have more than half a
million name parts, at least a million characters of names, before it is refused. No corpus file is near it (the corpus run
below is unchanged). A legitimate diagram of short names in deep packages has more parts per source character than its text
suggests, because an id repeats its packages. Its ids' characters grow in the same way, so it meets the character limit at a
similar size.

**The deadline inside one id.** `DottedTails.add(id, poll)` runs the parser's deadline poll every 4,096 parts. The parse
already polls at every statement, but one id of half a million parts is a single statement. A poll that throws (`TimedOut`)
leaves the index unfinished, and the parse that owns it ends with the budget error.

**Equivalence.** I reran the differential fuzz harness of decision 1406 (seeds 1 to 200,000, two thirds class and one third
object, half grown statement by statement) against the pre-1394 parsers (`442171ae^`), and a second run with dot-heavy names
and groups added (`a.a.a.a.a.a.a.a`, `"x....y"`, `"....."`, `"a.a.a.a.a"`, a 13-part name, `"q.r.s.t.u.v.w"`, and packages
`a.a.a.a`, `"a.a.a"`, `s.t.u`, `"...."`). The outcome, model and issues of every run were compared.

- Original names: class 87,903 CLASS, 31,878 ERROR, 13,553 NOT_CLASS; object 42,687 OBJECT, 17,543 ERROR, 6,436 NOT_OBJECT.
  **0 differences.**
- Dot-heavy names: class 94,756 CLASS, 27,828 ERROR, 10,750 NOT_CLASS; object 46,334 OBJECT, 15,149 ERROR, 5,183 NOT_OBJECT.
  **0 differences.**
- A planted bug (the trie drops each id's membership under its last segment) gave 6,764 differences in 40,000 runs, so the
  harness reaches the index.

## 2. The class size-limit failure wins on the description path

`UmlRenderer.descriptionBlock`, when the description parser errs, offers the block to the class parser. If the class parser
accepts the block, it is drawn as a class diagram (unchanged). Otherwise the description's error was reported. Now a class
parse that failed on a size limit (`limitExceeded()`: elements, nesting, id characters or id parts) is reported instead, at
its line, with no image. A class syntax error still gives way to the description's error. `classOverride` and `classBlock`
already reported the limit, so no family's reading now hides it.

## 3. `LayoutClock` is internal

The class stays public: the renderer (`org.hl7.fhir.uml`), the class and object parsers (`graph.clazz`, `graph.object`) and
the scene read it, and Java has no narrower access across packages without a module descriptor, which the library does not
have. Its Javadoc now has an `@apiNote`: not part of the supported API (the package `org.hl7.fhir.uml`, see the user
documentation), public only for those readers, `with` a test seam that may change. The tests that drive it live in
`org.hl7.fhir.uml` and cannot move to `layout` without moving the render helpers they share.

## Tests

- `DottedTailsTest` (new): the entry counter (nodes and memberships, ordered and first-only, removal does not lower it, at
  most two per dot), `add` polling every 4,096 parts and stopping when the poll throws, `NameBudget.parts` and `maxParts`,
  characters checked before parts, and the worst shared-tail input fed through the default budget: it is refused at 2,674
  ids and the index holds at most 2 × 524,288 entries.
- `ClassIndexBound1411Test` (new), all on the public render path:
  - `classIdPartsAreBounded` / `objectIdPartsAreBounded`: with `maxExpandedChars` 800 (100 parts), an id of 99 parts and
    `B` draw; 99 parts and `"b.c"` are the parts error at line 4 with no image. Before: an image.
  - `theWorstIdIsRefusedBeforeItIsIndexed`: one class or object named by 4,000,000 dots at the default limits (with an 8 Mi
    source limit) is the parts error at line 3. Before: an image, after a 4-million-node trie.
  - `aLongIdPollsTheDeadline`: a clock that is past the deadline only from the first read made inside `DottedTails`. One id
    of 12,000 parts is the budget error at line 1 with no image. Before: nothing polled inside the index, and an image came
    back.
  - `aClassLimitFailureIsNotHiddenByADescriptionError`: a 90-character package of seven interfaces and a description syntax
    error at line 11, with `maxExpandedChars` 512: the name limit at line 7. Before: `Syntax Error?` at line 11.
    `aDescriptionErrorStillWinsOverAClassSyntaxError` keeps the old case.
  - `thePartsLimitSurvivesTheActivityFallback`: the parts error with a `|x|` class body.
- `ClassParserTest.aLongPackageNameWithManyClassesStopsAtTheNameLimit` and the object variant: the dotted
  200,000-character package now stops at the parts bound at line 6 (100,001 parts per id), and an undotted one of the same
  length still stops at the character limit at line 21.
- `LayoutClockTest` (new): a clock is seen only inside `with`; a thread started inside `with` reads the real clock; an
  exception restores no clock at the top and the outer clock when nested. These pass on the previous code too: they pin the
  guarantee the reviewer asked to verify.

## Choices not covered by the plan

- **A derived bound, not a `Limits` field** (section 1). The owners may prefer a dedicated limit: open point 1.
- **The object parser has no `limitExceeded`.** Its limit failures are reported directly, and no fallback reads object
  diagrams, so nothing could hide them.

## Verification

- Focused: `DottedTailsTest`, `ClassIndexBound1411Test`, `LayoutClockTest`, `QualifiedIdsTest`, `ClassLayoutBudgetTest`,
  `ClassParserTest`, `ObjectParserTest`.
- `./mvnw verify`: `BUILD SUCCESS`. Core has 1151 tests (17 skipped), cli 7, conformance 134 (12 skipped).
- `UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw verify`: `BUILD SUCCESS`. Core has 1151 tests (1 skipped), cli 7,
  conformance 134 (1 skipped).
- `python3 tools/corpus/merge_scorecards.py` (no `--approve`, against the main checkout's corpus): exit 0. The union equals
  the committed baseline: 1699 cases, T0 1699, T1 1696, T2 1658 + 40 accepted, T3 1014. All 1699 cases match the baseline
  field by field (`rendered`, `images`, T0 to T3, `t3Score`, `t3Status`, `level`).
- The SHA-256 digests of all 1681 corpus images equal those of a corpus run of the base commit (`809f314c`) on the same
  host: the output is byte-identical.
- The first commit does not pass on its own: `ClassParserTest` and `ObjectParserTest` used a dotted 200,000-character
  package for the character limit, and the parts bound now stops it at line 6. The fourth commit adapts them (the dotted name
  for the parts bound, an undotted one for the characters). The history was not rewritten.

## Open points (owner questions)

1. **The id parts bound is derived from `Limits.maxExpandedChars()`** (`/ 8`), as the id characters are (decision 1400, open
   point 2 of 1406). A dedicated limit or a different ratio is the owners' choice.
