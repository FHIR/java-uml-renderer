# Oracle runner

Renders diagram sources with PlantUML, configured the way the FHIR IG publisher configures it, and
stores the result as `official/` output. Python 3, standard library only. PlantUML is run as a
separate process and its output is read; its jar is never opened (plan section 2).

```
tools/oracle/run corpus                    # whole corpus  -> testdata/corpus/official/<owner>/<repo>/<path>/
tools/oracle/run corpus --only HL7/cdmh    # one repository (or a file id, or repo/path)
tools/oracle/run features                  # testdata/features/**/case.puml -> <case>/official/
tools/oracle/run publisher                 # testdata/publisher/**/case.puml -> <case>/official/
tools/oracle/run path/to/case-dir          # any case.puml, or a tree of them
tools/oracle/run features --font-metrics-only   # font-metrics sidecars for stored output; runs no PlantUML
```

Options: `-j N` workers (default: half the CPUs), `--timeout S` per file (default 120),
`--force` re-render even if up to date (with `--font-metrics-only`: rewrite up-to-date sidecars), `--limit N`,
`--font-metrics-only`, `--no-font-metrics` (see [Font-metrics sidecar](#font-metrics-sidecar)).

The sidecar writer needs the core module's test classes: run `./mvnw -q -pl org.hl7.fhir.uml.core test-compile`
first, or pass `--no-font-metrics`. The runner refuses to start when they are missing or older than their sources.

## What it does

- Needs the `plantuml` command on the path (or `PLANTUML_JAR`), version 1.2026.1 or later; it
  refuses to run otherwise.
- Expands `!include`, `!include_once`, `!include_many` itself, by the rules of the publisher's
  `ImageSourceRenderer`: the include must resolve (real path) inside an image-source folder, each
  file is included once unless `!include_many`, only the part between `@startuml` and `@enduml` of
  an included file is used, depth limit 20, and includes using `$`, `%`, `!`, `<...>` or a URL are
  left for PlantUML. For corpus files the image-source folder is the nearest enclosing
  `images-source` directory, or the repository when there is none; for a case it is the case folder.
- Runs `PLANTUML_SECURITY_PROFILE=SANDBOX`, headless, `--svg --disable-metadata --no-error-image`,
  with `!pragma layout smetana` supplied through `--config` (so line numbers are not shifted).
  One JVM per file, in a bounded worker pool, so errors are attributed per file; a file that exceeds
  the timeout is killed (whole process group) and recorded as `timeout`.
- Image names are PlantUML's own, which is the publisher's rule: the name after `@startuml`, else
  the file stem, with `_001`, `_002` for further unnamed images.
- Error lines are mapped from the expanded source back to the file and line; an error inside an
  included file is reported as `(at line N of file)` on the including diagram.
- Corpus: only `role=diagram`, `rendered_by_publisher=true`, `status=ok` rows are rendered.
  A row with `duplicate_of` is not rendered; its folder gets an `oracle.json` with
  `status: duplicate` and `duplicate_of` naming the file whose `official/` folder holds the images.
- Resumable: a file is skipped when its `oracle.json` has the same post-expansion source hash and the
  same PlantUML version, font hash, layout engine and security profile. Timeouts are always retried.

## oracle.json

`artifact`, `version`, `command`, `os`, `java`, `font_list_hash` (hash of `plantuml -printfonts`),
`layout_engine`, `security_profile`, `source`, `source_sha256`, `expanded_sha256` (after include
expansion), `status` (`ok`, `error`, `timeout`, `duplicate`, `no-diagram`: no complete `@startuml`..`@enduml` block, so the publisher emits neither image nor issue), `images` (name, bytes, sha256),
`errors` (`line`, `message`; line 0 when unknown), `seconds`, plus `corpus_id`/`repo` for the corpus.

A diagram with an error in any block gets `status: error`; blocks that did render keep their SVG.
Error images are never written.

## Font-metrics sidecar

`official/font-metrics.json` ([decision 1433](../../docs/decisions/1433-font-metrics-sidecar.md)) records, for every
text run (every `text` element, in document order) of every SVG of the folder, the width, line height and ascent that
the renderer's JDK text measurer gives on this host. Each image is bound to the SHA-256 of the measured bytes. The
host block (`HostIdentity`: host id, JDK font fingerprints, the oracle font list, plus the AWT font metrics
fingerprint) is recorded too. Font-dependent tests on another host read it to tell a font difference from a defect.
It is our measurement of the stored SVG text, not oracle output: the measuring is done by
`org.hl7.fhir.uml.text.FontMetricsProbe`, one JVM started by `font_metrics.py`, which reads the SVG bytes and refuses
bytes with another digest. The runner waits at most 120 s for each probe answer.

- **textLength cross-check** (owner answer of 2026-12-06). Every run is checked, on every path below, and the folder
  is refused, with nothing written, when a rule fails:
  - a run whose font cannot be read is refused;
  - every `textLength` attribute present must be a plain non-negative number;
  - the measured width must equal it within 0.01 px;
  - a run with a line break is compared without its breaks, the way the oracle measures it;
  - a run made only of en, em or thin spaces gets 0.01 px per character.

  The sidecar's `checks` block counts the runs, the checked runs (all must agree), the two special cases and the runs
  without a `textLength`. Coverage is partial: in the committed output 18,615 of 36,310 runs (51.3%) have no
  `textLength`, so nothing checks their widths, and 53 sidecars have no checked run at all.
- A render writes a `captured` sidecar for each folder it renders, and drops the stale one with the stale SVGs.
- An up-to-date folder that is not rendered again keeps a fully valid sidecar for its stored output, `captured` or
  not, without measuring. Fully valid covers schema, oracle block, host fields, font table and indexes, digests and
  check counts. Otherwise the folder gets a `remeasured` sidecar, after the cross-check and the baseline host check
  below.
- `--font-metrics-only` renders nothing and runs no PlantUML, not even `--version`. It writes `remeasured` sidecars for
  stored output, but only on a host whose OS, architecture and JDK font fingerprints (`fontFamiliesHash`,
  `fontMetricsHash`) equal those of a committed baseline host block (`testdata/corpus/baseline/scorecard.json`,
  `hosts/*.json`) that records the output's non-empty `font_list_hash` among its `oracleFontListHash` values. After a
  `JdkTextMeasurer` change, re-approve the baseline first.
- The writer only adds or replaces `font-metrics.json`. It never writes or deletes an SVG or `oracle.json`. It refuses
  a folder, writing nothing, in these cases:
  - a listed image is missing or has another SHA-256 than `oracle.json` records;
  - an SVG is not listed;
  - the probe measured other bytes, or its answer is malformed.

  An existing sidecar with the same measurements is left as it is, so its provenance is kept. A valid `captured`
  sidecar with other measurements is never replaced without `--force`: the folder is refused instead. A malformed or
  invalid one is stale and replaced. A sidecar failure is reported as `refused: …` and never touches `oracle.json`.
- Runner invocations on the same output folder must not run concurrently: other writers are not supported, as for
  the CLI's output folder (`docs/spec/image-names.md` §8), and there is no locking. Just before publishing, the writer
  re-reads the destination and keeps a valid `captured` sidecar that appeared meanwhile, unless `--force`. That
  protects only a capture the re-read sees: one published between that read and `os.replace` by such an unsupported
  concurrent run can still be overwritten.
- Before keeping an existing sidecar, the writer checks it against its SVGs without the JDK: the run texts, the
  coverage counts and every checkable stored width against its `textLength`. A sidecar that fails is stale.
- Output without images gets none. An SVG that is not well-formed XML is listed with `unreadable` and no runs.

The committed feature and publisher sidecars come from `run features --font-metrics-only --force` and
`run publisher --font-metrics-only --force` on the macOS reference host. `CommittedFontMetricsSidecarTest` fails when
they no longer match their SVGs, `oracle.json` or the committed baseline host, or, on the reference host, this JDK's
measurements. For the corpus on the reference host: `python3 tools/oracle/run corpus --font-metrics-only`.

Tests: `python3 tools/oracle/test_font_metrics.py` (standard library; a Python stand-in replaces the probe, and
PlantUML is never run).

## Windows

The runner is a Python script without an extension: run it as `py -3 tools\oracle\run corpus`. Set
`PLANTUML_JAR` to the jar (`$env:PLANTUML_JAR = "C:\tools\plantuml.jar"`) rather than relying on a `plantuml.cmd`
shim. A file that exceeds the timeout is killed with its process tree (`taskkill /T /F`), as the process group is
on POSIX (decision 1397). Clone to a short path such as `C:\jur`: the deepest `official/` paths are about 230
characters below the repository root.
