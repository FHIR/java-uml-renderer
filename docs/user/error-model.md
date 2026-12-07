# Error model

The renderer never throws for bad input and never prints. Everything it has to say comes back as a list of `Issue`
values next to the images, and the rule is simple: **a block with an error produces no image**; a warning never stops
an image.

## Issues

`RenderResult.issues()` lists every issue in the order found. An `Issue` has:

| Field | Meaning |
|-|-|
| `severity()` | `ERROR`: the block it belongs to produced no image. `WARNING`: something was ignored or approximated; the image is still produced. |
| `file()` | The diagram source the problem belongs to: the request's source name. For a problem inside an included file it is still the diagram's name (see below). Empty if not known. |
| `line()` | 1-based line in `file()`, or `0` when there is no single line to point at. |
| `message()` | A short label or explanation for the author. |
| `code()` | What kind of problem it is, for programs ([below](#issue-codes)). |

`Issue.toString()` gives `ERROR flow.plantuml:4 Syntax Error?`; the CLI prints `flow.plantuml:4: error: Syntax Error?`.
`RenderResult.hasErrors()` is true when any issue is an error. Because each block is rendered on its own, a result can
hold images and errors together: always check the issues.

## Issue codes

`Issue.code()` tells a program what kind of problem an issue is; the message is for people and its wording may change.
A host such as the IG publisher can map codes to its QA levels ([Hosting the renderer](hosting.md)). Treat a code you
do not know as `GENERAL`; more may be added.

| Code | Severity | When |
|-|-|-|
| `GENERAL` | either | Every issue without a more specific code: syntax, unsupported features, limits |
| `IMAGE_NAME_REUSED` | warning | An image generated more than once: a later block of the source has the same image name and replaces the earlier image |
| `IMAGE_NAME_CHANGED` | warning | An image name, or the source name it came from, was not allowed as a file name on every platform and was changed ([Pages and file names](pages-and-file-names.md)) |
| `IMAGE_NAME_TOO_LONG` | error | An image name is longer than 255 bytes in UTF-8; the block has no image |
| `TIME_BUDGET_EXCEEDED` | error | `The layout time budget was exceeded`, or `The macros ran for longer than the time budget of ...` |
| `TOTAL_TIME_BUDGET_EXCEEDED` | error | `The total time budget was exceeded`: the caller's `RenderBudget` ran out |
| `INTERNAL_ERROR` | error | An unexpected failure inside the renderer |

## Which line is reported

The renderer reports the same line PlantUML does, because authors and the publisher depend on it (ERR-01, ERR-05 to
ERR-12):

1. **One error per block: the first failing statement.** Later problems in the same block are not reported. A file
   with two failing blocks reports one error for each.
2. **A line that cannot start any statement** is reported at its own line.
3. **A construct that is opened and never closed** is reported at the line that opened it: a note, title, legend,
   header, `ref`, `skinparam name {` group, class body or an activity action with no `;`. Mindmaps differ: an unclosed
   multi-line node is reported at the line after the opener.
4. **Some unclosed structures are accepted**, as in PlantUML: `alt`, `loop`, `group`, `box`, `if`, `while`, `package`,
   `namespace`, `state S {`, `rectangle R {`, `partition` and an open JSON object render when the block ends.
5. **A closing keyword with nothing to close** is an error at that line (`end` with no group, `endif` with no `if`,
   `!endif` with no `!if`).
6. Line numbers count from the top of the file, whatever comes before the block and whatever the line endings.

Short functional messages may match PlantUML's wording. Longer messages use this project's own words.
Examples include `Syntax Error?`, `Cannot create group`, `No such color`, `Bad indentation`, `Theme '<name>' is unavailable`,
`Cannot include <target>: <reason>`, `The preprocessor statement !<name> is not supported`.

<!-- expect-error -->
```plantuml
@startuml good
A -> B : fine
@enduml
@startuml broken
A -> B : fine
nonsense here
@enduml
```

Result: `good.svg` is written, and `diagram.puml:6: error: Syntax Error?` is reported for the second block, which has
no image.

## Errors in included files

An error on a line that came from an included file is reported on the **diagram**, at line `0`, with
` (at line N of <file>)` appended to the message, where `<file>` is the last segment of the resolver's name for the
included file (ERR-02). The include line itself is reported (with its own line number) when the include cannot be
done: not found, refused, a URL, a library that is not bundled, or too deep.

With a file `shared/bad.iuml` whose second line is not a statement, the diagram

<!-- include-file: shared/bad.iuml -->
```plantuml
skinparam shadowing false
this line is wrong
```

<!-- expect-error -->
```plantuml
@startuml
participant A
!include shared/bad.iuml
A -> B
@enduml
```

gives `ERROR diagram.puml Syntax Error? (at line 2 of bad.iuml)` (the CLI prints it without a line number) and no
image.

## Warnings

Warnings report something the renderer accepted but did not honour. Current warnings include:

| Warning | When |
|-|-|
| `!pragma <name> is ignored` | A pragma other than `layout` and `teoz` |
| `!option <name> is ignored` | Any `!option` line |
| `Pixel sprites are not supported; sprite <name> is ignored` | A sprite defined with a pixel grid |
| `a step of the layout reached its limit; a simpler layout was used` | A class, object, description, state or legacy activity layout that had to fall back within its time budget (a size cap or a sub-step limit) |

Many accepted-but-ignored settings do not give a warning yet: unknown `skinparam` names, `skinparam monochrome`,
`handwritten`, unknown `<style>` rules, unknown Open Iconic names (ERR-03 is not built). Some outdated forms make
PlantUML and this renderer draw a warning *banner inside the image* instead of an issue; see
[Activity diagrams](syntax-activity.md#forms-that-draw-a-banner-instead-of-failing) and
[Sequence diagrams](syntax-sequence.md#not-supported-and-what-happens).

## Limits

`Limits` bounds the work done for untrusted input. Exceeding a limit is usually an error and no image; the
exceptions are in the table and the list after it. Set limits on the
builder (`UmlRenderer.builder().limits(...)`) or per request (`RenderRequest.limits(...)`); change one value with the
`with...` methods, for example `Limits.defaults().withLayoutBudget(Duration.ofSeconds(10))`. The CLI has one option per
limit, named after it (`--max-id-chars <n>`, `--layout-budget <duration>`, ...; see the
[command line](README.md#quick-start-command-line)).

| Limit | Default | Message when exceeded |
|-|-|-|
| `maxSourceChars`: characters in the source and in each included file | 1,048,576 | `The source is N characters long; the limit is M` for the main source. `The included file <target> is longer than M characters` for an oversized include. |
| `maxExpandedLines`: lines of a diagram after includes | 100,000 | `The diagram is longer than N lines after includes` |
| `maxExpandedChars`: characters of a block after includes and macros | 4,194,304 | `The diagram is longer than N characters after includes and macros` |
| `maxIdChars`: total length of the class and object ids of a block, which hold their packages' names; the ids may also have at most `max(1, maxIdChars / 8)` dot-separated parts in all (at least one, even below 8) | 4,194,304 | `The names in the diagram add up to more than N characters`, or `The names in the diagram have more than N dot-separated parts`, at the element that passes the limit, no image |
| `maxIncludeDepth`: nesting of includes | 20 | `Includes are nested more than N deep (at line L of <file>)` |
| `maxElements`: participants, classes, messages, data values and other diagram elements | 20,000 | `The diagram has more than N elements`, `Too many elements in the diagram (limit N)` or `Too many elements (limit N)`, depending on the diagram type. JSON and YAML report the first message at the block's opening line. |
| `maxNestingDepth`: nested structures such as packages, groups, composite states, tree nodes and data collections | 100 | `The diagram is nested too deeply (more than N levels)`. |
| `maxMacroDepth`: nested procedure and function calls | 64 | `Macros are nested more than N deep (<name>)` |
| `maxMacroSteps`: preprocessor work for the whole source | 1,000,000 | `The macros ran for more than N steps` |
| `maxOutputChars`: characters of one complete SVG, including furniture and banners | 33,554,432 | `the drawing is too large (more than N characters)` without a line number. |
| `layoutBudget`: wall-clock time for the whole source | 30 seconds | `The layout time budget was exceeded` (see below). JSON and YAML blocks are drawn even when it is used up. |

Most messages above were produced by rendering with the limit lowered; the `maxExpandedChars`, `maxIdChars` and
`maxMacroSteps` messages are quoted from the code (the names limit: decisions 1400 and 1411; its own field since
decision 1416, before which it shared `maxExpandedChars`). A single line longer than 65,536 characters after substitution is also an error.

- **Mindmap and WBS depth** counts nodes on a path from the root. Each root is level one. A mindmap node attached
  across a permitted gap in the written levels adds one level. The error points to the node that exceeds the limit.
- **Activity depth** counts open current-syntax control-flow and partition frames together. A ceiling of 128 frames
  applies when the configured limit is higher.
- **Sequence depth** counts open participant boxes separately from open combined fragments. A `group`, `alt`,
  `opt`, `loop`, `par`, `break` or `critical` opens a fragment. An `else` starts another branch at the same
  level, and a `ref` is standalone. Exceeding either depth limit reports an error at the opening statement.
- **JSON and YAML depth** counts nested collections. A top-level JSON object or array, or a top-level YAML mapping
  or sequence, is level one. Each nested collection adds one level, including inline YAML sequences and sequences
  written at the same indentation as their owning key. Scalars add no level. Stack-safety ceilings of 201 levels
  for JSON and 101 for YAML still apply if a caller raises the limit. The error points to the block's opening line.
- **JSON and YAML element counts** include the root, each collection and each scalar value. Mapping keys are labels.
  A value assigned to a repeated YAML key still counts. Exceeding the limit produces an error and no image
  (CLI exit status 1). The value parser stops at the first over-limit value it reads. For example, `[1,2,3,]`
  with `--max-elements 2` produces the limit error before JSON reaches the trailing comma. YAML first prepares the
  entire body, so a tab-indented line anywhere in it draws the [invalid-data banner](syntax-json-yaml.md#data-that-is-not-understood)
  before any values are counted. Invalid data within the limits also draws that banner.

Both `maxNestingDepth` and `maxOutputChars` apply to every supported diagram family. See [decision 1430](../decisions/1430-deadline-and-limits-coverage.md).

## The layout time budget

`Limits.layoutBudget` is a wall-clock budget for the whole source: later `@startuml`, `@startmindmap` and `@startwbs`
blocks get what the earlier blocks left. Each `@startuml` block has one deadline, the moment its share of the budget
ends. The attempts to recognise and parse its diagram type share that deadline. Regular-expression matching checks
the active deadline at sampled character reads, so a match can finish between polls. The diagnostic and whether a
drawing is returned depend on the phase and diagram type.

| Diagram type | When the budget runs out |
|-|-|
| A `@startuml`, `@startmindmap` or `@startwbs` block, when no source budget is left before it starts | Error `The layout time budget was exceeded` at the block's opening line. |
| Class, object, description, state, legacy activity | Error `The layout time budget was exceeded` at the block's `@start` line; no image, and none of the drawing's own warnings (warnings about the source from before the drawing, such as an unknown `!pragma`, stay). This holds whether the deadline passes in the parse (inside a multi-line statement such as a note or a `legend` block too), the layout, the drawing or the furniture, and both for a class diagram recognised directly and for one reached after the activity parser rejected the block; no other diagram type is tried after it (decisions 1394, 1400, 1406, and 1416 for the description, state and legacy activity diagrams). |
| Any `@startuml` block, while its type is still being recognised | The attempts to read the block as an activity, sequence, description, class, object, state or legacy activity diagram all check the deadline; one that passes it ends the block with the error `The layout time budget was exceeded` at its `@start` line, and no other diagram type is tried (decision 1416). |
| Activity, sequence | If the block deadline has passed when drawing would begin, the block reports `The layout time budget was exceeded` at its `@start` line and produces no image (decision 1430). Once drawing begins, activity uses the allowance left after parsing and sequence starts its own layout clock. If a drawing poll detects expiry, activity reports `layout budget exceeded` without a line number and sequence reports `The layout time budget was exceeded` at the block's opening line. A drawing can finish after expiry if its last poll was in time. |
| Mindmap, WBS | If the budget has already expired before the tree renderer starts, or a regex poll detects expiry during the tree render, the block reports `The layout time budget was exceeded` at its opening line and produces no image. |
| JSON, YAML | Each block has a budget of its own, `layoutBudget` from the block's start, even when earlier blocks have used the whole-source budget. It bounds every step of the block: preprocessing, directive and theme scans, reading, layout, drawing and furniture. A step that passes it ends the block with `The layout time budget was exceeded` at the opening line and no image, except where the step has a fallback: placement falls back to simpler sweeps, and a cell or furniture regex timeout falls back to literal text. As for other blocks, a step that finishes after the deadline without a poll noticing it keeps its result; only the total budget is checked once more when the block ends. Time spent on data blocks counts toward the whole-source budget for later blocks that use it. |
| Preprocessing and macros | If a poll detects expiry during a macro call or include, the error is `The macros ran for longer than the time budget of <duration>` at the current source line. A poll that detects expiry in top-level preprocessing reports `The layout time budget was exceeded` at the block's opening line. Warnings already collected stay in the result. |
| Before a block is selected | A regex poll that detects expiry reports `The layout time budget was exceeded` without a line number. |

A class, object, description, state or legacy activity layout that has to simplify **within** the budget (a size cap
or a sub-step limit) is still drawn, with the warning `a step of the layout reached its limit; a simpler layout was
used`. JSON and YAML can return a simplified image when a layout poll detects expiry. A slow or heavily loaded
machine can reach the wall-clock deadline sooner in the render. A budget too long to count in nanoseconds, such as
200,000 days, is treated as about 73 years. No corpus file comes near the default budget.

## The total time budget

A `RenderBudget` (`RenderRequest.budget`, `UmlRenderer.Builder.budget`, CLI `--total-budget`) is one deadline shared
by every render given it, for example all diagrams of an IG. A render that starts after it draws nothing and reports
`The total time budget was exceeded` at line 0. When it passes during a render, the block being drawn and every later
block report that error (a step that noticed it reports it where it does), with no image; images of blocks finished
before it are kept. A block that finishes after it has no image either, even when its last step finished without
noticing. A block's own `layoutBudget` error from before the total ran out keeps the code `TIME_BUDGET_EXCEEDED`.

## Internal errors

An unexpected failure inside the renderer, including a stack overflow, becomes an error issue whose message starts
with `Internal error:` (a too-deeply nested diagram reads `Internal error: the diagram is nested too deeply`), with the
code `INTERNAL_ERROR`. It is reported against the block that failed; the other blocks are unaffected. Please report it
([Reporting a problem](reporting-problems.md)). Running out of memory is not turned into an issue: the
`OutOfMemoryError` reaches the caller, because the JVM may be left in a damaged state.

## Evidence

Features ERR-01 to ERR-12, SEC-02, API-02 in [features.md](../features.md) §16. Behaviour:
[spec/errors.md](../spec/errors.md) (sections 1, 3, 4, 5 and 11), [decision 1394](../decisions/1394-class-layout-budget-error.md),
[decision 1400](../decisions/1400-class-budget-review-fixes.md), [decision 1406](../decisions/1406-class-budget-review-fixes-3.md),
[decision 1416](../decisions/1416-layout-budget-and-limits.md),
[decision 1392](../decisions/1392-owner-answers-after-m5-round-3.md) item 3, [decision 0008](../decisions/0008-preprocessor.md),
and the code of `org.hl7.fhir.uml.Issue`, `Limits`, `UmlRenderer` and `source.SourceLine` at the time of writing.
