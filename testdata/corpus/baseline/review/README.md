# Gate review lists

Reference lists for the owners' gate reviews (plan section 8, gates M1 to M4; plan section 5, T3: a stratified sample and every
exception), decision 1366. They hold **file references only**, never corpus content or oracle output. Each `.txt` is a sample list
for the review viewer (`tools/review/build.py --list`): one reference per line, `testdata/corpus/src/<repo>/<path>`, with a `#`
comment line above it giving the file's tier result and exception.

| List | Gate | Contents |
|-|-|-|
| `m3-sample.txt` | M3 | 30 class and 15 object files (stratified, see below) |
| `m4-sample.txt` | M4 | 30 description-family files (component, use case, deployment; any survey type) and all 15 state files |
| `exceptions.txt` | all | every scored file with a per-tier exception in `../exceptions.md` (43 graph T2, 1 T1 `%date`; 44 files) |
| `m1-failing-t2.txt` | M1 | the 18 sequence files failing T2 (no sequence file fails T0, T1 or T3) |
| `m2-failing-t1.txt` | M2 | the 1 activity file failing T1 |
| `m2-failing-t2.txt` | M2 | the 17 activity files and 1 JSON file failing T2 (mindmap, WBS and YAML pass every tier) |
| `m1-m2-summary.md` | M1, M2 | the failing files of M1 and M2 with their known causes, for the owner |

The `.txt` files are generated; do not edit them by hand. After the scorecard, `exceptions.md` or the manifest change:

```
python3 tools/review/make_sample.py            # rewrite the lists
python3 tools/review/make_sample.py --check    # exit 1 if a list is out of date
cd tools/review && python3 -m unittest         # tests (synthetic data)
```

## Selection rule of the M3 and M4 samples

Deterministic, from `scorecard.json`, `manifest.csv` and `exceptions.md`, seed `1366` (the docstring of `make_sample.py` is the
reference):

- **Pools.** class: scorecard type `CLASS` with survey type `class` (354 files); object: `CLASS` with survey type `object` (79);
  component: scorecard type `DESCRIPTION`, every survey type of that family (248); state: `STATE` (15, all taken). The 51 files the
  oracle draws as class diagrams but the survey types as component, sequence or use case are in no pool.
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
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m1-failing-t2.txt --out target/review/m1-failing-t2.html
open "file://$PWD/target/review/m1-failing-t2.html#filter=failing"
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m2-failing-t1.txt --out target/review/m2-failing-t1.html
open "file://$PWD/target/review/m2-failing-t1.html#filter=failing"
python3 tools/review/build.py --suite corpus --list testdata/corpus/baseline/review/m2-failing-t2.txt --out target/review/m2-failing-t2.html
open "file://$PWD/target/review/m2-failing-t2.html#filter=failing"
```

The whole corpus with the exception filter: `python3 tools/review/build.py`, then
`open "file://$PWD/target/review/index.html#filter=exceptions"` (or `failing`, `either`).
