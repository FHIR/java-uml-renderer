# Activity diagrams

Two syntaxes draw activity diagrams. The current one (`start`, `:action;`, `if (...) then`) is laid out by fixed
structural rules and can match PlantUML's output closely; all 42 rendered corpus files of that kind pass the geometry
tier. The legacy one (`(*) --> "Activity"`) is a plain graph, laid out by the layered layout engine like a class
diagram. Every example on this page was rendered with the library.

## Current syntax

```plantuml
@startuml
title Medication review
start
:Receive request;
if (Valid?) then (yes)
  :Check interactions;
elseif (Repairable?) then (fix)
  :Correct it;
else (no)
  :Reject;
  stop
endif
fork
  :Notify pharmacy;
fork again
  :Update record;
end fork
repeat
  :Ask the patient;
repeat while (More questions?) is (yes) not (no)
while (Items left?) is (yes)
  :Process item;
endwhile (no)
switch (Route?)
case (oral)
  :Tablet;
case (iv)
  :Infusion;
endswitch
:Done; <<#palegreen>>
note right: all steps logged
stop
@enduml
```

| Construct | Written as | Feature |
|-|-|-|
| Actions, one or several lines, coloured | `:text;`, a `:` line continued until `;`, `:text; <<#palegreen>>` | ACT-01 |
| Bullet actions | `* action`, `** nested` | ACT-01 |
| Start and end | `start`, `stop`, `end` | ACT-02 |
| Decisions | `if (c) then (yes)` ... `elseif (c) then (x)` ... `else (no)` ... `endif` | ACT-03 |
| Switch | `switch (c)`, `case (x)`, `endswitch` | ACT-04 |
| Repeat loop | `repeat` ... `repeat while (c) is (yes) not (no)`, `backward :text;` | ACT-05 |
| While loop | `while (c) is (yes)` ... `endwhile (no)` | ACT-06 |
| Parallel flows | `fork`, `fork again`, `end fork`; `split`, `split again`, `end split` | ACT-07 |
| Swimlanes | `|Lane|`, `|#AntiqueWhite|Lane|` | ACT-08 |
| Frames | `partition Name {` ... `}`, `group`, `package`, `rectangle`, `card` | ACT-09 |
| Arrows and labels | `-> label;`, `-[#red,dashed]-> label;` | ACT-10 |
| Ending a flow | `detach`, `kill` | ACT-11 |
| Notes | `note right: text`, `note left`, multi-line `end note`, `floating note left: text` | ACT-12 |
| Shapes by stereotype | `:Receive; <<input>>`, `<<output>>`, `<<procedure>>`, `<<load>>`, `<<save>>`, `<<continuous>>`, `<<task>>` | ACT-13 |
| Connectors and labels | `(A)` draws a connector circle; `label name` draws nothing | ACT-14 |
| Styling | `<style>` with `activityDiagram { activity { ... } }` and the other activity selectors; `skinparam activityBackgroundColor`, `ActivityDiamondBackgroundColor`, `Padding`, `shadowing`, `conditionEndStyle hline`; `!theme plain` | ACT-15 |
| Title, links and Creole in actions | `title`, `[[url label]]`, `**bold**` in action text | ACT-16 |

```plantuml
@startuml
|Patient|
start
:Request refill;
|#AntiqueWhite|Pharmacy|
:Check stock;
-> in stock;
:Dispense;
|Patient|
:Collect;
partition Billing {
  :Charge;
}
detach
@enduml
```

```plantuml
@startuml
start
:A;
-[#red,dashed]-> retry path;
:B;
floating note left: a floating note
:C;
note right
  multi-line
  note
end note
stop
@enduml
```

### Forms that draw a banner instead of failing

PlantUML draws some outdated forms with a warning banner at the top of the image rather than rejecting them, and so
does this renderer, in its own words (the banner has the same place and size as PlantUML's, its text differs;
decision 1434). The image is produced and no issue is reported:

| Written as | Banner text |
|-|-|
| `#palegreen:Done;` | `Colour not drawn: '#palegreen:Done;' is an old form. To colour this action, write it as ':Done; <<#palegreen>>'` (the colour is not applied) |
| `#palegreen:Done` over several lines, `;` on a later line | `Old colour prefix on a multiline action: remove it and put <<#palegreen>> after the last ';'` |
| `group Intake` ... `end group` | `A '{' after 'group Intake' and a closing '}' are required` and `A '}' now ends a group; the 'end group' line is an old form` |

Write the modern form to avoid the banner.

### Not supported, and what happens

| Input | Result |
|-|-|
| An action with no closing `;` | The action runs on into the next lines; if no `;` follows, error `Syntax Error?` at the line that opened it. |
| SDL end characters (`:Receive>`, `:Send<`, `:A|`, `:A]`, `:A}`) | Not action endings, as in PlantUML: the action continues until a `;`. Use the stereotypes (`:Receive; <<input>>`). |
| `goto name` | Accepted; the jump back to the label is not drawn (ACT-14). |
| A text line that is not a statement | Error `Syntax Error?` at that line. |
| A `switch` inside an `if` branch, or a `switch` with a single `case` | Drawn; their placement still differs from PlantUML's on the purpose-written cases (see [Known differences](differences.md#open-causes-the-maintainers-stopped-on)). |

<!-- expect-error -->
```plantuml
@startuml
start
:never closed
stop
@enduml
```

Result: `diagram.puml:3: error: Syntax Error?` and no image (the action opened on line 3 is never closed).

## Legacy syntax

```plantuml
@startuml
(*) --> "Receive order"
"Receive order" --> "Check stock"
if "In stock?" then
  -->[yes] "Ship"
  --> (*)
else
  -->[no] "Back-order"
endif
"Back-order" --> ===B1===
===B1=== --> "Notify customer"
===B1=== --> "Reorder"
"Notify customer" -right-> (*)
@enduml
```

| Construct | Written as | Feature |
|-|-|-|
| Start, end and activities, named with `as` | `(*) --> "First step" as F`, `F --> (*)` | ACO-01 |
| Branches and labelled links | `if "c?" then` ... `else` ... `endif`, `-->[label] "Next"` | ACO-02 |
| Direction hints | `-right->`, `-up->`, `-down->`, `-left->` | ACO-03 |
| Synchronisation bars and partitions | `===B1===`, `partition Name {` ... `}` | ACO-04 |
| Notes | `note right of "Activity" : text` | spec/activity-legacy.md §8 |

In diagrams that use the legacy layout, unlabelled parallel links between neighbouring actions on one rank can
fan out in declaration order. Start and end circles can participate in top-to-bottom diagrams. A block containing
only two actions and their links, with no start node, keeps the ordinary routes.

```plantuml
@startuml
partition Intake {
(*) --> "Register"
}
"Register" -down-> "Assess"
"Assess" --> (*)
note right of "Assess" : by a nurse
@enduml
```

A legacy diagram with `(*)` whose layout runs out of its time budget fails with the error `The layout time budget was
exceeded` at the block's `@start` line and no image, as class diagrams do (decision 1416; see the
[error model](error-model.md#the-layout-time-budget)). One without `(*)`, only arrows between quoted names, is drawn
by the activity layout, and runs out as activity diagrams do: the error `layout budget exceeded` at line 0, no image.

## Evidence

Features ACT-01 to ACT-16 and ACO-01 to ACO-04 in [features.md](../features.md) §11 and §12. Behaviour:
[spec/activity.md](../spec/activity.md) (sections 1 to 16 and 20 to 23; banners in §2 and §10, SDL characters in §14,
`goto` in §13), [spec/activity-legacy.md](../spec/activity-legacy.md),
[decision 1385](../decisions/1385-activity-placement-increment-3.md) (open switch cases). Corpus result: 42 of 42 rendered current-syntax
files pass T1 and T2, and 11 of 11 legacy files pass T1 and T2, in `testdata/corpus/baseline/scorecard.json`.
