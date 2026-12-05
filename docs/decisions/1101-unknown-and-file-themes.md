# 1101: Unknown theme names and `!theme x from <dir>` (WP-5.1, PRE-10)

Status: accepted. Evidence: `testdata/features/themes/THM-07` (`filetheme`, `unknown`), the five IHE RO corpus files,
decision 0006, `docs/spec/themes.md` sections 2.5 and 7.

- A `!theme` line that names no built-in theme (`plain`, `spacelab`, `toy`, `vibrant`, case-insensitive) is an **error at
  that line**: `Theme '<name>' is unavailable`; the diagram gets no image, other diagrams of the file render.
- The `from` form is **always** that error, with the directory: `Theme '<name>' cannot be loaded from <dir>`, also when the name
  is built in. The library leaves the file unread. The outcome and the line match the oracle in the publisher's
  sandbox profile. Rendering the style blocks of a theme file stays out of scope until the sandbox is
  lifted (style-blocks.md).
- The check is **family independent**: `UmlRenderer.renderBlock` scans the preprocessed lines for `!theme` before it
  hands the block to any engine, so sequence, activity, mindmap, data, class, state and the engines still to come all
  behave the same. The first offending line is reported. The line is the author's file line (a line in an included file
  is reported against the diagram, as other issues are).
- A quoted name (`!theme "plain"`) is read without the quotes. Names are matched case-insensitively (the old `plain`
  handling did); the oracle's case rule is not measured.
- A bare `!theme` with no name is ignored.
