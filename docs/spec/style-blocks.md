# `<style>` blocks (STY-07): observable behaviour

Status: measured 2026-12-02 on the pinned oracle (PlantUML 1.2026.10, Smetana layout pragma, SANDBOX
profile, SVG without metadata, macOS, Java 21; see each `oracle.json`). Written for WP-2.1. This describes
what the output looks like and what input the oracle accepts, not how it is produced. Clean-room: every
statement comes from probes we wrote, from the corpus (21 files in 13 repositories use `<style>`; mostly mindmap and
activity) and from the public language documentation used only as a list of feature names.

Probes: `testdata/features/style/STY-07-style-blocks/` (`STY-07/<image>`, 26 variants, language and syntax), plus the
per-family style probes `MM-09` (mindmap, 24 variants), `WBS-01/l`, `ACT-15/a-k` (activity), `JSN-01/q` (JSON); sources `case.puml`, output `official/<image>.svg`.
Related: [mindmap.md](mindmap.md) section 9, [activity.md](activity.md) section 15, [data.md](data.md), [defaults.md](defaults.md),
[sequence.md](sequence.md).

## 0. What the corpus uses

| Block | Files | Where |
|---|---|---|
| `mindmapDiagram { .green { BackgroundColor lightgreen } ... }` with `<<green>>` on nodes | 6 / 4 (HL7-cz hdr) | mindmap |
| `legend { Padding 20 }` | 3 (HL7-cz) | mindmap |
| `element { MinimumWidth 150 }` | 4 (hl7ch ch-vacd) | activity |
| `element { HorizontalAlignment center }` | 1 | activity |
| `file { BackGroundColor APPLICATION; LineThickness 1; LineColor black }` | 6 (hl7-be, IHE) | description diagrams |
| `rectangle { MinimumWidth 250; MinimumHeight 90 }`, `rectangle { LineColor transparent }` | 2 | description |
| `title`, `header`, `footer` with `HorizontalAlignment`, `FontSize`, `FontColor` | 1 (hl7-eu idea4rc) | any |
| `root { FontName ...; FontSize; FontColor $VAR; BackgroundColor $VAR }`, `agent { ... }` inside a theme file | 1 (IHE RO) | theme |

## 1. Block syntax (STY-07/a-t)

- `<style>` on its own line opens, `</style>` on its own line closes. A block may stand anywhere **before the first diagram statement**; a block written after the content is **ignored** (STY-07/e: nodes keep the default look).
  Several blocks are merged (STY-07/d). A block without `</style>` is the error `Unclosed <style> block: '</style>' is missing` (STY-07/o). A missing closing `}` in a block that has `</style>` is tolerated (STY-07/n).
- Inside: `selector { property value ... }`. Selectors can be nested (`mindmapDiagram { node { ... } }`); the diagram wrapper is optional (`node { }` at top level works, MM-09/k; `root { }` too). `element { }` applies to every element (ACT-15/h).
  Several selectors separated by commas share a body (`node, boxless { FontColor red }`, STY-07/c). A selector chain on one line (`mindmapDiagram node { ... }`) is the error `Error in style definition: Property 'mindmapDiagram' declared outside of any block` (STY-07/p).
- Properties and selectors are **case-insensitive** (`backgroundcolor`, `BackGroundColor`, `LINECOLOR`, STY-07/a, b; the corpus writes `BackGroundColor`); class names `.a` and `.A` are the same class (STY-07/s).
- One property per line; the value is the rest of the line. `Property: value` with a colon is accepted, and so is a trailing `;` (MM-09/q, r). Two properties on one line make an invalid value (STY-07/w: `BackgroundColor pink  LineColor red` gives a white fill).
- Comments: a full line `' ...` and `/' ... '/` block comments are ignored; a trailing `' comment` **after** a value becomes part of the value and ruins it (STY-07/f: the fill became `#FFF`, the block comment before `LineColor red` worked).
- Unknown properties and unknown selectors are ignored without error (MM-09/r). An invalid colour value is not an error: the colour becomes **white** (`#FFF`) (STY-07/h: `nosuchcolour`; STY-07/t: undefined `$x`; STY-07/f). (In skinparams and inline `[#c]` tags an unknown name is `No such color`.)
- Values: colour names, `#name`, `#rrggbb` (both spellings accepted, STY-07/g), written back as short hex (`#FFC0CB`, `#F00`); numbers; fonts by name.
- Preprocessor variables (`$GRAY_80`) are replaced before the block is read; an undefined one is an invalid value (STY-07/t).

## 2. Cascade (STY-07/i, j, r; MM-09/e, l, m, v)

- Rules whose selectors match the same element are merged property by property.
- For equal specificity the later rule in the source wins (`node { BackgroundColor red }` then `node { BackgroundColor green }` gives green, STY-07/j; two `node` rules with different properties both apply, STY-07/i).
- Specificity classes seen: inline tag (`[#colour]`, `<<#colour>>`) > `.class` (stereotype) > the element selectors (`node`, `rootNode`, `leafNode`, `boxless`, `activity`, ... and `:depth(n)`), which are equal to each other and decided by order. `:depth(n)` is mindmap
  specific: depth 0 is the root.
- A selector inside the diagram wrapper is more specific than the same element at top level (STY-07/r: top level `node { FontSize 20 }` then `mindmapDiagram { node { FontSize 10 } }` gives 10; the reverse order was not probed).
- `root { BackgroundColor c }` paints the canvas with a full size `rect` (`x=0 y=0`, `style="stroke:none;"`) **and** is inherited by every element that has no more specific colour (mindmap: nodes take the colour, STY-07/m, MM-09/j; activity: `activityDiagram { BackgroundColor }` likewise,
  also start and stop shapes, ACT-15/a). The same effect comes from `skinparam BackgroundColor`, which only paints the canvas (MM-10/j).
- `root { FontName, FontSize, FontColor }` applies to all text (STY-07/m: Courier 20 px red); the canvas and boxes of that probe are `#FFFFE0`.

## 3. Properties seen to act

| Property | Effect | Probe |
|---|---|---|
| `BackgroundColor` | fill of the shape (inherits from `root`) | STY-07/a, MM-09/a |
| `LineColor` | stroke colour (`transparent` allowed in the corpus) | STY-07/b, MM-09/d |
| `LineThickness` | stroke width | STY-07/q, MM-09/d |
| `LineStyle n` | `stroke-dasharray:n,n` | MM-09/p |
| `FontColor`, `FontSize`, `FontName`, `FontStyle bold\|italic` | text | MM-09/d, p |
| `Padding` (1 or 4 values) | inner space of boxes; for the legend: box = text + 2 x padding, text at padding (default 5): `legend { Padding 20 }` gives 56.488 high | STY-07/k, q, MM-09/d, t, u |
| `Margin` (1 or 4 values, top right bottom left) | outer space; changes the gaps between boxes (mindmap: gap = 30 + margins horizontally, margins added vertically) | MM-09/d, s, u |
| `RoundCorner` | corner radius (0 removes `rx`) | MM-09/d |
| `MaximumWidth` | wraps text | MM-09/n |
| `MinimumWidth`, `MinimumHeight` | minimum box size (`element { MinimumWidth 150 }` makes every activity action 150 wide, centred) | ACT-15/h |
| `HorizontalAlignment` | text alignment inside boxes (`center`) and, for `title`/`header`/`footer`, position (`right`, `center`) | MM-09/o, STY-07/l, STY-07/z |
| `Shadowing` | no visible effect in the probes | MM-09/p |

Padding 30 with a 20 px font gives a `72.646 x 83.555` mindmap box for the text `R` (text + 60, line + 60) (STY-07/q).

## 4. Selectors that exist per diagram type

Measured selector names that changed the output (everything else is unmeasured; see the family documents):

- Mindmap and WBS: `mindmapDiagram` / `wbsDiagram`, `node`, `rootNode`, `leafNode`, `boxless`, `arrow`, `.class`, `:depth(n)`, `root` (MM-09, WBS-01/l).
- Activity: `activityDiagram`, `activity`, `diamond`, `arrow`, `partition`, `swimlane`, `note`, `start`, `.class`, `element` (ACT-15). `end { }` and `fork { }` did not act.
- Sequence (STY-07/u, v): `participant { BackgroundColor, LineColor, FontColor, Padding }` (**Padding 20 works here**: heads 56.488 high and 49.659 wide, while `skinparam ParticipantPadding` only prints a warning, sequence.md 1.4);
  `sequenceDiagram { participant, arrow, note, lifeLine, group }` with `lifeLine { LineColor blue }` (lifeline `stroke:#00F`) and `group { BackgroundColor yellow }` (the group frame gets a fill rect `fill #FF0`, STY-07/v). `arrow` and `note` rules in STY-07/v were not inspected.
- JSON: `jsonDiagram { node { BackgroundColor } }` (JSN-01/q).
- Page furniture, any diagram: `title`, `header`, `footer`, `caption` (`FontSize`, `FontColor`, `HorizontalAlignment`; STY-07/l: header `FontSize 18`, title 24 px blue, caption 20 px), `legend { Padding }` (STY-07/k).
- Description diagrams: `rectangle`, `file`, `agent`, `element` are used in the corpus; only `rectangle { BackgroundColor }` was probed (STY-07/x: pink fill). `classDiagram { class { ... } }` was probed with the two-properties-on-one-line mistake only (STY-07/w) and is unmeasured.

## 5. Not measured

- Gradients and `transparent` as a style value; `LineStyle` other than 5; `Shadowing`; `Diagonal`; `HyperLinkColor`; `RoundCorner` with the sequence participant; the cascade between `element` and a diagram wrapper beyond STY-07/r; `<style>` inside included files; `!theme`
  (themes carry `<style>` blocks, the IHE RO theme in the corpus); style rules for `legend` colours; dark mode / `skinparam style strictuml`.

## 6. Class and object diagrams: furniture selectors (2026-12-03)

Measured in `STY-07-style-blocks-class-furniture` (blocks a to g; details and numbers in [class.md](class.md) section 15.7):
`header { FontSize }` also sets the name line of every class and object; `title`, `footer`, `caption` and `legend` act on the page
element only (`FontSize`, `FontColor`, and for `legend` `BackGroundColor`, whose legend fill replaces `#DDD`); `arrow { FontSize }` acts
on link labels and cardinalities. This section only records that the sets of section 3 are not the same per family: in a class diagram the
furniture selectors are honoured and `header` has a second target. The corpus files that need it: `idea4rc` (two files).
The legend fill rules of the themes are in [themes.md](themes.md) section 14.
