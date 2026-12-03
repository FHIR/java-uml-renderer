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

import org.hl7.fhir.uml.source.SourceLine;

/**
 * One row of a class body: a field, a method, a compartment separator or a blank row.
 *
 * @param kind       what the row is
 * @param text       the displayed text without visibility marker and modifiers (a single-character member keeps its
 *                   marker); for a separator the title, possibly empty; raw otherwise (Creole not interpreted)
 * @param raw        the line as written, trimmed
 * @param visibility the marker that was removed from {@code text}
 * @param isStatic   {@code {static}} or {@code {classifier}}
 * @param isAbstract {@code {abstract}}
 * @param separator  for {@link Kind#SEPARATOR} the line character: {@code -}, {@code .}, {@code =} or {@code _}
 * @param source     where it was written
 */
public record Member(Kind kind, String text, String raw, Visibility visibility, boolean isStatic, boolean isAbstract,
    char separator, SourceLine source) {

  /** Row kinds. */
  public enum Kind {
    FIELD, METHOD, SEPARATOR, BLANK
  }

  /** Visibility markers. */
  public enum Visibility {
    NONE, PUBLIC, PRIVATE, PROTECTED, PACKAGE
  }
}
