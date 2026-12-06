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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The part of the old activity syntax that FHIR guides use without any start token: arrows between quoted names
 * ({@code "A" -[#red]r->[label] "B"}). It is a placeholder for the full legacy syntax (milestone 4): the boxes sit
 * on a grid given by the direction hints and the arrows are straight (decision 0320).
 */
final class LegacyActivity {

  /** One arrow of the old syntax; {@code dir} is one of l, r, u, d. */
  record Link(String from, String to, String label, String color, char dir, SourceLine source) {
  }

  private static final String NAME = "(\"[^\"]+\"|[A-Za-z0-9_.]+)";
  private static final Pattern LEFT = Regex.compile(NAME);
  private static final Pattern LINK_TAIL = Regex.compile("\\s*+(?:-++|\\.++)(?:\\[([^\\]]*+)\\])?"
      + "(left|right|up|down|[lrud])?(?:-++|\\.++)?>\\s*+(?:\\[([^\\]]*+)\\])?+\\s*+" + NAME + "$",
      Pattern.CASE_INSENSITIVE);

  private LegacyActivity() {
  }

  /** The arrow on a line, or null when the line is not one. */
  static Link parse(SourceLine sl) {
    String text = sl.text().strip();
    if (text.indexOf('>') < 0) {
      return null;
    }
    Matcher left = Regex.on(LEFT, text);
    if (!left.lookingAt()) {
      return null;
    }
    int end = left.end();
    Matcher tail = Regex.on(LINK_TAIL, text);
    if (!tail.region(end, text.length()).matches()) {
      // Only a dot can belong to either a bare name or the arrow. Earlier dots in the same run
      // reach the same tail, and any earlier run would leave a later dotted name in the arrow.
      int dot = text.charAt(0) == '"' ? -1 : text.lastIndexOf('.', end - 1);
      if (dot <= 0 || !tail.region(dot, text.length()).matches()) {
        return null;
      }
      end = dot;
    }
    String style = tail.group(1);
    String color = null;
    if (style != null) {
      for (String part : Regex.split(style, ",")) {
        String p = part.strip();
        if (p.startsWith("#")) {
          color = p;
        }
      }
    }
    String d = tail.group(2) == null ? "d" : tail.group(2).toLowerCase(Locale.ROOT).substring(0, 1);
    return new Link(unquote(text.substring(0, end)), unquote(tail.group(4)), tail.group(3), color, d.charAt(0), sl);
  }

  /** True when some line is an arrow between two quoted names. */
  static boolean detect(List<SourceLine> lines) {
    for (SourceLine sl : lines) {
      String t = sl.text().strip();
      if (t.startsWith("\"") && parse(sl) != null) {
        return true;
      }
    }
    return false;
  }

  private static String unquote(String s) {
    return s.startsWith("\"") ? s.substring(1, s.length() - 1) : s;
  }

  private static final class Box {
    final TextLayout text;
    final double w;
    final double h;
    int col;
    int row;
    double x;
    double y;
    boolean placed;
    String uid;

    Box(TextLayout text) {
      this.text = text;
      this.w = text.width() + 20;
      this.h = text.height() + 20;
    }
  }

  /** Lays the links out; coordinates start at the diagram margin. */
  static ActivityLayout.Result layout(List<Link> links, ActStyle style, TextMeasurer m) {
    return layout(links, style, m, null);
  }

  /**
   * The legacy layout within {@code budget} (the render's remaining layout time, null for no limit): the rank model
   * gets what is left, and the box measurement, the grid placement, the label gaps and the drawing poll the clock,
   * throwing {@link ActivityLayout.Timeout} (decisions 1367, 1369 S7); the clock is also read at once at entry, after
   * the ranks and before returning, so a short diagram never returns after its deadline (decision 1374 F2).
   */
  static ActivityLayout.Result layout(List<Link> links, ActStyle style, TextMeasurer m, java.time.Duration budget) {
    long start = System.nanoTime();
    long nanos;
    try {
      nanos = budget == null ? Long.MAX_VALUE / 4 : Math.min(budget.toNanos(), Long.MAX_VALUE / 4);
    } catch (ArithmeticException e) {
      nanos = Long.MAX_VALUE / 4;
    }
    Clock clock = new Clock(start + nanos);
    clock.check(); // a forced check at entry: a budget already spent stops here (decision 1374 F2)
    ActStyle.Look look = style.look("activity", 12);
    FontSpec labelFont = look.font().withSize(11);
    Map<String, Box> boxes = new LinkedHashMap<>();
    for (Link l : links) {
      clock.poll();
      for (String n : new String[] {l.from(), l.to()}) {
        boxes.computeIfAbsent(n, k -> new Box(TextBlockLayout.layout(CreoleParser.parse(k), m,
            LayoutOptions.of(look.font(), Align.LEFT))));
      }
    }
    place(links, boxes, clock);
    int minCol = Integer.MAX_VALUE;
    int minRow = Integer.MAX_VALUE;
    int maxCol = Integer.MIN_VALUE;
    int maxRow = Integer.MIN_VALUE;
    for (Box b : boxes.values()) {
      minCol = Math.min(minCol, b.col);
      minRow = Math.min(minRow, b.row);
      maxCol = Math.max(maxCol, b.col);
      maxRow = Math.max(maxRow, b.row);
    }
    double[] colW = new double[maxCol - minCol + 1];
    double[] rowH = new double[maxRow - minRow + 1];
    for (Box b : boxes.values()) {
      colW[b.col - minCol] = Math.max(colW[b.col - minCol], b.w);
      rowH[b.row - minRow] = Math.max(rowH[b.row - minRow], b.h);
    }
    double gapX = 60;
    double gapY = 52;
    for (Link l : links) {
      clock.poll();
      if (l.label() != null && boxes.get(l.from()).row == boxes.get(l.to()).row) {
        gapX = Math.max(gapX, labelLayout(l, labelFont, m).width() + 22);
      }
    }
    double[] colX = new double[colW.length];
    double[] rowY = new double[rowH.length];
    double x = 6;
    for (int i = 0; i < colW.length; i++) {
      colX[i] = x;
      x += colW[i] + gapX;
    }
    double y = 6;
    for (int i = 0; i < rowH.length; i++) {
      rowY[i] = y;
      y += rowH[i] + gapY;
    }
    List<Element> els = new ArrayList<>();
    double maxX = 0;
    double maxY = 0;
    Paint fill = Paint.of("#F1F1F1");
    Stroke box = Stroke.of(Paint.of("#181818"), 0.5);
    for (Box b : boxes.values()) {
      clock.poll();
      b.x = colX[b.col - minCol] + (colW[b.col - minCol] - b.w) / 2;
      b.y = rowY[b.row - minRow] + (rowH[b.row - minRow] - b.h) / 2;
      els.add(Rect.rounded(b.x, b.y, b.w, b.h, 12.5, 12.5, fill, box));
      els.addAll(TextDrawing.draw(b.text, b.x + 10, b.y + 10, look.fill(), m));
      maxX = Math.max(maxX, b.x + b.w);
      maxY = Math.max(maxY, b.y + b.h);
    }
    int counter = 1;
    for (Link l : links) {
      clock.poll();
      for (String n : new String[] {l.from(), l.to()}) {
        Box nb = boxes.get(n);
        if (nb.uid == null) {
          nb.uid = String.format(java.util.Locale.ROOT, "ent%04d", counter++); // ASCII digits in every locale
        }
      }
      List<Element> parts = new ArrayList<>();
      edge(parts, boxes.get(l.from()), boxes.get(l.to()), l, labelFont, m);
      if (!parts.isEmpty()) {
        els.add(new Group(Markers.of("link").ends(boxes.get(l.from()).uid, boxes.get(l.to()).uid)
            .linkType("dependency").id("lnk" + counter), null, parts));
      }
      counter++;
    }
    clock.check(); // a short diagram polls fewer than 256 times: never return an image after the deadline
    return new ActivityLayout.Result(els, maxX, maxY, 6);
  }

  private static TextLayout labelLayout(Link l, FontSpec font, TextMeasurer m) {
    return TextBlockLayout.layout(CreoleParser.parseLabel(l.label()), m, LayoutOptions.of(font, Align.LEFT));
  }

  /** The end of the layout budget, read every few polls ({@link #poll}) or at once ({@link #check}). */
  private static final class Clock {
    final long end;
    int polls;

    Clock(long end) {
      this.end = end;
    }

    void poll() {
      if ((++polls & 255) == 0 && System.nanoTime() - end > 0) {
        throw new ActivityLayout.Timeout();
      }
    }

    /** Reads the clock now, whatever the poll count (layout entry, after the ranks, before returning). */
    void check() {
      if (System.nanoTime() - end > 0) {
        throw new ActivityLayout.Timeout();
      }
    }

    java.time.Duration left() {
      return java.time.Duration.ofNanos(Math.max(0, end - System.nanoTime()));
    }
  }

  private static void place(List<Link> links, Map<String, Box> boxes, Clock clock) {
    Map<Long, Box> grid = new LinkedHashMap<>();
    for (Link l : links) {
      clock.poll();
      Box a = boxes.get(l.from());
      Box b = boxes.get(l.to());
      if (!a.placed) {
        a.placed = true;
        while (grid.containsKey(key(a.col, a.row))) {
          clock.poll();
          a.row++;
        }
        grid.put(key(a.col, a.row), a);
      }
      if (!b.placed) {
        int dc = l.dir() == 'r' ? 1 : l.dir() == 'l' ? -1 : 0;
        int dr = l.dir() == 'd' ? 1 : l.dir() == 'u' ? -1 : 0;
        b.col = a.col + dc;
        b.row = a.row + dr;
        while (grid.containsKey(key(b.col, b.row))) {
          clock.poll();
          b.col += dc != 0 ? dc : 1;
        }
        b.placed = true;
        grid.put(key(b.col, b.row), b);
      }
    }
    // the rows follow the rank model (graph-layout.md 20.2): every arrow is a constraint from its tail (the target of
    // an up or left arrow) of length 0 for r and l, 1 for d and u, one depth-first search breaks the cycles
    List<Box> order = new ArrayList<>();
    Map<Box, Integer> index = new java.util.IdentityHashMap<>();
    for (Link l : links) {
      for (String n : new String[] {l.from(), l.to()}) {
        Box bx = boxes.get(n);
        if (!index.containsKey(bx)) {
          index.put(bx, order.size());
          order.add(bx);
        }
      }
    }
    // a self arrow ("B" --> "B") is no constraint: the layered engine skips it too (decision 1367)
    int[] tail = new int[links.size()];
    int[] head = new int[links.size()];
    int[] len = new int[links.size()];
    int k = 0;
    for (Link l : links) {
      int f = index.get(boxes.get(l.from()));
      int t = index.get(boxes.get(l.to()));
      if (f == t) {
        continue;
      }
      boolean swap = l.dir() == 'u' || l.dir() == 'l';
      tail[k] = swap ? t : f;
      head[k] = swap ? f : t;
      len[k] = l.dir() == 'u' || l.dir() == 'd' ? 1 : 0;
      k++;
    }
    int[] rank = org.hl7.fhir.uml.layout.LinkRanks.rank(order.size(), java.util.Arrays.copyOf(tail, k),
        java.util.Arrays.copyOf(head, k), java.util.Arrays.copyOf(len, k), clock.left());
    clock.check(); // the ranking degrades rather than fail when its time runs out: the layout stops here
    Map<Long, Box> placed = new LinkedHashMap<>();
    for (int i = 0; i < order.size(); i++) {
      clock.poll();
      Box bx = order.get(i);
      bx.row = rank[i];
      while (placed.containsKey(key(bx.col, bx.row))) {
        clock.poll();
        bx.col++;
      }
      placed.put(key(bx.col, bx.row), bx);
    }
  }

  private static long key(int c, int r) {
    return ((long) c << 32) ^ (r & 0xffffffffL);
  }

  private static void edge(List<Element> els, Box a, Box b, Link l, FontSpec labelFont, TextMeasurer m) {
    Paint p = l.color() == null ? null : ActStyle.fromSource(l.color());
    if (p == null) {
      p = Paint.of("#181818");
    }
    double ax = a.x + a.w / 2;
    double ay = a.y + a.h / 2;
    double bx = b.x + b.w / 2;
    double by = b.y + b.h / 2;
    double dx = bx - ax;
    double dy = by - ay;
    double sx;
    double sy;
    double ex;
    double ey;
    if (Math.abs(dx) > Math.abs(dy) * 1.5) {
      sx = dx > 0 ? a.x + a.w : a.x;
      ex = dx > 0 ? b.x : b.x + b.w;
      sy = (ay + by) / 2;
      ey = sy;
    } else {
      sy = dy > 0 ? a.y + a.h : a.y;
      ey = dy > 0 ? b.y : b.y + b.h;
      sx = (ax + bx) / 2;
      ex = sx;
    }
    double len = Math.hypot(ex - sx, ey - sy);
    if (len < 1) {
      return;
    }
    double ux = (ex - sx) / len;
    double uy = (ey - sy) / len;
    double hx = ex - 5 * ux;
    double hy = ey - 5 * uy;
    Stroke st = Stroke.of(p, 1);
    els.add(new Polygon(List.of(new Point(ex, ey), new Point(ex - 9 * ux - 4 * uy, ey - 9 * uy + 4 * ux),
        new Point(hx, hy), new Point(ex - 9 * ux + 4 * uy, ey - 9 * uy - 4 * ux), new Point(ex, ey)), p,
        st.mitred()));
    els.add(new PathShape(new PathData().moveTo(sx, sy).lineTo(hx, hy), Paint.NONE, st));
    if (l.label() != null) {
      TextLayout tl = labelLayout(l, labelFont, m);
      double lx = (sx + ex) / 2 - tl.width() / 2 + (uy != 0 ? tl.width() / 2 + 2 : 0);
      double ly = (sy + ey) / 2 - (uy != 0 ? tl.height() / 2 : tl.height() + 2);
      els.addAll(TextDrawing.draw(tl, lx, ly, Paint.BLACK, m));
    }
  }
}
