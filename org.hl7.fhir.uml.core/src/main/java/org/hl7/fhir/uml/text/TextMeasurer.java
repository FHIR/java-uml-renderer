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
 * Measures text. Every layout depends on this interface; the default implementation is
 * {@link JdkTextMeasurer}. Implementations must be deterministic for a given font and safe to call
 * from several threads.
 *
 * <p>Integration note: the plan places the public {@code TextMeasurer} in the root package; this
 * interface lives here until the API layer exists (see
 * docs/decisions/0012-style-text-integration-seam.md).
 */
public interface TextMeasurer {

  /**
   * Stands for a tab written as the two characters backslash and t. It advances the pen by a fixed multiple of the
   * font size and is never drawn.
   */
  char TAB = '\uE000';

  /** Advance width of {@code text} in px, without kerning; 0 for the empty string. */
  double width(String text, FontSpec font);

  /** Height of one line of this font (ascent + descent + leading) in px. */
  double lineHeight(FontSpec font);

  /** Distance from the top of a line to its baseline in px. */
  double ascent(FontSpec font);

  /** Distance from the baseline to the bottom of the glyphs of this font, without leading, in px. */
  default double descent(FontSpec font) {
    return lineHeight(font) - ascent(font);
  }

  /** As {@link #ascent(FontSpec)} for one run of text; a measurer that draws inline objects may raise it. */
  default double ascent(String text, FontSpec font) {
    return ascent(font);
  }

  /** As {@link #lineHeight(FontSpec)} for one run of text; a measurer that draws inline objects may raise it. */
  default double lineHeight(String text, FontSpec font) {
    return lineHeight(font);
  }
}
