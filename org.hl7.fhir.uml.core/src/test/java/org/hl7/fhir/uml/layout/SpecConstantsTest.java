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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The measured constants of docs/spec/graph-layout.md, on small graphs mirroring the LAY probes. */
class SpecConstantsTest {

  static final double WA = 41.659;
  static final double WB = 40.053;

  static LayoutResult run(LayoutGraph g) {
    return new LayeredLayoutEngine().layout(g, LayoutOptions.defaults());
  }

  static LayoutResult run(LayoutGraph g, LayoutOptions o) {
    return new LayeredLayoutEngine().layout(g, o);
  }

  static LayoutGraph.Builder ab() {
    return LayoutGraph.builder().node("A", WA, 48).node("B", WB, 48);
  }

  @Test
  void twoDashesPitch84AndOrigin() { // LAY-02/b
    LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B")).build());
    Box a = r.nodes().get("A");
    Box b = r.nodes().get("B");
    assertEquals(6, a.x(), 1e-9);
    assertEquals(12, a.y(), 1e-9);
    assertEquals(96, b.y(), 1e-9);
    assertEquals(64, r.width(), 1e-9);
    assertEquals(160, r.height(), 1e-9);
    EdgeRoute e = r.edges().get("e");
    assertEquals(60, e.tailPoint().y(), 1e-6);
    assertEquals(96, e.headPoint().y(), 1e-6);
  }

  @Test
  void singleDashSameRankGap18() { // LAY-02/a
    LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B").withMinLength(0)).build());
    Box a = r.nodes().get("A");
    Box b = r.nodes().get("B");
    assertEquals(a.y(), b.y(), 1e-9);
    assertEquals(66, b.x(), 1e-9);
  }

  @Test
  void emptyRankAddsRanksepPlusOne() { // LAY-02/c..e
    for (int len = 2; len <= 4; len++) {
      LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B").withMinLength(len)).build());
      assertEquals(84 + 37 * (len - 1), r.nodes().get("B").y() - r.nodes().get("A").y(), 1e-9, "len " + len);
    }
  }

  @Test
  void oddRankSepRoundsUpInBothLabelledAndEmptyGaps() {
    LayoutResult r = run(ab().node("C", WA, 48)
        .edge(EdgeSpec.of("labelled", "A", "B").withLabel(new Size(30, 15.311)))
        .edge(EdgeSpec.of("empty", "B", "C")).build(), LayoutOptions.defaults().withLabelledRankGaps().withRankSep(25));
    Box a = r.nodes().get("A");
    Box b = r.nodes().get("B");
    Box c = r.nodes().get("C");
    assertEquals(45, b.y() - a.bottom());
    assertEquals(27, c.y() - b.bottom());
  }

  @Test
  void stateLabelAcrossTwoRanksSharesItsMiddleRankWithTheNode() {
    LayoutResult r = run(ab().node("C", WA, 48)
        .edge(EdgeSpec.of("ab", "A", "B"))
        .edge(EdgeSpec.of("bc", "B", "C"))
        .edge(EdgeSpec.of("ac", "A", "C").withMinLength(2).withLabel(new Size(30, 15.311)))
        .build(), LayoutOptions.defaults().forStateDiagram(true).withLabelledRankGaps());
    assertEquals(r.nodes().get("B").centerY(), r.edges().get("ac").label().centerY(), 0.5);
  }

  @Test
  void topNotesGatherBeforeTheFirstNotedMemberInReverseChainOrder() {
    LayoutResult r = run(ab().node("C", WA, 48).node("NB", 100, 40).node("NC", 100, 40)
        .edge(EdgeSpec.of("bc", "B", "C").withMinLength(0))
        .edge(EdgeSpec.of("ab", "A", "B").withMinLength(0))
        .note(new NoteSpec("NC", "C", Side.TOP)).note(new NoteSpec("NB", "B", Side.TOP))
        .build(), LayoutOptions.defaults().forStateDiagram(true).withDirection(Direction.LEFT_TO_RIGHT));
    assertTrue(r.nodes().get("A").bottom() < r.nodes().get("NC").y());
    assertTrue(r.nodes().get("NC").bottom() < r.nodes().get("NB").y());
    assertTrue(r.nodes().get("NB").bottom() < r.nodes().get("B").y());
    assertTrue(r.nodes().get("B").bottom() < r.nodes().get("C").y());
  }

  @Test
  void firstRankFlatDetourUsesRankGapAndFitsTheSpannedSlot() {
    LayoutGraph graph = LayoutGraph.builder()
        .node("A", 50, 50).node("B", 50, 50).node("C", 50, 50).node("D", 50, 50)
        .edge(EdgeSpec.of("ab", "A", "B").withMinLength(0))
        .edge(EdgeSpec.of("bc", "B", "C").withMinLength(0))
        .edge(EdgeSpec.of("ac", "A", "C").withMinLength(0))
        .edge(EdgeSpec.of("ad", "A", "D"))
        .build();
    LayoutResult r = run(graph, LayoutOptions.defaults().forStateDiagram(true)
        .withDirection(Direction.LEFT_TO_RIGHT).withRankSep(30));
    var path = r.edges().get("ac").path();
    assertEquals(10, path.size());
    assertEquals(6, Geometry.xExtreme(path, false, false), 0.001);
    double joint = r.nodes().get("A").x() - 15;
    assertEquals(new Coord(joint, r.nodes().get("B").y()), path.get(3));
    assertEquals(joint, path.get(6).x(), 0.001);
    assertEquals(3.967, path.get(4).x(), 0.001);
  }

  @Test
  void cubicExtentUsesTheCurveInsteadOfItsControlPolygon() {
    var path = java.util.List.of(new Coord(12.898, 80), new Coord(3.701, 96.244),
        new Coord(3.701, 105.756), new Coord(12.898, 122));
    assertEquals(6, Geometry.xExtreme(path, false, false), 0.001);
    assertEquals(12.898, Geometry.xExtreme(path, false, true), 0.001);
  }

  @Test
  void labelWidensRankGap() { // LAY-06/b: gap 55 for one 15.311 line
    LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B").withLabel(new Size(30, 15.311))).build());
    double gap = r.nodes().get("B").y() - r.nodes().get("A").bottom();
    assertEquals(55, gap, 0.5);
    Box l = r.edges().get("e").label();
    assertNotNull(l);
    assertTrue(l.y() > r.nodes().get("A").bottom() && l.bottom() < r.nodes().get("B").y());
  }

  @Test
  void nodesepAndRanksep() { // LAY-11
    LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B").withMinLength(0)).build(),
        LayoutOptions.defaults().withNodeSep(40));
    assertEquals(40, r.nodes().get("B").x() - r.nodes().get("A").right(), 0.5);
    LayoutResult s = run(ab().edge(EdgeSpec.of("e", "A", "B")).build(), LayoutOptions.defaults().withRankSep(3));
    assertEquals(8, s.nodes().get("B").y() - s.nodes().get("A").bottom(), 1e-9);
    LayoutResult t = run(ab().edge(EdgeSpec.of("e", "A", "B")).build(), LayoutOptions.defaults().withRankSep(80));
    assertEquals(80, t.nodes().get("B").y() - t.nodes().get("A").bottom(), 1e-9);
  }

  @Test
  void leftToRightSwapsAxes() { // LAY-05/a
    LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B")).build(),
        LayoutOptions.defaults().withDirection(Direction.LEFT_TO_RIGHT));
    Box a = r.nodes().get("A");
    Box b = r.nodes().get("B");
    assertEquals(36, b.x() - a.right(), 1.0); // CMP-12/a measures 36.3
    assertEquals(a.centerY(), b.centerY(), 0.6);
    assertEquals(WA, a.width(), 1e-9);
  }

  @Test
  void hintsPlaceTargets() { // LAY-03
    for (Hint h : Hint.values()) {
      if (h == Hint.NONE) {
        continue;
      }
      LayoutResult r = run(ab().edge(EdgeSpec.of("e", "A", "B").withHint(h)).build());
      Box a = r.nodes().get("A");
      Box b = r.nodes().get("B");
      switch (h) {
        case UP -> assertTrue(b.bottom() <= a.y(), "up");
        case DOWN -> assertTrue(b.y() >= a.bottom(), "down");
        case LEFT -> assertTrue(b.right() <= a.x() && Math.abs(a.centerY() - b.centerY()) < 1, "left");
        case RIGHT -> assertTrue(b.x() >= a.right() && Math.abs(a.centerY() - b.centerY()) < 1, "right");
        default -> { }
      }
    }
  }

  @Test
  void rightHintsFirstDeclaredFarthest() { // LAY-03/i: C -right-> E1, E2, E3 gives C E3 E2 E1
    LayoutGraph.Builder b = LayoutGraph.builder().node("C", 40, 48).node("E1", 40, 48).node("E2", 40, 48)
        .node("E3", 40, 48);
    for (int i = 1; i <= 3; i++) {
      b.edge(EdgeSpec.of("e" + i, "C", "E" + i).withHint(Hint.RIGHT));
    }
    LayoutResult r = run(b.build());
    assertTrue(r.nodes().get("C").x() < r.nodes().get("E3").x());
    assertTrue(r.nodes().get("E3").x() < r.nodes().get("E2").x());
    assertTrue(r.nodes().get("E2").x() < r.nodes().get("E1").x());
  }

  @Test
  void sameRankBackEdgeLoses() { // LAY-02/w
    LayoutGraph g = LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48).node("C", 40, 48)
        .edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "B", "C"))
        .edge(EdgeSpec.of("3", "C", "A").withMinLength(0)).build();
    LayoutResult r = run(g);
    assertTrue(r.nodes().get("C").y() > r.nodes().get("B").y());
    assertTrue(r.issues().stream().anyMatch(s -> s.contains("same-rank")));
  }

  @Test
  void sameRankDragsNodes() { // LAY-02/s
    LayoutGraph g = LayoutGraph.builder().node("X", 40, 48).node("A", 40, 48).node("Y", 40, 48).node("B", 40, 48)
        .edge(EdgeSpec.of("1", "X", "A")).edge(EdgeSpec.of("2", "X", "Y")).edge(EdgeSpec.of("3", "Y", "B"))
        .edge(EdgeSpec.of("4", "A", "B").withMinLength(0)).build();
    LayoutResult r = run(g);
    assertEquals(r.nodes().get("A").y(), r.nodes().get("B").y(), 1e-9);
  }

  @Test
  void hiddenEdgeConstrainsButHasNoPath() { // LAY-04/c
    LayoutGraph g = LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48).node("C", 40, 48).node("D", 40, 48)
        .edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "C", "D"))
        .edge(EdgeSpec.of("h", "B", "C").withHidden(true)).build();
    LayoutResult r = run(g);
    assertEquals(4, r.nodes().values().stream().map(Box::y).distinct().count());
    assertTrue(r.edges().get("h").hidden());
    assertTrue(r.edges().get("h").path().isEmpty());
    assertNull(r.edges().get("h").tailPoint());
  }

  @Test
  void unlinkedNodesFormGrid() { // LAY-01/q
    int[][] cases = {{2, 2}, {4, 2}, {5, 3}, {9, 3}, {10, 4}, {17, 5}};
    for (int[] c : cases) {
      LayoutGraph.Builder b = LayoutGraph.builder();
      for (int i = 0; i < c[0]; i++) {
        b.node("N" + i, 40, 48);
      }
      LayoutResult r = run(b.build());
      long cols = r.nodes().values().stream().map(Box::y).filter(y -> y == 12).count();
      assertEquals(c[1], cols, "N=" + c[0]);
    }
  }

  @Test
  void componentsTopAlignedLeftToRight() { // LAY-01/g
    LayoutGraph g = LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48).node("X", 40, 48).node("Y", 40, 48)
        .edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "X", "Y")).build();
    LayoutResult r = run(g);
    assertEquals(12, r.nodes().get("X").y(), 1e-9);
    assertEquals(6, r.nodes().get("A").x(), 1e-9);
    assertEquals(64, r.nodes().get("X").x(), 1e-9); // 6 + 40 + 18
  }

  @Test
  void clusterPaddingAndMargins() { // LAY-10/h
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", WA, 48).inCluster("P")).build();
    LayoutResult r = run(g);
    Box p = r.clusters().get("P");
    Box a = r.nodes().get("A");
    assertEquals(14, p.x(), 1e-9);
    assertEquals(4, p.y(), 1e-9);
    assertEquals(74, p.width(), 1e-9);
    assertEquals(107, p.height(), 1e-9);
    assertEquals(30, a.x(), 1e-9);
    assertEquals(47, a.y(), 1e-9);
    assertEquals(96, r.width(), 1e-9);
    assertEquals(135, r.height(), 1e-9);
  }

  @Test
  void clusterToClusterGap8() { // LAY-10/b
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P1", null)).node(NodeSpec.of("A", WA, 48)
        .inCluster("P1")).cluster(ClusterSpec.of("P2", null)).node(NodeSpec.of("B", WB, 48).inCluster("P2"))
        .edge(EdgeSpec.of("e", "A", "B")).build();
    LayoutResult r = run(g);
    assertEquals(8, r.clusters().get("P2").y() - r.clusters().get("P1").bottom(), 1e-9);
    assertTrue(r.clusters().get("P1").contains(r.nodes().get("A"), 0));
    assertTrue(r.clusters().get("P2").contains(r.nodes().get("B"), 0));
  }

  @Test
  void gapAboveAClusterRankIs51AndBelowItIs36() { // LAY-35/d: X -> Y -> Z with Y - A2 in a package
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P1", null))
        .node(NodeSpec.of("A1", 50.5, 48).inCluster("P1")).node(NodeSpec.of("A2", 50.5, 48).inCluster("P1"))
        .node("X", 40.8, 48).node("Y", 40.7, 48).node("Z", 40.5, 48)
        .edge(EdgeSpec.of("1", "X", "Y")).edge(EdgeSpec.of("2", "Y", "Z"))
        .edge(EdgeSpec.of("3", "Y", "A2").withMinLength(0)).build();
    LayoutResult r = run(g);
    Box x = r.nodes().get("X");
    Box y = r.nodes().get("Y");
    Box z = r.nodes().get("Z");
    assertEquals(51, y.y() - x.bottom(), 1e-9); // the cluster top sits 8 below X and its members 43 below that
    assertEquals(8, r.clusters().get("P1").y() - x.bottom(), 1e-9);
    assertEquals(36, z.y() - y.bottom(), 1e-9); // the cluster's 16 bottom padding lies inside the gap
  }

  @Test
  void aFlatEdgeBetweenClustersDoesNotReorderThem() { // LAY-35/a: B1 -> A1 across two clusters
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P1", null))
        .node(NodeSpec.of("A1", WA, 48).inCluster("P1")).cluster(ClusterSpec.of("P2", null))
        .node(NodeSpec.of("B1", WB, 48).inCluster("P2")).edge(EdgeSpec.of("e", "B1", "A1").withMinLength(0)).build();
    LayoutResult r = run(g);
    assertTrue(r.clusters().get("P1").x() < r.clusters().get("P2").x());
  }

  @Test
  void anOutsideEdgeConstrainsTheMemberNotTheBox() { // LAY-35: X -> A2 puts X on the rank of A1 (R-C1)
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P1", null))
        .node(NodeSpec.of("A1", 50.5, 48).inCluster("P1")).node(NodeSpec.of("A2", 50.5, 48).inCluster("P1"))
        .node("X", 40.8, 48).edge(EdgeSpec.of("1", "A1", "A2")).edge(EdgeSpec.of("2", "X", "A2")).build();
    LayoutResult r = run(g);
    assertEquals(r.nodes().get("A1").y(), r.nodes().get("X").y(), 1e-9);
    assertTrue(r.nodes().get("A2").y() > r.nodes().get("X").bottom());
  }

  @Test
  void clustersDoNotCrossWhenSeveralRanksSpan() { // columns of two clusters keep one left-to-right order
    LayoutGraph.Builder b = LayoutGraph.builder().cluster(ClusterSpec.of("P1", null)).cluster(ClusterSpec.of("P2", null));
    for (int i = 0; i < 3; i++) {
      b.node(NodeSpec.of("A" + i, 50, 48).inCluster("P1")).node(NodeSpec.of("B" + i, 50, 48).inCluster("P2"));
    }
    b.node("T", 40, 48).edge(EdgeSpec.of("t1", "T", "B2")).edge(EdgeSpec.of("t2", "T", "A2"))
        .edge(EdgeSpec.of("a", "A0", "A1")).edge(EdgeSpec.of("a2", "A1", "A2")).edge(EdgeSpec.of("b", "B0", "B1"))
        .edge(EdgeSpec.of("b2", "B1", "B2"));
    LayoutResult r = run(b.build());
    Box p1 = r.clusters().get("P1");
    Box p2 = r.clusters().get("P2");
    assertTrue(p1.right() <= p2.x() || p2.right() <= p1.x());
  }

  @Test
  void selfLoopOnTheRight() { // LAY-12/a
    LayoutResult r = run(LayoutGraph.builder().node("A", 47.7, 48).edge(EdgeSpec.of("e", "A", "A")).build());
    EdgeRoute e = r.edges().get("e");
    Box a = r.nodes().get("A");
    assertEquals(a.right(), e.tailPoint().x(), 1e-9);
    double maxX = 0;
    double[] s = e.sampled(16);
    for (int i = 0; i < s.length; i += 2) {
      maxX = Math.max(maxX, s[i]);
    }
    assertEquals(a.right() + 18.3, maxX, 0.5);
    assertTrue(r.width() >= maxX);
  }

  @Test
  void notesBesideAndAbove() { // LAY-14
    LayoutGraph g = LayoutGraph.builder().node("A", 40, 48).node("N", 29, 25.3).node("T", 29, 25.3)
        .note(new NoteSpec("N", "A", Side.RIGHT)).note(new NoteSpec("T", "A", Side.TOP)).build();
    LayoutResult r = run(g);
    Box a = r.nodes().get("A");
    Box n = r.nodes().get("N");
    Box t = r.nodes().get("T");
    assertEquals(18, n.x() - a.right(), 0.6);
    assertEquals(a.centerY(), n.centerY(), 0.6);
    assertTrue(t.bottom() <= a.y());
  }

  @Test
  void parallelEdgesSeparated() { // LAY-12/f
    LayoutResult r = run(ab().edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "A", "B")).build());
    double[] s1 = r.edges().get("1").sampled(8);
    double[] s2 = r.edges().get("2").sampled(8);
    double x1 = s1[s1.length / 2 - (s1.length / 2) % 2];
    double x2 = s2[s2.length / 2 - (s2.length / 2) % 2];
    assertTrue(Math.abs(x1 - x2) > 6, x1 + " " + x2);
  }

  @Test
  void hubTakesTheLowestRankPartner() { // LAY-18/a: a single-dash edge is a preference of minimum length 0
    LayoutGraph g = LayoutGraph.builder().node("H", 40, 48).node("C0", 40, 48).node("C1", 40, 48)
        .node("C2", 40, 48).node("C3", 40, 48)
        .edge(EdgeSpec.of("1", "C0", "C1")).edge(EdgeSpec.of("2", "C1", "C2")).edge(EdgeSpec.of("3", "C2", "C3"))
        .edge(EdgeSpec.of("4", "H", "C1").withMinLength(0)).edge(EdgeSpec.of("5", "H", "C0").withMinLength(0))
        .edge(EdgeSpec.of("6", "H", "C2").withMinLength(0)).build();
    LayoutResult r = run(g);
    assertEquals(r.nodes().get("C0").y(), r.nodes().get("H").y(), 1e-9);
    assertTrue(r.nodes().get("C1").y() > r.nodes().get("C0").y());
    assertTrue(r.nodes().get("C3").y() > r.nodes().get("C2").y());
  }

  @Test
  void parallelEdgesCollapseToOneConstraint() { // LAY-22/g, /p: any flat edge makes the pair flat, else the longest wins
    LayoutResult flat = run(ab().edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "A", "B").withMinLength(0))
        .build());
    assertEquals(flat.nodes().get("A").y(), flat.nodes().get("B").y(), 1e-9);
    LayoutResult one = run(ab().edge(EdgeSpec.of("1", "A", "B")).build());
    LayoutResult longer = run(ab().edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "A", "B").withMinLength(2))
        .build());
    assertTrue(longer.nodes().get("B").y() > one.nodes().get("B").y());
    LayoutResult opposite = run(ab().edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "B", "A")).build());
    assertEquals(one.nodes().get("B").y() - one.nodes().get("A").y(),
        Math.abs(opposite.nodes().get("B").y() - opposite.nodes().get("A").y()), 1e-9);
  }

  @Test
  void parallelClassLinksUseTheMembersRowInsideItsPackage() {
    LayoutGraph g = LayoutGraph.builder().node("A", WA, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("B", WB, 48).inCluster("P")).node(NodeSpec.of("C", WB, 48).inCluster("P"))
        .edge(EdgeSpec.of("internal", "B", "C"))
        .edge(EdgeSpec.of("long", "A", "C").withHidden(true))
        .edge(EdgeSpec.of("flat", "C", "A").withMinLength(0)).build();
    LayoutResult r = run(g, LayoutOptions.defaults().withClassMemberRanking());
    assertEquals(r.nodes().get("A").centerY(), r.nodes().get("C").centerY(), 1);
    assertTrue(r.nodes().get("B").bottom() < r.nodes().get("C").y());
    assertTrue(r.edges().get("long").hidden());
  }

  @Test
  void classLinksToDifferentMembersKeepTheirOwnRankConstraints() {
    LayoutGraph g = LayoutGraph.builder().node("A", WA, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("B", WB, 48).inCluster("P")).node(NodeSpec.of("C", WB, 48).inCluster("P"))
        .edge(EdgeSpec.of("flat", "A", "B").withMinLength(0))
        .edge(EdgeSpec.of("long", "A", "C").withHidden(true)).build();
    LayoutResult r = run(g, LayoutOptions.defaults().withClassMemberRanking());
    assertTrue(r.nodes().get("A").bottom() < r.nodes().get("C").y());
  }

  @Test
  void standaloneFlatMemberLinkYieldsToADirectedPackageAnchor() {
    LayoutGraph g = LayoutGraph.builder().node("A", WA, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("C", WB, 48).inCluster("P"))
        .edge(EdgeSpec.of("member", "A", "C").withMinLength(0))
        .edge(EdgeSpec.of("anchor", "P", "A")).build();
    LayoutResult r = run(g, LayoutOptions.defaults().withClassMemberRanking());
    assertTrue(r.nodes().get("C").bottom() < r.nodes().get("A").y());
  }

  @Test
  void reducedClassMemberPairCannotReverseAnIndependentDirectedPath() {
    LayoutGraph g = LayoutGraph.builder().node("A", WA, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("B", WB, 48).inCluster("P")).node("X", WA, 48)
        .edge(EdgeSpec.of("flat", "A", "B").withMinLength(0))
        .edge(EdgeSpec.of("long", "B", "A").withHidden(true))
        .edge(EdgeSpec.of("first", "B", "X")).edge(EdgeSpec.of("second", "X", "A")).build();
    LayoutResult r = run(g, LayoutOptions.defaults().withClassMemberRanking());
    assertTrue(r.nodes().get("B").bottom() < r.nodes().get("X").y());
    assertTrue(r.nodes().get("X").bottom() < r.nodes().get("A").y());
  }

  @Test
  void ranksFollowCreationOrderAndChildrenAlignUnderTheirParent() { // LAY-19/a, LAY-20/b
    LayoutGraph g = LayoutGraph.builder().node("P", 40, 48).node("X", 40, 48).node("Y", 40, 48)
        .edge(EdgeSpec.of("1", "P", "Y")).edge(EdgeSpec.of("2", "P", "X")).build();
    LayoutResult r = run(g);
    assertTrue(r.nodes().get("X").x() < r.nodes().get("Y").x()); // creation order, not edge order
    LayoutGraph chain = LayoutGraph.builder().node("A", 40, 48).node("B", 90, 48).node("C", 60, 48)
        .edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "B", "C")).build();
    LayoutResult c = run(chain);
    assertEquals(c.nodes().get("A").centerX(), c.nodes().get("B").centerX(), 0.6);
    assertEquals(c.nodes().get("B").centerX(), c.nodes().get("C").centerX(), 0.6);
  }

  @Test
  void anEdgeKeepsClearOfTheNoteAndItsPointer() { // decision 1360: the drawn note is the box up to the pointer tip
    LayoutGraph g = LayoutGraph.builder().node("T", 120, 40).node("N", 150, 30).node("U", 80, 40).node("V", 80, 40)
        .note(new NoteSpec("N", "T", Side.TOP))
        .edge(EdgeSpec.of("1", "T", "U").withHint(Hint.UP)).edge(EdgeSpec.of("2", "T", "V")).build();
    LayoutResult r = run(g);
    Box n = r.nodes().get("N");
    Box t = r.nodes().get("T");
    // the pointer runs from the note to the target; with the note above, the drawn box ends at the target's top
    Box drawn = new Box(n.x(), n.y(), n.width(), Math.max(n.height(), t.y() - n.y() + 0.2));
    for (EdgeRoute e : r.edges().values()) {
      // the drawn curve, not its control polygon (path() holds Bezier control points)
      double[] p = e.sampled(20);
      for (int i = 0; i + 1 < p.length; i += 2) {
        double x = p[i];
        double y = p[i + 1];
        assertTrue(!drawn.inflate(-2).containsPoint(x, y), "edge " + e.id() + " crosses the note at " + x + "," + y);
      }
    }
  }

  private static LayoutGraph.Builder three() {
    return LayoutGraph.builder().node("X", WA, 48).node("Y", WA, 48).node("Z", WA, 48);
  }

  @Test
  void oneSearchOverAllLinksBreaksTheCycle() { // LAY-50/tr-c-XYZ: X -r-> Y, Y -r-> Z, Z -d-> X: the length-1 link is reversed
    LayoutGraph g = three().edge(new EdgeSpec("e1", "X", "Y", 0, Hint.RIGHT, false, null, null, null, 0, 0))
        .edge(new EdgeSpec("e2", "Y", "Z", 0, Hint.RIGHT, false, null, null, null, 0, 0))
        .edge(new EdgeSpec("e3", "Z", "X", 1, Hint.DOWN, false, null, null, null, 0, 0)).build();
    LayoutResult r = run(g, LayoutOptions.defaults().withLongestPair(true));
    assertEquals(0, r.rank("X"));
    assertEquals(1, r.rank("Y"));
    assertEquals(1, r.rank("Z"));
  }

  @Test
  void rootsAreVisitedInCreationOrder() { // LAY-50/cy-c-created-C-first: the root changes which edge of a cycle is reversed
    // A - B (flat), B --> C, C --> A: from A the closing edge C --> A is the back edge, so C is below B
    LayoutGraph g = LayoutGraph.builder().node("A", WA, 48).node("B", WA, 48).node("C", WA, 48)
        .edge(EdgeSpec.of("e1", "A", "B").withMinLength(0)).edge(EdgeSpec.of("e2", "B", "C"))
        .edge(EdgeSpec.of("e3", "C", "A")).build();
    LayoutResult r = run(g, LayoutOptions.defaults().withLongestPair(true));
    assertEquals(r.rank("A"), r.rank("B"));
    assertEquals(r.rank("A") + 1, r.rank("C"));
    LayoutGraph first = LayoutGraph.builder().node("C", WA, 48).node("A", WA, 48).node("B", WA, 48)
        .edge(EdgeSpec.of("e1", "A", "B").withMinLength(0)).edge(EdgeSpec.of("e2", "B", "C"))
        .edge(EdgeSpec.of("e3", "C", "A")).build();
    LayoutResult r2 = run(first, LayoutOptions.defaults().withLongestPair(true));
    assertEquals(r2.rank("A"), r2.rank("B"));
    assertEquals(r2.rank("C") + 1, r2.rank("A"));
  }

  @Test
  void parallelLinksOfAPairCollapseToTheLongestInDescriptionAndFlatInClass() { // LAY-50/h1-b-right-up, pt-class, pt-agent
    LayoutGraph g = LayoutGraph.builder().node("A", WA, 48).node("B", WA, 48)
        .edge(new EdgeSpec("e1", "A", "B", 0, Hint.RIGHT, false, null, null, null, 0, 0))
        .edge(new EdgeSpec("e2", "A", "B", 1, Hint.UP, false, null, null, null, 0, 0)).build();
    LayoutResult description = run(g, LayoutOptions.defaults().withLongestPair(true));
    assertEquals(description.rank("A") + 1, description.rank("B"));
    LayoutResult clazz = run(g, LayoutOptions.defaults());
    assertEquals(clazz.rank("A"), clazz.rank("B"));
  }

  @Test
  void bracedEmptyContainersAreSiblingsOnOneRankNotGridCells() { // graph-layout.md 20.1 (C1)
    LayoutGraph.Builder plain = LayoutGraph.builder();
    LayoutGraph.Builder solo = LayoutGraph.builder();
    for (String id : new String[] {"A", "B", "C"}) {
      plain.node(NodeSpec.of(id, WA, 48));
      solo.node(NodeSpec.of(id, WA, 48).asSolo());
    }
    LayoutResult p = run(plain.build());
    LayoutResult q = run(solo.build());
    assertTrue(p.nodes().get("A").y() != p.nodes().get("C").y() || p.nodes().get("A").y() != p.nodes().get("B").y(),
        "three plain unlinked nodes wrap into a grid");
    assertEquals(q.nodes().get("A").y(), q.nodes().get("B").y(), 1e-9);
    assertEquals(q.nodes().get("A").y(), q.nodes().get("C").y(), 1e-9);
  }

  @Test
  void aLinkThatEndsAtAClusterAddsTheAnchorLeftOfItsMembers() { // graph-layout.md 20.2 (C2): 16 wide, then nodesep
    LayoutGraph.Builder plain = LayoutGraph.builder().node("R", WA, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", WA, 48).inCluster("P"));
    LayoutResult none = run(plain.build());
    LayoutResult head = run(plain.edge(EdgeSpec.of("e", "R", "P")).build());
    double before = none.nodes().get("A").x() - none.clusters().get("P").x();
    double after = head.nodes().get("A").x() - head.clusters().get("P").x();
    assertEquals(16 + 18, after - before, 1e-9);
    LayoutGraph member = LayoutGraph.builder().node("R", WA, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", WA, 48).inCluster("P")).edge(EdgeSpec.of("e", "R", "A")).build();
    LayoutResult m = run(member);
    assertEquals(before, m.nodes().get("A").x() - m.clusters().get("P").x(), 1e-9);
  }

  @Test
  void aSegmentWithAttachOffsetsIsStraightAtTheOffsets() { // the member offset of graph-layout.md 20.2, in Positioning
    // two layers: u above, w below; w is a column vertex whose attach point is 30 right of its reference x
    Layers g = new Layers(2);
    int u = g.add(0, 0, 20, 20);
    int w = g.add(1, 1, 50, 50);
    g.edge(u, w, 0, 30);
    g.freeze();
    g.setOrder(new int[][] {{u}, {w}});
    double[] x = Positioning.run(g, (a, b) -> 10, new Deadline(java.time.Duration.ofSeconds(5)));
    assertEquals(x[w] + 30, x[u], 0.011);
  }

  @Test
  void anOutsideNodeIsCentredOverTheMemberItReaches() { // LAY-40/anchor-member-out: R --> A, A beside B in a package
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", WA, 48).inCluster("P")).node(NodeSpec.of("B", WB, 48).inCluster("P"))
        .node("R", 40.853, 48).edge(EdgeSpec.of("1", "R", "A")).edge(EdgeSpec.of("2", "A", "B").withMinLength(0))
        .build();
    LayoutResult r = run(g);
    assertEquals(r.nodes().get("A").centerX(), r.nodes().get("R").centerX(), 1.0);
  }

  @Test
  void anOutsideNodeIsCentredOverTheClusterAnchor() { // LAY-40/anchor-head: R --> P, the anchor is 24 from the box edge
    LayoutGraph g = LayoutGraph.builder().cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", WA, 48).inCluster("P")).node(NodeSpec.of("B", WB, 48).inCluster("P"))
        .node("R", 40.853, 48).edge(EdgeSpec.of("1", "R", "P")).build();
    LayoutResult r = run(g);
    assertEquals(r.clusters().get("P").x() + 24, r.nodes().get("R").centerX(), 1.0);
  }

  @Test
  void aReversedCrossClusterLinkKeepsTheDistanceOfItsMembers() { // decision 1367: R first, P holds A --> B
    // B --> R closes the cycle R --> A --> B --> R and is reversed: with B one rank into P it asks R at most the
    // rank of B's row, not two below it, so R --> A keeps A one rank below R
    LayoutGraph g = LayoutGraph.builder().node("R", 40, 48).cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", WA, 48).inCluster("P")).node(NodeSpec.of("B", WB, 48).inCluster("P"))
        .edge(EdgeSpec.of("1", "A", "B")).edge(EdgeSpec.of("2", "R", "A")).edge(EdgeSpec.of("3", "B", "R")).build();
    LayoutResult r = run(g);
    Box rr = r.nodes().get("R");
    Box a = r.nodes().get("A");
    Box b = r.nodes().get("B");
    assertTrue(a.y() > rr.y(), "A below R");
    assertTrue(b.y() > a.y(), "B below A");
    // one rank: the gap from R to A is less than the rank pitch of A to B (with the old sign A sat a rank lower:
    // 88 against a pitch of 84)
    assertTrue(a.y() - rr.bottom() < b.y() - a.y(), rr + " " + a + " " + b);
  }
}
