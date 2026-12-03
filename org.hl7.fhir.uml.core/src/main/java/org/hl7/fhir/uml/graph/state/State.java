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
package org.hl7.fhir.uml.graph.state;

import java.util.List;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * One state of a state diagram: a plain or composite state, a pseudo state (start, end, choice, fork, join, history,
 * entry and exit point) or a state made by a reference. Immutable.
 *
 * @param id          the qualified id used by transitions: the name, or the alias, prefixed by the ids of the
 *                    composites it is in ({@code C.A}); pseudo states get generated ids that start with {@code [*]}
 *                    or {@code [H}
 * @param name        the text to show: the quoted long name, else the last dotted segment
 * @param kind        what sort of state it is
 * @param stereotypes the {@code <<...>>} words as written, without the brackets
 * @param colour      the colour written after the name ({@code #pink;line:red}), else empty
 * @param url         the {@code [[...]]} written on the declaration, else empty
 * @param description the description lines ({@code A : text}), raw, in order
 * @param parent      the id of the enclosing composite, or empty at the top level
 * @param composite   true when it has a body ({@code state C { }}) or children
 * @param region      the index of the concurrent region of its parent it is in (0 when there is no division)
 * @param dividers    for a composite: the region separators written inside it, in order, each {@code -} or
 *                    {@code |}; empty when it is not divided
 * @param implicit    true when it exists only because something referred to it
 * @param source      the line it was first seen on
 */
public record State(String id, String name, StateKind kind, List<String> stereotypes, String colour, String url,
    List<String> description, String parent, boolean composite, int region, String dividers, boolean implicit,
    SourceLine source) {

  public State {
    stereotypes = List.copyOf(stereotypes);
    description = List.copyOf(description);
  }

  /** The kinds of state. */
  public enum StateKind {
    /** A plain state or composite. */
    STATE,
    /** The start pseudo state: {@code [*]} as a source or {@code <<start>>}. */
    START,
    /** The end pseudo state: {@code [*]} as a target or {@code <<end>>}. */
    END,
    CHOICE, FORK, JOIN,
    /** {@code [H]} or a {@code <<history>>}. */
    HISTORY,
    /** {@code [H*]}. */
    DEEP_HISTORY,
    ENTRY_POINT, EXIT_POINT,
    /** One of the SDL stereotypes ({@code <<sdlreceive>>} and its kin). */
    SDL
  }
}
