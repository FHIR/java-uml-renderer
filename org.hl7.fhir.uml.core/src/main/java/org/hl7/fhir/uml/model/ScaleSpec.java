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
package org.hl7.fhir.uml.model;

/**
 * The {@code scale} command. Forms: {@code scale 1.5} (factor), {@code scale 600 width},
 * {@code scale 400 height}, {@code scale 300*500} (a box; also {@code 300x500}), {@code scale 2/3} (a ratio: the
 * factor is the quotient), each optionally
 * prefixed {@code max} (only ever shrinks). When several scale lines occur the last one wins
 * (corpus: a file with {@code scale 320 width} then {@code scale 320 height} is sized by height).
 *
 * @param kind the form
 * @param max true for the {@code max} prefix
 * @param a the factor, width, height or box width
 * @param b the box height (box form only)
 */
public record ScaleSpec(Kind kind, boolean max, double a, double b) {

  /** Which dimension the number refers to. */
  public enum Kind {
    FACTOR,
    WIDTH,
    HEIGHT,
    BOX
  }

  /** Largest accepted output side in px; keeps a hostile scale from asking for absurd canvases. */
  public static final double MAX_SIDE = 100_000;

  /** Largest factor any scale statement applies, a plain {@code scale 5} included (spec scale.md 2, decision 1356). */
  public static final double MAX_FIT_ENLARGEMENT = 4;

  /**
   * The factor to apply to a diagram whose natural (unrounded) size is {@code w} by {@code h}.
   * Never zero, negative or non-finite: such a request yields 1. The result is capped so neither
   * side exceeds {@link #MAX_SIDE}.
   */
  public double factor(double w, double h) {
    double f;
    switch (kind) {
      case FACTOR:
        f = a;
        break;
      case WIDTH:
        f = w > 0 ? a / w : 1;
        break;
      case HEIGHT:
        f = h > 0 ? a / h : 1;
        break;
      default:
        f = Math.min(w > 0 ? a / w : 1, h > 0 ? b / h : 1);
        break;
    }
    if (f > MAX_FIT_ENLARGEMENT) {
      f = MAX_FIT_ENLARGEMENT; // the oracle never enlarges by more than 4, whatever the form (COM-09 *-plain-5, -ratio-8-2)
    }
    if (max && f > 1) {
      f = 1;
    }
    if (!(f > 0) || Double.isInfinite(f)) {
      return 1;
    }
    double side = Math.max(w, h);
    if (side > 0 && f * side > MAX_SIDE) {
      f = MAX_SIDE / side;
    }
    return f;
  }
}
