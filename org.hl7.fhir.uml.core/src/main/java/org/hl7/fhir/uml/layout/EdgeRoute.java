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
import java.util.Collections;
import java.util.List;

/**
 * The drawn form of one edge, always oriented from the edge's {@code from} end to its {@code to} end.
 *
 * <ul>
 *   <li>{@code path}: a cubic Bezier spline, the start point followed by three points (two controls and an end) per
 *       segment; empty for a hidden edge. It stops {@code tailInset}/{@code headInset} short of the outlines.
 *   <li>{@code tailPoint}, {@code headPoint}: where the edge meets the outline of each end (for arrowheads); null
 *       for a hidden edge.
 *   <li>{@code label}, {@code tailLabel}, {@code headLabel}: the label boxes, or null.
 *   <li>{@code flatFan}: whether this route is a strand of a same-rank fan, drawn from the link's SVG origin.
 * </ul>
 */
public record EdgeRoute(
    String id,
    boolean hidden,
    List<Coord> path,
    Coord tailPoint,
    Coord headPoint,
    Box label,
    Box tailLabel,
    Box headLabel,
    boolean flatFan) {

  public EdgeRoute(String id, boolean hidden, List<Coord> path, Coord tailPoint, Coord headPoint, Box label,
      Box tailLabel, Box headLabel) {
    this(id, hidden, path, tailPoint, headPoint, label, tailLabel, headLabel, false);
  }

  public EdgeRoute {
    path = List.copyOf(path);
  }

  /** The spline in SVG order. The route's arrowhead points and {@link #path()} stay in tail-to-head order. */
  public List<Coord> drawingPath(boolean originAtHead) {
    if (!flatFan || !originAtHead) {
      return path;
    }
    List<Coord> reversed = new ArrayList<>(path);
    Collections.reverse(reversed);
    return reversed;
  }

  /** The path as a polyline sampled with {@code perSegment} points per Bezier segment (for checks and tests). */
  public double[] sampled(int perSegment) {
    return Geometry.sample(path, Math.max(1, perSegment));
  }
}
