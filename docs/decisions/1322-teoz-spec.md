# 1322 teoz is one engine, and the round 7 sequence spec

Date: 2026-12-03. Status: accepted (plan §8 M5, WP-5.4; D15). Evidence: `docs/spec/sequence.md` section 17 and the sixteen
round 7 case folders under `testdata/features/sequence/`.

## Problem

SEQ-40 (`!pragma teoz true`, 18 corpus files) was planned as "teoz-only syntax added in M5" on the assumption that the
reference tool has a second layout mode. 10 of the 18 files fail T2. It was not known whether the oracle's
configuration honours the pragma.

## Decisions

1. **teoz is not a mode.** All 18 corpus files render identically, modulo ids, with the pragma removed, and the 20
   probes SEQ-40/a-t agree. The renderer accepts `!pragma teoz true|false` and ignores it. No teoz engine, branch or
   option is built. `&` rows and `{a} <-> {b}` arrows are ordinary syntax with the layout rules of section 17.3 and 17.4.
2. **The teoz failures are ordinary causes.** They are tracked with the other 72 files that miss T2 (section 17.2) and
   repaired in the ranked order of section 17.11, not as a separate work item.
3. **Spec-only cases carry no `ours/` snapshot.** Section 17.12 adds 16 folders with `official/` only. The sequence suite's
   snapshot check counts a case without `ours/` as a difference, so the first implementation session that renders them
   must run `./mvnw verify -Dconformance.approve` and review the new `ours/` folders. Until then
   `SequenceSuiteTest.featureProbesStayAboveTheirFloors` reports the missing snapshots.

## Consequences

- WP-5.4 stays open for the repairs. The 95% bar is reachable only at the optimistic end of the estimates (17.11); the
  implementation session re-measures after each repair, no tolerance changes.
- About 12 failing sequence files are unattributed (17.2); an implementation session diffs them after the ranked
  repairs land.
