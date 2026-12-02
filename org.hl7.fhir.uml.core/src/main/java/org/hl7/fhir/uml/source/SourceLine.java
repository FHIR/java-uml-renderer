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
package org.hl7.fhir.uml.source;

import java.util.Objects;

import org.hl7.fhir.uml.Issue;

/**
 * One line of diagram source together with where it came from: the file and the 1-based line in that file. After
 * includes are expanded, every line of the diagram is one of these, so an error found late (in a parser, say) can
 * still be reported against the author's file and line.
 *
 * @param text the line, without its line terminator
 * @param file the name of the file the line is in ({@code .iuml} include or the diagram source itself)
 * @param line 1-based line number in {@code file}
 */
public record SourceLine(String text, String file, int line) {

  public SourceLine {
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(file, "file");
  }

  /** The same origin with different text (for example after substitution). */
  public SourceLine withText(String newText) {
    return new SourceLine(newText, file, line);
  }

  /**
   * Builds an issue for this line as the publisher reports it: a line in the diagram's own file is reported at that
   * line; a line in an included file is reported against the diagram with line 0 and "(at line N of name)" appended,
   * because the author fixes it in another file.
   *
   * @param diagramFile the diagram source the issue belongs to
   */
  public Issue report(Issue.Severity severity, String diagramFile, String message) {
    if (file.equals(diagramFile)) {
      return new Issue(severity, diagramFile, line, message);
    }
    return new Issue(severity, diagramFile, 0, message + " (at line " + line + " of " + baseName(file) + ")");
  }

  static String baseName(String name) {
    String n = name.replace('\\', '/');
    int i = n.lastIndexOf('/');
    return i >= 0 ? n.substring(i + 1) : n;
  }
}
