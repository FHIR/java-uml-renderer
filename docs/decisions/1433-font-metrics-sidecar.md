# 1433 Font-metrics sidecar for official output

Date: 2026-12-06. Implements item 12 of [decision 1427](1427-owner-answers-after-1426.md), the owner approval of the
sidecar that [decision 1419](1419-font-dependent-test-evidence.md) proposed under "Owner decision needed". The sidecar
fixes 1419's largest gap: stored SVG text that omits `textLength` has no recoverable advance. It also gives
font-dependent tests on another host the oracle host's own measurements. No assertion, tolerance, floor, snapshot,
baseline or skip rule changed. The oracle was not run: no PlantUML process was started in this work.

## Owner-approved change to 1427 item 12 (2026-12-06)

1427 item 12 asked for values captured by the oracle runner. **The owners accept re-measured sidecars instead of an
oracle re-run**, on one condition: the writer cross-checks every run against the SVG's `textLength` where one exists,
and refuses the folder on a disagreement beyond a stated tolerance. The same checks apply on every path that
re-measures stored output. That includes the normal runner's path for an up-to-date folder, which must never
downgrade or replace a `captured` sidecar without the full check. The oracle block must also carry a non-empty
`font_list_hash`. The rest of this record implements that answer, together with the two fix rounds on the reviews:
- the textLength check and its coverage;
- the remeasure paths, which keep a valid `captured` sidecar unless `--force` is given;
- the writer's refusals.

About half of the runs carry no `textLength`, so the check covers about half of them; "Coverage" below gives the
figures.

## Format and location

One file per `official/` folder that holds images, `official/font-metrics.json`, next to `oracle.json` and the SVGs.
This applies to feature and publisher cases (committed) and to corpus output under `testdata/corpus/official/`
(git-ignored like the rest of that folder). Output with no image (status `error` without SVG, `duplicate`, `timeout`,
`no-diagram`) gets no sidecar, and a sidecar left in such a folder fails the committed-data test.

```text
{
  "schema": 1,
  "format": "font-metrics-sidecar",
  "provenance": "remeasured",          captured | remeasured, see below
  "measurer": "jdk",                   the renderer's JdkTextMeasurer
  "units": "px",
  "oracle": {"version", "os", "java", "font_list_hash"},       copied from oracle.json; font_list_hash non-empty
  "host": {HostIdentity block: id, os, osVersion, arch, javaVendor, javaVersion, fontFamiliesHash,
           fontMetrics, fontMetricsHash, oracleVersion, oracleOs, oracleOsDetail, oracleJava, oracleFontListHash,
           plus awtFontMetricsHash},
  "checks": {"textLength": {"tolerance": 0.01, "runs", "checked", "agreed", "multiLine", "emFraction",
                            "noTextLength"}},
  "fonts": [{"family", "size", "bold", "italic", "lineHeight", "ascent"}, ...],
  "images": [{"name": "a.svg", "sha256": "<SHA-256 of the SVG bytes>", "runs": [[text, font index, width], ...]}]
}
```

- **Runs.** A run is a `text` element of the SVG, in document order, as `SvgTextRuns` reads it. That means local
  name `text` in the SVG namespace, with or without a prefix, or in no namespace; a `text` element of another namespace
  is not a run. That reader is shared by the writer, the reader and the SVG evidence (`SvgFontEvidence` takes its text
  elements from it too), so run *i* is the same element everywhere. The writer also mirrors the selection in Python
  (`svg_runs`, with expat). Like `SvgTextRuns`, it refuses a document type declaration at the parser level, so the
  literal in a comment or CDATA section is not one; an encoding expat does not know, or any other parse failure, makes
  the SVG unreadable there (it never raises); its sidecar is then re-measured rather than kept, unless the sidecar
  already records that SVG as `unreadable`, which is consistent. Adding prefixed SVG
  elements left every committed sidecar byte-identical. Its font is the first
  `font-family` (sans-serif when absent), `font-size` with an optional `px` (13 when absent), bold for `bold`/`700`,
  and italic for `italic`. The writer refuses a run whose font cannot be read (next section). An SVG that is not well-formed
  XML stays bound to its digest, with `"unreadable": "<parser message>"` and no runs. One committed feature SVG is such
  a case (`output/SEC-04-escaping/official/escaping.svg`).
- **Values.** Width is `JdkTextMeasurer.width(text, font)`. Line height and ascent are `lineHeight(font)` and
  `ascent(font)`. They are stored once per font in `fonts`, because they depend only on the font. These are the numbers
  the renderer and the `FontEvidence` "measured" fields use on that host, so the two can be compared directly.
- **Binding.** Each image carries the SHA-256 of the exact bytes that were measured. The host block is
  `HostIdentity.describe(...)` for the output's oracle facts. Its `id` is the corpus-format host id. `oracleFontListHash`
  is the oracle font-list fingerprint that feature `oracle.json` files and the corpus baseline share. The block holds
  three font fingerprints:
  - `fontFamiliesHash`: the installed JDK font families.
  - `fontMetricsHash`: what `JdkTextMeasurer` measures. It is the corpus host id's fingerprint.
  - `awtFontMetricsHash`: new here. It is a SHA-256 over what AWT itself reports, without `JdkTextMeasurer`: a probe
    text's `getStringBounds` width, and the `LineMetrics` height, ascent and descent of `"Ag"`, for SansSerif, Serif
    and Monospaced, plain, bold and italic, at 13 and 14 px.

  The reader requires `id`, `os`, `arch`, `fontFamiliesHash`, `fontMetrics` (`jdk`), `fontMetricsHash` and
  `awtFontMetricsHash`.
- **`checks.textLength`** records the writer's cross-check and its coverage (next section). The reader refuses a
  sidecar whose `agreed` is not `checked`, or whose counts do not add up to the runs it holds.
- **Provenance.** `captured` means the oracle runner measured the SVG in the same invocation that rendered it.
  `remeasured` means it measured stored output later, on a host shown to be the font environment that rendered it.
  All sidecars committed now are `remeasured`, which the owner answer above accepts.
- The file is deterministic: fixed member order, one font and one run per line, and no timestamps.

## Writing it (oracle runner, spec sessions only)

`tools/oracle/font_metrics.py` holds the writer. The measuring is done by `org.hl7.fhir.uml.text.FontMetricsProbe`
(shared Java test support, compiled into core's test classes). The runner starts one probe JVM, sends it the path and
expected SHA-256 of each image, and receives the runs measured by the renderer's own `JdkTextMeasurer` (protocol 2).
Each run comes with the SVG's `textLength` attribute as written (null only when absent) and, for a run with a line
break, the width of its text without the breaks. The probe reads the bytes itself and refuses bytes whose digest is not the
requested one. Its `main` sends `System.out` to standard error before anything else runs, so stray output cannot
break the JSON-lines protocol. The runner waits at most 120 s for the probe to start or to answer one request, then
kills it and stops with an error. A line that is not JSON is an error too. The probe needs
`./mvnw -q -pl org.hl7.fhir.uml.core test-compile`. The runner refuses to start without it, or with classes older
than their sources, and prints that command.

### The textLength cross-check

The check runs on every measured run, and the folder is refused, with nothing written, when any rule fails. The
refusal names the image, run, text and both values.

- **A font that cannot be read** (a `font-size` that is not a number, for example) is refused, whether or not the run
  has a `textLength`: the run cannot be measured, so it can neither be checked nor stored. The format therefore has no
  row without a font.
- **Every `textLength` attribute present must be a plain non-negative decimal number** (`35`, `35.004`, `.5`).
  Empty, blank, negative, exponent, unit-suffixed, `nan` or `inf` values are refused. The probe reports the attribute
  as written, and null only when it is absent, so an empty attribute cannot pass as a missing one.
- **Ordinary run**: the JDK width must equal the `textLength` within **0.01 px**.
- **`multiLine`**: the text holds a line break (LF, CR, VT, FF, NEL, U+2028 or U+2029). One SVG `text` element is then
  laid out as several lines. `JdkTextMeasurer` measures one line, a break as a space, so the run's own stored width is
  not the oracle's. The oracle's `textLength` is the width of the text without its line breaks, so the probe also
  measures that text, and it must equal the `textLength` within 0.01 px. The stored width of such a run is the
  break-as-space width the renderer uses, and nothing cross-checks that width itself. JSN-01-json has the only two such runs in the
  committed output. `multi⏎line` (bold 14 px, `t.svg`) is 64.0527 here against `textLength` 64.053. `line1⏎line2`
  (`u.svg`) is 66.8691 against 66.869.
- **`emFraction`**: the text is made only of en, em or thin spaces (U+2002, U+2003, U+2009). `JdkTextMeasurer` sizes
  such a run by a fixed fraction of the em (`soleEmFractions`), not from the font. The width must equal the
  `textLength` within **0.01 px per character**. TXT-13-width-table has the only three such runs, each of 10
  characters, so the bound is 0.1 px. Its em-space and en-space runs agree exactly (130.0 and 65.0). Its thin-space run
  is 26.0 against the oracle's 26.025: the measurer's 1/5 em against the oracle's 2.6025 px at 13 px, already recorded
  in [text-nonlatin](../spec/text-nonlatin.md). A thin space inside other text gets the plain 0.01 px.

`checks.textLength` records:

| Field | Meaning |
|---|---|
| `runs` | runs measured |
| `checked` | runs that have a `textLength` and were compared; `agreed` must equal it |
| `multiLine`, `emFraction` | of those, the runs compared by the two special rules |
| `noTextLength` | runs without a `textLength`, which nothing checks |

`checked + noTextLength = runs`. The reader and the committed-data test refuse a block whose counts do not add up. The
committed-data test also refuses one whose counts differ from the SVGs' own runs.

**Coverage (gap).** In the committed output, 17,695 of the 36,310 runs carry a `textLength` and were checked; all
agree. The other **18,615 runs (51.3%) have none, so nothing checks their stored widths against the oracle.** Line
height and ascent are never checked, because SVG records neither. 462 of the 536 sidecars hold unchecked runs, and 53
have no checked run at all. Among those are ACO-03-hints (0 of 28) and ACT-02-start-stop (0 of 8): the legacy activity
SVGs carry no `textLength`. For those runs the re-measured values rest only on the host check: the same OS,
architecture, JDK font families and `JdkTextMeasurer` fingerprint as the committed baseline host that records the
output's oracle font list. This is exactly the gap 1419 describes, and the reason the sidecar exists. It is also why
the owners' condition covers the runs that can be checked rather than all runs.

### The paths that write it

- **Render.** `tools/oracle/run <target>` writes a `captured` sidecar after the images and `oracle.json` of every
  folder it renders, with the cross-check. It deletes a stale sidecar together with the stale SVGs.
- **Up-to-date folder.** A folder with the same expanded source, PlantUML version and font list is not rendered again.
  When it already has a fully valid sidecar for the stored output (`captured` or `remeasured`), that sidecar is kept,
  and no measuring or comparison takes place. Fully valid means the following hold:
  - schema, format, measurer, units and provenance;
  - the folder's current oracle block;
  - every required host field;
  - a well-formed font table without duplicates;
  - exactly the listed images, with their current SHA-256;
  - every run naming a font of the table, with a finite width;
  - a passed textLength check whose counts add up;
  - runs that agree with the bound SVGs, as far as that can be checked without the JDK. The run texts must be the
    SVGs' own (read with `svg_runs`). The coverage counts are recomputed from the SVGs' `textLength` attributes. Every
    stored width of a checkable run must be within its tolerance of its `textLength` (a multi-line run's stored width
    cannot be checked this way). A width altered and moved into `noTextLength`, with the SVG and its digest unchanged,
    is therefore stale and not kept.

  Anything else is stale and is re-measured. A JDK change that keeps the oracle font list can therefore never replace
  a `captured` sidecar on this path. Without a valid bound sidecar, the folder is re-measured with the full checks:
  the cross-check, and the baseline host check below, including `fontMetricsHash`. `--no-font-metrics` turns sidecars
  off.
- **`--font-metrics-only`.** `tools/oracle/run <target> --font-metrics-only` writes sidecars for stored output and runs
  no PlantUML at all, not even the `--version` and `-printfonts` probes. It writes `remeasured` sidecars and needs two
  things:
  - The cross-check.
  - The baseline host check. A host block of a committed corpus baseline (`testdata/corpus/baseline/scorecard.json` or
    `hosts/*.json`, measured with `fontMetrics` `jdk`) must record the output's `font_list_hash` among its
    `oracleFontListHash` values. This host's `os`, `arch`, `fontFamiliesHash` and `fontMetricsHash` must equal that
    block's, all non-empty.

  An existing valid sidecar with the same measurements is left as it is (`up-to-date`). **A valid `captured` sidecar
  is never replaced by a remeasure without `--force`.** When the new measurements differ (a width change on a run
  without `textLength` passes both checks, for example), the folder is refused and the captured sidecar kept.
  `--force` replaces it, still only after both checks. A valid `remeasured` sidecar with other measurements is
  replaced by the checked remeasure. The committed baseline host `macosx-aarch64-bb6b15a7138c` records font list
  `76c0e3e3ac95…`, the one in all 633 feature and publisher `oracle.json` files, with the fingerprints this machine has.
- **After a `JdkTextMeasurer` change.** Re-approve the corpus baseline first (`merge_scorecards.py --approve`), then
  regenerate with `--force`. The host check compares `fontMetricsHash` with the baseline, so until then every remeasure
  is refused.
- **Only adds files.** The writer never writes, moves or deletes an SVG or `oracle.json`. It refuses a folder (writing
  nothing) in these cases:
  - an image listed in `oracle.json` is missing or has another SHA-256;
  - an SVG in the folder is not listed;
  - the probe measured other bytes, or its answer is malformed (not a JSON object, a missing host field, a row of the
    wrong shape);
  - `font_list_hash` is empty;
  - a run fails the textLength cross-check, or its font cannot be read;
  - a remeasure would replace a valid `captured` sidecar without `--force`.

  It re-hashes every image after measuring. It writes through a temporary file and `os.replace`.
- **One runner per output folder at a time.** Runner invocations on the same output folder must not run
  concurrently. This is the trust model of the CLI's output folder ([image-names](../spec/image-names.md) §8): other
  writers are not supported, and there is no locking. To narrow the window in which a capture written by another
  invocation during a remeasure would be replaced, the writer re-reads the destination just before `os.replace`. A
  valid `captured` sidecar found there is never replaced by a remeasure without `--force`: the result is `up-to-date`
  when its measurements are the same, otherwise the folder is refused. This protects only a capture the re-read sees:
  one published between that read and `os.replace` by such an unsupported concurrent run can still be overwritten.
- **Failures stay out of the oracle output.** A malformed existing sidecar (not JSON, not an object, or `host` not an
  object, for example) counts as stale and is replaced, never treated as an error. Remeasuring without a host check is
  a programming error (`ValueError`). In `run`, the sidecar step catches every exception and reports it as
  `refused: …`. It runs after `oracle.json` is written and outside the render error handler, so a sidecar failure can
  never rewrite a good `oracle.json`. Refusals are printed and counted. `--font-metrics-only` exits 1 when a folder
  was refused; a render keeps its exit status and lists the refusals in its summary.

## Reading it (tests)

`FontMetricsSidecar` reads and validates a sidecar: schema, format, provenance, measurer `jdk`, the required host
fields, a non-empty oracle `font_list_hash`, a passed textLength check whose counts add up to the runs, integer font
indexes within the table (no row without a font) and digests. Binding an SVG gives
one of five statuses:

- `BOUND`: the sidecar lists the image with the SHA-256 of its current bytes.
- `ABSENT`: there is no sidecar, and the evidence reads exactly as before this decision.
- `NOT_LISTED`, `DIGEST_MISMATCH` or `INVALID`: the sidecar is never used, and the SVG evidence says
  `sidecar=unused(reason: …)`.

A run is used only when its index, text and font all match.

- **`FontEvidence`** (every font-dependent test) reads the committed feature and publisher sidecars on the first
  failure in a JVM. Each sidecar is parsed once, and its images are bound against the parsed copy. Only images that
  still match their digest are used. Each JDK measurement it reports gets
  `reference width=… height=… ascent=… source=sidecar(provenance=… host=…)` when a sidecar run has the same text and
  font. Vertical-only readings get the font's reference. Then one classification line follows (below). With no
  matching reference there is no suffix and no classification line.
- **`SvgFontEvidence`** (snapshot, T2 and ratchet image records).
  - *Official SVG with a bound sidecar.* A run without `textLength` reports
    `width=<reference> expected(reference: sidecar(…))` instead of `width=unavailable(reason: SVG omits textLength;
    advance not recovered)`. Its height and ascent are reported the same way, instead of `unavailable`. A run with
    `textLength` keeps it and gets the reference beside it.
  - *`ours/` snapshot.* It keeps its own `unavailable` fields, because its line box was never recorded (1419's second
    review). The reference from the run with the same text and font in the official image **of the same name** is
    added beside them, labelled `referenceRun(official image …, same text and font)`.
  - *Corpus T2 records* use the git-ignored corpus sidecars in the same way.

### Font difference or defect

The classification compares this host's JDK measurement of each referenced run with the sidecar's value. Values within
1e-9 px count as the same; one JDK on one host is bit-identical. *Same font environment* means this host's JDK
`fontFamiliesHash` and `awtFontMetricsHash` equal the sidecar host's. Neither depends on `JdkTextMeasurer`, so a
change of the measurer on the reference host reads as `stale-reference`, not as another environment. The environment
is checked for every referenced run, not only the first one.

What is compared, and what counts as a measurement without a reference:

- **`FontEvidence`**: the JDK measurements the failing test made, each width keyed by its full text and font (only
  the evidence line shortens a long text). A long label and a longer one that shares its prefix are two measurements.
  A measurement without a reference is one of these:
  - a width (text and font) that no sidecar run has;
  - a font measured only vertically, with no sidecar run in that font;
  - a distinct measurement beyond the bounded sample of 12, never silently dropped.
- **`SvgFontEvidence`**: every text and font that occurs in either compared SVG (the measured one, and the expected
  official image or `ours/` snapshot), each once. Each is compared with the bound image's run of the same text and
  font: for an official SVG its own sidecar image, for a snapshot the official image of the same name, never the whole
  folder. A run of either side with no such run, or without a readable font, is a measurement without a reference. A
  snapshot-only label that the current render lost therefore counts as one. Runs of the official image that neither
  compared SVG contains are not used, so they cannot decide the verdict. A failing T3 record is a raster comparison.

| Comparison | Verdict |
|---|---|
| A referenced run measures differently, and its sidecar host has this host's font environment | `stale-reference`: the sidecar or `JdkTextMeasurer` changed; regenerate the sidecar or check the measurer |
| A referenced run measures differently, other font environment | `font-difference`: this host's fonts differ for this text; a defect is not ruled out |
| Every referenced run measures alike, but some measurement had no reference, or the failing tier compares rasters | `inconclusive`: unreferenced text could differ, and raster scores also depend on glyph shapes, which run metrics do not cover |
| Every measurement used has a reference and measures alike, and the tier is not a raster tier | `defect`: a font difference does not explain the failure |

The line reads `fontClassification=<verdict> measurements=N referenced=R unreferenced=U differing=D
sameFontEnvironment=all|none|mixed referenceHost=<id> referenceFontFamiliesHash=… referenceAwtFontMetricsHash=…
fontFamiliesHash=… awtFontMetricsHash=… reason="…"`. Up to three `difference text=… reference width=… height=… ascent=…
here width=… height=… ascent=…` fields follow. In `FontEvidence` it is its own line. In `SvgFontEvidence` it ends the
image record.

**Remaining gap (for [1414](1414-owner-answers-after-m7.md) item 5).** On a host whose fonts really differ from the
oracle host's, nearly every text run measures differently. Every failure there will therefore be classified
`font-difference` or `inconclusive`, whether or not a defect is also present. The verdict cannot pick out a defect on
such a host. It only says that fonts differ for the text involved, and by how much. Telling a defect from a font
difference on Linux and Windows needs expectations of their own, which is cross-platform work.

### How a test behaves on another host

**The assertion is unchanged on every host and is never skipped. A pure font difference is reported and classified,
and the test still fails.** This is the option that keeps defects detectable:

- *Report and skip* would hide every defect on a host whose fonts differ, which is every Linux and Windows runner.
- A *sidecar-relative expectation* (stored value plus this host's font delta) exists only for a single text run's
  width. Layout geometry depends on many measurements, including substrings and words that never appear as a stored
  run, so no expectation can be derived from per-run deltas without re-running layout with the oracle host's metrics.
  For the direct width check (`OracleTextWidthTest`) it reduces to checking the stored data against itself, so it
  would test nothing on this host.
- Keeping the failure and printing the verdict loses nothing, and tells the reader which failures involve font
  differences. The cross-platform work ([1397](1397-cross-platform-readiness.md), 1414 item 5) can use the verdicts
  and the sidecar values to decide later how other hosts get their own expectations.

On the reference host nothing changes either. There, a failure with full coverage is classified `defect`. A failure
with partial coverage, or on a raster tier, is `inconclusive`. A changed measurer is `stale-reference`.

## Committed sidecars

Generated on this macOS reference host (host id `macosx-aarch64-bb6b15a7138c`; macOS 27.2.1 aarch64, Microsoft JDK
21.0.6+7-LTS) with `tools/oracle/run features --font-metrics-only --force` and
`tools/oracle/run publisher --font-metrics-only --force`:

- 524 feature folders and 12 publisher folders, 5,836 images and 36,310 runs, 2,758,469 bytes (about 2.76 MB).
- Every folder passed the textLength check. 17,695 runs were checked and agree, 2 of them by the `multiLine` rule and
  3 by the `emFraction` rule. 18,615 runs have no `textLength` (see "Coverage" above).
- All sidecars share one `awtFontMetricsHash` (`164c0c59…`).
- A second run without `--force` reports every folder `up-to-date`.
- The 97 feature folders with no image get none. `source/SRC-02-folder-names` has no `official/` folder.
- The conformance fixtures under `src/test/resources/fixtures/` get none.

`CommittedFontMetricsSidecarTest` (core) is the end-to-end check. It takes the expected host from the committed
baseline (`testdata/corpus/baseline/scorecard.json`, `oracle.host`), never from the sidecars themselves.

- **On every host**:
  - every `official/` folder whose `oracle.json` lists images (status `ok` or `error`) has a valid sidecar, and no
    other folder has one;
  - the sidecar lists exactly those images;
  - for each image, the SHA-256 of the SVG bytes, the `oracle.json` digest and the sidecar digest are equal;
  - each run's text and font equal what `SvgTextRuns` reads (or the image is recorded `unreadable`, and only then);
  - the oracle block equals `oracle.json`'s `version`, `os`, `java` and `font_list_hash`, and the baseline host
    records that font list;
  - the host block's `os`, `arch`, `fontFamiliesHash`, `fontMetrics` and `fontMetricsHash` equal the baseline host's;
  - the textLength check passed with tolerance 0.01, and its `runs` and `checked` equal the SVGs' runs and their runs
    with a `textLength`;
  - all sidecars record one `awtFontMetricsHash`.
- **On a host with the baseline host's OS, architecture and JDK font families**, every recorded width, line height and
  ascent must equal what this JDK measures, and this JDK's `awtFontMetricsHash` must be the sidecars'. Any difference
  fails, naming the stale runs. When `JdkTextMeasurer`'s fingerprint no longer matches the baseline, the failure says
  the measurer changed. So a measurer or JDK change on the reference host fails instead of skipping.
- **On any other host** the value test is skipped with the reason. That adds one skipped test in core on Linux and
  Windows CI.

Changing a sidecar's `fontFamiliesHash`, raising one recorded width by 0.5 px, and leaving a sidecar in an image-less
folder (CLS-17-hide-target-errors) each made the test fail with that problem named. The files were then restored.

## Owner commands

For the git-ignored corpus output on the macOS reference host, with the corpus present and nothing re-rendered:

```sh
./mvnw -q -pl org.hl7.fhir.uml.core test-compile
python3 tools/oracle/run corpus --font-metrics-only
```

It refuses a folder in these cases, and writes nothing for it:

- no committed baseline host records the folder's `font_list_hash`, or this host's fingerprints are not that host's;
- its SVG digests do not match its `oracle.json`;
- a run fails the textLength cross-check, or its font cannot be read;
- it holds a valid `captured` sidecar with other measurements (add `--force` only to replace that sidecar on purpose).

It prints a count per state and exits 1 when a folder was refused. Report a refused folder rather than widening a
tolerance. A sidecar written before this fix round lacks the new check fields. It counts as stale, and the command
replaces it without `--force`. A later `tools/oracle/run corpus` for new output needs the same `test-compile` first, or
`--no-font-metrics`. Linux and Windows owner runs (WP-7.3) write `captured` sidecars for the output they render,
since that run renders on the host itself.

## Validation

macOS 27.2.1 (aarch64), Microsoft JDK 21.0.6+7-LTS, Maven 3.9.11, Python 3.14, no corpus, oracle not run.

- `python3 tools/oracle/test_font_metrics.py`: 34 tests, OK. They use a Python stand-in that speaks probe protocol 2,
  and cover:
  - the writer adding only the sidecar;
  - the textLength rules:
    - a disagreement refused;
    - empty, blank, negative, exponent, unit-suffixed, `nan` and `inf` values refused;
    - an unreadable font refused with and without `textLength`;
    - a multi-line run checked without its line breaks, refused when the value is wrong, not a number or empty;
    - a space-only run checked within its per-character bound;
    - a thin space inside other text checked at 0.01 px;
    - the coverage counts;
  - refusal on:
    - a digest mismatch with `oracle.json`;
    - a missing or unlisted SVG;
    - an empty `font_list_hash`;
    - a probe-reported digest mismatch;
    - a probe refusal;
    - a JSON array instead of an object;
    - malformed host blocks and rows, including rows of the old shape;
    - a host whose OS, architecture or JDK fingerprints differ from the baseline host's;
  - the probe timeout, at start and per request, and a probe line that is not JSON;
  - existing sidecars that are malformed or invalid treated as stale and never kept, 22 variants: bad check counts,
    tolerance or agreement, out-of-range, null or boolean font indexes, a wrong digest, a short or duplicated font
    table, another oracle block, an empty host field, a wrong schema, provenance or units;
  - a valid `captured` sidecar refused for replacement without `--force` after a width change, replaced with it;
  - a sidecar whose stored widths, coverage or run texts no longer match its unchanged SVGs never kept (including a
    width moved into `noTextLength`);
  - `svg_runs` selecting prefixed SVG text elements and skipping other namespaces, as `SvgTextRuns` does;
  - `svg_runs` refusing a document type declaration only where the parser sees one (not the literal in a comment or
    CDATA section; a real one in a UTF-16 SVG refused);
  - an SVG in an unknown encoding unreadable, its sidecar re-measured rather than kept, without raising;
  - a capture that appears while a remeasure runs kept, unless `--force`;
  - `ValueError` when remeasuring without a host check;
  - unreadable SVGs, the up-to-date and stale cases, `--force` and deterministic text;
  - the build check;
  - the runner:
    - captured on render;
    - remeasured on an up-to-date folder, refused without a baseline host;
    - a valid `captured` sidecar kept on an up-to-date folder after a JDK fingerprint change;
    - `--font-metrics-only` refusing that change;
    - any sidecar failure during a render leaving the new `oracle.json` intact;
    - PlantUML calls mocked to fail where none may run.
- `python3 tools/oracle/test_oracle_common.py`: 3 tests, OK.
- Java tests:
  - `FontMetricsSidecarTest` (10):
    - binding, absent, digest mismatch and not listed;
    - invalid sidecars, including missing host fields, a failed check, counts that do not add up, a missing
      `noTextLength`, a negative or fractional count, a null or fractional font index, an empty font list and a
      non-object host;
    - the fixture refusing an unreadable font;
    - the four verdicts with coverage and raster cases;
    - the environment checked per reference;
    - the AWT fingerprint;
    - the probe's rows: 10 elements, an empty `textLength` kept apart from an absent one, the width without line
      breaks, an unreadable font;
    - prefixed SVG text elements read as runs, foreign-namespace ones not;
    - JSON escaping.
  - `CommittedFontMetricsSidecarTest` (2).
  - `FontEvidenceTest` (+5):
    - font difference, defect and stale reference;
    - inconclusive coverage with unreferenced and unsampled measurements;
    - a long label and a longer one sharing its prefix kept apart;
    - no usable sidecar.
  - `SvgFontEvidenceTest` (+7):
    - recovered advance and verdict;
    - defect only at full coverage and not on a raster tier;
    - digest mismatch;
    - snapshot reference;
    - a snapshot classified by its own image;
    - a snapshot-only label counted, and official-only labels ignored;
    - no sidecar.
- Plain `./mvnw verify` (no corpus): `BUILD SUCCESS`. Core ran 1,245 tests (17 skipped), CLI 92 and conformance 163
  (12 skipped), and no `FONT-EVIDENCE ` line was printed. That is 17 more core tests and 7 more conformance tests than
  the 1,228 and 156 that AGENTS.md recorded before this decision.
