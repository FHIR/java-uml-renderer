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
package org.hl7.fhir.uml.text;

/**
 * A concrete font for measurement: family name as written in the source ({@code sans-serif},
 * {@code monospaced}, {@code Arial}, ...), size in px, and the bold and italic flags.
 */
public record FontSpec(String family, double size, boolean bold, boolean italic) {

  public static final String DEFAULT_FAMILY = "sans-serif";

  /** The largest size kept; a larger one is clamped to it (decision 1200). */
  public static final double MAX_SIZE = 10000;

  public FontSpec {
    if (family == null || family.isBlank()) {
      family = DEFAULT_FAMILY;
    }
    if (!(size > 0) || Double.isInfinite(size)) {
      throw new IllegalArgumentException("font size out of range: " + size);
    }
    // a size from the source can be anything; beyond this the text is meaningless and the geometry overflows
    size = Math.min(size, MAX_SIZE);
  }

  public static FontSpec of(double size) {
    return new FontSpec(DEFAULT_FAMILY, size, false, false);
  }

  public FontSpec withSize(double s) {
    return new FontSpec(family, s, bold, italic);
  }

  public FontSpec withBold(boolean b) {
    return new FontSpec(family, size, b, italic);
  }

  public FontSpec withItalic(boolean i) {
    return new FontSpec(family, size, bold, i);
  }

  public FontSpec withFamily(String f) {
    return new FontSpec(f, size, bold, italic);
  }
}
