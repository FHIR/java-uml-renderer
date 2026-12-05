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
package org.hl7.fhir.uml.graph.oldactivity;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.graph.GraphFrame;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Draws a parsed legacy activity diagram (WP-4.7): style, box sizes, layout, drawing, furniture and SVG, in the steps of the class
 * renderer (decision 0700; the state specifics are in decision 0911). Never throws; an unexpected failure becomes an
 * error issue.
 */
public final class OldActivityRenderer {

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

  private OldActivityRenderer() {
  }

  /** Renders with the JDK text measurer. */
  public static Result render(OldActivityDiagram d, PreprocessResult pre, Limits limits) {
    return render(d, pre, limits, new JdkTextMeasurer());
  }

  /** Renders a parsed legacy activity diagram of the preprocessed block {@code pre}; the layout budget counts from now. */
  public static Result render(OldActivityDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    return render(d, pre, limits, measurer, LayoutClock.after(limits == null ? null : limits.layoutBudget()));
  }

  /**
   * Renders a parsed legacy activity diagram of the preprocessed block {@code pre} within the block's absolute
   * {@code deadline} ({@link System#nanoTime()} scale, read through {@link LayoutClock}): past it the result is the
   * budget error at the block's first line and no image, as for class diagrams (decision 1416).
   */
  public static Result render(OldActivityDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer,
      long deadline) {
    List<Issue> issues = new ArrayList<>();
    String file = pre == null || pre.block() == null ? "" : pre.block().file();
    int line = pre == null || pre.block() == null ? 0 : pre.block().startLine();
    try {
      // no drawing work starts once the deadline has passed: it is read before the replay, before the scene, after
      // it, around the furniture and before anything is returned (decisions 1406, 1416)
      LayoutClock.check(deadline);
      GraphFrame frame = GraphFrame.of(d.directives(), Theme.Family.STATE);
      double wrap = frame.look().resolver().number("wrapwidth", org.hl7.fhir.uml.style.Selector.NONE).orElse(0);
      LayoutClock.check(deadline);
      OldActivityScene scene = org.hl7.fhir.uml.text.WrapContext.with(wrap,
          () -> new OldActivityScene(d, frame.look(), measurer, limits, deadline));
      Body body = org.hl7.fhir.uml.text.WrapContext.with(wrap, scene::build);
      LayoutClock.check(deadline);
      issues.addAll(scene.issues(file));
      return new Result(frame.finish("ACTIVITY", body, measurer, issues, file, limits, deadline), issues);
    } catch (LayoutClock.Expired e) {
      return budgetExceeded(file, line);
    } catch (RuntimeException | StackOverflowError e) {
      // a failure once the deadline has passed (a text measurer giving up, say) is the budget error
      if (LayoutClock.passed(deadline)) {
        return budgetExceeded(file, line);
      }
      issues.add(Issue.error(file, 0, "internal error while drawing the legacy activity diagram: " + e));
      return new Result("", issues);
    }
  }

  /** The budget error alone, at the block's first line: the drawing's warnings go with the drawing. */
  private static Result budgetExceeded(String file, int line) {
    return new Result("", List.of(Issue.error(file, line, "The layout time budget was exceeded")));
  }
}
