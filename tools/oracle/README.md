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
```

Options: `-j N` workers (default: half the CPUs), `--timeout S` per file (default 120),
`--force` re-render even if up to date, `--limit N`.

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

## Windows

The runner is a Python script without an extension: run it as `py -3 tools\oracle\run corpus`. Set
`PLANTUML_JAR` to the jar (`$env:PLANTUML_JAR = "C:\tools\plantuml.jar"`) rather than relying on a `plantuml.cmd`
shim. A file that exceeds the timeout is killed with its process tree (`taskkill /T /F`), as the process group is
on POSIX (decision 1397). Clone to a short path such as `C:\jur`: the deepest `official/` paths are about 230
characters below the repository root.
