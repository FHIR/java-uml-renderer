# 1392 Owner answers after the third M5 run

Date: 2026-12-05. Owner answers to the questions at the end of the third M5 orchestration (decisions 1371–1391).

## Decisions

1. **The 95% rule-based T2 bar is measured across all rule-based files, not per family** (settles 1348 §3). The
   current figure is 900 of 901 (99.9%). Per-family figures are still reported for information.
2. **T3 is a tracked ratchet, not a pass/fail gate** (decision 1371). Graph diagrams are matched on constraints
   (D1), so a T3 gate would restate D1. The metric gains canvas-size and colour comparison, which closes the open
   item in decision 1391. The ratchet keeps its documented raster host.
3. **A class diagram rendered directly that exceeds its layout budget fails with a clear error issue and no image.**
   This matches the fallback path, D8 and the untrusted-input rule. No simplified drawing is produced.
4. **Stale local snapshot jars removed.** `~/.m2/repository/org/hl7/fhir/uml/` was deleted on 2026-12-05. Agents
   do not run `./mvnw install`. It is not a documented command, and a `-pl` build without `-am` would pick up stale
   jars.
5. **Process slips left in history.** Commit `48408e7f` lacks the agent `Co-Authored-By:` trailer, and `aeaf1019`
   has a garbled first bullet. History is not rewritten; this record notes them.
