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
import java.util.Map;

/**
 * A parsed component, deployment or use case diagram (the oracle's "DESCRIPTION" type). Immutable.
 *
 * @param elements    every element and container, in declaration order (a link-created element at first mention)
 * @param links       the links in source order
 * @param notes       the notes in source order
 * @param directives  the shared statements in source order
 * @param together    the {@code together { }} groups, each the ids of its members
 * @param leftToRight {@code left to right direction}
 * @param pragmas     the preprocessor's pragmas
 * @param archimate   the diagram uses the {@code archimate} keyword
 * @param classEngine the oracle draws this diagram with its class engine: no element is a plain leaf (every element
 *                    is a container or has a {@code [ ... ]} body), decision 0800
 */
public record DescriptionDiagram(List<Element> elements, List<Link> links, List<Note> notes,
    List<Directive> directives, List<List<String>> together, boolean leftToRight, Map<String, String> pragmas,
    boolean archimate, boolean classEngine) {

  public DescriptionDiagram {
    elements = List.copyOf(elements);
    links = List.copyOf(links);
    notes = List.copyOf(notes);
    directives = List.copyOf(directives);
    together = together.stream().map(List::copyOf).toList();
    pragmas = Map.copyOf(pragmas);
  }

  /** The element with this id, or null. */
  public Element element(String id) {
    for (Element e : elements) {
      if (e.id().equals(id)) {
        return e;
      }
    }
    return null;
  }

  /** The direct children of a container ({@code ""} is the root), in declaration order. */
  public List<Element> children(String parentId) {
    return elements.stream().filter(e -> e.parent().equals(parentId)).toList();
  }
}
