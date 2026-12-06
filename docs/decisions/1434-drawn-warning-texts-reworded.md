# 1434 Drawn warning texts in our own words

Date: 2026-12-06. Implements item 6 of [decision 1427](1427-owner-answers-after-1426.md): the warning texts the
renderers draw inside the image, which [decision 1424](1424-diagnostic-wording.md#drawn-warning-texts-that-match-the-oracles-svg-text---owner-decision)
found equal to text in stored official SVGs, are reworded in our own words. The oracle was not run.

## Rule

Each new text says the same thing as the old one: what is outdated or ignored, and what to write instead. It is not
a paraphrase of the old sentence: none keeps the old clause order of "X is deprecated / ignored: do Y instead". The
ParticipantPadding, handwritten and invalid-data texts lead with what to do or what failed; the group notices lead with
the brace; the note and colour notices with the form and its effect. The vocabulary is ours ("old form", "outdated
syntax", "cannot be parsed", "required"). The handwritten notice says "outdated", not that the setting stopped
working: the reference tool still applies it (wobbly lines, spec/class.md section 11, spec/description.md). What stays
is the language's own syntax that the user must write: the quoted forms (`'!option handwritten true'`, `<<#pink>>`,
`'group G'`, `'{'`, `'}'`, `'&'`) and the five lines of the `<style>` example of the ParticipantPadding notice
(`<style>`, `participant {`, `  Padding N`, `}`, `</style>`), which are code, not wording. The suggested replacements
are the reference tool's; this renderer ignores `!option handwritten` (with a warning) and the sequence
`participant { Padding }` style rule, as the user guide says where it quotes the banners.

**Same size.** Every banner is drawn in monospace text, so its width depends only on the number of characters. Each
new template has exactly as many fixed characters as the old one and uses each variable part (the colour prefix, the
action text, the group kind and title, the handwritten value, the data type) as often, so every drawn line keeps its
length for every input, and the banner, the canvas and everything below the banner keep their geometry. Only the
words differ. The measurement below confirms it for the corpus: no corpus T2 or T3 result changed. Three feature
cases whose image is only the invalid-data notice lose T2, because T2 matches elements by their text (see below).

## Old and new texts

Our previous texts are quoted from this repository (they equalled the oracle's SVG text, decision 1424).

| Where | Old text | New text |
|-|-|-|
| `sequence/SequenceRenderer.banner`, a note written with a leading `/` | `The leading '/' note-merge syntax is deprecated; use '&' to place notes on the same row instead.` | `Beginning a note with '/' joins it to the previous note's row; that form is old, so use '&' now.` |
| `activity/ActivityParser` action, `#pink:A;` | `This syntax is deprecated and the color is ignored: write ':A; <<#pink>>' instead of '#pink:A;'` | `Colour not drawn: '#pink:A;' is an old form. To colour this action, write it as ':A; <<#pink>>'` |
| `activity/ActivityParser` action over several lines, `#pink:first` … `second;` | `This syntax is deprecated, you must add <<#pink>> at the end of the line, after the ';'` | `Old colour prefix on a multiline action: remove it and put <<#pink>> after the last ';'` |
| `activity/ActivityRenderer`, `sequence/SequenceRenderer.banner`, `graph/description/DescriptionRenderer`: first line of the ParticipantPadding notice | `'skinparam ParticipantPadding' is ignored: use a style instead` | `Pad participants with a style (ParticipantPadding is ignored):` (the five style lines follow unchanged; the same text in all three renderers) |
| `graph/clazz/ClassRenderer`, `graph/description/DescriptionRenderer`, `skinparam handwritten true` | `'skinparam handwritten' is deprecated: write '!option handwritten true' instead` | `Use a '!option handwritten true' line; skinparam handwritten is outdated syntax` |
| `activity/ActivityParser` group without `{`, first line | `Missing '{': write 'group G {' and close it with '}'` | `A '{' after 'group G' and a closing '}' are required` |
| same, second line | `'end group' is deprecated: close the group with '}' instead` | `A '}' now ends a group; the 'end group' line is an old form` |
| `data/DataRenderer.draw`, JSON or YAML that cannot be read | `Your data does not sound like JSON data` (or `YAML`) | `The block cannot be parsed as JSON data` (or `YAML`) |

## Measured differences

Two macOS corpus runs on the reference host (`UML_CORPUS_DIR` set, the corpus of the main checkout read only), one of
the base commit `3fb6b43f` and one with this change, compared scorecard by scorecard and digest by digest.

**Corpus (1,699 scored files).** Exactly **49 files** changed, and they are exactly the 49 scored files whose stored
oracle SVG carries one of the reworded banners: 35 with the ParticipantPadding notice (33 sequence, 1 activity
`workflow-overview`, 1 description `PDQm-Actor-Diagram`), 8 with the one-line activity colour notice, 1 with the
multi-line form only (`single-member-match-consent-decision-flow`), 1 with both forms (`member-match-consent-decision-flow`), and 4
with the handwritten notice (3 class and 1 description file of `hl7-eu/imaging-r4`). For each of them, and for no other
file, the SVG digest changed and **T1 fails** (it passed before). **T0, T2 and T3 did not change for any file**: the
banners keep their size, so positions, the canvas and the T2 invariants are untouched. The T3 *scores* of the 49 files
drop by 0.0002 to 0.0684 (largest: `smart-ig-starter-kit` `authoring_sequence`, 0.9993 to 0.9309), because the banner's
glyphs differ from the oracle's; no T3 pass or fail changed (39 of the 49 pass T3, as before). By suite: sequence 33
(`scorecard-corpus.json`), activity 11, class 3, description 2. Totals: T1 1,696 to 1,647; T0 1,699, T2 1,658 and T3
1,014 unchanged. The rate without accepted failures stays at 99.82 % for T1 (1,647 of 1,650).

No stored oracle SVG of the scored corpus draws the `/` note-merge, missing-`{`, `end group` or JSON/YAML notice, so
those four texts change feature cases only.

The figures above are those of the first wording of this record; the review round reworded five texts again (the
ParticipantPadding, handwritten, group, slash-note and invalid-data notices, still at equal length) and the corpus run
was repeated: the same 49 files differ at T1 and nothing else changes (the T3 scores moved again by small amounts and
were re-approved).

**Out of scope.** Two more monospace texts in stored official output resemble these notices, but this renderer does not
draw them, so they are not reproduced: the invalid-data message for `@starthcl` (`... like HCL data`, ERR-12-kind-hcl-renders;
the HCL kind is not drawn) and the oracle's `Missing '{'` banner for a `rectangle C : …` line, which the oracle draws as an
activity image (CMP-02-rectangle `h-colon-description-error`, a quirk this renderer does not reproduce, decision 0800).

**Feature cases.** The `ours/` snapshots of 30 images changed, each in the banner's `<text>` content only (no attribute,
coordinate or `textLength` changed; checked line by line). Tier changes, per case (images in brackets):

| Suite | Case | Change |
|-|-|-|
| activity | ACT-03-if (u), ACT-08-placement-lanes (banner), ACT-09-partition-group (c, m) | T1 fails |
| class | CLS-28-skinparam-class (r-handwritten) | T1 fails |
| description, description-gaps | CMP-17-skinparams (q-handwritten) | T1 fails |
| sequence | SEQ-16-create-head-offset (d_pp), SEQ-22-note-variants (d-aligned, h-aligned-over), SEQ-33-padding (b, d, e, f, h, j), SEQ-33-participant-padding-lane (b, c, d, h, i, k) | T1 fails |
| data | JSN-01-json (j, y), JSN-02-yaml (h, r) | T1 and T2 fail |
| errors | ERR-09-unclosed-json-accepted | T1 and T2 fail |

The invalid-data image holds a single element, the notice itself, so with other words T2 has nothing it can match by
text ("only 0 of 1 elements could be matched") and fails too; its canvas is unchanged. ACT-01-actions (f, t, u, v, x)
changed its snapshots as well, but the oracle reports an error for that case file, so it is scored at T0 only and no
tier moved. No T3 result of a feature case changed (feature T3 is skipped for these cases).

## Baseline and exceptions

- `testdata/corpus/baseline/exceptions.md`: a new subsection under T1, "Drawn warning banners in our own words (49
  files)", with one per-tier entry per file, `T1`, the banner as cause and `decision 1427 item 6, decision 1434` as
  references. `merge_scorecards.py` counts them as accepted (T1: accepted 49, partial 1, failing 2).
- `testdata/corpus/baseline/scorecard.json`: re-approved with `merge_scorecards.py --approve --force` after the corpus
  run (`--approve` alone refuses a ratchet drop; `--force` records one that the same change explains, and decision 1427
  item 6 is the authorisation). The diff is the 49 files above, each with `t1` true to false, `level` 2 or 3 to 0 and
  its new `t3Score`, and the totals' T1; nothing else changed (the platform block is untouched).
  `merge_scorecards.py` without an option passes afterwards. After the review round's rewording the baseline was
  approved again with plain `--approve` (no tier drops against the first approval): against the base commit the diff
  is still exactly the 49 files' `t1`, `level` and `t3Score` and the totals' T1; against the first approval only the
  `t3Score` of the 36 files whose banner text changed again moved.
- `testdata/corpus/baseline/review/`: regenerated with `make_sample.py`. `exceptions.txt` grows from 41 to 90 files;
  the new `m1-failing-t1.txt` (33 sequence files) and `m2-failing-t1.txt` (11 activity files) list the T1 failures,
  each marked with its exception; the comment lines of `direction.txt`, `m1-failing-t3.txt` and `m2-failing-t3.txt`
  name the new exception. The M3 and M4 samples each swap one file by their fixed selection rule: a file that already
  failed T3 now also has an exception and moves within the failing stratum (`data-format-basic-metadata` into M3,
  `PDQm-Actor-Diagram` into M4). Owners who began the visual review on the earlier M3 or M4 list should take the swapped
  file into account (one file in each list, the one it replaced is named in the git diff of the list).
- Feature floors: `ActivitySuiteTest` T1 floor 42 to 39, `SequenceSuiteTest` T1 floor 114 to 110, each with the cases
  named; `DataSuiteTest.featureProbesPassTiersZeroToTwo` now checks every image of JSN-01 and JSN-02, which must pass
  T1 and T2 except the four notice images, which must fail them (so a T1 or T2 change anywhere else still fails the
  test; it also checks the exact image count, 46, and that all four notice images were seen). The class, description
  and error floors held without a change.
- Unit tests that matched the old words (`ActivityContentTest`, `ClassRendererTest`, `DataDiagramsTest`,
  `DiagramLimits1430Test`, CLI `MainOptionsTest`) match the new ones.

## Verification

On the macOS reference host: `UML_CORPUS_DIR=... ./mvnw verify` passes (core 1352 tests, 1 skipped; CLI 93; conformance
163, 1 skipped; no `FONT-EVIDENCE ` line), then `python3 tools/corpus/merge_scorecards.py` without an option passes;
`./mvnw verify` without the corpus passes (core 17 skipped, conformance 12 skipped). `make_sample.py --check` and the
review tool tests pass. Test counts are unchanged.

## Documents

[handover/disclosures.md §4](../handover/disclosures.md#4-reference-tool-output-reproduced-in-code-and-data) (the
drawn texts are no longer reproduced), the hand-over README, the user guide pages that quote the texts
([syntax-activity](../user/syntax-activity.md#forms-that-draw-a-banner-instead-of-failing),
[syntax-json-yaml](../user/syntax-json-yaml.md#data-that-is-not-understood), [syntax-sequence](../user/syntax-sequence.md),
[styling](../user/styling.md)) and a new "Warning banners" section in [differences](../user/differences.md#warning-banners),
the feature grid (STY-12), and a note beside each spec passage that quotes the oracle's text (activity.md 1.3, 10,
16b; sequence.md 1.4; description.md; data.md 4). The spec passages themselves describe the oracle's output and keep
its text.
