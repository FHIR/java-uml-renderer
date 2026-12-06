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
package org.hl7.fhir.uml.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;

/**
 * SVG path data as absolute segments, shared by the Open Iconic icons and the sprites. Every segment is one of
 * {@code M}, {@code L}, {@code C} or {@code A} with absolute operands: relative commands are made absolute, a closing
 * {@code z} emits nothing (the closing line is explicit), a smooth cubic that does not follow a cubic uses its own
 * second control point, and a quadratic ({@code Q}, {@code T}) is written as a cubic with both control points at the
 * quadratic's one (spec/sprites.md 3.2). Parsing stops quietly at the first malformed operand.
 */
final class PathSegments {

  /** A number; possessive so that a failing context never re-scans a long digit run. */
  private static final Pattern NUM = Regex.compile("[-+]?+(?:\\d++(?:\\.\\d*+)?+|\\.\\d++)(?:[eE][-+]?+\\d++)?+");

  /** One absolute segment: {@code M}, {@code L}, {@code C} or {@code A}, with its operands. */
  record Seg(char op, double[] a) {}

  private PathSegments() {}

  /** The segments of {@code d}. */
  static List<Seg> parse(String d) {
    return parse(d, Integer.MAX_VALUE);
  }

  /**
   * The segments of {@code d}, stopping as soon as there are more than {@code max}: a result longer than {@code max}
   * means the path is over the caller's bound (the rest is not read).
   */
  static List<Seg> parse(String d, int max) {
    List<Seg> out = new ArrayList<>();
    int[] pos = {0};
    double cx = 0;
    double cy = 0;
    double sx = 0;
    double sy = 0;
    double lastX = 0; // the second control point of the previous cubic, or the control point of the previous quad
    double lastY = 0;
    char prev = ' '; // 'C' after a cubic, 'Q' after a quadratic, else ' '
    char cmd = ' ';
    int n = d.length();
    while (out.size() <= max) {
      skipSep(d, pos);
      if (pos[0] >= n) {
        break;
      }
      char c = d.charAt(pos[0]);
      if (Character.isLetter(c)) {
        cmd = c;
        pos[0]++;
        if (cmd == 'z' || cmd == 'Z') {
          cx = sx;
          cy = sy;
          prev = ' ';
          continue;
        }
      } else if (cmd == ' ' || cmd == 'z' || cmd == 'Z') {
        break;
      }
      boolean rel = Character.isLowerCase(cmd);
      char up = Character.toUpperCase(cmd);
      double[] a = switch (up) {
        case 'M', 'L', 'T' -> nums(d, pos, 2);
        case 'H', 'V' -> nums(d, pos, 1);
        case 'C' -> nums(d, pos, 6);
        case 'S', 'Q' -> nums(d, pos, 4);
        case 'A' -> arc(d, pos);
        default -> null;
      };
      if (a == null) {
        break;
      }
      double bx = rel ? cx : 0;
      double by = rel ? cy : 0;
      switch (up) {
        case 'M' -> {
          cx = bx + a[0];
          cy = by + a[1];
          sx = cx;
          sy = cy;
          out.add(new Seg('M', new double[] {cx, cy}));
          cmd = rel ? 'l' : 'L'; // further pairs after a move are line segments
          prev = ' ';
        }
        case 'L' -> {
          cx = bx + a[0];
          cy = by + a[1];
          out.add(new Seg('L', new double[] {cx, cy}));
          prev = ' ';
        }
        case 'H' -> {
          cx = bx + a[0];
          out.add(new Seg('L', new double[] {cx, cy}));
          prev = ' ';
        }
        case 'V' -> {
          cy = by + a[0];
          out.add(new Seg('L', new double[] {cx, cy}));
          prev = ' ';
        }
        case 'C' -> {
          out.add(new Seg('C', new double[] {bx + a[0], by + a[1], bx + a[2], by + a[3], bx + a[4], by + a[5]}));
          lastX = bx + a[2];
          lastY = by + a[3];
          cx = bx + a[4];
          cy = by + a[5];
          prev = 'C';
        }
        case 'S' -> {
          double c2x = bx + a[0];
          double c2y = by + a[1];
          // after a cubic the first control point is the reflection of the previous second one; otherwise it
          // is the segment's own second control point (spec/openiconic.md 1.1 point 3)
          double c1x = prev == 'C' ? 2 * cx - lastX : c2x;
          double c1y = prev == 'C' ? 2 * cy - lastY : c2y;
          out.add(new Seg('C', new double[] {c1x, c1y, c2x, c2y, bx + a[2], by + a[3]}));
          lastX = c2x;
          lastY = c2y;
          cx = bx + a[2];
          cy = by + a[3];
          prev = 'C';
        }
        case 'Q' -> {
          double qx = bx + a[0];
          double qy = by + a[1];
          out.add(new Seg('C', new double[] {qx, qy, qx, qy, bx + a[2], by + a[3]}));
          lastX = qx;
          lastY = qy;
          cx = bx + a[2];
          cy = by + a[3];
          prev = 'Q';
        }
        case 'T' -> {
          double qx = prev == 'Q' ? 2 * cx - lastX : cx;
          double qy = prev == 'Q' ? 2 * cy - lastY : cy;
          out.add(new Seg('C', new double[] {qx, qy, qx, qy, bx + a[0], by + a[1]}));
          lastX = qx;
          lastY = qy;
          cx = bx + a[0];
          cy = by + a[1];
          prev = 'Q';
        }
        default -> { // A
          out.add(new Seg('A', new double[] {a[0], a[1], a[2], a[3], a[4], bx + a[5], by + a[6]}));
          cx = bx + a[5];
          cy = by + a[6];
          prev = ' ';
        }
      }
    }
    return out;
  }

  private static void skipSep(String d, int[] pos) {
    while (pos[0] < d.length() && (Character.isWhitespace(d.charAt(pos[0])) || d.charAt(pos[0]) == ',')) {
      pos[0]++;
    }
  }

  private static double[] nums(String d, int[] pos, int count) {
    double[] v = new double[count];
    for (int i = 0; i < count; i++) {
      Double x = number(d, pos);
      if (x == null) {
        return null;
      }
      v[i] = x;
    }
    return v;
  }

  private static Double number(String d, int[] pos) {
    skipSep(d, pos);
    Matcher m = Regex.on(NUM, d);
    m.region(pos[0], d.length());
    if (!m.lookingAt()) {
      return null;
    }
    pos[0] = m.end();
    return Double.parseDouble(m.group());
  }

  /** Arc operands: rx ry rotation large-arc sweep x y; the flags may follow each other without separators. */
  private static double[] arc(String d, int[] pos) {
    double[] v = new double[7];
    for (int i = 0; i < 7; i++) {
      if (i == 3 || i == 4) {
        skipSep(d, pos);
        if (pos[0] >= d.length() || d.charAt(pos[0]) != '0' && d.charAt(pos[0]) != '1') {
          return null;
        }
        v[i] = d.charAt(pos[0]) - '0';
        pos[0]++;
      } else {
        Double x = number(d, pos);
        if (x == null) {
          return null;
        }
        v[i] = x;
      }
    }
    return v;
  }
}
