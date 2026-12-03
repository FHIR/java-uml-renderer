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
package org.hl7.fhir.uml.draw.shapes;

import java.util.ArrayList;
import java.util.List;

import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;

/**
 * Outlines of containers (clusters), spec description.md section 5.2: given the cluster's size and the width of its
 * bold title, the outline elements (fill none unless the style says otherwise) and where the title goes. The size of a
 * cluster comes from the layout (spec 5.3), not from here.
 */
public final class ContainerShapes {

  /** The container keywords that have an outline of their own. */
  public enum ContainerKind {
    RECTANGLE, CARD, STORAGE, ARTIFACT, COMPONENT, FRAME, PACKAGE, FOLDER, NODE, DATABASE, FILE, QUEUE, STACK,
    HEXAGON, ACTION, PROCESS
  }

  /**
   * A built outline.
   *
   * @param elements      the outline, relative to the cluster's top left corner
   * @param titleX        the left edge of the title text (its centre when {@code titleCentred})
   * @param titleBaseline the baseline of the (14 px bold) title
   * @param titleCentred  the title is centred on {@code titleX}
   */
  public record Outline(List<Element> elements, double titleX, double titleBaseline, boolean titleCentred) {
    public Outline {
      elements = List.copyOf(elements);
    }
  }

  private ContainerShapes() {
  }

  /** The outline stroke of a container: width 1, or 1.5 and black for the tabbed kinds (package, folder). */
  public static Stroke defaultStroke(ContainerKind kind) {
    boolean tabbed = kind == ContainerKind.PACKAGE || kind == ContainerKind.FOLDER;
    return Stroke.of(Paint.of(tabbed ? "#000" : "#181818"), tabbed ? 1.5 : 1);
  }

  /**
   * Builds an outline.
   *
   * @param kind       the container keyword
   * @param w          the cluster width
   * @param h          the cluster height
   * @param titleWidth the width of the bold title text (tab width of the tabbed kinds)
   * @param fill       the fill ({@link Paint#NONE} by default: the children are drawn on top)
   * @param line       the outline stroke
   * @param rx         the corner radius of rounded kinds
   */
  public static Outline outline(ContainerKind kind, double w, double h, double titleWidth, Paint fill, Stroke line,
      double rx) {
    List<Element> els = new ArrayList<>();
    double centre = (w - titleWidth) / 2;
    switch (kind) {
      case RECTANGLE:
        els.add(Rect.rounded(0, 0, w, h, rx, rx, fill, line));
        return new Outline(els, centre, 15.535, false);
      case CARD:
        els.add(Rect.rounded(0, 0, w, h, rx, rx, fill, line));
        els.add(new Line(0, 20.488, w, 20.488, line));
        return new Outline(els, centre, 15.535, false);
      case STORAGE:
        els.add(Rect.rounded(0, 0, w, h, 35, 35, fill, line));
        return new Outline(els, centre, 20.535, false);
      case ARTIFACT:
        els.add(Rect.rounded(0, 0, w, h, rx, rx, fill, line));
        els.add(new Polygon(points(w - 17, 5, w - 17, 19, w - 5, 19, w - 5, 11, w - 11, 5, w - 17, 5), fill,
            line.mitred()));
        els.add(new Line(w - 11, 5, w - 11, 11, line));
        els.add(new Line(w - 5, 11, w - 11, 11, line));
        return new Outline(els, centre, 15.535, false);
      case COMPONENT:
        els.add(Rect.rounded(0, 0, w, h, rx, rx, fill, line));
        els.add(Rect.of(w - 20, 5, 15, 10, fill, line));
        els.add(Rect.of(w - 22, 7, 4, 2, fill, line));
        els.add(Rect.of(w - 22, 11, 4, 2, fill, line));
        return new Outline(els, centre, 26.535, false);
      case FRAME: {
        els.add(Rect.rounded(0, 0, w, h, rx, rx, fill, line));
        double t = titleWidth + 10;
        els.add(new PathShape(new PathData().moveTo(t, 0).lineTo(t, 9.488).lineTo(t - 10, 19.488).lineTo(0, 19.488),
            Paint.NONE, line));
        return new Outline(els, 3, 14.535, false);
      }
      case PACKAGE:
      case FOLDER: {
        double t = titleWidth;
        PathData p = new PathData().moveTo(2.5, 0).lineTo(t + 3.5, 0).arcTo(3.75, 3.75, 0, false, true, t + 6, 2.5)
            .lineTo(t + 13, 22.488).lineTo(w - 2.5, 22.488).arcTo(2.5, 2.5, 0, false, true, w, 24.988)
            .lineTo(w, h - 2.5).arcTo(2.5, 2.5, 0, false, true, w - 2.5, h).lineTo(2.5, h)
            .arcTo(2.5, 2.5, 0, false, true, 0, h - 2.5).lineTo(0, 2.5).arcTo(2.5, 2.5, 0, false, true, 2.5, 0);
        els.add(new PathShape(p, fill, line));
        els.add(new Line(0, 22.488, t + 13, 22.488, line));
        return new Outline(els, 4, 15.535, false);
      }
      case NODE:
        els.add(new Polygon(points(0, 10, 10, 0, w, 0, w, h - 10, w - 10, h, 0, h, 0, 10), fill, line.mitred()));
        els.add(new Line(w - 10, 10, w, 0, line));
        els.add(new Line(0, 10, w - 10, 10, line));
        els.add(new Line(w - 10, 10, w - 10, h, line));
        return new Outline(els, (w - 10 - titleWidth) / 2 + 1, 26.535, false);
      case DATABASE: {
        double m = w / 2;
        els.add(new PathShape(new PathData().moveTo(0, 10).cubicTo(0, 0, m, 0, m, 0).cubicTo(m, 0, w, 0, w, 10)
            .lineTo(w, h - 10).cubicTo(w, h, m, h, m, h).cubicTo(m, h, 0, h, 0, h - 10).lineTo(0, 10), fill, line));
        els.add(new PathShape(new PathData().moveTo(0, 10).cubicTo(0, 20, m, 20, m, 20).cubicTo(m, 20, w, 20, w, 10),
            Paint.NONE, line));
        return new Outline(els, centre, 35.535, false);
      }
      case FILE:
        els.add(new PathShape(new PathData().moveTo(0, 2.5).lineTo(0, h - 2.5).arcTo(2.5, 2.5, 0, false, false, 2.5, h)
            .lineTo(w - 2.5, h).arcTo(2.5, 2.5, 0, false, false, w, h - 2.5).lineTo(w, 10).lineTo(w - 10, 0)
            .lineTo(2.5, 0).arcTo(2.5, 2.5, 0, false, false, 0, 2.5), fill, line));
        els.add(new PathShape(new PathData().moveTo(w - 10, 0).lineTo(w - 10, 7.5)
            .arcTo(2.5, 2.5, 0, false, false, w - 7.5, 10).lineTo(w, 10), Paint.NONE, line));
        return new Outline(els, centre, 15.535, false);
      case QUEUE: {
        double m = h / 2;
        els.add(new PathShape(new PathData().moveTo(5, 0).lineTo(w - 5, 0).cubicTo(w, 0, w, m, w, m)
            .cubicTo(w, m, w, h, w - 5, h).lineTo(5, h).cubicTo(0, h, 0, m, 0, m).cubicTo(0, m, 0, 0, 5, 0), fill,
            line));
        els.add(new PathShape(new PathData().moveTo(w - 5, 0).cubicTo(w - 10, 0, w - 10, m, w - 10, m)
            .cubicTo(w - 10, h, w - 5, h, w - 5, h), Paint.NONE, line));
        return new Outline(els, centre, 15.535, false);
      }
      case STACK:
        els.add(Rect.rounded(15, 0, w - 30, h, 2.5, 2.5, fill, Stroke.of(Paint.NONE, 0)));
        els.add(new PathShape(new PathData().moveTo(0, 0).lineTo(12.5, 0).arcTo(2.5, 2.5, 0, false, true, 15, 2.5)
            .lineTo(15, h - 2.5).arcTo(2.5, 2.5, 0, false, false, 17.5, h).lineTo(w - 17.5, h)
            .arcTo(2.5, 2.5, 0, false, false, w - 15, h - 2.5).lineTo(w - 15, 2.5)
            .arcTo(2.5, 2.5, 0, false, true, w - 12.5, 0).lineTo(w, 0), Paint.NONE, line));
        return new Outline(els, centre, 26.535, false);
      case HEXAGON:
        els.add(new PathShape(new PathData().moveTo(0, h / 2).lineTo(11, 0).lineTo(w - 11, 0).lineTo(w, h / 2)
            .lineTo(w - 11, h).lineTo(11, h).lineTo(0, h / 2), Paint.NONE, line));
        return new Outline(els, centre, 15.535, false);
      case ACTION:
        els.add(new Polygon(points(0, 0, w - 10, 0, w, h / 2, w - 10, h, 0, h), fill, line.mitred()));
        return new Outline(els, centre, 15.535, false);
      default:
        els.add(new Polygon(points(0, 0, w - 10, 0, w, h / 2, w - 10, h, 0, h, 10, h / 2), fill, line.mitred()));
        return new Outline(els, centre, 15.535, false);
    }
  }

  private static List<Point> points(double... xy) {
    List<Point> pts = new ArrayList<>();
    for (int i = 0; i < xy.length; i += 2) {
      pts.add(new Point(xy[i], xy[i + 1]));
    }
    return pts;
  }
}
