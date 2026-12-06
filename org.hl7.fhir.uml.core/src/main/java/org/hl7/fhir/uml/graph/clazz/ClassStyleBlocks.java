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
package org.hl7.fhir.uml.graph.clazz;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.SkinparamStore;

/**
 * Reads the class-diagram rules of {@code <style>} blocks (class.md section 11, CLS-28/k: "works like skinparam") into
 * the equivalent skinparams: {@code class}, {@code note}, {@code arrow}, {@code package} and stereotype class selectors
 * ({@code .name}), inside or outside a {@code classDiagram} wrapper.
 */
public final class ClassStyleBlocks {

  private ClassStyleBlocks() {
  }

  static void apply(List<String> lines, SkinparamStore into) {
    apply(lines, into, ClassStyleBlocks::classPrefix);
  }

  /**
   * Applies the rules, mapping each selector element name to a skinparam prefix ({@code null}: not read) with
   * {@code prefixOf}. A bare stereotype selector ({@code .name}) has the element name {@code null}.
   */
  public static void apply(List<String> lines, SkinparamStore into,
      java.util.function.Function<String, String> prefixOf) {
    apply(lines, into, prefixOf, true);
  }

  /**
   * As above; with {@code arrowFontSize} false an {@code arrow} rule's {@code FontSize} is not read (a description
   * diagram: the oracle keeps the link labels at the diagram's font size, description.md 15.2).
   */
  public static void apply(List<String> lines, SkinparamStore into,
      java.util.function.Function<String, String> prefixOf, boolean arrowFontSize) {
    List<String> path = new ArrayList<>();
    for (String raw : split(lines)) {
      String l = raw.strip();
      if (l.isEmpty() || l.startsWith("//") || l.startsWith("'") || l.toLowerCase(Locale.ROOT).startsWith("<style")
          || l.toLowerCase(Locale.ROOT).startsWith("</style")) {
        continue;
      }
      if (l.endsWith("{")) {
        path.add(l.substring(0, l.length() - 1).strip().toLowerCase(Locale.ROOT));
        continue;
      }
      if (l.equals("}")) {
        if (!path.isEmpty()) {
          path.remove(path.size() - 1);
        }
        continue;
      }
      String[] kv = Regex.split(l, "[\\s:]+", 2);
      if (kv.length < 2 || path.isEmpty()) {
        continue;
      }
      String key = kv[0].toLowerCase(Locale.ROOT);
      String value = kv[1].strip();
      if (value.endsWith(";")) {
        value = value.substring(0, value.length() - 1).strip();
      }
      List<String> p = new ArrayList<>(path);
      if (!p.isEmpty() && (p.get(0).equals("classdiagram") || p.get(0).equals("objectdiagram"))) {
        p.remove(0);
      }
      String stereo = null;
      String element = null;
      for (String s : p) {
        for (String part : Regex.split(s, "\\s+")) {
          if (part.startsWith(".")) {
            stereo = part.substring(1);
          } else if (!part.isEmpty()) {
            element = part;
          }
        }
      }
      String prefix = prefixOf.apply(element == null && stereo != null ? "" : element);
      if (prefix == null) {
        continue;
      }
      String name = switch (key) {
        case "backgroundcolor" -> prefix.equals("arrow") ? null : "backgroundcolor";
        case "linecolor" -> prefix.equals("arrow") ? "color" : "bordercolor";
        case "linethickness" -> prefix.equals("arrow") ? "thickness" : "borderthickness";
        case "fontcolor", "fontsize", "fontname", "fontstyle" -> key;
        case "roundcorner" -> "roundcorner";
        case "minimumwidth" -> "minimumwidth";
        default -> null;
      };
      if (name == null || !arrowFontSize && prefix.equals("arrow") && name.equals("fontsize")) {
        continue;
      }
      String full = name.equals("roundcorner") ? "roundcorner" : prefix + name;
      if (prefix.equals("default") && !name.startsWith("font")) {
        // a root rule's background is the fill of every element and container of a description diagram that has
        // none of its own (the ArchiMate library; description.md 15.2)
        if ("root".equals(element) && name.equals("backgroundcolor")) {
          into.set("rootbackgroundcolor", stereo, value);
        }
        if (name.equals("minimumwidth")) {
          into.set("defaultminimumwidth", stereo, value);
        }
        continue;
      }
      into.set(full, stereo, value);
      if (prefix.equals("header") && name.equals("fontsize")) {
        // the header rule also sets the name line of every class and object (class.md 15.7, STY-07/b)
        into.set("classfontsize", stereo, value);
        into.set("objectheaderfontsize", stereo, value);
      }
      if (prefix.equals("class") && name.startsWith("font")) {
        // a style rule for class reaches the name, the stereotype and the members (spec/class.md 11.1)
        into.set("classattribute" + name, stereo, value);
        into.set("classstereotype" + name, stereo, value);
      }
    }
  }

  private static String classPrefix(String element) {
    if (element == null) {
      return null;
    }
    if (element.isEmpty()) {
      return "class";
    }
    return switch (element) {
      case "class", "classdiagram", "interface", "enum", "abstract", "entity" -> "class";
      case "note" -> "note";
      case "arrow" -> "arrow";
      case "package", "folder", "namespace", "rectangle", "frame" -> "package";
      case "stereotype" -> "classstereotype";
      case "root", "element", "document" -> "default";
      // the page furniture takes its own rules in a class diagram (class.md 15.7)
      case "title", "header", "footer", "caption", "legend" -> element;
      default -> null;
    };
  }

  /** One rule or brace per entry: {@code a { b c }} on one line becomes three entries. */
  private static List<String> split(List<String> lines) {
    List<String> out = new ArrayList<>();
    for (String raw : lines) {
      StringBuilder cur = new StringBuilder();
      for (int i = 0; i < raw.length(); i++) {
        char c = raw.charAt(i);
        if (c == '{') {
          out.add(cur.toString().strip() + " {");
          cur.setLength(0);
        } else if (c == '}') {
          if (!cur.toString().isBlank()) {
            out.add(cur.toString());
          }
          out.add("}");
          cur.setLength(0);
        } else if (c == ';') {
          out.add(cur.toString());
          cur.setLength(0);
        } else {
          cur.append(c);
        }
      }
      if (!cur.toString().isBlank()) {
        out.add(cur.toString());
      }
    }
    return out;
  }
}
