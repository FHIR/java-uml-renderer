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

package org.hl7.fhir.uml.conformance.svg;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.ProcessingInstruction;

/** Reduces an SVG document to an {@link SvgModel}. The same extractor serves official and our SVG. */
public final class SvgExtractor {

  private static final String XLINK = "http://www.w3.org/1999/xlink";
  private static final Pattern NUM = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");
  private static final Pattern PATH_TOKEN =
      Pattern.compile("([MmLlHhVvCcSsQqTtAaZz])|([-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?)");

  private final SvgModel model = new SvgModel();

  private SvgExtractor() {}

  public static SvgModel extract(Path file) throws IOException {
    try (InputStream in = Files.newInputStream(file)) {
      return extract(in);
    }
  }

  public static SvgModel extract(String svg) throws IOException {
    return extract(new java.io.ByteArrayInputStream(svg.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
  }

  public static SvgModel extract(InputStream in) throws IOException {
    try {
      Document doc = parse(in);
      SvgExtractor x = new SvgExtractor();
      x.run(doc);
      return x.model;
    } catch (IOException e) {
      throw e;
    } catch (Exception e) {
      throw new IOException("Cannot parse SVG: " + e.getMessage(), e);
    }
  }

  static Document parse(InputStream in) throws IOException, org.xml.sax.SAXException,
      javax.xml.parsers.ParserConfigurationException {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    f.setXIncludeAware(false);
    f.setExpandEntityReferences(false);
    DocumentBuilder b = f.newDocumentBuilder();
    return b.parse(in);
  }

  private void run(Document doc) {
    Element root = doc.getDocumentElement();
    model.diagramType = attr(root, "data-diagram-type");
    String w = attr(root, "width");
    String h = attr(root, "height");
    String vb = attr(root, "viewBox");
    List<Double> vbn = numbers(vb);
    model.widthFromViewBox = w.isEmpty() && vbn.size() == 4;
    model.heightFromViewBox = h.isEmpty() && vbn.size() == 4;
    model.width = w.isEmpty() ? (vbn.size() == 4 ? vbn.get(2) : 0) : num(w, 0);
    model.height = h.isEmpty() ? (vbn.size() == 4 ? vbn.get(3) : 0) : num(h, 0);
    String style = attr(root, "style");
    Matcher bg = Pattern.compile("background:\\s*([^;]+)").matcher(style);
    if (bg.find()) {
      model.background = color(bg.group(1));
    }
    for (Node n = doc.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof ProcessingInstruction pi && pi.getTarget().equals("plantuml")) {
        model.generator = pi.getData().trim();
      }
    }
    for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof ProcessingInstruction pi && pi.getTarget().equals("plantuml")) {
        model.generator = pi.getData().trim();
      }
    }
    collectGradients(root);
    walk(root, -1, null);
    fixObjectBoxes();
  }

  /** Gradient id to a stable description of its stops, so random ids do not matter. */
  private final java.util.Map<String, String> gradients = new java.util.HashMap<>();

  private void collectGradients(Element el) {
    for (Node n = el.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (!(n instanceof Element c)) {
        continue;
      }
      String tag = c.getLocalName() == null ? c.getTagName() : c.getLocalName();
      if (tag.equals("linearGradient") || tag.equals("radialGradient")) {
        StringBuilder sb = new StringBuilder("gradient(");
        for (Node k = c.getFirstChild(); k != null; k = k.getNextSibling()) {
          if (k instanceof Element st) {
            sb.append(color(attr(st, "stop-color"))).append('@').append(attr(st, "offset")).append(',');
          }
        }
        gradients.put(attr(c, "id"), sb.append(')').toString());
      } else {
        collectGradients(c);
      }
    }
  }

  /** Per-object accumulated boxes, filled while walking. */
  private final List<Box> objBoxes = new ArrayList<>();

  private void walk(Element el, int owner, LinkCtx link) {
    for (Node n = el.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof ProcessingInstruction pi && pi.getTarget().equals("plantuml")) {
        model.generator = pi.getData().trim();
      }
      if (!(n instanceof Element c)) {
        continue;
      }
      String tag = c.getLocalName() == null ? c.getTagName() : c.getLocalName();
      if (!attr(c, "transform").isEmpty()) {
        model.hasTransforms = true;
      }
      switch (tag) {
        case "defs", "filter", "title", "style", "script", "desc" -> {
          // not drawn content
        }
        case "g" -> {
          int o = owner;
          String cls = attr(c, "class").trim().replaceAll("\\s+", " ");
          String qn = attr(c, "data-qualified-name");
          if (!cls.isEmpty() || !qn.isEmpty()) {
            o = model.objects.size();
            String title = "";
            for (Node t = c.getFirstChild(); t != null; t = t.getNextSibling()) {
              if (t instanceof Element te && "title".equals(te.getLocalName()) ) {
                title = te.getTextContent();
                break;
              }
              if (t instanceof Element g2 && "g".equals(g2.getLocalName())) {
                for (Node t2 = g2.getFirstChild(); t2 != null; t2 = t2.getNextSibling()) {
                  if (t2 instanceof Element te2 && "title".equals(te2.getLocalName())) {
                    title = te2.getTextContent();
                    break;
                  }
                }
                if (!title.isEmpty()) {
                  break;
                }
              }
            }
            model.objects.add(
                new SvgModel.Obj(
                    cls,
                    qn,
                    attr(c, "data-entity-uid"),
                    attr(c, "data-entity-1"),
                    attr(c, "data-entity-2"),
                    attr(c, "data-link-type"),
                    attr(c, "id"),
                    title,
                    (int) num(attr(c, "data-source-line"), -1),
                    owner,
                    null));
            objBoxes.add(null);
          }
          walk(c, o, link);
        }
        case "a" -> {
          LinkCtx lc = new LinkCtx();
          lc.href = firstNonEmpty(attr(c, "href"), c.getAttributeNS(XLINK, "href"));
          lc.title = firstNonEmpty(attr(c, "title"), c.getAttributeNS(XLINK, "title"));
          lc.target = attr(c, "target");
          lc.owner = owner;
          walk(c, owner, lc);
          model.links.add(
              new SvgModel.Link(lc.href, lc.title, lc.target, lc.text.toString().trim(), lc.box, owner));
        }
        case "text" -> text(c, owner, link);
        case "rect", "ellipse", "circle", "line", "polygon", "polyline", "path" -> shape(tag, c, owner, link);
        default -> walk(c, owner, link);
      }
    }
  }

  private static final class LinkCtx {
    String href;
    String title;
    String target;
    int owner;
    final StringBuilder text = new StringBuilder();
    Box box;
  }

  private void text(Element c, int owner, LinkCtx link) {
    String s = c.getTextContent().replace(' ', ' ').replaceAll("\\s+", " ").strip();
    double size = num(attr(c, "font-size"), 12);
    double x = num(attr(c, "x"), 0);
    double y = num(attr(c, "y"), 0);
    double len = attr(c, "textLength").isEmpty() ? -1 : num(attr(c, "textLength"), -1);
    double width = len >= 0 ? len : 0.55 * size * s.length();
    Box box = new Box(x, y - 0.8 * size, width, size);
    String fill = color(attr(c, "fill").isEmpty() ? "#000000" : attr(c, "fill"));
    String family = attr(c, "font-family").replace("'", "").replace("\"", "");
    model.texts.add(
        new SvgModel.Text(
            s,
            x,
            y,
            size,
            len,
            fill,
            attr(c, "font-weight"),
            attr(c, "font-style"),
            attr(c, "text-decoration"),
            family,
            box,
            owner));
    addBox(owner, box);
    if (link != null) {
      if (link.text.length() > 0) {
        link.text.append(' ');
      }
      link.text.append(s);
      link.box = box.union(link.box);
    }
  }

  private void shape(String tag, Element c, int owner, LinkCtx link) {
    String style = attr(c, "style");
    String fill = tag.equals("line") ? "" : color(prop(c, style, "fill"));
    String stroke = color(prop(c, style, "stroke"));
    String dash = prop(c, style, "stroke-dasharray").replaceAll("\\s+", "");
    double sw = num(prop(c, style, "stroke-width"), stroke.isEmpty() || stroke.equals("none") ? 0 : 1);
    Box box;
    double[] poly = new double[0];
    String kind = tag;
    switch (tag) {
      case "rect" -> {
        box = new Box(num(attr(c, "x"), 0), num(attr(c, "y"), 0), num(attr(c, "width"), 0), num(attr(c, "height"), 0));
      }
      case "ellipse", "circle" -> {
        kind = "ellipse";
        double rx = num(tag.equals("circle") ? attr(c, "r") : attr(c, "rx"), 0);
        double ry = num(tag.equals("circle") ? attr(c, "r") : attr(c, "ry"), 0);
        box = new Box(num(attr(c, "cx"), 0) - rx, num(attr(c, "cy"), 0) - ry, 2 * rx, 2 * ry);
      }
      case "line" -> {
        poly = new double[] {num(attr(c, "x1"), 0), num(attr(c, "y1"), 0), num(attr(c, "x2"), 0), num(attr(c, "y2"), 0)};
        box = boxOf(poly);
      }
      case "polygon", "polyline" -> {
        kind = "polygon";
        poly = toArray(numbers(attr(c, "points")));
        box = boxOf(poly);
      }
      default -> {
        poly = flattenPath(attr(c, "d"));
        box = boxOf(poly);
      }
    }
    model.shapes.add(new SvgModel.Shape(kind, box, fill, stroke, dash, sw, poly, owner));
    addBox(owner, box);
    if (link != null) {
      link.box = box.union(link.box);
    }
  }

  private static String prop(Element c, String style, String name) {
    Matcher m = Pattern.compile("(?:^|;)\\s*" + Pattern.quote(name) + "\\s*:\\s*([^;]+)").matcher(style);
    if (m.find()) {
      return m.group(1).trim();
    }
    String a = attr(c, name);
    if (!a.isEmpty()) {
      return a;
    }
    // Defaults of SVG: shapes without fill are black, without stroke are unstroked.
    return name.equals("fill") ? "#000000" : "";
  }

  private void addBox(int owner, Box b) {
    int o = owner;
    while (o >= 0) {
      objBoxes.set(o, b.union(objBoxes.get(o)));
      o = model.objects.get(o).parent();
    }
  }

  private void fixObjectBoxes() {
    for (int i = 0; i < model.objects.size(); i++) {
      SvgModel.Obj o = model.objects.get(i);
      Box b = objBoxes.get(i);
      model.objects.set(
          i,
          new SvgModel.Obj(
              o.kind(), o.name(), o.uid(), o.end1(), o.end2(), o.linkType(), o.id(), o.title(), o.sourceLine(),
              o.parent(), b == null ? new Box(0, 0, 0, 0) : b));
    }
  }

  // ---- helpers ----

  private static String attr(Element e, String name) {
    return e.hasAttribute(name) ? e.getAttribute(name) : "";
  }

  private static String firstNonEmpty(String a, String b) {
    return a != null && !a.isEmpty() ? a : (b == null ? "" : b);
  }

  static double num(String s, double dflt) {
    if (s == null || s.isEmpty()) {
      return dflt;
    }
    Matcher m = NUM.matcher(s);
    return m.find() ? Double.parseDouble(m.group()) : dflt;
  }

  private static List<Double> numbers(String s) {
    List<Double> out = new ArrayList<>();
    Matcher m = NUM.matcher(s == null ? "" : s);
    while (m.find()) {
      out.add(Double.parseDouble(m.group()));
    }
    return out;
  }

  private static double[] toArray(List<Double> l) {
    double[] a = new double[l.size() - (l.size() % 2)];
    for (int i = 0; i < a.length; i++) {
      a[i] = l.get(i);
    }
    return a;
  }

  private static Box boxOf(double[] p) {
    if (p.length < 2) {
      return new Box(0, 0, 0, 0);
    }
    double x0 = Double.MAX_VALUE;
    double y0 = Double.MAX_VALUE;
    double x1 = -Double.MAX_VALUE;
    double y1 = -Double.MAX_VALUE;
    for (int i = 0; i + 1 < p.length; i += 2) {
      x0 = Math.min(x0, p[i]);
      x1 = Math.max(x1, p[i]);
      y0 = Math.min(y0, p[i + 1]);
      y1 = Math.max(y1, p[i + 1]);
    }
    return new Box(x0, y0, x1 - x0, y1 - y0);
  }

  /** Normalises a colour: lower case, #rgb expanded, empty and "none" kept as given. */
  String color(String c) {
    if (c == null) {
      return "";
    }
    String s = c.trim().toLowerCase(java.util.Locale.ROOT);
    Matcher g = Pattern.compile("url\\(#([^)]*)\\)").matcher(c.trim());
    if (g.matches()) {
      return gradients.getOrDefault(g.group(1), "gradient(?)");
    }
    if (s.matches("#[0-9a-f]{3}")) {
      s = "#" + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2) + s.charAt(3) + s.charAt(3);
    }
    return s;
  }

  /**
   * Flattens an SVG path into x,y pairs: curves are sampled, arcs are reduced to their end point.
   * Handles absolute and relative commands.
   */
  static double[] flattenPath(String d) {
    List<Double> out = new ArrayList<>();
    Matcher m = PATH_TOKEN.matcher(d == null ? "" : d);
    List<String> toks = new ArrayList<>();
    while (m.find()) {
      toks.add(m.group());
    }
    int i = 0;
    char cmd = 'M';
    double cx = 0;
    double cy = 0;
    double sx = 0;
    double sy = 0;
    while (i < toks.size()) {
      String t = toks.get(i);
      if (Character.isLetter(t.charAt(0))) {
        cmd = t.charAt(0);
        i++;
        if (cmd == 'Z' || cmd == 'z') {
          cx = sx;
          cy = sy;
          out.add(cx);
          out.add(cy);
        }
        continue;
      }
      boolean rel = Character.isLowerCase(cmd);
      char up = Character.toUpperCase(cmd);
      int need =
          switch (up) {
            case 'M', 'L', 'T' -> 2;
            case 'H', 'V' -> 1;
            case 'C' -> 6;
            case 'S', 'Q' -> 4;
            case 'A' -> 7;
            default -> 2;
          };
      if (i + need > toks.size()) {
        break;
      }
      double[] v = new double[need];
      boolean ok = true;
      for (int k = 0; k < need; k++) {
        String tk = toks.get(i + k);
        if (Character.isLetter(tk.charAt(0))) {
          ok = false;
          break;
        }
        v[k] = Double.parseDouble(tk);
      }
      if (!ok) {
        i++;
        continue;
      }
      i += need;
      double ox = rel ? cx : 0;
      double oy = rel ? cy : 0;
      switch (up) {
        case 'M' -> {
          cx = ox + v[0];
          cy = oy + v[1];
          sx = cx;
          sy = cy;
          out.add(cx);
          out.add(cy);
          cmd = rel ? 'l' : 'L';
        }
        case 'L', 'T' -> {
          cx = ox + v[0];
          cy = oy + v[1];
          out.add(cx);
          out.add(cy);
        }
        case 'H' -> {
          cx = ox + v[0];
          out.add(cx);
          out.add(cy);
        }
        case 'V' -> {
          cy = oy + v[0];
          out.add(cx);
          out.add(cy);
        }
        case 'C' -> {
          double[] b = {cx, cy, ox + v[0], oy + v[1], ox + v[2], oy + v[3], ox + v[4], oy + v[5]};
          for (int s = 1; s <= 12; s++) {
            double u = s / 12.0;
            double a0 = Math.pow(1 - u, 3);
            double a1 = 3 * u * Math.pow(1 - u, 2);
            double a2 = 3 * u * u * (1 - u);
            double a3 = u * u * u;
            out.add(a0 * b[0] + a1 * b[2] + a2 * b[4] + a3 * b[6]);
            out.add(a0 * b[1] + a1 * b[3] + a2 * b[5] + a3 * b[7]);
          }
          cx = b[6];
          cy = b[7];
        }
        case 'S' -> {
          cx = ox + v[2];
          cy = oy + v[3];
          out.add(cx);
          out.add(cy);
        }
        case 'Q' -> {
          double[] b = {cx, cy, ox + v[0], oy + v[1], ox + v[2], oy + v[3]};
          for (int s = 1; s <= 8; s++) {
            double u = s / 8.0;
            double a0 = (1 - u) * (1 - u);
            double a1 = 2 * u * (1 - u);
            double a2 = u * u;
            out.add(a0 * b[0] + a1 * b[2] + a2 * b[4]);
            out.add(a0 * b[1] + a1 * b[3] + a2 * b[5]);
          }
          cx = b[4];
          cy = b[5];
        }
        case 'A' -> {
          cx = ox + v[5];
          cy = oy + v[6];
          out.add(cx);
          out.add(cy);
        }
        default -> {
        }
      }
    }
    double[] a = new double[out.size()];
    for (int k = 0; k < a.length; k++) {
      a[k] = out.get(k);
    }
    return a;
  }
}
