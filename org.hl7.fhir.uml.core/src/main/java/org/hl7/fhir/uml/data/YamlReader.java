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
 * Reads the YAML subset the diagrams use: block mappings and sequences by indentation, inline sequences of plain
 * items, quoted and plain scalars, {@code #} comments. Every scalar is text (a mapping or inline map written in flow
 * style stays text). Document markers ({@code ---}), block scalars ({@code |}, {@code >}), tabs in the indentation and
 * anything else outside the subset give no result. A repeated key replaces the earlier value in place. Counts every
 * value and bounds collection nesting.
 */
public final class YamlReader {

  /** Zero-based safety ceiling from the original reader. */
  public static final int MAX_DEPTH = 100;

  private record Line(int indent, String text) {
  }

  private final List<Line> lines = new ArrayList<>();
  private final DataReadBudget budget;

  private YamlReader(int maxValues, int maxDepth) {
    this.budget = new DataReadBudget(maxValues, Math.min(maxDepth, MAX_DEPTH + 1));
  }

  /** Reads the lines of a YAML body; empty when they are invalid or exceed the reader's limits. */
  public static Optional<DataValue> read(List<String> source, int maxValues) {
    try {
      return read(source, maxValues, MAX_DEPTH + 1);
    } catch (DataReadBudget.Exceeded e) {
      return Optional.empty();
    }
  }

  /** Reads a YAML body, distinguishing invalid syntax from an exceeded limit. */
  static Optional<DataValue> read(List<String> source, int maxValues, int maxDepth) {
    YamlReader r = new YamlReader(maxValues, maxDepth);
    if (!r.prepare(source)) {
      return Optional.empty();
    }
    DataValue v = r.block(0, 0, 1);
    return r.pos == r.lines.size() ? Optional.ofNullable(v) : Optional.empty();
  }

  private int pos;

  private boolean prepare(List<String> source) {
    for (String raw : source) {
      int indent = 0;
      while (indent < raw.length() && raw.charAt(indent) == ' ') {
        indent++;
      }
      if (indent < raw.length() && raw.charAt(indent) == '\t') {
        return false;
      }
      String t = stripComment(raw.substring(indent)).stripTrailing();
      if (t.isEmpty()) {
        continue;
      }
      if (t.equals("---") || t.startsWith("--- ") || t.equals("...")) {
        return false;
      }
      lines.add(new Line(indent, t));
    }
    return !lines.isEmpty();
  }

  /** Cuts a comment: a {@code #} at the start or after a blank, outside quotes. */
  private static String stripComment(String t) {
    char quote = 0;
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (quote != 0) {
        if (c == quote) {
          quote = 0;
        }
      } else if ((c == '"' || c == '\'') && (i == 0 || isOpener(t.charAt(i - 1)))) {
        quote = c;
      } else if (c == '#' && (i == 0 || t.charAt(i - 1) == ' ' || t.charAt(i - 1) == '\t')) {
        return t.substring(0, i);
      }
    }
    return t;
  }

  private static boolean isOpener(char before) {
    return before == ' ' || before == ':' || before == '[' || before == ',' || before == '-';
  }

  private DataValue block(int at, int minIndent, int depth) {
    if (at >= lines.size()) {
      return null;
    }
    Line l = lines.get(at);
    if (l.indent < minIndent) {
      return null;
    }
    if (isItem(l.text)) {
      return sequence(at, l.indent, depth);
    }
    if (keyEnd(l.text) >= 0) {
      return mapping(at, l.indent, depth);
    }
    pos = at + 1;
    return scalar(l.text, depth);
  }

  private static boolean isItem(String t) {
    return t.equals("-") || t.startsWith("- ");
  }

  private DataValue sequence(int at, int indent, int depth) {
    budget.collection(depth);
    List<DataValue> items = new ArrayList<>();
    int i = at;
    while (i < lines.size() && lines.get(i).indent == indent && isItem(lines.get(i).text)) {
      String rest = lines.get(i).text.substring(1);
      int lead = 0;
      while (lead < rest.length() && rest.charAt(lead) == ' ') {
        lead++;
      }
      rest = rest.substring(lead);
      DataValue item;
      if (rest.isEmpty()) {
        if (i + 1 < lines.size() && lines.get(i + 1).indent > indent) {
          item = block(i + 1, indent + 1, depth + 1);
          if (item == null) {
            return null;
          }
          i = pos;
        } else {
          item = text("");
          i++;
        }
      } else if (isItem(rest) || keyEnd(rest) >= 0) {
        // "- key: v" and "- - x": the rest is a block of its own, indented past the dash
        lines.set(i, new Line(indent + 1 + lead, rest));
        item = block(i, indent + 1, depth + 1);
        if (item == null) {
          return null;
        }
        i = pos;
      } else {
        item = scalar(rest, depth + 1);
        if (item == null) {
          return null;
        }
        i++;
      }
      items.add(item);
    }
    pos = i;
    return new DataValue.Arr(items);
  }

  private DataValue mapping(int at, int indent, int depth) {
    budget.collection(depth);
    List<DataValue.Member> members = new ArrayList<>();
    int i = at;
    while (i < lines.size() && lines.get(i).indent == indent) {
      String t = lines.get(i).text;
      int ke = keyEnd(t);
      if (ke < 0 || isItem(t)) {
        break;
      }
      String key = unquote(t.substring(0, ke).strip());
      String rest = t.substring(ke + 1).strip();
      DataValue v;
      if (rest.isEmpty()) {
        if (i + 1 < lines.size() && lines.get(i + 1).indent > indent) {
          v = block(i + 1, indent + 1, depth + 1);
          if (v == null) {
            return null;
          }
          i = pos;
        } else if (i + 1 < lines.size() && lines.get(i + 1).indent == indent && isItem(lines.get(i + 1).text)) {
          v = sequence(i + 1, indent, depth + 1);
          if (v == null) {
            return null;
          }
          i = pos;
        } else {
          v = text("");
          i++;
        }
      } else {
        v = scalar(rest, depth + 1);
        if (v == null) {
          return null;
        }
        i++;
      }
      put(members, key, v);
    }
    if (i < lines.size() && lines.get(i).indent > indent) {
      return null; // deeper text that no key owns
    }
    pos = i;
    return new DataValue.Obj(members);
  }

  private static void put(List<DataValue.Member> members, String key, DataValue v) {
    for (int k = 0; k < members.size(); k++) {
      if (members.get(k).key().equals(key)) {
        members.set(k, new DataValue.Member(key, v));
        return;
      }
    }
    members.add(new DataValue.Member(key, v));
  }

  /** The index of the colon that ends a key, or -1 when the text is not a {@code key: value} entry. */
  private static int keyEnd(String t) {
    if (t.isEmpty() || t.charAt(0) == '[' || t.charAt(0) == '{' || t.charAt(0) == '|' || t.charAt(0) == '>') {
      return -1;
    }
    int i = 0;
    if (t.charAt(0) == '"' || t.charAt(0) == '\'') {
      char q = t.charAt(0);
      int close = t.indexOf(q, 1);
      if (close < 0) {
        return -1;
      }
      i = close + 1;
      while (i < t.length() && t.charAt(i) == ' ') {
        i++;
      }
      return i < t.length() && t.charAt(i) == ':' && (i + 1 == t.length() || t.charAt(i + 1) == ' ') ? i : -1;
    }
    for (; i < t.length(); i++) {
      if (t.charAt(i) == ':' && (i + 1 == t.length() || t.charAt(i + 1) == ' ')) {
        return i;
      }
    }
    return -1;
  }

  private static String unquote(String s) {
    if (s.length() >= 2 && (s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"'
        || s.charAt(0) == '\'' && s.charAt(s.length() - 1) == '\'')) {
      return s.substring(1, s.length() - 1);
    }
    return s;
  }

  private DataValue scalar(String t, int depth) {
    if (t.equals("|") || t.equals(">") || t.startsWith("|-") || t.startsWith(">-") || t.startsWith("|+")
        || t.startsWith(">+")) {
      return null; // block scalars are outside the subset
    }
    if (t.charAt(0) == '[' && t.endsWith("]")) {
      budget.collection(depth);
      String inner = t.substring(1, t.length() - 1).strip();
      return new DataValue.Arr(inner.isEmpty() ? List.of() : flowItems(inner));
    }
    return text(unquote(t));
  }

  private DataValue.Scalar text(String value) {
    budget.element();
    return new DataValue.Scalar(DataValue.Kind.TEXT, value);
  }

  private List<DataValue> flowItems(String s) {
    List<DataValue> items = new ArrayList<>();
    int start = 0;
    char quote = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (quote != 0) {
        if (c == quote) {
          quote = 0;
        }
      } else if (c == '"' || c == '\'') {
        quote = c;
      } else if (c == ',') {
        items.add(text(unquote(s.substring(start, i).strip())));
        start = i + 1;
      }
    }
    items.add(text(unquote(s.substring(start).strip())));
    return items;
  }
}
