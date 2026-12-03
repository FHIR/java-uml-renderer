# 0322: Plain theme, colour inheritance and legend look in activity diagrams

Status: accepted. Evidence: stored official SVGs of the corpus files named below.

- **`!theme plain`** (`flowchart-debugging`, `MII-PRO-Terminologie-Entscheidungsbaum`): action and decision fill `#FFF`,
  outlines `#000` of width 1, arrows `#000`, start and stop symbols `#FFF` with `#000` rings, default font Verdana, title
  22 px bold. Held as a theme layer (`ActStyle.plainTheme`), so a document skinparam still wins. Other themes stay
  ignored. Verdana widths are measured with the JDK fallback, so only T1 content is claimed.
- **Decisions inherit the activity colours.** `ActivityDiamondBackgroundColor` and `...BorderColor` default to the
  document's `ActivityBackgroundColor` and `...BorderColor` rather than the built-in grey (`sf-activity-pdlgc`,
  `MII-PRO`). Implemented with `StyleResolver.userSets` and `userFill`, which read only the document and theme layers.
- **`activity { ArrowColor ... }`** colours edges like `ArrowColor` (`UC_eMed_01_01_plancheck`).
- **Legend.** Lines keep their indentation relative to the least indented line (the leading blanks become their own
  text run, as in the oracle); the legend has no fill when the document sets `backgroundColor` and no legend colour; its
  corner radius is half of a user `roundCorner` (`authorization-model-evaluation`: 10 gives 5). The top legend's
  position (22 down when there is no title) is not fitted yet.
- Legend dedent changes the shared common-command parser, so it applies to sequence legends too; the old unit test that
  assumed every line was stripped was updated. The sequence corpus ratchet is unchanged.
- **`<style>` additions** (ACT-15/a, i, j): `activityDiagram { BackgroundColor }` also fills start, actions and stop disc;
  one-line rules such as `start { BackgroundColor red }` are read; `.class { BackgroundColor, LineColor, FontColor }`
  colours actions carrying that stereotype. This is a minimal reader inside `ActStyle`; no shared style-blocks parser had
  reached `dev` when this was written (switch to it when it lands).
- **Decision text colour.** `ActivityDiamondFontColor` colours the text inside the decision only; branch labels use the
  default font colour (ACT-15/m).
- **`scale` enlargement cap.** A width, height or box `scale` enlarges by at most 4 (`ScaleSpec.MAX_FIT_ENLARGEMENT`;
  ACT-16/k: 800 width on a 65 px diagram gives 4, not 12.3). Shared with sequence; the sequence ratchet is unchanged.
