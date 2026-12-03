# 0300: Activity (new syntax) parser and model

Status: accepted. Builds on 0004, 0007, 0008; evidence is `docs/spec/activity.md`, the activity feature probes and
the corpus official SVGs (no oracle runs).

- Package `org.hl7.fhir.uml.activity`. `ActivityParser` turns a preprocessed block into a tree of sealed `Node`
  records (flows are `List<Node>`; structured nodes hold nested flows). Text stays raw; Creole is handled later.
- Detection: a block is an activity diagram only when some statement is unambiguous (`:text;`, `start`, `stop`,
  `if (`, `while (`, `switch (`, `partition`, `fork`, `split`, `repeat`, a non-numeric `|name|`). Otherwise the
  outcome is NOT_ACTIVITY and the sequence renderer runs. `UmlRenderer` tries the activity renderer first.
- Errors follow the oracle: unmatched `endif`/`endwhile`/`end fork`/`endswitch` give a Syntax Error; `repeat :x;` and
  `backward :x;` must end on their line; unknown `#color:` names report "No such color".
- The deprecated `#color:text;` syntax draws the oracle's banner (spec section on banners).
- `<style>` blocks are translated to skinparam equivalents; skinparams are read with exact names.
- Legacy-syntax activity files (manifest `oldact`) belong to the graph family and are not handled here.
- Swimlanes are active only with two or more distinct lanes (one lane renders as a plain diagram).
