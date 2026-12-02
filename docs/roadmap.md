# Roadmap

The order of work for replacing PlantUML in the FHIR IG tooling, and what must be true at the end of each stage.

Related: [features.md](features.md) (what, with evidence) · [plan.md](plan.md) (how: architecture, test data, work packages).

Status: **draft for manual review, 2026-12-02.** Only the corpus manifest and fetch script (part of M0) exist.

## At a glance

| Stage | Delivers | Corpus files covered | Cumulative | Depends on |
|---|---|---:|---:|---|
| **M0 Foundations** | Pinned corpus, official renderings, comparison harness, default-look spec | — | — | — |
| **M1 Sequence** | Shared pipeline (preprocessor, text, style, SVG) and sequence diagrams | 785 | 45% | M0 |
| **M2 Trees and flows** | Mindmap, new-syntax activity, JSON/YAML, WBS | 147 | 54% | M1 shared pipeline |
| **M3 Class and object** | Graph layout engine; class and object diagrams | 466 | 81% | M1 shared pipeline; D2 |
| **M4 Remaining graph types** | Component, deployment, use case, state, old-syntax activity | 331 | 100% | M3 |
| **M5 Long tail** | Themes, icons, sprites, teoz syntax, non-Latin text, error parity | (quality across all) | — | M1–M4 as each item needs |
| **M6 Integration** | Core and publisher switched; dependency removed | — | — | M1 for core; M4 for publisher |
| **M7 Hardening and release** | Performance, fuzzing, cross-platform, independent code scan, 1.0 | — | — | M5, M6 |

The one corpus file not covered is the single Salt diagram, which is out of scope.

```
M0 ──► M1 ──┬──► M2 ───────────────┐
            │                      ├──► M5 ──► M7
            ├──► M3 ──► M4 ────────┤
            │                      │
            └──► M6a (core) ───────┴──► M6b (publisher)
```

M2 and M3 can run side by side. The core library can switch after M1 (M6a); the publisher switches after M4 (M6b).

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

Nothing further is needed to start M0.

## Stages

### M0 — Foundations

**Why first.** Nothing can be judged without the official renderings and a way to compare against them.

**Delivers**

- Build scaffold with the clean-room guard rails wired into the build.
- Corpus pinned to commits, with include targets and licences. **Done:** 2,061 of 2,065 survey files pinned, plus 6 include-only files; pulled on demand by `tools/corpus/fetch.py`.
- Oracle runner that produces official renderings locally for the whole corpus, the way the publisher produces them today.
- Comparator, scorecard, ratchet and HTML gallery.
- Measured description of the reference default look.
- The open evidence questions in [features.md §18](features.md#18-items-to-confirm-in-m0) answered.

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

**Delivers:** themes (`plain` first), `monochrome`, OpenIconic and sprites, teoz-only sequence syntax, `newpage`, non-Latin text, error parity on every file the oracle rejects, and the final whole-corpus burn-down. Standard-library support only if decision D6 changes.

**Gate:** the release bar in [plan.md §5](plan.md#5-what-match-means): outcome 100%, content ≥ 99% with every exception listed, geometry ≥ 95% (rule-based) and 100% of invariants (graph), human review of a stratified sample.

### M6 — Integration

**M6a, after M1.** `org.hl7.fhir.core`: `ExampleScenarioRenderer` (two copies) uses the new library; PlantUML removed from core's POMs.

**M6b, after M4.** `fhir-ig-publisher`: `ImageSourceRenderer` uses the new library, keeping its public shape; the global security property and console redirection go away; A/B builds of real IGs compared; PlantUML removed from the publisher POM.

**Gate:** A/B run over the publisher's reference IGs plus the 20 heaviest PlantUML users shows no outcome or content regressions; layout differences reviewed.

### M7 — Hardening and release

**Delivers:** performance check against the oracle, fuzzing, Linux/macOS/Windows run, optional built-in font metrics, support for the owners' manual clean-room and licence analysis, user documentation of supported syntax and known differences, release 1.0.

**Gate:** release bar met; owners' analysis complete; M6b merged.

## Progress tracking

- [features.md](features.md) Status column: per feature.
- `testdata/corpus/baseline/scorecard.json`: per file and tier; only moves forward.
- This table, updated at each gate:

| Stage | State | Gate passed | Notes |
|---|---|---|---|
| M0 | Started | — | Scaffold (WP-0.1) and corpus manifest and fetch script (part of WP-0.2) done |
| M1 | Not started | — | — |
| M2 | Not started | — | — |
| M3 | Not started | — | — |
| M4 | Not started | — | — |
| M5 | Not started | — | — |
| M6a | Not started | — | — |
| M6b | Not started | — | — |
| M7 | Not started | — | — |
