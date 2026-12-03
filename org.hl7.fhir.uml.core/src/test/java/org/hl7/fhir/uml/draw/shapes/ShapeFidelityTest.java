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
package org.hl7.fhir.uml.draw.shapes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.shapes.ContainerShapes.ContainerKind;
import org.hl7.fhir.uml.draw.shapes.ShapeStyle.ActorStyle;
import org.hl7.fhir.uml.draw.shapes.ShapeStyle.ComponentStyle;
import org.junit.jupiter.api.Test;

/**
 * Compares the shape builders with the outlines in the stored oracle output of the description probes (decision 0801):
 * for every label of the CMP-04 family and the component, agent, rectangle, actor and use case probes, the elements the
 * builder produces must have the same kinds, coordinates (relative to the shape's own top left corner) and stroke
 * widths as the elements of the entity in the official SVG. The oracle is never run.
 */
class ShapeFidelityTest {

  private static final Pattern TAG = Pattern.compile("<(rect|path|ellipse|polygon|line)\\b([^>]*)>");
  private static final Pattern NUM = Pattern.compile("-?\\d+(?:\\.\\d+)?");

  /** One drawn element in a neutral form: its kind, its numbers (coordinates first) and whether it has a fill. */
  private record Flat(String kind, List<double[]> values, boolean filled, double strokeWidth) {
  }

  private static Path featureDir() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    return p.resolve("testdata").resolve("features").resolve("description");
  }

  private static String attr(String tag, String name) {
    Matcher m = Pattern.compile("\\b" + name + "=\"([^\"]*)\"").matcher(tag);
    return m.find() ? m.group(1) : null;
  }

  private static double num(String tag, String name, double fallback) {
    String v = attr(tag, name);
    return v == null ? fallback : Double.parseDouble(v);
  }

  private static double strokeWidth(String tag) {
    String style = attr(tag, "style");
    if (style == null) {
      return 0;
    }
    Matcher m = Pattern.compile("stroke-width:([0-9.]+)").matcher(style);
    if (style.contains("stroke:none")) {
      return 0;
    }
    return m.find() ? Double.parseDouble(m.group(1)) : 0;
  }

  /** Numbers of one element as (x, y) pairs and loose values; a pair is stored as a 2 array, a loose value as 1. */
  private static List<Flat> official(String svg, String name, String groupClass) {
    int at = svg.indexOf("<g class=\"" + groupClass + "\" data-qualified-name=\"" + name + "\"");
    assertTrue(at >= 0, "no " + groupClass + " " + name);
    int end = svg.indexOf("</g>", at);
    String body = svg.substring(at, end);
    List<Flat> out = new ArrayList<>();
    Matcher m = TAG.matcher(body);
    while (m.find()) {
      String kind = m.group(1);
      String tag = m.group(2);
      List<double[]> v = new ArrayList<>();
      boolean filled = !"none".equals(attr(tag, "fill"));
      switch (kind) {
        case "rect" -> {
          v.add(new double[] {num(tag, "x", 0), num(tag, "y", 0)});
          v.add(new double[] {num(tag, "x", 0) + num(tag, "width", 0), num(tag, "y", 0) + num(tag, "height", 0)});
          v.add(new double[] {num(tag, "rx", 0)});
        }
        case "ellipse" -> {
          double cx = num(tag, "cx", 0);
          double cy = num(tag, "cy", 0);
          double rx = num(tag, "rx", 0);
          double ry = num(tag, "ry", 0);
          v.add(new double[] {cx - rx, cy - ry});
          v.add(new double[] {cx + rx, cy + ry});
        }
        case "line" -> {
          v.add(new double[] {num(tag, "x1", 0), num(tag, "y1", 0)});
          v.add(new double[] {num(tag, "x2", 0), num(tag, "y2", 0)});
        }
        case "polygon" -> {
          Matcher n = NUM.matcher(attr(tag, "points"));
          List<Double> all = new ArrayList<>();
          while (n.find()) {
            all.add(Double.parseDouble(n.group()));
          }
          for (int i = 0; i + 1 < all.size(); i += 2) {
            v.add(new double[] {all.get(i), all.get(i + 1)});
          }
        }
        default -> v.addAll(pathValues(attr(tag, "d")));
      }
      out.add(new Flat(kind, v, filled, strokeWidth(tag)));
    }
    return out;
  }

  /** The points of a path: each command's end and control points as pairs, arc radii and flags as loose values. */
  private static List<double[]> pathValues(String d) {
    List<double[]> v = new ArrayList<>();
    Matcher m = Pattern.compile("([MLCQAZ])([^MLCQAZ]*)").matcher(d);
    while (m.find()) {
      char c = m.group(1).charAt(0);
      List<Double> a = new ArrayList<>();
      Matcher n = NUM.matcher(m.group(2));
      while (n.find()) {
        a.add(Double.parseDouble(n.group()));
      }
      addCommand(v, c, a);
    }
    return v;
  }

  private static void addCommand(List<double[]> v, char c, List<Double> a) {
    if (c == 'A') {
      v.add(new double[] {a.get(0), a.get(1), a.get(3), a.get(4)});
      v.add(new double[] {a.get(5), a.get(6)});
      return;
    }
    for (int i = 0; i + 1 < a.size(); i += 2) {
      v.add(new double[] {a.get(i), a.get(i + 1)});
    }
  }

  private static List<Flat> mine(List<Element> els) {
    List<Flat> out = new ArrayList<>();
    for (Element e : els) {
      List<double[]> v = new ArrayList<>();
      String kind;
      boolean filled;
      double sw;
      if (e instanceof Rect r) {
        kind = "rect";
        v.add(new double[] {r.x(), r.y()});
        v.add(new double[] {r.x() + r.width(), r.y() + r.height()});
        v.add(new double[] {r.rx()});
        filled = !r.fill().isNone();
        sw = r.stroke().paint().isNone() ? 0 : r.stroke().width();
      } else if (e instanceof Ellipse el) {
        kind = "ellipse";
        v.add(new double[] {el.cx() - el.rx(), el.cy() - el.ry()});
        v.add(new double[] {el.cx() + el.rx(), el.cy() + el.ry()});
        filled = !el.fill().isNone();
        sw = el.stroke().width();
      } else if (e instanceof Line l) {
        kind = "line";
        v.add(new double[] {l.x1(), l.y1()});
        v.add(new double[] {l.x2(), l.y2()});
        filled = true;
        sw = l.stroke().width();
      } else if (e instanceof Polygon p) {
        kind = "polygon";
        for (Point q : p.points()) {
          v.add(new double[] {q.x(), q.y()});
        }
        filled = !p.fill().isNone();
        sw = p.stroke().width();
      } else if (e instanceof PathShape ps) {
        kind = "path";
        for (PathData.Command c : ps.data().commands()) {
          List<Double> a = new ArrayList<>();
          for (double x : c.args()) {
            a.add(x);
          }
          if (c.letter() == 'A') {
            v.add(new double[] {a.get(0), a.get(1), a.get(3), a.get(4)});
            v.add(new double[] {a.get(5), a.get(6)});
          } else {
            for (int i = 0; i + 1 < a.size(); i += 2) {
              v.add(new double[] {a.get(i), a.get(i + 1)});
            }
          }
        }
        filled = !ps.fill().isNone();
        sw = ps.stroke().width();
      } else {
        throw new IllegalStateException(e.toString());
      }
      out.add(new Flat(kind, v, filled, sw));
    }
    return out;
  }

  /** Moves a list of elements so that the smallest x and y of all their points are 0; returns {width, height}. */
  private static double[] normalise(List<Flat> els) {
    double minX = Double.MAX_VALUE;
    double minY = Double.MAX_VALUE;
    double maxX = -Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;
    for (Flat f : els) {
      for (double[] p : f.values()) {
        if (p.length == 2) {
          minX = Math.min(minX, p[0]);
          minY = Math.min(minY, p[1]);
          maxX = Math.max(maxX, p[0]);
          maxY = Math.max(maxY, p[1]);
        }
      }
    }
    for (Flat f : els) {
      for (double[] p : f.values()) {
        if (p.length == 2) {
          p[0] -= minX;
          p[1] -= minY;
        }
      }
    }
    return new double[] {maxX - minX, maxY - minY};
  }

  /** The label block of an entity: the widest textLength and the number of text lines. */
  private static double[] label(String svg, String name) {
    int at = svg.indexOf("<g class=\"entity\" data-qualified-name=\"" + name + "\"");
    int end = svg.indexOf("</g>", at);
    Matcher m = Pattern.compile("<text\\b([^>]*)>").matcher(svg.substring(at, end));
    double tw = 0;
    int lines = 0;
    while (m.find()) {
      lines++;
      String len = attr(m.group(1), "textLength");
      tw = Math.max(tw, len == null ? 9.659 : Double.parseDouble(len));
    }
    return new double[] {tw, lines * Shapes.LINE};
  }

  /** Counts the elements whose coordinates differ by more than {@code tol}; the first difference is reported. */
  private static String diff(List<Flat> want, List<Flat> got, double tol) {
    if (want.size() != got.size()) {
      return "element count " + got.size() + " instead of " + want.size();
    }
    for (int i = 0; i < want.size(); i++) {
      Flat w = want.get(i);
      Flat g = got.get(i);
      if (!w.kind().equals(g.kind())) {
        return "element " + i + " is a " + g.kind() + ", expected " + w.kind();
      }
      if (w.strokeWidth() != g.strokeWidth() && !(w.kind().equals("line") && w.strokeWidth() == 0)) {
        return "element " + i + " stroke " + g.strokeWidth() + ", expected " + w.strokeWidth();
      }
      if (w.values().size() != g.values().size()) {
        return "element " + i + " (" + w.kind() + ") has " + g.values().size() + " values, expected "
            + w.values().size();
      }
      for (int k = 0; k < w.values().size(); k++) {
        double[] a = w.values().get(k);
        double[] b = g.values().get(k);
        for (int j = 0; j < a.length; j++) {
          if (j >= b.length || Math.abs(a[j] - b[j]) > tol) {
            return "element " + i + " (" + w.kind() + ") value " + k + ": " + java.util.Arrays.toString(b)
                + ", expected " + java.util.Arrays.toString(a);
          }
        }
      }
    }
    return null;
  }

  private static final String[] NAMES = {"a", "m", "l", "t", "h"};

  /** One probe image and the shape kind it draws. */
  private record Case(String folder, String image, ShapeKind kind, ShapeStyle style, double tolerance) {
  }

  private static List<Case> cases() {
    ShapeStyle d = ShapeStyle.defaults();
    List<Case> c = new ArrayList<>();
    c.add(new Case("CMP-01-agent", "a-widths", ShapeKind.RECTANGLE, d, 0.002));
    c.add(new Case("CMP-02-rectangle", "a-widths", ShapeKind.RECTANGLE, d, 0.002));
    c.add(new Case("CMP-03-component", "a-uml2-widths", ShapeKind.COMPONENT, d, 0.002));
    c.add(new Case("CMP-03-component", "b-uml1-widths", ShapeKind.COMPONENT, d.withComponent(ComponentStyle.UML1),
        0.002));
    c.add(new Case("CMP-03-component", "c-rectangle-widths", ShapeKind.COMPONENT,
        d.withComponent(ComponentStyle.RECTANGLE), 0.002));
    c.add(new Case("CMP-04-element-shapes", "a-node", ShapeKind.NODE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "c-folder", ShapeKind.FOLDER, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "d-frame", ShapeKind.FRAME, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "e-database", ShapeKind.DATABASE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "f-card", ShapeKind.CARD, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "g-storage", ShapeKind.STORAGE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "h-artifact", ShapeKind.ARTIFACT, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "i-file", ShapeKind.FILE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "j-collections", ShapeKind.COLLECTIONS, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "k-queue", ShapeKind.QUEUE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "l-stack", ShapeKind.STACK, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "n-person", ShapeKind.PERSON, d, 0.01));
    c.add(new Case("CMP-04-element-shapes", "q-interface", ShapeKind.INTERFACE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "r-boundary", ShapeKind.BOUNDARY, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "s-control", ShapeKind.CONTROL, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "t-entity", ShapeKind.ENTITY, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "u-circle", ShapeKind.INTERFACE, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "v-action", ShapeKind.ACTION, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "w-process", ShapeKind.PROCESS, d, 0.002));
    c.add(new Case("CMP-04-element-shapes", "y-actor", ShapeKind.ACTOR, d, 0.002));
    c.add(new Case("CMP-06-actor", "a-widths", ShapeKind.ACTOR, d, 0.002));
    c.add(new Case("CMP-06-actor", "c-style-awesome", ShapeKind.ACTOR, d.withActor(ActorStyle.AWESOME), 0.002));
    c.add(new Case("CMP-06-actor", "d-style-hollow", ShapeKind.ACTOR, d.withActor(ActorStyle.HOLLOW), 0.002));
    c.add(new Case("CMP-08-interface", "a-widths", ShapeKind.INTERFACE, d, 0.002));
    return c;
  }

  @Test
  void entityShapesMatchTheOfficialOutlines() throws IOException {
    List<String> problems = new ArrayList<>();
    int checked = 0;
    for (Case c : cases()) {
      String svg = Files.readString(featureDir().resolve(c.folder()).resolve("official").resolve(c.image() + ".svg"));
      for (String n : NAMES) {
        double[] lab = label(svg, n);
        Shape s = Shapes.entity(c.kind(), lab[0], lab[1], c.style());
        List<Flat> want = official(svg, n, "entity");
        List<Flat> got = mine(s.elements());
        normalise(want);
        normalise(got);
        String d = diff(want, got, c.tolerance());
        checked++;
        if (d != null) {
          problems.add(c.folder() + "/" + c.image() + " " + n + " (tw " + lab[0] + ", th " + lab[1] + "): " + d);
        }
      }
    }
    problems.forEach(p -> System.out.println("  SHAPE " + p));
    System.out.println("entity shapes: " + checked + " checked, " + problems.size() + " differ");
    assertTrue(checked > 140);
    assertEquals(List.of(), problems);
  }

  @Test
  void entitySizesMatchTheOfficialBoxes() throws IOException {
    List<String> problems = new ArrayList<>();
    for (Case c : cases()) {
      if (c.kind() == ShapeKind.ACTOR || c.kind() == ShapeKind.INTERFACE || c.kind() == ShapeKind.BOUNDARY
          || c.kind() == ShapeKind.CONTROL || c.kind() == ShapeKind.ENTITY) {
        continue;
      }
      String svg = Files.readString(featureDir().resolve(c.folder()).resolve("official").resolve(c.image() + ".svg"));
      for (String n : NAMES) {
        double[] lab = label(svg, n);
        Shape s = Shapes.entity(c.kind(), lab[0], lab[1], c.style());
        double[] box = normalise(official(svg, n, "entity"));
        if (Math.abs(box[0] - s.width()) > c.tolerance() + 0.001 || Math.abs(box[1] - s.height()) > c.tolerance() + 0.001) {
          problems.add(c.image() + " " + n + ": " + s.width() + " x " + s.height() + ", official " + box[0] + " x "
              + box[1]);
        }
      }
    }
    assertEquals(List.of(), problems);
  }

  /** The use case ellipse: exact in the wide-label regime, within the fitted residual elsewhere (spec 4.4). */
  @Test
  void useCaseEllipsesMatchWithinTheFittedResidual() throws IOException {
    String svg = Files.readString(featureDir().resolve("CMP-07-usecase").resolve("official").resolve("a-widths.svg"));
    List<String> problems = new ArrayList<>();
    int exact = 0;
    for (String n : NAMES) {
      double[] lab = label(svg, n);
      Shape s = Shapes.entity(ShapeKind.USECASE, lab[0], lab[1], ShapeStyle.defaults());
      Flat w = official(svg, n, "entity").get(0);
      double rx = (w.values().get(1)[0] - w.values().get(0)[0]) / 2;
      double ry = (w.values().get(1)[1] - w.values().get(0)[1]) / 2;
      double dx = Math.abs(s.width() / 2 - rx);
      double dy = Math.abs(s.height() / 2 - ry);
      if (dx < 0.01 && dy < 0.01) {
        exact++;
      }
      if (dx > 1.2 || dy > 0.9) {
        problems.add(n + " (tw " + lab[0] + "): rx " + s.width() / 2 + " ry " + s.height() / 2 + ", official " + rx
            + " " + ry);
      }
    }
    System.out.println("use case ellipses: " + exact + " of 5 exact");
    assertEquals(List.of(), problems);
  }

  @Test
  void useCaseTextSitsWhereTheOracleDrawsIt() {
    // spec 4.4: the first baseline is cy - 8.244 n + 12.988 (cy + 4.744 for one line)
    Shape s = Shapes.entity(ShapeKind.USECASE, 54.476, Shapes.LINE, ShapeStyle.defaults());
    assertEquals(s.height() / 2 + 4.744, s.textTop() + 13.535, 0.02);
    assertEquals(41.520, s.width() / 2, 0.005);
    assertEquals(14.659, s.height() / 2, 0.005);
  }

  @Test
  void cloudIsInTheMeasuredSizeClass() throws IOException {
    String svg = Files.readString(featureDir().resolve("CMP-04-element-shapes").resolve("official").resolve("b-cloud.svg"));
    List<String> problems = new ArrayList<>();
    for (String n : NAMES) {
      double[] lab = label(svg, n);
      Shape s = Shapes.entity(ShapeKind.CLOUD, lab[0], lab[1], ShapeStyle.defaults());
      double[] box = normalise(official(svg, n, "entity"));
      if (Math.abs(box[0] - s.width()) > 6 || Math.abs(box[1] - s.height()) > 8) {
        problems.add(n + ": " + s.width() + " x " + s.height() + ", official " + box[0] + " x " + box[1]);
      }
    }
    assertEquals(List.of(), problems);
  }

  @Test
  void stereotypedShapesAreTwoWiderAndTheTextOneRight() {
    ShapeStyle d = ShapeStyle.defaults();
    Shape plain = Shapes.entity(ShapeKind.RECTANGLE, 30, Shapes.LINE, d);
    Shape st = Shapes.entity(ShapeKind.RECTANGLE, 30, Shapes.LINE, d.withStereotyped(true));
    assertEquals(plain.width() + 2, st.width(), 1e-9);
    assertEquals(plain.textX() + 1, st.textX(), 1e-9);
    Shape comp = Shapes.entity(ShapeKind.COMPONENT, 30, Shapes.LINE, d.withStereotyped(true));
    assertEquals(30 + 42, comp.width(), 1e-9);
  }

  /** Outlines of containers against the CMP-05 probes: the title "Title" (bold, 32.642 wide) over one agent. */
  @Test
  void containerOutlinesMatchTheOfficialClusters() throws IOException {
    record C(String image, ContainerKind kind) {
    }
    List<C> list = List.of(new C("a-package", ContainerKind.PACKAGE), new C("b-node", ContainerKind.NODE),
        new C("d-folder", ContainerKind.FOLDER), new C("e-frame", ContainerKind.FRAME),
        new C("f-database", ContainerKind.DATABASE), new C("g-card", ContainerKind.CARD),
        new C("h-storage", ContainerKind.STORAGE), new C("i-artifact", ContainerKind.ARTIFACT),
        new C("j-file", ContainerKind.FILE), new C("l-queue", ContainerKind.QUEUE),
        new C("m-stack", ContainerKind.STACK), new C("n-hexagon", ContainerKind.HEXAGON),
        new C("p-rectangle", ContainerKind.RECTANGLE), new C("q-component", ContainerKind.COMPONENT),
        new C("u-action", ContainerKind.ACTION), new C("v-process", ContainerKind.PROCESS));
    List<String> problems = new ArrayList<>();
    for (C c : list) {
      String svg = Files.readString(featureDir().resolve("CMP-05-nested").resolve("official").resolve(c.image() + ".svg"));
      List<Flat> want = official(svg, "T", "cluster");
      double[] box = bounds(want);
      ContainerShapes.Outline o = ContainerShapes.outline(c.kind(), box[0], box[1], 32.642, Paint.NONE,
          ContainerShapes.defaultStroke(c.kind()), 2.5);
      List<Flat> got = mine(o.elements());
      normalise(want);
      normalise(got);
      String d = diff(want, got, 0.002);
      if (d != null) {
        problems.add(c.image() + ": " + d);
      }
    }
    problems.forEach(p -> System.out.println("  CLUSTER " + p));
    assertEquals(List.of(), problems);
  }

  /** The cluster size {width, height}: its outline path or rect extents (the stack and hexagon have no full rect). */
  private static double[] bounds(List<Flat> els) {
    double minX = Double.MAX_VALUE;
    double minY = Double.MAX_VALUE;
    double maxX = -Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;
    for (Flat f : els) {
      for (double[] p : f.values()) {
        if (p.length == 2) {
          minX = Math.min(minX, p[0]);
          minY = Math.min(minY, p[1]);
          maxX = Math.max(maxX, p[0]);
          maxY = Math.max(maxY, p[1]);
        }
      }
    }
    return new double[] {maxX - minX, maxY - minY};
  }
}
