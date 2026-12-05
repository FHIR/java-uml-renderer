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
package org.hl7.fhir.uml.conformance.graph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.hl7.fhir.uml.conformance.svg.Box;

/**
 * The graph-family layout invariants of graph-layout.md section 13 (I1 to I12, without I11 which holds by
 * construction), judged the way decision 0003 accepts: a violation in our drawing counts only if the official drawing
 * does not have the same one ({@link #newViolations}). Constraints from the source (I2 to I5) are required of ours only
 * where the official output satisfies them.
 *
 * <p>Tolerances (section 14, item 7): overlap 1, same rank 6 along the rank axis, node gap floor 17, canvas area 0.6 to
 * 1.6, edge-through-node against the box shrunk by 2, label-over-node with 1 of slack.
 */
public final class GraphInvariants {

  public static final double OVERLAP = 1;
  public static final double SAME_RANK = 6;
  public static final double GAP_FLOOR = 17;
  public static final double AREA_MIN = 0.6;
  public static final double AREA_MAX = 1.6;
  private static final double DIRECTION_MARGIN = 1.3;

  private GraphInvariants() {}

  /** All violations of one drawing, each named by invariant and objects (so two drawings can be compared). */
  public static Set<String> violations(GraphDrawing d, List<Constraint> constraints, boolean ltr) {
    Set<String> v = new TreeSet<>();
    // I2 to I4: source constraints
    for (Constraint c : constraints) {
      Box a = d.nodes.get(c.from());
      Box b = d.nodes.get(c.to());
      if (a == null || b == null) {
        continue;
      }
      double da = along(b, ltr) - along(a, ltr);
      double dc = across(b, ltr) - across(a, ltr);
      String name = c.from() + " -> " + c.to();
      switch (c.kind()) {
        case UP -> add(v, da < -1, "I2 hint up " + name);
        case DOWN -> add(v, da > 1, "I2 hint down " + name);
        case LEFT -> add(v, dc < -1, "I2 hint left " + name);
        case RIGHT -> add(v, dc > 1, "I2 hint right " + name);
        case SAME_RANK -> add(v, Math.abs(da) <= SAME_RANK, "I3 same rank " + name);
        case FORWARD -> add(v, da > 1, "I4 forward " + name);
      }
    }
    List<String> names = new ArrayList<>(d.nodes.keySet());
    // I6 overlaps, I10 same-rank gap
    for (int i = 0; i < names.size(); i++) {
      for (int j = i + 1; j < names.size(); j++) {
        Box a = d.nodes.get(names.get(i));
        Box b = d.nodes.get(names.get(j));
        String pair = pair(names.get(i), names.get(j));
        if (a.overlaps(b, OVERLAP)) {
          v.add("I6 overlap " + pair);
          continue;
        }
        if (Math.abs(along(a, ltr) - along(b, ltr)) <= SAME_RANK) {
          double gap = ltr ? Math.max(a.y(), b.y()) - Math.min(a.bottom(), b.bottom())
              : Math.max(a.x(), b.x()) - Math.min(a.right(), b.right());
          if (gap >= 0 && gap < d.gapFloor * d.unit) {
            v.add("I10 gap " + pair);
          }
        }
      }
    }
    // I7 containment by qualified name
    for (Map.Entry<String, Box> n : d.nodes.entrySet()) {
      for (Map.Entry<String, Box> c : d.clusters.entrySet()) {
        boolean member = isWithin(n.getKey(), c.getKey());
        if (member && !c.getValue().contains(n.getValue(), 0.5)) {
          v.add("I7 outside its cluster " + n.getKey() + " / " + c.getKey());
        } else if (!member && c.getValue().overlaps(n.getValue(), OVERLAP)) {
          v.add("I7 inside a foreign cluster " + n.getKey() + " / " + c.getKey());
        }
      }
    }
    List<String> cl = new ArrayList<>(d.clusters.keySet());
    for (int i = 0; i < cl.size(); i++) {
      for (int j = 0; j < cl.size(); j++) {
        if (i == j) {
          continue;
        }
        Box a = d.clusters.get(cl.get(i));
        Box b = d.clusters.get(cl.get(j));
        if (isWithin(cl.get(i), cl.get(j))) {
          add(v, b.contains(a, 0.5), "I7 cluster outside its parent " + cl.get(i) + " / " + cl.get(j));
        } else if (i < j && !isWithin(cl.get(j), cl.get(i)) && a.overlaps(b, OVERLAP)) {
          v.add("I7 clusters overlap " + pair(cl.get(i), cl.get(j)));
        }
      }
    }
    // I8 edges through nodes, I9 labels over nodes
    for (GraphDrawing.Link l : d.links) {
      for (Map.Entry<String, Box> n : d.nodes.entrySet()) {
        if (n.getKey().equals(l.from()) || n.getKey().equals(l.to())) {
          continue;
        }
        Box b = n.getValue();
        Box inner = new Box(b.x() + 2, b.y() + 2, b.w() - 4, b.h() - 4);
        if (inner.w() <= 0 || inner.h() <= 0) {
          continue;
        }
        if (crosses(l.poly(), inner)) {
          v.add("I8 edge " + l.from() + " -> " + l.to() + " through " + n.getKey());
        }
        for (Box t : l.labels()) {
          if (t.overlaps(inner, 1.0)) {
            v.add("I9 label of " + l.from() + " -> " + l.to() + " over " + n.getKey());
            break;
          }
        }
      }
    }
    return v;
  }

  /**
   * Violations of ours that the official drawing does not have, plus the comparative invariants: I1 main direction
   * (only when the official is clearly one way), I5 rank distance of long edges, I12 canvas area.
   */
  public static List<String> newViolations(GraphDrawing official, GraphDrawing ours, List<Constraint> constraints,
      boolean ltr) {
    List<String> out = new ArrayList<>();
    Set<String> off = violations(official, constraints, ltr);
    for (String s : violations(ours, constraints, ltr)) {
      if (!off.contains(s)) {
        out.add(s);
      }
    }
    double bo = bias(official);
    double bu = bias(ours);
    if ((bo > DIRECTION_MARGIN && bu < 1 / DIRECTION_MARGIN) || (bo < 1 / DIRECTION_MARGIN && bu > DIRECTION_MARGIN)) {
      out.add(String.format(Locale.ROOT, "I1 main direction (bias official %.2f, ours %.2f)", bo, bu));
    }
    Map<String, Integer> ro = ranks(official, ltr);
    Map<String, Integer> ru = ranks(ours, ltr);
    for (Constraint c : constraints) {
      if (c.kind() != Constraint.Kind.FORWARD || c.length() < 2) {
        continue;
      }
      Integer a0 = ro.get(c.from());
      Integer b0 = ro.get(c.to());
      Integer a1 = ru.get(c.from());
      Integer b1 = ru.get(c.to());
      if (a0 == null || b0 == null || a1 == null || b1 == null) {
        continue;
      }
      int want = Math.min(c.length(), b0 - a0);
      if (want >= 2 && b1 - a1 < want) {
        out.add("I5 rank distance " + c.from() + " -> " + c.to() + " (official " + (b0 - a0) + ", ours " + (b1 - a1)
            + ")");
      }
    }
    double area = official.width * official.height;
    if (area > 0) {
      double ratio = ours.width * ours.height / area;
      if (ratio < AREA_MIN || ratio > AREA_MAX) {
        out.add(String.format(Locale.ROOT, "I12 canvas area ratio %.2f", ratio));
      }
    }
    return out;
  }

  /** Rank index per node: node centres along the rank axis, merged when closer than {@link #SAME_RANK}. */
  public static Map<String, Integer> ranks(GraphDrawing d, boolean ltr) {
    List<String> names = new ArrayList<>(d.nodes.keySet());
    double[] a = new double[names.size()];
    Integer[] idx = new Integer[names.size()];
    for (int i = 0; i < a.length; i++) {
      a[i] = along(d.nodes.get(names.get(i)), ltr);
      idx[i] = i;
    }
    Arrays.sort(idx, (x, y) -> Double.compare(a[x], a[y]));
    Map<String, Integer> out = new TreeMap<>();
    int rank = -1;
    double last = Double.NEGATIVE_INFINITY;
    for (int i : idx) {
      if (a[i] - last > SAME_RANK) {
        rank++;
      }
      last = a[i];
      out.put(names.get(i), rank);
    }
    return out;
  }

  /** Total absolute centre-to-centre displacement over links with two known endpoints. */
  public record DirectionEvidence(int links, double horizontal, double vertical) {
    public double bias() {
      return vertical == 0 ? (horizontal == 0 ? 1 : 100) : horizontal / vertical;
    }
  }

  public static DirectionEvidence directionEvidence(GraphDrawing d) {
    int links = 0;
    double sx = 0;
    double sy = 0;
    for (GraphDrawing.Link l : d.links) {
      Box a = d.nodes.get(l.from());
      Box b = d.nodes.get(l.to());
      if (a == null || b == null) {
        continue;
      }
      links++;
      sx += Math.abs(a.cx() - b.cx());
      sy += Math.abs(a.cy() - b.cy());
    }
    return new DirectionEvidence(links, sx, sy);
  }

  /** Horizontal over vertical extent of the links' end centres. */
  public static double bias(GraphDrawing d) {
    return directionEvidence(d).bias();
  }

  private static double along(Box b, boolean ltr) {
    return ltr ? b.cx() : b.cy();
  }

  private static double across(Box b, boolean ltr) {
    return ltr ? b.cy() : b.cx();
  }

  private static void add(Set<String> v, boolean ok, String what) {
    if (!ok) {
      v.add(what);
    }
  }

  private static String pair(String a, String b) {
    return a.compareTo(b) < 0 ? a + " / " + b : b + " / " + a;
  }

  /** True when {@code name} (a node or cluster) lies inside cluster {@code cluster} by qualified name. */
  static boolean isWithin(String name, String cluster) {
    String c = GraphDrawing.containerOf(name);
    while (c != null) {
      if (c.equals(cluster)) {
        return true;
      }
      c = GraphDrawing.containerOf(c);
    }
    return false;
  }

  /** True when any segment of the polyline passes through the interior of the box (Liang-Barsky). */
  static boolean crosses(double[] p, Box b) {
    for (int i = 0; i + 3 < p.length; i += 2) {
      if (segmentHits(p[i], p[i + 1], p[i + 2], p[i + 3], b)) {
        return true;
      }
    }
    return false;
  }

  private static boolean segmentHits(double x0, double y0, double x1, double y1, Box b) {
    double t0 = 0;
    double t1 = 1;
    double dx = x1 - x0;
    double dy = y1 - y0;
    double[] pp = {-dx, dx, -dy, dy};
    double[] qq = {x0 - b.x(), b.right() - x0, y0 - b.y(), b.bottom() - y0};
    for (int i = 0; i < 4; i++) {
      if (pp[i] == 0) {
        if (qq[i] < 0) {
          return false;
        }
      } else {
        double t = qq[i] / pp[i];
        if (pp[i] < 0) {
          t0 = Math.max(t0, t);
        } else {
          t1 = Math.min(t1, t);
        }
        if (t0 > t1) {
          return false;
        }
      }
    }
    return true;
  }
}
