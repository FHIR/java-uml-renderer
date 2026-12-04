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

import java.util.HashMap;
import java.util.Map;

/**
 * Node boxes indexed in a uniform grid, for the routing and label checks. Lookups only (the map is never iterated),
 * and every query returns the lowest-numbered match, so results do not depend on hash order.
 */
final class Obstacles {

  private static final double CELL = 64;
  /** The inner box used for "passes through": the node box shrunk by this much on every side. */
  private static final double SHRINK = 1;

  private final Box[] boxes;
  /** A box that would fill more cells than this is not put in the grid: it is checked on every query instead. */
  private static final long MAX_CELLS = 1024;

  private final Map<Long, IntList> grid = new HashMap<>();
  /** The boxes too large for the grid (a composite state hundreds of levels deep is 10^5 cells on a side). */
  private final IntList large = new IntList(2);
  private int[] stamp;
  private int stampNo;

  Obstacles(int n) {
    boxes = new Box[n];
  }

  void add(int i, Box b) {
    boxes[i] = b;
  }

  /** The box registered for node {@code i}. */
  Box box(int i) {
    return boxes[i];
  }

  void build() {
    for (int i = 0; i < boxes.length; i++) {
      Box b = boxes[i];
      if (b == null) {
        continue;
      }
      long w = cell(b.right()) - cell(b.x()) + 1;
      long h = cell(b.bottom()) - cell(b.y()) + 1;
      if (w <= 0 || h <= 0 || w > MAX_CELLS || h > MAX_CELLS || w * h > MAX_CELLS) {
        large.add(i);
        continue;
      }
      for (long cxi = cell(b.x()); cxi <= cell(b.right()); cxi++) {
        for (long cyi = cell(b.y()); cyi <= cell(b.bottom()); cyi++) {
          grid.computeIfAbsent(key(cxi, cyi), k -> new IntList(2)).add(i);
        }
      }
    }
  }

  private static long cell(double v) {
    return (long) Math.floor(v / CELL);
  }

  private static long key(long a, long b) {
    return (a << 32) ^ (b & 0xffffffffL);
  }

  /** Candidates whose cells meet the rectangle; returns null when the area is too large (scan everything). */
  private int[] candidates(double x0, double y0, double x1, double y1) {
    long ax = cell(Math.min(x0, x1));
    long bx = cell(Math.max(x0, x1));
    long ay = cell(Math.min(y0, y1));
    long by = cell(Math.max(y0, y1));
    if ((bx - ax + 1) * (by - ay + 1) > 4096) {
      return null;
    }
    if (stamp == null) {
      stamp = new int[boxes.length];
    }
    stampNo++;
    IntList out = new IntList();
    for (long i = ax; i <= bx; i++) {
      for (long j = ay; j <= by; j++) {
        IntList l = grid.get(key(i, j));
        if (l == null) {
          continue;
        }
        for (int k = 0; k < l.size(); k++) {
          int v = l.get(k);
          if (stamp[v] != stampNo) {
            stamp[v] = stampNo;
            out.add(v);
          }
        }
      }
    }
    for (int k = 0; k < large.size(); k++) {
      int v = large.get(k);
      if (stamp[v] != stampNo) {
        stamp[v] = stampNo;
        out.add(v);
      }
    }
    int[] a = out.toArray();
    java.util.Arrays.sort(a);
    return a;
  }

  /** The lowest-numbered node (other than {@code a}, {@code b}) whose inner box the segment crosses, or -1. */
  int firstHit(double x0, double y0, double x1, double y1, int a, int b) {
    int[] c = candidates(x0, y0, x1, y1);
    int n = c == null ? boxes.length : c.length;
    for (int k = 0; k < n; k++) {
      int i = c == null ? k : c[k];
      if (i == a || i == b || boxes[i] == null) {
        continue;
      }
      if (Geometry.segmentHits(x0, y0, x1, y1, boxes[i].inflate(-SHRINK))) {
        return i;
      }
    }
    return -1;
  }

  /** True when the sampled polyline crosses any node other than the ends. */
  boolean hitsSampled(double[] p, int a, int b) {
    for (int k = 0; k + 3 < p.length; k += 2) {
      if (firstHit(p[k], p[k + 1], p[k + 2], p[k + 3], a, b) >= 0) {
        return true;
      }
    }
    return false;
  }

  /** True when the box overlaps any node box. */
  boolean overlapsAny(Box q) {
    int[] c = candidates(q.x(), q.y(), q.right(), q.bottom());
    int n = c == null ? boxes.length : c.length;
    for (int k = 0; k < n; k++) {
      int i = c == null ? k : c[k];
      if (boxes[i] != null && boxes[i].overlaps(q, 0.5)) {
        return true;
      }
    }
    return false;
  }
}
