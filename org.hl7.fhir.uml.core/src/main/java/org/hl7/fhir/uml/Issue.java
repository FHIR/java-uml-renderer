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
 * @param code     what kind of problem it is, for a caller that acts on some kinds (decision 1440); the message is
 *     for people and its wording may change, the code is stable
 */
public record Issue(Severity severity, String file, int line, String message, Code code) {

  /** How serious an issue is. */
  public enum Severity {
    /** The diagram could not be rendered; no image is produced for it. */
    ERROR,
    /** Something was ignored or approximated; the image is still produced. */
    WARNING
  }

  /**
   * The kind of an issue, for a caller such as the IG publisher that reports some kinds as QA errors (decision 1440).
   * New codes may be added; a caller should treat an unknown one as {@link #GENERAL}.
   */
  public enum Code {
    /** Any problem without a more specific code: diagram syntax, an unsupported feature, a limit. */
    GENERAL,
    /**
     * A block used its share of the layout time budget ({@link Limits#layoutBudget()}) or, for macros, the
     * preprocessor's.
     */
    TIME_BUDGET_EXCEEDED,
    /** The caller's total time budget ({@link RenderBudget}) ran out; this and later blocks were not drawn. */
    TOTAL_TIME_BUDGET_EXCEEDED,
    /**
     * An image was generated more than once: a later block of the same source has the same image name (compared
     * ignoring case and Unicode normalisation), and its image replaces the earlier one.
     */
    IMAGE_NAME_REUSED,
    /**
     * An image name held a character that is not allowed in a file name on every platform, which was replaced with
     * {@code _}, or was a Windows device name such as {@code CON}, which got a {@code _} after it; the warning gives the
     * name as declared and as written.
     */
    IMAGE_NAME_CHANGED,
    /** An image name is too long for a file name on every platform; the block produces no image. */
    IMAGE_NAME_TOO_LONG,
    /** An unexpected failure inside the renderer; the block, or the whole source, produces no image. */
    INTERNAL_ERROR
  }

  public Issue {
    Objects.requireNonNull(severity, "severity");
    file = file == null ? "" : file;
    line = Math.max(line, 0);
    Objects.requireNonNull(message, "message");
    code = code == null ? Code.GENERAL : code;
  }

  /** An issue with the code {@link Code#GENERAL}. */
  public Issue(Severity severity, String file, int line, String message) {
    this(severity, file, line, message, Code.GENERAL);
  }

  /** An error at a line of a file. */
  public static Issue error(String file, int line, String message) {
    return new Issue(Severity.ERROR, file, line, message);
  }

  /** An error with a code at a line of a file. */
  public static Issue error(Code code, String file, int line, String message) {
    return new Issue(Severity.ERROR, file, line, message, code);
  }

  /** A warning at a line of a file. */
  public static Issue warning(String file, int line, String message) {
    return new Issue(Severity.WARNING, file, line, message);
  }

  /** A warning with a code at a line of a file. */
  public static Issue warning(Code code, String file, int line, String message) {
    return new Issue(Severity.WARNING, file, line, message, code);
  }

  /** The block's layout time budget error, "The layout time budget was exceeded" ({@link Code#TIME_BUDGET_EXCEEDED}). */
  public static Issue budgetExceeded(String file, int line) {
    return error(Code.TIME_BUDGET_EXCEEDED, file, line, BUDGET_EXCEEDED);
  }

  /** The message of {@link #budgetExceeded}. */
  static final String BUDGET_EXCEEDED = "The layout time budget was exceeded";

  /** The same issue with another severity, message and code; file and line are kept. */
  Issue with(Severity newSeverity, String newMessage, Code newCode) {
    return new Issue(newSeverity, file, line, newMessage, newCode);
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
