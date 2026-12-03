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

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A note.
 *
 * @param side      {@code left}, {@code right}, {@code top} or {@code bottom}; empty for a floating note
 * @param target    the id of the element it is attached to, or the name as written when nothing by that name exists;
 *                  empty for a floating note and for a note on a link
 * @param onLink    attached to the last link
 * @param alias     the alias of a floating note ({@code note "text" as N}); empty otherwise
 * @param lines     the text lines, raw
 * @param colour    the colour as written, with its {@code #}; empty if none
 * @param linkIndex for a note on a link, the index of that link in {@link DescriptionDiagram#links()}; otherwise -1
 * @param source    where it was written
 * @param group     the id of the container block the note is written in; empty at the top level
 */
public record Note(String side, String target, boolean onLink, String alias, List<String> lines, String colour,
    int linkIndex, SourceLine source, String group) {

  public Note {
    lines = List.copyOf(lines);
    group = group == null ? "" : group;
  }

  /** A note written at the top level. */
  public Note(String side, String target, boolean onLink, String alias, List<String> lines, String colour,
      int linkIndex, SourceLine source) {
    this(side, target, onLink, alias, lines, colour, linkIndex, source, "");
  }
}
