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

  /**
   * A font role written by several settings that compete by position (class.md 11.1): each of {@code prefixes} and
   * {@code default} writes the role, and for each of the four properties the setting written last in the document
   * (a stereotype-scoped one before an unscoped one) wins. A property no setting writes keeps the value of
   * {@link #font(String, Selector)} for the first prefix.
   */
  public ResolvedFont font(List<String> prefixes, Selector sel) {
    return font(prefixes, sel, true);
  }

  /** As {@link #font(List, Selector)}; with {@code withDefault} false a {@code default...} setting does not compete. */
  public ResolvedFont font(List<String> prefixes, Selector sel, boolean withDefault) {
    ResolvedFont base = font(prefixes.get(0), sel);
    String name = positioned(prefixes, "fontname", sel, withDefault).orElse(null);
    String size = positioned(prefixes, "fontsize", sel, withDefault).orElse(null);
    String style = positioned(prefixes, "fontstyle", sel, withDefault).orElse(null);
    String colour = positioned(prefixes, "fontcolor", sel, withDefault).orElse(null);
    double sz = base.size();
    if (size != null) {
      try {
        double d = Double.parseDouble(size.strip());
        if (Double.isFinite(d) && d > 0 && d <= 1000) {
          sz = d;
        }
      } catch (NumberFormatException e) {
        // keep the value of the base role
      }
    }
    boolean bold = base.bold();
    boolean italic = base.italic();
    if (style != null) {
      String st = style.toLowerCase(Locale.ROOT);
      bold = st.contains("bold");
      italic = st.contains("italic");
    }
    Color color = base.color();
    if (colour != null) {
      color = Color.parse(colour).orElse(base.color());
    }
    return new ResolvedFont(name != null ? name : base.name(), sz, bold, italic, color);
  }

  /** The value of the setting among {@code <prefix><property>} and {@code default<property>} written last. */
  private Optional<String> positioned(List<String> prefixes, String property, Selector sel, boolean withDefault) {
    List<String> names = new java.util.ArrayList<>();
    for (String p : prefixes) {
      names.add(p + property);
    }
    if (withDefault) {
      names.add("default" + property);
    }
    return positionedAmong(names, sel);
  }

  /** The value of the document or theme setting among {@code names} that was written last (scoped ones first). */
  public Optional<String> positionedAmong(List<String> names, Selector sel) {
    for (SkinparamStore layer : new SkinparamStore[] {skinparams, theme}) {
      String best = null;
      boolean bestScoped = false;
      long bestPos = -1;
      for (String n : names) {
        List<String> keys = sel.family() == null ? List.of(n) : List.of(sel.family() + n, n);
        for (String k : keys) {
          for (String st : sel.stereotypes()) {
            long pos = layer.position(k, st);
            if (pos >= 0 && (!bestScoped || pos > bestPos)) {
              best = layer.get(k, st).orElse(null);
              bestScoped = true;
              bestPos = pos;
            }
          }
          long pos = layer.position(k, null);
          if (!bestScoped && pos > bestPos) {
            best = layer.get(k, null).orElse(null);
            bestPos = pos;
          }
        }
      }
      if (best != null) {
        return Optional.of(best);
      }
    }
    return Optional.empty();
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
