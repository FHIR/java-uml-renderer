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

import java.util.ArrayList;
import java.util.List;

import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;

/** Translation of the display-list elements the shape builders produce. */
public final class Moves {

  private Moves() {
  }

  /** The element moved by {@code (dx, dy)}. Elements of kinds the shape builders do not produce are returned as is. */
  public static Element by(Element e, double dx, double dy) {
    if (dx == 0 && dy == 0) {
      return e;
    }
    if (e instanceof Rect r) {
      return new Rect(r.x() + dx, r.y() + dy, r.width(), r.height(), r.rx(), r.ry(), r.fill(), r.stroke(),
          r.fillOpacity());
    }
    if (e instanceof Ellipse el) {
      return new Ellipse(el.cx() + dx, el.cy() + dy, el.rx(), el.ry(), el.fill(), el.stroke());
    }
    if (e instanceof Line l) {
      return new Line(l.x1() + dx, l.y1() + dy, l.x2() + dx, l.y2() + dy, l.stroke());
    }
    if (e instanceof Polygon p) {
      List<Point> pts = new ArrayList<>();
      for (Point q : p.points()) {
        pts.add(new Point(q.x() + dx, q.y() + dy));
      }
      return new Polygon(pts, p.fill(), p.stroke());
    }
    if (e instanceof PathShape ps) {
      PathData d = new PathData();
      for (PathData.Command c : ps.data().commands()) {
        double[] a = c.args();
        switch (c.letter()) {
          case 'M' -> d.moveTo(a[0] + dx, a[1] + dy);
          case 'L' -> d.lineTo(a[0] + dx, a[1] + dy);
          case 'C' -> d.cubicTo(a[0] + dx, a[1] + dy, a[2] + dx, a[3] + dy, a[4] + dx, a[5] + dy);
          case 'Q' -> d.quadTo(a[0] + dx, a[1] + dy, a[2] + dx, a[3] + dy);
          case 'A' -> d.arcTo(a[0], a[1], a[2], a[3] != 0, a[4] != 0, a[5] + dx, a[6] + dy);
          default -> d.close();
        }
      }
      return new PathShape(d, ps.fill(), ps.stroke());
    }
    if (e instanceof org.hl7.fhir.uml.draw.ImageShape im) {
      return new org.hl7.fhir.uml.draw.ImageShape(im.x() + dx, im.y() + dy, im.width(), im.height(), im.href());
    }
    if (e instanceof org.hl7.fhir.uml.draw.Shadowed sh) {
      return new org.hl7.fhir.uml.draw.Shadowed(by(sh.shape(), dx, dy));
    }
    return e;
  }
}
