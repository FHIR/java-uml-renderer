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

import org.hl7.fhir.uml.source.SourceLine;

/** Internal control flow of the parser: a statement that cannot be accepted. Never leaves the package. */
final class Fail extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** True when the statements belong to another diagram family rather than being wrong. */
  final transient boolean foreign;
  final transient boolean nestingLimitExceeded;
  /** The line to report; null means the statement being parsed. */
  final transient SourceLine at;

  Fail(String message, SourceLine at, boolean foreign) {
    this(message, at, foreign, false);
  }

  private Fail(String message, SourceLine at, boolean foreign, boolean nestingLimitExceeded) {
    super(message, null, false, false);
    this.at = at;
    this.foreign = foreign;
    this.nestingLimitExceeded = nestingLimitExceeded;
  }

  static Fail syntax() {
    return new Fail("Syntax Error?", null, false);
  }

  static Fail of(String message) {
    return new Fail(message, null, false);
  }

  static Fail foreign() {
    return new Fail("not a sequence diagram", null, true);
  }

  static Fail nestingLimit(int limit) {
    return new Fail("The diagram is nested too deeply (more than " + limit + " levels)", null, false, true);
  }
}
