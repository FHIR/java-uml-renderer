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
 * A shape drawn with the drop shadow of {@code skinparam shadowing true}: the writer adds one shared blur filter to
 * {@code defs} and points the shape at it. Only single shapes are shadowed, never groups or text.
 */
public record Shadowed(Element shape) implements Element {

  /** Canonical constructor: the shape must be a plain shape. */
  public Shadowed {
    if (!(shape instanceof Rect || shape instanceof Ellipse || shape instanceof Polygon || shape instanceof PathShape)) {
      throw new IllegalArgumentException("only a rect, ellipse, polygon or path can be shadowed");
    }
  }

  /** The shadow's reach beyond the shape, right and below: offset 4 plus blur 2 (ACT-15/p canvas). */
  public static final double REACH = 6;
}
