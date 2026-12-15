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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Graph-layout spec 16.3.1, measured relative to the laid-out boxes. */
class FlatParallelEdgesTest {
  private static final double EPS = 1e-6;
  private static final LayoutOptions DEFAULT = LayoutOptions.defaults();

  @Test
  void outerLinksStayPutAndIntermediateLinksFillTheFan() {
    for (int n : new int[] {2, 3, 11}) {
      LayoutGraph.Builder graph = LayoutGraph.builder().node("A", 41.4, 48).node("B", 41.4, 48);
      for (int i = 0; i < n; i++) {
        graph.edge(flat("e" + i));
      }
      LayoutResult r = layOut(graph, DEFAULT);
      Box left = r.nodes().get("A");
      Box right = r.nodes().get("B");
      double centre = left.centerY();
      double expectedOuter = curveY(left, right, left.x() + Math.round(left.width()), 24) - centre;
      for (int i = 0; i < n; i++) {
        EdgeRoute edge = r.edges().get("e" + i);
        assertEquals(4, edge.path().size());
        assertEquals(left.x() + Math.round(left.width()), edge.tailPoint().x(), EPS);
        double expected = centre + expectedOuter * (1 - 2 * i / (n - 1.0));
        assertEquals(expected, edge.tailPoint().y(), EPS);
        assertEquals(expected, edge.headPoint().y(), EPS);
      }
      if (n % 2 == 1) {
        EdgeRoute middle = r.edges().get("e" + n / 2);
        assertTrue(middle.path().stream().allMatch(p -> p.y() == centre));
      }
    }
  }

  @Test
  void oppositeDirectionsAndHiddenAndAbsorbedLinksShareTheOrder() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 50, 48).node("B", 50, 48)
        .edge(EdgeSpec.of("reverse", "B", "A").withHint(Hint.LEFT).withInsets(0, 5))
        .edge(flat("hidden").withHidden(true))
        .edge(EdgeSpec.of("absorbed", "A", "B")), DEFAULT);
    Box left = r.nodes().get("A");
    Box right = r.nodes().get("B");
    EdgeRoute reverse = r.edges().get("reverse");
    EdgeRoute absorbed = r.edges().get("absorbed");
    assertTrue(r.edges().get("hidden").path().isEmpty());
    assertEquals(left.right(), reverse.headPoint().x(), EPS);
    assertEquals(curveY(left, right, left.right(), 24), reverse.headPoint().y(), EPS);
    assertEquals(curveY(left, right, left.right(), -24), absorbed.tailPoint().y(), EPS);
    var drawn = reverse.drawingPath(true);
    assertTrue(drawn.get(0).x() < drawn.get(3).x());
    assertEquals(5, Math.hypot(drawn.get(0).x() - reverse.headPoint().x(),
        drawn.get(0).y() - reverse.headPoint().y()), EPS);
    assertEquals(reverse.tailPoint(), drawn.get(3));
    double t = left.width() / (2 * (right.centerX() - left.centerX()));
    double slope = 3 * (1 - 2 * t) * 24 / (right.centerX() - left.centerX());
    assertEquals(slope, (drawn.get(1).y() - drawn.get(0).y()) / (drawn.get(1).x() - drawn.get(0).x()), EPS);
  }

  @Test
  void tallLeftBoxCanSendLinksToTheBottomAndTopOfTheShortBox() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 41, 154).node("B", 41, 48)
        .edge(flat("bottom")).edge(flat("middle")).edge(flat("top")), DEFAULT);
    Box left = r.nodes().get("A");
    Box right = r.nodes().get("B");
    Coord bottom = r.edges().get("bottom").headPoint();
    Coord top = r.edges().get("top").headPoint();
    assertEquals(right.bottom(), bottom.y(), EPS);
    assertEquals(right.y(), top.y(), EPS);
    assertTrue(bottom.x() > right.x());
    assertEquals(bottom.x(), top.x(), EPS);
    assertEquals(curveY(left, right, bottom.x(), 77), bottom.y(), EPS);
  }

  @Test
  void shortLeftBoxDeterminesBothExtremesEvenWhenTheRightBoxIsTaller() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 40, 48).node("B", 40, 154)
        .edge(flat("bottom")).edge(flat("top")), DEFAULT);
    Box left = r.nodes().get("A");
    Box right = r.nodes().get("B");
    EdgeRoute bottom = r.edges().get("bottom");
    EdgeRoute top = r.edges().get("top");
    assertEquals(curveY(left, right, left.right(), 24), bottom.tailPoint().y(), EPS);
    assertEquals(curveY(left, right, right.x(), 24), bottom.headPoint().y(), EPS);
    assertEquals(curveY(left, right, left.right(), -24), top.tailPoint().y(), EPS);
    assertEquals(curveY(left, right, right.x(), -24), top.headPoint().y(), EPS);
  }

  @Test
  void clippingAndHeadInsetPlaceAllFourCubicPoints() {
    EdgeRoute edge = FlatFan.route(flat("e").withInsets(0, 5),
        new Box(0, 0, 40, 48), new Box(80, 0, 40, 48), false, 24);
    assertNotNull(edge);
    List<Coord> expected = List.of(new Coord(40, 37.5), new Coord(160.0 / 3, 43.5),
        new Coord(62.107058691148, 45.551823589), new Coord(75.440392024481, 39.551823589));
    for (int i = 0; i < expected.size(); i++) {
      assertEquals(expected.get(i).x(), edge.path().get(i).x(), EPS);
      assertEquals(expected.get(i).y(), edge.path().get(i).y(), EPS);
    }
  }

  @Test
  void onePixelGapKeepsDistinctCrossingsAndDrawsBackwardsStubs() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 41, 48).node("B", 41, 48)
        .edge(flat("bottom").withInsets(0, 5)).edge(flat("top").withInsets(0, 5)), DEFAULT.withNodeSep(1));
    EdgeRoute bottom = r.edges().get("bottom");
    EdgeRoute top = r.edges().get("top");
    assertEquals(r.nodes().get("A").right(), bottom.tailPoint().x(), EPS);
    assertEquals(r.nodes().get("B").x(), bottom.headPoint().x(), EPS);
    assertTrue(bottom.tailPoint().y() - top.tailPoint().y() > 35);
    assertTrue(bottom.headPoint().y() - top.headPoint().y() > 35);
    // /x, relative to the left slot's right edge (47) and the common centre line (36).
    List<Coord> reference = List.of(new Coord(0.172, 17.996), new Coord(0.394, 18.002),
        new Coord(-4.382, 18.140), new Coord(-4.160, 18.133));
    for (EdgeRoute edge : List.of(bottom, top)) {
      List<Coord> path = edge.path();
      assertEquals(4, path.size());
      assertEquals(edge.tailPoint(), path.get(0));
      assertTrue(path.get(0).x() > path.get(3).x());
      for (int i = 0; i < path.size(); i++) {
        assertEquals(reference.get(i).x(), path.get(i).x() - r.nodes().get("A").right(), 0.18);
        assertEquals(reference.get(i).y(), Math.abs(path.get(i).y() - r.nodes().get("A").centerY()), 0.18);
      }
      assertEquals(1.0 / 3, path.get(1).x() - path.get(0).x(), EPS);
      assertEquals(1.0 / 3, path.get(3).x() - path.get(2).x(), EPS);
      assertEquals(5, Math.hypot(path.get(3).x() - edge.headPoint().x(),
          path.get(3).y() - edge.headPoint().y()), EPS);
    }
  }

  @Test
  void leftToRightFanUsesTheRoundedWidthOfTheLowerBox() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 40, 48).node("B", 190.4, 48)
        .edge(flat("right")).edge(flat("middle")).edge(flat("left")),
        DEFAULT.withDirection(Direction.LEFT_TO_RIGHT));
    Box upper = r.nodes().get("A");
    Box lower = r.nodes().get("B");
    double x = lower.x() + Math.round(lower.width()) / 2.0;
    double t = (lower.y() - upper.centerY()) / (lower.centerY() - upper.centerY());
    double spread = 3 * t * (1 - t) * Math.round(lower.width()) / 2.0;
    EdgeRoute right = r.edges().get("right");
    EdgeRoute middle = r.edges().get("middle");
    EdgeRoute left = r.edges().get("left");
    assertEquals(lower.y(), right.headPoint().y(), EPS);
    assertEquals(x + spread, right.headPoint().x(), EPS);
    assertEquals(x, middle.headPoint().x(), EPS);
    assertEquals(x - spread, left.headPoint().x(), EPS);
    assertEquals(upper.right(), right.tailPoint().x(), EPS);
    assertTrue(right.path().get(0).y() < right.path().get(3).y());
  }

  @Test
  void labelledLinkKeepsItsExistingStraightRoute() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48)
        .edge(flat("unlabelled")).edge(flat("labelled").withLabel(new Size(30, 15))), DEFAULT);
    EdgeRoute labelled = r.edges().get("labelled");
    assertEquals(r.nodes().get("A").centerY(), labelled.tailPoint().y(), EPS);
    assertTrue(labelled.path().stream().allMatch(p -> p.y() == labelled.tailPoint().y()));
    assertNotNull(labelled.label());
  }

  @Test
  void flatPairSpanningANodeStillTakesArcsAboveTheRank() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48).node("C", 40, 48)
        .edge(flat("ab")).edge(EdgeSpec.of("bc", "B", "C").withHint(Hint.RIGHT))
        .edge(EdgeSpec.of("outer", "A", "C").withHint(Hint.RIGHT))
        .edge(EdgeSpec.of("inner", "A", "C").withHint(Hint.RIGHT)), DEFAULT);
    Box b = r.nodes().get("B");
    for (String id : new String[] {"outer", "inner"}) {
      var path = r.edges().get(id).path();
      assertTrue(path.size() > 4);
      assertTrue(path.stream().anyMatch(p -> p.y() < b.y()));
    }
  }

  @Test
  void anUnlinkedPackageLeafBetweenTwoTallNodesPreventsTheFan() {
    LayoutResult r = layOut(LayoutGraph.builder().cluster(ClusterSpec.of("P", null))
        .node(NodeSpec.of("A", 41, 154).inCluster("P"))
        .node(NodeSpec.of("C", 42, 48).inCluster("P"))
        .node("B", 41, 154)
        .edge(flat("first").withInsets(0, 5)).edge(flat("second").withInsets(0, 5)), DEFAULT);
    double c = r.nodes().get("C").centerX();
    assertTrue(r.nodes().get("A").right() < c && c < r.nodes().get("B").x());
    assertFalse(r.edges().get("first").flatFan());
    assertFalse(r.edges().get("second").flatFan());
  }

  @Test
  void opposingHintsInATriangleFanOnlyBetweenFinalNeighbours() {
    LayoutGraph.Builder graph = LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48).node("C", 40, 48);
    for (String pair : List.of("AB", "AC", "BC")) {
      String a = pair.substring(0, 1);
      String b = pair.substring(1);
      graph.edge(EdgeSpec.of(a + b, a, b).withHint(Hint.RIGHT));
      graph.edge(EdgeSpec.of(b + a, b, a).withHint(Hint.RIGHT));
    }
    LayoutResult r = layOut(graph, DEFAULT);
    for (String a : List.of("A", "B", "C")) {
      for (String b : List.of("A", "B", "C")) {
        if (!a.equals(b)) {
          boolean adjacent = Math.abs(r.nodes().get(a).centerX() - r.nodes().get(b).centerX()) < 100;
          assertEquals(adjacent, r.edges().get(a + b).flatFan(), a + b);
        }
      }
    }
    assertEquals(4, r.edges().values().stream().filter(EdgeRoute::flatFan).count());
  }

  @Test
  void mixedLinksInATriangleFanOnlyBetweenFinalNeighbours() {
    LayoutGraph.Builder graph = LayoutGraph.builder().node("P", 41, 48).node("A", 41, 48).node("C", 41, 48);
    for (String pair : List.of("PA", "AC", "CP")) {
      String a = pair.substring(0, 1);
      String b = pair.substring(1);
      graph.edge(EdgeSpec.of(pair + "-flat", a, b).withMinLength(0));
      graph.edge(EdgeSpec.of(pair + "-rank", a, b).withInsets(0, 5));
    }
    LayoutResult r = layOut(graph, DEFAULT);
    assertTrue(r.nodes().get("P").right() < r.nodes().get("A").x());
    assertTrue(r.nodes().get("A").right() < r.nodes().get("C").x());
    for (String pair : List.of("PA", "AC")) {
      EdgeRoute flat = r.edges().get(pair + "-flat");
      EdgeRoute rank = r.edges().get(pair + "-rank");
      assertTrue(flat.flatFan(), pair);
      assertTrue(rank.flatFan(), pair);
      assertTrue(flat.tailPoint().y() > rank.tailPoint().y(), pair);
    }
    assertFalse(r.edges().get("CP-flat").flatFan());
    assertFalse(r.edges().get("CP-rank").flatFan());
  }

  @Test
  void adjacentLeavesInDifferentPackagesKeepTheirRoutes() {
    LayoutResult r = layOut(LayoutGraph.builder().cluster(ClusterSpec.of("P", null)).cluster(ClusterSpec.of("Q", null))
        .node(NodeSpec.of("A", 41, 48).inCluster("P")).node(NodeSpec.of("B", 41, 48).inCluster("Q"))
        .edge(flat("first").withInsets(0, 5)).edge(flat("second").withInsets(0, 5)), DEFAULT);
    assertTrue(r.nodes().get("A").right() < r.nodes().get("B").x());
    assertEquals(r.nodes().get("A").centerY(), r.nodes().get("B").centerY(), EPS);
    assertFalse(r.edges().get("first").flatFan());
    assertEquals(r.edges().get("first").path(), r.edges().get("second").path());
  }

  @Test
  void invalidOrDegenerateSlotsAndOffsetsCannotProduceFanCoordinates() {
    Box good = new Box(60, 0, 40, 48);
    for (Box invalid : List.of(new Box(Double.NaN, 0, 40, 48), new Box(0, Double.POSITIVE_INFINITY, 40, 48),
        new Box(0, 0, 0.49, 48), new Box(0, 0, 40, 0.49), new Box(0, 0, Double.NaN, 48))) {
      assertNull(NodeSpec.of("A", 40, 48).withFlatFanBox(invalid).flatFanBox());
      assertNull(FlatFan.route(flat("bad"), invalid, good, false, 24));
    }
    assertNull(FlatFan.route(flat("bad"), new Box(0, 0, 40, 48), good, false, Double.NEGATIVE_INFINITY));
  }

  @Test
  void crossRankParallelLinksStillSpreadAroundTheirRankWaypoints() {
    LayoutResult r = layOut(LayoutGraph.builder().node("A", 40, 48).node("B", 40, 48)
        .edge(EdgeSpec.of("left", "A", "B")).edge(EdgeSpec.of("right", "A", "B")), DEFAULT);
    double x = r.nodes().get("A").centerX();
    for (String id : new String[] {"left", "right"}) {
      var path = r.edges().get(id).path();
      assertEquals(7, path.size());
      assertEquals(6.15, Math.abs(path.get(3).x() - x), 0.2);
    }
    assertTrue(r.edges().get("left").path().get(3).x() < r.edges().get("right").path().get(3).x());
  }

  private static double curveY(Box left, Box right, double x, double offset) {
    double start = left.x() + Math.round(left.width()) / 2.0;
    double end = right.x() + Math.round(right.width()) / 2.0;
    double t = (x - start) / (end - start);
    return left.y() + Math.round(left.height()) / 2.0 + 3 * t * (1 - t) * offset;
  }

  private static EdgeSpec flat(String id) {
    return EdgeSpec.of(id, "A", "B").withHint(Hint.RIGHT);
  }

  private static LayoutResult layOut(LayoutGraph.Builder graph, LayoutOptions options) {
    return new LayeredLayoutEngine().layout(graph.build(), options);
  }
}
