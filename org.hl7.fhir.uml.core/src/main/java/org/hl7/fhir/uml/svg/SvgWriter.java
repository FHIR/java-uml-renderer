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
package org.hl7.fhir.uml.svg;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.ImageShape;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Shadowed;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;

/**
 * Writes a {@link DisplayList} as SVG 1.1.
 *
 * <p>The output is deterministic: attribute order is fixed per element kind, numbers go through one
 * formatter, elements are written in list order, and nothing depends on time, locale, randomness or
 * map iteration. The same display list and options always give the same bytes.
 *
 * <p>What is never written: XML declaration, DOCTYPE, processing instructions, comments, scripts,
 * {@code foreignObject}, event handler attributes, external references. Every string value is escaped;
 * colours, font families, targets and numbers are validated or restricted to safe alphabets first.
 */
public final class SvgWriter {

  private static final String SVG_NS = "http://www.w3.org/2000/svg";
  private static final String XLINK_NS = "http://www.w3.org/1999/xlink";
  private static final int MAX_DEPTH = 64;

  private final SvgOptions options;
  private final StringBuilder out = new StringBuilder(4096);
  private final List<String> warnings = new ArrayList<>();
  private final java.util.Map<String, String> gradientIds = new java.util.LinkedHashMap<>();
  private final java.util.Map<Paint, String> textBackgroundIds = new java.util.LinkedHashMap<>();
  private final StringBuilder definitions = new StringBuilder();
  /** Id of the shared drop-shadow filter once registered, else null. */
  private String shadowId;
  /** Set while a {@link Shadowed} shape is written: the shape adds the filter reference. */
  private boolean shadowNext;

  private SvgWriter(SvgOptions options) {
    this.options = options;
  }

  /** Writes with default options (fixed dimensions, no id prefix). */
  public static SvgDocument write(DisplayList list) {
    return write(list, SvgOptions.defaults());
  }

  /** Writes with the given options. */
  public static SvgDocument write(DisplayList list, SvgOptions options) {
    SvgWriter w = new SvgWriter(options == null ? SvgOptions.defaults() : options);
    w.root(list);
    return new SvgDocument(w.out.toString(), w.warnings);
  }

  private void root(DisplayList list) {
    double width = size(list.width(), "width");
    double height = size(list.height(), "height");
    String w = Numbers.format(width);
    String h = Numbers.format(height);
    String attrW = list.exactWidth() > 0 ? Numbers.format(list.exactWidth()) : w;
    String attrH = list.exactHeight() > 0 ? Numbers.format(list.exactHeight()) : h;
    out.append("<svg xmlns=\"").append(SVG_NS).append("\" xmlns:xlink=\"").append(XLINK_NS)
        .append("\" version=\"1.1\"");
    String type = token(list.diagramType());
    if (!type.isEmpty()) {
      attr("data-diagram-type", type);
    }
    String background = list.background() == null || list.background().isNone() ? null
        : list.background().text();
    if (options.fixedDimensions()) {
      StringBuilder style = new StringBuilder();
      style.append("width:").append(w).append("px;height:").append(h).append("px;");
      if (background != null) {
        style.append("background:").append(background).append(';');
      }
      rawAttr("style", style.toString());
      rawAttr("width", attrW + "px");
      rawAttr("height", attrH + "px");
    } else if (background != null) {
      rawAttr("style", "background:" + background + ";");
    }
    rawAttr("viewBox", "0 0 " + w + " " + h);
    rawAttr("zoomAndPan", "magnify");
    rawAttr("preserveAspectRatio", "none");
    rawAttr("contentStyleType", "text/css");
    out.append(">\n");
    int headEnd = out.length();
    out.append("<g font-family=\"sans-serif\" lengthAdjust=\"spacing\">\n");
    for (Element e : list.elements()) {
      element(e, 0);
    }
    out.append("</g>\n</svg>");
    out.insert(headEnd, definitions.length() == 0 ? "<defs/>\n" : "<defs>" + definitions + "</defs>\n");
  }

  private double size(double v, String what) {
    if (Double.isNaN(v) || Double.isInfinite(v) || v < 1) {
      warnings.add("canvas " + what + " is not a positive finite number; written as 1");
      return 1;
    }
    return v;
  }

  private void element(Element e, int depth) {
    if (depth > MAX_DEPTH) {
      warnings.add("element nesting deeper than " + MAX_DEPTH + " dropped");
      return;
    }
    if (e == null) {
      return;
    }
    if (e instanceof Rect r) {
      rect(r);
    } else if (e instanceof Line l) {
      line(l);
    } else if (e instanceof Polygon p) {
      polygon(p);
    } else if (e instanceof Ellipse el) {
      ellipse(el);
    } else if (e instanceof PathShape p) {
      path(p);
    } else if (e instanceof ImageShape im) {
      image(im);
    } else if (e instanceof TextRun t) {
      text(t);
    } else if (e instanceof Group g) {
      group(g, depth);
    } else if (e instanceof Anchor a) {
      anchor(a, depth);
    } else if (e instanceof Shadowed s) {
      shadowNext = true;
      element(s.shape(), depth + 1);
      shadowNext = false;
    }
  }

  private void rect(Rect r) {
    out.append("<rect");
    num("x", r.x());
    num("y", r.y());
    num("width", Math.max(0, r.width()));
    num("height", Math.max(0, r.height()));
    fill(r.fill());
    if (r.fillOpacity() != 1) {
      num("fill-opacity", Math.max(0, Math.min(1, r.fillOpacity())));
    }
    stroke(r.stroke());
    if (r.rx() > 0) {
      num("rx", r.rx());
    }
    if (r.ry() > 0) {
      num("ry", r.ry());
    }
    shadowAttr();
    out.append("/>\n");
  }

  /** Points the shape being written at the shared drop-shadow filter, registering it on first use. */
  private void shadowAttr() {
    if (!shadowNext) {
      return;
    }
    shadowNext = false;
    if (shadowId == null) {
      shadowId = options.idPrefix() + "f1";
      // blur 2, 40% black, offset 4 right and down, the shape drawn over it (spec defaults.md, ACT-15/p)
      definitions.append("<filter id=\"").append(Xml.attribute(shadowId))
          .append("\" x=\"-1\" y=\"-1\" width=\"300%\" height=\"300%\">")
          .append("<feGaussianBlur result=\"blurOut\" stdDeviation=\"2\"/>")
          .append("<feColorMatrix type=\"matrix\" in=\"blurOut\" result=\"blurOut2\" ")
          .append("values=\"0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 .4 0\"/>")
          .append("<feOffset result=\"blurOut3\" in=\"blurOut2\" dx=\"4\" dy=\"4\"/>")
          .append("<feBlend in=\"SourceGraphic\" in2=\"blurOut3\" mode=\"normal\"/></filter>");
    }
    rawAttr("filter", "url(#" + shadowId + ")");
  }

  private void line(Line l) {
    out.append("<line");
    num("x1", l.x1());
    num("y1", l.y1());
    num("x2", l.x2());
    num("y2", l.y2());
    stroke(l.stroke());
    out.append("/>\n");
  }

  private void polygon(Polygon p) {
    out.append("<polygon");
    StringBuilder sb = new StringBuilder();
    for (Point pt : p.points()) {
      if (sb.length() > 0) {
        sb.append(',');
      }
      sb.append(Numbers.format(pt.x())).append(',').append(Numbers.format(pt.y()));
    }
    rawAttr("points", sb.toString());
    fill(p.fill());
    stroke(p.stroke());
    shadowAttr();
    out.append("/>\n");
  }

  private void ellipse(Ellipse e) {
    out.append("<ellipse");
    num("cx", e.cx());
    num("cy", e.cy());
    num("rx", Math.max(0, e.rx()));
    num("ry", Math.max(0, e.ry()));
    fill(e.fill());
    stroke(e.stroke());
    shadowAttr();
    out.append("/>\n");
  }

  private void path(PathShape p) {
    out.append("<path");
    StringBuilder sb = new StringBuilder();
    for (PathData.Command c : p.data().commands()) {
      if (sb.length() > 0) {
        sb.append(' ');
      }
      sb.append(c.letter());
      double[] a = c.args();
      for (int i = 0; i < a.length; i++) {
        if (i > 0) {
          sb.append(',');
        }
        sb.append(Numbers.format(a[i]));
      }
    }
    rawAttr("d", sb.toString());
    fill(p.fill());
    stroke(p.stroke());
    shadowAttr();
    out.append("/>\n");
  }

  /** The attribute order of the reference output: width, height, x, y, href. */
  private void image(ImageShape im) {
    out.append("<image");
    num("width", Math.max(0, im.width()));
    num("height", Math.max(0, im.height()));
    num("x", im.x());
    num("y", im.y());
    attr("xlink:href", im.href());
    out.append("/>\n");
  }

  private void text(TextRun t) {
    out.append("<text");
    num("x", t.x());
    num("y", t.y());
    rawAttr("fill", t.fill().text());
    num("font-size", t.fontSize() > 0 ? t.fontSize() : 0);
    // one UTF-16 unit: a character outside the BMP (an emoji) still gets its length (corpus ansforge)
    boolean single = t.text().length() == 1;
    if (!single && !Double.isNaN(t.textLength()) && !Double.isInfinite(t.textLength())) {
      num("textLength", Math.max(0, t.textLength()));
    }
    if (t.bold()) {
      rawAttr("font-weight", "700");
    }
    if (t.italic()) {
      rawAttr("font-style", "italic");
    }
    if (t.decoration().svg() != null) {
      rawAttr("text-decoration", t.decoration().svg());
    }
    String family = family(t.fontFamily());
    if (!family.isEmpty()) {
      rawAttr("font-family", family); // sanitised to letters, digits and a few marks; the quotes are written raw
    }
    if (!t.background().isNone()) {
      attr("filter", "url(#" + textBackgroundId(t.background()) + ")");
    }
    out.append('>').append(Xml.text(blankAsNbsp(t.text()))).append("</text>\n");
  }

  /** A fill over the text's object bounds, composited behind the glyphs. */
  private String textBackgroundId(Paint paint) {
    return textBackgroundIds.computeIfAbsent(paint, colour -> {
      String id = options.idPrefix() + "text-bg-" + (textBackgroundIds.size() + 1);
      definitions.append("<filter id=\"").append(Xml.attribute(id))
          .append("\" x=\"0\" y=\"0\" width=\"1\" height=\"1\"><feFlood flood-color=\"")
          .append(Xml.attribute(colour.text())).append('"');
      if (colour.opacity() < 1) {
        definitions.append(" flood-opacity=\"").append(Numbers.format(colour.opacity())).append('"');
      }
      definitions.append(" result=\"background\"/>")
          .append("<feComposite in=\"SourceGraphic\" in2=\"background\" operator=\"over\"/></filter>");
      return id;
    });
  }

  /**
   * The oracle never writes a text of ASCII spaces only: a blank run that is drawn is a run of no-break spaces
   * (spec/text-nonlatin.md section 10; none of the stored output holds a text of plain spaces).
   */
  private static String blankAsNbsp(String s) {
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) != ' ') {
        return s;
      }
    }
    return s.isEmpty() ? s : "\u00A0".repeat(s.length());
  }

  private void group(Group g, int depth) {
    out.append("<g");
    Markers m = g.markers();
    optional("class", m.cssClass());
    optional("data-qualified-name", m.qualifiedName());
    // they name entities, whose ids carry the prefix (decision 1442)
    optional("data-entity-uid", prefixed(m.entityUid()));
    optional("data-entity-1", prefixed(m.entity1()));
    optional("data-entity-2", prefixed(m.entity2()));
    optional("data-link-type", m.linkType());
    optional("data-visibility-modifier", m.visibilityModifier());
    if (m.id() != null) {
      attr("id", options.idPrefix() + m.id());
    }
    if (m.sourceLine() != null) {
      rawAttr("data-source-line", Integer.toString(m.sourceLine()));
    }
    out.append(">\n");
    if (g.tooltip() != null) {
      out.append("<title>").append(Xml.text(g.tooltip())).append("</title>\n");
    }
    for (Element c : g.children()) {
      element(c, depth + 1);
    }
    out.append("</g>\n");
  }

  private void anchor(Anchor a, int depth) {
    String href = LinkPolicy.sanitize(a.href());
    String tooltip = a.tooltip();
    if (href == null) {
      // the oracle keeps the anchor and the text, empties the target and keeps the original as the title
      warnings.add("link refused (scheme or form not allowed): " + describe(a.href()));
      href = "";
      if (tooltip == null && a.href() != null) {
        tooltip = a.href().strip();
      }
    }
    out.append("<a");
    String target = target(a.target());
    if (!target.isEmpty()) {
      attr("target", target);
    }
    attr("href", href);
    attr("xlink:href", href);
    rawAttr("xlink:type", "simple");
    rawAttr("xlink:actuate", "onRequest");
    rawAttr("xlink:show", "new");
    if (tooltip != null) {
      attr("title", tooltip);
      attr("xlink:title", tooltip);
    }
    out.append(">\n");
    for (Element c : a.children()) {
      element(c, depth + 1);
    }
    out.append("</a>\n");
  }

  private static String describe(String href) {
    if (href == null) {
      return "(null)";
    }
    String s = href.length() > 60 ? href.substring(0, 60) + "..." : href;
    StringBuilder sb = new StringBuilder();
    for (char c : s.toCharArray()) {
      sb.append(c < 0x20 || c == 0x7F ? '?' : c);
    }
    return sb.toString();
  }

  private void fill(Paint p) {
    if (p != null && p.isGradient()) {
      rawAttr("fill", "url(#" + gradientId(p) + ")");
      return;
    }
    rawAttr("fill", p == null ? "none" : p.text());
    if (p != null && p.opacity() < 1) {
      num("fill-opacity", p.opacity());
    }
  }

  /** Registers the gradient (once per distinct paint) and returns its id. */
  private String gradientId(Paint p) {
    String key = p.text() + ">" + p.gradientTo().text() + p.gradientDirection();
    String id = gradientIds.get(key);
    if (id == null) {
      id = options.idPrefix() + "g" + (gradientIds.size() + 1);
      gradientIds.put(key, id);
      String coords = switch (p.gradientDirection()) {
        case '|' -> "x1=\"0%\" y1=\"50%\" x2=\"100%\" y2=\"50%\"";
        case '/' -> "x1=\"0%\" y1=\"100%\" x2=\"100%\" y2=\"0%\"";
        case '\\' -> "x1=\"0%\" y1=\"0%\" x2=\"100%\" y2=\"100%\"";
        default -> "x1=\"50%\" y1=\"0%\" x2=\"50%\" y2=\"100%\"";
      };
      definitions.append("<linearGradient ").append(coords).append(" id=\"").append(id)
          .append("\"><stop stop-color=\"").append(p.text()).append("\" offset=\"0%\"/><stop stop-color=\"")
          .append(p.gradientTo().text()).append("\" offset=\"100%\"/></linearGradient>");
    }
    return id;
  }

  private void stroke(Stroke s) {
    if (s == null) {
      return;
    }
    if (s.paint().isNone()) {
      if (s.width() < 0) {
        rawAttr("style", "stroke:none;"); // an explicit "no outline" (table cell backgrounds)
      }
      return;
    }
    StringBuilder sb = new StringBuilder();
    sb.append("stroke:").append(s.paint().isGradient() ? "url(#" + gradientId(s.paint()) + ")" : s.paint().text())
        .append(";stroke-width:")
        .append(Numbers.format(Math.max(0, s.width()))).append(';');
    List<String> parts = new ArrayList<>();
    for (double d : s.dash()) {
      if (!Double.isNaN(d) && !Double.isInfinite(d) && d >= 0) {
        parts.add(Numbers.format(d));
      }
    }
    if (!parts.isEmpty()) {
      sb.append("stroke-dasharray:").append(String.join(",", parts)).append(';');
    }
    if (s.miterJoin()) {
      sb.append("stroke-linejoin:miter;stroke-miterlimit:10;");
    }
    rawAttr("style", sb.toString());
  }

  private void num(String name, double v) {
    rawAttr(name, Numbers.format(v));
  }

  private void optional(String name, String value) {
    if (value != null) {
      attr(name, value);
    }
  }

  private void attr(String name, String value) {
    out.append(' ').append(name).append("=\"").append(Xml.attribute(value)).append('"');
  }

  /** {@code value} with the id prefix, or null for null. */
  private String prefixed(String value) {
    return value == null ? null : options.idPrefix() + value;
  }

  /**
   * For values built only from safe alphabets (numbers, validated colours, fixed words), written without escaping. Each
   * value is still checked against that alphabet ({@link #safeRaw}), so a value that could end the attribute, start
   * markup or an entity, or carry a control character can never reach the output unescaped: it stops the drawing with an
   * internal error instead (decision 1443).
   */
  private void rawAttr(String name, String value) {
    out.append(' ').append(name).append("=\"").append(safeRaw(value)).append('"');
  }

  /**
   * {@code value} when every character is one a raw attribute value may hold: an ASCII letter or digit, space, or one of
   * {@code # % ( ) , . : ; _ - / ' + !}. Throws {@link IllegalStateException} for anything else, in particular
   * {@code " < > &}, a control character or a non-ASCII character.
   */
  static String safeRaw(String value) {
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      boolean ok = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || RAW_MARKS.indexOf(c) >= 0;
      if (!ok) {
        throw new IllegalStateException("unsafe character U+" + String.format(java.util.Locale.ROOT, "%04X", (int) c)
            + " in a raw SVG attribute value");
      }
    }
    return value;
  }

  /** The marks a raw attribute value may hold besides ASCII letters and digits. */
  private static final String RAW_MARKS = " #%(),.:;_-/'+!";

  private static String token(String s) {
    if (s == null) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    for (char c : s.toCharArray()) {
      if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_'
          || c == '-') {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  private static String family(String s) {
    if (s == null) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    for (char c : s.toCharArray()) {
      if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == ' '
          || c == '_' || c == '-' || c == ',' || c == '.') {
        sb.append(c);
      }
    }
    String name = sb.toString().strip();
    // a family name with a space is written in single quotes (spec/text-nonlatin.md section 7)
    return name.indexOf(' ') >= 0 && name.indexOf(',') < 0 ? "'" + name + "'" : name;
  }

  private static String target(String s) {
    return s == null ? "" : token(s);
  }
}
