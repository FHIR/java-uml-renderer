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
 *   <li>Cycle removal: a depth-first search in declaration order reverses every edge that closes a cycle (Gansner et
 *       al. 1993, section 2.1). Reversed edges keep their length.
 *   <li>Same-rank constraints are applied in order by merging the two items into one group, unless a directed path
 *       already joins the two groups (then the constraint cannot hold and is dropped, as the reference output does for
 *       a same-rank back edge, graph-layout.md section 3).
 *   <li>Network simplex on the graph of groups.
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

  static Ranking compute(int n, int[] dTail, int[] dHead, int[] dLen, int[] sA, int[] sB, Deadline deadline) {
    int nd = dTail.length;
    Ranking r = new Ranking(n, nd, sA.length);
    // 1. cycle removal on the directed constraints
    int[][] out = adjacency(n, dTail, nd);
    breakCycles(n, out, dTail, dHead, r.reversed);
    int[] tail = new int[nd];
    int[] head = new int[nd];
    for (int e = 0; e < nd; e++) {
      tail[e] = r.reversed[e] ? dHead[e] : dTail[e];
      head[e] = r.reversed[e] ? dTail[e] : dHead[e];
    }
    // 2. same-rank groups
    int[] group = new int[n];
    for (int i = 0; i < n; i++) {
      group[i] = i;
    }
    int[][] outOriented = adjacency(n, tail, nd);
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
    for (int e = 0; e < nd; e++) {
      int a = rootOf[tail[e]];
      int b = rootOf[head[e]];
      if (a != b) {
        qt.add(a);
        qh.add(b);
        ql.add(dLen[e]);
      }
    }
    int[] t = qt.toArray();
    int[] h = qh.toArray();
    int[] l = ql.toArray();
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
    for (int i = 0; i < n; i++) {
      r.rank[i] = gr[rootOf[i]];
    }
    return r;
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
