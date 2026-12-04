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
package org.hl7.fhir.uml.conformance.graph;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.conformance.svg.Box;
import org.hl7.fhir.uml.conformance.svg.SvgModel;

/**
 * What the graph-invariant checker sees of a graph-family drawing (graph-layout.md section 14, items 1 to 3): node
 * boxes and cluster boxes by qualified name, and links with their ends, a sampled polyline and their label boxes.
 * Built from an SVG ({@link #fromSvg}) or directly by a test from a layout result.
 */
public final class GraphDrawing {

  /**
   * A drawn link: end names, the path as x,y pairs, the boxes of its texts, and the index of its object in the source
   * {@link SvgModel} (-1 when not read from an SVG).
   */
  public record Link(String from, String to, double[] poly, List<Box> labels, int object) {}

  public double width;
  public double height;
  /**
   * The size of one layout unit in this drawing: 1, or the factor of a {@code scale} statement. The oracle multiplies
   * every number of a scaled drawing, gaps included, and the node-gap floor (I10) is a layout quantity.
   */
  public double unit = 1;
  /** The node-gap floor of I10 in layout units: 17 unless the source declares a smaller {@code nodesep}. */
  public double gapFloor = GraphInvariants.GAP_FLOOR;
  public final Map<String, Box> nodes = new LinkedHashMap<>();
  public final Map<String, Box> clusters = new LinkedHashMap<>();
  public final List<Link> links = new ArrayList<>();

  /** The cluster a node or cluster belongs to by its qualified name ({@code a.b.C} is in {@code a.b}), or null. */
  public static String containerOf(String qualified) {
    int i = qualified.lastIndexOf('.');
    return i < 0 ? null : qualified.substring(0, i);
  }

  /**
   * Reads entities (nodes; notes count as nodes), clusters and links from an extracted SVG. Link polylines come from
   * the link's path and line shapes, labels from its texts.
   */
  public static GraphDrawing fromSvg(SvgModel m) {
    GraphDrawing d = new GraphDrawing();
    d.width = m.width;
    d.height = m.height;
    for (SvgModel.Obj o : m.objects) {
      if (o.name().isEmpty()) {
        continue;
      }
      if (o.kind().equals("entity")) {
        d.nodes.putIfAbsent(o.name(), o.box());
      } else if (o.kind().equals("cluster")) {
        d.clusters.putIfAbsent(o.name(), o.box());
      }
    }
    for (int i = 0; i < m.objects.size(); i++) {
      SvgModel.Obj l = m.objects.get(i);
      if (!l.kind().equals("link")) {
        continue;
      }
      List<Double> pts = new ArrayList<>();
      for (SvgModel.Shape s : m.shapes) {
        if (s.owner() == i && (s.kind().equals("path") || s.kind().equals("line"))) {
          for (double v : s.poly()) {
            pts.add(v);
          }
        }
      }
      double[] poly = new double[pts.size()];
      for (int k = 0; k < poly.length; k++) {
        poly[k] = pts.get(k);
      }
      List<Box> labels = new ArrayList<>();
      for (SvgModel.Text t : m.texts) {
        if (t.owner() == i) {
          labels.add(t.box());
        }
      }
      d.links.add(new Link(m.nameOfRef(l.end1()), m.nameOfRef(l.end2()), poly, labels, i));
    }
    return d;
  }
}
