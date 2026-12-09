# java-uml-renderer: user guide

java-uml-renderer turns PlantUML-syntax diagram source into SVG, in pure Java, with no dependency beyond the JDK.
It exists so that the FHIR IG publisher and `org.hl7.fhir.core` can render the diagrams FHIR implementation guides
contain without bundling PlantUML. It is a clean-room implementation: its target is the output that PlantUML
1.2026.1 or later produces (the *oracle*), measured on a corpus of 1,730 diagram files from 232 FHIR IG
repositories, and it covers what that corpus uses rather than every feature PlantUML has.

This guide is for two readers:

- **IG authors** who write diagrams that the publisher renders. Start with the syntax page for your diagram type and
  read [Known differences](differences.md).
- **Developers** who embed the library or run its command line. Start with the [quick start](#quick-start-java-api)
  below and the [error model](error-model.md).

> Integration into the IG publisher and `org.hl7.fhir.core` has not happened yet (it waits for the owners to review
> the results with the other committers). Until it does, the publisher still renders with PlantUML; this guide
> describes the library as it stands in this repository.

## Contents

| Page | What it covers |
|-|-|
| [Sequence diagrams](syntax-sequence.md) | Participants, messages, activations, groups, notes, numbering, boxes |
| [Class and object diagrams](syntax-class-object.md) | Classes, members, relations, packages, notes, objects and maps |
| [Description diagrams](syntax-description.md) | Component, deployment and use case diagrams |
| [State diagrams](syntax-state.md) | States, composite states, pseudo states, concurrent regions |
| [Activity diagrams](syntax-activity.md) | The current syntax (`start`, `:action;`) and the legacy `(*)` syntax |
| [Mindmaps](syntax-mindmap.md) | `@startmindmap` |
| [Work breakdown structures](syntax-wbs.md) | `@startwbs` |
| [JSON and YAML](syntax-json-yaml.md) | `@startjson`, `@startyaml` |
| [Text and Creole](text-and-creole.md) | Inline formatting, line breaks, lists, tables, links, escapes |
| [Styling](styling.md) | `skinparam`, `<style>` blocks, themes, colours, gradients |
| [Preprocessor](preprocessor.md) | Variables, conditionals, procedures, `!include`, `!pragma`, `%date()` |
| [Icons, sprites and libraries](icons-and-libraries.md) | Open Iconic, sprites, the ArchiMate and Material libraries |
| [Pages and file names](pages-and-file-names.md) | Several blocks per file, `newpage`, output names |
| [Non-Latin text](non-latin-text.md) | CJK, Cyrillic, Arabic, Hebrew and other scripts |
| [Error model](error-model.md) | Issues, errors and warnings, line numbers, limits, the layout time budget |
| [Known differences](differences.md) | What differs from PlantUML's output, what is guaranteed, how it is measured |
| [Accepted losses](accepted-losses.md) | Diagrams that are deliberately not rendered, and what to do instead |
| [Cross-platform output and fonts](cross-platform-and-fonts.md) | Why text measurement depends on the host, and the built-in font metrics |
| [Reporting a problem](reporting-problems.md) | What to send when a diagram renders wrongly, with a template |
| [Hosting the renderer](hosting.md) | Recommended settings for the IG publisher and other hosts: time budgets, fonts, clock, ids, QA codes |

## Scope

**Rendered.** Every diagram type the corpus uses:

| Block | Diagram types |
|-|-|
| `@startuml` ... `@enduml` | sequence, class, object, component, deployment, use case, state, activity (current and legacy syntax) |
| `@startmindmap` ... `@endmindmap` | mindmap |
| `@startwbs` ... `@endwbs` | work breakdown structure |
| `@startjson` ... `@endjson`, `@startyaml` ... `@endyaml` | JSON and YAML data |

Inside `@startuml` the diagram type is not declared; the renderer works it out from the statements, the way PlantUML
does. The [syntax pages](#contents) list what each type accepts.

**Not rendered.** Salt (`@startsalt`), Gantt, timing, network, EBNF, regex, Ditaa, chronology, Chen ER, git, board,
files, math and LaTeX diagrams; emoji, LaTeX and AsciiMath in text; the C4, AWS and other standard libraries apart from
ArchiMate and Material; `!include` of a URL; any output format other than SVG. Each of these produces an error issue
and no image, never a crash or a partial drawing. [Accepted losses](accepted-losses.md) gives the exact messages and
workarounds.

## Quick start: Java API

The library is the module `org.hl7.fhir.uml.core` (Maven group `org.hl7.fhir.uml`, version `0.1.0-SNAPSHOT`, Java 17,
no runtime dependencies). The public API is in the package `org.hl7.fhir.uml`:

| Type | Role |
|-|-|
| `UmlRenderer` | Renders source text. Immutable and thread-safe: build one and share it. `render` never throws for any input. |
| `UmlRenderer.Builder` | Sets the include resolver, the limits, the text measurer, the clock that `%date()` reads, a total time budget and the id prefix. |
| `RenderRequest` | One source text and its name, plus optional per-request resolver, limits, clock, built-in font metrics, total time budget and id prefix. Immutable; each setter returns a copy. |
| `RenderResult` | The images (in source order) and the issues (in the order found). `hasErrors()` is true if any issue is an error. |
| `RenderedImage` | One SVG document: `name()` (the file name to write), `svg()` and `bytes()` (UTF-8). |
| `Issue` | One problem: `severity()` (`ERROR` or `WARNING`), `file()`, `line()` (1-based, 0 if unknown), `message()` and `code()`, a stable kind such as `IMAGE_NAME_REUSED` ([issue codes](error-model.md#issue-codes)). |
| `RenderBudget` | A total time budget shared by many renders, for example one IG build. |
| `IdPrefix` | How image ids are prefixed: `off()` (the default), `auto()` (from each image's name) or `of(value)`. |
| `IncludeResolver` | Your code that answers `!include`: `found(name, text)`, `notFound()` or `refused(reason)`. |
| `Limits` | Bounds on input size, expanded lines, include depth, elements, nesting, macro work, output size and layout time. |
| `Version` | `Version.get()` returns the library version string. |

A complete program (it compiles and runs as shown against the core jar):

```java
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.RenderedImage;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.Version;

public class QuickStart {
  public static void main(String[] args) throws Exception {
    // Shared include files, keyed by the path written after !include.
    Map<String, String> files = Map.of(
        "style.iuml", "skinparam shadowing false\n");

    IncludeResolver resolver = (includingFile, target) -> {
      String text = files.get(target);
      return text == null ? IncludeResolver.Result.notFound()
                          : IncludeResolver.Result.found(target, text);
    };

    UmlRenderer renderer = UmlRenderer.builder()
        .includeResolver(resolver)
        .limits(Limits.defaults().withLayoutBudget(Duration.ofSeconds(10)))
        .build();

    String source = String.join("\n",
        "@startuml",
        "!include style.iuml",
        "Patient -> Portal : sign in",
        "@enduml");

    RenderResult result = renderer.render(RenderRequest.of(source)
        .sourceName("login.plantuml")
        .builtInFontMetrics(true)
        .clock(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)));

    for (RenderedImage image : result.images()) {
      Files.write(Path.of(image.name()), image.bytes());
      System.out.println("wrote " + image.name());
    }
    for (Issue issue : result.issues()) {
      System.out.println(issue);
    }
    System.out.println("library " + Version.get() + ", errors: " + result.hasErrors());
  }
}
```

It prints `wrote login.svg` and `library 0.1.0-SNAPSHOT, errors: false`.

Points to know:

- **Source text, not bytes.** `RenderRequest.of` takes a decoded `String`. To decode file bytes the way the CLI does
  (UTF-8, byte-order mark dropped, malformed bytes replaced rather than rejected), use
  `org.hl7.fhir.uml.source.SourceText.decode(byte[])`.
- **The source name matters.** It names the images (`login.plantuml` gives `login.svg`), appears in every issue, and is
  passed to your resolver as the including file. The default is `diagram.puml`. See
  [Pages and file names](pages-and-file-names.md).
- **Image names are flat and portable.** A name never holds a separator, and no two names in one result are equal
  ignoring case and Unicode normalisation. A character some platform forbids in file names becomes `_`
  (`UseCase 1: ePRO` gives `UseCase 1_ ePRO.svg`), a Windows device name gets a `_` (`con_.svg`), each with a warning,
  and a name over 255 bytes in UTF-8 is an error ([Pages and file names](pages-and-file-names.md)).
- **A source can give images and errors at once.** Each `@start...` block is rendered on its own; a block with an error
  produces no image, and the other blocks are still drawn. Check `issues()` even when `images()` is not empty.
- **Per-request settings** replace the renderer's: `includeResolver`, `limits`, `clock`, `builtInFontMetrics`,
  `budget` and `idPrefix`. The
  renderer's own settings stay untouched, so one renderer can serve requests with different settings at the same time.
- **`builtInFontMetrics(true)`** measures text with tables bundled in the jar instead of the host's fonts, so text
  measurement no longer depends on the machine. Byte-identical SVG is verified for the tested configurations, not
  promised: the JDK's Unicode tables, a few maths functions and the wall-clock layout budget can still change a result.
  It is off by default because the default (JDK) measurement is the one that matches PlantUML's output most closely.
  See [Cross-platform output and fonts](cross-platform-and-fonts.md).
- **`clock`** is what `%date()` prints. It is read once per render and formatted in UTC. Pass a fixed clock for
  reproducible output (see [Preprocessor](preprocessor.md#the-date-built-in)).
- **`budget(RenderBudget)`** caps the time of all renders that share it, on top of each render's
  `Limits.layoutBudget`. See [Hosting the renderer](hosting.md).
- **`idPrefix(IdPrefix.auto())`** gives each image's ids (gradients, filters, entities) a prefix made from the image's
  name, so diagrams inlined in one page cannot pick up each other's gradients and filters. `IdPrefix.of("p")` uses your
  prefix; `off()`, the default, writes the ids PlantUML writes.
- `Builder.textMeasurer(...)` replaces the default JDK text measurement with your own implementation of
  `org.hl7.fhir.uml.text.TextMeasurer`; it must be deterministic and thread-safe. A request with built-in font metrics
  ignores it.

## Quick start: command line

The module `org.hl7.fhir.uml.cli` is a thin runner over the library. Each
[GitHub release](https://github.com/FHIR/java-uml-renderer/releases) has a standalone CLI jar with the library inside
(Java 17 or later):

```sh
java -jar java-uml-renderer-cli-<version>.jar render input/images-source/flow.plantuml -o out
```

The commands below use a source build instead. Build both jars with the Maven wrapper from the repository root (Java
17 or later):

```sh
./mvnw -q -DskipTests -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.cli -am package
```

The CLI jar of a plain build has no `Main-Class` entry and is not a fat jar, so put both jars on the class path (or add
`-Prelease` to the build for the standalone `org.hl7.fhir.uml.cli-<version>-jar-with-dependencies.jar`):

```sh
CP=org.hl7.fhir.uml.core/target/org.hl7.fhir.uml.core-0.1.0-SNAPSHOT.jar:org.hl7.fhir.uml.cli/target/org.hl7.fhir.uml.cli-0.1.0-SNAPSHOT.jar
java -cp "$CP" org.hl7.fhir.uml.cli.Main render input/images-source/flow.plantuml -o out
java -cp "$CP" org.hl7.fhir.uml.cli.Main --version     # prints: java-uml-renderer 0.1.0-SNAPSHOT
```

| Command | Effect |
|-|-|
| `render [options] <file...>` | Renders every block of each file to SVG files. |
| `--version` or `version` | Prints `java-uml-renderer <version>`. |
| `-h`, `--help` or `help` | Prints the usage, with every option and the default of every limit. |

The options of `render` may come anywhere after `render`, before or after the files, and apply to every file. A
repeated option keeps its last value. Without them each file is rendered with the library's default request, as
before these options existed.

| Option | Effect |
|-|-|
| `-o <dir>`, `--output <dir>` | Writes the SVG files to `dir` (default the current directory, created if missing). |
| `--built-in-font-metrics` | Measures text with the bundled font tables instead of the host's fonts: the request's `builtInFontMetrics(true)`. Off by default. See [Cross-platform output and fonts](cross-platform-and-fonts.md). |
| `--clock <instant>` | Fixes the instant `%date()` prints: the request's `clock(Clock.fixed(instant, UTC))`. The value is an ISO-8601 instant in the years 1583 to 9999, such as `2026-01-01T00:00:00Z`; an offset is allowed (`2026-01-01T01:00:00+01:00` is the same instant) and the date is still shown in UTC. Default: the `SOURCE_DATE_EPOCH` environment variable (whole seconds since 1970; an invalid value is a usage error) when it is set, else the system clock. |
| `--total-budget <duration>` | One `RenderBudget` for all files of the run together. Default: none. |
| `--id-prefix <mode>` | `off` (the default), `auto`, or a prefix of ASCII letters, digits, `_` and `-` that starts with a letter or `_`: the request's `idPrefix(...)`. |
| `--max-source-chars <n>` | `Limits.maxSourceChars` |
| `--max-expanded-lines <n>` | `Limits.maxExpandedLines` |
| `--max-expanded-chars <n>` | `Limits.maxExpandedChars` |
| `--max-id-chars <n>` | `Limits.maxIdChars` |
| `--max-include-depth <n>` | `Limits.maxIncludeDepth` |
| `--max-elements <n>` | `Limits.maxElements`, including JSON and YAML values |
| `--max-nesting-depth <n>` | `Limits.maxNestingDepth` for each supported diagram family |
| `--max-macro-depth <n>` | `Limits.maxMacroDepth` |
| `--max-macro-steps <n>` | `Limits.maxMacroSteps` |
| `--max-output-chars <n>` | `Limits.maxOutputChars` for each complete SVG |
| `--layout-budget <duration>` | `Limits.layoutBudget` |

Each limit option changes the corresponding setting of `Limits.defaults()`. The
[error model](error-model.md#limits) gives the defaults, the error messages and how the limits apply to each
diagram family. For example, a JSON or YAML block over `--max-elements` produces an error and no SVG.

Accepted option values are listed below.

- `<n>`: decimal digits only, for a number from 1 to 2,147,483,647. Leading zeros are allowed (`0010` is 10); a
  sign, a separator, a decimal point or an exponent is not.
- `<duration>`: either decimal digits (leading zeros allowed) followed by `ms`, `s` or `m` (`500ms`, `10s`, `2m`),
  or any text `java.time.Duration.parse` accepts, which is an ISO-8601 duration such as `PT1M30S`, `PT0.25S`,
  `PT2H` or `P1D`, upper or lower case, optionally signed (`+PT1S`). The resulting duration must be positive. Only
  size refuses a positive value: digits past 9,223,372,036,854,775,807, or a duration too large for a
  `java.time.Duration` (about 292 billion years). Any other one is accepted, and the library treats a budget too
  long to count in nanoseconds as about 73 years.
- `<instant>`: an ISO-8601 instant that `java.time.Instant.parse` accepts, in the years 1583 to 9999 (from
  `1583-01-01T00:00:00Z` to `9999-12-31T23:59:59.999999999Z`). `%date()` formats with a calendar that is Julian
  before October 1582 and leaves the call as text for instants it cannot hold, so the CLI refuses instants outside
  that range rather than print a date that differs from the instant given.

```sh
java -cp "$CP" org.hl7.fhir.uml.cli.Main render flow.plantuml -o out \
    --built-in-font-metrics --clock 2026-01-01T00:00:00Z --layout-budget 10s --max-elements 5000
```

- Issues go to standard error, one per line, as `file:line: error: message` or `file:line: warning: message` (the
  `:line` part is left out when the line is not known). A path under the folder the command started in is written
  relative to it, so a log does not show where that folder is; other paths are written as given.
- Exit status: `0` when every file rendered without an error, `1` when any issue is an error (an exceeded limit
  usually is; the [error model](error-model.md#limits) lists the cases that draw an image instead) or a file could
  not be read or written, `2` for a usage error: no arguments, an unknown command
  or option, an option without its value, or a value the option does not accept. A usage error renders nothing and
  names the option and the value, for example `--max-id-chars needs a positive whole number up to 2147483647, not '0'` or
  `--clock needs an ISO-8601 instant in the years 1583 to 9999, such as 2026-01-01T00:00:00Z, not '2026-01-01'`.
- `!include` is resolved relative to the including file and confined to the folder of the file named on the command
  line: a target outside it is refused with
  `Cannot include <target>: the file is outside the folder of the diagram`. Symbolic links are followed before that
  check.
- The text measurer and the include resolver are not options: the CLI uses the default (JDK) measurement unless
  `--built-in-font-metrics` is given, and always its own folder resolver. Use the Java API for a custom
  `TextMeasurer` or `IncludeResolver`.

## Security stance

The library treats every diagram as untrusted input:

- **No I/O from diagram content.** The library opens no file, makes no network connection, starts no process and
  reads or sets no system property. Every `!include` goes to the `IncludeResolver` you supply, so you decide what is
  reachable; the default resolver finds nothing. A URL include (`!include https://...`, `!includeurl`) is refused
  before your resolver is asked.
- **Bounded work.** `Limits` caps the source size, the expanded size, include depth, element count, nesting depth,
  macro depth and steps, output size and layout time. Exceeding a cap is an error issue and no image, never an
  exception or an unbounded computation. Defaults and messages are in the [error model](error-model.md#limits). A
  `RenderBudget` caps the time of many renders together.
- **Never throws, never prints.** `render` returns a result for any input; an unexpected internal failure (including
  a stack overflow) becomes an error issue starting `Internal error:`. The exceptions are an `OutOfMemoryError` or
  another JVM error, and an `Error` thrown by your own callbacks (an include resolver, a text measurer): they reach
  the caller, and a host should treat an `OutOfMemoryError` as fatal. Memory is bounded only indirectly, by the limits.
  Nothing is written to standard output or standard error.
- **Raw attribute values are checked.** The few SVG attribute values written without escaping (numbers, validated
  colours, fixed words) are checked against a safe alphabet; a value outside it stops the drawing with an internal
  error rather than reach the output.
- **SVG only, safe to inline.** The output is SVG 1.1 in UTF-8 with no DOCTYPE, no script and no reference to an
  external resource (no linked font, stylesheet or image); diagram links are `<a>` elements. Text is escaped. A link whose scheme is not allowed (for example `javascript:`) is written with an empty
  `href` and the original target kept only as the tooltip. Icons are embedded as `<image>` elements with
  `data:image/svg+xml;base64,...` URIs; a downstream HTML sanitiser that strips `<image>` elements or `data:` URIs would
  drop the icons but keep boxes and text (see [Known differences](differences.md#output-structure-consumers-should-know)).
- **Thread safety.** A built `UmlRenderer` is immutable; the only static state is caches of bundled resources and a
  per-render sprite scope that is cleared before `render` returns.

## Determinism

With the same request, the same library version and the same text measurement, the output is byte-for-byte the
same: numbers are formatted in a fixed way and element order and ids do not depend on timing or hash order.
Two inputs can change the bytes between runs or machines:

- **The clock**, through `%date()`. Pass a fixed `Clock` (CLI: `--clock`, or the `SOURCE_DATE_EPOCH` environment
  variable) to make it stable.
- **The host's fonts**, in the default mode. Text widths come from the JDK's font machinery, which depends on the fonts
  installed and on the operating system, and every position that follows from a text width follows suit. Turn on
  `builtInFontMetrics(true)` (CLI: `--built-in-font-metrics`) for output that does not depend on the host's fonts (verified so far on one host; the
  comparison across operating systems is pending). See
  [Cross-platform output and fonts](cross-platform-and-fonts.md).

The layout time budget is wall-clock time, so a slow machine can reach it where a fast one does not. A class, object,
description, state or legacy activity diagram then gives an error rather than another layout, wherever the deadline
passes ([error model](error-model.md#the-layout-time-budget)). No corpus diagram comes near the default budget.

## Where this guide comes from

Every statement here was taken from this repository's code, behaviour specifications (`docs/spec/`), feature grid
([features.md](../features.md)) and decision records (`docs/decisions/`), and every diagram example was rendered with the
library before it was written down. [Decision 1401](../decisions/1401-user-documentation.md) records how.
