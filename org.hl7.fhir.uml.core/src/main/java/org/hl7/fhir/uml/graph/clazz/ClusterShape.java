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
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The outline and title of a package (class.md section 5): a folder with a title tab by default, stroke {@code #000}
 * 1.5; a rectangle, frame, node, cloud or database outline when a stereotype or {@code packageStyle} selects one.
 */
final class ClusterShape {

  private ClusterShape() {
  }

  /** The style word a group's stereotypes or keyword select, or empty for the default folder. */
  static String style(Group g, ClassLook look) {
    for (Stereotype s : g.stereotypes()) {
      String t = s.text().toLowerCase(Locale.ROOT);
      if (isStyle(t)) {
        return t;
      }
    }
    return switch (g.kind()) {
      case RECTANGLE -> "rectangle";
      case FRAME -> "frame";
      case NODE -> "node";
      case CLOUD -> "cloud";
      case DATABASE -> "database";
      case FOLDER -> "folder";
      default -> "";
    };
  }

  static boolean isStyle(String t) {
    return switch (t) {
      case "rectangle", "frame", "folder", "node", "cloud", "database", "rect" -> true;
      default -> false;
    };
  }

  static org.hl7.fhir.uml.draw.Group draw(Group g, Box b, TextLayout title, ClassLook look, TextMeasurer m, Markers markers) {
    return draw(g, b, title, look, m, markers, false);
  }

  /**
   * As above; {@code leaf} draws an empty braced package with the look of an entity: the default entity fill, stroke
   * 0.5 and a tab one wider (class.md 15.2).
   */
  static org.hl7.fhir.uml.draw.Group draw(Group g, Box b, TextLayout title, ClassLook look, TextMeasurer m, Markers markers,
      boolean leaf) {
    List<Element> out = new ArrayList<>();
    String style = style(g, look);
    boolean styled = !style.isEmpty();
    String skin = look.packageStyle();
    if (!styled && !skin.isEmpty() && !skin.equals("folder") && !skin.equals("package")) {
      style = skin;
    }
    Paint fill = look.packageFill(g);
    Paint border = look.packageBorder(g, styled || leaf);
    if (leaf && fill.isNone()) {
      fill = look.leafPackageFill(g);
    }
    Stroke st = Stroke.of(border, leaf ? 0.5 : styled ? 1 : 1.5);
    double x = b.x();
    double y = b.y();
    double w = b.width();
    double h = b.height();
    Paint fc = look.packageFontColour(g.stereotypes());
    double tw = title == null ? 0 : title.width();
    double th = title == null ? 0 : Math.max(title.height(), 16.488);
    switch (style) {
      case "rectangle", "rect", "node", "cloud", "database" -> {
        out.add(new Rect(x, y, w, h, 2.5, 2.5, fill, st, 1));
        if (title != null) {
          out.addAll(TextDrawing.draw(title, x + (w - tw) / 2, y + 2, fc, m));
        }
      }
      case "frame" -> {
        out.add(new Rect(x, y, w, h, 0, 0, fill, st, 1));
        PathData p = new PathData();
        double tabW = tw + 14;
        p.moveTo(x, y + th + 4).lineTo(x + tabW - 5, y + th + 4).lineTo(x + tabW, y + th - 1).lineTo(x + tabW, y);
        out.add(new PathShape(p, Paint.NONE, st));
        if (title != null) {
          out.addAll(TextDrawing.draw(title, x + 4, y + 2, fc, m));
        }
      }
      default -> {
        double tab = tw + (leaf ? 13 : 12);
        double tabH = th + 6;
        PathData p = new PathData();
        p.moveTo(x + 2.5, y).lineTo(x + tab - 9.5, y).arcTo(3.75, 3.75, 0, false, true, x + tab - 7, y + 2.5)
            .lineTo(x + tab, y + tabH).lineTo(x + w - 2.5, y + tabH)
            .arcTo(2.5, 2.5, 0, false, true, x + w, y + tabH + 2.5).lineTo(x + w, y + h - 2.5)
            .arcTo(2.5, 2.5, 0, false, true, x + w - 2.5, y + h).lineTo(x + 2.5, y + h)
            .arcTo(2.5, 2.5, 0, false, true, x, y + h - 2.5).lineTo(x, y + 2.5)
            .arcTo(2.5, 2.5, 0, false, true, x + 2.5, y);
        out.add(new PathShape(p, fill, st));
        out.add(new Line(x, y + tabH, x + tab, y + tabH, st));
        if (title != null) {
          out.addAll(TextDrawing.draw(title, x + 4, y + 2, fc, m));
        }
      }
    }
    List<Element> children = out;
    if (g.link() != null) {
      EntityBox.LinkSpec ls = EntityBox.LinkSpec.parse(g.link().raw());
      if (ls != null) {
        children = List.of(new Anchor(ls.url(), ls.tooltip(), "_top", out));
      }
    }
    return new org.hl7.fhir.uml.draw.Group(markers, null, children);
  }
}
