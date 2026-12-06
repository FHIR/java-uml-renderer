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
The readers stop when a value exceeds `maxElements`. The error is `The diagram has more than N elements` at
the block's opening line. The block produces no image and the CLI exits with status 1. Invalid data within the
resource limits still draws the invalid-data banner.

| Family | What `maxNestingDepth` counts |
|-|-|
| Mindmap | Nodes along the path from a root to the current node. Each root is level one. A node attached across a permitted gap in the written levels adds one level. |
| WBS | Nodes along the path from the single root to the current node, with the root at level one. |
| JSON | Open objects and arrays, with a top-level collection at level one. A scalar adds no level. |
| YAML | Open mappings and sequences, with a top-level collection at level one. Inline sequences and sequences at the same indentation as their owning key count as collections. A scalar adds no level. |

These checks use `The diagram is nested too deeply (more than N levels)`. For a tree, the error points to the
offending node. For data, it points to the opening line. The tree parser checks the actual path before adding the node
and retains its ceiling on written levels. The data readers check collections before descending. Their stack-safety
ceilings are 201 collection levels for JSON and 101 for YAML, derived from their previous zero-based guards.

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

## Verification

On macOS arm64 with JDK 21.0.6 and Maven 3.9.11, based on `2384496e`:

- `./mvnw verify -Dtest=GraphBudget1416Test,DiagramLimits1430Test,DataDiagramsTest,MainOptionsTest -Dsurefire.failIfNoSpecifiedTests=false`
  passed 59 core tests and 34 CLI tests. The selector matched no conformance tests.
- `./mvnw verify` passed the full reactor. Core reported 1,231 tests with 17 skipped, CLI 49 with none skipped,
  and conformance 155 with 12 skipped. Feature snapshots passed without approval or changes. The skipped tests
  require the corpus, which was unavailable in the implementation worktree.
