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

import java.util.List;
import org.hl7.fhir.uml.style.Color;

/**
 * The result of laying out a {@link RichText}: positioned pieces in block-local coordinates
 * (origin at the top-left of the block), plus the block's size.
 */
public record TextLayout(
    double width,
    double height,
    List<Text> texts,
    List<RuleLine> rules,
    List<Box> boxes) {

  public TextLayout {
    texts = List.copyOf(texts);
    rules = List.copyOf(rules);
    boxes = List.copyOf(boxes);
  }

  /**
   * One run of text: {@code x} is the left edge, {@code baseline} the baseline y, {@code width}
   * the measured advance, {@code font} the font it was measured with.
   */
  public record Text(
      double x, double baseline, String text, TextStyle style, FontSpec font, double width) {}

  /** A horizontal rule segment from {@code x1} to {@code x2} at {@code y}. */
  public record RuleLine(double x1, double x2, double y, char kind) {}

  /** A table cell rectangle; {@code fill} is null when the cell has no background. */
  public record Box(double x, double y, double width, double height, Color fill) {}
}
