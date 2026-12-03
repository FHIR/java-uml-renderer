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
package org.hl7.fhir.uml.activity;

import java.time.Duration;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Structured layout and drawing of a new-syntax activity diagram (spec sections 2 to 14, decision 0301). Every node
 * is first measured into a {@link Size} (extents left and right of its axis and a height), then placed top-down at
 * absolute coordinates: a flow is a stack of nodes on one axis with 20 px between them; branches, loops and forks
 * are tiles built from the sizes of their bodies. Shapes are drawn first and all connectors after them (the
 * oracle's order).
 */
final class ActivityLayout {

  /** Extents of a node: {@code l} and {@code r} left and right of its axis, {@code h} tall, {@code open} if flow leaves it. */
  record Size(double l, double r, double h, boolean open) {
  }

  /** Thrown when the layout budget is used up. */
  static final class Timeout extends RuntimeException {
    private static final long serialVersionUID = 1L;

    Timeout() {
      super("layout budget exceeded", null, false, false);
    }
  }

  /** The finished layout: elements in drawing order and the natural extent of the drawing. */
  record Result(List<Element> elements, double maxX, double maxY, double minX) {
  }

  /** One element of a flow after notes and arrows have been attached. */
  private static final class Item {
    final Node node;
    final List<Node.Note> notes = new ArrayList<>();
    Node.Arrow arrow;
    boolean absorbedStop;

    Item(Node node) {
      this.node = node;
    }
  }

  private static final double GAP = 20;
  private static final double HEX_MIN = 48;
  private static final Paint EDGE = Paint.of("#181818");

  private final ActStyle st;
  private final TextMeasurer m;
  private final long deadline;
  private final Map<Object, Size> sizes = new IdentityHashMap<>();
  private final Map<Object, List<Item>> flows = new IdentityHashMap<>();
  private final List<Element> shapes = new ArrayList<>();
  private final List<Element> edges = new ArrayList<>();
  private double maxX;
  private double maxY;
  private double minX = Double.MAX_VALUE;

  // resolved style
  private final ActStyle.Look actionLook;
  private final ActStyle.Look condLook;
  /** The text inside a decision hexagon: the activity font size when set, else defaultFontSize, else 11. */
  private final ActStyle.Look hexLook;
  private final ActStyle.Look noteLook;
  private final ActStyle.Look partLook;
  private final Paint actionFill;
  private final Paint actionLine;
  private final double actionLineW;
  private final Paint diaFill;
  private final Paint diaLine;
  private final Paint arrowPaint;
  private final double arrowW;
  private final Paint ring;
  private final Paint startPaint;
  private final Paint endPaint;
  private final Paint barPaint;
  private final Paint noteFill;
  private final Paint noteLine;
  private final Paint partFill;
  private final Paint partLine;
  private final double round;
  private final double minWidth;
  private final boolean hline;

  ActivityLayout(ActStyle style, TextMeasurer measurer, Duration budget) {
    this.st = style;
    this.m = measurer;
    this.deadline = System.nanoTime() + (budget == null ? Long.MAX_VALUE / 4 : budget.toNanos());
    actionLook = st.look("activity", 12);
    condLook = new ActStyle.Look(actionLook.font().withSize(
        st.userNumber("defaultfontsize", null, 11)),
        st.paint("defaultfontcolor", Paint.BLACK));
    hexLook = new ActStyle.Look(actionLook.font().withSize(
        st.userNumber("activityfontsize", "defaultfontsize", 11)),
        st.paint("activitydiamondfontcolor", actionLook.fill()));
    noteLook = st.look("note", 13);
    partLook = st.look("partition", 14);
    actionFill = st.userPaint("activitybackgroundcolor",
        st.userPaint("diagrambackgroundcolor", Paint.of("#F1F1F1")));
    actionLine = st.paint("activitybordercolor", Paint.of("#181818"));
    actionLineW = st.number("activityborderthickness", 0.5);
    diaFill = st.userPaint("activitydiamondbackgroundcolor", actionFill);
    diaLine = st.userPaint("activitydiamondbordercolor", actionLine);
    arrowPaint = st.userPaint("arrowcolor", st.userPaint("activityarrowcolor", EDGE));
    arrowW = st.number("arrowthickness", st.number("activityarrowthickness", 1));
    ring = st.plain() ? Paint.BLACK : Paint.of("#222");
    startPaint = st.userPaint("activitystartcolor",
        st.userPaint("diagrambackgroundcolor", st.plain() ? Paint.WHITE : Paint.of("#222")));
    // ActivityEndColor does not colour the stop symbol (decision 0321)
    endPaint = st.userPaint("diagrambackgroundcolor", st.plain() ? Paint.WHITE : Paint.of("#222"));
    barPaint = st.paint("activitybarcolor", Paint.of("#555"));
    noteFill = st.paint("notebackgroundcolor", Paint.of("#FEFFDD"));
    noteLine = st.paint("notebordercolor", Paint.of("#181818"));
    partFill = st.paint("partitionbackgroundcolor", Paint.NONE);
    partLine = st.paint("partitionbordercolor", Paint.BLACK);
    round = st.has("roundcorner") ? st.number("roundcorner", 12.5) / (st.number("roundcorner", 12.5) == 0 ? 1 : 1)
        : 12.5;
    minWidth = st.number("elementminimumwidth", 0);
    String ce = st.string("conditionendstyle");
    hline = ce != null && ce.strip().equalsIgnoreCase("hline");
  }

  // ------------------------------------------------------------------------------------------------- driver

  /** Lays the diagram out with the axis of the top flow at its natural place; offsetY shifts everything down. */
  Result layout(ActivityDiagram d, double offsetY) {
    List<Item> flow = flow(d.body());
    rootFirst = !flow.isEmpty() && flow.get(0).node instanceof Node.Partition ? flow.get(0).node : null;
    Size s = measureFlow(flow);
    if (hasLane(d.body())) {
      return layoutLanes(d, flow, offsetY);
    }
    double first = firstTop(flow);
    boolean thin = s.l() <= 11.0001 || leftNote(flow);
    double margin = thin ? 15 : 16;
    double ax = margin + s.l();
    emitFlow(flow, ax, first + offsetY, true);
    // the canvas covers what the root flow reserved, not only what was drawn
    maxX = Math.max(maxX, ax + s.r());
    maxY = Math.max(maxY, first + offsetY + s.h());
    List<Element> all = new ArrayList<>(shapes);
    all.addAll(edges);
    return new Result(all, maxX, maxY, minX);
  }


  // ------------------------------------------------------------------------------------------------- swimlanes

  private boolean laneMode;
  private int ctxLane;
  private final Map<Object, Integer> laneOf = new IdentityHashMap<>();
  private final List<String> laneNames = new ArrayList<>();
  private final List<String> laneColors = new ArrayList<>();
  private double[] laneAxis = new double[0];
  private int curLane = -1;

  /** Swimlanes are drawn only when the diagram names at least two different ones. */
  private static boolean hasLane(List<Node> nodes) {
    java.util.Set<String> names = new java.util.HashSet<>();
    collectLanes(nodes, names);
    return names.size() >= 2;
  }

  private static void collectLanes(List<Node> nodes, java.util.Set<String> names) {
    for (Node n : nodes) {
      if (n instanceof Node.Lane l) {
        names.add(l.name());
      }
      for (List<Node> sub : children(n)) {
        collectLanes(sub, names);
      }
    }
  }

  private static List<List<Node>> children(Node n) {
    List<List<Node>> out = new ArrayList<>();
    if (n instanceof Node.If x) {
      x.branches().forEach(b -> out.add(b.body()));
    } else if (n instanceof Node.While w) {
      out.add(w.body());
    } else if (n instanceof Node.Repeat r) {
      out.add(r.body());
    } else if (n instanceof Node.Switch sw) {
      sw.cases().forEach(c -> out.add(c.body()));
    } else if (n instanceof Node.Fork f) {
      out.addAll(f.branches());
    } else if (n instanceof Node.Partition p) {
      out.add(p.body());
    }
    return out;
  }

  private int laneIndex(Node n) {
    Integer i = laneOf.get(n);
    return i == null ? 0 : i;
  }

  private int lane(String name, String color) {
    int idx = laneNames.indexOf(name);
    if (idx < 0) {
      laneNames.add(name);
      laneColors.add(color);
      idx = laneNames.size() - 1;
    } else if (color != null) {
      laneColors.set(idx, color);
    }
    return idx;
  }

  private void assignLanes(List<Node> nodes) {
    for (Node n : nodes) {
      if (n instanceof Node.Lane l) {
        curLane = lane(l.name(), l.color());
        continue;
      }
      if (curLane < 0) {
        curLane = lane("", null);
      }
      laneOf.put(n, curLane);
      for (List<Node> sub : children(n)) {
        assignLanes(sub);
      }
    }
  }

  private void laneContent(List<Node> nodes, double[] w) {
    for (Node n : nodes) {
      if (n instanceof Node.Lane || n instanceof Node.Note || n instanceof Node.Arrow || n instanceof Node.Label
          || n instanceof Node.Goto || n instanceof Node.Break || n instanceof Node.Detach) {
        continue;
      }
      Size s = measureNode(new Item(n));
      int k = laneIndex(n);
      if (k < w.length) {
        w[k] = Math.max(w[k], s.l() + s.r());
      }
      for (List<Node> sub : children(n)) {
        laneContent(sub, w);
      }
    }
  }

  private Result layoutLanes(ActivityDiagram d, List<Item> flow, double offsetY) {
    laneMode = true;
    assignLanes(d.body());
    int n = laneNames.size();
    double[] content = new double[n];
    laneContent(d.body(), content);
    FontSpec tf = st.look("swimlanetitle", 18).font();
    Paint titleFill = st.paint("swimlanetitlefontcolor", Paint.BLACK);
    Paint titleBg = st.paint("swimlanetitlebackgroundcolor", null);
    List<TextLayout> titles = new ArrayList<>();
    double titleH = 0;
    double[] width = new double[n];
    for (int k = 0; k < n; k++) {
      TextLayout tl = block(laneNames.get(k), tf, Align.CENTER);
      titles.add(tl);
      titleH = Math.max(titleH, tl.height());
      width[k] = Math.max(tl.width() + 10, content[k] + 12);
    }
    double[] left = new double[n];
    laneAxis = new double[n];
    double x = 20;
    for (int k = 0; k < n; k++) {
      left[k] = x;
      laneAxis[k] = x + width[k] / 2 + 0.8;
      x += width[k];
    }
    double bandTop = 17.297 + offsetY;
    double top = bandTop + titleH + 5;
    ctxLane = flow.isEmpty() ? 0 : laneIndex(flow.get(0).node);
    emitFlow(flow, laneAxis[ctxLane], top, true);
    double bottom = Math.max(maxY, top);
    List<Element> pre = new ArrayList<>();
    for (int k = 0; k < n; k++) {
      Paint c = laneColors.get(k) == null ? null : ActStyle.fromSource(laneColors.get(k));
      if (c != null && !c.isNone()) {
        pre.add(Rect.of(left[k], bandTop, width[k], bottom - bandTop, c, Stroke.of(c, 1)));
      } else if (titleBg != null && !titleBg.isNone()) {
        pre.add(Rect.of(left[k], bandTop, width[k], titleH, titleBg, Stroke.of(titleBg, 1)));
      }
    }
    shapes.addAll(0, pre);
    Paint lineColor = st.paint("swimlanebordercolor", Paint.BLACK);
    double bw = st.number("swimlaneborderthickness", 1.5);
    for (int k = 0; k <= n; k++) {
      double lx = k < n ? left[k] : x;
      shapes.add(new Line(lx, bandTop, lx, bottom, Stroke.of(lineColor, bw)));
    }
    for (int k = 0; k < n; k++) {
      TextLayout tl = titles.get(k);
      shapes.addAll(TextDrawing.draw(tl, left[k] + (width[k] - tl.width()) / 2, bandTop, titleFill, m));
    }
    List<Element> all = new ArrayList<>(shapes);
    all.addAll(edges);
    return new Result(all, x + 7.8, bottom, 20);
  }

  private boolean leftNote(List<Item> flow) {
    for (Item it : flow) {
      for (Node.Note n : it.notes) {
        if (n.side().equals("left")) {
          return true;
        }
      }
    }
    return false;
  }

  private double firstTop(List<Item> flow) {
    if (!flow.isEmpty() && (flow.get(0).node instanceof Node.Start || flow.get(0).node instanceof Node.Stop
        || flow.get(0).node instanceof Node.Connector)) {
      return 15;
    }
    return 16;
  }

  private void tick() {
    if (System.nanoTime() > deadline) {
      throw new Timeout();
    }
  }

  // ------------------------------------------------------------------------------------------------- flows

  /** Attaches notes and arrows to items and drops nodes that draw nothing. */
  private List<Item> flow(List<Node> nodes) {
    List<Item> cached = flows.get(nodes);
    if (cached != null) {
      return cached;
    }
    List<Item> out = new ArrayList<>();
    Node.Arrow pending = null;
    for (Node n : nodes) {
      if (n instanceof Node.Arrow a) {
        pending = a;
        continue;
      }
      if (n instanceof Node.Note note) {
        if (!out.isEmpty()) {
          out.get(out.size() - 1).notes.add(note);
        }
        continue;
      }
      if (n instanceof Node.Label || n instanceof Node.Goto || n instanceof Node.Break || n instanceof Node.Lane) {
        continue;
      }
      if (n instanceof Node.Detach) {
        out.add(new Item(n));
        continue;
      }
      Item it = new Item(n);
      it.arrow = pending;
      pending = null;
      out.add(it);
    }
    // a loop followed by the last stop of its flow keeps the stop in its exit lane
    for (int i = 0; i + 2 == out.size() || i + 1 < out.size() && false; i++) {
      break;
    }
    if (out.size() >= 2 && out.get(out.size() - 1).node instanceof Node.Stop
        && out.get(out.size() - 2).node instanceof Node.While w && out.get(out.size() - 2).arrow == null
        && out.get(out.size() - 1).arrow == null) {
      out.get(out.size() - 2).absorbedStop = true;
    }
    if (pending != null && !out.isEmpty()) {
      // a trailing arrow with nothing after it is ignored
      pending = null;
    }
    flows.put(nodes, out);
    return out;
  }

  private Size measureFlow(List<Item> items) {
    Size cached = sizes.get(items);
    if (cached != null) {
      return cached;
    }
    double l = 0;
    double r = 0;
    double h = 0;
    boolean open = true;
    boolean any = false;
    boolean prevOpen = true;
    for (int i = 0; i < items.size(); i++) {
      tick();
      Item it = items.get(i);
      if (it.absorbedStop && i + 1 < items.size()) {
        // measured together with the loop
      }
      if (it.node instanceof Node.Detach) {
        open = false;
        prevOpen = false;
        continue;
      }
      if (it.node instanceof Node.Stop && i > 0 && items.get(i - 1).absorbedStop) {
        open = false;
        continue;
      }
      Size s = measureItem(it);
      double gap = any ? gapBefore(items, i, it) : 0;
      Notes nt = notesOf(it);
      h += gap + s.h();
      l = Math.max(l, Math.max(s.l(), nt.left));
      r = Math.max(r, Math.max(s.r(), nt.right));
      open = s.open();
      prevOpen = open;
      any = true;
    }
    if (!any && items.stream().noneMatch(x -> x.node instanceof Node.Detach)) {
      open = true;
    }
    Size z = new Size(l, r, h, open && prevOpen);
    sizes.put(items, z);
    return z;
  }

  /** Vertical space between the previous item's bottom and this item's top. */
  private double gapBefore(List<Item> items, int i, Item it) {
    double gap = GAP;
    Item prev = null;
    for (int k = i - 1; k >= 0; k--) {
      if (!(items.get(k).node instanceof Node.Detach)) {
        prev = items.get(k);
        break;
      }
    }
    if (it.arrow != null && it.arrow.label() != null && !it.arrow.style().hidden()) {
      TextLayout tl = label(it.arrow.label());
      gap = tl.height() + 28.315;
    }
    if (it.node instanceof Node.Partition) {
      gap = 10;
    }
    if (prev != null) {
      Notes pn = notesOf(prev);
      Size ps = measureItem(prev);
      if (pn.height > ps.h()) {
        gap += (pn.height - ps.h()) / 2;
      }
    }
    Notes tn = notesOf(it);
    Size ts = measureItem(it);
    if (tn.height > ts.h() && false) {
      gap += (tn.height - ts.h()) / 2;
    }
    return gap;
  }

  private double emitFlow(List<Item> items, double ax, double y0, boolean root) {
    double y = y0;
    Item prev = null;
    double prevBottom = y0;
    double prevAx = ax;
    double edgeFrom = y0;
    boolean prevOpen = false;
    boolean any = false;
    for (int i = 0; i < items.size(); i++) {
      tick();
      Item it = items.get(i);
      if (it.node instanceof Node.Detach) {
        prevOpen = false;
        continue;
      }
      if (it.node instanceof Node.Stop && i > 0 && items.get(i - 1).absorbedStop) {
        continue;
      }
      Size s = measureItem(it);
      double iax = ax;
      if (laneMode) {
        iax = ax + laneAxis[laneIndex(it.node)] - laneAxis[ctxLane];
      }
      if (any) {
        double gap = gapBefore(items, i, it);
        y = prevBottom + gap;
        if (prevOpen) {
          Node.EdgeStyle es = it.arrow == null ? Node.EdgeStyle.PLAIN : it.arrow.style();
          double top = it.node instanceof Node.Partition ? y + partitionEntry(it) : y;
          boolean emptyPart = it.node instanceof Node.Partition ep && flow(ep.body()).isEmpty();
          if (!es.hidden() && !emptyPart) {
            if (Math.abs(iax - prevAx) > 0.01) {
              edgeLine(prevAx, edgeFrom, prevAx, edgeFrom + 5, es);
              edgeLine(prevAx, edgeFrom + 5, iax, edgeFrom + 5, es);
              edgeDown(iax, edgeFrom + 5, top, es);
            } else {
              edgeDown(iax, edgeFrom, top, es);
            }
            if (it.arrow != null && it.arrow.label() != null) {
              label(it.arrow.label(), iax + 4, edgeFrom + 10.818, es);
            }
          }
        }
      }
      int savedLane = ctxLane;
      if (laneMode) {
        ctxLane = laneIndex(it.node);
      }
      emitItem(it, iax, y, s);
      ctxLane = savedLane;
      prevAx = iax;
      if (!(it.node instanceof Node.Partition ep2 && flow(ep2.body()).isEmpty() && any && prevOpen)) {
        edgeFrom = y + s.h();
      }
      prevBottom = y + s.h();
      prevOpen = s.open();
      prev = it;
      any = true;
    }
    return prevBottom;
  }

  private double partitionEntry(Item it) {
    return 36.488;
  }

  // ------------------------------------------------------------------------------------------------- items

  private Size measureItem(Item it) {
    Size c = sizes.get(it);
    if (c != null) {
      return c;
    }
    Size s = measureNode(it);
    sizes.put(it, s);
    return s;
  }

  private Size measureNode(Item it) {
    Node n = it.node;
    if (n instanceof Node.Start) {
      return new Size(10, 10, 20, true);
    }
    if (n instanceof Node.Stop) {
      return new Size(11, 11, 22, false);
    }
    if (n instanceof Node.Connector) {
      return new Size(10, 10, 20, true);
    }
    if (n instanceof Node.Action a) {
      Box b = actionBox(a);
      return new Size(b.w / 2, b.w / 2, b.h, true);
    }
    if (n instanceof Node.If x) {
      return measureIf(it, x);
    }
    if (n instanceof Node.While w) {
      return measureWhile(it, w);
    }
    if (n instanceof Node.Repeat r) {
      return measureRepeat(r);
    }
    if (n instanceof Node.Fork f) {
      return measureFork(f);
    }
    if (n instanceof Node.Switch sw) {
      return measureSwitch(sw);
    }
    if (n instanceof Node.Partition p) {
      return measurePartition(p);
    }
    return new Size(0, 0, 0, true);
  }

  private void emitItem(Item it, double ax, double y, Size s) {
    Node n = it.node;
    if (n instanceof Node.Start) {
      shapes.add(new Ellipse(ax, y + 10, 10, 10, startPaint, Stroke.of(ring, 1)));
      bound(ax - 10, y, ax + 10, y + 20);
    } else if (n instanceof Node.Stop) {
      emitStop(ax, y);
    } else if (n instanceof Node.Connector c) {
      shapes.add(new Ellipse(ax, y + 10, 10, 10, actionFill, Stroke.of(actionLine, 0.5)));
      // the oracle draws the letter as a vector outline, not as text; a filled box of its size stands in
      TextLayout tl = block(c.name(), actionLook.font(), Align.LEFT);
      double gx = ax - tl.width() / 2;
      double gy = y + 10 - tl.height() / 4;
      shapes.add(new PathShape(new PathData().moveTo(gx, gy - 4).lineTo(gx + tl.width(), gy - 4)
          .lineTo(gx + tl.width(), gy + 4).lineTo(gx, gy + 4).close(), Paint.BLACK, Stroke.of(Paint.NONE, 0)));
      bound(ax - 10, y, ax + 10, y + 20);
    } else if (n instanceof Node.Action a) {
      emitAction(a, ax, y);
    } else if (n instanceof Node.If x) {
      emitIf(it, x, ax, y);
    } else if (n instanceof Node.While w) {
      emitWhile(it, w, ax, y);
    } else if (n instanceof Node.Repeat r) {
      emitRepeat(r, ax, y);
    } else if (n instanceof Node.Fork f) {
      emitFork(f, ax, y);
    } else if (n instanceof Node.Switch sw) {
      emitSwitch(sw, ax, y);
    } else if (n instanceof Node.Partition p) {
      emitPartition(p, ax, y);
    }
    emitNotes(it, ax, y, s);
  }

  private void emitStop(double ax, double y) {
    shapes.add(new Ellipse(ax, y + 11, 11, 11, Paint.NONE, Stroke.of(ring, 1)));
    shapes.add(new Ellipse(ax, y + 11, 6, 6, endPaint, Stroke.of(ring, 1)));
    bound(ax - 11, y, ax + 11, y + 22);
  }

  // ------------------------------------------------------------------------------------------------- text

  private TextLayout block(String raw, FontSpec font, Align align) {
    return TextBlockLayout.layout(CreoleParser.parse(raw == null ? "" : raw), m, LayoutOptions.of(font, align));
  }

  private TextLayout label(String raw) {
    return TextBlockLayout.layout(CreoleParser.parseLabel(raw == null ? "" : raw), m,
        LayoutOptions.of(condLook.font(), Align.LEFT));
  }

  private void label(String raw, double x, double y, Node.EdgeStyle es) {
    TextLayout tl = label(raw);
    shapes.addAll(TextDrawing.draw(tl, x, y, condLook.fill(), m));
    bound(x, y, x + tl.width(), y + tl.height());
  }

  // ------------------------------------------------------------------------------------------------- actions

  /** The box of an action: its text and the shape it is drawn as. */
  private final class Box {
    final TextLayout text;
    final double w;
    final double h;
    final String shape;

    Box(TextLayout text, double w, double h, String shape) {
      this.text = text;
      this.w = w;
      this.h = h;
      this.shape = shape;
    }
  }

  private final Map<Object, Box> boxes = new IdentityHashMap<>();

  private Box actionBox(Node.Action a) {
    Box b = boxes.get(a);
    if (b != null) {
      return b;
    }
    FontSpec font = actionLook.font();
    TextLayout tl = block(a.text(), font, Align.LEFT);
    String shape = shapeOf(a.stereotype());
    double w = tl.width() + 20;
    switch (shape) {
      case "input", "output", "continuous" -> w = tl.width() + 30;
      default -> {
      }
    }
    w = Math.max(w, minWidth);
    double h = tl.height() + 20;
    b = new Box(tl, w, h, shape);
    boxes.put(a, b);
    return b;
  }

  private static String shapeOf(String stereotype) {
    if (stereotype == null) {
      return "plain";
    }
    String s = stereotype.strip().toLowerCase(Locale.ROOT);
    switch (s) {
      case "input", "output", "procedure", "load", "save", "continuous", "task" -> {
        return s;
      }
      default -> {
        return "plain";
      }
    }
  }

  private void emitAction(Node.Action a, double ax, double y) {
    Box b = actionBox(a);
    double x = ax - b.w / 2;
    String ss = a.stereotype();
    Paint fill = st.classPaint("activitybackgroundcolor", ss, actionFill);
    Paint line = st.classPaint("activitybordercolor", ss, actionLine);
    Paint text = st.classPaint("activityfontcolor", ss, actionLook.fill());
    if (ss != null && ss.strip().startsWith("#")) {
      String[] parts = ss.strip().split(";");
      Paint f = ActStyle.fromSource(parts[0].strip());
      if (f != null) {
        fill = f;
      }
      for (int i = 1; i < parts.length; i++) {
        String p = parts[i].strip();
        String lp = p.toLowerCase(Locale.ROOT);
        if (lp.startsWith("line:")) {
          Paint c = ActStyle.fromSource(p.substring(5));
          if (c != null) {
            line = c;
          }
        } else if (lp.startsWith("text:")) {
          Paint c = ActStyle.fromSource(p.substring(5));
          if (c != null) {
            text = c;
          }
        }
      }
    }
    Stroke stroke = Stroke.of(line, actionLineW);
    double h = b.h;
    double t = b.text.width();
    switch (b.shape) {
      case "procedure", "task" -> shapes.add(Rect.of(x, y, b.w, h, fill, stroke));
      case "input" -> shapes.add(new Polygon(List.of(new Point(x, y), new Point(x + t + 30, y),
          new Point(x + t + 20, y + h / 2), new Point(x + t + 30, y + h), new Point(x, y + h)), fill, stroke));
      case "output" -> shapes.add(new Polygon(List.of(new Point(x, y), new Point(x + t + 20, y),
          new Point(x + t + 30, y + h / 2), new Point(x + t + 20, y + h), new Point(x, y + h)), fill, stroke));
      case "load" -> shapes.add(new Polygon(List.of(new Point(x, y), new Point(x + t + 10, y),
          new Point(x + t + 20, y + h), new Point(x + 10, y + h)), fill, stroke));
      case "save" -> shapes.add(new Polygon(List.of(new Point(x + 10, y), new Point(x + t + 20, y),
          new Point(x + t + 10, y + h), new Point(x, y + h)), fill, stroke));
      case "continuous" -> {
        shapes.add(Rect.of(x, y, b.w, h, fill, Stroke.of(Paint.NONE, 0)));
        shapes.add(new PathShape(new PathData().moveTo(x, y).lineTo(x - 5, y + h / 2).lineTo(x, y + h)
            .moveTo(x + t + 20, y).lineTo(x + t + 25, y + h / 2).lineTo(x + t + 20, y + h), Paint.NONE, stroke));
      }
      default -> shapes.add(Rect.rounded(x, y, b.w, h, round, round, fill, stroke));
    }
    shapes.addAll(TextDrawing.draw(b.text, x + 10, y + 10, text, m));
    bound(x, y, x + b.w, y + h);
  }

  // ------------------------------------------------------------------------------------------------- notes

  private static final class Notes {
    double left;
    double right;
    double height;
  }

  private final Map<Object, Notes> noteSizes = new IdentityHashMap<>();

  private Notes notesOf(Item it) {
    Notes c = noteSizes.get(it);
    if (c != null) {
      return c;
    }
    Notes n = new Notes();
    if (!it.notes.isEmpty() && (it.node instanceof Node.Action || it.node instanceof Node.Start
        || it.node instanceof Node.Stop || it.node instanceof Node.Connector)) {
      Size own = it.node instanceof Node.Action a ? new Size(actionBox(a).w / 2, actionBox(a).w / 2, actionBox(a).h, true)
          : it.node instanceof Node.Stop ? new Size(11, 11, 22, false) : new Size(10, 10, 20, true);
      for (Node.Note note : it.notes) {
        TextLayout tl = block(note.text(), noteLook.font(), Align.LEFT);
        double w = tl.width() + 21;
        double h = tl.height() + 10;
        double off = note.floating() ? 10 : 20;
        if (note.side().equals("left")) {
          n.left = Math.max(n.left, own.l() + off + w);
        } else {
          n.right = Math.max(n.right, own.r() + off + w);
        }
        n.height = Math.max(n.height, h);
      }
    }
    noteSizes.put(it, n);
    return n;
  }

  private void emitNotes(Item it, double ax, double y, Size s) {
    if (it.notes.isEmpty()) {
      return;
    }
    if (!(it.node instanceof Node.Action || it.node instanceof Node.Start || it.node instanceof Node.Stop
        || it.node instanceof Node.Connector)) {
      return;
    }
    double hl = it.node instanceof Node.Action a ? actionBox(a).w / 2 : it.node instanceof Node.Stop ? 11 : 10;
    double cy = y + s.h() / 2;
    double rightUsed = 0;
    double leftUsed = 0;
    for (Node.Note note : it.notes) {
      TextLayout tl = block(note.text(), noteLook.font(), Align.LEFT);
      double w = tl.width() + 21;
      double h = tl.height() + 10;
      double off = note.floating() ? 10 : 20;
      boolean left = note.side().equals("left");
      double x = left ? ax - hl - leftUsed - off - w : ax + hl + rightUsed + off;
      double top = cy - h / 2;
      Paint fill = noteFill;
      if (note.color() != null) {
        Paint p = ActStyle.fromSource(note.color());
        if (p != null) {
          fill = p;
        }
      }
      Stroke stroke = Stroke.of(noteLine, 0.5);
      PathData p = new PathData();
      double bottom = top + h;
      if (!left) {
        p.moveTo(x, top);
        if (note.floating()) {
          p.lineTo(x, bottom).lineTo(x + w, bottom);
        } else {
          p.lineTo(x, cy - 4).lineTo(x - 20, cy).lineTo(x, cy + 4).lineTo(x, bottom).arcTo(0, 0, 0, false, false, x, bottom)
              .lineTo(x + w, bottom).arcTo(0, 0, 0, false, false, x + w, bottom);
        }
        p.lineTo(x + w, top + 10).lineTo(x + w - 10, top).lineTo(x, top);
      } else {
        p.moveTo(x, top).lineTo(x, bottom).lineTo(x + w, bottom);
        if (!note.floating()) {
          double up = Math.max(cy - 4, top + 10);
          p.lineTo(x + w, up + 8).lineTo(x + w + 20, cy).lineTo(x + w, up);
        }
        p.lineTo(x + w, top + 10).lineTo(x + w - 10, top).lineTo(x, top);
      }
      shapes.add(new PathShape(p, fill, stroke));
      shapes.add(new PathShape(new PathData().moveTo(x + w - 10, top).lineTo(x + w - 10, top + 10)
          .lineTo(x + w, top + 10).lineTo(x + w - 10, top), fill, stroke));
      shapes.addAll(TextDrawing.draw(tl, x + 6, top + 5, noteLook.fill(), m));
      bound(x, top, x + w, bottom);
      if (left) {
        leftUsed += w + 10;
      } else {
        rightUsed += w + 10;
      }
    }
  }

  // ------------------------------------------------------------------------------------------------- if

  /** A condition hexagon: its text and size. */
  private final class Hex {
    final TextLayout text;
    final double w;
    final double h;

    Hex(String cond) {
      this(cond, HEX_MIN);
    }

    Hex(String cond, double minW) {
      this.text = cond == null || cond.isEmpty() ? new TextLayout(0, 0, List.of(), List.of(), List.of())
          : TextBlockLayout.layout(CreoleParser.parseLabel(cond), m, LayoutOptions.of(hexLook.font(), Align.LEFT));
      this.w = text.width() == 0 ? 30 : Math.max(text.width() + 24, minW);
      this.h = Math.max(24, text.height());
    }
  }

  private final Map<Object, Hex> hexes = new IdentityHashMap<>();

  private Hex hex(Object key, String cond) {
    return hexes.computeIfAbsent(key, k -> new Hex(cond));
  }

  private void emitHex(Hex hx, double x, double y) {
    Stroke s = Stroke.of(diaLine, 0.5).mitred();
    double w = hx.w - 24;
    double h = hx.h;
    shapes.add(new Polygon(List.of(new Point(x + 12, y), new Point(x + 12 + w, y), new Point(x + 24 + w, y + h / 2),
        new Point(x + 12 + w, y + h), new Point(x + 12, y + h), new Point(x, y + h / 2), new Point(x + 12, y)),
        diaFill, s));
    double tx = x + 12 + (w - hx.text.width()) / 2;
    shapes.addAll(TextDrawing.draw(hx.text, tx, y + (h - hx.text.height()) / 2, hexLook.fill(), m));
    bound(x, y, x + hx.w, y + h);
  }

  private void emitDiamond(double cx, double cy) {
    Stroke s = Stroke.of(diaLine, 0.5).mitred();
    shapes.add(new Polygon(List.of(new Point(cx, cy - 12), new Point(cx + 12, cy), new Point(cx, cy + 12),
        new Point(cx - 12, cy), new Point(cx, cy - 12)), diaFill, s));
    bound(cx - 12, cy - 12, cx + 12, cy + 12);
  }

  private void branchLabel(String label, double x, double baseline, boolean rightAlignedEnd) {
    if (label == null || label.isEmpty()) {
      return;
    }
    TextLayout tl = label(label);
    double top = baseline - m.ascent(condLook.font());
    double x0 = rightAlignedEnd ? x - tl.width() : x;
    shapes.addAll(TextDrawing.draw(tl, x0, top, condLook.fill(), m));
    bound(x0, top, x0 + tl.width(), top + tl.height());
  }

  private Size measureIf(Item it, Node.If n) {
    Hex hx = hex(n, n.branches().get(0).condition());
    List<Node.Branch> bs = n.branches();
    double hh = hx.h;
    if (bs.size() == 2 && n.hasElse()) {
      Size b1 = measureFlow(flow(bs.get(0).body()));
      Size b2 = measureFlow(flow(bs.get(1).body()));
      double s = Math.max(hx.w + 20, b1.r() + b2.l() + 20);
      double lw = bs.get(0).label() == null ? 0 : label(bs.get(0).label()).width();
      double rw = bs.get(1).label() == null ? 0 : label(bs.get(1).label()).width();
      double l = Math.max(Math.max(hx.w / 2 + lw, hx.w / 2), s / 2 + b1.l());
      double r = Math.max(Math.max(hx.w / 2 + rw, hx.w / 2), s / 2 + b2.r());
      boolean any = b1.open() || b2.open();
      double h = hh + 10 + Math.max(b1.h(), b2.h());
      if (any) {
        h += hline ? 12 : 30;
      }
      return new Size(l, r, h, any);
    }
    if (bs.size() == 1) {
      Size b = measureFlow(flow(bs.get(0).body()));
      double firstGap = bs.get(0).label() != null ? 24.478 : GAP;
      double l = Math.max(hx.w / 2 + 9, b.l());
      double r = Math.max(hx.w / 2 + 12 + 15, b.r());
      double h = hh + firstGap + b.h();
      h += hline ? 12 : GAP + 24;
      if (hline) {
        h = hh + firstGap + b.h() + 12;
      }
      return new Size(l, r, h, true);
    }
    // elseif chain: hexagons side by side, bodies below, optional else lane at the right
    return measureChain(n, hx);
  }

  /** Lane axes of an if/elseif chain relative to the first hexagon's axis, and the sizes. */
  private final class Chain {
    final List<Hex> hexes = new ArrayList<>();
    final List<Size> bodies = new ArrayList<>();
    final List<Double> axes = new ArrayList<>();
    Size elseBody;
    double elseAxis;
    double left;
    double right;
    double height;
    double top;
    double bodyBottom;
    boolean open = true;
  }

  private final Map<Object, Chain> chains = new IdentityHashMap<>();

  private Chain chain(Node.If n) {
    Chain c = chains.get(n);
    if (c != null) {
      return c;
    }
    c = new Chain();
    List<Node.Branch> bs = n.branches();
    int conds = n.hasElse() ? bs.size() - 1 : bs.size();
    double axis = 0;
    double lb = Double.MAX_VALUE;
    double rb = -Double.MAX_VALUE;
    double bodyBottom = 0;
    double hexH = 0;
    for (int i = 0; i < conds; i++) {
      Hex hx = new Hex(bs.get(i).condition(), HEX_MIN);
      Size b = measureFlow(flow(bs.get(i).body()));
      if (i > 0) {
        double prevRight = axis + c.hexes.get(i - 1).w / 2;
        double a = prevRight + 20 + hx.w / 2;
        double prevBodyRight = axis + c.bodies.get(i - 1).r();
        a = Math.max(a, prevBodyRight + 20 + b.l());
        axis = a;
      }
      c.hexes.add(hx);
      c.bodies.add(b);
      c.axes.add(axis);
      hexH = Math.max(hexH, hx.h);
      lb = Math.min(lb, axis - Math.max(hx.w / 2 + 9, b.l()));
      rb = Math.max(rb, axis + Math.max(hx.w / 2, b.r()));
    }
    double firstTop = hexH + 32.955;
    double maxBottom = 0;
    for (int i = 0; i < conds; i++) {
      maxBottom = Math.max(maxBottom, firstTop + c.bodies.get(i).h());
    }
    if (n.hasElse()) {
      Size e = measureFlow(flow(bs.get(bs.size() - 1).body()));
      c.elseBody = e;
      double lastTip = axis + c.hexes.get(conds - 1).w / 2;
      c.elseAxis = lastTip + 25.143 + e.l();
      rb = Math.max(rb, c.elseAxis + e.r());
      maxBottom = Math.max(maxBottom, hexH + 29.478 + e.h());
    } else {
      rb = Math.max(rb, axis + c.hexes.get(conds - 1).w / 2 + 12 + 15);
    }
    rb += n.hasElse() ? 15 : 0;
    c.left = lb;
    c.right = rb;
    c.top = hexH;
    c.bodyBottom = maxBottom;
    c.height = maxBottom + GAP;
    chains.put(n, c);
    return c;
  }

  private Size measureChain(Node.If n, Hex first) {
    Chain c = chain(n);
    double half = (c.right - c.left) / 2;
    return new Size(half, half, c.height, true);
  }

  private void emitIf(Item it, Node.If n, double ax, double y) {
    Hex hx = hex(n, n.branches().get(0).condition());
    List<Node.Branch> bs = n.branches();
    double hh = hx.h;
    double hl = ax - hx.w / 2;
    double mid = y + hh / 2;
    if (bs.size() == 2 && n.hasElse()) {
      List<Item> f1 = flow(bs.get(0).body());
      List<Item> f2 = flow(bs.get(1).body());
      Size b1 = measureFlow(f1);
      Size b2 = measureFlow(f2);
      double s = Math.max(hx.w + 20, b1.r() + b2.l() + 20);
      double c1 = ax - s / 2;
      double c2 = ax + s / 2;
      emitHex(hx, hl, y);
      double top = y + hh + 10;
      branchLabel(bs.get(0).label(), hl, y + hh / 2 - 2.32, true);
      branchLabel(bs.get(1).label(), hl + hx.w, y + hh / 2 - 2.32, false);
      emitFlow(f1, c1, top, false);
      emitFlow(f2, c2, top, false);
      Node.EdgeStyle e1 = firstEdge(f1);
      Node.EdgeStyle e2 = firstEdge(f2);
      edgeElbowH(hl, mid, c1, top, e1, true);
      edgeElbowH(hl + hx.w, mid, c2, top, e2, true);
      double bottom1 = top + b1.h();
      double bottom2 = top + b2.h();
      double jt = Math.max(bottom1, bottom2) + 6;
      boolean any = b1.open() || b2.open();
      if (any && !hline) {
        double jc = jt + 12;
        emitDiamond(ax, jc);
        if (b1.open()) {
          edgeElbowJoin(c1, bottom1, jc, ax - 12);
        }
        if (b2.open()) {
          edgeElbowJoin(c2, bottom2, jc, ax + 12);
        }
      } else if (any) {
        double jc = Math.max(bottom1, bottom2) + 6;
        if (b1.open()) {
          edgeDown(c1, bottom1, jc, Node.EdgeStyle.PLAIN);
        }
        if (b2.open()) {
          edgeDown(c2, bottom2, jc, Node.EdgeStyle.PLAIN);
        }
        edgeLine(c1, jc, c2, jc, Node.EdgeStyle.PLAIN);
      }
      return;
    }
    if (bs.size() == 1) {
      List<Item> f = flow(bs.get(0).body());
      Size b = measureFlow(f);
      double firstGap = bs.get(0).label() != null ? 24.478 : GAP;
      emitHex(hx, hl, y);
      double top = y + hh + firstGap;
      Node.EdgeStyle es = firstEdge(f);
      if (!es.hidden() && !f.isEmpty()) {
        edgeDown(ax, y + hh, top, es);
      }
      if (bs.get(0).label() != null) {
        branchLabel(bs.get(0).label(), ax + 4, y + hh + 10.635, false);
      }
      emitFlow(f, ax, top, false);
      double bottom = top + b.h();
      double xe = hl + hx.w + 12;
      if (hline) {
        double jc = bottom + 12;
        if (b.open()) {
          edgeDown(ax, bottom, jc, Node.EdgeStyle.PLAIN);
        }
        edgeLine(hl + hx.w, mid, xe, mid, Node.EdgeStyle.PLAIN);
        edgeLine(xe, mid, xe, jc, Node.EdgeStyle.PLAIN);
        edgeLine(xe, jc, ax, jc, Node.EdgeStyle.PLAIN);
        return;
      }
      double jt = bottom + GAP;
      double jc = jt + 12;
      emitDiamond(ax, jc);
      if (b.open()) {
        edgeDown(ax, bottom, jt, Node.EdgeStyle.PLAIN);
      }
      edgeLine(hl + hx.w, mid, xe, mid, Node.EdgeStyle.PLAIN);
      edgeLine(xe, mid, xe, jc, Node.EdgeStyle.PLAIN);
      edgeHoriz(xe, jc, ax + 12);
      return;
    }
    emitChain(n, ax, y);
  }

  private Node.EdgeStyle firstEdge(List<Item> f) {
    if (!f.isEmpty() && f.get(0).arrow != null) {
      return f.get(0).arrow.style();
    }
    return Node.EdgeStyle.PLAIN;
  }

  private void emitChain(Node.If n, double ax, double y) {
    Chain c = chain(n);
    List<Node.Branch> bs = n.branches();
    int conds = c.hexes.size();
    double base = ax - (c.right - c.left) / 2 - c.left; // x of the chain's own origin (first hexagon axis at base)
    double top = y + c.top;
    double firstTop = top + 32.955;
    double joinY = y + c.bodyBottom + GAP - GAP + 20;
    double endY = 0;
    // entry elbow from the tile's axis to the first hexagon
    double a0 = base + c.axes.get(0);
    if (Math.abs(a0 - ax) > 0.01) {
      edgeLine(ax, y - GAP, ax, y - GAP + 5, Node.EdgeStyle.PLAIN);
      edgeLine(ax, y - GAP + 5, a0, y - GAP + 5, Node.EdgeStyle.PLAIN);
      edgeDown(a0, y - GAP + 5, y, Node.EdgeStyle.PLAIN);
    }
    double lowest = 0;
    for (int i = 0; i < conds; i++) {
      Hex hx = c.hexes.get(i);
      double a = base + c.axes.get(i);
      emitHex(hx, a - hx.w / 2, y);
      Node.Branch b = bs.get(i);
      branchLabel(b.label(), a + 4, y + hx.h + 10.635, false);
      List<Item> f = flow(b.body());
      Size sz = c.bodies.get(i);
      edgeDown(a, y + hx.h, firstTop, firstEdge(f));
      emitFlow(f, a, firstTop, false);
      double bottom = firstTop + sz.h();
      lowest = Math.max(lowest, bottom);
      if (i > 0) {
        double pa = base + c.axes.get(i - 1);
        edgeHoriz(pa + c.hexes.get(i - 1).w / 2, y + hx.h / 2, a - hx.w / 2);
      }
    }
    double lastA = base + c.axes.get(conds - 1);
    Hex lastHex = c.hexes.get(conds - 1);
    double tip = lastA + lastHex.w / 2;
    double midY = y + lastHex.h / 2;
    List<Double> bottoms = new ArrayList<>();
    for (int i = 0; i < conds; i++) {
      bottoms.add(firstTop + c.bodies.get(i).h());
    }
    double elseAxis = 0;
    double elseTop = y + c.top + 29.478;
    if (n.hasElse()) {
      Node.Branch eb = bs.get(bs.size() - 1);
      elseAxis = base + c.elseAxis;
      branchLabel(eb.label(), tip, y + lastHex.h / 2 - 2.32, false);
      edgeLine(tip, midY, elseAxis, midY, Node.EdgeStyle.PLAIN);
      List<Item> f = flow(eb.body());
      edgeDown(elseAxis, midY, elseTop, firstEdge(f));
      emitFlow(f, elseAxis, elseTop, false);
      bottoms.add(elseTop + c.elseBody.h());
    }
    double jy = 0;
    for (double b : bottoms) {
      jy = Math.max(jy, b);
    }
    jy += GAP;
    double first = base + c.axes.get(0);
    double last = n.hasElse() ? elseAxis : lastA;
    for (int i = 0; i < conds; i++) {
      if (c.bodies.get(i).open()) {
        edgeDown(base + c.axes.get(i), firstTop + c.bodies.get(i).h(), jy, Node.EdgeStyle.PLAIN);
      }
    }
    if (n.hasElse()) {
      edgeDown(elseAxis, elseTop + c.elseBody.h(), jy, Node.EdgeStyle.PLAIN);
    } else {
      double xe = tip + 12;
      edgeLine(tip, midY, xe, midY, Node.EdgeStyle.PLAIN);
      edgeDown(xe, midY, jy, Node.EdgeStyle.PLAIN);
      last = xe;
    }
    edgeLine(first, jy, last, jy, Node.EdgeStyle.PLAIN);
    if (Math.abs(ax - first) > 0.01 || true) {
      edgeDown(ax, jy, jy + GAP, Node.EdgeStyle.PLAIN);
    }
  }

  // ------------------------------------------------------------------------------------------------- while

  private Size measureWhile(Item it, Node.While n) {
    Hex hx = hex(n, n.condition());
    Size b = measureFlow(flow(n.body()));
    double firstGap = n.label() != null ? 36.955 : GAP;
    double l = hx.w / 2 + 24;
    double r = Math.max(b.r(), hx.w / 2 + 12 + 15);
    double h;
    if (it.absorbedStop) {
      h = hx.h + firstGap + b.h() + 22;
      return new Size(l, r, h, false);
    }
    h = hx.h + firstGap + b.h() + 22;
    if (!n.backward().isEmpty()) {
      r = Math.max(r, hx.w / 2 + 24 + 50);
    }
    return new Size(l + 1, r, h, true);
  }

  private void emitWhile(Item it, Node.While n, double ax, double y) {
    Hex hx = hex(n, n.condition());
    List<Item> f = flow(n.body());
    Size b = measureFlow(f);
    double firstGap = n.label() != null ? 36.955 : GAP;
    double hl = ax - hx.w / 2;
    double mid = y + hx.h / 2;
    emitHex(hx, hl, y);
    double top = y + hx.h + firstGap;
    if (n.label() != null) {
      branchLabel(n.label(), ax + 4, y + hx.h + 10.635, false);
    }
    edgeDown(ax, y + hx.h, top, firstEdge(f));
    emitFlow(f, ax, top, false);
    double bottom = top + b.h();
    double yb = bottom + 10;
    double xb = hl + hx.w + 12;
    if (b.open()) {
      edgeLine(ax, bottom, ax, yb, Node.EdgeStyle.PLAIN);
      edgeLine(ax, yb, xb, yb, Node.EdgeStyle.PLAIN);
      edgeLine(xb, mid, xb, yb, Node.EdgeStyle.PLAIN);
      edgeLine(xb, mid, hl + hx.w, mid, Node.EdgeStyle.PLAIN);
      head(hl + hx.w, mid, -1, 0);
    }
    if (!n.backward().isEmpty() && n.backward().get(0) instanceof Node.Action a) {
      Box bb = actionBox(a);
      emitAction(a, xb + 10 + bb.w / 2, top);
    }
    if (n.exitLabel() != null) {
      branchLabel(n.exitLabel(), hl, y + hx.h / 2 - 2.32, true);
    }
    if (it.absorbedStop) {
      double ex = 29;
      double ringTop = y + hx.h + (n.label() != null ? 24 : 20);
      edgeLine(hl, mid, ex, mid, Node.EdgeStyle.PLAIN);
      edgeDown(ex, mid, ringTop, Node.EdgeStyle.PLAIN);
      emitStop(ex, ringTop);
      return;
    }
    double ex = hl - 12;
    double ye = yb + 12;
    edgeLine(hl, mid, ex, mid, Node.EdgeStyle.PLAIN);
    edgeLine(ex, mid, ex, ye, Node.EdgeStyle.PLAIN);
    edgeLine(ex, ye, ax, ye, Node.EdgeStyle.PLAIN);
  }

  // ------------------------------------------------------------------------------------------------- repeat

  private Size measureRepeat(Node.Repeat n) {
    Size b = measureFlow(flow(n.body()));
    Hex hx = hex(n, n.hasCondition() ? n.condition() : null);
    double openH = n.first() != null ? actionBox(n.first()).h : 24;
    double openHalf = n.first() != null ? actionBox(n.first()).w / 2 : 12;
    double hexW = n.hasCondition() ? hx.w : 24;
    double hexH = n.hasCondition() ? hx.h : 24;
    double h = openH + GAP + b.h() + (b.open() ? GAP : 0) + hexH;
    double l = Math.max(Math.max(hexW / 2 + 9, b.l()), openHalf);
    double r = Math.max(Math.max(b.r(), hexW / 2 + 12 + 15), openHalf);
    if (!n.backward().isEmpty() && n.backward().get(0) instanceof Node.Action a) {
      r = Math.max(r, hexW / 2 + 24 + actionBox(a).w + 15);
    }
    if (n.exitLabel() != null) {
      h += 0;
    }
    return new Size(l, r, h, true);
  }

  private void emitRepeat(Node.Repeat n, double ax, double y) {
    List<Item> f = flow(n.body());
    Size b = measureFlow(f);
    Hex hx = hex(n, n.hasCondition() ? n.condition() : null);
    double openH;
    double openMid;
    double openRight;
    if (n.first() != null) {
      Box ob = actionBox(n.first());
      emitAction(n.first(), ax, y);
      openH = ob.h;
      openMid = y + ob.h / 2;
      openRight = ax + ob.w / 2;
    } else {
      emitDiamond(ax, y + 12);
      openH = 24;
      openMid = y + 12;
      openRight = ax + 12;
    }
    double top = y + openH + GAP;
    edgeDown(ax, y + openH, top, firstEdge(f));
    emitFlow(f, ax, top, false);
    double bottom = top + b.h();
    double hy = bottom + (b.open() ? GAP : 0);
    double hexW = n.hasCondition() ? hx.w : 24;
    double hexH = n.hasCondition() ? hx.h : 24;
    if (b.open()) {
      edgeDown(ax, bottom, hy, Node.EdgeStyle.PLAIN);
    }
    double mid = hy + hexH / 2;
    double tip = ax + hexW / 2;
    if (n.hasCondition()) {
      emitHex(hx, ax - hexW / 2, hy);
    } else {
      emitDiamond(ax, hy + 12);
    }
    double xb = tip + 12;
    double bx = xb;
    if (!n.backward().isEmpty() && n.backward().get(0) instanceof Node.Action a) {
      Box bb = actionBox(a);
      double bax = tip + 24 + bb.w / 2;
      emitAction(a, bax, top);
      edgeLine(tip, mid, bax, mid, Node.EdgeStyle.PLAIN);
      edgeLine(bax, mid, bax, top + bb.h, Node.EdgeStyle.PLAIN);
      edgeLine(bax, top, bax, openMid, Node.EdgeStyle.PLAIN);
      edgeLine(bax, openMid, openRight, openMid, Node.EdgeStyle.PLAIN);
      head(openRight, openMid, -1, 0);
    } else {
      edgeLine(tip, mid, xb, mid, Node.EdgeStyle.PLAIN);
      edgeLine(xb, mid, xb, openMid, Node.EdgeStyle.PLAIN);
      edgeLine(xb, openMid, openRight, openMid, Node.EdgeStyle.PLAIN);
      head(openRight, openMid, -1, 0);
    }
    if (n.label() != null) {
      branchLabel(n.label(), tip, mid - 2.32, false);
    }
    if (n.exitLabel() != null) {
      branchLabel(n.exitLabel(), ax + 4, hy + hexH + 10.635, false);
    }
  }

  // ------------------------------------------------------------------------------------------------- fork

  private double laneGap(int n) {
    return n == 2 ? 28 : 10;
  }

  private Size measureFork(Node.Fork n) {
    List<Size> bs = new ArrayList<>();
    double maxH = 0;
    for (List<Node> b : n.branches()) {
      Size s = measureFlow(flow(b));
      bs.add(s);
      maxH = Math.max(maxH, s.h());
    }
    double gap = laneGap(bs.size());
    double span = 0;
    for (int i = 0; i < bs.size(); i++) {
      span += bs.get(i).l() + bs.get(i).r() + (i > 0 ? gap : 0);
    }
    boolean merge = n.end().equals("merge");
    double half = span / 2 + 12;
    boolean open = bs.stream().anyMatch(Size::open);
    double h;
    if (n.split()) {
      h = 1.5 + GAP + maxH + (open ? GAP + 1.5 : 0);
      half = span / 2;
    } else {
      h = 6 + GAP + maxH + (open ? GAP + (merge ? 0 : 6) : 0);
    }
    double r = half;
    if (!n.split() && (n.end().equals("and") || n.end().equals("or"))) {
      r = Math.max(r, half + 5 + label("{" + n.end() + "}").width());
    }
    return new Size(half, r, h, open);
  }

  private void emitFork(Node.Fork n, double ax, double y) {
    List<List<Item>> fs = new ArrayList<>();
    List<Size> bs = new ArrayList<>();
    double maxH = 0;
    for (List<Node> b : n.branches()) {
      List<Item> f = flow(b);
      fs.add(f);
      Size s = measureFlow(f);
      bs.add(s);
      maxH = Math.max(maxH, s.h());
    }
    double gap = laneGap(bs.size());
    double span = 0;
    for (int i = 0; i < bs.size(); i++) {
      span += bs.get(i).l() + bs.get(i).r() + (i > 0 ? gap : 0);
    }
    double x = ax - span / 2;
    List<Double> axes = new ArrayList<>();
    for (int i = 0; i < bs.size(); i++) {
      axes.add(x + bs.get(i).l());
      x += bs.get(i).l() + bs.get(i).r() + gap;
    }
    boolean open = bs.stream().anyMatch(Size::open);
    boolean merge = n.end().equals("merge");
    double barHalf = span / 2 + 12;
    Stroke bar = Stroke.of(barPaint, 1);
    double topEdge;
    if (n.split()) {
      edgeLineW(axes.get(0), y, axes.get(axes.size() - 1), y, 1.5);
      topEdge = y + 1.5;
    } else {
      shapes.add(Rect.rounded(ax - barHalf, y, 2 * barHalf, 6, 2.5, 2.5, barPaint, bar));
      bound(ax - barHalf, y, ax + barHalf, y + 6);
      topEdge = y + 6;
    }
    double top = topEdge + GAP;
    for (int i = 0; i < fs.size(); i++) {
      edgeDown(axes.get(i), topEdge, top, firstEdge(fs.get(i)));
      emitFlow(fs.get(i), axes.get(i), top, false);
    }
    if (open) {
      double by = top + maxH + GAP;
      for (int i = 0; i < fs.size(); i++) {
        if (bs.get(i).open()) {
          edgeDown(axes.get(i), top + bs.get(i).h(), by, Node.EdgeStyle.PLAIN);
        }
      }
      if (n.split()) {
        edgeLineW(axes.get(0), by, axes.get(axes.size() - 1), by, 1.5);
      } else if (!merge) {
        shapes.add(Rect.rounded(ax - barHalf, by, 2 * barHalf, 6, 2.5, 2.5, barPaint, bar));
        bound(ax - barHalf, by, ax + barHalf, by + 6);
        if (n.end().equals("and") || n.end().equals("or")) {
          TextLayout tl = label("{" + n.end() + "}");
          double tx = ax + barHalf + 5;
          shapes.addAll(TextDrawing.draw(tl, tx, by + 4.16 - m.ascent(condLook.font()), condLook.fill(), m));
          bound(tx, by, tx + tl.width(), by + 6);
        }
      }
    }
  }

  // ------------------------------------------------------------------------------------------------- switch

  private Size measureSwitch(Node.Switch n) {
    Hex hx = hex(n, n.condition());
    int k = n.cases().size();
    if (k == 0) {
      return new Size(hx.w / 2 + 9, hx.w / 2 + 9, hx.h + GAP + 24, true);
    }
    double gap = 20;
    double span = 0;
    double maxH = 0;
    boolean open = false;
    for (int i = 0; i < k; i++) {
      Size s = measureFlow(flow(n.cases().get(i).body()));
      span += s.l() + s.r() + (i > 0 ? gap : 0);
      maxH = Math.max(maxH, s.h());
      open |= s.open();
    }
    double half = Math.max(span / 2, hx.w / 2 + 9);
    double firstGap = k == 2 ? 42.955 : 35.9;
    double h = hx.h + firstGap + maxH + (open ? 6 + 24 : 0);
    return new Size(half, half, h, open || k == 0);
  }

  private void emitSwitch(Node.Switch n, double ax, double y) {
    Hex hx = hex(n, n.condition());
    int k = n.cases().size();
    double hl = ax - hx.w / 2;
    emitHex(hx, hl, y);
    if (k == 0) {
      return;
    }
    double gap = 20;
    double span = 0;
    double maxH = 0;
    List<Size> bs = new ArrayList<>();
    for (int i = 0; i < k; i++) {
      Size s = measureFlow(flow(n.cases().get(i).body()));
      bs.add(s);
      span += s.l() + s.r() + (i > 0 ? gap : 0);
      maxH = Math.max(maxH, s.h());
    }
    double x = ax - span / 2;
    double firstGap = k == 2 ? 42.955 : 35.9;
    double top = y + hx.h + firstGap;
    double mid = y + hx.h / 2;
    boolean open = false;
    double bottomMax = 0;
    List<Double> axes = new ArrayList<>();
    for (int i = 0; i < k; i++) {
      double a = x + bs.get(i).l();
      axes.add(a);
      x += bs.get(i).l() + bs.get(i).r() + gap;
      List<Item> f = flow(n.cases().get(i).body());
      if (i == 0) {
        edgeLine(hl, mid, a, mid, Node.EdgeStyle.PLAIN);
        edgeDown(a, mid, top, firstEdge(f));
      } else if (i == k - 1) {
        edgeLine(hl + hx.w, mid, a, mid, Node.EdgeStyle.PLAIN);
        edgeDown(a, mid, top, firstEdge(f));
      } else {
        double jog = y + hx.h + 11.97;
        edgeLine(ax, y + hx.h, ax, jog, Node.EdgeStyle.PLAIN);
        edgeLine(ax, jog, a, jog, Node.EdgeStyle.PLAIN);
        edgeDown(a, jog, top, firstEdge(f));
      }
      String lab = n.cases().get(i).label();
      if (lab != null && !lab.isEmpty()) {
        TextLayout tl = label(lab);
        shapes.addAll(TextDrawing.draw(tl, a - tl.width() / 2, top - 24 + (i > 0 && i < k - 1 ? 1 : 0)
            - 0.5, condLook.fill(), m));
      }
      emitFlow(f, a, top, false);
      bottomMax = Math.max(bottomMax, top + bs.get(i).h());
      open |= bs.get(i).open();
    }
    if (open) {
      double jt = bottomMax + 6;
      double jc = jt + 12;
      emitDiamond(ax, jc);
      for (int i = 0; i < k; i++) {
        if (bs.get(i).open()) {
          edgeElbowJoin(axes.get(i), top + bs.get(i).h(), jc, axes.get(i) < ax ? ax - 12 : ax + 12);
        }
      }
    }
  }

  // ------------------------------------------------------------------------------------------------- partition

  /** The partition that opens the diagram (no edge enters it). */
  private Node rootFirst;

  private boolean tabbed(Node.Partition p) {
    return p.kind().equals("partition") || p.kind().equals("group") || p.kind().equals("package");
  }

  private Size measurePartition(Node.Partition p) {
    List<Item> f = flow(p.body());
    Size b = measureFlow(f);
    TextLayout tl = block(p.title(), partLook.font(), Align.LEFT);
    double titleTile = p.title().isEmpty() ? 0 : tl.width() + 20;
    boolean empty = f.isEmpty();
    double inner = b.l() + b.r() + 20;
    double extra = Math.max(0, titleTile - inner);
    boolean tabPad = p.kind().equals("partition") || p.kind().equals("group");
    double pad = tabPad ? 12 : 20;
    double h = empty ? 19.488 + pad : (p == rootFirst ? 29.488 : 36.488) + b.h() + pad;
    double side = p.kind().equals("package") ? 9 : 0;
    if (empty) {
      return new Size(titleTile / 2, titleTile / 2, h, true);
    }
    return new Size(b.l() + 10 + extra / 2 + side, b.r() + 10 + extra / 2, h, b.open());
  }

  private void emitPartition(Node.Partition p, double ax, double y) {
    List<Item> f = flow(p.body());
    Size b = measureFlow(f);
    Size tot = measurePartition(p);
    TextLayout tl = block(p.title(), partLook.font(), Align.LEFT);
    double titleW = p.title().isEmpty() ? 0 : tl.width() + 15;
    boolean tab = tabbed(p);
    boolean pkg = p.kind().equals("package");
    double left = ax - tot.l() + (pkg ? 9 : 0);
    double full = tot.l() + tot.r() - (pkg ? 9 : 0);
    double w = f.isEmpty() ? full : Math.max(b.l() + b.r() + 20, titleW);
    double top = y;
    Paint fill = partFill;
    if (p.color() != null) {
      Paint c = ActStyle.fromSource(p.color().split(";")[0]);
      if (c != null) {
        fill = c;
      }
    }
    Stroke stroke = Stroke.of(partLine, 1.5);
    double contentTop = top + (p == rootFirst ? 29.488 : 36.488);
    double h = tot.h();
    double right = left + w;
    if (pkg) {
      double tw = tl.width() + 6;
      shapes.add(new Polygon(List.of(new Point(left, top), new Point(left + tw, top), new Point(left + tw + 7, top + 22.488),
          new Point(right, top + 22.488), new Point(right, top + h), new Point(left, top + h), new Point(left, top)),
          fill, stroke));
      shapes.addAll(TextDrawing.draw(tl, left + 4, top + 2, partLook.fill(), m));
    } else {
      shapes.add(Rect.of(left, top, w, h, fill, stroke));
      if (!p.title().isEmpty()) {
        if (tab) {
          double tr = left + tl.width() + 10;
          shapes.add(new PathShape(new PathData().moveTo(tr, top).lineTo(tr, top + 9.488).lineTo(tr - 10, top + 19.488)
              .lineTo(left, top + 19.488), Paint.NONE, stroke));
          shapes.addAll(TextDrawing.draw(tl, left + 3, top + 1, partLook.fill(), m));
        } else {
          if (p.kind().equals("card")) {
            shapes.add(new Line(left, top + 20.488, right, top + 20.488, stroke));
          }
          shapes.addAll(TextDrawing.draw(tl, left + (w - tl.width()) / 2, top + 2, partLook.fill(), m));
        }
      }
    }
    bound(left, top, right, top + h);
    emitFlow(f, ax, contentTop, false);
  }

  // ------------------------------------------------------------------------------------------------- edges

  private Stroke edgeStroke(Node.EdgeStyle es) {
    Paint p = arrowPaint;
    if (es.color() != null) {
      Paint c = ActStyle.fromSource(es.color());
      if (c != null) {
        p = c;
      }
    }
    if (es.dashed()) {
      return Stroke.dashed(p, 1.5, 7, 7);
    }
    if (es.dotted()) {
      return Stroke.dashed(p, 1.5, 1, 3);
    }
    return Stroke.of(p, es.bold() ? 2 : arrowW);
  }

  private Paint edgePaint(Node.EdgeStyle es) {
    return edgeStroke(es).paint();
  }

  private void edgeLine(double x1, double y1, double x2, double y2, Node.EdgeStyle es) {
    edges.add(new Line(x1, y1, x2, y2, edgeStroke(es)));
    bound(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2));
  }

  private void edgeLineW(double x1, double y1, double x2, double y2, double w) {
    edges.add(new Line(x1, y1, x2, y2, Stroke.of(arrowPaint, w)));
    bound(Math.min(x1, x2), y1, Math.max(x1, x2), y2);
  }

  /** A vertical edge with an arrowhead at its lower end. */
  private void edgeDown(double x, double y1, double y2, Node.EdgeStyle es) {
    if (es.hidden()) {
      return;
    }
    edgeLine(x, y1, x, y2, es);
    headStyled(x, y2, 0, 1, es);
  }

  /** A horizontal edge from (x1, y) to (x2, y) with an arrowhead at x2. */
  private void edgeHoriz(double x1, double y, double x2) {
    edgeLine(x1, y, x2, y, Node.EdgeStyle.PLAIN);
    head(x2, y, x2 >= x1 ? 1 : -1, 0);
  }

  /** From a hexagon tip horizontally to the lane, then down to the branch top, arrowhead down. */
  private void edgeElbowH(double tipX, double tipY, double laneX, double top, Node.EdgeStyle es, boolean arrow) {
    if (es.hidden()) {
      return;
    }
    edgeLine(tipX, tipY, laneX, tipY, es);
    edgeLine(laneX, tipY, laneX, top, es);
    headStyled(laneX, top, 0, 1, es);
  }

  /** From a branch bottom straight down to the join level, then horizontally to the diamond's side tip. */
  private void edgeElbowJoin(double laneX, double fromY, double joinY, double tipX) {
    edgeLine(laneX, fromY, laneX, joinY, Node.EdgeStyle.PLAIN);
    edgeLine(laneX, joinY, tipX, joinY, Node.EdgeStyle.PLAIN);
    head(tipX, joinY, tipX >= laneX ? 1 : -1, 0);
  }

  private void head(double x, double y, int dx, int dy) {
    headStyled(x, y, dx, dy, Node.EdgeStyle.PLAIN);
  }

  private void headStyled(double x, double y, int dx, int dy, Node.EdgeStyle es) {
    Paint p = edgePaint(es);
    List<Point> pts;
    if (dy > 0) {
      pts = List.of(new Point(x - 4, y - 10), new Point(x, y), new Point(x + 4, y - 10), new Point(x, y - 6));
    } else if (dy < 0) {
      pts = List.of(new Point(x - 4, y + 10), new Point(x, y), new Point(x + 4, y + 10), new Point(x, y + 6));
    } else if (dx > 0) {
      pts = List.of(new Point(x - 10, y - 4), new Point(x, y), new Point(x - 10, y + 4), new Point(x - 6, y));
    } else {
      pts = List.of(new Point(x + 10, y - 4), new Point(x, y), new Point(x + 10, y + 4), new Point(x + 6, y));
    }
    edges.add(new Polygon(pts, p, Stroke.of(p, 1).mitred()));
  }

  private void bound(double x1, double y1, double x2, double y2) {
    minX = Math.min(minX, x1);
    maxX = Math.max(maxX, x2);
    maxY = Math.max(maxY, y2);
  }
}
