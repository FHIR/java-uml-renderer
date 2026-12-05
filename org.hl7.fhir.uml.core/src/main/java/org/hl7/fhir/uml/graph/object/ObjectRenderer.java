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
package org.hl7.fhir.uml.graph.object;

import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.graph.clazz.ClassRenderer;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Draws a parsed object diagram (WP-3.9, decision 1010) with the class pipeline: the diagram is converted to the class
 * model ({@link ObjectAdapter}) and drawn with object and map boxes. Never throws; an unexpected failure becomes an
 * error issue.
 */
public final class ObjectRenderer {

  private ObjectRenderer() {
  }

  /** Renders with the JDK text measurer. */
  public static ClassRenderer.Result render(ObjectDiagram d, PreprocessResult pre, Limits limits) {
    return render(d, pre, limits, new JdkTextMeasurer());
  }

  /** Renders a parsed object diagram of the preprocessed block {@code pre}. */
  public static ClassRenderer.Result render(ObjectDiagram d, PreprocessResult pre, Limits limits,
      TextMeasurer measurer) {
    return ClassRenderer.renderObjects(ObjectAdapter.toClassModel(d), pre, limits, measurer);
  }

  /**
   * Renders a parsed object diagram within the block's absolute {@code deadline} ({@link System#nanoTime()} scale;
   * decision 1400): past it the result is the budget error and no image.
   */
  public static ClassRenderer.Result render(ObjectDiagram d, PreprocessResult pre, Limits limits,
      TextMeasurer measurer, long deadline) {
    // no conversion or drawing once the deadline has passed (decision 1406)
    if (ClassRenderer.passed(deadline)) {
      return ClassRenderer.budgetExceeded(pre);
    }
    return ClassRenderer.renderObjects(ObjectAdapter.toClassModel(d), pre, limits, measurer, deadline);
  }
}
