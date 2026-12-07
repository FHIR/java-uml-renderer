# Cross-platform output and fonts

The same diagram can produce slightly different SVG on two machines. This page explains why, what stays the same,
and how to make text measurement independent of the host when you need it.

## Why output depends on the machine

Almost every position in a diagram follows from the width of some text: a box is as wide as its label, a participant
is placed after the one before it, a canvas is as large as what it holds. By default the renderer measures text the
way PlantUML does, with the JDK's font machinery and the fonts installed on the host (plan D7). That is what lets it
match PlantUML's output on the same machine. It also means:

- A different operating system, a different set of installed fonts or a different JDK version can measure the same
  label a fraction of a pixel wider or narrower.
- Every position that depends on that width moves with it, so the SVG bytes differ, even though the content (the text,
  links, elements and connections) is the same.
- Scripts the requested font does not cover are measured with whatever font the JDK falls back to on that host, which
  differs most between systems ([Non-Latin text](non-latin-text.md)).

PlantUML behaves the same way, which is why a diagram's appearance in an IG can already change between a
contributor's laptop and the build server. The renderer does not add new variation in this mode; it inherits the
host's.

What never depends on the host: which images are produced and their names, the issues reported, the text and the links
in the SVG, the element order and ids, and the formatting of numbers. Only measured sizes and the positions that follow
from them change.

## Built-in font metrics: host-independent measurement

Set the request option to measure with tables bundled in the library instead of the host's fonts (decisions 1395 and
1396):

```java
RenderResult result = UmlRenderer.builder().build()
    .render(RenderRequest.of(source).builtInFontMetrics(true));
```

- The option is per request; one renderer can serve requests with and without it at the same time. It applies to
  every block of the source and to included files, and takes precedence over a custom `TextMeasurer` on the builder
  for that request.
- It is `false` by default. There is no source directive for it: it is chosen by the program that calls the
  library. The CLI sets it with `--built-in-font-metrics` ([command line](README.md#quick-start-command-line)).
- In this mode the renderer does not use the JDK's font or graphics classes at all, so it also works on a JVM that
  has only the `java.base` module.

### What it guarantees

What is guaranteed is host-independent font measurement: every text width, line height, ascent and descent comes
from the bundled tables, never from the host's fonts (decision 1405). Byte identity of the whole SVG is verified, not
promised. For the same request and library version, with a fixed clock and the same include inputs and limits, the
SVG was byte-for-byte the same in the tested configurations:

- from run to run;
- in separately launched JVMs of one JDK with other default locales (German, Turkish, Thai with Thai digits, Arabic
  with Arabic-Indic digits and Japanese with a non-UTF-8 default encoding) and time zones (four were checked);
- on a JVM with only `java.base`;
- across concurrent requests on one renderer.

What is not guaranteed: the preprocessor's `%upper` and `%lower` and the parsers' letter, digit and whitespace classes
use the running JDK's Unicode tables, so a character one JDK version knows and another does not can give different
output; seven drawing calls to `Math.sin`, `cos`, `tan` and `atan2` are not yet audited for last-bit differences
between hosts; and the layout time budget is wall-clock time, so equal limits can end one run in a timeout and not
another.

Those checks were made on one host. Whether the bytes are also identical on **Linux and Windows** is the subject of
[decision 1397](../decisions/1397-cross-platform-readiness.md). The tooling is in place: every corpus run in this mode
records the SHA-256 of each SVG, and a comparison tool fails if any image differs between two hosts. The comparison
itself is **readiness-blocked** until the owners run the corpus on those systems. Until then, cross-host identity is
the design goal, not a measured result. The same comparison would show a last-bit difference in the maths
functions above.

`%date()` still prints the clock. Pass a fixed `Clock` (`UmlRenderer.builder().clock(...)` or
`RenderRequest.clock(...)`, or the CLI's `--clock <instant>`) as well if your diagrams use it.

### What it measures with

The tables are derived from two open font families, DejaVu 2.37 and Liberation 2.1.5. The font a diagram asks for
picks the table:

| Font name in the diagram | Measured as |
|-|-|
| `sans-serif` (the default), `sans`, `DejaVu Sans` | DejaVu Sans |
| `monospace`, `mono`, `Courier`, `Menlo`, `DejaVu Sans Mono` | DejaVu Sans Mono |
| `Arial`, `Helvetica`, `Helvetica Neue`, `Liberation Sans` | Liberation Sans |
| `serif`, `Times`, `Times New Roman`, `Liberation Serif` | Liberation Serif |
| `Courier New`, `Liberation Mono` | Liberation Mono |
| Any other name | DejaVu Sans |

Names are matched without regard to case and quotes. Bold and italic have their own tables. Widths are added character
by character: there is no kerning, no ligatures and no shaping. A character the tables do not cover is one em wide
(right for most Chinese and Japanese characters), and a combining mark from the standard combining blocks is zero
wide.

The SVG is unchanged in every other respect. It still names the font the diagram asked for, not DejaVu or Liberation,
and embeds no font. A viewer draws the text with its own fonts, so text can be drawn a little wider or narrower than
the space laid out for it; each text element carries the measured width as `textLength`, which keeps it in its box.
The one visible change is in the small letters drawn inside class stereotype circles and activity connectors: they are
drawn from outlines bundled with the tables.

### What it costs

The built-in tables are not the fonts PlantUML measured with, so output moves away from PlantUML's. The maintainers
rendered the whole corpus both ways on the same host (decision 1396):

| Files (of 1,699) | Default mode | Built-in metrics |
|-|-:|-:|
| T0, outcome | 1,699 | 1,699 |
| T1, content | 1,696 | 1,634 |
| T2, geometry | 1,658 | 836 |
| T3, appearance | 1,010 | 175 |
| Mean appearance score | 0.809 | 0.652 |

These figures were measured before decision 1434 reworded the drawn warning banners; the default mode's T1 has been
1,647 since (49 banner files accepted).

- **Graph diagrams** (class, object, component, state and the like) keep their geometry result (T2 718 against 717 of
  758): their layout is checked on constraints, which do not depend on exact widths.
- **Rule-based diagrams** (sequence, activity, mindmap, JSON and YAML) almost all lose T2 (900 against 79 of 901),
  because that tier compares positions to within 2 px and any change in a text width moves them. The pictures are not
  broken; they are spaced slightly differently.
- **T1 loses 62 files.** T1 compares font sizes and line breaks as well as text, and in some diagrams those follow
  from measured widths (a diagram scaled to a maximum width, for example). The decision does not break the 62 down.

A rerun with the final T3 metric and ratchet ([decision 1397](../decisions/1397-cross-platform-readiness.md),
validation) gave T3 1,014 in the default mode and 177 with built-in metrics; T0, T1 and T2 were unchanged.

T0 to T3 are explained in [Known differences](differences.md#how-the-gap-is-measured).

## How the maintainers' results record the machine

The conformance results in this documentation were measured on one machine, and they depend on it in the default
mode. The committed corpus baseline (`testdata/corpus/baseline/scorecard.json`) records the platform it was measured
on (decision 1421; re-approved with it on 2026-12-05, with no change to any result): the operating system name and
version (macOS 27.2.1), the processor architecture (aarch64), the Java vendor and version (Microsoft 21.0.6), the
version of PlantUML that made the reference output (1.2026.10) and a fingerprint of the fonts it saw, and a host id
computed from the parts that decide text measurement. An older baseline without a host id is still read and matched by
the older rule, and the comparison tool says so. Results from another machine (decision 1397) are checked in two
parts. T0 and T1 must be identical to the committed baseline, file by file. T2 and T3 are checked against a baseline
recorded for that machine's host id, `testdata/corpus/baseline/hosts/<host id>.json`, when one exists; without one they
are reported and not failed, and the tool says no baseline exists for that host. In both cases the check writes a
candidate baseline for that host to `org.hl7.fhir.uml.conformance/target/conformance/host-baseline-<host id>.json` and
leaves the committed files alone; only an approval by the maintainers (`--approve-host`) writes the per-host file. The
platform information names no user, home directory or machine.

The appearance score (T3) is compared only on the same raster host: the same operating system and version,
architecture, Java version and vendor, Batik version and installed font families. Its tolerance is a fixed 0.001 below
the stored score, rounded down first to the scorecard's grid of four decimals or the threshold's own, at most twelve
(decision 1428); repeated runs on one machine give identical scores. What the raster host does not record is the
system's font rasteriser itself (on Linux, for example, a FreeType or hinting update). After such an update the
corpus check fails with `dropped T3` on that host's own baseline while our SVG digests are unchanged. That signature
means the rasteriser changed, not the renderer: the maintainers then re-approve that host's baseline after review. The
band is the same on every host; the fixed 0.001 band of decision 1428 already absorbs a drift of up to 0.001.

## Which mode to use

| You need | Use |
|-|-|
| Output as close as possible to what PlantUML produced on the same machine | The default |
| Text measurement that does not depend on the machine (reproducible builds, golden-file tests, caching by digest; byte identity verified for the tested configurations) | `builtInFontMetrics(true)` |
| A JVM without the `java.desktop` module, or a headless container with no fonts installed | `builtInFontMetrics(true)` |
| A host process such as the IG publisher, which should not load AWT and the system font libraries | `builtInFontMetrics(true)` ([Hosting the renderer](hosting.md)) |

The conformance results in this documentation are for the default mode, and that mode is what the maintainers keep
comparable with PlantUML.

## Evidence

For a repository test run, search the Maven or CI log for `FONT-EVIDENCE ` anywhere on a line. Failing font-dependent tests
record the host fingerprints and the measured values alongside their asserted geometry or stored SVG values.
Each affected module writes details under `target/font-evidence/`. See
[decision 1419](../decisions/1419-font-dependent-test-evidence.md) for the log format.

The repository's CI keeps testing every module after a failed test. It writes test output to files rather than to the
Maven log, and a separate step, "Show font evidence", prints the `FONT-EVIDENCE ` lines of the core, CLI and conformance
modules from those files into the job log; search the CI log for that string. Each run uploads the Maven log and the
modules' surefire reports (including the test output files) and `target/font-evidence/` folders as the
`test-evidence-attempt-<n>` workflow artifact, and still fails when any test fails. CI on Linux fails until the
cross-platform work is done, because the expected values were measured on macOS. See [decision
1429](../decisions/1429-ci-evidence-and-gate.md).

Work package 7.4 and D7 in [plan.md](../plan.md);
[spec/font-metrics.md](../spec/font-metrics.md) sections 1 to 4 and 6;
[decision 1395](../decisions/1395-font-metrics-design.md), [decision 1396](../decisions/1396-font-metrics-implementation.md)
(implementation, verification and the corpus comparison);
[decision 1397](../decisions/1397-cross-platform-readiness.md) (cross-platform readiness, readiness-blocked);
[decision 1421](../decisions/1421-platform-information-in-the-baseline.md) (platform information in the baseline);
`THIRD-PARTY-NOTICES.md` (DejaVu and Liberation attribution).
