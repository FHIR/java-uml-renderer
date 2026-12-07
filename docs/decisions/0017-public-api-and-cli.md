# 0017 Public API, error containment and command line

Date: 2026-12-02. Work package: WP-1.11. No oracle was run.

## API shape (`org.hl7.fhir.uml`)

- `UmlRenderer` (builder, immutable, thread-safe), `RenderRequest` (source text, source name, optional resolver and
  limits that override the renderer's), `RenderResult` (images, issues, `hasErrors()`), `RenderedImage` (name, SVG
  text, `bytes()` as UTF-8). `RenderedImage` and `Issue` mirror the publisher's two small classes minus `File`: the
  caller maps its own file to the request.
- `RenderRequest.of(text)` takes decoded text; byte callers use `SourceText.decode`. The default source name is
  `diagram.puml`.
- One renderer holds one `JdkTextMeasurer`; `textMeasurer(...)` on the builder replaces it (used by the ERR-04 test).

## Pipeline

Split into blocks, then per block: preprocess, then by block kind. Only `@startuml` goes on; any other `@start...` kind
is an error issue at the block's `@start` line ("not yet supported"), no image. For `@startuml` the sequence parser
decides: `NOT_SEQUENCE` (class, state, description ... statements) gives the same error issue at the `@start` line.
Detection stays inside the sequence parser for now (decision 0014); a separate detector comes with the second family.
A block with an error produces nothing, the others are still rendered; image counters follow `ImageNames`, so a failed
block still uses up its counter.

## Containment (ERR-04) and limits (SEC-02)

- (Since decision 1441, `OutOfMemoryError` is no longer caught; it reaches the caller.)
- `render` catches `Exception`, `StackOverflowError`, `OutOfMemoryError` and `LinkageError` per block and for the whole
  call, and reports "Internal error: ..." (a stack overflow says the diagram is nested too deeply). Other `Error`s
  (for example `ThreadDeath`) are not caught. A throwing resolver is contained the same way.
- Source size, expanded lines, include depth and element count are enforced by the stages that own them (decision 0007,
  0014). The wall-clock layout budget is now for the whole source: each block gets what the earlier blocks left, and the
  sequence layout's cooperative deadline (checked as it places items) turns an overrun into the error "layout budget
  exceeded". A budget below the cost of one diagram therefore fails that diagram, it does not interrupt a running
  thread.
- Known soft spot: the multi-page pre-pass in `SequenceLayout` starts a fresh deadline per pass, so a diagram with
  `newpage` can use up to (pages + 1) times its block's remaining budget. Bounded, not unbounded; fix when WP-1.12 or the
  next engine touches the layout.
- Recursion: 90,000 nested `alt` groups (with the element limit lifted) end as an issue through the
  `StackOverflowError` catch. With default limits the element limit stops it first. No explicit nesting limit was added.

## Statics and system properties (API-04)

`JdkTextMeasurer` used to set `java.awt.headless`; that is a system-property write from library code and is removed. The
JDK font classes measure without a display, so nothing replaces it in the library. The command line sets the property in
`main` (it owns the process); embedders that want the guarantee set it themselves. The remaining statics are immutable
tables and constants (`NamedColors`, `KnownSkinparams`, defaults).

## `TextMeasurer` stays in `org.hl7.fhir.uml.text`

Plan section 6.3 puts it in the root package. Moving it drags `FontSpec` (its parameter) with it, touches 17 files
and changes nothing for callers who only use the default. Kept where it is; `UmlRenderer.Builder.textMeasurer` accepts it
from there. Move it together with `FontSpec` when a second measurer implementation (D7) is added.

## Command line (`org.hl7.fhir.uml.cli.Main`)

`render <file...> [-o dir]` (default directory: the current one), `--version`, `--help`. SVGs are written as
`<dir>/<image name>`; issues go to stderr as `file:line: error|warning: message`; stdout stays empty for `render`. Exit
status 0 ok, 1 when any issue is an error or a file cannot be read or written (the remaining files are still
processed), 2 for a usage error. Includes resolve relative to the including file and are confined to the folder of the
file named on the command line, symbolic links resolved first (`FolderIncludeResolver`, caller policy, in the CLI
module). `Main.run(args, out, err)` returns the status so it can be tested; `main` only adds `System.exit`.

The conformance harness keeps its own `SequenceSuite.renderSource` (it writes `result.json` and uses the corpus include
root); it was not switched to the public API in this package.
