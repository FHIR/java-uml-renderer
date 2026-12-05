# 1400 Class budget review fixes: a linear tail index, one absolute deadline

Date: 2026-12-05. Implementation session (stored official output and feature cases only; the oracle was not run). Inputs: the two
independent reviews of decision [1394](1394-class-layout-budget-error.md) (Opus: approve with two nits; Sol: reject on one
blocker, one important finding and one nit). Each fix was reproduced first: the new tests were run on the previous code and seen
failing, except where noted.

| Finding | Fix |
|---|---|
| 1. (Blocker, Sol) The 1394 tail index copied and hashed every dotted tail of a new id: one quoted package id, or a literal id under `set separator none`, of length n with n/2 dots cost O(n^2) time and memory before the next deadline check. | The tail index is a trie of dot-separated segments that refers to the ids' own text (section 1). The resolution is unchanged (200,000 differential fuzz runs, 0 differences). The ids of a diagram also count against the expanded text limit, because an id holds its packages' ids (section 2). |
| 2. (Important, Sol; Opus nit 1) The direct class path computed the time left before family dispatch and the scene started a fresh timer with it after parsing and set-up; a 350 ms budget returned an image at 356 ms where the fallback returned the budget error, and a measurer that threw after expiry gave an internal error. | One absolute deadline, the block's end, goes from `UmlRenderer` through `ClassRenderer`/`ObjectRenderer` into `ClassScene`. It is read before anything is returned, and a failure after it is the budget error (section 3). |
| 3. (Nit, Sol) The title tests could pass before the title was measured (100 ms budget). | A gate measurer records that it was reached; every title test asserts it (section 3, tests). |
| 4. (Nit, Opus) errors.md 11 said "the result is one error", but issues from before the renderer stay alongside it. Also a missing blank line in `ObjectParserTest`. | Kept the behaviour, fixed the spec, and added a test for both paths. Added the blank line (section 4). |
| 5. (Open, own report) Description, state and legacy activity diagrams drawn directly still draw a degraded layout on timeout. | Not changed: an owner question (open points). |

## Result

`./mvnw verify` and the corpus run pass, and all 1699 corpus cases match the baseline field by field, T3 scores included
(see Verification). No corpus file comes near the new name limit or any of the budget paths.

## 1. The tail index is a segment trie

**Before (1394).** `entityTails`/`groupTails`/`nodeTails` were `HashMap`s keyed by `id.substring(p + 1)` for every dot `p`. One
id of n characters with n/2 dots made n/2 strings of average length n/2: 102 MB allocated for a 20,000-character id, 391 MB for
40,000, out of memory (4 GB heap) at 200,000. `ObjectParser` had the same index. The pre-1394 scans had no such cost, but were
quadratic in the number of names.

**After.** `org.hl7.fhir.uml.graph.DottedTails`, shared by both parsers:

- A trie of the ids' dot-separated segments, read from the end. `a.b.C` lies on the path `C -> b`, and the node at depth j stands
  for the tail of the last j segments. `id.endsWith("." + name)` holds exactly when `name`'s segments (split at every dot, empty
  segments included) are the id's last segments and the id has at least one more. That is the node of `name`, so the lookup
  walks `name`'s segments from the last.
- A node is its segment `text[from, to)` inside the text of the id that created it, plus a precomputed hash. No tail and no
  segment is copied. A node with one child keeps it in a field; a map is made at the second child. The map keys are of the one
  class `Node`, which implements `Comparable<Node>`, so a bin of colliding hashes becomes a tree.
- **Ordered** (class entities): each node keeps the ids of its tail in the order added (one id inline, a `LinkedHashSet` from the
  second), and `remove` takes an id out of each of its nodes. The first id of the node is the first live id, in the order of
  `entities`, that ends with the tail, as the old scan found. A removed and re-added id goes last, as in the `LinkedHashMap`.
  `only(tail)` is the id when exactly one has the tail.
- **First-only** (class groups, object nodes and groups, which are never removed): each node keeps its first id and a flag for
  "several". `first` gives the object scan's answer, and `only` gives the unique-package rule's answer (`null` for none or several,
  where the `AMBIGUOUS` marker was before).
- `relationEnds` (class `hasRelation`) is unchanged: a set of whole ids.

**Complexity.** Adding an id of length L with d dots walks d segments. It hashes and compares each one once (O(L) characters in
all) and creates at most d nodes of constant size. A lookup of a name of length m costs O(m). A shared tail is walked, not copied.
Many ids with one last segment share one node, whose set holds one entry per id. A miss is found at the first segment that
differs, never by looking at every id with the tail. A removal walks the id once. So time is O(total length of the ids and names
looked up), and memory is O(total number of dots in the ids) plus the ids themselves. Colliding segment hashes cost at most
O(log k) comparisons each, as for every other string-keyed map of the parsers.

**Equivalence.** A differential fuzz compared the parse results (`String.valueOf` of the whole `ClassParseResult` /
`ObjectParseResult`) of the new parsers with the pre-1394 scans (`git show 442171ae^:...`) and with the 1394 substring index
(`b0cd73c0`). The fuzz ran 200,000 random inputs: seeds 1 to 200,000, two thirds class, one third object. Half the inputs were
grown statement by statement so the parse stays valid (about 54 % of all runs parse to a diagram). Names were drawn from
`A`, `b.A`, `.A`, `A.`, `a..b`, the empty name, `Aa`/`BB` (equal `String` hashes) and `::` ports. The inputs also used
`set separator none`, `::` and `.` switched mid-diagram, nested and reopened packages, classes replaced by their package, aliases
and links. **Result: 0 differences against either.** Three planted bugs in the trie were caught: `remove` doing nothing (4
differences in 4,000 runs), `only` ignoring "several" (339) and `first` returning the last id (852).

**Measured** (parse only, allocated bytes of the parsing thread, development machine: Apple M4 Max, JDK 21, `-Xmx4g`). "pre"
is the pre-1394 scan, which builds no index, so its column is the floor.

| Input | pre | 1394 | 1400 |
|---|---:|---:|---:|
| one class id of 20,000 characters (10,000 dots) | 4 MB, 20 ms | 102 MB, 117 ms | 4 MB, 21 ms |
| one class id of 40,000 characters | 4 MB | 391 MB, 378 ms | 5 MB |
| one class id of 200,000 characters | 10 MB | out of memory after 3.9 GB, 3.5 s | 15 MB, 27 ms |
| one class id of 1,000,000 characters | 38 MB | out of memory | 61 MB, 59 ms |
| one package id of 1,000,000 characters, a class in it | 64 MB | out of memory | 110 MB, 90 ms |
| one object id of 40,000 / 1,000,000 characters | 5 / 38 MB | 388 MB / out of memory | 6 / 61 MB |
| 100,000 ids ending `.C`, then 100,000 references `Qi.C` that match none | stopped after 300 s | 535 ms | 543 ms |
| 25 / 50 ids sharing one tail of 20,000 characters | 20 / 38 MB | 2.4 / 4.9 GB, 4.6 s | 47 / 96 MB, 100 ms |

(The 100,000-miss row allocates 1.8 GB in both index versions; that is the parse of 200,000 statements, not the index.)

## 2. Ids count against the expanded text limit

Checking the complexity argument showed a related problem that predates decision 1394. An id holds the ids of its packages
(`prefix(group) + name`), so the total length of the ids is not linear in the text. A quoted package name of 200,000 characters
with 2,000 classes in it is 220 KB of source but 400 MB of ids: the pre-1394 parser allocated 9.2 GB for it. The trie is linear
in the ids, about 46 bytes per dot, so it multiplies that cost. With 200 classes the pre-1394 parser allocated 970 MB, while
the trie without a limit ran out of memory at 8 GB.

`ClassParser` and `ObjectParser` now add the length of every new entity, node and group id to a count. Once the count passes
`Limits.maxExpandedChars()` (the most characters one block may have after expansion, 4 Mi by default), the parse fails like the
element limit. The error is "The names in the diagram add up to more than 4194304 characters" at the line of the element that
passes the limit, and the block has no image. The ids and their index are then linear in the allowed text, whatever the
nesting. At the limit (a package of 200,000 characters and 19 classes, 1.9 million dots of ids) the parse allocates 199 MB
against 107 MB for the pre-1394 scan. The 200- and 2,000-class inputs now stop at the 20th class with that error (108 MB,
0.1 s). No corpus file comes near the limit (the corpus run below shows no movement).

## 3. One absolute deadline for the direct class path

**Before.** `renderParsed` computed `left = budget - (now - start)` before the activity, sequence and description probes.
`ClassScene` then set `deadline = nanoTime() + left` when it was constructed, after the class parse and the renderer's set-up.
The fallback (`classOverride`) used the absolute `end = start + budget` (decision 1374 F3). The probes, the parse and the
directive replay were therefore not charged on the direct path. A measurer exception after the deadline was caught as "internal
error while drawing the class diagram".

**After.**

- `renderParsed` computes the block's `end` once. `classBlock`, `classDrawn`, `objectBlock` and `noteOnlyBlock` take it, and the
  fallback passes the same `end`.
- `ClassRenderer.render(..., long deadline)`, `ClassRenderer.renderObjects(..., long deadline)` and
  `ObjectRenderer.render(..., long deadline)` are new overloads. The overloads without a deadline count the budget from their own
  call, as public API for callers that have no block deadline. `ClassScene` takes the deadline in its constructor
  (`ClassScene.deadlineFrom(limits)` for the old ones).
- `ClassScene.checkDeadline()` still runs after the layout. `ClassRenderer` reads the deadline again after the SVG is written,
  before the size check and before returning an image (the title, legend and furniture are measured before that).
- A `RuntimeException` or `StackOverflowError` caught by `ClassRenderer` once the deadline has passed is the budget error. Within
  the budget it is still the internal error.
- The error is the 1394 contract: `The layout time budget was exceeded` at the block's `@start` line, no image, and no issue from
  the renderer. The fallback is unchanged in behaviour: its scene now has the exact `end` instead of the time left counted from
  the scene's start, and its own checks around the drawing are as they were.
- The direct parse does not poll the deadline (the fallback's parse does). *Corrected by decision
  [1406](1406-class-budget-review-fixes-3.md):* the claim that "the parse is linear now" was wrong (open point 2 below: every
  lookup copied the enclosing packages' ids, so a long package name with many references took 26 s to parse). The direct
  class and object parses poll the block's deadline since 1406, and their lookups no longer copy the ids.

Decision 1394's "Budget measured from the scene's start" is marked superseded.

## 4. Issues from before the renderer

On both paths, the budget error drops the renderer's issues (the drawing's warnings), and the fallback also drops its class
parse's issues. Issues added to the block before the renderer runs stay: the preprocessor's (an unknown `!pragma`, sprites) on
both paths and, on the direct path, those of the parse and of the probes before it (the class parser reports none today). These
issues describe the source, not the drawing, and every other render error of that path keeps them too, so the code is
unchanged and the spec now says so. `issuesFromBeforeTheRendererStayWithTheBudgetError` pins this for both paths.

## Tests

- `DottedTails` through the parsers. `ClassParserTest`: `oneIdOfManyDotsIsIndexedInLinearMemory` (400,000 characters, below
  400 MB allocated and 10 s; the tail `x.y` resolves to the long id, `q.y` does not), `idsSharingALongTailAreIndexedInLinearMemory`
  (50 x 20,000 characters, below 1 GB), `manyIdsWithOneLastSegmentAndManyMissesAreLinear` (50,000 + 50,000, below 5 s),
  `theNextMatchTakesOverWhenTheFirstIsReplacedByItsPackage` (removal hands the tail to the next id) and
  `aLongPackageNameWithManyClassesStopsAtTheNameLimit`. `ObjectParserTest`: the first two and
  `aLongPackageNameWithManyObjectsStopsAtTheNameLimit`. The memory bounds use the thread's allocated bytes, not wall-clock time,
  with margins of 4 to 25 times. With the 1394 parsers, the test JVM ran out of heap on this set.
- `ClassLayoutBudgetTest`. A `Gate` measurer replaces the sleeping one: on the first text holding `SLOW` it records that it was
  reached, then waits a fixed time or until a given instant, and optionally throws. All title tests use a 300 ms budget and a
  400 ms wait, and assert the gate was reached.
  - `theTimeBeforeTheSceneCountsAgainstTheBudget`: 60,000 skinparam lines and a 2 s budget. The title wakes 20 ms after the
    block's end.
  - `aFailureAfterTheDeadlineIsTheBudgetError`: direct class, fallback and object.
  - `aFailureWithinTheBudgetIsStillAnInternalError`.
  - `theRendererKeepsTheDeadlineItIsGiven`: a passed deadline with a 60 s budget in the limits.
  - `issuesFromBeforeTheRendererStayWithTheBudgetError`.

  On the previous renderer code, `theTimeBeforeTheSceneCountsAgainstTheBudget` returned an image and
  `aFailureAfterTheDeadlineIsTheBudgetError` returned the internal error. `theRendererKeepsTheDeadlineItIsGiven` needs the new
  overload. The others pass on both versions and pin the contract.

## Choices not covered by the plan

- **The limit for ids is the expanded text limit.** No new `Limits` field: the ids of a block are bounded by the characters
  that block may expand to. A separate limit would need an API change without an owner asking for one.
- **No lazy chains.** A chain of nodes holding one id (the package part of an id whose last segment no other id shares) could be
  kept unexpanded until another id walks into it. That would make the at-limit case above O(number of ids) instead of
  O(number of dots). The name limit already bounds the worst case, so the simpler trie was kept.

## Verification

- `./mvnw verify`: `BUILD SUCCESS`. Core has 1095 tests (17 skipped), cli 5, conformance 107 (12 skipped).
- `UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw verify`: `BUILD SUCCESS`. Core has 1095 tests (1 skipped), cli 5,
  conformance 107 (1 skipped).
- `python3 tools/corpus/merge_scorecards.py` (no `--approve`, run against the main checkout's corpus): exit 0. All 1699 cases
  match the committed baseline field by field (`rendered`, `images`, T0 to T3, `t3Score`, `t3Status`). T0 1699, T1 1696, T2 1658
  + 40 accepted, T3 1014 of 1699 (the decision 1398 metric). Family rows are unchanged.
- The first commit (the trie alone) was also built and tested on its own (`ClassParserTest`, `ObjectParserTest`,
  `ClassLayoutBudgetTest`).

## Open points

1. **Description, state and legacy activity diagrams drawn directly** still draw a degraded layout when their layout runs out of
   time (decision 1394 open point 1). The owner decision names the class diagram only. Whether these families follow is an
   owner question.
2. **Long ids still cost copying time.** With ids bounded, a reference inside a package of a long name still builds
   `prefix(group) + name` for each enclosing package on every lookup (transient strings, quadratic time in the worst case within
   the limits). This predates decision 1394 and is not part of the index. A per-group lookup table would remove it.
3. **The name limit is new behaviour** for hostile inputs only (section 2). The owners may prefer a dedicated limit or a
   different value.
