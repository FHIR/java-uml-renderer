# 1379 Repair edge detours that enlarge width-fitted graphs

Date 2026-12-04. Implementation from the stored official SVGs, corpus inputs, and feature probes.
Follows [1370 §4](1370-owner-answers-after-m5-round-2.md),
[1375](1375-direction-and-scale-review-pages.md), and [scale.md §10](../spec/scale.md#10-the-natural-size-x-the-rule-round-3b-decision-1362).
Activity placement runs separately.

## GFE routing

The rightmost node in `gfe_coordination` is `documentreference`. Its natural right edge is x 1115.637 in
the official SVG and about 1116.66 in ours. In the official drawing the path control points stay left
of that node. The rounded node slot plus 15 determines the natural width of 1131.

Our routes to `uscorepractitionerrole` from `gfetask` and `gferequestinfo` detoured around the
last column. The curve controls reached x 1150.5, which made the path term (rightmost control point
+ 5) the largest. A third route to `uscorepatient` reached x 1130.6 for the same reason.
The two paths to `uscorepractitionerrole` still have alternative ways past the obstacles inside
the width reserved by the boxes.

`LayeredLayoutEngine` now tries its existing visibility router when a repaired path's control polygon
extends beyond the natural width of the node and cluster boxes. A replacement for a clear detour must
fit inside that width after clipping and smoothing. The box bound uses the same rounded node slots
and cluster margins as the fit calculation. The existing collision escape and routing deadline still
apply. A route that needs the extra space continues to contribute its full control polygon to the fit.

This brings our fit width from about 1155.5 to 1132 and the fitted font from 12.407 to 12.664 px
(official 12.676 px). Our written canvas moves from 1009.423 × 636.318 to 1024.905 × 649.498 px
(official 1024.905 × 727.031 px). The different order in the last column still affects the height and
route shapes. `DescriptionRendererTest.aRepairedRouteCanStayWithinTheWidthReservedForTheNodes`
exercises a reduced fan-out through the public renderer. Its 256 px fit renders 250.259 px before
the routing change and 257.113 px after. A separate official SVG for the reduced diagram requires a
spec session. The existing feature fixtures use their stored official SVGs and committed snapshots.

## Six graph files

Natural widths below are recovered from the scale and corresponding SVG font sizes. For
`concept-mappings` the previous renderer uses unit scale under the cap, so its written width is shown.

| Case | Natural width, official / before → after | Governing extent and layout result | Tier result |
|---|---:|---|---|
| `TEHIK-EE/ig-ee-allergy/sample` | 546.7 / 508.5 → 508.5 | Official extent comes from the curve from `State1` to the common end (control x 541.7 + 5). Our extent comes from a transition label. `State1` sits at x 44 instead of 402.5 and the composite right is x 380.5 instead of 299. The output establishes the desired order but does not identify the ranking or placement rule that yields it. | T1 fails, T2 passes |
| `IHE/pharm-mm/order-statuses` | 363 / 488 → 488 | Both widths are the `State3` right edge + 7. The inner `ended` composite ends near x 340 in both. The outer start branches to two members, and our cluster-local placement leaves `unknown` to the right of `error` at x 382 rather than to the left of `draft` at x 34. The extra cluster spread and the relative member ranks need placement evidence. | T1 fails, T2 passes |
| `hl7-eu/laboratory/microbiology-workflow` | 1328.4 / 1346.0 → 1346.0 | The rightmost polygon is the property note on line 74, attached to `orgProps1`. The official right is x 1323.4 with 5 to the fit boundary. Ours is x 1331.0 with about 15 to the boundary. Corresponding note text widths agree to 0.01 px and the note starts about 7.6 px farther right. The stored TB state-note fixtures have roughly 15–16 px from rightmost note to written canvas. Applying 5 alone would still give about 1336, outside the 1328.3–1333.3 window. | T1 fails, T2 has an existing exception |
| `hl7ch/ch-vacd/concept-mappings` | 1046.0 / 730 → 730 (uncapped canvas) | Natural text lengths agree to about 0.01 px, including the multiline hyperlink labels and `SMIG`'s 240.25 px text. The rank sequence of the five nodes agrees. The official `SMIG` starts about 370 px farther right and the labels occupy substantially different cross-axis slots. Its right edge is x 1042.0, about 4 px below the fit width. The evidence isolates label slots and arrangement, and leaves the exceptional node margin unresolved. | T1 fails, T2 passes |
| `HL7/davinci-pct/gfe_coordination` | 1131 / 1155.5 → 1132 | Prefer an obstacle detour inside the box-determined width where one exists. The node term now wins as it does in the official SVG. | **T1 gains**, T2 passes |
| `tewhatuora/fhir-sdhr/fhir-sdhr-resource-model` | 1238.7 / 1397.0 → 1397.0 | Official extent comes from the route from `condition` to `HPI` (control x 1233.7 + 5). Ours comes from `SDHRFrame` (right x 1390 + 7). The official ranks separate `condition`, `medicationrequest`, and `allergyintolerance`/`observation`; ours starts with all three of `condition`, `allergyintolerance`, and `observation` together. The identifier and Notes frames also sit on different ranks. Changing the route width alone cannot move the frame. | T1 still fails on width fit and retains the partial date-text exception. T2 has an existing exception |

## Spec needed for the five stalled cases

1. **Sample.** Keep a single composite with an internal chain, two outside states on a succession, and an
   end shared by the outside states and the composite. Vary the declaration order, the flat start
   link and the number of labelled transitions to the common end one at a time. Record which side of
   the composite the outside states take and which route or label sets the width.
2. **Order statuses.** Use a composite containing a short chain, a side link, and an otherwise
   disconnected member. Compare one and two transitions into members from the same external start.
   Measure whether the members reached by that start occupy a shared child rank and how the connected
   and disconnected members are packed across it. Add the nested terminal composite as a second probe.
3. **Microbiology.** Measure natural and fitted widths with an outside right note on the last rank,
   with and without a top note on a neighboring state in the same rank. Compare LTR and TB, rounded
   versus square corners, and legend present or absent. Record whether the outline, a rounded note
   slot, or another extent explains the +5, and where the right note's rank starts as ranksep varies.
4. **Concept mappings.** Vary one reverse edge and one skip-rank edge around a shared target, then
   repeat with short, long, and multiline link labels and with and without Creole hyperlinks.
   Measure whether labels occupy separate columns before node placement and which drawable determines
   the margin in a rectangle-only description with linked node text.
5. **SDHR.** Use an outer frame with two rows of members, a nested frame reached by multiple member
   links, and a sibling frame holding a note. Add the hidden horizontal and vertical hints and visible
   up/down links individually, then mix them. Record rank assignments, cross-axis slots, and the first
   point at which a route leaves the outer frame. Compare default routing with `linetype ortho` after
   the rank behavior is isolated.

## Validation

Full Maven verification uses the pinned corpus and stored official output. The read-only scorecard
merge compares against the committed ratchet. No comparator settings or exceptions changed.

| Corpus measure | Before | After |
|---|---:|---:|
| T0 | 1699 | 1699 |
| T1 | 1692 | 1693 |
| T2 | 1620 | 1620 |
| T3 | 1189 | 1189 |
| Graph T2 | 716 of 758, 42 accepted | 716 of 758, 42 accepted |
| Scaled graph T2 | 18 of 27 | 18 of 27 |

The only tier change, at both file and image level, is T1 for
`HL7/davinci-pct/input/images-source/gfe_coordination.plantuml` (`gfe_coordination.svg`).
Its raster similarity moves from 0.3554 to 0.3043 and both scores are below the T3 threshold.
The other five graphs in the table and `HL7/cgm/flow` are the remaining T1 failures.
The baseline is ready for the orchestrator to refresh after integration.

Validation finished at 2026-12-05 01:42 UTC on macOS arm64 with JDK 21.0.6 (target release 17),
Maven 3.9.11, and Python 3.14.3. Inputs were `e6439ff6` plus this change. The full
`UML_CORPUS_DIR=… ./mvnw verify` passed in all four reactor entries, including the new renderer
regression and the existing feature snapshots. The optional standalone corpus layout sweep was
skipped by its existing prerequisite. The scored suites all ran, and
`python3 tools/corpus/merge_scorecards.py` passed. Run output remains in the local
`scratch/1204-01/` logs and the suite scorecards under `target/conformance`.
