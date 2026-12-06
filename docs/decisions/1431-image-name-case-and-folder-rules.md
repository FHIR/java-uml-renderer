# 1431 Image names: case and folder rules

Date: 2026-12-06. The spec addendum that owner decision [1427](1427-owner-answers-after-1426.md) items 3 and 4 call
for: [spec/image-names.md section 8](../spec/image-names.md#8-case-and-folder-rules-decided-by-decision-1427). It
replaces the case-only and folder rules that [decision 1417](1417-image-name-clash-spec.md) proposed and
[decision 1420](1420-implement-image-name-clash-handling.md) implemented. Documentation only: no code, test or test data
changed. This is our own design. The oracle was not run, and nothing here depends on how the reference decides.
Unchanged: last wins within a source (1427 item 2) and across CLI inputs (item 1), a folder-only name counts as
unnamed (item 5), the start token, image counts and numbering.

## Decisions

1. **Flat name (spec 8.1).** Trim the name and treat `\` as `/`. A name that is empty or ends in a separator is
   folder-only, so it has no name (item 5). Strip one `.svg` or `.png` from the last segment. If that segment is then
   empty, `.` or `..`, the name is folder-only too. Normalise the folder segments lexically: drop empty and `.`
   segments, and let `..` remove the segment before it, or drop it if none is left. Replace control characters with
   `_`, as today, and join the segments with `_`. So `a/x` gives `a_x`, and `x` stays `x`. The flat name depends only
   on the declared name. Why: `_` is the owners' example and the page-suffix character, and it is valid on every
   host. Lexical normalisation makes names that denote the same path (`x`, `./x`, `a/../x`) one name. Testing for a
   folder-only name before normalising keeps `a/.` and `a/..` unnamed.
2. **No other character is replaced.** Corpus sources declare names with `:` (`"UseCase 1: ePRO Collection"`), and
   IG pages include those images by that name. Replacing the characters Windows forbids would rename them. A name the
   host cannot store fails when written: the CLI prints its existing `cannot write` error. Windows device names and
   Unicode normalisation forms are not handled.
3. **One name space, compared ignoring case (spec 8.2).** Two images clash when their written file names are equal
   after `toLowerCase(Locale.ROOT)`. It does not matter whether a name was declared, derived from folders or
   generated from the stem. So `a/x` and `b/x` coexist as `a_x.svg` and `b_x.svg`. A plain `x` keeps `x.svg` beside
   `a_x.svg`. `A/x` and `a/x` clash (item 3 applied to derived names), and identical names, including normalised
   folders, follow last wins.
4. **A derived name that equals a literal or generated name is an ordinary clash.** `a_x` and `a/x` both give
   `a_x.svg`. The last wins, and the warning names the replaced block's line. Rejected alternatives: an escape that
   makes the derivation one-to-one would rename literal names that contain `_`, which are common (`flow_001` and many
   corpus names). Renaming on a collision would make a name depend on other blocks, the renaming that 1417 rejected
   because IG pages include images by name. So an image is lost only when its flat name truly equals another, and
   never without a warning. No corpus file declares a folder.
5. **Within one source (spec 8.3)**, a later image with the same name ignoring case removes the earlier one and keeps
   its own position and spelling, so the written file has the winner's spelling. When the spellings are identical, the
   1420 warning is kept word for word. Otherwise the warning is `The image name "<name>" equals "<earlier>" ignoring
   case; the image from the block at line <L> is replaced`. Each warning names the image it replaces directly. The
   1420 case-only warning is removed, and the counter is unchanged.
6. **CLI (spec 8.4).** The CLI keeps one entry per run for each name ignoring case: the latest successful write.
   Before it writes a spelling that differs from the entry's, it deletes the earlier file, so the disk holds the
   winner's spelling on every file system. If that delete fails, the image is not written: the existing write error,
   exit status 1. After a write that replaces an image from another source, the CLI prints the 1420 replacement
   warning when the spellings are identical, and otherwise
   `<file>: warning: <name> replaces <earlier name> from <earlier file>; the names differ only in case`. The CLI never
   touches files it did not write in the run. A source file's own folder is still not part of its stem.

## Feature cases (spec 8.6)

- Add `testdata/features/errors/SRC-12-case-only-names` (`Flow`, `flow`, `Flow` gives `Flow.svg` with the third
  block), `SRC-12-case-only-pages` (`Flow` with two pages, then `flow`, `Flow`, gives `Flow_001.svg` with page 2 of
  block 1 and `Flow.svg` with block 3) and `SRC-12-dot-folder-same-name` (`./x`, `x` gives `x.svg` with block 2). A spec session records their official output.
  On the macOS reference host the oracle is predicted to give the same files, so T0 and T1 pass. A case whose
  recorded output differs is dropped. `ErrorSuiteTest` floors go from 119 and 109 to 122 and 112.
- Change `testdata/features/source/SRC-02-named-blocks/expected.txt`: `picture.svg` becomes
  `sub_folder_picture.svg`.
- Add `testdata/features/source/SRC-02-folder-names` (hand-written `expected.txt`), covering every step of the flat
  name derivation.
- No existing error-suite naming case changes. Case-only names whose first and last spellings differ, and names with
  real folders, get no error-suite case: the stored macOS output (case-insensitive volume, subfolders flattened by the
  runner) cannot show our names. Unit tests cover them.

## Follow-ups for the implementing package

- `ImageNames.fromDeclared` (flat name), the clash step in `UmlRenderer`, the CLI's write map in `Main`, and the
  `RenderResult`/`RenderedImage` javadoc (names are unique ignoring case).
- Tests: `ImageNamesTest`, `ImageNameClashTest` (two 1420 tests invert), `MainTest`, `FeatureCaseTest` through the
  source cases, `ErrorSuiteTest` floors.
- User docs: [pages-and-file-names.md](../user/pages-and-file-names.md),
  [differences.md](../user/differences.md), and the `docs/features.md` SRC-12 row.
- The publisher keeps the first image of a name ignoring case. The library and CLI keep the last. That difference is
  unchanged and is raised at integration (D14).
