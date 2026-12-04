# 1339 T1 burn-down (WP-5.8): description labels, class groups, dispatch of container diagrams

Date: 2026-12-03. Implementation session. Inputs: the stored official output, `docs/spec/description.md`, `class.md`,
`text-nonlatin.md` and `scratch/m5/burndown/triage.md`. The oracle was not run. Decisions touched:
[0810](0810-description-renderer.md), [0812](0812-description-conformance-and-open-causes.md),
[1324](1324-stdlib-implementation.md), [1327](1327-nonlatin-implementation.md).

Corpus before: T0 1696, T1 1646, T2 1537 of 1699. After: T0 1696, **T1 1666**, **T2 1538** (T3 1696). The ratchet passes
without `--force`; no file lost a tier. The baseline is approved forward: 20 files gained T1, one (medcomdk
`ehmi-henvisning-lm`) also gained T2. By type: CLASS T1 456 to 465 (of 484), DESCRIPTION T1 227 to 238 (of 248); no other
type moved.

## What changed

| Area | Rule now implemented | Files fixed |
|---|---|---|
| Bracket bodies `[ ... ]` of description elements | The first non-blank line's indent is removed from every line (not the first line only); a blank body line draws a no-break space line. | CMP-01/e, CMP-02/d, CMP-03/g, CMP-07/g snapshots (text x 16, as official); journeymap, logic-layers |
| Multi-line labels, list items, rules | A multi-line description label and a link end label take the creole block syntax (headings, bullets, `==` rule); a line of only `==` is the double rule. Style tags are closed per literal line. | journeymap, logic-layers, ActorsAndTransactions (saner, Finance) |
| ArchiMate stereotypes | A stereotype the sprite library knows draws no text (the icon stands for it) but its row keeps its size (official box 112 x 43.7 for `Business_Event`); one the library does not know is written. | CMP-16/a-c, PRE-11 family (T1 text sets equal), Functionaliteiten |
| Anonymous containers | An anonymous container (`..N`) consumes one entity number before its own. | Functionaliteiten, model_DSUB* |
| Note on a container | A note on the left or top is a link end before the container (it was after). | CMP-13 corpus files |
| Class diagram: groups | Groups are matched by exact id before a suffix match; a group declared after an implicit class of the same name replaces it (the group wins); a braced empty package that a link ends at is drawn as a bare cluster node; a package stereotype other than a style word shows as an italic `«X»` line above the title. | CancerLogicalModel family, HL7-cz composition(-cs), medcomdk x3, nuts-foundation, hl7-be referral |
| Dispatch | Packages joined by links and nothing else are CLASS (as the oracle). The description parser claims a diagram only with evidence or a container; when links are the only statements and another container kind is present it keeps the diagram (guards `chvacd-chips-document-relations`, `diagram-arrows`). A description element of the same name in another scope merges when unique. | ndh x2, IHE DSUBm x6, MHD |
| Class blank rows | A blank body row after a tree row draws a no-break space. | zorgviewer-comp-1 |

`DescriptionCasesTest.corpusAgreesWithTheOracle` now expects two files read by both parsers (it was 1): see the comment there.

## Ours snapshots changed (deliberately, each closer to the official)

`CMP-01-agent/e-body-brackets`, `CMP-02-rectangle/d-body`, `CMP-03-component/g-body-brackets`,
`CMP-07-usecase/g-body-brackets`, `CMP-16-archimate` (a, b, c), `PRE-11-archimate-*` (corpus-form, corpus-packages,
elements, groups, include-forms x6, special-shapes) and `TXT-13-guillemets`. Text sets were compared to the official one before the copy; for each
the text difference to the official is smaller or equal (PRE-11-archimate-groups 11 to 8, elements 16 to 1).
Only these folders were rewritten (no global `-Dconformance.approve`). The `SEQ-19-*` folders belong to a parallel spec session and have
no `ours/`: they are the only `./mvnw verify` failures left.

## Stalls (D15, not repaired)

- **using-rules (`HL7/data-access-policies`)**: the `..N` entity ids can be matched (class scene), but then the layout differs
  (official puts C and AC in one row) and T2 drops. The numbering part was reverted to keep the ratchet; a layout fix needs the
  same-rank engine, not a naming change.
- **styling.puml (`smart-anc`)**: a block of only `skinparam` and preprocessor lines is an empty 31 x 31 CLASS image in the
  oracle; our empty image is the 10 x 10 of ERR-05 and dispatches as SEQUENCE. The 31 x 31 is not explained by any spec; it
  needs a probe (does the skinparam block change the canvas, or the preprocessor?). Two attempts were not spent: no derivation exists.

## Not done, by owner

- Spec session (new evidence): stereotype-scoped skinparams (`pharm-mm` `#97ff97`), `!theme vibrant` fill (CancerModel), `#181818` fills
  (medtechlabel), HL7Austria `interaction_overview` (class with `allowmixing`, quoted names kept as text), `layers` text
  (eab, niccoreyes), `ehds-actors-usecases` wrap width, idea4rc scale, the empty skinparam block above.
- Owner decision: scale-coupled link label font sizes (the official keeps 9.6 where we draw 8.0 at `scale 0.8`, about 8 files),
  the generated note ids `GMN` (3 files; the comparator is not changed), the material icon files.
