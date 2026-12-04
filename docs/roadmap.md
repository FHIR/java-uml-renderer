# Roadmap

The order of work for replacing PlantUML in the FHIR IG tooling, and what must be true at the end of each stage.

Related: [features.md](features.md) (what, with evidence) · [plan.md](plan.md) (how: architecture, test data, work packages).

Status: **2026-12-03.** M0–M4 are implemented; their gate reviews are deferred by the owners until more work is complete (D16). M5 is in progress. Integration (M6) is out of scope for this repository until the owners have socialised a complete pass (D14). See [decision 1300](decisions/1300-standard-library-icons-and-scope.md).

## At a glance

| Stage | Delivers | Corpus files covered | Cumulative | Depends on |
|---|---|---:|---:|---|
| **M0 Foundations** | Pinned corpus, official renderings, comparison harness, default-look spec | — | — | — |
| **M1 Sequence** | Shared pipeline (preprocessor, text, style, SVG) and sequence diagrams | 785 | 45% | M0 |
| **M2 Trees and flows** | Mindmap, new-syntax activity, JSON/YAML, WBS | 147 | 54% | M1 shared pipeline |
| **M3 Class and object** | Graph layout engine; class and object diagrams | 466 | 81% | M1 shared pipeline; D2 |
| **M4 Remaining graph types** | Component, deployment, use case, state, old-syntax activity | 331 | 100% | M3 |
| **M5 Long tail** | Themes, icons, sprites, teoz syntax, non-Latin text, error parity | (quality across all) | — | M1–M4 as each item needs |
| **M6 Integration** *(deferred, D14)* | Core and publisher switched; dependency removed. Not done here: waits for the owners to socialise a complete pass | — | — | Owners' socialisation |
| **M7 Hardening and release** | Performance, fuzzing, cross-platform, independent code scan, 1.0 | — | — | M5 |

Accepted losses (D10): the single Salt diagram, the single C4 standard-library file, and files that include URLs (rejected with the publisher's error).

```
M0 ──► M1 ──┬──► M2 ───────────────┐
            │                      ├──► M5 ──► M7
            ├──► M3 ──► M4 ────────┤
            │                      │
            └──► M6a (core) ───────┴──► M6b (publisher)
```

M2 and M3 can run side by side. M6 is deferred (D14): the end goal here is a complete pass to the [plan §5](plan.md#5-what-match-means) release bar (D15), which the owners then socialise with the other committers.

No dates are given. Relative size, for planning: M0 medium · M1 large · M2 medium · M3 very large · M4 large · M5 medium · M6 small · M7 medium. M3 is the stage most likely to overrun ([plan.md](plan.md) risk R2).

## Before anything starts

Answered on 2026-12-02 (details in [plan.md §12](plan.md#12-open-decisions)):

- **D1** — the tiered definition of "match" is accepted for the first pass; the owners review results manually.
- **D3** — the corpus file list and pull script are checked in; the files themselves are git-ignored. Done: see [testdata/corpus](../testdata/corpus/README.md).
- **D5** — PlantUML may be run; its source may not be copied.
- **D9** — AI-agent implementation is accepted; the owners do a manual clean-room analysis after implementation.
- **D11** — the reference is the installed PlantUML, version 1.2026.1 or later (the version the publisher ships is the minimum).
- **D12** — MIT licence for now; the manual review decides whether it stands.
- **D4** — names approved for now: Maven group `org.hl7.fhir.uml`, modules `org.hl7.fhir.uml.core` / `.cli` / `.conformance`, Java package `org.hl7.fhir.uml`. Reviewed again when socialising.

Answered on 2026-12-03 ([decision 1300](decisions/1300-standard-library-icons-and-scope.md)):

- **D6 changed.** `archimate` (both `!include <archimate/…>` and `jar:archimate/…` sprites) and `material` are in 1.0, with the macro subset they need; `C4` stays an accepted loss.
- **D13.** Third-party libraries may be read from their own upstream under a compatible licence; PlantUML's packaged copies stay forbidden. Material icons are regenerated from Google's SVGs by a rerunnable utility in `tools/stdlib/`. Attributions live in `THIRD-PARTY-NOTICES.md`.
- **D14.** Integration into core and the publisher is not done here; it waits for the owners to socialise a complete pass.
- **D15.** M5 drives to the plan §5 release bar; a stalled long-tail cause goes to the owners for review.
- **D16.** Gate reviews (exception lists, M3/M4 visual review, the 6 px same-rank tolerance, D2, D10) are deferred until more work is complete.

## Stages

### M0 — Foundations

**Why first.** Nothing can be judged without the official renderings and a way to compare against them.

**Delivers**

- Build scaffold with the clean-room guard rails wired into the build.
- Corpus pinned to commits, with include targets and licences. **Done:** 2,061 of 2,065 survey files pinned, plus 6 include-only files; pulled on demand by `tools/corpus/fetch.py`.
- Oracle runner that produces official renderings locally for the whole corpus, the way the publisher produces them today.
- Comparator, scorecard, ratchet and HTML gallery.
- Measured description of the reference default look.
- The open evidence questions in [features.md §18](features.md#18-items-settled-in-m0) answered.

**Gate**

- Oracle compared with itself scores 100% at every tier.
- The oracle's success and failure counts are reconciled with the survey report (1,625 clean of 1,730 in-process; 1,797 images in-publisher).
- A human reviews the tolerances.

### M1 — Shared pipeline and sequence diagrams

**Why next.** Sequence is 45% of the corpus, its layout is rule-based so it can be matched closely, and it is the only diagram type the core library generates itself. It also forces every shared layer into existence: preprocessor, text, styling, furniture, SVG writer, API.

**Delivers:** features SRC, PRE-01…08 and 13, TXT (core), STY (core), COM, SEQ-01…38, OUT, API, ERR, SEC.

**Gate**

- 785 corpus sequence files: outcome 100%, content ≥ 99%, geometry ≥ 90%.
- ExampleScenario suite: 100% at all three tiers.
- API is thread-safe, silent, and performs no I/O.

**Unlocks:** M6a — `org.hl7.fhir.core` can drop PlantUML.

### M2 — Trees and flows

**Why here.** Three small families with self-contained layouts and no dependency on the graph engine. Good parallel work while M3 is under way.

**Delivers:** MM, WBS, ACT, JSN, and `<style>` blocks (STY-07).

**Gate:** 147 files (91 mindmap, 50 activity, 5 JSON/YAML, 1 WBS): outcome 100%, content ≥ 99%, geometry ≥ 90%.

### M3 — Graph layout engine, class and object diagrams

**Why here.** The graph engine is the critical path for the remaining 46% of the corpus. Class diagrams are its largest user and exercise most of it: rank constraints, direction hints, hidden edges, edge and end labels, all three line types, packages.

**Delivers:** LAY-01…09, 11, 12, 14, 16, 17; one-level clusters; CLS; OBJ; gradients and inline styles.

**Gate**

- 466 files (372 class, 94 object): outcome 100%, content ≥ 99%, layout invariants ≥ 95%.
- Layout is deterministic and time-bounded.
- Human review of 30 class and 15 object diagrams side by side with the official renderings.

### M4 — Component, deployment, use case, state, old-syntax activity

**Why here.** Same engine, plus the two hard additions: containers nested to any depth and a library of some twenty element shapes.

**Delivers:** LAY-10, 13, 15; CMP; STA; ACO; `allowmixing`; the survey's 26 unclassified files.

**Gate**

- All remaining corpus files (331): outcome 100%, content ≥ 99%, layout invariants ≥ 95%.
- Human review of 30 component diagrams and all state diagrams.

### M5 — Long tail

**Delivers:** themes (`plain` first), `monochrome`, OpenIconic and sprites in every family, teoz-only sequence syntax, `newpage`, non-Latin text, standard-library support for `archimate` and `material` (D6, with the macro subset they need and the `tools/stdlib/` generator), error parity on every file the oracle rejects, and the final whole-corpus burn-down. Known shared causes to take first: OpenIconic (largest class/object T1 cause), Creole legend-table spacing (class, description, object T1), and the same-rank layout constraint (most graph T2 misses).

**Gate:** the release bar in [plan.md §5](plan.md#5-what-match-means): outcome 100%, content ≥ 99% with every exception listed, geometry ≥ 95% (rule-based) and 100% of invariants (graph), human review of a stratified sample.

### M6 — Integration

**Deferred (D14).** Kept as the starting point for the owners' socialisation; not worked in this repository.

**M6a, after M1.** `org.hl7.fhir.core`: `ExampleScenarioRenderer` (two copies) uses the new library; PlantUML removed from core's POMs.

**M6b, after M4.** `fhir-ig-publisher`: `ImageSourceRenderer` uses the new library, keeping its public shape; the global security property and console redirection go away; A/B builds of real IGs compared; PlantUML removed from the publisher POM.

**Gate:** A/B run over the publisher's reference IGs plus the 20 heaviest PlantUML users shows no outcome or content regressions; layout differences reviewed.

### M7 — Hardening and release

**Delivers:** performance check against the oracle, fuzzing, Linux/macOS/Windows run, optional built-in font metrics, support for the owners' manual clean-room and licence analysis, user documentation of supported syntax and known differences, release 1.0.

**Gate:** release bar met; owners' analysis complete. (M6b is no longer a precondition here, D14.)

## Progress tracking

- [features.md](features.md) Status column: per feature.
- `testdata/corpus/baseline/scorecard.json`: per file and tier; only moves forward.
- This table, updated at each gate:

| Stage | State | Gate passed | Notes |
|---|---|---|---|
| M0 | Done | Review deferred (D16) | Corpus, oracle runner, comparator, scorecard and ratchet in place |
| M1 | Implemented | Review deferred (D16) | Sequence corpus T0 761/761, T1 760, T2 679 (2026-12-03) |
| M2 | Implemented | Review deferred (D16) | Mindmap T1 91/91; activity T1 52/53, T2 33/53; JSON/YAML/WBS T1 6/6 |
| M3 | Implemented | Review deferred (D16) | Class family (class, object and the 51 component/seq/usecase files the oracle draws as class) T0 484/484, T1 416, T2 387; same-rank tolerance 6 px awaiting review |
| M4 | Implemented | Review deferred (D16) | Description T0 243/248 (5 stdlib files), T1 210, T2 190; state T1 11/15 |
| M5 | In progress | — | Themes (WP-5.1) done; stdlib now in scope (D6); burn-down to the §5 bar (D15) |
| M6a | Deferred (D14) | — | Waits for owners' socialisation |
| M6b | Deferred (D14) | — | Waits for owners' socialisation |
| M7 | Started | — | Fuzzing and timing (WP-7.1/7.2) rerun on the state and legacy renderers and everything added since ([decision 1347](decisions/1347-fuzzing-and-timing-round-2.md)): 5 defects fixed, corpus 2.1 s cold and 0.8 s warm in one JVM, no file over 14 ms warm; cross-platform (WP-7.3) and the independent scan still open |
