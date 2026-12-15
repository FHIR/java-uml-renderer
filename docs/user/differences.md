# Known differences from PlantUML's output

The renderer's target is the SVG that PlantUML 1.2026.1 or later produces for the same source, called the *oracle*
here. It is not a port of PlantUML, so its output is not byte-identical, and for some diagram types it cannot be. This
page says what is the same, what can differ and how the maintainers measure the gap, so you know what to expect when
the publisher switches renderers.

## In short

- **The conformance suites match PlantUML's outcomes and file names on the scored corpus.** Eight scored sequence
  sources, including `actor-sequence.plantuml`, render through the direct sequence suite while the public renderer
  reports a syntax error. See the [accepted losses](accepted-losses.md) and the [image-name differences](#image-names)
  for other differences.
- **The same content.** Every text run, link, element, connection, colour and font style is there, with two
  exceptions: the [warning banners](#warning-banners) that outdated forms draw inside the image (the same banner, in
  other words; 49 corpus files), and three graph diagrams scaled to a maximum width whose font sizes differ (the
  [width-fit files](#open-causes-the-maintainers-stopped-on)).
- **Rule-based diagrams look the same.** Sequence, current-syntax activity, mindmap, WBS, JSON and YAML diagrams are
  laid out by fixed rules, and the renderer reproduces them: element order, positions within 2 px and canvas size
  within 2%, given the same fonts.
- **Graph diagrams are arranged differently but obey the same constraints.** Class, object, component, deployment,
  use case, state and legacy activity diagrams are laid out by this renderer's own graph layout. Boxes keep their
  ranks, directions, containment and hints, but their order within a row and the routes of edges can differ.
- **Text width depends on the machine** in the default mode, exactly as in PlantUML. An opt-in mode makes it
  identical everywhere at some cost in fidelity ([Fonts](#fonts)).

## Image names

- **Folders in names.** PlantUML can write `a/x.svg` and `b/x.svg` into subfolders. This renderer keeps the output
  flat and joins the folders with `_`: `a_x.svg` and `b_x.svg`. Two different declared names can then give the same
  file name (`a_x` and `a/x`, or `a_b/x` and `a/b/x`), and the later image wins with a warning. A folder-only name
  uses the shared unnamed counter. PlantUML uses the stem within the requested folder and advances the shared
  counter by the number of additional pages.
- **Names equal ignoring case or Unicode form are one name, on every host.** The later image wins, under its own
  spelling, with a warning. PlantUML writes both names, so the result depends on the file system: on a volume that
  ignores case, `Flow` then `flow` leaves `Flow.svg` with the second block's content, where this renderer gives
  `flow.svg`. When the first and last spellings agree, the two match.
- **Other host aliasing is not detected.** File systems compare names with their own tables. NTFS and APFS fold case
  in their own ways (the dotless `ı` and `I` are two names here), and NTFS volumes with short names can treat
  `LONGNA~1` as another name for a long one. Two such names are two images in the result, and when the CLI writes
  them the later file replaces the earlier one without a warning, under a spelling the file system chooses. A
  later write can then also be refused with `<path> was changed after this run wrote it`, because the file under an
  earlier spelling now holds another image. On a case-insensitive APFS volume, `ΟΣ.svg`, `ος.svg` and `οσ.svg` written in that order show
  both: the second silently replaces the first (final and medial sigma are two names to the key, one to the file
  system), and the third, which has the first's key, is refused. No corpus
  name is affected.
- **Clashes across CLI inputs.** The last file on the command line wins and the CLI warns. PlantUML's default
  parallel processing can leave either file's image. Its `--threads 1` setting also keeps the last file's image.
- **How the CLI replaces a file.** The CLI writes each image to a temporary file and renames it over the target. A
  symbolic link at the target is replaced by the image rather than written through, so the linked file is unchanged.
  A replaced file does not keep its permissions, access control lists, extended attributes or hard links: the new
  file gets the default permissions of a new file. On Windows, an antivirus or indexing service holding the file open can
  make a rename fail for a moment; that is a write error, and the earlier image is kept. If the run is killed
  between setting an earlier spelling aside and writing the new image, the earlier image is left only in a
  `.uml-render-*.tmp` file in the output folder.

See [Blocks, pages and output file names](pages-and-file-names.md) for the naming and warning rules.

## How the gap is measured

Every distinct diagram file of the corpus (1,728 files from 232 FHIR IG repositories, pinned in
`testdata/corpus/manifest.csv`) that is scored is compared with PlantUML's stored output at four tiers. Plan
§5 defines them; this is what they mean for a reader:

| Tier | Question | What passing tells you | What it does not tell you |
|-|-|-|-|
| **T0 Outcome** | Image or error, as PlantUML? Same number of images, same file names? Error on the same line? | Your IG pages find the images they reference; a broken diagram is reported where you expect. | Anything about the picture. |
| **T1 Content** | Same text runs, links (target and tooltip), elements and connections, colours and font styles, compared as sets? | Nothing is missing or added: every label, cardinality, link and box is there, in the right style. | Where things are. |
| **T2 Geometry** | Laid out the same? For rule-based diagrams: same order on both axes, positions within 2 px, canvas within 2%. For graph diagrams: the layout constraints below all hold. | The structure of the picture is the one you designed. | Pixel-level appearance, and for graph diagrams the exact arrangement. |
| **T3 Appearance** | Do the rasterised images look alike? Ink placement, canvas size and colour each at a similarity of at least 0.90. | The picture would look the same at a glance. | Whether a failing picture is wrong; see [What T3 does and does not mean](#what-t3-does-and-does-not-mean). |

Results at the committed baseline (`testdata/corpus/baseline/scorecard.json`; 1,699 scored files, of which 1,658 have
an image and 41 are cases where PlantUML itself reports an error or draws nothing):

| Tier | Result |
|-|-|
| T0 | 1,699 of 1,699 |
| T1 | 1,647 of 1,699; 49 others are accepted: they draw a [warning banner](#warning-banners) in this renderer's own words (decision 1434); the last three are the [width-fit files](#open-causes-the-maintainers-stopped-on) |
| T2, rule-based | 900 of 901 (the release bar is 95%); the other is the [JSON file](#open-causes-the-maintainers-stopped-on) |
| T2, graph | 718 pass and 40 are listed exceptions, of 758 |
| T3 | 973 of 1,658 files with an image (graph 193 of 758, rule-based 780 of 901, counted by the file's first image) |

Per diagram type:

| Diagram type | Files with an image | T1 | T2 | T3 |
|-|-:|-:|-:|-:|
| Sequence | 761 | 728 (+33 banner exceptions) | 761 | 645 |
| Activity, current syntax | 42 | 31 (+11 banner exceptions) | 42 | 39 |
| Mindmap | 91 | 91 | 91 | 91 |
| WBS | 1 | 1 | 1 | 1 |
| JSON | 4 | 4 | 3 | 3 |
| YAML | 1 | 1 | 1 | 1 |
| Class and object | 484 | 480 (+3 banner exceptions) | 460 (+24 listed exceptions) | 151 |
| Description | 248 | 245 (+2 banner exceptions) | 233 (+15 listed exceptions) | 41 |
| State | 15 | 14 | 14 (+1 listed exception) | 1 |
| Activity, legacy syntax | 11 | 11 | 11 | 0 |

Every file that fails a tier for a cause the owners accepted is listed with the cause in
`testdata/corpus/baseline/exceptions.md`. The baseline only moves forward: a change that makes any file lose a tier
fails the build unless it updates the baseline and says why.

## Graph diagrams: same constraints, not same coordinates

PlantUML places graph diagrams with a layout algorithm whose exact output cannot be reproduced without its source,
which this clean-room project may not read. The owners accepted for the first pass (plan D1) that graph diagrams
are matched on **constraints** instead, and they judge the results by looking at them. A graph diagram passes T2 when all of these hold against PlantUML's picture:

- the main direction is respected (top to bottom, or left to right when declared);
- every direction hint (`-up->`, `-left->`, ...) is respected: the target is on the requested side;
- elements that a `-` link forces onto the same rank in PlantUML's picture are on the same rank;
- containment is identical: every element is in the same package, node or composite state;
- no node overlaps another node or a label;
- no edge passes through an unrelated node;
- the canvas area is between 0.6 and 1.6 times PlantUML's.

What this means in practice:

- The ranks, the containers, and what you forced with hints, hidden links and arrow lengths are kept. Those are the
  controls authors use to tune a diagram, and they are exactly what is checked.
- **The order of boxes within one row can differ.** PlantUML's tie-break for the order inside a rank cannot be derived
  from its output. Thirty of the 40 graph exceptions differ only by one to four pairs of boxes on the same rank (cause
  "O" in `exceptions.md`); five more place a note by that order (cause "N").
- **Edges route differently.** Bends, curve shapes and the exact anchor points of arrows are not compared.
- **Some flat parallel links keep the ordinary routes.** These include sets with labels, pairs spanning another node,
  pairs in different containers such as packages, and pairs whose layout slots have different centre lines, such as a
  circle and a rectangle. If a strand would cross other drawn content, only that strand keeps its ordinary route.
  The special slots for class-diagram circles, description actors, and state and legacy activity start and end
  circles apply only in top-to-bottom layouts.
- **The canvas may be larger or smaller**, within the area window.
- Five exceptions have other causes: edge margins in two very wide data models, the side a note is placed on, a node
  placed inside instead of outside a cluster, and one diagram whose whole arrangement differs.

That is why graph diagrams score low on T3 (193 of 758): a box one position further along a row moves the ink of the
whole row. Review graph diagrams by reading them, not by overlaying them on PlantUML's.

## What T3 does and does not mean

T3 rasterises both SVGs with Apache Batik at a shared scale (at most 1x, longest side at most 1,000 px) and computes
three similarities, each from 0 to 1 (decisions 1371, 1391, 1393, 1398):

- **Ink**: do non-background pixels lie in the same places, within 2 px?
- **Canvas**: are width and height within about 10% (plus 2 px) of each other?
- **Colour**: does each coloured sample have a sample of nearly the same colour within 2 px in the other image, and is
  the background the same?

An image passes when all three reach 0.90. The owners decided (decision 1392 item 2) that T3 is a *tracked* measure,
not a pass/fail gate: graph diagrams are already judged on constraints, so a T3 gate would restate D1. The final
appearance review before release is done by people, side by side.

Reading a T3 result:

- **A pass** means the pictures look alike at a glance.
- **A failure does not mean the picture is wrong.** Most graph failures are a reordered row. Rule-based failures are
  mostly colour failures: anti-aliased strokes and nearby hues differ even where both SVGs declare the same stroke
  colour, so the colour similarity drops below 0.90 while the ink matches (one sequence diagram scores 0.9956 on ink
  and 0.85 on colour). When the colour comparison was added
  (decision 1393), 201 of the 203 images that lost their pass fell below the threshold on colour alone.
- **Canvas differences** come from added or missing blank margins; T3 counts them even when the ink agrees.
- **Very pale fills** close to the background can change the ink score when their colour changes slightly
  (decision 1398 records an example).
- **T3 is host-specific.** Scores are only compared on the documented raster host (operating system and version,
  architecture, JDK, Batik version and installed fonts). A score on another machine is reported as not comparable.
- On comparable hosts, a measured score below 0.90 retains a stored pass only if it reaches the stored score,
  first rounded down to the scorecard's grid (four decimals, or the threshold's own if it has more, at most
  twelve), minus 0.001. A pass stored at 0.9000 is kept down to 0.8990, one stored at 0.9005 down to 0.8995, and one
  stored at 0.9010 or higher keeps no below-threshold score; for a legacy pass without a valid stored score, the
  floor is 0.8990. The band tolerates a small rasteriser difference, such as a font rasteriser update, on the same
  host. A retained near-miss remains a raw T3 failure. Approving it with the corpus
  merge requires `--retire-near-miss KEY` for each reported case or image. See
  [decision 1403](../decisions/1403-t3-ratchet-semantics.md),
  [decision 1408](../decisions/1408-t3-raster-normalisation-and-threshold-binding.md) and
  [decision 1428](../decisions/1428-t3-near-miss-band-0001.md).

## Fonts

PlantUML measures text with the fonts of the machine it runs on, and so does this renderer in its default mode: text
widths come from the JDK's font machinery (plan D7). On the same machine the two agree closely, which is what makes
T1 and T2 pass. On another operating system or with other fonts installed, the widths, and every position that
depends on them, change, for PlantUML and for this renderer alike.

`RenderRequest.builtInFontMetrics(true)` (decisions 1395, 1396) measures with tables bundled in the jar instead. The
same request then gives byte-identical SVG on every host, JDK and locale. The price is fidelity to PlantUML's output on
the reference machine. The maintainers measured the whole corpus both ways on the same host:

| Tier | Default (JDK fonts) | Built-in metrics |
|-|-:|-:|
| T0 | 1,699 | 1,699 |
| T1 | 1,696 | 1,634 |
| T2 | 1,658 | 836 |
| T3 | 1,010 | 175 |

These figures were measured before decision 1434 reworded the drawn warning banners; the default mode's T1 has been
1,647 since (49 banner files accepted).

Graph T2 is almost unaffected (718 against 717 of 758), because constraints do not depend on exact widths.
Rule-based T2 drops from 900 to 79 of 901, because it compares positions within 2 px and any width change moves
them. Use the default for parity with PlantUML and the built-in mode for reproducible builds;
[Cross-platform output and fonts](cross-platform-and-fonts.md) has the details. (The T3 figures here count all 1,699
cases from that measurement run; the baseline table above counts the 1,658 files with an image. A rerun after the
T3 ratchet changes gave 1,014 and 177; the other tiers were unchanged, [decision 1397](../decisions/1397-cross-platform-readiness.md).)

## Styling and theme gaps

- **Sequence `<style>` rules** are ignored apart from note alignment, where PlantUML honours `participant`,
  `lifeLine`, `group`, `arrow`, `note` and the page furniture ([Styling](styling.md#style-blocks)). Use `skinparam`.
- **Themes** are complete for sequence, activity and mindmap diagrams and partial for description and state diagrams;
  the legend frame under `plain` and the order of `<style>` against `skinparam` inside a theme are open.
- **Settings not built** (`skinparam monochrome` beyond the class spot, `handwritten` lines, `<sub>`, `<sup>`, emoji
  shortcodes) are ignored or shown as text, without a warning; `<img>` draws the placeholder `(Cannot decode)`; see the
  syntax pages.
- **`%date()`** prints the renderer's clock in UTC, so it matches PlantUML's output only on the day PlantUML ran.

## Open causes the maintainers stopped on

The plan's rule for the long tail (D15) is to stop on a cause after a bounded attempt and list it for the owners.
These are the open ones that affect output:

- **Three width-fit files fail T1** (`TEHIK-EE/ig-ee-allergy` `sample`, `hl7ch/ch-vacd` `concept-mappings`,
  `tewhatuora/fhir-sdhr` `fhir-sdhr-resource-model`). Each is a graph diagram scaled to a maximum width. When the
  natural width of this renderer's layout differs from PlantUML's, the scale factor and so the font size of every
  text differ, and T1 compares font sizes. The remaining width differences come from edge-curve fitting and horizontal
  placement (`sample`, `concept-mappings`) and, for SDHR, from how a nested frame reached by conflicting up and down
  links is ranked, which could not be derived (decisions 1381, 1387, 1389; spec width-fit.md §8 and §21). SDHR also
  prints `%date()` and is a partial exception.
- **One JSON file fails T2** (`HL7/fhir-pacio-adi` `structure`): seven nested boxes sit on a range of equally short
  link lengths, and PlantUML picks a point in that range that depends on the whole tree; the rule was not derived
  (decision 1386; spec data.md §9).
- **Two activity layouts** still differ on purpose-written cases, with no corpus file affected: a `switch` inside an
  `if` branch, and a `switch` with a single `case` (decision 1385, probe questions 5).

## Warning banners

Some outdated forms make PlantUML draw a warning banner inside the image (legacy activity colours, `group` without
braces, `skinparam ParticipantPadding`, `skinparam handwritten`, a sequence note starting with `/`, JSON or YAML that
cannot be read). This renderer draws the banner in the same place, with the same number of characters on each line
and so the same size, but in its own words (decision 1434). The syntax pages quote each text. A tool that searches
the SVG for PlantUML's banner wording will not find it; the comparison's T1 tier reports these images as text
differences, and the maintainers record them as accepted.

## Output structure consumers should know

- **Icons are `<image>` elements with SVG `data:` URIs.** Material icons, and sprites and Open Iconic icons wherever
  they are drawn as images, are written as `<image>` with `href="data:image/svg+xml;base64,..."` holding a single
  path with a single fill. PlantUML also writes `<image>` elements with `data:` URIs (PNG), so this is not new for
  consumers. An HTML sanitiser that strips `<image>` elements or `data:` URIs would drop the icons and keep boxes and
  text (docs/integration-notes.md, decision 1370).
- **Links** are `<a>` elements with `href`, `xlink:href`, `title` and `target="_top"`. A disallowed scheme gives an
  empty `href`.
- **Root sizing.** The root `<svg>` carries `width`, `height`, `viewBox` and a `style` with the size and background,
  unless `skinparam svgDimensionStyle false` removes the fixed size.
- **Text** is real `<text>` with a `textLength`, so the SVG keeps the measured width even where a viewer's font
  differs.

## Evidence

[plan.md](../plan.md) §5 (tiers, release bar), D1, D7, D15; `testdata/corpus/baseline/scorecard.json` and
`exceptions.md` (all counts, at the commit this page was written against); decisions
[1371](../decisions/1371-t3-rasterisation.md), [1391](../decisions/1391-final-review-fixes-t3.md),
[1392](../decisions/1392-owner-answers-after-m5-round-3.md), [1393](../decisions/1393-t3-canvas-and-colour.md),
[1396](../decisions/1396-font-metrics-implementation.md), [1398](../decisions/1398-t3-metric-review-fixes.md),
[1399](../decisions/1399-t3-ratchet-and-background-fixes.md), [1365](../decisions/1365-graph-member-offset.md) (graph
exception causes), [1381](../decisions/1381-width-fit-spec-probes.md), [1386](../decisions/1386-sequence-json-leftovers-spec.md),
[1389](../decisions/1389-width-fit-rules-implementation-2.md), [1385](../decisions/1385-activity-placement-increment-3.md);
[integration notes](../integration-notes.md); [spec/style-blocks.md](../spec/style-blocks.md) §4,
[spec/themes.md](../spec/themes.md).
