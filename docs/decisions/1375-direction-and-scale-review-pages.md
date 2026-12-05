# 1375 Direction and width-fit review pages

Date 2026-12-04. Implements the owner review pages of [1370](1370-owner-answers-after-m5-round-2.md) §§3–4.
Measurements use the pinned corpus sources, stored official SVGs and the current renderer's SVGs.

## Direction evidence

The rank axis is either horizontal (LR) or vertical (TB). The graph comparator recognizes the literal declarations
`left to right direction` and `top to bottom direction`. The other two direction keywords described for mindmaps are
outside this graph comparator's declaration rule. For an undeclared graph, the ratio of the summed absolute horizontal
and vertical displacements of the official link endpoints selects LR when it exceeds 1.3. The page shows the contributing
link count and both sums.

The comparator runs the same invariant checks with the other axis and with rank constraints derived afresh from the
official drawing. The canvas-area, main-direction (I1) and containment checks apply equally to both results. The page shows
the two raw T2 results and counts of same-rank violations (I3). Existing tier badges still show acceptance and its cause
from `exceptions.md`.

| Reading | Graph files passing T2 | Gains | Losses |
|---|---:|---:|---:|
| Scored axis (declared or inferred) | 716 of 758 | | |
| Undeclared defaults to TB | 734 of 758 | 26 | 8 |
| Opposite axis for every graph image | 675 of 758 | 27 | 68 |

The new list contains 99 files, the union of the files sensitive to either comparison and the 31 files with a
scored-axis same-rank failure. Each file passes a reading when all its graph images pass that reading.

[1353 §1](1353-comparator-t0-exceptions.md) measured 23 gains and 12 losses for the undeclared-TB policy, before the later
I10 and graph layout changes. Six historical losses still reproduce (both `imgOrderAttach-map` files, both
`imgReportAttach-map` files, `high-level-overview` and `2023genderharmony`). The other six now pass under both axes
(`FHIRServer`, `Slicer`, the two `ActorsAndTransactions` files in ITI.Finance and ITI.PCF, `data-model` in pharm-medo,
and `IDEA4RC_ModelOverview-no-colors`). Two current losses join the earlier six (`abstractmodel` and
`henvisningsmodel m organisationer`). Decision 1353 records only the total of the historical gains. Later work
changed both the I10 gap check ([1358](1358-graph-t1-residue-and-i10.md), [1360](1360-graph-invariant-triage.md),
[1374](1374-review-fixes-round-d.md)) and the geometry ([1363](1363-graph-rules-implementation.md),
[1365](1365-graph-member-offset.md)), so the current policy comparison uses different inputs to the invariant checks.

The scorecards under `target/conformance` have an optional case-level `review` map keyed by image name. Its direction
entries report the scored and opposite axes, raw T2 results and I3 counts. For T1 failures the map also carries the first
comparison issues and applicable I10 metrics. The review tools read these from the local run, and the corpus merge
omits the map on approval. The committed ratchet schema and results are unchanged.

## Width-fit diagnosis

Canvas sizes below are the SVG root dimensions in px. Font values are SVG sizes in px for corresponding text.
Estimated natural widths use the written font divided by its unscaled font size to recover the observed fit factor.
For SDHR this includes `300/96` from dpi. I10 units are the comparator's independent measurements or fallback values.

| File and directive | Observed oracle → ours | Best-supported cause |
|---|---|---|
| `HL7/cgm/flow`, `scale 500 width` | Canvas 500.400 × 602 → 500.446 × 622.698. Font 9.676 → 10.009. The rightmost partition ends near x 704.4 → 680.4 in natural units. T2 reports +3.44% height and 23 position violations. I10 does not apply to this rule-based activity. | Partition and activity placement. `ActivityRenderer` fits from `ActivityLayout.Result.maxX() + 19`. The measured right edges account for the fit width difference (about 723.4 → 699.4), so the larger font follows the smaller natural layout. |
| `TEHIK-EE/ig-ee-allergy/sample`, `scale 600 width` | Canvas 600.308 × 662.863 → 611.230 × 711.528. Font 15.364 → 16.520. I10 1.097 → 1.180, default link stroke. In natural units, `State1` moves from x 402.5 to 44 and `State2` from x 360.5 to 347.0. The composite right edge moves from x 299.0 to 380.5. | State placement changes the path extent. The oracle puts both standalone states to the right and a cubic control point at x 541.7 gives a fit width of about 546.7. In ours `State1` sits left of the composite and `State2` straddles its right edge. The fit width is about 508.5. T2 still passes. |
| `IHE/pharm-mm/order-statuses`, `scale 600 width` | Canvas 609.917 × 722.314 → 607.377 × 531.148. Font 23.140 → 17.213. I10 1.653 → 1.230, default link stroke. The `State3` composite ends at natural x 356 → 481. | Composite and rank arrangement. Adding 7 to the right edge explains the fit widths of about 363 → 488. The state border-crossing adjustment in `StateScene` affects the written canvas. T2 still passes. |
| `hl7-eu/laboratory/microbiology-workflow`, `scale max 1100 width` | Canvas 1100.476 × 487.720 → 1101.634 × 432.318. Font 13.249 → 13.076. I10 1.000 on both sides (unknown). T2 records two I6 note overlaps and an I8 transition through a note. The outer corner of the note at source line 73 is x 1323.4 → 1331.0 in natural units. | State note slots and extent. The moved note corner explains part of the fit-width difference (about 1328.4 → 1346.0). The effective margin beyond that corner also grows. Check `StateScene`'s note placement and the boxes supplied to `LayeredLayoutEngine.finish` before changing routing or margins. |
| `hl7ch/ch-vacd/concept-mappings`, `scale max 800 width` | Canvas 800.762 × 349.521 → 730 × 448. Font 10.707 → 14.000. Comparator I10 0.765 → 1.000, one exact side and the other by stroke ratio. The `SMIG` right edge is x 1042.0 → 672.3 in natural units. | Description rank arrangement and label widths. Long URL text and multiline labels take less space in ours. Opposing links in the TD/SMVC group also use different slots. The oracle fits a natural width of about 1046, while ours fits under the cap at unit scale. T2 still passes. |
| `HL7/davinci-pct/gfe_coordination`, `scale 1024 width` | Canvas 1024.905 × 727.031 → 1009.423 × 636.318. Font 12.676 → 12.407. I10 0.905 → 0.886, default link stroke. The right edge of `documentreference` is within about 1.1 natural px of the oracle. The furthest link control point is near x 971 → 1150.5. | Routing sets the fit width. The oracle's node box sets a width near 1131. Ours takes the outward control point plus 5 in `LayeredLayoutEngine.finish`, giving about 1155.5. The written canvas uses its own extent terms, so it can fall short of 1024 after fitting. T2 still passes. |
| `tewhatuora/fhir-sdhr/fhir-sdhr-resource-model`, `scale max 340 width`, dpi 300 | Canvas 1062.725 × 1516.463 → 1063.261 × 1290.668. Footer font 10.293 → 9.127. I10 1.000 on both sides (unknown). The natural `SDHRFrame` right edge moves from about 1209 to 1390. T2 shows four I9 labels over `allergyintolerance`. | Class and cluster arrangement. The oracle's longest route reaches natural x 1233.7 (fit width about 1239); ours is bounded by the outer cluster plus 7 (about 1397). The date text differs independently and retains its partial T1 exception. The width-fit T1 failure still counts. |

`ScaleSpec.factor` divides the width target by the natural width, capped at 1 for the `max` form.
`FurnitureComposer` applies the resulting fit and dpi to the written drawing. The observed font ratios track
the fitting widths. The evidence points to placement, routing or natural extents in each case, with the I10 basis
relevant only to the graph gap check. The width-fit failures remain open under D15 for later layout work. The
existing graph T2 exceptions for microbiology and SDHR still apply to those geometry failures. Batik reports its
existing invalid `wavy underline` CSS raster failure for both SDHR images.

## Validation

The corpus Maven run and read-only scorecard merge passed. The run scored 1,699 cases, with T0/T1/T2/T3 totals of
1,699 / 1,692 / 1,620 / 1,189. Every case tier and every recorded multi-image tier agrees with the baseline.
The corpus Python tests, viewer Python tests and list check passed. Both pages built from the run. See the
[viewer README](../../tools/review/README.md#owner-review-of-direction-and-width-fitting) for the commands.
