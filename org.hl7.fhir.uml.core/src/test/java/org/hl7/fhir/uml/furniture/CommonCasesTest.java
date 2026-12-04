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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonCommands.FurnitureText;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.model.ScaleSpec;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Runs the hand-written cases under {@code testdata/features/common} (COM-01 .. COM-08): each
 * {@code case.puml} is split into diagrams, the common commands and skinparams are read, the
 * furniture composer runs over an empty 100 x 80 body, and the result is compared with
 * {@code expected.properties} (keys {@code NAME.KEY}). The test measurer is deliberately simple
 * (character width 0.5 x size, line height 1.2 x size, ascent 0.8 x size) so the expected numbers
 * can be checked on paper.
 */
class CommonCasesTest {

  private static final Path ROOT = Path.of("..", "testdata", "features", "common");
  private static final double TOL = 0.001;

  static final TextMeasurer SIMPLE = new TextMeasurer() {
    @Override
    public double width(String text, FontSpec f) {
      return 0.5 * f.size() * text.length();
    }

    @Override
    public double lineHeight(FontSpec f) {
      return 1.2 * f.size();
    }

    @Override
    public double ascent(FontSpec f) {
      return 0.8 * f.size();
    }
  };

  @TestFactory
  Stream<DynamicTest> cases() throws IOException {
    Assumptions.assumeTrue(Files.isDirectory(ROOT), "testdata/features/common not present");
    List<Path> dirs;
    try (Stream<Path> s = Files.list(ROOT)) {
      // a directory without expected.properties is an oracle probe (COM-09, COM-10, LAY-32 ..): it is scored by
      // CommonProbesSuiteTest in the conformance module against stored official output, not by this paper test
      dirs = s.filter(d -> Files.isRegularFile(d.resolve("case.puml"))
          && Files.isRegularFile(d.resolve("expected.properties"))).sorted().toList();
    }
    assertFalse(dirs.isEmpty());
    List<DynamicTest> tests = new ArrayList<>();
    for (Path dir : dirs) {
      Properties props = new Properties();
      try (Reader r = Files.newBufferedReader(dir.resolve("expected.properties"),
          StandardCharsets.UTF_8)) {
        props.load(r);
      }
      for (Map.Entry<String, List<String>> d : split(
          Files.readAllLines(dir.resolve("case.puml"), StandardCharsets.UTF_8)).entrySet()) {
        tests.add(DynamicTest.dynamicTest(dir.getFileName() + "/" + d.getKey(),
            () -> check(dir.getFileName() + "/" + d.getKey(), d.getKey(), d.getValue(), props)));
      }
    }
    return tests.stream();
  }

  /** Diagram name to its body lines. */
  private static Map<String, List<String>> split(List<String> lines) {
    Map<String, List<String>> out = new LinkedHashMap<>();
    String name = null;
    List<String> cur = null;
    for (String l : lines) {
      if (l.startsWith("@startuml")) {
        name = l.substring("@startuml".length()).strip();
        cur = new ArrayList<>();
      } else if (l.startsWith("@enduml")) {
        out.put(name, cur);
        cur = null;
      } else if (cur != null) {
        cur.add(l);
      }
    }
    return out;
  }

  private static void check(String label, String name, List<String> lines, Properties p)
      throws IOException {
    SkinparamStore store = new SkinparamStore();
    SkinparamReader sk = new SkinparamReader(store);
    CommonCommandParser parser = new CommonCommandParser();
    int n = 0;
    for (String line : lines) {
      n++;
      if (!sk.accept(n, line)) {
        parser.accept(n, line);
      }
    }
    sk.finish();
    parser.finish();
    CommonCommands cc = parser.build();
    StyleResolver style = StyleResolver.withDefaults(null, store);
    CommonSettings settings = CommonSettings.from(style);

    // Parse-level expectations.
    text(label, p, name + ".title", cc.title());
    text(label, p, name + ".header", cc.header());
    text(label, p, name + ".footer", cc.footer());
    text(label, p, name + ".caption", cc.caption());
    if (p.containsKey(name + ".legend")) {
      assertEquals(p.getProperty(name + ".legend"), cc.legend().text(), label + " legend");
    }
    if (p.containsKey(name + ".legend.pos")) {
      assertEquals(p.getProperty(name + ".legend.pos"),
          cc.legend().vertical() + " " + cc.legend().horizontal(), label + " legend position");
    }
    if (p.containsKey(name + ".scale")) {
      ScaleSpec s = cc.scale();
      String got = s == null ? "none"
          : s.kind() + " " + s.max() + " " + fmt(s.a()) + " " + fmt(s.b());
      assertEquals(p.getProperty(name + ".scale"), got, label + " scale");
    }
    if (p.containsKey(name + ".warnings")) {
      assertEquals(Integer.parseInt(p.getProperty(name + ".warnings")), parser.warnings().size(),
          label + " warnings");
    }
    if (p.containsKey(name + ".background")) {
      assertEquals(p.getProperty(name + ".background"), settings.background().text(),
          label + " background");
    }

    // Composition.
    List<Element> bodyElements = new ArrayList<>();
    if (p.containsKey(name + ".links.in")) {
      for (String href : p.getProperty(name + ".links.in").split(";")) {
        bodyElements.add(new Anchor(href, href, "_top",
            List.of(TextRun.of(10, 10, "x", 14, org.hl7.fhir.uml.draw.Paint.BLACK, 0))));
      }
    }
    Body body = new Body(bodyElements, 100, 80, 99.5, 79.5);
    FurnitureMetrics metrics = "GRAPH".equals(p.getProperty(name + ".metrics"))
        ? FurnitureMetrics.GRAPH : FurnitureMetrics.SEQUENCE;
    FurnitureResult res = FurnitureComposer.compose("SEQUENCE", body, cc, settings, style, SIMPLE,
        metrics);
    if (p.containsKey(name + ".canvas")) {
      assertEquals(p.getProperty(name + ".canvas"),
          fmt(res.list().width()) + "x" + fmt(res.list().height()), label + " canvas");
    }
    if (p.containsKey(name + ".exact")) {
      String[] want = p.getProperty(name + ".exact").split("x");
      assertEquals(Double.parseDouble(want[0]), res.list().exactWidth(), TOL, label + " exact w");
      assertEquals(Double.parseDouble(want[1]), res.list().exactHeight(), TOL, label + " exact h");
    }
    for (String kind : List.of("title", "header", "footer", "caption", "legend")) {
      Group g = group(res.list().elements(), kind);
      for (String axis : List.of("x", "y")) {
        String key = name + "." + kind + "." + axis;
        if (p.containsKey(key)) {
          TextRun first = runs(g).get(0);
          assertEquals(Double.parseDouble(p.getProperty(key)),
              axis.equals("x") ? first.x() : first.y(), TOL, label + " " + key);
        }
      }
    }
    if (p.containsKey(name + ".legend.rect")) {
      Rect r = rects(group(res.list().elements(), "legend")).get(0);
      String[] want = p.getProperty(name + ".legend.rect").split(",");
      assertEquals(Double.parseDouble(want[0]), r.x(), TOL, label + " legend rect x");
      assertEquals(Double.parseDouble(want[1]), r.y(), TOL, label + " legend rect y");
      assertEquals(Double.parseDouble(want[2]), r.width(), TOL, label + " legend rect w");
      assertEquals(Double.parseDouble(want[3]), r.height(), TOL, label + " legend rect h");
    }
    if (p.containsKey(name + ".links.out")) {
      List<String> got = new ArrayList<>();
      for (Element e : res.list().elements()) {
        if (e instanceof Anchor a) {
          got.add(a.href());
        }
      }
      assertEquals(p.getProperty(name + ".links.out"), String.join(";", got), label + " links");
    }
    if (p.containsKey(name + ".root.contains") || p.containsKey(name + ".root.absent")) {
      String svg = SvgWriter.write(res.list(), res.options("")).text();
      String root = svg.substring(0, svg.indexOf('>'));
      if (p.containsKey(name + ".root.contains")) {
        for (String s : p.getProperty(name + ".root.contains").split("\\|")) {
          assertTrue(root.contains(s), label + " root should contain " + s + " in " + root);
        }
      }
      if (p.containsKey(name + ".root.absent")) {
        for (String s : p.getProperty(name + ".root.absent").split("\\|")) {
          assertFalse(root.contains(s), label + " root should not contain " + s + " in " + root);
        }
      }
    }
  }

  private static void text(String label, Properties p, String key, FurnitureText t) {
    if (p.containsKey(key)) {
      assertEquals(p.getProperty(key), t.text(), label + " " + key);
    }
    if (p.containsKey(key + ".align")) {
      assertEquals(p.getProperty(key + ".align"), String.valueOf(t.align()), label + " " + key);
    }
  }

  private static String fmt(double d) {
    return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
  }

  private static Group group(List<Element> elements, String cssClass) {
    for (Element e : elements) {
      if (e instanceof Group g && cssClass.equals(g.markers().cssClass())) {
        return g;
      }
    }
    return null;
  }

  private static List<TextRun> runs(Group g) {
    List<TextRun> out = new ArrayList<>();
    for (Element e : g.children()) {
      if (e instanceof TextRun t) {
        out.add(t);
      }
    }
    return out;
  }

  private static List<Rect> rects(Group g) {
    List<Rect> out = new ArrayList<>();
    for (Element e : g.children()) {
      if (e instanceof Rect r) {
        out.add(r);
      }
    }
    return out;
  }
}
