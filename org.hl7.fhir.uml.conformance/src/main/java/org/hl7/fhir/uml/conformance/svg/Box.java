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

/** Axis-aligned bounding box in SVG user units. */
public record Box(double x, double y, double w, double h) {

  public double right() {
    return x + w;
  }

  public double bottom() {
    return y + h;
  }

  public double cx() {
    return x + w / 2;
  }

  public double cy() {
    return y + h / 2;
  }

  public Box union(Box o) {
    if (o == null) {
      return this;
    }
    double nx = Math.min(x, o.x);
    double ny = Math.min(y, o.y);
    return new Box(nx, ny, Math.max(right(), o.right()) - nx, Math.max(bottom(), o.bottom()) - ny);
  }

  /** True when the interiors overlap by more than {@code eps} on both axes. */
  public boolean overlaps(Box o, double eps) {
    return x + eps < o.right() && o.x + eps < right() && y + eps < o.bottom() && o.y + eps < bottom();
  }

  /** True when {@code o} lies inside this box, allowing {@code eps} slack. */
  public boolean contains(Box o, double eps) {
    return o.x >= x - eps && o.y >= y - eps && o.right() <= right() + eps && o.bottom() <= bottom() + eps;
  }

  public Box scaled(double sx, double sy) {
    return new Box(x * sx, y * sy, w * sx, h * sy);
  }
}
