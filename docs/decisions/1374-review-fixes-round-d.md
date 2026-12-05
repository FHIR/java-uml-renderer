# 1374 Review fixes, round D (re-review of round C)

Date: 2026-12-04. Implementation session (specs, feature cases and stored official output only; the oracle was not run).
Supplements [1369](1369-review-fixes-round-c.md). Inputs: two independent reviews of the round C fixes (`bd177ac6..64a5e28b`),
combined into ten findings (F1 to F10; F11 was covered by F5 and F8). Each finding was reproduced before it was fixed: a test
written first and seen failing on the previous code (for F1 and the routing part of F3 the new tests were also run in a scratch
worktree of the previous commit; for F3 the end-to-end case was first timed with a scratch harness on the previous code).

## Result

Corpus run (`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `merge_scorecards.py`), compared case by case and image by
image with the same run on the commit before the comparator change (`053698cb`, in a scratch worktree): **no case and no image
gained or lost a tier**, and no I10 unit or unit basis changed on the 27 scaled graph files (17 declared, 3 default stroke, 3
exact, 3 unknown, 1 stroke ratio, still trusted). The ratchet, now per image as well as per row, passes; the baseline is
unchanged (no `--approve`). `./mvnw verify` is green with and without the corpus; the three Python suites are green and
`make_sample.py --check` is clean.

| Tier | pass | accepted | partial (failing) | failing, all | raw rate |
|---|---:|---:|---:|---:|---:|
| T0 | 1699 -> 1699 | 0 | 0 | 0 | 100.00 % |
| T1 | 1692 -> 1692 | 0 | 1 | 7 | 99.59 % |
| T2 | 1620 -> 1620 | 42 | 0 | 37 | 95.35 % (97.77 % without accepted) |
| T3 | 1189 -> 1189 (1148 of 1658 rendered) | 0 | 0 | 510 | 69.98 % |

The T2 and T3 family rows are unchanged (T2 graph 716 + 42 accepted of 758, rule-based 864 of 901; T3 graph 272 of 758,
rule-based 877 of 901).

## Findings

| # | Finding | Reproduced? | Fix | Test | Commit |
|---|---|---|---|---|---|
| F1 | optional long-edge dummies could still starve a sibling's required cluster column; the outcome depended on declaration order | yes: root clusters P (80,000-rank link) and Q (50,000) gave "size cap reached (cluster P spans 80001 ranks), nodes placed in a grid"; two 60,000-rank siblings likewise | a **rank pre-pass** (`LevelLayout.rankOnly`) runs every level's ranking before the natural pass and records the bands and the exact column vertices each level will build; their sum is committed (`Params.committed`) before any chain is allocated, a level releases its columns as it builds them, and a long edge draws only on `dummyBudget - committed` (it degrades to DIRECT first). A column set that cannot fit the pool ends the layout at once with the existing cap issue. The natural and second runs reuse the pre-pass ranking (no extra ranking cost); the second run restores the committed figure it started with. The per-level ancestor reservation of 1369 is removed | `LayoutPropertiesTest.siblingClusterColumnsAreReservedWhateverTheDeclarationOrder` (both orders, same edges laid out), `twoSiblingClustersWithLongLinksKeepTheirColumns`; the 1367/1369 huge-input tests unchanged and in time | `4c3ffad0` |
| F2 | a short legacy activity could return after its deadline (the clock was read every 256th poll) | yes: one link, a measurer sleeping 80 ms per width, 100 ms budget: an image came back | `Clock.check()` reads the clock at once at layout entry, after the ranking (which degrades rather than fails) and before returning | `ReviewFixes1367Test.aShortLegacyActivityChecksItsDeadlineBeforeReturning`; the 40,000-link test now requires `timedOut()`, the exact layout message and a parse that fits the budget, so an earlier exit naming "budget" no longer passes it | `889cf880` |
| F3 | a rejected activity's class fallback ran past the deadline (a duration computed before parsing; routing never polled) | yes: `class C0 { \|x\| }` and 40,000 quoted links, 300 ms budget: 28.2 s, in `ClassParser.Run.find` (the quadratic suffix match) and then routing | `UmlRenderer.classOverride` carries one absolute deadline (`start + budget`): before each step it takes the time left (`until`), parses the class diagram once with `ClassParser.parse(pre, limits, deadline)` (polled at every statement), and reports "The layout time budget was exceeded" instead of a drawing finished after the deadline. The routing loop of `LayeredLayoutEngine` polls the deadline; edges left after it are straight lines between the box centres (degraded), as in the grid fallback. Nit: a fallback skipped for lack of time reports the budget error with the activity's parse errors (`skippedFallbackIssues`) | `ReviewFixes1374Test` (the 40,000-link case stops in about 0.3 s, a small fallback still draws, the skipped-fallback issues); `LayoutPropertiesTest.routingStopsOnTheDeadline` | `2cd97593` |
| F4 | malformed tier entries became whole-file waivers (an en dash before `T2:`, two adjacent paths before `— T2:`); the viewer used its own path regexp | yes (both, as tests in both tools) | `TIER_LIKE` takes files joined by `,`, `and`, `&` or nothing, and any dash-like separator (hyphen, en dash, em dash) before the tier token, so such an entry is an error that excuses nothing; the viewer marks a file-level entry for exactly `parse_entry`'s path list | `Decision1374Grammar` (en dash, adjacent paths, shared path list) | `0c99e8d8` |
| F5 | `docs/../pom.xml` and `section .` accepted; `sections 2, 3` rejected; a partial marker after the reference counted partial in the check and full in the viewer | yes (each) | a `docs/` reference must resolve inside `docs/` (no `..`, no absolute path, no symlink out); section numbers are whole (`2`, `19.3`); a comma that continues a section list is not a split; a partial marker in the reference part is an **error** (chosen over "partial in both"); `parse_entry`'s flag travels with the entry (`Waiver`) and `tier_counts`, `family_groups` and the viewer read that one flag | `Decision1374Grammar` (escapes and symlink, section lists, marker placement, one flag in both tools) | `0c99e8d8` |
| F6 | the viewer labelled a failing sequence image `T2 FAIL (exception)` from the case's graph T2 exception | yes | `build.graph_only`: an image whose family is not `GRAPH` gets the case's exceptions without T2 (an entry left with no tier is dropped; a file-level entry stays) | `test_build.Decision1374` | `5f1eb93c` |
| F7 | `family_ratchet` compared row totals per file, not images as 1369 claimed: a drop inside a failing file, or one file regressing while another improves, passed | yes (both) | per image: for a baseline case with `perImage` and the same image count, an image that passed T2 (or T3) and now fails is a regression naming the file, index, image and row; the row totals are still checked; the accounting rule of 1369 S3 (one unit per file per row) is unchanged | `Decision1374Ratchet` (inside a failing file, cancelling files, changed image count, T3) | `053698cb` |
| F8 | the I10 unit read inline link styles (`#line.bold`, `==>`) as unstyled; the stroke ratio trusted both drawings to style alike | yes (both) | the styling scan also catches any inline `#line` style, `bold` after `#`, `;` or `.`, and thick arrows `==>` / `<==` (a bold font style and a `== x ==` note line are not link styling); the ratio is used only when the exact drawing draws the natural stroke the source declares (1 unstyled, `N` for a lone flat `skinparam ArrowThickness N`); otherwise the unit is unknown (1, `layoutUnitBasis` "unknown") | `LayoutUnitTest.inlineLinkStylesAndThickArrowsAreLinkStyling`, `theStrokeRatioNeedsBothDrawingsToStyleAlike`; `arrowThicknessUnderHalfScaleIsNotReadAsUnitOne` still passes | `b02c8e90` |
| F9 | `dpi` in a `skinparam { }` block was not read before classifying a `max` form exact; a fractional target | yes (both) | `LayoutUnit.dpi` reads the block's skinparams with the library's `SkinparamReader` (flat, block, `!theme`, and relative includes inside the case root, as `DeclaredDirection` follows them), applying `dpi` only in (0, 2400] as the renderer does; `exact` compares against the floored target | `LayoutUnitTest.dpiIsReadInEveryForm`, `aFractionalTargetIsFloored` | `b02c8e90` |
| F10 | a long literal macro word was copied (lookup by `substring`, append before the check) before rejection | yes: a 900,000-character word in a called `!definelong`: 1.87 MB extra allocation | the room is checked before anything is appended; a word longer than every parameter name is not looked up, and the lookup compares in place | `MacroTest.aLongLiteralWordIsRefusedBeforeItIsCopied` (extra allocation under 512 KB, against the same source calling a short macro) | `9cd65a89` |

## The vertex budget, stated again (F1; corrects 1369)

Decision 1369 called its reservation "conservative": near the cap a long edge might go DIRECT although the columns would have
left room. That was not the whole story: it reserved only the columns of the level being laid out and of its ancestors, so a
**sibling** laid out later could find its column already spent on optional chains, and the result depended on declaration
order. Now one pool of 400,000 vertices serves the natural pass; before any chain is allocated, the rank pre-pass commits the
exact column vertices of every level (the columns the natural pass will build, not an estimate), so:

- every required column fits whenever the columns alone fit the pool, whatever the order of the levels; a column set that does
  not fit ends the layout at once with "layout simplified: size cap reached (cluster X spans N ranks)";
- optional chains share what is left, first come first served in the natural order (which long edge goes DIRECT when several
  compete for the remainder is still decided by that order; no column is);
- the second run of a cluster (1367 item 3) starts from the budget and the committed figure its natural run started with and
  gives back what it takes, so the bound of 1369 stands: under 400,000 vertices for the natural pass plus as many again for the
  second runs.

## Choices not covered by the plan

- **Pre-pass, not a running estimate (F1).** A running "committed demand" that each level adds when it finishes still lets the
  first sibling spend what a later sibling's column needs (that sibling's span is unknown until it is ranked), so the outcome would
  still depend on order. Ranking every level first costs no extra ranking: the natural run reuses the pre-pass result.
- **Fallback fails, a direct class diagram degrades (F3).** A class diagram drawn directly keeps the class family's behaviour (a
  layout that runs out of time is simplified and warned about). The class fallback of a rejected activity is a second reading of
  the block, so a drawing it finishes after the deadline is replaced by the budget error.
- **A partial marker in the references is an error (F5)** rather than read as partial by both tools: the marker belongs to the
  cause, and one place means one flag.
- **ArrowThickness is the only styling with a known natural stroke (F8).** Every other styling (block forms, style blocks,
  themes, inline styles) leaves the ratio unchecked and the unit unknown, which is reported.

## Open points

1. **Which optional long edge degrades still follows the natural order (F1).** No column depends on order any more; when several
   long edges compete for what the columns leave, the first in the natural order is laid out. Not met by any input seen.
2. **The class parser's quadratic suffix match** (`ClassParser.Run.find`, an owner point since 1367) is unchanged. It is now
   bounded by the deadline on the fallback path (F3); a class diagram of tens of thousands of entities drawn directly still
   parses without a deadline.
3. **A directly drawn class diagram that overruns its layout budget** still returns a simplified drawing (the class family's
   contract), while the fallback now fails on the deadline (F3). Whether the direct path should also fail is an owner decision.
4. Unchanged from 1369: a styled fitting form other than a lone `ArrowThickness` has no measured unit (unit 1, reported); T3
   appearance failures; the 95 % rule-based bar per family.
