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
import org.hl7.fhir.uml.draw.Shadowed;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.layout.Regex;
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
    /** The stop that {@code absorbedStop} took in. */
    Node.Stop absorbed;
    /** Half width of the widest simple item of the flow: a floating note sits right of that column. */
    double col;
    /** Extra space above the item when a {@code label} opens its flow (a branch). */
    double lead;
    /** Extra space between the previous item and this one (rank effect of a sibling branch's label, decision 0340). */
    double extraGap;

    Item(Node node) {
      this.node = node;
    }
  }

  private static final double GAP = 20;
  /** A label opening a branch pushes the branch's first element 35 down (decision 0330; orders-activity, member-match). */
  private static final double LABEL_LEAD = 35;
  /** Half width of the invisible target a closing goto's edge points at (ACT-14/b). */
  private static final double GOTO_HALF = 13;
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
  /** {@code skinparam shadowing true}: start, actions and the end ring get a drop shadow (ACT-15/p). */
  private final boolean shadow;

  /** A font size from the source: zero or negative falls back (decision 1200). */
  private static double positive(double size, double dflt) {
    return size > 0 ? size : dflt;
  }

  ActivityLayout(ActStyle style, TextMeasurer measurer, Duration budget) {
    this(style, measurer, System.nanoTime() + org.hl7.fhir.uml.layout.LayoutClock.nanos(budget));
  }

  /** A layout that ends at the given {@code System.nanoTime()} deadline (the swimlane re-layout keeps its caller's). */
  private ActivityLayout(ActStyle style, TextMeasurer measurer, long deadline) {
    this.st = style;
    this.m = measurer;
    this.deadline = deadline;
    actionLook = st.look("activity", 12);
    condLook = new ActStyle.Look(actionLook.font().withSize(
        positive(st.userNumber("defaultfontsize", null, 11), 11)),
        st.paint("defaultfontcolor", Paint.BLACK));
    hexLook = new ActStyle.Look(actionLook.font().withSize(
        positive(st.userNumber("activityfontsize", "defaultfontsize", 11), 11)),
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
    shadow = st.bool("shadowing", false);
  }

  // ------------------------------------------------------------------------------------------------- driver

  /** How far under {@code !theme plain} the page margin is smaller than without a theme (spec activity 16d). */
  static final double PLAIN_SHIFT = 5;

  /** Lays the diagram out with the axis of the top flow at its natural place; offsetY shifts everything down. */
  Result layout(ActivityDiagram d, double offsetY) {
    tick();
    // the placement model of spec 20 (decision 1377) draws every diagram it covers as a whole; the rest stays here
    Result placed = ActivityPlacement.place(this, d, offsetY);
    Result r = placed != null ? placed : structured(d, offsetY);
    // a layout that ends after its budget is the budget error, not an image (decision 1390 F2)
    tick();
    return r;
  }

  private Result structured(ActivityDiagram d, double offsetY) {
    markBranches(d.body());
    List<Item> flow = flow(d.body());
    laneDiagram = hasLane(d.body());
    rootFirst = !flow.isEmpty() && flow.get(0).node instanceof Node.Partition ? flow.get(0).node : null;
    Size s = measureFlow(flow);
    if (hasLane(d.body())) {
      return layoutLanes(d, flow, offsetY);
    }
    double first = firstTop(flow);
    boolean thin = s.l() <= 11.0001 || leftNote(flow);
    double margin = thin ? 15 : 16;
    // under !theme plain every element sits 5 up and 5 left of where it sits without a theme (spec activity 16d)
    double shift = st.plain() ? PLAIN_SHIFT : 0;
    double ax = margin + s.l() - shift;
    emitFlow(flow, ax, first + offsetY - shift, true);
    // the canvas covers what the root flow reserved, not only what was drawn
    double reserved = 0;
    for (Item i : flow) {
      double cut = 0;
      if (i.node instanceof Node.If fi && !sideBranch(fi) && !sideElse(fi)) {
        cut = isChainWithElse(fi) ? 15.698 : extraRight(fi) == 0 ? 0.5 : 0;
      }
      reserved = Math.max(reserved, measureItem(i).r() - cut);
    }
    maxX = Math.max(maxX, ax + Math.min(s.r(), Math.max(reserved, 0) + 0.0001));
    maxY = Math.max(maxY, first + offsetY - shift + s.h());
    List<Element> all = new ArrayList<>(shapes);
    all.addAll(edges);
    return new Result(all, maxX, maxY, minX);
  }


  // ------------------------------------------------------------------------------------------------- swimlanes

  private boolean laneMode;
  /** The lane each drawn shape belongs to, to draw lane by lane. */
  private final Map<Element, Integer> shapeLane = new IdentityHashMap<>();
  /** Set before measuring: swimlane diagrams give decisions more room (ACT-08/f). */
  private boolean laneDiagram;
  private int ctxLane;
  private final Map<Object, Integer> laneOf = new IdentityHashMap<>();
  private final List<String> laneNames = new ArrayList<>();
  private final List<String> laneColors = new ArrayList<>();
  private double[] laneAxis = new double[0];
  private int curLane = -1;
  /** For a lane without an element on its own axis: branch column offset (x1000) to position relative to the axis. */
  private final Map<Integer, java.util.TreeMap<Long, Double>> laneColPos = new java.util.HashMap<>();
  /**
   * The built-in connector names wider than the connector, drawn as bundled outlines or as text runs in their place,
   * each as {lane, left and right relative to the lane's axis}; only the built-in measurer reserves them (decisions
   * 1405, 1412).
   */
  private final List<double[]> laneFallbackLabels = new ArrayList<>();
  /** Per lane, extents relative to its axis that the lane must also hold, from an earlier pass; null on a first pass. */
  private double[][] laneExtraExtents;

  /**
   * Where an element of a flow whose axis is {@code ax} (in the coordinates of the context lane) is drawn: in its own
   * lane, at the same offset from that lane's axis, or at its column's place when the lane packs branch columns.
   */
  private double laneX(Node node, double ax) {
    if (!laneMode) {
      return ax;
    }
    int k = laneIndex(node);
    double off = ax - laneAxis[ctxLane];
    java.util.TreeMap<Long, Double> pos = laneColPos.get(k);
    if (pos != null) {
      long key = Math.round(off * 1000);
      Map.Entry<Long, Double> lo = pos.floorEntry(key);
      Map.Entry<Long, Double> hi = pos.ceilingEntry(key);
      if (lo != null && key - lo.getKey() <= 10) {
        return laneAxis[k] + lo.getValue();
      }
      if (hi != null && hi.getKey() - key <= 10) {
        return laneAxis[k] + hi.getValue();
      }
    }
    return laneAxis[k] + off;
  }

  /**
   * A node that ends its flow: {@code detach}/{@code kill}, or a {@code goto} that closes its flow (kept as an item only
   * there; it draws a short dangling edge, ACT-14/a, b, d).
   */
  private static boolean terminal(Node n) {
    return n instanceof Node.Detach || n instanceof Node.Goto;
  }

  /** The first and last drawn node of a flow, or null. */
  private static Node firstDrawn(List<Item> f) {
    for (Item i : f) {
      if (!terminal(i.node)) {
        return i.node;
      }
    }
    return null;
  }

  private static Node lastDrawn(List<Item> f) {
    for (int k = f.size() - 1; k >= 0; k--) {
      if (!terminal(f.get(k).node)) {
        return f.get(k).node;
      }
    }
    return null;
  }

  /** Whether a branch of {@code n} names a swimlane, at any depth. */
  private static boolean branchesChangeLane(Node.If n) {
    for (Node.Branch b : n.branches()) {
      if (namesLane(b.body())) {
        return true;
      }
    }
    return false;
  }

  private static boolean namesLane(List<Node> nodes) {
    for (Node x : nodes) {
      if (x instanceof Node.Lane) {
        return true;
      }
      for (List<Node> sub : children(x)) {
        if (namesLane(sub)) {
          return true;
        }
      }
    }
    return false;
  }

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

  /** The lane current at a fork's end: its join bar is drawn there (ACT-08/o). */
  private final Map<Node, Integer> forkEndLane = new IdentityHashMap<>();
  /** Set by an element whose outgoing edge leaves from another x than its axis (a fork joining in another lane). */
  private Double exitX;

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
      if (n instanceof Node.Fork) {
        forkEndLane.put(n, curLane);
      }
    }
  }

  private static void column(List<java.util.TreeMap<Long, Double>> cols, int k, double off, double w) {
    cols.get(k).merge(Math.round(off * 1000), w, Math::max);
  }

  /** Whether the decision is the plain two-branch kind, whose branch columns sit symmetrically about its axis. */
  private boolean plainTwoBranch(Node.If n) {
    return effectiveBranches(n).size() == 2 && n.hasElse() && !sideBranch(n) && !sideElse(n)
        && !flow(n.branches().get(1).body()).isEmpty();
  }

  /**
   * Horizontal extent of the content of each lane, relative to the lane's own axis. An element of a branch column sits
   * at the column's offset from the decision's axis whatever lane it is in, so one lane can hold several columns
   * (use-case-14-impfcheck-arzt: decision 0340).
   */
  private void laneContent(List<Node> nodes, double off, double[] lo, double[] hi, List<java.util.TreeMap<Long, Double>> cols, boolean[] main) {
    for (Node n : nodes) {
      if (n instanceof Node.Lane || n instanceof Node.Note || n instanceof Node.Arrow || n instanceof Node.Label
          || n instanceof Node.Goto || n instanceof Node.Break || n instanceof Node.Detach) {
        continue;
      }
      int k = laneIndex(n);
      if (n instanceof Node.If x && plainTwoBranch(x) && k < lo.length) {
        Hex hx = hex(x, x.branches().get(0).condition());
        List<Node.Branch> bs = x.branches();
        Size b1 = measureFlow(flow(bs.get(0).body()));
        Size b2 = measureFlow(flow(bs.get(1).body()));
        double sp = Math.max(Math.max(hx.w, 30) + 20, b1.r() + b2.l() + 20);
        double lw = bs.get(0).label() == null ? 0 : label(bs.get(0).label()).width();
        double rw = bs.get(1).label() == null ? 0 : label(bs.get(1).label()).width() + 1;
        lo[k] = Math.min(lo[k], off - hx.w / 2 - lw);
        hi[k] = Math.max(hi[k], off + hx.w / 2 + rw);
        column(cols, k, off, hx.w);
        main[k] |= Math.abs(off) < 0.01;
        laneContent(bs.get(0).body(), off - sp / 2, lo, hi, cols, main);
        laneContent(bs.get(1).body(), off + sp / 2, lo, hi, cols, main);
        continue;
      }
      if (n instanceof Node.If ee && emptyElse(ee) && k < lo.length) {
        // the empty path is a column of its own, 13 wider than its line on the outside (patient-fr)
        Hex hx = hex(ee, ee.branches().get(0).condition());
        lo[k] = Math.min(lo[k], off - emptyElsePath(hx, measureFlow(flow(ee.branches().get(0).body()))) - 13);
        hi[k] = Math.max(hi[k], off + hx.w / 2);
        column(cols, k, off, hx.w);
        main[k] |= Math.abs(off) < 0.01;
        laneContent(ee.branches().get(0).body(), off, lo, hi, cols, main);
        continue;
      }
      if (n instanceof Node.Fork fk && k < lo.length && crossesLanes(fk)) {
        // a fork whose branches cross lanes: each lane holds its own part of a bar (ACT-08/o)
        List<List<Item>> fs = fk.branches().stream().map(this::flow).toList();
        List<Size> bs = fs.stream().map(this::measureFlow).toList();
        double[] rel = forkOffsets(bs);
        int jl = forkEndLane.getOrDefault(fk, k);
        double[] fb = laneBar(fs, bs, rel, k, k, true);
        double[] jb = laneBar(fs, bs, rel, k, jl, false);
        lo[k] = Math.min(lo[k], off + fb[0]);
        hi[k] = Math.max(hi[k], off + fb[1]);
        column(cols, k, off, fb[1] - fb[0]);
        main[k] |= Math.abs(off) < 0.01;
        lo[jl] = Math.min(lo[jl], off + jb[0]);
        hi[jl] = Math.max(hi[jl], off + jb[1]);
        column(cols, jl, off, jb[1] - jb[0]);
        main[jl] |= Math.abs(off) < 0.01;
        for (int i = 0; i < fs.size(); i++) {
          laneContent(fk.branches().get(i), off + rel[i], lo, hi, cols, main);
        }
        continue;
      }
      Size s = measureNode(new Item(n));
      if (k < lo.length) {
        // a stop ring counts as its inner disc (12) when sizing a lane
        double w = n instanceof Node.Stop ? 12 : s.l() + s.r();
        lo[k] = Math.min(lo[k], off - w / 2);
        hi[k] = Math.max(hi[k], off + w / 2);
        column(cols, k, off, w);
        main[k] |= Math.abs(off) < 0.01;
      }
      for (List<Node> sub : children(n)) {
        laneContent(sub, off, lo, hi, cols, main);
      }
    }
  }

  private Result layoutLanes(ActivityDiagram d, List<Item> flow, double offsetY) {
    Result split = layoutSplitLanes(d, offsetY);
    if (split != null) {
      return split;
    }
    laneMode = true;
    assignLanes(d.body());
    int n = laneNames.size();
    double[] lo = new double[n];
    double[] hi = new double[n];
    java.util.Arrays.fill(lo, Double.MAX_VALUE);
    java.util.Arrays.fill(hi, -Double.MAX_VALUE);
    List<java.util.TreeMap<Long, Double>> cols = new ArrayList<>();
    for (int k = 0; k < n; k++) {
      cols.add(new java.util.TreeMap<>());
    }
    boolean[] main = new boolean[n];
    laneContent(d.body(), 0, lo, hi, cols, main);
    double[] content = new double[n];
    for (int k = 0; k < n; k++) {
      if (lo[k] <= hi[k] && !main[k]) {
        // no element on the lane's own axis: the columns of branches stand 10 apart (ACT-08/f)
        double c = 10 * (cols.get(k).size() - 1);
        for (double cw : cols.get(k).values()) {
          c += cw;
        }
        lo[k] = -c / 2;
        hi[k] = c / 2;
        // each column then sits at its place in that row, left to right in branch order (ACT-08/f: B, then C)
        java.util.TreeMap<Long, Double> pos = new java.util.TreeMap<>();
        double p = lo[k];
        for (Map.Entry<Long, Double> e : cols.get(k).entrySet()) {
          pos.put(e.getKey(), p + e.getValue() / 2);
          p += e.getValue() + 10;
        }
        laneColPos.put(k, pos);
      }
      if (lo[k] <= hi[k]) {
        content[k] = hi[k] - lo[k];
      } else {
        lo[k] = 0;
        hi[k] = 0;
      }
      if (laneExtraExtents != null && laneExtraExtents[k] != null) {
        lo[k] = Math.min(lo[k], laneExtraExtents[k][0]);
        hi[k] = Math.max(hi[k], laneExtraExtents[k][1]);
        content[k] = hi[k] - lo[k];
      }
    }
    FontSpec tf = st.look("swimlanetitle", 18).font();
    Paint titleFill = st.paint("swimlanetitlefontcolor", Paint.BLACK);
    Paint titleBg = st.paint("swimlanetitlebackgroundcolor", null);
    List<TextLayout> titles = new ArrayList<>();
    double titleH = 0;
    double[] width = new double[n];
    boolean[] titleDriven = new boolean[n];
    for (int k = 0; k < n; k++) {
      TextLayout tl = block(laneNames.get(k), tf, Align.LEFT);
      titles.add(tl);
      titleH = Math.max(titleH, tl.height());
      double byContent = Math.max(content[k] + 10, content[k] / 2 + 25);
      titleDriven[k] = tl.width() + 10 >= byContent;
      width[k] = Math.max(tl.width() + 10, byContent);
    }
    double[] left = new double[n];
    laneAxis = new double[n];
    double x = 20;
    for (int k = 0; k < n; k++) {
      left[k] = x;
      laneAxis[k] = titleDriven[k] ? x + width[k] / 2 + 0.57 - (lo[k] + hi[k]) / 2 : x + 6 - lo[k];
      x += width[k];
    }
    // the band starts 13.5 plus the title font's descent down (16.031 at 12 px, 17.297 at the default 18), 16 with a
    // style Padding, and 8 below a notice banner (spec 23.7: ACT-08-placement-lanes header-*, split-padding, banner)
    double lanePad = st.number("padding", 0);
    double bandTop = offsetY > 0 ? offsetY + 16 : lanePad != 0 ? 16 : 13.5 + m.lineHeight(tf) - m.ascent(tf);
    titleH += 2 * lanePad;
    double top = bandTop + titleH + 5;
    ctxLane = flow.isEmpty() ? 0 : laneIndex(flow.get(0).node);
    emitFlow(flow, laneAxis[ctxLane], top, true);
    Result wider = widenLanesForFallbackLabels(d, offsetY, n, left, width);
    if (wider != null) {
      return wider;
    }
    double bottom = Math.max(maxY, top);
    Paint lineColor = st.paint("swimlanebordercolor", Paint.BLACK);
    double bw = st.number("swimlaneborderthickness", 1.5);
    // drawing order of the oracle: per lane its band, its elements, then its left border (decision 0340)
    List<Element> ordered = new ArrayList<>();
    for (int k = 0; k < n; k++) {
      Paint c = laneColors.get(k) == null ? null : ActStyle.fromSource(laneColors.get(k));
      if (c != null && !c.isNone()) {
        ordered.add(Rect.of(left[k], bandTop, width[k], bottom - bandTop, c, Stroke.of(c, 1)));
      } else if (titleBg != null && !titleBg.isNone()) {
        ordered.add(Rect.of(left[k], bandTop, width[k], titleH, titleBg, Stroke.of(titleBg, 1)));
      }
      for (Element e : shapes) {
        Integer lk = shapeLane.get(e);
        if ((lk == null ? 0 : Math.min(lk, n - 1)) == k) {
          ordered.add(e);
        }
      }
      ordered.add(new Line(left[k], bandTop, left[k], bottom, Stroke.of(lineColor, bw)));
    }
    ordered.add(new Line(x, bandTop, x, bottom, Stroke.of(lineColor, bw)));
    shapes.clear();
    shapes.addAll(ordered);
    for (int k = 0; k < n; k++) {
      TextLayout tl = titles.get(k);
      shapes.addAll(TextDrawing.draw(tl, left[k] + (width[k] - tl.width()) / 2, bandTop + lanePad, titleFill, m));
    }
    List<Element> all = new ArrayList<>(shapes);
    all.addAll(edges);
    return new Result(all, x + 8.8, bottom + 1, 20);
  }

  /**
   * The layout again with wider lanes when a built-in connector name (outline or text run) left its lane, or null when
   * every such name fits (decisions 1405, 1412). The lane sizing places a branch's elements by the measured columns,
   * which do not always match where they are drawn (a {@code switch} case in another lane), so the runs are known only
   * after drawing. Each relative extent stays the same in a second pass, which therefore holds every name; there is at
   * most one. Only the built-in measurer reserves such names, so other measurers never get here.
   */
  private Result widenLanesForFallbackLabels(ActivityDiagram d, double offsetY, int n, double[] left, double[] width) {
    if (laneExtraExtents != null || laneFallbackLabels.isEmpty()) {
      return null;
    }
    double[][] extra = new double[n][];
    boolean outside = false;
    for (double[] label : laneFallbackLabels) {
      int k = (int) label[0];
      double l = laneAxis[k] + label[1];
      double r = laneAxis[k] + label[2];
      outside |= l < left[k] - 0.0001 || r > left[k] + width[k] + 0.0001;
      extra[k] = extra[k] == null ? new double[] {label[1], label[2]}
          : new double[] {Math.min(extra[k][0], label[1]), Math.max(extra[k][1], label[2])};
    }
    if (!outside) {
      return null;
    }
    ActivityLayout again = new ActivityLayout(st, m, deadline);
    again.laneExtraExtents = extra;
    return again.layout(d, offsetY);
  }

  /**
   * A diagram that is one {@code split} whose branches each open their own swimlane and run a column of actions to
   * {@code kill} or {@code detach} (spec 23.7: ACT-08-placement-lanes split-*, ACT-08-split-lanes-in-branches,
   * corpus workflow-overview). The split line is 5 below the header band, from the first lane's axis to its content's
   * right + 10; the branches start 15 below it (5 after a hidden arrow) and are centred against the tallest; the first
   * lane is {@code 6 + content + 15} wide, the others {@code max(6 + content + 4, title + 10)} with the content centred
   * in {@code [left + 6, right - 4]}; the lane lines end 20 below the lowest element. Null for any other diagram.
   */
  private Result layoutSplitLanes(ActivityDiagram d, double offsetY) {
    // a lane named before the split is the lane of a branch that names none (ACT-08-split-lanes-in-branches/p2 is
    // drawn exactly as p1)
    List<Node> body = new ArrayList<>();
    Node.Lane before = null;
    for (Node n : d.body()) {
      if (n instanceof Node.Lane l && body.isEmpty()) {
        before = l;
      } else if (!(n instanceof Node.Arrow)) {
        body.add(n);
      }
    }
    if (body.size() != 1 || !(body.get(0) instanceof Node.Fork fk) || !fk.split() || fk.branches().size() < 2) {
      return null;
    }
    int n = fk.branches().size();
    List<String> names = new ArrayList<>();
    List<String> colors = new ArrayList<>();
    List<List<Node.Action>> cols = new ArrayList<>();
    boolean[] hidden = new boolean[n];
    for (int k = 0; k < n; k++) {
      List<Node> b = fk.branches().get(k);
      int from = !b.isEmpty() && b.get(0) instanceof Node.Lane ? 1 : 0;
      Node.Lane lane = from == 1 ? (Node.Lane) b.get(0) : before;
      if (lane == null || b.size() < from + 2 || !(b.get(b.size() - 1) instanceof Node.Detach)
          || names.contains(lane.name())) {
        return null;
      }
      before = lane;
      names.add(lane.name());
      colors.add(lane.color());
      List<Node.Action> acts = new ArrayList<>();
      for (int i = from; i < b.size() - 1; i++) {
        Node x = b.get(i);
        if (x instanceof Node.Arrow a && i == from && a.style().hidden() && a.label() == null) {
          hidden[k] = true;
        } else if (x instanceof Node.Action a && a.stereotype() == null) {
          acts.add(a);
        } else {
          return null;
        }
      }
      if (acts.isEmpty()) {
        return null;
      }
      cols.add(acts);
    }
    FontSpec tf = st.look("swimlanetitle", 18).font();
    Paint titleFill = st.paint("swimlanetitlefontcolor", Paint.BLACK);
    double lanePad = st.number("padding", 0);
    double bandTop = offsetY > 0 ? offsetY + 16 : lanePad != 0 ? 16 : 13.5 + m.lineHeight(tf) - m.ascent(tf);
    List<TextLayout> titles = new ArrayList<>();
    double titleH = 0;
    for (String name : names) {
      TextLayout tl = block(name, tf, Align.LEFT);
      titles.add(tl);
      titleH = Math.max(titleH, tl.height());
    }
    titleH += 2 * lanePad;
    double[] left = new double[n];
    double[] width = new double[n];
    double[] axis = new double[n];
    double[] content = new double[n];
    double[] colH = new double[n];
    double x = 20;
    for (int k = 0; k < n; k++) {
      double c = 0;
      double h = -ActivityPlacement.GAP_OPEN;
      for (Node.Action a : cols.get(k)) {
        c = Math.max(c, actionBox(a).w);
        h += ActivityPlacement.GAP_OPEN + actionBox(a).h;
      }
      content[k] = c;
      colH[k] = h;
      left[k] = x;
      if (k == 0) {
        width[k] = 6 + c + 15;
        axis[k] = x + 6 + c / 2;
      } else {
        width[k] = Math.max(6 + c + 4, titles.get(k).width() + 10);
        axis[k] = x + (6 + width[k] - 4) / 2;
      }
      x += width[k];
    }
    double splitY = bandTop + titleH + 5;
    double tallest = 0;
    for (double h : colH) {
      tallest = Math.max(tallest, h);
    }
    // as fork lanes: the columns stand 35 apart nominally and are centred against the tallest, then every gap that
    // nothing beside it covers compresses to 20 (ACT-08-placement-lanes/banner keeps 35 beside the shorter column)
    double[][] tops = new double[n][];
    List<double[]> spans = new ArrayList<>();
    for (int k = 0; k < n; k++) {
      tops[k] = new double[cols.get(k).size()];
      double y = (tallest - colH[k]) / 2;
      for (int i = 0; i < tops[k].length; i++) {
        tops[k][i] = y;
        spans.add(new double[] {y, y + actionBox(cols.get(k).get(i)).h});
        y += actionBox(cols.get(k).get(i)).h + ActivityPlacement.GAP_OPEN;
      }
    }
    ActivityPlacement.Axis ys = ActivityPlacement.Axis.of(spans, ActivityPlacement.Y_LIMIT);
    double bottom = 0;
    double phantom = axis[0] + content[0] / 2 + 10;
    Paint lineColor = st.paint("swimlanebordercolor", Paint.BLACK);
    double bw = st.number("swimlaneborderthickness", 1.5);
    List<Element> ordered = new ArrayList<>();
    for (int k = 0; k < n; k++) {
      Paint c = colors.get(k) == null ? null : ActStyle.fromSource(colors.get(k));
      int first = shapes.size();
      double base = splitY + (hidden[k] ? 5 : 15);
      double top = base + ys.map(tops[k][0]);
      double prevBottom = Double.NaN;
      for (int i = 0; i < tops[k].length; i++) {
        tick();
        Node.Action a = cols.get(k).get(i);
        double y = base + ys.map(tops[k][i]);
        if (!Double.isNaN(prevBottom)) {
          edgeDown(axis[k], prevBottom, y, Node.EdgeStyle.PLAIN);
        }
        emitAction(a, axis[k], y);
        prevBottom = y + actionBox(a).h;
      }
      bottom = Math.max(bottom, prevBottom + 20);
      if (!hidden[k]) {
        double ax = axis[k];
        if (k == 0) {
          edgeDown(ax, splitY, top, Node.EdgeStyle.PLAIN);
        } else {
          edgeLine(phantom, splitY, ax, splitY, Node.EdgeStyle.PLAIN);
          edgeDown(ax, splitY, top, Node.EdgeStyle.PLAIN);
        }
      }
      List<Element> laneShapes = new ArrayList<>(shapes.subList(first, shapes.size()));
      shapes.subList(first, shapes.size()).clear();
      if (c != null && !c.isNone()) {
        ordered.add(Rect.of(left[k], bandTop, width[k], 0, c, Stroke.of(c, 1)));
      }
      ordered.addAll(laneShapes);
    }
    for (int k = 0; k < n; k++) {
      ordered.add(new Line(left[k], bandTop, left[k], bottom, Stroke.of(lineColor, bw)));
    }
    ordered.add(new Line(x, bandTop, x, bottom, Stroke.of(lineColor, bw)));
    edgeLineW(axis[0], splitY, phantom, splitY, 1.5);
    for (int k = 0; k < n; k++) {
      TextLayout tl = titles.get(k);
      ordered.addAll(TextDrawing.draw(tl, left[k] + (width[k] - tl.width()) / 2, bandTop + lanePad, titleFill, m));
    }
    List<Element> all = new ArrayList<>(ordered);
    all.addAll(edges);
    return new Result(all, x + 8.8, bottom + 1, 20);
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

  void tick() {
    if (System.nanoTime() > deadline) {
      throw new Timeout();
    }
  }

  // ------------------------------------------------------------------------------------------------- flows

  /** The bodies of if branches and switch cases: a note taller than the first action moves it down (decision 0340). */
  /** The labelled arrow that ends a flow, if any (a {@code repeat} body in {@code workflow-basic}). */
  private final Map<List<Node>, Node.Arrow> trailingArrows = new IdentityHashMap<>();

  private final java.util.Set<List<Node>> branchBodies = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

  /** Branch bodies whose second element is pushed down because a sibling branch opens with a label. */
  private final java.util.Set<List<Node>> labelSiblings = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

  /** Branch bodies of a fork with at least two branches, and their flows: their elements stand 35 apart (ACT-07/d, i). */
  private final java.util.Set<List<Node>> forkBodies = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
  private final java.util.Set<List<Item>> forkFlows = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
  private static final double FORK_GAP = 35;

  private static boolean opensWithLabel(List<Node> body) {
    for (Node n : body) {
      if (n instanceof Node.Arrow) {
        continue;
      }
      return n instanceof Node.Label;
    }
    return false;
  }

  private void markBranches(List<Node> nodes) {
    for (Node n : nodes) {
      if (n instanceof Node.If x) {
        x.branches().forEach(b -> branchBodies.add(b.body()));
        if (x.branches().size() == 2 && x.hasElse()) {
          for (int i = 0; i < 2; i++) {
            if (opensWithLabel(x.branches().get(i).body()) && !opensWithLabel(x.branches().get(1 - i).body())) {
              labelSiblings.add(x.branches().get(1 - i).body());
            }
          }
        }
      } else if (n instanceof Node.Switch sw) {
        sw.cases().forEach(c -> branchBodies.add(c.body()));
      } else if (n instanceof Node.Fork fk && !fk.split() && fk.branches().size() >= 2) {
        forkBodies.addAll(fk.branches());
      }
      for (List<Node> sub : children(n)) {
        markBranches(sub);
      }
    }
  }

  /** Attaches notes and arrows to items and drops nodes that draw nothing. */
  private List<Item> flow(List<Node> nodes) {
    List<Item> cached = flows.get(nodes);
    if (cached != null) {
      return cached;
    }
    List<Item> out = new ArrayList<>();
    Node.Arrow pending = null;
    double pendingLead = 0;
    Node.Goto trailingGoto = null;
    for (Node n : nodes) {
      if (n instanceof Node.Goto g) {
        trailingGoto = g;
        continue;
      }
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
      if (n instanceof Node.Label || n instanceof Node.Break || n instanceof Node.Lane) {
        if (n instanceof Node.Label && out.isEmpty()) {
          pendingLead = LABEL_LEAD;
        }
        continue;
      }
      if (trailingGoto != null && !out.isEmpty()) {
        // a goto followed by more of its flow still ends the flow before it with an edge to nowhere; what follows
        // starts unconnected, 10 below that edge's tip (ACT-14/g)
        Item g = new Item(trailingGoto);
        g.arrow = pending;
        pending = null;
        out.add(g);
      }
      trailingGoto = null;
      if (n instanceof Node.Detach) {
        out.add(new Item(n));
        continue;
      }
      Item it = new Item(n);
      it.arrow = pending;
      it.lead = pendingLead;
      pendingLead = 0;
      pending = null;
      out.add(it);
    }
    if (trailingGoto != null) {
      // a goto that closes its flow ends it with an edge to nowhere (ACT-14/a, d); one followed by more of the flow
      // draws nothing (ACT-14/g)
      Item g = new Item(trailingGoto);
      g.arrow = pending;
      pending = null;
      out.add(g);
    }
    // a loop followed by the last stop of its flow keeps the stop in its exit lane
    for (int i = 0; i + 2 == out.size() || i + 1 < out.size() && false; i++) {
      break;
    }
    if (out.size() >= 2 && out.get(out.size() - 1).node instanceof Node.Stop
        && out.get(out.size() - 2).node instanceof Node.While w && out.get(out.size() - 2).arrow == null
        && out.get(out.size() - 1).arrow == null) {
      out.get(out.size() - 2).absorbedStop = true;
      out.get(out.size() - 2).absorbed = (Node.Stop) out.get(out.size() - 1).node;
    }
    if (pending != null && !out.isEmpty()) {
      // a trailing arrow with nothing after it draws no edge; its label is kept for a loop that closes the flow
      if (pending.label() != null && !pending.style().hidden()) {
        trailingArrows.put(nodes, pending);
      }
      pending = null;
    }
    double col = 0;
    for (Item it : out) {
      col = Math.max(col, it.node instanceof Node.Action a ? actionBox(a).w / 2
          : it.node instanceof Node.Stop sp ? stopR(sp) : it.node instanceof Node.Start ? 10
          : it.node instanceof Node.Connector cn ? connectorHalf(cn) : 0);
    }
    for (Item it : out) {
      it.col = col;
    }
    if (labelSiblings.contains(nodes) && out.size() >= 2) {
      // orders-activity: the other branch's second element is 15 lower (the label takes a rank of its own)
      out.get(1).extraGap += 15;
    }
    if (branchBodies.contains(nodes) && !out.isEmpty()) {
      // the lane starts with the note; the action is centred on it (UC_eMed_01_01_plancheck)
      out.get(0).lead += noteExcess(out.get(0));
    }
    if (forkBodies.contains(nodes)) {
      forkFlows.add(out);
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
      if (terminal(it.node)) {
        if (it.node instanceof Node.Goto) {
          // the goto's invisible target keeps 13 either side of the lane (ACT-14/b: the y lane at 29, canvas 132)
          l = Math.max(l, GOTO_HALF);
          r = Math.max(r, GOTO_HALF);
          if (any && prevOpen) {
            h += GAP;
          }
        }
        open = false;
        prevOpen = false;
        continue;
      }
      if (it.node instanceof Node.Stop && i > 0 && items.get(i - 1).absorbedStop) {
        open = false;
        continue;
      }
      Size s = measureItem(it);
      double gap = any ? gapBefore(items, i, it) : it.lead;
      Notes nt = notesOf(it);
      h += gap + s.h();
      l = Math.max(l, Math.max(s.l(), nt.left));
      r = Math.max(r, Math.max(s.r(), nt.right));
      open = s.open();
      prevOpen = open;
      any = true;
    }
    if (!any && items.stream().noneMatch(x -> terminal(x.node))) {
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
    boolean afterDetach = false;
    for (int k = i - 1; k >= 0; k--) {
      if (!terminal(items.get(k).node)) {
        prev = items.get(k);
        break;
      }
      afterDetach = true;
    }
    if (afterDetach || prev != null && prev.node instanceof Node.Stop) {
      // nothing flows on: the next element follows 10 below, without an edge (ACT-02/h, i)
      gap = 10;
    }
    if (it.arrow != null && it.arrow.label() != null && !it.arrow.style().hidden()) {
      // a labelled edge: n LH + desc + 26 in the flow, 30.25 - desc + 0.75 n LH into another lane (spec 23.6)
      TextLayout tl = label(it.arrow.label());
      double desc = labelLineHeight() - labelAscent();
      gap = prev != null && crossesLane(prev, it) ? 30.25 - desc + 0.75 * tl.height() : tl.height() + desc + 26;
    }
    if (prev != null && prev.node instanceof Node.While pw && whileBreaks(pw) && gap == GAP) {
      // the exit line of a loop left by break turns to the axis 15 above the next element (ACT-06/g)
      gap = 15;
    }
    if (forkFlows.contains(items) && gap == GAP && prev != null && !(it.node instanceof Node.If)) {
      // a fork branch ranks its elements further apart than a plain flow (ACT-07/d: A1 to A2, ACT-07/i: A to stop)
      gap = FORK_GAP;
    }
    Double lg = loopGap.get(items);
    if (lg != null && prev != null && prev.node instanceof Node.Action && it.node instanceof Node.Action
        && !(it.arrow != null && it.arrow.label() != null)) {
      double hA = measureItem(prev).h();
      double hB = measureItem(it).h();
      gap = Math.max(GAP, lg - (hB - hA) / 2);
    }
    if (it.node instanceof Node.Partition pp) {
      gap = 10 + (titleDominated(pp) ? 0.453 : 0);
    }
    if (prev != null && prev.node instanceof Node.If pi && effectiveBranches(pi).size() == 2 && pi.hasElse() && !hline
        && !sideBranch(pi)) {
      Size s1 = measureFlow(flow(pi.branches().get(0).body()));
      Size s2 = measureFlow(flow(pi.branches().get(1).body()));
      if (s1.open() != s2.open()) {
        gap = GAP - 5;
      }
    }
    if (prev != null && prev.node instanceof Node.Repeat pr && pr.exitLabel() != null) {
      gap += 12.135;
    }
    gap += it.extraGap;
    Notes tn = notesOf(it);
    Size ts = measureItem(it);
    if (tn.height > ts.h()) {
      // the note itself keeps 10 from the previous bottom (authorization-model-evaluation: 20.524 for a 21.05 excess)
      gap = Math.max(gap, 10 + (tn.height - ts.h()) / 2);
    }
    if (prev != null) {
      Notes pn = notesOf(prev);
      Size ps = measureItem(prev);
      if (pn.height > ps.h()) {
        gap += (pn.height - ps.h()) / 2;
      }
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
      if (terminal(it.node)) {
        if (it.node instanceof Node.Goto && any && prevOpen) {
          // the edge leaves the last element and ends 20 below it, at nothing; the canvas reserves 1 more below its
          // tip (ACT-14/a, d: tip 109.133, height 130)
          Node.EdgeStyle es = it.arrow == null ? Node.EdgeStyle.PLAIN : it.arrow.style();
          edgeDown(prevAx, edgeFrom, edgeFrom + GAP, es);
          bound(prevAx, edgeFrom, prevAx, edgeFrom + GAP + 1);
          prevBottom = edgeFrom + GAP;
        }
        prevOpen = false;
        continue;
      }
      if (it.node instanceof Node.Stop && i > 0 && items.get(i - 1).absorbedStop) {
        continue;
      }
      Size s = measureItem(it);
      double iax = ax;
      if (!any) {
        y += it.lead;
        prevBottom = y;
        edgeFrom = y;
      }
      if (laneMode) {
        iax = laneX(it.node, ax);
      }
      if (any) {
        double gap = gapBefore(items, i, it);
        y = prevBottom + gap;
        if (prevOpen) {
          Node.EdgeStyle es = it.arrow == null ? Node.EdgeStyle.PLAIN : it.arrow.style();
          double top = it.node instanceof Node.Partition ? y + partitionEntry(it) : y;
          boolean emptyPart = it.node instanceof Node.Partition ep && flow(ep.body()).isEmpty();
          if (!es.hidden() && !emptyPart) {
            boolean labelled = it.arrow != null && it.arrow.label() != null;
            boolean across = labelled && prev != null && crossesLane(prev, it);
            if (Math.abs(iax - prevAx) > 0.01) {
              // a labelled edge into another lane turns 15 above its target (ACT-10-placement-edge-labels/inter-lane-*)
              double bend = across ? top - 15 : edgeFrom + 5;
              edgeLine(prevAx, edgeFrom, prevAx, bend, es);
              edgeLine(prevAx, bend, iax, bend, es);
              edgeDown(iax, bend, top, es);
            } else {
              edgeDown(iax, edgeFrom, top, es);
            }
            if (labelled) {
              // first baseline LH + 8.5 below the source in the flow, 8.75 + asc - n LH / 4 into another lane, at the
              // source axis + 4 (spec 23.6)
              double lh = label(it.arrow.label()).height();
              double desc = labelLineHeight() - labelAscent();
              label(it.arrow.label(), prevAx + 4, edgeFrom + (across ? 8.75 - 0.25 * lh : 8.5 + desc), es);
            }
          }
        }
      }
      int savedLane = ctxLane;
      if (laneMode) {
        ctxLane = laneIndex(it.node);
      }
      int firstShape = shapes.size();
      exitX = null;
      emitItem(it, iax, y, s);
      if (laneMode) {
        for (int q = firstShape; q < shapes.size(); q++) {
          shapeLane.putIfAbsent(shapes.get(q), laneIndex(it.node));
        }
      }
      ctxLane = savedLane;
      prevAx = exitX != null ? exitX : iax;
      exitX = null;
      if (!(it.node instanceof Node.Partition ep2 && flow(ep2.body()).isEmpty() && any && prevOpen)) {
        edgeFrom = y + s.h() - partitionExit(it.node);
      }
      prevBottom = y + s.h();
      prevOpen = s.open();
      prev = it;
      any = true;
    }
    return prevBottom;
  }

  /** Whether the edge from {@code prev} to {@code it} changes swimlane. */
  private boolean crossesLane(Item prev, Item it) {
    return laneMode && laneIndex(prev.node) != laneIndex(it.node);
  }

  /** Distance from a frame's top to where the entering edge ends: the top of its innermost first element (ACT-09/g). */
  private double partitionEntry(Item it) {
    if (!(it.node instanceof Node.Partition p)) {
      return 36.488;
    }
    List<Item> f = flow(p.body());
    double inner = !f.isEmpty() && f.get(0).node instanceof Node.Partition q && !flow(q.body()).isEmpty()
        ? partitionEntry(f.get(0)) : 0;
    return contentOffset(p) + inner;
  }

  /** Distance from a frame's bottom up to where the leaving edge starts: the bottom of its innermost last element. */
  private double partitionExit(Node n) {
    if (!(n instanceof Node.Partition p)) {
      return 0;
    }
    List<Item> f = flow(p.body());
    if (f.isEmpty()) {
      return 0;
    }
    double pad = p.kind().equals("partition") || p.kind().equals("group") ? 12 : 20;
    return pad + bottomExcess(p) + partitionExit(f.get(f.size() - 1).node);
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
    if (n instanceof Node.Stop sp) {
      return new Size(stopR(sp), stopR(sp), 2 * stopR(sp), false);
    }
    if (n instanceof Node.Connector c) {
      return new Size(connectorHalf(c), connectorHalf(c), 20, true);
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
      emitStart(ax, y);
    } else if (n instanceof Node.Stop sp) {
      emitStop(sp, ax, y);
    } else if (n instanceof Node.Connector c) {
      shapes.add(new Ellipse(ax, y + 10, 10, 10, actionFill, Stroke.of(actionLine, 0.5)));
      // the oracle draws the name as a vector outline (plain 14, cap height 10.117), not as text (ACT-14/c, f)
      shapes.addAll(TextDrawing.centredGlyph(c.name(), false, 14f, ax, y + 10, m, Paint.BLACK, Stroke.of(Paint.NONE, 0)));
      double half = connectorHalf(c);
      bound(ax - half, y, ax + half, y + 20);
      if (laneMode && half > 10) {
        int k = laneIndex(c);
        if (k < laneAxis.length) {
          laneFallbackLabels.add(new double[] {k, ax - half - laneAxis[k], ax + half - laneAxis[k]});
        }
      }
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

  /**
   * Half the width a connector takes: its radius 10, or half its built-in name when that is wider, whether drawn as the
   * bundled outline or as the centred text run that replaces a name the outlines cannot draw, so the label stays
   * centred on the connector and inside the canvas, its column, its lane and clear of its notes (decisions 1402,
   * 1412). Always 10 with any other measurer.
   */
  private double connectorHalf(Node.Connector c) {
    return Math.max(10, TextDrawing.centredGlyphWidth(c.name(), false, 14f, m) / 2);
  }

  /** The start disc: radius 10, its top at {@code y}. */
  void emitStart(double ax, double y) {
    shapes.add(shade(new Ellipse(ax, y + 10, 10, 10, startPaint, Stroke.of(ring, 1))));
    shadeBound(ax - 10, y, ax + 10, y + 20);
  }

  /** Radius of the end symbol: the {@code stop} ring is 11, the crossed {@code end} circle 10 (ACT-02/b, i). */
  private static double stopR(Node.Stop n) {
    return n.crossed() ? 10 : 11;
  }

  void emitStop(Node.Stop n, double ax, double y) {
    if (n.crossed()) {
      // a circle (stroke 1.5) holding two diagonals (stroke 2.5) that end 1.25 inside it
      double d = 8.75 * Math.sqrt(0.5);
      double cy = y + 10;
      shapes.add(new Ellipse(ax, cy, 10, 10, Paint.NONE, Stroke.of(ring, 1.5)));
      shapes.add(new Line(ax - d, cy - d, ax + d, cy + d, Stroke.of(ring, 2.5)));
      shapes.add(new Line(ax + d, cy - d, ax - d, cy + d, Stroke.of(ring, 2.5)));
      bound(ax - 10, y, ax + 10, y + 20);
      return;
    }
    // only the outer ring casts a shadow (ACT-15/p)
    shapes.add(shade(new Ellipse(ax, y + 11, 11, 11, Paint.NONE, Stroke.of(ring, 1))));
    shapes.add(new Ellipse(ax, y + 11, 6, 6, endPaint, Stroke.of(ring, 1)));
    shadeBound(ax - 11, y, ax + 11, y + 22);
  }

  // ------------------------------------------------------------------------------------------------- text

  private TextLayout block(String raw, FontSpec font, Align align) {
    return TextBlockLayout.layout(CreoleParser.parse(raw == null ? "" : raw), m, LayoutOptions.of(font, align));
  }

  TextLayout label(String raw) {
    return TextBlockLayout.layout(CreoleParser.parseLabel(raw == null ? "" : raw), m,
        LayoutOptions.of(condLook.font(), Align.LEFT));
  }

  /** Draws a laid-out branch label with its first baseline at {@code baseline}. */
  void drawLabel(TextLayout tl, double x, double baseline) {
    shapes.addAll(TextDrawing.draw(tl, x, baseline - m.ascent(condLook.font()), condLook.fill(), m));
  }

  /** The resolved style, for the placement pass (decision 1377). */
  ActStyle style() {
    return st;
  }

  /** Line height and ascent of the branch label font (spec 22.1: {@code LH(fl)}, {@code asc(fl)}). */
  double labelLineHeight() {
    return m.lineHeight(condLook.font());
  }

  double labelAscent() {
    return m.ascent(condLook.font());
  }

  /**
   * The laid-out text of a note (spec 22.1: note text {@code fn}, box {@code textW + 21} by {@code LH n + 10}). A line
   * indented beyond the note's common indentation is drawn that many blanks further right, and the offset counts for
   * the width (23.2: ACT-12-placement-notes-tall/indented-lines).
   */
  TextLayout noteText(Node.Note note) {
    // a blank line of a note block is a line holding one no-break space, as in class and sequence notes (corpus
    // medizininformatik-initiative MII-PRO-Terminologie-Entscheidungsbaum: one NBSP text, no textLength)
    String text = note.text();
    if (text.contains("\n")) {
      text = java.util.Arrays.stream(Regex.split(text, "\n", -1)).map(l -> l.isBlank() ? "\u00A0" : l)
          .collect(java.util.stream.Collectors.joining("\n"));
    }
    TextLayout tl = block(text, noteLook.font(), Align.LEFT);
    double[] lead = noteLeads(note);
    if (lead == null) {
      return tl;
    }
    // the runs of line i share the i-th distinct baseline; shift them when the lines map one to one
    java.util.TreeSet<Double> bases = new java.util.TreeSet<>();
    for (TextLayout.Text t : tl.texts()) {
      bases.add(Math.round(t.baseline() * 1000) / 1000.0);
    }
    if (bases.size() != lead.length) {
      return tl;
    }
    List<Double> order = new ArrayList<>(bases);
    List<TextLayout.Text> moved = new ArrayList<>();
    double w = tl.width();
    for (TextLayout.Text t : tl.texts()) {
      double dx = lead[order.indexOf(Math.round(t.baseline() * 1000) / 1000.0)];
      TextLayout.Text n = dx == 0 ? t
          : new TextLayout.Text(t.x() + dx, t.baseline(), t.text(), t.style(), t.font(), t.width(), t.iconTop(),
              t.cellBlank());
      moved.add(n);
      w = Math.max(w, n.x() + n.width());
    }
    return new TextLayout(w, tl.height(), moved, tl.rules(), tl.boxes(), tl.trees(), tl.bullets(), tl.grid());
  }

  /** Each line's indentation beyond the note's common one, as a width; null when no line is indented. */
  private double[] noteLeads(Node.Note note) {
    if (note.padded() == null || !note.padded().contains("\n")) {
      return null;
    }
    String[] ls = Regex.split(note.padded(), "\n", -1);
    double[] lead = new double[ls.length];
    boolean any = false;
    for (int k = 0; k < ls.length; k++) {
      String b = ls[k].substring(0, ls[k].length() - ls[k].stripLeading().length()).replace('\t', ' ');
      if (!b.isEmpty() && !ls[k].isBlank()) {
        lead[k] = m.width(b, noteLook.font());
        any = true;
      }
    }
    return any ? lead : null;
  }

  /**
   * How much wider than its drawn text a note is: trailing blanks of a multi-line note's lines count for its width
   * (corpus HL7/cgm flow: eight trailing blanks make the note 32.9 wider). Zero when no line ends in a blank.
   */
  double noteTrailing(Node.Note note, double textW) {
    if (note.padded() == null || note.padded().equals(note.text())) {
      return 0;
    }
    double w = 0;
    for (String line : Regex.split(note.padded(), "\n", -1)) {
      String core = line.stripTrailing();
      if (core.length() == line.length() || core.isEmpty()) {
        continue;
      }
      String body = core.stripLeading();
      double lead = m.width(core.substring(0, core.length() - body.length()).replace('\t', ' '), noteLook.font());
      double blanks = m.width(line.substring(core.length()).replace('\t', ' '), noteLook.font());
      w = Math.max(w, lead + block(body, noteLook.font(), Align.LEFT).width() + blanks);
    }
    return Math.max(0, w - textW);
  }

  /** Font sizes of action text, branch labels and condition text (12, 11 and 11 by default). */
  double[] fontSizes() {
    return new double[] {actionLook.font().size(), condLook.font().size(), hexLook.font().size()};
  }

  /**
   * {@code conditionEndStyle hline}, {@code shadowing} and a {@code conditionStyle} other
   * than {@code inside}: placements the model lacks.
   */
  boolean placementQuirks() {
    String cs = st.string("conditionstyle");
    return hline || shadow || cs != null && !cs.strip().equalsIgnoreCase("inside");
  }

  /** The edges drawn so far (lines and arrowheads). */
  List<Element> edgesDrawn() {
    return List.copyOf(edges);
  }

  /** Everything drawn so far: shapes first, then edges (the oracle's order). */
  List<Element> drawn() {
    List<Element> all = new ArrayList<>(shapes);
    all.addAll(edges);
    return all;
  }

  private void label(String raw, double x, double y, Node.EdgeStyle es) {
    TextLayout tl = label(raw);
    shapes.addAll(TextDrawing.draw(tl, x, y, condLook.fill(), m));
    bound(x, y, x + tl.width(), y + tl.height());
  }

  // ------------------------------------------------------------------------------------------------- actions

  /** The box of an action: its text and the shape it is drawn as. */
  final class Box {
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

  Box actionBox(Node.Action a) {
    Box b = boxes.get(a);
    if (b != null) {
      return b;
    }
    FontSpec font = actionLook.font();
    // DefaultTextAlignment center centres each line of an action in its box (spec 23.5)
    String ha = st.string("elementhorizontalalignment");
    if (ha == null) {
      ha = st.string("defaulttextalignment");
    }
    Align align = ha == null ? Align.LEFT : switch (ha.strip().toLowerCase(Locale.ROOT)) {
      case "center" -> Align.CENTER;
      case "right" -> Align.RIGHT;
      default -> Align.LEFT;
    };
    TextLayout tl = block(a.text(), font, align);
    String shape = shapeOf(a.stereotype());
    double pad = st.number("padding", 0);
    double w = tl.width() + 20 + 2 * pad;
    switch (shape) {
      case "input", "output" -> w = tl.width() + 30 + 2 * pad;
      default -> {
      }
    }
    w = Math.max(w, minWidth);
    double h = tl.height() + 20 + 2 * pad;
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

  void emitAction(Node.Action a, double ax, double y) {
    Box b = actionBox(a);
    double x = ax - b.w / 2;
    String ss = a.stereotype();
    Paint fill = st.classPaint("activitybackgroundcolor", ss, actionFill);
    Paint line = st.classPaint("activitybordercolor", ss, actionLine);
    Paint text = st.classPaint("activityfontcolor", ss, actionLook.fill());
    if (ss != null && ss.strip().startsWith("#")) {
      String[] parts = Regex.split(ss.strip(), ";");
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
      case "task" -> shapes.add(Rect.of(x, y, b.w, h, fill, stroke));
      case "procedure" -> {
        // a rectangle with an inner bar 5 inside each side (ACT-13/l)
        shapes.add(Rect.of(x, y, b.w, h, fill, stroke));
        shapes.add(new Line(x + 5, y, x + 5, y + h, stroke));
        shapes.add(new Line(x + b.w - 5, y, x + b.w - 5, y + h, stroke));
      }
      case "input" -> shapes.add(new Polygon(List.of(new Point(x, y), new Point(x + t + 30, y),
          new Point(x + t + 20, y + h / 2), new Point(x + t + 30, y + h), new Point(x, y + h)), fill, stroke));
      case "output" -> shapes.add(new Polygon(List.of(new Point(x, y), new Point(x + t + 20, y),
          new Point(x + t + 30, y + h / 2), new Point(x + t + 20, y + h), new Point(x, y + h)), fill, stroke));
      case "load" -> shapes.add(new Polygon(List.of(new Point(x, y), new Point(x + t + 10, y),
          new Point(x + t + 20, y + h), new Point(x + 10, y + h)), fill, stroke));
      case "save" -> shapes.add(new Polygon(List.of(new Point(x + 10, y), new Point(x + t + 20, y),
          new Point(x + t + 10, y + h), new Point(x, y + h)), fill, stroke));
      case "continuous" -> {
        // two open brackets whose points are the box edges; only the bracket wedges are filled (ACT-13/o)
        shapes.add(new PathShape(new PathData().moveTo(x + 5, y).lineTo(x, y + h / 2).lineTo(x + 5, y + h)
            .moveTo(x + b.w - 5, y).lineTo(x + b.w, y + h / 2).lineTo(x + b.w - 5, y + h), fill, stroke));
      }
      default -> shapes.add(Rect.rounded(x, y, b.w, h, round, round, fill, stroke));
    }
    if (shadow) {
      // the outline (the first shape of the action) casts the shadow; the procedure's inner bars do not
      int k = shapes.size() - ("procedure".equals(b.shape) ? 3 : 1);
      shapes.set(k, shade(shapes.get(k)));
    }
    double tp = st.number("padding", 0);
    shapes.addAll(TextDrawing.draw(b.text, x + 10 + tp, y + 10 + tp, text, m));
    shadeBound(x, y, x + b.w, y + h);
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
          : it.node instanceof Node.Stop sp ? new Size(stopR(sp), stopR(sp), 2 * stopR(sp), false)
          : it.node instanceof Node.Connector cn ? new Size(connectorHalf(cn), connectorHalf(cn), 20, true)
          : new Size(10, 10, 20, true);
      for (String side : List.of("left", "right")) {
        Stack stk = stack(it, side);
        if (stk != null) {
          double ext = own.r() + STACK_OFF + stk.w;
          if (side.equals("left")) {
            n.left = Math.max(n.left, ext);
          } else {
            n.right = Math.max(n.right, ext);
          }
          n.height = Math.max(n.height, stk.h);
        }
      }
      for (Node.Note note : it.notes) {
        if (stack(it, note.side()) != null) {
          continue;
        }
        TextLayout tl = block(note.text(), noteLook.font(), Align.LEFT);
        double w = tl.width() + 21;
        double h = tl.height() + 10;
        double off = note.floating() ? 10 : 20;
        double colHalf = note.floating() ? Math.max(own.r(), it.col) : own.r();
        if (note.side().equals("left")) {
          n.left = Math.max(n.left, (note.floating() ? colHalf : own.l()) + off + w);
        } else {
          n.right = Math.max(n.right, colHalf + off + w);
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
    double hl = it.node instanceof Node.Action a ? actionBox(a).w / 2 : it.node instanceof Node.Stop sp ? stopR(sp)
        : it.node instanceof Node.Connector cn ? connectorHalf(cn) : 10;
    double cy = y + s.h() / 2;
    double rightUsed = 0;
    double leftUsed = 0;
    Stack leftStack = stack(it, "left");
    Stack rightStack = stack(it, "right");
    double leftTop = leftStack == null ? 0 : cy - leftStack.h / 2 + STACK_GAP / 2;
    double rightTop = rightStack == null ? 0 : cy - rightStack.h / 2 + STACK_GAP / 2;
    for (Node.Note note : it.notes) {
      TextLayout tl = block(note.text(), noteLook.font(), Align.LEFT);
      double w = tl.width() + 21;
      double h = tl.height() + 10;
      double off = note.floating() ? 10 : 20;
      boolean left = note.side().equals("left");
      Stack stk = left ? leftStack : rightStack;
      double base = note.floating() ? Math.max(hl, it.col) : hl;
      double x = left ? ax - base - leftUsed - off - w : ax + base + rightUsed + off;
      double top = cy - h / 2;
      boolean tail = !note.floating();
      if (stk != null) {
        // stacked notes: one column, each centred in it, without a tail
        x = left ? ax - hl - STACK_OFF - stk.w + (stk.w - w) / 2 : ax + hl + STACK_OFF + (stk.w - w) / 2;
        if (left) {
          top = leftTop;
          leftTop += h + STACK_GAP;
        } else {
          top = rightTop;
          rightTop += h + STACK_GAP;
        }
        tail = false;
      }
      drawNote(note, tl, x, top, w, h, cy, left, tail);
      // the canvas reaches 20 beyond a note's right edge (19 beyond other shapes), 30 beyond a stack (ACT-12/m)
      bound(x, top, x + w + 1 + (stk != null && !left ? STACK_OFF : 0), top + h);
      if (stk == null) {
        if (left) {
          leftUsed += w + 10;
        } else {
          rightUsed += w + 10;
        }
      }
    }
  }

  /**
   * Draws one note: its folded box at {@code (x, top)}, {@code w} by {@code h}, with a pointer towards {@code cy} on
   * the element side when {@code tail}, and its text.
   */
  void drawNote(Node.Note note, TextLayout tl, double x, double top, double w, double h, double cy, boolean left,
      boolean tail) {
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
      if (!tail) {
        p.lineTo(x, bottom).lineTo(x + w, bottom);
      } else {
        p.lineTo(x, cy - 4).lineTo(x - 20, cy).lineTo(x, cy + 4).lineTo(x, bottom).arcTo(0, 0, 0, false, false, x, bottom)
            .lineTo(x + w, bottom).arcTo(0, 0, 0, false, false, x + w, bottom);
      }
      p.lineTo(x + w, top + 10).lineTo(x + w - 10, top).lineTo(x, top);
    } else {
      p.moveTo(x, top).lineTo(x, bottom).lineTo(x + w, bottom);
      if (tail) {
        double up = Math.max(cy - 4, top + 10);
        p.lineTo(x + w, up + 8).lineTo(x + w + 20, cy).lineTo(x + w, up);
      }
      p.lineTo(x + w, top + 10).lineTo(x + w - 10, top).lineTo(x, top);
    }
    shapes.add(new PathShape(p, fill, stroke));
    shapes.add(new PathShape(new PathData().moveTo(x + w - 10, top).lineTo(x + w - 10, top + 10)
        .lineTo(x + w, top + 10).lineTo(x + w - 10, top), fill, stroke));
    shapes.addAll(TextDrawing.draw(tl, x + 6, top + 5, noteLook.fill(), m));
  }

  /** Stacked notes start 10 beside the element, keep 20 between them, and 10 above and below the stack (ACT-12/m). */
  private static final double STACK_OFF = 10;
  private static final double STACK_GAP = 20;

  /** Two or more notes on one side of an element: their column width and height including its margins. */
  private record Stack(double w, double h) {
  }

  private Stack stack(Item it, String side) {
    double w = 0;
    double h = 0;
    int count = 0;
    for (Node.Note note : it.notes) {
      if (note.side().equals(side)) {
        TextLayout tl = block(note.text(), noteLook.font(), Align.LEFT);
        w = Math.max(w, tl.width() + 21);
        h += tl.height() + 10;
        count++;
      }
    }
    return count < 2 ? null : new Stack(w, h + STACK_GAP * count);
  }

  // ------------------------------------------------------------------------------------------------- if

  /** A condition hexagon: its text and size. */
  final class Hex {
    final TextLayout text;
    final double w;
    final double h;

    Hex(String cond) {
      this(cond, HEX_MIN);
    }

    Hex(String cond, double minW) {
      this.text = cond == null || cond.isEmpty() ? new TextLayout(0, 0, List.of(), List.of(), List.of())
          : TextBlockLayout.layout(CreoleParser.parseLabel(cond), m, LayoutOptions.of(hexLook.font(), centred()
              ? Align.CENTER : Align.LEFT));
      double pad = st.number("padding", 0);
      this.w = text.width() == 0 ? 24 : Math.max(text.width() + 24 + 2 * pad, minW);
      // a style Padding adds 2P to a multi-line hexagon (spec 23.5: center-padding 29.910)
      this.h = Math.max(24, text.height() + (text.height() > 0 ? 2 * pad : 0));
    }
  }

  /** {@code skinparam DefaultTextAlignment center}: hexagon lines are centred on the axis (spec 23.5). */
  private boolean centred() {
    String a = st.string("defaulttextalignment");
    return a != null && a.strip().equalsIgnoreCase("center");
  }

  /** {@code skinparam Padding} (spec 23.5; 0 by default). */
  double padding() {
    return st.number("padding", 0);
  }

  private final Map<Object, Hex> hexes = new IdentityHashMap<>();

  Hex hex(Object key, String cond) {
    return hexes.computeIfAbsent(key, k -> new Hex(cond));
  }

  void emitHex(Hex hx, double x, double y) {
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

  void emitDiamond(double cx, double cy) {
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

  private static final double SIDE_GAP = 25.747;

  private static boolean endsDetached(List<Item> f) {
    return !f.isEmpty() && f.get(f.size() - 1).node instanceof Node.Detach;
  }

  /** A first branch ended by detach or kill is drawn beside the decision, the other branch runs straight down. */
  private boolean sideBranch(Node.If n) {
    List<Node.Branch> bs = n.branches();
    return bs.size() == 2 && n.hasElse() && effectiveBranches(n).size() == 2 && endsDetached(flow(bs.get(0).body()))
        && !endsDetached(flow(bs.get(1).body())) && !flow(bs.get(0).body()).isEmpty();
  }

  /**
   * A last (else) branch ended by detach or kill beside an open first branch is drawn right of the decision, 49.026
   * from its tip; the decision sits 6 right of the open branch's axis (corpus workflow-basic, decision 0330).
   */
  private boolean sideElse(Node.If n) {
    List<Node.Branch> bs = n.branches();
    return bs.size() == 2 && n.hasElse() && effectiveBranches(n).size() == 2 && endsDetached(flow(bs.get(1).body())) && !endsDetached(flow(bs.get(0).body()))
        && !flow(bs.get(1).body()).isEmpty() && !flow(bs.get(0).body()).isEmpty();
  }

  private static final double ELSE_SIDE_GAP = 49.026;
  private static final double ELSE_SHIFT = 6;

  /** An if whose then-branch is empty and whose else-branch is not behaves like an if without else. */
  private List<Node.Branch> effectiveBranches(Node.If n) {
    List<Node.Branch> bs = n.branches();
    if (bs.size() == 2 && n.hasElse() && flow(bs.get(0).body()).isEmpty() && !flow(bs.get(1).body()).isEmpty()) {
      return List.of(bs.get(1));
    }
    if (emptyElse(n)) {
      return List.of(bs.get(0));
    }
    return bs;
  }

  /**
   * An explicit {@code else} with nothing in it: the decision is drawn as one without else, but the empty path leaves
   * from the left tip and carries the else label there (use-case-14-impfcheck-patient, decision 0340).
   */
  private boolean emptyElse(Node.If n) {
    List<Node.Branch> bs = n.branches();
    return bs.size() == 2 && n.hasElse() && !bs.get(0).body().isEmpty() && bs.get(1).body().isEmpty()
        && !flow(bs.get(0).body()).isEmpty() && flow(bs.get(1).body()).isEmpty();
  }

  /**
   * Distance of the empty path of {@link #emptyElse} left of the decision's axis: 10 left of the branch column or
   * 19.2 left of the tip, whichever is further (patient-fr and patient-de; empirical fit of two files).
   */
  private double emptyElsePath(Hex hx, Size b) {
    return Math.max(hx.w / 2 + 19.2, b.l() + 10);
  }

  private String emptyThenLabel(Node.If n) {
    return effectiveBranches(n).size() == 1 && n.branches().size() == 2 && !emptyElse(n) ? n.branches().get(0).label()
        : null;
  }

  private final java.util.Set<Object> alignedRanks = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

  private static boolean rankSimple(Item i) {
    return i.node instanceof Node.Action && i.lead == 0 && i.arrow == null && i.extraGap == 0;
  }

  /**
   * Elements at the same position in two sibling branches share a rank: the later one starts 20 below the taller
   * element of the earlier rank (use-case-14-impfcheck-arzt-de: the shorter branch's second action is 14.13 lower;
   * decision 0340, empirical, only for plain actions).
   */
  private void alignRanks(List<Item> f1, List<Item> f2) {
    if (!alignedRanks.add(f1)) {
      return;
    }
    int n = Math.max(f1.size(), f2.size());
    if (n < 2 || f1.isEmpty() || f2.isEmpty() || !rankSimple(f1.get(0)) || !rankSimple(f2.get(0))) {
      return;
    }
    double b1 = measureItem(f1.get(0)).h();
    double b2 = measureItem(f2.get(0)).h();
    for (int i = 1; i < n; i++) {
      Item a = i < f1.size() ? f1.get(i) : null;
      Item b = i < f2.size() ? f2.get(i) : null;
      if (a != null && !rankSimple(a) || b != null && !rankSimple(b)) {
        return;
      }
      // a branch that has already ended still holds its rank: the next rank starts 20 below it
      double t1 = b1 + (a != null ? gapBefore(f1, i, a) : GAP);
      double t2 = b2 + (b != null ? gapBefore(f2, i, b) : GAP);
      double t = Math.max(a != null || i - 1 < f1.size() ? t1 : 0, b != null || i - 1 < f2.size() ? t2 : 0);
      if (a != null) {
        a.extraGap += t - t1;
        b1 = t + measureItem(a).h();
      }
      if (b != null) {
        b.extraGap += t - t2;
        b2 = t + measureItem(b).h();
      }
    }
  }

  /** How far apart the two branch lanes of {@code n} are (the distance between their axes). */
  private double branchSpread(Node.If n) {
    Hex hx = hex(n, n.branches().get(0).condition());
    List<Node.Branch> bs = n.branches();
    Size b1 = measureFlow(flow(bs.get(0).body()));
    Size b2 = measureFlow(flow(bs.get(1).body()));
    return Math.max(Math.max(hx.w, 30) + 20, b1.r() + b2.l() + 20);
  }

  /**
   * The inner decision when the then branch of {@code outer} is that one decision alone (a two-branch decision with an
   * else), else null.
   */
  private Node.If loneInnerIf(Node.If outer) {
    List<Item> f = flow(outer.branches().get(0).body());
    if (f.size() == 1 && f.get(0).node instanceof Node.If in && plainTwoBranch(in)) {
      return in;
    }
    return null;
  }

  /**
   * Spec activity 16d, nested decision: the else lane of the outer decision is at least 60 right of the inner else
   * lane's axis and 0.85 further than the label alone needs; once the inner else label is wider than 71.2 the lane
   * moves back left by half the surplus, at most 10.84, while the decision keeps the place the unmoved lane gives it.
   * Returns {spread, pull}, or null when the then branch is not a lone decision.
   */
  private double[] nestedThenSpread(Node.If outer, double spread) {
    Node.If in = loneInnerIf(outer);
    if (in == null) {
      return null;
    }
    double wide = spread + 0.85;
    double floor = branchSpread(in) / 2 + 60;
    double pull = 0;
    if (in.branches().get(1).label() != null) {
      double w = label(in.branches().get(1).label()).width();
      pull = Math.min(Math.max((w - 71.2) / 2, 0), 10.84);
    }
    return new double[] {Math.max(wide, floor), pull};
  }

  private Size measureIf(Item it, Node.If n) {
    Hex hx = hex(n, n.branches().get(0).condition());
    List<Node.Branch> bs = effectiveBranches(n);
    if (bs.size() == 2 && n.hasElse() && !sideBranch(n) && !sideElse(n)) {
      alignRanks(flow(bs.get(0).body()), flow(bs.get(1).body()));
    }
    double hh = hx.h;
    if (sideBranch(n)) {
      Size side = measureFlow(flow(bs.get(0).body()));
      Size main = measureFlow(flow(bs.get(1).body()));
      double firstGap = bs.get(1).label() != null ? 24.478 : GAP;
      double l = Math.max(hx.w / 2 + 9, main.l());
      double r = Math.max(Math.max(hx.w / 2 + SIDE_GAP + side.l() + side.r(), main.r()), hx.w / 2 + 12 + 15);
      return new Size(l, r, hh + firstGap + main.h(), main.open());
    }
    if (sideElse(n)) {
      Size main = measureFlow(flow(bs.get(0).body()));
      Size side = measureFlow(flow(bs.get(1).body()));
      double firstGap = (bs.get(0).label() != null ? 24.478 : GAP) + st.number("padding", 0);
      double l = Math.max(hx.w / 2 - ELSE_SHIFT + 9, main.l());
      double r = Math.max(Math.max(hx.w / 2 + ELSE_SHIFT + ELSE_SIDE_GAP + side.l() + side.r(), main.r()),
          hx.w / 2 + ELSE_SHIFT + 12 + 15);
      return new Size(l, r, hh + firstGap + main.h(), main.open());
    }
    if (bs.size() == 2 && n.hasElse()) {
      Size b1 = measureFlow(flow(bs.get(0).body()));
      Size b2 = measureFlow(flow(bs.get(1).body()));
      double s = Math.max(Math.max(hx.w, 30) + 20, b1.r() + b2.l() + 20);
      double pull = 0;
      if (!laneDiagram && !n.branches().get(0).body().isEmpty()) {
        double[] np = nestedThenSpread(n, s);
        if (np != null) {
          s = np[0];
          pull = np[1];
        }
      }
      double lw = bs.get(0).label() == null ? 0 : label(bs.get(0).label()).width();
      double rw = bs.get(1).label() == null ? 0 : label(bs.get(1).label()).width();
      // a left label wider than the body reaches 1 closer to the canvas edge than a shape (ACT-10/l)
      double l = Math.max(Math.max(hx.w / 2 + lw - 1, hx.w / 2), s / 2 + b1.l());
      double r = Math.max(Math.max(hx.w / 2 + rw, hx.w / 2), s / 2 - pull + b2.r() + 2);
      boolean any = b1.open() || b2.open();
      boolean wide = laneDiagram && branchesChangeLane(n);
      double h = hh + (wide ? 20 : 10) + Math.max(b1.h(), b2.h()) + (wide && !(b1.open() != b2.open()) ? 4 : 0);
      if (b1.open() != b2.open() && !hline) {
        h += 5;
      } else if (any) {
        // hline: the branches meet on a line 18 below the lower branch, and the flow leaves from it (ACT-15/w)
        h += hline ? 18 : 30;
      }
      return new Size(l, r, h, any);
    }
    if (bs.size() == 1) {
      Size b = measureFlow(flow(bs.get(0).body()));
      double firstGap = bs.get(0).label() != null ? 24.478 : GAP;
      double l = Math.max(hx.w / 2 + 9, b.l());
      double r = Math.max(hx.w / 2 + 12 + 15, b.r());
      if (emptyElse(n)) {
        l = Math.max(hx.w / 2 + 12 + 15, emptyElsePath(hx, b));
        r = Math.max(hx.w / 2 + 9, b.r());
      }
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
        // the gap to the next lane is 20 when its decision hexagon is the second element and 10 when its action box is
        // (spec activity 16d)
        double prevHex = c.hexes.get(i - 1).w / 2;
        double prevBody = c.bodies.get(i - 1).r();
        double d = Math.max(Math.max(prevHex + hx.w / 2 + 20, prevBody + hx.w / 2 + 20),
            Math.max(prevHex + b.l() + 10, prevBody + b.l() + 10));
        axis += d;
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
      // the else action starts 10 right of the else label, which follows the last hexagon's tip, and 10 right of the
      // last branch's action (spec activity 16d)
      String elseLabel = bs.get(bs.size() - 1).label();
      double labelW = elseLabel == null ? 0 : label(elseLabel).width();
      // and 10 right of the label of the last branch, which starts 4 right of its axis (ACT-03-if/c)
      String thenLabel = bs.get(conds - 1).label();
      double thenW = thenLabel == null ? 0 : label(thenLabel).width();
      c.elseAxis = Math.max(Math.max(lastTip + labelW + 10 + e.l(), axis + c.bodies.get(conds - 1).r() + 10 + e.l()),
          thenLabel == null ? 0 : axis + 4 + thenW + 10 + e.l());
      rb = Math.max(rb, c.elseAxis + e.r());
      maxBottom = Math.max(maxBottom, hexH + 29.478 + e.h());
    } else {
      rb = Math.max(rb, axis + c.hexes.get(conds - 1).w / 2 + 12 + 15);
    }
    rb += n.hasElse() ? 16.698 : 0;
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
    List<Node.Branch> bs = effectiveBranches(n);
    double hh = hx.h;
    double hl = ax - hx.w / 2;
    double mid = y + hh / 2;
    if (sideBranch(n)) {
      List<Item> fs = flow(bs.get(0).body());
      List<Item> fm = flow(bs.get(1).body());
      Size side = measureFlow(fs);
      double firstGap = bs.get(1).label() != null ? 24.478 : GAP;
      emitHex(hx, hl, y);
      double top = y + hh + firstGap;
      edgeDown(ax, y + hh, top, firstEdge(fm));
      if (bs.get(1).label() != null) {
        branchLabel(bs.get(1).label(), ax + 4, y + hh + 10.635, false);
      }
      emitFlow(fm, ax, top, false);
      double tip = hl + hx.w;
      double sax = tip + SIDE_GAP + side.l();
      double stop = mid - firstHeight(fs) / 2;
      branchLabel(bs.get(0).label(), tip, y + hh / 2 - 2.32, false);
      edgeLine(tip, mid, sax - side.l(), mid, Node.EdgeStyle.PLAIN);
      head(sax - side.l(), mid, 1, 0);
      emitFlow(fs, sax, stop, false);
      return;
    }
    if (sideElse(n)) {
      List<Item> fm = flow(bs.get(0).body());
      List<Item> fs = flow(bs.get(1).body());
      Size side = measureFlow(fs);
      double firstGap = (bs.get(0).label() != null ? 24.478 : GAP) + st.number("padding", 0);
      double hc = ax + ELSE_SHIFT;
      double hl2 = hc - hx.w / 2;
      emitHex(hx, hl2, y);
      double top = y + hh + firstGap;
      edgeDown(ax, y + hh, top, firstEdge(fm));
      if (bs.get(0).label() != null) {
        branchLabel(bs.get(0).label(), hc, y + hh + 10.635, false);
      }
      emitFlow(fm, ax, top, false);
      double tip = hl2 + hx.w;
      double sx = tip + ELSE_SIDE_GAP;
      double stop = mid - firstHeight(fs) / 2;
      branchLabel(bs.get(1).label(), tip, y + hh / 2 - 2.32, false);
      edgeLine(tip, mid, sx, mid, Node.EdgeStyle.PLAIN);
      head(sx, mid, 1, 0);
      emitFlow(fs, sx + side.l(), stop, false);
      return;
    }
    if (bs.size() == 2 && n.hasElse()) {
      List<Item> f1 = flow(bs.get(0).body());
      List<Item> f2 = flow(bs.get(1).body());
      Size b1 = measureFlow(f1);
      Size b2 = measureFlow(f2);
      double s = Math.max(Math.max(hx.w, 30) + 20, b1.r() + b2.l() + 20);
      double pull = 0;
      if (!laneDiagram && !n.branches().get(0).body().isEmpty()) {
        double[] np = nestedThenSpread(n, s);
        if (np != null) {
          s = np[0];
          pull = np[1];
        }
      }
      double c1 = ax - s / 2;
      double c2 = ax + s / 2 - pull;
      emitHex(hx, hl, y);
      // a decision whose branches change lane gives them more room (ACT-08/f); one inside its lane does not (spec 23.9:
      // corpus sf-activity, branch tops at hexagon bottom + 10)
      boolean wide = laneDiagram && branchesChangeLane(n);
      double top = y + hh + (wide ? 20 : 10);
      branchLabel(bs.get(0).label(), hl, y + hh / 2 - 2.32, true);
      branchLabel(bs.get(1).label(), hl + hx.w, y + hh / 2 - 2.32, false);
      emitFlow(f1, c1, top, false);
      emitFlow(f2, c2, top, false);
      Node.EdgeStyle e1 = firstEdge(f1);
      Node.EdgeStyle e2 = firstEdge(f2);
      double bottom1 = top + b1.h();
      double bottom2 = top + b2.h();
      // in swimlanes a branch may start in, or move to, another lane: its edges meet its elements there (ACT-08/f)
      double in1 = f1.isEmpty() ? c1 : laneX(firstDrawn(f1), c1);
      double in2 = f2.isEmpty() ? c2 : laneX(firstDrawn(f2), c2);
      edgeElbowH(hl, mid, in1, top, e1, true);
      edgeElbowH(hl + hx.w, mid, in2, top, e2, true);
      double out1 = f1.isEmpty() ? c1 : laneX(lastDrawn(f1), c1);
      double out2 = f2.isEmpty() ? c2 : laneX(lastDrawn(f2), c2);
      if (Math.abs(out1 - in1) > 0.01 && b1.open()) {
        // a branch that changed lanes comes back 4 below its end and runs down 4 inside its own column (ACT-08/f)
        edgeLine(out1, bottom1, out1, bottom1 + 4, Node.EdgeStyle.PLAIN);
        edgeLine(out1, bottom1 + 4, in1 + 4, bottom1 + 4, Node.EdgeStyle.PLAIN);
        out1 = in1 + 4;
      } else {
        out1 = in1;
      }
      if (Math.abs(out2 - in2) > 0.01 && b2.open()) {
        edgeLine(out2, bottom2, out2, bottom2 + 4, Node.EdgeStyle.PLAIN);
        edgeLine(out2, bottom2 + 4, in2 - 4, bottom2 + 4, Node.EdgeStyle.PLAIN);
        out2 = in2 - 4;
      } else {
        out2 = in2;
      }
      double from1 = Math.abs(out1 - in1) > 0.01 ? bottom1 + 4 : bottom1;
      double from2 = Math.abs(out2 - in2) > 0.01 ? bottom2 + 4 : bottom2;
      c1 = out1;
      c2 = out2;
      double jt = Math.max(bottom1, bottom2) + (wide ? 10 : 6);
      boolean any = b1.open() || b2.open();
      if (b1.open() != b2.open() && !hline) {
        // one branch ends (stop, kill, detach): no join diamond, the open branch bends to the axis 5 below the lower end
        double jb = Math.max(bottom1, bottom2) + 5;
        if (b1.open()) {
          edgeLine(c1, from1, c1, jb, Node.EdgeStyle.PLAIN);
          edgeLine(c1, jb, ax, jb, Node.EdgeStyle.PLAIN);
        } else {
          edgeLine(c2, from2, c2, jb, Node.EdgeStyle.PLAIN);
          edgeLine(c2, jb, ax, jb, Node.EdgeStyle.PLAIN);
        }
      } else if (any && !hline) {
        double jc = jt + 12;
        emitDiamond(ax, jc);
        if (b1.open()) {
          edgeElbowJoin(c1, from1, jc, ax - 12);
        }
        if (b2.open()) {
          edgeElbowJoin(c2, from2, jc, ax + 12);
        }
      } else if (any) {
        double jc = Math.max(bottom1, bottom2) + 18;
        if (b1.open()) {
          edgeDown(c1, from1, jc, Node.EdgeStyle.PLAIN);
        }
        if (b2.open()) {
          edgeDown(c2, from2, jc, Node.EdgeStyle.PLAIN);
        }
        edgeLine(c1, jc, c2, jc, Node.EdgeStyle.PLAIN);
      }
      return;
    }
    if (bs.size() == 1) {
      List<Item> f = flow(bs.get(0).body());
      Size b = measureFlow(f);
      double firstGap = bs.get(0).label() != null ? 24.478 : GAP;
      double top = y + hh + firstGap;
      Node.EdgeStyle es = firstEdge(f);
      int labelsFrom = shapes.size();
      if (!es.hidden() && !f.isEmpty()) {
        edgeDown(ax, y + hh, top, es);
      }
      if (bs.get(0).label() != null) {
        branchLabel(bs.get(0).label(), ax + 4, y + hh + 10.635, false);
      }
      if (emptyThenLabel(n) != null) {
        branchLabel(emptyThenLabel(n), hl + hx.w, mid - 2.32, false);
      }
      // the oracle draws the branch before the decision when there is no else (decision 0340)
      int labelShapes = shapes.size();
      emitFlow(f, ax, top, false);
      List<Element> flowShapes = new ArrayList<>(shapes.subList(labelShapes, shapes.size()));
      shapes.subList(labelShapes, shapes.size()).clear();
      List<Element> labels = new ArrayList<>(shapes.subList(labelsFrom, shapes.size()));
      shapes.subList(labelsFrom, shapes.size()).clear();
      shapes.addAll(flowShapes);
      emitHex(hx, hl, y);
      shapes.addAll(labels);
      double bottom = top + b.h();
      if (emptyElse(n) && !hline) {
        branchLabel(n.branches().get(1).label(), hl, mid - 2.32, true);
        double xl = ax - emptyElsePath(hx, b);
        double jt2 = bottom + GAP;
        double jc2 = jt2 + 12;
        emitDiamond(ax, jc2);
        if (b.open()) {
          edgeDown(ax, bottom, jt2, Node.EdgeStyle.PLAIN);
        }
        edgeLine(hl, mid, xl, mid, Node.EdgeStyle.PLAIN);
        edgeLine(xl, mid, xl, jc2, Node.EdgeStyle.PLAIN);
        edgeHoriz(xl, jc2, ax - 12);
        return;
      }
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

  private double firstHeight(List<Item> f) {
    for (Item i : f) {
      if (!terminal(i.node)) {
        return measureItem(i).h();
      }
    }
    return 0;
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

  /** The action drawn for {@code backward}; the last one wins. */
  private static Node.Action lastBackward(List<Node> backward) {
    for (int i = backward.size() - 1; i >= 0; i--) {
      if (backward.get(i) instanceof Node.Action a) {
        return a;
      }
    }
    return null;
  }

  private double whileFirstGap(Node.While n, List<Item> f) {
    boolean pair = f.size() >= 2 && f.get(0).node instanceof Node.Action && f.get(1).node instanceof Node.Action;
    if (n.label() != null) {
      return pair ? 32.135 : 36.955;
    }
    return lastBackward(n.backward()) != null ? 22 : GAP;
  }

  /**
   * Distance from the axis to the exit line left of a while: 12 left of the hexagon's tip, or 13 left of what the body
   * takes on the left (a nested while and its own exit line, ACT-06/f).
   */
  private double whileExit(Node.While n) {
    Hex hx = hex(n, n.condition());
    return Math.max(hx.w / 2 + 12, measureFlow(flow(n.body())).l() + 13);
  }

  /** Distance from the axis to the loop-back line right of a while: 12 right of the tip or of the body's own lines. */
  private double whileXb(Node.While n) {
    Hex hx = hex(n, n.condition());
    double r = 0;
    for (Item i : flow(n.body())) {
      if (i.node instanceof Node.While w) {
        r = Math.max(r, whileBreaks(w) ? measureItem(i).r() : whileXb(w));
      } else if (i.node instanceof Node.Repeat rp) {
        r = Math.max(r, repeatXb(rp) + 6);
      } else if (!terminal(i.node)) {
        r = Math.max(r, measureItem(i).r());
      }
    }
    return Math.max(hx.w / 2 + 12, r + 12);
  }

  /** A while whose open body ends with {@code break}: it leaves into the exit line, no loop-back (ACT-06/g). */
  private boolean whileBreaks(Node.While n) {
    return endsWithBreak(n.body()) && lastBackward(n.backward()) == null && measureFlow(flow(n.body())).open();
  }

  /** The body ends with an open nested while whose exit line runs on as this loop's loop-back line (ACT-06/f). */
  private boolean nestedTail(List<Item> f) {
    if (f.isEmpty()) {
      return false;
    }
    Item last = f.get(f.size() - 1);
    return last.node instanceof Node.While w && !last.absorbedStop && !whileBreaks(w) && measureItem(last).open();
  }

  private Size measureWhile(Item it, Node.While n) {
    Hex hx = hex(n, n.condition());
    loopGap.put(flow(n.body()), n.label() != null ? 29.022 : 27.5);
    Size b = measureFlow(flow(n.body()));
    Node.Action back = lastBackward(n.backward());
    double firstGap = whileFirstGap(n, flow(n.body()));
    double l = whileExit(n) + 12;
    boolean brk = whileBreaks(n);
    // a nested loop's loop-back line stays inside the room the inner loop already reserves (ACT-06/f: canvas 169)
    double r = Math.max(b.r(), hx.w / 2 + (brk ? 11 : 12 + 15));
    double tail = (nestedTail(flow(n.body())) ? -10 : 0) + (brk ? 1 : 0);
    double h;
    if (it.absorbedStop) {
      h = hx.h + firstGap + b.h() + 22 + tail + (back != null ? 1 : 0);
      return new Size(l, r, h, false);
    }
    h = hx.h + firstGap + b.h() + 22 + tail;
    if (back != null) {
      r = Math.max(r, hx.w / 2 + 12 + actionBox(back).w);
    }
    return new Size(l + 1, r, h, true);
  }

  private void emitWhile(Item it, Node.While n, double ax, double y) {
    Hex hx = hex(n, n.condition());
    List<Item> f = flow(n.body());
    measureWhile(it, n);
    Size b = measureFlow(f);
    Node.Action back = lastBackward(n.backward());
    double firstGap = whileFirstGap(n, f);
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
    boolean tail = nestedTail(f);
    boolean brk = whileBreaks(n);
    double yb = bottom + (tail ? 0 : 10);
    double xb = ax + whileXb(n);
    double exitOff = whileExit(n);
    if (brk) {
      // break: down 14 and left into the exit line; nothing loops back (ACT-06/g)
      double ex = it.absorbedStop ? ax - exitOff + 1 : ax - exitOff;
      edgeLine(ax, bottom, ax, bottom + 14, Node.EdgeStyle.PLAIN);
      edgeHoriz(ax, bottom + 14, ex);
    } else if (back != null) {
      Box bb = actionBox(back);
      double bax = hl + hx.w + 12 + bb.w / 2;
      double by = y + hx.h + 10;
      emitAction(back, bax, by);
      if (b.open()) {
        edgeLine(ax, bottom, ax, yb, Node.EdgeStyle.PLAIN);
        edgeLine(ax, yb, bax, yb, Node.EdgeStyle.PLAIN);
      }
      edgeLine(bax, by + bb.h, bax, yb, Node.EdgeStyle.PLAIN);
      edgeLine(bax, mid, bax, by, Node.EdgeStyle.PLAIN);
      edgeLine(bax, mid, hl + hx.w, mid, Node.EdgeStyle.PLAIN);
      head(hl + hx.w, mid, -1, 0);
    } else if (b.open()) {
      if (!tail) {
        edgeLine(ax, bottom, ax, yb, Node.EdgeStyle.PLAIN);
      }
      edgeLine(ax, yb, xb, yb, Node.EdgeStyle.PLAIN);
      edgeLine(xb, mid, xb, yb, Node.EdgeStyle.PLAIN);
      // the loop-back line carries an upward arrowhead halfway (ACT-06/a-d), unless it continues the exit line of a
      // nested while that ends the body (ACT-06/f)
      if (!tail) {
        head(xb, (mid + yb) / 2, 0, -1);
      }
      edgeLine(xb, mid, hl + hx.w, mid, Node.EdgeStyle.PLAIN);
      head(hl + hx.w, mid, -1, 0);
    }
    if (n.exitLabel() != null) {
      branchLabel(n.exitLabel(), hl, y + hx.h / 2 - 2.32, true);
    }
    if (it.absorbedStop) {
      double ex = ax - exitOff + 1;
      double ringTop = y + hx.h + (n.label() != null ? 24 : back != null ? 22 : 20);
      edgeLine(hl, mid, ex, mid, Node.EdgeStyle.PLAIN);
      edgeDown(ex, mid, ringTop, Node.EdgeStyle.PLAIN);
      emitStop(it.absorbed, ex, ringTop);
      return;
    }
    double ex = ax - exitOff;
    double ye = brk ? bottom + 23 : yb + 12;
    edgeLine(hl, mid, ex, mid, Node.EdgeStyle.PLAIN);
    edgeLine(ex, mid, ex, ye, Node.EdgeStyle.PLAIN);
    // the exit line beside the body carries a downward arrowhead halfway (ACT-06/c, f)
    head(ex, (mid + ye) / 2, 0, 1);
    edgeLine(ex, ye, ax, ye, Node.EdgeStyle.PLAIN);
  }

  // ------------------------------------------------------------------------------------------------- repeat

  /** Right extent of a flow counting a nested repeat's return line (plus its arrowhead half width). */
  private double edgeRight(List<Item> items) {
    double r = 0;
    for (Item it : items) {
      if (it.node instanceof Node.Repeat rp) {
        r = Math.max(r, repeatXb(rp) + 6);
      } else if (it.node instanceof Node.If fi) {
        r = Math.max(r, measureItem(it).r() + extraRight(fi));
      } else if (!terminal(it.node)) {
        r = Math.max(r, measureItem(it).r());
      }
      // the return line passes right of the body's notes too (ACT-12/s)
      r = Math.max(r, notesOf(it).right);
    }
    return r;
  }

  /** Distance from the axis to the vertical return line of a repeat. */
  private double repeatXb(Node.Repeat n) {
    Hex hx = hex(n, n.hasCondition() ? n.condition() : null);
    double tip = (n.hasCondition() ? hx.w : 24) / 2;
    double open = n.first() != null ? actionBox(n.first()).w / 2 : 0;
    double base = Math.max(tip, open) + (n.hasCondition() ? 12 : 14.14);
    return Math.max(base, edgeRight(flow(n.body())) + 12);
  }

  /** True when the last statement of a loop body is {@code break}: the body then leaves the loop instead of closing it. */
  private static boolean endsWithBreak(List<Node> body) {
    for (int i = body.size() - 1; i >= 0; i--) {
      Node x = body.get(i);
      if (x instanceof Node.Break) {
        return true;
      }
      if (!(x instanceof Node.Note || x instanceof Node.Arrow)) {
        return false;
      }
    }
    return false;
  }

  /** The break path leaves the body 15.433 below its last element; the condition is 0.433 lower than usual (ACT-05/k). */
  private static final double BREAK_DROP = 15.433;
  private static final double BREAK_EXTRA = 0.433;

  /** Vertical space between the bottom of a repeat body and its closing condition. */
  private double repeatHexGap(Node.Repeat n, List<Item> f, Size b) {
    if (f.isEmpty()) {
      return GAP;
    }
    if (endsWithBreak(n.body()) && b.open()) {
      return GAP + BREAK_EXTRA;
    }
    // a body closed by stop keeps 10 to the condition, as after any stop (ACT-05/g)
    return b.open() ? GAP : 10;
  }

  /** Gap constants for consecutive actions inside a loop body, keyed by the body flow. */
  private final Map<Object, Double> loopGap = new IdentityHashMap<>();

  private Size measureRepeat(Node.Repeat n) {
    Hex hx = hex(n, n.hasCondition() ? n.condition() : null);
    loopGap.put(flow(n.body()), 27.5 - ((n.hasCondition() ? hx.h : 24) - 24) / 4);
    Size b = measureFlow(flow(n.body()));
    double openH = n.first() != null ? actionBox(n.first()).h : 24;
    double openHalf = n.first() != null ? actionBox(n.first()).w / 2 : 12;
    double hexW = n.hasCondition() ? hx.w : 24;
    double hexH = n.hasCondition() ? hx.h : 24;
    double h = openH + GAP + b.h() + repeatHexGap(n, flow(n.body()), b) + hexH + (n.backward().isEmpty() ? 0 : 10);
    if (endsWithBreak(n.body()) && b.open()) {
      // the merge diamond where the break path rejoins the exit, 20 below the condition
      h += GAP + 24;
    }
    double l = Math.max(Math.max(hexW / 2 + 9, b.l()), openHalf);
    double r = Math.max(b.r(), repeatXb(n) + 12);
    Node.Action back = lastBackward(n.backward());
    if (back != null) {
      r = Math.max(r, hexW / 2 + (n.label() != null ? 24 : 10) + actionBox(back).w);
    }
    if (n.exitLabel() != null) {
      h += 0;
    }
    return new Size(l, r, h, true);
  }

  private void emitRepeat(Node.Repeat n, double ax, double y) {
    List<Item> f = flow(n.body());
    measureRepeat(n);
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
    boolean brk = endsWithBreak(n.body()) && b.open();
    if (!f.isEmpty()) {
      edgeDown(ax, y + openH, top, firstEdge(f));
    }
    emitFlow(f, ax, top, false);
    double bottom = f.isEmpty() ? y + openH : top + b.h();
    double hy = top + b.h() + repeatHexGap(n, f, b) + (n.backward().isEmpty() ? 0 : 10);
    double hexW = n.hasCondition() ? hx.w : 24;
    double hexH = n.hasCondition() ? hx.h : 24;
    if (brk) {
      // break: down, out to the left of the condition, down to the merge diamond below it and in at its left tip
      double dc = hy + hexH + GAP + 12;
      double lx = ax - hexW / 2 - 10;
      double turn = bottom + BREAK_DROP;
      edgeLine(ax, bottom, ax, turn, Node.EdgeStyle.PLAIN);
      edgeLine(ax, turn, lx, turn, Node.EdgeStyle.PLAIN);
      edgeLine(lx, turn, lx, dc, Node.EdgeStyle.PLAIN);
      edgeHoriz(lx, dc, ax - 12);
      edgeDown(ax, hy + hexH, dc - 12, Node.EdgeStyle.PLAIN);
      emitDiamond(ax, dc);
    } else if (b.open()) {
      edgeDown(ax, bottom, hy, Node.EdgeStyle.PLAIN);
    }
    double mid = hy + hexH / 2;
    double tip = ax + hexW / 2;
    if (n.hasCondition()) {
      emitHex(hx, ax - hexW / 2, hy);
    } else {
      emitDiamond(ax, hy + 12);
    }
    double xb = ax + repeatXb(n);
    bound(xb, y, xb + 15, y);
    double bx = xb;
    Node.Action back = lastBackward(n.backward());
    if (back != null) {
      Node.Action a = back;
      Box bb = actionBox(a);
      double bax = tip + (n.label() != null ? 24 : 10) + bb.w / 2;
      emitAction(a, bax, top);
      edgeLine(tip, mid, bax, mid, Node.EdgeStyle.PLAIN);
      edgeLine(bax, mid, bax, top + bb.h, Node.EdgeStyle.PLAIN);
      edgeLine(bax, top, bax, openMid, Node.EdgeStyle.PLAIN);
      edgeLine(bax, openMid, openRight, openMid, Node.EdgeStyle.PLAIN);
      head(openRight, openMid, -1, 0);
    } else {
      edgeLine(tip, mid, xb, mid, Node.EdgeStyle.PLAIN);
      edgeLine(xb, mid, xb, openMid, Node.EdgeStyle.PLAIN);
      head(xb, (mid + openMid) / 2, 0, -1);
      edgeLine(xb, openMid, openRight, openMid, Node.EdgeStyle.PLAIN);
      head(openRight, openMid, -1, 0);
    }
    if (n.label() != null) {
      branchLabel(n.label(), tip, mid - 2.32, false);
    }
    if (n.exitLabel() != null) {
      branchLabel(n.exitLabel(), ax + 4, hy + hexH + 10.635, false);
    }
    Node.Arrow trailing = trailingArrows.get(n.body());
    if (trailing != null && n.exitLabel() == null) {
      // the label of the arrow before "repeat while" sits 6 right of the axis, about 26 below the last element
      label(trailing.label(), ax + 6, bottom + 26, trailing.style());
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
      // end merge: the open branches meet in a merge diamond 10 below the longest one (ACT-07/c)
      h = 6 + GAP + maxH + (open ? (merge ? 10 + 24 : GAP + 6) : 0);
    }
    double r = half;
    if (!n.split() && (n.end().equals("and") || n.end().equals("or"))) {
      r = Math.max(r, half + 5 + label("{" + n.end() + "}").width());
    }
    return new Size(half, r, h, open);
  }

  /** Offsets of the branch axes from the fork's axis. */
  private double[] forkOffsets(List<Size> bs) {
    double gap = laneGap(bs.size());
    double span = 0;
    for (int i = 0; i < bs.size(); i++) {
      span += bs.get(i).l() + bs.get(i).r() + (i > 0 ? gap : 0);
    }
    double[] rel = new double[bs.size()];
    double x = -span / 2;
    for (int i = 0; i < bs.size(); i++) {
      rel[i] = x + bs.get(i).l();
      x += bs.get(i).l() + bs.get(i).r() + gap;
    }
    return rel;
  }

  /** Whether a fork bar pair has a branch starting or ending outside the fork's lane, or joins in another lane. */
  private boolean crossesLanes(Node.Fork n) {
    if (!laneMode || n.split() || n.end().equals("merge")) {
      return false;
    }
    int fl = laneIndex(n);
    if (forkEndLane.getOrDefault(n, fl) != fl) {
      return true;
    }
    for (List<Node> b : n.branches()) {
      List<Item> f = flow(b);
      if (!f.isEmpty() && (laneIndex(firstDrawn(f)) != fl || laneIndex(lastDrawn(f)) != fl)) {
        return true;
      }
    }
    return false;
  }

  private int branchLane(List<Item> f, int fl, boolean first) {
    Node e = f.isEmpty() ? null : first ? firstDrawn(f) : lastDrawn(f);
    return e == null ? fl : laneIndex(e);
  }

  /**
   * Where a branch in another lane meets a bar: 15 beside the fork's axis, 16 beside the join's, toward that lane
   * (ACT-08/o, the one sample; decision 0362).
   */
  private static double laneLink(int from, int to, boolean entry) {
    return (to > from ? 1 : -1) * (entry ? 15 : 16);
  }

  /**
   * Extent, relative to the bar's own axis, of the part of a fork (entry) or join (exit) bar drawn in {@code lane}: the
   * branches in that lane as usual, and 7 around the point where an edge leaves for (or comes from) another lane.
   */
  private double[] laneBar(List<List<Item>> fs, List<Size> bs, double[] rel, int fl, int lane, boolean entry) {
    double a = Double.MAX_VALUE;
    double b = -Double.MAX_VALUE;
    for (int i = 0; i < fs.size(); i++) {
      int li = branchLane(fs.get(i), fl, entry);
      if (li == lane) {
        a = Math.min(a, rel[i] - bs.get(i).l() - 12);
        b = Math.max(b, rel[i] + bs.get(i).r() + 12);
      } else {
        double c = laneLink(lane, li, entry);
        a = Math.min(a, c - 7);
        b = Math.max(b, c + 7);
      }
    }
    return new double[] {a, b};
  }

  /** A bar fork whose branches cross lanes: the fork bar stays in its lane, the join bar is drawn in the end lane. */
  private void emitLaneFork(Node.Fork n, double ax, double y) {
    List<List<Item>> fs = n.branches().stream().map(this::flow).toList();
    List<Size> bs = fs.stream().map(this::measureFlow).toList();
    double maxH = bs.stream().mapToDouble(Size::h).max().orElse(0);
    double[] rel = forkOffsets(bs);
    int fl = ctxLane;
    int jl = forkEndLane.getOrDefault(n, fl);
    double jx = laneAxis[jl] + (ax - laneAxis[fl]);
    Stroke bar = Stroke.of(barPaint, 1);
    double[] fb = laneBar(fs, bs, rel, fl, fl, true);
    shapes.add(Rect.rounded(ax + fb[0], y, fb[1] - fb[0], 6, 2.5, 2.5, barPaint, bar));
    bound(ax + fb[0], y, ax + fb[1], y + 6);
    double topEdge = y + 6;
    double top = topEdge + GAP;
    double[] bottoms = new double[fs.size()];
    for (int i = 0; i < fs.size(); i++) {
      List<Item> f = fs.get(i);
      double axis = ax + rel[i];
      double bt = top + (maxH - bs.get(i).h()) / 2;
      Node.EdgeStyle es = firstEdge(f);
      int li = branchLane(f, fl, true);
      if (li == fl) {
        edgeDown(axis, topEdge, bt, es);
      } else {
        // leaves the bar beside the axis, runs 4 down, across to its lane, then down (ACT-08/o)
        double d = ax + laneLink(fl, li, true);
        double in = laneX(firstDrawn(f), axis);
        edgeLine(d, topEdge, d, topEdge + 4, es);
        edgeLine(d, topEdge + 4, in, topEdge + 4, es);
        edgeDown(in, topEdge + 4, bt, es);
      }
      emitFlow(f, axis, bt, false);
      bottoms[i] = bt + bs.get(i).h();
    }
    boolean open = bs.stream().anyMatch(Size::open);
    if (open) {
      double by = top + maxH + GAP;
      for (int i = 0; i < fs.size(); i++) {
        if (!bs.get(i).open()) {
          continue;
        }
        List<Item> f = fs.get(i);
        double out = f.isEmpty() ? ax + rel[i] : laneX(lastDrawn(f), ax + rel[i]);
        int li = branchLane(f, fl, false);
        if (li == jl) {
          edgeDown(out, bottoms[i], by, Node.EdgeStyle.PLAIN);
        } else {
          // comes over 6 below its end to a point beside the join's axis (ACT-08/o)
          double a = jx + laneLink(jl, li, false);
          edgeLine(out, bottoms[i], out, bottoms[i] + 6, Node.EdgeStyle.PLAIN);
          edgeLine(out, bottoms[i] + 6, a, bottoms[i] + 6, Node.EdgeStyle.PLAIN);
          edgeDown(a, bottoms[i] + 6, by, Node.EdgeStyle.PLAIN);
        }
      }
      double[] jb = laneBar(fs, bs, rel, fl, jl, false);
      shapes.add(Rect.rounded(jx + jb[0], by, jb[1] - jb[0], 6, 2.5, 2.5, barPaint, bar));
      bound(jx + jb[0], by, jx + jb[1], by + 6);
      if (n.end().equals("and") || n.end().equals("or")) {
        TextLayout tl = label("{" + n.end() + "}");
        double tx = jx + jb[1] + 5;
        shapes.addAll(TextDrawing.draw(tl, tx, by + 4.16 - m.ascent(condLook.font()), condLook.fill(), m));
        bound(tx, by, tx + tl.width(), by + 6);
      }
    }
    exitX = jx;
  }

  private void emitFork(Node.Fork n, double ax, double y) {
    if (crossesLanes(n)) {
      emitLaneFork(n, ax, y);
      return;
    }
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
    double[] bottoms = new double[fs.size()];
    for (int i = 0; i < fs.size(); i++) {
      // a shorter branch is centred on the longest one (ACT-07/d: B between A1 and A2; ACT-07/i)
      double bt = top + (maxH - bs.get(i).h()) / 2;
      edgeDown(axes.get(i), topEdge, bt, firstEdge(fs.get(i)));
      emitFlow(fs.get(i), axes.get(i), bt, false);
      bottoms[i] = bt + bs.get(i).h();
    }
    if (open && merge && !n.split()) {
      double jc = top + maxH + 10 + 12;
      emitDiamond(ax, jc);
      for (int i = 0; i < fs.size(); i++) {
        if (!bs.get(i).open()) {
          continue;
        }
        double bx = axes.get(i);
        if (Math.abs(bx - ax) < 0.01) {
          edgeDown(ax, bottoms[i], jc - 12, Node.EdgeStyle.PLAIN);
        } else {
          edgeElbowJoin(bx, bottoms[i], jc, bx < ax ? ax - 12 : ax + 12);
        }
      }
    } else if (open) {
      double by = top + maxH + GAP;
      for (int i = 0; i < fs.size(); i++) {
        if (bs.get(i).open()) {
          edgeDown(axes.get(i), bottoms[i], by, Node.EdgeStyle.PLAIN);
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

  /** Height one label line takes in a case lane (ACT-04/a, c: a labelled case starts 12.955 lower than an unlabelled one). */
  private static final double CASE_LINE = 12.955;

  /**
   * Where the parts of a switch sit relative to the hexagon's axis and bottom (decision 0350). Lanes are packed left
   * to right 20 apart, a lane's label lying right of its line; the hexagon is centred on the packed row.
   */
  private final class SwitchPlan {
    final Hex hx;
    final int k;
    final List<List<Item>> flows = new ArrayList<>();
    final List<Size> bs = new ArrayList<>();
    final List<TextLayout> labels = new ArrayList<>();
    /** Lane axes relative to the hexagon axis. */
    final double[] lane;
    /** Branch tops relative to the hexagon bottom. */
    final double[] top;
    double left;
    double right;
    /** First label baseline and the level of the middle cases' bend, relative to the hexagon bottom. */
    double baseline;
    double jog;
    /** Lowest branch bottom relative to the hexagon bottom, and the gap from there to the join diamond. */
    double bottom;
    double joinGap;
    boolean open;

    SwitchPlan(Node.Switch n) {
      hx = hex(n, n.condition());
      k = n.cases().size();
      lane = new double[k];
      top = new double[k];
      double[] l = new double[k];
      double[] r = new double[k];
      double[] lh = new double[k];
      double lmax = 0;
      for (int i = 0; i < k; i++) {
        Node.Case c = n.cases().get(i);
        List<Item> f = flow(c.body());
        Size s = measureFlow(f);
        TextLayout tl = c.label() == null || c.label().isEmpty() ? null : label(c.label());
        flows.add(f);
        bs.add(s);
        labels.add(tl);
        l[i] = s.l();
        r[i] = Math.max(s.r(), tl == null ? 0 : tl.width());
        lh[i] = tl == null ? 0 : Math.max(1, Math.round(tl.height() / 12.8)) * CASE_LINE;
        lmax = Math.max(lmax, lh[i]);
        open |= s.open();
      }
      double half = hx.w / 2;
      if (k == 1) {
        // the oracle draws a lone case right of the hexagon, from below its right tip (ACT-04/e, j)
        lane[0] = half + (flows.get(0).isEmpty() ? 14 : 15);
        top[0] = 20 + lh[0];
        left = half + 9;
        right = Math.max(lane[0] + bs.get(0).r(), lane[0] + 4 + (labels.get(0) == null ? 0 : labels.get(0).width()));
        baseline = top[0] - 12.32;
        bottom = top[0] + bs.get(0).h();
        joinGap = 20;
        return;
      }
      double x = 0;
      for (int i = 0; i < k; i++) {
        x += i == 0 ? l[0] : r[i - 1] + 20 + l[i];
        lane[i] = x;
      }
      double centre = (x + r[k - 1]) / 2;
      for (int i = 0; i < k; i++) {
        lane[i] -= centre;
      }
      // the outer lanes are at least 15 beyond the hexagon's tips (ACT-04/b, d, h)
      lane[0] = Math.min(lane[0], -half - 15);
      lane[k - 1] = Math.max(lane[k - 1], half + 15);
      if (k >= 3) {
        // a hexagon tip standing clear of the middle lanes draws the outer lane in to 10 from it (ACT-04/a first
        // lane, c last lane); with the tip above a middle lane the packed 20 stays (routing-oru-r01)
        double toRight = -half - 10 - (lane[0] + r[0]);
        if (-half < lane[1] - l[1] && toRight > 0) {
          lane[0] = Math.min(lane[0] + toRight, -half - 15);
        }
        double toLeft = lane[k - 1] - l[k - 1] - (half + 10);
        if (half > lane[k - 2] + r[k - 2] && toLeft > 0) {
          lane[k - 1] = Math.max(lane[k - 1] - toLeft, half + 15);
        }
      }
      left = half;
      right = half;
      for (int i = 0; i < k; i++) {
        left = Math.max(left, l[i] - lane[i]);
        right = Math.max(right, lane[i] + r[i]);
      }
      boolean oneLine = lmax <= CASE_LINE + 0.001;
      double lead = Math.max(k == 2 ? 30 : 22.955, 8.865 + lmax);
      baseline = k >= 3 && oneLine ? 16.112 : 21.455;
      jog = oneLine ? 11.97 : 15.154;
      for (int i = 0; i < k; i++) {
        top[i] = lead + lh[i];
        bottom = Math.max(bottom, top[i] + bs.get(i).h());
      }
      joinGap = k == 2 ? 10 : 20;
    }
  }

  private final Map<Node.Switch, SwitchPlan> switchPlans = new IdentityHashMap<>();

  private SwitchPlan switchPlan(Node.Switch n) {
    SwitchPlan p = switchPlans.get(n);
    if (p == null) {
      p = new SwitchPlan(n);
      switchPlans.put(n, p);
    }
    return p;
  }

  private Size measureSwitch(Node.Switch n) {
    if (n.cases().isEmpty()) {
      Hex hx = hex(n, n.condition());
      return new Size(hx.w / 2 + 9, hx.w / 2 + 9, hx.h + GAP + 24, true);
    }
    SwitchPlan p = switchPlan(n);
    return new Size(p.left, p.right, p.hx.h + p.bottom + (p.open ? p.joinGap + 24 : 0), p.open);
  }

  private void emitSwitch(Node.Switch n, double ax, double y) {
    Hex hx = hex(n, n.condition());
    int k = n.cases().size();
    double hl = ax - hx.w / 2;
    emitHex(hx, hl, y);
    if (k == 0) {
      return;
    }
    SwitchPlan p = switchPlan(n);
    double hb = y + hx.h;
    double mid = y + hx.h / 2;
    double joinTop = hb + p.bottom + p.joinGap;
    for (int i = 0; i < k; i++) {
      double a = ax + p.lane[i];
      double top = hb + p.top[i];
      List<Item> f = p.flows.get(i);
      Node.EdgeStyle es = firstEdge(f);
      String lab = n.cases().get(i).label();
      boolean middle = i > 0 && i < k - 1;
      if (k == 1) {
        edgeDown(a, hb, top, es);
        branchLabel(lab, a + 4, hb + p.baseline, false);
      } else if (middle) {
        double jog = hb + p.jog;
        if (!es.hidden()) {
          edgeLine(ax, hb, ax, jog, es);
          edgeLine(ax, jog, a, jog, es);
          edgeDown(a, jog, top, es);
        }
        branchLabel(lab, Math.min(a, ax), hb + p.baseline + 1, false);
      } else {
        edgeElbowH(i == 0 ? hl : hl + hx.w, mid, a, top, es, true);
        branchLabel(lab, a, hb + p.baseline, false);
      }
      emitFlow(f, a, top, false);
    }
    if (!p.open) {
      return;
    }
    double jc = joinTop + 12;
    emitSwitchJoin(ax, jc);
    for (int i = 0; i < k; i++) {
      if (!p.bs.get(i).open()) {
        continue;
      }
      double a = ax + p.lane[i];
      double from = hb + p.top[i] + p.bs.get(i).h();
      if (k == 1) {
        // the join hangs under the hexagon, not under the case (ACT-04/e)
        edgeDown(ax, from, joinTop, Node.EdgeStyle.PLAIN);
      } else if (i > 0 && i < k - 1) {
        // a middle case enters the top of the join: bend 15 above it (ACT-04/a)
        if (Math.abs(a - ax) > 0.01) {
          edgeLine(a, from, a, joinTop - 15, Node.EdgeStyle.PLAIN);
          edgeLine(a, joinTop - 15, ax, joinTop - 15, Node.EdgeStyle.PLAIN);
          edgeDown(ax, joinTop - 15, joinTop, Node.EdgeStyle.PLAIN);
        } else {
          edgeDown(ax, from, joinTop, Node.EdgeStyle.PLAIN);
        }
      } else {
        edgeElbowJoin(a, from, jc, i == 0 ? ax - 12 : ax + 12);
      }
    }
  }

  /** The join of a switch: the oracle writes it as a hexagon of zero width, top and bottom points twice. */
  void emitSwitchJoin(double ax, double jc) {
    shapes.add(new Polygon(List.of(new Point(ax, jc - 12), new Point(ax, jc - 12), new Point(ax + 12, jc),
        new Point(ax, jc + 12), new Point(ax, jc + 12), new Point(ax - 12, jc), new Point(ax, jc - 12)), diaFill,
        Stroke.of(diaLine, 0.5).mitred()));
    bound(ax - 12, jc - 12, ax + 12, jc + 12);
  }

  // ------------------------------------------------------------------------------------------------- partition

  /** The partition that opens the diagram (no edge enters it). */
  private Node rootFirst;

  /** A tabbed frame whose title, not its content, decides the frame width sits 0.453 lower. */
  private boolean titleDominated(Node.Partition p) {
    if (!tabbed(p) || p.title().isEmpty() || p.kind().equals("package")) {
      return false;
    }
    Size b = frameBounds(flow(p.body()));
    return block(p.title(), partLook.font(), Align.LEFT).width() + 15 > b.l() + b.r() + 20 + 0.001;
  }

  /** Height of the title tab: title text height plus 3. */
  private double tabHeight(Node.Partition p) {
    if (p.title().isEmpty()) {
      return 19.488;
    }
    return block(p.title(), partLook.font(), Align.LEFT).height() + 3;
  }

  /** Half of what a note attached to the item sticks out above and below it. */
  private double noteExcess(Item it) {
    if (it == null || terminal(it.node)) {
      return 0;
    }
    Notes n = notesOf(it);
    double h = measureItem(it).h();
    return n.height > h ? (n.height - h) / 2 : 0;
  }

  private double topExcess(Node.Partition p) {
    List<Item> f = flow(p.body());
    return f.isEmpty() ? 0 : noteExcess(f.get(0));
  }

  private double bottomExcess(Node.Partition p) {
    List<Item> f = flow(p.body());
    return f.isEmpty() ? 0 : noteExcess(f.get(f.size() - 1));
  }

  /** Distance from a frame's top to its first content element. */
  private double contentOffset(Node.Partition p) {
    double tab = tabHeight(p);
    double ex = topExcess(p);
    if (p == rootFirst) {
      return tab + 10 + ex;
    }
    if (ex > 0) {
      // a note barely taller than its action still keeps the content tab + 16 down (CancerJourneyData1: 3.7 more than
      // tab + 10 + excess for a 2.3 excess)
      return tab + Math.max(16, 10 + ex);
    }
    List<Item> f = flow(p.body());
    if (!f.isEmpty() && f.get(0).node instanceof Node.Partition q) {
      return tab + 10 + (titleDominated(q) ? 0.453 : 0);
    }
    return tab + 17;
  }

  private boolean tabbed(Node.Partition p) {
    return p.kind().equals("partition") || p.kind().equals("group") || p.kind().equals("package");
  }

  /** An if-else already reserves its two pixels in {@link #measureIf}; other decisions get them from the container. */
  private boolean isChainWithElse(Node.If n) {
    List<Node.Branch> bs = effectiveBranches(n);
    return n.hasElse() && bs.size() > 2;
  }

  private double extraRight(Node.If n) {
    return effectiveBranches(n).size() == 2 && n.hasElse() ? 0 : 2;
  }

  /** Content extent of a frame: a decision inside it asks for 10.86 more on the left and 2 more on the right. */
  private Size frameBounds(List<Item> f) {
    Size b = measureFlow(f);
    double pad = f.stream().filter(i -> i.node instanceof Node.If).mapToDouble(i -> extraRight((Node.If) i.node)).max()
        .orElse(-1);
    Size z = pad < 0 ? b : new Size(b.l() + 10.86, b.r() + pad, b.h(), b.open());
    if (f.stream().anyMatch(i -> i.node instanceof Node.Fork fk && fk.split())) {
      // a split inside a frame stands 24 (not 10) from both sides (HL7/cgm/flow: 14 more each side; decision 0340)
      z = new Size(z.l() + 14, z.r() + 14, z.h(), z.open());
    }
    return z;
  }

  private Size measurePartition(Node.Partition p) {
    List<Item> f = flow(p.body());
    Size b = frameBounds(f);
    TextLayout tl = block(p.title(), partLook.font(), Align.LEFT);
    double titleTile = p.title().isEmpty() ? 0 : tl.width() + 20;
    boolean empty = f.isEmpty();
    double inner = b.l() + b.r() + 20;
    double extra = Math.max(0, titleTile - inner);
    boolean tabPad = p.kind().equals("partition") || p.kind().equals("group");
    double pad = tabPad ? 12 : 20;
    double h = empty ? tabHeight(p) + pad : contentOffset(p) + b.h() + bottomExcess(p) + pad;
    double side = p.kind().equals("package") ? 9 : 0;
    if (empty) {
      return new Size(titleTile / 2, titleTile / 2, h, true);
    }
    double pkgPad = p.kind().equals("package") ? 11 : titleDominated(p) ? -5 : 0;
    return new Size(b.l() + 10 + extra / 2 + side, b.r() + 10 + extra / 2 + pkgPad, h, b.open());
  }

  private void emitPartition(Node.Partition p, double ax, double y) {
    List<Item> f = flow(p.body());
    Size b = frameBounds(f);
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
      Paint c = ActStyle.fromSource(Regex.split(p.color(), ";")[0]);
      if (c != null) {
        fill = c;
      }
    }
    Stroke stroke = Stroke.of(partLine, 1.5);
    double contentTop = top + contentOffset(p);
    double h = tot.h();
    double right = left + w;
    if (pkg) {
      double tw = tl.width() + 6;
      shapes.add(new Polygon(List.of(new Point(left, top), new Point(left + tw, top), new Point(left + tw + 7, top + 22.488),
          new Point(right, top + 22.488), new Point(right, top + h), new Point(left, top + h), new Point(left, top)),
          fill, stroke));
      // the tab's bottom edge closes the title box
      shapes.add(new Line(left, top + 22.488, left + tw + 7, top + 22.488, stroke));
      shapes.addAll(TextDrawing.draw(tl, left + 4, top + 2, partLook.fill(), m));
    } else {
      shapes.add(Rect.of(left, top, w, h, fill, stroke));
      if (!p.title().isEmpty()) {
        if (tab) {
          double tr = left + tl.width() + 10;
          shapes.add(new PathShape(new PathData().moveTo(tr, top).lineTo(tr, top + tabHeight(p) - 10).lineTo(tr - 10, top + tabHeight(p))
              .lineTo(left, top + tabHeight(p)), Paint.NONE, stroke));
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

  void edgeLine(double x1, double y1, double x2, double y2, Node.EdgeStyle es) {
    edges.add(new Line(x1, y1, x2, y2, edgeStroke(es)));
    bound(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2));
  }

  /** The title of a partition laid out in the partition font (spec activity 22.6). */
  TextLayout partitionTitle(Node.Partition p) {
    return block(p.title(), partLook.font(), Align.LEFT);
  }

  /**
   * A tabbed partition frame for the placement pass (spec activity 22.6): the rectangle, the tab drawn to
   * {@code left + textW + 10} with its folded corner, and the title at {@code (left + 3, top + 1)}.
   */
  void emitPartitionFrame(Node.Partition p, double left, double top, double w, double h) {
    TextLayout tl = partitionTitle(p);
    Paint fill = partFill;
    if (p.color() != null) {
      Paint c = ActStyle.fromSource(Regex.split(p.color(), ";")[0]);
      if (c != null) {
        fill = c;
      }
    }
    Stroke stroke = Stroke.of(partLine, 1.5);
    shapes.add(Rect.of(left, top, w, h, fill, stroke));
    double tab = tl.height() + 3;
    double tr = left + tl.width() + 10;
    shapes.add(new PathShape(new PathData().moveTo(tr, top).lineTo(tr, top + tab - 10).lineTo(tr - 10, top + tab)
        .lineTo(left, top + tab), Paint.NONE, stroke));
    shapes.addAll(TextDrawing.draw(tl, left + 3, top + 1, partLook.fill(), m));
    bound(left, top, left + w, top + h);
  }

  /** A fork bar: a rounded 6 px bar from {@code x} to {@code x + w} (the placement pass, spec activity 22.3). */
  void emitBar(double x, double y, double w) {
    shapes.add(Rect.rounded(x, y, w, 6, 2.5, 2.5, barPaint, Stroke.of(barPaint, 1)));
    bound(x, y, x + w, y + 6);
  }

  void edgeLineW(double x1, double y1, double x2, double y2, double w) {
    edges.add(new Line(x1, y1, x2, y2, Stroke.of(arrowPaint, w)));
    bound(Math.min(x1, x2), y1, Math.max(x1, x2), y2);
  }

  /** A vertical edge with an arrowhead at its lower end. */
  void edgeDown(double x, double y1, double y2, Node.EdgeStyle es) {
    if (es.hidden()) {
      return;
    }
    edgeLine(x, y1, x, y2, es);
    headStyled(x, y2, 0, 1, es);
  }

  /** A horizontal edge from (x1, y) to (x2, y) with an arrowhead at x2. */
  void edgeHoriz(double x1, double y, double x2) {
    edgeLine(x1, y, x2, y, Node.EdgeStyle.PLAIN);
    head(x2, y, x2 >= x1 ? 1 : -1, 0);
  }

  /** From a hexagon tip horizontally to the lane, then down to the branch top, arrowhead down. */
  void edgeElbowH(double tipX, double tipY, double laneX, double top, Node.EdgeStyle es, boolean arrow) {
    if (es.hidden()) {
      return;
    }
    edgeLine(tipX, tipY, laneX, tipY, es);
    edgeLine(laneX, tipY, laneX, top, es);
    headStyled(laneX, top, 0, 1, es);
  }

  /** From a branch bottom straight down to the join level, then horizontally to the diamond's side tip. */
  void edgeElbowJoin(double laneX, double fromY, double joinY, double tipX) {
    edgeLine(laneX, fromY, laneX, joinY, Node.EdgeStyle.PLAIN);
    edgeLine(laneX, joinY, tipX, joinY, Node.EdgeStyle.PLAIN);
    head(tipX, joinY, tipX >= laneX ? 1 : -1, 0);
  }

  void head(double x, double y, int dx, int dy) {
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

  /** The shape wrapped in a drop shadow when {@code shadowing} is on. */
  private Element shade(Element e) {
    return shadow ? new Shadowed(e) : e;
  }

  /** Bounds of a shape that may cast a shadow: the shadow reaches 6 further right and down (ACT-15/p canvas). */
  private void shadeBound(double x1, double y1, double x2, double y2) {
    double r = shadow ? Shadowed.REACH : 0;
    bound(x1, y1, x2 + r, y2 + r);
  }

  private void bound(double x1, double y1, double x2, double y2) {
    minX = Math.min(minX, x1);
    maxX = Math.max(maxX, x2);
    maxY = Math.max(maxY, y2);
  }
}
