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
 * including surrogate pairs); numbers keep their written spelling. Nesting deeper than {@link #MAX_DEPTH} or more than
 * the value budget is refused like any other invalid text. Never throws.
 */
public final class JsonReader {

  /** Deepest nesting accepted. */
  public static final int MAX_DEPTH = 200;

  private final String s;
  private int pos;
  private int budget;

  private JsonReader(String text, int maxValues) {
    this.s = text;
    this.budget = maxValues;
  }

  /** Reads {@code text}; empty when it is not exactly one JSON value. */
  public static Optional<DataValue> read(String text, int maxValues) {
    try {
      JsonReader r = new JsonReader(text, maxValues);
      r.skipWs();
      DataValue v = r.value(0);
      r.skipWs();
      if (v == null || r.pos != r.s.length()) {
        return Optional.empty();
      }
      return Optional.of(v);
    } catch (StackOverflowError e) {
      return Optional.empty();
    }
  }

  private void skipWs() {
    while (pos < s.length()) {
      char c = s.charAt(pos);
      if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
        pos++;
      } else {
        break;
      }
    }
  }

  private DataValue value(int depth) {
    if (pos >= s.length() || depth > MAX_DEPTH || --budget < 0) {
      return null;
    }
    char c = s.charAt(pos);
    switch (c) {
      case '{':
        return object(depth);
      case '[':
        return array(depth);
      case '"': {
        String t = string();
        return t == null ? null : new DataValue.Scalar(DataValue.Kind.STRING, t);
      }
      case 't':
        return literal("true", DataValue.Kind.TRUE);
      case 'f':
        return literal("false", DataValue.Kind.FALSE);
      case 'n':
        return literal("null", DataValue.Kind.NULL);
      default:
        return c == '-' || (c >= '0' && c <= '9') ? number() : null;
    }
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
