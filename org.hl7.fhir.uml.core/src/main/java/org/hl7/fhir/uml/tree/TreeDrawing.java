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
package org.hl7.fhir.uml.tree;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Draws a laid out mindmap as display-list elements in the oracle's order: node by node in tree order (a node, then
 * the connector to its parent, then its children; right side before left side).
 */
final class TreeDrawing {

  private final TreeStyle style;
  private final TextMeasurer measurer;
  private final boolean vertical;
  private final boolean wordByWord;

  /** {@code wordByWord}: the plain theme writes its unquoted Verdana text one text per word (themes.md 9). */
  TreeDrawing(TreeStyle style, TextMeasurer measurer, boolean vertical, boolean wordByWord) {
    this.style = style;
    this.measurer = measurer;
    this.vertical = vertical;
    this.wordByWord = wordByWord;
  }

  Body draw(TreeLayout.Result r) {
    List<Element> out = new ArrayList<>();
    for (TreeLayout.Placed root : r.roots()) {
      node(root, out);
    }
    return new Body(out, r.canvasWidth(), r.canvasHeight(), r.naturalWidth(), r.naturalHeight());
  }

  private void node(TreeLayout.Placed p, List<Element> out) {
    TreeStyle.Look look = p.look;
    if (!look.boxless()) {
      if (look.rx() > 0) {
        out.add(Rect.rounded(p.x, p.y, p.w, p.h, look.rx(), look.rx(), look.fill(), look.stroke()));
      } else {
        out.add(Rect.of(p.x, p.y, p.w, p.h, look.fill(), look.stroke()));
      }
    }
    List<Element> text =
        TextDrawing.draw(p.text, p.x + look.padding()[3], p.y + look.padding()[0], look.fontColor(), measurer);
    out.addAll(wordByWord ? TextDrawing.verdanaWords(text, measurer) : text);
    for (TreeNode.Side side : TreeNode.Side.values()) {
      for (TreeLayout.Placed k : p.kids) {
        if (k.node.side() == side) {
          node(k, out);
        }
      }
    }
    if (p.parent != null) {
      out.add(connector(p.parent, p));
    }
  }

  private Element connector(TreeLayout.Placed parent, TreeLayout.Placed child) {
    PathData d = new PathData();
    boolean positive = child.node.side() == TreeNode.Side.RIGHT;
    if (vertical) {
      double px = parent.x + parent.w / 2;
      double cx = child.x + child.w / 2;
      if (positive) {
        double pb = parent.y + parent.h;
        double ct = child.y;
        d.moveTo(px, pb).lineTo(px, pb + 3).cubicTo(px, pb + 10, cx, ct - 10, cx, ct - 3).lineTo(cx, ct);
      } else {
        double pt = parent.y;
        double cb = child.y + child.h;
        d.moveTo(px, pt).lineTo(px, pt - 3).cubicTo(px, pt - 10, cx, cb + 10, cx, cb + 3).lineTo(cx, cb);
      }
    } else {
      double py = parent.y + parent.h / 2;
      double cy = child.y + child.h / 2;
      if (positive) {
        double px = parent.x + parent.w;
        double cx = child.x;
        d.moveTo(px, py).lineTo(px + 10, py).cubicTo(px + 25, py, cx - 25, cy, cx - 10, cy).lineTo(cx, cy);
      } else {
        double px = parent.x;
        double cx = child.x + child.w;
        d.moveTo(px, py).lineTo(px - 10, py).cubicTo(px - 25, py, cx + 25, cy, cx + 10, cy).lineTo(cx, cy);
      }
    }
    return new PathShape(d, Paint.NONE, style.arrow(child.node));
  }
}
