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
package org.hl7.fhir.uml.graph;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * Stops a parse at a line: the statement cannot be accepted. Carries no stack trace; the parser that catches it turns
 * it into one {@link org.hl7.fhir.uml.Issue} (decision D8).
 */
public final class GraphFail extends RuntimeException {
  private static final long serialVersionUID = 1L;
  private final transient SourceLine at;

  public GraphFail(String message, SourceLine at) {
    super(message, null, false, false);
    this.at = at;
  }

  /** The line the problem is on, or null when the parser's current line should be used. */
  public SourceLine at() {
    return at;
  }

  /** The oracle's usual message for a line that is not a statement. */
  public static GraphFail syntax(SourceLine at) {
    return new GraphFail("Syntax Error?", at);
  }
}
