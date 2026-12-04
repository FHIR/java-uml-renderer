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
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.graph.GraphFrame;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Draws a parsed state diagram (WP-4.6): style, box sizes, layout, drawing, furniture and SVG, in the steps of the class
 * renderer (decision 0700; the state specifics are in decision 0910). Never throws; an unexpected failure becomes an
 * error issue.
 */
public final class StateRenderer {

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

  private StateRenderer() {
  }

  /** Renders with the JDK text measurer. */
  public static Result render(StateDiagram d, PreprocessResult pre, Limits limits) {
    return render(d, pre, limits, new JdkTextMeasurer());
  }

  /** Renders a parsed state diagram of the preprocessed block {@code pre}. */
  public static Result render(StateDiagram d, PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    List<Issue> issues = new ArrayList<>();
    String file = pre == null || pre.block() == null ? "" : pre.block().file();
    try {
      GraphFrame frame = GraphFrame.of(d.directives(), Theme.Family.STATE);
      double wrap = frame.look().resolver().number("wrapwidth", org.hl7.fhir.uml.style.Selector.NONE).orElse(0);
      StateScene scene = org.hl7.fhir.uml.text.WrapContext.with(wrap,
          () -> new StateScene(d, frame.look(), measurer, limits));
      Body body = org.hl7.fhir.uml.text.WrapContext.with(wrap, scene::build);
      issues.addAll(scene.issues(file));
      return new Result(frame.finish("STATE", body, measurer, issues, file, limits), issues);
    } catch (RuntimeException | StackOverflowError e) {
      issues.add(Issue.error(file, 0, "internal error while drawing the state diagram: " + e));
      return new Result("", issues);
    }
  }
}
