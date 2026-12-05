# 1364 Non-graph rules of spec round 3B: implementation

Date: 2026-12-04. Implementation session (specs, feature cases and stored official output only; the oracle was not run). Inputs: [1362](1362-spec-round-3b.md) rules 5 to 10, [1353](1353-comparator-t0-exceptions.md) (`PRE-06` note), [1356](1356-scale-fit-implementation.md), [1363](1363-graph-rules-implementation.md); specs `scale.md` 10 and 11, `errors.md` 10, `stdlib.md` 12, `themes.md` 15, `description.md` 16.

## Result

| Tier | Before | After |
|---|---|---|
| T0 | 1699 | 1699 |
| T1 | 1691 | **1692** |
| T2 | 1616 | 1616 |
| T3 | 1699 | 1699 |

Files gained: **`2023genderharmony`** (T1: rule 6). Files lost: none. Graph T2 711 of 758 and rule-based T2 864 of 900 (sequence 743 of 761, activity 25 of 42, mindmap 91, JSON 3 of 4, YAML 1, WBS 1) are unchanged: every other rule of this record is a feature-case rule that no corpus file reaches (spec round 3B said so: 0 corpus files gained directly). The committed baseline moved forward in the rule 6 commit. `./mvnw verify` is green with and without the corpus.

Feature cases: the preproc suite is now T0 55, T1 50, T2 55 of 55 (T1 fails only for the ArchiMate icon cases `PRE-11-archimate-elements`, `-groups`, `-special-shapes`, `-with-material` and `PRE-12-body-blocks`); `THM-12-plain-actor-heads` passes T1 and T2 (the themes suite T2 8 to 9 of 13, floor added); the T0 (first error line) failures of PRE and ERR cases with an oracle are **zero**: what is left in `ErrorSuite` are 10 cases that the spec accepts or excludes (the unsupported kinds `ERR-12-kind-board`, `-chart`, `-def`, `-ebnf`, `-git`, `-hcl`, `-project`, `-wire`, `ERR-12-kind-dot-body-error` (decision 1353) and `ERR-07-c4-include-only` (decision 1300)).

## Commits

| Commit | Rule | Gain |
|---|---|---|
| `730e5f57` | **10** ArchiMate arrow words: `~` dotted body, `@` filled disc end, `>>` small triangle, `\\` one-sided half arrow (not "no decoration"), a single `\` stays a syntax error | `PRE-11-archimate-arrow-words` (26 `ours/`), `PRE-11-archimate-relations` |
| `07274c50` | **9** a bare element line is an actor (`tryBareElement`); `Foo-Bar #fff` and `foo.bar #fff` are class-diagram links, not actors (spec correction) | `PRE-07-bare-element-lines`, `PRE-07-variables` |
| `166fd4ac` | **8** function-like `!define N()` / `!definelong N` called only as `N()`, `!define N text` only by bare name | `PRE-06-define` (line 12), `PRE-06-definelong-call-forms` |
| `518ebbd7` | **7** `scale abc` / `scale 0` / bare `scale` error at the statement line in class and object blocks too; `scale -3` is the link `scale - 3` (state, activity, mindmap fail one statement later) | `COM-14-scale-statement-errors` 47 of 49 blocks |
| `c7a9c0d6` | **5** plain-theme stick figures: no margin, padding 0.5; participant slot margin 10 / 5 | `THM-12-plain-actor-heads` all 15 images T1 and T2 |
| `9f860679` | **6** natural width and height of the scale fit by the oracle's terms; unrounded furniture offset; state canvas +5 by drawn direction | `2023genderharmony` T1 |

## What each rule changed

- **Rule 5 (plain actor heads).** The old model shifted the whole plain diagram by (10, 5) and gave every head the participant padding of -2; an actor therefore landed 9.5 px right and 8.5 px down. The new model (`Placed.Head.flat`): a participant box is a slot with a 10 side and 5 top / bottom margin, a stick figure has none and the padding `themeactorpadding` 0.5 (minimum width 28, so a longer name is `tw + 6`; height +1; head label +1, figure +0.5), a tail figure starts at the lifeline end, a note bound at the first lane of a figure counts 10 nearer the edge. The global shift stays for everything else (notes, frames); heads of other kinds (boundary, control, entity, database, queue, collections) keep the old spacing because no probe has a margin for them (`THM-01` plain: `DB` still 3 px wider than the oracle's canvas).
- **Rule 6 (natural width).** See `scale.md` 12. Gain 1 as predicted; the ratio of header offset 24.555 + 477 against the 501.96 bound is what decided it (the ceiling of the offset had cost 0.445).
- **Rule 7.** `CommonCommandParser.scaleProblem` / `isScaleLink`; `UmlRenderer.startsWithScaleLink` sends a block whose first statement is a scale link to the description or class parser.
- **Rules 8 to 10.** See `stdlib.md` 13 and `description.md` 16.

## Stalled (D15: one honest attempt each; not done)

1. **`COM-14` `mind-zero-width` / `mind-one-width`**: the oracle draws an *activity* diagram from the bullet lines `* a` / `** b` in a `@startuml` block. No spec describes that activity syntax; COM-14 therefore still fails T0 for 2 of 49 blocks (the floors 22 / 18 / 15 of `CommonProbesSuiteTest` hold).
2. **`PRE-07` `bare-then-link`**: after a bare actor `Foo #fff`, an undeclared link target `Bar` is an actor in the oracle; ours draws a circle (the kind of an undeclared link end is an unprobed rule). Not compared (multi-image case: names and first error line only).
3. **A bare actor with `<<stereotype>>`**: the oracle moves head and label down 17 under the `«s»`; the description renderer draws the head over it (pre-existing, not compared).
4. **Rule 6, the other seven `scale N width` files** (`flow`, `sample`, `order-statuses`, `microbiology-workflow`, `concept-mappings`, `gfe_coordination`, `fhir-sdhr-resource-model`): unchanged, as the spec predicted (10.4): they need the layout (rank order, routing, activity partition) fixed first. Half of rule X1 only (the whole-number node positions of 10.1 are not in the layout), component node slots round one below the oracle (`[Hello]` 78.2 against 79): the COM-09 / COM-10 size error summed over 127 images fell from 1.62 to 1.49, 29 images improved and 30 got worse by under 1.5 %.
5. **State canvas by drawn direction**: implemented from the spec table, no stored probe has a left-to-right state, so the left-to-right half is untested and affects no corpus file.
6. **Probes not moved to family folders**: `COM-13`, `COM-14`, `PRE-06-definelong-call-forms`, `PRE-07-bare-element-lines`, `PRE-11-archimate-arrow-words` and `THM-12-plain-actor-heads` stay where they are (`common/`, `preproc/`, `themes/`); the suites read these directories, a move would only change which floor holds them. `ours/` snapshots re-approved with the rule that changed them.

## Remaining T1 failures (6 files and 1 accepted)

`order-statuses`, `sample`, `microbiology-workflow` (state), `flow` (activity), `gfe_coordination`, `concept-mappings` (description): the natural width of the layout is outside the window of `scale.md` 6 (causes in 10.4); `fhir-sdhr-resource-model` (class, `dpi 300`, accepted): the arrangement is 3.2 % too wide.

## Owner points

- An **activity-bullet spec** (`* a`, `** b` inside a `@startuml` block) would close `COM-14`.
- The **kind of an undeclared link end** after a bare actor, and the `«stereotype»` offset above a bare actor.
- A margin for the plain **boundary / control / entity / database / queue / collections** heads and for the plain database stroke (0.5 in ours, 1 in the oracle): a spec probe in the style of `THM-12`.
- The graph layout does not yet place nodes on the whole-number grid of `scale.md` 10.1; with it, X1 would be complete and the component slot rounding would follow.
- Integration (`org.hl7.fhir.core`, `fhir-ig-publisher`) is untouched (D14).
