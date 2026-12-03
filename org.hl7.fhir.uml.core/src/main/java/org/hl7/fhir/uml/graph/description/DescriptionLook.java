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
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.shapes.ShapeStyle;
import org.hl7.fhir.uml.graph.clazz.ClassLook;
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
      fill = DEFAULT_FILL;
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

  /** The outline stroke of a container: width 1 (1.5 and black for the tabbed package and folder). */
  Stroke containerStroke(Element e) {
    String p = prefix(e.kind());
    Selector s = selector(e.stereotypes());
    boolean tabbed = e.kind() == ElementKind.PACKAGE || e.kind() == ElementKind.FOLDER;
    ClassLook.InlineStyle inline = inline(e.colour());
    Paint c = inline.line();
    if (c == null && r.userSets(p + "bordercolor", s)) {
      c = base.colour(p + "bordercolor", s);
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
    String p = prefix(e.kind());
    Selector s = selector(e.stereotypes());
    return r.userFill(p + "backgroundcolor", s).map(ClassLook::paint).orElse(Paint.NONE);
  }

  FontSpec containerFont(Element e) {
    FontSpec f = base.font(prefix(e.kind()), selector(e.stereotypes()), 14);
    return r.string(prefix(e.kind()) + "fontstyle", selector(e.stereotypes())).isPresent() ? f : f.withBold(true);
  }

  Paint containerTextColour(Element e) {
    ClassLook.InlineStyle in = inline(e.colour());
    if (in.text() != null) {
      return in.text();
    }
    return base.fontColour(prefix(e.kind()), selector(e.stereotypes()));
  }
}
