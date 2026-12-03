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
 * A {@code hide}, {@code show} or {@code remove} statement, in source order (the last statement that covers a target
 * wins).
 *
 * @param action  the statement keyword
 * @param scope   what it applies to: a {@code <<stereotype>>} (with the brackets), a kind word, an entity id or alias,
 *                or empty for everything
 * @param feature the thing hidden: {@code circle}, {@code stereotype}, {@code members}, {@code fields},
 *                {@code methods}, {@code unlinked} ... lower case; empty when the entity itself is meant
 * @param empty   {@code hide empty members}: only compartments with nothing in them
 * @param raw     the words after the keyword
 * @param source  where it was written
 */
public record HideShow(Action action, String scope, String feature, boolean empty, String raw, SourceLine source) {

  /** The statement keyword. */
  public enum Action {
    HIDE, SHOW, REMOVE
  }
}
