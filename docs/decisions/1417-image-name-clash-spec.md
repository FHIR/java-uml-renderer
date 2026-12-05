# 1417 Image-name clash: spec session

Date: 2026-12-05. Work item 17 of [decision 1414](1414-owner-answers-after-m7.md): "Run a spec session on the
image-name clash", the open item 1 of [decision 1401](1401-user-documentation.md). Spec:
[spec/image-names.md](../spec/image-names.md). This is a spec session: the oracle (PlantUML 1.2026.10) was run as a
separate process and only its output files were read. No implementation code was changed. The implementation
package follows from the spec.

## Findings

1. **The clash that decision 1401 recorded does not happen in the oracle.** The command line counts the images of
   unnamed blocks, pages included, not the blocks themselves. Take an unnamed block with a `newpage`, followed by
   another unnamed block. The oracle gives `case.svg`, `case_001.svg` (page 2) and `case_002.svg`. Our library gives
   `case.svg`, `case_001.svg` and `case_001.svg` again, so the second block overwrites page 2 when written to disk.
   The rule we copied from the publisher's `ImageSourceRenderer` (decision 0007) numbers blocks. That code says it
   keeps the command line's names, but on this input it does not.
2. **Named blocks move the unnamed counter by their page count less one.** A named block's own pages are always
   `name`, `name_001`, ... A failing block counts as one image whatever its `newpage` lines.
3. **Real clashes come only from names**: two blocks with the same name, a name equal to a generated one
   (`case_001`, or the stem), `x.svg`/`x.png`/`x`, or names differing only in folders. In every case the oracle
   overwrites without a message, and the last file written wins. Nothing is renamed. On this macOS volume, which
   ignores case, names differing only in case also overwrite (first spelling, last content). That outcome depends
   on the host.
4. **The `@startuml(...)` form**: parentheses attached to the keyword belong to the start token and are not a
   name, and anything attached after them is not a name either. Text after white space is the name, even
   `(id=bar)`. Ours strips any parentheses, with or without the space. The corpus uses neither form.
5. **The corpus is unaffected.** It has no repeated name within a file, no `newpage` in a rendered file, no `_NNN`
   or folder name and no parentheses form. 8 of 191 repositories have clashes **across** files, which the publisher
   handles (first in sorted order wins, with a warning).

## Chosen contract

[spec/image-names.md](../spec/image-names.md) section 4 gives the full rules. In short:

- **Numbering follows the command line.** Counter `U` starts at 0 per source. An unnamed block's images are
  `stem`+suffix(`U`...), then `U` grows by its image count. A named block's images are `name`, `name_001`, ...,
  then `U` grows by its image count less one. A failed block counts as one image. A folder-only name counts as
  unnamed (a deliberate difference, spec 4.5).
- **The start token runs to the first white space** (`BlockSplitter`), as in finding 4.
- **Clashes are resolved as the oracle does, but not silently.** An exact repeat of a name removes the earlier image
  from `RenderResult.images()` and keeps the later one, which matches the oracle's file set and content. A
  warning is added at the later block's start line:
  `The image name "<name>" is used again; the image from the block at line <L> is replaced`. Names that are the same
  only when case is ignored are both kept, with the warning
  `The image names "<earlier>" and "<later>" differ only in case; on a case-insensitive file system one replaces the other`.
  Warnings never change the status.
- **CLI across files**: the first file to write a name wins in a run (names compared ignoring case). A later file's
  image of the same name is not written, and a warning is printed.

### Why mimic, and not rename

The alternative was a deterministic renaming (for example a `_dup` suffix) that keeps every image. It was rejected:

- IG pages refer to images by the names the command line gave them. A new name would be an image no page includes,
  and the image the page does include would change from the last block to the first.
- T0 compares image names with the oracle's. A renamed image is an extra file, and T0 fails.
- The overwrite is deterministic, so mimicking it is unambiguous. Unlike the oracle, the library reports it. The
  result has unique names, so every caller (the CLI, a suite writing files, the publisher after integration) gets the
  same set however it writes.

**Consequences for IG authors.** With the oracle, or the old templates, two blocks with the same name silently
showed the later diagram. They still do, but the author now gets a warning naming both lines. An unnamed block with
pages followed by another unnamed block now gets the command line's names. Before this change the CLI overwrote page
2. An author who referred to `x_001.svg` expecting the second block, as the old caution in
[pages-and-file-names.md](../user/pages-and-file-names.md) implied, must refer to `x_002.svg`. No corpus file is in
this position. Names that differ only in case keep both images (stable across hosts), with a warning, because on
macOS and Windows one would replace the other.

## Feature cases and official output

Generated with `tools/oracle/run testdata/features/errors/<case>` (PlantUML 1.2026.10, macOS arm64, Java 21.0.6), one
call per case. Each case has `case.puml`, `case.md` and `official/` (SVGs and `oracle.json`). No `ours/` snapshots
exist or are needed for this suite. The feature cases are under `testdata/features/errors/`:

- `SRC-04-newpage-then-unnamed`, `SRC-04-unnamed-then-newpage`, `SRC-04-named-pages-advance-counter`,
  `SRC-04-named-first-with-pages`, `SRC-04-leading-newpage-counts`, `SRC-02-start-parentheses`. These 6 fail T0 today
  and must pass after the implementation.
- `ERR-06-failing-block-with-newpage`, `ERR-06-failing-named-block`, `ERR-06-unknown-kind-between`. These pass today
  and must keep passing.
- `SRC-12-same-name-twice`, `SRC-12-name-equals-generated`, `SRC-12-named-stem-then-unnamed`,
  `SRC-12-named-page-replaced-by-unnamed`, `SRC-12-generated-name-then-named-pages`, `SRC-12-svg-png-suffix-same`.
  These pass at file level today, because the suite writes images in order and the last one wins on disk.

They are in the error suite because it is the one feature suite that renders whole sources through `UmlRenderer`,
scores the image-name set at T0 and content at T1 to T3, and has no snapshot gate. The harness cannot see two images of
the same name in one result: it reads names from the files in a folder. So spec 4.4's de-duplication and warnings
are tested by unit tests (brief below). No harness change is needed. The host-dependent case-only clash and the
folder forms (spec 4.5) have no feature case.

## Implementation brief

Engineering package. It works from the spec, the cases and the stored output, and never runs the oracle.

Files:

- `org.hl7.fhir.uml.core/.../source/BlockSplitter.java` `parseStart`: start token to the first white space
  (spec 4.2). Quote removal as today.
- `.../source/ImageNames.java`: replace the up-front `assign` with a per-source counter, for example
  `ImageNames.Counter` with `BlockName next(SourceBlock)` (first image number from `U`) and
  `advance(BlockName, int images)` (`U += n` unnamed, `n - 1` named; a failed block passes 1). Keep `fileName`,
  `stem` and `fromDeclared` unchanged. Update the class comment: the rule is the command line's (spec 3), not the
  publisher code's.
- `.../UmlRenderer.java` `renderAll`/`renderBlock`: take the block's name before it renders, and advance by the
  images it added (1 if none). Then apply the clash step of spec 4.4, which needs each image's block start line,
  and add the two warnings with the exact texts above. `RenderResult`/`RenderedImage` javadoc: names are unique
  within a result.
- `org.hl7.fhir.uml.cli/.../Main.java` `render`: a per-run set of written names, compared ignoring case, with first
  wins and the warning `<file>: warning: <name> was already written from <earlier file>; not overwritten` (spec 4.6).
- Callers of `ImageNames.assign` in tests move to the counter: `FeatureCaseTest`, `CorpusSourceTest`,
  `SequenceCasesTest`, `ClassCasesTest`, `ObjectCasesTest`, `GraphCasesTest`, `DescriptionCasesTest`,
  `ImageNamesTest` (core), and `SequenceSuite`, `DataSuite` (conformance).
  `SequenceSuite.renderSource` must advance by its page count. The source-stage `expected.txt` files name only a
  block's first image, and none of them follows a block with pages, so they do not change.

Tests (each must fail before the change):

- `ImageNamesTest`: the numbering of E01, E03, G01, G02, F05, F01 and G03 (spec section 2), as names from
  counts.
- `BlockSplitterTest`: the H01 and H05 forms.
- A core renderer test (for example `ImageNameClashTest`): E06 gives one image, the second block's, and the warning
  text and line. A three-way repeat gives two warnings. `Flow`/`flow` keeps both, with the case warning. `a/x`, `b/x`
  is an exact clash. The status is unchanged by the warnings. F07 gives `case.svg`, `case_001.svg` with no warning.
- `MainTest` (cli): two files producing the same name: the first is kept, there is a warning, and the exit code is
  unchanged.
- `ErrorSuiteTest`: raise `CASES` to 118 and `CASES_T0` to 108 (102 measured now, plus the 6 failing cases above).
  Update its comment.

User docs (plan §10):

- [pages-and-file-names.md](../user/pages-and-file-names.md): rewrite the "Later blocks without a name" and "Pages"
  rows with the image-count rule and an example (E01, G01). Replace the "Caution: name clashes" box with the clash
  rules and their warnings. Add the `@startuml(...)` form and the folder-only name. Correct the `newpage` in class
  diagrams sentence once ours is checked (follow-up 3).
- [differences.md](../user/differences.md): folder names are flattened (spec 4.5). Case-only clashes keep both
  images. Across files in the CLI, the first file on the command line wins.
- [spec/sequence.md](../spec/sequence.md) section 8 and [spec/errors.md](../spec/errors.md) section 1: one line each
  pointing to spec/image-names.md for names.

## Choices not covered by the plan

- Mimic the oracle's last-writer-wins within a source, with warnings, instead of renaming (above).
- A folder-only name stays unnamed. Names with folders keep only their last segment. Both differ from the
  command line's subfolders, which the publisher's single includes folder cannot hold.
- Case-only clashes keep both images. This is host-independent; the oracle's result depends on the file system.
- The CLI keeps the first file's image across files. This matches the publisher and, for a sorted command line, the
  oracle.
- The feature cases live in `testdata/features/errors/` with SRC IDs, and a new feature ID SRC-12 is proposed for
  clashes.

## Follow-ups for the final docs pass

1. `docs/features.md`:
   - SRC-03: the counter counts images, not blocks (spec/image-names.md).
   - SRC-04: cases `SRC-04-*` in `features/errors`. Status after the implementation.
   - New row **SRC-12**, "Image-name clashes inside one source: the last image of a name wins, with a warning".
     Evidence 0 / 0 in the corpus. P2, M7. Cases `SRC-12-*`. Status "Spec'd (decision 1417)" until implemented.
   - SRC-02: the `@startuml(...)` form, case `SRC-02-start-parentheses`.
   - ERR-06: the three new `ERR-06-*` cases.
2. `docs/handover/`: add spec/image-names.md to the code map and traceability where specs are listed.
3. `newpage` in a class diagram is accepted by the oracle: one image, lines after it not drawn (spec 2.7).
   pages-and-file-names.md says it is an error. Check ours and correct one or the other (class spec owner).
4. Publisher (D14, out of scope): `ImageSourceRenderer` numbers blocks and keeps the first image within a source.
   Both differ from the command line. Adopting the library fixes both within a source. Raise with the owners at
   integration.
5. Oracle runner: refuse, or report, two outputs with the same base name in different subfolders (spec section 6).
6. Linux observation of the case-only clash (E10) during the cross-host work, for the record only. The contract
   does not depend on it.

## Clean room

Only the oracle's written files, exit codes and `-stdrpt` output were read. No PlantUML or Graphviz source, jar or
documentation was opened. HL7's Apache-licensed `fhir-ig-publisher` (`ImageSourceRenderer`, `PublisherGenerator`)
was read for the IG invocation and its naming code, as plan §2 allows.

## Verification

Run on 2026-12-05, macOS arm64, JDK 21.0.6, Maven 3.9.11. Oracle probes: 45 inputs (spec section 2; a 46th, `-pipe`, was not observed), run with the
command line in spec section 1. `./mvnw verify -pl org.hl7.fhir.uml.conformance -am -Dtest=ErrorSuiteTest
-Dsurefire.failIfNoSpecifiedTests=false` passes: the error suite has 118 cases, T0 102.
The full `./mvnw verify` (without the corpus) gives BUILD SUCCESS: core 1154 tests (17 skipped), cli 7, conformance
138 (12 skipped). The feature cases are commit `47f0afa1`.
