# 0340: Activity corpus burn-down, round 4

Status: accepted. Evidence: stored official SVGs of the corpus files named below. Activity corpus before and after:
T1 41 and 46 of 47, T2 23 and 28 of 47 (feature probes unchanged at T1 15 / T2 8 of 16). No image dropped a tier.
Every rule below is an empirical fit to the stored official output unless it says otherwise; none comes from a model of
the oracle's algorithm.

- **Rank alignment of sibling branches** (`alignRanks`). In a plain two-branch `if`, elements of the two branches that are
  simple actions sit at the same height (rank) even when one branch has taller elements earlier; a branch that has ended
  keeps its last rank. A `label` opening a branch gives the sibling's second element an extra 15 (`orders-activity`).
  A note taller than the first action of a branch shifts that action down by half the excess.
- **Empty `else`.** `else (x)` followed directly by `endif` draws one path from the left tip of the hexagon with the
  label right-aligned at the tip. The path stands `max(hexW/2 + 19.2, b.l + 10)` left of the axis; as a lane column it
  reaches 13 further. The else-less branch shapes are drawn before the hexagon (text occurrence order matters to T1).
- **Swimlanes.** Draw order is per lane: band, that lane's shapes, left border; then the final right border; titles and
  edges after. A lane's content is the union of the branch columns of its decisions at offsets of half the branch spacing
  (`max(max(hexW,30) + 20, b1.r + b2.l + 20)`) either side of the decision axis, including the hexagon and the labels
  (right label + 1). A lane with no element on its own axis packs its columns 10 apart (ACT-08/f). This fixes the four
  `use-case-14-impfcheck-*` files (the `scale max` factor follows from the lane widths).
- **Trailing arrow.** The label of a labelled arrow ending a `repeat` body is drawn 6 right of the axis, 26 below the last
  element, when the `repeat while` has no exit label (`workflow-basic`).
- **Split in a frame.** A frame containing a `split` is padded a further 14 on each side (`HL7/cgm/flow`).

## Still open (not fitted)

- Nested `if` / `while` / `switch` spacing between sibling lanes: observed gaps of 10, 20, 30, 32.4 and 40 between the
  drawn extents depending on the content kind (workflow-overview, Condition-flow-Patient, routing-mdm-t02, routing-oru-r01,
  MII-PRO, patient-historic-load, practice-historic-load, UC_eMed_01_01_plancheck, 3-way-focusing). No rule found.
- `switch` case labels start at the axis; hexagon centring on the lane span including labels is off by about 2.3 in places.
- `!theme plain` margins and the plain `end` ring (flowchart-debugging, sf-activity-pdlgc).
- Notes keep trailing spaces in their width (`HL7/cgm/flow`: 8 trailing spaces count about 9 spaces; the note is 33 wider than
  text + 21). Not implemented; flow still fails T1 on the `scale` factor.
- Banner stretch to the canvas width (`member-match-consent-decision-flow` x2); an empty `fork` branch (`push-onboarding-flow`);
  `elseif ()` with an empty condition (`dsa_breach`); `elseif` chains (`3-way-focusing`); fork branch alignment in
  `workflow-basic`; split lanes plus a banner (`workflow-overview`).
