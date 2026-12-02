# OUT-01 SVG 1.1 output, UTF-8, no embedded source or metadata

Written by WP-1.5 without oracle access (implementation sessions never run the oracle), so there is no
`official/` folder and the conformance suite does not pick this case up. `expected/a.svg` is hand-written
from `docs/spec/oracle-svg-structure.md` and `docs/spec/defaults.md`; the unit test
`OutputCasesTest` builds the display list directly (the parser and layout do not exist yet) and compares
byte for byte.

What to look at: the file starts with `<svg`; no XML declaration, DOCTYPE, comment, processing
instruction or copy of the source; non-ASCII text is written as UTF-8 bytes, not as entities. Unlike the
reference output the writer omits the `<?plantuml ...?>` instruction on purpose.
