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

import java.util.List;
import java.util.Objects;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A statement shared with other diagram families, kept raw for the common-command and style stages. (The
 * {@code org.hl7.fhir.uml.model} package of WP-1.6 does not exist yet; when it does, these become its types.)
 *
 * @param keyword lower-case keyword: {@code title}, {@code header}, {@code footer}, {@code caption}, {@code legend},
 *                {@code skinparam}, {@code hide}, {@code show}, {@code scale}, {@code mainframe}, {@code skin},
 *                {@code style} (a {@code <style>} block) or {@code theme}
 * @param option  words between the keyword and the text that select a variant: the alignment of header, footer and
 *                legend ({@code left}, {@code center}, {@code right}, {@code top}, {@code bottom}), or the parameter name
 *                of a block {@code skinparam}; empty otherwise
 * @param text    the rest of the first line (single line form), raw
 * @param body    the lines of a block form between the opening and closing line, raw; empty for single line forms
 * @param source  the first line
 */
public record Directive(String keyword, String option, String text, List<String> body, SourceLine source) {

  public Directive {
    Objects.requireNonNull(keyword, "keyword");
    option = option == null ? "" : option;
    text = text == null ? "" : text;
    body = List.copyOf(body);
  }
}
