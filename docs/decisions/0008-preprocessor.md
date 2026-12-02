# 0005 Preprocessor: scope, include rules, errors

Date: 2026-12-02. Work package: WP-1.2. Evidence: statement counts over `testdata/corpus/src`
(`!define` 522 lines in 88 files, `!include` 103, `!include_many` 15, `!includeurl` 48,
`!theme` 44, `!pragma` 26, `!$var` in one file, nothing else), and `CorpusPreprocTest` against the
stored oracle output.

## Scope

Built: comments, `!define` (no arguments), `!definelong`, `!undef`, `!$var = value` and `?=`,
`$var` substitution, `!ifdef`/`!ifndef`/`!else`/`!endif` (small, shares the define table), `!include`,
`!include_once`, `!include_many`, `!includesub`, `!pragma`, `!startsub`/`!endsub` markers.
`!theme` lines are passed through for the style stage (WP-5.x). Not built, because the corpus has no
use of them: `!define` with arguments, `!function`, `!procedure`, `!if`, `!while`, `%builtin()`,
`!import`. They are error issues naming the statement and its line (D8), not silent. `%date()` and
friends in text are not touched (they belong to the furniture stage, COM-12).

## Decisions

- **Blocks first, then preprocessing.** The publisher expands includes over the whole file before
  PlantUML finds blocks; here each block's lines are preprocessed after splitting. The only visible
  difference is for `!include` lines outside any block, which the publisher expands and then ignores.
- **Include rules are the publisher's** (`ImageSourceRenderer.expand`): only the part between the
  first `@start...` line and the next `@end...` line of an included file is used (the publisher
  looks for `@startuml` only; any kind is accepted here); a file is included once per source,
  whichever of `!include` and `!include_once` is used, unless `!include_many`; depth limit 20
  (`Limits.maxIncludeDepth`); a refused or missing file is an error on the include line.
- **The once-only memory is per source file, not per block**, because the publisher's expansion
  runs once per file. A file that two blocks of one source both `!include` is therefore present in
  the first block only. This looks like a publisher quirk; it is reproduced because the stored oracle
  output was made that way. To change it, create one `Preprocessor` per block. Definitions and
  variables start fresh in every block.
- **Substitution** replaces whole identifiers: a define name is replaced where it appears as a
  complete word (letters, digits, `_`), `$name` where `name` is a variable. Unknown variables stay
  as written. Values are substituted again up to 10 times and a line may not grow beyond 64 Ki
  characters, so a recursive definition is an error rather than a hang. The define table also applies
  to include targets (`!include FONTAWESOME/users.puml`) and pragma arguments.
- **URLs and the library.** Any include whose target contains `://`, and every `!includeurl`, is
  an error "Cannot include X: includes of URLs are not allowed" on that line, before the resolver is
  asked; the oracle's "Cannot open URL" files (13 of 14 checked; the 14th reaches a library include
  first) get an error on the same line. `!include <lib/file>` is an error naming the library (D6).
- **First error ends the block.** The publisher shows one error per diagram; later errors are
  mostly consequences. Warnings (unknown `!pragma`) do not stop anything.
- **Comments.** A line whose first non-blank character is `'` is dropped. `/'` opens a block comment
  only at the start of a line; `'/` closes it and text after it is kept. A `/'` later in a line is
  text: corpus files have labels like `"//'x'//"`. Comments are removed before directives are
  read, so a commented directive does nothing.
- **Continuation lines.** The corpus has no line ending in a backslash, so this is limited to
  directive lines: a `!` statement ending in `\` takes the next line (joined with one space).
  Ordinary diagram lines are never joined, because a label may end in a backslash.
- **`!pragma`.** Recorded in `PreprocessResult.pragmas` by lower-case name; the line is removed.
  `layout` and `teoz` are known; others warn. A trailing `' comment` is not part of the value.
- **Resolver contract.** The preprocessor calls `IncludeResolver.resolve(includingFile, target)`
  with the unquoted target; the including file is the diagram's name or the `name()` of the file
  that holds the directive. Exceptions and null results from a resolver are error issues.

## Findings from the corpus run

Over all 1,700 rendered `.plantuml`/`.puml` files: 124 mention `!include`; every file the oracle
rendered preprocesses without error except the 6 that include the standard library (the accepted
loss D6); 13 URL-include failures are reproduced, on the same line the oracle reported. The
`ihe-ro` theme failures are not preprocessor errors here: `!theme` is not resolved in this stage.

## Test data

`testdata/features/preproc/PRE-01..08`, `PRE-13`, `ERR-02`, and `SRC-07` (comment removal) have
hand-written `expected-preproc.txt` files read by `FeatureCaseTest`. The corpus test is skipped when
`testdata/corpus/src` is absent; `UML_CORPUS_DIR` (system property or environment variable) points
it at another checkout's corpus.
