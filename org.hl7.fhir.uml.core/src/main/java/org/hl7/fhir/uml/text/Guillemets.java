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

/**
 * The conversion of {@code <<x>>} written in a text to {@code «x»} (spec/text-nonlatin.md section 11): one place for
 * every text context. A pair is {@code <<}, text without angle brackets, {@code >>}; one space just inside each side is
 * dropped when the text is longer than that space. Brackets that do not pair stay as written.
 */
public final class Guillemets {

  private Guillemets() {
  }

  /**
   * The index of the {@code >>} that closes the {@code <<} at {@code open}, or -1 when the text up to the next angle
   * bracket does not end in one.
   */
  public static int close(String s, int open) {
    for (int i = open + 2; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '<') {
        return -1;
      }
      if (c == '>') {
        return i + 1 < s.length() && s.charAt(i + 1) == '>' ? i : -1;
      }
    }
    return -1;
  }

  /** The shown form of a pair whose text is {@code inner}. */
  public static String shown(String inner) {
    String t = inner;
    if (t.length() > 1 && t.charAt(0) == ' ') {
      t = t.substring(1);
    }
    if (t.length() > 1 && t.charAt(t.length() - 1) == ' ') {
      t = t.substring(0, t.length() - 1);
    }
    return "«" + t + "»";
  }

  /** {@code s} with every pair converted. */
  public static String apply(String s) {
    if (s == null || !s.contains("<<")) {
      return s;
    }
    StringBuilder sb = new StringBuilder(s.length());
    int i = 0;
    while (i < s.length()) {
      if (s.startsWith("<<", i)) {
        int end = close(s, i);
        if (end > 0) {
          sb.append(shown(s.substring(i + 2, end)));
          i = end + 2;
          continue;
        }
      }
      sb.append(s.charAt(i++));
    }
    return sb.toString();
  }
}
