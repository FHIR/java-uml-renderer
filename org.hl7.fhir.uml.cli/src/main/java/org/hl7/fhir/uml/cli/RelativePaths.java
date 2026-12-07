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
package org.hl7.fhir.uml.cli;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Writes paths in diagnostics relative to the folder the command started in (decision 1440), so a log does not show
 * where that folder is: a build server's workspace layout, a user name. Every line printed to the stream is rewritten:
 * the start folder's absolute name followed by a separator is removed, and the folder's own name becomes {@code .}.
 * The name must start a path (not follow other characters of a name) and must not be followed by {@code ..}. Paths
 * outside the start folder, and anything else, are printed as they are. Only names are compared; nothing is
 * read from the file system.
 */
final class RelativePaths {

  private final List<String> prefixes = new ArrayList<>();

  /** Rewrites paths under {@code start}, which is made absolute and normalised. */
  RelativePaths(Path start) {
    String abs = Objects.requireNonNull(start, "start").toAbsolutePath().normalize().toString();
    // a root folder ("/" or "C:\") would rewrite every absolute path into a relative one that means the same
    if (start.toAbsolutePath().normalize().getParent() != null) {
      prefixes.add(abs);
      String other = abs.indexOf('\\') >= 0 ? abs.replace('\\', '/') : null;
      if (other != null) {
        prefixes.add(other);
      }
    }
  }

  /** {@code text} with each path under the start folder written relative to it. */
  String rewrite(String text) {
    if (text == null) {
      return null;
    }
    String s = text;
    for (String prefix : prefixes) {
      StringBuilder b = new StringBuilder(s.length());
      int from = 0;
      for (int at = s.indexOf(prefix); at >= 0; at = s.indexOf(prefix, from)) {
        int end = at + prefix.length();
        char next = end < s.length() ? s.charAt(end) : '\0';
        b.append(s, from, at);
        if (at > 0 && partOfAName(s.charAt(at - 1)) || parentStep(s, end + 1) && (next == '/' || next == '\\')) {
          // the folder's name inside a longer path (/data/work for /work), or a path that leaves it (/work/../x)
          b.append(prefix);
          from = end;
        } else if (next == '/' || next == '\\') {
          from = end + 1;
        } else if (end == s.length() || !partOfAName(next)) {
          b.append('.');
          from = end;
        } else {
          // a longer name that only starts like the folder (/work2 for /work)
          b.append(prefix);
          from = end;
        }
      }
      b.append(s, from, s.length());
      s = b.toString();
    }
    return s;
  }

  /** True when {@code s} has the segment {@code ..} at {@code at}. */
  private static boolean parentStep(String s, int at) {
    if (!s.startsWith("..", at)) {
      return false;
    }
    int end = at + 2;
    return end == s.length() || s.charAt(end) == '/' || s.charAt(end) == '\\' || !partOfAName(s.charAt(end));
  }

  private static boolean partOfAName(char c) {
    return !Character.isWhitespace(c) && ":;,'\")]>".indexOf(c) < 0;
  }

  /** A stream that writes to {@code target}, with each printed string rewritten. */
  PrintStream around(PrintStream target) {
    return new PrintStream(target, true) {
      @Override
      public void println(String x) {
        target.println(rewrite(x));
      }

      @Override
      public void print(String s) {
        target.print(rewrite(s));
      }

      @Override
      public void println(Object x) {
        println(String.valueOf(x));
      }
    };
  }
}
