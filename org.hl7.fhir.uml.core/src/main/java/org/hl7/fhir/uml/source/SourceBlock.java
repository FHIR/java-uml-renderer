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

import java.util.List;
import java.util.Objects;

/**
 * One {@code @startxxx ... @endxxx} block of a source file.
 *
 * @param kind        the keyword after {@code @start}, lower case: {@code uml}, {@code mindmap}, {@code json}, ...
 * @param declaredName the name written after the keyword with surrounding quotes removed, or {@code null} if none
 * @param file        the source file's name
 * @param startLine   1-based line of the {@code @start} line
 * @param endLine     1-based line of the {@code @end} line
 * @param lines       the lines strictly between the two marker lines, each with its origin
 */
public record SourceBlock(String kind, String declaredName, String file, int startLine, int endLine,
    List<SourceLine> lines) {

  public SourceBlock {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(file, "file");
    lines = List.copyOf(lines);
  }
}
