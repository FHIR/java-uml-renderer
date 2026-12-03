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

import org.hl7.fhir.uml.graph.clazz.Relation;

/**
 * A link between two nodes, possibly starting or ending at a row ({@code m::key --> t}, {@code key *-> t} inside a
 * map). The row is an anchor only: where the oracle draws the end is the drawing stage's business.
 *
 * @param relation the link as for classes; {@code left} and {@code right} are node ids with the row part removed
 * @param leftRow  the row named after {@code ::} on the left operand, or empty
 * @param rightRow the row named after {@code ::} on the right operand, or empty
 * @param inBody   written inside a map body ({@code key *-> target}); the left operand is the map and the row its key
 */
public record ObjectRelation(Relation relation, String leftRow, String rightRow, boolean inBody) {

  public ObjectRelation {
    leftRow = leftRow == null ? "" : leftRow;
    rightRow = rightRow == null ? "" : rightRow;
  }
}
