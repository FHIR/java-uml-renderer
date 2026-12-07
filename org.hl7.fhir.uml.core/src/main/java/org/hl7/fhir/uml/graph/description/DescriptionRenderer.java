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
package org.hl7.fhir.uml.graph.description;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.graph.DirectiveReplay;
import org.hl7.fhir.uml.graph.clazz.ClassLook;
import org.hl7.fhir.uml.graph.clazz.ClassRenderer;
import org.hl7.fhir.uml.graph.clazz.ClassStyleBlocks;
import org.hl7.fhir.uml.layout.LayoutClock;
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
 * Draws a parsed description diagram (component, deployment, use case; decision 0810): style, shape and cluster
 * sizes, the layout graph, the layout engine, the drawing, the furniture and the SVG. Follows
 * {@link ClassRenderer}; never throws, an unexpected failure becomes an error issue.
 */
public final class DescriptionRenderer {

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

  private DescriptionRenderer() {
  }

  /** Renders with the JDK text measurer. */
  public static Result render(DescriptionDiagram d, PreprocessResult pre, Limits limits) {
    return render(d, pre, limits, new JdkTextMeasurer());
  }

  /** Renders a parsed description diagram of the preprocessed block {@code pre}; the layout budget counts from now. */
  public static Result render(DescriptionDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    return render(d, pre, limits, measurer, LayoutClock.after(limits == null ? null : limits.layoutBudget()));
  }

  /**
   * Renders a parsed description diagram of the preprocessed block {@code pre} within the block's absolute
   * {@code deadline} ({@link System#nanoTime()} scale, read through {@link LayoutClock}): past it the result is the
   * budget error at the block's first line and no image, as for class diagrams (decision 1416).
   */
  public static Result render(DescriptionDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer,
      long deadline) {
    List<Issue> issues = new ArrayList<>();
    String file = pre == null || pre.block() == null ? "" : pre.block().file();
    int line = pre == null || pre.block() == null ? 0 : pre.block().startLine();
    try {
      // no drawing work starts once the deadline has passed: it is read before the replay, before the scene, after
      // it, before the furniture and before anything is returned (decisions 1406, 1416)
      LayoutClock.check(deadline);
      SkinparamStore sp = new SkinparamStore();
      SkinparamReader reader = new SkinparamReader(sp);
      CommonCommandParser common = new CommonCommandParser();
      List<DirectiveReplay.Item> items = new ArrayList<>();
      for (Directive dv : d.directives()) {
        items.add(new DirectiveReplay.Item(dv.keyword(), dv.lines(), dv.source() == null ? 0 : dv.source().line()));
      }
      DirectiveReplay.Result replay = DirectiveReplay.replay(items, Theme.Family.DESCRIPTION, sp, reader, common);
      reader.finish();
      common.finish();
      ClassStyleBlocks.apply(replay.styleLines(), sp, DescriptionRenderer::stylePrefix, false);
      StyleResolver style = StyleResolver.withDefaults(null, sp);
      DescriptionLook look = new DescriptionLook(new ClassLook(style));
      CommonCommands commands = common.build().withThemeScale(replay.theme());
      CommonSettings settings = CommonSettings.from(style);
      double wrap = style.number("wrapwidth", org.hl7.fhir.uml.style.Selector.NONE).orElse(0);
      // text is wrapped and written word by word under skinparam wrapWidth (defaults.md 10)
      LayoutClock.check(deadline);
      DescriptionScene scene = org.hl7.fhir.uml.text.WrapContext.with(wrap,
          () -> new DescriptionScene(d, look, measurer, limits, deadline));
      Body body = org.hl7.fhir.uml.text.WrapContext.with(wrap, scene::build);
      LayoutClock.check(deadline);
      if (sp.get("handwritten").isPresent()) {
        body = ClassRenderer.withBanner(body, "Use a '!option handwritten "
            + sp.get("handwritten").get().strip() + "' line; skinparam handwritten is outdated syntax", measurer);
      }
      if (sp.get("participantpadding").isPresent()) {
        body = ClassRenderer.withBanner(body, List.of("Pad participants with a style (ParticipantPadding is ignored):",
            "<style>", "participant {", "  Padding " + sp.get("participantpadding").get(), "}", "</style>"), measurer);
      }
      issues.addAll(scene.issues(file));
      LayoutClock.check(deadline);
      FurnitureResult fr = FurnitureComposer.compose(d.classEngine() ? "CLASS" : "DESCRIPTION", body, commands, settings, style, measurer,
          FurnitureMetrics.GRAPH);
      LayoutClock.check(deadline);
      DisplayList list = ClassRenderer.withBackgroundRect(fr.list(), settings);
      SvgDocument doc = SvgWriter.write(list, fr.options(org.hl7.fhir.uml.svg.IdScope.prefix(0)));
      // nothing finished after the deadline is returned, an image or the size error
      LayoutClock.check(deadline);
      if (limits != null && doc.text().length() > limits.maxOutputChars()) {
        issues.add(Issue.error(file, 0, "the drawing is too large (more than " + limits.maxOutputChars()
            + " characters)"));
        return new Result("", issues);
      }
      return new Result(doc.text(), issues);
    } catch (LayoutClock.Expired e) {
      return budgetExceeded(file, line);
    } catch (RuntimeException | StackOverflowError e) {
      // a failure once the deadline has passed (a text measurer giving up, say) is the budget error
      if (LayoutClock.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      issues.add(Issue.error(file, 0, "internal error while drawing the description diagram: " + e));
      return new Result("", issues);
    }
  }

  /** The budget error alone, at the block's first line: the drawing's warnings go with the drawing. */
  private static Result budgetExceeded(String file, int line) {
    return new Result("", List.of(Issue.budgetExceeded(file, line)));
  }

  /** The skinparam prefix a {@code <style>} selector element stands for. */
  private static String stylePrefix(String element) {
    if (element == null) {
      return null;
    }
    if (element.isEmpty()) {
      return "agent";
    }
    String e = element.toLowerCase(Locale.ROOT);
    return switch (e) {
      case "root", "element", "document" -> "default";
      case "note", "arrow" -> e;
      case "componentdiagram", "deploymentdiagram", "usecasediagram" -> null;
      case "agent", "rectangle", "component", "node", "cloud", "folder", "frame", "database", "card", "storage",
          "artifact", "file", "collections", "queue", "stack", "actor", "usecase", "interface", "circle", "package",
          "person", "hexagon", "label", "boundary", "control", "entity", "action", "process" -> e;
      default -> null;
    };
  }
}
