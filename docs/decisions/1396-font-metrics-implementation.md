# 1396 Implement opt-in built-in font metrics

Date 2026-12-05. Implements packages 1 and 2 of [decision 1395](1395-font-metrics-design.md) and the corpus
report mode of its package 3, from `f4a7639d`, following [the specification](../spec/font-metrics.md). Its section 7
records the clarifications made while implementing. The cross-host SVG digest comparison that closes the WP-7.4 gate is
separate work.

## What was built

- **Data.** `tools/stdlib/gen_fontmetrics.py` reads local copies of the two pinned release archives, verifies the
  archive and licence SHA-256 values before parsing, and reads only the 20 allowlisted static TTF members in memory.
  It writes `org/hl7/fhir/uml/text/fontmetrics/advances.bin` (20 faces, 62,210 rows) and `spot-outlines.tsv` (188
  printable ASCII outlines of the default sans regular and bold), plus `lock/fontmetrics-dejavu.lock.json` and
  `lock/fontmetrics-liberation.lock.json`. `--check` is read-only. Two runs give identical bytes. Generator tests use
  synthetic fonts and archives and, when `FONTMETRICS_DEJAVU_ARCHIVE` and `FONTMETRICS_LIBERATION_ARCHIVE` are set,
  compare the pinned archives' output with the committed files and check that both licences are reproduced verbatim
  in `THIRD-PARTY-NOTICES.md`. Both archives were downloaded read-only from the decision's URLs into ignored scratch
  outside the repository and matched the pinned SHA-256 values. They are not committed.
- **Notices.** `THIRD-PARTY-NOTICES.md` has one row and one section per upstream, with the archived `LICENSE` files
  verbatim, the release, tag, commit, archive hash, resource paths, generator and lock, and the distribution terms
  the design prescribes. Resource paths and the outline header carry no font names. The data uses numeric family IDs.
- **API and measurement.** `RenderRequest.builtInFontMetrics(boolean)` and `builtInFontMetrics()`. The default is
  `false`, and every copy method keeps the flag. `UmlRenderer.render` selects `BuiltInTextMeasurer.instance()` for a
  flagged request inside its error boundary, ahead of any builder measurer, for every block and include. The JDK
  default measurer is now created lazily. `text.FontMetricsData` decodes and validates both resources once.
  `text.BuiltInTextMeasurer` implements the alias table, the four fixed rules, additive widths in tenths of design units
  and `hhea` vertical metrics.
- **Outlines.** `furniture.TextDrawing.centredGlyph` is the one dispatch for class spot letters (`EntityBox`) and
  activity connector names (`ActivityLayout`). The built-in measurer draws bundled outlines. For a name outside
  printable ASCII or longer than 64 code points it emits a centred text run. Other measurers keep `draw.GlyphOutline`
  and the previous elements. No `java.awt` call is left on the built-in path. The only `java.awt` users in main code
  are `JdkTextMeasurer` and `GlyphOutline`, both reached only in JDK mode.
- **Locale drift.** `LegacyActivity` formatted element IDs with the default locale. The forked-JVM test showed Thai
  digits under `th_TH_TH`. It now uses `Locale.ROOT`.
- **Corpus report mode.** `-Dconformance.builtInFontMetrics=true` with `UML_CORPUS_DIR` makes every corpus suite
  render with the built-in tables. The `UmlRenderer` suites set the request option, and the sequence and data suites
  pass the built-in measurer to the family renderer. Work files and scorecards go to
  `target/conformance/built-in-font-metrics/`. `merge_scorecards.py` reads only `target/conformance/scorecard-corpus*.json`
  and does not recurse, which a new merge test checks. JDK-mode floors and the ratchet are skipped in that mode.

## Verification

- **Unit and feature suites.** `./mvnw verify` succeeds with 1087 core tests (17 skipped), 5 CLI tests and 99
  conformance tests (12 skipped). New tests: `text.BuiltInTextMeasurerTest` (exact advances per family and style,
  quoted names and lists, fixed rules, CJK, emoji, lone surrogates, sizes, vertical formulas, outline centring,
  resource rejection, lock hashes, size budget, thread safety and immutability), `furniture.CentredGlyphTest`,
  `BuiltInFontMetricsTest` and `conformance.FontMetricsModeTest`. Every committed feature-case `ours/` snapshot is still
  byte-identical, which shows that JDK mode is unchanged on this host.
- **Byte identity.** `BuiltInSamples` has 13 repository-owned sources covering every dispatched family: a multi-page
  sequence, a multi-block source, links, wrapping, a creole table, an SVG sprite, an OpenIconic icon, custom and
  non-Latin font names and text, both outline sites with a non-ASCII spot letter fallback, an include, `%date()` and
  legacy and old activity. Their built-in SVG SHA-256 values are pinned in `BuiltInFontMetricsTest`. The test also
  checks that the same digests come from separately launched JVMs with the `de_DE`, `tr_TR`, `th_TH_TH` (Thai digits),
  `ar_SA` (Arabic-Indic digits) and `ja_JP` locales (the last with `file.encoding=ISO-8859-1`), four other time zones,
  and with `--limit-modules java.base`. The `java.base` run has no `java.desktop`, so any `java.awt` use fails it. The
  builder's measurer is never called for a built-in request, and 16 concurrent mixed-mode requests on one renderer
  match the sequential results.
- **Generator.** `cd tools/stdlib && python3 -m unittest` runs 14 font metrics tests and the existing tests. The
  pinned-archive test passes with the two archives present. `--check` reports a match.
- **Sizes.** `advances.bin` is 373,548 bytes and `spot-outlines.tsv` is 54,719 bytes: 428,267 bytes uncompressed, below
  the 512 KiB limit. The jar entries deflate to 108,546 and 18,406 bytes, 126,952 bytes in total, below the 192 KiB limit.
  The core jar is 1,872,746 bytes. The new classes add about 12 KB compressed. The notices grow to 38,321 bytes
  (11,384 compressed).
- **JDK-mode corpus.** `UML_CORPUS_DIR=… ./mvnw verify` succeeds: 1087 core tests (1 skipped), 5 CLI tests and 99
  conformance tests (1 skipped). `python3 tools/corpus/merge_scorecards.py` exits 0 with the committed numbers:
  T0 1,699, T1 1,696, T2 1,658 (40 accepted) and T3 1,010 of 1,699 files. The baseline was not approved again.

## Opt-in corpus report (diagnostic)

The command was `UML_CORPUS_DIR=… ./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance
-Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false`. It ran on the same
macOS arm64 host, JDK 21, Batik T3 host and stored oracle output as the JDK-mode run. The opt-in union scores the same
1,699 files, with no file missing and none counted twice. `merge_scorecards.py --target …/built-in-font-metrics` reports no
coverage or ownership problem. Its only failures are the expected drops against the JDK-mode baseline, which this
mode does not ratchet.

| Files | JDK mode | Built-in |
|---|---:|---:|
| T0 | 1,699 | 1,699 |
| T1 | 1,696 | 1,634 |
| T2 | 1,658 | 836 |
| T3 | 1,010 | 175 |
| Mean T3 score, rendered files | 0.809 | 0.652 |

No file gained a tier. 62 files lost T1, 822 lost T2 and 835 lost T3.

| Family row, files with an image | T2 JDK → built-in | T3 JDK → built-in |
|---|---:|---:|
| GRAPH | 718 → 717 of 758 | 193 → 33 |
| GRAPH / ACTIVITY | 11 → 11 of 11 | 0 → 0 |
| GRAPH / CLASS | 460 → 460 of 484 | 151 → 28 |
| GRAPH / DESCRIPTION | 233 → 232 of 248 | 41 → 5 |
| GRAPH / STATE | 14 → 14 of 15 | 1 → 0 |
| RULE | 900 → 79 of 901 | 777 → 101 |
| RULE / ACTIVITY | 42 → 4 of 42 | 38 → 7 |
| RULE / JSON | 3 → 0 of 4 | 3 → 0 |
| RULE / MINDMAP | 91 → 6 of 91 | 91 → 4 |
| RULE / SEQUENCE | 762 → 69 of 762 | 643 → 90 |
| RULE / WBS | 1 → 0 of 1 | 1 → 0 |
| RULE / YAML | 1 → 0 of 1 | 1 → 0 |

These results agree with the 36-file probe in decision 1395. Rule-based T2 compares exact positions and canvas sizes,
so any change in text width fails it. Graph T2 checks layout invariants and is almost unaffected. T3 drops in every
family because text and the shapes sized from it move across raster pixels. The mode trades oracle parity for
reproducibility, as designed. The JDK mode remains the conformance path.

## Deviations

- The task suggested `UML_BUILTIN_FONT_METRICS` and a `scorecard-corpus-builtin*.json` name. The implementation follows
  the specification: `-Dconformance.builtInFontMetrics=true` and the `built-in-font-metrics/` subdirectory, which the merge
  cannot pick up.
- The specification's clarifications are listed in its section 7. They cover selecting the measurer on a per-request
  renderer copy, trimming again after unquoting a family name, the explicit closing `L` in outlines, and the
  `LegacyActivity` locale fix.
- JDK-mode output is verified by the committed `ours/` snapshots rather than by new host-specific digests. Digests of
  JDK output would depend on the host fonts and fail in CI. The pinned digests are for built-in output, which
  should match on every host.

## Open questions

- **Cross-host gate.** This work checks one host only. Comparisons on Linux and Windows JDK 17, using the digest work in
  decision 1397, are still needed to close WP-7.4. The 6 `Math.sin`, `cos`, `tan` and `atan2` call sites in geometry may
  differ by an ulp where HotSpot intrinsics differ. They are left to that audit, because switching them to `StrictMath`
  could change JDK-mode bytes.
- **Owner questions.** The questions in decision 1395 remain open: whether the API is sufficient, whether other faces or
  scripts are needed, and whether to set a long-term parity target for the opt-in scorecard.
- **Pinned digests.** The digests in `BuiltInFontMetricsTest` change with any deliberate rendering change. Updating them is
  part of such a change, as with `ours/` snapshots.

## Licence handling

No licence concern was found. Both archives and licence files match their pins. The notices reproduce both licences
verbatim and state the decision's distribution terms. No font file, font name or hinting program is in the resources.
One point is a judgement call: the lock file is named `fontmetrics-liberation.lock.json`, as decision 1395 prescribes,
and the code recognises `Liberation Sans/Serif/Mono` and `DejaVu Sans (Mono)` as family names a diagram may request.
Both are factual uses of the upstream names, which the decision allows. They do not name the derived data.

## Suggested status wording

WP-7.4: "In progress: opt-in built-in font metrics implemented (`RenderRequest.builtInFontMetrics(true)`, decision
1396), byte-identical across runs, locales, time zones and a `java.base`-only JVM on one host; diagnostic corpus
report T2 836 / T3 175 of 1,699 against 1,658 / 1,010 in JDK mode; cross-host digest gate pending (decision 1397)."
