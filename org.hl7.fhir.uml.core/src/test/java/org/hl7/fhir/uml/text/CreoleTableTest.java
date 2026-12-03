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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The Creole table rules of docs/spec/creole-tables.md (TXT-08-legend-table-*). */
class CreoleTableTest {

  private static String text(List<Run> runs) {
    StringBuilder sb = new StringBuilder();
    for (Run r : runs) {
      sb.append(r.text());
    }
    return sb.toString();
  }

  private static RichText.Table table(String src) {
    return (RichText.Table) CreoleParser.parse(src).blocks().get(0);
  }

  @Test
  void aRealLineBreakEndsTheRowAndNoClosingBarMakesPlainText() {
    RichText rt = CreoleParser.parse("| a | b\nc |");
    assertEquals(2, rt.blocks().size());
    assertTrue(rt.blocks().get(0) instanceof RichText.Line);
    assertTrue(rt.blocks().get(1) instanceof RichText.Line);
  }

  @Test
  void anEmptyCellIsDroppedAndABlankCellIsKept() {
    RichText.Row row = table("| a || b |  |").rows().get(0);
    assertEquals(3, row.cells().size());
    assertEquals(" a ", text(row.cells().get(0).runs()));
    assertEquals("  ", text(row.cells().get(2).runs()));
  }

  @Test
  void aColourOnlyCellCountsAsOneBlank() {
    RichText.Cell c = table("|<#red>|").rows().get(0).cells().get(0);
    assertEquals(" ", text(c.runs()));
    assertNotNull(c.background());
  }

  @Test
  void aCellColourTagWorksOnACellWithSeveralLines() {
    RichText.Cell c = table("| <#red>a\\nb |").rows().get(0).cells().get(0);
    assertNotNull(c.background());
    assertEquals("a", text(c.runs()));
    assertEquals("b ", text(c.more().get(0)));
  }

  @Test
  void anEmptyContinuationLineHoldsOneBlank() {
    RichText.Cell c = table("| a\\n|").rows().get(0).cells().get(0);
    assertEquals(" ", text(c.more().get(0)));
  }

  @Test
  void onlyExactlyFourDashesAreARule() {
    assertTrue(CreoleParser.parse("----").blocks().get(0) instanceof RichText.Rule);
    assertTrue(CreoleParser.parse("====").blocks().get(0) instanceof RichText.Rule);
    for (String s : List.of("--", "---", "-----", "---------")) {
      assertFalse(CreoleParser.parse(s).blocks().get(0) instanceof RichText.Rule, s);
    }
  }

  @Test
  void fiveDashesAreAStruckDash() {
    RichText.Line l = (RichText.Line) CreoleParser.parse("-----").blocks().get(0);
    assertEquals("-", text(l.runs()));
    assertTrue(l.runs().get(0).style().strike());
  }

  @Test
  void nineDashesAreAStruckDashAndFourPlainOnes() {
    RichText.Line l = (RichText.Line) CreoleParser.parse("---------").blocks().get(0);
    assertEquals(2, l.runs().size());
    assertEquals("-", l.runs().get(0).text());
    assertTrue(l.runs().get(0).style().strike());
    assertEquals("----", l.runs().get(1).text());
    assertFalse(l.runs().get(1).style().strike());
  }

  @Test
  void backColourNeedsANameOrSixHexDigits() {
    assertNotNull(CreoleParser.parseInline("<back:yellow>x</back>").get(0).style().background());
    assertNotNull(CreoleParser.parseInline("<back:#ffff00>x</back>").get(0).style().background());
    for (String s : List.of("<back:#GhostWhite>x</back>", "<back:#ff0>x</back>", "<back:#Orange>x</back>")) {
      List<Run> runs = CreoleParser.parseInline(s);
      assertEquals(s, text(runs));
      assertNull(runs.get(0).style().background(), s);
    }
  }

  @Test
  void mediumPurpleIsTheOraclesColour() {
    assertEquals("#9370D8", org.hl7.fhir.uml.style.Color.parse("MediumPurple").orElseThrow().toSvg());
  }
}
