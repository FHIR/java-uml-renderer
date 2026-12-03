# 1200 Fuzzing and hostile-input hardening

Date: 2026-12-02. Work package: WP-7.2. No oracle was run.

## Harness (core test scope, package `org.hl7.fhir.uml`)

Family-agnostic: it sees only `UmlRenderer.render`, so a family that lands later is covered by adding its statements to
`FuzzInputs.FAMILIES` (the seed files and mutations need no change).

- `FuzzInputs`: mutations (delete, duplicate, swap, truncate lines; inject statements of any family; edge strings with
  lone surrogates, NUL, bidi controls, BOM, CR, link and script payloads; very long lines; deep nesting; huge repeat
  counts; numbers at their extremes; macro doubling chains; odd `!include` targets) and grammar-based generators for
  sequence, activity, mindmap, WBS, JSON, YAML and the statements of class, object, description, state and legacy
  activity.
- `FuzzInvariants`: on every output. No "internal error" issue; each image is well-formed XML (JDK parser, DTD
  refused); no `script`, `foreignObject`, `iframe`, `image`, `animate` and similar elements; no event attributes; every
  `href` empty (a refused link) or allowed by `LinkPolicy`, only on `a` and fragment-only on `use`; no script scheme;
  CSS `url()` only to fragments; no NaN or Infinity in numeric attributes; root size finite and at most 1e7; image names
  free of separators and control characters.
- `FuzzRunner`: runs inputs on a thread pool, each seeded from `fuzz.seed * 1000003 + index`; checks the time bound
  (three layout budgets plus 3 s), repeats each render and compares it (not when a budget was hit), detects a hang by
  a result timeout and dumps thread stacks, shrinks a failing source line by line and saves it below
  `target/fuzz/failures` (non-ASCII escaped, so lone surrogates survive).
- `RenderFuzzTest`: mutated feature cases, mutated corpus files (needs `UML_CORPUS_DIR`), generated input.
  `HostileResourceTest`: giant participant, line, class, state, block and key counts, include bombs (binary tree of
  fresh names, 50k includes, self include, throwing and huge resolver), exponential `!define` and string doubling,
  recursive functions and procedures, endless `!while`, 1 MB words, wrap width 1, creole nesting, 90k nested `alt`,
  50k-deep JSON, deep YAML, mindmap, WBS, activity, class and state nesting, extreme numbers.
  `FuzzRegressionTest`: the defects below as plain cases.
- The fuzz runs use the default limits except a 2 s layout budget (`-Dfuzz.budgetMillis`).

Default `./mvnw verify` runs 400 + 400 + 800 inputs at a fixed seed (a few seconds) and the hostile cases (about 20 s).
A long run: `UML_CORPUS_DIR=... ./mvnw verify -pl org.hl7.fhir.uml.core -Dtest=RenderFuzzTest -Dfuzz.iterations=30000
-Dfuzz.seed=N` (the count applies to each of the three tests; 30,000 each takes about a minute). `-Dfuzz.only=K` reruns
only input K of a seed.

## Defects found and fixed

1. **Stack overflow in regexes on long lines.** `(?:[\p{L}...]|\.(?=...)|...)+` (the name pattern of the class, object
   and state parsers), `(?:[^\s:#"]|::)+` (note targets in the class and description parsers and `NoteReader`) and
   the quoted-string pattern in `DataBlock` recurse once per character; a line of a few thousand characters ended as
   "Internal error while reading the diagram". The single-character alternative is now possessive (`++`). The class
   parser is another session's area; only the two pattern strings were changed, confirmed crash.
2. **Quadratic multi-page layout (a hang).** `SequenceLayout.layout` ran the pre-pass over all pages for every page and
   gave each pass a fresh deadline (the soft spot noted in decision 0017). 2,700 `newpage` lines took minutes. The
   pre-pass is now done once per diagram (`PagePlan`) and every pass and page shares one deadline: 2,700 pages take
   about 2 s. Output is unchanged (the suites are green).
3. **Activity layout crashes** (`IndexOutOfBoundsException`, reported as an internal error) on an unterminated `if` whose
   branches end in `detach` or `break` and whose else is empty: `sideBranch` and `sideElse` looked at the raw branches
   while `measureIf` indexed the effective ones, and `alignRanks` read the first item of an empty branch. Both guarded.
4. **Huge `defaultFontSize`** (2147483647) in a diagram with furniture threw from `FontSpec`. `FontSpec` now clamps
   sizes above 10,000 instead of throwing (non-positive and non-finite sizes still throw; callers guard them).
5. **Control characters in image names** (`@startuml a<NUL>b`, or a source name with one) reached `RenderedImage.name`,
   which a caller turns into a file name. `ImageNames` replaces them with `_`.
6. **Deep nesting messages.** A stack overflow while drawing an activity or data diagram was reported as an internal
   error; it now says the diagram is nested too deeply, like the other stack-overflow paths.

7. **Exponential style selectors (a hang).** In a `<style>` block every selector list multiplies the rules below it, so
   40 nested `node, boxless {` lines made 2^40 paths. `StyleBlockReader` now stops at 5,000 paths with the error
   "too many nested selectors" (which fails the diagram, like other style errors).
8. **Zero `defaultFontSize` in an activity diagram** passed 0 to `FontSpec` through the condition and diamond fonts;
   a size of zero or less now falls back to the default there, as it does for the other roles.

## Not defects, recorded

- An empty `href` on `<a>` is how a refused link is written (decision 0004, the oracle keeps the anchor); the invariant
  accepts it. The refused target stays in `title`, which is text.
- "Internal error: empty participant body" is a deliberate message (SEQ-06), excluded from the internal-error check.

## Gaps

- Text measurement is not under the layout deadline. On macOS the JDK measures an emoji or other fallback-font character
  at about 1 ms, so a 150,000-character message of emoji takes minutes; a million-character ASCII word is fast. The
  hostile test keeps the emoji case at 3,000 characters. A fix needs a deadline check inside the measurer or a cache of
  per-code-point advances; left for when the text layer is next touched.
- Parsers still end an overflow as "Internal error while reading the diagram" without a cause; the issue is correct
  but not specific. Long single names of tens of thousands of characters with many `.` separators can still overflow
  the possessive patterns (one stack frame per separator).
- Layout packages of the graph families (`layout`, `graph.clazz` drawing) are not drawn yet, so the fuzz runs cover
  their parsers only; rerun with the long run when each lands.
