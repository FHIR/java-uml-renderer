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
package org.hl7.fhir.uml.graph;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.layout.Coord;

/** Drawing helpers the graph-family renderers share with the class renderer: arrow heads, edge paths, numbers. */
public final class GraphDraw {

  private GraphDraw() {
  }

  /**
   * The five-point arrow head (length 9, half width 4, notch 5 back: state.md section 5) whose tip is {@code tip} and
   * which points along the unit vector {@code (ux, uy)}.
   */
  public static Polygon arrowHead(Coord tip, double ux, double uy, Paint colour, double width) {
    double nx = -uy;
    double ny = ux;
    double tx = tip.x();
    double ty = tip.y();
    return poly(colour, Stroke.of(colour, width).mitred(), tx, ty, tx - 9 * ux + 4 * nx, ty - 9 * uy + 4 * ny,
        tx - 5 * ux, ty - 5 * uy, tx - 9 * ux - 4 * nx, ty - 9 * uy - 4 * ny);
  }

  /** A closed polygon through the points (the first repeated at the end), rounded to three decimals. */
  public static Polygon poly(Paint fill, Stroke s, double... xy) {
    List<Point> pts = new ArrayList<>();
    for (int i = 0; i + 1 < xy.length; i += 2) {
      pts.add(new Point(round(xy[i]), round(xy[i + 1])));
    }
    pts.add(pts.get(0));
    return new Polygon(pts, fill, s);
  }

  /** The cubic path of an edge route. */
  public static PathData path(List<Coord> path) {
    PathData pd = new PathData();
    pd.moveTo(path.get(0).x(), path.get(0).y());
    for (int k = 1; k + 2 < path.size(); k += 3) {
      pd.cubicTo(path.get(k).x(), path.get(k).y(), path.get(k + 1).x(), path.get(k + 1).y(), path.get(k + 2).x(),
          path.get(k + 2).y());
    }
    return pd;
  }

  /** The oracle's numbered id: {@code ent0007}. */
  public static String ent(Integer n) {
    return String.format(java.util.Locale.ROOT, "ent%04d", n == null ? 0 : n);
  }

  /** The point of {@code from}'s outline facing {@code to}. */
  public static Coord border(Box from, Box to) {
    double cx = to.centerX();
    double cy = to.centerY();
    if (to.x() >= from.right()) {
      return new Coord(from.right(), clamp(cy, from.y(), from.bottom()));
    }
    if (to.right() <= from.x()) {
      return new Coord(from.x(), clamp(cy, from.y(), from.bottom()));
    }
    if (to.y() >= from.bottom()) {
      return new Coord(clamp(cx, from.x(), from.right()), from.bottom());
    }
    return new Coord(clamp(cx, from.x(), from.right()), from.y());
  }

  /** {@code v} limited to {@code [lo, hi]}. */
  public static double clamp(double v, double lo, double hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  private static double round(double v) {
    return Math.round(v * 1000) / 1000.0;
  }
}
