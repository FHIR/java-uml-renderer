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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.style.Color;

/**
 * The {@code <style>} settings of a data diagram. Only the rules under {@code jsonDiagram} (or {@code yamlDiagram})
 * count; of those {@code node}, {@code highlight} and {@code arrow} are read, with the properties
 * {@code BackgroundColor}, {@code LineColor} and {@code FontColor}. Everything else is ignored.
 */
public final class DataStyle {

  private final Map<String, String> values;

  private DataStyle(Map<String, String> values) {
    this.values = values;
  }

  /** No settings. */
  public static DataStyle none() {
    return new DataStyle(Map.of());
  }

  /** Reads the lines between {@code <style>} and {@code </style>}. */
  static DataStyle read(List<String> lines, boolean yaml) {
    Map<String, String> out = new HashMap<>();
    List<String> stack = new ArrayList<>();
    String root = yaml ? "yamldiagram" : "jsondiagram";
    for (String raw : lines) {
      String t = raw.strip();
      if (t.isEmpty() || t.startsWith("'") || t.startsWith("//")) {
        continue;
      }
      if (t.endsWith("{")) {
        stack.add(t.substring(0, t.length() - 1).strip().toLowerCase(Locale.ROOT));
      } else if (t.equals("}")) {
        if (!stack.isEmpty()) {
          stack.remove(stack.size() - 1);
        }
      } else {
        int sp = t.indexOf(' ');
        if (sp < 0 || stack.isEmpty() || !stack.get(0).equals(root)) {
          continue;
        }
        String selector = stack.size() > 1 ? stack.get(1) : "";
        out.put(selector + "." + t.substring(0, sp).toLowerCase(Locale.ROOT), t.substring(sp + 1).strip());
      }
    }
    return new DataStyle(out);
  }

  /** A colour setting, e.g. {@code colour("node", "backgroundcolor")}, or empty when unset or not a colour. */
  public Optional<Paint> colour(String selector, String property) {
    String v = values.get(selector + "." + property);
    if (v == null) {
      return Optional.empty();
    }
    return Color.parse(v).map(c -> c.isTransparent() ? Paint.NONE : Paint.orElse(c.toSvg(), Paint.NONE));
  }
}
