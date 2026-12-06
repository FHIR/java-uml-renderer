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
package org.hl7.fhir.uml.sequence;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.layout.Regex;

/**
 * Recogniser for the message statement: {@code left arrow right [shortcuts] [: label]}. It only splits the text; the
 * parser decides what the pieces mean.
 */
final class MessageSyntax {

  /** One side of an arrow. */
  record Endpoint(End end, String name, boolean quoted) {
  }

  /**
   * A recognised message line.
   *
   * @param leftTip  what is written at the left end
   * @param rightTip what is written at the right end
   * @param dashes   number of dashes outside the bracket
   * @param style    the comma separated words inside {@code -[...]>}
   * @param rest     the text after the right end (shortcuts and label)
   */
  record Arrow(Endpoint left, Endpoint right, Tip leftTip, Tip rightTip, int dashes, List<String> style, String rest) {
  }

  private MessageSyntax() {
  }

  /** A character an unquoted participant name may hold: letters, digits, underscore, dot, at sign. */
  static boolean isNameChar(char c) {
    return Character.isLetterOrDigit(c) || c == '_' || c == '.' || c == '@';
  }

  /** Reads an unquoted name starting at {@code p}; returns its end, or {@code p} if there is none. */
  static int nameEnd(String s, int p) {
    int q = p;
    while (q < s.length() && isNameChar(s.charAt(q))) {
      q++;
    }
    return q;
  }

  static int skipWs(String s, int p) {
    while (p < s.length() && (s.charAt(p) == ' ' || s.charAt(p) == '\t')) {
      p++;
    }
    return p;
  }

  /** Splits a message line, or returns null when the text is not shaped like one. */
  static Arrow scan(String s) {
    int n = s.length();
    if (n == 0) {
      return null;
    }
    int p = 0;
    Endpoint left;
    char c = s.charAt(0);
    if (c == '"') {
      int q = s.indexOf('"', 1);
      if (q < 2) {
        return null;
      }
      left = new Endpoint(End.PARTICIPANT, s.substring(1, q), true);
      p = q + 1;
    } else if (c == '[') {
      left = new Endpoint(End.LEFT_BORDER, null, false);
      p = 1;
    } else if (c == '?' && n > 1 && (s.charAt(1) == '-' || s.charAt(1) == '<')) {
      left = new Endpoint(End.INCOMING, null, false);
      p = 1;
    } else if (isNameChar(c)) {
      int q = nameEnd(s, 0);
      left = new Endpoint(End.PARTICIPANT, s.substring(0, q), false);
      p = q;
    } else {
      return null;
    }
    p = skipWs(s, p);

    Tip.Marker leftMarker = Tip.Marker.NONE;
    if (p + 1 < n && (s.charAt(p) == 'o' || s.charAt(p) == 'x') && "-<\\/".indexOf(s.charAt(p + 1)) >= 0) {
      leftMarker = s.charAt(p) == 'o' ? Tip.Marker.CIRCLE : Tip.Marker.CROSS;
      p++;
    }
    Head leftHead = Head.NONE;
    if (s.startsWith("<<", p) && startsBody(s, p + 2)) {
      leftHead = Head.THIN;
      p += 2;
    } else if (s.startsWith("<", p) && startsBody(s, p + 1)) {
      leftHead = Head.FILLED;
      p += 1;
    } else if (s.startsWith("\\\\", p) && startsBody(s, p + 2)) {
      leftHead = Head.THIN_HALF_LOWER;
      p += 2;
    } else if (s.startsWith("//", p) && startsBody(s, p + 2)) {
      leftHead = Head.THIN_HALF_UPPER;
      p += 2;
    } else if (s.startsWith("\\", p) && startsBody(s, p + 1)) {
      leftHead = Head.HALF_LOWER;
      p += 1;
    } else if (s.startsWith("/", p) && startsBody(s, p + 1)) {
      leftHead = Head.HALF_UPPER;
      p += 1;
    }

    if (!startsBody(s, p)) {
      return null;
    }
    int dashes = 0;
    List<String> style = new ArrayList<>();
    while (p < n && s.charAt(p) == '-') {
      dashes++;
      p++;
    }
    if (p < n && s.charAt(p) == '[') {
      int q = s.indexOf(']', p);
      if (q < 0) {
        return null;
      }
      for (String part : Regex.split(s.substring(p + 1, q), ",", -1)) {
        style.add(part.strip());
      }
      p = q + 1;
      while (p < n && s.charAt(p) == '-') {
        dashes++;
        p++;
      }
    }

    Head rightHead = Head.NONE;
    if (s.startsWith(">>", p)) {
      rightHead = Head.THIN;
      p += 2;
    } else if (s.startsWith(">", p)) {
      rightHead = Head.FILLED;
      p += 1;
    } else if (s.startsWith("\\\\", p)) {
      rightHead = Head.THIN_HALF_UPPER;
      p += 2;
    } else if (s.startsWith("//", p)) {
      rightHead = Head.THIN_HALF_LOWER;
      p += 2;
    } else if (s.startsWith("\\", p)) {
      rightHead = Head.HALF_UPPER;
      p += 1;
    } else if (s.startsWith("/", p)) {
      rightHead = Head.HALF_LOWER;
      p += 1;
    }
    Tip.Marker rightMarker = Tip.Marker.NONE;
    if (p < n && (s.charAt(p) == 'o' || s.charAt(p) == 'x')
        && (p + 1 == n || !isNameChar(s.charAt(p + 1)))) {
      rightMarker = s.charAt(p) == 'o' ? Tip.Marker.CIRCLE : Tip.Marker.CROSS;
      p++;
    }
    if (leftHead == Head.NONE && rightHead == Head.NONE && leftMarker == Tip.Marker.NONE
        && rightMarker == Tip.Marker.NONE) {
      return null;
    }

    Endpoint right;
    if (p < n && s.charAt(p) == ']') {
      right = new Endpoint(End.RIGHT_BORDER, null, false);
      p++;
    } else if (p < n && s.charAt(p) == '?') {
      right = new Endpoint(End.LOST, null, false);
      p++;
    } else {
      int q = skipWs(s, p);
      if (q < n && s.charAt(q) == '"') {
        int e = s.indexOf('"', q + 1);
        if (e < q + 2) {
          return null;
        }
        right = new Endpoint(End.PARTICIPANT, s.substring(q + 1, e), true);
        p = e + 1;
      } else if (q < n && isNameChar(s.charAt(q))) {
        int e = nameEnd(s, q);
        right = new Endpoint(End.PARTICIPANT, s.substring(q, e), false);
        p = e;
      } else {
        right = new Endpoint(End.UNSPECIFIED, null, false);
        p = q;
      }
    }
    String rest = s.substring(p);
    if (!restIsPlausible(rest)) {
      return null;
    }
    return new Arrow(left, right, new Tip(leftHead, leftMarker), new Tip(rightHead, rightMarker), dashes, style, rest);
  }

  /** The body of an arrow starts here: a dash, or a bracket of style words. */
  private static boolean startsBody(String s, int p) {
    return p < s.length() && (s.charAt(p) == '-' || s.charAt(p) == '[');
  }

  /** After the right end only shortcuts, a colour and a label may follow. */
  private static boolean restIsPlausible(String rest) {
    String r = rest.strip();
    if (r.isEmpty()) {
      return true;
    }
    char c = r.charAt(0);
    return c == ':' || c == '+' || c == '-' || c == '*' || c == '!' || c == '#';
  }
}
