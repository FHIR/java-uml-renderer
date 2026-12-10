# Text and Creole formatting

Labels, notes, member lines, node text and legends accept *Creole*: a small wiki-like markup plus a few HTML-like tags.
The same markup works in every diagram type. Text is written to the SVG as real `<text>` elements, so it stays
searchable and selectable. Every example on this page was rendered with the library.

## Example

```plantuml
@startuml
participant "**Bold** and //italic//" as A
participant "<color:#1060A0>coloured</color> <size:18>big</size>" as B
A -> B : ""mono"" __under__ --strike-- ~~wave~~
A -> B : <b>b</b> <i>i</i> <u>u</u> <s>s</s> <back:yellow>marked</back> <font:Courier>courier</font>
note over A
  * first point
  * second point
  ** nested
  # numbered
  ----
  |= Code |= Meaning |
  | A | active |
  | I | inactive |
end note
B -> A : first line\nsecond line
B -> A : see [[https://hl7.org/fhir the spec]]
B -> A : with tooltip [[https://hl7.org/fhir{FHIR home} link]]
B -> A : escapes <U+2192> &#8594; ~**not bold**
@enduml
```

## What is accepted

| Construct | Written as | Feature |
|-|-|-|
| Line breaks | `\n`; `\l` and `\r` end a line aligned left or right | TXT-02 |
| Links | `[[url]]`, `[[url label]]`, `[[url{tooltip} label]]` | TXT-03 |
| Link on a whole element | `class Patient [[url]]`, `participant P [[url]]` | TXT-04 |
| Link set separately | `url of Patient is [[url]]` (also `url for`, and without `is`), in class, object and description diagrams; it links the whole element, as `class Patient [[url]]` does. In all three, every form may come before or after the element, and a name that is no element is ignored. In class and object diagrams a short name is looked up from the package the line is written in, as the end of a relation is (`url of A` inside package `Q` links `Q.A`); outside any package it names an element of that name outside packages, else the first one declared in a package, and `Q.A` names one exactly. In description diagrams the name is compared with each element's full name and with its last part, so a short name links every element of that name. Not in sequence diagrams (see below) | TXT-05 |
| Prefix for relative links | `skinparam topurl https://build.fhir.org/ig/example/` | COM-07 |
| Wiki-style emphasis | `**bold**`, `//italic//`, `""monospace""`, `__underline__`, `--strike--`, `~~wave~~` | TXT-06 |
| HTML-like tags | `<b>`, `<i>`, `<u>`, `<s>`, `<color:#hex>` or `<color:name>`, `<back:colour>`, `<size:18>`, `<font:Courier>` | TXT-07 |
| Tables | rows of `\| cell \| cell \|` and bold header cells starting with `\|=`, in notes and legends | TXT-08 |
| Lists | `*` bullets, `#` numbers, nested by repeating the character | TXT-09 |
| Horizontal rules | `----` (the rule legends use), `====`, `....`, titled `..title..` | TXT-10 (legend rules done; other rule forms partial) |
| Unicode escapes | `<U+2192>`, `&#8594;` | TXT-12 |
| Non-Latin text | any script; see [Non-Latin text](non-latin-text.md) | TXT-13 |
| Icons and sprites | `<&icon>`, `<$sprite>`; see [Icons, sprites and libraries](icons-and-libraries.md) | TXT-14, TXT-15 |
| Wrapping | `skinparam maxMessageSize` (sequence), `skinparam wrapWidth` (graph diagrams), `MaximumWidth` in `<style>` (mindmap) | TXT-18 |
| Escapes and guillemets | `~` before markup shows it literally; quoted names; `<<x>>` is shown as `«x»` | TXT-19 |

Use `<back:yellow>marked</back>` or `<back:#FFFF00>marked</back>` to highlight a text run, including
inside a table cell. A cell colour such as `<#yellow>` fills the whole cell. Background tags with a short
hex colour or a name prefixed with `#` appear as literal text wherever they occur. State transition labels accept
the six-digit hex form.

A title, header, footer, caption and legend take Creole too:

```plantuml
@startuml
title Order flow
header draft
footer page footer
caption Figure 1
legend right
  | Colour | Meaning |
  | green | done |
endlegend
A -> B : go
@enduml
```

Links become `<a>` elements with the target in `href` and the tooltip (or the target) in `title`. A target with a scheme
that is not allowed, such as `javascript:`, is written with an empty `href`; the original text stays only in the
tooltip:

```plantuml
@startuml
skinparam topurl https://build.fhir.org/ig/example/
class Patient [[StructureDefinition-patient.html]]
class Bad [[javascript:alert(1)]]
url of Patient is [[StructureDefinition-patient.html{The profile}]]
Patient --> Bad
@enduml
```

## Not supported, and what happens

None of these is an error, except `url of` in a sequence diagram; otherwise the image is produced and no issue is
reported.

| Input | Result |
|-|-|
| `url of P is [[url]]` in a sequence diagram | Error `Syntax Error?` at that line; no image. Whether PlantUML accepts the line there has not been checked. Write the link on the declaration instead: `participant P [[url]]` (TXT-04). |
| `<img:...>` or `<img src=...>` | The text `(Cannot decode)` is drawn instead of the image (TXT-16; nothing is ever fetched). |
| `<sub>`, `<sup>`, `<code>`, `<plain>` | Shown literally, tags included (TXT-17). |
| Emoji shortcodes `<:smile:>`, LaTeX, AsciiMath | Shown literally (TXT-20, out of scope). Emoji characters typed directly are drawn as text. |
| Tree drawing with `|_` lines | Accepted; the result has not been compared with PlantUML's (TXT-11). |

```plantuml
@startuml
A -> B : H<sub>2</sub>O and x<sup>2</sup>
A -> B : <code>code</code>
A -> B : <:smile:>
@enduml
```

## Evidence

Features TXT-01 to TXT-20, COM-01 to COM-04, COM-07 in [features.md](../features.md) §3 and §5. Behaviour:
[spec/creole-tables.md](../spec/creole-tables.md), [spec/defaults.md](../spec/defaults.md) §1, §5 and §10,
[spec/sequence.md](../spec/sequence.md) §9 (links), [spec/text-nonlatin.md](../spec/text-nonlatin.md) §11 (guillemets),
[spec/openiconic.md](../spec/openiconic.md), [spec/sprites.md](../spec/sprites.md).
