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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a graph note's target and the optional colours, links and inline text that follow it. */
public final class NoteHeader {
  private static final Pattern TARGET = Pattern.compile("\"[^\"]*\"|(?:[^\\s:#\"]++|::)++");
  private static final Pattern WRAPPED = Pattern.compile("\\([^)]*\\)|\\[[^\\]]*\\]");
  private static final Pattern END = Pattern.compile("\\s*(?::\\s*(.*))?$");
  private static final Pattern SINGLE_COLOUR = Pattern.compile("((?:\\s+#\\S+)?)\\s*(?::\\s*(.*))?$");

  private NoteHeader() {
  }

  /** The raw suffix tokens and inline text, which is null when a separate body follows the header. */
  public record Tail(String extras, String text) {
  }

  /** The target as written and the tail that follows it. */
  public record Target(String name, Tail tail) {
  }

  /** Reads a target after the note prefix. Description notes also accept parenthesized and bracketed targets. */
  public static Target target(String line, int from, boolean description) {
    if (description) {
      Matcher wrapped = WRAPPED.matcher(line).region(from, line.length());
      if (wrapped.lookingAt()) {
        Tail tail = singleColour(line, wrapped.end());
        if (tail != null) {
          return new Target(wrapped.group(), tail);
        }
      }
    }
    Matcher target = TARGET.matcher(line).region(from, line.length());
    if (!target.lookingAt()) {
      return null;
    }
    int end = target.end();
    Tail tail = description ? singleColour(line, end) : tail(line, end);
    if (tail == null && line.charAt(from) != '"') {
      // The last pair inside the target can start the inline text if the longest match leaves an invalid tail.
      int pair = line.lastIndexOf("::", end - 2);
      if (pair > from) {
        end = pair;
        tail = description ? singleColour(line, end) : tail(line, end);
      }
    }
    return tail == null ? null : new Target(line.substring(from, end), tail);
  }

  /** The description family accepts one colour before the inline text. */
  private static Tail singleColour(String line, int from) {
    Matcher m = SINGLE_COLOUR.matcher(line).region(from, line.length());
    return m.matches() ? new Tail(m.group(1), m.group(2)) : null;
  }

  /** The other graph families accept any number of colour and link tokens. */
  public static Tail tail(String line, int from) {
    Matcher end = END.matcher(line).region(from, line.length());
    if (end.matches()) {
      return new Tail("", end.group(1));
    }
    if (from == line.length() || !blank(line.charAt(from))) {
      return null;
    }
    int extrasEnd = extrasEnd(line, from);
    if (extrasEnd < 0) {
      return null;
    }
    end.region(extrasEnd, line.length());
    return end.matches() ? new Tail(line.substring(from, extrasEnd), end.group(1)) : null;
  }

  /**
   * Resolves each suffix once, from right to left. The old grammar tries a colour's longest token and a link's
   * earliest closing brackets first. A colour can give back a colon, and a link can try a later close when the
   * suffix after its first close is invalid. Recording the valid suffixes avoids a recursive search.
   */
  private static int extrasEnd(String line, int from) {
    int length = line.length();
    int[] suffix = new int[length + 1];
    int[] close = new int[length + 1];
    suffix[length] = length;
    close[length] = -1;
    int lastLineEnd = length - 1;
    while (lastLineEnd >= from && !lineEnd(line.charAt(lastLineEnd))) {
      lastLineEnd--;
    }
    int nextToken = length;
    int tokenEnd = length;
    int lastColon = -1;
    for (int i = length - 1; i >= from; i--) {
      char c = line.charAt(i);
      if (blank(c)) {
        suffix[i] = -1;
        if (nextToken < length && line.charAt(nextToken) == '#' && tokenEnd > nextToken + 1) {
          suffix[i] = suffix[tokenEnd];
          if (suffix[i] < 0 && lastColon > nextToken + 1) {
            suffix[i] = lastColon;
          }
        } else if (line.startsWith("[[", nextToken) && close[nextToken + 2] >= 0) {
          suffix[i] = suffix[close[nextToken + 2]];
        }
        if (suffix[i] < 0 && (nextToken == length || line.charAt(nextToken) == ':' && suffix[nextToken] >= 0)) {
          suffix[i] = i;
        }
      } else {
        if (nextToken > i + 1) {
          tokenEnd = i + 1;
          lastColon = -1;
        }
        boolean inline = c == ':' && nextToken > lastLineEnd;
        suffix[i] = inline ? i : -1;
        if (inline && lastColon < 0) {
          lastColon = i;
        }
        nextToken = i;
      }
      if (lineEnd(c)) {
        close[i] = -1;
      } else if (line.startsWith("]]", i) && suffix[i + 2] >= 0) {
        close[i] = i + 2;
      } else {
        close[i] = close[i + 1];
      }
    }
    return suffix[from];
  }

  private static boolean blank(char c) {
    return " \t\n\u000B\f\r".indexOf(c) >= 0;
  }

  private static boolean lineEnd(char c) {
    return "\n\r\u0085\u2028\u2029".indexOf(c) >= 0;
  }
}
