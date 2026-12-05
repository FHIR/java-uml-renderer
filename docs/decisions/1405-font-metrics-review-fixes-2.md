# 1405 Fix the second review round on the built-in font metrics

Date 2026-12-05. Follows [decision 1402](1402-font-metrics-review-fixes.md), which fixed the first review of
[decision 1396](1396-font-metrics-implementation.md). In the second round Sol asked for fixes before approval and Opus
approved with nits. This record covers all five findings. The [specification](../spec/font-metrics.md) moves to
contract revision 3. This is the last planned fix round for the area.

## Findings and fixes

1. **Retired resources in the jar (blocker, licence and packaging).** Maven's resources step never deletes old output.
   A build over a `target/` directory made before the split of decision 1402 therefore still held the retired
   `fontmetrics/advances.bin`, which mixed DejaVu and Liberation data under two licences, and packaged it beside
   `set-1/` and `set-2/`.
   - **POM.** The core POM excludes `org/hl7/fhir/uml/text/fontmetrics/advances.bin` and `.../spot-outlines.tsv` from
     the main resources and from `maven-jar-plugin`. The jar exclusion is the one that matters for stale output, and a
     comment says why.
   - **Checks.** `FontMetricsResourcesTest` (core) lists the files under `fontmetrics/` where the core classes come
     from and fails on anything other than `set-1/advances.bin`, `set-1/spot-outlines.tsv` and `set-2/advances.bin`.
     It also checks that the notices are present. Its message names `./mvnw clean` as the remedy. It runs in `test`,
     before packaging, so a stale build fails instead of shipping. `CoreJarContentsTest` (CLI) checks the packaged
     core jar the same way, including `META-INF/THIRD-PARTY-NOTICES.md`. In a reactor build after `package`, the CLI
     tests see the core classes through that jar.
   - **Reproduction.** The two retired files were restored from the commit before their deletion (`9ca6f058^`) into
     `org.hl7.fhir.uml.core/target/classes/…/fontmetrics/`. Their SHA-256 was `1e20e0c6…`, the original mixed file.
     Then:
     - `./mvnw -o verify -pl core,cli` with both checks selected failed in `FontMetricsResourcesTest`, listing
       `advances.bin` and `spot-outlines.tsv` as extra files.
     - The same build with only `CoreJarContentsTest` selected packaged the core jar and passed. `unzip -l` showed
       exactly the three resources and the notices, although the stale files were still in `target/classes`.
     - As a control, the jar-plugin exclusion was removed and the build repeated. The jar then held the 373,548-byte
       `fontmetrics/advances.bin` and `spot-outlines.tsv`, and `CoreJarContentsTest` failed on them.

     The POM was then restored and the planted files deleted.
2. **Quoted lists and scan cost.**
   - **Order.** Decision 1402 scanned the outer tokens first, so `'Arial, serif, Unknown'` found the middle token
     `serif` before it looked inside the enclosing quotes. The scan now checks first for one matching quote pair that
     encloses the whole trimmed value. If there is one, it scans the list inside it first. Only when that finds
     nothing, or there is no such pair, does it scan the whole value with per-token quotes. Every input that the
     original scan of decision 1396 recognised keeps its family. Decision 1402's fix still applies where the original
     scan fell back to the default sans: `"Arial", "serif"` and `"Foo", "Arial"` are Arial, and so is `"'Arial'"`.
     `quotedListsKeepTheirMeaningFromBeforeDecision1402` runs a 29-row table through the new scan and a reference copy
     of the original scan. For each row it asserts the expected family, and asserts equality wherever the original
     recognised a name. The table includes `'Arial, serif, Unknown'`, `"Arial", "serif"`, `"'Arial'"` and unbalanced
     or mismatched quotes.
   - **Cost.** 400 measurements with the same one-million-character family took 3.7 s, because each one rescanned the
     family. A family value longer than `MAX_FAMILY_CHARS`, 1,024 UTF-16 code units, is now the default sans without
     being read. Shorter values are read a bounded number of times per character. I chose the cap over a cache: the
     measurer stays stateless, it needs no bound or thread-safety argument, and it still allocates nothing. The scan
     now takes a `CharSequence`. `familyScanIsBoundedWhateverTheValueHolds` counts `charAt` reads instead of timing
     anything. It checks zero reads for a one-million-character value and for a value of 1,025 characters, and at
     most 8 × 1,024 reads for the worst cases at the cap. Spec section 2 states the cap.
3. **Swimlane connector labels.** Swimlane sizing places a branch's elements by their measured columns. A `switch`
   case drawn in another lane is placed by its column in the context lane's frame, which the sizing does not follow.
   In a two-case `switch` started in lane `A`, with `:x;` in the first case and `(中文中文)` in lane `B` in the second,
   the built-in label ended at 250.551 in a 244-wide viewBox. Lane mode now records each built-in run drawn in place of
   a connector name that is wider than the connector, relative to its lane's axis. After drawing, if any run leaves
   its lane, the diagram is laid out once more with that lane's content extent widened to hold the run. The second
   pass has the same relative offsets, so it holds every run. There is at most one second pass, and it shares the
   first pass's layout deadline. The case now has a 283-wide viewBox, with lane `B` from 149.551 to 254.551 and the
   label from 194.551 to 250.551. It is a new row of `activityConnectorFallbackLabelsStayInsideTheCanvas`, which for
   lane bodies also checks that no lane border crosses the label. Only the built-in measurer draws these runs, so
   JDK mode is unchanged.
4. **Reproducibility wording.** `RenderRequest.builtInFontMetrics` no longer promises byte-identical SVG under
   matching Unicode data, clock, resolver inputs and limits. It now guarantees host-independent font measurement only.
   It describes whole-SVG identity as verified for the tested configurations, and lists the known limits:
   - the JDK's Unicode tables;
   - the unaudited `Math.sin`, `cos`, `tan` and `atan2` calls;
   - the layout budget is wall-clock time, so equal limits can still end one run in a timeout and not another.

   The `BuiltInTextMeasurer` Javadoc and spec sections 1 (introduction) and 7 say the same. A recount found 7 such
   calls, in `SpriteSvg` and `ArrowHeads`, not the 6 recorded earlier. The spec now says 7.
5. **Nits.**
   - The loader names an unmapped outline scalar in upper-case hex, for example `U+007E`; a test removes `~`.
   - `tools/stdlib/README.md` and spec section 7 now say which tool measured each compressed size. The generator
     uses Python's `zlib.compress`, which adds a 6-byte header and checksum per file, giving 126,517 bytes. The core
     test uses Java's raw `Deflater`, as a jar entry stores the data, giving 126,499 bytes, the figure in decision
     1402.
   - `gen_fontmetrics.py --check` uses `os.path.isfile` for the retired paths, as a write already did.

## Output identity

No pinned built-in digest in `BuiltInFontMetricsTest` changed, because no sample uses a quoted list, an over-long
family or a non-ASCII connector name in a swimlane diagram. No feature-case `ours/` snapshot changed, so JDK mode is
unchanged on this host. The opt-in output changes only for wholly quoted lists that decision 1402 had misread, family
values over 1,024 characters, and swimlane diagrams whose built-in connector label left its lane.

## Verification

- **Focused.** `BuiltInTextMeasurerTest`, `BuiltInFontMetricsTest`, `FontMetricsResourcesTest` and
  `CoreJarContentsTest` passed after each fix. The jar reproduction of finding 1 is described there.
- **Generator.** Nothing was downloaded. The two pinned archives from an earlier round's scratch directory were still
  on disk outside the repository, and their SHA-256 matched the pins (`fa9ca4d1…`, `7191c669…`).
  `gen_fontmetrics.py --check` printed "ok: archives at pins version_2_37 and 2.1.5; resources and locks match".
  `cd tools/stdlib && python3 -m unittest`, with both archive variables set, ran 41 tests and all passed. The 4
  skipped tests are the Archimate, material and Open Iconic checkout tests.
- **Unit and feature suites.** `./mvnw verify` succeeded with 1122 core tests (17 skipped), 6 CLI tests and 116
  conformance tests (12 skipped). No feature-case snapshot changed.
- **JDK-mode corpus.** `UML_CORPUS_DIR=… ./mvnw verify` succeeded with 1122 core tests (1 skipped), 6 CLI tests and
  116 conformance tests (1 skipped). `python3 tools/corpus/merge_scorecards.py`, run without `--approve`, exited 0.
  Its union equals the committed baseline: T0 1,699, T1 1,696, T2 1,658 (40 accepted) and T3 1,014 of 1,699 files.
  No tier and no T2 or T3 family row changed.
- **Not run.** The opt-in corpus report, a diagnostic that is not ratcheted.

## Deviations

- The CLI module gained a test (`CoreJarContentsTest`). It is the only place in a reactor build that sees the packaged
  core jar.
- The core resource check fails a build over a stale `target/` directory and asks for `./mvnw clean`. Even without
  that check, the jar exclusion alone would keep the retired files out of the jar.

## Open questions

- In JDK mode, the connector of the switch-in-lane case is also drawn outside its lane: its circle ends at 196.68 in a
  195-wide viewBox. This happened before this change, is not built-in specific, and was left alone because JDK output
  must not change here.
- The cross-host digest gate (decision 1397) and the `Math` audit remain open, as decision 1402 recorded.
