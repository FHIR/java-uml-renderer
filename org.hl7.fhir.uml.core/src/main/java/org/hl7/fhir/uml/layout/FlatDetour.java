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

/** Corridor for a flat edge spanning neighbours in the first rank of a left-to-right state diagram (D2). */
record FlatDetour(Coord firstJoint, Coord lastJoint, double offset, double nodeSep) {

  List<Coord> fit(Box tail, Box head) {
    boolean ascending = firstJoint.x() <= lastJoint.x();
    double column = firstJoint.y() + offset;
    double tailLimit = ascending ? tail.right() + nodeSep / 2 : tail.x() - nodeSep / 2;
    double headLimit = ascending ? head.x() - nodeSep / 2 : head.right() + nodeSep / 2;
    Coord start = new Coord(tail.centerX(), tail.centerY());
    Coord end = new Coord(head.centerX(), head.centerY());
    List<Coord> vertices = new ArrayList<>(6);
    vertices.add(start);
    addCorner(vertices, start, firstJoint, tailLimit, column);
    vertices.add(firstJoint);
    vertices.add(lastJoint);
    addCorner(vertices, end, lastJoint, headLimit, column);
    vertices.add(end);
    return Geometry.fit(vertices, path -> {
      double[] samples = Geometry.sample(path, 64);
      for (int i = 0; i < samples.length; i += 2) {
        double x = samples[i];
        double y = samples[i + 1];
        double bound;
        if (ascending ? x <= tailLimit : x >= tailLimit) {
          bound = tail.bottom();
        } else if (ascending ? x >= headLimit : x <= headLimit) {
          bound = head.bottom();
        } else if (x >= Math.min(firstJoint.x(), lastJoint.x()) && x <= Math.max(firstJoint.x(), lastJoint.x())) {
          bound = firstJoint.y();
        } else {
          bound = column;
        }
        if (y > bound + 1e-7 || y < column - 2 * offset - 1e-7) {
          return false;
        }
      }
      return true;
    });
  }

  private static void addCorner(List<Coord> vertices, Coord centre, Coord joint, double limit, double column) {
    if (limit <= Math.min(centre.x(), joint.x()) || limit >= Math.max(centre.x(), joint.x())) {
      return;
    }
    double atLimit = centre.y() + (joint.y() - centre.y()) * (limit - centre.x()) / (joint.x() - centre.x());
    if (atLimit > column) {
      vertices.add(new Coord(limit, column));
    }
  }
}
