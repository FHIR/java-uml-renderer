# 1447 Draw Creole run backgrounds and preserve table rows in notes

Date 2026-12-09. Implements items 3 and 9 in the feature inventory.

## Creole backgrounds

- The stored outputs in `TXT-08-legend-table-markup/official/e-back-forms.svg` and `f-back-in-cells.svg`
  define the highlight in `defs`. Each highlighted text references a filter for its colour. The filter
  region starts at the text bounding box's left and top and has its full width and height
  (`x="0" y="0" width="1" height="1"` in object bounding box units). A flood paints the colour and
  `feComposite` puts the text above the flood. This also covers a three-NBSP run in `f-back-in-cells.svg`.
  `TXT-07-html-tags/official/case.svg`, `DEF-13-font-overrides/official/g-font-tags.svg` and
  `MM-08-links-creole/official/c.svg` show the same construction outside tables.
- Shared text drawing now passes the run's background to the existing SVG filter writer, including on
  blank-only runs. Sequence word splitting and link restyling carry the background through. State
  transition labels keep their six-digit hex parsing rule from decision 0910.

## Tables in notes

- `TXT-08-legend-table-families/official/l-sequence-note.svg` shows bold first-row text in a sequence note
  with 0.5 px grid lines. `j-class-note.svg` shows the corresponding class note. The stored two-column
  sequence example already rendered. A one-cell row such as `|= A |` or `| a |` reproduced the reported
  error because the activity probe read it as a swimlane before the sequence parser saw the note.
- The activity probe now recognises lanes in the same scan that distinguishes Creole list items from
  bullet actions. It skips the bodies of multi-line text blocks for both forms. The sequence parser
  already passes header cells through to Creole.
- Parser and end-to-end tests cover headers and ragged rows in sequence notes and verify the drawing in
  class, object, component, state and activity notes. The background test checks named and hex colours,
  filter reuse, a plain run and a highlighted blank run. A sequence test also covers wrapped and linked text.

## Conformance

On Windows with JDK 25, rendering the five changed images with and without the new filters isolates the
highlight's effect. The raster similarity increased in each image and the pass/fail results for T0 to T3
stayed the same. T2 passes for both table-markup images and fails for the other three on this host. All
five raster scores remain below the T3 thresholds.

| Stored case and image | T3 score before | T3 score after |
|-|-:|-:|
| `DEF-13-font-overrides/g-font-tags` | 0.596513 | 0.609564 |
| `MM-08-links-creole/c` | 0.738161 | 0.739148 |
| `TXT-07-html-tags/case` | 0.704656 | 0.707148 |
| `TXT-08-legend-table-markup/e-back-forms` | 0.777664 | 0.781348 |
| `TXT-08-legend-table-markup/f-back-in-cells` | 0.783829 | 0.787652 |

The snapshot approval run also rewrote unrelated SVG geometry using the Windows fonts. The committed
changes carry over only the generated filter definitions and their text references, preserving the
reference-host geometry. All three snapshots pass T0 to T3 before and after. In the same Windows raster
comparator, `MM-08-links-creole/c` scores 0.982394 to 0.996671, `e-back-forms` scores 0.990249 to
0.998744, and `f-back-in-cells` scores 0.993018 to 0.998777.

Corpus output may change where supported `<back:…>` tags occur and where a one-cell table row in a
multi-line text block previously changed the selected diagram family. Corpus validation is deferred
to the host runs.
