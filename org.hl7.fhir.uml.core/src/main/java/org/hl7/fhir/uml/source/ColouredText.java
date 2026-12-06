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
package org.hl7.fhir.uml.source;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;

/** An optional colour token followed by optional colon-delimited inline text. */
public record ColouredText(String extra, String text) {
  private static final Pattern SPACED = Regex.compile("\\s*+(?::\\s*+(.*))?$");
  private static final Pattern ATTACHED = Regex.compile("\\s*+(?::(.*))?$");

  /** The graph note form requires a blank before a colour and strips blanks after the colon. */
  public static ColouredText separated(String line, int from) {
    return read(line, from, SPACED, true);
  }

  /** The activity note form accepts an attached colour and retains blanks after the colon. */
  public static ColouredText attached(String line, int from) {
    return read(line, from, ATTACHED, false);
  }

  private static ColouredText read(String line, int from, Pattern tail, boolean separated) {
    int length = line.length();
    int colour = from;
    while (colour < length && blank(line.charAt(colour))) {
      colour++;
    }
    Matcher end = Regex.on(tail, line);
    if (colour == length || line.charAt(colour) != '#' || separated && colour == from) {
      return end.region(from, length).matches() ? new ColouredText("", end.group(1)) : null;
    }
    int stop = colour + 1;
    while (stop < length && !blank(line.charAt(stop))) {
      stop++;
    }
    if (stop == colour + 1) {
      return null;
    }
    if (!end.region(stop, length).matches()) {
      // A shortened colour can only give back a colon. If the last one leaves a bad text tail, every earlier
      // colon leaves the same bad tail with more text in front of it.
      stop = line.lastIndexOf(':', stop - 1);
      if (stop <= colour + 1 || !end.region(stop, length).matches()) {
        return null;
      }
    }
    return new ColouredText(line.substring(separated ? from : colour, stop), end.group(1));
  }

  private static boolean blank(char c) {
    return " \t\n\u000B\f\r".indexOf(c) >= 0;
  }
}
