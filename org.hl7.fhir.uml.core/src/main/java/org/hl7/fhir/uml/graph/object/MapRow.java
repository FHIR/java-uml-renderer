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

import org.hl7.fhir.uml.source.SourceLine;

/**
 * One row of a map: {@code key => value}, or {@code key *-> target}, whose target replaces the value cell and an edge
 * starts at the row.
 *
 * @param key         the key as written, trimmed (may be empty)
 * @param value       the value as written, trimmed (may be empty; empty for an anchored row)
 * @param target      the id of the node an anchored row points to, or empty
 * @param arrowLength the number of dashes of the {@code *->} arrow of an anchored row, else 0
 * @param source      where it was written
 */
public record MapRow(String key, String value, String target, int arrowLength, SourceLine source) {

  /** True for {@code key *-> target}. */
  public boolean anchored() {
    return !target.isEmpty();
  }
}
