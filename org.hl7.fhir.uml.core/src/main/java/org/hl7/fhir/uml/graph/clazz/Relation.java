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

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A link between two entities, stored as written: {@code left} and {@code right} are the operands in source order,
 * whichever way the arrow points.
 *
 * @param left           id of the left operand
 * @param right          id of the right operand
 * @param leftEnd        glyph at the left end
 * @param rightEnd       glyph at the right end
 * @param dotted         the body is made of dots ({@code ..}) rather than dashes
 * @param length         number of {@code -} or {@code .} characters of the body, both sides of a hint or bracket
 *                       counted
 * @param direction      the direction hint ({@code -up->}), or null
 * @param hidden         {@code [hidden]}
 * @param norank         {@code [norank]}
 * @param style          inline style from brackets
 * @param leftLabel      the quoted text before the arrow (quotes removed), or null
 * @param rightLabel     the quoted text after the arrow, or null
 * @param leftQualifier  the {@code [key]} before the arrow, or null
 * @param rightQualifier the {@code [key]} after the arrow, or null
 * @param label          the text after the colon with a leading or trailing direction marker removed, or null
 * @param labelArrow     the removed direction marker
 * @param generated      made by {@code extends} or {@code implements} on a declaration
 * @param source         where it was written
 */
public record Relation(String left, String right, End leftEnd, End rightEnd, boolean dotted, int length,
    Direction direction, boolean hidden, boolean norank, Style style, String leftLabel, String rightLabel,
    String leftQualifier, String rightQualifier, String label, LabelArrow labelArrow, boolean generated,
    SourceLine source) {

  /** What an arrow end looks like. */
  public enum End {
    NONE, EXTENDS, COMPOSITION, AGGREGATION, ARROW, OPEN_ARROW, DISC, HALF_ARROW, NESTED, CROSS, SQUARE, CIRCLE, LOLLIPOP, CROW_MANY,
    CROW_ONE, CROW_ZERO_ONE, CROW_ONE_MANY, CROW_ZERO_MANY
  }

  /** A direction hint. */
  public enum Direction {
    UP, DOWN, LEFT, RIGHT
  }

  /** The direction marker of a label ({@code : label >}). */
  public enum LabelArrow {
    NONE, LEFT, RIGHT
  }

  /**
   * Inline style: {@code [#red,dashed,thickness=2]}.
   *
   * @param colour    colour as written (with {@code #}), or empty
   * @param dashed    {@code dashed}
   * @param dotted    {@code dotted}
   * @param bold      {@code bold}
   * @param thickness {@code thickness=N}, or 0 when not set
   */
  public record Style(String colour, boolean dashed, boolean dotted, boolean bold, double thickness) {
    /** No style. */
    public static final Style NONE = new Style("", false, false, false, 0);

    public Style {
      colour = colour == null ? "" : colour;
    }
  }
}
