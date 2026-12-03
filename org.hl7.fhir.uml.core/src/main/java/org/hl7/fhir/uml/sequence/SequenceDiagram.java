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
package org.hl7.fhir.uml.sequence;

import java.util.List;
import java.util.Map;

/**
 * The parsed sequence diagram. Immutable.
 *
 * @param participants every participant in page order: first appearance, then stably sorted by {@code order}
 * @param boxes        every {@code box}, outer before inner in source order
 * @param items        the content in source order (groups hold their own items)
 * @param directives   the shared statements (title, header, skinparam, hide, ...) in source order
 * @param footbox      false after {@code hide footbox} (the last of {@code hide}/{@code show footbox} wins)
 * @param hideUnlinked {@code hide unlinked} was given
 * @param pragmas      the diagram's pragmas, lower-case name to value ({@code teoz} among them)
 * @param pageCount    1 plus the number of {@code newpage} lines
 */
public record SequenceDiagram(List<Participant> participants, List<Box> boxes, List<Item> items,
    List<Directive> directives, boolean footbox, boolean hideUnlinked, Map<String, String> pragmas, int pageCount) {

  public SequenceDiagram {
    participants = List.copyOf(participants);
    boxes = List.copyOf(boxes);
    items = List.copyOf(items);
    directives = List.copyOf(directives);
    pragmas = Map.copyOf(pragmas);
  }

  /** True when {@code !pragma teoz true} was given. */
  public boolean teoz() {
    return "true".equalsIgnoreCase(pragmas.get("teoz"));
  }
}
