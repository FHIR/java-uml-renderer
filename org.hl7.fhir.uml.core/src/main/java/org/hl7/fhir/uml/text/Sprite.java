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
package org.hl7.fhir.uml.text;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.ImageShape;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Stroke;

/**
 * A named picture used as {@code <$name>} in text or as a stereotype (docs/spec/sprites.md, decision 1315). It has a
 * layout size of whole sprite units ({@link #width()} x {@link #height()}) and the drawn shapes in sprite
 * coordinates, every transform already applied. Only paths, circles and ellipses are drawn; the picture is not
 * clipped and not centred in its box.
 */
public final class Sprite {

  /** The ink of a circle's default outline and of a shape without a fill of its own. */
  static final String NONE = "none";

  /** The colour option written as the name {@code blue}: #00F as the ink, #0000FE where it replaces a colour. */
  static final String BLUE = "blue";

  /**
   * One drawn shape. {@code fill} is null for "the ink", {@code "none"}, or a colour; {@code stroke} is null for none;
   * {@code strokeWidth} is NaN when the source gave none. A circle keeps its centre and radius.
   */
  record Shape(List<PathSegments.Seg> segs, boolean circle, double cx, double cy, double r, String fill, String stroke,
      double strokeWidth) {}

  private final String name;
  private final int width;
  private final int height;
  private final List<Shape> shapes;
  private final int weight;
  /** The 24-unit path data of a material icon, drawn as an {@code <image>}; null for every other sprite. */
  private final String imagePath;

  /** The layout size of a material icon in sprite units: the text layer scales it by font size over 13. */
  static final int IMAGE_UNITS = 48;

  Sprite(String name, int width, int height, List<Shape> shapes) {
    this(name, width, height, shapes, null);
  }

  private Sprite(String name, int width, int height, List<Shape> shapes, String imagePath) {
    this.name = name;
    this.width = width;
    this.height = height;
    this.shapes = List.copyOf(shapes);
    this.imagePath = imagePath;
    int w = 1 + this.shapes.size() + (imagePath == null ? 0 : imageWeight(imagePath));
    for (Shape s : this.shapes) {
      w += s.segs().size();
    }
    this.weight = w;
  }

  /** Characters of an {@code <image>} element besides its href: position, size and the attribute names. */
  private static final int IMAGE_ELEMENT_CHARS = 96;

  /**
   * What one {@code <image>} of a material icon costs (decision 1367): the characters it writes, its base64 href
   * ({@link #imageHrefLength}) and the element around it, over the output characters one unit of work stands for, so
   * the work limit bounds the output the uses can write and not only their number.
   */
  static int imageWeight(String pathData24) {
    long chars = imageHrefLength(pathData24) + IMAGE_ELEMENT_CHARS;
    return (int) Math.min(Integer.MAX_VALUE / 2, (chars + SpriteSet.CHARS_PER_WORK - 1) / SpriteSet.CHARS_PER_WORK);
  }

  /** The length of {@link #imageHref} for any colour: the colour is always written as seven characters. */
  static long imageHrefLength(String pathData24) {
    long svg = SVG_HEAD.length() + 7 + SVG_MID.length()
        + pathData24.getBytes(java.nio.charset.StandardCharsets.UTF_8).length + SVG_TAIL.length();
    return DATA_URI.length() + 4 * ((svg + 2) / 3);
  }

  private static final String DATA_URI = "data:image/svg+xml;base64,";
  private static final String SVG_HEAD =
      "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\" width=\"24\" height=\"24\" fill=\"";
  private static final String SVG_MID = "\"><path d=\"";
  private static final String SVG_TAIL = "\"/></svg>";

  /**
   * A material icon (docs/spec/material.md section 5): 48 x 48 sprite units, which at the default font is
   * {@code 51.692} pixels, drawn as one {@code <image>} of the same width and height, rounded to whole pixels,
   * holding an svg of the glyph in the ink (or the colour option).
   */
  static Sprite image(String name, String pathData24) {
    return new Sprite(name, IMAGE_UNITS, IMAGE_UNITS, List.of(), pathData24);
  }

  /**
   * What one use of the sprite costs the diagram's drawing budget: one, plus each shape and each path segment it
   * draws, plus for a material icon the output its {@code <image>} writes ({@link #imageWeight}; {@link
   * SpriteSet#find}).
   */
  int weight() {
    return weight;
  }

  public String name() {
    return name;
  }

  /** The layout width in sprite units (the viewBox width rounded up). */
  public int width() {
    return width;
  }

  /** The layout height in sprite units (the viewBox height rounded up). */
  public int height() {
    return height;
  }

  /** The same picture under another name. */
  Sprite named(String newName) {
    return new Sprite(newName, width, height, shapes, imagePath);
  }

  /**
   * The elements of the sprite with its box's top-left corner at ({@code left}, {@code top}) and scaled by
   * {@code s}.
   *
   * @param ink the paint of shapes without a fill (the text colour)
   * @param option the colour option ({@code "#F00"}, {@code "none"}) or null; it replaces the ink and every explicit
   *     colour of the shapes
   */
  public List<Element> elements(double left, double top, double s, Paint ink, String option) {
    List<Element> out = new ArrayList<>();
    if (imagePath != null) {
      double px = Math.rint(IMAGE_UNITS * s);
      if (px >= 1) {
        out.add(new ImageShape(left, top, px, px, imageHref(option == null ? ink : Paint.orElse(
            option.equals(BLUE) ? "#00F" : option, ink))));
      }
      return out;
    }
    Paint inkPaint = option == null ? ink : Paint.orElse(option.equals(BLUE) ? "#00F" : option, ink);
    // the colour that replaces a shape's own colour: the name blue is not the blue of the ink (spec/sprites.md 3.4);
    // a literal #0000ff is kept
    Paint explicit = option == null ? null : Paint.orElse(option.equals(BLUE) ? "#0000FE" : option, ink);
    for (Shape sh : shapes) {
      Paint fill = sh.fill() == null ? inkPaint
          : sh.fill().equals(NONE) ? Paint.NONE : explicit != null ? explicit : Paint.orElse(sh.fill(), inkPaint);
      Stroke stroke = null;
      if (sh.stroke() != null) {
        Paint p = explicit != null ? explicit : Paint.orElse(sh.stroke(), inkPaint);
        stroke = Stroke.of(p, Double.isNaN(sh.strokeWidth()) ? 0.5 : sh.strokeWidth() * s);
      } else if (sh.circle() || fill == Paint.NONE) {
        // a circle has an outline of its own fill colour; a shape without fill has one of the ink
        stroke = Stroke.of(fill == Paint.NONE ? inkPaint : fill, 0.5);
      }
      if (sh.circle()) {
        out.add(new Ellipse(left + sh.cx() * s, top + sh.cy() * s, sh.r() * s, sh.r() * s, fill, stroke));
        continue;
      }
      PathData pd = new PathData();
      for (PathSegments.Seg g : sh.segs()) {
        double[] a = g.a();
        switch (g.op()) {
          case 'M' -> pd.moveTo(left + a[0] * s, top + a[1] * s);
          case 'L' -> pd.lineTo(left + a[0] * s, top + a[1] * s);
          case 'C' -> pd.cubicTo(left + a[0] * s, top + a[1] * s, left + a[2] * s, top + a[3] * s, left + a[4] * s,
              top + a[5] * s);
          default -> pd.arcTo(Math.abs(a[0] * s), Math.abs(a[1] * s), a[2], a[3] != 0, a[4] != 0, left + a[5] * s,
              top + a[6] * s);
        }
      }
      if (!pd.commands().isEmpty()) {
        out.add(new PathShape(pd, fill, stroke));
      }
    }
    return out;
  }

  /**
   * The colour of a {@code color=} option as the output writes it (spec/sprites.md 3.4): a hex or named colour
   * normalised ({@code #F00}, alpha dropped), {@code transparent} as {@code none}, and anything unreadable white; the
   * name {@code blue} is kept as {@link #BLUE} (#00F as the ink, {@code #0000FE} where it replaces a shape's own
   * colour); a literal {@code #0000ff} is #00F in both.
   */
  static String colourOption(String v) {
    String t = v.strip();
    if (t.equalsIgnoreCase("transparent")) {
      return NONE;
    }
    if (t.equalsIgnoreCase(BLUE)) {
      return BLUE;
    }
    return org.hl7.fhir.uml.style.Color.parse(t)
        .map(c -> new org.hl7.fhir.uml.style.Color(c.r(), c.g(), c.b(), 255).toSvg()).orElse("#FFF");
  }

  /** Whether the sprite draws anything. */
  public boolean isEmpty() {
    return shapes.isEmpty() && imagePath == null;
  }

  /**
   * The data URI of a material icon in {@code paint}: an svg on the 24 grid whose size is the grid and whose fill is
   * the colour (black when the paint is not a plain colour), base64 encoded so the attribute holds nothing but
   * {@code [A-Za-z0-9+/=]}.
   */
  private String imageHref(Paint paint) {
    String c = paint.isNone() || paint.isGradient() ? "#000000" : paint.text();
    if (c.length() == 4) {
      c = "#" + c.charAt(1) + c.charAt(1) + c.charAt(2) + c.charAt(2) + c.charAt(3) + c.charAt(3);
    } else if (c.length() != 7) {
      c = "#000000";
    }
    String svg = SVG_HEAD + c.toLowerCase(java.util.Locale.ROOT) + SVG_MID + imagePath + SVG_TAIL;
    return DATA_URI + java.util.Base64.getEncoder().encodeToString(svg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }
}
