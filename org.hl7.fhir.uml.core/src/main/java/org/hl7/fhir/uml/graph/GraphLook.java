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

import java.util.List;
import java.util.Optional;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.ResolvedFont;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.FontSpec;

/**
 * Style lookups shared by the graph-family renderers that are not class diagrams (state and legacy activity): a
 * skinparam prefix per element ({@code state}, {@code activity}), arrow, note and package looks, and colour parsing.
 * The class renderer keeps its own copy of the same rules ({@code ClassLook}); decision 0910 records why.
 */
public final class GraphLook {

  /** The default line colour of the graph family. */
  public static final Paint LINE = Paint.of("#181818");

  private final StyleResolver r;

  /** A look over the resolver (which includes the default look). */
  public GraphLook(StyleResolver r) {
    this.r = r;
  }

  /** The resolver behind the look. */
  public StyleResolver resolver() {
    return r;
  }

  /** A selector for stereotypes written as {@code <<name>>} texts (without the brackets). */
  public static Selector sel(List<String> stereotypes) {
    return Selector.NONE.withStereotypes(stereotypes);
  }

  // ------------------------------------------------------------------ elements

  /** The fill of an element with the given skinparam prefix, or {@code dflt}. */
  public Paint fill(String prefix, List<String> stereotypes, Paint dflt) {
    Paint v = fillOf(prefix + "backgroundcolor", sel(stereotypes));
    return v == null ? dflt : v;
  }

  /** The border colour of an element with the given prefix, or {@link #LINE}. */
  public Paint border(String prefix, List<String> stereotypes) {
    Paint c = colourOf(prefix + "bordercolor", sel(stereotypes));
    return c == null ? LINE : c;
  }

  /** The border thickness of an element with the given prefix, default 0.5. */
  public double borderWidth(String prefix, List<String> stereotypes) {
    return r.number(prefix + "borderthickness", sel(stereotypes)).orElse(0.5);
  }

  /** The font of a role (a skinparam prefix) at a default size. */
  public FontSpec font(String prefix, List<String> stereotypes, double dflt) {
    ResolvedFont f = r.font(prefix, sel(stereotypes));
    double size = f.size();
    String family = f.name() == null || f.name().isBlank() ? FontSpec.DEFAULT_FAMILY : f.name();
    return new FontSpec(family, size > 0 ? size : dflt, f.bold(), f.italic());
  }

  /** The font colour of a role. */
  public Paint fontColour(String prefix, List<String> stereotypes) {
    return paint(r.font(prefix, sel(stereotypes)).color(), Paint.BLACK);
  }

  /** The corner radius of boxes: half of {@code roundCorner}, default 12.5. */
  public double roundCorner() {
    var v = r.number("roundcorner", Selector.NONE);
    return v.isPresent() && v.getAsDouble() >= 0 ? v.getAsDouble() / 2 : 12.5;
  }

  // ------------------------------------------------------------------ links, notes

  /** The arrow colour. */
  public Paint arrowColour() {
    Paint c = colourOf("arrowcolor", Selector.NONE);
    return c == null ? LINE : c;
  }

  /** The arrow thickness. */
  public double arrowThickness() {
    return r.number("arrowthickness", Selector.NONE).orElse(1);
  }

  /** The font of link labels. */
  public FontSpec arrowFont(double dflt) {
    return font("arrow", List.of(), dflt);
  }

  /** The colour of link labels. */
  public Paint arrowFontColour() {
    return fontColour("arrow", List.of());
  }

  /** The note fill: the inline colour if valid, else {@code noteBackgroundColor}, else the default. */
  public Paint noteFill(String inlineColour) {
    if (inlineColour != null && !inlineColour.isEmpty()) {
      Paint p = parsePaint(inlineColour);
      if (p != null) {
        return p;
      }
    }
    Paint p = fillOf("notebackgroundcolor", Selector.NONE);
    return p == null ? Paint.of("#FEFFDD") : p;
  }

  /** The note outline. */
  public Stroke noteStroke() {
    Paint c = colourOf("notebordercolor", Selector.NONE);
    double w = r.number("noteborderthickness", Selector.NONE).orElse(0.5);
    return Stroke.of(c == null ? LINE : c, w);
  }

  /** The note font. */
  public FontSpec noteFont() {
    return font("note", List.of(), 13);
  }

  /** The note font colour. */
  public Paint noteFontColour() {
    return fontColour("note", List.of());
  }

  // ------------------------------------------------------------------ helpers

  /** The fill skinparam {@code name}, or null when absent. */
  public Paint fillOf(String name, Selector s) {
    Optional<Fill> f = r.fill(name, s);
    return f.map(GraphLook::paint).orElse(null);
  }

  /** The colour skinparam {@code name}, or null when absent. */
  public Paint colourOf(String name, Selector s) {
    Optional<Fill> f = r.fill(name, s);
    if (f.isEmpty()) {
      return null;
    }
    return paint(f.get().primary(), null);
  }

  /** A two-colour gradient becomes a gradient paint; a plain colour its paint. */
  public static Paint paint(Fill f) {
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

  /** A colour as a paint; {@code fallback} when the colour is null. */
  public static Paint paint(Color c, Paint fallback) {
    if (c == null) {
      return fallback;
    }
    if (c.isTransparent()) {
      return Paint.NONE;
    }
    Paint plain = Paint.orElse(c.toSvg(), fallback);
    return plain == null || c.a() >= 255 ? plain : plain.withOpacity(c.opacity());
  }

  /** A colour or gradient as written in the source ({@code #pink}, {@code #red/blue}); null when invalid. */
  public static Paint parsePaint(String text) {
    if (text == null || text.isBlank()) {
      return null;
    }
    String t = text.strip();
    Optional<Fill> f = Fill.parse(t);
    if (f.isEmpty() && t.startsWith("#")) {
      f = Fill.parse(t.substring(1));
    }
    return f.map(GraphLook::paint).orElse(null);
  }
}
