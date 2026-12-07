# Hosting the renderer (the IG publisher and other hosts)

This page is for code that embeds the library in a long-running process, such as the FHIR IG publisher. It collects
the settings that keep such a host safe, reproducible and fast. All of them are opt-in, because the defaults keep the
output closest to PlantUML's.

## Call the library, not the command line

Render in-process through `UmlRenderer`, not by running the CLI:

- **The host keeps every file access.** The library opens no file and has no network, process or environment access.
  The host reads each source (through `ManagedFileAccess` in the FHIR Java stack) and passes the text in a
  `RenderRequest`. It answers `!include` through its own `IncludeResolver`, which is where its allowed folders and
  file-access policy apply. It writes the returned `RenderedImage` bytes itself.
- **Structured results.** Issues come back as values with a severity, line and [code](error-model.md#issue-codes),
  not as text to parse. The host can check image names across a whole IG, which a single run cannot.

## Recommended settings

```java
RenderBudget total = RenderBudget.startingNow(Duration.ofMinutes(5));      // the whole IG build
Clock clock = sourceDateEpoch != null                                       // e.g. from SOURCE_DATE_EPOCH
    ? Clock.fixed(Instant.ofEpochSecond(sourceDateEpoch), ZoneOffset.UTC)
    : Clock.systemUTC();
UmlRenderer renderer = UmlRenderer.builder()
    .includeResolver(igIncludeResolver)                                     // the host's file policy
    .limits(Limits.defaults().withLayoutBudget(Duration.ofSeconds(10)))     // per source file
    .budget(total)
    .clock(clock)
    .idPrefix(IdPrefix.auto())
    .build();
RenderResult r = renderer.render(RenderRequest.of(text).sourceName(fileName).builtInFontMetrics(true));
```

| Setting | Why |
|-|-|
| `builtInFontMetrics(true)` | Text is measured with tables bundled in the jar. AWT and the system font libraries are never loaded into the host's JVM, and measurement no longer depends on the machine's fonts. Line breaks and box sizes can differ slightly from PlantUML's ([Cross-platform output and fonts](cross-platform-and-fonts.md)). |
| A tighter `Limits.layoutBudget` | The default is 30 s per source file. No corpus file needs more than a fraction of a second. |
| `budget(RenderBudget)` | A cap on the time for all renders together, so a hostile IG cannot multiply the per-file budget by its number of diagrams. Once it runs out, every render reports `TOTAL_TIME_BUDGET_EXCEEDED` and draws nothing. |
| A fixed `clock` | `%date()` prints it, so a rebuild gives the same bytes. `SOURCE_DATE_EPOCH` is the usual source of a build time; the CLI reads it itself, but the library reads no environment. |
| `IdPrefix.auto()` | Each image's ids (gradients, filters, entities) carry a prefix made from its name, so several diagrams inlined in one page cannot pick up each other's gradients and filters. It is stable across runs. |
| Other `Limits` | The defaults bound source size, expanded lines and characters, include depth, elements, nesting, macro work, ids and output size. Lower them if the host's memory is small. |

## Out of memory

`render` contains every failure of a render as an issue except an `OutOfMemoryError` (or another JVM error but a stack
overflow). That error reaches the host, which should treat it as fatal: the JVM may be in a damaged state. Memory is
bounded only indirectly, by the limits above.

## Reporting issues as QA messages

Map `Issue.code()` to the host's QA levels. The message wording may change; the codes are stable. In particular:

| Code | Suggested QA level |
|-|-|
| `IMAGE_NAME_REUSED` (an image generated more than once in one source; the later one wins) | error |
| `IMAGE_NAME_CHANGED` (characters not allowed in file names on every platform were replaced) | warning; the page that includes the image may need the new name |
| `IMAGE_NAME_TOO_LONG`, `TIME_BUDGET_EXCEEDED`, `TOTAL_TIME_BUDGET_EXCEEDED`, `INTERNAL_ERROR` | error |

Image names are unique within one result. Two source files can still give the same image name, which only the host
can see.
