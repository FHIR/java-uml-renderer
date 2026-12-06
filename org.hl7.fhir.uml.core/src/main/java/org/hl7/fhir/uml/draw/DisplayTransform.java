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
package org.hl7.fhir.uml.draw;

import java.util.ArrayList;
import java.util.List;

/**
 * Whole-list transformations of a display list: translation and uniform scaling. The oracle bakes a
 * {@code scale} command into the numbers (coordinates, sizes, stroke widths, font sizes and text
 * lengths all change; there is no {@code transform} attribute), so scaling here rewrites every
 * element the same way.
 */
public final class DisplayTransform {

  private DisplayTransform() {}

  /** The elements moved by {@code (dx, dy)}. */
  public static List<Element> translate(List<Element> elements, double dx, double dy) {
    List<Element> out = new ArrayList<>(elements.size());
    for (Element e : elements) {
      out.add(move(e, dx, dy));
    }
    return out;
  }

  /** The elements scaled by {@code f} about the origin; stroke widths and font sizes scale too. */
  public static List<Element> scale(List<Element> elements, double f) {
    List<Element> out = new ArrayList<>(elements.size());
    for (Element e : elements) {
      out.add(grow(e, f));
    }
    return out;
  }

  private static Element move(Element e, double dx, double dy) {
    if (e instanceof Rect r) {
      return new Rect(r.x() + dx, r.y() + dy, r.width(), r.height(), r.rx(), r.ry(), r.fill(),
          r.stroke(), r.fillOpacity());
    } else if (e instanceof Line l) {
      return new Line(l.x1() + dx, l.y1() + dy, l.x2() + dx, l.y2() + dy, l.stroke());
    } else if (e instanceof Polygon p) {
      List<Point> pts = new ArrayList<>();
      for (Point q : p.points()) {
        pts.add(new Point(q.x() + dx, q.y() + dy));
      }
      return new Polygon(pts, p.fill(), p.stroke());
    } else if (e instanceof Ellipse el) {
      return new Ellipse(el.cx() + dx, el.cy() + dy, el.rx(), el.ry(), el.fill(), el.stroke());
    } else if (e instanceof PathShape s) {
      return new PathShape(mapPath(s.data(), dx, dy, 1), s.fill(), s.stroke());
    } else if (e instanceof ImageShape im) {
      return new ImageShape(im.x() + dx, im.y() + dy, im.width(), im.height(), im.href());
    } else if (e instanceof TextRun t) {
      return new TextRun(t.x() + dx, t.y() + dy, t.text(), t.fontFamily(), t.fontSize(), t.fill(),
          t.bold(), t.italic(), t.decoration(), t.textLength(), t.background());
    } else if (e instanceof Group g) {
      return new Group(g.markers(), g.tooltip(), translate(g.children(), dx, dy));
    } else if (e instanceof Anchor a) {
      return new Anchor(a.href(), a.tooltip(), a.target(), translate(a.children(), dx, dy));
    } else if (e instanceof Shadowed s) {
      return new Shadowed(move(s.shape(), dx, dy));
    }
    return e;
  }

  private static Element grow(Element e, double f) {
    if (e instanceof Rect r) {
      return new Rect(r.x() * f, r.y() * f, r.width() * f, r.height() * f, r.rx() * f, r.ry() * f,
          r.fill(), stroke(r.stroke(), f), r.fillOpacity());
    } else if (e instanceof Line l) {
      return new Line(l.x1() * f, l.y1() * f, l.x2() * f, l.y2() * f, stroke(l.stroke(), f));
    } else if (e instanceof Polygon p) {
      List<Point> pts = new ArrayList<>();
      for (Point q : p.points()) {
        pts.add(new Point(q.x() * f, q.y() * f));
      }
      return new Polygon(pts, p.fill(), stroke(p.stroke(), f));
    } else if (e instanceof Ellipse el) {
      return new Ellipse(el.cx() * f, el.cy() * f, el.rx() * f, el.ry() * f, el.fill(),
          stroke(el.stroke(), f));
    } else if (e instanceof PathShape s) {
      return new PathShape(mapPath(s.data(), 0, 0, f), s.fill(), stroke(s.stroke(), f));
    } else if (e instanceof ImageShape im) {
      return new ImageShape(im.x() * f, im.y() * f, im.width() * f, im.height() * f, im.href());
    } else if (e instanceof TextRun t) {
      return new TextRun(t.x() * f, t.y() * f, t.text(), t.fontFamily(), t.fontSize() * f, t.fill(),
          t.bold(), t.italic(), t.decoration(), t.textLength() * f, t.background());
    } else if (e instanceof Group g) {
      return new Group(g.markers(), g.tooltip(), scale(g.children(), f));
    } else if (e instanceof Anchor a) {
      return new Anchor(a.href(), a.tooltip(), a.target(), scale(a.children(), f));
    } else if (e instanceof Shadowed s) {
      return new Shadowed(grow(s.shape(), f));
    }
    return e;
  }

  private static Stroke stroke(Stroke s, double f) {
    if (s == null) {
      return null;
    }
    double[] dash = s.dash();
    double[] d = new double[dash.length];
    for (int i = 0; i < dash.length; i++) {
      d[i] = dash[i] * f;
    }
    return new Stroke(s.paint(), s.width() * f, d, s.miterJoin());
  }

  /** Scales by {@code f}, then translates (arc radii only scale; flags and rotation stay). */
  private static PathData mapPath(PathData data, double dx, double dy, double f) {
    PathData out = new PathData();
    for (PathData.Command c : data.commands()) {
      double[] a = c.args();
      switch (c.letter()) {
        case 'M':
          out.moveTo(a[0] * f + dx, a[1] * f + dy);
          break;
        case 'L':
          out.lineTo(a[0] * f + dx, a[1] * f + dy);
          break;
        case 'C':
          out.cubicTo(a[0] * f + dx, a[1] * f + dy, a[2] * f + dx, a[3] * f + dy, a[4] * f + dx,
              a[5] * f + dy);
          break;
        case 'Q':
          out.quadTo(a[0] * f + dx, a[1] * f + dy, a[2] * f + dx, a[3] * f + dy);
          break;
        case 'A':
          out.arcTo(a[0] * f, a[1] * f, a[2], a[3] != 0, a[4] != 0, a[5] * f + dx, a[6] * f + dy);
          break;
        default:
          out.close();
          break;
      }
    }
    return out;
  }
}
