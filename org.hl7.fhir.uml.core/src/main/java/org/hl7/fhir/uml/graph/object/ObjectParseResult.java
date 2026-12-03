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

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.hl7.fhir.uml.Issue;

/**
 * The outcome of parsing one block as an object diagram.
 *
 * @param outcome whether it is an object diagram, another kind, or an error
 * @param diagram present only for {@link Outcome#OBJECT}
 * @param issues  the error (then no diagram), or warnings
 */
public record ObjectParseResult(Outcome outcome, Optional<ObjectDiagram> diagram, List<Issue> issues) {

  /** What the parser decided. */
  public enum Outcome {
    /** An object diagram; the model is present. */
    OBJECT,
    /** No object or map, or a class-family element: the block belongs to another family; not an error here. */
    NOT_OBJECT,
    /** An object diagram with an error; no model. */
    ERROR
  }

  public ObjectParseResult {
    Objects.requireNonNull(outcome, "outcome");
    issues = List.copyOf(issues);
  }

  /** True for {@link Outcome#ERROR}. */
  public boolean isError() {
    return outcome == Outcome.ERROR;
  }
}
