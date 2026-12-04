# 1362 Spec round 3B: cluster layout, the natural-width rule, nodesep, plain actors, define and bare-element forms

Date: 2026-12-04. Spec session (oracle 1.2026.10, Smetana, SANDBOX; no `./mvnw`, no Java, no baseline change; a concurrent session 3A is [1361](1361-spec-round-3a.md)). Answers requests 5 to 9 of
[1360](1360-graph-invariant-triage.md) section 3, the open `scale N width` question of [1356](1356-scale-fit-implementation.md) and the three PRE cases left open by [1348](1348-owner-answers-after-m5.md).
Status words follow D15: **pinned** (every probe and every checked stored image agrees), **partial** (named exceptions), **not derived**.

## 1. Ranked rules (by corpus files each could gain)

| # | Rule | Where | Status | Files it could gain |
|---|---|---|---|---|
| 1 | **C1** order inside a cluster is reversed (flat, linked and braced members); braced empty rectangles are one-rank siblings | [graph-layout.md 20.1](../spec/graph-layout.md) | pinned | `medcomdk/TestSimpleDiagram` (request 6, likely), `ansforge/prescription`, `hl7-eu/overview` (member order; each also needs 2) |
| 2 | **C2** a cluster endpoint is an anchor node (16 wide, 34 of left padding, outside node centred on it) | graph-layout.md 20.2 | pinned top to bottom, partial left to right | `hl7-eu/overview`, `ansforge/prescription`, and the 5 to 8 description files with `R --> cluster` that fail on member placement |
| 3 | **C3** rank height includes a tall note | graph-layout.md 20.3 | pinned (two probes) | part of the 12 note files of request 4 (the vertical drift), not by itself |
| 4 | **C4** nodesep floor: the oracle never gaps below `nodesep - 0.5` (no squeeze) | graph-layout.md 20.4 | pinned (3 diagrams) | `phrsfm relationships` (ours violates the floor: ours' bug, request 8 closed) |
| 5 | **T1** plain actor heads: the participant margin (20/15) is not applied to actors; the label font is Verdana | [themes.md 15](../spec/themes.md) | pinned on 8 pairs | `fhir-henvisning-use-cases-claude` (request 9), possibly 2 MII `Workflow_Capability` |
| 6 | **X1 + X2** natural width: node `round(w)` lattice, X is a max of node +15, cluster +7, label +7, path control point +5 | [scale.md 10](../spec/scale.md) | pinned for the terms, partial for notes | at most 1 of the 8 `scale N width` files (`2023genderharmony`, Y, plausible); the rest are layout (see 3) |
| 7 | **S1** `scale abc` / `scale 0` / `scale -3` forms; the state +5 depends on the drawn direction | scale.md 11, [errors.md 10](../spec/errors.md) | pinned (49 blocks) | 0 corpus files (the class and object parsers must raise; feature cases) |
| 8 | **P1** a function-like macro (`!define N()`, `!definelong N`) is called only as `N()`; an object-like one only by its bare name | [stdlib.md 12](../spec/stdlib.md) | pinned (16 blocks) | 0 corpus; explains the `PRE-06-define` line 12 / 13 |
| 9 | **B1** a bare element line (`Foo #fff`, `Foo $t #fff`, `Foo <<s>>`) is `actor Foo ...` | [description.md 16.1](../spec/description.md) | pinned (26 blocks) | 0 corpus; feature case |
| 10 | **B2** ArchiMate arrow words: `~` dotted 1,3, `@` circle r 6, `>>` small triangle, `|>` hollow, `\\` no end, single `\` an error | description.md 16.2 | pinned (37 words) | 0 corpus; feature case |

Ranks 1 to 5 are where corpus files are; none of rules 1, 2 alone is sufficient for `prescription` (see 3).

## 2. The `scale N width` rule (answer to 1356's open points)

State of X: `X = max(node left + round(w) + 15, cluster right + 7, label right + 7, path control point + 5, ...)`, canvas `floor(X) + 1`, `f = N / X` capped at 4 (scale.md 10.1, 10.2; 33 of 33 `COM-13` blocks, 184 of 199 class images, 67 of 87 description images). Answers to the specific questions:

- **Node-box extent vs edge/label extent vs cluster margins:** all three, taken as a maximum, with margins 15 (node), 7 (cluster, label), 5 (path control point polygon). Ours uses 8 for the path term (worth 3 px) and real widths for nodes (worth 0 to 1 px).
- **`scale abc` in class and object blocks:** an error at the statement line, as in every other family; ours drops it (scale.md 11). `scale 0` is `Scale cannot be zero`. `scale -3` is the link `scale - 3` (a class/component/sequence block draws, a state/activity/mindmap block fails on the next line).
- **`left to right` state +5:** it depends on the drawn direction of the crossing link, vertical only; `x -r-> a` in left to right mode is vertical and has it (scale.md 11).

## 3. Per file: do the rules put the eight `scale N width` files inside the window? (honest, D15)

| File | Verdict | Why |
|---|---|---|
| `2023genderharmony` | **plausible yes** (Y) | a 15 margin below the note's slot gives 501.1, inside 500.6 to 502.0; ours 502.5 is the old 16.4 below the note bottom. Not run (no build in this session) |
| `gfe_coordination` | no, 2.7 px over | ours routes a control point to x 1130.6 where the oracle's edges stay below 976; margin 5 (not 8) would give 1135.6, still above 1132.9: **routing**, not the rule |
| `microbiology-workflow` | no, 2.8 px over | a polyline corner 7.6 px further right than the oracle's: **layout** |
| `flow` | no | oracle `X` is partition right + 19 (one file, not generalised); ours is 24 narrower: activity layout |
| `sample` | no | oracle `X` = path control point + 5 exactly; ours places State1/State2 on the other side of the composite: rank order |
| `order-statuses` | no | 126 px of arrangement |
| `concept-mappings` | no | link-label nodes far narrower in ours; the oracle's own node term is **not derived** here (X = right + 4) |
| `fhir-sdhr-resource-model` | no | the arrangement differs |

So: **X1 and X2 gain at most one of the eight files.** Everything else needs its layout or routing fixed first. This is stated here so that the "needs a within 0.1 % to 5 % natural width" gate in 1356 is not read as a rule-shaped fix.

## 4. Probes added (all under `testdata/features/`, each with `case.puml` and the oracle's `official/`)

- `common/COM-13-natural-width` (33 blocks): single node sweep, pairs, labels, packages, clusters, state, title, notes; `common/COM-14-scale-statement-errors` (49 blocks): seven statements across seven families.
- `layout/LAY-40-cluster-anchor-and-order` (28 blocks): anchors, order inside clusters, braced siblings; `layout/LAY-41-nodesep-note-rank-arrow-style` (12 blocks): nodesep 5 and 10 on 30-node trees, arrow-style, ortho chain, tall notes.
- `preproc/PRE-06-definelong-call-forms` (16), `preproc/PRE-07-bare-element-lines` (26), `preproc/PRE-11-archimate-arrow-words` (37, with `index.txt`), `themes/THM-12-plain-actor-heads` (15).

The new directories have no `ours/` snapshots: the implementation session registers them (the 1356 convention); nothing was built here.

## 5. Not derivable (stalled, with cause)

- Crossing order inside a rank (O): `IDEA4RC_DATAMODEL` (request 7; arrow padding/margin has no effect, the rank of sources is the longest path, the width difference is order) is a **candidate exception** with the other order files.
- Notes in clusters (request 4's domain): `ansforge/prescription` stays failing even with C1 and C2 unless request 4 is settled.
- The vertical slot of a note (`2023genderharmony`, 15.4 below the drawn bottom against a slot of 83: half a pixel between two readings).
- `concept-mappings` X (right + 4), the activity partition margin +19, the left-to-right extra 8 of the anchor, which link geometries trigger the cluster +5 (all single-file or single-probe).

## 6. Owner points

1. Order of implementation: C1 then C2 (both small, both local to the layered engine's cluster handling), then C4's floor, then T1; X1/X2 in any case as noise removal.
2. `IDEA4RC_DATAMODEL` and `IDEA4RC_ModelOverview`: confirm as accepted failures (O), alongside the 30 of 1360.
3. Register `ours/` snapshots for the eight new probe directories in the next implementation session.
