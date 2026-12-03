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
package org.hl7.fhir.uml.graph.description;

import java.util.List;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A statement shared with other families, kept as written (title, header, footer, caption, legend, skinparam, style,
 * scale, hide, show, remove, sprite, theme, mainframe, url) so the style and common-command stages can read it.
 *
 * @param keyword the lower-case keyword: {@code title}, {@code skinparam}, {@code style}, {@code hide}, ...
 * @param lines   every line of the statement, raw (a block has all its lines)
 * @param source  the first line
 */
public record Directive(String keyword, List<String> lines, SourceLine source) {

  public Directive {
    lines = List.copyOf(lines);
  }
}
