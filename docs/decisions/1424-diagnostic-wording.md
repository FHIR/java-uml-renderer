# 1424 Keep short functional diagnostics and reword longer matches

Date: 2026-12-05. Implements [decision 1414 item 12](1414-owner-answers-after-m7.md#decisions)
and resolves the error-wording question in [decision 1409](1409-m7-hardening-round-status.md#owner-decisions-needed).

Keep short functional labels of about three words or fewer. A single interpolated identifier counts as one token
in a terse label such as `No class <id>`. Longer messages use our own wording and retain the information an author
needs to fix the issue.

## Evidence and comparison

The audit followed core Java message producers through the renderers, parsers, source and preprocessing layers,
layout, and SVG writer. It compared them with the `errors[].message` fields of 618 committed feature
`official/oracle.json` files and the available stored results for the 2,071 pinned corpus manifest paths.
The corpus cache had 2,027 of those records, including all 23 stored errors and 18 no-diagram outcomes
described in [spec/errors.md](../spec/errors.md). The 44 paths without a record were 34 diagrams and six
includes with manifest status `ok` and four diagrams with status `gone`. The corpus added one distinct
message, the directory-theme error with `ihe-ro`, for 51 distinct labels after wrapper removal. The feature
records identify oracle version 1.2026.10. The audit used the stored error fields and the error spec.

Two of the 51 labels are authored by our [oracle runner](../../tools/oracle/oracle_common.py).
Its include expander emits `includes are nested more than 20 deep, so the diagram hasn't been rendered`
in PRE-04-include-depth. Its exit fallback constructs `PlantUML exited with code 200: ...` from the
process status and output tail in the unknown-kind cases. Both labels are excluded from the wording
guard, so the library's `Includes are nested more than <N> deep` is outside the oracle match count.

The comparison removes the oracle runner's `PlantUML: ` prefix, the assumed-diagram-type annotation, and
the common included-file location suffix. The tables count a text template once across argument values.
They count source emission sites separately, excluding comments and tests. Differences of case, punctuation,
or a few tail words are noted where they explain why a disclosure referred to a match.

`CaseComparator` reads status and the SVG filenames for T0. Where both sides report `error` and the oracle
names a positive line, it checks the first numeric line in `errors` on each side. A missing, empty, or malformed
first error on our side fails that check. It reads the message solely to display it on a failure.
The suite adapters derive our status from errors and write the `Issue` line and message to generated
`result.json`. `ErrorSuiteTest` also compares first-error lines directly. The publisher-facing API delivers
the issue's severity, file, line and message separately, as described in [the error model](../user/error-model.md).
The wording change leaves these checks, the outcomes, the lines, and the issue order intact.

## Matching short labels retained

| Core wording | Core sites | Stored feature evidence |
|---|---:|---|
| `Syntax Error?` | 40 | e.g. ERR-01-first-line-error |
| `No such color` | 8 | e.g. SEQ-05-participant-colour-stereo-order |
| `Cannot find if` | 3, including the shared group-close branch | ERR-01-activity-else-without-if, ERR-01-activity-endif-without-if |
| `Cannot find fork` | 2, including the conditional fork/split branch | ACT-07-fork-split |
| `Cannot create group` | 2 | ERR-01-sequence-end-without-group, ERR-01-sequence-else-without-group |
| `Missing starting box` | 1 | SEQ-27-box |
| `Bad indentation` | 4 | MM-01-hierarchy, MM-03-indentation |
| `Bad tree structure` | 3 | WBS-01-tree |
| `error42L` | 1 | MM-01-hierarchy, MM-03-indentation |
| `No class <id>` | 4 | CLS-24-lollipop-association-class records `No class I` |
| `Not known: <member>` | 1 | CLS-21-notes and LAY-14-notes record `Not known: A::g` |

`Cannot open URL`, `Fatal parsing error` and `Syntax error: component` occur in the stored output, while
the corresponding renderer diagnostics appear in the catalogue below.

## Longer wording replaced

Each replacement below is our own wording. The theme forms share one producer and count as two templates.

| Previous core wording | Sites | New core wording | Stored feature evidence |
|---|---:|---|---|
| `Use 'allowmixing' if you want to mix classes and other UML elements` | 2 | `Add 'allowmixing' before combining classes with other UML elements` | CMP-18-allowmixing, COM-14-scale-statement-errors (the stored message has a final period) |
| `After create command, you have to send a message to "<id>"` | 2 | `Put a message to "<id>" immediately after its create command` | SEQ-16-create-destroy, SEQ-16-create-reverse-error |
| `WBS diagram only accepts one root first declared.` | 1 | `A WBS diagram must have a single root` | WBS-01-tree |
| `Port can only be used inside an element and not at the root` | 1 | `Declare the port within an element body` | CMP-09-port (the stored message ends with `not at root level`) |
| `Function not found <name>` | 6 | `No matching function for <name>` | PRE-06-definelong-call-forms, PRE-12-error-arity, PRE-11-error-archimate-macro-arity, PRE-11-error-material-six-args |
| `No such element <target>` | 1 | `Unknown hide/show target: <target>` | CLS-17-hide-target-errors |
| `Scale cannot be zero` | 1 | `Use a nonzero scale factor` | COM-14-scale-statement-errors |
| `The state <name> cannot be used here.` | 1 | `Declare a dotted state under '<prefix>' to reference '<name>'` | STA-04-composite |
| `Map definition should contains key => value` | 1 | `A map row needs a key followed by '=>' and a value` | OBJ-02-map-tables, OBJ-03-row-anchored-edges |
| `No such entity <target>` | 1 | `Unknown map target: <target>` | OBJ-03-row-anchored-edges |
| `Unclosed <style> block: '</style>' is missing` | 1 | `Close the style block with '</style>'` | STY-07-style-blocks |
| `Error in style definition: Property '<name>' declared outside of any block` | 2 | `Place style property '<name>' inside a selector block` | STY-07-style-blocks (one path lowercases the name) |
| `Cannot load theme <name>` | shared | `Theme '<name>' is unavailable` | THM-07-file-and-errors |
| `Cannot load theme <name> in <dir>` | 1 shared | `Theme '<name>' cannot be loaded from <dir>` | THM-07-file-and-errors and five IHE RO corpus diagrams |
| `Nowhere to return to.` | 1 | `Send a message before using 'return'` | SEQ-15-return |
| `You cannot Activate/Deactivate just after a ...` | 1 | `'<command>' cannot immediately follow a delay` | SEQ-16-destroy-after-delay |
| `Cannot read: <dimensions> <data>` | 1 | `Invalid bitmap sprite data: <dimensions> <data>` | CMP-15-sprites, TXT-15-sprite-pixel |
| `This element (<name>) is already defined` | 2 | `Duplicate element declaration for '<name>'` | CMP-01-agent |
| `No such internal sprite: <path>` | 1 | `Bundled sprite not found: <path>` | TXT-15-sprite-jar-unknown |

## Remaining catalogue of core diagnostics

The table lists our wording with no identical recorded oracle error. Angle brackets indicate runtime
values unless the quoted text is a syntax token. Repeated messages across parsers and renderers are grouped.

| Producer | Text templates |
|---|---|
| Source and dispatch | `The source is <length> characters long; the limit is <limit>` · `Unknown diagram type '@start<kind>'` · `The diagram type '@start<kind>' is not yet supported` · `This diagram type is not yet supported (only sequence diagrams can be rendered)` |
| Image naming | `The image name "<name>" is used again; the image from the block at line <line> is replaced` · `The image names "<first>" and "<second>" differ only in case; on a case-insensitive file system one replaces the other` |
| Issue formatting | Included-file location suffix ` (at line <line> of <basename>)`. `Issue.toString()` prints severity, optional file and line, and message. The issue record also accepts caller-supplied wording. |
| Top-level failure | `Internal error: <exception>` · `Internal error: the diagram is nested too deeply` |
| Preprocessor limits and internal failures | `The macros are nested too deeply to be run` · `Internal error while preprocessing: <exception>` · `The diagram is longer than <N> lines after includes` · `The diagram is longer than <N> characters after includes and macros` · `The macros ran for more than <N> steps` · `The macros ran for longer than the time budget of <duration>` · `Expressions are nested more than <N> deep` · `Macros are nested more than <N> deep (<name>)` |
| Preprocessor lengths | `The statement is longer than <N> characters` · `A line is longer than <N> characters after substitution` · `A definition expands to more than <N> characters` · `A value is longer than <N> characters` · `A number is longer than <N> digits` |
| Preprocessor directives and expressions | `!elseif without a matching !if` · `!else without a matching !if, !ifdef or !ifndef` · `!endif without a matching !if, !ifdef or !ifndef` · `!ifdef or !ifndef is never closed with !endif` · `Cannot read the condition: <text>` · `Cannot read the variable assignment: <text>` · `!return is only allowed inside a !function` · `The preprocessor statement !<keyword> is not supported` |
| Macro definitions and calls | `!define needs a name` · `!definelong needs a name` · `!definelong <name> is never closed with !enddefinelong` · `The parameter list of <name> is not closed` · `Cannot read the parameter '<parameter>' of <macro>` · `Cannot read the parameter "<parameter>" of <macro>` · `!unquoted must be followed by procedure or function` · `!<kind> <name> is never closed with <end keyword>` · `Cannot read the header of !<kind>: <text>` · `unquoted function/procedure cannot use expression` |
| Includes | `!<keyword> needs a file name` · `!includesub needs file!NAME` · `Cannot include <target>: <reason>` · `Cannot include <target>!<part>: no such !startsub` · `Includes are nested more than <N> deep` · `The included file <target> is longer than <N> characters` |
| Include reasons | `includes of URLs are not allowed` · `a standard library file is not written in quotes` · `including a part of a file with ! is not supported` · `no such file` · `only standard library files can be included from the standard library` · `a standard library file is written <library/file>` · `the file is outside the standard library` · `standard library "<name>" is not supported` · `unknown standard library "<name>"` · `no file "<path>" in standard library "<name>"`. Resolver refusals and exception details can supply additional text. |
| Preprocessor warnings | `!option <name> is ignored` · `!pragma without a name is ignored` · `!pragma <name> is ignored` |
| Other parser errors | `No such color <value>` · `No such color: <value>` · `Internal error: empty participant body` · `A switch needs at least one case` · `Cannot find while` · `Cannot find repeat` · `Cannot find switch` · `Cannot find split` |
| Limits in parsers and drawing | `The layout time budget was exceeded` · `layout budget exceeded` · `Too many elements (limit <N>)` · `Too many elements in the diagram (limit <N>)` · `The diagram has more than <N> elements` · `The diagram has too many elements` · `The diagram is nested too deeply (more than <N> levels)` · `The tree is nested too deeply` · `The names in the diagram add up to more than <N> characters` · `The names in the diagram have more than <N> dot-separated parts` · `the drawing is too large (more than <N> characters)` |
| Drawing failures | `The diagram is nested too deeply to draw` · `The data is nested too deeply to draw` · `internal error while drawing the diagram: <exception>` (tree) · `internal error while drawing the <family> diagram: <exception>` (class, description, state, legacy activity, activity, sequence) · `Internal error while drawing the data diagram: <exception>` |
| Sprite errors and warnings | `The sprite is not an <svg> element` · `Cannot find the size of the sprite: its <svg> needs a viewBox or a width and height` · `The sprite is too large (more than <N> units)` · `The sprite has too many shapes (the limit is <N>)` · `The sprite is too complex (more than <N> path segments)` · `The sprite is nested too deeply (the limit is <N>)` · `The sprites of the diagram are too complex` · `The sprites of the diagram are too complex (more than <N> shapes and path segments in all)` · `The sprites used by the diagram draw more than <N> shapes and path segments in all` · `Pixel sprites are not supported; sprite <name> is ignored` |
| Style and common-command readers | `Error in style definition: too many nested selectors` · `skinparam without a name ignored` · `skinparam entry without a name ignored` · `skinparam '<name>' has no value; ignored` · `unknown skinparam '<name>' ignored` · `skinparam block is not closed` · `<kind> block is not closed` · `scale must be positive; ignored: <body>`. Common-command warnings are reader results. Tree rendering forwards the skinparam warnings. |
| Graph and layout warnings | `a step of the layout reached its limit; a simpler layout was used` · `duplicate id ignored: <id>` · `cluster <id>: unknown parent <parent>, placed at the top level` · `cluster <id>: parent cycle or nesting deeper than <N>, placed at the top level` · `node <id>: unknown cluster <cluster>, placed at the top level` · `edge <id>: unknown end <id>, ignored` · `duplicate edge id ignored: <id>` · `note <id>: unknown note or target <target>, ignored` · `note <id> attached twice, later attachment ignored` · `same-rank constraint not honoured: <a> / <b>` · `order constraint not honoured: <a> / <b>` · `layout simplified: size cap reached (<reason>), nodes placed in a grid` · `layout failed (<exception type and location>), nodes placed in a grid` · `layout simplified: time budget or size cap reached` |
| SVG writer warnings | `canvas <dimension> is not a positive finite number; written as 1` · `element nesting deeper than <N> dropped` · `link refused (scheme or form not allowed): <target>`. The writer returns these in its `SvgDocument`. |
| API and infrastructure exceptions | `<limit> must be positive` (including `layoutBudget`) · null required arguments name the argument · `font size out of range: <size>` · `not drawable as an outline: <N> chars` · `built-in font metrics resource <name> is missing/is too large/is unreadable` · `missing resource <name>` · `cannot read <resource>` · `<resource>: key without a family: <key>` · `null text, fill or decoration` · `only a rect, ellipse, polygon or path can be shadowed` · `a gradient needs two plain colours` · `not a supported colour` · `paint` · `channel out of range`. Internal exceptions can supply the detail of a render failure. |

Warnings drawn as diagram content have no match in the stored error fields. These paths generate their own SVG
text. An error issue suppresses the failed block's image.

| SVG content producer | Text templates |
|---|---|
| Sequence, activity and description | `'skinparam ParticipantPadding' is ignored: use a style instead`, followed by the style example with `Padding <value>` |
| Class and description | `'skinparam handwritten' is deprecated: write '!option handwritten <value>' instead` |
| Sequence | `The leading '/' note-merge syntax is deprecated; use '&' to place notes on the same row instead.` |
| Activity actions | `This syntax is deprecated, you must add <<<prefix>>> at the end of the line, after the ';'` · `This syntax is deprecated and the color is ignored: write ':<text>; <<<prefix>>>' instead of '<prefix>:<text>;'` |
| Activity groups | `Missing '{': write '<kind> <title> {' and close it with '}'` · `'end <kind>' is deprecated: close the <kind> with '}' instead` |
| JSON/YAML without a data value | `Your data does not sound like <type> data` |

## Verification

`ErrorSuiteTest#longerDiagnosticsUseOurOwnWording` builds its comparison set from the committed feature output.
It renders the corresponding inputs through `UmlRenderer`, including the existing feature include resolver, and
checks issue wording against messages longer than three words. It ignores a final period and differences of case
so a cosmetic edit cannot pass. This checks observed output on those fixtures. The source catalogue also covers
branches and warnings outside those fixtures.

The guard failed on the original implementation. The focused run passed 149 core tests and five conformance
tests (two corpus skips). The first full run identified a duplicate-element assertion that matched the previous
message fragment. The test now checks the exact revised message.

`./mvnw verify` passed on 2026-12-05 at 17:49 CST, on macOS 27.2.1 arm64 with Microsoft JDK 21.0.6
(Java 17 target), Maven 3.9.11 and JUnit 5.11.4. The checkout was based on `a1c7529d` with this
package's edits. Core ran 1,196 tests (17 skipped), CLI 15, and conformance 150 (12 skipped). The
first-error-line tests and feature tier floors passed.

All 5,509 committed feature SVGs matched the generated bytes. This includes a separate CLI render of
`testdata/features/data/JSN-01-nested-chain-plateau`, whose nine snapshots sit outside the data suite's
fixture directory. There are zero changed `ours/` files. The committed snapshots consist of SVGs, and
the suite's diagnostic `result.json` is generated under `target/`. No snapshot approval was needed.
The Maven and SVG checks are recorded in `target/decision-1424/verify.log` and
`target/decision-1424/svg-compare.log`. The integration run owns corpus rendering and corpus digest verification.

## Review fixes

- Sequence `create` requires the next nonblank statement to emit a message to the participant. A title between
  `create B` and `A -> B` fails on the title line even though the later message goes to B. The revised message
  gives the placement rule. Both the intervening-statement branch and the end-of-block branch keep their
  previous location and severity.
- For a missing transition target `X.y`, the state parser checks whether the block introduces a dotted name
  with prefix `X`. Declaring `state X` alone does not satisfy it. The block scan accepts `state X.z` even after
  the transition. The revised text names the required prefix and the target.
- The guard compares exact long wording and every five-word run, after case folding and normalising quoted,
  qualified and known unquoted identifier slots. A different suffix therefore cannot hide the shared port
  sentence. The two retained identifier labels `No class <id>` and `Not known: <member>` stay short even when
  the identifier contains spaces. They are explicitly exempt.

Each of the 19 previous wordings was restored separately in a scratch copy and checked with
`./mvnw verify -Dtest='ErrorSuiteTest#longerDiagnosticsUseOurOwnWording' -Dsurefire.failIfNoSpecifiedTests=false`.
All 19 failed the wording assertion. The port reversion failed on CMP-09-port. The two theme mutations also
failed with the final theme identifier normalisation. The logs are under `target/decision-1424/review/`.

`./mvnw verify` passed at 18:02 CST on 2026-12-05 with the same host and toolchain as above, based on
`c3bf440a` plus this review diff. Core reported 1,196 tests (17 skipped), CLI 15, and conformance 150 (12 skipped).
The SVG comparison matched all 5,509 committed feature snapshots byte for byte, including the separate CLI
render of the nine nested-chain snapshots. The receipts are `review/verify.log` and `review/svg-compare.log`
under `target/decision-1424/`.

## Drawn warning texts that match the oracle's SVG text - owner decision

Five templates flagged by the review have identical wording in stored official SVG `<text>` elements.
Four have character-for-character examples in the committed renderer snapshots. The slash-note banner
matches after converting the oracle's non-breaking spaces to ordinary spaces. That spacing difference
also occurs in the sequence version of the ParticipantPadding banner.

| Drawn warning | Official feature evidence |
|---|---|
| Leading `/` sequence note-merge deprecation | SEQ-22-note-variants, `d-aligned.svg` and `h-aligned-over.svg`. |
| Legacy activity colour on `#pink:A;` and related actions | ACT-01-actions, `f.svg`, `t.svg`, `u.svg`, `v.svg`, `x.svg`. Also ACT-03-if, `u.svg`. |
| `'skinparam ParticipantPadding' is ignored` and the style example | ACT-08-placement-lanes, `banner.svg`; SEQ-16-create-head-offset, `d_pp.svg`; SEQ-33-padding and SEQ-33-participant-padding-lane. The wording also occurs in 35 stored corpus SVGs. |
| `'skinparam handwritten' is deprecated` and the `!option` form | CLS-28-skinparam-class, `r-handwritten.svg`; CMP-17-skinparams, `q-handwritten.svg`. The oracle also draws it in DEF-10-shadow-skinparam and MM-10-skinparam-page. |
| `'end group' is deprecated` | ACT-09-partition-group, `c.svg` and `m.svg`. |

The opening-brace warning in ACT-09-partition-group `c.svg` and `m.svg` also matches character for character.
The multiline activity colour warning has stored corpus evidence in two HL7/davinci-epdx SVGs. The invalid-data
notice for JSON and YAML has exact feature matches in JSN-01-json (`j.svg`, `y.svg`) and JSN-02-yaml
(`h.svg`, `r.svg`). The oracle also draws the JSON notice in ERR-09-unclosed-json-accepted.

T1 normalises spaces before comparing the SVG's styled text words. Rewording the notices would change SVG bytes and can change T1,
layout and appearance. The owner choices are to retain and disclose the drawn text as compatibility content,
or reword it and explicitly accept and record the affected SVG and tier differences. This review leaves the
drawn notices intact and recommends retaining and disclosing them to preserve the existing SVG contract.

## Follow-ups for the final docs pass

Update the single **Error message texts** row in
[handover/disclosures.md](../handover/disclosures.md). Of its eleven examples, the six reworded entries are
`allowmixing`, create, WBS root, port placement, function lookup, and hide/show target in the replacement table.
The five retained examples are `Syntax Error?` (40 sites), `No such color` (8),
`Cannot find if` (3), `Bad indentation` (4), and `Not known: <member>` (1).
The two tables above cover all 19 replacement templates (27 sites) and all 11 retained labels found by this audit.
Add a drawn-text entry to [handover/disclosures.md](../handover/disclosures.md) with the five reviewed banners,
the activity opener and multiline notices, and the JSON/YAML notice above. Record the slash banner's spacing
difference, the 35 corpus SVGs for ParticipantPadding, and the pending owner decision on T1 content.
Update the PRE-10 row in [handover/traceability/02-preprocessor.md](../handover/traceability/02-preprocessor.md)
to `Theme '<name>' cannot be loaded from <dir>`. The [feature grid](../features.md) now quotes that wording.
