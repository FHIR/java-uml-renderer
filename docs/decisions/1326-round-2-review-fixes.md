# 1326 Round 2 review fixes: macro resource budgets, sequence `&` rows, tab stops, `scale 2/3`

Date: 2026-12-03. Implementation session. Reviews: `scratch/m5/review/round2-codex.md` and `round2-opus.md` of
`c4a9164..cb9cee9`. Decisions touched: [1323](1323-sequence-round-7.md), [1324](1324-stdlib-implementation.md),
[1325](1325-same-rank-engine.md).

Every claim was checked before it was fixed. The time and memory claims were taken from the reviewers' probes (24 s for 200
copies of a 251-byte block, 10.4 s for one 64 K value copied per step, a 66,001-character line with no issue, gigabytes from a
238-byte input); the new unit tests assert the bound with generous time limits (they would not terminate in that time on the
old code: the budget restarted per block and a step copied any number of characters).

## Findings and what was done

| Finding | Result |
|---|---|
| Codex 2.1 blocker, Opus I1: expansion exhausts the heap before a limit; a suffix pushed a line past the size limit | Fixed. New `Limits.maxExpandedChars` (default 4 Mi characters per block, with `withMaxExpandedChars`); every emitted line is charged before it is kept; the call suffix is checked before the joined line is built; define and value substitution check the prospective length before appending (no more building a long string and checking it after). |
| Codex 2.2 blocker: quadratic failed look-ahead (macro substitution) | Fixed by charging: every parenthesis scan and every substitution pass is charged by the characters it scans (1 step per 128), so an unmatched `f(f(f(...` or `%upper(%upper(...` line spends the budget and ends in a step-limit error instead of running for seconds. The scan itself is unchanged: matching all delimiters in one pass would change which `(` pairs with which when quotes are unbalanced. |
| Codex 2.2 blocker, second half: Creole table starts rescanning the same suffix (`CreoleParser.java:137-149, 212-225`) | **Probed, not reproduced, not touched.** A legend and a note holding 20,000 and 30,000 malformed table starts joined by `\n` (up to 180 K characters) render in the time of a trivial diagram (about 2.3 s including the JVM start, the same for both sizes): no growth with size was seen. Listed for a later parser round if a worse input is found. |
| Opus B1 blocker: step budget per block, no clock | Fixed. Steps are counted per source file (the `Preprocessor`, one per source), a step is charged for every 128 characters copied or scanned (string literals, sums, built-in results, substitutions, emitted lines), and the layout deadline (`start + layoutBudget`, the one the layout uses) is read inside the macro tick every 1024 steps. A violation is an error issue at the call line (`The macros ran for more than N steps`, `... longer than the time budget of PT30S`), never an exception. Plain lines of the diagram itself are free; everything run inside a macro or an include is metered, comments included. A block that includes `<archimate/Archimate>` costs about 630 steps. Macro bodies are no longer copied per call (the lines are read in place and reported as the call). |
| Codex 2.3 / Opus N1: nested expressions hit the JVM stack | Fixed. Expression nesting (parentheses, nested arguments) is limited to 64 and reports `Expressions are nested more than 64 deep` at the line; tested on a 512 KiB stack with 20,000 `(`, 15,000 `f(` and 8,000 `%upper(`. A `StackOverflowError` that still gets through (a combination of 64 macro levels and 64 expression levels) is an error issue `The macros are nested too deeply to be run` at the current line, not an "Internal error" at line 0. |
| Codex 3.1: a source named `<stdin>` is classified as a library file | Fixed. A file is a library file only if this run took it from the standard library; the name's shape no longer decides. Tested with `<stdin>`, `<x>` and `<archimate/Archimate.puml>` as source names. |
| Opus N7: procedure bodies take the caller's file for relative includes | Fixed. A macro remembers the file it was written in; a relative include in its body is resolved from there (the reported line stays the call's). |
| Codex 3.2: a taller `&` member moves the shafts but not the bars, crosses and created heads | Fixed (`SequenceLayout`). What a message does to bars, destroy crosses and the created head is registered with the message and redone when the row is laid out again. Tests: bar start, cross centre and created head follow the final shaft. |
| Codex 3.3: an open `&` row survives frames, dividers, delays and references | Fixed: they end the row, and so does the start of every branch. The oracle was not probed at these boundaries; this is the safe reading (an `&` there is a message of its own). Spec 17.1 says so. |
| Codex 3.4: signed numbers, 18-digit chain, unset equality | Fixed. `-2+3` is `1` (a `-` before digits is part of the number); integers are up to 18 digits and a sum beyond that is an error issue (it was text before); an unset variable is not equal to anything (`$u == $u` false, `!=` true), as spec 3.3 says. |
| Codex 3.5 / Opus I2: tab stops | Fixed in part. The stop is eight spaces of the run's own font: this reproduces both measurements exactly (32.906 for the plain 13 px of a message label, 36.914 for the bold 14 px of a title) and replaces two constants that held for those two fonts only. Other sizes and families follow by derivation, not measurement (spec 17.9 says so). Wrapped lines now fit a word with a tab from the pen position, not from the start of the word. **Skipped:** a literal tab in a class title and in a sequence legend line (the raw-tab behaviour predates the range and is open for TXT-13 section 4). |
| Codex 3.6: anonymous container id can collide with an explicit alias | Fixed. The anonymous container takes the next free `..N`; an alias with the same text, before or after it, is another element and an explicit one never merges into the anonymous container (error `Duplicate element declaration for '<name>'`). |
| Opus I3: provenance of the 25 recognised library names | Checked against the documentation page (plantuml.com/stdlib, read 2026-12-03): it lists archimate, awslib, azure, C4, cloudinsight, cloudogu, edgy, elastic, material, kubernetes, logos, office, osa, tupadr3, aws. The list in `StandardLibrary` is now exactly those (plus the three oracle-observed ones, which are among them); `cicon`, `gcp`, `font-awesome`, `devicons`, `classy`, `eip`, `ionicons`, `ibm`, ... were dropped because the page text read did not show them. The list only chooses the wording of the refusal ("not supported" or "unknown"). Spec stdlib 2 records the source. The last three names of the page were read from a model summary of its tail, not the page text. |
| Opus N2: `&&` / `||` evaluate both sides | Fixed as a choice: the right side is read but not evaluated once the left decides (no calls, no `!global` effects). The oracle's behaviour was not measured (spec 3.3 says so). **Skipped:** `evalValue` re-running user functions after an expression that turns out to be text (needs oracle evidence; the double effect requires a function with side effects inside text that is not an expression). |
| Opus N3 | Fixed with the 18-digit rule; `%upper` and the other built-ins now check the result against the value limit. |
| Opus N4: `----` rule generalised | **Skipped, documented.** Exactly four rule characters stays for all of `- = . _` and all families (it replaced `{3,}` from the legend evidence); spec creole-tables 6 now says which forms were measured (`----`, `====`, `....` in a legend) and that the rest is by analogy. Corpus-neutral. |
| Opus N5: `!endprocedurex` | Fixed (the end statement must be the whole word; also `!enddefinelong`). |
| Opus N6: `!includeurl <archimate/...>` | **Skipped by the spec:** stdlib 2 records that the oracle accepts it like `!include`. |
| Codex nit: null box fill in `TextDrawing.draw` | Fixed (a box without a fill draws nothing). |
| Codex nits: status prose of 1323, features SEQ-40 and TXT-08, creole-tables grid width | Fixed in the files. |

## Part B: the four files that lost T2 in decision 1325

- `journeymap` **recovered**: the form `scale 2/3` was not understood by the common-command parser (a warning, so no scale at all);
  it is the factor 2/3 (oracle: text 9.333 for 14, canvas 743.333 x 897.333, two thirds of 1115 x 1346). Applies to every family.
- `bloc_droits_sociaux_sante`, `infomodel`, `fhir-sdhr-resource-model`: two attempts each, **no gain, listed (D15)**.
  - `bloc_droits_sociaux_sante`: attempt 1 found that the oracle draws **no row for a blank line at the end of a class body**
    (`typeFinDroit : Code [0..1]` followed by a blank line and `}`: 188.395 high, ours 204.883); dropping trailing blanks gives
    every rank the oracle's y exactly. The label still lands over `AssuranceMaladieObligatoire` because the x positions differ
    (`DemandeOrientation` at 14 against 101.5, `Decision` at 170 against 190), so the edge ends 10 px lower on `DroitPrestation`.
    The same rule also applies to `EEHRxF/.../dispense` (bodies `{ x \n\n }`, `Header` 42.488 high), whose T2 then **dropped**: with
    the oracle's node sizes our edge `eD -> Prescription` arrives on the left border (flat) where the oracle's spline reaches the
    top border at x 860 (its last control point leads to the node centre), so `0..*` lands over `Location`. Net 0 on the
    ratchet, so the trailing-blank change was **reverted**; the rule is recorded here and not in the code.
  - Also seen: the oracle's node positions are multiples of 0.5 (`x` 417.5, `y` 142.5, 289.5), ours are integers; the centred
    nodes of a rank differ by up to 0.5 (the "1 px" of decision 1325). Not changed.
  - `infomodel` (the oracle has 8 ranks, ours 6) and `fhir-sdhr-resource-model` (two end labels of long edges from
    `condition` over `observation`, T1 already failing) need rank-tie placement and long-edge routing work, not a local fix.
  Candidates for the next layout round: edge end points on the top/bottom border for adjacent-rank edges, the 0.5 position
  granularity, trailing blank rows.

## Scorecard

Before: T0 1678, T1 1604, T2 1485, T3 1678 of 1681. After: T0 1678, T1 1604, **T2 1486**, T3 1678 (journeymap). No file drops a
tier; no snapshot of a feature case changed (the tab-stop rewrite reproduces the old numbers). The baseline moves forward by
that one file, without `--force`.

## Tests

`MacroTest` (budget across blocks, many heavy blocks, big values charged, time budget, emitted characters, call suffix,
substitution size, unmatched calls, deep nesting on a 512 KiB stack, signed numbers, unset equality, short-circuit,
`!endprocedurex`, includes from the defining file, source names that look like library files), `SequenceParallelRowTest`,
`TextBlockLayoutTest` (tab stops by font, wrapped tab), `DescriptionParserTest` (alias `..N`), `CommonCommandParserTest`
(`scale 2/3`), `LimitsTest` (`maxExpandedChars`).
