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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.style.Color;

/**
 * Reads the SVG of a sprite definition (docs/spec/sprites.md sections 1 to 3). Only {@code path}, {@code circle} and
 * {@code ellipse} elements are drawn; {@code g} carries a transform and a fill, stroke and stroke width down to its
 * shapes; everything else (rect, polygon, text, style, defs...) is skipped without error. The box is
 * {@code ceil(viewBox width) x ceil(viewBox height)}, else {@code ceil(width) x ceil(height)}; an svg with neither
 * cannot be sized and is an error. Input is untrusted: shape and segment counts are bounded.
 */
final class SpriteSvg {

  /** The parse outcome: a sprite, or the reason there is none. */
  record Result(Sprite sprite, String error) {}

  private static final int MAX_SHAPES = 2000;
  private static final int MAX_SEGMENTS = 100_000;
  private static final int MAX_SIZE = 10_000;
  private static final double LIMIT = 1e9;

  private static final Pattern TAG = Pattern.compile(
      "<!--.*?-->|<(/?)([A-Za-z][A-Za-z0-9:_-]*)([^<>]*?)(/?)>", Pattern.DOTALL);
  private static final Pattern ATTR = Pattern.compile("([A-Za-z_:][A-Za-z0-9:_.-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
  private static final Pattern NUM = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");
  private static final Pattern SIZE = Pattern.compile("\\s*([-+]?(?:\\d+\\.?\\d*|\\.\\d+))\\s*(?:px|%)?\\s*");
  private static final Pattern TRANSFORM = Pattern.compile("(translate|scale|rotate|matrix|skewX|skewY)\\s*\\(([^()]*)\\)");
  private static final List<String> SKIPPED = List.of("defs", "symbol", "style", "clippath", "mask", "pattern",
      "marker", "title", "desc", "metadata", "text", "switch", "foreignobject", "lineargradient", "radialgradient",
      "filter");

  private SpriteSvg() {}

  /** An affine transform: x' = a x + c y + e, y' = b x + d y + f. */
  private record Mat(double a, double b, double c, double d, double e, double f) {
    static final Mat ID = new Mat(1, 0, 0, 1, 0, 0);

    /** This transform applied after {@code o}. */
    Mat mul(Mat o) {
      return new Mat(a * o.a + c * o.b, b * o.a + d * o.b, a * o.c + c * o.d, b * o.c + d * o.d,
          a * o.e + c * o.f + e, b * o.e + d * o.f + f);
    }

    double x(double px, double py) {
      return a * px + c * py + e;
    }

    double y(double px, double py) {
      return b * px + d * py + f;
    }

    double scaleX() {
      return Math.hypot(a, b);
    }

    double scaleY() {
      return Math.hypot(c, d);
    }
  }

  /** Inherited paint state down the element stack; {@code null} means "not set here". */
  private record State(Mat m, String fill, String stroke, Double strokeWidth, boolean hidden) {}

  /** Parses {@code svg}, the whole {@code <svg ...>...</svg>} text, into a sprite called {@code name}. */
  static Result parse(String name, String svg) {
    Matcher root = Pattern.compile("<svg\\b([^<>]*)>", Pattern.CASE_INSENSITIVE).matcher(svg);
    if (!root.find()) {
      return new Result(null, "The sprite is not an <svg> element");
    }
    String rootAttrs = root.group(1);
    String wAttr = attr(rootAttrs, "width");
    String hAttr = attr(rootAttrs, "height");
    int w;
    int h;
    double[] vb = viewBox(attr(rootAttrs, "viewbox"));
    if (vb != null) {
      w = size(vb[2]);
      h = size(vb[3]);
    } else {
      Double dw = sizeAttr(wAttr);
      Double dh = sizeAttr(hAttr);
      if (dw == null || dh == null) {
        return new Result(null, "Cannot find the size of the sprite: its <svg> needs a viewBox or a width and height");
      }
      w = size(dw);
      h = size(dh);
    }
    List<Sprite.Shape> shapes = new ArrayList<>();
    int[] segs = {0};
    List<State> stack = new ArrayList<>();
    List<String> names = new ArrayList<>();
    State cur = new State(Mat.ID, null, null, null, false);
    Matcher m = TAG.matcher(svg);
    m.region(root.end(), svg.length());
    while (m.find()) {
      if (m.group(2) == null) {
        continue; // a comment
      }
      boolean close = !m.group(1).isEmpty();
      String tag = m.group(2).toLowerCase(Locale.ROOT);
      String attrs = m.group(3);
      boolean selfClosing = !m.group(4).isEmpty();
      if (close) {
        int i = names.lastIndexOf(tag);
        if (i >= 0) {
          cur = stack.get(i);
          while (names.size() > i) {
            names.remove(names.size() - 1);
            stack.remove(stack.size() - 1);
          }
        }
        if (tag.equals("svg")) {
          break;
        }
        continue;
      }
      State inner = cur;
      if (SKIPPED.contains(tag)) {
        inner = new State(cur.m(), cur.fill(), cur.stroke(), cur.strokeWidth(), true);
      } else if (tag.equals("g")) {
        inner = inherit(cur, attrs, false);
      } else if (!cur.hidden() && shapes.size() < MAX_SHAPES && segs[0] < MAX_SEGMENTS
          && (tag.equals("path") || tag.equals("circle") || tag.equals("ellipse"))) {
        Sprite.Shape s = shape(tag, attrs, inherit(cur, attrs, true), segs);
        if (s != null) {
          shapes.add(s);
        }
      }
      if (!selfClosing) {
        names.add(tag);
        stack.add(cur);
        cur = inner;
      }
    }
    return new Result(new Sprite(name, w, h, shapes), null);
  }

  // ---- size

  private static int size(double v) {
    if (Double.isNaN(v) || v <= 0) {
      return 0;
    }
    return (int) Math.min(MAX_SIZE, Math.ceil(v));
  }

  private static Double sizeAttr(String v) {
    if (v == null) {
      return null;
    }
    Matcher m = SIZE.matcher(v);
    if (!m.matches()) {
      return null;
    }
    try {
      return Double.parseDouble(m.group(1));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static double[] viewBox(String v) {
    if (v == null) {
      return null;
    }
    Matcher n = NUM.matcher(v);
    double[] out = new double[4];
    for (int i = 0; i < 4; i++) {
      if (!n.find()) {
        return null;
      }
      out[i] = Double.parseDouble(n.group());
    }
    return out;
  }

  // ---- attributes and paint

  private static String attr(String attrs, String name) {
    Matcher m = ATTR.matcher(attrs);
    String found = null;
    while (m.find()) {
      if (m.group(1).equalsIgnoreCase(name)) {
        found = m.group(2) != null ? m.group(2) : m.group(3);
      }
    }
    return found;
  }

  /** The value of a presentation property: the {@code style} declaration wins over the attribute. */
  private static String prop(String attrs, String name) {
    String style = attr(attrs, "style");
    if (style != null) {
      String found = null;
      for (String decl : style.split(";")) {
        int c = decl.indexOf(':');
        if (c > 0 && decl.substring(0, c).strip().equalsIgnoreCase(name)) {
          found = decl.substring(c + 1).strip();
        }
      }
      if (found != null) {
        return found;
      }
    }
    String a = attr(attrs, name);
    return a == null ? null : a.strip();
  }

  /** The state inside an element: its transform composed and its fill, stroke and stroke width resolved. */
  private static State inherit(State parent, String attrs, boolean shape) {
    String fill = parent.fill();
    String stroke = parent.stroke();
    Double sw = parent.strokeWidth();
    String f = prop(attrs, "fill");
    if (f != null) {
      fill = paint(f, shape);
    }
    String s = prop(attrs, "stroke");
    if (s != null) {
      stroke = paint(s, shape);
    }
    String w = prop(attrs, "stroke-width");
    if (w != null) {
      Matcher n = NUM.matcher(w);
      if (n.lookingAt()) {
        sw = Double.parseDouble(n.group());
      }
    }
    Mat m = parent.m();
    String t = attr(attrs, "transform");
    if (t != null) {
      m = m.mul(transform(t));
    }
    return new State(m, fill, stroke, sw, parent.hidden());
  }

  /**
   * A fill or stroke value as the output colour: {@code none}, a colour normalised ({@code #F00}), or null for a value
   * that means nothing here. {@code currentColor} on a shape is white (spec/sprites.md 3.4); a reference such as
   * {@code url(#g)} is not honoured.
   */
  private static String paint(String v, boolean shape) {
    String t = v.strip();
    if (t.equalsIgnoreCase("none")) {
      return Sprite.NONE;
    }
    if (t.equalsIgnoreCase("currentcolor")) {
      return shape ? "#FFF" : null;
    }
    if (t.startsWith("url(") || t.isEmpty()) {
      return null;
    }
    return Color.parse(t).map(Color::toSvg).orElse(null);
  }

  // ---- transforms

  private static Mat transform(String list) {
    Mat out = Mat.ID;
    Matcher m = TRANSFORM.matcher(list);
    while (m.find()) {
      List<Double> a = new ArrayList<>();
      Matcher n = NUM.matcher(m.group(2));
      while (n.find()) {
        a.add(Double.parseDouble(n.group()));
      }
      Mat t = switch (m.group(1)) {
        case "translate" -> a.isEmpty() ? Mat.ID : new Mat(1, 0, 0, 1, a.get(0), a.size() > 1 ? a.get(1) : 0);
        case "scale" -> a.isEmpty() ? Mat.ID
            : new Mat(a.get(0), 0, 0, a.size() > 1 ? a.get(1) : a.get(0), 0, 0);
        case "rotate" -> rotate(a);
        case "matrix" -> a.size() == 6 ? new Mat(a.get(0), a.get(1), a.get(2), a.get(3), a.get(4), a.get(5)) : Mat.ID;
        case "skewX" -> a.isEmpty() ? Mat.ID : new Mat(1, 0, Math.tan(Math.toRadians(a.get(0))), 1, 0, 0);
        default -> a.isEmpty() ? Mat.ID : new Mat(1, Math.tan(Math.toRadians(a.get(0))), 0, 1, 0, 0);
      };
      out = out.mul(t);
    }
    return out;
  }

  private static Mat rotate(List<Double> a) {
    if (a.isEmpty()) {
      return Mat.ID;
    }
    double r = Math.toRadians(a.get(0));
    double cos = Math.cos(r);
    double sin = Math.sin(r);
    Mat rot = new Mat(cos, sin, -sin, cos, 0, 0);
    if (a.size() < 3) {
      return rot;
    }
    double cx = a.get(1);
    double cy = a.get(2);
    return new Mat(1, 0, 0, 1, cx, cy).mul(rot).mul(new Mat(1, 0, 0, 1, -cx, -cy));
  }

  // ---- shapes

  private static Sprite.Shape shape(String tag, String attrs, State st, int[] segCount) {
    Mat m = st.m();
    List<SvgPath.Seg> segs;
    boolean circle = false;
    double cx = 0;
    double cy = 0;
    double r = 0;
    switch (tag) {
      case "path" -> {
        String d = attr(attrs, "d");
        if (d == null) {
          return null;
        }
        segs = transformed(SvgPath.parse(d), m);
      }
      case "circle" -> {
        cx = number(attrs, "cx");
        cy = number(attrs, "cy");
        r = number(attrs, "r");
        if (!(r > 0)) {
          return null;
        }
        circle = true;
        segs = List.of();
        double rr = r * (m.scaleX() + m.scaleY()) / 2;
        double ox = m.x(cx, cy);
        double oy = m.y(cx, cy);
        cx = ox;
        cy = oy;
        r = rr;
      }
      default -> {
        double ex = number(attrs, "cx");
        double ey = number(attrs, "cy");
        double rx = number(attrs, "rx");
        double ry = number(attrs, "ry");
        if (!(rx > 0) || !(ry > 0)) {
          return null;
        }
        segs = transformed(ellipse(ex, ey, rx, ry), m);
      }
    }
    segCount[0] += segs.size();
    if (!circle && segs.isEmpty() || !finite(segs) || circle && !(Math.abs(cx) < LIMIT && Math.abs(cy) < LIMIT
        && Math.abs(r) < LIMIT)) {
      return null;
    }
    return new Sprite.Shape(segs, circle, cx, cy, r, st.fill(), st.stroke() == null || st.stroke().equals(Sprite.NONE)
        ? null : st.stroke(), st.strokeWidth() == null ? Double.NaN : st.strokeWidth());
  }

  private static double number(String attrs, String name) {
    String v = attr(attrs, name);
    if (v == null) {
      return 0;
    }
    Matcher n = NUM.matcher(v);
    return n.lookingAt() ? Double.parseDouble(n.group()) : 0;
  }

  /** An ellipse as four arcs from its left point: top, right, bottom, left (spec/sprites.md 3.1). */
  private static List<SvgPath.Seg> ellipse(double cx, double cy, double rx, double ry) {
    List<SvgPath.Seg> out = new ArrayList<>();
    out.add(new SvgPath.Seg('M', new double[] {cx - rx, cy}));
    out.add(new SvgPath.Seg('A', new double[] {rx, ry, 0, 0, 1, cx, cy - ry}));
    out.add(new SvgPath.Seg('A', new double[] {rx, ry, 0, 0, 1, cx + rx, cy}));
    out.add(new SvgPath.Seg('A', new double[] {rx, ry, 0, 0, 1, cx, cy + ry}));
    out.add(new SvgPath.Seg('A', new double[] {rx, ry, 0, 0, 1, cx - rx, cy}));
    return out;
  }

  private static List<SvgPath.Seg> transformed(List<SvgPath.Seg> in, Mat m) {
    if (m.equals(Mat.ID)) {
      return in;
    }
    List<SvgPath.Seg> out = new ArrayList<>(in.size());
    for (SvgPath.Seg g : in) {
      double[] a = g.a();
      double[] b = new double[a.length];
      if (g.op() == 'A') {
        b[0] = a[0] * m.scaleX();
        b[1] = a[1] * m.scaleY();
        b[2] = a[2] + Math.toDegrees(Math.atan2(m.b(), m.a()));
        b[3] = a[3];
        b[4] = m.a() * m.d() - m.b() * m.c() < 0 ? 1 - a[4] : a[4];
        b[5] = m.x(a[5], a[6]);
        b[6] = m.y(a[5], a[6]);
      } else {
        for (int i = 0; i < a.length; i += 2) {
          b[i] = m.x(a[i], a[i + 1]);
          b[i + 1] = m.y(a[i], a[i + 1]);
        }
      }
      out.add(new SvgPath.Seg(g.op(), b));
    }
    return out;
  }

  private static boolean finite(List<SvgPath.Seg> segs) {
    for (SvgPath.Seg g : segs) {
      for (double v : g.a()) {
        if (Double.isNaN(v) || Math.abs(v) > LIMIT) {
          return false;
        }
      }
    }
    return true;
  }
}
