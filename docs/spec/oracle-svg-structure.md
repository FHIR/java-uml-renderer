# Oracle SVG structure

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout, SANDBOX
profile) over all 1,682 SVG files in `testdata/corpus/official/`. Written for WP-0.4 (comparator, plan
section 7.3 step 2). This describes what the output carries, not how it is produced.

## Document level

- Every file is well-formed XML (all 1,682 parse with a namespace-aware parser).
- Root `svg` has `width`, `height` (both in `px`), a `viewBox` of the same size, and the attribute
  `data-diagram-type`. Values seen: SEQUENCE 784, CLASS 484, DESCRIPTION 248 (component, deployment,
  use case), MINDMAP 91, ACTIVITY 53, STATE 15, JSON 4, YAML 1, WBS 1, SALT 1. The page background is
  in the root `style` (`background:#...`) and repeated as a full-canvas `rect`.
- A processing instruction `<?plantuml 1.2026.10?>` follows the opening tag.
- No `transform` attributes were found in the files sampled; all coordinates are absolute user units.
- `defs` hold gradients (random ids, e.g. `g1wwo9rxsa5gtz0`) and a few drop-shadow filters. Shapes
  refer to a gradient as `fill="url(#id)"`. The ids differ from run to run, so a comparison must
  resolve them to the stop colours.

## Primitives

Counts over the whole corpus: `text` 51,973; `line` 25,829; `rect` 20,846; `path` 13,420;
`polygon` 13,016; `ellipse` 3,127; `a` 3,760; `image` 13 (embedded PNG as `data:` URI).

- `text`: `x`, `y` (baseline), `fill`, `font-size`; usually `textLength` (the oracle's own measured
  width); optional `font-weight` (700), `font-style` (italic), `text-decoration` (`underline`,
  `line-through`, and `wavy underline` in 37 files), `font-family` (only when it differs from the
  group default). There is no `text-anchor`: `x` is always the left edge. A wrapped label is several
  `text` elements, one per line, so where a label wraps depends on font metrics.
- Style is split between attributes (`fill`) and a `style` attribute (`stroke`, `stroke-width`,
  `stroke-dasharray`). Colours are `#rgb`/`#rrggbb` in either case.
- `path` uses absolute commands `M L C Q A Z`; rounded corners are arcs, curves are cubic Beziers.
- Arrow heads are `polygon`s (or two short `line`s in sequence diagrams) inside the element they
  belong to; there are no `marker` definitions.
- Hyperlinks are `a` elements with `href`, `xlink:href`, `title`, `xlink:title`, `target` (`_top` in
  the corpus), wrapping the text (and sometimes shapes) of the clickable item.

## Structural markers

Most diagram types group their content in `g` elements that say what the group is. All of the
following were seen; none is guaranteed by SVG, so the comparator treats them as the oracle's
convention.

| Attribute | Meaning |
|---|---|
| `class` on `g` | The kind of object (table below) |
| `data-qualified-name` | Source-level name of the object, with its package: `Model.Patient` |
| `data-entity-uid` | Stable id shared by the pieces of one participant: `part1` on head, lifeline and tail |
| `id` | `ent0001` for entities, `lnk7` for links, `msg1` for messages, `part1-head` for participant pieces; numbering follows source order |
| `data-entity-1`, `data-entity-2` | Ends of a `link` (an entity `id`) or a `message` (a participant uid) |
| `data-link-type` | Relation kind of a `link` |
| `data-source-line` | Line in the (expanded) source; not present on every element |
| `data-visibility-modifier` | On class members (521 uses) |
| An XML comment such as `<!--class Patient-->` | Precedes some entities; not used |

`class` values by diagram type (files that contain the class):

| Type | Classes |
|---|---|
| SEQUENCE (784 files, all marked) | `participant participant-head`, `participant-lifeline`, `participant participant-tail` (only when the footer boxes are drawn), `message`, `title`, `legend`, `footer`, `caption` |
| CLASS (483 of 484 marked) | `entity`, `link`, `cluster` (packages), `legend`, `title`, `caption`, `header`, `footer` |
| DESCRIPTION (248 of 248) | `entity`, `link`, `cluster`, `title`, `legend` |
| STATE (15 of 15) | `entity`, `link`, `start_entity`, `end_entity`, `cluster`, `title`, `legend` |
| ACTIVITY (30 of 53) | `title`, `legend`, and for the older, graph-laid-out form `entity`, `link`, `start_entity`, `end_entity`; the other 23 files (the newer, rule-laid-out form) carry no object markers |
| MINDMAP (12 of 91) | only `title` and `legend` |
| JSON, WBS, SALT, YAML | none (YAML: `title`) |

`data-link-type` values: `dependency` (every plain arrow, also in state and activity), `extension`,
`association`, `composition`, `aggregation`, `crowfoot`, `nested`.

Contents of a group, by kind:

- `entity` (class, interface, component, node...): its box (`rect` or `path`), a stereotype/icon
  `ellipse` plus `path` for class headers, text lines, and divider `line`s. Its `rect` is the node's
  bounding box.
- `cluster`: the frame `rect` or `path`, and its title text. Members are siblings, not children, so
  membership has to be derived from geometry.
- `link`: arrow head `polygon`s, the line as a `path` (Bezier) and the labels and multiplicities as
  `text`.
- `message`: arrow head (two `line`s or a `polygon`), the shaft `line`, and the label `text`, with the
  sequence number as a separate bold run.
- participant pieces: the head (box or icon plus name), the lifeline (dashed `line` over a transparent
  hit `rect`), the tail. Activation bars and notes are plain `g` without class, with an empty
  `title` child.
- Each group may contain a `title` element holding a tooltip text; it is not drawn.

## Consequences for the comparator

1. Sequence, class, description and state diagrams can be reduced to named objects with ends and
   labels, so T1 (content) can compare objects, not just text. Mindmap, JSON, WBS, SALT and the new
   activity diagram only offer text runs and shapes, so for them T1 and T2 work from text runs
   (text, style, position) and the canvas.
2. Names to compare are `data-qualified-name` and the names reached through `data-entity-1/2`;
   `id`, `data-source-line` and gradient ids are not stable between renderers and are not compared.
   Some link ends refer to generated entities (`GMN12`, notes) whose numbers are not meaningful.
3. Cluster membership, rank, and edge routing have no markers and are derived from boxes and paths.
4. For our renderer to be comparable at T1 it should emit the same markers (`class`,
   `data-qualified-name`, `data-entity-1/2`, `data-link-type`) on the types listed above. They are
   valid SVG and cost nothing. The comparator's `requireMarkers` setting turns the check off.
5. Text widths come with the SVG (`textLength`), so text boxes can be reconstructed without fonts.
6. Where a label wraps and, in some activity diagrams, the font size (the drawing is scaled to a
   maximum width) depend on font metrics. The font size under `scale N width` is `base x N / X` with `X` the diagram's natural
   width: [scale.md](scale.md). See `docs/decisions/0003-comparator-tolerances.md`.

## Corpus appearance comparison

Batik renders the original SVGs at a shared scale, downsampling only if the longest side exceeds
1000 pixels. It aligns the rasters at their top-left corners. T3 takes the lowest of three scores:
ink placement (the harmonic mean of ink precision and recall within two pixels), canvas dimensions
(the smaller-to-larger ratio on each axis after allowing two pixels), and colour (local foreground
matches and resolved background colour). If the resolved backgrounds disagree, the comparison uses
one shared background when it equals one of the resolved colours and makes up more than
half of the pixels on each raster's border and more than half of each raster's interior.
Pixel-identical canvases score 1. A score of 0.90 or above
passes. A Batik error records the affected side and fails T3 without a score for that image. See
[plan §5](../plan.md#5-what-match-means), [decision 1393](../decisions/1393-t3-canvas-and-colour.md)
and [decision 1403](../decisions/1403-t3-ratchet-semantics.md).
