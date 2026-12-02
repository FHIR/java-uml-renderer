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

/**
 * Rectangle, optionally with rounded corners.
 *
 * @param stroke outline, or null for none
 * @param fillOpacity 1 for opaque (not written); 0 gives an invisible hit area
 */
public record Rect(double x, double y, double width, double height, double rx, double ry, Paint fill,
    Stroke stroke, double fillOpacity) implements Element {

  /** A plain rectangle. */
  public static Rect of(double x, double y, double w, double h, Paint fill, Stroke stroke) {
    return new Rect(x, y, w, h, 0, 0, fill, stroke, 1);
  }

  /** A rounded rectangle. */
  public static Rect rounded(double x, double y, double w, double h, double rx, double ry, Paint fill,
      Stroke stroke) {
    return new Rect(x, y, w, h, rx, ry, fill, stroke, 1);
  }
}
