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
import java.util.Locale;
import java.util.Objects;
import org.hl7.fhir.uml.graph.clazz.Link;
import org.hl7.fhir.uml.graph.clazz.Stereotype;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * An object, a map, or a class that only a reference made (the oracle draws a name it does not know as a class).
 *
 * @param id          the name relations use: the alias if there is one, else the name; qualified by its packages
 * @param display     the displayed name as written (quotes removed, Creole not interpreted)
 * @param kind        object, map or implicit class
 * @param stereotypes the stereotypes in order
 * @param colour      the colour as written (with the {@code #}), or empty
 * @param link        the {@code [[...]]} on the declaration, or null
 * @param fields      body rows of an object (or of an implicit class), in order
 * @param rows        rows of a map, in order
 * @param group       the id of the package it is in, or empty
 * @param implicit    true when only created by a reference and never declared
 * @param hasBody     true when a {@code { }} body was written
 * @param source      the first line that created it
 */
public record ObjectNode(String id, String display, Kind kind, List<Stereotype> stereotypes, String colour, Link link,
    List<ObjectField> fields, List<MapRow> rows, String group, boolean implicit, boolean hasBody, SourceLine source) {

  /** What the node is: a diamond ({@code diamond}, {@code <>}) and a circle are the class family's small shapes. */
  public enum Kind {
    OBJECT, MAP, CLASS, DIAMOND, CIRCLE
  }

  public ObjectNode {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(kind, "kind");
    display = display == null ? id : display;
    colour = colour == null ? "" : colour;
    group = group == null ? "" : group;
    stereotypes = List.copyOf(stereotypes);
    fields = List.copyOf(fields);
    rows = List.copyOf(rows);
  }

  /**
   * The index of the row a {@code node::row} reference names: for a map the key equal to it, for an object the field
   * whose name (or whole text) equals it; the first match; -1 when there is none.
   */
  public int rowIndex(String row) {
    if (row == null || row.isEmpty()) {
      return -1;
    }
    if (kind == Kind.MAP) {
      for (int i = 0; i < rows.size(); i++) {
        if (rows.get(i).key().equals(row)) {
          return i;
        }
      }
      return -1;
    }
    String lower = row.toLowerCase(Locale.ROOT);
    for (int i = 0; i < fields.size(); i++) {
      ObjectField f = fields.get(i);
      if (f.kind() != ObjectField.Kind.TEXT) {
        continue;
      }
      String n = f.hasValue() ? f.name() : f.text();
      if (n.equals(row) || n.toLowerCase(Locale.ROOT).equals(lower)) {
        return i;
      }
    }
    return -1;
  }
}
