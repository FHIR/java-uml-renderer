# PlantUML feature inventory

The documented PlantUML features, and what this renderer does with each one. Written 2026-12-09 against the code at commit `398c7089`; the PlantUML side is version 1.2026.1 or later (decision D11 in [plan.md](plan.md)).

[features.md](features.md) works from the other end: it lists what the FHIR implementation-guide corpus uses, ranks it by evidence and tracks the work. This page starts from PlantUML's documentation, so it also lists many things nobody in the corpus uses. Where an item has a row in features.md, the row's ID is given and linked (for example [SEQ-12][s6]). Corpus evidence is quoted only from features.md, and only for the exact row that measured it; "no features.md row" means the corpus was not measured for the item, which is not the same as a measured zero. This page adds no counts of its own.

Related: [features.md](features.md) (corpus-driven feature grid) · [user/README.md](user/README.md) (user documentation) · [user/differences.md](user/differences.md) (known differences) · [user/accepted-losses.md](user/accepted-losses.md) (accepted losses).

## Method

- **What PlantUML documents** comes from plantuml.com, read on 2026-12-09: the home page's list of diagram types and features, and the pages on sequence, class, state and activity diagrams, teoz, colours, the preprocessor, themes, the standard library and the command line. The other areas (use case, component, deployment, object, mind map, WBS, JSON, YAML, Creole, sprites, skin parameters, `<style>`) are listed from general knowledge of the same documentation. The list may not be exhaustive: PlantUML has many small options that are not documented in one place.
- **What this renderer does** comes from its documentation ([user/](user/README.md), [spec/](spec/), [decisions/](decisions/), [features.md](features.md)), from reading the code where needed (for example the list of recognised block kinds in `UmlRenderer`), and from **probes**: about 680 small diagrams written for this page and its review round, rendered with the command-line runner built from commit `398c7089`. Each probe was checked for an image or an error, and where it mattered for the text, colours, links or shapes in the SVG, or compared byte for byte with a control probe. The probes were ad hoc and are not committed; they were kept only in a local, git-ignored folder.
- PlantUML itself (the oracle) was **not** run for this page. A probe shows what this renderer does; it does not show that PlantUML does the same, and a status of "supported" does not mean the output was compared with PlantUML's.
- Much of this repository's own evidence *is* oracle-observed: the specs, the stored official output of the feature cases and many decisions record what PlantUML drew. Where such a record shows that PlantUML behaves the same way as this renderer (a notice banner, an ignored setting), the Notes say "same as PlantUML per <reference>". Those notes are the only statements on this page about PlantUML's behaviour that rest on observation; such items are not listed as gaps.
- The descriptions are written in this page's own words. No documentation text or example was copied.

## Status vocabulary

| Status | Meaning |
|-|-|
| **Supported** | Parsed and drawn. Not a claim of identical output: [user/differences.md](user/differences.md) lists known differences. |
| **Partial** | Some forms or effects work; the Notes say what is missing. |
| **Ignored** | A recognised statement is accepted without an error but has no effect on the image (a warning or a banner appears in some cases, as the Notes say). |
| **Not supported** | The feature is unavailable. The Notes name what is observed instead: *error, no image*; *drawn as literal text*; *placeholder*; *silently dropped*; or *unknown option* for the command-line runner. |
| **Out of scope** | Deliberately not built, by an owner decision, [features.md §17][s17] or [user/accepted-losses.md](user/accepted-losses.md); the Notes cite which, and name what is observed. |

Two markers qualify a row:

- **‡** after a status: the status comes from this repository's documentation or code and was not confirmed by a probe.
- **†** after a feature name: the feature's existence or exact form was not confirmed on plantuml.com.

## Summary

Counts of table rows per status. One row can stand for a family of related forms, and some features appear in more than one section (for example `mainframe`, `skinparam shadowing`, `json` blocks, `newpage`, teoz and `hide stereotype`), so rows are not unique features. The counts compare areas; they do not measure PlantUML.

| Area | Supported | Partial | Ignored | Not supported | Out of scope | Rows |
|-|-|-|-|-|-|-|
| Diagram types | 16 | 1 | 0 | 8 | 13 | 38 |
| Sequence diagrams | 31 | 2 | 9 | 5 | 0 | 47 |
| Class diagrams | 25 | 2 | 7 | 6 | 0 | 40 |
| Object diagrams | 4 | 1 | 0 | 0 | 0 | 5 |
| Use case diagrams | 6 | 2 | 1 | 1 | 0 | 10 |
| Component and deployment diagrams | 15 | 0 | 1 | 0 | 0 | 16 |
| Activity diagrams, current syntax | 19 | 1 | 3 | 6 | 0 | 29 |
| Activity diagrams, legacy syntax | 5 | 0 | 0 | 0 | 0 | 5 |
| State diagrams | 10 | 1 | 2 | 1 | 0 | 14 |
| Mind maps and work breakdown structures | 9 | 2 | 0 | 1 | 0 | 12 |
| JSON and YAML data | 4 | 1 | 0 | 1 | 0 | 6 |
| Common commands | 16 | 0 | 5 | 1 | 0 | 22 |
| Text and Creole | 12 | 1 | 0 | 6 | 2 | 21 |
| Icons, sprites and images | 4 | 1 | 1 | 0 | 1 | 7 |
| Styling: colours, skin parameters, `<style>` and themes | 6 | 8 | 2 | 3 | 1 | 20 |
| Preprocessor | 13 | 4 | 1 | 14 | 1 | 33 |
| Standard library | 2 | 0 | 0 | 0 | 2 | 4 |
| Layout engines and pragmas | 1 | 1 | 1 | 0 | 2 | 5 |
| Output formats and command line | 2 | 0 | 0 | 9 | 2 | 13 |
| **Total** | **200** | **28** | **33** | **62** | **24** | **347** |

## 1. Diagram types

Kinds started with their own `@start…` line are listed by that line; kinds written inside `@startuml` by their first characteristic line.

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Sequence diagram (`@startuml`) | Supported | [SEQ-01][s6] to [SEQ-41][s6] | Section 2. |
| Use case diagram | Supported | [CMP-06][s9], [CMP-07][s9] | Section 5. |
| Class diagram | Supported | [CLS-01][s7] to [CLS-29][s7] | Section 3. |
| Object diagram | Supported | [OBJ-01][s8] to [OBJ-05][s8] | Section 4. |
| Activity diagram, current syntax | Supported | [ACT-01][s11] to [ACT-16][s11] | Section 7. |
| Activity diagram, legacy syntax | Supported | [ACO-01][s12] to [ACO-04][s12] | Section 8. |
| Component diagram | Supported | [CMP-01][s9] to [CMP-17][s9] | Section 6. |
| Deployment diagram | Supported | [CMP-04][s9] | Section 6: every deployment element keyword drew in a probe. |
| State diagram | Supported | [STA-01][s10] to [STA-07][s10] | Section 9. |
| Mixed class and description elements (`allowmixing`) | Partial | [SRC-11][s1], [CMP-09][s9] | Class and component elements draw together. Ports and their links draw in both plain description and class-mixed diagrams. The `[C]` bracket shorthand in a mixed diagram is *error, no image* (`Syntax Error?` at that line). |
| ArchiMate diagram (`archimate` keyword and the library) | Supported | [CMP-16][s9], [PRE-11][s2] | |
| Mind map (`@startmindmap`) | Supported | [MM-01][s13] to [MM-10][s13] | Section 10. |
| Work breakdown structure (`@startwbs`) | Supported | [WBS-01][s13] | Section 10. |
| JSON data (`@startjson`) | Supported | [JSN-01][s13], [JSN-03][s13] | Section 11. |
| YAML data (`@startyaml`) | Supported | [JSN-02][s13] | Section 11. |
| JSON data inside another diagram (`json X { ... }`) | Not supported | no features.md row | *Error, no image* in every probe. When the `json` block comes first in the block the message is the stale "This diagram type is not yet supported (only sequence diagrams can be rendered)"; after a message or a class, component, use case, node or state element it is `Syntax Error?` at the `json` line. Both are documented in [user/accepted-losses.md](user/accepted-losses.md#the-only-sequence-diagrams-message). |
| Timing diagram (`robust`, `concise`, `clock`, `binary` in `@startuml`; `@starttiming` †) | Out of scope | [§17][s17] | *Error, no image*: `Syntax Error?` for the lines in `@startuml`; "Unknown diagram type" at line 0 for `@starttiming`. |
| Gantt chart (`@startgantt`, task lines in `@startuml`) | Out of scope | [§17][s17] | *Error, no image*: "The diagram type '@startgantt' is not yet supported" at line 1; `Syntax Error?` for task lines. |
| Chronology (`@startchronology`) | Out of scope | [§17][s17] | *Error, no image*: "Unknown diagram type" at line 0, as PlantUML reports it per [decision 1336](decisions/1336-start-kind-provenance.md). |
| Network diagram (`@startnwdiag`, `nwdiag { ... }`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" for the block kind, `Syntax Error?` inside `@startuml`. `@startpacketdiag` † gives "Unknown diagram type". |
| Salt wireframe (`@startsalt`, `salt` in `@startuml`) | Out of scope | [§17][s17], D10 in [plan.md](plan.md), [decision 1414](decisions/1414-owner-answers-after-m7.md) item 17 | *Error, no image*. The in-diagram form's message still says only sequence diagrams can be rendered (recorded in [user/accepted-losses.md](user/accepted-losses.md)). |
| Ditaa (`@startditaa`, `ditaa` in `@startuml`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" or `Syntax Error?`. |
| Graphviz DOT (`@startdot`, `digraph` in `@startuml`) | Not supported | no features.md row | *Error, no image*. `@startdot`: "not yet supported" at line 1. `digraph` on one line gives the stale "only sequence diagrams" message; spread over several lines, `Syntax Error?` (both documented in [user/accepted-losses.md](user/accepted-losses.md#the-only-sequence-diagrams-message)). [§17][s17] excludes external Graphviz as a layout engine, not DOT input. |
| EBNF (`@startebnf`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" at line 1. |
| Regular expression (`@startregex`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" at line 1. |
| Entity relationship, Chen notation (`@startchen`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported", or `Syntax Error?` for Chen lines in `@startuml`. |
| Information engineering entities (crow's-foot ER in a class diagram) | Supported | [CLS-07][s7], [CLS-10][s7] | `entity` with `*` mandatory fields and crow's-foot ends drew. `@startie` † is not a kind: "Unknown diagram type". |
| Specification and Description Language shapes | Supported | [ACT-13][s11] | SDL stereotypes on activity actions draw their shapes. |
| Mathematics (`@startmath`, `@startlatex`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" at line 1. |
| Chart (`@startchart`) | Not supported | no features.md row | *Error, no image*: "not yet supported" at line 1. [ERR-12][s16] and [decision 1336](decisions/1336-start-kind-provenance.md) only record how the kind is reported. |
| Files and folders tree (`@startfiles`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" at line 1. |
| Git graph (`@startgit`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" at line 1. |
| Board (`@startboard`) | Out of scope | [§17][s17] | *Error, no image*: "not yet supported" at line 1. |
| Standalone Creole (`@startcreole`) | Not supported | no features.md row | *Error, no image*: "The diagram type '@startcreole' is not yet supported" at line 1. |
| Other recognised kinds: `@startflow`, `@starthcl`, `@startdef`, `@startproject`, `@startwire` † | Not supported | no features.md row | *Error, no image*: "not yet supported" at line 1. The recognised kinds are fixed in the code; [decision 1336](decisions/1336-start-kind-provenance.md) records how they are reported, not that they are out of scope. |
| `@startjcckit` † | Not supported | no features.md row | *Error, no image*: "Unknown diagram type" at line 0, which [decision 1336](decisions/1336-start-kind-provenance.md) records as PlantUML's own outcome. |
| Special diagrams: version, licence, font list, sprite list, OpenIconic list, standard-library list, theme list, skin-parameter list, version check, sudoku | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| Colour palette diagram (`colors`, `colors <colour>`) | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |

## 2. Sequence diagrams

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Participant kinds: participant, actor, boundary, control, entity, database, collections, queue | Supported | [SEQ-01][s6] to [SEQ-03][s6] | |
| Alias, quoted names, multi-line names, implicit participants | Supported | [SEQ-01][s6], [SEQ-04][s6] | |
| Participant colour, stereotype, custom spot, `order` | Supported | [SEQ-05][s6] | |
| Participant body in brackets | Supported | [SEQ-06][s6] | |
| Participant names that start with `$` | Partial | no features.md row | A quoted label (`participant "$p" as P`) works. A bare `$p` is no sequence name: with other sequence lines it is `Syntax Error?`; `participant $p` alone or with `$p -> B` reads as a bare element `participant` with the tag `$p` and makes a description diagram. PlantUML's behaviour is not recorded; documented in [user/syntax-sequence.md](user/syntax-sequence.md), [decision 1446](decisions/1446-url-of-qualifiers-dollar-names.md). |
| Messages: solid, dotted, reversed, self | Supported | [SEQ-07][s6], [SEQ-08][s6] | |
| Arrow heads: thin, half, lost, circle-ended, bidirectional, crossed | Supported | [SEQ-09][s6] | |
| Incoming and outgoing messages (`[->`, `->]`), short form `?` | Supported | [SEQ-10][s6] | |
| Arrow colour, bold and dashed styles | Supported | [SEQ-11][s6] | |
| Slanted messages with a duration (`->(10)`) | Not supported | no features.md row | *Error, no image*. With implicit participants the message is the stale "only sequence diagrams can be rendered"; after declared participants it is `Syntax Error?` (both documented in [user/accepted-losses.md](user/accepted-losses.md#the-only-sequence-diagrams-message)). |
| Activation, deactivation, nesting, activation colour | Supported | [SEQ-12][s6] | |
| Lifeline shortcuts `++ -- ** !!` and combinations | Supported | [SEQ-13][s6] | |
| `autoactivate`, `return` | Supported | [SEQ-14][s6], [SEQ-15][s6] | |
| `create` (with a kind), `destroy` | Supported | [SEQ-16][s6] | |
| `autonumber`: plain, start, step, format, `stop`, `resume`, `inc`, multi-level | Supported | [SEQ-17][s6], [SEQ-18][s6] | |
| `%autonumber%` variable in text | Not supported | no features.md row | *Drawn as literal text*. |
| Groups: `alt`/`else`, `opt`, `loop`, `par`, `break`, `critical`, `group` with secondary label | Supported | [SEQ-19][s6], [SEQ-20][s6] | |
| Group colours | Partial | [SEQ-19][s6] | A background alone (`alt #LightBlue Text`) and a border colour alone (`alt#Gold Text`) work. Both together (`alt#Gold #LightBlue Text`) apply the border colour, lose the background and print `#LightBlue Text` in the label. |
| Notes: left, right, over one or two, across, on messages, coloured, `hnote`, `rnote` | Supported | [SEQ-21][s6], [SEQ-22][s6] | |
| Notes joined on one row with `&` | Supported | [SEQ-22][s6] | |
| Notes joined on one row with a leading `/` | Supported | [SEQ-22][s6] | The notes share a row and a notice banner says the form is old; same as PlantUML per [spec/sequence.md](spec/sequence.md) §1.4 (banner reworded, [decision 1434](decisions/1434-drawn-warning-texts-reworded.md)). |
| `ref over` (one line and multi-line) | Supported | [SEQ-23][s6] | |
| Dividers, delays, spacing `\|\|\|` and `\|\|N\|\|` | Supported | [SEQ-24][s6] to [SEQ-26][s6] | |
| `box` round participants, nested boxes | Supported | [SEQ-27][s6] | |
| `hide footbox`, `show footbox` | Supported | [SEQ-28][s6] | |
| `hide unlinked` | Supported | [SEQ-29][s6] | |
| `hide stereotype` | Ignored | [STY-15][s4] | Stereotypes stay visible. |
| Links on participants and in messages and notes | Supported | [SEQ-38][s6] | |
| `url of P is [[...]]` | Not supported | [TXT-05][s3] (~15 overall) | *Error, no image*: `Syntax Error?` at that line. Documented; whether PlantUML accepts it here is not recorded ([decision 1446](decisions/1446-url-of-qualifiers-dollar-names.md)). |
| `newpage` (several images), with a title | Supported | [SEQ-39][s6], [SRC-04][s1] | |
| `ignore newpage` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| `mainframe` | Ignored | [COM-11][s5] (0) | Frame not drawn; output identical to the control. |
| Teoz: parallel messages `&`, anchors and durations | Supported | [SEQ-40][s6] | |
| Teoz `partition` † | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. The teoz page on plantuml.com does not describe this form. |
| `skinparam style strictuml` | Supported | [SEQ-34][s6] | |
| `responseMessageBelowArrow`, `sequenceMessageAlign`, `maxMessageSize` | Supported | [SEQ-30][s6], [SEQ-31][s6], [SEQ-35][s6] | |
| `skinparam lifelineStrategy solid` / `nosolid` | Ignored | [SEQ-32][s6] | Output identical to the control apart from source-line attributes; same as PlantUML per [spec/sequence.md](spec/sequence.md) §10.3, and so documented in [user/syntax-sequence.md](user/syntax-sequence.md). |
| `skinparam boxPadding` | Supported | [SEQ-33][s6] | The box moves. |
| `skinparam participantPadding` | Ignored | [SEQ-33][s6] | Spacing unchanged, with a notice banner; same as PlantUML per [spec/sequence.md](spec/sequence.md) §1.4 and §10.5. |
| `skinparam sequence { ... }` and sequence colour, line and font parameters | Supported | [SEQ-36][s6] | Participant background, arrow colour and lifeline colour checked. |
| `sequenceArrowThickness` | Supported | [SEQ-36][s6] | |
| `!pragma sequenceMessageSpan true` † | Ignored | no features.md row | Warning "!pragma sequencemessagespan is ignored"; image unchanged. |
| `skinparam stereotypePosition bottom` † | Ignored | no features.md row | Stereotype stays above the name. |
| `skinparam guillemet false` † | Ignored | no features.md row | Guillemets stay, in sequence and class probes. |
| `actorStyle` awesome and hollow | Supported | [SEQ-37][s6] | |
| `<style>` rules for participants and lifelines | Ignored | [STY-07][s4] | Only `HorizontalAlignment` on notes acts ([user/styling.md](user/styling.md)). |
| `skinparam shadowing true` | Ignored | [STY-13][s4] | No shadow filter; output identical to the control. |

## 3. Class diagrams

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Element keywords: class, abstract, interface, enum, annotation, struct, entity, exception, metaclass, protocol, stereotype, circle, diamond | Supported | [CLS-01][s7], [CLS-07][s7], [CLS-29][s7] | Circles can participate in top-to-bottom flat parallel fans. |
| `record` and `dataclass` keywords | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. Both are documented on plantuml.com. |
| Fields and methods in a body or added with `:` | Supported | [CLS-02][s7], [CLS-03][s7] | |
| Separators with and without titles | Supported | [CLS-04][s7] | |
| Visibility markers and `classAttributeIconSize` | Supported | [CLS-05][s7] | |
| `{static}`, `{abstract}`, `{field}`, `{method}` | Supported | [CLS-06][s7] | |
| Generics, `extends`, `implements` | Supported | [CLS-08][s7] | |
| Relations: all head kinds, double-ended heads, crow's feet | Supported | [CLS-09][s7], [CLS-10][s7] | |
| Relation labels, end labels, label direction arrows | Supported | [CLS-11][s7], [CLS-12][s7] | |
| Direction hints, hidden links, link length | Supported | [CLS-13][s7] to [CLS-15][s7] | |
| `[norank]` on a link | Ignored | no features.md row | Output identical to the same link without it. |
| Link colour and style, bracket and inline forms | Supported | [CLS-16][s7] | |
| Links between members (`A::x --> B::y`) | Supported | [LAY-15][s14], [graph-layout.md 16.3.1](spec/graph-layout.md#1631-how-the-links-of-a-flat-pair-are-drawn-measured-2026-12-10) | For flat pairs, member-qualified ends resolve to their classes. Unlabelled flat parallel links between neighbouring classes in the same container fan out in declaration order when their slots share a centre line. Row anchoring for cross-rank links has not been compared. |
| Qualified associations (`A [key] -- B`) | Ignored | [CLS-24][s7] (~6 for the row) | The link draws; the qualifier is read and not drawn; same as PlantUML per [spec/class.md](spec/class.md) §14 (CLS-24/g and h official output). Directed forms (`A [key] --> B`) are not recorded on PlantUML's side. |
| Lollipop interfaces, association classes | Supported | [CLS-24][s7] | |
| `hide` and `show`: circle, empty members, fields, methods, stereotype, one class by name, one class's fields | Supported | [CLS-17][s7], [STY-14][s4] | |
| `hide private members` and other visibility-filtered hiding | Ignored | [CLS-17][s7] | The private member stays. Documented on plantuml.com. |
| `remove` by name, `remove @unlinked` | Supported | [STY-14][s4] | |
| `hide @unlinked` | Ignored | [STY-14][s4] | The unlinked class stays. |
| `restore` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| Tags on elements (`class A $tag`) and hiding by tag | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| Class names that start with `$` | Partial | no features.md row | A quoted label works, and so does `class $Cedar` in a block that declares another class or with a body. `class $p` with nothing else of class syntax (alone, or with links such as `$p --> B`) reads as a bare element `class` with the tag `$p` and makes a description diagram. PlantUML's behaviour is not recorded; documented in [user/syntax-class-object.md](user/syntax-class-object.md), [decision 1446](decisions/1446-url-of-qualifiers-dollar-names.md). |
| Custom spot | Supported | [CLS-18][s7] | |
| Packages and their styles, nested packages, `packageStyle` | Supported | [CLS-19][s7] | |
| `namespace`, `set separator` (including `none`) | Supported | [CLS-20][s7] | |
| Notes: on a class, floating, on a link, on a member | Supported | [CLS-21][s7] | |
| `together` | Supported | [CLS-22][s7] | |
| Links on classes and members | Supported | [CLS-23][s7] | |
| `url of X is [[...]]` | Supported | [TXT-05][s3] (~15 overall) | Links the whole class or object, as in the stored TXT-05 official output: `url of` / `url for`, with or without `is`, before or after the declaration; a short name is looked up from the line's package as a relation's end is ([decision 1446](decisions/1446-url-of-qualifiers-dollar-names.md)). |
| `linetype ortho` and `polyline` | Supported | [CLS-25][s7] | |
| `nodesep`, `ranksep`, `sameClassWidth`, `minClassWidth` | Supported | [CLS-26][s7], [CLS-27][s7] | |
| `skinparam class { ... }` with stereotype variants | Supported | [CLS-28][s7] | |
| `<style>` class rules (background, stereotype classes, root font colour) | Supported | [STY-07][s4] | Class, stereotype, note, arrow, package, root and furniture selectors; colour, line, font and corner properties ([user/styling.md](user/styling.md#style-blocks)). `LineStyle` and `MinimumWidth` have no effect. |
| `skinparam groupInheritance` | Ignored | no features.md row | Output identical to the control apart from source-line attributes. |
| `newpage` | Not supported | no features.md row | *Error, no image*: `Syntax Error?` (documented in [user/syntax-class-object.md](user/syntax-class-object.md)). |
| `page NxM` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| `rotate` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| `mainframe` | Ignored | [COM-11][s5] (0) | Frame not drawn. |
| `skinparam shadowing true` | Ignored | [STY-13][s4] | No shadow filter. |
| `skinparam monochrome` | Partial | [STY-11][s4] (4 / 2) | Only the class spot turns grey ([user/styling.md](user/styling.md)). |

## 4. Object diagrams

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| `object` with fields | Supported | [OBJ-01][s8] | |
| `map` tables | Supported | [OBJ-02][s8] | |
| Links from a map row | Partial | [OBJ-03][s8] | The link starts from the box, not from the row (documented). |
| Relations, hints, hidden links | Supported | [OBJ-04][s8] | |
| Diamonds for n-ary links | Supported | [CLS-29][s7] | |

`json` objects: see section 1.

## 5. Use case diagrams

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Actors and the `:Name:` shorthand | Supported | [CMP-06][s9] | |
| Use cases and the `(Name)` shorthand | Supported | [CMP-07][s9] | |
| Business actor (`actor/`, `:Name:/`) | Partial | no features.md row | `:X:/` alone, and `actor/ X` in a diagram that also links to a use case, draw. `actor/ X` alone, or beside only a plain actor, is *error, no image* (`Syntax Error?`). |
| Business use case (`usecase/`) | Ignored | no features.md row | Output byte-identical to an ordinary use case. |
| Actor stereotypes, `actorStyle` awesome and hollow | Supported | [CMP-06][s9] | |
| Use case with a description body | Partial | no features.md row | `==` and `..text..` draw separator rules; a `--` line is *drawn as literal text* (whether PlantUML draws a rule for `--` here is unverified). |
| `<<extend>>` and `<<include>>` links | Supported | [CMP-10][s9] | |
| System boundary (`rectangle` round use cases) | Supported | [CMP-02][s9] | |
| `left to right direction` | Supported | [CMP-12][s9] | |
| `newpage` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |

## 6. Component and deployment diagrams

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Element keywords: action, actor, agent, artifact, boundary, card, circle, cloud, collections, component, control, database, entity, file, folder, frame, hexagon, interface, label, node, package, person, process, queue, rectangle, stack, storage, usecase | Supported | [CMP-01][s9] to [CMP-08][s9] | All 28 drew. Supported stick-figure actors can participate in top-to-bottom flat parallel fans. Description circles keep their ordinary routes. |
| `[Name]` and `()` shorthands | Supported | [CMP-03][s9], [CMP-08][s9] | |
| `componentStyle` uml1 and rectangle | Supported | [CMP-03][s9] | |
| Long descriptions in brackets | Supported | no features.md row | |
| Nested containers | Supported | [CMP-05][s9] | |
| Links, `-(0)-` and the other link forms, links to containers | Supported | [CMP-10][s9], [CMP-11][s9] | |
| Ports: `port`, `portin`, `portout` | Supported | [CMP-09][s9] (~2 / 2), [LAY-15][s14] | Declarations inside a container draw labelled squares on its border. Named or aliased ports accept links in both directions; sibling ports get their own squares and containers keep clearance around their children. Links to a port route around its container where they can (PlantUML's stored CMP-09/c and d cross it); crowded or nested layouts can still cross ([decision 1445](decisions/1445-description-diagram-ports.md)). |
| Notes | Supported | [CMP-13][s9] | |
| `together` | Supported | [CMP-14][s9] | |
| Sprites and icons in elements | Supported | [CMP-15][s9] | |
| Inline element style | Supported | [STY-03][s4] | |
| `skinparam` element blocks, `roundCorner` | Supported | [CMP-17][s9] | |
| `<style>` element selectors | Supported | [STY-07][s4] | |
| `url of X is [[...]]` | Supported | [TXT-05][s3] | |
| `hide @unlinked`, `remove @unlinked`, `remove` by name, `remove $tag` | Ignored | [STY-14][s4] | Elements stay. |
| Anonymous groups | Supported | [CMP-20][s14] | |

## 7. Activity diagrams, current syntax

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Actions, single and multi-line | Supported | [ACT-01][s11] | |
| Action colour, current form `:a; <<#pink>>` | Supported | [ACT-01][s11] | |
| Action colour, old form `#pink:a;` | Ignored | [ACT-01][s11] | Colour not drawn, with a notice banner; same as PlantUML per [spec/activity.md](spec/activity.md) §1.3. |
| Inline style on an action (`#colour;line:colour;...:a;`) † | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. Not shown on plantuml.com's activity page. |
| Bullet actions `*` | Supported | [ACT-01][s11] | |
| List of simple actions written as `- a` lines | Not supported | no features.md row | A bare `- a` line is *error, no image* (`Syntax Error?`). Inside an action's text, `- a` lines are drawn as literal text. |
| `start`, `stop`, `end` | Supported | [ACT-02][s11] | |
| `if`, `elseif`, `if ... is`, `if ... equals`, condition styles, `conditionEndStyle` | Supported | [ACT-03][s11] | |
| `!pragma useVerticalIf on` | Ignored | [PRE-08][s2] | Warning "!pragma useverticalif is ignored"; layout unchanged. |
| `switch` / `case` | Supported | [ACT-04][s11] | |
| `repeat`, `repeat while`, `backward`, `break` | Supported | [ACT-05][s11] | |
| `while`, infinite loops, `backward` in `while` | Supported | [ACT-06][s11] | |
| `fork`, `fork again`, `end fork` with `{or}`/`{and}` labels, `end merge`, `split` | Supported | [ACT-07][s11] | Labels drawn as text; placement not compared. |
| Input split | Supported | [ACT-07][s11] | |
| Swimlanes, coloured, `swimlaneWidth` | Supported | [ACT-08][s11] | |
| Swimlane alias (`\|alias\| Title`) | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| `partition`, `group`, `package`, `rectangle`, `card` blocks | Supported | [ACT-09][s11] | |
| Arrow labels, colours, styles, hidden arrows, notes on arrows | Supported | [ACT-10][s11] | |
| Several colours on one arrow (`-[#a;#b]->`) | Not supported | [ACT-10][s11] (the row's count does not separate this form) | *Error, no image*: "No such color". |
| `detach`, `kill` | Supported | [ACT-11][s11] | |
| Notes, floating notes | Supported | [ACT-12][s11] | |
| SDL stereotypes `<<input>>`, `<<output>>`, `<<procedure>>`, `<<task>>`, `<<continuous>>` | Supported | [ACT-13][s11] | Shapes differ from plain actions. |
| UML shape stereotypes `<<object>>`, `<<objectSignal>>`, `<<acceptEvent>>`, `<<timeEvent>>`, `<<sendSignal>>`, `<<trigger>>` | Ignored | no features.md row | Output byte-identical to plain actions. |
| Connectors `(A)` | Supported | [ACT-14][s11] | |
| Coloured connectors `#colour:(A)` | Not supported | no features.md row | Before a further action: an old-colour notice banner, and `(A)` is *drawn as literal text* in an action. Directly before `stop`: *error, no image* (`Syntax Error?`). |
| `label` and `goto` | Partial | [ACT-14][s11] | Accepted, but no arrow jumps to the label. plantuml.com marks these as experimental. |
| `<style>` and `skinparam activity*` | Supported | [ACT-15][s11] | |
| Title, links, Creole, tables and icons in actions | Supported | [ACT-16][s11] | |
| `newpage` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |

## 8. Activity diagrams, legacy syntax

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Start and named activities, `as` | Supported | [ACO-01][s12] | |
| Branches and link labels | Supported | [ACO-02][s12] | |
| Direction hints | Supported | [ACO-03][s12] | A block containing only two actions and their parallel links keeps the ordinary routes. |
| Synchronisation bars, partitions | Supported | [ACO-04][s12] | |
| Notes (`note right of "a"`) | Supported | [LAY-29][s14] | |

## 9. State diagrams

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| States, aliases, description lines, colours | Supported | [STA-01][s10] | |
| Start and end | Supported | [STA-02][s10] | |
| Transitions, labels, direction hints | Supported | [STA-03][s10] | |
| Composite states | Supported | [STA-04][s10] | |
| `<<choice>>`, `<<fork>>`, `<<join>>`, `<<end>>`, `<<start>>`, entry and exit points | Supported | [STA-05][s10] | |
| History `[H]`, `[H*]` | Supported | [STA-05][s10] | |
| `<<history>>` and `<<history*>>` stereotypes | Partial | [STA-05][s10] (~4 for the row) | `<<history>>` draws an ellipse; `<<history*>>` draws an ordinary state box. |
| `<<sdlreceive>>` | Supported | no features.md row | Draws a distinct symbol. |
| `<<inputPin>>`, `<<outputPin>>`, `<<expansionInput>>`, `<<expansionOutput>>` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| Concurrent regions `--` and `\|\|` | Supported | [STA-06][s10] | |
| Notes, notes on links, `hide empty description` | Supported | [STA-07][s10] | |
| Inline style, `skinparam state` | Supported | [STY-03][s4], [STY-04][s4] | |
| `<style>` state rules | Ignored | [STY-07][s4] | No effect. |
| `mainframe` | Ignored | [COM-11][s5] (0) | |

`json` blocks: see section 1.

## 10. Mind maps and work breakdown structures

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| `*` hierarchy, `+`/`-` hierarchy, indentation | Supported | [MM-01][s13] to [MM-03][s13] | |
| Several roots in one mind map | Supported | [MM-01][s13] | |
| Sides, `left side`, four directions | Supported | [MM-04][s13] | |
| Boxless nodes, coloured nodes, multi-line nodes | Supported | [MM-05][s13] to [MM-07][s13] | |
| Links, Creole and icons in nodes | Supported | [MM-08][s13] | |
| `<style>` with depth selectors, classes, root node, `MaximumWidth` | Supported | [MM-09][s13] | |
| `skinparam` on mind maps | Supported | [MM-10][s13] | |
| Title, header, footer, caption, legend | Supported | [COM-01][s5] to [COM-04][s5] | |
| WBS tree | Supported | [WBS-01][s13] | |
| WBS direction markers `**<`, `**>` | Partial | [WBS-01][s13] | Accepted, but the `<` or `>` is *drawn as literal text* in the label. |
| WBS `+`/`-` notation | Partial | [WBS-01][s13] | `--` places a node on the left; a mixed marker such as `++-` draws exactly like `+++`. |
| Aliases and extra arrows between WBS or mind map nodes | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |

## 11. JSON and YAML data

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Objects, arrays, nesting | Supported | [JSN-01][s13] | |
| YAML documents | Supported | [JSN-02][s13] | |
| YAML block scalars (`\|`, `>`) | Not supported | [JSN-02][s13] | *Placeholder*: the image holds only a notice that the data is not YAML, and no data; same as PlantUML per [spec/data.md](spec/data.md) §1.2 and [decision 1434](decisions/1434-drawn-warning-texts-reworded.md). |
| Highlighting paths, highlight style classes | Supported | [JSN-03][s13] | |
| `<style>` node and highlight rules | Partial | [STY-07][s4] | A multi-line nested rule acts; the same rule written on one line has no effect. |
| Title and other furniture | Supported | [COM-01][s5] | |

## 12. Common commands

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| `title`, single and multi-line | Supported | [COM-01][s5] | |
| `header`, `footer` with alignment | Supported | [COM-02][s5] | |
| `caption` | Supported | [COM-03][s5] | |
| `legend` with positions | Supported | [COM-04][s5] | |
| `mainframe` | Ignored | [COM-11][s5] (0) | No family draws it. |
| `scale` factor, width, height, `max`, box | Supported | [COM-05][s5] | |
| `skinparam dpi` | Supported | [COM-09][s5] | features.md marks it done for sequence diagrams; class probes also scaled. |
| `skinparam svgDimensionStyle false` | Supported | [COM-06][s5] | |
| `skinparam topurl` | Supported | [COM-07][s5] | A bare `topurl` line is *error, no image*. |
| `skinparam backgroundColor`, including `transparent` | Supported | [COM-08][s5] | |
| `left to right direction`, `top to bottom direction` | Supported | [COM-10][s5] | |
| `%page%`, `%lastpage%`, `%date%` in furniture | Not supported | [COM-12][s5] (~1, for `%page%` and `%date%`) | *Drawn as literal text*. |
| Line comments and block comments | Supported | [SRC-07][s1] | |
| Named blocks and several blocks per file | Supported | [SRC-02][s1], [SRC-03][s1] | |
| Files with no `@start` line | Supported | [SRC-06][s1] | |
| `defaultFontName`, `defaultFontSize`, `wrapWidth` | Supported | [STY-10][s4], [TXT-18][s3] | |
| `skinparam defaultFontStyle` | Ignored | no features.md row | Text stays regular. |
| `skinparam hyperlinkColor` | Supported | [STY-10][s4] | |
| `skinparam svgLinkTarget` | Ignored | no features.md row | Links always use `_top`. |
| `skinparam pathHoverColor` | Ignored | no features.md row | No hover rule. |
| `!pragma svginteractive true` | Ignored | no features.md row | Warning "!pragma svginteractive is ignored"; output identical to the control. |
| Link tooltips | Supported | [TXT-03][s3] | |

## 13. Text and Creole

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Bold, italic, monospace, underline, strike, wave | Supported | [TXT-06][s3] | |
| Tags `<b> <i> <u> <s> <color> <size> <font>` | Supported | [TXT-07][s3] | |
| `<back:colour>` | Supported | [TXT-07][s3] (`back` 19 files) | Named and six-digit hex colours highlight individual text runs; the short-hex (`#abc`) and `#name` forms render literally. State transition labels accept the six-digit hex form. See [decision 1447](decisions/1447-creole-backgrounds-and-note-tables.md). |
| Coloured underline, strike and wave (`<u:#red>`, `<s:#red>`, `<w:#red>`) | Not supported | no features.md row | *Drawn as literal text*. Plain `<w>` works. |
| `<sub>`, `<sup>`, `<code>`, `<plain>` | Not supported | [TXT-17][s3] (~2) | *Drawn as literal text*. |
| Code blocks (`<code>` ... `</code>` on their own lines) | Not supported | [TXT-17][s3] | *Drawn as literal text*, tags included. |
| Headings `=` and `==` | Supported | no features.md row | |
| Headings `===` and deeper | Not supported | no features.md row | *Drawn as literal text*. |
| Horizontal rules, titled rules | Supported | [TXT-10][s3] | |
| Bullet and numbered lists, nested | Supported | [TXT-09][s3] | |
| Tables | Partial | [TXT-08][s3] (~86–133 / 23) | Legends and notes draw tables with header cells (`\|=`) and cell colours, including single-column tables in sequence notes and multi-line notes. Rows in a class body are *drawn as literal text*. A second colour in a cell's colour tag (`<#bg,#second>`) has no effect. |
| Tree drawing `\|_` | Supported | [TXT-11][s3] | |
| Unicode escapes `<U+XXXX>`, `&#NNN;` | Supported | [TXT-12][s3] | |
| Named HTML entities (`&lt;`, `&copy;`) | Not supported | no features.md row | *Drawn as literal text*. |
| `~` escape, quoted names, guillemets | Supported | [TXT-19][s3] | |
| `\n`, `\l`, `\r`, `\t` | Supported | [TXT-02][s3] | |
| `%newline()`, `%breakline()` | Not supported | no features.md row | *Drawn as literal text*. |
| Non-Latin scripts (CJK, Cyrillic, Arabic) | Supported | [TXT-13][s3] | |
| Links `[[url]]` with label and tooltip | Supported | [TXT-03][s3], [TXT-04][s3] | |
| Emoji `<:name:>`, `<:1f600:>`, coloured emoji | Out of scope | [TXT-20][s3], [§17][s17] | *Drawn as literal text*. |
| Mathematics in text (`<math>`, `<latex>`) | Out of scope | [TXT-20][s3], [§17][s17] | *Drawn as literal text*. |

## 14. Icons, sprites and images

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| OpenIconic icons `<&name>`, with scale | Supported | [TXT-14][s3] | 223 icons ([user/icons-and-libraries.md](user/icons-and-libraries.md)). |
| SVG sprites, use and options | Partial | [TXT-15][s3] | Paths, circles and ellipses draw. `<text>` elements in a sprite are not drawn, though PlantUML draws them ([spec/sprites.md](spec/sprites.md), [decision 1315](decisions/1315-sprites-implementation.md), open). Rectangles, polygons, polylines and lines are not drawn either, same as PlantUML per [spec/sprites.md](spec/sprites.md). |
| Pixel sprites (4, 8, 16 grey levels, compressed) | Ignored | [TXT-15][s3] | Warning "Pixel sprites are not supported; sprite … is ignored". |
| Sprites as stereotypes on elements | Supported | [CMP-15][s9] | |
| `<img>` tags | Out of scope | [TXT-16][s3], [§17][s17] | *Placeholder*: "(Cannot decode)"; no file or URL is read. |
| Material icons library | Supported | [PRE-11][s2] | [decision 1348](decisions/1348-owner-answers-after-m5.md). |
| ArchiMate sprites | Supported | [CMP-16][s9] | |

## 15. Styling: colours, skin parameters, `<style>` and themes

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Colour forms: short and long hex, alpha, named, `transparent` | Supported | [STY-01][s4] | |
| Automatic light/dark colour choice (`#?a:b`) | Ignored | no features.md row | As a skin parameter value or an element colour it has no effect; inside a `<color:...>` tag the tag is *drawn as literal text*. Documented on plantuml.com. |
| Gradients (four direction forms) | Supported | [STY-02][s4] | |
| Inline element style | Supported | [STY-03][s4] | |
| `skinparam` one-line and block forms | Supported | [STY-04][s4], [STY-05][s4] | Coverage differs per family ([user/styling.md](user/styling.md)). |
| Stereotype-scoped skin parameters | Supported | [STY-06][s4] | |
| Tolerance of unknown skin parameters | Supported | [STY-09][s4] | An unknown name is accepted silently. |
| `<style>` blocks | Partial | [STY-07][s4] (21 / 13) | Act in activity, mind map, WBS, JSON, description and class diagrams; ignored in sequence (except note alignment) and state diagrams. |
| `<style>` loaded from a file (`<style file=...>`) | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |
| `<style>` dark-mode media query | Partial | no features.md row | The condition is ignored; whether the enclosed rules then act depends on the family's `<style>` support (a class rule inside the query applied to a light-mode image). |
| `document` style rule | Partial | no features.md row | Sets the canvas background in activity diagrams; no effect in sequence and class diagrams. |
| `skinparam monochrome` | Partial | [STY-11][s4] (4 / 2) | Class spot only; sequence colours unchanged. |
| `skinparam handwritten` | Ignored | [STY-12][s4] (4 / 4) | Banner in class, object and description diagrams; no effect elsewhere. |
| `skinparam shadowing` | Partial | [STY-13][s4] (115 / 36, mostly turning shadows off) | Off works; turning shadows on draws none. |
| `hide`/`show`/`remove` framework | Partial | [STY-14][s4] (698 / 116) | Gaps listed per family above. |
| Stereotypes shown or hidden | Partial | [STY-15][s4] | `hide stereotype` ignored in sequence diagrams. |
| Themes `plain`, `spacelab`, `toy`, `vibrant` | Partial | [PRE-09][s2] (24 / 8) | Complete in sequence, activity and mind map. With `vibrant`, class and state probes kept the default box fills while line and note colours changed ([user/styling.md](user/styling.md) calls state partial and does not mention class diagrams). |
| Message helpers of themes (`$success`, `$failure`, `$warning`) | Not supported | no features.md row | Under `spacelab`: *drawn as literal text*. |
| Every other built-in theme (amiga, aws-orange, black-knight, bluegray, blueprint, carbon-gray, cerulean, cloudscape-design, crt-amber, cyborg, hacker, lightgray, mars, materia, metal, mimeograph, minty, mono, `_none_`, reddress variants, sandstone, silver, sketchy, Sunlust, superhero, united, and others) | Not supported | [PRE-09][s2] | *Error, no image*: "Theme 'X' is unavailable". Probed 12 of them. |
| `!theme X from path` | Out of scope | [PRE-10][s2], [decision 1101](decisions/1101-unknown-and-file-themes.md) | *Error, no image*: "cannot be loaded from …"; theme files are never read, by design. |

## 16. Preprocessor

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| `!define`, `!undef`, function-like `!define` | Supported | [PRE-06][s2] | |
| `!definelong` ... `!enddefinelong`, with and without arguments | Supported | [PRE-06][s2] | `!definelong D(x)` called as `D(1)` drew `1`. Exact arity, positional arguments only, no default values ([user/preprocessor.md](user/preprocessor.md)). |
| Variables `!$x =`, `?=`, global | Supported | [PRE-07][s2] | |
| `!local` | Not supported | no features.md row | *Error, no image*: "not supported". |
| `!ifdef`, `!ifndef`, `!if`, `!elseif`, `!else`, `!endif`, expressions | Supported | [PRE-12][s2] | |
| `!while`, `!foreach` | Not supported | [PRE-12][s2] (0–1, for the row) | *Error, no image*: "The preprocessor statement !X is not supported". |
| `!procedure`, `!function`, `!unquoted`, default arguments | Supported | [PRE-12][s2] | |
| Procedure names that start with `$` | Supported | [PRE-12][s2] | |
| Function names that start with `$` | Not supported | no features.md row | *Drawn as literal text*: the call is not expanded (the same function without `$` works). |
| Keyword arguments (`$name=value`) | Partial | no features.md row | Work for procedures. A function called with one gives a wrong result (`$b=102` for an expected `12`). A bare `name=value`, which plantuml.com does not document, is not bound. |
| `!return`, `!endfunction`, `!endprocedure` | Supported | [PRE-12][s2] | |
| String concatenation `+`, arithmetic | Supported | [PRE-12][s2] | |
| Token pasting `##` | Not supported | no features.md row | *Drawn as literal text*: not joined. |
| Line continuation `\` | Supported | no features.md row | |
| `!include` of a local file | Supported | [PRE-01][s2], [PRE-03][s2] | |
| `!include_once` | Partial | [PRE-02][s2] | A repeated include is silently included once; plantuml.com documents an error on repetition. |
| `!include_many` | Supported | [PRE-02][s2] | |
| `!startsub` ... `!endsub` with `!includesub` | Supported | no features.md row | |
| `!include file!part` (by index or id) | Not supported | no features.md row | *Error, no image*: "including a part of a file with ! is not supported". |
| `!include` of a URL, `!includeurl` | Out of scope | [PRE-05][s2], D10 in [plan.md](plan.md), [decision 1414](decisions/1414-owner-answers-after-m7.md) item 17 | *Error, no image*; [user/accepted-losses.md](user/accepted-losses.md). |
| `!import` (archives) | Not supported | no features.md row | *Error, no image*: "not supported". |
| Include search path settings | Not supported ‡ | no features.md row | Not offered: files come only through the caller's resolver ([SEC-01][s16]). |
| `!assert`, `!log`, `!dump_memory` | Not supported | no features.md row | *Error, no image*: "not supported". |
| JSON variables, member access (`$j.name`), `%load_json` | Not supported | no features.md row | *Drawn as literal text*. |
| JSON built-ins `%json_add`, `%json_remove`, `%json_set`, `%json_merge` †, `%get_json_keys` †, `%get_json_type` †, `%str2json` †, `%json_key_exists` † | Not supported | no features.md row | *Drawn as literal text*. |
| `!pragma` | Partial | [PRE-08][s2] | `layout` and `teoz` accepted silently; other names give a warning and no effect ([user/preprocessor.md](user/preprocessor.md)). |
| `!option` | Ignored | no features.md row | Warning; no effect. |
| Built-ins evaluated: `%false`, `%true`, `%intval`, `%lower`, `%upper`, `%mod`, `%n`, `%not`, `%string`, `%strlen`, `%substr`, `%version` | Supported | [PRE-12][s2] | `%version()` reports the PlantUML version the renderer imitates. |
| `%date` | Partial | [PRE-12][s2] | With no argument or a format it evaluates; with a second, timestamp argument it is *drawn as literal text*. |
| Built-ins left as literal text: `%boolval`, `%chr`, `%ord`, `%dec2hex`, `%hex2dec`, `%strpos`, `%splitstr`, `%splitstr_regex`, `%size`, `%reverse_color`, `%reverse_hsluv_color`, `%darken`, `%lighten`, `%is_dark`, `%is_light`, `%hsl_color` | Not supported | no features.md row | *Drawn as literal text*. |
| Built-ins left as literal text: `%function_exists`, `%variable_exists`, `%get_variable_value`, `%set_variable_value`, `%call_user_func`, `%feature`, `%random`, `%now` | Not supported | no features.md row | *Drawn as literal text*. |
| Built-ins about files and the environment: `%getenv`, `%dirpath`, `%filename`, `%file_exists`, `%get_all_stdlib`, `%get_all_theme` | Not supported | no features.md row | *Drawn as literal text*; diagram content gets no file or environment access ([SEC-01][s16]). |
| `%invoke_procedure` | Not supported | no features.md row | *Error, no image*: `Syntax Error?`. |

## 17. Standard library

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| `archimate` | Supported | [PRE-11][s2], [CMP-16][s9] | [decision 1300](decisions/1300-standard-library-icons-and-scope.md). |
| `material` | Supported | [PRE-11][s2] | [decision 1348](decisions/1348-owner-answers-after-m5.md). |
| `C4` | Out of scope | [PRE-11][s2], [§17][s17], D10 in [plan.md](plan.md) | *Error, no image*, naming the library; accepted loss ([decision 1414](decisions/1414-owner-answers-after-m7.md) item 17). |
| Every other library: awslib, aws, azure, cloudinsight, cloudogu, edgy, elastic, kubernetes, logos, office, osa, tupadr3 (with its Font Awesome and Devicons sets), and others | Out of scope | [§17][s17], D6 in [plan.md](plan.md), [decision 1300](decisions/1300-standard-library-icons-and-scope.md) | *Error, no image*: `standard library "X" is not supported`. Probed awslib, kubernetes, tupadr3 (Font Awesome and Devicons paths), osa, edgy. |

## 18. Layout engines and pragmas

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| Default graph layout (Graphviz-like) | Partial | [LAY-01][s14] to [LAY-35][s14] | Own engine; layouts identical in coordinates are out of scope ([§17][s17]). |
| Smetana (`!pragma layout smetana`) | Ignored | [PRE-08][s2] | Accepted silently; the same engine runs. [§17][s17] notes the pragma is accepted and ignored. |
| ELK (`!pragma layout elk`) | Out of scope | [§17][s17] | Accepted silently; the same engine runs. |
| External Graphviz, viz.js | Out of scope | [§17][s17] | Not used. |
| Teoz (`!pragma teoz true`) | Supported | [SEQ-40][s6] | |

## 19. Output formats and command line

PlantUML's command-line tool and this renderer's runner serve different hosts, so most of PlantUML's options have no counterpart. The runner's options are listed in [user/README.md](user/README.md); every option probed below that it does not have is rejected as "Unknown option" with exit code 2.

| PlantUML feature | Status | features.md ID | Notes / evidence |
|-|-|-|-|
| SVG output | Supported | [OUT-01][s15] to [OUT-08][s15] | |
| Several input files, including a quoted wildcard (`"dir/*.puml"`) | Supported | [API-06][s16] | |
| PNG (PlantUML's default) | Out of scope | [OUT-09][s15], [§17][s17] | *Unknown option*: `-tpng`. |
| PDF, EPS, VDX, XMI, SCXML, HTML, LaTeX (with or without preamble), ASCII art (`txt`, `utxt`), braille | Out of scope | [OUT-09][s15], [§17][s17] | *Unknown option* (`-tlatex:nopreamble` probed). |
| Preprocessed source output | Not supported | no features.md row | *Unknown option* ‡. |
| Diagram source embedded in the SVG, metadata extraction | Not supported | [OUT-01][s15] | Nothing embedded: OUT-01 requires SVG output with no embedded source or metadata. Not in §17. |
| Read from standard input, pipe mode | Not supported | [API-06][s16] | *Unknown option*: `-pipe`. |
| Variables, include paths and config from the command line (`-D`, `-I`, `-P`, `-config`) | Not supported | no features.md row | *Unknown option*: `-Pteoz=true` probed. |
| Check syntax only, stop on first error, no error image | Not supported | [ERR-01][s16] | *Unknown option*: `--check-syntax` probed. The library never draws an error image and reports every error. |
| Standard-library listing and extraction (`-stdlib`, `-extractstdlib`) | Not supported | no features.md row | *Unknown option*. |
| File selection and output handling (`--exclude`, `--overwrite`) | Not supported | no features.md row | *Unknown option*. |
| Encoders and servers (`--obfuscate`, `--ftp-server`, HTTP server, sprite and URL encoders) | Not supported | no features.md row | *Unknown option* (the first two probed). |
| Threads, statistics, keyword list, GUI, dark mode | Not supported ‡ | no features.md row | Not among the runner's options. |

## Gaps: candidates to add

Built from the tables above: every row that is Partial, Ignored or Not supported, unless it is out of scope or recorded as PlantUML parity. One line each on what a diagram author would notice. Evidence is quoted from features.md for the exact row it measured; nothing here is a priority.

### (a) Gaps inside the drawn diagram types

Sequence diagrams:

- **Names starting with `$`** (no features.md row): a bare `participant $p` fails or turns the diagram into a description diagram (class names alike, section 3); quote the name.
- **Slanted messages `->(10)`** (no row): the diagram fails, sometimes with a misleading message.
- **`%autonumber%`** (no row): the variable name appears as text.
- **Group border and background together** ([SEQ-19][s6]): the background is lost and the colour appears in the label.
- **`hide stereotype`** ([STY-15][s4]): stereotypes stay visible.
- **`url of P is [[...]]`** ([TXT-05][s3], ~15 overall): the diagram fails; PlantUML's behaviour is not recorded.
- **`ignore newpage`, teoz `partition` †** (no row): the diagram fails.
- **`mainframe`** ([COM-11][s5], 0): no frame, in any family.
- **`!pragma sequenceMessageSpan`, `stereotypePosition`, `guillemet false`** (no row): no visible effect.
- **`<style>` for participants and lifelines, `shadowing true`** ([STY-07][s4], [STY-13][s4]): no visible effect.

Class and object diagrams:

- **`record`, `dataclass`, tags, `restore`, `newpage`, `page`, `rotate`** (no row): the diagram fails.
- **`[norank]`, `groupInheritance`** (no row): no visible effect on layout.
- **`hide private members` and similar, `hide @unlinked`** ([CLS-17][s7], [STY-14][s4]): the hidden items stay.
- **`monochrome`** ([STY-11][s4], 4 / 2): colours stay.
- **Map-row links** ([OBJ-03][s8]): links start from the box. Fanned links use the dependency arrowheads seen in
  OBJ-03/n, o and v. The ordinary route retains the diamond used by single links such as OBJ-03/a, c and i.

Use case, component and deployment diagrams:

- **`[C]` shorthand in an `allowmixing` diagram** ([SRC-11][s1]): the diagram fails.
- **Business actor alone; business use case** (no row): the actor fails without a link; the use case looks ordinary.
- **`--` in a use case description** (no row): shown as text, not as a rule.
- **`newpage` in a use case diagram** (no row): the diagram fails.
- **`hide`/`remove` by name, tag or `@unlinked`** ([STY-14][s4]): the elements stay.

Activity diagrams:

- **Inline action style †, `- a` action lists, swimlane aliases, several colours on one arrow, coloured connectors, `newpage`** (no row, or not separated in [ACT-10][s11]): the diagram fails, or the text shows the markup.
- **UML shape stereotypes** (no row): actions keep the plain shape.
- **`goto`** ([ACT-14][s11]): no jump arrow.
- **`useVerticalIf`** ([PRE-08][s2]): the layout does not change (with a warning).

State diagrams:

- **`<<history*>>`** ([STA-05][s10], ~4): drawn as an ordinary state.
- **Pins and expansion nodes** (no row): the diagram fails.
- **`<style>` rules** ([STY-07][s4]): no visible effect.

Mind maps, WBS, JSON:

- **WBS `<`/`>` markers** ([WBS-01][s13]): the marker appears in the label.
- **WBS mixed `+`/`-` markers** ([WBS-01][s13]): mixed markers are not told apart.
- **Aliases and extra arrows** (no row): the diagram fails.
- **One-line nested `<style>` rule in JSON** ([STY-07][s4]): no effect.
- **`json` blocks inside other diagrams** (no row): the diagram fails.

Text, Creole and sprites:

- **`<sub>`, `<sup>`, `<code>`, `<plain>`, code blocks** ([TXT-17][s3], ~2): tags appear as text.
- **Coloured `<u>`/`<s>`/`<w>`, `===` headings, named entities, `%newline()`** (no row): markup appears as text.
- **Tables** ([TXT-08][s3]): table rows in a class body show as text; a second cell colour does nothing.
- **Sprite `<text>`** ([TXT-15][s3], [decision 1315](decisions/1315-sprites-implementation.md)): text in a sprite is missing.
- **Pixel sprites** ([TXT-15][s3]): old-style icons are missing, with a warning.

Styling and common commands:

- **`%page%`, `%lastpage%`, `%date%`** ([COM-12][s5], ~1 for `%page%` and `%date%`): the variable names appear instead of values.
- **`defaultFontStyle`, `svgLinkTarget`, `pathHoverColor`, `svginteractive`** (no row): no visible effect.
- **`#?a:b` automatic colours, theme message helpers** (no row): no effect, or the markup shows as text.
- **`<style file=...>`** (no row): the diagram fails.
- **Dark-mode `<style>` query, `document` rule** (no row): the condition is ignored; `document` works only in activity diagrams.
- **`handwritten`, `shadowing true`** ([STY-12][s4] 4 / 4, [STY-13][s4]): lines stay straight, no shadows.
- **`<style>` in sequence and state diagrams** ([STY-07][s4], 21 / 13): rules have no visible effect.
- **Themes on class and state diagrams; the other built-in themes** ([PRE-09][s2], 24 / 8, almost all `plain`): box fills stay default, or the diagram fails.

Preprocessor:

- **`!local`, `!while`, `!foreach`** ([PRE-12][s2] 0–1 for `!while`; no row for `!local`, `!foreach`): the diagram fails.
- **`!import`, `!assert`, `!log`, `!dump_memory`, partial includes `file!part`** (no row): the diagram fails.
- **`$`-named functions, `##`, JSON values and built-ins, most other built-ins, `%date` with a timestamp** (no row): the call shows as text.
- **Keyword arguments in function calls** (no row): wrong result.
- **`%invoke_procedure`** (no row): the diagram fails.
- **`!include_once` repeated** ([PRE-02][s2]): no error where PlantUML documents one.
- **`!pragma` names other than `layout` and `teoz`, `!option`** ([PRE-08][s2]): warning, no effect.
- **Include search paths** (no row): not offered; includes go through the caller's resolver.

Layout:

- **Smetana selection** ([PRE-08][s2]; [§17][s17] notes it is accepted and ignored): the default engine runs.
- **Default layout** ([LAY-01][s14] to [LAY-35][s14]): close to, not identical with, PlantUML's (identity is out of scope).

### (b) Diagram types not drawn

- **Graphviz DOT input** (`@startdot`, `digraph`; no row): the block fails. §17 excludes external Graphviz as a layout engine, not this diagram type.
- **Chart, standalone Creole, `@startflow`, `@starthcl`, `@startdef`, `@startproject`, `@startwire` †, `@startjcckit` †** (no row): the block fails.
- **Special diagrams (version, font list and similar) and the `colors` palette** (no row): the diagram fails.

### (c) Output and tooling

- **Embedded source and metadata** ([OUT-01][s15]): a diagram cannot be recovered from its SVG; OUT-01 requires this, but no owner decision or §17 entry records it as out of scope.
- **Warnings for ignored features** ([ERR-03][s16], not started): many ignored features are silent, so an author does not learn why the image differs (pragmas, pixel sprites and `!option` already warn).
- **Preprocessed-source output** (no row): not offered.
- **Command-line conveniences**: pipe mode, check-only mode, `-D`/`-I`/`-P` settings, standard-library listing, `--exclude`, `--overwrite`, encoders, servers, threads, statistics, GUI, dark mode (no row): not offered by the runner; the library API serves hosts instead.

### Decided out of scope

| Item | Decision |
|-|-|
| Ditaa, ELK, external Graphviz, viz.js | [features.md §17][s17] |
| Gantt, timing, nwdiag, EBNF, regex, chronology, Chen ER, git, board, files, maths and LaTeX diagrams | [features.md §17][s17] |
| Salt | [features.md §17][s17]; D10 in [plan.md](plan.md), [decision 1414](decisions/1414-owner-answers-after-m7.md) item 17; [user/accepted-losses.md](user/accepted-losses.md) |
| C4 standard library, URL includes | D10 in [plan.md](plan.md), [decision 1414](decisions/1414-owner-answers-after-m7.md) item 17; [user/accepted-losses.md](user/accepted-losses.md) |
| Standard libraries other than ArchiMate and Material (including tupadr3's Font Awesome and Devicons) | D6 in [plan.md](plan.md), [decision 1300](decisions/1300-standard-library-icons-and-scope.md), [decision 1348](decisions/1348-owner-answers-after-m5.md), [features.md §17][s17] |
| PNG, PDF, EPS, LaTeX, ASCII and other output formats | [OUT-09][s15], [features.md §17][s17] |
| Emoji, LaTeX and AsciiMath in text | [TXT-20][s3], [features.md §17][s17] |
| `<img>` and anything that reads a file or URL from diagram text | [TXT-16][s3], [features.md §17][s17] |
| `!theme X from path` | [decision 1101](decisions/1101-unknown-and-file-themes.md) |
| Graph layouts identical in coordinates to PlantUML's | [features.md §17][s17] |

## Documentation discrepancies found

Places where a probe disagreed with this repository's documentation. The tables above report the probe result.

The ten found on 2026-12-09 are resolved: ports in plain description diagrams, `url of` on a class and `<back:colour>` highlights are now drawn, and a header row in a sequence-note table no longer fails ([decisions 1445](decisions/1445-description-diagram-ports.md), [1446](decisions/1446-url-of-qualifiers-dollar-names.md) and [1447](decisions/1447-creole-backgrounds-and-note-tables.md)). The documentation now says what the renderer does for qualified associations, names that start with `$`, `url of` in sequence diagrams, `<style>` in class and object diagrams, the out-of-date "only sequence diagrams" message, `!definelong` with arguments and `skinparam lifelineStrategy` (decisions 1446 and [1448](decisions/1448-doc-corrections-style-errors-definelong-lifeline.md)).

[s1]: features.md#1-source-handling
[s2]: features.md#2-preprocessor
[s3]: features.md#3-text-and-creole
[s4]: features.md#4-colour-and-styling
[s5]: features.md#5-common-diagram-furniture
[s6]: features.md#6-sequence-diagrams--785-files-139-repos-m1
[s7]: features.md#7-class-diagrams--372-files-74-repos-m3
[s8]: features.md#8-object-diagrams--94-files-18-repos-m3
[s9]: features.md#9-component-deployment-and-use-case-diagrams--283-files-m4
[s10]: features.md#10-state-diagrams--14-files-16-repos-m4
[s11]: features.md#11-activity-diagrams-new-syntax--50-files-29-repos-m2
[s12]: features.md#12-activity-diagrams-old-syntax--8-files-5-repos-m4
[s13]: features.md#13-mindmap-wbs-json-yaml-m2
[s14]: features.md#14-graph-layout-engine-m3m4
[s15]: features.md#15-svg-output
[s16]: features.md#16-library-api-errors-and-security
[s17]: features.md#17-out-of-scope
