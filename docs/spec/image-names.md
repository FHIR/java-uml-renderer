# Image names: blocks, pages and clashes (SRC-02, SRC-03, SRC-04, SRC-12, ERR-06)

Behaviour spec for the image-name clash ([decision 1414](../decisions/1414-owner-answers-after-m7.md) item 17; written in
[decision 1417](../decisions/1417-image-name-clash-spec.md)). It records what the oracle writes, and under which file names,
for a source with several blocks, pages, repeated names and names that equal generated ones. It then states the naming
contract of our library (`org.hl7.fhir.uml.source.ImageNames` and its callers). It never says how the reference decides
anything: every rule below is read off the files the oracle wrote.

No existing spec owned naming. The rule lived in [decision 0007](../decisions/0007-source-layer.md) (written from the
publisher's code and the corpus, which has no file that tells the two rules apart), with fragments in
[errors.md](errors.md) section 1 (a failing block uses up its number) and [sequence.md](sequence.md) section 8 (page
names). A spec of its own keeps the contract in one place. Section 4 replaces the counting rule of decision 0007.

## 1. Oracle and invocation

Oracle: PlantUML 1.2026.10 (`a00edda`, built 2026-11-11), `/opt/homebrew/bin/plantuml`, macOS Darwin 27.2.0 arm64,
Java 21.0.6, on an APFS volume that ignores case in file names. Every probe ran in an empty work folder holding
the source files and a `.config` file with the single line `!pragma layout smetana`. The command matches what
`tools/oracle/oracle_common.py` `render()` runs:

```
PLANTUML_SECURITY_PROFILE=SANDBOX JAVA_TOOL_OPTIONS=-Djava.awt.headless=true \
  plantuml --svg --disable-metadata --no-error-image --config .config -stdrpt:1 --output-dir out case.puml
```

Variants are named in the table: several source files on one command line (E15, E16, F08, F09, X, Y), the
same with `--threads 1` (Y), and no `--output-dir`, so output goes next to the source (E17). A `-pipe` probe was not observed. It waits for standard
input, which the probe did not give it, and the IG never used it.

**IG use.** The IG templates ran the PlantUML command line over the `images-source` folders. Each block, and each
page of a block, became one SVG file in the includes folder, and pages refer to them as `{% include name.svg %}`.
The publisher's in-process replacement, `ImageSourceRenderer` in `fhir-ig-publisher` (HL7, Apache-2.0; read at
`83a072d2`, introduced in `c2a6fa2d`), says in its class comment that it keeps the command line's names. The oracle
runner runs the command line above, one process per source file. It collects every `*.svg` below `out/` by **base
name** (subfolders are flattened) and stores them in `official/`. The command line is therefore the reference for
names. Section 5 lists where the publisher's code differs from it.

Each block was given distinct message texts (`m<block>p<page>`, for example `m2p1` for block 2, page 1). The marker in the
table says which block and page each written file holds, so an overwrite shows as a missing marker.

## 2. Observations

`stem` is the source file's name without its extension (`case` for `case.puml`). "u" is an unnamed block (`@startuml`
alone); a name is written as it appears after `@startuml`; `(3p)` means three pages (two `newpage` lines). Status is
`ok` unless noted. `rc` 200 is the exit code for a source with a failing block.

### 2.1 Unnamed blocks and pages

| ID | Blocks (in order) | Files written = content |
|-|-|-|
| E01 | u (2p), u | `case.svg`=m1p1, `case_001.svg`=m1p2, `case_002.svg`=m2p1 |
| E02 | u (3p), u, u | `case`=m1p1, `case_001`=m1p2, `case_002`=m1p3, `case_003`=m2p1, `case_004`=m3p1 |
| E03 | u, u (2p), u | `case`=m1p1, `case_001`=m2p1, `case_002`=m2p2, `case_003`=m3p1 |
| E19 | u (2p), u (2p) | `case`=m1p1, `case_001`=m1p2, `case_002`=m2p1, `case_003`=m2p2 |
| F05 | u (leading `newpage`, then one message), u | `case`=empty page, `case_001`=m1p2, `case_002`=m2p1 |
| K03 | u, an empty block (`@startuml` then `@enduml`), u | `case`=m1p1, `case_001`=empty, `case_002`=m3p1 |
| F14 | u, u holding only `newpage`, u | `case`=m1p1, `case_001`=empty (one image: a `CLASS` diagram with no entity, [errors.md](errors.md) section 9), `case_002`=m3p1 |
| F06 | u, `@startmindmap` u, `@startjson` u, u | `case`=m1p1, `case_001`=mindmap, `case_002`=json, `case_003`=m4p1 |
| F10 | u, `@startsalt` u, u | `case`=m1p1, `case_001`=salt, `case_002`=m3p1 |
| E17 | E01 without `--output-dir` | the same three names as E01, written next to the source |

### 2.2 Named blocks and pages

| ID | Blocks | Files written = content |
|-|-|-|
| E04 | `flow` (2p), `flow_001` | `flow`=m1p1, `flow_001`=**m2p1** (the second page of `flow` is overwritten) |
| E05 | `flow_001`, `flow` (2p) | `flow`=m2p1, `flow_001`=**m2p2** (the block named `flow_001` is overwritten) |
| F04 | u, `flow` (2p), u | `case`=m1p1, `flow`=m2p1, `flow_001`=m2p2, `case_002`=m3p1 |
| G01 | u, `flow` (3p), u, `other` (2p), u | `case`=m1p1, `flow`/`flow_001`/`flow_002`=m2p1..3, `case_003`=m3p1, `other`/`other_001`=m4p1..2, `case_005`=m5p1 |
| G02 | `flow` (3p), u, u | `flow`/`flow_001`/`flow_002`=m1p1..3, `case_002`=m2p1, `case_003`=m3p1; no `case.svg` |
| F12 | `x.png` (2p) | `x.svg`=m1p1, `x_001.svg`=m1p2 |
| F13 | `sub/x` (2p) | `out/sub/x.svg`=m1p1, `out/sub/x_001.svg`=m1p2 |

### 2.3 Failing blocks

| ID | Blocks | Files written = content | Error |
|-|-|-|-|
| E14 | u (2p), u failing, u | `case`=m1p1, `case_001`=m1p2, `case_003`=m3p1 | line 7 |
| F01 | u, u (2p) failing on page 2, u | `case`=m1p1, `case_002`=m3p1 | line 7 |
| F02 | u, u (2p) failing on page 1, u | `case`=m1p1, `case_002`=m3p1 | line 5 |
| F03 | u, `broken` failing, u | `case`=m1p1, `case_001`=m3p1 | line 5 |
| G03 | u, `broken` (2p) failing on page 2, u | `case`=m1p1, `case_001`=m3p1 | line 7 |
| H03 | u, `@startfoo` u, u | `case`=m1p1, `case_002`=m3p1 | no line |
| H04 | u, `@startfoo named`, u | `case`=m1p1, `case_001`=m3p1 | no line |

### 2.4 Clashes inside one source

| ID | Blocks | Files written = content |
|-|-|-|
| E06 | `same`, `same` | `same.svg`=m2p1 only |
| E18 | `same` (2p), `same` (2p) | `same`=m2p1, `same_001`=m2p2 |
| E07 | u, `case_001`, u | `case`=m1p1, `case_001`=**m3p1** (the named block is overwritten) |
| E08 | `case`, u | `case.svg`=m2p1 only |
| E09 | u, `case` | `case.svg`=m2p1 only |
| G06 | `case_002`, u (3p) | `case`=m2p1, `case_001`=m2p2, `case_002`=**m2p3** |
| E11 | `x.svg`, `x.png`, `x` | `x.svg`=m3p1 only |
| E12 | `a/x`, `b/x` | `out/a/x.svg`=m1p1, `out/b/x.svg`=m2p1 (no clash on disk; the same base name) |
| E10 | `Flow`, `flow` | one file, `Flow.svg`=**m2p1** (this volume ignores case: the first spelling, the last content) |
| K02 | `Flow`, `flow`, `FLOW` | one file, `Flow.svg`=**m3p1** |
| F07 | `some/folder/`, u | `out/some/folder/case.svg`=m1p1, `out/case.svg`=m2p1 |
| G07 | `some/folder/` (2p), u | `out/some/folder/case.svg`=m1p1, `out/some/folder/case_001.svg`=m1p2, `out/case_001.svg`=m2p1 |

No probe printed a warning or other message about an overwrite. Standard output and standard error held only the
`-stdrpt:1` error blocks of failing blocks and the JVM's `Picked up JAVA_TOOL_OPTIONS` line.

### 2.5 The text after the keyword

| ID | Start lines | Files written = content |
|-|-|-|
| E13 | `@startuml(id=foo)`, u | `case`=m1p1, `case_001`=m2p1 |
| H01 | `@startuml(id=foo)`, `@startuml (id=bar)`, `@startuml(foo)`, u | `case`=m1p1, `(id=bar).svg`=m2p1, `case_001`=m3p1, `case_002`=m4p1 |
| H02 | `@startuml(id=foo)` (2p), u | `case`=m1p1, `case_001`=m1p2, `case_002`=m2p1 |
| H05 | `@startuml(id=foo) named`, `@startuml(id=x)named2`, u | `named.svg`=m1p1, `case`=m2p1, `case_001`=m3p1 |
| K01 | `@startuml-dash`, `@startuml_us`, `@startuml:colon`, `@startuml"q"`, `@startuml<TAB>tabbed`, `@startuml(id=foo) "quoted name"`, u | `case`=m1p1, `case_001`=m2p1, `case_002`=m3p1, `case_003`=m4p1, `tabbed.svg`=m5p1, `quoted name.svg`=m6p1, `case_004`=m7p1 |

So any character attached to the keyword (`(`, `-`, `_`, `:`, `"`) starts a token that runs to the next white
space, and a tab separates like a space. Earlier cases that still hold: quotes around a name are removed, spaces inside are kept, and a trailing `.svg` or `.png` is
dropped (`SRC-02-named-blocks`).

### 2.6 Several source files in one run

| ID | Command line order | Files written = content |
|-|-|-|
| E15 | `case.puml` (u, u), `case_001.puml` (u) | `case`=m1p1, `case_001`=m2p1 (from `case.puml`) |
| E16 | the same two files, reversed | the same result |
| F08 | `a.puml` (`same`), `z.puml` (`same`) | `same.svg`=m1p1 (from `a.puml`) |
| F09 | the same two files, reversed | the same result |
| X00-X05 | F08 and F09 again, six runs each | `a, z` order: m2p1, m1p1, m2p1, m2p1, m1p1, m1p1; `z, a` order: m2p1, m1p1, m2p1, m2p1, m2p1, m1p1 |
| Y00-Y02 | F08 and F09 with `--threads 1`, three runs each | always the **last argument's** image: m2p1 for `a, z`, m1p1 for `z, a` |

**Across files the oracle's result is not deterministic.** With its default settings the command line renders
several files concurrently, so which file's image survives changes from run to run (X). With `--threads 1` it
renders them in argument order and the last argument wins (Y). The first runs (E15, E16, F08, F09) only looked
consistent by chance. Two independent reviews reproduced the race. Section 4.6 sets our CLI's rule.

### 2.7 A side observation (not naming)

`newpage` in a class diagram (`class m1a`, `newpage`, `class m1b`) is accepted. It gives **one** image, which
draws only `m1a` (G04, F11). In an activity diagram it is `Syntax Error?` at the `newpage` line (G05).
[pages-and-file-names.md](../user/pages-and-file-names.md) says that both are errors; the class half does not
match this oracle. This is outside the naming contract. It is a follow-up in decision 1417.

## 3. The oracle's rule, as observed

For one source file, all observations above fit this rule:

1. A block's images are its pages, in order. A block that fails counts as **one** image, whatever its `newpage` lines
   (E14, F01, F02, G03, H03). A block of a kind the oracle renders but we do not draw (salt) counts as its own images (F10).
2. A block is **named** when the text after the start token (see 4) is a usable name. Its images are `name.svg`,
   `name_001.svg`, `name_002.svg`, ... The page suffix starts at 1 for every named block, so it does not depend on
   other blocks (F04, G01). The name may hold folders: with `--output-dir` the files go into those subfolders (F13).
   A name ending with `/` names only a folder. The block then uses the stem as its name inside that folder (F07, G07).
3. One counter `U`, starting at 0, numbers the images of the **unnamed** blocks. An unnamed block's images are
   `stem` + suffix(`U`), suffix(`U+1`), ..., where suffix(0) is empty and suffix(n) is `_` plus n in at least three
   digits. Afterwards `U` grows by the block's image count. A **named** block (rule 2, folder-only names included)
   also moves `U`: by its image count **less one** (F04: 2 pages, +1; G01: 3 pages, +2; G02; E07 and F03: 1 image, +0).
   Equivalently, the first image of an unnamed block is numbered by the count of all images before it, less the
   count of named blocks before it.
4. The start token is `@start` followed by its keyword and everything attached to it, up to the first white space.
   The name is the rest of the line after that white space, trimmed. So `@startuml(id=foo)` and
   `@startuml(id=x)named2` have no name, while `@startuml (id=bar)` is named `(id=bar)` and
   `@startuml(id=foo) named` is named `named` (E13, H01, H02, H05). Any attached character starts the token:
   `@startuml-dash`, `@startuml_us`, `@startuml:colon` and `@startuml"q"` have no name; a tab is white space; and
   `@startuml(id=foo) "quoted name"` is named `quoted name` (K01).
5. Files are written in source order, block by block and page by page. A file name that is already written is
   **overwritten without any message**: the last writer wins (section 2.4). Nothing is renamed or suffixed to avoid a
   clash. On a file system that ignores case, names that differ only in case also overwrite: the first spelling
   remains, with the last content (E10). On a case-sensitive file system they would be two files. This was not
   observed here because only macOS was used, so this one outcome depends on the host.

Corpus check. No corpus file has two blocks that end up with the same name, a block with `newpage` in a rendered file
(the two corpus files with `newpage` have it outside a block or render nothing), a name ending in `_NNN`, a folder in a
name, or the `@startuml(...)` form. 454 of 2,041 blocks are named, and two corpus files have 12 unnamed blocks each.
Changing the counting rule therefore changes no corpus image name. Across files, 8 of 191 repositories render the same
image name from two sources (for example `HL7/davinci-epdx`, `pdex/bulk-p2p-exchange.plantuml` and
`bulk-p2p-exchange.plantuml`). That is the publisher's concern (section 5), not one library call's.

## 4. Our contract

`UmlRenderer.render` renders one source. Its `RenderResult.images()` follow these rules.

### 4.1 Blocks and image counts

Each complete block takes part in naming, in source order, including a block that fails for any reason (syntax, an
unknown or undrawn kind, a preprocessor error, a limit or the layout budget). The block's **image count** is
`n = max(1, number of images it produced)`, for **every** complete block. A block that produces nothing therefore
counts as one image whatever the reason: it failed, or a caller skipped it without an error (a suite's "not a
sequence diagram" branch, for example). An empty block renders one image in the oracle (K03; [errors.md](errors.md)
section 3), and ours renders one too, so it needs no special case. Incomplete blocks, and text outside blocks, take
no part ([errors.md](errors.md) section 3).

### 4.2 The start token and the name

`BlockSplitter` takes the name as in section 3 rule 4. After `@start` and the keyword letters, everything up to the
first white space belongs to the start token and is ignored. The declared name is the rest of the line, trimmed, with
surrounding quotes removed as today. White space means a space or a tab. Today any `(...)` after the keyword is
stripped, whether or not white space separates it, and any other attached text is the name. Both change:

| Start line | Today | Contract |
|-|-|-|
| `@startuml (id=bar)` | unnamed | `(id=bar)` |
| `@startuml(id=x)named2` | `named2` | unnamed |
| `@startuml-dash`, `@startuml_us`, `@startuml:colon` | `-dash`, `_us`, `:colon` | unnamed |
| `@startuml"q"` | `q` | unnamed |
| `@startuml<TAB>tabbed` | `tabbed` | `tabbed` (unchanged) |
| `@startuml(id=foo) "quoted name"` | `quoted name` | `quoted name` (unchanged) |

`ImageNames.fromDeclared` is unchanged: only the last path segment counts, a trailing `.svg` or `.png` is dropped
(case-insensitively), control characters become `_`, and an empty, `.`, `..` or folder-only (`x/`) name means "no
name".

### 4.3 Numbering

With `stem = ImageNames.stem(sourceName)` and `U = 0` at the start of the source, for each block in order:

- **Named** (`fromDeclared` gives a name `b`): image `i` (0-based) is `fileName(b, i)`, so `b.svg`, `b_001.svg`, ...
  Then `U += n - 1`.
- **Unnamed** (no usable name, a folder-only name included): image `i` is `fileName(stem, U + i)`. Then `U += n`.

`fileName(base, 0)` is `base.svg`, and `fileName(base, k)` is `base_` + `k` zero-padded to three digits + `.svg`, as today.
A block whose name is only a folder counts as **unnamed** here. That deliberately differs from the oracle
(section 3 rule 2), which treats it as named inside the folder; see 4.5.

The first image number of a block depends only on earlier blocks, so it is known before the block renders. `U` moves
once the block's image count is known.

### 4.4 Clashes inside one source

After numbering, the images are taken in source order (block, then page). Each is compared with the images kept so
far, and gets **at most one** warning. The names in warning messages are the full file names, including `.svg`.

- **Same name** (exact, case-sensitive): the earlier image is **removed** from the result and the later one is kept,
  in its own position. This matches the oracle's last-writer-wins file set and content. A **warning** is added, at the
  later block's start line, in the source's file:
  `The image name "<name>" is used again; the image from the block at line <L> is replaced`, where `<L>` is the
  start line of the block whose image is removed. One warning per replaced image.
- **Same name ignoring case** (Locale.ROOT lower case) but not exactly the same, and no exact repeat: **both are
  kept**, and a warning is added at the later block's start line, naming the **first** kept image whose name equals
  it ignoring case:
  `The image names "<earlier>" and "<later>" differ only in case; on a case-insensitive file system one replaces the other`.
  So `Flow`, `flow`, `FLOW` keep three images and give two warnings, both naming `Flow`. On a file system that
  ignores case they become one file when written: the oracle on macOS writes `Flow.svg` holding the third block (K02).

An image that replaces an exact repeat gets only the exact-repeat warning, even if another kept image also equals
it ignoring case (`Flow`, `flow`, `flow`: one case warning for the second, one exact warning for the third).

A warning never changes the outcome: the status stays `ok` or `error` from the errors alone, and no image is renamed.
After this step no two images of one `RenderResult` have the same name.

### 4.5 Folders in names

Names are file names only (decision 0007, kept). `@startuml a/x` and `@startuml b/x` both give `x.svg`, which is an
exact clash under 4.4. The oracle writes `a/x.svg` and `b/x.svg` (E12). A folder-only name gives the stem as an unnamed
block (4.3). The oracle writes `some/folder/case.svg` and does not move the unnamed counter (F07, G07). Under our
rule F07 gives `case.svg` (block 1) and `case_001.svg` (block 2), with no clash. The publisher writes every image
into one folder, so a subfolder cannot be reproduced there. No corpus file uses either form. Flattening can lose an
image (`a/x` then `b/x` keeps only `b/x`'s, with the warning of 4.4). Both departures are proposed here and listed for
owner confirmation in decision 1417. The oracle runner flattens such output as well (section 6).

### 4.6 Across sources, and the CLI

The library sees one source per call, so clashes between files are its callers' concern. The oracle's result across
files is a race (section 2.6), so there is no oracle behaviour to copy. The CLI (`org.hl7.fhir.uml.cli.Main`,
`render <file...> [-o dir]`) **keeps today's behaviour**: it writes each file's images in argument order, so a later
image replaces an earlier one of the same name. That is deterministic and equals the oracle with `--threads 1`. It
adds warnings:

- The CLI keeps the latest successful write for each exact spelling in the current run, in write order, and groups
  spellings by their lower-case name (Locale.ROOT). It compares sources by normalised absolute path and uses the
  original argument spelling in diagnostics.
- After a successful write, the CLI checks the earlier writes in that group for one from another source. It prefers
  the exact spelling. Otherwise, it uses the earliest retained write from another source with a spelling that
  differs only in case. It prints at most one warning:
  - exact name: `<file>: warning: <name> replaces the image of the same name from <earlier file>`;
  - case only: `<file>: warning: <name> and <earlier name> from <earlier file> differ only in case; on a case-insensitive file system the later replaces the earlier`.
- The library reports same-source clashes. The CLI writes both case-only spellings. On a case-insensitive file
  system the later one's content replaces the earlier one's on disk.

A warning does not change the exit code. Files that existed before the run are overwritten as today.

The publisher keeps the **first** image of a name, compared ignoring case, and warns. For the CLI to match it, the CLI
would skip writing an image whose name (ignoring case) is already in the run's set from another file, instead of
replacing. That choice is listed for owner confirmation in decision 1417.

## 5. Differences from today, and from the publisher's code

| Input | Oracle | Today (`ImageNames.assign`) | Contract |
|-|-|-|-|
| u (2p), u (E01) | `case`, `case_001`, `case_002` | `case`, `case_001`, `case_001` (**clash**; the CLI keeps the second block) | as the oracle |
| u, u (2p), u (E03) | ... `case_003` | `case`, `case_001`, `case_002`, `case_002` (clash) | as the oracle |
| u, `flow` (3p), u, `other` (2p), u (G01) | `case`, `case_003`, `case_005` | `case`, `case_001`, `case_002` | as the oracle |
| `flow` (3p), u, u (G02) | `case_002`, `case_003` | `case`, `case_001` | as the oracle |
| u, u (2p) failing, u (F01) | `case`, `case_002` | `case`, `case_002` | the same |
| `same`, `same` (E06) | `same.svg` = 2nd | two images named `same.svg` in the result, no warning | one image (2nd), warning |
| `Flow`, `flow` (E10) | host-dependent: one file on macOS | two images | two images, warning |
| `Flow`, `flow`, `FLOW` (K02) | host-dependent: one file on macOS (`Flow.svg` = 3rd) | three images | three images, two warnings |
| `@startuml-dash`, `_us`, `:colon`, `"q"` (K01) | unnamed | `-dash.svg`, `_us.svg`, `:colon.svg`, `q.svg` | as the oracle |
| `@startuml(foo)` (H01) | unnamed | unnamed | the same |
| `@startuml (id=bar)` (H01) | `(id=bar).svg` | unnamed: `case_NNN` | as the oracle |
| `@startuml(id=x)named2` (H05) | unnamed | `named2.svg` | as the oracle |
| `some/folder/` (F07) | `some/folder/case.svg`, `case.svg` | `case`, `case_001` | unchanged (4.5) |
| two files, same name (CLI) | **not deterministic** (a race); with `--threads 1` the last argument's | the last file on the command line | the last file on the command line (unchanged), warning |

The publisher's `ImageSourceRenderer` (HL7 code; integration is out of scope, D14) numbers unnamed blocks by
**block**, as our library does today. It therefore has the E01 clash, while the command line it replaces does not.
Its `renderImageSources` keeps the **first** image of a repeated name (case-insensitive) and warns, while the command
line keeps the last. So within one source the library (last wins, 4.4) agrees with the command line the templates
ran, not with the current publisher. When the publisher adopts the library, the names come from
`RenderedImage.name()`. They are then unique within a source and follow the command line. The publisher's own
first-wins rule then applies only across sources. Both choices, first or last within a source and across sources,
are listed for owner confirmation in decision 1417. Nothing changes in the publisher from this repository.

## 6. Not covered, and what the harness cannot see

- Several pages are produced only by sequence diagrams (`newpage`; [sequence.md](sequence.md) section 8). The rule
  depends only on image counts, so it holds for any family that produces several.
- Case-only clashes depend on the host (E10). Linux was not observed. There is no feature case. A unit test covers
  the contract.
- The oracle runner (`tools/oracle/oracle_common.py`) collects output by base name. A source that writes the same
  base name into two subfolders (E12, F07) gives a duplicate entry in `oracle.json` `images`, and whichever file is
  copied last ends up in `official/`. No corpus file does this. Follow-up: the runner should refuse, or report, two
  outputs with the same base name.
- The conformance comparator reads image names from the files in a folder (`CaseComparator.read`), and the suites
  write our images in list order. A result that held the same name twice would therefore look the same as the
  oracle's overwrite. The "one image per name" and warning parts of 4.4 are checked by unit tests, not by feature
  cases. Which block's content survives **is** checked by the feature cases, because T1 compares the words.

## 7. Cases

In `testdata/features/errors/`, the suite that renders whole sources through `UmlRenderer` and scores status, image
names and (for `ok`) content, with no `ours/` snapshots ([ErrorSuite](../../org.hl7.fhir.uml.conformance/src/test/java/org/hl7/fhir/uml/conformance/ErrorSuite.java)).
Official output by `tools/oracle/run <case dir>`, PlantUML 1.2026.10. Each case has a `case.md`.

| Case | Probe | T0 today |
|-|-|-|
| `SRC-04-newpage-then-unnamed` | E01 | fails |
| `SRC-04-unnamed-then-newpage` | E03 | fails |
| `SRC-04-named-pages-advance-counter` | G01 | fails |
| `SRC-04-named-first-with-pages` | G02 | fails |
| `SRC-04-leading-newpage-counts` | F05 | fails |
| `SRC-02-start-parentheses` | H01 (without `(foo)`) + H05 | fails |
| `SRC-02-start-token-attached` | K01 + `@startuml(foo)` | fails |
| `ERR-06-failing-block-with-newpage` | F01 | passes |
| `ERR-06-failing-named-block` | G03 | passes |
| `ERR-06-unknown-kind-between` | H03 | passes |
| `SRC-12-same-name-twice` | E06 | passes (file level) |
| `SRC-12-name-equals-generated` | E07 | passes (file level) |
| `SRC-12-named-stem-then-unnamed` | E08 | passes (file level) |
| `SRC-12-named-page-replaced-by-unnamed` | G06 | passes (file level) |
| `SRC-12-generated-name-then-named-pages` | E05 | passes (file level) |
| `SRC-12-svg-png-suffix-same` | E11 | passes (file level) |

"Passes (file level)": the suite writes our images in order, so the last one wins on disk as in the oracle. Today's
result list still holds both images and no warning, which 4.4 changes.
