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
package org.hl7.fhir.uml.layout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Layered layout of one cluster level: the level's items (nodes and child clusters already reduced to boxes) and the
 * edges whose ends meet at this level. Works in the top-to-bottom frame; the engine transposes for left-to-right.
 * Coordinates are local, with the level's bounding box starting at (0, 0).
 */
final class LevelLayout {

  static final int SELF = 1;
  static final int LAYERED = 2;
  static final int FLAT_ADJACENT = 3;
  static final int FLAT_ARC = 4;
  static final int DIRECT = 5;

  /** An edge of the level, between item indices. */
  static final class LevelEdge {
    final int u;
    final int v;
    final int minLength;
    final Hint hint;
    final boolean hidden;
    final double labelW;
    final double labelH;
    /** A note's ordering hint: it has no geometry, so no arc is reserved for it when its ends are not adjacent. */
    final boolean note;

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH) {
      this(u, v, minLength, hint, hidden, labelW, labelH, false);
    }

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH, boolean note) {
      this.u = u;
      this.v = v;
      this.minLength = minLength;
      this.hint = hint;
      this.hidden = hidden;
      this.labelW = labelW;
      this.labelH = labelH;
      this.note = note;
    }

    boolean hasLabel() {
      return !hidden && labelW > 0 && labelH > 0;
    }
  }

  /** Geometry of one level edge, local coordinates, oriented from {@code u} to {@code v}. */
  static final class EdgeGeom {
    int kind;
    double[] points = new double[0];
    Box label;
    int loopIndex;
  }

  /** Tunables taken from the options and the spec. */
  static final class Params {
    double nodeSep = 18;
    double rankSep = 36;
    int labelSide = 1;
    double clusterRankGap = 8;
    double dummySep = 12.3;
    double labelGapFloor = 16;
    double labelGapExtra = 3.7;
    double flatLabelExtra = 4.2;
    double arcStep = 13;
    boolean reverseComponents;
    boolean unlinkedRanked;
    int maxDummies = 400_000;
    int[] dummyBudget = {400_000};
  }

  // input
  private final int n;
  private final double[] w;
  private final double[] h;
  private final boolean[] isCluster;
  private final boolean[] linkedElsewhere;
  private final List<LevelEdge> edges;
  private final Params p;
  private final Deadline deadline;
  final List<String> issues = new ArrayList<>();
  final String[] names;

  /** Distance from an item's top to the line it aligns on within its rank band; NaN means its centre. */
  double[] anchor;

  /**
   * For a cluster item: the distance from its box edge (top, bottom) to the nearest plain node inside it, or null
   * (graph-layout.md 19.2: the rank gap is measured between member rows, the cluster padding sits inside it).
   */
  double[] inkTop;
  double[] inkBottom;

  // output
  final double[] x;
  final double[] y;
  final int[] rank;
  final int[] loops;
  final double[] loopLabel;
  final EdgeGeom[] geom;
  double width;
  double height;
  boolean degraded;

  LevelLayout(double[] w, double[] h, boolean[] isCluster, boolean[] linkedElsewhere, String[] names,
      List<LevelEdge> edges, Params p, Deadline deadline) {
    this.n = w.length;
    this.w = w;
    this.h = h;
    this.isCluster = isCluster;
    this.linkedElsewhere = linkedElsewhere;
    this.names = names;
    this.edges = edges;
    this.p = p;
    this.deadline = deadline;
    x = new double[n];
    y = new double[n];
    rank = new int[n];
    loops = new int[n];
    loopLabel = new double[n];
    geom = new EdgeGeom[edges.size()];
    for (int i = 0; i < geom.length; i++) {
      geom[i] = new EdgeGeom();
    }
  }

  private double loopReserve(int i) {
    if (loops[i] == 0) {
      return 0;
    }
    return Math.ceil(18.3 + 8 * (loops[i] - 1) + 2 + (loopLabel[i] > 0 ? loopLabel[i] + 2 : 0));
  }

  private double above(int i) {
    return anchor == null || Double.isNaN(anchor[i]) ? h[i] / 2 : anchor[i];
  }

  double leftExt(int i) {
    return w[i] / 2 + (p.labelSide < 0 ? loopReserve(i) : 0);
  }

  double rightExt(int i) {
    return w[i] / 2 + (p.labelSide > 0 ? loopReserve(i) : 0);
  }

  void run() {
    if (n == 0) {
      return;
    }
    // 1. classify constraints
    IntList dT = new IntList();
    IntList dH = new IntList();
    IntList dL = new IntList();
    List<int[]> inserts = new ArrayList<>(); // {x, y, left?1:0, plain?1:0}
    boolean[] linked = new boolean[n];
    for (int i = 0; i < n; i++) {
      linked[i] = linkedElsewhere[i] || p.unlinkedRanked;
    }
    // Edges between one pair of items collapse into one rank constraint (graph-layout.md 16.3): any flat edge makes
    // the pair flat (minimum length 0), otherwise the longest wins. Flat edges are preferences, not equalities
    // (16.1): a directed constraint of length 0 in the network simplex. A flat edge that reaches a cluster is weak
    // (4.3) and loses against a directed edge of the pair. Notes enter as hidden hint edges (17.3).
    Map<Long, int[]> pairs = new java.util.LinkedHashMap<>(); // {tail, head, len, flat?1:0, flatTail, flatHead, weak?1:0}
    Map<Long, int[]> pairInsert = new TreeMap<>();
    List<long[]> reals = new ArrayList<>(); // {key, tail, head, len} in statement order
    for (int e = 0; e < edges.size(); e++) {
      LevelEdge le = edges.get(e);
      linked[le.u] = true;
      linked[le.v] = true;
      if (le.u == le.v) {
        geom[e].kind = SELF;
        if (!le.hidden) {
          geom[e].loopIndex = loops[le.u]++;
          loopLabel[le.u] = Math.max(loopLabel[le.u], le.hasLabel() ? le.labelW : 0);
        }
        continue;
      }
      Hint hint = le.hint;
      boolean flat = hint == Hint.LEFT || hint == Hint.RIGHT || (hint == Hint.NONE && le.minLength == 0);
      int tail;
      int head;
      int len;
      switch (hint) {
        case LEFT -> {
          tail = le.v;
          head = le.u;
          len = 0;
        }
        case UP -> {
          tail = le.v;
          head = le.u;
          len = Math.max(1, le.minLength);
        }
        case DOWN -> {
          tail = le.u;
          head = le.v;
          len = Math.max(1, le.minLength);
        }
        default -> {
          tail = le.u;
          head = le.v;
          len = flat ? 0 : le.minLength;
        }
      }
      long key = pairKey(le.u, le.v);
      boolean weak = flat && (isCluster[le.u] || isCluster[le.v]);
      int[] cur = pairs.get(key);
      if (cur == null) {
        cur = new int[] {0, 0, -1, 0, 0, 0, 0};
        pairs.put(key, cur);
      }
      if (flat) {
        if (cur[3] == 0) {
          cur[3] = 1;
          cur[4] = tail;
          cur[5] = head;
          cur[6] = weak ? 1 : 0;
        }
        // order insertion: the first flat edge of the pair says which side the items sit on. A plain flat edge between
        // two clusters does not order them: clusters stay in creation order (graph-layout.md 19.2, R-C3)
        if (!(isCluster[le.u] && isCluster[le.v] && hint == Hint.NONE)) {
          pairInsert.putIfAbsent(key, new int[] {le.u, le.v, hint == Hint.LEFT ? 1 : 0, hint == Hint.NONE ? 1 : 0});
        }
      } else {
        cur[2] = Math.max(cur[2], len);
        reals.add(new long[] {key, tail, head, len});
      }
    }
    // directed edges go in individually, in statement order: cycle removal decides which of two opposite edges between
    // a pair points the other way, and parallel ones are merged to the longest there
    for (long[] re : reals) {
      int[] c = pairs.get(re[0]);
      if (c[3] == 1 && (c[6] == 0 || c[2] < 0)) {
        continue; // the pair is flat
      }
      dT.add((int) re[1]);
      dH.add((int) re[2]);
      dL.add((int) re[3]);
    }
    for (Map.Entry<Long, int[]> en : pairs.entrySet()) {
      int[] c = en.getValue();
      if (c[3] == 1 && (c[6] == 0 || c[2] < 0)) {
        c[0] = c[4];
        c[1] = c[5];
        c[2] = 0;
        if (pairInsert.containsKey(en.getKey())) {
          inserts.add(pairInsert.get(en.getKey()));
        }
      } else {
        c[3] = 0;
      }
    }
    for (Map.Entry<Long, int[]> en : pairs.entrySet()) {
      int[] c = en.getValue();
      if (c[3] == 1) {
        dT.add(c[0]);
        dH.add(c[1]);
        dL.add(0);
      }
    }
    boolean[] dW = new boolean[dT.size()];
    for (int e = 0; e < dW.length; e++) {
      dW[e] = isCluster[dT.get(e)] || isCluster[dH.get(e)];
    }
    // 2. ranks
    Ranking rk = Ranking.compute(n, dT.toArray(), dH.toArray(), dL.toArray(), dW, deadline);
    degraded |= rk.degraded;
    System.arraycopy(rk.rank, 0, rank, 0, n);
    // flat edges are preferences (graph-layout.md 16.1): report those that ended on different ranks
    for (int[] c : pairs.values()) {
      if (c[3] == 1 && rank[c[0]] != rank[c[1]]) {
        issues.add("same-rank constraint not honoured: " + names[c[0]] + " / " + names[c[1]]);
      }
    }
    // 3. components over all non-self constraints
    int[] comp = new int[n];
    for (int i = 0; i < n; i++) {
      comp[i] = i;
    }
    for (LevelEdge le : edges) {
      if (le.u != le.v) {
        NetworkSimplex.union(comp, le.u, le.v);
      }
    }
    // components that hold linked items, ordered by their first item
    List<IntList> comps = new ArrayList<>();
    int[] compIndex = new int[n];
    Arrays.fill(compIndex, -1);
    for (int i = 0; i < n; i++) {
      if (!linked[i]) {
        continue;
      }
      int r = NetworkSimplex.find(comp, i);
      if (compIndex[r] < 0) {
        compIndex[r] = comps.size();
        comps.add(new IntList());
      }
      comps.get(compIndex[r]).add(i);
    }
    // normalise ranks per component (shared grid, each component starts at rank 0)
    for (IntList c : comps) {
      int min = Integer.MAX_VALUE;
      for (int k = 0; k < c.size(); k++) {
        min = Math.min(min, rank[c.get(k)]);
      }
      for (int k = 0; k < c.size(); k++) {
        rank[c.get(k)] -= min;
      }
    }
    // 4. ordering units (blocks) from insertion constraints
    IntList[] block = new IntList[n];
    int[] blockOf = new int[n];
    for (int i = 0; i < n; i++) {
      block[i] = new IntList(1);
      block[i].add(i);
      blockOf[i] = i;
    }
    // in statement order, the target goes right beside the source (a source with several targets gets the last one
    // nearest); a plain flat edge whose tail is alone and whose head already has company goes right before the head
    for (int[] ins : inserts) {
      int xi = ins[0];
      int yi = ins[1];
      if (rank[xi] != rank[yi]) {
        continue;
      }
      int bx = blockOf[xi];
      int by = blockOf[yi];
      if (bx == by) {
        boolean before = block[bx].indexOf(xi) < block[bx].indexOf(yi);
        if (ins[3] == 1 ? !before : before == (ins[2] == 1)) {
          issues.add("order constraint not honoured: " + names[xi] + " / " + names[yi]);
        }
        continue;
      }
      if (ins[3] == 1 && block[bx].size() == 1 && block[by].size() > 1) {
        IntList target = block[by];
        int at = target.indexOf(yi);
        target.insert(at, xi);
        blockOf[xi] = by;
        block[bx] = new IntList(1);
        continue;
      }
      IntList target = block[bx];
      int at = target.indexOf(xi) + (ins[2] == 1 ? 0 : 1);
      IntList moved = block[by];
      for (int k = 0; k < moved.size(); k++) {
        target.insert(at + k, moved.get(k));
        blockOf[moved.get(k)] = bx;
      }
      block[by] = new IntList(1);
    }
    // flat label extras between items
    Map<Long, Double> flatExtra = new TreeMap<>();
    for (LevelEdge le : edges) {
      if (le.u != le.v && rank[le.u] == rank[le.v] && le.hasLabel()) {
        long k = pairKey(le.u, le.v);
        flatExtra.merge(k, le.labelW + p.flatLabelExtra, Math::max);
      }
    }
    // 5. per component: layers, ordering, positions. A run of consecutive unlinked items (in creation order) is one
    // component of its own, a grid; components and runs follow each other in the order of their first item
    // (graph-layout.md 17.10), reversed in a left-to-right layout.
    List<IntList> runs = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      if (linked[i]) {
        continue;
      }
      if (i > 0 && !linked[i - 1]) {
        runs.get(runs.size() - 1).add(i);
      } else {
        IntList run = new IntList();
        run.add(i);
        runs.add(run);
      }
    }
    boolean[] inNote = new boolean[n];
    for (LevelEdge le : edges) {
      if (le.note) {
        inNote[le.u] = true;
        inNote[le.v] = true;
      }
    }
    boolean[] noteBlock = new boolean[block.length]; // a block that holds a member of a note hint, computed once
    for (int bi = 0; bi < block.length; bi++) {
      for (int m = 0; m < block[bi].size() && !noteBlock[bi]; m++) {
        noteBlock[bi] = inNote[block[bi].get(m)];
      }
    }
    List<int[]> entries = new ArrayList<>(); // {first item, 0 component / 1 run, index}
    for (int ci = 0; ci < comps.size(); ci++) {
      // a note's hint block moves to the creation place of its first member (the note), so a component follows the
      // earliest block head, not its earliest item
      int key = Integer.MAX_VALUE;
      IntList c = comps.get(ci);
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        IntList b = block[blockOf[i]];
        if (!noteBlock[blockOf[i]] || b.get(0) == i) {
          key = Math.min(key, i);
        }
      }
      entries.add(new int[] {key == Integer.MAX_VALUE ? c.get(0) : key, 0, ci});
    }
    for (int ri = 0; ri < runs.size(); ri++) {
      entries.add(new int[] {runs.get(ri).get(0), 1, ri});
    }
    entries.sort((a, b) -> Integer.compare(a[0], b[0]));
    if (p.reverseComponents) {
      java.util.Collections.reverse(entries);
    }
    double[] runX0 = new double[runs.size()];
    int maxRank = 0;
    for (IntList c : comps) {
      for (int k = 0; k < c.size(); k++) {
        maxRank = Math.max(maxRank, rank[c.get(k)]);
      }
    }
    int ranks = comps.isEmpty() ? 0 : maxRank + 1;
    double[] bandH = new double[ranks];
    double[] bandAbove = new double[ranks];
    double[] bandBelow = new double[ranks];
    double[] gapLabel = new double[Math.max(0, ranks - 1)];
    boolean[] bandHasPlain = new boolean[ranks];
    boolean[] bandHasAny = new boolean[ranks];
    boolean[] bandHasDummy = new boolean[ranks];
    for (IntList c : comps) {
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        bandH[rank[i]] = Math.max(bandH[rank[i]], h[i]);
        bandAbove[rank[i]] = Math.max(bandAbove[rank[i]], above(i));
        bandBelow[rank[i]] = Math.max(bandBelow[rank[i]], h[i] - above(i));
        bandHasAny[rank[i]] = true;
        if (!isCluster[i]) {
          bandHasPlain[rank[i]] = true;
        }
      }
    }
    // per-edge vertex chains, stored as (component layers, vertex ids)
    int[][] chain = new int[edges.size()][];
    Layers[] layersOfEdge = new Layers[edges.size()];
    double[][] vx = new double[comps.size()][];
    Layers[] compLayers = new Layers[comps.size()];
    int[] labelVertex = new int[edges.size()];
    Arrays.fill(labelVertex, -1);
    double offset = 0;
    double[] compOffset = new double[comps.size()];
    int[] vertexOfItem = new int[n];
    Arrays.fill(vertexOfItem, -1);
    for (int[] entry : entries) {
      if (entry[1] == 1) {
        runX0[entry[2]] = offset;
        offset += gridWidth(runs.get(entry[2])) + p.nodeSep;
        continue;
      }
      int ci = entry[2];
      IntList c = comps.get(ci);
      int cmax = 0;
      for (int k = 0; k < c.size(); k++) {
        cmax = Math.max(cmax, rank[c.get(k)]);
      }
      Layers g = new Layers(2 * cmax + 1);
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        vertexOfItem[i] = g.add(2 * rank[i], i, leftExt(i), rightExt(i));
      }
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        if (blockOf[i] == i && block[i].size() > 1) {
          int[] ch = new int[block[i].size()];
          for (int j = 0; j < ch.length; j++) {
            ch[j] = vertexOfItem[block[i].get(j)];
          }
          g.joinUnit(ch);
        }
      }
      for (int e = 0; e < edges.size(); e++) {
        LevelEdge le = edges.get(e);
        if (le.u == le.v || compIndexOf(comp, compIndex, le.u) != ci) {
          continue;
        }
        int ru = rank[le.u];
        int rv = rank[le.v];
        if (ru == rv) {
          continue; // flat, handled after ordering
        }
        int upper = ru < rv ? le.u : le.v;
        int lower = ru < rv ? le.v : le.u;
        int rU = Math.min(ru, rv);
        int span = Math.abs(rv - ru);
        int dummies = 2 * span - 1;
        if (p.dummyBudget[0] < dummies) {
          geom[e].kind = DIRECT;
          degraded = true;
          continue;
        }
        p.dummyBudget[0] -= dummies;
        geom[e].kind = LAYERED;
        int labelLayer = le.hasLabel() ? 2 * rU + 1 + 2 * ((span - 1) / 2) : -1;
        int[] ch = new int[dummies + 2];
        ch[0] = vertexOfItem[upper];
        int prev = ch[0];
        for (int d = 1; d <= dummies; d++) {
          int layer = 2 * rU + d;
          double le0 = 0;
          double re0 = 0;
          if (layer == labelLayer) {
            if (p.labelSide > 0) {
              re0 = le.labelW + 2;
            } else {
              le0 = le.labelW + 2;
            }
          }
          int v = g.add(layer, -1, le0, re0);
          if (layer == labelLayer) {
            labelVertex[e] = v;
          }
          if (layer % 2 == 0) {
            bandH[layer / 2] = Math.max(bandH[layer / 2], 1);
            bandHasAny[layer / 2] = true;
            bandHasPlain[layer / 2] = true;
            bandHasDummy[layer / 2] = true;
          } else if (layer == labelLayer) {
            gapLabel[layer / 2] = Math.max(gapLabel[layer / 2], le.labelH);
          }
          g.edge(prev, v);
          prev = v;
          ch[d] = v;
        }
        g.edge(prev, vertexOfItem[lower]);
        ch[dummies + 1] = vertexOfItem[lower];
        if (upper != le.u) {
          reverse(ch);
        }
        chain[e] = ch;
        layersOfEdge[e] = g;
      }
      g.freeze();
      if (!Ordering.run(g, deadline, 24)) {
        degraded = true;
      }
      final Layers gg = g;
      double[] xs = Positioning.run(g, (a, b) -> {
        boolean ra = !gg.dummy(a);
        boolean rb = !gg.dummy(b);
        if (ra && rb) {
          Double extra = flatExtra.get(pairKey(gg.item[a], gg.item[b]));
          return p.nodeSep + (extra == null ? 0 : extra);
        }
        if (!ra && !rb) {
          return p.dummySep;
        }
        return p.nodeSep / 2;
      }, deadline);
      double cw = 0;
      for (int v = 0; v < g.size(); v++) {
        cw = Math.max(cw, xs[v] + g.rightExt[v]);
      }
      compOffset[ci] = offset;
      for (int v = 0; v < g.size(); v++) {
        xs[v] += offset;
      }
      offset += cw + p.nodeSep;
      vx[ci] = xs;
      compLayers[ci] = g;
    }
    // 6. flat edges: adjacency and arc levels per rank
    List<int[]> arcs = new ArrayList<>(); // {edge, rank, lo, hi, comp}
    for (int e = 0; e < edges.size(); e++) {
      LevelEdge le = edges.get(e);
      if (le.u == le.v || rank[le.u] != rank[le.v] || !linked[le.u]) {
        continue;
      }
      int ci = compIndexOf(comp, compIndex, le.u);
      Layers g = compLayers[ci];
      int a = vertexOfItem[le.u];
      int b = vertexOfItem[le.v];
      int lo = Math.min(g.pos[a], g.pos[b]);
      int hi = Math.max(g.pos[a], g.pos[b]);
      int[] o = g.order[g.layer[a]];
      boolean adjacent = true;
      for (int k = lo + 1; k < hi; k++) {
        if (!g.dummy(o[k])) {
          adjacent = false;
          break;
        }
      }
      geom[e].kind = adjacent ? FLAT_ADJACENT : FLAT_ARC;
      if (!adjacent && !le.note) {
        arcs.add(new int[] {e, rank[le.u], lo, hi, ci, 0});
      }
    }
    arcs.sort((s, t) -> s[3] - s[2] != t[3] - t[2] ? Integer.compare(s[3] - s[2], t[3] - t[2])
        : Integer.compare(s[0], t[0]));
    double[] topExtra = new double[ranks];
    for (int i = 0; i < arcs.size(); i++) {
      int[] a = arcs.get(i);
      int level = 1;
      for (int j = 0; j < i; j++) {
        int[] b = arcs.get(j);
        if (b[1] == a[1] && b[4] == a[4] && b[2] >= a[2] && b[3] <= a[3]) {
          level = Math.max(level, b[5] + 1);
        }
      }
      a[5] = level;
      topExtra[a[1]] = Math.max(topExtra[a[1]], p.arcStep * level);
    }
    for (int r = 0; r < ranks; r++) {
      bandAbove[r] = Math.max(bandAbove[r], bandH[r] / 2);
      bandBelow[r] = Math.max(bandBelow[r], bandH[r] / 2);
      bandH[r] = Math.max(bandH[r], bandAbove[r] + bandBelow[r]);
    }
    // The rank gap is the gap between the member rows (graph-layout.md 19.2): 36 between the boxes of plain items, and
    // for a cluster item the padding it adds beyond its members counts against it, with its own box 8 away from any
    // neighbour at least. Per band: the least distance from the band's bottom (top) edge to the ink of a plain item.
    double[] minPadBelow = new double[ranks];
    double[] minPadAbove = new double[ranks];
    double[] minSlackBelowC = new double[ranks];
    double[] minSlackAboveC = new double[ranks];
    double[] minSlackBelowAny = new double[ranks];
    double[] minSlackAboveAny = new double[ranks];
    Arrays.fill(minSlackBelowAny, Double.POSITIVE_INFINITY);
    Arrays.fill(minSlackAboveAny, Double.POSITIVE_INFINITY);
    Arrays.fill(minPadBelow, Double.POSITIVE_INFINITY);
    Arrays.fill(minPadAbove, Double.POSITIVE_INFINITY);
    Arrays.fill(minSlackBelowC, Double.POSITIVE_INFINITY);
    Arrays.fill(minSlackAboveC, Double.POSITIVE_INFINITY);
    for (int r = 0; r < ranks; r++) {
      if (bandHasDummy[r]) {
        minPadBelow[r] = Math.min(minPadBelow[r], bandBelow[r] - 0.5);
        minPadAbove[r] = Math.min(minPadAbove[r], bandAbove[r] - 0.5);
        minSlackBelowAny[r] = Math.min(minSlackBelowAny[r], bandBelow[r] - 0.5);
        minSlackAboveAny[r] = Math.min(minSlackAboveAny[r], bandAbove[r] - 0.5);
      }
    }
    for (IntList c : comps) {
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        int r = rank[i];
        double sb = bandBelow[r] - (h[i] - above(i));
        double sa = bandAbove[r] - above(i);
        double padB = isCluster[i] && inkBottom != null ? inkBottom[i] : 0;
        double padA = isCluster[i] && inkTop != null ? inkTop[i] : 0;
        minPadBelow[r] = Math.min(minPadBelow[r], sb + padB);
        minPadAbove[r] = Math.min(minPadAbove[r], sa + padA);
        minSlackBelowAny[r] = Math.min(minSlackBelowAny[r], sb);
        minSlackAboveAny[r] = Math.min(minSlackAboveAny[r], sa);
        if (isCluster[i]) {
          minSlackBelowC[r] = Math.min(minSlackBelowC[r], sb);
          minSlackAboveC[r] = Math.min(minSlackAboveC[r], sa);
        }
      }
    }
    for (int r = 0; r < ranks; r++) {
      if (Double.isInfinite(minPadBelow[r])) {
        minPadBelow[r] = 0;
        minPadAbove[r] = 0;
      }
    }
    // 7. vertical positions
    double[] bandTop = new double[ranks];
    double cursor = 0;
    for (int r = 0; r < ranks; r++) {
      cursor += topExtra[r];
      bandTop[r] = Math.round(cursor); // the oracle rounds the top of a rank band (fractional heights come from text)
      cursor = bandTop[r] + bandH[r];
      if (r + 1 < ranks) {
        double gap;
        if (gapLabel[r] > 0) {
          gap = Math.max(p.rankSep, p.labelGapFloor) + p.labelGapExtra + gapLabel[r];
        } else {
          gap = p.rankSep - minPadBelow[r] - minPadAbove[r + 1];
          double viaCluster = Math.min(minSlackBelowC[r] + minSlackAboveAny[r + 1],
              minSlackBelowAny[r] + minSlackAboveC[r + 1]);
          if (!Double.isInfinite(viaCluster)) {
            gap = Math.max(gap, Math.min(p.clusterRankGap, p.rankSep) - viaCluster);
          }
        }
        cursor += gap;
      }
    }
    for (int ci = 0; ci < comps.size(); ci++) {
      IntList c = comps.get(ci);
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        int r = rank[i];
        x[i] = vx[ci][vertexOfItem[i]];
        double top = Math.round(bandTop[r] + (bandH[r] - bandAbove[r] - bandBelow[r]) / 2 + bandAbove[r] - above(i));
        y[i] = top + h[i] / 2;
      }
    }
    // 8. grids of unlinked items, one per run
    for (int ri = 0; ri < runs.size(); ri++) {
      IntList run = runs.get(ri);
      int count = run.size();
      int cols = gridCols(count);
      int rows = (count + cols - 1) / cols;
      double[] colW = new double[cols];
      double[] rowH = new double[rows];
      for (int k = 0; k < count; k++) {
        int i = run.get(k);
        colW[k % cols] = Math.max(colW[k % cols], w[i]);
        rowH[k / cols] = Math.max(rowH[k / cols], h[i]);
      }
      double x0 = runX0[ri];
      for (int k = 0; k < count; k++) {
        int i = run.get(k);
        rank[i] = -1;
        int c = k % cols;
        int r = k / cols;
        double cx = x0 + c * p.nodeSep + colW[c] / 2;
        for (int j = 0; j < c; j++) {
          cx += colW[j];
        }
        double cy = r * p.rankSep + rowH[r] / 2;
        for (int j = 0; j < r; j++) {
          cy += rowH[j];
        }
        x[i] = Math.round(cx - w[i] / 2) + w[i] / 2;
        y[i] = Math.round(cy - h[i] / 2) + h[i] / 2;
      }
    }
    // 9. edge geometry
    for (int e = 0; e < edges.size(); e++) {
      LevelEdge le = edges.get(e);
      EdgeGeom gm = geom[e];
      if (gm.kind == LAYERED) {
        Layers g = layersOfEdge[e];
        int ci = compIndexOf(comp, compIndex, le.u);
        int[] ch = chain[e];
        double[] pts = new double[2 * (ch.length - 2)];
        for (int k = 1; k < ch.length - 1; k++) {
          int v = ch[k];
          pts[2 * (k - 1)] = vx[ci][v];
          pts[2 * (k - 1) + 1] = layerY(g.layer[v], bandTop, bandH, topExtra);
        }
        gm.points = pts;
        if (labelVertex[e] >= 0) {
          int v = labelVertex[e];
          double dx = vx[ci][v];
          double dy = layerY(g.layer[v], bandTop, bandH, topExtra);
          double lx = p.labelSide > 0 ? dx + 2 : dx - 2 - le.labelW;
          gm.label = new Box(lx, dy - le.labelH / 2, le.labelW, le.labelH);
        }
      } else if (gm.kind == FLAT_ADJACENT || gm.kind == FLAT_ARC) {
        int r = rank[le.u];
        if (gm.kind == FLAT_ARC) {
          int level = 1;
          for (int[] a : arcs) {
            if (a[0] == e) {
              level = a[5];
            }
          }
          double arcY = bandTop[r] - p.arcStep * level + 4;
          gm.points = new double[] {x[le.u], arcY, x[le.v], arcY};
          if (le.hasLabel()) {
            gm.label = new Box((x[le.u] + x[le.v]) / 2 - le.labelW / 2, arcY - 2 - le.labelH, le.labelW,
                le.labelH);
          }
        } else if (le.hasLabel()) {
          int left = x[le.u] <= x[le.v] ? le.u : le.v;
          int right = left == le.u ? le.v : le.u;
          double aRight = x[left] + w[left] / 2;
          double bLeft = x[right] - w[right] / 2;
          double cy = (y[le.u] + y[le.v]) / 2;
          gm.label = new Box((aRight + bLeft) / 2 - le.labelW / 2, cy - 4 - le.labelH, le.labelW, le.labelH);
        }
      }
    }
    // 10. bounding box and normalisation
    double minX = Double.POSITIVE_INFINITY;
    double minY = Double.POSITIVE_INFINITY;
    double maxX = Double.NEGATIVE_INFINITY;
    double maxY = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < n; i++) {
      minX = Math.min(minX, x[i] - leftExt(i));
      maxX = Math.max(maxX, x[i] + rightExt(i));
      minY = Math.min(minY, y[i] - h[i] / 2);
      maxY = Math.max(maxY, y[i] + h[i] / 2);
    }
    for (int r = 0; r < ranks; r++) {
      if (topExtra[r] > 0) {
        minY = Math.min(minY, bandTop[r] - topExtra[r]);
      }
    }
    for (EdgeGeom gm : geom) {
      for (int k = 0; k + 1 < gm.points.length; k += 2) {
        minX = Math.min(minX, gm.points[k]);
        maxX = Math.max(maxX, gm.points[k]);
        minY = Math.min(minY, gm.points[k + 1]);
        maxY = Math.max(maxY, gm.points[k + 1]);
      }
      if (gm.label != null) {
        minX = Math.min(minX, gm.label.x());
        maxX = Math.max(maxX, gm.label.right());
        minY = Math.min(minY, gm.label.y());
        maxY = Math.max(maxY, gm.label.bottom());
      }
    }
    double sx = Math.floor(minX);
    double sy = Math.floor(minY);
    for (int i = 0; i < n; i++) {
      x[i] -= sx;
      y[i] -= sy;
    }
    for (EdgeGeom gm : geom) {
      for (int k = 0; k + 1 < gm.points.length; k += 2) {
        gm.points[k] -= sx;
        gm.points[k + 1] -= sy;
      }
      if (gm.label != null) {
        gm.label = gm.label.translate(-sx, -sy);
      }
    }
    width = maxX - sx;
    height = maxY - sy;
  }

  private static int gridCols(int count) {
    return (int) Math.ceil(Math.sqrt(count));
  }

  /** Width of the grid that a run of unlinked items forms. */
  private double gridWidth(IntList run) {
    int count = run.size();
    int cols = gridCols(count);
    double[] colW = new double[cols];
    for (int k = 0; k < count; k++) {
      colW[k % cols] = Math.max(colW[k % cols], w[run.get(k)]);
    }
    double total = (cols - 1) * p.nodeSep;
    for (double cw : colW) {
      total += cw;
    }
    return total;
  }

  private static double layerY(int layer, double[] bandTop, double[] bandH, double[] topExtra) {
    int r = layer / 2;
    if (layer % 2 == 0) {
      return bandTop[r] + bandH[r] / 2;
    }
    double top = bandTop[r] + bandH[r];
    double bottom = bandTop[r + 1] - topExtra[r + 1];
    return (top + bottom) / 2;
  }

  private static int compIndexOf(int[] comp, int[] compIndex, int item) {
    return compIndex[NetworkSimplex.find(comp, item)];
  }

  private static long pairKey(int a, int b) {
    return ((long) Math.min(a, b) << 32) | Math.max(a, b);
  }

  private static void reverse(int[] a) {
    for (int i = 0, j = a.length - 1; i < j; i++, j--) {
      int t = a[i];
      a[i] = a[j];
      a[j] = t;
    }
  }
}
