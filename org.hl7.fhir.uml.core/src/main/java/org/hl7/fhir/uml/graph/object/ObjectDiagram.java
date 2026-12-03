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

import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.graph.Directive;
import org.hl7.fhir.uml.graph.clazz.Group;
import org.hl7.fhir.uml.graph.clazz.HideShow;
import org.hl7.fhir.uml.graph.clazz.Note;

/**
 * A parsed object diagram. Immutable.
 *
 * @param nodes       every node in order of first appearance (declared, or made by a reference)
 * @param groups      every package in order of first appearance
 * @param relations   links in source order, including those written inside map bodies
 * @param notes       notes in source order
 * @param visibility  hide and show statements in source order
 * @param together    the node ids of each {@code together { }} block
 * @param directives  shared statements (title, skinparam, style, scale ...) in source order, raw
 * @param leftToRight {@code left to right direction}
 * @param separator   the namespace separator, empty for {@code none}
 * @param pragmas     pragmas from the preprocessor
 */
public record ObjectDiagram(List<ObjectNode> nodes, List<Group> groups, List<ObjectRelation> relations,
    List<Note> notes, List<HideShow> visibility, List<List<String>> together, List<Directive> directives,
    boolean leftToRight, String separator, Map<String, String> pragmas) {

  public ObjectDiagram {
    nodes = List.copyOf(nodes);
    groups = List.copyOf(groups);
    relations = List.copyOf(relations);
    notes = List.copyOf(notes);
    visibility = List.copyOf(visibility);
    together = together.stream().map(List::copyOf).toList();
    directives = List.copyOf(directives);
    pragmas = Map.copyOf(pragmas);
  }
}
