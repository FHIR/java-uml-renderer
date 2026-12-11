# State diagrams

State diagrams (15 corpus files) describe resource life cycles such as a request's status values. They are graph
diagrams, laid out by the renderer's layered layout engine and matched to PlantUML on layout constraints rather than
coordinates ([Known differences](differences.md#graph-diagrams-same-constraints-not-same-coordinates)). Every example on
this page was rendered with the library.

## Example

```plantuml
@startuml
hide empty description
[*] --> Draft
Draft --> Active : submit
Draft : editable by the author
state Active {
  [*] --> Pending
  Pending --> InUse : start
  InUse --> Pending : pause
}
state check <<choice>>
Active --> check : review
check --> Completed : [ok]
check --> Revoked : [not ok]
state fork1 <<fork>>
state join1 <<join>>
Completed --> fork1
fork1 --> Archived
fork1 --> Notified
Archived --> join1
Notified --> join1
join1 --> [*]
Revoked --> [*]
note left of Draft : created by\nthe form
@enduml
```

## What is accepted

| Construct | Written as | Feature |
|-|-|-|
| State, alias, colour, description lines | `state "Waiting for review" as W`, `state W2 #lightblue`, `W : description line` | STA-01 |
| Start and end | `[*] --> A`, `A --> [*]` | STA-02 |
| Transitions with labels and direction hints | `A --> B : label`, `A -down-> B`, `A -> B`, self transitions | STA-03 |
| Composite states, nested | `state Active {` ... `}`, links into and out of them | STA-04 |
| Pseudo states | `<<choice>>`, `<<fork>>`, `<<join>>`, `<<end>>`, history `[H]` and `[H*]`, `<<entryPoint>>`, `<<exitPoint>>` | STA-05 |
| Concurrent regions | `--` or `||` between regions inside a composite state | STA-06 |
| Notes; hiding empty descriptions | `note left of A : text`, multi-line `end note`, `note "text" as N`; `hide empty description` | STA-07 |
| State colours | `skinparam state { ... }` | spec/state.md §9 |

Unlabelled parallel transitions between neighbouring states on one rank can fan out in declaration order. Start
and end circles can participate in top-to-bottom diagrams.

```plantuml
@startuml
state Running {
  [*] --> Reading
  Reading --> Reading : next
  --
  [*] --> Writing
  Writing --> [*]
}
state "Long name" as LN
[*] --> Running
Running --> LN
LN -right-> [H]
@enduml
```

```plantuml
@startuml
state Busy {
  [*] --> Working
  Working --> [H]
}
state Busy2 {
  state entry1 <<entryPoint>>
  state exit1 <<exitPoint>>
  entry1 --> Inner
  Inner --> exit1
}
[*] --> Busy
Busy --> Busy2
@enduml
```

## Not supported, and what happens

| Input | Result |
|-|-|
| A line that is not a state statement (for example a transition with no target, `A -> B ->`) | Error `Syntax Error?` at that line; no image. |
| A layout that runs out of its time budget | Error `The layout time budget was exceeded` at the block's `@start` line; no image, as for class diagrams (decision 1416; see the [error model](error-model.md#the-layout-time-budget)). |

No corpus state diagram uses concurrent regions, so their layout has only been compared on purpose-written cases.

## Evidence

Features STA-01 to STA-07 in [features.md](../features.md) §10. Behaviour: [spec/state.md](../spec/state.md) (sections 1 to
9), [spec/graph-layout.md](../spec/graph-layout.md). Corpus result: of 15 rendered state files, 14 pass T1 and 14 pass T2
(the other is a listed graph-layout exception) in `testdata/corpus/baseline/scorecard.json`.
