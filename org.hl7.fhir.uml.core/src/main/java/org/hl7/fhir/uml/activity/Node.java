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
package org.hl7.fhir.uml.activity;

import java.util.List;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * The model of a new-syntax activity diagram: a tree of nodes. A {@code List<Node>} is a flow (a sequence of nodes
 * joined by edges); structured nodes hold nested flows. Text is kept raw (Creole is interpreted by the text package).
 * Decision 0300.
 */
public sealed interface Node {

  /** Where the statement is in the source, for error reports; may be null. */
  SourceLine source();

  /** The visible look of an edge: its colour and line style. {@code hidden} edges are not drawn. */
  record EdgeStyle(String color, boolean bold, boolean dashed, boolean dotted, boolean hidden) {
    public static final EdgeStyle PLAIN = new EdgeStyle(null, false, false, false, false);
  }

  /** {@code -> label;} or {@code -[#red]->}: applies to the next edge of the flow. */
  record Arrow(String label, EdgeStyle style, SourceLine source) implements Node {
  }

  record Start(SourceLine source) implements Node {
  }

  /** {@code stop} (a ring around a disc) and {@code end} ({@code crossed}: a circle holding a cross). */
  record Stop(boolean crossed, SourceLine source) implements Node {
  }

  /** {@code detach} and {@code kill}: the flow ends here and nothing is drawn. */
  record Detach(SourceLine source) implements Node {
  }

  /** {@code break}: leaves the enclosing loop; nothing is drawn. */
  record Break(SourceLine source) implements Node {
  }

  /**
   * An action box. {@code stereotype} is the text between {@code <<} and {@code >>} (null when absent): a colour
   * spec ({@code #pink;line:red;text:blue}), a shape keyword or a style class.
   */
  record Action(String text, String stereotype, SourceLine source) implements Node {
  }

  /** {@code (A)}: a connector circle. */
  record Connector(String name, SourceLine source) implements Node {
  }

  record Label(String name, SourceLine source) implements Node {
  }

  record Goto(String name, SourceLine source) implements Node {
  }

  /** {@code |Name|} or {@code |#color|Name|}: later nodes belong to that swimlane. */
  record Lane(String name, String color, SourceLine source) implements Node {
  }

  /**
   * A note attached to the previous node ({@code floating} ones have no pointer). {@code sideless}: written without
   * {@code left} or {@code right} ({@code side} is then "right" for the structured layout; the placement model draws
   * it on the left, spec activity 22.5). {@code padded}: the text of a multi-line note with each line's trailing
   * blanks kept; they widen the note without being drawn (corpus HL7/cgm flow).
   */
  record Note(String side, boolean floating, String color, String text, boolean sideless, String padded,
      SourceLine source) implements Node {
  }

  /** One branch of an {@code if}: its condition (null for {@code else}), the label after {@code then}/{@code else}. */
  record Branch(String condition, String label, List<Node> body) {
  }

  /**
   * {@code if}/{@code elseif}/{@code else}: the first branch has the {@code if} condition; {@code hasElse} says whether
   * the last branch is an {@code else}. {@code unclosed}: still open at {@code @enduml} (no {@code endif}; spec 23.4).
   */
  record If(List<Branch> branches, boolean hasElse, SourceLine source, boolean unclosed) implements Node {
    If(List<Branch> branches, boolean hasElse, SourceLine source) {
      this(branches, hasElse, source, false);
    }
  }

  /** {@code while (cond) is (label)} ... {@code endwhile (exit)}. */
  record While(String condition, String label, String exitLabel, List<Node> body, List<Node> backward,
      SourceLine source) implements Node {
  }

  /**
   * {@code repeat} ... {@code repeat while (cond) is (label) not (exit)}. {@code first} is the action of
   * {@code repeat :x;} (null otherwise); {@code condition} is null for {@code repeat while} without one.
   */
  record Repeat(Action first, List<Node> body, List<Node> backward, String condition, String label,
      String exitLabel, boolean hasCondition, SourceLine source) implements Node {
  }

  record Case(String label, List<Node> body) {
  }

  record Switch(String condition, List<Case> cases, SourceLine source) implements Node {
  }

  /** {@code fork}/{@code split}: parallel branches. {@code end} is the closing word: fork, merge, and, or. */
  record Fork(boolean split, List<List<Node>> branches, String end, SourceLine source) implements Node {
  }

  /** {@code partition}, {@code group}, {@code package}, {@code rectangle}, {@code card}. */
  record Partition(String kind, String title, String color, List<Node> body, SourceLine source) implements Node {
  }
}
