# 1330 Sequence lane, frame and box extents: spec step

Date: 2026-12-03. Status: accepted (plan §8 M5; D15). A spec session, no library code. Findings are in
`docs/spec/sequence.md` section 18; the new cases are listed in 18.9.

## Why

After round 7 the sequence corpus sits at about 810 of 900 rule-based files (bar 855). The triage named lane spacing as the
largest group; the oracle probes show that lane gaps are right and that the misses are the extents of frames, boxes and
the canvas around notes, delays and wide titles.

## Decisions

1. Frame, box and canvas extents are specified as functions of the **natural** layout (natural lane span, note text end,
   delay text), not of the final lane positions. A box's title padding is computed once from the natural span and kept
   when messages widen the lanes (18.5). This is a design choice for the implementation: it keeps one pass for lanes and
   one for extents.
2. The frame rules of 18.2 and 18.4 are written as measured rules (36 past a note's text end, 19.48 around a delay text
   centred on the diagram's lane midpoint), not as a reconstruction of any internal model.
3. Two measured rules are left open on purpose (18.3 right overflow and the clamp of 19 against 34; the `x.plantuml`
   label shift). They are not written as approximations, because a wrong rule would move files that pass today.
4. The vertical-only group (18.7) and the SEQ-19 f and g font-size offset were not probed; no number is guessed.
5. The 95 percent bar is not promised from the sequence family: see 18.10 for the 835 to 845 estimate.

## Consequences

An implementation session works fixes 1 to 6 of 18.10 in order, each with its approved `ours/` snapshot, and updates the
corpus baseline with the files repaired per fix.
