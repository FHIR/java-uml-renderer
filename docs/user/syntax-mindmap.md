# Mindmaps

A mindmap is a `@startmindmap` ... `@endmindmap` block: a tree of nodes drawn outwards from a root. The 91 corpus
mindmaps all pass the content, geometry and appearance tiers. Every example on this page was rendered with the
library.

## Example

```plantuml
@startmindmap
* FHIR
** Resources
*** Patient
*** [[https://hl7.org/fhir/observation.html Observation]]
** Exchange
***_ REST
***[#lightblue] Messaging
-- Terminology
--- CodeSystem
---:ValueSet
multi-line;
@endmindmap
```

## What is accepted

| Construct | Written as | Feature |
|-|-|-|
| Hierarchy by bullet count | `*`, `**`, `***`; a space after the bullets is optional | MM-01 |
| Branches right or left of the root | `+` bullets go right, `-` bullets go left | MM-02 |
| Hierarchy by indentation | single `*` bullets indented by a consistent unit (spaces or one tab) | MM-03 |
| Side switch and direction | `left side`, `right side`; `left to right direction` (default), `right to left direction`, `top to bottom direction`, `bottom to top direction` | MM-04 |
| Node without a box | `**_ text` | MM-05 |
| Node colour | `**[#lightblue] text` | MM-06 |
| Multi-line node | `**:first line` ... `last line;` | MM-07 |
| Links and Creole in nodes | `[[url label]]`, `**bold**`, `<b>`, `//italic//` and the rest of [Text and Creole](text-and-creole.md) | MM-08 |
| Styles | `<style>` with `mindmapDiagram { node, rootNode, leafNode, boxless, arrow, :depth(n), .class }`, and `<<class>>` at the end of a node | MM-09 |
| Page settings | `title`, `header`, `footer`, `caption`, `legend`, `scale`, `skinparam topurl` and the other page skinparams | MM-10 |

Several lines with a single bullet start several trees, drawn one under the other.

```plantuml
@startmindmap
<style>
mindmapDiagram {
  node {
    BackgroundColor lightyellow
  }
  :depth(1) {
    BackgroundColor lightgreen
  }
}
</style>
+ Root
++ Right A
++ Right B
-- Left
@endmindmap
```

```plantuml
@startmindmap
top to bottom direction
* Root
** A
** B
@endmindmap
```

```plantuml
@startmindmap
* Root
  * Child
    * Grandchild
  * Child 2
@endmindmap
```

## Errors

| Input | Result |
|-|-|
| A node shallower than the previous one that does not return to an open level (`* R`, `*** S`, `** T`) | Error `Bad indentation` at that line; no image. |
| Indentation that jumps more than one level (`* Root`, `  * A`, `      * too deep`) | Error `error42L` at that line. |
| Indentation that is not a multiple of the first indent (`* Root`, `  * A`, `   * odd`) | Error `Bad indentation` at that line. |
| A bullet more than one level deeper than the root (`* R`, `*** S`) | Accepted: `S` is drawn as a child of `R`. |
| A bullet more than one level deeper than a node that is not the root (`* R`, `** A`, `**** B`) | Error `error42L` at that line. |
| A multi-line node with no closing `;` | Error `Syntax Error?` at the line after the opener. |
| A text line with no bullet | Error `Syntax Error?` at that line. |

<!-- expect-error -->
```plantuml
@startmindmap
* R
*** S
** T
@endmindmap
```

Result: `diagram.puml:4: error: Bad indentation` and no image.

## Evidence

Features MM-01 to MM-10 in [features.md](../features.md) §13. Behaviour: [spec/mindmap.md](../spec/mindmap.md) (sections
1 to 10), [spec/style-blocks.md](../spec/style-blocks.md). Corpus result: 91 of 91 rendered mindmap files pass T1, T2 and
T3 in `testdata/corpus/baseline/scorecard.json`.
