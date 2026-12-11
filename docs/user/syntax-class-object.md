# Class and object diagrams

Class diagrams (372 corpus files) and object diagrams (94) are FHIR's data-model pictures. They are *graph* diagrams:
the renderer places boxes with its own layered layout engine. The boxes, their text, links and the connections are
the same as PlantUML's; the positions are not copied but must satisfy the same layout constraints (see
[Known differences](differences.md#graph-diagrams-same-constraints-not-same-coordinates)). Every example on this page
was rendered with the library.

## A first class diagram

```plantuml
@startuml
hide empty members
skinparam linetype ortho
package "Clinical" {
  class Encounter {
    +status : code
    +period : Period
    --
    +close()
  }
  abstract class DomainResource
  interface Identifiable
  enum Status {
    planned
    finished
  }
}
class Patient <<Resource>> [[https://hl7.org/fhir/patient.html]]
Patient : +birthDate : date
DomainResource <|-- Patient
DomainResource <|-- Encounter
Identifiable <|.. Patient
Encounter "0..*" --> "1" Patient : subject >
Encounter -right-> Status
Encounter o-- "0..*" Location
Patient -[hidden]- Status
note right of Patient : the subject\nof care
@enduml
```

## Classes and members

| Construct | Written as | Feature |
|-|-|-|
| Class with alias, quoted name, stereotype, link, colour | `class "Order<T>" as Order`, `class Patient <<Profile>> [[https://example.org]] #FFFFFF` (in that order: stereotype, link, colour) | CLS-01 |
| Body with fields and methods | `class X {` ... `}` | CLS-02 |
| Member added from outside | `Patient : +birthDate : date` | CLS-03 |
| Body separators, with optional titles | `--`, `..`, `==`, `__`, `.. title ..` | CLS-04 |
| Visibility | `+`, `-`, `#`, `~` (icons), plain characters with `skinparam classAttributeIconSize 0` | CLS-05 |
| Modifiers | `{static}`, `{abstract}`, `{field}`, `{method}` | CLS-06 |
| Kinds | `abstract`, `interface`, `enum`, `annotation`, `struct`, `entity` | CLS-07 |
| Generics and inheritance keywords | `class Box<T> extends Shape implements Marker` | CLS-08 |
| Custom spot | `class Spot << (S,#FF7700) singleton >>` | CLS-18 |
| Links on members and classes | `[[url]]` in a member or after the class name | CLS-23 |
| Box widths | `skinparam sameClassWidth true`, `skinparam minClassWidth 80` | CLS-27 |
| Class colours, also per stereotype | `skinparam class { ... }`, `skinparam classBackgroundColor<<Profile>> #E0F0FF` | CLS-28, STY-06 |

## Relations

| Construct | Written as | Feature |
|-|-|-|
| Line kinds and ends | `--`, `..`, `-->`, `<|--`, `<|..`, `*--`, `o--`, `..>`, `..|>`, `--*`, `--o` | CLS-09 |
| Crow's-foot ends | `}o--||` and the other `|`, `o`, `{`, `}` combinations | CLS-10 |
| Labels and end labels (cardinalities) | `A "1" -- "0..*" B : label` | CLS-11 |
| Reading direction of a label | `: subject >`, `: < owner` | CLS-12 |
| Direction hints | `-up->`, `-down->`, `-left->`, `-right->` (also `-u->`, `-l->`, ...) | CLS-13 |
| Hidden relation (layout only) | `A -[hidden]- B` | CLS-14 |
| Length, which sets the rank distance | `-` same rank, `--` next rank, `---` two ranks | CLS-15 |
| Colour, dash, thickness | `-[#red,dashed,thickness=2]->`, `A --> B #red;line.dashed` | CLS-16, STY-03 |
| Association class | `(Order, Item) .. LineInfo` | CLS-24 |
| Lollipop interface | `Service ()- IRead`, with `IRead` declared first (`interface IRead`) | CLS-24 |
| n-ary association nodes | `diamond D`, `circle C` | CLS-29 |
| Routing style for all edges | `skinparam linetype ortho` or `polyline` | CLS-25 |
| Spacing | `skinparam nodesep 30`, `skinparam ranksep 40` | CLS-26 |
| Main direction | `left to right direction` | COM-10, LAY-05 |
| Keep a group together | `together {` ... `}` | CLS-22 |

In class and object diagrams, unlabelled parallel relations between neighbouring boxes on one rank can fan out in
declaration order. Hidden relations reserve a place in the fan. In a flat pair, member-qualified ends such as
`A::field -r-> B::field` attach to the class outlines. Fanned map-row links leave the map outline and use dependency
arrowheads. [Known routing differences](differences.md#graph-diagrams-same-constraints-not-same-coordinates)

```plantuml
@startuml
left to right direction
class "Order<T>" as Order
class Item {
  {static} count : int
  {abstract} price() : Money
}
Order *-- "1..*" Item
Order ..> Item : uses
Order --> Customer #red;line.dashed
(Order, Item) .. LineInfo
together {
  class A
  class B
}
A -- B
namespace billing {
  class Invoice
}
Invoice --> Order
diamond D
Order --> D
D --> Item
class Spot << (S,#FF7700) singleton >>
@enduml
```

## Packages, notes, hide and show

| Construct | Written as | Feature |
|-|-|-|
| Packages, nested | `package "Clinical" {` ... `}` | CLS-19 |
| Package styles | `<<Frame>>`, `<<Rectangle>>`, `<<Folder>>`, `<<Node>>`, `<<Cloud>>`, `<<Database>>` after the name | CLS-19 |
| Namespaces and separators | `namespace billing {` ... `}`, `set separator ::` | CLS-20 |
| Notes | `note left of X : text`, `note top of X`, multi-line with `end note`, `note "text" as N` then `N .. X`, `note on link`, on a member (`note left of Body::visible`) | CLS-21 |
| Hide and show | `hide empty members`, `hide empty fields`, `hide empty methods`, `hide members`, `hide circle`, `hide stereotype`, `hide <<x>> stereotype`, `hide X circle`, `show X stereotype`, `remove X` | CLS-17, STY-14 |

```plantuml
@startuml
class A
class B
A --> B
note on link : on the link
class C
C : +field
note top of C : top note
note "floating" as N
N .. C
@enduml
```

## Object diagrams

| Construct | Written as | Feature |
|-|-|-|
| Object with fields | `object "pat-1 : Patient" as p {` ... `}`, or `obs1 : code = 8867-4` | OBJ-01 |
| Map table | `map "Contact" as c {` with `key => value` rows `}` | OBJ-02 |
| Link from a map row | `system *-> Other` inside the map (declare `Other` first), or `c::value --> p` after it | OBJ-03 (partial: drawn from the box, not from the row) |
| Relations, hints, hidden edges | as in class diagrams | OBJ-04 |
| Icons in text | `<&icon>` | OBJ-05 |

```plantuml
@startuml
object "pat-1 : Patient" as p {
  gender = female
  birthDate = 1970-01-01
}
object obs1
obs1 : code = 8867-4
obs1 : value = 72
map "Contact" as c {
  system => phone
  value => +1 555 0100
}
obs1 --> p : subject
p --> c
@enduml
```

## Not supported, and what happens

| Input | Result |
|-|-|
| A class body left open (`class A {` with no `}`) | Error `Syntax Error?` at the line that opened it; no image. |
| A colour before the link (`class Patient #FFFFFF [[url]]`) | Error `Syntax Error` at that line. Write the link first. |
| A lollipop to an undeclared interface (`Service ()- IRead` alone) | Error `No class IRead` at that line. |
| A qualified association (`A [key] -- B`, `A [k1] -- [k2] B`) | Accepted; the link is drawn and the qualifier is read but not drawn: no box and no text. PlantUML's stored output for exactly these two lines draws no qualifier either (CLS-24, version 1.2026.10). Directed or styled forms (`A [key] --> B`) are read and drawn the same way here, but PlantUML's output for them was not recorded. No corpus file uses a qualifier. |
| A class name that starts with `$` (`class $Cedar`) | When nothing else in the block is class syntax (`class $Cedar` alone, or with only links such as `$Cedar --> B`), the block becomes a description diagram: the line is read as a keyword-less element named `class` with the tag `$Cedar` (the rule for bare names with a `$tag`), so an actor named `class` is drawn, and `$Cedar` in a link is a separate actor. When the block also declares another class (before or after), or the line opens a body (`class $Cedar {`), `class $Cedar` is a class named `$Cedar`. A quoted name always works: `class "$Cedar" as Cedar`. What PlantUML does with this line was not checked. An undefined `$name` is left as written by the [preprocessor](preprocessor.md); a defined `!$name` variable is replaced first. |
| A row-anchored map link (OBJ-03) | The edge is drawn from the map box, not from the row (LAY-15). |
| A diagram whose layout exceeds the layout time budget | Error `The layout time budget was exceeded` at the block's `@start` line; no image ([error model](error-model.md#the-layout-time-budget)). |
| Class and description elements in one diagram | Needs `allowmixing` before the first element. The diagram is then a class diagram whose `component`, `actor`, `usecase` and similar elements take their description shapes (SRC-11, spec/description.md §12.1; not yet compared in detail with PlantUML). |

<!-- expect-error -->
```plantuml
@startuml
class A {
  +x : int
@enduml
```

Result: `diagram.puml:2: error: Syntax Error?` and no image.

## Evidence

Features CLS-01 to CLS-29, OBJ-01 to OBJ-05, STY-03, STY-06, STY-14, COM-10, LAY-01 to LAY-35 in
[features.md](../features.md) §7, §8, §14. Behaviour: [spec/class.md](../spec/class.md) (sections 1 to 11),
[spec/object.md](../spec/object.md), [spec/graph-layout.md](../spec/graph-layout.md), [spec/errors.md](../spec/errors.md)
§4 and §11, [decision 1394](../decisions/1394-class-layout-budget-error.md) (budget error). Corpus result: of 484 rendered
class and object files, 483 pass T1 and 460 pass T2; the other 24 are listed graph-layout exceptions in `testdata/corpus/baseline/exceptions.md`; counts from
`testdata/corpus/baseline/scorecard.json`.
