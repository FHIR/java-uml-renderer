# 0002 Corpus triage: open questions, unknown files, oracle failures

Date: 2026-12-02. Work package: WP-0.5. Evidence: `python3 -I tools/corpus/triage.py`
(reads the manifest, `testdata/corpus/src/` and the stored oracle output; never runs the oracle).
Oracle: PlantUML 1.2026.10, Smetana layout, SANDBOX profile.

## Findings

- **Types.** Every SVG the oracle wrote names its own diagram type (`data-diagram-type`). Against
  that, the survey's label disagrees for 61 of the 1,659 rendered files: 42 "component" and 8
  "seq" files are class diagrams, 3 "seq" are description diagrams, 3 "newact" are description
  and 2 sequence, one "usecase" is class, one "seq" is state, one is both sequence and
  description. Feature evidence in
  `features.md` is now scoped by the oracle's type where there is one. The summary table's
  per-type counts are the survey's and were left alone.
- **The 26 unknown files** (33 rows, 26 distinct contents): 12 sequence diagrams that quote
  participant names without declaring them (`"A" -> "B" : x`); 9 description diagrams: 8
  actor / use-case sketches (`"x" as (use)`) and 1 ArchiMate diagram using the standard library
  (`!include <archimate/Archimate>`, which the oracle resolves); 3 legacy-syntax activity
  diagrams (`"A" -[#red]r->[label] "B"`; PlantUML calls them activity); 1 zero-byte file
  (`vsdclassdiagram.plantuml`, copied into 5 other rows as `mma-transaction1` etc.); 1 include
  fragment with no `@startuml` (`common.iuml`, not rendered by the publisher).
- **Answers to features.md §18** are in the grid rows marked (M0): sequence shortcuts 16 files,
  class body separators 48, crow's-foot 7, state concurrent regions 0, SDL shapes 2, mindmap
  `+`/`-` 11, Creole tree 65 (genuine), mindmap `left/right side` and directions 0, mindmap
  skinparams only `topurl` (31) plus three page-level ones. `linetype ortho` is in 180 files, 148
  of them class/object, so LAY-09 stays on the M3 critical path. The full skinparam list (185
  names) is `docs/survey/skinparams.csv`.
- **Priority changes under the P0/P1 rule** (50+ files is P0): SEQ-13 P0 to P1, CLS-04 P0 to P1,
  CLS-10 P1 to P2, STA-06 P2 to P3, MM-04 P1 to P3, MM-03 P1 to P2, MM-02 P0 to P1, TXT-11 P2 to
  P1 (milestone left at M5; it lives in class bodies, so the roadmap owner may want M3).
- **Oracle failures, 41 of 1,700 distinct `.plantuml`/`.puml` files** (all unique contents; the
  numbers are the same with duplicates counted once):

  | Class | Files | Cause | Treatment |
  |---|---:|---|---|
  | `Cannot open URL` | 14 | `!includeurl ICONURL/...` (13: hl7-be, IHE pharm-*, shc-vaccination) and one `!include FONTAWESOME/...` (sdhr); all need the network, which the sandbox blocks | Expected-error cases (T0): we must report an error too |
  | `Cannot load theme ihe-ro in ./themes` | 5 | IHE `RO.SMRT`: `!theme ihe-ro from ./themes`; the theme file exists next to the diagrams but the oracle resolves `./themes` against its working directory | Oracle-runner artefact, not an author error; see Open items |
  | Syntax error | 4 | `digraph` (Graphviz DOT) in fhir-saner; `repeat :text` then `fork` in patient-correction; a one-line `package "x" { node ... }` in us-safr; SDL shape `<` after an HTML entity in ITI.Finance | Genuine author errors; expected-error cases |
  | `no-diagram`, `@startuml` with no `@enduml` | 12 | Truncated sources (hl7-eu laboratory, cqf-measures, EEHRxF, medcomdk `chatgpt_allInOne`) | Publisher emits nothing and no issue; we must match |
  | `no-diagram`, no `@startuml` at all | 6 | Bare `class X {` / `component RIS` bodies (imaging-service-request, RAD.MADO), a theme file, a zero-byte file | Same |

  (The 12 + 6 rows add to the 18 `no-diagram` files; 14 + 5 + 4 add to the 23 errors.)
- **Counts reconciled with the survey.**
  - 1,682 images versus 1,797: the survey's figure counts the images of every file under an
    `images-source` folder (the only place the publisher renders), with each repository's copy
    counted again. Our 1,682 is unique contents only. Summing our oracle output the same way gives
    1,991 over all rows, of which 193 sit outside `images-source`; 1,991 - 193 = 1,798, one off the
    survey's 1,797 (one row is not in the manifest or not reproducible; not chased).
  - 1,659 ok versus 1,625 clean: the survey ran 1,730 distinct files in-process, ours renders the
    1,700 `.plantuml`/`.puml` ones (the other 28 are `.pu`, `.iuml`, `.wsd`; 2 more are gone from
    GitHub). The survey's 105 failures minus the roughly 54 include problems it says are now fixed
    leaves about 51; we have 41 failures, and the 28 files we do not render (6 `.iuml` helper
    fragments, 9 that use `!include` or `!theme`) can plausibly account for the other 10. That is
    an argument, not a measurement: the survey's per-file results are not in the repository.
  - Within our 1,659 ok files, 3 carry more than one image (2 files give 12, 1 gives 2); two `ok`
    files (medcomdk `CareCommunication*.puml`) wrap `@startuml` ... `@enduml` in a `/' ... '/` block
    comment and still produce one image, so block detection happens before comment handling. The
    spec for the source layer should say so.

## Open items (not settled here)

- The residual 10 failures in the first-bullet reconciliation need an oracle run over the 28
  non-publisher-extension files, which is a spec-session activity (they are outside the
  oracle runner's scope on purpose).
- Whether the publisher's real working directory would let the `ihe-ro` theme resolve. If it
  would, `tools/oracle/run` should run PlantUML from the image-source folder; that is a WP-0.3
  change, not made here.
- Whether the publisher enables network includes. If it does, 14 files are not expected errors.
  They stay expected errors (plan section 2 and features section 17 say includes are blocked).

## Consequences

`features.md` evidence for the affected rows is now measured; section 18 became a list of settled
answers. `triage.py` can be re-run to refresh every number after a corpus update.
