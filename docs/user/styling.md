# Styling: skinparam, style blocks, themes and colours

Three mechanisms change how a diagram looks: `skinparam` lines, `<style>` blocks and built-in themes. Unknown settings
are ignored, so a diagram written for PlantUML never fails because of a setting this renderer does not know; the
setting simply has no effect. Every example on this page was rendered with the library.

## skinparam

```plantuml
@startuml
skinparam backgroundColor #FAFAF5
skinparam shadowing false
skinparam defaultFontName Arial
skinparam class {
  BackgroundColor #FFF8E0
  BorderColor #806000
  ArrowColor #404040
}
skinparam classBackgroundColor<<Profile>> #E0F0FF
skinparam unknownThing 42
class Patient <<Profile>>
class Practitioner #lightgreen
class Org #FFFFFF/#C0C0FF
Patient --> Practitioner
Patient --> Org
@enduml
```

| Construct | Written as | Feature |
|-|-|-|
| One setting | `skinparam name value` | STY-04 |
| A group of settings | `skinparam class {` ... `}`, `skinparam sequence {` ... `}` | STY-05 |
| Per stereotype | `skinparam classBackgroundColor<<Profile>> #E0F0FF` | STY-06 |
| Unknown name | ignored, no message | STY-09 |
| Shadows | `skinparam shadowing true` or `false` | STY-13 |
| Page background | `skinparam backgroundColor #FAFAF5`, also `transparent` | COM-08 |
| No fixed size on the SVG root | `skinparam svgDimensionStyle false` | COM-06 |
| Resolution factor | `skinparam dpi 150` (multiplies `scale`; implemented for sequence diagrams) | COM-09 |
| Link prefix | `skinparam topurl https://...` | COM-07 |

The settings each diagram type reads are listed on its syntax page. The corpus uses 185 distinct skinparam names;
[survey/skinparams.csv](../survey/skinparams.csv) lists them with counts.

## Colours

| Form | Example | Feature |
|-|-|-|
| Hex | `#ABC`, `#AABBCC`, with alpha `#FF000080` | STY-01 |
| Named | `#lightgreen`, `#AntiqueWhite`; in `skinparam` and `<style>` values also without `#` (`lightyellow`) | STY-01 |
| Transparent | `transparent`, `#transparent` | STY-01 |
| Gradient | `#FFFFFF/#C0C0FF` on an element (drawn as an SVG `linearGradient`) | STY-02 |
| Inline element style | `class A #back:lightblue;line:red;line.dashed;text:navy`; on a relation `A --> B #red;line.dashed` | STY-03 |

```plantuml
@startuml
class A #back:lightblue;line:red;line.dashed;text:navy
class B ##[dashed]blue
A --> B
@enduml
```

An unknown colour name on an element (`class A #nosuchcolour`) is the error `No such color` at that line. In a
`skinparam` value it is ignored.

## Style blocks

A `<style>` ... `</style>` block holds CSS-like rules: `selector { Property value }`, with nested selectors, `.class`
selectors matched by `<<class>>` stereotypes, and properties such as `BackgroundColor`, `LineColor`, `LineThickness`,
`LineStyle`, `FontColor`, `FontSize`, `FontName`, `FontStyle`, `Padding`, `Margin`, `RoundCorner`, `MaximumWidth`,
`MinimumWidth`, `HorizontalAlignment` (STY-07). Property and selector names are not case-sensitive. A block must come
before the first diagram statement.

Which rules act depends on the diagram type:

| Diagram type | Rules that act |
|-|-|
| Mindmap, WBS | `mindmapDiagram` / `wbsDiagram`, `node`, `rootNode`, `leafNode`, `boxless`, `arrow`, `:depth(n)`, `.class`, `root` ([Mindmaps](syntax-mindmap.md)) |
| Activity (current syntax) | `activityDiagram`, `activity`, `diamond`, `arrow`, `partition`, `swimlane`, `note`, `start`, `element`, `.class` |
| Description | element selectors such as `rectangle { BackgroundColor pink }` |
| Class | `class` (also written `interface`, `enum`, `abstract` or `entity`), `.class` alone or nested in `class` (matched by `<<class>>`), `note`, `arrow`, `package` (also `folder`, `namespace`, `rectangle`, `frame`), `stereotype`, `root` / `element` / `document` (font properties only), and the page furniture `title`, `header`, `footer`, `caption`, `legend`; optionally inside `classDiagram { ... }`. Properties read: `BackgroundColor` (not on `arrow`), `LineColor`, `LineThickness`, `FontColor`, `FontSize`, `FontName`, `FontStyle`, `RoundCorner`. A `class` font rule also reaches the members and the stereotype; `header { FontSize }` also sets the class names |
| Object | the same rules, but none reaches the object boxes except `header { FontSize }` (object names) and the `root` font properties: `object { ... }` leaves them unchanged, and of `class { ... }` only `RoundCorner` reaches them (it rounds the object boxes' corners too) |
| JSON | `jsonDiagram { node { BackgroundColor ... } }` |
| Sequence | only `HorizontalAlignment` in a `note` rule; every other rule is ignored (PlantUML honours more here: see [Known differences](differences.md#styling-and-theme-gaps)) |

```plantuml
@startuml
<style>
activityDiagram {
  activity {
    BackgroundColor #FFE0E0
  }
}
</style>
start
:Step;
stop
@enduml
```

A `<style>` block with no `</style>` is an error at the line that opened it.

## Themes

`!theme <name>` applies a built-in theme at that line: a `skinparam` or `<style>` written after it overrides the theme,
one written before it is overridden. The four built-in themes are `plain`, `spacelab`, `toy` and `vibrant` (PRE-09).
They are complete for sequence, activity and mindmap diagrams; description and state diagrams take part of the theme
layer (colours of the start and end states, for example), and some settings, such as the legend frame under `plain`,
are still open.

```plantuml
@startuml
!theme plain
participant A
participant B
A -> B : plain theme
@enduml
```

| Input | Result |
|-|-|
| `!theme <name>` for any other name | Error `Theme '<name>' is unavailable` at that line; no image for that block (other blocks in the file still render). |
| `!theme <name> from <dir>` | Error `Theme '<name>' cannot be loaded from <dir>`; theme files are never read (PRE-10). |

<!-- expect-error -->
```plantuml
@startuml
!theme cerulean
A -> B
@enduml
```

Result: `diagram.puml:2: error: Theme 'cerulean' is unavailable` and no image.

## Not supported, and what happens

| Input | Result |
|-|-|
| `skinparam` with a name and no value | Error `Syntax Error?` at that line (ERR-10). |
| `skinparam monochrome true` | Only the class spot of a class diagram turns grey; every other colour is unchanged; no message (STY-11). |
| `skinparam handwritten true` | Lines are not jittered. Class, object and description (component, deployment, use case) diagrams show, inside the image, a banner where PlantUML shows one, in this renderer's words (decision 1434): `Use a '!option handwritten true' line; skinparam handwritten is outdated syntax`; other types ignore it. No issue is reported (STY-12). The banner names PlantUML's replacement: this renderer ignores `!option handwritten` too, with the warning `!option handwritten is ignored`, and jitters no lines either way. |
| `skinparam participantPadding` | Ignored. Sequence, current-syntax activity and description images show a banner about it where PlantUML's do, in this renderer's words: `Pad participants with a style (ParticipantPadding is ignored):` followed by the `<style>` rule (`participant {`, `Padding N`, `}`) PlantUML honours instead (decision 1434). This renderer ignores that style rule in sequence diagrams as well ([Style blocks](#style-blocks)), so participant spacing is unchanged either way. |
| A `<style>` rule for an element or property not listed above | Ignored, no message. |

## Evidence

Features STY-01 to STY-15, COM-05 to COM-09, PRE-09, PRE-10, ERR-10 in [features.md](../features.md) §2, §4 and §5.
Behaviour: [spec/style-blocks.md](../spec/style-blocks.md) (sections 1 to 4 and 6), [spec/themes.md](../spec/themes.md)
(sections 2 and 7), [spec/defaults.md](../spec/defaults.md), [spec/scale.md](../spec/scale.md). The `<style>` support per
family was checked against the code (`SeqStyle`, `ActStyle`, `TreeStyle`, `ClassStyleBlocks`) and by rendering.
