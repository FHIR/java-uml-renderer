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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;

/**
 * Reads the SVG of a sprite definition (docs/spec/sprites.md sections 1 to 3). Only {@code path}, {@code circle} and
 * {@code ellipse} elements are drawn; {@code g} carries a transform and a fill, stroke and stroke width down to its
 * shapes; everything else (rect, polygon, text, style, defs...) is skipped without error. The box is
 * {@code ceil(viewBox width) x ceil(viewBox height)}, else {@code ceil(width) x ceil(height)}; an svg with neither
 * cannot be sized and is an error.
 *
 * <p>
 * Input is untrusted (decision 1317): the text is read in one linear pass (no backtracking pattern runs over input
 * of unbounded length), shape, segment and nesting counts are bounded, and a sprite over a bound is an error, not a
 * truncated drawing. The bounds come from the {@link SpriteSet.Budget} of the diagram.
 */
final class SpriteMarkupReader {

  /** The parse outcome: a sprite, or the reason there is none. */
  record Result(Sprite sprite, String error) {}

  /** The most shapes one sprite may draw. */
  static final int MAX_SHAPES = 2000;
  /** The most path segments one sprite may hold (also bounded by the diagram's remaining budget). */
  static final int MAX_SEGMENTS = 100_000;
  /** The largest box side, in sprite units. */
  static final int MAX_SIZE = 10_000;
  private static final double LIMIT = 1e9;

  private static final Pattern ROOT = Regex.compile("<svg\\b([^<>]*+)>", Pattern.CASE_INSENSITIVE);
  /** A whole number, possessive: a failing match never retries shorter digit runs. */
  private static final Pattern NUM = Regex.compile("[-+]?+(?:\\d++(?:\\.\\d*+)?+|\\.\\d++)(?:[eE][-+]?+\\d++)?+");
  private static final Pattern SIZE = Regex.compile("([-+]?+(?:\\d++(?:\\.\\d*+)?+|\\.\\d++))\\s*+(?:px|%)?+");
  private static final Pattern TRANSFORM = Regex.compile("(translate|scale|rotate|matrix|skewX|skewY)\\s*+\\(([^()]*+)\\)");
  private static final List<String> SKIPPED = List.of("defs", "symbol", "style", "clippath", "mask", "pattern",
      "marker", "title", "desc", "metadata", "text", "switch", "foreignobject", "lineargradient", "radialgradient",
      "filter");
  /** How many tags are read between two looks at the clock. */
  private static final int CLOCK_EVERY = 256;

  private SpriteMarkupReader() {}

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

  /** The attributes of one tag (names lower-cased, the last of a repeated name wins) and its style declarations. */
  private static final class Attrs {
    private final Map<String, String> attr = new HashMap<>();
    private Map<String, String> style;

    /** Reads {@code name="value"} and {@code name='value'} pairs in one pass; anything else is skipped. */
    Attrs(String s) {
      int n = s.length();
      int i = 0;
      while (i < n) {
        char c = s.charAt(i);
        if (!nameStart(c)) {
          i++;
          continue;
        }
        int b = i;
        while (i < n && nameChar(s.charAt(i))) {
          i++;
        }
        String name = s.substring(b, i).toLowerCase(Locale.ROOT);
        int j = i;
        while (j < n && Character.isWhitespace(s.charAt(j))) {
          j++;
        }
        if (j >= n || s.charAt(j) != '=') {
          continue;
        }
        j++;
        while (j < n && Character.isWhitespace(s.charAt(j))) {
          j++;
        }
        if (j >= n || s.charAt(j) != '"' && s.charAt(j) != '\'') {
          i = j;
          continue;
        }
        int close = s.indexOf(s.charAt(j), j + 1);
        if (close < 0) {
          return;
        }
        attr.put(name, s.substring(j + 1, close));
        i = close + 1;
      }
    }

    private static boolean nameStart(char c) {
      return c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c == '_' || c == ':';
    }

    private static boolean nameChar(char c) {
      return nameStart(c) || c >= '0' && c <= '9' || c == '.' || c == '-';
    }

    String get(String name) {
      return attr.get(name);
    }

    /** The value of a presentation property: the {@code style} declaration wins over the attribute. */
    String prop(String name) {
      if (style == null) {
        style = new HashMap<>();
        String st = attr.get("style");
        if (st != null) {
          for (String decl : Regex.split(st, ";")) {
            int c = decl.indexOf(':');
            if (c > 0) {
              style.put(decl.substring(0, c).strip().toLowerCase(Locale.ROOT), decl.substring(c + 1).strip());
            }
          }
        }
      }
      String found = style.get(name);
      if (found != null) {
        return found;
      }
      String a = attr.get(name);
      return a == null ? null : a.strip();
    }
  }

  /**
   * Parses {@code svg}, the whole {@code <svg ...>...</svg>} text, into a sprite called {@code name}, within the
   * bounds and the clock of {@code budget}.
   */
  static Result parse(String name, String svg, SpriteSet.Budget budget) {
    Matcher root = Regex.on(ROOT, svg);
    if (!root.find()) {
      return new Result(null, "The sprite is not an <svg> element");
    }
    Attrs rootAttrs = new Attrs(root.group(1));
    int w;
    int h;
    double[] vb = viewBox(rootAttrs.get("viewbox"));
    if (vb != null) {
      w = size(vb[2]);
      h = size(vb[3]);
    } else {
      Double dw = sizeAttr(rootAttrs.get("width"));
      Double dh = sizeAttr(rootAttrs.get("height"));
      if (dw == null || dh == null) {
        return new Result(null, "Cannot find the size of the sprite: its <svg> needs a viewBox or a width and height");
      }
      w = size(dw);
      h = size(dh);
    }
    if (w < 0 || h < 0) {
      return new Result(null, "The sprite is too large (more than " + MAX_SIZE + " units)");
    }
    List<Sprite.Shape> shapes = new ArrayList<>();
    int[] segs = {0};
    List<State> stack = new ArrayList<>();
    List<String> names = new ArrayList<>();
    State cur = new State(Mat.ID, null, null, null, false);
    int n = svg.length();
    int pos = root.end();
    int tags = 0;
    while (pos < n) {
      int lt = svg.indexOf('<', pos);
      if (lt < 0) {
        break;
      }
      if (svg.startsWith("<!--", lt)) {
        int e = svg.indexOf("-->", lt + 4);
        if (e < 0) {
          break; // an unclosed comment runs to the end
        }
        pos = e + 3;
        continue;
      }
      int p = lt + 1;
      boolean close = p < n && svg.charAt(p) == '/';
      if (close) {
        p++;
      }
      if (p >= n || !tagStart(svg.charAt(p))) {
        pos = lt + 1;
        continue;
      }
      int ns = p;
      while (p < n && tagChar(svg.charAt(p))) {
        p++;
      }
      int q = p;
      while (q < n && svg.charAt(q) != '<' && svg.charAt(q) != '>') {
        q++;
      }
      if (q >= n) {
        break; // no more tag ends
      }
      if (svg.charAt(q) == '<') {
        pos = q; // this was not a tag
        continue;
      }
      pos = q + 1;
      if (++tags % CLOCK_EVERY == 0 && budget.timeUp()) {
        return new Result(null, "The layout time budget was exceeded");
      }
      String tag = svg.substring(ns, p).toLowerCase(Locale.ROOT);
      boolean selfClosing = q > p && svg.charAt(q - 1) == '/';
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
      boolean drawn = tag.equals("path") || tag.equals("circle") || tag.equals("ellipse");
      if (SKIPPED.contains(tag)) {
        inner = new State(cur.m(), cur.fill(), cur.stroke(), cur.strokeWidth(), true);
      } else if (tag.equals("g") || drawn && !cur.hidden()) {
        Attrs attrs = new Attrs(svg.substring(p, selfClosing ? q - 1 : q));
        if (tag.equals("g")) {
          inner = inherit(cur, attrs, false);
        } else {
          if (shapes.size() >= MAX_SHAPES) {
            return new Result(null, "The sprite has too many shapes (the limit is " + MAX_SHAPES + ")");
          }
          Sprite.Shape s = shape(tag, attrs, inherit(cur, attrs, true), segs, budget);
          if (s == null && segs[0] < 0) {
            return new Result(null, "The sprite is too complex (more than " + Math.min(MAX_SEGMENTS,
                budget.remaining()) + " path segments)");
          }
          if (s != null) {
            shapes.add(s);
          }
        }
      }
      if (!selfClosing) {
        if (names.size() >= budget.maxDepth()) {
          return new Result(null, "The sprite is nested too deeply (the limit is " + budget.maxDepth() + ")");
        }
        names.add(tag);
        stack.add(cur);
        cur = inner;
      }
    }
    if (!budget.charge(1 + shapes.size() + segs[0])) {
      return new Result(null, "The sprites of the diagram are too complex (more than " + budget.limit()
          + " shapes and path segments in all)");
    }
    return new Result(new Sprite(name, w, h, shapes), null);
  }

  private static boolean tagStart(char c) {
    return c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z';
  }

  private static boolean tagChar(char c) {
    return tagStart(c) || c >= '0' && c <= '9' || c == ':' || c == '_' || c == '-';
  }

  // ---- size

  /** A box side: whole units, 0 for a non-positive value, -1 for one over {@link #MAX_SIZE}. */
  private static int size(double v) {
    if (Double.isNaN(v) || v <= 0) {
      return 0;
    }
    return v > MAX_SIZE ? -1 : (int) Math.ceil(v);
  }

  private static Double sizeAttr(String v) {
    if (v == null) {
      return null;
    }
    Matcher m = Regex.on(SIZE, v.strip());
    if (!m.matches()) {
      return null;
    }
    double d = Double.parseDouble(m.group(1));
    return Double.isFinite(d) ? d : null;
  }

  /** The four finite numbers of a viewBox, separated by blanks or commas and nothing else; null when it is not one. */
  private static double[] viewBox(String v) {
    if (v == null) {
      return null;
    }
    String[] parts = Regex.split(v.strip(), "[\\s,]++", -1);
    if (parts.length != 4) {
      return null;
    }
    double[] out = new double[4];
    for (int i = 0; i < 4; i++) {
      if (!Regex.on(NUM, parts[i]).matches()) {
        return null;
      }
      out[i] = Double.parseDouble(parts[i]);
      if (!Double.isFinite(out[i])) {
        return null;
      }
    }
    return out;
  }

  // ---- attributes and paint

  /** The state inside an element: its transform composed and its fill, stroke and stroke width resolved. */
  private static State inherit(State parent, Attrs attrs, boolean shape) {
    String fill = parent.fill();
    String stroke = parent.stroke();
    Double sw = parent.strokeWidth();
    String f = attrs.prop("fill");
    if (f != null) {
      fill = paint(f, shape);
    }
    String s = attrs.prop("stroke");
    if (s != null) {
      stroke = paint(s, shape);
    }
    String w = attrs.prop("stroke-width");
    if (w != null) {
      Matcher n = Regex.on(NUM, w);
      if (n.lookingAt()) {
        double v = Double.parseDouble(n.group());
        if (Double.isFinite(v)) {
          sw = v;
        }
      }
    }
    Mat m = parent.m();
    String t = attrs.get("transform");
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
    Matcher m = Regex.on(TRANSFORM, list);
    while (m.find()) {
      List<Double> a = new ArrayList<>();
      Matcher n = Regex.on(NUM, m.group(2));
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

  /**
   * The shape of a {@code path}, {@code circle} or {@code ellipse} tag; null when it draws nothing. {@code segCount[0]}
   * grows by the segments kept and is set to -1 when the sprite goes over its segment bound.
   */
  private static Sprite.Shape shape(String tag, Attrs attrs, State st, int[] segCount, SpriteSet.Budget budget) {
    int room = Math.max(0, Math.min(MAX_SEGMENTS, budget.remaining()) - segCount[0]);
    Mat m = st.m();
    List<PathSegments.Seg> segs;
    boolean circle = false;
    double cx = 0;
    double cy = 0;
    double r = 0;
    switch (tag) {
      case "path" -> {
        String d = attrs.get("d");
        if (d == null) {
          return null;
        }
        List<PathSegments.Seg> raw = PathSegments.parse(d, room);
        if (raw.size() > room) {
          segCount[0] = -1;
          return null;
        }
        segs = transformed(raw, m);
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
    if (segs.size() > room) {
      segCount[0] = -1;
      return null;
    }
    segCount[0] += segs.size();
    if (!circle && segs.isEmpty() || !finite(segs) || circle && !(Math.abs(cx) < LIMIT && Math.abs(cy) < LIMIT
        && Math.abs(r) < LIMIT)) {
      return null;
    }
    return new Sprite.Shape(segs, circle, cx, cy, r, st.fill(), st.stroke() == null || st.stroke().equals(Sprite.NONE)
        ? null : st.stroke(), st.strokeWidth() == null ? Double.NaN : st.strokeWidth());
  }

  private static double number(Attrs attrs, String name) {
    String v = attrs.get(name);
    if (v == null) {
      return 0;
    }
    Matcher n = Regex.on(NUM, v);
    return n.lookingAt() ? Double.parseDouble(n.group()) : 0;
  }

  /** An ellipse as four arcs from its left point: top, right, bottom, left (spec/sprites.md 3.1). */
  private static List<PathSegments.Seg> ellipse(double cx, double cy, double rx, double ry) {
    List<PathSegments.Seg> out = new ArrayList<>();
    out.add(new PathSegments.Seg('M', new double[] {cx - rx, cy}));
    out.add(new PathSegments.Seg('A', new double[] {rx, ry, 0, 0, 1, cx, cy - ry}));
    out.add(new PathSegments.Seg('A', new double[] {rx, ry, 0, 0, 1, cx + rx, cy}));
    out.add(new PathSegments.Seg('A', new double[] {rx, ry, 0, 0, 1, cx, cy + ry}));
    out.add(new PathSegments.Seg('A', new double[] {rx, ry, 0, 0, 1, cx - rx, cy}));
    return out;
  }

  private static List<PathSegments.Seg> transformed(List<PathSegments.Seg> in, Mat m) {
    if (m.equals(Mat.ID)) {
      return in;
    }
    List<PathSegments.Seg> out = new ArrayList<>(in.size());
    for (PathSegments.Seg g : in) {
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
      out.add(new PathSegments.Seg(g.op(), b));
    }
    return out;
  }

  private static boolean finite(List<PathSegments.Seg> segs) {
    for (PathSegments.Seg g : segs) {
      for (double v : g.a()) {
        if (Double.isNaN(v) || Math.abs(v) > LIMIT) {
          return false;
        }
      }
    }
    return true;
  }
}
