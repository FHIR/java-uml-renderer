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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Adds numeric context to existing assertions that check geometry as SVG fragments or patterns. */
public final class FontGeometryEvidence {
  private static final Pattern TAG = Pattern.compile("<([a-zA-Z][\\w:-]*)\\b[^>]*>");
  private static final Pattern ATTRIBUTE = Pattern.compile("([\\w:-]+)=\"([^\"]*)\"");
  private static final Pattern NUMBER = Pattern.compile("-?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:px)?");

  private FontGeometryEvidence() {}

  public static boolean contains(String svg, String expected) {
    boolean found = svg.contains(expected);
    return matched(found, svg, expected);
  }

  public static boolean matched(boolean found, String svg, String expected) {
    if (!found) {
      FontEvidence.expectation("geometry expected=" + FontEvidence.quoted(expected)
          + " measured candidate=" + FontEvidence.quoted(nearest(svg, expected)));
    }
    return found;
  }

  private static String nearest(String svg, String expected) {
    Matcher tag = TAG.matcher(expected + ">");
    String kind = tag.find() ? tag.group(1) : "";
    Map<String, String> wanted = attributes(expected);
    // A regex may contain groups inside the quoted values. Use its literal attributes to choose a candidate.
    wanted.values().removeIf(value -> value.isEmpty() || value.contains("\\") || value.contains("["));
    double best = Double.POSITIVE_INFINITY;
    String nearest = "unavailable";
    Matcher elements = TAG.matcher(svg);
    while (elements.find()) {
      if (!kind.isEmpty() && !kind.equals(elements.group(1))) {
        continue;
      }
      Map<String, String> seen = attributes(elements.group());
      if (!seen.keySet().containsAll(wanted.keySet())) {
        continue;
      }
      double distance = distance(wanted, seen);
      if (distance < best) {
        best = distance;
        List<String> relevant = new ArrayList<>();
        for (String attr : wanted.keySet()) {
          relevant.add(attr + "=\"" + seen.get(attr) + "\"");
        }
        nearest = "<" + elements.group(1) + " " + String.join(" ", relevant) + ">";
      }
    }
    return nearest;
  }

  private static Map<String, String> attributes(String tag) {
    Map<String, String> values = new LinkedHashMap<>();
    Matcher attributes = ATTRIBUTE.matcher(tag);
    while (attributes.find()) {
      values.put(attributes.group(1), attributes.group(2));
    }
    return values;
  }

  private static double distance(Map<String, String> expected, Map<String, String> measured) {
    double distance = 0;
    for (var attr : expected.entrySet()) {
      String x = attr.getValue();
      String y = measured.get(attr.getKey());
      if (x.equals(y)) {
        continue;
      }
      if (NUMBER.matcher(x).matches() && NUMBER.matcher(y).matches()) {
        distance += Math.abs(Double.parseDouble(x.replace("px", "")) - Double.parseDouble(y.replace("px", "")));
      } else {
        distance += 1000;
      }
    }
    return distance;
  }
}
