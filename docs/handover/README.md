# Hand-over package for the clean-room analysis

This package supports the owners' manual clean-room analysis of java-uml-renderer (work package 7.5 of
[plan §8](../plan.md#m7--hardening-and-release)). It does not perform that analysis and it does not reach its
conclusion; it gives the reviewers a map, the traceability, and an honest list of everything in the repository that
may need their attention. Decision record: [1407](../decisions/1407-handover-package.md); refreshed by
[1409](../decisions/1409-m7-hardening-round-status.md) and, to the current commit, by
[1426](../decisions/1426-owner-answers-pass-summary.md).

## Why the analysis is needed

The renderer is a clean-room re-implementation: PlantUML's observable output is the target, and its source code is
forbidden input ([plan §2](../plan.md#2-clean-room-rules)). The code was written largely by AI agents. A model may have
seen PlantUML source during training, and instructions cannot rule out recall. The owners accepted this on condition
that they analyse the finished code by hand to confirm it is clean (decision D9, [plan §12](../plan.md#12-open-decisions)),
and that analysis also decides whether the provisional MIT licence stands (decision D12). The safeguards the
analysis can lean on are the spec-first split of sessions, the project's own architecture and names, and the
traceability of every feature to a spec and a test case. This package gathers the evidence for all three.

## What the package describes

| | |
|-|-|
| Repository commit | `f0d703f334ded415a276f2106b352b9cdbe064cd` (branch `dev`, 2026-12-05, "Record the platform information in the committed corpus baseline") |
| Written | 2026-12-05, from `9d67f7c1809199559d99ee7f0446fac0dc20363b`; refreshed the same day to `5dc0b0dd` (decision 1409) and then to the commit above (decision 1426) |
| Must be refreshed | before the owners start, and again after any change to `org.hl7.fhir.uml.*`, `docs/spec/`, `docs/decisions/`, `testdata/features/`, `THIRD-PARTY-NOTICES.md` or `tools/stdlib/` (see [Keeping the package current](#keeping-the-package-current)) |

Everything that was in flight when the package was first written is merged and described here:
cross-platform readiness ([1397](../decisions/1397-cross-platform-readiness.md): host identity, per-image output
digests, `tools/corpus/compare_hosts.py`, the Windows fixes of the oracle runner and the CLI), the last class budget
round ([1406](../decisions/1406-class-budget-review-fixes-3.md): `QualifiedIds`, `LayoutClock`, deadline polling in the
direct class and object parses) and the T3 raster normalisation and threshold binding
([1408](../decisions/1408-t3-raster-normalisation-and-threshold-binding.md)). So is the pass on the owners' answers
of [decision 1414](../decisions/1414-owner-answers-after-m7.md) (records 1415 to 1425, summarised in
[1426](../decisions/1426-owner-answers-pass-summary.md)): the layout-budget error for the other graph families and
`Limits.maxIdChars`, the command line's image numbering and the clash warnings ([spec/image-names.md](../spec/image-names.md)),
the font-evidence test diagnostics and the shared `tools/java-test-support/`, the platform in the committed baseline,
the narrowed T3 band (widened to 0.001 by decision 1428), CLI options, the POM's four licences, the reduced crash report, the error wording policy and the
renamed `PathSegments` and `SpriteMarkupReader`. Still open outside the code: the owner action of decision 1397 (the
Linux and Windows corpus runs, which close WP-7.3 and the WP-7.4 cross-host gate; Linux CI stays red until that
work, decision 1414 item 5), and the owner confirmations listed in decision 1426 that decision 1427 did not settle
(the drawn warning texts of [disclosures.md §4](disclosures.md#4-reference-tool-output-reproduced-in-code-and-data) are
reworded in our own words by decision 1434, under 1427 item 6).

The code is described at package and class granularity, with method names and line anchors at the base commit, so
that small changes do not invalidate the map; line anchors are the first thing to go stale.

## Contents

| Document | What it gives the reviewer |
|-|-|
| [disclosures.md](disclosures.md) | Every clean-room disclosure and provenance statement found in the repository, with pointers and a plain summary of what may need attention; the oracle-execution policy and how it was followed; the places where code mirrors the reference tool's *observable behaviour* rather than a public specification; what this package cannot establish. **Start here.** |
| [code-map.md](code-map.md) | The modules, every package of `org.hl7.fhir.uml.*` (purpose, main classes, size, the specs and decisions that drove it, bundled data), and the tooling under `tools/`. |
| [traceability.md](traceability.md) and [traceability/](traceability/) | Every feature ID of [docs/features.md](../features.md) mapped to its spec sections, feature cases, tests, main code locations, decisions and corpus evidence; coverage figures; the IDs with no code or no test. |
| [licences.md](licences.md) | The third-party works in the jar and in the repository, their licences, where they are, and the open licence questions for D12. |
| [outcome-template.md](outcome-template.md) | A template for the decision record in which the owners record the outcome. |

## How to review

### Suggested reading order

1. [plan §2](../plan.md#2-clean-room-rules) (the rules) and [AGENTS.md](../../AGENTS.md) "Architectural invariants" (how they
   were given to every agent session).
2. [disclosures.md](disclosures.md), sections 1 to 3: what was already disclosed, and the places to look hardest.
3. [code-map.md](code-map.md): the shape of the code, before reading any of it.
4. For each package, in the order of risk given in [disclosures.md §6](disclosures.md#6-where-the-code-mirrors-observed-behaviour-where-to-look-hardest):
   read the spec it was built from (linked from the code map), then the code, using the
   [traceability pages](traceability.md) to go from a feature to its code and back.
5. [licences.md](licences.md) for the D12 decision.

A useful habit when reading a class: open its spec section and its feature cases next to it. Code written from the
spec should be explainable from the spec's numbers and rules; code that does something the spec, the cases and the
stored output cannot explain is the thing to note.

### Reviewer checklist

What to look for in a clean-room analysis of this code base. None of these items proves copying on its own; each is a
reason to look closer and to ask where the knowledge came from.

**Structure and naming**

- [ ] Package, class, method and field names that follow the reference tool's structure rather than this project's
      plan (plan §6.3 lists our packages). The plan's rule is "our own design, our own names".
- [ ] Class decomposition that has no reason in our own design (a class that exists only to mirror another code
      base's split of responsibilities).
- [ ] The two names already raised in review, `SvgPath` and `SpriteSvg`, renamed in decision 1425 to `PathSegments`
      and `SpriteMarkupReader` ([disclosures.md §1.3](disclosures.md#13-the-class-names-svgpath-and-spritesvg-now-pathsegments-and-spritemarkupreader)).

**Comments, strings and constants**

- [ ] Comments that describe *how the reference tool computes* something (its internals), rather than what its output
      looks like. The specs are written to say only the latter.
- [ ] Numeric constants with no measurement behind them: every geometry number should be traceable to a spec section
      that cites a probe case (`docs/spec/*.md` name the probe for each number), to a decision record, or to our own
      design. A constant that is "right" but cited nowhere is worth a question.
- [ ] Message and identifier strings reproduced from the reference tool's output (error texts, SVG attribute names,
      element ids). Several exist and are listed in [disclosures.md §4](disclosures.md#4-reference-tool-output-reproduced-in-code-and-data);
      they come from observed output, but they are the places where text is identical by design.
- [ ] Lists and tables (keyword lists, library names, theme values, skinparam names) whose source is not recorded.

**Algorithmic fingerprints**

- [ ] Special cases, tie-breaks or ordering rules that the specs and stored output do not motivate, especially in the
      graph layout engine, which implements the same published papers as the layout engine family the reference
      tool uses ([disclosures.md §6](disclosures.md#6-where-the-code-mirrors-observed-behaviour-where-to-look-hardest)).
- [ ] Unusual numeric idioms (specific rounding, epsilon values, iteration caps) that look carried over rather than
      chosen.
- [ ] Rules that reproduce an oracle quirk exactly but are recorded as an "empirical fit": check that the fit is
      plausible from the probes and corpus output cited.

**Test data and documentation**

- [ ] Feature-case sources (`testdata/features/**/case.puml`) that look copied from PlantUML documentation examples
      (forbidden input 6); they are meant to be written fresh.
- [ ] Spec text that paraphrases documentation text closely rather than describing measured output.

**Process evidence**

- [ ] Decision records of implementation sessions that say the oracle was run (they should say it was not).
- [ ] Gaps between what a spec says and what the code does that suggest knowledge from elsewhere.

### What the package cannot establish

It cannot prove that no recalled material entered the code. It can show where the knowledge in each part of the code
is *recorded* to come from, and point at the parts where that record is thinnest; the judgement is the owners'. The
limits are spelled out in [disclosures.md §0](disclosures.md#0-what-this-package-cannot-establish).

## Recording the outcome

The owners record the outcome of the analysis in a decision record under [docs/decisions/](../decisions/), with a number
they allocate (the next free number at the time; the plan's acceptance for WP-7.5 is "Owners record the outcome in
`docs/decisions/`"). [outcome-template.md](outcome-template.md) gives a structure: scope and commit reviewed, method,
findings with their disposition, the licence decision (D12), and follow-up. Findings that need code changes go back
to the implementation loop as a WP-7.5 fix round ("fix anything it finds"), each with its own decision record, and
the package is refreshed after them.

## Keeping the package current

The traceability pages and the coverage figures are generated; the other documents are written by hand.

**Generated part.** Four small Python scripts (standard library only, about 900 lines in all) produced the
traceability tables. They are deliberately kept out of the repository, because they are one-off tooling for this
hand-over, not part of the shipped work or its build. A refresh re-creates or reuses them; what they do is fully
described here so that anyone can rewrite them:

1. **Parse the feature grid.** Read every table row of `docs/features.md` whose first cell is an ID
   (`[A-Z]{2,4}-\d+`), keeping the section, the feature text, the evidence and the status.
2. **Collect references.** For every ID: headings of `docs/spec/*.md` under which the ID appears (exactly, or inside a
   range such as `SEQ-01 to SEQ-06` of at most 12 IDs); feature-case folders named `<ID>-*` under
   `testdata/features/*/`, and other case folders whose `case.md` names the ID; test and main Java methods whose
   source names the ID (the enclosing method of the line); decision records that name the ID or a range containing
   it; Java classes named in backticks in the feature row or in a decision paragraph that names only that ID; and
   whether `testdata/corpus/baseline/exceptions.md` names it.
3. **Locate code.** Add the hand-curated locations (a table of ID to file and method, kept with the scripts; it holds
   175 IDs, those whose code cites no ID, mostly in the shared areas written first) and, only where
   nothing else exists, a keyword search of the area's packages for the syntax tokens of the feature row in string
   and pattern literals (marked †).
4. **Write the pages** `docs/handover/traceability.md` and `docs/handover/traceability/NN-<section>.md`, with line
   anchors pointing at method declarations.

The 1409 refresh did not re-run the scripts: no feature ID, case folder or spec heading was added between the two
commits. It re-mapped every line anchor from the old commit to the new one by a line diff of each changed file (76
anchors; one method, `ClassScene.pairKey`, was replaced by the record `ClassScene.Pair`), updated the abridged Status
cells to the feature grid as changed by decision 1409, removed the duplicate rows of SEQ-12, SEQ-13 and SEQ-24 and
recomputed the coverage figures, and added by hand the new classes and tests of decisions 1394 to 1406 and 1397 to
four rows (SEC-02, TXT-01 decisions, OUT-06 and API-06 tests). Those hand-added links are not "named" references in
the sense of the Tests column; they are pointers to the code and tests that changed.

The 1426 refresh did not re-run the scripts either. One feature ID (SRC-12), 16 case folders under
`testdata/features/errors/` and one spec (`docs/spec/image-names.md`) were added between `5dc0b0dd` and the new
commit; they touch only SRC-02 to SRC-04, SRC-12 and ERR-06, whose rows were rewritten by hand with the same columns,
and the coverage figures were recomputed. Every line anchor was re-mapped by a line diff of each changed file (258 of
671 anchors moved; the remapper followed the two renames and the move of `HostIdentity`). Each re-mapped anchor was
compared with the line it pointed at before: 662 hit the identical line, 5 hit the same declaration with a new
signature, and 4 were fixed by hand (`ImageNames.assign`, replaced by `ImageNames.Counter`, and an `ErrorSuiteTest`
comment that became the `KNOWN_DIFFERENT` list). New classes and tests of decisions 1416, 1420 and 1423 were added by
hand to the SRC-02 to SRC-04, SRC-12, ERR-06, API-06 and SEC-02 rows, as in 1409.

On a refresh, re-run steps 1 to 4 at the new commit, look at every row whose code cell changed or became empty,
update the curated table where a method was renamed or moved, update the commit in this README and in
[traceability.md](traceability.md), and re-run the checks below.

**Hand-written part.** Re-read [disclosures.md](disclosures.md) against the decision records added since the base
commit (search them for the keywords in disclosures.md §8), [licences.md](licences.md) against `THIRD-PARTY-NOTICES.md`
and `tools/stdlib/lock/`, and [code-map.md](code-map.md) against the package list and sizes.

## Checks

A link checker (also kept outside the repository) reads every Markdown file of this package and checks:

- every relative link resolves to an existing file or directory;
- every `#Lnnn` line anchor is within the target file;
- every heading anchor into a Markdown file exists;
- every link whose text is `` `Class.method` `` or `` `Class#method` `` points at a Java file that contains that method name;
- every back-quoted repository path (for example `tools/stdlib/gen_material.py`, or a class-path resource such as
  `org/hl7/fhir/uml/text/material/icons.tsv`) exists.

Result at the base commit: 0 broken links or paths (the counts are in [decision 1407](../decisions/1407-handover-package.md)).
Result after the refresh: 0 broken links, line anchors, method names, heading anchors or paths (the counts are in
[decision 1409](../decisions/1409-m7-hardening-round-status.md)). Result after the second refresh: the same, with the
counts in [decision 1426](../decisions/1426-owner-answers-pass-summary.md).
