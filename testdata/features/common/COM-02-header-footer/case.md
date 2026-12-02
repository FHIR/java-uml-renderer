# COM-02: header and footer

Hand-written case (not copied from PlantUML documentation). `CommonCasesTest` splits `case.puml` into
its diagrams (by `@startuml NAME`), runs the common-command parser and the furniture composer on each
and compares with `expected.properties` (keys are `NAME.KEY`). The expectations were computed by hand
from `docs/spec/defaults.md` section 5 and decision 0013, using the test measurer (character width =
0.5 x font size, line height 1.2 x font size, ascent 0.8 x font size) and an empty 100 x 80 body (natural
size 99.5 x 79.5) so every number can be checked on paper. The same formulas are validated against the
stored official output of `testdata/features/defaults/DEF-08-furniture` and `DEF-19` (h) in
`OracleFurnitureTest`.

**Official output is pending a spec session**: no `official/` folder exists because implementation
sessions never run the oracle.
