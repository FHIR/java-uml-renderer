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
package org.hl7.fhir.uml.svg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.ArrowHeads;
import org.hl7.fhir.uml.draw.Decoration;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.junit.jupiter.api.Test;

class SvgWriterTest {

  @Test
  void paintAcceptsOnlySafeColours() {
    assertEquals("#F00", Paint.of("#f00").text());
    assertEquals("#FA0", Paint.of("#FFAA00").text());
    assertEquals("#123456", Paint.of("#123456").text());
    assertTrue(Paint.of("none").isNone());
    for (String bad : new String[] {"red", "#ggg", "#12345", "url(#x)", "#fff;stroke:red", "", null,
        "#fff\" onload=\"x", "rgb(1,2,3)", "#12345678"}) {
      assertThrows(IllegalArgumentException.class, () -> Paint.of(bad), String.valueOf(bad));
      assertEquals(Paint.BLACK, Paint.orElse(bad, Paint.BLACK));
    }
  }

  @Test
  void canvasSizeIsRepairedNotTrusted() {
    for (double bad : new double[] {0, -5, Double.NaN, Double.POSITIVE_INFINITY}) {
      SvgDocument d = SvgWriter.write(new DisplayList(null, bad, 10, null, List.of()));
      assertTrue(d.text().contains("width=\"1px\""), d.text());
      assertEquals(1, d.warnings().size());
    }
  }

  @Test
  void dangerousConstructsAreNeverWritten() {
    List<Element> e = new ArrayList<>();
    e.add(new Anchor("javascript:alert(1)", "t", "_blank", List.of(
        TextRun.of(0, 0, "<script>", 10, Paint.BLACK, 1))));
    e.add(Rect.of(0, 0, 1, 1, Paint.BLACK, Stroke.of(Paint.BLACK, 1)));
    String svg = SvgWriter.write(new DisplayList("X", 10, 10, Paint.WHITE, e)).text().toLowerCase();
    for (String s : new String[] {"<script", "foreignobject", "javascript:", "onload", "onclick",
        "<!doctype", "<?xml", "<!--", "<image", "<use", "<style"}) {
      assertFalse(svg.contains(s), s);
    }
    // the only external-looking strings are the two namespace declarations
    int count = svg.split("https?://", -1).length - 1;
    assertEquals(2, count);
  }

  @Test
  void deepNestingIsCutOff() {
    Element inner = Rect.of(0, 0, 1, 1, Paint.BLACK, null);
    for (int i = 0; i < 500; i++) {
      inner = Group.of(Markers.none(), inner);
    }
    SvgDocument d = SvgWriter.write(new DisplayList(null, 10, 10, null, List.of(inner)));
    assertEquals(1, d.warnings().size());
    assertFalse(d.text().contains("<rect"));
  }

  @Test
  void arrowHeadMatchesTheMeasuredGeometry() {
    Polygon p = ArrowHeads.filled(94.313, 70.799, 0, Paint.of("#181818"), 1);
    String svg = SvgWriter.write(new DisplayList(null, 200, 200, null, List.of(p))).text();
    assertTrue(svg.contains("points=\"84.313,66.799,94.313,70.799,84.313,74.799,88.313,70.799\""), svg);
    Polygon down = ArrowHeads.filled(10, 10, Math.PI / 2, Paint.BLACK, 1);
    assertEquals(10 + 4, down.points().get(0).x(), 1e-9);
    assertEquals(0, down.points().get(0).y(), 1e-9);
  }

  @Test
  void targetAndFontFamilyAreRestricted() {
    TextRun t = new TextRun(0, 0, "x", "a'b\"c<d>e;f", 10, Paint.BLACK, false, false,
        org.hl7.fhir.uml.draw.Decoration.NONE, 1);
    Anchor a = new Anchor("x.html", null, "_top\" onclick=\"x", List.of(t));
    String svg = SvgWriter.write(new DisplayList(null, 10, 10, null, List.of(a))).text();
    assertTrue(svg.contains("target=\"_toponclickx\""), svg);
    assertTrue(svg.contains("font-family=\"abcdef\""), svg);
  }

  @Test
  void aTextOfSpacesOnlyIsWrittenAsNoBreakSpacesAndAFamilyWithASpaceIsQuoted() {
    TextRun blank = new TextRun(1, 2, "   ", "Noto Sans", 12, Paint.BLACK, false, false, Decoration.NONE, 13.3);
    String s = SvgWriter.write(new DisplayList(null, 100, 100, null, List.of(blank))).text();
    assertTrue(s.contains(">\u00A0\u00A0\u00A0</text>"), s);
    assertTrue(s.contains("font-family=\"'Noto Sans'\""), s);
  }

  @Test
  void rawAttributeValuesAreCheckedAgainstTheirAlphabet() {
    // decision 1443: a raw value that could leave the attribute or start markup stops the drawing
    for (String ok : new String[] {"", "0 0 10 20.5", "url(#flow-g1)", "#FFAA00", "width:10px;height:5px;",
        "'DejaVu Sans',sans-serif", "M 1,2 L -3.5e-4,4 Z", "onRequest", "100%"}) {
      assertEquals(ok, SvgWriter.safeRaw(ok));
    }
    for (String bad : new String[] {"a\"b", "<x", "a>b", "a&b", "a\nb", "a\u0000b", "\u00e9", "a=b", "a`b",
        "a\\b"}) {
      assertThrows(IllegalStateException.class, () -> SvgWriter.safeRaw(bad), bad);
    }
  }
}

