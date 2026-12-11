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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Our layered layout engine (decision D2; design in decision 0500).
 *
 * <p>Clusters are laid out bottom-up: each cluster level (the top level and every cluster) is a layered layout of its
 * direct members, where a child cluster is a single box of the size its own layout produced plus padding. An edge
 * belongs to the level where its two ends meet (their lowest common cluster) and constrains the members of that level
 * that contain its ends. Absolute positions are then assigned top-down, and every edge is routed through the dummy
 * points of its level, repaired around unrelated nodes, smoothed into a cubic spline and clipped to the end shapes.
 * Left-to-right layouts are computed in the top-to-bottom frame with all sizes transposed, then transposed back.
 */
public final class LayeredLayoutEngine implements LayoutEngine {

  private static final double NATURAL_NODE_MARGIN = 15;
  private static final double NATURAL_CLUSTER_MARGIN = 7;
  private static final double NATURAL_PATH_MARGIN = 5;

  @Override
  public LayoutResult layout(LayoutGraph graph, LayoutOptions options) {
    return layout(graph, options, Set.of());
  }

  /** The given class and package IDs can use the single-row attachment ordering preference. */
  public LayoutResult layout(LayoutGraph graph, LayoutOptions options, Set<String> attachmentItems) {
    LayoutOptions opts = options == null ? LayoutOptions.defaults() : options;
    if (graph == null) {
      graph = LayoutGraph.builder().build();
    }
    try {
      return new Run(graph, opts, attachmentItems).execute();
    } catch (RuntimeException | StackOverflowError e) {
      return fallback(graph, opts, e);
    }
  }

  /** A plain grid of all nodes, straight edges: used only if the layout itself failed. */
  private static LayoutResult fallback(LayoutGraph graph, LayoutOptions opts, Throwable cause) {
    Map<String, Box> nodes = new LinkedHashMap<>();
    int cols = Math.max(1, (int) Math.ceil(Math.sqrt(graph.nodes().size())));
    double x = opts.nodeMargin(0);
    double y = opts.nodeMargin(1);
    double rowH = 0;
    double maxX = 0;
    int k = 0;
    for (NodeSpec n : graph.nodes()) {
      nodes.put(n.id(), new Box(x, y, n.width(), n.height()));
      maxX = Math.max(maxX, x + n.width());
      rowH = Math.max(rowH, n.height());
      x += n.width() + 18;
      if (++k % cols == 0) {
        x = opts.nodeMargin(0);
        y += rowH + 36;
        rowH = 0;
      }
    }
    double maxY = y + rowH;
    Map<String, EdgeRoute> edges = new LinkedHashMap<>();
    for (EdgeSpec e : graph.edges()) {
      Box a = nodes.get(e.from());
      Box b = nodes.get(e.to());
      if (e.hidden() || a == null || b == null) {
        edges.put(e.id(), new EdgeRoute(e.id(), true, List.of(), null, null, null, null, null));
        continue;
      }
      Coord p = new Coord(a.centerX(), a.centerY());
      Coord q = new Coord(b.centerX(), b.centerY());
      edges.put(e.id(), new EdgeRoute(e.id(), false, Geometry.straight(List.of(p, q)), p, q, null, null, null));
    }
    List<String> issues = new ArrayList<>(graph.issues());
    String where = "";
    for (StackTraceElement st : cause.getStackTrace()) {
      if (st.getClassName().startsWith(LayeredLayoutEngine.class.getPackageName())) {
        where = " at " + st.getClassName().substring(st.getClassName().lastIndexOf('.') + 1) + ":"
            + st.getLineNumber();
        break;
      }
    }
    if (cause instanceof LevelLayout.CapReached) {
      issues.add("layout simplified: size cap reached (" + cause.getMessage() + "), nodes placed in a grid");
    } else {
      issues.add("layout failed (" + cause.getClass().getSimpleName() + where + "), nodes placed in a grid");
    }
    return new LayoutResult(Math.ceil(maxX + opts.nodeMargin(2)), Math.ceil(maxY + opts.nodeMargin(3)), nodes,
        new LinkedHashMap<>(), edges, new LinkedHashMap<>(), issues, true);
  }

  /** State of one layout call. */
  private static final class Run {
    final LayoutGraph graph;
    final LayoutOptions opts;
    final Set<String> attachmentItems;
    final boolean ltr;
    final Deadline deadline;
    final List<String> issues = new ArrayList<>();
    boolean degraded;

    final int nn;
    final int nc;
    final int root;
    /** Element sizes in the internal (top-to-bottom) frame. */
    final double[] ew;
    final double[] eh;
    /** Level holding each element: a cluster index, or {@code root}. */
    final int[] container;
    final int[] seq;
    final String[] ids;
    final double[][] pads; // per cluster: top, left, right, bottom (internal frame)
    final Map<String, Integer> index = new java.util.TreeMap<>();

    // per level results
    LevelLayout[] levels;
    int[][] levelItems;
    final double[] ox;
    final double[] oy;
    /** Per cluster: distance from its top (bottom) edge to the nearest plain node inside it (internal frame). */
    final double[] inkT;
    final double[] inkB;
    /** Element centres (absolute, internal frame). */
    final double[] cx;
    final double[] cy;

    // edge placement
    int[] edgeLevel;
    int[] edgeSlot;
    int[] edgeKindOverride;

    Run(LayoutGraph graph, LayoutOptions opts, Set<String> attachmentItems) {
      this.graph = graph;
      this.opts = opts;
      this.attachmentItems = attachmentItems;
      this.ltr = opts.direction() == Direction.LEFT_TO_RIGHT;
      this.deadline = new Deadline(opts.budget());
      issues.addAll(graph.issues());
      nn = graph.nodes().size();
      nc = graph.clusters().size();
      root = nc;
      int ne = nn + nc;
      ew = new double[ne];
      eh = new double[ne];
      container = new int[ne];
      seq = new int[ne];
      ids = new String[ne];
      pads = new double[nc][];
      for (int c = 0; c < nc; c++) {
        index.put(graph.clusters().get(c).id(), nn + c);
      }
      for (int i = 0; i < nn; i++) {
        NodeSpec n = graph.nodes().get(i);
        index.put(n.id(), i);
        ids[i] = n.id();
        ew[i] = ltr ? n.height() : n.width();
        eh[i] = ltr ? n.width() : n.height();
        container[i] = n.cluster() == null ? root : index.get(n.cluster()) - nn;
        seq[i] = graph.nodeSeq(i);
      }
      for (int c = 0; c < nc; c++) {
        ClusterSpec s = graph.clusters().get(c);
        ids[nn + c] = s.id();
        container[nn + c] = s.parent() == null ? root : index.get(s.parent()) - nn;
        seq[nn + c] = graph.clusterSeq(c);
        pads[c] = ltr
            ? new double[] {s.padLeft(), s.padTop(), s.padBottom(), s.padRight()}
            : new double[] {s.padTop(), s.padLeft(), s.padRight(), s.padBottom()};
      }
      ox = new double[nc + 1];
      oy = new double[nc + 1];
      inkT = new double[nc];
      inkB = new double[nc];
      cx = new double[ne];
      cy = new double[ne];
    }

    int levelOf(int element) {
      return container[element];
    }

    /** The levels from the element's own container outwards, ending with the root. */
    int[] path(int element) {
      IntList p = new IntList();
      int l = container[element];
      p.add(l);
      int guard = 0;
      while (l != root && guard++ <= nc) {
        l = container[nn + l];
        p.add(l);
      }
      return p.toArray();
    }

    /** True when {@code element} is inside cluster {@code c} (at any depth). */
    boolean within(int element, int c) {
      int l = container[element];
      int guard = 0;
      while (guard++ <= nc + 1) {
        if (l == c) {
          return true;
        }
        if (l == root) {
          return false;
        }
        l = container[nn + l];
      }
      return false;
    }

    /** The member of {@code level} that contains (or is) {@code element}. */
    int itemAt(int element, int level) {
      int e = element;
      int guard = 0;
      while (container[e] != level && guard++ <= nc + 1) {
        int l = container[e];
        if (l == root) {
          return -1;
        }
        e = nn + l;
      }
      return container[e] == level ? e : -1;
    }

    int lca(int a, int b) {
      int[] pa = path(a);
      int[] pb = path(b);
      for (int la : pa) {
        for (int lb : pb) {
          if (la == lb) {
            return la;
          }
        }
      }
      return root;
    }

    int[] slotOf;

    /** An edge or note of one level, turned into a {@link LevelLayout.LevelEdge} once its clusters are laid out. */
    record Pending(int eu, int ev, int iu, int iv, int minLength, Hint hint, boolean hidden, double labelW,
        double labelH, boolean note) {}

    List<List<Pending>> pending;
    LevelLayout.Params params;
    boolean[] touched;
    /** Per cluster: a node inside it (at any depth) is the end of an edge or a note. */
    boolean[] touchedInside;
    /** Per cluster: a link from outside ends at the cluster itself (it goes through an anchor node, 20.2). */
    boolean[] anchored;
    /** Each level laid out on its own (bottom-up); {@link #levels} holds the final ones. */
    LevelLayout[] natural;

    LayoutResult execute() {
      int ne = nn + nc;
      // levels, deepest clusters first
      int[] depth = new int[nc];
      for (int c = 0; c < nc; c++) {
        depth[c] = path(nn + c).length;
      }
      Integer[] orderBox = new Integer[nc];
      for (int c = 0; c < nc; c++) {
        orderBox[c] = c;
      }
      Arrays.sort(orderBox, (a, b) -> depth[a] != depth[b] ? Integer.compare(depth[b], depth[a])
          : Integer.compare(a, b));
      // members per level in declaration order
      List<IntList> members = new ArrayList<>();
      for (int l = 0; l <= nc; l++) {
        members.add(new IntList());
      }
      Integer[] bySeq = new Integer[ne];
      for (int e = 0; e < ne; e++) {
        bySeq[e] = e;
      }
      Arrays.sort(bySeq, (a, b) -> Integer.compare(seq[a], seq[b]));
      for (int e : bySeq) {
        members.get(container[e]).add(e);
      }
      levelItems = new int[nc + 1][];
      slotOf = new int[ne];
      for (int l = 0; l <= nc; l++) {
        levelItems[l] = members.get(l).toArray();
        for (int k = 0; k < levelItems[l].length; k++) {
          slotOf[levelItems[l][k]] = k;
        }
      }
      // edges and notes per level
      List<EdgeSpec> es = graph.edges();
      int m = es.size();
      edgeLevel = new int[m];
      edgeSlot = new int[m];
      edgeKindOverride = new int[m];
      touched = new boolean[ne];
      pending = new ArrayList<>();
      for (int l = 0; l <= nc; l++) {
        pending.add(new ArrayList<>());
      }
      for (int i = 0; i < m; i++) {
        EdgeSpec e = es.get(i);
        int a = index.get(e.from());
        int b = index.get(e.to());
        touched[a] = true;
        touched[b] = true;
        int l = a == b ? container[a] : lca(a, b);
        int ia = itemAt(a, l);
        int ib = itemAt(b, l);
        edgeLevel[i] = l;
        if (a != b && ia == ib) {
          edgeKindOverride[i] = 1; // one end contains the other: no constraint, drawn directly
          edgeSlot[i] = -1;
          continue;
        }
        Size lab = e.label() == null ? null : (ltr ? e.label().transpose() : e.label());
        List<Pending> le = pending.get(l);
        edgeSlot[i] = le.size();
        le.add(new Pending(a, b, ia, ib, e.minLength(), e.hint(), e.hidden(), lab == null ? 0 : lab.width(),
            lab == null ? 0 : lab.height(), false));
      }
      {
        // a link that ends at a cluster from outside goes through an anchor node: 16 wide plus the node separation to
        // the first member (graph-layout.md 20.2, C2)
        anchored = new boolean[nc];
        for (EdgeSpec e : es) {
          int a = index.get(e.from());
          int b = index.get(e.to());
          if (a >= nn && a != b && !within(b, a - nn)) {
            anchored[a - nn] = true;
          }
          if (b >= nn && a != b && !within(a, b - nn)) {
            anchored[b - nn] = true;
          }
        }
        for (int c = 0; c < nc; c++) {
          if (anchored[c]) {
            pads[c][1] += 16 + opts.nodeSep();
          }
        }
      }
      for (NoteSpec ns : graph.notes()) {
        int a = index.get(ns.note());
        int b = index.get(ns.target());
        touched[a] = true;
        touched[b] = true;
        int l = lca(a, b);
        int ia = itemAt(a, l);
        int ib = itemAt(b, l);
        if (ia == ib || ia < 0 || ib < 0) {
          continue;
        }
        // a note is a node created at its statement, ordered like a hint edge to a new node (graph-layout.md 17.3):
        // right of X is X -right-> N, left of X is N -right-> X, top and bottom are down hints of length 1. The sides
        // are the sides on the page; a left-to-right layout turns them into rank neighbours (17.6).
        Side side = ns.side();
        if (ia == a && ib >= nn && ib != b && (side == Side.LEFT || side == Side.RIGHT) && !ltr) {
          // a note outside the cluster that holds its target is drawn left of that cluster, whatever side was written
          // (graph-layout.md 17.9)
          side = Side.LEFT;
        }
        boolean before = side == Side.LEFT || side == Side.TOP;
        boolean rankAxis = ltr ? (side == Side.LEFT || side == Side.RIGHT) : (side == Side.TOP || side == Side.BOTTOM);
        // the note and the member inside a cluster share a row (rank axis: next rank) through the member's offset
        if (ltr && side == Side.TOP && opts.stateLayout()) {
          // The note belongs immediately above its target, including when the target is already in a flat chain.
          pending.get(l).add(new Pending(b, a, ib, ia, 0, Hint.LEFT, true, 0, 0, true));
        } else {
          pending.get(l).add(new Pending(before ? a : b, before ? b : a, before ? ia : ib, before ? ib : ia,
              rankAxis ? 1 : 0, rankAxis ? Hint.DOWN : Hint.RIGHT, true, 0, 0, true));
        }
      }
      touchedInside = new boolean[nc];
      for (int e = 0; e < nn; e++) {
        if (!touched[e]) {
          continue;
        }
        int l = container[e];
        int guard = 0;
        while (l != root && guard++ <= nc) {
          touchedInside[l] = true;
          l = container[nn + l];
        }
      }
      // lay out levels bottom-up
      levels = new LevelLayout[nc + 1];
      natural = new LevelLayout[nc + 1];
      params = new LevelLayout.Params();
      params.nodeSep = opts.nodeSep();
      params.rankSep = Math.max(opts.rankSep(), 8);
      params.labelled = opts.labelledRankGaps() && es.stream().anyMatch(e -> !e.hidden() && (e.label() != null || e.noteLabel()));
      params.stateLayout = opts.stateLayout();
      params.labelSide = ltr ? -1 : 1;
      params.reverseComponents = ltr;
      params.unlinkedRanked = opts.unlinkedRanked();
      params.longestPair = opts.longestPair();
      List<Integer> processing = new ArrayList<>(Arrays.asList(orderBox));
      processing.add(root);
      // the rank pre-pass (decision 1374 F1): every level's bands, and so every cluster column of the natural pass, are
      // known before any long edge takes vertices; the columns are committed first, so an optional chain cannot starve
      // a required column whatever order the levels come in, and columns that cannot all fit end the layout now
      Ranking[] preRank = new Ranking[nc + 1];
      long committed = 0;
      for (int l : processing) {
        LevelLayout pre = makeLevel(l);
        pre.rankOnly = true;
        pre.run();
        natural[l] = pre;
        preRank[l] = pre.rankResult;
        committed += pre.columnDemand;
        if (committed > params.dummyBudget[0]) {
          throw new LevelLayout.CapReached("cluster " + pre.widestColumn + " spans " + pre.widestSpan + " ranks");
        }
      }
      params.committed[0] = committed;
      for (int l : processing) {
        int[] items = levelItems[l];
        LevelLayout lv = makeLevel(l);
        lv.preRank = preRank[l];
        lv.run();
        natural[l] = lv;
        degraded |= lv.degraded;
        issues.addAll(lv.issues);
        if (l != root) {
          double[] pd = pads[l];
          ClusterSpec s = graph.clusters().get(l);
          double minW = ltr ? s.minHeight() : s.minWidth();
          double minH = ltr ? s.minWidth() : s.minHeight();
          ew[nn + l] = Math.ceil(Math.max(lv.width + pd[1] + pd[2], minW) - 1e-9);
          eh[nn + l] = Math.ceil(Math.max(lv.height + pd[0] + pd[3], minH) - 1e-9);
          // the nearest plain node to the cluster's top and bottom edges (nested clusters add their own padding)
          double top = Double.POSITIVE_INFINITY;
          double bottom = Double.POSITIVE_INFINITY;
          for (int k = 0; k < items.length; k++) {
            double it = lv.boxTop[k] + (items[k] >= nn ? inkT[items[k] - nn] : 0);
            double ib = lv.height - lv.boxBottom[k] + (items[k] >= nn ? inkB[items[k] - nn] : 0);
            top = Math.min(top, it);
            bottom = Math.min(bottom, ib);
          }
          inkT[l] = pd[0] + (Double.isInfinite(top) ? 0 : top);
          inkB[l] = (eh[nn + l] - lv.height - pd[0]) + (Double.isInfinite(bottom) ? 0 : bottom);
        }
      }
      // the final levels, top-down: the root places itself, a cluster takes the band geometry of its parent's ranks
      // (graph-layout.md 19.2, R-C1), or, when it hangs in a grid, its own bands shifted to where its box is
      for (int idx = processing.size() - 1; idx >= 0; idx--) {
        int l = processing.get(idx);
        if (l == root) {
          levels[l] = natural[l];
        } else {
          levels[l] = placeCluster(l);
        }
        LevelLayout lv = levels[l];
        int[] items = levelItems[l];
        for (int k = 0; k < items.length; k++) {
          int e = items[k];
          cx[e] = ox[l] + lv.x[k];
          cy[e] = lv.y[k];
          if (e >= nn) {
            int c = e - nn;
            ox[c] = cx[e] - ew[e] / 2 + pads[c][1];
          }
        }
        // a cluster's box, once its content is placed: nested ones come first in the bottom-up order below
      }
      for (int l : processing) {
        if (l == root) {
          continue;
        }
        LevelLayout lv = levels[l];
        double[] pd = pads[l];
        ClusterSpec s = graph.clusters().get(l);
        double minH = ltr ? s.minWidth() : s.minHeight();
        double top = lv.contentTop;
        double bottom = lv.contentBottom;
        int[] items = levelItems[l];
        for (int k = 0; k < items.length; k++) {
          if (items[k] >= nn) {
            top = Math.min(top, cy[items[k]] - eh[items[k]] / 2);
            bottom = Math.max(bottom, cy[items[k]] + eh[items[k]] / 2);
          }
        }
        double height = Math.ceil(Math.max(bottom - top + pd[0] + pd[3], minH) - 1e-9);
        eh[nn + l] = height;
        cy[nn + l] = top - pd[0] + height / 2;
      }
      placeBorderNodes();
      // routes
      Obstacles obstacles = new Obstacles(nn);
      Obstacles ink = new Obstacles(nn);
      for (int i = 0; i < nn; i++) {
        obstacles.add(i, box(i));
        ink.add(i, box(i));
      }
      // a note is drawn with a pointer to its target, and what a reader sees (and the invariant checker measures) is the
      // note with the pointer: the box of the note grown to the tip
      for (List<NoteSpec> group : List.of(graph.notes(), graph.pointers())) {
        for (NoteSpec ns : group) {
          int a = index.get(ns.note());
          ink.add(a, withPointer(box(a), box(index.get(ns.target()))));
        }
      }
      obstacles.build();
      ink.build();
      // A repaired path can fit inside the natural width already reserved for the boxes. Compare in the drawing's
      // x axis, before the common translation in finish. The path contributes 5 beyond its greatest control point.
      double boxRight = Double.NEGATIVE_INFINITY;
      for (int i = 0; i < nn + nc; i++) {
        boxRight = Math.max(boxRight, naturalBoxRight(orient(box(i)), i >= nn));
      }
      double pathRight = boxRight - NATURAL_PATH_MARGIN;
      double[] fanOffsets = flatFanOffsets(es, obstacles);
      Map<String, EdgeRoute> routes = new LinkedHashMap<>();
      double hiddenLeft = firstRankNoteExtent();
      for (int i = 0; i < m; i++) {
        // the routing polls the deadline: once it has passed, the remaining edges are straight lines between the box
        // centres, as in the grid fallback, and the result is degraded (decision 1374 F3)
        EdgeSpec edge = es.get(i);
        LevelLayout.EdgeGeom gm = edgeGeometry(i);
        boolean measureHidden = edge.hidden() && (gm != null && gm.detourOffset > 0
            || ltr && opts.stateLayout() && !graph.notes().isEmpty()
            && edge.hint() != Hint.SAME_RANK && !edge.from().equals(edge.to()));
        EdgeRoute path = deadline.expired() ? quickRoute(i)
            : route(i, obstacles, ink, pathRight, measureHidden, fanOffsets[i]);
        if (measureHidden && !path.path().isEmpty()) {
          hiddenLeft = Math.min(hiddenLeft, Geometry.xExtreme(path.path(), ltr, false));
          path = new EdgeRoute(edge.id(), true, List.of(), null, null, null, null, null);
        }
        routes.put(edge.id(), path);
      }
      if (deadline.expiredNow()) {
        degraded = true;
      }
      if (degraded) {
        issues.add("layout simplified: time budget or size cap reached");
      }
      return finish(routes, hiddenLeft);
    }

    /** The hidden attachment link can span the chain after its notes gather (width-fit.md D2). */
    private double firstRankNoteExtent() {
      double left = Double.POSITIVE_INFINITY;
      if (!ltr || !opts.stateLayout() || graph.notes().isEmpty()) {
        return left;
      }
      for (int l = 0; l <= nc; l++) {
        List<Pending> links = pending.get(l);
        for (int i = 0; i < links.size() && !deadline.expired(); i++) {
          Pending note = links.get(i);
          LevelLayout.EdgeGeom gm = levels[l].geom[i];
          if (note.note() && gm.detourOffset > 0) {
            List<Coord> path = fitDetour(l, gm, box(note.eu()), box(note.ev()));
            left = Math.min(left, Geometry.xExtreme(path, true, false));
          }
        }
      }
      return left;
    }

    private LevelLayout.EdgeGeom edgeGeometry(int edge) {
      return edgeSlot[edge] < 0 ? null : levels[edgeLevel[edge]].geom[edgeSlot[edge]];
    }

    /** Groups eligible actual endpoints in declaration order. Hidden edges still occupy a slot in the fan. */
    private double[] flatFanOffsets(List<EdgeSpec> edges, Obstacles obstacles) {
      double[] offsets = new double[edges.size()];
      Arrays.fill(offsets, Double.NaN);
      Map<Long, IntList> pairs = new LinkedHashMap<>();
      for (int i = 0; i < edges.size() && !deadline.expired(); i++) {
        LevelLayout.EdgeGeom gm = edgeGeometry(i);
        if (gm == null || gm.kind != LevelLayout.FLAT_ADJACENT) {
          continue;
        }
        EdgeSpec edge = edges.get(i);
        int a = index.get(edge.from());
        int b = index.get(edge.to());
        if (a < nn && b < nn && graph.nodes().get(a).flatFanBox() != null
            && graph.nodes().get(b).flatFanBox() != null) {
          pairs.computeIfAbsent(LevelLayout.pairKey(a, b), unused -> new IntList()).add(i);
        }
      }
      Map<Integer, Set<Integer>> flatOrder = null;
      for (IntList pair : pairs.values()) {
        if (deadline.expired()) {
          break;
        }
        if (pair.size() < 2 || hasFanLabels(edges, pair)) {
          continue;
        }
        EdgeSpec first = edges.get(pair.get(0));
        int a = index.get(first.from());
        int b = index.get(first.to());
        if (!finalRankNeighbours(a, b, obstacles)) {
          continue;
        }
        // Preserve the route when the reference puts a leaf between the endpoints of an implicit shortcut
        // (LAY-22/a and o). A chain going back round a cycle does not make the direct flat link a shortcut.
        if (hasAbsorbedRankLink(edges, pair)) {
          if (flatOrder == null) {
            flatOrder = flatOrder(edges);
          }
          if (spansFlatChain(flatOrder, a, b) || spansFlatChain(flatOrder, b, a)) {
            continue;
          }
        }
        // Internal x is drawing x in TB, drawing y in LTR. The latter takes the lower node's width.
        int reference = (cx[a] < cx[b]) != ltr ? a : b;
        double span = flatFanBox(reference).height();
        for (int i = 0; i < pair.size(); i++) {
          offsets[pair.get(i)] = span * (0.5 - i / (pair.size() - 1.0));
        }
      }
      return offsets;
    }

    private boolean hasAbsorbedRankLink(List<EdgeSpec> edges, IntList pair) {
      boolean absorbed = false;
      boolean implicitFlat = false;
      for (int i = 0; i < pair.size(); i++) {
        EdgeSpec edge = edges.get(pair.get(i));
        Hint hint = edge.hint();
        if (hint == Hint.SAME_RANK || (ltr ? hint == Hint.UP || hint == Hint.DOWN
            : hint == Hint.LEFT || hint == Hint.RIGHT)) {
          return false;
        }
        boolean flat = hint == Hint.NONE && edge.minLength() == 0;
        implicitFlat |= flat;
        absorbed |= !flat;
      }
      return implicitFlat && absorbed;
    }

    private Map<Integer, Set<Integer>> flatOrder(List<EdgeSpec> edges) {
      Map<Integer, Set<Integer>> after = new LinkedHashMap<>();
      for (int i = 0; i < edges.size() && !deadline.expired(); i++) {
        EdgeSpec edge = edges.get(i);
        LevelLayout.EdgeGeom gm = edgeGeometry(i);
        if (gm == null || gm.kind != LevelLayout.FLAT_ADJACENT && gm.kind != LevelLayout.FLAT_ARC) {
          continue;
        }
        Hint hint = edge.hint();
        boolean reverse = ltr ? hint == Hint.UP : hint == Hint.LEFT;
        if (reverse || (ltr ? hint == Hint.DOWN : hint == Hint.RIGHT)
            || hint == Hint.NONE && edge.minLength() == 0) {
          int a = index.get(reverse ? edge.to() : edge.from());
          int b = index.get(reverse ? edge.from() : edge.to());
          if (a < nn && b < nn) {
            after.computeIfAbsent(a, unused -> new HashSet<>()).add(b);
          }
        }
      }
      return after;
    }

    private boolean spansFlatChain(Map<Integer, Set<Integer>> after, int a, int b) {
      Set<Integer> successors = after.getOrDefault(a, Set.of());
      if (!successors.contains(b)) {
        return false;
      }
      for (int between : successors) {
        if (deadline.expired()) {
          return true;
        }
        if (between != a && between != b && after.getOrDefault(between, Set.of()).contains(b)) {
          return true;
        }
      }
      return false;
    }

    /** An unranked grid leaf inside a package can still occupy the space between two leaves on its parent's band. */
    private boolean finalRankNeighbours(int a, int b, Obstacles obstacles) {
      if (container[a] != container[b]) {
        return false;
      }
      LevelLayout level = levels[container[a]];
      int rank = level.rank[slotOf[a]];
      if (rank < 0 || rank != level.rank[slotOf[b]] || !FlatFan.centred(flatFanBox(a), flatFanBox(b))) {
        return false;
      }
      Box left = box(cx[a] <= cx[b] ? a : b);
      Box right = box(cx[a] <= cx[b] ? b : a);
      double top = Math.max(left.y(), right.y());
      double bottom = Math.min(left.bottom(), right.bottom());
      return right.x() >= left.right() && bottom > top
          && !obstacles.overlapsAny(new Box(left.right(), top, right.x() - left.right(), bottom - top));
    }

    private Box flatFanBox(int i) {
      Box local = graph.nodes().get(i).flatFanBox();
      if (ltr) {
        local = local.transpose();
      }
      Box node = box(i);
      return new Box(node.x() + local.x(), node.y() + local.y(),
          Math.round(local.width()), Math.round(local.height()));
    }

    private static boolean hasFanLabels(List<EdgeSpec> edges, IntList pair) {
      for (int i = 0; i < pair.size(); i++) {
        EdgeSpec edge = edges.get(pair.get(i));
        if (edge.label() != null || edge.tailLabel() != null || edge.headLabel() != null || edge.noteLabel()) {
          return true;
        }
      }
      return false;
    }

    private List<Coord> fitDetour(int level, LevelLayout.EdgeGeom gm, Box from, Box to) {
      Coord first = new Coord(gm.points[0] + ox[level], gm.points[1] + oy[level]);
      Coord last = new Coord(gm.points[2] + ox[level], gm.points[3] + oy[level]);
      return new FlatDetour(first, last, gm.detourOffset, params.nodeSep).fit(from, to);
    }

    /** The level {@code l} ready to run: its items, its edges with the rank offsets of their members, its clusters. */
    LevelLayout makeLevel(int l) {
      int[] items = levelItems[l];
      double[] w = new double[items.length];
      double[] h = new double[items.length];
      boolean[] isCl = new boolean[items.length];
      boolean[] linked = new boolean[items.length];
      String[] names = new String[items.length];
      for (int k = 0; k < items.length; k++) {
        w[k] = ew[items[k]];
        h[k] = eh[items[k]];
        isCl[k] = items[k] >= nn;
        // a cluster with a linked node inside it is on the rank grid of its level (the edge reaches it by the rank of
        // that node), not a box left in the grid of unlinked items
        linked[k] = items[k] < nn ? touched[items[k]] : touchedInside[items[k] - nn];
        names[k] = ids[items[k]];
      }
      List<LevelLayout.LevelEdge> le = new ArrayList<>();
      for (Pending pe : pending.get(l)) {
        boolean memberPair = opts.rankClassMembers() && !ltr && !pe.note() && pe.eu() < nn && pe.ev() < nn
            && (pe.eu() != pe.iu() || pe.ev() != pe.iv());
        le.add(new LevelLayout.LevelEdge(slotOf[pe.iu()], slotOf[pe.iv()], pe.minLength(), pe.hint(), pe.hidden(),
            pe.labelW(), pe.labelH(), pe.note(), memberRank(pe.eu(), pe.iu()), memberRank(pe.ev(), pe.iv()),
            attachX(pe.eu(), pe.iu()), attachX(pe.ev(), pe.iv()), memberPair ? pe.eu() : -1, memberPair ? pe.ev() : -1));
      }
      LevelLayout lv = new LevelLayout(w, h, isCl, linked, names, le, params, deadline);
      if (l == root && !ltr && opts.rankClassMembers() && !attachmentItems.isEmpty()) {
        lv.attachmentItems = new BitSet(items.length);
        for (int k = 0; k < items.length; k++) {
          if (!attachmentItems.contains(names[k])) {
            continue;
          }
          int c = items[k] - nn;
          if (c < 0 || levelItems[c].length == 1 && levelItems[c][0] < nn && natural[c].bandCount == 1
              && attachmentItems.contains(ids[levelItems[c][0]])) {
            lv.attachmentItems.set(k);
          }
        }
      }
      lv.depthFirstOrder = l == root && opts.stateTopLevel();
      lv.solo = new boolean[items.length];
      for (int k = 0; k < items.length; k++) {
        if (items[k] < nn) {
          NodeSpec node = graph.nodes().get(items[k]);
          lv.solo[k] = node.solo();
          if (node.shape() == NodeShape.JUNCTION_BAR) {
            if (lv.junction == null) {
              lv.junction = new boolean[items.length];
            }
            lv.junction[k] = true;
          }
          if (node.shape() == NodeShape.COMPOSITE_STATE) {
            if (lv.compositeState == null) {
              lv.compositeState = new boolean[items.length];
            }
            lv.compositeState[k] = true;
          }
        }
      }
      lv.child = new LevelLayout[items.length];
      lv.inkTop = new double[items.length];
      lv.inkBottom = new double[items.length];
      lv.anchored = new boolean[items.length];
      for (int k = 0; k < items.length; k++) {
        if (items[k] >= nn) {
          lv.anchored[k] = anchored[items[k] - nn];
          lv.child[k] = natural[items[k] - nn];
          lv.inkTop[k] = inkT[items[k] - nn];
          lv.inkBottom[k] = inkB[items[k] - nn];
        }
      }
      return lv;
    }

    /**
     * Where an edge that ends at element {@code e} meets its item {@code item} on the cross axis, measured from the
     * item's centre: 0 for a plain node, the member's centre for a member of a cluster item, and the anchor node's
     * centre for the cluster element itself (graph-layout.md 20.2: the anchor sits 16 from the box edge, 16 wide).
     */
    double attachX(int e, int item) {
      if (item < nn) {
        return 0;
      }
      if (e == item) {
        int c = e - nn;
        return pads[c][1] - params.nodeSep - 8 - ew[e] / 2;
      }
      return centreRel(e, item);
    }

    /** The centre of element {@code e} relative to the centre of the cluster item {@code item} that holds it. */
    double centreRel(int e, int item) {
      if (e == item) {
        return 0;
      }
      int c = container[e];
      double local = pads[c][1] + natural[c].x[slotOf[e]] - ew[nn + c] / 2;
      return nn + c == item ? local : centreRel(nn + c, item) + local;
    }

    /** {@link #offsetRank}, kept inside the span of the item (a cluster that has no ranks of its own is one band). */
    int memberRank(int e, int item) {
      if (e == item || item < nn) {
        return 0;
      }
      return Math.max(0, Math.min(offsetRank(e, item), natural[item - nn].bandCount - 1));
    }

    /** The rank offset of element {@code e} inside its item {@code item} of the level above it (0 when it is the item). */
    int offsetRank(int e, int item) {
      if (e == item) {
        return 0;
      }
      int c = container[e];
      int r = Math.max(0, natural[c].rank[slotOf[e]]);
      return nn + c == item ? r : r + offsetRank(nn + c, item);
    }

    /** Lays out cluster {@code c} again with the vertical geometry of the parent level's ranks (or its place in a grid). */
    LevelLayout placeCluster(int c) {
      LevelLayout nat = natural[c];
      LevelLayout parent = levels[container[nn + c]];
      int sl = slotOf[nn + c];
      LevelLayout.Imposed im = new LevelLayout.Imposed();
      int r0 = parent.rank[sl];
      int bands = nat.bandCount;
      if (r0 >= 0 && bands > 0 && r0 + bands <= parent.bandCount) {
        im.top = Arrays.copyOfRange(parent.fTop, r0, r0 + bands);
        im.h = Arrays.copyOfRange(parent.fH, r0, r0 + bands);
        im.above = Arrays.copyOfRange(parent.fAbove, r0, r0 + bands);
        im.below = Arrays.copyOfRange(parent.fBelow, r0, r0 + bands);
        im.topExtra = Arrays.copyOfRange(parent.fTopExtra, r0, r0 + bands);
        im.base = im.top[0] - im.topExtra[0];
      } else {
        // a box in a grid: the cluster's own bands, shifted to where its box is
        double dy = parent.boxTop[sl] + pads[c][0];
        im.top = new double[bands];
        im.h = nat.fH;
        im.above = nat.fAbove;
        im.below = nat.fBelow;
        im.topExtra = nat.fTopExtra;
        for (int k = 0; k < bands; k++) {
          im.top[k] = nat.fTop[k] + dy;
        }
        im.base = dy;
      }
      LevelLayout lv = makeLevel(c);
      lv.imposed = im;
      // the second run gets the vertex budget of the first, and gives back what it takes: it builds the same chains
      // (decision 1367), instead of degrading edges the natural run laid out
      int saved = params.dummyBudget[0];
      long savedCommitted = params.committed[0];
      params.dummyBudget[0] = nat.budgetAtStart;
      params.committed[0] = nat.committedAtStart;
      lv.preRank = nat.rankResult;
      try {
        lv.run();
      } finally {
        params.dummyBudget[0] = saved;
        params.committed[0] = savedCommitted;
      }
      issues.addAll(lv.issues.stream().filter(x -> !issues.contains(x)).toList());
      return lv;
    }

    /** Move border nodes in the drawing frame, after sizing clusters and before clipping edges. */
    private void placeBorderNodes() {
      record Border(int cluster, Side side) {}
      Map<Border, List<Integer>> rows = new LinkedHashMap<>();
      for (int i = 0; i < nn; i++) {
        Side side = graph.nodes().get(i).border();
        if (side == null || container[i] == root) {
          continue;
        }
        rows.computeIfAbsent(new Border(container[i], side), k -> new ArrayList<>()).add(i);
      }
      for (var entry : rows.entrySet()) {
        Border border = entry.getKey();
        Box parent = orient(box(nn + border.cluster()));
        List<Integer> row = entry.getValue();
        boolean horizontal = border.side() == Side.TOP || border.side() == Side.BOTTOM;
        boolean crossAxis = horizontal != ltr;
        double[] along = crossAxis ? cx : cy;
        double[] sizes = crossAxis ? ew : eh;
        if (row.size() > 1) {
          row.sort(Comparator.<Integer>comparingDouble(i -> along[i]).thenComparingInt(i -> ltr ? i : -i));
          double end = Double.NEGATIVE_INFINITY;
          boolean overlaps = false;
          double span = 0;
          for (int i : row) {
            overlaps |= along[i] - sizes[i] / 2 < end - 1e-9;
            end = along[i] + sizes[i] / 2;
            span += sizes[i];
          }
          if (overlaps) {
            // Different ranks can share a cross-axis position. Centre the row on the border in its layout order.
            double next = (horizontal ? parent.centerX() : parent.centerY()) - span / 2;
            for (int i : row) {
              along[i] = next + sizes[i] / 2;
              next += sizes[i];
            }
          }
        }
        double edge = switch (border.side()) {
          case LEFT -> parent.x();
          case RIGHT -> parent.right();
          case TOP -> parent.y();
          case BOTTOM -> parent.bottom();
        };
        double[] across = crossAxis ? cy : cx;
        for (int i : row) {
          across[i] = edge;
        }
      }
    }

    Box box(int e) {
      return new Box(cx[e] - ew[e] / 2, cy[e] - eh[e] / 2, ew[e], eh[e]);
    }

    NodeShape shape(int e) {
      return e < nn ? graph.nodes().get(e).shape() : NodeShape.RECTANGLE;
    }

    /** An edge routed after the deadline: a straight line between the centres of its ends (hidden stays hidden). */
    EdgeRoute quickRoute(int i) {
      degraded = true;
      EdgeSpec spec = graph.edges().get(i);
      if (spec.hidden()) {
        return new EdgeRoute(spec.id(), true, List.of(), null, null, null, null, null);
      }
      Box ba = box(index.get(spec.from()));
      Box bb = box(index.get(spec.to()));
      Coord p = new Coord(ba.centerX(), ba.centerY());
      Coord q = new Coord(bb.centerX(), bb.centerY());
      return new EdgeRoute(spec.id(), false, Geometry.straight(List.of(p, q)), p, q, null, null, null);
    }

    EdgeRoute route(int i, Obstacles obstacles, Obstacles ink, double right, boolean measureHidden, double fanOffset) {
      EdgeSpec spec = graph.edges().get(i);
      if (spec.hidden() && !measureHidden) {
        return new EdgeRoute(spec.id(), true, List.of(), null, null, null, null, null);
      }
      int a = index.get(spec.from());
      int b = index.get(spec.to());
      int l = edgeLevel[i];
      LevelLayout.EdgeGeom gm = edgeGeometry(i);
      Box ba = box(a);
      Box bb = box(b);
      if (!spec.hidden() && !Double.isNaN(fanOffset)) {
        EdgeRoute fan = FlatFan.route(spec, flatFanBox(a), flatFanBox(b), ltr, fanOffset);
        if (fan != null && !ink.hitsSampled(fan.sampled(12), a, b)) {
          return fan;
        }
      }
      Size lab = spec.label() == null ? null : (ltr ? spec.label().transpose() : spec.label());
      int side = ltr ? -1 : 1;
      PortApproach startPort = spec.hidden() || a == b || edgeKindOverride[i] == 1 ? null : portApproach(a, b);
      PortApproach endPort = spec.hidden() || a == b || edgeKindOverride[i] == 1 ? null : portApproach(b, a);
      if (gm != null && gm.kind == LevelLayout.SELF) {
        return selfLoop(spec, ba, gm.loopIndex, lab, side);
      }
      if (gm != null && gm.detourOffset > 0) {
        List<Coord> path = fitDetour(l, gm, ba, bb);
        if (measureHidden) {
          return new EdgeRoute(spec.id(), true, path, null, null, null, null, null);
        }
        if (Geometry.trimStart(path, p -> inShape(p, ba, shape(a)))
            && Geometry.trimEnd(path, p -> inShape(p, bb, shape(b)))
            && !ink.hitsSampled(Geometry.sample(path, 12), a, b)) {
          List<Coord> clipped = List.copyOf(path);
          Coord tail = clipped.get(0);
          Coord head = clipped.get(clipped.size() - 1);
          if ((spec.tailInset() == 0 || Geometry.trimStart(path, p -> distance(p, tail) <= spec.tailInset()))
              && (spec.headInset() == 0 || Geometry.trimEnd(path, p -> distance(p, head) <= spec.headInset()))) {
            return finishPortRoute(spec, gm, lab, clipped, path, ink, side, l, a, b, startPort, endPort);
          }
        }
      }
      List<Coord> pts = new ArrayList<>();
      pts.add(new Coord(ba.centerX(), ba.centerY()));
      if (gm != null) {
        for (int k = 0; k + 1 < gm.points.length; k += 2) {
          pts.add(new Coord(gm.points[k] + ox[l], gm.points[k + 1] + oy[l]));
        }
      }
      Coord end = new Coord(bb.centerX(), bb.centerY());
      boolean startOnBox = true;
      boolean endOnBox = true;
      if (edgeKindOverride[i] == 1) {
        // one end is a cluster that contains the other: the edge ends on the cluster's nearest side
        boolean aInner = isInside(a, b);
        Coord borderPt = aInner ? nearestSide(bb, ba) : nearestSide(ba, bb);
        if (aInner) {
          end = borderPt;
          endOnBox = false;
        } else {
          pts.set(0, borderPt);
          startOnBox = false;
        }
      }
      pts.add(end);
      clipEnds(pts, ba, bb, shape(a), shape(b), startOnBox, endOnBox);
      int originalPointCount = pts.size();
      repair(pts, obstacles, a, b);
      boolean detoured = pts.size() > originalPointCount;
      clipEnds(pts, ba, bb, shape(a), shape(b), startOnBox, endOnBox);
      boolean canReroute = startOnBox && endOnBox && !deadline.expired();
      boolean crosses = canReroute && crossesAny(pts, ink, a, b);
      List<Coord> path = crosses ? null : drawRoute(pts, spec, ink, a, b);
      if (canReroute && (crosses || (detoured && exceedsRight(path, right)))) {
        // If a detour still crosses ink, or grows the body's width, look for a shorter route around nearby boxes.
        List<Coord> alternate = visibilityRoute(ba, bb, ink, a, b, centre(ba), centre(bb), List.of());
        if (alternate != null) {
          clipEnds(alternate, ba, bb, shape(a), shape(b), true, true);
          List<Coord> candidate = drawRoute(alternate, spec, ink, a, b);
          if (crosses || !exceedsRight(candidate, right)) {
            pts = alternate;
            path = candidate;
          }
        }
      }
      if (path == null) {
        path = drawRoute(pts, spec, ink, a, b);
      }
      if (measureHidden) {
        return new EdgeRoute(spec.id(), true, path, null, null, null, null, null);
      }
      return finishPortRoute(spec, gm, lab, pts, path, ink, side, l, a, b, startPort, endPort);
    }

    /** The permitted side of a port, expressed in the engine's coordinate frame. */
    private record PortApproach(Box parent, boolean inward, Coord normal) {
      Coord waypoint(Coord centre) {
        return new Coord(centre.x() + normal.x() * 12, centre.y() + normal.y() * 12);
      }

      boolean meetsPort(Coord end, Coord centre) {
        return (end.x() - centre.x()) * normal.x() + (end.y() - centre.y()) * normal.y() > 0.01;
      }

      boolean clear(Coord p, Coord q) {
        return inward ? parent.containsPoint(p.x(), p.y()) && parent.containsPoint(q.x(), q.y())
            : !Geometry.segmentHits(p.x(), p.y(), q.x(), q.y(), parent);
      }
    }

    private PortApproach portApproach(int e, int other) {
      Side border = e < nn ? graph.nodes().get(e).border() : null;
      if (border == null || container[e] == root) {
        return null;
      }
      int parent = nn + container[e];
      // The link between siblings on a common border travels outside the container.
      boolean sibling = other < nn && container[e] == container[other]
          && graph.nodes().get(other).border() == border;
      boolean inward = !sibling && isInside(other, parent);
      int sign = inward ? -1 : 1;
      Coord normal = switch (border) {
        case LEFT -> new Coord(-sign, 0);
        case RIGHT -> new Coord(sign, 0);
        case TOP -> new Coord(0, -sign);
        case BOTTOM -> new Coord(0, sign);
      };
      return new PortApproach(box(parent), inward, orient(normal));
    }

    private EdgeRoute finishPortRoute(EdgeSpec spec, LevelLayout.EdgeGeom gm, Size lab, List<Coord> pts,
        List<Coord> path, Obstacles ink, int side, int level, int a, int b,
        PortApproach startPort, PortApproach endPort) {
      if (startPort != null || endPort != null) {
        Box ba = box(a);
        Box bb = box(b);
        Coord start = centre(ba);
        Coord end = centre(bb);
        List<PortApproach> bounds = new ArrayList<>(2);
        if (startPort != null) {
          bounds.add(startPort);
        }
        if (endPort != null) {
          bounds.add(endPort);
        }
        if (!clearPortRoute(pts, path, a, b, startPort, endPort, bounds) && !deadline.expired()) {
          List<Coord> alternate = visibilityRoute(ba, bb, ink, a, b,
              startPort == null ? start : startPort.waypoint(start),
              endPort == null ? end : endPort.waypoint(end), bounds);
          if (alternate != null) {
            if (startPort != null) {
              alternate.add(0, start);
            }
            if (endPort != null) {
              alternate.add(end);
            }
            clipEnds(alternate, ba, bb, shape(a), shape(b), true, true);
            List<Coord> candidate = Geometry.straight(insetPath(alternate, spec));
            if (clearPortRoute(alternate, candidate, a, b, startPort, endPort, bounds)
                && !crossesAny(alternate, ink, a, b)) {
              return finishRoute(spec, null, lab, alternate, candidate, ink, side, level);
            }
          }
        }
      }
      return finishRoute(spec, gm, lab, pts, path, ink, side, level);
    }

    private static Coord centre(Box b) {
      return new Coord(b.centerX(), b.centerY());
    }

    private boolean clearPortRoute(List<Coord> pts, List<Coord> path, int a, int b, PortApproach startPort,
        PortApproach endPort, List<PortApproach> bounds) {
      Box ba = box(a);
      Box bb = box(b);
      if (startPort != null && !startPort.meetsPort(pts.get(0), centre(ba))
          || endPort != null && !endPort.meetsPort(pts.get(pts.size() - 1), centre(bb))) {
        return false;
      }
      // Repaired splines must also stay clear of their own endpoint shapes after clipping.
      Box startInk = endpointInk(ba, shape(a));
      Box endInk = endpointInk(bb, shape(b));
      double[] sample = Geometry.sample(path, 12);
      for (int i = 0; i + 3 < sample.length; i += 2) {
        Coord p = new Coord(sample[i], sample[i + 1]);
        Coord q = new Coord(sample[i + 2], sample[i + 3]);
        if (!clearBounds(bounds, p, q) || hitsEndpoint(p, q, startInk, shape(a))
            || hitsEndpoint(p, q, endInk, shape(b))) {
          return false;
        }
      }
      return true;
    }

    private static Box endpointInk(Box b, NodeShape shape) {
      if (shape == NodeShape.PORT) {
        double w = Math.min(b.width(), 12);
        double h = Math.min(b.height(), 12);
        b = new Box(b.centerX() - w / 2, b.centerY() - h / 2, w, h);
      }
      return b.inflate(-0.01);
    }

    private boolean hitsEndpoint(Coord p, Coord q, Box b, NodeShape shape) {
      if (shape == NodeShape.ELLIPSE) {
        return inShape(p, b, shape) || inShape(q, b, shape);
      }
      return Geometry.segmentHits(p.x(), p.y(), q.x(), q.y(), b);
    }

    private static boolean clearBounds(List<PortApproach> bounds, Coord p, Coord q) {
      for (PortApproach bound : bounds) {
        if (!bound.clear(p, q)) {
          return false;
        }
      }
      return true;
    }

    private boolean inShape(Coord point, Box box, NodeShape shape) {
      Coord centre = new Coord(box.centerX(), box.centerY());
      Coord border = Geometry.clip(box, shape, point.x(), point.y());
      return distance(point, centre) <= distance(border, centre);
    }

    private double distance(Coord a, Coord b) {
      return Math.hypot(a.x() - b.x(), a.y() - b.y());
    }

    private EdgeRoute finishRoute(EdgeSpec spec, LevelLayout.EdgeGeom gm, Size lab, List<Coord> pts, List<Coord> path,
        Obstacles ink, int side, int level) {
      Coord tailPt = pts.get(0);
      Coord headPt = pts.get(pts.size() - 1);
      Box label = null;
      if (lab != null && lab.width() > 0 && lab.height() > 0) {
        if (gm != null && gm.label != null) {
          label = gm.label.translate(ox[level], oy[level]);
        } else {
          label = midLabel(pts, lab, side);
        }
        label = avoidNodes(label, ink, pts, side);
      }
      Box tl = endLabel(spec.tailLabel(), pts.get(0), pts.get(1), -side);
      Box hl = endLabel(spec.headLabel(), pts.get(pts.size() - 1), pts.get(pts.size() - 2), -side);
      tl = avoidNodesEnd(tl, ink, spec.tailLabel(), pts.get(0), pts.get(1), side);
      hl = avoidNodesEnd(hl, ink, spec.headLabel(), pts.get(pts.size() - 1), pts.get(pts.size() - 2), side);
      return new EdgeRoute(spec.id(), false, path, tailPt, headPt, label, tl, hl);
    }

    private boolean exceedsRight(List<Coord> path, double right) {
      return path.stream().anyMatch(p -> (ltr ? p.y() : p.x()) > right);
    }

    private List<Coord> drawRoute(List<Coord> pts, EdgeSpec spec, Obstacles ink, int a, int b) {
      List<Coord> drawn = insetPath(pts, spec);
      List<Coord> path = Geometry.smooth(drawn);
      if (ink.hitsSampled(Geometry.sample(path, 8), a, b)) {
        path = Geometry.straight(drawn);
      }
      return path;
    }

    private List<Coord> insetPath(List<Coord> pts, EdgeSpec spec) {
      List<Coord> drawn = new ArrayList<>(pts);
      drawn.set(0, Geometry.towards(pts.get(0), pts.get(1), spec.tailInset()));
      drawn.set(drawn.size() - 1, Geometry.towards(pts.get(pts.size() - 1), pts.get(pts.size() - 2),
          spec.headInset()));
      return drawn;
    }

    /** True when element {@code e} lies (at any depth) inside cluster element {@code c}. */
    boolean isInside(int e, int c) {
      if (c < nn) {
        return false;
      }
      int l = container[e];
      int guard = 0;
      while (l != root && guard++ <= nc) {
        if (nn + l == c) {
          return true;
        }
        l = container[nn + l];
      }
      return false;
    }

    Coord nearestSide(Box outer, Box inner) {
      double icx = inner.centerX();
      double icy = inner.centerY();
      double dl = icx - outer.x();
      double dr = outer.right() - icx;
      double dt = icy - outer.y();
      double db = outer.bottom() - icy;
      double min = Math.min(Math.min(dl, dr), Math.min(dt, db));
      if (min == db) {
        return new Coord(icx, outer.bottom());
      }
      if (min == dr) {
        return new Coord(outer.right(), icy);
      }
      if (min == dl) {
        return new Coord(outer.x(), icy);
      }
      return new Coord(icx, outer.y());
    }

    void clipEnds(List<Coord> pts, Box ba, Box bb, NodeShape sa, NodeShape sb, boolean start, boolean end) {
      int n = pts.size();
      if (start) {
        Coord next = pts.get(1);
        pts.set(0, Geometry.clip(ba, sa, next.x(), next.y()));
      }
      if (end) {
        Coord prev = pts.get(n - 2);
        pts.set(n - 1, Geometry.clip(bb, sb, prev.x(), prev.y()));
      }
    }

    /**
     * The box of a note grown to the tip of its pointer (graph/NoteShape: the tip is 0.2 inside the target's border, on
     * the side the target lies on, the sides of the page tested right, left, below, above; the layout is transposed for
     * a left-to-right diagram, so the axes swap).
     */
    Box withPointer(Box n, Box t) {
      double x0 = n.x();
      double y0 = n.y();
      double x1 = n.right();
      double y1 = n.bottom();
      boolean xFirst = !ltr;
      for (int k = 0; k < 2; k++) {
        boolean horizontal = (k == 0) == xFirst;
        if (horizontal) {
          if (t.x() >= n.right() - 1) {
            x1 = t.x() + 0.2;
            return new Box(x0, y0, x1 - x0, y1 - y0);
          } else if (t.right() <= n.x() + 1) {
            x0 = t.right() - 0.2;
            return new Box(x0, y0, x1 - x0, y1 - y0);
          }
        } else {
          if (t.y() >= n.bottom() - 1) {
            y1 = t.y() + 0.2;
            return new Box(x0, y0, x1 - x0, y1 - y0);
          } else if (t.bottom() <= n.y() + 1) {
            y0 = t.bottom() - 0.2;
            return new Box(x0, y0, x1 - x0, y1 - y0);
          }
        }
      }
      return n;
    }

    boolean crossesAny(List<Coord> pts, Obstacles ob, int a, int b) {
      for (int s = 0; s + 1 < pts.size(); s++) {
        if (ob.firstHit(pts.get(s).x(), pts.get(s).y(), pts.get(s + 1).x(), pts.get(s + 1).y(), a, b) >= 0) {
          return true;
        }
      }
      return false;
    }

    /**
     * The shortest polyline between the given points that keeps clear of nearby nodes and any port borders.
     * The corners of obstacle boxes grown by 5 are the only turning points.
     */
    List<Coord> visibilityRoute(Box ba, Box bb, Obstacles ob, int a, int b, Coord start, Coord end,
        List<PortApproach> bounds) {
      double rx0 = Math.min(ba.x(), bb.x());
      double ry0 = Math.min(ba.y(), bb.y());
      Box region = new Box(rx0, ry0, Math.max(ba.right(), bb.right()) - rx0, Math.max(ba.bottom(), bb.bottom()) - ry0)
          .inflate(60);
      List<Integer> near = new ArrayList<>();
      for (int i = 0; i < nn; i++) {
        Box o = ob.box(i);
        if (i != a && i != b && o != null && o.overlaps(region, 0)) {
          near.add(i);
        }
      }
      if (near.size() > 48) {
        return null;
      }
      List<Coord> v = new ArrayList<>();
      v.add(start);
      v.add(end);
      List<Box> boxes = new ArrayList<>();
      for (int i : near) {
        boxes.add(ob.box(i));
      }
      for (PortApproach bound : bounds) {
        if (!bound.inward() && !boxes.contains(bound.parent())) {
          boxes.add(bound.parent());
        }
      }
      for (Box obstacle : boxes) {
        Box o = obstacle.inflate(5);
        double[][] c = {{o.x(), o.y()}, {o.right(), o.y()}, {o.right(), o.bottom()}, {o.x(), o.bottom()}};
        for (double[] k : c) {
          boolean inside = false;
          for (int j : near) {
            if (ob.box(j).inflate(1).containsPoint(k[0], k[1])) {
              inside = true;
              break;
            }
          }
          if (!inside) {
            v.add(new Coord(k[0], k[1]));
          }
        }
      }
      int n = v.size();
      double[] dist = new double[n];
      int[] prev = new int[n];
      boolean[] done = new boolean[n];
      java.util.Arrays.fill(dist, Double.POSITIVE_INFINITY);
      java.util.Arrays.fill(prev, -1);
      dist[0] = 0;
      for (int it = 0; it < n; it++) {
        if (!bounds.isEmpty() && deadline.expired()) {
          return null;
        }
        int u = -1;
        for (int k = 0; k < n; k++) {
          if (!done[k] && (u < 0 || dist[k] < dist[u])) {
            u = k;
          }
        }
        if (u < 0 || dist[u] == Double.POSITIVE_INFINITY || u == 1) {
          break;
        }
        done[u] = true;
        for (int k = 0; k < n; k++) {
          if (done[k]) {
            continue;
          }
          double d = dist[u] + dist(v.get(u), v.get(k));
          if (d < dist[k] && clearBounds(bounds, v.get(u), v.get(k))
              && ob.firstHit(v.get(u).x(), v.get(u).y(), v.get(k).x(), v.get(k).y(), a, b) < 0) {
            dist[k] = d;
            prev[k] = u;
          }
        }
      }
      if (prev[1] < 0) {
        return null;
      }
      java.util.LinkedList<Coord> out = new java.util.LinkedList<>();
      for (int k = 1; k >= 0; k = prev[k]) {
        out.addFirst(v.get(k));
        if (k == 0) {
          break;
        }
      }
      return new ArrayList<>(out);
    }

    /** Inserts detour points where a segment crosses a node that is not one of the edge's ends. */
    void repair(List<Coord> pts, Obstacles obstacles, int a, int b) {
      int budget = 48;
      while (budget-- > 0 && !deadline.expired()) {
        boolean changed = false;
        for (int s = 0; s + 1 < pts.size() && !changed; s++) {
          Coord p = pts.get(s);
          Coord q = pts.get(s + 1);
          int hit = obstacles.firstHit(p.x(), p.y(), q.x(), q.y(), a, b);
          if (hit < 0) {
            continue;
          }
          Box o = box(hit).inflate(6);
          if (box(hit).containsPoint(p.x(), p.y()) || box(hit).containsPoint(q.x(), q.y())) {
            continue;
          }
          Coord[] detour;
          if (Math.abs(q.y() - p.y()) >= Math.abs(q.x() - p.x())) {
            double t = Math.abs(q.y() - p.y()) < 1e-9 ? 0.5 : (o.centerY() - p.y()) / (q.y() - p.y());
            double xAt = p.x() + t * (q.x() - p.x());
            double sx = xAt <= o.centerX() ? o.x() : o.right();
            boolean down = q.y() >= p.y();
            detour = new Coord[] {new Coord(sx, down ? o.y() : o.bottom()), new Coord(sx, down ? o.bottom() : o.y())};
          } else {
            double t = Math.abs(q.x() - p.x()) < 1e-9 ? 0.5 : (o.centerX() - p.x()) / (q.x() - p.x());
            double yAt = p.y() + t * (q.y() - p.y());
            double sy = yAt <= o.centerY() ? o.y() : o.bottom();
            boolean right = q.x() >= p.x();
            detour = new Coord[] {new Coord(right ? o.x() : o.right(), sy), new Coord(right ? o.right() : o.x(), sy)};
          }
          pts.add(s + 1, detour[1]);
          pts.add(s + 1, detour[0]);
          changed = true;
        }
        if (!changed) {
          return;
        }
      }
    }

    EdgeRoute selfLoop(EdgeSpec spec, Box b, int k, Size lab, int side) {
      double d = 18.3 + 8 * k;
      double dy = Math.max(1, Math.min(9 + 4 * k, b.height() / 2 - 1));
      double ex = side > 0 ? b.right() : b.x();
      double c = side * d * 4 / 3;
      Coord p0 = new Coord(ex, b.centerY() - dy);
      Coord p3 = new Coord(ex, b.centerY() + dy);
      Coord s0 = new Coord(ex + side * Math.min(spec.tailInset(), d / 2), p0.y());
      Coord s3 = new Coord(ex + side * Math.min(spec.headInset(), d / 2), p3.y());
      List<Coord> path = List.of(s0, new Coord(ex + c, p0.y()), new Coord(ex + c, p3.y()), s3);
      Box label = null;
      if (lab != null && lab.width() > 0 && lab.height() > 0) {
        double lx = side > 0 ? ex + d + 2 : ex - d - 2 - lab.width();
        label = new Box(lx, b.centerY() - lab.height() / 2, lab.width(), lab.height());
      }
      Box tl = endLabel(spec.tailLabel(), p0, new Coord(ex + side * 5, p0.y()), -1);
      Box hl = endLabel(spec.headLabel(), p3, new Coord(ex + side * 5, p3.y()), 1);
      return new EdgeRoute(spec.id(), false, path, p0, p3, label, tl, hl);
    }

    /** A label at the middle of the polyline, on the given side. */
    Box midLabel(List<Coord> pts, Size lab, int side) {
      return labelAt(pts, lab, side, 0.5);
    }

    /** A label at the fraction {@code frac} of the way along the polyline, on the given side. */
    Box labelAt(List<Coord> pts, Size lab, int side, double frac) {
      double total = 0;
      for (int k = 0; k + 1 < pts.size(); k++) {
        total += dist(pts.get(k), pts.get(k + 1));
      }
      double half = total * frac;
      Coord mid = pts.get(0);
      for (int k = 0; k + 1 < pts.size(); k++) {
        double d = dist(pts.get(k), pts.get(k + 1));
        if (half <= d || k + 2 == pts.size()) {
          double t = d < 1e-9 ? 0 : Math.min(1, half / d);
          Coord p = pts.get(k);
          Coord q = pts.get(k + 1);
          mid = new Coord(p.x() + t * (q.x() - p.x()), p.y() + t * (q.y() - p.y()));
          break;
        }
        half -= d;
      }
      double lx = side > 0 ? mid.x() + 2 : mid.x() - 2 - lab.width();
      return new Box(lx, mid.y() - lab.height() / 2, lab.width(), lab.height());
    }

    static double dist(Coord a, Coord b) {
      return Math.hypot(b.x() - a.x(), b.y() - a.y());
    }

    /**
     * An end label beside the end point {@code p} of a segment going to {@code q}: 2 units off the outline along the
     * segment and 2 units off the segment on {@code side} (-1 left of a vertical edge / above a horizontal one).
     */
    Box endLabel(Size s, Coord p, Coord q, int side) {
      if (s == null || s.width() <= 0 || s.height() <= 0) {
        return null;
      }
      Size z = ltr ? s.transpose() : s;
      double dx = q.x() - p.x();
      double dy = q.y() - p.y();
      double bx;
      double by;
      if (Math.abs(dy) >= Math.abs(dx)) {
        bx = side < 0 ? p.x() - 2 - z.width() : p.x() + 2;
        by = dy >= 0 ? p.y() + 2 : p.y() - 2 - z.height();
      } else {
        by = side < 0 ? p.y() - 2 - z.height() : p.y() + 2;
        bx = dx >= 0 ? p.x() + 2 : p.x() - 2 - z.width();
      }
      return new Box(bx, by, z.width(), z.height());
    }

    /** A label keeps this far from every node: the drawn text is a little wider and lower than the layout box. */
    static final double LABEL_CLEAR = 4;

    Box avoidNodes(Box label, Obstacles obstacles, List<Coord> pts, int side) {
      if (!obstacles.overlapsAny(label.inflate(LABEL_CLEAR))) {
        return label;
      }
      // mirror to the other side of the edge's reference point, then slide along the rank axis
      double refX = side > 0 ? label.x() - 2 : label.right() + 2;
      Box[] tries = {
        new Box(side > 0 ? refX - 2 - label.width() : refX + 2, label.y(), label.width(), label.height()),
        label.translate(0, -label.height()),
        label.translate(0, label.height()),
      };
      for (Box t : tries) {
        if (!obstacles.overlapsAny(t.inflate(LABEL_CLEAR))) {
          return t;
        }
      }
      // slide along the edge, on either side of it: the first place that touches no node (skipped once the budget is spent)
      if (deadline.expired()) {
        return label;
      }
      Size lab = new Size(label.width(), label.height());
      for (double f : new double[] {0.4, 0.6, 0.3, 0.7, 0.2, 0.8, 0.1, 0.9}) {
        for (int sd : new int[] {side, -side}) {
          Box t = labelAt(pts, lab, sd, f);
          if (!obstacles.overlapsAny(t.inflate(LABEL_CLEAR))) {
            return t;
          }
        }
      }
      return label;
    }

    Box avoidNodesEnd(Box label, Obstacles obstacles, Size s, Coord p, Coord q, int side) {
      if (label == null || !obstacles.overlapsAny(label.inflate(LABEL_CLEAR))) {
        return label;
      }
      // the other side of the edge, then further along it from the end, on either side (not once the budget is spent)
      for (double shift : new double[] {0, 8, 16, 24, 32}) {
        double len = dist(p, q);
        Coord pp = len < 1e-9 || shift == 0 ? p
            : new Coord(p.x() + (q.x() - p.x()) * Math.min(shift, len / 2) / len,
                p.y() + (q.y() - p.y()) * Math.min(shift, len / 2) / len);
        if (shift > 0 && deadline.expired()) {
          break;
        }
        for (int sd : new int[] {side, -side}) {
          Box other = endLabel(s, pp, q, sd);
          if (other != null && !obstacles.overlapsAny(other.inflate(LABEL_CLEAR))) {
            return other;
          }
        }
      }
      return label;
    }

    private static double naturalBoxRight(Box box, boolean cluster) {
      return cluster ? box.right() + NATURAL_CLUSTER_MARGIN : box.x() + Math.rint(box.width()) + NATURAL_NODE_MARGIN;
    }

    /** Transposes back for left-to-right, applies margins and builds the result. */
    LayoutResult finish(Map<String, EdgeRoute> routes, double hiddenLeft) {
      Map<String, Box> nodes = new LinkedHashMap<>();
      Map<String, Box> clusters = new LinkedHashMap<>();
      for (int i = 0; i < nn; i++) {
        nodes.put(ids[i], orient(box(i)));
      }
      for (int c = 0; c < nc; c++) {
        clusters.put(ids[nn + c], orient(box(nn + c)));
      }
      Map<String, EdgeRoute> edges = new LinkedHashMap<>();
      for (Map.Entry<String, EdgeRoute> en : routes.entrySet()) {
        edges.put(en.getKey(), orient(en.getValue()));
      }
      // offsets from margins
      double offX = Double.NEGATIVE_INFINITY;
      double offY = Double.NEGATIVE_INFINITY;
      double boxLeft = Double.POSITIVE_INFINITY;
      for (Box b : nodes.values()) {
        boxLeft = Math.min(boxLeft, b.x());
        offX = Math.max(offX, opts.nodeMargin(0) - b.x());
        offY = Math.max(offY, opts.nodeMargin(1) - b.y());
      }
      for (Box b : clusters.values()) {
        boxLeft = Math.min(boxLeft, b.x());
        offX = Math.max(offX, opts.clusterMargin(0) - b.x());
        offY = Math.max(offY, opts.clusterMargin(1) - b.y());
      }
      Set<String> noteLabels = new java.util.HashSet<>();
      for (EdgeSpec e : graph.edges()) {
        if (e.noteLabel()) {
          noteLabels.add(e.id());
        }
      }
      for (EdgeRoute r : edges.values()) {
        for (Box b : labels(r)) {
          if (noteLabels.contains(r.id())) {
            // a note on a link may reach beyond the margin (17.7), but its ink (a label stacked above it among it)
            // stays on the canvas
            offX = Math.max(offX, -b.x());
            offY = Math.max(offY, -b.y());
            continue;
          }
          offX = Math.max(offX, opts.nodeMargin(0) - b.x());
          offY = Math.max(offY, opts.nodeMargin(1) - b.y());
        }
      }
      double boxAndLabelOffset = Math.ceil(offX - 1e-9);
      double pathLeft = hiddenLeft;
      for (EdgeRoute r : edges.values()) {
        pathLeft = Math.min(pathLeft, Geometry.xExtreme(r.path(), false, false));
        for (int k = 0; k < r.path().size(); k += 3) {
          offX = Math.max(offX, opts.nodeMargin(0) - r.path().get(k).x());
          offY = Math.max(offY, opts.nodeMargin(1) - r.path().get(k).y());
        }
        double[] ink = r.sampled(8);
        for (int k = 0; k + 1 < ink.length; k += 2) {
          offX = Math.max(offX, -ink[k]);
          offY = Math.max(offY, -ink[k + 1]);
        }
      }
      if (offX == Double.NEGATIVE_INFINITY) {
        offX = 0;
        offY = 0;
      }
      double dx = Math.ceil(offX - 1e-9);
      double leftShift = 0;
      if (pathLeft < boxLeft) {
        double curveOffset = opts.nodeMargin(0) - pathLeft;
        if (curveOffset > boxAndLabelOffset) {
          dx = curveOffset;
          leftShift = dx - boxAndLabelOffset;
        }
      }
      double dy = Math.ceil(offY - 1e-9);
      double maxX = 0;
      double maxY = 0;
      double rightInk = 0;
      // the natural size the scale statement divides by (spec scale.md 10, decision 1364): a node counts with its
      // width and height rounded to whole numbers and a margin of 15, a cluster with 7, a label with 7 and a path with
      // 5 beyond its largest control point; the canvas above keeps its own margins
      double natX = 0;
      double natY = 0;
      Map<String, Box> fn = new LinkedHashMap<>();
      for (Map.Entry<String, Box> en : nodes.entrySet()) {
        Box b = en.getValue().translate(dx, dy);
        fn.put(en.getKey(), b);
        rightInk = Math.max(rightInk, b.right());
        maxX = Math.max(maxX, b.right() + opts.nodeMargin(2));
        maxY = Math.max(maxY, b.bottom() + opts.nodeMargin(3));
        natX = Math.max(natX, naturalBoxRight(b, false));
        natY = Math.max(natY, b.y() + Math.rint(b.height()) + NATURAL_NODE_MARGIN);
      }
      Map<String, Box> fc = new LinkedHashMap<>();
      for (Map.Entry<String, Box> en : clusters.entrySet()) {
        Box b = en.getValue().translate(dx, dy);
        fc.put(en.getKey(), b);
        rightInk = Math.max(rightInk, b.right());
        maxX = Math.max(maxX, b.right() + opts.clusterMargin(2));
        maxY = Math.max(maxY, b.bottom() + opts.clusterMargin(3));
        natX = Math.max(natX, naturalBoxRight(b, true));
        natY = Math.max(natY, b.bottom() + opts.clusterMargin(3));
      }
      Map<String, EdgeRoute> fe = new LinkedHashMap<>();
      for (Map.Entry<String, EdgeRoute> en : edges.entrySet()) {
        EdgeRoute r = translate(en.getValue(), dx, dy);
        fe.put(en.getKey(), r);
        if (leftShift > 0) {
          rightInk = Math.max(rightInk, Geometry.xExtreme(r.path(), false, true));
        }
        for (Box b : labels(r)) {
          rightInk = Math.max(rightInk, b.right());
          maxX = Math.max(maxX, b.right() + (noteLabels.contains(r.id()) ? 7 : opts.nodeMargin(2)));
          maxY = Math.max(maxY, b.bottom() + opts.nodeMargin(3));
          natX = Math.max(natX, b.right() + 7);
          natY = Math.max(natY, b.bottom() + opts.nodeMargin(3));
        }
        for (int k = 0; k < r.path().size(); k += 3) {
          maxX = Math.max(maxX, r.path().get(k).x() + opts.nodeMargin(2));
          maxY = Math.max(maxY, r.path().get(k).y() + opts.nodeMargin(3));
        }
        for (int k = 0; k < r.path().size(); k++) {
          natX = Math.max(natX, r.path().get(k).x() + NATURAL_PATH_MARGIN);
          natY = Math.max(natY, r.path().get(k).y() + opts.nodeMargin(3));
        }
        double[] ink = r.sampled(8);
        for (int k = 0; k + 1 < ink.length; k += 2) {
          maxX = Math.max(maxX, ink[k]);
          maxY = Math.max(maxY, ink[k + 1]);
          natX = Math.max(natX, ink[k]);
          natY = Math.max(natY, ink[k + 1]);
        }
      }
      if (leftShift > 0) {
        // Width-fit D1: use the margin measured on the left-to-right note detours.
        natX = rightInk + Math.max(NATURAL_NODE_MARGIN - leftShift, NATURAL_PATH_MARGIN);
        maxX = natX;
      }
      Map<String, Integer> ranks = new LinkedHashMap<>();
      for (int l = 0; l <= nc; l++) {
        int[] items = levelItems[l];
        for (int k = 0; k < items.length; k++) {
          ranks.put(ids[items[k]], levels[l].rank[k]);
        }
      }
      return new LayoutResult(Math.ceil(maxX - 1e-9), Math.ceil(maxY - 1e-9), natX, natY, fn, fc, fe, ranks, issues,
          degraded);
    }

    static List<Box> labels(EdgeRoute r) {
      List<Box> l = new ArrayList<>(3);
      if (r.label() != null) {
        l.add(r.label());
      }
      if (r.tailLabel() != null) {
        l.add(r.tailLabel());
      }
      if (r.headLabel() != null) {
        l.add(r.headLabel());
      }
      return l;
    }

    Box orient(Box b) {
      return b == null ? null : (ltr ? b.transpose() : b);
    }

    Coord orient(Coord c) {
      return c == null ? null : (ltr ? c.transpose() : c);
    }

    EdgeRoute orient(EdgeRoute r) {
      if (!ltr) {
        return r;
      }
      List<Coord> p = new ArrayList<>(r.path().size());
      for (Coord c : r.path()) {
        p.add(c.transpose());
      }
      return new EdgeRoute(r.id(), r.hidden(), p, orient(r.tailPoint()), orient(r.headPoint()), orient(r.label()),
          orient(r.tailLabel()), orient(r.headLabel()), r.flatFan());
    }

    static EdgeRoute translate(EdgeRoute r, double dx, double dy) {
      List<Coord> p = new ArrayList<>(r.path().size());
      for (Coord c : r.path()) {
        p.add(c.translate(dx, dy));
      }
      return new EdgeRoute(r.id(), r.hidden(), p, r.tailPoint() == null ? null : r.tailPoint().translate(dx, dy),
          r.headPoint() == null ? null : r.headPoint().translate(dx, dy),
          r.label() == null ? null : r.label().translate(dx, dy),
          r.tailLabel() == null ? null : r.tailLabel().translate(dx, dy),
          r.headLabel() == null ? null : r.headLabel().translate(dx, dy), r.flatFan());
    }
  }
}
