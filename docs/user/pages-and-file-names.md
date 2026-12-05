# Blocks, pages and output file names

One source file can hold several diagrams, and one sequence diagram can span several pages. Each page produces an SVG.
The numbering follows the PlantUML command line used by the IG templates, whose pages refer to the images by name.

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
| A block with a name after a space or tab (`@startuml order-flow`) | `order-flow.svg` (SRC-02). Quotes around a name are removed, so `@startuml "order flow"` gives `order flow.svg`. |
| Text attached to the start keyword | `@startuml(id=foo)` is unnamed and `@startuml(id=foo) named` gives `named.svg`. A space before the parentheses makes them the name, so `@startuml (id=foo)` gives `(id=foo).svg`. |
| A name with directories or an extension (`@startuml images/flow.png`) | Only the last segment is used. A trailing `.svg` or `.png` is dropped, giving `flow.svg`. |
| A folder-only name (`@startuml images/`) | Uses the same names as an unnamed block. |
| Blocks without a name | Take the source stem and share one counter per source, starting at zero. For `flow.plantuml`, counter 0 gives `flow.svg`, then 1 gives `flow_001.svg`, and so on (SRC-03). |
| Pages of an unnamed block | Each page takes the next number in the shared counter (SRC-04). |
| Pages of a named block | Use the declared name with no suffix on the first page, followed by `_001`, `_002`, and so on. Each additional page advances the shared counter by one (SRC-04). |
| A complete block that fails | Counts as one image for numbering. If the middle of three unnamed blocks fails, the images are `flow.svg` and `flow_002.svg`. A failing named block leaves the shared counter where it was (ERR-06). |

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
Every page is a separate SVG with its own canvas, and the participants are repeated on each page. In `case.puml`, an
unnamed two-page block followed by another unnamed block gives `case.svg`, `case_001.svg` and `case_002.svg`.
If three single-page unnamed blocks alternate with a three-page block named `flow` and a two-page block named
`other`, the unnamed images are `case.svg`, `case_003.svg` and `case_005.svg`. The named images are `flow.svg`,
`flow_001.svg`, `flow_002.svg`, `other.svg` and `other_001.svg`.

The renderer reports `Syntax Error?` for `newpage` between class declarations. In the same example, PlantUML draws one
image with only the classes before `newpage`. An activity diagram reports a syntax error at the `newpage` line in both
renderers. See the [observed class and activity examples](../spec/image-names.md#27-a-side-observation-not-naming).

## Name clashes

Within one source, the last image with an exact name wins. The renderer reports a warning at the later block's start
line and identifies the line of the block whose image was replaced. This also applies to generated names. For
example, naming a block `flow_001` can replace the second page of a block named `flow`.

The library keeps images whose names differ only in case and warns at the later block's start line, naming the first
retained image with a case-insensitive match. The CLI writes both. On a case-insensitive file system the later
write replaces the earlier one. Exact repeats and case-only clashes leave the render status unchanged.

The CLI processes files in argument order. After a successful write, it warns if that name was written earlier
from another source, either exactly or ignoring case, and names both sources. An exact match takes precedence
and replaces the earlier file's image. The CLI reports same-source warnings from the renderer and keeps the same exit status it would have without
the warnings. See [Known differences](differences.md#image-names) for PlantUML's behaviour.

## Evidence

Features SRC-01 to SRC-08, SRC-12, ERR-05, ERR-06, ERR-12 in [features.md](../features.md) §1 and §16. Behaviour:
[spec/errors.md](../spec/errors.md) (sections 1 and 3), [spec/image-names.md](../spec/image-names.md) (names and clashes), and
[spec/sequence.md](../spec/sequence.md) §8 (pages).
