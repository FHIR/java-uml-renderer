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
characters or have fixed bounds. The description note's optional single colour and the shared floating note
headers also have fixed bounds on the number of tokens.

`NoteHeader` reads targets without recursive regex groups. A qualified target can still give back a `::`
pair when the longest target leaves an invalid tail. For repeated graph note colours and links, the scanner
resolves candidate suffixes once from right to left. It keeps the previous preference for greedy colour tokens
and the earliest viable link close. A colour followed immediately by a colon can still end before inline text.

The sequence link probe checks adjacent arrow characters in one pass. Tree stereotypes can end immediately before
a final Java line terminator, including NEL, and colour validation runs before hierarchy validation.
`GraphLineLimits1430Test` covers all ten reported regex sites with lines below the 65,536-character cap on the
normal test stack, as well as note token boundaries and a long sequence arrow body with no endpoint.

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
