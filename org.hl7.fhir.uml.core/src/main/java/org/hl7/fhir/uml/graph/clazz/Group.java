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

import java.util.List;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A package, namespace or other container. Containers made by dotted names ({@code class a.b.C}) are groups too.
 *
 * @param id          the qualified id used as prefix of the ids of what it holds
 * @param display     the displayed title as written (quotes removed)
 * @param kind        the keyword
 * @param parent      the id of the enclosing group, or empty
 * @param stereotypes stereotypes written after the name ({@code <<Frame>>} selects the drawing style)
 * @param colour      colour specification as written, or empty
 * @param link        the {@code [[...]]}, or null
 * @param hasBody     false for {@code package P} written without braces (it is an ordinary node then)
 * @param implicit    true when created by a dotted name rather than declared
 * @param source      where it was written
 */
public record Group(String id, String display, GroupKind kind, String parent, List<Stereotype> stereotypes,
    String colour, Link link, boolean hasBody, boolean implicit, SourceLine source) {

  public Group {
    stereotypes = List.copyOf(stereotypes);
    parent = parent == null ? "" : parent;
    colour = colour == null ? "" : colour;
  }
}
