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
 * Arrow head shapes, given by tip position and direction. {@code angle} is the direction the head
 * points, in radians, 0 pointing right (+x) and y growing downwards. Dimensions follow
 * {@code docs/spec/defaults.md} sections 4.3 and 6.
 */
public final class ArrowHeads {

  private ArrowHeads() {}

  /** Filled four-point head: 10 long, 8 wide, 4 deep notch; mitred outline in the same colour. */
  public static Polygon filled(double tipX, double tipY, double angle, Paint color,
      double strokeWidth) {
    return new Polygon(
        place(tipX, tipY, angle, new double[][] {{-10, -4}, {0, 0}, {-10, 4}, {-6, 0}}), color,
        Stroke.of(color, strokeWidth).mitred());
  }

  /** Two short lines from the tip, 10 back and 4 off axis each side. */
  public static List<Element> open(double tipX, double tipY, double angle, Stroke stroke) {
    List<Point> p = place(tipX, tipY, angle, new double[][] {{-10, -4}, {0, 0}, {-10, 4}});
    List<Element> out = new ArrayList<>();
    out.add(new Line(p.get(0).x(), p.get(0).y(), p.get(1).x(), p.get(1).y(), stroke));
    out.add(new Line(p.get(2).x(), p.get(2).y(), p.get(1).x(), p.get(1).y(), stroke));
    return out;
  }

  /** Triangle (inheritance, realization): {@code length} long, {@code width} wide. */
  public static Polygon triangle(double tipX, double tipY, double angle, double length, double width,
      Paint fill, Stroke stroke) {
    double h = width / 2;
    return new Polygon(place(tipX, tipY, angle, new double[][] {{-length, -h}, {0, 0}, {-length, h}}),
        fill, stroke);
  }

  /** Diamond (composition when filled, aggregation when hollow). */
  public static Polygon diamond(double tipX, double tipY, double angle, double length, double width,
      Paint fill, Stroke stroke) {
    double h = width / 2;
    return new Polygon(
        place(tipX, tipY, angle,
            new double[][] {{-length / 2, -h}, {0, 0}, {-length / 2, h}, {-length, 0}}),
        fill, stroke);
  }

  private static List<Point> place(double tipX, double tipY, double angle, double[][] rel) {
    double c = Math.cos(angle);
    double s = Math.sin(angle);
    List<Point> pts = new ArrayList<>();
    for (double[] r : rel) {
      pts.add(new Point(tipX + r[0] * c - r[1] * s, tipY + r[0] * s + r[1] * c));
    }
    return pts;
  }
}
