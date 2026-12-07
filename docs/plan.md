# Implementation plan

A clean Java library that renders the PlantUML diagrams FHIR implementation guides actually use, so that `fhir-ig-publisher` and `org.hl7.fhir.core` can drop their PlantUML dependency.

Related: [features.md](features.md) (what to build, with evidence) · [roadmap.md](roadmap.md) (order and gates).

Status: **draft for manual review, 2026-12-02.** No renderer code exists yet. The corpus manifest and fetch script do (see [§4](#4-test-data-structure-and-location)). Nine of the decisions in [§12](#12-open-decisions) were answered on 2026-12-02; the rest have a recommendation, and the plan is written assuming it is accepted.

Contents: [1 Goal](#1-goal-and-constraints) · [2 Clean-room rules](#2-clean-room-rules) · [3 Sources of truth](#3-sources-of-truth) · [4 Test data layout](#4-test-data-structure-and-location) · [5 What "match" means](#5-what-match-means) · [6 Architecture](#6-architecture) · [7 Tooling](#7-tooling) · [8 Work packages](#8-work-packages) · [9 Integration](#9-integration-into-the-publisher-and-core) · [10 Orchestration handoff](#10-orchestration-handoff) · [11 Risks](#11-risks) · [12 Open decisions](#12-open-decisions)

---

## 1. Goal and constraints

**Goal.** Every diagram the IG publisher renders today still renders after the switch, with the same file names, the same text and links, and a layout a reader would accept as the same diagram.

**What the publisher does today** (read from the local clones on 2026-12-02):

| Where | What it does with PlantUML |
|---|---|
| `fhir-ig-publisher` · `ImageSourceRenderer` | Renders every `.plantuml` / `.puml` under the `path-image-source` folders to SVG in `temp/_includes`. Expands local `!include`s itself, forces `!pragma layout smetana`, runs PlantUML in its SANDBOX profile, maps errors to file and line. |
| `fhir-ig-publisher` · `PublisherIGLoader` | Sets the global `PLANTUML_SECURITY_PROFILE` system property before anything else runs. |
| `org.hl7.fhir.core` · `r5/renderers/ExampleScenarioRenderer` (and a copy in `org.hl7.fhir.services`) | Generates sequence-diagram source for an ExampleScenario and renders it to an SVG string. Uses participants, actors, `->`, `-->`, `activate`/`deactivate`, `group`, and Creole links with tooltips. |
| `org.hl7.fhir.core` · `convertors/…/TemplatePackageWrangler` | Imports one PlantUML class (`LinkStrategy`); looks accidental. |
| POMs | `net.sourceforge.plantuml:plantuml-mit:1.2026.1` in the publisher root POM and in core's `org.hl7.fhir.r5` and `org.hl7.fhir.model` POMs. |

The publisher's own `ClassDiagramRenderer` (the `generate-uml` option) does not import PlantUML.

**Constraints**

- Clean implementation. The PlantUML source may not be used as a reference ([§2](#2-clean-room-rules)).
- Java 17, no runtime dependencies beyond the JDK. Both target projects are Java 17.
- Open source under the MIT licence for now (decision D12); the owners' later manual review confirms it fits. Both target projects are Apache-2.0, which can include MIT-licensed code.
- SVG output only.
- Input is untrusted: IG repositories are built on shared infrastructure.
- Scope is set by evidence: the 1,730 unique diagrams in 232 IG repositories, plus what the core library generates. Features nobody uses are not built.

---

## 2. Clean-room rules

These rules bind every person and agent that works on this repository. WP-0.1 copies them into `AGENTS.md` at the repository root so that every agent session loads them.

**Allowed inputs**

1. PlantUML's published documentation: the Language Reference Guide and the pages on plantuml.com.
2. The reference tool's observable behaviour: what SVG it produces for a given input. Running PlantUML is allowed; copying its source is not. It is run as a separate process ([§7.2](#72-oracle-runner-toolsoracle)).
3. The diagram sources in the corpus.
4. General references: the UML specification, the SVG specification, and published papers and textbooks on graph drawing ([§6.5](#65-graph-layout)).
5. HL7's own Apache-licensed code in `fhir-ig-publisher` and `org.hl7.fhir.core`.
6. Third-party libraries read from their own upstream under a compatible licence (decision D13, [decision 1300](decisions/1300-standard-library-icons-and-scope.md)): Archimate-PlantUML (MIT), Google Material Design Icons (Apache-2.0, SVG sources) and the community Material Design Icons `v2.1.19` (MIT; [decision 1348](decisions/1348-owner-answers-after-m5.md)), Open Iconic (MIT, SVG sources). Bundled works are listed in `THIRD-PARTY-NOTICES.md`.

**Forbidden inputs**

1. PlantUML source code in any form or under any of its licence variants (GPL, LGPL, MIT, Apache, EPL, BSD builds are the same code base), including Smetana, its bundled themes, and its bundled standard library. "Bundled" means PlantUML's own packaged copy (in or with the jar, or the `plantuml-stdlib` packaging of material); a third-party library's own upstream is allowed input 6.
2. Decompiling, disassembling, unpacking or listing the contents of any PlantUML jar. The jar is run, never opened.
3. Code from ports, forks or re-implementations that derive from PlantUML.
4. Graphviz source code. Papers describing its algorithms are fine; the code is not.
5. Code snippets from PlantUML's issue tracker, forum, pull requests or commit history. Reading a forum answer that describes behaviour in prose is fine; do not read patches.
6. Copying documentation text or documentation examples into this repository. Test cases are written fresh.

**Working method: spec first**

Each feature goes through two steps, done by different agent sessions:

1. **Spec.** Read the documentation, write small probe diagrams, run them through the oracle, measure the output, and write the behaviour down in our own words in `docs/spec/<area>.md`. The spec says *what* the output looks like (sizes, gaps, order, defaults), never *how* the reference tool computes it.
2. **Implement.** Work from the spec, the feature cases and the corpus scorecard. The implementing session does not need the oracle at all, only its stored output.

**Guard rails, enforced by the build**

- The Maven enforcer bans `net.sourceforge.plantuml:*` from every module in the reactor. The oracle runner lives outside the reactor ([§7.2](#72-oracle-runner-toolsoracle)).
- Our own design, our own names. Package, class and method names follow this plan, not the reference tool's structure.
- Every source file carries the MIT licence header; a build check fails without it.

**AI-agent implementation (decision D9, answered).** The implementation will be written largely by AI agents. A model may have seen PlantUML source during training, and instructions cannot fully rule out recall. The owners have accepted this: the safeguards are the spec-first split and our own architecture, and the owners will run a full manual analysis of the finished code after implementation to confirm it is clean (WP-7.5). To make that analysis easy, the code keeps its own structure and names, and every feature traces to a spec and a test case.

---

## 3. Sources of truth

### 3.1 Documentation

Read for the spec step. Indicative list; the spec author follows links from these:

| Topic | Page on plantuml.com |
|---|---|
| Everything, in one PDF | `/guide` (Language Reference Guide) |
| Diagram types | `/sequence-diagram`, `/class-diagram`, `/object-diagram`, `/use-case-diagram`, `/component-diagram`, `/deployment-diagram`, `/state-diagram`, `/activity-diagram-beta`, `/activity-diagram-legacy`, `/mindmap-diagram`, `/wbs-diagram`, `/json`, `/yaml` |
| Text | `/creole`, `/link`, `/unicode`, `/openiconic`, `/sprite` |
| Styling | `/skinparam`, `/style-evolution`, `/color`, `/theme`, `/commons` |
| Preprocessor | `/preprocessing` |
| Naming and security | `/command-line`, `/security` |

Documentation and observed behaviour sometimes disagree. Observed behaviour of the pinned oracle wins, and the spec records the difference.

### 3.2 Corpus

The survey ([survey/uml-repos.csv](survey/uml-repos.csv)) lists 2,065 files in 232 repositories, 1,730 with unique content. It identifies files by branch or tag name, and branches move, so the corpus is pinned to commits.

This is done. [testdata/corpus/manifest.csv](../testdata/corpus/manifest.csv), built on 2026-12-02, pins 2,061 of the 2,065 files (1,728 unique) plus 6 include-only files the survey did not list, found by following `!include` lines. Four files are gone: their branch in `HL7/bulk-data` was deleted.

The files themselves are not in this repository (decision D3). They are third-party content, and GitHub reports no licence for 130 of the 232 repositories (49 are CC-BY-4.0, 26 MIT, 20 CC0-1.0, 7 other). Anyone who wants to run the corpus reviews the manifest and pulls the files with `python3 tools/corpus/fetch.py`.

### 3.3 Oracle

The **oracle** is the reference renderer whose output we compare against: PlantUML, configured as the publisher configures it today (includes expanded by the publisher's rules, `!pragma layout smetana`, SANDBOX profile, SVG without metadata). That is the output IG authors currently get, so it is the output to match.

Running PlantUML is permitted (decision D5). The runner uses the `plantuml` command on the path and requires version **1.2026.1 or later** (decision D11): 1.2026.1 is what the publisher ships, so it is the minimum. The development machine has Homebrew's 1.2026.10. The runner refuses to run with an older version and records the version it used.

Its output is treated as data. Measurements taken from it (default font sizes, paddings, colours, arrow-head geometry) go into `docs/spec/`.

---

## 4. Test data: structure and location

Three suites. Each has the same three parts: **source**, **official** (the oracle's rendering) and **ours** (this renderer's output).

```
testdata/
├── README.md                         conventions, how to add a case, how to refresh
│
├── features/                         SUITE 1 — one small diagram per feature. Written by us.
│   └── <area>/<FEATURE-ID>-<slug>/       e.g. sequence/SEQ-12-activation-nested/
│       ├── case.puml                     source
│       ├── case.md                       optional: doc page it was derived from, what to look at
│       ├── official/                     committed
│       │   ├── <image>.svg               oracle output, one per image
│       │   ├── oracle.json               oracle status, errors, version, config, source hash
│       │   └── font-metrics.json         JDK text metrics of the stored runs (decision 1433)
│       └── ours/
│           └── <image>.svg               approved snapshot of our output (committed)
│
├── publisher/                        SUITE 2 — sources the FHIR tooling generates itself
│   └── example-scenario/<name>/          same layout as a features case
│       ├── case.puml                     captured from ExampleScenarioRenderer.toPlantUml
│       ├── official/ …
│       └── ours/ …
│
└── corpus/                           SUITE 3 — real IG diagrams
    ├── README.md                         committed. How to pull the files.
    ├── manifest.csv                      committed. One row per file: repo, pinned commit, path,
    │                                     sha256, licence. See below.
    ├── src/<owner>/<repo>/<path-in-repo>             GIT-IGNORED. Source, pulled by
    │                                                 tools/corpus/fetch.py, at its original path
    │                                                 so that relative !include works unchanged
    ├── official/<owner>/<repo>/<path-in-repo>/       GIT-IGNORED. Produced locally by
    │   ├── <image>.svg                               tools/oracle/run; a folder named after
    │   ├── oracle.json                               the source file
    │   └── font-metrics.json                         (sidecar, decision 1433)
    └── baseline/scorecard.json           committed. Last accepted result of our renderer, per
                                          file and tier, and the oracle and platform it was scored on

tools/corpus/
├── fetch.py                          pull the files the manifest lists (exists)
└── build_manifest.py                 rebuild the manifest from the survey (exists)

target/conformance/                   NOT committed; produced by every run, uploaded by CI
├── ours/<suite>/<same relative path>/
│   ├── <image>.svg                       our output
│   └── result.json                       status, issues, timings
├── diff/<suite>/<same relative path>/
│   ├── <image>.diff.json                 tier results and the differences found
│   └── <image>.compare.png               official and ours side by side
├── scorecard.json                        this run, same shape as the baseline
└── report/index.html                     browsable gallery with filters by type, feature, tier
```

Example: the corpus file `IHE/ITI.MHD` · `input/images-source/ITI-65-seq.plantuml` lives at

- source: `testdata/corpus/src/IHE/ITI.MHD/input/images-source/ITI-65-seq.plantuml`
- official: `testdata/corpus/official/IHE/ITI.MHD/input/images-source/ITI-65-seq.plantuml/ITI-65-seq.svg`
- ours: `target/conformance/ours/corpus/IHE/ITI.MHD/input/images-source/ITI-65-seq.plantuml/ITI-65-seq.svg`

**What is committed and what is not.** The feature and publisher suites are written by us, so their source, official output and `ours/` snapshot are all committed; every rendering change shows up in the pull-request diff. For the corpus only the manifest and the scorecard baseline are committed. The sources are other people's content, the official images derive from them, and our images would be tens of megabytes of churn per change. Setting up a full corpus run on a new machine is three steps: `tools/corpus/fetch.py`, `tools/oracle/run corpus`, `UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify`, then `python3 tools/corpus/merge_scorecards.py` (there is no `-Pcorpus` profile; [decision 1316](decisions/1316-scorecard-coverage.md)).

Because corpus official output is produced locally, two machines can disagree (PlantUML version, installed fonts). The scorecard baseline records the oracle version and a font fingerprint, and the corpus run warns when the local oracle output was made with a different one.

**Image names.** `<image>` follows the publisher's rule: the name after `@startuml` if there is one, otherwise the source file name; `_001`, `_002` for further images from the same file.

**`manifest.csv` columns**

| Column | Meaning |
|---|---|
| `id` | Stable short id (hash of repo and path) |
| `repo`, `path` | Where the file came from |
| `ref`, `commit` | Branch or tag at survey time; pinned commit |
| `role` | `diagram` (listed in the survey) or `include` (found by following `!include`) |
| `rendered_by_publisher` | `true` for `.plantuml`/`.puml`; `false` for `.pu`, `.wsd`, `.iuml`, `.txt` |
| `status` | `ok`, or `gone` if the survey's branch no longer exists |
| `sha256`, `bytes`, `lines` | Content identity |
| `duplicate_of` | `id` of an earlier file with identical content; duplicates are fetched but rendered once |
| `diagram_type`, `features` | From the survey, then replaced by our own parser's classification once it exists |
| `license` | SPDX id GitHub reports for the source repository, or `none` |

**`oracle.json`** records: oracle artifact and version, layout engine, security profile, operating system, Java version, font list hash, source `sha256` after include expansion, status, error messages with line, and the list of images produced. Anyone can tell from it exactly how an official image was made and whether it is stale.

**Where the oracle's failures go.** A source the oracle cannot render gets `official/oracle.json` with `status: error` and no SVG. That is a test case too: we must also report an error for it ([§5](#5-what-match-means), tier T0).

---

## 5. What "match" means

"Outputs match" cannot mean identical bytes or identical coordinates for every diagram. For graph-layout types (class, component, object, use case, state: 46% of files) the positions come out of the reference tool's layout algorithm; reproducing them exactly would need its source. So matching is defined in four tiers, and each diagram family has a stated bar.

| Tier | Question | How it is checked | Gate |
|---|---|---|---|
| **T0 Outcome** | Do we succeed where the oracle succeeds and report an error where it reports one? Same number of images, same file names? | `result.json` vs `oracle.json` | Hard gate, all families |
| **T1 Content** | Is everything there? Same text runs, same links (target, tooltip), same elements and connections, same colours and font styles. | Both SVGs are reduced to a normalised model ([§7.3](#73-comparator-orghl7fhirumlconformance)) and compared as sets | Hard gate, all families |
| **T2 Geometry** | Is it laid out the same? | See below | Hard gate, bar depends on family |
| **T3 Appearance** | Does it look the same to a person? | Compare ink placement, canvas dimensions and colour on the rasters. Show both renders side by side. | Measured and ratcheted. Release review is human. |

**T2 by layout family**

| Family | Diagram types | T2 bar |
|---|---|---|
| Rule-based | Sequence, activity (new), mindmap, WBS, JSON/YAML | Same order of elements on both axes. Canvas width and height within 2%. Element positions within 2 px after scaling, given identical fonts. |
| Graph | Class, object, component, deployment, use case, state, activity (old) | Layout **invariants**, all of which must hold: main direction respected; every direction hint respected (target is up/down/left/right of source as asked); elements on the same rank in the official output that are forced there by a `-` edge are on the same rank in ours; containment identical; no node overlaps another node or a label; no edge passes through an unrelated node; canvas area between 0.6× and 1.6× of the official. |

The tolerances are starting values. WP-0.4 calibrates them by comparing the oracle against itself across two environments, and proposes final numbers for sign-off at the M0 gate.

**Release bar** (M7), measured over every corpus file the oracle renders:

- T0: 100%.
- T1: at least 99%, every exception listed with a reason in `testdata/corpus/baseline/exceptions.md`. An exception names the file, the tier and the cause, linked to its decision or spec section (grammar at the top of that file; `merge_scorecards.py` checks it and reports accepted and failing files apart, decision 1353).
- T2: at least 95% of rule-based files within tolerance (whether across all rule-based files or per family is still open,
  decision 1348 section 3; both are reported); every graph file satisfies all invariants **or** has a listed graph-T2
  exception in `testdata/corpus/baseline/exceptions.md` (decision 1348 section 2), reported as "N pass + M accepted", never as
  a pass. Exceptions are per file and tier; rule-based failures are not exceptions; a file that fails a tier for an accepted
  cause and another one is a *partial* exception and counts as failing (decision 1368). The family is read per image.
- T3: a human has reviewed a stratified sample (at least 15 per diagram type and every exception) in the gallery. The corpus
  suites record Batik similarity or an explicit raster failure for each image. An image passes the tracked metric when
  each of its ink, canvas and colour similarities reaches 0.90.
  The T3 ratchet protects measured pass flags per file, image and family row on comparable hosts.
  A raw pass at 0.90 or higher always retains the pass. Below 0.90, a measured score retains a pass
  only if it reaches the stored baseline score (or 0.90 without one), first rounded down to the scorecard's
  grid (four decimals, or the threshold's own if more, at most twelve), minus 0.001: 0.8990 for a pass
  stored at 0.9000, and no below-threshold score for one stored at 0.9010 or higher.
  It still counts as a raw failure, and approval requires `--retire-near-miss KEY` to retire that baseline pass.
  The release review remains human. [Decision 1393](decisions/1393-t3-canvas-and-colour.md),
  [decision 1404](decisions/1404-t3-ratchet-parity-and-drift-band.md) and
  [decision 1422](decisions/1422-t3-near-miss-band.md) (repeated corpus runs) and
  [decision 1428](decisions/1428-t3-near-miss-band-0001.md) (the band, owner decision 1427 item 13).

**Ratchet.** The committed scorecard only moves forward. A change that makes any file drop a tier fails the build unless the same change edits the baseline and says why.

---

## 6. Architecture

### 6.1 Modules

```
java-uml-renderer/
├── pom.xml                 parent; Java 17; enforcer rules; licence-header check
├── mvnw, .mvn/             Maven wrapper (Maven is not assumed to be installed)
├── AGENTS.md               clean-room rules and working conventions for agents
├── LICENSE                 MIT (exists)
├── org.hl7.fhir.uml.core/          the library. No dependencies. This is what ships.
├── org.hl7.fhir.uml.cli/           thin command line over the library
├── org.hl7.fhir.uml.conformance/   comparator, scorecard, report. Test tooling; never shipped.
├── tools/
│   ├── corpus/             fetch.py, build_manifest.py (exist)
│   └── oracle/             oracle runner. A script outside the reactor; calls the installed plantuml.
├── testdata/               see §4
└── docs/
    ├── features.md, roadmap.md, plan.md
    ├── spec/               behaviour specs, one per area, written in the spec step
    ├── decisions/          one short record per design decision made along the way
    └── survey/             the usage survey
```

Names (decision D4, approved for now, to be reviewed when the project is socialised) follow the publisher's own pattern, where the group and parent are `org.hl7.fhir.publisher` and the modules are `org.hl7.fhir.publisher.core` and `.cli`:

| | Value |
|---|---|
| Maven group and parent artifact | `org.hl7.fhir.uml` |
| Modules | `org.hl7.fhir.uml.core`, `org.hl7.fhir.uml.cli`, `org.hl7.fhir.uml.conformance` |
| Root Java package | `org.hl7.fhir.uml` |

No package of that name exists in `fhir-ig-publisher` (which uses `org.hl7.fhir.igtools`) or in `org.hl7.fhir.core` (`org.hl7.fhir.r5`, `org.hl7.fhir.utilities`, …), so the code can be consumed as an artifact or copied into either project without a clash.

### 6.2 Pipeline

```
source text
   │  1 split into blocks (@startxxx … @endxxx), find names
   ▼
blocks ──2 preprocess──► expanded lines, each with file and line of origin
   │                     (!include via resolver, !define, $vars, !theme, !pragma, comments)
   ▼
3 detect diagram type
   ▼
4 parse ──► diagram model (one model per family)      ──► issues (errors, warnings)
   ▼
5 resolve style (defaults ← theme ← skinparam ← <style> ← stereotype ← inline)
   ▼
6 lay out ──► positioned shapes, text and paths (a display list)
   │          sequence engine │ flow engine │ tree engine │ graph engine │ table engine
   ▼
7 add furniture (title, header, footer, caption, legend), apply scale
   ▼
8 write SVG
```

Each stage has a plain data structure as its output and can be tested alone. Stage 6 is the only part that differs much between diagram families; everything else is shared.

### 6.3 Packages (in `org.hl7.fhir.uml.core/`)

| Package | Holds |
|---|---|
| `org.hl7.fhir.uml` | Public API only: `UmlRenderer`, `RenderRequest`, `RenderResult`, `RenderedImage`, `Issue`, `IncludeResolver`, `TextMeasurer`, `Limits` |
| `.source` | Block splitting, line origins |
| `.preproc` | Includes, defines, variables, themes, pragmas, comments |
| `.text` | Creole and HTML-like markup parser, rich-text model, text-block layout (lines, tables, lists), measurement |
| `.style` | Colours, gradients, skinparam store, `<style>` parser, default look, theme data, style resolution |
| `.model` | Elements shared by families: stereotype, link, note, common commands (`title`, `hide`, `scale`, …) |
| `.sequence` | Parser, model, layout, drawing |
| `.activity` | New-syntax parser, model, structured layout, swimlanes |
| `.tree` | Mindmap, WBS: parser, tree layouts |
| `.data` | JSON and YAML parsing and table-tree drawing |
| `.graph` | Class, object, description (component/deployment/use case), state, old-activity: parsers and models, mapped onto the layout engine's graph |
| `.layout` | The graph layout engine: ranking, ordering, positioning, clusters, edge routing, label placement. Knows nothing about UML. |
| `.draw` | Display list (shapes, text, paths, links), shape library (actor, database, cloud, folder, …), furniture, scaling |
| `.svg` | SVG writer |

Parsers are hand-written and line-oriented, one command recogniser per statement kind, in the order the spec gives. No parser generator, to keep the library dependency-free.

### 6.4 Text measurement

Every layout needs the width and height of text. The reference tool measures with the Java font system and writes the measured length into the SVG, which lets the comparator check our measurements directly.

- `TextMeasurer` is an interface. The default implementation uses `java.awt.Font` in headless mode. This is JDK-only and gives the same numbers as the oracle when the same fonts are installed.
- Fonts differ between machines, so positions differ between machines, for the oracle as much as for us. A conformance run therefore always compares oracle output and our output produced on the same machine, and `oracle.json` records the font fingerprint so a mismatch is detected rather than misread as a regression.
- A second implementation with built-in metrics tables for a small set of fonts would make output identical on every platform. It is an option for M7 (decision D7), not needed for parity.
- Each corpus scorecard records the host it was made on (OS and architecture, JDK, the installed font families, the font metrics mode, `jdk` or `builtin` for the opt-in corpus report, with a fingerprint of the metrics that mode reports for the logical fonts, and the oracle's version, OS and fonts) under a host id computed from what decides text measurement and layout: everything but the OS and JDK versions and the JDK vendor ([decision 1410](decisions/1410-host-ratchet-and-gate-evidence-fixes.md)). T2 and T3 are ratcheted only against a baseline recorded on the same host, T3 also only on the same raster host (OS, JDK and Batik versions included) (the committed baseline, or `testdata/corpus/baseline/hosts/<host id>.json` elsewhere), with the same T3 near-miss rules everywhere; T0 and T1 must be identical on every host (T1 compares fit-scaled font sizes and dash patterns within one common fit ratio, [decision 1437](decisions/1437-font-dependent-t1-across-hosts.md)). Each run also records the SHA-256 of every SVG it wrote, so two hosts' outputs can be compared byte for byte: differences are expected in `jdk` mode and must be none in `builtin` mode, which is the cross-host gate of WP-7.4 ([decision 1397](decisions/1397-cross-platform-readiness.md)). A same-host `merge_scorecards.py --approve` writes the run's full platform information into the committed baseline (OS name and version, architecture, Java vendor and version, the oracle's version and fonts, and the host id), and `--approve-host` into a per-host baseline; both refuse a run whose platform information is incomplete or holds a home directory path. A baseline without it, approved before decision 1397, still loads and is matched by its raster host and oracle, with a `BASELINE-WITHOUT-PLATFORM` note ([decision 1421](decisions/1421-platform-information-in-the-baseline.md)).

### 6.5 Graph layout

The largest single piece of work and the largest risk. Recommended approach (decision D2): our own layered layout, written from the published literature, behind a `LayoutEngine` interface.

Reading list for the implementer (papers and books only):

- Sugiyama, Tagawa, Toda (1981): the layered method.
- Gansner, Koutsofios, North, Vo (1993), *A Technique for Drawing Directed Graphs*: network-simplex ranking, ordering heuristics, coordinates, splines.
- Brandes, Köpf (2001): fast horizontal coordinate assignment.
- Sander (1996) and Forster (2002): layered layout of compound graphs (for containers).
- Di Battista, Eades, Tamassia, Tollis, *Graph Drawing* (1999), and Tamassia (ed.), *Handbook of Graph Drawing and Visualization* (2013): orthogonal routing and label placement.
- Buchheim, Jünger, Leipert (2002): tidy tree layout (for mindmaps and WBS).

Inputs the engine must honour, in order of how often authors rely on them: rank distance from arrow length; direction hints; hidden edges; left-to-right direction; containers; `nodesep`/`ranksep`; line type (curved, polyline, orthogonal); `together`.

Because exact coordinates are not the target ([§5](#5-what-match-means)), the engine is judged on the invariants, on determinism, and on bounded running time.

### 6.6 Public API sketch

```java
UmlRenderer renderer = UmlRenderer.builder()
    .includeResolver(resolver)        // caller decides which files may be read
    .limits(Limits.defaults())        // size, depth, time
    .build();                         // immutable, thread-safe

RenderResult result = renderer.render(
    RenderRequest.of(sourceText).sourceName("flow.plantuml"));

for (RenderedImage image : result.images()) {   // name ("flow.svg", "flow_001.svg"), svg bytes
  ...
}
for (Issue issue : result.issues()) {           // severity, file, line, message
  ...
}
```

Rules: `render` never throws for bad input, never prints, never touches a file, the network, system properties or static mutable state. The shape of `RenderedImage` and `Issue` mirrors the two small classes in the publisher's `ImageSourceRenderer` so the swap is mechanical ([§9](#9-integration-into-the-publisher-and-core)).

### 6.7 Security

- No I/O in the library; includes go through `IncludeResolver`, URLs are always refused.
- `Limits`: maximum source size, expanded line count, include depth, element count, and a wall-clock budget for layout. Exceeding a limit is an error issue.
- Output: all text and attribute values escaped; link schemes checked against an allow-list (`http`, `https`, `mailto`, relative, fragment); no script, no `foreignObject`, no external references in the SVG.
- Fuzzing in M7 (WP-7.2) against all of the above.

---

## 7. Tooling

### 7.1 Corpus tool (`tools/corpus/`)

Two Python scripts, standard library only. Both exist and have been run.

- `fetch.py` reads `manifest.csv`, downloads each file from GitHub at its pinned commit into `testdata/corpus/src/`, and verifies the sha256. It skips files already present. `--repo` limits it to one repository; `--check` verifies without downloading.
- `build_manifest.py` rebuilds the manifest from the survey: resolves each branch or tag to a commit, downloads, follows local `!include` and `!theme … from` lines to pick up include targets, computes hashes and duplicates, and looks up each repository's licence. Rerunning it moves the pins, so its output is reviewed before committing.

Still to add (WP-0.2), the feature census: once our parser exists, it re-derives the evidence column of [features.md](features.md) from real parses instead of regular expressions.

### 7.2 Oracle runner (`tools/oracle/`)

A standalone script, **not** part of the Maven reactor and never a dependency of anything else. It runs the `plantuml` command found on the path (or the jar named by `PLANTUML_JAR`), checks that it is version 1.2026.1 or later, renders a source tree, and writes `official/` folders and `oracle.json`.

It reproduces the publisher's configuration: includes are expanded first by the same rules as the publisher's `ImageSourceRenderer` (HL7's own Apache-licensed code), and the same layout pragma, security profile and SVG options are set.

It records the PlantUML version, operating system, Java version and font fingerprint in every `oracle.json`.

The jar is used as a black box: run it, read its output. Nothing in this tool or anywhere else opens it.

### 7.3 Comparator (`org.hl7.fhir.uml.conformance/`)

1. **Extract.** Parse an SVG into a normalised model: text runs (string, position, size, weight, style, colour, measured length), links (target, tooltip, the text or shape they wrap), shapes (kind, bounding box, fill, stroke, dash), paths (start, end, bounding box, marker), nesting. One extractor serves both the official and our SVG.
2. **Interpret.** Group the model into diagram-level objects (participant, message, class box, edge, container) using whatever structural markers the SVG carries, then geometry. WP-0.4 begins by characterising what the oracle's SVG offers for this.
3. **Compare.** Apply tiers T0–T2 for the file's layout family; rasterise both for T3.
4. **Report.** Write `diff.json`, the side-by-side PNG, the scorecard, and the HTML gallery.

Apache Batik 1.19 rasterises SVG only on the conformance test classpath. T3 renders at a shared scale,
at most 1× with the longest side capped at 1000 px. It compares the measured width and height before
padding and aligns the raster origins for ink and colour matching. The scorecard records the minimum
of the component scores, sided raster errors and the raster host. Per-image diagnostics record the
components and both raster sizes ([decision 1393](decisions/1393-t3-canvas-and-colour.md)).
When the resolved backgrounds disagree, both masks and the colour comparison use a shared
background only if it matches one of the resolved backgrounds and has a strict majority on
each raster's border and in each raster's interior.
The rasterizer removes trailing zero-width spaces from plain text runs with a fixed text
length before Batik lays them out.
The scorecard stores scores rounded down to four decimal places. The merge check prints
`RETAINED-NEAR-MISS` with the old and new scores when a raw failure still retains a baseline pass
at or above the floor in §5 (the stored score, or 0.90, minus 0.001; decision 1428).
Both ratchet implementations require the same pass threshold in the run and the baseline.
They identify legacy ordinal image matches as positional in regression reports.
On a comparable host, pass loss during approval requires an explicit
override. Use `--approve --retire-near-miss KEY` for each retained near-miss and `--force` for
ratchet failures. The baseline records the retired keys and scores in `retiredNearMisses`.
Use `--allow-t3-host-change` to replace a measured T3 baseline on another host.
[Decision 1403](decisions/1403-t3-ratchet-semantics.md) and
[decision 1404](decisions/1404-t3-ratchet-parity-and-drift-band.md).

### 7.4 Commands

| Command | Does |
|---|---|
| `./mvnw verify` | Unit tests; feature and publisher suites against committed official output; snapshot check of `ours/` |
| `UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify` | Adds the corpus runs and their per-suite scorecards, with measured T3. Needs `testdata/corpus` present. (There is no `-Pcorpus` profile, [decision 1316](decisions/1316-scorecard-coverage.md).) |
| `python3 tools/corpus/merge_scorecards.py [--approve]` | Unions the per-suite scorecards; coverage, double-count and ratchet check; `--approve` rewrites `testdata/corpus/baseline/scorecard.json` |
| `python3 tools/corpus/merge_scorecards.py --approve-host` | On another host than the committed baseline's: writes its per-host baseline `testdata/corpus/baseline/hosts/<host id>.json` ([decision 1397](decisions/1397-cross-platform-readiness.md)) |
| `python3 tools/corpus/compare_hosts.py A B` | Compares two hosts' corpus results (scorecards and output digests): T0/T1 differences, T2/T3 differences by file, byte differences, verdict by font metrics mode (`jdk`: byte differences expected; `builtin`: none allowed, and a T1 difference between distinct hosts is tolerated where our bytes are identical, decision 1437) |
| `UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.core,org.hl7.fhir.uml.conformance -Dconformance.builtInFontMetrics=true -Dtest='*SuiteTest' -Dsurefire.failIfNoSpecifiedTests=false` | The built-in font metrics corpus report ([decision 1396](decisions/1396-font-metrics-implementation.md)): scorecards and output digests in `target/conformance/built-in-font-metrics/`, never ratcheted or approved (`merge_scorecards.py --target` on that folder checks coverage only) |
| `./mvnw verify -Dconformance.approve` | Rewrites the feature-case `ours/` snapshots after an intended change |
| `python3 tools/corpus/fetch.py` | Pull the corpus sources the manifest lists |
| `tools/oracle/run <suite>` | Produce official output for a suite (needs `plantuml` installed) |

CI runs the first on every push. The corpus run needs the pulled files and a local oracle run, so it is a developer and gate activity; whether CI may pull the corpus too is a follow-up for the owners.

---

## 8. Work packages

Each work package (WP) is sized to be handed to one agent session with a written brief. "Depends on" lists what must be merged first. Acceptance always includes: unit tests pass; the named feature cases pass at the stated tier; no scorecard regression; the Status column in [features.md](features.md) is updated.

### M0 — Foundations

| WP | Deliverable | Depends on | Acceptance |
|---|---|---|---|
| 0.1 | Repository scaffold: parent POM, wrapper, modules, MIT header check, enforcer ban on PlantUML artifacts, CI workflow, `.gitignore`, `AGENTS.md` from [§2](#2-clean-room-rules) and [§10](#10-orchestration-handoff) | — | `./mvnw verify` green on an empty library; CI green |
| 0.2 | Corpus tool. **Done 2026-12-02:** `fetch.py`, `build_manifest.py`, pinned `manifest.csv` with licences, `.gitignore`. **Remaining:** feature census from real parses (needs the M1 parser) | — | Every survey row is `ok` or `gone` (met); re-fetch reproduces identical hashes (met) |
| 0.3 | Oracle runner with the minimum-version check (1.2026.1); `official/` produced locally for the whole corpus | 0.2 | Count of `ok` files is explained against the report's figures (1,625 clean in-process; 1,797 images in-publisher); every failure has its message in `oracle.json` |
| 0.4 | Comparator: extractor, tier checks, scorecard, ratchet, HTML report. Tolerance calibration by comparing oracle output from two machines or two PlantUML versions | 0.3 | Oracle-vs-itself scores 100% at all tiers; a deliberately altered SVG is caught at the right tier; proposed tolerances written up |
| 0.5 | Corpus triage: the open questions in [features.md §18](features.md#18-items-settled-in-m0); the 26 unknown-type files classified; failure list categorised | 0.3 | features.md evidence updated; no "confirm in M0" items left |
| 0.6 | Feature-suite conventions, `testdata/README.md`, and the publisher suite: ExampleScenario sources captured from `org.hl7.fhir.core` test resources | 0.3 | At least 10 ExampleScenario cases with official output |
| 0.7 | `docs/spec/defaults.md`: the default look of the pinned oracle (fonts, sizes, colours, paddings, radii, arrow heads), by measurement | 0.4 | Each number cites the probe case it came from |

**Gate M0:** tolerances reviewed by a human. The tiered fidelity definition is accepted for the first pass (D1) and is re-examined at each gate against real results. First baseline scorecard committed (everything failing).

### M1 — Shared pipeline and sequence diagrams

| WP | Deliverable | Depends on | Acceptance |
|---|---|---|---|
| 1.1 | `.source`: blocks, names, line origins; `Issue` framework; `Limits` | 0.1 | SRC-01…08 cases |
| 1.2 | `.preproc`: comments, continuation lines, `!include` family through the resolver, `!define`, variables, `!pragma`; URL includes refused | 1.1 | PRE-01…08, PRE-13; publisher's include behaviours reproduced case by case |
| 1.3 | `.style` core: colour parsing, skinparam store (flat and block, stereotype-scoped), default look from spec 0.7, resolution order | 0.7 | STY-01, 04, 05, 08, 09, 13 |
| 1.4 | `.text`: markup parser, rich-text model, `TextMeasurer`, text-block layout incl. tables and lists, wrapping | 1.3 | TXT-01…10, 12, 18, 19; measured lengths within 0.5 px of official on the text probe cases |
| 1.5 | `.draw` and `.svg`: display list, primitives, links, root sizing, byte-stable writer, escaping and link allow-list | 1.3 | OUT-01…06, SEC-03, SEC-04 |
| 1.6 | Furniture: title, header, footer, caption, legend, scale, `svgDimensionStyle`, `topurl`, background | 1.4, 1.5 | COM-01…08 |
| 1.7 | `docs/spec/sequence.md` | 0.7 | Covers every SEQ row; reviewed |
| 1.8 | Sequence parser and model | 1.2, 1.7 | Every corpus sequence file parses or fails exactly where the oracle fails (T0) |
| 1.9 | Sequence layout | 1.4, 1.8 | T2 on SEQ feature cases |
| 1.10 | Sequence drawing, participant shapes, skinparams | 1.5, 1.9 | SEQ-01…38 done; T1 100% on corpus sequence files |
| 1.11 | Public API, CLI, thread-safety and no-output tests | 1.6, 1.10 | API-01…06, ERR-01…04 |
| 1.12 | Sequence corpus burn-down: work the scorecard failures in order of frequency | 1.10 | Gate numbers below |

**Gate M1:** corpus sequence files (785): T0 100%, T1 ≥ 99%, T2 ≥ 90%. Publisher suite (ExampleScenario): T0–T2 100%. This is the first usable release: `org.hl7.fhir.core` could switch `ExampleScenarioRenderer` at this point.

### M2 — Trees and flows

| WP | Deliverable | Depends on | Acceptance |
|---|---|---|---|
| 2.1 | `docs/spec/mindmap.md`, `activity.md`, `data.md` | 0.7 | Covers MM, WBS, ACT, JSN rows |
| 2.2 | `<style>` block parser and resolution | 1.3 | STY-07 |
| 2.3 | Mindmap parser, two-sided tree layout, drawing | 1.6, 2.1, 2.2 | MM-01…10 |
| 2.4 | WBS | 2.3 | WBS-01 |
| 2.5 | Activity (new) parser and model | 1.2, 2.1 | T0 on corpus activity files |
| 2.6 | Activity layout: sequences, branches, loops, forks, swimlanes, partitions; drawing | 2.5 | ACT-01…16 |
| 2.7 | JSON and YAML | 1.6, 2.1 | JSN-01, 02 |
| 2.8 | Burn-down | 2.3–2.7 | Gate numbers below |

**Gate M2:** mindmap, activity, JSON/YAML, WBS corpus files (147): T0 100%, T1 ≥ 99%, T2 ≥ 90%.

M2 has no dependency on M3 and can run in parallel with it once M1's shared pipeline (1.1–1.6) is merged.

### M3 — Graph engine, class and object diagrams

| WP | Deliverable | Depends on | Acceptance |
|---|---|---|---|
| 3.1 | `docs/spec/graph-layout.md`: the constraints the engine honours and the invariants, with probe cases; `docs/spec/class.md`, `object.md` | 0.7 | Reviewed |
| 3.2 | `.layout` core: graph model, cycle removal, ranking with minimum lengths and same-rank constraints, ordering, coordinates; top-to-bottom and left-to-right | 3.1, D2 | Property tests: no overlaps, constraints hold, deterministic; time bound on generated graphs up to 500 nodes |
| 3.3 | Edge routing: curved and polyline; end clipping to shapes; self loops, multi-edges | 3.2 | LAY-07, 08, 12 |
| 3.4 | Label placement: edge labels, end labels, notes as attached nodes | 3.3 | LAY-06, 14 |
| 3.5 | Orthogonal routing | 3.3 | LAY-09 |
| 3.6 | Clusters, one level, with edges across the border | 3.2 | Class packages lay out; LAY-10 partly |
| 3.7 | Class parser and model: classes, bodies, members, relations, hints, hidden, packages, notes, hide/show, stereotypes | 1.2, 3.1 | T0 on corpus class files |
| 3.8 | Class drawing: boxes, compartments, visibility icons, relation ends, stereotype-scoped styling, gradients, inline styles | 1.5, 3.4, 3.7 | CLS-01…28 |
| 3.9 | Object diagrams and maps, row-anchored edges | 3.8 | OBJ-01…05 |
| 3.10 | Burn-down | 3.5–3.9 | Gate numbers below |

**Gate M3:** class and object corpus files (466): T0 100%, T1 ≥ 99%, T2 invariants ≥ 95%. Human review of 30 class and 15 object diagrams in the gallery, because this is where "same diagram" is a judgement.

### M4 — Component, deployment, use case, state, old activity

| WP | Deliverable | Depends on | Acceptance |
|---|---|---|---|
| 4.1 | `docs/spec/description.md`, `state.md`, `activity-legacy.md` | 0.7 | Reviewed |
| 4.2 | Nested clusters to any depth; `together`; ports | 3.6 | LAY-10, 13, 15 |
| 4.3 | Shape library: agent, rectangle, component (three styles), node, cloud, folder, frame, database, card, storage, artifact, file, collections, queue, actor (three styles), use case, interface, and the rest | 1.5 | One feature case per shape |
| 4.4 | Description-diagram parser and model, incl. shorthand `[x]`, `(x)`, `:x:`, `()`; `allowmixing` | 1.2, 4.1 | T0 on corpus files |
| 4.5 | Description drawing and styling | 4.2–4.4 | CMP-01…17 |
| 4.6 | State diagrams | 4.2 | STA-01…07 |
| 4.7 | Old-syntax activity | 3.4 | ACO-01…04 |
| 4.8 | Burn-down, incl. the previously unclassified files | 4.5–4.7 | Gate numbers below |

**Gate M4:** all remaining corpus files: T0 100%, T1 ≥ 99%, T2 invariants ≥ 95%. Human review of 30 component and all state diagrams.

### M5 — Long tail

| WP | Deliverable | Depends on | Acceptance |
|---|---|---|---|
| 5.1 | Themes: `plain` and the others in use, described by measurement; local theme files | M1 | PRE-09, 10 |
| 5.2 | `monochrome`, `handwritten` (per D8), `dpi` | M1 | STY-11, 12, COM-09 |
| 5.3 | OpenIconic (from its own MIT-licensed upstream) and sprites, in every family; icon data built by the rerunnable generator in `tools/stdlib/` (decision 1300) | 1.4 | TXT-14, 15 |
| 5.4 | Sequence extras: teoz-only syntax, `newpage`, rare arrows and notes | M1 | SEQ-10, 16, 22, 39, 40 |
| 5.5 | Non-Latin text: measurement and output checks for CJK, Cyrillic, Arabic | 1.4 | TXT-13 |
| 5.6 | Standard library per D6: `archimate` (bundled verbatim from its upstream) and `material` (regenerated by `tools/stdlib/` from the community names with Google's drawing where it has the same name; done, [decision 1355](decisions/1355-material-implementation.md)); the PRE-12 macro subset they need; `jar:archimate/…` sprites; C4 stays an error | 1.2, 5.3 | PRE-11, 12, CMP-16; the 5 stdlib T0 failures pass T0; `THIRD-PARTY-NOTICES.md` current |
| 5.7 | Error parity pass: every corpus file the oracle rejects, we reject, with a line number that matches | M4 | T0 100% on the error set; messages reviewed for clarity |
| 5.8 | Whole-corpus burn-down to the release bar | all | [§5](#5-what-match-means) release bar |

### M6 — Integration

See [§9](#9-integration-into-the-publisher-and-core).

### M7 — Hardening and release

| WP | Deliverable | Acceptance |
|---|---|---|
| 7.1 | Performance: whole corpus timed against the oracle | No slower than the oracle overall; no single file over the layout time budget |
| 7.2 | Fuzzing: mutated corpus files and generated input | No exception escapes `render`; limits hold; no unsafe output |
| 7.3 | Cross-platform run (Linux, macOS, Windows) | T0 and T1 identical everywhere (T1 tolerant of fit scaling, decision 1437); T2 differences explained by fonts |
| 7.4 | Optional built-in font metrics (D7) | Byte-identical output across platforms |
| 7.5 | Support the owners' manual clean-room analysis: hand over the code with its spec and test-case traceability ([hand-over package](handover/README.md)); fix anything it finds | Owners record the outcome in `docs/decisions/` |
| 7.6 | Documentation: supported syntax, known differences, how to report a diagram that renders wrongly | Published with the release |
| 7.7 | Release 1.0 | Release bar met; owners' socialisation done (M6 is no longer a precondition here, D14) |

---

## 9. Integration into the publisher and core

**Deferred (D14, 2026-12-03).** Not done in this repository. The owners socialise a complete pass with the other committers first; the table below is kept as the starting point for that discussion.

Order matters because the publisher depends on core, and core has its own PlantUML use.

| WP | Change | Notes |
|---|---|---|
| 6.1 | Publish the library where both projects can resolve it (or copy it in, per D4b) | — |
| 6.2 | `org.hl7.fhir.core`: `ExampleScenarioRenderer.renderDiagram` (r5 and services copies) calls the new API; remove the stray import in `TemplatePackageWrangler`; drop `plantuml-mit` from `org.hl7.fhir.r5` and `org.hl7.fhir.model` POMs | Possible after gate M1. Core's existing ExampleScenario tests are the check. |
| 6.3 | `fhir-ig-publisher`: `ImageSourceRenderer` keeps its public shape (`render(folders, issues)`, `RenderedImage`, `ImageIssue`, `isPlantUml`) and its file listing and folder confinement; its `expand` logic moves behind an `IncludeResolver`; the PlantUML calls become one `UmlRenderer.render` call | The stdout/stderr redirection and `initPlantUmlSecurity` are deleted. `PublisherGenerator.renderImageSources` does not change. |
| 6.4 | A/B run: build a sample of IGs (the publisher's reference set plus the 20 heaviest PlantUML users) with the old and new publisher; diff `temp/_includes/*.svg` with the comparator and compare QA output | The real acceptance test. Findings go back into the burn-down. |
| 6.5 | Remove `plantuml-mit` from the publisher POM; update `docs/03-repository-tour.md` and `docs/11-feature-map.md`; release note | Needs the core release from 6.2 first. |

An interim option if the full switch has to wait for M4: after M1 the publisher could route sequence diagrams to the new renderer and everything else to PlantUML. This plan does not assume it, since it leaves the dependency in place.

---

## 10. Orchestration handoff

For the agent that will coordinate implementation.

**Before starting.** Confirm that the decisions in [§12](#12-open-decisions) that your work package depends on appear in the "Answered" table there. If one is still open, stop and ask; do not assume the recommendation.

**Order.** Follow the milestones in [roadmap.md](roadmap.md). Within a milestone, start any work package whose dependencies are merged. Typical parallel lanes:

- M0: 0.2 → 0.3 → {0.4, 0.5, 0.6} → 0.7.
- M1: {1.1 → 1.2}, {1.3 → 1.4}, {1.5} and {1.7} in parallel; then 1.6, 1.8 → 1.9 → 1.10; then 1.11, 1.12.
- After M1's 1.1–1.6: M2 and M3 are independent of each other.
- M4 needs M3's engine. M5 items depend only on what each row names.

**Brief for each work package.** Give the worker: the WP row; the feature IDs it covers with their rows from features.md; the relevant `docs/spec/` file; the feature-case folders; the clean-room rules; and the acceptance line. Spec work packages (x.1, 0.7, 1.7) and implementation work packages go to different sessions.

**Spec work packages** may run the oracle. **Implementation work packages** work from specs and stored official output only.

**Definition of done for any WP**

1. Unit tests for the new code.
2. A feature case for every feature ID touched, with official output generated and `ours/` snapshot approved.
3. A corpus run (`UML_CORPUS_DIR=… ./mvnw verify`) and `python3 tools/corpus/merge_scorecards.py` show no regression; improvements are recorded by updating the baseline in the same change.
4. features.md Status updated (`Spec`, `In progress`, `Done`).
5. Anything learned that contradicts a spec is fixed in the spec, not just in code.
6. Any design choice not covered here gets a short record in `docs/decisions/`.
7. Update `docs/user/` when the supported syntax or the known differences change.

**Burn-down work packages** (x.12, x.8, x.10) are loops: take the scorecard, group failures by cause, fix the largest group, repeat until the gate number is met. Report the remaining groups at the gate rather than chasing single files indefinitely.

**Long tail (D15).** M5 drives to the §5 release bar. When a cause stalls (repeated rounds without scorecard movement, or a fix that regresses other files), stop it and list it for owner review instead of iterating.

**Integration is out of scope (D14).** Do not start §9 work packages.

**Gates need a human.** At each milestone gate, produce the report (scorecard summary, gallery link, list of exceptions, open questions) and stop for review. M3 and M4 gates include a visual review that cannot be automated.

**Stop and ask when:** a clean-room rule would have to be bent to make progress; a corpus diagram needs a feature marked out of scope; a gate number cannot be reached and the cause is a tolerance or definition rather than a bug; or a decision in §12 turns out to be wrong.

---

## 11. Risks

| ID | Risk | Likelihood | Effect | Response |
|---|---|---|---|---|
| R1 | Graph layouts look noticeably different from today's, and IG authors who tuned diagrams with hidden arrows and hints get worse results | High | High | Invariants in T2 target exactly those controls. Human review at gates M3/M4. A/B run on real IGs (WP-6.4). Publish a "known differences" note. |
| R2 | The layout engine takes much longer than planned (orthogonal routing and nested clusters are each substantial) | Medium | High | Engine behind an interface; D2 keeps a fallback open. Polyline before orthogonal. M1 and M2 deliver value without it. |
| R3 | The owners' post-implementation analysis finds code too close to PlantUML's | Low | Very high | Rules in §2, spec-first split, enforcer ban, own architecture and names, traceability to specs. Affected parts are rewritten from the spec by a fresh session. |
| R4 | Font differences make geometry comparison noisy | High | Medium | Both sides of a comparison rendered on the same machine; font fingerprint recorded; tolerance calibration (WP-0.4); optional built-in metrics (D7). |
| R5 | Behaviour that only the source could explain: undocumented defaults and edge cases | High | Medium | Black-box probing in the spec step; the corpus is the arbiter of what matters; exceptions list for the rest. |
| R6 | Complex scripts (Arabic, CJK) measure or render differently | Medium | Low (44 files) | Dedicated WP-5.5; accept T2 exceptions for right-to-left text if needed. |
| R7 | Corpus files disappear upstream (a pinned commit is garbage-collected after a force-push or a repository is deleted) | Medium | Low | The manifest records hashes, so loss is detected; affected rows are marked `gone` and re-pinned. Files are not redistributed (D3). |
| R11 | Two machines produce different official output (PlantUML version, fonts), so scorecards disagree | High | Medium | `oracle.json` and the baseline record version and font fingerprint; the corpus run warns on mismatch; D11 sets a minimum version. |
| R8 | The oracle version is not what authors compare against (they often preview with Graphviz layout locally) | Medium | Low | The target is what the publisher produces today. Note it in user documentation. |
| R9 | Long-tail syntax consumes the schedule | High | Medium | Priorities come from evidence; burn-down stops at the gate number; unsupported syntax fails cleanly with a line number. |
| R10 | Malicious input causes long layouts or huge output | Medium | Medium | `Limits`, time budget, fuzzing (WP-7.2). |

---

## 12. Open decisions

### Answered (2026-12-02)

| ID | Decision | Answer |
|---|---|---|
| D1 | Is the tiered definition of "match" in [§5](#5-what-match-means) acceptable, in particular that graph diagrams are matched on constraints rather than coordinates? | Accepted for the first pass. The owners review results manually to judge whether it is good enough. |
| D3 | Where does the corpus live? | The list of files and the script that pulls them are checked in (`testdata/corpus/manifest.csv`, `tools/corpus/fetch.py`). The files go in a git-ignored directory. Anyone who wants to run the corpus evaluates the list and pulls the files. |
| D5 | May PlantUML be run as a test oracle? | Yes. Running it is fine; copying its source is not. `plantuml` is installed through Homebrew. |
| D9 | Is AI-agent implementation acceptable under the clean-room requirement? | Yes. The owners do a full manual analysis after implementation to confirm the code is clean. |
| D11 | Which PlantUML version is the reference? | Whatever is installed, provided it is 1.2026.1 or later. 1.2026.1 is the version the publisher ships and is the minimum. |
| D4 | Name and Maven coordinates. | Approved for now, provided they fit the publisher's namespace, which they do: group `org.hl7.fhir.uml`, modules `org.hl7.fhir.uml.core` / `.cli` / `.conformance`, package `org.hl7.fhir.uml` ([§6.1](#61-modules)). Reviewed again when socialising. |
| D7 | Fonts. | JDK measurement (`java.awt.Font`, headless) for 1.0 behind `TextMeasurer`; built-in metrics as an opt-in in M7 (WP-7.4). Accepted 2026-12-02. |
| D8 | Unsupported input. | Unknown statements are errors with a line number and no image; unknown or unsupported cosmetic settings are ignored with a warning issue. Accepted 2026-12-02. |
| D12 | Licence of this project. | MIT for now. The manual review after implementation determines whether that stands. |
| D6 | Standard library. | Changed 2026-12-03: `archimate` (both `!include <archimate/…>` and `jar:archimate/…` sprites) and `material` are in 1.0, with the PRE-12 macro subset they need; `C4` stays an error naming the library. [Decision 1300](decisions/1300-standard-library-icons-and-scope.md). |
| D13 | May third-party libraries be read? | Yes, from their own upstream under a compatible licence (Archimate-PlantUML, Material Design Icons SVGs, Open Iconic SVGs); PlantUML's packaged copies stay forbidden. Material is regenerated by a rerunnable utility in `tools/stdlib/`. Attributions in `THIRD-PARTY-NOTICES.md`. 2026-12-03. Amended 2026-12-04 ([decision 1348](decisions/1348-owner-answers-after-m5.md)): material uses Google's icons first and the community Material Design Icons (Pictogrammers, MIT per owner) as a supplement. |
| D14 | End goal of this repository. | A complete pass here; integration (M6) waits until the owners have socialised the result with other committers. 2026-12-03. |
| D15 | Target for the long tail. | The §5 release bar; a stalled long-tail cause is stopped and listed for owner review. 2026-12-03. |
| D10 | Is Salt (1 file) out of scope? Are the C4 standard-library file and any files using fetched URLs acceptable losses? (Archimate and material are no longer losses, D6.) | Yes to all three. Confirmed 2026-12-05 ([decision 1414](decisions/1414-owner-answers-after-m7.md) item 17). |

### Still open (proceeding on the recommendation, provisional)

Reviewed 2026-12-03 (D16): the owners need more work completed before finishing the gate reviews and confirming these; work continues on the recommendations. D6 has moved to the Answered table. D4b is now part of the socialisation discussion (D14).

The owner's instruction of 2026-12-02 was to accept recommendations and continue. D7 and D8 were named explicitly and are in the Answered table. D2, D4b, D6 and D10 were not named; work proceeds on their recommendations so the long-running build is not blocked, but they stay listed here until an owner confirms them. D10 was confirmed on 2026-12-05 and moved to the Answered table. D2 stays reversible behind the `LayoutEngine` interface.

Each needs an answer before the work package that depends on it. Recommendations are what this plan assumes.

| ID | Decision | Recommendation | Needed by |
|---|---|---|---|
| D2 | Graph layout: write our own, or depend on Eclipse ELK (EPL-2.0)? | Our own. ELK would be the only runtime dependency, is several megabytes, and brings a second licence into two Apache-2.0 projects. Keep the `LayoutEngine` interface so the choice can be revisited if R2 materialises. | WP-3.2 |
| D4b | Delivery: a separately released artifact, or source copied into `org.hl7.fhir.core`? | Separate artifact consumed by both projects. The code is written so copying it in stays possible. | WP-6.1 |
