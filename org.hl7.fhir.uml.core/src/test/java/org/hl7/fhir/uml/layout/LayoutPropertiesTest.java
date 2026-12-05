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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Property tests on generated graphs (WP-3.2 acceptance): no overlaps, containment, constraints hold or are reported,
 * deterministic output, bounded time up to 500 nodes, and no exception for hostile input. The generator's seeds are
 * fixed, so a failure is reproducible.
 */
class LayoutPropertiesTest {

  /** A generated graph plus what the generator knows about it. */
  record Generated(LayoutGraph graph, Map<String, String> clusterOf) {}

  /**
   * A random graph whose directed edges all go from a lower to a higher node number (so every down/up constraint can
   * hold), with optional same-rank edges, hints, labels, hidden edges, notes and nested clusters.
   */
  static Generated generate(long seed, int n, double edgeFactor, int clusters, boolean labels) {
    Random rnd = new Random(seed);
    LayoutGraph.Builder b = LayoutGraph.builder();
    Map<String, String> clusterOf = new java.util.TreeMap<>();
    List<String> cl = new ArrayList<>();
    for (int c = 0; c < clusters; c++) {
      String parent = c > 0 && rnd.nextInt(3) == 0 ? cl.get(rnd.nextInt(c)) : null;
      cl.add("P" + c);
      b.cluster(ClusterSpec.of("P" + c, parent));
    }
    for (int i = 0; i < n; i++) {
      String c = clusters > 0 && rnd.nextInt(2) == 0 ? cl.get(rnd.nextInt(clusters)) : null;
      double w = 30 + rnd.nextInt(60) + rnd.nextDouble();
      double h = 36 + rnd.nextInt(5) * 12;
      NodeShape shape = NodeShape.values()[rnd.nextInt(3)];
      b.node(new NodeSpec("N" + i, w, h, shape, c));
      if (c != null) {
        clusterOf.put("N" + i, c);
      }
    }
    int m = (int) (n * edgeFactor);
    for (int k = 0; k < m; k++) {
      int u = rnd.nextInt(n);
      int v = rnd.nextInt(n);
      if (u == v && rnd.nextInt(4) != 0) {
        continue;
      }
      int lo = Math.min(u, v);
      int hi = Math.max(u, v);
      EdgeSpec e;
      int kind = rnd.nextInt(10);
      if (kind == 0) {
        e = EdgeSpec.of("E" + k, "N" + lo, "N" + hi).withMinLength(0);
      } else if (kind == 1) {
        e = EdgeSpec.of("E" + k, "N" + lo, "N" + hi).withHint(rnd.nextBoolean() ? Hint.LEFT : Hint.RIGHT);
      } else if (kind == 2) {
        e = EdgeSpec.of("E" + k, "N" + hi, "N" + lo).withHint(Hint.UP);
      } else if (kind == 3) {
        e = EdgeSpec.of("E" + k, "N" + lo, "N" + hi).withHint(Hint.DOWN).withMinLength(1 + rnd.nextInt(2));
      } else {
        e = EdgeSpec.of("E" + k, "N" + lo, "N" + hi).withMinLength(1 + (rnd.nextInt(5) == 0 ? 1 : 0));
      }
      if (rnd.nextInt(8) == 0) {
        e = e.withHidden(true);
      }
      if (labels && rnd.nextInt(3) == 0) {
        e = e.withLabel(new Size(20 + rnd.nextInt(80), 15.311 * (1 + rnd.nextInt(2))));
      }
      if (labels && rnd.nextInt(4) == 0) {
        e = e.withEndLabels(new Size(7 + rnd.nextInt(20), 15), new Size(7 + rnd.nextInt(20), 15));
      }
      b.edge(e);
    }
    return new Generated(b.build(), clusterOf);
  }

  static LayoutResult layout(LayoutGraph g) {
    return new LayeredLayoutEngine().layout(g, LayoutOptions.defaults());
  }

  /** Node overlaps, containment and constraint checks; returns messages for violations. */
  static List<String> check(LayoutGraph g, LayoutResult r) {
    List<String> bad = new ArrayList<>();
    List<String> ids = new ArrayList<>(r.nodes().keySet());
    for (int i = 0; i < ids.size(); i++) {
      for (int j = i + 1; j < ids.size(); j++) {
        if (r.nodes().get(ids.get(i)).overlaps(r.nodes().get(ids.get(j)), 0.01)) {
          bad.add("overlap " + ids.get(i) + " / " + ids.get(j));
        }
      }
    }
    // containment: members inside, non-members outside, clusters nested or disjoint
    Map<String, String> parent = new java.util.TreeMap<>();
    for (ClusterSpec c : g.clusters()) {
      if (c.parent() != null) {
        parent.put(c.id(), c.parent());
      }
    }
    for (NodeSpec n : g.nodes()) {
      Box nb = r.nodes().get(n.id());
      for (ClusterSpec c : g.clusters()) {
        Box cb = r.clusters().get(c.id());
        boolean member = isWithin(n.cluster(), c.id(), parent);
        if (member && !cb.contains(nb, 0.01)) {
          bad.add("not contained " + n.id() + " in " + c.id());
        }
        if (!member && cb.overlaps(nb, 0.01)) {
          bad.add("non-member " + n.id() + " overlaps " + c.id());
        }
      }
    }
    for (ClusterSpec a : g.clusters()) {
      for (ClusterSpec c : g.clusters()) {
        if (a == c) {
          continue;
        }
        Box ab = r.clusters().get(a.id());
        Box cb = r.clusters().get(c.id());
        if (isWithin(a.id(), c.id(), parent)) {
          if (!cb.contains(ab, 0.01)) {
            bad.add("cluster " + a.id() + " not inside " + c.id());
          }
        } else if (!isWithin(c.id(), a.id(), parent) && ab.overlaps(cb, 0.01)) {
          bad.add("clusters overlap " + a.id() + " / " + c.id());
        }
      }
    }
    // constraints between nodes of the same level (cross-level ones are weak, graph-layout.md 4.3)
    // parallel edges collapse to one constraint, flat if any of them is (graph-layout.md 16.3)
    java.util.Set<String> flatPairs = new java.util.TreeSet<>();
    for (EdgeSpec e : g.edges()) {
      if (isFlat(e)) {
        flatPairs.add(pairOf(e));
      }
    }
    java.util.Set<String> backEdges = backEdges(g);
    for (EdgeSpec e : g.edges()) {
      if (e.from().equals(e.to()) || !sameLevel(g, e.from(), e.to())) {
        continue;
      }
      if (!isFlat(e) && flatPairs.contains(pairOf(e))) {
        continue;
      }
      if (!isFlat(e) && backEdges.contains(e.id())) {
        continue; // the one depth-first search over all links reverses it (graph-layout.md 20.1, R-D1)
      }
      Box a = r.nodes().get(e.from());
      Box b = r.nodes().get(e.to());
      if (a == null || b == null) {
        continue;
      }
      boolean reported = r.issues().stream().anyMatch(s -> s.contains(" " + e.from() + " / " + e.to())
          || s.contains(" " + e.to() + " / " + e.from()));
      switch (e.hint()) {
        case UP -> require(bad, b.bottom() <= a.y() + 0.01, "up " + e.id());
        case DOWN -> require(bad, b.y() >= a.bottom() - 0.01, "down " + e.id());
        case LEFT -> require(bad, reported || (b.right() <= a.x() + 0.01 && sameRow(a, b)), "left " + e.id());
        case RIGHT -> require(bad, reported || (b.x() >= a.right() - 0.01 && sameRow(a, b)), "right " + e.id());
        default -> {
          if (e.minLength() == 0) {
            require(bad, reported || sameRow(a, b), "same rank " + e.id());
          } else {
            require(bad, b.y() >= a.bottom() - 0.01, "down " + e.id());
            require(bad, r.rank(e.to()) - r.rank(e.from()) >= e.minLength(), "length " + e.id());
          }
        }
      }
    }
    return bad;
  }

  /**
   * The edges that close a cycle in one depth-first search over every link, flat ones included, roots in node order and
   * out-edges in statement order (graph-layout.md 20.1, R-D1): the ranking may turn them round, so a directed one is
   * not checked against its direction.
   */
  static java.util.Set<String> backEdges(LayoutGraph g) {
    Map<String, List<EdgeSpec>> out = new java.util.HashMap<>();
    for (EdgeSpec e : g.edges()) {
      if (e.from().equals(e.to())) {
        continue;
      }
      boolean swap = e.hint() == Hint.LEFT || e.hint() == Hint.UP;
      out.computeIfAbsent(swap ? e.to() : e.from(), k -> new ArrayList<>()).add(e);
    }
    java.util.Set<String> back = new java.util.HashSet<>();
    Map<String, Integer> state = new java.util.HashMap<>();
    for (NodeSpec n : g.nodes()) {
      dfs(n.id(), out, state, back);
    }
    return back;
  }

  private static void dfs(String v, Map<String, List<EdgeSpec>> out, Map<String, Integer> state,
      java.util.Set<String> back) {
    if (state.getOrDefault(v, 0) != 0) {
      return;
    }
    state.put(v, 1);
    for (EdgeSpec e : out.getOrDefault(v, List.of())) {
      boolean swap = e.hint() == Hint.LEFT || e.hint() == Hint.UP;
      String w = swap ? e.from() : e.to();
      int st = state.getOrDefault(w, 0);
      if (st == 1) {
        back.add(e.id());
      } else if (st == 0) {
        dfs(w, out, state, back);
      }
    }
    state.put(v, 2);
  }

  static boolean isFlat(EdgeSpec e) {
    return e.hint() == Hint.LEFT || e.hint() == Hint.RIGHT || (e.hint() == Hint.NONE && e.minLength() == 0);
  }

  static String pairOf(EdgeSpec e) {
    return e.from().compareTo(e.to()) < 0 ? e.from() + "|" + e.to() : e.to() + "|" + e.from();
  }

  static boolean sameRow(Box a, Box b) {
    return Math.abs(a.centerY() - b.centerY()) <= 0.6;
  }

  static boolean sameLevel(LayoutGraph g, String a, String b) {
    String ca = null;
    String cb = null;
    for (NodeSpec n : g.nodes()) {
      if (n.id().equals(a)) {
        ca = n.cluster();
      }
      if (n.id().equals(b)) {
        cb = n.cluster();
      }
    }
    return java.util.Objects.equals(ca, cb);
  }

  static boolean isWithin(String cluster, String target, Map<String, String> parent) {
    String c = cluster;
    int guard = 0;
    while (c != null && guard++ < 1000) {
      if (c.equals(target)) {
        return true;
      }
      c = parent.get(c);
    }
    return false;
  }

  static void require(List<String> bad, boolean ok, String what) {
    if (!ok) {
      bad.add(what);
    }
  }

  /** Edges through unrelated nodes and labels over nodes (invariants I8, I9), counted. */
  static int[] softViolations(LayoutGraph g, LayoutResult r) {
    int through = 0;
    int labels = 0;
    for (EdgeSpec e : g.edges()) {
      EdgeRoute route = r.edges().get(e.id());
      if (route.hidden()) {
        continue;
      }
      double[] s = route.sampled(8);
      for (Map.Entry<String, Box> en : r.nodes().entrySet()) {
        if (en.getKey().equals(e.from()) || en.getKey().equals(e.to())) {
          continue;
        }
        Box inner = en.getValue().inflate(-2);
        boolean hit = false;
        for (int k = 0; k + 3 < s.length && !hit; k += 2) {
          hit = Geometry.segmentHits(s[k], s[k + 1], s[k + 2], s[k + 3], inner);
        }
        if (hit) {
          through++;
        }
        if (route.label() != null && route.label().overlaps(inner, 1)) {
          labels++;
        }
      }
    }
    return new int[] {through, labels};
  }

  @Test
  void generatedGraphsKeepInvariants() {
    int totalEdges = 0;
    int through = 0;
    int labelHits = 0;
    for (long seed = 1; seed <= 60; seed++) {
      int n = 5 + (int) (seed * 7 % 60);
      Generated gen = generate(seed, n, 1.3, (int) (seed % 4), seed % 2 == 0);
      LayoutResult r = layout(gen.graph());
      assertFalse(r.degraded(), "seed " + seed + " " + r.issues());
      List<String> bad = check(gen.graph(), r);
      if (!bad.isEmpty()) {
        fail("seed " + seed + ": " + bad.subList(0, Math.min(8, bad.size())));
      }
      int[] soft = softViolations(gen.graph(), r);
      through += soft[0];
      labelHits += soft[1];
      totalEdges += gen.graph().edges().size();
    }
    System.out.printf("generated: %d edges, %d edge-through-node, %d label-over-node%n", totalEdges, through,
        labelHits);
    assertTrue(through <= totalEdges / 50, "edges through nodes: " + through + " of " + totalEdges);
    assertTrue(labelHits <= totalEdges / 50, "labels over nodes: " + labelHits + " of " + totalEdges);
  }

  @Test
  void leftToRightKeepsInvariants() {
    for (long seed = 100; seed < 120; seed++) {
      Generated gen = generate(seed, 30, 1.2, (int) (seed % 3), true);
      LayoutResult r = new LayeredLayoutEngine().layout(gen.graph(),
          LayoutOptions.defaults().withDirection(Direction.LEFT_TO_RIGHT));
      assertTrue(r.issues().stream().noneMatch(s -> s.startsWith("layout failed")), r.issues().toString());
      // only overlap and containment (hint words turn by a quarter in this direction)
      List<String> bad = check(gen.graph(), r).stream().filter(s -> s.startsWith("overlap") || s.contains("contain")
          || s.contains("cluster")).toList();
      assertTrue(bad.isEmpty(), "seed " + seed + ": " + bad);
    }
  }

  @Test
  void deterministic() {
    for (long seed = 7; seed < 12; seed++) {
      Generated gen = generate(seed, 80, 1.5, 3, true);
      String a = dump(layout(gen.graph()));
      String b = dump(layout(gen.graph()));
      assertEquals(a, b, "seed " + seed);
      // a rebuilt identical graph gives the same answer too
      String c = dump(layout(generate(seed, 80, 1.5, 3, true).graph()));
      assertEquals(a, c, "seed " + seed);
    }
  }

  static String dump(LayoutResult r) {
    StringBuilder sb = new StringBuilder();
    sb.append(r.width()).append('x').append(r.height()).append('\n');
    r.nodes().forEach((k, v) -> sb.append(k).append(v).append('\n'));
    r.clusters().forEach((k, v) -> sb.append(k).append(v).append('\n'));
    r.edges().forEach((k, v) -> sb.append(k).append(v).append('\n'));
    sb.append(r.issues());
    return sb.toString();
  }

  @Test
  void fiveHundredNodesWithinTimeBound() {
    for (long seed = 1; seed <= 3; seed++) {
      Generated gen = generate(seed * 31, 500, 1.5, 6, true);
      long t0 = System.nanoTime();
      LayoutResult r = layout(gen.graph());
      long ms = (System.nanoTime() - t0) / 1_000_000;
      System.out.printf("500 nodes, %d edges: %d ms, canvas %.0f x %.0f, degraded %s%n",
          gen.graph().edges().size(), ms, r.width(), r.height(), r.degraded());
      assertTrue(ms < 10_000, "took " + ms + " ms");
      assertFalse(r.degraded());
      List<String> bad = check(gen.graph(), r);
      assertTrue(bad.isEmpty(), bad.subList(0, Math.min(5, bad.size())).toString());
    }
  }

  @Test
  void budgetIsHonouredOnHugeInput() {
    Generated gen = generate(99, 4000, 3, 20, true);
    long t0 = System.nanoTime();
    LayoutResult r = new LayeredLayoutEngine().layout(gen.graph(),
        LayoutOptions.defaults().withBudget(Duration.ofMillis(300)));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    System.out.printf("4000 nodes with a 300 ms budget: %d ms, degraded %s%n", ms, r.degraded());
    assertTrue(ms < 15_000, "took " + ms + " ms");
    assertEquals(4000, r.nodes().size());
  }

  /**
   * One very long link and many nodes linked to both its ends: each of them can sit anywhere along the link's rank
   * span at the same cost, so the tie pass must stop on the deadline (round 3 review) instead of scanning the span
   * for every node.
   */
  @Test
  void tiePassStopsOnTheDeadline() {
    LayoutGraph.Builder b = LayoutGraph.builder();
    b.node("A", 20, 20).node("C", 20, 20);
    b.edge(EdgeSpec.of("long", "A", "C").withMinLength(450_000));
    for (int i = 0; i < 6_500; i++) {
      b.node("B" + i, 20, 20);
      b.edge(EdgeSpec.of("a" + i, "A", "B" + i));
      b.edge(EdgeSpec.of("c" + i, "B" + i, "C"));
    }
    long t0 = System.nanoTime();
    LayoutResult r = new LayeredLayoutEngine().layout(b.build(),
        LayoutOptions.defaults().withBudget(Duration.ofSeconds(2)));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertEquals(6_502, r.nodes().size());
    assertTrue(ms < 6_000, "took " + ms + " ms");
  }

  @Test
  void hostileInputNeverThrows() {
    LayoutGraph.Builder b = LayoutGraph.builder();
    b.node(new NodeSpec("nan", Double.NaN, Double.POSITIVE_INFINITY, null, "missing"));
    b.node(new NodeSpec("neg", -5, -1e9, NodeShape.ELLIPSE, null));
    b.node("dup", 10, 10).node("dup", 20, 20);
    b.cluster(ClusterSpec.of("C1", "C2")).cluster(ClusterSpec.of("C2", "C1"));
    b.cluster(ClusterSpec.of("C1", null));
    b.edge(EdgeSpec.of("x", "nan", "nowhere"));
    b.edge(EdgeSpec.of("y", "nan", "nan"));
    b.edge(EdgeSpec.of("y", "neg", "nan"));
    b.edge(EdgeSpec.of("z", "C1", "nan").withMinLength(-3).withLabel(new Size(Double.NaN, 5)));
    b.edge(EdgeSpec.of("w", "C2", "C1"));
    b.note(new NoteSpec("neg", "neg", Side.LEFT));
    b.note(new NoteSpec("ghost", "neg", Side.TOP));
    LayoutResult r = new LayeredLayoutEngine().layout(b.build(), null);
    assertNotNull(r);
    assertFalse(r.issues().isEmpty());
    assertTrue(Double.isFinite(r.width()) && Double.isFinite(r.height()));
    // deep nesting
    LayoutGraph.Builder d = LayoutGraph.builder();
    String prev = null;
    for (int i = 0; i < 400; i++) {
      d.cluster(ClusterSpec.of("D" + i, prev));
      prev = "D" + i;
    }
    d.node(NodeSpec.of("leaf", 10, 10).inCluster(prev)).node("top", 10, 10).edge(EdgeSpec.of("e", "top", "leaf"));
    LayoutResult dr = new LayeredLayoutEngine().layout(d.build(), LayoutOptions.defaults());
    assertTrue(dr.clusters().get("D0").contains(dr.nodes().get("leaf"), 0.01));
    // empty graph and null graph
    assertEquals(0, new LayeredLayoutEngine().layout(LayoutGraph.builder().build(), null).nodes().size());
    assertEquals(0, new LayeredLayoutEngine().layout(null, null).nodes().size());
    // a long chain of same-rank and hint cycles
    LayoutGraph.Builder c = LayoutGraph.builder();
    for (int i = 0; i < 50; i++) {
      c.node("Q" + i, 20, 20);
    }
    for (int i = 0; i < 50; i++) {
      c.edge(EdgeSpec.of("r" + i, "Q" + i, "Q" + ((i + 1) % 50)).withHint(Hint.RIGHT));
      c.edge(EdgeSpec.of("u" + i, "Q" + i, "Q" + ((i + 7) % 50)).withHint(Hint.UP));
    }
    LayoutResult cr = new LayeredLayoutEngine().layout(c.build(), LayoutOptions.defaults());
    assertTrue(check(c.build(), cr).stream().noneMatch(s -> s.startsWith("overlap")));
  }

  @Test
  void clusterNestingBeyondTheCapIsFlattenedAndLaidOutInTime() {
    int n = 20_000;
    LayoutGraph.Builder b = LayoutGraph.builder();
    for (int i = 0; i < n; i++) {
      b.cluster(ClusterSpec.of("C" + i, i == 0 ? null : "C" + (i - 1)));
    }
    b.node(NodeSpec.of("A", 40, 30).inCluster("C" + (n - 1)));
    LayoutGraph g = b.build();
    assertFalse(g.issues().isEmpty(), "deep nesting is reported");
    long t = System.nanoTime();
    LayoutResult r = new LayeredLayoutEngine().layout(g, LayoutOptions.defaults());
    assertNotNull(r);
    assertTrue((System.nanoTime() - t) / 1_000_000 < 20_000, "bounded time");
  }

  /**
   * Nested clusters around one link of a very long rank span: every level builds a column of vertices over the span
   * for the cluster it holds. The columns are charged to the vertex budget (decision 1367), so the layout gives up
   * in bounded time and memory instead of building a column per level.
   */
  @Test
  void nestedClustersOverASparseRankSpanAreChargedToTheBudget() {
    LayoutGraph.Builder b = LayoutGraph.builder();
    int depth = 40;
    for (int i = 0; i < depth; i++) {
      b.cluster(ClusterSpec.of("N" + i, i == 0 ? null : "N" + (i - 1)));
    }
    b.node(NodeSpec.of("A", 20, 20).inCluster("N" + (depth - 1)));
    b.node(NodeSpec.of("C", 20, 20).inCluster("N" + (depth - 1)));
    b.edge(EdgeSpec.of("long", "A", "C").withMinLength(150_000));
    long t0 = System.nanoTime();
    LayoutResult r = new LayeredLayoutEngine().layout(b.build(), LayoutOptions.defaults());
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(ms < 10_000, "took " + ms + " ms");
    assertTrue(r.degraded());
    assertTrue(r.issues().stream().anyMatch(s -> s.contains("size cap reached")), r.issues().toString());
    assertEquals(2, r.nodes().size());
  }

  /**
   * A cluster laid out twice (natural, then in its parent's bands) builds the same chains both times: the three long
   * links of the cluster take 240,000 of the 400,000 vertices, so a second run drawing on what is left would lay out
   * only two of them in layers (decision 1367).
   */
  @Test
  void aClusterLaidOutAgainKeepsTheChainsOfItsFirstRun() {
    LayoutGraph.Builder b = LayoutGraph.builder();
    b.cluster(ClusterSpec.of("P", null));
    for (String id : List.of("A", "B", "C", "D")) {
      b.node(NodeSpec.of(id, 20, 20).inCluster("P"));
    }
    b.node("R", 20, 20);
    for (String id : List.of("B", "C", "D")) {
      b.edge(EdgeSpec.of("a" + id, "A", id).withMinLength(40_000));
    }
    b.edge(EdgeSpec.of("out", "R", "A"));
    LayoutResult r = new LayeredLayoutEngine().layout(b.build(), LayoutOptions.defaults());
    assertFalse(r.degraded(), r.issues().toString());
    int first = r.edges().get("aB").path().size();
    for (String id : List.of("C", "D")) {
      assertEquals(first, r.edges().get("a" + id).path().size(), "a" + id);
    }
  }

  /**
   * Decision 1369 S1: a cluster column is structure, a long edge's dummies are optional. A disconnected root link of
   * 50,000 ranks placed before a cluster whose internal link spans 80,000 ranks must go DIRECT rather than take the
   * vertices the cluster's 160,000-vertex column needs: the cluster keeps its geometry (no grid fallback).
   */
  @Test
  void aRequiredClusterColumnComesBeforeAnOptionalLongEdge() {
    LayoutGraph.Builder b = LayoutGraph.builder();
    b.node("R1", 20, 20);
    b.node("R2", 20, 20);
    b.edge(EdgeSpec.of("root", "R1", "R2").withMinLength(50_000));
    b.cluster(ClusterSpec.of("P", null));
    b.node(NodeSpec.of("A", 20, 20).inCluster("P"));
    b.node(NodeSpec.of("C", 20, 20).inCluster("P"));
    b.edge(EdgeSpec.of("inner", "A", "C").withMinLength(80_000));
    long t0 = System.nanoTime();
    LayoutResult r = new LayeredLayoutEngine().layout(b.build(), LayoutOptions.defaults());
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(ms < 20_000, "took " + ms + " ms");
    assertTrue(r.issues().stream().noneMatch(s -> s.contains("placed in a grid")), r.issues().toString());
    // the cluster's internal link is laid out in layers, the root link is the one that degrades
    assertTrue(r.edges().get("inner").path().size() > r.edges().get("root").path().size(), r.issues().toString());
  }

  /**
   * Decision 1374 F1: sibling clusters. P's internal link spans 80,000 ranks and Q's 50,000: the root must build both
   * columns (160,000 and 100,000 vertices), so of the 400,000 vertices only 140,000 are free for optional chains. Every
   * column is reserved before any chain is allocated, so neither declaration order loses the cluster geometry, and
   * both orders lay out the same edges.
   */
  @Test
  void siblingClusterColumnsAreReservedWhateverTheDeclarationOrder() {
    Map<String, Integer> first = null;
    for (boolean pFirst : new boolean[] {true, false}) {
      LayoutGraph.Builder b = LayoutGraph.builder();
      for (String c : pFirst ? List.of("P", "Q") : List.of("Q", "P")) {
        b.cluster(ClusterSpec.of(c, null));
        b.node(NodeSpec.of(c + "1", 20, 20).inCluster(c));
        b.node(NodeSpec.of(c + "2", 20, 20).inCluster(c));
        b.edge(EdgeSpec.of(c + "in", c + "1", c + "2").withMinLength(c.equals("P") ? 80_000 : 50_000));
      }
      long t0 = System.nanoTime();
      LayoutResult r = new LayeredLayoutEngine().layout(b.build(), LayoutOptions.defaults());
      long ms = (System.nanoTime() - t0) / 1_000_000;
      assertTrue(ms < 20_000, "took " + ms + " ms");
      assertTrue(r.issues().stream().noneMatch(s -> s.contains("placed in a grid")), pFirst + " " + r.issues());
      assertEquals(2, r.clusters().size(), r.issues().toString());
      Map<String, Integer> sizes = Map.of("Pin", r.edges().get("Pin").path().size(), "Qin",
          r.edges().get("Qin").path().size());
      if (first == null) {
        first = sizes;
      } else {
        assertEquals(first, sizes, "the declaration order changes which edges are laid out");
      }
    }
  }

  /**
   * Decision 1374 F1: two sibling clusters with 60,000-rank internal links need 240,000 column vertices; the optional
   * chains (about 120,000 each) cannot both fit, so one degrades to DIRECT, never a column.
   */
  @Test
  void twoSiblingClustersWithLongLinksKeepTheirColumns() {
    for (boolean swap : new boolean[] {false, true}) {
      LayoutGraph.Builder b = LayoutGraph.builder();
      for (String c : swap ? List.of("Y", "X") : List.of("X", "Y")) {
        b.cluster(ClusterSpec.of(c, null));
        b.node(NodeSpec.of(c + "1", 20, 20).inCluster(c));
        b.node(NodeSpec.of(c + "2", 20, 20).inCluster(c));
        b.edge(EdgeSpec.of(c + "in", c + "1", c + "2").withMinLength(60_000));
      }
      LayoutResult r = new LayeredLayoutEngine().layout(b.build(), LayoutOptions.defaults());
      assertTrue(r.issues().stream().noneMatch(s -> s.contains("placed in a grid")), swap + " " + r.issues());
      assertEquals(2, r.clusters().size(), r.issues().toString());
    }
  }

  /**
   * Decision 1374 F3: the routing loop polls the deadline. With a budget spent before routing starts, every edge is a
   * straight line between the centres of its ends (as in the grid fallback) instead of a full route with repairs.
   */
  @Test
  void routingStopsOnTheDeadline() {
    LayoutGraph.Builder b = LayoutGraph.builder();
    for (int i = 0; i < 300; i++) {
      b.node("N" + i, 40, 30);
    }
    for (int i = 0; i + 1 < 300; i++) {
      b.edge(EdgeSpec.of("e" + i, "N" + i, "N" + (i + 1)));
    }
    LayoutResult r = new LayeredLayoutEngine().layout(b.build(),
        LayoutOptions.defaults().withBudget(Duration.ofNanos(1)));
    assertTrue(r.degraded());
    if (r.issues().stream().anyMatch(s -> s.contains("placed in a grid"))) {
      fail("the layout itself gave up: " + r.issues());
    }
    for (int i = 0; i + 1 < 300; i++) {
      Box a = r.nodes().get("N" + i);
      Box c = r.nodes().get("N" + (i + 1));
      EdgeRoute e = r.edges().get("e" + i);
      assertEquals(a.centerX(), e.tailPoint().x(), 1e-9, "e" + i);
      assertEquals(a.centerY(), e.tailPoint().y(), 1e-9, "e" + i);
      assertEquals(c.centerY(), e.headPoint().y(), 1e-9, "e" + i);
    }
  }
}
