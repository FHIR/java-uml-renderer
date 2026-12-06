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

`Issue.toString()` gives `ERROR flow.plantuml:4 Syntax Error?`; the CLI prints `flow.plantuml:4: error: Syntax Error?`.
`RenderResult.hasErrors()` is true when any issue is an error. Because each block is rendered on its own, a result can
hold images and errors together: always check the issues.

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
| `maxSourceChars`: characters in the source and in each included file | 1,048,576 | `The source is N characters long; the limit is M` |
| `maxExpandedLines`: lines of a diagram after includes | 100,000 | `The diagram is longer than N lines after includes` |
| `maxExpandedChars`: characters of a block after includes and macros | 4,194,304 | `The diagram is longer than N characters after includes and macros` |
| `maxIdChars`: total length of the class and object ids of a block, which hold their packages' names; the ids may also have at most `max(1, maxIdChars / 8)` dot-separated parts in all (at least one, even below 8) | 4,194,304 | `The names in the diagram add up to more than N characters`, or `The names in the diagram have more than N dot-separated parts`, at the element that passes the limit, no image |
| `maxIncludeDepth`: nesting of includes | 20 | `Includes are nested more than N deep (at line L of <file>)` |
| `maxElements`: participants, classes, messages and the like | 20,000 | `The diagram has more than N elements`, `Too many elements in the diagram (limit N)` or `Too many elements (limit N)`, depending on the diagram type the block is read as (with the limit at 1, `A -> B` gives the first). JSON and YAML: no error, see below |
| `maxNestingDepth`: nested packages, groups, composite states | 100 | `The diagram is nested too deeply (more than N levels)`. Not read by mindmap, WBS, JSON and YAML blocks |
| `maxMacroDepth`: nested procedure and function calls | 64 | `Macros are nested more than N deep (<name>)` |
| `maxMacroSteps`: preprocessor work for the whole source | 1,000,000 | `The macros ran for more than N steps` |
| `maxOutputChars`: characters of one SVG | 33,554,432 | `the drawing is too large (more than N characters)`. Not read by activity (current syntax), mindmap, WBS, JSON and YAML blocks |
| `layoutBudget`: wall-clock time for the whole source | 30 seconds | `The layout time budget was exceeded` (see below). JSON and YAML blocks are drawn even when it is used up |

Most messages above were produced by rendering with the limit lowered; the `maxExpandedChars`, `maxIdChars` and
`maxMacroSteps` messages are quoted from the code (the names limit: decisions 1400 and 1411; its own field since
decision 1416, before which it shared `maxExpandedChars`). A single line longer than 65,536 characters after substitution is also an error.

JSON and YAML blocks treat two limits differently from the other diagram types (observed with the CLI's limit
options, decision 1423):

- **`maxElements`.** The reader stops at the limit, and the block is drawn as a diagram that says
  `Your data does not sound like JSON data` (or `YAML data`), with no issue, as for data it cannot read. The render
  ends without an error (CLI exit status 0). If the drawing itself would need more boxes than the limit, the block
  is the error `The diagram has too many elements` (no line number) and has no image.
- **`layoutBudget`.** The block is drawn whatever is left of the budget; a layout step that runs out is simplified,
  not an error ([below](#the-layout-time-budget)).

The rows above also say which limits a diagram type does not read: such a block is drawn whatever the limit is set
to.

## The layout time budget

`Limits.layoutBudget` is a wall-clock budget for the whole source: later `@startuml`, `@startmindmap` and `@startwbs`
blocks get what the earlier blocks left. Each `@startuml` block has one deadline, the moment its share of the budget
ends, and everything done for the block counts against it, including the parse and the attempts to recognise its
diagram type. JSON and YAML blocks are the exception (last rows below). What happens when it runs out depends on the
diagram type:

| Diagram type | When the budget runs out |
|-|-|
| Class, object, description, state, legacy activity | Error `The layout time budget was exceeded` at the block's `@start` line; no image, and none of the drawing's own warnings (warnings about the source from before the drawing, such as an unknown `!pragma`, stay). This holds whether the deadline passes in the parse (inside a multi-line statement such as a note or a `legend` block too), the layout, the drawing or the furniture, and both for a class diagram recognised directly and for one reached after the activity parser rejected the block; no other diagram type is tried after it (decisions 1394, 1400, 1406, and 1416 for the description, state and legacy activity diagrams). |
| Any `@startuml` block, while its type is still being recognised | The attempts to read the block as an activity, sequence, description, class, object, state or legacy activity diagram all check the deadline; one that passes it ends the block with the error `The layout time budget was exceeded` at its `@start` line, and no other diagram type is tried (decision 1416). |
| Activity, sequence | Their layouts have budgets of their own, started when the drawing starts, so after the block's deadline was set. A drawing that finishes after the block's deadline but within its own budget is returned with its image, and so is one that starts after the block's deadline, when the parse ended just before it. An activity layout that runs out is the error `layout budget exceeded` at line 0, with no image. A sequence layout that runs out is always past the block's deadline too, so it is the error `The layout time budget was exceeded` at the block's `@start` line, with no image (decision 1416). |
| A `@startuml`, `@startmindmap` or `@startwbs` block, when no budget is left before it starts | Error `The layout time budget was exceeded` at the block's first line. |
| JSON, YAML | These blocks do not read the whole-source budget: they are drawn even when the earlier blocks, or their own title, used it all. Their layout gets the whole `layoutBudget` from the moment it starts, and a layout step that runs out of it is simplified, not an error. The time they take still counts for the `@startuml`, `@startmindmap` and `@startwbs` blocks after them. |
| Macros that run too long | Error `The macros ran for longer than the time budget of <duration>`. |

A class, object, description, state or legacy activity layout that has to simplify **within** the budget (a size cap
or a sub-step limit) is still drawn, with the warning `a step of the layout reached its limit; a simpler layout was
used`. Because the budget is wall-clock
time, a slow or heavily loaded machine can reach it where a fast one does not (a budget too long to count in
nanoseconds, such as 200,000 days, is treated as about 73 years); the outcome is then an error, not a
different picture. No corpus file comes near the default budget.

## Internal errors

An unexpected failure inside the renderer, including a stack overflow or running out of memory during the render,
becomes an error issue whose message starts with `Internal error:` (a too-deeply nested diagram reads
`Internal error: the diagram is nested too deeply`). It is reported against the block that failed; the other blocks
are unaffected. Please report it ([Reporting a problem](reporting-problems.md)).

## Evidence

Features ERR-01 to ERR-12, SEC-02, API-02 in [features.md](../features.md) §16. Behaviour:
[spec/errors.md](../spec/errors.md) (sections 1, 3, 4, 5 and 11), [decision 1394](../decisions/1394-class-layout-budget-error.md),
[decision 1400](../decisions/1400-class-budget-review-fixes.md), [decision 1406](../decisions/1406-class-budget-review-fixes-3.md),
[decision 1416](../decisions/1416-layout-budget-and-limits.md),
[decision 1392](../decisions/1392-owner-answers-after-m5-round-3.md) item 3, [decision 0008](../decisions/0008-preprocessor.md),
and the code of `org.hl7.fhir.uml.Issue`, `Limits`, `UmlRenderer` and `source.SourceLine` at the time of writing.
