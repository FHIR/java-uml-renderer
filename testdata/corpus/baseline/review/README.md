# Gate and owner review lists

Reference lists for the owners' gate reviews (decision 1366) and the direction and width-fit reviews (decisions 1370 and 1375). They hold **file references only**, never corpus content or oracle output. Each `.txt` is a sample list
for the review viewer (`tools/review/build.py --list`): one reference per line, `testdata/corpus/src/<repo>/<path>`, with a `#`
comment line above it giving the file's tier result and exception.

| List | Gate | Contents |
|-|-|-|
| `m3-sample.txt` | M3 | 30 class and 15 object files (stratified, see below) |
| `m4-sample.txt` | M4 | 30 component files (survey type `component`, pool 206) and all 15 state files |
| `exceptions.txt` | all | every file with an exception in `../exceptions.md`, once each: 89 scored files with per-tier entries (40 graph T2, one of them also T1 `%date`, a partial exception; 49 T1 for the drawn warning banners in our own words, decision 1434) and the Salt file the oracle renders and we do not (90 files) |
| `m1-failing-t1.txt` | M1 | the sequence files failing T1 (33, all with the T1 banner exception of decision 1434) |
| `m1-failing-t3.txt` | M1 | the sequence files failing T3 (116) |
| `m2-failing-t1.txt` | M2 | the activity files failing T1 (11, all with the T1 banner exception of decision 1434) |
| `m2-failing-t2.txt` | M2 | the JSON file failing T2 (`HL7/fhir-pacio-adi` `structure`; no activity file fails T2) |
| `m2-failing-t3.txt` | M2 | the 3 activity files and 1 JSON file failing T3 (mindmap, WBS and YAML pass every tier) |
| `direction.txt` | owner | graph files with an axis-sensitive T2 result or a same-rank failure |
| `scale.txt` | owner | the width-fit T1 failures of the owners' seven that still fail (three after decision 1389), including the SDHR file with a partial clock exception |
| `m1-m2-summary.md` | M1, M2 | the failing files of M1 and M2 with their known causes, for the owner |

Regenerate the `.txt` files after a scorecard, exception or manifest change. The direction list uses the graph
diagnostics from the local corpus run.

```sh
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify
python3 tools/review/make_sample.py            # rewrite the lists
python3 tools/review/make_sample.py --check    # exit 1 if a list is out of date
cd tools/review && python3 -m unittest         # tests (synthetic data)
```

## Selection rule of the M3 and M4 samples

Deterministic, from `scorecard.json`, `manifest.csv` and `exceptions.md`, seed `1366` (the docstring of `make_sample.py` is the
reference):

- **Pools.** class: scorecard type `CLASS` with survey type `class` (354 files); object: `CLASS` with survey type `object` (79);
  component: scorecard type `DESCRIPTION` with survey type `component` (206, decision 1368; plan section 8 asks for 30 component
  diagrams); state: `STATE` (15, all taken). The type is that of a graph image of the file (families are read per image). The 51
  files the oracle draws as class diagrams but the survey types as component, sequence or use case, and the description files of
  other survey types (use case, deployment), are in no pool.
- **Strata.** Failing (any tier fails, accepted exceptions included) gets `min(failing, ceil(N / 3))` places, passing the rest.
- **Order.** The failing stratum alternates between files with an exception and failing files without one. Inside each part, files
  are dealt round-robin over repositories in an order fixed by `sha256(seed + name)`, so the sample spreads over repositories.

## Opening a list in the viewer

Run the corpus suites first (`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`) so that our output exists. Then (macOS `open`,
`xdg-open` on Linux; if the browser drops the `#filter=...` part, press `x`, `e` or `b` in the page):

```
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m3-sample.txt --out target/review/m3-sample.html
open "file://$PWD/target/review/m3-sample.html"
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m4-sample.txt --out target/review/m4-sample.html
open "file://$PWD/target/review/m4-sample.html"
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/exceptions.txt --out target/review/exceptions.html
open "file://$PWD/target/review/exceptions.html#filter=exceptions"
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m2-failing-t2.txt --out target/review/m2-failing-t2.html
open "file://$PWD/target/review/m2-failing-t2.html#filter=failing"
```

The whole corpus with the exception filter: `python3 tools/review/build.py`, then
`open "file://$PWD/target/review/index.html#filter=exceptions"` (or `failing`, `either`).


## Opening the direction and scale reviews

```sh
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/direction.txt --out target/review/direction.html
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/scale.txt --out target/review/scale.html
open "file://$PWD/target/review/direction.html"
open "file://$PWD/target/review/scale.html"
```

Use `xdg-open` on Linux. The direction list aggregates T2 over each file's graph images. It includes files that
change when every graph image uses its opposite axis, files that change when undeclared images default to TB, and
files with a same-rank violation under the scored axis. The scale list follows those of the seven T1 failures named by the owners that still fail.
Both pages show the corresponding SVGs and the current tier and exception status. See [decision 1375](../../../../docs/decisions/1375-direction-and-scale-review-pages.md)
for the comparison results and the scale diagnoses.


The lists `m1-failing-t2.txt` (sequence T2) and `m2-failing-t1.txt` are not generated: no sequence image fails T2 and no M2 file
fails T1 (the generator drops an empty list). The T3 lists came back once T3 was measured on every corpus image (Batik on the
conformance classpath): a file failing T3 is also in the failing stratum of the M3 and M4 samples, which changed their selection.
