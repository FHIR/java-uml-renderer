# 1423 CLI options for built-in font metrics, limits and a fixed clock

Date 2026-12-05. Implements item 8 of [decision 1414](1414-owner-answers-after-m7.md): the library API stays as it
is for the first release, and the CLI exposes built-in font metrics, the `Limits` settings and a fixed clock. The
core module is unchanged; every option maps to a request setting the library already has.

## What the library offers

- `RenderRequest.builtInFontMetrics(boolean)` (decisions 1395, 1396).
- `RenderRequest.limits(Limits)`, with eleven `Limits` settings, each with a `with...` method: ten whole-number
  limits and `layoutBudget`, a `Duration` (decisions 1400, 1411, 1416 for `maxIdChars` and the budget).
- `RenderRequest.clock(Clock)`. The clock is read by `%date()` only: one instant per render, formatted in UTC
  (decision 1346). The layout budget and the macro time check use `System.nanoTime`, not the clock, so a fixed
  clock does not make a time-limited run deterministic. That is the only fixed-clock input, and the CLI exposes
  exactly it.

## Options

| Option | Request setting |
|-|-|
| `--built-in-font-metrics` | `builtInFontMetrics(true)`; off by default |
| `--clock <instant>` | `clock(Clock.fixed(instant, ZoneOffset.UTC))`; the value is read with `Instant.parse` (ISO-8601, `Z` or an offset) |
| `--max-source-chars`, `--max-expanded-lines`, `--max-expanded-chars`, `--max-id-chars`, `--max-include-depth`, `--max-elements`, `--max-nesting-depth`, `--max-macro-depth`, `--max-macro-steps`, `--max-output-chars` `<n>` | the `Limits` setting of the same name, on `Limits.defaults()` |
| `--layout-budget <duration>` | `Limits.withLayoutBudget` |

- **Names.** Each limit option is the `Limits` accessor name in lower case with hyphens (`maxIdChars` is
  `--max-id-chars`, `layoutBudget` is `--layout-budget`). `--clock` follows `RenderRequest.clock`.
  `--built-in-font-metrics` follows `builtInFontMetrics`, with "built-in" spelled as in the user guide.
- **Values.** `<n>` is decimal digits only, 1 to 2,147,483,647: no sign, no separator, no exponent. `<duration>`
  is a whole number with the unit `ms`, `s` or `m`, which covers the realistic range and reads like the defaults
  in the usage (`[30s]`), or an ISO-8601 duration as `Duration.parse` reads it (`PT1M30S`, `PT0.25S`), for other
  values. Zero and negative values are refused. Hours and days need the ISO form (`PT2H`, `P1D`), which avoids a
  second meaning of `m`. The CLI checks the values itself, so its messages name the option, not the `Limits` field.
- **Errors.** A missing or invalid value is a usage error: exit status 2, nothing rendered, one line on standard
  error that names the option, what it takes and the value given, for example
  `--max-id-chars needs a positive whole number up to 2147483647, not '0'` (wording as of the review fixes). Without a value the line ends after what the option takes.
  This matches the existing `-o needs a directory`. The `--option=value` form is not accepted; it is an unknown
  option, as before.
- **Placement and repetition.** As with `-o`, options can appear anywhere after `render`, apply to every file,
  and a repeated option keeps its last value. Limit options accumulate: `--max-elements 7 --max-id-chars 9` changes
  both settings.
- **Defaults unchanged.** Without the new options the CLI builds the request exactly as before. It does not call
  `limits`, `clock` or `builtInFontMetrics`, so existing invocations give the same bytes. `--help` lists every
  option. It prints each limit's default from `Limits.defaults()`, so the usage cannot drift from the library.

## Tests

`org.hl7.fhir.uml.cli.MainOptionsTest` (new, 30 tests). Before this change, every test that passes one of the new
options fails, because the CLI rejected the option with exit status 2.

- `withoutOptionsTheRequestIsTheLibraryDefault`: the CLI's bytes equal the library's default request. This is a
  regression guard, and it passes before and after.
- `builtInFontMetricsMeasuresWithTheBundledTables`: with the flag the bytes equal the library's built-in request
  and differ from its JDK request for a text-heavy class diagram.
- `aFixedClockMakesTheDateReproducible`: a `%date("yyyy-MM-dd HH:mm:ss")` footer gives byte-identical output across
  runs and equals the library's fixed-clock request. An offset instant gives the same bytes, and another instant
  prints its own date.
- `eachLimitOptionSetsItsLimit` (eleven cases): each source renders with the defaults. With a low value of its
  option, it fails with that limit's typed error, exit status 1, and no SVG.
- `everyLimitsSettingHasAnOptionThatSetsExactlyIt`: the number of options equals the number of `Limits.with...`
  methods. Each option sets its own field and leaves the others unchanged.
- `durationsAndCountsParse`, `invalidCountsAreUsageErrors` (ten options), `invalidDurationsAndInstantsAreUsageErrors`:
  accepted and refused values, exact messages, exit status 2 and no output.
- `optionsCombineAndApplyToEveryFile`, `aRepeatedOptionKeepsItsLastValue`, `helpListsEveryOptionWithItsDefault`.

## Documentation

The user guide's command-line section, the [error model](../user/error-model.md#limits),
[cross-platform output and fonts](../user/cross-platform-and-fonts.md) and the [preprocessor](../user/preprocessor.md)
page no longer say that the CLI lacks these settings. The error model's `maxElements` row quoted only the mindmap and
WBS message. It now lists the three messages, which depend on the diagram type the block is read as.
[spec/font-metrics.md](../spec/font-metrics.md) §1 no longer says that CLI flags do not select the mode.

## Verification

On 2026-12-05, at base `a1c7529d`, on macOS arm64 with JDK 21 and Maven 3.9.11 (wrapper). The full `./mvnw verify`
passed with 1,196 core tests (17 skipped), 45 CLI tests (15 before: 14 in `MainTest`, 1 in `CoreJarContentsTest`)
and 149 conformance tests (12 skipped). The corpus was not run: the core is unchanged, and so is the CLI's default
request. No oracle was run.

## Review fixes

Two independent reviews (Sol 6.2 and Opus 5.5) found no blockers and confirmed that all eleven `Limits` settings
have an option. Fixed:

- **Not every exceeded limit is an error.** A CLI run checked each limit option on sequence, class, state, object,
  use case, activity, legacy activity, mindmap, WBS, JSON and YAML sources. The findings:
  - A JSON or YAML block over `--max-elements` is drawn as `Your data does not sound like JSON data` (or
    `YAML data`), with no issue and exit status 0. The reader stops at the limit (`DataBlock`).
    `DataRenderer`'s `The diagram has too many elements` error (line 0) is the drawing's own check. It was not
    in the table.
  - With a 1 ns budget, JSON and YAML blocks are still drawn, which matches the error model's budget table.
  - `maxOutputChars` is not read by activity (current syntax), mindmap, WBS, JSON or YAML blocks.
  - `maxNestingDepth` is not read by mindmap, WBS, JSON or YAML blocks.

  The error model's limits table and a new list after it state this. The usage and the README's exit-status line
  now say "usually" and point to it. The library is unchanged. Whether these types should read the limits is a
  follow-up.
- **Host-dependent assertion removed.** The built-in metrics test no longer asserts that the bytes differ from the
  JDK measurement. On a host whose SansSerif is DejaVu 2.37 the two can be equal. The test now asserts that the
  parsed flag sets `builtInFontMetrics()` on the request, wherever it appears. It still asserts equality with the
  library's built-in render. To make that possible, argument parsing moved into `Main.parseRender`, which returns
  the files, the output folder and the request settings, or the usage error. The other new tests were checked for
  host dependence. `%date()` formats with `Locale.ROOT` in UTC. The limit messages and sizes do not depend on
  fonts. The remaining byte comparisons are against the library in the same JVM.
- **Clock range.** `%date()` formats with `SimpleDateFormat`. Its calendar is Julian before 15 October 1582, so
  `0001-01-01T00:00:00Z` printed `0001-01-03`. Its `Date.from` cannot hold an instant such as `+300000000-01-01`,
  and the call was then left as text with exit status 0. `--clock` now accepts the years 1583 to 9999 only, from
  `1583-01-01T00:00:00Z` to `9999-12-31T23:59:59.999999999Z`. That range prints the instant's own date with
  four-digit years. Anything else is a usage error, and the message names the range. Tests cover both bounds,
  their neighbours and the two reported values.
- **Value grammar.** Leading zeros are stripped before the length check, so `0000000001` and `00000000001` both
  give 1. Size is the only reason a positive value is refused.
  - A count above 2,147,483,647 is refused. The message now says "up to 2147483647".
  - Any text that `Duration.parse` reads is accepted, including `+PT1S`. The positivity check applies to the parsed
    result, so `-PT-1S` is one second.
  - Digits with a unit are refused only past `Long.MAX_VALUE`, or for minutes past `Duration`'s range.
    `1000000000000000000ms` is accepted, and the library caps it (decision 1416). A test renders sequence, class,
    activity, mindmap and JSON sources with that budget.

  The README states the grammar exactly.

New tests: `theClockAcceptsTheYears1583To9999`, `jsonAndYamlBlocksDrawOverTheElementLimitAndTheLayoutBudget` (it
pins the library behaviour the docs describe), `aLayoutBudgetPastTheLibraryCapStillRenders`, and more cases in
`durationsAndCountsParse`. `MainOptionsTest` now has 33 tests.

Review verification used the same base, host and toolchain. The full `./mvnw verify` passed with 1,196 core tests
(17 skipped), 48 CLI tests and 149 conformance tests (12 skipped).

## Follow-ups for the final docs pass

- `docs/features.md` API-06 (the command line runner): note the new options and this decision.
- Handover code map: `MainOptionsTest` beside `MainTest` for the CLI module.
- AGENTS.md test counts: the CLI's is still 7 there; it is 48 now (see the review fixes' verification).
- Library follow-up, not documentation: decide whether JSON/YAML blocks should report `maxElements` as an error,
  and whether activity, mindmap, WBS and data blocks should read `maxOutputChars` and `maxNestingDepth`. The user
  guide describes the current behaviour.
