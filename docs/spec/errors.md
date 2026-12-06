# Error parity: what the oracle rejects, where, and what "no diagram" means (ERR-01, ERR-02, ERR-05 to ERR-12, WP-5.7)

Behaviour spec for WP-5.7 ([decision 1328](../decisions/1328-error-parity-spec.md); implemented by [decision 1332](../decisions/1332-error-parity-implementation.md): sections 2, 3, 6 and 8 say what was true when written and what changed). It describes what the oracle (PlantUML
1.2026.10, the oracle runner's configuration: sandbox security profile, layout engine `smetana`, `--no-error-image`) does with the
corpus files it rejects and with small probes of the same input classes. It never says how the reference decides anything.
Cases: `testdata/features/errors/ERR-*` (83 cases, each with `official/oracle.json`; the sources are ours). Related specs: block
detection in [decision 0007](../decisions/0007-source-layer.md) (`testdata/features/source/SRC-*`), image names in
[image-names.md](image-names.md), theme errors in [themes.md](themes.md) section 7, library includes in [stdlib.md](stdlib.md),
per-family syntax errors in the family specs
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
the status and the set of image names, so we must produce the good blocks' images when another block fails. See
[image-names.md](image-names.md#41-blocks-and-image-counts) for how failed blocks advance the image counter.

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
(`!include <C4/C4_Container>`, section 5). At the time, T0 checked status and image names only, so the
scorecard did not show the difference. Decision 1332 corrected the line to 26 by reporting the C4 error after the URL
error. `ErrorSuiteTest` asserts equal first lines on all 23 error files. Decision 1353 also added the first-line check to
T0 (section 8).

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
| An unknown kind (`@startfoo`) | `error` with line 0 (the run exits with a generic failure and no `Error line N`); images of other blocks in the same file are kept; an unclosed one is `no-diagram`. See the next subsection for which kinds count as unknown (ERR-12-unknown-kind*). Ours: line 0 for such a kind; the start line ("not yet supported") for a kind the oracle recognises |
| `@startsalt`, `@startgantt` | rendered by the oracle (out of scope here: decision 1300, `testdata/corpus/baseline/exceptions.md`) |

### Provenance of the kind list

`UmlRenderer.KNOWN_KINDS` decides, for a block whose kind we do not render, between **line 0** and **the start line** in our
error. The only thing that list may encode is what the oracle does, so each entry below has an allowed source: a page of the
public documentation (plantuml.com, fetched 2026-12-03) or a black-box probe of the oracle (a tiny `@start<kind>` ... `@end<kind>`
file; cases `ERR-12-*`, oracle 1.2026.10). Nothing was taken from the reference tool's source, jar or packaged files. (One run of the
documented command-line flag that prints the tool's keyword list was seen while probing; it is not a source for any entry, and no
entry depends on it.)

**What was observed** (the observable classes, per kind):

| Class | What the oracle does | Ours |
|---|---|---|
| A. unknown | exits with failure and no line (`errors[].line` 0) whatever the body; a good block elsewhere in the file still renders, an unclosed block gives `no-diagram` | line 0 |
| B. recognised, bad body | `Error line N` with N the first bad body line (or 1, the start line, when the kind rejects even an empty body) | the start line (N is not reproduced for kinds we do not render) |
| C. recognised, renders | an image (possibly a degenerate one, e.g. `def` draws only its own start line as text, `hcl` and `json` draw a notice for a body that is not their data) | error "not yet supported" at the start line |

Recognition cannot be told from the documentation alone: two kinds with a documentation page (`chronology`, `jcckit`) are class A in
this oracle even with the documented syntax, and one documented kind (`chart`, new in 1.2026) was missing from the old list.

**The list (25 kinds)** with the source of each. "URL" is a plantuml.com page that documents `@start<kind>`; "case" is the committed
oracle output; "probe" is a scratch probe of the same oracle run (class C unless noted; not kept as cases because the kind is
documented and the result is the same as the case of the same class).

| Kind | Source | Oracle result |
|---|---|---|
| `uml` | https://plantuml.com/ (all UML pages) | renders (not handled by this list: the main path) |
| `salt` | https://plantuml.com/salt | probe: renders (`{ [OK] }`) |
| `gantt` | https://plantuml.com/gantt-diagram | probe: renders |
| `mindmap` | https://plantuml.com/mindmap-diagram | probe: renders |
| `wbs` | https://plantuml.com/wbs-diagram | probe: renders |
| `json` | https://plantuml.com/json | probe: renders |
| `yaml` | https://plantuml.com/yaml | probe: renders |
| `ditaa` | https://plantuml.com/ditaa | probe: renders (ASCII box) |
| `dot` | https://plantuml.com/dot | ERR-12-kind-dot-body-error: class B, line 2 |
| `latex` | https://plantuml.com/ascii-math (`@startlatex`) | probe: renders |
| `math` | https://plantuml.com/ascii-math (`@startmath`) | probe: renders |
| `ebnf` | https://plantuml.com/ebnf | ERR-12-kind-ebnf-renders |
| `regex` | https://plantuml.com/regex | probe: renders |
| `files` | https://plantuml.com/files-diagram | probe: renders |
| `chart` | https://plantuml.com/chart-diagram (new in 1.2026, **added**) | ERR-12-kind-chart-renders |
| `chen` | https://plantuml.com/er-diagram (`@startchen`) | probe: renders (entity with an attribute) |
| `creole` | https://plantuml.com/creole ("Creole on Creole", `@startcreole`) | probe: renders |
| `nwdiag` | https://plantuml.com/nwdiag | probe: renders |
| `board` | no page found (404 for /board, /board-diagram) | ERR-12-kind-board-renders |
| `flow` | no page found | ERR-12-kind-flow-error-at-start: class B, line 1 for any body, even empty |
| `git` | no page found | ERR-12-kind-git-renders |
| `hcl` | no page found | ERR-12-kind-hcl-renders |
| `def` | no page found | ERR-12-kind-def-renders (draws only the start line as text) |
| `project` | no page found (`project starts ...` is a statement inside gantt) | ERR-12-kind-project-renders (same image as `gantt`) |
| `wire` | no page found (the wireframe page is Salt) | ERR-12-kind-wire-renders (empty body); a non-empty bad body is class B at the body line |

**Dropped from the old list** (class A in the oracle, so they take line 0 like any unknown kind):

| Kind | Why it was there | Observed |
|---|---|---|
| `chronology` | documented (https://plantuml.com/chronology-diagram) | ERR-12-kind-chronology: line 0 with the documented syntax |
| `jcckit` | documented (https://plantuml.com/jcckit, written `@startjcckit(600,300)`) | ERR-12-kind-jcckit: line 0 |
| `eer` | no page (the ER page uses `@startchen`) | ERR-12-kind-eer: line 0 |
| `network` | no page (the page is `@startnwdiag`) | ERR-12-kind-network: line 0 |

The kind is the keyword after `@start`, ASCII letters only, compared in lower case (the parenthesised size of `@startjcckit(600,300)`
is not part of it); the oracle accepts `@startUML` as `uml`, and `@startFOO` is class A.

The Java list should therefore be: `salt gantt mindmap wbs json yaml ditaa dot latex math ebnf regex files chart chen creole nwdiag
board flow git hcl def project wire` (`uml` is dispatched before the list). Probing is a sample, not a proof of completeness: a
kind the oracle knows and the list lacks reports line 0 where the oracle reports a line or renders; the status (error against ok)
is what T0 scores, so the cost of a miss is a line number in a message for a diagram we cannot draw.

**Cases that differ from ours by design** (the kinds we do not render; the implementation session adjusts the `ErrorSuite` floors and
the first-line list, they are not defects of the list): the eight `*-renders` cases (oracle `ok`, ours error) and
`ERR-12-kind-dot-body-error` (oracle line 2, ours the start line 1). The other `ERR-12-*` cases agree once `KNOWN_KINDS` follows the list
above (`kind-eer`, `-network`, `-chronology`, `-jcckit` need the four removals).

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
`<lib/file>`), `Syntax error: component`. Short functional messages such as `Syntax Error?` may match the oracle's wording. Longer
messages use our own words ([decision 1414 item 12](../decisions/1414-owner-answers-after-m7.md#decisions),
[decision 1424](../decisions/1424-diagnostic-wording.md)). Section 8 describes the first-line check.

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
| 6 | `@startfoo` (unknown kind) | error, line 0 | error, line 0 (closed by decision 1332); four kinds on the old list are also line 0 in the oracle | ERR-12-unknown-kind*, ERR-12-kind-eer, -network, -chronology, -jcckit (decision 1336) |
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
6. An unknown block kind: report line 0 (cases ERR-12-*; the list of kinds is in the provenance subsection of section 3).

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
| ERR-12 | Block kinds: unknown (line 0), recognised and rejected at a line, recognised and rendered; provenance of the kind list | 18 |

(ERR-02, an error inside an included file, stays in `testdata/features/preproc/`.)

## 8. What is scored and what is not

At the start of WP-5.7, the comparator's T0 compared only the outcome and the image names. The suites omitted
18 no-diagram and error files (decision 1316). Decision 1328 proposed a small
`ErrorSuite` for those 18 files and for these cases, and an opt-in check of the first error line; both change what is
measured, not a tier's definition or a tolerance. Until they land, the only checks on this area are the 23 scored error
and no-diagram corpus cases and `FeatureCaseTest`/`CorpusSourceTest` for the block rules.

Since decision 1332: `ErrorSuite` scores the 18 formerly unscored files and the 83 cases (T0 only; floor 82 of 83); the first error line is
asserted equal to the oracle's by `ErrorSuiteTest` for the 23 corpus error files and for every case the oracle rejects at a line (a test, not a
tier; decision 1328 step B stays the owners' to accept).

Since decision 1353 (owner answer 1348 section 6) the first error line **is** part of T0: where the oracle rejects a source at a line (a line
above 0; line 0 means it names none) and we reject it too, our first error line must equal the oracle's, and the T0 issue names both lines. The
corpus stays at T0 1696 of 1699. Among the feature cases it newly fails `ERR-12-kind-dot-body-error` (by design, above), `PRE-06-define` (the oracle
fails at the line of a `!definelong` call, we one line later: open) and the two `PRE-11-error-material-*` cases (the unsupported material library
is reported at the include; they end with the material resources, decision 1348 section 1).
Message text appears in first-line failure reports for context. The check compares line numbers.


## 9. Blocks with no statement that draws (ERR-05-styling-only-blocks, ERR-05-autonumber-only; 2026-12-03)

A block whose every line is configuration (nothing that creates an element, a participant, a message or a note) is **not** a
sequence diagram and **not** an error: it is a **class diagram with no entity**, drawn as an empty canvas. Corpus:
`smart-anc` `styling.puml` (`skinparam dpi 300` and `hide footbox`), official `CLASS` 31 x 31; ours made a `SEQUENCE` 11 x 70.
Measured with one block per line kind (`ERR-05-styling-only-blocks`; status ok, every block a `CLASS` svg):

- The canvas is 10 x 10 (the empty-diagram size of section 3), times `scale`, times `dpi / 96`, rounded: `hide footbox` 10 x 10;
  `skinparam dpi 300` 31 x 31 (31.25); `scale 2` 20 x 20; `dpi 300` with `scale 2` 62 x 62; a `newpage` alone 10 x 10.
- The same result for every one of: `skinparam` (any name: dpi, `Sequence { ... }`, a class, note, actor, participant or arrow
  name), `hide`/`show` (`footbox`, `empty members`, `circle`, `members`), a preprocessor assignment (`!$x = "a"`), `scale`, `left to
  right direction`, `!pragma teoz true`, `newpage`, and the combinations of these.
- The furniture alone is drawn around the empty canvas and the diagram is still `CLASS`: `title T` 36 x 43 (with
  `skinparam sequenceLifeLineBorderColor red` and `hide footbox` as well, still 36 x 43), `title T` with dpi 300 112 x 134,
  `header H` 14 x 18, `footer F` 12 x 18, `caption C` 18 x 25, a `legend` block 49 x 57, `mainframe M` 48 x 70.
- What makes it a sequence diagram is a statement that names a lifeline: `activate A` alone is a `SEQUENCE` 44 x 101
  (`t-g-activate`). The rule is the first statement that the sequence classifier owns, not the presence of a sequence
  skinparam: `skinparam sequenceLifeLineBorderColor red` and `hide footbox` do not decide.
- **`autonumber` alone is an error**: status error, line 2 ("Syntax Error? (Assumed diagram type: class)") and no svg
  (ERR-05-autonumber-only). It is the one configuration-looking statement that the class classifier does not accept.

For the corpus this changes `smart-anc` `styling.puml` (and `dpi 300` has no other effect than the size). It leaves the
existing section 3 rule (an empty block is the 10 x 10 canvas) as it was; what is new is that the classifier does not default a
configuration-only block to the sequence family.

## 10. `scale` statement errors and `scale -3` (COM-14-scale-statement-errors, 2026-12-04; decision [1362](../decisions/1362-spec-round-3b.md))

Details and the table by diagram family are in scale.md 11. Summary for the error line:
- `scale abc`, a bare `scale` and `scale 2 x`: `Syntax Error?` at the statement line in every block family (class, object, component, sequence, state, activity, mindmap); `scale 0`: error at the statement line (oracle `Scale cannot be zero`, ours `Use a nonzero scale factor`); `scale 0 width` and `scale 1 width` are accepted.
- `scale -3` is **not an error at its own line**: it is the link `scale - 3`. In class, component and sequence blocks it draws (two elements, a link); in state, activity and mindmap blocks the block becomes a class diagram and the **next** line fails (`Use 'allowmixing'...` for a `state` line, `Syntax Error?` otherwise, `Assumed diagram type: class`).
- This replaces the "line after" description of scale.md 7 item 5 and COM-10.
Our parsers: the class and object blocks drop `scale abc` and `scale 0` silently today and must raise at the statement line.

## 11. Implementation notes (decision [1364](../decisions/1364-non-graph-rules-implementation.md))

`scale abc`, bare `scale`, `scale 2 x` and `scale 0` are errors at the statement line in every family (class and object included), `scale -3` is a link (section 10). The feature
cases `ERR-*` and `PRE-*` with an oracle report the oracle's first error line in all but ten: `ERR-12-kind-board`, `-chart`, `-def`, `-ebnf`, `-git`, `-hcl`, `-project`, `-wire` (unsupported diagram kinds draw
nothing in ours), `ERR-12-kind-dot-body-error` (oracle line 2, ours the start line, accepted since decision 1353) and `ERR-07-c4-include-only` (the C4 library is out of scope, decision 1300).

Deadlines (decision [1374](../decisions/1374-review-fixes-round-d.md)): a legacy activity reads the clock at layout entry, after its ranks and before
it returns, so it reports "layout budget exceeded" rather than an image finished after its deadline. A block the activity parser rejects and the
class fallback takes runs within the block's one absolute deadline: the class parse polls it, every later step gets only the time left, and a
fallback that passes the deadline, or has none left to start, ends with "The layout time budget was exceeded" (with the activity's parse errors
when it did not start).

A class or object diagram drawn **directly** that exceeds its layout budget fails the same way (owner decision
[1392](../decisions/1392-owner-answers-after-m5-round-3.md) item 3, decision [1394](../decisions/1394-class-layout-budget-error.md)):
the renderer's result is one error, "The layout time budget was exceeded", at the block's `@start` line, and no image; no
simplified drawing is produced and the drawing's own warnings are not reported. Issues reported before the renderer runs stay
alongside it on both paths: the preprocessor's (an unknown `!pragma`, say) and, on the direct path, those of the parse and of
the family probes before it (decision [1400](../decisions/1400-class-budget-review-fixes.md)). Both paths end at the
block's one absolute deadline, counted from the start of the source as for every block, so the time spent before the
renderer starts counts against it. The direct class and object parses poll the deadline at every statement, as the
fallback's class parse does, and a parse that ends at or after it is the budget error at the `@start` line, with no other
family tried (decision [1406](../decisions/1406-class-budget-review-fixes-3.md)). The renderer reads the deadline before any
drawing work (the directive replay, the object conversion), before the scene measures anything, after the layout, before
the furniture (title, legend) and again before it returns anything (after the SVG writer), so a deadline already passed
measures no text; and a failure once it has passed (a text measurer that gives up, say) is the budget error, not an
internal error. A layout that degrades **within** the budget (the vertex size cap, the 1.5 s slice of the
positioning, a step that failed) is still drawn and carries the warning "a step of the layout reached its limit; a simpler
layout was used". The budget error has no oracle counterpart (the oracle has no budget), so there is no feature case.

Description, state and legacy activity diagrams drawn directly follow the same contract (owner decision
[1414](../decisions/1414-owner-answers-after-m7.md) item 1, decision [1416](../decisions/1416-layout-budget-and-limits.md)):
their parsers poll the block's deadline at every line they read, inside multi-line statements too (continuation lines,
blocks such as `legend` and `skinparam`, bracket bodies and notes: the parsers read their lines through a list that
checks the deadline at every read), their renderers read it before the directive replay, before
and after the scene (whose layout gets only the time left, and whose measuring polls it), around the furniture and after
the SVG writer, and a deadline passed at any of these points is the one budget error at the `@start` line, with no image
and none of the drawing's warnings. A layout of theirs that degrades within the budget carries the same warning as a class
layout; the old warning "the layout time budget ran out; a simpler layout was used" is gone. The probes that read every
block before its family is known poll the same deadline at every line in the same way: the activity probe and parse, the
sequence parse, the description parse, the class and object parses and the state and legacy activity parses. One that
passes the deadline ends the block with the budget error at the `@start` line, and no other family is tried. An activity
parse that completed with a rejection is not a timeout, even if the deadline passes right after it: the block then has
the activity's error followed by the budget error (decision [1374](../decisions/1374-review-fixes-round-d.md) F3).

The activity and sequence families keep their own layout budgets, each started when the family's drawing starts, so
always after the block's deadline was set and never ending before it:

- An activity or sequence diagram whose drawing finishes after the block's deadline but within its own layout budget is
  returned with its image.
- An activity layout (including the legacy-syntax diagrams the activity parser takes, those without `(*)`) that runs out
  of its own budget is the error "layout budget exceeded" at line 0, with no image.
- A sequence layout that runs out of its own budget is always past the block's deadline too, so through `UmlRenderer` it
  is the block's budget error at the `@start` line; the sequence renderer's own "layout budget exceeded" only reaches
  callers of `SequenceRenderer` itself.

A layout budget too long for a `long` of nanoseconds (`Duration.ofDays(200_000)`, say) counts as about 73 years, so it
draws as an unlimited one instead of failing.

Known bounds of the block deadline (decision [1416](../decisions/1416-layout-budget-and-limits.md), second review
round):

- **Between the parse and the drawing, activity and sequence diagrams keep their own budgets.** A block whose activity
  or sequence parse finishes inside the budget, with the clock passing the deadline before the drawing starts, is drawn
  under the family's own layout budget and returned with its image: nothing reads the block's deadline between that
  parse and the result. Two reproductions, with a test clock past the deadline from the end of the parse on: the
  activity diagram `start`, `:a;`, `stop` and the sequence diagram `Alice -> Bob : hi`
  (`GraphBudget1416Test.anActivityOrSequenceParsedInTimeIsDrawnAfterTheDeadline`). Owner decision 1414 item 1 covers description, state and legacy
  activity diagrams only. Whether activity and sequence should also stop at the block deadline here is open to owner
  confirmation.
- **One huge element overshoots.** The deadline is read between lines and between the steps of a scene, not inside one
  element's measuring or layout. A single huge element runs past it by the time that element takes: tens of
  milliseconds were measured (45 to 67 ms for one note of 90,000 lines) before the budget error.
- **JSON and YAML blocks do not read the whole-source budget.** Their layout gets the whole `layoutBudget` from the
  moment it starts, a step that runs out of it is simplified, and nothing is an error for time. The time they take
  still counts for the later `@startuml`, `@startmindmap` and `@startwbs` blocks
  (`GraphBudget1416Test.dataBlocksDoNotReadTheWholeSourceBudget`).

The ids of a class or object diagram count against their own limit (`Limits.maxIdChars`, 4 Mi characters by default;
decision [1400](../decisions/1400-class-budget-review-fixes.md) introduced the bound on the expanded text limit
`Limits.maxExpandedChars`, and decision [1416](../decisions/1416-layout-budget-and-limits.md) gave it a field of its own, so
neither limit moves the other): every id holds the ids of its packages, so a long
package name with many elements in it would otherwise make the ids grow with the square of the text. The element whose id
passes the limit is an error at its line, "The names in the diagram add up to more than 4194304 characters", and the block has
no image. No corpus file comes near it. Their dot-separated parts are bounded too (decision
[1411](../decisions/1411-class-index-bound-and-description-limit.md)): `a.b.C` has three parts, `a..b` three and `.` two, and
the ids of one diagram may have `max(1, maxIdChars / 8)` parts in all (524288 by default; at least one part, so
a `maxIdChars` below 8 still allows one), because the parsers' indexes keep an
entry for each part. The element whose id passes it is an error at its line, "The names in the diagram have more than 524288
dot-separated parts", and the block has no image. The characters are checked first. A size limit the class parser passes
(these two, the element limit or the nesting limit) is reported at its line on the class fallback too: the activity parser's
error for the same block does not replace it (decision [1406](../decisions/1406-class-budget-review-fixes-3.md)), and
neither does the description parser's error for a block that both reject (decision 1411).
