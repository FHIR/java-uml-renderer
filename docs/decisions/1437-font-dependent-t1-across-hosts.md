# 1437 — Font-dependent T1 differences across hosts

Status: accepted (2026-12-06, owner answers)

## Context

The first complete cross-host corpus runs (decision [1436](1436-host-runs-on-github-runners.md); macOS reference,
Linux and Windows GitHub runners, all at `36995a0f`) failed three of the four comparisons of
[1397](1397-cross-platform-readiness.md) on T0/T1 differences, although no difference pointed at a renderer defect:

| Comparison | T0/T1 differences | Our SVGs |
|-|-|-|
| Linux, jdk | 2 | differ (fonts differ, as expected) |
| Windows, jdk | 2 | differ (as expected) |
| Linux, builtin | 52 | **byte-identical** with macOS (all 1681) |
| Windows, builtin | 0 — PASS, gate met | byte-identical (all 1681) |

All 56 differences come from diagrams whose structure depends on text width. 55 scale the drawing to a fit
(`scale 600 width`, `scale max 800 width`, `scale 320 width` and `height`, ...): the fit factor depends on the natural
width, so the scaled font sizes (22.5 vs 22.6 pt) and dash patterns (1.68 vs 1.681) differ in the last digit, and T1
compared them exactly. One uses `skinparam maxmessagesize`, so the Linux oracle wraps a message differently. In
builtin mode our output is identical everywhere; the differences sit in each host's oracle output, against which T1 is
scored. Every font-dependent test failure on the two runners read `fontClassification=font-difference` (195 Linux,
200 Windows). The runs also found one real defect, Windows-only: `ScorecardAndCliTest` built fixture paths by
replacing `/`-separated strings, which never matched Windows paths.

## Decision

The owners chose (2026-12-06):

1. **Tolerate fit scaling at T1.** In a diagram whose effective source scales the drawing to a fit, T1 compares font
   sizes and dash patterns within the rounding one common fit ratio introduces. Words, colours, styles, links and
   objects still match exactly. The rule is additive: every pass of the original T1 comparison stays a pass. A
   ratio other than 1 needs independent evidence — corresponding strokes paired by role (owner, shape, fill, paint,
   solid or dashed) and both fitted roots landing on the fit target after DPI — and stays within `1/1.18 .. 1.18`.
   Directives come from the effective preprocessed diagram, not from note or other text bodies; fixed factors and an
   unreduced `max` keep the original comparison. The full rule and its one residual limit (a uniform change of
   fonts, strokes and dashes whose fitted root still lands on the target is indistinguishable from a fit change; T2
   and T3 still see the geometry) are in [scale.md §7 item 6](../spec/scale.md).
2. **Judge the WP-7.4 built-in gate on our bytes and T0.** `compare_hosts.py` in builtin mode, between two distinct
   hosts, tolerates a T1 difference in a case that has images, whose SVGs are byte-identical on both hosts and whose
   T0 agrees. Such differences are reported in their own section ("tolerated because our SVGs are byte-identical on
   both hosts") and in the JSON field `t1ToleratedIdenticalBytes`; `t0t1Rule` says which rule applied. Identical
   bytes show only that our output matched: the difference lies in the oracle output or the comparator input. T0
   differences, differing bytes and images on one side only still fail. jdk mode and same-host comparisons keep the
   strict rule.
3. **Fix the Windows test** with paths built from `Path` elements.

Consequences:

- Corpus suites on Windows, which copy oracle output when they cannot create links, now pass the corpus source path
  to the comparator, so T1 and T2 get the same source hints there as with links on macOS and Linux. Windows T2 results
  can change with it (for example a declared `left to right direction` now sets the rank axis): intended consistency.
- The macOS baseline gained one T1 pass in the first implementation round (TEHIK-EE `ig-ee-allergy` `sample`,
  T1 1647 to 1648 of 1699) and was re-approved; the final rule matches that baseline exactly. That gain is caused by
  our layout (its owner note stays in the review viewer under layout and T3): the tolerance is cause-agnostic.
- `maxmessagesize` wrapping differences remain T1 differences in jdk mode. None occurred in jdk mode; the one in
  builtin mode is tolerated by rule 2.

## Verification

- Replaying all 10,086 archived SVG pairs of the three hosts: all 55 scale cases pass T1 on both sides of each
  comparison; the Linux builtin `authorization.plantuml` wrapping difference remains (tolerated by rule 2).
- `compare_hosts.py` on the archived results: Linux builtin PASS, gate met, 52 tolerated; Windows builtin PASS, gate
  met; the jdk comparisons still failed on the old T1 only (their two cases each pass with rule 1).
- macOS corpus run at the final branch: all 1699 cases and image tiers equal the committed baseline. Merged dev
  (`b9eb84dc`): `core` 1352 tests, `conformance` 181 tests (from 163), no failures; `test_compare_hosts.py` 69 tests.
- Reviews: two independent passes (Sol 6.2, Opus 5.5) on both changes, two rechecks of the comparator; every finding
  was fixed or recorded as the residual limit above.
- **Cross-host runs at `1236d074`** (macOS reference by the owner; Linux and Windows GitHub runners, run
  `47722462599`): all four comparisons PASS. Linux and Windows jdk: T0/T1 identical on 1699 cases (T2 differs in 10
  and 59 files, all where our SVGs differ). Linux and Windows builtin: all 1681 images byte-identical with macOS,
  WP-7.4 cross-host gate met (Linux with the one `maxmessagesize` T1 difference tolerated). The merge check passes on
  every host; `ScorecardAndCliTest` no longer errors on Windows; every font-dependent test failure on the runners
  reads `font-difference` (194 Linux, 198 Windows).
- **Per-host baselines (decision 1427 item 14):** approved by the owner and written with
  `merge_scorecards.py --target <runner results> --approve-host` as `testdata/corpus/baseline/hosts/`
  `linux-amd64-396675446a4b.json` (T1 1648, T2 1650, T3 804) and `windowsserver2025-amd64-04b8301a6fee.json`
  (T1 1648, T2 1609, T3 657). Both are GitHub runner images: an image update that changes fonts gives a new host id.
