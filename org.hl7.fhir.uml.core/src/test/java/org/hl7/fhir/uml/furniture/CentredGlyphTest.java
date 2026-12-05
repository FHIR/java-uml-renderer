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
package org.hl7.fhir.uml.furniture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.GlyphOutline;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.junit.jupiter.api.Test;

/** {@link TextDrawing#centredGlyph}: the one dispatch between the bundled and the JDK outlines (font-metrics.md 4). */
class CentredGlyphTest {

  private static final BuiltInTextMeasurer B = BuiltInTextMeasurer.instance();
  private static final Paint RED = Paint.of("#F00");

  @Test
  void builtInDrawsBundledOutlinesWithTheGivenPaints() {
    Stroke none = Stroke.of(Paint.NONE, 0);
    List<Element> e = TextDrawing.centredGlyph("A", false, 14f, 30, 20, B, RED, none);
    assertEquals(1, e.size());
    PathShape p = (PathShape) e.get(0);
    assertSame(RED, p.fill());
    assertSame(none, p.stroke());
    assertEquals(B.outline("A", false, 14, 30, 20).commands().size(), p.data().commands().size());
    assertEquals(List.of(), TextDrawing.centredGlyph(" ", true, 17f, 0, 0, B, RED, null));
    assertEquals(List.of(), TextDrawing.centredGlyph("", true, 17f, 0, 0, B, RED, null));
  }

  @Test
  void builtInFallsBackToCentredTextForOtherNames() {
    for (String s : new String[] {"é", "中", "x".repeat(65), "á"}) {
      List<Element> e = TextDrawing.centredGlyph(s, true, 17f, 40, 50, B, RED, null);
      assertEquals(1, e.size(), s);
      TextRun t = (TextRun) e.get(0);
      FontSpec font = new FontSpec(FontSpec.DEFAULT_FAMILY, 17, true, false);
      double w = B.width(s, font);
      assertEquals(40 - w / 2, t.x(), 1e-9);
      assertEquals(50 + (B.ascent(font) - B.descent(font)) / 2, t.y(), 1e-9);
      assertEquals(s, t.text());
      assertEquals(w, t.textLength(), 1e-9);
      assertTrue(t.bold());
      assertSame(RED, t.fill());
      assertEquals(null, t.fontFamily());
    }
  }

  @Test
  void builtInWidthCoversTheTextRunOrTheOutline() {
    FontSpec font = new FontSpec(FontSpec.DEFAULT_FAMILY, 14, false, false);
    assertEquals(B.width("中文", font), TextDrawing.centredGlyphWidth("中文", false, 14f, B), 0);
    TextRun t = (TextRun) TextDrawing.centredGlyph("中文", false, 14f, 0, 0, B, RED, null).get(0);
    assertEquals(t.textLength(), TextDrawing.centredGlyphWidth("中文", false, 14f, B), 0);
    assertEquals(0, TextDrawing.centredGlyphWidth("中文", false, 14f, new JdkTextMeasurer()), "JDK outline");
    assertEquals(0, TextDrawing.centredGlyphWidth("AB", false, 14f, new JdkTextMeasurer()), "JDK outline");
    assertEquals(0, TextDrawing.centredGlyphWidth("   ", false, 14f, B), "nothing drawn");
    // decision 1412: an outlined name reports its glyph box, which holds every point of the path centred on cx
    for (String s : new String[] {"A", "AB", "Continue here", "WWWWWWWW", "j", " x ", "x".repeat(64)}) {
      for (boolean bold : new boolean[] {false, true}) {
        double w = TextDrawing.centredGlyphWidth(s, bold, 14f, B);
        assertEquals(B.outlineWidth(s, bold, 14), w, 0, s);
        PathShape p = (PathShape) TextDrawing.centredGlyph(s, bold, 14f, 100, 50, B, RED, null).get(0);
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        for (PathData.Command c : p.data().commands()) {
          double[] a = c.args();
          for (int i = 0; i + 1 < a.length; i += 2) {
            lo = Math.min(lo, a[i]);
            hi = Math.max(hi, a[i]);
          }
        }
        assertEquals(100 - w / 2, lo, 0.0006, s + ": left edge");
        assertEquals(100 + w / 2, hi, 0.0006, s + ": right edge");
      }
    }
  }

  @Test
  void otherMeasurersKeepTheJdkOutline() {
    PathData jdk = GlyphOutline.at("C", true, 17f, 10, 10);
    List<Element> e = TextDrawing.centredGlyph("C", true, 17f, 10, 10, new JdkTextMeasurer(), RED, null);
    if (jdk == null) {
      assertEquals(List.of(), e);
      return;
    }
    PathShape p = (PathShape) e.get(0);
    assertEquals(null, p.stroke());
    assertEquals(jdk.commands().size(), p.data().commands().size());
    for (int i = 0; i < jdk.commands().size(); i++) {
      assertEquals(jdk.commands().get(i).letter(), p.data().commands().get(i).letter());
      assertArrayEquals(jdk.commands().get(i).args(), p.data().commands().get(i).args());
    }
  }
}
