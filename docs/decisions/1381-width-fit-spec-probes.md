# 1381 Width-fit spec: rules behind five fitted graph widths

Date: 2026-12-04. Spec session (oracle `plantuml` 1.2026.10, `!pragma layout smetana`; no Maven run, no Java). Behaviour is in
[docs/spec/width-fit.md](../spec/width-fit.md). This record keeps the decisions, the evidence and what stays open. It answers the five
probe requests of decision 1379 (branch `t3/width-fit-layout-fixes`), which follow [1375](1375-direction-and-scale-review-pages.md)'s
width-fit diagnosis table.

## Context

Five corpus files fail T1 because `scale N width` / `scale max N width` divides by a natural width `X` that differs from the oracle's:
`TEHIK-EE/ig-ee-allergy/sample`, `IHE/pharm-mm/order-statuses`, `hl7-eu/laboratory/microbiology-workflow`, `hl7ch/ch-vacd/concept-mappings`,
`tewhatuora/fhir-sdhr/fhir-sdhr-resource-model`. Each was rendered by the oracle without its `scale` line (scratch only, not stored), compared with our CLI
output, reduced to purpose-written probes, and checked against the stored scaled output by hand.

## Decisions

1. **Seven rules are recorded** (spec sections 2–10), each with stored feature blocks. Statuses: pinned (every probe and the corpus file agree) or partial.
   - **W1** (pinned): under `hide empty description`, an empty state is `max(50, tw + 10)` wide and `max(40, n * 16.4885 + 10)` high, with the text block
     centred. **state.md 3.2 (`tw + 20`) is wrong.** The stored official output of its own probe `STA-01/p` shows `tw + 10`. This record supersedes that line.
     The fix is left to the next edit of state.md, to avoid conflicts with the parallel branch.
   - **G1** (pinned): in a diagram with any edge label or `note on link`, every rank gap is `2 * ceil(ranksep / 2) + m` (`m` = label slot, 1 without a label).
   - **F1** (pinned): left to right, a fork or join bar takes a rank slot of 16 with the bar at its left edge (24, top-aligned, top to bottom; already ours).
   - **L1** (pinned): a label node is on the exact middle rank of its edge's doubled span. A top-level composite counts as one rank, and a middle on the composite means the
     middle of its expanded span.
   - **O1** (partial): initial order by depth-first search (creation-order roots, statement-order out-edges, an edge to a composite first). Long edges then pass
     on the right of a composite in the `sample` shape.
   - **O2** (pinned): inside a composite, reverse declaration order (rule C1), then the head of a flat link placed directly after its tail. The start's link
     order does not matter.
   - **S1** (pinned): a self-loop label in a composite starts at the slot right + 20, and the composite ends at the label right + 17.
2. **D1 is recorded as partial.** A curve, hidden or drawn, that bulges left of every box shifts the drawing until the curve's true Bézier extremum is at x 6.
   The width is then `R + max(15 − s, 5)` in two cases and `R + 4` in `concept-mappings`. The margin rule and the shift amount (a router output) stay open.
3. **SDHR is stalled under D15** (spec section 8). With a member inside a nested frame, the oracle stops following R-D1. "Nested members as first search roots"
   reproduces three of four probes (`CLS-30` `d`, `e`, `f`) but not `b`/`g`, where two links are violated outright, and not SDHR.
4. **Feature cases** `STA-09-width-fit-order` (15 blocks), `STA-10-ltr-rank-gaps-notes` (14), `CMP-21-label-rank` (9) and `CLS-30-nested-cluster-rank` (9)
   are committed with stored official output (`tools/oracle/run <case>`). Their `ours/` snapshots come from the 2026-12-04 `dev` CLI jar. For these families, that jar
   reproduces the committed snapshots of `STA-04`, `STA-07`, `CMP-10` and `CLS-19` byte for byte. That keeps the snapshot check consistent without a Maven run in the
   shared checkout. The implementer re-approves them with `./mvnw verify -Dconformance.approve` when the rules land.

## Evidence (per file)

| File | Oracle `X` and its term | What the rules explain | What stays open |
|---|---|---|---|
| `sample` | 546.719, curve control 541.719 + 5 | O1 gives the order of every rank (composite left, both long edges right; `State1`/`State2` at x 402.5/360.5). L1 places all four labels. S1 gives the composite right 298.935 | The route of `State1→[*]` that sets `X` |
| `order-statuses` | 363, composite 356 + 7 | O2 gives `unknown, draft, error` and `active, onhold`. The start sits at the mean of its targets. `error`'s slot and `ended` end at 340, plus padding 16 gives 356 | Positions come from our engine once the order is right |
| `microbiology-workflow` | 1328.425 | W1, G1 and F1 reproduce all nine rank positions from rank 0 to the right note exactly (spec section 5). D1 explains the +5 and the rank-0 offset 11.371 (hidden `s1→s2` routed around `s2`'s top note) | The D1 shift is a route. W1 + F1 + G1 alone leave ours about 1.2 px under the window |
| `concept-mappings` | 1046.004 | L1 puts all eight labels on their ranks, two of them in `SMIG`'s rank (the 370 px). D1 explains the `x.755` offset | The order of label nodes in a rank, and D1's margin (4, not 5) |
| `fhir-sdhr-resource-model` | about 1239 (route) | Nothing beyond the measured ranks | Stalled: nested-frame ranking (decision 3) |

Smaller findings recorded in spec section 11: our description renderer adds about 16 after a link label where the class and state renderers add 7 (`CMP-21/h`, canvas 72 against 63),
and creole link text does not change a rectangle's size.

## Recommended implementation order

Small, exact rules first. Each can be verified on its feature blocks before any corpus run.

| Step | Rule | Effort | Unlocks | Notes |
|---:|---|---|---|---|
| 1 | W1 empty-state width | small, state renderer | part of `microbiology-workflow`; `STA-01/p` and `STA-10/a,b` | Re-approve the STA-01 snapshot |
| 2 | G1 labelled rank gaps | small, shared rank spacing | part of `microbiology-workflow`; every labelled graph moves by 1 to 2 px per gap | Needs a full corpus run: the change is broad and may move T2 or T1 both ways |
| 3 | F1 LTR fork slot | small, state | part of `microbiology-workflow` | Also centre the bar across the rank |
| 4 | S1 self-loop label in a composite | small | 2.6 px of `sample` | |
| 5 | O2 member order in a composite | medium, ordering | `order-statuses` (expected T1 if our placement centres the row as in `STA-09/g`) | Extends rule C1 to state composites with the flat-head move |
| 6 | L1 label rank | medium, layered engine | needed by `concept-mappings` and `sample`; `STA-09/l,n,o`, `CMP-21/a–e`, `CLS-30/i` | Touches every labelled skip edge in the corpus; run the corpus |
| 7 | O1 order tie rule | medium, ordering | needed by `sample` | Cross-check against the order probes of graph-layout 19.3 (LAY-32 to 34) |
| 8 | D1 left curve shift and margin | medium, finish step | last 1.2 px of `microbiology-workflow`; needed by `concept-mappings` | Margin rule open; implement the shift with `R + max(15 − s, 5)` and keep `concept-mappings` as a known miss |

Expected T1 gains: `order-statuses` after step 5 (likely), `microbiology-workflow` after steps 1–3 and 8, provided our router produces the same
detour for the hidden link. `sample` and `concept-mappings` need steps 6–8 plus routing and order that match. Gains are possible but not assured. SDHR: none
until the stalled rule is derived.

## Open questions

1. How a nested frame reached by conflicting up and down links is ranked (`CLS-30/b,g`, SDHR).
2. The right margin after a D1 shift (5 against 4), and whether the shift can be predicted without the router.
3. The order of label nodes within a node rank (`concept-mappings` rank 2), which is the crossing tie-break of graph-layout 19.3.
4. Why an edge to a composite is followed before an earlier long edge (O1, `STA-09/c`).

## Validation

No build was run (the checkout is shared with a parallel activity session). Oracle runs: the four feature cases (`tools/oracle/run`, 47 images, all `ok`) and scratch probes
(about 180 blocks) on PlantUML 1.2026.10, macOS arm64, Java 21.0.6, font hash `76c0e3e3…`. Our outputs came from the `dev` CLI jars built 2026-12-04 18:45/19:39, copied
before use. The corpus sources and stored official output were read only.
