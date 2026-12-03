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
package org.hl7.fhir.uml.graph;

import java.util.List;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * A note as written, before the owning parser resolves what it is attached to.
 *
 * @param position where it sits relative to its target, or {@link Position#NONE} (floating, or "on link" without a side)
 * @param target   the name written after {@code of}, quotes removed; empty when the note attaches to the previous
 *                 element, to the last link, or floats
 * @param onLink   {@code note on link}: attached to the last link
 * @param alias    the name of a floating note ({@code note "text" as N}), else empty
 * @param colour   the colour as written ({@code #pink}), else empty
 * @param url      the {@code [[...]]} written after the colour, else empty
 * @param text     the lines of text, raw (Creole and {@code \n} are not interpreted)
 * @param source   the first line
 */
public record GraphNote(Position position, String target, boolean onLink, String alias, String colour, String url,
    List<String> text, SourceLine source) {

  /** The side of the target the note is on. */
  public enum Position {
    LEFT, RIGHT, TOP, BOTTOM, NONE
  }

  public GraphNote {
    text = List.copyOf(text);
  }

  /** True for a note with no target at all (a floating note). */
  public boolean floating() {
    return !alias.isEmpty();
  }
}
