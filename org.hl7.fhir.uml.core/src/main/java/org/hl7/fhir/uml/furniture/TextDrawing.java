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
package org.hl7.fhir.uml.furniture;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Decoration;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.GlyphOutline;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.OpenIconic;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.hl7.fhir.uml.text.TextStyle;

/**
 * Turns a {@link TextLayout} (block-local coordinates) into display-list elements at an origin.
 * Applies the oracle's text rules (decision 0012): one {@code TextRun} per styled run, blank runs
 * dropped, leading and trailing blanks of a run stripped with the start moved past them, link runs
 * wrapped in an {@link Anchor} and drawn blue and underlined.
 */
public final class TextDrawing {

  private static final Paint LINK_COLOUR = Paint.of("#00F");

  private TextDrawing() {}

  /**
   * Text drawn as a filled vector outline in sans-serif centred on (cx, cy): a class spot letter (bold 17) or an
   * activity connector name (plain 14). The one place that chooses between the outline sources: with the built-in
   * measurer the bundled outlines, or for a name they cannot draw an ordinary centred text run (spec/font-metrics.md
   * section 4); with any other measurer the JDK outline, as before. Empty when there is nothing to draw.
   */
  public static List<Element> centredGlyph(String text, boolean bold, float size, double cx, double cy,
      TextMeasurer measurer, Paint fill, Stroke stroke) {
    if (!(measurer instanceof BuiltInTextMeasurer builtIn)) {
      PathData glyph = GlyphOutline.at(text, bold, size, cx, cy);
      return glyph == null ? List.of() : List.of(new PathShape(glyph, fill, stroke));
    }
    if (BuiltInTextMeasurer.outlinable(text)) {
      PathData glyph = builtIn.outline(text, bold, size, cx, cy);
      return glyph == null ? List.of() : List.of(new PathShape(glyph, fill, stroke));
    }
    FontSpec font = new FontSpec(FontSpec.DEFAULT_FAMILY, size, bold, false);
    double width = builtIn.width(text, font);
    double baseline = cy + (builtIn.ascent(font) - builtIn.descent(font)) / 2;
    return List.of(new TextRun(cx - width / 2, baseline, text, null, size, fill, bold, false, Decoration.NONE, width));
  }

  /**
   * The width of what {@link #centredGlyph} draws for these arguments with the built-in measurer, centred on its point:
   * the glyph box of the bundled outline, or the centred text run that replaces a name the outlines cannot draw, so a
   * caller can keep either inside the canvas (decisions 1402, 1412); 0 when it draws nothing. Also 0 with any other
   * measurer, whose JDK outline keeps the reserved space it always had.
   */
  public static double centredGlyphWidth(String text, boolean bold, float size, TextMeasurer measurer) {
    if (!(measurer instanceof BuiltInTextMeasurer builtIn)) {
      return 0;
    }
    if (BuiltInTextMeasurer.outlinable(text)) {
      return builtIn.outlineWidth(text, bold, size);
    }
    return builtIn.width(text, new FontSpec(FontSpec.DEFAULT_FAMILY, size, bold, false));
  }

  /** The elements with the text inside every link drawn in {@code colour} ({@code skinparam hyperlinkColor}). */
  public static List<Element> withLinkColour(List<Element> in, Paint colour) {
    List<Element> out = new ArrayList<>(in.size());
    for (Element e : in) {
      if (e instanceof Anchor a) {
        List<Element> kids = new ArrayList<>();
        for (Element k : a.children()) {
          kids.add(k instanceof TextRun t
              ? new TextRun(t.x(), t.y(), t.text(), t.fontFamily(), t.fontSize(), colour, t.bold(), t.italic(),
                  t.decoration(), t.textLength(), t.background())
              : k);
        }
        out.add(new Anchor(a.href(), a.tooltip(), a.target(), kids));
      } else if (e instanceof org.hl7.fhir.uml.draw.Group g) {
        out.add(new org.hl7.fhir.uml.draw.Group(g.markers(), g.tooltip(), withLinkColour(g.children(), colour)));
      } else {
        out.add(e);
      }
    }
    return out;
  }

  /**
   * Text in the unquoted {@code Verdana} family (the {@code plain} theme) of a description diagram is written one text
   * per word and one per space (themes.md 9; corpus observation-profiles and the two {@code layers} files); single
   * characters carry no {@code textLength}. Text in other families is left whole.
   */
  public static List<Element> verdanaWords(List<Element> in, TextMeasurer measurer) {
    List<Element> out = new ArrayList<>(in.size());
    for (Element e : in) {
      if (e instanceof TextRun t && "Verdana".equals(t.fontFamily()) && t.text().indexOf(' ') >= 0
          && !t.text().isBlank()) {
        FontSpec f = new FontSpec(t.fontFamily(), t.fontSize(), t.bold(), t.italic());
        double x = t.x();
        java.util.regex.Matcher mt = Regex.on(Regex.compile(" |[^ ]+"), t.text());
        while (mt.find()) {
          String w = mt.group();
          double wd = measurer.width(w, f);
          out.add(new TextRun(x, t.y(), w, t.fontFamily(), t.fontSize(), t.fill(), t.bold(), t.italic(),
              t.decoration(), w.equals(" ") || w.length() == 1 ? Double.NaN : wd, t.background()));
          x += wd;
        }
      } else if (e instanceof Anchor a) {
        out.add(new Anchor(a.href(), a.tooltip(), a.target(), verdanaWords(a.children(), measurer)));
      } else {
        out.add(e);
      }
    }
    return out;
  }

  /**
   * The elements for {@code layout} placed with its top-left at {@code (ox, oy)}; text without its
   * own colour uses {@code defaultFill}.
   */
  public static List<Element> draw(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer) {
    return draw(layout, ox, oy, defaultFill, measurer, Paint.NONE);
  }

  /** Draws the positioned text with each run's Creole background enabled (state transition labels). */
  public static List<Element> drawWithRunBackgrounds(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer) {
    return draw(layout, ox, oy, defaultFill, measurer, Paint.NONE, false, 0, 1, true);
  }

  /** As above; the small squares of tree items are filled with {@code backdrop} (the block's background). */
  public static List<Element> draw(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer, Paint backdrop) {
    return draw(layout, ox, oy, defaultFill, measurer, backdrop, false);
  }

  /**
   * As above; with {@code edgeSpaces} the blanks stripped from either end of a run are drawn as one-space texts of
   * their own (the reference output does this in word-wrapped labels, decision 0070).
   */
  public static List<Element> draw(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer, Paint backdrop, boolean edgeSpaces) {
    return draw(layout, ox, oy, defaultFill, measurer, backdrop, edgeSpaces, 0);
  }

  /** As above; a rule line reaches {@code ruleBleed} beyond the block on each side (a legend's rules span its box). */
  public static List<Element> draw(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer, Paint backdrop, boolean edgeSpaces, double ruleBleed) {
    return draw(layout, ox, oy, defaultFill, measurer, backdrop, edgeSpaces, ruleBleed, 1);
  }

  /** As above; the lines of a table are {@code gridWidth} wide (0.5 in a sequence diagram's note, 1 elsewhere). */
  public static List<Element> draw(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer, Paint backdrop, boolean edgeSpaces, double ruleBleed, double gridWidth) {
    return draw(layout, ox, oy, defaultFill, measurer, backdrop, edgeSpaces, ruleBleed, gridWidth, false);
  }

  private static List<Element> draw(TextLayout layout, double ox, double oy, Paint defaultFill,
      TextMeasurer measurer, Paint backdrop, boolean edgeSpaces, double ruleBleed, double gridWidth,
      boolean runBackgrounds) {
    List<Element> out = new ArrayList<>();
    int nextBox = 0;
    int nextGrid = 0;
    List<TextLayout.Box> boxes = layout.boxes();
    List<TextLayout.GridLine> grid = layout.grid();
    int nextRule = 0;
    List<TextLayout.RuleLine> ruleLines = layout.rules();
    List<TextLayout.Text> all = layout.texts();
    for (int idx = 0; idx <= all.size(); idx++) {
      // a table's frame comes after its texts, its cell backgrounds just before the cell's text
      while (nextGrid < grid.size() && grid.get(nextGrid).before() <= idx) {
        out.add(gridLine(grid.get(nextGrid++), ox, oy, defaultFill, gridWidth));
      }
      while (nextRule < ruleLines.size() && ruleLines.get(nextRule).before() <= idx) {
        drawRule(ruleLines.get(nextRule++), layout.width(), ox, oy, ruleBleed, out);
      }
      while (nextBox < boxes.size() && boxes.get(nextBox).before() <= idx) {
        TextLayout.Box b = boxes.get(nextBox++);
        if (b.fill() == null) {
          continue; // a box without a background draws nothing
        }
        out.add(Rect.of(ox + b.x(), oy + b.y(), b.width(), b.height(),
            Paint.orElse(b.fill().toSvg(), Paint.NONE), Stroke.NONE_WRITTEN));
      }
      if (idx == all.size()) {
        break;
      }
      TextLayout.Text t = all.get(idx);
      if (t.style().icon() != null) {
        drawIcon(t, ox, oy, defaultFill, out);
        continue;
      }
      String s = t.text();
      String core = s.strip();
      if (core.isEmpty()) {
        if (s.indexOf(' ') >= 0) {
          // a blank next to a sprite is written as a no-break space (spec/sprites.md 4.4)
          boolean besideSprite = idx > 0 && isSprite(all.get(idx - 1)) || idx + 1 < all.size() && isSprite(all.get(idx + 1));
          out.add(new TextRun(ox + t.x(), oy + t.baseline(), t.cellBlank() ? "\u00A0".repeat(s.length()) : besideSprite ? "\u00A0" : s,
              FontSpec.DEFAULT_FAMILY.equals(t.font().family()) ? null : t.font().family(), t.font().size(),
              defaultFill, t.font().bold(), t.font().italic(), Decoration.NONE,
              s.length() == 1 ? Double.NaN : t.width()));
        }
        continue;
      }
      FontSpec font = t.font();
      int lead = 0;
      while (lead < s.length() && Character.isWhitespace(s.charAt(lead))) {
        lead++;
      }
      boolean trimmed = !core.equals(s);
      double x = ox + t.x() + (lead > 0 ? measurer.width(s.substring(0, lead), font) : 0);
      double width = trimmed ? measurer.width(core, font) : t.width();
      TextStyle st = t.style();
      Paint fill = st.color() == null ? defaultFill
          : Paint.orElse(st.color().toSvg(), defaultFill);
      Decoration deco = Decoration.NONE;
      if (st.underline()) {
        deco = Decoration.UNDERLINE;
      } else if (st.strike()) {
        deco = Decoration.LINE_THROUGH;
      } else if (st.wave()) {
        deco = Decoration.WAVY_UNDERLINE;
      }
      if (st.link() != null) {
        fill = LINK_COLOUR;
        deco = Decoration.UNDERLINE;
      }
      String family = FontSpec.DEFAULT_FAMILY.equals(font.family()) ? null : font.family();
      // the spaces inside a monospace run are no-break spaces (spec/text-nonlatin.md section 10.1)
      String shown = st.mono() ? core.replace(' ', '\u00A0') : core;
      Paint background = runBackgrounds && st.background() != null ? Paint.of(st.background().toSvg()) : Paint.NONE;
      TextRun run = new TextRun(x, oy + t.baseline(), shown, family, font.size(), fill, font.bold(),
          font.italic(), deco, width, background);
      if (edgeSpaces && lead > 0 && s.charAt(0) == ' ') {
        out.add(blank(ox + t.x(), oy + t.baseline(), family, font, defaultFill));
      }
      if (st.link() != null) {
        String tip = st.link().tooltip() == null || st.link().tooltip().isEmpty()
            ? st.link().url() : st.link().tooltip();
        out.add(new Anchor(st.link().url(), tip, "_top", List.of(run)));
      } else {
        out.add(run);
      }
      if (edgeSpaces && s.endsWith(" ")) {
        out.add(blank(x + width, oy + t.baseline(), family, font, defaultFill));
      }
    }
    for (TextLayout.Bullet b : layout.bullets()) {
      if (b.square()) {
        out.add(Rect.of(ox + b.cx() - 1.75, oy + b.cy() - 1.75, 3.5, 3.5, defaultFill, Stroke.of(Paint.NONE, 0)));
      } else {
        out.add(new Ellipse(ox + b.cx(), oy + b.cy(), 2.5, 2.5, defaultFill, Stroke.of(Paint.NONE, 0)));
      }
    }
    Stroke thin = Stroke.of(Paint.BLACK, 0.5);
    for (TextLayout.TreeMark t : layout.trees()) {
      double x = ox + t.x();
      double cy = oy + t.cy();
      out.add(Rect.of(x + 15, cy - 1, 2, 2, backdrop, thin));
      out.add(new Line(x + 8, cy, x + 16, cy, thin));
      out.add(new Line(x + 8, oy + t.fromY(), x + 8, cy, thin));
    }
    return out;
  }

  /**
   * A rule: in a legend ({@code bleed > 0}, spec/creole-tables.md 6) {@code =} is two lines two apart and {@code .} is
   * dotted; elsewhere, where the stored output shows only a plain line (STA-01 m), every kind is a plain line.
   */
  private static void drawRule(TextLayout.RuleLine r, double width, double ox, double oy, double bleed,
      List<Element> out) {
    double x1 = ox + r.x1() - (r.x1() <= 0 ? bleed : 0);
    double x2 = ox + r.x2() + (r.x2() >= width ? bleed : 0);
    Stroke st = bleed > 0 && r.kind() == '.' ? Stroke.dashed(Paint.BLACK, 1, 1, 2) : Stroke.of(Paint.BLACK, 1);
    out.add(new Line(x1, oy + r.y(), x2, oy + r.y(), st));
    if (bleed > 0 && r.kind() == '=') {
      out.add(new Line(x1, oy + r.y() + 2, x2, oy + r.y() + 2, st));
    }
  }

  private static Line gridLine(TextLayout.GridLine g, double ox, double oy, Paint colour, double width) {
    return new Line(ox + g.x1(), oy + g.y1(), ox + g.x2(), oy + g.y2(), Stroke.of(colour, width));
  }

  private static boolean isSprite(TextLayout.Text t) {
    return t.style() != null && t.style().icon() != null && t.style().icon().isSprite();
  }

  /**
   * One path for an icon (spec/openiconic.md): its box has its left edge at {@code t.x()} and its top at
   * {@code t.iconTop()}; the fill is the colour of the run (the link colour inside a link); no decoration.
   */
  private static void drawIcon(TextLayout.Text t, double ox, double oy, Paint defaultFill, List<Element> out) {
    TextStyle st = t.style();
    if (st.icon().isSprite()) {
      drawSprite(t, ox, oy, defaultFill, out);
      return;
    }
    PathData pd = OpenIconic.path(st.icon().name(), t.font().size() / 12 * st.icon().scale(), ox + t.x(),
        oy + t.iconTop());
    if (pd == null) {
      return;
    }
    Paint fill = st.color() == null ? defaultFill : Paint.orElse(st.color().toSvg(), defaultFill);
    if (st.link() != null) {
      fill = LINK_COLOUR;
    }
    PathShape shape = new PathShape(pd, fill, null);
    if (st.link() != null) {
      String tip = st.link().tooltip() == null || st.link().tooltip().isEmpty()
          ? st.link().url() : st.link().tooltip();
      out.add(new Anchor(st.link().url(), tip, "_top", List.of(shape)));
    } else {
      out.add(shape);
    }
  }

  /**
   * The shapes of a sprite (spec/sprites.md 3): its box's top-left corner is at {@code t.x()}, {@code t.iconTop()},
   * the scale is the font size over 13 times the {@code scale} option, and the ink is the colour of the run unless the
   * {@code color} option says otherwise.
   */
  private static void drawSprite(TextLayout.Text t, double ox, double oy, Paint defaultFill, List<Element> out) {
    TextStyle st = t.style();
    Paint ink = st.color() == null ? defaultFill : Paint.orElse(st.color().toSvg(), defaultFill);
    if (st.link() != null) {
      ink = LINK_COLOUR;
    }
    double s = t.font().size() / 13 * st.icon().scale();
    List<Element> shapes = st.icon().sprite().elements(ox + t.x(), oy + t.iconTop(), s, ink, st.icon().color());
    if (st.link() != null) {
      String tip = st.link().tooltip() == null || st.link().tooltip().isEmpty()
          ? st.link().url() : st.link().tooltip();
      out.add(new Anchor(st.link().url(), tip, "_top", shapes));
    } else {
      out.addAll(shapes);
    }
  }

  private static TextRun blank(double x, double y, String family, FontSpec font, Paint fill) {
    return new TextRun(x, y, " ", family, font.size(), fill, font.bold(), font.italic(), Decoration.NONE, Double.NaN);
  }
}
