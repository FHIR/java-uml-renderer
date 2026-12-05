# 1420 Implement image-name clash handling

Date 2026-12-05. Implements the library and CLI contract in [spec/image-names.md](../spec/image-names.md) and
[decision 1417](1417-image-name-clash-spec.md), from the spec and its stored official output.

## Implementation

- `BlockSplitter` reads the declared name after the start token's first space or tab. The token can contain text
  attached to the keyword. Name cleaning and suffix formatting keep the existing rules.
- A per-source `ImageNames.Counter` gives each block its first image name before rendering and advances by the
  number of images produced before clash handling. It counts at least one per complete block, including failures
  and skips. The sequence and data conformance paths use the same counter and record the surviving file names.
- `UmlRenderer` keeps the last image of each exact name at that image's position in source order. It uses the
  producing blocks' start lines for the warnings. The case-only warning names the first surviving spelling.
  The CLI tracks successful writes by name and warns on matches from another source. It writes images in
  argument order.
- The errors spec pointed to the old naming rule in decision 0007, and the sequence spec gave the named block's
  suffixes as the general rule. Both now point to the shared naming spec.
- The five owner confirmations in decision 1417 remain open. They cover CLI precedence across inputs,
  precedence within a source, case-only clashes, flattened folder names and the folder-only counting rule.

## Verification

On 2026-12-05, at base `08acf630`, on macOS arm64 with JDK 21.0.6 and Maven 3.9.11. The focused baseline runs
reproduced the start-token, page-count, exact and case-only warning failures. The passing tests cover page counts
for named and unnamed blocks, zero-image and internal failures, last-wins content and position, warning precedence
and lines, and CLI write order and warnings.

All 16 image-name cases pass T0 and T1. The error suite measures 119 cases and 109 T0 passes. Decision 1417's
proposed floor of 110 was an arithmetic error (102 previous T0 passes plus seven fixes is 109). The ten T0
differences are the existing C4 include, eight undrawn diagram kinds and the DOT error line. The floor is 109.
The error suite renders these cases into its target directory and has no checked-in `ours/` snapshots.

A CLI probe of `newpage` between two class declarations reported `Syntax Error?` on line 3 with no SVG. The
user guide now gives both this result and the stored PlantUML observation from the naming spec. Class rendering
changes remain a follow-up.

The full `./mvnw verify` passed with 1,164 core tests (17 skipped), 10 CLI tests and 140 conformance tests
(12 skipped). The feature evidence is in `org.hl7.fhir.uml.conformance/target/conformance/scorecard-features-errors.json`.
The corpus and SVG digests are checked by the integration run. This package uses stored oracle output only.

## Follow-ups for the final docs pass

- Update `docs/features.md` for SRC-02 (start token and two new cases), SRC-03 (the shared image counter), SRC-04
  (five page-count cases), SRC-12 (new implemented row, six clash cases, no corpus use), and ERR-06 (three new
  failure cases).
- Add `docs/spec/image-names.md` to the handover code map and traceability. Record D10's confirmation in the
  plan's decisions table during the final docs pass. The user guide already records it.
- Keep the class `newpage` difference, the oracle runner's duplicate base-name reporting, the Linux case-only
  observation and the publisher integration notes from decision 1417 as follow-ups.

## Review fixes

- The CLI now retains the latest successful write of every exact spelling. It prefers an exact match from another
  source and otherwise names the earliest retained case-only match from another source. It compares normalised
  absolute paths and preserves the original argument spelling in messages. Replacement warnings follow successful
  writes. Five CLI tests reproduce the previous diagnostics and check the corrected behaviour.
- Conformance tests check that skipping another diagram kind, a preprocessing error, a sequence-rendering exception
  or a renderer error consumes one number for each unnamed block. The parser and source probes document why they can
  use a count of zero today.
- The naming spec now states that the warning names include `.svg` and describes CLI matching after a write succeeds.
  The user guide attributes the corpus comparison to the conformance suites. A read-only dispatch probe checked all
  761 scored sequence sources from the committed baseline through `UmlRenderer` and ran the eight errors through
  `SequenceSuite.renderSource`. Each direct render succeeded and wrote one image. The public renderer reported
  `Syntax Error?` for `actor-sequence.plantuml` at line 12.

Review verification used base `f58f3716` on the same macOS arm64, JDK 21.0.6 and Maven 3.9.11 toolchain.
The full `./mvnw verify` passed with 1,164 core tests (17 skipped), 15 CLI tests and 142 conformance tests
(12 skipped). The error suite remained at 109 of 119 at T0, and all 16 naming cases passed T0 and T1.
No feature snapshots changed.
