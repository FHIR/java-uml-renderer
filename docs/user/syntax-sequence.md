# Sequence diagrams

Sequence diagrams are the most common diagram in FHIR IGs (785 of the 1,730 corpus files). The renderer lays them out
by fixed rules (lifelines in declaration order, messages top to bottom), so the result can match PlantUML's output
closely: every rendered corpus sequence file passes the content and geometry tiers (see
[Known differences](differences.md)).

A block is a sequence diagram when its statements are sequence statements; nothing declares the type. Every example
on this page was rendered with the library.

## A first diagram

```plantuml
@startuml order-flow
title Placing an order
actor Clinician as C
participant "EHR client" as App
database Store
C -> App : choose medication
activate App
App -> Store : POST MedicationRequest
Store --> App : 201 Created
deactivate App
App -> App : refresh list
note right of App : shows the new\nrequest
@enduml
```

The name after `@startuml` (`order-flow`) becomes the file name `order-flow.svg`
([Pages and file names](pages-and-file-names.md)).

## Participants

| Construct | Written as | Feature |
|-|-|-|
| Participant, with display name and alias | `participant "EHR client" as App` | SEQ-01 |
| Actor | `actor Clinician` | SEQ-02 |
| Other shapes | `boundary`, `control`, `entity`, `database`, `collections`, `queue` | SEQ-03 |
| Implicit participant | first use in a message declares it | SEQ-04 |
| Colour, stereotype, order | `participant API <<service>> #EEF`, `order 10` | SEQ-05 |
| Multi-line participant body | `participant X [` ... `]` | SEQ-06 |
| Hide participants nobody talks to | `hide unlinked` | SEQ-29 |
| No participant boxes at the bottom | `hide footbox` | SEQ-28 |
| Grouping box | `box "Back end" #EEF` ... `end box` | SEQ-27 |

```plantuml
@startuml
participant Portal
actor Patient
boundary Gateway
control Router
entity Record
database Archive
collections Workers
queue Inbox
Patient -> Portal : sign in
Portal ->> Gateway : thin arrow
Gateway <-> Router : both ways
Router ->x Record : lost
Router ->o Archive : open end
Archive -\ Workers : upper half
Workers -[#red]> Inbox : red
Inbox -[bold]> Portal : bold
[-> Portal : from outside
Portal ->] : to outside
@enduml
```

## Messages

| Construct | Written as | Feature |
|-|-|-|
| Call and reply | `A -> B`, `A --> B`, reversed `B <- A`, `B <-- A` | SEQ-07 |
| Message to self | `A -> A : text` | SEQ-08 |
| Arrow heads | thin `->>`, both ends `<->`, half `-\` and `-/`, lost `->x`, open `->o` | SEQ-09 |
| From or to the edge of the diagram | `[-> A`, `A ->]`, `A -> : label` (same as `A ->] : label`), short `?->` | SEQ-10 |
| Arrow colour and style | `-[#red]>`, `-[bold]>` | SEQ-11 |
| Label line breaks | `\n` in the label | TXT-02 |
| Wrapping long labels | `skinparam maxMessageSize 80` | SEQ-35 |
| Label below the arrow for replies | `skinparam responseMessageBelowArrow true` | SEQ-30 |
| Label alignment | `skinparam sequenceMessageAlign left`, `right`, `center`, `direction` | SEQ-31 |
| Links in labels | `[[url label]]` | SEQ-38 |

## Activation, creation and numbering

| Construct | Written as | Feature |
|-|-|-|
| Activation bars | `activate X`, `deactivate X`, nested, coloured (`activate X #FFBBBB`) | SEQ-12 |
| Shortcuts on a message | `A -> B ++ : call`, `B --> A -- : done`, `**` (create), `!!` (destroy) | SEQ-13 |
| Automatic activation | `autoactivate on` | SEQ-14 |
| Return to the caller | `return label` | SEQ-15 |
| Create and destroy | `create X`, `destroy X` | SEQ-16 |
| Numbering | `autonumber`; with start, step and format (`autonumber 10 5 "<b>[000]"`); `autonumber stop`, `resume`, `inc` | SEQ-17, SEQ-18 |

```plantuml
@startuml
hide footbox
skinparam responseMessageBelowArrow true
skinparam maxMessageSize 80
box "Back end" #EEF
participant API
participant DB
end box
participant Client
autonumber 10 5 "<b>[000]"
Client -> API : request with a long label that should wrap at the message size
create Worker
API -> Worker : start
API -> DB : query
DB --> API : rows
return done
destroy Worker
autonumber stop
Client -> API : unnumbered
@enduml
```

## Groups, references, notes and separators

| Construct | Written as | Feature |
|-|-|-|
| Groups | `alt`/`else`, `opt`, `loop`, `par`, `break`, `critical`, `group`, nested, closed with `end` | SEQ-19 |
| Group with a secondary label | `group Retry [up to three times]`, links allowed in the title | SEQ-20 |
| Notes | `note left of A`, `note right of A`, `note over A, B`, single or multi-line (`end note`), coloured | SEQ-21 |
| Other note shapes and placements | `note across`, `hnote`, `rnote`, notes on the same row with `&` | SEQ-22 |
| Reference box | `ref over A, B : text` | SEQ-23 |
| Divider | `== Phase two ==` | SEQ-24 |
| Delay | `...` or `...text...` | SEQ-25 |
| Extra space | `|||` or `||45||` | SEQ-26 |

```plantuml
@startuml
autonumber
participant Client
participant Server
participant Cache
alt cached
  Client -> Cache : read
  Cache --> Client : hit
else not cached
  Client -> Server ++ : read
  loop for each page
    Server -> Server : fetch page
  end
  Server --> Client -- : pages
end
opt audit
  Server -> Server : log
end
group Retry [up to three times]
  Client -> Server : again
end
par
  Client -> Cache : warm
else
  Client -> Server : ping
end
== Phase two ==
...later...
ref over Client, Server : see the login diagram
note over Client, Server : shared note
hnote over Cache : hexagonal
|||
@enduml
```

## Parallel messages, anchors and pages

`!pragma teoz true` is accepted and changes nothing: the reference output is the same with or without it. The forms
below work either way (SEQ-40).

| Construct | Written as | Feature |
|-|-|-|
| Message on the same row as the previous one | start the line with `&` | SEQ-40 |
| Anchored duration arrow | `{start} A -> B : ...`, later `{end} ...`, then `{start} <-> {end} : 2 s` | SEQ-40 |
| Page break | `newpage` or `newpage Title` (one SVG per page) | SEQ-39, SRC-04 |

```plantuml
@startuml
!pragma teoz true
participant A
participant B
participant C
A -> B : one
& B -> C : at the same time
newpage Second page
A -> C : two
@enduml
```

```plantuml
@startuml
{start} A -> B : begin
B -> B : work
{end} B -> A : finish
{start} <-> {end} : 2 s
@enduml
```

The duration label is written twice at the same position in the SVG, as PlantUML does; it looks like one label.

## Appearance settings

These `skinparam` settings are read for sequence diagrams (SEQ-30 to SEQ-37; general styling is on
[Styling](styling.md)): `responseMessageBelowArrow`, `sequenceMessageAlign`,
`boxPadding`, `style strictuml`, `maxMessageSize`, the `skinparam sequence { ... }` group (arrow, lifeline,
participant, actor and group colours, fonts and thickness), `actorStyle awesome` and `actorStyle hollow`, plus the page
settings shared by all diagrams (`backgroundColor`, `shadowing`, fonts, `scale`, `dpi`, `svgDimensionStyle`,
`topurl`).

`skinparam lifelineStrategy solid` and `nosolid` are accepted and have no effect: lifelines stay dashed, as they do in
PlantUML (SEQ-32; [spec/sequence.md](../spec/sequence.md) §10.3).

```plantuml
@startuml
skinparam style strictuml
skinparam sequenceMessageAlign center
skinparam actorStyle awesome
actor U
participant P
U -> P : centred
P -> P ++ : self
P --> U -- : reply
@enduml
```

Title, header, footer, caption and legend work as in every diagram ([Text and Creole](text-and-creole.md) and
[Styling](styling.md)).

## Not supported, and what happens

| Input | Result |
|-|-|
| A line that is not a sequence statement (for example `this is not a statement`) | Error `Syntax Error?` at that line; no image. |
| `end` or `else` with no open group | Error `Cannot create group` at that line. |
| `<style>` rules for sequence elements | Ignored without a message, except `HorizontalAlignment` of `note`. Use `skinparam` instead. PlantUML honours `participant`, `lifeLine`, `group` and furniture rules here, so this is a known difference. |
| `skinparam participantPadding 20` | Accepted and ignored; the image carries a banner, where PlantUML's does, pointing to the `<style>` rule PlantUML honours instead: `Pad participants with a style (ParticipantPadding is ignored):` and the rule. The words are this renderer's own (decision 1434). This renderer ignores that `participant { Padding … }` rule too (see `<style>` rules above), so participant spacing does not change either way. |
| A note row joined with a leading `/` | Drawn, with a banner saying the form is old and `&` should be written instead: `Beginning a note with '/' joins it to the previous note's row; that form is old, so use '&' now.` (decision 1434). |
| A participant name that starts with `$` (`participant $p`, `A -> $p`) | Not a sequence name: in a block with other sequence lines (such as `A -> B`) the line is `Syntax Error?`; `participant $p as P` is too. When every line also reads as a description diagram (`participant $p` alone, or with `$p -> B`), the block becomes one: the line is a keyword-less element named `participant` with the tag `$p`, so an actor named `participant` is drawn, and `$p -> B` adds the actors `$p` and `B`. Quote the name instead: `participant "$p" as P`. What PlantUML does with these lines was not checked. An undefined `$p` is left as written by the [preprocessor](preprocessor.md); a defined `!$p` variable is replaced first. |
| `url of P is [[url]]` | Error `Syntax Error?` at that line; write `participant P [[url]]` instead ([Text and Creole](text-and-creole.md)). |
| `mainframe` | Accepted, the frame is not drawn (COM-11). |
| `skinparam monochrome`, `skinparam handwritten` | Accepted and ignored, no message (STY-11, STY-12 not built). |

<!-- expect-error -->
```plantuml
@startuml
participant A
A -> B : fine
this is not a statement
@enduml
```

Result: `diagram.puml:4: error: Syntax Error?` and no image. The [error model](error-model.md) explains line numbers.

## Evidence

Features SEQ-01 to SEQ-41, SRC-04, TXT-02 in [features.md](../features.md) §6. Behaviour:
[spec/sequence.md](../spec/sequence.md) (sections 1 to 11; teoz and anchors in 17.1 and 17.4),
[spec/style-blocks.md](../spec/style-blocks.md) §4 (what PlantUML does with sequence `<style>` rules),
[spec/errors.md](../spec/errors.md) §4. Corpus result: 761 of 761 rendered sequence files pass T1 and T2 in
`testdata/corpus/baseline/scorecard.json`.
