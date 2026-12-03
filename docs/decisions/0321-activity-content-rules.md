# 0321: Activity content rules from the corpus

Status: accepted. Each rule is evidenced by a stored official SVG; none is guessed.

- **Notice banner, repeated statements.** The deprecated `#colour:` banner line is drawn once per distinct message
  (`single-member-match-consent-decision-flow`: three `#pink:` actions give one pink line, two `#palegreen:` one line).
- **Multi-line `#colour:` action.** When the action text spans source lines the message is
  `This syntax is deprecated, you must add <<#pink>> at the end of the line, after the ';'`
  (`member-match-consent-decision-flow`).
- **`\n` in a multi-line action.** A written `\n` stays literal text when the action spans several source lines (it is
  a line break only in a one-line action): `overview-visit` draws `...request\nCheck Coverage [ITI-124]>` as text.
- **`skinparam ParticipantPadding N`** draws the six-line style notice in activity diagrams too (spec sequence 1.4);
  banner pitch 11.64 for these lines, 21.64 for the colour notices (`workflow-overview`).
- **`title: text`** (colon form) is a title and the colon is dropped (`tewhatuora` files). Shared
  `CommonCommandParser`, so every diagram kind accepts it.
- **`defaultFontSize` and furniture.** In activity diagrams the title keeps 14 px bold under `defaultFontSize 16`
  (`push-onboarding-flow`): `FurnitureMetrics.defaultFontSizeApplies` is false for the graph preset. Decision 0090 had
  no evidence either way; sequence and data keep their behaviour.
- **Label sizes.** Branch labels, case labels and `{and}` take `defaultFontSize` when the document sets it, else 11
  (`tewhatuora` 16, `UC_eMed_01_01_plancheck` 14, `MII-PRO` 11 with `activity FontSize 10`). The text inside a decision
  hexagon takes `activity FontSize`, else `defaultFontSize`, else 11 (`MII-PRO` 10). The swimlane title takes
  `defaultFontSize` when set, else 18 (`sf-activity-pdlgc`: 12).
- **Start and stop colours.** `ActivityStartColor` sets only the start fill; the ring stroke is `#222`; the stop symbol
  ignores `ActivityEndColor` (corrects ACT-15/n; the probe and `UC_eMed_01_01_plancheck` agree).
