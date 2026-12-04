# 1347 Fuzzing and timing, round 2 (WP-7.1 and WP-7.2)

Date: 2026-12-03. Implementation session (no oracle run; only the stored `oracle.json` times were read). Follows
[1200](1200-fuzzing-and-hostile-input.md) (fuzzing), [1201](1201-corpus-timing.md) and [1210](1210-graph-family-hostile-limits.md)
(timing, graph limits), and re-checks what [1324](1324-stdlib-implementation.md), [1315](1315-sprites-implementation.md),
[1318](1318-creole-table-implementation.md), [1325](1325-same-rank-engine.md), [1327](1327-nonlatin-implementation.md),
[1332](1332-error-parity-implementation.md), [1334](1334-note-placement-implementation.md), [1337](1337-round-3-review-fixes.md) and
[1345](1345-round-4-review-fixes.md) added. Round 1 left the state renderer ([0910](0910-state-renderer.md)) and the legacy
activity renderer ([0911](0911-legacy-activity-renderer.md)) out of the drawn families; this round drives both.

## Harness (core test scope, package `org.hl7.fhir.uml`; no new tooling)

- `FuzzInputs2`: statement pools for state (156 statements), legacy activity (118) and the features since round 1
  (145 statements: macros and `%date`, the bundled `archimate` library and the refused ones, svg sprites and icons, Creole
  tables, note placement, wrapping and scale, same-rank and long links, NBSP, zero-width, RTL, combining, surrogate and
  noncharacter text), 89 label texts, 61 preambles and 22 note bodies for the generators; `mutate` (the round 1 mutations plus statements, nesting of this round's openers, repeated statements, rewritten
  arrows); `generateState`, `generateLegacy`: structured generators (a depth stack of composites, regions, `if`/`else`
  chains and partitions, names and labels from pools), tuned so that about half of the diagrams parse and draw (a generator
  of random statements gave about 10 %: one bad line fails the whole diagram, as in the oracle).
- `RenderFuzzRound2Test`: mutated corpus files of the state family (20 seed files), of the legacy activity family (9), of the
  four graph families together (919), of sequence, new activity, mindmap, WBS, JSON, YAML and the files that draw nothing
  (1,141), mutated feature cases, and the three generators. Seed files are grouped by the `data-diagram-type` of their own
  render. `-Dfuzz.iterations` and `-Dfuzz.seed` as in 1200.
- `HostileRound2Test` (14 methods, about 400 cases): state and legacy nesting at the cap and over it (90, 100, 110 levels),
  thousands of states, links, notes, forks, choices, regions, bars, partitions and ifs, complete and star graphs, links of
  4,000 and 450,000 dashes, hidden and same-rank links (500 to 3,000 nodes), scale, dpi and `wrapWidth` extremes, 1 MB names
  and labels, NBSP, zero-width, RTL, combining, surrogate and NUL text, thousands of unclosed constructs, sprite and icon
  bombs (20,000 uses in one label, 4,000 definitions, 30,000 icons), macro bombs (recursion, doubling, 20,000 conditionals,
  date-format bombs), 2,000 includes of the library, 3,000 library elements, Creole tables (5,000 rows, a 100,000-cell
  row), note placement and flat chains in class, description and object, wrapping at width 1, 20,000 blocks, hostile text and
  urls. The helpers of `HostileResourceTest` are shared; a case over 0.7 s (two renders) is printed.
- `FuzzRunner`: the renderer uses a **fixed clock** (`%date()` reads the clock, so the repeat-render comparison failed on a
  `%date("...SSS")` label; decision 1346 made the clock injectable); an input that takes three quarters of the layout budget
  is kept below `target/fuzz/slow`; `Report.summary` names the slowest input.
- `CorpusTimingTest` also reports, per family (the diagram type of the output; legacy activity told apart by its `(*)`), the
  count, total, maximum and the oracle's total over the same files, the ten slowest, and the first render of the JVM.

## Defects found and fixed (each reproduced first; a test of the same name area keeps it)

1. **State: a pseudo state given a body threw** (`state S8 <<start>>` then `state S8 {`, also end, choice, fork, join,
   history and the ports): `NullPointerException` on the missing title, reported as "internal error while drawing the state
   diagram". `StateParser` now makes such a state an ordinary composite (kind `STATE`, stereotype kept). The oracle's
   behaviour for this input is not known (no probe); the choice only has to be defined. Found by the first generated run (round 2 default seed).
   `FuzzRegressionTest.aPseudoStateWithABodyIsAnOrdinaryComposite`.
2. **Routing grid filled cell by cell with huge boxes** (`Obstacles.build`): nested composites grow very tall (below), and each
   box went into the 64 px grid cell by cell. 100 nested composites with one transition each took 13.9 s (60 levels 0.8 s, 90
   levels 7.4 s), most of it in `build` (found by the nesting case of `HostileRound2Test`, 6.9 s for two renders at a 2 s budget). A box over 1,024 cells is now kept in a list that every query also scans; results are
   identical (the narrow phase is exact and candidates are sorted), 100 levels take 0.6 s. The corpus is unchanged.
   `FuzzRegressionTest.deepNestingOfCompositesDoesNotGrowTheObstacleGridWithTheArea` (under 5 s).
3. **Unpaired surrogates measured one by one** (`JdkTextMeasurer`, also `GlyphOutline`): the JDK takes about 1.3 ms for each
   unpaired surrogate it lays out (3,000: 3.9 s; the line limit allows 65,536: about 85 s, outside every deadline; it is the
   gap that 1200 recorded for emoji, whose real cause is this; found by the "emoji and surrogates" hostile case, 5.3 s). Each is now measured as one em (the advance the JDK gives it,
   so no width changes) and taken out of the string; a valid pair, an emoji and every other code point are untouched (a sweep
   of the code point space found no other class slower than 0.1 ms a character).
   `FuzzRegressionTest.unpairedSurrogatesAreNotLaidOutOneByOne` (20,000 in sequence, state, legacy, class, activity, mindmap).
4. **Sequence boxes: quadratic layout** (`boxChainHeight` walks the chain of enclosing boxes for every box, and so do several
   other places): 4,000 nested boxes 3.5 s, 8,000 13.5 s, 15,000 **44.5 s, over the 30 s budget with an image and no budget
   issue** (found as the slowest fuzz input of seed 202, 3.2 s for two renders: unclosed `box` lines of a mutation). The sequence parser now refuses a box nested deeper than `Limits.maxNestingDepth()` (100) with the error of the
   other families ("The diagram is nested too deeply (more than 100 levels)"). Every other sequence shape scales linearly
   (checked up to 8,000: groups, activations, notes, refs, dividers, delays, returns, creates, pages, `&`).
   `FuzzRegressionTest.deeplyNestedSequenceBoxesAreRefused`.
5. **`skinparam defaultFontSize 0` with a `ref` frame** threw from `FontSpec` ("font size out of range") in the sequence
   renderer (`SeqStyle.refTagFont`): the one role that did not fall back to the default size as decision 1200 item 8 does for
   the others. Found by the long run of the round 1 generator at seed 303 (about input 8,700; the default 400-input run never
   reaches it). `FuzzRegressionTest.aZeroDefaultFontSizeFallsBackForTheRefTab`.

No exception escaped `render` in any other input; no unsafe output was found (the invariants of 1200 ran on every output).

## Runs

| Run | Inputs | Result |
|-|-|-|
| `./mvnw verify` default (fixed seed 20261202) | 8 round-2 tests (300 or 600 each), the 3 round-1 tests | green, seconds |
| `RenderFuzzRound2Test`, seed 101 | 5,000 per test | after the fixes above: 0 failing |
| `RenderFuzzRound2Test` + `RenderFuzzTest`, seeds 202, 303, 404, 505, 606 | 30,000 per test (8 + 3 tests; seed 202 ran 7 + 3; about 1.6 million inputs) | one failure (item 5, seed 303), none after the fix; the slowest inputs (3 to 4 s) led to item 4 |
| the hostile suites under `-DargLine=-Xmx512m` | `HostileResourceTest`, `HostileRound2Test`, regressions | pass: memory stays bounded (1 MB lines, 20,000 elements, 90,000 groups) |

The slowest single fuzz input of the last runs took 1.4 s (a mutated feature case, two renders, 2 s layout budget); none was
kept in `target/fuzz/slow` after the fixes except the sequence-box input of item 4 before its cap (3.2 s).

## Corpus timing (`CorpusTimingTest -Dtiming.corpus=true`, 2026-12-03, macOS, JDK 21)

2,027 corpus sources, 1,959 drawn without an error (1201: 1,065, 1210: 1,629), 1,654 of them with an oracle time.

| | 1201 | 1210 | now |
|-|-|-|-|
| drawn files | 1,065 | 1,629 | 1,959 |
| first pass total (JIT warm-up) | 1.0 s | 1.8 s | 2.1 s |
| first pass p50 / p95 / max | 0.3 / 1.4 / 467 ms | 0.4 / 1.8 / 499 ms | 0.5 / 2.3 / 506 ms |
| second pass total | 0.3 s | 0.6 s | 0.8 s |
| second pass p50 / p95 / max | 0.2 / 0.6 / 3.8 ms | 0.2 / 0.8 / 5.9 ms | 0.3 / 1.2 / 13.1 ms |
| oracle, same files (per-file process wall time) | 862.5 s | 1,612.8 s | 1,637.9 s |

The first-pass maximum is the first render in the JVM (class loading and fonts, an activity diagram, 506 ms; the same file is
0.2 ms warm). The next slowest first-pass file is 28 ms. The second-pass maximum rose from 5.9 to 13.1 ms: it is
`HL7/ehrsfm-ig/.../relationships.plantuml` (description family, 13.5 ms before the fixes of this session, so the growth is the
description scene of 1342 to 1345 and not this change); it is 0.04 % of the layout budget. No file is over a tenth of the
30 s budget on the warm pass (none over 14 ms); no file exceeds the budget. The p95 grew with the drawn set (more class
and description files). Against the oracle the whole corpus takes 2.1 s cold and 0.8 s warm in one JVM, 1,638 s for the
oracle's per-file runs (which include starting its process, so only the order of magnitude means anything).

Per family, drawn files (first pass / second pass in ms, oracle seconds over the same files):

| Family | Files | First pass total | First pass max | Warm total | Warm max | Oracle total |
|-|-|-|-|-|-|-|
| SEQUENCE | 894 | 444 | 13.1 | 235 | 1.6 | 727 s |
| CLASS (class, object) | 577 | 756 | 27.3 | 382 | 8.6 | 506 s |
| DESCRIPTION | 288 | 261 | 28.4 | 121 | 13.1 | 246 s |
| MINDMAP | 107 | 63 | 8.2 | 22 | 3.5 | 85 s |
| ACTIVITY | 56 | 548 (includes the 506 ms of the first render) | 505.7 | 18 | 3.2 | 45 s |
| STATE | 20 | 35 | 9.3 | 15 | 1.7 | 15 s |
| ACTIVITY-LEGACY | 9 | 18 | 10.9 | 4 | 0.5 | 8 s |
| JSON, YAML, WBS | 6, 1, 1 | 8, 1, 0.5 | 4.7, 0.9, 0.5 | 3, 0.4, 0.1 | 0.9, 0.4, 0.1 | 4, 1, 1 s |

The ten slowest files on the cold pass: the activity file above (506 ms), then `fhir-us-ndh/RelResource` 28.4,
`EEHRxF/logical-model/dispense` 27.3, `HL7-cz/cz-ems/emsBody-map-cs` 23.7, `HL7-cz/hdr/composition-cs` 22.3,
`ehrsfm-ig/relationships` 19.2, `cz-ems/emsBody-map` 14.0, `FHIR/ig-guidance/sequence` 13.1,
`FHIR-us-pq-cmc-fda/BatchAnalysis` and `tewhatuora/fhir-sdhr-resource-model` 12.7, `HL7-cz/szz/szz-scr-map` 12.3 (all ms).
On the warm pass: `relationships` 13.1, `szz-scr-map` 8.6, `szz-scr-map-cs` 8.3, `phrsfm-ig/relationships` 7.4,
`cancer-common/CancerModel` 4.6, `emsBody-map` 4.2, `emsBody-map-cs` 3.7, `RuCoreIG/Class_diagram_with_VMPexample` 3.7,
`idea4rc/Condition-primaryCancer-eu-i4rc_target` 3.7, `interop-ig-portabilite/sf-model-archive-portabilite` 3.5.

**The same-rank engine outlier of 1325** (70 to 600 ms for 500 nodes and 748 edges) does not reproduce: 500 nodes with 1,000
links including flat (`-`) links take 150 ms cold and 30 to 50 ms warm in class, description and state diagrams. No single
file needed a fix for time. The extreme generated shapes, at their element caps with the default 30 s budget: a graph of 5,000
nodes with up, left and down links takes 8 to 13 s and ends with the "simpler layout was used" notice; 8,000 nodes with the
legacy `-up->`/`-left->` mix 13 s and no image (the budget notice is an error there, as for class); scaling probes of the state, legacy,
class, description, object and activity families (31 shapes at 250 to 4,000 elements) are linear or mildly super-linear (the
worst, 4,000 up/left links in legacy, 1.8 s; 4,000 nested composites with links 1.7 s).

## Observations that are not defects here (for the owners)

- **Nested composites grow very tall.** `state C0 { [*] --> I0 \n state C1 { [*] --> I1 ...` places the start disc and `I_k`
  further apart for every outer level, because the unlinked inner composite sits on a rank between them: 10 levels 1,536 px,
  20 levels 4,469 px, 40 levels 25,541 px, 100 levels 9,304 x 1,000,028 px (under the 1e7 side invariant, contained, and the
  time is now small). Real diagrams nest a few levels. Whether the oracle does the same needs a probe (spec session).
- **Pixel sprites** (`sprite $a [4x4/16]` with its rows) are a warning by design (1315, sprites.md 9) and then the rows are
  syntax errors in every family: a diagram that defines one has no image. No corpus file uses one; the oracle draws it
  (TXT-15-sprite-pixel block a).
- **A note body that starts a line with `|a|`** (a table row with no space after the bar) ends as "Syntax Error?" in sequence
  and state diagrams, while class takes it and `| a |` works everywhere. What the oracle does is not probed.
- **An oversized diagram written with undeclared names** (7,000 links `C1 -up-> C2` and no `class`) reaches the end of the
  dispatch chain and says "This diagram type is not yet supported", not that it has too many elements (declared forms say so).
  An error either way; a message detail for the error-parity owners.
- The sequence parser has the nesting cap for boxes only; groups (`alt`) nest 90,000 deep in linear time, activations and
  everything else measured linear.

## Remaining risks

- Text measurement still has no deadline of its own (a million-character line of ordinary text takes milliseconds; the
  surrogate case, the only slow class found, is fixed). A font with a slow fallback path on another platform (Windows, Linux)
  could differ; the surrogate sweep should be repeated there (WP-7.3).
- Layout stages after ordering (routing, label placement) have no deadline; the measured worst case is 13 s at the element cap.
- The canvas of deeply nested composites is huge (above); the invariants and the output limit contain it.
- Memory is only checked as "the suites pass under 512 MB"; no peak figure was taken.
- The fuzz grammars know the syntax as documented in the specs; a construct that only the oracle accepts and we never
  parse is outside what they can reach.
