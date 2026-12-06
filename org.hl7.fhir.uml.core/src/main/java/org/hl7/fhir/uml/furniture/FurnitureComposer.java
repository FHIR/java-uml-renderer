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
import java.util.OptionalDouble;
import java.util.function.Function;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.DisplayTransform;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonCommands.FurnitureText;
import org.hl7.fhir.uml.model.CommonCommands.HAlign;
import org.hl7.fhir.uml.model.CommonCommands.Legend;
import org.hl7.fhir.uml.model.CommonCommands.VAlign;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.style.ResolvedFont;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.RichText;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Pipeline step 7: takes the drawn body of a diagram and the common commands and produces the
 * final display list: header, title, body, legend, caption and footer in the oracle's positions,
 * the canvas rounded to whole pixels, {@code scale} applied, {@code topurl} applied, background
 * set. The numbers come from decision 0013 and {@code docs/spec/defaults.md} section 5.
 *
 * <p>Order in the output: header, title, body, legend, caption, footer (the oracle's order).
 */
public final class FurnitureComposer {

  // Measured on DEF-08 / DEF-19 (see decision 0013).
  private static final double TITLE_PAD = 5;
  private static final double HEADER_TO_TITLE = 11;
  private static final double TITLE_TO_BODY = 6;
  private static final double LEGEND_RADIUS = 7.5;
  private static final double CAPTION_GAP = 14;
  private static final double CAPTION_TO_FOOTER = 2;
  private static final double LEGEND_TO_FOOTER = 13;
  /** Footer top relative to the unrounded body bottom when no legend or caption sits between. */
  private static final double FOOTER_ONLY_OFFSET = -5;
  private static final double EPS = 1e-6;

  private FurnitureComposer() {}

  /**
   * Composes the final image.
   *
   * @param diagramType value for {@code data-diagram-type}
   * @param body the drawn body
   * @param commands the common commands (use {@link CommonCommands#NONE} for none)
   * @param settings the document-level skinparams
   * @param style resolver including the default look
   * @param measurer text measurer
   * @param metrics {@link FurnitureMetrics#SEQUENCE} or {@link FurnitureMetrics#GRAPH}
   */
  public static FurnitureResult compose(String diagramType, Body body, CommonCommands commands,
      CommonSettings settings, StyleResolver style, TextMeasurer measurer,
      FurnitureMetrics metrics) {
    return compose(diagramType, body, commands, settings, style, measurer, metrics, CreoleParser::parse);
  }

  /** Composes data furniture with literal text when its markup has used up the drawing budget. */
  public static FurnitureResult composePlainData(String diagramType, Body body, CommonCommands commands,
      StyleResolver style, TextMeasurer measurer) {
    return compose(diagramType, body, commands, CommonSettings.defaults(), style, measurer, FurnitureMetrics.DATA,
        CreoleParser::literal);
  }

  private static FurnitureResult compose(String diagramType, Body body, CommonCommands commands,
      CommonSettings settings, StyleResolver style, TextMeasurer measurer, FurnitureMetrics metrics,
      Function<String, RichText> markup) {
    double inset = metrics.inset();
    FurnitureText title = commands.title();
    FurnitureText header = commands.header();
    FurnitureText footer = commands.footer();
    FurnitureText caption = commands.caption();
    Legend legend = commands.legend();
    boolean any = title != null || header != null || footer != null || caption != null
        || legend != null;

    double canvasW = body.canvasWidth();
    double canvasH = body.canvasHeight();
    double slackW = body.canvasWidth() - body.naturalWidth();
    double slackH = body.canvasHeight() - body.naturalHeight();
    double exactNaturalH = Double.NaN;
    List<Element> elements = new ArrayList<>();

    if (!any) {
      elements.addAll(body.elements());
    } else {
      Look titleLook = look(style, "title", 14, true, metrics.defaultFontSizeApplies());
      Look headerLook = look(style, "header", 10, false, metrics.defaultFontSizeApplies());
      Look footerLook = look(style, "footer", 10, false, metrics.defaultFontSizeApplies());
      Look captionLook = look(style, "caption", 14, false, metrics.defaultFontSizeApplies());
      Look legendLook = look(style, "legend", 14, false, metrics.defaultFontSizeApplies());

      Align headerAlign = align(header == null ? null : header.align(), Align.RIGHT);
      Align footerAlign = align(footer == null ? null : footer.align(), Align.CENTER);
      TextLayout tl = title == null ? null
          : layout(markup.apply(blankLastLine(title.text())), titleLook.font, Align.CENTER, measurer);
      TextLayout hl = header == null ? null
          : layout(markup.apply(header.text()), headerLook.font, headerAlign, measurer);
      TextLayout fl = footer == null ? null
          : layout(markup.apply(footer.text()), footerLook.font, footerAlign, measurer);
      TextLayout cl = caption == null ? null
          : layout(markup.apply(caption.text()), captionLook.font, Align.CENTER, measurer);
      TextLayout ll = legend == null ? null
          : layout(markup.apply(blankLines(legend.text())), legendLook.font, Align.LEFT, measurer);
      double legendW = ll == null ? 0 : ll.width() + 2 * metrics.legendPad();
      double legendH = ll == null ? 0 : ll.height() + 2 * metrics.legendPad();

      // Frame width: what furniture is centred over.
      double bodyFrame = canvasW - metrics.frameTrim();
      double frame = bodyFrame;
      if (tl != null) {
        frame = Math.max(frame, tl.width() + 2 * metrics.sidePad());
      }
      if (cl != null) {
        frame = Math.max(frame, cl.width() + 2 * metrics.sidePad());
      }
      if (hl != null) {
        frame = Math.max(frame, hl.width() + 2 * inset);
      }
      if (fl != null) {
        frame = Math.max(frame, fl.width() + 2 * inset);
      }
      if (ll != null) {
        frame = Math.max(frame, legendW + metrics.legendFrameExtra());
      }
      double shiftX = Math.max(0, (frame - bodyFrame) / 2);

      // Top: header, title, then the body.
      double headerBottom = 0;
      if (hl != null) {
        double top = inset;
        double x = switch (headerAlign) {
          case LEFT -> inset;
          case CENTER -> (frame - hl.width()) / 2;
          default -> frame - inset - hl.width();
        };
        elements.add(group("header", header.sourceLine(),
            TextDrawing.draw(hl, x, top, headerLook.fill, measurer)));
        headerBottom = top + hl.height();
      }
      double shiftY = 0;
      double bodyTop = 0;
      if (tl != null) {
        double top = hl != null ? headerBottom + HEADER_TO_TITLE : 10 + inset;
        // skinparam Padding N: the title text sits N lower and the body 2N lower (decision 0100)
        double tpad = style.number("padding", Selector.NONE).orElse(0);
        elements.add(group("title", title.sourceLine(),
            plainSpaces(TextDrawing.draw(tl, (frame - tl.width()) / 2, top + tpad - metrics.titleRaise(), titleLook.fill,
                measurer))));
        bodyTop = top + tl.height() + TITLE_TO_BODY + (5 - inset) + 2 * tpad;
      } else if (hl != null) {
        // a header alone: the body's own 10 top margin is part of the gap (SEQ-39/f: heads 12.777 below the canvas top)
        bodyTop = headerBottom + TITLE_TO_BODY + (5 - inset) - 10;
      }
      shiftY = bodyTop;
      Group topLegend = null;
      if (legend != null && legend.vertical() == VAlign.TOP) {
        // evidence: corpus medcomdk/ehmiTransitionsModel k1-k9 (title, then 'legend top'): the legend sits 17 below the
        // body top and the body starts 8 below the legend
        boolean titled = tl != null || hl != null || metrics.legendTopLikeTitled();
        // activity diagrams: with no title the legend starts 22 down and the body 3 below it (corpus
        // authorization-model-evaluation)
        double legendTop = shiftY + (titled ? 17 : metrics.floorCanvas() ? 22 : 12);
        topLegend = legendGroup(legend, ll, legendW, legendH, frame, legendTop, metrics, legendLook,
            style, measurer);
        shiftY = legendTop + legendH + (titled ? 8 : metrics.floorCanvas() ? 3 : 13);
      }
      if (topLegend != null) {
        elements.add(topLegend);
      }
      elements.addAll(DisplayTransform.translate(body.elements(), shiftX, shiftY));

      // Bottom: legend, caption, footer.
      double cursor = shiftY + canvasH - body.bottomSlack() + metrics.bodyBottomGap();
      double maxBottom = Double.NaN;
      boolean captionLast = false;
      boolean legendLast = false;
      if (legend != null && legend.vertical() == VAlign.BOTTOM) {
        elements.add(legendGroup(legend, ll, legendW, legendH, frame, cursor, metrics, legendLook,
            style, measurer));
        cursor += legendH;
        maxBottom = cursor;
        legendLast = true;
      }
      if (cl != null) {
        boolean legendLastAbove = legendLast;
        legendLast = false;
        double top = cursor + CAPTION_GAP - (legendLastAbove ? 0 : metrics.captionLift());
        elements.add(group("caption", caption.sourceLine(),
            TextDrawing.draw(cl, (frame - cl.width()) / 2, top, captionLook.fill, measurer)));
        cursor = top + cl.height();
        maxBottom = cursor;
        captionLast = true;
      }
      if (fl != null) {
        legendLast = false;
        double top = !Double.isNaN(maxBottom) ? cursor + (captionLast ? CAPTION_TO_FOOTER : LEGEND_TO_FOOTER)
            : shiftY + (canvasH - slackH) + FOOTER_ONLY_OFFSET;
        double x = switch (footerAlign) {
          case LEFT -> inset;
          case RIGHT -> frame - inset - fl.width();
          default -> (frame - fl.width()) / 2;
        };
        elements.add(group("footer", footer.sourceLine(),
            TextDrawing.draw(fl, x, top, footerLook.fill, measurer)));
        maxBottom = top + fl.height();
      }
      double w = Math.ceil(shiftX + canvasW - EPS);
      if (metrics.floorCanvas()) {
        w = Math.floor(shiftX + canvasW - slackW + EPS) + 1;
      }
      if (frame > bodyFrame + EPS) {
        // furniture wider than the body: the frame (not the body) sets the canvas
        w = Math.max(Math.floor(frame + metrics.widthTrail() + EPS), w);
      }
      // a sequence diagram's height is the ceiling of everything above its bottom, not the body already rounded up plus
      // the furniture above it (spec sequence 19.6, decision 1340)
      double h = Math.ceil(shiftY + ("SEQUENCE".equals(diagramType) ? body.naturalHeight() : canvasH) - EPS);
      if (metrics.floorCanvas()) {
        h = Math.floor(shiftY + canvasH - slackH + EPS) + 1;
      }
      if (!Double.isNaN(maxBottom)) {
        h = Math.max(Math.floor(maxBottom + (legendLast ? metrics.legendBottomTrail() : metrics.bottomTrail()) + EPS), h);
      }
      canvasW = w;
      canvasH = h;
      if (!metrics.floorCanvas() && Double.isNaN(maxBottom) && !"SEQUENCE".equals(diagramType)) {
        // the natural height the oracle holds is the body's plus the unrounded furniture above it; the integer canvas
        // rounds the whole sum, not the furniture offset (2023genderharmony: header 24.555 + 477 = 501.555, not 502;
        // spec scale 10, decision 1364)
        exactNaturalH = shiftY + body.naturalHeight();
      }
    }

    double naturalW = canvasW - slackW;
    double naturalH = Double.isNaN(exactNaturalH) ? canvasH - slackH : exactNaturalH;
    double exactW = 0;
    double exactH = 0;
    double f = commands.scale() != null ? commands.scale().factor(naturalW, naturalH) : 1;
    // skinparam dpi multiplies on top of the scale command (decision 0050); the max / box
    // comparisons above use the undpi'd natural size.
    OptionalDouble dpi = style.number("dpi", Selector.NONE);
    if (dpi.isPresent() && dpi.getAsDouble() > 0 && dpi.getAsDouble() <= MAX_DPI) {
      f *= dpi.getAsDouble() / DEFAULT_DPI;
      // the side cap of the scale command holds for the factor with the dpi in it (decision 1345)
      double side = Math.max(naturalW, naturalH);
      if (side > 0 && f * side > org.hl7.fhir.uml.model.ScaleSpec.MAX_SIDE) {
        f = org.hl7.fhir.uml.model.ScaleSpec.MAX_SIDE / side;
      }
    }
    {
      if (f != 1) {
        elements = new ArrayList<>(DisplayTransform.scale(elements, f));
        exactW = canvasW * f;
        exactH = canvasH * f;
        canvasW = Math.max(1, Math.floor(exactW + EPS));
        canvasH = Math.max(1, Math.floor(exactH + EPS));
      }
    }
    List<Element> finalElements = TopUrl.apply(elements, settings.topUrl());
    Paint bg = settings.background();
    if (!settings.fixedDimensions() && settings.backgroundIsDefault()) {
      bg = Paint.NONE;
    }
    DisplayList list = new DisplayList(diagramType, canvasW, canvasH, bg, finalElements, exactW,
        exactH);
    return new FurnitureResult(list, settings.fixedDimensions());
  }

  // ---- helpers ----

  private static final double DEFAULT_DPI = 96;
  private static final double MAX_DPI = 2400;

  private record Look(FontSpec font, Paint fill) {}

  private static Look look(StyleResolver style, String prefix, double defaultSize,
      boolean defaultBold, boolean honourDefaultFontSize) {
    ResolvedFont rf = style.font(prefix, Selector.NONE);
    // the role's own size, else the document's defaultFontSize (decision 0090)
    OptionalDouble own = style.userNumber(prefix + "fontsize", honourDefaultFontSize ? "defaultfontsize" : null,
        Selector.NONE);
    double size = own.isPresent() && own.getAsDouble() > 0 ? own.getAsDouble() : defaultSize;
    boolean bold = style.string(prefix + "fontstyle").isPresent() ? rf.bold() : defaultBold;
    FontSpec font = new FontSpec(rf.name(), size, bold, rf.italic());
    Paint fill = rf.color() == null ? Paint.BLACK
        : Paint.orElse(rf.color().toSvg(), Paint.BLACK);
    return new Look(font, fill);
  }

  private static Align align(HAlign a, Align dflt) {
    if (a == null) {
      return dflt;
    }
    return switch (a) {
      case LEFT -> Align.LEFT;
      case RIGHT -> Align.RIGHT;
      default -> Align.CENTER;
    };
  }

  /** Stands for a blank line while it is laid out: a space wide, and not what a table cell's blanks are written as. */
  private static final String BLANK_LINE = "\u00A0\u200B";

  /**
   * A title whose last line is blank keeps that line (written as a lone space, decision 0060): it
   * takes a line of height and draws a space.
   */
  private static String blankLastLine(String text) {
    String src = text.replace("\\n", "\n");
    int nl = src.lastIndexOf('\n');
    if (nl < 0 || !src.substring(nl + 1).isBlank()) {
      return text;
    }
    return src.substring(0, nl + 1) + BLANK_LINE;
  }

  /**
   * Every blank line of a legend keeps its line: it takes a line of height and draws a space. Real line breaks and
   * the {@code \n} escape both end a line; the text keeps which was which (a table row goes on after the escape only).
   */
  private static String blankLines(String text) {
    StringBuilder sb = new StringBuilder();
    int start = 0;
    int n = text.length();
    for (int i = 0; i <= n; i++) {
      boolean real = i < n && text.charAt(i) == '\n';
      boolean escape = i + 1 < n && text.charAt(i) == '\\' && text.charAt(i + 1) == 'n'
          && (i == 0 || text.charAt(i - 1) != '~');
      if (i == n || real || escape) {
        String line = text.substring(start, i);
        sb.append(line.isBlank() ? BLANK_LINE : line);
        if (i < n) {
          sb.append(real ? "\n" : "\\n");
        }
        start = escape ? i + 2 : i + 1;
        if (escape) {
          i++;
        }
      }
    }
    return sb.toString();
  }

  private static List<Element> plainSpaces(List<Element> in) {
    List<Element> out = new ArrayList<>();
    for (Element e : in) {
      if (e instanceof TextRun t && t.text().equals(BLANK_LINE)) {
        out.add(new TextRun(t.x(), t.y(), " ", t.fontFamily(), t.fontSize(), t.fill(), t.bold(),
            t.italic(), t.decoration(), Double.NaN));
      } else {
        out.add(e);
      }
    }
    return out;
  }

  private static TextLayout layout(RichText text, FontSpec font, Align align, TextMeasurer m) {
    return TextBlockLayout.layout(text, m, LayoutOptions.of(font, align));
  }

  private static Group group(String cssClass, int line, List<Element> children) {
    Markers mk = Markers.of(cssClass);
    if (line > 0) {
      mk.sourceLine(line);
    }
    return new Group(mk, null, children);
  }

  private static Group legendGroup(Legend legend, TextLayout ll, double w, double h, double frame,
      double top, FurnitureMetrics metrics, Look look, StyleResolver style, TextMeasurer m) {
    double x;
    HAlign a = legend.horizontal();
    if (metrics.legendAlignHonoured() && a == HAlign.LEFT) {
      x = metrics.legendSideMargin();
    } else if (metrics.legendAlignHonoured() && a == HAlign.RIGHT) {
      x = frame - metrics.legendSideMargin() - w;
    } else if (metrics.legendRightHonoured() && a == HAlign.RIGHT) {
      x = frame - 17 - w;
    } else {
      x = (frame - w) / 2;
    }
    // by the stored output a document that sets its own page colour draws the legend without a fill (decision 0322)
    Paint dflt = style.userSets("backgroundcolor", Selector.NONE) ? Paint.NONE : Paint.of("#DDD");
    Paint fill = dflt;
    if (style.userSets("legendbackgroundcolor", Selector.NONE)) {
      java.util.Optional<org.hl7.fhir.uml.style.Color> c = style.color("legendbackgroundcolor", Selector.NONE);
      if (c.isEmpty() && style.string("legendbackgroundcolor").map(v -> v.strip().equalsIgnoreCase("none")).orElse(false)) {
        fill = Paint.NONE;
      } else if (c.isPresent()) {
        // a legend colour equal to the page colour (white unless set) draws no fill (TXT-08-legend-table-skin)
        org.hl7.fhir.uml.style.Color page = style.color("backgroundcolor", Selector.NONE)
            .orElse(org.hl7.fhir.uml.style.Color.rgb(255, 255, 255));
        fill = c.get().isTransparent() || c.get().equals(page) ? Paint.NONE : Paint.orElse(c.get().toSvg(), dflt);
      }
    }
    double radius = style.userNumber("roundcorner", null, Selector.NONE).stream().map(v -> v / 2).findFirst()
        .orElse(LEGEND_RADIUS);
    Paint border = style.color("legendbordercolor", Selector.NONE)
        .map(c -> Paint.orElse(c.toSvg(), Paint.BLACK)).orElse(Paint.BLACK);
    double thickness = style.number("legendborderthickness", Selector.NONE).orElse(1);
    List<Element> kids = new ArrayList<>();
    // a zero border thickness draws no frame at all, fill included (corpus smart-ig-starter-kit style.iuml, 11 files)
    if (thickness > 0) {
      kids.add(Rect.rounded(x, top, w, h, radius, radius, fill,
          Stroke.of(border, thickness)));
    }
    kids.addAll(plainSpaces(
        TextDrawing.draw(ll, x + metrics.legendPad(), top + metrics.legendPad(), look.fill, m, Paint.NONE, false,
            metrics.legendPad())));
    return group("legend", legend.sourceLine(), kids);
  }
}
