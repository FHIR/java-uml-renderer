# 0004 Source layer: blocks, names, line origins, issues, limits

Date: 2026-12-02. Work package: WP-1.1. Evidence: the stored oracle output for all corpus files
(`CorpusSourceTest` compares our image names with `oracle.json` for every `ok` and `no-diagram` file
that does not use `newpage`; all match).

## Decisions

- **Block detection is textual and comes before any comment handling.** A start line is `@start`
  plus letters (the block kind, lower-cased), after optional white space and an optional `/'`. Two
  corpus files comment out their start line (`/' @startuml name`) and still render under that name.
- **A block ends at the next line that starts with `@end`**, whatever follows. A corpus file ends
  with `@endum` and renders. A second `@start` inside an open block is content. A block with no end
  yields nothing and no issue, as the publisher does (18 corpus files).
- **Image names follow the publisher** (name after `@startuml`, else the source stem, `_001`... for
  the second and later unnamed images, the counter counting unnamed blocks only), with one
  deviation: a trailing `.png` is dropped as well as `.svg`. The publisher's code strips only `.svg`,
  but the command line it replaces, and so the stored oracle output, names a block
  `@startuml x.png` `x.svg`. Quotes around a name are removed; spaces stay.
- **Two blocks that end up with the same name are not reported here.** The publisher overwrites;
  the public API stage can add a warning when it assembles the result.
- **Line origins** are `SourceLine(text, file, line)`. `SourceLine.report` implements the
  publisher's mapping: a line in the diagram's own file is reported at that line; a line in an
  included file is reported on the diagram at line 0 with " (at line N of name)" appended.
- **Public types of this layer** live in `org.hl7.fhir.uml`: `Issue` (severity ERROR or WARNING,
  file, line, message; mirrors the publisher's `ImageIssue` plus severity), `Limits` (immutable,
  `with...` methods, validated), `IncludeResolver`. The resolver returns decoded text, not bytes, and
  a three-way result (found with a stable name, not found, refused with a reason) so the
  publisher's "not in an image source folder" and "no such file" messages can differ.
  `RenderRequest`, `RenderResult` and `RenderedImage` are not stubbed: nothing in this layer needs them.
- **Limits defaults:** 1 Mi characters of source, 100,000 expanded lines, include depth 20 (the
  publisher's), 20,000 elements, 30 s layout. They are guesses bounded by the corpus maximum (25 KB,
  471 lines per file) and can be tuned. Source size is enforced in `BlockSplitter`; the others by the
  stages that own them.
- **Encoding:** `SourceText.decode` drops a UTF-8 byte-order mark and replaces malformed bytes
  with U+FFFD; lines split on CRLF, LF or CR. Callers that already hold a `String` pass it as is.

## Test data

Cases `testdata/features/source/SRC-01..08` have hand-written `expected.txt` files (no oracle is
involved: these stages are about what the source says). `FeatureCaseTest` runs them. SRC-08's
`case.puml` keeps its byte-order mark and CRLF endings through `.gitattributes`.
