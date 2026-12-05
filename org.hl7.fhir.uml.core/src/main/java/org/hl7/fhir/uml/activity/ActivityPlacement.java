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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.hl7.fhir.uml.text.TextLayout;

/**
 * The placement model of spec activity section 20 (decisions 1372, 1377): a nominal recursive box layout, a global
 * horizontal compression (every gap wider than 10 between solid items shrinks to 10), a global vertical compression
 * (20), then the translation to the page margins and the canvas.
 *
 * <p>The pass covers the constructs of 20.2 to 20.8: actions, start, stop, end, detach and kill, {@code if} with two
 * branches, a branch drawn straight down, a closed branch drawn beside the decision, {@code elseif} chains and
 * {@code switch} with two or more cases. A diagram holding anything else (notes, loops, forks, swimlanes, partitions,
 * labelled or hidden arrows, multi-line conditions, other font sizes, ...) is refused as a whole and keeps the
 * structured layout of {@link ActivityLayout}; {@link #unsupported} names the first such construct. Later increments
 * move constructs onto this pass one by one: each becomes a {@link Blk} that reports its nominal height, open flag and
 * extents, and adds its solid items.
 *
 * <p>Edges and other non-solid furniture are drawn after the compressions from the compressed positions of the solid
 * items, so they never take part in them.
 */
final class ActivityPlacement {

  /** Gaps wider than these shrink to them (spec 20.1 steps 2 and 3). */
  static final double X_LIMIT = 10;
  static final double Y_LIMIT = 20;
  /** Nominal gap after an open and after a closed element of a sequence (20.3). */
  static final double GAP_OPEN = 35;
  static final double GAP_CLOSED = 10;
  /** A label is solid from 9.68 above its baseline to 1.5 below it (20.2). */
  static final double LABEL_UP = 9.68;
  static final double LABEL_DOWN = 1.5;
  /** One more line of a label (switch case labels, section 5). */
  static final double LABEL_LINE = 12.955;
  static final double HEX_H = 24;
  static final double HEX_MIN = 48;

  /** Why a diagram is left to the structured layout. */
  static final class Unsupported extends RuntimeException {
    private static final long serialVersionUID = 1L;

    Unsupported(String what) {
      super(what, null, false, false);
    }
  }

  /** The kinds of solid item; {@link #JOIN_LINE} is solid in y only, {@link #HEAD} is drawn with its edge. */
  enum Kind {
    ACTION, START, STOP, HEX, DIAMOND, SWITCH_JOIN, LABEL, HEAD, JOIN_LINE
  }

  /** One solid item in nominal, then compressed, then page coordinates. */
  static final class Prim {
    final Kind kind;
    double x;
    double y;
    final double w;
    final double h;
    Node.Action action;
    Node.Stop stop;
    ActivityLayout.Hex hex;
    TextLayout text;
    /** A straight-down or first-elseif hexagon: it keeps 9 left of its tip for the page margin (20.10). */
    boolean marginHex;

    Prim(Kind kind, double x, double y, double w, double h) {
      this.kind = kind;
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
    }

    boolean solidX() {
      return kind != Kind.JOIN_LINE;
    }

    boolean circle() {
      return kind == Kind.START || kind == Kind.STOP;
    }
  }

  private final ActivityLayout lay;
  private final boolean plain;
  private final List<Prim> prims = new ArrayList<>();
  private final List<Runnable> edges = new ArrayList<>();
  private Axis xs;
  private Axis ys;
  private double tx;
  private double ty;

  private ActivityPlacement(ActivityLayout lay, boolean plain) {
    this.lay = lay;
    this.plain = plain;
  }

  // ------------------------------------------------------------------------------------------------- entry

  /**
   * The first construct of {@code d} the model does not place, or null when the whole diagram goes through it. This is
   * the supported-construct predicate of decision 1377.
   */
  static String unsupported(ActivityLayout lay, ActivityDiagram d) {
    try {
      new ActivityPlacement(lay, d.plainTheme()).root(d);
      return null;
    } catch (Unsupported u) {
      return u.getMessage();
    }
  }

  /** Lays the diagram out with the model, or returns null when it holds a construct the model does not place. */
  static ActivityLayout.Result place(ActivityLayout lay, ActivityDiagram d, double offsetY) {
    ActivityPlacement p = new ActivityPlacement(lay, d.plainTheme());
    Seq root;
    try {
      root = p.root(d);
    } catch (Unsupported u) {
      return null;
    }
    return p.run(root, offsetY);
  }

  private Seq root(ActivityDiagram d) {
    if (!d.legacy().isEmpty()) {
      throw new Unsupported("legacy syntax");
    }
    if (!d.banner().isEmpty()) {
      throw new Unsupported("banner");
    }
    if (lay.placementQuirks()) {
      throw new Unsupported("hline, shadowing or padding");
    }
    double[] fs = lay.fontSizes();
    if (fs[0] != 12 || fs[1] != 11 || fs[2] != 11) {
      throw new Unsupported("font size");
    }
    Seq s = seq(d.body(), false);
    if (s.kids.isEmpty()) {
      throw new Unsupported("empty diagram");
    }
    s.measure();
    return s;
  }

  private ActivityLayout.Result run(Seq root, double offsetY) {
    root.place(0, 0);
    // step 2 and 3: the global compressions
    List<double[]> sx = new ArrayList<>();
    List<double[]> sy = new ArrayList<>();
    for (Prim p : prims) {
      if (p.solidX()) {
        sx.add(new double[] {p.x, p.x + p.w});
      }
      sy.add(new double[] {p.y, p.y + p.h});
    }
    xs = Axis.of(sx, X_LIMIT);
    ys = Axis.of(sy, Y_LIMIT);
    for (Prim p : prims) {
      p.x = p.solidX() ? xs.map(p.x) : p.x;
      p.y = ys.map(p.y);
    }
    // step 4: translation to the margins (20.10)
    double shift = plain ? ActivityLayout.PLAIN_SHIFT : 0;
    double left = Double.MAX_VALUE;
    Prim first = null;
    for (Prim p : prims) {
      if (p.kind == Kind.HEAD || p.kind == Kind.JOIN_LINE) {
        continue;
      }
      double eff = p.kind == Kind.LABEL || p.circle() ? p.x + 1 : p.marginHex ? p.x - 9 : p.x;
      left = Math.min(left, eff);
      if (first == null || p.y < first.y - 1e-9) {
        first = p;
      }
    }
    tx = 16 - shift - left;
    ty = (first.circle() ? 15 : 16) - shift + offsetY - first.y;
    for (Prim p : prims) {
      if (p.solidX()) {
        p.x += tx;
      }
      p.y += ty;
    }
    for (Prim p : prims) {
      draw(p);
    }
    for (Runnable r : edges) {
      lay.tick();
      r.run();
    }
    // the canvas reaches 15 beyond every vertical edge (the else lines included), so an action with an edge through
    // it reaches its centre + 15 and a lone action only its box (20.10; ACT-01-bullet-actions/one)
    List<org.hl7.fhir.uml.draw.Element> drawn = lay.drawn();
    double right = -Double.MAX_VALUE;
    for (org.hl7.fhir.uml.draw.Element e : lay.edgesDrawn()) {
      if (e instanceof org.hl7.fhir.uml.draw.Line l && Math.abs(l.x1() - l.x2()) < 1e-9) {
        right = Math.max(right, l.x1() + 15);
      }
    }
    double bottom = 0;
    double minX = Double.MAX_VALUE;
    for (Prim p : prims) {
      switch (p.kind) {
        case ACTION -> right = Math.max(right, p.x + p.w);
        case LABEL -> right = Math.max(right, p.x + p.w + 1);
        case HEX, DIAMOND, SWITCH_JOIN, START, STOP -> right = Math.max(right, p.x + p.w);
        default -> {
        }
      }
      if (p.kind != Kind.LABEL && p.kind != Kind.HEAD) {
        bottom = Math.max(bottom, p.y + p.h);
      }
      if (p.solidX()) {
        minX = Math.min(minX, p.x);
      }
    }
    return new ActivityLayout.Result(drawn, right, bottom, minX);
  }

  private void draw(Prim p) {
    switch (p.kind) {
      case ACTION -> lay.emitAction(p.action, p.x + p.w / 2, p.y);
      case START -> lay.emitStart(p.x + p.w / 2, p.y);
      case STOP -> lay.emitStop(p.stop, p.x + p.w / 2, p.y);
      case HEX -> lay.emitHex(p.hex, p.x, p.y);
      case DIAMOND -> lay.emitDiamond(p.x + 12, p.y + 12);
      case SWITCH_JOIN -> lay.emitSwitchJoin(p.x + 12, p.y + 12);
      case LABEL -> lay.drawLabel(p.text, p.x, p.y + LABEL_UP);
      default -> {
      }
    }
  }

  /** A nominal x mapped to the page. */
  private double mx(double x) {
    return xs.map(x) + tx;
  }

  /** A nominal y mapped to the page. */
  private double my(double y) {
    return ys.map(y) + ty;
  }

  private Prim add(Prim p) {
    prims.add(p);
    return p;
  }

  private double tw(String label) {
    return label == null || label.isEmpty() ? 0 : lay.label(label).width();
  }

  private static int lines(TextLayout tl) {
    return tl == null ? 0 : (int) Math.max(1, Math.round(tl.height() / 12.8));
  }

  /** A branch label with its first baseline at {@code baseline}; null when there is none. */
  private Prim label(String raw, double x, double baseline, boolean rightAligned) {
    if (raw == null || raw.isEmpty()) {
      return null;
    }
    TextLayout tl = lay.label(raw);
    double h = LABEL_UP + LABEL_DOWN + LABEL_LINE * (lines(tl) - 1);
    Prim p = new Prim(Kind.LABEL, rightAligned ? x - tl.width() : x, baseline - LABEL_UP, tl.width(), h);
    p.text = tl;
    return add(p);
  }

  /** A one-line label, as the model needs for if and elseif labels. */
  private void oneLine(String raw) {
    if (raw != null && !raw.isEmpty() && lines(lay.label(raw)) > 1) {
      throw new Unsupported("multi-line branch label");
    }
  }

  private ActivityLayout.Hex hexOf(Object key, String cond) {
    ActivityLayout.Hex hx = lay.hex(key, cond);
    if (hx.h > HEX_H + 1e-9) {
      throw new Unsupported("multi-line condition");
    }
    return hx;
  }

  // ------------------------------------------------------------------------------------------------- compression

  /** The gaps of one projection wider than its limit, and the mapping they define. */
  static final class Axis {
    private final double[] g0;
    private final double[] g1;
    private final double limit;

    private Axis(double[] g0, double[] g1, double limit) {
      this.g0 = g0;
      this.g1 = g1;
      this.limit = limit;
    }

    /** The gaps wider than {@code limit} between the union of {@code spans}. */
    static Axis of(List<double[]> spans, double limit) {
      List<double[]> s = new ArrayList<>(spans);
      s.sort(Comparator.comparingDouble(a -> a[0]));
      List<Double> a = new ArrayList<>();
      List<Double> b = new ArrayList<>();
      double end = Double.NaN;
      for (double[] v : s) {
        if (!Double.isNaN(end) && v[0] - end > limit + 1e-9) {
          a.add(end);
          b.add(v[0]);
        }
        end = Double.isNaN(end) ? v[1] : Math.max(end, v[1]);
      }
      double[] g0 = new double[a.size()];
      double[] g1 = new double[a.size()];
      for (int i = 0; i < g0.length; i++) {
        g0[i] = a.get(i);
        g1[i] = b.get(i);
      }
      return new Axis(g0, g1, limit);
    }

    /**
     * Where {@code c} goes: an item at or after a gap moves back by the gap's excess. A point inside a gap (an edge
     * bend) keeps its distance to the nearer side, at most the limit.
     */
    double map(double c) {
      double shift = 0;
      for (int k = 0; k < g0.length; k++) {
        if (c >= g1[k] - 1e-6) {
          shift += g1[k] - g0[k] - limit;
        } else if (c > g0[k] + 1e-6) {
          double start = g0[k] - shift;
          double da = c - g0[k];
          double db = g1[k] - c;
          return da <= db ? start + Math.min(da, limit) : start + limit - Math.min(db, limit);
        } else {
          break;
        }
      }
      return c - shift;
    }

    int gaps() {
      return g0.length;
    }
  }

  // ------------------------------------------------------------------------------------------------- blocks

  /** A block in local coordinates: axis at x = 0, top at y = 0 (spec 20.1 step 1). */
  private abstract class Blk {
    double h;
    double el;
    double er;
    boolean open = true;
    /** Where the edge to the next element leaves (local y); the bottom unless the block says otherwise. */
    double exit;
    /** The first and the next free index of this block's items in {@link #prims}. */
    int from;
    int to;

    abstract void measure();

    abstract void placeAt(double ax, double top);

    final void place(double ax, double top) {
      from = prims.size();
      placeAt(ax, top);
      to = prims.size();
    }

    boolean nothing() {
      return false;
    }

    /** The rightmost drawn x of this block's items on the page (after compression and translation). */
    double drawnRight() {
      double r = -Double.MAX_VALUE;
      for (int i = from; i < to; i++) {
        Prim p = prims.get(i);
        if (p.solidX()) {
          r = Math.max(r, p.x + p.w);
        }
      }
      return r;
    }
  }

  /** An action, start, stop, end, or detach/kill (which draws nothing). */
  private final class Leaf extends Blk {
    final Node node;
    final Kind kind;
    final double w;

    Leaf(Node node) {
      this.node = node;
      if (node instanceof Node.Action a) {
        kind = Kind.ACTION;
        w = lay.actionBox(a).w;
        h = lay.actionBox(a).h;
      } else if (node instanceof Node.Start) {
        kind = Kind.START;
        w = 20;
        h = 20;
      } else if (node instanceof Node.Stop sp) {
        kind = Kind.STOP;
        w = sp.crossed() ? 20 : 22;
        h = w;
        open = false;
      } else {
        kind = null;
        w = 0;
        h = 0;
        open = false;
      }
    }

    @Override
    void measure() {
      el = kind == null ? 0 : Math.max(w / 2, 15);
      er = el;
      exit = h;
    }

    @Override
    boolean nothing() {
      return kind == null;
    }

    boolean closer() {
      return kind == null || kind == Kind.STOP;
    }

    @Override
    void placeAt(double ax, double top) {
      if (kind == null) {
        return;
      }
      Prim p = add(new Prim(kind, ax - w / 2, top, w, h));
      if (node instanceof Node.Action a) {
        p.action = a;
      } else if (node instanceof Node.Stop sp) {
        p.stop = sp;
      }
    }
  }

  /** Children stacked on one axis, 35 apart after an open child and 10 after a closed one (20.3). */
  private final class Seq extends Blk {
    final List<Blk> kids = new ArrayList<>();
    final List<Node.EdgeStyle> ins = new ArrayList<>();
    double[] tops;

    boolean empty() {
      return kids.isEmpty();
    }

    Node.EdgeStyle firstStyle() {
      return ins.isEmpty() ? Node.EdgeStyle.PLAIN : ins.get(0);
    }

    /** Only closers: stop, end, detach, kill. */
    boolean onlyClosers() {
      if (kids.isEmpty()) {
        return false;
      }
      for (Blk b : kids) {
        if (!(b instanceof Leaf l && l.closer())) {
          return false;
        }
      }
      return true;
    }

    /**
     * The left or right extent as a switch lane packs it: an element's own half width, without the 15 that an
     * element reserves in a branch (ACT-04-switch/a: lanes 30.14, 78.628, 132.126).
     */
    double laneExtent(boolean left) {
      double r = 0;
      for (Blk b : kids) {
        r = Math.max(r, b instanceof Leaf l ? (l.kind == null ? 0 : l.w / 2) : left ? b.el : b.er);
      }
      return r;
    }

    /** Ends in detach or kill after other elements. */
    boolean endsDetached() {
      return kids.size() >= 2 && kids.get(kids.size() - 1).nothing();
    }

    @Override
    void measure() {
      tops = new double[kids.size()];
      double y = 0;
      el = 0;
      er = 0;
      for (int i = 0; i < kids.size(); i++) {
        lay.tick();
        Blk k = kids.get(i);
        k.measure();
        double gap = i == 0 || k.nothing() ? 0 : kids.get(i - 1).open ? GAP_OPEN : GAP_CLOSED;
        tops[i] = y + gap;
        y = tops[i] + k.h;
        el = Math.max(el, k.el);
        er = Math.max(er, k.er);
      }
      h = y;
      // the edge to what follows leaves where the last child lets it (a beside decision: its down branch's end)
      exit = kids.isEmpty() ? 0 : tops[kids.size() - 1] + kids.get(kids.size() - 1).exit;
      open = kids.isEmpty() || kids.get(kids.size() - 1).open;
    }

    @Override
    void placeAt(double ax, double top) {
      for (int i = 0; i < kids.size(); i++) {
        Blk k = kids.get(i);
        k.place(ax, top + tops[i]);
        if (i > 0 && kids.get(i - 1).open && !k.nothing()) {
          Blk p = kids.get(i - 1);
          double y1 = top + tops[i - 1] + p.exit;
          double y2 = top + tops[i];
          Node.EdgeStyle es = ins.get(i);
          edges.add(() -> lay.edgeDown(mx(ax), my(y1), my(y2), es));
        }
      }
    }
  }

  private Seq seq(List<Node> nodes, boolean branch) {
    Seq s = new Seq();
    Node.EdgeStyle pending = null;
    for (Node n : nodes) {
      lay.tick();
      if (n instanceof Node.Arrow a) {
        if (a.label() != null || a.style().hidden()) {
          throw new Unsupported("labelled or hidden arrow");
        }
        pending = a.style();
        continue;
      }
      Blk b;
      if (n instanceof Node.Action || n instanceof Node.Start || n instanceof Node.Stop || n instanceof Node.Detach) {
        b = new Leaf(n);
      } else if (n instanceof Node.If x) {
        b = ifBlock(x);
      } else if (n instanceof Node.Switch sw) {
        b = new SwitchBlk(sw);
      } else {
        throw new Unsupported(n.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT));
      }
      s.kids.add(b);
      s.ins.add(pending == null ? Node.EdgeStyle.PLAIN : pending);
      pending = null;
    }
    if (branch && !s.kids.isEmpty() && s.kids.get(s.kids.size() - 1) instanceof Beside bs) {
      bs.lastInBranch = true;
    }
    return s;
  }

  private Blk ifBlock(Node.If n) {
    List<Node.Branch> bs = n.branches();
    for (Node.Branch b : bs) {
      oneLine(b.label());
    }
    if (bs.size() > 2 || bs.size() == 2 && !n.hasElse()) {
      return new Chain(n);
    }
    ActivityLayout.Hex hx = hexOf(n, bs.get(0).condition());
    Seq t = seq(bs.get(0).body(), true);
    if (bs.size() == 1) {
      if (t.empty() || t.onlyClosers()) {
        throw new Unsupported("if without else whose branch is empty or only ends");
      }
      return new Down(hx, t, bs.get(0).label(), null);
    }
    Seq e = seq(bs.get(1).body(), true);
    String l0 = bs.get(0).label();
    String l1 = bs.get(1).label();
    if (t.empty() && e.empty()) {
      throw new Unsupported("if with two empty branches");
    }
    if (t.endsDetached() || e.endsDetached()) {
      throw new Unsupported("branch ending in detach after other elements");
    }
    if (e.empty()) {
      if (l1 != null && !l1.isEmpty()) {
        throw new Unsupported("labelled empty else");
      }
      if (t.onlyClosers()) {
        throw new Unsupported("empty else beside a closed branch");
      }
      return new Down(hx, t, l0, null);
    }
    if (t.empty()) {
      if (e.onlyClosers()) {
        throw new Unsupported("empty then beside a closed branch");
      }
      return new Down(hx, e, l1, l0);
    }
    if (t.onlyClosers() && e.onlyClosers()) {
      throw new Unsupported("if whose branches both only end");
    }
    if (e.onlyClosers()) {
      return new Beside(hx, t, l0, e, l1);
    }
    if (t.onlyClosers()) {
      return new Beside(hx, e, l1, t, l0);
    }
    return new Two(hx, t, e, l0, l1);
  }

  // ------------------------------------------------------------------------------------------------- if / else

  /** Two normal branches (20.4). */
  private final class Two extends Blk {
    final ActivityLayout.Hex hx;
    final Seq t;
    final Seq e;
    final String l0;
    final String l1;
    double d;
    double diamondTop = -1;

    Two(ActivityLayout.Hex hx, Seq t, Seq e, String l0, String l1) {
      this.hx = hx;
      this.t = t;
      this.e = e;
      this.l0 = l0;
      this.l1 = l1;
    }

    @Override
    void measure() {
      t.measure();
      e.measure();
      double hh = hx.w / 2;
      d = Math.max(hx.w + 20, t.er + 20 + e.el);
      double mb = 34 + Math.max(t.h, e.h);
      if (t.open && e.open) {
        diamondTop = mb + 6;
        h = diamondTop + 24;
      } else if (t.open || e.open) {
        h = mb + 6;
      } else {
        h = mb;
        open = false;
      }
      // with one branch closed the open one bends to the axis 5 below the lower end (ACT-03-placement-vertical/
      // one-closed: 170.133 under a stop ending at 165.133), 1 above the nominal bottom
      exit = diamondTop < 0 && open ? mb + 5 : h;
      el = Math.max(d / 2 + t.el + 10, hh + tw(l0));
      er = Math.max(d / 2 + e.er + 10, hh + tw(l1));
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, HEX_H));
      hp.hex = hx;
      label(l0, ax - hh, top + 9.68, true);
      label(l1, ax + hh, top + 9.68, false);
      double c1 = ax - d / 2;
      double c2 = ax + d / 2;
      t.place(c1, top + 34);
      e.place(c2, top + 34);
      double mid = top + 12;
      double bt = top + 34 + t.exit;
      double be = top + 34 + e.exit;
      Node.EdgeStyle s1 = t.firstStyle();
      Node.EdgeStyle s2 = e.firstStyle();
      edges.add(() -> lay.edgeElbowH(mx(ax - hh), my(mid), mx(c1), my(top + 34), s1, true));
      edges.add(() -> lay.edgeElbowH(mx(ax + hh), my(mid), mx(c2), my(top + 34), s2, true));
      if (diamondTop >= 0) {
        add(new Prim(Kind.DIAMOND, ax - 12, top + diamondTop, 24, 24));
        double dc = top + diamondTop + 12;
        edges.add(() -> lay.edgeElbowJoin(mx(c1), my(bt), my(dc), mx(ax - 12)));
        edges.add(() -> lay.edgeElbowJoin(mx(c2), my(be), my(dc), mx(ax + 12)));
      } else if (open) {
        double c = t.open ? c1 : c2;
        double from = t.open ? bt : be;
        double jy = top + exit;
        edges.add(() -> {
          lay.edgeLine(mx(c), my(from), mx(c), my(jy), Node.EdgeStyle.PLAIN);
          lay.edgeLine(mx(c), my(jy), mx(ax), my(jy), Node.EdgeStyle.PLAIN);
        });
      }
    }
  }

  /** The offset of a straight-down branch below the hexagon top: 24 + 24, or 24 + 24.478 with a label (20.5). */
  private static double downTop(String label) {
    return HEX_H + (label == null || label.isEmpty() ? 24 : 24.478);
  }

  /** One branch straight down, the other missing or empty (20.5). */
  private final class Down extends Blk {
    final ActivityLayout.Hex hx;
    final Seq b;
    final String downLabel;
    /** The then label drawn at the right tip when the then branch is empty (16a). */
    final String tipLabel;
    double top0;
    double diamondTop = -1;

    Down(ActivityLayout.Hex hx, Seq b, String downLabel, String tipLabel) {
      this.hx = hx;
      this.b = b;
      this.downLabel = downLabel;
      this.tipLabel = tipLabel;
    }

    @Override
    void measure() {
      b.measure();
      double hh = hx.w / 2;
      top0 = downTop(downLabel);
      double bottom = top0 + b.h;
      if (b.open) {
        diamondTop = bottom + 24;
        h = diamondTop + 24;
      } else {
        h = bottom + 20;
      }
      exit = h;
      el = Math.max(hh, b.el + 10);
      er = Math.max(Math.max(hh + 12, b.er + 22), Math.max(4 + tw(downLabel), hh + tw(tipLabel)));
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, HEX_H));
      hp.hex = hx;
      hp.marginHex = true;
      label(downLabel, ax + 4, top + HEX_H + 10.635, false);
      label(tipLabel, ax + hh, top + 9.68, false);
      b.place(ax, top + top0);
      Node.EdgeStyle es = b.firstStyle();
      edges.add(() -> lay.edgeDown(mx(ax), my(top + HEX_H), my(top + top0), es));
      double bottom = top + top0 + b.exit;
      double mid = top + 12;
      double jy = diamondTop >= 0 ? top + diamondTop + 12 : top + h;
      if (diamondTop >= 0) {
        add(new Prim(Kind.DIAMOND, ax - 12, top + diamondTop, 24, 24));
        edges.add(() -> lay.edgeDown(mx(ax), my(bottom), my(top + diamondTop), Node.EdgeStyle.PLAIN));
      }
      boolean diamond = diamondTop >= 0;
      edges.add(() -> {
        // the else line: 12 right of the tip or 10 right of what the branch draws, after the compressions (20.5)
        double tip = mx(ax + hh);
        double xe = Math.max(tip + 12, b.drawnRight() + 10);
        lay.edgeLine(tip, my(mid), xe, my(mid), Node.EdgeStyle.PLAIN);
        lay.edgeLine(xe, my(mid), xe, my(jy), Node.EdgeStyle.PLAIN);
        if (diamond) {
          lay.edgeHoriz(xe, my(jy), mx(ax + 12));
        } else {
          lay.edgeLine(xe, my(jy), mx(ax), my(jy), Node.EdgeStyle.PLAIN);
        }
      });
    }
  }

  /** A branch that only ends (stop or end) drawn beside the decision, the other straight down (20.5). */
  private final class Beside extends Blk {
    final ActivityLayout.Hex hx;
    final Seq b;
    final String downLabel;
    final Leaf ring;
    final String sideLabel;
    boolean lastInBranch;
    double top0;
    double gap;

    Beside(ActivityLayout.Hex hx, Seq b, String downLabel, Seq side, String sideLabel) {
      this.hx = hx;
      this.b = b;
      this.downLabel = downLabel;
      this.sideLabel = sideLabel;
      if (side.kids.size() != 1 || side.kids.get(0).nothing()) {
        throw new Unsupported("beside branch other than one stop or end");
      }
      if (b.empty()) {
        throw new Unsupported("beside branch with an empty down branch");
      }
      this.ring = (Leaf) side.kids.get(0);
    }

    @Override
    void measure() {
      b.measure();
      ring.measure();
      double hh = hx.w / 2;
      top0 = downTop(downLabel);
      gap = Math.max(22, sideLabel == null || sideLabel.isEmpty() ? 0 : tw(sideLabel) + 11);
      double bottom = top0 + b.h;
      // as the last element of a branch the decision reserves 4 below its down branch, once: a down branch that
      // itself ends in such a decision has reserved it already (Condition-flow-Patient: the join is 10 below)
      boolean reserved = !b.kids.isEmpty() && b.kids.get(b.kids.size() - 1) instanceof Beside in && in.lastInBranch;
      h = bottom + (lastInBranch ? (reserved ? 0 : 4) : top0 - HEX_H);
      exit = top0 + b.exit;
      open = b.open;
      el = Math.max(hh, b.el + 10);
      er = Math.max(hh + gap + 34, b.er + gap + 44);
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, HEX_H));
      hp.hex = hx;
      hp.marginHex = true;
      label(downLabel, ax + 4, top + HEX_H + 10.635, false);
      label(sideLabel, ax + hh, top + 9.68, false);
      double rl = ax + hh + gap;
      double rt = top + (ring.w == 22 ? 1 : 2);
      Prim rp = add(new Prim(Kind.STOP, rl, rt, ring.w, ring.w));
      rp.stop = (Node.Stop) ring.node;
      add(new Prim(Kind.HEAD, rl - 10, top + 8, 10, 8));
      b.place(ax, top + top0);
      Node.EdgeStyle es = b.firstStyle();
      edges.add(() -> lay.edgeDown(mx(ax), my(top + HEX_H), my(top + top0), es));
      edges.add(() -> lay.edgeHoriz(mx(ax + hh), my(top + 12), mx(rl)));
    }
  }

  // ------------------------------------------------------------------------------------------------- elseif

  /** An {@code if} with {@code elseif}: hexagons side by side, one column each, a real or virtual else column (20.7). */
  private final class Chain extends Blk {
    final List<ActivityLayout.Hex> hexes = new ArrayList<>();
    final List<Seq> bodies = new ArrayList<>();
    final List<String> labels = new ArrayList<>();
    final Seq els;
    final String elseLabel;
    double[] xs;
    double[] tops;
    double xe;
    double eTop;
    double jy;
    double leftEdge;

    Chain(Node.If n) {
      List<Node.Branch> bs = n.branches();
      int conds = n.hasElse() ? bs.size() - 1 : bs.size();
      for (int i = 0; i < conds; i++) {
        Node.Branch b = bs.get(i);
        ActivityLayout.Hex hx = lay.new Hex(b.condition(), HEX_MIN);
        if (hx.h > HEX_H + 1e-9) {
          throw new Unsupported("multi-line condition");
        }
        hexes.add(hx);
        bodies.add(seq(b.body(), true));
        labels.add(b.label());
      }
      if (n.hasElse()) {
        els = seq(bs.get(bs.size() - 1).body(), true);
        elseLabel = bs.get(bs.size() - 1).label();
        if (els.empty()) {
          throw new Unsupported("elseif chain with an empty else");
        }
      } else {
        els = null;
        elseLabel = null;
      }
    }

    @Override
    void measure() {
      int n = hexes.size();
      xs = new double[n];
      tops = new double[n];
      double[] colL = new double[n];
      double[] colR = new double[n];
      boolean anyLabel = false;
      double lowest = 0;
      for (int i = 0; i < n; i++) {
        Seq b = bodies.get(i);
        b.measure();
        double sh = Math.max(hexes.get(i).w, 30) / 2;
        colL[i] = Math.max(sh, b.el);
        colR[i] = Math.max(Math.max(sh, b.er), tw(labels.get(i)));
        xs[i] = i == 0 ? 0 : xs[i - 1] + colR[i - 1] + 20 + colL[i];
        boolean lab = labels.get(i) != null && !labels.get(i).isEmpty();
        anyLabel |= lab;
        // a labelled column starts 32.955 below the hexagon bottom, 32.135 in a chain without else (chain-f, if/o)
        tops[i] = HEX_H + (lab ? (els != null ? 32.955 : 32.135) : 20);
        lowest = Math.max(lowest, tops[i] + b.h);
      }
      double right;
      boolean anyOpen = false;
      for (Seq b : bodies) {
        anyOpen |= b.open;
      }
      if (els != null) {
        els.measure();
        xe = xs[n - 1] + colR[n - 1] + 20 + els.el;
        right = xe + els.er;
        double firstH = els.kids.get(0).h;
        eTop = HEX_H + (anyLabel ? 29.477 : 23) - (firstH - 34.133) / 2;
        lowest = Math.max(lowest, eTop + els.h);
        anyOpen |= els.open;
      } else {
        xe = xs[n - 1] + colR[n - 1] + 35;
        right = xe + 15;
        anyOpen = true;
      }
      double axis = (xs[0] - colL[0] + right) / 2;
      for (int i = 0; i < n; i++) {
        xs[i] -= axis;
      }
      xe -= axis;
      leftEdge = -colL[0] + xs[0];
      jy = lowest + 20;
      h = jy;
      exit = h;
      open = anyOpen;
      el = -leftEdge + 10;
      er = right - axis + 10;
    }

    @Override
    void placeAt(double ax, double top) {
      int n = hexes.size();
      for (int i = 0; i < n; i++) {
        ActivityLayout.Hex hx = hexes.get(i);
        double a = ax + xs[i];
        Prim hp = add(new Prim(Kind.HEX, a - hx.w / 2, top, hx.w, HEX_H));
        hp.hex = hx;
        hp.marginHex = i == 0;
        label(labels.get(i), a + 4, top + HEX_H + 10.635, false);
        if (i > 0) {
          add(new Prim(Kind.HEAD, a - hx.w / 2 - 10, top + 8, 10, 8));
          double pt = ax + xs[i - 1] + hexes.get(i - 1).w / 2;
          double lt = a - hx.w / 2;
          edges.add(() -> lay.edgeHoriz(mx(pt), my(top + 12), mx(lt)));
        }
      }
      ActivityLayout.Hex last = hexes.get(n - 1);
      double tip = ax + xs[n - 1] + last.w / 2;
      double e = ax + xe;
      double join = top + jy;
      if (els != null) {
        label(elseLabel, tip, top + 9.68, false);
      }
      add(new Prim(Kind.JOIN_LINE, ax + xs[0], join, e - ax - xs[0], 0));
      for (int i = 0; i < n; i++) {
        Seq b = bodies.get(i);
        double a = ax + xs[i];
        double bt = top + tops[i];
        b.place(a, bt);
        Node.EdgeStyle es = b.firstStyle();
        if (!b.empty()) {
          edges.add(() -> lay.edgeDown(mx(a), my(top + HEX_H), my(bt), es));
        }
        if (b.open) {
          double from = b.empty() ? top + HEX_H : bt + b.exit;
          edges.add(() -> lay.edgeDown(mx(a), my(from), my(join), Node.EdgeStyle.PLAIN));
        }
      }
      if (els != null) {
        double et = top + eTop;
        els.place(e, et);
        Node.EdgeStyle es = els.firstStyle();
        edges.add(() -> lay.edgeElbowH(mx(tip), my(top + 12), mx(e), my(et), es, true));
        if (els.open) {
          edges.add(() -> lay.edgeDown(mx(e), my(et + els.exit), my(join), Node.EdgeStyle.PLAIN));
        }
        double x0 = ax + xs[0];
        edges.add(() -> lay.edgeLine(mx(x0), my(join), mx(e), my(join), Node.EdgeStyle.PLAIN));
      } else {
        // the virtual else column only places the axis; its line is drawn 14 right of the last tip or of what the
        // last column draws (ACT-03-if/o, ACT-03-elseif-lane-distance/chain-f, ACT-03-elseif-three-else/e-none)
        Seq lastBody = bodies.get(n - 1);
        double x0 = ax + xs[0];
        edges.add(() -> {
          double line = Math.max(mx(tip), lastBody.drawnRight()) + 14;
          lay.edgeElbowH(mx(tip), my(top + 12), line, my(join), Node.EdgeStyle.PLAIN, true);
          lay.edgeLine(mx(x0), my(join), line, my(join), Node.EdgeStyle.PLAIN);
        });
      }
    }
  }

  // ------------------------------------------------------------------------------------------------- switch

  /** A switch with two or more cases: lanes packed 20 apart below a centred hexagon (20.8, section 5). */
  private final class SwitchBlk extends Blk {
    final ActivityLayout.Hex hx;
    final List<Seq> bodies = new ArrayList<>();
    final List<String> labels = new ArrayList<>();
    final List<TextLayout> texts = new ArrayList<>();
    double[] lane;
    double[] tops;
    int[] lineCount;
    double baseline;
    double jog;
    double diamondTop = -1;

    SwitchBlk(Node.Switch n) {
      if (n.cases().size() < 2) {
        throw new Unsupported("switch with fewer than two cases");
      }
      hx = hexOf(n, n.condition());
      for (Node.Case c : n.cases()) {
        bodies.add(seq(c.body(), true));
        labels.add(c.label());
        texts.add(c.label() == null || c.label().isEmpty() ? null : lay.label(c.label()));
      }
    }

    @Override
    void measure() {
      int k = bodies.size();
      lane = new double[k];
      tops = new double[k];
      lineCount = new int[k];
      double[] l = new double[k];
      double[] r = new double[k];
      int maxLines = 0;
      boolean anyOpen = false;
      for (int i = 0; i < k; i++) {
        Seq b = bodies.get(i);
        b.measure();
        TextLayout tl = texts.get(i);
        lineCount[i] = lines(tl);
        maxLines = Math.max(maxLines, lineCount[i]);
        l[i] = b.laneExtent(true);
        r[i] = Math.max(b.laneExtent(false), tl == null ? 0 : tl.width());
        lane[i] = i == 0 ? 0 : lane[i - 1] + r[i - 1] + 20 + l[i];
        anyOpen |= b.open;
      }
      double axis = (lane[0] - l[0] + lane[k - 1] + r[k - 1]) / 2;
      double hh = hx.w / 2;
      for (int i = 0; i < k; i++) {
        lane[i] -= axis;
      }
      lane[0] = Math.min(lane[0], -hh - 15);
      lane[k - 1] = Math.max(lane[k - 1], hh + 15);
      boolean oneLine = maxLines <= 1;
      double lead = Math.max(k == 2 ? 30 : 22.955, 8.865 + LABEL_LINE * maxLines);
      baseline = HEX_H + (k >= 3 && oneLine ? 16.112 : 21.455);
      jog = oneLine ? 11.97 : 15.154;
      double lowest = 0;
      el = hh;
      er = hh;
      for (int i = 0; i < k; i++) {
        tops[i] = HEX_H + lead + LABEL_LINE * lineCount[i];
        lowest = Math.max(lowest, tops[i] + bodies.get(i).h);
        el = Math.max(el, l[i] - lane[i]);
        er = Math.max(er, lane[i] + r[i]);
      }
      open = anyOpen;
      if (open) {
        diamondTop = lowest + (k == 2 ? 10 : 20);
        h = diamondTop + 24;
      } else {
        h = lowest;
      }
      exit = h;
    }

    @Override
    void placeAt(double ax, double top) {
      int k = bodies.size();
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, HEX_H));
      hp.hex = hx;
      double mid = top + 12;
      double hb = top + HEX_H;
      for (int i = 0; i < k; i++) {
        double a = ax + lane[i];
        double lt = top + tops[i];
        boolean middle = i > 0 && i < k - 1;
        label(labels.get(i), middle ? Math.min(a, ax) : a, top + baseline + (middle ? 1 : 0), false);
        Seq b = bodies.get(i);
        b.place(a, lt);
        Node.EdgeStyle es = b.firstStyle();
        if (middle) {
          double bend = hb + jog;
          edges.add(() -> {
            lay.edgeLine(mx(ax), my(hb), mx(ax), my(bend), es);
            lay.edgeLine(mx(ax), my(bend), mx(a), my(bend), es);
            lay.edgeDown(mx(a), my(bend), my(lt), es);
          });
        } else {
          double tipX = i == 0 ? ax - hh : ax + hh;
          edges.add(() -> lay.edgeElbowH(mx(tipX), my(mid), mx(a), my(lt), es, true));
        }
      }
      if (diamondTop < 0) {
        return;
      }
      add(new Prim(Kind.SWITCH_JOIN, ax - 12, top + diamondTop, 24, 24));
      double jt = top + diamondTop;
      double jc = jt + 12;
      for (int i = 0; i < k; i++) {
        Seq b = bodies.get(i);
        if (!b.open) {
          continue;
        }
        double a = ax + lane[i];
        double from = top + tops[i] + b.exit;
        if (i > 0 && i < k - 1) {
          edges.add(() -> {
            lay.edgeLine(mx(a), my(from), mx(a), my(jt) - 15, Node.EdgeStyle.PLAIN);
            lay.edgeLine(mx(a), my(jt) - 15, mx(ax), my(jt) - 15, Node.EdgeStyle.PLAIN);
            lay.edgeDown(mx(ax), my(jt) - 15, my(jt), Node.EdgeStyle.PLAIN);
          });
        } else {
          double tipX = i == 0 ? ax - 12 : ax + 12;
          edges.add(() -> lay.edgeElbowJoin(mx(a), my(from), my(jc), mx(tipX)));
        }
      }
    }
  }
}
