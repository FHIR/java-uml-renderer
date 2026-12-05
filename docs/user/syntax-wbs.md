# Work breakdown structures

A work breakdown structure is a `@startwbs` ... `@endwbs` block. It is written like a [mindmap](syntax-mindmap.md) but
drawn as an organisation chart: the root on top, children below. The corpus has one such file, and it passes every tier.
Every example on this page was rendered with the library.

## Example

```plantuml
@startwbs
<style>
wbsDiagram {
  node {
    BackgroundColor #E0F0FF
  }
}
</style>
* Guide
**[#lightgreen] Profiles
**_ Notes
**:Multi
line;
@endwbs
```

## What is accepted

The same node syntax as mindmaps: `*` bullets for depth, `+` and `-` bullets, `_` for a node without a box,
`[#colour]`, multi-line `:` ... `;` nodes, Creole and links in node text, `<style>` with `wbsDiagram { ... }` (the
selectors of the mindmap page), and the page settings (`title`, `caption`, `legend`, `scale`, `skinparam`).

With `+` and `-` bullets a child is placed to the right or the left of the previous one, so `-- Plan` after
`++ Design` and `++ Build` is drawn before them:

```plantuml
@startwbs
+ Project
++ Design
++ Build
-- Plan
@endwbs
```

## Errors

| Input | Result |
|-|-|
| A second root (`* One`, then `* Two`) | Error `WBS diagram only accepts one root first declared.` at the second root; no image. |
| A level skipped (`* R`, then `**** skip`) | Error `Bad tree structure` at that line. |
| `left side` or `right side` | Error `Syntax Error?` at that line (mindmap only). |

<!-- expect-error -->
```plantuml
@startwbs
* One
* Two
@endwbs
```

Result: `diagram.puml:3: error: WBS diagram only accepts one root first declared.` and no image.

## Evidence

Feature WBS-01 in [features.md](../features.md) §13. Behaviour: [spec/mindmap.md](../spec/mindmap.md) §11. Corpus result:
1 of 1 rendered WBS file passes T1, T2 and T3 in `testdata/corpus/baseline/scorecard.json`.
