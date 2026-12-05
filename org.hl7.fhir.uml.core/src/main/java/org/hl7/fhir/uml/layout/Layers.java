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
import java.util.List;

/**
 * The proper layered graph of one connected component: real items and dummy vertices, every edge joining adjacent
 * layers. Layers are doubled: real rank {@code r} is layer {@code 2r}, odd layers hold only dummies (and label
 * dummies), so that edge labels get a place of their own in the rank gap (Gansner et al. 1993, section 5.3).
 *
 * <p>Vertices carry horizontal extents to the left and right of their reference x (a label dummy reaches out on one
 * side) and an ordering unit: the members of a unit (a chain of same-rank items forced to be adjacent) always stay
 * contiguous, in their unit order.
 */
final class Layers {

  final int layerCount;
  boolean depthFirstOrder;
  /** The first dummy carries its edge's final target for the initial depth-first walk. */
  record Branch(int target, boolean reversed, boolean composite, boolean longEdge) {}
  final java.util.Map<Integer, Branch> branches = new java.util.HashMap<>();
  private final IntList layerOf = new IntList();
  private final IntList itemOf = new IntList();
  private final IntList unitOf = new IntList();
  private final List<double[]> ext = new ArrayList<>();
  private final List<IntList> up = new ArrayList<>();
  private final List<IntList> down = new ArrayList<>();
  /** Members of each unit, in order. */
  final List<IntList> units = new ArrayList<>();

  int[] layer;
  int[] item;
  int[] unit;
  double[] leftExt;
  double[] rightExt;
  int[][] ups;
  int[][] downs;
  /** Current order: vertices per layer. */
  int[][] order;
  /** Position of each vertex within its layer. */
  int[] pos;

  Layers(int layerCount) {
    this.layerCount = layerCount;
  }

  /** Adds a vertex in a new unit of its own. {@code item} is -1 for an edge dummy, {@code -(i + 2)} for a cluster column. */
  int add(int layer, int item, double left, double right) {
    int v = layerOf.size();
    layerOf.add(layer);
    itemOf.add(item);
    ext.add(new double[] {left, right});
    up.add(new IntList(2));
    down.add(new IntList(2));
    IntList u = new IntList(1);
    u.add(v);
    unitOf.add(units.size());
    units.add(u);
    return v;
  }

  /** Puts the vertices of {@code chain} (all in one layer, each in its own unit so far) into one unit, in order. */
  void joinUnit(int[] chain) {
    int target = unitOf.get(chain[0]);
    IntList u = units.get(target);
    u.clear();
    for (int v : chain) {
      int old = unitOf.get(v);
      if (old != target) {
        units.get(old).clear();
      }
      unitOf.set(v, target);
      u.add(v);
    }
  }

  void edge(int upper, int lower) {
    down.get(upper).add(lower);
    up.get(lower).add(upper);
  }

  /**
   * Adds the segment {@code upper -> lower} whose ends attach at an offset from their vertex's reference x: the
   * segment is straight when {@code x[upper] + upperAt == x[lower] + lowerAt}. A cluster's column vertex is the
   * centre of its box, while an edge ends at a member that sits left or right of that centre (graph-layout.md 20.2).
   */
  void edge(int upper, int lower, double upperAt, double lowerAt) {
    edge(upper, lower);
    double s = upperAt - lowerAt;
    if (s != 0) {
      shifts.put(shiftKey(upper, lower), s);
    }
  }

  private final java.util.Map<Long, Double> shifts = new java.util.HashMap<>();

  private static long shiftKey(int upper, int lower) {
    return ((long) upper << 32) | lower;
  }

  /** True when some segment has attach offsets. */
  boolean hasShifts() {
    return !shifts.isEmpty();
  }

  /** Where {@code x[lower] - x[upper]} should be for the segment to be straight (0 without attach offsets). */
  double shift(int upper, int lower) {
    if (shifts.isEmpty()) {
      return 0;
    }
    Double s = shifts.get(shiftKey(upper, lower));
    return s == null ? 0 : s;
  }

  int size() {
    return layerOf.size();
  }

  /** Freezes the vertex data into arrays. */
  void freeze() {
    int n = size();
    layer = layerOf.toArray();
    item = itemOf.toArray();
    unit = unitOf.toArray();
    leftExt = new double[n];
    rightExt = new double[n];
    ups = new int[n][];
    downs = new int[n][];
    for (int v = 0; v < n; v++) {
      leftExt[v] = ext.get(v)[0];
      rightExt[v] = ext.get(v)[1];
      ups[v] = up.get(v).toArray();
      downs[v] = down.get(v).toArray();
    }
    pos = new int[n];
  }

  boolean dummy(int v) {
    return item[v] < 0;
  }

  /**
   * The item whose box this vertex belongs to: the item of a real vertex, or the cluster item whose column the vertex
   * is part of (item {@code -(i + 2)}); -1 for the dummy of an edge.
   */
  int owner(int v) {
    int it = item[v];
    return it >= 0 ? it : it <= -2 ? -(it + 2) : -1;
  }

  void setOrder(int[][] o) {
    order = o;
    for (int[] layerOrder : o) {
      for (int i = 0; i < layerOrder.length; i++) {
        pos[layerOrder[i]] = i;
      }
    }
  }
}
