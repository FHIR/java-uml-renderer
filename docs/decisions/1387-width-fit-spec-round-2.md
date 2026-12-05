# 1387 Width-fit spec round 2: note order, detours, initial order

Date: 2026-12-04. Spec session (oracle `plantuml` 1.2026.10, `!pragma layout smetana`; no Maven run, no Java written). Behaviour
is in [width-fit.md](../spec/width-fit.md) sections 14 to 23. This record keeps the decisions, the evidence and what stays open after
[decision 1384](1384-width-fit-rules-implementation.md), which implemented [1381](1381-width-fit-spec-probes.md) and left four files
failing T1: `TEHIK-EE/ig-ee-allergy` `sample`, `hl7-eu/laboratory` `microbiology-workflow`, `hl7ch/ch-vacd` `concept-mappings` and
`tewhatuora/fhir-sdhr` `fhir-sdhr-resource-model`, plus the class/description L1 revert (`800ff27b`, `20cb5fed`).

## Decisions

1. **N1 (pinned).** Left to right, the `note top of` notes of one flat chain sit together immediately before the chain's first noted
   member, the note of the last noted member outermost (STA-11 `a`–`e`, 11 scratch chains). It explains the rank-0 order of
   `microbiology-workflow`; ours puts each note directly before its own target.
2. **D2 (pinned on visible probes; corridor partial).** A flat edge spanning nodes of the first rank is routed outside it with joints on
   `J = column left − off`, `off = ranksep / 2` without edge labels and `ceil(ranksep / 2) / 2` with any label or `note on link`. With N1 the
   detour in `microbiology-workflow` is the hidden link from the outer note to its target, and its labelled offset is why the oracle's
   shift is 11.371 and not about 27 (bisection of the file, STA-11 `n` against `o`).
3. **S2 (pinned).** The oracle's router fits each cubic with arms of `4/9 × chord × 2^−k` (`k` = 0 to 3, the first that stays in the
   corridor), bisector tangents at interior polyline vertices and zero tangents at node centres. Visible probes match exactly (STA-11 `g`–`k`,
   STA-10 `m`), the hidden ones within 0.2 px except two start-disc labelled cases (1.1 px, the split choice). Corpus interior cubics carry
   exactly these arm ratios (4/9 in 38 % of class cubics, 2/9, 1/9, 1/18 in 8 % more; the rest are straight segments). It reproduces the
   `sample` width to 0.001.
4. **O3 (pinned) replaces O1's statement order.** The initial order is a depth-first search with roots in creation order and each node's
   out-edges in **creation order of their targets**. An edge reversed by cycle breaking follows the forward ones (A1). An edge to a composite
   state precedes a long edge whose sink was created earlier; this exception remains observed only. Evidence: STA-12, CMP-22, the
   re-read STA-09 blocks; by hand it reproduces the complete stored rank orders of `ActorsAndTransactions` and `concept-mappings`. That
   closes 1381's open question 3 (label order inside a rank) and replaces the statement-order sentence of
   [state.md](../spec/state.md) section 6.3 (the O1 line citing STA-09/a–f). That file is left to its next edit to avoid conflicting
   with parallel work. Ours uses statement order for state diagrams (`fa512b64`) and creation order per rank without the search for class
   and description diagrams. Both differ on STA-12 `a`, `c`, `d` and CMP-22 `b`, `c`, `e`, `h`.
5. **L1 in class and description diagrams: keep the rule, add O3.** In both files the trial lost, the stored labels are on L1's rank. The
   `ActorsAndTransactions` loss comes from the rank order (`SA` last instead of second) and the sink's placement that follows (the stored
   sink sits at the median of its five in-edges). The `orders-model` loss is a direction-bias threshold crossing (1.34 against 1.3; `HEAD`
   already 1.21, official 0.76) caused by its frame arrangement; L1's slots only add width. Re-apply L1 to class and description together
   with O3, and read any `orders-model` loss as its frame arrangement.
6. **Frame ranking stays stalled (D15).** CLS-31 adds eight blocks (statement order, visibility, up-link length and sibling against nested
   frames). No tried reading fits all of them; the remaining questions are listed in spec section 21.
7. **Feature cases** `STA-11-ltr-note-gather-detour` (15 blocks), `STA-12-sibling-creation-order` (5), `CMP-22-initial-order` (10) and
   `CLS-31-frame-rank-probes` (8) are committed with stored official output (`tools/oracle/run <case>`, 38 images `ok`). Their `ours/`
   snapshots come from a scratch `javac` build of `84799349`. Before use, that build reproduced the committed snapshots of STA-07, STA-09,
   STA-10, CMP-21, CLS-19 and CLS-30 byte for byte. The implementer re-approves them with `./mvnw verify -Dconformance.approve` when rules land.

## Evidence per file

| File | Before (1384) | Now explained | Still needed |
|---|---|---|---|
| `microbiology-workflow` | `X` 1334.1, window 1328.3–1333.3 | Every rank of ours is the official + 5.695; the whole difference is the shift (ours 17.066, official 11.371). `X = 1317.054 + s` passes for `s` in 11.25–16.25. N1 + D2 + S2 give `s` 12.479, `X` 1329.53 | Implementation; the exact split choice is not needed for the window |
| `sample` | `X` 492.7, official 546.719 | S2 from the vertices (462.5, 80), (462.5, 99), (455.5, 509) and the end centre (359.5, 575) gives control 541.719, `X` 546.719 exactly | O3 and an x placement putting `State1`'s long edge at 462.5 and 455.5 and the end disc at 359.5 (tolerance about −2 to +0.4 px on the last vertex) |
| `concept-mappings` | renders unscaled (724 < 800) | All label ranks (L1) and all rank orders (O3, A1) | Its x placement: rank 2 starts at 151.755 by balancing, not packing (the L1 trial packed it: 828). Its right margin `R + 4` is also open |
| `fhir-sdhr-resource-model` | accepted failure | Nothing new | Frame ranking (spec section 21) |

## Recommended implementation order

| Step | Rule | Effort | Verify on | Expected |
|---:|---|---|---|---|
| 1 | O3 initial order (state, class, description), with A1 | medium, ordering | STA-12, CMP-22, STA-09 `a`–`f`, LAY order probes | Broad: needs a full corpus run; likely moves T2 both ways |
| 2 | L1 for class and description, on top of step 1 | small (re-apply `800ff27b`) | CMP-21, CLS-30 `i`; corpus `ActorsAndTransactions`, `orders-model` | `ActorsAndTransactions` keeps T2 (prediction, not run) |
| 3 | N1 note gathering, left to right | small, state notes | STA-11 `a`–`f`, STA-10 `l`–`n` | Prerequisite of step 4 |
| 4 | D2 joint offset and S2 arms for the first-rank detour, with the note link as the routed edge | medium, D1 path | STA-11 `f`–`o`, STA-10 `l`, `m` | `microbiology-workflow` T1 (`X` about 1329.5) |
| 5 | S2 as the router's general cubic fit | large, router | every graph probe; T3 | Path terms of `X` and T3 similarity; needed by `sample` |
| 6 | x placement matching the oracle (median sinks, long-edge columns) | large, open | `sample`, `concept-mappings` | Not specified here |

## Open questions

1. The split vertex of S2 when a fit fails (STA-11 `l`, `n`, `microbiology-workflow`: the oracle splits at the tail-side corner and the last
   joint) and the half-pixel slot of start discs.
2. Whether R-D1's cycle breaking also follows target creation order (O3 is measured on the initial order only; graph-layout 20.2 rejected
   head order once on `interoperabilitymodel`).
3. Why an edge to a composite precedes an earlier-created long-edge sink (STA-09 `a`, `c`), while a plain sibling keeps creation order (STA-12 `e`).
4. The D1 right margin: `R + 5` in three cases, `R + 4` in `concept-mappings`, where the leftmost curve extremum is 6.032 and something else
   sets x 6.
5. The x placement of `concept-mappings` rank 2 and of `sample`'s long-edge chain.
6. Frame ranking (spec section 21, questions 1 to 3), SDHR.

## Validation

No Maven run (the checkout is shared with the activity implementer), no Java written. Oracle runs: the four new cases (38 images) and about
110 scratch probe blocks plus the four natural corpus renders, PlantUML 1.2026.10, macOS arm64, Java 21.0.6. Our output came from scratch
`javac` builds of `f690969b` and then `84799349` (the later commits change only activity and furniture code; the new snapshots are
identical under both), and of the reverted trial `800ff27b`. The trial's T2 losses were reproduced with the repository's comparator,
compiled from `HEAD` into scratch, with `--no-raster` on the three affected corpus files. The detour and spline numbers come from a throwaway
Python prototype in the session scratch directory. The corpus sources and stored official output were read only.
