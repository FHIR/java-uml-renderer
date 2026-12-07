# 1440 Portable image names, issue codes, and paths relative to the start folder

Date: 2026-12-07. Owner request, from item 2 of a first-pass external review. Changes the image-name rule of
[spec/image-names.md](../spec/image-names.md) 8.1 step 6 (decided by decision 1427) and adds to the public API.

## Context

The reviewer asked for three things:

- Diagnostics should name files relative to the starting path, not as full paths, so that CI logs don't show the
  build machine's layout.
- Image names come from `@startuml` names, so they should be checked to be safe on every platform. Invalid characters
  (`:`, which Windows refuses, and NUL, which no platform allows) should become `_`, and the length limit still has to
  hold.
- "Generated more than once" should be something the IG publisher can flag as a QA error.

Before this change the library replaced only control characters. `UseCase 1: ePRO` stayed as it was because corpus IG
pages include that image by name (8.1, "No other character is replaced"). The CLI refused to write names its host
could not store, and Windows device names on every host. Nothing checked the length.

## Decision

1. **Portable names (`ImageNames.portable`).** The flat name (8.1 steps 1 to 5 and 7, unchanged) and the source stem
   are made portable:
   - every control character (U+0000 to U+001F, U+007F), each of `< > : " / \ | ? *`, and an unpaired surrogate
     becomes `_`;
   - a name whose part before the first dot, without trailing spaces, is a Windows device name (`CON`, `PRN`, `AUX`,
     `NUL`, `COM0`-`COM9`, `LPT0`-`LPT9` with superscript digits too, `CONIN$`, `CONOUT$`; ASCII case ignored) gets a
     `_` after that part: `con` gives `con_.svg`.

   Letters in every script, spaces, dots and the other marks are kept. A changed name gets a warning with the code
   `IMAGE_NAME_CHANGED` at the block's opening line, naming the name as declared and as written. A changed source
   stem gets the warning once per source, at line 0.

   **Consequence for IGs.** An image whose declared name holds such a character now has another file name:
   `@startuml "UseCase 1: ePRO Collection"` writes `UseCase 1_ ePRO Collection.svg`. A page that includes the old name
   has to change. The warning says what the new name is. Four of the pinned corpus files declare a name with `:`
   (all `UseCase N: ...`); none declares a device name or another forbidden character.
   PlantUML on Windows cannot write these names at all.
2. **Length.** A file name longer than 255 bytes in UTF-8 (`ImageNames.MAX_FILE_NAME_BYTES`) is an error with the code
   `IMAGE_NAME_TOO_LONG` at the block's opening line, and the block has no image. 255 bytes is the limit of ext4 and
   most Linux file systems. NTFS and APFS count 255 UTF-16 units, which a 255-byte UTF-8 name never exceeds. Every page
   name is checked (`_NNN` makes a later page longer). The name is not shortened: a shortened name could clash, and
   the author has to choose a name anyway.
3. **Issue codes.** `Issue` gains a component `code` (`Issue.Code`). The 4-argument constructor and the
   `error`/`warning` factories keep the code `GENERAL`, so existing callers compile. The codes:

   | Code | When |
   |-|-|
   | `GENERAL` | Everything without a more specific code |
   | `IMAGE_NAME_REUSED` | An image generated more than once: a later block has the same name key and replaces the earlier image (a warning, 8.3). The publisher can report it as a QA error |
   | `IMAGE_NAME_CHANGED` | Item 1 |
   | `IMAGE_NAME_TOO_LONG` | Item 2 |
   | `TIME_BUDGET_EXCEEDED` | Every time budget error, `The layout time budget was exceeded` and `The macros ran for longer than the time budget of ...` (decision 1441) |
   | `TOTAL_TIME_BUDGET_EXCEEDED` | The caller's total budget ran out (decision 1441) |
   | `INTERNAL_ERROR` | An unexpected failure, every message that starts with `Internal error` (any case) |

   The message is for people and may be reworded; the code is the stable contract. The renderer sets the time-budget
   and internal-error codes in one place, after the render, by message (`UmlRenderer.coded`). The budget errors also
   come from one factory (`Issue.budgetExceeded`), so callers of the family renderers in tests see the code too. A
   caller should treat a code it does not know as `GENERAL`. Codes for limits and syntax errors can be added later.
4. **Relative paths in the CLI (`RelativePaths`).** Every line the CLI prints to standard error is rewritten: the
   start folder's absolute, normalised name followed by a separator is removed, and the folder's own name becomes `.`.
   This covers paths the CLI builds and paths inside exception messages, such as the `ManagedFileAccess` refusal that
   names an absolute path. A name that only starts like the folder (`/work2` for `/work`), one that only ends like it
   (`/data/work` for `/work`) and a path that leaves it (`/work/../x`) are kept. Paths outside the
   start folder are printed as they are: rewriting them with `..` would only show the layout another way. The rewrite
   only compares names and never touches the file system (`ManagedFilesTest`'s scan stays as it was). A start folder
   that is a file-system root rewrites nothing. The library itself names files only as the caller named them: the
   source name, and include names the resolver returns.

## What did not change

- The CLI's own name check (decision 1432) stays as a second line of defence. With the library's names it no longer
  fires for a device name or a `:`.
- The name key, the clash rules and the numbering (8.2, 8.3) are unchanged; they apply to the portable names.

## Tests

- `ImageNamesTest`: each forbidden character, control characters, surrogates, device names, the stem, the byte limit;
  the expectations for `C:x`, `/C:/x`, `con` and `UseCase 1: ePRO` changed.
- `ExternalReviewTest` (core): the codes for a reused, a changed and a too-long name; one warning for a changed stem;
  the budget and internal-error codes.
- `ImageNameClashTest`, the budget tests and `SRC-02-folder-names/expected.txt`: the new codes and names.
- `ExternalReviewCliTest`: the rewrite rules and absolute arguments under the start folder. `MainTest`: a device name
  is now renamed with a warning.
- Conformance: `CaseComparator` compares our names with the oracle's names made portable, so T0 does not fail on the
  rename; the scorecard keeps the oracle's names. A numbered oracle name whose base changes (`con_001`) keeps its
  number after the portable base (`con__001`), as the renderer numbers; two oracle names with one portable name fail
  T0 (`PortableNameTest`).
