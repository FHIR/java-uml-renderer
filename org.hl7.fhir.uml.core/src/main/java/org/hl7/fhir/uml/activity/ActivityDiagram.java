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
package org.hl7.fhir.uml.activity;

import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * A parsed new-syntax activity diagram.
 *
 * @param body       the top-level flow
 * @param directives raw lines of statements shared with other families (title, skinparam, legend, scale ...), in
 *                   order, with block bodies included; replayed into the style and common-command readers
 * @param styleLines the raw lines of {@code <style>} blocks (without the tags)
 * @param banner     warnings the oracle draws as a banner at the top (deprecated syntax)
 * @param pragmas    the diagram's pragmas
 */
public record ActivityDiagram(List<Node> body, List<SourceLine> directives, List<String> styleLines,
    List<String> banner, Map<String, String> pragmas, List<LegacyActivity.Link> legacy, boolean plainTheme) {

  public ActivityDiagram {
    body = List.copyOf(body);
    directives = List.copyOf(directives);
    styleLines = List.copyOf(styleLines);
    banner = List.copyOf(banner);
    pragmas = Map.copyOf(pragmas);
    legacy = List.copyOf(legacy);
  }
}
