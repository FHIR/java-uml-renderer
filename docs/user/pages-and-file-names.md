# Blocks, pages and output file names

One source file can hold several diagrams, and one diagram can span several pages. Each produces its own SVG, and the
file names follow the rule the IG publisher has always used, because IG pages refer to the images by those names. Every
example on this page was rendered with the library.

## Blocks

A diagram is a block from an `@start<kind>` line to the next `@end...` line (SRC-01, SRC-05, ERR-05):

| Input | Result |
|-|-|
| Text before the first `@start` line, or between blocks | Ignored. Line numbers still count from the top of the file. |
| Indented `@startuml` and `@enduml` lines | Recognised. |
| A block closed by a different kind (`@startuml` ... `@endmindmap`) | Accepted: the end line only has to start with `@end`. |
| A second `@startuml` inside an open block | Ignored; the block continues. |
| A file with no `@start` line, or a block with no end line, or an `@enduml` with no start | No image and no issue for it. An earlier complete block in the same file still renders. |
| An empty block (`@startuml` then `@enduml`, or only comments between) | One image of an empty diagram. |
| A block that fails | No image for it, one error issue; the other blocks of the file still render. |
| An unknown kind (`@startfoo`) | Error `Unknown diagram type '@startfoo'` with line 0 (ERR-12). |
| A kind PlantUML has but this renderer does not draw (`@startsalt`, `@startgantt`, ...) | Error `The diagram type '@startsalt' is not yet supported` at the block's first line ([Accepted losses](accepted-losses.md)). |

The source text is UTF-8 (a byte-order mark is dropped) with any line endings (SRC-08).

## File names

| Situation | Name |
|-|-|
| A block with a name after `@startuml` (`@startuml order-flow`) | `order-flow.svg` (SRC-02) |
| A name with directories or an extension (`@startuml images/flow.png`) | Only the last segment is used and a trailing `.svg` or `.png` is dropped: `flow.svg` |
| The first block without a name | The source file's name without its extension: `flow.plantuml` gives `flow.svg` |
| Later blocks without a name | `flow_001.svg`, `flow_002.svg`, ... counted over the unnamed blocks of the file (SRC-03) |
| A block that fails | Produces nothing, but still uses up its number: if the middle of three unnamed blocks fails, the images are `flow.svg` and `flow_002.svg` (ERR-06) |
| Pages of a block split by `newpage` | The block's name for the first page, then `_001`, `_002`, ... (`flow.svg`, `flow_001.svg`) (SRC-04) |

Control characters in a name become underscores. With the Java API the source name is `RenderRequest.sourceName(...)`
(default `diagram.puml`); the CLI uses the file name.

```plantuml
@startuml
A -> B : first unnamed
@enduml

@startuml overview
class Overview
@enduml

@startuml
A -> B : second unnamed
@enduml
```

Saved as `multi.puml`, this gives `multi.svg`, `overview.svg` and `multi_001.svg`.

```plantuml
@startuml flow.svg
A -> B : one
newpage Part 2
A -> B : two
@enduml
```

This gives `flow.svg` and `flow_001.svg`; the text after `newpage` becomes the second page's title.

## Pages

`newpage` (optionally followed by a title) ends a page and starts another in a sequence diagram (SRC-04, SEQ-39).
Every page is a separate SVG with its own canvas, and the participants are repeated on each page. In the other diagram
types `newpage` is not accepted: it is the error `Syntax Error?` at that line (tried with activity, class and mindmap
diagrams; no corpus file uses it there).

> **Caution: name clashes.** Page numbers and unnamed-block numbers share one counter, and the renderer does not
> resolve clashes. An unnamed block with a `newpage`, followed by another unnamed block, gives two images that are both
> named `<stem>_001.svg`; the CLI writes both, so the second overwrites the first. Give such blocks a name
> (`@startuml part-one`), or put them in separate files. This behaviour is recorded for review in
> [decision 1401](../decisions/1401-user-documentation.md).

## Evidence

Features SRC-01 to SRC-08, ERR-05, ERR-06, ERR-12 in [features.md](../features.md) §1 and §16. Behaviour:
[spec/errors.md](../spec/errors.md) (sections 1 and 3), the naming rule in `org.hl7.fhir.uml.source.ImageNames`, and
[spec/sequence.md](../spec/sequence.md) §8 (pages).
