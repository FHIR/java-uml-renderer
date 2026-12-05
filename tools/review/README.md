# Review viewer

A single static page for manual review: official output on the left, ours on the right, one pair
at a time, with a copyable file reference and the diagram source underneath. Python 3, standard
library only; it reads stored output and never runs PlantUML.

```
python3 tools/review/build.py                     # features, publisher, corpus -> target/review/index.html
python3 tools/review/build.py --suite corpus      # one suite (repeatable)
python3 tools/review/build.py --list FILE         # only the files named in FILE (a sample)
python3 tools/review/build.py --out DIR           # output folder (index.html in it) or a file name ending in .html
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

## Filter: failing files and exceptions

The four selection buttons at the left of the toolbar (each shows its pair count) choose what the viewer steps
through; `◀`/`▶`, `←`/`→` and `Home`/`End` stay inside the selection, and the position (`3 / 140`) counts it. The
selection combines (AND) with the suite, type, show and find boxes.

| Button | Key | Shows |
|-|-|-|
| all | `a` | every pair |
| failing | `x` | pairs where any tier T0..T3 fails in the scorecard (an absent tier is not failing); a case with no SVG on either side (a scored error case) is one pair with no image, so it is here too |
| exceptions | `e` | pairs whose file is named in `testdata/corpus/baseline/exceptions.md` |
| both | `b` | failing or exceptions |

For each pair the badges show every tier (`T2 FAIL`, `T1 FAIL (exception)` when an exception covers that tier,
`T1 FAIL (partial exception)` when the entry carries the partial marker of decision 1368 and the tier still fails for another
cause) and a `failing: T1 T2` summary. In a file with several images, T1 to T3 are those of the image (the scorecard's
`perImage`), so a passing description image of a file whose sequence image fails is not marked failing. Below the badges, each
exception of the file is listed with its tier and reason. The viewer shows corpus T3 similarity in a badge
and reports raster failures and the affected sides in the notes.

The selection is part of the URL hash (`#ref=<encoded reference>&filter=<all|failing|exceptions|either>`; an older
`#<encoded reference>` still works) and is remembered in the browser, so a reload, bookmark or shared link returns to
the same pair in the same selection. A hash wins over the remembered value. To open the viewer with a filter, build it
and open the printed URL with the filter appended (macOS `open`; use `xdg-open` on Linux):

```
python3 tools/review/build.py
open "file://$PWD/target/review/index.html#filter=failing"
open "file://$PWD/target/review/index.html#filter=exceptions"
open "file://$PWD/target/review/index.html#filter=either"
open "file://$PWD/target/review/index.html#filter=all"
```

`open` may drop the `#...` part for a `file://` URL in some browsers; then open the page and press `x`, `e` or `b`
(or click the button) instead.

Exceptions come from `exceptions.md` by one small function, `parse_exceptions()` in `build.py`. An entry is a line
starting `- ` plus its indented continuation lines. It reads `- \`repo/path\` — reason` (the whole file, every tier)
and `- \`repo/path\` — T1: cause — decision 13xx` (`T1, T2:` or `T1/T2:` for several tiers). A file with several entries
shows all of them; an entry that starts with prose and names files in backticks applies to each of those files.
Only corpus files can carry exceptions, and only entries naming the full `repo/path` match (`merge_scorecards.py` rejects
a file-level path that is not in the manifest, so abbreviated paths no longer occur; decision 1368).

## Sample view

`--list FILE` builds a viewer holding only the files in `FILE`: one reference per line, `#` comment lines and blank
lines ignored. A reference is a repo-relative source path (`testdata/features/class/CLS-06-modifiers/case.puml`,
`testdata/corpus/src/<repo>/<path>`), a corpus id (`<repo>/<path>`), or either followed by `#<image name>` to pick one
image. The pairs appear in the list's order; an entry that matches nothing is reported on stderr. The filter and all
keys work inside the sample, and the header shows the list's name.

```
python3 tools/review/build.py --list scratch/0412-01/sample.txt --out target/review/sample.html
open "file://$PWD/target/review/sample.html#filter=failing"
```

## Gate review samples (`make_sample.py`)

`testdata/corpus/baseline/review/` holds the committed review lists of the gates (decision 1366): the M3 sample
(30 class, 15 object), the M4 sample (30 survey-type component, all state), every exception once, and the failing
files of M1 (sequence) and M2 (mindmap, activity, JSON, YAML, WBS) per tier, plus a Markdown summary of the M1/M2
causes. The gate samples use `scorecard.json`, `manifest.csv` and `exceptions.md` (seed `1366`, stratified by result
and spread over repositories). The direction list also uses the local corpus scorecards, so run the corpus suites
before regenerating or checking the lists. The baseline review README gives the selection rules and commands. Families are read per
image. With `--out` it removes only `.txt` files whose first line is its own header (files it wrote), never another file.

```sh
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify
python3 tools/review/make_sample.py            # rewrite the lists
python3 tools/review/make_sample.py --check    # exit 1 if a committed list is out of date
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m3-sample.txt --out target/review/m3-sample.html
open "file://$PWD/target/review/m3-sample.html"
```

## Owner review of direction and width fitting

Build both pages from the same corpus run. The list comment selects the review annotations, and each SVG pair
comes from the suite that wrote its diagnostics.

```sh
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/direction.txt --out target/review/direction.html
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/scale.txt --out target/review/scale.html
open "file://$PWD/target/review/direction.html"
open "file://$PWD/target/review/scale.html"
```

On Linux, use `xdg-open`. The direction page shows the scored and opposite axes, both T2 and same-rank results,
and the source declaration or the link geometry used for inference. The scale page shows the fit form, canvas,
viewBox, font sizes, I10 units and their basis, and the first T1 and T2 differences. Both pages use the tier and
exception badges and the exception reasons described above.

The optional case `review` field in `org.hl7.fhir.uml.conformance/target/conformance/scorecard-corpus*.json`
maps image names to diagnostics. Baseline approval omits this field. Decision 1375 records the measurements
and the per-file scale diagnoses.

## Tests

```
cd tools/review && python3 -m unittest
```

Covers the exception parser, the filter modes (also run against the viewer's JavaScript when `node` is installed),
the list matching, the sample selection of `make_sample.py`, and the direction and scale annotations (synthetic data).
It reads no corpus data and never
runs PlantUML.
