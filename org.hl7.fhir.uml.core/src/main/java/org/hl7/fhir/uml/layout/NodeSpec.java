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

import java.util.Objects;

/**
 * A node to lay out: an id, the size of its box (in the drawing's frame, whatever the direction), the outline used to
 * clip edge ends, and the cluster it belongs to ({@code null} for the top level). {@code solo} marks a braced
 * container without members: unlinked, it is a sibling on the row of its level, never a cell of the grid of unlinked
 * nodes (graph-layout.md, round 3B 20.1). {@code flatFanBox} is the box used by flat parallel links, relative to
 * the drawn node's top left, or {@code null} for nodes that use ordinary routing.
 */
public record NodeSpec(String id, double width, double height, NodeShape shape, String cluster, boolean solo,
    Side border, Box flatFanBox) {

  public NodeSpec(String id, double width, double height, NodeShape shape, String cluster, boolean solo, Side border) {
    this(id, width, height, shape, cluster, solo, border, shape == null || shape == NodeShape.RECTANGLE
        ? new Box(0, 0, Size.clean(width), Size.clean(height)) : null);
  }

  public NodeSpec(String id, double width, double height, NodeShape shape, String cluster, boolean solo) {
    this(id, width, height, shape, cluster, solo, null);
  }

  public NodeSpec(String id, double width, double height, NodeShape shape, String cluster) {
    this(id, width, height, shape, cluster, false);
  }

  public NodeSpec {
    Objects.requireNonNull(id, "id");
    width = Size.clean(width);
    height = Size.clean(height);
    shape = shape == null ? NodeShape.RECTANGLE : shape;
    if (flatFanBox != null) {
      double fanWidth = Size.clean(flatFanBox.width());
      double fanHeight = Size.clean(flatFanBox.height());
      flatFanBox = Double.isFinite(flatFanBox.x()) && Double.isFinite(flatFanBox.y())
          && Math.round(fanWidth) > 0 && Math.round(fanHeight) > 0
          ? new Box(flatFanBox.x(), flatFanBox.y(), fanWidth, fanHeight) : null;
    }
  }

  /** A rectangular top-level node. */
  public static NodeSpec of(String id, double width, double height) {
    return new NodeSpec(id, width, height, NodeShape.RECTANGLE, null);
  }

  public NodeSpec withShape(NodeShape s) {
    return new NodeSpec(id, width, height, s, cluster, solo, border);
  }

  public NodeSpec asSolo() {
    return new NodeSpec(id, width, height, shape, cluster, true, border, flatFanBox);
  }

  public NodeSpec inCluster(String c) {
    return new NodeSpec(id, width, height, shape, c, solo, border, flatFanBox);
  }

  /** Place this node's centre on the specified side of its cluster before routing edges. */
  public NodeSpec onBorder(Side side) {
    return new NodeSpec(id, width, height, shape, cluster, solo, side, flatFanBox);
  }

  public NodeSpec withFlatFanBox(Box box) {
    return new NodeSpec(id, width, height, shape, cluster, solo, border, box);
  }
}
