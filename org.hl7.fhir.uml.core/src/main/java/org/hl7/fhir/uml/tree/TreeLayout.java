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
import java.util.Arrays;
import java.util.List;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The mindmap layout (docs/spec/mindmap.md section 2 to 4): a tidy tree packed by contours. The depth axis is x for
 * the default left to right layout and y for top to bottom; the breadth axis is the other one. Children keep source
 * order along the breadth axis; each child subtree is pushed as far toward the start as the earlier siblings allow at
 * every depth; a parent is centred on the middle of its children's extent, margins included.
 */
final class TreeLayout {

  /** A laid out node: position and size in diagram coordinates, its look and text. */
  static final class Placed {
    final TreeNode node;
    final TreeStyle.Look look;
    final TextLayout text;
    final double w;
    final double h;
    double x;
    double y;
    Placed parent;
    final List<Placed> kids = new ArrayList<>();
    /** Centre on the breadth axis relative to the parent's centre. */
    double rel;
    double centre;

    Placed(TreeNode node, TreeStyle.Look look, TextLayout text) {
      this.node = node;
      this.look = look;
      this.text = text;
      this.w = text.width() + look.padding()[1] + look.padding()[3];
      this.h = text.height() + look.padding()[0] + look.padding()[2];
    }
  }

  /** The result: the trees (roots in source order), canvas size and the unrounded extents. */
  record Result(List<Placed> roots, double canvasWidth, double canvasHeight, double naturalWidth,
      double naturalHeight) {
  }

  /** Margins along the depth axis (before, after) and breadth axis (before, after) of the layout. */
  private final boolean vertical;
  private final TreeStyle style;
  private final TextMeasurer measurer;

  /** A contour: per depth level the lowest and highest breadth coordinate of the (margin inflated) boxes. */
  private static final class Contour {
    /** The node's own box (margins included) on the breadth axis. */
    double boxLo;
    double boxHi;
    /** The extent of all descendants (infinities when there are none). */
    double descLo = Double.POSITIVE_INFINITY;
    double descHi = Double.NEGATIVE_INFINITY;
    /** The node's size along the depth axis, and how far its deepest descendant reaches along it. */
    double size;
    double reach;

    boolean hasDesc() {
      return descLo != Double.POSITIVE_INFINITY;
    }

    /** The size along the depth axis including the 10 long stub that leaves a node with children. */
    double extent() {
      return size + (hasDesc() ? STUB : 0);
    }

    double lo() {
      return Math.min(boxLo, descLo);
    }

    double hi() {
      return Math.max(boxHi, descHi);
    }
  }

  TreeLayout(TreeStyle style, TextMeasurer measurer, boolean vertical) {
    this.style = style;
    this.measurer = measurer;
    this.vertical = vertical;
  }

  Result layout(TreeDiagram d) {
    List<Placed> roots = new ArrayList<>();
    int total = 0;
    for (TreeNode r : d.roots()) {
      roots.add(build(r, null));
    }
    List<Contour> rootContours = new ArrayList<>();
    for (Placed r : roots) {
      Contour right = arrange(r, sideKids(r, TreeNode.Side.RIGHT));
      Contour left = arrange(r, sideKids(r, TreeNode.Side.LEFT));
      rootContours.add(merge(right, left, r));
    }
    // stack the trees like siblings of an invisible root
    double[] offsets = stack(rootContours);
    for (int i = 0; i < roots.size(); i++) {
      roots.get(i).centre = offsets[i];
      centres(roots.get(i));
    }
    for (Placed r : roots) {
      total += depthPositions(r);
    }
    return finish(d, roots, total);
  }

  private Placed build(TreeNode n, Placed parent) {
    TreeStyle.Look look = style.node(n);
    if (look.boxless() && parent != null && n.side() == TreeNode.Side.LEFT && !vertical) {
      // a boxless node on the left side keeps its 3 px of padding on the side that faces its parent
      double[] pad = look.padding();
      look = new TreeStyle.Look(look.fill(), look.line(), look.lineWidth(), look.dash(), look.font(),
          look.fontColor(), new double[] {pad[0], pad[3], pad[2], pad[1]}, look.margin(), look.rx(),
          look.maxWidth(), look.align(), true);
    }
    TextLayout tl = TextBlockLayout.layout(CreoleParser.parse(n.text()), measurer,
        LayoutOptions.of(look.font(), look.align()).withWrapWidth(look.maxWidth()));
    Placed p = new Placed(n, look, tl);
    p.parent = parent;
    for (TreeNode c : n.children()) {
      p.kids.add(build(c, p));
    }
    return p;
  }

  private static List<Placed> sideKids(Placed p, TreeNode.Side side) {
    List<Placed> out = new ArrayList<>();
    for (Placed k : p.kids) {
      if (k.node.side() == side) {
        out.add(k);
      }
    }
    return out;
  }

  private double breadth(Placed p) {
    return vertical ? p.w : p.h;
  }

  private double marginBefore(Placed p) {
    return vertical ? p.look.margin()[3] : p.look.margin()[0];
  }

  private double marginAfter(Placed p) {
    return vertical ? p.look.margin()[1] : p.look.margin()[2];
  }

  /**
   * Lays out the given children of {@code p}: sets each child's {@code rel} (centre relative to p's centre) and
   * returns p's contour for this child list (level 0 is p itself).
   */
  private Contour arrange(Placed p, List<Placed> kids) {
    List<Contour> cs = new ArrayList<>();
    for (Placed k : kids) {
      cs.add(arrange(k, k.kids));
    }
    double[] off = stackOffsets(cs);
    double min = Double.POSITIVE_INFINITY;
    double max = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < cs.size(); i++) {
      min = Math.min(min, off[i] + cs.get(i).lo());
      max = Math.max(max, off[i] + cs.get(i).hi());
    }
    double mid = cs.isEmpty() ? 0 : (min + max) / 2;
    Contour out = new Contour();
    double half = breadth(p) / 2;
    out.boxLo = -half - marginBefore(p);
    out.boxHi = half + marginAfter(p);
    out.size = depthSize(p);
    for (int i = 0; i < cs.size(); i++) {
      Placed k = kids.get(i);
      Contour c = cs.get(i);
      k.rel = off[i] - mid;
      out.descLo = Math.min(out.descLo, k.rel + c.lo());
      out.descHi = Math.max(out.descHi, k.rel + c.hi());
      out.reach = Math.max(out.reach, out.size + DEPTH_GAP + Math.max(c.size, c.reach));
    }
    return out;
  }

  /** The gap between a node and its children along the depth axis; and the slack that lets a stub clear a box. */
  private static final double DEPTH_GAP = 50;
  private static final double STUB = 10;

  /** Centres of consecutive siblings (first at 0) so no depth level overlaps an earlier sibling's boxes. */
  private static double[] stackOffsets(List<Contour> cs) {
    double[] off = new double[cs.size()];
    for (int i = 1; i < cs.size(); i++) {
      Contour s = cs.get(i);
      double need = Double.NEGATIVE_INFINITY;
      for (int j = 0; j < i; j++) {
        Contour q = cs.get(j);
        double oq = off[j];
        // boxes never overlap
        need = Math.max(need, oq + q.boxHi - s.boxLo);
        // an earlier box wider than this node's connector stub also clears this node's descendants
        if (s.hasDesc() && q.extent() > s.extent()) {
          need = Math.max(need, oq + q.boxHi - s.descLo);
        }
        // and the other way round: this box clears the earlier descendants
        if (q.hasDesc() && s.extent() > q.extent()) {
          need = Math.max(need, oq + q.descHi - s.boxLo);
        }
        // descendants clear each other once both reach beyond the wider node plus a stub
        if (q.hasDesc() && s.hasDesc() && Math.max(q.size, s.size) + STUB < Math.min(q.reach, s.reach)) {
          need = Math.max(need, oq + q.descHi - s.descLo);
        }
      }
      off[i] = need;
    }
    return off;
  }

  private double[] stack(List<Contour> cs) {
    return stackOffsets(cs);
  }

  private static Contour merge(Contour a, Contour b, Placed root) {
    Contour c = new Contour();
    c.boxLo = a.boxLo;
    c.boxHi = a.boxHi;
    c.size = a.size;
    c.descLo = Math.min(a.descLo, b.descLo);
    c.descHi = Math.max(a.descHi, b.descHi);
    c.reach = Math.max(a.reach, b.reach);
    return c;
  }

  private void centres(Placed p) {
    for (Placed k : p.kids) {
      k.centre = p.centre + k.rel;
      centres(k);
    }
  }

  private double depthSize(Placed p) {
    return vertical ? p.h : p.w;
  }

  private double depthBefore(Placed p) {
    return vertical ? p.look.margin()[0] : p.look.margin()[3];
  }

  private double depthAfter(Placed p) {
    return vertical ? p.look.margin()[2] : p.look.margin()[1];
  }

  /** Sets x and y of the subtree of a root (root depth position 0); returns the node count. */
  private int depthPositions(Placed root) {
    place(root, 0);
    return 1;
  }

  private void place(Placed p, double depthPos) {
    if (vertical) {
      p.y = depthPos;
      p.x = p.centre - p.w / 2;
    } else {
      p.x = depthPos;
      p.y = p.centre - p.h / 2;
    }
    double base = vertical ? 5 : 30;
    for (Placed k : p.kids) {
      double pos;
      if (k.node.side() == TreeNode.Side.RIGHT) {
        pos = depthPos + depthSize(p) + base + depthAfter(p) + depthBefore(k);
      } else {
        pos = depthPos - base - depthBefore(p) - depthAfter(k) - depthSize(k);
      }
      place(k, pos);
    }
  }

  private Result finish(TreeDiagram d, List<Placed> roots, int total) {
    List<Placed> all = new ArrayList<>();
    for (Placed r : roots) {
      collect(r, all);
    }
    double minX = Double.POSITIVE_INFINITY;
    double minY = Double.POSITIVE_INFINITY;
    for (Placed p : all) {
      minX = Math.min(minX, p.x);
      minY = Math.min(minY, vertical ? p.y : p.y - p.look.margin()[0]);
    }
    double m = style.canvasMargin();
    double dx = (vertical ? 2 * m : m) - minX;
    double dy = m - minY;
    double maxRight = 0;
    double maxBottom = 0;
    for (Placed p : all) {
      p.x += dx;
      p.y += dy;
      maxRight = Math.max(maxRight, p.x + p.w);
      maxBottom = Math.max(maxBottom, p.y + p.h + (vertical ? 0 : p.look.margin()[2]));
    }
    double nw;
    double nh;
    if (vertical) {
      nw = maxRight + 3 * m;
      nh = maxBottom + m;
    } else {
      nw = maxRight + (all.size() == roots.size() ? 60 + m : 10 + m);
      nh = maxBottom + m;
    }
    return new Result(roots, Math.ceil(nw), Math.ceil(nh), nw, nh);
  }

  private static void collect(Placed p, List<Placed> out) {
    out.add(p);
    for (Placed k : p.kids) {
      collect(k, out);
    }
  }
}
