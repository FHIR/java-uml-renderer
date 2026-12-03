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
import java.util.Map;

/**
 * A parsed class diagram. Immutable.
 *
 * @param entities    every entity in order of first appearance (declared or implied by a reference)
 * @param groups      every package in order of first appearance
 * @param relations   links in source order (including those made by {@code extends} and {@code implements})
 * @param notes       notes in source order
 * @param associations association classes ({@code (A, B) .. C}) in source order
 * @param visibility  hide, show and remove statements in source order
 * @param together    the entity ids of each {@code together { }} block
 * @param directives  shared statements in source order
 * @param leftToRight {@code left to right direction}
 * @param separator   the namespace separator, empty for {@code none}
 * @param pragmas     pragmas from the preprocessor
 * @param classSyntax true when a class declaration, a member by colon or a class-only arrow was seen, as opposed to
 *                    a diagram of nothing but plain arrows between names
 */
public record ClassDiagram(List<Entity> entities, List<Group> groups, List<Relation> relations, List<Note> notes,
    List<Association> associations, List<HideShow> visibility, List<List<String>> together, List<Directive> directives, boolean leftToRight,
    String separator, Map<String, String> pragmas, boolean classSyntax) {

  public ClassDiagram {
    entities = List.copyOf(entities);
    groups = List.copyOf(groups);
    relations = List.copyOf(relations);
    notes = List.copyOf(notes);
    associations = List.copyOf(associations);
    visibility = List.copyOf(visibility);
    together = together.stream().map(List::copyOf).toList();
    directives = List.copyOf(directives);
    pragmas = Map.copyOf(pragmas);
  }
}
