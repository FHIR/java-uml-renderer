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
package org.hl7.fhir.uml.graph;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;

/**
 * The arrow between two operands in state and legacy activity diagrams ({@code -->}, {@code ..>}, {@code <--},
 * {@code -[#red]->}, {@code -left->}, {@code -[hidden]r->}, {@code ---->}). Parsed from the text between the two
 * operands; nothing is interpreted beyond the grammar.
 *
 * @param reversed the head is at the left operand ({@code <--}); the source is then the right operand
 * @param dotted   the body is made of dots
 * @param length   the number of dashes or dots (a longer arrow asks for more rank distance), at least 1
 * @param hint     the direction written ({@code up}, {@code d}, any case), if any
 * @param hidden   {@code [hidden]}: no drawing, layout effect only
 * @param bold     {@code [bold]}
 * @param dashed   {@code [dashed]}
 * @param dotStyle {@code [dotted]}
 * @param plain    {@code [plain]}
 * @param colour   the colour in the brackets as written ({@code #red}), else empty
 * @param style    the raw text inside the brackets, else empty
 */
public record ArrowSpec(boolean reversed, boolean dotted, int length, Optional<Hint> hint, boolean hidden,
    boolean bold, boolean dashed, boolean dotStyle, boolean plain, String colour, String style) {

  /** A direction word written inside an arrow. */
  public enum Hint {
    UP, DOWN, LEFT, RIGHT
  }

  /** Whether the SVG origin is at the head. Left and up hints start at the written right operand. */
  public boolean originAtHead() {
    Hint written = hint.orElse(null);
    return reversed != (written == Hint.UP || written == Hint.LEFT);
  }

  private static final Pattern BODY = Regex.compile(
      "^(<)?([-.]*)(?:\\[([^\\]]*)\\])?(up|down|left|right|u|d|l|r)?(?:\\[([^\\]]*)\\])?([-.]*)(>)?$",
      Pattern.CASE_INSENSITIVE);

  /**
   * Parses an arrow.
   *
   * @return the arrow, or empty when the text is not one (it needs at least one dash or dot and one head)
   */
  public static Optional<ArrowSpec> parse(String text) {
    if (text == null || text.length() > 200) {
      return Optional.empty();
    }
    Matcher m = Regex.on(BODY, text);
    if (!m.matches()) {
      return Optional.empty();
    }
    boolean left = m.group(1) != null;
    boolean right = m.group(7) != null;
    String before = m.group(2);
    String after = m.group(6);
    int len = before.length() + after.length();
    if (left == right || len == 0) {
      return Optional.empty();
    }
    // the head side must not have the direction word glued to a missing body
    boolean dotted = (before + after).indexOf('.') >= 0 && (before + after).indexOf('-') < 0;
    if ((before + after).indexOf('.') >= 0 && (before + after).indexOf('-') >= 0) {
      return Optional.empty();
    }
    Optional<Hint> hint = Optional.empty();
    if (m.group(4) != null) {
      hint = Optional.of(switch (m.group(4).toLowerCase(Locale.ROOT).charAt(0)) {
        case 'u' -> Hint.UP;
        case 'd' -> Hint.DOWN;
        case 'l' -> Hint.LEFT;
        default -> Hint.RIGHT;
      });
    }
    String style = m.group(3) != null ? m.group(3) : m.group(5) != null ? m.group(5) : "";
    boolean hidden = false;
    boolean bold = false;
    boolean dashed = false;
    boolean dotStyle = false;
    boolean plain = false;
    String colour = "";
    for (String tok : Regex.split(style, "[,;]")) {
      String k = tok.strip();
      String lk = k.toLowerCase(Locale.ROOT);
      if (k.startsWith("#")) {
        colour = k;
      } else if (lk.equals("hidden")) {
        hidden = true;
      } else if (lk.equals("bold")) {
        bold = true;
      } else if (lk.equals("dashed")) {
        dashed = true;
      } else if (lk.equals("dotted")) {
        dotStyle = true;
      } else if (lk.equals("plain")) {
        plain = true;
      } else if (lk.startsWith("thickness=") || lk.isEmpty()) {
        continue;
      } else {
        return Optional.empty();
      }
    }
    return Optional.of(new ArrowSpec(left, dotted, len, hint, hidden, bold, dashed, dotStyle, plain, colour, style));
  }

  /** True when {@code text} could be an arrow (used to find the arrow in a statement). */
  public static boolean looksLikeArrow(String text) {
    return parse(text).isPresent();
  }
}
