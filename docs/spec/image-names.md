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
image (`a/x` then `b/x` keeps only `b/x`'s, with the warning of 4.4). Both departures were proposed here. Decision
[1427](../decisions/1427-owner-answers-after-1426.md) confirmed the folder-only rule (item 5) and reversed dropping the
folder segments (item 4, section 8); the output remains flat. The oracle runner flattens such output as well (section 6).

### 4.6 Across sources, and the CLI

*The warning rules below are superseded by section 8.4: one entry per name key, the case-only warning replaced by
the replacement warning of 8.4 (two forms), and the winner's spelling on disk.*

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
replacing. Decision [1427](../decisions/1427-owner-answers-after-1426.md) item 1 kept last wins.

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
first-wins rule then applies only across sources. Decision [1427](../decisions/1427-owner-answers-after-1426.md)
items 1 and 2 kept last wins both within a source and across sources. Nothing changes in the publisher from this repository.

## 6. Not covered, and what the harness cannot see

- Several pages are produced only by sequence diagrams (`newpage`; [sequence.md](sequence.md) section 8). The rule
  depends only on image counts, so it holds for any family that produces several.
- Case-only clashes depend on the host (E10). Linux was not observed. Since section 8 our result does not depend on
  the host. Only a case whose first and last spellings agree matches the macOS output at T0; section 8.6 lists it.
- Host-specific name aliasing beyond the key of section 8.2 is a known limitation. File systems fold case with their
  own tables (NTFS has an upper-case table, APFS has its own folding), and some treat further names as equal. On NTFS
  volumes with 8.3 short names, for example, a declared `LONGNA~1` can name the same file as a long name. Two written
  names that the host treats as one but our key keeps apart are two images in the result. The CLI cannot see the
  alias. The later commit (8.4 step 5) lands on a name that the file system treats as the earlier file's, so it
  replaces that file with no warning, and the spelling left is up to the file system. That is the same file-system
  aliasing that rule 5 of 8.4 allows for the commit; the earlier image is lost. An example is the dotless `ı` and
  `I`: the key keeps them apart. No corpus name is affected.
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
the oracle. Where an oracle result is mentioned, it is a prediction that a feature case of 8.6 tests. The choices,
and the collisions that the owners accepted, are recorded in
[decision 1431](../decisions/1431-image-name-case-and-folder-rules.md). Unchanged: last wins within a source
(item 2) and across CLI inputs (item 1), a folder-only name counts as unnamed (item 5), and the start token (4.2),
image counts (4.1) and numbering (4.3).

### 8.1 The flat name of a declared name

Replaces the `fromDeclared` paragraph of 4.2 and the first sentence of 4.5. The input is the declared name that
`BlockSplitter` gives (4.2, quotes already removed). The output is either "no name" (the block is unnamed and takes
the stem, 4.3) or the block's **flat name**, which numbering then uses as its base `b`.

1. Trim the name (`String.trim()`), then replace every `\` with `/`. Below, "separator" means `/`.
2. If the name is empty, or its last character is a separator, there is no name. A name ending in a separator names
   only a folder (item 5): `some/folder/`, `a//`, `a\`, `./`.
3. Split the name at every separator. The last segment is the **file part**; the segments before it are the
   **folder part**.
4. Drop one trailing `.svg` or `.png` from the file part, ignoring ASCII case. If the file part is then empty, `.` or
   `..`, there is no name: `a/.`, `a/..` and `a/.svg` name a folder too. This check comes after the suffix is removed
   and before the folder part is normalised.
5. Normalise the folder part from left to right:
   - if the **first segment of the name** (the text before the first separator, so only when the name does not
     start with a separator) is a drive, one ASCII letter and `:` as in `C:`, it is dropped;
   - empty segments (from a leading separator, `\\server`, or repeated separators) and `.` segments are dropped;
   - a `..` segment removes the nearest kept segment before it, or is dropped if there is none.
6. (Replaced by decision 1440; it read "In every remaining segment, control characters become `_`. No other
   character changes.")
7. The flat name is the kept folder segments followed by the file part, joined with `_`, made portable
   (`ImageNames.portable`, decision 1440): each control character, each of `< > : " / \ | ? *` and each unpaired
   surrogate becomes `_`, and a Windows device name before the first dot gets a `_` after it. The source stem is made
   portable the same way. A changed name is reported with a warning (`IMAGE_NAME_CHANGED`), and a file name longer than
   255 bytes in UTF-8 is an error (`IMAGE_NAME_TOO_LONG`).

So `a/x` gives `a_x`, `a/x` with two pages gives `a_x.svg` and `a_x_001.svg`, `C:\diagrams\flow` gives
`diagrams_flow`, and a name without a separator and without a forbidden character is unchanged (`flow`, and `x.png`
gives `x`). A drive is recognised only at the very start of the name, as in a Windows path, and only as a folder
segment. So a bare `C:` gives `C_` (`C_.svg`), `C:x` gives `C_x`, `/C:/x` gives `C__x` and `a/C:/x` gives `a_C__x`
(before decision 1440 the `:` was kept). The flat name depends only on the declared name, never on other blocks or files. The source stem
(`ImageNames.stem`) is not affected: a source file's own folder is never part of a name.

Why each step:

- **`_` as the joiner.** The owners' example (`a_x.svg`) uses it. It is the character page suffixes already use, it
  is valid in file names on every host, and no new character enters names. The owners accepted the collisions it
  allows (8.2).
- **`\` equals `/`.** That is today's rule. Sources written on Windows use either.
- **A trailing separator, or a file part of `.`, `..` or nothing, means a folder-only name.** This keeps item 5. The
  check is on the raw last segment, so `a/.` and `a/..` stay unnamed instead of becoming `a` or nothing.
- **Normalising the folder part is our own design.** A declared name is read as a relative path below the output
  folder, and spellings of the same relative path are one name: `x`, `./x`, `a/../x`. `/x`, `C:\x` and `\\server\x`
  are accepted spellings and flatten to `x`, `x` and `server_x`. A flat name never holds a separator or a `..`
  segment. It can hold a `:` (`C:x`, `C:_x`), which on Windows would read as a drive. The library writes no files.
  The CLI's name check (8.4) refuses such a name on Windows, because the name, parsed alone, has a root. Whether the
  oracle writes `./x` to the same file as `x` is a prediction; `SRC-12-dot-folder-same-name` (8.6) tests it.
- **Portable names (decision 1440, replacing "No other character is replaced").** Corpus sources declare names such
  as `"UseCase 1: ePRO Collection"`, which PlantUML's command line writes unchanged on macOS and Linux and IG pages
  include by that name. The owners decided that names must be safe on every platform, so the `:` and the other
  characters Windows forbids become `_`, and such images are renamed, with a warning that names the new file. The
  CLI's own check (8.4) stays as a second line of defence.
- **Written names keep their Unicode form.** Only the comparison key normalises it (8.2).

### 8.2 One name space, compared ignoring case

Every image in a result has a **written name**: the flat name or the stem, with the page or counter suffix and
`.svg` (4.3). The **name key** of a written name `x` is `NFC(lower(NFC(x)))`. `NFC` is `java.text.Normalizer` with
`Form.NFC`, and `lower` is `toLowerCase(Locale.ROOT)`. The inner NFC makes canonically equivalent spellings lower-case
alike: `İ` (U+0130) and `I` + U+0307 both give `i` + U+0307. The outer NFC puts the key itself in NFC, because
lower-casing need not keep a string in NFC. Two images have **the same name** when their keys are equal. It makes no
difference whether a name was declared, derived from folders or generated from the stem. Written names are never
changed by the key. NFC is part of the key because APFS treats the composed and decomposed forms of a name as one
file. Without it, two names in different forms would be two images in the result but one file on disk. Aliasing
that the key does not capture is a known limitation (section 6).

Consequences:

- **Names differing only in their folder part coexist**, unless their flat names are equal (below) or the folders
  are spellings of the same path (8.1 step 5). `a/x` and `b/x` are `a_x.svg` and `b_x.svg`. A plain `x` and `a/x`
  are `x.svg` and `a_x.svg`: the image without a folder keeps `x`, because no flat name ever depends on another block.
- **Names identical including folders clash** and the last wins (items 1 and 2), also when they are written
  differently but normalise to the same path: `a/x`, `a\x`, `./a//x`.
- **Case folding applies to derived names** (item 3): `A/x` and `a/x` clash.
- **Equal flat names from different declared names clash: an accepted exception to item 4.** A derived name equal to
  a literal one (`a/x` and `a_x`), two derived names (`a_b/x` and `a/b/x`, both `a_b_x`), and a derived or literal
  name equal to a generated page name all clash. Two examples of the last: `a/x` with two pages, then a literal
  `a_x_001` (compare E05); and `a_x` with two pages, then `a/x_001`. The last wins, with the clash warning, which names
  the replaced block's line. Two different declared names can lose an image only through case and Unicode form (this
  section), spellings of the same path (8.1 step 5), and these equal flat names. The owners accepted the equal flat
  names on 2026-12-06 ([decision 1431](../decisions/1431-image-name-case-and-folder-rules.md)). No corpus file
  declares a folder, and the alternatives are worse. An escape that makes the derivation one-to-one would rename
  literal names that already contain `_`. Renaming on a collision would make a name depend on other blocks, which
  decision 1417 rejected because IG pages include images by name.

### 8.3 Clashes inside one source

Replaces 4.4. After numbering, the images are taken in source order (block, then page). Each is compared with the
images kept so far, using 8.2. At most one kept image can have the same name. If one does, it is **removed** from the
result. The later image is kept in its own position and under its own spelling, so the written name is the winner's
spelling. A warning is added at the later block's start line, in that block's file. `<L>` is the start line of the
block whose image is removed, and both names are full file names, including `.svg`:

- same spelling: `The image name "<name>" is used again; the image from the block at line <L> is replaced`
  (the 1420 text, unchanged);
- different spelling (only in case or Unicode form, by 8.2): `The image name "<name>" equals "<earlier>" ignoring
  case and Unicode normalisation; the image from the block at line <L> is replaced`.

These two forms are our reading of 1427 item 3's "ordinary clash warning" (decision 1431). Each removed image gives one
warning. The warning names the image it replaces directly, so `Flow`, `flow`, `FLOW` gives two warnings: the second
block replaces the first, then the third replaces the second. The case-only warning of decision 1420 ("differ only in
case; on a case-insensitive file system one replaces the other") is removed. Warnings never change the status.
Afterwards no two images in one `RenderResult` have equal name keys.

The counter is unchanged. Every block's names are numbered from the images it produced before clash handling (4.3),
so a replaced image still moves `U`, and folder-derived names are named blocks: `a/x` (2p), u, u gives `a_x.svg`,
`a_x_001.svg`, `case_001.svg`, `case_002.svg` (compare G02).

### 8.4 Across sources, and the CLI

Replaces the warning bullets of 4.6. The CLI still writes each file's images in argument order, and a later image
replaces an earlier one (item 1). `out` is the output folder given by `-o`. `outAbs` is
`out.toAbsolutePath().normalize()`. Paths in messages are `out.resolve(name)`, printed as Java prints them.

**Trust model.** The output folder and its ancestors are controlled by the user who runs the CLI. Other writers to
`out` during a run are not supported. The CLI does not defend against concurrent or hostile changes to `out` beyond
what this section states. Within that model, its goals are:

- it never follows a link at a target;
- it never replaces a directory;
- it never writes outside `out`;
- it never deletes or moves a file this run did not write, as far as it can tell;
- it never loses the earlier image of a replacement because of an I/O failure it observes.

Nothing else is guaranteed. A run that is interrupted (killed, power lost) between steps 4 and 5 below leaves the
earlier image only in a `.uml-render-*.tmp` file in `out`.

**Order of output.** For each file, in argument order, the CLI writes the images of its result in result order. After
each image it prints that image's write error or replacement warning, if any. Then it prints the file's library
issues (warnings and errors from `RenderResult.issues()`).

**Sources.** Two arguments are the same source when `Files.isSameFile` says so for their paths. If that throws, the
CLI compares `toAbsolutePath().normalize()` instead. Stems and diagnostics use the argument as given.

**Name check.** It applies to every final name, temporary name and earlier-spelling name that the CLI creates,
moves, deletes or hashes. The CLI refuses a name `n` (a write error, see below) unless all of these hold:

1. `out.getFileSystem().getPath(n)` succeeds (otherwise the reason is the host's `InvalidPathException` message,
   which names the input). The result has no root and exactly one name element, so it holds no separator and no
   drive. On Windows, `C:x.svg` and `C:_x.svg` fail here.
2. `p = outAbs.resolve(n)` has `outAbs` as its parent, and `NFC(p.getFileName().toString())` equals `NFC(n)`.
   Canonical equivalence is allowed, because a file system may store, and Java may report, another Unicode form:
   OpenJDK on macOS stores names decomposed and reads them back composed. The reason is
   `<path> is not a plain file name in <out>`.
3. `n` is not a Windows device name, on **any** host. The part before the first `.`, without trailing spaces and
   ignoring ASCII case, must not be `CON`, `PRN`, `AUX`, `NUL`, `COM0` to `COM9`, `LPT0` to `LPT9`, `COM` or `LPT`
   followed by `¹`, `²` or `³`, `CONIN$` or `CONOUT$`. The reason is `<n> is a device name on Windows`.
   Refusing on every host keeps the CLI's result the same everywhere.

Every final name ends in `.svg`, and every temporary name in `.tmp`, so no name the CLI uses ends in a dot or a space,
which Win32 would strip. Names that pass are used as written; internal dots and spaces stay literal.

**The run's entries.** For each name key (8.2), the CLI keeps at most one entry: the latest successful write of that
key. An entry holds:

- the spelling, the argument and the source path;
- the SHA-256 of the bytes written;
- the file key (`BasicFileAttributes.fileKey()`, read with `NOFOLLOW_LINKS`) where the platform gives one;
- a state: **at its name**, or **kept aside at `B`** after a failed restore (below).

A path is **owned** under an entry when it is a regular file (read with `NOFOLLOW_LINKS`), its content (opened with
`NOFOLLOW_LINKS`) has the entry's SHA-256, and, where a key is recorded and the platform gives one for the path, the
keys are equal. The key is read from `P` after the commit, never from a temporary file. A restore keeps the recorded
key (recovery, below).
Where the platform gives no file key (Windows: `fileKey()` is null), ownership rests on the content alone. A file with
the same bytes, swapped in by someone else, could then be moved and deleted. Nothing is lost, because its bytes are
the image the run wrote, and the trust model accepts this. Files that were in `out` before the run never have an
entry.

**Temporary files.** A temporary name is `.uml-render-<random>.tmp`, where `<random>` is 16 lower-case hex digits from
`SecureRandom`. The CLI creates it with `Files.newByteChannel(path, CREATE_NEW, WRITE)`, so its mode is the default
(0666 less the umask), not the 0600 of `Files.createTempFile`. On `FileAlreadyExistsException` it draws a new name, up
to 10 times. After that it reports a write error.

**Writing an image** with written name `N` at `P = out.resolve(N)`. Two message forms recur below: a **write error**,
`<file>: error: cannot write <N>: <reason>`, which sets the exit status to 1, and the **cleanup warning**,
`<file>: warning: cannot remove the temporary file <path>: <reason>`. A failed delete gives the cleanup warning. It
never skips a later recovery step and never replaces the original error. On a failure, the write error is printed
first, then any second error and the warnings, in the order they occurred.

1. *Check the target.* `N` must pass the name check. If an entry exists at `P` (read with `NOFOLLOW_LINKS`) and is
   neither a regular file nor a symbolic link, the CLI refuses: `<P> is a directory`, or `<P> is not a regular file`.
   A regular file or a symbolic link at `P` is accepted. Step 5 replaces it, and never follows a link.
2. *Check the earlier spelling.* Let `E` be the entry for `N`'s key.
   - If `E` is at its name and its spelling differs from `N`, let `Q = out.resolve(E's spelling)`, which must pass
     the name check. If `Q` does not exist (read with `NOFOLLOW_LINKS`), there is nothing to set aside; a missing
     file is not a failure. If `Q` exists but is not owned, the CLI refuses: `<Q> was changed after this run wrote
     it`.
   - If `E` is kept aside at `B`, the CLI skips the earlier-spelling step: it sets nothing aside and touches neither
     `B` nor `Q`. The commit in step 5 still goes to `P`. On a file system that ignores case, `P` may resolve to the
     file at `Q`, which the commit then replaces, as rule 5 permits.

   An I/O error in steps 1 and 2 (reading attributes, hashing `Q`) is a write error naming the path.
3. *Stage.* The CLI creates a temporary file `T` (up to 10 names, see above) and writes the bytes to it.
4. *Set aside* (only if step 2 found an owned `Q`):
   1. Create an empty temporary file `B` as a placeholder.
   2. Check again that `Q` is owned (on failure: `<Q> was changed after this run wrote it`) and that `B` is still the
      placeholder: a regular file of size 0, with the same file key where the platform gives one (on failure:
      `<B> is no longer the placeholder this run created`).
   3. Move `Q` onto `B` with `ATOMIC_MOVE`. From the moment this move succeeds, **`Q` has reached `B`**.
5. *Commit.* The CLI moves `T` onto `P` with `ATOMIC_MOVE`. The commit **ends at the successful move**: from then on,
   the image is written, and nothing that follows is a commit failure.

   Before the move, `P` can be in one of three states:
   - After a set-aside on a file system that ignores case, `P` is vacant, because moving `Q` away cleared both
     spellings.
   - On a case-sensitive file system, `P` may still hold a file under exactly the name `N` that the run did not
     write: for example a `flow.svg` that was there before the run, when `Flow.svg` has just been set aside (C18).
     The commit replaces it. That is the exact-name replacement rule 5 permits.
   - Without a set-aside, `P` may hold a regular file or a symbolic link. The commit replaces it, and a link is never
     followed.

   After the move, the CLI reads `P`'s file key. If that read fails, it prints
   `<file>: warning: cannot read the file key of <P>: <reason>` and records the entry without a key, so ownership
   rests on the SHA-256 alone.
6. *Finish* (only after a successful commit). If `Q` reached `B`, the CLI checks that `B` is owned under `E`:
   - owned: it deletes `B`. If the delete fails, it prints the cleanup warning for `B`;
   - not owned: it leaves `B` in place, because it is not the run's to touch, and prints
     `<file>: warning: <B> changed while this run held it; it is left in place`;
   - an error while checking (an I/O error, or a runtime exception such as a `SecurityException`): it leaves `B` in
     place and prints `<file>: warning: cannot check the temporary file <B>: <reason>; it is left in place`.

   In every case the entry for `N`'s key becomes this write, at its name, with or without a key. Then, if the old
   entry came from **another source**, the CLI prints one warning, the replacement warning in two forms:
   - same spelling: `<file>: warning: <name> replaces the image of the same name from <earlier file>` (unchanged);
   - different spelling: `<file>: warning: <name> replaces <earlier name> from <earlier file>; the names differ only
     in case or Unicode normalisation`.

**Recovery.**

- *After a failure in step 3.* The CLI deletes `T` if this run created it.
- *After a failure in step 4, before `Q` reached `B`.* The CLI deletes `T`. It deletes `B` only if `B` is positively
  still the empty placeholder this run created: a regular file of size 0, with the same file key where the platform
  gives one. If `B` is positively not that placeholder, it leaves `B` and prints `<file>: warning: <B> is no longer the
  empty placeholder; it is left in place`. If it cannot tell, it leaves `B` too and prints `<file>: warning: cannot
  check the temporary file <B>: <reason>; it is left in place`. The reason is the error of the failed check, or `its
  file key could not be read` when the platform gives a key but the read right after creating `B` failed, so there is
  no key to compare. `Q` was never moved. (The "cannot check" forms refine this rule; decision
  [1432](../decisions/1432-implement-image-name-case-and-folder-rules.md).)
- *After a failed commit (step 5).* The CLI deletes `T`. Then, if `Q` reached `B`, it **restores**: `Files.move(B,
  Q)` without `REPLACE_EXISTING` or `ATOMIC_MOVE`, so a file that has appeared at `Q` is not destroyed. The restore
  **ends at the successful move**: the earlier image is back under its name, and the entry is unchanged, keeping its
  recorded file key. A rename within one folder keeps the file's identity, so the key is not read again. If the move
  fails, the CLI prints a second error, `<file>: error: the earlier image <E's spelling> is kept in <B>: <reason>`,
  and the entry's state becomes **kept aside at `B`**. A failed delete of `T` does not skip the restore.

No replacement warning is printed for a write that failed. The warnings of steps 5 and 6 never change the exit status:
it stays 0 unless an error occurred earlier in the run, and an earlier error's status 1 is kept.

**Transitions.** "Entry" is the run's entry for `N`'s key. "Unchanged" means as it was before this write.

| Point reached | Files in `out` | Entry | Diagnostics | Exit status | Temporary files |
|-|-|-|-|-|-|
| failure in step 1 or 2 | unchanged | unchanged | write error | 1 | none created |
| failure in step 3 | unchanged | unchanged | write error; cleanup warning if `T` cannot be deleted | 1 | `T` deleted if created |
| failure in step 4, before `Q` reached `B` | unchanged; `Q` at its name | unchanged | write error; cleanup or placeholder warnings ("no longer the empty placeholder", or "cannot check the temporary file") | 1 | `T` deleted; `B` deleted only if positively still the empty placeholder, otherwise left with a warning |
| commit fails, no set-aside | unchanged | unchanged | write error; cleanup warning if `T` cannot be deleted | 1 | `T` deleted, or left with the cleanup warning |
| commit fails, restore succeeds | unchanged; `Q` back at its name with the earlier image | unchanged (recorded key kept) | write error; cleanup warning if `T` cannot be deleted (the restore still runs) | 1 | `T` deleted, or left with the cleanup warning; no other |
| commit fails, restore fails | the earlier image in `B`; `P` not written by this attempt | kept aside at `B` | write error, then the cleanup warning if `T` cannot be deleted, then "kept in `<B>`" error | 1 | `B` left on purpose; `T` deleted, or left with the cleanup warning |
| commit succeeds | the new image at `P` | this write, at its name (no key if the key read failed) | replacement warning if from another source; key warning if the read failed | unaffected | step 6 handles `B` |
| step 6: `B` owned | `B` deleted | this write | cleanup warning if the delete fails | unaffected | none, or `B` with the warning |
| step 6: `B` not owned, or an error while checking (I/O or runtime) | `B` left in place | this write | the warning naming `B` | unaffected | `B` left |

**What the protocol relies on.**

- Replacing an existing target with `ATOMIC_MOVE` is provider-specific: `rename(2)` on Unix, `MoveFileEx` with
  `MOVEFILE_REPLACE_EXISTING` on Windows. The protocol relies on it in two places only: the commit under exactly the
  name being written (step 5: C10, and files that were there before the run), and the set-aside onto the placeholder
  the CLI has just created (step 4).
- Replacing by rename drops the old file's mode, ACLs and extended attributes, and splits hard links. That is a
  follow-up for the user docs.
- On Windows, antivirus and indexing services can hold a file open and make a rename fail for a moment. That is a
  known flakiness risk. It shows as a write error with the earlier image kept.

**Further rules.**

- **Within one source** the library has already resolved clashes (8.3), so the CLI writes only the winners and adds
  no warning of its own. One file given twice, under argument spellings that differ in case on a case-insensitive
  volume, gives stems that differ in case (`first.svg`, then `FIRST.svg`). `Files.isSameFile` makes them one source,
  so there is no warning, but steps 2 to 6 still replace the earlier spelling, and only the later one is left.
- **Rule 5: files the run did not write.** The only replacement of a file this run did not write is the atomic
  commit (step 5) under exactly the name being written. Moving an earlier spelling aside (step 4) happens only to a
  file the run owns. On a case-insensitive file system, a file that was in `out` before the run, with a name that
  differs from `N` only in case, is the same name to the file system. The commit replaces it, and the spelling left
  is up to the file system (C9). This is allowed, with no warning. On a case-sensitive file system, both files stay.
  Files that were there before the run are therefore exempt from the winner-spelling guarantee.
- **Behaviour change.** Today `Files.write` follows a symbolic link at the target and writes into the linked file. The
  protocol replaces the link instead. The user docs must say so.
- **The guarantee on disk.** For the files this run writes, `out` holds one file per name key. Its spelling is the
  winner's, up to the Unicode form the file system stores.
- **Source folders are not names.** Two sources in different folders with the same stem (`a/case.puml`,
  `b/case.puml`, both unnamed) both write `case.svg`. The later wins, with the warning. Item 4 concerns declared
  names, not source paths.

A warning never changes the exit status.

**Test seam.** `Main` performs its file operations through a small package-private interface: create a new file,
write, move (with options), delete, read attributes with `NOFOLLOW_LINKS`, and open for reading with
`NOFOLLOW_LINKS`. Its default implementation calls `java.nio.file.Files`. Tests wrap it to fail a chosen call, or to
change a file at a chosen call, so every failure path is deterministic on every OS. `Main.write` changes signature
accordingly.

### 8.5 Worked examples

The library examples use one source, `case.puml`. Each block has three lines (start, one message, end), so blocks
start at lines 1, 4, 7, ... A block with two pages (`2p`) has five lines. `mBpP` is the message of block B, page P.
Warnings are given as **E(L)** (same spelling, replaces the block at line L) or **C(n, L)** (different spelling,
equals `n` by the name key, replaces the block at line L), each at the later block's start line. Files are listed in
result order. `\u0001`, `\u00e9` and `\u0301` stand for those characters.

| # | Blocks | Written files = content | Warnings | Rule |
|-|-|-|-|-|
| 1 | `Flow`, `flow` | `flow.svg`=m2p1 | line 4: C(`Flow.svg`, 1), in full: `The image name "flow.svg" equals "Flow.svg" ignoring case and Unicode normalisation; the image from the block at line 1 is replaced` | 8.2, 8.3 |
| 2 | `Flow`, `flow`, `FLOW` | `FLOW.svg`=m3p1 | line 4: C(`Flow.svg`, 1); line 7: C(`flow.svg`, 4) | 8.3 |
| 3 | `Flow`, `flow`, `Flow` | `Flow.svg`=m3p1 | line 4: C(`Flow.svg`, 1); line 7: C(`flow.svg`, 4) | 8.3 |
| 4 | `Flow`, `flow`, `flow` | `flow.svg`=m3p1 | line 4: C(`Flow.svg`, 1); line 7: E(4) | 8.3 |
| 5 | `Flow` (2p), `flow` | `Flow_001.svg`=m1p2, `flow.svg`=m2p1 | line 6: C(`Flow.svg`, 1) | 8.3 |
| 6 | `Flow` (2p), `flow`, `Flow` | `Flow_001.svg`=m1p2, `Flow.svg`=m3p1 | line 6: C(`Flow.svg`, 1); line 9: C(`flow.svg`, 6) | 8.3 |
| 7 | `x.svg`, `X.png` | `X.svg`=m2p1 | line 4: C(`x.svg`, 1) | 8.1 step 4, 8.3 |
| 8 | u, `CASE` | `CASE.svg`=m2p1 | line 4: C(`case.svg`, 1) | stem and declared names share one name space |
| 9 | `same`, `same` | `same.svg`=m2p1 | line 4: E(1), in full: `The image name "same.svg" is used again; the image from the block at line 1 is replaced` | unchanged (E06) |
| 10 | `\u00e9`, `e\u0301` | `e\u0301.svg`=m2p1 | line 4: C(`\u00e9.svg`, 1) | 8.2 (NFC in the key) |
| 11 | `a/x`, `b/x` | `a_x.svg`=m1p1, `b_x.svg`=m2p1 | none | 8.1, 8.2 |
| 12 | `x`, `a/x` | `x.svg`=m1p1, `a_x.svg`=m2p1 | none | 8.2 |
| 13 | `a/x`, `x` | `a_x.svg`=m1p1, `x.svg`=m2p1 | none | 8.2 |
| 14 | `a/x`, `a/x` | `a_x.svg`=m2p1 | line 4: E(1) | items 1 and 2 |
| 15 | `a/x`, `a\x`, `./a//x` | `a_x.svg`=m3p1 | line 4: E(1); line 7: E(4) | 8.1 steps 1 and 5 |
| 16 | `a/x`, `A/X` | `A_X.svg`=m2p1 | line 4: C(`a_x.svg`, 1) | 8.2 (case folding of derived names) |
| 17 | `a_x`, `a/x` | `a_x.svg`=m2p1 | line 4: E(1) | 8.2, accepted exception |
| 18 | `a/x`, `a_x` | `a_x.svg`=m2p1 | line 4: E(1) | 8.2, accepted exception |
| 19 | `a_b/x`, `a/b/x` | `a_b_x.svg`=m2p1 | line 4: E(1) | 8.2, accepted exception (derived and derived) |
| 20 | `a/x` (2p), `a_x_001` | `a_x.svg`=m1p1, `a_x_001.svg`=m2p1 | line 6: E(1) | 8.2, accepted exception (generated and literal) |
| 21 | `a_x` (2p), `a/x_001` | `a_x.svg`=m1p1, `a_x_001.svg`=m2p1 | line 6: E(1) | 8.2, accepted exception (generated and derived) |
| 22 | `a/x` (2p), u, u | `a_x.svg`=m1p1, `a_x_001.svg`=m1p2, `case_001.svg`=m2p1, `case_002.svg`=m3p1 | none | 8.3 (counter) |
| 23 | `../x`, `a/../x`, `x` | `x.svg`=m3p1 | line 4: E(1); line 7: E(4) | 8.1 step 5 |
| 24 | `/x` | `x.svg`=m1p1 | none | 8.1 step 5 |
| 25 | `C:\d\x` | `d_x.svg`=m1p1 | none | 8.1 step 5 (drive dropped) |
| 26 | `C:x`, `/C:/x` | `C_x.svg`=m1p1, `C__x.svg`=m2p1 | lines 1 and 4: warning `IMAGE_NAME_CHANGED` | 8.1 steps 5 and 7 (a drive only at the start; `:` replaced, decision 1440) |
| 27 | `a/./b//x.png` (2p) | `a_b_x.svg`=m1p1, `a_b_x_001.svg`=m1p2 | none | 8.1 steps 4 and 5 |
| 28 | `a.svg/x` | `a.svg_x.svg`=m1p1 | none | 8.1 step 4 (file part only) |
| 29 | `a/x\u0001y` | `a_x_y.svg`=m1p1 | none | 8.1 step 6 (a control character at the end would be trimmed by step 1) |
| 30 | `some/folder/`, u | `case.svg`=m1p1, `case_001.svg`=m2p1 | none | item 5, unchanged (F07) |
| 31 | `a/.`, `a/..`, `a/.svg`, `a//`, `a\` | `case.svg`, `case_001.svg`, `case_002.svg`, `case_003.svg`, `case_004.svg` = m1p1..m5p1 | none | 8.1 steps 2 and 4 (folder-only) |
| 32 | `sub/folder/picture.svg` | `sub_folder_picture.svg`=m1p1 | none | 8.1 (was `picture.svg`) |
| 33 | `UseCase 1: ePRO` | `UseCase 1_ ePRO.svg`=m1p1 | line 1: warning `IMAGE_NAME_CHANGED` | 8.1 step 7 (`:` replaced, decision 1440) |
| 34 | `con` | `con_.svg`=m1p1 | line 1: warning `IMAGE_NAME_CHANGED` | 8.1 step 7 (a device name gets `_`, decision 1440) |

CLI examples (`render <files> -o out`). Each file holds the blocks shown, and the messages are the CLI's own lines.
"Ignoring case" and "case-sensitive" describe the actual behaviour of `out`'s file system.

| # | Files in argument order | Files in `out/` = content | CLI messages, exit status | Rule |
|-|-|-|-|-|
| C1 | `one.puml` (`Flow`), `two.puml` (`flow`) | `flow.svg`=two's (`Flow.svg` set aside, then deleted) | `two.puml: warning: flow.svg replaces Flow.svg from one.puml; the names differ only in case or Unicode normalisation`; 0 | steps 2 to 6 |
| C2 | `one.puml` (`Flow`), `two.puml` (`flow`), `three.puml` (`FLOW`) | exactly one file, `FLOW.svg`=three's | two's warning names `Flow.svg` from `one.puml`; three's names `flow.svg` from `two.puml`; 0 | each warning names the preceding successful write |
| C3 | `one.puml` (`same`), `two.puml` (`same`) | `same.svg`=two's | `two.puml: warning: same.svg replaces the image of the same name from one.puml`; 0 | unchanged (item 1) |
| C4 | `one.puml` (`a/x`), `two.puml` (`b/x`) | `a_x.svg`=one's, `b_x.svg`=two's | none; 0 | 8.2 |
| C5 | `one.puml` (`x`), `two.puml` (`a/x`) | `x.svg`=one's, `a_x.svg`=two's | none; 0 | 8.2 |
| C6 | `one.puml` (`a_x`), `two.puml` (`a/x`) | `a_x.svg`=two's | `two.puml: warning: a_x.svg replaces the image of the same name from one.puml`; 0 | 8.2, accepted exception |
| C7 | `one.puml` (`Flow`, `flow`) | `flow.svg`=block 2 | none from the CLI; the library's `one.puml:4: warning: The image name "flow.svg" equals "Flow.svg" ignoring case and Unicode normalisation; ...`, printed after the write; 0 | within one source; order of output |
| C8 | `a/case.puml` (u), `b/case.puml` (u) | `case.svg`=b's | `b/case.puml: warning: case.svg replaces the image of the same name from a/case.puml`; 0 | source folders |
| C9 | `one.puml` (`flow`), with `Flow.svg` already in `out/` before the run | ignoring case: one file with one's content, its spelling up to the file system; case-sensitive: `Flow.svg` (old, untouched) and `flow.svg` | none; 0 | rule 5 |
| C10 | `one.puml` (`same`), with `same.svg` already in `out/` | `same.svg`=one's | none; 0 | step 5 (commit under the exact name) |
| C11 | `one.puml` (`same`), with `same.svg` a symbolic link to `../keep.svg` | `same.svg` is now a regular file with one's image; `../keep.svg` unchanged | none; 0 | step 5 (links never followed; a behaviour change) |
| C12 | `one.puml` (`Flow`), `two.puml` (`flow`); `out/Flow.svg` is changed between the two writes | `Flow.svg` as changed; no `flow.svg`; no temporary file | `two.puml: error: cannot write flow.svg: out/Flow.svg was changed after this run wrote it`; 1 | step 2 |
| C13 | `one.puml` (`Flow`), `two.puml` (`flow`), `three.puml` (`FLOW`); only the second commit fails | after two: `Flow.svg`=one's (restored), no temporary file; after three: exactly `FLOW.svg`=three's | `two.puml: error: cannot write flow.svg: cannot move out/.uml-render-<random>.tmp to out/flow.svg: <message>`; `three.puml: warning: FLOW.svg replaces Flow.svg from one.puml; ...`; 1 | failure rule; the entry stays `Flow.svg` |
| C14 | `one.puml` (`con`) | `con_.svg` | the library's `one.puml:1: warning: The image name "con" is not allowed as a file name on every platform; the image is named "con_.svg"`; 0 | 8.1 step 7 (decision 1440); the writer's name check 3 stays for a name that reaches it unchanged |
| C15 | `one.puml` (`same`), with `out/same.svg` a directory | the directory, unchanged | `one.puml: error: cannot write same.svg: out/same.svg is a directory`; 1 | step 1 |
| C16 | `first.puml` (u), then `FIRST.puml`, the same file, on a volume that ignores case | `FIRST.svg` only | none; 0 | one source by `Files.isSameFile`; steps 2 to 6 |
| C17 | `one.puml` (`\u00e9`), `two.puml` (`e\u0301`) | one file whose name has the key of `\u00e9.svg`, with two's image | `two.puml: warning: e\u0301.svg replaces \u00e9.svg from one.puml; ...`; 0 | 8.2 key; disk guarantee up to the stored Unicode form |
| C18 | `one.puml` (`Flow`), `two.puml` (`flow`), with `flow.svg` already in `out/` before the run, on a case-sensitive volume | after one: `flow.svg` (old) and `Flow.svg`=one's; after two: exactly `flow.svg`=two's (the old `flow.svg` replaced by the commit, `Flow.svg` set aside and deleted) | `two.puml: warning: flow.svg replaces Flow.svg from one.puml; ...`; 0 | step 5, rule 5 (exact-name replacement) |

### 8.6 Feature cases and tests to add or change

The spec addendum creates no cases. Error-suite cases need official output, which a spec session records with
`tools/oracle/run testdata/features/errors/<case>`. Implementation sessions never run the oracle. The oracle results
were first predicted from E10, K02 and E06; a case whose recorded output differed from the prediction was to be
dropped, and its unit test would cover the rule instead. A spec session recorded all three cases on 2026-12-06 with
PlantUML 1.2026.10 on the macOS reference host (Darwin 27.2.0, arm64; the runner's temporary output folder and the
checkout are both on a volume that ignores case). Each recorded output equals the prediction, so all three are kept.
The column below gives what the oracle wrote: the file names in `official/` and in `oracle.json` agree, `status` is
`ok` with no errors, and the message in each SVG identifies the block.

`testdata/features/errors/` (scored at T0 for names and at T1 to T3 for content against the stored macOS output):

| Case | Source (blocks, messages `mBpP`) | Ours, expected | Oracle on the macOS reference host, observed 2026-12-06 (1.2026.10) | T0 today | Expected after the change |
|-|-|-|-|-|-|
| `SRC-12-case-only-names` (add) | `Flow`, `flow`, `Flow` | one image, `Flow.svg`=m3p1 (example 3) | `Flow.svg`=m3p1, the only image, as predicted: the volume ignores case, so the first spelling stays with the last content (as K02) | fails, confirmed: `official [Flow.svg], ours [flow.svg]`. Today's result is `flow.svg`, `Flow.svg`, which the suite writes in order, leaving one file spelled `flow.svg` | T0 and T1 pass |
| `SRC-12-case-only-pages` (add) | `Flow` (2p), `flow`, `Flow` | `Flow_001.svg`=m1p2, `Flow.svg`=m3p1 (example 6) | `Flow.svg`=m3p1 and `Flow_001.svg`=m1p2, as predicted | fails, confirmed: `official [Flow.svg, Flow_001.svg], ours [Flow_001.svg, flow.svg]` | T0 and T1 pass |
| `SRC-12-dot-folder-same-name` (add) | `./x`, `x` | one image, `x.svg`=m2p1 (8.1 step 5) | `x.svg`=m2p1, the only image, as predicted: both blocks write the same file | passes, confirmed (T0 to T2 pass; T3 is recorded as skipped): today only the last segment counts | T0 and T1 pass. It guards step 5 against a derivation that would give `._x` or keep a `.` segment |

Each case gets a `case.md` that names this section and decision 1427. For the two case-only cases it also says that
the first and last spellings agree on purpose. `ErrorSuiteTest` raises `CASES` by the number of these cases that are
kept, and `CASES_T0` by the number of kept cases that pass T0 after the implementation, from 119 and 109 today. All
three are kept, so the floors become 122 and 112. With the cases recorded and the floors unchanged, the suite reports
122 cases and 110 at T0 today (only `SRC-12-dot-folder-same-name` of the three passes), which the current floors
accept. The 16 existing naming cases (section 7) use neither case-only names nor folders, so none of them changes. Deliberately not
added:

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
  `../x`, `a/../x`, `a/./b//x.png`, `a.svg/x`, `A/X`, `a_b/x`, `a/b/x`, `C:\d\x`, `C:x`, `/C:/x`, `con`, `a/.`,
  `a/..`, `a//`, `a\`, `UseCase 1: ePRO`. Expected first images: `a_x.svg`, `b_x.svg`, `x.svg`, `a_x.svg`, `a_x.svg`,
  `x.svg`, `x.svg`, `x.svg`, `a_b_x.svg`, `a.svg_x.svg`, `A_X.svg`, `a_b_x.svg`, `a_b_x.svg`, `d_x.svg`, `C:x.svg`,
  `C:_x.svg`, `con.svg`, then `case.svg`, `case_001.svg`, `case_002.svg`, `case_003.svg` for the four folder-only
  names, then `UseCase 1: ePRO.svg`. The source stage reports no issue: clash warnings belong to `UmlRenderer`, and
  refusals to the CLI. The control-character step (`a/x\u0001y` gives `a_x_y`) is a unit test, because a feature
  file would hide the character.

Existing tests and their fate (the implementing package; every new or rewritten assertion must fail before the
change). Every replacement test gives each block distinct SVG content and checks the directory listing of `out`, not
`Files.exists`, which ignores case on macOS.

| Test | Fate |
|-|-|
| `ImageNameClashTest.caseOnlyClashesKeepAllThreeImagesAndNameTheFirst` | Rewrite (example 2): one image `FLOW.svg`, whose SVG holds `third`; warnings at line 4 naming `Flow.svg` and line 1, and at line 7 naming `flow.svg` and line 4. Rename it, for example `caseOnlyNamesClashAndTheLastSpellingWins`. |
| `ImageNameClashTest.exactRepeatWinsOverCaseWarningAndUpdatesTheFirstKeptSpelling` | Rewrite: `Flow`, `flow`, `flow`, `Flow`, `FLOW` gives one image `FLOW.svg` holding `fifth`. Warnings: line 4 C(`Flow.svg`, 1), line 7 E(4), line 10 C(`flow.svg`, 7), line 13 C(`Flow.svg`, 10). Rename it, for example `eachClashNamesTheImageItReplaces`. |
| `ImageNameClashTest.flattenedNamesClashAndWarningsPreserveAnErrorOutcome` | Split. `a/x`, `b/x` then `@startfoo` gives `a_x.svg` (holding `first`) and `b_x.svg` (holding `second`), no warning, and an error. `a/x`, `a\x` then `@startfoo` gives `a_x.svg` holding `second`, E(1) at line 4, and still an error. |
| `ImageNameClashTest`: the other four tests | Keep. |
| `MainTest.laterFileReplacesAnExactNameAndWarns` | Keep. Its second run, over a `same.svg` left by the first run, still overwrites with no warning (C10). |
| `MainTest.caseOnlyNamesAcrossFilesWarn` | Rewrite (C1): the new warning text. The listing holds exactly `flow.svg` with the last image. |
| `MainTest.caseOnlyNamesInOneFileOnlyPrintTheLibraryWarning` | Rewrite (C7): the new library text; the listing holds only `flow.svg`. |
| `MainTest.twoSpellingsInOneLaterSourceBothWarnAboutTheEarlierSource` | Rewrite: `first.puml` (`x`), `later.puml` (`X`, `x`). The library keeps only `later`'s `x.svg` and warns at line 4: C(`X.svg`, 1). The CLI prints one exact warning naming `first.puml`, before the library warning (order of output). The listing holds `x.svg` with `later`'s second block. Rename it, for example `aLaterSourceWithTwoSpellingsWarnsOnceForItsSurvivingImage`. |
| `MainTest.exactSpellingTakesPrecedenceOverAMoreRecentCaseMatch` | Rewrite: `Flow`, `flow`, `Flow` over three files. `second` names `Flow.svg` from `first`, and `third` names `flow.svg` from `second`: each warning names the preceding successful write. One file, `Flow.svg`, holds `third`'s image. Rename it. |
| `MainTest.caseWarningNamesTheEarliestMatchingSpellingFromAnotherSource` | Rewrite as C2, the three-spelling chain: the warnings name `Flow.svg` from `first`, then `flow.svg` from `second`. Exactly one file, `FLOW.svg`, holds `third`'s image, and no temporary file is left. Rename it. |
| `MainTest.equivalentArgumentPathsIdentifyTheSameSourceAndDiagnosticsKeepTheirSpelling` | Keep (`Files.isSameFile` gives the same result). |
| `MainTest.aFailedWriteDoesNotWarnThatItReplacedAnImage` | Keep. The directory the test puts at `same.svg` is now refused by step 1 with `out/same.svg is a directory`; still exit status 1 and no replacement warning. |
| `MainTest.anImageNameTheFileSystemRefusesIsAnErrorNotACrash` | Rewrite through the name check and the new `Main.write` signature. A name holding NUL is a write error with a reason (name check 1), not an exception, and `good.svg` is written. |

New tests:

- `ImageNamesTest`: every step of 8.1, using the flat names of examples 11 to 34 and `SRC-02-folder-names`, and
  `a/x\u0001y` giving `a_x_y`. The name key: `İ` against `I\u0307`, and `\u00e9` against `e\u0301`.
- `ImageNameClashTest`: examples 4, 5, 7, 8, 10, 16, 17, 19, 20, 21 and 22, with exact texts and lines. Each one
  asserts the surviving image's content (its message in the SVG), not only its name. Example 5 also checks that
  `Flow_001.svg` holds `m1p2`.
- `MainTest`, without the seam:
  - C2 (above), C6, C8 and C17. C17 expects one `.svg` file whose name has the key of `\u00e9.svg`, and checks it by
    the key, not by the exact stored characters.
  - C9 and C16 branch on the case behaviour of the test folder, probed by creating a file and looking it up under
    another case, not on the OS name. C9 on a case-sensitive folder: `Flow.svg` keeps its old content. On either,
    nothing the run did not write is moved or deleted. C16 runs only where the probe shows a folder that ignores
    case.
  - C11 is skipped where symbolic links cannot be made. C14 runs on every host.
- `MainTest`, through the file-operations seam. Each test asserts the bytes and paths on disk (a directory listing
  of `out`, temporary files included), the diagnostics in order, and the exit status. It also checks the entry's state
  through a following write to the same key: what that write sets aside and which file its replacement warning names.
  - **step 1 or 2 I/O error**: reading `P`'s attributes fails, and in a second test hashing `Q` fails. A write error
    names the path, no temporary file is created, `out` is unchanged, and the exit status is 1. The next write
    to the key still sets `Q` aside.
  - **step 3 failures**: creating `T` fails; writing `T` fails; all 10 `CREATE_NEW` attempts collide. Each gives a write
    error and exit status 1, leaves no temporary file (`T` deleted where it was created) and leaves the entry unchanged.
  - **placeholder creation fails** (step 4.1): a write error, `T` deleted, `Q` intact at its name, entry unchanged.
  - **step 4 re-check fails**: in one test `Q` changes, which gives `<Q> was changed after this run wrote it`. In a
    second test `B` gains a byte, which gives the placeholder error. In the first, `B` is deleted. In the second, `B`
    is left in place with its warning.
  - **failed set-aside**: the move of `Q` onto `B` fails. The placeholder and `T` are deleted, `Flow.svg` is intact,
    there is a write error, and the exit status is 1.
  - **C13, failed commit, successful restore**: fail only the second commit, after checking that `B` holds the first
    image's bytes. The restore puts `Flow.svg` back with its bytes, no `.tmp` file is left, and the entry is
    unchanged. A third commit (`FLOW`) then runs normally, sets `Flow.svg` aside and names `Flow.svg` from `one.puml`.
  - **cleanup failure, then a successful restore**: the commit fails and deleting `T` fails. The restore still runs,
    and `Flow.svg` is back. The write error is printed first, then the cleanup warning naming `T`. `T` is left, and
    the exit status is 1.
  - **failed restore with `Q` occupied**: the seam fails the commit and creates a file at `Q` before the restore. The
    file at `Q` is intact, `B` holds the earlier image, and both errors are printed, the second naming `B`. A later
    write to the key sets nothing aside and leaves `B` untouched.
  - **key read fails after the commit**: a warning names `P`, the exit status is 0, the new image is at `P`, step 6
    deletes `B`, and the entry is recorded without a key. The next write to the key sets the file aside on the
    SHA-256 alone.
  - **key read after a restore**: not applicable. The key is not read again after a restore (recovery). A test checks
    that no attribute read follows the restore move.
  - **failed delete of `B` after the commit**: the cleanup warning, exit status 0; the listing holds the new image and
    `B`.
  - **I/O error while checking `B` in step 6**: hashing `B` fails. `B` is left, a warning names it, the exit status is
    0, and the new entry is recorded.
  - **`B` no longer owned at step 6**: the seam changes `B` after the set-aside. `B` is left in place with its
    changed bytes, nothing is moved back to `Q`, the warning names `B`, the exit status is 0, and the new entry is
    recorded.
  - **same-byte swap without file keys**: the seam reports no file key and swaps `Q` for a file with the same bytes
    before step 4. It is moved and deleted, and the listing holds only the new image.
  - **C12**: the seam changes `Flow.svg` before step 2 of the second write, instead of the `PrintStream` hook.
  - **C18**: on a folder the probe shows to be case-sensitive, a `flow.svg` that was there before the run is replaced
    by the commit of `two.puml`. Exactly `flow.svg` is left, with two's bytes. On a folder that ignores case, the test
    expects one file with two's bytes, its spelling up to the file system.
- Name-check unit test, with per-host expectations:
  - refused on every host: `a/b.svg`, `../x.svg`, `con.svg`, `Con .txt.svg`, `com¹.svg`, `COM0.svg`, `lpt0.svg`,
    `conin$.svg`, `CONOUT$.svg`;
  - `C:x.svg`, `C:_x.svg` and `UseCase 1: ePRO.svg`: pass on POSIX, refused on Windows;
  - pass on every host: `x.svg`, `e\u0301.svg`, `name with spaces.svg`, `a.b.svg`.
- `ErrorSuiteTest`: the floors, as described above.

User docs in the same package (plan §10):

- [pages-and-file-names.md](../user/pages-and-file-names.md): case-only names, folders, the device-name refusal and
  the accepted collisions, with examples 1, 11, 12, 17 and 19.
- [differences.md](../user/differences.md):
  - folders are joined with `_` rather than written as subfolders;
  - names equal ignoring case and Unicode form are one name on every host;
  - section 6's host-aliasing limitation;
  - the CLI replaces a symbolic link at a target rather than writing through it, and a replaced file loses its mode,
    ACLs, extended attributes and hard links.
- `docs/features.md`: the SRC-12 row names the cases kept.
