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
package org.hl7.fhir.uml.sequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Sequence drawing (WP-1.10): turns a {@link Placed} diagram into display-list elements with the oracle's structural
 * markers (spec 2, 3, 4, 6 to 9; oracle-svg-structure.md).
 */
final class SequenceDrawing {

  private static final Paint LINE = Paint.of("#181818");
  private static final Paint WHITE = Paint.of("#FFF");

  private final Placed p;
  private final SequenceDiagram d;
  private final SeqStyle st;
  private final TextMeasurer m;
  private final int blockStart;
  private final List<Element> out = new ArrayList<>();

  private SequenceDrawing(Placed p, SequenceDiagram d, SeqStyle st, TextMeasurer m, int blockStart) {
    this.p = p;
    this.d = d;
    this.st = st;
    this.m = m;
    this.blockStart = blockStart;
  }

  static Body draw(Placed p, SequenceDiagram d, SeqStyle st, TextMeasurer m, int blockStart) {
    SequenceDrawing w = new SequenceDrawing(p, d, st, m, blockStart);
    w.all();
    double natW = p.maxX + 10;
    if (p.banner != null) {
      natW = Math.max(natW, 8 + p.banner.width() + 12); // the banner's right edge is 12 short of the canvas (SEQ-33)
    }
    double natH = p.maxY + 10 + (p.lowestIsTail ? 1 : 0);
    double cw = Math.floor(natW) + 1;
    double ch = Math.floor(natH) + 1;
    return new Body(w.out, cw, ch, natW, natH, p.tailSlack);
  }

  private Markers mk(String css, int line) {
    Markers k = Markers.of(css);
    if (line > 0) {
      k.sourceLine(Math.max(1, line - blockStart));
    }
    return k;
  }

  private void all() {
    if (p.banner != null) {
      banner();
    }
    // the reference output writes an anchor arrow twice: before everything and again after the messages
    for (Placed.AnchorSpan sp : p.anchorSpans) {
      anchorSpan(sp);
    }
    for (Placed.BoxFrame b : p.boxes) {
      box(b);
    }
    for (Placed.Head h : p.heads) {
      lifeline(h);
    }
    for (Placed.Head h : p.heads) {
      head(h, false);
    }
    if (p.footbox) {
      for (Placed.Head h : p.heads) {
        head(h, true);
      }
    }
    for (Placed.Bar b : p.bars) {
      bar(b);
    }
    for (Placed.Cross c : p.crosses) {
      cross(c);
    }
    // frames, dividers, delays, refs, notes and messages in source order, as the reference output writes them
    List<Object[]> events = new ArrayList<>();
    List<Placed.Frame> frames = new ArrayList<>(p.frames);
    frames.sort((x, y) -> Double.compare(x.y1, y.y1));
    for (Placed.Frame f : frames) {
      events.add(new Object[] {f.seq, 0, f});
      // the else line and text are written where the else sits in the flow (decision 0100)
      for (int i = 0; i < f.elseLines.size() && i + 1 < f.item.branches().size(); i++) {
        if (i < f.elseSeq.size()) {
          events.add(new Object[] {f.elseSeq.get(i), 0, new ElseMark(f, i)});
        }
      }
    }
    for (Placed.Divider dv : p.dividers) {
      events.add(new Object[] {dv.seq, 1, dv});
    }
    for (Placed.Delay dl : p.delays) {
      events.add(new Object[] {dl.seq, 1, dl});
    }
    for (Placed.Ref r : p.refs) {
      events.add(new Object[] {r.seq, 1, r});
    }
    int k = 0;
    for (Placed.Message msg : p.messages) {
      events.add(new Object[] {msg.seq, 2, msg});
    }
    for (Placed.Note n : p.notes) {
      events.add(new Object[] {p.noteSeq.getOrDefault(n.item(), 0), 3, n});
    }
    events.sort((x, y) -> (int) x[0] != (int) y[0] ? Integer.compare((int) x[0], (int) y[0])
        : Integer.compare((int) x[1], (int) y[1]));
    for (Object[] ev : events) {
      Object o = ev[2];
      if (o instanceof Placed.Frame f) {
        frame(f);
      } else if (o instanceof ElseMark em) {
        elseMark(em.f(), em.i());
      } else if (o instanceof Placed.Divider dv) {
        divider(dv);
      } else if (o instanceof Placed.Delay dl) {
        delay(dl);
      } else if (o instanceof Placed.Ref r) {
        ref(r);
      } else if (o instanceof Placed.Message msg) {
        k++;
        message(msg, k);
      } else if (o instanceof Placed.Note n) {
        note(n);
      }
    }
    for (Placed.AnchorSpan sp : p.anchorSpans) {
      anchorSpan(sp);
    }
    for (double[] pl : p.pageLines) {
      out.add(new Line(10, pl[0], p.maxX, pl[0], Stroke.dashed(LINE, 0.5, 2, 2)));
    }
  }

  // ---- text helpers

  private List<Element> text(TextLayout l, double ox, double oy, Paint fill) {
    return text(l, ox, oy, fill, false);
  }

  private List<Element> text(TextLayout l, double ox, double oy, Paint fill, boolean edgeSpaces) {
    List<Element> drawn = new ArrayList<>();
    for (Element e : expandSprites(restyleLinks(TextDrawing.draw(l, ox, oy, fill, m, Paint.NONE, edgeSpaces)))) {
      drawn.add(e instanceof TextRun t && t.text().equals(SeqText.BLANK_LINE)
          ? new TextRun(t.x(), t.y(), " ", t.fontFamily(), t.fontSize(), t.fill(), t.bold(), t.italic(),
              t.decoration(), Double.NaN)
          : e);
    }
    return drawn;
  }

  /**
   * Replaces a run holding sprite markers by the text before it, the sprite's converted paths and the text after it
   * (decision 0130). The paths sit 13.245 above the baseline of 13 px text, scaled with the font size.
   */
  private List<Element> expandSprites(List<Element> in) {
    if (!(m instanceof Sprites sp)) {
      return in;
    }
    List<Element> res = new ArrayList<>();
    for (Element e : in) {
      if (!(e instanceof TextRun t) || t.text().chars().noneMatch(c -> Sprites.isMarker((char) c))) {
        res.add(e);
        continue;
      }
      FontSpec font = new FontSpec(t.fontFamily() == null ? FontSpec.DEFAULT_FAMILY : t.fontFamily(), t.fontSize(),
          t.bold(), t.italic());
      String s = t.text();
      double x = t.x();
      int from = 0;
      for (int i = 0; i <= s.length(); i++) {
        boolean marker = i < s.length() && Sprites.isMarker(s.charAt(i)) && sp.sprite(s.charAt(i)) != null;
        if (i < s.length() && !marker) {
          continue;
        }
        String seg = s.substring(from, i);
        String core = seg.strip();
        if (!core.isEmpty()) {
          int lead = seg.length() - seg.stripLeading().length();
          res.add(new TextRun(x + (lead > 0 ? m.width(seg.substring(0, lead), font) : 0), t.y(), core,
              t.fontFamily(), t.fontSize(), t.fill(), t.bold(), t.italic(), t.decoration(), m.width(core, font)));
        }
        x += m.width(seg, font);
        if (marker) {
          Sprites.Sprite spr = sp.sprite(s.charAt(i));
          double top = t.y() - Sprites.RISE * t.fontSize() / 13;
          for (org.hl7.fhir.uml.draw.PathData pd : spr.paths()) {
            res.add(new PathShape(shift(pd, x, top), t.fill(), null));
          }
          x += spr.width();
        }
        from = i + 1;
      }
    }
    return res;
  }

  private static org.hl7.fhir.uml.draw.PathData shift(org.hl7.fhir.uml.draw.PathData pd, double dx, double dy) {
    org.hl7.fhir.uml.draw.PathData moved = new org.hl7.fhir.uml.draw.PathData();
    for (org.hl7.fhir.uml.draw.PathData.Command c : pd.commands()) {
      double[] a = c.args();
      switch (c.letter()) {
        case 'M' -> moved.moveTo(a[0] + dx, a[1] + dy);
        case 'L' -> moved.lineTo(a[0] + dx, a[1] + dy);
        case 'C' -> moved.cubicTo(a[0] + dx, a[1] + dy, a[2] + dx, a[3] + dy, a[4] + dx, a[5] + dy);
        case 'Q' -> moved.quadTo(a[0] + dx, a[1] + dy, a[2] + dx, a[3] + dy);
        case 'A' -> moved.arcTo(a[0], a[1], a[2], a[3] != 0, a[4] != 0, a[5] + dx, a[6] + dy);
        default -> moved.close();
      }
    }
    return moved;
  }

  /** Applies {@code HyperlinkColor} and {@code HyperlinkUnderline} to the runs inside anchors. */
  private List<Element> restyleLinks(List<Element> in) {
    Paint colour = st.paintOrNull("hyperlinkcolor", Selector.NONE);
    boolean underline = st.bool("hyperlinkunderline", Selector.NONE, true);
    if (colour == null && underline) {
      return in;
    }
    List<Element> out2 = new ArrayList<>();
    for (Element e : in) {
      if (e instanceof Anchor a) {
        List<Element> kids = new ArrayList<>();
        for (Element k : a.children()) {
          if (k instanceof TextRun t) {
            kids.add(new TextRun(t.x(), t.y(), t.text(), t.fontFamily(), t.fontSize(),
                colour == null ? t.fill() : colour, t.bold(), t.italic(),
                underline ? t.decoration() : org.hl7.fhir.uml.draw.Decoration.NONE, t.textLength()));
          } else {
            kids.add(k);
          }
        }
        out2.add(new Anchor(a.href(), a.tooltip(), a.target(), kids));
      } else {
        out2.add(e);
      }
    }
    return out2;
  }

  /** A head's name; each empty line is written as a single space, as the reference output does. */
  private List<Element> nameText(Placed.Head h, double ox, double oy, Paint fill) {
    List<Element> shown = new ArrayList<>();
    for (Element e : text(h.name, ox, oy, fill)) {
      // a rule in a participant body spans the box and is drawn in the line colour (corpus, `----`)
      shown.add(e instanceof Line ln && h.kind != ParticipantKind.ACTOR
          ? new Line(h.left, ln.y1(), h.left + h.width, ln.y2(), Stroke.of(LINE, 1)) : e);
    }
    return withBlanks(h.name, shown, ox, oy, fill, true, h.trailingBlank);
  }

  /**
   * Adds a one-space text for every empty line of a layout (between lines, and {@code trailing} after the last), at
   * the block start or, when centred, in the middle of the block.
   */
  private List<Element> withBlanks(TextLayout l, List<Element> shown, double ox, double oy, Paint fill,
      boolean center, int trailing) {
    if (l.texts().isEmpty()) {
      return shown;
    }
    TextLayout.Text first = l.texts().get(0);
    double pitch = m.lineHeight(first.font());
    List<Double> bases = new ArrayList<>();
    for (TextLayout.Text t : l.texts()) {
      if (bases.isEmpty() || Math.abs(bases.get(bases.size() - 1) - t.baseline()) > 0.5) {
        bases.add(t.baseline());
      }
    }
    List<Double> blanks = new ArrayList<>();
    for (int i = 1; i < bases.size(); i++) {
      final double lo = bases.get(i - 1);
      final double hi = bases.get(i);
      if (l.rules().stream().anyMatch(r -> r.y() > lo && r.y() < hi)) {
        continue; // the gap is a rule, not blank lines
      }
      int missing = (int) Math.round((bases.get(i) - bases.get(i - 1)) / pitch) - 1;
      for (int k = 1; k <= missing; k++) {
        blanks.add(bases.get(i - 1) + k * pitch);
      }
    }
    for (int k = 1; k <= trailing; k++) {
      blanks.add(bases.get(bases.size() - 1) + k * pitch);
    }
    if (blanks.isEmpty()) {
      return shown;
    }
    List<Element> res = new ArrayList<>(shown);
    double sp = m.width(" ", first.font());
    for (double b : blanks) {
      res.add(new TextRun(center ? ox + (l.width() - sp) / 2 : ox, oy + b, " ", first.font().family(),
          first.font().size(), fill, false, false, org.hl7.fhir.uml.draw.Decoration.NONE, Double.NaN));
    }
    boolean flat = true;
    for (Element e : res) {
      flat &= e instanceof TextRun;
    }
    if (flat) {
      res.sort((x, y) -> Double.compare(((TextRun) x).y(), ((TextRun) y).y()));
    }
    return res;
  }

  /** A wrapped label is written word by word, with the spaces as texts of their own. */
  private List<Element> splitWords(List<Element> in) {
    List<Element> res = new ArrayList<>();
    for (Element e : in) {
      if (e instanceof TextRun t && t.text().contains(" ") && !t.text().isBlank()) {
        FontSpec f = new FontSpec(t.fontFamily(), t.fontSize(), t.bold(), t.italic());
        double x = t.x();
        java.util.regex.Matcher mt = java.util.regex.Pattern.compile(" |[^ ]+").matcher(t.text());
        while (mt.find()) {
          String w = mt.group();
          double wd = m.width(w, f);
          res.add(new TextRun(x, t.y(), w, t.fontFamily(), t.fontSize(), t.fill(), t.bold(), t.italic(),
              t.decoration(), w.equals(" ") ? Double.NaN : wd));
          x += wd;
        }
      } else {
        res.add(e);
      }
    }
    return res;
  }

  private Paint paintOf(String sourceColor, Paint fallback) {
    if (sourceColor == null) {
      return fallback;
    }
    java.util.Optional<Fill> f = Fill.parse(sourceColor);
    if (f.isPresent()) {
      return SeqStyle.paint(f.get());
    }
    return fallback;
  }

  // ---- banner

  private void banner() {
    Placed.Banner b = p.banner;
    // the banner spans the diagram: its right edge is 12 short of the canvas (corpus backport-ig banners)
    out.add(Rect.rounded(8, 8, Math.max(b.width(), p.maxX - 10), b.height(), 2.5, 2.5, Paint.of("#FFC"),
        Stroke.of(Paint.of("#FD8"), 3)));
    double y = 18.641;
    FontSpec mono = new FontSpec("monospace", 10, false, false);
    for (String line : b.lines()) {
      // two leading spaces move the text right without being part of it
      int indent = 0;
      while (line.startsWith("  ")) {
        line = line.substring(2);
        indent++;
      }
      out.add(new TextRun(15 + indent * 2 * m.width("x", mono), y, line, "monospace", 10, Paint.BLACK, false, false,
          org.hl7.fhir.uml.draw.Decoration.NONE, m.width(line, mono)));
      y += Placed.BANNER_LINE;
    }
  }

  // ---- boxes

  private void box(Placed.BoxFrame b) {
    Selector sel = st.plain();
    Paint fill = b.box.color() == null ? st.paint("boxbackgroundcolor", sel, Paint.of("#DDD"))
        : paintOf(b.box.color(), Paint.of("#DDD"));
    Paint border = st.paint("boxbordercolor", sel, LINE);
    out.add(Rect.of(b.x1, b.y1, b.x2 - b.x1, b.y2 - b.y1, fill, Stroke.of(border, 0.5)));
    if (b.title != null) {
      SeqStyle.Look look = st.look("box", sel, 13, true);
      double ox = b.x1 + ((b.x2 - b.x1) - b.title.layout().width()) / 2;
      out.addAll(text(b.title.layout(), ox, b.y1 + p.pad, look.fill()));
    }
  }

  // ---- lifelines, heads

  private void lifeline(Placed.Head h) {
    Selector sel = st.selector(h.stereotype);
    Paint color = st.paint("sequencelifelinebordercolor", sel, LINE);
    double thick = st.number("sequencelifelineborderthickness", sel, 0.5);
    List<Element> kids = new ArrayList<>();
    Stroke solid = Stroke.dashed(color, thick, 5, 5);
    Stroke gapStroke = Stroke.dashed(color, thick, 1, 4);
    double y = h.lifeStart;
    List<double[]> cuts = new ArrayList<>(h.cuts);
    cuts.sort((a, b) -> Double.compare(a[0], b[0]));
    for (double[] c : cuts) {
      if (c[0] > y) {
        kids.add(hit(h, y, c[0]));
        kids.add(new Line(h.x, y, h.x, c[0], solid));
      }
      kids.add(new Line(h.x, c[0], h.x, c[1], gapStroke));
      y = c[1];
    }
    kids.add(hit(h, y, h.lifeEnd));
    kids.add(new Line(h.x, y, h.x, h.lifeEnd, solid));
    Markers mk = mk("participant-lifeline", h.sourceLine).qualifiedName(h.plainName)
        .entityUid(uid(h)).id(uid(h) + "-lifeline");
    out.add(new Group(mk, null, List.of(new Group(Markers.none(), h.tooltip, kids))));
  }

  private static Rect hit(Placed.Head h, double y1, double y2) {
    return new Rect(h.x - 3.5, y1, 8, Math.max(0, y2 - y1), 0, 0, Paint.BLACK, Stroke.of(Paint.NONE, 0), 0);
  }

  private static String uid(Placed.Head h) {
    return "part" + (h.participant.declarationIndex() + 1);
  }

  private void head(Placed.Head h, boolean tail) {
    Participant part = h.participant;
    Selector sel = st.selector(part.stereotype());
    boolean actor = h.kind == ParticipantKind.ACTOR;
    String kindName = h.kind.name().toLowerCase(Locale.ROOT);
    SeqStyle.Look look = st.look(actor ? "actor" : "participant", sel, 14, false);
    if (h.kind == ParticipantKind.DATABASE) {
      // the participant font colour does not reach a database name (corpus, ParticipantFontColor)
      look = new SeqStyle.Look(look.font(), st.look("database", sel, 14, false).fill());
    }
    Paint fill = paintOf(part.color(), st.paint(kindName + "backgroundcolor", sel, Paint.of("#E2E2F0")));
    Paint border = st.paint(kindName + "bordercolor", sel, LINE);
    double thick = st.number(kindName + "borderthickness", sel, 0.5);
    Stroke stroke = Stroke.of(border, thick);
    double top = tail ? h.tailTop : h.top;
    double left = h.left;
    double cx = h.x;
    double w = h.width;
    double th = h.name.height();
    double tw = h.nameWidth;
    List<Element> kids = new ArrayList<>();
    double radius = st.number("roundcorner", sel, Double.NaN);
    double rx = Double.isNaN(radius) ? 2.5 : radius * 0.5;
    switch (h.kind) {
      case ACTOR -> {
        double gt = tail ? top + th : top;
        String as = SeqStyle.lower(st.string("actorstyle", sel));
        double tyy = tail ? top + p.pad : top + (as.equals("awesome") ? 61 : as.equals("hollow") ? 33 : 60 - p.pad);
        kids.addAll(nameText(h, left + (w - tw) / 2 - 3 + 0, tyy, look.fill()));
        if (as.equals("awesome")) {
          kids.add(new Ellipse(cx, gt + 16.5, 16, 16, fill, stroke));
          PathData pd = new PathData().moveTo(cx, gt + 36.5).cubicTo(cx + 4, gt + 36.5, cx + 7, gt + 36.5, cx + 11, gt + 32.5)
              .cubicTo(cx + 19, gt + 32.5, cx + 27, gt + 40.5, cx + 27, gt + 48.5).lineTo(cx + 27, gt + 52.5)
              .cubicTo(cx + 27, gt + 56.5, cx + 23, gt + 60.5, cx + 19, gt + 60.5).lineTo(cx - 19, gt + 60.5)
              .cubicTo(cx - 23, gt + 60.5, cx - 27, gt + 56.5, cx - 27, gt + 52.5).lineTo(cx - 27, gt + 48.5)
              .cubicTo(cx - 27, gt + 40.5, cx - 19, gt + 32.5, cx - 11, gt + 32.5)
              .cubicTo(cx - 7, gt + 36.5, cx - 4, gt + 36.5, cx, gt + 36.5);
          kids.add(new PathShape(pd, fill, stroke));
        } else if (as.equals("hollow")) {
          kids.add(new Ellipse(cx, gt + 5, 4.5, 4.5, fill, stroke));
          PathData pd = new PathData().moveTo(cx - 12.5, gt + 11.5).lineTo(cx - 12.5, gt + 16.5)
              .lineTo(cx - 3, gt + 16.5).lineTo(cx - 3, gt + 18.757).lineTo(cx - 12.5, gt + 28.257)
              .lineTo(cx - 8.257, gt + 32.5).lineTo(cx, gt + 24.243).lineTo(cx + 8.257, gt + 32.5)
              .lineTo(cx + 12.5, gt + 28.257).lineTo(cx + 3, gt + 18.757).lineTo(cx + 3, gt + 16.5)
              .lineTo(cx + 12.5, gt + 16.5).lineTo(cx + 12.5, gt + 11.5).lineTo(cx - 12.5, gt + 11.5);
          kids.add(new PathShape(pd, fill, stroke));
        } else {
          // Padding N moves the stick figure 2N away from the name (corpus ehealthsuisse)
          gt += tail ? 2 * p.pad : -2 * p.pad;
          kids.add(new Ellipse(cx, gt + 8.5, 8, 8, fill, stroke));
          PathData pd = new PathData().moveTo(cx, gt + 16.5).lineTo(cx, gt + 43.5).moveTo(cx - 13, gt + 24.5)
              .lineTo(cx + 13, gt + 24.5).moveTo(cx, gt + 43.5).lineTo(cx - 13, gt + 58.5).moveTo(cx, gt + 43.5)
              .lineTo(cx + 13, gt + 58.5);
          kids.add(new PathShape(pd, Paint.NONE, stroke));
        }
      }
      case BOUNDARY, CONTROL, ENTITY -> {
        double gt = tail ? top + th : top;
        double tyy = tail ? top : top + 32;
        kids.addAll(nameText(h, left + (w - tw) / 2 - 3, tyy, look.fill()));
        double cy = gt + 16;
        if (h.kind == ParticipantKind.BOUNDARY) {
          kids.add(new PathShape(new PathData().moveTo(cx - 20.5, cy - 12).lineTo(cx - 20.5, cy + 12)
              .moveTo(cx - 20.5, cy).lineTo(cx - 3.5, cy), Paint.NONE, stroke));
          kids.add(new Ellipse(cx + 8.5, cy, 12, 12, fill, stroke));
        } else {
          kids.add(new Ellipse(cx, cy, 12, 12, fill, stroke));
          if (h.kind == ParticipantKind.CONTROL) {
            kids.add(new Polygon(List.of(new Point(cx - 4, cy - 12), new Point(cx + 2, cy - 17),
                new Point(cx, cy - 12), new Point(cx + 2, cy - 7), new Point(cx - 4, cy - 12)), border,
                Stroke.of(border, 1).mitred()));
          } else {
            kids.add(new Line(cx - 12, cy + 14, cx + 12, cy + 14, stroke));
          }
        }
      }
      case DATABASE -> {
        double gt = tail ? top + th : top;
        double tyy = tail ? top : top + 46;
        kids.addAll(nameText(h, left + (w - tw) / 2 - 3, tyy, look.fill()));
        double x0 = cx - 18;
        double x1 = cx + 18;
        PathData body = new PathData().moveTo(x0, gt + 10).cubicTo(x0, gt, cx, gt, cx, gt)
            .cubicTo(cx, gt, x1, gt, x1, gt + 10).lineTo(x1, gt + 36).cubicTo(x1, gt + 46, cx, gt + 46, cx, gt + 46)
            .cubicTo(cx, gt + 46, x0, gt + 46, x0, gt + 36).lineTo(x0, gt + 10);
        kids.add(new PathShape(body, fill, stroke));
        kids.add(new PathShape(new PathData().moveTo(x0, gt + 10).cubicTo(x0, gt + 20, cx, gt + 20, cx, gt + 20)
            .cubicTo(cx, gt + 20, x1, gt + 20, x1, gt + 10), Paint.NONE, stroke));
      }
      case COLLECTIONS -> {
        double bw = w - 4;
        double bh = th + 14;
        kids.add(Rect.of(left + 4, top, bw, bh, fill, stroke));
        kids.add(Rect.of(left, top + 4, bw, bh, fill, stroke));
        kids.addAll(nameText(h, left + 7, top + 11, look.fill()));
      }
      case QUEUE -> {
        double t0 = top + 5;
        double hh = th + 10;
        double r = left + w;
        double mid = t0 + hh / 2;
        if (tail) {
          t0 = top;
          mid = t0 + hh / 2;
        }
        PathData body = new PathData().moveTo(left + 5, t0).lineTo(r - 5, t0).cubicTo(r, t0, r, mid, r, mid)
            .cubicTo(r, mid, r, t0 + hh, r - 5, t0 + hh).lineTo(left + 5, t0 + hh)
            .cubicTo(left, t0 + hh, left, mid, left + 5, t0);
        kids.add(new PathShape(body, fill, stroke));
        kids.add(new PathShape(new PathData().moveTo(r - 5, t0).cubicTo(r - 10, t0, r - 10, mid, r - 10, mid)
            .cubicTo(r - 10, t0 + hh, r - 5, t0 + hh, r - 5, t0 + hh), Paint.NONE, stroke));
        kids.addAll(nameText(h, left + 5, t0 + 5, look.fill()));
      }
      default -> {
        kids.add(Rect.rounded(left, top, w, h.height, rx, rx, fill, stroke));
        kids.addAll(nameText(h, left + 7 + p.pad, top + 7 + p.pad, look.fill()));
      }
    }
    if (part.link() != null) {
      for (org.hl7.fhir.uml.text.Run r : org.hl7.fhir.uml.text.CreoleParser.parseInline(part.link())) {
        if (r.style().link() != null) {
          String tip = r.style().link().tooltip();
          String url = r.style().link().url();
          kids = new ArrayList<>(List.of(new Anchor(url, tip == null ? url : tip, "_top", kids)));
          break;
        }
      }
    }
    String uid = uid(h);
    Markers mk = mk(tail ? "participant participant-tail" : "participant participant-head", h.sourceLine)
        .qualifiedName(h.plainName).entityUid(uid).id(uid + (tail ? "-tail" : "-head"));
    out.add(new Group(mk, null, kids));
  }

  private void bar(Placed.Bar b) {
    Selector barSel = st.plain();
    Paint fill = b.color() == null ? st.paint("themeactivationbackgroundcolor", barSel, WHITE)
        : paintOf(b.color(), WHITE);
    Paint barLine = st.paint("themeactivationbordercolor", barSel, LINE);
    List<double[]> cuts = new ArrayList<>();
    for (Placed.Delay dl : p.delays) {
      if (dl.y1 > b.y1() && dl.y2 < b.y2() + 0.001 && dl.y1 < b.y2()) {
        cuts.add(new double[] {dl.y1, dl.y2});
      }
    }
    if (cuts.isEmpty()) {
      Rect r = Rect.of(b.x(), b.y1(), 10, Math.max(0, b.y2() - b.y1()), fill, Stroke.of(barLine, 1));
      out.add(new Group(Markers.none(), "", List.of(r)));
      return;
    }
    // a bar that crosses a delay is drawn as open boxes: the cut edges have no border line
    cuts.sort((a, c) -> Double.compare(a[0], c[0]));
    List<Element> kids = new ArrayList<>();
    Stroke line = Stroke.of(barLine, 1);
    double y = b.y1();
    for (int i = 0; i <= cuts.size(); i++) {
      double end = i < cuts.size() ? cuts.get(i)[0] : b.y2();
      boolean first = i == 0;
      boolean last = i == cuts.size();
      kids.add(Rect.of(b.x(), y, 10, Math.max(0, end - y), fill, Stroke.of(fill, 1)));
      kids.add(new Line(b.x(), y, b.x(), end, line));
      kids.add(new Line(b.x() + 10, y, b.x() + 10, end, line));
      if (first) {
        kids.add(new Line(b.x(), y, b.x() + 10, y, line));
      }
      if (last) {
        kids.add(new Line(b.x(), end, b.x() + 10, end, line));
      }
      if (!last) {
        y = cuts.get(i)[1];
      }
    }
    out.add(new Group(Markers.none(), "", kids));
  }

  private void cross(Placed.Cross c) {
    Paint red = Paint.of("#A80036");
    Stroke s = Stroke.of(red, 2);
    out.add(new Line(c.x() - 9, c.y() - 9, c.x() + 9, c.y() + 9, s));
    out.add(new Line(c.x() - 9, c.y() + 9, c.x() + 9, c.y() - 9, s));
  }

  // ---- messages

  private void message(Placed.Message m, int number) {
    if (m.hidden) {
      return;
    }
    Selector sel = st.plain();
    Paint color = m.color != null ? paintOf(m.color, LINE) : st.paint("arrowcolor", sel, LINE);
    double thick = st.number("arrowthickness", sel, 1);
    Stroke shaft = m.dotted ? Stroke.dashed(color, thick, 2, 2) : Stroke.of(color, thick);
    Stroke thin = Stroke.of(color, thick);
    SeqStyle.Look look = st.look("arrow", sel, 13, false);
    List<Element> kids = new ArrayList<>();
    double y = m.y;
    boolean strict = "strictuml".equalsIgnoreCase(st.string("style", sel));
    if (m.self) {
      if (!m.hidden) {
        drawSelf(m, kids, shaft, color, thick, y, strict);
      }
    } else {
      // markers and heads at the page left end, then the right end
      if (m.markerL != Tip.Marker.NONE || !m.leftTip.isNone()) {
        endShape(kids, m.leftTip, m.tipLeft, y, false, color, thick, strict, Double.NaN);
      }
      if (m.markerR != Tip.Marker.NONE || !m.rightTip.isNone()) {
        endShape(kids, m.rightTip, m.tipRight, y, true, color, thick, strict, Double.NaN);
      }
      kids.add(new Line(m.x1, y, m.x2, y, shaft));
    }
    // label
    double labelY = y - p.pad;
    TextLayout lab = m.label == null ? null : m.label.layout();
    if (m.number != null) {
      FontSpec nf = look.font().withSize(look.font().size());
      Placed.Message mm = m;
      double firstB = lab == null ? 0 : SeqText.firstBaseline(lab);
      double lastB = lab == null ? 0 : SeqText.lastBaseline(lab);
      double lh = this.m.lineHeight(look.font());
      double oy;
      double numBase;
      if (lab == null) {
        oy = labelY - 4.742 - SeqText.firstBaseline(oneLine(look.font()));
        numBase = labelY - 4.742;
      } else {
        double top = labelY - 4.742 - lastB;
        double firstBase = top + firstB;
        numBase = (firstBase + (labelY - 4.742)) / 2;
      }
      FontSpec fnum = look.font().withBold(m.numberBold);
      Paint numFill = look.fill();
      if (mm.numberColor != null) {
        Paint c = SeqStyle.fromSource(mm.numberColor.startsWith("#") ? mm.numberColor : "#" + mm.numberColor);
        numFill = c == null ? numFill : c;
      }
      kids.add(new TextRun(mm.numberX, numBase, mm.number, null, fnum.size(), numFill, fnum.bold(), false,
          org.hl7.fhir.uml.draw.Decoration.NONE, mm.numberWidth));
      if (lab == null) {
        kids.add(new TextRun(mm.numberX + mm.numberWidth + 4 + 2 * p.pad, numBase, " ", null, look.font().size(), look.fill(),
            false, false, org.hl7.fhir.uml.draw.Decoration.NONE, Double.NaN));
      }
    }
    if (lab != null) {
      double top = labelY - 4.742 - SeqText.lastBaseline(lab);
      if (responseBelowLabel(m)) {
        top = labelY + 13.57 - SeqText.firstBaseline(lab);
      }
      double lx = m.labelX + (m.number != null ? m.numberWidth + 4 : 0);
      if (m.ruleLabel) {
        double base = top + SeqText.firstBaseline(lab) - 4.413;
        double w = lab.width();
        if (m.number != null) {
          // a numbered message puts the left rule in the gap after the number: the text keeps its place (corpus Zorgviewer-seq-2)
          lx -= SequenceLayout.RULE_ARM;
        }
        kids.add(new Line(lx, base, lx + SequenceLayout.RULE_ARM, base, Stroke.dashed(color, 1, 1, 2)));
        kids.add(new Line(lx + SequenceLayout.RULE_ARM + w, base, lx + 2 * SequenceLayout.RULE_ARM + w, base,
            Stroke.dashed(color, 1, 1, 2)));
        lx += SequenceLayout.RULE_ARM;
      }
      List<Element> lt = withBlanks(lab, text(lab, lx, top, look.fill(), p.wrapped), lx, top, look.fill(), false, 0);
      kids.addAll(p.wrapped ? splitWords(lt) : lt);
    }
    Markers mk = mk("message", m.sourceLine);
    if (m.idFrom != null || m.idTo != null) {
      // a numbered incoming or outgoing message names its one participant at both ends
      boolean bare = m.item != null && (m.item.toEnd() == End.UNSPECIFIED || m.item.fromEnd() == End.UNSPECIFIED);
      boolean both = (m.number != null || p.responseBelow || bare) && (m.idFrom == null || m.idTo == null);
      mk.ends(both && m.idFrom == null ? m.idTo : m.idFrom, both && m.idTo == null ? m.idFrom : m.idTo);
    }
    mk.id("msg" + (number));
    out.add(new Group(mk, null, kids));
  }

  private boolean responseBelowLabel(Placed.Message m) {
    return m.below;
  }

  private org.hl7.fhir.uml.text.TextLayout oneLine(FontSpec f) {
    return org.hl7.fhir.uml.text.TextBlockLayout.layout(org.hl7.fhir.uml.text.CreoleParser.parseLabel("A"), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(f, org.hl7.fhir.uml.text.Align.LEFT));
  }

  private void drawSelf(Placed.Message m, List<Element> kids, Stroke shaft, Paint color, double thick, double y,
      boolean strict) {
    double x0 = m.x1;
    double xo = m.loopOut;
    double xb = m.loopBack;
    if (m.reversed) {
      // reversed spelling: the loop is left of the lifeline and the head points right
      kids.add(new Line(xo, y, x0, y, shaft));
      kids.add(new Line(xo, y, xo, y + m.drop, shaft));
      Tip rt = m.rightTip;
      kids.add(new Line(xo, y + m.drop, xb, y + m.drop, shaft));
      if (!rt.isNone()) {
        endShape(kids, rt, xb, y + m.drop, true, color, thick, strict, xb);
      }
      return;
    }
    kids.add(new Line(x0, y, xo, y, shaft));
    kids.add(new Line(xo, y, xo, y + m.drop, shaft));
    Tip tip = m.rightTip;
    // the head sits on the return, pointing left; tip at xb, and the line runs from the tip to the loop
    double tipX = xb;
    kids.add(new Line(tip.marker() == Tip.Marker.CROSS ? tipX + 12 : tipX, y + m.drop, xo, y + m.drop, shaft));
    if (!tip.isNone()) {
      // a lost-message cross on a self message sits 10 right of the tip (SEQ-08/g)
      endShape(kids, tip, tip.marker() == Tip.Marker.CROSS ? tipX + 10 : tipX, y + m.drop, false, color, thick, strict,
          xb);
    }
  }

  private static double shaftStart(Tip t, double tip) {
    return switch (t.head()) {
      case FILLED -> tip + 4;
      case NONE -> tip;
      default -> tip + 1;
    };
  }

  /** Draws the head and marker at one end of a message; {@code right} tells which end of the shaft it is on. */
  private void endShape(List<Element> kids, Tip t, double tip, double y, boolean right, Paint color, double thick,
      boolean strict, double lifeX) {
    if (Double.isNaN(tip)) {
      return;
    }
    double dir = right ? 1 : -1;
    Stroke s = Stroke.of(color, thick);
    Stroke fillStroke = Stroke.of(color, thick).mitred();
    switch (t.marker()) {
      case CROSS -> {
        double cx = tip;
        Stroke s2 = Stroke.of(color, 2);
        kids.add(new Line(cx - 5, y - 5, cx + 5, y + 5, s2));
        kids.add(new Line(cx - 5, y + 5, cx + 5, y - 5, s2));
        return;
      }
      case CIRCLE -> {
        // 7 behind the arrow tip, which already sits beside a bar (corpus mXDE usecase-processflow, SEQ-09/d)
        // a self message passes the loop's return x instead: the circle is 1.5 left of it (SEQ-08/g)
        double cx = Double.isNaN(lifeX) ? tip + (right ? 7 : -7) : lifeX - 1.5;
        kids.add(new Ellipse(cx, y - 0.75, 4, 4, Paint.BLACK, Stroke.of(color, 1.5)));
      }
      default -> {
      }
    }
    switch (t.head()) {
      case FILLED -> {
        List<Point> pts = new ArrayList<>();
        pts.add(new Point(tip - dir * 10, y - 4));
        pts.add(new Point(tip, y));
        pts.add(new Point(tip - dir * 10, y + 4));
        if (!strict) {
          pts.add(new Point(tip - dir * 6, y));
        }
        kids.add(new Polygon(pts, color, fillStroke));
      }
      case THIN -> {
        kids.add(new Line(tip - dir * 10, y - 4, tip, y, s));
        kids.add(new Line(tip - dir * 10, y + 4, tip, y, s));
      }
      case HALF_UPPER -> kids.add(new Polygon(List.of(new Point(tip - dir * 10, y - 4), new Point(tip, y),
          new Point(tip - dir * 10, y)), color, fillStroke));
      case HALF_LOWER -> kids.add(new Polygon(List.of(new Point(tip - dir * 10, y), new Point(tip, y),
          new Point(tip - dir * 10, y + 4)), color, fillStroke));
      case THIN_HALF_UPPER -> kids.add(new Line(tip - dir * 10, y - 4, tip, y, s));
      case THIN_HALF_LOWER -> kids.add(new Line(tip - dir * 10, y + 4, tip, y, s));
      default -> {
      }
    }
  }

  private static Rect rect(double x, double y, double w, double h, double r, Paint fill, Stroke stroke) {
    return r > 0 ? Rect.rounded(x, y, w, h, r, r, fill, stroke) : Rect.of(x, y, w, h, fill, stroke);
  }

  /** The corner radius that {@code skinparam roundCorner N} gives frames, refs and notes: N / 2, or 0 when unset. */
  private double corner() {
    double rc = st.number("roundcorner", st.plain(), 0);
    return rc > 0 ? rc / 2 : 0;
  }

  /** A tab path whose top-left corner is rounded when {@code r > 0}. */
  private static PathData tabPath(double x, double y, double w, double h, double cut, double r) {
    PathData pd = new PathData();
    if (r > 0) {
      pd.moveTo(x + r, y).lineTo(x + w, y).lineTo(x + w, y + h - cut).lineTo(x + w - cut, y + h).lineTo(x, y + h)
          .lineTo(x, y + r).arcTo(r, r, 0, false, true, x + r, y);
    } else {
      pd.moveTo(x, y).lineTo(x + w, y).lineTo(x + w, y + h - cut).lineTo(x + w - cut, y + h).lineTo(x, y + h)
          .lineTo(x, y);
    }
    return pd;
  }

  // ---- notes

  private void note(Placed.Note n) {
    Selector sel = st.selector(n.item().stereotype());
    Paint fill = n.item().color() == null ? st.paint("notebackgroundcolor", sel, Paint.of("#FEFFDD"))
        : paintOf(n.item().color(), Paint.of("#FEFFDD"));
    Paint border = st.paint("notebordercolor", sel, LINE);
    Stroke s = Stroke.of(border, st.number("noteborderthickness", sel, 0.5));
    SeqStyle.Look look = st.look("note", sel, 13, false);
    List<Element> kids = new ArrayList<>();
    double x = n.x();
    double y = n.y();
    double w = n.width();
    double h = n.height();
    switch (n.shape()) {
      case "hnote" -> {
        kids.add(new Polygon(List.of(new Point(x + 10, y), new Point(x + w - 10, y), new Point(x + w, y + h / 2),
            new Point(x + w - 10, y + h), new Point(x + 10, y + h), new Point(x, y + h / 2),
            new Point(x + 10, y)), fill, s));
      }
      case "rnote" -> kids.add(rect(x, y, w, h, corner(), fill, s));
      default -> {
        double r = corner();
        if (r > 0) {
          kids.add(new PathShape(new PathData().moveTo(x, y + r).lineTo(x, y + h - r)
              .arcTo(r, r, 0, false, false, x + r, y + h).lineTo(x + w - r, y + h)
              .arcTo(r, r, 0, false, false, x + w, y + h - r).lineTo(x + w, y + 10).lineTo(x + w - 10, y)
              .lineTo(x + r, y).arcTo(r, r, 0, false, false, x, y + r), fill, s));
          double q = r / 2;
          kids.add(new PathShape(new PathData().moveTo(x + w - 10, y).lineTo(x + w - 10, y + 10 - q)
              .arcTo(q, q, 0, false, false, x + w - 10 + q, y + 10).lineTo(x + w, y + 10).lineTo(x + w - 10, y),
              fill, s));
        } else {
          kids.add(new PathShape(new PathData().moveTo(x, y).lineTo(x, y + h).lineTo(x + w, y + h)
              .lineTo(x + w, y + 10).lineTo(x + w - 10, y).lineTo(x, y), fill, s));
          kids.add(new PathShape(new PathData().moveTo(x + w - 10, y).lineTo(x + w - 10, y + 10)
              .lineTo(x + w, y + 10).lineTo(x + w - 10, y), fill, s));
        }
      }
    }
    for (Element e : TextDrawing.draw(n.text().layout(), n.textX(), n.textY(), look.fill(), m, fill)) {
      kids.add(e instanceof TextRun t && t.text().equals(SeqText.NOTE_BLANK)
          ? new TextRun(t.x(), t.y(), "\u00A0", t.fontFamily(), t.fontSize(), t.fill(), t.bold(), t.italic(),
              t.decoration(), Double.NaN)
          : e);
    }
    out.add(new Group(Markers.none(), "", kids));
  }

  // ---- groups

  private void frame(Placed.Frame f) {
    Selector sel = st.plain();
    Paint border = st.paint("groupbordercolor", sel, Paint.BLACK);
    double bt = st.number("groupborderthickness", sel, 1.5);
    Paint tabFill = st.paint("groupbackgroundcolor", sel, Paint.of("#EEE"));
    SeqStyle.Look head = st.look("groupheader", sel, 13, true);
    SeqStyle.Look body = st.look("group", sel, 13, false);
    double rad = corner();
    Paint bodyFill = null;
    if (f.item.color() != null && !f.item.tabColor()) {
      bodyFill = paintOf(f.item.color(), Paint.NONE);
    } else {
      if (f.item.color() != null) {
        tabFill = paintOf(f.item.color(), tabFill);
      }
      bodyFill = st.paintOrNull("groupbodybackgroundcolor", sel);
    }
    boolean branchColours = false;
    for (int i = 1; i < f.item.branches().size(); i++) {
      branchColours |= f.item.branches().get(i).color() != null;
    }
    if (branchColours) {
      sectionFills(f, bodyFill, rad);
    } else if (bodyFill != null) {
      out.add(rect(f.x1, f.y1, f.x2 - f.x1, f.y2 - f.y1, rad, bodyFill, Stroke.of(bodyFill.withAlphaInText(), 1)));
    }
    Stroke tabStroke = Stroke.of(border, 1.5);
    double tx = f.x1;
    double ty = f.y1;
    double tw = f.tabWidth;
    double th = f.tabHeight;
    out.add(new PathShape(tabPath(tx, ty, tw, th, 10, rad), tabFill, tabStroke));
    out.add(rect(f.x1, f.y1, f.x2 - f.x1, f.y2 - f.y1, rad, Paint.NONE, Stroke.of(border, bt)));
    FontSpec tf = head.font();
    if (!f.degenerate) {
      out.addAll(text(f.tabText.layout(), f.x1 + 15 + padN(), f.y1 + padN() + baselineFor(13.57, 13, f.tabText.layout()) - SeqText.firstBaseline(f.tabText.layout()),
          head.fill()));
    }
    if (f.label != null) {
      double lx = f.x1 + tw + 15 + padN();
      out.addAll(text(f.label.layout(), lx, f.y1 + padN() + smallBaseline(12.63, f.label.layout()) - SeqText.firstBaseline(f.label.layout()), body.fill()));
    }
    for (int i = 0; i < f.elseLines.size(); i++) {
      if (i + 1 >= f.item.branches().size() || f.item.branches().get(i + 1).source() == null) {
        elseMark(f, i); // no source line to place it by: written here
      }
    }
  }

  /** The else of a group written at its place in the flow. */
  private record ElseMark(Placed.Frame f, int i) {
  }

  private void elseMark(Placed.Frame f, int i) {
    Selector sel = st.plain();
    Paint border = st.paint("groupbordercolor", sel, Paint.BLACK);
    SeqStyle.Look body = st.look("group", sel, 13, false);
    double ey = f.elseLines.get(i)[0];
    out.add(new Line(f.x1, ey, f.x2, ey, Stroke.dashed(border, 1, 2, 2)));
    Placed.Block b = f.elseTexts.get(i);
    if (b != null) {
      out.addAll(text(b.layout(), f.x1 + 5 + padN(), ey + padN() + smallBaseline(12.64, b.layout()) - SeqText.firstBaseline(b.layout()), body.fill()));
    }
  }

  /**
   * The baseline offset of a group secondary or else text: measured for 11 px text; larger text sits lower by its
   * extra ascent (corpus tewhatuora, GroupFontSize 14; decision 0070).
   */
  private static double smallBaseline(double at11, TextLayout l) {
    return baselineFor(at11, 11, l);
  }

  /** The baseline offset measured for text of {@code refSize} px, moved by the ascent difference of the real size. */
  private static double baselineFor(double atRef, double refSize, TextLayout l) {
    double size = l.texts().isEmpty() ? refSize : l.texts().get(0).font().size();
    double first = SeqText.firstBaseline(l);
    return size <= 0 ? atRef : atRef + (size - refSize) * first / size;
  }

  /**
   * A frame whose branches carry their own colours: one filled shape without an outline per branch, the first one
   * rounded at the top and the last one at the bottom (measured on the corpus: the shapes carry {@code fill-opacity}
   * when the colour has an alpha).
   */
  private void sectionFills(Placed.Frame f, Paint first, double r) {
    List<Double> ys = new ArrayList<>();
    ys.add(f.y1);
    for (double[] e : f.elseLines) {
      ys.add(e[0]);
    }
    ys.add(f.y2);
    double x1 = f.x1;
    double x2 = f.x2;
    List<Paint> cols = new ArrayList<>();
    for (int k = 0; k + 1 < ys.size(); k++) {
      cols.add(k == 0 ? first : paintOf(f.item.branches().get(k).color(), null));
    }
    for (int k = 0; k + 1 < ys.size(); k++) {
      Paint c = cols.get(k);
      if (c == null || c.isNone()) {
        continue;
      }
      int last = k;
      // neighbouring sections of one colour are one shape (corpus)
      while (last + 2 < ys.size() && cols.get(last + 1) != null && cols.get(last + 1).text().equals(c.text())
          && cols.get(last + 1).opacity() == c.opacity()) {
        last++;
      }
      double a = ys.get(k);
      double b = ys.get(last + 1);
      boolean top = k == 0;
      boolean bottom = last + 2 == ys.size();
      if (top && bottom) {
        // every section has the one colour: the oracle draws the plain frame body (contribute-write-workflow)
        out.add(rect(x1, a, x2 - x1, b - a, r, c, Stroke.of(c.withAlphaInText(), 1)));
        k = last;
        continue;
      }
      if (!top && !bottom) {
        // a middle section is a plain rectangle outlined with its own colour, alpha included (corpus)
        out.add(Rect.of(x1, a, x2 - x1, b - a, c, Stroke.of(c.withAlphaInText(), 1)));
        k = last;
        continue;
      }
      PathData pd = new PathData();
      if (top && r > 0) {
        pd.moveTo(x1 + r, a).lineTo(x2 - r, a).arcTo(r, r, 0, false, true, x2, a + r);
      } else {
        pd.moveTo(x1, a).lineTo(x2, a);
      }
      if (bottom && r > 0) {
        pd.lineTo(x2, b - r).arcTo(r, r, 0, false, true, x2 - r, b).lineTo(x1 + r, b)
            .arcTo(r, r, 0, false, true, x1, b - r);
      } else {
        pd.lineTo(x2, b).lineTo(x1, b);
      }
      if (top && r > 0) {
        pd.lineTo(x1, a + r).arcTo(r, r, 0, false, true, x1 + r, a);
      } else {
        pd.lineTo(x1, a);
      }
      out.add(new PathShape(pd, c, Stroke.of(Paint.NONE, 0)));
      k = last;
    }
  }

  /** The global skinparam Padding. */
  private double padN() {
    return p.pad;
  }

  private void ref(Placed.Ref r) {
    Selector sel = st.plain();
    Paint border = st.paint("referencebordercolor", sel, Paint.BLACK);
    Paint bg = st.paint("referencebackgroundcolor", sel, Paint.NONE);
    Paint headBg = st.paint("referenceheaderbackgroundcolor", sel, Paint.of("#EEE"));
    SeqStyle.Look look = st.look("reference", sel, 12, false);
    double w = r.x2 - r.x1;
    double h = r.y2 - r.y1;
    double rad = corner();
    out.add(rect(r.x1, r.y1, w, h, rad, bg, Stroke.of(border, 1.5)));
    FontSpec bold = st.refTagFont(sel);
    double tagLine = m.lineHeight(bold);
    double tabH = Math.ceil(tagLine + 1);
    double tagW = m.width("ref", bold);
    double tabW = Math.round(tagW + 44.1);
    out.add(new PathShape(tabPath(r.x1, r.y1, tabW, tabH, 10, rad), headBg, Stroke.of(border, 2)));
    TextLayout rl = org.hl7.fhir.uml.text.TextBlockLayout.layout(org.hl7.fhir.uml.text.CreoleParser.parseLabel("ref"),
        m, org.hl7.fhir.uml.text.LayoutOptions.of(bold, org.hl7.fhir.uml.text.Align.LEFT));
    out.addAll(text(rl, r.x1 + 13, r.y1 + 13.2 + (bold.size() - 13) * 1.932 - SeqText.firstBaseline(rl),
        look.fill()));
    TextLayout lay = r.text.layout();
    double tx = r.x1 + (w - lay.width()) / 2;
    double bodyBase = 15.6 + (look.font().size() - 12) * 0.765;
    out.addAll(text(lay, tx, r.y1 + tabH + bodyBase - SeqText.firstBaseline(lay), look.fill()));
  }

  private void divider(Placed.Divider dv) {
    Selector sel = st.plain();
    Paint fill = st.paint("dividerbackgroundcolor", sel, Paint.of("#EEE"));
    Paint border = st.paint("dividerbordercolor", sel, Paint.BLACK);
    SeqStyle.Look look = st.look("divider", sel, 13, true);
    double right = p.maxX;
    double mid = dv.y + dv.boxHeight / 2;
    double l1 = mid - 1;
    double l2 = mid + 2;
    out.add(Rect.of(10, l1, right - 10, 3, fill, Stroke.of(fill, 1)));
    out.add(new Line(10, l1, right, l1, Stroke.of(border, 1)));
    out.add(new Line(10, l2, right, l2, Stroke.of(border, 1)));
    if (dv.text != null) {
      double bx = 10 + (right - 10 - dv.boxWidth) / 2;
      out.add(Rect.of(bx, dv.y, dv.boxWidth, dv.boxHeight, fill, Stroke.of(border, 2)));
      out.addAll(text(dv.text.layout(), bx + 6, dv.y + 4, look.fill()));
    }
  }

  /** The vertical double arrow of an anchor span: x is the mean of the four end lifelines (SEQ-40/d, m). */
  private void anchorSpan(Placed.AnchorSpan sp) {
    double sum = 0;
    int n = 0;
    for (Placed.Message m : new Placed.Message[] {sp.from, sp.to}) {
      for (int i : new int[] {m.fromIndex, m.toIndex}) {
        if (i >= 0 && i < p.heads.size()) {
          sum += p.heads.get(i).x;
          n++;
        }
      }
    }
    if (n == 0) {
      return;
    }
    Selector sel = st.plain();
    Paint color = st.paint("arrowcolor", sel, LINE);
    double thick = st.number("arrowthickness", sel, 1);
    SeqStyle.Look look = st.look("arrow", sel, 13, false);
    double x = sum / n;
    double y1 = sp.from.y + 2;
    double y2 = sp.to.y - 2;
    out.add(new Line(x, y1, x, y2, Stroke.of(color, thick)));
    out.add(new Polygon(List.of(new Point(x - 4, y1 + 10), new Point(x, y1), new Point(x + 4, y1 + 10),
        new Point(x, y1 + 6)), color, Stroke.of(color, thick)));
    out.add(new Polygon(List.of(new Point(x - 4, y2 - 10), new Point(x, y2), new Point(x + 4, y2 - 10),
        new Point(x, y2 - 6)), color, Stroke.of(color, thick)));
    if (sp.text != null) {
      double mid = (y1 + y2) / 2;
      out.addAll(text(sp.text.layout(), x + 4, mid - sp.text.layout().height() / 2, look.fill()));
    }
  }

  private void delay(Placed.Delay dl) {
    if (dl.text == null) {
      return;
    }
    Selector sel = st.plain();
    SeqStyle.Look look = st.look("delay", sel, 11, false);
    double mid = (p.maxX + 10) / 2 - 5;
    if (!p.heads.isEmpty()) {
      mid = (p.heads.get(0).x + p.heads.get(p.heads.size() - 1).x) / 2;
    }
    double ox = mid - dl.textWidth / 2;
    out.addAll(text(dl.text.layout(), ox, dl.y1 + 14, look.fill()));
  }

  @SuppressWarnings("unused")
  private static Anchor unused() {
    return null;
  }
}
