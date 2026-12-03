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
import org.hl7.fhir.uml.draw.PathData;
import org.junit.jupiter.api.Test;

/** Open Iconic icons in text: the bundled set, the token syntax and the line geometry (spec/openiconic.md). */
class OpenIconicTest {

  private final TextMeasurer m = new JdkTextMeasurer();

  private TextLayout layout(String src, double size) {
    return TextBlockLayout.layout(CreoleParser.parse(src), m, LayoutOptions.of(FontSpec.of(size), Align.LEFT));
  }

  private static String dump(PathData p) {
    StringBuilder sb = new StringBuilder();
    for (PathData.Command c : p.commands()) {
      if (sb.length() > 0) {
        sb.append(' ');
      }
      sb.append(c.letter());
      for (int i = 0; i < c.args().length; i++) {
        double v = Math.round(c.args()[i] * 1000) / 1000.0;
        sb.append(i == 0 ? "" : ",").append(v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v));
      }
    }
    return sb.toString();
  }

  @Test
  void bundleHoldsAllUpstreamIcons() {
    assertEquals(223, OpenIconic.count());
    assertTrue(OpenIconic.has("plus"));
    assertTrue(OpenIconic.has("link-intact"));
    assertFalse(OpenIconic.has("Plus"));
    assertNull(OpenIconic.path("nosuch", 1, 0, 0));
  }

  @Test
  void plusIsTheScaledUpstreamPath() {
    // upstream plus: M3 0v3h-3v2h3v3h2v-3h3v-2h-3v-3h-2z; scale 2 at (10, 20), z emits nothing
    assertEquals("M16,20 L16,26 L10,26 L10,30 L16,30 L16,36 L20,36 L20,30 L26,30 L26,26 L20,26 L20,20 L16,20",
        dump(OpenIconic.path("plus", 2, 10, 20)));
  }

  @Test
  void smoothCubicWithoutPredecessorUsesItsSecondControlPointTwice() {
    // beaker/timer/link-intact: the first control point is the second one of the same segment
    PathData p = OpenIconic.path("link-intact", 1, 0, 0);
    boolean found = false;
    for (PathData.Command c : p.commands()) {
      if (c.letter() == 'C' && c.args()[0] == c.args()[2] && c.args()[1] == c.args()[3]) {
        found = true;
      }
    }
    assertTrue(found);
  }

  @Test
  void closingEmitsNothingAndTheNegativeTranslateIsAlreadyGone() {
    assertFalse(dump(OpenIconic.path("clock", 1, 0, 0)).contains("Z"));
    assertTrue(dump(OpenIconic.path("euro", 1, 0, 0)).startsWith("M6,0 C"));
  }

  @Test
  void tokenForms() {
    assertEquals(1, CreoleParser.parseLabel("<&plus>").blocks().size());
    for (String ok : List.of("<&plus*2>", "<&plus*2.0>", "<&plus*.5>", "<&plus*2.>", "<&plus*0.5>", "<&plus*10>",
        "<&plus*0>")) {
      List<Run> runs = ((RichText.Line) CreoleParser.parseLabel(ok).blocks().get(0)).runs();
      assertEquals(1, runs.size(), ok);
      assertNotNull(runs.get(0).style().icon(), ok);
    }
    for (String bad : List.of("<& plus>", "<&plus >", "<&>", "<&plus*>", "<&plus*abc>", "<&plus*-1>", "<&plus*+2>",
        "<&plus*1e1>", "<&plus*2*3>")) {
      assertEquals(bad, CreoleParser.parseLabel(bad).plainText(), bad);
    }
  }

  @Test
  void unknownNamesAreDroppedAndTheSpacesStay() {
    assertEquals("a  b", CreoleParser.parseLabel("a <&nosuch> b").plainText());
    assertEquals("", CreoleParser.parseLabel("<&PLUS>").plainText());
    assertEquals(" after", CreoleParser.parseLabel("<&Plus> after").plainText());
  }

  @Test
  void tildeAndBackslashDoNotEscapeAnIcon() {
    assertNotNull(((RichText.Line) CreoleParser.parseLabel("~<&plus>").blocks().get(0)).runs().get(0).style().icon());
    List<Run> runs = ((RichText.Line) CreoleParser.parseLabel("\\<&plus>").blocks().get(0)).runs();
    assertEquals("\\", runs.get(0).text());
    assertNotNull(runs.get(1).style().icon());
  }

  @Test
  void adjacentIdenticalIconsStayTwoRuns() {
    assertEquals(2, ((RichText.Line) CreoleParser.parseLabel("<&plus><&plus>").blocks().get(0)).runs().size());
  }

  @Test
  void iconAdvancesItsBoxPlusTwoAndSitsBeforeItsText() {
    // 14 px: the box is 9.333 wide, the pen moves 11.333; a plain line is 16.488 high with the icon 3.5 above the bottom
    TextLayout t = layout("<&plus> after", 14);
    TextLayout.Text icon = t.texts().get(0);
    assertEquals(1, icon.x(), 1e-9);
    assertEquals(9.333, icon.width(), 0.001);
    assertEquals(16.488 - 3.5 - 9.333, icon.iconTop(), 0.001);
    assertEquals(16.488, t.height(), 0.001);
    assertEquals(11.333, t.texts().get(1).x(), 0.001);
  }

  @Test
  void aLargeMultiplierGrowsTheLine() {
    // m = 2 at 14 px: 18.667 + 7 = 25.667 > 16.488, the icon's top is the line top
    TextLayout t = layout("<&plus*2> big", 14);
    assertEquals(25.667, t.height(), 0.001);
    assertEquals(0, t.texts().get(0).iconTop(), 0.001);
    assertEquals(25.667 - 2.953, t.texts().get(1).baseline(), 0.001);
  }

  @Test
  void anIconOnlyLineIsAsHighAsTheIconWithItsTopAtTheLineTop() {
    TextLayout t = layout("<&plus>", 14);
    assertEquals(9.333, t.height(), 0.001);
    assertEquals(0, t.texts().get(0).iconTop(), 1e-9);
    assertEquals(2 + 9.333, t.width(), 0.001);
    // spaces count as text
    TextLayout s = layout("<&plus> ", 14);
    assertEquals(16.488, s.height(), 0.001);
  }

  @Test
  void aFractionalMultiplierSitsBelowTheBaseline() {
    // m = 0.5: the icon's bottom is 1.75 above the line's bottom
    TextLayout t = layout("a<&plus*0.5>", 14);
    TextLayout.Text icon = t.texts().get(1);
    assertEquals(16.488 - 1.75 - 4.667, icon.iconTop(), 0.001);
  }

  @Test
  void iconTakesTheFontSizeOfItsRun() {
    TextLayout t = layout("<size:28><&plus> big</size>", 14);
    assertEquals(18.667, t.texts().get(0).width(), 0.001);
    assertEquals(1 + 18.667 + 1 + 8.86 + 43.176, t.width(), 0.05);
  }

  @Test
  void aHugeMultiplierAndFontSizeStayFinite() {
    // untrusted input: the multiplier is clamped and the geometry still has finite numbers
    TextLayout t = layout("<size:1000><&plus*99999999999></size>", 14);
    assertTrue(Double.isFinite(t.width()) && Double.isFinite(t.height()));
    assertTrue(t.texts().get(0).isIcon());
  }

  @Test
  void theNoticesShipAsAJarResource() throws java.io.IOException {
    try (java.io.InputStream in = OpenIconic.class.getResourceAsStream("/META-INF/THIRD-PARTY-NOTICES.md")) {
      assertNotNull(in);
      assertTrue(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("Open Iconic"));
    }
  }

  @Test
  void anIconInsideALinkKeepsItsLink() {
    TextLayout t = layout("[[http://example.com <&plus> link]]", 14);
    assertTrue(t.texts().get(0).isIcon());
    assertEquals("http://example.com", t.texts().get(0).style().link().url());
  }
}
