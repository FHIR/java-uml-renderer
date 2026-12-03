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
 * A note.
 *
 * @param placement where it is put relative to its target
 * @param target    id of the entity or group it is attached to; empty for a floating note and for a note on a link
 *                  (a {@code note left : text} with no target is attached to the last entity and carries its id)
 * @param onLink    {@code note on link}: attached to the previous relation
 * @param alias     the name of a floating note ({@code note as N}), or empty
 * @param colour    the colour as written, or empty
 * @param link      the {@code [[...]]} written on the note line, or null
 * @param lines     the text lines, raw
 * @param group     id of the package block the note was written in, or empty
 * @param member    for a note on a member ({@code note left of A::field}) the member as written, else empty
 * @param source    where it was written
 */
public record Note(Placement placement, String target, boolean onLink, String alias, String colour,
    Link link, List<String> lines, String group, String member, SourceLine source) {

  /** A note written outside any package block, not on a member. */
  public Note(Placement placement, String target, boolean onLink, String alias, String colour, Link link,
      List<String> lines, SourceLine source) {
    this(placement, target, onLink, alias, colour, link, lines, "", "", source);
  }

  /** Placement words. */
  public enum Placement {
    NONE, LEFT, RIGHT, TOP, BOTTOM
  }

  public Note {
    lines = List.copyOf(lines);
    target = target == null ? "" : target;
    alias = alias == null ? "" : alias;
    colour = colour == null ? "" : colour;
    group = group == null ? "" : group;
    member = member == null ? "" : member;
  }
}
