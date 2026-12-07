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
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.graph.DirectiveReplay;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.svg.SvgDocument;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Draws a parsed class diagram (WP-3.8): style, box sizes, the layout graph, the layout engine, the drawing, the
 * furniture and the SVG. Never throws; an unexpected failure becomes an error issue.
 */
public final class ClassRenderer {

  /** The outcome: the SVG (empty on error) and the issues found. */
  public record Result(String svg, List<Issue> issues) {
    public Result {
      issues = List.copyOf(issues);
    }

    /** True when an error issue prevented the image. */
    public boolean hasErrors() {
      return issues.stream().anyMatch(Issue::isError);
    }
  }

  private ClassRenderer() {
  }

  /** Renders with the JDK text measurer. */
  public static Result render(ClassDiagram d, PreprocessResult pre, Limits limits) {
    return render(d, pre, limits, new JdkTextMeasurer());
  }

  /** Renders a parsed class diagram of the preprocessed block {@code pre}; the layout budget counts from now. */
  public static Result render(ClassDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    return render(d, pre, limits, measurer, false, ClassScene.deadlineFrom(limits));
  }

  /**
   * Renders a parsed class diagram of the preprocessed block {@code pre} within the block's absolute {@code deadline}
   * ({@link System#nanoTime()} scale; decision 1400): past it the result is the budget error and no image.
   */
  public static Result render(ClassDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer,
      long deadline) {
    return render(d, pre, limits, measurer, false, deadline);
  }

  /**
   * Renders a diagram the object parser read, converted to the class model (decision 1010): object and map boxes
   * follow the object spec instead of the class one. The layout budget counts from now.
   */
  public static Result renderObjects(ClassDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    return render(d, pre, limits, measurer, true, ClassScene.deadlineFrom(limits));
  }

  /** {@link #renderObjects(ClassDiagram, PreprocessResult, Limits, TextMeasurer)} within an absolute deadline. */
  public static Result renderObjects(ClassDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer,
      long deadline) {
    return render(d, pre, limits, measurer, true, deadline);
  }

  private static Result render(ClassDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer,
      boolean objects, long deadline) {
    List<Issue> issues = new ArrayList<>();
    String file = pre == null || pre.block() == null ? "" : pre.block().file();
    int line = pre == null || pre.block() == null ? 0 : pre.block().startLine();
    try {
      // no drawing work starts once the deadline has passed: it is read before the replay, before the scene, before
      // the furniture (which measures the title) and before the SVG is written (decision 1406)
      if (ClassScene.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      SkinparamStore sp = new SkinparamStore();
      SkinparamReader reader = new SkinparamReader(sp);
      CommonCommandParser common = new CommonCommandParser();
      List<DirectiveReplay.Item> items = new ArrayList<>();
      for (Directive dv : d.directives()) {
        items.add(new DirectiveReplay.Item(dv.keyword(), dv.lines(), dv.source() == null ? 0 : dv.source().line()));
      }
      DirectiveReplay.Result replay = DirectiveReplay.replay(items, Theme.Family.CLASS, sp, reader, common);
      reader.finish();
      common.finish();
      List<String> styleLines = replay.styleLines();
      ClassStyleBlocks.apply(styleLines, sp);
      StyleResolver style = StyleResolver.withDefaults(null, sp);
      ClassLook look = new ClassLook(style);
      CommonCommands commands = common.build().withThemeScale(replay.theme());
      CommonSettings settings = CommonSettings.from(style);
      double wrap = style.number("wrapwidth", org.hl7.fhir.uml.style.Selector.NONE).orElse(0);
      if (ClassScene.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      // text is wrapped and written word by word under skinparam wrapWidth (defaults.md 10)
      ClassScene scene = org.hl7.fhir.uml.text.WrapContext.with(wrap,
          () -> new ClassScene(d, look, measurer, limits, objects, deadline));
      Body body = org.hl7.fhir.uml.text.WrapContext.with(wrap, scene::build);
      if (ClassScene.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      if (sp.get("handwritten").isPresent()) {
        body = withBanner(body, "Use a '!option handwritten "
            + sp.get("handwritten").get().strip() + "' line; skinparam handwritten is outdated syntax", measurer);
      }
      issues.addAll(scene.issues(file));
      FurnitureResult fr = FurnitureComposer.compose("CLASS", body, commands, settings, style, measurer,
          FurnitureMetrics.GRAPH);
      if (ClassScene.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      DisplayList list = withBackgroundRect(fr.list(), settings);
      SvgDocument doc = SvgWriter.write(list, fr.options(org.hl7.fhir.uml.svg.IdScope.prefix(0)));
      // nothing finished after the deadline is returned, an image or the size error (decisions 1394, 1400)
      if (ClassScene.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      if (limits != null && doc.text().length() > limits.maxOutputChars()) {
        issues.add(Issue.error(file, 0, "the drawing is too large (more than " + limits.maxOutputChars()
            + " characters)"));
        return new Result("", issues);
      }
      return new Result(doc.text(), issues);
    } catch (ClassScene.BudgetExceeded e) {
      return budgetExceeded(file, line);
    } catch (RuntimeException | StackOverflowError e) {
      // a failure once the deadline has passed (a text measurer giving up, say) is the budget error, as on the class
      // fallback, whose check after the drawing drops it (decision 1400)
      if (ClassScene.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      issues.add(Issue.error(file, 0, "internal error while drawing the class diagram: " + e));
      return new Result("", issues);
    }
  }

  /**
   * True when {@code deadline} ({@link System#nanoTime()} scale, read through {@link org.hl7.fhir.uml.layout.LayoutClock})
   * has passed.
   */
  public static boolean passed(long deadline) {
    return ClassScene.passed(deadline);
  }

  /** The budget error of the block {@code pre}, as a drawing past its deadline returns it (decision 1406). */
  public static Result budgetExceeded(PreprocessResult pre) {
    String file = pre == null || pre.block() == null ? "" : pre.block().file();
    int line = pre == null || pre.block() == null ? 0 : pre.block().startLine();
    return budgetExceeded(file, line);
  }

  /**
   * The budget error alone, at the block's first line as on the class fallback: the drawing's warnings go with the
   * drawing (decision 1394).
   */
  private static Result budgetExceeded(String file, int line) {
    return new Result("", List.of(Issue.budgetExceeded(file, line)));
  }

  /** Banner line height: one 10 px monospace line. */
  private static final double BANNER_LINE = 11.641;

  /**
   * The oracle's warning banner over the drawing: a pale yellow box at (3, 3) spanning the drawing, one monospace line
   * in it, and the drawing moved down by the box height plus 5 (corpus imaging-r4, the three class files with
   * {@code skinparam handwritten}: the box ends 16 short of the canvas).
   */
  public static Body withBanner(Body body, String text, TextMeasurer m) {
    return withBanner(body, List.of(text), m);
  }

  /**
   * The banner with several lines (a skinparam the oracle ignores, description diagrams: {@code ParticipantPadding}).
   * A line's leading spaces move its text right by the width of the spaces (corpus PDQm-Actor-Diagram).
   */
  public static Body withBanner(Body body, List<String> lines, TextMeasurer m) {
    org.hl7.fhir.uml.text.FontSpec mono = new org.hl7.fhir.uml.text.FontSpec("monospace", 10, false, false);
    double tw = 0;
    List<Element> texts = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      String stripped = line.stripLeading();
      double indent = m.width(line.substring(0, line.length() - stripped.length()), mono);
      double w = m.width(stripped, mono);
      tw = Math.max(tw, indent + w);
      // the oracle writes the banner's blanks as no-break spaces
      texts.add(new org.hl7.fhir.uml.draw.TextRun(10 + indent, 13.641 + i * BANNER_LINE,
          stripped.replace(' ', '\u00A0'), "monospace", 10,
          Paint.BLACK, false, false, org.hl7.fhir.uml.draw.Decoration.NONE, w));
    }
    double h = 5 + BANNER_LINE * lines.size();
    double w = Math.max(tw + 14, body.naturalWidth() - 15.669);
    List<Element> els = new ArrayList<>();
    els.add(Rect.rounded(3, 3, w, h, 2.5, 2.5, Paint.of("#FFC"), Stroke.of(Paint.of("#FD8"), 3)));
    els.addAll(texts);
    els.addAll(org.hl7.fhir.uml.draw.DisplayTransform.translate(body.elements(), 0, h + 5));
    double nw = Math.max(body.naturalWidth(), 3 + w);
    double nh = body.naturalHeight() + h + 5;
    return new Body(els, Math.ceil(nw), Math.ceil(nh), nw, nh);
  }

  /** A page colour other than the default white is also drawn as a rectangle over the whole canvas. */
  public static DisplayList withBackgroundRect(DisplayList l, CommonSettings settings) {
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
