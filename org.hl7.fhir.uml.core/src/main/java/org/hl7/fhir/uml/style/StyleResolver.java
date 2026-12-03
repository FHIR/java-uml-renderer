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
package org.hl7.fhir.uml.style;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Resolves a style property for an element. Precedence, highest first:
 * <ol>
 *   <li>inline style on the element ({@link Selector#inline()}),
 *   <li>the document's skinparams,
 *   <li>the theme,
 *   <li>the default look.
 * </ol>
 * Within a layer a stereotype-scoped value beats an unscoped one, and a family-prefixed name
 * ({@code sequenceparticipantbackgroundcolor}) beats the generic name. A property may name a
 * fallback ({@code defaultfontsize} for any {@code *fontsize}): in the skinparam and theme layers
 * the fallback is tried right after the specific name, so {@code skinparam defaultFontSize 20}
 * overrides the default look's per-role sizes, while a specific skinparam still wins over it.
 */
public final class StyleResolver {

  private final SkinparamStore defaults;
  private final SkinparamStore theme;
  private final SkinparamStore skinparams;

  public StyleResolver(SkinparamStore defaults, SkinparamStore theme, SkinparamStore skinparams) {
    this.defaults = defaults;
    this.theme = theme == null ? new SkinparamStore() : theme;
    this.skinparams = skinparams == null ? new SkinparamStore() : skinparams;
  }

  /** A resolver over the shipped default look. */
  public static StyleResolver withDefaults(SkinparamStore theme, SkinparamStore skinparams) {
    return new StyleResolver(DefaultLook.layer(), theme, skinparams);
  }

  public Optional<String> string(String name, Selector sel) {
    return resolve(name, null, sel);
  }

  /** As {@link #string(String, Selector)}, trying {@code fallback} in each layer before the next layer is read. */
  public Optional<String> string(String name, String fallback, Selector sel) {
    return resolve(name, fallback, sel);
  }

  public Optional<String> string(String name) {
    return string(name, Selector.NONE);
  }

  /** As {@link #fill}, but only what the document or theme sets (not the built-in default look). */
  public Optional<Fill> userFill(String name, Selector sel) {
    for (SkinparamStore layer : new SkinparamStore[] {skinparams, theme}) {
      Optional<String> v = inLayer(layer, name, sel);
      if (v.isPresent()) {
        return v.flatMap(Fill::parse);
      }
    }
    return Optional.empty();
  }

  /** True when the document or theme sets {@code name} itself. */
  public boolean userSets(String name, Selector sel) {
    for (SkinparamStore layer : new SkinparamStore[] {skinparams, theme}) {
      if (inLayer(layer, name, sel).isPresent()) {
        return true;
      }
    }
    return false;
  }

  public Optional<Color> color(String name, Selector sel) {
    return string(name, sel).flatMap(Color::parse);
  }

  public Optional<Fill> fill(String name, Selector sel) {
    return string(name, sel).flatMap(Fill::parse);
  }

  public OptionalDouble number(String name, Selector sel) {
    Optional<String> v = string(name, sel);
    if (v.isEmpty()) {
      return OptionalDouble.empty();
    }
    try {
      double d = Double.parseDouble(v.get().strip());
      return Double.isFinite(d) ? OptionalDouble.of(d) : OptionalDouble.empty();
    } catch (NumberFormatException e) {
      return OptionalDouble.empty();
    }
  }

  /**
   * A number the document or theme sets (not the default look), trying {@code name} then {@code fallback} in each
   * layer; empty when neither is set or the value is not a number.
   */
  public OptionalDouble userNumber(String name, String fallback, Selector sel) {
    for (SkinparamStore layer : new SkinparamStore[] {skinparams, theme}) {
      Optional<String> v = inLayer(layer, name, sel);
      if (v.isEmpty() && fallback != null) {
        v = inLayer(layer, fallback, sel);
      }
      if (v.isPresent()) {
        try {
          double d = Double.parseDouble(v.get().strip());
          return Double.isFinite(d) ? OptionalDouble.of(d) : OptionalDouble.empty();
        } catch (NumberFormatException e) {
          return OptionalDouble.empty();
        }
      }
    }
    return OptionalDouble.empty();
  }

  public boolean bool(String name, Selector sel, boolean dflt) {
    Optional<String> v = string(name, sel);
    if (v.isEmpty()) {
      return dflt;
    }
    switch (v.get().strip().toLowerCase(Locale.ROOT)) {
      case "true":
      case "on":
      case "yes":
        return true;
      case "false":
      case "off":
      case "no":
        return false;
      default:
        return dflt;
    }
  }

  /**
   * A font role: {@code prefix} is the role name such as {@code participant}, {@code note},
   * {@code arrow}; reads {@code <prefix>fontname}, {@code fontsize}, {@code fontstyle},
   * {@code fontcolor}, each falling back to the {@code default...} property.
   */
  public ResolvedFont font(String prefix, Selector sel) {
    String name = resolve(prefix + "fontname", "defaultfontname", sel).orElse("sans-serif");
    double size = 14;
    Optional<String> sz = resolve(prefix + "fontsize", "defaultfontsize", sel);
    if (sz.isPresent()) {
      try {
        double d = Double.parseDouble(sz.get().strip());
        if (Double.isFinite(d) && d > 0 && d <= 1000) {
          size = d;
        }
      } catch (NumberFormatException e) {
        // keep the default size
      }
    }
    String style = resolve(prefix + "fontstyle", "defaultfontstyle", sel).orElse("").toLowerCase(Locale.ROOT);
    Color color =
        resolve(prefix + "fontcolor", "defaultfontcolor", sel)
            .flatMap(Color::parse)
            .orElse(Color.rgb(0, 0, 0));
    return new ResolvedFont(name, size, style.contains("bold"), style.contains("italic"), color);
  }

  private Optional<String> resolve(String name, String fallback, Selector sel) {
    // Inline layer: exact name only.
    if (sel.inline() != null) {
      Optional<String> v = sel.inline().get(name);
      if (v.isPresent()) {
        return v;
      }
    }
    for (SkinparamStore layer : new SkinparamStore[] {skinparams, theme}) {
      Optional<String> v = inLayer(layer, name, sel);
      if (v.isEmpty() && fallback != null) {
        v = inLayer(layer, fallback, sel);
      }
      if (v.isPresent()) {
        return v;
      }
    }
    Optional<String> v = inLayer(defaults, name, sel);
    if (v.isEmpty() && fallback != null) {
      v = inLayer(defaults, fallback, sel);
    }
    return v;
  }

  private static Optional<String> inLayer(SkinparamStore layer, String name, Selector sel) {
    List<String> names = sel.family() == null ? List.of(name) : List.of(sel.family() + name, name);
    for (String st : sel.stereotypes()) {
      for (String n : names) {
        Optional<String> v = layer.get(n, st);
        if (v.isPresent()) {
          return v;
        }
      }
    }
    for (String n : names) {
      Optional<String> v = layer.get(n, null);
      if (v.isPresent()) {
        return v;
      }
    }
    return Optional.empty();
  }
}
