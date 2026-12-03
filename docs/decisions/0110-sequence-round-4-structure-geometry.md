# 0110: Sequence structure geometry, burn-down round 4 (lane J)

Status: accepted. Builds on 0015, 0016, 0040, 0070, 0083, 0090. Evidence: stored official SVGs in
`testdata/corpus/official` compared through the T2 diff JSON and an element-by-element position diff; no oracle runs.
Several rules fit one or two files and are marked as such; the ratchet and the feature probes guard them.

## Result

Corpus sequence (761 files): T1 744 (unchanged), T2 585 to 607 (gate: T1 >= 99% = 754, T2 >= 90% = 685). No file went
from passing to failing at either tier. Feature probes unchanged (T1 36, T2 24 of 40); six `ours/` snapshots moved
closer to the official image (SEQ-08/g, SEQ-09/d, SEQ-12/j, SEQ-21/k, s, SEQ-19/k, l, SEQ-04/k).

## Fitted rules

- **Bar end after other items**: `deactivate X` after a `ref` ends the bar 5 below the ref and keeps the return line of
  a self message in place (ELGA UC_eMed_02_02). After a message that does not involve X the bar ends 8 below that
  message's line (ehi-scenarios: bars of 66.62, where a message of X gives 58.62).
- **Activation right after a frame opens** starts inside the frame (`cur + 8`), not on the row of the message before the
  frame (ehi-scenarios, group with `activate Patient` first).
- **Autoactivated self message** closed at once (`deactivate`) keeps the moved loop and label (IUA-processflow).
- **Bare `A ->`** (no target) is a stub that runs to the right edge of all other content minus 2, at least 22 right of
  its own lifeline (pharm-supply usecase-3, 8; RAD.IRA step5; SEQ-04/k is the lower bound with one participant). The
  stub does not widen a frame.
- **Frame left edge**: only a bar opened inside the frame (between its top and bottom) moves it 5 left; the old test
  also counted a later bar of the same participant (pharm-supply usecase-6, usecase-3).
- **Frame tab and label** keep the next lifeline 9 clear of the frame's right edge: `x(next) - x(first) >= tab + 9`
  (+ `label + 15`); fits SEQ-19/k and l exactly and fixed pharm-supply, `ig-guidance` sequence, terminology-fundamentals.
- **`deactivate` / `activate` inside a frame** takes the participant into the frame's extent (usecase-9 recall frames).
- **A frame holding only a delay** (`...`) is a stub 16 left of the middle of the outer lifelines (usecase-8 `Surgery`).
- **`->o` call**: the circle is at tip + 7 (so it moves with a bar), 0.75 above the shaft; its `return` draws the circle at
  the caller end (mXDE usecase-processflow). On a self message the circle is 1.5 left of the loop's return x (SEQ-08/g).
  This resolves the "one shift alone does not pass" note of 0083.
- **Block note indentation** is cut by the smallest number of leading blank characters (a tab counts one), not by the
  longest common prefix (davinci-epdx credential-consent-flow, bulk-p2p-exchange: `"  \t"` against `"    "`).
- **Short-form `note left` of the second participant** keeps its 30 px from the first lifeline only when the first head
  is narrower than 150; a note written `left of X` takes no room from it (gravitate-health wf-list-full,
  MessageFlowSequence, davinci-epdx bulk-p2p-exchange; smp-ig uc4/uc6, fhir-cow-ig ex1/3/5 keep it). The 150 is a
  separating threshold between the observed heads (68 to 79 against 273), not a measured constant.

## Left (about 154 files)

- `note over A, B` / `across` wider than the lifeline span by 60 to 90 (ndjsonflow, tewhatuora `Time passes`: the box
  runs from near the head's left edge to near its right edge and the text is not centred).
- Frame widths 4 to 7 wider with `skinparam roundcorner` (ndjsonflow 1 px), box title centring 1 to 3 px (mXDE
  processflowC).
- Tall self messages in groups (labOrder, print_new: +18 to +270), teoz layout, `Time passes` timing, gh-dicom-2 gap of
  106, Extractor/Evaluator gap of 920 in data-element-submission: not reached this round.
- Fonts, Padding, Cyrillic and title width stay with lane I.
