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

package org.hl7.fhir.uml.conformance.svg;

import java.util.ArrayList;
import java.util.List;

/**
 * Normalised model of one SVG image: what the comparator sees. Built by {@link SvgExtractor} from
 * either the oracle's SVG or ours.
 */
public final class SvgModel {

  /** A text run. {@code length} is the declared textLength, or -1 when absent. */
  public record Text(
      String text,
      double x,
      double y,
      double size,
      double length,
      String fill,
      String weight,
      String style,
      String decoration,
      String family,
      Box box,
      int owner) {}

  /** A hyperlink wrapping text and/or shapes. */
  public record Link(String href, String title, String target, String text, Box box, int owner) {}

  /**
   * A drawn shape. {@code kind} is rect, ellipse, line, polygon or path. {@code poly} is the flattened
   * outline or stroke as x,y pairs (empty for rect and ellipse); for lines and paths its first and last
   * points are the start and end.
   */
  public record Shape(
      String kind,
      Box box,
      String fill,
      String stroke,
      String dash,
      double strokeWidth,
      double[] poly,
      int owner) {}

  /**
   * A diagram-level object found through structural markers: a {@code g} element with a class or a
   * qualified name. {@code parent} is the index of the enclosing object or -1.
   */
  public record Obj(
      String kind,
      String name,
      String uid,
      String end1,
      String end2,
      String linkType,
      String id,
      String title,
      int sourceLine,
      int parent,
      Box box) {}

  public double width;
  public double height;
  /** A floored viewport extent, used when the SVG omits an explicit dimension. */
  public boolean widthFromViewBox;
  public boolean heightFromViewBox;
  public String diagramType = "";
  public String background = "";
  public String generator = "";
  public boolean hasTransforms;
  public final List<Text> texts = new ArrayList<>();
  public final List<Link> links = new ArrayList<>();
  public final List<Shape> shapes = new ArrayList<>();
  public final List<Obj> objects = new ArrayList<>();

  /** Resolves an end reference (an entity uid or element id) to the object's qualified name. */
  public String nameOfRef(String ref) {
    Obj o = find(ref);
    return o != null && !o.name().isEmpty() ? o.name() : (ref == null ? "" : ref);
  }

  /** The object whose uid or id equals {@code ref}, preferring one that has a name; null if none. */
  public Obj find(String ref) {
    if (ref == null || ref.isEmpty()) {
      return null;
    }
    Obj fallback = null;
    for (Obj o : objects) {
      if (ref.equals(o.uid()) || ref.equals(o.id())) {
        if (!o.name().isEmpty()) {
          return o;
        }
        if (fallback == null) {
          fallback = o;
        }
      }
    }
    return fallback;
  }

  /** Number of objects carrying structural markers (class or qualified name). */
  public int markerCount() {
    return objects.size();
  }
}
