# 1427 Owner answers to the open items of decision 1426

Date: 2026-12-06. Owner answers to items 1 to 9 and 11 to 14 of
[decision 1426](1426-owner-answers-pass-summary.md#owner-confirmation--decisions-still-open). Item 10 (the Linux and
Windows corpus runs) and items 15 and 16 (the clean-room analysis and the licence questions) are owner actions, not
questions, and stay open. Each answer names what the implementing work must do.

**Implementation status:** item 11 by [1429](1429-ci-evidence-and-gate.md), item 13 by [1428](1428-t3-near-miss-band-0001.md); items 3 and 4 by [1431](1431-image-name-case-and-folder-rules.md) (spec) and [1432](1432-implement-image-name-case-and-folder-rules.md); item 12 by [1433](1433-font-metrics-sidecar.md) (re-measured sidecars, an owner-approved change, 2026-12-06); items 7 to 9 by [1430](1430-deadline-and-limits-coverage.md); item 6 by [1434](1434-drawn-warning-texts-reworded.md). Item 14 (per-host baselines): the GitHub runners' baselines `linux-amd64-396675446a4b` and `windowsserver2025-amd64-04b8301a6fee`, from the runs at `1236d074`, approved by the owner and committed (2026-12-06, [1437](1437-font-dependent-t1-across-hosts.md)).

Context: answered on dev `ad8c241e` ("Render Creole backgrounds and improve class member ranking"), after a macOS
corpus run of that commit with unchanged tiers (T0 1,699, T1 1,696, T2 1,658 plus 40 accepted, T3 1,014).

## Decisions

**Image names** (raised by [1417](1417-image-name-clash-spec.md#owner-confirmation-needed), implemented by
[1420](1420-implement-image-name-clash-handling.md))

1. **Across files, the last wins.** Confirmed as implemented: the CLI writes in argument order and the later file's
   image replaces the earlier one, with a warning naming both sources. No change.
2. **Within one source, the last wins.** Confirmed as implemented: the library keeps the last image of a repeated name
   and warns, naming both block lines. The difference from today's publisher (first wins) is called out at
   integration (D14). No change.
3. **Names differing only in case are the same name.** Reverses the proposal of 1417. Image names are compared
   ignoring case (locale-independent, `Locale.ROOT`), so `Flow`, `flow` and `FLOW` clash, and items 1 and 2 apply:
   the last image wins, with the clash warning naming the earlier one. The written file name is the spelling of the
   image that wins. The output is then the same on case-sensitive and case-insensitive file systems. The case-only
   warning of 1420 is replaced by the ordinary clash warning; the spec ([spec/image-names.md](../spec/image-names.md))
   and the `testdata/features/errors/` cases that cover case-only names are updated with it.
4. **Folder names are flattened, but deduplicated.** Reverses the proposal of 1417. Output stays flat (decision 0007),
   but two images whose names differ only in their folder part no longer clash: `@startuml a/x` and `@startuml b/x`
   both survive, under distinct flat names derived from the full name (for example `a_x.svg` and `b_x.svg`). The
   exact derivation (separator, how a derived name that collides with another image's name is resolved, which image
   keeps the plain last segment, if any) is fixed by a spec addendum in the implementing work and recorded there.
   Names that are identical including their folder part still follow items 1 and 2 (last wins).
5. **A folder-only name counts as unnamed.** Confirmed as implemented (stem and unnamed counter). No change.

**Diagnostics** (raised by [1424](1424-diagnostic-wording.md#drawn-warning-texts-that-match-the-oracles-svg-text---owner-decision))

6. **The drawn warning texts are reworded in our own words.** Reverses the recommendation of 1424. The five reviewed
   banners (sequence `/` note-merge deprecation, legacy activity colour, `'skinparam ParticipantPadding' is ignored`
   with its style example, `'skinparam handwritten' is deprecated`, `'end group' is deprecated`), the activity
   opening-brace and multi-line colour notices, and the JSON/YAML invalid-data notice get our own wording. The
   implementing work measures which corpus files and feature cases then differ at T1 (and T2/T3 if the banner size
   changes), records them as per-tier exceptions in `testdata/corpus/baseline/exceptions.md` citing this decision
   (T1 per-tier entries need no new authorisation: this decision is it), edits the baseline in the same change as
   the ratchet requires, re-approves the feature-case snapshots, and updates
   [disclosures.md §4](../handover/disclosures.md#4-reference-tool-output-reproduced-in-code-and-data).

**Layout budget and limits** (raised by [1416](1416-layout-budget-and-limits.md#second-review-round) and
[1423](1423-cli-font-metrics-limits-clock-options.md#follow-ups-for-the-final-docs-pass))

7. **Activity and sequence blocks stop at the block deadline between parse and draw**, as every other family does: a
   block whose deadline has passed when drawing would start is the budget error with no image.
   `GraphBudget1416Test.anActivityOrSequenceParsedInTimeIsDrawnAfterTheDeadline` is inverted.
8. **JSON and YAML over `maxElements` report the limit as an error** (the limit error, no image, a non-zero CLI exit
   status), instead of the invalid-data banner.
9. **Every family reads both `maxOutputChars` and `maxNestingDepth`.** Current-syntax activity, mindmap, WBS, JSON
   and YAML gain `maxOutputChars`; mindmap, WBS, JSON and YAML gain `maxNestingDepth`. Each gets a test at and over
   its limit, and the user guide's error model is updated.

**Cross-platform** (raised by [1419](1419-font-dependent-test-evidence.md) and [1422](1422-t3-near-miss-band.md))

11. **Linux CI collects every module's evidence and still gates.** The CI Maven step becomes
    `./mvnw verify -Dmaven.test.failure.ignore=true`, followed by a step that fails the job when any surefire report
    records a failure or error. Linux CI stays red until the cross-platform work, but its log now holds the
    `FONT-EVIDENCE ` lines of core, CLI and conformance.
12. **The font-metrics sidecar is approved.** A decision record in the implementing work fixes its format and
    location. It stores, per stored text run of the official output, the JDK's width, line height and ascent measured
    on the oracle host, bound to the SVG digest and to the host and font fingerprints. The oracle runner writes it
    (spec sessions only, as today); font-dependent tests on another host read it to tell a font difference from a
    defect. Writing it needs an oracle re-run on the macOS reference host.
13. **The T3 near-miss band is widened to 0.001**, instead of a raster fingerprint. A baseline T3 pass is kept by a
    score that reaches its stored score (or the threshold, without one) minus 0.001. `Scorecard.t3Band`
    (conformance) and `t3_band` in `tools/corpus/merge_scorecards.py` change together, with the shared fixture
    `org.hl7.fhir.uml.conformance/src/test/resources/t3-near-miss-band.json` and the two tests it drives
    (`ScorecardAndCliTest.theNearMissBandIsOneStoredDecimalAndAgreesWithTheMerge`, renamed for the new rule, and
    `test_the_band_is_one_stored_decimal_and_agrees_with_the_java_scorecard`). Context: in the macOS baseline 5
    passing files score in [0.900, 0.901). Replaces the one-stored-decimal rule of 1422.
14. **Per-host baselines: the agent compares, the owner approves, the agent commits.** For each candidate
    `host-baseline-<host id>.json` from a Linux or Windows run, an agent compares the host's results with the macOS
    reference (`compare_hosts.py`) and summarises the differences; after the owner approves, the agent runs
    `merge_scorecards.py --approve-host` and commits the file.

## Still open

- Item 10: the Linux and Windows corpus runs (WP-7.3, the WP-7.4 cross-host gate). The macOS reference run should use
  the same commit, at or after the one that lands the work above that changes output (items 3, 4, 6).
- Items 15 and 16: the owners' clean-room analysis of `docs/handover/` and the licence questions.
- Carried over from 1426: the deferred gate reviews (D16), the stalled long-tail causes (D15), the release (WP-7.7).
