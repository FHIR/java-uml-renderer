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
package org.hl7.fhir.uml.activity;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.style.Themes;
import org.hl7.fhir.uml.svg.SvgDocument;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Renders one preprocessed block as a new-syntax activity diagram: parse, style, layout and drawing, furniture, SVG
 * (decision 0300). Never throws; every problem becomes an {@link Issue}. A block that is not an activity diagram
 * comes back as {@link ActivityParser.Outcome#NOT_ACTIVITY} with no image.
 */
public final class ActivityRenderer {

  /** The rendered image of the block. */
  public record Page(int index, String svg) {
  }

  /**
   * The outcome: pages (empty on error or for another kind), the issues found, and whether the layout ran out of its
   * time budget (then the caller must not start another full attempt on the block, decision 1369 S7).
   */
  public record Result(ActivityParser.Outcome outcome, List<Page> pages, List<Issue> issues, boolean timedOut) {
    public Result {
      pages = List.copyOf(pages);
      issues = List.copyOf(issues);
    }

    public Result(ActivityParser.Outcome outcome, List<Page> pages, List<Issue> issues) {
      this(outcome, pages, issues, false);
    }
  }

  private ActivityRenderer() {
  }

  /** Renders with the JDK measurer. */
  public static Result render(PreprocessResult pre, Limits limits) {
    return render(pre, limits, new JdkTextMeasurer());
  }

  /** Renders a preprocessed block. */
  public static Result render(PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    return render(pre, limits, measurer, LayoutClock.NO_DEADLINE);
  }

  /**
   * Renders a preprocessed block whose probe and parse poll the block's absolute {@code deadline}
   * ({@link System#nanoTime()} scale, read through {@link LayoutClock}; decision 1416). A probe or parse stopped by it is
   * the budget error at the block's first line, as is an accepted parse with no time left before drawing
   * (decision 1430). Both are marked {@link Result#timedOut()} so that no other diagram type is
   * tried; a rejection the parse completed is returned as it is, whenever the deadline passes, and the caller decides
   * (decision 1374 F3). The layout keeps its own budget from {@code limits}.
   */
  public static Result render(PreprocessResult pre, Limits limits, TextMeasurer measurer, long deadline) {
    long start = System.nanoTime();
    ActivityParser.Result pr = ActivityParser.parse(pre, limits, deadline);
    if (pr.timedOut()) {
      return budgetExceeded(pre);
    }
    if (pr.outcome() != ActivityParser.Outcome.ACTIVITY || pr.diagram().isEmpty()) {
      return new Result(pr.outcome(), List.of(), pr.issues());
    }
    ActivityDiagram d = pr.diagram().get();
    List<Issue> issues = new ArrayList<>(pr.issues());
    String file = pre.block() == null ? "" : pre.block().file();
    try {
      LayoutClock.check(deadline);
      SkinparamStore sp = new SkinparamStore();
      SkinparamReader reader = new SkinparamReader(sp);
      CommonCommandParser common = new CommonCommandParser();
      Theme theme = null;
      for (SourceLine sl : d.directives()) {
        if (Themes.isThemeLine(sl.text())) {
          theme = Themes.apply(sl.text(), sp, Theme.Family.ACTIVITY).orElse(theme);
        } else if (!reader.accept(sl.line(), sl.text())) {
          common.accept(sl.line(), sl.text());
        }
      }
      reader.finish();
      common.finish();
      ActStyle.applyStyleBlocks(d.styleLines(), sp);
      StyleResolver style = StyleResolver.withDefaults(null, sp);
      ActStyle as = new ActStyle(style, d.plainTheme());
      CommonCommands commands = common.build().withThemeScale(theme);
      CommonSettings settings = CommonSettings.from(style);
      double bannerH = 0;
      double bannerW = 0;
      List<Element> banner = new ArrayList<>();
      double offset = 0;
      List<String> skin = new ArrayList<>();
      var pad = sp.get("participantpadding");
      if (pad.isPresent()) {
        skin.add("'skinparam ParticipantPadding' is ignored: use a style instead");
        skin.add("<style>");
        skin.add("participant {");
        skin.add("  Padding " + pad.get());
        skin.add("}");
        skin.add("</style>");
      }
      List<String> lines = new ArrayList<>(skin);
      lines.addAll(d.banner());
      if (!lines.isEmpty()) {
        FontSpec mono = new FontSpec("monospace", 10, false, false);
        List<Double> ys = new ArrayList<>();
        double y = 23.641;
        for (int k = 0; k < lines.size(); k++) {
          ys.add(y);
          y += k < skin.size() ? 11.64 : 21.64;
        }
        for (int k = 0; k < lines.size(); k++) {
          String l = lines.get(k).replace(' ', '\u00A0');
          lines.set(k, l);
          bannerW = Math.max(bannerW, measurer.width(l, mono));
        }
        bannerH = ys.get(ys.size() - 1) - 23.641 + 16.641;
        offset = bannerH + 5;
        banner.add(Rect.rounded(13, 13, bannerW + 10, bannerH, 2.5, 2.5, Paint.of("#FFC"),
            Stroke.of(Paint.of("#FD8"), 3)));
        for (int k = 0; k < lines.size(); k++) {
          // a line's leading blanks are an x offset, not text (spec 23.7: banner, "Padding 50" at 32.041)
          String l = lines.get(k);
          String core = Regex.replaceFirst(l, "^\u00A0+", "");
          double dx = core.length() == l.length() ? 0 : measurer.width(l.substring(0, l.length() - core.length()), mono);
          banner.add(new TextRun(20 + dx, ys.get(k), core, "monospace", 10, Paint.BLACK, false, false,
              org.hl7.fhir.uml.draw.Decoration.NONE, measurer.width(core, mono)));
        }
      }
      // the layout gets what is left of the block's budget after parsing (decision 1369 S7)
      java.time.Duration left = limits == null ? null : remaining(limits.layoutBudget(), start);
      ActivityLayout layout = new ActivityLayout(as, measurer, left);
      ActivityLayout.Result lr = d.legacy().isEmpty() ? layout.layout(d, offset)
          : LegacyActivity.layout(d.legacy(), as, measurer, left);
      List<Element> els = new ArrayList<>(banner);
      els.addAll(lr.elements());
      // the plain theme's margin is 5 smaller on the right and below as well (spec activity 16d)
      double cut = as.plain() && d.legacy().isEmpty() ? ActivityLayout.PLAIN_SHIFT : 0;
      double natW = lr.maxX() + 19 - cut;
      double natH = lr.maxY() + 19 - cut;
      if (bannerW > 0) {
        natW = Math.max(natW, 13 + bannerW + 10 + 16.97);
      }
      natW = Math.max(natW, 1);
      natH = Math.max(natH, 1);
      Body body = new Body(els, Math.floor(natW) + 1, Math.floor(natH) + 1, natW, natH);
      // the plain theme draws the title 5 higher and leaves the body where it is (corpus MII-PRO, THM-03-activity/plain)
      FurnitureResult fr = FurnitureComposer.compose("ACTIVITY", body, commands, settings, style, measurer,
          cut > 0 ? FurnitureMetrics.ACTIVITY.withTitleRaise(cut) : FurnitureMetrics.ACTIVITY);
      DisplayList list = withBackgroundRect(fr.list(), settings);
      SvgDocument doc = SvgWriter.write(list, fr.options(""));
      if (limits != null && doc.text().length() > limits.maxOutputChars()) {
        issues.add(Issue.error(file, 0, "the drawing is too large (more than " + limits.maxOutputChars()
            + " characters)"));
        // A parsed activity that exceeds the SVG limit needs no class fallback.
        return new Result(ActivityParser.Outcome.ACTIVITY, List.of(), issues);
      }
      return new Result(ActivityParser.Outcome.ACTIVITY, List.of(new Page(0, doc.text())), issues);
    } catch (LayoutClock.Expired e) {
      return budgetExceeded(pre);
    } catch (ActivityLayout.Timeout e) {
      issues.add(Issue.error(file, 0, "layout budget exceeded"));
      return new Result(ActivityParser.Outcome.ERROR, List.of(), issues, true);
    } catch (RuntimeException | StackOverflowError e) {
      issues.add(Issue.error(file, 0, e instanceof StackOverflowError ? "The diagram is nested too deeply to draw"
          : "internal error while drawing the activity diagram: " + e));
      return new Result(ActivityParser.Outcome.ERROR, List.of(), issues);
    }
  }

  private static Result budgetExceeded(PreprocessResult pre) {
    String file = pre.block() == null ? "" : pre.block().file();
    int line = pre.block() == null ? 0 : pre.block().startLine();
    return new Result(ActivityParser.Outcome.ERROR, List.of(),
        List.of(Issue.error(file, line, "The layout time budget was exceeded")), true);
  }

  /** What is left of {@code budget} since {@code start} (never negative); null stays null (no limit). */
  private static java.time.Duration remaining(java.time.Duration budget, long start) {
    if (budget == null) {
      return null;
    }
    long used = System.nanoTime() - start;
    try {
      return budget.minusNanos(used).isNegative() ? java.time.Duration.ZERO : budget.minusNanos(used);
    } catch (ArithmeticException e) {
      return budget;
    }
  }

  /** A page colour other than the default white is also drawn as a rectangle over the whole canvas. */
  private static DisplayList withBackgroundRect(DisplayList l, CommonSettings settings) {
    if (settings.backgroundIsDefault() || l.background() == null || l.background().isNone()) {
      return l;
    }
    List<Element> els = new ArrayList<>();
    els.add(Rect.of(0, 0, l.width(), l.height(), l.background(), Stroke.of(Paint.NONE, 0)));
    els.addAll(l.elements());
    return new DisplayList(l.diagramType(), l.width(), l.height(), l.background(), els, l.exactWidth(),
        l.exactHeight());
  }
}
