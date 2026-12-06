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
   - Strip one `.svg` or `.png` from the last segment, ignoring ASCII case. If that segment is then empty, `.` or
     `..`, the name is folder-only too. This check comes after the suffix is removed and before the folder part is
     normalised.
   - Normalise the folder segments. A drive (`C:`) is dropped only as the first folder segment, at the very start of
     the name; a bare `C:` is the file part and stays (`C:.svg`). Empty segments and `.` segments are dropped, and
     `..` removes the segment before it, or is dropped if none is left.
   - Replace control characters with `_`, as today, and join the segments with `_`.

   So `a/x` gives `a_x`, `C:\d\x` gives `d_x`, `/C:/x` gives `C:_x`, and `x` stays `x`. The flat name depends only on
   the declared name, and never holds a separator or a `..` segment. Why: `_` is the owners' example and the
   page-suffix character, and it is valid on every host. Normalising is our own design: a declared name is read as a
   relative path below the output folder, so spellings of one path are one name.
2. **No other character is replaced in names.** Corpus sources declare names with `:` (`"UseCase 1: ePRO
   Collection"`), and IG pages include those images by that name. The library returns every name. The CLI's name
   check (spec 8.4) refuses three kinds of name:
   - a name that, parsed on its own, is not exactly one name element with no root. On Windows that refuses `C:x.svg`
     and `C:_x.svg`;
   - a name that does not resolve to a direct child of `-o` with the same name, up to canonical Unicode equivalence;
   - a Windows device name on every host, by the CLI's own denylist: Microsoft's reserved names (`CON`, `PRN`, `AUX`,
     `NUL`, `COM1` to `COM9`, `LPT1` to `LPT9`, and the superscript forms), plus `COM0`, `LPT0`, `CONIN$` and
     `CONOUT$`.
3. **One name space (spec 8.2).** The name key is `NFC(lower(NFC(name)))`, with `lower` = `toLowerCase(Locale.ROOT)`.
   Written names keep their spelling. Two images with equal keys clash, whether a name was declared, derived from
   folders or generated from the stem. NFC is included because APFS treats composed and decomposed forms as one file.
   The inner NFC makes `İ` and `I` + U+0307 equal. Other host aliasing is a known limitation (spec section 6): NTFS
   and APFS case tables (`ı` and `I`), and NTFS 8.3 short names (`LONGNA~1`). Such aliases are replaced without a
   warning. So `a/x` and `b/x` coexist as `a_x.svg` and `b_x.svg`, and a plain `x` keeps `x.svg` beside `a_x.svg`.
   `A/x` and `a/x` clash (item 3 applied to derived names). Identical names, including normalised folders, follow
   last wins.
4. **Within one source (spec 8.3)**, a later image with an equal key removes the earlier one and keeps its own
   position and spelling. The warning names the image it replaces directly.
5. **Warning wording.** 1427 item 3 asks for "the ordinary clash warning" in place of the 1420 case-only warning. We
   read that as the existing replacement warning in two forms. When the spellings are identical, the 1420 text is kept
   word for word. When they differ, the same warning names both spellings:
   - library: `The image name "<name>" equals "<earlier>" ignoring case and Unicode normalisation; the image from the
     block at line <L> is replaced`;
   - CLI: `<name> replaces <earlier name> from <earlier file>; the names differ only in case or Unicode normalisation`.

   The 1420 case-only warnings are removed.
6. **CLI (spec 8.4).**
   - **Trust model.** The output folder and its ancestors are controlled by the user who runs the CLI. Other writers
     to `-o` during a run are not supported, and the CLI does not defend against concurrent or hostile changes beyond
     what the spec states. Its goals: never follow a link at a target, never replace a directory, never write outside
     `-o`, never delete or move a file this run did not write (as far as it can tell), and never lose the earlier
     image of a replacement because of an I/O failure it observes.
   - **Sources** are the same when `Files.isSameFile` says so. If that throws, the CLI compares the normalised
     absolute paths. Stems and diagnostics keep the argument's spelling.
   - **Ownership.** One entry per name key records the latest successful write: its spelling, source, SHA-256, the
     file key where the platform gives one (read from the final path after the commit; a restore keeps the recorded
     key), and a state (at its name, or kept aside). A path is owned when it is a regular file (`NOFOLLOW_LINKS`)
     with that SHA-256 and, where available, that key. On Windows `fileKey()` is null, so a same-byte file swapped in
     by someone else could be moved and deleted. That loses nothing, and the trust model accepts it.
   - **Staged write.**
     1. Check the target. Refuse an entry at the final name that is neither a regular file nor a symbolic link. A
        regular file or a link is replaced by the commit, and a link is never followed.
     2. Check the earlier spelling. Refuse it if it is not owned. A missing file is not a failure. I/O errors here are
        write errors with nothing staged. An entry kept aside skips this step, though the commit may still land on that
        name where the file system resolves the final name to it.
     3. Write the bytes to `T` (`.uml-render-<random>.tmp`, created with `CREATE_NEW`, so it gets the default mode).
     4. Reserve an empty placeholder `B`, check again that both `Q` and `B` are still as expected (otherwise
        `<Q> was changed after this run wrote it`, or the placeholder error), and move the owned earlier spelling `Q`
        onto `B` atomically.
     5. Commit: move `T` atomically onto the final name. The commit ends at that successful move. A file that was
        there before the run, under exactly that name, is replaced, as rule 5 permits; on a case-sensitive volume
        this happens even after an earlier spelling has been set aside. A failed read of the file key afterwards is
        a warning, and the entry is then recorded without a key.
     6. Check that `B` is owned and delete it. If `B` is not owned, or the check fails with an I/O error, it is left
        in place with a warning. A failed delete is a warning too. The new entry is recorded in every case.
   - **Failure handling.**
     - A failed delete of `T` or of the placeholder is a warning. It never skips the restore and never replaces the
       original error.
     - The placeholder is deleted only while it is still the empty file this run created.
     - After a failed commit, `Q` is restored with `Files.move(B, Q)` without `REPLACE_EXISTING`. The restore ends at
       that successful move: the entry is unchanged and keeps its key.
     - The CLI reports `cannot write <name>: <reason naming the path>` and exits with status 1.
     - If the restore fails, a second error names `B`, and the entry is marked as kept aside: later writes to that key
       leave `B` alone.
     - Warnings after a successful commit (the key read, and step 6) never change the exit status. It stays 0 unless
       an error occurred earlier in the run, and an earlier error's status 1 is kept.
     - Spec 8.4 gives a table of every transition: the files, the entry, the diagnostics, the exit status and the
       temporary files.
   - **Rule 5.** The only replacement of a file this run did not write is the atomic commit under exactly the name
     being written. That covers files that were in `-o` before the run, including, on a file system that ignores
     case, one whose name differs only in case: its spelling is left to the file system, and it is exempt from the
     winner-spelling guarantee. Moving an earlier spelling aside happens only to an owned file.
   - **On disk.** For files the run writes, `-o` holds one file per name key, with the winner's spelling up to the
     Unicode form the file system stores.
   - **Limits, stated in the spec.** Replacing a target with `ATOMIC_MOVE` is provider-specific (`rename(2)`;
     `MoveFileEx` with `MOVEFILE_REPLACE_EXISTING`). The protocol relies on it only for the exact-name commit and the
     move onto its own placeholder. An interruption between steps 4 and 5 leaves the earlier image only in a
     `.uml-render-*.tmp`. On Windows, antivirus and indexers can make a rename fail for a moment.
   - **Behaviour changes for the user docs.** Today `Files.write` writes through a link at the target; the protocol
     replaces the link. Replacing by rename drops the old file's mode, ACLs and extended attributes, and splits hard
     links.
   - **Test seam.** The file operations go through a small package-private interface (create, write, move, delete,
     read attributes, open for reading), so that tests can make every failure path deterministic.

## Accepted exceptions to item 4's wording (owner, 2026-12-06)

Item 4 says that images whose names differ only in their folder part no longer clash. The simple `_` join leaves
three ways for two different declared names to give equal flat names. The owners accepted all three: they clash,
the last wins, and the ordinary clash warning names the replaced block's line.

- **Derived and derived:** `a_b/x` and `a/b/x` both give `a_b_x.svg`.
- **Derived and literal:** `a/x` and a literal `a_x` both give `a_x.svg`.
- **With a generated page name:** `a/x` with two pages gives `a_x_001.svg`, which a literal `a_x_001` also gives.
  Likewise, `a_x` with two pages and a derived `a/x_001` both give `a_x_001.svg`.

Reason: any rule that avoids these collisions is worse. An escape that makes the derivation one-to-one would rename
literal names that already contain `_`, which are common (`flow_001`, and many corpus names). Renaming on a collision
would make a name depend on other blocks, the renaming that 1417 rejected because IG pages include images by name.
Corpus evidence: no corpus file declares a folder in a name (spec section 3), so no corpus image is affected. Besides
these, names merge when they are equal by the name key (case, Unicode form) or spell the same path. Both are
intended, and both are warned. Host aliasing that the key does not capture is not warned (decision 3).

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
  covers every step of the flat name, the drive (`C:\d\x`, `C:x`, `/C:/x`), `a_b/x` against `a/b/x`, and the device
  name (which the library keeps).
- **No new case:** no existing error-suite naming case changes. Case-only names whose first and last spellings
  differ, and names with real folders, get no error-suite case. The stored macOS output (a case-insensitive volume,
  subfolders flattened by the runner) cannot show our names.
- **Test fates:** spec 8.6 lists every existing `ImageNameClashTest` and `MainTest` test with its fate (three
  rewritten or split and four kept in core; six rewritten and three kept in the CLI).
- **New tests:** spec 8.6 also lists them:
  - the three-spelling chain and NFC against NFD;
  - files that were in `-o` before the run, and the case-folding probe;
  - the failure paths through the seam: a failed set-aside, a failed commit, a failed restore, a failed delete, a
    same-byte swap without file keys, and `B` changing;
  - a symbolic link at the target, device names, and the name check with per-host expectations.

## Oracle record (2026-12-06)

A later spec session recorded the three error-suite cases with PlantUML 1.2026.10 on the macOS reference host (a
volume that ignores case). Each output equals the prediction, so all three are kept: `SRC-12-case-only-names` gives
`Flow.svg` holding the third block, `SRC-12-case-only-pages` gives `Flow.svg` (third block) and `Flow_001.svg` (the
first block's second page), and `SRC-12-dot-folder-same-name` gives `x.svg` holding the second block. Today the two
case-only cases fail T0 (ours ends with `flow.svg`) and the dot-folder case passes; the implementing package raises the
`ErrorSuiteTest` floors to 122 cases and 112 at T0. Spec 8.6 gives the observed column. The addendum
itself was still written without running the oracle.

## Follow-ups for the implementing package

- In core: `ImageNames.fromDeclared` (the flat name), the name key and the clash step in `UmlRenderer`. Update the
  `RenderResult`/`RenderedImage` javadoc: names are unique by the key.
- In the CLI's `Main`: the entries, the staged write, the name check, the file-operations seam and
  `Files.isSameFile` sources.
- User docs: [pages-and-file-names.md](../user/pages-and-file-names.md), and
  [differences.md](../user/differences.md), including the host-aliasing limitation, link replacement and the loss of
  file metadata on replacement. Also the `docs/features.md` SRC-12 row.
- The publisher keeps the first image of a name ignoring case. The library and CLI keep the last. That difference is
  unchanged and is raised at integration (D14).
