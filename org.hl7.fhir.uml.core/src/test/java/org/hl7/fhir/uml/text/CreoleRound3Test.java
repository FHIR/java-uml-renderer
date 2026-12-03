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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Creole readings found in the corpus (decision 0090). */
class CreoleRound3Test {

  private static String text(List<Run> runs) {
    StringBuilder sb = new StringBuilder();
    for (Run r : runs) {
      sb.append(r.text());
    }
    return sb.toString();
  }

  @Test
  void aStarWithNoSpaceIsABullet() {
    RichText rt = CreoleParser.parse("*Local procedure\n*Study proceeds");
    assertEquals(2, rt.blocks().size());
    RichText.ListItem li = (RichText.ListItem) rt.blocks().get(0);
    assertEquals("Local procedure", text(li.runs()));
    assertEquals(1, li.level());
  }

  @Test
  void doubledStarsAtTheStartStayBold() {
    RichText rt = CreoleParser.parse("**bold** text");
    RichText.Line l = (RichText.Line) rt.blocks().get(0);
    assertTrue(l.runs().get(0).style().bold());
  }

  @Test
  void aBlankBeforeDoubledStarsMakesThemBoldMarkersNotANestedBullet() {
    RichText rt = CreoleParser.parse(" **  System  **");
    assertTrue(rt.blocks().get(0) instanceof RichText.Line, rt.blocks().toString());
    RichText.Line l = (RichText.Line) rt.blocks().get(0);
    assertTrue(l.runs().stream().anyMatch(r -> r.text().contains("System") && r.style().bold()));
  }

  @Test
  void aNestedBulletWithoutABlankIsStillAList() {
    RichText rt = CreoleParser.parse("** Pharmacy **");
    assertTrue(rt.blocks().get(0) instanceof RichText.ListItem);
  }

  @Test
  void aLinkCannotHoldAnotherOpener() {
    RichText rt = CreoleParser.parse("a [[http://x.example/p.pdf] one two] [[http://y.example/q.pdf]]z");
    RichText.Line l = (RichText.Line) rt.blocks().get(0);
    long links = l.runs().stream().filter(r -> r.style().link() != null).count();
    assertEquals(1, links, l.runs().toString());
    assertTrue(text(l.runs()).startsWith("a [[http:"), text(l.runs()));
  }

  @Test
  void aTableCellBrokenWithBackslashNKeepsItsLines() {
    RichText rt = CreoleParser.parse("| a | b\\n c\\nd|\n| e | f |");
    RichText.Table t = (RichText.Table) rt.blocks().get(0);
    assertEquals(2, t.rows().size());
    RichText.Cell cell = t.rows().get(0).cells().get(1);
    assertEquals(" b", text(cell.runs())); // the cell keeps its blanks (spec/creole-tables.md 2)
    assertEquals(2, cell.more().size());
    assertEquals("d", text(cell.more().get(1)));
  }

  @Test
  void aTableRowWithoutAClosingBarIsNotJoinedToPlainLines() {
    RichText rt = CreoleParser.parse("| a | b\nplain");
    assertEquals(2, rt.blocks().size());
  }

  @Test
  void aMultiLineCellMakesTheRowTaller() {
    TextMeasurer m = new JdkTextMeasurer();
    FontSpec f = FontSpec.of(13);
    TextLayout one = TextBlockLayout.layout(CreoleParser.parse("| a | b |"), m, LayoutOptions.of(f, Align.LEFT));
    TextLayout three = TextBlockLayout.layout(CreoleParser.parse("| a | b\\nc\\nd |"), m,
        LayoutOptions.of(f, Align.LEFT));
    assertTrue(three.height() > one.height() + 20, one.height() + " " + three.height());
  }
}
