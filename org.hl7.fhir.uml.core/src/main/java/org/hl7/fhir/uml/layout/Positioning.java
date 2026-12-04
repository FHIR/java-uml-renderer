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

import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Horizontal coordinates for an ordered layered graph, after Brandes and Köpf (2001): type-1 conflicts are marked so
 * that inner segments (dummy to dummy) win; four vertical alignments (upward or downward, leftmost or rightmost
 * median) build blocks; each alignment is compacted; the four results are aligned to the narrowest and combined by
 * the average of the two median candidates. Compaction here is a longest-path placement of the block graph, which is
 * simpler than the paper's class shifting and still respects every separation. A final pass enforces the separations
 * exactly (the median combination does not guarantee them), pulls vertices towards the median of their neighbours
 * within the free space, and snaps real boxes to whole pixels (graph-layout.md section 9).
 */
final class Positioning {

  /** Separation policy between two vertices that are neighbours in a layer, {@code a} left of {@code b}. */
  interface Separation {
    double gap(int a, int b);
  }

  private final Layers g;
  private final Separation sep;
  private final int n;

  private Positioning(Layers g, Separation sep) {
    this.g = g;
    this.sep = sep;
    this.n = g.size();
  }

  /** Returns the reference x of every vertex; the leftmost extent is at 0. */
  static double[] run(Layers g, Separation sep, Deadline deadline) {
    return new Positioning(g, sep).place(deadline);
  }

  private double delta(int a, int b) {
    return g.rightExt[a] + g.leftExt[b] + sep.gap(a, b);
  }

  private double[] place(Deadline deadline) {
    if (n == 0) {
      return new double[0];
    }
    double[] x;
    if (deadline.expired()) {
      x = new double[n];
    } else {
      Set<Long> marked = markConflicts();
      double[][] xs = new double[4][];
      for (int k = 0; k < 4; k++) {
        xs[k] = alignAndCompact(k / 2 == 0, k % 2 == 0, marked);
      }
      x = combine(xs);
    }
    enforce(x);
    if (!deadline.expired()) {
      for (int it = 0; it < 4; it++) {
        pull(x, it % 2 == 0);
      }
    }
    optimise(x, deadline);
    snap(x);
    double min = Double.POSITIVE_INFINITY;
    for (int v = 0; v < n; v++) {
      min = Math.min(min, x[v] - g.leftExt[v]);
    }
    double shift = Math.floor(min);
    for (int v = 0; v < n; v++) {
      x[v] -= shift;
    }
    return x;
  }

  private long key(int upper, int lower) {
    return (long) upper * n + lower;
  }

  private Set<Long> markConflicts() {
    Set<Long> marked = new HashSet<>();
    for (int l = 0; l + 1 < g.layerCount; l++) {
      int[] lower = g.order[l + 1];
      int upperLast = g.order[l].length - 1;
      int k0 = 0;
      int li = 0;
      for (int l1 = 0; l1 < lower.length; l1++) {
        int v = lower[l1];
        int inner = -1;
        if (g.dummy(v)) {
          for (int u : g.ups[v]) {
            if (g.dummy(u)) {
              inner = u;
              break;
            }
          }
        }
        if (l1 == lower.length - 1 || inner >= 0) {
          int k1 = inner >= 0 ? g.pos[inner] : upperLast;
          for (; li <= l1; li++) {
            int w = lower[li];
            for (int u : g.ups[w]) {
              if (g.pos[u] < k0 || g.pos[u] > k1) {
                if (!(g.dummy(u) && g.dummy(w))) {
                  marked.add(key(u, w));
                }
              }
            }
          }
          k0 = k1;
        }
      }
    }
    return marked;
  }

  /** One of the four alignments, compacted; returns real-orientation coordinates. */
  private double[] alignAndCompact(boolean downward, boolean leftmost, Set<Long> marked) {
    int[] root = new int[n];
    int[] align = new int[n];
    for (int v = 0; v < n; v++) {
      root[v] = v;
      align[v] = v;
    }
    int[][] view = new int[g.layerCount][];
    int[] vpos = new int[n];
    for (int l = 0; l < g.layerCount; l++) {
      int[] o = g.order[l];
      int[] w = new int[o.length];
      for (int i = 0; i < o.length; i++) {
        w[i] = leftmost ? o[i] : o[o.length - 1 - i];
        vpos[w[i]] = i;
      }
      view[l] = w;
    }
    for (int s = 1; s < g.layerCount; s++) {
      int l = downward ? s : g.layerCount - 1 - s;
      int r = -1;
      for (int v : view[l]) {
        int[] nb = downward ? g.ups[v] : g.downs[v];
        int d = nb.length;
        if (d == 0) {
          continue;
        }
        int[] sorted = nb.clone();
        sortByPos(sorted, vpos);
        int m1 = (d - 1) / 2;
        int m2 = d / 2;
        for (int t = 0; t < 2; t++) {
          int m = t == 0 ? m1 : m2;
          if (t == 1 && m2 == m1) {
            break;
          }
          if (align[v] != v) {
            break;
          }
          int u = sorted[m];
          long k = downward ? key(u, v) : key(v, u);
          if (!marked.contains(k) && r < vpos[u]) {
            align[u] = v;
            root[v] = root[u];
            align[v] = root[v];
            r = vpos[u];
          }
        }
      }
    }
    // block graph: root -> root with minimum distances
    IntList[] succ = new IntList[n];
    int[] indeg = new int[n];
    for (int l = 0; l < g.layerCount; l++) {
      int[] w = view[l];
      for (int i = 1; i < w.length; i++) {
        int a = root[w[i - 1]];
        int b = root[w[i]];
        if (a == b) {
          continue;
        }
        if (succ[a] == null) {
          succ[a] = new IntList(2);
        }
        succ[a].add(i); // encode the pair by layer and index below
        succ[a].add(l);
        indeg[b]++;
      }
    }
    double[] bx = new double[n];
    int[] queue = new int[n];
    int qh = 0;
    int qt = 0;
    for (int v = 0; v < n; v++) {
      if (root[v] == v && indeg[v] == 0) {
        queue[qt++] = v;
      }
    }
    boolean[] done = new boolean[n];
    while (qh < qt) {
      int a = queue[qh++];
      done[a] = true;
      IntList s = succ[a];
      if (s == null) {
        continue;
      }
      for (int k = 0; k < s.size(); k += 2) {
        int i = s.get(k);
        int l = s.get(k + 1);
        int wl = view[l][i - 1];
        int wr = view[l][i];
        int b = root[wr];
        double d = leftmost ? delta(wl, wr) : delta(wr, wl);
        bx[b] = Math.max(bx[b], bx[a] + d);
        if (--indeg[b] == 0) {
          queue[qt++] = b;
        }
      }
    }
    double[] x = new double[n];
    for (int v = 0; v < n; v++) {
      double val = done[root[v]] ? bx[root[v]] : 0;
      x[v] = leftmost ? val : -val;
    }
    return x;
  }

  private static void sortByPos(int[] a, int[] vpos) {
    // insertion sort: neighbour lists are short, and the sort must be stable
    for (int i = 1; i < a.length; i++) {
      int v = a[i];
      int j = i - 1;
      while (j >= 0 && vpos[a[j]] > vpos[v]) {
        a[j + 1] = a[j];
        j--;
      }
      a[j + 1] = v;
    }
  }

  private double[] combine(double[][] xs) {
    double[] min = new double[4];
    double[] max = new double[4];
    int best = 0;
    for (int k = 0; k < 4; k++) {
      min[k] = Double.POSITIVE_INFINITY;
      max[k] = Double.NEGATIVE_INFINITY;
      for (int v = 0; v < n; v++) {
        min[k] = Math.min(min[k], xs[k][v] - g.leftExt[v]);
        max[k] = Math.max(max[k], xs[k][v] + g.rightExt[v]);
      }
      if (max[k] - min[k] < max[best] - min[best]) {
        best = k;
      }
    }
    for (int k = 0; k < 4; k++) {
      double shift = k % 2 == 0 ? min[best] - min[k] : max[best] - max[k];
      for (int v = 0; v < n; v++) {
        xs[k][v] += shift;
      }
    }
    double[] x = new double[n];
    double[] c = new double[4];
    for (int v = 0; v < n; v++) {
      for (int k = 0; k < 4; k++) {
        c[k] = xs[k][v];
      }
      Arrays.sort(c);
      x[v] = (c[1] + c[2]) / 2;
    }
    return x;
  }

  /** Left to right per layer: every vertex at least its separation right of its left neighbour. */
  private void enforce(double[] x) {
    for (int l = 0; l < g.layerCount; l++) {
      int[] o = g.order[l];
      for (int i = 1; i < o.length; i++) {
        double lo = x[o[i - 1]] + delta(o[i - 1], o[i]);
        if (x[o[i]] < lo) {
          x[o[i]] = lo;
        }
      }
    }
  }

  /** Moves vertices towards the median of their neighbours, inside the room left by their layer neighbours. */
  private void pull(double[] x, boolean fromAbove) {
    for (int s = 0; s < g.layerCount; s++) {
      int l = fromAbove ? s : g.layerCount - 1 - s;
      int[] o = g.order[l];
      // dummies first (they keep long edges straight), then real vertices, each left to right
      for (int pass = 0; pass < 2; pass++) {
        for (int i = 0; i < o.length; i++) {
          int v = o[i];
          if (g.dummy(v) != (pass == 0)) {
            continue;
          }
          int[] a = g.ups[v];
          int[] b = g.downs[v];
          int k = a.length + b.length;
          if (k == 0) {
            continue;
          }
          double[] p = new double[k];
          for (int j = 0; j < a.length; j++) {
            p[j] = x[a[j]] + g.shift(a[j], v);
          }
          for (int j = 0; j < b.length; j++) {
            p[a.length + j] = x[b[j]] - g.shift(v, b[j]);
          }
          Arrays.sort(p);
          double want = k % 2 == 1 ? p[k / 2] : (p[k / 2 - 1] + p[k / 2]) / 2;
          double lo = i > 0 ? x[o[i - 1]] + delta(o[i - 1], v) : Double.NEGATIVE_INFINITY;
          double hi = i + 1 < o.length ? x[o[i + 1]] - delta(v, o[i + 1]) : Double.POSITIVE_INFINITY;
          if (lo > hi) {
            continue;
          }
          x[v] = Math.max(lo, Math.min(hi, want));
        }
      }
    }
  }

  /** Largest auxiliary graph (vertices plus segments) the exact placement is tried on. */
  private static final int OPTIMISE_CAP = 6000;
  private static final double SCALE = 100;

  /** Weight of the segment between two adjacent-layer vertices: 1 real to real, 2 real to dummy, 8 dummy to dummy. */
  private double weight(int a, int b) {
    if (g.owner(a) >= 0 && g.owner(a) == g.owner(b)) {
      return 1000; // two vertices of one cluster's column: the box is straight
    }
    boolean da = g.dummy(a);
    boolean db = g.dummy(b);
    if (da && db) {
      return 8;
    }
    if (!da && !db) {
      return 1;
    }
    int d = da ? a : b;
    boolean single = g.ups[d].length == 1 && g.downs[d].length == 1 && !g.dummy(g.ups[d][0])
        && !g.dummy(g.downs[d][0]);
    return single ? 1 : 2;
  }

  private double cost(double[] x, int[] su, int[] sv, double[] sw) {
    double c = 0;
    for (int k = 0; k < su.length; k++) {
      c += sw[k] * Math.abs(x[sv[k]] - x[su[k]] - g.shift(su[k], sv[k]));
    }
    return c;
  }

  /**
   * Replaces {@code x} by the placement that minimises the weighted sum of horizontal segment lengths under the
   * separations (Gansner et al. 1993, section 4.2: a network simplex on an auxiliary graph with one node per segment),
   * then centres each vertex inside the range that costs the same. The oracle draws such placements: a parent sits
   * exactly over one child where that costs nothing (graph-layout.md 16.7). Kept only if it is no worse than {@code x}.
   */
  private void optimise(double[] x, Deadline deadline) {
    int segs = 0;
    for (int v = 0; v < n; v++) {
      segs += g.downs[v].length;
    }
    if (segs == 0 || n + segs > OPTIMISE_CAP || deadline.expired()) {
      return;
    }
    int[] su = new int[segs];
    int[] sv = new int[segs];
    double[] sw = new double[segs];
    int k = 0;
    for (int v = 0; v < n; v++) {
      for (int w : g.downs[v]) {
        su[k] = v;
        sv[k] = w;
        sw[k] = weight(v, w);
        k++;
      }
    }
    // auxiliary graph: node v (vertex), node n + s (segment s); edges seg -> ends (weight w, length 0) and the
    // separations left -> right (weight 0, length ceil(delta * SCALE))
    int sepCount = 0;
    for (int l = 0; l < g.layerCount; l++) {
      sepCount += Math.max(0, g.order[l].length - 1);
    }
    int m = 2 * segs + sepCount;
    int[] tail = new int[m];
    int[] head = new int[m];
    int[] len = new int[m];
    int[] wt = new int[m];
    int e = 0;
    for (int s = 0; s < segs; s++) {
      // a segment whose ends attach at offsets is straight when x[sv] - x[su] == shift: the two arcs of the segment
      // node carry the offset as minimum lengths, so the cost is the distance from the shifted position
      double shift = g.shift(su[s], sv[s]);
      tail[e] = n + s;
      head[e] = su[s];
      wt[e] = (int) sw[s];
      len[e] = shift < 0 ? (int) Math.ceil(-shift * SCALE - 1e-7) : 0;
      e++;
      tail[e] = n + s;
      head[e] = sv[s];
      wt[e] = (int) sw[s];
      len[e] = shift > 0 ? (int) Math.ceil(shift * SCALE - 1e-7) : 0;
      e++;
    }
    for (int l = 0; l < g.layerCount; l++) {
      int[] o = g.order[l];
      for (int i = 1; i < o.length; i++) {
        double d = delta(o[i - 1], o[i]);
        if (!(d < 1e6)) {
          return;
        }
        tail[e] = o[i - 1];
        head[e] = o[i];
        len[e] = (int) Math.ceil(d * SCALE - 1e-7);
        e++;
      }
    }
    boolean[] degraded = new boolean[1];
    int[] r = NetworkSimplex.rank(n + segs, tail, head, len, wt, deadline.within(Duration.ofMillis(1500)),
        degraded);
    double[] y = new double[n];
    // align the components of the auxiliary graph is not needed: separations tie every layer together
    for (int v = 0; v < n; v++) {
      y[v] = r[v] / SCALE;
    }
    if (cost(y, su, sv, sw) > cost(x, su, sv, sw) + 1e-6) {
      return;
    }
    System.arraycopy(y, 0, x, 0, n);
    for (int it = 0; it < 4; it++) {
      centre(x, su, sv, sw, it % 2 == 0);
    }
  }

  /** Moves each vertex to the middle of the range where its weighted segments cost the same, inside its room. */
  private void centre(double[] x, int[] su, int[] sv, double[] sw, boolean fromAbove) {
    for (int s = 0; s < g.layerCount; s++) {
      int l = fromAbove ? s : g.layerCount - 1 - s;
      int[] o = g.order[l];
      for (int pass = 0; pass < 2; pass++) {
        for (int i = 0; i < o.length; i++) {
          int v = o[i];
          if (g.dummy(v) != (pass == 0)) {
            continue;
          }
          int[] a = g.ups[v];
          int[] b = g.downs[v];
          int k = a.length + b.length;
          if (k == 0) {
            continue;
          }
          double[] p = new double[k];
          double[] w = new double[k];
          for (int j = 0; j < a.length; j++) {
            p[j] = x[a[j]] + g.shift(a[j], v);
            w[j] = weight(a[j], v);
          }
          for (int j = 0; j < b.length; j++) {
            p[a.length + j] = x[b[j]] - g.shift(v, b[j]);
            w[a.length + j] = weight(v, b[j]);
          }
          double want = weightedMedianMid(p, w);
          double lo = i > 0 ? x[o[i - 1]] + delta(o[i - 1], v) : Double.NEGATIVE_INFINITY;
          double hi = i + 1 < o.length ? x[o[i + 1]] - delta(v, o[i + 1]) : Double.POSITIVE_INFINITY;
          if (lo > hi) {
            continue;
          }
          x[v] = Math.max(lo, Math.min(hi, want));
        }
      }
    }
  }

  /** Midpoint of the weighted median interval of the points (the minimisers of the sum of weighted distances). */
  private static double weightedMedianMid(double[] p, double[] w) {
    int k = p.length;
    Integer[] idx = new Integer[k];
    double total = 0;
    for (int i = 0; i < k; i++) {
      idx[i] = i;
      total += w[i];
    }
    Arrays.sort(idx, (a, b) -> Double.compare(p[a], p[b]));
    double acc = 0;
    for (int i = 0; i < k; i++) {
      acc += w[idx[i]];
      if (acc * 2 > total + 1e-9) {
        return p[idx[i]];
      }
      if (Math.abs(acc * 2 - total) <= 1e-9) {
        return (p[idx[i]] + p[idx[i + 1]]) / 2;
      }
    }
    return p[idx[k - 1]];
  }

  /** Real boxes get whole-pixel left edges; separations are re-established after rounding. */
  private void snap(double[] x) {
    for (int l = 0; l < g.layerCount; l++) {
      int[] o = g.order[l];
      for (int i = 0; i < o.length; i++) {
        int v = o[i];
        if (!g.dummy(v) || g.owner(v) >= 0) {
          x[v] = Math.round(x[v] - g.leftExt[v]) + g.leftExt[v];
        }
        if (i > 0) {
          double lo = x[o[i - 1]] + delta(o[i - 1], v);
          if (x[v] < lo - 1e-9) {
            x[v] = g.dummy(v) && g.owner(v) < 0 ? lo : Math.ceil(lo - g.leftExt[v] - 1e-9) + g.leftExt[v];
          }
        }
      }
    }
  }
}
