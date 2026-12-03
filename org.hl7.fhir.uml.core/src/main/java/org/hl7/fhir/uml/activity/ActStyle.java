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
package org.hl7.fhir.uml.activity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.FontSpec;

/**
 * The activity view of a {@link StyleResolver}: the skinparams and style-block properties the activity engine reads
 * (spec section 15), with the measured defaults. Colours come back as display-list paints.
 */
final class ActStyle {

  /** A font and its colour. */
  record Look(FontSpec font, Paint fill) {
  }

  private final StyleResolver r;

  private final boolean plain;

  ActStyle(StyleResolver resolver) {
    this(resolver, false);
  }

  ActStyle(StyleResolver resolver, boolean plain) {
    this.r = resolver;
    this.plain = plain;
  }

  /** True under {@code !theme plain}: decisions, start and stop follow the activity colours (decision 0322). */
  boolean plain() {
    return plain;
  }

  /** The built-in {@code plain} theme as seen in the stored output (decision 0322). */
  static org.hl7.fhir.uml.style.SkinparamStore plainTheme() {
    return new org.hl7.fhir.uml.style.SkinparamStore()
        .set("activitybackgroundcolor", "#FFFFFF").set("activitybordercolor", "#000000")
        .set("activityborderthickness", "1").set("arrowcolor", "#000000")
        .set("defaultfontname", "Verdana").set("titlefontsize", "22");
  }

  Paint paint(String name, Paint fallback) {
    Optional<Fill> f = r.fill(name, Selector.NONE);
    if (f.isEmpty()) {
      return fallback;
    }
    return paint(f.get());
  }

  /** A colour the document sets for actions of the stereotype {@code stereotype} (a style class), else the fallback. */
  Paint classPaint(String name, String stereotype, Paint fallback) {
    if (stereotype == null || stereotype.isBlank()) {
      return fallback;
    }
    Optional<Fill> f = r.userFill(name, Selector.NONE.withStereotypes(List.of(stereotype.strip().toLowerCase(Locale.ROOT))));
    return f.isEmpty() ? fallback : paint(f.get());
  }

  /** As {@link #paint(String, Paint)}, but only a colour the document or theme sets; else the fallback. */
  Paint userPaint(String name, Paint fallback) {
    Optional<Fill> f = r.userFill(name, Selector.NONE);
    return f.isEmpty() ? fallback : paint(f.get());
  }

  static Paint paint(Fill f) {
    Paint first = paint(f.primary(), Paint.NONE);
    if (f instanceof Fill.Gradient g && !first.isNone()) {
      Paint second = paint(g.to(), Paint.NONE);
      char dir = switch (g.direction()) {
        case HORIZONTAL -> '|';
        case VERTICAL -> '-';
        case DIAGONAL_UP -> '/';
        case DIAGONAL_DOWN -> '\\';
      };
      return second.isNone() ? first : Paint.gradient(first, second, dir);
    }
    return first;
  }

  static Paint paint(Color c, Paint fallback) {
    if (c == null) {
      return fallback;
    }
    if (c.isTransparent()) {
      return Paint.NONE;
    }
    Paint plain = Paint.orElse(c.toSvg(), fallback);
    return plain == null || c.a() >= 255 ? plain : plain.withOpacity(c.opacity());
  }

  /** A colour written in the source ({@code #red}, {@code pink}) as a paint; null when it is not a colour. */
  static Paint fromSource(String text) {
    if (text == null) {
      return null;
    }
    String t = text.strip();
    if (!t.startsWith("#")) {
      t = "#" + t;
    }
    Optional<Fill> f = Fill.parse(t);
    return f.map(ActStyle::paint).orElse(null);
  }

  Look look(String prefix, double defaultSize) {
    String name = r.string(prefix + "fontname", "defaultfontname", Selector.NONE).orElse("sans-serif");
    OptionalDouble own = r.userNumber(prefix + "fontsize", "defaultfontsize", Selector.NONE);
    double size = own.isPresent() && own.getAsDouble() > 0 ? own.getAsDouble() : defaultSize;
    String style = r.string(prefix + "fontstyle", "defaultfontstyle", Selector.NONE).orElse("")
        .toLowerCase(Locale.ROOT);
    Paint fill = paint(prefix + "fontcolor", null);
    if (fill == null) {
      fill = paint("defaultfontcolor", Paint.BLACK);
    }
    return new Look(new FontSpec(name, size, style.contains("bold"), style.contains("italic")), fill);
  }

  String string(String name) {
    return r.string(name, Selector.NONE).orElse(null);
  }

  double number(String name, double fallback) {
    return r.number(name, Selector.NONE).orElse(fallback);
  }

  /** A number the document sets itself (not the built-in default), or the fallback. */
  double userNumber(String name, String alternative, double fallback) {
    return r.userNumber(name, alternative, Selector.NONE).orElse(fallback);
  }

  boolean has(String name) {
    return r.string(name, Selector.NONE).isPresent();
  }

  // ------------------------------------------------------------------------------------------ style blocks

  /**
   * Reads {@code <style>} lines into the skinparam store as the equivalent skinparams (spec section 15). Only the
   * selectors that acted in the probes are mapped; the rest are ignored.
   */
  static void applyStyleBlocks(Iterable<String> lines, SkinparamStore into) {
    String selector = null;
    int depth = 0;
    for (String raw : expandBraces(lines)) {
      String l = raw.strip();
      int c = l.indexOf("//");
      if (c == 0) {
        continue;
      }
      if (l.isEmpty()) {
        continue;
      }
      if (l.endsWith("{")) {
        String sel = l.substring(0, l.length() - 1).strip().toLowerCase(Locale.ROOT);
        depth++;
        if (depth == 1) {
          selector = sel;
        } else if (selector != null) {
          selector = selector + " " + sel;
        }
        continue;
      }
      if (l.equals("}")) {
        depth = Math.max(0, depth - 1);
        if (depth == 0) {
          selector = null;
        } else if (selector != null) {
          int sp = selector.lastIndexOf(' ');
          selector = sp < 0 ? selector : selector.substring(0, sp);
        }
        continue;
      }
      if (selector == null) {
        continue;
      }
      String[] kv = l.split("\\s+", 2);
      if (kv.length < 2) {
        continue;
      }
      String key = kv[0].toLowerCase(Locale.ROOT);
      String value = kv[1].strip();
      if (value.endsWith(";")) {
        value = value.substring(0, value.length() - 1).strip();
      }
      String sel = selector.startsWith("activitydiagram ") ? selector.substring(16) : selector;
      String target = map(sel, key);
      if (target != null) {
        into.set(target, value);
        if (target.equals("backgroundcolor")) {
          into.set("diagrambackgroundcolor", value);
        }
      } else if (sel.startsWith(".") && sel.indexOf(' ') < 0) {
        // a class selector colours the actions that carry the stereotype
        String suffix = switch (key) {
          case "backgroundcolor" -> "backgroundcolor";
          case "linecolor" -> "bordercolor";
          case "fontcolor" -> "fontcolor";
          default -> null;
        };
        if (suffix != null) {
          into.set("activity" + suffix, sel.substring(1), value);
        }
      }
    }
  }

  /** {@code start { BackgroundColor red }} on one line becomes the three lines of the multi-line form. */
  private static List<String> expandBraces(Iterable<String> lines) {
    List<String> out = new ArrayList<>();
    for (String raw : lines) {
      StringBuilder cur = new StringBuilder();
      for (int i = 0; i < raw.length(); i++) {
        char c = raw.charAt(i);
        if (c == '{') {
          out.add(cur.append('{').toString());
          cur.setLength(0);
        } else if (c == '}') {
          if (!cur.toString().isBlank()) {
            out.add(cur.toString());
          }
          out.add("}");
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

  private static String map(String selector, String key) {
    String s = selector.trim();
    String suffix = switch (key) {
      case "backgroundcolor" -> "backgroundcolor";
      case "linecolor" -> "bordercolor";
      case "fontcolor" -> "fontcolor";
      case "fontsize" -> "fontsize";
      case "fontname" -> "fontname";
      case "fontstyle" -> "fontstyle";
      case "linethickness" -> "borderthickness";
      case "minimumwidth" -> "minimumwidth";
      case "horizontalalignment" -> "horizontalalignment";
      case "roundcorner" -> "roundcorner";
      default -> null;
    };
    if (suffix == null) {
      return null;
    }
    switch (s) {
      case "activitydiagram", "root", "document" -> {
        return key.equals("backgroundcolor") ? "backgroundcolor" : null;
      }
      case "activity" -> {
        return "activity" + suffix;
      }
      case "diamond" -> {
        return "activitydiamond" + suffix;
      }
      case "arrow" -> {
        if (key.equals("linecolor")) {
          return "arrowcolor";
        }
        return key.equals("linethickness") ? "arrowthickness" : key.startsWith("font") ? "arrow" + suffix : null;
      }
      case "partition" -> {
        return "partition" + suffix;
      }
      case "swimlane" -> {
        return key.equals("backgroundcolor") ? "swimlanetitlebackgroundcolor" : "swimlane" + suffix;
      }
      case "note" -> {
        return "note" + suffix;
      }
      case "start" -> {
        return key.equals("backgroundcolor") ? "activitystartcolor" : null;
      }
      case "element" -> {
        return key.equals("minimumwidth") ? "elementminimumwidth"
            : key.equals("horizontalalignment") ? "elementhorizontalalignment" : null;
      }
      default -> {
        return null;
      }
    }
  }
}
