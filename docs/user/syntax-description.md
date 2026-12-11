# Description diagrams: component, deployment and use case

PlantUML calls component, deployment and use case diagrams *description* diagrams: one set of element keywords,
containers and links. The corpus has 283 of them. Like class diagrams they are graph diagrams, laid out by the
renderer's own layered layout engine and matched to PlantUML on layout constraints rather than coordinates
([Known differences](differences.md#graph-diagrams-same-constraints-not-same-coordinates)). Every example on this page
was rendered with the library.

## Components

```plantuml
@startuml
skinparam componentStyle uml2
package "Server" {
  [Terminology] as Term
  component "FHIR API" as Api
  database "Store" as Db
}
node "Browser" {
  [Viewer]
}
cloud Internet
interface REST
Viewer --> Internet
Internet --> REST
REST - Api
Api --> Db
Api ..> Term : lookup
note bottom of Db : PostgreSQL
@enduml
```

## Deployment

```plantuml
@startuml
node "App server" as srv {
  artifact "app.war" as war
}
storage Files
folder Config
frame Cluster {
  card Card1
  file Log
}
queue Events
agent Monitor
rectangle Box {
  collections Batch
}
srv --> Files
war ..> Config
Monitor --> Events
Box --> Cluster
@enduml
```

## Use cases

```plantuml
@startuml
left to right direction
actor Patient
actor :Care team: as Team
rectangle "Patient portal" {
  usecase "Book appointment" as UC1
  (View results) as UC2
}
Patient --> UC1
Patient --> UC2
Team --> UC2
UC1 .> UC2 : <<include>>
@enduml
```

## What is accepted

| Construct | Written as | Feature |
|-|-|-|
| Agent | `agent Name` | CMP-01 |
| Rectangle, also as a container | `rectangle R`, `rectangle "Title" {` ... `}` | CMP-02 |
| Component and its shorthand; component style | `component "FHIR API" as Api`, `[Viewer]`; `skinparam componentStyle uml1`, `uml2`, `rectangle` | CMP-03 |
| Other element shapes | `package`, `node`, `cloud`, `folder`, `frame`, `database`, `card`, `storage`, `artifact`, `file`, `collections`, `queue`, `stack`, `hexagon`, `person`, `label` | CMP-04 |
| Containers nested to any depth | `package Outer { node Mid { folder Inner { [Deep] } } }` | CMP-05 |
| Actor and its shorthand; actor style | `actor Patient`, `:Care team: as Team`; `skinparam actorStyle awesome` | CMP-06 |
| Use case and its shorthand | `usecase "Book appointment" as UC1`, `(View results) as UC2` | CMP-07 |
| Interface and its shorthand | `interface REST`, `() "Socket" as Sock` | CMP-08 |
| Ports on a component or deployment node | `port p1`, `portin "Request" as in1`, `portout out1` inside a container body | CMP-09 |
| Links | `-->`, `..>`, `--`, `-`, `-(0)-`, labels, direction hints, `-[hidden]-`, length (`-`, `--`, `---`), colour and style (`-[#blue,dashed]->`) | CMP-10 |
| Links to and from containers | `Deep --> Outer` (clipped at the container border) | CMP-11 |
| Main direction | `left to right direction` | CMP-12 |
| Notes | `note left of X : text`, `note bottom of X`, `note "text" as N` then `N .. X` | CMP-13 |
| Keep elements together | `together {` ... `}` | CMP-14 |
| Sprites and icons in elements | `<$sprite>`, `<&icon>` in labels, `<<$sprite>>` as a stereotype | CMP-15 |
| ArchiMate elements | `archimate #Business "Order handling" <<business-process>> as oh` (alias last), and the ArchiMate library macros | CMP-16 |
| Element skinparams and corners | `skinparam rectangle { ... }`, `skinparam component { ... }`, `skinparam roundCorner 10` | CMP-17 |
| Anonymous groups | `rectangle {` ... `}` with no name | CMP-20 |
| `<style>` rules | `rectangle { BackgroundColor pink }` and the other element selectors ([Styling](styling.md#style-blocks)) | STY-07 |

The ArchiMate library and the `archimate` keyword are covered on
[Icons, sprites and libraries](icons-and-libraries.md#archimate).

Unlabelled parallel links between neighbouring elements on one rank can fan out in declaration order. This applies
to supported pairs of agents, rectangles and use cases that share a slot centre line. Stick-figure actors can
participate in top-to-bottom diagrams. Circles keep their ordinary routes.

Ports draw as labelled squares on the container border. Use the port name or alias at either end of a link.
In plain description diagrams, sibling ports have separate squares and ordinary children stay clear of the
border. Links to outside elements can go around the container to reach the port from outside. Routing can
still cross a container in crowded or nested diagrams.

```plantuml
@startuml
component Server {
  port p1
  portin in1
  portout out1
}
[Client] --> p1
out1 --> [Client]
@enduml
```

## Not supported, and what happens

| Input | Result |
|-|-|
| A statement no description element accepts | Error `Syntax Error?` at that line; no image. |
| A port declaration at the diagram root | Error `Declare the port within an element body`; no image for the block. |
| An `archimate` element with the alias before the stereotype (`archimate #Business "X" as x <<business-process>>`) | Error `Syntax Error?` at that line. Put `as x` last. |
| Class elements mixed with description elements | Needs `allowmixing`; the diagram is then a class diagram ([Class and object diagrams](syntax-class-object.md#not-supported-and-what-happens)). |
| Ports on a container placed on a side other than the bottom, links to ports | Accepted; placement was only measured for the simplest cases (spec description.md §13). |
| A layout that runs out of its time budget | Error `The layout time budget was exceeded` at the block's `@start` line; no image, as for class diagrams (see the [error model](error-model.md#the-layout-time-budget)). |

## Evidence

Features CMP-01 to CMP-17, CMP-20, STY-07 in [features.md](../features.md) §9 and §14. Behaviour:
[spec/description.md](../spec/description.md) (sections 1 to 12 and 16), [spec/graph-layout.md](../spec/graph-layout.md),
[decision 1416](../decisions/1416-layout-budget-and-limits.md) (budget behaviour of the other graph families, decided
from open point 1 of [decision 1394](../decisions/1394-class-layout-budget-error.md)). Corpus result: of 248 rendered description files, 247 pass T1 and 233 pass T2; the other 15 are listed
graph-layout exceptions in `testdata/corpus/baseline/exceptions.md`.
