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
package org.hl7.fhir.uml.graph.description;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.shapes.ShapeStyle;
import org.hl7.fhir.uml.graph.clazz.ClassLook;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.FontSpec;

/**
 * The look of description diagram elements (description.md sections 2.3 and 9): fill, outline, corner radius, fonts
 * and the component and actor styles from the default look, skinparams (flat, block and stereotype-scoped) and the
 * inline colour written on a declaration. The primitives are those of {@link ClassLook}.
 */
final class DescriptionLook {

  private static final Paint DEFAULT_FILL = Paint.of("#F1F1F1");
  private static final Paint LINE = Paint.of("#181818");

  private final ClassLook base;
  private final StyleResolver r;

  DescriptionLook(ClassLook base) {
    this.base = base;
    this.r = base.resolver();
  }

  ClassLook base() {
    return base;
  }

  StyleResolver resolver() {
    return r;
  }

  /** The skinparam prefix of an element kind. */
  static String prefix(ElementKind k) {
    return k.name().toLowerCase(Locale.ROOT);
  }

  static Selector selector(List<String> stereotypes) {
    return Selector.NONE.withStereotypes(stereotypes);
  }

  /** The look of the element's shape (not of a container outline). */
  ShapeStyle shape(Element e, boolean stereotyped) {
    String p = prefix(e.kind());
    Selector s = selector(e.stereotypes());
    ClassLook.InlineStyle inline = inline(e.colour());
    Paint fill = inline.fill();
    if (fill == null) {
      fill = r.userFill(p + "backgroundcolor", s).map(ClassLook::paint).orElse(null);
    }
    if (fill == null) {
      fill = r.userFill("rootbackgroundcolor", Selector.NONE).map(ClassLook::paint).orElse(DEFAULT_FILL);
    }
    Paint line = inline.line();
    if (line == null && r.userSets(p + "bordercolor", s)) {
      line = base.colour(p + "bordercolor", s);
    }
    if (line == null) {
      line = LINE;
    }
    double width = r.userNumber(p + "borderthickness", null, s).orElse(0.5);
    if (inline.lineWidth() > 0) {
      width = inline.lineWidth();
    }
    Stroke st = new Stroke(line, width, inline.dash(), false);
    double rx = r.userNumber(p + "roundcorner", "roundcorner", s).orElse(5) / 2;
    if (e.kind() == ElementKind.NODE || rx < 0) {
      rx = 2.5;
    }
    ShapeStyle.ComponentStyle cs = switch (r.string("componentstyle", s).orElse("").strip().toLowerCase(Locale.ROOT)) {
      case "uml1" -> ShapeStyle.ComponentStyle.UML1;
      case "rectangle" -> ShapeStyle.ComponentStyle.RECTANGLE;
      default -> ShapeStyle.ComponentStyle.UML2;
    };
    ShapeStyle.ActorStyle as = switch (r.string("actorstyle", s).orElse("").strip().toLowerCase(Locale.ROOT)) {
      case "awesome" -> ShapeStyle.ActorStyle.AWESOME;
      case "hollow" -> ShapeStyle.ActorStyle.HOLLOW;
      default -> ShapeStyle.ActorStyle.STICK;
    };
    return new ShapeStyle(fill, st, rx, cs, as, e.business(), stereotyped);
  }

  /** The inline colour spec of a declaration ({@code pink}, {@code lightblue;line:red}); the {@code #} is implied. */
  static ClassLook.InlineStyle inline(String colour) {
    if (colour == null || colour.isBlank()) {
      return ClassLook.InlineStyle.NONE;
    }
    return ClassLook.InlineStyle.parse(colour.startsWith("#") ? colour : "#" + colour);
  }

  private static final String[] ARROW_KEYS = {"arrowcolor", "usecasearrowcolor", "componentarrowcolor",
      "deploymentarrowcolor"};

  /** The link colour: {@code ArrowColor} or the diagram-kind form ({@code skinparam usecase { ArrowColor }}). */
  Paint arrowColour() {
    for (String k : ARROW_KEYS) {
      if (r.userSets(k, Selector.NONE)) {
        Paint c = base.colour(k, Selector.NONE);
        if (c != null) {
          return c;
        }
      }
    }
    return LINE;
  }

  double arrowThickness() {
    return r.userNumber("arrowthickness", null, Selector.NONE).orElse(1);
  }

  /** The {@code packageStyle} skinparam, lower case; empty when unset. */
  String packageStyle() {
    return base.packageStyle();
  }

  FontSpec font(Element e) {
    return base.font(prefix(e.kind()), selector(e.stereotypes()), 14);
  }

  Paint textColour(Element e) {
    ClassLook.InlineStyle in = inline(e.colour());
    if (in.text() != null) {
      return in.text();
    }
    return base.fontColour(prefix(e.kind()), selector(e.stereotypes()));
  }

  FontSpec stereotypeFont(Element e) {
    FontSpec f = base.font(prefix(e.kind()) + "stereotype", selector(e.stereotypes()), 14);
    return f.withItalic(true);
  }

  Align align() {
    return switch (r.string("defaulttextalignment", Selector.NONE).orElse("").strip().toLowerCase(Locale.ROOT)) {
      case "center" -> Align.CENTER;
      case "right" -> Align.RIGHT;
      default -> Align.LEFT;
    };
  }

  // ------------------------------------------------------------------ containers

  /**
   * The element kind whose skinparam group a container reads: a {@code package} whose {@code packageStyle} is one of
   * rectangle, frame, node, cloud, database or card reads that shape's group for font and thickness, and for colours
   * after the {@code package} group (spec/themes.md 13); every other element reads its own.
   */
  ElementKind group(Element e) {
    if (e.kind() != ElementKind.PACKAGE) {
      return e.kind();
    }
    return switch (packageStyle()) {
      case "rectangle", "rect" -> ElementKind.RECTANGLE;
      case "frame" -> ElementKind.FRAME;
      case "node" -> ElementKind.NODE;
      case "cloud" -> ElementKind.CLOUD;
      case "database" -> ElementKind.DATABASE;
      case "card" -> ElementKind.CARD;
      default -> ElementKind.PACKAGE;
    };
  }

  /**
   * The user's colour for a container: its own group's, or for a routed package whichever of the shape's and the
   * {@code package} setting was written last (a theme's shape value loses to a later {@code package} skinparam).
   */
  private Paint userColour(Element e, String part, Selector s) {
    String p = prefix(group(e));
    if (group(e) == e.kind()) {
      return r.userSets(p + part, s) ? base.colour(p + part, s) : null;
    }
    Optional<String> v = r.positionedAmong(List.of(p + part, "package" + part), s);
    return v.flatMap(Fill::parse).map(f -> ClassLook.paint(f)).orElse(null);
  }

  /** The outline stroke of a container: width 1 (1.5 and black for the tabbed package and folder). */
  Stroke containerStroke(Element e) {
    String p = prefix(group(e));
    Selector s = selector(e.stereotypes());
    boolean tabbed = group(e) == ElementKind.PACKAGE || group(e) == ElementKind.FOLDER;
    ClassLook.InlineStyle inline = inline(e.colour());
    Paint c = inline.line();
    if (c == null) {
      c = userColour(e, "bordercolor", s);
    }
    if (c == null) {
      c = tabbed ? Paint.BLACK : LINE;
    }
    double w = r.userNumber(p + "borderthickness", null, s).orElse(tabbed ? 1.5 : 1);
    if (inline.lineWidth() > 0) {
      w = inline.lineWidth();
    }
    return new Stroke(c, w, inline.dash(), false);
  }

  /** The container fill: the inline colour, else the skinparam when the user sets one, else none. */
  Paint containerFill(Element e) {
    ClassLook.InlineStyle inline = inline(e.colour());
    if (inline.fill() != null) {
      return inline.fill();
    }
    String p = prefix(group(e));
    Selector s = selector(e.stereotypes());
    Paint rootFill = r.userFill("rootbackgroundcolor", Selector.NONE).map(ClassLook::paint).orElse(Paint.NONE);
    if (group(e) == e.kind()) {
      return r.userFill(p + "backgroundcolor", s).map(ClassLook::paint).orElse(rootFill);
    }
    Paint own = userColour(e, "backgroundcolor", s);
    return own != null ? own : rootFill;
  }

  FontSpec containerFont(Element e) {
    String p = prefix(group(e));
    FontSpec f = base.font(p, selector(e.stereotypes()), 14);
    return r.string(p + "fontstyle", selector(e.stereotypes())).isPresent() ? f : f.withBold(true);
  }

  Paint containerTextColour(Element e) {
    ClassLook.InlineStyle in = inline(e.colour());
    if (in.text() != null) {
      return in.text();
    }
    return base.fontColour(prefix(group(e)), selector(e.stereotypes()));
  }
}
