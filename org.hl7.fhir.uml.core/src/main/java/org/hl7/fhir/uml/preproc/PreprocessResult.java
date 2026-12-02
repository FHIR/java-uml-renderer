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
package org.hl7.fhir.uml.preproc;

import java.util.List;
import java.util.Map;

import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * The outcome of preprocessing one block.
 *
 * @param block   the block that was processed
 * @param lines   the expanded lines, each with the file and line it came from; comments, includes, definitions and
 *                pragmas are gone. Not meaningful when {@link #hasErrors()}.
 * @param pragmas the {@code !pragma name value} settings in effect, by lower-case name (last one wins)
 * @param issues  errors and warnings, in the order found
 */
public record PreprocessResult(SourceBlock block, List<SourceLine> lines, Map<String, String> pragmas,
    List<Issue> issues) {

  public PreprocessResult {
    lines = List.copyOf(lines);
    pragmas = Map.copyOf(pragmas);
    issues = List.copyOf(issues);
  }

  /** True if any issue is an error; the block then produces no image. */
  public boolean hasErrors() {
    return issues.stream().anyMatch(Issue::isError);
  }
}
