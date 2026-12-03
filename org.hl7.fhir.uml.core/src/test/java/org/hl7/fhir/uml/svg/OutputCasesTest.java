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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.ArrowHeads;
import org.hl7.fhir.uml.draw.Decoration;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.junit.jupiter.api.Test;

/**
 * Cases OUT-01..06, SEC-03, SEC-04 from {@code testdata/features/output}. The expectations are
 * hand-written; the display lists are built here because the parser and layout do not exist yet.
 */
class OutputCasesTest {

  private static final Paint LINE = Paint.of("#181818");
  private static final Paint WHITE = Paint.of("#FFFFFF");

  private static Path caseDir(String name) {
    for (String base : new String[] {"../testdata/features/output", "testdata/features/output"}) {
      Path p = Path.of(base, name);
      if (Files.isDirectory(p)) {
        return p;
      }
    }
    throw new AssertionError("case folder not found: " + name);
  }

  private static String expected(String name, String file) throws IOException {
    return Files.readString(caseDir(name).resolve("expected").resolve(file), StandardCharsets.UTF_8);
  }

  private static Stroke s05() {
    return Stroke.of(LINE, 0.5);
  }

  private static Rect box(double x, double y, double w, double h, String fill) {
    return Rect.rounded(x, y, w, h, 2.5, 2.5, Paint.of(fill), s05());
  }

  @Test
  void out01Utf8NoMetadata() throws IOException {
    DisplayList dl = new DisplayList("SEQUENCE", 100, 40, WHITE,
        List.of(TextRun.of(10, 20, "Zoë 漢字", 14, Paint.BLACK, 60.5)));
    SvgDocument doc = SvgWriter.write(dl);
    assertEquals(expected("OUT-01-svg11-utf8", "a.svg"), doc.text());
    assertTrue(doc.text().startsWith("<svg "));
    assertFalse(doc.text().contains("<?"));
    assertFalse(doc.text().contains("<!"));
    byte[] bytes = doc.bytes();
    assertEquals(doc.text(), new String(bytes, StandardCharsets.UTF_8));
    assertTrue(doc.text().contains("Zoë 漢字"), "not written as entities");
    assertTrue(doc.warnings().isEmpty());
  }

  private static DisplayList entityImage() {
    Group g = Group.of(
        Markers.of("entity").qualifiedName("Model.Patient").id("ent0001").sourceLine(3),
        box(10, 10, 50, 30, "#F1F1F1"));
    return new DisplayList("CLASS", 80, 60, WHITE, List.of(g));
  }

  @Test
  void out02UniqueIdsPerImage() throws IOException {
    String name = "OUT-02-inline-safe-ids";
    String a = SvgWriter.write(entityImage(), SvgOptions.defaults().withIdPrefix("a-")).text();
    String b = SvgWriter.write(entityImage(), SvgOptions.defaults().withIdPrefix("b-")).text();
    assertEquals(expected(name, "a.svg"), a);
    assertEquals(expected(name, "b.svg"), b);
    Set<String> idsA = ids(a);
    Set<String> idsB = ids(b);
    assertFalse(idsA.isEmpty());
    idsA.retainAll(idsB);
    assertTrue(idsA.isEmpty(), "images share ids: " + idsA);
    assertFalse(a.contains("<!DOCTYPE"));
  }

  private static Set<String> ids(String svg) {
    Set<String> out = new HashSet<>();
    Matcher m = Pattern.compile(" id=\"([^\"]*)\"").matcher(svg);
    while (m.find()) {
      out.add(m.group(1));
    }
    return out;
  }

  @Test
  void out03Links() throws IOException {
    Paint blue = Paint.of("#00F");
    Anchor patient = new Anchor("Patient.html", "Patient resource", "_top", List.of(
        Rect.rounded(10, 10, 59.5, 30.488, 2.5, 2.5, Paint.of("#E2E2F0"), s05()),
        new TextRun(17, 30.535, "Patient", null, 14, blue, false, false, Decoration.UNDERLINE, 45.5)));
    Anchor spec = new Anchor("https://example.org/spec", null, null, List.of(
        new TextRun(17, 60, "spec", null, 13, blue, false, false, Decoration.UNDERLINE, 28)));
    DisplayList dl = new DisplayList("SEQUENCE", 200, 80, WHITE, List.of(patient, spec));
    assertEquals(expected("OUT-03-links", "a.svg"), SvgWriter.write(dl).text());
  }

  @Test
  void out04TextRuns() throws IOException {
    List<Element> e = new ArrayList<>();
    e.add(TextRun.of(10, 20, "Alice", 14, Paint.BLACK, 32.724));
    e.add(TextRun.of(10, 40, "A", 13, Paint.BLACK, 9));
    e.add(new TextRun(10, 60, "Bold", null, 13, Paint.BLACK, true, false, Decoration.NONE, 30.5));
    e.add(new TextRun(10, 80, "italic", null, 12, Paint.BLACK, false, true, Decoration.NONE, 48.832));
    e.add(new TextRun(10, 100, "strike", null, 13, Paint.of("#f00"), false, false,
        Decoration.LINE_THROUGH, 40));
    e.add(new TextRun(10, 120, "wavy", null, 13, Paint.BLACK, false, false,
        Decoration.WAVY_UNDERLINE, 39.5));
    e.add(new TextRun(100, 120, "x y", "monospace", 13, Paint.BLACK, false, false, Decoration.NONE,
        23.481));
    e.add(new TextRun(150, 120, "no length", null, 13, Paint.BLACK, true, true, Decoration.NONE,
        Double.NaN));
    DisplayList dl = new DisplayList("SEQUENCE", 300, 140, WHITE, e);
    assertEquals(expected("OUT-04-text-runs", "a.svg"), SvgWriter.write(dl).text());
  }

  @Test
  void out04MeasuredLengthComesFromTheMeasurer() {
    TextRun r = TextRun.measured(1, 2, "abcd", null, 10, Paint.BLACK, false, false, Decoration.NONE,
        (text, family, size, bold, italic) -> text.length() * size / 2);
    assertEquals(20, r.textLength());
  }

  @Test
  void out05RootSizing() throws IOException {
    String name = "OUT-05-root-sizing";
    List<Element> body = List.of(box(6, 6, 50, 48, "#F1F1F1"));
    DisplayList dl = new DisplayList("CLASS", 118, 131, WHITE, body);
    assertEquals(expected(name, "fixed.svg"), SvgWriter.write(dl).text());
    SvgOptions responsive = SvgOptions.defaults().withFixedDimensions(false);
    DisplayList noBg = new DisplayList("CLASS", 118, 131, null, body);
    assertEquals(expected(name, "responsive.svg"), SvgWriter.write(noBg, responsive).text());
    assertEquals(expected(name, "responsive-bg.svg"), SvgWriter.write(dl, responsive).text());
    DisplayList frac = new DisplayList(null, 118.5, 131.25, null, List.of());
    assertEquals(expected(name, "fractional.svg"), SvgWriter.write(frac).text());
  }

  private static DisplayList stableList(java.util.Collection<Element> into) {
    into.add(new Line(1.0, 0.1 + 0.2, -0.0004, 1234.56789, Stroke.dashed(LINE, 1, 2, 2)));
    into.add(new Ellipse(2.0004, 2.0006, 4, 4, Paint.BLACK, Stroke.of(LINE, 1.5)));
    into.add(new PathShape(new PathData().moveTo(0, 0).cubicTo(1.5, 1.5, 2.5, 2.5, 3, 3).close(),
        Paint.NONE, Stroke.of(LINE, 1)));
    into.add(ArrowHeads.filled(94.313, 70.799, 0, LINE, 1));
    return new DisplayList("SEQUENCE", 200, 50, WHITE, List.copyOf(into));
  }

  @Test
  void out06ByteStable() throws IOException {
    DisplayList a = stableList(new ArrayList<>());
    DisplayList b = stableList(new LinkedList<>());
    String first = SvgWriter.write(a).text();
    assertEquals(expected("OUT-06-byte-stable", "stable.svg"), first);
    for (int i = 0; i < 5; i++) {
      assertEquals(first, SvgWriter.write(a).text());
    }
    assertEquals(first, SvgWriter.write(b).text());
    assertEquals(first, SvgWriter.write(a, SvgOptions.defaults().withIdPrefix("")).text());
  }

  @Test
  void sec03LinkSanitising() throws IOException {
    String[][] items = {
      {"ok1", "https://example.org/a?b=1&c=2"}, {"ok2", "mailto:x@example.org"},
      {"ok3", "Patient.html"}, {"ok4", "#frag"}, {"ok5", "../x/y.html"},
      {"bad1", "javascript:alert(1)"}, {"bad2", " JaVaScRiPt:alert(1)"},
      {"bad3", "java\tscript:alert(1)"}, {"bad4", "data:text/html;base64,AAAA"},
      {"bad5", "vbscript:x"}, {"bad6", "file:///etc/passwd"}, {"bad7", "//evil.example/x"},
      {"bad8", "ftp://x.example/f"}};
    List<Element> e = new ArrayList<>();
    for (int i = 0; i < items.length; i++) {
      TextRun t = TextRun.of(10, 20 * (i + 1), items[i][0], 12, Paint.BLACK, Double.NaN);
      e.add(new Anchor(items[i][1], null, "_top", List.of(t)));
    }
    DisplayList dl = new DisplayList("SEQUENCE", 200, 280, WHITE, e);
    SvgDocument doc = SvgWriter.write(dl);
    assertEquals(expected("SEC-03-link-sanitising", "a.svg"), doc.text());
    assertEquals(
        expected("SEC-03-link-sanitising", "warnings.txt").stripTrailing(),
        String.join("\n", doc.warnings()));
    // a refused target is kept only as the title (the oracle does the same, SEQ-38/n); no attribute navigates to it
    String lower = doc.text().toLowerCase(java.util.Locale.ROOT);
    for (String bad : new String[] {"javascript:", "data:", "vbscript:", "file:", "ftp:", "//evil"}) {
      assertFalse(lower.contains("href=\"" + bad), bad);
    }
  }

  @Test
  void sec04Escaping() throws IOException {
    TextRun t = new TextRun(10, 20, "<script>alert(\"x\")</script> & 'q' ]]> \u0001\uD800", "evil\" onload=\"x",
        12, Paint.BLACK, false, false, Decoration.NONE, Double.NaN);
    Anchor a = new Anchor("https://example.org/?a=1&b=<2>", "line1\nline2\t\"q\"", "_top", List.of(t));
    Group g = new Group(
        Markers.of("x\"y").qualifiedName("A\"B<C>&'D").id("i<d"), "T<1>&\"", List.of(a));
    DisplayList dl = new DisplayList("SEQ\"UENCE<", 300, 100, WHITE, List.of(g));
    SvgDocument doc = SvgWriter.write(dl, SvgOptions.defaults().withIdPrefix("p-\""));
    assertEquals(expected("SEC-04-escaping", "a.svg"), doc.text());
  }
}
