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
| A name with an extension (`@startuml flow.png`) | One trailing `.svg` or `.png` is dropped, ignoring case, giving `flow.svg`. |
| A name with folders (`@startuml images/flow`) | The folders are kept and joined with `_`, giving `images_flow.svg`. See [Folders in names](#folders-in-names). |
| A folder-only name (`@startuml images/`, `images/.`, `images/..`) | Uses the same names as an unnamed block. |
| Blocks without a name | Take the source stem and share one counter per source, starting at zero. For `flow.plantuml`, counter 0 gives `flow.svg`, then 1 gives `flow_001.svg`, and so on (SRC-03). |
| Pages of an unnamed block | Each page takes the next number in the shared counter (SRC-04). |
| Pages of a named block | Use the declared name with no suffix on the first page, followed by `_001`, `_002`, and so on. Each additional page advances the shared counter by one (SRC-04). |
| A complete block that fails | Counts as one image for numbering. If the middle of three unnamed blocks fails, the images are `flow.svg` and `flow_002.svg`. A failing named block leaves the shared counter where it was (ERR-06). |

Names are made safe as file names on every platform. Each control character (NUL included) and each of
`< > : " / \ | ? *` becomes `_`, so `@startuml UseCase 1: ePRO` gives `UseCase 1_ ePRO.svg`. A Windows device name
(`CON`, `PRN`, `AUX`, `NUL`, `COM0` to `COM9`, `LPT0` to `LPT9`, `CONIN$`, `CONOUT$`, compared before the first dot,
ignoring case and trailing spaces) gets a `_` after it: `@startuml con` gives `con_.svg`. Each changed name is reported
with a warning (code `IMAGE_NAME_CHANGED`) that gives the name as declared and as written. A page that includes the
image by its old name has to use the new one. Letters of every script, spaces and dots are kept. A file name longer
than 255 bytes in UTF-8 is an error (code `IMAGE_NAME_TOO_LONG`), and the block has no image. With the Java API the source name is `RenderRequest.sourceName(...)`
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

## Folders in names

A declared name is read as a path below the output folder, and the output stays flat: the folder segments are kept and
joined with `_`. `\` and `/` are both separators. Spellings of the same path are one name: empty and `.` segments are
dropped, `..` removes the segment before it (or is dropped when there is none), and a drive such as `C:` is dropped
when it is the first folder segment. The image name depends only on the declared name, never on other blocks.

| Declared name | Image |
|-|-|
| `a/x`, `a\x`, `./a//x` | `a_x.svg` |
| `x`, `./x`, `/x`, `../x`, `a/../x` | `x.svg` |
| `a/./b//x.png` | `a_b_x.svg` (the suffix is dropped from the last segment only: `a.svg/x` gives `a.svg_x.svg`) |
| `C:\diagrams\flow` | `diagrams_flow.svg` |
| `C:x`, `/C:/x` | `C:x.svg`, `C:_x.svg` (a drive counts only at the very start, as a folder) |

So `a/x` and `b/x` give two images, `a_x.svg` and `b_x.svg`, and a plain `x` keeps `x.svg` next to `a_x.svg`.

## Name clashes

Two images have the same name when their names are equal ignoring case and Unicode normalisation (the composed `é`
and `e` followed by a combining accent are one name). That holds whether a name was declared, derived from folders or
generated from the source stem, and on every host. Within one source, the later image wins: the earlier one is
removed, and the later one keeps its own spelling. The renderer reports a warning at the later block's start line
that names the image it replaces and the line of that block:

| Blocks in `case.puml` | Images | Warning |
|-|-|-|
| `Flow`, then `flow` | `flow.svg` with the second block | line 4: `The image name "flow.svg" equals "Flow.svg" ignoring case and Unicode normalisation; the image from the block at line 1 is replaced` |
| `same`, then `same` | `same.svg` with the second block | line 4: `The image name "same.svg" is used again; the image from the block at line 1 is replaced` |
| `a/x`, then `b/x` | `a_x.svg` and `b_x.svg` | none |
| `x`, then `a/x` | `x.svg` and `a_x.svg` | none |
| `a_x`, then `a/x` | `a_x.svg` with the second block | line 4: the "is used again" warning |
| `a_b/x`, then `a/b/x` | `a_b_x.svg` with the second block | line 4: the "is used again" warning |

The last two rows are accepted collisions: joining folders with `_` can give two different declared names the same
image name, and the later image wins with the warning. Generated names take part too: naming a block `flow_001` can
replace the second page of a block named `flow`, and `a/x` with two pages gives `a_x_001.svg`, which a later `a_x_001`
replaces. With `Flow`, `flow`, `FLOW`, the second block replaces the first and the third replaces the second, so only
`FLOW.svg` is left, with two warnings. Warnings leave the render status unchanged.

## Writing the files

The CLI writes each file's images in argument order. After each image it prints that image's write error or warning,
then the file's own issues. A later image replaces an earlier one with the same name (ignoring case and Unicode
normalisation, as above), and the output folder ends up with one file per name under the last spelling. When the
earlier image came from another file, the CLI warns:

```text
two.puml: warning: same.svg replaces the image of the same name from one.puml
two.puml: warning: flow.svg replaces Flow.svg from one.puml; the names differ only in case or Unicode normalisation
```

The source file's own folder is never part of a name, so `a/case.puml` and `b/case.puml`, both unnamed, both write
`case.svg`, and the later wins with the warning. The same file given twice under two spellings is one source, and gets
no warning.

Each image is first written to a temporary file named `.uml-render-<16 hex digits>.tmp` in the output folder and then
renamed to its name, so a reader never sees half an image. A file that was in the folder before the run is replaced
only under exactly the name being written. On a file system that ignores case, a file whose name differs only in case
is the same file to the system, so it is replaced and its spelling is up to the file system. Files the run did not
write are never moved or deleted, as far as the CLI can tell: it recognises its own files by their content and, where
the system gives one, their file identity. Windows gives none, so there a file someone else put in place with exactly
the bytes the run wrote is treated as the run's own and can be moved and deleted; nothing is lost, because it holds the
same image. A symbolic link at the name is replaced by the image; the linked file is not
changed.

The CLI refuses to write, as an error with exit status 1 that does not stop the run:

| Name | Error |
|-|-|
| A Windows device name, on every host: `CON`, `PRN`, `AUX`, `NUL`, `COM0` to `COM9`, `LPT0` to `LPT9` (also with `¹`, `²`, `³`), `CONIN$`, `CONOUT$`, compared before the first dot, ignoring case and trailing spaces. The library never returns one; the check stays as a second line of defence | `con.svg is a device name on Windows` |
| A name the host cannot store as one plain file name in the output folder. The library's names avoid the characters any platform forbids; the check stays as a second line of defence | the host's reason, or `<path> is not a plain file name in <folder>` |
| A name at which the output folder holds a directory or another non-file | `<path> is a directory`, or `<path> is not a regular file` |
| An earlier spelling this run wrote that has since been changed by someone else | `<path> was changed after this run wrote it` |

When a write fails, the earlier image of that name stays in place, and the temporary files are removed, with these
exceptions, each named in a message:

- a temporary file that cannot be removed is left;
- if the earlier image cannot be put back under its name (for example because a file has appeared there), it stays in
  its `.uml-render-*.tmp` placeholder, which the CLI names in a second error; later writes of that name leave it
  alone;
- a placeholder that someone else changed while the run held it is left in place, as is one the CLI cannot check.

See [Known differences](differences.md#image-names) for PlantUML's behaviour and the limits of the name comparison.

## Evidence

Features SRC-01 to SRC-08, SRC-12, ERR-05, ERR-06, ERR-12 in [features.md](../features.md) §1 and §16. Behaviour:
[spec/errors.md](../spec/errors.md) (sections 1 and 3), [spec/image-names.md](../spec/image-names.md) (names and clashes), and
[spec/sequence.md](../spec/sequence.md) §8 (pages).
