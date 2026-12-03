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
package org.hl7.fhir.uml.graph.state;

import org.hl7.fhir.uml.graph.ArrowSpec;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * A transition. {@code from} and {@code to} are in flow order: for {@code B <-- A} the source is {@code A}.
 *
 * @param from   the id of the source state
 * @param to     the id of the target state
 * @param arrow  the arrow as written (style, colour, hint, length); {@code arrow.reversed()} tells the written order
 * @param label  the text after {@code :}, raw (Creole, {@code \n}), else empty
 * @param colour a colour written after the target ({@code #red}), else empty
 * @param parent the id of the composite the statement was written in, or empty
 * @param source the line
 */
public record Transition(String from, String to, ArrowSpec arrow, String label, String colour, String parent,
    SourceLine source) {
}
