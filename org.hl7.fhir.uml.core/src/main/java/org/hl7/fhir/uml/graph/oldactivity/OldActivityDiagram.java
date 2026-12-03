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
package org.hl7.fhir.uml.graph.oldactivity;

import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.graph.ArrowSpec;
import org.hl7.fhir.uml.graph.Directive;
import org.hl7.fhir.uml.graph.GraphNote;
import org.hl7.fhir.uml.graph.HideShow;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * A parsed legacy (old syntax, {@code (*)}) activity diagram (docs/spec/activity-legacy.md). Immutable.
 *
 * @param nodes       every node in order of first appearance
 * @param links       links in source order, including the ones into a decision and the ones that continue from "the
 *                    previous activity" when a statement has no source
 * @param partitions  every partition in order of first appearance
 * @param notes       notes in source order
 * @param directives  shared statements (title, legend, skinparam, scale, ...) in source order
 * @param visibility  {@code hide} and {@code show} statements in source order
 * @param leftToRight {@code left to right direction}
 * @param pragmas     pragmas from the preprocessor
 */
public record OldActivityDiagram(List<Node> nodes, List<Link> links, List<Partition> partitions, List<Note> notes,
    List<Directive> directives, List<HideShow> visibility, boolean leftToRight, Map<String, String> pragmas) {

  public OldActivityDiagram {
    nodes = List.copyOf(nodes);
    links = List.copyOf(links);
    partitions = List.copyOf(partitions);
    notes = List.copyOf(notes);
    directives = List.copyOf(directives);
    visibility = List.copyOf(visibility);
    pragmas = Map.copyOf(pragmas);
  }

  /** What a node is. */
  public enum Kind {
    /** A box with text. */
    ACTIVITY,
    /** {@code (*)} used as a source (or {@code (*top)}). */
    START,
    /** {@code (*)} used as a target. */
    END,
    /** A synchronisation bar {@code ===NAME===}. */
    BAR,
    /** The diamond of {@code if "cond" then}. */
    DECISION
  }

  /**
   * A node.
   *
   * @param id        the name links use: the alias, else the quoted text or bare word; {@code start} / {@code end}
   *                  (prefixed by the partition and a dot inside a partition); the alias or a generated name for a
   *                  decision; the bar name for a bar
   * @param text      the text to show, raw ({@code \n}, Creole); the condition of a decision; empty for pseudo nodes
   *                  and bars
   * @param kind      the kind
   * @param colour    the colour written after the name ({@code #pink}), else empty
   * @param partition the id of the innermost partition it was first used in, else empty
   * @param top       {@code (*top)}: the start is placed at the top
   * @param source    the line it was first seen on
   */
  public record Node(String id, String text, Kind kind, String colour, String partition, boolean top,
      SourceLine source) {
  }

  /**
   * A link.
   *
   * @param from      the id of the source node
   * @param to        the id of the target node
   * @param arrow     the arrow as written (style, colour, hint, length); a plain {@code -->} when generated
   * @param label     the label written in brackets after (or before the target of) the arrow, raw, else empty
   * @param generated true for the link into a decision, which the {@code if} statement makes
   * @param source    the line
   */
  public record Link(String from, String to, ArrowSpec arrow, String label, boolean generated, SourceLine source) {
  }

  /**
   * A partition.
   *
   * @param id     the name, prefixed by the enclosing partitions and a dot
   * @param name   the name as written (quotes removed)
   * @param colour the colour as written, else empty
   * @param parent the id of the enclosing partition, else empty
   * @param source the line
   */
  public record Partition(String id, String name, String colour, String parent, SourceLine source) {
  }

  /**
   * A note.
   *
   * @param note     the note as written
   * @param targetId the node it is on: the one named after {@code of}, else the last node used; empty if none
   */
  public record Note(GraphNote note, String targetId) {
  }
}
