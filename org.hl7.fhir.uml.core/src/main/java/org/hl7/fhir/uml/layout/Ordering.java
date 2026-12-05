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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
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

  /**
   * Initial order follows the depth-first walk on graph levels that use O3. The other levels start with real
   * vertices in creation order and long edges beside their upper ends. Crossing reduction keeps an improved order.
   */
  private void initial() {
    int n = g.size();
    for (int l = 0; l < g.layerCount; l++) {
      unitOrder.add(new IntList());
    }
    boolean depthFirst = g.depthFirstOrder;
    double[] key = depthFirst ? depthFirstKeys() : new double[n];
    List<List<Integer>> byLayer = new ArrayList<>();
    for (int l = 0; l < g.layerCount; l++) {
      byLayer.add(new ArrayList<>());
    }
    for (int v = 0; v < n; v++) {
      byLayer.get(g.layer[v]).add(v);
    }
    boolean[] placed = new boolean[g.units.size()];
    double[] ukey = unitKeys();
    for (int l = 0; l < g.layerCount; l++) {
      List<Integer> vs = byLayer.get(l);
      if (!depthFirst) {
        for (int v : vs) {
          if (!g.dummy(v)) {
            key[v] = g.item[v];
          } else if (g.ups[v].length > 0) {
            int up = g.ups[v][0];
            key[v] = g.dummy(up) ? key[up] : key[up] + 0.25;
          }
        }
      }
      List<Integer> us = new ArrayList<>();
      for (int v : vs) {
        int u = g.unit[v];
        if (!placed[u]) {
          placed[u] = true;
          us.add(u);
        }
      }
      // a unit sits where its first member was created (graph-layout.md 17.3: a block moves as a unit)
      for (int u : us) {
        ukey[u] = key[g.units.get(u).get(0)];
      }
      us.sort((x, y) -> Double.compare(ukey[x], ukey[y])); // stable
      for (int u : us) {
        unitOrder.get(l).add(u);
      }
    }
    apply();
    // the odd layers follow from the real ones, so the initial order starts without crossings that only the dummy
    // order would cause
    if (!depthFirst) {
      for (int l = 1; l < g.layerCount; l += 2) {
        deriveOdd(l);
      }
    }
  }

  /** O3: creation-order roots and target order within each source, with reversed parallel edges second. */
  private double[] depthFirstKeys() {
    double[] keys = new double[g.size()];
    Arrays.fill(keys, -1);
    int next = 0;
    ArrayDeque<Integer> stack = new ArrayDeque<>();
    for (int root = 0; root < keys.length; root++) {
      stack.push(root);
      while (!stack.isEmpty()) {
        int v = stack.pop();
        if (keys[v] >= 0) {
          continue;
        }
        keys[v] = next++;
        int[] children = g.downs[v];
        if (children.length < 2) {
          if (children.length == 1) {
            stack.push(children[0]);
          }
          continue;
        }
        List<Integer> ordered = new ArrayList<>(children.length);
        for (int child : children) {
          ordered.add(child);
        }
        ordered.sort(Comparator.<Integer>comparingInt(child -> {
          Layers.Branch branch = g.branches.get(child);
          return branch == null ? g.owner(child) : branch.target();
        }).thenComparing(child -> {
          Layers.Branch branch = g.branches.get(child);
          return branch != null && branch.reversed();
        }));
        // In the state probes a composite precedes earlier long edges, while siblings keep creation order.
        for (int j = 1; j < ordered.size(); j++) {
          Layers.Branch branch = g.branches.get(ordered.get(j));
          if (branch == null || !branch.composite()) {
            continue;
          }
          int at = j;
          while (at > 0) {
            Layers.Branch previous = g.branches.get(ordered.get(at - 1));
            if (previous == null || !previous.longEdge() || previous.composite()
                || previous.target() == branch.target()) {
              break;
            }
            at--;
          }
          ordered.add(at, ordered.remove(j));
        }
        for (int j = ordered.size() - 1; j >= 0; j--) {
          stack.push(ordered.get(j));
        }
      }
    }
    return keys;
  }

  private double[] unitKeyBuffer;

  /**
   * One key slot per unit, allocated once: each use fills only the slots of the units it sorts before reading them, so
   * a layer never pays for a graph-sized array of its own.
   */
  private double[] unitKeys() {
    if (unitKeyBuffer == null) {
      unitKeyBuffer = new double[g.units.size()];
    }
    return unitKeyBuffer;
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
        for (int l = 2; l < g.layerCount; l += 2) {
          barycenter(l, true);
          deriveOdd(l - 1);
        }
      } else {
        for (int l = g.layerCount - 3; l >= 0; l -= 2) {
          barycenter(l, false);
          deriveOdd(l + 1);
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

  /**
   * The neighbours of {@code v} on the next real layer in one direction: the odd layers between hold only the single
   * vertices of long-edge chains, so the neighbour is looked up through them (the order there follows from the even
   * layers, {@link #deriveOdd}).
   */
  private int[] compressed(int v, boolean above) {
    int[] direct = above ? g.ups[v] : g.downs[v];
    if ((g.layer[v] & 1) == 1) {
      return direct;
    }
    int[] out = new int[direct.length];
    for (int i = 0; i < direct.length; i++) {
      int d = direct[i];
      int[] next = above ? g.ups[d] : g.downs[d];
      out[i] = g.dummy(d) && next.length == 1 ? next[0] : d;
    }
    return out;
  }

  /** Sorts an odd layer by the positions of the vertices above and below each of its dummies (stable). */
  private void deriveOdd(int l) {
    IntList us = unitOrder.get(l);
    int k = us.size();
    if (k < 2) {
      return;
    }
    double[] key = unitKeys();
    for (int i = 0; i < k; i++) {
      IntList m = g.units.get(us.get(i));
      double up = 0;
      double down = 0;
      for (int j = 0; j < m.size(); j++) {
        int v = m.get(j);
        up += g.ups[v].length > 0 ? g.pos[g.ups[v][0]] : 0;
        down += g.downs[v].length > 0 ? g.pos[g.downs[v][0]] : 0;
      }
      key[us.get(i)] = (up + down / (g.size() + 1.0)) / m.size();
    }
    Integer[] idx = new Integer[k];
    for (int i = 0; i < k; i++) {
      idx[i] = us.get(i);
    }
    Arrays.sort(idx, (a, b) -> Double.compare(key[a], key[b]));
    for (int i = 0; i < k; i++) {
      us.set(i, idx[i]);
    }
    applyLayer(l);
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
        for (int nb : compressed(v, fromAbove)) {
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
      for (int l = 0; l < g.layerCount; l += 2) {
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
        if (l > 0) {
          deriveOdd(l - 1);
        }
        if (l + 1 < g.layerCount) {
          deriveOdd(l + 1);
        }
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
      for (int nb : compressed(m.get(j), above)) {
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
