# 1431 Image names: case and folder rules

Date: 2026-12-06. The spec addendum that owner decision [1427](1427-owner-answers-after-1426.md) items 3 and 4 call
for: [spec/image-names.md section 8](../spec/image-names.md#8-case-and-folder-rules-decided-by-decision-1427). It
replaces the case-only and folder rules that [decision 1417](1417-image-name-clash-spec.md) proposed and
[decision 1420](1420-implement-image-name-clash-handling.md) implemented. Documentation only: no code, test or test data
changed. This is our own design. The oracle was not run. Where the spec mentions an oracle result, it is a
prediction that a feature case tests. Unchanged: last wins within a source (1427 item 2) and across CLI inputs
(item 1), a folder-only name counts as unnamed (item 5), the start token, image counts and numbering.

## Decisions

1. **Flat name (spec 8.1).**
   - Trim the name and treat `\` as `/`.
   - A name that is empty or ends in a separator is folder-only, so it has no name (item 5).
   - Strip one `.svg` or `.png` from the last segment. If that segment is then empty, `.` or `..`, the name is
     folder-only too. This check comes after the suffix is removed and before the folder part is normalised.
   - Normalise the folder segments: drop a leading drive (`C:`), empty segments and `.` segments, and let `..` remove
     the segment before it, or drop it if none is left.
   - Replace control characters with `_`, as today, and join the segments with `_`.

   So `a/x` gives `a_x`, `C:\d\x` gives `d_x`, and `x` stays `x`. The flat name depends only on the declared name.
   Why: `_` is the owners' example and the page-suffix character, and it is valid on every host. Normalising is our
   own design: a declared name is read as a relative path below the output folder, so spellings of one path are one
   name. A flat name can never hold a drive or `..`.
2. **No other character is replaced in names.** Corpus sources declare names with `:` (`"UseCase 1: ePRO
   Collection"`), and IG pages include those images by that name. The library returns every name. The CLI refuses,
   as a write error, names its host cannot store as a plain file name in the output folder. It also refuses Windows
   device names (`CON`, `PRN`, `AUX`, `NUL`, `COM1` to `COM9`, `LPT1` to `LPT9`, and `COM`/`LPT` with `¹²³`, in any
   case and with any extension) on every host, so its result does not depend on the host.
3. **One name space (spec 8.2).** The name key is the written file name in NFC, lower-cased with
   `toLowerCase(Locale.ROOT)`. Written names keep their spelling. Two images with equal keys clash, whether a name was
   declared, derived from folders or generated from the stem. NFC is included because APFS treats composed and
   decomposed forms as one file. Other host aliasing (NTFS and APFS case tables, for example `ı` and `I`) is a known
   limitation (spec section 6). So `a/x` and `b/x` coexist as `a_x.svg` and `b_x.svg`, and a plain `x` keeps `x.svg`
   beside `a_x.svg`. `A/x` and `a/x` clash (item 3 applied to derived names). Identical names, including normalised
   folders, follow last wins.
4. **Within one source (spec 8.3)**, a later image with an equal key removes the earlier one and keeps its own
   position and spelling, so the written file has the winner's spelling. When the spellings are identical, the 1420
   warning is kept word for word. Otherwise the warning is `The image name "<name>" equals "<earlier>" ignoring case
   and Unicode normalisation; the image from the block at line <L> is replaced`. Each warning names the image it
   replaces directly. The 1420 case-only warning is removed, and the counter is unchanged.
5. **CLI (spec 8.4).**
   - Two arguments are the same source when their `toRealPath()` values are equal.
   - The run keeps one entry per name key: the latest successful write, with its spelling, source, SHA-256 and file
     key. A file is owned only while it still matches its entry.
   - Every write is staged. The bytes go to a temporary file in `-o`. An owned file under an earlier spelling is moved
     aside, and the temporary file is moved atomically onto the final name; a symbolic link there is replaced, never
     followed. Then the set-aside file is deleted.
   - On any failure, the temporary file is removed and the set-aside file is moved back. The CLI prints
     `cannot write <name>: <reason naming the path>` and exits with status 1, and the entry, and so the winner,
     stays the earlier image.
   - The CLI refuses to write over a directory or another entry that is not a regular file. It refuses an
     earlier-spelling file that changed after the run wrote it. Every final, temporary and set-aside path must be a
     direct child of `-o` whose file name equals the name exactly.
   - Apart from replacing the entry under exactly the name it writes, the CLI never deletes or replaces a file whose
     content this run did not write.
   - Files that were in `-o` before the run are exempt from the winner-spelling guarantee: the CLI does not look for
     them, and a file system that ignores case may keep their spelling.
   - After a replacement from another source, the CLI prints the 1420 warning when the spellings are identical, and
     otherwise `<name> replaces <earlier name> from <earlier file>; the names differ only in case or Unicode
     normalisation`. Each warning names the write it replaced directly.

## Accepted exceptions to item 4's wording (owner, 2026-12-06)

Item 4 says that images whose names differ only in their folder part no longer clash. The simple `_` join leaves
three ways for two different declared names to give equal flat names. The owners accepted all three: they clash,
the last wins, and the ordinary clash warning names the replaced block's line.

- **Derived and derived:** `a_b/x` and `a/b/x` both give `a_b_x.svg`.
- **Derived and literal:** `a/x` and a literal `a_x` both give `a_x.svg`.
- **Derived and generated:** `a/x` with two pages gives `a_x_001.svg`, which a literal `a_x_001` also gives.

Reason: any rule that avoids these collisions is worse. An escape that makes the derivation one-to-one would rename
literal names that already contain `_`, which are common (`flow_001`, and many corpus names). Renaming on a collision
would make a name depend on other blocks, the renaming that 1417 rejected because IG pages include images by name.
Corpus evidence: no corpus file declares a folder in a name (spec section 3), so no corpus image is affected. Besides
these, names merge only when they are equal by the name key (case, Unicode form) or spell the same path. Both are
intended, and both are warned.

## Feature cases (spec 8.6)

- **Error suite, add:**
  - `testdata/features/errors/SRC-12-case-only-names`: `Flow`, `flow`, `Flow` gives `Flow.svg` with the third block.
  - `SRC-12-case-only-pages`: `Flow` with two pages, then `flow`, `Flow`, gives `Flow_001.svg` with page 2 of block 1
    and `Flow.svg` with block 3. It and `SRC-12-case-only-names` fail T0 today.
  - `SRC-12-dot-folder-same-name`: `./x`, `x` gives `x.svg` with block 2. It passes today and guards the folder
    normalisation.

  A spec session records their official output. The oracle is predicted to give the same files on the macOS
  reference host. A case whose recorded output differs is dropped. The `ErrorSuiteTest` floors rise by the number of
  cases kept and, for T0, by the number of those that pass T0.
- **Source suite, change:** in `testdata/features/source/SRC-02-named-blocks/expected.txt`, `picture.svg` becomes
  `sub_folder_picture.svg`.
- **Source suite, add:** `testdata/features/source/SRC-02-folder-names`, with a hand-written `expected.txt` that
  covers every step of the flat name, the drive, `a_b/x` against `a/b/x`, and the device name (which the library
  keeps).
- **No new case:** no existing error-suite naming case changes. Case-only names whose first and last spellings
  differ, and names with real folders, get no error-suite case. The stored macOS output (a case-insensitive volume,
  subfolders flattened by the runner) cannot show our names.
- **Test fates:** spec 8.6 lists every existing `ImageNameClashTest` and `MainTest` test with its fate (three
  rewritten or split and four kept in core; five rewritten and three kept in the CLI). It also lists the new tests: the
  three-spelling chain, files that were there before the run, a file changed since the write, a failure after
  staging, a symbolic link at the target, device names, and the name check.

## Follow-ups for the implementing package

- `ImageNames.fromDeclared` (the flat name), the NFC and `Locale.ROOT` key and the clash step in `UmlRenderer`, and
  the CLI's entries, staged write, name check and `toRealPath()` sources in `Main`. Update the
  `RenderResult`/`RenderedImage` javadoc: names are unique by the key.
- User docs: [pages-and-file-names.md](../user/pages-and-file-names.md), and
  [differences.md](../user/differences.md), including the host-aliasing limitation. Also the `docs/features.md`
  SRC-12 row.
- The publisher keeps the first image of a name ignoring case. The library and CLI keep the last. That difference is
  unchanged and is raised at integration (D14).
