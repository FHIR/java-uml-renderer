# Error parity: what the oracle rejects, where, and what "no diagram" means (ERR-01, ERR-02, ERR-05 to ERR-11, WP-5.7)

Behaviour spec for WP-5.7 ([decision 1328](../decisions/1328-error-parity-spec.md); implemented by [decision 1332](../decisions/1332-error-parity-implementation.md): sections 2, 3, 6 and 8 say what was true when written and what changed). It describes what the oracle (PlantUML
1.2026.10, the oracle runner's configuration: sandbox security profile, layout engine `smetana`, `--no-error-image`) does with the
corpus files it rejects and with small probes of the same input classes. It never says how the reference decides anything.
Cases: `testdata/features/errors/ERR-*` (83 cases, each with `official/oracle.json`; the sources are ours). Related specs: block
detection and image names in [decision 0007](../decisions/0007-source-layer.md) (`testdata/features/source/SRC-*`), theme errors in
[themes.md](themes.md) section 7, library includes in [stdlib.md](stdlib.md), per-family syntax errors in the family specs
(`Syntax Error?` rows).

Method. The 41 corpus files whose stored `oracle.json` has status `error` (23) or `no-diagram` (18) were read with the stored
oracle output and run through our renderer (the public `UmlRenderer`, the include resolver the suites use). 116 probes were then
run through `tools/oracle/run` and through our renderer, and 83 of them kept as cases. Only the oracle's reported status,
line and label were used; the oracle's jar and source were not opened.

## 1. Outcomes

An oracle run on one file has one of four outcomes (`tools/oracle/README.md`):

| Status | What happened | Images | Errors | Publisher sees |
|---|---|---|---|---|
| `ok` | every block rendered | one per block (plus one per `newpage` page) | none | the images |
| `error` | at least one block failed | those of the blocks that did render | one `{line, message}` per failing block | each error as an issue (file, line, message); the images of the good blocks |
| `no-diagram` | no complete `@startuml`..`@enduml` block (exit code 100) | none | none | nothing: no image and no issue |
| `timeout` | the run did not finish | none | one, line 0 | (not seen in the corpus) |

"Publisher sees" is what the oracle runner records and plan section 6.3 describes (`ImageIssue`: file, line, message); the
publisher itself was not run here.

A file with several blocks is `error` as soon as one block fails, whatever the other blocks do (ERR-06). Blocks that
rendered keep their image under their own name, and a failing block still uses up its name: in a file with three unnamed blocks
whose middle one fails, the images are `case.svg` and `case_002.svg` (ERR-06-middle-block-error). The comparator's T0 checks
the status and the set of image names, so we must produce the good blocks' images when another block fails.

## 2. Corpus inventory

| Oracle status | Cause | Files | Reported line |
|---|---|---|---|
| `error` | URL include: `!include https://…`, or `!include BASE/x.puml` after `!define BASE https://…` (the include is the problem, not the content) | 14: `IHE/pharm-mm` (8), `hl7-be` (3), `IHE/pharm-medo`, `HL7/fhir-shc-vaccination-ig`, `tewhatuora/fhir-sdhr` | the `!include` line (3 in 13 files; 26 in the last) |
| `error` | `!theme ihe-ro from ./themes` ("Cannot load theme ihe-ro in ./themes") | 5 `IHE/RO.SMRT` | the `!theme` line (2, or 3) |
| `error` | Syntax error: Graphviz `digraph` text in a diagram (`HL7/fhir-saner`); a one-line package body `package "x" { node "y" as z }` (`HL7/us-safr`); SDL end symbols `<` `\|` `>` after an action (`IHE/ITI.Finance`); `repeat :text` whose action has no closing `;` before the next statement (`HL7/fhir-patient-correction`) | 4 | 2, 9, 7, 14: the line of the statement that does not parse |
| `no-diagram` | no `@startuml` at all (class, component, sequence bodies pasted without the block lines; one empty file; one theme file) | 6: `HL7/imaging-service-request-ig` (3), `HL7/terminology-fundamentals-ig/vsdclassdiagram` (0 bytes), `IHE/RAD.MADO/ImagingStudy`, `IHE/RO.SMRT/themes/puml-theme-ihe-ro.puml` | none |
| `no-diagram` | `@startuml` but the file ends without `@enduml` | 12: `HL7/cqf-measures` (5), `hl7-eu/laboratory` (5), `EEHRxF/observation_microbiology`, `medcomdk/chatgpt_allInOne` | none |

Scoring before decision 1332 (decision 1316): 15 of the 23 error files and 8 of the 18 no-diagram files were in a suite (their survey type is
`class`, `object` or `newact`) and passed T0; since decision 1332 `ErrorSuite` scores the other 18 too (all 41 pass T0). The other 8 errors (5 `RO.SMRT`, `fhir-saner`, `us-safr`, `fhir-shc-vaccination-ig`)
and 10 no-diagram files (5 `cqf-measures`, 3 `imaging-service-request-ig` incl. the empty file, `puml-theme-ihe-ro`,
`chatgpt_allInOne`) have survey type `component`, `seq`, `usecase` or `unknown` and are in no suite.

Our renderer on the 41 files: status equal on 41 of 41; first error line equal on 22 of 23 error files. The exception is
`tewhatuora/fhir-sdhr/.../api-logical-overview.plantuml`: the oracle reports line 26 (the first URL include), we report line 25
(`!include <C4/C4_Container>`, section 5). T0 does not compare lines (the comparator checks status and image names), so no
scorecard entry shows this. Since decision 1332 the line is 26 (the C4 error is reported after the URL error) and `ErrorSuiteTest` asserts equal first lines on all 23 error files.

## 3. What makes a block (and what "no-diagram" is)

A diagram block is `@start<kind>` … `@end<kind>`. The rules below were probed (cases `ERR-05-*`; the first two also in
`testdata/features/source/SRC-06-*`).

| Input | Outcome |
|---|---|
| No `@start` line anywhere (the file is bare diagram text, or empty) | `no-diagram` (ERR-05-empty-file; corpus: 6 files) |
| `@startuml` and no `@enduml` before the end of the file | `no-diagram` when it is the only block (corpus: 12 files). An earlier complete block still renders: only the unclosed one yields nothing, and the file is `ok` (ERR-05-second-block-unclosed) |
| `@enduml` with no `@startuml` | `no-diagram` (ERR-05-end-only) |
| `@startuml` immediately followed by `@enduml`, or only comments or blank lines between | `ok`, one image of an empty diagram (ERR-05-empty-block, -comment-only-block) |
| Text before the `@startuml` line | ignored; the block renders and its line numbers are the file's (ERR-05-text-before-start) |
| Indented `@startuml`/`@enduml` | recognised (ERR-05-indented-start) |
| `@startuml` closed by a different kind (`@endmindmap`) | `ok` (the end line only needs to start with `@end`; ERR-05-mismatched-end) |
| A second `@startuml` inside an open block | `ok`: the inner line is ignored (ERR-05-start-inside-block; ours ignores it since decision 1332) |
| An unknown kind (`@startfoo`) | `error` with line 0 and no label of use (the run exits with a generic failure); not kept as a case because the message carries the host's Java diagnostics. Ours: line 0 for a kind no PlantUML diagram has, the start line ("not yet supported") for a kind it has |
| `@startsalt`, `@startgantt` | rendered by the oracle (out of scope here: decision 1300, `testdata/corpus/baseline/exceptions.md`) |

Image names for the blocks that do render follow decision 0007 and are unaffected by errors elsewhere in the file.

## 4. Errors: which line is reported

An error names one line of the file in which the block sits (the file's own line, counted from 1, whatever line endings
and whatever precedes the block: ERR-01-crlf-line-numbers, ERR-01-late-error-after-comments, ERR-01-error-after-newpage). The rules:

1. **One error per block: the first failing statement.** Later errors in the same block are not reported
   (ERR-01-two-errors-one-block: errors on lines 3 and 5, only 3). Two failing blocks report one each (ERR-06-error-in-both:
   lines 3 and 7); the order is file order.
2. **A line that cannot start any statement is reported at its own line** (ERR-01-first-line-error, ERR-01-activity-text-after-action:
   a two-line action closes on line 4 and the stray text on line 5 is the error; ERR-01-activity-bare-text).
3. **A multi-line construct that is never completed is reported at the line that opened it**, not at the block end and not
   where the author's mistake is. An opened `note`, `title`, `legend`, `header`, `ref`, `skinparam <name> {` block, or an action without its
   closing `;` is an error at its opening line (ERR-09-unclosed-note, -title, -legend, -header, -ref, -skinparam-block,
   -class-note, -unterminated-action; corpus: `fhir-patient-correction`, the `repeat :` action with no `;`, line 14). The one
   family that differs is mindmap: multi-line node text (`**:text` with no closing `;`) is reported at its **first continuation line**, the line after
   the opener (ERR-09-unterminated-mindmap-text: opener on line 3, error on line 4).
4. **Many unterminated structures are accepted, not errors.** `alt`, `loop`, `group`, `box`, `if`, `while`, `package`, `namespace`,
   `state S {`, `rectangle R {`, `partition` and a JSON object left open all render when the block ends
   (ERR-09-unclosed-*-accepted). A class-like body is the opposite (section 6, class 2).
5. **A closing keyword with nothing to close is an error at that line**: sequence `end`/`else` with no group (ERR-01-sequence-end-without-group,
   -else-without-group, line 3), activity `else`/`endif` with no `if` (ERR-01-activity-else-without-if, -endif-without-if),
   preprocessor `!endif` (ERR-07-endif-without-if). An extra `}` after a class is not an error.
6. **Which diagram family the oracle assumed is decided by what came before the failing line**, and is only visible in the
   message: `(Assumed diagram type: sequence)` when nothing before the failing line established a family (the default),
   `class`, `activity`, `state`, `component`, `mindmap`, `wbs` after a line that did (ERR-01-participant-in-class-diagram,
   ERR-01-state-bad-transition, ERR-01-component-description-line, ERR-01-activity-bare-text). The assumed family does not
   change the reported line; our messages need not repeat it (messages are not scored, section 8).
7. **A line that makes a block unclassifiable is an error at that line**, e.g. an unbalanced `(` first in a diagram
   (ERR-11-*), `skinparam` with a name and no value (ERR-10-*).
8. **Errors in an included file** are reported on the including diagram at line 0 with ` (at line N of <file>)` appended
   to the message (ERR-02 in `testdata/features/preproc`, `ERR-02-error-in-include`).

Labels seen (informational): `Syntax Error?` (+ ` (Assumed diagram type: X)`), `Cannot find if`, `Cannot create group`, `No if related to
this endif`, `Cannot open URL`, `Cannot load theme <name>[ in <dir>]`, `cannot include <file>`, `Fatal parsing error` (unknown
`<lib/file>`), `Syntax error: component`. Our messages say what is wrong in our own words; only the line is compared (and only
once decision 1328 step B is accepted).

## 5. Errors that come from the preprocessor

| Input | Oracle | Line |
|---|---|---|
| `!include https://…` / `!includeurl …` / include of `BASE/x` after `!define BASE https://…` | `error` "Cannot open URL" | the include line (ERR-07-include-url-line, -include-url-via-define, -includeurl) |
| `!include missing.iuml` | `error` "cannot include missing.iuml" | the include line (ERR-07-include-missing-file) |
| `!include file!PART` for a part the file does not define | `error` "cannot include file" | the include line (ERR-07-include-part-missing) |
| `!theme x` / `!theme x from ./dir` | `error` "Cannot load theme x" | the `!theme` line (themes.md section 7; the 5 `RO.SMRT` files) |
| `!frobnicate x` (unknown statement) | `error` `Syntax Error?` (it is passed on as text) | that line (ERR-07-unknown-directive) |
| `!endif` without `!if` | `error` "No if related to this endif" | that line |
| `!if` never closed | `ok` | (not an error) |
| `!include <C4/C4_Container>` | **not an error**: the oracle has the library | none (ERR-07-c4-include-only: `ok`) |
| `!include <C4/…>` followed by a URL include at a later line | `error` "Cannot open URL" | the URL line (ERR-07-c4-include-then-url; corpus: `api-logical-overview`, 25 then 26) |

The last two rows matter for parity. We do not support C4 (accepted loss, decision 1300), so a C4 file is an error for us
where the oracle may render it. When the oracle fails for another reason after the C4 line, the line it reports is the later one.

## 6. Input classes where we differed from the oracle (rows 1 to 6 closed by decision 1332)

Found by the probes; none is in the corpus (every oracle-rejected corpus file already agrees on status). "Class" = the oracle
errors and we render (T0 outcome mismatch); "line" = both error, lines differ.

| # | Input | Oracle | Ours | Cases |
|---|---|---|---|---|
| 1 | Unclosed C4 include first, a later preprocessor error (above) | error at the later line | error at the C4 line | ERR-07-c4-include-then-url |
| 2 | A class-like body that is not closed: `class A {` … block end (also `object`, `enum`, `interface`, `abstract class`), or a second such body after a closed one; a body written on one line, `class A { +x }` | error at the line of the opening `{` | renders | ERR-09-unclosed-class-body, -unclosed-class-body-then-class, -unclosed-object-body, -unclosed-enum-body, -unclosed-interface-body, -unclosed-abstract-class-body, -unclosed-second-class-body, -class-body-on-one-line |
| 3 | `skinparam <name>` with no value, `skinparam <namespace>` alone | error at that line | renders | ERR-10-skinparam-without-value, -skinparam-namespace-only, -skinparam-without-value-class |
| 4 | An unbalanced `(` as a use-case form (`(A -> (B)`) | error (line of the form) | renders, or errors on a later line | ERR-11-usecase-unbalanced-paren, -unbalanced-paren-first |
| 5 | `@startuml` inside an open block | the inner line is ignored | error | ERR-05-start-inside-block |
| 6 | `@startfoo` (unknown kind) | error, line 0 | error, line 1 | (no case, see section 3) |
| 7 | `@startsalt`, `@startgantt` | rendered | error "not yet supported" | (no case: out of scope, exceptions.md) |

Before decision 1332 everything else probed agreed on both status and line: 67 of the 83 cases; the 16 that differed were rows 1 to 5 above
(ERR-07-c4-include-only is the accepted C4 loss: the oracle renders, we report an error; the others are rows 2 to 5). Now 82 of the 83 agree on
status and 82 on the first line (the exception is ERR-07-c4-include-only). Corrections found while implementing: (a) a body written on the
opening line is an error only for the class family (class, enum, interface, abstract class; `class A { }` stays accepted), the object
parser was left as it was because no case or corpus file shows the oracle's reaction; (b) the unbalanced `(` is judged by pairing nested
parentheses, so `(A (b) c)` is still one form; (c) a statement starting with an unbalanced `(` is an error at its line even when no family has
been established (ERR-11-usecase-unbalanced-paren-first); (d) a `skinparam <name>` with no value is an error in every family that reads skinparams
(sequence, class, object, description, state, legacy activity, new activity), not in mindmap/WBS/data blocks, which have no case.

### Order of repair

No corpus file needs a renderer change to keep T0: the 41 files agree on status. The changes below close the differences above,
most useful first. Only the first has a corpus file behind it, and only if error lines are scored (decision 1328 step B).

1. C4 ordering in the preprocessor: report an unsupported-library include after the preprocessor errors the oracle would
   have found (`tewhatuora/fhir-sdhr/.../api-logical-overview.plantuml`, 26 not 25; cases ERR-07-c4-include-then-url).
2. Class-like bodies in the class and object parsers: an unclosed body, or a body on one line, is an error at the opening line
   (8 cases, rows 2 of section 6). The commonest of the real-world mistakes still open.
3. `skinparam` with no value: an error at that line (3 cases).
4. Unbalanced `(` forms in the use-case classifier: an error at the form's line (2 cases).
5. `@startuml` inside an open block: ignore the line (1 case).
6. An unknown block kind: report line 0 (no case).

## 7. Cases

`testdata/features/errors/ERR-<n>-<slug>/{case.puml, official/}` (the oracle's `official/oracle.json`; no `ours/`: an error case
has no image to snapshot). Ids are in [features.md](../features.md) section 16. A case that differs today is not marked: the
list in section 6 is the list.

| Id | Idea | Cases |
|---|---|---|
| ERR-01 | Syntax errors reported on the right line (first statement that fails) | 20 |
| ERR-05 | Block outcomes: empty, missing start or end, stray end, text outside, nested start | 9 |
| ERR-06 | Several blocks in one file: errors and good images together | 4 |
| ERR-07 | Preprocessor errors and their lines (include, URL, part, directive, endif, C4) | 9 |
| ERR-09 | Unterminated constructs: error at the opening line, or accepted | 33 |
| ERR-10 | `skinparam` without a value | 4 |
| ERR-11 | Use-case forms with unbalanced parentheses | 4 |

(ERR-02, an error inside an included file, stays in `testdata/features/preproc/`.)

## 8. What is scored and what is not

The comparator's T0 compares the outcome and the image names only. It does not compare error lines or messages, and it
does not look at the 18 no-diagram and error files that no suite selects (decision 1316). Decision 1328 proposes a small
`ErrorSuite` for those 18 files and for these cases, and an opt-in check of the first error line; both change what is
measured, not a tier's definition or a tolerance. Until they land, the only checks on this area are the 23 scored error
and no-diagram corpus cases and `FeatureCaseTest`/`CorpusSourceTest` for the block rules.

Since decision 1332: `ErrorSuite` scores the 18 formerly unscored files and the 83 cases (T0 only; floor 82 of 83); the first error line is
asserted equal to the oracle's by `ErrorSuiteTest` for the 23 corpus error files and for every case the oracle rejects at a line (a test, not a
tier; decision 1328 step B stays the owners' to accept).
