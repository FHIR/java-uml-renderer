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
package org.hl7.fhir.uml.draw.shapes;

import java.util.List;

import org.hl7.fhir.uml.draw.Element;

/**
 * A built shape: display-list elements with the origin at the top left of the shape's box, and where the label goes.
 *
 * @param width        the shape's width (the box of {@link #elements()}; for a label outside the shape, the wider of the
 *                     figure and the label)
 * @param height       the shape's height (without a label that sits below the figure)
 * @param elements     the drawing, in painting order; coordinates relative to the top left corner
 * @param textX        the left edge of the label block, or its centre when {@link #textCentered()}
 * @param textTop      the top of the label block (the first baseline is this plus the font's ascent, 13.535 at 14 px)
 * @param textCentered the label block is centred on {@code textX}
 * @param textOutside  the label sits below the figure, so the entity is {@code textTop + textHeight} tall
 */
public record Shape(double width, double height, List<Element> elements, double textX, double textTop,
    boolean textCentered, boolean textOutside) {

  public Shape {
    elements = List.copyOf(elements);
  }

  /** The height of the entity including a label of the given height. */
  public double totalHeight(double textHeight) {
    return textOutside ? textTop + textHeight : height;
  }
}
