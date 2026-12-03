# SEC-03 Link sanitising

Hand-written expectations, no oracle output (see OUT-01 `case.md`); the oracle's own behaviour for
`javascript:` links is not needed for the allow-list; the anchor form was aligned with it afterwards.

Allow-list: `http`, `https`, `mailto`, relative references and fragments. Everything else keeps its
anchor with `href=""` and the original target as the title (the oracle's own form, SEQ-38/n, decision 0090),
and the writer reports a warning (`expected/warnings.txt`, one line per refused link, control characters shown as `?`).
Refused here: `javascript:` (also with a leading space, mixed case, and with a tab inside the scheme, which
browsers ignore), `data:`, `vbscript:`, `file:`, protocol-relative `//host/...` (it would follow the
page's scheme, including `file:`), and `ftp:`. The case source lists the targets as an author would write
them; the tab and leading-space variants cannot be typed on one source line, so the unit test builds the
display list directly.
