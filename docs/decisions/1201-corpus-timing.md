# 1201 Corpus timing (WP-7.1)

Date: 2026-12-02. No oracle was run; only the stored `oracle.json` files were read.

`CorpusTimingTest` (core test scope, opt-in) renders every corpus source twice through `UmlRenderer.render` with the
default limits, one thread, and reports total, p50, p95 and max per file for the files drawn without an error, the
five slowest, and the oracle's total over the same files. The first pass also runs the safety invariants of decision
1200 on every real output. Run:

```sh
UML_CORPUS_DIR=/path/to/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.core -Dtest=CorpusTimingTest -Dtiming.corpus=true
```

The report goes to the console and `target/fuzz/timing.txt`. It fails on a safety violation or a file over the layout
budget (30 s by default).

`oracle.json` records `seconds` per file: the wall time of the oracle's run of that file. It includes starting the
oracle process, so it is not comparable to an in-process call; the plan's acceptance ("no slower than the oracle
overall") is met by a very wide margin and the figures say so without pretending to be a benchmark.

Result of 2026-12-02 on the development machine (macOS, JDK 21, 2,027 corpus sources, 1,065 drawn without error, 903 of
them with an oracle time):

| | total | p50 | p95 | max |
|-|-|-|-|-|
| ours, first pass (includes JIT warm-up) | 1.0 s | 0.3 ms | 1.4 ms | 467 ms |
| ours, second pass | 0.3 s | 0.2 ms | 0.6 ms | 3.8 ms |
| oracle, same files | 862.5 s | mean 955 ms | | |

No file is near the layout budget; none exceeds a tenth of it on the warm pass. The 467 ms maximum of the first pass is
one activity diagram paying for class loading and font initialisation. Coverage will grow as families are drawn:
rerun when each lands, since the class and description families are the heavy ones for layout.
