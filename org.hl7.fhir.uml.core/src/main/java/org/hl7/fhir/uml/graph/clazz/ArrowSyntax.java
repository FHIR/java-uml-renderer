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

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.graph.clazz.Relation.Direction;
import org.hl7.fhir.uml.graph.clazz.Relation.End;
import org.hl7.fhir.uml.graph.clazz.Relation.Style;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;

/**
 * The grammar of a relation arrow: {@code left-end body right-end}. The body is a run of {@code -} or {@code .}
 * that may be interrupted by a direction word, a {@code [style]} in brackets or a lollipop {@code (0)}. Which glyph
 * may stand at which end is part of the grammar ({@code <|--} is an arrow, {@code |>--} is not).
 */
public final class ArrowSyntax {

  private static final String LEFT = "(?:<\\||<<|<|\\*|\\}o|\\}\\||\\|\\||\\|o|o\\||\\(\\)|\\(|o|\\+|#|x|\\^|0|\\}|\\{)";
  private static final String RIGHT = "(?:\\|>|>>|>|\\*|o\\{|\\|\\{|o\\||\\|\\||\\|o|\\(\\)|\\(|o|\\+|#|x|\\^|0|\\{|\\})";
  private static final String SEG = "(?:-+|\\.+)";
  // a direction word is followed by more arrow or a head: "-[hidden]-replyPT" ends at the dash (corpus medcomdk)
  private static final String MOD = "(?:\\[[^\\]]*\\]|(?i:up|down|left|right|norank|hidden|[udlr])(?=[-.\\[]|" + RIGHT
      + ")|\\(0\\)|0\\)|\\(0)";
  private static final Pattern ARROW = Regex
      .compile("(?<l>" + LEFT + ")?(?<body>" + SEG + "(?:" + MOD + SEG + "?)*+)(?<r>" + RIGHT + ")?");
  private static final Pattern MOD_SPLIT = Regex.compile("\\[[^\\]]*\\]|(?i:up|down|left|right|norank|hidden|[udlr])|\\(0\\)|0\\)|\\(0|-+|\\.+");

  private ArrowSyntax() {
  }

  /**
   * A scanned arrow.
   *
   * @param end          index just after the arrow in the scanned text
   * @param leftEnd      left glyph
   * @param rightEnd     right glyph
   * @param dotted       dotted body
   * @param length       dash or dot count
   * @param direction    hint or null
   * @param hidden       {@code [hidden]}
   * @param norank       {@code [norank]}
   * @param style        bracket style
   * @param leftLollipop the left glyph is exactly {@code ()}
   * @param rightLollipop the right glyph is exactly {@code ()}
   * @param error        non-null when the arrow is well formed but its style is not (a colour that is not one)
   */
  public record Scan(int end, End leftEnd, End rightEnd, boolean dotted, int length, Direction direction, boolean hidden,
      boolean norank, Style style, boolean leftLollipop, boolean rightLollipop, String error) {
  }

  /** Scans an arrow starting exactly at {@code from}; empty if the text there is not one. */
  public static Optional<Scan> scan(String t, int from) {
    Matcher m = Regex.on(ARROW, t);
    m.region(from, t.length());
    // The regex is greedy; the end must be at a boundary (blank, quote, bracket, name start or end of text).
    if (!m.lookingAt()) {
      return Optional.empty();
    }
    int end = m.end();
    if (end < t.length()) {
      char c = t.charAt(end);
      boolean ok = Character.isWhitespace(c) || c == '"' || c == '[' || c == ':' || Character.isLetterOrDigit(c)
          || c == '_' || c == '$';
      if (!ok) {
        return Optional.empty();
      }
    }
    String l = m.group("l");
    String r = m.group("r");
    String body = m.group("body");
    End le = l == null ? End.NONE : left(l);
    End re = r == null ? End.NONE : right(r);
    boolean dotted = body.charAt(0) == '.';
    int length = 0;
    Direction dir = null;
    boolean hidden = false;
    boolean norank = false;
    String colour = "";
    boolean dashed = false;
    boolean dottedStyle = false;
    boolean bold = false;
    double thickness = 0;
    String error = null;
    Matcher p = Regex.on(MOD_SPLIT, body);
    int pos = 0;
    while (pos < body.length() && p.find(pos) && p.start() == pos) {
      String part = p.group();
      pos = p.end();
      char c = part.charAt(0);
      if (c == '-' || c == '.') {
        length += part.length();
      } else if (c == '[') {
        for (String tok : Regex.split(part.substring(1, part.length() - 1), ",")) {
          String s = tok.strip();
          String ls = s.toLowerCase(Locale.ROOT);
          if (s.isEmpty()) {
            continue;
          }
          if (s.startsWith("#")) {
            if (Color.parse(s).isEmpty() && !s.contains("/")) {
              error = "No such color " + s;
            } else {
              colour = s;
            }
          } else if (ls.equals("dashed")) {
            dashed = true;
          } else if (ls.equals("dotted")) {
            dottedStyle = true;
          } else if (ls.equals("bold")) {
            bold = true;
          } else if (ls.equals("hidden")) {
            hidden = true;
          } else if (ls.equals("norank")) {
            norank = true;
          } else if (ls.startsWith("thickness=")) {
            try {
              thickness = Double.parseDouble(ls.substring(10).strip());
            } catch (NumberFormatException e) {
              error = "Syntax Error?";
            }
          } else if (direction(ls) != null) {
            dir = direction(ls);
          } else if (!ls.equals("plain")) {
            error = error == null && s.contains(";") ? "Syntax Error?" : error;
          }
        }
      } else if (part.equals("(0)")) {
        le = End.LOLLIPOP;
        re = End.LOLLIPOP;
      } else if (part.equals("0)")) {
        re = End.LOLLIPOP;
      } else if (part.equals("(0")) {
        le = End.LOLLIPOP;
      } else if (ls(part).equals("norank")) {
        norank = true;
      } else if (ls(part).equals("hidden")) {
        hidden = true;
      } else {
        dir = direction(ls(part));
      }
    }
    return Optional.of(new Scan(end, le, re, dotted, length, dir, hidden, norank,
        new Style(colour, dashed, dottedStyle, bold, thickness), "()".equals(l), "()".equals(r), error));
  }

  private static String ls(String s) {
    return s.toLowerCase(Locale.ROOT);
  }

  private static Direction direction(String w) {
    return switch (w) {
      case "up", "u" -> Direction.UP;
      case "down", "d" -> Direction.DOWN;
      case "left", "l" -> Direction.LEFT;
      case "right", "r" -> Direction.RIGHT;
      default -> null;
    };
  }

  private static End left(String g) {
    return switch (g) {
      case "<|", "^" -> End.EXTENDS;
      case "<<" -> End.OPEN_ARROW;
      case "<" -> End.ARROW;
      case "*" -> End.COMPOSITION;
      case "o" -> End.AGGREGATION;
      case "+" -> End.NESTED;
      case "#" -> End.SQUARE;
      case "x" -> End.CROSS;
      case "0" -> End.CIRCLE;
      case "()", "(" -> End.LOLLIPOP;
      case "}", "{" -> End.CROW_MANY;
      case "}o" -> End.CROW_ZERO_MANY;
      case "}|" -> End.CROW_ONE_MANY;
      case "||" -> End.CROW_ONE;
      case "|o", "o|" -> End.CROW_ZERO_ONE;
      default -> End.NONE;
    };
  }

  private static End right(String g) {
    return switch (g) {
      case "|>", "^" -> End.EXTENDS;
      case ">>" -> End.OPEN_ARROW;
      case ">" -> End.ARROW;
      case "*" -> End.COMPOSITION;
      case "o" -> End.AGGREGATION;
      case "+" -> End.NESTED;
      case "#" -> End.SQUARE;
      case "x" -> End.CROSS;
      case "0" -> End.CIRCLE;
      case "()", "(" -> End.LOLLIPOP;
      case "}", "{" -> End.CROW_MANY;
      case "o{" -> End.CROW_ZERO_MANY;
      case "|{" -> End.CROW_ONE_MANY;
      case "||" -> End.CROW_ONE;
      case "|o", "o|" -> End.CROW_ZERO_ONE;
      default -> End.NONE;
    };
  }
}
