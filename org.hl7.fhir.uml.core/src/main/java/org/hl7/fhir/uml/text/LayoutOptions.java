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
 * Inputs to text-block layout.
 *
 * @param base the role's base font (participant name, note text, ...)
 * @param align alignment of lines whose own alignment is {@link Align#DEFAULT}; never DEFAULT
 * @param wrapWidth maximum line width in px for wrapping, or 0 for no wrapping
 * @param listIndent indent per list level in px (provisional until a lists spec exists)
 * @param cellPadX horizontal padding inside table cells (provisional)
 * @param cellPadY vertical padding inside table cells (provisional)
 * @param ruleHeight height of a plain horizontal rule (provisional)
 * @param minLineHeight least height of a line that holds text
 * @param wordByWord each word and each gap is a text of its own (the graph families under a wrap width)
 */
public record LayoutOptions(
    FontSpec base,
    Align align,
    double wrapWidth,
    double listIndent,
    double cellPadX,
    double cellPadY,
    double ruleHeight,
    double minLineHeight,
    boolean wordByWord) {

  /** Options that do not write word by word. */
  public LayoutOptions(FontSpec base, Align align, double wrapWidth, double listIndent, double cellPadX,
      double cellPadY, double ruleHeight, double minLineHeight) {
    this(base, align, wrapWidth, listIndent, cellPadX, cellPadY, ruleHeight, minLineHeight, false);
  }

  /** Options with no minimum line height. */
  public LayoutOptions(FontSpec base, Align align, double wrapWidth, double listIndent, double cellPadX,
      double cellPadY, double ruleHeight) {
    this(base, align, wrapWidth, listIndent, cellPadX, cellPadY, ruleHeight, 0);
  }

  public LayoutOptions {
    if (align == null || align == Align.DEFAULT) {
      align = Align.LEFT;
    }
    if (wrapWidth < 0 || Double.isNaN(wrapWidth)) {
      wrapWidth = 0;
    }
  }

  /**
   * The default options for a text laid out now. They read the {@link WrapContext} of the calling thread at the time of
   * the call: inside a {@code WrapContext.with} step the text wraps and is written word by word. The options are fixed
   * when created, so a layout built lazily after the step has ended does not wrap (round 4 review, N5).
   */
  public static LayoutOptions of(FontSpec base, Align align) {
    double wrap = WrapContext.current();
    return new LayoutOptions(base, align, wrap, 12, 2, 2, 10, 0, wrap > 0);
  }

  /**
   * A line that holds text is at least this high, the extra below its baseline (a class member row is 10 high at
   * least, TXT-14-icon-font-size); icons are placed against the line's bottom edge.
   */
  public LayoutOptions withMinLineHeight(double h) {
    return new LayoutOptions(base, align, wrapWidth, listIndent, cellPadX, cellPadY, ruleHeight, h, wordByWord);
  }

  public LayoutOptions withWrapWidth(double w) {
    return new LayoutOptions(base, align, w, listIndent, cellPadX, cellPadY, ruleHeight, minLineHeight, wordByWord);
  }
}
