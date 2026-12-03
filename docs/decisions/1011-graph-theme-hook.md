# 1011 Theme hook for the graph families

Date: 2026-12-02. Builds on [decision 1100](1100-theme-mechanism.md). Evidence: `testdata/features/themes/THM-02-class`.

`org.hl7.fhir.uml.graph.DirectiveReplay.replay(items, family, store, reader, common)` is the single replay loop of a graph
diagram's shared statements: a `!theme` line applies `Themes.apply` for the family at its position, `<style>` lines are
collected, everything else goes to the skinparam reader and then the common-command parser. It returns the last theme (the
caller passes it to `CommonCommands.withThemeScale`) and the style lines. The class and object renderers call it with
`Theme.Family.CLASS`; the description and state renderers call it with their own family and convert their directives to
`DirectiveReplay.Item`s.

Class values that no skinparam expresses are theme-only keys (as decision 1100 allows): `themespotbackgroundcolor`,
`themespotbordercolor` (also per kind: `themespotclass...`, `themespotinterface...`, `themespotenum...`),
`themespotradius`, `themespotglyphcolor`, `themeiconbordercolor`, `themeiconbackgroundcolor`. `plain` also sets the
`object*` keys so objects follow the class boxes (corpus object files use `!theme plain`; no object probe exists).

Result (THM-02, five looks): T2 5 of 5, T1 4 of 5; `spacelab` misses only the title frame gradient (furniture, as in the
sequence probe). `ThemeSuite.IMPLEMENTED` now lists THM-02 and its `ours/` snapshots are kept.
