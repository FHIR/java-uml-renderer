/*
 * MIT License
 *
 * Copyright (c) 2026 java-uml-renderer contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.hl7.fhir.uml.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextBlockLayoutTest {

  private final TextMeasurer m = new JdkTextMeasurer();
  private final FontSpec f14 = FontSpec.of(14);

  private TextLayout layout(String src, Align align) {
    return TextBlockLayout.layout(CreoleParser.parse(src), m, LayoutOptions.of(f14, align));
  }

  @Test
  void singleLineMatchesHeadGeometry() {
    // spec 4.1: text width + 14 = head width; line height 16.488; baseline 13.535 below the top
    String label = "Alice";
    double width = 32.724;
    double height = 16.488;
    double ascent = 13.535;
    TextLayout t = layout(label, Align.CENTER);
    FontEvidence.expectation("layout text=" + FontEvidence.quoted(label) + " " + FontEvidence.font(f14)
        + " expected width=" + width + " height=" + height + " ascent=" + ascent);
    assertEquals(width, t.width(), 0.001);
    assertEquals(height, t.height(), 0.001);
    TextLayout.Text r = t.texts().get(0);
    assertEquals(0, r.x(), 1e-9);
    assertEquals(ascent, r.baseline(), 0.001);
    assertEquals(width, r.width(), 0.001);
  }

  @Test
  void multiLineStacksAtLinePitchAndCentres() {
    // spec 4.1: two-line head is 46.977 = 2 * 16.488 + 14
    TextLayout t = layout("Alice\nBo", Align.CENTER);
    assertEquals(2 * 16.488, t.height(), 0.002);
    TextLayout.Text a = t.texts().get(0);
    TextLayout.Text b = t.texts().get(1);
    assertEquals(16.488, b.baseline() - a.baseline(), 0.001);
    assertEquals((t.width() - b.width()) / 2, b.x(), 1e-6);
  }

  @Test
  void explicitAlignmentOverridesBlockDefault() {
    // the terminator ends the line it follows: x\l, x\r, a wide line, then x with the default
    TextLayout t = layout("x\\lx\\rlong long long\\nx", Align.CENTER);
    double w = t.width();
    List<TextLayout.Text> ts = t.texts();
    assertEquals(0, ts.get(0).x(), 1e-9); // \l
    assertEquals(w - ts.get(1).width(), ts.get(1).x(), 1e-6); // \r
    assertEquals(0, ts.get(2).x(), 1e-9); // widest line
    assertEquals((w - ts.get(3).width()) / 2, ts.get(3).x(), 1e-6); // default = centre
  }

  @Test
  void mixedFontSizesShareABaseline() {
    TextLayout t = layout("a<size:28>B</size>c", Align.LEFT);
    assertEquals(3, t.texts().size());
    double base = t.texts().get(0).baseline();
    for (TextLayout.Text x : t.texts()) {
      assertEquals(base, x.baseline(), 1e-9);
    }
    assertEquals(m.lineHeight(f14.withSize(28)), t.height(), 1e-6);
  }

  @Test
  void runWidthsAreAdditiveAndMeasuredWithTheRunFont() {
    TextLayout t = layout("x**y**z", Align.LEFT);
    double wx = m.width("x", f14);
    double wy = m.width("y", f14.withBold(true));
    assertEquals(wy, t.texts().get(1).width(), 1e-9);
    assertEquals(wx, t.texts().get(1).x(), 1e-9);
    assertEquals(wx + wy + m.width("z", f14), t.width(), 1e-6);
  }

  @Test
  void emptyTextHasNoSize() {
    TextLayout t = layout("", Align.LEFT);
    assertEquals(0, t.width());
    assertEquals(0, t.height());
  }

  @Test
  void emptyLineKeepsItsHeight() {
    TextLayout t = layout("a\n\nb", Align.LEFT);
    assertEquals(3 * 16.488, t.height(), 0.002);
  }

  @Test
  void tableHasNoPaddingAndAFrameAfterItsTexts() {
    TextLayout t = layout("|= H1 |= Header two |\n| a | b |\n<#FFFFAA>| ccc |", Align.LEFT);
    // only coloured rows and cells get a rectangle: here the third row, drawn before its text
    assertEquals(1, t.boxes().size());
    TextLayout.Box row = t.boxes().get(0);
    assertEquals(t.width(), row.width(), 1e-9);
    double lineH = m.lineHeight("a", f14);
    // 2 above, three rows of one line, 2 below
    assertEquals(3 * lineH + 4, t.height(), 1e-6);
    assertEquals(2 + 2 * lineH, row.y(), 1e-6);
    // the frame: four row lines then three column lines, all after the texts of the table
    assertEquals(7, t.grid().size());
    assertEquals(t.texts().size(), t.grid().get(0).before());
    assertEquals(0, t.grid().get(0).x1(), 1e-9);
    assertEquals(t.width(), t.grid().get(0).x2(), 1e-9);
    // a column is as wide as its widest cell, blanks included
    double col1 = Math.max(m.width(" H1 ", f14.withBold(true)), m.width(" ccc ", f14));
    assertEquals(col1, t.grid().get(5).x1(), 1e-6);
  }

  @Test
  void tableCellBlanksAreContent() {
    TextLayout t = layout("| a |", Align.LEFT);
    assertEquals(m.width(" a ", f14), t.width(), 1e-9);
    assertEquals(" a ", t.texts().get(0).text());
    assertEquals(0, t.texts().get(0).x(), 1e-9);
  }

  @Test
  void headerCellsAreMeasuredBold() {
    TextLayout t = layout("|= Name |", Align.LEFT);
    TextLayout.Text r = t.texts().get(0);
    assertTrue(r.font().bold());
    assertEquals(m.width(" Name ", f14.withBold(true)), r.width(), 1e-9);
  }

  @Test
  void listsIndentByLevelAndNumberOrderedItems() {
    TextLayout t = layout("* a\n** b\n# one\n# two", Align.LEFT);
    // ordered markers are texts of their own; unordered items get a round dot (corpus evidence)
    List<String> all = t.texts().stream().map(TextLayout.Text::text).toList();
    assertEquals(2, t.bullets().size());
    assertTrue(all.contains("1."));
    assertTrue(all.contains("2."));
    TextLayout.Text a = t.texts().stream().filter(x -> x.text().equals("a")).findFirst().orElseThrow();
    TextLayout.Text b = t.texts().stream().filter(x -> x.text().equals("b")).findFirst().orElseThrow();
    assertTrue(b.x() > a.x());
  }

  @Test
  void rulesSpanTheBlockWidth() {
    TextLayout t = layout("some wide enough text\n----\nx\n== T ==", Align.LEFT);
    TextLayout.RuleLine plain = t.rules().get(0);
    assertEquals(0, plain.x1(), 1e-9);
    assertEquals(t.width(), plain.x2(), 1e-9);
    // titled rule: two segments around the centred title
    assertEquals(3, t.rules().size());
    assertEquals('=', t.rules().get(1).kind());
  }

  @Test
  void wrappingBreaksAtSpacesOnly() {
    String src = "aaaa bbbb cccc dddd";
    double w4 = m.width("aaaa bbbb", f14.withSize(13));
    LayoutOptions o = LayoutOptions.of(FontSpec.of(13), Align.LEFT).withWrapWidth(w4 + 1);
    TextLayout t = TextBlockLayout.layout(CreoleParser.parseLabel(src), m, o);
    assertEquals("aaaa bbbb\ncccc dddd\n", FeatureCaseExpectationsTest.lines(t));
    assertTrue(t.width() <= w4 + 1);
    // no trailing space is kept on a wrapped line
    assertFalse(t.texts().get(0).text().endsWith(" "));
  }

  @Test
  void wrappingKeepsStylesAcrossBreaks() {
    LayoutOptions o = LayoutOptions.of(FontSpec.of(13), Align.LEFT).withWrapWidth(40);
    TextLayout t = TextBlockLayout.layout(CreoleParser.parseLabel("**aaa bbb ccc**"), m, o);
    assertEquals(3, t.texts().size());
    for (TextLayout.Text x : t.texts()) {
      assertTrue(x.style().bold());
    }
  }

  @Test
  void hostileInputDoesNotThrow() {
    String[] inputs = {
      "[[", "]]", "<", "<<<<", "&#", "~", "**", "|", "|=|", "<#>", "<size:>", "<font=>", "* ", "\\", "\\n\\n\\l",
      "[[a{", "<U+", "<b><b><b></i></b>", "x".repeat(20000), "<b>".repeat(2000), "**a** ".repeat(3000)
    };
    for (String in : inputs) {
      TextLayout t = TextBlockLayout.layout(CreoleParser.parse(in), m, LayoutOptions.of(f14, Align.LEFT).withWrapWidth(80));
      assertTrue(t.height() >= 0);
      CreoleParser.parseLabel(in);
    }
  }

  @Test
  void bulletDotSitsBesideTheFirstBaseline() {
    TextLayout t = layout("* a", Align.LEFT);
    TextLayout.Bullet d = t.bullets().get(0);
    assertEquals(5.5, d.cx(), 1e-9);
    // 4.76 above the baseline at 13 px, 0.21 less per px of size (spec creole-tables 10b; 14 px: 4.546)
    assertEquals(t.texts().get(0).baseline() - (4.758 - 0.212), d.cy(), 1e-9);
    assertEquals(12, t.texts().get(0).x(), 1e-9);
  }

  @Test
  void treeItemsAreMarkedAndSetOffByTwoPixelGaps() {
    // `|_ text` lines: evidence from notes in the corpus (2 px above the first item and below the last)
    TextLayout t = layout("x\n|_ a\n|_ b\ny", Align.LEFT);
    assertEquals(2, t.trees().size());
    TextLayout.TreeMark first = t.trees().get(0);
    TextLayout.TreeMark second = t.trees().get(1);
    double line = m.lineHeight(f14);
    assertEquals(line + 2, first.fromY(), 1e-9);
    assertEquals(first.cy(), second.fromY(), 1e-9);
    assertEquals(line, second.cy() - first.cy(), 1e-9);
    assertEquals(4 * line + 4, t.height(), 1e-9);
    assertEquals(18, t.texts().get(1).x(), 1e-9);
  }

  private TextLayout layoutAt(String src, FontSpec font, double wrapWidth) {
    return TextBlockLayout.layout(CreoleParser.parse(src), m, LayoutOptions.of(font, Align.LEFT).withWrapWidth(wrapWidth));
  }

  @Test
  void aTabEscapeAdvancesThePenAndIsNotDrawn() {
    // the stop is eight spaces of the run's font: 32.906 for the plain 13 px of a message label and 36.914 for the
    // bold 14 px of a title (spec sequence 17.9); another size or font has the stop of its own spaces
    TextLayout t = layoutAt("a\\tb", FontSpec.of(13), 0);
    assertEquals(2, t.texts().size());
    assertEquals(32.906, t.texts().get(1).x(), 0.001);
    assertEquals(36.914, layoutAt("a\\tb", FontSpec.of(14).withBold(true), 0).texts().get(1).x(), 0.001);
    assertEquals(2 * 32.906, layoutAt("a\\tb", FontSpec.of(26), 0).texts().get(1).x(), 0.002);
    assertEquals(8 * m.width(" ", FontSpec.of(18).withFamily("monospace")),
        layoutAt("a\\tb", FontSpec.of(18).withFamily("monospace"), 0).texts().get(1).x(), 0.001);
  }

  @Test
  void aTabInAWrappedLineIsFittedFromThePenNotFromTheStartOfTheWord() {
    FontSpec f = FontSpec.of(13);
    double stop = 8 * m.width(" ", f);
    // 'ab' ends before a stop, so 'c' lands on that stop: the word is as wide as the jump, not as the sum of its glyphs
    double pen = m.width("xxxx ", f) + m.width("ab", f);
    double end = (Math.floor(pen / stop) + 1) * stop + m.width("c", f);
    long lines = layoutAt("xxxx ab\\tc", f, end + 0.5).texts().stream().map(TextLayout.Text::baseline).distinct().count();
    assertEquals(1, lines);
    TextLayout wrapped = layoutAt("xxxx ab\\tc", f, end - 0.5);
    assertEquals(2, wrapped.texts().stream().map(TextLayout.Text::baseline).distinct().count(), wrapped.texts().toString());
  }

  @Test
  void aLinkOverSeveralLinesKeepsItsTargetOnEveryLine() {
    RichText rt = CreoleParser.parse("[[u.html one\\ntwo]] after");
    assertEquals(2, rt.blocks().size());
    RichText.Line l1 = (RichText.Line) rt.blocks().get(0);
    RichText.Line l2 = (RichText.Line) rt.blocks().get(1);
    assertEquals("u.html", l1.runs().get(0).style().link().url());
    assertEquals("u.html", l2.runs().get(0).style().link().url());
    assertEquals("two", l2.runs().get(0).text());
    assertEquals(null, l2.runs().get(1).style().link());
  }

  @Test
  void linesOfALinkStartAtTheLeftEdgeEvenInACentredBlock() {
    TextLayout t = layout("[[u wide line\\nx]]", Align.CENTER);
    assertEquals(0, t.texts().get(1).x(), 1e-9);
  }

  @Test
  void monospaceRunsSitOnTheBottomEdgeOfALine() {
    TextLayout t = layout("a\"\"b\"\"", Align.LEFT);
    TextLayout.Text a = t.texts().get(0);
    TextLayout.Text b = t.texts().get(1);
    FontSpec mono = FontSpec.of(14).withFamily("monospace");
    // the plain run keeps its own baseline; the monospace run is lifted by the difference of the descents
    assertEquals(a.baseline() + (m.lineHeight(f14) - m.ascent(f14)) - (m.lineHeight(mono) - m.ascent(mono)),
        b.baseline(), 1e-9);
  }

  // ---- word by word under a wrap width (decision 1342; review round 4)

  private TextLayout wordByWord(String src) {
    return WrapContext.with(1000, () -> TextBlockLayout.layout(CreoleParser.parse(src), m,
        LayoutOptions.of(f14, Align.LEFT)));
  }

  private static List<String> texts(TextLayout t) {
    return t.texts().stream().map(TextLayout.Text::text).toList();
  }

  @Test
  void wordByWordSplitsWordsAndSingleBlanksAndKeepsTheirWidthsAndPositions() {
    TextLayout plain = layout("alpha beta", Align.LEFT);
    TextLayout words = wordByWord("alpha beta");
    assertEquals(List.of("alpha", " ", "beta"), texts(words));
    assertEquals(plain.width(), words.width(), 1e-9);
    double x = 0;
    for (TextLayout.Text t : words.texts()) {
      assertEquals(x, t.x(), 1e-6);
      assertEquals(plain.texts().get(0).baseline(), t.baseline(), 1e-9);
      x += t.width();
    }
    assertEquals(plain.texts().get(0).width(), x, 1e-6);
  }

  @Test
  void wordByWordRenumbersRulesAndGridLinesByTheTextsDrawnBeforeThem() {
    TextLayout t = wordByWord("alpha beta\n----\ngamma delta\n|= h1 | h2 x |\n| c1 | c2 y |\nlast");
    List<String> ts = texts(t);
    // the rule comes after the first line: "alpha", " ", "beta"
    assertEquals(1, t.rules().size());
    assertEquals(3, t.rules().get(0).before());
    assertEquals("gamma", ts.get(t.rules().get(0).before()));
    // the table's grid lines come after its cells and before the last line
    int last = ts.indexOf("last");
    assertTrue(last > 0);
    assertFalse(t.grid().isEmpty());
    for (TextLayout.GridLine g : t.grid()) {
      assertEquals(last, g.before());
    }
    // a table cell's words are split too, and the same text without a wrap width stays as it was
    assertTrue(ts.contains("h1") && ts.contains("c2") && ts.contains("y"));
    TextLayout plain = layout("alpha beta\n----\ngamma delta\n|= h1 | h2 x |\n| c1 | c2 y |\nlast", Align.LEFT);
    assertEquals(1, plain.rules().get(0).before());
    assertEquals(plain.texts().size(), plain.grid().get(0).before() + 1);
  }

  @Test
  void wordByWordKeepsAStereotypeLineWholeAndLeavesTextWithoutBlanksAlone() {
    TextLayout t = wordByWord("\u00ABlong label stereotype\u00BB\nsingle");
    assertEquals(List.of("\u00ABlong label stereotype\u00BB", "single"), texts(t));
  }

  @Test
  void aLongLineOfManyWordsIsMeasuredInLinearTime() {
    String line = "ab cd ".repeat(20_000);
    long t0 = System.nanoTime();
    TextLayout t = WrapContext.with(1e9, () -> TextBlockLayout.layout(CreoleParser.parse(line), m,
        LayoutOptions.of(f14, Align.LEFT)));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(ms < 10_000, "took " + ms + " ms");
    assertEquals(40_000 - 0, t.texts().stream().filter(x -> !x.text().equals(" ")).count());
  }

  // ---- linked lines

  @Test
  void aLinkedContinuationWiderThanItsFirstLineStaysInsideTheBlock() {
    String wide = "M".repeat(28);
    TextLayout t = layout("[[http://a X]]\n[[http://a " + wide + "]]\nplain", Align.CENTER);
    for (TextLayout.Text x : t.texts()) {
      assertTrue(x.x() >= -1e-6 && x.x() + x.width() <= t.width() + 1e-6,
          x.text() + " at " + x.x() + " + " + x.width() + " in " + t.width());
    }
  }

  // ---- CreoleParser.closeTags

  @Test
  void closeTagsEndsTheStylesALineLeavesOpen() {
    assertEquals("a <b>b</b>", CreoleParser.closeTags("a <b>b</b>"));
    assertEquals("a <b>b</b>", CreoleParser.closeTags("a <b>b"));
    assertEquals("<b><i>x</i></b>", CreoleParser.closeTags("<b><i>x"));
    assertEquals("<color:red>x</color>", CreoleParser.closeTags("<color:red>x"));
    // a closing tag that does not match the innermost open one closes nothing
    assertEquals("<b><i>x</b></i></b>", CreoleParser.closeTags("<b><i>x</b>"));
    assertEquals("no tags", CreoleParser.closeTags("no tags"));
    assertEquals("</b>stray", CreoleParser.closeTags("</b>stray"));
  }
}
