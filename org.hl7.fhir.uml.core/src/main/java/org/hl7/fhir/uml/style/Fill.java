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
package org.hl7.fhir.uml.style;

import java.util.Optional;

/**
 * A fill: one colour or a two-colour gradient. Gradient spellings are {@code #a/#b},
 * {@code #a|#b}, {@code #a-#b} and {@code #a\#b} (the separator selects the direction).
 */
public sealed interface Fill permits Fill.Solid, Fill.Gradient {

  /** Direction of a gradient, from the separator character. */
  enum Direction {
    /** {@code |}: from the left edge to the right edge. */
    HORIZONTAL,
    /** {@code -}: from the top edge to the bottom edge. */
    VERTICAL,
    /** {@code /}: from the bottom-left corner to the top-right corner. */
    DIAGONAL_UP,
    /** {@code \}: from the top-left corner to the bottom-right corner. */
    DIAGONAL_DOWN
  }

  record Solid(Color color) implements Fill {}

  record Gradient(Color from, Color to, Direction direction) implements Fill {}

  /** The first (or only) colour; what a flat rendering of this fill would use. */
  default Color primary() {
    if (this instanceof Solid s) {
      return s.color();
    }
    return ((Gradient) this).from();
  }

  /** Parses a colour or a gradient; empty when the text is neither. */
  static Optional<Fill> parse(String text) {
    if (text == null) {
      return Optional.empty();
    }
    String s = text.strip();
    Optional<Color> single = Color.parse(s);
    if (single.isPresent()) {
      return Optional.of(new Solid(single.get()));
    }
    // The trimmed left token can only get longer. Skip whole backslash runs since a colour cannot contain one.
    int leftEnd = 1;
    for (int i = 1; i < s.length() - 1 && leftEnd <= Color.MAX_TOKEN_CHARS; i++) {
      char c = s.charAt(i);
      Direction d = direction(c);
      if (d == null) {
        if (!Character.isWhitespace(c)) {
          leftEnd = i + 1;
        }
        continue;
      }
      int j = i + 1;
      while (c == '\\' && j < s.length() && s.charAt(j) == c) {
        j++; // a doubled backslash is one separator
      }
      Optional<Color> left = Color.parse(s.substring(0, leftEnd));
      if (left.isPresent()) {
        int rightStart = j;
        while (rightStart < s.length() && Character.isWhitespace(s.charAt(rightStart))) {
          rightStart++;
        }
        if (s.length() - rightStart <= Color.MAX_TOKEN_CHARS) {
          Optional<Color> right = Color.parse(s.substring(rightStart));
          if (right.isPresent()) {
            return Optional.of(new Gradient(left.get(), right.get(), d));
          }
        }
      }
      i = j - 1;
      leftEnd = j;
    }
    return Optional.empty();
  }

  private static Direction direction(char c) {
    return switch (c) {
      case '|' -> Direction.HORIZONTAL;
      case '-' -> Direction.VERTICAL;
      case '/' -> Direction.DIAGONAL_UP;
      case '\\' -> Direction.DIAGONAL_DOWN;
      default -> null;
    };
  }
}
