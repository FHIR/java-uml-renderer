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
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The WBS layout and drawing (docs/spec/mindmap.md section 11): an org chart. The first level children form a row
 * under the root, joined by a bus; deeper levels hang as indented lists from a trunk at the middle of their parent.
 */
final class WbsLayout {

  private static final double MARGIN = 20;
  private static final double ROW_GAP = 40;
  private static final double SIBLING_GAP = 20;
  private static final double LIST_GAP = 15;
  private static final double INDENT = 10;

  private WbsLayout() {
  }

  private static final class N {
    final TreeLayout.Placed p;
    final List<N> kids = new ArrayList<>();
    double x;
    double y;
    double right;
    double bottom;

    N(TreeLayout.Placed p) {
      this.p = p;
    }

    double centreX() {
      return x + p.w / 2;
    }

    double centreY() {
      return y + p.h / 2;
    }
  }

  static Body draw(TreeDiagram d, TreeStyle style, TextMeasurer measurer) {
    if (d.roots().isEmpty()) {
      return new Body(List.of(), 10, 10, 10, 10);
    }
    N root = build(d.roots().get(0), style, measurer, null);
    double rowY = MARGIN + root.p.h + ROW_GAP;
    double cursor = MARGIN;
    for (N k : root.kids) {
      k.x = cursor;
      k.y = rowY;
      placeKids(k);
      cursor = k.right + SIBLING_GAP;
    }
    double maxRight = MARGIN;
    double maxBottom = MARGIN + root.p.h;
    for (N k : root.kids) {
      maxRight = Math.max(maxRight, k.right);
      maxBottom = Math.max(maxBottom, k.bottom);
    }
    root.y = MARGIN;
    if (root.kids.isEmpty()) {
      root.x = MARGIN;
    } else {
      N first = root.kids.get(0);
      N last = root.kids.get(root.kids.size() - 1);
      root.x = (first.centreX() + last.centreX()) / 2 - root.p.w / 2;
    }
    maxRight = Math.max(maxRight, root.x + root.p.w);
    double busY = root.y + root.p.h + 20;
    Stroke line = style.arrow(root.p.node);
    List<Element> out = new ArrayList<>();
    for (N k : root.kids) {
      out.add(new Line(k.centreX(), busY, k.centreX(), k.y, line));
      node(k, line, measurer, out);
    }
    if (root.kids.size() > 0) {
      out.add(new Line(root.kids.get(0).centreX(), busY, root.kids.get(root.kids.size() - 1).centreX(), busY, line));
    }
    box(root, measurer, out);
    out.add(new Line(root.centreX(), root.y + root.p.h, root.centreX(), busY, line));
    double nw = maxRight + MARGIN;
    double nh = (root.kids.isEmpty() ? busY + MARGIN : maxBottom) + MARGIN;
    return new Body(out, Math.ceil(nw), Math.ceil(nh), nw, nh);
  }

  private static N build(TreeNode n, TreeStyle style, TextMeasurer measurer, N parent) {
    TreeStyle.Look look = style.node(n);
    if (look.boxless()) {
      look = new TreeStyle.Look(look.fill(), look.line(), look.lineWidth(), look.dash(), look.font(),
          look.fontColor(), new double[] {1, 3, 1, 0}, look.margin(), look.rx(), look.maxWidth(), look.align(), true);
    }
    var tl = TextBlockLayout.layout(CreoleParser.parse(n.text()), measurer,
        LayoutOptions.of(look.font(), look.align()).withWrapWidth(look.maxWidth()));
    N out = new N(new TreeLayout.Placed(n, look, tl));
    List<N> left = new ArrayList<>();
    List<N> right = new ArrayList<>();
    for (TreeNode c : n.children()) {
      N k = build(c, style, measurer, out);
      (c.side() == TreeNode.Side.LEFT ? left : right).add(k);
    }
    out.kids.addAll(left);
    out.kids.addAll(right);
    return out;
  }

  /** Places the descendants of a node whose own position is set; fills right and bottom of the subtree. */
  private static void placeKids(N n) {
    n.right = n.x + n.p.w;
    n.bottom = n.y + n.p.h;
    double cursor = n.y + n.p.h + LIST_GAP;
    for (N k : n.kids) {
      k.x = n.centreX() + INDENT;
      k.y = cursor;
      placeKids(k);
      n.right = Math.max(n.right, k.right);
      n.bottom = Math.max(n.bottom, k.bottom);
      cursor = k.bottom + LIST_GAP;
    }
  }

  private static void box(N n, TextMeasurer measurer, List<Element> out) {
    TreeStyle.Look look = n.p.look;
    if (!look.boxless()) {
      out.add(Rect.of(n.x, n.y, n.p.w, n.p.h, look.fill(), look.stroke()));
    }
    out.addAll(TextDrawing.draw(n.p.text, n.x + look.padding()[3], n.y + look.padding()[0], look.fontColor(),
        measurer));
  }

  /** A node below the first level: its box, then its children with their stubs, then the trunk. */
  private static void node(N n, Stroke line, TextMeasurer measurer, List<Element> out) {
    box(n, measurer, out);
    for (N k : n.kids) {
      out.add(new Line(n.centreX(), k.centreY(), k.x, k.centreY(), line));
      node(k, line, measurer, out);
    }
    if (!n.kids.isEmpty()) {
      out.add(new Line(n.centreX(), n.y + n.p.h, n.centreX(), n.kids.get(n.kids.size() - 1).centreY(), line));
    }
  }
}
