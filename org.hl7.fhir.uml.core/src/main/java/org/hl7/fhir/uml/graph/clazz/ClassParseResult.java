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

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.hl7.fhir.uml.Issue;

/**
 * The outcome of parsing one block as a class diagram.
 *
 * @param outcome whether it is a class diagram, another kind, or an error
 * @param diagram present only for {@link Outcome#CLASS}
 * @param issues  errors (then no diagram) and warnings
 * @param limitExceeded an {@link Outcome#ERROR} because the diagram passed one of the size limits (elements, nesting,
 *                      the length of its names), which no other family's reading of the block hides (decision 1406)
 */
public record ClassParseResult(Outcome outcome, Optional<ClassDiagram> diagram, List<Issue> issues,
    boolean limitExceeded) {

  /** What the parser decided. */
  public enum Outcome {
    /** A class diagram; the model is present. */
    CLASS,
    /** The statements belong to another family (description, state, object...); not an error here. */
    NOT_CLASS,
    /** A class diagram with an error; no model. */
    ERROR
  }

  public ClassParseResult {
    Objects.requireNonNull(outcome, "outcome");
    issues = List.copyOf(issues);
  }

  /** A result that is not a limit failure. */
  public ClassParseResult(Outcome outcome, Optional<ClassDiagram> diagram, List<Issue> issues) {
    this(outcome, diagram, issues, false);
  }

  /** True for {@link Outcome#ERROR}. */
  public boolean isError() {
    return outcome == Outcome.ERROR;
  }
}
