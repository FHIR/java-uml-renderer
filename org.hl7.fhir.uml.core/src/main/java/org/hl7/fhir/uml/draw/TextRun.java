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
 * One run of text, written as one real {@code text} element. {@code x} is the left edge and {@code y}
 * the baseline (the reference output has no {@code text-anchor}).
 *
 * @param fontFamily family when it differs from the group default, else null
 * @param textLength measured width, or NaN when unknown (the attribute is then not written). The
 *     writer also leaves it out for single-character runs, as the reference output does.
 * @param background solid paint behind the text bounds, or {@link Paint#NONE}
 */
public record TextRun(double x, double y, String text, String fontFamily, double fontSize, Paint fill,
    boolean bold, boolean italic, Decoration decoration, double textLength, Paint background) implements Element {

  public TextRun(double x, double y, String text, String fontFamily, double fontSize, Paint fill,
      boolean bold, boolean italic, Decoration decoration, double textLength) {
    this(x, y, text, fontFamily, fontSize, fill, bold, italic, decoration, textLength, Paint.NONE);
  }

  /** Canonical constructor: rejects nulls. */
  public TextRun {
    if (text == null || fill == null || decoration == null) {
      throw new IllegalArgumentException("null text, fill or decoration");
    }
    if (background == null || background.isGradient()) {
      throw new IllegalArgumentException("text background must be a solid paint or none");
    }
  }

  /** A run whose length is measured with the given measurer. */
  public static TextRun measured(double x, double y, String text, String fontFamily, double fontSize,
      Paint fill, boolean bold, boolean italic, Decoration decoration, TextMeasure measure) {
    double w = measure.width(text, fontFamily, fontSize, bold, italic);
    return new TextRun(x, y, text, fontFamily, fontSize, fill, bold, italic, decoration, w);
  }

  /** A plain run with a known length. */
  public static TextRun of(double x, double y, String text, double fontSize, Paint fill,
      double textLength) {
    return new TextRun(x, y, text, null, fontSize, fill, false, false, Decoration.NONE, textLength);
  }
}
