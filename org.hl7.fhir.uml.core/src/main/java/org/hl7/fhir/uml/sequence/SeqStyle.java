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
package org.hl7.fhir.uml.sequence;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.ResolvedFont;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.style.StyleSheet;
import org.hl7.fhir.uml.text.FontSpec;

/**
 * The sequence-diagram view of a {@link StyleResolver}: every skinparam the sequence engine reads, resolved through
 * the {@code sequence} family prefix (spec section 10.7). Colours come back as display-list {@link Paint}s.
 */
final class SeqStyle {

  /** A font role resolved to a font and a fill. */
  record Look(FontSpec font, Paint fill) {
  }

  private final StyleResolver r;
  private final StyleSheet sheet;
  private final Selector base = Selector.of("sequence");

  SeqStyle(StyleResolver resolver) {
    this(resolver, StyleSheet.EMPTY);
  }

  SeqStyle(StyleResolver resolver, StyleSheet sheet) {
    this.r = resolver;
    this.sheet = sheet;
  }

  String noteAlignment(String stereotype) {
    Set<String> classes = stereotype == null ? Set.of() : Set.of(lower(stereotype));
    return sheet.get(new StyleSheet.Query("sequencediagram", List.of("note"), classes, -1), "horizontalalignment")
        .map(SeqStyle::lower).orElse(null);
  }

  StyleResolver resolver() {
    return r;
  }

  Selector selector(String stereotype) {
    return stereotype == null || stereotype.isBlank() ? base : base.withStereotypes(List.of(stereotype));
  }

  Selector plain() {
    return base;
  }

  /** The font of a role. {@code defaultBold} applies when the style names no font style. */
  Look look(String prefix, Selector sel, double defaultSize, boolean defaultBold) {
    ResolvedFont rf = r.font(prefix, sel);
    OptionalDouble own = r.userNumber(prefix + "fontsize", "defaultfontsize", sel);
    double size = own.isPresent() && own.getAsDouble() > 0 ? own.getAsDouble() : defaultSize;
    boolean bold = r.string(prefix + "fontstyle", sel).isPresent() ? rf.bold() : defaultBold;
    FontSpec font = new FontSpec(rf.name(), size, bold, rf.italic());
    Paint fill = rf.color() == null ? Paint.BLACK : paint(rf.color(), Paint.BLACK);
    return new Look(font, fill);
  }

  /** The font of the "ref" tab text: bold, 13 px unless the document sets {@code defaultFontSize}. */
  FontSpec refTagFont(Selector sel) {
    FontSpec f = look("reference", sel, 12, false).font();
    OptionalDouble own = r.userNumber("defaultfontsize", null, sel);
    // a size of zero or less falls back, as it does for every other role (decision 1347)
    double size = own.isPresent() && own.getAsDouble() > 0 ? own.getAsDouble() : 13;
    return f.withSize(size).withBold(true);
  }

  Paint paint(String name, Selector sel, Paint fallback) {
    // observed: an arrow colour written in a usecase block also colours sequence arrows, ahead of the default
    Optional<Fill> f = name.equals("arrowcolor")
        ? r.string(name, "usecasearrowcolor", sel).flatMap(Fill::parse) : r.fill(name, sel);
    if (f.isEmpty()) {
      return fallback;
    }
    return paint(f.get());
  }

  Paint paintOrNull(String name, Selector sel) {
    Optional<Fill> f = r.fill(name, sel);
    return f.map(SeqStyle::paint).orElse(null);
  }

  double number(String name, Selector sel, double fallback) {
    return r.number(name, sel).orElse(fallback);
  }

  boolean bool(String name, Selector sel, boolean fallback) {
    return r.bool(name, sel, fallback);
  }

  String string(String name, Selector sel) {
    return r.string(name, sel).orElse(null);
  }

  /** A two-colour gradient becomes a gradient paint; where a plain colour is read it counts as its first colour. */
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

  /** Colour text as written in the source ({@code #red}, {@code #F00}) to a paint; null when invalid. */
  static Paint fromSource(String text) {
    if (text == null) {
      return null;
    }
    return Color.parse(text).map(c -> paint(c, null)).orElse(null);
  }

  static String lower(String s) {
    return s == null ? "" : s.toLowerCase(Locale.ROOT);
  }
}
