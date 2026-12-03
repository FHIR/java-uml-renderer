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
import java.util.Objects;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * One element of a description diagram: a shape, or a container (cluster) when {@link #container()}.
 *
 * <p>
 * Text is raw: {@code display} may hold Creole and {@code \n}; nothing is interpreted here.
 *
 * @param id          the qualified identity, {@code Outer.Inner.leaf}; the alias when one was given, else the name
 * @param display     the label as written, quotes removed
 * @param kind        what it is
 * @param kindWord    the keyword as written, lower case ({@code "portin"}, {@code "usecase"}); empty for shorthands
 * @param shorthand   how it was written when no keyword was used
 * @param business    the business variant ({@code actor/}, {@code usecase/}, {@code :x:/})
 * @param stereotypes the names between {@code <<} and {@code >>}, in order, as written
 * @param colour      the colour spec as written after {@code #}, without the {@code #}; empty if none
 * @param url         the text of a {@code [[...]]} link, without the brackets; empty if none
 * @param body        the lines of a {@code [ ... ]} body, as written; empty if none
 * @param bracketBody written with a {@code [ ... ]} body (even an empty one)
 * @param parent      the id of the container this element is in; empty at the root
 * @param container   declared with a {@code { }} body (an empty body still counts)
 * @param implicit    created by being named in a link, not declared
 * @param source      where it was declared (or first named)
 */
public record Element(String id, String display, ElementKind kind, String kindWord, Shorthand shorthand,
    boolean business, List<String> stereotypes, String colour, String url, List<String> body, boolean bracketBody,
    String parent, boolean container, boolean implicit, SourceLine source) {

  public Element {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    stereotypes = List.copyOf(stereotypes);
    body = List.copyOf(body);
  }
}
