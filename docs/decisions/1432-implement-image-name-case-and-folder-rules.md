# 1432 Implement the image-name case and folder rules

Date 2026-12-06. Implements owner decision [1427](1427-owner-answers-after-1426.md) items 3 and 4 as specified in
[spec/image-names.md section 8](../spec/image-names.md#8-case-and-folder-rules-decided-by-decision-1427) and
[decision 1431](1431-image-name-case-and-folder-rules.md). Implementation was done from the spec and the stored
official output only. The oracle was not run.

## Implementation

- **Flat name (8.1).** `ImageNames.fromDeclared` reads the declared name as a relative path. It treats `\` as `/` and
  treats a name ending in a separator, or whose file part is empty, `.` or `..` once one `.svg` or `.png` is dropped,
  as folder-only. It drops a drive only as the first folder segment, drops empty and `.` segments, and lets `..` remove
  the segment before it. Then it replaces control characters in every segment with `_` and joins the segments with
  `_`. The suffix test compares ASCII letters only. The old test lower-cased the whole name first, which changes
  the length of some names, for example one ending in `İ`.
- **Name key (8.2).** `ImageNames.key` is `NFC(lower(NFC(name)))`, with `lower` = `toLowerCase(Locale.ROOT)`.
- **Clashes within a source (8.3).** `UmlRenderer.keepImage` keeps one image per key. A later image removes the earlier
  one and keeps its own position and spelling. The warning has two forms: the 1420 text when the spellings are
  identical, and the "equals ... ignoring case and Unicode normalisation" text when they differ. The 1420 case-only
  warning is gone. The `RenderResult` and `RenderedImage` javadoc now says names are unique by the key.
- **CLI (8.4).** The write path moved from `Main.write` into the new package-private `ImageWriter`, which `Main`
  creates once per run. It holds the run's entries, one per name key, and implements the name check (with the
  device-name denylist on every host) and the staged write. That covers the `.uml-render-<16 hex>.tmp` names from
  `SecureRandom`, up to 10 `CREATE_NEW` attempts, the placeholder and its re-check, the `ATOMIC_MOVE` set-aside and
  commit, the plain restore, the file key read after the commit and the step-6 check. Every message and transition of
  the 8.4 table is implemented. File operations go through the package-private `FileOperations` seam, whose
  `SYSTEM` instance calls `java.nio.file.Files`. `Main.run(args, out, err, FileOperations)` is the package-private
  entry that tests use. Sources are compared with `Files.isSameFile`, falling back to normalised absolute paths. After
  each image, the CLI prints that image's write error or warnings, then the file's library issues.

## Points the spec left open, read conservatively

- **Name check 1 without an exception.** When `getPath(n)` succeeds but has a root or more than one element, the spec
  gives no reason text. The CLI uses the name-check-2 reason, `<path> is not a plain file name in <out>`.
- **`.` and `..` as a whole name.** These names pass the letter of checks 1 and 2, because `outAbs.resolve("..")` has
  `outAbs` as its parent. The CLI refuses them with the same reason. No final or temporary name can be either, so
  output does not change.
- **I/O reasons.** The spec asks for a reason that names the path. The CLI writes `cannot read the attributes of <p>`,
  `cannot read <p>` (hashing), `cannot create <p>`, `cannot write <p>` and `cannot move <a> to <b>`, each followed by
  the cause. The cause is the file system's reason, or, for an exception without one, a short phrase such as `the
  file already exists`. The ten-collision error is `cannot create a temporary file in <out>: 10 random names were all
  taken`. The restore error's reason is the failed move: `... is kept in <B>: cannot move <B> to <Q>: <cause>`.
- **Step 4.2 when `Q` has vanished.** This gives `<Q> was changed after this run wrote it`. Another I/O error there is
  a write error with its own reason. In both cases recovery follows the "before `Q` reached `B`" row.
- **The placeholder's key.** The key is read while `B` is still open, right after it is created. If that read fails,
  the write fails at step 4. Recovery then deletes `B` only when the platform gives no key, because a key that was
  never recorded cannot be matched. Otherwise `B` is left, with `cannot check the temporary file <B>: its file key
  could not be read; it is left in place`, which does not claim that `B` changed. An I/O error while recovery checks
  `B` gives the same warning with its cause. Only a `B` that is positively not the empty placeholder gives the spec's
  "no longer the empty placeholder" warning.
- **Writing and closing the temporary files.** `FileOperations.createNew` returns the `CREATE_NEW` channel, and the
  bytes are written through it. The file is never opened again for writing, so a mode that forbids writing (a
  restrictive umask) does not stop the write, as with the old single `Files.write`. The path is recorded as `T` or
  `B` as soon as the file exists. A failed write or close (`cannot close <p>: <cause>`) is a step-3 or step-4
  failure, and recovery removes the file.
- **Unexpected runtime exceptions.** A `RuntimeException` (a `SecurityException`, for example) counts as an I/O failure
  wherever the protocol handles one. Before the commit it runs the same recovery and is reported as a write error
  (`unexpected error: <exception>`). From the commit move, it is a failed commit. From deleting a temporary file,
  from the restore, from checking the placeholder or from reading the new file's key, it gives that step's warning or
  error, with the exception as printed as its cause, and every later step still runs. A failed restore is recorded as
  kept aside. The `FileOperations` contract says a move either takes effect and returns, or throws without taking
  effect. Recovery relies on that.

No behaviour was invented beyond these points. One spec rule was refined: the recovery after a step-4 failure and its
row in the 8.4 transition table now name the "cannot check the temporary file" warnings above, beside the spec's "no
longer the empty placeholder" warning. Spec 8.4 says so where it applies. Its transition table and step 6 also name
the cleanup warning for a `T` that cannot be deleted after a failed commit, and a runtime exception as a failed check.

## Known limitation: file keys across a rename

Ownership assumes that a rename within the output folder keeps `fileKey()`, as it does on the Unix file systems where
Java gives a key. Where a file system gives a key that a rename changes (some FAT-family volumes, for example), a
later write can be refused with `<Q> was changed after this run wrote it`, or `B` can be left with the step-6
warning. Both are warnings or errors with every image still on disk. Neither loses data.

## Tests

- Core: `ImageNamesTest` covers every step of 8.1 with the flat names of examples 11 to 34 and `SRC-02-folder-names`,
  plus `a/x\u0001y`, the ASCII-only suffix test and the name key (`İ` against `İ`, `é` against
  `é`). `ImageNameClashTest` follows the 8.6 fate table: two tests rewritten and renamed, one split into two,
  four kept. It also adds examples 4, 5, 7, 8, 10, 16, 17, 19, 20, 21 and 22 with exact warning texts and lines, and
  checks each surviving image's message.
- CLI: `MainTest` follows the fate table: six tests rewritten (three renamed) and three kept, with the NUL test going
  through `ImageWriter`. It adds C2, C4/C5, C6, C8, C9 with C10, C11 (skipped where symbolic links cannot be made),
  C14, C15, C16 (only where the test folder ignores case), C17 (skipped where the host's file-name encoding cannot
  hold the characters) and the name-check unit test with per-host expectations. C9, C16, C18 and the failed-restore
  test branch on a probe of the test folder's case behaviour, not on the OS name. The new `MainStagedWriteTest`
  drives each failure path of 8.6 through the seam (34 tests). After review it also covers:
  - a failed close of `T` and of `B`;
  - a temporary file whose mode forbids writing;
  - a failed commit with nothing set aside, over a file that was there before;
  - a step-3 failure whose `T` cannot be deleted;
  - a failed read of the placeholder's key;
  - an unexpected runtime exception;
  - runtime failures when deleting `T` after a failed commit, during the restore, when reading the key after the
    commit, and when checking the placeholder in recovery and in step 6;
  - failed attribute reads at the placeholder's re-check and in recovery.

  Each test checks the listing of `out` (temporary files included), the diagnostics in order and the exit status. It
  checks the entry's state through a further write to the same key. Shared helpers are in `CliFiles`.
- Feature cases: `SRC-02-named-blocks` now expects `sub_folder_picture.svg`, and the new source case
  `SRC-02-folder-names` covers the 22 names of 8.6. The three oracle-recorded error cases (`SRC-12-case-only-names`,
  `SRC-12-case-only-pages`, `SRC-12-dot-folder-same-name`) pass T0 to T2, and T3 is skipped as recorded. The
  `ErrorSuiteTest` floors rise to 122 cases and 112 at T0, which is what the suite measures. No other feature
  snapshot changed, and `-Dconformance.approve` was not run.

## Not changed

The publisher still keeps the first image of a name, compared ignoring case. That difference stays for integration
(D14). The oracle runner's base-name flattening (spec section 6) is unchanged.
