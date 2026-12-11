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

import java.util.List;

/** The centre-to-centre cubic of one flat fan link (graph-layout.md 16.3.1), in the layout frame. */
record FlatFan(double x, double y, double dx, double offset) {

  static EdgeRoute route(EdgeSpec edge, Box tail, Box head, boolean ltr, double offset) {
    if (!validSlot(tail) || !validSlot(head) || !Double.isFinite(offset) || !centred(tail, head)) {
      return null;
    }
    double dx = head.centerX() - tail.centerX();
    double y = ((dx > 0) != ltr ? tail : head).centerY();
    if (!Double.isFinite(dx) || dx == 0 || y <= tail.y() || y >= tail.bottom() || y <= head.y() || y >= head.bottom()) {
      return null;
    }
    FlatFan fan = new FlatFan(tail.centerX(), y, dx, offset);
    double start = fan.exit(tail);
    double end = 1 - fan.exit(head);
    if (end < start) {
      return null;
    }
    Coord p = fan.at(start);
    Coord q = fan.at(end);
    // The clipped cubic's controls are one third of the trimmed parameter span along its endpoint derivatives.
    Coord u = fan.tangent(start);
    Coord v = fan.tangent(end);
    Size insets = edge.flatFanInsets();
    double tailShift = (insets == null ? edge.tailInset() : insets.width()) / Math.hypot(u.x(), u.y());
    double headShift = (insets == null ? edge.headInset() : insets.height()) / Math.hypot(v.x(), v.y());
    // Pulling back a head translates its endpoint and control together, even if the shaft runs backwards.
    double arm = (end - start) / 3;
    List<Coord> path = List.of(
        p.translate(tailShift * u.x(), tailShift * u.y()),
        p.translate((arm + tailShift) * u.x(), (arm + tailShift) * u.y()),
        q.translate(-(arm + headShift) * v.x(), -(arm + headShift) * v.y()),
        q.translate(-headShift * v.x(), -headShift * v.y()));
    return finite(p) && finite(q) && path.stream().allMatch(FlatFan::finite)
        ? new EdgeRoute(edge.id(), false, path, p, q, null, null, null, true) : null;
  }

  static boolean centred(Box a, Box b) {
    return Math.abs(a.centerY() - b.centerY()) <= 0.5;
  }

  private static boolean validSlot(Box box) {
    return Double.isFinite(box.x()) && Double.isFinite(box.y())
        && Double.isFinite(box.right()) && Double.isFinite(box.bottom())
        && box.width() >= 0.5 && box.height() >= 0.5
        && box.x() < box.right() && box.y() < box.bottom();
  }

  private static boolean finite(Coord p) {
    return Double.isFinite(p.x()) && Double.isFinite(p.y());
  }

  /** The first exit measured from this slot's centre. The deflection is symmetric in t and 1 - t. */
  private double exit(Box slot) {
    double side = slot.width() / (2 * Math.abs(dx));
    double across = offset > 0 ? slot.bottom() - y : y - slot.y();
    double peak = 0.75 * Math.abs(offset);
    if (peak <= across) {
      return side;
    }
    double fraction = across / peak;
    // Smaller root, written to retain precision when the crossing is close to the centre.
    double crossing = fraction / (2 * (1 + Math.sqrt(1 - fraction)));
    return Math.min(side, crossing);
  }

  private Coord at(double t) {
    return new Coord(x + t * dx, y + 3 * t * (1 - t) * offset);
  }

  private Coord tangent(double t) {
    return new Coord(dx, 3 * (1 - 2 * t) * offset);
  }
}
