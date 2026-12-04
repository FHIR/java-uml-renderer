# 1324 Standard library implementation: the macro subset and the bundled `archimate` library

Date: 2026-12-03. Work package: WP-5.6, implementation session (the `archimate` part). Spec: [docs/spec/stdlib.md](../spec/stdlib.md),
[decision 1313](1313-stdlib-spec.md), scope [decision 1300](1300-standard-library-icons-and-scope.md). Material is **not** built here
(owner decision on the icon source pending, 1313 item 7).

## What was built

1. **The macro subset in the preprocessor** (`preproc/Preprocessor.java`, `preproc/Expr.java`): `!procedure`, `!unquoted procedure`,
   `!function`, `!return`, `!if` / `!elseif` / `!else` / `!endif`, `!global` (`=` and `?=`), `!$x = e` (local inside a call, global
   outside), `!option` (accepted, a warning, no effect), a stray `!endprocedure` ignored; the operators `|| && == != < <= > >= +`
   with parentheses; the built-ins `%true() %false() %n() %version() %not() %lower() %upper() %strlen() %substr() %string()
   %intval() %mod()`. Every `!` statement outside this subset is still an error naming it (D8): `!assert`, `!while`, `!foreach`,
   `!local`, `!theme ... from`, ... A built-in name we do not implement (`%date(...)` at the time; now implemented, decision 1346) is left as text, as are wrongly cased names
   (`%TRUE()`), exactly like the oracle leaves the wrongly cased ones; nothing errors on them, so the one corpus file that
   uses `%date(` is unchanged.
2. **Library includes** (`preproc/StandardLibrary.java`): `!include`, `_once`, `_many` and `!includeurl` of `<archimate/...>` resolve
   to class-path resources, case-insensitively, extension optional, sub-directories allowed; a relative include inside a library file
   resolves inside the library. Errors (all on the include line, no image): `Cannot include <archimate/Nope>: no file "Nope" in
   standard library "archimate"`; `... standard library "C4" is not supported` (also tupadr3, awslib and the other libraries the
   oracle ships); `... standard library "material" is not supported yet`; `... unknown standard library "nolib"`; the malformed forms
   (`<archimate>`, `<>`, spaces or a backslash inside, `<...>!X`, a quoted `"<...>"`) say a file is written `<library/file>`.
   A library file is included **once per block**, not once per source file (a second block of the same file that includes
   `<archimate/Archimate>` needs its macros again); the author's own files keep the publisher's once-per-source-file rule.
3. **Bundled files** (`tools/stdlib/gen_archimate_puml.py`, lock `tools/stdlib/lock/archimate-puml.lock.json`): the nine
   `.puml` files of the pinned clone, byte for byte, plus a generated `index.txt` (the class path cannot be listed).
   `ArchimateVersion()` says `3.2.1` (decision 1313 item 5).
4. **Limits** (new, `Limits`): `maxMacroDepth` (default 64: nested procedure and function calls) and `maxMacroSteps` (default
   1,000,000: source lines run, expressions and calls, the run-time bound of macro code, which has no loops; counted per source
   file and by characters copied since decision 1326). Values and
   lines are bounded by the existing 65,536-character line limit and by `maxExpandedLines`. Unit tests (`MacroTest`) cover a
   self-calling procedure, mutual recursion, a self-calling function, a call tree that branches twice per level 40 deep, values that
   double 40 times, and 400 random macro-shaped inputs.
5. **Description parser**: an anonymous container (`cloud {`, `package {` ...) is accepted, named `..N` with N the number of
   elements made so far plus one, the name the oracle shows (`data-qualified-name="..15"` in `Functionaliteiten`). This was the
   second thing between `Functionaliteiten` and T0, after the macros.
6. **Tests and cases**: the nine PRE-12 positive cases and the four PRE-11 `expected-lines.txt` files pass (`FeatureCaseTest` now also
   reads an optional `expected-lines.txt`: the expansion without origins). The `.pending` expansion files were renamed. The preproc
   feature suite joined the description conformance run (`DescriptionSuiteTest`, family `preproc`, `ours/` snapshots for the 45
   cases) so the PRE-11 and PRE-12 cases are compared with their stored official SVG.

## Where the implementation differs from the spec text

- `$`-named procedures (`!procedure $stakeholder(...)`, called `$stakeholder("x")`) exist in `ArchimateSequenceDiagramSupport.puml`;
  the spec did not list them. They are supported (the call must start the line, as for any procedure).
- Blank lines of a library or procedure body pass through like every other blank line (PRE-13); `PRE-12-local-library`'s
  expected expansion was amended to list them (they do not change the picture).
- A call picks the definition by the number of arguments: an exact parameter count first, then the last definition whose required
  and optional parameters admit that many (named arguments count). A procedure call with an unknown name that is not a defined
  procedure is plain text.
- An argument is evaluated in the caller's scope before the body runs; a nested call `Rel_($From, $To, $label, "-->>")` is parsed
  from the raw line, not from the substituted one, so a label with a comma cannot split.

## Not done, and why

- **Material** (`<material/...>`): an error issue, "not supported yet" (done later: [decision 1355](1355-material-implementation.md)); the three `litlfred/smart-trust` files and their three WHO
  duplicates stay T0 failures until the owner decides on the icon source (1313 item 7).
- **C4**: the error named in the spec; `tewhatuora/fhir-sdhr` stays a T0 pass.
- **Arrow words** of the relationship macros that the description parser does not know: `@-->>` (assignment), `--\\` (association
  with direction), `~~|>` (realization) and the tilde forms `~~`, `<-~`, `<~~>`, `~->` (access, read, write, read-write), with their
  `UP/DOWN/LEFT/RIGHT` variants. Each is a `Syntax Error?` of the description parser, so 35 of the 75 `Rel_*` macros (`Rel_Assignment`,
  `Rel_Association_dir`, `Rel_Realization`, `Rel_Access*`, each with its direction variants) fail at the call line (case
  `PRE-11-archimate-relations` fails T0). The other 40 (composition, aggregation, serving, triggering, flow, influence, specialization,
  association) parse. No corpus file uses the 35 (only `-->>`); they belong to the arrow work of the description renderer.
- **T1 of the two ArchiMate corpus files** stays open; the causes (all rendering, none in the preprocessor): the stereotype
  `<<business-event>>` is drawn as text instead of the icon in the top right corner of the box (spec sprites.md 7, description.md
  12.2: icon origin about 30 x scale from the right edge, 10 x scale below the top); the `element { MinimumWidth 120 }` rule gives
  the oracle 140 wide boxes (112 at `scale 0.8`) where ours are as wide as the text; link labels are drawn at the `arrow` rule's
  font size 10 where the oracle draws 12; clusters get `fill="#FFF"` in the oracle.

## Scorecard

Baseline before (T0 1676, T1 1604, T2 1429 of 1681) and after: see the corpus section of the final report in the commit
that moves the baseline. `hl7-eu/cancer-common/.../overall-process`: T0, T2 now pass. `RIVO-Noord/zorgviewer-ig/.../Functionaliteiten`:
T0 now passes.
