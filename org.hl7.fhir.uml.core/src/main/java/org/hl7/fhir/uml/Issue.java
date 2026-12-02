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
package org.hl7.fhir.uml;

import java.util.Objects;

/**
 * One problem found while rendering: an error (the diagram it is in produces no image) or a warning (something was
 * accepted but not honoured).
 *
 * @param severity how serious it is
 * @param file     the diagram source the problem is in, or that includes the file it is in; empty if not known
 * @param line     1-based line in {@code file}, or 0 if not known
 * @param message  what is wrong, in a sentence an author can act on
 */
public record Issue(Severity severity, String file, int line, String message) {

  /** How serious an issue is. */
  public enum Severity {
    /** The diagram could not be rendered; no image is produced for it. */
    ERROR,
    /** Something was ignored or approximated; the image is still produced. */
    WARNING
  }

  public Issue {
    Objects.requireNonNull(severity, "severity");
    file = file == null ? "" : file;
    line = Math.max(line, 0);
    Objects.requireNonNull(message, "message");
  }

  /** An error at a line of a file. */
  public static Issue error(String file, int line, String message) {
    return new Issue(Severity.ERROR, file, line, message);
  }

  /** A warning at a line of a file. */
  public static Issue warning(String file, int line, String message) {
    return new Issue(Severity.WARNING, file, line, message);
  }

  /** True for {@link Severity#ERROR}. */
  public boolean isError() {
    return severity == Severity.ERROR;
  }

  @Override
  public String toString() {
    return severity + " " + (file.isEmpty() ? "" : file + (line > 0 ? ":" + line : "") + " ") + message;
  }
}
