# Preprocessor

Before a block is parsed, its `!` statements are run: comments are removed, includes are expanded, variables and
definitions are substituted and conditional lines are kept or dropped. The renderer supports the statements the
corpus and the bundled libraries use, and reports every other `!` statement as an error naming it, so a diagram never
silently loses lines. Every example on this page was rendered with the library.

## Comments and continuation lines

A line whose first non-blank character is `'` is a comment. `/'` at the start of a line opens a block comment that
`'/` closes. A `!` statement that ends with `\` continues on the next line (SRC-07).

## Variables, definitions and conditions

```plantuml
@startuml
!$server = "FHIR server"
!$retries = 3
participant "Mobile app" as C
participant "$server" as S
!if $retries > 2
C -> S : retry up to $retries times
!else
C -> S : single try
!endif
!procedure $call($from, $to, $what)
$from -> $to : $what
!endprocedure
$call(C, S, "GET /Patient")
@enduml
```

```plantuml
@startuml
!define PRIMARY #2050A0
!ifndef SECONDARY
!define SECONDARY #A0A0A0
!endif
class Patient PRIMARY
class Practitioner SECONDARY
Patient --> Practitioner
@enduml
```

```plantuml
@startuml
!function label($kind, $id)
!return $kind + "/" + $id
!endfunction
!$base = "Patient"
participant "label($base, 123)" as P
participant "%upper("server")" as S
P -> S : length %strlen($base)
@enduml
```

| Statement | Behaviour | Feature |
|-|-|-|
| `!define NAME value`, `!undef NAME` | Replaces `NAME` wherever it appears as a whole word, also in include targets | PRE-06 |
| `!define NAME(x) text with x` | Called as `NAME(arg)`, with no space before the parenthesis | PRE-06 |
| `!definelong NAME` ... `!enddefinelong`, `!definelong NAME(x, y)` ... `!enddefinelong` | A multi-line definition, called as `NAME()` or `NAME(1, 2)` with exactly as many arguments as parameters and no space before the parenthesis, on its own line or inside one (a bare `NAME` is not expanded). The arguments replace the parameters wherever they appear as whole words in the body. Parameters have no default values (`!definelong D(x, y=7)` is the error `Cannot read the parameter 'y=7' of D`), and a call with another number of arguments is the error `No matching function for NAME`. Arguments are positional: `D(x=1)` puts in the text `x=1` | PRE-06 |
| `!$var = value`, `!$var ?= value`, `!global $var = value` | Sets a variable (`?=` only if it is not set); `$var` is replaced in later lines | PRE-07, PRE-12 |
| `!ifdef NAME`, `!ifndef NAME`, `!else`, `!endif` | Keeps or drops lines by whether a definition exists | PRE-06 |
| `!if expr`, `!elseif expr`, `!else`, `!endif` | Keeps or drops lines by an expression with `==`, `!=`, `<`, `<=`, `>`, `>=`, `&&`, `||`, `+` and parentheses | PRE-12 |
| `!procedure name($a, $b="default")` ... `!endprocedure` | A call on its own line expands to the body; `!unquoted procedure` reads its arguments as plain text | PRE-12 |
| `!function name($a)` ... `!return expr` ... `!endfunction` | `name(...)` is replaced by the value anywhere in a line, also inside quotes | PRE-12 |
| Built-in functions | `%true()`, `%false()`, `%not()`, `%n()`, `%version()`, `%lower()`, `%upper()`, `%strlen()`, `%substr()`, `%string()`, `%intval()`, `%mod()`, `%date()`; any other `%name(...)` is left in the text as written | PRE-12 |
| `!option ...` | Ignored with the warning `!option <name> is ignored` | PRE-12 |

Variables and definitions start fresh in every block of a file.

A `$name` that no `!$name = ...` has set is left in the line as written. A diagram line that uses such a word as an
element name, such as `participant $p` or `class $p`, may not mean what it seems: the diagram readers take a `$word`
after a name as a tag, so the line can turn the block into a description diagram with an element named `participant`
or `class`. Quote the name (`participant "$p" as P`); see [Sequence diagrams](syntax-sequence.md#not-supported-and-what-happens)
and [Class and object diagrams](syntax-class-object.md#not-supported-and-what-happens).

## Includes

```plantuml
@startuml
!include shared/style.iuml
!include_once shared/style.iuml
!include shared/actors.iuml
Patient -> Portal : sign in
@enduml
```

with these two files next to the diagram:

<!-- include-file: shared/style.iuml -->
```plantuml
skinparam shadowing false
skinparam participantBackgroundColor #F0F4FF
```

<!-- include-file: shared/actors.iuml -->
```plantuml
@startuml
actor Patient
participant Portal
@enduml
```

How includes work (PRE-01 to PRE-04, PRE-13):

- **Every include goes through the caller's resolver.** The library never opens a file. The resolver receives the
  name of the including file and the target exactly as written (quotes removed), and answers found, not found or
  refused. The CLI's resolver looks relative to the including file and only inside the folder of the diagram; the IG
  publisher's will look only inside the image-source folders. See the [README](README.md#quick-start-java-api).
- **Only the block part of an included file is used.** If the included file has an `@start...` line, only the lines
  between it and the next `@end...` line are included; otherwise the whole file.
- **A file is included once per source file**, whether `!include` or `!include_once` is used, and even when two blocks
  of the same file include it (the second block does not get it again). Use `!include_many` to include a file each time.
  This reproduces the publisher's long-standing behaviour.
- **Nesting** is limited to 20 levels by default (`Limits.maxIncludeDepth`); a file that includes itself is included
  once and then skipped.
- **Line numbers** of included lines are kept: an error inside an included file is reported against the diagram with
  `(at line N of file)` appended ([error model](error-model.md#errors-in-included-files)).
- `!includesub file!NAME` with `!startsub NAME` ... `!endsub` in the included file is supported.

| Input | Result (error at the include line, no image) |
|-|-|
| A file the resolver cannot find | `Cannot include shared/nothere.iuml: no such file` |
| A file the resolver refuses | `Cannot include <target>: <reason from the resolver>`; the CLI's reason is `the file is outside the folder of the diagram` |
| A URL (`!include https://...`, `!includeurl ...`) | `Cannot include https://example.org/style.iuml: includes of URLs are not allowed` (the resolver is never asked) |
| `!include file!part` (a part selected with `!`) | `Cannot include shared/parts.iuml!actors: including a part of a file with ! is not supported` |
| `!include <library/file>` | Bundled libraries only: see [Icons, sprites and libraries](icons-and-libraries.md#standard-library-includes) |
| Nesting deeper than the limit | `Includes are nested more than 20 deep (at line N of <file>)` |

<!-- expect-error -->
```plantuml
@startuml
!include https://example.org/style.iuml
A -> B
@enduml
```

Result: `diagram.puml:2: error: Cannot include https://example.org/style.iuml: includes of URLs are not allowed` and
no image. [Accepted losses](accepted-losses.md#url-includes) explains what to do instead.

## Pragmas

| Pragma | Behaviour | Feature |
|-|-|-|
| `!pragma layout smetana` | Accepted and ignored (there is only one layout engine) | PRE-08 |
| `!pragma teoz true` | Accepted; changes nothing, as in PlantUML ([Sequence diagrams](syntax-sequence.md#parallel-messages-anchors-and-pages)) | PRE-08 |
| Any other pragma | Ignored with the warning `!pragma <name> is ignored` | PRE-08 |

```plantuml
@startuml
!pragma layout smetana
!pragma teoz true
!pragma somethingElse on
A -> B : hello
@enduml
```

Result: an image and `diagram.puml:4: warning: !pragma somethingelse is ignored`.

## The date built-in

`%date()` prints a date. With a format argument (`%date("yyyy-MM-dd")`) it uses the JDK's date pattern letters; a
pattern the JDK rejects leaves the call as text.

```plantuml
@startuml
footer Generated on %date("yyyy-MM-dd")
A -> B : hello
@enduml
```

The date comes from the renderer's clock, not from the machine's local time zone: the instant is read once when the
render starts and formatted in UTC. The default clock is the system clock, so the output changes from day to day.
Callers that need reproducible output pass a fixed clock with `UmlRenderer.Builder.clock(...)` or
`RenderRequest.clock(...)`; the CLI uses the system clock unless `--clock <instant>` fixes it (for example
`--clock 2026-01-01T00:00:00Z`). PlantUML prints the day it ran, so a diagram that
shows `%date()` can only match PlantUML's output on that day.

## Not supported, and what happens

| Input | Result |
|-|-|
| `!while`, `!foreach`, `!local`, `!assert`, `!import`, `!log`, `!dump_memory`, and any other unknown `!` statement | Error `The preprocessor statement !<name> is not supported` at that line; no image. |
| `!endif` or `!else` with no `!if` | Error `!endif without a matching !if, !ifdef or !ifndef` at that line. |
| A procedure called with a number of arguments no definition has | Error at the call line. |
| `!if` never closed | Accepted, no error (as in PlantUML). |

<!-- expect-error -->
```plantuml
@startuml
!$i = 1
!while $i <= 3
participant "P$i"
!$i = $i + 1
!endwhile
@enduml
```

Result: `diagram.puml:3: error: The preprocessor statement !while is not supported` and no image.

## Evidence

Features SRC-07, PRE-01 to PRE-13 in [features.md](../features.md) §1 and §2. Behaviour:
[decision 0008](../decisions/0008-preprocessor.md) (include rules, substitution, comments, pragmas),
[spec/stdlib.md](../spec/stdlib.md) §3 (the macro subset) and §12 (`!definelong`), [spec/errors.md](../spec/errors.md) §5,
[decision 1346](../decisions/1346-date-builtin-clock.md) (`%date()` and the clock).
