# AGENTS.md

Canonical, machine-readable conventions for automated agents working in
**java-uml-renderer**. This file is the single source of truth that the
`.github/skills/dev-*` skills read before naming any build, test, or lint
command.

**Precedence.** This file is authoritative for commands, conventions, and
invariants an agent must follow. [`docs/plan.md`](docs/plan.md) is
authoritative for rationale, architecture, test-data layout, and work
packages; [`docs/features.md`](docs/features.md) and
[`docs/roadmap.md`](docs/roadmap.md) for scope and order. If this file
contradicts the repository itself, the repository wins — fix this file.

---

## What this repository is

A clean-room Java library that renders the PlantUML diagrams FHIR
implementation guides actually use, to SVG, so that `fhir-ig-publisher`
and `org.hl7.fhir.core` can drop their PlantUML dependency. The framing
fact: **this is a clean-room re-implementation** — PlantUML's observable
output (the "oracle") is the target, but its source code is forbidden
input (see [Architectural invariants](#architectural-invariants)). Scope is
set by corpus evidence: features nobody uses are not built.

Status (2026-12-09): M0–M4 implemented (gate reviews deferred by the owners,
D16); M5 at the plan §5 release bar except the owners' visual review of a
stratified sample (D15). The M7 hardening round and the pass on the owners'
answers to it (decision 1414, records 1415 to 1425; items 9, 10, 15 and 16
needed no work) are implemented. The Linux and Windows corpus runs (WP-7.3) and the WP-7.4 cross-host gate passed at `1236d074` on GitHub
runners against the macOS reference, and their per-host baselines are committed (decisions 1436, 1437).
Version 0.0.1, an experimental release, was published on 2026-12-09 as the GitHub
release `v0.0.1` (decision 1444). What remains is owner-blocked: the owners' clean-room
analysis of the hand-over package (WP-7.5, `docs/handover/`) and the 1.0 release (WP-7.7). Integration into
`org.hl7.fhir.core` / `fhir-ig-publisher` is **out of scope** here until the
owners socialise a complete pass (D14). See
`docs/decisions/1426-owner-answers-pass-summary.md` (the pass, and every
owner item still open), `docs/decisions/1409-m7-hardening-round-status.md`,
`docs/decisions/1300-standard-library-icons-and-scope.md` and
`docs/roadmap.md`.

---

## Repository layout

| Path | Contents |
|-|-|
| `docs/plan.md`, `docs/features.md`, `docs/roadmap.md` | Plan, feature grid with evidence, milestones and gates |
| `docs/plantuml-feature-inventory.md` | Documented PlantUML features against this renderer's status, gap candidates, decided exclusions and documentation discrepancies (2026-12-09, from docs, code and CLI probes; no oracle run) |
| `docs/survey/` | Usage survey of PlantUML in FHIR IG repositories |
| `docs/spec/` | Behaviour specs, one per area, written in the spec step |
| `docs/decisions/` | One short record per design decision |
| `docs/user/` | User documentation: supported syntax, known differences, how to report a problem (WP-7.6, decision 1401) |
| `docs/handover/` | Hand-over package for the owners' clean-room analysis: disclosures, code map, traceability, licences (WP-7.5, decision 1407) |
| `testdata/features/`, `testdata/publisher/` | Feature and publisher cases: `case.puml`, the committed oracle output in `official/` (SVGs and `oracle.json`) and, for each `official/` folder with images, its committed font-metrics sidecar `font-metrics.json` (the JDK's width, line height and ascent per stored text run, measured on the macOS reference host; decision 1433) |
| `testdata/corpus/manifest.csv` | Pinned corpus file list (checked in) |
| `testdata/corpus/baseline/` | `scorecard.json` (committed ratchet baseline, with the platform it was approved on, decision 1421), `exceptions.md` (oracle-ok files not scored, accepted losses, per-tier accepted failures) and `review/` (gate and owner review lists for the viewer, references only; decisions 1366 and 1375) |
| `testdata/corpus/src/`, `testdata/corpus/official/` | Fetched corpus files and oracle output, with the runner's `font-metrics.json` sidecars beside it (decision 1433) — **git-ignored** |
| `tools/corpus/` | `fetch.py`, `build_manifest.py`, `merge_scorecards.py` (tests: `python3 tools/corpus/test_merge_scorecards.py`), `compare_hosts.py` (tests: `python3 tools/corpus/test_compare_hosts.py`), `corpus_common.py` (Python 3, stdlib only); `host-runs/`: `run-host.sh` (macOS reference, Linux), `run-host.ps1` (Windows) and `compare.sh`, the owners' cross-host corpus runs from a clone, results in `scratch/1206-99` by default (decision 1435); the Linux and Windows runs also run on GitHub runners, `.github/workflows/corpus-host-runs.yml`, on a push to the branch `corpus-host-runs` (decision 1436) |
| `tools/java-test-support/` | Shared Java test support compiled into `core` and `conformance` from their POMs (not a module): `HostIdentity` (the corpus host id and platform block, moved here from conformance), the `FontEvidence` JUnit extension that logs `FONT-EVIDENCE ` lines when a font-dependent test fails (decision 1419) and its auto-detection resources; the font-metrics sidecar reader and verdict (`FontMetricsSidecar`), the probe the oracle runner measures with (`FontMetricsProbe`), the shared SVG text-run reading (`SvgTextRuns`) and a test fixture (decision 1433) |
| `tools/oracle/` | Oracle runner script and the font-metrics sidecar writer `font_metrics.py` (decision 1433; `run <target> --font-metrics-only` writes sidecars for stored output without running PlantUML, and needs `./mvnw -q -pl org.hl7.fhir.uml.core test-compile` first), outside the Maven reactor (process tests: `python3 tools/oracle/test_oracle_common.py`; sidecar tests: `python3 tools/oracle/test_font_metrics.py`) |
| `tools/ci/` | `check_surefire.py`, the CI test gate (`--informational-failures` reports test failures and errors as warnings, decision 1439): fails when a module's Surefire XML reports or its Surefire results in the Maven log (the line after each execution's `Results:`) record a failure or error (without `--informational-failures`), and in either mode when a module with tests has no report or no result, when the two disagree, when a report lists more failing test cases than its header counts, or on a fork timeout or crash; trusts the log only with test output redirected to files (decision 1429; Python 3, stdlib only; tests: `python3 tools/ci/test_check_surefire.py`) |
| `tools/review/` | `build.py` (static side-by-side review viewer, `--list` samples, failing/exception filter) and `make_sample.py` (regenerates `testdata/corpus/baseline/review/`); tests: `cd tools/review && python3 -m unittest` |
| `tools/stdlib/` | Rerunnable generators for bundled third-party icon/library resources from pinned upstream checkouts, plus `lock/*.lock.json` (decision 1300). OpenIconic: `python3 tools/stdlib/gen_openiconic.py`, ArchiMate sprites: `python3 tools/stdlib/gen_archimate_sprites.py`, ArchiMate library `.puml` files: `python3 tools/stdlib/gen_archimate_puml.py` (`--check` is read-only; all read the pinned commit's blobs); see its `README.md`. Built-in font metrics: `python3 tools/stdlib/gen_fontmetrics.py --dejavu-archive A --liberation-archive B` (two local pinned release archives, never downloaded by the tool; decisions 1395, 1396). Material icons: `python3 tools/stdlib/gen_material.py` (two pinned checkouts, `../MaterialDesign-SVG` at tag `v2.1.19` and `../material-design-icons`, two lock files; decisions 1348, 1349, 1355) |
| `README.md`, `CHANGELOG.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `LICENSE` | Standard repository documents; add user-visible changes under `[Unreleased]` in `CHANGELOG.md` |
| `THIRD-PARTY-NOTICES.md` | Attribution for every bundled third-party work; update in the same change that bundles one |
| `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, `etc/` | Parent POM, Maven wrapper, licence-header template |
| `org.hl7.fhir.uml.core/`, `.cli/`, `.conformance/` | Library (no file, network or process API, checked by `NoFileOrNetworkAccessTest`), CLI (options for built-in font metrics, every `Limits` setting and a fixed clock, decision 1423; every file access through the `ManagedFileAccess` stand-in in `org.hl7.fhir.utilities.filesystem`, decision 1438), conformance tooling (see plan §6.1) |
| `.github/workflows/ci.yml` | CI on push and PR (Temurin 17): `./mvnw verify -Dmaven.test.failure.ignore=true -Dmaven.test.redirectTestOutputToFile=true` (log teed to `maven.log`, test output in `target/surefire-reports/*-output.txt`) so every module runs its tests, prints every `FONT-EVIDENCE ` line from the test output files into the job log, uploads `maven.log` and each module's `target/surefire-reports/` and `target/font-evidence/` as the `test-evidence-attempt-<n>` artifact, then gates with `tools/ci/check_surefire.py --informational-failures` (decision 1429; test failures are warnings on Linux until the cross-platform work, decision 1439). Actions are pinned to commit SHAs; `.github/dependabot.yml` proposes updates |
| `.github/workflows/release.yml` | On a published GitHub release tagged `v<version>`: sets the Maven version from the tag, builds with `-Prelease` (core sources and javadoc jars, standalone CLI jar), runs the CI test gate and uploads the jars and `SHA256SUMS` to the release; run by hand it is a dry run that keeps them as a workflow artifact. How to release: `docs/releasing.md` (decision 1444) |
| `scratch/` | Local `dev-*` slots and probe work — ignored via `.gitignore` |

Ignored by `.gitignore`: `target/`, `__pycache__/`, `.DS_Store`,
`testdata/corpus/src/`, `testdata/corpus/official/`, `scratch/`. The `dev-*`
skills and agents are ignored locally via `.git/info/exclude`.

---

## Toolchain pins

- **Java 17** is the target release (plan §1; both consumer projects are
  Java 17). Pinned in the parent `pom.xml` (`maven.compiler.release=17`);
  the enforcer requires Java 17+. The development machine currently has JDK 21 on the
  path, which can compile for release 17.
- **No runtime dependencies beyond the JDK** for the shipped library.
- **Maven via wrapper** (`./mvnw`) — Maven is not assumed installed (and is
  not on this machine's path). The wrapper pins Maven 3.9.11 (downloaded from Maven
  Central on first use into `~/.m2/wrapper`).
- **Python 3** (stdlib only) for `tools/corpus/` and `tools/stdlib/`. Not pinned.
- **Oracle**: the `plantuml` command on the path, version **1.2026.1 or
  later** (decision D11). Used only by spec work and the oracle runner.
- **`gh` CLI** is needed only for `build_manifest.py --licenses`.

Warnings are not errors (no `-Werror`, no `failOnWarning`); revisit when
there is real code. Enforcer rules (Java 17+, Maven 3.9+, PlantUML ban,
duplicate/convergence checks) do fail the build.

### Read-only readiness

- Probes: `java -version`, `python3 --version`, `plantuml -version`
  (oracle work only), `./mvnw -v` once the wrapper exists. Do not install or
  upgrade any of these to discover requirements.
- Generated paths that matter: `testdata/corpus/src/` and
  `testdata/corpus/official/` are expensive to regenerate (network fetch /
  oracle runs). Never delete them without explicit approval;
  `fetch.py --check` verifies them read-only.
- Host: macOS development machine; oracle output depends on OS and installed
  fonts (recorded in each `oracle.json`).
- **Do not provision to discover requirements.** Check only prerequisites
  for the owned scope. Installation, pin-policy changes, elevation, and
  generated-path resets need applicable authorization. A reset also needs
  a resolved in-scope path, preservation decision, and explicit approval.
- **Separate environment recovery from code failure.** Record
  `readiness-blocked` and one bounded unblock action. Retry only after a
  changed prerequisite or new diagnostic evidence; recheck affected
  prerequisites, not unrelated tools. Never spend code-attempt budgets
  on unchanged environment failures.

---

## Build

```sh
./mvnw verify
```

Release files (decision 1444; the version comes from the release tag in CI, see `docs/releasing.md`):

```sh
./mvnw -Prelease -DskipTests -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.cli -am package
```

Scoped to a single module (add `-am` if it depends on another module):

```sh
./mvnw verify -pl org.hl7.fhir.uml.core
```

Modules: `org.hl7.fhir.uml.core` (library, no runtime deps),
`org.hl7.fhir.uml.cli`, `org.hl7.fhir.uml.conformance`.

The expected baseline is `BUILD SUCCESS` for all four reactor entries
(`java-uml-renderer`, `org.hl7.fhir.uml.core`, `org.hl7.fhir.uml.cli`,
`org.hl7.fhir.uml.conformance`). `./mvnw verify` passes all tests, prints no
`FONT-EVIDENCE ` line, and shows 1382 tests in `core`, 107 in `cli` and 183 in
`conformance`; the skipped ones are the corpus tests, and how many depends on
the corpus setup:

- **No corpus** (no `testdata/corpus/src/` and `official/`, `UML_CORPUS_DIR`
  unset): `core` 17 skipped, `conformance` 12 skipped.
- **Corpus in the checkout** (`testdata/corpus/src/` and `official/` present
  as real folders, not symbolic links; `UML_CORPUS_DIR` unset): `core` finds
  it and skips 1; `conformance` needs `UML_CORPUS_DIR` and still skips 12.
- **`UML_CORPUS_DIR` set**: `core` 1 skipped, `conformance` 1 skipped.

On a host without the corpus baseline host's OS, architecture and JDK font
families (any host but the macOS reference host), `core` skips one more test
(decision 1433).

Counts as of decisions 1440 to 1443 and their review fixes (`core`, `cli`, `conformance`, corpus in the checkout, 2026-12-07; the skip counts of
the other setups as measured for decision 1426 at `f0d703f3` and `abc5aad3`,
the extra off-host skip per decision 1433); they grow
with each work package. If you see anything
else, investigate before attributing it — it may be environmental or
pre-existing. Confirm against a clean checkout or `HEAD` before calling it
a regression.

---

## Test

JUnit 5 (Jupiter, via `junit-bom`) run by maven-surefire; tests live in
`src/test/java` of each module.

### Full suite (plan §7)

```sh
./mvnw verify                                                  # unit + feature + publisher suites
UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify              # adds the corpus runs (per-suite scorecards)
./mvnw verify -Dconformance.approve                            # rewrite feature-case ours/ snapshots after an intended change
python3 tools/corpus/merge_scorecards.py                       # after a corpus run: union, coverage, ratchet (baseline untouched; see below)
python3 tools/corpus/merge_scorecards.py --approve             # rewrite testdata/corpus/baseline/scorecard.json
python3 tools/corpus/merge_scorecards.py --approve-host        # on another host: write baseline/hosts/<host id>.json
python3 tools/corpus/compare_hosts.py DIR_A DIR_B              # two hosts' corpus results of one font metrics mode: T0/T1, T2/T3, bytes, verdict
```

There is **no `-Pcorpus` profile** in any pom (decision 1316). The corpus tests of each conformance suite run when
`UML_CORPUS_DIR` names a corpus directory (one holding `official/`, `src/`, `manifest.csv`); they write one
`target/conformance/scorecard-corpus*.json` per suite and fail on a floor or a regression of their own files.
The corpus scorecards record measured T3 similarity or a raster failure for each image using Batik on the
conformance test classpath. Image-free error cases have no T3 measurement.
Each corpus run also writes `target/conformance/digests-corpus*.json` (the SHA-256 of every SVG ours produces) and
records its host id; on another host than the committed baseline's, T0 and T1 must be identical and T2/T3 are ratcheted
(with the same T3 near-miss rules) only against `testdata/corpus/baseline/hosts/<host id>.json` (decision 1397). The
committed baseline carries the full platform of the macOS reference host (`oracle.host`, re-approved at `f0d703f3`), so
host ids decide; `--approve` and `--approve-host` refuse a run with incomplete platform information, and only a baseline
approved before decision 1397 is matched the legacy way, with a `BASELINE-WITHOUT-PLATFORM` note (decision 1421). The
T3 near-miss band is a fixed 0.001 below the stored score, or the threshold without one (decision 1428). The
built-in font metrics corpus report (`-Dconformance.builtInFontMetrics=true`, decision 1396) writes its scorecards and
digests to `target/conformance/built-in-font-metrics/` with `fontMetrics: builtin`; it is never ratcheted or approved
(`merge_scorecards.py --target` on that folder checks coverage only), and `compare_hosts.py` compares two runs of the same mode only (byte differences expected for `jdk`, none allowed for
`builtin`; between distinct hosts a builtin T1 difference is tolerated where our SVGs are byte-identical and T0 agrees, and T1 compares fit-scaled font sizes and dash patterns within one common fit ratio, decision 1437).
`merge_scorecards.py` unions those into the committed baseline, fails on a file in two suites, on an oracle-ok corpus
file in neither the scorecard nor `testdata/corpus/baseline/exceptions.md`, and on any tier drop, including T2 and T3 family-row regressions. Without an option
it never changes the committed baseline, but on a host other than the baseline's it writes a candidate per-host baseline,
`org.hl7.fhir.uml.conformance/target/conformance/host-baseline-<host id>.json` (under `--target` when given; not for a
built-in metrics run), for the owners to review; `--approve-host` writes it to `testdata/corpus/baseline/hosts/<host id>.json`.
The corpus must be
present first: `python3 tools/corpus/fetch.py`, then `tools/oracle/run corpus` (needs `plantuml`).

When a font-dependent test fails, the shared `FontEvidence` extension prints the measurements it saw next to the
expected ones on lines containing `FONT-EVIDENCE ` (search the Maven output of a local run for that string), and
writes a run file under `target/font-evidence/` of the failing module; a passing build prints none (decision 1419).
Where a font-metrics sidecar (`official/font-metrics.json`, decision 1433) bound to the stored SVG's digest has the
same text and font, the evidence adds the oracle host's reference measurements and a `fontClassification=` verdict
with its coverage (`font-difference`, `defect` only when every measurement used has a matching reference and no raster
tier failed, `inconclusive` or `stale-reference`); without one it reads as before. On a host whose fonts really differ,
every failure reads `font-difference` or `inconclusive` (a gap left for decision 1414 item 5). Assertions stay
unchanged on every host and are never skipped for a font difference. `CommittedFontMetricsSidecarTest` (core) fails
when a committed sidecar no longer matches its SVG, its `oracle.json` or the committed baseline host, or (on a host
with the baseline host's OS, architecture and font families; skipped elsewhere) this JDK's measurements; regenerate
with `tools/oracle/run features --font-metrics-only --force` and `... publisher --font-metrics-only --force` after
`./mvnw -q -pl org.hl7.fhir.uml.core test-compile` (after a `JdkTextMeasurer` change, re-approve the corpus baseline
first). The writer refuses a folder with a run whose font cannot be read, a `textLength` that is not a non-negative
number, or a width that disagrees with it (0.01 px; multi-line runs without their breaks, space-only runs per
character). The check covers only runs with a `textLength`: 18,615 of 36,310 committed runs (51.3%) have none. A
remeasure never replaces a valid `captured` sidecar without `--force`. Never run two oracle runner invocations on
the same output folder at once (no locking; the re-read before publishing protects only a capture it sees, and one
published after it can still be overwritten). Never hand-edit a sidecar.
Assertions are unchanged. CI runs `./mvnw verify -Dmaven.test.failure.ignore=true
-Dmaven.test.redirectTestOutputToFile=true`, so core's font-dependent failures on Linux no longer stop the reactor,
and test output goes to `target/surefire-reports/*-output.txt` instead of the Maven log; the "Show font evidence" step
prints every module's `FONT-EVIDENCE ` lines from those files into the job log (search the CI log for that string),
the Maven log, surefire reports and `target/font-evidence/` folders are uploaded as a workflow artifact, and
`tools/ci/check_surefire.py` gates the job (decision 1429). Until the cross-platform work (decision 1414 item 5), CI
passes `--informational-failures`: test failures and errors on the Linux runner are `::warning::` annotations and the
job stays green, while a build error, a missing or unreadable report, a missing result, a fork crash or a report that
disagrees with Maven's result still fails it (decision 1439). Making Linux pass and dropping that option is open work.

### Scoped — one module

```sh
./mvnw verify -pl org.hl7.fhir.uml.core
```

### Focused — one class or one test

```sh
./mvnw verify -Dtest=VersionTest -Dsurefire.failIfNoSpecifiedTests=false
./mvnw verify -pl org.hl7.fhir.uml.core -Dtest='VersionTest#versionIsExposed'
```

`-Dtest` takes a class name, a `Class#method` selector, or a glob. In a
multi-module run, modules with no match fail unless
`-Dsurefire.failIfNoSpecifiedTests=false` is set (or `-pl` picks the module).

### Corpus tooling (works today)

```sh
python3 tools/corpus/fetch.py                  # fetch everything not present
python3 tools/corpus/fetch.py --repo HL7/cdmh  # one repository
python3 tools/corpus/fetch.py --check          # verify on-disk files, no download
```

`build_manifest.py` moves every pin to the current branch head; run it only
when asked, and review the diff.

**Prefer the smallest command that covers the change.** Escalate to the full
suite only when the focused run indicates you need to.
Combine related selectors in one sanctioned runner. Validation receipts
record relevant-input identity (including uncommitted changes), command,
selectors, tool/dependency versions, host/target platform, timestamp,
result/skips, limitations, and durable evidence location. Reuse only when
inputs and freshness remain valid; unknown or changed inputs invalidate
reuse. Required final, deployment, and cross-platform gates still run.

**Ratchet.** The committed corpus scorecard only moves forward; a change
that drops any file a tier fails unless the same change edits the baseline
and says why (plan §5).

---

## Lint / format

No lint or formatter exists. The one build-enforced check is the MIT
licence header on every `.java` file (`com.mycila:license-maven-plugin`,
`validate` phase; template `etc/license-header.txt`). `./mvnw license:format`
adds missing headers. See `docs/decisions/0001-build-scaffold.md`.

---

## Run

The thin CLI (`org.hl7.fhir.uml.cli`) renders files; how to build and run
it, and its options (`--built-in-font-metrics`, `--clock`, one option per
`Limits` setting, decision 1423; `--total-budget`, `--id-prefix` and the
`SOURCE_DATE_EPOCH` variable, decisions 1441 and 1442), are in
`docs/user/README.md`. Settings recommended for a host such as the IG
publisher are in `docs/user/hosting.md`.

---

## Code style

No `.editorconfig` or formatter config exists yet.

- Every source file carries the MIT licence header (will be build-enforced).
- Java package root `org.hl7.fhir.uml`; Maven group `org.hl7.fhir.uml`
  (decision D4).
- **Our own design, our own names.** Package, class, and method names follow
  `docs/plan.md`, never the reference tool's structure.
- Match the surrounding file. Consistency with neighbouring code beats any
  general preference.

### Architectural invariants

These are decisions, not preferences. Violating one is a review Blocker.

- **Clean-room rules (plan §2) bind every agent.** Forbidden: PlantUML
  source code in any form or licence variant (including Smetana, themes,
  standard library); decompiling, unpacking, or listing any PlantUML jar;
  code from PlantUML ports/forks; Graphviz source code; code snippets from
  PlantUML's issues, forum, PRs, or history; copying PlantUML documentation
  text or examples into this repo. Allowed: plantuml.com documentation,
  running the oracle as a separate process and observing its output, the
  corpus, UML/SVG specs and graph-drawing literature, HL7's own
  Apache-licensed code, and third-party libraries read from their **own
  upstream** under a compatible licence (decision 1300, D13):
  Archimate-PlantUML (MIT; local clone at `../Archimate-PlantUML`, pinned
  commit in `THIRD-PARTY-NOTICES.md`), Google Material Design Icons SVGs
  (Apache-2.0; local clone at `../material-design-icons`) and the community
  `Templarian/MaterialDesign-SVG` at `v2.1.19` (MIT; `../MaterialDesign-SVG`,
  decisions 1348, 1349), Open Iconic SVGs (MIT). "Standard library" above means
  PlantUML's own packaged copy: never read PlantUML's packaged
  `material/*.puml`; material resources are regenerated by `tools/stdlib/`.
  Every bundled work is listed in `THIRD-PARTY-NOTICES.md`.
- **Integration is out of scope (D14).** Do not change `org.hl7.fhir.core`
  or `fhir-ig-publisher`; M6 waits for the owners' socialisation.
- **Spec first, separate sessions.** Spec work packages (x.1, 0.7, 1.7) may
  run the oracle and write `docs/spec/<area>.md` describing *what* the
  output looks like. Implementation work packages work only from specs,
  feature cases, and stored official output — never run the oracle.
- **No PlantUML in the reactor.** `net.sourceforge.plantuml:*` is banned by
  the Maven enforcer; the oracle runner lives outside the reactor.
- **Library has no dependencies beyond the JDK; SVG output only; input is
  untrusted.**
- **Corpus files are never committed** — only the manifest and baseline.
- **Documentation exploration stays documentation-only.** `dev-explore`
  may write its own slot artifacts and manifest-listed documentation
  output, never application code, dependencies, configuration, or git
  history. Static HTML assets are part of the documentation deliverable.
  Exploration and implementation slots are separate.

---

## Commit conventions

- **Not conventional commits.** Existing history uses a plain imperative
  subject (≤ 72 characters, no type prefix), a blank line, then a short
  `- ` bullet list of what changed.
- Required trailers: none repository-wide. Agent commits carry the
  harness's `Co-Authored-By:` attribution trailer.
- One logical change per commit.
- When the GitHub integration below is on **and** the slot carries an
  `Issue` binding, `dev-do` adds an `Issue: #N` trailer to each phase
  commit, in addition to every trailer required above. When the
  integration is off or the slot is unbound, nothing is added.
- Agents **do not push** and **do not open pull requests** unless the user
  explicitly asks.

---

## GitHub Integration

**Off by default, in two independent ways.** A repository whose
`AGENTS.md` has **no** `## GitHub Integration` section is off. A section
whose `Enabled` row says **`no`** is equally off. In either case no skill
prompts about GitHub, and the `dev-*` loop behaves exactly as it did
before this feature existed.

The block below is **machine-managed**. This section is the **normative
definition** of both sentinel strings: every skill that reads or writes
the block reproduces the opener and the closer byte-for-byte from here,
and no skill re-derives, paraphrases, or reformats them.

<!-- >>> dev-* github integration (managed by dev-* skills) >>> -->
| Setting | Value |
|-|-|
| Enabled | no |
| Repository | n/a |
| Label — feature request | n/a |
| Label — bug report | n/a |
| Label — docs-only (additive) | n/a |
| Changelog file | n/a |
| Changelog entry format | n/a |
| PR opens as draft | n/a |
<!-- <<< dev-* github integration (managed by dev-* skills) <<< -->

**These sentinels are not `dev-setup`'s ignore-file sentinels.** The
ignore-file block that `dev-setup` maintains in `.gitignore` or
`.git/info/exclude` is delimited by
`# >>> dev-* skills (managed by dev-setup) >>>` and
`# <<< dev-* skills (managed by dev-setup) <<<`. That is a **different
block in a different file**, with a `#` comment prefix rather than an
HTML comment. Do not conflate the two, and never substitute one pair for
the other.

Rules for the block:

- Only `dev-setup`, `dev-issue`, and `dev-pr-open` may rewrite it, and
  only **in place** — never a second copy, never appended to the end of
  the file.
- Hand-written text outside the sentinels is never touched. Everything a
  human writes in this section survives every rewrite.
- A recorded value of `no`, `none`, or `n/a` is a **resolved answer**, not
  a missing one. It must never re-trigger a prompt on a later run.
- When `Enabled` is `no`, every other row is `n/a`.

---

## Scratch / slot convention

Local inner-loop work is organized into **slots** under `scratch/`:

```
scratch/<MMDD>-<##>/
  featurerequest.md    # authored by the dev-request skill
  bugreport.md         # authored by the dev-report skill
  approach-a.md        # authored by dev-approach (minimum change)
  approach-b.md        # authored by dev-approach (cleanest architecture)
  approach-c.md        # authored by dev-approach (unconstrained)
  approach.md          # authored by dev-approach (the judge's selection)
  plan.md              # authored by dev-plan, updated by dev-do
  review.md            # authored by dev-review
```

Use a **separate exploration slot** for `dev-explore`:

```text
scratch/<MMDD>-<##>/
  request.md           # Workflow: dev-explore; options, state, manifest
  approaches.md        # competing documentation shapes and selection
  sources.md           # source inventory and evidence map
  outline.md           # pages, sections, and question coverage
  review.md            # review of the current deliverable
  output/              # default generated documentation directory
    README.md          # Markdown entry, or index.html for HTML
```

`dev-explore` owns these artifacts, never calls the implementation or
publishing loop, and never commits. `output` may explicitly name a
dedicated documentation directory outside scratch; it must be empty or
already owned by that exploration. Existing manual edits are protected.
An exploration carries no `Issue` binding.

- `<MMDD>` is the local date (zero-padded month + day); `<##>` is a
  zero-padded two-digit slot number.
- `scratch/` is **ignored** (`/scratch/` in `.gitignore`). Nothing
  in it is ever committed.
- Because the slot is ignored, **no plan phase may declare a `scratch/` path
  as an owned path.** `plan.md` is a control file that `dev-do` edits
  continuously and never stages or commits.

---

## Agent guardrails

- Read this file before proposing any build, test, or lint command. **Never
  invent a command.** If something you need is not documented here, say so
  rather than guessing.
- Subagents follow the **subagent model policy** recorded below.
- `dev-explore` defaults to automatic decisions and uses the same model
  policy. Explicit per-run model selections do not rewrite this file.
  Its concurrency and total-child budgets include rechecks and retries;
  resuming does not reset cumulative spend.
- Do not add new linting, building, or testing tooling without being asked.
- Do not run `./mvnw install`: it leaves snapshot jars in `~/.m2` that a
  `-pl` build without `-am` silently picks up (decision 1392).
- Prefer the smallest targeted verification that covers the change; escalate
  to the full suite only when the targeted run indicates it is needed.
- Freeze a short revisioned product contract before alternatives; preserve
  dated goal deltas and distinguish user decisions from assumptions.
  Standalone execution checks settled source/plan identity before writes
  or completion reuse; stale or unknown identity returns to its owner.
- Route settled maintenance to its direct owner, bounded implementation to
  phases plus independent final review, and contested architecture or
  requested alternatives to authors and a judge. Preserve safety gates;
  extra review cycles need new evidence, stated risk, or an explicit
  request.
- Resume from existing status, relevant input fingerprints, and known
  owner/task handles; do not duplicate active or unchanged completed stages.
  Revise only affected sections and preserve execution history.
  Retained retired decisions need current owner evidence before
  source-only planning. Invalidated final evidence resumes final
  verification without reopening completed implementation phases.
- Link compact readiness/validation evidence instead of replaying ledgers.
  Keep sensitive paths and any aggregate usage/timing in supported private
  local session storage, never prompts or secrets. Missing measurements
  remain unavailable; do not invent cache settings or switch models from
  unmatched aggregates.
- Use repository-relative paths and safe service IDs/routes in bug
  reports. Keep exact sensitive or outside locations private and mark
  necessary privacy redactions without otherwise rewriting evidence.
- **Clean room first.** Never fetch, open, or quote PlantUML or Graphviz
  source, or open a PlantUML jar — not even to "check" behaviour. Run the
  oracle instead (spec sessions only).
- Keep `docs/features.md` Status and `docs/spec/` current with each work
  package (plan §10 definition of done); design choices not covered by the
  plan get a record in `docs/decisions/`.
- Never commit corpus files or oracle output under `testdata/corpus/`.

### Subagent model policy

Every `dev-*` skill reads this policy before dispatch. The rules below are
authoritative: route by activity, not file type (an engineering plan in
Markdown is engineering). They apply to primary and delegated work and
override skill defaults, including the role-table resolution in the
skills' shared `model-assignment.md` contract.

| Task | Model |
|-|-|
| Engineering: architecture, planning, implementation, debugging, tests | **Either Opus 5.5 or Sol 6.2** (`claude-opus-5-5` / `codex:gpt-6.2-sol`), one per task |
| Documentation: authoring, editing, doc exploration | **Opus 5.5** (`claude-opus-5-5`) |
| Review: code, plans, architecture, tests, docs | **Both Sol 6.2 and Opus 5.5**, as independent passes |
| Other: mechanical execution, orchestration | Any suitable model |

Engineering assignment:

- The orchestrator assigns each task to exactly one model and records the
  choice.
- Split work between the models to run independent tasks in parallel. Run
  them in parallel only when owned paths and shared types don't overlap;
  otherwise serialize.
- Fix rounds stay with the implementing model unless it is stuck; record
  any reassignment and why.
- Briefs state the required behavior explicitly. Never offer a refusal or
  removal fallback for behavior that already works on the main development
  branch.

Review:

- Every review, however small, gets independent passes from both models
  over the same scope before findings are combined. One model in two roles
  doesn't count.
- Each review pass runs in a fresh context with no shared history with the
  implementing session, whichever model implemented.

Dispatch:

- Pass model IDs explicitly at dispatch; don't pin `model:` in skill or
  agent definitions.
- Dispatch GPT models (including Sol 6.2) through the Codex provider:
  `codex:gpt-6.2-sol` is provider `codex`, model `gpt-6.2-sol`, dispatched
  cross-provider through T3 Code's `delegate_task`. Claude models run on
  the `claudeAgent` provider.
- If a required model is unavailable, report it and get an explicit
  exception; never silently substitute.
- A user override applies only to its stated scope and doesn't change this
  policy.
- Configuration cannot change a running caller: work already in progress
  keeps its assignment; launch new owners with the selection above and
  report a mismatch rather than pretending to switch.
- Preserve concurrency and total-child budgets; count each review-model
  invocation and recheck.

Portable-skill fallback (used only when nothing above applies):

| Setting | Value |
|-|-|
| Policy | uniform |
| Mechanical-tier model | n/a |
