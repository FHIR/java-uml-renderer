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

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * The outcome of a layout, in canvas coordinates: the canvas size, a box per node and cluster, a route per edge, and
 * issues (constraints that could not be honoured, budget exhaustion, repaired input). Maps iterate in declaration
 * order.
 */
public final class LayoutResult {

  private final double width;
  private final double height;
  private final double exactWidth;
  private final double exactHeight;
  private final Map<String, Box> nodes;
  private final Map<String, Box> clusters;
  private final Map<String, EdgeRoute> edges;
  private final Map<String, Integer> ranks;
  private final List<String> issues;
  private final boolean degraded;

  LayoutResult(double width, double height, Map<String, Box> nodes, Map<String, Box> clusters,
      Map<String, EdgeRoute> edges, Map<String, Integer> ranks, List<String> issues, boolean degraded) {
    this(width, height, width, height, nodes, clusters, edges, ranks, issues, degraded);
  }

  LayoutResult(double width, double height, double exactWidth, double exactHeight, Map<String, Box> nodes,
      Map<String, Box> clusters, Map<String, EdgeRoute> edges, Map<String, Integer> ranks, List<String> issues,
      boolean degraded) {
    this.width = width;
    this.height = height;
    this.exactWidth = exactWidth;
    this.exactHeight = exactHeight;
    this.nodes = Collections.unmodifiableMap(nodes);
    this.clusters = Collections.unmodifiableMap(clusters);
    this.edges = Collections.unmodifiableMap(edges);
    this.ranks = Collections.unmodifiableMap(ranks);
    this.issues = List.copyOf(issues);
    this.degraded = degraded;
  }

  public double width() {
    return width;
  }

  public double height() {
    return height;
  }

  /** The width before it was rounded up to the canvas: what {@code scale N width} divides by (spec scale.md 3.1). */
  public double exactWidth() {
    return exactWidth;
  }

  /** The height before it was rounded up to the canvas. */
  public double exactHeight() {
    return exactHeight;
  }

  /** Node boxes by node id (notes included). */
  public Map<String, Box> nodes() {
    return nodes;
  }

  /** Cluster boxes by cluster id. */
  public Map<String, Box> clusters() {
    return clusters;
  }

  /** Edge routes by edge id (hidden edges included, with an empty path). */
  public Map<String, EdgeRoute> edges() {
    return edges;
  }

  /**
   * Rank of a node or cluster within its own cluster level (0 is the first rank), or -1 when it was placed outside the
   * ranked part (the grid of unlinked nodes, or a fallback layout).
   */
  public int rank(String id) {
    Integer r = ranks.get(id);
    return r == null ? -1 : r;
  }

  /** Problems: repaired input, constraints that could not be honoured, budget exhaustion. */
  public List<String> issues() {
    return issues;
  }

  /** True when the time budget ran out or a size cap was hit, so cheaper steps were used. */
  public boolean degraded() {
    return degraded;
  }
}
