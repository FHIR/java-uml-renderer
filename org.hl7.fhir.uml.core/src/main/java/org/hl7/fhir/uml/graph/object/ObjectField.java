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

import org.hl7.fhir.uml.graph.clazz.Member.Visibility;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * One row of an object body (or of the body of a class made by a reference). The oracle makes no field and method
 * distinction in an object.
 *
 * @param kind       text row, separator line or blank row
 * @param text       what is drawn: the visibility marker removed (unless a single character is left)
 * @param raw        the line as written
 * @param visibility the marker that was removed
 * @param separator  for {@link Kind#SEPARATOR} the line character: {@code -}, {@code .}, {@code =} or {@code _}
 * @param name       the text before the first {@code =}, or empty when there is none
 * @param value      the text after the first {@code =}, or empty
 * @param hasValue   the text has the form {@code name = value}
 * @param source     where it was written
 */
public record ObjectField(Kind kind, String text, String raw, Visibility visibility, char separator, String name,
    String value, boolean hasValue, SourceLine source) {

  /** Row kinds. */
  public enum Kind {
    TEXT, SEPARATOR, BLANK
  }
}
