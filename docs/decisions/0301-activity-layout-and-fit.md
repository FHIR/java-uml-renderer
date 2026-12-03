# 0301: Activity layout, fitted rules and known gaps

Status: accepted. Fitted from probes and corpus official SVGs; ratcheted by `ActivitySuiteTest`.

Layout is measure then emit: each node reports `Size(l, r, h, open)` around its axis, flows stack with 20 px gaps,
shapes are drawn before edges. Fitted constants live in `ActivityLayout` (action 20 px padding, hexagon
`max(text+24, 48)`, if spacing `max(hexW+20, b1.r+b2.l+20)`, while label gap 36.955, fork bars 6 px, lane gap 28 or
10, arrow-label gap label height + 28.315, partition content top +36.488 (29.488 when it opens the diagram),
swimlane band 17.297, notes width text + 21). The canvas is `floor(max+19)+1` including reserved extents.

Result at this commit: features (16 files) T0 16, T1 14, T2 7; images T1 127/135, T2 83/135. Corpus (47 files) T0 44,
T1 26, T2 8. The T1 >= 99% and T2 >= 90% gates are not met.

Known gaps (unfitted or only approximated): nested-if spacing (outer spacing 98.046 vs ours 85.65 in ACT-03/d);
partition holding an if (content shifted about 10.9 px); extra gaps inside while/repeat bodies (27.5 to 29.0) and
the repeat exit label; repeat canvas heights; switch; goto/label routing; detach/kill layouts; elseif chains
(approximate); title/furniture offsets in ACT-16; scale; the `<&icon>` glyph; `!theme` files and several
`<style>` probes (ACT-15).

Update: round 2 (decision 0310) closed the repeat exit label, loop body gaps, partition-with-if, package width, detach/kill, elseif-with-else and empty-then gaps listed above.
