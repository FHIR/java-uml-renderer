# 1430 Enforce block deadlines and diagram limits

Date 2026-12-06. Implements items 7 to 9 of [decision 1427](1427-owner-answers-after-1426.md), following
[decision 1416](1416-layout-budget-and-limits.md#second-review-round) and
[decision 1423](1423-cli-font-metrics-limits-clock-options.md#review-fixes).

## Deadline before drawing

After a successful parse, the activity and sequence renderers check the block's absolute deadline through
`LayoutClock` before replaying directives or measuring text. If it has passed, the block reports
`The layout time budget was exceeded` at its opening line, produces no image and ends family dispatch. Drawings
that start in time use the existing layout budgets for these two families.

## Element, nesting and SVG limits

JSON and YAML count each source value once, including the root, every collection and every scalar. Mapping keys
are labels. A value from a repeated YAML key counts even when a later value replaces it in the drawing.
The value parsers stop at the first value over `maxElements` that they read. For example, `[1,2,3,]` reaches
the limit with `--max-elements 2` before the JSON reader sees the trailing comma. JSON checks a scalar's token
boundary before counting it. YAML first prepares the entire body, so a tab-indented line anywhere in it triggers
the invalid-data banner before the value parser runs. The limit produces the error
`The diagram has more than N elements` at the block's opening line, no image and CLI exit status 1.
Invalid data within the resource limits still draws the invalid-data banner.

| Family | What `maxNestingDepth` counts |
|-|-|
| Mindmap | Nodes along the path from a root to the current node. Each root is level one. A node attached across a permitted gap in the written levels adds one level. |
| WBS | Nodes along the path from the single root to the current node, with the root at level one. |
| Activity (current syntax) | Open control-flow and partition frames, counted together. Activity enforces a stack-safety ceiling of 128 frames when the configured limit is higher. |
| Sequence | Open participant boxes and open combined fragments are counted separately, with the outermost of each at level one. `group`, `alt`, `opt`, `loop`, `par`, `break`, and `critical` open fragments. `else` starts a branch of the same fragment. A `ref` is standalone, including its multiline text form. |
| JSON | Open objects and arrays, with a top-level collection at level one. A scalar adds no level. |
| YAML | Open mappings and sequences, with a top-level collection at level one. Inline sequences and sequences at the same indentation as their owning key count as collections. A scalar adds no level. |

These checks use `The diagram is nested too deeply (more than N levels)`. For a tree, the error points to the
offending node. For activity and sequence it points to the statement opening the frame, box or fragment. A sequence
nesting error ends family dispatch. For data it points to the block's opening line. The tree parser checks the actual
path before reading the label and retains its ceiling on written levels. The data readers check collections before descending. Their stack-safety
ceilings are 201 collection levels for JSON and 101 for YAML, derived from their previous zero-based guards.

Sequence layout still draws frames through 120 levels and walks deeper, permitted fragments without frames.
It traverses the branches at that cutoff with an explicit stack, preserving branch order and per-branch lookahead.
The sequence warning scan also visits nested fragments without recursion.

Current-syntax activity, mindmap, WBS, JSON and YAML now check `maxOutputChars` after serializing the complete
SVG, including titles and banners. An SVG that exceeds the limit produces no image and reports the same
line-free error as the other families, `the drawing is too large (more than N characters)`.

## Tests

- `GraphBudget1416Test.anActivityOrSequenceParsedInTimeDoesNotStartDrawingAfterTheDeadline` moves the
  injectable clock past the deadline on its first read after parsing. For both families, it checks the exact
  budget error and verifies that drawing never measures text.
- `DiagramLimits1430Test` covers exactly-at-limit success and one-over failure for each new limit. Its cases
  include mindmap indentation and a gap in written levels, YAML inline and same-indent sequences, repeated YAML
  keys, the SVG size of invalid-data banners and a 100,000-level JSON input with both default and raised limits.
- `DataDiagramsTest` checks the typed element and depth errors and still renders a wide JSON document and a
  100-level JSON mapping. `MainOptionsTest` checks exit status 1 and the absence of both SVG files when data
  crosses `--max-elements`.

## Review fixes

The tree parser now finds trailing stereotypes by scanning backward, and data highlight paths scan quoted tokens
by skipping escape pairs. The activity probe makes leading and trailing alignment repeats possessive.
An audit of repeated-group patterns on those paths also found sequence repetitions in arrow recognition,
automatic numbering and participant link labels. Those patterns now use stack-safe quantifiers.

`DiagramLimits1430Test` exercises the three reported parser sites with lines of about 65,000 characters.
It checks the activity ceiling at 128 and 129 frames, renders data at the 201-level JSON and 101-level YAML
ceilings and checks the error one level higher. Sequence tests check a two-level fragment and a 3,000-level
fragment against the configured limit. JSON tests cover incomplete scalar tokens and the first over-limit value
in an input with later invalid syntax.

## Graph parser recheck

The stack-safety audit covered the shared graph grammar and the class, object, description (including use case),
state and legacy activity packages. Unbounded repetitions of qualified name parts, description decorations and
arrow modifiers now use possessive quantifiers where the following grammar can consume no completed repetition.
Class, object and state name patterns already used possessive repeats. Other graph repetitions are over individual
characters or have fixed bounds. The floating-note colour token sits at the end of the header.

`NoteHeader` reads targets without recursive regex groups. A qualified target can still give back a `::`
pair when the longest target leaves an invalid tail. For repeated graph note colours and links, the scanner
resolves candidate suffixes once from right to left. It keeps the previous preference for greedy colour tokens
and the earliest viable link close. A colour followed immediately by a colon can still end before inline text.

The sequence link probe checks adjacent arrow characters in one pass. Tree stereotypes can end immediately before
a final Java line terminator, including NEL, and colour validation runs before hierarchy validation.
`GraphLineLimits1430Test` covers all ten reported regex sites with lines below the 65,536-character cap on the
normal test stack, as well as note token boundaries and a long sequence arrow body with no endpoint.

## Inline note and sequence group suffixes

The core pattern audit checked optional colour tokens followed by inline text, including the description note forms,
current-syntax activity notes and sequence group headers. The description and activity note suffixes now consume
the full colour token and try its last eligible colon only if the full token leaves an invalid tail. The inline
tail consumes its separator blanks possessively, so a mid-line terminator cannot trigger another scan of the
same blank run. Sequence groups also consume the attached colour and title separator possessively. Each of these
paths now takes linear time in the suffix length. Other graph colours at the end of a header have no following
inline-text alternative.

`ColourSuffix1430Test` compares the former note suffix captures with the new scanner. It also checks the previously
slow headers and the shared graph note's inline blank run with a 500 ms bound on threads requesting a 1 MiB stack.

Measured on the same host before and after the change:

| Input | Before (ms) | After (ms) |
|-|-:|-:|
| Description `note left of` with colons in the colour token | 13,135 | 0.342 |
| Description `note on link` with colons in the colour token | 13,591 | 0.299 |
| Description `note left` with colons in the colour token | 13,639 | 0.297 |
| Activity note with colons in the colour token | 14,664 | 0.368 |
| Sequence group with colons in the colour token | 2 | 0.556 |
| Sequence group with a long blank run before the title | 15,438 | 0.468 |
| Shared graph note with a long blank run after the inline colon | 9,256 | 1.683 |

## Long-line parser audit

The follow-up audit covered whitespace before a wildcard payload, lazy captures followed by trailing whitespace,
and overlapping whitespace or arrow runs. It traced the sequence, class, object, description, state, current and
legacy activity, data and tree readers through shared furniture, skinparam, theme and Creole parsing. Prefixes
that end at a disjoint token consume their blanks possessively. A trimmed title tests trailing blanks only from
the beginning of their run. The two formerly overlapping dash runs no longer give dashes back to each other.
Captures that formerly borrowed a blank for a required title or spot keep that case.

`LongParseLines1430Test` renders with default limits and a requested 1 MiB stack. It derives keywords from the
production pattern fields, inline regex literals, literal guards and switch labels, with explicit prefixes for
compound statements and note bodies. It checks blanks, dashes, colons, hashes, stars and equals near the line cap,
with NEL, line separator, paragraph separator and carriage return. The matrix exercises 24 entry contexts,
including unsupported salt dispatch and an aggregate Creole note with fifteen long lines. Each render must finish
within 750 ms and avoid internal errors. The audit and matrix cover these forms and do not establish a time bound
for every possible Java regex or future grammar change.

The initial trial of a clock-checking `CharSequence` led to the mandatory regex entry point described below.

End-to-end measurements on macOS with the default limits and a requested 1 MiB stack.
The baseline timing process was stopped when a case exceeded 30 seconds.

| Input | Before (ms) | After (ms) |
|-|-:|-:|
| sequence note | 5133.666 | 24.643 |
| sequence anchor | 7046.040 | 2.748 |
| state declaration | 21744.067 | 13.446 |
| state description | 22759.474 | 2.614 |
| highlight | 11443.799 | 2.566 |
| class association | 15778.279 | 3.532 |
| class separator | 7555.846 | 59.717 |
| object separator | 15685.108 | 12.719 |
| activity if | 6062.506 | 5.066 |
| activity else | 6238.184 | 0.876 |
| activity repeat | >30000 | 0.597 |
| activity partition | >30000 | 0.805 |
| activity lane | >30000 | 0.549 |
| activity arrow | 4172.428 | 0.543 |
| legacy arrow | 9188.203 | 8.295 |
| scale | >30000 | 1.934 |
| caption | >30000 | 0.841 |
| header | >30000 | 0.610 |
| hide show | >30000 | 0.621 |
| skinparam | >30000 | 0.583 |
| creole list | 5147.547 | 12.884 |
| creole titled rule | 7495.897 | 4.673 |

The fifteen-line note rendered in 78.267 ms. The capture comparison checked 1,176,000 generated inputs
against the previous patterns and the former class and object stereotype rule with zero differences.

## Guarded regexes

Core compiles and executes regular expressions through `Regex`. The source audit parses the Java syntax and
rejects direct regex construction and matching, including the regex methods on `String` and method references.
Outside a render scope the matcher receives its original input. Inside it, matchers share a counter and poll the
deadline every 4,096 character reads, including reads from subsequences and replacement or split operations.
The single-character literal split uses the JDK's linear fast path.

The guard covers the facade's source phase, preprocessing, theme recognition, family probes, parsing and drawing.
The block boundary translates regex expiry to the existing budget error and discards that block's images.
JSON and YAML use a fresh regex allowance for each block. Theme recognition also checks the clock before parsing
each theme reference. The existing polls still govern other work.

The revised theme tail, three activity condition forms and `elseif`, dotted legacy arrow, map anchor and state
history probes each process their candidate positions in linear time. Creole scans style tags only through the
last possible close, tries each attribute-name run once, and reuses the next link opener and closer as it advances.
The widened default-limit matrix samples punctuation and delimiter runs across 25 contexts, including a map body.
Targeted cases assert captures, exact diagnostics or SVG text that requires reaching the intended paths. The regex
guard stops further matching at the first sample after the active deadline.

| Input | Before (ms) | After (ms) |
|-|-:|-:|
| Theme `from` tail | 8,971.056 | 8.589 |
| Fifteen theme lines with a 100 ms budget | 1,023.222 | 5.050 |
| Activity `if` | 2,029.335 | 6.977 |
| Activity `while` | 3,335.590 | 1.591 |
| Activity `repeat while` | 3,995.943 | 1.339 |
| Legacy dotted name | 846.656 | 6.733 |
| Map anchors | 9,278.018 | 10.341 |
| State history evidence | 1,310.334 | 4.556 |
| Creole `closeTags` directly | 1,184.644 | 1.606 |
| Creole `closeTags` in a rendered class member | 1,855.524 | 31.827 |
| Creole font attributes | 27,338.481 | 10.978 |
| Creole link openers | 490.389 | 4.846 |

One million generated comparisons matched the previous captures or output at the rewritten sites. A batch of 96
feature inputs returned identical SVG bytes and issues. In nine alternating warm measurements of that batch,
the median went from 88.51 ms to 89.62 ms. A second comparison used the revised code on both sides and disabled only
the input wrapper in the control. The same 96 inputs matched byte for byte and the median went from 89.68 ms without
the wrapper to 90.57 ms with it.

## Verification

On macOS arm64 with JDK 21.0.6 and Maven 3.9.11, based on `2384496e`:

- `./mvnw verify -Dtest=GraphBudget1416Test,DiagramLimits1430Test,DataDiagramsTest,MainOptionsTest -Dsurefire.failIfNoSpecifiedTests=false`
  passed 59 core tests and 34 CLI tests. The selector matched no conformance tests.
- `./mvnw verify` passed the full reactor. Core reported 1,231 tests with 17 skipped, CLI 49 with none skipped,
  and conformance 155 with 12 skipped. Feature snapshots passed without approval or changes. The skipped tests
  require the corpus, which was unavailable in the implementation worktree.

The review regressions reproduced all three long-line failures with production code from `4d301b90`.
After the fixes, the focused run passed 145 core tests and 34 CLI tests. The full `./mvnw verify` passed with
1,241 core tests (17 skipped), 49 CLI tests (none skipped) and 155 conformance tests (12 skipped).
Feature snapshots again passed without approval or changes.

The graph recheck reproduced all ten long-line graph failures on `aeddd3a2`. The focused command
`./mvnw verify -pl org.hl7.fhir.uml.core -Dtest=GraphLineLimits1430Test,DiagramLimits1430Test` passed all
49 tests after the fixes. A comparison against the previous note grammar matched targets and suffixes on
100,000 generated short inputs. The full `./mvnw verify` passed with 1,257 core tests (17 skipped),
49 CLI tests (none skipped) and 155 conformance tests (12 skipped). Feature snapshots passed without approval
or changes. The corpus was unavailable in the implementation worktree.

The colour suffix recheck reproduced five inputs taking over 13 seconds and a shared graph inline-blank input
taking over 9 seconds on `9dab7964`. All seven timing inputs completed in under 2 ms in the final core run.
Generated comparisons matched the former graph note, activity note and sequence group captures.
`./mvnw verify -pl org.hl7.fhir.uml.core` passed with 1,265 tests (17 skipped). The full `./mvnw verify`
passed with the same core counts, 49 CLI tests (none skipped) and 155 conformance tests (12 skipped).
Feature snapshots passed without approval or changes.

The long-line fixes based on `9a942724` passed the focused 24-context sweep. Both the core module verify and full
`./mvnw verify` passed with 1,289 core tests (17 skipped). The full reactor also passed 49 CLI tests
(none skipped) and 155 conformance tests (12 skipped), including the unchanged feature snapshots without
approval. The corpus was unavailable in the implementation worktree.

The regex guard and linear scans based on `9d335ed7` passed the focused command
`./mvnw verify -pl org.hl7.fhir.uml.core -Dtest=RegexCoverageTest,GraphBudget1416Test,FeatureCaseTest,ConditionLineTest,LongParseLines1430Test`
with 115 tests and none skipped. The core module verify and full `./mvnw verify` both passed with 1,299 core tests
(17 skipped). The full reactor also passed 49 CLI tests (none skipped) and 155 conformance tests (12 skipped).
Feature snapshots passed without approval or changes. The corpus was unavailable in the implementation worktree.
