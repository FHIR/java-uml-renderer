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
package org.hl7.fhir.uml.svg;

/**
 * Fixed number formatting for the writer: at most three decimals, trailing zeros removed, no exponent,
 * no negative zero, locale independent. Non-finite values are written as 0 and very large ones clamped.
 */
final class Numbers {

  private static final double LIMIT = 1.0e7;

  private Numbers() {}

  static String format(double v) {
    if (Double.isNaN(v) || Double.isInfinite(v)) {
      return "0";
    }
    double a = Math.min(Math.abs(v), LIMIT);
    long scaled = Math.round(a * 1000.0);
    StringBuilder sb = new StringBuilder(12);
    if (v < 0 && scaled != 0) {
      sb.append('-');
    }
    sb.append(scaled / 1000);
    long frac = scaled % 1000;
    if (frac != 0) {
      sb.append('.');
      String f = Long.toString(frac + 1000).substring(1);
      int end = f.length();
      while (f.charAt(end - 1) == '0') {
        end--;
      }
      sb.append(f, 0, end);
    }
    return sb.toString();
  }
}
