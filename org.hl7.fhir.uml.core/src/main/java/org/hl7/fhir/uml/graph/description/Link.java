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
package org.hl7.fhir.uml.graph.description;

import java.util.Objects;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A link between two elements (or an element and a note), the operands in source order.
 *
 * @param from      id of the left operand (an element id or a note alias)
 * @param to        id of the right operand
 * @param leftEnd   what is drawn at the left end
 * @param rightEnd  what is drawn at the right end
 * @param dotted    the body is dots, not dashes
 * @param length    the number of dashes or dots in the body (a flat arrow has 1)
 * @param direction the direction word, or null
 * @param hidden    {@code [hidden]}: laid out but not drawn
 * @param norank    {@code [norank]}
 * @param style     the bracket style
 * @param label     the text after the colon, raw; empty if none
 * @param fromLabel the quoted text before the arrow, without quotes; empty if none
 * @param toLabel   the quoted text after the arrow; empty if none
 * @param source    where it was written
 */
public record Link(String from, String to, LinkEnd leftEnd, LinkEnd rightEnd, boolean dotted, int length,
    Direction direction, boolean hidden, boolean norank, LinkStyle style, String label, String fromLabel,
    String toLabel, SourceLine source) {

  public Link {
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
    Objects.requireNonNull(style, "style");
  }
}
