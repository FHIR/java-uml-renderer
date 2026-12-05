# 1384 Implement width-fit rank and extent rules

Date: 2026-12-04. Implementation from [decision 1381](1381-width-fit-spec-probes.md), [width-fit.md](../spec/width-fit.md),
the stored feature and corpus SVGs, and the repository's layout engine. The width-fit branch starts at `12dec959`
and includes the `gfe_coordination` routing change from [1379](1379-width-fit-layout-fixes.md).

## Rules and commits

| Rule | Commit | Result |
|-|-|-|
| W1 | `7097ac28` | Hidden empty descriptions use a 10-unit inset sum and a height of at least 40. The multiline name is centred as a block and left-aligned inside it. STA-01/p and STA-10/a,b measure the new boxes. |
| G1 | `59cfacd2` | State, description and class gaps use the even-rounded separation and the widest label slot, with a one-unit slot for an empty gap. STA-10/g–i match the recorded canvases. The broad trial also changed object and legacy activity diagrams; the object `IHE/ITI.mCSD/input/images-source/dir-org-specific-endpoint-inter.plantuml` dropped T3. Those two unprobed families keep the original gap. |
| F1 | `148f3c7e` | The left-to-right bar begins its 16-unit rank slot and is centred across its fan. Edges clip to the 8-unit strip. STA-10/c,d match the bar positions and rank starts. In c the upstream node still aligns with the first branch. |
| S1 | `3f8555fd` | In a separately laid-out single-region top-to-bottom composite, the loop label starts 20 units after the rounded state slot. When the frame is bounded by the label, it leaves 17 units to its right. STA-09/m has label x 180 and a frame right of 231.29. |
| O2 | `eb7b0f3d` | Reverse member order in ranked state composites, respecting the flat-link unit. Equal descending links from an external start group its child targets on one row. The row centres over its following nested composite when it fits. STA-09/g–i put `unk` before `mid, err`; j puts it after them. |
| L1 | `a2269f9f`, reverted by `1fbab099`; state rule `2604e84e` | The midpoint in the doubled state rank grid can share an ordinary state or a detached composite's rank. STA-09/n places the second label at baseline 376.157, official 376.068. The shared class/description trial dropped T2 in two files and was reverted. |
| O1 | `3eafe9d5` | A top-level state layout seeds order with a depth-first traversal. Statement order breaks ties with composite targets visited first. Flat units and crossing reduction remain in the engine. The order in STA-09/a–f follows the stored probes. |
| D1 | `d0ea6d78` | The horizontal minimum is evaluated on each cubic, including eligible hidden detours around notes in left-to-right state diagrams. A top note can sit immediately before its target in a flat chain. The drawing is translated until the left extremum is at x 6, and the right margin uses `max(15 − s, 5)` when a shift of `s` is needed. STA-10/l,m share a shift of 17.69 units against 21.898 official. STA-10/n is unshifted. |

For L1, `IHE/ITI.RESTfulATNA/input/images-source/ActorsAndTransactions.plantuml` lost the apparent same rank
of `ARRARF` and `ARR` on the inferred left-to-right axis. `nw-gmsa/nw-gmsa.github.com/input/images-source/orders-model.plantuml`
spread across the rank until the measured main direction changed. Neither case exposed an overlap or a broken written
direction hint. The state-only retry preserved their passes. The comparator, tolerances, and floors stayed fixed.

## Corpus and targets

Compared with a fresh run at `12dec959` on the same stored corpus.

| Measure | Before | After |
|-|-:|-:|
| T0 | 1699 | 1699 |
| T1 | 1693 | 1694 |
| T2 | 1628 | 1629 |
| T3 | 1193 | 1193 |
| Graph T2 | 716/758 | 717/758 |

Among 1,680 images with paired Batik scores, 1,529 scores are unchanged, 81 are higher, and 70 are lower.
None crosses the T3 threshold. SDHR retains its recorded raster error for unsupported `text-decoration` syntax.

The only file and image tier changes are these.

- T1 gained by `IHE/pharm-mm/input/images-source/order-statuses.plantuml` (`order-statuses.svg`).
- T2 gained by `uzinfocom-org/digital-health-ig/input/images-source/referral-states.plantuml` (`referral-states.svg`).
  Its stale T2 exception was removed.

| Target | T1 | T2 | Natural geometry after the change |
|-|-|-|-|
| `order-statuses` | Fail → pass | Pass → pass | Fit width 489 → 364, official 363. The first row now spans the same central band as the nested body. |
| `sample` | Fail → fail | Pass → pass | Fit width 508.5 → 492.7, official 546.7. The two long edges pass the composite on the right, while the outermost route uses a narrower envelope than the official curve. |
| `microbiology-workflow` | Fail → fail | Accepted failure → accepted failure | Fit width 1346.0 → 1334.1, official 1328.4. W1, G1 and F1 reduce it to about 1327.0 before the detour. Our D1 route reaches farther left and shifts the drawing farther right than the stored geometry; the resulting width is about 0.8 units outside the fit window. Only the `GMN32 / GMN35` overlap remains of the three original T2 violations. |
| `concept-mappings` | Fail → fail | Pass → pass | The implementation still renders at unit scale, with a 724-unit canvas under the width cap. The reverted L1 trial fit an extent of about 828 against 1046 official. Its midpoint labels still used a different order across the rank. |
| `fhir-sdhr-resource-model` | Partial exception, still failing | Accepted failure → accepted failure | About 1397 against 1239. The nested-frame ranks and separate date-text difference remain. |

## Remaining probes and owner decisions

1. **Sample placement and edge route.** Hold the declared order and source/target ranks fixed. Sweep the composite's width and
   the presence of the second labelled exit independently. Measure the two right-hand dummy lanes, the gap to the composite,
   and the outgoing curve's largest x control coordinate. This distinguishes placement from the curve's extra reach.
2. **Microbiology detour.** Starting with STA-10/l, add the first start's top note, change the two boxes to start discs,
   and vary the second note's width and height separately. Record the cubic extremum and both start centres after each change.
   The hidden route currently shifts the body about 17 units. That shift accounts for the remaining fit difference.
3. **Description and class midpoint labels.** In the RESTful ATNA shape, vary the labelled long edge beside a rank containing two
   or more sources for one lower sink. Measure the sink's alignment with the single-incoming-path branch. For `orders-model`,
   use three linked ranks crossing a frame border with one labelled skip edge and measure how the label slot changes the
   cross-axis spread. In `concept-mappings`, measure the order of two antiparallel midpoint labels and two sibling nodes
   while varying only declaration and edge order. Pin the right margin independently by changing the left-detour curve
   without widening a node.
4. **SDHR (D15).** Add mixed up/down links to one nested class one at a time and keep the same members in a sibling frame
   as the control. Record which written constraints the oracle relaxes before adding a second frame. CLS-30/b,g invalidate the
   nested-roots-first ranking hypothesis, so the implementation keeps the prior ranks. Owner review is needed to decide the
   status of the remaining layout failures at the release gate.

## Validation

The final `UML_CORPUS_DIR=… ./mvnw verify` completed on macOS arm64 with JDK 21.0.6 (target 17),
Maven 3.9.11 and Python 3.14.3. It used the code and snapshots committed in `d0ea6d78`. Core and CLI
verification passed. Every scored corpus suite ran and read-only `python3 tools/corpus/merge_scorecards.py`
passed. The overall Maven run reports the same `LayoutFidelityTest` failure as `12dec959`: two I2 violations
and one I1 violation in CLS-30/b,g. The optional standalone corpus layout sweep retains its existing skip.
An earlier run hit Batik worker exhaustion after timeouts on unchanged official SVGs; the fresh full
run recovered the measured corpus coverage. No oracle run, reference source inspection, or baseline
scorecard approval was performed. The local evidence is under `target/width-fit/` in the implementation
worktree, including `base.log`, `final.log`, `final.compare`, the per-suite scorecards and the read-only
merge output.
