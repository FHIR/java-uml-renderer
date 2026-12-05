# 1334 Note placement in graph diagrams: implementation of the 1331 fix list

Date: 2026-12-03. Session type: IMPLEMENTATION (no oracle run). Work: M5 long tail, release bar D15.
Inputs: `docs/spec/graph-layout.md` section 17 and decision 1331, the probes `LAY-23` to `LAY-31` with their stored
official output, the stored corpus. Clean-room: our own code and our own probes only.

## Decisions taken

1. **Pointer tip 0.2 inside the target's edge** (`NoteShape`, commit 5fe365c), the alternative 1331 recommended. The real
   scorer agrees with the simulation: **+10 T2** (9 class, 1 description), nothing lost; the baseline moved from T2 1506
   to 1516.
2. **Notes are hint edges to a new node** (d094bcc). `Ranking` lost the strict same-rank merges; `LevelLayout` takes a
   note as a hint block whose members move together (`right of X` = `X -right-> N`, `left of X` = `N -right-> X`,
   top/bottom = down hints), with no reservation for the flat arc a hidden hint would get (`LevelEdge.note`). In LTR the
   sides are the page sides: left/right become adjacent ranks, top/bottom neighbours in the rank. Several notes on one
   side stack outward, the first declared farthest.
3. **Runs of unlinked nodes are components** (f4af8ca): a run of consecutive unlinked items is one grid, placed among the
   components by its first creation (reversed in LTR). A component with a note follows the head of the note's block,
   not its earliest item (LAY-27/d: `X` then `note left of A`: X, note, cluster).
4. **Note on a link** (3d85c65): note x = edge + 5, a floor-sized box, the label stacked above it with a 1.7 gap,
   flat edge and LTR: the note above the line and the label width floor(w) + 6.1; canvas right margin = label right + 7
   (the oracle's file shows +6; 7 is the value that keeps the stored cases within a pixel); the node note after a link
   note is drawn. Class, description and state builders; `EdgeSpec.noteLabel`.
5. **Outside notes stay outside the cluster in class diagrams** (a281645): `noteGroup` is the package whose block the note
   was written in; a note outside a block whose target is in a package is a root-level hint to the cluster, drawn left
   whatever side was written (graph-layout.md 17.9), anchored on the member's row. Description diagrams keep the old rule.
6. **Crossing tie-break: stalled (D15, two attempts).** The up-first sweep explains LAY-31/a, b, g but costs corpus
   files (T2 -4/+1, then -3/+0); reverted. LAY-31 stays a rule-unexplained family.
7. **LayoutFidelityTest.PENDING** lost the LAY-23 to LAY-31 prefixes: all 65 probe blocks of them are clean under the
   invariants (`-Dfidelity.pending`). Only the five LAY-18 blocks remain.

## Result

Corpus (`UML_CORPUS_DIR`, `merge_scorecards.py` without `--force`, ratchet clean): T0 1696, T1 1645, **T2 1516** of 1699
(baseline before: 1506). By graph family, T2 before to after: CLASS 427 to 436, DESCRIPTION 205 to 206, STATE 12, ACTIVITY
34, MINDMAP 90, JSON 3 (no family lost a file; T0, T1, T3 unchanged). Files fixed: the ten tip files of 1331 (`PS_Header-map`,
`2023genderharmony`, `ITI.XDS.VS` `metadata`, `cms-qmd` `logic-layers`, `CancerLogicalModel_LM` and `_LM_refs`,
`EpisodeEvent-map`, `HospitalPatientRecords-map`, `Radiotherapy-map`, `hsCharacteristics-bestpractice`). Fixes 2 to 5 move no
further corpus file by themselves: the six N1 uzinfocom files wait for the crossing rule, and the other nine failing files
are not note problems (1331). The timing guarantee of decisions 1201 and 1210 held (the scale probes of the suite pass).

## Not done, and why

- **Fix 5** crossing tie-break (above). **Fix 6** cluster rank sharing (LAY-27/b, k) and `note left of P` (LAY-27/l): needs a
  cluster that spans ranks (decision 0500). **Fix 7** GMN numbering: T1 only, not started.
- Positions of the probes differ by 1 to 4 px in places (text width, pointer base); they pass the invariants (T2), which is
  the judge of `LayoutFidelityTest`. Remaining differences found with a position comparison: LAY-23/n, t; LAY-24/i, l, n;
  LAY-25/g, i, p, s; LAY-26/b, l, n; LAY-27/c, d, f, g, j, k, l (d, f: vertical alignment of an unlinked node with the
  cluster's member); LAY-28/e, g, i; LAY-29/e, f, o; LAY-31/a, b, g.
- A counter-example to 17.9: CLS-28/o draws `note right of A` (A in P, edge to a root node) **right** of P.

## Open questions for the owners

- Why CLS-28/o puts the outside note on the right while LAY-27/f and /j put it on the left.
- Whether to keep +7 for the canvas margin of a note on a link, or model the oracle's unsnapped +6 later.
- The `ours/` snapshots of ten SEQ probe folders under `testdata/features/sequence` are untracked at HEAD (not part of this work).
