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
import java.util.Objects;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * A class, interface, enum or other box of the diagram.
 *
 * @param id          the name relations use: the alias if there is one, else the name; qualified by its packages
 * @param display     the displayed name as written (quotes removed, Creole and {@code \n} not interpreted)
 * @param kind        what it was declared as
 * @param generic     the text inside {@code <...>} after the name, or empty
 * @param stereotypes the stereotypes in order
 * @param colour      the colour specification after {@code #} as written (with the {@code #}; may carry
 *                    {@code ;line:red} parts), or empty
 * @param link        the {@code [[...]]} on the declaration, or null
 * @param members     body rows and members added with {@code A : text}, in order
 * @param group       the id of the package it is in, or empty
 * @param implicit    true when only created by a reference and never declared
 * @param hasBody     true when a {@code { }} body was written
 * @param kindWord    the kind keyword as written, lower case ({@code abstract class} for the two-word form)
 * @param source      the first line that created it
 */
public record Entity(String id, String display, EntityKind kind, String generic, List<Stereotype> stereotypes,
    String colour, Link link, List<Member> members, String group, boolean implicit, boolean hasBody, String kindWord,
    SourceLine source) {

  public Entity {
    Objects.requireNonNull(id, "id");
    display = display == null ? id : display;
    generic = generic == null ? "" : generic;
    colour = colour == null ? "" : colour;
    stereotypes = List.copyOf(stereotypes);
    members = List.copyOf(members);
    group = group == null ? "" : group;
  }
}
