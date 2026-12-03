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
 * Optimal ranking of a directed acyclic graph by the network simplex method (Gansner, Koutsofios, North, Vo 1993,
 * section 2): minimise the weighted sum of edge lengths {@code rank[head] - rank[tail]} subject to
 * {@code rank[head] - rank[tail] >= len} for every edge.
 *
 * <p>Steps: a longest-path initial ranking (feasible), a tight spanning tree grown by shifting tree ranks, then pivots
 * that exchange a tree edge with a negative cut value for the non-tree edge of least slack crossing the cut the other
 * way. Cut values come from subtree sums of node balances ({@code out weight - in weight}): the cut value of the tree
 * edge above a subtree is that subtree's balance sum, signed by the edge's direction. Every intermediate ranking is
 * feasible, so the iteration may stop at any point (deadline or iteration cap) with a valid result. Each weakly
 * connected component is solved separately and normalised to start at rank 0.
 */
final class NetworkSimplex {

  private NetworkSimplex() {}

  /** Returns the ranks; sets {@code degraded[0]} when stopped early. */
  static int[] rank(int n, int[] tail, int[] head, int[] len, int[] weight, Deadline deadline, boolean[] degraded) {
    int m = tail.length;
    int[] rank = new int[n];
    // components by union-find
    int[] comp = new int[n];
    for (int i = 0; i < n; i++) {
      comp[i] = i;
    }
    for (int e = 0; e < m; e++) {
      union(comp, tail[e], head[e]);
    }
    int[] compId = new int[n];
    Arrays.fill(compId, -1);
    int nc = 0;
    int[] root = new int[n];
    for (int i = 0; i < n; i++) {
      int r = find(comp, i);
      if (compId[r] < 0) {
        compId[r] = nc++;
      }
      root[i] = compId[r];
    }
    // gather members and edges per component
    int[] cnt = new int[nc];
    for (int i = 0; i < n; i++) {
      cnt[root[i]]++;
    }
    int[][] members = new int[nc][];
    for (int c = 0; c < nc; c++) {
      members[c] = new int[cnt[c]];
    }
    int[] fill = new int[nc];
    int[] local = new int[n];
    for (int i = 0; i < n; i++) {
      int c = root[i];
      local[i] = fill[c];
      members[c][fill[c]++] = i;
    }
    int[] ecnt = new int[nc];
    for (int e = 0; e < m; e++) {
      ecnt[root[tail[e]]]++;
    }
    int[][] cedges = new int[nc][];
    for (int c = 0; c < nc; c++) {
      cedges[c] = new int[ecnt[c]];
    }
    int[] efill = new int[nc];
    for (int e = 0; e < m; e++) {
      int c = root[tail[e]];
      cedges[c][efill[c]++] = e;
    }
    for (int c = 0; c < nc; c++) {
      int k = members[c].length;
      int[] es = cedges[c];
      int[] t = new int[es.length];
      int[] h = new int[es.length];
      int[] l = new int[es.length];
      int[] w = new int[es.length];
      for (int j = 0; j < es.length; j++) {
        t[j] = local[tail[es[j]]];
        h[j] = local[head[es[j]]];
        l[j] = len[es[j]];
        w[j] = weight[es[j]];
      }
      int[] r = new Solver(k, t, h, l, w, deadline).solve(degraded);
      for (int j = 0; j < k; j++) {
        rank[members[c][j]] = r[j];
      }
    }
    return rank;
  }

  static int find(int[] p, int x) {
    while (p[x] != x) {
      p[x] = p[p[x]];
      x = p[x];
    }
    return x;
  }

  static void union(int[] p, int a, int b) {
    int ra = find(p, a);
    int rb = find(p, b);
    if (ra != rb) {
      // the smaller index becomes the root: deterministic
      if (ra < rb) {
        p[rb] = ra;
      } else {
        p[ra] = rb;
      }
    }
  }

  /** One connected component. */
  private static final class Solver {
    final int n;
    final int m;
    final int[] tail;
    final int[] head;
    final int[] len;
    final int[] weight;
    final Deadline deadline;
    final int[] rank;
    final int[][] inc; // incident edges per node
    final boolean[] treeEdge;
    final int[] parentEdge;
    final int[] lim;
    final int[] low;
    final long[] sub;
    final long[] balance;

    Solver(int n, int[] tail, int[] head, int[] len, int[] weight, Deadline deadline) {
      this.n = n;
      this.m = tail.length;
      this.tail = tail;
      this.head = head;
      this.len = len;
      this.weight = weight;
      this.deadline = deadline;
      this.rank = new int[n];
      int[] deg = new int[n];
      for (int e = 0; e < m; e++) {
        deg[tail[e]]++;
        deg[head[e]]++;
      }
      inc = new int[n][];
      for (int i = 0; i < n; i++) {
        inc[i] = new int[deg[i]];
      }
      int[] f = new int[n];
      for (int e = 0; e < m; e++) {
        inc[tail[e]][f[tail[e]]++] = e;
        inc[head[e]][f[head[e]]++] = e;
      }
      treeEdge = new boolean[m];
      parentEdge = new int[n];
      lim = new int[n];
      low = new int[n];
      sub = new long[n];
      balance = new long[n];
      for (int e = 0; e < m; e++) {
        balance[tail[e]] += weight[e];
        balance[head[e]] -= weight[e];
      }
    }

    int slack(int e) {
      return rank[head[e]] - rank[tail[e]] - len[e];
    }

    int[] solve(boolean[] degraded) {
      if (n <= 1) {
        return rank;
      }
      if (!initRank()) {
        degraded[0] = true;
        normalise();
        return rank;
      }
      if (!feasibleTree()) {
        degraded[0] = true;
        normalise();
        return rank;
      }
      buildTree();
      int maxIter = Math.max(2000, 30 * n);
      int search = 0;
      for (int iter = 0; iter < maxIter; iter++) {
        if (deadline.expired()) {
          degraded[0] = true;
          break;
        }
        int c = leavingChild(search);
        if (c < 0) {
          break;
        }
        search = c;
        int e = parentEdge[c];
        boolean subIsTail = tail[e] == c;
        int f = entering(c, subIsTail);
        if (f < 0) {
          break;
        }
        int delta = slack(f);
        if (delta != 0) {
          for (int v = 0; v < n; v++) {
            if (inSub(c, v)) {
              rank[v] += subIsTail ? -delta : delta;
            }
          }
        }
        treeEdge[e] = false;
        treeEdge[f] = true;
        buildTree();
      }
      normalise();
      return rank;
    }

    /** Longest path from the sources; false if the graph is not acyclic. */
    boolean initRank() {
      int[] indeg = new int[n];
      for (int e = 0; e < m; e++) {
        indeg[head[e]]++;
      }
      int[] queue = new int[n];
      int qh = 0;
      int qt = 0;
      for (int v = 0; v < n; v++) {
        if (indeg[v] == 0) {
          queue[qt++] = v;
        }
      }
      while (qh < qt) {
        int v = queue[qh++];
        for (int e : inc[v]) {
          if (tail[e] == v) {
            int u = head[e];
            rank[u] = Math.max(rank[u], rank[v] + len[e]);
            if (--indeg[u] == 0) {
              queue[qt++] = u;
            }
          }
        }
      }
      return qt == n;
    }

    /** Grows a spanning tree of tight edges, shifting tree ranks as needed. */
    boolean feasibleTree() {
      boolean[] inTree = new boolean[n];
      inTree[0] = true;
      int count = 1;
      int[] stack = new int[n];
      while (true) {
        // grow by tight edges from every tree node
        int sp = 0;
        for (int v = 0; v < n; v++) {
          if (inTree[v]) {
            stack[sp++] = v;
          }
        }
        while (sp > 0) {
          int v = stack[--sp];
          for (int e : inc[v]) {
            int u = tail[e] == v ? head[e] : tail[e];
            if (!inTree[u] && slack(e) == 0) {
              inTree[u] = true;
              treeEdge[e] = true;
              count++;
              stack[sp++] = u;
            }
          }
        }
        if (count == n) {
          return true;
        }
        if (deadline.expired()) {
          return false;
        }
        int best = -1;
        int bestSlack = Integer.MAX_VALUE;
        for (int e = 0; e < m; e++) {
          if (inTree[tail[e]] != inTree[head[e]]) {
            int s = slack(e);
            if (s < bestSlack) {
              bestSlack = s;
              best = e;
            }
          }
        }
        if (best < 0) {
          return false; // disconnected: cannot happen for one component
        }
        int delta = inTree[tail[best]] ? bestSlack : -bestSlack;
        for (int v = 0; v < n; v++) {
          if (inTree[v]) {
            rank[v] += delta;
          }
        }
      }
    }

    /** Parent edges, postorder numbers and subtree balance sums from node 0. */
    void buildTree() {
      Arrays.fill(parentEdge, -1);
      int[] stack = new int[n];
      int[] it = new int[n];
      boolean[] seen = new boolean[n];
      int sp = 0;
      stack[sp++] = 0;
      seen[0] = true;
      int next = 1;
      while (sp > 0) {
        int v = stack[sp - 1];
        if (it[v] == 0) {
          low[v] = next;
          sub[v] = balance[v];
        }
        boolean pushed = false;
        while (it[v] < inc[v].length) {
          int e = inc[v][it[v]++];
          if (!treeEdge[e]) {
            continue;
          }
          int u = tail[e] == v ? head[e] : tail[e];
          if (!seen[u]) {
            seen[u] = true;
            parentEdge[u] = e;
            stack[sp++] = u;
            pushed = true;
            break;
          }
        }
        if (!pushed) {
          sp--;
          lim[v] = next++;
          if (parentEdge[v] >= 0) {
            int p = tail[parentEdge[v]] == v ? head[parentEdge[v]] : tail[parentEdge[v]];
            sub[p] += sub[v];
            low[p] = Math.min(low[p], low[v]);
          }
        }
      }
    }

    boolean inSub(int c, int v) {
      return low[c] <= lim[v] && lim[v] <= lim[c];
    }

    long cut(int c) {
      int e = parentEdge[c];
      return tail[e] == c ? sub[c] : -sub[c];
    }

    /** A node whose parent edge has a negative cut value, searching round-robin from {@code start}. */
    int leavingChild(int start) {
      for (int k = 0; k < n; k++) {
        int c = (start + k) % n;
        if (parentEdge[c] >= 0 && cut(c) < 0) {
          return c;
        }
      }
      return -1;
    }

    /** The non-tree edge of least slack from the head component to the tail component. */
    int entering(int c, boolean subIsTail) {
      int best = -1;
      int bestSlack = Integer.MAX_VALUE;
      for (int f = 0; f < m; f++) {
        if (treeEdge[f]) {
          continue;
        }
        boolean tIn = inSub(c, tail[f]);
        boolean hIn = inSub(c, head[f]);
        // tail of f in the head component, head of f in the tail component
        boolean ok = subIsTail ? (!tIn && hIn) : (tIn && !hIn);
        if (ok) {
          int s = slack(f);
          if (s < bestSlack) {
            bestSlack = s;
            best = f;
          }
        }
      }
      return best;
    }

    void normalise() {
      int min = Integer.MAX_VALUE;
      for (int v = 0; v < n; v++) {
        min = Math.min(min, rank[v]);
      }
      for (int v = 0; v < n; v++) {
        rank[v] -= min;
      }
    }
  }
}
