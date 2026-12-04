# 1327 Non-Latin text: blank runs, guillemets, zero-width characters, en dash, NBSP syntax

Date: 2026-12-03. Implementation session (WP-5.5), from [spec/text-nonlatin.md](../spec/text-nonlatin.md) section 14 (spec
session 49aaba5; 26 probes `testdata/features/text/TXT-13-*`). Related: [0011](0011-text-model-and-layout.md),
[1316](1316-scorecard-coverage.md), [1318](1318-creole-table-implementation.md).

Corpus (baseline 2026-12-03 before, after): T0 1678 / 1678, T1 1604 / **1615**, T2 1486 / 1486 of 1681. The ratchet
baseline moves forward by exactly those 11 files (listed in spec 14.1); no file dropped a tier. The 26 probes have `ours/`
snapshots; 21 equal the stored output at T0-T2.

## Decisions

1. **No text of plain spaces is ever written (`SvgWriter`).** The stored output holds 269 NBSP-only texts and none of plain
   spaces, so the serializer writes a `TextRun` of ASCII spaces only as that many NBSPs. This is one rule instead of one
   per family and makes the existing `edgeSpaces`/`blank()` runs right. Three unit tests of the sequence suite had pinned a
   plain space (`"> </text>"`) and now pin the NBSP.
2. **Which blank runs are drawn is the family's choice, how they look is not.** `TextDrawing` keeps emitting a blank run
   when the oracle does. The description scene drops a blank run only on a line with no ink; a link (an `Anchor`) now
   counts as ink (it did not, which is why `agent "  [[u t]]"` lost its two NBSPs). In a name of several lines an empty
   line is one NBSP and a line of spaces is that many NBSPs (`rectangle "   \l"`: 3 and 1); a label of spaces only
   still draws nothing (corpus `bvdh`, `ch-emr`).
3. **Blank rows of a class body.** One NBSP at the member x, **only when something follows** (a member or a separator);
   trailing blank rows draw nothing (corpus `EEHRxF` dispense and `fhir-cow-ig` group-* would regress otherwise). Not
   done for object diagrams (`plain`), which the corpus does not show.
4. **Monospace runs.** Interior spaces of a `""x""` run are NBSP in `TextDrawing` (the run is already trimmed).
5. **Guillemets: `text/Guillemets` is the one normaliser, called by every family, not by `CreoleParser`.** `TXT-19-escapes`
   (an older, committed expectation) pins that `parseLabel("<<svc>> stays")` keeps the brackets, because a stereotype is
   not text; so callers convert: `LinkDrawing`, `EntityBox`, `ClassScene` (package title), `NoteBox`, `SeqText` (every
   sequence label and note), `SequenceLayout` (head names), `DescriptionScene` (names, titles). The pair rule is
   `<<`, no angle bracket, `>>`; the leftmost closed pair converts (`<<a <<n>> b>>` is `<<a «n» b>>`,
   `<<<t>>>` is `<«t»>`); one space just inside each side is dropped when the text is longer than that space
   (`<< >>` is `« »`). A stray `>>` is left as written (`List<Integer>>` was damaged before).
   A link label that is, trimmed, one written guillemet pair loses it (`« request »` is `request`, `«d» «e»` is
   `d» «e`); this happens **before** the ASCII conversion so `<<use>>` stays `«use»`. The old rule removed any
   `« x »` anywhere in the label.
6. **Zero-width filter in `JdkTextMeasurer`.** U+FE00-FE0F, U+E0100-E01EF, U+00AD, U+180E, U+2061-2069 and U+20E3
   contribute 0 (the emitted text keeps them); a run of only U+2002, U+2003, U+2009 measures 1/2, 1 and 1/5 em. The other
   U+2000-U+200A are left to the JDK. Probes `13/zero-width`, `13/emoji`, `13/codepoint-sweep` equal.
7. **Font family quoting.** A family with a space (and no comma) is written in single quotes, raw in the attribute (the
   oracle writes `'Noto Sans'` unescaped; the writer's attribute escaper made it `&apos;`). The family is already reduced
   to a safe character set, so a raw quote cannot leave the attribute. `SEC-04-escaping/expected/a.svg` changed with it.
8. **En dash is a source rewrite.** `SourceText.lines` rewrites U+2013 to a hyphen-minus before any parser reads the text
   (`A –> B` is an arrow, names, URLs, notes follow); `&#8211;` and `<U+2013>` are decoded later and stay. `titleText`'s own
   rewrite stays (now redundant). Not a corpus gain.
9. **NBSP as syntax space, sequence only.** `SequenceParser` treats NBSP before the first colon of a statement as a space
   (`A<NBSP>-><NBSP>B : x`), and a one-line label or note text is trimmed of spaces **and** NBSP. A statement without a
   colon is left as written (a `title` line could hold a meaningful NBSP). The other parsers were not changed: no probe
   or corpus file shows NBSP between their tokens.
10. **Titled separator order (class bodies).** The text of `.. title ..` is written after the rows that follow it. This
    came from the T1 object text of `CancerModel` (`... StartDate NBSP Monitoring comment`); the lines stay in place.
11. **The licence check skips `scratch/`.** A probe `.java` in another session's scratch folder failed the build for every
    session; `pom.xml` now excludes `scratch/**` like `.claude/**` (scratch is git-ignored by convention). Separate commit.

## Not done (and why)

- **Wrapping per script** (spec 14.7): TXT-18 owner; `13/wrap-cjk` and `13/wrap-narrow` are snapshots of the current output.
- **Multi-line link with leading blanks** (`pharm-mm` dispense): the oracle draws the NBSPs on the last line and indents the
  block; ours draws them on the first line (same texts, T2 unchanged). Listed in spec 10.3.
- **Package stereotype line in a class diagram** (`13/guillemets` `«Tag»`), a link followed by two spaces in a sequence
  message (`13/space-sequence`), U+2000-U+200A runs as drawn blanks and the `----------` creole edge (`13/width-table`):
  spec 15.
- `CancerModel` and `Class_diagram_with_VMPexample` still fail T1 for non-text causes (a `!theme vibrant` fill colour,
  a stroke colour `#000080`).
- Literal tabs in class titles and sequence legends (spec section 4 / [1326](1326-round-2-review-fixes.md)) stay open: no
  probe measures them per context.

## Verification

`./mvnw verify` (unit and feature suites, all `ours/` snapshots approved after a review of every changed line: 35 existing
snapshots differ only by NBSP for blank runs, the quoted family, the moved separator title or, in `CLS-02-class-body`,
the blank row and the stray `>>`, each equal to or closer to the stored official text), then
`UML_CORPUS_DIR=$PWD/testdata/corpus ./mvnw verify -pl org.hl7.fhir.uml.conformance` and
`python3 tools/corpus/merge_scorecards.py --approve`.
