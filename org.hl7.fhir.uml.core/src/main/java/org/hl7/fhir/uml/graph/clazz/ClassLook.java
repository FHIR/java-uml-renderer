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
import java.util.Optional;
import java.util.OptionalDouble;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.ResolvedFont;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.FontSpec;

/**
 * The look of class diagram elements: colours, strokes and fonts from the default look, skinparams (flat, block and
 * stereotype-scoped) and inline colours written on a declaration (class.md sections 1, 9, 11; defaults.md section 6).
 */
public final class ClassLook {

  static final Paint LINE = Paint.of("#181818");

  private final StyleResolver r;
  private final boolean monochrome;

  public ClassLook(StyleResolver r) {
    this.r = r;
    this.monochrome = r.bool("monochrome", Selector.NONE, false);
  }

  public StyleResolver resolver() {
    return r;
  }

  static Selector sel(List<Stereotype> st) {
    List<String> names = new ArrayList<>();
    for (Stereotype s : st) {
      if (!s.text().isEmpty()) {
        names.add(s.text());
      }
    }
    return Selector.NONE.withStereotypes(names);
  }

  // ------------------------------------------------------------------ entities

  /** The skinparam prefix of an entity kind: {@code class}, {@code object}, ... */
  static String prefix(EntityKind k) {
    return switch (k) {
      case OBJECT, MAP -> "object";
      case DIAMOND, CIRCLE -> "class";
      default -> "class";
    };
  }

  Paint entityFill(Entity e, InlineStyle inline) {
    if (inline != null && inline.fill() != null) {
      return inline.fill();
    }
    Selector s = sel(e.stereotypes());
    String p = prefix(e.kind());
    // a diamond takes the activity diamond colours first (corpus FHIR-us-pq-cmc-fda legend)
    Paint v = e.kind() == EntityKind.DIAMOND ? fill("activitydiamondbackgroundcolor", s) : null;
    if (v != null) {
      return v;
    }
    v = fill(p + "backgroundcolor", s);
    if (v == null && !p.equals("class")) {
      v = fill("classbackgroundcolor", s);
    }
    return v == null ? Paint.of("#F1F1F1") : v;
  }

  Stroke entityStroke(Entity e, InlineStyle inline) {
    Selector s = sel(e.stereotypes());
    String p = prefix(e.kind());
    Paint c = e.kind() == EntityKind.DIAMOND ? colour("activitydiamondbordercolor", s) : null;
    if (c == null) {
      c = colour(p + "bordercolor", s);
    }
    if (c == null) {
      c = colour("classbordercolor", s);
    }
    if (c == null) {
      c = LINE;
    }
    double w = r.number(p + "borderthickness", s).orElse(r.number("classborderthickness", s).orElse(0.5));
    double[] dash = null;
    if (inline != null) {
      if (inline.line() != null) {
        c = inline.line();
      }
      if (inline.lineWidth() > 0) {
        w = inline.lineWidth();
      }
      dash = inline.dash();
    }
    return new Stroke(c, w, dash, false);
  }

  Paint headerFill(Entity e) {
    return fill("classheaderbackgroundcolor", sel(e.stereotypes()));
  }

  public double roundCorner() {
    OptionalDouble v = r.number("roundcorner", Selector.NONE);
    return v.isPresent() && v.getAsDouble() >= 0 ? v.getAsDouble() / 2 : 2.5;
  }

  /** Roles of a class box written by several settings, last written wins (spec/class.md 11.1). */
  private static final List<String> NAME_ROLE = List.of("class", "classattribute");
  private static final List<String> STEREO_ROLE = List.of("classstereotype", "classattribute");
  private static final List<String> MEMBER_ROLE = List.of("classattribute");

  /** Objects and maps ignore the class font roles (spec/class.md 11.1). */
  private static final List<String> OBJECT_ROLE = List.of("object");
  /** The name line of an object also follows a {@code header} style rule (class.md 15.7). */
  private static final List<String> OBJECT_NAME_ROLE = List.of("object", "objectheader");

  private static boolean isObject(Entity e) {
    return e.kind() == EntityKind.OBJECT || e.kind() == EntityKind.MAP;
  }

  FontSpec nameFont(Entity e) {
    if (isObject(e)) {
      return fontOf(r.font(OBJECT_NAME_ROLE, sel(e.stereotypes())), 14);
    }
    return fontOf(r.font(NAME_ROLE, sel(e.stereotypes())), 14);
  }

  Paint nameColour(Entity e, InlineStyle inline) {
    if (inline != null && inline.text() != null) {
      return inline.text();
    }
    return paint(r.font(isObject(e) ? OBJECT_ROLE : NAME_ROLE, sel(e.stereotypes())).color(), Paint.BLACK);
  }

  FontSpec memberFont(Entity e) {
    if (isObject(e)) {
      return fontOf(r.font(OBJECT_ROLE, sel(e.stereotypes())), 14);
    }
    return fontOf(r.font(MEMBER_ROLE, sel(e.stereotypes())), 14);
  }

  Paint memberColour(Entity e, InlineStyle inline) {
    if (inline != null && inline.text() != null) {
      return inline.text();
    }
    return paint(r.font(isObject(e) ? OBJECT_ROLE : MEMBER_ROLE, sel(e.stereotypes())).color(), Paint.BLACK);
  }

  FontSpec stereoFont(Entity e) {
    return fontOf(r.font(STEREO_ROLE, sel(e.stereotypes())), 12);
  }

  Paint stereoColour(Entity e) {
    return paint(r.font(STEREO_ROLE, sel(e.stereotypes())).color(), Paint.BLACK);
  }

  /** The colour the document sets with {@code defaultFontColor}, or null. */
  Paint defaultFontColour() {
    return colour("defaultfontcolor", Selector.NONE);
  }

  /** Visibility icon size ({@code classAttributeIconSize}); 10 by default. */
  double iconSize() {
    return r.number("classattributeiconsize", Selector.NONE).orElse(10);
  }

  /** A theme-only paint (docs/spec/themes.md section 3: plain draws white spots and icons with black outlines). */
  Paint themed(String name) {
    return colour(name, Selector.NONE);
  }

  /** A theme's spot paint for the kind ({@code themespot<kind>background/bordercolor}), else its general one. */
  Paint themedSpot(EntityKind k, String part) {
    String kind = switch (k) {
      case INTERFACE -> "interface";
      case ABSTRACT_CLASS -> "abstract";
      case ENUM -> "enum";
      case ANNOTATION -> "annotation";
      default -> "class";
    };
    Paint p = themed("themespot" + kind + part + "color");
    return p != null ? p : themed("themespot" + part + "color");
  }

  /** Radius of the class spot circle: 11, or what a theme sets. */
  double spotRadius() {
    return r.number("themespotradius", Selector.NONE).orElse(11);
  }

  Paint spotFill(Entity e, EntityKind k) {
    Paint themedFill = themedSpot(k, "background");
    if (themedFill != null) {
      return themedFill;
    }
    String key = switch (k) {
      case INTERFACE -> "interface";
      case ABSTRACT_CLASS -> "abstract";
      case ENUM -> "enum";
      case ANNOTATION -> "annotation";
      default -> "class";
    };
    if (monochrome) {
      return Paint.of("#C2C2C2");
    }
    String letter = String.valueOf(spotLetter(k));
    Paint user = fill("stereotype" + letter.toLowerCase(Locale.ROOT) + "backgroundcolor", sel(e.stereotypes()));
    if (user != null) {
      return user;
    }
    return switch (k) {
      case EXCEPTION -> Paint.of("#D94321");
      case METACLASS -> Paint.of("#CCC");
      case STEREOTYPE -> Paint.of("#F7F");
      case STRUCT, PROTOCOL -> Paint.of("#F1F1F1");
      default -> r.string("look.class.icon." + key).map(v -> Paint.orElse(v, null)).orElse(Paint.of("#ADD1B2"));
    };
  }

  static char spotLetter(EntityKind k) {
    return switch (k) {
      case INTERFACE -> 'I';
      case ABSTRACT_CLASS -> 'A';
      case ENUM -> 'E';
      case ANNOTATION -> '@';
      case EXCEPTION -> 'X';
      case METACLASS -> 'M';
      case STEREOTYPE -> 'S';
      case STRUCT -> 'S';
      case PROTOCOL -> 'P';
      case ENTITY -> 'E';
      default -> 'C';
    };
  }

  // ------------------------------------------------------------------ links, notes, packages

  /** Groups that carry link settings in a class diagram; the one written last wins (spec/class.md 11.2). */
  private static final List<String> ARROW_GROUPS = List.of("arrow", "classarrow", "componentarrow");

  private Optional<String> arrowSetting(String property) {
    List<String> names = new ArrayList<>();
    for (String g : ARROW_GROUPS) {
      names.add(g + property);
    }
    return r.positionedAmong(names, Selector.NONE);
  }

  public Paint arrowColour(List<Stereotype> st) {
    Optional<String> v = arrowSetting("color");
    if (v.isPresent()) {
      Paint p = fillPaint(v.get());
      return p == null ? LINE : p;
    }
    Paint c = colour("arrowcolor", sel(st));
    return c == null ? LINE : c;
  }

  public double arrowThickness() {
    Optional<String> v = arrowSetting("thickness");
    if (v.isPresent()) {
      try {
        double d = Double.parseDouble(v.get().strip());
        if (Double.isFinite(d)) {
          return d;
        }
      } catch (NumberFormatException e) {
        // fall through to the plain setting
      }
    }
    return r.number("arrowthickness", Selector.NONE).orElse(1);
  }

  public FontSpec arrowFont() {
    return fontOf(r.font(ARROW_GROUPS, Selector.NONE, false), 13);
  }

  public Paint arrowFontColour() {
    return paint(r.font(ARROW_GROUPS, Selector.NONE, false).color(), Paint.BLACK);
  }

  private static Paint fillPaint(String text) {
    return Fill.parse(text).map(ClassLook::paint).orElse(null);
  }

  public Paint noteFill(String inlineColour) {
    if (inlineColour != null && !inlineColour.isEmpty()) {
      Paint p = parsePaint(inlineColour);
      if (p != null) {
        return p;
      }
    }
    Paint p = fill("notebackgroundcolor", Selector.NONE);
    return p == null ? Paint.of("#FEFFDD") : p;
  }

  public Stroke noteStroke() {
    Paint c = colour("notebordercolor", Selector.NONE);
    double w = r.number("noteborderthickness", Selector.NONE).orElse(0.5);
    return Stroke.of(c == null ? LINE : c, w);
  }

  public FontSpec noteFont() {
    return font("note", Selector.NONE, 13);
  }

  public Paint noteFontColour() {
    return fontColour("note", Selector.NONE);
  }

  FontSpec packageFont(List<Stereotype> st) {
    FontSpec f = font("package", sel(st), 14);
    if (!r.string("packagefontstyle", sel(st)).isPresent()) {
      f = f.withBold(true);
    }
    return f;
  }

  Paint packageFontColour(List<Stereotype> st) {
    return fontColour("package", sel(st));
  }

  /** The package fill: inline colour, else {@code packageBackgroundColor} only when the user sets it, else none. */
  Paint packageFill(Group g) {
    if (!g.colour().isEmpty()) {
      Paint p = InlineStyle.parse(g.colour()).fill();
      if (p != null) {
        return p;
      }
    }
    Optional<Fill> f = r.userFill("packagebackgroundcolor", sel(g.stereotypes()));
    return f.map(ClassLook::paint).orElse(Paint.NONE);
  }

  /** The fill of an empty braced package drawn as a leaf: the entity default (class.md 15.2). */
  Paint leafPackageFill(Group g) {
    return Paint.of("#F1F1F1");
  }

  Paint packageBorder(Group g, boolean styled) {
    Paint c = r.userSets("packagebordercolor", sel(g.stereotypes())) ? colour("packagebordercolor",
        sel(g.stereotypes())) : null;
    if (c != null) {
      return c;
    }
    return styled ? LINE : Paint.BLACK;
  }

  // ------------------------------------------------------------------ component clusters (description.md 15.5)

  /** The title font of a component that holds ports: bold unless {@code componentFontStyle} is set. */
  FontSpec componentFont(Group g) {
    FontSpec f = font("component", sel(g.stereotypes()), 14);
    return r.string("componentfontstyle", sel(g.stereotypes())).isPresent() ? f : f.withBold(true);
  }

  Paint componentFontColour(Group g) {
    if (!g.colour().isEmpty()) {
      Paint t = InlineStyle.parse(g.colour()).text();
      if (t != null) {
        return t;
      }
    }
    return fontColour("component", sel(g.stereotypes()));
  }

  /** The fill of a component outline: inline colour, else {@code componentBackgroundColor}, else none. */
  Paint componentFill(Group g) {
    if (!g.colour().isEmpty()) {
      Paint p = InlineStyle.parse(g.colour()).fill();
      if (p != null) {
        return p;
      }
    }
    return r.userFill("componentbackgroundcolor", sel(g.stereotypes())).map(ClassLook::paint).orElse(Paint.NONE);
  }

  Stroke componentStroke(Group g) {
    Selector s = sel(g.stereotypes());
    Paint c = null;
    if (!g.colour().isEmpty()) {
      c = InlineStyle.parse(g.colour()).line();
    }
    if (c == null && r.userSets("componentbordercolor", s)) {
      c = colour("componentbordercolor", s);
    }
    double w = r.userNumber("componentborderthickness", null, s).orElse(1);
    return Stroke.of(c == null ? LINE : c, w);
  }

  public String packageStyle() {
    return r.string("packagestyle", Selector.NONE).orElse("").strip().toLowerCase(Locale.ROOT);
  }

  // ------------------------------------------------------------------ helpers

  public FontSpec font(String prefix, Selector s, double dflt) {
    return fontOf(r.font(prefix, s), dflt);
  }

  private static FontSpec fontOf(ResolvedFont f, double dflt) {
    double size = f.size();
    String family = f.name() == null || f.name().isBlank() ? FontSpec.DEFAULT_FAMILY : f.name();
    return new FontSpec(family, size > 0 ? size : dflt, f.bold(), f.italic());
  }

  public Paint fontColour(String prefix, Selector s) {
    ResolvedFont f = r.font(prefix, s);
    return paint(f.color(), Paint.BLACK);
  }

  public Paint fill(String name, Selector s) {
    Optional<Fill> f = r.fill(name, s);
    return f.map(ClassLook::paint).orElse(null);
  }

  public Paint colour(String name, Selector s) {
    Optional<Fill> f = r.fill(name, s);
    if (f.isEmpty()) {
      return null;
    }
    Paint p = paint(f.get().primary(), null);
    return p;
  }

  /** A two-colour gradient becomes a gradient paint; where a plain colour is read it counts as its first colour. */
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
    return f.map(ClassLook::paint).orElse(null);
  }

  /**
   * An inline colour specification written on a declaration: {@code #pink;line:red;line.bold;line.dashed;text:blue},
   * {@code #red/blue}, {@code ##[dashed]red}.
   */
  public record InlineStyle(Paint fill, Paint line, double lineWidth, double[] dash, Paint text, Paint header) {

    public static final InlineStyle NONE = new InlineStyle(null, null, 0, null, null, null);

    public static InlineStyle parse(String spec) {
      if (spec == null || spec.isBlank()) {
        return NONE;
      }
      Paint fill = null;
      Paint line = null;
      double width = 0;
      double[] dash = null;
      Paint text = null;
      Paint header = null;
      String s = spec.strip();
      // "##[style]colour" and "##colour" set the border
      int dd = s.indexOf("##");
      String border = null;
      if (dd >= 0) {
        border = s.substring(dd + 2);
        s = s.substring(0, dd);
      }
      for (String part : Regex.split(s, ";")) {
        String p = part.strip();
        if (p.isEmpty()) {
          continue;
        }
        String low = p.toLowerCase(Locale.ROOT);
        if (low.startsWith("#") && !low.startsWith("#line") && !low.startsWith("#text") && !low.startsWith("#back:")
            && !low.startsWith("#header:")) {
          Paint v = parsePaint(p);
          if (v != null) {
            fill = v;
          }
        } else if (low.startsWith("line:") || low.startsWith("#line:")) {
          Paint v = parsePaint(p.substring(p.indexOf(':') + 1));
          if (v != null) {
            line = v;
          }
        } else if (low.startsWith("back:") || low.startsWith("#back:")) {
          Paint v = parsePaint(p.substring(p.indexOf(':') + 1));
          if (v != null) {
            fill = v;
          }
        } else if (low.startsWith("header:") || low.startsWith("#header:")) {
          Paint v = parsePaint(p.substring(p.indexOf(':') + 1));
          if (v != null) {
            header = v;
          }
        } else if (low.startsWith("text:") || low.startsWith("#text:")) {
          Paint v = parsePaint(p.substring(p.indexOf(':') + 1));
          if (v != null) {
            text = v;
          }
        } else if (low.contains("line.bold") || low.equals("bold")) {
          width = 2;
        } else if (low.contains("line.dashed") || low.equals("dashed")) {
          dash = new double[] {7, 7};
        } else if (low.contains("line.dotted") || low.equals("dotted")) {
          dash = new double[] {1, 3};
        } else if (!low.startsWith("line") && !low.startsWith("text") && !low.startsWith("header:")) {
          Paint v = parsePaint(p);
          if (v != null) {
            fill = v;
          }
        }
      }
      if (border != null) {
        String b = border.strip();
        while (b.startsWith("[")) {
          int close = b.indexOf(']');
          if (close < 0) {
            break;
          }
          String st = b.substring(1, close).toLowerCase(Locale.ROOT);
          if (st.contains("dashed")) {
            dash = new double[] {7, 7};
          } else if (st.contains("dotted")) {
            dash = new double[] {1, 3};
          } else if (st.contains("bold")) {
            width = 2;
          }
          b = b.substring(close + 1).strip();
        }
        if (!b.isEmpty()) {
          Paint v = parsePaint(b);
          if (v != null) {
            line = v;
          }
        }
      }
      return new InlineStyle(fill, line, width, dash, text, header);
    }
  }
}
