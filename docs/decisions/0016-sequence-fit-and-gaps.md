# 0016 Sequence fit against the oracle: corrections and remaining gaps

Date: 2026-12-02. Work packages: WP-1.9, WP-1.10. Evidence: stored official output only.

## Corrections to `docs/spec/sequence.md` (applied to the spec)

| Topic | Spec said | Stored output shows |
|-|-|-|
| `data-qualified-name` of a participant | display text | the participant id (alias); `@` and `/` become `.`; the lifeline `<title>` carries the display text |
| Group secondary label | `[`, link, `]` for a link label | the label is wrapped in `[` `]` as source text, so a plain label is one text `[label]`; a group label written as `[[url text]]` is drawn as written (a link, no brackets); `[[[url text]]]` gives `[`, link, `]`; for `alt`, `loop` and the rest the text after the keyword is always wrapped (`alt [[url]] cond` gives `[`, link, `cond]`) |
| Group tab width | `45 + width(title)` | plus a trailing-space width when the kind is `group` and a secondary label exists |
| Group colour | `group#pink g` fills the tab | only when attached to the keyword; `group #Pink title` (with a space) colours the frame body like `loop #lightblue` |
| Frame extents | not given | left = min(direct lifeline x - 16 (-5 more with a bar), child left - 19); right = max(content + 16, bar right edge + 16, tab right + 16, child right + 25); each nested frame adds 9 to maxX |
| `activate X` right after a message to X | not given | that message is "target active": the arrow tip is 2 left of the bar (left to right) or 1 right of it (right to left), the lifeline distance becomes `w + 24 + 5 * level`, and a right to left label moves by `17 + 5 * level` |
| Lifeline distance with bars | `+5 if the target is activated` | `w + 24 + 5 * target level`, plus 5 when the message runs right to left from a source that has a bar; a left to right source bar adds nothing |
| Self message and bars | not given | return line runs from the tip to the loop; tip is `x + 1`, `x + 5 * level + 1` when the message opens a bar, `x + 5 * level` when it closes one; the loop and the label move 5 right when the message opens a bar; `autoactivate` and explicit `++` start the bar at the loop-back line (`y + 13`) |
| Delay text | centred over the diagram | centred between the first and last lifeline, top at band top + 14 |
| Delay and bars | not given | a bar crossing a delay is drawn as separate boxes (white stroke, border lines on the sides and on the outer edge only); the lifeline hit rectangle is split in the same places |
| `strictuml` | no footbox for every kind | also applies when `hide footbox` is absent (confirmed); heads and groups unchanged |
| Numbered or bare incoming and outgoing messages | one entity end | with `autonumber`, with `responseMessageBelowArrow`, and when the far end is bare (`A ->:`) both `data-entity` ends name the one participant |
| `maxMessageSize` | each word its own run | confirmed, with a space text between words; numbers stay one text |
| Empty lines in a participant name | not given | each empty line is a one-space text, centred, in document order |
| Participant link `as X [[url]]` | not given | the whole head and tail shape is wrapped in the link, no link text is drawn |
| `skinparam sequence { ParticipantPadding }` | banner | a banner only for the flat form `skinparam ParticipantPadding`; the block form shows none |
| `skinparam usecase { ArrowColor }` | not given | also colours sequence arrows |
| `skinparam activation { ... }` | no effect | confirmed (SEQ-36/j) |
| `newpage` | page lines | every page is laid out with the widest gap of every neighbour pair of all pages; the lifelines of a page that is not the last end 12 below the page line |

## Results (this machine, comparator of decision 0002, tolerances of decision 0003)

| Suite | Files | T0 | T1 | T2 | T3 |
|-|-|-|-|-|-|
| Publisher | 12 | 12 | 12 | 12 | 12 |
| Probes (`testdata/features/sequence`) | 40 | 36 | 32 | 20 | 21 |
| Corpus sequence files | 761 | 761 | 519 | 286 | 463 |

On the probes, 256 images are compared: 248 pass T1 and 191 pass T2. Four probe files cannot pass T0 yet: the oracle
draws seven of their blocks as another diagram kind (SEQ-25/i is a description diagram, for example).

## Remaining failure causes (by file count, corpus)

1. Creole in participant bodies and table cells (headings, `----` rules inside `participant X [ ... ]`, the `|_` tree
   prefix) - the text package, not the sequence engine (about 60 files).
2. Fill, stroke and text colours where the oracle gives a skinparam a wider reach than the spec (`BackgroundColor` and
   `BorderColor` inside `note`, `sequence` and `group` blocks combined with `defaultFont*`) and `<style>` blocks (about
   60 files).
3. Number format strings (`autonumber "<b>"`, `"##"`) whose text pieces differ (about 40 files).
4. Spaces kept by the oracle at the end of titles and legends; the furniture composer trims them (about 25 files).
5. Wrapped label metrics (a +1.97 residual per wrapped label), teoz parallel layout, `actorStyle awesome` and `hollow`
   (about 20 files).

## The baseline

`testdata/corpus/baseline/scorecard.json` is the first accepted scorecard of this renderer on the corpus files whose
official output is a sequence diagram (761 of the corpus). It is written by the comparator with suite name `corpus`; a
future full-corpus run reads it with `complete=false` semantics for the files it did not render. `SequenceSuiteTest`
fails when a file drops a tier against it (tiers 0 to 2) and is skipped without `UML_CORPUS_DIR`. The scorecard
records the oracle version and a font fingerprint, as plan section 4 requires.
