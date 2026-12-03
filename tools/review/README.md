# Review viewer

A single static page for manual review: official output on the left, ours on the right, one pair
at a time, with a copyable file reference and the diagram source underneath. Python 3, standard
library only; it reads stored output and never runs PlantUML.

```
python3 tools/review/build.py                     # features, publisher, corpus -> target/review/index.html
python3 tools/review/build.py --suite corpus      # one suite (repeatable)
```

Open the printed `file://` URL. Corpus "ours" output comes from the newest
`org.hl7.fhir.uml.conformance/target/conformance/ours-*corpus*/` folder holding the file, so run the
corpus suites first (`UML_CORPUS_DIR=... ./mvnw verify`). Tier badges come from the target
scorecards, falling back to `testdata/corpus/baseline/scorecard.json`.

Keys: `←`/`→` (or `k`/`j`) move, `Home`/`End`, `c` copies the reference, `f` toggles fit-to-panel
(off = actual size, the two panels scroll together), `/` focuses the search box. The current pair is
kept in the URL hash, so reloading or bookmarking returns to it.

The reference has the form `<repo-relative source>#<image name>`, for example
`testdata/features/class/CLS-06-modifiers/case.puml#a-static.svg`.
