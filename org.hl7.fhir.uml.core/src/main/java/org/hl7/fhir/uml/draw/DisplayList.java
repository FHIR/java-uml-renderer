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

import java.util.List;

/**
 * Everything one image draws, plus its canvas size.
 *
 * @param diagramType value of {@code data-diagram-type} (for example {@code SEQUENCE}), or null; only
 *     letters, digits, underscore and hyphen are written
 * @param width canvas width in user units
 * @param height canvas height in user units
 * @param background page background, or null for none
 * @param elements the drawing, back to front
 * @param exactWidth the unrounded width written in the {@code width} attribute when positive (a
 *     scaled image: the oracle writes the exact product there and the whole-pixel value in
 *     {@code style} and {@code viewBox}); zero means "same as {@code width}"
 * @param exactHeight the same for the height
 */
public record DisplayList(String diagramType, double width, double height, Paint background,
    List<Element> elements, double exactWidth, double exactHeight) {

  /** Canonical constructor: copies the list. */
  public DisplayList {
    elements = List.copyOf(elements);
  }

  /** An image whose attributes equal its canvas size. */
  public DisplayList(String diagramType, double width, double height, Paint background,
      List<Element> elements) {
    this(diagramType, width, height, background, elements, 0, 0);
  }
}
