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
package org.hl7.fhir.uml.svg;

import java.util.Locale;
import java.util.Set;

/**
 * The link-scheme allow-list (SEC-03). A link target is emitted only if it is an absolute
 * {@code http}, {@code https} or {@code mailto} URL, a relative reference, or a fragment. Everything
 * else ({@code javascript:}, {@code data:}, {@code vbscript:}, {@code file:}, protocol-relative
 * {@code //host} and so on) is refused.
 *
 * <p>Targets that contain control characters are refused outright: browsers drop tabs and newlines
 * inside a scheme, which would turn {@code java<TAB>script:} into a script URL.
 */
public final class LinkPolicy {

  private static final Set<String> SCHEMES = Set.of("http", "https", "mailto");
  private static final int MAX_LENGTH = 4096;

  private LinkPolicy() {}

  /** The trimmed target if it is allowed, else null. */
  public static String sanitize(String href) {
    if (href == null) {
      return null;
    }
    String h = href.strip();
    if (h.isEmpty() || h.length() > MAX_LENGTH) {
      return null;
    }
    for (int i = 0; i < h.length(); i++) {
      char c = h.charAt(i);
      if (c < 0x20 || c == 0x7F || c >= 0x80 && c <= 0x9F || c == '\\') {
        return null;
      }
    }
    if (h.startsWith("#")) {
      return h;
    }
    if (h.startsWith("//")) {
      return null;
    }
    int end = -1;
    for (int i = 0; i < h.length(); i++) {
      char c = h.charAt(i);
      if (c == ':' || c == '/' || c == '?' || c == '#') {
        end = i;
        break;
      }
    }
    if (end >= 0 && h.charAt(end) == ':') {
      String scheme = h.substring(0, end);
      if (!isSchemeSyntax(scheme)) {
        return null;
      }
      return SCHEMES.contains(scheme.toLowerCase(Locale.ROOT)) ? h : null;
    }
    return h;
  }

  /** True if {@link #sanitize} accepts the target. */
  public static boolean isAllowed(String href) {
    return sanitize(href) != null;
  }

  private static boolean isSchemeSyntax(String s) {
    if (s.isEmpty() || !isAsciiLetter(s.charAt(0))) {
      return false;
    }
    for (int i = 1; i < s.length(); i++) {
      char c = s.charAt(i);
      if (!(isAsciiLetter(c) || c >= '0' && c <= '9' || c == '+' || c == '-' || c == '.')) {
        return false;
      }
    }
    return true;
  }

  private static boolean isAsciiLetter(char c) {
    return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
  }
}
