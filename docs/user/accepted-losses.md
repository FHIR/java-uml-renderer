# Accepted losses

A few things that PlantUML can draw are deliberately not supported, because so few IGs use them, because they need
network access, or both. The owners confirmed Salt, C4 and URL includes as accepted losses under plan D10 in
[decision 1414](../decisions/1414-owner-answers-after-m7.md). Each produces an error at a known line.
This page gives the exact message and a workaround for each. Every example was
rendered with the library; the messages are copied from its output.

| Loss | Corpus files affected | What you see |
|-|-|-|
| [URL includes](#url-includes) | 12 | Error at the include line, no image |
| [C4 and other standard libraries](#c4-and-other-standard-libraries) | 1 (C4) | Error at the include line, no image |
| [Salt](#salt-user-interface-mock-ups) | 1 | Error at the first line of the block, no image |

For the URL and C4 files, PlantUML's stored output in the corpus is an error as well (it ran without network access,
as the publisher may), so these files count as matching. The Salt file is the only corpus file this renderer fails
where PlantUML draws an image.

## URL includes

Any include whose target contains `://` is refused before anything is fetched. The renderer never opens a network
connection, whatever include resolver you configure (SEC-01, PRE-05):

<!-- expect-error -->
```plantuml
@startuml
!include https://example.org/shared/style.iuml
class Patient
@enduml
```

Result: `diagram.puml:2: error: Cannot include https://example.org/shared/style.iuml: includes of URLs are not allowed`,
and no image. The same message comes from `!includeurl`, `!include_once`, `!include_many` and `!includesub` with a
URL. Related forms:

| Input | Message |
|-|-|
| `!theme cerulean from https://example.org/themes` | `Theme 'cerulean' cannot be loaded from https://example.org/themes` |
| `!import https://example.org/lib.zip` | `The preprocessor statement !import is not supported` |

**Workaround.** Download the file once, commit it next to your diagrams and include it by a relative path. With the
CLI and the publisher, the path is resolved from the including file and must stay inside the diagram's folder:

<!-- include-file: shared/style.iuml -->
```plantuml
skinparam shadowing false
skinparam participantBackgroundColor #F0F4FF
```

```plantuml
@startuml
!include shared/style.iuml
participant Portal
participant Server
Portal -> Server : read
@enduml
```

A committed copy also makes the build reproducible: the image no longer changes when the remote file does.

## C4 and other standard libraries

Two of the libraries PlantUML ships are bundled: ArchiMate and Material
([Icons, sprites and standard libraries](icons-and-libraries.md#standard-library-includes)). Every other library name
PlantUML knows is refused at the include line:

<!-- expect-error -->
```plantuml
@startuml
!include <C4/C4_Container>
Person(user, "Clinician")
@enduml
```

Result: `diagram.puml:2: error: Cannot include <C4/C4_Container>: standard library "C4" is not supported`, and no image.
The same message, with the library's name, comes for the cloud, office and icon-font libraries (`<awslib/...>`,
`<azure/...>`, `<tupadr3/...>` and so on). A name that is no library at all reads
`unknown standard library "<name>"` instead.

**Workaround.** Draw the same picture with description-diagram elements. A C4 container diagram is boxes with a type
line, people, and labelled arrows, all of which render:

```plantuml
@startuml
skinparam rectangle {
  BackgroundColor #1168BD
  FontColor white
  BorderColor #0B4884
}
actor "Clinician" as user
rectangle "EHR\n<size:10>[Software System]</size>" as ehr
rectangle "Terminology server\n<size:10>[External System]</size>" as ts #999999
user --> ehr : records findings
ehr --> ts : validates codes
@enduml
```

Define the styling once in an include file and reuse it across your diagrams ([Preprocessor](preprocessor.md)).

## Salt (user-interface mock-ups)

Salt draws wireframes of forms and windows. It is not supported (plan D10):

<!-- expect-error -->
```plantuml
@startsalt
{
  Name | "Jane    "
  [OK] | [Cancel]
}
@endsalt
```

Result: `diagram.puml:1: error: The diagram type '@startsalt' is not yet supported`, and no image. A `salt` block that
starts a `@startuml` block is also an error at the `@startuml` line; its message currently reads
`This diagram type is not yet supported (only sequence diagrams can be rendered)`, which is out of date (the renderer
draws far more than sequence diagrams) but has the same meaning; other inputs get the same message
([below](#the-only-sequence-diagrams-message)).

**Workaround.** Make the mock-up with a drawing tool and commit it as a static image. If a simple table is enough, a
note with a Creole table and Open Iconic icons renders:

```plantuml
@startuml
note as form
  | **Field** | **Value** |
  | Name | Jane Doe |
  | Birth date | 1970-01-01 |
  <&check> OK    <&x> Cancel
end note
@enduml
```

## Other diagram types

PlantUML also has diagram types that no corpus file uses, such as Gantt charts, network diagrams and timing diagrams.
They are not losses in the sense above, because no IG depends on them, but they are not drawn either:

| Input | Result |
|-|-|
| A block kind PlantUML has (`@startgantt`, `@startnwdiag`, `@startditaa`, ...) | `The diagram type '@startgantt' is not yet supported` at the block's first line |
| A block kind PlantUML does not have (`@starttiming`, `@startfoo`) | `Unknown diagram type '@starttiming'`, with line 0 |
| A diagram type written inside `@startuml` that is not drawn | Depends on the first lines: `salt` gives `This diagram type is not yet supported (only sequence diagrams can be rendered)` at the `@startuml` line; a timing diagram (`robust "Web" as W`) gives `Syntax Error?` at its first line |

See [Blocks, pages and output file names](pages-and-file-names.md#blocks).

### The "only sequence diagrams" message

`This diagram type is not yet supported (only sequence diagrams can be rendered)` dates from before the other diagram
types were drawn, and its wording was never updated. It is reported at the `@startuml` line, with no image, when the
first statement that decides the diagram type rules out a sequence diagram and no other drawn type (class, object,
description, state, legacy activity) takes the block either. Which message an unsupported construct gets therefore
depends on what comes before it:

| Input inside `@startuml` | Result |
|-|-|
| `salt` as the first statement | The message, at the `@startuml` line |
| A slanted message with a duration (`A ->(10) B : x`) before any participant declaration or other message | The message, at the `@startuml` line |
| The same message after `participant A` or after another message | `Syntax Error?` at the slanted message |
| `digraph G { a -> b }` on one line | The message, at the `@startuml` line |
| `digraph G {` with the body on the following lines | `Syntax Error?` at the `digraph` line |
| A `json J { ... }` block as the first statement | The message, at the `@startuml` line |
| The same block after a message or a class, component, use case, node or state element | `Syntax Error?` at the `json` line |
| `salt` or a one-line `digraph` after a message | `Syntax Error?` at that line |

In every case the construct is not drawn (see the [feature inventory](../plantuml-feature-inventory.md)), and the
message is to be read as "this construct is not supported here". What to do: for JSON, use a separate
`@startjson` block ([JSON and YAML](syntax-json-yaml.md)); for a slanted message, write a plain message (`A -> B : x`)
and, if the delay matters, a `...` delay line or a note; Graphviz DOT input and Salt have no replacement in this
renderer.

## Evidence

[plan.md](../plan.md) D6, D10 and §2 (scope by corpus evidence); `testdata/corpus/baseline/exceptions.md` (sections
"Oracle renders it, we do not" and "Accepted losses that are scored"); features PRE-05, PRE-11, SEC-01 in
[features.md](../features.md); [decision 1300](../decisions/1300-standard-library-icons-and-scope.md);
[spec/stdlib.md](../spec/stdlib.md) §2 and §5; the messages are from rendering each example with the CLI at the commit
this page was written against.
