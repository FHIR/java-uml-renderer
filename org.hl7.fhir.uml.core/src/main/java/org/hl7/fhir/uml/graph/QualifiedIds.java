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

import java.util.HashMap;
import java.util.Map;

/**
 * The ids of a parser's map, found by a group and a name without building {@code group + "." + name} (decision 1406).
 * The parsers look an entity up as {@code prefix(group) + name} in every enclosing group, where {@code prefix} is
 * {@code ""} for the top level and {@code group + "."} otherwise. Built as a string, that copies the group's id on every
 * lookup, which is quadratic for a long package name and many references in it.
 *
 * <p>Each id is kept under a key that stands for the text {@code head + "." + tail} ({@code tail} alone when the head is
 * empty) without copying it. An id added with the group it was created in has that group as its head; any other id has
 * an empty head. A lookup key holds the group and the name as given. Keys hash and compare as the text they stand for
 * ({@link String#hashCode()} and {@link String#compareTo} of that text), so {@link #find} returns the id equal to
 * {@code prefix(group) + name} exactly, whatever group the id was created in. When the two keys' heads are the same
 * string object (the usual case: the parsers hand the group ids around, they do not rebuild them) only the tails are
 * compared; otherwise the texts are compared character by character. A collision of hashes falls back to the map's
 * ordered bins, as for a map of strings.
 */
public final class QualifiedIds {

  private final Map<Key, String> ids = new HashMap<>();

  /**
   * Adds {@code id}, created in {@code group} when {@code id} is {@code prefix(group)} followed by a name (else the
   * group is ignored). An id already present is kept as it was.
   */
  public void add(String id, String group) {
    Key k = group != null && !group.isEmpty() && id.length() > group.length() && id.charAt(group.length()) == '.'
        && id.startsWith(group) ? new Key(group, id.substring(group.length() + 1)) : new Key("", id);
    ids.putIfAbsent(k, id);
  }

  /** Removes {@code id}. */
  public void remove(String id) {
    ids.remove(new Key("", id));
  }

  /** The id equal to {@code prefix(group) + name}, as it was added, or null. */
  public String find(String group, String name) {
    return ids.get(new Key(group, name));
  }

  /**
   * The name that {@code prefix(group)} is followed by in {@code prefix(...prefix(prefix(group) + parts[0]) + ...) +
   * parts[n - 1]}, the id of a dotted reference walked part by part: the parts joined by dots, where a part with nothing
   * before it (an empty group and only empty parts so far) adds no dot.
   */
  public static String joined(String group, String[] parts) {
    if (!group.isEmpty()) {
      return String.join(".", parts);
    }
    StringBuilder b = new StringBuilder();
    for (String p : parts) {
      if (b.length() > 0) {
        b.append('.');
      }
      b.append(p);
    }
    return b.toString();
  }

  /** The text {@code head.isEmpty() ? tail : head + "." + tail}, kept in its parts. */
  private static final class Key implements Comparable<Key> {
    private final String head;
    private final String tail;
    private final int length;
    private final int hash;

    Key(String head, String tail) {
      this.head = head;
      this.tail = tail;
      if (head.isEmpty()) {
        length = tail.length();
        hash = tail.hashCode();
      } else {
        length = head.length() + 1 + tail.length();
        // String.hashCode of head + "." + tail: h(s + t) = h(s) * 31^|t| + h(t)
        hash = (head.hashCode() * 31 + '.') * pow31(tail.length()) + tail.hashCode();
      }
    }

    private static int pow31(int n) {
      int result = 1;
      int base = 31;
      for (int e = n; e > 0; e >>= 1) {
        if ((e & 1) != 0) {
          result *= base;
        }
        base *= base;
      }
      return result;
    }

    private char charAt(int i) {
      if (head.isEmpty()) {
        return tail.charAt(i);
      }
      int h = head.length();
      return i < h ? head.charAt(i) : i == h ? '.' : tail.charAt(i - h - 1);
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) {
        return true;
      }
      if (!(o instanceof Key k) || k.hash != hash || k.length != length) {
        return false;
      }
      if (k.head == head) {
        return k.tail.equals(tail);
      }
      return compareTo(k) == 0;
    }

    @Override
    public int compareTo(Key k) {
      if (k.head == head) {
        // the same head (or both empty) and the same dot after it: the order of the tails
        return tail.compareTo(k.tail);
      }
      int n = Math.min(length, k.length);
      for (int i = 0; i < n; i++) {
        char a = charAt(i);
        char b = k.charAt(i);
        if (a != b) {
          return a - b;
        }
      }
      return length - k.length;
    }
  }
}
