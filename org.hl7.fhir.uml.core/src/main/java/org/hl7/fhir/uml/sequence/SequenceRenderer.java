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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleBlockReader;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.style.Themes;
import org.hl7.fhir.uml.svg.SvgDocument;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.SpriteSet;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Renders one preprocessed block as a sequence diagram: parse, style, layout, drawing, furniture, SVG. Never throws;
 * every problem becomes an {@link Issue}. A block that is not a sequence diagram comes back with
 * {@link ParseResult.Outcome#NOT_SEQUENCE} and no pages (the type detector owns that decision).
 */
public final class SequenceRenderer {

  /** One image of the block (a diagram with {@code newpage} has several). */
  public record Page(int index, String svg) {
  }

  /** The outcome: pages (empty on error or for another kind) and the issues found. A nesting error ends dispatch. */
  public record Result(ParseResult.Outcome outcome, List<Page> pages, List<Issue> issues, boolean nestingLimitExceeded) {
    public Result {
      pages = List.copyOf(pages);
      issues = List.copyOf(issues);
    }

    public Result(ParseResult.Outcome outcome, List<Page> pages, List<Issue> issues) {
      this(outcome, pages, issues, false);
    }
  }

  private SequenceRenderer() {
  }

  /** Renders with the JDK measurer. */
  public static Result render(PreprocessResult pre, Limits limits) {
    return render(pre, limits, new JdkTextMeasurer());
  }

  /**
   * Renders a preprocessed block. Inside a caller's sprite scope (the facade's: it has collected the definitions and
   * reported what is wrong with them, decision 1315) the block is rendered as it is; otherwise the sprites of the
   * block are collected here, within the limits and the clock of {@code limits}.
   */
  public static Result render(PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    return render(pre, limits, measurer, LayoutClock.NO_DEADLINE);
  }

  /**
   * {@link #render(PreprocessResult, Limits, TextMeasurer)} with the block's absolute {@code deadline}
   * ({@link System#nanoTime()} scale, read through {@link LayoutClock}). The parse polls it and the renderer checks
   * it before drawing (decisions 1416, 1430). The layout keeps its own budget from {@code limits}.
   */
  public static Result render(PreprocessResult pre, Limits limits, TextMeasurer measurer, long deadline) {
    if (SpriteSet.inScope()) {
      return renderParsed(pre, limits, measurer, deadline);
    }
    SpriteSet.Collected sprites = SpriteSet.collect(pre.lines(), pre.block().file(), limits,
        SpriteSet.deadline(LayoutClock.nanoTime(), limits));
    if (sprites.set().isEmpty() && sprites.issues().isEmpty()) {
      return renderParsed(pre, limits, measurer, deadline);
    }
    if (sprites.hasErrors()) {
      return new Result(ParseResult.Outcome.ERROR, List.of(), sprites.issues());
    }
    PreprocessResult parsed = new PreprocessResult(pre.block(), sprites.lines(), pre.pragmas(), pre.issues());
    Result r = SpriteSet.within(sprites.set(), () -> renderParsed(parsed, limits, measurer, deadline));
    List<Issue> all = new ArrayList<>(sprites.issues());
    all.addAll(r.issues());
    if (sprites.set().exceeded()) {
      all.add(Issue.error(pre.block().file(), pre.block().startLine(), "The sprites used by the diagram draw more than "
          + sprites.set().useLimit() + " shapes and path segments in all"));
      return new Result(ParseResult.Outcome.ERROR, List.of(), all);
    }
    return new Result(r.outcome(), r.pages(), all, r.nestingLimitExceeded());
  }

  private static Result renderParsed(PreprocessResult pre, Limits limits, TextMeasurer measurer, long blockDeadline) {
    ParseResult pr = SequenceParser.parse(pre, limits, blockDeadline);
    if (pr.outcome() != ParseResult.Outcome.SEQUENCE || pr.diagram().isEmpty()) {
      return new Result(pr.outcome(), List.of(), pr.issues(), pr.nestingLimitExceeded());
    }
    List<Issue> issues = new ArrayList<>(pr.issues());
    SequenceDiagram d = pr.diagram().get();
    try {
      LayoutClock.check(blockDeadline);
      return Regex.within(LayoutClock.after(limits.layoutBudget()), () -> draw(pre, limits, measurer, d, issues));
    } catch (LayoutClock.Expired e) {
      return budgetExceeded(pre);
    } catch (Regex.Expired | SequenceLayout.LayoutTimeout e) {
      if (blockDeadline != LayoutClock.NO_DEADLINE) {
        return budgetExceeded(pre);
      }
      issues.add(Issue.error(pre.block() == null ? "" : pre.block().file(), 0, "layout budget exceeded"));
      return new Result(ParseResult.Outcome.ERROR, List.of(), issues);
    } catch (RuntimeException e) {
      issues.add(Issue.error(pre.block() == null ? "" : pre.block().file(), 0,
          "internal error while drawing the sequence diagram: " + e));
      return new Result(ParseResult.Outcome.ERROR, List.of(), issues);
    }
  }

  private static Result budgetExceeded(PreprocessResult pre) {
    String file = pre.block() == null ? "" : pre.block().file();
    int line = pre.block() == null ? 0 : pre.block().startLine();
    return new Result(ParseResult.Outcome.ERROR, List.of(),
        List.of(Issue.budgetExceeded(file, line)));
  }

  private static Result draw(PreprocessResult pre, Limits limits, TextMeasurer measurer, SequenceDiagram d,
      List<Issue> issues) {
    SkinparamStore sp = new SkinparamStore();
    SkinparamReader reader = new SkinparamReader(sp);
    CommonCommandParser common = new CommonCommandParser();
    Theme theme = replay(d.directives(), reader, common, sp);
    reader.finish();
    common.finish();
    StyleResolver style = StyleResolver.withDefaults(null, sp);
    StyleBlockReader styleBlocks = new StyleBlockReader();
    for (Directive directive : d.directives()) {
      if (directive.keyword().equals("style")) {
        styleBlocks.accept(0, "<style>");
        for (String line : directive.body()) {
          styleBlocks.accept(0, line);
        }
        styleBlocks.accept(0, "</style>");
      }
    }
    styleBlocks.finish();
    SeqStyle seq = new SeqStyle(style, styleBlocks.sheet());
    SeqText text = new SeqText(measurer);
    CommonCommands commands = common.build().withThemeScale(theme);
    CommonSettings settings = CommonSettings.from(style);
    List<String> banner = banner(sp, d);
    int blockStart = pre.block() == null ? 0 : pre.block().startLine();
    long deadline = SequenceLayout.deadlineFor(limits);
    return Regex.within(deadline, () -> {
      List<SvgDocument> docs = new ArrayList<>();
      int pages = Math.max(1, d.pageCount());
      SequenceLayout.PagePlan plan = null;
      for (int page = 0; page < pages; page++) {
        double offset = 0;
        Placed.Banner b = null;
        if (!banner.isEmpty()) {
          double w = 0;
          for (String l : banner) {
            w = Math.max(w, measurer.width(l, new org.hl7.fhir.uml.text.FontSpec("monospace", 10, false, false)));
          }
          double h = 5 + Placed.BANNER_LINE * banner.size();
          b = new Placed.Banner(banner, w + 10, h);
          offset = h + 5;
        }
        if (page == 0) {
          plan = SequenceLayout.plan(d, seq, text, limits, offset, deadline);
        }
        Placed placed = SequenceLayout.layout(d, seq, text, limits, page, offset, plan, deadline);
        placed.banner = b;
        double shift = seq.number("themeleftshift", seq.plain(), 0);
        double shiftY = seq.number("themetopshift", seq.plain(), 0);
        double extraW = seq.number("themeextrawidth", seq.plain(), 0);
        double extraH = seq.number("themeextraheight", seq.plain(), 0);
        Body body = SequenceDrawing.draw(placed, d, seq, measurer, blockStart, shift, extraW);
        if (shift != 0 || shiftY != 0 || extraW != 0 || extraH != 0) {
          // a theme that indents the whole diagram and widens its margins (plain: 10 and 5, margins 20 / 15 / 16.2,
          // THM-01/plain, THM-10/plain; spec/themes.md 12)
          double nw = body.naturalWidth() + extraW;
          double nh = body.naturalHeight() + extraH;
          List<org.hl7.fhir.uml.draw.Element> moved = body.elements();
          List<org.hl7.fhir.uml.draw.Element> fixed = List.of();
          if (b != null) {
            // the warning banner keeps its place and its own width: only the diagram under it is indented and widened
            // (SEQ-33-participant-padding-lane k)
            int nb = 1 + banner.size();
            fixed = body.elements().subList(0, nb);
            moved = body.elements().subList(nb, body.elements().size());
            nw = Math.max(Math.max(placed.maxX + 10, placed.headsRight + 10 + placed.headRightMargin) + extraW,
                8 + b.width() + 12);
          }
          List<org.hl7.fhir.uml.draw.Element> all = new ArrayList<>(fixed);
          all.addAll(org.hl7.fhir.uml.draw.DisplayTransform.translate(moved, shift, shiftY));
          body = new Body(all, Math.floor(nw) + 1, Math.floor(nh) + 1, nw, nh, body.bottomSlack());
        }
        CommonCommands cc = page == 0 ? commands : pageCommands(commands, d, page);
        FurnitureResult fr = FurnitureComposer.compose("SEQUENCE", body, cc, settings, style, measurer,
            FurnitureMetrics.SEQUENCE);
        DisplayList list = withBackgroundRect(fr.list(), settings);
        SvgDocument doc = SvgWriter.write(list, fr.options(org.hl7.fhir.uml.svg.IdScope.prefix(page)));
        if (doc.text().length() > limits.maxOutputChars()) {
          issues.add(Issue.error(pre.block() == null ? "" : pre.block().file(), 0,
              "the drawing is too large (more than " + limits.maxOutputChars() + " characters)"));
          return new Result(ParseResult.Outcome.ERROR, List.of(), issues);
        }
        docs.add(doc);
      }
      List<Page> out = new ArrayList<>();
      for (int i = 0; i < docs.size(); i++) {
        out.add(new Page(i, docs.get(i).text()));
      }
      return new Result(ParseResult.Outcome.SEQUENCE, out, issues);
    });
  }

  /** A page colour other than the default white is also drawn as a rectangle over the whole canvas. */
  private static DisplayList withBackgroundRect(DisplayList l, CommonSettings settings) {
    if (settings.backgroundIsDefault() || l.background() == null || l.background().isNone()) {
      return l;
    }
    List<org.hl7.fhir.uml.draw.Element> els = new ArrayList<>();
    els.add(org.hl7.fhir.uml.draw.Rect.of(0, 0, l.width(), l.height(), l.background(),
        org.hl7.fhir.uml.draw.Stroke.of(org.hl7.fhir.uml.draw.Paint.NONE, 0)));
    els.addAll(l.elements());
    return new DisplayList(l.diagramType(), l.width(), l.height(), l.background(), els, l.exactWidth(),
        l.exactHeight());
  }

  private static CommonCommands pageCommands(CommonCommands c, SequenceDiagram d, int page) {
    int k = 0;
    CommonCommands.FurnitureText title = null;
    for (Item it : d.items()) {
      if (it instanceof Item.NewPage np) {
        k++;
        if (k == page) {
          title = np.title() == null || np.title().isBlank() ? null
              : new CommonCommands.FurnitureText(np.title(), null, 0);
          break;
        }
      }
    }
    return new CommonCommands(title, c.header(), c.footer(), c.caption(), c.legend(), c.scale(),
        c.visibilities());
  }

  private static List<String> banner(SkinparamStore sp, SequenceDiagram d) {
    List<String> lines = new ArrayList<>();
    var pad = sp.get("participantpadding");
    if (pad.isPresent()) {
      lines.add("Pad participants with a style (ParticipantPadding is ignored):");
      lines.add("<style>");
      lines.add("participant {");
      lines.add("  Padding " + pad.get());
      lines.add("}");
      lines.add("</style>");
    } else if (hasLegacySlashNote(d.items())) {
      lines.add("Beginning a note with '/' joins it to the previous note's row; that form is old, so use '&' now.");
    }
    return lines;
  }

  private static boolean hasLegacySlashNote(List<Item> items) {
    ArrayDeque<List<Item>> pending = new ArrayDeque<>();
    pending.push(items);
    while (!pending.isEmpty()) {
      for (Item it : pending.pop()) {
        if (it instanceof Item.Note n && n.legacySlash()) {
          return true;
        }
        if (it instanceof Item.Group g) {
          for (Item.Branch b : g.branches()) {
            pending.push(b.items());
          }
        }
      }
    }
    return false;
  }

  /**
   * Feeds the parser's raw directives to the style and common-command readers as the lines they were written as. Each
   * line is offered to the skinparam reader first, then to the common-command reader (decisions 0012 and 0013).
   */
  /**
   * A {@code !theme} line writes the theme's values into {@code sp} at its position, so what was set before it is
   * replaced and what follows wins (decision 1100). Returns the last theme applied, or null.
   */
  static Theme replay(List<Directive> directives, SkinparamReader reader, CommonCommandParser common,
      SkinparamStore sp) {
    Theme theme = null;
    for (Directive dv : directives) {
      if (dv.keyword().equals("theme")) {
        theme = Themes.apply(dv.text(), sp, Theme.Family.SEQUENCE).orElse(theme);
        continue;
      }
      int line = dv.source() == null ? 0 : dv.source().line();
      for (String l : lines(dv)) {
        if (!reader.accept(line, l)) {
          common.accept(line, l);
        }
      }
    }
    return theme;
  }

  private static List<String> lines(Directive dv) {
    List<String> out = new ArrayList<>();
    String kw = dv.keyword();
    switch (kw) {
      case "title", "caption", "header", "footer" -> {
        String align = dv.option().isEmpty() ? "" : dv.option() + " ";
        if (!dv.body().isEmpty() || dv.text().isEmpty()) {
          out.add(align + kw);
          out.addAll(dv.body());
          out.add("end " + kw);
        } else {
          out.add(align + kw + " " + dv.text());
        }
      }
      case "legend" -> {
        String opt = dv.option().strip();
        String vertical = "";
        String horizontal = "";
        for (String w : Regex.split(opt, "\\s+")) {
          String x = w.toLowerCase(Locale.ROOT);
          if (x.equals("top") || x.equals("bottom")) {
            vertical = x;
          } else if (x.equals("left") || x.equals("right") || x.equals("center")) {
            horizontal = x;
          }
        }
        out.add(("legend " + vertical + " " + horizontal).strip());
        out.addAll(dv.body());
        out.add("end legend");
      }
      case "skinparam" -> {
        if (!dv.option().isEmpty() || dv.text().isEmpty()) {
          out.add(("skinparam " + dv.option()).strip() + " {");
          out.addAll(dv.body());
          out.add("}");
        } else {
          out.add("skinparam " + dv.text());
        }
      }
      case "hide", "show", "scale" -> out.add(kw + " " + dv.text());
      default -> {
        // style, theme, sprite, mainframe, skin, direction: not handled by the sequence engine yet
      }
    }
    return out;
  }
}
