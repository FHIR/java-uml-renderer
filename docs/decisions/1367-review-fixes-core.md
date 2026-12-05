# 1367 Review fixes in the core library (two-model review of `44a581c4..HEAD`)

Date: 2026-12-04. Implementation session (specs, feature cases and stored official output only; the oracle was not run). Inputs: the combined findings of two independent reviews (Opus 5.5 and Sol 6.2) of `git diff 44a581c4..bdeeec01 -- org.hl7.fhir.uml.core`; decisions [1348](1348-owner-answers-after-m5.md), [1355](1355-material-implementation.md), [1357](1357-sequence-activity-implementation.md), [1363](1363-graph-rules-implementation.md), [1364](1364-non-graph-rules-implementation.md), [1365](1365-graph-member-offset.md). Every finding was reproduced (a unit test, or old and new code run side by side on the same input) before it was fixed.

## Result

| Tier | Before | After |
|---|---|---|
| T0 | 1699 | 1699 |
| T1 | 1692 | 1692 |
| T2 | 1620 | 1620 |
| T3 | 1699 | 1699 |

Graph T2 715 of 758 (+ 43 accepted), rule-based 864 of 900, legacy activity suite 8 of 8 at every tier: **no file gained or lost**; the baseline is unchanged. `./mvnw verify` is green with and without the corpus; no `ours/` snapshot changed.

## Findings

| # | Finding | Held? | Fix | Test | Commit |
|---|---|---|---|---|---|
| 1 | `!define F(a)` expansion built before the line limit was checked; `!definelong` bodies unbounded | yes (a 65K body times a 30K argument built about 1 GB) | `applyDefine` gets the room left on the line and stops with the existing "A definition expands to more than 65536 characters" as soon as the result would pass it; the body scan is charged to the work budget; a `!definelong` body is held to the statement limit (65,536) as it is read | `MacroTest`: the adversarial case refuses in < 5 s allocating < 64 MB (thread allocation counter); a long `!definelong` body; a `T(a) a a a` expansion under the limit still works | `6e1f5a9f` |
| 2 | a Material icon use cost 2 work units but writes about 3.6 KB | yes (120,000 uses fitted the budget) | an image sprite's weight is its exact href length (base64 of the svg, colour always 7 characters) plus 96 for the element, over the 128 output characters a unit stands for (`Sprite.imageWeight`); the href pieces are shared constants so length and text cannot drift | `MaterialTest`: 120,000 `<$ma_key>` refuse with the sprite limit error (they passed before); 1,000 still draw | `311cf9f7` |
| 3 | cluster column vertices not charged to the dummy budget; the budget shared by the natural and the `placeCluster` run | yes (both) | the column vertices (2 x span - 2 per cluster) are charged; a column the budget cannot hold throws `LevelLayout.CapReached`, which the engine's fallback reports as "layout simplified: size cap reached (...), nodes placed in a grid" (a column is structure, it cannot be dropped like a long edge's dummies); `placeCluster` gives the second run the budget the natural run started with and restores the pool afterwards; the dummy loop polls the deadline | `LayoutPropertiesTest`: 40 nested clusters around a 150,000-rank link stop in time with the cap issue; a cluster whose three long links take 240,000 vertices keeps all three layered in its second run (one went DIRECT before: 4 points against 240,001) | `cde42ddc` |
| 4 | a cycle-breaking reversed cross-cluster link kept `len + offT - offH` | yes (`A` sat a rank lower than `R --> A` asks) | each rank constraint carries its member-offset part; `Ranking.compute` makes a reversed constraint `base - offset` (`dLen - 2 x dOff`) | `SpecConstantsTest.aReversedCrossClusterLinkKeepsTheDistanceOfItsMembers` (R to A gap 51 against a pitch of 84; 88 before) | `6f0b37e3` |
| 5 | `scale -> Bob` routed a sequence block to class parsing | yes (`Syntax Error?` on `activate Bob`) | `CommonCommandParser.isScaleLinkFirst`: a scale link whose minus sign is followed by a name (the probed `scale -3`, `scale - 3`); the renderer's first-statement dispatch uses it; the family parsers keep `isScaleLink`, so class, object and description blocks read `scale -> Bob` as before. COM-14 unchanged (47 of 49) | `ReviewFixes1367Test`: `scale -> Bob` / `activate Bob` renders a sequence diagram; `scale -3` still makes it a class diagram | `95534352` |
| 6a | the ended frame was cleared only by a message or note | yes (a `note left:` first in a later `group` sat at the closed `alt`'s top + 5) | every item other than a note and the autonumber / autoactivate switches clears it (spec 21.6, "written after the `end`") | `ReviewFixes1367Test` | `3a979b1b` |
| 6b | `note left:` after an empty frame was cut off | yes (note x < 0: the diagram moved, the empty frame stayed at 13) | an empty frame's left edge (spec 21.5) moves with the bound-note shift; the note then starts at 18 as in the probes `l-after-end`, `f-lshort` | `ReviewFixes1367Test` (left edge 18) | `3a979b1b` |
| 6c | a tall bound note after the last frame ran past the lifelines | yes | the lifelines run 15 past the lowest bound note when it is lower than they would end anyway (the margin of a plain note); nothing changes when the note fits. **Spec request** below | `ReviewFixes1367Test` | `3a979b1b` |
| 7 | port drawing quadratic and unpolled; `crossesBorderVertically` per transition per cluster | yes (20,000 ports with 2,000 links: 20.4 s) | `orderPorts` sums neighbour numbers in one pass over the links; `drawPort` reads its place from a table sorted once per component; port and entity loops poll the deadline; `crossesBorderVertically` compares the two ends' ancestor sets | `ReviewFixes1367Test`: the same input in about 2 s (bound 10 s) | `90c05694` |
| 8a | legacy self arrows collapsed later rows | yes (`A --> B`, `B --> B`, `B --> C`, `C --> D`: C and D on row 0) | `u == v` arrows are no rank constraint | `ReviewFixes1367Test` | `d0f33a9f` |
| 8b | `LinkRanks` ran on its own 5 s deadline; the grid placement did not poll | yes | `LegacyActivity.layout` takes the render's remaining layout budget; `LinkRanks.rank(..., Duration)` ranks within it; the grid placement polls and throws `ActivityLayout.Timeout` ("layout budget exceeded") | `ReviewFixes1367Test`: 40,000 boxes in one row with a 500 ms budget stop in time | `d0f33a9f` |
| 9 | `SpecConstantsTest` sampled the control polygon | yes | `EdgeRoute.sampled(20)` | the test itself | `d3556176` |

## Choices not covered by the plan

- **Cap, not degrade, for cluster columns (3).** A long edge degrades to DIRECT when the budget is short; a cluster column cannot, because ordering, flat-edge adjacency and the block joins all address the column's per-layer vertices. A column beyond the budget (400,000 vertices for the natural pass of the layout; decision 1369 states the bound of the second runs) takes the existing grid fallback with its own message. No corpus file or feature case comes near it.
- **6c without a probe.** "Nothing below it moves" (spec 21.6) holds for every probed bound note because each is shorter than what follows its frame. For a taller one the lifelines are extended, not the next items moved; the canvas follows the lifelines.
- **5: dispatch only.** The narrower predicate is used where the family is decided; inside a class or description block `scale -> Bob` is still an arrow from `scale`, as it was.

## Spec requests

1. **Sequence 21.6:** a bound `note left:` / `note right:` taller than the rest of the diagram after its frame (e.g. six lines after `loop x` / `A -> B` / `end`): do the lifelines, the tails and the canvas grow with the note, and by how much?
2. **Scale 11:** `scale -> Bob` (and `scale --> Bob`, `scale -[#red]> Bob`) as the first line of a sequence block: message or class link? Ours: a message.

## Points for the owners

- `ClassParser.Run.find` scans every entity for a suffix match per reference, so a block with tens of thousands of entities is quadratic in the class parser. It shows when a legacy activity of 40,000 boxes times out and the renderer then tries the class override (`UmlRenderer.classOverride`). Not in this review's scope; not changed.
- The band arrays of a level (`bandH` and the like) are O(ranks), and a user-written link length of up to 450,000 ranks is accepted (`tiePassStopsOnTheDeadline`); the vertex budget now bounds the columns, not those arrays. Bounding the rank span itself would change accepted inputs and was not done.
