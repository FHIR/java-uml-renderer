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

/**
 * Vertex order within layers (crossing reduction), after Gansner et al. 1993 section 3 and Sugiyama et al. 1981:
 * an initial depth-first order that follows declaration and edge order, then alternating downward and upward
 * barycenter sweeps with an adjacent-exchange (transpose) pass, keeping the best order seen. Ordering works on units,
 * so forced same-rank chains stay contiguous. Crossings are counted with the accumulator method of Barth, Jünger and
 * Mutzel (2002). Sorting is stable, so ties keep the current (declaration-derived) order.
 */
final class Ordering {

  private final Layers g;
  private final Deadline deadline;
  private final List<IntList> unitOrder = new ArrayList<>();

  private Ordering(Layers g, Deadline deadline) {
    this.g = g;
    this.deadline = deadline;
  }

  /** Orders the layers of {@code g} in place ({@link Layers#setOrder}). Returns false if cut short. */
  static boolean run(Layers g, Deadline deadline, int maxIterations) {
    Ordering o = new Ordering(g, deadline);
    o.initial();
    return o.sweep(maxIterations);
  }

  private void initial() {
    int n = g.size();
    for (int l = 0; l < g.layerCount; l++) {
      unitOrder.add(new IntList());
    }
    boolean[] placed = new boolean[g.units.size()];
    boolean[] seen = new boolean[n];
    int[] stack = new int[Math.max(1, totalDegree() + n)];
    for (int pass = 0; pass < 3; pass++) {
      for (int s = 0; s < n; s++) {
        boolean start = pass == 0 ? !g.dummy(s) && g.ups[s].length == 0 : pass == 1 ? !g.dummy(s) : true;
        if (seen[s] || !start) {
          continue;
        }
        int sp = 0;
        stack[sp++] = s;
        while (sp > 0) {
          int v = stack[--sp];
          if (seen[v]) {
            continue;
          }
          seen[v] = true;
          int u = g.unit[v];
          if (!placed[u]) {
            placed[u] = true;
            unitOrder.get(g.layer[v]).add(u);
          }
          int[] d = g.downs[v];
          for (int k = d.length - 1; k >= 0; k--) {
            if (!seen[d[k]] && sp < stack.length) {
              stack[sp++] = d[k];
            }
          }
        }
      }
    }
    apply();
  }

  private int totalDegree() {
    int t = 0;
    for (int[] d : g.downs) {
      t += d.length;
    }
    return t;
  }

  /** Writes the unit order into the vertex order and positions. */
  private void apply() {
    int[][] order = new int[g.layerCount][];
    for (int l = 0; l < g.layerCount; l++) {
      IntList us = unitOrder.get(l);
      IntList vs = new IntList();
      for (int i = 0; i < us.size(); i++) {
        IntList m = g.units.get(us.get(i));
        for (int k = 0; k < m.size(); k++) {
          vs.add(m.get(k));
        }
      }
      order[l] = vs.toArray();
    }
    g.setOrder(order);
  }

  private void applyLayer(int l) {
    IntList us = unitOrder.get(l);
    int[] o = g.order[l];
    int p = 0;
    for (int i = 0; i < us.size(); i++) {
      IntList m = g.units.get(us.get(i));
      for (int k = 0; k < m.size(); k++) {
        o[p] = m.get(k);
        g.pos[o[p]] = p;
        p++;
      }
    }
  }

  private boolean sweep(int maxIterations) {
    long best = crossings();
    int[][] bestUnits = snapshot();
    int stale = 0;
    for (int it = 0; it < maxIterations && best > 0; it++) {
      if (deadline.expired()) {
        restore(bestUnits);
        return false;
      }
      boolean downward = it % 2 == 0;
      if (downward) {
        for (int l = 1; l < g.layerCount; l++) {
          barycenter(l, true);
        }
      } else {
        for (int l = g.layerCount - 2; l >= 0; l--) {
          barycenter(l, false);
        }
      }
      transpose();
      long c = crossings();
      if (c < best) {
        best = c;
        bestUnits = snapshot();
        stale = 0;
      } else if (++stale >= 4) {
        break;
      }
    }
    restore(bestUnits);
    return true;
  }

  private int[][] snapshot() {
    int[][] s = new int[g.layerCount][];
    for (int l = 0; l < g.layerCount; l++) {
      s[l] = unitOrder.get(l).toArray();
    }
    return s;
  }

  private void restore(int[][] s) {
    for (int l = 0; l < g.layerCount; l++) {
      IntList us = unitOrder.get(l);
      us.clear();
      for (int u : s[l]) {
        us.add(u);
      }
    }
    apply();
  }

  private void barycenter(int l, boolean fromAbove) {
    IntList us = unitOrder.get(l);
    int k = us.size();
    if (k < 2) {
      return;
    }
    double[] bc = new double[k];
    boolean[] movable = new boolean[k];
    for (int i = 0; i < k; i++) {
      IntList m = g.units.get(us.get(i));
      double sum = 0;
      int cnt = 0;
      for (int j = 0; j < m.size(); j++) {
        int v = m.get(j);
        for (int nb : fromAbove ? g.ups[v] : g.downs[v]) {
          sum += g.pos[nb] - j; // relative to the unit's first member, so a chain is judged as a whole
          cnt++;
        }
      }
      if (cnt > 0) {
        movable[i] = true;
        bc[i] = sum / cnt;
      }
    }
    Integer[] idx = new Integer[k];
    int mc = 0;
    for (int i = 0; i < k; i++) {
      if (movable[i]) {
        idx[mc++] = i;
      }
    }
    Integer[] sorted = Arrays.copyOf(idx, mc);
    Arrays.sort(sorted, (a, b) -> Double.compare(bc[a], bc[b])); // stable
    int[] old = us.toArray();
    int s = 0;
    for (int i = 0; i < k; i++) {
      if (movable[i]) {
        us.set(i, old[sorted[s++]]);
      }
    }
    applyLayer(l);
  }

  private void transpose() {
    for (int pass = 0; pass < 4; pass++) {
      boolean improved = false;
      for (int l = 0; l < g.layerCount; l++) {
        if (deadline.expired()) {
          return;
        }
        IntList us = unitOrder.get(l);
        for (int i = 0; i + 1 < us.size(); i++) {
          int a = us.get(i);
          int b = us.get(i + 1);
          long ab = pairCrossings(a, b, true) + pairCrossings(a, b, false);
          long ba = pairCrossings(b, a, true) + pairCrossings(b, a, false);
          if (ba < ab) {
            us.set(i, b);
            us.set(i + 1, a);
            improved = true;
          }
        }
        applyLayer(l);
      }
      if (!improved) {
        return;
      }
    }
  }

  /** Crossings between the edges of unit {@code a} and unit {@code b} to one neighbour layer, with a left of b. */
  private long pairCrossings(int a, int b, boolean above) {
    int[] pa = neighbourPositions(a, above);
    int[] pb = neighbourPositions(b, above);
    if (pa.length == 0 || pb.length == 0) {
      return 0;
    }
    // pairs with pa > pb
    long c = 0;
    int j = 0;
    for (int x : pa) {
      while (j < pb.length && pb[j] < x) {
        j++;
      }
      c += j;
    }
    return c;
  }

  private int[] neighbourPositions(int u, boolean above) {
    IntList m = g.units.get(u);
    IntList p = new IntList();
    for (int j = 0; j < m.size(); j++) {
      for (int nb : above ? g.ups[m.get(j)] : g.downs[m.get(j)]) {
        p.add(g.pos[nb]);
      }
    }
    int[] a = p.toArray();
    Arrays.sort(a);
    return a;
  }

  /** Total crossings between all adjacent layer pairs. */
  long crossings() {
    long total = 0;
    for (int l = 0; l + 1 < g.layerCount; l++) {
      total += bilayer(l);
    }
    return total;
  }

  private long bilayer(int l) {
    int south = g.order[l + 1].length;
    if (south < 2) {
      return 0;
    }
    int first = 1;
    while (first < south) {
      first <<= 1;
    }
    long[] tree = new long[2 * first];
    long c = 0;
    for (int u : g.order[l]) {
      int[] d = g.downs[u];
      int[] ps = new int[d.length];
      for (int k = 0; k < d.length; k++) {
        ps[k] = g.pos[d[k]];
      }
      Arrays.sort(ps);
      for (int p : ps) {
        int idx = p + first;
        tree[idx]++;
        while (idx > 1) {
          if ((idx & 1) == 0) {
            c += tree[idx + 1];
          }
          idx >>= 1;
          tree[idx]++;
        }
      }
    }
    return c;
  }
}
