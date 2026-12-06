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

Section 8 (owner decision [1427](../decisions/1427-owner-answers-after-1426.md) items 3 and 4, specified in
[decision 1431](../decisions/1431-image-name-case-and-folder-rules.md)) replaces the case and folder rules of
sections 4.2, 4.4, 4.5 and 4.6. Where section 8 and an earlier section disagree, section 8 wins.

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
name". *Superseded by section 8.1: folder segments are now kept, joined with `_`.*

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

*The case-only rule below is superseded by section 8.3: names that differ only in case now clash like exact repeats.*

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

*Superseded by section 8.1 and 8.2: folder segments are kept in the flat name, so `a/x` and `b/x` no longer clash. The
folder-only rule (unnamed) is unchanged.*

Names are file names only (decision 0007, kept). `@startuml a/x` and `@startuml b/x` both give `x.svg`, which is an
exact clash under 4.4. The oracle writes `a/x.svg` and `b/x.svg` (E12). A folder-only name gives the stem as an unnamed
block (4.3). The oracle writes `some/folder/case.svg` and does not move the unnamed counter (F07, G07). Under our
rule F07 gives `case.svg` (block 1) and `case_001.svg` (block 2), with no clash. The publisher writes every image
into one folder, so a subfolder cannot be reproduced there. No corpus file uses either form. Flattening can lose an
image (`a/x` then `b/x` keeps only `b/x`'s, with the warning of 4.4). Both departures are proposed here and listed for
owner confirmation in decision 1417. The oracle runner flattens such output as well (section 6).

### 4.6 Across sources, and the CLI

*The warning rules below are superseded by section 8.4: one key per name ignoring case, the case-only warning
replaced by the ordinary replacement warning, and the winner's spelling on disk.*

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
| `Flow`, `flow` (E10) | host-dependent: one file on macOS | two images | one image, `flow.svg` = 2nd, warning (section 8) |
| `Flow`, `flow`, `FLOW` (K02) | host-dependent: one file on macOS (`Flow.svg` = 3rd) | three images | one image, `FLOW.svg` = 3rd, two warnings (section 8) |
| `a/x`, `b/x` (E12) | `a/x.svg`, `b/x.svg` in subfolders | `x.svg` twice | `a_x.svg`, `b_x.svg`, no warning (section 8) |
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
- Case-only clashes depend on the host (E10). Linux was not observed. Since section 8 our result does not depend on
  the host. Only a case whose first and last spellings agree matches the macOS output at T0; section 8.6 lists it.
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

Section 8.6 lists the cases that section 8 adds or changes.

"Passes (file level)": the suite writes our images in order, so the last one wins on disk as in the oracle. Today's
result list still holds both images and no warning, which 4.4 changes.

## 8. Case and folder rules (decided by decision 1427)

Owner decision [1427](../decisions/1427-owner-answers-after-1426.md) items 3 and 4 reverse two proposals of decision
1417. This section gives the exact rules. The design is ours, not oracle behaviour, and was written without running
the oracle; the choices are recorded in [decision 1431](../decisions/1431-image-name-case-and-folder-rules.md).
Unchanged: last wins within a source (item 2) and across CLI inputs (item 1), a folder-only name counts as unnamed
(item 5), the start token (4.2), image counts (4.1) and numbering (4.3).

### 8.1 The flat name of a declared name

Replaces the `fromDeclared` paragraph of 4.2 and the first sentence of 4.5. The input is the declared name that
`BlockSplitter` gives (4.2, quotes already removed). The output is either "no name" (the block is unnamed and takes
the stem, 4.3) or the block's **flat name**, which numbering then uses as its base `b`.

1. Trim the name, then replace every `\` with `/`. Below, "separator" means `/`.
2. If the name is empty, or its last character is a separator, there is no name. A name ending in a separator names
   only a folder (item 5): `some/folder/`, `a//`, `./`.
3. Split the name at every separator. The last segment is the **file part**; the segments before it are the
   **folder part**.
4. Drop one trailing `.svg` or `.png` from the file part, ignoring ASCII case. If the file part is then empty, `.` or
   `..`, there is no name: `a/.`, `a/..` and `a/.svg` name a folder too.
5. Normalise the folder part from left to right. Empty segments (from a leading separator or repeated separators)
   and `.` segments are dropped. A `..` segment removes the nearest kept segment before it, or is dropped if there is
   none.
6. In every remaining segment, control characters become `_`, as today. No other character changes.
7. The flat name is the kept folder segments followed by the file part, joined with `_`.

So `a/x` gives `a_x`, `a/x` with two pages gives `a_x.svg` and `a_x_001.svg`, and a name without a separator is
unchanged (`flow`, `x.png` gives `x`). The flat name depends only on the declared name, never on other blocks or
files. The source stem (`ImageNames.stem`) is not affected: a source file's own folder is never part of a name.

Why each step:

- **`_` as the joiner.** The owners' example (`a_x.svg`) uses it. It is the character page suffixes already use, it
  is valid in file names on every host, and no new character enters names.
- **`\` equals `/`.** That is today's rule. Sources written on Windows use either.
- **A trailing separator, or a file part of `.`, `..` or nothing, means a folder-only name.** This keeps item 5. The
  test is on the raw last segment, before step 5, so `a/.` and `a/..` stay unnamed instead of becoming `a` or nothing.
- **Lexical normalisation of the folder part.** Two declared names that denote the same path below the output folder
  (`x`, `./x`, `a/../x`, `/x`) are the same name. They are the names that the command line writes to the same file,
  so treating them as one name keeps "identical names, last wins" meaningful. A leading `..` cannot leave a flat
  folder, so it is dropped.
- **No other character is replaced.** Corpus sources declare names such as `"UseCase 1: ePRO Collection"`, which the
  command line writes unchanged and IG pages include by that name. Replacing `:` and the other characters Windows
  forbids (`< > " | ? *`) would rename those images. A name the host cannot store fails when it is written; the CLI
  prints its existing `cannot write` error. Windows device names (`con`, `nul`, ...) are not changed either.
- **No Unicode normalisation.** Names that differ only in their Unicode normalisation form are different names.

### 8.2 One name space, compared ignoring case

Every image in a result has a **written name**: the flat name or the stem, with the page or counter suffix and
`.svg` (4.3). Two images have **the same name** when their written names are equal after `toLowerCase(Locale.ROOT)`.
No other folding is applied. It makes no difference whether the spellings match exactly or only ignoring case, or
whether a name was declared, derived from folders or generated from the stem.

Consequences:

- **Names differing only in their folder part coexist.** `a/x` and `b/x` are `a_x.svg` and `b_x.svg`. A plain `x`
  and `a/x` are `x.svg` and `a_x.svg`: the image without a folder keeps `x`, because no flat name ever depends on
  another block.
- **Names identical including folders clash** and the last wins (items 1 and 2), also when they are written
  differently but normalise to the same path: `a/x`, `a\x`, `./a//x`.
- **Case folding applies to derived names** (item 3): `A/x` and `a/x` clash.
- **A derived name that equals a literal one clashes.** `a/x` and a literal `a_x` both give `a_x.svg`, and the last
  wins with the clash warning, which names the replaced block's line. The same holds for two derived names
  (`a/b_c` and `a_b/c`) and for a derived name that equals a generated page name (`a/x` with two pages, and a literal
  `a_x_001`; compare E05). This is the only way that two different declared names can lose an image, and a warning
  always reports it. Every rule that would avoid it is worse. An escape that makes the derivation one-to-one would
  rename literal names that already contain `_` (`flow_001`, and many corpus names). Renaming on a collision would
  make a name depend on other blocks, which decision 1417 rejected because IG pages include images by name. No corpus
  file declares a folder.

### 8.3 Clashes inside one source

Replaces 4.4. After numbering, the images are taken in source order (block, then page). Each is compared with the
images kept so far, using 8.2. At most one kept image can have the same name. If one does, it is **removed** from the
result. The later image is kept in its own position and under its own spelling, so the written file name is the
winner's spelling. A warning is added at the later block's start line, in that block's file. `<L>` is the start line
of the block whose image is removed, and both names are full file names, including `.svg`:

- same spelling: `The image name "<name>" is used again; the image from the block at line <L> is replaced`
  (the 1420 text, unchanged);
- spelling differs (only in case, by 8.2): `The image name "<name>" equals "<earlier>" ignoring case; the image from
  the block at line <L> is replaced`.

Each removed image gives one warning. The warning names the image it replaces directly, so `Flow`, `flow`, `FLOW`
gives two warnings: the second block replaces the first, then the third replaces the second. The case-only warning of
decision 1420 ("differ only in case; on a case-insensitive file system one replaces the other") is removed. Warnings
never change the status. Afterwards no two images in one `RenderResult` have the same name, even ignoring case.

The counter is unchanged. Every block's names are numbered from the images it produced before clash handling (4.3),
so a replaced image still moves `U`, and folder-derived names are named blocks: `a/x` (2p), u, u gives `a_x.svg`,
`a_x_001.svg`, `case_001.svg`, `case_002.svg` (compare G02).

### 8.4 Across sources, and the CLI

Replaces the warning bullets of 4.6. The CLI still writes each file's images in argument order, and a later image
replaces an earlier one (item 1).

1. For the run, the CLI keeps one entry per name ignoring case (`toLowerCase(Locale.ROOT)` of the written name): the
   latest successful write, with its spelling, the argument as given, and the source's normalised absolute path.
2. Before it writes an image whose entry has a **different spelling**, it deletes the file written under that
   spelling. Otherwise, on a file system that ignores case, the old directory entry would keep the old spelling with
   the new content. On a case-sensitive one, both files would stay. If the delete fails, the CLI does not write the
   image. It prints the existing `<file>: error: cannot write <name>: <reason>`, leaves the entry unchanged and sets
   the exit status to 1.
3. After a successful write, if the entry came from **another source**, the CLI prints one warning:
   - same spelling: `<file>: warning: <name> replaces the image of the same name from <earlier file>` (unchanged);
   - spelling differs: `<file>: warning: <name> replaces <earlier name> from <earlier file>; the names differ only in case`.

   Then the entry becomes this write. The case-only CLI warning of decision 1420 is removed.
4. Within one source the library has already resolved clashes (8.3), so the CLI writes only the winners and adds no
   warning of its own. Rule 2 still applies when the same file is given twice.
5. The CLI tracks only files it writes in the current run. It never deletes any other file. A file already in the
   output folder is overwritten as today, so a file whose name differs only in case keeps its old spelling on a file
   system that ignores case, and stays alongside the new file on a case-sensitive one.
6. Two sources in different folders with the same stem (`a/case.puml`, `b/case.puml`, both unnamed) still both write
   `case.svg`. Item 4 concerns declared names, not source paths, so the later file wins, with the warning.

A warning never changes the exit status.

### 8.5 Worked examples

The library examples use one source, `case.puml`. Each block has three lines (start, one message, end), so blocks
start at lines 1, 4, 7, ... A block with two pages (`2p`) has five lines. `mBpP` is the message of block B, page P.
Warnings are given as **E(L)** (same spelling, replaces the block at line L) or **C(n, L)** (different spelling,
equals `n` ignoring case, replaces the block at line L), each at the later block's start line. Files are listed in
result order.

| # | Blocks | Written files = content | Warnings | Rule |
|-|-|-|-|-|
| 1 | `Flow`, `flow` | `flow.svg`=m2p1 | line 4: C(`Flow.svg`, 1), in full: `The image name "flow.svg" equals "Flow.svg" ignoring case; the image from the block at line 1 is replaced` | 8.2, 8.3 |
| 2 | `Flow`, `flow`, `FLOW` | `FLOW.svg`=m3p1 | line 4: C(`Flow.svg`, 1); line 7: C(`flow.svg`, 4) | 8.3 |
| 3 | `Flow`, `flow`, `Flow` | `Flow.svg`=m3p1 | line 4: C(`Flow.svg`, 1); line 7: C(`flow.svg`, 4) | 8.3 |
| 4 | `Flow`, `flow`, `flow` | `flow.svg`=m3p1 | line 4: C(`Flow.svg`, 1); line 7: E(4) | 8.3 |
| 5 | `Flow` (2p), `flow` | `Flow_001.svg`=m1p2, `flow.svg`=m2p1 | line 6: C(`Flow.svg`, 1) | 8.3 |
| 6 | `Flow` (2p), `flow`, `Flow` | `Flow_001.svg`=m1p2, `Flow.svg`=m3p1 | line 6: C(`Flow.svg`, 1); line 9: C(`flow.svg`, 6) | 8.3 |
| 7 | `x.svg`, `X.png` | `X.svg`=m2p1 | line 4: C(`x.svg`, 1) | 8.1 step 4, 8.3 |
| 8 | u, `CASE` | `CASE.svg`=m2p1 | line 4: C(`case.svg`, 1) | stem and declared names share one name space |
| 9 | `same`, `same` | `same.svg`=m2p1 | line 4: E(1), in full: `The image name "same.svg" is used again; the image from the block at line 1 is replaced` | unchanged (E06) |
| 10 | `a/x`, `b/x` | `a_x.svg`=m1p1, `b_x.svg`=m2p1 | none | 8.1, 8.2 |
| 11 | `x`, `a/x` | `x.svg`=m1p1, `a_x.svg`=m2p1 | none | 8.2 |
| 12 | `a/x`, `x` | `a_x.svg`=m1p1, `x.svg`=m2p1 | none | 8.2 |
| 13 | `a/x`, `a/x` | `a_x.svg`=m2p1 | line 4: E(1) | items 1 and 2 |
| 14 | `a/x`, `a\x`, `./a//x` | `a_x.svg`=m3p1 | line 4: E(1); line 7: E(4) | 8.1 steps 1 and 5 |
| 15 | `a/x`, `A/X` | `A_X.svg`=m2p1 | line 4: C(`a_x.svg`, 1) | 8.2 (case folding of derived names) |
| 16 | `a_x`, `a/x` | `a_x.svg`=m2p1 | line 4: E(1) | 8.2 (derived equals literal) |
| 17 | `a/x`, `a_x` | `a_x.svg`=m2p1 | line 4: E(1) | 8.2 |
| 18 | `a/b_c`, `a_b/c` | `a_b_c.svg`=m2p1 | line 4: E(1) | 8.2 |
| 19 | `a/x` (2p), `a_x_001` | `a_x.svg`=m1p1, `a_x_001.svg`=m2p1 | line 6: E(1) | 8.2 (derived equals generated) |
| 20 | `a/x` (2p), u, u | `a_x.svg`=m1p1, `a_x_001.svg`=m1p2, `case_001.svg`=m2p1, `case_002.svg`=m3p1 | none | 8.3 (counter) |
| 21 | `../x`, `a/../x`, `x` | `x.svg`=m3p1 | line 4: E(1); line 7: E(4) | 8.1 step 5 |
| 22 | `/x` | `x.svg`=m1p1 | none | 8.1 step 5 |
| 23 | `a/./b//x.png` (2p) | `a_b_x.svg`=m1p1, `a_b_x_001.svg`=m1p2 | none | 8.1 steps 4 and 5 |
| 24 | `a.svg/x` | `a.svg_x.svg`=m1p1 | none | 8.1 step 4 (file part only) |
| 25 | `some/folder/`, u | `case.svg`=m1p1, `case_001.svg`=m2p1 | none | item 5, unchanged (F07) |
| 26 | `a/.`, `a/..`, `a/.svg`, `a//` | `case.svg`, `case_001.svg`, `case_002.svg`, `case_003.svg` = m1p1..m4p1 | none | 8.1 steps 2 and 4 (folder-only) |
| 27 | `sub/folder/picture.svg` | `sub_folder_picture.svg`=m1p1 | none | 8.1 (was `picture.svg`) |
| 28 | `UseCase 1: ePRO` | `UseCase 1: ePRO.svg`=m1p1 | none | 8.1 step 6 (no character replaced) |

CLI examples (`render <files> -o out`). Each file holds the blocks shown, and the warnings are the CLI's own lines.

| # | Files in argument order | Files in `out/` = content | CLI warnings | Rule |
|-|-|-|-|-|
| C1 | `one.puml` (`Flow`), `two.puml` (`flow`) | `flow.svg`=two's; `Flow.svg` is deleted before the write | `two.puml: warning: flow.svg replaces Flow.svg from one.puml; the names differ only in case` | 8.4 rules 2 and 3 |
| C2 | `one.puml` (`same`), `two.puml` (`same`) | `same.svg`=two's | `two.puml: warning: same.svg replaces the image of the same name from one.puml` | unchanged (item 1) |
| C3 | `one.puml` (`a/x`), `two.puml` (`b/x`) | `a_x.svg`=one's, `b_x.svg`=two's | none | 8.2 |
| C4 | `one.puml` (`x`), `two.puml` (`a/x`) | `x.svg`=one's, `a_x.svg`=two's | none | 8.2 |
| C5 | `one.puml` (`a_x`), `two.puml` (`a/x`) | `a_x.svg`=two's | `two.puml: warning: a_x.svg replaces the image of the same name from one.puml` | 8.2 |
| C6 | `one.puml` (`Flow`, `flow`) | `flow.svg`=block 2 | none from the CLI; the library's `one.puml:4: warning: The image name "flow.svg" equals "Flow.svg" ignoring case; ...` | 8.4 rule 4 |
| C7 | `a/case.puml` (u), `b/case.puml` (u) | `case.svg`=b's | `b/case.puml: warning: case.svg replaces the image of the same name from a/case.puml` | 8.4 rule 6 |
| C8 | `one.puml` (`flow`), with `Flow.svg` already in `out/` before the run | ignoring case: one file with one's content, possibly still spelled `Flow.svg`; case-sensitive: `Flow.svg` (old) and `flow.svg` | none | 8.4 rule 5 |

### 8.6 Feature cases and tests to add or change

Not created by the spec addendum. Error-suite cases need official output, which a spec session records with
`tools/oracle/run testdata/features/errors/<case>` (implementation sessions never run the oracle). The predicted
oracle results below are predictions from E10, K02 and E06; a case whose recorded output differs from the prediction
is dropped, and its unit test covers the rule instead.

`testdata/features/errors/` (scored at T0 for names and T1 to T3 for content against the stored macOS output):

| Case | Source (blocks, messages `mBpP`) | Ours, expected | Oracle on the macOS reference host, predicted | Expected result |
|-|-|-|-|-|
| `SRC-12-case-only-names` (add) | `Flow`, `flow`, `Flow` | one image, `Flow.svg`=m3p1 (example 3) | `Flow.svg`=m3p1: the volume ignores case, so the first spelling stays with the last content (as K02) | T0 and T1 pass |
| `SRC-12-case-only-pages` (add) | `Flow` (2p), `flow`, `Flow` | `Flow_001.svg`=m1p2, `Flow.svg`=m3p1 (example 6) | the same two files and content | T0 and T1 pass |
| `SRC-12-dot-folder-same-name` (add) | `./x`, `x` | one image, `x.svg`=m2p1 (8.1 step 5) | `x.svg`=m2p1: both blocks write `out/./x.svg`, the same file | T0 and T1 pass |

Each case gets a `case.md` that names this section and decision 1427 and says that the first and last spellings
agree on purpose. The 16 existing naming cases (section 7) use neither case-only names nor folders, so none of them
changes. Deliberately not added:

- **Case-only names with different first and last spellings** (E10 `Flow`, `flow`). On macOS the oracle leaves
  `Flow.svg`, while ours writes `flow.svg`. The T0 difference would measure only the reference host's file system.
- **Names with a real folder** (`a/x`, `b/x`, `sub/x`, `x` with `a/x`) and folder-only names. The oracle writes
  subfolders, which the oracle runner flattens by base name (section 6), so the stored output cannot show our flat
  names. Source-stage cases and unit tests cover them.

`testdata/features/source/` (hand-written `expected.txt`, checked by `FeatureCaseTest` in core; each block's first
image name before clash handling; no oracle):

- **Change `SRC-02-named-blocks`**: `block uml 10-12 picture.svg` becomes `block uml 10-12 sub_folder_picture.svg`.
  The comment "directories dropped" becomes "folders kept, joined with `_`". Its `official/` folder stays as
  recorded. That output has been flattened by the runner and is not compared at this stage.
- **Add `SRC-02-folder-names`**: one block each, in this order, for `a/x`, `b/x`, `x`, `a\x`, `./a//x`, `/x`,
  `../x`, `a/../x`, `a/./b//x.png`, `a.svg/x`, `A/X`, `a/.`, `a/..`, `a//`, `UseCase 1: ePRO`. Expected first
  images: `a_x.svg`, `b_x.svg`, `x.svg`, `a_x.svg`, `a_x.svg`, `x.svg`, `x.svg`, `x.svg`, `a_b_x.svg`,
  `a.svg_x.svg`, `A_X.svg`, then `case.svg`, `case_001.svg`, `case_002.svg` for the three folder-only names, then
  `UseCase 1: ePRO.svg`. The source stage reports no issue; the clash warnings belong to `UmlRenderer`.

Unit tests (the implementing package; each must fail before the change):

- `ImageNamesTest`: every step of 8.1, using the flat names of examples 10 to 28 and of `SRC-02-folder-names`.
- `ImageNameClashTest`: `Flow`/`flow` now gives one image and the new warning, and `a/x`, `b/x` now gives two images
  and no warning. Both are inversions of 1420 tests. Add examples 2, 4, 5, 8, 15, 16, 19 and 20 with exact texts and
  lines. F07 is unchanged.
- `MainTest` (cli): C1 checks the spelling in a directory listing, because `Files.exists` ignores case on macOS, and
  checks that one file is left. C3, C5 and C6 replace the 1420 case-only tests. Add a delete-failure test for rule 2 if
  the file system can be made to refuse the delete.
- `ErrorSuiteTest`: `CASES` 119 to 122 and `CASES_T0` 109 to 112 once the three error cases are recorded.

User docs in the same package (plan §10): [pages-and-file-names.md](../user/pages-and-file-names.md) (case-only
names and folders, with examples 1, 10, 11 and 16) and [differences.md](../user/differences.md) (folders are joined
with `_` rather than written as subfolders; case-only names are one name on every host). `docs/features.md` SRC-12
names the three new cases.
