# 1337 Round 3 review fixes: bounded tie pass, metered includes, kind list, small slips

Date: 2026-12-03. Implementation session. Reviews: `scratch/m5/review/round3-opus.md` and `round3-codex.md` of
`cb9cee9..602d33a5`. Decisions touched: [1325](1325-same-rank-engine.md), [1326](1326-round-2-review-fixes.md),
[1332](1332-error-parity-implementation.md), [1334](1334-note-placement-implementation.md),
[1336](1336-start-kind-provenance.md).

Every claim was reproduced before it was fixed, by a unit test that failed on the old code (checked by running the new tests
against the code of `HEAD`): the tie pass took 7.8 s on a 2 s budget (the reviewer saw 10.4 s on a slower run), the
other claims failed by their assertions. The scorecard did not move (T0 1696, T1 1646, T2 1537 of 1699, no tier dropped).

## Findings and what was done

| Finding | Result |
|---|---|
| Opus I1: `Ranking.medianTies` ignores the deadline (one 450,000-dash link, 6,500 nodes linked to both ends) | Fixed. The tie pass takes the deadline, stops when it has expired, and stops after 40 M scanned range steps (a work cap: the span comes from user-written link lengths). `LayoutPropertiesTest.tiePassStopsOnTheDeadline` builds the shape and lays it out in 2.3 s on a 2 s budget (7.8 s before). |
| Opus I2: `KNOWN_KINDS` has no recorded source | Done by the spec session (decision 1336, spec errors.md section 3, "Provenance of the kind list"); the Java set now is that list exactly (`chronology`, `jcckit`, `eer`, `network` removed, `chart` added; `uml` is dispatched before the set). `ErrorSuiteTest` follows: 101 cases, T0 floor 92 (the eight ERR-12 `*-renders` cases and ERR-07-c4 differ in status by design), `ERR-12-kind-dot-body-error` listed as a first-line difference by design. |
| Opus N1: theme settings applied in alphabetical order | Fixed. `Themes.load` keeps the order the properties file writes them (a `Properties` subclass records the order of `put`), and `Theme` keeps it in `LinkedHashMap`s. No bundled theme writes two settings that compete by position, so no output changes; the rule matters for a later theme. Not unit tested: the loader is private and no bundled file can show the difference. |
| Opus N2, Codex C6: the tab stop can be 0 | Fixed. A stop that rounds to 0 (or is not finite) falls back to eight spaces unrounded, and to 8 when the space has no advance. Test: sequence arrow font 0.00001 with a tab has no NaN and a normal-width canvas (it was a 1 px canvas). |
| Opus N3: tiers of vacuous error passes | `merge_scorecards.py` now also prints the tiers of the files that produced an image (`rendered` is already in the baseline totals, so no format change): T0 1655, T1 1605, T2 1496 of 1658. Quote those for plan section 5 arithmetic. |
| Opus N4: debug output in `LayoutFidelityTest` | **Skipped.** The loop runs only under `-Dfidelity.debug`; it is a developer switch and stays. |
| Codex B1: include copying and scanning outside the shared macro budget | Fixed. The resolved text of an author's include is charged (1 step per 128 characters) before it is split and searched for `@start` or `!startsub`; every line run inside a macro or include is charged by its length, not 1 step (a comment line was free); the macro and `!definelong` body scans are charged; the continuation loop checks the joined length before it concatenates; the clock is read at the first step of work, so a macro block under a spent budget stops at once (it was never read for blocks under 1024 steps). Test: 32 includes of one 256 KiB comment each under a 100-step cap stop in the first include with one issue (no error before). Library files are not charged on the include (they are bundled, and the lines are charged as they run). |
| Codex S1: ordering allocates a graph-sized array per layer; rank tie scan; per-component note scan | Fixed. The unit-key array is allocated once and reused (initial order and `deriveOdd`); the tie pass checks the clock (I1); the note-block flags are computed once per block, not per member. **Left:** the component-by-edge and arc-by-arc scans of many disjoint linked components and non-adjacent parallel flat edges are older than this range; no probe here showed a time over the budget (the reviewer's 4,000-node runs finished in 21 to 97 ms). |
| Codex S2: NBSP row rule rescans the body per blank row | Fixed. The last row with content per compartment and whether anything follows are computed once. Test: 15,000 blank rows (the element cap stops 20,000). |
| Codex C1: a flat edge with a label and a note puts both above the viewport | Fixed in `LayeredLayoutEngine.finish`: the note box of a note-on-link may still reach beyond the margin (17.7), but the canvas now shifts so its top and left are not negative. Class and component probes: label and note at y 13 and 3 (were -3.75 and -14), canvas 93 high (76 before). State goes through the same engine; its `A - B` form is not a state link, so only the engine path is shared. Test: no negative coordinate in either family. The flat edge without a label is unchanged (the spec says its canvas does not grow). |
| Codex C2: participant created by the last `&` member misses the arrow | Fixed. The member's own creation effect is run after the row is laid out (it was registered after `relayoutRow`). Test: the head sits the same distance above the shaft as for a message that is not a member. |
| Codex C3: balanced nested use-case name `(A (b) c)` rejected | Fixed. The balance scan returns the closing index and the token ends there. |
| Codex C4: block-kind diagnostics depend on the body; `@startchart` unknown | Fixed. A block that is not `uml`, `json`, `yaml` or a tree kind is classified before it is preprocessed, so `!bogus` in an unknown block gives the same line 0; `chart` is on the list (decision 1336). The comment no longer says the whole run fails: the block fails and the other blocks of the source are drawn (the oracle's whole-run failure is kept as a spec note, not reproduced). |
| Codex C5: an unselected operand does arithmetic | Fixed. Under a decided `||` or `&&` the right-hand sums are read, not computed. Test: a decided `||` with an 18-digit overflow in the unselected operand renders; selected, it is still the overflow error. |
| Codex C7: NBSP normalisation does not track sequence tokens | **Skipped, needs evidence.** The spec measures only the labelled arrow; what the oracle does with an NBSP inside a quoted participant name, or between the tokens of an unlabelled arrow, was not probed. A change would be a guess. |
| Codex T1: LAY-23..31 note-on-link blocks skipped by `LayoutFidelityTest` | **Stated, not made to run.** The reduced probe reader has no statement for a note on a link (its box comes from the renderer's note box, not from the official node list), so the 14 LAY-26 blocks stay skipped. The test now prints the skipped note-on-link count; the renderer-level checks are the LAY-26 feature cases (snapshots against `ours/`) and the new unit test of C1. |
| Codex nit: ErrorSuiteTest comment (31 vs 23), unused `STATUS`, aggregate floor | Comment fixed (23 comparable files, decision 1332), `STATUS` removed. The aggregate floor allows exactly the listed by-design differences (101 cases, T0 92); a case changing status would now show as a floor failure. |
| Codex: nested `@start` in literal text (splitter removes any recognised start line) | **Skipped, needs evidence.** The oracle's behaviour for a literal `@startfoo` line inside a note body is not probed; a spec session can add a case. |

## Verification

`./mvnw verify` (no skip flag): the core and CLI modules pass; the conformance module fails only on
`SequenceSuiteTest.featureProbesStayAboveTheirFloors` because of two new, uncommitted sequence feature-case folders of another
session (`SEQ-19-note-over-first-lane`, `SEQ-19-note-over-span`) that have no `ours/` yet; nothing of this change is involved.
With `UML_CORPUS_DIR` set the corpus scorecards are the baseline exactly (T0 1696, T1 1646, T2 1537, T3 1696 of 1699; rendered
files only: 1655, 1605, 1496 of 1658); `merge_scorecards.py` reports no regression and no coverage problem; the baseline was not
rewritten.
