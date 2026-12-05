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
  /** One more line of a label (switch case labels, section 5). */
  static final double LABEL_LINE = 12.955;
  static final double HEX_H = 24;
  static final double HEX_MIN = 48;
  /** A straight-down branch ending in a ring (23.8): the else line 30.478 below it, 22 free; the ring 28.434 free. */
  static final double CLOSED_JOIN = 30.478;
  static final double CLOSED_JOIN_FREE = 22;
  static final double CLOSED_RING_FREE = 28.434;
  /** How much lower a decision opening the diagram's first partition starts than an action would (23.1). */
  static final double FIRST_HEX_DROP = 1.776;

  /** Why a diagram is left to the structured layout. */
  static final class Unsupported extends RuntimeException {
    private static final long serialVersionUID = 1L;

    Unsupported(String what) {
      super(what, null, false, false);
    }
  }

  /** The kinds of solid item; {@link #JOIN_LINE} is solid in y only, {@link #HEAD} is drawn with its edge. */
  enum Kind {
    ACTION, START, STOP, HEX, DIAMOND, SWITCH_JOIN, LABEL, HEAD, JOIN_LINE, NOTE,
    /** The 2 px solid end piece of a fork bar, and the bar drawn between its two end pieces (not solid). */
    BAR_END, BAR,
    /** A split line: solid in y only, not part of the canvas (22.3). */
    SPLIT_LINE,
    /**
     * A partition (22.6): its left and right lines (solid in x only), its top and bottom lines (solid in y only),
     * its tab band with the title (solid in both), and the frame drawn between its lines (not solid).
     */
    FRAME_V, FRAME_H, TAB, FRAME,
    /** An invisible piece solid in y only that holds a measured minimum gap open (23.8). */
    SPACER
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
    /** Where a label's first baseline is below the item's solid top (22.1). */
    double baseline;
    /** A note: its text, where its box is drawn relative to the solid span, its size, side and pointer (22.5). */
    Node.Note note;
    double dx;
    double dy;
    double nw;
    double nh;
    boolean left;

    Prim(Kind kind, double x, double y, double w, double h) {
      this.kind = kind;
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
    }

    /** A fork bar's end pieces: the bar is drawn from the first's left to the second's right. */
    Prim barFrom;
    Prim barTo;
    /** A partition frame: its node and its four lines. */
    Node.Partition part;
    Prim fl;
    Prim fr;
    Prim ft;
    Prim fb;
    /** A partition frame: how far right of its left line the title tab ends (23.1). */
    double tabW;
    /**
     * An item that is not solid in y but keeps its distance {@code anchorOff} below {@code anchor} (a beside box whose
     * part above the hexagon blocks nothing, 23.3).
     */
    Prim anchor;
    double anchorOff;
    boolean ghostY;

    boolean solidX() {
      return kind != Kind.JOIN_LINE && kind != Kind.BAR && kind != Kind.SPLIT_LINE && kind != Kind.FRAME_H
          && kind != Kind.FRAME && kind != Kind.SPACER;
    }

    boolean solidY() {
      return kind != Kind.BAR && kind != Kind.FRAME_V && kind != Kind.FRAME && !ghostY;
    }

    /** Furniture that never sets a margin or the canvas. */
    boolean furniture() {
      return kind == Kind.HEAD || kind == Kind.JOIN_LINE || kind == Kind.BAR || kind == Kind.SPLIT_LINE
          || kind == Kind.FRAME || kind == Kind.TAB || kind == Kind.SPACER;
    }

    boolean circle() {
      return kind == Kind.START || kind == Kind.STOP;
    }
  }

  private final ActivityLayout lay;
  private final boolean plain;
  /** Size, line height and ascent of the branch label font (spec 22.1: {@code fl}, {@code LH(fl)}, {@code asc(fl)}). */
  private final double fl;
  private final double lhL;
  private final double ascL;
  /** {@code skinparam Padding} (23.5). */
  private final double pad;
  private final List<Prim> prims = new ArrayList<>();
  private final List<Runnable> edges = new ArrayList<>();
  private Axis xs;
  private Axis ys;
  /** The lowest point an edge-only join reaches on the page, for the canvas. */
  private double edgeBottom = -Double.MAX_VALUE;
  private double tx;
  private double ty;

  private ActivityPlacement(ActivityLayout lay, boolean plain) {
    this.lay = lay;
    this.plain = plain;
    this.fl = lay.fontSizes()[1];
    this.lhL = lay.labelLineHeight();
    this.ascL = lay.labelAscent();
    this.pad = lay.padding();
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
    if (lay.placementQuirks()) {
      throw new Unsupported("hline, shadowing or a condition style");
    }
    Seq s = seq(d.body(), false);
    if (s.kids.isEmpty()) {
      throw new Unsupported("empty diagram");
    }
    if (s.kids.get(0) instanceof PartBlk pb) {
      pb.firstInDiagram = true;
    }
    s.measure();
    return s;
  }

  private ActivityLayout.Result run(Seq root, double offsetY) {
    // the deadline is polled through every step and checked once more before returning, so a layout that ends after
    // its budget is the budget error, not an image (decision 1390 F2; the measurer may be slow on any text)
    lay.tick();
    root.place(0, 0);
    lay.tick();
    // step 2 and 3: the global compressions
    List<double[]> sx = new ArrayList<>();
    List<double[]> sy = new ArrayList<>();
    for (Prim p : prims) {
      lay.tick();
      if (p.solidX()) {
        sx.add(new double[] {p.x, p.x + p.w});
      }
      if (p.solidY()) {
        sy.add(new double[] {p.y, p.y + p.h});
      }
    }
    xs = Axis.of(sx, X_LIMIT);
    lay.tick();
    ys = Axis.of(sy, Y_LIMIT);
    lay.tick();
    for (Prim p : prims) {
      lay.tick();
      p.x = p.solidX() ? xs.map(p.x) : p.x;
      p.y = p.solidY() ? ys.map(p.y) : p.y;
    }
    for (Prim p : prims) {
      if (p.anchor != null) {
        p.y = p.anchor.y + p.anchorOff;
      }
    }
    // step 4: translation to the margins (20.10)
    double shift = plain ? ActivityLayout.PLAIN_SHIFT : 0;
    double left = Double.MAX_VALUE;
    double down = -Double.MAX_VALUE;
    for (Prim p : prims) {
      if (p.furniture()) {
        continue;
      }
      // labels, circles and notes reach 15, everything else 16 (20.10; a note: ACT-12-placement-notes-side/nl,
      // ACT-12-notes/f, where a note on start sets the top)
      double eff = p.kind == Kind.LABEL || p.circle() ? p.x + 1 : p.marginHex ? p.x - 9
          : p.kind == Kind.NOTE ? p.x + p.dx + 1 : p.x;
      if (p.kind != Kind.FRAME_H) {
        left = Math.min(left, eff);
      }
      if (p.kind == Kind.FRAME_V) {
        continue;
      }
      if (p.kind != Kind.LABEL) {
        down = Math.max(down, p.kind == Kind.NOTE ? 15 - (p.y + p.dy) : (p.circle() ? 15 : 16) - p.y);
      }
    }
    tx = 16 - shift - left;
    ty = down - shift + offsetY;
    for (Prim p : prims) {
      if (p.solidX()) {
        p.x += tx;
      }
      if (p.solidY() || p.anchor != null) {
        p.y += ty;
      }
    }
    for (Prim p : prims) {
      lay.tick();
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
        case NOTE -> right = Math.max(right, p.x + p.dx + p.nw + 1);
        case HEX, DIAMOND, SWITCH_JOIN, START, STOP, BAR_END, FRAME_V -> right = Math.max(right, p.x + p.w);
        // the tab may end beyond a compressed frame's right line; it reaches 1 further (23.1: tab-overhang 166)
        case FRAME -> right = Math.max(right, p.fl.x + p.tabW + 1);
        default -> {
        }
      }
      if (p.kind == Kind.NOTE) {
        // a note reaches 1 further right and down than its box (ACT-12-notes/g: a note on the last stop)
        bottom = Math.max(bottom, p.y + p.dy + p.nh + 1);
      } else if (p.kind != Kind.LABEL && p.kind != Kind.HEAD && p.kind != Kind.BAR && p.kind != Kind.SPLIT_LINE
          && p.kind != Kind.FRAME_V && p.kind != Kind.FRAME && p.kind != Kind.TAB && p.kind != Kind.SPACER) {
        bottom = Math.max(bottom, p.y + p.h);
      }
      if (p.solidX() && p.kind != Kind.FRAME_H) {
        minX = Math.min(minX, p.x);
      }
    }
    // a join drawn by an edge alone (a missing endif) reaches 1 below its line (23.4: missing-endif 192)
    bottom = Math.max(bottom, edgeBottom);
    lay.tick();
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
      case LABEL -> lay.drawLabel(p.text, p.x, p.y + p.baseline);
      case FRAME -> lay.emitPartitionFrame(p.part, p.fl.x, p.ft.y, p.fr.x + p.fr.w - p.fl.x, p.fb.y - p.ft.y);
      case BAR -> lay.emitBar(p.barFrom.x, p.barFrom.y, p.barTo.x + p.barTo.w - p.barFrom.x);
      case NOTE -> lay.drawNote(p.note, p.text, p.x + p.dx, p.y + p.dy, p.nw, p.nh, p.y + p.dy + p.nh / 2, p.left,
          !p.note.floating());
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

  private int lines(TextLayout tl) {
    return tl == null ? 0 : (int) Math.max(1, Math.round(tl.height() / lhL));
  }

  private int lines(String raw) {
    return raw == null || raw.isEmpty() ? 0 : lines(lay.label(raw));
  }

  /**
   * A label with its first baseline at {@code baseline}, solid from {@code 0.88 fl} above it to {@code 1.5 fl / 11}
   * below its last line (20.2: 9.68 and 1.5 at 11 px; 22.1 gives 0.136 fl); null when there is none.
   */
  private Prim label(String raw, double x, double baseline, boolean rightAligned) {
    if (raw == null || raw.isEmpty()) {
      return null;
    }
    return labelSpan(raw, x, baseline, rightAligned, baseline - 0.88 * fl);
  }

  /**
   * A tip label (then, else, beside and {@code is} labels): its block ends at the hexagon's vertical centre and it is
   * solid in y from {@code first baseline - LH(fl) + 11.5} (22.1).
   */
  private Prim tipLabel(String raw, double x, double hexTop, double hexH, boolean rightAligned) {
    if (raw == null || raw.isEmpty()) {
      return null;
    }
    // a style Padding moves a tip label P further out and P up (23.5)
    double baseline = hexTop + hexH / 2 - lines(raw) * lhL + ascL - pad;
    return labelSpan(raw, x + (rightAligned ? -pad : pad), baseline, rightAligned, baseline - lhL + 11.5);
  }

  private Prim labelSpan(String raw, double x, double baseline, boolean rightAligned, double top) {
    TextLayout tl = lay.label(raw);
    double bottom = baseline + lhL * (lines(tl) - 1) + 1.5 * fl / 11;
    Prim p = new Prim(Kind.LABEL, rightAligned ? x - tl.width() : x, top, tl.width(), bottom - top);
    p.text = tl;
    p.baseline = baseline - top;
    return add(p);
  }

  /** The 11 px one-line labels the elseif and switch rules were measured with (20.7, 20.8). */
  private void elevenPx(String raw) {
    if (Math.abs(fl - 11) > 1e-9) {
      throw new Unsupported("elseif or switch with a label font other than 11 px");
    }
  }

  /** A one-line label, as the model needs for elseif labels. */
  private void oneLine(String raw) {
    if (lines(raw) > 1) {
      throw new Unsupported("multi-line branch label");
    }
  }

  private ActivityLayout.Hex hexOf(Object key, String cond) {
    return lay.hex(key, cond);
  }

  private ActivityLayout.Hex oneLineHex(Object key, String cond) {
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
    /** Where the edge from the previous element arrives (local y): the top unless a taller note centres the element. */
    double entry;
    /** The first and the next free index of this block's items in {@link #prims}. */
    int from;
    int to;

    abstract void measure();

    abstract void placeAt(double ax, double top);

    /** How far a tip label of several lines rises above the hexagon top (22.1); the block starts there. */
    double rise;
    /** The part of {@code h} below the last drawn item: 6 per both-closed decision, a beside decision's 4 (22.2). */
    double trail;

    final void place(double ax, double top) {
      from = prims.size();
      placeAt(ax, top + rise);
      to = prims.size();
    }

    /**
     * Makes room above the hexagon for the tip labels {@code labels}: a label block ends at the hexagon centre and is
     * solid from {@code first baseline - LH + 11.5}, so a label of several lines reaches above the hexagon, and the
     * gap before the decision is measured to it (22.1, ACT-15-placement-fonts/l2, l3). Call at the end of measure.
     */
    final void riseFor(double hexH, String... labels) {
      double r = 0;
      for (String l : labels) {
        int n = lines(l);
        if (n > 0) {
          r = Math.max(r, n * lhL - hexH / 2 - ascL + lhL - 11.5);
        }
      }
      rise = r;
      h += r;
      exit += r;
      entry += r;
    }

    boolean nothing() {
      return false;
    }

    /** The true (drawn) half-widths a fork lane packs with: the padded extents unless the block says otherwise (22.3). */
    double trueL() {
      return el;
    }

    double trueR() {
      return er;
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

  /** An action, start, stop, end, or detach/kill (which draws nothing), with at most one note (22.5). */
  private final class Leaf extends Blk {
    final Node node;
    final Kind kind;
    final double w;
    /** The element's own height; {@code h} is larger when a taller note centres the element in its block. */
    final double own;
    Node.Note note;
    TextLayout noteText;
    double nw;
    double nh;
    double elemTop;
    double noteTop;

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
      own = h;
    }

    @Override
    double trueL() {
      return kind == null ? 0 : note != null && noteLeft() ? w / 2 + 20 + nw : w / 2;
    }

    @Override
    double trueR() {
      return kind == null ? 0 : note != null && !noteLeft() ? w / 2 + 20 + nw : w / 2;
    }

    /** A note drawn without a side is a left note (22.5). */
    boolean noteLeft() {
      return note.sideless() || "left".equals(note.side());
    }

    @Override
    void measure() {
      el = kind == null ? 0 : Math.max(w / 2, 15);
      er = el;
      h = own;
      elemTop = 0;
      if (note != null) {
        // the side's extent grows to the note's far edge; a taller note centres its element (22.5)
        noteText = lay.noteText(note);
        nw = noteText.width() + lay.noteTrailing(note, noteText.width()) + 21;
        nh = noteText.height() + 10;
        double far = w / 2 + 20 + nw;
        if (noteLeft()) {
          el = Math.max(el, far);
        } else {
          er = Math.max(er, far);
        }
        h = Math.max(own, nh);
        elemTop = (h - own) / 2;
        noteTop = (h - nh) / 2;
      }
      entry = elemTop;
      exit = elemTop + own;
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
      Prim p = add(new Prim(kind, ax - w / 2, top + elemTop, w, own));
      if (node instanceof Node.Action a) {
        p.action = a;
      } else if (node instanceof Node.Stop sp) {
        p.stop = sp;
      }
      if (note != null) {
        // solid in x over the note and, when attached, its 20 px pointer gap; in y from the element's top to the
        // note's bottom (22.5)
        boolean left = noteLeft();
        double nx = left ? ax - w / 2 - 20 - nw : ax + w / 2 + 20;
        double sx = note.floating() ? nx : left ? nx : ax + w / 2;
        double sw = note.floating() ? nw : nw + 20;
        // a taller note is solid from 10 below its own top, below its folded corner (ACT-12-placement-notes-side/ntall)
        double ny = top + noteTop;
        double sy = Math.min(top + elemTop, ny + 10);
        Prim np = add(new Prim(Kind.NOTE, sx, sy, sw, Math.max(ny + nh - sy, 0)));
        np.note = note;
        np.text = noteText;
        np.dx = nx - sx;
        np.dy = ny - sy;
        np.nw = nw;
        np.nh = nh;
        np.left = left;
      }
    }
  }

  /**
   * A {@code label}: an open element of size 0 that takes part in the sequence like any other (35 before the next
   * element), drawn as nothing and solid in neither projection, so its rows compress unless something beside them
   * holds them open (23.4: label-first-in-branch keeps 35 beside the other branch; ACT-14-label-goto/e, two labels
   * between start and stop, keeps 20); the edges run through it.
   */
  private final class Mark extends Blk {
    @Override
    void measure() {
      h = 0;
      el = 0;
      er = 0;
      entry = 0;
      exit = 0;
      open = true;
    }

    @Override
    void placeAt(double ax, double top) {
      // nothing is drawn and nothing is solid
    }

    @Override
    double trueL() {
      return 0;
    }

    @Override
    double trueR() {
      return 0;
    }
  }

  /** Children stacked on one axis, 35 apart after an open child and 10 after a closed one (20.3). */
  private final class Seq extends Blk {
    final List<Blk> kids = new ArrayList<>();
    final List<Node.EdgeStyle> ins = new ArrayList<>();
    /** An arrow after the last element (its label and style), drawn by whatever the sequence leads into. */
    String trailLabel;
    Node.EdgeStyle trailStyle;
    /** Whether the block that holds this sequence places a trailing labelled arrow. */
    boolean trailOk;
    double[] tops;

    boolean empty() {
      return kids.isEmpty();
    }

    /** The style of the edge into the first drawable element (labels draw nothing; decision 1390 F1). */
    Node.EdgeStyle firstStyle() {
      for (int i = 0; i < kids.size(); i++) {
        if (!(kids.get(i) instanceof Mark)) {
          return ins.get(i);
        }
      }
      return Node.EdgeStyle.PLAIN;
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

    @Override
    double trueL() {
      double r = 0;
      for (Blk b : kids) {
        r = Math.max(r, b.trueL());
      }
      return r;
    }

    @Override
    double trueR() {
      double r = 0;
      for (Blk b : kids) {
        r = Math.max(r, b.trueR());
      }
      return r;
    }

    /** Ends in detach or kill after other elements. */
    boolean endsDetached() {
      return kids.size() >= 2 && kids.get(kids.size() - 1).nothing();
    }

    /** Exactly one action (without a note) followed by detach or kill (23.3). */
    boolean oneActionDetached() {
      return kids.size() == 2 && kids.get(0) instanceof Leaf l && l.kind == Kind.ACTION && l.note == null
          && kids.get(1).nothing();
    }

    @Override
    void measure() {
      if (trailLabel != null && !trailOk) {
        throw new Unsupported("labelled arrow at the end of a flow");
      }
      tops = new double[kids.size()];
      double y = 0;
      el = 0;
      er = 0;
      for (int i = 0; i < kids.size(); i++) {
        lay.tick();
        Blk k = kids.get(i);
        k.measure();
        // after a closed child the next item is 10 below its last drawn item, whatever trail it carries (22.2)
        Blk prev = i == 0 ? null : kids.get(i - 1);
        double gap = prev == null || k.nothing() ? 0 : k instanceof PartBlk pb ? GAP_CLOSED + pb.drop
            : prev.open ? GAP_OPEN : GAP_CLOSED - prev.trail;
        tops[i] = y + gap;
        y = tops[i] + k.h;
        el = Math.max(el, k.el);
        er = Math.max(er, k.er);
      }
      h = y;
      // the edge to what follows leaves where the last child lets it (a beside decision: its down branch's end); edges
      // run through a label, so the entry is the first other child's and the exit the last other child's (23.4)
      int fi = 0;
      while (fi < kids.size() - 1 && kids.get(fi) instanceof Mark) {
        fi++;
      }
      int li = kids.size() - 1;
      while (li > 0 && kids.get(li) instanceof Mark) {
        li--;
      }
      exit = kids.isEmpty() ? 0 : tops[li] + kids.get(li).exit;
      entry = kids.isEmpty() ? 0 : tops[fi] + kids.get(fi).entry;
      trail = kids.isEmpty() ? 0 : kids.get(kids.size() - 1).trail;
      open = kids.isEmpty() || kids.get(kids.size() - 1).open;
    }

    @Override
    void placeAt(double ax, double top) {
      int last = -1;
      for (int i = 0; i < kids.size(); i++) {
        lay.tick();
        Blk k = kids.get(i);
        k.place(ax, top + tops[i]);
        if (k instanceof Mark) {
          continue;
        }
        if (last >= 0 && kids.get(last).open && !k.nothing()) {
          Blk p = kids.get(last);
          double y1 = top + tops[last] + p.exit;
          double y2 = top + tops[i] + k.entry;
          Node.EdgeStyle es = ins.get(i);
          edges.add(() -> lay.edgeDown(mx(ax), my(y1), my(y2), es));
        }
        last = i;
      }
    }
  }

  private Seq seq(List<Node> nodes, boolean branch) {
    Seq s = new Seq();
    Node.EdgeStyle pending = null;
    String pendingLabel = null;
    for (Node n : nodes) {
      lay.tick();
      if (n instanceof Node.Arrow a) {
        pending = a.style();
        pendingLabel = a.label();
        continue;
      }
      if (n instanceof Node.Label) {
        // a label draws nothing and the edges run through it, so the arrow before it (style and label) belongs to the
        // next drawable element, as in the structured layout's flow (decision 1390 F1)
        s.kids.add(new Mark());
        s.ins.add(Node.EdgeStyle.PLAIN);
        continue;
      }
      // a labelled arrow is placed only where it ends a sequence (a repeat body, an empty branch); a hidden one only
      // into detach or kill, which draw nothing
      if (pendingLabel != null || pending != null && pending.hidden() && !(n instanceof Node.Detach)) {
        throw new Unsupported("labelled or hidden arrow");
      }
      pendingLabel = null;
      if (n instanceof Node.Note note) {
        if (s.kids.isEmpty() || !(s.kids.get(s.kids.size() - 1) instanceof Leaf l) || l.kind == null
            || l.note != null) {
          throw new Unsupported("note on a block, before any element, or a second note on one element");
        }
        l.note = note;
        continue;
      }
      Blk b;
      if (n instanceof Node.Action || n instanceof Node.Start || n instanceof Node.Stop
          || n instanceof Node.Detach) {
        b = new Leaf(n);
      } else if (n instanceof Node.If x) {
        b = ifBlock(x);
      } else if (n instanceof Node.Switch sw) {
        b = new SwitchBlk(sw);
      } else if (n instanceof Node.Fork f) {
        b = new ForkBlk(f);
      } else if (n instanceof Node.Repeat r) {
        b = new RepeatBlk(r);
      } else if (n instanceof Node.Partition pt) {
        b = new PartBlk(pt);
      } else {
        throw new Unsupported(n.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT));
      }
      s.kids.add(b);
      s.ins.add(pending == null ? Node.EdgeStyle.PLAIN : pending);
      pending = null;
    }
    if (pending != null) {
      if (pending.hidden()) {
        throw new Unsupported("hidden arrow at the end of a flow");
      }
      s.trailLabel = pendingLabel;
      s.trailStyle = pending;
    }
    if (branch && !s.kids.isEmpty() && s.kids.get(s.kids.size() - 1) instanceof Beside bs) {
      bs.lastInBranch = true;
    }
    // a bare repeat while that leads through a hidden arrow into detach draws no diamond: its condition is a point on
    // the return line (corpus workflow-basic; observed once, decision 1385)
    for (int i = 0; i + 1 < s.kids.size(); i++) {
      if (s.kids.get(i) instanceof RepeatBlk rb && rb.hx == null && s.kids.get(i + 1).nothing()
          && s.ins.get(i + 1).hidden()) {
        rb.pointCond = true;
      }
    }
    return s;
  }

  /** Whether a flow ends closed (stop, end, detach, kill, or a decision or switch all of whose branches close). */
  private static boolean closes(List<Node> nodes) {
    for (int i = nodes.size() - 1; i >= 0; i--) {
      Node n = nodes.get(i);
      if (n instanceof Node.Arrow || n instanceof Node.Note || n instanceof Node.Label) {
        continue;
      }
      if (n instanceof Node.Stop || n instanceof Node.Detach) {
        return true;
      }
      if (n instanceof Node.If x) {
        if (!x.hasElse()) {
          return false;
        }
        for (Node.Branch b : x.branches()) {
          if (!closes(b.body())) {
            return false;
          }
        }
        return true;
      }
      if (n instanceof Node.Switch sw) {
        for (Node.Case c : sw.cases()) {
          if (!closes(c.body())) {
            return false;
          }
        }
        return true;
      }
      return false;
    }
    return false;
  }

  private Blk ifBlock(Node.If n) {
    List<Node.Branch> bs = n.branches();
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
    // a branch of one action and detach (or kill) beside an open one is drawn beside the decision (23.3)
    if (e.oneActionDetached() && !closes(bs.get(0).body())) {
      return new DetachBeside(hx, t, l0, e, l1);
    }
    if (t.oneActionDetached() && !closes(bs.get(1).body())) {
      return new DetachBeside(hx, e, l1, t, l0);
    }
    if (t.endsDetached() && e.endsDetached()) {
      throw new Unsupported("both branches ending in detach after other elements");
    }
    if (e.empty()) {
      if (t.onlyClosers()) {
        throw new Unsupported("empty else beside a closed branch");
      }
      // the label of an empty else sits at the right tip (23.8: then-stop-empty-else)
      return new Down(hx, t, l0, l1 == null || l1.isEmpty() ? null : l1);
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
    Two two = new Two(hx, t, e, l0, l1);
    two.unclosed = n.unclosed();
    return two;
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
    /** Still open at {@code @enduml}: with one branch closed, the open one ends 48 below its end (23.4). */
    boolean unclosed;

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
      double mb = hx.h + 10 + Math.max(t.h, e.h);
      if (t.open && e.open) {
        // a style Padding puts the join 2P lower (23.5)
        diamondTop = mb + 6 + 2 * pad;
        h = diamondTop + 24;
      } else if (t.open || e.open) {
        h = mb + 6;
      } else {
        // both closed: 6 of trailing space below the lower branch end, accumulating through nested ones (22.2)
        h = mb + 6;
        trail = 6 + (t.h >= e.h ? t.trail : e.trail);
        open = false;
      }
      // with one branch closed the open one bends to the axis 5 below the lower end (ACT-03-placement-vertical/
      // one-closed: 170.133 under a stop ending at 165.133), 1 above the nominal bottom
      exit = diamondTop < 0 && open ? mb + 5 : h;
      el = Math.max(d / 2 + t.el + 10, hh + tw(l0));
      er = Math.max(d / 2 + e.er + 10, hh + tw(l1));
      entry = 0;
      riseFor(hx.h, l0, l1);
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, hx.h));
      hp.hex = hx;
      tipLabel(l0, ax - hh, top, hx.h, true);
      tipLabel(l1, ax + hh, top, hx.h, false);
      double c1 = ax - d / 2;
      double c2 = ax + d / 2;
      double bt0 = top + hx.h + 10;
      t.place(c1, bt0);
      e.place(c2, bt0);
      double mid = top + hx.h / 2;
      double bt = bt0 + t.exit;
      double be = bt0 + e.exit;
      Node.EdgeStyle s1 = t.firstStyle();
      Node.EdgeStyle s2 = e.firstStyle();
      edges.add(() -> lay.edgeElbowH(mx(ax - hh), my(mid), mx(c1), my(bt0 + t.entry), s1, true));
      edges.add(() -> lay.edgeElbowH(mx(ax + hh), my(mid), mx(c2), my(bt0 + e.entry), s2, true));
      if (diamondTop >= 0) {
        add(new Prim(Kind.DIAMOND, ax - 12, top + diamondTop, 24, 24));
        double dc = top + diamondTop + 12;
        edges.add(() -> lay.edgeElbowJoin(mx(c1), my(bt), my(dc), mx(ax - 12)));
        edges.add(() -> lay.edgeElbowJoin(mx(c2), my(be), my(dc), mx(ax + 12)));
      } else if (open && unclosed) {
        // a missing endif: the open branch runs on 48 below its end and turns to the axis; nothing follows (23.4)
        double c = t.open ? c1 : c2;
        double from = t.open ? bt : be;
        edges.add(() -> {
          double jy = my(from) + 48;
          lay.edgeLine(mx(c), my(from), mx(c), jy, Node.EdgeStyle.PLAIN);
          lay.edgeLine(mx(c), jy, mx(ax), jy, Node.EdgeStyle.PLAIN);
          edgeBottom = Math.max(edgeBottom, jy + 1);
        });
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

  /**
   * The offset of a straight-down branch below the hexagon top: hexagon + 24, or hexagon + 18 + LH(fl) n / 2 with a
   * label of n lines (20.5: 24.478 at 11 px; UC_eMed_01_01_plancheck: 26.05 at Arial 14).
   */
  private double downTop(ActivityLayout.Hex hx, String label) {
    return hx.h + (label == null || label.isEmpty() ? 24 : 18 + lines(label) * lhL / 2) + pad;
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
    /** The branch ends in a stop or end ring (23.8). */
    boolean ringEnd;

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
      top0 = downTop(hx, downLabel);
      double bottom = top0 + b.h;
      ringEnd = !b.open && b.kids.get(b.kids.size() - 1) instanceof Leaf lf && lf.kind == Kind.STOP;
      if (b.open) {
        diamondTop = bottom + 24;
        h = diamondTop + 24;
      } else if (ringEnd) {
        // a branch ending in stop or end: the else line returns 30.478 below the ring, 22 when free (23.8)
        h = bottom + CLOSED_JOIN;
      } else {
        h = bottom + 20;
      }
      exit = h;
      el = Math.max(hh, b.el + 10);
      er = Math.max(Math.max(hh + 12, b.er + 22), Math.max(4 + tw(downLabel), hh + tw(tipLabel)));
      entry = 0;
      riseFor(hx.h, tipLabel);
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, hx.h));
      hp.hex = hx;
      hp.marginHex = true;
      label(downLabel, ax + 4 + pad, top + hx.h + ascL + pad, false);
      tipLabel(tipLabel, ax + hh, top, hx.h, false);
      b.place(ax, top + top0);
      if (ringEnd) {
        // the measured gaps of 23.8: the ring 28.434 (end 27.434) below the element above it when free, 35 when held;
        // the else line 22 below the ring when free, 30.478 when held. Solid pieces above the ring and below it keep
        // the excess over 20 when the gaps compress.
        Prim ring = prims.get(prims.size() - 1);
        double above = (ring.h < 22 ? CLOSED_RING_FREE - 1 : CLOSED_RING_FREE) - Y_LIMIT;
        add(new Prim(Kind.SPACER, ax, ring.y - above, 0, above));
        add(new Prim(Kind.SPACER, ax, ring.y + ring.h, 0, CLOSED_JOIN_FREE - Y_LIMIT));
        add(new Prim(Kind.JOIN_LINE, ax, top + h, 0, 0));
      }
      Node.EdgeStyle es = b.firstStyle();
      edges.add(() -> lay.edgeDown(mx(ax), my(top + hx.h), my(top + top0 + b.entry), es));
      double bottom = top + top0 + b.exit;
      double mid = top + hx.h / 2;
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
      top0 = downTop(hx, downLabel);
      gap = Math.max(22, sideLabel == null || sideLabel.isEmpty() ? 0 : tw(sideLabel) + 11);
      double bottom = top0 + b.h;
      // as the last element of a branch the decision reserves max(4, t) below its down branch's last drawn item,
      // where t is that branch's own trail, so nested beside decisions do not add 4 twice (22.2, 1377 C5)
      if (lastInBranch) {
        trail = Math.max(4, b.trail);
        h = bottom - b.trail + trail;
      } else {
        h = bottom + top0 - hx.h;
      }
      exit = top0 + b.exit;
      open = b.open;
      el = Math.max(hh, b.el + 10);
      er = Math.max(hh + gap + 34, b.er + gap + 44);
      entry = 0;
      riseFor(hx.h, sideLabel);
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, hx.h));
      hp.hex = hx;
      hp.marginHex = true;
      label(downLabel, ax + 4 + pad, top + hx.h + ascL + pad, false);
      tipLabel(sideLabel, ax + hh, top, hx.h, false);
      double rl = ax + hh + gap;
      // the ring is centred vertically on the hexagon (stop r 11 at top 1, end r 10 at top 2 beside a 24 hexagon)
      double rt = top + (hx.h - ring.w) / 2;
      Prim rp = add(new Prim(Kind.STOP, rl, rt, ring.w, ring.w));
      rp.stop = (Node.Stop) ring.node;
      add(new Prim(Kind.HEAD, rl - 10, top + hx.h / 2 - 4, 10, 8));
      b.place(ax, top + top0);
      Node.EdgeStyle es = b.firstStyle();
      edges.add(() -> lay.edgeDown(mx(ax), my(top + hx.h), my(top + top0 + b.entry), es));
      edges.add(() -> lay.edgeHoriz(mx(ax + hh), my(top + hx.h / 2), mx(rl)));
    }
  }

  /**
   * A branch of exactly one action and {@code detach} / {@code kill} drawn beside the decision, the other branch straight
   * down (23.3): the box is centred on the hexagon, {@code max(lw + w/2, w)} right of the tip, solid in x and in y only
   * from the hexagon top down; there is no join.
   */
  private final class DetachBeside extends Blk {
    final ActivityLayout.Hex hx;
    final Seq b;
    final String downLabel;
    final Leaf box;
    final String sideLabel;
    double top0;
    double off;

    DetachBeside(ActivityLayout.Hex hx, Seq b, String downLabel, Seq side, String sideLabel) {
      this.hx = hx;
      this.b = b;
      this.downLabel = downLabel;
      this.sideLabel = sideLabel;
      this.box = (Leaf) side.kids.get(0);
      // the label of an arrow that is all an empty down branch holds is not drawn (corpus workflow-basic)
      b.trailOk = b.empty();
    }

    @Override
    void measure() {
      b.measure();
      box.measure();
      double hh = hx.w / 2;
      top0 = downTop(hx, downLabel);
      off = Math.max(tw(sideLabel) + 2 * pad + box.w / 2, box.w);
      double bottom = top0 + b.h;
      h = b.open ? bottom + top0 - hx.h : bottom;
      exit = top0 + b.exit;
      if (b.empty()) {
        // an empty down branch (its arrow's label is not drawn): the block is as tall as the box, measured from the
        // hexagon top (corpus workflow-basic: the labelled edge leaves 38.133 below the hexagon top; decision 1385)
        h = Math.max(hx.h, box.own);
        exit = h;
      }
      open = b.open;
      trail = b.open ? 0 : b.trail;
      el = Math.max(hh, b.el + 10);
      // measured in fork lanes (ACT-11-placement-detach-beside/fork-lane-*); 1 more at the minimum hexagon (23.10)
      er = off + box.w + Math.max(hh + 12, b.er + 22) + (Math.abs(hh - HEX_MIN / 2) < 1e-9 ? 1 : 0);
      entry = 0;
      riseFor(hx.h, sideLabel);
    }

    @Override
    double trueL() {
      return el;
    }

    @Override
    double trueR() {
      return er;
    }

    @Override
    void placeAt(double ax, double top) {
      double hh = hx.w / 2;
      // drawn in the oracle's order: the down branch, its label, the hexagon, the side label, the box (workflow-basic)
      if (!b.empty()) {
        b.place(ax, top + top0);
      }
      label(downLabel, ax + 4 + pad, top + hx.h + ascL + pad, false);
      Prim hp = add(new Prim(Kind.HEX, ax - hh, top, hx.w, hx.h));
      hp.hex = hx;
      hp.marginHex = true;
      tipLabel(sideLabel, ax + hh, top, hx.h, false);
      double bl = ax + hh + off;
      double bt = top + (hx.h - box.own) / 2;
      // the box is solid in x over its width and in y only below the hexagon top (23.3)
      Prim solid = add(new Prim(Kind.HEAD, bl, top, box.w, Math.max(bt + box.own - top, 0)));
      Prim bp = add(new Prim(Kind.ACTION, bl, bt, box.w, box.own));
      bp.action = (Node.Action) box.node;
      bp.ghostY = true;
      bp.anchor = solid;
      bp.anchorOff = bt - top;
      add(new Prim(Kind.HEAD, bl - 10, top + hx.h / 2 - 4, 10, 8));
      edges.add(() -> lay.edgeHoriz(mx(ax + hh), my(top + hx.h / 2), mx(bl)));
      if (b.empty()) {
        edges.add(() -> lay.edgeLine(mx(ax), my(top + hx.h), mx(ax), my(top + exit), Node.EdgeStyle.PLAIN));
        return;
      }
      Node.EdgeStyle es = b.firstStyle();
      edges.add(() -> lay.edgeDown(mx(ax), my(top + hx.h), my(top + top0 + b.entry), es));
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
      for (Node.Branch b : bs) {
        elevenPx(b.label());
        oneLine(b.label());
      }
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
          edges.add(() -> lay.edgeDown(mx(a), my(top + HEX_H), my(bt + b.entry), es));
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
        edges.add(() -> lay.edgeElbowH(mx(tip), my(top + 12), mx(e), my(et + els.entry), es, true));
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
      hx = oneLineHex(n, n.condition());
      for (Node.Case c : n.cases()) {
        elevenPx(c.label());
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
            lay.edgeDown(mx(a), my(bend), my(lt + b.entry), es);
          });
        } else {
          double tipX = i == 0 ? ax - hh : ax + hh;
          edges.add(() -> lay.edgeElbowH(mx(tipX), my(mid), mx(a), my(lt + b.entry), es, true));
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

  // ------------------------------------------------------------------------------------------------- fork / split

  /**
   * {@code fork} and {@code split} (22.3): lanes packed by their true extents 28 apart with 14 outer margins, the
   * diagram axis at the bar centre, lanes 20 below the top bar and centred vertically, the bottom bar 20 below the
   * lowest lane end (10 when every lane is closed). Only 2 px at each bar end is solid.
   */
  private final class ForkBlk extends Blk {
    final boolean split;
    final List<Seq> lanes = new ArrayList<>();
    double[] axes;
    double[] tops;
    double barH;
    double bottomBar;
    double right;

    ForkBlk(Node.Fork n) {
      split = n.split();
      if (!n.end().equals("fork") && !n.end().equals("split")) {
        throw new Unsupported("end merge or a labelled end fork");
      }
      for (List<Node> b : n.branches()) {
        Seq s = seq(b, true);
        for (Blk k : s.kids) {
          if (k instanceof ForkBlk) {
            throw new Unsupported("fork in a fork lane");
          }
        }
        lanes.add(s);
      }
    }

    @Override
    void measure() {
      int k = lanes.size();
      axes = new double[k];
      tops = new double[k];
      double x = 14;
      double hl = 0;
      boolean anyOpen = false;
      for (int i = 0; i < k; i++) {
        Seq b = lanes.get(i);
        b.measure();
        if (b.empty()) {
          axes[i] = x;
          x += 28;
          anyOpen = true;
        } else {
          axes[i] = x + b.trueL();
          x = axes[i] + b.trueR() + 28;
          anyOpen |= b.open;
        }
        hl = Math.max(hl, b.h);
      }
      right = x - 28 + 14;
      for (int i = 0; i < k; i++) {
        axes[i] -= right / 2;
      }
      barH = split ? 0 : 6;
      double top = barH + 20;
      double low = 0;
      for (int i = 0; i < k; i++) {
        Seq b = lanes.get(i);
        tops[i] = top + (hl - b.h) / 2;
        low = Math.max(low, (hl - b.h) / 2 + b.h - b.trail);
      }
      bottomBar = top + low + (anyOpen ? 20 : 10);
      h = bottomBar + barH;
      // a split's edges leave its 1.5 px line from below
      exit = split ? bottomBar + 1.5 : h;
      open = true;
      el = right / 2;
      er = right / 2;
    }

    private void bar(double ax, double y) {
      double l = ax - right / 2;
      if (split) {
        add(new Prim(Kind.SPLIT_LINE, l, y, right, 0));
        return;
      }
      Prim a = add(new Prim(Kind.BAR_END, l, y, 2, barH));
      Prim b = add(new Prim(Kind.BAR_END, l + right - 2, y, 2, barH));
      Prim bar = add(new Prim(Kind.BAR, l, y, right, barH));
      bar.barFrom = a;
      bar.barTo = b;
    }

    @Override
    void placeAt(double ax, double top) {
      int k = lanes.size();
      bar(ax, top);
      double under = top + (split ? 1.5 : barH);
      double bb = top + bottomBar;
      for (int i = 0; i < k; i++) {
        Seq b = lanes.get(i);
        double a = ax + axes[i];
        if (b.empty()) {
          add(new Prim(Kind.HEAD, a - 4, bb - 10, 8, 10));
          edges.add(() -> lay.edgeDown(mx(a), my(under), my(bb), Node.EdgeStyle.PLAIN));
          continue;
        }
        double lt = top + tops[i];
        b.place(a, lt);
        Node.EdgeStyle es = b.firstStyle();
        edges.add(() -> lay.edgeDown(mx(a), my(under), my(lt + b.entry), es));
        if (b.open) {
          double from = lt + b.exit;
          edges.add(() -> lay.edgeDown(mx(a), my(from), my(bb), Node.EdgeStyle.PLAIN));
        }
      }
      bar(ax, bb);
      if (split) {
        double a0 = ax + axes[0];
        double a1 = ax + axes[k - 1];
        edges.add(() -> {
          lay.edgeLineW(mx(a0), my(top), mx(a1), my(top), 1.5);
          lay.edgeLineW(mx(a0), my(bb), mx(a1), my(bb), 1.5);
        });
      }
    }
  }

  // ------------------------------------------------------------------------------------------------- repeat

  /**
   * {@code repeat} (22.4): the first element (the action of {@code repeat :x;} or a diamond), the body 48 below it,
   * the condition 48 below an open body (10 below a closed one), and the return line {@code xb} right of the axis,
   * which is not solid; the arrowhead into the first element is solid, the one on the return line only at its base.
   */
  private final class RepeatBlk extends Blk {
    final Node.Repeat n;
    final Leaf first;
    final Seq body;
    final ActivityLayout.Hex hx;
    double fh;
    double fRight;
    double bodyTop;
    double hexTop;
    double hw;
    double hexH;
    double xb;
    /** No diamond: the condition is a point the return line starts from (set by {@link #seq}). */
    boolean pointCond;

    RepeatBlk(Node.Repeat n) {
      this.n = n;
      if (!n.backward().isEmpty()) {
        throw new Unsupported("repeat with a backward action");
      }
      first = n.first() == null ? null : new Leaf(n.first());
      body = seq(n.body(), true);
      body.trailOk = true;
      hx = n.hasCondition() && n.condition() != null && !n.condition().isEmpty() ? lay.hex(n, n.condition()) : null;
    }

    @Override
    void measure() {
      double fel;
      if (first != null) {
        first.measure();
        fh = first.h;
        fRight = first.w / 2;
        fel = first.el;
      } else {
        fh = 24;
        fRight = 12;
        fel = 12;
      }
      body.measure();
      hw = pointCond ? 0 : hx == null ? 24 : hx.w;
      hexH = pointCond ? 0 : hx == null ? 24 : hx.h;
      if (body.trailLabel != null && (body.empty() || !body.open)) {
        throw new Unsupported("labelled arrow after a closed or empty repeat body");
      }
      if (body.empty()) {
        // an empty body counts as one of height 0: the condition is 48 + 48 below the first element, and both gaps
        // compress around the return arrowhead's base (ACT-05-repeat/l: 40 from the diamond to the hexagon)
        hexTop = fh + 96;
      } else {
        bodyTop = fh + 48;
        // a labelled arrow into the condition is a gap of n LH + desc + 26 (23.6)
        double into = body.trailLabel != null ? lines(body.trailLabel) * lhL + lhL - ascL + 26 : 48;
        hexTop = bodyTop + (body.trailLabel != null ? body.exit : body.h) + (body.open ? into
            : GAP_CLOSED - body.trail);
      }
      // the body counts with its drawn extent (ACT-05-placement-repeat/r4: 12 right of the first action)
      xb = Math.max(Math.max(fRight, hw / 2), body.trueR()) + 12;
      h = hexTop + hexH;
      exit = h;
      entry = first == null ? 0 : first.entry;
      open = true;
      el = Math.max(Math.max(fel, body.el), hw / 2);
      er = xb + 12;
    }

    @Override
    void placeAt(double ax, double top) {
      double fMid;
      double fBottom;
      if (first != null) {
        // the first action is drawn after the body (corpus workflow-basic: the oracle's text order), placed below
        fMid = top + first.elemTop + first.own / 2;
        fBottom = top + first.exit;
      } else {
        add(new Prim(Kind.DIAMOND, ax - 12, top, 24, 24));
        fMid = top + 12;
        fBottom = top + 24;
      }
      add(new Prim(Kind.HEAD, ax + fRight, fMid - 4, 10, 8));
      double ht = top + hexTop;
      if (!body.empty()) {
        double bt = top + bodyTop;
        body.place(ax, bt);
        if (first != null) {
          first.place(ax, top);
        }
        Node.EdgeStyle es = body.firstStyle();
        edges.add(() -> lay.edgeDown(mx(ax), my(fBottom), my(bt + body.entry), es));
        if (body.open) {
          double from = bt + body.exit;
          Node.EdgeStyle into = body.trailStyle == null ? Node.EdgeStyle.PLAIN : body.trailStyle;
          if (body.trailLabel != null) {
            // first baseline LH + 8.5 below the source, at the axis + 4 + P (23.6; workflow-basic: + 6 with Padding 2)
            label(body.trailLabel, ax + 4 + pad, from + lhL + 8.5, false);
          }
          if (pointCond) {
            edges.add(() -> lay.edgeLine(mx(ax), my(from), mx(ax), my(ht), into));
          } else {
            edges.add(() -> lay.edgeDown(mx(ax), my(from), my(ht), into));
          }
        }
      } else {
        if (first != null) {
          first.place(ax, top);
        }
        edges.add(() -> lay.edgeDown(mx(ax), my(fBottom), my(ht), Node.EdgeStyle.PLAIN));
      }
      Prim hp;
      if (pointCond) {
        hp = add(new Prim(Kind.SPACER, ax, ht, 0, 0));
      } else if (hx != null) {
        hp = add(new Prim(Kind.HEX, ax - hw / 2, ht, hw, hexH));
        hp.hex = hx;
      } else {
        hp = add(new Prim(Kind.DIAMOND, ax - 12, ht, 24, 24));
      }
      hp.marginHex = !pointCond;
      tipLabel(n.label(), ax + hw / 2, ht, hexH, false);
      label(n.exitLabel(), ax + 4, ht + hexH + ascL, false);
      double hMid = ht + hexH / 2;
      double mid = (fMid + hMid) / 2;
      // the arrowhead on the return line is solid in x, and in y only at its base (22.4)
      add(new Prim(Kind.HEAD, ax + xb - 4, mid + 10, 8, 0));
      double tipX = ax + hw / 2;
      double fr = ax + fRight;
      double xr = ax + xb - 4;
      edges.add(() -> {
        double x = mx(xr) + 4;
        double ym = my(hMid);
        double yf = my(fMid);
        lay.edgeLine(mx(tipX), ym, x, ym, Node.EdgeStyle.PLAIN);
        lay.edgeLine(x, ym, x, yf, Node.EdgeStyle.PLAIN);
        lay.head(x, (ym + yf) / 2, 0, -1);
        lay.edgeLine(x, yf, mx(fr), yf, Node.EdgeStyle.PLAIN);
        lay.head(mx(fr), yf, -1, 0);
        if (pointCond) {
          // the return line is the last thing drawn; the canvas reaches 1 below it (as a missing endif, 23.4)
          edgeBottom = Math.max(edgeBottom, ym + 1);
        }
      });
    }
  }

  // ------------------------------------------------------------------------------------------------- partition

  /**
   * A {@code partition} frame (22.6): the title band {@code LH(14) + 3} high, the content 17 below it (10 when the
   * partition opens the diagram), the frame 10 beyond the content's true extents or half the title width + 10 each
   * side, and 12 below the content.
   */
  private final class PartBlk extends Blk {
    final Node.Partition p;
    final Seq body;
    boolean firstInDiagram;
    /** Whether the title is wider than the content's frame, and so decides the frame width. */
    boolean titleWide;
    /** The 0.453 a title-wide frame sits lower. */
    double drop;
    TextLayout title;
    double tab;
    double contentTop;
    double left;
    double right;

    PartBlk(Node.Partition p) {
      this.p = p;
      if (!p.kind().equals("partition") || p.title() == null || p.title().isEmpty()) {
        throw new Unsupported("group, package, rectangle, card or an untitled partition");
      }
      body = seq(p.body(), false);
    }

    @Override
    void measure() {
      body.measure();
      title = lay.partitionTitle(p);
      tab = title.height() + 3;
      // the frame is the content's true extent + 10 each side; a wider title widens both sides by the same amount
      // (22.6 for symmetric content; corpus fhir-registry-protocols-ig workflow: content wider on the right only)
      double tl = body.trueL() + 10;
      double tr = body.trueR() + 10;
      double extra = Math.max(0, title.width() + 20 - tl - tr);
      left = -(tl + extra / 2);
      right = tr + extra / 2;
      // a frame whose title is wider than its content sits 0.453 lower than the 10 below the previous element
      // (observed on ACT-09-placement-partition p3, p4 "Two", q1 to q4 and ACT-09-partition-group b, j; not
      // explained, decision 1383)
      // title mode (23.1): the title is solid over its text once it is 5 short of the content's true width
      titleWide = title.width() + 5 > body.trueL() + body.trueR() + 1e-9;
      drop = extra > 1e-9 ? 0.453 : 0;
      // an empty partition is its title band and 12 below it (ACT-09-partition-group/j); a partition is 10 below
      // whatever precedes it, the tab included
      Blk first = body.empty() ? null : body.kids.get(0);
      // a decision that opens the first partition of the diagram starts 1.776 lower than an action or a start
      // (ACT-09-placement-partition-frame: all five images opening with an if; observed, not explained)
      boolean hexFirst = first instanceof Two || first instanceof Down || first instanceof Beside
          || first instanceof Chain || first instanceof SwitchBlk;
      contentTop = first == null ? tab
          : tab + (first instanceof PartBlk pb ? GAP_CLOSED + pb.drop
              : firstInDiagram ? 10 + (hexFirst ? FIRST_HEX_DROP : 0) : 17);
      h = contentTop + body.h + 12;
      entry = contentTop + body.entry;
      exit = contentTop + body.exit;
      open = body.open;
      trail = 0;
      el = -left;
      er = right;
    }

    @Override
    double trueL() {
      return -left;
    }

    @Override
    double trueR() {
      return right;
    }

    @Override
    void placeAt(double ax, double top) {
      Prim frame = add(new Prim(Kind.FRAME, ax + left, top, right - left, h));
      frame.part = p;
      frame.tabW = title.width() + 10;
      // like a fork bar, a side line is solid only over 2 px at the frame's edge (ACT-09-partition-group/h: 12 right of
      // the else action, not 10)
      frame.fl = add(new Prim(Kind.FRAME_V, ax + left, top, 2, h));
      frame.fr = add(new Prim(Kind.FRAME_V, ax + right - 2, top, 2, h));
      frame.ft = add(new Prim(Kind.FRAME_H, ax + left, top, right - left, 0));
      frame.fb = add(new Prim(Kind.FRAME_H, ax + left, top + h, right - left, 0));
      // in x a title that decides the frame width is solid from the frame left to the end of its text, so with the
      // 2 px side piece the frame loses 5 on its right when nothing covers it (22.6: q1 to q3 are textW + 15 wide);
      // under wider content only a 2 px piece 3 beyond the text's end is solid, so a long title does not keep the
      // content's side gaps open (corpus HL7/cgm flow: the widest frame 12 left of its widest action) while a short
      // one still blocks (ACT-09-partition-group/h: 20.86 left of the then action); the tab band is solid in y
      if (titleWide) {
        add(new Prim(Kind.TAB, ax + left, top, title.width() + 3, tab));
      } else {
        add(new Prim(Kind.TAB, ax + left + title.width() + 3, top, 1, tab));
      }
      body.place(ax, top + contentTop);
    }
  }
}
