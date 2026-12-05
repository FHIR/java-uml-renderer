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
package org.hl7.fhir.uml.layout;

import java.util.ArrayList;
import java.util.List;

/** Plane geometry used by routing: shape clipping, segment tests, Bezier sampling and spline fitting. */
final class Geometry {

  private Geometry() {}

  /**
   * Where the ray from the centre of {@code b} towards {@code (tx, ty)} leaves the shape outline. If the target is the
   * centre itself, the bottom middle is returned.
   */
  static Coord clip(Box b, NodeShape shape, double tx, double ty) {
    if (shape == NodeShape.JUNCTION_BAR) {
      // LTR is transposed here: the ink uses the first half of the rank-axis slot.
      b = new Box(b.x(), b.y(), b.width(), b.height() / 2);
    }
    double cx = b.centerX();
    double cy = b.centerY();
    double dx = tx - cx;
    double dy = ty - cy;
    double a = shape == NodeShape.PORT ? Math.min(b.width() / 2, 6) : b.width() / 2;
    double c = shape == NodeShape.PORT ? Math.min(b.height() / 2, 6) : b.height() / 2;
    if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
      return new Coord(cx, b.bottom());
    }
    double t;
    switch (shape) {
      case ELLIPSE -> {
        double q = (a == 0 ? 0 : (dx / a) * (dx / a)) + (c == 0 ? 0 : (dy / c) * (dy / c));
        t = q <= 0 ? 0 : 1 / Math.sqrt(q);
      }
      case DIAMOND -> {
        double q = (a == 0 ? 0 : Math.abs(dx) / a) + (c == 0 ? 0 : Math.abs(dy) / c);
        t = q <= 0 ? 0 : 1 / q;
      }
      default -> {
        double tx1 = Math.abs(dx) < 1e-12 ? Double.POSITIVE_INFINITY : a / Math.abs(dx);
        double ty1 = Math.abs(dy) < 1e-12 ? Double.POSITIVE_INFINITY : c / Math.abs(dy);
        t = Math.min(tx1, ty1);
        if (Double.isInfinite(t)) {
          t = 0;
        }
      }
    }
    return new Coord(cx + t * dx, cy + t * dy);
  }

  /** Extremum on the drawing's horizontal axis, evaluated at cubic endpoints and derivative roots. */
  static double xExtreme(List<Coord> path, boolean transposed, boolean right) {
    double sign = right ? -1 : 1;
    double best = Double.POSITIVE_INFINITY;
    for (int k = 0; k + 3 < path.size(); k += 3) {
      double p0 = sign * horizontal(path.get(k), transposed);
      double p1 = sign * horizontal(path.get(k + 1), transposed);
      double p2 = sign * horizontal(path.get(k + 2), transposed);
      double p3 = sign * horizontal(path.get(k + 3), transposed);
      best = Math.min(best, Math.min(p0, p3));
      if (p1 >= best && p2 >= best) {
        continue; // the control hull cannot extend beyond the best value
      }
      double a = p3 - 3 * p2 + 3 * p1 - p0;
      double b = 2 * (p2 - 2 * p1 + p0);
      double c = p1 - p0;
      if (Math.abs(a) < 1e-9) {
        if (Math.abs(b) >= 1e-9) {
          best = cubicAtRoot(best, p0, p1, p2, p3, -c / b);
        }
      } else {
        double disc = b * b - 4 * a * c;
        if (disc >= 0) {
          double root = Math.sqrt(disc);
          best = cubicAtRoot(best, p0, p1, p2, p3, (-b + root) / (2 * a));
          best = cubicAtRoot(best, p0, p1, p2, p3, (-b - root) / (2 * a));
        }
      }
    }
    return sign * best;
  }

  private static double horizontal(Coord p, boolean transposed) {
    return transposed ? p.y() : p.x();
  }

  private static double cubicAtRoot(double best, double p0, double p1, double p2, double p3, double t) {
    if (t <= 0 || t >= 1) {
      return best;
    }
    double u = 1 - t;
    return Math.min(best, u * u * u * p0 + 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t * p3);
  }

  /** True when the segment passes through the interior of the box (Liang-Barsky). */
  static boolean segmentHits(double x0, double y0, double x1, double y1, Box b) {
    if (b.width() <= 0 || b.height() <= 0) {
      return false;
    }
    double t0 = 0;
    double t1 = 1;
    double dx = x1 - x0;
    double dy = y1 - y0;
    double[] p = {-dx, dx, -dy, dy};
    double[] q = {x0 - b.x(), b.right() - x0, y0 - b.y(), b.bottom() - y0};
    for (int i = 0; i < 4; i++) {
      if (p[i] == 0) {
        if (q[i] <= 0) {
          return false;
        }
      } else {
        double t = q[i] / p[i];
        if (p[i] < 0) {
          t0 = Math.max(t0, t);
        } else {
          t1 = Math.min(t1, t);
        }
        if (t0 >= t1) {
          return false;
        }
      }
    }
    return true;
  }

  /** Samples a cubic spline (start point then three points per segment) as x,y pairs. */
  static double[] sample(List<Coord> path, int perSegment) {
    if (path.isEmpty()) {
      return new double[0];
    }
    int segs = (path.size() - 1) / 3;
    double[] out = new double[2 * (segs * perSegment + 1)];
    out[0] = path.get(0).x();
    out[1] = path.get(0).y();
    int k = 2;
    for (int s = 0; s < segs; s++) {
      Coord p0 = path.get(3 * s);
      Coord p1 = path.get(3 * s + 1);
      Coord p2 = path.get(3 * s + 2);
      Coord p3 = path.get(3 * s + 3);
      for (int i = 1; i <= perSegment; i++) {
        double t = i / (double) perSegment;
        double u = 1 - t;
        double b0 = u * u * u;
        double b1 = 3 * u * u * t;
        double b2 = 3 * u * t * t;
        double b3 = t * t * t;
        out[k++] = b0 * p0.x() + b1 * p1.x() + b2 * p2.x() + b3 * p3.x();
        out[k++] = b0 * p0.y() + b1 * p1.y() + b2 * p2.y() + b3 * p3.y();
      }
    }
    return out;
  }

  /** Straight segments as Bezier segments (controls at one and two thirds). */
  static List<Coord> straight(List<Coord> pts) {
    List<Coord> out = new ArrayList<>();
    out.add(pts.get(0));
    for (int i = 0; i + 1 < pts.size(); i++) {
      Coord a = pts.get(i);
      Coord b = pts.get(i + 1);
      out.add(new Coord(a.x() + (b.x() - a.x()) / 3, a.y() + (b.y() - a.y()) / 3));
      out.add(new Coord(a.x() + 2 * (b.x() - a.x()) / 3, a.y() + 2 * (b.y() - a.y()) / 3));
      out.add(b);
    }
    return out;
  }

  /** A Catmull-Rom spline through the points, as cubic Bezier segments; two points give a straight segment. */
  static List<Coord> smooth(List<Coord> pts) {
    if (pts.size() <= 2) {
      return straight(pts);
    }
    List<Coord> out = new ArrayList<>();
    out.add(pts.get(0));
    int n = pts.size();
    for (int i = 0; i + 1 < n; i++) {
      Coord p0 = pts.get(Math.max(0, i - 1));
      Coord p1 = pts.get(i);
      Coord p2 = pts.get(i + 1);
      Coord p3 = pts.get(Math.min(n - 1, i + 2));
      out.add(new Coord(p1.x() + (p2.x() - p0.x()) / 6, p1.y() + (p2.y() - p0.y()) / 6));
      out.add(new Coord(p2.x() - (p3.x() - p1.x()) / 6, p2.y() - (p3.y() - p1.y()) / 6));
      out.add(p2);
    }
    return out;
  }

  /** Moves {@code a} towards {@code b} by {@code d}, at most 80% of the way. */
  static Coord towards(Coord a, Coord b, double d) {
    double dx = b.x() - a.x();
    double dy = b.y() - a.y();
    double len = Math.hypot(dx, dy);
    if (len < 1e-9 || d <= 0) {
      return a;
    }
    double t = Math.min(d, 0.8 * len) / len;
    return new Coord(a.x() + t * dx, a.y() + t * dy);
  }
}
