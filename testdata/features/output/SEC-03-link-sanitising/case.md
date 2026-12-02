# SEC-03 Link sanitising

Hand-written expectations, no oracle output (see OUT-01 `case.md`); the oracle's own behaviour for
`javascript:` links is not needed, the rule is ours (plan section 6.7).

Allow-list: `http`, `https`, `mailto`, relative references and fragments. Everything else is written
without the anchor: the link text and shapes stay, only the `a` wrapper is dropped, and the writer
reports a warning (`expected/warnings.txt`, one line per refused link, control characters shown as `?`).
Refused here: `javascript:` (also with a leading space, mixed case, and with a tab inside the scheme, which
browsers ignore), `data:`, `vbscript:`, `file:`, protocol-relative `//host/...` (it would follow the
page's scheme, including `file:`), and `ftp:`. The case source lists the targets as an author would write
them; the tab and leading-space variants cannot be typed on one source line, so the unit test builds the
display list directly.
