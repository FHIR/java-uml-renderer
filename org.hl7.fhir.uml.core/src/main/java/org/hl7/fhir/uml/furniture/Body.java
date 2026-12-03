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
package org.hl7.fhir.uml.furniture;

import java.util.List;
import org.hl7.fhir.uml.draw.Element;

/**
 * The drawn body of a diagram as its family engine produced it, in body coordinates (margins
 * included), before furniture and scale.
 *
 * @param elements the drawing
 * @param canvasWidth the whole-pixel width the family would write without furniture
 * @param canvasHeight the whole-pixel height the family would write without furniture
 * @param naturalWidth the unrounded width (for sequence diagrams {@code maxX + 10}); the canvas
 *     width is the next whole number above it. {@code scale N width} divides by this
 * @param naturalHeight the unrounded height
 * @param bottomSlack how much of the body's bottom edge furniture below it (legend, caption, footer) is placed
 *     above; 0 for most bodies (a sequence diagram whose tallest tail is a figure or a cylinder)
 */
public record Body(List<Element> elements, double canvasWidth, double canvasHeight,
    double naturalWidth, double naturalHeight, double bottomSlack) {

  public Body {
    elements = List.copyOf(elements);
  }

  public Body(List<Element> elements, double canvasWidth, double canvasHeight, double naturalWidth,
      double naturalHeight) {
    this(elements, canvasWidth, canvasHeight, naturalWidth, naturalHeight, 0);
  }

  /**
   * A body whose unrounded size is unknown: assumes the rounding added half a pixel (the oracle's
   * canvas is {@code floor(natural) + 1}, so the true slack is between 0 and 1).
   */
  public static Body of(List<Element> elements, double canvasWidth, double canvasHeight) {
    return new Body(elements, canvasWidth, canvasHeight, canvasWidth - 0.5, canvasHeight - 0.5);
  }
}
