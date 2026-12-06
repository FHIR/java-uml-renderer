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
package org.hl7.fhir.uml.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A strict, bounded JSON reader. One value must make up the whole text. Strings are decoded (all JSON escapes,
 * including surrogate pairs); numbers keep their written spelling. Counts every value and bounds collection nesting.
 */
public final class JsonReader {

  /** Stack-safety ceiling on the number of open collections. */
  public static final int MAX_DEPTH = 201;

  private final String s;
  private final DataReadBudget budget;
  private int pos;

  private JsonReader(String text, int maxValues, int maxDepth) {
    this.s = text;
    this.budget = new DataReadBudget(maxValues, Math.min(maxDepth, MAX_DEPTH));
  }

  /** Reads {@code text}; empty when it is invalid or exceeds the reader's limits. */
  public static Optional<DataValue> read(String text, int maxValues) {
    try {
      return read(text, maxValues, MAX_DEPTH);
    } catch (DataReadBudget.Exceeded e) {
      return Optional.empty();
    }
  }

  /** Reads one JSON value, distinguishing invalid syntax from an exceeded limit. */
  static Optional<DataValue> read(String text, int maxValues, int maxDepth) {
    JsonReader r = new JsonReader(text, maxValues, maxDepth);
    r.skipWs();
    DataValue v = r.value(1);
    r.skipWs();
    return r.pos == r.s.length() ? Optional.ofNullable(v) : Optional.empty();
  }

  private void skipWs() {
    while (pos < s.length() && whitespace(s.charAt(pos))) {
      pos++;
    }
  }

  private static boolean whitespace(char c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\r';
  }

  private boolean scalarBoundary() {
    if (pos == s.length()) {
      return true;
    }
    char c = s.charAt(pos);
    return whitespace(c) || c == ',' || c == ']' || c == '}';
  }

  private DataValue value(int depth) {
    if (pos >= s.length()) {
      return null;
    }
    char c = s.charAt(pos);
    if (c == '{' || c == '[') {
      budget.collection(depth);
      return c == '{' ? object(depth) : array(depth);
    }
    DataValue scalar = switch (c) {
      case '"' -> {
        String t = string();
        yield t == null ? null : new DataValue.Scalar(DataValue.Kind.STRING, t);
      }
      case 't' -> literal("true", DataValue.Kind.TRUE);
      case 'f' -> literal("false", DataValue.Kind.FALSE);
      case 'n' -> literal("null", DataValue.Kind.NULL);
      default -> c == '-' || (c >= '0' && c <= '9') ? number() : null;
    };
    if (scalar == null || !scalarBoundary()) {
      return null;
    }
    budget.element();
    return scalar;
  }

  private DataValue literal(String word, DataValue.Kind kind) {
    if (!s.startsWith(word, pos)) {
      return null;
    }
    pos += word.length();
    return new DataValue.Scalar(kind, word);
  }

  private DataValue number() {
    int start = pos;
    if (s.charAt(pos) == '-') {
      pos++;
    }
    if (pos >= s.length()) {
      return null;
    }
    if (s.charAt(pos) == '0') {
      pos++;
    } else if (digit(pos)) {
      while (digit(pos)) {
        pos++;
      }
    } else {
      return null;
    }
    if (pos < s.length() && s.charAt(pos) == '.') {
      pos++;
      if (!digit(pos)) {
        return null;
      }
      while (digit(pos)) {
        pos++;
      }
    }
    if (pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
      pos++;
      if (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) {
        pos++;
      }
      if (!digit(pos)) {
        return null;
      }
      while (digit(pos)) {
        pos++;
      }
    }
    return new DataValue.Scalar(DataValue.Kind.NUMBER, s.substring(start, pos));
  }

  private boolean digit(int i) {
    return i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9';
  }

  private String string() {
    pos++; // opening quote
    StringBuilder b = new StringBuilder();
    while (pos < s.length()) {
      char c = s.charAt(pos++);
      if (c == '"') {
        return b.toString();
      }
      if (c < 0x20) {
        return null;
      }
      if (c != '\\') {
        b.append(c);
        continue;
      }
      if (pos >= s.length()) {
        return null;
      }
      char e = s.charAt(pos++);
      switch (e) {
        case '"', '\\', '/' -> b.append(e);
        case 'b' -> b.append('\b');
        case 'f' -> b.append('\f');
        case 'n' -> b.append('\n');
        case 'r' -> b.append('\r');
        case 't' -> b.append('\t');
        case 'u' -> {
          if (pos + 4 > s.length()) {
            return null;
          }
          int cp = 0;
          for (int i = 0; i < 4; i++) {
            int d = Character.digit(s.charAt(pos + i), 16);
            if (d < 0) {
              return null;
            }
            cp = cp * 16 + d;
          }
          pos += 4;
          b.append((char) cp);
        }
        default -> {
          return null;
        }
      }
    }
    return null;
  }

  private DataValue array(int depth) {
    pos++;
    List<DataValue> items = new ArrayList<>();
    skipWs();
    if (pos < s.length() && s.charAt(pos) == ']') {
      pos++;
      return new DataValue.Arr(items);
    }
    while (true) {
      skipWs();
      DataValue v = value(depth + 1);
      if (v == null) {
        return null;
      }
      items.add(v);
      skipWs();
      if (pos >= s.length()) {
        return null;
      }
      char c = s.charAt(pos++);
      if (c == ']') {
        return new DataValue.Arr(items);
      }
      if (c != ',') {
        return null;
      }
    }
  }

  private DataValue object(int depth) {
    pos++;
    List<DataValue.Member> members = new ArrayList<>();
    skipWs();
    if (pos < s.length() && s.charAt(pos) == '}') {
      pos++;
      return new DataValue.Obj(members);
    }
    while (true) {
      skipWs();
      if (pos >= s.length() || s.charAt(pos) != '"') {
        return null;
      }
      String key = string();
      if (key == null) {
        return null;
      }
      skipWs();
      if (pos >= s.length() || s.charAt(pos++) != ':') {
        return null;
      }
      skipWs();
      DataValue v = value(depth + 1);
      if (v == null) {
        return null;
      }
      members.add(new DataValue.Member(key, v));
      skipWs();
      if (pos >= s.length()) {
        return null;
      }
      char c = s.charAt(pos++);
      if (c == '}') {
        return new DataValue.Obj(members);
      }
      if (c != ',') {
        return null;
      }
    }
  }
}
