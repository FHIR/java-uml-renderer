# 1409 Status after the M7 hardening round, and the owner decisions it leaves

Status: the owners answered the questions below in [decision 1414](1414-owner-answers-after-m7.md); the pass that
carried them out, and what is still open, is summarised in [decision 1426](1426-owner-answers-pass-summary.md).

Date 2026-12-05. Documentation session from dev `5dc0b0dd` ("Merge the cross-platform readiness port (decision 1397)").
No application code changed and the oracle was not run. This record summarises the round that followed the owner
answers of [decision 1392](1392-owner-answers-after-m5-round-3.md), records the status documents brought up to date
with it, and collects every question the round left for the owners.

## The round in one paragraph

After decision 1392, T3 gained canvas-size and colour comparison and became a tracked ratchet with a near-miss band
bound to the scorecard's threshold. A class or object diagram over its layout budget now fails with an error instead
of drawing a simpler layout. The class and object parsers find names through indexes and poll the block's deadline.
An opt-in built-in font metrics mode (DejaVu and Liberation data, one licence per resource directory) makes output
independent of the host's fonts. The corpus ratchet became host-aware, with per-image output digests and a tool that
compares two hosts. User documentation and a hand-over package for the owners' clean-room analysis were written. On
the macOS development machine, nothing in the corpus moved except T3, whose numbers moved with the metric.

## Done, blocked, stalled

| Item | State | Record |
|-|-|-|
| T3 composite metric (ink, canvas, colour) | Done; 1,014 of 1,699 cases, 973 of 1,658 rendered files (1,212 under the ink-only metric) | [1393](1393-t3-canvas-and-colour.md), [1398](1398-t3-metric-review-fixes.md) |
| T3 ratchet semantics | Done: pass-flag ratchet; a baseline pass is kept at max(0.895, stored − 0.005) as a reported near-miss; Java and Python bound to the run's `tolerances.t3Pass`; U+200B normalisation before Batik | [1399](1399-t3-ratchet-and-background-fixes.md), [1403](1403-t3-ratchet-semantics.md), [1404](1404-t3-ratchet-parity-and-drift-band.md), [1408](1408-t3-raster-normalisation-and-threshold-binding.md) |
| Class and object layout budget (1392 §3) | Done: the budget error at the `@start` line, no image, one absolute block deadline on the direct and the fallback path; indexed lookups (`DottedTails`, `QualifiedIds`); the parses poll the deadline; ids count against `maxExpandedChars` | [1394](1394-class-layout-budget-error.md), [1400](1400-class-budget-review-fixes.md), [1406](1406-class-budget-review-fixes-3.md) |
| WP-7.4 built-in font metrics | Implemented as an opt-in (`RenderRequest.builtInFontMetrics(true)`); byte-identical across runs, locales, time zones and a `java.base`-only JVM on one host. Gate (identical bytes across hosts): **blocked** on the owner run below | [1395](1395-font-metrics-design.md), [1396](1396-font-metrics-implementation.md), [1402](1402-font-metrics-review-fixes.md), [1405](1405-font-metrics-review-fixes-2.md) |
| WP-7.3 cross-platform run | **Readiness-blocked**: host ids, per-host T2/T3 baselines, per-image digests in both font modes, `tools/corpus/compare_hosts.py` and four Windows fixes are merged. The single unblock step is the [owner action of 1397](1397-cross-platform-readiness.md#owner-action-the-single-unblock-step) | [1397](1397-cross-platform-readiness.md) |
| WP-7.5 hand-over package | Delivered ([docs/handover/](../handover/README.md)), refreshed here to `5dc0b0dd`. The owners' analysis is pending | [1407](1407-handover-package.md) |
| WP-7.6 user documentation | Delivered ([docs/user/](../user/README.md)), corrected here | [1401](1401-user-documentation.md) |
| WP-7.7 release 1.0 | Waits for the owners' review and socialisation (D14) | plan §8 |
| M5 release bar | Met except the owners' visual review of a stratified sample (D16) | [roadmap](../roadmap.md) |

**Stalled long-tail causes (D15), with the owners:** the three width-fit T1 files (`TEHIK-EE/ig-ee-allergy` `sample`,
`hl7ch/ch-vacd` `concept-mappings`, and `tewhatuora/fhir-sdhr` `fhir-sdhr-resource-model`, a partial exception;
[1389](1389-width-fit-rules-implementation-2.md)); the JSON file `HL7/fhir-pacio-adi` `structure`, the one rule-based
T2 failure ([1386](1386-sequence-json-leftovers-spec.md)); the nested-frame ranking (R-D1 with clusters,
[width-fit.md §21](../spec/width-fit.md#21-frame-ranking-sdhr-r-d1-with-clusters-still-not-derived-d15)) that the
SDHR file needs; and two activity `switch` feature cases, a switch inside a branch and a switch with one case
([1385](1385-activity-placement-increment-3.md) probe question 5).

## Corpus at `5dc0b0dd`

Measured in this session with `UML_CORPUS_DIR=<main checkout>/testdata/corpus ./mvnw verify` and a read-only
`python3 tools/corpus/merge_scorecards.py` (exit 0, union equal to the committed baseline):

| Tier | Cases (1,699) | Files with an image (1,658) |
|-|-|-|
| T0 | 1,699 | 1,658 |
| T1 | 1,696; 3 failing (2, plus 1 partial exception) | 1,655 |
| T2 | 1,658 of the 1,659 that are not exceptions, plus 40 accepted graph exceptions; rule-based 900 of 901, graph 718 of 758 including the 40 accepted | 1,617 of 1,618 |
| T3 | 1,014 (59.68 %) | 973 (58.69 %); graph 193 of 758, rule-based 781 of 901 |

## Commits of the round, by decision

First-parent merges on dev from `0eae305d` (decision 1392) to `5dc0b0dd`:

| Decision | Merge | Subject |
|-|-|-|
| 1392 | `0eae305d`, `ab3d64a5` | Owner answers; forbid `mvnw install` in the guardrails |
| 1393 | `06f58309` | T3 canvas-size and colour metric |
| 1395 | `39f0fc2f` | Font-metrics design |
| 1394 | `5bbfdbf1` | Class layout budget error and indexed parser lookups |
| 1398 | `eec7d5ad` | T3 metric review fixes |
| 1396 | `39f0f063` | Opt-in built-in font metrics |
| 1399 | `d3006aa0` | T3 ratchet protection and background fixes |
| 1403 | `9b919f8a` | T3 pass-flag ratchet semantics |
| 1400 | `65c3966c` | Class budget review fixes |
| 1402 | `451f6904` | Font metrics review fixes |
| 1401 | `cd9e47e7` | User documentation |
| 1404 | `6c1e59a0` | T3 ratchet parity and drift band |
| 1405 | `9d67f7c1` | Second font metrics review fixes |
| 1408 | `a7eb7185` | T3 raster normalisation and threshold binding |
| 1406 | `6ce5028d` | Third class budget review fixes |
| 1407 | `80700956` | Hand-over package |
| 1397 | `5dc0b0dd` | Cross-platform readiness port |
| 1409 | this branch | Status documents (below) |

## What this session changed

- **[features.md](../features.md).** Status values verified against code, tests and the feature-case scorecards of a
  run at `5dc0b0dd` before changing them:

  | ID | Before | After |
  |-|-|-|
  | SRC-09 | Not started | In progress: dispatch in `UmlRenderer`; corpus T0 1,699 of 1,699; `CMP-18` and `CMP-19` description cases still recorded gaps |
  | SRC-11 | Not started | In progress: `allowmixing` on the class path; `CMP-18-allowmixing` still a gap |
  | TXT-01 | In progress | Done, with the opt-in built-in metrics |
  | TXT-11 | Not started | In progress: `\|_` tree items in notes and class and object bodies |
  | TXT-16 | Not started | In progress: `<img>` reads nothing and draws `(Cannot decode)` |
  | STY-02, STY-03, STY-06 | Not started | In progress, with the share of feature cases using them that pass T0 to T2 (9 of 11, 15 of 17, 5 of 7) |
  | STY-11 | Not started | In progress: `monochrome` only greys the class spot |
  | STY-12 | Not started | In progress: the deprecation banner in class, object and description diagrams; no jitter |
  | STY-14, STY-15 | Not started | In progress (37 of 41, 36 of 57 cases) |
  | COM-10 | Not started | In progress: every graph family; `LAY-05-left-to-right` passes |
  | OUT-07 | Not started | In progress: the writer emits gradients, shadows, dashes and rounded corners |
  | API-02, SEC-02 | Done for sequence diagrams | Done (every family); SEC-02 records the class and object budget error and the name limit |

  The duplicate rows of SEQ-12, SEQ-13 and SEQ-24 are merged, keeping every decision link of both copies (268 rows
  now). The intro states the manifest's 1,728 distinct fetched diagram files beside the survey's 1,730. Two links to
  `decisions/0002-corpus-triage.md` now point at its renumbered file `0006-corpus-triage.md`.
- **[roadmap.md](../roadmap.md).** Status line, the M5 and M7 progress rows (WP-7.1 to 7.7), the corpus paragraph
  and the stalled causes.
- **[AGENTS.md](../../AGENTS.md).** Status line; test counts measured here; `docs/user/` and `docs/handover/` in the
  layout; the Run section points at the CLI instructions. The `tools/corpus/` row already listed `compare_hosts.py`.
- **[docs/handover/](../handover/README.md).** Refreshed to `5dc0b0dd` (README "Keeping the package current" says
  how): 76 line anchors re-mapped, one replaced method, Status cells and coverage over 268 IDs, the code map's sizes
  and new classes, the new decisions in the disclosures. The licence inventory needed only its commit: no bundled
  work, notice, lock file or POM changed after `9d67f7c1`.
- **[docs/user/](../user/README.md).** The layout budget per decisions 1400 and 1406, the class and object name
  limit, `monochrome`, `handwritten` and `<img>` as the code behaves, and the T3 rerun figures of 1397. The link
  to decision 1397 already resolved, and no page said it was missing.

### Statuses not changed (could not be verified here, or need an owner)

- **ERR-03** stays `Not started`, although six `Issue.warning` sites and `StyleWarning` exist; the user guide says
  the warnings for ignored settings are not built. Whether the existing warnings make it `In progress` needs a
  definition of the feature's scope.
- **TXT-02 to TXT-07, TXT-12, STY-01, STY-04, STY-05, STY-08, STY-09, STY-13** still read "library done in WP-1.x;
  official output pending", which predates M0's stored official output. Each needs its own check of cases and tests.
- **SEQ-*, CLS-*, MM-*, LAY-* rows** read `In progress` with long histories; with sequence T2 762 of 762 several
  may be `Done`, but `Done` needs each row's own feature cases to pass every tier, which this session did not audit.
- **COM-11, COM-12, TXT-17, SRC-10** have no code (unchanged).

## Owner decisions needed

**Layout budget and limits** (decisions 1394, 1400, 1406)

1. Should description, state and legacy activity diagrams drawn directly fail with the budget error like class
   diagrams, instead of drawing a simpler layout with a warning? Their parsers, and the activity, sequence and
   description probes that run before the class parse on every block, do not poll the deadline.
2. The class and object id length limit shares `Limits.maxExpandedChars()` (4 Mi characters). Keep it, give it its
   own `Limits` field, or change the value?
3. When the description parser errs and the class parser fails on a size limit inside `descriptionBlock`, the
   description error is reported. Should the limit failure win there, as it does on the activity fallback?

**Cross-platform** (decision 1397)

4. Run the single owner action: the corpus in both font metrics modes on one Linux and one Windows machine at the
   same commit as a macOS reference, then bring back the result folders. This closes WP-7.3 and the WP-7.4 gate.
5. Plain `./mvnw verify` on `ubuntu-latest` CI is red (70 core tests in 19 classes and 17 conformance assertions,
   5,482 of 5,521 snapshots, pin macOS font metrics). Choose among: 1. a pinned font host in a container; 2. a macOS
   CI job; 3. font-pinned tests in built-in mode; 4. skip font-dependent tests unless the JDK's font fingerprint is
   the documented host's (3 and 4 combine).
6. The committed `scorecard.json` has no host id; it is matched by raster host, oracle version and oracle fonts.
   Approve a same-host `merge_scorecards.py --approve` that writes `oracle.host` into the committed baseline, so the
   ids decide from then on? Per-host baselines (`--approve-host`) also need the owners' review before they are
   committed.

**T3** (decision 1408)

7. The drift band: a baseline pass is kept down to max(0.895, stored − 0.005). A genuine regression of up to 0.005
   on any of the 19 baseline images scoring in [0.900, 0.905) can fall below 0.90 without the suite ratchet failing
   (the merge reports it as `RETAINED-NEAR-MISS` and approval needs `--retire-near-miss`). Keep the band, or narrow it
   now that the one observed drift is explained?

**Built-in font metrics** (decisions 1395, 1396, 1401, 1402)

8. Is the library API sufficient for the first release, and should the CLI expose built-in metrics (and limits or a
   fixed clock, which are also API-only)?
9. Are other faces or scripts needed beyond the generic aliases and fixed fallbacks?
10. Should the opt-in scorecard get a long-term oracle-parity target (it is a diagnostic today: T2 836, T3 177)?
11. Should the POM's `<licenses>` list the licences of bundled data, beyond the comment above the MIT entry
    (to be settled with the publishing setup, M6)? The `Math` transcendental audit of 1396 waits for the cross-host
    run and needs no decision unless that run shows a drift.

**Hand-over and licences** (decision 1407; [docs/handover/disclosures.md](../handover/disclosures.md),
[licences.md](../handover/licences.md))

12. About a dozen error message texts (`Syntax Error?` in 29 places) are the oracle's verbatim, while
    spec/errors.md and decisions 1328 and 1332 say our messages are in our own words. Reword the messages, or amend
    the statement?
13. Keep the committed crash-report SVG `testdata/features/activity/ACT-04-switch/official/i.svg` (a stack trace
    naming the reference tool's internal classes), or replace it with the error status only?
14. Rename `SvgPath` and `SpriteSvg` (1317, disclosed in 1348)?
15. Keep the seven probe-only entries of the `@start` kind list and the three model-summary names of the standard
    library list?
16. The licence questions of [licences.md](../handover/licences.md#open-questions): whether MIT stands (D12), the
    font data under two font licences, brand logos in the community Material set, Apache-2.0 attribution inside
    community icons, the committed oracle output (5,780 SVG files), the corpus (130 of 232 source repositories state
    no licence) and the verbatim Archimate `.puml` files.

**User documentation** (decision 1401)

17. Resolve the image-name clash (needs a spec session), confirm D10 (Salt, C4 and URL includes as losses), decide
    where the guide is published, and whether plan §10's definition of done should require updating `docs/user/`.

**Cross-host comparator** (decision 1413)

18. Fix the residual gaps the fifth review round of `tools/corpus/compare_hosts.py` left open before the owners run
    the Linux and Windows corpus gate (item 4)? They are listed in
    [1413](1413-preserve-parser-limits-and-validate-gate-evidence.md#known-residual-gaps-after-the-fifth-review-round):
    (1) both bundles can omit the same expected image and still meet WP-7.4, because the baseline completeness check
       compares case keys only; (2) `--digests-a`/`--digests-b` can silently replace digest manifests already in a
       result directory, and the help describes the option for scorecard files only; (3) contradictory tier
       evidence (aggregate T1 flipped on both sides, per-image T1 unchanged) is accepted; (4) `merge_scorecards.py`
       `load_union` accepts duplicate JSON keys, which the real writer cannot produce; (5) two validation branches
       have no test that fails without them, and the default expected-cases file is handled inconsistently.

**Deferred gate reviews** (D16): the M5 stratified visual review and the M3/M4 reviews in
`testdata/corpus/baseline/review/` remain with the owners.

## Validation

- Plain `./mvnw verify` (Maven 3.9.11, Microsoft JDK 21.0.6 targeting Java 17, macOS 27.2.1 aarch64) at `5dc0b0dd`:
  `BUILD SUCCESS`; core 1,135 tests (17 skipped), CLI 7, conformance 134 (12 skipped). With the corpus
  (`UML_CORPUS_DIR` set): the same counts with 1 skipped in core and 1 in conformance, `BUILD SUCCESS`.
- Re-measured at the merge of decisions 1410 to 1412 (`4a4dc344`): plain `./mvnw verify` `BUILD SUCCESS`; core 1,152
  tests (17 skipped in a checkout without the corpus, 1 where `testdata/corpus/src/` exists), CLI 7, conformance 138
  (12 skipped). With the corpus: core 1,152 (1 skipped), conformance 138
  (1 skipped), `BUILD SUCCESS`. `merge_scorecards.py` exit 0 with unchanged numbers (T0 1699, T1 1696, T2 1658 plus
  40 accepted, T3 1014 of 1699). The Python suites (`test_merge_scorecards`, `test_compare_hosts`,
  `test_oracle_common`, `tools/review`) pass. These are the counts AGENTS.md now quotes. Decisions 1410 to 1412
  add the owner questions: parts bound versus a dedicated Limits field, wide class spot-letter clipping in
  built-in mode, and the legacy-baseline host gap.
- `python3 tools/corpus/merge_scorecards.py` after the corpus run, read-only: exit 0, numbers above. The official
  output was reached through a temporary symbolic link, removed afterwards.
- A link checker kept outside the repository checks relative links, `#L` line anchors (and, where the link text
  is `Class.method`, that the method's name is on that line), heading anchors and back-quoted repository paths. It
  reproduced the counts of decision 1407 on the original package with 0 failures before it was used here. Results
  on the final branch:
  - `docs/handover/` (22 files) and this record: 0 broken; 3,667 links, 671 line anchors (586 of them with a
    `Class.method` text), 38 heading anchors, 107 back-quoted paths (2 git-ignored paths only counted).
  - `docs/user/` (20 files): 0 broken; 203 links, 42 heading anchors, 19 paths.
  - `docs/features.md`, `docs/roadmap.md`, `AGENTS.md`: 0 broken; 456 links, 8 heading anchors, 47 paths (13
    git-ignored paths such as `scratch/` only counted).
  - The path check covers back-quoted paths under the repository's top-level folders and class-path resources; its
    count is lower than 1407's 176 because it skips paths written with placeholders or ellipses.
