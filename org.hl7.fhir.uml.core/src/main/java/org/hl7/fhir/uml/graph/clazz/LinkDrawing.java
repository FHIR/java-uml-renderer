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
package org.hl7.fhir.uml.graph.clazz;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.layout.Coord;

/**
 * The end glyphs of a relation (class.md section 4, the CLS-09 and CLS-10 probes): arrow heads, triangles, diamonds,
 * crow's feet, circles, squares and crosses, each drawn at the point where the edge meets the end's outline and
 * pointing along the edge.
 */
final class LinkDrawing {

  private LinkDrawing() {
  }

  /** How far the line stops short of the outline to leave room for the glyph. */
  static double inset(Relation.End end) {
    return switch (end) {
      case NONE, LOLLIPOP -> 0;
      case ARROW, SQUARE -> 5;
      case OPEN_ARROW, CROSS, CROW_MANY, CROW_ONE, CROW_ONE_MANY -> 8;
      case EXTENDS -> 18;
      case COMPOSITION, AGGREGATION, CIRCLE -> 12;
      case NESTED -> 16;
      case CROW_ZERO_ONE -> 15;
      case CROW_ZERO_MANY -> 18;
    };
  }

  /** The {@code data-link-type} of a relation, or null when the oracle writes none. */
  static String linkType(Relation.End a, Relation.End b) {
    Relation.End[] order = {Relation.End.EXTENDS, Relation.End.COMPOSITION, Relation.End.AGGREGATION};
    for (Relation.End e : order) {
      if (a == e || b == e) {
        return switch (e) {
          case EXTENDS -> "extension";
          case COMPOSITION -> "composition";
          default -> "aggregation";
        };
      }
    }
    if (many(a) || many(b)) {
      return "crowfoot";
    }
    if (a == Relation.End.NESTED || b == Relation.End.NESTED) {
      return "nested";
    }
    if (a == Relation.End.ARROW || b == Relation.End.ARROW || a == Relation.End.OPEN_ARROW
        || b == Relation.End.OPEN_ARROW) {
      return "dependency";
    }
    if (a == Relation.End.CROSS || b == Relation.End.CROSS) {
      return "not_navigable";
    }
    if (plainless(a) || plainless(b)) {
      return null;
    }
    return "association";
  }

  private static boolean many(Relation.End e) {
    return e == Relation.End.CROW_MANY || e == Relation.End.CROW_ONE_MANY || e == Relation.End.CROW_ZERO_MANY;
  }

  private static boolean plainless(Relation.End e) {
    return e == Relation.End.SQUARE || e == Relation.End.CIRCLE || e == Relation.End.LOLLIPOP;
  }

  /**
   * The glyph for {@code end} whose tip is {@code tip} (on the outline) and which points along {@code u} (a unit vector
   * from the line towards the outline).
   */
  static List<Element> glyph(Relation.End end, Coord tip, double ux, double uy, Paint colour, double width) {
    List<Element> out = new ArrayList<>();
    double nx = -uy;
    double ny = ux;
    Stroke s = Stroke.of(colour, width);
    Stroke mitred = s.mitred();
    double tx = tip.x();
    double ty = tip.y();
    switch (end) {
      case ARROW -> out.add(poly(colour, mitred, tx, ty, tx - 9 * ux + 4 * nx, ty - 9 * uy + 4 * ny, tx - 5 * ux,
          ty - 5 * uy, tx - 9 * ux - 4 * nx, ty - 9 * uy - 4 * ny));
      case OPEN_ARROW -> out.add(poly(colour, mitred, tx, ty, tx - 8 * ux + 3 * nx, ty - 8 * uy + 3 * ny,
          tx - 8 * ux - 3 * nx, ty - 8 * uy - 3 * ny));
      case EXTENDS -> out.add(poly(Paint.NONE, mitred, tx, ty, tx - 18 * ux + 6 * nx, ty - 18 * uy + 6 * ny,
          tx - 18 * ux - 6 * nx, ty - 18 * uy - 6 * ny));
      case COMPOSITION, AGGREGATION -> out.add(poly(end == Relation.End.COMPOSITION ? colour : Paint.NONE, mitred,
          tx, ty, tx - 6 * ux + 4 * nx, ty - 6 * uy + 4 * ny, tx - 12 * ux, ty - 12 * uy, tx - 6 * ux - 4 * nx,
          ty - 6 * uy - 4 * ny));
      case NESTED -> {
        double cx = tx - 8 * ux;
        double cy = ty - 8 * uy;
        out.add(new Ellipse(cx, cy, 8, 8, Paint.WHITE, s));
        out.add(new Line(cx - 8 * ux, cy - 8 * uy, cx + 8 * ux, cy + 8 * uy, s));
        out.add(new Line(cx + 8 * nx, cy + 8 * ny, cx - 8 * nx, cy - 8 * ny, s));
      }
      case CROSS -> {
        double cx = tx - 9 * ux;
        double cy = ty - 9 * uy;
        PathData d = new PathData();
        d.moveTo(cx + 4 * ux + 4 * nx, cy + 4 * uy + 4 * ny).lineTo(cx - 4 * ux - 4 * nx, cy - 4 * uy - 4 * ny)
            .moveTo(cx + 4 * ux - 4 * nx, cy + 4 * uy - 4 * ny).lineTo(cx - 4 * ux + 4 * nx, cy - 4 * uy + 4 * ny);
        out.add(new PathShape(d, Paint.NONE, s));
      }
      case SQUARE -> out.add(Rect.of(tx - 5, ty - 5, 10, 10, Paint.WHITE, Stroke.of(colour, 1.5)));
      case CIRCLE -> out.add(new Ellipse(tx - 6 * ux, ty - 6 * uy, 6, 6, Paint.WHITE, Stroke.of(colour, 1.5)));
      case LOLLIPOP -> {
        double cx = tx + 4 * ux;
        double cy = ty + 4 * uy;
        PathData d = new PathData();
        d.moveTo(cx - 8.457 * ux + 8.457 * nx, cy - 8.457 * uy + 8.457 * ny)
            .arcTo(9, 9, 0, false, false, cx - 8.457 * ux - 8.457 * nx, cy - 8.457 * uy - 8.457 * ny);
        out.add(new PathShape(d, Paint.NONE, Stroke.of(colour, 1.5)));
      }
      case CROW_MANY -> fan(out, s, tx, ty, ux, uy, nx, ny, 8);
      case CROW_ONE -> {
        bar(out, s, tx, ty, ux, uy, nx, ny, 4);
        bar(out, s, tx, ty, ux, uy, nx, ny, 7);
        out.add(new Line(tx - 8 * ux, ty - 8 * uy, tx, ty, s));
      }
      case CROW_ONE_MANY -> {
        fan(out, s, tx, ty, ux, uy, nx, ny, 6);
        bar(out, s, tx, ty, ux, uy, nx, ny, 10);
      }
      case CROW_ZERO_MANY -> {
        fan(out, s, tx, ty, ux, uy, nx, ny, 6);
        out.add(new Ellipse(tx - 14 * ux, ty - 14 * uy, 4, 4, Paint.NONE, s));
      }
      case CROW_ZERO_ONE -> {
        out.add(new Line(tx - 11 * ux, ty - 11 * uy, tx, ty, s));
        out.add(new Ellipse(tx - 11 * ux, ty - 11 * uy, 4, 4, Paint.NONE, s));
        bar(out, s, tx, ty, ux, uy, nx, ny, 4);
      }
      default -> {
        // NONE
      }
    }
    return out;
  }

  private static void fan(List<Element> out, Stroke s, double tx, double ty, double ux, double uy, double nx,
      double ny, double spread) {
    double bx = tx - 8 * ux;
    double by = ty - 8 * uy;
    out.add(new Line(bx, by, tx + spread * nx, ty + spread * ny, s));
    out.add(new Line(bx, by, tx - spread * nx, ty - spread * ny, s));
    out.add(new Line(bx, by, tx, ty, s));
  }

  private static void bar(List<Element> out, Stroke s, double tx, double ty, double ux, double uy, double nx,
      double ny, double at) {
    double cx = tx - at * ux;
    double cy = ty - at * uy;
    out.add(new Line(cx - 4 * nx, cy - 4 * ny, cx + 4 * nx, cy + 4 * ny, s));
  }

  private static Polygon poly(Paint fill, Stroke s, double... xy) {
    List<Point> pts = new ArrayList<>();
    for (int i = 0; i + 1 < xy.length; i += 2) {
      pts.add(new Point(round(xy[i]), round(xy[i + 1])));
    }
    pts.add(pts.get(0));
    return new Polygon(pts, fill, s);
  }

  private static double round(double v) {
    return Math.round(v * 1000) / 1000.0;
  }
}
