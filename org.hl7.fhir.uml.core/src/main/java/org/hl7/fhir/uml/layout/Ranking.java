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

/**
 * Rank assignment for one cluster level.
 *
 * <ol>
 *   <li>Cycle removal on the strong edges of positive length (not touching a cluster): a depth-first search in declaration order reverses every edge
 *       that closes a cycle (Gansner et al. 1993, section 2.1). Reversed edges keep their length.
 *   <li>Notes on a side are strict: their same-rank constraints merge two items into one group, unless a directed path
 *       already joins the two groups (then the constraint cannot hold and is dropped).
 *   <li>Flat edges (length 0) are preferences, not equalities (graph-layout.md 16.1): each is a directed constraint of
 *       length 0 in the network simplex. Together with the weak edges that reach a cluster (4.3) they are added in
 *       declaration order after the strong ones; one that would close a cycle is reversed, so the later statement
 *       loses.
 *   <li>Network simplex on the graph of groups, then the tie rule (median of the cost-neutral range, rounded up).
 * </ol>
 */
final class Ranking {

  final int[] rank;
  final boolean[] reversed;
  final boolean[] merged;
  boolean degraded;

  private Ranking(int n, int nd, int ns) {
    rank = new int[n];
    reversed = new boolean[nd];
    merged = new boolean[ns];
  }

  static Ranking compute(int n, int[] dTail, int[] dHead, int[] dLen, boolean[] dWeak, int[] sA, int[] sB,
      Deadline deadline) {
    int nd = dTail.length;
    Ranking r = new Ranking(n, nd, sA.length);
    // 1. cycle removal on the edges of positive length
    IntList realIdx = new IntList();
    IntList flatIdx = new IntList();
    for (int e = 0; e < nd; e++) {
      (dLen[e] > 0 && !dWeak[e] ? realIdx : flatIdx).add(e);
    }
    int nr = realIdx.size();
    int[] rt = new int[nr];
    int[] rh = new int[nr];
    for (int k = 0; k < nr; k++) {
      rt[k] = dTail[realIdx.get(k)];
      rh[k] = dHead[realIdx.get(k)];
    }
    boolean[] rrev = new boolean[nr];
    breakCycles(n, adjacency(n, rt, nr), rt, rh, rrev);
    int[] tail = new int[nr];
    int[] head = new int[nr];
    for (int k = 0; k < nr; k++) {
      r.reversed[realIdx.get(k)] = rrev[k];
      tail[k] = rrev[k] ? rh[k] : rt[k];
      head[k] = rrev[k] ? rt[k] : rh[k];
    }
    // 2. strict same-rank groups (notes)
    int[] group = new int[n];
    for (int i = 0; i < n; i++) {
      group[i] = i;
    }
    int[][] outOriented = adjacency(n, tail, nr);
    IntList[] members = new IntList[n];
    for (int i = 0; i < n; i++) {
      members[i] = new IntList(1);
      members[i].add(i);
    }
    long work = 0;
    long workCap = 40_000_000L;
    int[] stamp = new int[n];
    int[] queue = new int[n];
    int stampNo = 0;
    for (int s = 0; s < sA.length; s++) {
      int a = NetworkSimplex.find(group, sA[s]);
      int b = NetworkSimplex.find(group, sB[s]);
      if (a == b) {
        r.merged[s] = true;
        continue;
      }
      boolean path = false;
      if (work < workCap && !deadline.expired()) {
        for (int dir = 0; dir < 2 && !path; dir++) {
          int from = dir == 0 ? a : b;
          int to = dir == 0 ? b : a;
          stampNo++;
          int qh = 0;
          int qt = 0;
          queue[qt++] = from;
          stamp[from] = stampNo;
          while (qh < qt && !path) {
            int g = queue[qh++];
            IntList ms = members[g];
            for (int k = 0; k < ms.size() && !path; k++) {
              for (int e : outOriented[ms.get(k)]) {
                work++;
                int h = NetworkSimplex.find(group, head[e]);
                if (h == to) {
                  path = true;
                  break;
                }
                if (stamp[h] != stampNo) {
                  stamp[h] = stampNo;
                  queue[qt++] = h;
                }
              }
            }
          }
        }
      } else {
        r.degraded = true;
      }
      if (path) {
        continue;
      }
      r.merged[s] = true;
      int keep = Math.min(a, b);
      int drop = Math.max(a, b);
      group[drop] = keep;
      for (int k = 0; k < members[drop].size(); k++) {
        members[keep].add(members[drop].get(k));
      }
      members[drop] = new IntList(1);
    }
    // 3. quotient graph; a final cycle check covers merges made without the path test
    int[] gid = new int[n];
    Arrays.fill(gid, -1);
    int ng = 0;
    int[] rootOf = new int[n];
    for (int i = 0; i < n; i++) {
      int g = NetworkSimplex.find(group, i);
      if (gid[g] < 0) {
        gid[g] = ng++;
      }
      rootOf[i] = gid[g];
    }
    IntList qt = new IntList();
    IntList qh = new IntList();
    IntList ql = new IntList();
    for (int k = 0; k < nr; k++) {
      int a = rootOf[tail[k]];
      int b = rootOf[head[k]];
      if (a != b) {
        qt.add(a);
        qh.add(b);
        ql.add(dLen[realIdx.get(k)]);
      }
    }
    int[] t0 = qt.toArray();
    int[] h0 = qh.toArray();
    int[] l0 = ql.toArray();
    boolean[] rev0 = new boolean[t0.length];
    breakCycles(ng, adjacency(ng, t0, t0.length), t0, h0, rev0);
    for (int e = 0; e < t0.length; e++) {
      if (rev0[e]) {
        int x = t0[e];
        t0[e] = h0[e];
        h0[e] = x;
      }
    }
    // flat edges, in declaration order; one that would close a cycle points the other way
    IntList[] adj = new IntList[ng];
    for (int i = 0; i < ng; i++) {
      adj[i] = new IntList(2);
    }
    for (int e = 0; e < t0.length; e++) {
      adj[t0[e]].add(h0[e]);
    }
    qt = new IntList();
    qh = new IntList();
    ql = new IntList();
    for (int e = 0; e < t0.length; e++) {
      qt.add(t0[e]);
      qh.add(h0[e]);
      ql.add(l0[e]);
    }
    stamp = new int[ng];
    queue = new int[ng];
    stampNo = 0;
    work = 0;
    for (int k = 0; k < flatIdx.size(); k++) {
      int e = flatIdx.get(k);
      int a = rootOf[dTail[e]];
      int b = rootOf[dHead[e]];
      if (a == b) {
        continue;
      }
      if (work < workCap && !deadline.expired()) {
        // a path from b to a means a -> b would close a cycle
        stampNo++;
        int qhd = 0;
        int qtl = 0;
        queue[qtl++] = b;
        stamp[b] = stampNo;
        boolean path = false;
        while (qhd < qtl && !path) {
          int g = queue[qhd++];
          IntList o = adj[g];
          for (int j = 0; j < o.size(); j++) {
            work++;
            int h = o.get(j);
            if (h == a) {
              path = true;
              break;
            }
            if (stamp[h] != stampNo) {
              stamp[h] = stampNo;
              queue[qtl++] = h;
            }
          }
        }
        if (path) {
          int x = a;
          a = b;
          b = x;
          r.reversed[e] = true;
        }
      } else {
        r.degraded = true;
      }
      adj[a].add(b);
      qt.add(a);
      qh.add(b);
      ql.add(dLen[e]);
    }
    // parallel constraints collapse to the longest (graph-layout.md 16.3)
    java.util.Map<Long, Integer> seenPair = new java.util.HashMap<>();
    IntList pt = new IntList();
    IntList ph = new IntList();
    IntList pl = new IntList();
    for (int e = 0; e < qt.size(); e++) {
      long key = (long) qt.get(e) * ng + qh.get(e);
      Integer at = seenPair.get(key);
      if (at == null) {
        seenPair.put(key, pt.size());
        pt.add(qt.get(e));
        ph.add(qh.get(e));
        pl.add(ql.get(e));
      } else if (ql.get(e) > pl.get(at)) {
        pl.set(at, ql.get(e));
      }
    }
    int[] t = pt.toArray();
    int[] h = ph.toArray();
    int[] l = pl.toArray();
    boolean[] rev = new boolean[t.length];
    breakCycles(ng, adjacency(ng, t, t.length), t, h, rev);
    for (int e = 0; e < t.length; e++) {
      if (rev[e]) {
        int x = t[e];
        t[e] = h[e];
        h[e] = x;
      }
    }
    int[] w = new int[t.length];
    Arrays.fill(w, 1);
    boolean[] deg = new boolean[1];
    int[] gr = NetworkSimplex.rank(ng, t, h, l, w, deadline, deg);
    r.degraded |= deg[0];
    medianTies(ng, t, h, l, gr);
    for (int i = 0; i < n; i++) {
      r.rank[i] = gr[rootOf[i]];
    }
    return r;
  }

  /**
   * Ties: a node whose edge weights in and out balance can sit anywhere in its feasible range at the same total
   * length. It takes the rank of that range with the fewest nodes (the balancing step of Gansner et al. 1993, section
   * 2.3), among equals the median, rounded up (graph-layout.md 16.1). Nodes are visited in index order, each seeing the
   * moves already made.
   */
  private static void medianTies(int n, int[] tail, int[] head, int[] len, int[] rank) {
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
    for (int v = 0; v < n; v++) {
      if (bal[v] != 0 || !hasIn[v] || !hasOut[v]) {
        continue;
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
  private static void breakCycles(int n, int[][] out, int[] tail, int[] head, boolean[] reversed) {
    int[] state = new int[n];
    int[] it = new int[n];
    int[] stack = new int[n];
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
          int u = head[e];
          if (state[u] == 1) {
            reversed[e] = true;
          } else if (state[u] == 0) {
            state[u] = 1;
            stack[sp++] = u;
          }
        } else {
          state[v] = 2;
          sp--;
        }
      }
    }
  }
}
