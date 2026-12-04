# 1331 Note placement in graph diagrams: spec, probes and the ranked fix list

Date: 2026-12-03. Session type: SPEC (oracle run, no library code, no Maven). Work: M5 long tail, release bar D15.
Evidence: `docs/spec/graph-layout.md` section 17; probes `testdata/features/layout/LAY-23` to `LAY-31` (official output
stored, no `ours/` yet); the stored corpus run of 2026-12-03 and its conformance snapshot; decisions 1320 and 1325.
Clean-room: every statement comes from probes we wrote and from stored output; our own `NoteShape`, `LayeredLayoutEngine`,
`LevelLayout` and `Ranking` were read as our code. No Graphviz or PlantUML source or jar was opened.

## Decisions taken

1. **A note is modelled as a hint edge with a newly created node** (graph-layout.md 17.2, 17.3): `note right of X` is
   `X -right-> N`, `note left of X` is `N -right-> X`, `top`/`bottom` are `-up-`/`-down-` hints, N created at its
   statement, hint blocks moving as a unit, several notes on one side stacking outward with the first declared farthest.
   This replaces "notes are strict same-rank merges" in `Ranking`. All 36 blocks of LAY-23 and LAY-24 and the order of
   the LAY-27/d cluster case are consistent with it.
2. **In LTR the note sides are the sides on the page** (17.6): `left`/`right` become adjacent ranks, `top`/`bottom`
   neighbours inside the rank. Our engine rotates the hints, which is wrong.
3. **The tip offset is an engineering choice, not the oracle's rule** (17.4). The oracle's tip sits -0.41 to +0.78 from the
   target's drawn edge (median +0.25), probably computed from the unsnapped position; I could not fit it. Alternatives
   for fix 1:
   a. tip 0.2 **inside** the edge (recommended): the pair gap becomes -0.2, a negative gap never fires I10, so the 10
      files that fail only on a gap of exactly 0.0 pass; simulated on 753 stored snapshots: +10 at T2, no loss in
      T0 to T3. Visible difference from the oracle: below 1 px.
   b. tip at the oracle's typical +0.25 outside: the gap would be positive and fire I10 where the oracle's has -0.14 to
      -0.35 (the very pairs that fail); rejected.
   c. reproduce the unsnapped geometry exactly: needs the rule, which is unexplained; revisit if the node positions in the
      engine become fractional.
4. **No tolerance, invariant or comparator definition is changed.** The fix list works on our engine only.
5. **LAY-23 to LAY-31 are listed in `LayoutFidelityTest.PENDING` by folder prefix** (the precedent of decision 1320), so the
   new probes are not new violations until the engine matches them; the implementation session removes a prefix when
   its probes pass. The `ours/` snapshots are left to the Maven owner (`./mvnw verify -Dconformance.approve`).
6. **LAY-26 block o ("no link defined") and LAY-29 block j (floating note in a state diagram, a syntax error) were
   dropped** because the oracle reports an error and writes no SVG; the behaviour is recorded in the spec text.

## Findings beyond notes (they matter more than their size)

- **Unlinked nodes** (17.10): a run of consecutive unlinked nodes in creation order is one grid component ordered by its
  first node's creation among the components; ours always puts the unlinked grid at the right. LAY-30. It affects every
  diagram with an unlinked class, not only notes.
- **Crossing removal** (17.8): LAY-31/a, b, g show that the oracle moves a last-declared node in front of the upper
  node while we reorder the lower rank. Not understood; a plain node behaves like a note. It is the main unknown
  behind the six N1 corpus files.

## Corpus: the 19 failing files

10 files fail only on the tip (fix 1). 6 uzinfocom floating-note files fail because the whole rank order differs
(crossing rule). `referral-states` (state) needs routing past the note, `authorization-model-nictiz` is a label overlap
(G-4) with the note 1.5 px off, `henvisningsmodel` is a different cluster layout (G-8). Reachable by note rules: 10, 0 to 2
more through the crossing rule; the other 7 to 9 are not note problems. The per-file table is graph-layout.md 17.11.

## Ranked fixes for the implementation session

Gate each step with `./mvnw verify` and the corpus run; the ratchet must not drop a file.

1. `NoteShape.outline`: tip 0.2 inside the target edge. +10 T2 expected, 0 lost in the simulation.
2. Notes as hint edges (`LayeredLayoutEngine` ~301 to 314, `LevelLayout` ~189 to 224, `Ranking`), visual sides in LTR.
   Probes LAY-23, 24, 28.
3. Unlinked-run component order (`LevelLayout` and the builders). Probes LAY-30.
4. Note on link: canvas margin +6, flat edge, stacked label, the node note after a link note (`graph` builders,
   `LayeredLayoutEngine`). Probes LAY-26.
5. Crossing tie-break (`Ordering`); research first. Probes LAY-31, LAY-25/b.
6. Cross-container notes and cluster rank sharing; stall-prone (decision 0500). Probes LAY-27.
7. GMN numbering (n = entity id - 1, ids shared with links): T1 only.

## Open questions for the owners

- `note left of P` for a package puts the note on the right (LAY-27/l) while `right of P` puts it on the left
  (LAY-27/c): unexplained, one probe each, no corpus file known.
- The new probes need `ours/` snapshots (`./mvnw verify -Dconformance.approve`); review that only LAY-23 to LAY-31 change.
