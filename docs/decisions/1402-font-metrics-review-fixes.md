# 1402 Fix the review findings on the built-in font metrics

Date 2026-12-05. Follows [decision 1396](1396-font-metrics-implementation.md), which implemented
[decision 1395](1395-font-metrics-design.md). Two independent reviews, by Opus and by Sol, both approved with fixes and
raised no licence concern beyond finding 1. This record covers all nine findings. The
[specification](../spec/font-metrics.md) moves to contract revision 2.

## Findings and fixes

1. **One licence per resource file (licence hygiene).** `advances.bin` held DejaVu-derived families (Bitstream Vera and
   Arev terms) and Liberation-derived families (OFL-1.1) in one file. OFL section 5 puts font software "in part or in
   whole" entirely under the OFL, and the notices drew the boundary by family index inside a binary format. As the
   orchestrator decided, the generator now writes one neutrally named directory per upstream:

   | Resource (under `org/hl7/fhir/uml/text/fontmetrics/`) | Upstream | Licence | Bytes | Deflated |
   |---|---|---|---:|---:|
   | `set-1/advances.bin` (families 0 and 1, 8 faces) | DejaVu Fonts 2.37 | Bitstream Vera and Arev | 206,454 | 68,661 |
   | `set-1/spot-outlines.tsv` (unchanged bytes) | DejaVu Fonts 2.37 | Bitstream Vera and Arev | 54,719 | 18,406 |
   | `set-2/advances.bin` (families 2 to 4, 12 faces) | Liberation Fonts 2.1.5 | OFL-1.1 | 167,102 | 39,432 |
   | Total | | | 428,275 | 126,499 |

   Before the split there were two files: `advances.bin`, 373,548 bytes (108,546 deflated), and `spot-outlines.tsv`.
   The total was 428,267 bytes (126,952 deflated). The two advances files keep the `UFMT` version 1 format. Each holds
   only its own set's families and has its own 8-byte header. Both remain well below the 512 KiB and 192 KiB limits.
   The names `set-1` and `set-2` carry no font or reserved names. The generator test checks this, and also that each
   resource comes from one upstream.
   - **Generator.** `gen_fontmetrics.py` derives each advances file from one upstream's faces and refuses a set that
     would mix upstreams. A write removes the retired single-file layout, and `--check` reports any retired file that
     is still present. Each lock now lists only its own upstream's outputs: the DejaVu lock lists the two `set-1`
     files and the Liberation lock lists `set-2/advances.bin`. The member hashes and row counts are unchanged.
   - **Loader.** `FontMetricsData.parse(advances1, advances2, outlines)` checks that each file holds exactly its set's
     families, in order, with four styles each. The decoded tables are identical to the old ones.
   - **Notices.** Each upstream's row and section names its own directory and files. Each section states that every
     file listed there is wholly under that licence. Both verbatim licence texts are unchanged, and a generator test
     checks that each section names only its own resources.
   - **POM.** The root `pom.xml` now has a comment above `<licenses>`. It says the code is MIT, that bundled data under
     other licences is listed with verbatim texts in `META-INF/THIRD-PARTY-NOTICES.md`, and which licence covers
     `fontmetrics/set-1/` and `fontmetrics/set-2/`. The core POM's notices resource comment says the same in short. I
     chose a comment over extra `<license>` entries because several entries are commonly read as a choice among
     licences for the whole artifact, which would misstate the terms of the data. An XML comment does not interact with
     `license-maven-plugin`, which checks only `**/*.java` headers.
     *Superseded in part by [decision 1418](1418-pom-licences-and-crash-report-svg.md): on the owners' answer
     (1414 item 11) the POM now lists four `<license>` entries, each naming the parts it covers.*
2. **Quoted family lists.** `family()` removed the first and last quote of the whole value as a pair before splitting
   it at commas. As a result, `"Arial", "serif"` and `"Foo", "Arial"` fell back to the default sans: `Hello` measured
   32.951 px at 13 px instead of 29.625. The scan now splits at commas first. Each token is trimmed, loses one matching
   quote pair, is trimmed again and is matched without ASCII case. The first recognised token wins. If no token is
   recognised and one matching pair encloses the whole value, as in `'Arial, serif'`, the scan runs again inside it.
   It works on index ranges and allocates nothing per measurement, whatever the untrusted name holds, in time linear
   in the name's length. A cache was not needed, so none of its bounding or thread-safety questions arise. The spec,
   section 5, already says "no per-string cache".
3. **Standalone corpus runs.** Each suite's `main` passed `OUTDIR` straight to the corpus renderer, which honours
   `-Dconformance.builtInFontMetrics`. A standalone built-in run therefore wrote `scorecard-corpus*.json` where the
   default merge reads it. The corpus branch of every `main` now writes to `FontMetricsMode.corpusOut(out)`. This
   covers activity, class, data, description, errors, object, sequence, tree, state and old activity, matching the
   JUnit corpus tests. Each `renderCorpus` now also creates its empty work directories, so an empty corpus compares and
   writes an empty scorecard instead of failing on a missing directory. This changes no score.
   `FontMetricsModeTest.everyStandaloneCorpusRunIsIsolated` runs all ten entry points on an empty corpus in both modes
   and checks where the corpus scorecard lands. Reverting the `SequenceSuite.main` fix makes it fail with exactly the
   reported overwrite.
4. **Cross-JDK wording.** The Javadoc of `RenderRequest.builtInFontMetrics` and `BuiltInTextMeasurer` now promises
   host-independent text measurement. Byte-identical SVG is promised only under the tested conditions: a fixed clock,
   the same resolver inputs and limits, and JDKs with the same Unicode character data. The known limit is that
   `%upper` and `%lower` and the parsers' letter, digit and whitespace classes (`\p{L}`, `\p{N}`,
   `Character.isLetterOrDigit`, `Character.isWhitespace`) use the running JDK's Unicode tables. JDK 17 has Unicode 13
   and JDK 21 has Unicode 15, so `%upper` leaves U+10597 unchanged on 17.0.5 and maps it to U+10570 on 21.0.6. Spec
   section 7 lists this limit. Preprocessor behaviour is unchanged.
5. **Connector fallback text.** A connector whose name is not printable ASCII is drawn as a centred text run, which
   could start left of the viewBox. In `start` then `(中文中文)`, the 56 px run started at `x="-3"`. In built-in mode,
   such a connector now takes half the run's width on each side when that exceeds its radius of 10. This applies to its
   `Size`, its column, its notes' placement and its bounds, so the label stays centred on the connector and inside the
   canvas: the same diagram now has `x="16"` in a 92 px canvas. Outlined names and every other measurer keep the
   radius of 10, so JDK mode is unchanged. Whether that radius comes into play is decided by
   `TextDrawing.centredGlyphTextWidth`, next to the existing dispatch. A new test checks eight connector layouts,
   including `!theme plain`, a branch and a note.
6. **Forked-JVM timeout.** `BuiltInFontMetricsTest.fork` drains the child's output on another thread. The five-minute
   `waitFor` therefore bounds a child that hangs without closing its output. On timeout the child is destroyed and the
   test fails.
7. **Outline face validation.** The loader rejects a family 0 regular or bold face that does not map every scalar
   U+0020–U+007E. A missing letter would otherwise give `advance(c) == -1` inside `outline()` and walk the pen
   backwards. A test removes `A` from each of the first three faces of a copy of the resource. The regular and bold
   faces are rejected. The italic face is accepted and then reports -1 for `A`.
8. **Lock checks.** `BuiltInTextMeasurerTest.resourcesMatchTheirOwnLockFilesAndSizeBudget` checks each resource's hash
   against its own upstream's lock and checks that the hash is absent from the other lock. It also checks the
   combined size budget.
9. **JDK measurer creation (information).** As decision 1396 records, the renderer's default `JdkTextMeasurer` is now
   created on the first request that needs it, inside `UmlRenderer.render`'s error boundary, instead of in `build()`.
   If AWT or font initialisation fails with an exception or a `LinkageError` (for example `HeadlessException` or
   `UnsatisfiedLinkError`), the failure is now that request's `Internal error: …` issue rather than an exception from
   `build()`. Nothing caches it, so each later JDK-mode request tries again, and built-in requests are unaffected.
   An `Error` outside that boundary's catch list, such as `AWTError` or `InternalError`, still propagates, now from
   `render()` instead of `build()`.

## Output identity

The rendered output is unchanged apart from the two intended changes, 2 and 5. Every pinned built-in digest in
`BuiltInFontMetricsTest` is unchanged because no sample uses a quoted family list or a non-ASCII connector name. Every
committed feature-case `ours/` snapshot is unchanged, so JDK mode is unchanged on this host. The new resource and lock
hashes are the expected result of the split. `spot-outlines.tsv` keeps its bytes and its hash
`bf50640f98c35d03f58cff541c7f65c035f29ba39e24280580b1fad57df88c1b`.

## Verification

- **Archives.** As authorised, the two release archives from decision 1395 were downloaded once more, read-only, into
  a new scratch directory outside the repository. Both matched their pinned SHA-256 values (`fa9ca4d1…` for DejaVu
  and `7191c669…` for Liberation). They are not committed. `gen_fontmetrics.py --check` reported a match before the
  change, and again after the split was regenerated: "ok: archives at pins version_2_37 and 2.1.5; resources and
  locks match".
- **Generator tests.** `cd tools/stdlib && python3 -m unittest`, with `FONTMETRICS_DEJAVU_ARCHIVE` and
  `FONTMETRICS_LIBERATION_ARCHIVE` set, ran 41 tests and all passed. The pinned-archive test ran. The 4 skipped tests
  are the Archimate, material and Open Iconic checkout tests, because those checkouts are absent from this worktree.
- **Unit and feature suites.** `./mvnw verify` succeeded with 1106 core tests (17 skipped), 5 CLI tests and 111
  conformance tests (12 skipped).
- **JDK-mode corpus.** `UML_CORPUS_DIR=… ./mvnw verify` succeeded with 1106 core tests (1 skipped), 5 CLI tests and
  111 conformance tests (1 skipped). `python3 tools/corpus/merge_scorecards.py`, run without `--approve`, exited 0.
  Its union equals the committed baseline: T0 1,699, T1 1,696, T2 1,658 (40 accepted) and T3 1,014 of 1,699 files.
  Every T2 and T3 family row is unchanged, and no tier changed.
- **Not run.** The opt-in corpus report was not run again. Fixes 2 and 5 change built-in output only for quoted family
  lists and non-ASCII connector names, and the report is a diagnostic that is not ratcheted.

## Deviations

- The finding suggested a per-string cache for family names. An allocation-free scan was simpler and has no cache to
  bound.
- Making each `renderCorpus` create its empty work directories was not requested. It was needed so that the new test
  can run every standalone entry point on an empty corpus, and it changes no score.

## Open questions

- The cross-host digest gate (decision 1397) and the `Math` transcendental audit are still open, as decision 1396
  recorded.
- Whether a future release should state in the POM's `<licenses>` the licences of bundled data, beyond the comment, is
  for the owners to decide with the publishing setup (M6, out of scope here).
