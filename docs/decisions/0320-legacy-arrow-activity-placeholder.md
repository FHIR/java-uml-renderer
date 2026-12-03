# 0320: Legacy arrows between quoted names, as a placeholder

Status: accepted for M2; replaced by the full legacy-activity work (M4, `docs/spec/activity-legacy.md`).

Three corpus files (`IHE/pharm-mm`: `interoperabilitymodel`, two `state_transition_*`) are old-syntax activity
diagrams made only of `"A" -[#colour]r->[label] "B"` lines. The oracle draws them (T0 outcome `ok`, graph layout);
before this change we reported an error and no image, so they failed T0 and dragged the activity ratchet.

`LegacyActivity` (activity package) reads exactly that line form (quoted or bare names, `-`/`.` arrows, optional
`[#colour]`, optional direction `l r u d` or `left right up down`, optional `[label]` before the target) when the
block has no new-syntax statement. Boxes are the legacy activity look (spec activity-legacy section 2), sit on a grid
placed from the direction hints (`r` right, `d` down, `u` up, `l` left; unplaced targets only), and arrows are straight
lines with the six-point head and the label in 11 px text, each wrapped in a `link` group with `data-entity-1/2`,
`data-link-type="dependency"` and the shared `ent`/`lnk` counter that the oracle uses. Geometry is NOT fitted: T0 and the
link and object counts of T1 pass; T2 and T3 wait for the graph layout (M3). Any other line in such a block is a syntax
error.

Evidence: the three corpus files above; `docs/spec/activity-legacy.md` sections 1 and 2.
