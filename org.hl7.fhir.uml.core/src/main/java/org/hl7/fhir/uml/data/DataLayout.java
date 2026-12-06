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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The box tree of a data diagram and its placement. Every non-empty object or array is a box (a table of rows); a row
 * whose value is itself an object or array holds a placeholder and is joined to the box of that value, which is drawn
 * one rank to the right. Ranks are columns at a fixed distance; inside a column the boxes keep source order and sit
 * where the links to their neighbours want them, at least {@link #NODE_SEP} apart (the usual layered-drawing
 * arrangement: positions that minimise the total link length, found by sweeping up and down the ranks).
 */
final class DataLayout {

  static final double FONT = 14;
  static final double ROW_PAD = 4;
  static final double PAD = 5;
  static final double RANK_SEP = 37;
  static final double NODE_SEP = 18;
  static final double PORT_STEP = 20;
  static final double MARGIN = 10;
  static final double EMPTY_W = 30;
  static final double EMPTY_H = 15;
  /** Width of the three no-break spaces that stand for a nested value, at 14 px. */
  static final double PLACEHOLDER_W = 13.289;
  static final int BALANCE_SWEEPS = 10;
  static final String NBSP = " ";

  /** A table cell: Creole text laid out, or a plain run (line breaks inside, empty, placeholder). */
  static final class Cell {
    TextLayout layout;
    String plain;
    boolean placeholder;
    boolean bold;
    double width;
  }

  static final class Row {
    Cell key;
    Cell value;
    Node child;
    boolean highlight;
  }

  static final class Node {
    final List<Row> rows = new ArrayList<>();
    boolean array;
    boolean empty;
    double keyWidth;
    double w;
    double h;
    double x;
    double y;
    double c; // centre in the stacking direction while placing
    int rank;
    int id;
    Node parent;
    int parentRow;
    final List<Node> children = new ArrayList<>();
  }

  final Node root;
  final List<Node> preorder = new ArrayList<>();
  final double rowHeight;
  final double maxRight;
  final double maxBottom;

  private final TextMeasurer m;
  private final FontSpec font;
  private final boolean yaml;
  private final List<List<String>> highlights;
  private int budget;
  private final long deadline;
  private boolean plainCells;

  DataLayout(DataValue value, boolean yaml, List<List<String>> highlights, TextMeasurer measurer, int maxNodes,
      long deadline) {
    this.deadline = deadline;
    this.m = measurer;
    this.yaml = yaml;
    this.font = FontSpec.of(FONT);
    this.highlights = highlights;
    this.budget = maxNodes;
    this.rowHeight = m.lineHeight(font) + ROW_PAD;
    this.root = build(value, new ArrayList<>(), null, 0, 0);
    place();
    double r = 0;
    double b = 0;
    for (Node n : preorder) {
      r = Math.max(r, n.x + n.w);
      b = Math.max(b, n.y + n.h);
    }
    this.maxRight = r;
    this.maxBottom = b;
  }

  /** Thrown when the diagram has more boxes than the limit allows. */
  static final class TooLarge extends RuntimeException {
    private static final long serialVersionUID = 1L;

    TooLarge() {
      super("too many elements", null, false, false);
    }
  }

  // ---- building ----

  private Node build(DataValue v, List<String> path, Node parent, int parentRow, int rank) {
    if (--budget < 0) {
      throw new TooLarge();
    }
    Node n = new Node();
    n.parent = parent;
    n.parentRow = parentRow;
    n.rank = rank;
    preorder.add(n);
    if (v instanceof DataValue.Scalar s) {
      Row row = new Row();
      row.value = cell(display(s), false);
      n.rows.add(row);
    } else if (v instanceof DataValue.Obj o) {
      if (o.members().isEmpty()) {
        n.empty = true;
      }
      for (int i = 0; i < o.members().size(); i++) {
        DataValue.Member mem = o.members().get(i);
        Row row = new Row();
        row.key = cell(mem.key(), true);
        path.add(mem.key());
        fill(row, mem.value(), path, n, i, rank);
        row.highlight = highlighted(path);
        path.remove(path.size() - 1);
        n.rows.add(row);
      }
    } else if (v instanceof DataValue.Arr a) {
      n.array = true;
      if (a.items().isEmpty()) {
        n.empty = true;
      }
      for (int i = 0; i < a.items().size(); i++) {
        Row row = new Row();
        path.add(Integer.toString(i));
        fill(row, a.items().get(i), path, n, i, rank);
        row.highlight = highlighted(path);
        path.remove(path.size() - 1);
        n.rows.add(row);
      }
    }
    measure(n);
    return n;
  }

  private void fill(Row row, DataValue v, List<String> path, Node n, int index, int rank) {
    if (v instanceof DataValue.Scalar s) {
      row.value = cell(display(s), false);
    } else {
      Cell ph = new Cell();
      ph.plain = NBSP + NBSP + NBSP;
      ph.placeholder = true;
      ph.width = PLACEHOLDER_W;
      row.value = ph;
      row.child = build(v, path, n, index, rank + 1);
      n.children.add(row.child);
    }
  }

  private boolean highlighted(List<String> path) {
    for (List<String> h : highlights) {
      if (h.equals(path)) {
        return true;
      }
    }
    return false;
  }

  private String display(DataValue.Scalar s) {
    if (yaml) {
      return s.text();
    }
    return switch (s.kind()) {
      case TRUE -> "☑ true";
      case FALSE -> "☐ false";
      case NULL -> "␀";
      default -> s.text();
    };
  }

  private Cell cell(String text, boolean bold) {
    Cell c = new Cell();
    c.bold = bold;
    FontSpec f = bold ? font.withBold(true) : font;
    String t = text;
    if (t.isEmpty() || t.isBlank()) {
      c.plain = NBSP;
      c.width = m.width(NBSP, f);
    } else if (t.indexOf('\n') >= 0 || t.indexOf('\r') >= 0) {
      c.plain = t.stripTrailing().replace("\r", "");
      c.width = m.width(c.plain.replace("\n", ""), f); // a line break has no advance
    } else {
      if (!plainCells) {
        try {
          c.layout = TextBlockLayout.layout(CreoleParser.parseLabel(t), m, LayoutOptions.of(f, Align.LEFT));
          c.width = c.layout.width();
          return c;
        } catch (Regex.Expired e) {
          plainCells = true;
        }
      }
      c.plain = t;
      c.width = m.width(t, f);
    }
    return c;
  }

  private void measure(Node n) {
    if (n.empty) {
      n.w = EMPTY_W;
      n.h = EMPTY_H;
      return;
    }
    double maxKey = 0;
    double maxVal = 0;
    for (Row r : n.rows) {
      if (r.key != null) {
        maxKey = Math.max(maxKey, r.key.width);
      }
      maxVal = Math.max(maxVal, r.value.width);
    }
    n.keyWidth = maxKey;
    boolean keyed = !n.rows.isEmpty() && n.rows.get(0).key != null;
    n.w = keyed ? PAD + maxKey + PAD + PAD + maxVal + PAD : PAD + maxVal + PAD;
    n.h = n.rows.size() * rowHeight;
  }

  // ---- placement ----

  /** Row {@code i} of {@code n} joins its link at this offset from the box centre. */
  static double port(Node n, int i) {
    return (i - (n.rows.size() - 1) / 2.0) * PORT_STEP;
  }

  private void place() {
    int ranks = 0;
    for (Node n : preorder) {
      ranks = Math.max(ranks, n.rank + 1);
    }
    List<List<Node>> byRank = new ArrayList<>();
    for (int i = 0; i < ranks; i++) {
      byRank.add(new ArrayList<>());
    }
    for (Node n : preorder) {
      byRank.get(n.rank).add(n);
    }
    // columns
    double start = MARGIN;
    for (int r = 0; r < ranks; r++) {
      double width = 0;
      for (Node n : byRank.get(r)) {
        if (!(n.empty && n.parent != null)) {
          width = Math.max(width, n.w);
        }
      }
      if (width == 0) {
        for (Node n : byRank.get(r)) {
          width = Math.max(width, n.w);
        }
      }
      for (Node n : byRank.get(r)) {
        double off = Math.abs(width - n.w) / 2;
        n.x = Math.round((start + off) * 2) / 2.0;
        if (off == 0) {
          n.x = start;
        }
      }
      start = Math.round(start + width) + RANK_SEP;
    }
    // stacking
    for (List<Node> col : byRank) {
      double c = 0;
      Node prev = null;
      for (Node n : col) {
        c += prev == null ? 0 : gap(prev, n);
        n.c = c;
        prev = n;
      }
    }
    if (!exactPositions(byRank)) {
      for (int sweep = 0; sweep < 24; sweep++) {
        boolean down = sweep % 2 == 0;
        for (int k = 0; k < ranks; k++) {
          int r = down ? k : ranks - 1 - k;
          settle(byRank.get(r));
        }
      }
    }
    double top = Double.MAX_VALUE;
    for (Node n : preorder) {
      top = Math.min(top, n.c - n.h / 2);
    }
    for (Node n : preorder) {
      n.y = n.c - n.h / 2 - top + MARGIN;
    }
  }

  /** Places the boxes where the links are shortest in total; false when that is too much work (sweeps follow). */
  private boolean exactPositions(List<List<Node>> byRank) {
    int count = preorder.size();
    for (int i = 0; i < count; i++) {
      preorder.get(i).id = i;
    }
    int links = count - 1;
    int[] lf = new int[links];
    int[] lt = new int[links];
    double[] ld = new double[links];
    double[] lw = new double[links];
    int k = 0;
    for (Node n : preorder) {
      if (n.parent != null) {
        lf[k] = n.parent.id;
        lt[k] = n.id;
        ld[k] = port(n.parent, n.parentRow);
        lw[k] = 1;
        k++;
      }
    }
    List<int[]> gaps = new ArrayList<>();
    List<Double> sizes = new ArrayList<>();
    for (List<Node> col : byRank) {
      for (int i = 1; i < col.size(); i++) {
        gaps.add(new int[] {col.get(i - 1).id, col.get(i).id});
        sizes.add(gap(col.get(i - 1), col.get(i)));
      }
    }
    int[] gf = new int[gaps.size()];
    int[] gt = new int[gaps.size()];
    double[] gg = new double[gaps.size()];
    for (int i = 0; i < gf.length; i++) {
      gf[i] = gaps.get(i)[0];
      gt[i] = gaps.get(i)[1];
      gg[i] = sizes.get(i);
    }
    double[] y = LinkLengthSolver.solve(count, lf, lt, ld, lw, gf, gt, gg, deadline);
    if (y == null) {
      return false;
    }
    for (Node n : preorder) {
      n.c = y[n.id];
    }
    balance(byRank);
    return true;
  }

  /**
   * Moves each box to the middle of the flat part of its own cost (where it can slide without making the links longer),
   * a few sweeps down the columns. The shortest total length rarely has one answer; this is the tie-break.
   */
  private void balance(List<List<Node>> byRank) {
    for (int sweep = 0; sweep < BALANCE_SWEEPS; sweep++) {
      for (List<Node> col : byRank) {
        for (int i = 0; i < col.size(); i++) {
          Node n = col.get(i);
          double lo = i == 0 ? -Double.MAX_VALUE : col.get(i - 1).c + gap(col.get(i - 1), n);
          double hi = i == col.size() - 1 ? Double.MAX_VALUE : col.get(i + 1).c - gap(n, col.get(i + 1));
          List<Double> asks = new ArrayList<>();
          if (n.parent != null) {
            asks.add(n.parent.c + port(n.parent, n.parentRow));
          }
          for (Node ch : n.children) {
            asks.add(ch.c - port(n, ch.parentRow));
          }
          if (asks.isEmpty()) {
            continue;
          }
          Collections.sort(asks);
          double a = Math.max(asks.get((asks.size() - 1) / 2), lo);
          double b = Math.min(asks.get(asks.size() / 2), hi);
          if (a <= b + 1e-9) {
            n.c = (a + b) / 2;
          }
        }
      }
    }
  }

  private static double half(Node n) {
    return Math.round(n.h) / 2.0;
  }

  private static double gap(Node a, Node b) {
    return half(a) + half(b) + NODE_SEP;
  }

  /**
   * Moves the boxes of one column to where the total length of their links is smallest, keeping order and spacing
   * (L1 isotonic regression: pool adjacent boxes that want to cross, each pool sits at the median of the positions its
   * links ask for, the middle of the interval when there is a tie).
   */
  private void settle(List<Node> col) {
    int k = col.size();
    double[] off = new double[k];
    List<List<Double>> asks = new ArrayList<>();
    for (int i = 0; i < k; i++) {
      Node n = col.get(i);
      off[i] = i == 0 ? 0 : off[i - 1] + gap(col.get(i - 1), n);
      List<Double> a = new ArrayList<>();
      if (n.parent != null) {
        a.add(n.parent.c + port(n.parent, n.parentRow) - off[i]);
      }
      for (Node ch : n.children) {
        a.add(ch.c - port(n, ch.parentRow) - off[i]);
      }
      if (a.isEmpty()) {
        a.add(n.c - off[i]);
      }
      asks.add(a);
    }
    List<List<Double>> pool = new ArrayList<>();
    List<Integer> size = new ArrayList<>();
    List<Double> value = new ArrayList<>();
    for (int i = 0; i < k; i++) {
      pool.add(new ArrayList<>(asks.get(i)));
      size.add(1);
      value.add(median(pool.get(pool.size() - 1)));
      while (pool.size() > 1 && value.get(value.size() - 2) > value.get(value.size() - 1)) {
        int last = pool.size() - 1;
        pool.get(last - 1).addAll(pool.get(last));
        size.set(last - 1, size.get(last - 1) + size.get(last));
        value.set(last - 1, median(pool.get(last - 1)));
        pool.remove(last);
        size.remove(last);
        value.remove(last);
      }
    }
    int at = 0;
    for (int b = 0; b < pool.size(); b++) {
      for (int j = 0; j < size.get(b); j++, at++) {
        col.get(at).c = value.get(b) + off[at];
      }
    }
  }

  private static double median(List<Double> v) {
    double[] a = new double[v.size()];
    for (int i = 0; i < a.length; i++) {
      a[i] = v.get(i);
    }
    Arrays.sort(a);
    int n = a.length;
    return n % 2 == 1 ? a[n / 2] : (a[n / 2 - 1] + a[n / 2]) / 2;
  }
}
