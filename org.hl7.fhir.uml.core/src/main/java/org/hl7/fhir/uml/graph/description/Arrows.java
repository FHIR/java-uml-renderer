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

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;

/**
 * The arrow grammar of description diagrams (spec section 7.1): {@code left-end body right-end} with optional ends.
 * The patterns are anchored and have no nested unbounded repetition, so hostile lines are scanned in linear time.
 */
final class Arrows {

  private static final String LEFT = "(?:<\\||<<|<|@|\\*|o|\\+|#|x|\\^|0|\\(\\)|\\()";
  private static final String RIGHT = "(?:\\|>|>>|>|@|\\\\\\\\|\\*|o|\\+|#|x|\\^|0|\\(\\)|\\()";
  private static final String SEG = "(?:-++|\\.++|~++|=++)";
  private static final String MOD = "(?:\\[[^\\]]*\\]|(?i:up|down|left|right|norank|hidden|[udlr])|\\(0\\)|0\\)|\\(0)";
  private static final Pattern ARROW = Regex
      .compile("(?<l>" + LEFT + ")?(?<body>" + SEG + "(?:" + SEG + "|" + MOD + ")*+)(?<r>" + RIGHT + ")?");
  private static final Pattern PARTS = Regex
      .compile("\\[[^\\]]*\\]|(?i:up|down|left|right|norank|hidden|[udlr])|\\(0\\)|0\\)|\\(0|-+|\\.+|~+|=+");

  private Arrows() {
  }

  /** A scanned arrow; {@code end} is the index just after it, {@code error} is non-null for a bad bracket style. */
  record Scan(int end, LinkEnd leftEnd, LinkEnd rightEnd, boolean dotted, int length, Direction direction,
      boolean hidden, boolean norank, LinkStyle style, String error) {
  }

  /** Scans an arrow that starts exactly at {@code from}. */
  static Optional<Scan> scan(String t, int from) {
    Matcher m = Regex.on(ARROW, t);
    m.region(from, t.length());
    if (!m.lookingAt()) {
      return Optional.empty();
    }
    int end = m.end();
    if (end < t.length()) {
      char c = t.charAt(end);
      boolean ok = Character.isWhitespace(c) || c == '"' || c == '[' || c == '(' || c == ':'
          || Character.isLetterOrDigit(c) || c == '_' || c == '$';
      if (!ok) {
        return Optional.empty();
      }
    }
    String l = m.group("l");
    String r = m.group("r");
    String body = m.group("body");
    LinkEnd le = l == null ? LinkEnd.NONE : end(l, true);
    LinkEnd re = r == null ? LinkEnd.NONE : end(r, false);
    boolean dotted = false;
    boolean doubleBody = body.charAt(0) == '=';
    int length = 0;
    Direction dir = null;
    boolean hidden = false;
    boolean norank = false;
    String colour = "";
    boolean dashed = false;
    boolean dottedStyle = false;
    boolean tilde = false;
    boolean bold = false;
    double thickness = 0;
    String error = null;
    Matcher p = Regex.on(PARTS, body);
    int pos = 0;
    while (pos < body.length() && p.find(pos) && p.start() == pos) {
      String part = p.group();
      pos = p.end();
      char c = part.charAt(0);
      String lp = part.toLowerCase(Locale.ROOT);
      if (c == '-' || c == '.' || c == '=' || c == '~') {
        length += part.length();
        dotted |= c == '.';
        tilde |= c == '~';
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
          } else if (!ls.equals("plain") && error == null && s.contains(";")) {
            error = "Syntax Error?";
          }
        }
      } else if (part.equals("(0)")) {
        le = LinkEnd.LOLLIPOP;
        re = LinkEnd.LOLLIPOP;
      } else if (part.equals("0)")) {
        re = LinkEnd.LOLLIPOP;
      } else if (part.equals("(0")) {
        le = LinkEnd.LOLLIPOP;
      } else if (lp.equals("norank")) {
        norank = true;
      } else if (lp.equals("hidden")) {
        hidden = true;
      } else {
        dir = direction(lp);
      }
    }
    return Optional.of(new Scan(end, le, re, dotted, length, dir, hidden, norank,
        new LinkStyle(colour, dashed, dottedStyle || tilde, bold || doubleBody, thickness), error));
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

  private static LinkEnd end(String g, boolean left) {
    return switch (g) {
      case "<|", "|>", "^" -> LinkEnd.EXTENDS;
      case "<<", ">>" -> LinkEnd.OPEN_ARROW;
      case "@" -> LinkEnd.DISC;
      case "\\\\" -> LinkEnd.HALF_ARROW;
      case "<", ">" -> LinkEnd.ARROW;
      case "*" -> LinkEnd.COMPOSITION;
      case "o" -> LinkEnd.AGGREGATION;
      case "+" -> LinkEnd.NESTED;
      case "#" -> LinkEnd.SQUARE;
      case "x" -> LinkEnd.CROSS;
      case "0" -> LinkEnd.CIRCLE;
      case "()", "(" -> LinkEnd.LOLLIPOP;
      default -> LinkEnd.NONE;
    };
  }
}
