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

import java.util.Arrays;
import java.util.BitSet;

/**
 * Rank assignment for one cluster level.
 *
 * <ol>
 *   <li>Cycle removal: one depth-first search over <em>all</em> constraints, flat ones (length 0) included, with the
 *       roots in item (creation) order and the out-edges of a node in statement order. An edge to a node still on the
 *       search path is reversed and keeps its length (graph-layout.md 20.1, R-D1; Gansner et al. 1993, section 2.1).
 *   <li>Parallel constraints of one ordered pair collapse to the longest (the callers have already decided the pairs
 *       that are flat, 16.3 and 20.1 R-D2). A flat constraint stays a preference, not an equality (16.1): a directed
 *       constraint of length 0 in the network simplex.
 *   <li>Network simplex, then the tie rule (fewest nodes, then the median of the cost-neutral range, rounded up).
 * </ol>
 */
final class Ranking {

  final int[] rank;
  final boolean[] reversed;
  boolean degraded;

  private Ranking(int n, int nd) {
    rank = new int[n];
    reversed = new boolean[nd];
  }

  /** Ranks {@code n} items under the constraints {@code tail -> head} of minimum length {@code len}, in statement order. */
  static Ranking compute(int n, int[] dTail, int[] dHead, int[] dLen, Deadline deadline) {
    return compute(n, dTail, dHead, dLen, new int[dTail.length], deadline);
  }

  /**
   * Ranks under constraints whose length {@code dLen = base + dOff} includes a member offset {@code dOff} (the rank of
   * the tail's member inside its cluster item minus the head's, graph-layout.md 20.2): a constraint reversed to break a
   * cycle keeps the members' distance, so it is {@code base - dOff} from the old head to the old tail (decision 1367).
   */
  static Ranking compute(int n, int[] dTail, int[] dHead, int[] dLen, int[] dOff, Deadline deadline) {
    return compute(n, dTail, dHead, dLen, dOff, new BitSet(), deadline);
  }

  static Ranking compute(int n, int[] dTail, int[] dHead, int[] dLen, int[] dOff, BitSet memberPreferences,
      Deadline deadline) {
    int nd = dTail.length;
    dLen = dLen.clone();
    Ranking r = new Ranking(n, nd);
    int[] t0 = dTail.clone();
    int[] h0 = dHead.clone();
    breakCycles(n, adjacency(n, t0, nd), h0, r.reversed, memberPreferences);
    for (int e = 0; e < nd; e++) {
      if (r.reversed[e]) {
        int x = t0[e];
        t0[e] = h0[e];
        h0[e] = x;
        dLen[e] -= 2 * dOff[e];
      }
    }
    // parallel constraints collapse to the longest (graph-layout.md 16.3)
    java.util.Map<Long, Integer> seenPair = new java.util.HashMap<>();
    IntList pt = new IntList();
    IntList ph = new IntList();
    IntList pl = new IntList();
    for (int e = 0; e < nd; e++) {
      long key = (long) t0[e] * n + h0[e];
      Integer at = seenPair.get(key);
      if (at == null) {
        seenPair.put(key, pt.size());
        pt.add(t0[e]);
        ph.add(h0[e]);
        pl.add(dLen[e]);
      } else if (dLen[e] > pl.get(at)) {
        pl.set(at, dLen[e]);
      }
    }
    int[] t = pt.toArray();
    int[] h = ph.toArray();
    int[] l = pl.toArray();
    int[] w = new int[t.length];
    Arrays.fill(w, 1);
    boolean[] deg = new boolean[1];
    int[] gr = NetworkSimplex.rank(n, t, h, l, w, deadline, deg);
    r.degraded |= deg[0];
    medianTies(n, t, h, l, gr, deadline);
    System.arraycopy(gr, 0, r.rank, 0, n);
    return r;
  }

  /** Range steps the tie pass may scan in all: bounds the work a very long link can cause. */
  private static final long TIE_WORK_CAP = 40_000_000L;

  /**
   * Ties: a node whose edge weights in and out balance can sit anywhere in its feasible range at the same total
   * length. It takes the rank of that range with the fewest nodes (the balancing step of Gansner et al. 1993, section
   * 2.3), among equals the median, rounded up (graph-layout.md 16.1). Nodes are visited in index order, each seeing the
   * moves already made.
   */
  private static void medianTies(int n, int[] tail, int[] head, int[] len, int[] rank, Deadline deadline) {
    int m = tail.length;
    int[] bal = new int[n];
    boolean[] hasIn = new boolean[n];
    boolean[] hasOut = new boolean[n];
    for (int e = 0; e < m; e++) {
      bal[tail[e]]++;
      bal[head[e]]--;
      hasOut[tail[e]] = true;
      hasIn[head[e]] = true;
    }
    int[][] out = adjacency(n, tail, m);
    int[][] in = adjacency(n, head, m);
    int top = 0;
    for (int v = 0; v < n; v++) {
      top = Math.max(top, rank[v]);
    }
    int[] count = new int[top + 1];
    for (int v = 0; v < n; v++) {
      count[rank[v]]++;
    }
    // the rank span comes from user-written link lengths: bound the scanned ranges by the deadline and a work cap
    long work = 0;
    for (int v = 0; v < n; v++) {
      if (bal[v] != 0 || !hasIn[v] || !hasOut[v]) {
        continue;
      }
      if (work > TIE_WORK_CAP || deadline.expired()) {
        return;
      }
      int lo = Integer.MIN_VALUE;
      int hi = Integer.MAX_VALUE;
      for (int e : in[v]) {
        lo = Math.max(lo, rank[tail[e]] + len[e]);
      }
      for (int e : out[v]) {
        hi = Math.min(hi, rank[head[e]] - len[e]);
      }
      if (lo < hi) {
        // the feasible rank with the fewest other nodes; among equals the median, rounded up
        work += 2L * (hi - lo + 1L);
        count[rank[v]]--;
        int min = Integer.MAX_VALUE;
        for (int k = lo; k <= hi; k++) {
          min = Math.min(min, count[k]);
        }
        IntList tied = new IntList();
        for (int k = lo; k <= hi; k++) {
          if (count[k] == min) {
            tied.add(k);
          }
        }
        rank[v] = tied.get(tied.size() / 2);
        count[rank[v]]++;
      }
    }
  }

  private static int[][] adjacency(int n, int[] tail, int m) {
    int[] deg = new int[n];
    for (int e = 0; e < m; e++) {
      deg[tail[e]]++;
    }
    int[][] out = new int[n][];
    for (int i = 0; i < n; i++) {
      out[i] = new int[deg[i]];
    }
    int[] f = new int[n];
    for (int e = 0; e < m; e++) {
      out[tail[e]][f[tail[e]]++] = e;
    }
    return out;
  }

  /** Iterative DFS in index order; marks edges to a node on the stack (and self loops) as reversed. */
  private static void breakCycles(int n, int[][] out, int[] head, boolean[] reversed, BitSet memberPreferences) {
    int[] state = new int[n];
    int[] it = new int[n];
    int[] stack = new int[n];
    int[] finished = memberPreferences.isEmpty() ? null : new int[n];
    int count = 0;
    for (int s = 0; s < n; s++) {
      if (state[s] != 0) {
        continue;
      }
      int sp = 0;
      stack[sp++] = s;
      state[s] = 1;
      while (sp > 0) {
        int v = stack[sp - 1];
        if (it[v] < out[v].length) {
          int e = out[v][it[v]++];
          if (memberPreferences.get(e)) {
            continue;
          }
          int u = head[e];
          if (state[u] == 1) {
            reversed[e] = true;
          } else if (state[u] == 0) {
            state[u] = 1;
            stack[sp++] = u;
          }
        } else {
          state[v] = 2;
          if (finished != null) {
            finished[v] = count++;
          }
          sp--;
        }
      }
    }
    if (finished != null) {
      // Orient these preferences in topological order so they cannot reverse an independent directed path.
      for (int u = 0; u < n; u++) {
        for (int e : out[u]) {
          if (memberPreferences.get(e)) {
            reversed[e] = finished[u] < finished[head[e]];
          }
        }
      }
    }
  }
}
