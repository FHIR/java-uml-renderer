# Reporting a diagram that renders wrongly

A good report lets a maintainer reproduce the problem in minutes and decide quickly whether it is a bug, a known
difference or an accepted loss. This page says what to include, how to cut a diagram down to a small reproduction,
how maintainers sort reports, and ends with a checklist and a template.

## Before you report

1. **Read the issues first.** A missing image almost always comes with an error that names the line
   ([Error model](error-model.md)). With the CLI, issues are printed on standard error.
2. **Check the known lists.**
   - [Accepted losses](accepted-losses.md): Salt, C4 and other non-bundled libraries, and URL includes are errors on
     purpose.
   - [Known differences](differences.md): graph diagrams are not arranged like PlantUML's, and output depends on the
     host's fonts.
   - The "Not supported" section of the page for your diagram type, for example
     [Sequence diagrams](syntax-sequence.md#not-supported-and-what-happens).
3. **Try the latest build.** Many differences are fixed one at a time.

If it is on a known list but matters to your IG, report it anyway and say why: scope is set by evidence of use.

## What to include

| Item | Why | How to get it |
|-|-|-|
| **The diagram source**, exactly as it is in your IG | Whitespace, line endings and the order of lines matter | Attach the file rather than pasting it, so tabs and line endings survive |
| **Every included file** | An error in an include is reported on the diagram; the include may be the cause | Attach each file with its path relative to the diagram |
| **How it was rendered** | Options change the output | The CLI command line, or for the Java API the request options: `sourceName`, `builtInFontMetrics`, any non-default `Limits`, a custom `TextMeasurer`, `IncludeResolver` or `Clock` |
| **The library version** | To reproduce on the same code | `Version.get()` in Java, or `--version` with the CLI (prints `java-uml-renderer 0.1.0-SNAPSHOT` or similar); add the commit if you built it yourself |
| **Host and JDK** | Text widths depend on them in the default mode ([Cross-platform output and fonts](cross-platform-and-fonts.md)) | Operating system and version, processor architecture, `java -version` output |
| **What you got** | The actual result | The SVG files produced and the full list of issues (`RenderResult.issues()`, or the CLI's standard error and exit code) |
| **What you expected** | To know what is wrong | A sentence ("the label `0..*` is missing", "the arrow points up, the source says `-down->`"), plus a screenshot marked up if it helps |
| **PlantUML's output, if you have it** | The target the renderer is compared with | The SVG PlantUML produced, and how: PlantUML's version, the operating system, the command line, whether it ran with network access, and whether it was the IG publisher or a direct run |

PlantUML's output is welcome but not required; a maintainer can produce it from your source. Do **not** include
PlantUML source code, code from its issue tracker or forum, or text copied from its documentation: this project is a
clean-room implementation and its maintainers may not read them (plan §2). Describing what PlantUML *draws* is fine.

## Finding the feature ID

Each supported construct has an ID in the [feature grid](../features.md), such as `SEQ-12` or `CLS-04`, and each page
of this guide lists the IDs it covers in its Evidence footer. To find the right one:

1. Open the syntax page for your diagram type and find the construct in its tables; note the feature ID beside it or in
   the page's Evidence footer.
2. Or search [features.md](../features.md) for a keyword from your line (`activate`, `lollipop`, `skinparam`). Sections
   are by diagram type: §6 sequence, §7 class, §8 object, §9 component, deployment and use case, §10 state, §11 and
   §12 activity, §13 mindmap, WBS, JSON and YAML; and cross-cutting: §1 source handling, §2 preprocessor, §3 text and
   Creole, §4 colour and styling, §5 common furniture, §15 SVG output and §16 API, errors and security.
3. If nothing fits, say so; that is useful information too.

## Making a minimal reproduction

A ten-line diagram gets fixed sooner than a three-hundred-line one. Work on a copy:

1. Render the copy and confirm it still shows the problem.
2. Remove a chunk (half the classes, a group of messages, a package), render again, and keep the removal if the problem
   is still there; otherwise put it back and try a different chunk.
3. Inline the includes: replace each `!include` with the lines it brings in, then cut those down too.
4. Remove styling (`skinparam`, `<style>`, `!theme`, colours) unless the problem is about styling.
5. Shorten labels to a word or two, unless the problem is about wrapping or width.
6. Stop when removing anything more makes the problem go away.

With the CLI each step is one command (the class path is described in the [README](README.md#quick-start-command-line)):

```sh
java -cp core.jar:cli.jar org.hl7.fhir.uml.cli.Main render repro.puml -o out
```

The exit code is 0 when every block rendered, 1 when there was an error, and 2 for a usage problem; issues are on
standard error. A reproduction such as

```plantuml
@startuml
class Order
class Item
Order "1" *-- "many" Item : contains
@enduml
```

is ideal: one idea, nothing else. If the problem only appears with your fonts, say so and attach the output of both
modes (default and `builtInFontMetrics(true)`).

## How maintainers sort a report

Every report is reproduced on the reported version, then placed by the first tier that fails. The tiers are the ones
the whole corpus is measured with ([Known differences](differences.md#how-the-gap-is-measured)):

| Tier | Question | Typical report |
|-|-|-|
| **T0, outcome** | Does PlantUML draw an image where this renderer reports an error, or the other way round? Are the image names and the error line the same? | "Error on a diagram PlantUML renders", "wrong file name", "error reported on the wrong line" |
| **T1, content** | Is any text, link, element, connection, colour or font style missing, added or changed? | "Label missing", "link not clickable", "arrow head wrong", "text not bold" |
| **T2, geometry** | Is the layout wrong? For sequence, activity, mindmap, WBS, JSON and YAML: positions and canvas size compared with PlantUML's. For graph diagrams: direction, hints, ranks forced by `-` links, containment, overlaps and edges through nodes. | "Participants in the wrong order", "note overlaps a class", "`-left->` drawn to the right" |
| **T3, appearance** | Does it look different at a glance, although content and layout are right? | "Colours look paler", "extra blank margin" |

Then the report is matched against what is already known:

- **An accepted loss or a listed exception** (`testdata/corpus/baseline/exceptions.md`) is answered with the reason
  and, where there is one, a workaround.
- **A graph diagram whose rows are ordered differently** but which keeps every constraint is expected behaviour
  ([Known differences](differences.md#graph-diagrams-same-constraints-not-same-coordinates)) unless it breaks one of
  the constraints or hurts readability badly.
- **Anything else is a bug.** The maintainers look up the feature ID and its behaviour specification in `docs/spec/`,
  turn the reproduction into a small feature case under `testdata/features/` with PlantUML's output stored beside it,
  and fix the renderer until the case passes at the failing tier. The release bar (plan §5) weighs the tiers: T0 on
  every file, T1 on at least 99%, T2 on at least 95% of rule-based files and on every graph file that is not a listed
  exception, and a human review of a sample for appearance; the T3 measure itself is tracked, not a gate.

## Checklist

- [ ] I read the issues the renderer reported.
- [ ] It is not covered by [Accepted losses](accepted-losses.md) or [Known differences](differences.md), or I explain
      why it matters anyway.
- [ ] The diagram source and every included file are attached.
- [ ] I said how it was rendered (CLI command or request options).
- [ ] I gave the library version, operating system, architecture and `java -version`.
- [ ] I attached what I got (SVG and issues) and described what I expected.
- [ ] If I have PlantUML's output, it is attached with its version and how it was made.
- [ ] I cut the diagram down as far as I could.
- [ ] I named the feature ID, or said I could not find one.
- [ ] Nothing in the report is copied from PlantUML's source code, issues, forum or documentation.

## Template

````markdown
### Summary
<one sentence: what is wrong>

### Tier (if you can tell)
T0 outcome / T1 content / T2 geometry / T3 appearance

### Feature ID
<e.g. SEQ-12, or "not found">

### Reproduction
Source (`repro.puml`):
```
@startuml
...
@enduml
```
Included files: <none, or each file with its relative path>

### How it was rendered
- CLI: `java -cp ... org.hl7.fhir.uml.cli.Main render repro.puml -o out`
  or Java API options: sourceName=..., builtInFontMetrics=..., limits=..., resolver=...
- Library version: <Version.get() or --version output; commit if self-built>
- Host: <OS and version, architecture>
- JDK: <java -version output>

### Actual
<issues printed or returned, exit code, attached SVG files>

### Expected
<what should be there; screenshot if useful>

### PlantUML output (optional)
<attached SVG; PlantUML version, OS, command line, network access yes/no, publisher or direct run>
````

## Evidence

[plan.md](../plan.md) §2 (clean-room rules), §5 (tiers) and §4 (test data); [testdata/README.md](../../testdata/README.md)
(feature case layout); [features.md](../features.md) (section numbers as of this writing); the CLI's `Main` and
`Version` for the version string and exit codes.
