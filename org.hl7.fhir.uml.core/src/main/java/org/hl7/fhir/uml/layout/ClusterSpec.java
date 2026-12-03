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
 * A cluster (container): a box drawn around its members, nested to any depth through {@code parent} ({@code null} for
 * the top level). Padding is the space between the members' bounding box and the cluster's outline, in the drawing's
 * frame; {@code padTop} includes the title. The cluster is at least {@code minWidth} by {@code minHeight} (for a title
 * wider than the content, or an empty cluster). Defaults follow graph-layout.md section 8 for a folder-style package
 * with a one-line title: top 43, other sides 16.
 */
public record ClusterSpec(
    String id,
    String parent,
    double padTop,
    double padLeft,
    double padRight,
    double padBottom,
    double minWidth,
    double minHeight) {

  public ClusterSpec {
    Objects.requireNonNull(id, "id");
    padTop = Size.clean(padTop);
    padLeft = Size.clean(padLeft);
    padRight = Size.clean(padRight);
    padBottom = Size.clean(padBottom);
    minWidth = Size.clean(minWidth);
    minHeight = Size.clean(minHeight);
  }

  /** A cluster with the default padding and no minimum size. */
  public static ClusterSpec of(String id, String parent) {
    return new ClusterSpec(id, parent, 43, 16, 16, 16, 0, 0);
  }

  public ClusterSpec withPadding(double top, double left, double right, double bottom) {
    return new ClusterSpec(id, parent, top, left, right, bottom, minWidth, minHeight);
  }

  public ClusterSpec withMinSize(double w, double h) {
    return new ClusterSpec(id, parent, padTop, padLeft, padRight, padBottom, w, h);
  }
}
