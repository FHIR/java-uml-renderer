# 1345 Round 4 review fixes

Date: 2026-12-03. Implementation session (no oracle). Inputs: `scratch/m5/review/round4-opus.md` and
`round4-codex.md` (range `f4251786..1757f12d` plus the rule-based commits to `299127ab`). Every claim was reproduced
against the committed sources first (a probe program on the compiled `HEAD` classes), then fixed; each fix has a
regression test in `Round4ReviewFixesTest` or the test of the class it touches. The `%date()` decision is its own
record: [1346](1346-date-builtin-clock.md).

## Result

Corpus ratchet: T0 1696, T1 1685, T2 1566 of 1699, T3 1696. Before and after are identical: no file moved a tier, so the
baseline is not rewritten and `merge_scorecards.py` is clean without `--force`. `./mvnw verify` is green (no skip, no
`-Dmaven.test.failure.ignore`) with and without `UML_CORPUS_DIR`. The only snapshots added are the `ours/` folders of the
five cases that had none (below); no existing snapshot changed.

## Findings and what was done

| Finding | Reproduced | Disposition |
|---|---|---|
| Codex B1: sequence snapshot gate fails (two fixture sets without `ours/`) | no: the rule-based session (1344) approved `SEQ-24-divider-frame-left` and `SEQ-27-box-padding-gaps` (17 each) after the review | already true at `HEAD`; verified by a green `SequenceSuiteTest` |
| Codex B2: association numbering O(A^2 R), no budget error | yes (700 pairs: quadratic) | **fixed**: `associationTargets()` is computed once with an endpoint-pair index (same choice: the last unclaimed relation written before the association), reused through a set of hanging associations; the standalone list is walked by index. `ClassScene` has a cooperative deadline (`checkTime`, `BudgetExceeded`); the class renderer turns it into the error `The layout time budget was exceeded` and draws nothing; the layout engine gets the time that is left |
| Codex B3: wrapping merges every token of a line quadratically | yes (60 000 characters: 685 ms against 2 ms unwrapped) | **fixed**: `TextBlockLayout.close` gathers the text of a run of same-style pieces once and measures it once (linear). Deadline checks inside text work were not added: the work is linear and the scene checks time between boxes |
| Codex B4: automatic ArchiMate icons bypass the sprite work limit | yes (29 icons at weight 35 passed a limit of 1000) | **fixed**: `SpriteSet.useArchimate` charges each icon to the diagram's set; `collect` returns a metered (empty) set when there are no definitions; going over keeps the error `The sprites used by the diagram draw more than N shapes and path segments in all` and no image |
| Opus I1: `checkHideTarget` quadratic (52 s) | yes (26.5 s for 19 000 classes and 30 000 statements) | **fixed**: a set of declared names (entity ids and last segments, group ids and displays) makes the check constant time. The same shape existed one step later: `evaluateVisibility` scanned all entities per statement and `linked` scanned all relations per entity; a named scope now uses a name index and `linked` a set (1.3 s for the probe), and the loop checks the budget |
| Opus I2 / Codex date: `%date()` clock- and zone-dependent | yes | **fixed**, see 1346 (injectable `java.time.Clock` on builder and request, read once per render, UTC; suites pin it) |
| Opus I3 / Codex floors: no regression coverage for 1342 | yes | **fixed**: `TXT-18-wrap-width-graph`, `TXT-19-furniture-quotes`, `STY-01-colours-archimate-names`, `STY-07-style-blocks-class-furniture` are in `TextSuiteTest` (snapshots and raised floors 59/52/50 and 196/193/189); `THM-11-legend-frame` is in `ThemeSuite.IMPLEMENTED`; `DescriptionSuiteTest` floors raised to 18/16/17 and a test keeps the deferred CMP-09 class-mixing block (no tier passes) and the CMP-16 library T1 gap explicit; unit tests for word by word (index renumbering of rules and grid lines, stereotype line, linear time), hide targets, `unquoteText`, `closeTags`, the furniture selectors of `ClassStyleBlocks` and linked lines |
| Opus I4 / Codex: description container scan | yes (1.16 s against 0.16 s) | **fixed**: elements are indexed by their last dotted segment (suffix lookups for `find` and the container take-over); `note` with no target no longer copies the key set to read the last element |
| Codex: linked continuation outside the viewport | yes (x + width over the canvas) | **fixed**: a linked line starts where the previous linked line of the same link started only when it then still fits the block; separate links are independent. SEQ-38 snapshots unchanged |
| Codex: wrap width splits a stereotype line | yes (`wrapWidth 35` gave three lines) | **fixed**: stereotype lines of an entity are laid out without a wrap width (defaults.md 10) |
| Codex: quoted hide target loses inner blanks | yes | **fixed**: the statement is tokenised quote-aware (a quoted name is one token). The bare `hide Name` before its declaration returns before the check, as decision 1342 should have said (corrected there) |
| Codex: description quote guard hits declaration colons | yes (`actor :HR: as "long` gave a syntax error) | **fixed**: a colon makes the quote a label quote only when the statement has an arrow before it |
| Codex: empty canvas exceeds the side cap after dpi | yes (2 500 000 px) | **fixed** for every block, not only the empty one: the cap of the scale command applies to the factor that includes `dpi` |
| Codex: sequence box and note tail unchecked | yes, worse than reported: 4 000 boxes and 8 000 notes took 132 s with no issue (`firstOfBox` per box per note) | **fixed**: first and last participant per box are computed once, the title surplus per first lane once, the self messages per lane once; `checkBudget` runs in the note loops and per box (1.5 s) |
| Opus N1 unreachable conditions in `checkHideTarget` | yes | fixed |
| Opus N3 duplicate key in ordered theme loading | yes | fixed (a repeated key moves to the position of its last write) |
| Opus N4 `Pattern` compiled per layout, `split` per note line | yes | fixed (constants) |
| Opus N5 `WrapContext` hidden state | yes | documented on `LayoutOptions.of` |
| Opus N6 / Codex nits: stale rows in `features.md` (CMP-09 "Drawn", TXT-18/19 "pending", ERR-12 "to follow", CMP-16 open list) | yes | fixed; COM-11 records the missing mainframe; SEC-02 lists the bounds added here |
| Codex nit: `linkedGroups` populated and never read | yes | removed |

## Not done, with reasons

- **Opus N2** (`ClassLook.leafPackageFill` ignores `classBackgroundColor` and themes): needs evidence. class.md 15.2 gives
  `#F1F1F1` as "the entity default" with no probe that sets `classBackgroundColor`; an implementation session cannot run
  the oracle. A spec session should add the probe (empty braced package under `skinparam classBackgroundColor` and
  under a theme).
- **Codex: description link `FontSize` suppression applies to all user styles** (only the ArchiMate library is measured):
  needs evidence for the same reason (a dedicated case: an ordinary link with an `arrow` `FontSize` rule).
- **Codex: styling-only class block draws no mainframe** (ERR-05 `t-m-mainframe`, 48 x 70): `mainframe` is not drawn by any
  family (features COM-11 "Not started"); drawing it is a new feature with its own spec, not a review fix. Recorded in
  COM-11.
- **Codex: rank-tie work cap can overshoot by one vertex scan and allocates the list of tied ranks**: bounded by the
  element cap; no measured case. Left for the next layout pass.
- **Codex: release record** (T1 denominator, per-file reasons in `exceptions.md`): the numbers are recorded here so the
  owners can decide the denominator. Scored files that produce an image: T0 1655 of 1658, T1 1644 of 1658 (99.16 %),
  T2 1525 of 1658. All 1699 scored: T1 1685 (99.18 %), T2 1566. Rule-based T2 859 of 900 (bar 855), graph T2 666 of 758. The
  one Salt file is outside the scorecard (`exceptions.md`) and still counts in the plan section 5 denominator. Writing a
  reason per scored T1 failure (14 files) needs the causes confirmed file by file and belongs to the owners' gate review.
- **Common brief** still names `-Pcorpus` (decision 1316 removed it): the brief is a scratch file, not repository
  content.
- **Opus N7** (the keyword-listing flag disclosure in 1336): acceptable as disclosed, no action.
