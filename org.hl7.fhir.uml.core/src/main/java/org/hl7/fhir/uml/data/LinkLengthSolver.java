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

import java.util.Arrays;
import org.hl7.fhir.uml.layout.LayoutClock;

/**
 * Finds the positions that minimise the total length of the links of a layered drawing: minimise
 * {@code sum |y[v] - y[u] - d|} over the links, subject to {@code y[j] - y[i] >= gap} for boxes that follow each other
 * in a column. This is the dual of a minimum-cost circulation: flows of at most one unit on the links and unbounded
 * flows on the column constraints, cancelled along negative cycles until none is left; the positions are potentials of
 * the final residual graph. Among the equally good positions the middle of the two extremes is returned, which centres
 * a box that has several equally good places.
 *
 * <p>
 * The work is bounded by a node count and a deadline; when either is exceeded {@link #solve} returns null and the
 * caller falls back to a heuristic.
 */
final class LinkLengthSolver {

  /** Most boxes the exact solution is tried for. */
  static final int MAX_NODES = 400;

  private static final double EPS = 1e-9;

  private final int n;
  private int arcs;
  private int[] from;
  private int[] to;
  private double[] cost;
  private double[] cap; // residual capacity
  private int[] pair; // index of the reverse arc

  private LinkLengthSolver(int nodes, int maxArcs) {
    this.n = nodes;
    this.from = new int[maxArcs];
    this.to = new int[maxArcs];
    this.cost = new double[maxArcs];
    this.cap = new double[maxArcs];
    this.pair = new int[maxArcs];
  }

  /**
   * @param nodes number of boxes
   * @param linkFrom parent of each link
   * @param linkTo child of each link
   * @param linkD each link wants {@code y[child] - y[parent] = d}
   * @param gapFrom upper box of each column constraint
   * @param gapTo lower box
   * @param gap the least distance between them
   * @param deadlineNanos {@link System#nanoTime()} value after which to give up
   * @return the positions, or null when the problem is too large or took too long
   */
  static double[] solve(int nodes, int[] linkFrom, int[] linkTo, double[] linkD, double[] linkW, int[] gapFrom,
      int[] gapTo, double[] gap, long deadlineNanos) {
    if (nodes > MAX_NODES || nodes == 0) {
      return nodes == 0 ? new double[0] : null;
    }
    LinkLengthSolver s = new LinkLengthSolver(nodes, 2 * (linkFrom.length + gapFrom.length));
    for (int e = 0; e < linkFrom.length; e++) {
      // flow in [-1, 1]: forward residual 1 at cost -d, backward residual 1 at cost +d
      s.add(linkFrom[e], linkTo[e], -linkD[e], linkW[e], linkD[e], linkW[e]);
    }
    for (int e = 0; e < gapFrom.length; e++) {
      s.add(gapFrom[e], gapTo[e], -gap[e], Double.POSITIVE_INFINITY, gap[e], 0);
    }
    if (!s.cancelCycles(deadlineNanos)) {
      return null;
    }
    double[] lo = s.potentials(false);
    double[] hi = s.potentials(true);
    double[] y = new double[nodes];
    for (int i = 0; i < nodes; i++) {
      y[i] = -(lo[i] + hi[i]) / 2;
    }
    return y;
  }

  private void add(int u, int v, double fwdCost, double fwdCap, double backCost, double backCap) {
    from[arcs] = u;
    to[arcs] = v;
    cost[arcs] = fwdCost;
    cap[arcs] = fwdCap;
    pair[arcs] = arcs + 1;
    from[arcs + 1] = v;
    to[arcs + 1] = u;
    cost[arcs + 1] = backCost;
    cap[arcs + 1] = backCap;
    pair[arcs + 1] = arcs;
    arcs += 2;
  }

  /** Pushes flow around negative cycles of the residual graph until there are none; false on timeout. */
  private boolean cancelCycles(long deadline) {
    double[] dist = new double[n];
    int[] pred = new int[n];
    int guard = 0;
    while (true) {
      if (LayoutClock.passed(deadline) || ++guard > 200_000) {
        return false;
      }
      Arrays.fill(dist, 0);
      Arrays.fill(pred, -1);
      int changed = -1;
      for (int pass = 0; pass < n; pass++) {
        changed = -1;
        for (int a = 0; a < arcs; a++) {
          if (cap[a] > EPS && dist[from[a]] + cost[a] < dist[to[a]] - EPS) {
            dist[to[a]] = dist[from[a]] + cost[a];
            pred[to[a]] = a;
            changed = to[a];
          }
        }
        if (changed < 0) {
          break;
        }
      }
      if (changed < 0) {
        return true;
      }
      int x = changed;
      for (int i = 0; i < n; i++) {
        x = from[pred[x]]; // walk back until surely inside the cycle
      }
      double push = Double.POSITIVE_INFINITY;
      int y = x;
      do {
        push = Math.min(push, cap[pred[y]]);
        y = from[pred[y]];
      } while (y != x);
      if (Double.isInfinite(push)) {
        return false;
      }
      y = x;
      do {
        int a = pred[y];
        cap[a] -= push;
        cap[pair[a]] += push;
        y = from[a];
      } while (y != x);
    }
  }

  /**
   * Potentials of the final residual graph: shortest distances from a virtual source (smallest), or the negated
   * shortest distances to a virtual sink (largest).
   */
  private double[] potentials(boolean towardsSink) {
    double[] d = new double[n];
    for (int pass = 0; pass <= n; pass++) {
      boolean any = false;
      for (int a = 0; a < arcs; a++) {
        if (cap[a] <= EPS) {
          continue;
        }
        if (towardsSink) {
          if (d[to[a]] + cost[a] < d[from[a]] - EPS) {
            d[from[a]] = d[to[a]] + cost[a];
            any = true;
          }
        } else if (d[from[a]] + cost[a] < d[to[a]] - EPS) {
          d[to[a]] = d[from[a]] + cost[a];
          any = true;
        }
      }
      if (!any) {
        break;
      }
    }
    if (towardsSink) {
      for (int i = 0; i < n; i++) {
        d[i] = -d[i];
      }
    }
    return d;
  }
}
