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
import java.util.BitSet;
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
    /** Rank offset of each end inside its item: the member a cluster item's end is on (0 for a plain item). */
    final int offU;
    final int offV;
    /**
     * Cross-axis offset of each end from the centre of its item: where the edge ends on a cluster item (the member it
     * reaches, or the anchor node of the cluster). 0 for a plain item (graph-layout.md 20.2).
     */
    final double atU;
    final double atV;
    /** Original endpoints when the class member pair has been projected onto a cluster. */
    final int memberU;
    final int memberV;

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH) {
      this(u, v, minLength, hint, hidden, labelW, labelH, false, 0, 0);
    }

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH, boolean note) {
      this(u, v, minLength, hint, hidden, labelW, labelH, note, 0, 0);
    }

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH, boolean note,
        int offU, int offV) {
      this(u, v, minLength, hint, hidden, labelW, labelH, note, offU, offV, 0, 0);
    }

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH, boolean note,
        int offU, int offV, double atU, double atV) {
      this(u, v, minLength, hint, hidden, labelW, labelH, note, offU, offV, atU, atV, -1, -1);
    }

    LevelEdge(int u, int v, int minLength, Hint hint, boolean hidden, double labelW, double labelH, boolean note,
        int offU, int offV, double atU, double atV, int memberU, int memberV) {
      this.offU = offU;
      this.offV = offV;
      this.atU = atU;
      this.atV = atV;
      this.u = u;
      this.v = v;
      this.minLength = minLength;
      this.hint = hint;
      this.hidden = hidden;
      this.labelW = labelW;
      this.labelH = labelH;
      this.note = note;
      this.memberU = memberU;
      this.memberV = memberV;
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
    double detourOffset;
    int loopIndex;
  }

  /** An item pair and its offsets, or an original endpoint pair (marked by offsets of -1). */
  private record PairKey(int a, int offA, int b, int offB) {
    static PairKey of(int u, int offU, int v, int offV) {
      return u <= v ? new PairKey(u, offU, v, offV) : new PairKey(v, offV, u, offU);
    }

    static PairKey ofMembers(LevelEdge edge) {
      return of(edge.memberU, -1, edge.memberV, -1);
    }

    boolean originalMembers() {
      return offA == -1;
    }
  }

  private static boolean isFlat(LevelEdge edge) {
    Hint hint = edge.hint;
    return hint == Hint.LEFT || hint == Hint.RIGHT || hint == Hint.SAME_RANK
        || (hint == Hint.NONE && edge.minLength == 0);
  }

  /** Tunables taken from the options and the spec. */
  static final class Params {
    double nodeSep = 18;
    double rankSep = 36;
    int labelSide = 1;
    double clusterRankGap = 8;
    double dummySep = 12.3;
    boolean labelled;
    boolean stateLayout;
    double labelGapExtra = 3.7;
    double flatLabelExtra = 4.2;
    double arcStep = 13;
    boolean reverseComponents;
    boolean unlinkedRanked;
    /** Parallel links of a pair collapse to the longest (description, state), else any flat one wins (graph-layout.md 20.1). */
    boolean longestPair;
    int maxDummies = 400_000;
    /**
     * The vertices the layout of one diagram may still add beyond its items: edge dummies and the column vertices of
     * clusters over several ranks (decision 1367). Shared by the levels of one layout; a level laid out again takes the
     * budget it had the first time ({@link LevelLayout#budgetAtStart}), so both runs decide the same.
     */
    int[] dummyBudget = {400_000};
    /**
     * The column vertices the natural pass has still to build: every cluster column of every level, known from the
     * rank pre-pass before any chain is allocated, less those already built. A long edge's dummies draw only on
     * {@code dummyBudget - committed}, so an optional chain never takes what a required column needs, whatever order
     * the levels are laid out in (decision 1374 F1).
     */
    long[] committed = {0};
  }

  /** Thrown when the cluster columns of a level alone need more vertices than the budget holds: the layout gives up. */
  static final class CapReached extends RuntimeException {
    private static final long serialVersionUID = 1L;

    CapReached(String message) {
      super(message, null, false, false);
    }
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

  /** Items that are not cells of a grid of unlinked items although they are plain nodes (braced empty containers). */
  boolean[] solo;
  boolean[] junction;
  boolean[] compositeState;
  boolean depthFirstOrder;
  /** Ordinary classes and singleton packages eligible for the one-row attachment preference. */
  BitSet attachmentItems;

  /** Distance from an item's top to the line it aligns on within its rank band; NaN means its centre. */
  double[] anchor;

  /**
   * For a cluster item: the distance from its box edge (top, bottom) to the nearest plain node inside it, or null
   * (graph-layout.md 19.2: the rank gap is measured between member rows, the cluster padding sits inside it).
   */
  double[] inkTop;
  double[] inkBottom;

  /**
   * For a cluster item: a link from outside ends at the cluster itself, so its first rank holds the anchor node and the
   * cluster takes part in the rank gap rule like a ranked one (graph-layout.md 20.2).
   */
  boolean[] anchored;

  /** For a cluster item: the level that laid it out (its bands span several of this level's ranks), else null. */
  LevelLayout[] child;

  /** Vertical geometry imposed by the parent level on a cluster's level; null for a level that places itself. */
  static final class Imposed {
    double[] top;
    double[] h;
    double[] above;
    double[] below;
    double[] topExtra;
    /** Top of the level's content (where an unlinked grid starts). */
    double base;
  }

  Imposed imposed;

  /** Number of rank bands this level occupies (0 when it holds only unlinked items). */
  int bandCount;
  /** The final band geometry (after normalisation); a cluster's parent reads it to impose it on the cluster. */
  double[] fTop = new double[0];
  double[] fH = new double[0];
  double[] fAbove = new double[0];
  double[] fBelow = new double[0];
  double[] fTopExtra = new double[0];
  /** Label gap contributed to the gap after each band (0 when none). */
  double[] fGapLabel = new double[0];
  /** The gap actually left after each band. */
  double[] fGap = new double[0];
  /** The vertical extent of everything this level drew (items, edge geometry, arc rows), in its final frame. */
  double contentTop;
  double contentBottom;
  /** For a cluster item laid out over several ranks: the extent of its members, with its padding. */
  double[] boxTop;
  double[] boxBottom;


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
  /** The vertex budget when {@link #run} began, so a second run of the level can be given the same. */
  int budgetAtStart;
  /** The column budget committed when {@link #run} began, so a second run of the level can be given the same. */
  long committedAtStart;
  /**
   * Set for the rank pre-pass (decision 1374 F1): {@link #run} stops once the ranks are known, leaving
   * {@link #bandCount}, {@link #rankResult} and {@link #columnDemand}.
   */
  boolean rankOnly;
  /** The ranking of this level's pre-pass, reused by its natural run instead of ranking again; null to rank. */
  Ranking preRank;
  /** The ranking this level computed (or reused). */
  Ranking rankResult;
  /** The column vertices this level builds for its clusters over several ranks (set by the pre-pass). */
  long columnDemand;
  /** The cluster of this level with the longest column, and its span: named when the columns cannot all fit. */
  String widestColumn;
  int widestSpan;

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
    budgetAtStart = p.dummyBudget[0];
    committedAtStart = p.committed[0];
    if (n == 0) {
      return;
    }
    // 0. the rank span of each item: a cluster laid out over several ranks occupies all of them (graph-layout.md 19.2,
    // R-C1); a plain item, or a cluster with nothing ranked inside it, is one band
    int[] span = new int[n];
    for (int i = 0; i < n; i++) {
      span[i] = child != null && child[i] != null && child[i].bandCount > 0 ? child[i].bandCount : 1;
    }
    // 1. classify constraints
    IntList dT = new IntList();
    IntList dH = new IntList();
    IntList dL = new IntList();
    IntList dO = new IntList(); // the member-offset part of each length: a reversed constraint takes it the other way
    BitSet memberPreferences = new BitSet();
    List<int[]> inserts = new ArrayList<>(); // {x, y, left?1:0, plain?1:0, offX, offY}
    boolean[] linked = new boolean[n];
    for (int i = 0; i < n; i++) {
      linked[i] = linkedElsewhere[i] || p.unlinkedRanked;
    }
    // Every link is a constraint tail -> head of a minimum length (graph-layout.md 16.1). One depth-first search over
    // all of them, flat ones included, breaks the cycles (20.1, R-D1: `Ranking`), and parallel links of a pair collapse
    // to one: to the longest in description and state diagrams, a pair being flat only when every link is (R-D2); in
    // the class family any flat link makes the whole pair flat (16.3). A flat link that reaches a cluster is weak
    // (4.3) unless a flat and a directed TB class link share the same original member pair. Flat edges stay preferences
    // (16.1): a constraint of length 0 in the network simplex. Notes enter as hidden hint edges (17.3). An end
    // that sits inside a cluster item
    // is at the rank offset of its member: rank(head) + offHead >= rank(tail) + offTail + len, so a cluster is one rigid
    // block on the global rank grid (19.2, R-C1).
    Map<PairKey, int[]> pairs = new java.util.LinkedHashMap<>(); // {tail, head, len, flat?1:0, flatTail, flatHead, weak?1:0, offT, offH}
    Map<PairKey, int[]> pairInsert = new java.util.HashMap<>();
    java.util.Set<PairKey> mixedMemberPairs = new java.util.HashSet<>();
    java.util.Set<PairKey> directedMemberPairs = new java.util.HashSet<>();
    for (LevelEdge edge : edges) {
      if (edge.memberU >= 0 && edge.u != edge.v) {
        (isFlat(edge) ? mixedMemberPairs : directedMemberPairs).add(PairKey.ofMembers(edge));
      }
    }
    mixedMemberPairs.retainAll(directedMemberPairs);
    List<int[]> cons = new ArrayList<>(); // {tail, head, len incl. offsets, flat?1:0, weak?1:0}, in statement order
    List<PairKey> consKeys = new ArrayList<>();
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
      boolean flat = isFlat(le);
      int tail;
      int head;
      int len;
      int offT;
      int offH;
      switch (hint) {
        case LEFT -> {
          tail = le.v;
          head = le.u;
          offT = le.offV;
          offH = le.offU;
          len = 0;
        }
        case UP -> {
          tail = le.v;
          head = le.u;
          offT = le.offV;
          offH = le.offU;
          len = Math.max(1, le.minLength);
        }
        case DOWN -> {
          tail = le.u;
          head = le.v;
          offT = le.offU;
          offH = le.offV;
          len = Math.max(1, le.minLength);
        }
        default -> {
          tail = le.u;
          head = le.v;
          offT = le.offU;
          offH = le.offV;
          len = flat ? 0 : le.minLength;
        }
      }
      PairKey original = le.memberU >= 0 ? PairKey.ofMembers(le) : null;
      boolean memberPair = original != null && mixedMemberPairs.contains(original);
      PairKey key = memberPair ? original : PairKey.of(le.u, le.offU, le.v, le.offV);
      boolean weak = flat && !memberPair && (isCluster[le.u] || isCluster[le.v]);
      int[] cur = pairs.get(key);
      if (cur == null) {
        cur = new int[] {0, 0, -1, 0, 0, 0, 0, 0, 0};
        pairs.put(key, cur);
      }
      if (flat) {
        if (cur[3] == 0) {
          cur[3] = 1;
          cur[4] = tail;
          cur[5] = head;
          cur[6] = weak ? 1 : 0;
          cur[7] = offT;
          cur[8] = offH;
        }
        // order insertion: the first flat edge of the pair says which side the items sit on. A plain flat edge between
        // two clusters does not order them: clusters stay in creation order (graph-layout.md 19.2, R-C3)
        if (hint != Hint.SAME_RANK && !(isCluster[le.u] && isCluster[le.v] && hint == Hint.NONE)) {
          pairInsert.putIfAbsent(key,
              new int[] {le.u, le.v, hint == Hint.LEFT ? 1 : 0, hint == Hint.NONE ? 1 : 0, le.offU, le.offV});
        }
      } else {
        cur[2] = Math.max(cur[2], len);
      }
      cons.add(new int[] {tail, head, len + offT - offH, flat ? 1 : 0, weak ? 1 : 0, offT - offH});
      consKeys.add(key);
    }
    // a pair is flat when it has a flat link that is not weak (or has no directed link): in the class family any flat
    // link decides, in description and state only a pair without a directed link is (R-D2)
    java.util.Set<PairKey> flatPairs = new java.util.HashSet<>();
    java.util.Set<PairKey> reducedMemberPairs = new java.util.HashSet<>();
    for (Map.Entry<PairKey, int[]> en : pairs.entrySet()) {
      int[] c = en.getValue();
      boolean pairFlat = p.longestPair ? c[3] == 1 && c[2] < 0 : c[3] == 1 && (c[6] == 0 || c[2] < 0);
      if (pairFlat) {
        flatPairs.add(en.getKey());
        if (c[2] >= 0 && en.getKey().originalMembers()) {
          reducedMemberPairs.add(en.getKey());
        }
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
    java.util.Set<PairKey> emittedFlat = new java.util.HashSet<>();
    for (int k = 0; k < cons.size(); k++) {
      int[] ce = cons.get(k);
      PairKey key = consKeys.get(k);
      boolean flat = ce[3] == 1;
      if (flatPairs.contains(key)) {
        if (!flat || !emittedFlat.add(key)) {
          continue; // one flat constraint stands for the pair
        }
        int[] c = pairs.get(key);
        // the first flat link's direction and offsets
        if (reducedMemberPairs.contains(key)) {
          memberPreferences.set(dT.size());
        }
        dT.add(c[4]);
        dH.add(c[5]);
        dL.add(c[7] - c[8]);
        dO.add(c[7] - c[8]);
        continue;
      }
      if (flat && ce[4] == 1) {
        continue; // a weak flat link loses against a directed one of the pair
      }
      dT.add(ce[0]);
      dH.add(ce[1]);
      dL.add(ce[2]);
      dO.add(ce[5]);
    }
    // 2. ranks
    Ranking rk = preRank != null && preRank.rank.length == n ? preRank
        : Ranking.compute(n, dT.toArray(), dH.toArray(), dL.toArray(), dO.toArray(), memberPreferences, deadline);
    rankResult = rk;
    degraded |= rk.degraded;
    System.arraycopy(rk.rank, 0, rank, 0, n);
    // flat edges are preferences (graph-layout.md 16.1): report those that ended on different ranks
    for (int[] c : pairs.values()) {
      if (c[3] == 1 && rank[c[0]] + c[7] != rank[c[1]] + c[8]) {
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
    int[] blockOff = new int[n]; // the offset at which an item joins the block that holds it (a cluster joins at one member)
    Arrays.fill(blockOff, Integer.MIN_VALUE);
    for (int[] ins : inserts) {
      int xi = ins[0];
      int yi = ins[1];
      if (rank[xi] + ins[4] != rank[yi] + ins[5]) {
        continue;
      }
      if ((blockOff[xi] != Integer.MIN_VALUE && blockOff[xi] != ins[4])
          || (blockOff[yi] != Integer.MIN_VALUE && blockOff[yi] != ins[5])) {
        issues.add("order constraint not honoured: " + names[xi] + " / " + names[yi]);
        continue;
      }
      blockOff[xi] = ins[4];
      blockOff[yi] = ins[5];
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
    if (p.stateLayout && p.reverseComponents) {
      gatherTopNotes(block, blockOf);
    }
    // flat label extras between items
    Map<Long, Double> flatExtra = new TreeMap<>();
    for (LevelEdge le : edges) {
      if (le.u != le.v && rank[le.u] + le.offU == rank[le.v] + le.offV && le.hasLabel()) {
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
      // an unlinked container is a box of its own on the row of the level, never a cell of the grid (graph-layout.md
      // 20.1 of round 3B: braced empty rectangles are siblings on one rank)
      if (i > 0 && !linked[i - 1] && !alone(i) && !alone(i - 1)) {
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
        maxRank = Math.max(maxRank, rank[c.get(k)] + span[c.get(k)] - 1);
      }
    }
    int ranks = comps.isEmpty() ? 0 : maxRank + 1;
    if (rankOnly) {
      // the pre-pass: the bands and the columns this level will build are known now (decision 1374 F1)
      bandCount = ranks;
      for (int i = 0; i < n; i++) {
        if (!linked[i]) {
          rank[i] = -1; // as the natural run leaves an item of a grid
        }
      }
      for (IntList c : comps) {
        for (int k = 0; k < c.size(); k++) {
          int i = c.get(k);
          if (span[i] > 1) {
            columnDemand += 2L * span[i] - 2;
            if (span[i] > widestSpan) {
              widestSpan = span[i];
              widestColumn = names[i];
            }
          }
        }
      }
      return;
    }
    double[] bandH = new double[ranks];
    double[] bandAbove = new double[ranks];
    double[] bandBelow = new double[ranks];
    double[] gapLabel = new double[Math.max(0, ranks - 1)];
    boolean[] bandHasPlain = new boolean[ranks];
    boolean[] bandHasAny = new boolean[ranks];
    boolean[] bandHasDummy = new boolean[ranks];
    double[] childTopExtra = new double[ranks];
    double[] childGap = new double[Math.max(0, ranks - 1)];
    for (IntList c : comps) {
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        if (child != null && child[i] != null && child[i].bandCount > 0) {
          // a cluster laid out over several ranks adds the bands of its members to the grid
          LevelLayout ch = child[i];
          for (int b = 0; b < ch.bandCount; b++) {
            int r = rank[i] + b;
            bandH[r] = Math.max(bandH[r], ch.fH[b]);
            bandAbove[r] = Math.max(bandAbove[r], ch.fAbove[b]);
            bandBelow[r] = Math.max(bandBelow[r], ch.fBelow[b]);
            bandHasAny[r] = true;
            bandHasPlain[r] = true;
            childTopExtra[r] = Math.max(childTopExtra[r], ch.fTopExtra[b]);
            if (b + 1 < ch.bandCount) {
              gapLabel[r] = Math.max(gapLabel[r], ch.fGapLabel[b]);
              childGap[r] = Math.max(childGap[r], ch.fGap[b]);
            }
          }
          continue;
        }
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
    int[][] chainV = new int[n][]; // a cluster item over several ranks: its vertex in each layer it spans
    // the cluster columns are structure and a long edge's dummies are optional (a long edge degrades to DIRECT): the
    // edges draw only on what is left after every column the natural pass has still to build, this level's and every
    // other level's (Params.committed, from the rank pre-pass; decision 1374 F1)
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
        cmax = Math.max(cmax, rank[c.get(k)] + span[c.get(k)] - 1);
      }
      Layers g = new Layers(2 * cmax + 1);
      if (depthFirstOrder) {
        g.compositeLinks = new java.util.BitSet();
      }
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        vertexOfItem[i] = g.add(2 * rank[i], i, leftExt(i), rightExt(i));
        if (span[i] > 1) {
          // the cluster is a column of vertices, one in every layer it spans, kept straight like a long edge; the
          // column is part of the structure (it cannot be dropped like a long edge's dummies), so a column the
          // budget cannot hold ends the layout (decision 1367)
          int need = 2 * span[i] - 2;
          if (p.dummyBudget[0] < need) {
            throw new CapReached("cluster " + names[i] + " spans " + span[i] + " ranks");
          }
          p.dummyBudget[0] -= need;
          p.committed[0] = Math.max(0, p.committed[0] - need);
          chainV[i] = new int[2 * span[i] - 1];
          chainV[i][0] = vertexOfItem[i];
          int prevV = vertexOfItem[i];
          for (int d = 1; d < chainV[i].length; d++) {
            int v = g.add(2 * rank[i] + d, -(i + 2), leftExt(i), rightExt(i));
            g.edge(prevV, v);
            prevV = v;
            chainV[i][d] = v;
          }
        }
      }
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        if (blockOf[i] == i && block[i].size() > 1) {
          int[] ch = new int[block[i].size()];
          boolean sameLayer = true;
          for (int j = 0; j < ch.length; j++) {
            int it = block[i].get(j);
            int off = blockOff[it] == Integer.MIN_VALUE ? 0 : blockOff[it];
            int off0 = blockOff[block[i].get(0)] == Integer.MIN_VALUE ? 0 : blockOff[block[i].get(0)];
            ch[j] = vtx(chainV, vertexOfItem, it, off);
            sameLayer &= rank[it] + off == rank[block[i].get(0)] + off0;
          }
          if (sameLayer) {
            g.joinUnit(ch);
          }
        }
      }
      boolean[] startRows = null;
      for (int e = 0; e < edges.size(); e++) {
        LevelEdge le = edges.get(e);
        if (le.u == le.v || compIndexOf(comp, compIndex, le.u) != ci) {
          continue;
        }
        int ru = rank[le.u] + le.offU;
        int rv = rank[le.v] + le.offV;
        if (ru == rv) {
          if (compositeState != null && le.hint == Hint.SAME_RANK) {
            if (startRows == null) {
              startRows = new boolean[cmax + 1];
            }
            startRows[ru] = true;
          }
          continue; // flat, handled after ordering
        }
        int upper = ru < rv ? le.u : le.v;
        int lower = ru < rv ? le.v : le.u;
        int upperOff = ru < rv ? le.offU : le.offV;
        int lowerOff = ru < rv ? le.offV : le.offU;
        double upperAt = ru < rv ? le.atU : le.atV;
        double lowerAt = ru < rv ? le.atV : le.atU;
        int rU = Math.min(ru, rv);
        int edgeSpan = Math.abs(rv - ru);
        int dummies = 2 * edgeSpan - 1;
        if (p.dummyBudget[0] - p.committed[0] < dummies || deadline.expired()) {
          geom[e].kind = DIRECT;
          degraded = true;
          continue;
        }
        p.dummyBudget[0] -= dummies;
        geom[e].kind = LAYERED;
        // A detached state composite counts as one rank. Its box already spans the expanded body.
        int labelLayer = -1;
        if (le.hasLabel()) {
          labelLayer = 2 * rU + (p.stateLayout ? edgeSpan : 1 + 2 * ((edgeSpan - 1) / 2));
        }
        int[] ch = new int[dummies + 2];
        ch[0] = vtx(chainV, vertexOfItem, upper, upperOff);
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
          if (depthFirstOrder && d == 1 && (isCluster[lower]
              || (compositeState != null && compositeState[lower]))) {
            g.compositeLinks.set(v);
          }
          if (layer % 2 == 0) {
            double slot = layer == labelLayer ? Math.round(le.labelH + p.labelGapExtra) : 1;
            bandH[layer / 2] = Math.max(bandH[layer / 2], slot);
            bandHasAny[layer / 2] = true;
            bandHasPlain[layer / 2] = true;
            bandHasDummy[layer / 2] = true;
          } else if (layer == labelLayer) {
            gapLabel[layer / 2] = Math.max(gapLabel[layer / 2], le.labelH);
          }
          g.edge(prev, v, d == 1 ? upperAt : 0, 0);
          prev = v;
          ch[d] = v;
        }
        int lowerV = vtx(chainV, vertexOfItem, lower, lowerOff);
        g.edge(prev, lowerV, 0, lowerAt);
        ch[dummies + 1] = lowerV;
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
      if (cmax == 0 && c.size() == 4 && attachmentItems != null) {
        orderSingletonPackageLast(g);
      }
      orderColumns(g, chainV, c);
      final Layers gg = g;
      Positioning.Separation gap = (a, b) -> {
        boolean ra = gg.owner(a) >= 0;
        boolean rb = gg.owner(b) >= 0;
        if (ra && rb) {
          Double extra = flatExtra.get(pairKey(gg.owner(a), gg.owner(b)));
          return p.nodeSep + (extra == null ? 0 : extra);
        }
        if (!ra && !rb) {
          return p.dummySep;
        }
        return p.nodeSep / 2;
      };
      double[] xs = Positioning.run(g, gap, deadline);
      straightenColumns(g, xs, chainV, c, gap);
      if (startRows != null) {
        centreStartRows(g, xs, startRows);
      }
      if (junction != null) {
        centreJunctions(g, xs, c, vertexOfItem, gap);
      }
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
      if (le.u == le.v || rank[le.u] + le.offU != rank[le.v] + le.offV || !linked[le.u]) {
        continue;
      }
      int ci = compIndexOf(comp, compIndex, le.u);
      Layers g = compLayers[ci];
      int a = vtx(chainV, vertexOfItem, le.u, le.offU);
      int b = vtx(chainV, vertexOfItem, le.v, le.offV);
      int lo = Math.min(g.pos[a], g.pos[b]);
      int hi = Math.max(g.pos[a], g.pos[b]);
      int[] o = g.order[g.layer[a]];
      boolean adjacent = true;
      for (int k = lo + 1; k < hi; k++) {
        if (!g.dummy(o[k]) || g.owner(o[k]) >= 0) {
          adjacent = false;
          break;
        }
      }
      geom[e].kind = adjacent ? FLAT_ADJACENT : FLAT_ARC;
      if (!adjacent) {
        int r = rank[le.u] + le.offU;
        if (r == 0 && p.stateLayout && p.reverseComponents && !isCluster[le.u] && !isCluster[le.v]) {
          geom[e].detourOffset = p.labelled ? Math.ceil(p.rankSep / 2) / 2 : p.rankSep / 2;
        }
        if (!le.note || geom[e].detourOffset > 0) {
          arcs.add(new int[] {e, r, lo, hi, ci, 0});
        }
      }
    }
    arcs.sort((s, t) -> s[3] - s[2] != t[3] - t[2] ? Integer.compare(s[3] - s[2], t[3] - t[2])
        : Integer.compare(s[0], t[0]));
    double[] topExtra = new double[ranks];
    // the nesting levels compare each arc with the shorter ones before it (quadratic in the flat arcs of one rank): the
    // loop polls the deadline, and once it has passed the remaining arcs take level 1 and the layout is degraded
    // (decision 1394: 40,000 flat links took 31 s here with any budget)
    boolean late = false;
    for (int i = 0; i < arcs.size(); i++) {
      int[] a = arcs.get(i);
      int level = 1;
      if (!late && deadline.expired()) {
        late = true;
        degraded = true;
      }
      for (int j = late ? i : 0; j < i; j++) {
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
    for (int r = 0; r < ranks; r++) {
      topExtra[r] = Math.max(topExtra[r], childTopExtra[r]);
    }
    // The rank gap is the gap between the member rows (graph-layout.md 19.2): 36 between the boxes of plain items; a
    // cluster adds its padding beyond its first and last member rows (43 and 16 here, more when nested) and keeps its
    // box 8 away from any neighbour at least. Per band: the least slack from its edge to a member, and the greatest
    // padding that sticks out beyond a member row.
    double[] minSb = new double[ranks];
    double[] minSa = new double[ranks];
    double[] maxPadB = new double[ranks];
    double[] maxPadA = new double[ranks];
    Arrays.fill(minSb, Double.POSITIVE_INFINITY);
    Arrays.fill(minSa, Double.POSITIVE_INFINITY);
    Arrays.fill(maxPadB, Double.NEGATIVE_INFINITY);
    Arrays.fill(maxPadA, Double.NEGATIVE_INFINITY);
    for (int r = 0; r < ranks; r++) {
      if (bandHasDummy[r]) {
        slack(minSb, maxPadB, r, bandBelow[r] - 0.5, 0);
        slack(minSa, maxPadA, r, bandAbove[r] - 0.5, 0);
      }
    }
    for (IntList c : comps) {
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        if (child != null && child[i] != null && child[i].bandCount > 0) {
          LevelLayout ch = child[i];
          for (int b = 0; b < ch.bandCount; b++) {
            int r = rank[i] + b;
            slack(minSb, maxPadB, r, bandBelow[r] - ch.fBelow[b], b == ch.bandCount - 1 && inkBottom != null ? inkBottom[i] : 0);
            slack(minSa, maxPadA, r, bandAbove[r] - ch.fAbove[b], b == 0 && inkTop != null ? inkTop[i] : 0);
          }
        } else if (anchored != null && anchored[i] && inkTop != null && isCluster[i]) {
          // a cluster whose members are an unranked grid, reached by a link from outside: the link ends at its anchor,
          // in the first row, so the box sits 8 from its neighbour and the members 36 (graph-layout.md 20.2)
          double sb = bandBelow[rank[i]] - (h[i] - above(i));
          double sa = bandAbove[rank[i]] - above(i);
          slack(minSb, maxPadB, rank[i], sb + inkBottom[i], inkBottom[i]);
          slack(minSa, maxPadA, rank[i], sa + inkTop[i], inkTop[i]);
        } else {
          slack(minSb, maxPadB, rank[i], bandBelow[rank[i]] - (h[i] - above(i)), 0);
          slack(minSa, maxPadA, rank[i], bandAbove[rank[i]] - above(i), 0);
        }
      }
    }
    double[] gapAfter = new double[Math.max(0, ranks - 1)];
    double rankGap = p.labelled ? 2 * Math.ceil(p.rankSep / 2) : p.rankSep;
    for (int r = 0; r + 1 < ranks; r++) {
      double gap;
      if (gapLabel[r] > 0) {
        // the label's room is between the boxes of two clusters, so their padding adds to it
        double labelledGap = p.labelled ? rankGap + Math.round(p.labelGapExtra + gapLabel[r])
            : Math.max(p.rankSep, 16) + p.labelGapExtra + gapLabel[r];
        gap = labelledGap + Math.max(0, Double.isInfinite(maxPadB[r]) ? 0 : maxPadB[r])
            + Math.max(0, Double.isInfinite(maxPadA[r + 1]) ? 0 : maxPadA[r + 1]);
      } else {
        double emptyGap = rankGap + (p.labelled ? 1 : 0);
        gap = Double.isInfinite(minSb[r]) || Double.isInfinite(minSa[r + 1]) ? emptyGap
            : emptyGap - minSb[r] - minSa[r + 1];
        if (!Double.isInfinite(maxPadB[r]) && !Double.isInfinite(maxPadA[r + 1])) {
          gap = Math.max(gap, Math.min(p.clusterRankGap, p.rankSep) + maxPadB[r] + maxPadA[r + 1]);
        }
      }
      gapAfter[r] = Math.max(gap, childGap[r]);
    }
    // 7. vertical positions: the level's own bands, or those its parent imposes on a cluster
    double[] bandTop = new double[ranks];
    if (imposed != null && imposed.top.length == ranks) {
      for (int r = 0; r < ranks; r++) {
        bandTop[r] = imposed.top[r];
        bandH[r] = imposed.h[r];
        bandAbove[r] = imposed.above[r];
        bandBelow[r] = imposed.below[r];
        topExtra[r] = imposed.topExtra[r];
      }
    } else {
      double cursor = 0;
      for (int r = 0; r < ranks; r++) {
        cursor += topExtra[r];
        bandTop[r] = Math.round(cursor); // the oracle rounds the top of a rank band (fractional heights come from text)
        cursor = bandTop[r] + bandH[r];
        if (r + 1 < ranks) {
          cursor += gapAfter[r];
        }
      }
    }
    boxTop = new double[n];
    boxBottom = new double[n];
    for (int ci = 0; ci < comps.size(); ci++) {
      IntList c = comps.get(ci);
      for (int k = 0; k < c.size(); k++) {
        int i = c.get(k);
        int r = rank[i];
        x[i] = vx[ci][vertexOfItem[i]];
        if (child != null && child[i] != null && child[i].bandCount > 0) {
          LevelLayout ch = child[i];
          int last = r + ch.bandCount - 1;
          double lineTop = bandTop[r] + (bandH[r] - bandAbove[r] - bandBelow[r]) / 2 + bandAbove[r];
          double lineBottom = bandTop[last] + (bandH[last] - bandAbove[last] - bandBelow[last]) / 2 + bandAbove[last];
          boxTop[i] = lineTop - ch.fAbove[0] - (inkTop != null ? inkTop[i] : 0);
          boxBottom[i] = lineBottom + ch.fBelow[ch.bandCount - 1] + (inkBottom != null ? inkBottom[i] : 0);
          y[i] = (boxTop[i] + boxBottom[i]) / 2;
          continue;
        }
        double top = Math.round(bandTop[r] + (bandH[r] - bandAbove[r] - bandBelow[r]) / 2 + bandAbove[r] - above(i));
        y[i] = top + h[i] / 2;
        boxTop[i] = top;
        boxBottom[i] = top + h[i];
      }
    }
    // 8. grids of unlinked items, one per run (an imposed level starts them where its content starts)
    double gridBase = imposed == null ? 0 : imposed.base;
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
        y[i] = gridBase + Math.round(cy - h[i] / 2) + h[i] / 2;
        boxTop[i] = y[i] - h[i] / 2;
        boxBottom[i] = y[i] + h[i] / 2;
      }
    }
    // 9. edge geometry
    int[][] arcOfEdge = new int[edges.size()][];
    for (int[] arc : arcs) {
      arcOfEdge[arc[0]] = arc;
    }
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
        int r = rank[le.u] + le.offU;
        if (gm.kind == FLAT_ARC) {
          int[] arc = arcOfEdge[e];
          int level = arc == null ? 1 : arc[5];
          double arcY = bandTop[r] - p.arcStep * level + 4;
          if (gm.detourOffset > 0) {
            int first = arc[2] + 1;
            int last = arc[3] - 1;
            Layers g = compLayers[arc[4]];
            int[] row = g.order[0];
            while (g.owner(row[first]) < 0) {
              first++;
            }
            while (g.owner(row[last]) < 0) {
              last--;
            }
            int start = g.owner(row[first]);
            int end = g.owner(row[last]);
            arcY = bandTop[r] - gm.detourOffset;
            gm.points = new double[] {x[start] - Math.rint(w[start]) / 2, arcY,
                x[end] + Math.rint(w[end]) / 2, arcY};
            if (x[le.u] > x[le.v]) {
              double swap = gm.points[0];
              gm.points[0] = gm.points[2];
              gm.points[2] = swap;
            }
          } else {
            gm.points = new double[] {x[le.u], arcY, x[le.v], arcY};
          }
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
      minY = Math.min(minY, boxTop[i]);
      maxY = Math.max(maxY, boxBottom[i]);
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
    double sy = imposed != null ? 0 : Math.floor(minY);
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
    contentTop = minY - sy;
    contentBottom = maxY - sy;
    bandCount = ranks;
    fTop = new double[ranks];
    fH = bandH;
    fAbove = bandAbove;
    fBelow = bandBelow;
    fTopExtra = topExtra;
    fGapLabel = new double[ranks];
    fGap = new double[ranks];
    for (int r = 0; r < ranks; r++) {
      fTop[r] = bandTop[r] - sy;
      if (r + 1 < ranks) {
        fGapLabel[r] = gapLabel[r];
        fGap[r] = gapAfter[r];
      }
    }
    for (int i = 0; i < n; i++) {
      boxTop[i] -= sy;
      boxBottom[i] -= sy;
    }
  }

  /** Gather top notes before the first noted member of a flat chain (width-fit.md N1). */
  private void gatherTopNotes(IntList[] block, int[] blockOf) {
    int[] targetOfNote = new int[block.length];
    Arrays.fill(targetOfNote, -1);
    for (LevelEdge edge : edges) {
      if (edge.note && edge.hint == Hint.LEFT && blockOf[edge.u] == blockOf[edge.v]) {
        targetOfNote[edge.v] = edge.u;
      }
    }
    for (int b = 0; b < block.length; b++) {
      IntList members = block[b];
      if (members.size() < 4) {
        continue;
      }
      Map<Integer, IntList> notesByTarget = new java.util.HashMap<>();
      for (int k = 0; k < members.size(); k++) {
        int member = members.get(k);
        int target = targetOfNote[member];
        if (target >= 0) {
          notesByTarget.computeIfAbsent(target, unused -> new IntList(1)).add(member);
        }
      }
      if (notesByTarget.size() < 2) {
        continue;
      }
      IntList ordered = new IntList(members.size());
      boolean gathered = false;
      for (int k = 0; k < members.size(); k++) {
        int member = members.get(k);
        if (targetOfNote[member] >= 0) {
          continue;
        }
        if (!gathered && notesByTarget.containsKey(member)) {
          for (int r = members.size() - 1; r >= k; r--) {
            IntList notes = notesByTarget.get(members.get(r));
            if (notes != null) {
              for (int j = 0; j < notes.size(); j++) {
                ordered.add(notes.get(j));
              }
            }
          }
          gathered = true;
        }
        ordered.add(member);
      }
      block[b] = ordered;
    }
  }

  /** Centre an external start's target row over the following nested composite (width-fit.md O2). */
  private void centreStartRows(Layers g, double[] xs, boolean[] startRows) {
    int nested = -1;
    for (int r = startRows.length - 1; r >= 0; r--) {
      int[] row = g.order[2 * r];
      if (startRows[r] && nested >= 0 && row.length > 0
          && Arrays.stream(row).noneMatch(v -> g.owner(v) >= 0 && isCluster[g.owner(v)])) {
        int left = row[0];
        int right = row[row.length - 1];
        double centre = (xs[left] - g.leftExt[left] + xs[right] + g.rightExt[right]) / 2;
        double shift = xs[nested] - centre;
        double width = xs[right] + g.rightExt[right] - xs[left] + g.leftExt[left];
        if (width <= g.leftExt[nested] + g.rightExt[nested]) {
          for (int v : row) {
            xs[v] += shift;
          }
        }
      }
      if (row.length == 1 && !g.dummy(row[0]) && compositeState[g.item[row[0]]]) {
        nested = row[0];
      }
    }
  }

  /** Centre a fork or join across its fan, within the space left by its neighbours on the rank (width-fit.md F1). */
  private void centreJunctions(Layers g, double[] xs, IntList items, int[] vertexOfItem, Positioning.Separation sep) {
    for (int k = 0; k < items.size(); k++) {
      int item = items.get(k);
      if (!junction[item]) {
        continue;
      }
      int v = vertexOfItem[item];
      boolean down = g.downs[v].length >= g.ups[v].length;
      int[] fan = down ? g.downs[v] : g.ups[v];
      if (fan.length < 2) {
        continue;
      }
      double first = Double.POSITIVE_INFINITY;
      double last = Double.NEGATIVE_INFINITY;
      for (int branch : fan) {
        int end = branch;
        while (g.owner(end) < 0) {
          int[] next = down ? g.downs[end] : g.ups[end];
          if (next.length != 1 || deadline.expired()) {
            break;
          }
          end = next[0];
        }
        first = Math.min(first, xs[end]);
        last = Math.max(last, xs[end]);
      }
      int[] row = g.order[g.layer[v]];
      int at = g.pos[v];
      int left = at == 0 ? -1 : row[at - 1];
      int right = at + 1 == row.length ? -1 : row[at + 1];
      double lo = left < 0 ? g.leftExt[v] : xs[left] + g.rightExt[left] + sep.gap(left, v) + g.leftExt[v];
      double hi = right < 0 ? Double.POSITIVE_INFINITY
          : xs[right] - g.leftExt[right] - sep.gap(v, right) - g.rightExt[v];
      if (lo <= hi) {
        xs[v] = Math.max(lo, Math.min(hi, (first + last) / 2));
      }
    }
  }

  /**
   * A cluster's column of vertices must be straight (the box is one rectangle): every vertex takes its head's x, then
   * the separations are re-established by pushing whole columns right, until nothing moves (the order keeps the
   * columns apart, so this ends; the pass count is bounded and the deadline respected).
   */
  private void straightenColumns(Layers g, double[] xs, int[][] chainV, IntList items, Positioning.Separation gap) {
    boolean any = false;
    for (int k = 0; k < items.size(); k++) {
      int[] col = chainV[items.get(k)];
      if (col != null) {
        any = true;
        for (int j = 1; j < col.length; j++) {
          xs[col[j]] = xs[col[0]];
        }
      }
    }
    if (!any) {
      return;
    }
    int[][] group = new int[g.size()][];
    for (int k = 0; k < items.size(); k++) {
      int[] col = chainV[items.get(k)];
      if (col != null) {
        for (int v : col) {
          group[v] = col;
        }
      }
    }
    double[] start = xs.clone();
    for (int pass = 0; pass < 200 && !deadline.expired(); pass++) {
      boolean changed = false;
      for (int l = 0; l < g.layerCount; l++) {
        int[] o = g.order[l];
        for (int i = 1; i < o.length; i++) {
          int a = o[i - 1];
          int b = o[i];
          double need = xs[a] + g.rightExt[a] + g.leftExt[b] + gap.gap(a, b);
          if (xs[b] < need - 1e-9) {
            double dx = Math.ceil(need - xs[b] - 1e-9);
            if (group[b] == null) {
              xs[b] += dx;
            } else {
              for (int v : group[b]) {
                xs[v] += dx;
              }
            }
            changed = true;
          }
        }
      }
      if (!changed) {
        return;
      }
    }
    System.arraycopy(start, 0, xs, 0, xs.length); // the order left a cycle: keep the straight columns, accept overlaps
    degraded = true;
  }

  /** Prefer the outside package position on the attachment row, preserving the established order of the roots. */
  private void orderSingletonPackageLast(Layers g) {
    int[] row = g.order[0];
    int packageAt = -1;
    for (int i = 0; i < row.length; i++) {
      int item = g.item[row[i]];
      if (!attachmentItems.get(item)) {
        return;
      }
      if (isCluster[item]) {
        if (packageAt >= 0) {
          return;
        }
        packageAt = i;
      }
    }
    if (packageAt >= 0 && packageAt < row.length - 1) {
      int vertex = row[packageAt];
      System.arraycopy(row, packageAt + 1, row, packageAt, row.length - packageAt - 1);
      row[row.length - 1] = vertex;
      g.setOrder(g.order);
    }
  }

  /**
   * Keeps the columns of two clusters from crossing: the columns get one left-to-right order (by their mean relative
   * position over the layers they span) and, in each layer, the column vertices take the slots they already hold in
   * that order. Layers where one of them is part of a joined unit are left alone.
   */
  private void orderColumns(Layers g, int[][] chainV, IntList items) {
    List<int[]> cols = new ArrayList<>();
    for (int k = 0; k < items.size(); k++) {
      int[] col = chainV[items.get(k)];
      if (col != null) {
        cols.add(col);
      }
    }
    if (cols.size() < 2) {
      return;
    }
    double[] key = new double[g.size()];
    java.util.Map<Integer, Double> colKey = new java.util.HashMap<>();
    int[] colOf = new int[g.size()];
    Arrays.fill(colOf, -1);
    for (int ci = 0; ci < cols.size(); ci++) {
      double sum = 0;
      for (int v : cols.get(ci)) {
        colOf[v] = ci;
        int w = g.order[g.layer[v]].length;
        sum += w <= 1 ? 0.5 : g.pos[v] / (double) (w - 1);
      }
      colKey.put(ci, sum / cols.get(ci).length);
    }
    for (int l = 0; l < g.layerCount; l++) {
      int[] o = g.order[l];
      IntList slots = new IntList();
      IntList vs = new IntList();
      boolean joined = false;
      for (int i = 0; i < o.length; i++) {
        if (colOf[o[i]] >= 0) {
          slots.add(i);
          vs.add(o[i]);
          joined |= g.units.get(g.unit[o[i]]).size() > 1;
        }
      }
      if (vs.size() < 2 || joined) {
        continue;
      }
      Integer[] idx = new Integer[vs.size()];
      for (int i = 0; i < idx.length; i++) {
        idx[i] = vs.get(i);
      }
      Arrays.sort(idx, (a, b) -> Double.compare(colKey.get(colOf[a]), colKey.get(colOf[b])));
      for (int i = 0; i < idx.length; i++) {
        o[slots.get(i)] = idx[i];
        g.pos[idx[i]] = slots.get(i);
      }
    }
  }

  /** The vertex of item {@code i} in the layer of its member at rank offset {@code off}. */
  private static int vtx(int[][] chainV, int[] vertexOfItem, int i, int off) {
    int[] c = chainV[i];
    return c == null ? vertexOfItem[i] : c[Math.min(2 * off, c.length - 1)];
  }

  /** Keeps the least slack and the greatest padding beyond a member row of a band. */
  private static void slack(double[] minSlack, double[] maxPad, int r, double slack, double pad) {
    minSlack[r] = Math.min(minSlack[r], slack);
    maxPad[r] = Math.max(maxPad[r], pad - slack);
  }

  private boolean alone(int i) {
    return solo != null && solo[i];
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
