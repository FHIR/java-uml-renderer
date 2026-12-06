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
package org.hl7.fhir.uml.graph.state;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.graph.GraphDraw;
import org.hl7.fhir.uml.graph.GraphLook;
import org.hl7.fhir.uml.layout.NodeShape;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * One state measured and drawable (state.md sections 3 and 4): a plain box, a composite header, the start and end
 * discs, choice, fork and join, history and the entry and exit points. Sizes and offsets are the measured values of
 * the state probes; the constants are named where the source of the number is not obvious.
 */
final class StateBox {

  /** The oracle's start disc radius. */
  private static final double START_R = 10;
  private static final double END_R = 11;
  private static final double HISTORY_R = 11;
  private static final double PORT_R = 6;
  /** Pseudo nodes reserve 24 along the rank axis with the shape at the top (state.md section 2). */
  static final double SHIELD = 24;
  private static final double BAR_LONG = 80;
  private static final double BAR_SHORT = 8;

  final State s;
  private final GraphLook look;
  private final TextMeasurer m;
  private final boolean ltr;
  private final boolean hideEmpty;
  private final boolean receive;
  /** True for a state with nested states (a state with an empty body is drawn as a plain box). */
  final boolean composite;

  final TextLayout name;
  final TextLayout desc;
  /** Width and height of the layout node; for a composite the minimum (title) size. */
  final double width;
  final double height;
  /** Height of the title block of a plain box or composite. */
  final double header;
  final NodeShape shape;

  StateBox(State s, boolean composite, boolean group, GraphLook look, TextMeasurer m, boolean ltr, boolean hideEmpty) {
    this.s = s;
    this.composite = composite;
    this.look = look;
    this.m = m;
    this.ltr = ltr;
    this.hideEmpty = hideEmpty;
    this.receive = s.kind() == State.StateKind.SDL && s.stereotypes().stream()
        .anyMatch(t -> t.equalsIgnoreCase("sdlreceive"));
    FontSpec f = look.font("state", s.stereotypes(), 14);
    if (group) {
      // the containers a dotted name introduces above a state with a body are groups of the oracle, titled in
      // bold (STA-04/i)
      f = f.withBold(true);
    }
    FontSpec pf = look.font("state", List.of(), 14);
    switch (s.kind()) {
      case STATE, SDL -> {
        boolean empty = s.kind() == State.StateKind.STATE && hideEmpty && s.description().isEmpty()
            && !composite && !s.composite();
        name = text(s.name(), f, empty ? Align.LEFT : Align.CENTER, false);
        desc = s.description().isEmpty() ? null : text(String.join("\n", s.description()), f, Align.LEFT, true);
        header = name.height() + 10;
        double tw = Math.max(name.width(), desc == null ? 0 : desc.width());
        double w = Math.max(50, tw + 20);
        double h;
        if (receive) {
          w = name.width() + 52;
          h = name.height() + 20;
        } else if (composite) {
          h = header;
        } else if (empty) {
          w = Math.max(50, name.width() + 10);
          h = Math.max(40, name.height() + 10);
        } else {
          h = Math.max(50, header + (desc == null ? 0 : desc.height()) + 10);
        }
        width = w;
        height = h;
        shape = NodeShape.RECTANGLE;
      }
      case START -> {
        name = null;
        desc = null;
        header = 0;
        width = ltr ? SHIELD : 2 * START_R;
        height = ltr ? 2 * START_R : SHIELD;
        shape = NodeShape.RECTANGLE;
      }
      case END -> {
        name = null;
        desc = null;
        header = 0;
        width = ltr ? SHIELD : 2 * END_R;
        height = ltr ? 2 * END_R : SHIELD;
        shape = NodeShape.RECTANGLE;
      }
      case CHOICE -> {
        name = null;
        desc = null;
        header = 0;
        width = 24;
        height = 25;
        shape = NodeShape.DIAMOND;
      }
      case FORK, JOIN -> {
        name = null;
        desc = null;
        header = 0;
        width = ltr ? 2 * BAR_SHORT : BAR_LONG;
        height = ltr ? BAR_LONG : SHIELD;
        shape = ltr ? NodeShape.JUNCTION_BAR : NodeShape.RECTANGLE;
      }
      case HISTORY, DEEP_HISTORY -> {
        name = text(s.name(), pf, Align.CENTER, false);
        desc = null;
        header = 0;
        width = 2 * HISTORY_R;
        height = 2 * HISTORY_R + 2;
        shape = NodeShape.ELLIPSE;
      }
      case ENTRY_POINT, EXIT_POINT -> {
        name = text(s.name(), pf, Align.CENTER, false);
        desc = null;
        header = 0;
        width = 2 * PORT_R;
        height = 2 * PORT_R;
        shape = NodeShape.ELLIPSE;
      }
      default -> throw new IllegalStateException(String.valueOf(s.kind()));
    }
  }

  private TextLayout text(String raw, FontSpec f, Align a, boolean rich) {
    String t = raw.replace("\\n", "\n");
    return TextBlockLayout.layout(rich ? CreoleParser.parse(t) : CreoleParser.parseLabel(t), m,
        LayoutOptions.of(f, a));
  }

  /** True for a state drawn without an entity group (bars, history, ports, a receive symbol, an empty plain box). */
  boolean ungrouped() {
    return switch (s.kind()) {
      case FORK, JOIN, HISTORY, DEEP_HISTORY, ENTRY_POINT, EXIT_POINT -> true;
      case STATE -> hideEmpty && desc == null && !composite && !s.composite();
      case SDL -> receive;
      default -> false;
    };
  }

  // ------------------------------------------------------------------ look

  private InlineColours inline() {
    return InlineColours.parse(s.colour());
  }

  Paint fill() {
    InlineColours in = inline();
    if (in.fill() != null) {
      return in.fill();
    }
    return look.fill("state", s.stereotypes(), Paint.of("#F1F1F1"));
  }

  Stroke stroke() {
    InlineColours in = inline();
    Paint c = in.line() != null ? in.line() : look.border("state", s.stereotypes());
    double w = look.borderWidth("state", s.stereotypes());
    double[] dash = null;
    if (in.dashed()) {
      dash = new double[] {7, 7};
      w = 1;
    }
    if (in.bold()) {
      w = 2;
    }
    return new Stroke(c, w, dash, false);
  }

  /** True when the fill differs from the default look (a composite then also draws its body). */
  boolean customFill() {
    return !fill().equals(Paint.of("#F1F1F1"));
  }

  /** Name colour: the inline {@code text:}, else {@code AttributeFontColor} when set, else the state font colour. */
  private Paint fontColour() {
    InlineColours in = inline();
    if (in.text() != null && !composite) {
      return in.text();
    }
    Selector sel = GraphLook.sel(s.stereotypes());
    if (look.resolver().userSets("stateattributefontcolor", sel)) {
      Paint p = look.colourOf("stateattributefontcolor", sel);
      if (p != null) {
        return p;
      }
    }
    return look.fontColour("state", s.stereotypes());
  }

  // ------------------------------------------------------------------ drawing

  /** The element for the state at {@code (x, y)} with size {@code (w, h)} (a composite is drawn by the scene). */
  List<Element> draw(double x, double y, double w, double h, Markers markers) {
    List<Element> out = new ArrayList<>();
    switch (s.kind()) {
      case START -> {
        double cx = ltr ? x + START_R : x + w / 2;
        double cy = ltr ? y + h / 2 : y + START_R;
        Paint c = Paint.of("#222");
        Paint themedFill = look.colourOf("themepseudobackgroundcolor", Selector.NONE);
        Paint themedLine = look.colourOf("themepseudobordercolor", Selector.NONE);
        out.add(new Ellipse(cx, cy, START_R, START_R, themedFill != null ? themedFill : c,
            Stroke.of(themedLine != null ? themedLine : c, 1)));
        return List.of(new Group(markers, null, out));
      }
      case END -> {
        double cx = ltr ? x + END_R : x + w / 2;
        double cy = ltr ? y + h / 2 : y + END_R;
        Paint c = Paint.of("#222");
        Paint themedFill = look.colourOf("themepseudobackgroundcolor", Selector.NONE);
        Paint themedLine = look.colourOf("themepseudobordercolor", Selector.NONE);
        Paint line = themedLine != null ? themedLine : c;
        out.add(new Ellipse(cx, cy, END_R, END_R, Paint.NONE, Stroke.of(line, 1)));
        out.add(new Ellipse(cx, cy, 6, 6, themedFill != null ? themedFill : c, Stroke.of(line, 1)));
        return List.of(new Group(markers, null, out));
      }
      case CHOICE -> {
        double cx = x + w / 2;
        double top = y + 1;
        out.add(GraphDraw.poly(fill(), stroke().mitred(), cx, top, cx + 12, top + 12, cx, top + 24, cx - 12,
            top + 12));
        return List.of(new Group(markers, null, out));
      }
      case FORK, JOIN -> {
        Paint c = look.colourOf("activitybarcolor", Selector.NONE);
        Paint fill = c == null ? Paint.of("#555") : c;
        double bw = ltr ? BAR_SHORT : BAR_LONG;
        double bh = ltr ? BAR_LONG : BAR_SHORT;
        return List.of(Rect.of(ltr ? x : x + (w - bw) / 2, y, bw, bh, fill, Stroke.of(Paint.NONE, 0)));
      }
      case HISTORY, DEEP_HISTORY -> {
        double cx = x + w / 2;
        double cy = y + HISTORY_R;
        List<Element> els = new ArrayList<>();
        els.add(new Ellipse(cx, cy, HISTORY_R, HISTORY_R, fill(), stroke()));
        els.addAll(TextDrawing.draw(name, cx - name.width() / 2, cy - name.height() / 2 - 0.2, fontColour(), m));
        return els;
      }
      case ENTRY_POINT, EXIT_POINT -> {
        double cx = x + w / 2;
        double cy = y + h / 2;
        List<Element> els = new ArrayList<>();
        Stroke st = Stroke.of(stroke().paint(), 1.5);
        els.addAll(TextDrawing.draw(name, cx - name.width() / 2, cy - 21 - name.height() / 2, fontColour(), m));
        els.add(new Ellipse(cx, cy, PORT_R, PORT_R, fill(), st));
        if (s.kind() == State.StateKind.EXIT_POINT) {
          double d = 4.389;
          els.add(new Line(cx + d, cy + d, cx - d, cy - d, st));
          els.add(new Line(cx + d, cy - d, cx - d, cy + d, st));
        }
        return els;
      }
      default -> {
        return receive ? receiveSymbol(x, y, w, h) : box(x, y, w, h, markers);
      }
    }
  }

  /** The SDL receive symbol (STA-05/k): a box with a notch cut into its top left corner. */
  private List<Element> receiveSymbol(double x, double y, double w, double h) {
    List<Element> out = new ArrayList<>();
    double rx = look.roundCorner();
    Stroke st = stroke();
    out.add(Rect.rounded(x, y, w, h, rx, rx, fill(), st));
    double nx = x + name.width() + 6.674;
    PathData p = new PathData();
    p.moveTo(nx, y).lineTo(nx, y + 5).lineTo(nx - 7, y + 12).lineTo(x, y + 12);
    out.add(new PathShape(p, Paint.NONE, st));
    out.addAll(TextDrawing.draw(name, x + 21, y + 20, fontColour(), m));
    return out;
  }

  private List<Element> box(double x, double y, double w, double h, Markers markers) {
    List<Element> out = new ArrayList<>();
    double rx = look.roundCorner();
    Stroke st = stroke();
    boolean emptyRect = hideEmpty && desc == null && !composite && !s.composite() && s.kind() == State.StateKind.STATE;
    out.add(rx == 0 ? Rect.of(x, y, w, h, fill(), st) : Rect.rounded(x, y, w, h, rx, rx, fill(), st));
    if (emptyRect) {
      out.addAll(TextDrawing.draw(name, x + (w - name.width()) / 2, y + (h - name.height()) / 2, fontColour(), m));
      return out;
    }
    out.add(new Line(x, y + header, x + w, y + header, st));
    out.addAll(TextDrawing.draw(name, x + (w - name.width()) / 2, y + 5, fontColour(), m));
    if (desc != null) {
      out.addAll(rules(TextDrawing.draw(desc, x + 5, y + header + 5, fontColour(), m)));
    }
    return List.of(wrap(markers, out));
  }

  /** The head of a composite: header path, optional body, outline, divider, title and description. */
  List<Element> compositeFrame(double x, double y, double w, double h, double descBlock, boolean cluster) {
    List<Element> out = new ArrayList<>();
    double rx = look.roundCorner();
    Paint fill = fill();
    Stroke st = stroke();
    double headH = cluster ? name.height() + 5 : header;
    double hh = y + headH;
    PathData head = new PathData();
    head.moveTo(x + rx, y).lineTo(x + w - rx, y).arcTo(rx, rx, 0, false, true, x + w, y + rx).lineTo(x + w, hh)
        .lineTo(x, hh).lineTo(x, y + rx).arcTo(rx, rx, 0, false, true, x + rx, y);
    out.add(new PathShape(head, fill, Stroke.of(Paint.NONE, 0)));
    if (customFill()) {
      PathData body = new PathData();
      body.moveTo(x, hh).lineTo(x + w, hh).lineTo(x + w, y + h - rx).arcTo(rx, rx, 0, false, true, x + w - rx, y + h)
          .lineTo(x + rx, y + h).arcTo(rx, rx, 0, false, true, x, y + h - rx).lineTo(x, hh);
      out.add(new PathShape(body, fill, Stroke.of(Paint.NONE, 0)));
    }
    if (desc != null && !cluster) {
      out.add(Rect.of(x, hh, w, descBlock, fill, Stroke.of(fill, 1)));
    }
    out.add(rx == 0 ? Rect.of(x, y, w, h, Paint.NONE, st) : Rect.rounded(x, y, w, h, rx, rx, Paint.NONE, st));
    out.add(new Line(x, hh, x + w, hh, st));
    if (desc != null && !cluster) {
      out.add(new Line(x, hh + descBlock, x + w, hh + descBlock, st));
    }
    out.addAll(TextDrawing.draw(name, x + (w - name.width()) / 2, y + (cluster ? 0 : 5), fontColour(), m));
    if (desc != null && !cluster) {
      out.addAll(TextDrawing.draw(desc, x + 5, hh + 5, fontColour(), m));
    }
    return out;
  }

  /** The horizontal rules of a description are drawn in the line colour of the diagram, not in black. */
  private List<Element> rules(List<Element> in) {
    List<Element> out = new ArrayList<>();
    for (Element e : in) {
      if (e instanceof Line l && l.stroke().paint().equals(Paint.BLACK)) {
        out.add(new Line(l.x1(), l.y1(), l.x2(), l.y2(), Stroke.of(GraphLook.LINE, l.stroke().width())));
      } else {
        out.add(e);
      }
    }
    return out;
  }

  /** Height of the description block of a composite, 0 without one. */
  double descBlock() {
    return desc == null ? 0 : desc.height() + 5;
  }

  /** Wraps the elements in the state's group (and in its link, if it has one). */
  Group wrap(Markers markers, List<Element> out) {
    return new Group(markers, null, anchored(out));
  }

  /** The elements inside the state's link, or unchanged without one. */
  List<Element> anchored(List<Element> out) {
    if (s.url().isEmpty()) {
      return out;
    }
    String raw = s.url().strip();
    if (raw.startsWith("[[") && raw.endsWith("]]")) {
      raw = raw.substring(2, raw.length() - 2).strip();
    }
    String url = raw;
    String tip = null;
    int ob = raw.indexOf('{');
    int sp = raw.indexOf(' ');
    if (ob > 0 && (sp < 0 || ob < sp)) {
      int cb = raw.indexOf('}', ob);
      if (cb > ob) {
        tip = raw.substring(ob + 1, cb);
        url = raw.substring(0, ob);
      }
    } else if (sp > 0) {
      url = raw.substring(0, sp);
    }
    return List.of(new Anchor(url, tip == null ? url : tip, "_top", out));
  }

  /** The colours and line style written after a state: {@code #fill;line:colour;text:colour;line.dashed}. */
  record InlineColours(Paint fill, Paint line, Paint text, boolean dashed, boolean bold) {

    static final InlineColours NONE = new InlineColours(null, null, null, false, false);

    static InlineColours parse(String spec) {
      if (spec == null || spec.isBlank()) {
        return NONE;
      }
      Paint fill = null;
      Paint line = null;
      Paint text = null;
      boolean dashed = false;
      boolean bold = false;
      for (String part : Regex.split(spec, ";")) {
        String p = part.strip();
        String low = p.toLowerCase(Locale.ROOT);
        if (low.startsWith("#")) {
          low = low.substring(1);
          p = p.substring(1);
        }
        if (low.startsWith("line:")) {
          line = GraphLook.parsePaint(p.substring(5).strip());
        } else if (low.startsWith("text:")) {
          text = GraphLook.parsePaint(p.substring(5).strip());
        } else if (low.startsWith("back:")) {
          fill = GraphLook.parsePaint(p.substring(5).strip());
        } else if (low.equals("line.dashed")) {
          dashed = true;
        } else if (low.equals("line.bold")) {
          bold = true;
        } else if (low.startsWith("line.") || low.startsWith("header:")) {
          continue;
        } else if (!p.isEmpty()) {
          fill = GraphLook.parsePaint(p);
        }
      }
      return new InlineColours(fill, line, text, dashed, bold);
    }
  }
}
