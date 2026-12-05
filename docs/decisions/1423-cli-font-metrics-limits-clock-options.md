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
  `--max-id-chars needs a positive whole number, not '0'`. Without a value the line ends after what the option takes.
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

## Follow-ups for the final docs pass

- `docs/features.md` API-06 (the command line runner): note the new options and this decision.
- Handover code map: `MainOptionsTest` beside `MainTest` for the CLI module.
- AGENTS.md test counts: the CLI's is still 7 there; it is 45 now (see Verification).
