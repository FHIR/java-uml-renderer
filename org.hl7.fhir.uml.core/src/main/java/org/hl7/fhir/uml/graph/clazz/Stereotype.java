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
package org.hl7.fhir.uml.graph.clazz;

/**
 * One {@code <<...>>} on a declaration.
 *
 * @param text      the stereotype text, raw and trimmed (empty for a spot-only stereotype)
 * @param spotChar  the letter of a custom spot ({@code <<(X,#FF7700) name>>}), or empty
 * @param spotColor the spot colour as written, or empty
 */
public record Stereotype(String text, String spotChar, String spotColor) {

  public Stereotype {
    text = text == null ? "" : text;
    spotChar = spotChar == null ? "" : spotChar;
    spotColor = spotColor == null ? "" : spotColor;
  }

  /** True when the stereotype carries a custom spot. */
  public boolean hasSpot() {
    return !spotChar.isEmpty();
  }
}
