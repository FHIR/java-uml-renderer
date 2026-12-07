# 1441 A total time budget, a limit of their own for JSON and YAML blocks, no catching of OutOfMemoryError, and SOURCE_DATE_EPOCH

Date: 2026-12-07. Owner request, from items 4 and 5.2 of a first-pass external review.

## Context

The reviewer found:

- the default layout budget is 30 s per source file, with nothing across a whole IG, so a hostile IG gets 30 s times
  its number of diagrams;
- JSON and YAML blocks run with `NO_DEADLINE` in `renderAll`;
- nothing limits memory directly, and the library catches `OutOfMemoryError` and turns it into an issue. Inside the
  publisher's JVM that hides memory exhaustion and lets the build carry on in a possibly damaged state;
- `%date` makes output depend on when the build ran unless the host fixes the clock.

## Decision

1. **`RenderBudget`, a total budget shared by many renders.** `RenderBudget.startingNow(Duration)` fixes an absolute
   deadline on the monotonic clock. The caller passes it to `RenderRequest.budget` or `UmlRenderer.Builder.budget`,
   for example one budget for a whole IG build. A render that starts after the deadline returns one error
   (`TOTAL_TIME_BUDGET_EXCEEDED`, line 0) and no image. During a render the deadline is a thread-local **cap**
   (`LayoutClock.capped`): every deadline `LayoutClock` hands out (`after`) or reads (`check`, `passed`, `left`,
   `polled`), and every one `Regex.within` sets, is at most the cap, `NO_DEADLINE` included (a few call sites skip
   the clock for a `NO_DEADLINE` of their own and poll the cap at their next check). The cap is a hard one
   (`LayoutClock.hardCapped`). Since a step polls the clock only between pieces of work, a block can finish after the
   deadline; so after each block the renderer checks the total budget, and a block that finished after it has no
   image. That block's time budget errors, and the one added when it reported none, are `The total time budget was
   exceeded` with `TOTAL_TIME_BUDGET_EXCEEDED`; an earlier block's own budget error keeps
   `TIME_BUDGET_EXCEEDED`. A render started from another render's
   include resolver starts with no cap (`LayoutClock.uncapped`), as it already starts with its own regex scope; it has
   its own request's budget.

   The default `Limits.layoutBudget` (30 s) is unchanged: no corpus file comes near it, and the host chooses tighter
   limits. The user guide's hosting section recommends settings for the publisher.
2. **JSON and YAML blocks have a limit of their own.** These blocks still do not share the source's budget (decision 1416),
   but each now has a deadline of `layoutBudget` from its own start, and it caps every step of the block:
   preprocessing, directive and theme scans, reading, layout, drawing and furniture. Before, each step had a fresh
   allowance of its own, and the furniture none, so a block's total had no bound. A step that passes the deadline ends
   the block with the budget error, or, where a step already had a fallback (a simpler placement, a cell or furniture
   text drawn literally), with that fallback. A fallback runs with the block's own cap lifted and the total budget's
   hard cap kept (`LayoutClock.softened`). Like the other blocks' deadlines, this one is polled: a step that finishes
   after it without a poll noticing keeps its result. Only the total budget is checked again when a block ends. The CLI test that pinned drawing past a 1 ns budget now pins the error
   (`jsonAndYamlBlocksStopAtTheirOwnLayoutBudget`).

   Other blocks keep the deadlines of decisions 1416 and 1430, including the sequence and activity layouts' own clocks
   (`sequenceDrawingCanOutliveTheBlockDeadline`). A per-block cap for them would change those pinned rules; the total
   budget bounds them.
3. **`OutOfMemoryError` is not caught.** Both error boundaries in `UmlRenderer` now catch `Exception`,
   `StackOverflowError` and `LinkageError` only. An `OutOfMemoryError`, like any other `VirtualMachineError` except a
   stack overflow, reaches the caller, who should treat it as fatal. A stack overflow is still contained: the stack has
   unwound when it is caught, and it is the expected failure for deeply nested hostile input. Memory stays bounded
   indirectly by the size, line, element, macro and output limits. `render` now "never throws for any input" except
   when the JVM itself fails.
4. **`SOURCE_DATE_EPOCH` in the CLI.** Without `--clock`, a `SOURCE_DATE_EPOCH` environment variable (decimal whole
   seconds since 1970, up to the year 9999; the reproducible-builds convention) fixes the instant `%date()` prints.
   An invalid value is a usage error (exit 2). `--clock` wins. The library reads no environment (`NoFileOrNetworkAccessTest`
   forbids `System.getenv`). A host passes a fixed `Clock` itself, and the hosting section recommends that the
   publisher read `SOURCE_DATE_EPOCH` the same way.
5. **CLI `--total-budget <duration>`.** One `RenderBudget` for all files of a run, started when rendering starts.

## Tests

- `LayoutClockCapTest`: the cap bounds `after`, `check`, `passed`, `left`, `polled` and a regex phase without a
  deadline; an inner cap never extends an outer one; `uncapped` clears and restores it; `softened` keeps only the hard
  cap.
- `ExternalReviewTest` (core): an exhausted budget draws nothing; a block that finishes after the total budget has no
  image; an earlier block's own budget error keeps its code when the total runs out later; a request's budget
  replaces the renderer's; a budget that runs out during a render keeps the
  earlier blocks' images and reports the total-budget error for the rest, the JSON block included; `RenderBudget`
  argument checks; an `OutOfMemoryError` from the text measurer propagates; another exception is still an
  `INTERNAL_ERROR` issue.
- `ExternalReviewCliTest`: `SOURCE_DATE_EPOCH` fixes the date and `--clock` wins; invalid values; `--total-budget`.
- `PhaseDeadline1430Test`, `GraphBudget1416Test` and the other budget tests pass with the code added to their
  expected issues.
