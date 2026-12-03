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
package org.hl7.fhir.uml.data;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Decoration;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextMeasurer;

/** Draws a placed {@link DataLayout} into display-list elements in body coordinates. */
final class DataDrawing {

  private static final Paint BOX_FILL = Paint.of("#F1F1F1");
  private static final Paint HIGHLIGHT = Paint.of("#CCFF02");
  private static final double ARROW_LEN = 7.545;
  private static final double ARROW_HALF = 3.018;
  private static final double ARROW_NOTCH = 2.264;

  private final DataLayout lay;
  private final TextMeasurer m;
  private final Paint boxFill;
  private final Paint boxLine;
  private final Paint highlight;
  private final Paint text;
  private final Paint arrow;
  private final List<Element> out = new ArrayList<>();

  private DataDrawing(DataLayout layout, DataStyle style, TextMeasurer measurer) {
    this.lay = layout;
    this.m = measurer;
    this.boxFill = style.colour("node", "backgroundcolor").orElse(BOX_FILL);
    this.boxLine = style.colour("node", "linecolor").orElse(Paint.BLACK);
    this.highlight = style.colour("highlight", "backgroundcolor").orElse(HIGHLIGHT);
    this.text = style.colour("node", "fontcolor").orElse(Paint.BLACK);
    this.arrow = style.colour("arrow", "linecolor").orElse(Paint.BLACK);
  }

  static List<Element> draw(DataLayout layout, DataStyle style, TextMeasurer measurer) {
    DataDrawing d = new DataDrawing(layout, style, measurer);
    for (DataLayout.Node n : layout.preorder) {
      d.box(n);
    }
    d.links(layout.root);
    return d.out;
  }

  private void box(DataLayout.Node n) {
    out.add(Rect.rounded(n.x, n.y, n.w, n.h, 5, 5, boxFill, Stroke.of(boxFill, 1.5)));
    if (!n.empty) {
      for (int i = 0; i < n.rows.size(); i++) {
        if (n.rows.get(i).highlight) {
          out.add(Rect.rounded(n.x + 1.5, n.y + i * lay.rowHeight, n.w - 3, lay.rowHeight, 2, 2, highlight,
              Stroke.of(highlight, 1)));
        }
      }
      double sep = n.x + DataLayout.PAD + n.keyWidth + DataLayout.PAD;
      for (int i = 0; i < n.rows.size(); i++) {
        DataLayout.Row r = n.rows.get(i);
        double top = n.y + i * lay.rowHeight;
        if (r.key != null) {
          cell(r.key, n.x + DataLayout.PAD, top);
          cell(r.value, sep + DataLayout.PAD, top);
          out.add(new Line(sep, top, sep, top + lay.rowHeight, Stroke.of(Paint.BLACK, 1)));
        } else {
          cell(r.value, n.x + DataLayout.PAD, top);
        }
        if (i < n.rows.size() - 1) {
          double y = top + lay.rowHeight;
          out.add(new Line(n.x, y, n.x + n.w, y, Stroke.of(Paint.BLACK, 1)));
        }
      }
    }
    out.add(Rect.rounded(n.x, n.y, n.w, n.h, 5, 5, Paint.NONE, Stroke.of(boxLine, 1.5)));
  }

  private void cell(DataLayout.Cell c, double x, double rowTop) {
    FontSpec f = c.bold ? FontSpec.of(DataLayout.FONT).withBold(true) : FontSpec.of(DataLayout.FONT);
    if (c.layout != null) {
      out.addAll(TextDrawing.draw(c.layout, x, rowTop + DataLayout.ROW_PAD / 2, text, m));
      return;
    }
    double baseline = rowTop + DataLayout.ROW_PAD / 2 + m.ascent(f);
    double len = c.placeholder || c.plain.codePointCount(0, c.plain.length()) > 1 ? c.width : Double.NaN;
    out.add(new TextRun(x, baseline, c.plain, null, DataLayout.FONT, text, c.bold, false, Decoration.NONE, len));
  }

  private void links(DataLayout.Node n) {
    for (DataLayout.Row r : n.rows) {
      if (r.child != null) {
        links(r.child);
      }
    }
    for (int i = 0; i < n.rows.size(); i++) {
      DataLayout.Row r = n.rows.get(i);
      if (r.child != null) {
        link(n, i, r.child);
      }
    }
  }

  private void link(DataLayout.Node n, int row, DataLayout.Node child) {
    double sx = Math.round(n.x + n.w - 12);
    double sy = n.y + n.h / 2 + DataLayout.port(n, row);
    double p0x = sx + 13;
    double cc = child.y + child.h / 2;
    double ty = cc + (sy - cc) * 0.45;
    ty = Math.max(child.y + 4, Math.min(child.y + child.h - 4, ty));
    double tx = child.x + 0.2;
    double dx = tx - p0x;
    double dy = ty - sy;
    double len = Math.max(1e-6, Math.hypot(dx, dy));
    double ux = dx / len;
    double uy = dy / len;
    double ex = tx - ARROW_LEN * ux;
    double ey = ty - ARROW_LEN * uy;
    double c1x = p0x + 0.33 * (ex - p0x);
    double c2x = ex - 0.315 * (ex - p0x);
    double c2y = ey - 0.315 * (ey - sy);
    PathData curve = new PathData().moveTo(sx, sy).lineTo(p0x, sy).cubicTo(c1x, sy, c2x, c2y, ex, ey);
    out.add(new PathShape(curve, Paint.NONE, Stroke.dashed(arrow, 1, 3, 3)));
    double px = -uy * ARROW_HALF;
    double py = ux * ARROW_HALF;
    PathData head = new PathData().moveTo(ex + px, ey + py)
        .lineTo(ex + ARROW_NOTCH * ux, ey + ARROW_NOTCH * uy).lineTo(ex - px, ey - py).lineTo(tx, ty)
        .lineTo(ex + px, ey + py);
    out.add(new PathShape(head, arrow, Stroke.of(Paint.NONE, 0)));
    out.add(new Ellipse(sx, sy, 3, 3, arrow, Stroke.of(arrow, 1)));
  }
}
