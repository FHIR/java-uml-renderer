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

import org.hl7.fhir.uml.draw.Ellipse;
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
 * Display-list builders for the element shapes of description diagrams. Each builder takes the size of the label block
 * (its widest line and its total height, stereotype lines included) and a {@link ShapeStyle}, and returns a
 * {@link Shape}: the elements with the origin at the shape's top left corner, the shape's size and where the label
 * goes. Sizes and drawings are those of {@code docs/spec/description.md} section 4, measured on the oracle's output;
 * the formulas are in decision 0801. Pure functions: no text is measured and nothing is drawn here.
 */
public final class Shapes {

  /** The pitch of a 14 px line of text. */
  public static final double LINE = 16.488;

  private static final double CORNER_STORAGE = 35;
  /** The measured cloud outline of the one-glyph label {@code A}, as control points; scaled for other sizes. */
  private static final double[][] CLOUD = {
      {160.07, 20.436}, {162.315, 13.565}, {166.844, 11.266}, {172.539, 17.033}, {178.148, 12.565},
      {182.406, 14.488}, {184.557, 20.865}, {194.166, 21.273}, {195.745, 29.349}, {191.321, 36.019},
      {196.513, 44.349}, {192.875, 50.914}, {183.342, 51.796}, {184.557, 59.709}, {179.678, 63.453},
      {172.267, 61.111}, {162.678, 63.716}, {159.026, 60.311}, {160.737, 50.563}, {153.367, 49.83},
      {149.451, 43.906}, {154.185, 37.226}, {146.531, 29.569}, {149.507, 21.708}, {160.07, 20.436}};
  private static final double CLOUD_MIN_X = 146.531;
  private static final double CLOUD_MIN_Y = 11.266;
  private static final double CLOUD_W = 49.982;
  private static final double CLOUD_H = 52.45;
  /** The extent of the drawn curve of the cloud outline (the curve stays inside its control points). */
  private static final double CLOUD_CURVE_MIN_X = 149.897;
  private static final double CLOUD_CURVE_MIN_Y = 13.759;
  private static final double CLOUD_CURVE_W = 43.794;
  private static final double CLOUD_CURVE_H = 48.195;

  private Shapes() {
  }

  /**
   * Builds the shape of an element.
   *
   * @param kind       which shape
   * @param textWidth  the width of the widest line of the label block (stereotype lines included)
   * @param textHeight the height of the label block (lines times the line pitch, stereotype lines included)
   * @param style      colours and variants
   */
  public static Shape entity(ShapeKind kind, double textWidth, double textHeight, ShapeStyle style) {
    double tw = Math.max(0, textWidth);
    double th = Math.max(0, textHeight);
    double s = style.stereotyped() ? 1 : 0;
    return switch (kind) {
      case RECTANGLE -> rectangle(tw + 20 + 2 * s, th + 20, 10 + s, 10, style, style.rx());
      case CARD -> rectangle(tw + 20 + 2 * s, th + 6, 10 + s, 3, style, style.rx());
      case STORAGE -> rectangle(tw + 20 + 2 * s, th + 20, 10 + s, 10, style, CORNER_STORAGE);
      case FILE -> file(tw + 20 + 2 * s, th + 20, 10 + s, 10, style);
      case ARTIFACT -> artifact(tw + 30 + 2 * s, th + 23, 10 + s, 13, style);
      case DATABASE -> database(tw + 20 + 2 * s, th + 29, 10 + s, 24, style);
      case QUEUE -> queue(tw + 20 + 2 * s, th + 10, 5 + s, 5, style);
      case STACK -> stack(tw + 50 + 2 * s, th + 20, 25 + s, 10, style);
      case COLLECTIONS -> collections(tw + 20 + 2 * s, th + 20, 8 + s, 8, style);
      case FOLDER -> folder(Math.max(70, tw + 30 + 2 * s), th + 38, 10 + s, 28, style);
      case NODE -> node(tw + 40 + 2 * s, th + 30, 15 + s, 20, style);
      case FRAME -> frame(tw + 40 + 2 * s, th + 30, 15 + s, 20, style);
      case COMPONENT -> component(tw, th, s, style);
      case ACTION -> action(tw + 30 + 2 * s, th + 20, 10 + s, 10, style);
      case PROCESS -> process(tw + 40 + 2 * s, th + 20, 20 + s, 10, style);
      case PERSON -> person(tw + 20 + 2 * s, th + 20, 10 + s, style);
      case CLOUD -> cloud(tw + 36, th + 36, th, style);
      case USECASE -> usecase(tw, th, style);
      case ACTOR -> actor(tw, style);
      case INTERFACE -> figure(16, 16, tw, 25, List.of(new Ellipse(8, 8, 8, 8, style.fill(), style.line())));
      case BOUNDARY -> boundary(tw, style);
      case CONTROL -> control(tw, style);
      case ENTITY -> entityFigure(tw, style);
      case LABEL -> new Shape(tw, th, List.of(), 0, 0, false, false);
    };
  }

  // ------------------------------------------------------------------------------------------------ helpers

  private static Stroke mitred(ShapeStyle style) {
    return style.line().mitred();
  }

  private static Polygon poly(ShapeStyle style, double... xy) {
    List<Point> pts = new ArrayList<>();
    for (int i = 0; i < xy.length; i += 2) {
      pts.add(new Point(xy[i], xy[i + 1]));
    }
    return new Polygon(pts, style.fill(), mitred(style));
  }

  private static Line line(ShapeStyle style, double x1, double y1, double x2, double y2) {
    return new Line(x1, y1, x2, y2, style.line());
  }

  private static Shape boxed(double w, double h, double textX, double textTop, List<Element> els) {
    return new Shape(w, h, els, textX, textTop, false, false);
  }

  // ------------------------------------------------------------------------------------------------ boxed kinds

  private static Shape rectangle(double w, double h, double tx, double ty, ShapeStyle style, double rx) {
    return boxed(w, h, tx, ty,
        List.of(Rect.rounded(0, 0, w, h, rx, rx, style.fill(), style.line())));
  }

  private static Shape file(double w, double h, double tx, double ty, ShapeStyle style) {
    PathData page = new PathData().moveTo(0, 2.5).lineTo(0, h - 2.5).arcTo(2.5, 2.5, 0, false, false, 2.5, h)
        .lineTo(w - 2.5, h).arcTo(2.5, 2.5, 0, false, false, w, h - 2.5).lineTo(w, 10).lineTo(w - 10, 0)
        .lineTo(2.5, 0).arcTo(2.5, 2.5, 0, false, false, 0, 2.5);
    PathData fold = new PathData().moveTo(w - 10, 0).lineTo(w - 10, 7.5).arcTo(2.5, 2.5, 0, false, false, w - 7.5, 10)
        .lineTo(w, 10);
    return boxed(w, h, tx, ty, List.of(new PathShape(page, style.fill(), style.line()),
        new PathShape(fold, style.fill(), style.line())));
  }

  private static Shape artifact(double w, double h, double tx, double ty, ShapeStyle style) {
    return boxed(w, h, tx, ty, List.of(Rect.rounded(0, 0, w, h, style.rx(), style.rx(), style.fill(), style.line()),
        poly(style, w - 17, 5, w - 17, 19, w - 5, 19, w - 5, 11, w - 11, 5, w - 17, 5),
        line(style, w - 11, 5, w - 11, 11), line(style, w - 5, 11, w - 11, 11)));
  }

  private static Shape database(double w, double h, double tx, double ty, ShapeStyle style) {
    double m = w / 2;
    PathData body = new PathData().moveTo(0, 10).cubicTo(0, 0, m, 0, m, 0).cubicTo(m, 0, w, 0, w, 10)
        .lineTo(w, h - 10).cubicTo(w, h, m, h, m, h).cubicTo(m, h, 0, h, 0, h - 10).lineTo(0, 10);
    PathData lid = new PathData().moveTo(0, 10).cubicTo(0, 20, m, 20, m, 20).cubicTo(m, 20, w, 20, w, 10);
    return boxed(w, h, tx, ty, List.of(new PathShape(body, style.fill(), style.line()),
        new PathShape(lid, Paint.NONE, style.line())));
  }

  private static Shape queue(double w, double h, double tx, double ty, ShapeStyle style) {
    double m = h / 2;
    PathData tube = new PathData().moveTo(5, 0).lineTo(w - 5, 0).cubicTo(w, 0, w, m, w, m).cubicTo(w, m, w, h, w - 5, h)
        .lineTo(5, h).cubicTo(0, h, 0, m, 0, m).cubicTo(0, m, 0, 0, 5, 0);
    PathData arc = new PathData().moveTo(w - 5, 0).cubicTo(w - 10, 0, w - 10, m, w - 10, m)
        .cubicTo(w - 10, h, w - 5, h, w - 5, h);
    return boxed(w, h, tx, ty, List.of(new PathShape(tube, style.fill(), style.line()),
        new PathShape(arc, Paint.NONE, style.line())));
  }

  private static Shape stack(double w, double h, double tx, double ty, ShapeStyle style) {
    PathData brackets = new PathData().moveTo(0, 0).lineTo(12.5, 0).arcTo(2.5, 2.5, 0, false, true, 15, 2.5)
        .lineTo(15, h - 2.5).arcTo(2.5, 2.5, 0, false, false, 17.5, h).lineTo(w - 17.5, h)
        .arcTo(2.5, 2.5, 0, false, false, w - 15, h - 2.5).lineTo(w - 15, 2.5)
        .arcTo(2.5, 2.5, 0, false, true, w - 12.5, 0).lineTo(w, 0);
    Stroke none = Stroke.of(Paint.NONE, 0);
    return boxed(w, h, tx, ty, List.of(Rect.rounded(15, 0, w - 30, h, 2.5, 2.5, style.fill(), none),
        new PathShape(brackets, Paint.NONE, style.line())));
  }

  private static Shape collections(double w, double h, double tx, double ty, ShapeStyle style) {
    return boxed(w, h, tx, ty, List.of(
        Rect.rounded(4, 4, w - 4, h - 4, style.rx(), style.rx(), style.fill(), style.line()),
        Rect.rounded(0, 0, w - 4, h - 4, style.rx(), style.rx(), style.fill(), style.line())));
  }

  private static Shape folder(double w, double h, double tx, double ty, ShapeStyle style) {
    PathData p = new PathData().moveTo(2.5, 0).lineTo(43.5, 0).arcTo(3.75, 3.75, 0, false, true, 46, 2.5).lineTo(53, 21)
        .lineTo(w - 2.5, 21).arcTo(2.5, 2.5, 0, false, true, w, 23.5).lineTo(w, h - 2.5)
        .arcTo(2.5, 2.5, 0, false, true, w - 2.5, h).lineTo(2.5, h).arcTo(2.5, 2.5, 0, false, true, 0, h - 2.5)
        .lineTo(0, 2.5).arcTo(2.5, 2.5, 0, false, true, 2.5, 0);
    return boxed(w, h, tx, ty, List.of(new PathShape(p, style.fill(), style.line()), line(style, 0, 21, 53, 21)));
  }

  private static Shape node(double w, double h, double tx, double ty, ShapeStyle style) {
    return boxed(w, h, tx, ty, List.of(poly(style, 0, 10, 10, 0, w, 0, w, h - 10, w - 10, h, 0, h, 0, 10),
        line(style, w - 10, 10, w, 0), line(style, 0, 10, w - 10, 10), line(style, w - 10, 10, w - 10, h)));
  }

  /** The tab of a frame is a third of the frame's width wide (measured on every frame probe). */
  private static Shape frame(double w, double h, double tx, double ty, ShapeStyle style) {
    double t = w / 3;
    PathData tab = new PathData().moveTo(t, 0).lineTo(t, 5).lineTo(t - 7, 12).lineTo(0, 12);
    return boxed(w, h, tx, ty, List.of(Rect.rounded(0, 0, w, h, style.rx(), style.rx(), style.fill(), style.line()),
        new PathShape(tab, Paint.NONE, style.line())));
  }

  private static Shape component(double tw, double th, double s, ShapeStyle style) {
    switch (style.component()) {
      case RECTANGLE:
        return rectangle(tw + 20 + 2 * s, th + 20, 10 + s, 10, style, style.rx());
      case UML1: {
        double w = tw + 25 + 2 * s;
        double h = th + 20;
        double bw = w - 5;
        return boxed(w, h, 15 + s, 10, List.of(
            Rect.rounded(5, 0, bw, h, style.rx(), style.rx(), style.fill(), style.line()),
            Rect.of(0, 5, 10, 5, style.fill(), style.line()), Rect.of(0, h - 10, 10, 5, style.fill(), style.line())));
      }
      default: {
        double w = tw + 40 + 2 * s;
        double h = th + 30;
        return boxed(w, h, 15 + s, 20, List.of(
            Rect.rounded(0, 0, w, h, style.rx(), style.rx(), style.fill(), style.line()),
            Rect.of(w - 20, 5, 15, 10, style.fill(), style.line()), Rect.of(w - 22, 7, 4, 2, style.fill(), style.line()),
            Rect.of(w - 22, 11, 4, 2, style.fill(), style.line())));
      }
    }
  }

  private static Shape action(double w, double h, double tx, double ty, ShapeStyle style) {
    return boxed(w, h, tx, ty, List.of(poly(style, 0, 0, w - 10, 0, w, h / 2, w - 10, h, 0, h)));
  }

  private static Shape process(double w, double h, double tx, double ty, ShapeStyle style) {
    return boxed(w, h, tx, ty, List.of(poly(style, 0, 0, w - 10, 0, w, h / 2, w - 10, h, 0, h, 10, h / 2)));
  }

  private static Shape person(double w, double hRect, double tx, ShapeStyle style) {
    double r = 0.21 * Math.sqrt(w * hRect);
    return boxed(w, hRect + 2 * r, tx, 2 * r + 10, List.of(
        new Ellipse(w / 2, r, r, r, style.fill(), style.line()),
        Rect.rounded(0, 2 * r, w, hRect, r, r, style.fill(), style.line())));
  }

  /**
   * The cloud: the measured outline of the one-glyph cloud stretched to {@code w x h} (decision 0801: the oracle's
   * bump layout varies with the box in a way that cannot be reproduced from the label, so only the size class is
   * matched).
   */
  private static Shape cloud(double w, double h, double th, ShapeStyle style) {
    PathData p = new PathData();
    for (int i = 0; i < CLOUD.length; ) {
      double[] a = CLOUD[i];
      double x = (a[0] - CLOUD_MIN_X) * w / CLOUD_W;
      double y = (a[1] - CLOUD_MIN_Y) * h / CLOUD_H;
      if (i == 0) {
        p.moveTo(x, y);
        i++;
        continue;
      }
      double[] b = CLOUD[i + 1];
      double[] c = CLOUD[i + 2];
      p.cubicTo(x, y, (b[0] - CLOUD_MIN_X) * w / CLOUD_W, (b[1] - CLOUD_MIN_Y) * h / CLOUD_H,
          (c[0] - CLOUD_MIN_X) * w / CLOUD_W, (c[1] - CLOUD_MIN_Y) * h / CLOUD_H);
      i += 3;
    }
    return new Shape(w, h, List.of(new PathShape(p, style.fill(), style.line())), w / 2, (h - th) / 2 - 3, true,
        false);
  }

  /**
   * The cloud outline of a container: the same bump layout, stretched so that the drawn curve (not its control points)
   * spans exactly {@code w x h}, as the oracle's container cloud encloses its members (decision 1360: with the control
   * points on the box the curve is 12 % narrower and the members stick out of it).
   */
  public static Shape cloudContainer(double w, double h, ShapeStyle style) {
    PathData p = new PathData();
    double sx = w / CLOUD_CURVE_W;
    double sy = h / CLOUD_CURVE_H;
    for (int i = 0; i < CLOUD.length; ) {
      double[] a = CLOUD[i];
      double x = (a[0] - CLOUD_CURVE_MIN_X) * sx;
      double y = (a[1] - CLOUD_CURVE_MIN_Y) * sy;
      if (i == 0) {
        p.moveTo(x, y);
        i++;
        continue;
      }
      double[] b = CLOUD[i + 1];
      double[] c = CLOUD[i + 2];
      p.cubicTo(x, y, (b[0] - CLOUD_CURVE_MIN_X) * sx, (b[1] - CLOUD_CURVE_MIN_Y) * sy,
          (c[0] - CLOUD_CURVE_MIN_X) * sx, (c[1] - CLOUD_CURVE_MIN_Y) * sy);
      i += 3;
    }
    return new Shape(w, h, List.of(new PathShape(p, style.fill(), style.line())), w / 2, 0, true, false);
  }

  // ------------------------------------------------------------------------------------------------ use case

  /** The ratio rx / ry of an ellipse that is rounder than its label, by the number of lines (measured). */
  private static double roundestRatio(int lines) {
    return lines <= 1 ? 1.19 : lines == 2 ? 1.215 : 1.225;
  }

  /**
   * The ellipse around a label: through the corners of the label box grown by 3 sqrt 2 when the label is wide enough,
   * else with the measured ratio of about 1.2; for very wide labels it is made taller (spec 4.4).
   */
  private static Shape usecase(double tw, double th, ShapeStyle style) {
    int lines = Math.max(1, (int) Math.round(th / LINE));
    double u = (tw + 3 * Math.sqrt(2)) / 2;
    double v = (th + 3 * Math.sqrt(2)) / 2;
    double ratio = Math.max(u / v, roundestRatio(lines));
    double ry = Math.sqrt(u * u / (ratio * ratio) + v * v);
    double rx = ratio * ry;
    if (2 * ry < 2 * rx / 5 + 4.8) {
      // wide labels: ry = rx / 5 + 2.4 and rx solves u^2 / rx^2 + v^2 / ry^2 = 1
      double lo = u;
      double hi = u * 4 + 10;
      for (int i = 0; i < 80; i++) {
        double mid = (lo + hi) / 2;
        double y = mid / 5 + 2.4;
        if (u * u / (mid * mid) + v * v / (y * y) > 1) {
          lo = mid;
        } else {
          hi = mid;
        }
      }
      rx = (lo + hi) / 2;
      ry = rx / 5 + 2.4;
    }
    return new Shape(2 * rx, 2 * ry, List.of(new Ellipse(rx, ry, rx, ry, style.fill(), style.line())), rx,
        ry - th / 2 - 0.547, true, false);
  }

  // ------------------------------------------------------------------------------------------------ figures

  /** A figure of the given size with its label below; the figure is centred over the wider of figure and label. */
  private static Shape figure(double figW, double figH, double tw, double textTop, List<Element> elements) {
    double w = Math.max(figW, tw);
    return new Shape(w, figH, shifted(elements, (w - figW) / 2), w / 2, textTop, true, true);
  }

  private static List<Element> shifted(List<Element> els, double dx) {
    if (dx == 0) {
      return els;
    }
    List<Element> out = new ArrayList<>();
    for (Element e : els) {
      out.add(Moves.by(e, dx, 0));
    }
    return out;
  }

  private static Shape actor(double tw, ShapeStyle style) {
    List<Element> els = new ArrayList<>();
    switch (style.actor()) {
      case AWESOME: {
        els.add(new Ellipse(27, 16, 16, 16, style.fill(), style.line()));
        PathData body = new PathData().moveTo(27, 36).cubicTo(31, 36, 34, 36, 38, 32).cubicTo(46, 32, 54, 40, 54, 48)
            .lineTo(54, 52).cubicTo(54, 56, 50, 60, 46, 60).lineTo(8, 60).cubicTo(4, 60, 0, 56, 0, 52).lineTo(0, 48)
            .cubicTo(0, 40, 8, 32, 16, 32).cubicTo(20, 36, 23, 36, 27, 36);
        els.add(new PathShape(body, style.fill(), style.line()));
        return figure(54, 60, tw, 60.5, els);
      }
      case HOLLOW: {
        els.add(new Ellipse(12.5, 4.5, 4.5, 4.5, style.fill(), style.line()));
        PathData body = new PathData().moveTo(0, 11).lineTo(0, 16).lineTo(9.5, 16).lineTo(9.5, 18.257)
            .lineTo(0, 27.757).lineTo(4.243, 32).lineTo(12.5, 23.743).lineTo(20.757, 32).lineTo(25, 27.757)
            .lineTo(15.5, 18.257).lineTo(15.5, 16).lineTo(25, 16).lineTo(25, 11).lineTo(0, 11);
        els.add(new PathShape(body, style.fill(), style.line()));
        return figure(25, 32, tw, 32.5, els);
      }
      default: {
        els.add(new Ellipse(13, 8, 8, 8, style.fill(), style.line()));
        if (style.business()) {
          els.add(line(style, 11.056, 15.76, 20.76, 6.056));
        }
        PathData stick = new PathData().moveTo(13, 16).lineTo(13, 43).moveTo(0, 24).lineTo(26, 24).moveTo(13, 43)
            .lineTo(0, 58).moveTo(13, 43).lineTo(26, 58);
        els.add(new PathShape(stick, Paint.NONE, style.line()));
        return figure(26, 58, tw, 58 + 1.5, els);
      }
    }
  }

  private static Shape boundary(double tw, ShapeStyle style) {
    PathData p = new PathData().moveTo(0, 0).lineTo(0, 24).moveTo(0, 12).lineTo(17, 12);
    return figure(41, 24, tw, 24 + 4, List.of(new PathShape(p, Paint.NONE, style.line()),
        new Ellipse(29, 12, 12, 12, style.fill(), style.line())));
  }

  private static Shape control(double tw, ShapeStyle style) {
    Stroke arrow = Stroke.of(Paint.of("#181818"), 1).mitred();
    return figure(24, 29, tw, 29 + 4, List.of(new Ellipse(12, 17, 12, 12, style.fill(), style.line()),
        new Polygon(List.of(new Point(8, 5), new Point(14, 0), new Point(12, 5), new Point(14, 10), new Point(8, 5)),
            Paint.of("#181818"), arrow)));
  }

  private static Shape entityFigure(double tw, ShapeStyle style) {
    return figure(24, 26, tw, 26 + 2, List.of(new Ellipse(12, 12, 12, 12, style.fill(), style.line()),
        line(style, 0, 26, 24, 26)));
  }

  /** A port: a 12 x 12 square centred on the border of its container (spec section 6). */
  public static Shape port(ShapeStyle style) {
    return new Shape(12, 12, List.of(Rect.of(0, 0, 12, 12, style.fill(), Stroke.of(style.line().paint(), 1.5))), 0,
        0, false, true);
  }
}
