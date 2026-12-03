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
package org.hl7.fhir.uml.graph;

import java.util.List;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * A position in the preprocessed lines of a block, shared by the graph-family parsers so that the helpers that read
 * multi-line statements (notes, legends, skinparam blocks) can consume the lines that follow the first one.
 */
public final class LineCursor {

  private final List<SourceLine> lines;
  private int next;
  private SourceLine current;

  public LineCursor(List<SourceLine> lines) {
    this.lines = lines == null ? List.of() : lines;
  }

  /** True when another line can be read. */
  public boolean hasNext() {
    return next < lines.size();
  }

  /** Reads the next line and makes it the current one. Call only when {@link #hasNext()}. */
  public SourceLine take() {
    current = lines.get(next++);
    return current;
  }

  /** The line read last, or null before the first. */
  public SourceLine current() {
    return current;
  }

  /** The line after the current one without reading it, or null at the end. */
  public SourceLine peek() {
    return next < lines.size() ? lines.get(next) : null;
  }
}
