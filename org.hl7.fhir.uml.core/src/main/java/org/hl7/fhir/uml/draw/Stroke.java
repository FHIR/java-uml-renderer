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

import java.util.Arrays;

/**
 * Outline of a shape or line.
 *
 * @param paint colour of the outline
 * @param width stroke width in user units (negative or non-finite values are written as 0)
 * @param dash dash pattern (lengths in user units), or an empty array for a solid line
 * @param miterJoin write {@code stroke-linejoin:miter;stroke-miterlimit:10} (used by arrow heads)
 */
public record Stroke(Paint paint, double width, double[] dash, boolean miterJoin) {

  /** Canonical constructor: copies the dash array. */
  public Stroke {
    if (paint == null) {
      throw new IllegalArgumentException("paint");
    }
    dash = dash == null ? new double[0] : dash.clone();
  }

  /** No outline, written as {@code style="stroke:none;"} (a negative width marks it; {@code Stroke.of(NONE, 0)} writes nothing). */
  public static final Stroke NONE_WRITTEN = new Stroke(Paint.NONE, -1, null, false);

  /** A solid stroke. */
  public static Stroke of(Paint paint, double width) {
    return new Stroke(paint, width, null, false);
  }

  /** A dashed stroke. */
  public static Stroke dashed(Paint paint, double width, double... dash) {
    return new Stroke(paint, width, dash, false);
  }

  /** The same stroke with mitred joins. */
  public Stroke mitred() {
    return new Stroke(paint, width, dash, true);
  }

  @Override
  public double[] dash() {
    return dash.clone();
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Stroke s && s.paint.equals(paint) && Double.compare(s.width, width) == 0
        && Arrays.equals(s.dash, dash) && s.miterJoin == miterJoin;
  }

  @Override
  public int hashCode() {
    return Arrays.hashCode(dash) * 31 + paint.hashCode() + Double.hashCode(width) + (miterJoin ? 1 : 0);
  }
}
