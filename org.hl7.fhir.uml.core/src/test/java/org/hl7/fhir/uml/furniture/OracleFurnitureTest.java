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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Checks the furniture composition against the stored official output (DEF-08 a, b, c and DEF-19 h).
 * The body is replaced by an empty body of the size the official output implies; text widths are
 * the oracle's own {@code textLength} values (single characters have none: their widths are derived
 * from the official positions, so for those the check of x is circular and only y, the canvas and
 * the legend box are independent). Tolerance 0.5 px as in plan section 5.
 */
class OracleFurnitureTest {

  private static final Path DEFAULTS = Path.of("..", "testdata", "features", "defaults");
  private static final double TOL = 0.5;

  /** Widths measured by the oracle, keyed "text|size|bold". */
  private static final Map<String, Double> WIDTHS = new HashMap<>();

  static {
    w("My Header", 10, false, 51.401);
    w("My Footer", 10, false, 48.052);
    w("My Title", 14, true, 58.126);
    w("My Caption", 14, false, 76.604);
    w("Legend text", 14, false, 80.582);
    w("second line", 14, false, 77.219);
    w("second line", 14, true, 82.1);
    w("Bold", 14, true, 31.589);
    w("Title", 14, true, 32.642);
    w(" Title", 14, true, 4.615 + 32.642);
    w("Bold ", 14, true, 31.589 + 4.615);
    w(" ", 14, true, 4.615);
    w("rheader", 10, false, 37.349);
    w("lfooter", 10, false, 32.256);
    w("left header", 10, false, 50.0);
    w("Legend L", 14, false, 61.188);
    w("Only a title", 14, true, 79.55);
    // Single characters (no textLength in the oracle): derived from official positions.
    w("T", 14, true, 9.66);
    w("C", 14, false, 9.686);
    w("L", 14, false, 7.465);
    w("F", 10, false, 5.363);
    w("H", 10, false, 7.35);
  }

  private static void w(String t, double size, boolean bold, double width) {
    WIDTHS.put(t + "|" + size + "|" + bold, width);
  }

  static final TextMeasurer MEASURER = new TextMeasurer() {
    @Override
    public double width(String text, FontSpec f) {
      Double v = WIDTHS.get(text + "|" + f.size() + "|" + f.bold());
      if (v == null) {
        throw new IllegalStateException("no oracle width for " + text + " " + f);
      }
      return v;
    }

    @Override
    public double lineHeight(FontSpec f) {
      return 16.488 * f.size() / 14;
    }

    @Override
    public double ascent(FontSpec f) {
      return 13.535 * f.size() / 14;
    }
  };

  private record OfficialText(double x, double y) {}

  private record Official(double width, double height, Map<String, List<OfficialText>> texts,
      Map<String, double[]> rects) {}

  private static Official read(String relative) throws IOException {
    Path p = DEFAULTS.resolve(relative);
    Assumptions.assumeTrue(Files.isRegularFile(p), p + " not present");
    String svg = Files.readString(p, StandardCharsets.UTF_8);
    Matcher root = Pattern.compile("viewBox=\"0 0 (\\d+) (\\d+)\"").matcher(svg);
    assertTrue(root.find());
    Map<String, List<OfficialText>> texts = new HashMap<>();
    Map<String, double[]> rects = new HashMap<>();
    Matcher g = Pattern.compile("<g class=\"(header|title|caption|legend|footer)\"[^>]*>(.*?)</g>")
        .matcher(svg);
    while (g.find()) {
      String cls = g.group(1);
      Matcher t = Pattern.compile("<text x=\"([\\d.]+)\" y=\"([\\d.]+)\"").matcher(g.group(2));
      List<OfficialText> list = new ArrayList<>();
      while (t.find()) {
        list.add(new OfficialText(Double.parseDouble(t.group(1)), Double.parseDouble(t.group(2))));
      }
      texts.put(cls, list);
      Matcher r = Pattern.compile(
          "<rect x=\"([\\d.]+)\" y=\"([\\d.]+)\" width=\"([\\d.]+)\" height=\"([\\d.]+)\"")
          .matcher(g.group(2));
      if (r.find()) {
        rects.put(cls, new double[] {Double.parseDouble(r.group(1)), Double.parseDouble(r.group(2)),
            Double.parseDouble(r.group(3)), Double.parseDouble(r.group(4))});
      }
    }
    return new Official(Double.parseDouble(root.group(1)), Double.parseDouble(root.group(2)),
        texts, rects);
  }

  private static void collect(Element e, List<TextRun> out, List<Rect> rects) {
    if (e instanceof TextRun t) {
      out.add(t);
    } else if (e instanceof Rect r) {
      rects.add(r);
    } else if (e instanceof Group g) {
      for (Element c : g.children()) {
        collect(c, out, rects);
      }
    }
  }

  private static void check(String official, String source, double bodyW, double bodyH,
      FurnitureMetrics metrics, String type) throws IOException {
    check(official, source, Body.of(List.of(), bodyW, bodyH), metrics, type);
  }

  private static void check(String official, String source, Body body,
      FurnitureMetrics metrics, String type) throws IOException {
    Official o = read(official);
    CommonCommandParser parser = new CommonCommandParser();
    int n = 0;
    for (String line : source.split("\n")) {
      parser.accept(++n, line);
    }
    parser.finish();
    FurnitureResult res = FurnitureComposer.compose(type, body,
        parser.build(), CommonSettings.defaults(),
        StyleResolver.withDefaults(null, new SkinparamStore()), MEASURER, metrics);
    assertEquals(o.width(), res.list().width(), 0.0, official + " canvas width");
    assertEquals(o.height(), res.list().height(), 0.0, official + " canvas height");
    for (Element e : res.list().elements()) {
      if (!(e instanceof Group g) || g.markers().cssClass() == null) {
        continue;
      }
      String cls = g.markers().cssClass();
      List<TextRun> runs = new ArrayList<>();
      List<Rect> rects = new ArrayList<>();
      collect(g, runs, rects);
      List<OfficialText> expected = o.texts().get(cls);
      assertEquals(expected.size(), runs.size(), official + " " + cls + " text count");
      for (int i = 0; i < runs.size(); i++) {
        assertEquals(expected.get(i).x(), runs.get(i).x(), TOL, official + " " + cls + " x" + i);
        assertEquals(expected.get(i).y(), runs.get(i).y(), TOL, official + " " + cls + " y" + i);
      }
      if (cls.equals("legend")) {
        double[] r = o.rects().get("legend");
        assertEquals(r[0], rects.get(0).x(), TOL, official + " legend x");
        assertEquals(r[1], rects.get(0).y(), TOL, official + " legend y");
        assertEquals(r[2], rects.get(0).width(), TOL, official + " legend w");
        assertEquals(r[3], rects.get(0).height(), TOL, official + " legend h");
      }
    }
  }

  @Test
  void sequenceAllFurniture() throws IOException {
    // Body: A -> B : m (A head 10..33.659, B head right edge 68.993): canvas 79 x 131.
    check("DEF-08-furniture/official/a-seq-furniture.svg",
        "title My Title\nheader My Header\nfooter My Footer\ncaption My Caption\nlegend\n"
            + " Legend text\n second line\nend legend\n",
        79, 131, FurnitureMetrics.SEQUENCE, "SEQUENCE");
  }

  @Test
  void sequenceAligned() throws IOException {
    check("DEF-08-furniture/official/b-seq-furniture-aligned.svg",
        "title <b>Bold</b> Title\\nsecond line\nheader\n left header\nend header\n"
            + "left footer lfooter\nright header rheader\nlegend left\n Legend L\nend legend\n",
        79, 131, FurnitureMetrics.SEQUENCE, "SEQUENCE");
  }

  @Test
  void classAllFurniture() throws IOException {
    // Body: class X, rect 6..46.764 x 12..60: canvas 63 x 76.
    check("DEF-08-furniture/official/c-class-furniture.svg",
        "title T\ncaption C\nheader H\nfooter F\nlegend\n L\nend legend\n",
        63, 76, FurnitureMetrics.GRAPH, "CLASS");
  }

  @Test
  void sequenceTitleOnly() throws IOException {
    // Body: one participant A: canvas 44 x 101, unrounded height 100.977 (a sequence canvas is the ceiling of the
    // unrounded bottom, not the rounded body plus the furniture; spec sequence 19.6).
    check("DEF-19-seq-layout-spacing/official/h-title-only.svg", "title Only a title\n",
        new Body(List.of(), 44, 101, 43.5, 100.977), FurnitureMetrics.SEQUENCE, "SEQUENCE");
  }

  /**
   * Corpus file HL7/cgm flow.plantuml ({@code scale 500 width}): unscaled canvas 724 x about 871 (natural
   * width about 723.45, from the scaled font size 9.676 / 14), official root width 500.4, style and
   * viewBox 500 x 602 (height only checked to 1 px: the unrounded height is not known), line stroke 1.5 becomes 1.037. Numbers read from the corpus official output.
   */
  @Test
  void scaleMatchesCorpusFlow() {
    CommonCommandParser parser = new CommonCommandParser();
    parser.accept(1, "scale 500 width");
    List<Element> body = List.of(Rect.of(1, 2, 3, 4, org.hl7.fhir.uml.draw.Paint.WHITE,
        org.hl7.fhir.uml.draw.Stroke.of(org.hl7.fhir.uml.draw.Paint.BLACK, 1.5)));
    FurnitureResult res = FurnitureComposer.compose("ACTIVITY",
        new Body(body, 724, 871, 723.45, 870.5), parser.build(), CommonSettings.defaults(),
        StyleResolver.withDefaults(null, new SkinparamStore()), MEASURER, FurnitureMetrics.GRAPH);
    assertEquals(500, res.list().width());
    assertEquals(602, res.list().exactHeight(), 1.0);
    assertEquals(500.4, res.list().exactWidth(), 0.1);
    Rect r = (Rect) res.list().elements().get(0);
    assertEquals(1.037, r.stroke().width(), 0.001);
    String svg = org.hl7.fhir.uml.svg.SvgWriter.write(res.list(), res.options("")).text();
    String root = svg.substring(0, svg.indexOf('>'));
    assertTrue(root.contains("style=\"width:500px;height:601px;") || root.contains("style=\"width:500px;height:602px;"),
        root);
    assertTrue(root.contains("viewBox=\"0 0 500 "), root);
    assertTrue(root.contains(" width=\"500."), root);
  }
}
